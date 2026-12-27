package com.example.pdf

import android.content.Context
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument as AndroidPdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.perf.PdfBoxInitializer
import com.example.security.OfficeArchiveSecurity
import com.example.security.UriBoundaryValidator
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import org.xmlpull.v1.XmlPullParser

/**
 * 100% offline OOXML <-> PDF converter supporting .docx and .pptx documents
 * without any cloud uploads or external server dependencies.
 */
object OfficeConverter {

  private data class ParsedParagraph(
    val text: String,
    val isHeading: Boolean = false,
    val isBold: Boolean = false,
    val isItalic: Boolean = false,
    val isListItem: Boolean = false,
    val isPageBreakBefore: Boolean = false,
  )

  fun convertUniversalFileToPdf(
    context: Context,
    inputFile: File,
    format: com.example.document.DocumentFormat,
    outputPdf: File,
  ) {
    com.example.document.UniversalDocumentFacade.convertFileToPdf(
      context = context,
      inputFile = inputFile,
      format = format,
      outputPdf = outputPdf,
    )
  }

  fun convertDocxToPdf(context: Context, uri: Uri, outputPdf: File) {
    UriBoundaryValidator.requireExternalImportUri(context, uri)
    PdfBoxInitializer.ensureInitialized(context)
    val rawBytes =
      context.contentResolver.openInputStream(uri)?.use {
        OfficeArchiveSecurity.readStreamWithLimit(
          inputStream = it,
          maxBytes = OfficeArchiveSecurity.MAX_RAW_ARCHIVE_BYTES.toLong(),
          label = ".docx file",
        )
      } ?: error("Unable to open the selected .docx file.")

    if (
      rawBytes.size >= 4 &&
        rawBytes[0] == 0xD0.toByte() &&
        rawBytes[1] == 0xCF.toByte() &&
        rawBytes[2] == 0x11.toByte() &&
        rawBytes[3] == 0xE0.toByte()
    ) {
      val tmpDoc = File.createTempFile("legacy_", ".doc", context.cacheDir)
      try {
        tmpDoc.writeBytes(rawBytes)
        val parsed =
          runCatching { com.example.document.Ole2BinaryReader.parseLegacyDoc(tmpDoc) }
            .getOrElse { err ->
              throw IllegalArgumentException(
                "Legacy binary .doc files must be valid OLE2 archives or re-saved as .docx (${err.message}).",
                err,
              )
            }
        com.example.document.WordOdfDocumentEngine.convertToPdf(context, parsed, outputPdf)
        return
      } finally {
        tmpDoc.delete()
      }
    }

    var documentXmlBytes: ByteArray? = null
    OfficeArchiveSecurity.scanZipEntries(ByteArrayInputStream(rawBytes)) { entry, readBytes ->
      if (entry.name == "word/document.xml") {
        documentXmlBytes = readBytes()
        false
      } else {
        true
      }
    }

    val xmlBytes =
      documentXmlBytes ?: error("Selected file is not a valid Word (.docx) document.")
    val paragraphs = parseDocxParagraphs(xmlBytes)
    if (paragraphs.isEmpty()) {
      renderParagraphsToPdf(listOf(ParsedParagraph("(Empty Word document)")), outputPdf)
    } else {
      renderParagraphsToPdf(paragraphs, outputPdf)
    }
  }

