package com.example.ui.screens.editpdf

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ManagedPdfEntity
import com.example.pdf.DEFAULT_ADD_TEXT_FONT_SIZE_SP
import com.example.pdf.EditorFontFamily
import com.example.pdf.EditorTextAlignment
import com.example.pdf.EditorToolMode
import com.example.pdf.FontMatchQuality
import com.example.pdf.PdfEditLayer
import com.example.pdf.PdfShapeType
import com.example.pdf.PdfTextEditOp
import com.example.pdf.PdfTextSpanElement
import com.example.pdf.PdfZoomFitMode
import com.example.pdf.TextMarkupType
import com.example.ui.components.PocketEmptyStateCard
import com.example.ui.theme.PocketActionButton
import com.example.ui.theme.PocketMotionSpecs
import com.example.ui.theme.PocketOutlinedActionButton
import com.example.ui.theme.SketchCard
import com.example.ui.theme.SketchDivider
import com.example.ui.theme.rememberPrefersReducedMotion
import kotlin.math.max
import kotlin.math.min

private const val EDITOR_PREFS_NAME = "pocket_pdf_prefs"
internal const val KEY_EDITOR_ONBOARDING_SEEN = "edit_pdf_toolbar_onboarding_seen_v1"

@Composable
fun EditPdfWorkspaceScreen(
  viewModel: EditPdfViewModel,
  sourceUriString: String?,
  managedPdfId: Long?,
  isOnline: Boolean,
  onSavedToLibrary: (ManagedPdfEntity) -> Unit,
  onBack: () -> Unit,
  showOnboardingOverride: Boolean? = null,
  initialPageIndex: Int = 0,
  hasExplicitInitialPage: Boolean = false,
) {
  LaunchedEffect(sourceUriString, managedPdfId, initialPageIndex, hasExplicitInitialPage) {
    viewModel.loadDocument(
      sourceUriString = sourceUriString,
      managedPdfId = managedPdfId,
      initialPageIndex = initialPageIndex,
      hasExplicitInitialPage = hasExplicitInitialPage,
    )
  }

  val session by viewModel.session.collectAsStateWithLifecycle()
  val pages by viewModel.pages.collectAsStateWithLifecycle()
  val currentPageIndex by viewModel.currentPageIndex.collectAsStateWithLifecycle()
  val currentPageBitmap by viewModel.currentPageBitmap.collectAsStateWithLifecycle()
  val extractedSpans by viewModel.extractedSpans.collectAsStateWithLifecycle()
  val pageTextAnalysis by viewModel.pageTextAnalysis.collectAsStateWithLifecycle()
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
  val scanProgress by viewModel.scanProgress.collectAsStateWithLifecycle()
  val inlineEditSession by viewModel.inlineEditSession.collectAsStateWithLifecycle()
  val importedFonts by viewModel.importedFonts.collectAsStateWithLifecycle()
  val copiedLayerClipboard by viewModel.copiedLayerClipboard.collectAsStateWithLifecycle()

  val clipboardManager = LocalClipboardManager.current
  val reducedMotion = rememberPrefersReducedMotion()
  var fitMode by remember { mutableStateOf(PdfZoomFitMode.FIT_PAGE) }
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

  // Workspace layout & organization states
  var activeCategory by remember { mutableStateOf<WorkspaceToolCategory?>(null) }
  var isFullScreen by remember { mutableStateOf(false) }
  var showMoreToolsSheet by remember { mutableStateOf(false) }
  var showFontPickerDialog by remember { mutableStateOf(false) }

  val hostView = LocalView.current
  val hostContext = LocalContext.current
  DisposableEffect(isFullScreen, hostView, hostContext) {
    val activity = hostContext.findEditActivity()
    val window = activity?.window
    if (window != null && !hostView.isInEditMode) {
      val controller = WindowCompat.getInsetsController(window, hostView)
      if (isFullScreen) {
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
      } else {
        controller.show(WindowInsetsCompat.Type.systemBars())
      }
    }
    onDispose {
      val disposeWindow = activity?.window
      if (isFullScreen && disposeWindow != null && !hostView.isInEditMode) {
        WindowCompat.getInsetsController(disposeWindow, hostView)
          .show(WindowInsetsCompat.Type.systemBars())
      }
    }
  }

  // Contextual sub-options
  var defaultTextFont by remember { mutableStateOf(EditorFontFamily.SANS) }
  var defaultTextSizeSp by remember { mutableFloatStateOf(DEFAULT_ADD_TEXT_FONT_SIZE_SP) }
  var defaultTextColorArgb by remember { mutableIntStateOf(Color.Black.toArgb()) }
  var defaultTextAlignment by remember { mutableStateOf(EditorTextAlignment.LEFT) }
  var drawColor by remember { mutableStateOf(Color(0xFFD61F26)) }
  var drawWidthPt by remember { mutableFloatStateOf(4.5f) }
  var markupType by remember { mutableStateOf(TextMarkupType.HIGHLIGHT) }
  var markupColor by remember { mutableStateOf(Color(0xFFFACC15)) }
  var markupStrokeWidthPt by remember { mutableFloatStateOf(2.4f) }
  var shapeType by remember { mutableStateOf(PdfShapeType.RECTANGLE) }
  var shapeColor by remember { mutableStateOf(Color(0xFFD61F26)) }
  var shapeStrokeWidthPt by remember { mutableFloatStateOf(2.6f) }
  var redactColor by remember { mutableStateOf(Color.Black) }

  // Active modals
  var editingTextLayerPair by remember { mutableStateOf<Pair<PdfEditLayer.TextLayer, PdfTextSpanElement?>?>(null) }
  var isEditingExistingTextLayer by remember { mutableStateOf(false) }
  var editingPdfTextSpanPair by remember { mutableStateOf<Pair<PdfTextEditOp, PdfTextSpanElement?>?>(null) }
  var editingSpanAlreadyExists by remember { mutableStateOf(false) }
  var croppingImageLayer by remember { mutableStateOf<PdfEditLayer.ImageLayer?>(null) }
  var showSignatureDialog by remember { mutableStateOf(false) }
  var showPageOrganizer by remember { mutableStateOf(false) }
  var showRedactionConfirmForPreview by remember { mutableStateOf(false) }
  var showPreviewSaveModal by remember { mutableStateOf(false) }
  var showUnsavedExitGuard by remember { mutableStateOf(false) }

  val imageLayerPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) viewModel.addImageFromUri(uri)
    }

  var pendingOrganizerInsertIndex by remember { mutableIntStateOf(-1) }
  var pendingOrganizerReplaceIndex by remember { mutableIntStateOf(-1) }

  val imagePagePicker =
    rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(20)) { uris ->
      val idx = pendingOrganizerInsertIndex
      pendingOrganizerInsertIndex = -1
      if (uris.isNotEmpty()) {
        val targetIdx = if (idx in 0..pages.size) idx else (currentPageIndex + 1).coerceIn(0, pages.size)
        viewModel.insertImagePagesAt(targetIdx, uris)
      }
    }

  val replacePageImagePicker =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      val idx = pendingOrganizerReplaceIndex
      pendingOrganizerReplaceIndex = -1
      if (uri != null && idx in pages.indices) {
        viewModel.replacePageWithImage(idx, uri)
      }
    }

  val fontImportLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) viewModel.importCustomFontFromUri(uri, applyToActiveText = true)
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
    snackbarHost.currentSnackbarData?.dismiss()
    snackbarHost.showSnackbar(msg, duration = SnackbarDuration.Short)
    viewModel.clearStatus()
  }
  LaunchedEffect(selectedLayerId) {
    if (selectedLayerId != null) {
      snackbarHost.currentSnackbarData?.dismiss()
    }
  }
  LaunchedEffect(previewBitmaps) {
    if (previewBitmaps.isNotEmpty()) showPreviewSaveModal = true
  }

  val currentPageSpec = pages.getOrNull(currentPageIndex)
  val selectedLayer = currentPageSpec?.layers?.firstOrNull { it.id == selectedLayerId }
  val activeUnconfirmedSignature =
    (selectedLayer as? PdfEditLayer.SignatureLayer)?.takeIf { !it.isConfirmed }
      ?: currentPageSpec?.layers
        ?.filterIsInstance<PdfEditLayer.SignatureLayer>()
        ?.lastOrNull { !it.isConfirmed }
  val totalRedactions = pages.sumOf { p -> p.layers.count { it is PdfEditLayer.RedactionLayer } }
  val totalEdits =
    pages.sumOf { it.layers.size + it.textEdits.size } +
      pages.count { it.isBlankPage || it.isImagePage || it.rotationDeltaDegrees != 0 }

  fun exitCurrentToolToWorkspace() {
    activeCategory = null
    showTextSpansOverlay = false
    viewModel.selectTool(EditorToolMode.SELECT)
  }

  fun activateTool(mode: EditorToolMode) {
    showTextSpansOverlay = mode == EditorToolMode.REPLACE_TEXT
    viewModel.selectTool(mode)
    val cat = categoryForToolMode(mode)
    if (cat != null) activeCategory = cat
  }

  fun launchAiFontMatch() {
    val selText = selectedLayer as? PdfEditLayer.TextLayer
    val baseLayer =
      selText
        ?: PdfEditLayer.TextLayer(
          text = "Sample matched text",
          fontFamily = defaultTextFont,
          fontSizeSp = defaultTextSizeSp,
          colorArgb = defaultTextColorArgb,
          alignment = defaultTextAlignment,
        )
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
  }

  fun requestExit() {
    when {
      showFontPickerDialog -> showFontPickerDialog = false
      inlineEditSession != null -> viewModel.commitInlineEdit(switchToSelect = false)
      showMoreToolsSheet -> showMoreToolsSheet = false
      isFullScreen -> isFullScreen = false
      hasUnsavedChanges -> showUnsavedExitGuard = true
      else -> onBack()
    }
  }

  fun startPreviewOrSaveFlow() {
    if (inlineEditSession != null) {
      viewModel.commitInlineEdit(switchToSelect = false)
    }
    if (totalRedactions > 0) showRedactionConfirmForPreview = true
    else viewModel.buildFinalPreview()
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
      activeCategory = null
      val step = onboardingSteps.getOrNull(onboardingStepIndex) ?: return@LaunchedEffect
      dockListState.animateScrollToItem(step.dockScrollIndex.coerceIn(0, 5))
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
        else -> showTextSpansOverlay = false
      }
    }
  }

  fun dismissOnboardingTour() {
    showOnboardingOverlay = false
    exitCurrentToolToWorkspace()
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

  Box(modifier = Modifier.fillMaxSize().onGloballyPositioned { rootLayoutCoords = it }) {
    Scaffold(
      containerColor = Color.Transparent,
      contentWindowInsets = WindowInsets(0, 0, 0, 0),
      modifier = Modifier.fillMaxSize().testTag("edit_pdf_workspace_screen"),
      snackbarHost = {
        SnackbarHost(
          hostState = snackbarHost,
          modifier =
            Modifier.padding(
              bottom = if (selectedLayer != null || activeUnconfirmedSignature != null) 72.dp else 4.dp
            ),
        )
      },
      topBar = {
        AnimatedVisibility(
          visible = !isFullScreen,
          enter = expandVertically() + fadeIn(tween(PocketMotionSpecs.duration(180, reducedMotion))),
          exit = shrinkVertically() + fadeOut(tween(PocketMotionSpecs.duration(140, reducedMotion))),
        ) {
          WorkspaceCompactTopBar(
            title = session?.displayName?.removeSuffix(".pdf") ?: "Edit PDF",
            pageCount = pages.size,
            currentPageIndex = currentPageIndex,
            hasUnsavedChanges = hasUnsavedChanges,
            canUndo = canUndo,
            canRedo = canRedo,
            isBusyBuilding = isBusyBuilding,
            topActionsModifier = Modifier.captureOnboardingTarget(EditorOnboardingTarget.TOP_ACTIONS),
            onBack = { requestExit() },
            onUndo = viewModel::undo,
            onRedo = viewModel::redo,
            onPreview = { startPreviewOrSaveFlow() },
            onSave = { startPreviewOrSaveFlow() },
          )
        }
      },
      bottomBar = {
        AnimatedVisibility(
          visible = !isFullScreen,
          enter = expandVertically() + fadeIn(tween(PocketMotionSpecs.duration(180, reducedMotion))),
          exit = shrinkVertically() + fadeOut(tween(PocketMotionSpecs.duration(140, reducedMotion))),
        ) {
          Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier =
                Modifier.fillMaxWidth()
                  .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
                  )
            ) {
              SketchDivider(seed = 23)
              if (pages.isNotEmpty()) {
                WorkspaceCompactUtilityRow(
                  pageCount = pages.size,
                  currentPageIndex = currentPageIndex,
                  zoomScale = zoomScale,
                  fitMode = fitMode,
                  onPrevPage = {
                    isPinching = false
                    viewModel.selectPage(currentPageIndex - 1)
                  },
                  onNextPage = {
                    isPinching = false
                    viewModel.selectPage(currentPageIndex + 1)
                  },
                  onOpenPageOrganizer = { showPageOrganizer = true },
                  onCycleFitMode = {
                    isPinching = false
                    fitMode =
                      when (fitMode) {
                        PdfZoomFitMode.FIT_PAGE -> PdfZoomFitMode.FIT_WIDTH
                        PdfZoomFitMode.FIT_WIDTH -> PdfZoomFitMode.ACTUAL_SIZE
                        PdfZoomFitMode.ACTUAL_SIZE -> PdfZoomFitMode.FIT_PAGE
                      }
                    zoomScale = 1f
                    panOffset = Offset.Zero
                  },
                  onZoomOut = {
                    isPinching = false
                    val next = (zoomScale - 0.5f).coerceAtLeast(1f)
                    zoomScale = next
                    if (next <= 1f) panOffset = Offset.Zero
                  },
                  onResetZoom = {
                    isPinching = false
                    zoomScale = 1f
                    panOffset = Offset.Zero
                  },
                  onZoomIn = {
                    isPinching = false
                    zoomScale = (zoomScale + 0.5f).coerceAtMost(5f)
                  },
                  onToggleFullScreen = { isFullScreen = true },
                )
              }
              WorkspaceCategoryDock(
                dockListState = dockListState,
                activeCategory = activeCategory,
                selectedTool = selectedTool,
                canDeleteCurrentPage = pages.size > 1,
                editTargetModifier = Modifier.captureOnboardingTarget(EditorOnboardingTarget.DOCK_SELECT),
                annotateTargetModifier = Modifier.captureOnboardingTarget(EditorOnboardingTarget.DOCK_CREATIVE),
                signTargetModifier = Modifier.captureOnboardingTarget(EditorOnboardingTarget.DOCK_REDACT_SIGN),
                aiTargetModifier = Modifier.captureOnboardingTarget(EditorOnboardingTarget.DOCK_REPLACE_AI),
                moreTargetModifier = Modifier.captureOnboardingTarget(EditorOnboardingTarget.DOCK_TEXT),
                onSelectCategory = { cat ->
                  activeCategory = cat
                  if (cat == WorkspaceToolCategory.PAGES && selectedTool != EditorToolMode.SELECT) {
                    showTextSpansOverlay = false
                    viewModel.selectTool(EditorToolMode.SELECT)
                  }
                },
                onExitToolOrCategory = { exitCurrentToolToWorkspace() },
                onSelectTool = { mode -> activateTool(mode) },
                onStartAddText = { activateTool(EditorToolMode.ADD_TEXT) },
                onStartTextBox = { activateTool(EditorToolMode.TEXT_BOX) },
                onLaunchImagePicker = {
                  imageLayerPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                onLaunchAiFont = { launchAiFontMatch() },
                onOpenSignature = { showSignatureDialog = true },
                onRotateCurrentPage = { viewModel.rotatePage(currentPageIndex, 90) },
                onDuplicateCurrentPage = { viewModel.duplicatePage(currentPageIndex) },
                onInsertBlankPage = viewModel::insertBlankPageAfterCurrent,
                onDeleteCurrentPage = { viewModel.deletePage(currentPageIndex) },
                onOpenPageOrganizer = { showPageOrganizer = true },
                onOpenMoreTools = { showMoreToolsSheet = true },
              )
            }
          }
        }
      },
    ) { innerPadding ->
      Box(
        modifier =
          Modifier.fillMaxSize()
            .padding(innerPadding)
            .consumeWindowInsets(innerPadding)
            .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
            .let { mod -> if (isFullScreen) mod.imePadding() else mod }
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center,
      ) {
        when {
          isLoading -> {
            EditorScanningOverlay(scanProgress = scanProgress)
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
              if (!isFullScreen) {
                val activeInline = inlineEditSession
                if (activeInline != null) {
                  InlineTextEditingToolbar(
                    inlineSession = activeInline,
                    importedFonts = importedFonts,
                    hasClipboard = copiedLayerClipboard is PdfEditLayer.TextLayer,
                    onOpenFontPicker = { showFontPickerDialog = true },
                    onUpdateOp = viewModel::updateInlineDraftOp,
                    onUpdateLayer = viewModel::updateInlineDraftLayer,
                    onCopy = {
                      viewModel.copyActiveTextToClipboard()?.let { copied ->
                        clipboardManager.setText(AnnotatedString(copied))
                      }
                    },
                    onCut = {
                      viewModel.cutActiveTextLayer()?.let { cut ->
                        clipboardManager.setText(AnnotatedString(cut))
                      }
                    },
                    onPaste = { viewModel.pasteClipboardLayerAt() },
                    onDelete = viewModel::deleteInlineOrSelectedText,
                    onDone = { viewModel.commitInlineEdit(switchToSelect = true) },
                  )
                } else {
                  ContextualToolControlsStrip(
                    selectedTool = selectedTool,
                    extractedSpanCount = extractedSpans.size,
                    pageTextAnalysis = pageTextAnalysis,
                    defaultTextFont = defaultTextFont,
                    defaultTextSizeSp = defaultTextSizeSp,
                    defaultTextColorArgb = defaultTextColorArgb,
                    defaultTextAlignment = defaultTextAlignment,
                    drawColor = drawColor,
                    drawWidthPt = drawWidthPt,
                    markupType = markupType,
                    markupColor = markupColor,
                    markupStrokeWidthPt = markupStrokeWidthPt,
                    shapeType = shapeType,
                    shapeColor = shapeColor,
                    shapeStrokeWidthPt = shapeStrokeWidthPt,
                    redactColor = redactColor,
                    onDefaultTextFont = { defaultTextFont = it },
                    onDefaultTextSize = { defaultTextSizeSp = it },
                    onDefaultTextColor = { defaultTextColorArgb = it },
                    onDefaultTextAlignment = { defaultTextAlignment = it },
                    onDrawColor = { drawColor = it },
                    onDrawWidth = { drawWidthPt = it },
                    onMarkupType = { markupType = it },
                    onMarkupColor = { markupColor = it },
                    onMarkupStrokeWidth = { markupStrokeWidthPt = it },
                    onShapeType = { shapeType = it },
                    onShapeColor = { shapeColor = it },
                    onShapeStrokeWidth = { shapeStrokeWidthPt = it },
                    onRedactColor = { redactColor = it },
                    onOpenFontLibrary = { showFontPickerDialog = true },
                    onExitTool = { exitCurrentToolToWorkspace() },
                  )
                }
              }

              Box(modifier = Modifier.weight(1f).fillMaxWidth().widthIn(max = 960.dp)) {
                EditPdfCanvas(
                  pageSpec = currentPageSpec,
                  pageBitmap = currentPageBitmap,
                  extractedSpans = extractedSpans,
                  pageWidthPt = pageTextAnalysis?.pageWidthPt ?: 595f,
                  textEdits = currentPageSpec?.textEdits.orEmpty(),
                  selectedTool = selectedTool,
                  selectedLayerId = selectedLayerId,
                  showTextSpansOverlay = showTextSpansOverlay,
                  zoomScale = zoomScale,
                  panOffset = panOffset,
                  displayZoomScale = animatedZoom,
                  displayPanOffset = Offset(animatedPanX, animatedPanY),
                  fitMode = fitMode,
                  inlineEditSession = inlineEditSession,
                  activeDrawColor = drawColor,
                  activeDrawWidthPt = drawWidthPt,
                  activeMarkupType = markupType,
                  activeMarkupColor = markupColor,
                  activeMarkupStrokeWidthPt = markupStrokeWidthPt,
                  activeShapeType = shapeType,
                  activeShapeColor = shapeColor,
                  activeShapeStrokeWidthPt = shapeStrokeWidthPt,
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
                  onDoubleTapTextLayer = { txt -> viewModel.startInlineEditForTextLayer(txt) },
                  onTapExtractedSpan = { span -> viewModel.startInlineEditForSpan(span) },
                  onTapTextEdit = { editOp ->
                    val matchingSpan = extractedSpans.firstOrNull { it.id == editOp.targetSpanId }
                    if (matchingSpan != null) {
                      viewModel.startInlineEditForSpan(matchingSpan)
                    } else {
                      editingSpanAlreadyExists = true
                      editingPdfTextSpanPair = editOp to null
                    }
                  },
                  onTapToAddTextAt = { nx, ny ->
                    viewModel.startInlineAddTextAt(
                      normX = nx,
                      normY = ny,
                      boxed = selectedTool == EditorToolMode.TEXT_BOX,
                      preferredFont = defaultTextFont,
                      preferredSizeSp = defaultTextSizeSp,
                      preferredColorArgb = defaultTextColorArgb,
                      preferredAlignment = defaultTextAlignment,
                    )
                  },
                  onInlineDraftOpChange = viewModel::updateInlineDraftOp,
                  onInlineDraftLayerChange = viewModel::updateInlineDraftLayer,
                  onCommitInlineEdit = { viewModel.commitInlineEdit(switchToSelect = false) },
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
                        strokeWidthPt = markupStrokeWidthPt,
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
                        strokeWidthPt = shapeStrokeWidthPt,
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
                visible = activeUnconfirmedSignature != null,
                enter = PocketMotionSpecs.panelEnter(reducedMotion),
                exit = PocketMotionSpecs.panelExit(reducedMotion),
              ) {
                activeUnconfirmedSignature?.let { pendingSig ->
                  SketchCard(
                    seed = 67,
                    modifier =
                      Modifier.fillMaxWidth()
                        .widthIn(max = 960.dp)
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                        .testTag("signature_placement_bar"),
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                  ) {
                    Row(
                      modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                      Text(
                        text = "Drag, resize corners, or rotate",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                      )
                      PocketOutlinedActionButton(
                        onClick = { viewModel.cancelUnconfirmedSignature(pendingSig.id) },
                        text = "Cancel",
                        idleIcon = Icons.Rounded.Close,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("signature_placement_cancel_button"),
                      )
                      PocketActionButton(
                        onClick = { viewModel.confirmSignaturePlacement(pendingSig.id) },
                        text = "Confirm",
                        idleIcon = Icons.Rounded.Check,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("signature_placement_confirm_button"),
                      )
                    }
                  }
                }
              }

              AnimatedVisibility(
                visible = selectedLayer != null && inlineEditSession == null,
                enter = PocketMotionSpecs.panelEnter(reducedMotion),
                exit = PocketMotionSpecs.panelExit(reducedMotion),
              ) {
                selectedLayer?.let { layer ->
                  SelectedLayerInspectorStrip(
                    layer = layer,
                    importedFonts = importedFonts,
                    onEditText = { txt -> viewModel.startInlineEditForTextLayer(txt) },
                    onUpdateLayer = viewModel::updateLayerWithUndo,
                    onOpenFontPicker = { showFontPickerDialog = true },
                    onCopyTextLayer = {
                      viewModel.copyActiveTextToClipboard()?.let { copied ->
                        clipboardManager.setText(AnnotatedString(copied))
                      }
                    },
                    onCutTextLayer = {
                      viewModel.cutActiveTextLayer()?.let { cut ->
                        clipboardManager.setText(AnnotatedString(cut))
                      }
                    },
                    onUnlockSignature = viewModel::unlockSignaturePlacement,
                    onCropImage = { img -> croppingImageLayer = img },
                    onDelete = viewModel::deleteSelectedLayer,
                    onClearSelection = { viewModel.selectLayer(null) },
                  )
                }
              }
            }
          }
        }

        if (isFullScreen && !isLoading && errorMessage == null) {
          FullScreenFloatingOverlay(
            currentPageIndex = currentPageIndex,
            pageCount = pages.size,
            canUndo = canUndo,
            canRedo = canRedo,
            onUndo = viewModel::undo,
            onRedo = viewModel::redo,
            onPrevPage = {
              isPinching = false
              viewModel.selectPage(currentPageIndex - 1)
            },
            onNextPage = {
              isPinching = false
              viewModel.selectPage(currentPageIndex + 1)
            },
            onExitFullScreen = { isFullScreen = false },
            modifier = Modifier.align(Alignment.TopEnd),
          )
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
          Surface(color = Color.Black.copy(alpha = 0.45f), modifier = Modifier.fillMaxSize()) {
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
      onSelectStep = { nextIdx -> onboardingStepIndex = nextIdx.coerceIn(0, onboardingSteps.lastIndex) },
      onNext = {
        if (onboardingStepIndex < onboardingSteps.lastIndex) onboardingStepIndex += 1
        else dismissOnboardingTour()
      },
      onBackStep = { if (onboardingStepIndex > 0) onboardingStepIndex -= 1 },
      onSkip = { dismissOnboardingTour() },
      onFinish = { dismissOnboardingTour() },
    )

    ExpandableMoreToolsSheet(
      visible = showMoreToolsSheet,
      isFullScreen = isFullScreen,
      onDismiss = { showMoreToolsSheet = false },
      onSelectEditTool = { mode -> activateTool(mode) },
      onStartAddText = { activateTool(EditorToolMode.ADD_TEXT) },
      onStartTextBox = { activateTool(EditorToolMode.TEXT_BOX) },
      onInsertImage = {
        imageLayerPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
      },
      onLaunchAiFont = { launchAiFontMatch() },
      onOpenSignature = { showSignatureDialog = true },
      onOpenPageOrganizer = { showPageOrganizer = true },
      onRotateCurrentPage = { viewModel.rotatePage(currentPageIndex, 90) },
      onDuplicateCurrentPage = { viewModel.duplicatePage(currentPageIndex) },
      onInsertBlankPage = viewModel::insertBlankPageAfterCurrent,
      onToggleFullScreen = { isFullScreen = !isFullScreen },
    )
  }

  if (showFontPickerDialog) {
    val activeInline = inlineEditSession
    val selectedTxt = selectedLayer as? PdfEditLayer.TextLayer
    val detectedRawFont: String?
    val quality: FontMatchQuality?
    val activeFamily: EditorFontFamily
    val activeImportedId: String?

    when (activeInline) {
      is InlineTextEditSession.ExistingSpan -> {
        detectedRawFont = activeInline.draftOp.detectedFontRawName
        quality = activeInline.draftOp.fontMatchQuality
        activeFamily = activeInline.draftOp.fontFamily
        activeImportedId = activeInline.draftOp.importedFontId
      }
      is InlineTextEditSession.NewText -> {
        detectedRawFont = null
        quality = null
        activeFamily = activeInline.draftLayer.fontFamily
        activeImportedId = activeInline.draftLayer.importedFontId
      }
      is InlineTextEditSession.ExistingTextLayer -> {
        detectedRawFont = null
        quality = null
        activeFamily = activeInline.draftLayer.fontFamily
        activeImportedId = activeInline.draftLayer.importedFontId
      }
      null -> {
        detectedRawFont = pageTextAnalysis?.detectedFontFamilies?.firstOrNull()
        quality = null
        activeFamily = selectedTxt?.fontFamily ?: defaultTextFont
        activeImportedId = selectedTxt?.importedFontId
      }
    }

    FontPickerAndImportDialog(
      detectedFontName = detectedRawFont,
      matchQuality = quality,
      activeFamily = activeFamily,
      activeImportedFontId = activeImportedId,
      importedFonts = importedFonts,
      onSelectBuiltInFamily = { ff ->
        when (activeInline) {
          is InlineTextEditSession.ExistingSpan -> {
            viewModel.updateInlineDraftOp {
              it.copy(
                fontFamily = ff,
                importedFontId = null,
                overrideFontFamily = true,
              )
            }
          }
          is InlineTextEditSession.NewText,
          is InlineTextEditSession.ExistingTextLayer -> {
            viewModel.updateInlineDraftLayer { it.copy(fontFamily = ff, importedFontId = null) }
          }
          null -> {
            if (selectedTxt != null) {
              viewModel.updateLayerWithUndo(selectedTxt.copy(fontFamily = ff, importedFontId = null))
            } else {
              defaultTextFont = ff
            }
          }
        }
        showFontPickerDialog = false
      },
      onSelectImportedFont = { font ->
        when (activeInline) {
          is InlineTextEditSession.ExistingSpan -> {
            viewModel.updateInlineDraftOp {
              it.copy(
                importedFontId = font.id,
                overrideFontFamily = true,
                fontMatchQuality = FontMatchQuality.IMPORTED_FONT,
              )
            }
          }
          is InlineTextEditSession.NewText,
          is InlineTextEditSession.ExistingTextLayer -> {
            viewModel.updateInlineDraftLayer { it.copy(importedFontId = font.id) }
          }
          null -> {
            if (selectedTxt != null) {
              viewModel.updateLayerWithUndo(selectedTxt.copy(importedFontId = font.id))
            }
          }
        }
        showFontPickerDialog = false
      },
      onDeleteImportedFont = viewModel::deleteCustomFont,
      onLaunchImportFont = {
        fontImportLauncher.launch(
          arrayOf("font/ttf", "font/otf", "application/x-font-ttf", "application/vnd.ms-opentype", "*/*")
        )
      },
      onDismiss = { showFontPickerDialog = false },
    )
  }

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
        showTextSpansOverlay = false
        if (isEditingExistingTextLayer) viewModel.updateLayerWithUndo(updated)
        else viewModel.addLayer(updated, selectAfter = !updated.isReplacementMask)
        editingTextLayerPair = null
      },
      onDismiss = { editingTextLayerPair = null },
    )
  }

  editingPdfTextSpanPair?.let { (editOp, refSpan) ->
    PdfSpanTextEditorDialog(
      initialEdit = editOp,
      sourceSpan = refSpan,
      canRevert = editingSpanAlreadyExists,
      isMatchingFont = isMatchingFont,
      aiSuggestion = aiFontSuggestion,
      onRequestAiFontMatch = { draft, span ->
        viewModel.runAiFontMatch(
          normLeft = draft.normLeft,
          normTop = draft.normTop,
          normRight = draft.normRight,
          normBottom = draft.normBottom,
          extractedSpan = span,
          isOnline = isOnline,
        )
      },
      onClearSuggestion = viewModel::clearAiFontSuggestion,
      onApply = { updated ->
        viewModel.applyStreamTextEdit(updated)
        editingPdfTextSpanPair = null
        showTextSpansOverlay = false
        viewModel.selectTool(EditorToolMode.SELECT)
      },
      onDeleteText = { deleted ->
        viewModel.applyStreamTextEdit(deleted)
        editingPdfTextSpanPair = null
        showTextSpansOverlay = false
        viewModel.selectTool(EditorToolMode.SELECT)
      },
      onRevert = { editId ->
        viewModel.revertStreamTextEdit(editId)
        editingPdfTextSpanPair = null
        showTextSpansOverlay = false
      },
      onDismiss = { editingPdfTextSpanPair = null },
    )
  }

  croppingImageLayer?.let { imgLayer ->
    ImageCropDialog(
      layer = imgLayer,
      onConfirmCrop = { l, t, r, b ->
        viewModel.cropImageLayer(imgLayer.id, l, t, r, b)
        croppingImageLayer = null
      },
      onDismiss = { croppingImageLayer = null },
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
        pendingOrganizerInsertIndex = (currentPageIndex + 1).coerceIn(0, pages.size)
        showPageOrganizer = false
        imagePagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
      },
      onInsertImageAt = { targetIdx ->
        pendingOrganizerInsertIndex = targetIdx
        showPageOrganizer = false
        imagePagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
      },
      onReplacePageWithImage = { targetIdx ->
        pendingOrganizerReplaceIndex = targetIdx
        showPageOrganizer = false
        replacePageImagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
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
        viewModel.discardDraft()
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

private tailrec fun Context.findEditActivity(): Activity? =
  when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findEditActivity()
    else -> null
  }
