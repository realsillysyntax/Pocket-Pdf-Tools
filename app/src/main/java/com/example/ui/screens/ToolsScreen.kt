package com.example.ui.screens

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.RateReview
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.PdfToolAction
import com.example.ui.components.PocketSectionHeader
import com.example.ui.components.SketchToolBadgeIcon
import com.example.ui.components.ToolLauncherController
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalPocketThemeIdentity
import com.example.ui.theme.PocketBounceIconButton
import com.example.ui.theme.SketchCard
import com.example.ui.theme.SketchStickerBadge
import com.example.ui.theme.SubtleEntranceBox

private data class ToolTileSpec(
  val action: PdfToolAction,
  val label: String,
  val badgeLabel: String? = null,
)

private const val TOOLS_PREFS_NAME = "pocket_pdf_prefs"
internal const val KEY_TOOLS_NEW_BADGES_SEEN = "tools_new_badges_seen_v1"

@Composable
fun ToolsScreen(
  toolController: ToolLauncherController,
  onBack: () -> Unit,
  showNewBadgesOverride: Boolean? = null,
) {
  val context = LocalContext.current
  val strings = LocalAppStrings.current
  val prefs =
    remember(context) {
      context.applicationContext.getSharedPreferences(TOOLS_PREFS_NAME, Context.MODE_PRIVATE)
    }
  var showNewBadges by remember {
    mutableStateOf(
      showNewBadgesOverride ?: !prefs.getBoolean(KEY_TOOLS_NEW_BADGES_SEEN, false)
    )
  }
  var hasEntered by remember { mutableStateOf(false) }

  LaunchedEffect(Unit) {
    hasEntered = true
    if (showNewBadgesOverride == null && !prefs.getBoolean(KEY_TOOLS_NEW_BADGES_SEEN, false)) {
      prefs.edit().putBoolean(KEY_TOOLS_NEW_BADGES_SEEN, true).apply()
    }
  }

  DisposableEffect(Unit) {
    onDispose {
      showNewBadges = false
    }
  }

  val convertTools =
    remember(strings, showNewBadges) {
      val newLabel = if (showNewBadges) strings.newBadge else null
      listOf(
        ToolTileSpec(PdfToolAction.IMAGE_TO_PDF, strings.imageToPdf),
        ToolTileSpec(PdfToolAction.PHOTO_TO_TEXT, "Photo to Text", badgeLabel = newLabel),
        ToolTileSpec(PdfToolAction.DOCX_TO_PDF, strings.docxToPdf),
        ToolTileSpec(PdfToolAction.PPT_TO_PDF, strings.pptToPdf),
        ToolTileSpec(PdfToolAction.PDF_TO_JPG, strings.pdfToJpg),
        ToolTileSpec(PdfToolAction.PDF_TO_WORD, strings.pdfToWord),
        ToolTileSpec(PdfToolAction.PDF_TO_PPT, strings.pdfToPpt, badgeLabel = newLabel),
      )
    }

  val popularTools =
    remember(strings) {
      listOf(
        ToolTileSpec(PdfToolAction.SMART_SCAN, strings.smartScan),
        ToolTileSpec(PdfToolAction.SCAN_ID_CARD, strings.scanIdCard),
        ToolTileSpec(PdfToolAction.IMPORT_PDF, strings.importPdf),
        ToolTileSpec(PdfToolAction.PRINT_PDF, strings.printPdf),
      )
    }

  val editTools =
    remember(strings, showNewBadges) {
      val newLabel = if (showNewBadges) strings.newBadge else null
      listOf(
        ToolTileSpec(PdfToolAction.BOOK_MAKER, strings.bookMaker, badgeLabel = newLabel),
        ToolTileSpec(PdfToolAction.EDIT_PDF, strings.editPdf, badgeLabel = newLabel),
        ToolTileSpec(PdfToolAction.MERGE_PDF, strings.mergePdf),
        ToolTileSpec(PdfToolAction.COMPRESS, strings.compress),
        ToolTileSpec(PdfToolAction.DOODLE, strings.doodle),
        ToolTileSpec(PdfToolAction.ADD_TEXT, strings.addText),
        ToolTileSpec(PdfToolAction.SIGNATURE, strings.signature),
        ToolTileSpec(PdfToolAction.LOCK_PDF, strings.lockPdf),
        ToolTileSpec(PdfToolAction.UNLOCK_PDF, strings.unlockPdf),
        ToolTileSpec(PdfToolAction.SPLIT_ORGANIZE, strings.splitPages),
        ToolTileSpec(PdfToolAction.PAGE_OCR, strings.pageOcr),
      )
    }

  Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 680.dp).testTag("tools_screen_list"),
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      // Back + "Tools" Top Header
      item {
        Row(
          modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          PocketBounceIconButton(
            onClick = onBack,
            modifier = Modifier.size(48.dp).testTag("tools_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = "Back",
            )
          }
          Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
              text = strings.tools,
              style = MaterialTheme.typography.headlineSmall,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = "${convertTools.size + popularTools.size + editTools.size} offline & AI tools",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      // "Request a new feature" Banner Card
      item {
        SubtleEntranceBox(visible = hasEntered, delayMillis = 15) {
          SketchCard(
            seed = 88,
            modifier = Modifier.fillMaxWidth().testTag("tools_feature_request_card"),
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
            onClick = toolController.openFeatureRequest,
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                modifier = Modifier.size(44.dp),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(
                    imageVector = Icons.Rounded.RateReview,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                  )
                }
              }

              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                  text = strings.requestNewFeature,
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                )
                Text(
                  text = strings.requestFeatureSubtitle,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }

              Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }

      // Section 1: Convert
      item {
        SubtleEntranceBox(visible = hasEntered, delayMillis = 45) {
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ToolSectionHeader(
              title = strings.convertSection,
              icon = Icons.Rounded.SwapHoriz,
              count = convertTools.size,
            )
            ToolThreeColumnGrid(items = convertTools, onSelectTool = toolController.triggerTool)
          }
        }
      }

      // Section 2: Popular
      item {
        SubtleEntranceBox(visible = hasEntered, delayMillis = 75) {
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ToolSectionHeader(
              title = strings.popularSection,
              icon = Icons.Rounded.AutoAwesome,
              count = popularTools.size,
            )
            ToolThreeColumnGrid(items = popularTools, onSelectTool = toolController.triggerTool)
          }
        }
      }

      // Section 3: Edit
      item {
        SubtleEntranceBox(visible = hasEntered, delayMillis = 105) {
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ToolSectionHeader(
              title = strings.editSection,
              icon = Icons.Rounded.EditNote,
              count = editTools.size,
            )
            ToolThreeColumnGrid(items = editTools, onSelectTool = toolController.triggerTool)
          }
        }
      }
    }
  }
}

