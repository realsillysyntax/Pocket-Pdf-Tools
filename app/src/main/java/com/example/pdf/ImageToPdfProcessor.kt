package com.example.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.media.ExifInterface
import android.net.Uri
import android.provider.OpenableColumns
import com.example.security.UriBoundaryValidator
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import java.io.File
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

enum class ImageFilterPreset(val label: String) {
  // Existing 10 filters (preserved unchanged)
  ORIGINAL("Original"),
  DOCS("Docs"),
  IMAGE("Image"),
  SUPER("Super"),
  ENHANCE("Enhance"),
  ENHANCE_2("Enhance 2"),
  BW("B&W"),
  BW_2("B&W 2"),
  GRAY("Gray"),
  INVERT("Invert"),

  // Document & Scanner Filters
  MAGIC_COLOR("Magic Color"),
  CLEAN_SCAN("Clean Scan"),
  CLEAR_TEXT("Clear Text"),
  WHITEBOARD("Whiteboard"),
  RECEIPT("Receipt"),

  // Photo Enhancement Filters
  AUTO_ENHANCE("Auto Enhance"),
  HD("HD"),
  VIVID("Vivid"),
  NATURAL("Natural"),
  PORTRAIT("Portrait"),
  WARM("Warm"),
  COOL("Cool"),

  // Black & White Filters
  PURE_BW("Pure B&W"),
  SOFT_BW("Soft B&W"),
  NEWSPAPER("Newspaper"),

  // Creative Filters
  VINTAGE("Vintage"),
  SEPIA("Sepia"),
  FADE("Fade"),
}

@Serializable
data class ImageAdjustments(
  val brightness: Float = 0f,    // -100..100
  val contrast: Float = 0f,      // -50..100
  val saturation: Float = 0f,    // -100..100
  val exposure: Float = 0f,      // -50..50
  val sharpness: Float = 0f,     // 0..100
  val temperature: Float = 0f,   // -50..50
) {
  val isDefault: Boolean
    get() =
      brightness == 0f &&
        contrast == 0f &&
        saturation == 0f &&
        exposure == 0f &&
        sharpness == 0f &&
        temperature == 0f
}

@Serializable
data class ImageCropRect(
  val left: Float = 0f,
  val top: Float = 0f,
  val right: Float = 1f,
  val bottom: Float = 1f,
) {
  val isFullImage: Boolean
    get() {
      val n = normalized()
      return n.left <= 0.002f && n.top <= 0.002f && n.right >= 0.998f && n.bottom >= 0.998f
    }

  fun normalized(): ImageCropRect {
    val minSpan = 0.05f
    var l = left.coerceIn(0f, 1f - minSpan)
    var t = top.coerceIn(0f, 1f - minSpan)
    var r = right.coerceIn(l + minSpan, 1f)
    var b = bottom.coerceIn(t + minSpan, 1f)
    if (r - l < minSpan) {
      r = (l + minSpan).coerceAtMost(1f)
      l = (r - minSpan).coerceAtLeast(0f)
    }
    if (b - t < minSpan) {
      b = (t + minSpan).coerceAtMost(1f)
      t = (b - minSpan).coerceAtLeast(0f)
    }
    return ImageCropRect(left = l, top = t, right = r, bottom = b)
  }
}

@Serializable
enum class ImageScaleMode(val label: String) {
  FIT("Fit"),
  FILL("Fill"),
  CROP("Crop"),
  ORIGINAL_ASPECT("Original Ratio"),
}

data class EditablePdfImage(
  val id: String,
  val uri: Uri,
  val displayName: String,
  val filter: ImageFilterPreset = ImageFilterPreset.ORIGINAL,
  val rotationDegrees: Int = 0,
  val adjustments: ImageAdjustments = ImageAdjustments(),
  val cropRect: ImageCropRect = ImageCropRect(),
)

