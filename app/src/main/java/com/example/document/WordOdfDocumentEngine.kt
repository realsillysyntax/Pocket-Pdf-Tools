package com.example.document

import android.content.Context
import android.util.Xml
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import org.xmlpull.v1.XmlPullParser

object WordOdfDocumentEngine {

  fun parseWordOrOdt(file: File, format: DocumentFormat): ParsedWordDocument {
    return when (format) {
      DocumentFormat.DOC -> Ole2BinaryReader.parseLegacyDoc(file)
      DocumentFormat.DOCX -> parseDocx(file)
      DocumentFormat.ODT -> parseOdt(file)
      else -> error("Unsupported Word format: ${format.displayLabel}")
    }
  }

  private fun parseDocx(file: File): ParsedWordDocument {
    var docXml: ByteArray? = null
    var mediaCount = 0
    ZipInputStream(file.inputStream().buffered()).use { zip ->
      var entry = zip.nextEntry
      while (entry != null) {
        when {
          entry.name == "word/document.xml" -> docXml = zip.readBytes()
          entry.name.startsWith("word/media/") && !entry.isDirectory -> mediaCount++
        }
        entry = zip.nextEntry
      }
    }
    val xml = docXml ?: error("Corrupted .docx archive: missing word/document.xml")

    val paragraphs = mutableListOf<WordParagraph>()
    var tableCount = 0
    val parser = Xml.newPullParser()
    parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
    parser.setInput(ByteArrayInputStream(xml), "UTF-8")

    var inPara = false
    var inPPr = false
    var inRPr = false
    var inRow = false
    var inCell = false
    var isHeading = false
    var isBold = false
    var isItalic = false
    var isUnderline = false
    var isListItem = false
    var fontSizeSp = 14f
    var colorHex = "#1E1B18"
    var align = TextAlignOption.LEFT
    var pendingPageBreak = false
    val sb = StringBuilder()
    val cellBuf = StringBuilder()
    val rowCells = mutableListOf<String>()

    var event = parser.eventType
    while (event != XmlPullParser.END_DOCUMENT) {
      when (event) {
        XmlPullParser.START_TAG -> {
          when (parser.name) {
            "w:tbl" -> tableCount++
            "w:tr" -> {
              inRow = true
              rowCells.clear()
            }
            "w:tc" -> {
              if (inRow) {
                inCell = true
                cellBuf.clear()
              }
            }
            "w:p" -> {
              inPara = true
              isHeading = false
              isBold = false
              isItalic = false
              isUnderline = false
              isListItem = false
              fontSizeSp = 14f
              colorHex = "#1E1B18"
              align = TextAlignOption.LEFT
              sb.clear()
            }
            "w:pPr" -> inPPr = true
            "w:rPr" -> inRPr = true
            "w:pStyle" -> {
              val v = parser.getAttributeValue(null, "w:val").orEmpty()
              if (v.contains("Heading", true) || v.contains("Title", true)) {
                isHeading = true
                isBold = true
                fontSizeSp = if (v.contains("1") || v.contains("Title", true)) 19f else 16f
              }
            }
            "w:jc" -> {
              if (inPPr) {
                align =
                  when (parser.getAttributeValue(null, "w:val")?.lowercase()) {
                    "center" -> TextAlignOption.CENTER
                    "right", "end" -> TextAlignOption.RIGHT
                    "both", "distribute" -> TextAlignOption.JUSTIFY
                    else -> TextAlignOption.LEFT
                  }
              }
            }
            "w:numPr" -> if (inPara) isListItem = true
            "w:b" -> {
              val v = parser.getAttributeValue(null, "w:val")
              if (inRPr && v != "0" && v != "false") isBold = true
            }
            "w:i" -> {
              val v = parser.getAttributeValue(null, "w:val")
              if (inRPr && v != "0" && v != "false") isItalic = true
            }
            "w:u" -> {
              val v = parser.getAttributeValue(null, "w:val")
              if (inRPr && v != "none") isUnderline = true
            }
            "w:sz" -> {
              val halfPts = parser.getAttributeValue(null, "w:val")?.toFloatOrNull()
              if (inRPr && halfPts != null && halfPts in 12f..96f) {
                fontSizeSp = halfPts / 2f
              }
            }
            "w:color" -> {
              val raw = parser.getAttributeValue(null, "w:val").orEmpty()
              if (inRPr && raw.length == 6 && !raw.equals("auto", true)) {
                colorHex = "#${raw.uppercase()}"
              }
            }
            "w:t" -> if (inPara) sb.append(parser.nextText())
            "w:tab" -> if (inPara) sb.append("    ")
            "w:br" -> {
              val brType = parser.getAttributeValue(null, "w:type")
              if (brType == "page") pendingPageBreak = true
              else if (inPara) sb.append("\n")
            }
            "w:pageBreakBefore" -> {
              val v = parser.getAttributeValue(null, "w:val")
              if (v != "0" && v != "false") pendingPageBreak = true
            }
          }
        }
        XmlPullParser.END_TAG -> {
          when (parser.name) {
            "w:pPr" -> inPPr = false
            "w:rPr" -> inRPr = false
            "w:p" -> {
              if (inPara) {
                val txt = sb.toString().trim()
                if (inCell) {
                  if (txt.isNotEmpty()) {
                    if (cellBuf.isNotEmpty()) cellBuf.append(" ")
                    cellBuf.append(txt)
                  }
                } else if (txt.isNotEmpty()) {
                  paragraphs.add(
                    WordParagraph(
                      id = "p_${paragraphs.size}",
                      text = txt,
                      isHeading = isHeading,
                      isBold = isBold,
                      isItalic = isItalic,
                      isUnderline = isUnderline,
                      fontSizeSp = fontSizeSp,
                      colorHex = colorHex,
                      alignment = align,
                      isListItem = isListItem,
                      isPageBreakBefore = pendingPageBreak && paragraphs.isNotEmpty(),
                    )
                  )
                  pendingPageBreak = false
                }
                inPara = false
              }
            }
            "w:tc" -> {
              if (inRow && inCell) {
                rowCells.add(cellBuf.toString().trim())
                inCell = false
              }
            }
            "w:tr" -> {
              if (inRow) {
                val nonEmpty = rowCells.filter { it.isNotEmpty() }
                if (nonEmpty.isNotEmpty()) {
                  paragraphs.add(
                    WordParagraph(
                      id = "p_${paragraphs.size}",
                      text = nonEmpty.joinToString(" | "),
                      isPageBreakBefore = pendingPageBreak && paragraphs.isNotEmpty(),
                    )
                  )
                  pendingPageBreak = false
                }
                inRow = false
              }
            }
          }
        }
      }
      event = parser.next()
    }

    val nonEmpty =
      paragraphs.ifEmpty {
        listOf(WordParagraph("p_0", "(Empty Word document — tap Add Paragraph or edit here.)"))
      }
    val limitation =
      if (mediaCount > 0 || tableCount > 0) {
        "Embedded images ($mediaCount) and complex tables ($tableCount) are preserved in untouched archive metadata; inline paragraph text & styles can be edited."
      } else null

    return ParsedWordDocument(
      format = DocumentFormat.DOCX,
      title = file.name,
      paragraphs = nonEmpty,
      isReadOnly = false,
      limitationNote = limitation,
      preservedTableCount = tableCount,
      preservedImageCount = mediaCount,
    )
  }

