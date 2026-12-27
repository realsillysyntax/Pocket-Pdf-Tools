package com.example.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.media.ExifInterface
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.annotation.VisibleForTesting
import com.example.R
import com.example.perf.DevicePerformanceTier
import com.example.perf.PdfBoxInitializer
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType0Font
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.coroutines.cancellation.CancellationException
import kotlin.coroutines.coroutineContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

enum class OcrMode(val label: String) {
  AUTO("Auto"),
  OFFLINE_ENGLISH("Offline (English)"),
  ONLINE_MULTILINGUAL("Online (Multilingual)"),
}

data class OcrLanguage(
  val code: String,
  val name: String,
  val nativeName: String,
  val supportsOffline: Boolean = false,
  val isAutoDetect: Boolean = false,
  val isRtl: Boolean = false,
)

data class OcrPageResult(
  val pageIndex: Int,
  val text: String,
  val detectedLanguage: String,
  val usedOnline: Boolean,
)

data class OcrBatchResult(
  val pages: List<OcrPageResult>,
  val combinedText: String,
  val detectedLanguage: String,
  val usedOnline: Boolean,
)

object PhotoOcrEngine {

  @VisibleForTesting
  internal var offlineRecognizerOverride: (suspend (Bitmap, Int) -> OcrPageResult)? = null

  private val onlineOcrModel by lazy {
    Firebase.ai(backend = GenerativeBackend.googleAI())
      .generativeModel(
        modelName = "gemini-3.8-flash",
        generationConfig =
          generationConfig {
            temperature = 0.0f
            responseMimeType = "application/json"
          },
      )
  }

  val supportedLanguages: List<OcrLanguage> =
    listOf(
      OcrLanguage("auto", "Auto Detect", "Auto", supportsOffline = false, isAutoDetect = true),
      OcrLanguage("en", "English", "English", supportsOffline = true),
      OcrLanguage("bn", "Bengali", "বাংলা"),
      OcrLanguage("hi", "Hindi", "हिन्दी"),
      OcrLanguage("ur", "Urdu", "اردو", isRtl = true),
      OcrLanguage("ar", "Arabic", "العربية", isRtl = true),
      OcrLanguage("zh-CN", "Chinese (Simplified)", "简体中文"),
      OcrLanguage("zh-TW", "Chinese (Traditional)", "繁體中文"),
      OcrLanguage("ja", "Japanese", "日本語"),
      OcrLanguage("ko", "Korean", "한국어"),
      OcrLanguage("es", "Spanish", "Español"),
      OcrLanguage("fr", "French", "Français"),
      OcrLanguage("de", "German", "Deutsch"),
      OcrLanguage("pt", "Portuguese", "Português"),
      OcrLanguage("ru", "Russian", "Русский"),
      OcrLanguage("it", "Italian", "Italiano"),
      OcrLanguage("tr", "Turkish", "Türkçe"),
      OcrLanguage("th", "Thai", "ไทย"),
      OcrLanguage("vi", "Vietnamese", "Tiếng Việt"),
      OcrLanguage("id", "Indonesian", "Bahasa Indonesia"),
      OcrLanguage("nl", "Dutch", "Nederlands"),
      OcrLanguage("pl", "Polish", "Polski"),
      OcrLanguage("uk", "Ukrainian", "Українська"),
      OcrLanguage("fa", "Persian", "فارسی", isRtl = true),
      OcrLanguage("ta", "Tamil", "தமிழ்"),
      OcrLanguage("te", "Telugu", "తెలుగు"),
      OcrLanguage("mr", "Marathi", "मराठी"),
      OcrLanguage("gu", "Gujarati", "ગુજરાતી"),
      OcrLanguage("pa", "Punjabi", "ਪੰਜਾਬੀ"),
      OcrLanguage("ml", "Malayalam", "മലയാളം"),
      OcrLanguage("ms", "Malay", "Bahasa Melayu"),
      OcrLanguage("el", "Greek", "Ελληνικά"),
      OcrLanguage("he", "Hebrew", "עברית", isRtl = true),
      OcrLanguage("sv", "Swedish", "Svenska"),
    )

