package com.example.document

import android.content.Context
import android.util.Xml
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.xml.parsers.DocumentBuilderFactory
import javax.xml.transform.OutputKeys
import javax.xml.transform.TransformerFactory
import javax.xml.transform.dom.DOMSource
import javax.xml.transform.stream.StreamResult
import org.w3c.dom.Element
import org.xmlpull.v1.XmlPullParser

object PresentationDocumentEngine {

  fun parsePresentation(file: File, format: DocumentFormat): ParsedPresentation {
    return when (format) {
      DocumentFormat.PPT -> Ole2BinaryReader.parseLegacyPpt(file)
      DocumentFormat.PPTX -> parsePptx(file)
      DocumentFormat.ODP -> parseOdp(file)
      else -> error("Unsupported presentation format: ${format.displayLabel}")
    }
  }

  private fun parsePptx(file: File): ParsedPresentation {
    val entries = linkedMapOf<String, ByteArray>()
    ZipInputStream(file.inputStream().buffered()).use { zis ->
      var entry = zis.nextEntry
      while (entry != null) {
        if (!entry.isDirectory) entries[entry.name] = zis.readBytes()
        entry = zis.nextEntry
      }
    }

    val slideRegex = Regex("""ppt/slides/slide(\d+)\.xml""")
    val slideEntries =
      entries.keys
        .mapNotNull { name ->
          slideRegex.matchEntire(name)?.groupValues?.get(1)?.toIntOrNull()?.let { num -> num to name }
        }
        .sortedBy { it.first }

    require(slideEntries.isNotEmpty()) { "Corrupted .pptx presentation: no slides found." }

    val slides =
      slideEntries.map { (slideNum, slidePath) ->
        val relPath = "ppt/slides/_rels/slide$slideNum.xml.rels"
        val relTargets = entries[relPath]?.let { parseRels(it) }.orEmpty()
        val slideImages =
          relTargets.values
            .filter { it.contains("media/", ignoreCase = true) }
            .distinct()
            .mapNotNull { relTarget ->
              val resolved = "ppt/${relTarget.removePrefix("../").removePrefix("/")}"
              val imgBytes = entries[resolved] ?: return@mapNotNull null
              val mime =
                when (resolved.substringAfterLast('.', "").lowercase()) {
                  "png" -> "image/png"
                  "webp" -> "image/webp"
                  "bmp" -> "image/bmp"
                  else -> "image/jpeg"
                }
              SlideEmbeddedImage(
                name = resolved.substringAfterLast('/'),
                mimeType = mime,
                bytes = imgBytes,
              )
            }

        val elements = parsePptxSlideElements(slideNum, entries.getValue(slidePath))
        val title =
          elements.firstOrNull { it.isTitle }?.text?.take(64)
            ?: elements.firstOrNull()?.text?.take(64)
            ?: "Slide $slideNum"
        SlideData(
          slideNumber = slideNum,
          title = title,
          textElements = elements,
          images = slideImages,
        )
      }

    return ParsedPresentation(
      format = DocumentFormat.PPTX,
      title = file.name,
      slides = slides,
      isReadOnly = false,
      limitationNote =
        "Slide layouts, backgrounds, shapes, and embedded media are preserved in the .pptx archive; text elements can be edited directly.",
    )
  }

