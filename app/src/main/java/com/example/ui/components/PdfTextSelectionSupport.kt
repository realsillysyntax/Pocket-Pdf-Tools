package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.pdf.PdfSearchHighlightBox
import com.example.pdf.PdfWordBox
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Pure word-selection & reflow helpers used by [PdfViewerScreen] and covered by unit tests.
 */
object PdfTextSelectionMath {

  fun findWordIndexAtPoint(
    words: List<PdfWordBox>,
    normX: Float,
    normY: Float,
    paddingX: Float = 0.006f,
    paddingY: Float = 0.006f,
  ): Int? {
    if (words.isEmpty()) return null
    for (i in words.indices) {
      val w = words[i]
      if (
        normX in (w.normLeft - paddingX)..(w.normRight + paddingX) &&
          normY in (w.normTop - paddingY)..(w.normBottom + paddingY)
      ) {
        return i
      }
    }
    return null
  }

  fun findNearestWordIndex(
    words: List<PdfWordBox>,
    normX: Float,
    normY: Float,
    maxDistance: Float = 0.09f,
  ): Int? {
    if (words.isEmpty()) return null
    findWordIndexAtPoint(words, normX, normY)?.let { return it }

    var bestIdx = -1
    var bestDist = Float.MAX_VALUE
    for (i in words.indices) {
      val w = words[i]
      val clampedX = normX.coerceIn(w.normLeft, w.normRight)
      val clampedY = normY.coerceIn(w.normTop, w.normBottom)
      val dx = normX - clampedX
      val dy = (normY - clampedY) * 1.4f // Prefer same visual line over distant vertical neighbor
      val dist = hypot(dx, dy)
      if (dist < bestDist) {
        bestDist = dist
        bestIdx = i
      }
    }
    return if (bestIdx >= 0 && bestDist <= maxDistance) bestIdx else null
  }

  fun joinSelectedWordsForCopy(
    words: List<PdfWordBox>,
    startIndex: Int,
    endIndex: Int,
  ): String {
    if (words.isEmpty()) return ""
    val lo = min(startIndex, endIndex).coerceIn(0, words.lastIndex)
    val hi = max(startIndex, endIndex).coerceIn(0, words.lastIndex)
    if (lo > hi) return ""
    val sb = StringBuilder()
    var prev: PdfWordBox? = null
    for (i in lo..hi) {
      val w = words[i]
      val p = prev
      if (p != null) {
        val lineBreak = w.lineIndex != p.lineIndex
        if (lineBreak) {
          val lineH = max(p.normBottom - p.normTop, 0.014f)
          val gapY = w.normTop - p.normBottom
          sb.append(if (gapY > lineH * 1.35f) "\n\n" else "\n")
        } else {
          sb.append(' ')
        }
      }
      sb.append(w.text)
      prev = w
    }
    return sb.toString().trim()
  }

  fun mergeSameLineSelectionRects(
    words: List<PdfWordBox>,
    startIndex: Int,
    endIndex: Int,
  ): List<PdfWordBox> {
    if (words.isEmpty()) return emptyList()
    val lo = min(startIndex, endIndex).coerceIn(0, words.lastIndex)
    val hi = max(startIndex, endIndex).coerceIn(0, words.lastIndex)
    val merged = mutableListOf<PdfWordBox>()
    var run: PdfWordBox? = null
    for (i in lo..hi) {
      val w = words[i]
      val cur = run
      if (
        cur != null &&
          cur.lineIndex == w.lineIndex &&
          abs(cur.normTop - w.normTop) < 0.025f &&
          (w.normLeft - cur.normRight) < 0.06f
      ) {
        run =
          cur.copy(
            text = "${cur.text} ${w.text}",
            normLeft = min(cur.normLeft, w.normLeft),
            normTop = min(cur.normTop, w.normTop),
            normRight = max(cur.normRight, w.normRight),
            normBottom = max(cur.normBottom, w.normBottom),
          )
      } else {
        if (cur != null) merged.add(cur)
        run = w
      }
    }
    if (run != null) merged.add(run)
    return merged
  }

  data class MobileReflowPage(
    val pageIndex: Int,
    val paragraphs: List<String>,
    val isFromOcr: Boolean,
    val needsOcr: Boolean,
  )

