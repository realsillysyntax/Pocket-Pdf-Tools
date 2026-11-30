package com.example.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.perf.DevicePerformanceTier
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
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

  suspend fun loadBitmapForOcr(
    context: Context,
    uri: Uri,
    filter: ImageFilterPreset = ImageFilterPreset.ORIGINAL,
    adjustments: ImageAdjustments = ImageAdjustments(),
    rotationDegrees: Int = 0,
    maxDimension: Int = 1800,
  ): Bitmap =
    withContext(Dispatchers.IO) {
      val adaptiveMax = minOf(maxDimension, DevicePerformanceTier.profile(context).maxOcrImageDimPx)
      val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
      var sample = 1
      val maxSide = maxOf(bounds.outWidth, bounds.outHeight)
      while (maxSide / sample > adaptiveMax) {
        sample *= 2
      }
      val opts = BitmapFactory.Options().apply { inSampleSize = sample }
      val raw =
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
          ?: throw IllegalStateException("Could not decode image from selected photo.")
      val edited =
        try {
          ImageToPdfProcessor.applyEditsToBitmap(
            source = raw,
            filter = filter,
            adjustments = adjustments,
            rotationDegrees = rotationDegrees,
          )
        } catch (t: Throwable) {
          if (!raw.isRecycled) raw.recycle()
          throw t
        }
      if (edited !== raw && !raw.isRecycled) {
        raw.recycle()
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
      val sharedOfflineRecognizer: TextRecognizer? =
        if (!useOnline) TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) else null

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
              if (useOnline) {
                recognizeOnlineMultilingual(bitmap, language, index)
              } else {
                recognizeWithRecognizer(sharedOfflineRecognizer!!, bitmap, index)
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
    val formatted =
      visionText.textBlocks
        .joinToString("\n\n") { block ->
          block.lines.joinToString("\n") { line -> line.text }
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
      val parsed = runCatching { JSONObject(rawModelText) }.getOrNull()
      val extracted = parsed?.optString("extracted_text")?.trim() ?: rawModelText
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
   * Export extracted Unicode text as a multi-page A4 PDF using Android's StaticLayout + PdfDocument.
   * Renders Bengali, Hindi, Arabic, Urdu, CJK, Cyrillic, Latin, etc. crisply using system fonts.
   */
  suspend fun exportToUnicodePdf(text: String, outputFile: File): File =
    withContext(Dispatchers.IO) {
      outputFile.parentFile?.mkdirs()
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

      val safeText = text.ifBlank { "(Empty document)" }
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