  fun convertPptxToPdf(context: Context, uri: Uri, outputPdf: File) {
    UriBoundaryValidator.requireExternalImportUri(context, uri)
    PdfBoxInitializer.ensureInitialized(context)
    val rawBytes =
      context.contentResolver.openInputStream(uri)?.use {
        OfficeArchiveSecurity.readStreamWithLimit(
          inputStream = it,
          maxBytes = OfficeArchiveSecurity.MAX_RAW_ARCHIVE_BYTES.toLong(),
          label = ".pptx file",
        )
      } ?: error("Unable to open the selected .pptx file.")
    val slidesMap = mutableMapOf<Int, ByteArray>()
    val regex = Regex("""ppt/slides/slide(\d+)\.xml""")
    OfficeArchiveSecurity.scanZipEntries(ByteArrayInputStream(rawBytes)) { entry, readBytes ->
      val match = regex.matchEntire(entry.name)
      if (match != null) {
        val slideNum = match.groupValues[1].toIntOrNull() ?: 0
        slidesMap[slideNum] = readBytes()
      }
      true
    }

    require(slidesMap.isNotEmpty()) { "Selected file is not a valid PowerPoint (.pptx) deck." }
    val sortedSlides = slidesMap.toSortedMap()

    PDDocument().use { doc ->
      sortedSlides.forEach { (slideNum, xmlBytes) ->
        val lines = parsePptxSlideLines(xmlBytes)
        val slideRect = PDRectangle(792f, 540f)
        val page = PDPage(slideRect)
        doc.addPage(page)
        PDPageContentStream(doc, page).use { stream ->
          stream.setNonStrokingColor(214, 31, 38)
          stream.beginText()
          stream.setFont(PDType1Font.HELVETICA_BOLD, 20f)
          stream.newLineAtOffset(46f, 486f)
          stream.showText("Slide $slideNum")
          stream.endText()

          stream.setStrokingColor(35, 31, 29)
          stream.setLineWidth(1.5f)
          stream.moveTo(46f, 474f)
          stream.lineTo(746f, 474f)
          stream.stroke()

          var y = 442f
          stream.setNonStrokingColor(30, 27, 24)
          val bodyLines = if (lines.isEmpty()) listOf("(Empty slide)") else lines
          for (rawLine in bodyLines) {
            val wrapped = wrapLine(sanitizePdfText(rawLine), 86)
            for (chunk in wrapped) {
              if (y < 42f) break
              stream.beginText()
              stream.setFont(PDType1Font.HELVETICA, 14f)
              stream.newLineAtOffset(50f, y)
              stream.showText(chunk)
              stream.endText()
              y -= 21f
            }
            y -= 8f
            if (y < 42f) break
          }
        }
      }
      doc.save(outputPdf)
    }
  }

  suspend fun convertPdfToDocx(
    pdfFile: File,
    outputDocx: File,
    ocrFallback: suspend (Int) -> String,
  ) {
    val pageTexts = mutableListOf<String>()
    PDDocument.load(pdfFile).use { doc ->
      val stripper = PDFTextStripper()
      for (i in 0 until doc.numberOfPages) {
        stripper.startPage = i + 1
        stripper.endPage = i + 1
        var txt = stripper.getText(doc).trim()
        if (txt.isBlank()) {
          txt = ocrFallback(i).trim()
        }
        pageTexts.add(txt.ifBlank { "(Page ${i + 1} has no extractable text.)" })
      }
    }

    val documentXml = buildString {
      append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
      append(
        """<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"><w:body>"""
      )
      pageTexts.forEachIndexed { idx, pageText ->
        append(
          """<w:p><w:r><w:rPr><w:b/><w:sz w:val="28"/></w:rPr><w:t>${escapeXml("Page ${idx + 1}")}</w:t></w:r></w:p>"""
        )
        pageText.lines().forEach { line ->
          append(
            """<w:p><w:r><w:t xml:space="preserve">${escapeXml(line)}</w:t></w:r></w:p>"""
          )
        }
        if (idx < pageTexts.lastIndex) {
          append("""<w:p><w:r><w:br w:type="page"/></w:r></w:p>""")
        }
      }
      append(
        """<w:sectPr><w:pgSz w:w="11906" w:h="16838"/><w:pgMar w:top="1440" w:right="1440" w:bottom="1440" w:left="1440"/></w:sectPr>"""
      )
      append("""</w:body></w:document>""")
    }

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

    ZipOutputStream(FileOutputStream(outputDocx)).use { zip ->
      writeZipText(zip, "[Content_Types].xml", contentTypes)
      writeZipText(zip, "_rels/.rels", rootRels)
      writeZipText(zip, "word/_rels/document.xml.rels", docRels)
      writeZipText(zip, "word/document.xml", documentXml)
    }
  }

