package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.CallMerge
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.Surface
import androidx.compose.ui.unit.dp
import com.example.backup.BackupOperationProgress
import com.example.backup.CloudAccountState
import com.example.backup.CloudBackupSettings
import com.example.data.ManagedPdfEntity
import com.example.document.DocumentFormat
import com.example.ui.components.HomeCloudBackupCard
import com.example.ui.components.PdfDocumentRowCard
import com.example.ui.components.PocketStatusPill
import com.example.ui.components.PdfSortOrder
import com.example.ui.components.PdfToolAction
import com.example.ui.components.PocketEmptyStateCard
import com.example.ui.components.PocketInlineSearchBar
import com.example.ui.components.PocketSectionHeader
import com.example.ui.components.SketchToolBadgeIcon
import com.example.ui.components.SmartInAppUpdateCard
import com.example.ui.components.ToolLauncherController
import com.example.ui.components.sortPdfList
import com.example.ui.screens.bookmaker.BookMakerHeroArtBadge
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalPocketThemeIdentity
import com.example.ui.theme.PocketActionButton
import com.example.ui.theme.PocketBounceIconButton
import com.example.ui.theme.PocketMotionSpecs
import com.example.ui.theme.PocketOutlinedActionButton
import com.example.ui.theme.PocketTonalActionButton
import com.example.ui.theme.SketchCard
import com.example.ui.theme.SketchDivider
import com.example.ui.theme.SubtleEntranceBox
import com.example.ui.theme.pocketPressScale
import com.example.ui.theme.rememberPrefersReducedMotion
import com.example.update.InAppUpdateUiState

