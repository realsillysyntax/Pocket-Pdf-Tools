package com.example.pdf

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix as AndroidMatrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.Log
import com.example.data.ManagedPdfEntity
import com.example.perf.PdfBoxInitializer
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import com.tom_roush.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition
import com.tom_roush.pdfbox.util.Matrix
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.coroutines.cancellation.CancellationException
import kotlin.coroutines.coroutineContext
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

class PdfEditorEngine(private val context: Context) {

  private val fontMatchModel by lazy {
    val schema =
      Schema.obj(
        properties =
          mapOf(
            "font_family" to
              Schema.enumeration(
                values = EditorFontFamily.entries.map { it.name },
                description = "Closest matching font family",
              ),
            "font_size_sp" to Schema.double(description = "Estimated readable font size in sp between 9 and 42"),
            "color_hex" to Schema.string(description = "Ink hex color like #111827 matching surrounding text"),
            "is_bold" to Schema.boolean(description = "Whether nearby text uses bold weight"),
            "is_italic" to Schema.boolean(description = "Whether nearby text is italicized"),
            "alignment" to
              Schema.enumeration(
                values = EditorTextAlignment.entries.map { it.name },
                description = "Paragraph alignment of target area",
              ),
            "letter_spacing_em" to Schema.double(description = "Suggested letter spacing between -0.04 and 0.15"),
            "background_color_hex" to Schema.string(description = "Background color hex like #FFFFFF behind text"),
            "confidence_note" to Schema.string(description = "Concise 1-sentence reason for this font & style match"),
          )
      )
    Firebase.ai(backend = GenerativeBackend.googleAI())
      .generativeModel(
        modelName = "gemini-3.8-flash",
        generationConfig =
          generationConfig {
            temperature = 0.1f
            responseMimeType = "application/json"
            responseSchema = schema
          },
      )
  }

  suspend fun openEditableSessionFromUri(
    uri: Uri,
    password: String? = null,
  ): EditSessionSource =
    withContext(Dispatchers.IO) {
      runCatching {
        context.contentResolver.takePersistableUriPermission(
          uri,
          Intent.FLAG_GRANT_READ_URI_PERMISSION,
        )
      }

      val displayName = resolveDisplayName(uri) ?: "Document_${System.currentTimeMillis()}.pdf"
      val sessionDir = createSessionDir()
      val stagedRaw = File(sessionDir, "source_raw.pdf")
      val workingPdf = File(sessionDir, "working.pdf")

      try {
        context.contentResolver.openInputStream(uri)?.use { input ->
          FileOutputStream(stagedRaw).use { output -> input.copyTo(output) }
        } ?: throw IllegalStateException("Unable to read the selected PDF.")

        validatePdfHeader(stagedRaw)
        prepareWorkingCopy(
          rawSource = stagedRaw,
          workingPdf = workingPdf,
          sessionDir = sessionDir,
          displayName = displayName,
          sourceUriString = uri.toString(),
          managedPdfId = null,
          password = password,
          canAttemptDirectOverwrite = false,
        )
      } catch (t: Throwable) {
        if (stagedRaw.length() == 0L) sessionDir.deleteRecursively()
        throw t
      }
    }

  suspend fun openEditableSessionFromManagedPdf(
    pdf: ManagedPdfEntity,
    password: String? = null,
  ): EditSessionSource =
    withContext(Dispatchers.IO) {
      val sourceFile = File(pdf.filePath)
      require(sourceFile.exists()) { "PDF file could not be found." }
      val sessionDir = createSessionDir()
      val stagedRaw = File(sessionDir, "source_raw.pdf")
      val workingPdf = File(sessionDir, "working.pdf")
      sourceFile.copyTo(stagedRaw, overwrite = true)
      validatePdfHeader(stagedRaw)
      prepareWorkingCopy(
        rawSource = stagedRaw,
        workingPdf = workingPdf,
        sessionDir = sessionDir,
        displayName = pdf.displayName,
        sourceUriString = null,
        managedPdfId = pdf.id,
        password = password,
        canAttemptDirectOverwrite = true,
      )
    }

  suspend fun unlockExistingSession(
    session: EditSessionSource,
    password: String,
  ): EditSessionSource =
    withContext(Dispatchers.IO) {
      val rawSource = File(session.sessionDir, "source_raw.pdf")
      val workingPdf = File(session.sessionDir, "working.pdf")
      prepareWorkingCopy(
        rawSource = rawSource,
        workingPdf = workingPdf,
        sessionDir = session.sessionDir,
        displayName = session.displayName,
        sourceUriString = session.sourceUriString,
        managedPdfId = session.managedPdfId,
        password = password,
        canAttemptDirectOverwrite = session.canAttemptDirectOverwrite,
      )
    }

  private fun prepareWorkingCopy(
    rawSource: File,
    workingPdf: File,
    sessionDir: File,
    displayName: String,
    sourceUriString: String?,
    managedPdfId: Long?,
    password: String?,
    canAttemptDirectOverwrite: Boolean,
  ): EditSessionSource {
    PdfBoxInitializer.ensureInitialized(context)
    if (password.isNullOrEmpty()) {
      try {
        PDDocument.load(rawSource).use { doc ->
          if (doc.isEncrypted) {
            return EditSessionSource(
              sessionDir = sessionDir,
              workingPdf = workingPdf,
              displayName = displayName,
              sourceUriString = sourceUriString,
              managedPdfId = managedPdfId,
              unlockedPassword = null,
              originalPageCount = 0,
              isEncryptedLocked = true,
              canAttemptDirectOverwrite = canAttemptDirectOverwrite,
            )
          }
          val count = doc.numberOfPages
          rawSource.copyTo(workingPdf, overwrite = true)
          return EditSessionSource(
            sessionDir = sessionDir,
            workingPdf = workingPdf,
            displayName = displayName,
            sourceUriString = sourceUriString,
            managedPdfId = managedPdfId,
            unlockedPassword = null,
            originalPageCount = count,
            isEncryptedLocked = false,
            canAttemptDirectOverwrite = canAttemptDirectOverwrite,
          )
        }
      } catch (e: Throwable) {
        if (isPasswordFailure(e)) {
          return EditSessionSource(
            sessionDir = sessionDir,
            workingPdf = workingPdf,
            displayName = displayName,
            sourceUriString = sourceUriString,
            managedPdfId = managedPdfId,
            unlockedPassword = null,
            originalPageCount = 0,
            isEncryptedLocked = true,
            canAttemptDirectOverwrite = canAttemptDirectOverwrite,
          )
        }
        throw IllegalArgumentException("Unable to open this PDF (${e.localizedMessage ?: "corrupted file"}).")
      }
    }

    return try {
      PDDocument.load(rawSource, password).use { doc ->
        doc.isAllSecurityToBeRemoved = true
        val count = doc.numberOfPages
        doc.save(workingPdf)
        EditSessionSource(
          sessionDir = sessionDir,
          workingPdf = workingPdf,
          displayName = displayName,
          sourceUriString = sourceUriString,
          managedPdfId = managedPdfId,
          unlockedPassword = password,
          originalPageCount = count,
          isEncryptedLocked = false,
          canAttemptDirectOverwrite = canAttemptDirectOverwrite,
        )
      }
    } catch (e: Throwable) {
      if (isPasswordFailure(e)) {
        throw IllegalStateException("Incorrect password for \"${displayName}\".")
      }
      throw IllegalStateException("Failed to decrypt PDF: ${e.localizedMessage ?: "invalid password"}")
    }
  }