  fun shouldUseOnline(language: OcrLanguage, mode: OcrMode): Boolean {
    return when (mode) {
      OcrMode.OFFLINE_ENGLISH -> false
      OcrMode.ONLINE_MULTILINGUAL -> true
      OcrMode.AUTO -> !language.supportsOffline
    }
  }

  private fun validateOcrInputUri(context: Context, uri: Uri) {
    val appCtx = context.applicationContext
    com.example.security.UriBoundaryValidator.requireSafeUriOrAllowedInternalSubDir(
      context = appCtx,
      uri = uri,
      allowedInternalDirs = listOf(
        java.io.File(appCtx.filesDir, "ocr_projects"),
        java.io.File(appCtx.cacheDir, "scans"),
      ),
    )
  }

  private fun readExifOrientationMatrix(context: Context, uri: Uri): Matrix? {
    validateOcrInputUri(context, uri)
    val orientation =
      runCatching {
        context.contentResolver.openInputStream(uri)?.use { stream ->
          ExifInterface(stream).getAttributeInt(
            ExifInterface.TAG_ORIENTATION,
            ExifInterface.ORIENTATION_NORMAL,
          )
        }
      }.getOrNull() ?: return null

    return Matrix().apply {
      when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> postRotate(90f)
        ExifInterface.ORIENTATION_ROTATE_180 -> postRotate(180f)
        ExifInterface.ORIENTATION_ROTATE_270 -> postRotate(270f)
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> postScale(-1f, 1f)
        ExifInterface.ORIENTATION_FLIP_VERTICAL -> postScale(1f, -1f)
        ExifInterface.ORIENTATION_TRANSPOSE -> {
          postRotate(90f)
          postScale(-1f, 1f)
        }
        ExifInterface.ORIENTATION_TRANSVERSE -> {
          postRotate(270f)
          postScale(-1f, 1f)
        }
        else -> return null
      }
    }
  }

  suspend fun loadBitmapForOcr(
    context: Context,
    uri: Uri,
    filter: ImageFilterPreset = ImageFilterPreset.ORIGINAL,
    adjustments: ImageAdjustments = ImageAdjustments(),
    rotationDegrees: Int = 0,
    maxDimension: Int = 1800,
  ): Bitmap =
    withContext(Dispatchers.IO) {
      validateOcrInputUri(context, uri)
      val adaptiveMax = minOf(maxDimension, DevicePerformanceTier.profile(context).maxOcrImageDimPx)
      val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
      if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
        throw IllegalStateException("Could not decode image from selected photo.")
      }
      var sample = 1
      val maxSide = maxOf(bounds.outWidth, bounds.outHeight)
      while (maxSide / sample > adaptiveMax) {
        sample *= 2
      }
      val opts = BitmapFactory.Options().apply { inSampleSize = sample }
      val decoded =
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
          ?: throw IllegalStateException("Could not decode image from selected photo.")

      val exifMatrix = readExifOrientationMatrix(context, uri)
      val oriented =
        if (exifMatrix != null) {
          val rotated =
            runCatching {
              Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, exifMatrix, true)
            }.getOrNull()
          if (rotated != null && rotated !== decoded) {
            if (!decoded.isRecycled) decoded.recycle()
            rotated
          } else {
            decoded
          }
        } else {
          decoded
        }

      val edited =
        try {
          ImageToPdfProcessor.applyEditsToBitmap(
            source = oriented,
            filter = filter,
            adjustments = adjustments,
            rotationDegrees = rotationDegrees,
          )
        } catch (t: Throwable) {
          if (!oriented.isRecycled) oriented.recycle()
          throw t
        }
      if (edited !== oriented && !oriented.isRecycled) {
        oriented.recycle()
      }
      edited
    }

  suspend fun recognizeBatch(
    context: Context,
    uris: List<Uri>,
    language: OcrLanguage,
    mode: OcrMode,
    isOnline: Boolean,
    filter: ImageFilterPreset = ImageFilterPreset.ORIGINAL,
    adjustments: ImageAdjustments = ImageAdjustments(),
    rotationDegrees: Int = 0,
    onProgress: (current: Int, total: Int, status: String) -> Unit = { _, _, _ -> },
  ): OcrBatchResult =
    withContext(Dispatchers.IO) {
      require(uris.isNotEmpty()) { "Please select at least one image." }
      val useOnline = shouldUseOnline(language, mode)
      if (useOnline && !isOnline) {
        throw IllegalStateException(
          "Online OCR requires an internet connection. Connect to the internet or switch to Offline English OCR."
        )
      }

      val results = mutableListOf<OcrPageResult>()
      val overrideFn = offlineRecognizerOverride
      val sharedOfflineRecognizer: TextRecognizer? =
        if (!useOnline && overrideFn == null) {
          TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        } else {
          null
        }

      try {
        uris.forEachIndexed { index, uri ->
          coroutineContext.ensureActive()
          val modeLabel = if (useOnline) "Online (${language.name})" else "Offline (English)"
          onProgress(index + 1, uris.size, "Processing image ${index + 1}/${uris.size} • $modeLabel")
          val bitmap =
            loadBitmapForOcr(
              context = context,
              uri = uri,
              filter = filter,
              adjustments = adjustments,
              rotationDegrees = rotationDegrees,
            )
          try {
            val pageResult =
              when {
                useOnline -> recognizeOnlineMultilingual(bitmap, language, index)
                overrideFn != null -> overrideFn(bitmap, index)
                else -> recognizeWithRecognizer(sharedOfflineRecognizer!!, bitmap, index)
              }
            results.add(pageResult)
          } finally {
            if (!bitmap.isRecycled) bitmap.recycle()
          }
        }
      } finally {
        sharedOfflineRecognizer?.close()
      }

      val combined =
        if (results.size == 1) {
          results.first().text
        } else {
          results.joinToString("\n\n") { page ->
            "--- Page ${page.pageIndex + 1} ---\n${page.text.ifBlank { "(No text detected)" }}"
          }
        }

      val detectedLang =
        results.firstOrNull { it.detectedLanguage.isNotBlank() }?.detectedLanguage ?: language.name

      OcrBatchResult(
        pages = results,
        combinedText = combined,
        detectedLanguage = detectedLang,
        usedOnline = useOnline,
      )
    }

  /**
   * 100% On-device English OCR via ML Kit Text Recognition.
   * Never uploads images or uses the network.
   */
  suspend fun recognizeOfflineEnglish(bitmap: Bitmap, pageIndex: Int): OcrPageResult {
    offlineRecognizerOverride?.let { return it(bitmap, pageIndex) }
    val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    return try {
      recognizeWithRecognizer(recognizer, bitmap, pageIndex)
    } finally {
      recognizer.close()
    }
  }

  private suspend fun recognizeWithRecognizer(
    recognizer: TextRecognizer,
    bitmap: Bitmap,
    pageIndex: Int,
  ): OcrPageResult {
    val visionText =
      suspendCancellableCoroutine { cont ->
        recognizer
          .process(InputImage.fromBitmap(bitmap, 0))
          .addOnSuccessListener { result ->
            if (cont.isActive) cont.resume(result)
          }
          .addOnFailureListener { error ->
            if (cont.isActive) cont.resumeWithException(error)
          }
      }
    val sortedBlocks =
      visionText.textBlocks.sortedWith(
        compareBy<com.google.mlkit.vision.text.Text.TextBlock>(
          { it.boundingBox?.top ?: Int.MAX_VALUE },
          { it.boundingBox?.left ?: Int.MAX_VALUE },
        )
      )
    val formatted =
      sortedBlocks
        .joinToString("\n\n") { block ->
          val sortedLines =
            block.lines.sortedWith(
              compareBy<com.google.mlkit.vision.text.Text.Line>(
                { it.boundingBox?.top ?: Int.MAX_VALUE },
                { it.boundingBox?.left ?: Int.MAX_VALUE },
              )
            )
          sortedLines.joinToString("\n") { line -> line.text }
        }
        .trim()
    return OcrPageResult(
      pageIndex = pageIndex,
      text = formatted,
      detectedLanguage = "English",
      usedOnline = false,
    )
  }

  /**
   * Real Online Multilingual OCR via Firebase AI Logic (gemini-3.8-flash) with App Check.
   * No client-side API key required.
   */
  suspend fun recognizeOnlineMultilingual(
    bitmap: Bitmap,
    language: OcrLanguage,
    pageIndex: Int,
  ): OcrPageResult =
    withTimeout(60_000L) {
      val langInstruction =
        if (language.isAutoDetect) {
          "Detect the language(s) in the image automatically."
        } else {
          "The expected primary language is ${language.name} (${language.nativeName}). Preserve its exact script and diacritics."
        }

      val prompt =
        """
        Perform accurate optical character recognition (OCR) on this image.
        $langInstruction
        Rules:
        - Extract all visible printed or handwritten text faithfully.
        - Preserve paragraphs, headings, lists, and line breaks.
        - Do NOT translate, summarize, or add commentary.
        - If no text is visible, return an empty string for extracted_text.
        Return ONLY valid JSON with keys:
        {"detected_language": "<Language Name>", "extracted_text": "<Full extracted text>"}
        """.trimIndent()

      val response =
        try {
          onlineOcrModel.generateContent(
            content {
              image(bitmap)
              text(prompt)
            }
          )
        } catch (e: CancellationException) {
          throw e
        }

      val rawModelText = response.text.orEmpty().trim()
      val cleanedJson =
        rawModelText
          .removePrefix("```json")
          .removePrefix("```JSON")
          .removePrefix("```")
          .removeSuffix("```")
          .trim()
      val parsed = runCatching { JSONObject(cleanedJson) }.getOrNull()
      val extracted =
        if (parsed != null) parsed.optString("extracted_text").trimEnd()
        else rawModelText
      val detected =
        parsed?.optString("detected_language")?.takeIf { it.isNotBlank() }
          ?: if (language.isAutoDetect) "Auto-detected" else language.name

      OcrPageResult(
        pageIndex = pageIndex,
        text = extracted,
        detectedLanguage = detected,
        usedOnline = true,
      )
    }

  /** Export extracted Unicode text as a UTF-8 .txt file. */
  suspend fun exportToTxt(text: String, outputFile: File): File =
    withContext(Dispatchers.IO) {
      outputFile.parentFile?.mkdirs()
      outputFile.writeText(text, Charsets.UTF_8)
      outputFile
    }

  /**
   * Export edited OCR text as a real multi-page A4 PDF.
   * Uses PDFBox with embedded Unicode TTF (genuine selectable & editable PDF text) whenever all
   * glyphs are supported by the font, and falls back to Android StaticLayout + PdfDocument for
   * complex shaping scripts (e.g., Arabic, Bengali, Devanagari, CJK).
   */
  suspend fun exportToUnicodePdf(
    text: String,
    outputFile: File,
    context: Context? = null,
  ): File =
    withContext(Dispatchers.IO) {
      outputFile.parentFile?.mkdirs()
      val safeText = text.ifBlank { "(Empty document)" }

      if (context != null) {
        val pdfBoxWritten =
          runCatching {
            writeVectorPdfBoxDocument(context = context, text = safeText, outputFile = outputFile)
          }.getOrDefault(false)
        if (pdfBoxWritten && outputFile.exists() && outputFile.length() > 0L) {
          return@withContext outputFile
        }
      }

      val pageWidth = 595
      val pageHeight = 842
      val marginX = 44
      val marginY = 48
      val contentWidth = pageWidth - marginX * 2
      val contentHeight = pageHeight - marginY * 2

      val paint =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
          color = Color.BLACK
          textSize = 12.5f
        }

      val fullLayout =
        StaticLayout.Builder.obtain(safeText, 0, safeText.length, paint, contentWidth)
          .setAlignment(Layout.Alignment.ALIGN_NORMAL)
          .setLineSpacing(4f, 1.15f)
          .setIncludePad(true)
          .build()

      val pdfDoc = PdfDocument()
      try {
        var lineIndex = 0
        var pageNum = 1
        val totalLines = fullLayout.lineCount
        while (lineIndex < totalLines) {
          val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
          val page = pdfDoc.startPage(pageInfo)
          val canvas = page.canvas
          canvas.drawColor(Color.WHITE)

          val startLine = lineIndex
          val pageTopY = fullLayout.getLineTop(startLine)
          while (lineIndex < totalLines) {
            val lineBottom = fullLayout.getLineBottom(lineIndex)
            if (lineBottom - pageTopY > contentHeight && lineIndex > startLine) {
              break
            }
            lineIndex++
          }

          val startOffset = fullLayout.getLineStart(startLine)
          val endOffset = fullLayout.getLineEnd(lineIndex - 1)
          val pageSlice = safeText.substring(startOffset, endOffset)
          val pageLayout =
            StaticLayout.Builder.obtain(pageSlice, 0, pageSlice.length, paint, contentWidth)
              .setAlignment(Layout.Alignment.ALIGN_NORMAL)
              .setLineSpacing(4f, 1.15f)
              .setIncludePad(true)
              .build()

          canvas.save()
          canvas.translate(marginX.toFloat(), marginY.toFloat())
          pageLayout.draw(canvas)
          canvas.restore()

          pdfDoc.finishPage(page)
          pageNum++
        }

        FileOutputStream(outputFile).use { fos -> pdfDoc.writeTo(fos) }
      } finally {
        pdfDoc.close()
      }
      outputFile
    }

  private fun writeVectorPdfBoxDocument(
    context: Context,
    text: String,
    outputFile: File,
  ): Boolean {
    // Complex shaping / RTL scripts render cleaner through Android's StaticLayout + Skia PdfDocument
    val hasComplexScript =
      text.any { ch ->
        val block = Character.UnicodeBlock.of(ch)
        block == Character.UnicodeBlock.ARABIC ||
          block == Character.UnicodeBlock.ARABIC_SUPPLEMENT ||
          block == Character.UnicodeBlock.BENGALI ||
          block == Character.UnicodeBlock.DEVANAGARI ||
          block == Character.UnicodeBlock.TAMIL ||
          block == Character.UnicodeBlock.TELUGU ||
          block == Character.UnicodeBlock.GUJARATI ||
          block == Character.UnicodeBlock.GURMUKHI ||
          block == Character.UnicodeBlock.MALAYALAM ||
          block == Character.UnicodeBlock.THAI ||
          block == Character.UnicodeBlock.HEBREW ||
          block == Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS ||
          block == Character.UnicodeBlock.HIRAGANA ||
          block == Character.UnicodeBlock.KATAKANA ||
          block == Character.UnicodeBlock.HANGUL_SYLLABLES
      }
    if (hasComplexScript) return false

    PdfBoxInitializer.ensureInitialized(context)
    PDDocument().use { doc ->
      val font =
        context.resources.openRawResource(R.font.plus_jakarta_sans).use { stream ->
          PDType0Font.load(doc, stream, false)
        }
      val normalizedText = text.replace("\r\n", "\n").replace("\r", "\n").replace("\t", "    ")
      // Verify every non-newline char encodes cleanly in our embedded Unicode font
      for (ch in normalizedText) {
        if (ch == '\n') continue
        if (ch.isISOControl()) continue
        if (runCatching { font.encode(ch.toString()) }.isFailure) {
          return false
        }
      }

      val pageW = PDRectangle.A4.width
      val pageH = PDRectangle.A4.height
      val marginX = 46f
      val marginTop = 52f
      val marginBottom = 50f
      val maxLineWidth = pageW - marginX * 2f
      val fontSize = 11.5f
      val lineHeight = 16.5f

      val wrappedLines = mutableListOf<String>()
      normalizedText.split('\n').forEach { paragraph ->
        val cleanPara = paragraph.filter { !it.isISOControl() }
        if (cleanPara.isEmpty()) {
          wrappedLines.add("")
        } else {
          val words = cleanPara.split(' ')
          val lineBuilder = StringBuilder()
          words.forEach { word ->
            val candidate = if (lineBuilder.isEmpty()) word else "${lineBuilder} $word"
            val w = (runCatching { font.getStringWidth(candidate) / 1000f * fontSize }.getOrDefault(Float.MAX_VALUE))
            if (w <= maxLineWidth) {
              lineBuilder.clear()
              lineBuilder.append(candidate)
            } else {
              if (lineBuilder.isNotEmpty()) {
                wrappedLines.add(lineBuilder.toString())
                lineBuilder.clear()
              }
              // Break very long tokens that exceed a full line
              var remaining = word
              while (remaining.isNotEmpty()) {
                var take = remaining.length
                while (take > 1) {
                  val slice = remaining.substring(0, take)
                  val sw = runCatching { font.getStringWidth(slice) / 1000f * fontSize }.getOrDefault(maxLineWidth + 1f)
                  if (sw <= maxLineWidth) break
                  take--
                }
                val part = remaining.substring(0, take)
                remaining = remaining.substring(take)
                if (remaining.isEmpty()) {
                  lineBuilder.append(part)
                } else {
                  wrappedLines.add(part)
                }
              }
            }
          }
          wrappedLines.add(lineBuilder.toString())
        }
      }

      val linesPerPage = ((pageH - marginTop - marginBottom) / lineHeight).toInt().coerceAtLeast(1)
      val chunks = wrappedLines.chunked(linesPerPage).ifEmpty { listOf(listOf("")) }
      chunks.forEach { pageLines ->
        val page = PDPage(PDRectangle.A4)
        doc.addPage(page)
        PDPageContentStream(doc, page).use { stream ->
          stream.beginText()
          stream.setFont(font, fontSize)
          stream.setLeading(lineHeight)
          stream.newLineAtOffset(marginX, pageH - marginTop)
          pageLines.forEachIndexed { idx, line ->
            if (line.isNotEmpty()) {
              stream.showText(line)
            }
            if (idx < pageLines.lastIndex) {
              stream.newLine()
            }
          }
          stream.endText()
        }
      }

      doc.save(outputFile)
    }
    return true
  }

  /** Export extracted Unicode text as a UTF-8 .docx file. */
  suspend fun exportToUnicodeDocx(text: String, outputFile: File): File =
    withContext(Dispatchers.IO) {
      outputFile.parentFile?.mkdirs()
      val escapedParagraphs =
        text.split("\n").joinToString("") { line ->
          val escaped =
            line
              .replace("&", "&amp;")
              .replace("<", "&lt;")
              .replace(">", "&gt;")
              .replace("\"", "&quot;")
              .replace("'", "&apos;")
          "<w:p><w:r><w:t xml:space=\"preserve\">$escaped</w:t></w:r></w:p>"
        }

      val documentXml =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:body>$escapedParagraphs<w:sectPr/></w:body>
</w:document>"""

      val contentTypesXml =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
</Types>"""

      val relsXml =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>"""

      ZipOutputStream(FileOutputStream(outputFile)).use { zos ->
        fun addEntry(name: String, content: String) {
          zos.putNextEntry(ZipEntry(name))
          zos.write(content.toByteArray(Charsets.UTF_8))
          zos.closeEntry()
        }
        addEntry("[Content_Types].xml", contentTypesXml)
        addEntry("_rels/.rels", relsXml)
        addEntry("word/document.xml", documentXml)
      }
      outputFile
    }
}