  private fun parseOdp(file: File): ParsedPresentation {
    val entries = linkedMapOf<String, ByteArray>()
    ZipInputStream(file.inputStream().buffered()).use { zis ->
      var entry = zis.nextEntry
      while (entry != null) {
        if (!entry.isDirectory) entries[entry.name] = zis.readBytes()
        entry = zis.nextEntry
      }
    }
    val contentXml = entries["content.xml"] ?: error("Corrupted .odp archive: missing content.xml")

    val slides = mutableListOf<SlideData>()
    val parser = Xml.newPullParser()
    parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
    parser.setInput(ByteArrayInputStream(contentXml), "UTF-8")

    var inPage = false
    var slideNumber = 0
    var pageName = ""
    var inPara = false
    var elements = mutableListOf<SlideTextElement>()
    var images = mutableListOf<SlideEmbeddedImage>()
    val sb = StringBuilder()

    var event = parser.eventType
    while (event != XmlPullParser.END_DOCUMENT) {
      when (event) {
        XmlPullParser.START_TAG -> {
          when (parser.name) {
            "draw:page" -> {
              inPage = true
              slideNumber++
              pageName = parser.getAttributeValue(null, "draw:name") ?: "Slide $slideNumber"
              elements = mutableListOf()
              images = mutableListOf()
            }
            "text:p", "text:h" -> {
              if (inPage) {
                inPara = true
                sb.clear()
              }
            }
            "draw:image" -> {
              if (inPage) {
                val href = parser.getAttributeValue(null, "xlink:href").orEmpty().removePrefix("./")
                val imgBytes = entries[href]
                if (imgBytes != null) {
                  val mime = if (href.endsWith(".png", true)) "image/png" else "image/jpeg"
                  images.add(SlideEmbeddedImage(href.substringAfterLast('/'), mime, imgBytes))
                }
              }
            }
          }
        }
        XmlPullParser.TEXT -> {
          if (inPara) sb.append(parser.text.orEmpty())
        }
        XmlPullParser.END_TAG -> {
          when (parser.name) {
            "text:p", "text:h" -> {
              if (inPara) {
                val txt = sb.toString().trim()
                if (txt.isNotEmpty()) {
                  val idx = elements.size
                  elements.add(
                    SlideTextElement(
                      id = "s${slideNumber}_$idx",
                      shapeIndex = idx,
                      paragraphIndex = idx,
                      text = txt,
                      isTitle = idx == 0,
                      isBold = idx == 0,
                      fontSizeSp = if (idx == 0) 20f else 15f,
                    )
                  )
                }
                inPara = false
              }
            }
            "draw:page" -> {
              if (inPage) {
                slides.add(
                  SlideData(
                    slideNumber = slideNumber,
                    title = elements.firstOrNull()?.text?.take(64) ?: pageName,
                    textElements = elements,
                    images = images,
                  )
                )
                inPage = false
              }
            }
          }
        }
      }
      event = parser.next()
    }

    return ParsedPresentation(
      format = DocumentFormat.ODP,
      title = file.name,
      slides =
        slides.ifEmpty {
          listOf(SlideData(1, "Slide 1", emptyList()))
        },
      isReadOnly = false,
      limitationNote = "OpenDocument slide layouts and Pictures/ assets are preserved when saving text updates.",
    )
  }

  fun savePresentation(
    deck: ParsedPresentation,
    sourceFile: File,
    destinationFile: File,
  ): DocumentSaveResult {
    return try {
      when (deck.format) {
        DocumentFormat.PPTX -> savePptxPreservingArchive(deck, sourceFile, destinationFile)
        DocumentFormat.ODP -> saveOdpPreservingArchive(deck, sourceFile, destinationFile)
        DocumentFormat.PPT ->
          DocumentSaveResult.Error("Legacy .ppt decks are read-only. Use 'Save as .pptx' or 'Convert to PDF'.")
        else -> DocumentSaveResult.Error("Unsupported presentation format: ${deck.format.displayLabel}")
      }
    } catch (e: Exception) {
      DocumentSaveResult.Error(e.localizedMessage ?: "Failed to save presentation.")
    }
  }