@Serializable
enum class PdfPageSizeOption(val label: String) {
  A4("A4"),
  A3("A3"),
  LETTER("Letter"),
  LEGAL("Legal"),
  ORIGINAL("Original Image Size"),
  FIT_TO_PAGE("Fit to Page"),
}

@Serializable
enum class PdfOrientationOption(val label: String) {
  AUTO("Auto"),
  PORTRAIT("Portrait"),
  LANDSCAPE("Landscape"),
}

data class ImageToPdfSettings(
  val fileName: String,
  val passwordEnabled: Boolean = false,
  val password: String = "",
  val whiteMargins: Boolean = true,
  val compression: CompressionQuality = CompressionQuality.MEDIUM,
  val pageSize: PdfPageSizeOption = PdfPageSizeOption.A4,
  val orientation: PdfOrientationOption = PdfOrientationOption.AUTO,
  val scaleMode: ImageScaleMode = ImageScaleMode.FIT,
)

data class PagePlacementResult(
  val pageWidthPt: Float,
  val pageHeightPt: Float,
  val marginPt: Float,
  val availWidthPt: Float,
  val availHeightPt: Float,
  val drawLeftPt: Float,
  val drawBottomPt: Float,
  val drawWidthPt: Float,
  val drawHeightPt: Float,
  val drawLeftNorm: Float,
  val drawTopNorm: Float,
  val drawWidthNorm: Float,
  val drawHeightNorm: Float,
  val clipToContentBounds: Boolean,
) {
  val pageAspectRatio: Float
    get() = (pageWidthPt / pageHeightPt.coerceAtLeast(1f)).coerceIn(0.25f, 4f)
}

object ImagePdfLayoutMath {
  fun resolvePageRectangle(
    option: PdfPageSizeOption,
    orientation: PdfOrientationOption,
    bitmapWidth: Int,
    bitmapHeight: Int,
    scaleMode: ImageScaleMode = ImageScaleMode.FIT,
  ): PDRectangle {
    val safeW = bitmapWidth.coerceAtLeast(1).toFloat()
    val safeH = bitmapHeight.coerceAtLeast(1).toFloat()
    if (option == PdfPageSizeOption.ORIGINAL || scaleMode == ImageScaleMode.ORIGINAL_ASPECT) {
      val a4Area = PDRectangle.A4.width * PDRectangle.A4.height
      val areaScale = sqrt((a4Area / (safeW * safeH)).coerceIn(0.01f, 16f))
      var wPt = safeW * areaScale
      var hPt = safeH * areaScale
      if (orientation == PdfOrientationOption.PORTRAIT && wPt > hPt) {
        val tmp = wPt
        wPt = hPt
        hPt = tmp
      } else if (orientation == PdfOrientationOption.LANDSCAPE && hPt > wPt) {
        val tmp = wPt
        wPt = hPt
        hPt = tmp
      }
      return PDRectangle(wPt.coerceAtLeast(200f), hPt.coerceAtLeast(200f))
    }

    val base =
      when (option) {
        PdfPageSizeOption.A4 -> PDRectangle.A4
        PdfPageSizeOption.A3 -> PDRectangle.A3
        PdfPageSizeOption.LETTER -> PDRectangle.LETTER
        PdfPageSizeOption.LEGAL -> PDRectangle.LEGAL
        PdfPageSizeOption.ORIGINAL -> PDRectangle.A4
        PdfPageSizeOption.FIT_TO_PAGE -> PDRectangle.A4
      }

    val isLandscape =
      when (orientation) {
        PdfOrientationOption.PORTRAIT -> false
        PdfOrientationOption.LANDSCAPE -> true
        PdfOrientationOption.AUTO -> safeW > safeH
      }
    val minSide = minOf(base.width, base.height)
    val maxSide = maxOf(base.width, base.height)
    return if (isLandscape) PDRectangle(maxSide, minSide) else PDRectangle(minSide, maxSide)
  }

