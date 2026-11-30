package com.example.bookmaker

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.SpannableString
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextPaint
import android.text.style.StyleSpan
import android.text.style.UnderlineSpan
import androidx.core.graphics.ColorUtils
import com.example.pdf.CompressionQuality
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import java.io.File
import java.io.FileOutputStream
import kotlin.coroutines.coroutineContext
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

data class BookExportReport(
  val outputFile: File,
  val mode: BookExportMode,
  val pageCount: Int,
  val isSelectableText: Boolean,
  val fileSizeBytes: Long,
)

private data class TocItem(
  val title: String,
  val targetPageNumber: Int,
)

interface BookPdfPageWriter : AutoCloseable {
  fun startPage(width: Int, height: Int, pageNumber: Int): Canvas
  fun finishCurrentPage()
  fun writeTo(stream: FileOutputStream)
}

class AndroidPdfPageWriter : BookPdfPageWriter {
  private val pdfDoc = PdfDocument()
  private var activePage: PdfDocument.Page? = null

  override fun startPage(width: Int, height: Int, pageNumber: Int): Canvas {
    val page = pdfDoc.startPage(PdfDocument.PageInfo.Builder(width, height, pageNumber).create())
    activePage = page
    return page.canvas
  }

  override fun finishCurrentPage() {
    activePage?.let { pdfDoc.finishPage(it) }
    activePage = null
  }

  override fun writeTo(stream: FileOutputStream) {
    pdfDoc.writeTo(stream)
  }

  override fun close() {
    activePage = null
    pdfDoc.close()
  }
}

private sealed interface RenderItem {
  data class ChapterBanner(val chapterIndex: Int, val title: String) : RenderItem
  data class TextBlock(val block: BookBlock, val numberPrefix: String = "") : RenderItem
  data class ImageBlock(val block: BookBlock) : RenderItem
  data object HardPageBreak : RenderItem
}

object BookPdfExporter {

  /**
   * Mode A — Original Scanned PDF (Image-Based):
   * Preserves the exact scanned or preprocessed page images in order with chosen quality/compression.
   */
  suspend fun exportOriginalScannedPdf(
    project: BookProject,
    compression: CompressionQuality,
    useProcessedImages: Boolean,
    outputFile: File,
    onProgress: (current: Int, total: Int) -> Unit = { _, _ -> },
  ): BookExportReport =
    withContext(Dispatchers.IO) {
      val ordered = project.scannedPages.sortedBy { it.orderIndex }
      require(ordered.isNotEmpty()) { "No scanned pages to export." }
      outputFile.parentFile?.mkdirs()

      val (pageW, pageH) = resolvePageDimensions(project.layoutConfig)
      val doc = PDDocument()
      try {
        doc.documentInformation.title = project.title
        doc.documentInformation.author = project.author

        ordered.forEachIndexed { index, scanned ->
          coroutineContext.ensureActive()
          onProgress(index + 1, ordered.size)
          val rawBmp =
            if (useProcessedImages) {
              BookScanProcessor.renderProcessedBitmap(scanned, maxDimensionPx = compression.maxWidthPx)
            } else {
              decodeBoundedFile(scanned.originalImagePath, compression.maxWidthPx)
            }

          try {
            val pdPage = PDPage(PDRectangle(pageW.toFloat(), pageH.toFloat()))
            doc.addPage(pdPage)
            val pdImage = JPEGFactory.createFromImage(doc, rawBmp, compression.jpegQuality)
            val margin = 12f
            val availW = (pageW - margin * 2f).coerceAtLeast(100f)
            val availH = (pageH - margin * 2f).coerceAtLeast(100f)
            val scale = min(availW / rawBmp.width.toFloat(), availH / rawBmp.height.toFloat())
            val drawW = rawBmp.width * scale
            val drawH = rawBmp.height * scale
            val drawX = (pageW - drawW) / 2f
            val drawY = (pageH - drawH) / 2f

            PDPageContentStream(doc, pdPage).use { cs ->
              cs.drawImage(pdImage, drawX, drawY, drawW, drawH)
            }
          } finally {
            if (!rawBmp.isRecycled) rawBmp.recycle()
          }
        }
        doc.save(outputFile)
      } finally {
        doc.close()
      }

      BookExportReport(
        outputFile = outputFile,
        mode = BookExportMode.ORIGINAL_SCANNED_PDF,
        pageCount = ordered.size,
        isSelectableText = false,
        fileSizeBytes = outputFile.length(),
      )
    }

