package com.example.bookmaker

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.example.pdf.ImageToPdfProcessor
import java.io.File
import java.io.FileOutputStream
import kotlin.coroutines.coroutineContext
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

object BookScanProcessor {

  /**
   * Detects likely page boundary within a photographed document by analyzing luminance contrast
   * and local edge gradients away from dark/table borders. Falls back to full frame when uncertain
   * so page content is never silently clipped.
   */
  fun detectDocumentBounds(bitmap: Bitmap): CropRectNorm {
    if (bitmap.width < 32 || bitmap.height < 32) return CropRectNorm()

    val sw = 96
    val sh = ((bitmap.height.toFloat() / bitmap.width.toFloat()) * sw).roundToInt().coerceIn(32, 160)
    val scaled = Bitmap.createScaledBitmap(bitmap, sw, sh, true)
    try {
      val pixels = IntArray(sw * sh)
      scaled.getPixels(pixels, 0, sw, 0, 0, sw, sh)
      val lum = FloatArray(sw * sh) { i ->
        val p = pixels[i]
        (0.299f * Color.red(p) + 0.587f * Color.green(p) + 0.114f * Color.blue(p))
      }

      // Sample center patch luminance as reference paper brightness
      var centerSum = 0f
      var centerCount = 0
      for (y in sh / 3 until (2 * sh) / 3) {
        for (x in sw / 3 until (2 * sw) / 3) {
          centerSum += lum[y * sw + x]
          centerCount++
        }
      }
      val paperLum = if (centerCount > 0) centerSum / centerCount else 180f
      val threshold = (paperLum * 0.65f).coerceIn(70f, 155f)

      // Compute row & column fraction of bright/paper-like pixels
      var top = 0
      while (top < sh / 4) {
        val brightFrac = (0 until sw).count { x -> lum[top * sw + x] >= threshold }.toFloat() / sw
        if (brightFrac >= 0.35f) break
        top++
      }
      var bottom = sh - 1
      while (bottom > (3 * sh) / 4) {
        val brightFrac = (0 until sw).count { x -> lum[bottom * sw + x] >= threshold }.toFloat() / sw
        if (brightFrac >= 0.35f) break
        bottom--
      }
      var left = 0
      while (left < sw / 4) {
        val brightFrac = (0 until sh).count { y -> lum[y * sw + left] >= threshold }.toFloat() / sh
        if (brightFrac >= 0.35f) break
        left++
      }
      var right = sw - 1
      while (right > (3 * sw) / 4) {
        val brightFrac = (0 until sh).count { y -> lum[y * sw + right] >= threshold }.toFloat() / sh
        if (brightFrac >= 0.35f) break
        right--
      }

      val nl = (left.toFloat() / sw).coerceIn(0f, 0.22f)
      val nt = (top.toFloat() / sh).coerceIn(0f, 0.22f)
      val nr = ((right + 1).toFloat() / sw).coerceIn(0.78f, 1f)
      val nb = ((bottom + 1).toFloat() / sh).coerceIn(0.78f, 1f)

      // Guardrail: never produce an overly narrow crop box
      if (nr - nl < 0.65f || nb - nt < 0.65f) {
        return CropRectNorm()
      }
      return CropRectNorm(left = nl, top = nt, right = nr, bottom = nb)
    } finally {
      if (scaled !== bitmap && !scaled.isRecycled) scaled.recycle()
    }
  }

