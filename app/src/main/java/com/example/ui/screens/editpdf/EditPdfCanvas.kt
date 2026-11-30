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
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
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
import com.example.pdf.PdfTextSpanElement
import com.example.pdf.TextMarkupType
import com.example.pdf.resolveComposeFontFamily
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
  selectedTool: EditorToolMode,
  selectedLayerId: String?,
  showTextSpansOverlay: Boolean,
  zoomScale: Float,
  panOffset: Offset,
  displayZoomScale: Float = zoomScale,
  displayPanOffset: Offset = panOffset,
  activeDrawColor: Color,
  activeDrawWidthPt: Float,
  activeMarkupType: TextMarkupType,
  activeMarkupColor: Color,
  activeShapeType: PdfShapeType,
  activeShapeColor: Color,
  activeRedactColor: Color,
  onZoomPanChange: (Float, Offset, Boolean) -> Unit,
  onSelectLayer: (String?) -> Unit,
  onBeginDragLayer: () -> Unit,
  onDragLayerMove: (PdfEditLayer) -> Unit,
  onEndDragLayer: () -> Unit,
  onDoubleTapTextLayer: (PdfEditLayer.TextLayer) -> Unit,
  onTapExtractedSpan: (PdfTextSpanElement) -> Unit,
  onTapToAddTextAt: (Float, Float) -> Unit,
  onCommitDoodle: (List<DoodleStrokeData>) -> Unit,
  onCommitDragMarkup: (Float, Float, Float, Float) -> Unit,
  onCommitDragShape: (Float, Float, Float, Float) -> Unit,
  onCommitDragRedact: (Float, Float, Float, Float) -> Unit,
  modifier: Modifier = Modifier,
) {
  val reducedMotion = rememberPrefersReducedMotion()
  val activeDrawPoints = remember { mutableStateListOf<Pair<Float, Float>>() }
  var dragBoxStart by remember { mutableStateOf<Pair<Float, Float>?>(null) }
  var dragBoxEnd by remember { mutableStateOf<Pair<Float, Float>?>(null) }

  Box(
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
      return@Box
    }

    val aspect = pageBitmap.width.toFloat() / pageBitmap.height.coerceAtLeast(1)
    val isDragCreateTool =
      selectedTool == EditorToolMode.DRAW ||
        selectedTool == EditorToolMode.MARKUP ||
        selectedTool == EditorToolMode.SHAPE ||
        selectedTool == EditorToolMode.REDACT

    Box(
      modifier =
        Modifier.fillMaxSize()
          .then(
            if (!isDragCreateTool) {
              Modifier.pointerInput(pageSpec.id, zoomScale) {
                detectTransformGestures { _, pan, zoom, _ ->
                  val newScale = (zoomScale * zoom).coerceIn(1f, 4f)
                  val nextPan =
                    if (newScale > 1.01f) {
                      val maxX = (size.width * (newScale - 1f)) / 2f
                      val maxY = (size.height * (newScale - 1f)) / 2f
                      Offset(
                        (panOffset.x + pan.x).coerceIn(-maxX, maxX),
                        (panOffset.y + pan.y).coerceIn(-maxY, maxY),
                      )
                    } else {
                      Offset.Zero
                    }
                  onZoomPanChange(newScale, nextPan, true)
                }
              }.pointerInput(pageSpec.id) {
                detectTapGestures(
                  onDoubleTap = {
                    if (zoomScale > 1.05f) {
                      onZoomPanChange(1f, Offset.Zero, false)
                    } else {
                      onZoomPanChange(2f, Offset.Zero, false)
                    }
                  },
                  onTap = { onSelectLayer(null) },
                )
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
          Modifier.padding(8.dp)
            .graphicsLayer {
              scaleX = displayZoomScale
              scaleY = displayZoomScale
              translationX = displayPanOffset.x
              translationY = displayPanOffset.y
            },
      ) {
        BoxWithConstraints(
          modifier =
            Modifier.fillMaxWidth()
              .aspectRatio(aspect)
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
              modifier = Modifier.fillMaxSize(),
            )
          }

          // Genuine PDFTextStripper extracted text span inspector overlays
          if (showTextSpansOverlay || selectedTool == EditorToolMode.REPLACE_TEXT) {
            Canvas(modifier = Modifier.fillMaxSize()) {
              extractedSpans.forEach { span ->
                val l = span.normLeft * size.width
                val t = span.normTop * size.height
                val w = ((span.normRight - span.normLeft) * size.width).coerceAtLeast(12f)
                val h = ((span.normBottom - span.normTop) * size.height).coerceAtLeast(10f)
                drawRect(
                  color = Color(0xFF2563EB).copy(alpha = 0.08f),
                  topLeft = Offset(l, t),
                  size = Size(w, h),
                )
                drawRect(
                  color = Color(0xFF2563EB).copy(alpha = 0.65f),
                  topLeft = Offset(l, t),
                  size = Size(w, h),
                  style =
                    Stroke(
                      width = 1.dp.toPx(),
                      pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f)),
                    ),
                )
              }
            }
            extractedSpans.forEach { span ->
              val xPx = (span.normLeft * pageWpx).roundToInt()
              val yPx = (span.normTop * pageHpx).roundToInt()
              val wDp = with(LocalDensity.current) { ((span.normRight - span.normLeft) * pageWpx).toDp() }
              val hDp = with(LocalDensity.current) { ((span.normBottom - span.normTop) * pageHpx).toDp() }
              Box(
                modifier =
                  Modifier.offset { IntOffset(xPx, yPx) }
                    .size(width = wDp.coerceAtLeast(24.dp), height = hDp.coerceAtLeast(18.dp))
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
                      drawLine(c, Offset(l, b), Offset(r, b), strokeWidth = 2.4.dp.toPx())
                    TextMarkupType.STRIKETHROUGH -> {
                      val midY = (t + b) * 0.5f
                      drawLine(c, Offset(l, midY), Offset(r, midY), strokeWidth = 2.4.dp.toPx())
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
                  drawRect(
                    color = activeMarkupColor.copy(alpha = 0.35f),
                    topLeft = Offset(minX, minY),
                    size = Size(w, h),
                  )
                EditorToolMode.SHAPE ->
                  when (activeShapeType) {
                    PdfShapeType.RECTANGLE ->
                      drawRect(activeShapeColor, Offset(minX, minY), Size(w, h), style = Stroke(2.4.dp.toPx()))
                    PdfShapeType.CIRCLE ->
                      drawOval(activeShapeColor, Offset(minX, minY), Size(w, h), style = Stroke(2.4.dp.toPx()))
                    PdfShapeType.LINE,
                    PdfShapeType.ARROW ->
                      drawLine(activeShapeColor, Offset(x1, y1), Offset(x2, y2), strokeWidth = 2.4.dp.toPx())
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
                val widthDp = with(LocalDensity.current) { (layer.widthFraction * pageWpx).toDp() }
                val centerXpx = layer.normCenterX * pageWpx
                val centerYpx = layer.normCenterY * pageHpx
                val boxLeftPx = (centerXpx - (layer.widthFraction * pageWpx) * 0.5f).roundToInt()
                val boxTopPx = (centerYpx - (layer.heightFractionHint * pageHpx) * 0.5f).roundToInt()
                val textScaleRatio = (pageWpx / with(LocalDensity.current) { 420.dp.toPx() }).coerceIn(0.65f, 1.8f)

                Box(
                  modifier =
                    Modifier.offset { IntOffset(boxLeftPx, boxTopPx) }
                      .width(widthDp.coerceAtLeast(48.dp))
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
                            width = 1.8.dp,
                            color = LogoCrimson,
                            shape = RoundedCornerShape(4.dp),
                          )
                        } else {
                          Modifier
                        }
                      )
                      .pointerInput(layer.id, selectedTool) {
                        detectTapGestures(
                          onTap = { onSelectLayer(layer.id) },
                          onDoubleTap = { onDoubleTapTextLayer(layer) },
                        )
                      }
                      .pointerInput(layer.id, pageWpx, pageHpx) {
                        detectDragGestures(
                          onDragStart = {
                            onSelectLayer(layer.id)
                            onBeginDragLayer()
                          },
                          onDrag = { change, dragAmount ->
                            change.consume()
                            val nextCx = (layer.normCenterX + dragAmount.x / pageWpx).coerceIn(0.06f, 0.94f)
                            val nextCy = (layer.normCenterY + dragAmount.y / pageHpx).coerceIn(0.04f, 0.96f)
                            onDragLayerMove(layer.copy(normCenterX = nextCx, normCenterY = nextCy))
                          },
                          onDragEnd = { onEndDragLayer() },
                          onDragCancel = { onEndDragLayer() },
                        )
                      }
                      .padding(if (layer.isBoxed) (layer.paddingDp * 0.75f).dp else 2.dp),
                ) {
                  Text(
                    text = layer.text,
                    color = Color(layer.colorArgb),
                    fontFamily = resolveComposeFontFamily(layer.fontFamily),
                    fontSize = (layer.fontSizeSp * textScaleRatio).coerceIn(8f, 44f).sp,
                    fontWeight = if (layer.isBold) FontWeight.Bold else FontWeight.Normal,
                    fontStyle = if (layer.isItalic) FontStyle.Italic else FontStyle.Normal,
                    letterSpacing = layer.letterSpacingEm.em,
                    lineHeight = (layer.fontSizeSp * textScaleRatio * layer.lineHeightMultiplier).sp,
                    textAlign =
                      when (layer.alignment) {
                        EditorTextAlignment.LEFT -> TextAlign.Start
                        EditorTextAlignment.CENTER -> TextAlign.Center
                        EditorTextAlignment.RIGHT -> TextAlign.End
                      },
                    modifier = Modifier.fillMaxWidth(),
                  )
                }
              }

              is PdfEditLayer.ImageLayer -> {
                val bmp =
                  remember(layer.cachedImagePath) {
                    BitmapFactory.decodeFile(layer.cachedImagePath)
                  }
                if (bmp != null) {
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
                          detectTapGestures(onTap = { onSelectLayer(layer.id) })
                        }
                        .pointerInput(layer.id, pageWpx, pageHpx) {
                          detectDragGestures(
                            onDragStart = {
                              onSelectLayer(layer.id)
                              onBeginDragLayer()
                            },
                            onDrag = { change, dragAmount ->
                              change.consume()
                              val nextCx = (layer.normCenterX + dragAmount.x / pageWpx).coerceIn(0.06f, 0.94f)
                              val nextCy = (layer.normCenterY + dragAmount.y / pageHpx).coerceIn(0.05f, 0.95f)
                              onDragLayerMove(layer.copy(normCenterX = nextCx, normCenterY = nextCy))
                            },
                            onDragEnd = { onEndDragLayer() },
                            onDragCancel = { onEndDragLayer() },
                          )
                        }
                  ) {
                    Image(
                      bitmap = bmp.asImageBitmap(),
                      contentDescription = "Added image layer",
                      contentScale = ContentScale.Fit,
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
                  val wPx = layer.widthFraction * pageWpx
                  val hPx = wPx / layer.aspectRatio.coerceIn(0.5f, 6f)
                  val wDp = with(LocalDensity.current) { wPx.toDp() }
                  val hDp = with(LocalDensity.current) { hPx.toDp() }
                  val leftPx = (layer.normCenterX * pageWpx - wPx * 0.5f).roundToInt()
                  val topPx = (layer.normCenterY * pageHpx - hPx * 0.5f).roundToInt()
                  Box(
                    modifier =
                      Modifier.offset { IntOffset(leftPx, topPx) }
                        .size(width = wDp.coerceAtLeast(48.dp), height = hDp.coerceAtLeast(24.dp))
                        .graphicsLayer { rotationZ = layer.rotationDegrees }
                        .then(
                          if (isSelected) Modifier.border(2.dp, LogoCrimson, RoundedCornerShape(4.dp))
                          else Modifier
                        )
                        .pointerInput(layer.id) {
                          detectTapGestures(onTap = { onSelectLayer(layer.id) })
                        }
                        .pointerInput(layer.id, pageWpx, pageHpx) {
                          detectDragGestures(
                            onDragStart = {
                              onSelectLayer(layer.id)
                              onBeginDragLayer()
                            },
                            onDrag = { change, dragAmount ->
                              change.consume()
                              val nextCx = (layer.normCenterX + dragAmount.x / pageWpx).coerceIn(0.06f, 0.94f)
                              val nextCy = (layer.normCenterY + dragAmount.y / pageHpx).coerceIn(0.05f, 0.95f)
                              onDragLayerMove(layer.copy(normCenterX = nextCx, normCenterY = nextCy))
                            },
                            onDragEnd = { onEndDragLayer() },
                            onDragCancel = { onEndDragLayer() },
                          )
                        }
                  ) {
                    Image(
                      bitmap = styledBmp.asImageBitmap(),
                      contentDescription = "Signature layer",
                      contentScale = ContentScale.Fit,
                      modifier = Modifier.fillMaxSize(),
                    )
                  }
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
                      .clickable { onSelectLayer(layer.id) }
                )
              }

              is PdfEditLayer.ShapeLayer -> {
                val leftPx = (min(layer.startNormX, layer.endNormX) * pageWpx).roundToInt()
                val topPx = (min(layer.startNormY, layer.endNormY) * pageHpx).roundToInt()
                val wDp = with(LocalDensity.current) { (abs(layer.endNormX - layer.startNormX) * pageWpx).toDp() }
                val hDp = with(LocalDensity.current) { (abs(layer.endNormY - layer.startNormY) * pageHpx).toDp() }
                Box(
                  modifier =
                    Modifier.offset { IntOffset(leftPx, topPx) }
                      .size(width = wDp.coerceAtLeast(28.dp), height = hDp.coerceAtLeast(24.dp))
                      .pointerInput(layer.id) {
                        detectTapGestures(onTap = { onSelectLayer(layer.id) })
                      }
                      .pointerInput(layer.id, pageWpx, pageHpx) {
                        detectDragGestures(
                          onDragStart = {
                            onSelectLayer(layer.id)
                            onBeginDragLayer()
                          },
                          onDrag = { change, dragAmount ->
                            change.consume()
                            val dx = dragAmount.x / pageWpx
                            val dy = dragAmount.y / pageHpx
                            onDragLayerMove(
                              layer.copy(
                                startNormX = (layer.startNormX + dx).coerceIn(0.02f, 0.98f),
                                startNormY = (layer.startNormY + dy).coerceIn(0.02f, 0.98f),
                                endNormX = (layer.endNormX + dx).coerceIn(0.02f, 0.98f),
                                endNormY = (layer.endNormY + dy).coerceIn(0.02f, 0.98f),
                              )
                            )
                          },
                          onDragEnd = { onEndDragLayer() },
                          onDragCancel = { onEndDragLayer() },
                        )
                      }
                )
              }

              is PdfEditLayer.RedactionLayer -> {
                val leftPx = (min(layer.normLeft, layer.normRight) * pageWpx).roundToInt()
                val topPx = (min(layer.normTop, layer.normBottom) * pageHpx).roundToInt()
                val wDp = with(LocalDensity.current) { (abs(layer.normRight - layer.normLeft) * pageWpx).toDp() }
                val hDp = with(LocalDensity.current) { (abs(layer.normBottom - layer.normTop) * pageHpx).toDp() }
                Box(
                  modifier =
                    Modifier.offset { IntOffset(leftPx, topPx) }
                      .size(width = wDp.coerceAtLeast(28.dp), height = hDp.coerceAtLeast(20.dp))
                      .pointerInput(layer.id) {
                        detectTapGestures(onTap = { onSelectLayer(layer.id) })
                      }
                      .pointerInput(layer.id, pageWpx, pageHpx) {
                        detectDragGestures(
                          onDragStart = {
                            onSelectLayer(layer.id)
                            onBeginDragLayer()
                          },
                          onDrag = { change, dragAmount ->
                            change.consume()
                            val dx = dragAmount.x / pageWpx
                            val dy = dragAmount.y / pageHpx
                            onDragLayerMove(
                              layer.copy(
                                normLeft = (layer.normLeft + dx).coerceIn(0.01f, 0.99f),
                                normTop = (layer.normTop + dy).coerceIn(0.01f, 0.99f),
                                normRight = (layer.normRight + dx).coerceIn(0.01f, 0.99f),
                                normBottom = (layer.normBottom + dy).coerceIn(0.01f, 0.99f),
                              )
                            )
                          },
                          onDragEnd = { onEndDragLayer() },
                          onDragCancel = { onEndDragLayer() },
                        )
                      }
                )
              }

              is PdfEditLayer.DoodleLayer -> Unit
            }
          }
        }
      }
    }
  }
}