  fun cleanupSession(sessionDir: File?) {
    runCatching {
      if (sessionDir != null && sessionDir.exists()) {
        sessionDir.deleteRecursively()
      }
    }
  }

  suspend fun stageImageToSession(sessionDir: File, uri: Uri): Pair<File, Float> =
    withContext(Dispatchers.IO) {
      val assetsDir = File(sessionDir, "assets").apply { mkdirs() }
      val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      context.contentResolver.openInputStream(uri)?.use { input ->
        BitmapFactory.decodeStream(input, null, bounds)
      }
      require(bounds.outWidth > 0 && bounds.outHeight > 0) { "Unsupported or unreadable image selected." }
      var sample = 1
      val maxSide = max(bounds.outWidth, bounds.outHeight)
      while (maxSide / sample > 1600) sample *= 2
      val decoded =
        context.contentResolver.openInputStream(uri)?.use { input ->
          BitmapFactory.decodeStream(input, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: throw IllegalStateException("Could not load selected image.")

      val outFile = File(assetsDir, "img_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.png")
      try {
        FileOutputStream(outFile).use { fos ->
          decoded.compress(Bitmap.CompressFormat.PNG, 95, fos)
        }
        val aspect = decoded.width.toFloat() / decoded.height.coerceAtLeast(1)
        outFile to aspect.coerceIn(0.2f, 5f)
      } finally {
        decoded.recycle()
      }
    }

  suspend fun saveSignatureAsset(sessionDir: File, bitmap: Bitmap): File =
    withContext(Dispatchers.IO) {
      val assetsDir = File(sessionDir, "assets").apply { mkdirs() }
      val outFile = File(assetsDir, "sig_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.png")
      FileOutputStream(outFile).use { fos ->
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
      }
      outFile
    }

  /**
   * Renders a single page spec (existing PDF page, blank page, or image page) for editor display.
   * Overlay layers are drawn interactively in Compose on top of this base bitmap.
   */
  suspend fun renderBasePageBitmap(
    workingPdf: File,
    pageSpec: EditorPageSpec,
    targetWidthPx: Int = 1200,
  ): Bitmap? =
    withContext(Dispatchers.IO) {
      coroutineContext.ensureActive()
      if (pageSpec.isBlankPage) {
        val portrait = (pageSpec.rotationDeltaDegrees % 180 + 180) % 180 == 0
        val w = if (portrait) targetWidthPx.coerceIn(480, 1400) else (targetWidthPx * 1.414f).toInt().coerceIn(600, 1600)
        val h = if (portrait) (w * 1.414f).toInt() else (w / 1.414f).toInt()
        return@withContext Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
          Canvas(this).drawColor(Color.WHITE)
        }
      }

      if (pageSpec.isImagePage) {
        val imgFile = pageSpec.insertedImagePath?.let(::File)
        if (imgFile != null && imgFile.exists()) {
          val bmp = decodeDownsampledBitmap(imgFile, targetWidthPx) ?: return@withContext null
          val portrait = (pageSpec.rotationDeltaDegrees % 180 + 180) % 180 == 0
          val pageW = if (portrait) targetWidthPx.coerceIn(480, 1400) else (targetWidthPx * 1.414f).toInt().coerceIn(600, 1600)
          val pageH = if (portrait) (pageW * 1.414f).toInt() else (pageW / 1.414f).toInt()
          val pageBmp = Bitmap.createBitmap(pageW, pageH, Bitmap.Config.ARGB_8888)
          val canvas = Canvas(pageBmp)
          canvas.drawColor(Color.WHITE)
          val rotated = rotateBitmap(bmp, pageSpec.rotationDeltaDegrees)
          val margin = pageW * 0.05f
          val availW = pageW - margin * 2f
          val availH = pageH - margin * 2f
          val scale = min(availW / rotated.width.coerceAtLeast(1), availH / rotated.height.coerceAtLeast(1))
          val dw = (rotated.width * scale).toInt()
          val dh = (rotated.height * scale).toInt()
          val left = (pageW - dw) / 2
          val top = (pageH - dh) / 2
          canvas.drawBitmap(rotated, null, Rect(left, top, left + dw, top + dh), null)
          if (rotated !== bmp) rotated.recycle()
          bmp.recycle()
          return@withContext pageBmp
        }
      }

      val origIdx = pageSpec.originalPageIndex ?: return@withContext null
      if (!workingPdf.exists()) return@withContext null
      val rendered =
        runCatching {
          ParcelFileDescriptor.open(workingPdf, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
              if (origIdx !in 0 until renderer.pageCount) return@use null
              renderer.openPage(origIdx).use { page ->
                val scale = targetWidthPx.toFloat() / page.width.coerceAtLeast(1)
                val w = (page.width * scale).toInt().coerceIn(240, 2200)
                val h = (page.height * scale).toInt().coerceIn(240, 3000)
                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                Canvas(bmp).drawColor(Color.WHITE)
                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                bmp
              }
            }
          }
        }.getOrNull() ?: return@withContext null

      val rot = ((pageSpec.rotationDeltaDegrees % 360) + 360) % 360
      if (rot == 0) return@withContext rendered
      val rotated = rotateBitmap(rendered, rot)
      if (rotated !== rendered) rendered.recycle()
      rotated
    }