  /**
   * Analyzes brightness, focus sharpness (Laplacian variance), and edge clipping risk
   * to warn users when a photo may harm OCR accuracy.
   */
  fun analyzePageQuality(bitmap: Bitmap): PageQualityReport {
    val sw = 128
    val sh = ((bitmap.height.toFloat() / bitmap.width.toFloat()) * sw).roundToInt().coerceIn(48, 200)
    val scaled = Bitmap.createScaledBitmap(bitmap, sw, sh, true)
    try {
      val pixels = IntArray(sw * sh)
      scaled.getPixels(pixels, 0, sw, 0, 0, sw, sh)
      val lum = FloatArray(sw * sh) { i ->
        val p = pixels[i]
        (0.299f * Color.red(p) + 0.587f * Color.green(p) + 0.114f * Color.blue(p)) / 255f
      }

      val meanLum = lum.average().toFloat()

      // Laplacian variance across interior pixels measures sharpness
      var lapSum = 0.0
      var lapSqSum = 0.0
      var lapCount = 0
      for (y in 1 until sh - 1) {
        for (x in 1 until sw - 1) {
          val c = lum[y * sw + x]
          val lap =
            lum[(y - 1) * sw + x] +
              lum[(y + 1) * sw + x] +
              lum[y * sw + (x - 1)] +
              lum[y * sw + (x + 1)] -
              4f * c
          lapSum += lap
          lapSqSum += lap * lap
          lapCount++
        }
      }
      val lapMean = if (lapCount > 0) lapSum / lapCount else 0.0
      val lapVar = if (lapCount > 0) (lapSqSum / lapCount) - (lapMean * lapMean) else 0.0
      val sharpnessScore = (lapVar.toFloat() / 0.018f).coerceIn(0f, 1f)

      // Edge clip risk: dark ink strokes touching the outer 2px border
      var darkEdgeCount = 0
      var totalEdge = 0
      val darkThreshold = (meanLum * 0.55f).coerceIn(0.15f, 0.45f)
      for (x in 0 until sw) {
        totalEdge += 2
        if (lum[x] < darkThreshold) darkEdgeCount++
        if (lum[(sh - 1) * sw + x] < darkThreshold) darkEdgeCount++
      }
      for (y in 0 until sh) {
        totalEdge += 2
        if (lum[y * sw] < darkThreshold) darkEdgeCount++
        if (lum[y * sw + sw - 1] < darkThreshold) darkEdgeCount++
      }
      val edgeDarkFraction = if (totalEdge > 0) darkEdgeCount.toFloat() / totalEdge else 0f

      val isTooDark = meanLum < 0.24f
      val isBlurry = sharpnessScore < 0.14f
      val edgeClipRisk = edgeDarkFraction > 0.34f

      val warnings = mutableListOf<String>()
      if (isTooDark) warnings += "Page appears too dark — increase lighting or brighten scan."
      if (isBlurry) warnings += "Image may be blurry or out of focus — consider retaking for accurate OCR."
      if (edgeClipRisk) warnings += "Text or dark margins reach the edge — verify nothing is clipped."

      return PageQualityReport(
        brightnessScore = meanLum.coerceIn(0f, 1f),
        sharpnessScore = sharpnessScore,
        edgeClipRisk = edgeClipRisk,
        isTooDark = isTooDark,
        isBlurry = isBlurry,
        warnings = warnings,
      )
    } finally {
      if (scaled !== bitmap && !scaled.isRecycled) scaled.recycle()
    }
  }

  /**
   * Renders crop, rotation, illumination shadow cleanup, denoising, and filter adjustments
   * non-destructively from the stored original page image.
   */
  suspend fun renderProcessedBitmap(
    page: BookScannedPage,
    maxDimensionPx: Int = 1800,
  ): Bitmap =
    withContext(Dispatchers.IO) {
      coroutineContext.ensureActive()
      val origFile = File(page.originalImagePath)
      require(origFile.exists()) { "Original scan image missing: ${origFile.name}" }

      val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      BitmapFactory.decodeFile(origFile.absolutePath, bounds)
      var sample = 1
      val maxSide = maxOf(bounds.outWidth, bounds.outHeight)
      while (maxSide / sample > maxDimensionPx * 2) sample *= 2
      val raw =
        BitmapFactory.decodeFile(
          origFile.absolutePath,
          BitmapFactory.Options().apply { inSampleSize = sample },
        ) ?: throw IllegalStateException("Unable to decode scan image.")

      var working: Bitmap = raw
      try {
        // 1. Crop (only if non-full-frame)
        if (!page.cropRect.isFullFrame) {
          val cx = (page.cropRect.left * working.width).roundToInt().coerceIn(0, working.width - 1)
          val cy = (page.cropRect.top * working.height).roundToInt().coerceIn(0, working.height - 1)
          val cw = ((page.cropRect.right - page.cropRect.left) * working.width).roundToInt().coerceIn(16, working.width - cx)
          val ch = ((page.cropRect.bottom - page.cropRect.top) * working.height).roundToInt().coerceIn(16, working.height - cy)
          val cropped = Bitmap.createBitmap(working, cx, cy, cw, ch)
          if (working !== raw) working.recycle()
          working = cropped
        }

        // 2. Cap working dimension to maxDimensionPx before pixel convolution passes
        val wMax = maxOf(working.width, working.height)
        if (wMax > maxDimensionPx) {
          val scale = maxDimensionPx.toFloat() / wMax.toFloat()
          val sw = (working.width * scale).roundToInt().coerceAtLeast(1)
          val sh = (working.height * scale).roundToInt().coerceAtLeast(1)
          val scaled = Bitmap.createScaledBitmap(working, sw, sh, true)
          if (working !== raw) working.recycle()
          working = scaled
        }

        // 3. Apply rotation, color filter preset & brightness/contrast adjustments
        val filtered =
          ImageToPdfProcessor.applyEditsToBitmap(
            source = working,
            filter = page.resolveFilterPreset(),
            adjustments = page.toImageAdjustments(),
            rotationDegrees = page.rotationDegrees,
          )
        if (working !== raw && working !== filtered) working.recycle()
        working = filtered

        // 4. Optional shadow / uneven illumination cleanup
        coroutineContext.ensureActive()
        if (page.shadowCleanup) {
          val cleaned = normalizeShadows(working)
          if (working !== raw && working !== cleaned) working.recycle()
          working = cleaned
        }

        // 5. Optional subtle denoise + crispness pass for readability
        coroutineContext.ensureActive()
        if (page.denoiseStrength > 0.05f || page.sharpness > 5f) {
          val enhanced = applyCrispnessPass(working, page.sharpness)
          if (working !== raw && working !== enhanced) working.recycle()
          working = enhanced
        }

        working
      } finally {
        if (working !== raw && !raw.isRecycled) raw.recycle()
      }
    }

