package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Swipe
import androidx.compose.material.icons.rounded.ViewDay
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.pdf.PdfViewerReadingMode
import com.example.ui.theme.PocketMotionSpecs

/**
 * Compact dual Reading Mode selector embedded in the PDF reader top toolbar strip.
 * Provides clear icons, labels, >=48dp touch targets, and Minimal Premium Material 3 styling.
 */
@Composable
fun PdfViewerReadingModeSelectorBar(
  selectedMode: PdfViewerReadingMode,
  onSelectMode: (PdfViewerReadingMode) -> Unit,
  reducedMotion: Boolean,
  modifier: Modifier = Modifier,
  showDivider: Boolean = true,
) {
  Column(
    modifier = modifier.fillMaxWidth(),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
          .padding(horizontal = if (showDivider) 12.dp else 0.dp, vertical = 4.dp),
      contentAlignment = Alignment.Center,
    ) {
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.86f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        modifier =
          Modifier.fillMaxWidth()
            .widthIn(max = 460.dp)
            .testTag("viewer_reading_mode_selector"),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(3.dp).selectableGroup(),
          horizontalArrangement = Arrangement.spacedBy(4.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          ReadingModePillSegment(
            label = "Vertical Scroll",
            icon = Icons.Rounded.ViewDay,
            selected = selectedMode == PdfViewerReadingMode.CONTINUOUS_VERTICAL,
            reducedMotion = reducedMotion,
            onClick = { onSelectMode(PdfViewerReadingMode.CONTINUOUS_VERTICAL) },
            modifier = Modifier.weight(1f).testTag("viewer_mode_vertical_scroll"),
          )
          ReadingModePillSegment(
            label = "Horizontal Swipe",
            icon = Icons.Rounded.Swipe,
            selected = selectedMode == PdfViewerReadingMode.PAGINATED_HORIZONTAL,
            reducedMotion = reducedMotion,
            onClick = { onSelectMode(PdfViewerReadingMode.PAGINATED_HORIZONTAL) },
            modifier = Modifier.weight(1f).testTag("viewer_mode_horizontal_swipe"),
          )
        }
      }
    }
    if (showDivider) {
      HorizontalDivider(
        thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.38f),
      )
    }
  }
}

@Composable
private fun ReadingModePillSegment(
  label: String,
  icon: ImageVector,
  selected: Boolean,
  reducedMotion: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val animMs = PocketMotionSpecs.duration(160, reducedMotion)
  val containerColor by
    animateColorAsState(
      targetValue =
        if (selected) MaterialTheme.colorScheme.primaryContainer
        else Color.Transparent,
      animationSpec = tween(animMs),
      label = "reading_mode_pill_bg",
    )
  val contentColor by
    animateColorAsState(
      targetValue =
        if (selected) MaterialTheme.colorScheme.onPrimaryContainer
        else MaterialTheme.colorScheme.onSurfaceVariant,
      animationSpec = tween(animMs),
      label = "reading_mode_pill_fg",
    )
  val borderColor by
    animateColorAsState(
      targetValue =
        if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
        else Color.Transparent,
      animationSpec = tween(animMs),
      label = "reading_mode_pill_border",
    )

  Surface(
    shape = RoundedCornerShape(11.dp),
    color = containerColor,
    border = BorderStroke(1.dp, borderColor),
    modifier =
      modifier
        .heightIn(min = 48.dp)
        .clip(RoundedCornerShape(11.dp))
        .selectable(
          selected = selected,
          onClick = onClick,
          role = Role.Tab,
        ),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 10.dp),
      horizontalArrangement = Arrangement.Center,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = if (selected) MaterialTheme.colorScheme.primary else contentColor,
        modifier = Modifier.size(17.dp),
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
        color = contentColor,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(start = 6.dp),
      )
    }
  }
}