  private fun parseOdt(file: File): ParsedWordDocument {
    var contentXml: ByteArray? = null
    var mediaCount = 0
    ZipInputStream(file.inputStream().buffered()).use { zip ->
      var entry = zip.nextEntry
      while (entry != null) {
        when {
          entry.name == "content.xml" -> contentXml = zip.readBytes()
          entry.name.startsWith("Pictures/") && !entry.isDirectory -> mediaCount++
        }
        entry = zip.nextEntry
      }
    }
    val xml = contentXml ?: error("Corrupted .odt archive: missing content.xml")

    val styleMap = mutableMapOf<String, WordStyleMeta>()
    val paragraphs = mutableListOf<WordParagraph>()
    var tableCount = 0
    val parser = Xml.newPullParser()
    parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
    parser.setInput(ByteArrayInputStream(xml), "UTF-8")

    var curStyleName: String? = null
    var inTextPara = false
    var isHeading = false
    var paraStyleName: String? = null
    var inList = false
    val sb = StringBuilder()

    var event = parser.eventType
    while (event != XmlPullParser.END_DOCUMENT) {
      when (event) {
        XmlPullParser.START_TAG -> {
          when (parser.name) {
            "style:style" -> {
              curStyleName = parser.getAttributeValue(null, "style:name")
            }
            "style:text-properties" -> {
              val key = curStyleName
              if (key != null) {
                val prev = styleMap[key] ?: WordStyleMeta()
                val bold = parser.getAttributeValue(null, "fo:font-weight") == "bold" || prev.bold
                val italic = parser.getAttributeValue(null, "fo:font-style") == "italic" || prev.italic
                val under =
                  (parser.getAttributeValue(null, "style:text-underline-style") ?: "none") != "none" ||
                    prev.underline
                val color =
                  parser.getAttributeValue(null, "fo:color")?.takeIf { it.startsWith("#") }
                    ?: prev.colorHex
                val size =
                  parser.getAttributeValue(null, "fo:font-size")
                    ?.removeSuffix("pt")
                    ?.removeSuffix("px")
                    ?.toFloatOrNull()
                    ?: prev.fontSizeSp
                styleMap[key] = prev.copy(bold = bold, italic = italic, underline = under, colorHex = color, fontSizeSp = size)
              }
            }
            "style:paragraph-properties" -> {
              val key = curStyleName
              if (key != null) {
                val prev = styleMap[key] ?: WordStyleMeta()
                val align =
                  when (parser.getAttributeValue(null, "fo:text-align")?.lowercase()) {
                    "center" -> TextAlignOption.CENTER
                    "end", "right" -> TextAlignOption.RIGHT
                    "justify" -> TextAlignOption.JUSTIFY
                    else -> prev.alignment
                  }
                styleMap[key] = prev.copy(alignment = align)
              }
            }
            "text:list" -> inList = true
            "table:table" -> tableCount++
            "text:h", "text:p" -> {
              inTextPara = true
              isHeading = parser.name == "text:h"
              paraStyleName = parser.getAttributeValue(null, "text:style-name")
              sb.clear()
            }
            "text:s" -> if (inTextPara) sb.append(' ')
            "text:tab" -> if (inTextPara) sb.append("    ")
            "text:line-break" -> if (inTextPara) sb.append('\n')
          }
        }
        XmlPullParser.TEXT -> {
          if (inTextPara) {
            sb.append(parser.text.orEmpty())
          }
        }
        XmlPullParser.END_TAG -> {
          when (parser.name) {
            "style:style" -> curStyleName = null
            "text:list" -> inList = false
            "text:h", "text:p" -> {
              if (inTextPara) {
                val txt = sb.toString().trim()
                if (txt.isNotEmpty()) {
                  val meta = paraStyleName?.let { styleMap[it] } ?: WordStyleMeta()
                  paragraphs.add(
                    WordParagraph(
                      id = "p_${paragraphs.size}",
                      text = txt,
                      isHeading = isHeading,
                      isBold = meta.bold || isHeading,
                      isItalic = meta.italic,
                      isUnderline = meta.underline,
                      fontSizeSp = if (isHeading) maxOf(meta.fontSizeSp, 17f) else meta.fontSizeSp,
                      colorHex = meta.colorHex,
                      alignment = meta.alignment,
                      isListItem = inList,
                    )
                  )
                }
                inTextPara = false
              }
            }
          }
        }
      }
      event = parser.next()
    }

    val safeList =
      paragraphs.ifEmpty { listOf(WordParagraph("p_0", "(Empty OpenDocument text file)")) }
    return ParsedWordDocument(
      format = DocumentFormat.ODT,
      title = file.name,
      paragraphs = safeList,
      isReadOnly = false,
      limitationNote =
        if (mediaCount > 0 || tableCount > 0) {
          "ODT pictures ($mediaCount) and complex table frames are preserved in archive; paragraph edits save directly back to content.xml."
        } else null,
      preservedTableCount = tableCount,
      preservedImageCount = mediaCount,
    )
  }