  /**
   * Genuine PDF text extraction via PDFBox PDFTextStripper & TextPosition bounding coordinates.
   */
  suspend fun extractTextSpans(
    workingPdf: File,
    originalPageIndex: Int?,
    rotationDeltaDegrees: Int = 0,
  ): List<PdfTextSpanElement> =
    withContext(Dispatchers.IO) {
      if (originalPageIndex == null || !workingPdf.exists()) return@withContext emptyList()
      coroutineContext.ensureActive()
      PdfBoxInitializer.ensureInitialized(context)
      runCatching {
        PDDocument.load(workingPdf).use { doc ->
          if (originalPageIndex !in 0 until doc.numberOfPages) return@use emptyList()
          val page = doc.getPage(originalPageIndex)
          val crop = page.cropBox ?: page.mediaBox ?: PDRectangle.A4
          val pageRot = ((page.rotation % 360) + 360) % 360
          val visualW = if (pageRot == 90 || pageRot == 270) crop.height else crop.width
          val visualH = if (pageRot == 90 || pageRot == 270) crop.width else crop.height
          if (visualW <= 1f || visualH <= 1f) return@use emptyList()

          val collected = mutableListOf<PdfTextSpanElement>()
          val stripper =
            object : PDFTextStripper() {
              override fun writeString(
                text: String?,
                textPositions: MutableList<TextPosition>?,
              ) {
                val clean = text?.trim().orEmpty()
                if (clean.isEmpty() || textPositions.isNullOrEmpty()) return
                var minX = Float.MAX_VALUE
                var minY = Float.MAX_VALUE
                var maxX = 0f
                var maxY = 0f
                textPositions.forEach { tp ->
                  val x1 = tp.xDirAdj
                  val x2 = tp.xDirAdj + tp.widthDirAdj
                  val h = tp.heightDir.coerceAtLeast(tp.fontSizeInPt * 0.7f).coerceAtLeast(4f)
                  val yTop = tp.yDirAdj - h
                  val yBottom = tp.yDirAdj + h * 0.22f
                  minX = min(minX, x1)
                  maxX = max(maxX, x2)
                  minY = min(minY, yTop)
                  maxY = max(maxY, yBottom)
                }
                if (maxX <= minX || maxY <= minY) return
                val l0 = (minX / visualW).coerceIn(0f, 0.99f)
                val t0 = (minY / visualH).coerceIn(0f, 0.99f)
                val r0 = (maxX / visualW).coerceIn((l0 + 0.01f).coerceAtMost(1f), 1f)
                val b0 = (maxY / visualH).coerceIn((t0 + 0.01f).coerceAtMost(1f), 1f)

                val (rl, rt, rr, rb) = rotateNormalizedRect(l0, t0, r0, b0, rotationDeltaDegrees)
                val samplePos = textPositions.first()
                collected.add(
                  PdfTextSpanElement(
                    id = "span_${originalPageIndex}_${collected.size}",
                    pageIndex = originalPageIndex,
                    text = clean,
                    normLeft = rl,
                    normTop = rt,
                    normRight = rr,
                    normBottom = rb,
                    fontName = samplePos.font?.name.orEmpty(),
                    fontSizePt = samplePos.fontSizeInPt.coerceIn(6f, 72f),
                  )
                )
              }
            }.apply {
              sortByPosition = true
              startPage = originalPageIndex + 1
              endPage = originalPageIndex + 1
            }

          stripper.getText(doc)
          collected.take(260)
        }
      }.getOrDefault(emptyList())
    }

  /** Samples the page background and nearby foreground text color around a normalized rect. */
  fun sampleRegionColors(
    pageBitmap: Bitmap,
    normLeft: Float,
    normTop: Float,
    normRight: Float,
    normBottom: Float,
  ): Pair<Int, Int> {
    val w = pageBitmap.width
    val h = pageBitmap.height
    if (w < 8 || h < 8) return Color.WHITE to Color.parseColor("#111827")

    val left = (normLeft * w).toInt().coerceIn(0, w - 2)
    val top = (normTop * h).toInt().coerceIn(0, h - 2)
    val right = (normRight * w).toInt().coerceIn(left + 1, w - 1)
    val bottom = (normBottom * h).toInt().coerceIn(top + 1, h - 1)

    // Sample a thin 4px ring outside the box for background color
    val padX = max(4, (w * 0.012f).toInt())
    val padY = max(4, (h * 0.010f).toInt())
    val bgSamples = mutableListOf<Int>()
    val ringLeft = (left - padX).coerceAtLeast(0)
    val ringRight = (right + padX).coerceAtMost(w - 1)
    val ringTop = (top - padY).coerceAtLeast(0)
    val ringBottom = (bottom + padY).coerceAtMost(h - 1)

    for (x in ringLeft..ringRight step max(1, (ringRight - ringLeft) / 14)) {
      bgSamples.add(pageBitmap.getPixel(x, ringTop))
      bgSamples.add(pageBitmap.getPixel(x, ringBottom))
    }
    val bgColor =
      if (bgSamples.isNotEmpty()) {
        // Pick pixel closest to brightest quartile so stray edge strokes don't tint background
        bgSamples.sortedBy { lum(it) }[(bgSamples.size * 0.75f).toInt().coerceIn(0, bgSamples.lastIndex)]
      } else {
        Color.WHITE
      }

    // Sample interior for ink color contrasting most against bgColor
    val bgLum = lum(bgColor)
    var bestInk = if (bgLum > 0.5f) Color.parseColor("#111827") else Color.WHITE
    var maxContrast = 0.14f
    val stepX = max(1, (right - left) / 12)
    val stepY = max(1, (bottom - top) / 8)
    var y = top
    while (y <= bottom) {
      var x = left
      while (x <= right) {
        val px = pageBitmap.getPixel(x, y)
        val diff = abs(lum(px) - bgLum)
        if (diff > maxContrast) {
          maxContrast = diff
          bestInk = px
        }
        x += stepX
      }
      y += stepY
    }

    return bgColor to bestInk
  }

