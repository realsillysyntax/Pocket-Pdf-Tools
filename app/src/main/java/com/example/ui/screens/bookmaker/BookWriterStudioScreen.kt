package com.example.ui.screens.bookmaker

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.FormatAlignLeft
import androidx.compose.material.icons.automirrored.rounded.FormatAlignRight
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FormatAlignCenter
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.bookmaker.BookBlock
import com.example.bookmaker.BookBlockType
import com.example.bookmaker.BookChapter
import com.example.bookmaker.BookOcrAndAiEngine
import com.example.bookmaker.BookProject
import com.example.bookmaker.BookTextAlignment
import com.example.bookmaker.BookThemeSpec
import com.example.bookmaker.ImportedFontEntry
import com.example.ui.components.PocketStatusPill
import com.example.ui.theme.PocketActionButton
import com.example.ui.theme.pocketPressScale
import com.example.ui.theme.rememberPrefersReducedMotion
import com.example.ui.theme.PocketBounceIconButton
import com.example.ui.theme.PocketNumericTextStyle
import com.example.ui.theme.PocketOutlinedActionButton
import com.example.ui.theme.SketchCard
import java.io.File

private val inkColorSwatches =
  listOf("#1C1917", "#1E3A8A", "#7C2D12", "#14532D", "#881337", "#0F766E")

