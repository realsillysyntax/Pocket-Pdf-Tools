package com.example.bookmaker

import android.graphics.Bitmap
import com.example.pdf.OcrLanguage
import com.example.pdf.OcrMode
import com.example.pdf.PhotoOcrEngine
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import java.util.UUID
import kotlin.coroutines.cancellation.CancellationException
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

data class BookPageOcrOutcome(
  val pageId: String,
  val success: Boolean,
  val updatedPage: BookScannedPage,
)

object BookOcrAndAiEngine {

  private val structuredPageSchema =
    Schema.obj(
      mapOf(
        "detected_language" to Schema.string("Primary script or language detected in the page"),
        "confidence_0_to_100" to Schema.integer("Estimated transcription confidence from 0 to 100"),
        "headings" to Schema.array(Schema.string(), "Detected chapter or section headings on the page"),
        "extracted_text" to Schema.string("Faithful transcription preserving original wording, script, RTL/LTR characters, paragraphs, bullet lists, quotations, footnotes, and markdown headings (# or ##) where clear"),
        "has_columns_or_tables" to Schema.boolean("True if the page contains multiple columns or tabular layouts"),
        "uncertain_spans" to Schema.array(Schema.string(), "List any illegible, blurred, or damaged words/phrases marked with [?...]"),
        "structure_note" to Schema.string("Brief layout note, e.g., two-column text, poetry stanza, or footnote block"),
      )
    )
  private val bookOcrModel by lazy {
    Firebase.ai(backend = GenerativeBackend.googleAI())
      .generativeModel(
        modelName = "gemini-3.8-flash",
        generationConfig =
          generationConfig {
            temperature = 0.0f
            responseMimeType = "application/json"
            responseSchema = structuredPageSchema
          },
      )
  }

  /**
   * Honest capability check: only English is supported fully offline via ML Kit Latin.
   * Bangla, Arabic, Urdu, Hindi, mixed scripts, and AI structure analysis require Online AI.
   */
  fun requiresOnlineMode(language: OcrLanguage, mode: OcrMode): Boolean =
    PhotoOcrEngine.shouldUseOnline(language, mode)

  suspend fun processSinglePage(
    page: BookScannedPage,
    language: OcrLanguage,
    mode: OcrMode,
    isOnline: Boolean,
    onlineConsentGranted: Boolean,
  ): BookPageOcrOutcome =
    withContext(Dispatchers.IO) {
      val useOnline = requiresOnlineMode(language, mode)
      if (useOnline) {
        if (!onlineConsentGranted) {
          return@withContext BookPageOcrOutcome(
            pageId = page.id,
            success = false,
            updatedPage =
              page.copy(
                ocrStatus = ScanOcrStatus.FAILED,
                errorMessage = "Online OCR consent is required before uploading scanned page images.",
              ),
          )
        }
        if (!isOnline) {
          return@withContext BookPageOcrOutcome(
            pageId = page.id,
            success = false,
            updatedPage =
              page.copy(
                ocrStatus = ScanOcrStatus.FAILED,
                errorMessage = "Internet connection required for ${language.name} & AI layout detection.",
              ),
          )
        }
      }

      var renderedBitmap: Bitmap? = null
      try {
        renderedBitmap = BookScanProcessor.renderProcessedBitmap(page, maxDimensionPx = 1800)
        val updated =
          if (useOnline) {
            recognizePageOnlineWithStructure(renderedBitmap, page, language)
          } else {
            val offlineResult = PhotoOcrEngine.recognizeOfflineEnglish(renderedBitmap, page.orderIndex)
            val estConf = if (offlineResult.text.isBlank()) 0.25f else 0.88f
            page.copy(
              ocrStatus = ScanOcrStatus.COMPLETED,
              ocrText = offlineResult.text,
              detectedLanguage = "English (Offline)",
              confidenceScore = estConf,
              uncertainSpans = emptyList(),
              detectedHeadings = detectHeuristicHeadings(offlineResult.text),
              hasColumnsOrTables = false,
              structureNote = "On-device English OCR",
              usedOnlineOcr = false,
              errorMessage = null,
            )
          }
        BookPageOcrOutcome(page.id, true, updated)
      } catch (e: CancellationException) {
        throw e
      } catch (t: Throwable) {
        BookPageOcrOutcome(
          pageId = page.id,
          success = false,
          updatedPage =
            page.copy(
              ocrStatus = ScanOcrStatus.FAILED,
              errorMessage = t.message ?: "OCR failed on page ${page.orderIndex + 1}",
            ),
        )
      } finally {
        if (renderedBitmap != null && !renderedBitmap.isRecycled) {
          renderedBitmap.recycle()
        }
      }
    }