  /**
   * AI Font Matching using existing Firebase AI Logic (gemini-3.8-flash) when online,
   * combined with local pixel/font-metadata heuristics as fallback or offline aid.
   */
  suspend fun matchFontForRegion(
    pageBitmap: Bitmap?,
    normLeft: Float,
    normTop: Float,
    normRight: Float,
    normBottom: Float,
    extractedSpan: PdfTextSpanElement?,
    isOnline: Boolean,
  ): AiFontMatchSuggestion =
    withContext(Dispatchers.IO) {
      val fallback = heuristicFontMatch(pageBitmap, normLeft, normTop, normRight, normBottom, extractedSpan)
      if (!isOnline || pageBitmap == null) {
        return@withContext fallback
      }

      val crop = cropContextBitmap(pageBitmap, normLeft, normTop, normRight, normBottom)
      try {
        val metadataHint =
          if (extractedSpan != null) {
            "Extracted PDF span text: \"${extractedSpan.text.take(100)}\", PDF font name: \"${extractedSpan.fontName}\", font size: ${extractedSpan.fontSizePt}pt."
          } else {
            "No extracted span selected; inspect nearby printed or handwritten text inside this cropped region."
          }
        val prompt =
          """
          Analyze the typography and colors inside this cropped PDF region for font matching.
          $metadataHint
          Identify the closest font style from [SANS, SERIF, MONO, HANDWRITING, SKETCH, TYPEWRITER],
          readable font size in sp (9..42), exact text ink hex color, bold/italic weight, paragraph alignment,
          letter spacing em (-0.04..0.15), and background fill hex color behind the text.
          Provide a short 1-sentence confidence_note describing what nearby text looks like.
          """.trimIndent()

        val response =
          withTimeout(35_000L) {
            fontMatchModel.generateContent(
              content {
                image(crop)
                text(prompt)
              }
            )
          }
        val raw = response.text.orEmpty().trim()
        if (raw.isBlank()) return@withContext fallback
        val json = JSONObject(raw)
        val parsedFamily =
          runCatching { EditorFontFamily.valueOf(json.optString("font_family", fallback.fontFamily.name)) }
            .getOrDefault(fallback.fontFamily)
        val parsedAlign =
          runCatching { EditorTextAlignment.valueOf(json.optString("alignment", fallback.alignment.name)) }
            .getOrDefault(fallback.alignment)
        val inkColor = parseHexSafe(json.optString("color_hex"), fallback.colorArgb)
        val bgColor = parseHexSafe(json.optString("background_color_hex"), fallback.backgroundColorArgb)

        AiFontMatchSuggestion(
          fontFamily = parsedFamily,
          fontSizeSp = json.optDouble("font_size_sp", fallback.fontSizeSp.toDouble()).toFloat().coerceIn(9f, 44f),
          colorArgb = inkColor,
          isBold = json.optBoolean("is_bold", fallback.isBold),
          isItalic = json.optBoolean("is_italic", fallback.isItalic),
          alignment = parsedAlign,
          letterSpacingEm = json.optDouble("letter_spacing_em", 0.0).toFloat().coerceIn(-0.04f, 0.16f),
          backgroundColorArgb = bgColor,
          confidenceNote = json.optString("confidence_note", "Matched font style and colors from page context."),
          usedCloudAi = true,
        )
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e("PdfEditorEngine", "AI Font Match fallback triggered", e)
        fallback.copy(
          confidenceNote = "Cloud AI unavailable (${e.localizedMessage ?: "timeout"}); applied local font & color match.",
          usedCloudAi = false,
        )
      } finally {
        if (!crop.isRecycled) crop.recycle()
      }
    }

  fun heuristicFontMatch(
    pageBitmap: Bitmap?,
    normLeft: Float,
    normTop: Float,
    normRight: Float,
    normBottom: Float,
    extractedSpan: PdfTextSpanElement?,
  ): AiFontMatchSuggestion {
    val (bgColor, inkColor) =
      if (pageBitmap != null) sampleRegionColors(pageBitmap, normLeft, normTop, normRight, normBottom)
      else Color.WHITE to Color.parseColor("#111827")
    val fontName = extractedSpan?.fontName?.lowercase().orEmpty()
    val family =
      when {
        "courier" in fontName || "mono" in fontName || "consola" in fontName -> EditorFontFamily.MONO
        "times" in fontName || "serif" in fontName || "georgia" in fontName || "garamond" in fontName -> EditorFontFamily.SERIF
        "script" in fontName || "hand" in fontName || "kalam" in fontName -> EditorFontFamily.HANDWRITING
        else -> EditorFontFamily.SANS
      }
    val bold = "bold" in fontName || "black" in fontName || "heavy" in fontName || "semibold" in fontName
    val italic = "italic" in fontName || "oblique" in fontName
    val sizeSp = (extractedSpan?.fontSizePt ?: 14f).coerceIn(9f, 40f)
    val note =
      if (extractedSpan != null && fontName.isNotBlank()) {
        "Matched from PDF font \"${extractedSpan.fontName.substringAfter('+')}\" (${sizeSp.toInt()}pt) and local contrast."
      } else {
        "Matched text & background colors locally from page pixels."
      }
    return AiFontMatchSuggestion(
      fontFamily = family,
      fontSizeSp = sizeSp,
      colorArgb = inkColor,
      isBold = bold,
      isItalic = italic,
      alignment = EditorTextAlignment.LEFT,
      letterSpacingEm = 0f,
      backgroundColorArgb = bgColor,
      confidenceNote = note,
      usedCloudAi = false,
    )
  }