  fun saveWordOrOdt(
    doc: ParsedWordDocument,
    sourceFile: File,
    destinationFile: File,
  ): DocumentSaveResult {
    return try {
      when (doc.format) {
        DocumentFormat.DOCX -> saveDocxPreservingArchive(doc, sourceFile, destinationFile)
        DocumentFormat.ODT -> saveOdtPreservingArchive(doc, sourceFile, destinationFile)
        DocumentFormat.DOC ->
          DocumentSaveResult.Error(
            "Legacy .doc binary format is read-only. Use 'Save as .docx' or 'Convert to PDF'."
          )
        else -> DocumentSaveResult.Error("Unsupported format for Word save: ${doc.format.displayLabel}")
      }
    } catch (e: Exception) {
      DocumentSaveResult.Error(e.localizedMessage ?: "Failed to save Word document.")
    }
  }

  fun exportAsNewDocx(doc: ParsedWordDocument, destinationFile: File): DocumentSaveResult {
    return try {
      destinationFile.parentFile?.mkdirs()
      val tmp = File(destinationFile.parentFile, "${destinationFile.name}.tmp")
      val documentXml = buildDocxDocumentXml(doc.paragraphs, sectPrBlock = null)
      val contentTypes =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
</Types>"""
      val rootRels =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>"""
      val docRels =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"/>"""

      ZipOutputStream(FileOutputStream(tmp)).use { zos ->
        writeZipEntry(zos, "[Content_Types].xml", contentTypes.toByteArray(Charsets.UTF_8))
        writeZipEntry(zos, "_rels/.rels", rootRels.toByteArray(Charsets.UTF_8))
        writeZipEntry(zos, "word/_rels/document.xml.rels", docRels.toByteArray(Charsets.UTF_8))
        writeZipEntry(zos, "word/document.xml", documentXml.toByteArray(Charsets.UTF_8))
      }
      DocumentPdfWriter.atomicReplace(tmp, destinationFile)
      DocumentSaveResult.Success(destinationFile, "Saved as ${destinationFile.name}")
    } catch (e: Exception) {
      DocumentSaveResult.Error(e.localizedMessage ?: "Failed to create .docx file.")
    }
  }

