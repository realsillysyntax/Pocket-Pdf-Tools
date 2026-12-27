package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Swipe
import androidx.compose.material.icons.rounded.ViewDay
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.pdf.PdfViewerReadingMode
import com.example.ui.theme.PocketActionButton
import com.example.ui.theme.PocketMotionSpecs
import com.example.ui.theme.rememberPrefersReducedMotion

/**
 * First-time Reading Mode Selection dialog shown once when no reading mode preference has been
 * persisted yet. Allows choosing between Vertical Scroll and Horizontal Swipe with clear preview
 * illustrations before confirming.
 */
@Composable
fun PdfReadingModeSelectionDialog(
  onConfirmSelection: (PdfViewerReadingMode) -> Unit,
  modifier: Modifier = Modifier,
) {
  var selectedMode by remember { mutableStateOf<PdfViewerReadingMode?>(null) }
  val reducedMotion = rememberPrefersReducedMotion()

  AlertDialog(
    onDismissRequest = {},
    properties =
      DialogProperties(
        usePlatformDefaultWidth = false,
        dismissOnBackPress = false,
        dismissOnClickOutside = false,
      ),
    modifier =
      modifier
        .fillMaxWidth()
        .widthIn(max = 460.dp)
        .padding(horizontal = 20.dp, vertical = 24.dp)
        .testTag("reading_mode_selection_dialog"),
    title = {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = MaterialTheme.colorScheme.primaryContainer,
          modifier = Modifier.size(36.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Rounded.AutoStories,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onPrimaryContainer,
              modifier = Modifier.size(20.dp),
            )
          }
        }
        Text(
          text = "Choose Your Reading Mode",
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.Bold,
        )
      }
    },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Text(
          text = "Select how you prefer to read your PDFs. You can change this anytime in Settings.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Column(
          modifier = Modifier.fillMaxWidth().selectableGroup(),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          ReadingModeSelectionCard(
            title = "Vertical Scroll",
            description = "Scroll smoothly from top to bottom across pages.",
            icon = Icons.Rounded.ViewDay,
            mode = PdfViewerReadingMode.CONTINUOUS_VERTICAL,
            selected = selectedMode == PdfViewerReadingMode.CONTINUOUS_VERTICAL,
            reducedMotion = reducedMotion,
            onClick = { selectedMode = PdfViewerReadingMode.CONTINUOUS_VERTICAL },
            modifier = Modifier.testTag("reading_mode_choice_vertical_scroll"),
          )

          ReadingModeSelectionCard(
            title = "Horizontal Swipe",
            description = "Swipe left or right to read one page at a time.",
            icon = Icons.Rounded.Swipe,
            mode = PdfViewerReadingMode.PAGINATED_HORIZONTAL,
            selected = selectedMode == PdfViewerReadingMode.PAGINATED_HORIZONTAL,
            reducedMotion = reducedMotion,
            onClick = { selectedMode = PdfViewerReadingMode.PAGINATED_HORIZONTAL },
            modifier = Modifier.testTag("reading_mode_choice_horizontal_swipe"),
          )
        }
      }
    },
    confirmButton = {
      PocketActionButton(
        onClick = {
          selectedMode?.let { chosen -> onConfirmSelection(chosen) }
        },
        text = "Continue",
        enabled = selectedMode != null,
        idleIcon = Icons.Rounded.Check,
        modifier = Modifier.heightIn(min = 48.dp).testTag("reading_mode_continue_button"),
      )
    },
  )
}

@Composable
private fun ReadingModeSelectionCard(
  title: String,
  description: String,
  icon: ImageVector,
  mode: PdfViewerReadingMode,
  selected: Boolean,
  reducedMotion: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val animMs = PocketMotionSpecs.duration(180, reducedMotion)
  val containerColor by
    animateColorAsState(
      targetValue =
        if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.52f)
        else MaterialTheme.colorScheme.surfaceContainerLow,
      animationSpec = tween(animMs),
      label = "selection_card_bg",
    )
  val borderColor by
    animateColorAsState(
      targetValue =
        if (selected) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
      animationSpec = tween(animMs),
      label = "selection_card_border",
    )

  Surface(
    shape = RoundedCornerShape(14.dp),
    color = containerColor,
    border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor),
    modifier =
      modifier
        .fillMaxWidth()
        .heightIn(min = 84.dp)
        .clip(RoundedCornerShape(14.dp))
        .selectable(
          selected = selected,
          onClick = onClick,
          role = Role.RadioButton,
        ),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      ReadingModePreviewIllustration(
        mode = mode,
        selected = selected,
        modifier = Modifier.size(width = 64.dp, height = 56.dp),
      )

      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Icon(
            imageVector = icon,
            contentDescription = null,
            tint =
              if (selected) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp),
          )
          Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
        Text(
          text = description,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      RadioButton(
        selected = selected,
        onClick = null,
      )
    }
  }
}

