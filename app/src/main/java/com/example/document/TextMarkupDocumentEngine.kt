package com.example.document

import android.content.Context
import android.text.Html
import java.io.File
import java.nio.charset.Charset

object TextMarkupDocumentEngine {

  fun parseTextOrMarkup(file: File, format: DocumentFormat): ParsedTextDocument {
    val rawBytes =
      com.example.security.OfficeArchiveSecurity.readFileWithLimit(
        file,
        com.example.security.OfficeArchiveSecurity.MAX_RAW_ARCHIVE_BYTES.toLong(),
        "text document",
      )
    val (charset, bomOffset) = detectCharset(rawBytes)
    val rawText = String(rawBytes, bomOffset, rawBytes.size - bomOffset, charset)

    return when (format) {
      DocumentFormat.TXT ->
        ParsedTextDocument(
          format = format,
          title = file.name,
          editableText = rawText,
          rawSource = rawText,
          encodingName = charset.name(),
        )
      DocumentFormat.MD ->
        ParsedTextDocument(
          format = format,
          title = file.name,
          editableText = rawText,
          rawSource = rawText,
          encodingName = charset.name(),
        )
      DocumentFormat.RTF -> {
        val decoded = decodeRtfToPlainText(rawText)
        ParsedTextDocument(
          format = format,
          title = file.name,
          editableText = decoded,
          rawSource = rawText,
          encodingName = charset.name(),
          limitationNote =
            "RTF text is decoded for clean reading & editing. Embedded binary images or custom RTF style sheets are simplified on save.",
        )
      }
      DocumentFormat.HTML ->
        ParsedTextDocument(
          format = format,
          title = file.name,
          editableText = rawText,
          rawSource = rawText,
          encodingName = charset.name(),
        )
      else -> error("Unsupported text/markup format: ${format.displayLabel}")
    }
  }

  fun saveTextOrMarkup(
    format: DocumentFormat,
    editedText: String,
    destinationFile: File,
  ): DocumentSaveResult {
    return try {
      destinationFile.parentFile?.mkdirs()
      val tmp = File(destinationFile.parentFile, "${destinationFile.name}.tmp")
      val serialized =
        when (format) {
          DocumentFormat.RTF -> encodePlainTextAsRtf(editedText)
          DocumentFormat.TXT,
          DocumentFormat.MD,
          DocumentFormat.HTML -> editedText
          else -> return DocumentSaveResult.Error("Unsupported text format for save: ${format.displayLabel}")
        }
      tmp.writeText(serialized, Charsets.UTF_8)
      DocumentPdfWriter.atomicReplace(tmp, destinationFile)
      DocumentSaveResult.Success(destinationFile, "Saved changes to ${destinationFile.name}")
    } catch (e: Exception) {
      DocumentSaveResult.Error(e.localizedMessage ?: "Failed to save ${format.shortBadge} file.")
    }
  }

  fun convertToPdf(
    context: Context,
    format: DocumentFormat,
    editableText: String,
    outputPdf: File,
  ) {
    val paragraphs =
      when (format) {
        DocumentFormat.HTML -> htmlToWordParagraphs(editableText)
        DocumentFormat.MD -> markdownToWordParagraphs(editableText)
        else -> {
          val lines = editableText.lines()
          if (lines.isEmpty()) listOf(WordParagraph("t0", "(Empty text document)"))
          else lines.mapIndexed { idx, line -> WordParagraph("t_$idx", line) }
        }
      }
    DocumentPdfWriter.renderWordParagraphsToPdf(context, paragraphs, outputPdf)
  }

  fun extractReadableHtmlText(htmlSource: String): String {
    val spanned = Html.fromHtml(htmlSource, Html.FROM_HTML_MODE_LEGACY)
    return spanned.toString().replace("\uFFFC", "").trim()
  }