  fun buildMobileReflowPage(
    pageIndex: Int,
    words: List<PdfWordBox>,
    needsOcr: Boolean,
  ): MobileReflowPage {
    if (words.isEmpty()) {
      return MobileReflowPage(
        pageIndex = pageIndex,
        paragraphs = emptyList(),
        isFromOcr = false,
        needsOcr = needsOcr,
      )
    }
    val lines = mutableListOf<Pair<Float, String>>()
    var curLineIdx = words.first().lineIndex
    var curLineTop = words.first().normTop
    var curLineBottom = words.first().normBottom
    val lineWords = mutableListOf<String>()

    words.forEach { w ->
      if (w.lineIndex != curLineIdx && lineWords.isNotEmpty()) {
        lines.add(curLineTop to lineWords.joinToString(" "))
        lineWords.clear()
        curLineIdx = w.lineIndex
        curLineTop = w.normTop
        curLineBottom = w.normBottom
      } else {
        curLineTop = min(curLineTop, w.normTop)
        curLineBottom = max(curLineBottom, w.normBottom)
      }
      lineWords.add(w.text)
    }
    if (lineWords.isNotEmpty()) {
      lines.add(curLineTop to lineWords.joinToString(" "))
    }

    val paragraphs = mutableListOf<String>()
    val paraBuilder = StringBuilder()
    var prevTop = lines.first().first
    val lineHeights = words.map { max(it.normBottom - it.normTop, 0.012f) }
    val avgLineH = lineHeights.average().toFloat().coerceAtLeast(0.014f)

    lines.forEachIndexed { idx, (top, text) ->
      if (idx == 0) {
        paraBuilder.append(text)
      } else {
        val gap = top - prevTop
        if (gap > avgLineH * 2.1f) {
          paragraphs.add(paraBuilder.toString().trim())
          paraBuilder.clear()
          paraBuilder.append(text)
        } else {
          if (paraBuilder.endsWith("-")) {
            paraBuilder.deleteCharAt(paraBuilder.lastIndex)
            paraBuilder.append(text)
          } else {
            paraBuilder.append(' ').append(text)
          }
        }
      }
      prevTop = top
    }
    if (paraBuilder.isNotEmpty()) {
      paragraphs.add(paraBuilder.toString().trim())
    }

    return MobileReflowPage(
      pageIndex = pageIndex,
      paragraphs = paragraphs.filter { it.isNotBlank() },
      isFromOcr = words.any { it.isFromOcr },
      needsOcr = false,
    )
  }
}

/**
 * Renders word-level selection highlights, search match highlights, and draggable start/end
 * teardrop handles inside a single PDF page box. Coordinate transforms stay naturally in sync
 * with any parent pinch-zoom / pan scale because this overlay lives inside the transformed page.
 */
