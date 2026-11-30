package com.example.ui.screens.editpdf

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.FindReplace
import androidx.compose.material.icons.rounded.Highlight
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.PanToolAlt
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ManagedPdfEntity
import com.example.pdf.EditorToolMode
import com.example.pdf.PdfEditLayer
import com.example.pdf.PdfShapeType
import com.example.pdf.PdfTextSpanElement
import com.example.pdf.TextMarkupType
import com.example.ui.components.PocketEmptyStateCard
import com.example.ui.theme.AnimatedActionState
import com.example.ui.theme.PocketActionButton
import com.example.ui.theme.PocketBounceIconButton
import com.example.ui.theme.PocketMotionSpecs
import com.example.ui.theme.PocketNumericTextStyle
import com.example.ui.theme.SketchDivider
import com.example.ui.theme.pocketPressScale
import com.example.ui.theme.rememberPrefersReducedMotion
import kotlin.math.max
import kotlin.math.min

private const val EDITOR_PREFS_NAME = "pocket_pdf_prefs"
internal const val KEY_EDITOR_ONBOARDING_SEEN = "edit_pdf_toolbar_onboarding_seen_v1"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditPdfWorkspaceScreen(
  viewModel: EditPdfViewModel,
  sourceUriString: String?,
  managedPdfId: Long?,
  isOnline: Boolean,
  onSavedToLibrary: (ManagedPdfEntity) -> Unit,
  onBack: () -> Unit,
  showOnboardingOverride: Boolean? = null,
) {
  LaunchedEffect(sourceUriString, managedPdfId) {
    viewModel.loadDocument(sourceUriString, managedPdfId)
  }

  val session by viewModel.session.collectAsStateWithLifecycle()
  val pages by viewModel.pages.collectAsStateWithLifecycle()
  val currentPageIndex by viewModel.currentPageIndex.collectAsStateWithLifecycle()
  val currentPageBitmap by viewModel.currentPageBitmap.collectAsStateWithLifecycle()
  val extractedSpans by viewModel.extractedSpans.collectAsStateWithLifecycle()
  val selectedTool by viewModel.selectedTool.collectAsStateWithLifecycle()
  val selectedLayerId by viewModel.selectedLayerId.collectAsStateWithLifecycle()
  val canUndo by viewModel.canUndo.collectAsStateWithLifecycle()
  val canRedo by viewModel.canRedo.collectAsStateWithLifecycle()
  val hasUnsavedChanges by viewModel.hasUnsavedChanges.collectAsStateWithLifecycle()
  val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
  val isBusyBuilding by viewModel.isBusyBuilding.collectAsStateWithLifecycle()
  val buildProgress by viewModel.buildProgress.collectAsStateWithLifecycle()
  val buildProgressText by viewModel.buildProgressText.collectAsStateWithLifecycle()
  val errorMessage by viewModel.errorMessage.collectAsStateWithLifecycle()
  val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
  val isMatchingFont by viewModel.isMatchingFont.collectAsStateWithLifecycle()
  val aiFontSuggestion by viewModel.aiFontSuggestion.collectAsStateWithLifecycle()
  val aiSignatureAnalysis by viewModel.aiSignatureAnalysis.collectAsStateWithLifecycle()
  val isAnalyzingSignature by viewModel.isAnalyzingSignature.collectAsStateWithLifecycle()
  val previewBitmaps by viewModel.previewBitmaps.collectAsStateWithLifecycle()

  val reducedMotion = rememberPrefersReducedMotion()
  var zoomScale by remember { mutableFloatStateOf(1f) }
  var panOffset by remember { mutableStateOf(Offset.Zero) }
  var isPinching by remember { mutableStateOf(false) }
  val animatedZoom by
    animateFloatAsState(
      targetValue = zoomScale,
      animationSpec =
        if (isPinching || reducedMotion) snap() else PocketMotionSpecs.quickSpring(reducedMotion),
      label = "edit_zoom",
    )
  val animatedPanX by
    animateFloatAsState(
      targetValue = panOffset.x,
      animationSpec =
        if (isPinching || reducedMotion) snap() else PocketMotionSpecs.quickSpring(reducedMotion),
      label = "edit_pan_x",
    )
  val animatedPanY by
    animateFloatAsState(
      targetValue = panOffset.y,
      animationSpec =
        if (isPinching || reducedMotion) snap() else PocketMotionSpecs.quickSpring(reducedMotion),
      label = "edit_pan_y",
    )
  var showTextSpansOverlay by remember { mutableStateOf(false) }

  // Contextual sub-options
  var drawColor by remember { mutableStateOf(Color(0xFFD61F26)) }
  var drawWidthPt by remember { mutableFloatStateOf(4.5f) }
  var markupType by remember { mutableStateOf(TextMarkupType.HIGHLIGHT) }
  var markupColor by remember { mutableStateOf(Color(0xFFFACC15)) }
  var shapeType by remember { mutableStateOf(PdfShapeType.RECTANGLE) }
  var shapeColor by remember { mutableStateOf(Color(0xFFD61F26)) }
  var redactColor by remember { mutableStateOf(Color.Black) }

  // Active modals
  var editingTextLayerPair by remember { mutableStateOf<Pair<PdfEditLayer.TextLayer, PdfTextSpanElement?>?>(null) }
  var isEditingExistingTextLayer by remember { mutableStateOf(false) }
  var showSignatureDialog by remember { mutableStateOf(false) }
  var showPageOrganizer by remember { mutableStateOf(false) }
  var showRedactionConfirmForPreview by remember { mutableStateOf(false) }
  var showPreviewSaveModal by remember { mutableStateOf(false) }
  var showUnsavedExitGuard by remember { mutableStateOf(false) }

  val imageLayerPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) viewModel.addImageFromUri(uri)
    }

  val imagePagePicker =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) viewModel.insertImagePageAfterCurrent(uri)
    }

  val safSaveAsLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { destUri ->
      if (destUri != null) {
        viewModel.saveToSafUri(destUri) {
          showPreviewSaveModal = false
          viewModel.clearPreview()
        }
      }
    }

  val snackbarHost = remember { SnackbarHostState() }
  LaunchedEffect(statusMessage) {
    val msg = statusMessage ?: return@LaunchedEffect
    snackbarHost.showSnackbar(msg)
    viewModel.clearStatus()
  }

  LaunchedEffect(previewBitmaps) {
    if (previewBitmaps.isNotEmpty()) {
      showPreviewSaveModal = true
    }
  }

  val currentPageSpec = pages.getOrNull(currentPageIndex)
  val selectedLayer = currentPageSpec?.layers?.firstOrNull { it.id == selectedLayerId }
  val totalRedactions = pages.sumOf { p -> p.layers.count { it is PdfEditLayer.RedactionLayer } }
  val totalEdits = pages.sumOf { it.layers.size } + pages.count { it.isBlankPage || it.isImagePage || it.rotationDeltaDegrees != 0 }

  fun requestExit() {
    if (hasUnsavedChanges) showUnsavedExitGuard = true else onBack()
  }

  fun startPreviewOrSaveFlow() {
    if (totalRedactions > 0) {
      showRedactionConfirmForPreview = true
    } else {
      viewModel.buildFinalPreview()
    }
  }

  val context = LocalContext.current
  val onboardingPrefs =
    remember(context) {
      context.applicationContext.getSharedPreferences(EDITOR_PREFS_NAME, Context.MODE_PRIVATE)
    }
  val onboardingSteps = DEFAULT_EDITOR_ONBOARDING_STEPS
  var showOnboardingOverlay by remember { mutableStateOf(false) }
  var onboardingStepIndex by remember { mutableIntStateOf(0) }
  var onboardingChecked by remember { mutableStateOf(false) }
  var rootLayoutCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
  val onboardingTargetBounds = remember { mutableStateMapOf<EditorOnboardingTarget, Rect>() }
  val dockListState = rememberLazyListState()

  LaunchedEffect(isLoading, errorMessage, pages.size, session?.isEncryptedLocked, showOnboardingOverride) {
    if (
      !onboardingChecked &&
      !isLoading &&
      errorMessage == null &&
      pages.isNotEmpty() &&
      session?.isEncryptedLocked != true
    ) {
      onboardingChecked = true
      val shouldShow =
        showOnboardingOverride ?: !onboardingPrefs.getBoolean(KEY_EDITOR_ONBOARDING_SEEN, false)
      if (shouldShow) {
        if (showOnboardingOverride == null) {
          onboardingPrefs.edit().putBoolean(KEY_EDITOR_ONBOARDING_SEEN, true).apply()
        }
        onboardingStepIndex = 0
        showOnboardingOverlay = true
      }
    }
  }

  LaunchedEffect(showOnboardingOverlay, onboardingStepIndex) {
    if (showOnboardingOverlay) {
      val step = onboardingSteps.getOrNull(onboardingStepIndex) ?: return@LaunchedEffect
      dockListState.animateScrollToItem(step.dockScrollIndex.coerceIn(0, 11))
      when (step.previewToolMode) {
        EditorToolMode.REPLACE_TEXT -> {
          showTextSpansOverlay = true
          viewModel.selectTool(EditorToolMode.REPLACE_TEXT)
        }
        EditorToolMode.SELECT,
        EditorToolMode.DRAW,
        EditorToolMode.REDACT -> {
          showTextSpansOverlay = false
          viewModel.selectTool(step.previewToolMode)
        }
        else -> {
          showTextSpansOverlay = false
        }
      }
    }
  }

  fun dismissOnboardingTour() {
    showOnboardingOverlay = false
    showTextSpansOverlay = false
    viewModel.selectTool(EditorToolMode.SELECT)
    if (showOnboardingOverride == null) {
      onboardingPrefs.edit().putBoolean(KEY_EDITOR_ONBOARDING_SEEN, true).apply()
    }
  }

  fun Modifier.captureOnboardingTarget(target: EditorOnboardingTarget): Modifier =
    this.onGloballyPositioned { coords ->
      val root = rootLayoutCoords
      if (root != null && root.isAttached && coords.isAttached) {
        onboardingTargetBounds[target] = root.localBoundingBoxOf(coords, clipBounds = false)
      }
    }

  BackHandler { requestExit() }

  Box(
    modifier =
      Modifier.fillMaxSize().onGloballyPositioned { coords -> rootLayoutCoords = coords },
  ) {
  Scaffold(
    containerColor = Color.Transparent,
    modifier = Modifier.fillMaxSize().testTag("edit_pdf_workspace_screen"),
    snackbarHost = { SnackbarHost(snackbarHost) },
    topBar = {
      Column {
        TopAppBar(
          colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
          navigationIcon = {
            PocketBounceIconButton(
              onClick = { requestExit() },
              modifier = Modifier.size(48.dp).testTag("edit_pdf_back_button"),
            ) {
              Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
          },
          title = {
            Column {
              Text(
                text = session?.displayName?.removeSuffix(".pdf") ?: "Edit PDF",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              if (pages.isNotEmpty()) {
                Text(
                  text = "Page ${currentPageIndex + 1} of ${pages.size}" +
                    if (hasUnsavedChanges) " • Unsaved edits" else "",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          },
          actions = {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.captureOnboardingTarget(EditorOnboardingTarget.TOP_ACTIONS),
            ) {
              PocketBounceIconButton(
                onClick = viewModel::undo,
                enabled = canUndo,
                modifier = Modifier.size(48.dp).testTag("edit_pdf_undo_button"),
              ) {
                Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo")
              }
              PocketBounceIconButton(
                onClick = viewModel::redo,
                enabled = canRedo,
                modifier = Modifier.size(48.dp).testTag("edit_pdf_redo_button"),
              ) {
                Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = "Redo")
              }
              PocketBounceIconButton(
                onClick = { startPreviewOrSaveFlow() },
                enabled = pages.isNotEmpty() && !isBusyBuilding,
                modifier = Modifier.size(48.dp).testTag("edit_pdf_preview_button"),
              ) {
                Icon(Icons.Rounded.Visibility, contentDescription = "Preview Document")
              }
              PocketActionButton(
                onClick = { startPreviewOrSaveFlow() },
                enabled = pages.isNotEmpty() && !isBusyBuilding,
                actionState = if (isBusyBuilding) AnimatedActionState.LOADING else AnimatedActionState.IDLE,
                idleIcon = Icons.Rounded.Save,
                text = "Save",
                loadingText = "Saving…",
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.padding(end = 6.dp).testTag("edit_pdf_save_button"),
              )
            }
          },
        )
        SketchDivider(seed = 19)
      }
    },
    bottomBar = {
      Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars),
      ) {
        Column(modifier = Modifier.fillMaxWidth()) {
          SketchDivider(seed = 23)

          // Compact Page Navigator + Zoom Strip
          if (pages.isNotEmpty()) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                PocketBounceIconButton(
                  onClick = {
                    isPinching = false
                    viewModel.selectPage(currentPageIndex - 1)
                  },
                  enabled = currentPageIndex > 0,
                  modifier = Modifier.size(48.dp).testTag("edit_pdf_prev_page"),
                ) {
                  Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous page")
                }
                Surface(
                  shape = RoundedCornerShape(10.dp),
                  color = MaterialTheme.colorScheme.primaryContainer,
                  border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                  modifier = Modifier.clickable { showPageOrganizer = true }.testTag("edit_pdf_page_badge"),
                ) {
                  Text(
                    text = "${currentPageIndex + 1} / ${pages.size}",
                    style = PocketNumericTextStyle.copy(fontSize = MaterialTheme.typography.labelLarge.fontSize),
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                  )
                }
                PocketBounceIconButton(
                  onClick = {
                    isPinching = false
                    viewModel.selectPage(currentPageIndex + 1)
                  },
                  enabled = currentPageIndex < pages.lastIndex,
                  modifier = Modifier.size(48.dp).testTag("edit_pdf_next_page"),
                ) {
                  Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next page")
                }
              }

              // Zoom Controls
              Row(verticalAlignment = Alignment.CenterVertically) {
                PocketBounceIconButton(
                  onClick = {
                    isPinching = false
                    val next = (zoomScale - 0.5f).coerceAtLeast(1f)
                    zoomScale = next
                    if (next <= 1f) panOffset = Offset.Zero
                  },
                  enabled = zoomScale > 1f,
                  modifier = Modifier.size(48.dp).testTag("edit_pdf_zoom_out"),
                ) {
                  Icon(Icons.Rounded.ZoomOut, contentDescription = "Zoom out", modifier = Modifier.size(22.dp))
                }
                Surface(
                  shape = RoundedCornerShape(8.dp),
                  color = MaterialTheme.colorScheme.surfaceVariant,
                  modifier =
                    Modifier.clickable {
                      isPinching = false
                      zoomScale = 1f
                      panOffset = Offset.Zero
                    },
                ) {
                  Text(
                    text = "${(zoomScale * 100).toInt()}%",
                    style = PocketNumericTextStyle.copy(fontSize = MaterialTheme.typography.labelMedium.fontSize),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                  )
                }
                PocketBounceIconButton(
                  onClick = {
                    isPinching = false
                    zoomScale = (zoomScale + 0.5f).coerceAtMost(4f)
                  },
                  enabled = zoomScale < 4f,
                  modifier = Modifier.size(48.dp).testTag("edit_pdf_zoom_in"),
                ) {
                  Icon(Icons.Rounded.ZoomIn, contentDescription = "Zoom in", modifier = Modifier.size(22.dp))
                }
              }
            }
          }

          // Bottom Tool Dock
          LazyRow(
            state = dockListState,
            modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp).testTag("edit_pdf_tool_dock"),
            contentPadding = PaddingValues(horizontal = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            item {
              ToolDockPill(
                label = "Select",
                icon = Icons.Rounded.PanToolAlt,
                selected = selectedTool == EditorToolMode.SELECT,
                tag = "dock_select",
                modifier = Modifier.captureOnboardingTarget(EditorOnboardingTarget.DOCK_SELECT),
                onClick = {
                  showTextSpansOverlay = false
                  viewModel.selectTool(EditorToolMode.SELECT)
                },
              )
            }
            item {
              ToolDockPill(
                label = "Add Text",
                icon = Icons.Rounded.TextFields,
                selected = selectedTool == EditorToolMode.ADD_TEXT,
                tag = "dock_add_text",
                modifier = Modifier.captureOnboardingTarget(EditorOnboardingTarget.DOCK_TEXT),
                onClick = {
                  showTextSpansOverlay = false
                  isEditingExistingTextLayer = false
                  editingTextLayerPair = PdfEditLayer.TextLayer(text = "") to null
                },
              )
            }
            item {
              ToolDockPill(
                label = "Text Box",
                icon = Icons.Rounded.CheckBoxOutlineBlank,
                selected = selectedTool == EditorToolMode.TEXT_BOX,
                tag = "dock_text_box",
                onClick = {
                  showTextSpansOverlay = false
                  isEditingExistingTextLayer = false
                  editingTextLayerPair =
                    PdfEditLayer.TextLayer(
                      text = "",
                      isBoxed = true,
                      boxFillColorArgb = Color(0xFFFFFBEB).toArgb(),
                      boxBorderColorArgb = Color(0xFF1D4ED8).toArgb(),
                    ) to null
                },
              )
            }
            item {
              ToolDockPill(
                label = "Replace Text",
                icon = Icons.Rounded.FindReplace,
                selected = selectedTool == EditorToolMode.REPLACE_TEXT,
                tag = "dock_replace_text",
                modifier = Modifier.captureOnboardingTarget(EditorOnboardingTarget.DOCK_REPLACE_AI),
                onClick = {
                  showTextSpansOverlay = true
                  viewModel.selectTool(EditorToolMode.REPLACE_TEXT)
                },
              )
            }
            item {
              ToolDockPill(
                label = "AI Font",
                icon = Icons.Rounded.AutoAwesome,
                selected = false,
                tag = "dock_ai_font_match",
                onClick = {
                  val selText = selectedLayer as? PdfEditLayer.TextLayer
                  val baseLayer = selText ?: PdfEditLayer.TextLayer(text = "Sample matched text")
                  isEditingExistingTextLayer = selText != null
                  editingTextLayerPair = baseLayer to null
                  viewModel.runAiFontMatch(
                    normLeft = (baseLayer.normCenterX - baseLayer.widthFraction * 0.4f).coerceIn(0f, 0.9f),
                    normTop = (baseLayer.normCenterY - 0.04f).coerceIn(0f, 0.9f),
                    normRight = (baseLayer.normCenterX + baseLayer.widthFraction * 0.4f).coerceIn(0.1f, 1f),
                    normBottom = (baseLayer.normCenterY + 0.04f).coerceIn(0.1f, 1f),
                    extractedSpan = null,
                    isOnline = isOnline,
                  )
                },
              )
            }
            item {
              ToolDockPill(
                label = "Image",
                icon = Icons.Rounded.AddPhotoAlternate,
                selected = selectedTool == EditorToolMode.IMAGE,
                tag = "dock_image",
                onClick = {
                  imageLayerPicker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                  )
                },
              )
            }
            item {
              ToolDockPill(
                label = "Markup",
                icon = Icons.Rounded.Highlight,
                selected = selectedTool == EditorToolMode.MARKUP,
                tag = "dock_markup",
                onClick = {
                  showTextSpansOverlay = false
                  viewModel.selectTool(EditorToolMode.MARKUP)
                },
              )
            }
            item {
              ToolDockPill(
                label = "Shapes",
                icon = Icons.Rounded.Category,
                selected = selectedTool == EditorToolMode.SHAPE,
                tag = "dock_shapes",
                onClick = {
                  showTextSpansOverlay = false
                  viewModel.selectTool(EditorToolMode.SHAPE)
                },
              )
            }
            item {
              ToolDockPill(
                label = "Draw",
                icon = Icons.Rounded.Brush,
                selected = selectedTool == EditorToolMode.DRAW,
                tag = "dock_draw",
                modifier = Modifier.captureOnboardingTarget(EditorOnboardingTarget.DOCK_CREATIVE),
                onClick = {
                  showTextSpansOverlay = false
                  viewModel.selectTool(EditorToolMode.DRAW)
                },
              )
            }
            item {
              ToolDockPill(
                label = "Redact",
                icon = Icons.Rounded.Block,
                selected = selectedTool == EditorToolMode.REDACT,
                tag = "dock_redact",
                modifier = Modifier.captureOnboardingTarget(EditorOnboardingTarget.DOCK_REDACT_SIGN),
                onClick = {
                  showTextSpansOverlay = false
                  viewModel.selectTool(EditorToolMode.REDACT)
                },
              )
            }
            item {
              ToolDockPill(
                label = "AI Sign",
                icon = Icons.Rounded.Draw,
                selected = false,
                tag = "dock_ai_sign",
                onClick = { showSignatureDialog = true },
              )
            }
            item {
              ToolDockPill(
                label = "Pages",
                icon = Icons.Rounded.Layers,
                selected = false,
                tag = "dock_pages",
                onClick = { showPageOrganizer = true },
              )
            }
          }
        }
      }
    },
  ) { innerPadding ->
    Box(
      modifier = Modifier.fillMaxSize().padding(innerPadding).background(MaterialTheme.colorScheme.background),
      contentAlignment = Alignment.Center,
    ) {
      when {
        isLoading -> {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            CircularProgressIndicator()
            Text("Opening PDF editor...", style = MaterialTheme.typography.bodyMedium)
          }
        }
        errorMessage != null -> {
          Box(
            modifier = Modifier.padding(24.dp).widthIn(max = 460.dp),
            contentAlignment = Alignment.Center,
          ) {
            PocketEmptyStateCard(
              icon = Icons.Rounded.Description,
              title = "Unable to Open PDF",
              subtitle = errorMessage.orEmpty(),
              primaryCtaText = "Back",
              primaryCtaIcon = Icons.AutoMirrored.Rounded.ArrowBack,
              onPrimaryCta = onBack,
            )
          }
        }
        else -> {
          Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            // Contextual Mode Strip
            ContextualToolBanner(
              selectedTool = selectedTool,
              extractedSpanCount = extractedSpans.size,
              drawColor = drawColor,
              drawWidthPt = drawWidthPt,
              markupType = markupType,
              markupColor = markupColor,
              shapeType = shapeType,
              shapeColor = shapeColor,
              redactColor = redactColor,
              onDrawColor = { drawColor = it },
              onDrawWidth = { drawWidthPt = it },
              onMarkupType = { markupType = it },
              onMarkupColor = { markupColor = it },
              onShapeType = { shapeType = it },
              onShapeColor = { shapeColor = it },
              onRedactColor = { redactColor = it },
            )

            // Main Canvas
            Box(modifier = Modifier.weight(1f).fillMaxWidth().widthIn(max = 720.dp)) {
              EditPdfCanvas(
                pageSpec = currentPageSpec,
                pageBitmap = currentPageBitmap,
                extractedSpans = extractedSpans,
                selectedTool = selectedTool,
                selectedLayerId = selectedLayerId,
                showTextSpansOverlay = showTextSpansOverlay,
                zoomScale = zoomScale,
                panOffset = panOffset,
                displayZoomScale = animatedZoom,
                displayPanOffset = Offset(animatedPanX, animatedPanY),
                activeDrawColor = drawColor,
                activeDrawWidthPt = drawWidthPt,
                activeMarkupType = markupType,
                activeMarkupColor = markupColor,
                activeShapeType = shapeType,
                activeShapeColor = shapeColor,
                activeRedactColor = redactColor,
                onZoomPanChange = { nextZoom, nextPan, isGesture ->
                  isPinching = isGesture
                  zoomScale = nextZoom
                  panOffset = nextPan
                },
                onSelectLayer = viewModel::selectLayer,
                onBeginDragLayer = viewModel::beginGestureCheckpoint,
                onDragLayerMove = viewModel::updateLayerInPlace,
                onEndDragLayer = viewModel::endGestureCheckpoint,
                onDoubleTapTextLayer = { txt ->
                  isEditingExistingTextLayer = true
                  editingTextLayerPair = txt to null
                },
                onTapExtractedSpan = { span ->
                  val replacement = viewModel.createReplacementLayerFromSpan(span)
                  isEditingExistingTextLayer = false
                  editingTextLayerPair = replacement to span
                },
                onTapToAddTextAt = { nx, ny ->
                  isEditingExistingTextLayer = false
                  editingTextLayerPair =
                    PdfEditLayer.TextLayer(
                      text = "",
                      normCenterX = nx,
                      normCenterY = ny,
                      isBoxed = selectedTool == EditorToolMode.TEXT_BOX,
                    ) to null
                },
                onCommitDoodle = { strokes -> viewModel.addDoodleLayer(strokes) },
                onCommitDragMarkup = { sx, sy, ex, ey ->
                  viewModel.addLayer(
                    PdfEditLayer.MarkupLayer(
                      markupType = markupType,
                      normLeft = min(sx, ex),
                      normTop = min(sy, ey),
                      normRight = max(sx, ex),
                      normBottom = max(sy, ey),
                      colorArgb = markupColor.toArgb(),
                    ),
                    selectAfter = false,
                  )
                },
                onCommitDragShape = { sx, sy, ex, ey ->
                  viewModel.addLayer(
                    PdfEditLayer.ShapeLayer(
                      shapeType = shapeType,
                      startNormX = sx,
                      startNormY = sy,
                      endNormX = ex,
                      endNormY = ey,
                      strokeColorArgb = shapeColor.toArgb(),
                    ),
                    selectAfter = true,
                  )
                },
                onCommitDragRedact = { sx, sy, ex, ey ->
                  viewModel.addLayer(
                    PdfEditLayer.RedactionLayer(
                      normLeft = min(sx, ex),
                      normTop = min(sy, ey),
                      normRight = max(sx, ex),
                      normBottom = max(sy, ey),
                      fillColorArgb = redactColor.toArgb(),
                    ),
                    selectAfter = true,
                  )
                },
              )
            }

            AnimatedVisibility(
              visible = selectedLayer != null,
              enter = PocketMotionSpecs.panelEnter(reducedMotion),
              exit = PocketMotionSpecs.panelExit(reducedMotion),
            ) {
              selectedLayer?.let { layer ->
                SelectedLayerInspectorStrip(
                  layer = layer,
                  onEditText = { txt ->
                    isEditingExistingTextLayer = true
                    editingTextLayerPair = txt to null
                  },
                  onUpdateLayer = viewModel::updateLayerWithUndo,
                  onDelete = viewModel::deleteSelectedLayer,
                  onClearSelection = { viewModel.selectLayer(null) },
                )
              }
            }
          }
        }
      }

      AnimatedVisibility(
        visible = isBusyBuilding,
        enter = fadeIn(tween(PocketMotionSpecs.duration(180, reducedMotion))),
        exit = fadeOut(tween(PocketMotionSpecs.duration(140, reducedMotion))),
      ) {
        val animatedBuildProgress by
          animateFloatAsState(
            targetValue = buildProgress.coerceIn(0f, 1f),
            animationSpec = tween(PocketMotionSpecs.duration(220, reducedMotion)),
            label = "edit_pdf_build_progress",
          )
        Surface(
          color = Color.Black.copy(alpha = 0.45f),
          modifier = Modifier.fillMaxSize(),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Surface(
              shape = RoundedCornerShape(16.dp),
              color = MaterialTheme.colorScheme.surface,
              border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
              modifier = Modifier.padding(24.dp).widthIn(max = 320.dp),
            ) {
              Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Text(buildProgressText.ifBlank { "Processing PDF..." }, fontWeight = FontWeight.Bold)
                LinearProgressIndicator(progress = { animatedBuildProgress }, modifier = Modifier.fillMaxWidth())
              }
            }
          }
        }
      }
    }
  }

  EditPdfOnboardingOverlay(
    visible = showOnboardingOverlay,
    steps = onboardingSteps,
    currentStepIndex = onboardingStepIndex,
    targetBounds = onboardingTargetBounds,
    onSelectStep = { nextIdx ->
      onboardingStepIndex = nextIdx.coerceIn(0, onboardingSteps.lastIndex)
    },
    onNext = {
      if (onboardingStepIndex < onboardingSteps.lastIndex) {
        onboardingStepIndex += 1
      } else {
        dismissOnboardingTour()
      }
    },
    onBackStep = {
      if (onboardingStepIndex > 0) {
        onboardingStepIndex -= 1
      }
    },
    onSkip = { dismissOnboardingTour() },
    onFinish = { dismissOnboardingTour() },
  )
  }

  // Modals
  if (session?.isEncryptedLocked == true) {
    EncryptedPdfUnlockDialog(
      fileName = session?.displayName ?: "Encrypted PDF",
      onUnlock = viewModel::unlockEncryptedDocument,
      onCancel = onBack,
    )
  }

  editingTextLayerPair?.let { (layer, span) ->
    TextLayerEditorDialog(
      initialLayer = layer,
      sourceSpan = span,
      isMatchingFont = isMatchingFont,
      aiSuggestion = aiFontSuggestion,
      onRequestAiFontMatch = { draft, refSpan ->
        val l = (draft.normCenterX - draft.widthFraction * 0.45f).coerceIn(0f, 0.95f)
        val r = (draft.normCenterX + draft.widthFraction * 0.45f).coerceIn(l + 0.05f, 1f)
        val t = (refSpan?.normTop ?: (draft.normCenterY - 0.04f)).coerceIn(0f, 0.95f)
        val b = (refSpan?.normBottom ?: (draft.normCenterY + 0.04f)).coerceIn(t + 0.03f, 1f)
        viewModel.runAiFontMatch(l, t, r, b, refSpan, isOnline)
      },
      onClearSuggestion = viewModel::clearAiFontSuggestion,
      onConfirm = { updated ->
        if (isEditingExistingTextLayer) viewModel.updateLayerWithUndo(updated)
        else viewModel.addLayer(updated, selectAfter = true)
        editingTextLayerPair = null
      },
      onDismiss = { editingTextLayerPair = null },
    )
  }

  if (showSignatureDialog) {
    IntegratedAiSignatureDialog(
      pageBitmap = currentPageBitmap,
      isAnalyzing = isAnalyzingSignature,
      analysis = aiSignatureAnalysis,
      isOnline = isOnline,
      onAnalyzePage = viewModel::analyzePageForSignature,
      onInsertSignature = { bmp, inkArgb, autoContrast, nx, ny, wf, rot, op ->
        showSignatureDialog = false
        viewModel.addSignatureBitmapLayer(bmp, inkArgb, autoContrast, nx, ny, wf, rot, op)
      },
      onDismiss = { showSignatureDialog = false },
    )
  }

  if (showPageOrganizer) {
    PageOrganizerDialog(
      pages = pages,
      currentPageIndex = currentPageIndex,
      onSelectPage = viewModel::selectPage,
      onRotatePage = { idx -> viewModel.rotatePage(idx, 90) },
      onMovePage = viewModel::movePage,
      onDuplicatePage = viewModel::duplicatePage,
      onDeletePage = viewModel::deletePage,
      onInsertBlankPage = viewModel::insertBlankPageAfterCurrent,
      onInsertImagePage = {
        showPageOrganizer = false
        imagePagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
      },
      onDismiss = { showPageOrganizer = false },
    )
  }

  if (showRedactionConfirmForPreview) {
    RedactionConfirmationDialog(
      redactionCount = totalRedactions,
      onConfirmProceed = {
        showRedactionConfirmForPreview = false
        viewModel.buildFinalPreview()
      },
      onDismiss = { showRedactionConfirmForPreview = false },
    )
  }

  if (showPreviewSaveModal) {
    FinalPreviewAndSaveDialog(
      defaultFileName = session?.displayName ?: "Edited_Document.pdf",
      totalPages = pages.size,
      totalEdits = totalEdits,
      hasRedactions = totalRedactions > 0,
      canOverwriteOriginal = session?.canAttemptDirectOverwrite == true,
      previewBitmaps = previewBitmaps,
      onSaveCopyToLibrary = { name ->
        showPreviewSaveModal = false
        viewModel.clearPreview()
        viewModel.saveCopyToLibrary(name, onSavedToLibrary)
      },
      onSaveAsSaf = { name ->
        val safeName = if (name.lowercase().endsWith(".pdf")) name else "$name.pdf"
        safSaveAsLauncher.launch(safeName)
      },
      onOverwriteOriginal = {
        showPreviewSaveModal = false
        viewModel.clearPreview()
        viewModel.overwriteOriginalInLibrary(onSavedToLibrary)
      },
      onDismiss = {
        showPreviewSaveModal = false
        viewModel.clearPreview()
      },
    )
  }

  if (showUnsavedExitGuard) {
    UnsavedChangesExitDialog(
      onDiscardAndExit = {
        showUnsavedExitGuard = false
        onBack()
      },
      onSaveBeforeExit = {
        showUnsavedExitGuard = false
        startPreviewOrSaveFlow()
      },
      onKeepEditing = { showUnsavedExitGuard = false },
    )
  }
}