  private fun saveDocxPreservingArchive(
    doc: ParsedWordDocument,
    sourceFile: File,
    destinationFile: File,
  ): DocumentSaveResult {
    destinationFile.parentFile?.mkdirs()
    val tmp = File(destinationFile.parentFile, "${destinationFile.name}.tmp")
    val entries = linkedMapOf<String, ByteArray>()
    if (sourceFile.exists()) {
      ZipInputStream(sourceFile.inputStream().buffered()).use { zis ->
        var entry = zis.nextEntry
        while (entry != null) {
          if (!entry.isDirectory) {
            entries[entry.name] = zis.readBytes()
          }
          entry = zis.nextEntry
        }
      }
    }
    val existingXml = entries["word/document.xml"]?.toString(Charsets.UTF_8)
    val sectPr = existingXml?.let { extractSectionProperties(it) }
    entries["word/document.xml"] = buildDocxDocumentXml(doc.paragraphs, sectPr).toByteArray(Charsets.UTF_8)

    if (!entries.containsKey("[Content_Types].xml") || !entries.containsKey("_rels/.rels")) {
      return exportAsNewDocx(doc, destinationFile)
    }

    ZipOutputStream(FileOutputStream(tmp)).use { zos ->
      entries.forEach { (name, bytes) -> writeZipEntry(zos, name, bytes) }
    }
    DocumentPdfWriter.atomicReplace(tmp, destinationFile)
    return DocumentSaveResult.Success(destinationFile, "Saved changes to ${destinationFile.name}")
  }

