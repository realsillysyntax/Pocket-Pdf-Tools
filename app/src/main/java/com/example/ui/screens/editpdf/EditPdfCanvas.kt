package com.example.ui.screens.editpdf

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.example.pdf.AiSignatureEngine
import com.example.pdf.DoodleStrokeData
import com.example.pdf.EditorPageSpec
import com.example.pdf.EditorTextAlignment
import com.example.pdf.EditorToolMode
import com.example.pdf.PdfEditLayer
import com.example.pdf.PdfShapeType
import com.example.pdf.PdfTextEditAction
import com.example.pdf.PdfTextEditOp
import com.example.pdf.PdfTextSpanElement
import com.example.pdf.PdfZoomFitMode
import com.example.pdf.TextMarkupType
import com.example.pdf.resolveComposeFontFamily
import com.example.ui.components.InteractiveSignatureOverlay
import com.example.ui.components.PdfReaderSwipeConfig
import com.example.ui.components.clampPanOffset
import com.example.ui.components.computeFocalZoomPan
import com.example.ui.components.computePageDisplayDimensionsPx
import com.example.ui.components.resolveDoubleTapZoom
import com.example.ui.theme.LogoCrimson
import com.example.ui.theme.PocketMotionSpecs
import com.example.ui.theme.rememberPrefersReducedMotion
import java.io.File
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun EditPdfCanvas(
  pageSpec: EditorPageSpec?,
  pageBitmap: Bitmap?,
  extractedSpans: List<PdfTextSpanElement>,
  pageWidthPt: Float = 595f,
  textEdits: List<PdfTextEditOp> = emptyList(),
  selectedTool: EditorToolMode,
  selectedLayerId: String?,
  showTextSpansOverlay: Boolean,
  zoomScale: Float,
  panOffset: Offset,
  displayZoomScale: Float = zoomScale,
  displayPanOffset: Offset = panOffset,
  fitMode: PdfZoomFitMode = PdfZoomFitMode.FIT_PAGE,
  inlineEditSession: InlineTextEditSession? = null,
  activeDrawColor: Color,
  activeDrawWidthPt: Float,
  activeMarkupType: TextMarkupType,
  activeMarkupColor: Color,
  activeMarkupStrokeWidthPt: Float = 2.4f,
  activeShapeType: PdfShapeType,
  activeShapeColor: Color,
  activeShapeStrokeWidthPt: Float = 2.6f,
  activeRedactColor: Color,
  onZoomPanChange: (Float, Offset, Boolean) -> Unit,
  onSelectLayer: (String?) -> Unit,
  onBeginDragLayer: () -> Unit,
  onDragLayerMove: (PdfEditLayer) -> Unit,
  onEndDragLayer: () -> Unit,
  onDoubleTapTextLayer: (PdfEditLayer.TextLayer) -> Unit,
  onTapExtractedSpan: (PdfTextSpanElement) -> Unit,
  onTapTextEdit: (PdfTextEditOp) -> Unit = {},
  onTapToAddTextAt: (Float, Float) -> Unit,
  onInlineDraftOpChange: ((PdfTextEditOp) -> PdfTextEditOp) -> Unit = {},
  onInlineDraftLayerChange: ((PdfEditLayer.TextLayer) -> PdfEditLayer.TextLayer) -> Unit = {},
  onCommitInlineEdit: () -> Unit = {},
  onCommitDoodle: (List<DoodleStrokeData>) -> Unit,
  onCommitDragMarkup: (Float, Float, Float, Float) -> Unit,
  onCommitDragShape: (Float, Float, Float, Float) -> Unit,
  onCommitDragRedact: (Float, Float, Float, Float) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val reducedMotion = rememberPrefersReducedMotion()
  val activeDrawPoints = remember { mutableStateListOf<Pair<Float, Float>>() }
  var dragBoxStart by remember { mutableStateOf<Pair<Float, Float>?>(null) }
  var dragBoxEnd by remember { mutableStateOf<Pair<Float, Float>?>(null) }

  BoxWithConstraints(
    modifier = modifier.fillMaxSize().clipToBounds(),
    contentAlignment = Alignment.Center,
  ) {
    if (pageBitmap == null || pageSpec == null) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        CircularProgressIndicator()
        Text("Rendering PDF page...", style = MaterialTheme.typography.bodySmall)
      }
      return@BoxWithConstraints
    }

    val density = LocalDensity.current
    val aspect = pageBitmap.width.toFloat() / pageBitmap.height.coerceAtLeast(1)
    val maxAvailWpx = with(density) { (maxWidth - 4.dp).coerceAtLeast(120.dp).toPx() }
    val maxAvailHpx = with(density) { (maxHeight - 4.dp).coerceAtLeast(120.dp).toPx() }
    val displayDimPx =
      computePageDisplayDimensionsPx(
        viewportWidthPx = maxAvailWpx,
        viewportHeightPx = maxAvailHpx,
        pageAspect = aspect,
        fitMode = fitMode,
        pageWidthPt = pageWidthPt,
        densityScale = density.density,
      )
    val fittedWpx = displayDimPx.width.toFloat().coerceAtLeast(120f)
    val fittedHpx = displayDimPx.height.toFloat().coerceAtLeast(120f)
    val fittedWdp = with(density) { fittedWpx.toDp() }
    val fittedHdp = with(density) { fittedHpx.toDp() }

    val isDragCreateTool =
      selectedTool == EditorToolMode.DRAW ||
        selectedTool == EditorToolMode.MARKUP ||
        selectedTool == EditorToolMode.SHAPE ||
        selectedTool == EditorToolMode.REDACT

    val zoomConfig = remember { PdfReaderSwipeConfig() }
    var canvasViewportSize by remember { mutableStateOf(IntSize.Zero) }
    var pageSurfaceSize by remember { mutableStateOf(IntSize.Zero) }
    var savedPrevZoom by remember { mutableFloatStateOf(zoomConfig.doubleTapZoomScale) }
    var isTouchingSignatureOverlay by remember { mutableStateOf(false) }
    val latestZoom by rememberUpdatedState(zoomScale)
    val latestPan by rememberUpdatedState(panOffset)
    val latestTouchingOverlay by rememberUpdatedState(isTouchingSignatureOverlay)
    val latestInlineActive by rememberUpdatedState(inlineEditSession != null)
    val latestOnZoomPan by rememberUpdatedState(onZoomPanChange)
    val latestOnSelectLayer by rememberUpdatedState(onSelectLayer)
    val latestOnBeginDrag by rememberUpdatedState(onBeginDragLayer)
    val latestOnDragMove by rememberUpdatedState(onDragLayerMove)
    val latestOnEndDrag by rememberUpdatedState(onEndDragLayer)
    val latestOnCommitInline by rememberUpdatedState(onCommitInlineEdit)

    Box(
      modifier =
        Modifier.fillMaxSize()
          .onSizeChanged { canvasViewportSize = it }
          .then(
            if (!isDragCreateTool) {
              Modifier.pointerInput(pageSpec.id, fitMode) {
                detectTapGestures(
                  onDoubleTap = { tapPos ->
                    if (!latestInlineActive) {
                      val res =
                        resolveDoubleTapZoom(
                          currentZoom = latestZoom,
                          savedPreviousZoom = savedPrevZoom,
                          tapPoint = tapPos,
                          viewportSize = canvasViewportSize,
                          pageContentSize = pageSurfaceSize,
                          config = zoomConfig,
                        )
                      savedPrevZoom = res.savedPreviousZoom
                      latestOnZoomPan(res.nextZoom, res.nextPan, false)
                    }
                  },
                  onTap = {
                    if (latestInlineActive) {
                      latestOnCommitInline()
                    } else {
                      latestOnSelectLayer(null)
                    }
                  },
                )
              }.pointerInput(pageSpec.id, fitMode) {
                val touchSlop = viewConfiguration.touchSlop
                awaitEachGesture {
                  awaitFirstDown(requireUnconsumed = false)
                  var hasMultiTouch = false
                  var panUnlocked = false
                  var accumPanX = 0f
                  var accumPanY = 0f
                  var curZoom = latestZoom
                  var curPan = latestPan
                  try {
                    do {
                      val event = awaitPointerEvent()
                      val activeCount = event.changes.count { it.pressed }
                      if (activeCount >= 2) hasMultiTouch = true

                      val zoomDelta = event.calculateZoom()
                      val panDelta = event.calculatePan()
                      val centroid = event.calculateCentroid(useCurrent = true)
                      val anyConsumedByChild = event.changes.any { it.isConsumed }
                      val pageOverflowsViewport =
                        pageSurfaceSize.width * curZoom > canvasViewportSize.width + 2f ||
                          pageSurfaceSize.height * curZoom > canvasViewportSize.height + 2f

                      if (activeCount >= 2 || (hasMultiTouch && activeCount >= 1)) {
                        val oldZoom = curZoom
                        val nextZoom = (oldZoom * zoomDelta).coerceIn(1f, zoomConfig.maxZoomScale)
                        val safeCentroid =
                          if (centroid.isSpecified) centroid
                          else Offset(canvasViewportSize.width * 0.5f, canvasViewportSize.height * 0.5f)
                        val nextPan =
                          computeFocalZoomPan(
                            currentZoom = oldZoom,
                            nextZoom = nextZoom,
                            currentPan = curPan,
                            panDelta = panDelta,
                            focalPoint = safeCentroid,
                            viewportSize = canvasViewportSize,
                            pageContentSize = pageSurfaceSize,
                          )
                        curZoom = nextZoom
                        curPan = nextPan
                        if (nextZoom > zoomConfig.zoomResetThreshold) savedPrevZoom = nextZoom
                        latestOnZoomPan(nextZoom, nextPan, true)
                        event.changes.forEach { if (it.positionChanged()) it.consume() }
                      } else if (
                        activeCount == 1 &&
                        !anyConsumedByChild &&
                        !latestTouchingOverlay &&
                        (curZoom > zoomConfig.zoomResetThreshold || pageOverflowsViewport)
                      ) {
                        accumPanX += panDelta.x
                        accumPanY += panDelta.y
                        if (!panUnlocked && kotlin.math.hypot(accumPanX, accumPanY) > touchSlop) {
                          panUnlocked = true
                        }
                        if (panUnlocked && panDelta != Offset.Zero) {
                          val nextPan =
                            clampPanOffset(
                              rawPan = curPan + panDelta,
                              scale = curZoom,
                              viewportSize = canvasViewportSize,
                              pageContentSize = pageSurfaceSize,
                            )
                          curPan = nextPan
                          latestOnZoomPan(curZoom, nextPan, true)
                          event.changes.forEach { if (it.positionChanged()) it.consume() }
                        }
                      }
                    } while (event.changes.any { it.pressed })
                  } finally {
                    val settledZoom = if (curZoom <= 1.005f) 1f else curZoom
                    val settledPan =
                      clampPanOffset(
                        rawPan = curPan,
                        scale = settledZoom,
                        viewportSize = canvasViewportSize,
                        pageContentSize = pageSurfaceSize,
                      )
                    latestOnZoomPan(settledZoom, settledPan, false)
                  }
                }
              }
            } else {
              Modifier
            }
          ),
      contentAlignment = Alignment.Center,
    ) {
      Surface(
        shadowElevation = 6.dp,
        color = Color.White,
        border = BorderStroke(1.4.dp, MaterialTheme.colorScheme.outline),
        modifier =
          Modifier.requiredSize(width = fittedWdp, height = fittedHdp)
            .onSizeChanged { pageSurfaceSize = it }
            .graphicsLayer {
              scaleX = displayZoomScale
              scaleY = displayZoomScale
              translationX = displayPanOffset.x
              translationY = displayPanOffset.y
            },
      ) {
        BoxWithConstraints(
          modifier =
            Modifier.fillMaxSize()
              .testTag("edit_pdf_page_surface")
              .then(
                when (selectedTool) {
                  EditorToolMode.ADD_TEXT,
                  EditorToolMode.TEXT_BOX ->
                    Modifier.pointerInput(selectedTool, pageSpec.id) {
                      detectTapGestures { offset ->
                        val nx = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0.08f, 0.92f)
                        val ny = (offset.y / size.height.coerceAtLeast(1)).coerceIn(0.06f, 0.94f)
                        onTapToAddTextAt(nx, ny)
                      }
                    }
                  EditorToolMode.DRAW ->
                    Modifier.pointerInput(activeDrawColor, activeDrawWidthPt, pageSpec.id) {
                      detectDragGestures(
                        onDragStart = { start ->
                          activeDrawPoints.clear()
                          val w = size.width.toFloat().coerceAtLeast(1f)
                          val h = size.height.toFloat().coerceAtLeast(1f)
                          activeDrawPoints.add((start.x / w).coerceIn(0f, 1f) to (start.y / h).coerceIn(0f, 1f))
                        },
                        onDrag = { change, _ ->
                          change.consume()
                          val w = size.width.toFloat().coerceAtLeast(1f)
                          val h = size.height.toFloat().coerceAtLeast(1f)
                          activeDrawPoints.add(
                            (change.position.x / w).coerceIn(0f, 1f) to (change.position.y / h).coerceIn(0f, 1f)
                          )
                        },
                        onDragEnd = {
                          if (activeDrawPoints.size >= 2) {
                            onCommitDoodle(
                              listOf(
                                DoodleStrokeData(
                                  normalizedPoints = activeDrawPoints.toList(),
                                  argbColor = activeDrawColor.toArgb(),
                                  strokeWidthPt = activeDrawWidthPt,
                                )
                              )
                            )
                          }
                          activeDrawPoints.clear()
                        },
                        onDragCancel = { activeDrawPoints.clear() },
                      )
                    }
                  EditorToolMode.MARKUP,
                  EditorToolMode.SHAPE,
                  EditorToolMode.REDACT ->
                    Modifier.pointerInput(selectedTool, pageSpec.id) {
                      detectDragGestures(
                        onDragStart = { start ->
                          val w = size.width.toFloat().coerceAtLeast(1f)
                          val h = size.height.toFloat().coerceAtLeast(1f)
                          val p = (start.x / w).coerceIn(0f, 1f) to (start.y / h).coerceIn(0f, 1f)
                          dragBoxStart = p
                          dragBoxEnd = p
                        },
                        onDrag = { change, _ ->
                          change.consume()
                          val w = size.width.toFloat().coerceAtLeast(1f)
                          val h = size.height.toFloat().coerceAtLeast(1f)
                          dragBoxEnd =
                            (change.position.x / w).coerceIn(0f, 1f) to (change.position.y / h).coerceIn(0f, 1f)
                        },
                        onDragEnd = {
                          val s = dragBoxStart
                          val e = dragBoxEnd
                          dragBoxStart = null
                          dragBoxEnd = null
                          if (s != null && e != null) {
                            val dist = max(abs(s.first - e.first), abs(s.second - e.second))
                            if (dist >= 0.025f) {
                              when (selectedTool) {
                                EditorToolMode.MARKUP -> onCommitDragMarkup(s.first, s.second, e.first, e.second)
                                EditorToolMode.SHAPE -> onCommitDragShape(s.first, s.second, e.first, e.second)
                                EditorToolMode.REDACT -> onCommitDragRedact(s.first, s.second, e.first, e.second)
                                else -> Unit
                              }
                            }
                          }
                        },
                        onDragCancel = {
                          dragBoxStart = null
                          dragBoxEnd = null
                        },
                      )
                    }
                  else -> Modifier
                }
              ),
        ) {
          val pageWpx = with(LocalDensity.current) { maxWidth.toPx() }.coerceAtLeast(1f)
          val pageHpx = with(LocalDensity.current) { maxHeight.toPx() }.coerceAtLeast(1f)
          val pxPerPt = pageWpx / pageWidthPt.coerceAtLeast(100f)

          AnimatedContent(
            targetState = pageSpec.id to pageBitmap,
            transitionSpec = {
              val ms = PocketMotionSpecs.duration(140, reducedMotion)
              fadeIn(tween(ms)) togetherWith fadeOut(tween((ms * 0.65f).toInt().coerceAtLeast(1)))
            },
            label = "edit_pdf_page_crossfade",
            modifier = Modifier.fillMaxSize(),
          ) { (_, bmp) ->
            Image(
              bitmap = bmp.asImageBitmap(),
              contentDescription = "Editable PDF Page",
              contentScale = ContentScale.FillBounds,
              filterQuality = FilterQuality.High,
              modifier = Modifier.fillMaxSize(),
            )
          }

          val activeSpanEditId = (inlineEditSession as? InlineTextEditSession.ExistingSpan)?.span?.id
          val activeLayerEditId =
            (inlineEditSession as? InlineTextEditSession.ExistingTextLayer)?.draftLayer?.id

          // Live clean preview of stream-edited & deleted PDF text (zero borders, zero highlight tint)
          val visibleTextEdits =
            remember(textEdits, activeSpanEditId) {
              textEdits.filterNot { it.targetSpanId == activeSpanEditId }
            }
          if (visibleTextEdits.isNotEmpty()) {
            val canvasDensity = LocalDensity.current
            Canvas(modifier = Modifier.fillMaxSize()) {
              visibleTextEdits.forEach { edit ->
                val l = (edit.normLeft * size.width - 1f).coerceAtLeast(0f)
                val t = (edit.normTop * size.height).coerceAtLeast(0f)
                val r = (edit.normRight * size.width + 1f).coerceAtMost(size.width)
                val b = (edit.normBottom * size.height + 1f).coerceAtMost(size.height)
                drawRect(
                  color = Color(edit.fallbackCoverColorArgb),
                  topLeft = Offset(l, t),
                  size = Size((r - l).coerceAtLeast(6f), (b - t).coerceAtLeast(6f)),
                )
              }
            }
            visibleTextEdits.forEach { edit ->
              val xPx = (edit.normLeft * pageWpx).roundToInt()
              val yPx = (edit.normTop * pageHpx).roundToInt()
              val spanWDp = with(canvasDensity) { ((edit.normRight - edit.normLeft) * pageWpx).toDp() }
              val maxAllowWDp = with(canvasDensity) { ((1f - edit.normLeft) * pageWpx).toDp() }
              val hDp = with(canvasDensity) { ((edit.normBottom - edit.normTop) * pageHpx).toDp() }
              val exactFontSp = with(canvasDensity) { (edit.fontSizeSp * pxPerPt).coerceAtLeast(4f).toSp() }
              Box(
                contentAlignment = Alignment.CenterStart,
                modifier =
                  Modifier.offset { IntOffset(xPx, yPx) }
                    .size(
                      width = spanWDp.coerceAtLeast(24.dp),
                      height = hDp.coerceAtLeast(14.dp),
                    )
                    .then(
                      if (selectedTool == EditorToolMode.REPLACE_TEXT || selectedTool == EditorToolMode.SELECT) {
                        Modifier.pointerInput(edit.id, selectedTool) {
                          detectTapGestures(onTap = { onTapTextEdit(edit) })
                        }
                      } else {
                        Modifier
                      }
                    ),
              ) {
                if (edit.action == PdfTextEditAction.REPLACE && edit.newText.isNotEmpty()) {
                  Text(
                    text = edit.newText,
                    color = Color(edit.colorArgb),
                    fontFamily = resolveComposeFontFamily(edit.fontFamily, context, edit.importedFontId),
                    fontSize = exactFontSp,
                    fontWeight = if (edit.isBold) FontWeight.Bold else FontWeight.Normal,
                    fontStyle = if (edit.isItalic) FontStyle.Italic else FontStyle.Normal,
                    textDecoration = if (edit.isUnderline) TextDecoration.Underline else TextDecoration.None,
                    textAlign =
                      when (edit.alignment) {
                        EditorTextAlignment.LEFT -> TextAlign.Start
                        EditorTextAlignment.CENTER -> TextAlign.Center
                        EditorTextAlignment.RIGHT -> TextAlign.End
                      },
                    lineHeight = exactFontSp * edit.lineSpacingMultiplier.coerceIn(0.9f, 2f),
                    softWrap = true,
                    modifier =
                      Modifier.wrapContentWidth(align = Alignment.Start, unbounded = true)
                        .widthIn(max = maxAllowWDp.coerceAtLeast(spanWDp)),
                  )
                }
              }
            }
          }

          // Genuine PDF content-stream extracted text span guides (only on unedited spans)
          if (showTextSpansOverlay || selectedTool == EditorToolMode.REPLACE_TEXT) {
            val editedIds = remember(textEdits, activeSpanEditId) {
              textEdits.map { it.targetSpanId }.toSet() + listOfNotNull(activeSpanEditId)
            }
            val uneditedSpans = remember(extractedSpans, editedIds) { extractedSpans.filterNot { it.id in editedIds } }
            Canvas(modifier = Modifier.fillMaxSize()) {
              uneditedSpans.forEach { span ->
                val l = span.normLeft * size.width
                val t = span.normTop * size.height
                val w = ((span.normRight - span.normLeft) * size.width).coerceAtLeast(12f)
                val h = ((span.normBottom - span.normTop) * size.height).coerceAtLeast(10f)
                drawRect(
                  color = Color(0xFF2563EB).copy(alpha = 0.06f),
                  topLeft = Offset(l, t),
                  size = Size(w, h),
                )
                drawRect(
                  color = Color(0xFF2563EB).copy(alpha = 0.55f),
                  topLeft = Offset(l, t),
                  size = Size(w, h),
                  style =
                    Stroke(
                      width = 0.9.dp.toPx(),
                      pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 4f)),
                    ),
                )
              }
            }
            uneditedSpans.forEach { span ->
              val xPx = (span.normLeft * pageWpx).roundToInt()
              val yPx = (span.normTop * pageHpx).roundToInt()
              val wDp = with(LocalDensity.current) { ((span.normRight - span.normLeft) * pageWpx).toDp() }
              val hDp = with(LocalDensity.current) { ((span.normBottom - span.normTop) * pageHpx).toDp() }
              Box(
                modifier =
                  Modifier.offset { IntOffset(xPx, yPx) }
                    .size(width = wDp.coerceAtLeast(24.dp), height = hDp.coerceAtLeast(18.dp))
                    .testTag("editable_pdf_span_${span.id}")
                    .clickable { onTapExtractedSpan(span) }
              )
            }
          }

          // Vector Layers Canvas (Markup, Shape, Doodle, Redaction + Live Drag Previews)
          Canvas(modifier = Modifier.fillMaxSize()) {
            pageSpec.layers.forEach { layer ->
              val isSelected = layer.id == selectedLayerId
              when (layer) {
                is PdfEditLayer.MarkupLayer -> {
                  val l = min(layer.normLeft, layer.normRight) * size.width
                  val r = max(layer.normLeft, layer.normRight) * size.width
                  val t = min(layer.normTop, layer.normBottom) * size.height
                  val b = max(layer.normTop, layer.normBottom) * size.height
                  val c = Color(layer.colorArgb)
                  when (layer.markupType) {
                    TextMarkupType.HIGHLIGHT ->
                      drawRect(
                        color = c.copy(alpha = 0.36f),
                        topLeft = Offset(l, t),
                        size = Size((r - l).coerceAtLeast(8f), (b - t).coerceAtLeast(6f)),
                      )
                    TextMarkupType.UNDERLINE ->
                      drawLine(
                        c,
                        Offset(l, b),
                        Offset(r, b),
                        strokeWidth = (layer.strokeWidthPt.coerceIn(1f, 16f) * 0.9f).dp.toPx(),
                      )
                    TextMarkupType.STRIKETHROUGH -> {
                      val midY = (t + b) * 0.5f
                      drawLine(
                        c,
                        Offset(l, midY),
                        Offset(r, midY),
                        strokeWidth = (layer.strokeWidthPt.coerceIn(1f, 16f) * 0.9f).dp.toPx(),
                      )
                    }
                  }
                  if (isSelected) {
                    drawRect(
                      color = LogoCrimson,
                      topLeft = Offset(l - 2f, t - 2f),
                      size = Size((r - l + 4f).coerceAtLeast(12f), (b - t + 4f).coerceAtLeast(12f)),
                      style = Stroke(width = 1.8.dp.toPx()),
                    )
                  }
                }

                is PdfEditLayer.ShapeLayer -> {
                  val x1 = layer.startNormX * size.width
                  val y1 = layer.startNormY * size.height
                  val x2 = layer.endNormX * size.width
                  val y2 = layer.endNormY * size.height
                  val minX = min(x1, x2)
                  val minY = min(y1, y2)
                  val w = abs(x2 - x1).coerceAtLeast(8f)
                  val h = abs(y2 - y1).coerceAtLeast(8f)
                  val c = Color(layer.strokeColorArgb)
                  val sw = (layer.strokeWidthPt * 0.9f).dp.toPx()

                  when (layer.shapeType) {
                    PdfShapeType.RECTANGLE -> {
                      layer.fillColorArgb?.let {
                        drawRect(Color(it), Offset(minX, minY), Size(w, h))
                      }
                      drawRect(c, Offset(minX, minY), Size(w, h), style = Stroke(sw))
                    }
                    PdfShapeType.CIRCLE -> {
                      layer.fillColorArgb?.let {
                        drawOval(Color(it), Offset(minX, minY), Size(w, h))
                      }
                      drawOval(c, Offset(minX, minY), Size(w, h), style = Stroke(sw))
                    }
                    PdfShapeType.LINE ->
                      drawLine(c, Offset(x1, y1), Offset(x2, y2), strokeWidth = sw, cap = StrokeCap.Round)
                    PdfShapeType.ARROW -> {
                      drawLine(c, Offset(x1, y1), Offset(x2, y2), strokeWidth = sw, cap = StrokeCap.Round)
                      val angle = atan2((y2 - y1).toDouble(), (x2 - x1).toDouble())
                      val headLen = (sw * 4.2f).coerceIn(12f, 34f)
                      val w1x = (x2 - headLen * cos(angle - Math.PI / 6.0)).toFloat()
                      val w1y = (y2 - headLen * sin(angle - Math.PI / 6.0)).toFloat()
                      val w2x = (x2 - headLen * cos(angle + Math.PI / 6.0)).toFloat()
                      val w2y = (y2 - headLen * sin(angle + Math.PI / 6.0)).toFloat()
                      drawLine(c, Offset(w1x, w1y), Offset(x2, y2), strokeWidth = sw, cap = StrokeCap.Round)
                      drawLine(c, Offset(w2x, w2y), Offset(x2, y2), strokeWidth = sw, cap = StrokeCap.Round)
                    }
                  }
                  if (isSelected) {
                    drawRect(
                      color = LogoCrimson,
                      topLeft = Offset(minX - 4f, minY - 4f),
                      size = Size(w + 8f, h + 8f),
                      style = Stroke(width = 1.6.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))),
                    )
                  }
                }

                is PdfEditLayer.DoodleLayer -> {
                  layer.strokes.forEach { stroke ->
                    if (stroke.normalizedPoints.size < 2) return@forEach
                    val path =
                      Path().apply {
                        moveTo(
                          stroke.normalizedPoints.first().first * size.width,
                          stroke.normalizedPoints.first().second * size.height,
                        )
                        for (i in 1 until stroke.normalizedPoints.size) {
                          lineTo(
                            stroke.normalizedPoints[i].first * size.width,
                            stroke.normalizedPoints[i].second * size.height,
                          )
                        }
                      }
                    drawPath(
                      path = path,
                      color = Color(stroke.argbColor),
                      style =
                        Stroke(
                          width = (stroke.strokeWidthPt * 1.15f).dp.toPx(),
                          cap = StrokeCap.Round,
                          join = StrokeJoin.Round,
                        ),
                    )
                  }
                }

                is PdfEditLayer.RedactionLayer -> {
                  val l = min(layer.normLeft, layer.normRight) * size.width
                  val r = max(layer.normLeft, layer.normRight) * size.width
                  val t = min(layer.normTop, layer.normBottom) * size.height
                  val b = max(layer.normTop, layer.normBottom) * size.height
                  val w = (r - l).coerceAtLeast(14f)
                  val h = (b - t).coerceAtLeast(10f)
                  drawRect(color = Color(layer.fillColorArgb), topLeft = Offset(l, t), size = Size(w, h))
                  drawRect(
                    color = LogoCrimson,
                    topLeft = Offset(l, t),
                    size = Size(w, h),
                    style =
                      Stroke(
                        width = if (isSelected) 2.4.dp.toPx() else 1.2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f)),
                      ),
                  )
                }

                else -> Unit
              }
            }

            // Live freehand draw preview
            if (activeDrawPoints.size >= 2) {
              val path =
                Path().apply {
                  moveTo(activeDrawPoints.first().first * size.width, activeDrawPoints.first().second * size.height)
                  for (i in 1 until activeDrawPoints.size) {
                    lineTo(activeDrawPoints[i].first * size.width, activeDrawPoints[i].second * size.height)
                  }
                }
              drawPath(
                path = path,
                color = activeDrawColor,
                style =
                  Stroke(
                    width = (activeDrawWidthPt * 1.15f).dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                  ),
              )
            }

            // Live drag-to-create preview (Markup / Shape / Redact)
            val s = dragBoxStart
            val e = dragBoxEnd
            if (s != null && e != null) {
              val x1 = s.first * size.width
              val y1 = s.second * size.height
              val x2 = e.first * size.width
              val y2 = e.second * size.height
              val minX = min(x1, x2)
              val minY = min(y1, y2)
              val w = abs(x2 - x1).coerceAtLeast(4f)
              val h = abs(y2 - y1).coerceAtLeast(4f)
              when (selectedTool) {
                EditorToolMode.MARKUP ->
                  when (activeMarkupType) {
                    TextMarkupType.HIGHLIGHT ->
                      drawRect(
                        color = activeMarkupColor.copy(alpha = 0.35f),
                        topLeft = Offset(minX, minY),
                        size = Size(w, h),
                      )
                    TextMarkupType.UNDERLINE ->
                      drawLine(
                        color = activeMarkupColor,
                        start = Offset(minX, max(y1, y2)),
                        end = Offset(minX + w, max(y1, y2)),
                        strokeWidth = (activeMarkupStrokeWidthPt.coerceIn(1f, 16f) * 0.9f).dp.toPx(),
                      )
                    TextMarkupType.STRIKETHROUGH -> {
                      val midY = minY + h * 0.5f
                      drawLine(
                        color = activeMarkupColor,
                        start = Offset(minX, midY),
                        end = Offset(minX + w, midY),
                        strokeWidth = (activeMarkupStrokeWidthPt.coerceIn(1f, 16f) * 0.9f).dp.toPx(),
                      )
                    }
                  }
                EditorToolMode.SHAPE -> {
                  val previewSw = (activeShapeStrokeWidthPt.coerceIn(1f, 16f) * 0.9f).dp.toPx()
                  when (activeShapeType) {
                    PdfShapeType.RECTANGLE ->
                      drawRect(activeShapeColor, Offset(minX, minY), Size(w, h), style = Stroke(previewSw))
                    PdfShapeType.CIRCLE ->
                      drawOval(activeShapeColor, Offset(minX, minY), Size(w, h), style = Stroke(previewSw))
                    PdfShapeType.LINE,
                    PdfShapeType.ARROW ->
                      drawLine(activeShapeColor, Offset(x1, y1), Offset(x2, y2), strokeWidth = previewSw)
                  }
                }
                EditorToolMode.REDACT ->
                  drawRect(
                    color = activeRedactColor.copy(alpha = 0.85f),
                    topLeft = Offset(minX, minY),
                    size = Size(w, h),
                  )
                else -> Unit
              }
            }
          }

          // Interactive Text, Image, Signature, & Click-Target Layers
          pageSpec.layers.forEach { layer ->
            val isSelected = layer.id == selectedLayerId
            when (layer) {
              is PdfEditLayer.TextLayer -> {
                if (layer.id != activeLayerEditId) {
                  val latestTextLayer by rememberUpdatedState(layer)
                  val latestPageW by rememberUpdatedState(pageWpx)
                  val latestPageH by rememberUpdatedState(pageHpx)
                  var measuredHeightPx by remember(layer.id) { mutableIntStateOf(0) }
                  val widthDp = with(LocalDensity.current) { (layer.widthFraction * pageWpx).toDp() }
                  val centerXpx = layer.normCenterX * pageWpx
                  val centerYpx = layer.normCenterY * pageHpx
                  val effectiveHpx =
                    if (measuredHeightPx > 0) measuredHeightPx.toFloat()
                    else layer.heightFractionHint * pageHpx
                  val boxLeftPx = (centerXpx - (layer.widthFraction * pageWpx) * 0.5f).roundToInt()
                  val boxTopPx = (centerYpx - effectiveHpx * 0.5f).roundToInt()
                  val scaledFontSp = with(LocalDensity.current) { (layer.fontSizeSp * pxPerPt).coerceAtLeast(4f).toSp() }

                  Box(
                    modifier =
                      Modifier.offset { IntOffset(boxLeftPx, boxTopPx) }
                        .width(widthDp.coerceAtLeast(48.dp))
                        .onSizeChanged { sz -> measuredHeightPx = sz.height }
                        .graphicsLayer { rotationZ = layer.rotationDegrees }
                        .then(
                          if (layer.isReplacementMask && layer.coverColorArgb != null) {
                            Modifier.background(Color(layer.coverColorArgb))
                          } else {
                            Modifier
                          }
                        )
                        .then(
                          if (layer.isBoxed) {
                            Modifier.background(
                              layer.boxFillColorArgb?.let(::Color) ?: Color.Transparent,
                              RoundedCornerShape(4.dp),
                            ).border(
                              width = 1.4.dp,
                              color = layer.boxBorderColorArgb?.let(::Color) ?: Color(0xFF1D4ED8),
                              shape = RoundedCornerShape(4.dp),
                            )
                          } else {
                            Modifier
                          }
                        )
                        .then(
                          if (isSelected) {
                            Modifier.border(
                              width = 1.6.dp,
                              color = LogoCrimson,
                              shape = RoundedCornerShape(4.dp),
                            )
                          } else {
                            Modifier
                          }
                        )
                        .pointerInput(layer.id, selectedTool) {
                          detectTapGestures(
                            onTap = { latestOnSelectLayer(layer.id) },
                            onDoubleTap = { onDoubleTapTextLayer(latestTextLayer) },
                          )
                        }
                        .pointerInput(layer.id) {
                          detectDragGestures(
                            onDragStart = {
                              latestOnSelectLayer(layer.id)
                              latestOnBeginDrag()
                            },
                            onDrag = { change, dragAmount ->
                              change.consume()
                              val cur = latestTextLayer
                              val nextCx = (cur.normCenterX + dragAmount.x / latestPageW).coerceIn(0.06f, 0.94f)
                              val nextCy = (cur.normCenterY + dragAmount.y / latestPageH).coerceIn(0.04f, 0.96f)
                              latestOnDragMove(cur.copy(normCenterX = nextCx, normCenterY = nextCy))
                            },
                            onDragEnd = { latestOnEndDrag() },
                            onDragCancel = { latestOnEndDrag() },
                          )
                        }
                        .padding(if (layer.isBoxed) (layer.paddingDp * 0.75f).dp else 0.dp),
                  ) {
                    Text(
                      text = layer.text,
                      color = Color(layer.colorArgb),
                      fontFamily = resolveComposeFontFamily(layer.fontFamily, context, layer.importedFontId),
                      fontSize = scaledFontSp,
                      fontWeight = if (layer.isBold) FontWeight.Bold else FontWeight.Normal,
                      fontStyle = if (layer.isItalic) FontStyle.Italic else FontStyle.Normal,
                      textDecoration = if (layer.isUnderline) TextDecoration.Underline else TextDecoration.None,
                      letterSpacing = layer.letterSpacingEm.em,
                      lineHeight = scaledFontSp * layer.lineHeightMultiplier,
                      textAlign =
                        when (layer.alignment) {
                          EditorTextAlignment.LEFT -> TextAlign.Start
                          EditorTextAlignment.CENTER -> TextAlign.Center
                          EditorTextAlignment.RIGHT -> TextAlign.End
                        },
                      modifier = Modifier.fillMaxWidth(),
                    )

                    if (isSelected) {
                      Box(
                        contentAlignment = Alignment.Center,
                        modifier =
                          Modifier.align(Alignment.BottomEnd)
                            .offset(x = 12.dp, y = 12.dp)
                            .size(28.dp)
                            .testTag("edit_text_resize_br")
                            .pointerInput(layer.id) {
                              detectDragGestures(
                                onDragStart = { latestOnBeginDrag() },
                                onDrag = { change, dragAmount ->
                                  change.consume()
                                  val cur = latestTextLayer
                                  val nextW = (cur.widthFraction + (dragAmount.x * 1.4f) / latestPageW).coerceIn(0.14f, 0.94f)
                                  val nextSize =
                                    if (abs(dragAmount.y) > 0.5f) {
                                      (cur.fontSizeSp + (dragAmount.y / latestPageH) * 90f).coerceIn(8f, 64f)
                                    } else {
                                      cur.fontSizeSp
                                    }
                                  latestOnDragMove(cur.copy(widthFraction = nextW, fontSizeSp = nextSize))
                                },
                                onDragEnd = { latestOnEndDrag() },
                                onDragCancel = { latestOnEndDrag() },
                              )
                            },
                      ) {
                        Box(
                          modifier =
                            Modifier.size(12.dp)
                              .clip(CircleShape)
                              .background(MaterialTheme.colorScheme.surface)
                              .border(2.dp, LogoCrimson, CircleShape)
                        )
                      }
                    }
                  }
                }
              }

              is PdfEditLayer.ImageLayer -> {
                val bmp =
                  remember(layer.cachedImagePath) {
                    BitmapFactory.decodeFile(layer.cachedImagePath)
                  }
                if (bmp != null) {
                  val latestImageLayer by rememberUpdatedState(layer)
                  val latestPageW by rememberUpdatedState(pageWpx)
                  val latestPageH by rememberUpdatedState(pageHpx)
                  val wPx = layer.widthFraction * pageWpx
                  val hPx = wPx / layer.aspectRatio.coerceIn(0.25f, 4f)
                  val wDp = with(LocalDensity.current) { wPx.toDp() }
                  val hDp = with(LocalDensity.current) { hPx.toDp() }
                  val leftPx = (layer.normCenterX * pageWpx - wPx * 0.5f).roundToInt()
                  val topPx = (layer.normCenterY * pageHpx - hPx * 0.5f).roundToInt()
                  Box(
                    modifier =
                      Modifier.offset { IntOffset(leftPx, topPx) }
                        .size(width = wDp.coerceAtLeast(36.dp), height = hDp.coerceAtLeast(36.dp))
                        .graphicsLayer {
                          alpha = layer.opacity
                          rotationZ = layer.rotationDegrees
                        }
                        .then(
                          if (isSelected) Modifier.border(2.dp, LogoCrimson, RoundedCornerShape(4.dp))
                          else Modifier
                        )
                        .pointerInput(layer.id) {
                          detectTapGestures(onTap = { latestOnSelectLayer(layer.id) })
                        }
                        .pointerInput(layer.id) {
                          detectDragGestures(
                            onDragStart = {
                              latestOnSelectLayer(layer.id)
                              latestOnBeginDrag()
                            },
                            onDrag = { change, dragAmount ->
                              change.consume()
                              val cur = latestImageLayer
                              val nextCx = (cur.normCenterX + dragAmount.x / latestPageW).coerceIn(0.06f, 0.94f)
                              val nextCy = (cur.normCenterY + dragAmount.y / latestPageH).coerceIn(0.05f, 0.95f)
                              latestOnDragMove(cur.copy(normCenterX = nextCx, normCenterY = nextCy))
                            },
                            onDragEnd = { latestOnEndDrag() },
                            onDragCancel = { latestOnEndDrag() },
                          )
                        }
                  ) {
                    Image(
                      bitmap = bmp.asImageBitmap(),
                      contentDescription = "Added image layer",
                      contentScale = ContentScale.Fit,
                      filterQuality = FilterQuality.High,
                      modifier = Modifier.fillMaxSize(),
                    )
                  }
                }
              }

              is PdfEditLayer.SignatureLayer -> {
                val styledBmp =
                  remember(
                    layer.cachedSignaturePath,
                    layer.inkColorArgb,
                    layer.autoContrast,
                    layer.backgroundLuminance,
                    layer.opacity,
                  ) {
                    val raw = BitmapFactory.decodeFile(layer.cachedSignaturePath)
                    raw?.let {
                      AiSignatureEngine.renderStyledSignatureBitmap(
                        originalSignature = it,
                        inkColorInt = layer.inkColorArgb,
                        autoContrast = layer.autoContrast,
                        backgroundLuminance = layer.backgroundLuminance,
                        opacity = layer.opacity,
                        rotationDegrees = 0f,
                      )
                    }
                  }
                if (styledBmp != null) {
                  val latestSigLayer by rememberUpdatedState(layer)
                  InteractiveSignatureOverlay(
                    signatureId = layer.id,
                    styledBitmap = styledBmp,
                    normCenterX = layer.normCenterX,
                    normCenterY = layer.normCenterY,
                    widthFraction = layer.widthFraction,
                    rotationDegrees = layer.rotationDegrees,
                    pageWidthPx = pageWpx,
                    pageHeightPx = pageHpx,
                    isSelected = isSelected,
                    isConfirmed = layer.isConfirmed,
                    testTagPrefix = "edit_sig",
                    onSelect = { latestOnSelectLayer(layer.id) },
                    onTouchActiveChange = { active -> isTouchingSignatureOverlay = active },
                    onBeginGesture = { latestOnBeginDrag() },
                    onTransformChange = { nextCx, nextCy, nextWf, nextRot ->
                      val cur = latestSigLayer
                      latestOnDragMove(
                        cur.copy(
                          normCenterX = nextCx,
                          normCenterY = nextCy,
                          widthFraction = nextWf,
                          rotationDegrees = nextRot,
                        )
                      )
                    },
                    onEndGesture = { latestOnEndDrag() },
                  )
                }
              }

              is PdfEditLayer.MarkupLayer -> {
                val leftPx = (min(layer.normLeft, layer.normRight) * pageWpx).roundToInt()
                val topPx = (min(layer.normTop, layer.normBottom) * pageHpx).roundToInt()
                val wDp = with(LocalDensity.current) { (abs(layer.normRight - layer.normLeft) * pageWpx).toDp() }
                val hDp = with(LocalDensity.current) { (abs(layer.normBottom - layer.normTop) * pageHpx).toDp() }
                Box(
                  modifier =
                    Modifier.offset { IntOffset(leftPx, topPx) }
                      .size(width = wDp.coerceAtLeast(24.dp), height = hDp.coerceAtLeast(18.dp))
                      .clickable { latestOnSelectLayer(layer.id) }
                )
              }

              is PdfEditLayer.ShapeLayer -> {
                val latestShapeLayer by rememberUpdatedState(layer)
                val latestPageW by rememberUpdatedState(pageWpx)
                val latestPageH by rememberUpdatedState(pageHpx)
                val leftPx = (min(layer.startNormX, layer.endNormX) * pageWpx).roundToInt()
                val topPx = (min(layer.startNormY, layer.endNormY) * pageHpx).roundToInt()
                val wDp = with(LocalDensity.current) { (abs(layer.endNormX - layer.startNormX) * pageWpx).toDp() }
                val hDp = with(LocalDensity.current) { (abs(layer.endNormY - layer.startNormY) * pageHpx).toDp() }
                Box(
                  modifier =
                    Modifier.offset { IntOffset(leftPx, topPx) }
                      .size(width = wDp.coerceAtLeast(28.dp), height = hDp.coerceAtLeast(24.dp))
                      .pointerInput(layer.id) {
                        detectTapGestures(onTap = { latestOnSelectLayer(layer.id) })
                      }
                      .pointerInput(layer.id) {
                        detectDragGestures(
                          onDragStart = {
                            latestOnSelectLayer(layer.id)
                            latestOnBeginDrag()
                          },
                          onDrag = { change, dragAmount ->
                            change.consume()
                            val cur = latestShapeLayer
                            val dx = dragAmount.x / latestPageW
                            val dy = dragAmount.y / latestPageH
                            latestOnDragMove(
                              cur.copy(
                                startNormX = (cur.startNormX + dx).coerceIn(0.02f, 0.98f),
                                startNormY = (cur.startNormY + dy).coerceIn(0.02f, 0.98f),
                                endNormX = (cur.endNormX + dx).coerceIn(0.02f, 0.98f),
                                endNormY = (cur.endNormY + dy).coerceIn(0.02f, 0.98f),
                              )
                            )
                          },
                          onDragEnd = { latestOnEndDrag() },
                          onDragCancel = { latestOnEndDrag() },
                        )
                      }
                )
              }

              is PdfEditLayer.RedactionLayer -> {
                val latestRedactLayer by rememberUpdatedState(layer)
                val latestPageW by rememberUpdatedState(pageWpx)
                val latestPageH by rememberUpdatedState(pageHpx)
                val leftPx = (min(layer.normLeft, layer.normRight) * pageWpx).roundToInt()
                val topPx = (min(layer.normTop, layer.normBottom) * pageHpx).roundToInt()
                val wDp = with(LocalDensity.current) { (abs(layer.normRight - layer.normLeft) * pageWpx).toDp() }
                val hDp = with(LocalDensity.current) { (abs(layer.normBottom - layer.normTop) * pageHpx).toDp() }
                Box(
                  modifier =
                    Modifier.offset { IntOffset(leftPx, topPx) }
                      .size(width = wDp.coerceAtLeast(28.dp), height = hDp.coerceAtLeast(20.dp))
                      .pointerInput(layer.id) {
                        detectTapGestures(onTap = { latestOnSelectLayer(layer.id) })
                      }
                      .pointerInput(layer.id) {
                        detectDragGestures(
                          onDragStart = {
                            latestOnSelectLayer(layer.id)
                            latestOnBeginDrag()
                          },
                          onDrag = { change, dragAmount ->
                            change.consume()
                            val cur = latestRedactLayer
                            val dx = dragAmount.x / latestPageW
                            val dy = dragAmount.y / latestPageH
                            latestOnDragMove(
                              cur.copy(
                                normLeft = (cur.normLeft + dx).coerceIn(0.01f, 0.99f),
                                normTop = (cur.normTop + dy).coerceIn(0.01f, 0.99f),
                                normRight = (cur.normRight + dx).coerceIn(0.01f, 0.99f),
                                normBottom = (cur.normBottom + dy).coerceIn(0.01f, 0.99f),
                              )
                            )
                          },
                          onDragEnd = { latestOnEndDrag() },
                          onDragCancel = { latestOnEndDrag() },
                        )
                      }
                )
              }

              is PdfEditLayer.DoodleLayer -> Unit
            }
          }

          // Anchored live inline text editor directly on the PDF page surface
          inlineEditSession?.let { activeInline ->
            val focusRequester = remember(activeInline.sessionId) { FocusRequester() }
            LaunchedEffect(activeInline.sessionId) {
              runCatching { focusRequester.requestFocus() }
            }
            val inlineDensity = LocalDensity.current
            when (activeInline) {
              is InlineTextEditSession.ExistingSpan -> {
                val op = activeInline.draftOp
                val xPx = (op.normLeft * pageWpx).roundToInt()
                val yPx = (op.normTop * pageHpx).roundToInt()
                val spanWDp = with(inlineDensity) { ((op.normRight - op.normLeft) * pageWpx).toDp() }
                val maxAllowWDp = with(inlineDensity) { ((1f - op.normLeft) * pageWpx).toDp() }
                val hDp = with(inlineDensity) { ((op.normBottom - op.normTop) * pageHpx).toDp() }
                val exactFontSp = with(inlineDensity) { (op.fontSizeSp * pxPerPt).coerceAtLeast(6f).toSp() }

                Box(
                  modifier =
                    Modifier.offset { IntOffset(xPx, yPx) }
                      .widthIn(min = spanWDp.coerceAtLeast(36.dp), max = maxAllowWDp.coerceAtLeast(spanWDp))
                      .heightIn(min = hDp.coerceAtLeast(20.dp))
                      .background(Color(op.fallbackCoverColorArgb))
                      .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(3.dp),
                      )
                      .padding(horizontal = 2.dp, vertical = 1.dp),
                  contentAlignment = Alignment.CenterStart,
                ) {
                  BasicTextField(
                    value = op.newText,
                    onValueChange = { next ->
                      onInlineDraftOpChange { cur -> cur.copy(newText = next) }
                    },
                    textStyle =
                      TextStyle(
                        color = Color(op.colorArgb),
                        fontFamily = resolveComposeFontFamily(op.fontFamily, context, op.importedFontId),
                        fontSize = exactFontSp,
                        fontWeight = if (op.isBold) FontWeight.Bold else FontWeight.Normal,
                        fontStyle = if (op.isItalic) FontStyle.Italic else FontStyle.Normal,
                        textDecoration = if (op.isUnderline) TextDecoration.Underline else TextDecoration.None,
                        lineHeight = exactFontSp * op.lineSpacingMultiplier.coerceIn(0.9f, 2f),
                        textAlign =
                          when (op.alignment) {
                            EditorTextAlignment.LEFT -> TextAlign.Start
                            EditorTextAlignment.CENTER -> TextAlign.Center
                            EditorTextAlignment.RIGHT -> TextAlign.End
                          },
                      ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier =
                      Modifier.fillMaxWidth()
                        .focusRequester(focusRequester)
                        .testTag("inline_pdf_text_input"),
                  )
                }
              }

              is InlineTextEditSession.NewText,
              is InlineTextEditSession.ExistingTextLayer -> {
                val draft =
                  when (activeInline) {
                    is InlineTextEditSession.NewText -> activeInline.draftLayer
                    is InlineTextEditSession.ExistingTextLayer -> activeInline.draftLayer
                    else -> null
                  }
                if (draft != null) {
                  val widthDp = with(inlineDensity) { (draft.widthFraction * pageWpx).toDp() }
                  val centerXpx = draft.normCenterX * pageWpx
                  val centerYpx = draft.normCenterY * pageHpx
                  var measuredHpx by remember(activeInline.sessionId) { mutableIntStateOf(0) }
                  val estHpx = if (measuredHpx > 0) measuredHpx.toFloat() else (draft.heightFractionHint * pageHpx)
                  val boxLeftPx = (centerXpx - (draft.widthFraction * pageWpx) * 0.5f).roundToInt()
                  val boxTopPx = (centerYpx - estHpx * 0.5f).roundToInt()
                  val scaledFontSp = with(inlineDensity) { (draft.fontSizeSp * pxPerPt).coerceAtLeast(6f).toSp() }
                  val bgColor =
                    when {
                      draft.isBoxed && draft.boxFillColorArgb != null -> Color(draft.boxFillColorArgb)
                      draft.isReplacementMask && draft.coverColorArgb != null -> Color(draft.coverColorArgb)
                      else -> Color.Transparent
                    }

                  Box(
                    modifier =
                      Modifier.offset { IntOffset(boxLeftPx, boxTopPx) }
                        .width(widthDp.coerceAtLeast(68.dp))
                        .onSizeChanged { measuredHpx = it.height }
                        .background(bgColor, RoundedCornerShape(4.dp))
                        .border(
                          width = 1.2.dp,
                          color =
                            if (draft.isBoxed && draft.boxBorderColorArgb != null) Color(draft.boxBorderColorArgb)
                            else MaterialTheme.colorScheme.primary.copy(alpha = 0.78f),
                          shape = RoundedCornerShape(4.dp),
                        )
                        .padding(horizontal = if (draft.isBoxed) 6.dp else 3.dp, vertical = 3.dp),
                  ) {
                    if (draft.text.isEmpty()) {
                      Text(
                        text = "Type text…",
                        color = Color(draft.colorArgb).copy(alpha = 0.42f),
                        fontFamily = resolveComposeFontFamily(draft.fontFamily, context, draft.importedFontId),
                        fontSize = scaledFontSp,
                        fontStyle = if (draft.isItalic) FontStyle.Italic else FontStyle.Normal,
                        modifier = Modifier.fillMaxWidth(),
                      )
                    }
                    BasicTextField(
                      value = draft.text,
                      onValueChange = { next ->
                        onInlineDraftLayerChange { cur -> cur.copy(text = next) }
                      },
                      textStyle =
                        TextStyle(
                          color = Color(draft.colorArgb),
                          fontFamily = resolveComposeFontFamily(draft.fontFamily, context, draft.importedFontId),
                          fontSize = scaledFontSp,
                          fontWeight = if (draft.isBold) FontWeight.Bold else FontWeight.Normal,
                          fontStyle = if (draft.isItalic) FontStyle.Italic else FontStyle.Normal,
                          textDecoration = if (draft.isUnderline) TextDecoration.Underline else TextDecoration.None,
                          letterSpacing = draft.letterSpacingEm.em,
                          lineHeight = scaledFontSp * draft.lineHeightMultiplier,
                          textAlign =
                            when (draft.alignment) {
                              EditorTextAlignment.LEFT -> TextAlign.Start
                              EditorTextAlignment.CENTER -> TextAlign.Center
                              EditorTextAlignment.RIGHT -> TextAlign.End
                            },
                        ),
                      cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                      modifier =
                        Modifier.fillMaxWidth()
                          .focusRequester(focusRequester)
                          .testTag("inline_pdf_text_input"),
                    )
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}