  /**
   * Compiles the final edited PDF safely into a temp staging file first before replacing outputFile.
   * Pages with RedactionLayers are permanently flattened so underlying PDF text/vectors inside redacted
   * regions cannot be extracted or unmasked.
   */
  suspend fun buildEditedPdf(
    session: EditSessionSource,
    pages: List<EditorPageSpec>,
    outputFile: File,
    onProgress: (Float, String) -> Unit = { _, _ -> },
  ): File =
    withContext(Dispatchers.IO) {
      require(pages.isNotEmpty()) { "Document must keep at least one page." }
      PdfBoxInitializer.ensureInitialized(context)
      outputFile.parentFile?.mkdirs()
      val stagedOut = File.createTempFile("edit_build_", ".pdf", session.sessionDir)

      try {
        PDDocument.load(session.workingPdf).use { srcDoc ->
          PDDocument().use { outDoc ->
            pages.forEachIndexed { outIdx, pageSpec ->
              coroutineContext.ensureActive()
              val progress = (outIdx.toFloat() / pages.size.coerceAtLeast(1)).coerceIn(0f, 0.95f)
              onProgress(progress, "Rendering page ${outIdx + 1} of ${pages.size}...")

              val outPage: PDPage
              val uprightVisualRotation: Int

              when {
                pageSpec.originalPageIndex != null -> {
                  val origIdx = pageSpec.originalPageIndex
                  require(origIdx in 0 until srcDoc.numberOfPages) { "Invalid page reference." }
                  if (pageSpec.hasRedactions) {
                    // Permanent redaction: rasterize page + opaque redaction boxes to destroy underlying text
                    val flatBmp = renderBasePageBitmap(session.workingPdf, pageSpec, targetWidthPx = 1650)
                      ?: throw IllegalStateException("Failed to rasterize page ${outIdx + 1} for redaction.")
                    try {
                      val canvas = Canvas(flatBmp)
                      val redPaint = Paint().apply { style = Paint.Style.FILL }
                      pageSpec.layers.filterIsInstance<PdfEditLayer.RedactionLayer>().forEach { red ->
                        redPaint.color = red.fillColorArgb
                        val l = min(red.normLeft, red.normRight) * flatBmp.width
                        val t = min(red.normTop, red.normBottom) * flatBmp.height
                        val r = max(red.normLeft, red.normRight) * flatBmp.width
                        val b = max(red.normTop, red.normBottom) * flatBmp.height
                        canvas.drawRect(l, t, r, b, redPaint)
                      }

                      val srcBox = srcDoc.getPage(origIdx).mediaBox ?: PDRectangle.A4
                      val totalRot = ((srcDoc.getPage(origIdx).rotation + pageSpec.rotationDeltaDegrees) % 360 + 360) % 360
                      val visualW = if (totalRot == 90 || totalRot == 270) srcBox.height else srcBox.width
                      val visualH = if (totalRot == 90 || totalRot == 270) srcBox.width else srcBox.height
                      outPage = PDPage(PDRectangle(visualW, visualH))
                      outDoc.addPage(outPage)
                      val pdImg = JPEGFactory.createFromImage(outDoc, flatBmp, 0.92f)
                      PDPageContentStream(outDoc, outPage).use { s ->
                        s.drawImage(pdImg, 0f, 0f, visualW, visualH)
                      }
                      uprightVisualRotation = 0
                    } finally {
                      flatBmp.recycle()
                    }
                  } else {
                    val imported = outDoc.importPage(srcDoc.getPage(origIdx))
                    val normalizedRot = ((imported.rotation + pageSpec.rotationDeltaDegrees) % 360 + 360) % 360
                    imported.rotation = normalizedRot
                    outPage = imported
                    uprightVisualRotation = normalizedRot
                  }
                }

                pageSpec.isImagePage -> {
                  val portrait = (pageSpec.rotationDeltaDegrees % 180 + 180) % 180 == 0
                  val rect =
                    if (portrait) PDRectangle.A4
                    else PDRectangle(PDRectangle.A4.height, PDRectangle.A4.width)
                  outPage = PDPage(rect)
                  outDoc.addPage(outPage)
                  val imgFile = pageSpec.insertedImagePath?.let(::File)
                  if (imgFile != null && imgFile.exists()) {
                    val raw = decodeDownsampledBitmap(imgFile, 1800)
                    if (raw != null) {
                      val rotBmp = rotateBitmap(raw, pageSpec.rotationDeltaDegrees)
                      try {
                        val pdImg = JPEGFactory.createFromImage(outDoc, rotBmp, 0.90f)
                        val margin = 24f
                        val availW = rect.width - margin * 2f
                        val availH = rect.height - margin * 2f
                        val scale = min(availW / pdImg.width, availH / pdImg.height)
                        val dw = pdImg.width * scale
                        val dh = pdImg.height * scale
                        PDPageContentStream(outDoc, outPage).use { s ->
                          s.drawImage(pdImg, (rect.width - dw) / 2f, (rect.height - dh) / 2f, dw, dh)
                        }
                      } finally {
                        if (rotBmp !== raw) rotBmp.recycle()
                        raw.recycle()
                      }
                    }
                  }
                  uprightVisualRotation = 0
                }

                else -> {
                  val portrait = (pageSpec.rotationDeltaDegrees % 180 + 180) % 180 == 0
                  val rect =
                    if (portrait) PDRectangle.A4
                    else PDRectangle(PDRectangle.A4.height, PDRectangle.A4.width)
                  outPage = PDPage(rect)
                  outDoc.addPage(outPage)
                  uprightVisualRotation = 0
                }
              }

              // Draw remaining non-redaction layers onto outPage in upright screen coordinates
              val nonRedactions = pageSpec.layers.filterNot { it is PdfEditLayer.RedactionLayer }
              if (nonRedactions.isNotEmpty()) {
                val box = outPage.cropBox ?: outPage.mediaBox ?: PDRectangle.A4
                val isRotated = uprightVisualRotation == 90 || uprightVisualRotation == 270
                val visualW = if (isRotated) box.height else box.width
                val visualH = if (isRotated) box.width else box.height

                PDPageContentStream(
                  outDoc,
                  outPage,
                  PDPageContentStream.AppendMode.APPEND,
                  true,
                  true,
                ).use { stream ->
                  stream.saveGraphicsState()
                  stream.transform(buildUprightMatrix(box, uprightVisualRotation))
                  nonRedactions.forEach { layer ->
                    drawLayerToStream(outDoc, stream, layer, visualW, visualH)
                  }
                  stream.restoreGraphicsState()
                }
              }
            }

            onProgress(0.98f, "Finalizing PDF...")
            outDoc.save(stagedOut)
          }
        }
        stagedOut.copyTo(outputFile, overwrite = true)
        onProgress(1f, "Done")
        outputFile
      } finally {
        stagedOut.delete()
      }
    }

  suspend fun copyPdfToUri(sourceFile: File, destinationUri: Uri) =
    withContext(Dispatchers.IO) {
      context.contentResolver.openOutputStream(destinationUri, "w")?.use { out ->
        sourceFile.inputStream().use { input -> input.copyTo(out) }
      } ?: throw IllegalStateException("Could not write to selected destination.")
    }

