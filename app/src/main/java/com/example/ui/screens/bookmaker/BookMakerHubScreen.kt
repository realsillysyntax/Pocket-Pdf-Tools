package com.example.ui.screens.bookmaker

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.bookmaker.BookCreationMode
import com.example.bookmaker.BookProject
import com.example.bookmaker.FontImportOutcome
import com.example.bookmaker.ThemeImportOutcome
import com.example.perf.PocketDateFormatters
import com.example.ui.components.PocketEmptyStateCard
import com.example.ui.components.PocketSectionHeader
import com.example.ui.components.PocketStatusPill
import com.example.ui.theme.PocketActionButton
import com.example.ui.theme.PocketBounceIconButton
import com.example.ui.theme.PocketMotionSpecs
import com.example.ui.theme.PocketNumericTextStyle
import com.example.ui.theme.PocketOutlinedActionButton
import com.example.ui.theme.SketchCard
import com.example.ui.theme.SubtleEntranceBox
import com.example.ui.theme.rememberPrefersReducedMotion

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BookMakerHubScreen(
  hubState: BookHubUiState,
  themeCandidate: ThemeImportOutcome?,
  fontCandidate: FontImportOutcome?,
  onBack: () -> Unit,
  onStartWriteBook: (String) -> Unit,
  onStartScanBook: (String) -> Unit,
  onOpenProject: (BookProject) -> Unit,
  onRenameProject: (String, String) -> Unit,
  onDuplicateProject: (String) -> Unit,
  onDeleteProject: (String) -> Unit,
  onImportThemeJsonUri: (Uri) -> Unit,
  onConfirmSaveTheme: () -> Unit,
  onDismissThemeCandidate: () -> Unit,
  onDeleteImportedTheme: (String) -> Unit,
  onImportFontUri: (Uri) -> Unit,
  onDismissFontCandidate: () -> Unit,
  onDeleteImportedFont: (String) -> Unit,
) {
  val reducedMotion = rememberPrefersReducedMotion()
  var hasEntered by remember { mutableStateOf(false) }
  LaunchedEffect(Unit) { hasEntered = true }

  var newBookModeDialog by remember { mutableStateOf<BookCreationMode?>(null) }
  var newBookTitleDraft by remember { mutableStateOf("") }
  var renamingProject by remember { mutableStateOf<BookProject?>(null) }
  var renameText by remember { mutableStateOf("") }
  var deletingProject by remember { mutableStateOf<BookProject?>(null) }

  val jsonThemePicker =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) onImportThemeJsonUri(uri)
    }

  val fontFilePicker =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) onImportFontUri(uri)
    }

  Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 680.dp).testTag("book_maker_hub_list"),
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 36.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // Top Bar
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          PocketBounceIconButton(
            onClick = onBack,
            modifier = Modifier.size(48.dp).testTag("bm_hub_back"),
          ) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
          }
          BookMakerHeroArtBadge(animate = true, modifier = Modifier.size(44.dp))
          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Text(
                text = "Book Maker",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.CenterVertically),
              )
              PocketStatusPill(
                text = "Studio",
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.align(Alignment.CenterVertically),
              )
            }
            Text(
              text = "Write from scratch or scan pages into a designed PDF book",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      // Draft Recovery Card (Continue Draft)
      val recovery = hubState.recoveryProject
      if (recovery != null) {
        item {
          SubtleEntranceBox(visible = hasEntered, delayMillis = 20) {
            SketchCard(
              seed = 310,
              containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f),
              modifier = Modifier.fillMaxWidth().testTag("bm_continue_draft_card"),
              onClick = { onOpenProject(recovery) },
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                  modifier = Modifier.size(42.dp),
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Icon(
                      imageVector = Icons.Rounded.History,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(22.dp),
                    )
                  }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Text("Continue Draft", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                  Text(
                    text = recovery.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text =
                      if (recovery.mode == BookCreationMode.WRITE) {
                        "${recovery.chapters.size} chapter(s) • ${recovery.wordCountEstimate} words"
                      } else {
                        "${recovery.scannedPages.size} scanned page(s) • ${recovery.reviewedPageCount} reviewed"
                      },
                    style = PocketNumericTextStyle.copy(fontSize = MaterialTheme.typography.bodySmall.fontSize),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                PocketActionButton(
                  onClick = { onOpenProject(recovery) },
                  text = "Resume",
                  idleIcon = Icons.Rounded.PlayArrow,
                  modifier = Modifier.testTag("bm_resume_draft_btn"),
                )
              }
            }
          }
        }
      }

      // Option A: Write a Book
      item {
        SubtleEntranceBox(visible = hasEntered, delayMillis = 45) {
          SketchCard(
            seed = 311,
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
            modifier = Modifier.fillMaxWidth().testTag("bm_option_write_book"),
            onClick = {
              newBookTitleDraft = ""
              newBookModeDialog = BookCreationMode.WRITE
            },
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(18.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
              Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(56.dp),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(
                    imageVector = Icons.Rounded.EditNote,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(30.dp),
                  )
                }
              }
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                FlowRow(
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  PocketStatusPill(
                    text = "Option A",
                    containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                    contentColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.align(Alignment.CenterVertically),
                  )
                  Text(
                    text = "Write a Book",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.CenterVertically),
                  )
                }
                Text(
                  text = "Create your own book from scratch.",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                  text = "Chapters • Rich formatting • Headings • Images • Cover & Themes",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.primary,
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

      // Option B: Scan a Book
      item {
        SubtleEntranceBox(visible = hasEntered, delayMillis = 75) {
          SketchCard(
            seed = 312,
            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.48f),
            modifier = Modifier.fillMaxWidth().testTag("bm_option_scan_book"),
            onClick = {
              newBookTitleDraft = ""
              newBookModeDialog = BookCreationMode.SCAN
            },
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(18.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
              Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(56.dp),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(
                    imageVector = Icons.Rounded.DocumentScanner,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondary,
                    modifier = Modifier.size(28.dp),
                  )
                }
              }
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                FlowRow(
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  PocketStatusPill(
                    text = "Option B",
                    containerColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f),
                    contentColor = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.align(Alignment.CenterVertically),
                  )
                  Text(
                    text = "Scan a Book",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.CenterVertically),
                  )
                }
                Text(
                  text = "Turn photographed pages into an editable digital book.",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                  text = "Camera & Photo Picker • Crop & Clean • Offline English / Online 30+ Languages OCR • Review Studio",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.secondary,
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

      // Recent Book Projects
      item {
        PocketSectionHeader(
          title = "Recent Book Projects",
          icon = Icons.Rounded.AutoStories,
          badgeText = "${hubState.projects.size}",
          modifier = Modifier.padding(top = 6.dp),
        )
      }

      if (hubState.projects.isEmpty() && !hubState.isLoading) {
        item {
          PocketEmptyStateCard(
            seed = 315,
            icon = Icons.Rounded.AutoStories,
            title = "No book drafts yet",
            subtitle = "Pick Option A to start writing or Option B to scan physical book pages.",
            primaryCtaText = "Write a Book",
            primaryCtaIcon = Icons.Rounded.EditNote,
            onPrimaryCta = {
              newBookTitleDraft = ""
              newBookModeDialog = BookCreationMode.WRITE
            },
            secondaryCtaText = "Scan a Book",
            secondaryCtaIcon = Icons.Rounded.DocumentScanner,
            onSecondaryCta = {
              newBookTitleDraft = ""
              newBookModeDialog = BookCreationMode.SCAN
            },
          )
        }
      } else {
        items(hubState.projects, key = { it.id }) { proj ->
          var menuExpanded by remember { mutableStateOf(false) }
          SketchCard(
            seed = proj.id.hashCode(),
            modifier = Modifier.fillMaxWidth().animateItem().testTag("bm_project_card_${proj.id}"),
            onClick = { onOpenProject(proj) },
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                modifier = Modifier.size(46.dp),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(
                    imageVector = if (proj.mode == BookCreationMode.WRITE) Icons.Rounded.EditNote else Icons.Rounded.DocumentScanner,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp),
                  )
                }
              }
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(proj.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val meta =
                  if (proj.mode == BookCreationMode.WRITE) {
                    "Write • ${proj.chapters.size} ch • ${proj.wordCountEstimate} words"
                  } else {
                    "Scan • ${proj.scannedPages.size} pg • ${proj.reviewedPageCount}/${proj.scannedPages.size} reviewed"
                  }
                Text(
                  text = meta,
                  style = PocketNumericTextStyle.copy(fontSize = MaterialTheme.typography.bodySmall.fontSize),
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                val formattedUpdated =
                  remember(proj.modifiedAtMs) {
                    PocketDateFormatters.formatLocalizedDateTime(proj.modifiedAtMs)
                  }
                Text(
                  text = "Updated $formattedUpdated",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              Box {
                PocketBounceIconButton(
                  onClick = { menuExpanded = true },
                  modifier = Modifier.size(48.dp),
                ) {
                  Icon(Icons.Rounded.MoreVert, contentDescription = "Book actions")
                }
                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                  DropdownMenuItem(
                    text = { Text("Rename book") },
                    leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                    onClick = {
                      menuExpanded = false
                      renamingProject = proj
                      renameText = proj.title
                    },
                  )
                  DropdownMenuItem(
                    text = { Text("Duplicate book") },
                    leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null) },
                    onClick = {
                      menuExpanded = false
                      onDuplicateProject(proj.id)
                    },
                  )
                  HorizontalDivider()
                  DropdownMenuItem(
                    text = { Text("Delete book", color = MaterialTheme.colorScheme.error) },
                    leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                    onClick = {
                      menuExpanded = false
                      deletingProject = proj
                    },
                  )
                }
              }
            }
          }
        }
      }

      // Imported Themes & Custom Fonts Vault
      item {
        PocketSectionHeader(
          title = "Imported Themes & Fonts",
          icon = Icons.Rounded.Palette,
          modifier = Modifier.padding(top = 6.dp),
        )
      }

      item {
        SketchCard(seed = 319, modifier = Modifier.fillMaxWidth()) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              PocketOutlinedActionButton(
                onClick = { jsonThemePicker.launch(arrayOf("application/json", "text/plain")) },
                text = "Import Theme JSON",
                idleIcon = Icons.Rounded.Palette,
                modifier = Modifier.weight(1f).testTag("bm_import_theme_btn"),
              )
              PocketOutlinedActionButton(
                onClick = { fontFilePicker.launch(arrayOf("font/ttf", "font/otf", "application/x-font-ttf", "application/octet-stream", "*/*")) },
                text = "Import TTF/OTF",
                idleIcon = Icons.Rounded.FontDownload,
                modifier = Modifier.weight(1f).testTag("bm_import_font_btn"),
              )
            }

            Text(
              text = "Safe JSON themes use bookmaker_theme_v1 color/pattern keys with no scripts. Imported fonts are validated locally before use.",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            AnimatedVisibility(
              visible = hubState.importedThemes.isNotEmpty(),
              enter = PocketMotionSpecs.panelEnter(reducedMotion),
              exit = PocketMotionSpecs.panelExit(reducedMotion),
            ) {
              Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Saved Custom Themes (${hubState.importedThemes.size})", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                hubState.importedThemes.forEach { t ->
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                  ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                      Box(modifier = Modifier.size(16.dp).clip(CircleShape).background(parseComposeColor(t.backgroundHex, Color.White)))
                      Box(modifier = Modifier.size(16.dp).clip(CircleShape).background(parseComposeColor(t.accentHex, Color.Red)))
                      Text(t.name, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    }
                    PocketBounceIconButton(onClick = { onDeleteImportedTheme(t.id) }, modifier = Modifier.size(48.dp)) {
                      Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete theme", modifier = Modifier.size(18.dp))
                    }
                  }
                }
              }
            }

            AnimatedVisibility(
              visible = hubState.importedFonts.isNotEmpty(),
              enter = PocketMotionSpecs.panelEnter(reducedMotion),
              exit = PocketMotionSpecs.panelExit(reducedMotion),
            ) {
              Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Saved Custom Fonts (${hubState.importedFonts.size})", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                hubState.importedFonts.forEach { f ->
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                  ) {
                    Text("${f.displayName} (${f.format})", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    PocketBounceIconButton(onClick = { onDeleteImportedFont(f.id) }, modifier = Modifier.size(48.dp)) {
                      Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete font", modifier = Modifier.size(18.dp))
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

  // Create New Book Title Dialog
  newBookModeDialog?.let { mode ->
    AlertDialog(
      onDismissRequest = { newBookModeDialog = null },
      title = {
        Text(if (mode == BookCreationMode.WRITE) "New Written Book" else "New Scanned Book")
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            if (mode == BookCreationMode.WRITE) {
              "Enter a title for your new book. You can change the title, subtitle, and author anytime."
            } else {
              "Enter a working title for your scanned book project."
            },
            style = MaterialTheme.typography.bodySmall,
          )
          OutlinedTextField(
            value = newBookTitleDraft,
            onValueChange = { newBookTitleDraft = it },
            label = { Text("Book Title") },
            placeholder = { Text(if (mode == BookCreationMode.WRITE) "My Story" else "Scanned Book") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("bm_new_book_title_input"),
          )
        }
      },
      confirmButton = {
        PocketActionButton(
          onClick = {
            val title = newBookTitleDraft.trim().ifBlank {
              if (mode == BookCreationMode.WRITE) "Untitled Book" else "Scanned Book"
            }
            newBookModeDialog = null
            if (mode == BookCreationMode.WRITE) onStartWriteBook(title) else onStartScanBook(title)
          },
          text = "Create",
          idleIcon = Icons.Rounded.Add,
          modifier = Modifier.testTag("bm_confirm_create_book"),
        )
      },
      dismissButton = {
        TextButton(onClick = { newBookModeDialog = null }) { Text("Cancel") }
      },
    )
  }

  // Rename Dialog
  renamingProject?.let { target ->
    AlertDialog(
      onDismissRequest = { renamingProject = null },
      title = { Text("Rename Book") },
      text = {
        OutlinedTextField(
          value = renameText,
          onValueChange = { renameText = it },
          label = { Text("Book Title") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      },
      confirmButton = {
        PocketActionButton(
          onClick = {
            onRenameProject(target.id, renameText)
            renamingProject = null
          },
          text = "Save",
        )
      },
      dismissButton = { TextButton(onClick = { renamingProject = null }) { Text("Cancel") } },
    )
  }

  // Delete Confirmation Dialog
  deletingProject?.let { target ->
    AlertDialog(
      onDismissRequest = { deletingProject = null },
      title = { Text("Delete Book Project?") },
      text = { Text("\"${target.title}\" and all its draft pages will be permanently removed.") },
      confirmButton = {
        PocketActionButton(
          onClick = {
            onDeleteProject(target.id)
            deletingProject = null
          },
          text = "Delete",
        )
      },
      dismissButton = { TextButton(onClick = { deletingProject = null }) { Text("Cancel") } },
    )
  }

  // Safe Theme Import Preview / Error Dialog
  themeCandidate?.let { outcome ->
    AlertDialog(
      onDismissRequest = onDismissThemeCandidate,
      title = { Text(if (outcome is ThemeImportOutcome.Valid) "Preview Imported Theme" else "Invalid Theme File") },
      text = {
        when (outcome) {
          is ThemeImportOutcome.Invalid -> Text(outcome.error, color = MaterialTheme.colorScheme.error)
          is ThemeImportOutcome.Valid -> {
            val s = outcome.spec
            val bg = parseComposeColor(s.backgroundHex, Color.White)
            val txt = ensureReadableComposeInk(parseComposeColor(s.textHex, Color.Black), bg)
            val head = ensureReadableComposeInk(parseComposeColor(s.headingHex, txt), bg)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = bg,
                border = BorderStroke(1.5.dp, parseComposeColor(s.accentHex, head)),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                  Text(s.name, color = head, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                  Text(s.description, color = txt, style = MaterialTheme.typography.bodySmall)
                }
              }
              outcome.warnings.forEach { w ->
                Text(w, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
              }
            }
          }
        }
      },
      confirmButton = {
        if (outcome is ThemeImportOutcome.Valid) {
          PocketActionButton(onClick = onConfirmSaveTheme, text = "Save & Use Theme")
        } else {
          PocketActionButton(onClick = onDismissThemeCandidate, text = "OK")
        }
      },
      dismissButton = {
        if (outcome is ThemeImportOutcome.Valid) {
          TextButton(onClick = onDismissThemeCandidate) { Text("Cancel") }
        }
      },
    )
  }

  // Imported Font Preview / Validation Dialog
  fontCandidate?.let { outcome ->
    AlertDialog(
      onDismissRequest = onDismissFontCandidate,
      title = { Text(if (outcome is FontImportOutcome.Valid) "Font Imported Successfully" else "Invalid Font File") },
      text = {
        when (outcome) {
          is FontImportOutcome.Invalid -> Text(outcome.error, color = MaterialTheme.colorScheme.error)
          is FontImportOutcome.Valid -> {
            val previewFamily = fontFamilyForId(outcome.entry.id, listOf(outcome.entry))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Text("${outcome.entry.displayName} (${outcome.entry.format})", fontWeight = FontWeight.Bold)
              Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text(
                  text = "Aa Bb Cc — The quick brown fox • বাংলা বই • كتاب",
                  fontFamily = previewFamily,
                  style = MaterialTheme.typography.titleMedium,
                  modifier = Modifier.padding(12.dp),
                )
              }
              Text(
                text = outcome.entry.licenseAcknowledgement,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      },
      confirmButton = {
        PocketActionButton(onClick = onDismissFontCandidate, text = "Done")
      },
    )
  }
}