  fun computePagePlacement(
    imageWidth: Int,
    imageHeight: Int,
    pageSize: PdfPageSizeOption,
    orientation: PdfOrientationOption,
    whiteMargins: Boolean,
    scaleMode: ImageScaleMode,
    marginPtValue: Float = 28f,
  ): PagePlacementResult {
    val pageRect =
      resolvePageRectangle(
        option = pageSize,
        orientation = orientation,
        bitmapWidth = imageWidth,
        bitmapHeight = imageHeight,
        scaleMode = scaleMode,
      )
    val margin = if (whiteMargins) marginPtValue.coerceAtLeast(0f) else 0f
    val availW = (pageRect.width - margin * 2f).coerceAtLeast(24f)
    val availH = (pageRect.height - margin * 2f).coerceAtLeast(24f)
    val imgW = imageWidth.coerceAtLeast(1).toFloat()
    val imgH = imageHeight.coerceAtLeast(1).toFloat()

    val drawW: Float
    val drawH: Float
    val clipBounds: Boolean
    when (scaleMode) {
      ImageScaleMode.FIT,
      ImageScaleMode.ORIGINAL_ASPECT -> {
        val ratio = minOf(availW / imgW, availH / imgH)
        drawW = imgW * ratio
        drawH = imgH * ratio
        clipBounds = false
      }
      ImageScaleMode.FILL -> {
        drawW = availW
        drawH = availH
        clipBounds = false
      }
      ImageScaleMode.CROP -> {
        val ratio = maxOf(availW / imgW, availH / imgH)
        drawW = imgW * ratio
        drawH = imgH * ratio
        clipBounds = true
      }
    }

    val drawLeftPt = (pageRect.width - drawW) * 0.5f
    val drawBottomPt = (pageRect.height - drawH) * 0.5f
    val drawTopPt = (pageRect.height - drawH) * 0.5f

    return PagePlacementResult(
      pageWidthPt = pageRect.width,
      pageHeightPt = pageRect.height,
      marginPt = margin,
      availWidthPt = availW,
      availHeightPt = availH,
      drawLeftPt = drawLeftPt,
      drawBottomPt = drawBottomPt,
      drawWidthPt = drawW,
      drawHeightPt = drawH,
      drawLeftNorm = drawLeftPt / pageRect.width,
      drawTopNorm = drawTopPt / pageRect.height,
      drawWidthNorm = drawW / pageRect.width,
      drawHeightNorm = drawH / pageRect.height,
      clipToContentBounds = clipBounds,
    )
  }
}

object ImageToPdfProcessor {

