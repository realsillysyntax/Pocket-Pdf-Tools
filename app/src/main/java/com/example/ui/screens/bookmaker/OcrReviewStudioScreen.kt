package com.example.ui.screens.bookmaker

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.bookmaker.BookOcrAndAiEngine
import com.example.bookmaker.BookProject
import com.example.bookmaker.ScanOcrStatus
import com.example.pdf.OcrLanguage
import com.example.pdf.OcrMode
import com.example.pdf.PhotoOcrEngine
import com.example.ui.components.PocketStatusPill
import com.example.ui.theme.AiScanSweepBar
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.PocketActionButton
import com.example.ui.theme.PocketBounceIconButton
import com.example.ui.theme.PocketNumericTextStyle
import com.example.ui.theme.PocketOutlinedActionButton
import com.example.ui.theme.SketchCard
import java.io.File

private enum class ReviewViewMode(val label: String) {
  SIDE_BY_SIDE("Compare"),
  ORIGINAL_IMAGE("Original Scan"),
  EXTRACTED_TEXT("Editable Text"),
}

@Composable
fun OcrReviewStudioScreen(
  project: BookProject,
  ocrProgress: BookOcrProgressState,
  onBackToScanner: () -> Unit,
  onUpdatePageText: (String, String) -> Unit,
  onTogglePageReviewed: (String, Boolean) -> Unit,
  onMarkAllCompletedReviewed: () -> Unit,
  onRetryPageOcr: (String, OcrLanguage, OcrMode) -> Unit,
  onReplacePageImage: (String, Uri) -> Unit,
  onProceedToDesign: () -> Unit,
) {
  val ordered = remember(project.scannedPages) { project.scannedPages.sortedBy { it.orderIndex } }
  var selectedIdx by remember(ordered.size) { mutableIntStateOf(0) }
  val safeIdx = selectedIdx.coerceIn(0, (ordered.size - 1).coerceAtLeast(0))
  val page = ordered.getOrNull(safeIdx)
  var viewMode by remember { mutableStateOf(ReviewViewMode.SIDE_BY_SIDE) }
  var zoomScale by remember(page?.id) { mutableFloatStateOf(1f) }

  val selectedLang =
    remember(project.languageCode) {
      PhotoOcrEngine.supportedLanguages.firstOrNull { it.code == project.languageCode }
        ?: PhotoOcrEngine.supportedLanguages.first()
    }

  val replaceLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      val p = page
      if (uri != null && p != null) {
        onReplacePageImage(p.id, uri)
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
        PocketBounceIconButton(onClick = onBackToScanner, modifier = Modifier.size(48.dp).testTag("bm_review_back")) {
          Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to Scanner")
        }
        Column(modifier = Modifier.weight(1f)) {
          Text("OCR Review & Correction", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
          Text(
            text = "${project.reviewedPageCount} of ${ordered.size} page(s) reviewed & approved",
            style = PocketNumericTextStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        TextButton(onClick = onMarkAllCompletedReviewed, modifier = Modifier.heightIn(min = 48.dp).testTag("bm_review_mark_all")) {
          Text("Approve All")
        }
      }

      LinearProgressIndicator(
        progress = {
          if (ordered.isEmpty()) 0f else project.reviewedPageCount.toFloat() / ordered.size.toFloat()
        },
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
      )

      Spacer(Modifier.height(6.dp))

      // Page Pill Strip
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        ordered.forEachIndexed { idx, pg ->
          FilterChip(
            selected = idx == safeIdx,
            onClick = { selectedIdx = idx },
            leadingIcon = {
              if (pg.isReviewed) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = EmeraldSuccess, modifier = Modifier.size(16.dp))
              } else if (pg.ocrStatus == ScanOcrStatus.FAILED || pg.uncertainSpans.isNotEmpty()) {
                Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
              }
            },
            label = { Text("Pg ${idx + 1}") },
            modifier = Modifier.testTag("bm_review_page_tab_$idx"),
          )
        }
      }

      // View Switcher
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        ReviewViewMode.entries.forEach { vm ->
          FilterChip(
            selected = viewMode == vm,
            onClick = { viewMode = vm },
            label = { Text(vm.label) },
            modifier = Modifier.testTag("bm_review_mode_${vm.name}"),
          )
        }
      }

      AiScanSweepBar(
        isActive = ocrProgress.isRunning,
        label = ocrProgress.statusMessage.ifBlank { "Re-running OCR..." },
        modifier = Modifier.padding(horizontal = 16.dp),
      )

      if (page != null) {
        Column(
          modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          // Confidence + Language + Actions Header Card
          SketchCard(seed = 601, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  val goodConf = page.confidenceScore >= 0.7f
                  PocketStatusPill(
                    text = "${(page.confidenceScore * 100).toInt()}% CONF",
                    containerColor = if (goodConf) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer,
                    contentColor = if (goodConf) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onErrorContainer,
                  )
                  Text(
                    text = page.detectedLanguage.ifBlank { "Pending OCR" },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                  )
                }
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier.heightIn(min = 48.dp).clickable { onTogglePageReviewed(page.id, !page.isReviewed) },
                ) {
                  Checkbox(
                    checked = page.isReviewed,
                    onCheckedChange = { onTogglePageReviewed(page.id, it) },
                    modifier = Modifier.testTag("bm_review_page_checkbox"),
                  )
                  Text("Reviewed", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
              }

              if (page.errorMessage != null) {
                Text(
                  text = page.errorMessage,
                  color = MaterialTheme.colorScheme.error,
                  style = MaterialTheme.typography.bodySmall,
                )
              }
              if (page.structureNote.isNotBlank()) {
                Text(
                  text = "Layout: ${page.structureNote}",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              if (page.uncertainSpans.isNotEmpty()) {
                Surface(
                  shape = RoundedCornerShape(8.dp),
                  color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Uncertain / Low-Confidence Spans (${page.uncertainSpans.size}):", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelSmall)
                    Text(page.uncertainSpans.joinToString("  •  "), style = MaterialTheme.typography.bodySmall)
                  }
                }
              }

              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PocketOutlinedActionButton(
                  onClick = { onRetryPageOcr(page.id, selectedLang, OcrMode.AUTO) },
                  text = "Re-run OCR",
                  idleIcon = Icons.Rounded.Refresh,
                  enabled = !ocrProgress.isRunning,
                  contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                  modifier = Modifier.weight(1f).testTag("bm_review_retry_page_btn"),
                )
                PocketOutlinedActionButton(
                  onClick = {
                    replaceLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                  },
                  text = "Replace Photo",
                  idleIcon = Icons.Rounded.SwapHoriz,
                  contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                  modifier = Modifier.weight(1f),
                )
              }
            }
          }

          // View 1: Original Scanned Image (with Pinch-Zoom)
          if (viewMode == ReviewViewMode.SIDE_BY_SIDE || viewMode == ReviewViewMode.ORIGINAL_IMAGE) {
            SketchCard(seed = 602, modifier = Modifier.fillMaxWidth()) {
              Column(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text("Original / Processed Scan (Pinch to zoom)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                  if (zoomScale > 1.05f) {
                    TextButton(onClick = { zoomScale = 1f }) {
                      Text("Reset")
                    }
                  }
                }
                Box(
                  modifier =
                    Modifier.fillMaxWidth()
                      .height(if (viewMode == ReviewViewMode.ORIGINAL_IMAGE) 380.dp else 210.dp)
                      .clip(RoundedCornerShape(10.dp))
                      .pointerInput(page.id) {
                        detectTransformGestures { _, _, zoom, _ ->
                          zoomScale = (zoomScale * zoom).coerceIn(1f, 3.5f)
                        }
                      },
                  contentAlignment = Alignment.Center,
                ) {
                  AsyncImage(
                    model = File(page.processedImagePath ?: page.originalImagePath),
                    contentDescription = "Scanned book page ${safeIdx + 1}",
                    contentScale = ContentScale.Fit,
                    modifier =
                      Modifier.fillMaxSize().graphicsLayer {
                        scaleX = zoomScale
                        scaleY = zoomScale
                      },
                  )
                }
              }
            }
          }

          // View 2: Editable Extracted Text
          if (viewMode == ReviewViewMode.SIDE_BY_SIDE || viewMode == ReviewViewMode.EXTRACTED_TEXT) {
            val isRtl = BookOcrAndAiEngine.containsRtlCharacters(page.ocrText)
            SketchCard(seed = 603, modifier = Modifier.fillMaxWidth()) {
              Column(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Editable Extracted Text (Pg ${safeIdx + 1})", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                  value = page.ocrText,
                  onValueChange = { onUpdatePageText(page.id, it) },
                  placeholder = { Text("No text extracted yet — edit manually or tap Re-run OCR.") },
                  textStyle =
                    LocalTextStyle.current.copy(
                      textAlign = if (isRtl) TextAlign.End else TextAlign.Start,
                    ),
                  minLines = if (viewMode == ReviewViewMode.EXTRACTED_TEXT) 12 else 7,
                  maxLines = 25,
                  modifier = Modifier.fillMaxWidth().testTag("bm_review_text_editor"),
                )
              }
            }
          }

          Spacer(Modifier.height(12.dp))
        }
      }

      // Mandatory Gated Proceed Footer
      Surface(
        tonalElevation = 3.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          if (!project.allScannedPagesReviewed) {
            Text(
              text = "Confirm every scanned page (${project.reviewedPageCount}/${ordered.size}) before entering Book Design Studio.",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.error,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
          }
          PocketActionButton(
            onClick = onProceedToDesign,
            text = "Proceed to Book Design Studio",
            idleIcon = Icons.Rounded.Palette,
            enabled = project.allScannedPagesReviewed,
            modifier = Modifier.fillMaxWidth().testTag("bm_review_proceed_btn"),
          )
        }
      }
    }
  }
}