  fun exportAsNewPptx(deck: ParsedPresentation, destinationFile: File): DocumentSaveResult {
    return try {
      destinationFile.parentFile?.mkdirs()
      val tmp = File(destinationFile.parentFile, "${destinationFile.name}.tmp")
      val slides = deck.slides.ifEmpty { listOf(SlideData(1, "Slide 1", emptyList())) }
      val cx = 9144000L
      val cy = 6858000L

      val contentTypes = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""")
        append("""<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""")
        append("""<Default Extension="xml" ContentType="application/xml"/>""")
        append("""<Override PartName="/ppt/presentation.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.presentation.main+xml"/>""")
        slides.forEachIndexed { idx, _ ->
          append("""<Override PartName="/ppt/slides/slide${idx + 1}.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slide+xml"/>""")
        }
        append("</Types>")
      }
      val rootRels =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="ppt/presentation.xml"/>
</Relationships>"""
      val presXml = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<p:presentation xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main"><p:sldIdLst>""")
        slides.forEachIndexed { idx, _ ->
          append("""<p:sldId id="${256 + idx}" r:id="rId${idx + 1}"/>""")
        }
        append("""</p:sldIdLst><p:sldSz cx="$cx" cy="$cy" type="screen4x3"/></p:presentation>""")
      }
      val presRels = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
        slides.forEachIndexed { idx, _ ->
          append("""<Relationship Id="rId${idx + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slide" Target="slides/slide${idx + 1}.xml"/>""")
        }
        append("</Relationships>")
      }

      ZipOutputStream(FileOutputStream(tmp)).use { zos ->
        writeZipEntry(zos, "[Content_Types].xml", contentTypes.toByteArray(Charsets.UTF_8))
        writeZipEntry(zos, "_rels/.rels", rootRels.toByteArray(Charsets.UTF_8))
        writeZipEntry(zos, "ppt/presentation.xml", presXml.toByteArray(Charsets.UTF_8))
        writeZipEntry(zos, "ppt/_rels/presentation.xml.rels", presRels.toByteArray(Charsets.UTF_8))
        slides.forEachIndexed { idx, slide ->
          writeZipEntry(zos, "ppt/slides/slide${idx + 1}.xml", buildMinimalPptxSlideXml(slide).toByteArray(Charsets.UTF_8))
        }
      }
      DocumentPdfWriter.atomicReplace(tmp, destinationFile)
      DocumentSaveResult.Success(destinationFile, "Saved as ${destinationFile.name}")
    } catch (e: Exception) {
      DocumentSaveResult.Error(e.localizedMessage ?: "Failed to create .pptx presentation.")
    }
  }

  private fun savePptxPreservingArchive(
    deck: ParsedPresentation,
    sourceFile: File,
    destinationFile: File,
  ): DocumentSaveResult {
    val entries = linkedMapOf<String, ByteArray>()
    if (sourceFile.exists()) {
      ZipInputStream(sourceFile.inputStream().buffered()).use { zis ->
        var entry = zis.nextEntry
        while (entry != null) {
          if (!entry.isDirectory) entries[entry.name] = zis.readBytes()
          entry = zis.nextEntry
        }
      }
    }
    for (slide in deck.slides) {
      val path = "ppt/slides/slide${slide.slideNumber}.xml"
      val originalBytes = entries[path]
      entries[path] =
        if (originalBytes != null) {
          patchPptxSlideXml(originalBytes, slide)
        } else {
          buildMinimalPptxSlideXml(slide).toByteArray(Charsets.UTF_8)
        }
    }

    destinationFile.parentFile?.mkdirs()
    val tmp = File(destinationFile.parentFile, "${destinationFile.name}.tmp")
    ZipOutputStream(FileOutputStream(tmp)).use { zos ->
      entries.forEach { (name, bytes) -> writeZipEntry(zos, name, bytes) }
    }
    DocumentPdfWriter.atomicReplace(tmp, destinationFile)
    return DocumentSaveResult.Success(destinationFile, "Saved presentation to ${destinationFile.name}")
  }

  private fun saveOdpPreservingArchive(
    deck: ParsedPresentation,
    sourceFile: File,
    destinationFile: File,
  ): DocumentSaveResult {
    val entries = linkedMapOf<String, ByteArray>()
    if (sourceFile.exists()) {
      ZipInputStream(sourceFile.inputStream().buffered()).use { zis ->
        var entry = zis.nextEntry
        while (entry != null) {
          if (!entry.isDirectory) entries[entry.name] = zis.readBytes()
          entry = zis.nextEntry
        }
      }
    }
    val existingContent = entries["content.xml"]
    if (existingContent != null) {
      entries["content.xml"] = patchOdpContentXml(existingContent, deck)
    }

    destinationFile.parentFile?.mkdirs()
    val tmp = File(destinationFile.parentFile, "${destinationFile.name}.tmp")
    ZipOutputStream(FileOutputStream(tmp)).use { zos ->
      val mimeBytes =
        entries.remove("mimetype")
          ?: DocumentFormat.ODP.primaryMimeType.toByteArray(Charsets.UTF_8)
      writeStoredZipEntry(zos, "mimetype", mimeBytes)
      entries.forEach { (name, bytes) -> writeZipEntry(zos, name, bytes) }
    }
    DocumentPdfWriter.atomicReplace(tmp, destinationFile)
    return DocumentSaveResult.Success(destinationFile, "Saved OpenDocument slides to ${destinationFile.name}")
  }

  fun convertToPdf(context: Context, deck: ParsedPresentation, outputPdf: File) {
    DocumentPdfWriter.renderPresentationToPdf(context, deck, outputPdf)
  }

  private fun parsePptxSlideElements(slideNum: Int, xmlBytes: ByteArray): List<SlideTextElement> {
    val elements = mutableListOf<SlideTextElement>()
    val parser = Xml.newPullParser()
    parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
    parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")

    var shapeIdx = -1
    var paraIdx = 0
    var inPara = false
    var isTitle = false
    var isBold = false
    var isItalic = false
    var fontSizeSp = 16f
    var colorHex = "#1E1B18"
    val sb = StringBuilder()

    var event = parser.eventType
    while (event != XmlPullParser.END_DOCUMENT) {
      when (event) {
        XmlPullParser.START_TAG -> {
          when (parser.name) {
            "p:sp" -> {
              shapeIdx++
              isTitle = false
            }
            "p:ph" -> {
              val phType = parser.getAttributeValue(null, "type").orEmpty()
              if (phType.contains("title", true)) isTitle = true
            }
            "a:p" -> {
              inPara = true
              isBold = isTitle
              isItalic = false
              fontSizeSp = if (isTitle) 22f else 15f
              colorHex = "#1E1B18"
              sb.clear()
            }
            "a:rPr" -> {
              if (inPara) {
                val b = parser.getAttributeValue(null, "b")
                if (b == "1" || b == "true") isBold = true
                val i = parser.getAttributeValue(null, "i")
                if (i == "1" || i == "true") isItalic = true
                val sz = parser.getAttributeValue(null, "sz")?.toFloatOrNull()
                if (sz != null && sz in 800f..7200f) fontSizeSp = sz / 100f
              }
            }
            "a:srgbClr" -> {
              if (inPara) {
                val v = parser.getAttributeValue(null, "val").orEmpty()
                if (v.length == 6) colorHex = "#${v.uppercase()}"
              }
            }
            "a:t" -> if (inPara) sb.append(parser.nextText())
            "a:br" -> if (inPara) sb.append('\n')
          }
        }
        XmlPullParser.END_TAG -> {
          if (parser.name == "a:p" && inPara) {
            val txt = sb.toString().trim()
            if (txt.isNotEmpty()) {
              elements.add(
                SlideTextElement(
                  id = "s${slideNum}_${paraIdx}",
                  shapeIndex = maxOf(0, shapeIdx),
                  paragraphIndex = paraIdx,
                  text = txt,
                  isTitle = isTitle || elements.isEmpty(),
                  isBold = isBold,
                  isItalic = isItalic,
                  fontSizeSp = fontSizeSp,
                  colorHex = colorHex,
                )
              )
              paraIdx++
            }
            inPara = false
          }
        }
      }
      event = parser.next()
    }
    return elements
  }

  private fun patchPptxSlideXml(originalXml: ByteArray, slide: SlideData): ByteArray {
    val factory = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = false }
    val doc = factory.newDocumentBuilder().parse(ByteArrayInputStream(originalXml))
    val pNodes = doc.getElementsByTagName("a:p")
    val nonEmptyParagraphs = mutableListOf<Element>()
    for (i in 0 until pNodes.length) {
      val el = pNodes.item(i) as? Element ?: continue
      val tNodes = el.getElementsByTagName("a:t")
      val combined = buildString {
        for (j in 0 until tNodes.length) append(tNodes.item(j).textContent.orEmpty())
      }.trim()
      if (combined.isNotEmpty()) nonEmptyParagraphs.add(el)
    }

    val byIndex = slide.textElements.associateBy { it.paragraphIndex }
    nonEmptyParagraphs.forEachIndexed { idx, pEl ->
      val updated = byIndex[idx] ?: return@forEachIndexed
      val tNodes = pEl.getElementsByTagName("a:t")
      if (tNodes.length > 0) {
        tNodes.item(0).textContent = updated.text
        for (j in 1 until tNodes.length) {
          tNodes.item(j).textContent = ""
        }
      }
      val rPrNodes = pEl.getElementsByTagName("a:rPr")
      if (rPrNodes.length > 0) {
        val rPr = rPrNodes.item(0) as Element
        rPr.setAttribute("b", if (updated.isBold) "1" else "0")
        rPr.setAttribute("i", if (updated.isItalic) "1" else "0")
        rPr.setAttribute("sz", (updated.fontSizeSp * 100f).toInt().coerceIn(900, 6000).toString())
      }
    }

    val bos = ByteArrayOutputStream()
    TransformerFactory.newInstance().newTransformer().apply {
      setOutputProperty(OutputKeys.ENCODING, "UTF-8")
      transform(DOMSource(doc), StreamResult(bos))
    }
    return bos.toByteArray()
  }

  private fun patchOdpContentXml(originalXml: ByteArray, deck: ParsedPresentation): ByteArray {
    val factory = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = false }
    val doc = factory.newDocumentBuilder().parse(ByteArrayInputStream(originalXml))
    val pageNodes = doc.getElementsByTagName("draw:page")
    for (i in 0 until minOf(pageNodes.length, deck.slides.size)) {
      val pageEl = pageNodes.item(i) as? Element ?: continue
      val slide = deck.slides[i]
      val pNodes = pageEl.getElementsByTagName("text:p")
      val nonEmptyNodes = mutableListOf<Element>()
      for (j in 0 until pNodes.length) {
        val p = pNodes.item(j) as? Element ?: continue
        if (p.textContent.trim().isNotEmpty()) nonEmptyNodes.add(p)
      }
      nonEmptyNodes.forEachIndexed { idx, pEl ->
        slide.textElements.getOrNull(idx)?.let { elem -> pEl.textContent = elem.text }
      }
    }
    val bos = ByteArrayOutputStream()
    TransformerFactory.newInstance().newTransformer().apply {
      setOutputProperty(OutputKeys.ENCODING, "UTF-8")
      transform(DOMSource(doc), StreamResult(bos))
    }
    return bos.toByteArray()
  }

  private fun buildMinimalPptxSlideXml(slide: SlideData): String = buildString {
    append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
    append("""<p:sld xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main"><p:cSld><p:spTree><p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr><p:grpSpPr/><p:sp><p:nvSpPr><p:cNvPr id="2" name="TextBox"/><p:cNvSpPr txBox="1"/><p:nvPr/></p:nvSpPr><p:spPr><a:xfrm><a:off x="457200" y="365760"/><a:ext cx="8229600" cy="5943600"/></a:xfrm><a:prstGeom prst="rect"><a:avLst/></a:prstGeom></p:spPr><p:txBody><a:bodyPr/><a:lstStyle/>""")
    val elems =
      slide.textElements.ifEmpty {
        listOf(SlideTextElement("s${slide.slideNumber}_0", 0, 0, slide.title))
      }
    for (el in elems) {
      val b = if (el.isBold) "1" else "0"
      val i = if (el.isItalic) "1" else "0"
      val sz = (el.fontSizeSp * 100f).toInt().coerceIn(900, 6000)
      append("""<a:p><a:r><a:rPr b="$b" i="$i" sz="$sz"/><a:t>${escapeXml(el.text)}</a:t></a:r></a:p>""")
    }
    append("</p:txBody></p:sp></p:spTree></p:cSld></p:sld>")
  }

  private fun parseRels(xmlBytes: ByteArray): Map<String, String> {
    val map = mutableMapOf<String, String>()
    val parser = Xml.newPullParser()
    parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
    parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")
    var event = parser.eventType
    while (event != XmlPullParser.END_DOCUMENT) {
      if (event == XmlPullParser.START_TAG && parser.name == "Relationship") {
        val id = parser.getAttributeValue(null, "Id")
        val target = parser.getAttributeValue(null, "Target")
        if (!id.isNullOrBlank() && !target.isNullOrBlank()) map[id] = target
      }
      event = parser.next()
    }
    return map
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
}