  fun buildCombinedColorMatrix(
    filter: ImageFilterPreset,
    adjustments: ImageAdjustments,
  ): ColorMatrix {
    val cm = ColorMatrix()

    // 1. Apply Filter Preset
    when (filter) {
      ImageFilterPreset.ORIGINAL -> Unit
      ImageFilterPreset.DOCS -> {
        cm.postConcat(contrastBrightnessMatrix(1.45f, 18f))
        cm.postConcat(saturationMatrix(0.85f))
      }
      ImageFilterPreset.IMAGE -> {
        cm.postConcat(contrastBrightnessMatrix(1.12f, 6f))
        cm.postConcat(saturationMatrix(1.22f))
      }
      ImageFilterPreset.SUPER -> {
        cm.postConcat(contrastBrightnessMatrix(1.65f, 22f))
        cm.postConcat(saturationMatrix(1.15f))
      }
      ImageFilterPreset.ENHANCE -> {
        cm.postConcat(contrastBrightnessMatrix(1.28f, 12f))
        cm.postConcat(saturationMatrix(1.10f))
      }
      ImageFilterPreset.ENHANCE_2 -> {
        cm.postConcat(contrastBrightnessMatrix(1.38f, 16f))
        cm.postConcat(saturationMatrix(1.30f))
      }
      ImageFilterPreset.BW -> {
        cm.postConcat(saturationMatrix(0f))
        cm.postConcat(contrastBrightnessMatrix(1.85f, -10f))
      }
      ImageFilterPreset.BW_2 -> {
        cm.postConcat(saturationMatrix(0f))
        cm.postConcat(contrastBrightnessMatrix(2.35f, -25f))
      }
      ImageFilterPreset.GRAY -> {
        cm.postConcat(saturationMatrix(0f))
        cm.postConcat(contrastBrightnessMatrix(1.10f, 4f))
      }
      ImageFilterPreset.INVERT -> {
        cm.postConcat(
          ColorMatrix(
            floatArrayOf(
              -1f, 0f, 0f, 0f, 255f,
              0f, -1f, 0f, 0f, 255f,
              0f, 0f, -1f, 0f, 255f,
              0f, 0f, 0f, 1f, 0f,
            )
          )
        )
      }

      // Document & Scanner Filters
      ImageFilterPreset.MAGIC_COLOR -> {
        cm.postConcat(contrastBrightnessMatrix(1.36f, 20f))
        cm.postConcat(saturationMatrix(1.28f))
      }
      ImageFilterPreset.CLEAN_SCAN -> {
        cm.postConcat(contrastBrightnessMatrix(1.52f, 34f))
        cm.postConcat(saturationMatrix(0.70f))
      }
      ImageFilterPreset.CLEAR_TEXT -> {
        cm.postConcat(contrastBrightnessMatrix(1.75f, 12f))
        cm.postConcat(saturationMatrix(0.50f))
      }
      ImageFilterPreset.WHITEBOARD -> {
        cm.postConcat(contrastBrightnessMatrix(1.48f, 38f))
        cm.postConcat(saturationMatrix(1.35f))
      }
      ImageFilterPreset.RECEIPT -> {
        cm.postConcat(saturationMatrix(0f))
        cm.postConcat(contrastBrightnessMatrix(2.05f, 22f))
      }

      // Photo Enhancement Filters
      ImageFilterPreset.AUTO_ENHANCE -> {
        cm.postConcat(contrastBrightnessMatrix(1.18f, 10f))
        cm.postConcat(saturationMatrix(1.14f))
      }
      ImageFilterPreset.HD -> {
        cm.postConcat(contrastBrightnessMatrix(1.26f, 4f))
        cm.postConcat(saturationMatrix(1.18f))
      }
      ImageFilterPreset.VIVID -> {
        cm.postConcat(contrastBrightnessMatrix(1.16f, 6f))
        cm.postConcat(saturationMatrix(1.45f))
      }
      ImageFilterPreset.NATURAL -> {
        cm.postConcat(contrastBrightnessMatrix(1.06f, 4f))
        cm.postConcat(saturationMatrix(1.05f))
      }
      ImageFilterPreset.PORTRAIT -> {
        cm.postConcat(contrastBrightnessMatrix(1.08f, 10f))
        cm.postConcat(saturationMatrix(1.08f))
        cm.postConcat(rgbTintMatrix(1.05f, 1.01f, 0.96f, 6f, 2f, -2f))
      }
      ImageFilterPreset.WARM -> {
        cm.postConcat(rgbTintMatrix(1.12f, 1.03f, 0.88f, 10f, 3f, -8f))
      }
      ImageFilterPreset.COOL -> {
        cm.postConcat(rgbTintMatrix(0.90f, 1.01f, 1.14f, -8f, 2f, 12f))
      }

      // Black & White Filters
      ImageFilterPreset.PURE_BW -> {
        cm.postConcat(saturationMatrix(0f))
        cm.postConcat(contrastBrightnessMatrix(2.70f, -18f))
      }
      ImageFilterPreset.SOFT_BW -> {
        cm.postConcat(saturationMatrix(0f))
        cm.postConcat(contrastBrightnessMatrix(1.14f, 10f))
      }
      ImageFilterPreset.NEWSPAPER -> {
        cm.postConcat(saturationMatrix(0f))
        cm.postConcat(contrastBrightnessMatrix(1.42f, 6f))
        cm.postConcat(rgbTintMatrix(1.03f, 1.01f, 0.94f, 4f, 2f, -6f))
      }

      // Creative Filters
      ImageFilterPreset.VINTAGE -> {
        cm.postConcat(saturationMatrix(0.75f))
        cm.postConcat(contrastBrightnessMatrix(1.08f, 6f))
        cm.postConcat(rgbTintMatrix(1.10f, 1.02f, 0.84f, 12f, 6f, -6f))
      }
      ImageFilterPreset.SEPIA -> {
        cm.postConcat(
          ColorMatrix(
            floatArrayOf(
              0.393f, 0.769f, 0.189f, 0f, 0f,
              0.349f, 0.686f, 0.168f, 0f, 0f,
              0.272f, 0.534f, 0.131f, 0f, 0f,
              0f, 0f, 0f, 1f, 0f,
            )
          )
        )
      }
      ImageFilterPreset.FADE -> {
        cm.postConcat(saturationMatrix(0.80f))
        cm.postConcat(contrastBrightnessMatrix(0.84f, 26f))
      }
    }

    // 2. Apply User Adjustments non-destructively
    if (!adjustments.isDefault) {
      val contrastScale = (1f + adjustments.contrast / 100f).coerceIn(0.4f, 2.2f)
      val exposureBoost = adjustments.exposure * 1.4f
      val brightnessOffset = adjustments.brightness * 1.6f + exposureBoost
      val sharpnessContrast = 1f + (adjustments.sharpness / 300f)
      cm.postConcat(contrastBrightnessMatrix(contrastScale * sharpnessContrast, brightnessOffset))

      if (adjustments.saturation != 0f) {
        val sat = (1f + adjustments.saturation / 100f).coerceIn(0f, 2.2f)
        cm.postConcat(saturationMatrix(sat))
      }

      if (adjustments.temperature != 0f) {
        val t = adjustments.temperature / 100f
        cm.postConcat(
          ColorMatrix(
            floatArrayOf(
              1f + t * 0.25f, 0f, 0f, 0f, t * 14f,
              0f, 1f, 0f, 0f, 0f,
              0f, 0f, 1f - t * 0.25f, 0f, -t * 14f,
              0f, 0f, 0f, 1f, 0f,
            )
          )
        )
      }
    }

    return cm
  }