  private fun drawLayerToStream(
    doc: PDDocument,
    stream: PDPageContentStream,
    layer: PdfEditLayer,
    visualW: Float,
    visualH: Float,
  ) {
    when (layer) {
      is PdfEditLayer.MarkupLayer -> {
        val l = min(layer.normLeft, layer.normRight).coerceIn(0f, 1f) * visualW
        val r = max(layer.normLeft, layer.normRight).coerceIn(0f, 1f) * visualW
        val topY = (1f - min(layer.normTop, layer.normBottom).coerceIn(0f, 1f)) * visualH
        val botY = (1f - max(layer.normTop, layer.normBottom).coerceIn(0f, 1f)) * visualH
        val w = (r - l).coerceAtLeast(8f)
        val h = (topY - botY).coerceAtLeast(6f)
        stream.saveGraphicsState()
        when (layer.markupType) {
          TextMarkupType.HIGHLIGHT -> {
            val gs = PDExtendedGraphicsState().apply { nonStrokingAlphaConstant = 0.36f }
            stream.setGraphicsStateParameters(gs)
            setNonStrokingArgb(stream, layer.colorArgb)
            stream.addRect(l, botY, w, h)
            stream.fill()
          }
          TextMarkupType.UNDERLINE -> {
            setStrokingArgb(stream, layer.colorArgb)
            stream.setLineWidth(2.2f)
            stream.moveTo(l, botY)
            stream.lineTo(l + w, botY)
            stream.stroke()
          }
          TextMarkupType.STRIKETHROUGH -> {
            setStrokingArgb(stream, layer.colorArgb)
            stream.setLineWidth(2.2f)
            val midY = botY + h * 0.5f
            stream.moveTo(l, midY)
            stream.lineTo(l + w, midY)
            stream.stroke()
          }
        }
        stream.restoreGraphicsState()
      }

      is PdfEditLayer.ShapeLayer -> {
        val x1 = layer.startNormX.coerceIn(0f, 1f) * visualW
        val x2 = layer.endNormX.coerceIn(0f, 1f) * visualW
        val y1 = (1f - layer.startNormY.coerceIn(0f, 1f)) * visualH
        val y2 = (1f - layer.endNormY.coerceIn(0f, 1f)) * visualH
        val minX = min(x1, x2)
        val maxX = max(x1, x2)
        val minY = min(y1, y2)
        val maxY = max(y1, y2)
        val w = (maxX - minX).coerceAtLeast(8f)
        val h = (maxY - minY).coerceAtLeast(8f)

        stream.saveGraphicsState()
        stream.setLineCapStyle(1)
        stream.setLineJoinStyle(1)
        stream.setLineWidth(layer.strokeWidthPt.coerceIn(1f, 18f))
        setStrokingArgb(stream, layer.strokeColorArgb)
        layer.fillColorArgb?.let { fill ->
          val gs = PDExtendedGraphicsState().apply { nonStrokingAlphaConstant = Color.alpha(fill) / 255f }
          stream.setGraphicsStateParameters(gs)
          setNonStrokingArgb(stream, fill)
        }

        when (layer.shapeType) {
          PdfShapeType.RECTANGLE -> {
            stream.addRect(minX, minY, w, h)
            if (layer.fillColorArgb != null) stream.fillAndStroke() else stream.stroke()
          }
          PdfShapeType.CIRCLE -> {
            val rx = w / 2f
            val ry = h / 2f
            val cx = minX + rx
            val cy = minY + ry
            val k = 0.5522848f
            stream.moveTo(cx + rx, cy)
            stream.curveTo(cx + rx, cy + k * ry, cx + k * rx, cy + ry, cx, cy + ry)
            stream.curveTo(cx - k * rx, cy + ry, cx - rx, cy + k * ry, cx - rx, cy)
            stream.curveTo(cx - rx, cy - k * ry, cx - k * rx, cy - ry, cx, cy - ry)
            stream.curveTo(cx + k * rx, cy - ry, cx + rx, cy - k * ry, cx + rx, cy)
            stream.closePath()
            if (layer.fillColorArgb != null) stream.fillAndStroke() else stream.stroke()
          }
          PdfShapeType.LINE -> {
            stream.moveTo(x1, y1)
            stream.lineTo(x2, y2)
            stream.stroke()
          }
          PdfShapeType.ARROW -> {
            stream.moveTo(x1, y1)
            stream.lineTo(x2, y2)
            stream.stroke()
            val angle = atan2((y2 - y1).toDouble(), (x2 - x1).toDouble())
            val headLen = (layer.strokeWidthPt * 4.5f).coerceIn(10f, 26f)
            val wing1X = (x2 - headLen * cos(angle - Math.PI / 6.0)).toFloat()
            val wing1Y = (y2 - headLen * sin(angle - Math.PI / 6.0)).toFloat()
            val wing2X = (x2 - headLen * cos(angle + Math.PI / 6.0)).toFloat()
            val wing2Y = (y2 - headLen * sin(angle + Math.PI / 6.0)).toFloat()
            stream.moveTo(wing1X, wing1Y)
            stream.lineTo(x2, y2)
            stream.lineTo(wing2X, wing2Y)
            stream.stroke()
          }
        }
        stream.restoreGraphicsState()
      }

      is PdfEditLayer.DoodleLayer -> {
        stream.saveGraphicsState()
        stream.setLineCapStyle(1)
        stream.setLineJoinStyle(1)
        layer.strokes.forEach { stroke ->
          if (stroke.normalizedPoints.size < 2) return@forEach
          setStrokingArgb(stream, stroke.argbColor)
          stream.setLineWidth(stroke.strokeWidthPt.coerceIn(1f, 20f))
          val first = stroke.normalizedPoints.first()
          stream.moveTo(first.first * visualW, (1f - first.second) * visualH)
          for (i in 1 until stroke.normalizedPoints.size) {
            val pt = stroke.normalizedPoints[i]
            stream.lineTo(pt.first * visualW, (1f - pt.second) * visualH)
          }
          stream.stroke()
        }
        stream.restoreGraphicsState()
      }

      is PdfEditLayer.TextLayer -> {
        val textContent = layer.text.ifBlank { return }
        val drawW = (layer.widthFraction.coerceIn(0.12f, 0.95f) * visualW)
        val scale = 3f
        val bmpW = (drawW * scale).toInt().coerceIn(80, 2600)
        val padPx = if (layer.isBoxed) layer.paddingDp * scale * 0.9f else 4f * scale
        val availTextW = (bmpW - padPx * 2f).toInt().coerceAtLeast(24)

        val paint =
          TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = layer.colorArgb
            textSize = layer.fontSizeSp * scale * (visualW / 595f).coerceIn(0.65f, 1.8f)
            typeface = resolveAndroidTypeface(context, layer.fontFamily, layer.isBold, layer.isItalic)
            letterSpacing = layer.letterSpacingEm.coerceIn(-0.08f, 0.3f)
          }
        val align =
          when (layer.alignment) {
            EditorTextAlignment.LEFT -> Layout.Alignment.ALIGN_NORMAL
            EditorTextAlignment.CENTER -> Layout.Alignment.ALIGN_CENTER
            EditorTextAlignment.RIGHT -> Layout.Alignment.ALIGN_OPPOSITE
          }
        val staticLayout =
          StaticLayout.Builder.obtain(textContent, 0, textContent.length, paint, availTextW)
            .setAlignment(align)
            .setLineSpacing(0f, layer.lineHeightMultiplier.coerceIn(0.8f, 2.5f))
            .setIncludePad(false)
            .build()

        val textH = staticLayout.height.toFloat()
        val hintH = (layer.heightFractionHint * visualH * scale)
        val rawBmpH = max(textH + padPx * 2f, if (layer.isReplacementMask || layer.isBoxed) hintH else 0f)
        val bmpH = rawBmpH.toInt().coerceIn(24, 2400)

        val rawBmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(rawBmp)

        if (layer.isReplacementMask && layer.coverColorArgb != null) {
          canvas.drawColor(layer.coverColorArgb)
        }
        if (layer.isBoxed) {
          layer.boxFillColorArgb?.let { fill ->
            val fillPaint = Paint().apply { color = fill; style = Paint.Style.FILL }
            canvas.drawRect(0f, 0f, bmpW.toFloat(), bmpH.toFloat(), fillPaint)
          }
          layer.boxBorderColorArgb?.let { border ->
            val strokePaint =
              Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = border
                style = Paint.Style.STROKE
                strokeWidth = 1.6f * scale
              }
            canvas.drawRect(scale, scale, bmpW - scale, bmpH - scale, strokePaint)
          }
        }

        canvas.save()
        canvas.translate(padPx, padPx)
        staticLayout.draw(canvas)
        canvas.restore()

        val finalBmp =
          if (abs(layer.rotationDegrees) >= 0.5f) {
            val mat = AndroidMatrix().apply { postRotate(layer.rotationDegrees) }
            Bitmap.createBitmap(rawBmp, 0, 0, rawBmp.width, rawBmp.height, mat, true).also {
              if (it !== rawBmp) rawBmp.recycle()
            }
          } else {
            rawBmp
          }

        try {
          val pdImg = LosslessFactory.createFromImage(doc, finalBmp)
          val ratio = finalBmp.height.toFloat() / finalBmp.width.coerceAtLeast(1)
          val outDrawW =
            if (abs(layer.rotationDegrees) >= 0.5f) {
              drawW * (finalBmp.width.toFloat() / bmpW.coerceAtLeast(1))
            } else {
              drawW
            }
          val outDrawH = outDrawW * ratio
          val x = (layer.normCenterX * visualW - outDrawW * 0.5f).coerceIn(0f, (visualW - outDrawW).coerceAtLeast(0f))
          val y = ((1f - layer.normCenterY) * visualH - outDrawH * 0.5f).coerceIn(0f, (visualH - outDrawH).coerceAtLeast(0f))
          stream.drawImage(pdImg, x, y, outDrawW, outDrawH)
        } finally {
          if (!finalBmp.isRecycled) finalBmp.recycle()
        }
      }