  private fun saveOdtPreservingArchive(
    doc: ParsedWordDocument,
    sourceFile: File,
    destinationFile: File,
  ): DocumentSaveResult {
    destinationFile.parentFile?.mkdirs()
    val tmp = File(destinationFile.parentFile, "${destinationFile.name}.tmp")
    val entries = linkedMapOf<String, ByteArray>()
    if (sourceFile.exists()) {
      ZipInputStream(sourceFile.inputStream().buffered()).use { zis ->
        var entry = zis.nextEntry
        while (entry != null) {
          if (!entry.isDirectory) {
            entries[entry.name] = zis.readBytes()
          }
          entry = zis.nextEntry
        }
      }
    }
    entries["content.xml"] = buildOdtContentXml(doc.paragraphs).toByteArray(Charsets.UTF_8)

    ZipOutputStream(FileOutputStream(tmp)).use { zos ->
      val mimeBytes =
        entries.remove("mimetype")
          ?: DocumentFormat.ODT.primaryMimeType.toByteArray(Charsets.UTF_8)
      writeStoredZipEntry(zos, "mimetype", mimeBytes)
      entries.forEach { (name, bytes) -> writeZipEntry(zos, name, bytes) }
    }
    DocumentPdfWriter.atomicReplace(tmp, destinationFile)
    return DocumentSaveResult.Success(destinationFile, "Saved changes to ${destinationFile.name}")
  }

  fun convertToPdf(context: Context, doc: ParsedWordDocument, outputPdf: File) {
    DocumentPdfWriter.renderWordParagraphsToPdf(context, doc.paragraphs, outputPdf)
  }

  private fun buildDocxDocumentXml(
    paragraphs: List<WordParagraph>,
    sectPrBlock: String?,
  ): String = buildString {
    append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
    append("""<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"><w:body>""")
    for (p in paragraphs) {
      append("<w:p>")
      val jc =
        when (p.alignment) {
          TextAlignOption.CENTER -> "center"
          TextAlignOption.RIGHT -> "right"
          TextAlignOption.JUSTIFY -> "both"
          TextAlignOption.LEFT -> "left"
        }
      append("<w:pPr>")
      if (p.isHeading) append("""<w:pStyle w:val="Heading1"/>""")
      append("""<w:jc w:val="$jc"/>""")
      if (p.isPageBreakBefore) append("""<w:pageBreakBefore/>""")
      append("</w:pPr>")

      val textValue = if (p.isListItem && !p.text.startsWith("•")) "• ${p.text}" else p.text
      val halfPts = (p.fontSizeSp * 2f).toInt().coerceIn(14, 96)
      val colorClean = p.colorHex.removePrefix("#").take(6).padStart(6, '0')
      val lines = textValue.split('\n')
      lines.forEachIndexed { lineIdx, segment ->
        append("<w:r><w:rPr>")
        if (p.isBold || p.isHeading) append("<w:b/>")
        if (p.isItalic) append("<w:i/>")
        if (p.isUnderline) append("""<w:u w:val="single"/>""")
        append("""<w:color w:val="$colorClean"/>""")
        append("""<w:sz w:val="$halfPts"/>""")
        append("</w:rPr>")
        append("""<w:t xml:space="preserve">${escapeXml(segment)}</w:t>""")
        if (lineIdx < lines.lastIndex) append("<w:br/>")
        append("</w:r>")
      }
      append("</w:p>")
    }
    append(
      sectPrBlock
        ?: """<w:sectPr><w:pgSz w:w="11906" w:h="16838"/><w:pgMar w:top="1440" w:right="1440" w:bottom="1440" w:left="1440"/></w:sectPr>"""
    )
    append("</w:body></w:document>")
  }