  private fun contrastBrightnessMatrix(contrast: Float, brightness: Float): ColorMatrix {
    val translate = (-0.5f * contrast + 0.5f) * 255f + brightness
    return ColorMatrix(
      floatArrayOf(
        contrast, 0f, 0f, 0f, translate,
        0f, contrast, 0f, 0f, translate,
        0f, 0f, contrast, 0f, translate,
        0f, 0f, 0f, 1f, 0f,
      )
    )
  }

  private fun saturationMatrix(sat: Float): ColorMatrix =
    ColorMatrix().apply { setSaturation(sat) }

  private fun rgbTintMatrix(
    rScale: Float,
    gScale: Float,
    bScale: Float,
    rOffset: Float,
    gOffset: Float,
    bOffset: Float,
  ): ColorMatrix =
    ColorMatrix(
      floatArrayOf(
        rScale, 0f, 0f, 0f, rOffset,
        0f, gScale, 0f, 0f, gOffset,
        0f, 0f, bScale, 0f, bOffset,
        0f, 0f, 0f, 1f, 0f,
      )
    )

  fun rotateCropRect(rect: ImageCropRect, deltaDegrees: Int): ImageCropRect {
    val n = rect.normalized()
    return when (((deltaDegrees % 360) + 360) % 360) {
      90 ->
        ImageCropRect(
          left = 1f - n.bottom,
          top = n.left,
          right = 1f - n.top,
          bottom = n.right,
        ).normalized()
      180 ->
        ImageCropRect(
          left = 1f - n.right,
          top = 1f - n.bottom,
          right = 1f - n.left,
          bottom = 1f - n.top,
        ).normalized()
      270 ->
        ImageCropRect(
          left = n.top,
          top = 1f - n.right,
          right = n.bottom,
          bottom = 1f - n.left,
        ).normalized()
      else -> n
    }
  }

