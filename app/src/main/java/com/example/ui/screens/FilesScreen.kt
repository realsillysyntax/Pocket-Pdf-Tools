package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CallMerge
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.FilterAltOff
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ManagedPdfEntity
import com.example.document.DocumentFamily
import com.example.document.DocumentFormat
import com.example.storage.StorageAccessStatus
import com.example.ui.components.PdfDocumentRowCard
import com.example.ui.components.PdfSortOrder
import com.example.ui.components.PdfToolAction
import com.example.ui.components.PocketEmptyStateCard
import com.example.ui.components.PocketInlineSearchBar
import com.example.ui.components.PocketStatusPill
import com.example.ui.components.StorageAccessStatusSection
import com.example.ui.components.ToolLauncherController
import com.example.ui.components.sortPdfList
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.PocketBounceIconButton
import com.example.ui.theme.PocketMotionSpecs
import com.example.ui.theme.PocketOutlinedActionButton
import com.example.ui.theme.PocketTonalActionButton
import com.example.ui.theme.SketchDivider
import com.example.ui.theme.SubtleEntranceBox
import com.example.ui.theme.pocketPressScale
import com.example.ui.theme.rememberPrefersReducedMotion

private enum class FileFilterCategory {
  ALL,
  FAVORITES,
  OFFICE,
  TEXT,
  IMAGES,
  SCANNED,
  CONVERTED,
  LOCKED,
}