@Composable
fun BookWriterStudioScreen(
  project: BookProject,
  theme: BookThemeSpec,
  importedFonts: List<ImportedFontEntry>,
  autoSaveLabel: String,
  canUndo: Boolean,
  canRedo: Boolean,
  onBack: () -> Unit,
  onUndo: () -> Unit,
  onRedo: () -> Unit,
  onUpdateMetadata: (String?, String?, String?) -> Unit,
  onAddChapter: () -> Unit,
  onRenameChapter: (String, String) -> Unit,
  onDuplicateChapter: (String) -> Unit,
  onDeleteChapter: (String) -> Unit,
  onMoveChapter: (String, Int) -> Unit,
  onToggleChapterPageBreak: (String) -> Unit,
  onAddBlock: (String, BookBlockType) -> Unit,
  onUpdateBlock: (String, BookBlock) -> Unit,
  onDeleteBlock: (String, String) -> Unit,
  onMoveBlock: (String, String, Int) -> Unit,
  onAttachImageBlock: (String, Uri) -> Unit,
  onOpenDesignAndExport: () -> Unit,
) {
  var selectedChapterIdx by remember(project.chapters.size) { mutableIntStateOf(0) }
  val safeChIdx = selectedChapterIdx.coerceIn(0, (project.chapters.size - 1).coerceAtLeast(0))
  val activeChapter = project.chapters.getOrNull(safeChIdx) ?: BookChapter()

  var showMetadataSheet by remember { mutableStateOf(false) }
  var showFlipPreview by remember { mutableStateOf(false) }
  var renamingChapter by remember { mutableStateOf<BookChapter?>(null) }
  var renameChapterDraft by remember { mutableStateOf("") }

  val imagePicker =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) {
        onAttachImageBlock(activeChapter.id, uri)
      }
    }

  Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    Column(modifier = Modifier.fillMaxSize().widthIn(max = 720.dp)) {
      // Studio Top Bar
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        PocketBounceIconButton(onClick = onBack, modifier = Modifier.size(48.dp).testTag("bm_writer_back")) {
          Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = project.title.ifBlank { "Untitled Book" },
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = "$autoSaveLabel • ${project.wordCountEstimate} words",
            style = PocketNumericTextStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        PocketBounceIconButton(onClick = onUndo, enabled = canUndo, modifier = Modifier.size(48.dp).testTag("bm_writer_undo")) {
          Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo", modifier = Modifier.size(20.dp))
        }
        PocketBounceIconButton(onClick = onRedo, enabled = canRedo, modifier = Modifier.size(48.dp).testTag("bm_writer_redo")) {
          Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = "Redo", modifier = Modifier.size(20.dp))
        }
        PocketBounceIconButton(
          onClick = { showFlipPreview = true },
          modifier = Modifier.size(48.dp).testTag("bm_writer_preview_btn"),
        ) {
          Icon(Icons.Rounded.AutoStories, contentDescription = "Preview Book")
        }
        PocketActionButton(
          onClick = onOpenDesignAndExport,
          text = "Design",
          idleIcon = Icons.Rounded.Palette,
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
          modifier = Modifier.testTag("bm_writer_design_btn"),
        )
      }

      LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("bm_writer_blocks_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        // Collapsible Book Metadata Card
        item {
          SketchCard(seed = 401, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { showMetadataSheet = !showMetadataSheet },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text("Book Details & Author", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                  Text(
                    text = buildString {
                      append(project.title.ifBlank { "Untitled" })
                      if (project.author.isNotBlank()) append(" • By ${project.author}")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                PocketStatusPill(
                  text = if (showMetadataSheet) "HIDE" else "EDIT",
                  containerColor = MaterialTheme.colorScheme.secondaryContainer,
                  contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                )
              }
              AnimatedVisibility(visible = showMetadataSheet) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                  OutlinedTextField(
                    value = project.title,
                    onValueChange = { onUpdateMetadata(it, null, null) },
                    label = { Text("Book Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("bm_book_title_field"),
                  )
                  OutlinedTextField(
                    value = project.subtitle,
                    onValueChange = { onUpdateMetadata(null, it, null) },
                    label = { Text("Subtitle (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                  )
                  OutlinedTextField(
                    value = project.author,
                    onValueChange = { onUpdateMetadata(null, null, it) },
                    label = { Text("Author Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("bm_book_author_field"),
                  )
                }
              }
            }
          }
        }

        // Chapters Bar & Management
        item {
          SketchCard(seed = 402, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text("Chapters (${project.chapters.size})", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                PocketOutlinedActionButton(
                  onClick = {
                    onAddChapter()
                    selectedChapterIdx = project.chapters.size
                  },
                  text = "New Chapter",
                  idleIcon = Icons.Rounded.Add,
                  contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                  modifier = Modifier.testTag("bm_add_chapter_btn"),
                )
              }

              Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                project.chapters.forEachIndexed { idx, ch ->
                  FilterChip(
                    selected = idx == safeChIdx,
                    onClick = { selectedChapterIdx = idx },
                    label = { Text("${idx + 1}. ${ch.title.take(18)}", maxLines = 1) },
                    modifier = Modifier.testTag("bm_chapter_chip_$idx"),
                  )
                }
              }

              // Active Chapter Actions Row
              @OptIn(ExperimentalLayoutApi::class)
              FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.Center,
              ) {
                Row(horizontalArrangement = Arrangement.spacedBy(0.dp), verticalAlignment = Alignment.CenterVertically) {
                  PocketBounceIconButton(
                    onClick = {
                      renamingChapter = activeChapter
                      renameChapterDraft = activeChapter.title
                    },
                    modifier = Modifier.size(48.dp),
                  ) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Rename chapter", modifier = Modifier.size(18.dp))
                  }
                  PocketBounceIconButton(
                    onClick = { onDuplicateChapter(activeChapter.id) },
                    modifier = Modifier.size(48.dp),
                  ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Duplicate chapter", modifier = Modifier.size(18.dp))
                  }
                  PocketBounceIconButton(
                    onClick = {
                      if (safeChIdx > 0) {
                        onMoveChapter(activeChapter.id, -1)
                        selectedChapterIdx = safeChIdx - 1
                      }
                    },
                    enabled = safeChIdx > 0,
                    modifier = Modifier.size(48.dp),
                  ) {
                    Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move chapter earlier", modifier = Modifier.size(18.dp))
                  }
                  PocketBounceIconButton(
                    onClick = {
                      if (safeChIdx < project.chapters.lastIndex) {
                        onMoveChapter(activeChapter.id, 1)
                        selectedChapterIdx = safeChIdx + 1
                      }
                    },
                    enabled = safeChIdx < project.chapters.lastIndex,
                    modifier = Modifier.size(48.dp),
                  ) {
                    Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move chapter later", modifier = Modifier.size(18.dp))
                  }
                  PocketBounceIconButton(
                    onClick = {
                      onDeleteChapter(activeChapter.id)
                      selectedChapterIdx = (safeChIdx - 1).coerceAtLeast(0)
                    },
                    enabled = project.chapters.size > 1,
                    modifier = Modifier.size(48.dp),
                  ) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete chapter", modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error)
                  }
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                  Text("New Page", style = MaterialTheme.typography.labelSmall)
                  Switch(
                    checked = activeChapter.startOnNewPage,
                    onCheckedChange = { onToggleChapterPageBreak(activeChapter.id) },
                  )
                }
              }
            }
          }
        }

        // Insert Rich Block Palette
        item {
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
              text = "Add Content Block to \"${activeChapter.title}\"",
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.Bold,
            )
            val reducedMotion = rememberPrefersReducedMotion()
            Row(
              modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              BookBlockType.entries.forEach { bType ->
                val blockChipInteraction = remember { MutableInteractionSource() }
                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                  border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                  modifier =
                    Modifier.defaultMinSize(minHeight = 48.dp)
                      .pocketPressScale(blockChipInteraction, reducedMotion = reducedMotion)
                      .clip(RoundedCornerShape(12.dp))
                      .clickable(
                        interactionSource = blockChipInteraction,
                        indication = null,
                      ) {
                        if (bType == BookBlockType.IMAGE) {
                          imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        } else {
                          onAddBlock(activeChapter.id, bType)
                        }
                      }.testTag("bm_add_block_${bType.name}"),
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    Text(bType.shortTag, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    Text(bType.label, style = MaterialTheme.typography.labelSmall)
                  }
                }
              }
            }
          }
        }

        // Editable Blocks List
        itemsIndexed(activeChapter.blocks, key = { _, b -> b.id }) { blockIdx, block ->
          Box(modifier = Modifier.animateItem()) {
            BookBlockEditorCard(
              block = block,
              index = blockIdx,
              canMoveUp = blockIdx > 0,
              canMoveDown = blockIdx < activeChapter.blocks.lastIndex,
              onUpdate = { updated -> onUpdateBlock(activeChapter.id, updated) },
              onMoveUp = { onMoveBlock(activeChapter.id, block.id, -1) },
              onMoveDown = { onMoveBlock(activeChapter.id, block.id, 1) },
              onDelete = { onDeleteBlock(activeChapter.id, block.id) },
            )
          }
        }
      }
    }
  }

  renamingChapter?.let { ch ->
    AlertDialog(
      onDismissRequest = { renamingChapter = null },
      title = { Text("Rename Chapter") },
      text = {
        OutlinedTextField(
          value = renameChapterDraft,
          onValueChange = { renameChapterDraft = it },
          label = { Text("Chapter Title") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      },
      confirmButton = {
        PocketActionButton(
          onClick = {
            onRenameChapter(ch.id, renameChapterDraft.trim().ifBlank { ch.title })
            renamingChapter = null
          },
          text = "Save",
        )
      },
      dismissButton = { TextButton(onClick = { renamingChapter = null }) { Text("Cancel") } },
    )
  }

  if (showFlipPreview) {
    AlertDialog(
      onDismissRequest = { showFlipPreview = false },
      title = { Text("Live Book Preview") },
      text = {
        BookFlipPreviewStage(
          project = project,
          theme = theme,
          importedFonts = importedFonts,
        )
      },
      confirmButton = {
        PocketActionButton(
          onClick = {
            showFlipPreview = false
            onOpenDesignAndExport()
          },
          text = "Design & Export",
        )
      },
      dismissButton = { TextButton(onClick = { showFlipPreview = false }) { Text("Close") } },
    )
  }
}

@Composable
private fun BookBlockEditorCard(
  block: BookBlock,
  index: Int,
  canMoveUp: Boolean,
  canMoveDown: Boolean,
  onUpdate: (BookBlock) -> Unit,
  onMoveUp: () -> Unit,
  onMoveDown: () -> Unit,
  onDelete: () -> Unit,
) {
  SketchCard(seed = block.id.hashCode(), modifier = Modifier.fillMaxWidth()) {
    Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      // Header bar: block type, move, delete
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          PocketStatusPill(
            text = block.type.shortTag,
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f),
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
          )
          Text(block.type.label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
          PocketBounceIconButton(onClick = onMoveUp, enabled = canMoveUp, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move block up", modifier = Modifier.size(18.dp))
          }
          PocketBounceIconButton(onClick = onMoveDown, enabled = canMoveDown, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move block down", modifier = Modifier.size(18.dp))
          }
          PocketBounceIconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete block", modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error)
          }
        }
      }

      when (block.type) {
        BookBlockType.PAGE_BREAK -> {
          HorizontalDivider()
          Text(
            text = "Starts next content on a fresh page in exported PDF",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        BookBlockType.IMAGE -> {
          if (!block.imagePath.isNullOrBlank()) {
            AsyncImage(
              model = File(block.imagePath),
              contentDescription = block.caption.ifBlank { "Attached book image" },
              contentScale = ContentScale.Fit,
              modifier = Modifier.fillMaxWidth().height(160.dp).clip(RoundedCornerShape(10.dp)),
            )
          }
          OutlinedTextField(
            value = block.caption,
            onValueChange = { onUpdate(block.copy(caption = it)) },
            label = { Text("Image Caption (Optional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
        }
        else -> {
          // Rich Formatting Toolbar
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            FormatToggleChip("B", block.isBold) { onUpdate(block.copy(isBold = !block.isBold)) }
            FormatToggleChip("I", block.isItalic) { onUpdate(block.copy(isItalic = !block.isItalic)) }
            FormatToggleChip("U", block.isUnderline) { onUpdate(block.copy(isUnderline = !block.isUnderline)) }

            PocketBounceIconButton(
              onClick = { onUpdate(block.copy(alignment = BookTextAlignment.LEFT)) },
              modifier = Modifier.size(48.dp),
            ) {
              Icon(
                Icons.AutoMirrored.Rounded.FormatAlignLeft,
                contentDescription = "Align left",
                tint = if (block.alignment == BookTextAlignment.LEFT) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
              )
            }
            PocketBounceIconButton(
              onClick = { onUpdate(block.copy(alignment = BookTextAlignment.CENTER)) },
              modifier = Modifier.size(48.dp),
            ) {
              Icon(
                Icons.Rounded.FormatAlignCenter,
                contentDescription = "Align center",
                tint = if (block.alignment == BookTextAlignment.CENTER) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
              )
            }
            PocketBounceIconButton(
              onClick = { onUpdate(block.copy(alignment = BookTextAlignment.RIGHT)) },
              modifier = Modifier.size(48.dp),
            ) {
              Icon(
                Icons.AutoMirrored.Rounded.FormatAlignRight,
                contentDescription = "Align right",
                tint = if (block.alignment == BookTextAlignment.RIGHT) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
              )
            }
            FormatToggleChip("RTL", block.alignment == BookTextAlignment.AUTO_RTL) {
              onUpdate(
                block.copy(
                  alignment =
                    if (block.alignment == BookTextAlignment.AUTO_RTL) BookTextAlignment.LEFT
                    else BookTextAlignment.AUTO_RTL
                )
              )
            }

            // Font size - / +
            Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                  modifier =
                    Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                      .clickable { onUpdate(block.copy(fontSizeSp = (block.fontSizeSp - 1f).coerceIn(9f, 32f))) },
                  contentAlignment = Alignment.Center,
                ) {
                  Text("A-", fontWeight = FontWeight.Bold)
                }
                Text(
                  text = "${block.fontSizeSp.toInt()}sp",
                  style = PocketNumericTextStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                  modifier = Modifier.padding(horizontal = 4.dp),
                )
                Box(
                  modifier =
                    Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                      .clickable { onUpdate(block.copy(fontSizeSp = (block.fontSizeSp + 1f).coerceIn(9f, 32f))) },
                  contentAlignment = Alignment.Center,
                ) {
                  Text("A+", fontWeight = FontWeight.Bold)
                }
              }
            }

            // Color swatches
            inkColorSwatches.forEach { hex ->
              val selected = block.colorHex.equals(hex, ignoreCase = true)
              Box(
                modifier =
                  Modifier.size(48.dp)
                    .clip(CircleShape)
                    .clickable { onUpdate(block.copy(colorHex = hex)) },
                contentAlignment = Alignment.Center,
              ) {
                Box(
                  modifier =
                    Modifier.size(if (selected) 24.dp else 18.dp)
                      .clip(CircleShape)
                      .background(parseComposeColor(hex, Color.Black)),
                )
              }
            }
          }

          val textAlign =
            when (block.alignment) {
              BookTextAlignment.CENTER -> TextAlign.Center
              BookTextAlignment.RIGHT -> TextAlign.End
              BookTextAlignment.AUTO_RTL ->
                if (BookOcrAndAiEngine.containsRtlCharacters(block.text)) TextAlign.End else TextAlign.Start
              else -> TextAlign.Start
            }
          val hintText =
            when (block.type) {
              BookBlockType.BULLET_LIST, BookBlockType.NUMBERED_LIST -> "Enter one list item per line..."
              BookBlockType.QUOTATION -> "Write quotation..."
              BookBlockType.FOOTNOTE -> "Write footnote reference..."
              BookBlockType.HEADING_1, BookBlockType.HEADING_2, BookBlockType.HEADING_3 -> "Write heading..."
              else -> "Write your paragraph..."
            }

          OutlinedTextField(
            value = block.text,
            onValueChange = { onUpdate(block.copy(text = it)) },
            placeholder = { Text(hintText) },
            textStyle =
              LocalTextStyle.current.copy(
                fontWeight = if (block.isBold) FontWeight.Bold else FontWeight.Normal,
                fontStyle = if (block.isItalic) FontStyle.Italic else FontStyle.Normal,
                textDecoration = if (block.isUnderline) TextDecoration.Underline else TextDecoration.None,
                fontSize = block.fontSizeSp.coerceIn(11f, 22f).sp,
                textAlign = textAlign,
              ),
            minLines = if (block.type == BookBlockType.PARAGRAPH) 3 else 1,
            maxLines = 12,
            modifier = Modifier.fillMaxWidth().testTag("bm_block_input_$index"),
          )
        }
      }
    }
  }
}

@Composable
private fun FormatToggleChip(label: String, selected: Boolean, onClick: () -> Unit) {
  Surface(
    shape = RoundedCornerShape(10.dp),
    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp).clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick),
  ) {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
      Text(
        text = label,
        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        fontWeight = FontWeight.Bold,
        style = MaterialTheme.typography.labelMedium,
      )
    }
  }
}
