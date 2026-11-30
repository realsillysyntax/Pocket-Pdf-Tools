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
import android.net.Uri
import android.provider.OpenableColumns
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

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

data class EditablePdfImage(
  val id: String,
  val uri: Uri,
  val displayName: String,
  val filter: ImageFilterPreset = ImageFilterPreset.ORIGINAL,
  val rotationDegrees: Int = 0,
  val adjustments: ImageAdjustments = ImageAdjustments(),
)

enum class PdfPageSizeOption(val label: String) {
  A4("A4"),
  A3("A3"),
  LETTER("Letter"),
  LEGAL("Legal"),
  ORIGINAL("Original Image Size"),
  FIT_TO_PAGE("Fit to Page"),
}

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
)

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

  suspend fun decodeSampledBitmap(
    context: Context,
    uri: Uri,
    maxDimensionPx: Int,
  ): Bitmap? =
    withContext(Dispatchers.IO) {
      runCatching {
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

        val maxSide = maxOf(decoded.width, decoded.height)
        if (maxSide > maxDimensionPx) {
          val scale = maxDimensionPx.toFloat() / maxSide.toFloat()
          val w = (decoded.width * scale).toInt().coerceAtLeast(1)
          val h = (decoded.height * scale).toInt().coerceAtLeast(1)
          val scaled = Bitmap.createScaledBitmap(decoded, w, h, true)
          if (scaled !== decoded) decoded.recycle()
          scaled
        } else {
          decoded
        }
      }.getOrNull()
    }

  suspend fun renderEditedBitmap(
    context: Context,
    item: EditablePdfImage,
    maxDimensionPx: Int,
  ): Bitmap? =
    withContext(Dispatchers.IO) {
      val base = decodeSampledBitmap(context, item.uri, maxDimensionPx) ?: return@withContext null
      val edited = applyEditsToBitmap(base, item.filter, item.adjustments, item.rotationDegrees)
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
  ): Bitmap {
    val normRot = ((rotationDegrees % 360) + 360) % 360
    val needsColorPass = filter != ImageFilterPreset.ORIGINAL || !adjustments.isDefault
    if (normRot == 0 && !needsColorPass) {
      return source
    }

    val rotated =
      if (normRot != 0) {
        val m = Matrix().apply { postRotate(normRot.toFloat()) }
        Bitmap.createBitmap(source, 0, 0, source.width, source.height, m, true)
      } else {
        source
      }
    if (!needsColorPass) {
      return rotated
    }

    val out = Bitmap.createBitmap(rotated.width, rotated.height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(out)
    canvas.drawColor(Color.WHITE)
    val paint =
      Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        colorFilter = ColorMatrixColorFilter(buildCombinedColorMatrix(filter, adjustments))
      }
    canvas.drawBitmap(rotated, 0f, 0f, paint)
    if (rotated !== source) rotated.recycle()
    return out
  }

  fun resolvePageRectangle(
    option: PdfPageSizeOption,
    orientation: PdfOrientationOption,
    bitmapWidth: Int,
    bitmapHeight: Int,
  ): PDRectangle {
    val base =
      when (option) {
        PdfPageSizeOption.A4 -> PDRectangle.A4
        PdfPageSizeOption.A3 -> PDRectangle.A3
        PdfPageSizeOption.LETTER -> PDRectangle.LETTER
        PdfPageSizeOption.LEGAL -> PDRectangle.LEGAL
        PdfPageSizeOption.ORIGINAL ->
          PDRectangle(bitmapWidth.toFloat().coerceAtLeast(200f), bitmapHeight.toFloat().coerceAtLeast(200f))
        PdfPageSizeOption.FIT_TO_PAGE -> PDRectangle.A4
      }
    if (option == PdfPageSizeOption.ORIGINAL) return base

    val isLandscape =
      when (orientation) {
        PdfOrientationOption.PORTRAIT -> false
        PdfOrientationOption.LANDSCAPE -> true
        PdfOrientationOption.AUTO -> bitmapWidth > bitmapHeight
      }
    val w = minOf(base.width, base.height)
    val h = maxOf(base.width, base.height)
    return if (isLandscape) PDRectangle(h, w) else PDRectangle(w, h)
  }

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
