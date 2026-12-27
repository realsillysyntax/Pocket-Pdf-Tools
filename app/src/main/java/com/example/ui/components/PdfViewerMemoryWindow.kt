package com.example.ui.components

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

data class VisiblePageBounds(
  val index: Int,
  val offsetPx: Int,
  val sizePx: Int,
)

data class VerticalRenderWindow(
  val retainPages: Set<Int>,
  val prefetchPages: List<Int>,
)

/**
 * Computes which PDF pages should stay cached around the active viewport and which nearby pages
 * should be lazily pre-rendered, preventing full-document bitmap allocations on large PDFs and
 * low-RAM devices.
 */
fun computeVerticalRenderRetentionWindow(
  firstVisibleIdx: Int,
  lastVisibleIdx: Int,
  currentPage: Int,
  pageCount: Int,
  keepRadius: Int,
  prefetchRadius: Int,
): VerticalRenderWindow {
  if (pageCount <= 0) {
    return VerticalRenderWindow(retainPages = emptySet(), prefetchPages = emptyList())
  }
  val maxIdx = pageCount - 1
  val safeFirst = firstVisibleIdx.coerceIn(0, maxIdx)
  val safeLast = lastVisibleIdx.coerceIn(safeFirst, maxIdx)
  val safeCurrent = currentPage.coerceIn(0, maxIdx)
  val safeKeep = keepRadius.coerceAtLeast(1)
  val safePrefetch = prefetchRadius.coerceAtLeast(0)

  val retainStart = (safeFirst - safeKeep).coerceAtLeast(0)
  val retainEnd = (safeLast + safeKeep).coerceAtMost(maxIdx)
  val retainSet = HashSet<Int>((retainEnd - retainStart + 2).coerceAtLeast(2))
  for (p in retainStart..retainEnd) {
    retainSet.add(p)
  }
  retainSet.add(safeCurrent)

  val prefetch = ArrayList<Int>((safeLast - safeFirst + 1) + safePrefetch * 2)
  for (p in safeFirst..safeLast) {
    prefetch.add(p)
  }
  for (step in 1..safePrefetch) {
    val next = safeLast + step
    if (next <= maxIdx) prefetch.add(next)
    val prev = safeFirst - step
    if (prev >= 0) prefetch.add(prev)
  }

  return VerticalRenderWindow(
    retainPages = retainSet,
    prefetchPages = prefetch.distinct(),
  )
}

/**
 * Picks the PDF page that occupies the center/largest visible span of the vertical viewport so
 * switching between Vertical Scroll and Horizontal Swipe preserves the user's true reading locus.
 */
fun resolveDominantVisiblePage(
  visibleItems: List<VisiblePageBounds>,
  viewportHeightPx: Int,
  pageCount: Int,
  fallbackPage: Int,
): Int {
  if (pageCount <= 0) return 0
  val maxIdx = pageCount - 1
  val clampedFallback = fallbackPage.coerceIn(0, maxIdx)
  if (visibleItems.isEmpty()) return clampedFallback

  val validItems = visibleItems.filter { it.index in 0..maxIdx && it.sizePx > 0 }
  if (validItems.isEmpty()) return clampedFallback

  val vh = viewportHeightPx.coerceAtLeast(1)
  val centerPx = vh * 0.5f

  // Prefer the page whose rendered bounds contain the viewport vertical center; otherwise pick the
  // page with the maximum visible intersection area (breaking ties by proximity to center).
  val centerMatch =
    validItems.firstOrNull { item ->
      centerPx >= item.offsetPx.toFloat() && centerPx <= (item.offsetPx + item.sizePx).toFloat()
    }
  if (centerMatch != null) return centerMatch.index

  return validItems
    .maxWithOrNull(
      compareBy<VisiblePageBounds> { item ->
        val visibleTop = max(0, item.offsetPx)
        val visibleBottom = min(vh, item.offsetPx + item.sizePx)
        (visibleBottom - visibleTop).coerceAtLeast(0)
      }.thenByDescending { item ->
        val itemMid = item.offsetPx + item.sizePx * 0.5f
        abs(itemMid - centerPx)
      }
    )
    ?.index
    ?.coerceIn(0, maxIdx)
    ?: clampedFallback
}
