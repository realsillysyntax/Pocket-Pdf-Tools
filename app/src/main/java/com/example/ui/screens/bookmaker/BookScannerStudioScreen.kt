package com.example.ui.screens.bookmaker

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.example.bookmaker.BookExportMode
import com.example.bookmaker.BookOcrAndAiEngine
import com.example.bookmaker.BookProject
import com.example.bookmaker.BookScanProcessor
import com.example.bookmaker.CropRectNorm
import com.example.bookmaker.ScanOcrStatus
import com.example.pdf.CompressionQuality
import com.example.pdf.ImageFilterPreset
import com.example.pdf.OcrLanguage
import com.example.pdf.OcrMode
import com.example.pdf.PhotoOcrEngine
import com.example.ui.components.PocketEmptyStateCard
import com.example.ui.components.PocketSectionHeader
import com.example.ui.theme.AiScanSweepBar
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.PocketActionButton
import com.example.ui.theme.PocketBounceIconButton
import com.example.ui.theme.PocketNumericTextStyle
import com.example.ui.theme.PocketOutlinedActionButton
import com.example.ui.theme.PocketTonalActionButton
import com.example.ui.theme.SketchCard
import java.io.File

private val scanPresets =
  listOf(
    ImageFilterPreset.ORIGINAL,
    ImageFilterPreset.CLEAN_SCAN,
    ImageFilterPreset.CLEAR_TEXT,
    ImageFilterPreset.MAGIC_COLOR,
    ImageFilterPreset.PURE_BW,
    ImageFilterPreset.SOFT_BW,
    ImageFilterPreset.GRAY,
    ImageFilterPreset.NEWSPAPER,
    ImageFilterPreset.VINTAGE,
  )

