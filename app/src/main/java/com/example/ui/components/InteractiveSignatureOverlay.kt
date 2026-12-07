package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private enum class ResizeCorner(val signX: Float, val signY: Float, val tagSuffix: String) {
  TOP_LEFT(-1f, -1f, "tl"),
  TOP_RIGHT(1f, -1f, "tr"),
  BOTTOM_LEFT(-1f, 1f, "bl"),
  BOTTOM_RIGHT(1f, 1f, "br"),
}

/**
 * Interactive overlay for placing, dragging, corner-resizing, and rotating a signature
 * smoothly across a PDF page while preserving exact normalized page coordinates.
 * Remains freely editable until confirmed; once confirmed, accidental drags are locked.
 */
@Composable
fun InteractiveSignatureOverlay(
  signatureId: String,
  styledBitmap: Bitmap,
  normCenterX: Float,
  normCenterY: Float,
  widthFraction: Float,
  rotationDegrees: Float,
  pageWidthPx: Float,
  pageHeightPx: Float,
  isSelected: Boolean,
  isConfirmed: Boolean,
  testTagPrefix: String = "sig",
  onSelect: () -> Unit,
  onTouchActiveChange: (Boolean) -> Unit = {},
  onBeginGesture: () -> Unit = {},
  onTransformChange: (
    nextCenterX: Float,
    nextCenterY: Float,
    nextWidthFraction: Float,
    nextRotationDegrees: Float,
  ) -> Unit,
  onEndGesture: () -> Unit = {},
) {
  val density = LocalDensity.current
  val safePageW = pageWidthPx.coerceAtLeast(1f)
  val safePageH = pageHeightPx.coerceAtLeast(1f)
  val sigAspect = (styledBitmap.width.toFloat() / styledBitmap.height.coerceAtLeast(1)).coerceIn(0.4f, 6f)

  val wPx = (widthFraction * safePageW).coerceIn(48f, safePageW * 0.85f)
  val hPx = (wPx / sigAspect).coerceAtLeast(24f)
  val wDp = with(density) { wPx.toDp() }
  val hDp = with(density) { hPx.toDp() }

  val handleTouchSize = 40.dp
  val handleTouchPx = with(density) { handleTouchSize.toPx() }
  val rotStemDp = 28.dp
  val rotStemPx = with(density) { rotStemDp.toPx() }

  val canEditOverlay = !isConfirmed
  val showHandles = isSelected && canEditOverlay
  val extraTopPx = if (showHandles) (rotStemPx + handleTouchPx * 0.5f) else 0f
  val extraSidePx = if (showHandles) (handleTouchPx * 0.5f) else 0f
  val extraBottomPx = if (showHandles) (handleTouchPx * 0.5f) else 0f

  val containerLeftPx = (normCenterX * safePageW - wPx * 0.5f - extraSidePx).roundToInt()
  val containerTopPx = (normCenterY * safePageH - hPx * 0.5f - extraTopPx).roundToInt()
  val containerWdp = with(density) { (wPx + extraSidePx * 2f).toDp() }
  val containerHdp = with(density) { (hPx + extraTopPx + extraBottomPx).toDp() }

  val latestCx by rememberUpdatedState(normCenterX)
  val latestCy by rememberUpdatedState(normCenterY)
  val latestWf by rememberUpdatedState(widthFraction)
  val latestRot by rememberUpdatedState(rotationDegrees)
  val latestPageW by rememberUpdatedState(safePageW)
  val latestPageH by rememberUpdatedState(safePageH)
  val latestAspect by rememberUpdatedState(sigAspect)
  val latestConfirmed by rememberUpdatedState(isConfirmed)
  val latestOnTransform by rememberUpdatedState(onTransformChange)
  val latestOnSelect by rememberUpdatedState(onSelect)
  val latestOnTouchActive by rememberUpdatedState(onTouchActiveChange)
  val latestOnBegin by rememberUpdatedState(onBeginGesture)
  val latestOnEnd by rememberUpdatedState(onEndGesture)

  val boundaryColor = MaterialTheme.colorScheme.primary

  Box(
    modifier =
      Modifier.offset { IntOffset(containerLeftPx, containerTopPx) }
        .size(width = containerWdp, height = containerHdp)
        .graphicsLayer {
          // Pivot around the center of the signature body (not the extra top rotation handle stem)
          val totalH = (hPx + extraTopPx + extraBottomPx).coerceAtLeast(1f)
          val sigCenterYInContainer = extraTopPx + hPx * 0.5f
          transformOrigin =
            TransformOrigin(
              pivotFractionX = 0.5f,
              pivotFractionY = (sigCenterYInContainer / totalH).coerceIn(0.1f, 0.9f),
            )
          rotationZ = rotationDegrees
        }
        .then(
          if (canEditOverlay) {
            // Suppress parent verticalScroll / canvas pan on touch down before touchSlop is crossed
            Modifier.pointerInput(signatureId, isConfirmed) {
              awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                latestOnTouchActive(true)
                try {
                  do {
                    val ev = awaitPointerEvent(PointerEventPass.Initial)
                  } while (ev.changes.any { it.pressed })
                } finally {
                  latestOnTouchActive(false)
                }
              }
            }
          } else {
            Modifier
          }
        )
        .testTag("${testTagPrefix}_overlay_$signatureId"),
  ) {
    // Main Signature Body + Selection Boundary + Free Drag (locked once confirmed)
    Box(
      modifier =
        Modifier.offset { IntOffset(extraSidePx.roundToInt(), extraTopPx.roundToInt()) }
          .size(width = wDp.coerceAtLeast(48.dp), height = hDp.coerceAtLeast(24.dp))
          .pointerInput(signatureId) {
            detectTapGestures(onTap = { latestOnSelect() })
          }
          .then(
            if (canEditOverlay) {
              Modifier.pointerInput(signatureId) {
                detectDragGestures(
                  onDragStart = {
                    if (latestConfirmed) return@detectDragGestures
                    latestOnSelect()
                    latestOnBegin()
                  },
                  onDrag = { change, dragAmount ->
                    if (latestConfirmed) return@detectDragGestures
                    change.consume()
                    val rad = Math.toRadians(latestRot.toDouble())
                    val cosR = cos(rad).toFloat()
                    val sinR = sin(rad).toFloat()
                    val pageDx = dragAmount.x * cosR - dragAmount.y * sinR
                    val pageDy = dragAmount.x * sinR + dragAmount.y * cosR
                    val nextCx = (latestCx + pageDx / latestPageW).coerceIn(0.04f, 0.96f)
                    val nextCy = (latestCy + pageDy / latestPageH).coerceIn(0.04f, 0.96f)
                    latestOnTransform(nextCx, nextCy, latestWf, latestRot)
                  },
                  onDragEnd = { latestOnEnd() },
                  onDragCancel = { latestOnEnd() },
                )
              }
            } else {
              Modifier
            }
          )
          .testTag("${testTagPrefix}_body"),
    ) {
      Image(
        bitmap = styledBitmap.asImageBitmap(),
        contentDescription = "Signature placement",
        contentScale = ContentScale.Fit,
        filterQuality = FilterQuality.High,
        modifier = Modifier.fillMaxSize().padding(3.dp),
      )

      if (isSelected) {
        Box(
          modifier =
            Modifier.fillMaxSize()
              .background(boundaryColor.copy(alpha = 0.05f), RoundedCornerShape(4.dp))
              .border(2.dp, boundaryColor, RoundedCornerShape(4.dp))
        )
      } else if (!isConfirmed) {
        Canvas(modifier = Modifier.fillMaxSize()) {
          drawRoundRect(
            color = boundaryColor.copy(alpha = 0.8f),
            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
            style =
              Stroke(
                width = 1.6.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f)),
              ),
          )
        }
      }
    }

    if (showHandles) {
      // Top Rotation Stem + Handle
      val rotCenterX = extraSidePx + wPx * 0.5f
      Canvas(
        modifier =
          Modifier.offset {
            IntOffset((rotCenterX - 2f).roundToInt(), (extraTopPx - rotStemPx).roundToInt())
          }.size(width = 4.dp, height = rotStemDp)
      ) {
        drawLine(
          color = boundaryColor,
          start = Offset(size.width * 0.5f, 0f),
          end = Offset(size.width * 0.5f, size.height),
          strokeWidth = 1.8.dp.toPx(),
        )
      }

      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.offset {
            IntOffset(
              (rotCenterX - handleTouchPx * 0.5f).roundToInt(),
              (extraTopPx - rotStemPx - handleTouchPx * 0.5f).roundToInt(),
            )
          }
            .size(handleTouchSize)
            .pointerInput(signatureId) {
              var prevAngleDeg: Float? = null
              var handlePageX = 0f
              var handlePageY = 0f
              detectDragGestures(
                onDragStart = {
                  if (latestConfirmed) return@detectDragGestures
                  latestOnSelect()
                  latestOnBegin()
                  val curHPx = (latestWf * latestPageW / latestAspect).coerceAtLeast(24f)
                  val radius = curHPx * 0.5f + rotStemPx
                  // Initialize handle vector in true page-space rotated by current signature angle
                  val startRad = Math.toRadians((-90f + latestRot).toDouble())
                  handlePageX = (radius * cos(startRad)).toFloat()
                  handlePageY = (radius * sin(startRad)).toFloat()
                  prevAngleDeg =
                    Math.toDegrees(atan2(handlePageY.toDouble(), handlePageX.toDouble())).toFloat()
                },
                onDrag = { change, dragAmount ->
                  if (latestConfirmed) return@detectDragGestures
                  change.consume()
                  val rad = Math.toRadians(latestRot.toDouble())
                  val cosR = cos(rad).toFloat()
                  val sinR = sin(rad).toFloat()
                  val pageDx = dragAmount.x * cosR - dragAmount.y * sinR
                  val pageDy = dragAmount.x * sinR + dragAmount.y * cosR
                  handlePageX += pageDx
                  handlePageY += pageDy
                  val curAngle =
                    Math.toDegrees(atan2(handlePageY.toDouble(), handlePageX.toDouble())).toFloat()
                  val prev = prevAngleDeg
                  if (prev != null) {
                    var delta = curAngle - prev
                    while (delta > 180f) delta -= 360f
                    while (delta < -180f) delta += 360f
                    var nextRot = (latestRot + delta).coerceIn(-180f, 180f)
                    if (abs(nextRot) < 2.2f && abs(delta) < 3.5f) {
                      nextRot = 0f
                    }
                    latestOnTransform(latestCx, latestCy, latestWf, nextRot)
                  }
                  prevAngleDeg = curAngle
                },
                onDragEnd = {
                  prevAngleDeg = null
                  latestOnEnd()
                },
                onDragCancel = {
                  prevAngleDeg = null
                  latestOnEnd()
                },
              )
            }
            .testTag("${testTagPrefix}_rotate_handle"),
      ) {
        Surface(
          shape = CircleShape,
          color = Color.White,
          border = BorderStroke(2.dp, boundaryColor),
          shadowElevation = 2.dp,
          modifier = Modifier.size(22.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Rounded.RotateRight,
              contentDescription = "Rotate signature",
              tint = boundaryColor,
              modifier = Modifier.size(14.dp),
            )
          }
        }
      }

      // 4 Corner Resize Handles (Opposite corner remains anchored during drag)
      ResizeCorner.entries.forEach { corner ->
        val cornerX = extraSidePx + (if (corner.signX < 0f) 0f else wPx)
        val cornerY = extraTopPx + (if (corner.signY < 0f) 0f else hPx)
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.offset {
              IntOffset(
                (cornerX - handleTouchPx * 0.5f).roundToInt(),
                (cornerY - handleTouchPx * 0.5f).roundToInt(),
              )
            }
              .size(handleTouchSize)
              .pointerInput(signatureId, corner) {
                detectDragGestures(
                  onDragStart = {
                    if (latestConfirmed) return@detectDragGestures
                    latestOnSelect()
                    latestOnBegin()
                  },
                  onDrag = { change, dragAmount ->
                    if (latestConfirmed) return@detectDragGestures
                    change.consume()
                    val curWPx = (latestWf * latestPageW).coerceAtLeast(1f)
                    val curHPx = (curWPx / latestAspect).coerceAtLeast(1f)
                    val diagSq = (curWPx * curWPx + curHPx * curHPx).coerceAtLeast(1f)
                    val proj =
                      (corner.signX * dragAmount.x * curWPx + corner.signY * dragAmount.y * curHPx) /
                        diagSq
                    val dwPx = proj * curWPx
                    val nextWPx = (curWPx + dwPx).coerceIn(latestPageW * 0.10f, latestPageW * 0.78f)
                    val actualDw = nextWPx - curWPx
                    val actualDh = actualDw / latestAspect
                    val nextWf = (nextWPx / latestPageW).coerceIn(0.10f, 0.78f)

                    // Shift center by half the size change along the dragged corner so opposite corner stays anchored
                    val localShiftX = corner.signX * actualDw * 0.5f
                    val localShiftY = corner.signY * actualDh * 0.5f
                    val rad = Math.toRadians(latestRot.toDouble())
                    val cosR = cos(rad).toFloat()
                    val sinR = sin(rad).toFloat()
                    val pageShiftX = localShiftX * cosR - localShiftY * sinR
                    val pageShiftY = localShiftX * sinR + localShiftY * cosR

                    val nextCx = (latestCx + pageShiftX / latestPageW).coerceIn(0.04f, 0.96f)
                    val nextCy = (latestCy + pageShiftY / latestPageH).coerceIn(0.04f, 0.96f)
                    latestOnTransform(nextCx, nextCy, nextWf, latestRot)
                  },
                  onDragEnd = { latestOnEnd() },
                  onDragCancel = { latestOnEnd() },
                )
              }
              .testTag("${testTagPrefix}_resize_${corner.tagSuffix}"),
        ) {
          Surface(
            shape = CircleShape,
            color = Color.White,
            border = BorderStroke(2.2.dp, boundaryColor),
            shadowElevation = 2.dp,
            modifier = Modifier.size(16.dp),
          ) {}
        }
      }
    }
  }
}
