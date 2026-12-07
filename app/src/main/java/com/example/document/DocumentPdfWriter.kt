package com.example.document

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument as AndroidPdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.perf.PdfBoxInitializer
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

object DocumentPdfWriter {

  fun renderWordParagraphsToPdf(
    context: Context,
    paragraphs: List<WordParagraph>,
    outputPdf: File,
  ) {
    PdfBoxInitializer.ensureInitialized(context)
    outputPdf.parentFile?.mkdirs()
    val safeList =
      if (paragraphs.isEmpty()) listOf(WordParagraph("p0", "(Empty document)")) else paragraphs

    val hasNonWinAnsi =
      safeList.any { para ->
        normalizePunctuation(para.text).any { ch ->
          ch != '\n' && ch != '\t' && (ch.code < 0x20 || ch.code > 0x7E)
        }
      }
    if (hasNonWinAnsi) {
      renderParagraphsWithAndroidPdf(safeList, outputPdf)
      return
    }

    val tmp = File(outputPdf.parentFile, "${outputPdf.name}.tmp")
    PDDocument().use { doc ->
      var page = PDPage(PDRectangle.A4)
      doc.addPage(page)
      var stream = PDPageContentStream(doc, page)
      var y = 784f
      val pageWidth = PDRectangle.A4.width
      val marginX = 50f
      val usableWidth = pageWidth - marginX * 2

      try {
        for (para in safeList) {
          if (para.isPageBreakBefore && y < 780f) {
            stream.close()
            page = PDPage(PDRectangle.A4)
            doc.addPage(page)
            stream = PDPageContentStream(doc, page)
            y = 784f
          }
          val font =
            when {
              (para.isBold || para.isHeading) && para.isItalic -> PDType1Font.HELVETICA_BOLD_OBLIQUE
              para.isBold || para.isHeading -> PDType1Font.HELVETICA_BOLD
              para.isItalic -> PDType1Font.HELVETICA_OBLIQUE
              else -> PDType1Font.HELVETICA
            }
          val fontSize =
            when {
              para.isHeading -> maxOf(para.fontSizeSp, 15f).coerceAtMost(24f)
              else -> para.fontSizeSp.coerceIn(9f, 22f)
            }
          val lineHeight = fontSize * 1.42f
          val maxChars = ((usableWidth / (fontSize * 0.54f)).toInt()).coerceIn(28, 108)
          val rgb = parseColorRgb(para.colorHex)

          val prefix = if (para.isListItem && !para.text.startsWith("•")) "- " else ""
          val rawLines = normalizePunctuation(prefix + para.text).lines()
          for (rawLine in rawLines) {
            val chunks = wrapWords(sanitizeAscii(rawLine), maxChars)
            for (chunk in chunks) {
              if (y < 54f) {
                stream.close()
                page = PDPage(PDRectangle.A4)
                doc.addPage(page)
                stream = PDPageContentStream(doc, page)
                y = 784f
              }
              val textW = runCatching { font.getStringWidth(chunk) / 1000f * fontSize }.getOrDefault(0f)
              val x =
                when (para.alignment) {
                  TextAlignOption.CENTER -> maxOf(marginX, (pageWidth - textW) / 2f)
                  TextAlignOption.RIGHT -> maxOf(marginX, pageWidth - marginX - textW)
                  else -> marginX
                }
              stream.setNonStrokingColor(rgb.first, rgb.second, rgb.third)
              stream.beginText()
              stream.setFont(font, fontSize)
              stream.newLineAtOffset(x, y)
              stream.showText(chunk)
              stream.endText()
              if (para.isUnderline && textW > 0f) {
                stream.setStrokingColor(rgb.first, rgb.second, rgb.third)
                stream.setLineWidth(0.8f)
                stream.moveTo(x, y - 2f)
                stream.lineTo(x + textW, y - 2f)
                stream.stroke()
              }
              y -= lineHeight
            }
          }
          y -= if (para.isHeading) 9f else 6f
        }
      } finally {
        stream.close()
      }
      doc.save(tmp)
    }
    atomicReplace(tmp, outputPdf)
  }

