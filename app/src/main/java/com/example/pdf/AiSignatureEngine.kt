package com.example.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import com.tom_roush.pdfbox.util.Matrix as PdfBoxMatrix
import java.io.File
import java.io.FileOutputStream
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

data class SignaturePlacementSuggestion(
  val label: String,
  val normCenterX: Float,
  val normCenterY: Float,
  val widthFraction: Float,
  val rotationDegrees: Float = 0f,
  val reason: String = "",
)

data class DocumentSignatureAnalysis(
  val backgroundTone: String, // "light", "dark", "colored"
  val dominantBackgroundHex: String,
  val typographyStyle: String,
  val recommendedInkHex: String,
  val recommendedInkName: String,
  val summary: String,
  val suggestions: List<SignaturePlacementSuggestion>,
)

data class SmartSignaturePlacement(
  val id: Long = System.nanoTime(),
  val pageIndex: Int = 0,
  val normCenterX: Float = 0.72f,
  val normCenterY: Float = 0.84f,
  val widthFraction: Float = 0.28f,
  val rotationDegrees: Float = 0f,
  val opacity: Float = 1.0f,
  val inkColorInt: Int = Color.parseColor("#0F172A"),
  val autoContrast: Boolean = true,
  val isConfirmed: Boolean = false,
)

enum class TypedSignatureStyle(val label: String) {
  CLASSIC_SERIF("Classic Serif"),
  ELEGANT_ITALIC("Elegant Italic"),
  MODERN_SANS("Modern Sans"),
  FORMAL_MONO("Formal Mono"),
}

object AiSignatureEngine {

  private val signatureAnalysisModel by lazy {
    Firebase.ai(backend = GenerativeBackend.googleAI())
      .generativeModel(
        modelName = "gemini-3.8-flash",
        generationConfig =
          generationConfig {
            temperature = 0.1f
            responseMimeType = "application/json"
          },
      )
  }

  /**
   * Real AI Document Analysis via Firebase AI Logic (gemini-3.8-flash).
   * Analyzes layout, whitespace, background tone, typography style, and recommends
   * suitable signature placement areas. Never imitates or generates another person's signature.
   */
  suspend fun analyzeDocumentPageWithAi(pageBitmap: Bitmap): DocumentSignatureAnalysis =
    withContext(Dispatchers.IO) {
      withTimeout(45_000L) {
        val prompt =
          """
          Analyze this PDF page image to assist a user in placing their OWN authorized signature naturally.
          Do NOT generate, imitate, or copy any person's handwriting or signature.
          Identify:
          1. Page background tone behind likely signature areas ("light", "dark", or "colored") and dominant hex color.
          2. Surrounding typography style (e.g., "Formal serif", "Clean sans-serif", "Compact form").
          3. Recommended ink color for maximum readability & visual harmony (e.g., "#0F172A" Black, "#1E3A8A" Dark Blue, "#1D4ED8" Royal Blue, or "#F8FAFC" Crisp White if dark background).
          4. 1 to 3 suitable signature placement areas (such as signature lines, footer whitespace, or approval blocks) using normalized coordinates (norm_x in 0.1..0.9, norm_y in 0.1..0.9 from top-left, width_fraction in 0.16..0.42).
          Return ONLY valid JSON:
          {
            "background_tone": "light|dark|colored",
            "dominant_background_hex": "#FFFFFF",
            "typography_style": "Clean sans-serif",
            "recommended_ink_hex": "#1E3A8A",
            "recommended_ink_name": "Dark Blue",
            "summary": "Brief 1-sentence layout & contrast observation",
            "suggestions": [
              {
                "label": "Bottom Right Signature Line",
                "norm_x": 0.72,
                "norm_y": 0.84,
                "width_fraction": 0.28,
                "rotation_degrees": 0.0,
                "reason": "Clear whitespace above footer"
              }
            ]
          }
          """.trimIndent()

        val response =
          try {
            signatureAnalysisModel.generateContent(
              content {
                image(pageBitmap)
                text(prompt)
              }
            )
          } catch (e: CancellationException) {
            throw e
          }

        val raw = response.text.orEmpty().trim()
        val json = JSONObject(raw)
        val suggestionsArr = json.optJSONArray("suggestions")
        val suggestions = mutableListOf<SignaturePlacementSuggestion>()
        if (suggestionsArr != null) {
          for (i in 0 until suggestionsArr.length()) {
            val obj = suggestionsArr.optJSONObject(i) ?: continue
            suggestions.add(
              SignaturePlacementSuggestion(
                label = obj.optString("label", "Suggested Area ${i + 1}"),
                normCenterX = obj.optDouble("norm_x", 0.72).toFloat().coerceIn(0.12f, 0.88f),
                normCenterY = obj.optDouble("norm_y", 0.84).toFloat().coerceIn(0.12f, 0.90f),
                widthFraction = obj.optDouble("width_fraction", 0.28).toFloat().coerceIn(0.14f, 0.48f),
                rotationDegrees = obj.optDouble("rotation_degrees", 0.0).toFloat().coerceIn(-30f, 30f),
                reason = obj.optString("reason", ""),
              )
            )
          }
        }
        if (suggestions.isEmpty()) {
          suggestions.add(
            SignaturePlacementSuggestion(
              label = "Bottom Right",
              normCenterX = 0.72f,
              normCenterY = 0.84f,
              widthFraction = 0.28f,
              reason = "Standard document signature area",
            )
          )
        }

        DocumentSignatureAnalysis(
          backgroundTone = json.optString("background_tone", "light").lowercase(),
          dominantBackgroundHex = json.optString("dominant_background_hex", "#FFFFFF"),
          typographyStyle = json.optString("typography_style", "Standard Document"),
          recommendedInkHex = json.optString("recommended_ink_hex", "#0F172A"),
          recommendedInkName = json.optString("recommended_ink_name", "Deep Black"),
          summary = json.optString("summary", "Document layout analyzed for signature placement."),
          suggestions = suggestions,
        )
      }
    }

