package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.PocketActionButton
import com.example.ui.theme.PocketBounceIconButton
import com.example.ui.theme.PocketMotionSpecs
import com.example.ui.theme.SketchCard
import com.example.ui.theme.pocketPressScale
import com.example.ui.theme.rememberPrefersReducedMotion

@Composable
fun DoodleControlsPanel(
  selectedColor: Color,
  selectedWidthPt: Float,
  canUndo: Boolean,
  canSave: Boolean,
  onSelectColor: (Color) -> Unit,
  onSelectWidthPt: (Float) -> Unit,
  onUndo: () -> Unit,
  onClear: () -> Unit,
  onSave: () -> Unit,
  onCancel: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val strings = LocalAppStrings.current
  val palette =
    remember {
      listOf(
        Color(0xFFD61F26), // Crimson Ink
        Color(0xFF1D4ED8), // Cobalt
        Color(0xFF1C1917), // Charcoal
        Color(0xFF15803D), // Forest Green
        Color(0xFFD97706), // Amber
      )
    }

  SketchCard(
    seed = 72,
    modifier = modifier.fillMaxWidth().testTag("doodle_controls_panel"),
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(10.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Text(
        text = strings.doodleInstructions,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        val reducedMotion = rememberPrefersReducedMotion()
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          palette.forEach { swatch ->
            val selected = swatch == selectedColor
            val swatchInteraction = remember { MutableInteractionSource() }
            val swatchScale by
              animateFloatAsState(
                targetValue = if (selected) 1.12f else 1f,
                animationSpec = PocketMotionSpecs.quickSpring(reducedMotion),
                label = "doodle_swatch_scale",
              )
            val swatchBorder by
              animateColorAsState(
                targetValue =
                  if (selected) MaterialTheme.colorScheme.onSurface
                  else MaterialTheme.colorScheme.outline,
                animationSpec = tween(PocketMotionSpecs.duration(150, reducedMotion)),
                label = "doodle_swatch_border",
              )
            Box(
              modifier =
                Modifier.size(28.dp)
                  .graphicsLayer {
                    scaleX = swatchScale
                    scaleY = swatchScale
                  }
                  .pocketPressScale(swatchInteraction, reducedMotion = reducedMotion)
                  .clip(CircleShape)
                  .background(swatch)
                  .border(
                    width = if (selected) 3.dp else 1.2.dp,
                    color = swatchBorder,
                    shape = CircleShape,
                  )
                  .clickable(interactionSource = swatchInteraction, indication = null) {
                    onSelectColor(swatch)
                  }
            )
          }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          listOf(2.5f to "S", 5f to "M", 9f to "L").forEach { (widthPt, label) ->
            FilterChip(
              selected = selectedWidthPt == widthPt,
              onClick = { onSelectWidthPt(widthPt) },
              label = { Text(label) },
            )
          }
        }
      }
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row {
          PocketBounceIconButton(
            onClick = onUndo,
            enabled = canUndo,
            modifier = Modifier.size(48.dp),
          ) {
            Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = strings.undo)
          }
          PocketBounceIconButton(
            onClick = onClear,
            enabled = canUndo,
            modifier = Modifier.size(48.dp),
          ) {
            Icon(Icons.Rounded.Clear, contentDescription = strings.clear)
          }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          TextButton(onClick = onCancel) { Text(strings.cancel) }
          PocketActionButton(
            enabled = canSave,
            onClick = onSave,
            text = strings.save,
            idleIcon = Icons.Rounded.Check,
            modifier = Modifier.testTag("doodle_save_button"),
          )
        }
      }
    }
  }
}