  /**
   * Mode B — Editable Text Book PDF (Multi-page Selectable & Searchable Vector Text):
   * Renders Cover Page, 2-pass resolved Table of Contents, styled chapters/blocks with custom
   * fonts & Unicode/RTL support (Bangla, Arabic, Urdu, Hindi, Latin), headers, footers & page numbers.
   */
  suspend fun exportEditableTextBookPdf(
    project: BookProject,
    theme: BookThemeSpec,
    headingTypeface: Typeface,
    bodyTypeface: Typeface,
    outputFile: File,
    onProgress: (current: Int, total: Int) -> Unit = { _, _ -> },
    writerFactory: () -> BookPdfPageWriter = { AndroidPdfPageWriter() },
  ): BookExportReport =
    withContext(Dispatchers.IO) {
      outputFile.parentFile?.mkdirs()
      val layoutCfg = project.layoutConfig
      val (pageW, pageH) = resolvePageDimensions(layoutCfg)
      val marginX =
        when (layoutCfg.marginPreset) {
          BookMarginPreset.CUSTOM -> layoutCfg.customMarginPt.coerceIn(24, 96)
          else -> layoutCfg.marginPreset.horizontalPt
        }
      val marginY =
        when (layoutCfg.marginPreset) {
          BookMarginPreset.CUSTOM -> layoutCfg.customMarginPt.coerceIn(28, 96)
          else -> layoutCfg.marginPreset.verticalPt
        }
      val headerReserve = if (layoutCfg.showHeaders) 20 else 0
      val footerReserve = if (layoutCfg.showFooters || layoutCfg.showPageNumbers) 24 else 0
      val contentTop = (marginY + headerReserve).toFloat()
      val contentBottom = (pageH - marginY - footerReserve).toFloat()
      val contentWidth = (pageW - marginX * 2).coerceAtLeast(180)
      val contentHeight = (contentBottom - contentTop).coerceAtLeast(220f)

      val bgColor = parseSafeColor(layoutCfg.interiorBackgroundHex, parseSafeColor(theme.backgroundHex, Color.WHITE))
      val inkColor = ensureReadableInk(parseSafeColor(theme.textHex, Color.BLACK), bgColor)
      val headingColor = ensureReadableInk(parseSafeColor(theme.headingHex, inkColor), bgColor)
      val accentColor = parseSafeColor(theme.accentHex, headingColor)

      val chapters = project.chapters.ifEmpty {
        listOf(BookChapter(title = project.title.ifBlank { "Chapter 1" }))
      }

      // Pass 1: Paginate body items into virtual pages to compute exact TOC chapter page numbers.
      val paginatedBodyPages =
        paginateChapters(
          chapters = chapters,
          contentWidth = contentWidth,
          contentHeight = contentHeight,
          layoutCfg = layoutCfg,
          headingTypeface = headingTypeface,
          bodyTypeface = bodyTypeface,
          inkColor = inkColor,
          headingColor = headingColor,
        )

      val rawChapterPageIndex = IntArray(chapters.size) { 0 }
      paginatedBodyPages.forEachIndexed { bodyPageIdx, pageItems ->
        pageItems.forEach { placed ->
          if (placed.item is RenderItem.ChapterBanner) {
            rawChapterPageIndex[placed.item.chapterIndex] = bodyPageIdx
          }
        }
      }

      val tocEntries =
        chapters.mapIndexed { idx, ch ->
          val title = ch.title.ifBlank { "Chapter ${idx + 1}" }
          title to rawChapterPageIndex[idx]
        }

      // Compute how many TOC pages we need (if TOC enabled)
      val tocPagesCount =
        if (layoutCfg.includeTableOfContents) {
          val maxRowsPerPage = ((contentHeight - 48f) / 24f).toInt().coerceAtLeast(6)
          ((tocEntries.size + maxRowsPerPage - 1) / maxRowsPerPage).coerceAtLeast(1)
        } else {
          0
        }

      // Book numbering: Page 1 = Cover (unnumbered), TOC pages = 2..1+tocPagesCount, Body starts at 2+tocPagesCount
      val bodyStartPageNum = 2 + tocPagesCount
      val resolvedToc =
        tocEntries.map { (title, bodyIdx) ->
          TocItem(title = title, targetPageNumber = bodyStartPageNum + bodyIdx)
        }

      val totalPages = 1 + tocPagesCount + paginatedBodyPages.size
      val pdfWriter = writerFactory()
      try {
        var pageCounter = 0

        // 1. Render Cover Page
        onProgress(++pageCounter, totalPages)
        val coverCanvas = pdfWriter.startPage(pageW, pageH, pageCounter)
        drawCoverPage(
          canvas = coverCanvas,
          pageW = pageW,
          pageH = pageH,
          project = project,
          headingTypeface = headingTypeface,
          bodyTypeface = bodyTypeface,
        )
        pdfWriter.finishCurrentPage()

        // 2. Render Table of Contents Page(s)
        if (layoutCfg.includeTableOfContents && tocPagesCount > 0) {
          val maxRowsPerPage = ((contentHeight - 48f) / 24f).toInt().coerceAtLeast(6)
          val chunks = resolvedToc.chunked(maxRowsPerPage)
          chunks.forEachIndexed { tocIdx, rows ->
            onProgress(++pageCounter, totalPages)
            val tocCanvas = pdfWriter.startPage(pageW, pageH, pageCounter)
            drawInteriorBackground(tocCanvas, pageW, pageH, bgColor, accentColor, layoutCfg, marginX)
            drawTocPage(
              canvas = tocCanvas,
              rows = rows,
              isContinuation = tocIdx > 0,
              marginX = marginX.toFloat(),
              contentTop = contentTop,
              contentWidth = contentWidth.toFloat(),
              headingColor = headingColor,
              inkColor = inkColor,
              accentColor = accentColor,
              headingTypeface = headingTypeface,
              bodyTypeface = bodyTypeface,
            )
            drawHeaderFooter(
              canvas = tocCanvas,
              pageW = pageW,
              pageH = pageH,
              marginX = marginX,
              marginY = marginY,
              layoutCfg = layoutCfg,
              bookTitle = project.title,
              pageNumber = pageCounter,
              totalPages = totalPages,
              inkColor = inkColor,
              bodyTypeface = bodyTypeface,
            )
            pdfWriter.finishCurrentPage()
          }
        }

        // 3. Render Body Pages
        paginatedBodyPages.forEach { placedList ->
          coroutineContext.ensureActive()
          onProgress(++pageCounter, totalPages)
          val canvas = pdfWriter.startPage(pageW, pageH, pageCounter)
          drawInteriorBackground(canvas, pageW, pageH, bgColor, accentColor, layoutCfg, marginX)

          var yCursor = contentTop
          placedList.forEach { placed ->
            yCursor =
              drawPlacedItem(
                canvas = canvas,
                placed = placed,
                startX = marginX.toFloat(),
                startY = yCursor,
                contentWidth = contentWidth,
                layoutCfg = layoutCfg,
                headingTypeface = headingTypeface,
                bodyTypeface = bodyTypeface,
                inkColor = inkColor,
                headingColor = headingColor,
                accentColor = accentColor,
              )
          }

          drawHeaderFooter(
            canvas = canvas,
            pageW = pageW,
            pageH = pageH,
            marginX = marginX,
            marginY = marginY,
            layoutCfg = layoutCfg,
            bookTitle = project.title,
            pageNumber = pageCounter,
            totalPages = totalPages,
            inkColor = inkColor,
            bodyTypeface = bodyTypeface,
          )
          pdfWriter.finishCurrentPage()
        }

        FileOutputStream(outputFile).use { stream ->
          pdfWriter.writeTo(stream)
        }
      } finally {
        pdfWriter.close()
      }

      BookExportReport(
        outputFile = outputFile,
        mode = BookExportMode.EDITABLE_TEXT_BOOK_PDF,
        pageCount = 1 + tocPagesCount + paginatedBodyPages.size,
        isSelectableText = true,
        fileSizeBytes = outputFile.length(),
      )
    }