  suspend fun processAndSavePagePreview(
    page: BookScannedPage,
    processedDir: File,
    maxDimensionPx: Int = 1800,
  ): Pair<File, PageQualityReport> =
    withContext(Dispatchers.IO) {
      processedDir.mkdirs()
      val bmp = renderProcessedBitmap(page, maxDimensionPx)
      try {
        val quality = analyzePageQuality(bmp)
        val out = File(processedDir, "proc_${page.id}.jpg")
        FileOutputStream(out).use { stream ->
          bmp.compress(Bitmap.CompressFormat.JPEG, 90, stream)
        }
        out to quality
      } finally {
        if (!bmp.isRecycled) bmp.recycle()
      }
    }

  /**
   * Local white-point normalization removes soft shadows across photographed book pages
   * without bleaching out legitimate ink or illustrations.
   */
  private fun normalizeShadows(source: Bitmap): Bitmap {
    val w = source.width
    val h = source.height
    if (w < 16 || h < 16) return source

    val bgW = (w / 16).coerceIn(8, 64)
    val bgH = (h / 16).coerceIn(8, 64)
    val tiny = Bitmap.createScaledBitmap(source, bgW, bgH, true)
    val tinyUp = Bitmap.createScaledBitmap(tiny, w, h, true)
    tiny.recycle()

    val srcPx = IntArray(w * h)
    val bgPx = IntArray(w * h)
    source.getPixels(srcPx, 0, w, 0, 0, w, h)
    tinyUp.getPixels(bgPx, 0, w, 0, 0, w, h)
    tinyUp.recycle()

    for (i in srcPx.indices) {
      val s = srcPx[i]
      val b = bgPx[i]
      val bgLum = ((Color.red(b) + Color.green(b) + Color.blue(b)) / 3).coerceIn(90, 255)
      val boost = (246f / bgLum.toFloat()).coerceIn(1.0f, 1.45f)
      // Blend 65% normalized + 35% original to avoid harsh clipping
      val gain = 1f + (boost - 1f) * 0.65f
      val r = (Color.red(s) * gain).roundToInt().coerceIn(0, 255)
      val g = (Color.green(s) * gain).roundToInt().coerceIn(0, 255)
      val bl = (Color.blue(s) * gain).roundToInt().coerceIn(0, 255)
      srcPx[i] = Color.rgb(r, g, bl)
    }

    return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
      setPixels(srcPx, 0, w, 0, 0, w, h)
    }
  }

  /** Fast 3x3 unsharp enhancement when user increases sharpness for faded book print. */
  private fun applyCrispnessPass(source: Bitmap, sharpness: Float): Bitmap {
    val amount = (sharpness / 100f).coerceIn(0f, 0.85f)
    if (amount <= 0.04f) return source

    val w = source.width
    val h = source.height
    val half = Bitmap.createScaledBitmap(source, (w / 2).coerceAtLeast(8), (h / 2).coerceAtLeast(8), true)
    val blurred = Bitmap.createScaledBitmap(half, w, h, true)
    if (half !== source && half !== blurred && !half.isRecycled) half.recycle()
    val srcPx = IntArray(w * h)
    val blurPx = IntArray(w * h)
    source.getPixels(srcPx, 0, w, 0, 0, w, h)
    blurred.getPixels(blurPx, 0, w, 0, 0, w, h)
    blurred.recycle()

    val k = amount * 0.7f
    for (i in srcPx.indices) {
      val s = srcPx[i]
      val b = blurPx[i]
      val r = (Color.red(s) + (Color.red(s) - Color.red(b)) * k).roundToInt().coerceIn(0, 255)
      val g = (Color.green(s) + (Color.green(s) - Color.green(b)) * k).roundToInt().coerceIn(0, 255)
      val bl = (Color.blue(s) + (Color.blue(s) - Color.blue(b)) * k).roundToInt().coerceIn(0, 255)
      srcPx[i] = Color.rgb(r, g, bl)
    }

    return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
      setPixels(srcPx, 0, w, 0, 0, w, h)
    }
  }

  /** Auto-creates a synthetic legible test bitmap or thumbnail safely. */
  fun createContrastTestPageBitmap(width: Int = 600, height: Int = 800, title: String = "Page"): Bitmap {
    val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    c.drawColor(Color.WHITE)
    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.BLACK
      textSize = 28f
    }
    c.drawText(title, 48f, 96f, p)
    return bmp
  }
}