  /**
   * Fast on-device background luminance detection behind the signature target region.
   * Returns luminance in 0f (pure black) .. 1f (pure white).
   */
  fun detectRegionBackgroundLuminance(
    pageBitmap: Bitmap,
    normCenterX: Float,
    normCenterY: Float,
    widthFraction: Float,
  ): Float {
    val w = pageBitmap.width
    val h = pageBitmap.height
    if (w <= 0 || h <= 0) return 1f
    val halfW = (w * widthFraction * 0.4f).toInt().coerceAtLeast(8)
    val halfH = (h * 0.05f).toInt().coerceAtLeast(8)
    val cx = (w * normCenterX).toInt().coerceIn(0, w - 1)
    val cy = (h * normCenterY).toInt().coerceIn(0, h - 1)
    val startX = max(0, cx - halfW)
    val endX = min(w - 1, cx + halfW)
    val startY = max(0, cy - halfH)
    val endY = min(h - 1, cy + halfH)

    var lumSum = 0.0
    var count = 0
    val stepX = max(1, (endX - startX) / 16)
    val stepY = max(1, (endY - startY) / 10)
    var y = startY
    while (y <= endY) {
      var x = startX
      while (x <= endX) {
        val px = pageBitmap.getPixel(x, y)
        val r = Color.red(px) / 255.0
        val g = Color.green(px) / 255.0
        val b = Color.blue(px) / 255.0
        lumSum += (0.299 * r + 0.587 * g + 0.114 * b)
        count++
        x += stepX
      }
      y += stepY
    }
    return if (count > 0) (lumSum / count).toFloat() else 1f
  }