  fun inverseRotateCropRect(displayRect: ImageCropRect, appliedRotationDegrees: Int): ImageCropRect {
    val norm = ((appliedRotationDegrees % 360) + 360) % 360
    return rotateCropRect(displayRect, 360 - norm)
  }

  private fun validateImageUri(context: Context, uri: Uri) {
    val appCtx = context.applicationContext
    UriBoundaryValidator.requireSafeUriOrAllowedInternalSubDir(
      context = appCtx,
      uri = uri,
      allowedInternalDirs =
        listOf(
          File(appCtx.filesDir, "image_projects"),
          File(appCtx.filesDir, "ocr_projects"),
          File(appCtx.cacheDir, "studio_scans"),
          File(appCtx.cacheDir, "scans"),
        ),
    )
  }

  private fun readExifOrientation(context: Context, uri: Uri): Int {
    validateImageUri(context, uri)
    return runCatching {
      context.contentResolver.openInputStream(uri)?.use { input ->
        ExifInterface(input).getAttributeInt(
          ExifInterface.TAG_ORIENTATION,
          ExifInterface.ORIENTATION_NORMAL,
        )
      } ?: ExifInterface.ORIENTATION_NORMAL
    }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
  }

  private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
    val matrix = Matrix()
    when (orientation) {
      ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
      ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
      ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
      ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
      ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
      ExifInterface.ORIENTATION_TRANSPOSE -> {
        matrix.postRotate(90f)
        matrix.preScale(-1f, 1f)
      }
      ExifInterface.ORIENTATION_TRANSVERSE -> {
        matrix.postRotate(270f)
        matrix.preScale(-1f, 1f)
      }
      else -> return bitmap
    }
    return runCatching {
      val oriented = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
      if (oriented !== bitmap) bitmap.recycle()
      oriented
    }.getOrDefault(bitmap)
  }

  suspend fun decodeSampledBitmap(
    context: Context,
    uri: Uri,
    maxDimensionPx: Int,
  ): Bitmap? =
    withContext(Dispatchers.IO) {
      validateImageUri(context, uri)
      runCatching {
        val exifOrientation = readExifOrientation(context, uri)
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { input ->
          BitmapFactory.decodeStream(input, null, boundsOpts)
        }
        val origW = boundsOpts.outWidth
        val origH = boundsOpts.outHeight
        if (origW <= 0 || origH <= 0) return@runCatching null

        var sampleSize = 1
        while (origW / sampleSize > maxDimensionPx * 2 || origH / sampleSize > maxDimensionPx * 2) {
          sampleSize *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded =
          context.contentResolver.openInputStream(uri)?.use { input ->
            BitmapFactory.decodeStream(input, null, decodeOpts)
          } ?: return@runCatching null

        val upright = applyExifOrientation(decoded, exifOrientation)
        val maxSide = maxOf(upright.width, upright.height)
        if (maxSide > maxDimensionPx) {
          val scale = maxDimensionPx.toFloat() / maxSide.toFloat()
          val w = (upright.width * scale).roundToInt().coerceAtLeast(1)
          val h = (upright.height * scale).roundToInt().coerceAtLeast(1)
          val scaled = Bitmap.createScaledBitmap(upright, w, h, true)
          if (scaled !== upright) upright.recycle()
          scaled
        } else {
          upright
        }
      }.getOrNull()
    }

  suspend fun renderEditedBitmap(
    context: Context,
    item: EditablePdfImage,
    maxDimensionPx: Int,
    applyColorEffects: Boolean = true,
    flattenTransparentOnWhite: Boolean = true,
  ): Bitmap? =
    withContext(Dispatchers.IO) {
      validateImageUri(context, item.uri)
      val base = decodeSampledBitmap(context, item.uri, maxDimensionPx) ?: return@withContext null
      val edited =
        applyEditsToBitmap(
          source = base,
          filter = if (applyColorEffects) item.filter else ImageFilterPreset.ORIGINAL,
          adjustments = if (applyColorEffects) item.adjustments else ImageAdjustments(),
          rotationDegrees = item.rotationDegrees,
          cropRect = item.cropRect,
          flattenTransparentOnWhite = flattenTransparentOnWhite,
        )
      if (edited !== base && !base.isRecycled) {
        base.recycle()
      }
      edited
    }

  fun applyEditsToBitmap(
    source: Bitmap,
    filter: ImageFilterPreset,
    adjustments: ImageAdjustments,
    rotationDegrees: Int,
    cropRect: ImageCropRect = ImageCropRect(),
    flattenTransparentOnWhite: Boolean = false,
  ): Bitmap {
    val normCrop = cropRect.normalized()
    var working = source

    // 1. Apply non-destructive crop in upright source coordinates before rotation
    if (!normCrop.isFullImage) {
      val x = (normCrop.left * working.width).roundToInt().coerceIn(0, (working.width - 1).coerceAtLeast(0))
      val y = (normCrop.top * working.height).roundToInt().coerceIn(0, (working.height - 1).coerceAtLeast(0))
      val cropW = ((normCrop.right - normCrop.left) * working.width).roundToInt().coerceIn(1, working.width - x)
      val cropH = ((normCrop.bottom - normCrop.top) * working.height).roundToInt().coerceIn(1, working.height - y)
      val cropped = Bitmap.createBitmap(working, x, y, cropW, cropH)
      working = cropped
    }

    // 2. Apply rotation so rotated width/height reflect actual visual orientation
    val normRot = ((rotationDegrees % 360) + 360) % 360
    if (normRot != 0) {
      val m = Matrix().apply { postRotate(normRot.toFloat()) }
      val rotated = Bitmap.createBitmap(working, 0, 0, working.width, working.height, m, true)
      if (working !== source && rotated !== working) working.recycle()
      working = rotated
    }

    val needsColorPass = filter != ImageFilterPreset.ORIGINAL || !adjustments.isDefault
    val needsWhiteFlatten = flattenTransparentOnWhite && (working.hasAlpha() || needsColorPass)

    if (!needsColorPass && !needsWhiteFlatten) {
      return working
    }

    // 3. Flatten onto an opaque white ARGB_8888 canvas so JPEG export NEVER produces black artifacts
    val out = Bitmap.createBitmap(working.width, working.height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(out)
    canvas.drawColor(Color.WHITE)
    val paint =
      if (needsColorPass) {
        Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
          colorFilter = ColorMatrixColorFilter(buildCombinedColorMatrix(filter, adjustments))
        }
      } else {
        Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
      }
    canvas.drawBitmap(working, 0f, 0f, paint)
    out.setHasAlpha(false)
    if (working !== source) working.recycle()
    return out
  }

  fun resolvePageRectangle(
    option: PdfPageSizeOption,
    orientation: PdfOrientationOption,
    bitmapWidth: Int,
    bitmapHeight: Int,
    scaleMode: ImageScaleMode = ImageScaleMode.FIT,
  ): PDRectangle =
    ImagePdfLayoutMath.resolvePageRectangle(
      option = option,
      orientation = orientation,
      bitmapWidth = bitmapWidth,
      bitmapHeight = bitmapHeight,
      scaleMode = scaleMode,
    )

  fun resolveImageDisplayName(context: Context, uri: Uri, fallbackIndex: Int): String {
    runCatching {
      context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (idx != -1 && cursor.moveToFirst()) {
          val name = cursor.getString(idx)
          if (!name.isNullOrBlank()) return name
        }
      }
    }
    return "IMG_${fallbackIndex + 1}.jpg"
  }
}