  suspend fun convertPdfToPptx(
    pageCount: Int,
    renderSlideJpeg: suspend (Int) -> ByteArray?,
    outputPptx: File,
  ) {
    require(pageCount > 0) { "PDF has no pages to export." }
    val slideImages = mutableListOf<ByteArray>()
    for (i in 0 until pageCount) {
      val bytes = renderSlideJpeg(i)
      if (bytes != null) slideImages.add(bytes)
    }
    require(slideImages.isNotEmpty()) { "Could not render PDF pages into slides." }

    val slideCount = slideImages.size
    val cx = 9144000L // 10 inches in EMUs
    val cy = 6858000L // 7.5 inches in EMUs

    val contentTypes = buildString {
      append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
      append("""<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""")
      append(
        """<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>"""
      )
      append("""<Default Extension="xml" ContentType="application/xml"/>""")
      append("""<Default Extension="jpg" ContentType="image/jpeg"/>""")
      append(
        """<Override PartName="/ppt/presentation.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.presentation.main+xml"/>"""
      )
      append(
        """<Override PartName="/ppt/slideMasters/slideMaster1.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slideMaster+xml"/>"""
      )
      append(
        """<Override PartName="/ppt/slideLayouts/slideLayout1.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slideLayout+xml"/>"""
      )
      append(
        """<Override PartName="/ppt/theme/theme1.xml" ContentType="application/vnd.openxmlformats-officedocument.theme+xml"/>"""
      )
      for (i in 1..slideCount) {
        append(
          """<Override PartName="/ppt/slides/slide$i.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slide+xml"/>"""
        )
      }
      append("""</Types>""")
    }

    val rootRels =
      """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="ppt/presentation.xml"/>
</Relationships>"""

    val presXml = buildString {
      append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
      append(
        """<p:presentation xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">"""
      )
      append("""<p:sldMasterIdLst><p:sldMasterId id="2147483648" r:id="rId1"/></p:sldMasterIdLst>""")
      append("""<p:sldIdLst>""")
      for (i in 1..slideCount) {
        append("""<p:sldId id="${255 + i}" r:id="rId${i + 2}"/>""")
      }
      append("""</p:sldIdLst>""")
      append("""<p:sldSz cx="$cx" cy="$cy" type="screen4x3"/><p:notesSz cx="$cy" cy="$cx"/>""")
      append("""</p:presentation>""")
    }

    val presRels = buildString {
      append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
      append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
      append(
        """<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideMaster" Target="slideMasters/slideMaster1.xml"/>"""
      )
      append(
        """<Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/theme" Target="theme/theme1.xml"/>"""
      )
      for (i in 1..slideCount) {
        append(
          """<Relationship Id="rId${i + 2}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slide" Target="slides/slide$i.xml"/>"""
        )
      }
      append("""</Relationships>""")
    }

    val slideMasterXml =
      """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:sldMaster xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
  <p:cSld><p:bg><p:bgRef idx="1001"><a:schemeClr val="bg1"/></p:bgRef></p:bg><p:spTree><p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr><p:grpSpPr/></p:spTree></p:cSld>
  <p:clrMap bg1="lt1" tx1="dk1" bg2="lt2" tx2="dk2" accent1="accent1" accent2="accent2" accent3="accent3" accent4="accent4" accent5="accent5" accent6="accent6" hlink="hlink" folHlink="folHlink"/>
  <p:sldLayoutIdLst><p:sldLayoutId id="2147483649" r:id="rId1"/></p:sldLayoutIdLst>
</p:sldMaster>"""

    val slideMasterRels =
      """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideLayout" Target="../slideLayouts/slideLayout1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/theme" Target="../theme/theme1.xml"/>
</Relationships>"""

    val slideLayoutXml =
      """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:sldLayout xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main" type="blank">
  <p:cSld name="Blank"><p:spTree><p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr><p:grpSpPr/></p:spTree></p:cSld>
</p:sldLayout>"""

    val slideLayoutRels =
      """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideMaster" Target="../slideMasters/slideMaster1.xml"/>
</Relationships>"""

    val themeXml =
      """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<a:theme xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" name="PocketPDF">
  <a:themeElements>
    <a:clrScheme name="PocketPDF"><a:dk1><a:srgbClr val="1E1B18"/></a:dk1><a:lt1><a:srgbClr val="FFFDF8"/></a:lt1><a:dk2><a:srgbClr val="5A534A"/></a:dk2><a:lt2><a:srgbClr val="FBF7EE"/></a:lt2><a:accent1><a:srgbClr val="D61F26"/></a:accent1><a:accent2><a:srgbClr val="1E40AF"/></a:accent2><a:accent3><a:srgbClr val="0F766E"/></a:accent3><a:accent4><a:srgbClr val="D97706"/></a:accent4><a:accent5><a:srgbClr val="7C3AED"/></a:accent5><a:accent6><a:srgbClr val="059669"/></a:accent6><a:hlink><a:srgbClr val="1E40AF"/></a:hlink><a:folHlink><a:srgbClr val="5A534A"/></a:folHlink></a:clrScheme>
    <a:fontScheme name="PocketPDF"><a:majorFont><a:latin typeface="Calibri"/></a:majorFont><a:minorFont><a:latin typeface="Calibri"/></a:minorFont></a:fontScheme>
    <a:fmtScheme name="PocketPDF"><a:fillStyleLst><a:solidFill><a:schemeClr val="phClr"/></a:solidFill></a:fillStyleLst><a:lnStyleLst><a:ln w="9525"><a:solidFill><a:schemeClr val="phClr"/></a:solidFill></a:ln></a:lnStyleLst><a:effectStyleLst><a:effectStyle><a:effectLst/></a:effectStyle></a:effectStyleLst><a:bgFillStyleLst><a:solidFill><a:schemeClr val="phClr"/></a:solidFill></a:bgFillStyleLst></a:fmtScheme>
  </a:themeElements>
</a:theme>"""

    ZipOutputStream(FileOutputStream(outputPptx)).use { zip ->
      writeZipText(zip, "[Content_Types].xml", contentTypes)
      writeZipText(zip, "_rels/.rels", rootRels)
      writeZipText(zip, "ppt/presentation.xml", presXml)
      writeZipText(zip, "ppt/_rels/presentation.xml.rels", presRels)
      writeZipText(zip, "ppt/slideMasters/slideMaster1.xml", slideMasterXml)
      writeZipText(zip, "ppt/slideMasters/_rels/slideMaster1.xml.rels", slideMasterRels)
      writeZipText(zip, "ppt/slideLayouts/slideLayout1.xml", slideLayoutXml)
      writeZipText(zip, "ppt/slideLayouts/_rels/slideLayout1.xml.rels", slideLayoutRels)
      writeZipText(zip, "ppt/theme/theme1.xml", themeXml)

      slideImages.forEachIndexed { idx, jpgBytes ->
        val n = idx + 1
        writeZipBytes(zip, "ppt/media/slide$n.jpg", jpgBytes)
        val slideRel =
          """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideLayout" Target="../slideLayouts/slideLayout1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="../media/slide$n.jpg"/>
</Relationships>"""
        val slideXml =
          """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:sld xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
  <p:cSld><p:spTree>
    <p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr><p:grpSpPr/>
    <p:pic>
      <p:nvPicPr><p:cNvPr id="2" name="Slide $n"/><p:cNvPicPr/><p:nvPr/></p:nvPicPr>
      <p:blipFill><a:blip r:embed="rId2"/><a:stretch><a:fillRect/></a:stretch></p:blipFill>
      <p:spPr><a:xfrm><a:off x="457200" y="228600"/><a:ext cx="${cx - 914400}" cy="${cy - 457200}"/></a:xfrm><a:prstGeom prst="rect"><a:avLst/></a:prstGeom></p:spPr>
    </p:pic>
  </p:spTree></p:cSld>
</p:sld>"""
        writeZipText(zip, "ppt/slides/_rels/slide$n.xml.rels", slideRel)
        writeZipText(zip, "ppt/slides/slide$n.xml", slideXml)
      }
    }
  }