@Composable
fun FilesScreen(
  pdfs: List<ManagedPdfEntity>,
  toolController: ToolLauncherController,
  renderThumbnail: suspend (ManagedPdfEntity) -> Bitmap?,
  checkEncrypted: suspend (ManagedPdfEntity) -> Boolean,
  onOpenPdf: (Long) -> Unit,
  onOpenSettings: () -> Unit,
  onMergeSelected: (List<ManagedPdfEntity>, String) -> Unit,
  onDeleteSelected: (List<ManagedPdfEntity>) -> Unit,
  onDeletePdf: (ManagedPdfEntity) -> Unit,
  unreadNotificationCount: Int = 0,
  onOpenNotifications: (() -> Unit)? = null,
  storageAccessStatus: StorageAccessStatus? = null,
  onRequestStorageAccess: (() -> Unit)? = null,
  onSyncConnectedFolder: (() -> Unit)? = null,
  onToggleFavorite: ((ManagedPdfEntity) -> Unit)? = null,
  onConvertToPdf: ((ManagedPdfEntity) -> Unit)? = null,
) {
  val strings = LocalAppStrings.current
  val reducedMotion = rememberPrefersReducedMotion()
  var query by remember { mutableStateOf("") }
  var filter by remember { mutableStateOf(FileFilterCategory.ALL) }
  var sortOrder by remember { mutableStateOf(PdfSortOrder.NEWEST) }
  var showSortMenu by remember { mutableStateOf(false) }
  var isSelectionMode by remember { mutableStateOf(false) }
  val selectedIds = remember { mutableStateListOf<Long>() }
  var hasEntered by remember { mutableStateOf(false) }
  LaunchedEffect(Unit) { hasEntered = true }

  val filteredPdfs =
    remember(pdfs, query, filter, sortOrder) {
      val byCategory =
        when (filter) {
          FileFilterCategory.ALL -> pdfs
          FileFilterCategory.FAVORITES -> pdfs.filter { it.isFavorite }
          FileFilterCategory.OFFICE ->
            pdfs.filter {
              DocumentFormat.fromManagedEntity(it).family in setOf(
                DocumentFamily.WORD,
                DocumentFamily.SPREADSHEET,
                DocumentFamily.PRESENTATION,
                DocumentFamily.OPENDOCUMENT,
              )
            }
          FileFilterCategory.TEXT ->
            pdfs.filter { DocumentFormat.fromManagedEntity(it).family == DocumentFamily.TEXT }
          FileFilterCategory.IMAGES ->
            pdfs.filter { DocumentFormat.fromManagedEntity(it).family == DocumentFamily.IMAGE }
          FileFilterCategory.SCANNED ->
            pdfs.filter {
              it.displayName.contains("Scan", ignoreCase = true) ||
                it.displayName.contains("IDCard", ignoreCase = true)
            }
          FileFilterCategory.CONVERTED ->
            pdfs.filter {
              it.displayName.contains("Images", ignoreCase = true) ||
                it.displayName.contains("compressed", ignoreCase = true) ||
                it.displayName.contains("Merged", ignoreCase = true) ||
                it.displayName.contains("split", ignoreCase = true)
            }
          FileFilterCategory.LOCKED ->
            pdfs.filter { it.displayName.contains("locked", ignoreCase = true) }
        }
      val bySearch =
        if (query.isBlank()) byCategory
        else byCategory.filter { it.displayName.contains(query, ignoreCase = true) }
      sortPdfList(bySearch, sortOrder)
    }

  Box(
    modifier = Modifier.fillMaxSize().imePadding(),
    contentAlignment = Alignment.TopCenter,
  ) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 680.dp).testTag("files_screen_list"),
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      // Top Header
      item(key = "files_header") {
        SubtleEntranceBox(visible = hasEntered, delayMillis = 0) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(
              text = strings.files,
              style = MaterialTheme.typography.headlineMedium,
              fontWeight = FontWeight.Bold,
            )
            PocketStatusPill(
              text = "${filteredPdfs.size}",
              containerColor = MaterialTheme.colorScheme.primaryContainer,
              contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            )
          }
          Row(verticalAlignment = Alignment.CenterVertically) {
            PocketBounceIconButton(
              onClick = {
                isSelectionMode = !isSelectionMode
                if (!isSelectionMode) selectedIds.clear()
              },
              modifier = Modifier.size(48.dp).testTag("files_multiselect_button"),
            ) {
              val selectionTint by
                animateColorAsState(
                  targetValue =
                    if (isSelectionMode) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurface,
                  animationSpec = tween(PocketMotionSpecs.duration(180, reducedMotion)),
                  label = "files_select_tint",
                )
              Icon(
                Icons.Rounded.Checklist,
                contentDescription = "Select files",
                tint = selectionTint,
              )
            }
            Box {
              PocketBounceIconButton(
                onClick = { showSortMenu = true },
                modifier = Modifier.size(48.dp).testTag("files_sort_button"),
              ) {
                Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = strings.sortBy)
              }
              DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                DropdownMenuItem(
                  text = { Text(strings.sortNewest) },
                  onClick = {
                    sortOrder = PdfSortOrder.NEWEST
                    showSortMenu = false
                  },
                )
                DropdownMenuItem(
                  text = { Text(strings.sortOldest) },
                  onClick = {
                    sortOrder = PdfSortOrder.OLDEST
                    showSortMenu = false
                  },
                )
                DropdownMenuItem(
                  text = { Text(strings.sortName) },
                  onClick = {
                    sortOrder = PdfSortOrder.NAME_ASC
                    showSortMenu = false
                  },
                )
                DropdownMenuItem(
                  text = { Text(strings.sortSize) },
                  onClick = {
                    sortOrder = PdfSortOrder.SIZE_DESC
                    showSortMenu = false
                  },
                )
                DropdownMenuItem(
                  text = { Text(strings.sortType) },
                  onClick = {
                    sortOrder = PdfSortOrder.TYPE_ASC
                    showSortMenu = false
                  },
                )
              }
            }
            if (onOpenNotifications != null) {
              Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                PocketBounceIconButton(
                  onClick = onOpenNotifications,
                  modifier = Modifier.size(48.dp).testTag("files_notifications_button"),
                ) {
                  Icon(
                    imageVector =
                      if (unreadNotificationCount > 0) Icons.Rounded.NotificationsActive
                      else Icons.Outlined.Notifications,
                    contentDescription =
                      if (unreadNotificationCount > 0) {
                        "Notifications, $unreadNotificationCount unread"
                      } else {
                        "Notifications"
                      },
                    tint =
                      if (unreadNotificationCount > 0) Color(0xFF4F46E5)
                      else MaterialTheme.colorScheme.onSurface,
                  )
                }
                if (unreadNotificationCount > 0) {
                  Box(
                    modifier =
                      Modifier.align(Alignment.TopEnd)
                        .padding(top = 6.dp, end = 6.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF7C3AED))
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                        .testTag("files_notifications_badge"),
                    contentAlignment = Alignment.Center,
                  ) {
                    Text(
                      text = if (unreadNotificationCount > 99) "99+" else "$unreadNotificationCount",
                      color = Color.White,
                      style = MaterialTheme.typography.labelSmall,
                      fontWeight = FontWeight.Bold,
                    )
                  }
                }
              }
            }
            PocketBounceIconButton(
              onClick = onOpenSettings,
              modifier = Modifier.size(48.dp).testTag("files_settings_button"),
            ) {
              Icon(Icons.Outlined.Settings, contentDescription = strings.settings)
            }
          }
        }
        }
      }

      // Search Input with clear action
      item(key = "files_search") {
        SubtleEntranceBox(visible = hasEntered, delayMillis = 40) {
          PocketInlineSearchBar(
            query = query,
            onQueryChange = { query = it },
            placeholder = strings.searchPdfs,
            testTag = "search_pdfs_input",
          )
        }
      }

      // Category Filter Chips
      item(key = "files_filters") {
        SubtleEntranceBox(visible = hasEntered, delayMillis = 75) {
          val categories =
            remember(strings) {
              listOf(
                FileFilterCategory.ALL to strings.filterAll,
                FileFilterCategory.FAVORITES to "Favorites",
                FileFilterCategory.OFFICE to "Office & ODF",
                FileFilterCategory.TEXT to "Text & Web",
                FileFilterCategory.IMAGES to "Images",
                FileFilterCategory.SCANNED to strings.filterScanned,
                FileFilterCategory.CONVERTED to strings.filterConverted,
                FileFilterCategory.LOCKED to strings.filterLocked,
              )
            }
          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(categories, key = { (cat, _) -> cat.name }) { (cat, label) ->
              val chipInteraction = remember { MutableInteractionSource() }
              FilterChip(
                selected = filter == cat,
                onClick = { filter = cat },
                interactionSource = chipInteraction,
                label = { Text(label) },
                modifier = Modifier.pocketPressScale(chipInteraction, reducedMotion = reducedMotion),
              )
            }
          }
        }
      }

      // Quick Library Actions
      item(key = "files_quick_actions") {
        SubtleEntranceBox(visible = hasEntered, delayMillis = 105) {
        val inkBorder = BorderStroke(1.3.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
        val btnColors =
          ButtonDefaults.filledTonalButtonColors(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
          )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          item {
            PocketTonalActionButton(
              onClick = { toolController.triggerTool(PdfToolAction.IMPORT_PDF) },
              text = strings.importPdf,
              idleIcon = Icons.Rounded.FolderOpen,
              border = inkBorder,
              colors = btnColors,
              modifier = Modifier.testTag("import_pdf_button"),
            )
          }
          item {
            PocketTonalActionButton(
              onClick = { toolController.triggerTool(PdfToolAction.SMART_SCAN) },
              text = strings.smartScan,
              idleIcon = Icons.Rounded.DocumentScanner,
              border = inkBorder,
              colors = btnColors,
              modifier = Modifier.testTag("scan_document_button"),
            )
          }
          item {
            PocketTonalActionButton(
              onClick = { toolController.triggerTool(PdfToolAction.IMAGE_TO_PDF) },
              text = strings.imageToPdf,
              idleIcon = Icons.Rounded.AddPhotoAlternate,
              border = inkBorder,
              colors = btnColors,
              modifier = Modifier.testTag("images_to_pdf_button"),
            )
          }
          if (storageAccessStatus?.hasStoragePermission == true && onSyncConnectedFolder != null) {
            item {
              PocketTonalActionButton(
                onClick = onSyncConnectedFolder,
                text = "Sync Folder",
                idleIcon = Icons.Rounded.FolderOpen,
                border = inkBorder,
                colors = btnColors,
                modifier = Modifier.testTag("files_sync_folder_button"),
              )
            }
          }
        }
        }
      }

      if (storageAccessStatus != null && !storageAccessStatus.hasStoragePermission && onRequestStorageAccess != null) {
        item(key = "files_storage_access_prompt") {
          SubtleEntranceBox(visible = hasEntered, delayMillis = 120) {
            StorageAccessStatusSection(
              status = storageAccessStatus,
              onRequestStorageAccess = onRequestStorageAccess,
              modifier = Modifier.testTag("files_storage_access_card"),
            )
          }
        }
      }

      item(key = "files_divider") { SketchDivider(seed = 21) }

      item {
        AnimatedVisibility(
          visible = isSelectionMode,
          enter = PocketMotionSpecs.panelEnter(reducedMotion),
          exit = PocketMotionSpecs.panelExit(reducedMotion),
        ) {
          val selectedSnapshot = selectedIds.toList()
          val selectedPdfs =
            remember(pdfs, selectedSnapshot) {
              if (selectedSnapshot.isEmpty()) emptyList()
              else {
                val idSet = selectedSnapshot.toHashSet()
                pdfs.filter { it.id in idSet }
              }
            }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "${selectedPdfs.size} ${strings.selectedLabel}",
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
              modifier = Modifier.weight(1f),
            )
            PocketTonalActionButton(
              enabled = selectedPdfs.size >= 2,
              onClick = {
                onMergeSelected(selectedPdfs, "Merged_${System.currentTimeMillis() / 1000}")
                isSelectionMode = false
                selectedIds.clear()
              },
              text = strings.mergePdf,
              idleIcon = Icons.Rounded.CallMerge,
            )
            PocketOutlinedActionButton(
              enabled = selectedPdfs.isNotEmpty(),
              border = BorderStroke(1.3.dp, MaterialTheme.colorScheme.outline),
              onClick = {
                onDeleteSelected(selectedPdfs)
                isSelectionMode = false
                selectedIds.clear()
              },
              text = strings.delete,
              idleIcon = Icons.Rounded.DeleteOutline,
            )
            TextButton(
              onClick = {
                isSelectionMode = false
                selectedIds.clear()
              }
            ) {
              Text(strings.done)
            }
          }
        }
      }

      if (filteredPdfs.isEmpty()) {
        item(key = "files_empty_state") {
          val emptyMode =
            when {
              pdfs.isEmpty() -> 0
              query.isNotBlank() -> 1
              else -> 2
            }
          AnimatedContent(
            targetState = emptyMode,
            transitionSpec = { PocketMotionSpecs.contentSwapTransform(reducedMotion) },
            label = "files_empty_swap",
          ) { mode ->
            when (mode) {
              0 -> {
                PocketEmptyStateCard(
                  icon = Icons.Rounded.PictureAsPdf,
                  title = "No Documents Yet",
                  subtitle = strings.noPdfsYet,
                  primaryCtaText = strings.importPdf,
                  primaryCtaIcon = Icons.Rounded.FolderOpen,
                  onPrimaryCta = { toolController.triggerTool(PdfToolAction.IMPORT_PDF) },
                  secondaryCtaText = strings.smartScan,
                  secondaryCtaIcon = Icons.Rounded.DocumentScanner,
                  onSecondaryCta = { toolController.triggerTool(PdfToolAction.SMART_SCAN) },
                  seed = 99,
                )
              }
              1 -> {
                PocketEmptyStateCard(
                  icon = Icons.Rounded.SearchOff,
                  title = "No Files Match \"$query\"",
                  subtitle = "Clear your search or switch to All files to see everything.",
                  primaryCtaText = "Clear Search",
                  primaryCtaIcon = Icons.Rounded.Close,
                  onPrimaryCta = { query = "" },
                  seed = 101,
                )
              }
              else -> {
                PocketEmptyStateCard(
                  icon = Icons.Rounded.FilterAltOff,
                  title = "Nothing in This Category",
                  subtitle = "No documents match the selected category filter.",
                  primaryCtaText = strings.filterAll,
                  primaryCtaIcon = Icons.Rounded.FolderOpen,
                  onPrimaryCta = { filter = FileFilterCategory.ALL },
                  seed = 102,
                )
              }
            }
          }
        }
      } else {
        items(filteredPdfs, key = { it.id }) { pdf ->
          val checked = pdf.id in selectedIds
          PdfDocumentRowCard(
            pdf = pdf,
            isSelectionMode = isSelectionMode,
            isSelected = checked,
            renderThumbnail = renderThumbnail,
            checkEncrypted = checkEncrypted,
            onClick = {
              if (isSelectionMode) {
                if (checked) selectedIds.remove(pdf.id) else selectedIds.add(pdf.id)
              } else {
                onOpenPdf(pdf.id)
              }
            },
            onRunToolForPdf = { tool, target -> toolController.triggerToolForPdf(tool, target) },
            onRename = { target -> toolController.startRenamePdf(target) },
            onExport = { target -> toolController.exportPdf(target) },
            onDelete = onDeletePdf,
            onToggleFavorite = onToggleFavorite,
            onConvertToPdf = onConvertToPdf,
            modifier = Modifier.animateItem(),
          )
        }
      }
    }
  }
}