      is PdfEditLayer.ImageLayer -> {
        val file = File(layer.cachedImagePath)
        if (!file.exists()) return
        val raw = decodeDownsampledBitmap(file, 1600) ?: return
        val styled = applyOpacityAndRotation(raw, layer.opacity, layer.rotationDegrees)
        try {
          val pdImg = LosslessFactory.createFromImage(doc, styled)
          val drawW = layer.widthFraction.coerceIn(0.08f, 0.95f) * visualW
          val ratio = styled.height.toFloat() / styled.width.coerceAtLeast(1)
          val drawH = drawW * ratio
          val x = (layer.normCenterX * visualW - drawW * 0.5f).coerceIn(0f, (visualW - drawW).coerceAtLeast(0f))
          val y = ((1f - layer.normCenterY) * visualH - drawH * 0.5f).coerceIn(0f, (visualH - drawH).coerceAtLeast(0f))
          stream.drawImage(pdImg, x, y, drawW, drawH)
        } finally {
          if (styled !== raw && !styled.isRecycled) styled.recycle()
          if (!raw.isRecycled) raw.recycle()
        }
      }

      is PdfEditLayer.SignatureLayer -> {
        val file = File(layer.cachedSignaturePath)
        if (!file.exists()) return
        val original = BitmapFactory.decodeFile(file.absolutePath) ?: return
        val styled =
          AiSignatureEngine.renderStyledSignatureBitmap(
            originalSignature = original,
            inkColorInt = layer.inkColorArgb,
            autoContrast = layer.autoContrast,
            backgroundLuminance = layer.backgroundLuminance,
            opacity = layer.opacity,
            rotationDegrees = layer.rotationDegrees,
          )
        try {
          val pdImg = LosslessFactory.createFromImage(doc, styled)
          val drawW = layer.widthFraction.coerceIn(0.08f, 0.85f) * visualW
          val ratio = styled.height.toFloat() / styled.width.coerceAtLeast(1)
          val drawH = drawW * ratio
          val x = (layer.normCenterX * visualW - drawW * 0.5f).coerceIn(0f, (visualW - drawW).coerceAtLeast(0f))
          val y = ((1f - layer.normCenterY) * visualH - drawH * 0.5f).coerceIn(0f, (visualH - drawH).coerceAtLeast(0f))
          stream.drawImage(pdImg, x, y, drawW, drawH)
        } finally {
          if (styled !== original && !styled.isRecycled) styled.recycle()
          if (!original.isRecycled) original.recycle()
        }
      }