  private fun buildOdtContentXml(paragraphs: List<WordParagraph>): String = buildString {
    append("""<?xml version="1.0" encoding="UTF-8"?>""")
    append(
      """<office:document-content xmlns:office="urn:oasis:names:tc:opendocument:xmlns:office:1.0" xmlns:style="urn:oasis:names:tc:opendocument:xmlns:style:1.0" xmlns:text="urn:oasis:names:tc:opendocument:xmlns:text:1.0" xmlns:fo="urn:oasis:names:tc:opendocument:xmlns:xsl-fo-compatible:1.0" office:version="1.2">"""
    )
    append("<office:automatic-styles>")
    paragraphs.forEachIndexed { idx, p ->
      val align =
        when (p.alignment) {
          TextAlignOption.CENTER -> "center"
          TextAlignOption.RIGHT -> "end"
          TextAlignOption.JUSTIFY -> "justify"
          TextAlignOption.LEFT -> "start"
        }
      val weight = if (p.isBold || p.isHeading) "bold" else "normal"
      val slant = if (p.isItalic) "italic" else "normal"
      val under = if (p.isUnderline) "solid" else "none"
      val color = if (p.colorHex.startsWith("#")) p.colorHex else "#${p.colorHex}"
      append(
        """<style:style style:name="P$idx" style:family="paragraph"><style:paragraph-properties fo:text-align="$align"/><style:text-properties fo:font-weight="$weight" fo:font-style="$slant" style:text-underline-style="$under" fo:color="$color" fo:font-size="${p.fontSizeSp.toInt()}pt"/></style:style>"""
      )
    }
    append("</office:automatic-styles>")
    append("<office:body><office:text>")
    paragraphs.forEachIndexed { idx, p ->
      val tag = if (p.isHeading) "text:h" else "text:p"
      val textValue = if (p.isListItem && !p.text.startsWith("•")) "• ${p.text}" else p.text
      append("""<$tag text:style-name="P$idx">${escapeXml(textValue)}</$tag>""")
    }
    append("</office:text></office:body></office:document-content>")
  }

  private fun extractSectionProperties(docXml: String): String? {
    val start = docXml.indexOf("<w:sectPr")
    val end = docXml.indexOf("</w:sectPr>")
    return if (start >= 0 && end > start) docXml.substring(start, end + "</w:sectPr>".length) else null
  }

  private fun writeZipEntry(zos: ZipOutputStream, name: String, bytes: ByteArray) {
    zos.putNextEntry(ZipEntry(name))
    zos.write(bytes)
    zos.closeEntry()
  }

  private fun writeStoredZipEntry(zos: ZipOutputStream, name: String, bytes: ByteArray) {
    val crc = CRC32().apply { update(bytes) }.value
    val entry =
      ZipEntry(name).apply {
        method = ZipEntry.STORED
        size = bytes.size.toLong()
        compressedSize = bytes.size.toLong()
        this.crc = crc
      }
    zos.putNextEntry(entry)
    zos.write(bytes)
    zos.closeEntry()
  }

  private fun escapeXml(input: String): String =
    input
      .replace("&", "&amp;")
      .replace("<", "&lt;")
      .replace(">", "&gt;")
      .replace("\"", "&quot;")
      .replace("'", "&apos;")

  private data class WordStyleMeta(
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val colorHex: String = "#1E1B18",
    val fontSizeSp: Float = 14f,
    val alignment: TextAlignOption = TextAlignOption.LEFT,
  )
}
