package com.example.ui.screens.bookmaker

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.bookmaker.BookBackgroundPattern
import com.example.bookmaker.BookCoverConfig
import com.example.bookmaker.BookCoverTemplate
import com.example.bookmaker.BookExportMode
import com.example.bookmaker.BookLayoutConfig
import com.example.bookmaker.BookMarginPreset
import com.example.bookmaker.BookOrientation
import com.example.bookmaker.BookPageSize
import com.example.bookmaker.BookProject
import com.example.bookmaker.BookThemeCatalog
import com.example.bookmaker.BookThemeSpec
import com.example.bookmaker.CoverImagePlacement
import com.example.bookmaker.ImportedFontEntry
import com.example.pdf.CompressionQuality
import com.example.ui.components.PocketStatusPill
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.PocketActionButton
import com.example.ui.theme.PocketBounceIconButton
import com.example.ui.theme.PocketNumericTextStyle
import com.example.ui.theme.PocketOutlinedActionButton
import com.example.ui.theme.PocketTonalActionButton
import com.example.ui.theme.SketchCard
import java.io.File

private enum class DesignStudioTab(val label: String) {
  THEMES("Themes"),
  COVER("Cover"),
  PAGES_FONTS("Pages & Fonts"),
  PREVIEW_EXPORT("Preview & Export"),
}

private val coverPaletteHexes =
  listOf("#1F2937", "#7C2D12", "#14532D", "#1E3A8A", "#881337", "#0F172A", "#FBF7EF")