  private fun parseDocxParagraphs(xmlBytes: ByteArray): List<ParsedParagraph> {
    val result = mutableListOf<ParsedParagraph>()
    val parser = OfficeArchiveSecurity.newSafePullParser(xmlBytes)

    var inParagraph = false
    var inRunProps = false
    var inTableRow = false
    var inTableCell = false
    var isHeading = false
    var isBold = false
    var isItalic = false
    var isListItem = false
    var pendingPageBreak = false
    val sb = StringBuilder()
    val currentRowCells = mutableListOf<String>()
    val currentCellText = StringBuilder()

    var event = parser.eventType
    while (event != XmlPullParser.END_DOCUMENT) {
      when (event) {
        XmlPullParser.START_TAG -> {
          when (parser.name) {
            "w:tr" -> {
              inTableRow = true
              currentRowCells.clear()
            }
            "w:tc" -> {
              if (inTableRow) {
                inTableCell = true
                currentCellText.clear()
              }
            }
            "w:p" -> {
              inParagraph = true
              isHeading = false
              isBold = false
              isItalic = false
              isListItem = false
              sb.clear()
            }
            "w:rPr" -> inRunProps = true
            "w:pStyle" -> {
              val styleVal = parser.getAttributeValue(null, "w:val") ?: ""
              if (
                styleVal.contains("Heading", ignoreCase = true) ||
                  styleVal.contains("Title", ignoreCase = true) ||
                  styleVal.contains("Subtitle", ignoreCase = true)
              ) {
                isHeading = true
              }
            }
            "w:numPr" -> if (inParagraph) isListItem = true
            "w:b" -> {
              val valAttr = parser.getAttributeValue(null, "w:val")
              if (inRunProps && valAttr != "0" && valAttr != "false") isBold = true
            }
            "w:i" -> {
              val valAttr = parser.getAttributeValue(null, "w:val")
              if (inRunProps && valAttr != "0" && valAttr != "false") isItalic = true
            }
            "w:t" -> {
              if (inParagraph) {
                sb.append(parser.nextText())
              }
            }
            "w:tab" -> if (inParagraph) sb.append("    ")
            "w:br" -> {
              val breakType = parser.getAttributeValue(null, "w:type")
              if (breakType == "page") {
                pendingPageBreak = true
              } else if (inParagraph) {
                sb.append("\n")
              }
            }
            "w:pageBreakBefore" -> {
              val valAttr = parser.getAttributeValue(null, "w:val")
              if (valAttr != "0" && valAttr != "false") pendingPageBreak = true
            }
          }
        }
        XmlPullParser.END_TAG -> {
          when (parser.name) {
            "w:rPr" -> inRunProps = false
            "w:p" -> {
              if (inParagraph) {
                val txt = sb.toString().trim()
                if (inTableCell) {
                  if (txt.isNotEmpty()) {
                    if (currentCellText.isNotEmpty()) currentCellText.append(" ")
                    currentCellText.append(txt)
                  }
                } else if (txt.isNotEmpty()) {
                  val formatted = if (isListItem) "• $txt" else txt
                  result.add(
                    ParsedParagraph(
                      text = formatted,
                      isHeading = isHeading,
                      isBold = isBold,
                      isItalic = isItalic,
                      isListItem = isListItem,
                      isPageBreakBefore = pendingPageBreak && result.isNotEmpty(),
                    )
                  )
                  pendingPageBreak = false
                }
                inParagraph = false
              }
            }
            "w:tc" -> {
              if (inTableRow && inTableCell) {
                currentRowCells.add(currentCellText.toString().trim())
                inTableCell = false
              }
            }
            "w:tr" -> {
              if (inTableRow) {
                val nonEmpty = currentRowCells.filter { it.isNotEmpty() }
                if (nonEmpty.isNotEmpty()) {
                  result.add(
                    ParsedParagraph(
                      text = nonEmpty.joinToString("  |  "),
                      isPageBreakBefore = pendingPageBreak && result.isNotEmpty(),
                    )
                  )
                  pendingPageBreak = false
                }
                inTableRow = false
              }
            }
          }
        }
      }
      event = parser.next()
    }
    return result
  }