@Composable
fun SignaturePadDialog(
  onApplySignature: (Bitmap) -> Unit,
  onDismiss: () -> Unit,
  onOpenAiSmartSignature: (() -> Unit)? = null,
) {
  val strings = LocalAppStrings.current
  val strokes = remember { mutableStateListOf<List<Offset>>() }
  val activeStroke = remember { mutableStateListOf<Offset>() }
  var canvasSize by remember { mutableIntStateOf(0) }
  var canvasWidth by remember { mutableFloatStateOf(1f) }
  var canvasHeight by remember { mutableFloatStateOf(1f) }
  val inkColor = Color(0xFF14213D)

  fun renderSignatureBitmap(): Bitmap? {
    val all =
      if (activeStroke.size >= 2) strokes + listOf(activeStroke.toList()) else strokes.toList()
    if (all.isEmpty()) return null
    val bmpW = 720
    val bmpH = 280
    val bmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bmp)
    val paint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = inkColor.toArgb()
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        strokeWidth = 7.5f
      }
    val sx = bmpW / canvasWidth.coerceAtLeast(1f)
    val sy = bmpH / canvasHeight.coerceAtLeast(1f)
    all.forEach { pts ->
      if (pts.size < 2) return@forEach
      val path = AndroidPath()
      path.moveTo(pts.first().x * sx, pts.first().y * sy)
      for (i in 1 until pts.size) {
        path.lineTo(pts[i].x * sx, pts[i].y * sy)
      }
      canvas.drawPath(path, paint)
    }
    return bmp
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    modifier = Modifier.testTag("signature_pad_dialog"),
    title = { Text(strings.signature, fontWeight = FontWeight.Bold) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (onOpenAiSmartSignature != null) {
          PocketActionButton(
            onClick = {
              onDismiss()
              onOpenAiSmartSignature()
            },
            text = "AI Smart Signature Assistant",
            idleIcon = Icons.Rounded.AutoAwesome,
            modifier = Modifier.fillMaxWidth().testTag("open_ai_smart_signature_button"),
          )
        }
        Text(
          text = strings.signatureInstructions,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Surface(
          shape = MaterialTheme.shapes.medium,
          color = Color.White,
          border = BorderStroke(1.8.dp, MaterialTheme.colorScheme.outline),
          modifier = Modifier.fillMaxWidth().height(190.dp),
        ) {
          Canvas(
            modifier =
              Modifier.fillMaxWidth()
                .height(190.dp)
                .onSizeChanged { sz: IntSize ->
                  canvasWidth = sz.width.toFloat().coerceAtLeast(1f)
                  canvasHeight = sz.height.toFloat().coerceAtLeast(1f)
                  canvasSize = sz.width
                }
                .pointerInput(Unit) {
                  detectDragGestures(
                    onDragStart = { start ->
                      activeStroke.clear()
                      activeStroke.add(start)
                    },
                    onDrag = { change, _ ->
                      change.consume()
                      activeStroke.add(change.position)
                    },
                    onDragEnd = {
                      if (activeStroke.size >= 2) {
                        strokes.add(activeStroke.toList())
                      }
                      activeStroke.clear()
                    },
                    onDragCancel = { activeStroke.clear() },
                  )
                }
                .testTag("signature_canvas")
          ) {
            // Baseline signature rule
            val lineY = size.height * 0.76f
            drawLine(
              color = Color(0xFF94A3B8),
              start = Offset(24.dp.toPx(), lineY),
              end = Offset(size.width - 24.dp.toPx(), lineY),
              strokeWidth = 1.6.dp.toPx(),
              pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f),
            )

            fun drawPts(pts: List<Offset>) {
              if (pts.size < 2) return
              val p =
                Path().apply {
                  moveTo(pts.first().x, pts.first().y)
                  for (i in 1 until pts.size) lineTo(pts[i].x, pts[i].y)
                }
              drawPath(
                path = p,
                color = inkColor,
                style =
                  Stroke(
                    width = 4.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                  ),
              )
            }
            strokes.forEach { drawPts(it) }
            drawPts(activeStroke)
          }
        }
      }
    },
    confirmButton = {
      PocketActionButton(
        enabled = strokes.isNotEmpty() && canvasSize > 0,
        onClick = {
          val bmp = renderSignatureBitmap()
          if (bmp != null) onApplySignature(bmp)
        },
        text = strings.stampSignature,
        idleIcon = Icons.Rounded.Check,
        modifier = Modifier.testTag("signature_stamp_button"),
      )
    },
    dismissButton = {
      Row {
        TextButton(
          enabled = strokes.isNotEmpty(),
          onClick = {
            strokes.clear()
            activeStroke.clear()
          },
        ) {
          Text(strings.clear)
        }
        TextButton(onClick = onDismiss) { Text(strings.cancel) }
      }
    },
  )
}