  /**
   * Cleans paper/light background from an uploaded signature photo into a crisp transparent PNG
   * while preserving stroke edges naturally.
   */
  suspend fun loadAndCleanUploadedSignature(
    context: Context,
    uri: Uri,
    removeBackground: Boolean = true,
  ): Bitmap =
    withContext(Dispatchers.IO) {
      com.example.security.UriBoundaryValidator.requireExternalImportUri(context, uri)
      val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
      var sample = 1
      val maxSide = max(bounds.outWidth, bounds.outHeight)
      while (maxSide / sample > 1000) sample *= 2
      val raw =
        context.contentResolver.openInputStream(uri)?.use {
          BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: throw IllegalStateException("Could not load selected signature image.")

      if (!removeBackground) {
        val copied = raw.copy(Bitmap.Config.ARGB_8888, false)
        if (copied !== raw && !raw.isRecycled) raw.recycle()
        return@withContext copied
      }
      try {
        cleanUploadedSignatureBackground(raw)
      } finally {
        if (!raw.isRecycled) raw.recycle()
      }
    }

  fun cleanUploadedSignatureBackground(source: Bitmap): Bitmap {
    val w = source.width
    val h = source.height
    val pixels = IntArray(w * h)
    source.getPixels(pixels, 0, w, 0, 0, w, h)

    // Estimate background luminance from corners
    val cornerSamples =
      listOf(
        pixels[0],
        pixels[w - 1],
        pixels[(h - 1) * w],
        pixels[h * w - 1],
      )
    val bgLum =
      cornerSamples.map { px ->
        0.299f * Color.red(px) + 0.587f * Color.green(px) + 0.114f * Color.blue(px)
      }.average().toFloat()

    val isLightBg = bgLum > 140f
    for (i in pixels.indices) {
      val px = pixels[i]
      val a = Color.alpha(px)
      if (a < 10) {
        pixels[i] = Color.TRANSPARENT
        continue
      }
      val r = Color.red(px)
      val g = Color.green(px)
      val b = Color.blue(px)
      val lum = 0.299f * r + 0.587f * g + 0.114f * b

      val diff = if (isLightBg) (bgLum - lum) else (lum - bgLum)
      val newAlpha =
        when {
          diff < 22f -> 0
          diff > 75f -> 255
          else -> (((diff - 22f) / 53f) * 255f).toInt().coerceIn(0, 255)
        }
      pixels[i] = Color.argb(newAlpha, r, g, b)
    }

    return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
      setPixels(pixels, 0, w, 0, 0, w, h)
    }
  }

  /**
   * Non-destructive styling & intelligent contrast optimization for the user's signature.
   * Preserves the original signature bitmap untouched.
   */
  fun renderStyledSignatureBitmap(
    originalSignature: Bitmap,
    inkColorInt: Int,
    autoContrast: Boolean,
    backgroundLuminance: Float,
    opacity: Float,
    rotationDegrees: Float,
  ): Bitmap {
    val w = originalSignature.width
    val h = originalSignature.height
    val pixels = IntArray(w * h)
    originalSignature.getPixels(pixels, 0, w, 0, 0, w, h)

    val effectiveColor =
      if (autoContrast) {
        val inkLum =
          (0.299f * Color.red(inkColorInt) +
            0.587f * Color.green(inkColorInt) +
            0.114f * Color.blue(inkColorInt)) / 255f
        when {
          backgroundLuminance < 0.42f && inkLum < 0.55f -> Color.parseColor("#F8FAFC")
          backgroundLuminance >= 0.42f && inkLum > 0.72f -> Color.parseColor("#0F172A")
          else -> inkColorInt
        }
      } else {
        inkColorInt
      }

    val targetR = Color.red(effectiveColor)
    val targetG = Color.green(effectiveColor)
    val targetB = Color.blue(effectiveColor)
    val alphaScale = opacity.coerceIn(0.15f, 1.0f)

    for (i in pixels.indices) {
      val a = Color.alpha(pixels[i])
      if (a > 0) {
        val outA = (a * alphaScale).toInt().coerceIn(0, 255)
        pixels[i] = Color.argb(outA, targetR, targetG, targetB)
      }
    }

    val tinted =
      Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
        setPixels(pixels, 0, w, 0, 0, w, h)
      }

    if (abs(rotationDegrees) < 0.5f) return tinted