  private fun parsePptxSlideLines(xmlBytes: ByteArray): List<String> {
    val result = mutableListOf<String>()
    val parser = OfficeArchiveSecurity.newSafePullParser(xmlBytes)

    var inPara = false
    val sb = StringBuilder()
    var event = parser.eventType
    while (event != XmlPullParser.END_DOCUMENT) {
      when (event) {
        XmlPullParser.START_TAG -> {
          when (parser.name) {
            "a:p" -> {
              inPara = true
              sb.clear()
            }
            "a:t" -> {
              if (inPara) sb.append(parser.nextText())
            }
          }
        }
        XmlPullParser.END_TAG -> {
          if (parser.name == "a:p" && inPara) {
            val txt = sb.toString().trim()
            if (txt.isNotEmpty()) result.add(txt)
            inPara = false
          }
        }
      }
      event = parser.next()
    }
    return result
  }

  private fun renderParagraphsToPdf(paragraphs: List<ParsedParagraph>, outputPdf: File) {
    outputPdf.parentFile?.mkdirs()
    val hasNonWinAnsi =
      paragraphs.any { para ->
        normalizeCommonPunctuation(para.text).any { ch ->
          ch != '\n' && ch != '\t' && (ch.code < 0x20 || ch.code > 0x7E)
        }
      }
    if (hasNonWinAnsi) {
      renderParagraphsUnicodePdf(paragraphs, outputPdf)
    } else {
      renderParagraphsPdfBox(paragraphs, outputPdf)
    }
  }