@Composable
private fun ToolSectionHeader(
  title: String,
  icon: ImageVector,
  count: Int,
) {
  PocketSectionHeader(
    title = title,
    icon = icon,
    badgeText = "$count",
  )
}

@Composable
private fun ToolThreeColumnGrid(
  items: List<ToolTileSpec>,
  onSelectTool: (PdfToolAction) -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    items.chunked(3).forEach { rowItems ->
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        rowItems.forEach { spec ->
          ToolTileCard(
            spec = spec,
            modifier = Modifier.weight(1f),
            onClick = { onSelectTool(spec.action) },
          )
        }
        repeat(3 - rowItems.size) {
          Spacer(modifier = Modifier.weight(1f))
        }
      }
    }
  }
}

@Composable
private fun ToolTileCard(
  spec: ToolTileSpec,
  modifier: Modifier = Modifier,
  onClick: () -> Unit,
) {
  Box(modifier = modifier) {
    SketchCard(
      seed = spec.action.ordinal * 17 + 3,
      modifier =
        Modifier.fillMaxWidth()
          .defaultMinSize(minHeight = 112.dp)
          .testTag("tool_card_${spec.action.name.lowercase()}"),
      onClick = onClick,
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
      ) {
        SketchToolBadgeIcon(tool = spec.action, circleSize = 48.dp)
        Spacer(Modifier.height(8.dp))
        Text(
          text = spec.label,
          style = MaterialTheme.typography.labelMedium,
          fontWeight = FontWeight.SemiBold,
          textAlign = TextAlign.Center,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
          lineHeight = 15.sp,
        )
      }
    }

    spec.badgeLabel?.let { badge ->
      val identity = LocalPocketThemeIdentity.current
      SketchStickerBadge(
        containerColor = identity.heroAccentColor,
        seed = spec.action.ordinal + 29,
        modifier =
          Modifier.align(Alignment.TopEnd)
            .offset(x = (-4).dp, y = (-5).dp)
            .testTag("tool_new_badge_${spec.action.name.lowercase()}"),
      ) {
        Text(
          text = badge,
          color = identity.onHeroAccentColor,
          style = MaterialTheme.typography.labelSmall,
          fontWeight = FontWeight.Bold,
          fontSize = 9.5.sp,
          modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
      }
    }
  }
}