@Composable
fun BookDesignAndPreviewScreen(
  project: BookProject,
  importedThemes: List<BookThemeSpec>,
  importedFonts: List<ImportedFontEntry>,
  exportState: BookExportUiState,
  onBackToEditor: () -> Unit,
  onApplyTheme: (BookThemeSpec) -> Unit,
  onImportThemeJsonUri: (Uri) -> Unit,
  onImportFontUri: (Uri) -> Unit,
  onUpdateMetadata: (String?, String?, String?) -> Unit,
  onUpdateCover: ((BookCoverConfig) -> BookCoverConfig) -> Unit,
  onUpdateLayout: ((BookLayoutConfig) -> BookLayoutConfig) -> Unit,
  onSetCoverImageUri: (Uri, Boolean) -> Unit,
  onSetInteriorBackgroundUri: (Uri) -> Unit,
  onExportBookPdf: (BookExportMode, CompressionQuality, Boolean) -> Unit,
  onOpenViewer: (Long) -> Unit,
) {
  val context = LocalContext.current
  var activeTab by remember { mutableStateOf(DesignStudioTab.THEMES) }
  val allThemes = remember(importedThemes) { BookThemeCatalog.builtInThemes + importedThemes }
  val activeTheme = remember(project.selectedThemeId, importedThemes) {
    BookThemeCatalog.findById(project.selectedThemeId, importedThemes)
  }
  val allFonts = remember(importedFonts) { BookThemeCatalog.builtInFontEntries + importedFonts }

  var scannedCompression by remember { mutableStateOf(CompressionQuality.MEDIUM) }
  var useProcessedScans by remember { mutableStateOf(true) }

  val coverArtPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) onSetCoverImageUri(uri, false)
    }
  val coverBgPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) onSetCoverImageUri(uri, true)
    }
  val interiorBgPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) onSetInteriorBackgroundUri(uri)
    }
  val jsonThemePicker =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) onImportThemeJsonUri(uri)
    }
  val fontPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) onImportFontUri(uri)
    }
  val safSaveLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
      val out = exportState.lastReport?.outputFile ?: return@rememberLauncherForActivityResult
      if (uri != null && out.exists()) {
        runCatching {
          context.contentResolver.openOutputStream(uri)?.use { dst ->
            out.inputStream().use { src -> src.copyTo(dst) }
          }
        }
      }
    }

  Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    Column(modifier = Modifier.fillMaxSize().widthIn(max = 760.dp)) {
      // Top Bar
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        PocketBounceIconButton(onClick = onBackToEditor, modifier = Modifier.size(48.dp).testTag("bm_design_back")) {
          Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to Content")
        }
        Column(modifier = Modifier.weight(1f)) {
          Text("Book Design & Export Studio", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
          Text(
            text = "${project.title} • Theme: ${activeTheme.name}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        PocketTonalActionButton(
          onClick = { activeTab = DesignStudioTab.PREVIEW_EXPORT },
          text = "Export",
          idleIcon = Icons.Rounded.AutoStories,
          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
          modifier = Modifier.testTag("bm_design_jump_export"),
        )
      }

      // Studio Tabs
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        DesignStudioTab.entries.forEach { tab ->
          FilterChip(
            selected = activeTab == tab,
            onClick = { activeTab = tab },
            label = { Text(tab.label) },
            modifier = Modifier.testTag("bm_design_tab_${tab.name}"),
          )
        }
      }

      LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("bm_design_body"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        when (activeTab) {
          DesignStudioTab.THEMES -> {
            item {
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Ready-Made & Imported Themes (${allThemes.size})", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                PocketOutlinedActionButton(
                  onClick = { jsonThemePicker.launch(arrayOf("application/json", "text/plain")) },
                  text = "Import JSON",
                  idleIcon = Icons.Rounded.Palette,
                  contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                )
              }
            }
            items(allThemes.size, key = { allThemes[it].id }) { idx ->
              val theme = allThemes[idx]
              val selected = theme.id == project.selectedThemeId
              val bg = parseComposeColor(theme.backgroundHex, Color.White)
              val ink = ensureReadableComposeInk(parseComposeColor(theme.textHex, Color.Black), bg)
              val head = ensureReadableComposeInk(parseComposeColor(theme.headingHex, ink), bg)
              val acc = parseComposeColor(theme.accentHex, head)
              SketchCard(
                seed = 700 + idx,
                containerColor = bg,
                strokeColor = if (selected) acc else MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth().testTag("bm_theme_card_${theme.id}"),
                onClick = { onApplyTheme(theme) },
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(14.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                  Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                      Text(theme.name, color = head, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                      PocketStatusPill(
                        text = if (theme.isCustomImported) "IMPORTED" else theme.category.uppercase(),
                        containerColor = acc.copy(alpha = 0.16f),
                        contentColor = head,
                      )
                    }
                    Text(theme.description, color = ink, style = MaterialTheme.typography.bodySmall)
                  }
                  Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                      Box(modifier = Modifier.size(14.dp).clip(CircleShape).background(head))
                      Box(modifier = Modifier.size(14.dp).clip(CircleShape).background(acc))
                    }
                    if (selected) {
                      Icon(Icons.Rounded.CheckCircle, contentDescription = "Selected theme", tint = acc, modifier = Modifier.size(20.dp))
                    }
                  }
                }
              }
            }
          }

          DesignStudioTab.COVER -> {
            item {
              SketchCard(seed = 740, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                  Text("Book Cover Designer", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)

                  OutlinedTextField(
                    value = project.title,
                    onValueChange = { onUpdateMetadata(it, null, null) },
                    label = { Text("Cover Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                  )
                  OutlinedTextField(
                    value = project.subtitle,
                    onValueChange = { onUpdateMetadata(null, it, null) },
                    label = { Text("Cover Subtitle") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                  )
                  OutlinedTextField(
                    value = project.author,
                    onValueChange = { onUpdateMetadata(null, null, it) },
                    label = { Text("Author") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                  )

                  Text("7 Cover Templates", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                  Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BookCoverTemplate.entries.forEach { tpl ->
                      FilterChip(
                        selected = project.coverConfig.template == tpl,
                        onClick = { onUpdateCover { it.copy(template = tpl) } },
                        label = { Text(tpl.label) },
                        modifier = Modifier.testTag("bm_cover_tpl_${tpl.name}"),
                      )
                    }
                  }

                  Text("Cover Background Color", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                  Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                  ) {
                    coverPaletteHexes.forEach { hex ->
                      val isSel = project.coverConfig.backgroundHex.equals(hex, ignoreCase = true)
                      Box(
                        modifier =
                          Modifier.size(48.dp)
                            .clip(CircleShape)
                            .clickable { onUpdateCover { it.copy(backgroundHex = hex) } },
                        contentAlignment = Alignment.Center,
                      ) {
                        Surface(
                          shape = CircleShape,
                          color = parseComposeColor(hex, Color.DarkGray),
                          border = BorderStroke(if (isSel) 3.dp else 1.dp, if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline),
                          modifier = Modifier.size(32.dp),
                        ) {}
                      }
                    }
                  }

                  Text("Cover Image & Placement", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PocketOutlinedActionButton(
                      onClick = { coverArtPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                      text = "Cover Artwork",
                      idleIcon = Icons.Rounded.AddPhotoAlternate,
                      modifier = Modifier.weight(1f),
                    )
                    PocketOutlinedActionButton(
                      onClick = { coverBgPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                      text = "Cover Backdrop",
                      idleIcon = Icons.Rounded.Image,
                      modifier = Modifier.weight(1f),
                    )
                  }

                  Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CoverImagePlacement.entries.forEach { pl ->
                      FilterChip(
                        selected = project.coverConfig.imagePlacement == pl,
                        onClick = { onUpdateCover { it.copy(imagePlacement = pl) } },
                        label = { Text(pl.label) },
                      )
                    }
                  }

                  Text("Title Font Size (${project.coverConfig.titleFontSizeSp.toInt()}pt)", style = MaterialTheme.typography.labelSmall)
                  Slider(
                    value = project.coverConfig.titleFontSizeSp,
                    onValueChange = { onUpdateCover { c -> c.copy(titleFontSizeSp = it) } },
                    valueRange = 18f..42f,
                  )

                  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Ornamental Frame Border", style = MaterialTheme.typography.bodySmall)
                    Switch(
                      checked = project.coverConfig.showDecorativeBorder,
                      onCheckedChange = { onUpdateCover { c -> c.copy(showDecorativeBorder = it) } },
                    )
                  }
                  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Decorative Title Emblem", style = MaterialTheme.typography.bodySmall)
                    Switch(
                      checked = project.coverConfig.showDecorativeEmblem,
                      onCheckedChange = { onUpdateCover { c -> c.copy(showDecorativeEmblem = it) } },
                    )
                  }
                }
              }
            }
          }

          DesignStudioTab.PAGES_FONTS -> {
            item {
              SketchCard(seed = 750, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Fonts (.ttf / .otf)", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                    PocketOutlinedActionButton(
                      onClick = { fontPicker.launch(arrayOf("font/ttf", "font/otf", "application/octet-stream", "*/*")) },
                      text = "Import Font",
                      idleIcon = Icons.Rounded.FontDownload,
                      contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    )
                  }

                  Text("Heading Font", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                  Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    allFonts.forEach { f ->
                      FilterChip(
                        selected = project.layoutConfig.headingFontId == f.id,
                        onClick = { onUpdateLayout { it.copy(headingFontId = f.id) } },
                        label = { Text(f.displayName) },
                      )
                    }
                  }

                  Text("Body Font", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                  Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    allFonts.forEach { f ->
                      FilterChip(
                        selected = project.layoutConfig.bodyFontId == f.id,
                        onClick = { onUpdateLayout { it.copy(bodyFontId = f.id) } },
                        label = { Text(f.displayName) },
                      )
                    }
                  }

                  Text("Interior Page Background Pattern", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                  Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BookBackgroundPattern.entries.forEach { pat ->
                      FilterChip(
                        selected = project.layoutConfig.interiorBackgroundPattern == pat,
                        onClick = {
                          if (pat == BookBackgroundPattern.CUSTOM_IMAGE && project.layoutConfig.interiorBackgroundImagePath == null) {
                            interiorBgPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                          } else {
                            onUpdateLayout { it.copy(interiorBackgroundPattern = pat) }
                          }
                        },
                        label = { Text(pat.label) },
                      )
                    }
                  }
                  PocketOutlinedActionButton(
                    onClick = { interiorBgPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    text = "Pick Custom Page Background Image",
                    idleIcon = Icons.Rounded.Image,
                  )

                  Text("Page Size & Orientation", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                  Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BookPageSize.entries.forEach { sz ->
                      FilterChip(
                        selected = project.layoutConfig.pageSize == sz,
                        onClick = { onUpdateLayout { it.copy(pageSize = sz) } },
                        label = { Text(sz.label) },
                      )
                    }
                  }
                  Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BookOrientation.entries.forEach { ori ->
                      FilterChip(
                        selected = project.layoutConfig.orientation == ori,
                        onClick = { onUpdateLayout { it.copy(orientation = ori) } },
                        label = { Text(ori.label) },
                      )
                    }
                  }

                  Text("Margins", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                  Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BookMarginPreset.entries.forEach { mp ->
                      FilterChip(
                        selected = project.layoutConfig.marginPreset == mp,
                        onClick = { onUpdateLayout { it.copy(marginPreset = mp) } },
                        label = { Text(mp.label) },
                      )
                    }
                  }

                  Text("Body Font Size (${project.layoutConfig.bodyFontSizeSp.toInt()}pt)", style = MaterialTheme.typography.labelSmall)
                  Slider(
                    value = project.layoutConfig.bodyFontSizeSp,
                    onValueChange = { onUpdateLayout { l -> l.copy(bodyFontSizeSp = it) } },
                    valueRange = 10f..20f,
                  )
                  Text("Line Spacing (${String.format("%.2f", project.layoutConfig.lineSpacingMultiplier)}x)", style = MaterialTheme.typography.labelSmall)
                  Slider(
                    value = project.layoutConfig.lineSpacingMultiplier,
                    onValueChange = { onUpdateLayout { l -> l.copy(lineSpacingMultiplier = it) } },
                    valueRange = 1.05f..2.0f,
                  )

                  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Include Table of Contents", style = MaterialTheme.typography.bodySmall)
                    Switch(
                      checked = project.layoutConfig.includeTableOfContents,
                      onCheckedChange = { onUpdateLayout { l -> l.copy(includeTableOfContents = it) } },
                    )
                  }
                  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Show Page Numbers", style = MaterialTheme.typography.bodySmall)
                    Switch(
                      checked = project.layoutConfig.showPageNumbers,
                      onCheckedChange = { onUpdateLayout { l -> l.copy(showPageNumbers = it) } },
                    )
                  }
                  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Show Running Header", style = MaterialTheme.typography.bodySmall)
                    Switch(
                      checked = project.layoutConfig.showHeaders,
                      onCheckedChange = { onUpdateLayout { l -> l.copy(showHeaders = it) } },
                    )
                  }
                  if (project.layoutConfig.showHeaders) {
                    OutlinedTextField(
                      value = project.layoutConfig.headerText,
                      onValueChange = { onUpdateLayout { l -> l.copy(headerText = it) } },
                      label = { Text("Custom Header (Defaults to Book Title)") },
                      singleLine = true,
                      modifier = Modifier.fillMaxWidth(),
                    )
                  }
                  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Show Footer Note", style = MaterialTheme.typography.bodySmall)
                    Switch(
                      checked = project.layoutConfig.showFooters,
                      onCheckedChange = { onUpdateLayout { l -> l.copy(showFooters = it) } },
                    )
                  }
                  if (project.layoutConfig.showFooters) {
                    OutlinedTextField(
                      value = project.layoutConfig.footerText,
                      onValueChange = { onUpdateLayout { l -> l.copy(footerText = it) } },
                      label = { Text("Footer Text") },
                      singleLine = true,
                      modifier = Modifier.fillMaxWidth(),
                    )
                  }
                }
              }
            }
          }

          DesignStudioTab.PREVIEW_EXPORT -> {
            item {
              SketchCard(seed = 760, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Flip-Book Preview", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                    PocketOutlinedActionButton(
                      onClick = onBackToEditor,
                      text = "Edit Chapters",
                      idleIcon = Icons.Rounded.Edit,
                      contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    )
                  }
                  BookFlipPreviewStage(
                    project = project,
                    theme = activeTheme,
                    importedFonts = importedFonts,
                  )
                }
              }
            }

            // Export Mode B — Editable Text Book PDF
            item {
              SketchCard(
                seed = 761,
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PocketStatusPill(
                      text = "SELECTABLE TEXT",
                      containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                      contentColor = MaterialTheme.colorScheme.primary,
                    )
                    Text(BookExportMode.EDITABLE_TEXT_BOOK_PDF.title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                  }
                  Text(BookExportMode.EDITABLE_TEXT_BOOK_PDF.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  PocketActionButton(
                    onClick = { onExportBookPdf(BookExportMode.EDITABLE_TEXT_BOOK_PDF, CompressionQuality.HIGH, true) },
                    text = "Export Editable Text Book PDF",
                    idleIcon = Icons.Rounded.PictureAsPdf,
                    enabled = !exportState.isExporting,
                    modifier = Modifier.fillMaxWidth().testTag("bm_export_editable_btn"),
                  )
                }
              }
            }

            // Export Mode A — Original Scanned PDF (if scanned pages exist)
            if (project.scannedPages.isNotEmpty()) {
              item {
                SketchCard(
                  seed = 762,
                  containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                      PocketStatusPill(
                        text = "IMAGE-BASED PDF",
                        containerColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f),
                        contentColor = MaterialTheme.colorScheme.secondary,
                      )
                      Text(BookExportMode.ORIGINAL_SCANNED_PDF.title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                    }
                    Text(BookExportMode.ORIGINAL_SCANNED_PDF.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                      Text("Use Preprocessed Clean Scans", style = MaterialTheme.typography.bodySmall)
                      Switch(checked = useProcessedScans, onCheckedChange = { useProcessedScans = it })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                      CompressionQuality.entries.forEach { q ->
                        FilterChip(
                          selected = scannedCompression == q,
                          onClick = { scannedCompression = q },
                          label = { Text("${q.label} Quality") },
                        )
                      }
                    }
                    PocketTonalActionButton(
                      onClick = { onExportBookPdf(BookExportMode.ORIGINAL_SCANNED_PDF, scannedCompression, useProcessedScans) },
                      text = "Export Original Scanned PDF",
                      idleIcon = Icons.Rounded.PictureAsPdf,
                      enabled = !exportState.isExporting,
                      modifier = Modifier.fillMaxWidth().testTag("bm_export_scanned_btn"),
                    )
                  }
                }
              }
            }

            if (exportState.isExporting) {
              item {
                SketchCard(seed = 763, modifier = Modifier.fillMaxWidth()) {
                  Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Text(exportState.progressText, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                  }
                }
              }
            }

            exportState.lastReport?.let { report ->
              item {
                SketchCard(
                  seed = 764,
                  containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f),
                  modifier = Modifier.fillMaxWidth().testTag("bm_export_success_card"),
                ) {
                  Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                      Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = EmeraldSuccess)
                      Column {
                        Text("Book PDF Ready!", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                        Text(
                          text = "${report.outputFile.name} • ${report.pageCount} pages • ${if (report.isSelectableText) "Selectable Text" else "Image-Based"}",
                          style = PocketNumericTextStyle.copy(fontSize = MaterialTheme.typography.bodySmall.fontSize),
                        )
                      }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                      exportState.savedPdfEntity?.let { entity ->
                        PocketActionButton(
                          onClick = { onOpenViewer(entity.id) },
                          text = "Open PDF",
                          modifier = Modifier.weight(1f).testTag("bm_export_open_viewer_btn"),
                        )
                      }
                      PocketOutlinedActionButton(
                        onClick = { safSaveLauncher.launch(report.outputFile.name) },
                        text = "Save Copy",
                        idleIcon = Icons.Rounded.Download,
                        modifier = Modifier.weight(1f),
                      )
                      PocketBounceIconButton(
                        onClick = {
                          val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", report.outputFile)
                          val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "application/pdf"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                          }
                          context.startActivity(Intent.createChooser(shareIntent, "Share Book PDF"))
                        },
                        modifier = Modifier.size(48.dp),
                      ) {
                        Icon(Icons.Rounded.Share, contentDescription = "Share Book PDF")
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
  }
}