  private fun renderParagraphsPdfBox(paragraphs: List<ParsedParagraph>, outputPdf: File) {
    PDDocument().use { doc ->
      var page = PDPage(PDRectangle.A4)
      doc.addPage(page)
      var stream = PDPageContentStream(doc, page)
      var y = 780f

      try {
        for (para in paragraphs) {
          if (para.isPageBreakBefore) {
            stream.close()
            page = PDPage(PDRectangle.A4)
            doc.addPage(page)
            stream = PDPageContentStream(doc, page)
            y = 780f
          }
          val font =
            when {
              para.isHeading || para.isBold -> PDType1Font.HELVETICA_BOLD
              para.isItalic -> PDType1Font.HELVETICA_OBLIQUE
              else -> PDType1Font.HELVETICA
            }
          val fontSize = if (para.isHeading) 15f else 11.5f
          val lineHeight = if (para.isHeading) 22f else 16.5f
          val maxChars = if (para.isHeading) 62 else 82

          val rawLines = normalizeCommonPunctuation(para.text).lines()
          for (rawLine in rawLines) {
            val chunks = wrapLine(sanitizePdfText(rawLine), maxChars)
            for (chunk in chunks) {
              if (y < 58f) {
                stream.close()
                page = PDPage(PDRectangle.A4)
                doc.addPage(page)
                stream = PDPageContentStream(doc, page)
                y = 780f
              }
              stream.beginText()
              stream.setFont(font, fontSize)
              stream.newLineAtOffset(52f, y)
              stream.showText(chunk)
              stream.endText()
              y -= lineHeight
            }
          }
          y -= if (para.isHeading) 9f else 7f
        }
      } finally {
        stream.close()
      }
      doc.save(outputPdf)
    }
  }