      is PdfEditLayer.RedactionLayer -> Unit
    }
  }

  private fun buildUprightMatrix(box: PDRectangle, rotation: Int): Matrix {
    val normRot = ((rotation % 360) + 360) % 360
    val ox = box.lowerLeftX
    val oy = box.lowerLeftY
    return when (normRot) {
      90 -> Matrix(0f, 1f, -1f, 0f, ox + box.width, oy)
      180 -> Matrix(-1f, 0f, 0f, -1f, ox + box.width, oy + box.height)
      270 -> Matrix(0f, -1f, 1f, 0f, ox, oy + box.height)
      else -> Matrix(1f, 0f, 0f, 1f, ox, oy)
    }
  }

  private fun applyOpacityAndRotation(source: Bitmap, opacity: Float, rotationDeg: Float): Bitmap {
    val alpha = (opacity.coerceIn(0.1f, 1f) * 255).toInt()
    val working =
      if (alpha < 254) {
        val out = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.alpha = alpha }
        Canvas(out).drawBitmap(source, 0f, 0f, paint)
        out
      } else {
        source
      }
    if (abs(rotationDeg) < 0.5f) return working
    val mat = AndroidMatrix().apply { postRotate(rotationDeg) }
    val rotated = Bitmap.createBitmap(working, 0, 0, working.width, working.height, mat, true)
    if (rotated !== working && working !== source) working.recycle()
    return rotated
  }

  private fun setStrokingArgb(stream: PDPageContentStream, argb: Int) {
    stream.setStrokingColor(Color.red(argb), Color.green(argb), Color.blue(argb))
  }

  private fun setNonStrokingArgb(stream: PDPageContentStream, argb: Int) {
    stream.setNonStrokingColor(Color.red(argb), Color.green(argb), Color.blue(argb))
  }

  private fun cropContextBitmap(
    source: Bitmap,
    normLeft: Float,
    normTop: Float,
    normRight: Float,
    normBottom: Float,
  ): Bitmap {
    val w = source.width
    val h = source.height
    val padX = 0.08f
    val padY = 0.06f
    val cl = ((min(normLeft, normRight) - padX).coerceIn(0f, 0.9f) * w).toInt()
    val ct = ((min(normTop, normBottom) - padY).coerceIn(0f, 0.9f) * h).toInt()
    val cr = ((max(normLeft, normRight) + padX).coerceIn(0.1f, 1f) * w).toInt()
    val cb = ((max(normTop, normBottom) + padY).coerceIn(0.1f, 1f) * h).toInt()
    val cw = (cr - cl).coerceIn(64, w - cl)
    val ch = (cb - ct).coerceIn(48, h - ct)
    return Bitmap.createBitmap(source, cl, ct, cw, ch)
  }

  private fun rotateNormalizedRect(
    l: Float,
    t: Float,
    r: Float,
    b: Float,
    rotDeg: Int,
  ): List<Float> {
    val normRot = ((rotDeg % 360) + 360) % 360
    if (normRot == 0) return listOf(l, t, r, b)
    val corners = listOf(l to t, r to t, l to b, r to b)
    val mapped =
      corners.map { (x, y) ->
        when (normRot) {
          90 -> (1f - y) to x
          180 -> (1f - x) to (1f - y)
          270 -> y to (1f - x)
          else -> x to y
        }
      }
    val nl = mapped.minOf { it.first }.coerceIn(0f, 0.99f)
    val nt = mapped.minOf { it.second }.coerceIn(0f, 0.99f)
    val nr = mapped.maxOf { it.first }.coerceIn((nl + 0.01f).coerceAtMost(1f), 1f)
    val nb = mapped.maxOf { it.second }.coerceIn((nt + 0.01f).coerceAtMost(1f), 1f)
    return listOf(nl, nt, nr, nb)
  }

  private fun rotateBitmap(bmp: Bitmap, degrees: Int): Bitmap {
    val norm = ((degrees % 360) + 360) % 360
    if (norm == 0) return bmp
    val m = AndroidMatrix().apply { postRotate(norm.toFloat()) }
    return Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
  }

  private fun decodeDownsampledBitmap(file: File, targetMaxPx: Int): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sample = 1
    val maxSide = max(bounds.outWidth, bounds.outHeight)
    while (maxSide / sample > targetMaxPx) sample *= 2
    return BitmapFactory.decodeFile(
      file.absolutePath,
      BitmapFactory.Options().apply { inSampleSize = sample },
    )
  }

  private fun validatePdfHeader(file: File) {
    val header = ByteArray(5)
    val read = file.inputStream().use { it.read(header) }
    val str = if (read > 0) String(header, 0, read, Charsets.US_ASCII) else ""
    if (!str.startsWith("%PDF-")) {
      throw IllegalArgumentException("Unsupported or corrupted file. Please select a valid PDF document.")
    }
  }

  private fun isPasswordFailure(t: Throwable): Boolean {
    val msg = t.message.orEmpty()
    return msg.contains("password", ignoreCase = true) ||
      msg.contains("decrypt", ignoreCase = true) ||
      msg.contains("InvalidPassword", ignoreCase = true) ||
      t.javaClass.simpleName.contains("InvalidPassword", ignoreCase = true)
  }

  private fun parseHexSafe(raw: String?, fallback: Int): Int {
    if (raw.isNullOrBlank()) return fallback
    val cleaned = raw.trim().let { if (it.startsWith("#")) it else "#$it" }
    return runCatching { Color.parseColor(cleaned) }.getOrDefault(fallback)
  }

  private fun lum(argb: Int): Float =
    (0.299f * Color.red(argb) + 0.587f * Color.green(argb) + 0.114f * Color.blue(argb)) / 255f

  private fun resolveDisplayName(uri: Uri): String? {
    context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
      val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
      if (idx != -1 && cursor.moveToFirst()) return cursor.getString(idx)
    }
    return uri.lastPathSegment
  }

  private fun createSessionDir(): File =
    File(context.cacheDir, "edit_pdf_sessions/sess_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}")
      .apply { mkdirs() }
}