@Composable
private fun ToolDockPill(
  label: String,
  icon: ImageVector,
  selected: Boolean,
  tag: String,
  modifier: Modifier = Modifier,
  onClick: () -> Unit,
) {
  val reducedMotion = rememberPrefersReducedMotion()
  val interactionSource = remember { MutableInteractionSource() }
  val containerColor by
    animateColorAsState(
      targetValue = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
      animationSpec = tween(PocketMotionSpecs.duration(170, reducedMotion)),
      label = "dock_pill_bg",
    )
  val borderColor by
    animateColorAsState(
      targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
      animationSpec = tween(PocketMotionSpecs.duration(170, reducedMotion)),
      label = "dock_pill_border",
    )
  val iconTint by
    animateColorAsState(
      targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
      animationSpec = tween(PocketMotionSpecs.duration(170, reducedMotion)),
      label = "dock_pill_tint",
    )
  val iconScale by
    animateFloatAsState(
      targetValue = if (selected) 1.08f else 1f,
      animationSpec = PocketMotionSpecs.quickSpring(reducedMotion),
      label = "dock_pill_icon_scale",
    )

  Surface(
    shape = RoundedCornerShape(12.dp),
    color = containerColor,
    border = BorderStroke(width = if (selected) 1.6.dp else 1.dp, color = borderColor),
    interactionSource = interactionSource,
    onClick = onClick,
    modifier =
      modifier
        .height(52.dp)
        .pocketPressScale(interactionSource, pressedScale = 0.94f, reducedMotion = reducedMotion)
        .testTag(tag),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = label,
        tint = iconTint,
        modifier =
          Modifier.size(18.dp).graphicsLayer {
            scaleX = iconScale
            scaleY = iconScale
          },
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
        maxLines = 1,
      )
    }
  }
}