@Composable
fun BookScannerStudioScreen(
  project: BookProject,
  ocrProgress: BookOcrProgressState,
  onlineConsentGranted: Boolean,
  isOnline: Boolean,
  onBack: () -> Unit,
  onAddScanUris: (List<Uri>) -> Unit,
  onAddCameraFile: (File) -> Unit,
  onReplaceScanUri: (String, Uri) -> Unit,
  onRemovePage: (String) -> Unit,
  onMovePage: (String, Int) -> Unit,
  onUpdatePreprocess: (
    pageId: String,
    filter: ImageFilterPreset?,
    rotDelta: Int?,
    brightness: Float?,
    contrast: Float?,
    sharpness: Float?,
    denoise: Float?,
    shadowCleanup: Boolean?,
    crop: CropRectNorm?,
  ) -> Unit,
  onSelectLanguage: (String) -> Unit,
  onGrantOnlineConsent: () -> Unit,
  onRunOcrBatch: (OcrLanguage, OcrMode, Boolean) -> Unit,
  onOpenReviewStudio: () -> Unit,
  onExportOriginalScannedPdf: () -> Unit,
) {
  val context = LocalContext.current
  val orderedPages = remember(project.scannedPages) { project.scannedPages.sortedBy { it.orderIndex } }
  var selectedIdx by remember(orderedPages.size) { mutableIntStateOf(0) }
  val safeIdx = selectedIdx.coerceIn(0, (orderedPages.size - 1).coerceAtLeast(0))
  val activePage = orderedPages.getOrNull(safeIdx)

  var ocrMode by remember { mutableStateOf(OcrMode.AUTO) }
  val selectedLanguage =
    remember(project.languageCode) {
      PhotoOcrEngine.supportedLanguages.firstOrNull { it.code == project.languageCode }
        ?: PhotoOcrEngine.supportedLanguages.first()
    }
  var showLanguageMenu by remember { mutableStateOf(false) }
  var showPreprocessControls by remember { mutableStateOf(true) }
  var showCropSliders by remember { mutableStateOf(false) }
  var pendingOnlineConsentAction by remember { mutableStateOf<(() -> Unit)?>(null) }
  var replaceTargetPageId by remember { mutableStateOf<String?>(null) }
  var pendingCameraFile by remember { mutableStateOf<File?>(null) }

  val multiPhotoPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(maxItems = 30)) { uris ->
      if (uris.isNotEmpty()) onAddScanUris(uris)
    }

  val replacePhotoPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      val targetId = replaceTargetPageId
      replaceTargetPageId = null
      if (uri != null && targetId != null) {
        onReplaceScanUri(targetId, uri)
      }
    }

  val cameraLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
      val file = pendingCameraFile
      pendingCameraFile = null
      if (saved && file != null && file.exists()) {
        onAddCameraFile(file)
      }
    }

  fun launchCameraCapture() {
    val scansDir = File(context.cacheDir, "scans").apply { mkdirs() }
    val photoFile = File(scansDir, "book_scan_${System.currentTimeMillis()}.jpg")
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", photoFile)
    pendingCameraFile = photoFile
    cameraLauncher.launch(uri)
  }

  fun triggerOcrWithConsentCheck(onlyPendingOrFailed: Boolean) {
    val requiresOnline = BookOcrAndAiEngine.requiresOnlineMode(selectedLanguage, ocrMode)
    if (requiresOnline && !onlineConsentGranted) {
      pendingOnlineConsentAction = {
        onGrantOnlineConsent()
        onRunOcrBatch(selectedLanguage, ocrMode, onlyPendingOrFailed)
      }
    } else {
      onRunOcrBatch(selectedLanguage, ocrMode, onlyPendingOrFailed)
    }
  }

  Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    Column(modifier = Modifier.fillMaxSize().widthIn(max = 720.dp)) {
      // Top Bar
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        PocketBounceIconButton(onClick = onBack, modifier = Modifier.size(48.dp).testTag("bm_scanner_back")) {
          Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "${project.title} • Scan",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = "${orderedPages.size} page(s) • ${project.completedOcrCount} OCR • ${project.reviewedPageCount} reviewed",
            style = PocketNumericTextStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        if (orderedPages.isNotEmpty()) {
          PocketTonalActionButton(
            onClick = onExportOriginalScannedPdf,
            text = "Scan PDF",
            idleIcon = Icons.Rounded.PictureAsPdf,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            modifier = Modifier.testTag("bm_scanner_quick_image_pdf"),
          )
        }
      }

      LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("bm_scanner_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        // Capture / Import Toolbar
        item {
          SketchCard(seed = 501, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
              Text("Capture or Import Book Pages", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PocketActionButton(
                  onClick = ::launchCameraCapture,
                  text = "Camera",
                  idleIcon = Icons.Rounded.CameraAlt,
                  modifier = Modifier.weight(1f).testTag("bm_scanner_camera_btn"),
                )
                PocketOutlinedActionButton(
                  onClick = {
                    multiPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                  },
                  text = "Photo Picker",
                  idleIcon = Icons.Rounded.AddPhotoAlternate,
                  modifier = Modifier.weight(1f).testTag("bm_scanner_gallery_btn"),
                )
              }
              Text(
                text = "Uses Android Photo Picker & private camera cache — no storage permission needed. You can add more pages anytime.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        if (orderedPages.isEmpty()) {
          item {
            PocketEmptyStateCard(
              seed = 502,
              icon = Icons.Rounded.DocumentScanner,
              title = "Add photographs of book pages",
              subtitle = "Import multiple pages at once or shoot page by page. Next, inspect quality, apply clean scan enhancement, extract text, and review before book formatting.",
              primaryCtaText = "Camera",
              primaryCtaIcon = Icons.Rounded.CameraAlt,
              onPrimaryCta = ::launchCameraCapture,
              secondaryCtaText = "Photo Picker",
              secondaryCtaIcon = Icons.Rounded.AddPhotoAlternate,
              onSecondaryCta = {
                multiPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
              },
            )
          }
        } else {
          // Multi-Page Thumbnail Strip
          item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              PocketSectionHeader(
                title = "Scanned Pages",
                icon = Icons.Rounded.DocumentScanner,
                badgeText = "${orderedPages.size}",
              )
              Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                orderedPages.forEachIndexed { idx, pg ->
                  val isSel = idx == safeIdx
                  Surface(
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(if (isSel) 2.2.dp else 1.dp, if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                    modifier = Modifier.width(86.dp).clickable { selectedIdx = idx }.testTag("bm_scan_thumb_$idx"),
                  ) {
                    Column(modifier = Modifier.padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                      Box {
                        AsyncImage(
                          model = File(pg.processedImagePath ?: pg.originalImagePath),
                          contentDescription = "Page ${idx + 1}",
                          contentScale = ContentScale.Crop,
                          modifier = Modifier.fillMaxWidth().height(84.dp).clip(RoundedCornerShape(8.dp)),
                        )
                        if (pg.isReviewed) {
                          Icon(
                            Icons.Rounded.CheckCircle,
                            contentDescription = "Reviewed",
                            tint = EmeraldSuccess,
                            modifier = Modifier.size(18.dp).align(Alignment.TopEnd).padding(2.dp),
                          )
                        } else if (pg.qualityReport.hasIssues || pg.ocrStatus == ScanOcrStatus.FAILED) {
                          Icon(
                            Icons.Rounded.WarningAmber,
                            contentDescription = "Needs attention",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp).align(Alignment.TopEnd).padding(2.dp),
                          )
                        }
                      }
                      Text("Pg ${idx + 1}", style = PocketNumericTextStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize), fontWeight = FontWeight.Bold)
                    }
                  }
                }
              }
            }
          }

          // Selected Page Preview + Quality Diagnostics + Preprocessing
          activePage?.let { page ->
            item {
              SketchCard(seed = 505, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Text("Page ${safeIdx + 1} Inspector", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(0.dp)) {
                      PocketBounceIconButton(
                        onClick = {
                          onMovePage(page.id, -1)
                          selectedIdx = (safeIdx - 1).coerceAtLeast(0)
                        },
                        enabled = safeIdx > 0,
                        modifier = Modifier.size(48.dp),
                      ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Move page earlier", modifier = Modifier.size(18.dp))
                      }
                      PocketBounceIconButton(
                        onClick = {
                          onMovePage(page.id, 1)
                          selectedIdx = (safeIdx + 1).coerceAtMost(orderedPages.lastIndex)
                        },
                        enabled = safeIdx < orderedPages.lastIndex,
                        modifier = Modifier.size(48.dp),
                      ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Move page later", modifier = Modifier.size(18.dp))
                      }
                      PocketBounceIconButton(
                        onClick = { onUpdatePreprocess(page.id, null, 90, null, null, null, null, null, null) },
                        modifier = Modifier.size(48.dp),
                      ) {
                        Icon(Icons.AutoMirrored.Rounded.RotateRight, contentDescription = "Rotate 90 degrees", modifier = Modifier.size(18.dp))
                      }
                      PocketBounceIconButton(
                        onClick = {
                          onRemovePage(page.id)
                          selectedIdx = (safeIdx - 1).coerceAtLeast(0)
                        },
                        modifier = Modifier.size(48.dp),
                      ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove page", modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error)
                      }
                    }
                  }

                  AsyncImage(
                    model = File(page.processedImagePath ?: page.originalImagePath),
                    contentDescription = "Selected scanned page preview",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth().height(230.dp).clip(RoundedCornerShape(10.dp)),
                  )

                  // Page Quality Warning Banner (never hides issues)
                  if (page.qualityReport.hasIssues) {
                    Surface(
                      shape = RoundedCornerShape(10.dp),
                      color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                      border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                      modifier = Modifier.fillMaxWidth().testTag("bm_quality_warning_banner"),
                    ) {
                      Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                          Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                          Text("Page Quality Notice", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                        }
                        page.qualityReport.warnings.forEach { w ->
                          Text("• $w", style = MaterialTheme.typography.bodySmall)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                          TextButton(onClick = {
                            replaceTargetPageId = page.id
                            replacePhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                          }) {
                            Text("Replace Photo")
                          }
                          TextButton(onClick = { launchCameraCapture() }) {
                            Text("Take Another")
                          }
                        }
                      }
                    }
                  }

                  // Toggle Preprocess Controls & Crop
                  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                      selected = showPreprocessControls,
                      onClick = { showPreprocessControls = !showPreprocessControls },
                      leadingIcon = { Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(16.dp)) },
                      label = { Text("Filters & Enhance") },
                    )
                    FilterChip(
                      selected = showCropSliders,
                      onClick = { showCropSliders = !showCropSliders },
                      leadingIcon = { Icon(Icons.Rounded.Crop, contentDescription = null, modifier = Modifier.size(16.dp)) },
                      label = { Text("Crop Bounds") },
                    )
                  }

                  AnimatedVisibility(visible = showPreprocessControls) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                      Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                      ) {
                        scanPresets.forEach { preset ->
                          FilterChip(
                            selected = page.resolveFilterPreset() == preset,
                            onClick = { onUpdatePreprocess(page.id, preset, null, null, null, null, null, null, null) },
                            label = { Text(preset.label) },
                          )
                        }
                      }

                      Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Shadow & Uneven Lighting Cleanup", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                        Switch(
                          checked = page.shadowCleanup,
                          onCheckedChange = { onUpdatePreprocess(page.id, null, null, null, null, null, null, it, null) },
                        )
                      }

                      Text("Brightness (${page.brightness.toInt()})", style = MaterialTheme.typography.labelSmall)
                      Slider(
                        value = page.brightness,
                        onValueChange = { onUpdatePreprocess(page.id, null, null, it, null, null, null, null, null) },
                        valueRange = -50f..60f,
                      )
                      Text("Contrast (${page.contrast.toInt()})", style = MaterialTheme.typography.labelSmall)
                      Slider(
                        value = page.contrast,
                        onValueChange = { onUpdatePreprocess(page.id, null, null, null, it, null, null, null, null) },
                        valueRange = -20f..60f,
                      )
                      Text("Sharpness (${page.sharpness.toInt()})", style = MaterialTheme.typography.labelSmall)
                      Slider(
                        value = page.sharpness,
                        onValueChange = { onUpdatePreprocess(page.id, null, null, null, null, it, null, null, null) },
                        valueRange = 0f..80f,
                      )
                    }
                  }

                  AnimatedVisibility(visible = showCropSliders) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Manual Margin Crop", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        TextButton(onClick = {
                          onUpdatePreprocess(page.id, null, null, null, null, null, null, null, CropRectNorm())
                        }) {
                          Text("Reset Full Frame")
                        }
                      }
                      Text("Left ${(page.cropRect.left * 100).toInt()}% • Right ${(page.cropRect.right * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                      Slider(
                        value = page.cropRect.left,
                        onValueChange = {
                          onUpdatePreprocess(page.id, null, null, null, null, null, null, null, page.cropRect.copy(left = it.coerceAtMost(page.cropRect.right - 0.4f)))
                        },
                        valueRange = 0f..0.4f,
                      )
                      Slider(
                        value = page.cropRect.right,
                        onValueChange = {
                          onUpdatePreprocess(page.id, null, null, null, null, null, null, null, page.cropRect.copy(right = it.coerceAtLeast(page.cropRect.left + 0.4f)))
                        },
                        valueRange = 0.6f..1f,
                      )
                      Text("Top ${(page.cropRect.top * 100).toInt()}% • Bottom ${(page.cropRect.bottom * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                      Slider(
                        value = page.cropRect.top,
                        onValueChange = {
                          onUpdatePreprocess(page.id, null, null, null, null, null, null, null, page.cropRect.copy(top = it.coerceAtMost(page.cropRect.bottom - 0.4f)))
                        },
                        valueRange = 0f..0.4f,
                      )
                      Slider(
                        value = page.cropRect.bottom,
                        onValueChange = {
                          onUpdatePreprocess(page.id, null, null, null, null, null, null, null, page.cropRect.copy(bottom = it.coerceAtLeast(page.cropRect.top + 0.4f)))
                        },
                        valueRange = 0.6f..1f,
                      )
                    }
                  }
                }
              }
            }
          }

          // Language & OCR Extraction Card
          item {
            SketchCard(seed = 509, modifier = Modifier.fillMaxWidth()) {
              Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("OCR Language & AI Structure Detection", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)

                Box {
                  PocketOutlinedActionButton(
                    onClick = { showLanguageMenu = true },
                    text = "Language: ${selectedLanguage.name} (${selectedLanguage.nativeName})",
                    modifier = Modifier.fillMaxWidth().testTag("bm_ocr_lang_picker"),
                  )
                  DropdownMenu(expanded = showLanguageMenu, onDismissRequest = { showLanguageMenu = false }) {
                    PhotoOcrEngine.supportedLanguages.forEach { lang ->
                      DropdownMenuItem(
                        text = {
                          val badge = if (lang.supportsOffline) "Offline/Online" else "Online AI"
                          Text("${lang.name} (${lang.nativeName}) • $badge")
                        },
                        onClick = {
                          onSelectLanguage(lang.code)
                          showLanguageMenu = false
                        },
                      )
                    }
                  }
                }

                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  OcrMode.entries.forEach { mode ->
                    FilterChip(
                      selected = ocrMode == mode,
                      onClick = { ocrMode = mode },
                      label = { Text(mode.label) },
                    )
                  }
                }

                val willUseOnline = BookOcrAndAiEngine.requiresOnlineMode(selectedLanguage, ocrMode)
                Text(
                  text =
                    if (willUseOnline) {
                      "Online AI OCR (${if (isOnline) "Connected" else "Offline — connect to run"}): supports Bangla, Arabic RTL, Urdu RTL, mixed scripts, headings & uncertain-word detection."
                    } else {
                      "On-Device English OCR: runs 100% offline using on-device ML Kit. Bangla/non-English scripts require Online Multilingual mode."
                    },
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                AiScanSweepBar(
                  isActive = ocrProgress.isRunning,
                  label = ocrProgress.statusMessage.ifBlank { "Analyzing book page..." },
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  PocketActionButton(
                    onClick = { triggerOcrWithConsentCheck(onlyPendingOrFailed = true) },
                    text = if (project.completedOcrCount > 0) "Extract Pending" else "Extract Text & Review",
                    idleIcon = Icons.Rounded.DocumentScanner,
                    enabled = !ocrProgress.isRunning,
                    modifier = Modifier.weight(1f).testTag("bm_run_ocr_btn"),
                  )
                  if (orderedPages.any { it.ocrStatus == ScanOcrStatus.FAILED }) {
                    PocketOutlinedActionButton(
                      onClick = { triggerOcrWithConsentCheck(onlyPendingOrFailed = true) },
                      text = "Retry Failed",
                      idleIcon = Icons.Rounded.Refresh,
                      enabled = !ocrProgress.isRunning,
                      modifier = Modifier.testTag("bm_retry_failed_ocr_btn"),
                    )
                  }
                }

                if (project.completedOcrCount > 0 || orderedPages.any { it.ocrText.isNotBlank() }) {
                  PocketTonalActionButton(
                    onClick = onOpenReviewStudio,
                    text = "Open OCR Review & Correction Studio (${project.reviewedPageCount}/${orderedPages.size})",
                    modifier = Modifier.fillMaxWidth().testTag("bm_open_review_studio_btn"),
                  )
                }
              }
            }
          }
        }
      }
    }
  }

  pendingOnlineConsentAction?.let { action ->
    AlertDialog(
      onDismissRequest = { pendingOnlineConsentAction = null },
      title = { Text("Online OCR & AI Layout Permission") },
      text = {
        Text(
          "To recognize ${selectedLanguage.name}, RTL scripts, and document structure, selected book page images will be securely uploaded to the cloud AI recognizer. Originals stay saved on your device. Continue?",
        )
      },
      confirmButton = {
        PocketActionButton(
          onClick = {
            pendingOnlineConsentAction = null
            action()
          },
          text = "Allow & Extract",
        )
      },
      dismissButton = {
        TextButton(onClick = { pendingOnlineConsentAction = null }) { Text("Cancel") }
      },
    )
  }
}