  private suspend fun recognizePageOnlineWithStructure(
    bitmap: Bitmap,
    page: BookScannedPage,
    language: OcrLanguage,
  ): BookScannedPage =
    withTimeout(65_000L) {
      val langDirective =
        if (language.isAutoDetect) {
          "Auto-detect all language(s) present (including English, Bangla, Arabic, Urdu, Hindi, or mixed scripts)."
        } else {
          "Expected primary language: ${language.name} (${language.nativeName}). Preserve exact script, diacritics, vowel marks, and RTL order if applicable."
        }

      val prompt =
        """
        You are transcribing a scanned book page for archival & digital book authoring.
        $langDirective

        STRICT FIDELITY RULES:
        1. Extract ONLY text genuinely visible in the image. NEVER invent missing sentences, fabricate footnotes, or complete cut-off lines from memory.
        2. NEVER translate, paraphrase, modernize, or rewrite wording—especially for religious scripture, academic citations, poetry, or historical documents.
        3. Prefix clear chapter/section headings with "# " or "## ", bulleted items with "- ", and quotations with "> " ONLY when visually evident on the page.
        4. Preserve paragraph breaks cleanly. If columns exist, read column-by-column in natural reading order and set has_columns_or_tables = true.
        5. If any word or short span is too blurry, obscured, or cut off to read reliably, wrap the best guess or gap as [?word] or [?illegible] and list it inside uncertain_spans.
        6. Do not add commentary inside extracted_text.
        """.trimIndent()

      val response =
        try {
          bookOcrModel.generateContent(
            content {
              image(bitmap)
              text(prompt)
            }
          )
        } catch (e: CancellationException) {
          throw e
        }

      val raw = response.text.orEmpty().trim()
      val jsonObj = JSONObject(raw)
      val detectedLang = jsonObj.optString("detected_language").ifBlank { language.name }
      val confInt = jsonObj.optInt("confidence_0_to_100", 80).coerceIn(0, 100)
      val extracted = jsonObj.optString("extracted_text").trim()
      val hasCols = jsonObj.optBoolean("has_columns_or_tables", false)
      val note = jsonObj.optString("structure_note").trim()
      val headings = parseStringArray(jsonObj.optJSONArray("headings"))
      val uncertain = parseStringArray(jsonObj.optJSONArray("uncertain_spans"))

      page.copy(
        ocrStatus = ScanOcrStatus.COMPLETED,
        ocrText = extracted,
        detectedLanguage = detectedLang,
        confidenceScore = confInt / 100f,
        uncertainSpans = uncertain,
        detectedHeadings = headings.ifEmpty { detectHeuristicHeadings(extracted) },
        hasColumnsOrTables = hasCols,
        structureNote = note,
        usedOnlineOcr = true,
        errorMessage = null,
      )
    }

  private fun parseStringArray(arr: JSONArray?): List<String> {
    if (arr == null) return emptyList()
    return buildList {
      for (i in 0 until arr.length()) {
        val v = arr.optString(i).trim()
        if (v.isNotBlank()) add(v)
      }
    }
  }

  private fun detectHeuristicHeadings(text: String): List<String> {
    return text.lines()
      .map { it.trim() }
      .filter { line ->
        line.startsWith("# ") ||
          line.startsWith("## ") ||
          (line.length in 4..48 && line.uppercase() == line && line.any { it.isLetter() })
      }
      .take(6)
  }