@Suppress("UNUSED_PARAMETER")
@Composable
fun HomeScreen(
  pdfs: List<ManagedPdfEntity>,
  isOnline: Boolean,
  toolController: ToolLauncherController,
  renderThumbnail: suspend (ManagedPdfEntity) -> Bitmap?,
  checkEncrypted: suspend (ManagedPdfEntity) -> Boolean,
  onOpenPdf: (Long) -> Unit,
  onOpenSettings: () -> Unit,
  onOpenRewards: () -> Unit = {},
  inAppUpdateState: InAppUpdateUiState = InAppUpdateUiState.Hidden,
  onStartInAppUpdate: () -> Unit = {},
  onDismissOptionalUpdate: () -> Unit = {},
  onCompleteFlexibleUpdate: () -> Unit = {},
  onRetryUpdateCheck: () -> Unit = {},
  onMergeSelected: (List<ManagedPdfEntity>, String) -> Unit,
  onDeleteSelected: (List<ManagedPdfEntity>) -> Unit,
  onDeletePdf: (ManagedPdfEntity) -> Unit,
  unreadNotificationCount: Int = 0,
  onOpenNotifications: (() -> Unit)? = null,
  onToggleFavorite: ((ManagedPdfEntity) -> Unit)? = null,
  onConvertToPdf: ((ManagedPdfEntity) -> Unit)? = null,
  onViewUpdateChangelog: ((Int) -> Unit)? = null,
  cloudAccountState: CloudAccountState = CloudAccountState.SignedOut,
  cloudBackupSettings: CloudBackupSettings = CloudBackupSettings(),
  cloudBackupProgress: BackupOperationProgress = BackupOperationProgress.Idle,
  onOpenCloudBackup: (() -> Unit)? = null,
  onCloudBackupNow: (() -> Unit)? = null,
  onCloudBackupRestore: (() -> Unit)? = null,
  onDismissCloudBackupReminder: (() -> Unit)? = null,
) {
  val strings = LocalAppStrings.current
  val reducedMotion = rememberPrefersReducedMotion()
  var isSearchOpen by remember { mutableStateOf(false) }
  var searchQuery by remember { mutableStateOf("") }
  var sortOrder by remember { mutableStateOf(PdfSortOrder.NEWEST) }
  var showSortMenu by remember { mutableStateOf(false) }
  var isSelectionMode by remember { mutableStateOf(false) }
  val selectedIds = remember { mutableStateListOf<Long>() }
  var hasEntered by remember { mutableStateOf(false) }
  LaunchedEffect(Unit) { hasEntered = true }

  val recentDocuments =
    remember(pdfs) {
      pdfs
        .filter { it.lastOpenedAtMs > 0L }
        .sortedByDescending { it.lastOpenedAtMs }
        .take(5)
    }

  val filteredPdfs =
    remember(pdfs, searchQuery, sortOrder) {
      val searched =
        if (searchQuery.isBlank()) pdfs
        else pdfs.filter { it.displayName.contains(searchQuery, ignoreCase = true) }
      sortPdfList(searched, sortOrder)
    }

  val quickTools =
    remember(strings) {
      listOf(
        PdfToolAction.IMAGE_TO_PDF to strings.imageToPdf,
        PdfToolAction.SMART_SCAN to strings.smartScan,
        PdfToolAction.IMPORT_PDF to strings.importPdf,
        PdfToolAction.COMPRESS to strings.compress,
        PdfToolAction.PDF_TO_JPG to strings.pdfToJpg,
        PdfToolAction.MERGE_PDF to strings.mergePdf,
        PdfToolAction.DOCX_TO_PDF to strings.docxToPdf,
        PdfToolAction.MORE to strings.more,
      )
    }

  Box(
    modifier = Modifier.fillMaxSize().imePadding(),
    contentAlignment = Alignment.TopCenter,
  ) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 680.dp).testTag("home_screen_list"),
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      // Top Bar: Brand Header + Rewards, Search & Settings
      item {
        Row(
          modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = strings.home,
              style = MaterialTheme.typography.headlineMedium,
              fontWeight = FontWeight.Bold,
            )
            if (pdfs.isNotEmpty()) {
              Text(
                text = "${pdfs.size} document${if (pdfs.size == 1) "" else "s"} in workspace",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
          Row(verticalAlignment = Alignment.CenterVertically) {
            if (onOpenNotifications != null) {
              Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                PocketBounceIconButton(
                  onClick = onOpenNotifications,
                  modifier = Modifier.size(48.dp).testTag("home_notifications_button"),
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
                      if (unreadNotificationCount > 0) androidx.compose.ui.graphics.Color(0xFF4F46E5)
                      else MaterialTheme.colorScheme.onSurface,
                  )
                }
                if (unreadNotificationCount > 0) {
                  Box(
                    modifier =
                      Modifier.align(Alignment.TopEnd)
                        .padding(top = 6.dp, end = 6.dp)
                        .clip(CircleShape)
                        .background(androidx.compose.ui.graphics.Color(0xFF7C3AED))
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                        .testTag("home_notifications_badge"),
                    contentAlignment = Alignment.Center,
                  ) {
                    Text(
                      text = if (unreadNotificationCount > 99) "99+" else "$unreadNotificationCount",
                      color = androidx.compose.ui.graphics.Color.White,
                      style = MaterialTheme.typography.labelSmall,
                      fontWeight = FontWeight.Bold,
                    )
                  }
                }
              }
            }
            PocketBounceIconButton(
              onClick = onOpenRewards,
              modifier = Modifier.size(48.dp).testTag("home_rewards_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.CardGiftcard,
                contentDescription = "Rewards Center",
                tint = MaterialTheme.colorScheme.primary,
              )
            }
            PocketBounceIconButton(
              onClick = {
                isSearchOpen = !isSearchOpen
                if (!isSearchOpen) searchQuery = ""
              },
              modifier = Modifier.size(48.dp).testTag("home_search_button"),
            ) {
              AnimatedContent(
                targetState = isSearchOpen,
                transitionSpec = { PocketMotionSpecs.iconMorphTransform(reducedMotion) },
                label = "home_search_icon_morph",
              ) { open ->
                Icon(
                  imageVector = if (open) Icons.Rounded.Close else Icons.Rounded.Search,
                  contentDescription = strings.searchPdfs,
                )
              }
            }
            PocketBounceIconButton(
              onClick = onOpenSettings,
              modifier = Modifier.size(48.dp).testTag("home_settings_button"),
            ) {
              Icon(
                imageVector = Icons.Outlined.Settings,
                contentDescription = strings.settings,
              )
            }
          }
        }
      }

      // Expandable Search Field
      item {
        AnimatedVisibility(
          visible = isSearchOpen,
          enter = PocketMotionSpecs.panelEnter(reducedMotion),
          exit = PocketMotionSpecs.panelExit(reducedMotion),
        ) {
          PocketInlineSearchBar(
            query = searchQuery,
            onQueryChange = { searchQuery = it },
            placeholder = strings.searchPdfs,
            testTag = "home_search_input",
            modifier = Modifier.padding(bottom = 4.dp),
          )
        }
      }

      // Smart Google Play In-App Update Notification Card (hidden unless available/active)
      item {
        SmartInAppUpdateCard(
          state = inAppUpdateState,
          onUpdateNow = onStartInAppUpdate,
          onLater = onDismissOptionalUpdate,
          onRestartToInstall = onCompleteFlexibleUpdate,
          onRetryCheck = onRetryUpdateCheck,
          onViewChangelog = onViewUpdateChangelog,
        )
      }

      // Featured Studios Row: Edit PDF & Book Maker Studio side-by-side Bento cards
      item {
        SubtleEntranceBox(visible = hasEntered, delayMillis = 25) {
          Row(
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            HomeEditPdfHeroCard(
              title = strings.editPdf,
              modifier = Modifier.weight(1f).fillMaxHeight(),
              onClick = { toolController.triggerTool(PdfToolAction.EDIT_PDF) },
            )
            HomeBookMakerHeroCard(
              title = strings.bookMaker,
              modifier = Modifier.weight(1f).fillMaxHeight(),
              onClick = { toolController.triggerTool(PdfToolAction.BOOK_MAKER) },
            )
          }
        }
      }

      // Prominent optional Google Drive Cloud Backup Card
      if (onOpenCloudBackup != null) {
        item(key = "home_cloud_backup_card") {
          SubtleEntranceBox(visible = hasEntered, delayMillis = 45) {
            HomeCloudBackupCard(
              accountState = cloudAccountState,
              settings = cloudBackupSettings,
              progress = cloudBackupProgress,
              isOnline = isOnline,
              onConnectOrManage = onOpenCloudBackup,
              onBackupNow = onCloudBackupNow ?: onOpenCloudBackup,
              onRestore = onCloudBackupRestore ?: onOpenCloudBackup,
              onDismissReminder = onDismissCloudBackupReminder ?: {},
            )
          }
        }
      }

      // 4x2 Quick Tools Grid (Immediate First-Tap Trigger)
      item {
        SubtleEntranceBox(visible = hasEntered, delayMillis = 60) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            quickTools.chunked(4).forEach { rowTools ->
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                rowTools.forEach { (action, label) ->
                  HomeQuickActionTile(
                    tool = action,
                    label = label,
                    modifier = Modifier.weight(1f),
                    onClick = { toolController.triggerTool(action) },
                  )
                }
              }
            }
          }
        }
      }

      if (recentDocuments.isNotEmpty()) {
        item(key = "home_recent_strip") {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              text = "Recent Documents",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              items(recentDocuments, key = { it.id }) { doc ->
                val fmt = DocumentFormat.fromManagedEntity(doc)
                Surface(
                  onClick = { onOpenPdf(doc.id) },
                  shape = RoundedCornerShape(12.dp),
                  color = MaterialTheme.colorScheme.surface,
                  border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                  modifier = Modifier.testTag("recent_doc_chip_${doc.id}"),
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    PocketStatusPill(
                      text = fmt.shortBadge,
                      containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f),
                      contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Text(
                      text = if (fmt.isPdf) doc.displayName.removeSuffix(".pdf") else doc.displayName,
                      style = MaterialTheme.typography.labelLarge,
                      fontWeight = FontWeight.SemiBold,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                      modifier = Modifier.widthIn(max = 150.dp),
                    )
                  }
                }
              }
            }
          }
        }
      }

      item { SketchDivider(seed = 14) }

      // All (N) Section Header with Multi-Select & Sort Controls
      item {
        PocketSectionHeader(
          title = strings.all,
          badgeText = "${filteredPdfs.size}",
          trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
              PocketBounceIconButton(
                onClick = {
                  isSelectionMode = !isSelectionMode
                  if (!isSelectionMode) selectedIds.clear()
                },
                modifier = Modifier.size(48.dp).testTag("home_multiselect_button"),
              ) {
                val selectionTint by
                  animateColorAsState(
                    targetValue =
                      if (isSelectionMode) MaterialTheme.colorScheme.primary
                      else MaterialTheme.colorScheme.onSurface,
                    animationSpec = tween(PocketMotionSpecs.duration(180, reducedMotion)),
                    label = "home_select_tint",
                  )
                Icon(
                  imageVector = Icons.Rounded.Checklist,
                  contentDescription = "Select multiple PDFs",
                  tint = selectionTint,
                )
              }
              Box {
                PocketBounceIconButton(
                  onClick = { showSortMenu = true },
                  modifier = Modifier.size(48.dp).testTag("home_sort_button"),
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
            }
          },
        )
      }

      // Batch Action Strip in Selection Mode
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
            modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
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
              colors =
                ButtonDefaults.filledTonalButtonColors(
                  containerColor = MaterialTheme.colorScheme.primaryContainer
                ),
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

      // Contextual Empty States or PDF List
      if (filteredPdfs.isEmpty()) {
        item {
          if (searchQuery.isNotBlank() && pdfs.isNotEmpty()) {
            PocketEmptyStateCard(
              icon = Icons.Rounded.SearchOff,
              title = "No matching documents",
              subtitle = "No PDFs match \"$searchQuery\". Try another name or clear the search filter.",
              primaryCtaText = "Clear Search",
              primaryCtaIcon = Icons.Rounded.Close,
              onPrimaryCta = { searchQuery = "" },
              seed = 78,
            )
          } else {
            PocketEmptyStateCard(
              icon = Icons.Rounded.PictureAsPdf,
              title = "Your PDF Workspace is Empty",
              subtitle = strings.noPdfsYet,
              primaryCtaText = strings.importPdf,
              primaryCtaIcon = Icons.Rounded.FolderOpen,
              onPrimaryCta = { toolController.triggerTool(PdfToolAction.IMPORT_PDF) },
              secondaryCtaText = strings.smartScan,
              secondaryCtaIcon = Icons.Rounded.DocumentScanner,
              onSecondaryCta = { toolController.triggerTool(PdfToolAction.SMART_SCAN) },
              seed = 77,
            )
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

@Composable
private fun HomeQuickActionTile(
  tool: PdfToolAction,
  label: String,
  modifier: Modifier = Modifier,
  onClick: () -> Unit,
) {
  val interactionSource = remember { MutableInteractionSource() }
  Column(
    modifier =
      modifier
        .pocketPressScale(interactionSource, pressedScale = 0.92f)
        .clip(MaterialTheme.shapes.small)
        .clickable(
          interactionSource = interactionSource,
          indication = ripple(),
          role = Role.Button,
          onClick = onClick,
        )
        .padding(vertical = 4.dp, horizontal = 2.dp)
        .testTag("home_quick_${tool.name.lowercase()}"),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    SketchToolBadgeIcon(tool = tool, circleSize = 54.dp)
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium,
      fontWeight = FontWeight.SemiBold,
      textAlign = TextAlign.Center,
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
private fun HomeEditPdfHeroCard(
  title: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val identity = LocalPocketThemeIdentity.current
  SketchCard(
    seed = 51,
    modifier = modifier.testTag("home_edit_pdf_hero"),
    containerColor = MaterialTheme.colorScheme.surface,
    onClick = onClick,
  ) {
    Column(
      modifier = Modifier.fillMaxSize().padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start,
      ) {
        SketchToolBadgeIcon(tool = PdfToolAction.EDIT_PDF, circleSize = 42.dp)
      }

      Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )

      Text(
        text = "Text, sign, AI fonts & pages",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )

      Spacer(Modifier.weight(1f))

      PocketActionButton(
        onClick = onClick,
        text = "Edit PDF",
        idleIcon = Icons.Rounded.EditNote,
        colors =
          ButtonDefaults.buttonColors(
            containerColor = identity.heroAccentColor,
            contentColor = identity.onHeroAccentColor,
          ),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
        modifier = Modifier.fillMaxWidth().testTag("home_edit_pdf_open_button"),
      )
    }
  }
}

@Composable
private fun HomeBookMakerHeroCard(
  title: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  SketchCard(
    seed = 59,
    modifier = modifier.testTag("home_book_maker_hero"),
    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.34f),
    onClick = onClick,
  ) {
    Column(
      modifier = Modifier.fillMaxSize().padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start,
      ) {
        BookMakerHeroArtBadge(animate = true, modifier = Modifier.size(42.dp))
      }

      Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )

      Text(
        text = "Write or scan into books",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )

      Spacer(Modifier.weight(1f))

      PocketActionButton(
        onClick = onClick,
        text = "Create",
        idleIcon = Icons.Rounded.AutoStories,
        colors =
          ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.secondary,
            contentColor = MaterialTheme.colorScheme.onSecondary,
          ),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
        modifier = Modifier.fillMaxWidth().testTag("home_book_maker_open_button"),
      )
    }
  }
}