  fun decodeRtfToPlainText(rtf: String): String {
    if (!rtf.trimStart().startsWith("{\\rtf", ignoreCase = true)) return rtf
    val out = StringBuilder()
    var i = 0
    val len = rtf.length
    var groupDepth = 0
    val skipGroupDepths = ArrayDeque<Boolean>()
    var ucSkipCount = 1
    val ucStack = ArrayDeque<Int>()

    while (i < len) {
      val ch = rtf[i]
      when (ch) {
        '{' -> {
          val curSkip = skipGroupDepths.lastOrNull() ?: false
          skipGroupDepths.addLast(curSkip)
          ucStack.addLast(ucSkipCount)
          groupDepth++
          i++
        }
        '}' -> {
          if (skipGroupDepths.isNotEmpty()) skipGroupDepths.removeLast()
          if (ucStack.isNotEmpty()) ucSkipCount = ucStack.removeLast()
          groupDepth = maxOf(0, groupDepth - 1)
          i++
        }
        '\\' -> {
          if (i + 1 >= len) break
          val next = rtf[i + 1]
          val skipping = skipGroupDepths.lastOrNull() == true
          when (next) {
            '\\', '{', '}' -> {
              if (!skipping) out.append(next)
              i += 2
            }
            '\'' -> {
              // Hex char \'hh
              if (i + 3 < len) {
                val code = rtf.substring(i + 2, i + 4).toIntOrNull(16)
                if (!skipping && code != null) out.append(code.toChar())
                i += 4
              } else {
                i += 2
              }
            }
            '*' -> {
              if (skipGroupDepths.isNotEmpty()) {
                skipGroupDepths.removeLast()
                skipGroupDepths.addLast(true)
              }
              i += 2
            }
            '~' -> {
              if (!skipping) out.append(' ')
              i += 2
            }
            '-' -> i += 2
            '_' -> {
              if (!skipping) out.append('-')
              i += 2
            }
            '\r', '\n' -> {
              if (!skipping) out.append('\n')
              i += 2
            }
            else -> {
              if (next.isLetter()) {
                var j = i + 1
                while (j < len && rtf[j].isLetter()) j++
                val word = rtf.substring(i + 1, j)
                var sign = 1
                var hasParam = false
                var param = 0
                if (j < len && rtf[j] == '-') {
                  sign = -1
                  j++
                }
                val numStart = j
                while (j < len && rtf[j].isDigit()) {
                  hasParam = true
                  j++
                }
                if (hasParam) {
                  param = (rtf.substring(numStart, j).toIntOrNull() ?: 0) * sign
                }
                if (j < len && rtf[j] == ' ') j++

                if (word in setOf("fonttbl", "colortbl", "stylesheet", "info", "pict", "object", "header", "footer", "fldinst", "listtable", "listoverridetable", "revtbl")) {
                  if (skipGroupDepths.isNotEmpty()) {
                    skipGroupDepths.removeLast()
                    skipGroupDepths.addLast(true)
                  }
                } else if (word == "uc" && hasParam) {
                  ucSkipCount = param.coerceIn(0, 8)
                } else if (!skipping) {
                  when (word) {
                    "par", "line" -> out.append('\n')
                    "tab" -> out.append('\t')
                    "emdash" -> out.append('\u2014')
                    "endash" -> out.append('\u2013')
                    "lquote" -> out.append('\u2018')
                    "rquote" -> out.append('\u2019')
                    "ldblquote" -> out.append('\u201C')
                    "rdblquote" -> out.append('\u201D')
                    "bullet" -> out.append('\u2022')
                    "u" -> {
                      val codePt = if (param < 0) param + 65536 else param
                      out.append(codePt.toChar())
                      var skipped = 0
                      while (skipped < ucSkipCount && j < len && rtf[j] != '{' && rtf[j] != '}' && rtf[j] != '\\') {
                        j++
                        skipped++
                      }
                    }
                  }
                }
                i = j
              } else {
                i += 2
              }
            }
          }
        }
        '\r', '\n' -> i++
        else -> {
          if (skipGroupDepths.lastOrNull() != true) out.append(ch)
          i++
        }
      }
    }
    return out.toString().trim()
  }

  fun encodePlainTextAsRtf(plainText: String): String = buildString {
    append("{\\rtf1\\ansi\\deff0{\\fonttbl{\\f0 Arial;}}\\fs24\n")
    val lines = plainText.replace("\r\n", "\n").split('\n')
    lines.forEachIndexed { idx, line ->
      for (ch in line) {
        when (ch) {
          '\\' -> append("\\\\")
          '{' -> append("\\{")
          '}' -> append("\\}")
          '\t' -> append("\\tab ")
          else -> {
            if (ch.code in 0x20..0x7E) {
              append(ch)
            } else {
              val signed = ch.code.toShort().toInt()
              append("\\u$signed?")
            }
          }
        }
      }
      if (idx < lines.lastIndex) append("\\par\n")
    }
    append("\n}")
  }

  private fun markdownToWordParagraphs(md: String): List<WordParagraph> {
    val result = mutableListOf<WordParagraph>()
    var inCodeBlock = false
    md.lines().forEachIndexed { idx, rawLine ->
      val trimmed = rawLine.trim()
      if (trimmed.startsWith("```")) {
        inCodeBlock = !inCodeBlock
        return@forEachIndexed
      }
      if (inCodeBlock) {
        result.add(WordParagraph("md_$idx", rawLine, fontSizeSp = 11.5f, colorHex = "#334155"))
        return@forEachIndexed
      }
      when {
        trimmed.startsWith("### ") ->
          result.add(WordParagraph("md_$idx", trimmed.removePrefix("### "), isHeading = true, isBold = true, fontSizeSp = 14f))
        trimmed.startsWith("## ") ->
          result.add(WordParagraph("md_$idx", trimmed.removePrefix("## "), isHeading = true, isBold = true, fontSizeSp = 16f))
        trimmed.startsWith("# ") ->
          result.add(WordParagraph("md_$idx", trimmed.removePrefix("# "), isHeading = true, isBold = true, fontSizeSp = 19f))
        trimmed.startsWith("- ") || trimmed.startsWith("* ") ->
          result.add(WordParagraph("md_$idx", "• " + trimmed.drop(2), isListItem = true))
        trimmed.isNotEmpty() -> {
          val clean = trimmed.replace("**", "").replace("__", "").replace("`", "")
          result.add(WordParagraph("md_$idx", clean))
        }
      }
    }
    return result.ifEmpty { listOf(WordParagraph("md_0", "(Empty Markdown document)")) }
  }

  private fun htmlToWordParagraphs(html: String): List<WordParagraph> {
    val plain = extractReadableHtmlText(html)
    val lines = plain.lines().map { it.trimEnd() }.filter { it.isNotEmpty() }
    return if (lines.isEmpty()) listOf(WordParagraph("h0", "(Empty HTML document)"))
    else lines.mapIndexed { idx, line ->
      WordParagraph(
        id = "h_$idx",
        text = line,
        isHeading = idx == 0 && line.length <= 72,
        isBold = idx == 0 && line.length <= 72,
        fontSizeSp = if (idx == 0 && line.length <= 72) 17f else 13f,
      )
    }
  }

  private fun detectCharset(bytes: ByteArray): Pair<Charset, Int> {
    if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()) {
      return Charsets.UTF_8 to 3
    }
    if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) {
      return Charsets.UTF_16LE to 2
    }
    if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
      return Charsets.UTF_16BE to 2
    }
    return Charsets.UTF_8 to 0
  }
}