  private fun renderParagraphsUnicodePdf(paragraphs: List<ParsedParagraph>, outputPdf: File) {
    val pageWidth = 595
    val pageHeight = 842
    val marginX = 48
    val marginTop = 52
    val marginBottom = 52
    val contentWidth = pageWidth - marginX * 2
    val pdfDoc = AndroidPdfDocument()

    try {
      var pageNum = 1
      var page =
        pdfDoc.startPage(AndroidPdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
      page.canvas.drawColor(AndroidColor.WHITE)
      var y = marginTop.toFloat()

      for (para in paragraphs) {
        if (para.isPageBreakBefore && y > marginTop + 1f) {
          pdfDoc.finishPage(page)
          pageNum++
          page =
            pdfDoc.startPage(AndroidPdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
          page.canvas.drawColor(AndroidColor.WHITE)
          y = marginTop.toFloat()
        }

        val textStyle =
          when {
            para.isHeading || (para.isBold && !para.isItalic) -> Typeface.BOLD
            para.isBold && para.isItalic -> Typeface.BOLD_ITALIC
            para.isItalic -> Typeface.ITALIC
            else -> Typeface.NORMAL
          }
        val paint =
          TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.BLACK
            textSize = if (para.isHeading) 15.5f else 11.5f
            typeface = Typeface.create(Typeface.SERIF, textStyle)
          }
        val layout =
          StaticLayout.Builder.obtain(para.text, 0, para.text.length, paint, contentWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(3f, 1.18f)
            .setIncludePad(true)
            .build()

        if (y + layout.height > pageHeight - marginBottom && y > marginTop + 1f) {
          pdfDoc.finishPage(page)
          pageNum++
          page =
            pdfDoc.startPage(AndroidPdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
          page.canvas.drawColor(AndroidColor.WHITE)
          y = marginTop.toFloat()
        }

        page.canvas.save()
        page.canvas.translate(marginX.toFloat(), y)
        layout.draw(page.canvas)
        page.canvas.restore()
        y += layout.height + if (para.isHeading) 10f else 7f
      }

      pdfDoc.finishPage(page)
      FileOutputStream(outputPdf).use { fos -> pdfDoc.writeTo(fos) }
    } finally {
      pdfDoc.close()
    }
  }

  private fun normalizeCommonPunctuation(input: String): String =
    input
      .replace("\u2018", "'")
      .replace("\u2019", "'")
      .replace("\u201C", "\"")
      .replace("\u201D", "\"")
      .replace("\u2013", "-")
      .replace("\u2014", "--")
      .replace("\u2022", "-")
      .replace("\u00A0", " ")

  private fun wrapLine(text: String, maxChars: Int): List<String> {
    if (text.length <= maxChars) return listOf(text)
    val words = text.split(" ")
    val out = mutableListOf<String>()
    val cur = StringBuilder()
    for (w in words) {
      if (cur.length + w.length + 1 > maxChars && cur.isNotEmpty()) {
        out.add(cur.toString())
        cur.clear()
      }
      if (cur.isNotEmpty()) cur.append(' ')
      cur.append(w)
    }
    if (cur.isNotEmpty()) out.add(cur.toString())
    return out
  }

  private fun sanitizePdfText(input: String): String =
    input.replace(Regex("[^\\x20-\\x7E]"), " ")

  private fun escapeXml(input: String): String =
    input
      .replace("&", "&amp;")
      .replace("<", "&lt;")
      .replace(">", "&gt;")
      .replace("\"", "&quot;")
      .replace("'", "&apos;")

  private fun writeZipText(zip: ZipOutputStream, entryName: String, content: String) {
    writeZipBytes(zip, entryName, content.toByteArray(Charsets.UTF_8))
  }

  private fun writeZipBytes(zip: ZipOutputStream, entryName: String, bytes: ByteArray) {
    zip.putNextEntry(ZipEntry(entryName))
    zip.write(bytes)
    zip.closeEntry()
  }
}