  /**
   * Converts ONLY user-reviewed scanned pages into structured BookChapters + BookBlocks
   * preserving exact page order, headings, lists, quotations, and RTL cues.
   */
  fun convertReviewedPagesToChapters(
    pages: List<BookScannedPage>,
    fallbackBookTitle: String,
  ): List<BookChapter> {
    val reviewed = pages.sortedBy { it.orderIndex }.filter { it.isReviewed }
    if (reviewed.isEmpty()) return emptyList()

    val chapters = mutableListOf<BookChapter>()
    var currentTitle = fallbackBookTitle.ifBlank { "Chapter 1" }
    val currentBlocks = mutableListOf<BookBlock>()

    fun flushChapter() {
      if (currentBlocks.isNotEmpty()) {
        chapters +=
          BookChapter(
            id = UUID.randomUUID().toString(),
            title = currentTitle,
            blocks = currentBlocks.toList(),
            startOnNewPage = true,
          )
        currentBlocks.clear()
      }
    }

    reviewed.forEachIndexed { pageIdx, page ->
      val text = page.ocrText.trim()
      if (text.isBlank()) {
        return@forEachIndexed
      }
      val chunks = text.split(Regex("\\n\\s*\\n+"))
      chunks.forEachIndexed { chunkIdx, chunk ->
        val trimmed = chunk.trim()
        if (trimmed.isBlank()) return@forEachIndexed
        val isRtlChunk = containsRtlCharacters(trimmed)
        val align = if (isRtlChunk) BookTextAlignment.AUTO_RTL else BookTextAlignment.LEFT

        when {
          trimmed.startsWith("# ") -> {
            val headingText = trimmed.removePrefix("# ").trim()
            if (currentBlocks.isNotEmpty()) {
              flushChapter()
            }
            currentTitle = headingText.take(80).ifBlank { "Page ${pageIdx + 1}" }
            currentBlocks +=
              BookBlock(
                type = BookBlockType.HEADING_1,
                text = headingText,
                fontSizeSp = 20f,
                isBold = true,
                alignment = align,
              )
          }
          trimmed.startsWith("## ") -> {
            currentBlocks +=
              BookBlock(
                type = BookBlockType.HEADING_2,
                text = trimmed.removePrefix("## ").trim(),
                fontSizeSp = 16.5f,
                isBold = true,
                alignment = align,
              )
          }
          trimmed.startsWith("### ") -> {
            currentBlocks +=
              BookBlock(
                type = BookBlockType.HEADING_3,
                text = trimmed.removePrefix("### ").trim(),
                fontSizeSp = 14.5f,
                isBold = true,
                alignment = align,
              )
          }
          trimmed.lines().all { it.trim().startsWith("- ") || it.trim().startsWith("• ") } -> {
            val cleaned =
              trimmed.lines().joinToString("\n") { line ->
                line.trim().removePrefix("- ").removePrefix("• ").trim()
              }
            currentBlocks +=
              BookBlock(
                type = BookBlockType.BULLET_LIST,
                text = cleaned,
                alignment = align,
              )
          }
          trimmed.lines().all { it.trim().matches(Regex("^\\d+[.)]\\s+.*")) } -> {
            val cleaned =
              trimmed.lines().joinToString("\n") { line ->
                line.trim().replace(Regex("^\\d+[.)]\\s+"), "").trim()
              }
            currentBlocks +=
              BookBlock(
                type = BookBlockType.NUMBERED_LIST,
                text = cleaned,
                alignment = align,
              )
          }
          trimmed.startsWith("> ") -> {
            currentBlocks +=
              BookBlock(
                type = BookBlockType.QUOTATION,
                text = trimmed.lines().joinToString("\n") { it.trim().removePrefix("> ").trim() },
                isItalic = true,
                alignment = align,
              )
          }
          trimmed.startsWith("[^") -> {
            currentBlocks +=
              BookBlock(
                type = BookBlockType.FOOTNOTE,
                text = trimmed,
                fontSizeSp = 10.5f,
                alignment = align,
              )
          }
          else -> {
            if (chapters.isEmpty() && currentBlocks.isEmpty() && pageIdx == 0 && chunkIdx == 0) {
              currentTitle = "Chapter 1"
            }
            currentBlocks +=
              BookBlock(
                type = BookBlockType.PARAGRAPH,
                text = trimmed,
                alignment = align,
              )
          }
        }
      }
      if (pageIdx < reviewed.lastIndex && currentBlocks.lastOrNull()?.type != BookBlockType.PAGE_BREAK) {
        currentBlocks += BookBlock(type = BookBlockType.PAGE_BREAK, text = "")
      }
    }

    flushChapter()
    if (chapters.isEmpty()) {
      chapters +=
        BookChapter(
          title = fallbackBookTitle.ifBlank { "Chapter 1" },
          blocks = listOf(BookBlock(type = BookBlockType.PARAGRAPH, text = "")),
        )
    }
    return chapters
  }

  fun containsRtlCharacters(text: String): Boolean =
    text.any { ch ->
      val dir = Character.getDirectionality(ch)
      dir == Character.DIRECTIONALITY_RIGHT_TO_LEFT ||
        dir == Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC
    }
}