@Composable
fun PdfPageTextSelectionOverlay(
  words: List<PdfWordBox>,
  selectedStartIdx: Int?,
  selectedEndIdx: Int?,
  searchHighlights: List<PdfSearchHighlightBox>,
  activeHighlightColor: Color = MaterialTheme.colorScheme.primary,
  onSelectRange: (Int, Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  val density = LocalDensity.current
  val latestWords by rememberUpdatedState(words)
  val latestStart by rememberUpdatedState(selectedStartIdx)
  val latestEnd by rememberUpdatedState(selectedEndIdx)
  val latestOnSelectRange by rememberUpdatedState(onSelectRange)

  val hasSelection =
    words.isNotEmpty() &&
      selectedStartIdx != null &&
      selectedEndIdx != null &&
      selectedStartIdx in words.indices &&
      selectedEndIdx in words.indices

  val mergedRects =
    remember(words, selectedStartIdx, selectedEndIdx) {
      if (hasSelection) {
        PdfTextSelectionMath.mergeSameLineSelectionRects(
          words = words,
          startIndex = selectedStartIdx!!,
          endIndex = selectedEndIdx!!,
        )
      } else {
        emptyList()
      }
    }

  BoxWithConstraints(modifier = modifier.fillMaxSize()) {
    val pageW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
    val pageH = constraints.maxHeight.toFloat().coerceAtLeast(1f)

    // Render search highlights + selected word rectangles
    if (searchHighlights.isNotEmpty() || mergedRects.isNotEmpty()) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        searchHighlights.forEach { box ->
          val l = box.normLeft * size.width
          val t = box.normTop * size.height
          val w = ((box.normRight - box.normLeft) * size.width).coerceAtLeast(8f)
          val h = ((box.normBottom - box.normTop) * size.height).coerceAtLeast(8f)
          drawRoundRect(
            color = Color(0xFFF59E0B).copy(alpha = 0.38f),
            topLeft = Offset(l - 1f, t - 1f),
            size = Size(w + 2f, h + 2f),
            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
          )
        }
        mergedRects.forEach { rect ->
          val l = rect.normLeft * size.width
          val t = rect.normTop * size.height
          val w = ((rect.normRight - rect.normLeft) * size.width).coerceAtLeast(8f)
          val h = ((rect.normBottom - rect.normTop) * size.height).coerceAtLeast(8f)
          drawRoundRect(
            color = activeHighlightColor.copy(alpha = 0.28f),
            topLeft = Offset(l, t),
            size = Size(w, h),
            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
          )
        }
      }
    }

    if (hasSelection) {
      val lo = min(selectedStartIdx!!, selectedEndIdx!!).coerceIn(0, words.lastIndex)
      val hi = max(selectedStartIdx!!, selectedEndIdx!!).coerceIn(0, words.lastIndex)
      val startWord = words[lo]
      val endWord = words[hi]
      val handleTouchPx = with(density) { 48.dp.toPx() }
      val halfTouch = handleTouchPx * 0.5f

      // Start teardrop handle anchored at bottom-left of first selected word
      var dragStartX by remember { mutableFloatStateOf(0f) }
      var dragStartY by remember { mutableFloatStateOf(0f) }
      var startHandleFixedAnchor by remember { mutableIntStateOf(hi) }
      val startAnchorX = startWord.normLeft * pageW
      val startAnchorY = startWord.normBottom * pageH

      Canvas(
        modifier =
          Modifier.offset {
            IntOffset(
              x = (startAnchorX - halfTouch).roundToInt(),
              y = (startAnchorY - 4f).roundToInt(),
            )
          }
            .size(48.dp)
            .testTag("viewer_selection_start_handle")
            .pointerInput(words) {
              detectDragGestures(
                onDragStart = {
                  val curLo = min(latestStart ?: 0, latestEnd ?: 0).coerceIn(0, latestWords.lastIndex)
                  startHandleFixedAnchor = max(latestStart ?: 0, latestEnd ?: 0).coerceIn(0, latestWords.lastIndex)
                  val sw = latestWords[curLo]
                  dragStartX = sw.normLeft * pageW
                  dragStartY = sw.normCenterY * pageH
                },
                onDrag = { change, dragAmount ->
                  change.consume()
                  dragStartX += dragAmount.x
                  dragStartY += dragAmount.y
                  val nx = (dragStartX / pageW).coerceIn(0f, 1f)
                  val ny = (dragStartY / pageH).coerceIn(0f, 1f)
                  val hit = PdfTextSelectionMath.findNearestWordIndex(latestWords, nx, ny, maxDistance = 0.25f)
                  if (hit != null) {
                    latestOnSelectRange(min(hit, startHandleFixedAnchor), max(hit, startHandleFixedAnchor))
                  }
                },
              )
            },
      ) {
        val cx = size.width * 0.5f
        val r = 7.dp.toPx()
        drawLine(
          color = activeHighlightColor,
          start = Offset(cx, 0f),
          end = Offset(cx, r),
          strokeWidth = 2.dp.toPx(),
        )
        drawCircle(
          color = activeHighlightColor,
          radius = r * 0.92f,
          center = Offset(cx - r * 0.55f, r * 1.95f),
        )
      }

      // End teardrop handle anchored at bottom-right of last selected word
      var dragEndX by remember { mutableFloatStateOf(0f) }
      var dragEndY by remember { mutableFloatStateOf(0f) }
      var endHandleFixedAnchor by remember { mutableIntStateOf(lo) }
      val endAnchorX = endWord.normRight * pageW
      val endAnchorY = endWord.normBottom * pageH

      Canvas(
        modifier =
          Modifier.offset {
            IntOffset(
              x = (endAnchorX - halfTouch).roundToInt(),
              y = (endAnchorY - 4f).roundToInt(),
            )
          }
            .size(48.dp)
            .testTag("viewer_selection_end_handle")
            .pointerInput(words) {
              detectDragGestures(
                onDragStart = {
                  endHandleFixedAnchor = min(latestStart ?: 0, latestEnd ?: 0).coerceIn(0, latestWords.lastIndex)
                  val curHi = max(latestStart ?: 0, latestEnd ?: 0).coerceIn(0, latestWords.lastIndex)
                  val ew = latestWords[curHi]
                  dragEndX = ew.normRight * pageW
                  dragEndY = ew.normCenterY * pageH
                },
                onDrag = { change, dragAmount ->
                  change.consume()
                  dragEndX += dragAmount.x
                  dragEndY += dragAmount.y
                  val nx = (dragEndX / pageW).coerceIn(0f, 1f)
                  val ny = (dragEndY / pageH).coerceIn(0f, 1f)
                  val hit = PdfTextSelectionMath.findNearestWordIndex(latestWords, nx, ny, maxDistance = 0.25f)
                  if (hit != null) {
                    latestOnSelectRange(min(endHandleFixedAnchor, hit), max(endHandleFixedAnchor, hit))
                  }
                },
              )
            },
      ) {
        val cx = size.width * 0.5f
        val r = 7.dp.toPx()
        drawLine(
          color = activeHighlightColor,
          start = Offset(cx, 0f),
          end = Offset(cx, r),
          strokeWidth = 2.dp.toPx(),
        )
        drawCircle(
          color = activeHighlightColor,
          radius = r * 0.92f,
          center = Offset(cx + r * 0.55f, r * 1.95f),
        )
      }
    }
  }
}
