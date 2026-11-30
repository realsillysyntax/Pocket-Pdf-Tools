package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ManagedPdfEntity
import com.example.pdf.DoodleStrokeData
import com.example.perf.DevicePerformanceTier
import com.example.ui.ViewerLaunchMode
import com.example.ui.components.DoodleControlsPanel
import com.example.ui.components.PdfPasswordDialog
import com.example.ui.components.PocketEmptyStateCard
import com.example.ui.components.SignaturePadDialog
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalPocketThemeIdentity
import com.example.ui.theme.PocketActionButton
import com.example.ui.theme.PocketBounceIconButton
import com.example.ui.theme.PocketMotionSpecs
import com.example.ui.theme.PocketNumericTextStyle
import com.example.ui.theme.PocketTonalActionButton
import com.example.ui.theme.SketchCard
import com.example.ui.theme.SubtleEntranceBox
import com.example.ui.theme.pocketPressScale
import com.example.ui.theme.rememberPrefersReducedMotion
import com.example.ui.theme.sketchPaperBackground
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfViewerScreen(
  pdf: ManagedPdfEntity?,
  renderVersion: Long,
  initialMode: ViewerLaunchMode = ViewerLaunchMode.VIEW,
  onBack: () -> Unit,
  onRenderPage: suspend (ManagedPdfEntity, Int) -> Bitmap?,
  onCheckEncrypted: suspend (ManagedPdfEntity) -> Boolean,
  onPrintPdf: (ManagedPdfEntity) -> Unit,
  onExportPdf: (ManagedPdfEntity, Uri) -> Unit,
  onOpenEditor: (ManagedPdfEntity) -> Unit,
  onUnlockPdf: (ManagedPdfEntity, String) -> Unit = { _, _ -> },
  onAddAnnotation: (ManagedPdfEntity, Int, String) -> Unit = { _, _, _ -> },
  onApplyDoodle: (ManagedPdfEntity, Int, List<DoodleStrokeData>) -> Unit = { _, _, _ -> },
  onApplySignature: (ManagedPdfEntity, Int, Bitmap) -> Unit = { _, _, _ -> },
  onOpenAiSmartSignature: (ManagedPdfEntity, Int) -> Unit = { _, _ -> },
) {
  val context = LocalContext.current
  val strings = LocalAppStrings.current
  val identity = LocalPocketThemeIdentity.current
  val reducedMotion = rememberPrefersReducedMotion()

  var currentPage by remember { mutableIntStateOf(0) }
  var pageBitmap by remember { mutableStateOf<Bitmap?>(null) }
  var isLoadingPage by remember { mutableStateOf(false) }
  var isEncrypted by remember { mutableStateOf(false) }

  // Pinch-to-zoom & pan state
  var zoomScale by remember { mutableFloatStateOf(1f) }
  var panOffset by remember { mutableStateOf(Offset.Zero) }
  var isPinching by remember { mutableStateOf(false) }
  val animatedZoom by
    animateFloatAsState(
      targetValue = zoomScale,
      animationSpec =
        if (isPinching || reducedMotion) snap() else PocketMotionSpecs.quickSpring(reducedMotion),
      label = "viewer_zoom_scale",
    )
  val animatedPanX by
    animateFloatAsState(
      targetValue = panOffset.x,
      animationSpec =
        if (isPinching || reducedMotion) snap() else PocketMotionSpecs.quickSpring(reducedMotion),
      label = "viewer_pan_x",
    )
  val animatedPanY by
    animateFloatAsState(
      targetValue = panOffset.y,
      animationSpec =
        if (isPinching || reducedMotion) snap() else PocketMotionSpecs.quickSpring(reducedMotion),
      label = "viewer_pan_y",
    )

  var showDownloadPrintSheet by remember { mutableStateOf(false) }
  var showUnlockDialog by remember { mutableStateOf(false) }

  // Preserved direct-tool launch states when entered from Tools shortcuts
  var isDoodleMode by remember { mutableStateOf(initialMode == ViewerLaunchMode.DOODLE) }
  var showSignatureDialog by remember {
    mutableStateOf(initialMode == ViewerLaunchMode.SIGNATURE)
  }
  var showAnnotateDialog by remember {
    mutableStateOf(initialMode == ViewerLaunchMode.ADD_TEXT)
  }

  LaunchedEffect(currentPage, isDoodleMode) {
    isPinching = false
    zoomScale = 1f
    panOffset = Offset.Zero
  }

  var doodleColor by remember { mutableStateOf(Color(0xFFD61F26)) }
  var doodleWidthPt by remember { mutableFloatStateOf(5f) }
  val doodleStrokes = remember { mutableStateListOf<DoodleStrokeData>() }
  val activeNormalizedPoints = remember { mutableStateListOf<Pair<Float, Float>>() }

  val exportLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri
      ->
      if (uri != null && pdf != null) onExportPdf(pdf, uri)
    }

  LaunchedEffect(pdf?.id, pdf?.modifiedAtMs, currentPage, renderVersion) {
    if (pdf == null) return@LaunchedEffect
    val clamped = currentPage.coerceIn(0, (pdf.pageCount - 1).coerceAtLeast(0))
    if (clamped != currentPage) currentPage = clamped
    isLoadingPage = true
    isEncrypted = onCheckEncrypted(pdf)
    pageBitmap = if (isEncrypted) null else onRenderPage(pdf, clamped)
    isLoadingPage = false
    if (!isEncrypted && DevicePerformanceTier.profile(context).prefetchAdjacentPages) {
      val nextPage = clamped + 1
      if (nextPage < pdf.pageCount) {
        launch {
          runCatching { onRenderPage(pdf, nextPage) }
        }
      }
    }
  }

  Scaffold(
    containerColor = Color.Transparent,
    topBar = {
      TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
        title = {
          Column {
            Text(
              text = pdf?.displayName ?: "PDF Viewer",
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              style = MaterialTheme.typography.titleMedium,
            )
            if (pdf != null) {
              Text(
                text = "Page ${currentPage + 1} of ${pdf.pageCount}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        },
        navigationIcon = {
          PocketBounceIconButton(
            onClick = onBack,
            modifier = Modifier.size(48.dp).testTag("viewer_back_button"),
          ) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
          }
        },
      )
    },
    bottomBar = {
      AnimatedVisibility(
        visible = pdf != null && !isDoodleMode,
        enter =
          slideInVertically(tween(PocketMotionSpecs.duration(210, reducedMotion))) { it } +
            fadeIn(tween(PocketMotionSpecs.duration(170, reducedMotion))),
        exit =
          slideOutVertically(tween(PocketMotionSpecs.duration(160, reducedMotion))) { it } +
            fadeOut(tween(PocketMotionSpecs.duration(130, reducedMotion))),
      ) {
        val currentPdf = pdf ?: return@AnimatedVisibility
        Surface(
          color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
          tonalElevation = 3.dp,
          border =
            BorderStroke(
              identity.cardStrokeWidth,
              MaterialTheme.colorScheme.outline.copy(alpha = 0.28f),
            ),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Box(
            modifier =
              Modifier.fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center,
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().widthIn(max = 680.dp),
              horizontalArrangement = Arrangement.spacedBy(12.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              PocketTonalActionButton(
                onClick = { showDownloadPrintSheet = true },
                text = "Download / Print",
                idleIcon = Icons.Rounded.Download,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                modifier =
                  Modifier.weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("viewer_download_print_button"),
              )
              PocketActionButton(
                onClick = { onOpenEditor(currentPdf) },
                text = "Edit",
                idleIcon = Icons.Rounded.EditNote,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                modifier =
                  Modifier.weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("viewer_edit_button"),
              )
            }
          }
        }
      }
    },
  ) { innerPadding ->
    if (pdf == null) {
      Box(
        modifier = Modifier.fillMaxSize().sketchPaperBackground().padding(innerPadding).padding(20.dp),
        contentAlignment = Alignment.Center,
      ) {
        PocketEmptyStateCard(
          icon = Icons.Rounded.Description,
          title = "Document not found.",
          subtitle = "This PDF may have been moved or deleted from your workspace.",
          primaryCtaText = "Back",
          primaryCtaIcon = Icons.AutoMirrored.Rounded.ArrowBack,
          onPrimaryCta = onBack,
          modifier = Modifier.widthIn(max = 460.dp),
        )
      }
      return@Scaffold
    }

    Column(
      modifier =
        Modifier.fillMaxSize()
          .sketchPaperBackground()
          .padding(innerPadding)
          .padding(horizontal = 14.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      AnimatedVisibility(
        visible = isDoodleMode,
        enter = PocketMotionSpecs.panelEnter(reducedMotion),
        exit = PocketMotionSpecs.panelExit(reducedMotion),
      ) {
        DoodleControlsPanel(
          selectedColor = doodleColor,
          selectedWidthPt = doodleWidthPt,
          canUndo = doodleStrokes.isNotEmpty(),
          canSave = doodleStrokes.isNotEmpty(),
          onSelectColor = { doodleColor = it },
          onSelectWidthPt = { doodleWidthPt = it },
          onUndo = { if (doodleStrokes.isNotEmpty()) doodleStrokes.removeAt(doodleStrokes.lastIndex) },
          onClear = {
            doodleStrokes.clear()
            activeNormalizedPoints.clear()
          },
          onSave = {
            if (doodleStrokes.isNotEmpty()) {
              onApplyDoodle(pdf, currentPage, doodleStrokes.toList())
              doodleStrokes.clear()
              isDoodleMode = false
            }
          },
          onCancel = {
            doodleStrokes.clear()
            activeNormalizedPoints.clear()
            isDoodleMode = false
          },
          modifier = Modifier.widthIn(max = 680.dp).padding(vertical = 6.dp),
        )
      }

      // Main PDF Page Canvas
      SketchCard(
        seed = 33,
        modifier =
          Modifier.weight(1f)
            .fillMaxWidth()
            .widthIn(max = 680.dp)
            .padding(top = 8.dp, bottom = 4.dp),
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
      ) {
        Box(
          modifier = Modifier.fillMaxSize().padding(12.dp),
          contentAlignment = Alignment.Center,
        ) {
          val bmp = pageBitmap
          when {
            isEncrypted -> {
              SubtleEntranceBox(visible = true) {
                Column(
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                  Icon(
                    Icons.Rounded.Lock,
                    contentDescription = "Locked PDF",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(48.dp),
                  )
                  Text(
                    text = "This PDF is password protected.",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                  )
                  PocketActionButton(
                    onClick = { showUnlockDialog = true },
                    text = strings.unlockPdf,
                    idleIcon = Icons.Rounded.LockOpen,
                    modifier = Modifier.testTag("viewer_unlock_button"),
                  )
                }
              }
            }
            isLoadingPage && bmp == null -> CircularProgressIndicator()
            bmp != null -> {
              val aspect = bmp.width.toFloat() / bmp.height.coerceAtLeast(1)
              Box(
                modifier =
                  Modifier.fillMaxSize()
                    .clipToBounds()
                    .then(
                      if (!isDoodleMode) {
                        Modifier.pointerInput(currentPage) {
                          detectTransformGestures { _, pan, zoom, _ ->
                            isPinching = true
                            val newScale = (zoomScale * zoom).coerceIn(1f, 4f)
                            zoomScale = newScale
                            if (newScale > 1f) {
                              val maxX = (size.width * (newScale - 1f)) / 2f
                              val maxY = (size.height * (newScale - 1f)) / 2f
                              panOffset =
                                Offset(
                                  x = (panOffset.x + pan.x).coerceIn(-maxX, maxX),
                                  y = (panOffset.y + pan.y).coerceIn(-maxY, maxY),
                                )
                            } else {
                              panOffset = Offset.Zero
                            }
                          }
                        }.pointerInput(currentPage) {
                          detectTapGestures(
                            onDoubleTap = {
                              isPinching = false
                              if (zoomScale > 1.05f) {
                                zoomScale = 1f
                                panOffset = Offset.Zero
                              } else {
                                zoomScale = 2f
                              }
                            }
                          )
                        }
                      } else {
                        Modifier
                      }
                    ),
                contentAlignment = Alignment.Center,
              ) {
                Surface(
                  shadowElevation = 4.dp,
                  color = Color.White,
                  border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
                  modifier =
                    Modifier.graphicsLayer {
                      scaleX = animatedZoom
                      scaleY = animatedZoom
                      translationX = animatedPanX
                      translationY = animatedPanY
                    },
                ) {
                  Box(modifier = Modifier.fillMaxWidth().aspectRatio(aspect)) {
                    AnimatedContent(
                      targetState = currentPage to bmp,
                      transitionSpec = {
                        val ms = PocketMotionSpecs.duration(140, reducedMotion)
                        fadeIn(tween(ms)) togetherWith
                          fadeOut(tween((ms * 0.65f).toInt().coerceAtLeast(1)))
                      },
                      label = "viewer_page_crossfade",
                      modifier = Modifier.fillMaxSize(),
                    ) { (_, pageBmp) ->
                      Image(
                        bitmap = pageBmp.asImageBitmap(),
                        contentDescription = "PDF Page ${currentPage + 1}",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit,
                      )
                    }
                    if (isDoodleMode) {
                      Canvas(
                        modifier =
                          Modifier.fillMaxSize()
                            .pointerInput(doodleColor, doodleWidthPt) {
                              detectDragGestures(
                                onDragStart = { start ->
                                  val w = size.width.toFloat().coerceAtLeast(1f)
                                  val h = size.height.toFloat().coerceAtLeast(1f)
                                  activeNormalizedPoints.clear()
                                  activeNormalizedPoints.add(
                                    (start.x / w).coerceIn(0f, 1f) to (start.y / h).coerceIn(0f, 1f)
                                  )
                                },
                                onDrag = { change, _ ->
                                  change.consume()
                                  val w = size.width.toFloat().coerceAtLeast(1f)
                                  val h = size.height.toFloat().coerceAtLeast(1f)
                                  activeNormalizedPoints.add(
                                    (change.position.x / w).coerceIn(0f, 1f) to
                                      (change.position.y / h).coerceIn(0f, 1f)
                                  )
                                },
                                onDragEnd = {
                                  if (activeNormalizedPoints.size >= 2) {
                                    doodleStrokes.add(
                                      DoodleStrokeData(
                                        normalizedPoints = activeNormalizedPoints.toList(),
                                        argbColor = doodleColor.toArgb(),
                                        strokeWidthPt = doodleWidthPt,
                                      )
                                    )
                                  }
                                  activeNormalizedPoints.clear()
                                },
                                onDragCancel = { activeNormalizedPoints.clear() },
                              )
                            }
                            .testTag("viewer_doodle_canvas")
                      ) {
                        fun drawNormStroke(
                          pts: List<Pair<Float, Float>>,
                          color: Color,
                          widthPt: Float,
                        ) {
                          if (pts.size < 2) return
                          val path =
                            Path().apply {
                              moveTo(pts.first().first * size.width, pts.first().second * size.height)
                              for (i in 1 until pts.size) {
                                lineTo(pts[i].first * size.width, pts[i].second * size.height)
                              }
                            }
                          drawPath(
                            path = path,
                            color = color,
                            style =
                              Stroke(
                                width = (widthPt * 1.4f).dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round,
                              ),
                          )
                        }
                        doodleStrokes.forEach { stroke ->
                          drawNormStroke(
                            pts = stroke.normalizedPoints,
                            color = Color(stroke.argbColor),
                            widthPt = stroke.strokeWidthPt,
                          )
                        }
                        if (activeNormalizedPoints.size >= 2) {
                          drawNormStroke(activeNormalizedPoints, doodleColor, doodleWidthPt)
                        }
                      }
                    }
                  }
                }
              }
            }
            else -> Text("Unable to render page.")
          }
        }
      }

      // Page & Zoom Navigation Strip
      Row(
        modifier = Modifier.fillMaxWidth().widthIn(max = 680.dp).padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        PocketTonalActionButton(
          onClick = { if (currentPage > 0) currentPage-- },
          enabled = currentPage > 0,
          text = "Prev",
          idleIcon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
          modifier = Modifier.testTag("viewer_prev_page"),
        )

        if (!isEncrypted && !isDoodleMode) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            PocketBounceIconButton(
              onClick = {
                isPinching = false
                val next = (zoomScale - 0.5f).coerceAtLeast(1f)
                zoomScale = next
                if (next <= 1f) panOffset = Offset.Zero
              },
              enabled = zoomScale > 1f,
              modifier = Modifier.size(48.dp).testTag("viewer_zoom_out"),
            ) {
              Icon(Icons.Rounded.ZoomOut, contentDescription = "Zoom out", modifier = Modifier.size(22.dp))
            }
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = MaterialTheme.colorScheme.primaryContainer,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
              modifier =
                Modifier.animateContentSize()
                  .clickable {
                    isPinching = false
                    zoomScale = 1f
                    panOffset = Offset.Zero
                  }
                  .testTag("viewer_zoom_reset"),
            ) {
              val pillLabel =
                if (zoomScale > 1.01f) "${(zoomScale * 100).toInt()}%"
                else "${currentPage + 1}/${pdf.pageCount}"
              AnimatedContent(
                targetState = pillLabel,
                transitionSpec = { PocketMotionSpecs.contentSwapTransform(reducedMotion) },
                label = "viewer_page_zoom_pill",
              ) { labelText ->
                Text(
                  text = labelText,
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                  style = PocketNumericTextStyle.copy(fontSize = MaterialTheme.typography.labelLarge.fontSize),
                  color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
              }
            }
            PocketBounceIconButton(
              onClick = {
                isPinching = false
                zoomScale = (zoomScale + 0.5f).coerceAtMost(4f)
              },
              enabled = zoomScale < 4f,
              modifier = Modifier.size(48.dp).testTag("viewer_zoom_in"),
            ) {
              Icon(Icons.Rounded.ZoomIn, contentDescription = "Zoom in", modifier = Modifier.size(22.dp))
            }
          }
        } else {
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.animateContentSize(),
          ) {
            AnimatedContent(
              targetState = "${currentPage + 1} / ${pdf.pageCount}",
              transitionSpec = { PocketMotionSpecs.contentSwapTransform(reducedMotion) },
              label = "viewer_page_only_pill",
            ) { labelText ->
              Text(
                text = labelText,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                style = PocketNumericTextStyle.copy(fontSize = MaterialTheme.typography.labelLarge.fontSize),
                color = MaterialTheme.colorScheme.onPrimaryContainer,
              )
            }
          }
        }

        PocketTonalActionButton(
          onClick = { if (currentPage < pdf.pageCount - 1) currentPage++ },
          enabled = currentPage < pdf.pageCount - 1,
          text = "Next",
          idleIcon = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
          modifier = Modifier.testTag("viewer_next_page"),
        )
      }
    }
  }

  if (showDownloadPrintSheet && pdf != null) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
      onDismissRequest = { showDownloadPrintSheet = false },
      sheetState = sheetState,
      containerColor = MaterialTheme.colorScheme.surface,
      modifier = Modifier.testTag("viewer_download_print_sheet"),
    ) {
      Column(
        modifier =
          Modifier.fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text(
          text = "Download or Print",
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.Bold,
        )
        Text(
          text = pdf.displayName,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        ViewerOptionSheetCard(
          icon = Icons.Rounded.SaveAlt,
          title = "Download PDF",
          subtitle = "Save a copy to your device storage",
          enabled = true,
          onClick = {
            showDownloadPrintSheet = false
            exportLauncher.launch(pdf.displayName)
          },
          modifier = Modifier.testTag("viewer_download_option"),
        )
        ViewerOptionSheetCard(
          icon = Icons.Rounded.Print,
          title = strings.printPdf,
          subtitle =
            if (isEncrypted) "Unlock this PDF first before printing"
            else "Send document directly to a printer",
          enabled = !isEncrypted,
          onClick = {
            showDownloadPrintSheet = false
            onPrintPdf(pdf)
          },
          modifier = Modifier.testTag("viewer_print_option"),
        )
      }
    }
  }

  if (showSignatureDialog && pdf != null) {
    SignaturePadDialog(
      onApplySignature = { sigBitmap ->
        showSignatureDialog = false
        onApplySignature(pdf, currentPage, sigBitmap)
      },
      onDismiss = { showSignatureDialog = false },
      onOpenAiSmartSignature = {
        showSignatureDialog = false
        onOpenAiSmartSignature(pdf, currentPage)
      },
    )
  }

  if (showAnnotateDialog && pdf != null) {
    var noteText by remember { mutableStateOf("") }
    AlertDialog(
      onDismissRequest = { showAnnotateDialog = false },
      title = { Text("${strings.addText} (Page ${currentPage + 1})") },
      text = {
        OutlinedTextField(
          value = noteText,
          onValueChange = { noteText = it },
          label = { Text("Annotation text") },
          placeholder = { Text("e.g., Approved") },
          modifier = Modifier.fillMaxWidth().testTag("annotation_text_input"),
        )
      },
      confirmButton = {
        PocketActionButton(
          onClick = {
            if (noteText.isNotBlank()) {
              onAddAnnotation(pdf, currentPage, noteText)
              showAnnotateDialog = false
            }
          },
          text = strings.save,
          modifier = Modifier.testTag("annotation_save_button"),
        )
      },
      dismissButton = { TextButton(onClick = { showAnnotateDialog = false }) { Text(strings.cancel) } },
    )
  }

  if (showUnlockDialog && pdf != null) {
    PdfPasswordDialog(
      isLockMode = false,
      pdfName = pdf.displayName,
      onConfirmPassword = { pwd ->
        showUnlockDialog = false
        onUnlockPdf(pdf, pwd)
      },
      onDismiss = { showUnlockDialog = false },
    )
  }
}

@Composable
private fun ViewerOptionSheetCard(
  icon: ImageVector,
  title: String,
  subtitle: String,
  enabled: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val reducedMotion = rememberPrefersReducedMotion()
  val interactionSource = remember { MutableInteractionSource() }
  Surface(
    onClick = onClick,
    enabled = enabled,
    interactionSource = interactionSource,
    shape = MaterialTheme.shapes.medium,
    color =
      if (enabled) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
      else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.36f),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.28f)),
    modifier =
      modifier
        .fillMaxWidth()
        .heightIn(min = 64.dp)
        .pocketPressScale(interactionSource, enabled = enabled, reducedMotion = reducedMotion),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.size(44.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(22.dp),
          )
        }
      }
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.SemiBold,
          color =
            if (enabled) MaterialTheme.colorScheme.onSurface
            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}