    val matrix = Matrix().apply { postRotate(rotationDegrees) }
    val rotated = Bitmap.createBitmap(tinted, 0, 0, tinted.width, tinted.height, matrix, true)
    if (rotated !== tinted) tinted.recycle()
    return rotated
  }

  /** Renders the user's own typed name in original signature-style typography. */
  fun renderTypedSignatureBitmap(
    name: String,
    style: TypedSignatureStyle,
    inkColorInt: Int,
  ): Bitmap {
    val safeName = name.trim().ifBlank { "Signature" }
    val typeface =
      when (style) {
        TypedSignatureStyle.CLASSIC_SERIF -> Typeface.create(Typeface.SERIF, Typeface.BOLD_ITALIC)
        TypedSignatureStyle.ELEGANT_ITALIC -> Typeface.create(Typeface.SERIF, Typeface.ITALIC)
        TypedSignatureStyle.MODERN_SANS -> Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        TypedSignatureStyle.FORMAL_MONO -> Typeface.create(Typeface.MONOSPACE, Typeface.ITALIC)
      }
    val paint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = inkColorInt
        textSize = 92f
        this.typeface = typeface
      }
    val textW = paint.measureText(safeName).toInt().coerceAtLeast(180)
    val fm = paint.fontMetrics
    val textH = (fm.descent - fm.ascent).toInt().coerceAtLeast(100)
    val padX = 48
    val padY = 32
    val bmp = Bitmap.createBitmap(textW + padX * 2, textH + padY * 2, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    canvas.drawText(safeName, padX.toFloat(), padY - fm.ascent, paint)
    return bmp
  }

  /** Saved Signatures Vault (user's own authorized signatures for future documents). */
  fun saveSignatureToVault(context: Context, bitmap: Bitmap): File {
    val dir = File(context.filesDir, "saved_signatures").apply { mkdirs() }
    val file = File(dir, "sig_${System.currentTimeMillis()}.png")
    FileOutputStream(file).use { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out) }
    return file
  }

  fun listSavedSignatures(context: Context): List<File> {
    val dir = File(context.filesDir, "saved_signatures")
    if (!dir.exists()) return emptyList()
    return dir.listFiles { f -> f.extension.equals("png", ignoreCase = true) }
      ?.sortedByDescending { it.lastModified() }
      .orEmpty()
  }

  /**
   * Applies one or more SmartSignaturePlacements onto a SEPARATE copy of the PDF,
   * preserving the original PDF completely untouched.
   */
  suspend fun applySmartSignaturesToCopy(
    sourcePdf: File,
    outputPdf: File,
    originalSignature: Bitmap,
    placements: List<SmartSignaturePlacement>,
    pageLuminanceProvider: (Int, SmartSignaturePlacement) -> Float,
  ): File =
    withContext(Dispatchers.IO) {
      outputPdf.parentFile?.mkdirs()
      sourcePdf.copyTo(outputPdf, overwrite = true)

      PDDocument.load(outputPdf).use { doc ->
        placements.forEach { placement ->
          val safeIdx = placement.pageIndex.coerceIn(0, (doc.numberOfPages - 1).coerceAtLeast(0))
          val page = doc.getPage(safeIdx)
          val box = page.mediaBox ?: PDRectangle.A4
          val bgLum = pageLuminanceProvider(safeIdx, placement)
          val styledBitmap =
            renderStyledSignatureBitmap(
              originalSignature = originalSignature,
              inkColorInt = placement.inkColorInt,
              autoContrast = placement.autoContrast,
              backgroundLuminance = bgLum,
              opacity = placement.opacity,
              rotationDegrees = 0f,
            )
          try {
            val pdImage = LosslessFactory.createFromImage(doc, styledBitmap)
            val drawW = box.width * placement.widthFraction.coerceIn(0.08f, 0.85f)
            val ratio = styledBitmap.height.toFloat() / styledBitmap.width.coerceAtLeast(1)
            val drawH = drawW * ratio
            val cx = (placement.normCenterX.coerceIn(0.04f, 0.96f) * box.width)
            val cy = ((1f - placement.normCenterY.coerceIn(0.04f, 0.96f)) * box.height)

            PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use {
              stream ->
              stream.saveGraphicsState()
              stream.transform(PdfBoxMatrix.getTranslateInstance(cx, cy))
              if (abs(placement.rotationDegrees) >= 0.2f) {
                stream.transform(
                  PdfBoxMatrix.getRotateInstance(Math.toRadians(-placement.rotationDegrees.toDouble()), 0f, 0f)
                )
              }
              stream.drawImage(pdImage, -drawW * 0.5f, -drawH * 0.5f, drawW, drawH)
              stream.restoreGraphicsState()
            }
          } finally {
            if (styledBitmap !== originalSignature && !styledBitmap.isRecycled) {
              styledBitmap.recycle()
            }
          }
        }
        doc.save(outputPdf)
      }
      outputPdf
    }
}