  private data class PlacedPageItem(
    val item: RenderItem,
    val layout: StaticLayout? = null,
    val spacingAfter: Float = 8f,
    val imageHeight: Float = 0f,
    val captionLayout: StaticLayout? = null,
  )

  private fun paginateChapters(
    chapters: List<BookChapter>,
    contentWidth: Int,
    contentHeight: Float,
    layoutCfg: BookLayoutConfig,
    headingTypeface: Typeface,
    bodyTypeface: Typeface,
    inkColor: Int,
    headingColor: Int,
  ): List<List<PlacedPageItem>> {
    val pages = mutableListOf<MutableList<PlacedPageItem>>()
    var currentPage = mutableListOf<PlacedPageItem>()
    var usedHeight = 0f

    fun pushNewPage() {
      if (currentPage.isNotEmpty()) {
        pages += currentPage
        currentPage = mutableListOf()
        usedHeight = 0f
      }
    }

    chapters.forEachIndexed { chIdx, chapter ->
      if (chIdx > 0 && chapter.startOnNewPage && currentPage.isNotEmpty()) {
        pushNewPage()
      }

      // Chapter Banner
      val bannerText = chapter.title.ifBlank { "Chapter ${chIdx + 1}" }
      val bannerPaint =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
          typeface = Typeface.create(headingTypeface, Typeface.BOLD)
          textSize = 19f
          color = headingColor
        }
      val bannerLayout =
        buildStaticLayout(
          text = bannerText,
          paint = bannerPaint,
          width = contentWidth,
          alignment = resolveAlignment(
            if (BookOcrAndAiEngine.containsRtlCharacters(bannerText)) BookTextAlignment.AUTO_RTL else BookTextAlignment.LEFT,
            bannerText,
          ),
          lineMult = 1.25f,
        )
      val bannerNeed = bannerLayout.height + 16f
      if (usedHeight + bannerNeed > contentHeight && currentPage.isNotEmpty()) {
        pushNewPage()
      }
      currentPage += PlacedPageItem(RenderItem.ChapterBanner(chIdx, bannerText), bannerLayout, spacingAfter = 14f)
      usedHeight += bannerNeed

      var listCounter = 0
      chapter.blocks.forEach { block ->
        when (block.type) {
          BookBlockType.PAGE_BREAK -> {
            listCounter = 0
            pushNewPage()
          }
          BookBlockType.IMAGE -> {
            listCounter = 0
            val imgH = 165f
            val capPaint =
              TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = Typeface.create(bodyTypeface, Typeface.ITALIC)
                textSize = 10.5f
                color = ColorUtils.setAlphaComponent(inkColor, 200)
              }
            val capLayout =
              if (block.caption.isNotBlank()) {
                buildStaticLayout(block.caption, capPaint, contentWidth, Layout.Alignment.ALIGN_CENTER, 1.2f)
              } else {
                null
              }
            val need = imgH + (capLayout?.height?.plus(6f) ?: 0f) + 12f
            if (usedHeight + need > contentHeight && currentPage.isNotEmpty()) {
              pushNewPage()
            }
            currentPage += PlacedPageItem(RenderItem.ImageBlock(block), imageHeight = imgH, captionLayout = capLayout, spacingAfter = 12f)
            usedHeight += need
          }
          else -> {
            val rawLines =
              if (block.type == BookBlockType.BULLET_LIST || block.type == BookBlockType.NUMBERED_LIST) {
                block.text.lines().filter { it.isNotBlank() }.ifEmpty { listOf("") }
              } else {
                listOf(block.text)
              }

            if (block.type != BookBlockType.NUMBERED_LIST) listCounter = 0

            rawLines.forEach { segmentText ->
              val prefix =
                when (block.type) {
                  BookBlockType.BULLET_LIST -> "•  "
                  BookBlockType.NUMBERED_LIST -> "${++listCounter}.  "
                  else -> ""
                }
              val fullSegment = prefix + segmentText
              if (fullSegment.isBlank()) return@forEach

              val paint = buildBlockPaint(block, layoutCfg, headingTypeface, bodyTypeface, inkColor, headingColor)
              val effectiveWidth =
                if (block.type == BookBlockType.QUOTATION) (contentWidth - 20).coerceAtLeast(100) else contentWidth
              val styled = buildSpannable(fullSegment, block)
              val alignment = resolveAlignment(block.alignment, fullSegment)
              val lineMult = max(block.lineSpacingMultiplier, layoutCfg.lineSpacingMultiplier).coerceIn(1.0f, 2.2f)
              val fullLayout = buildStaticLayout(styled, paint, effectiveWidth, alignment, lineMult)

              // Split multi-line paragraphs across page boundaries cleanly by line index
              var startLine = 0
              while (startLine < fullLayout.lineCount) {
                val remainingHeight = contentHeight - usedHeight
                if (remainingHeight < paint.textSize * 2f && currentPage.isNotEmpty()) {
                  pushNewPage()
                  continue
                }
                var endLine = startLine
                val baseTop = fullLayout.getLineTop(startLine)
                while (endLine < fullLayout.lineCount) {
                  val nextBottom = (fullLayout.getLineBottom(endLine) - baseTop).toFloat()
                  if (nextBottom > remainingHeight && endLine > startLine) break
                  endLine++
                }
                val sliceStart = fullLayout.getLineStart(startLine)
                val sliceEnd = fullLayout.getLineEnd(endLine - 1)
                val sliceSeq = styled.subSequence(sliceStart, sliceEnd)
                val sliceLayout = buildStaticLayout(sliceSeq, paint, effectiveWidth, alignment, lineMult)
                val spacingAfter =
                  if (endLine >= fullLayout.lineCount) max(block.paragraphSpacingDp, layoutCfg.paragraphSpacingDp) else 2f
                currentPage +=
                  PlacedPageItem(
                    item = RenderItem.TextBlock(block, prefix),
                    layout = sliceLayout,
                    spacingAfter = spacingAfter,
                  )
                usedHeight += sliceLayout.height + spacingAfter
                startLine = endLine
                if (startLine < fullLayout.lineCount) {
                  pushNewPage()
                }
              }
            }
          }
        }
      }
    }

    if (currentPage.isNotEmpty()) pages.add(currentPage)
    if (pages.isEmpty()) pages.add(mutableListOf())
    return pages
  }

  private fun drawCoverPage(
    canvas: Canvas,
    pageW: Int,
    pageH: Int,
    project: BookProject,
    headingTypeface: Typeface,
    bodyTypeface: Typeface,
  ) {
    val cover = project.coverConfig
    val bgColor = parseSafeColor(cover.backgroundHex, Color.parseColor("#1F2937"))
    val accent = parseSafeColor(cover.accentHex, Color.parseColor("#D97706"))
    val titleColor = ensureReadableInk(parseSafeColor(cover.titleColorHex, Color.WHITE), bgColor)
    val subColor = ensureReadableInk(parseSafeColor(cover.subtitleColorHex, Color.LTGRAY), bgColor)

    canvas.drawColor(bgColor)

    // Optional Cover Background Image with contrast scrim
    cover.coverBackgroundImagePath?.let { path ->
      decodeOptionalBitmap(path, 1200)?.let { bmp ->
        val dst = RectF(0f, 0f, pageW.toFloat(), pageH.toFloat())
        canvas.drawBitmap(bmp, null, dst, Paint(Paint.FILTER_BITMAP_FLAG))
        canvas.drawColor(ColorUtils.setAlphaComponent(bgColor, 155))
        bmp.recycle()
      }
    }

    // Template-specific architectural motifs
    val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
    when (cover.template) {
      BookCoverTemplate.MODERN -> {
        canvas.drawRect(0f, 0f, 26f, pageH.toFloat(), accentPaint)
      }
      BookCoverTemplate.ACADEMIC -> {
        canvas.drawRect(0f, 0f, pageW.toFloat(), 54f, accentPaint)
        canvas.drawRect(0f, pageH - 22f, pageW.toFloat(), pageH.toFloat(), accentPaint)
      }
      BookCoverTemplate.CREATIVE -> {
        val bandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          color = ColorUtils.setAlphaComponent(accent, 52)
        }
        canvas.save()
        canvas.rotate(-14f, pageW / 2f, pageH * 0.45f)
        canvas.drawRect(-100f, pageH * 0.25f, pageW + 100f, pageH * 0.48f, bandPaint)
        canvas.restore()
      }
      BookCoverTemplate.EDUCATIONAL -> {
        val topCard = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ColorUtils.setAlphaComponent(accent, 42) }
        canvas.drawRoundRect(RectF(36f, 36f, pageW - 36f, 150f), 16f, 16f, topCard)
      }
      else -> Unit
    }

    if (cover.showDecorativeBorder) {
      val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = if (cover.template == BookCoverTemplate.RELIGIOUS) 3f else 2f
        color = ColorUtils.setAlphaComponent(accent, 210)
      }
      canvas.drawRect(28f, 28f, pageW - 28f, pageH - 28f, framePaint)
      if (cover.template == BookCoverTemplate.RELIGIOUS || cover.template == BookCoverTemplate.CLASSIC) {
        framePaint.strokeWidth = 1f
        canvas.drawRect(36f, 36f, pageW - 36f, pageH - 36f, framePaint)
      }
    }

    // Cover Artwork
    val coverBmp = cover.coverImagePath?.let { decodeOptionalBitmap(it, 1000) }
    var textStartY = (56f + cover.topSpacingDp).coerceIn(64f, pageH * 0.42f)
    if (coverBmp != null) {
      try {
        when (cover.imagePlacement) {
          CoverImagePlacement.FULL_BLEED -> {
            canvas.drawBitmap(coverBmp, null, RectF(0f, 0f, pageW.toFloat(), pageH.toFloat()), Paint(Paint.FILTER_BITMAP_FLAG))
            canvas.drawColor(ColorUtils.setAlphaComponent(bgColor, 145))
          }
          CoverImagePlacement.TOP_BANNER -> {
            val h = pageH * 0.30f
            canvas.drawBitmap(coverBmp, null, RectF(44f, 48f, pageW - 44f, 48f + h), Paint(Paint.FILTER_BITMAP_FLAG))
            textStartY = 48f + h + 28f
          }
          CoverImagePlacement.CENTER_FRAME -> {
            val boxW = pageW * 0.56f
            val boxH = pageH * 0.28f
            val left = (pageW - boxW) / 2f
            val top = pageH * 0.48f
            canvas.drawBitmap(coverBmp, null, RectF(left, top, left + boxW, top + boxH), Paint(Paint.FILTER_BITMAP_FLAG))
          }
          CoverImagePlacement.BADGE_BOTTOM -> {
            val box = min(pageW, pageH) * 0.24f
            val left = (pageW - box) / 2f
            val top = pageH - 130f - box
            canvas.drawBitmap(coverBmp, null, RectF(left, top, left + box, top + box), Paint(Paint.FILTER_BITMAP_FLAG))
          }
        }
      } finally {
        if (!coverBmp.isRecycled) coverBmp.recycle()
      }
    }

    val safeW = (pageW - 104).coerceAtLeast(160)
    val align = resolveAlignment(cover.alignment, project.title)

    // Title
    val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      typeface = Typeface.create(headingTypeface, Typeface.BOLD)
      textSize = cover.titleFontSizeSp.coerceIn(18f, 42f)
      color = titleColor
    }
    val titleLayout = buildStaticLayout(project.title.ifBlank { "Untitled Book" }, titlePaint, safeW, align, 1.15f)
    canvas.save()
    canvas.translate(52f, textStartY)
    titleLayout.draw(canvas)
    canvas.restore()

    var cursorY = textStartY + titleLayout.height + 14f

    // Emblem / rule
    if (cover.showDecorativeEmblem) {
      val lineW = 86f
      val cx = pageW / 2f
      val rulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = accent
        strokeWidth = 2.5f
      }
      canvas.drawLine(cx - lineW / 2f, cursorY, cx + lineW / 2f, cursorY, rulePaint)
      canvas.drawCircle(cx, cursorY, 4.5f, accentPaint)
      cursorY += 20f
    }

    // Subtitle
    if (project.subtitle.isNotBlank()) {
      val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = bodyTypeface
        textSize = cover.subtitleFontSizeSp.coerceIn(11f, 22f)
        color = subColor
      }
      val subLayout = buildStaticLayout(project.subtitle, subPaint, safeW, resolveAlignment(cover.alignment, project.subtitle), 1.25f)
      canvas.save()
      canvas.translate(52f, cursorY)
      subLayout.draw(canvas)
      canvas.restore()
    }

    // Author at bottom
    if (project.author.isNotBlank()) {
      val authPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(bodyTypeface, Typeface.BOLD)
        textSize = 13.5f
        color = titleColor
      }
      val authLayout = buildStaticLayout("By ${project.author}", authPaint, safeW, align, 1.2f)
      canvas.save()
      canvas.translate(52f, (pageH - 72f - authLayout.height).coerceAtLeast(pageH * 0.72f))
      authLayout.draw(canvas)
      canvas.restore()
    }
  }

  private fun drawInteriorBackground(
    canvas: Canvas,
    pageW: Int,
    pageH: Int,
    bgColor: Int,
    accentColor: Int,
    layoutCfg: BookLayoutConfig,
    marginX: Int,
  ) {
    canvas.drawColor(bgColor)
    when (layoutCfg.interiorBackgroundPattern) {
      BookBackgroundPattern.CLASSIC_CREAM -> {
        canvas.drawColor(ColorUtils.blendARGB(bgColor, Color.parseColor("#FDF6E3"), 0.25f))
      }
      BookBackgroundPattern.LIGHT_TEXTURE -> {
        val dotPaint = Paint().apply { color = ColorUtils.setAlphaComponent(accentColor, 18) }
        var y = 24f
        while (y < pageH) {
          var x = 24f
          while (x < pageW) {
            canvas.drawCircle(x, y, 0.8f, dotPaint)
            x += 22f
          }
          y += 22f
        }
      }
      BookBackgroundPattern.MINIMAL_GRID -> {
        val rulePaint = Paint().apply {
          color = ColorUtils.setAlphaComponent(accentColor, 26)
          strokeWidth = 0.7f
        }
        canvas.drawLine(marginX.toFloat(), 40f, (pageW - marginX).toFloat(), 40f, rulePaint)
      }
      BookBackgroundPattern.ELEGANT_BORDER -> {
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          style = Paint.Style.STROKE
          strokeWidth = 1.2f
          color = ColorUtils.setAlphaComponent(accentColor, 110)
        }
        canvas.drawRect(22f, 22f, pageW - 22f, pageH - 22f, borderPaint)
      }
      BookBackgroundPattern.CUSTOM_IMAGE -> {
        layoutCfg.interiorBackgroundImagePath?.let { path ->
          decodeOptionalBitmap(path, 1000)?.let { bmp ->
            canvas.drawBitmap(bmp, null, RectF(0f, 0f, pageW.toFloat(), pageH.toFloat()), Paint(Paint.FILTER_BITMAP_FLAG))
            // Soft readability scrim ensures text always stays high-contrast over user images
            canvas.drawColor(ColorUtils.setAlphaComponent(bgColor, 212))
            bmp.recycle()
          }
        }
      }
      BookBackgroundPattern.SOLID -> Unit
    }
  }

  private fun drawTocPage(
    canvas: Canvas,
    rows: List<TocItem>,
    isContinuation: Boolean,
    marginX: Float,
    contentTop: Float,
    contentWidth: Float,
    headingColor: Int,
    inkColor: Int,
    accentColor: Int,
    headingTypeface: Typeface,
    bodyTypeface: Typeface,
  ) {
    val headPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      typeface = Typeface.create(headingTypeface, Typeface.BOLD)
      textSize = 18f
      color = headingColor
    }
    val heading = if (isContinuation) "Table of Contents (Cont.)" else "Table of Contents"
    canvas.drawText(heading, marginX, contentTop + 18f, headPaint)

    val rulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = ColorUtils.setAlphaComponent(accentColor, 140)
      strokeWidth = 1.4f
    }
    canvas.drawLine(marginX, contentTop + 28f, marginX + contentWidth, contentTop + 28f, rulePaint)

    val rowPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      typeface = bodyTypeface
      textSize = 12f
      color = inkColor
    }
    val numPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      typeface = Typeface.create(bodyTypeface, Typeface.BOLD)
      textSize = 12f
      color = headingColor
      textAlign = Paint.Align.RIGHT
    }
    var y = contentTop + 54f
    rows.forEach { item ->
      val titleTrunc = item.title.take(46)
      canvas.drawText(titleTrunc, marginX, y, rowPaint)
      canvas.drawText(item.targetPageNumber.toString(), marginX + contentWidth, y, numPaint)
      y += 24f
    }
  }

  private fun drawPlacedItem(
    canvas: Canvas,
    placed: PlacedPageItem,
    startX: Float,
    startY: Float,
    contentWidth: Int,
    layoutCfg: BookLayoutConfig,
    headingTypeface: Typeface,
    bodyTypeface: Typeface,
    inkColor: Int,
    headingColor: Int,
    accentColor: Int,
  ): Float {
    return when (val item = placed.item) {
      is RenderItem.ChapterBanner -> {
        val l = placed.layout ?: return startY
        canvas.save()
        canvas.translate(startX, startY)
        l.draw(canvas)
        canvas.restore()
        val ruleY = startY + l.height + 4f
        val p = Paint().apply {
          color = ColorUtils.setAlphaComponent(accentColor, 165)
          strokeWidth = 1.5f
        }
        canvas.drawLine(startX, ruleY, startX + min(contentWidth.toFloat(), 110f), ruleY, p)
        startY + l.height + placed.spacingAfter
      }
      is RenderItem.TextBlock -> {
        val l = placed.layout ?: return startY
        val indentX =
          if (item.block.type == BookBlockType.QUOTATION) {
            val barPaint = Paint().apply {
              color = accentColor
              strokeWidth = 3f
            }
            canvas.drawLine(startX + 4f, startY + 2f, startX + 4f, startY + l.height - 2f, barPaint)
            16f
          } else {
            0f
          }
        canvas.save()
        canvas.translate(startX + indentX, startY)
        l.draw(canvas)
        canvas.restore()
        startY + l.height + placed.spacingAfter
      }
      is RenderItem.ImageBlock -> {
        var y = startY
        val bmp = item.block.imagePath?.let { decodeOptionalBitmap(it, 1000) }
        if (bmp != null) {
          try {
            val maxH = placed.imageHeight
            val scale = min(contentWidth.toFloat() / bmp.width.toFloat(), maxH / bmp.height.toFloat())
            val drawW = bmp.width * scale
            val drawH = bmp.height * scale
            val dx = startX + (contentWidth - drawW) / 2f
            canvas.drawBitmap(bmp, null, RectF(dx, y, dx + drawW, y + drawH), Paint(Paint.FILTER_BITMAP_FLAG))
            y += drawH + 4f
          } finally {
            if (!bmp.isRecycled) bmp.recycle()
          }
        }
        placed.captionLayout?.let { cap ->
          canvas.save()
          canvas.translate(startX, y)
          cap.draw(canvas)
          canvas.restore()
          y += cap.height + 4f
        }
        y + placed.spacingAfter
      }
      RenderItem.HardPageBreak -> startY
    }
  }

  private fun drawHeaderFooter(
    canvas: Canvas,
    pageW: Int,
    pageH: Int,
    marginX: Int,
    marginY: Int,
    layoutCfg: BookLayoutConfig,
    bookTitle: String,
    pageNumber: Int,
    totalPages: Int,
    inkColor: Int,
    bodyTypeface: Typeface,
  ) {
    val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      typeface = bodyTypeface
      textSize = 9.5f
      color = ColorUtils.setAlphaComponent(inkColor, 165)
    }
    if (layoutCfg.showHeaders) {
      val headerStr = layoutCfg.headerText.ifBlank { bookTitle }.take(56)
      canvas.drawText(headerStr, marginX.toFloat(), (marginY + 4).toFloat(), metaPaint)
    }
    val footerY = (pageH - marginY + 12).toFloat()
    if (layoutCfg.showFooters && layoutCfg.footerText.isNotBlank()) {
      canvas.drawText(layoutCfg.footerText.take(48), marginX.toFloat(), footerY, metaPaint)
    }
    if (layoutCfg.showPageNumbers) {
      val numPaint = TextPaint(metaPaint).apply { textAlign = Paint.Align.RIGHT }
      canvas.drawText("$pageNumber / $totalPages", (pageW - marginX).toFloat(), footerY, numPaint)
    }
  }

  private fun buildBlockPaint(
    block: BookBlock,
    layoutCfg: BookLayoutConfig,
    headingTypeface: Typeface,
    bodyTypeface: Typeface,
    inkColor: Int,
    headingColor: Int,
  ): TextPaint {
    val isHeading = block.type in setOf(BookBlockType.HEADING_1, BookBlockType.HEADING_2, BookBlockType.HEADING_3)
    val baseTf = if (isHeading) headingTypeface else bodyTypeface
    val styleFlags =
      when {
        (block.isBold || isHeading) && block.isItalic -> Typeface.BOLD_ITALIC
        block.isBold || isHeading -> Typeface.BOLD
        block.isItalic || block.type == BookBlockType.QUOTATION -> Typeface.ITALIC
        else -> Typeface.NORMAL
      }
    val size =
      when (block.type) {
        BookBlockType.HEADING_1 -> max(block.fontSizeSp, 18f)
        BookBlockType.HEADING_2 -> max(block.fontSizeSp, 15f)
        BookBlockType.HEADING_3 -> max(block.fontSizeSp, 13.5f)
        BookBlockType.FOOTNOTE -> min(block.fontSizeSp, 10.5f)
        else -> block.fontSizeSp.takeIf { it > 0f } ?: layoutCfg.bodyFontSizeSp
      }
    val explicitColor =
      if (isHeading) headingColor
      else parseSafeColor(block.colorHex, inkColor)
    val bgColor = parseSafeColor(layoutCfg.interiorBackgroundHex, Color.WHITE)
    val readable = ensureReadableInk(explicitColor, bgColor)

    return TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      typeface = Typeface.create(baseTf, styleFlags)
      textSize = size.coerceIn(9f, 34f)
      color = readable
      isUnderlineText = block.isUnderline
    }
  }

  private fun buildSpannable(text: String, block: BookBlock): CharSequence {
    if (!block.isBold && !block.isItalic && !block.isUnderline) return text
    val sp = SpannableString(text)
    if (block.isBold) sp.setSpan(StyleSpan(Typeface.BOLD), 0, text.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    if (block.isItalic) sp.setSpan(StyleSpan(Typeface.ITALIC), 0, text.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    if (block.isUnderline) sp.setSpan(UnderlineSpan(), 0, text.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    return sp
  }

  private fun buildStaticLayout(
    text: CharSequence,
    paint: TextPaint,
    width: Int,
    alignment: Layout.Alignment,
    lineMult: Float,
  ): StaticLayout =
    StaticLayout.Builder.obtain(text, 0, text.length, paint, width.coerceAtLeast(60))
      .setAlignment(alignment)
      .setLineSpacing(2f, lineMult)
      .setIncludePad(true)
      .build()

  private fun resolveAlignment(alignment: BookTextAlignment, text: String): Layout.Alignment =
    when (alignment) {
      BookTextAlignment.CENTER -> Layout.Alignment.ALIGN_CENTER
      BookTextAlignment.RIGHT -> Layout.Alignment.ALIGN_OPPOSITE
      BookTextAlignment.AUTO_RTL ->
        if (BookOcrAndAiEngine.containsRtlCharacters(text)) Layout.Alignment.ALIGN_OPPOSITE
        else Layout.Alignment.ALIGN_NORMAL
      BookTextAlignment.LEFT, BookTextAlignment.JUSTIFY -> Layout.Alignment.ALIGN_NORMAL
    }

  fun resolvePageDimensions(layoutCfg: BookLayoutConfig): Pair<Int, Int> {
    val w = layoutCfg.pageSize.widthPt
    val h = layoutCfg.pageSize.heightPt
    return if (layoutCfg.orientation == BookOrientation.LANDSCAPE) h to w else w to h
  }

  private fun decodeBoundedFile(path: String, maxDim: Int): Bitmap {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)
    var sample = 1
    val maxSide = max(bounds.outWidth, bounds.outHeight)
    while (maxSide / sample > maxDim * 2) sample *= 2
    return BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
      ?: throw IllegalStateException("Could not decode image: $path")
  }

  private fun decodeOptionalBitmap(path: String, maxDim: Int): Bitmap? {
    val file = File(path)
    if (!file.exists()) return null
    return runCatching { decodeBoundedFile(file.absolutePath, maxDim) }.getOrNull()
  }

  fun parseSafeColor(hex: String, fallback: Int): Int =
    runCatching { Color.parseColor(hex) }.getOrDefault(fallback)

  /** Ensures legibility on any background (prevents unreadable text on light/dark papers). */
  fun ensureReadableInk(fg: Int, bg: Int): Int {
    val contrast = ColorUtils.calculateContrast(fg, bg)
    if (contrast >= 4.2) return fg
    return if (ColorUtils.calculateLuminance(bg) > 0.45) Color.parseColor("#18181B") else Color.parseColor("#FAFAFA")
  }
}