@Composable
private fun ReadingModePreviewIllustration(
  mode: PdfViewerReadingMode,
  selected: Boolean,
  modifier: Modifier = Modifier,
) {
  val frameColor = MaterialTheme.colorScheme.surfaceContainerHighest
  val frameStroke =
    if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
    else MaterialTheme.colorScheme.outlineVariant
  val pageColor = MaterialTheme.colorScheme.surface
  val pageStroke = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
  val lineColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f)
  val accentColor = MaterialTheme.colorScheme.primary

  Surface(
    shape = RoundedCornerShape(10.dp),
    color = frameColor,
    border = BorderStroke(1.dp, frameStroke),
    modifier = modifier,
  ) {
    Canvas(modifier = Modifier.fillMaxSize().padding(5.dp)) {
      val w = size.width
      val h = size.height
      if (mode == PdfViewerReadingMode.CONTINUOUS_VERTICAL) {
        val cardW = w * 0.68f
        val cardX = (w - cardW) * 0.42f
        val cardH = h * 0.42f
        val gap = h * 0.08f
        val radius = CornerRadius(3.dp.toPx(), 3.dp.toPx())

        // Top page card
        drawRoundRect(
          color = pageColor,
          topLeft = Offset(cardX, 0f),
          size = Size(cardW, cardH),
          cornerRadius = radius,
        )
        drawRoundRect(
          color = pageStroke,
          topLeft = Offset(cardX, 0f),
          size = Size(cardW, cardH),
          cornerRadius = radius,
          style = Stroke(width = 1.dp.toPx()),
        )
        drawLine(
          color = lineColor,
          start = Offset(cardX + cardW * 0.16f, cardH * 0.36f),
          end = Offset(cardX + cardW * 0.84f, cardH * 0.36f),
          strokeWidth = 1.5.dp.toPx(),
          cap = StrokeCap.Round,
        )
        drawLine(
          color = lineColor,
          start = Offset(cardX + cardW * 0.16f, cardH * 0.65f),
          end = Offset(cardX + cardW * 0.65f, cardH * 0.65f),
          strokeWidth = 1.5.dp.toPx(),
          cap = StrokeCap.Round,
        )

        // Second stacked page card below
        val secondY = cardH + gap
        drawRoundRect(
          color = pageColor,
          topLeft = Offset(cardX, secondY),
          size = Size(cardW, cardH),
          cornerRadius = radius,
        )
        drawRoundRect(
          color = pageStroke,
          topLeft = Offset(cardX, secondY),
          size = Size(cardW, cardH),
          cornerRadius = radius,
          style = Stroke(width = 1.dp.toPx()),
        )
        drawLine(
          color = lineColor,
          start = Offset(cardX + cardW * 0.16f, secondY + cardH * 0.36f),
          end = Offset(cardX + cardW * 0.82f, secondY + cardH * 0.36f),
          strokeWidth = 1.5.dp.toPx(),
          cap = StrokeCap.Round,
        )

        // Vertical scroll indicator arrow on right
        val arrowX = w * 0.88f
        val arrowTop = h * 0.18f
        val arrowBottom = h * 0.82f
        drawLine(
          color = accentColor,
          start = Offset(arrowX, arrowTop),
          end = Offset(arrowX, arrowBottom),
          strokeWidth = 1.8.dp.toPx(),
          cap = StrokeCap.Round,
        )
        val chevron =
          Path().apply {
            moveTo(arrowX - 3.dp.toPx(), arrowBottom - 3.5.dp.toPx())
            lineTo(arrowX, arrowBottom)
            lineTo(arrowX + 3.dp.toPx(), arrowBottom - 3.5.dp.toPx())
          }
        drawPath(
          path = chevron,
          color = accentColor,
          style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
      } else {
        val centerW = w * 0.54f
        val centerH = h * 0.68f
        val centerX = (w - centerW) * 0.5f
        val centerY = h * 0.06f
        val radius = CornerRadius(3.dp.toPx(), 3.dp.toPx())

        // Peeking left/right pages
        val sideW = w * 0.14f
        drawRoundRect(
          color = pageColor.copy(alpha = 0.55f),
          topLeft = Offset(0f, centerY + 3.dp.toPx()),
          size = Size(sideW, centerH - 6.dp.toPx()),
          cornerRadius = radius,
        )
        drawRoundRect(
          color = pageColor.copy(alpha = 0.55f),
          topLeft = Offset(w - sideW, centerY + 3.dp.toPx()),
          size = Size(sideW, centerH - 6.dp.toPx()),
          cornerRadius = radius,
        )

        // Center focal page
        drawRoundRect(
          color = pageColor,
          topLeft = Offset(centerX, centerY),
          size = Size(centerW, centerH),
          cornerRadius = radius,
        )
        drawRoundRect(
          color = pageStroke,
          topLeft = Offset(centerX, centerY),
          size = Size(centerW, centerH),
          cornerRadius = radius,
          style = Stroke(width = 1.dp.toPx()),
        )
        drawLine(
          color = lineColor,
          start = Offset(centerX + centerW * 0.18f, centerY + centerH * 0.34f),
          end = Offset(centerX + centerW * 0.82f, centerY + centerH * 0.34f),
          strokeWidth = 1.5.dp.toPx(),
          cap = StrokeCap.Round,
        )
        drawLine(
          color = lineColor,
          start = Offset(centerX + centerW * 0.18f, centerY + centerH * 0.56f),
          end = Offset(centerX + centerW * 0.68f, centerY + centerH * 0.56f),
          strokeWidth = 1.5.dp.toPx(),
          cap = StrokeCap.Round,
        )

        // Horizontal swipe bar & bidirectional arrows at bottom
        val arrowY = h * 0.88f
        val leftX = w * 0.22f
        val rightX = w * 0.78f
        drawLine(
          color = accentColor,
          start = Offset(leftX, arrowY),
          end = Offset(rightX, arrowY),
          strokeWidth = 1.8.dp.toPx(),
          cap = StrokeCap.Round,
        )
        val arrows =
          Path().apply {
            moveTo(leftX + 3.5.dp.toPx(), arrowY - 2.8.dp.toPx())
            lineTo(leftX, arrowY)
            lineTo(leftX + 3.5.dp.toPx(), arrowY + 2.8.dp.toPx())
            moveTo(rightX - 3.5.dp.toPx(), arrowY - 2.8.dp.toPx())
            lineTo(rightX, arrowY)
            lineTo(rightX - 3.5.dp.toPx(), arrowY + 2.8.dp.toPx())
          }
        drawPath(
          path = arrows,
          color = accentColor,
          style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
      }
    }
  }
}