@Composable
private fun ContextualToolBanner(
  selectedTool: EditorToolMode,
  extractedSpanCount: Int,
  drawColor: Color,
  drawWidthPt: Float,
  markupType: TextMarkupType,
  markupColor: Color,
  shapeType: PdfShapeType,
  shapeColor: Color,
  redactColor: Color,
  onDrawColor: (Color) -> Unit,
  onDrawWidth: (Float) -> Unit,
  onMarkupType: (TextMarkupType) -> Unit,
  onMarkupColor: (Color) -> Unit,
  onShapeType: (PdfShapeType) -> Unit,
  onShapeColor: (Color) -> Unit,
  onRedactColor: (Color) -> Unit,
) {
  val reducedMotion = rememberPrefersReducedMotion()
  val inkPalette =
    remember {
      listOf(Color(0xFFD61F26), Color(0xFF1D4ED8), Color(0xFF111827), Color(0xFF15803D), Color(0xFFFACC15))
    }

  AnimatedContent(
    targetState = selectedTool,
    transitionSpec = { PocketMotionSpecs.contentSwapTransform(reducedMotion) },
    label = "edit_pdf_tool_banner",
  ) { tool ->
    when (tool) {
      EditorToolMode.REPLACE_TEXT -> {
        Surface(color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.fillMaxWidth()) {
          Text(
            text =
              if (extractedSpanCount > 0) {
                "Detected $extractedSpanCount PDF text spans — tap any dashed box to Cover & Replace with AI Font Match."
              } else {
                "No embedded PDF text layer found on this page (scanned/image PDF). Use Add Text, Whiteout, or AI Sign."
              },
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
          )
        }
      }
      EditorToolMode.DRAW -> {
        Row(
          modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant).padding(horizontal = 8.dp, vertical = 2.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(
            modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            inkPalette.forEach { col ->
              ColorDot(col, selected = col == drawColor, onClick = { onDrawColor(col) })
            }
          }
          Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(2.5f to "S", 4.5f to "M", 8f to "L").forEach { (w, lbl) ->
              FilterChip(selected = drawWidthPt == w, onClick = { onDrawWidth(w) }, label = { Text(lbl) })
            }
          }
        }
      }
      EditorToolMode.MARKUP -> {
        LazyRow(
          modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant).padding(horizontal = 10.dp, vertical = 2.dp),
          horizontalArrangement = Arrangement.spacedBy(4.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          items(TextMarkupType.entries) { mt ->
            FilterChip(selected = markupType == mt, onClick = { onMarkupType(mt) }, label = { Text(mt.label) })
          }
          items(inkPalette) { col ->
            ColorDot(col, selected = col == markupColor, onClick = { onMarkupColor(col) })
          }
        }
      }
      EditorToolMode.SHAPE -> {
        LazyRow(
          modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant).padding(horizontal = 10.dp, vertical = 2.dp),
          horizontalArrangement = Arrangement.spacedBy(4.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          items(PdfShapeType.entries) { st ->
            FilterChip(selected = shapeType == st, onClick = { onShapeType(st) }, label = { Text(st.label) })
          }
          items(inkPalette) { col ->
            ColorDot(col, selected = col == shapeColor, onClick = { onShapeColor(col) })
          }
        }
      }
      EditorToolMode.REDACT -> {
        Row(
          modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)).padding(horizontal = 10.dp, vertical = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text("Drag to Redact:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
          FilterChip(
            selected = redactColor == Color.Black,
            onClick = { onRedactColor(Color.Black) },
            label = { Text("Blackout") },
          )
          FilterChip(
            selected = redactColor == Color.White,
            onClick = { onRedactColor(Color.White) },
            label = { Text("Whiteout") },
          )
        }
      }
      else -> Spacer(Modifier.height(0.dp))
    }
  }
}

@Composable
private fun ColorDot(color: Color, selected: Boolean, onClick: () -> Unit) {
  val reducedMotion = rememberPrefersReducedMotion()
  val interactionSource = remember { MutableInteractionSource() }
  val scale by
    animateFloatAsState(
      targetValue = if (selected) 1.12f else 1f,
      animationSpec = PocketMotionSpecs.quickSpring(reducedMotion),
      label = "color_dot_scale",
    )
  Box(
    contentAlignment = Alignment.Center,
    modifier =
      Modifier.size(48.dp)
        .clip(CircleShape)
        .clickable(interactionSource = interactionSource, indication = androidx.compose.material3.ripple(), onClick = onClick),
  ) {
    Box(
      modifier =
        Modifier.size(24.dp)
          .pocketPressScale(interactionSource, pressedScale = 0.88f, reducedMotion = reducedMotion)
          .graphicsLayer {
            scaleX = scale
            scaleY = scale
          }
          .clip(CircleShape)
          .background(color)
          .border(
            width = if (selected) 2.6.dp else 1.2.dp,
            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline,
            shape = CircleShape,
          )
    )
  }
}