  private fun renderParagraphsWithAndroidPdf(paragraphs: List<WordParagraph>, outputPdf: File) {
    val pageWidth = 595
    val pageHeight = 842
    val marginX = 48
    val marginTop = 50
    val marginBottom = 50
    val contentWidth = pageWidth - marginX * 2
    val pdfDoc = AndroidPdfDocument()
    val tmp = File(outputPdf.parentFile, "${outputPdf.name}.tmp")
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
        val style =
          when {
            (para.isBold || para.isHeading) && para.isItalic -> Typeface.BOLD_ITALIC
            para.isBold || para.isHeading -> Typeface.BOLD
            para.isItalic -> Typeface.ITALIC
            else -> Typeface.NORMAL
          }
        val paint =
          TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = runCatching { AndroidColor.parseColor(para.colorHex) }.getOrDefault(AndroidColor.BLACK)
            textSize = if (para.isHeading) maxOf(para.fontSizeSp, 15f) else para.fontSizeSp.coerceIn(9f, 22f)
            typeface = Typeface.create(Typeface.SERIF, style)
            isUnderlineText = para.isUnderline
          }
        val align =
          when (para.alignment) {
            TextAlignOption.CENTER -> Layout.Alignment.ALIGN_CENTER
            TextAlignOption.RIGHT -> Layout.Alignment.ALIGN_OPPOSITE
            else -> Layout.Alignment.ALIGN_NORMAL
          }
        val layout =
          StaticLayout.Builder.obtain(para.text, 0, para.text.length, paint, contentWidth)
            .setAlignment(align)
            .setLineSpacing(2.5f, 1.15f)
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
        y += layout.height + if (para.isHeading) 9f else 6f
      }
      pdfDoc.finishPage(page)
      FileOutputStream(tmp).use { fos -> pdfDoc.writeTo(fos) }
    } finally {
      pdfDoc.close()
    }
    atomicReplace(tmp, outputPdf)
  }

  fun renderSpreadsheetToPdf(
    context: Context,
    workbook: ParsedSpreadsheet,
    outputPdf: File,
  ) {
    PdfBoxInitializer.ensureInitialized(context)
    outputPdf.parentFile?.mkdirs()
    val tmp = File(outputPdf.parentFile, "${outputPdf.name}.tmp")
    val landscape = PDRectangle(PDRectangle.A4.height, PDRectangle.A4.width)

    PDDocument().use { doc ->
      for (sheet in workbook.sheets.ifEmpty { listOf(SheetTab("Sheet1", 1, 1, emptyMap())) }) {
        val visibleCols = sheet.colCount.coerceIn(1, 10)
        val visibleRows = sheet.rowCount.coerceAtLeast(1)
        val marginX = 34f
        val startY = landscape.height - 46f
        val tableWidth = landscape.width - marginX * 2
        val colWidth = tableWidth / visibleCols
        val rowHeight = 20f

        var rowIdx = 0
        var isFirstPageOfSheet = true
        while (rowIdx < visibleRows || isFirstPageOfSheet) {
          isFirstPageOfSheet = false
          val page = PDPage(landscape)
          doc.addPage(page)
          PDPageContentStream(doc, page).use { stream ->
            stream.setNonStrokingColor(30, 27, 24)
            stream.beginText()
            stream.setFont(PDType1Font.HELVETICA_BOLD, 13f)
            stream.newLineAtOffset(marginX, landscape.height - 28f)
            stream.showText(sanitizeAscii("${workbook.title} — ${sheet.name}"))
            stream.endText()

            var y = startY
            while (rowIdx < visibleRows && y - rowHeight >= 34f) {
              for (c in 0 until visibleCols) {
                val cellX = marginX + c * colWidth
                stream.setStrokingColor(205, 200, 192)
                stream.setLineWidth(0.6f)
                stream.addRect(cellX, y - rowHeight, colWidth, rowHeight)
                stream.stroke()

                val rawText = sheet.cellAt(rowIdx, c)?.displayValue.orEmpty()
                val clipped =
                  sanitizeAscii(normalizePunctuation(rawText)).let { s ->
                    val maxChars = maxOf(6, (colWidth / 5.5f).toInt())
                    if (s.length > maxChars) s.take(maxChars - 1) + "~" else s
                  }
                if (clipped.isNotEmpty()) {
                  stream.setNonStrokingColor(30, 27, 24)
                  stream.beginText()
                  stream.setFont(
                    if (rowIdx == 0) PDType1Font.HELVETICA_BOLD else PDType1Font.HELVETICA,
                    9.5f,
                  )
                  stream.newLineAtOffset(cellX + 4f, y - rowHeight + 6f)
                  stream.showText(clipped)
                  stream.endText()
                }
              }
              y -= rowHeight
              rowIdx++
            }
          }
          if (rowIdx >= visibleRows) break
        }
      }
      doc.save(tmp)
    }
    atomicReplace(tmp, outputPdf)
  }

  fun renderPresentationToPdf(
    context: Context,
    deck: ParsedPresentation,
    outputPdf: File,
  ) {
    PdfBoxInitializer.ensureInitialized(context)
    outputPdf.parentFile?.mkdirs()
    val tmp = File(outputPdf.parentFile, "${outputPdf.name}.tmp")
    val slideRect = PDRectangle(792f, 540f)

    PDDocument().use { doc ->
      val slides =
        if (deck.slides.isEmpty()) listOf(SlideData(1, "Slide 1", emptyList())) else deck.slides
      for (slide in slides) {
        val page = PDPage(slideRect)
        doc.addPage(page)
        PDPageContentStream(doc, page).use { stream ->
          stream.setNonStrokingColor(214, 31, 38)
          stream.beginText()
          stream.setFont(PDType1Font.HELVETICA_BOLD, 18f)
          stream.newLineAtOffset(42f, 492f)
          stream.showText(sanitizeAscii("Slide ${slide.slideNumber}: ${slide.title.take(64)}"))
          stream.endText()

          stream.setStrokingColor(45, 42, 38)
          stream.setLineWidth(1.2f)
          stream.moveTo(42f, 480f)
          stream.lineTo(750f, 480f)
          stream.stroke()

          var y = 448f
          val textWidthLimit = if (slide.images.isNotEmpty()) 54 else 86
          for (elem in slide.textElements) {
            val font =
              when {
                (elem.isBold || elem.isTitle) && elem.isItalic -> PDType1Font.HELVETICA_BOLD_OBLIQUE
                elem.isBold || elem.isTitle -> PDType1Font.HELVETICA_BOLD
                elem.isItalic -> PDType1Font.HELVETICA_OBLIQUE
                else -> PDType1Font.HELVETICA
              }
            val size = elem.fontSizeSp.coerceIn(11f, 22f)
            val rgb = parseColorRgb(elem.colorHex)
            val lines = normalizePunctuation(elem.text).lines()
            for (line in lines) {
              for (chunk in wrapWords(sanitizeAscii(line), textWidthLimit)) {
                if (y < 42f) break
                stream.setNonStrokingColor(rgb.first, rgb.second, rgb.third)
                stream.beginText()
                stream.setFont(font, size)
                stream.newLineAtOffset(46f, y)
                stream.showText(chunk)
                stream.endText()
                y -= (size * 1.4f)
              }
            }
            y -= 6f
            if (y < 42f) break
          }

          slide.images.firstOrNull()?.let { img ->
            runCatching {
              val pdImg = createPdImage(doc, img.bytes)
              if (pdImg != null) {
                val maxW = 240f
                val maxH = 260f
                val aspect = pdImg.width.toFloat() / maxOf(1f, pdImg.height.toFloat())
                var drawW = maxW
                var drawH = drawW / aspect
                if (drawH > maxH) {
                  drawH = maxH
                  drawW = drawH * aspect
                }
                stream.drawImage(pdImg, 748f - drawW, 456f - drawH, drawW, drawH)
              }
            }
          }
        }
      }
      doc.save(tmp)
    }
    atomicReplace(tmp, outputPdf)
  }

  fun renderImagesToPdf(
    context: Context,
    imageFiles: List<File>,
    outputPdf: File,
  ) {
    PdfBoxInitializer.ensureInitialized(context)
    require(imageFiles.isNotEmpty()) { "No images provided to convert to PDF." }
    outputPdf.parentFile?.mkdirs()
    val tmp = File(outputPdf.parentFile, "${outputPdf.name}.tmp")

    PDDocument().use { doc ->
      for (file in imageFiles) {
        val decoded = ImageDocumentEngine.decodeBitmapForPdf(file)
          ?: error("Unable to decode image ${file.name}.")
        try {
          val jpegBytes = ByteArrayOutputStream().use { bos ->
            decoded.compress(Bitmap.CompressFormat.JPEG, 92, bos)
            bos.toByteArray()
          }
          val pdImg = PDImageXObject.createFromByteArray(doc, jpegBytes, file.name)
          val pageRect = PDRectangle.A4
          val page = PDPage(pageRect)
          doc.addPage(page)
          val margin = 24f
          val availW = pageRect.width - margin * 2
          val availH = pageRect.height - margin * 2
          val scale = minOf(availW / maxOf(1, decoded.width), availH / maxOf(1, decoded.height))
          val drawW = decoded.width * scale
          val drawH = decoded.height * scale
          val drawX = (pageRect.width - drawW) / 2f
          val drawY = (pageRect.height - drawH) / 2f
          PDPageContentStream(doc, page).use { stream ->
            stream.drawImage(pdImg, drawX, drawY, drawW, drawH)
          }
        } finally {
          if (!decoded.isRecycled) decoded.recycle()
        }
      }
      doc.save(tmp)
    }
    atomicReplace(tmp, outputPdf)
  }

  private fun createPdImage(doc: PDDocument, bytes: ByteArray): PDImageXObject? {
    val direct = runCatching { PDImageXObject.createFromByteArray(doc, bytes, "slide_img") }.getOrNull()
    if (direct != null) return direct
    val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
    return try {
      LosslessFactory.createFromImage(doc, bmp)
    } finally {
      if (!bmp.isRecycled) bmp.recycle()
    }
  }

  fun atomicReplace(tempFile: File, targetFile: File) {
    if (tempFile.renameTo(targetFile)) return
    if (targetFile.exists()) {
      targetFile.delete()
    }
    if (!tempFile.renameTo(targetFile)) {
      tempFile.copyTo(targetFile, overwrite = true)
      tempFile.delete()
    }
  }

  private fun parseColorRgb(hex: String): Triple<Int, Int, Int> {
    val clean = hex.trim().removePrefix("#")
    val rgb =
      when (clean.length) {
        6 -> clean.toIntOrNull(16)
        8 -> clean.substring(2).toIntOrNull(16)
        else -> null
      } ?: 0x1E1B18
    return Triple((rgb shr 16) and 0xFF, (rgb shr 8) and 0xFF, rgb and 0xFF)
  }

  private fun normalizePunctuation(input: String): String =
    input
      .replace("\u2018", "'")
      .replace("\u2019", "'")
      .replace("\u201C", "\"")
      .replace("\u201D", "\"")
      .replace("\u2013", "-")
      .replace("\u2014", "--")
      .replace("\u2022", "-")
      .replace("\u00A0", " ")

  private fun sanitizeAscii(input: String): String =
    input.replace(Regex("[^\\x20-\\x7E]"), " ")

  private fun wrapWords(text: String, maxChars: Int): List<String> {
    if (text.length <= maxChars) return listOf(text)
    val out = mutableListOf<String>()
    val cur = StringBuilder()
    for (word in text.split(" ")) {
      if (cur.length + word.length + 1 > maxChars && cur.isNotEmpty()) {
        out.add(cur.toString())
        cur.clear()
      }
      if (cur.isNotEmpty()) cur.append(' ')
      cur.append(word)
    }
    if (cur.isNotEmpty()) out.add(cur.toString())
    return out
  }
}
