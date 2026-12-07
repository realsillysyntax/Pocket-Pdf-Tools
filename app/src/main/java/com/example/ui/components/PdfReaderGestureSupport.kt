package com.example.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import kotlin.math.abs
import kotlin.math.max

/**
 * Internally configurable gesture sensitivity & zoom bounds for the PDF Reader.
 */
data class PdfReaderSwipeConfig(
  val swipeDistanceFraction: Float = 0.18f,
  val minSwipeDistanceDp: Float = 56f,
  val swipeVelocityThresholdDpPerSec: Float = 420f,
  val horizontalDominanceRatio: Float = 1.25f,
  val edgeResistanceFactor: Float = 0.28f,
  val maxZoomScale: Float = 5f,
  val doubleTapZoomScale: Float = 2.25f,
  val zoomResetThreshold: Float = 1.04f,
)

/**
 * Clamps pan offsets against the actual scaled page dimensions inside the viewport
 * so users never pan off into empty margin void, while keeping smaller axes centered.
 */
fun clampPanOffset(
  rawPan: Offset,
  scale: Float,
  viewportSize: IntSize,
  pageContentSize: IntSize,
): Offset {
  if (viewportSize.width <= 0 || viewportSize.height <= 0) {
    return Offset.Zero
  }
  val contentW =
    if (pageContentSize.width > 0) pageContentSize.width.toFloat() else viewportSize.width.toFloat()
  val contentH =
    if (pageContentSize.height > 0) pageContentSize.height.toFloat() else viewportSize.height.toFloat()

  val maxX = ((contentW * scale - viewportSize.width.toFloat()) * 0.5f).coerceAtLeast(0f)
  val maxY = ((contentH * scale - viewportSize.height.toFloat()) * 0.5f).coerceAtLeast(0f)
  if (scale <= 1.001f && maxX <= 0.5f && maxY <= 0.5f) {
    return Offset.Zero
  }
  return Offset(
    x = rawPan.x.coerceIn(-maxX, maxX),
    y = rawPan.y.coerceIn(-maxY, maxY),
  )
}

/**
 * Computes the next pan offset when zooming from [currentZoom] to [nextZoom] around [focalPoint],
 * keeping the document point beneath the user's fingers stationary.
 */
fun computeFocalZoomPan(
  currentZoom: Float,
  nextZoom: Float,
  currentPan: Offset,
  panDelta: Offset,
  focalPoint: Offset,
  viewportSize: IntSize,
  pageContentSize: IntSize,
): Offset {
  if (viewportSize.width <= 0 || viewportSize.height <= 0) {
    return Offset.Zero
  }
  if (nextZoom <= 1.001f) {
    val contentW =
      if (pageContentSize.width > 0) pageContentSize.width.toFloat() else viewportSize.width.toFloat()
    val contentH =
      if (pageContentSize.height > 0) pageContentSize.height.toFloat() else viewportSize.height.toFloat()
    val overflows = contentW > viewportSize.width + 0.5f || contentH > viewportSize.height + 0.5f
    if (!overflows) return Offset.Zero
  }
  val safeOldZoom = currentZoom.coerceAtLeast(0.01f)
  val scaleRatio = nextZoom / safeOldZoom
  val viewportCenter = Offset(viewportSize.width * 0.5f, viewportSize.height * 0.5f)
  val focalFromCenter = focalPoint - viewportCenter
  val rawPan = currentPan * scaleRatio + focalFromCenter * (1f - scaleRatio) + panDelta
  return clampPanOffset(rawPan, nextZoom, viewportSize, pageContentSize)
}

/**
 * Computes exact unzoomed page display dimensions in pixels for [fitMode] inside [viewportSize],
 * guaranteeing zero unintended clipping in Fit Page and proper full-width / actual-size scaling.
 */
fun computePageDisplayDimensionsPx(
  viewportWidthPx: Float,
  viewportHeightPx: Float,
  pageAspect: Float,
  fitMode: com.example.pdf.PdfZoomFitMode,
  pageWidthPt: Float = 595f,
  densityScale: Float = 2.75f,
): IntSize {
  val vw = viewportWidthPx.coerceAtLeast(1f)
  val vh = viewportHeightPx.coerceAtLeast(1f)
  val aspect = pageAspect.coerceIn(0.2f, 5f)
  return when (fitMode) {
    com.example.pdf.PdfZoomFitMode.FIT_PAGE -> {
      val widthAtFullHeight = vh * aspect
      if (widthAtFullHeight <= vw) {
        IntSize(widthAtFullHeight.toInt().coerceAtLeast(1), vh.toInt().coerceAtLeast(1))
      } else {
        IntSize(vw.toInt().coerceAtLeast(1), (vw / aspect).toInt().coerceAtLeast(1))
      }
    }
    com.example.pdf.PdfZoomFitMode.FIT_WIDTH -> {
      IntSize(vw.toInt().coerceAtLeast(1), (vw / aspect).toInt().coerceAtLeast(1))
    }
    com.example.pdf.PdfZoomFitMode.ACTUAL_SIZE -> {
      // 72 PDF pt = 1 inch = 160 dp -> factor 160/72 * densityScale
      val safePtW = pageWidthPt.coerceIn(200f, 1600f)
      val rawPxW = safePtW * (160f / 72f) * densityScale.coerceIn(1f, 4.5f)
      val clampedW = rawPxW.coerceIn(vw * 1.15f, vw * 2.8f)
      IntSize(clampedW.toInt().coerceAtLeast(1), (clampedW / aspect).toInt().coerceAtLeast(1))
    }
  }
}

/**
 * Orders selected text spans visually top-to-bottom, left-to-right and joins same-line spans cleanly.
 */
fun joinSelectedSpansForCopy(
  spans: List<com.example.pdf.PdfTextSpanElement>,
  selectedIds: Set<String>,
): String {
  val ordered =
    spans
      .filter { it.id in selectedIds }
      .sortedWith(compareBy<com.example.pdf.PdfTextSpanElement> { it.pageIndex }.thenBy { it.normTop }.thenBy { it.normLeft })
  if (ordered.isEmpty()) return ""
  val sb = StringBuilder()
  var prev: com.example.pdf.PdfTextSpanElement? = null
  ordered.forEach { span ->
    val p = prev
    if (p != null) {
      val samePage = p.pageIndex == span.pageIndex
      val lineTol = ((p.normBottom - p.normTop).coerceAtLeast(0.012f) + (span.normBottom - span.normTop).coerceAtLeast(0.012f)) * 0.35f
      val sameLine = samePage && abs(span.normTop - p.normTop) <= lineTol
      sb.append(if (sameLine) " " else "\n")
    }
    sb.append(span.text.trim())
    prev = span
  }
  return sb.toString().trim()
}

data class DoubleTapZoomResult(
  val nextZoom: Float,
  val nextPan: Offset,
  val savedPreviousZoom: Float,
)

/**
 * Toggles smoothly between 1x overview and zoomed focal inspection, restoring the user's
 * previous zoom level if they previously double-tapped out from a custom pinch zoom.
 */
fun resolveDoubleTapZoom(
  currentZoom: Float,
  savedPreviousZoom: Float,
  tapPoint: Offset,
  viewportSize: IntSize,
  pageContentSize: IntSize,
  config: PdfReaderSwipeConfig = PdfReaderSwipeConfig(),
): DoubleTapZoomResult {
  return if (currentZoom > config.zoomResetThreshold) {
    DoubleTapZoomResult(
      nextZoom = 1f,
      nextPan = Offset.Zero,
      savedPreviousZoom = currentZoom.coerceIn(1.6f, config.maxZoomScale),
    )
  } else {
    val targetZoom =
      if (savedPreviousZoom > config.zoomResetThreshold + 0.25f) {
        savedPreviousZoom.coerceIn(1.6f, config.maxZoomScale)
      } else {
        config.doubleTapZoomScale
      }
    val nextPan =
      computeFocalZoomPan(
        currentZoom = currentZoom,
        nextZoom = targetZoom,
        currentPan = Offset.Zero,
        panDelta = Offset.Zero,
        focalPoint = tapPoint,
        viewportSize = viewportSize,
        pageContentSize = pageContentSize,
      )
    DoubleTapZoomResult(
      nextZoom = targetZoom,
      nextPan = nextPan,
      savedPreviousZoom = targetZoom,
    )
  }
}

/**
 * Decides whether a horizontal swipe should turn forward (+1), backward (-1), or snap back (0).
 * Swiping left (negative dx/vx) advances to the next page; swiping right returns to previous page.
 */
fun resolveSwipePageDelta(
  dragOffsetX: Float,
  velocityX: Float,
  currentPage: Int,
  pageCount: Int,
  viewportWidthPx: Float,
  minSwipeDistancePx: Float,
  velocityThresholdPxPerSec: Float,
  config: PdfReaderSwipeConfig = PdfReaderSwipeConfig(),
): Int {
  if (pageCount <= 1) return 0
  val distanceThreshold = max(viewportWidthPx * config.swipeDistanceFraction, minSwipeDistancePx)
  val wantsNext = dragOffsetX <= -distanceThreshold || (velocityX <= -velocityThresholdPxPerSec && abs(dragOffsetX) > minSwipeDistancePx * 0.35f)
  val wantsPrev = dragOffsetX >= distanceThreshold || (velocityX >= velocityThresholdPxPerSec && abs(dragOffsetX) > minSwipeDistancePx * 0.35f)

  return when {
    wantsNext && currentPage < pageCount - 1 -> 1
    wantsPrev && currentPage > 0 -> -1
    else -> 0
  }
}
