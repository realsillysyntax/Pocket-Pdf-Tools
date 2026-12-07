package com.example.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.animation.core.Spring
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Article
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Swipe
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.TextIncrease
import androidx.compose.material.icons.rounded.TextDecrease
import androidx.compose.material.icons.rounded.ViewDay
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.example.data.ManagedPdfEntity
import com.example.pdf.DoodleStrokeData
import com.example.pdf.PageTextClassification
import com.example.pdf.PdfContentTextEditor
import com.example.pdf.PdfEditorEngine
import com.example.pdf.PdfEngine
import com.example.pdf.PdfSearchHighlightBox
import com.example.pdf.PdfSearchMatch
import com.example.pdf.PdfViewerReadingMode
import com.example.pdf.PdfWordBox
import com.example.pdf.PdfZoomFitMode
import com.example.pdf.SmartSignaturePlacement
import com.example.perf.DevicePerformanceTier
import com.example.perf.PerformanceTier
import com.example.ui.ViewerLaunchMode
import com.example.ui.components.DoodleControlsPanel
import com.example.ui.components.InteractiveSignatureOverlay
import com.example.ui.components.PdfPageTextSelectionOverlay
import com.example.ui.components.PdfPasswordDialog
import com.example.ui.components.PdfReaderSwipeConfig
import com.example.ui.components.PdfTextSelectionMath
import com.example.ui.components.PocketEmptyStateCard
import com.example.ui.components.PocketStatusPill
import com.example.ui.components.SignaturePadDialog
import com.example.ui.components.clampPanOffset
import com.example.ui.components.computeFocalZoomPan
import com.example.ui.components.computePageDisplayDimensionsPx
import com.example.ui.components.resolveDoubleTapZoom
import com.example.ui.components.resolveSwipePageDelta
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalPocketThemeIdentity
import com.example.ui.theme.PocketActionButton
import com.example.ui.theme.PocketBounceIconButton
import com.example.ui.theme.PocketMotionSpecs
import com.example.ui.theme.PocketNumericTextStyle
import com.example.ui.theme.PocketOutlinedActionButton
import com.example.ui.theme.PocketTonalActionButton
import com.example.ui.theme.SketchCard
import com.example.ui.theme.SubtleEntranceBox
import com.example.ui.theme.pocketPressScale
import com.example.ui.theme.rememberPrefersReducedMotion
import com.example.ui.theme.sketchPaperBackground
import java.io.File
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfViewerScreen(
  pdf: ManagedPdfEntity?,
  renderVersion: Long,
  initialMode: ViewerLaunchMode = ViewerLaunchMode.VIEW,
  initialReadingMode: PdfViewerReadingMode = PdfViewerReadingMode.CONTINUOUS_VERTICAL,
  initialFitMode: PdfZoomFitMode = PdfZoomFitMode.FIT_WIDTH,
  hasLinkedImageProject: Boolean = false,
  onBack: () -> Unit,
  onRenderPage: suspend (ManagedPdfEntity, Int) -> Bitmap?,
  onCheckEncrypted: suspend (ManagedPdfEntity) -> Boolean,
  onPrintPdf: (ManagedPdfEntity) -> Unit,
  onExportPdf: (ManagedPdfEntity, Uri) -> Unit,
  onOpenEditor: (ManagedPdfEntity) -> Unit,
  onReeditImageProject: ((ManagedPdfEntity) -> Unit)? = null,
  onSharePdf: ((ManagedPdfEntity) -> Unit)? = null,
  onSearchPdf: (suspend (ManagedPdfEntity, String) -> List<PdfSearchMatch>)? = null,
  onUnlockPdf: (ManagedPdfEntity, String) -> Unit = { _, _ -> },
  onAddAnnotation: (ManagedPdfEntity, Int, String) -> Unit = { _, _, _ -> },
  onApplyDoodle: (ManagedPdfEntity, Int, List<DoodleStrokeData>) -> Unit = { _, _, _ -> },
  onApplySignature: (ManagedPdfEntity, Int, Bitmap) -> Unit = { _, _, _ -> },
  onOpenAiSmartSignature: (ManagedPdfEntity, Int) -> Unit = { _, _ -> },
  onRenderCrispPage: (suspend (ManagedPdfEntity, Int, Int) -> Bitmap?)? = null,
  onApplySignatureAt: ((ManagedPdfEntity, Int, Bitmap, Float, Float, Float, Float) -> Unit)? = null,
  onExtractPageAnalysis: (suspend (ManagedPdfEntity, Int) -> PdfContentTextEditor.PageInspectionResult)? = null,
  onRecognizeScannedPageWords: (suspend (ManagedPdfEntity, Int) -> List<PdfWordBox>)? = null,
) {
  val context = LocalContext.current
  val density = LocalDensity.current
  val clipboardManager = LocalClipboardManager.current
  val scope = rememberCoroutineScope()
  val snackbarHostState = remember { SnackbarHostState() }
  val strings = LocalAppStrings.current
  val identity = LocalPocketThemeIdentity.current
  val reducedMotion = rememberPrefersReducedMotion()
  val swipeConfig = remember { PdfReaderSwipeConfig() }
  val perfProfile = remember(context) { DevicePerformanceTier.profile(context) }

  var currentPage by remember { mutableIntStateOf(0) }
  var readingMode by remember(initialReadingMode) { mutableStateOf(initialReadingMode) }
  var fitMode by remember(initialFitMode) { mutableStateOf(initialFitMode) }
  var isMobileViewMode by remember { mutableStateOf(false) }
  var mobileViewFontSizeSp by remember { mutableFloatStateOf(16f) }

  var renderedPageState by remember { mutableStateOf<Pair<Int, Bitmap>?>(null) }
  var crispZoomBitmap by remember { mutableStateOf<Bitmap?>(null) }
  val verticalPageBitmaps = remember { mutableStateMapOf<Int, Bitmap>() }
  val verticalCrispBitmaps = remember { mutableStateMapOf<Int, Bitmap>() }
  val pageAnalysisMap = remember { mutableStateMapOf<Int, PdfContentTextEditor.PageInspectionResult>() }
  val pageOcrWordsMap = remember { mutableStateMapOf<Int, List<PdfWordBox>>() }

  var isLoadingPage by remember { mutableStateOf(false) }
  var isEncrypted by remember { mutableStateOf(false) }

  // Real word-level selection & on-demand OCR state
  var selectedPageIndex by remember { mutableStateOf<Int?>(null) }
  var selectedWordStartIdx by remember { mutableStateOf<Int?>(null) }
  var selectedWordEndIdx by remember { mutableStateOf<Int?>(null) }
  var showSelectTextHintBar by remember { mutableStateOf(false) }
  var scannedOcrPromptPage by remember { mutableStateOf<Int?>(null) }
  var isRunningOcrForPage by remember { mutableStateOf<Int?>(null) }

  // Search state
  var isSearchBarVisible by remember { mutableStateOf(false) }
  var searchQuery by remember { mutableStateOf("") }
  var searchResults by remember { mutableStateOf<List<PdfSearchMatch>>(emptyList()) }
  var activeSearchIndex by remember { mutableIntStateOf(0) }
  var isSearching by remember { mutableStateOf(false) }

  // Pinch-to-zoom, focal pan, double-tap & swipe state
  var zoomScale by remember { mutableFloatStateOf(1f) }
  var savedPreviousZoom by remember { mutableFloatStateOf(swipeConfig.doubleTapZoomScale) }
  var panOffset by remember { mutableStateOf(Offset.Zero) }
  val swipeDragAnim = remember { Animatable(0f) }
  var isGestureActive by remember { mutableStateOf(false) }
  var viewportSize by remember { mutableStateOf(IntSize.Zero) }
  var pageSurfaceSize by remember { mutableStateOf(IntSize.Zero) }

  val animatedZoom by
    animateFloatAsState(
      targetValue = zoomScale,
      animationSpec =
        if (isGestureActive || reducedMotion) snap() else PocketMotionSpecs.quickSpring(reducedMotion),
      label = "viewer_zoom_scale",
    )
  val animatedPanX by
    animateFloatAsState(
      targetValue = panOffset.x,
      animationSpec =
        if (isGestureActive || reducedMotion) snap() else PocketMotionSpecs.quickSpring(reducedMotion),
      label = "viewer_pan_x",
    )
  val animatedPanY by
    animateFloatAsState(
      targetValue = panOffset.y,
      animationSpec =
        if (isGestureActive || reducedMotion) snap() else PocketMotionSpecs.quickSpring(reducedMotion),
      label = "viewer_pan_y",
    )

  var showMoreOptionsSheet by remember { mutableStateOf(false) }
  var showUnlockDialog by remember { mutableStateOf(false) }

  // Preserved direct-tool launch states when entered from Tools shortcuts
  var isDoodleMode by remember { mutableStateOf(initialMode == ViewerLaunchMode.DOODLE) }
  var showSignatureDialog by remember {
    mutableStateOf(initialMode == ViewerLaunchMode.SIGNATURE)
  }
  var showAnnotateDialog by remember {
    mutableStateOf(initialMode == ViewerLaunchMode.ADD_TEXT)
  }

  // Interactive quick-signature placement state
  var pendingQuickSignature by remember { mutableStateOf<Bitmap?>(null) }
  var quickSigPlacement by remember { mutableStateOf(SmartSignaturePlacement(pageIndex = 0)) }
  var isQuickSigSelected by remember { mutableStateOf(true) }
  var isTouchingQuickSig by remember { mutableStateOf(false) }

  val verticalListState = rememberLazyListState()

  fun clearSelection() {
    selectedPageIndex = null
    selectedWordStartIdx = null
    selectedWordEndIdx = null
    showSelectTextHintBar = false
    scannedOcrPromptPage = null
  }

  fun pageWordsFor(pageIdx: Int): List<PdfWordBox> {
    val ocr = pageOcrWordsMap[pageIdx]
    if (!ocr.isNullOrEmpty()) return ocr
    return pageAnalysisMap[pageIdx]?.words.orEmpty()
  }

  suspend fun ensurePageAnalysis(
    doc: ManagedPdfEntity,
    pageIdx: Int,
  ): PdfContentTextEditor.PageInspectionResult? {
    pageAnalysisMap[pageIdx]?.let { return it }
    val extractor =
      onExtractPageAnalysis
        ?: { d, p -> PdfEditorEngine(context).inspectPageText(File(d.filePath), p, 0) }
    val analyzed = runCatching { extractor(doc, pageIdx) }.getOrNull() ?: return null
    pageAnalysisMap[pageIdx] = analyzed
    return analyzed
  }

  suspend fun runOcrOnPage(doc: ManagedPdfEntity, pageIdx: Int): List<PdfWordBox> {
    pageOcrWordsMap[pageIdx]?.let { existing ->
      if (existing.isNotEmpty()) return existing
    }
    isRunningOcrForPage = pageIdx
    return try {
      val recognizer =
        onRecognizeScannedPageWords
          ?: { d, p -> PdfEditorEngine(context).recognizeScannedPageTextWords(File(d.filePath), p, 0) }
      val recognized = runCatching { recognizer(doc, pageIdx) }.getOrDefault(emptyList())
      if (recognized.isNotEmpty()) {
        pageOcrWordsMap[pageIdx] = recognized
        scannedOcrPromptPage = null
      } else {
        snackbarHostState.showSnackbar("No recognizable text found on page ${pageIdx + 1}.")
      }
      recognized
    } finally {
      if (isRunningOcrForPage == pageIdx) {
        isRunningOcrForPage = null
      }
    }
  }

  fun performShare(doc: ManagedPdfEntity) {
    if (onSharePdf != null) {
      onSharePdf(doc)
      return
    }
    val file = File(doc.filePath)
    if (!file.exists()) {
      scope.launch { snackbarHostState.showSnackbar("PDF file not available to share.") }
      return
    }
    runCatching {
      val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
      val intent =
        Intent(Intent.ACTION_SEND).apply {
          type = "application/pdf"
          putExtra(Intent.EXTRA_STREAM, uri)
          putExtra(Intent.EXTRA_SUBJECT, doc.displayName)
          addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
      context.startActivity(Intent.createChooser(intent, "Share PDF"))
    }.onFailure {
      scope.launch { snackbarHostState.showSnackbar("Unable to share this PDF.") }
    }
  }

  suspend fun executeSearch(doc: ManagedPdfEntity, rawQuery: String) {
    val clean = rawQuery.trim()
    if (clean.isEmpty()) {
      searchResults = emptyList()
      activeSearchIndex = 0
      return
    }
    isSearching = true
    try {
      val digitalMatches =
        runCatching {
          val fn = onSearchPdf ?: { d, q -> PdfEngine(context).searchTextInPdf(File(d.filePath), q) }
          fn(doc, clean)
        }.getOrDefault(emptyList())
      // Also search cached OCR words for scanned pages if not matched digitally
      val digitalPages = digitalMatches.map { it.pageIndex }.toSet()
      val queryLower = clean.lowercase()
      val ocrMatches =
        pageOcrWordsMap.entries
          .filter { (pageIdx, words) -> pageIdx !in digitalPages && words.isNotEmpty() }
          .mapNotNull { (pageIdx, words) ->
            val hitWords = words.filter { it.text.lowercase().contains(queryLower) }
            if (hitWords.isEmpty()) {
              null
            } else {
              val snippet = words.joinToString(" ") { it.text }.take(90)
              PdfSearchMatch(
                pageIndex = pageIdx,
                snippet = snippet,
                highlightBoxes =
                  hitWords.map {
                    PdfSearchHighlightBox(it.normLeft, it.normTop, it.normRight, it.normBottom)
                  },
              )
            }
          }
      val combined = (digitalMatches + ocrMatches).sortedBy { it.pageIndex }
      searchResults = combined
      activeSearchIndex = 0
      val firstMatch = combined.firstOrNull()
      if (firstMatch != null) {
        currentPage = firstMatch.pageIndex
        if (readingMode == PdfViewerReadingMode.CONTINUOUS_VERTICAL && !isMobileViewMode) {
          verticalListState.animateScrollToItem(firstMatch.pageIndex)
        }
      }
    } finally {
      isSearching = false
    }
  }

  LaunchedEffect(pdf?.id, renderVersion) {
    verticalPageBitmaps.clear()
    verticalCrispBitmaps.clear()
    pageAnalysisMap.clear()
    pageOcrWordsMap.clear()
    clearSelection()
    searchResults = emptyList()
    activeSearchIndex = 0
  }

  LaunchedEffect(currentPage, readingMode) {
    if (readingMode == PdfViewerReadingMode.PAGINATED_HORIZONTAL) {
      isGestureActive = false
      zoomScale = 1f
      panOffset = Offset.Zero
      swipeDragAnim.snapTo(0f)
      crispZoomBitmap = null
    }
  }

  LaunchedEffect(isDoodleMode, fitMode, readingMode) {
    isGestureActive = false
    zoomScale = 1f
    panOffset = Offset.Zero
    swipeDragAnim.snapTo(0f)
    crispZoomBitmap = null
  }

  LaunchedEffect(readingMode, isDoodleMode) {
    if (isDoodleMode && readingMode != PdfViewerReadingMode.PAGINATED_HORIZONTAL) {
      readingMode = PdfViewerReadingMode.PAGINATED_HORIZONTAL
    }
  }

  // Extract digital words lazily for current page (instant double-tap/long-press without running OCR!)
  LaunchedEffect(pdf?.id, currentPage, renderVersion, isEncrypted) {
    val activePdf = pdf ?: return@LaunchedEffect
    if (!isEncrypted && pageAnalysisMap[currentPage] == null) {
      ensurePageAnalysis(activePdf, currentPage)
    }
  }

  // Mobile View loads digital text per page (skipping OCR unless requested)
  LaunchedEffect(isMobileViewMode, pdf?.id, renderVersion) {
    val activePdf = pdf ?: return@LaunchedEffect
    if (isMobileViewMode && !isEncrypted) {
      for (p in 0 until activePdf.pageCount) {
        if (pageAnalysisMap[p] == null) {
          ensurePageAnalysis(activePdf, p)
        }
      }
    }
  }

  LaunchedEffect(pdf?.id, pdf?.modifiedAtMs, currentPage, renderVersion, zoomScale >= 1.75f, isGestureActive) {
    if (pdf == null || isEncrypted) {
      crispZoomBitmap = null
      return@LaunchedEffect
    }
    if (zoomScale < 1.45f) {
      crispZoomBitmap = null
      return@LaunchedEffect
    }
    if (!isGestureActive && zoomScale >= 1.75f && perfProfile.tier != PerformanceTier.LOW && onRenderCrispPage != null) {
      val clamped = currentPage.coerceIn(0, (pdf.pageCount - 1).coerceAtLeast(0))
      val hiRes = runCatching { onRenderCrispPage(pdf, clamped, 2160) }.getOrNull()
      if (hiRes != null && zoomScale >= 1.75f && currentPage == clamped) {
        if (readingMode == PdfViewerReadingMode.CONTINUOUS_VERTICAL) {
          verticalCrispBitmaps[clamped] = hiRes
        } else {
          crispZoomBitmap = hiRes
        }
      }
    }
  }

  // Sync currentPage from vertical LazyColumn visible item
  LaunchedEffect(readingMode, isMobileViewMode, verticalListState) {
    if (readingMode == PdfViewerReadingMode.CONTINUOUS_VERTICAL && !isMobileViewMode) {
      snapshotFlow { verticalListState.firstVisibleItemIndex }
        .distinctUntilChanged()
        .collect { visibleIdx ->
          val maxIdx = ((pdf?.pageCount ?: 1) - 1).coerceAtLeast(0)
          val clamped = visibleIdx.coerceIn(0, maxIdx)
          if (clamped != currentPage) {
            currentPage = clamped
          }
        }
    }
  }

  var doodleColor by remember { mutableStateOf(Color(0xFFD61F26)) }
  var doodleWidthPt by remember { mutableFloatStateOf(5f) }
  val doodleStrokes = remember { mutableStateListOf<DoodleStrokeData>() }
  val activeNormalizedPoints = remember { mutableStateListOf<Pair<Float, Float>>() }

  val exportLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
      if (uri != null && pdf != null) onExportPdf(pdf, uri)
    }

  LaunchedEffect(pdf?.id, pdf?.modifiedAtMs, currentPage, renderVersion) {
    if (pdf == null) return@LaunchedEffect
    val clamped = currentPage.coerceIn(0, (pdf.pageCount - 1).coerceAtLeast(0))
    if (clamped != currentPage) currentPage = clamped
    isLoadingPage = true
    isEncrypted = onCheckEncrypted(pdf)
    val nextBmp = if (isEncrypted) null else onRenderPage(pdf, clamped)
    renderedPageState = if (nextBmp != null) clamped to nextBmp else null
    if (nextBmp != null) {
      verticalPageBitmaps[clamped] = nextBmp
    }
    crispZoomBitmap = null
    isLoadingPage = false
    if (!isEncrypted && perfProfile.prefetchAdjacentPages) {
      val nextPage = clamped + 1
      if (nextPage < pdf.pageCount) {
        launch {
          runCatching {
            onRenderPage(pdf, nextPage)?.let { verticalPageBitmaps[nextPage] = it }
          }
        }
      }
      val prevPage = clamped - 1
      if (prevPage >= 0) {
        launch {
          runCatching {
            onRenderPage(pdf, prevPage)?.let { verticalPageBitmaps[prevPage] = it }
          }
        }
      }
    }
  }

  BackHandler(enabled = selectedPageIndex != null || isSearchBarVisible || isMobileViewMode) {
    when {
      selectedPageIndex != null || showSelectTextHintBar -> clearSelection()
      isSearchBarVisible -> {
        isSearchBarVisible = false
        searchResults = emptyList()
      }
      isMobileViewMode -> isMobileViewMode = false
    }
  }

  Scaffold(
    containerColor = Color.Transparent,
    contentWindowInsets = WindowInsets.safeDrawing,
    snackbarHost = { SnackbarHost(snackbarHostState) },
    topBar = {
      TopAppBar(
        windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top),
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)),
        title = {
          Column {
            Text(
              text = pdf?.displayName ?: "PDF Viewer",
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.SemiBold,
              modifier = Modifier.testTag("viewer_document_title"),
            )
            if (pdf != null) {
              val zoomTag = if (zoomScale > 1.04f) " • ${(zoomScale * 100).toInt()}%" else ""
              Text(
                text = "Page ${currentPage + 1} of ${pdf.pageCount}$zoomTag",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("viewer_page_subtitle"),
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
        actions = {
          if (pdf != null && !isEncrypted && !isDoodleMode && pendingQuickSignature == null) {
            PocketBounceIconButton(
              onClick = {
                isSearchBarVisible = !isSearchBarVisible
                if (!isSearchBarVisible) {
                  searchResults = emptyList()
                }
              },
              modifier = Modifier.size(48.dp).testTag("viewer_search_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = "Search inside PDF",
                tint =
                  if (isSearchBarVisible) MaterialTheme.colorScheme.primary
                  else MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }

            PocketBounceIconButton(
              onClick = { performShare(pdf) },
              modifier = Modifier.size(48.dp).testTag("viewer_share_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.Share,
                contentDescription = "Share PDF",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }

            PocketBounceIconButton(
              onClick = { showMoreOptionsSheet = true },
              modifier = Modifier.size(48.dp).testTag("viewer_more_options_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.MoreVert,
                contentDescription = "More options",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        },
      )
    },
    bottomBar = {
      AnimatedVisibility(
        visible = pdf != null && !isDoodleMode && pendingQuickSignature == null,
        enter =
          slideInVertically(tween(PocketMotionSpecs.duration(210, reducedMotion))) { it } +
            fadeIn(tween(PocketMotionSpecs.duration(170, reducedMotion))),
        exit =
          slideOutVertically(tween(PocketMotionSpecs.duration(160, reducedMotion))) { it } +
            fadeOut(tween(PocketMotionSpecs.duration(130, reducedMotion))),
      ) {
        val currentPdf = pdf ?: return@AnimatedVisibility
        Surface(
          color = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
          tonalElevation = 4.dp,
          border =
            BorderStroke(
              identity.cardStrokeWidth,
              MaterialTheme.colorScheme.outline.copy(alpha = 0.22f),
            ),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Box(
            modifier =
              Modifier.fillMaxWidth()
                .windowInsetsPadding(
                  WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
                )
                .padding(horizontal = 16.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center,
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().widthIn(max = 680.dp),
              horizontalArrangement = Arrangement.spacedBy(12.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              if (isMobileViewMode) {
                PocketActionButton(
                  onClick = { isMobileViewMode = false },
                  text = "Page View",
                  idleIcon = Icons.Rounded.PictureAsPdf,
                  contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                  modifier =
                    Modifier.weight(1f)
                      .heightIn(min = 48.dp)
                      .testTag("viewer_mobile_view_button"),
                )
              } else {
                PocketTonalActionButton(
                  onClick = {
                    if (!isEncrypted) {
                      clearSelection()
                      isMobileViewMode = true
                    } else {
                      showUnlockDialog = true
                    }
                  },
                  text = "Mobile View",
                  idleIcon = Icons.AutoMirrored.Rounded.Article,
                  contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                  modifier =
                    Modifier.weight(1f)
                      .heightIn(min = 48.dp)
                      .testTag("viewer_mobile_view_button"),
                )
              }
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
        modifier =
          Modifier.fillMaxSize()
            .sketchPaperBackground()
            .padding(innerPadding)
            .consumeWindowInsets(innerPadding)
            .padding(20.dp),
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

    val activeSelPage = selectedPageIndex
    val activeWords =
      if (activeSelPage != null) pageWordsFor(activeSelPage) else pageWordsFor(currentPage)
    val selectedRangeValid =
      activeSelPage != null &&
        selectedWordStartIdx != null &&
        selectedWordEndIdx != null &&
        activeWords.isNotEmpty()
    val loIdx =
      if (selectedRangeValid) min(selectedWordStartIdx!!, selectedWordEndIdx!!).coerceIn(0, activeWords.lastIndex)
      else -1
    val hiIdx =
      if (selectedRangeValid) max(selectedWordStartIdx!!, selectedWordEndIdx!!).coerceIn(0, activeWords.lastIndex)
      else -1
    val selectedWordCount = if (selectedRangeValid) (hiIdx - loIdx + 1) else 0
    val selectedIsFromOcr =
      selectedRangeValid && activeWords.subList(loIdx, hiIdx + 1).any { it.isFromOcr }

    Box(
      modifier =
        Modifier.fillMaxSize()
          .sketchPaperBackground()
          .padding(innerPadding)
          .consumeWindowInsets(innerPadding)
          .imePadding(),
    ) {
      Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        // Collapsible Clean Search Bar
        AnimatedVisibility(
          visible = isSearchBarVisible && !isEncrypted && !isDoodleMode,
          enter = PocketMotionSpecs.panelEnter(reducedMotion),
          exit = PocketMotionSpecs.panelExit(reducedMotion),
        ) {
          Surface(
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.98f),
            tonalElevation = 2.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier =
              Modifier.fillMaxWidth()
                .widthIn(max = 760.dp)
                .padding(horizontal = 10.dp, vertical = 6.dp)
                .testTag("viewer_search_bar"),
            shape = RoundedCornerShape(14.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              OutlinedTextField(
                value = searchQuery,
                onValueChange = { next ->
                  searchQuery = next
                  scope.launch { executeSearch(pdf, next) }
                },
                placeholder = { Text("Search document…") },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("viewer_search_input"),
              )
              if (isSearching) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
              } else if (searchQuery.isNotBlank()) {
                Text(
                  text =
                    if (searchResults.isEmpty()) "0"
                    else "${activeSearchIndex + 1}/${searchResults.size}",
                  style = MaterialTheme.typography.labelMedium,
                  modifier = Modifier.padding(horizontal = 4.dp),
                )
              }
              PocketBounceIconButton(
                enabled = searchResults.isNotEmpty(),
                onClick = {
                  if (searchResults.isNotEmpty()) {
                    activeSearchIndex =
                      if (activeSearchIndex - 1 < 0) searchResults.lastIndex else activeSearchIndex - 1
                    val targetPage = searchResults[activeSearchIndex].pageIndex
                    currentPage = targetPage
                    if (readingMode == PdfViewerReadingMode.CONTINUOUS_VERTICAL && !isMobileViewMode) {
                      scope.launch { verticalListState.animateScrollToItem(targetPage) }
                    }
                  }
                },
                modifier = Modifier.size(44.dp).testTag("viewer_search_prev"),
              ) {
                Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Previous match")
              }
              PocketBounceIconButton(
                enabled = searchResults.isNotEmpty(),
                onClick = {
                  if (searchResults.isNotEmpty()) {
                    activeSearchIndex = (activeSearchIndex + 1) % searchResults.size
                    val targetPage = searchResults[activeSearchIndex].pageIndex
                    currentPage = targetPage
                    if (readingMode == PdfViewerReadingMode.CONTINUOUS_VERTICAL && !isMobileViewMode) {
                      scope.launch { verticalListState.animateScrollToItem(targetPage) }
                    }
                  }
                },
                modifier = Modifier.size(44.dp).testTag("viewer_search_next"),
              ) {
                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Next match")
              }
              PocketBounceIconButton(
                onClick = {
                  isSearchBarVisible = false
                  searchResults = emptyList()
                },
                modifier = Modifier.size(44.dp).testTag("viewer_search_close"),
              ) {
                Icon(Icons.Rounded.Close, contentDescription = "Close search")
              }
            }
          }
        }

        // Contextual Text Selection Toolbar OR Scanned OCR Action Banner
        AnimatedVisibility(
          visible =
            (selectedRangeValid || showSelectTextHintBar || scannedOcrPromptPage != null || isRunningOcrForPage != null) &&
              !isEncrypted &&
              !isDoodleMode &&
              !isMobileViewMode,
          enter = PocketMotionSpecs.panelEnter(reducedMotion),
          exit = PocketMotionSpecs.panelExit(reducedMotion),
        ) {
          val promptPage = scannedOcrPromptPage ?: activeSelPage ?: currentPage
          val promptWords = pageWordsFor(promptPage)
          val promptAnalysis = pageAnalysisMap[promptPage]
          val needsOcr =
            isRunningOcrForPage == promptPage ||
              (promptWords.isEmpty() &&
                (promptAnalysis?.analysis?.classification == PageTextClassification.SCANNED_NEEDS_OCR ||
                  scannedOcrPromptPage != null))

          SketchCard(
            seed = 51,
            modifier =
              Modifier.widthIn(max = 760.dp)
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 4.dp)
                .testTag("viewer_select_text_bar"),
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text =
                      when {
                        isRunningOcrForPage != null -> "Recognizing scanned text…"
                        selectedRangeValid ->
                          if (selectedWordCount == 1) "1 word selected"
                          else "$selectedWordCount words selected"
                        needsOcr -> "Scanned page — run OCR to select text"
                        else -> "Double-tap or long-press text to select"
                      },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  if (selectedIsFromOcr) {
                    Text(
                      text = "OCR Text",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.testTag("viewer_ocr_source_badge"),
                    )
                  }
                }

                if (promptWords.isNotEmpty()) {
                  TextButton(
                    onClick = {
                      selectedPageIndex = promptPage
                      selectedWordStartIdx = 0
                      selectedWordEndIdx = promptWords.lastIndex
                    },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("viewer_select_all_text"),
                  ) {
                    Icon(Icons.Rounded.SelectAll, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Select All")
                  }
                }

                if (selectedRangeValid) {
                  PocketBounceIconButton(
                    onClick = {
                      val text = PdfTextSelectionMath.joinSelectedWordsForCopy(activeWords, loIdx, hiIdx)
                      if (text.isNotBlank()) {
                        searchQuery = text.take(48)
                        isSearchBarVisible = true
                        scope.launch { executeSearch(pdf, text.take(48)) }
                      }
                    },
                    modifier = Modifier.size(44.dp).testTag("viewer_selection_search_button"),
                  ) {
                    Icon(Icons.Rounded.Search, contentDescription = "Search selected text")
                  }

                  PocketActionButton(
                    onClick = {
                      val joined = PdfTextSelectionMath.joinSelectedWordsForCopy(activeWords, loIdx, hiIdx)
                      if (joined.isNotBlank()) {
                        clipboardManager.setText(AnnotatedString(joined))
                        scope.launch {
                          snackbarHostState.showSnackbar("Copied ${joined.length} characters to clipboard")
                        }
                      }
                    },
                    text = "Copy",
                    idleIcon = Icons.Rounded.ContentCopy,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("viewer_copy_text"),
                  )
                }

                PocketBounceIconButton(
                  onClick = { clearSelection() },
                  modifier = Modifier.size(44.dp).testTag("viewer_exit_select_text"),
                ) {
                  Icon(Icons.Rounded.Close, contentDescription = "Clear selection")
                }
              }

              if (needsOcr && promptWords.isEmpty()) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Text(
                    text =
                      if (isRunningOcrForPage == promptPage) "Scanning page ${promptPage + 1} with offline OCR…"
                      else "Scanned PDF detected. Recognize text to copy or reflow.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.weight(1f).testTag("viewer_ocr_needed_banner"),
                  )
                  if (isRunningOcrForPage != promptPage) {
                    PocketActionButton(
                      onClick = {
                        scope.launch {
                          val words = runOcrOnPage(pdf, promptPage)
                          if (words.isNotEmpty()) {
                            selectedPageIndex = promptPage
                            selectedWordStartIdx = 0
                            selectedWordEndIdx = words.lastIndex.coerceAtMost(2)
                          }
                        }
                      },
                      text = "Recognize",
                      idleIcon = Icons.Rounded.DocumentScanner,
                      contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                      modifier = Modifier.testTag("viewer_ocr_run_button"),
                    )
                  }
                }
              }
            }
          }
        }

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
            modifier = Modifier.widthIn(max = 680.dp).padding(horizontal = 12.dp, vertical = 6.dp),
          )
        }

        AnimatedVisibility(
          visible = pendingQuickSignature != null,
          enter = PocketMotionSpecs.panelEnter(reducedMotion),
          exit = PocketMotionSpecs.panelExit(reducedMotion),
        ) {
          pendingQuickSignature?.let { sigBmp ->
            SketchCard(
              seed = 48,
              modifier =
                Modifier.widthIn(max = 680.dp)
                  .fillMaxWidth()
                  .padding(horizontal = 12.dp, vertical = 6.dp)
                  .testTag("viewer_sig_placement_bar"),
              containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.88f),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Text(
                  text =
                    if (quickSigPlacement.pageIndex == currentPage) "Drag, resize corners, or rotate"
                    else "Placed on page ${quickSigPlacement.pageIndex + 1}",
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = FontWeight.SemiBold,
                  color = MaterialTheme.colorScheme.onPrimaryContainer,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f),
                )
                PocketOutlinedActionButton(
                  onClick = { pendingQuickSignature = null },
                  text = "Cancel",
                  idleIcon = Icons.Rounded.Close,
                  contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                  modifier = Modifier.testTag("viewer_sig_cancel_button"),
                )
                PocketActionButton(
                  onClick = {
                    val targetPage = quickSigPlacement.pageIndex
                    if (onApplySignatureAt != null) {
                      onApplySignatureAt(
                        pdf,
                        targetPage,
                        sigBmp,
                        quickSigPlacement.normCenterX,
                        quickSigPlacement.normCenterY,
                        quickSigPlacement.widthFraction,
                        quickSigPlacement.rotationDegrees,
                      )
                    } else {
                      onApplySignature(pdf, targetPage, sigBmp)
                    }
                    pendingQuickSignature = null
                  },
                  text = "Confirm",
                  idleIcon = Icons.Rounded.Check,
                  contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                  modifier = Modifier.testTag("viewer_sig_confirm_button"),
                )
              }
            }
          }
        }

        // Main Content Area (Mobile Reflow View OR Clean Distraction-Free PDF Reader)
        if (isMobileViewMode && !isEncrypted && !isDoodleMode) {
          MobileViewReaderSurface(
            pdf = pdf,
            pageAnalysisMap = pageAnalysisMap,
            pageOcrWordsMap = pageOcrWordsMap,
            isRunningOcrForPage = isRunningOcrForPage,
            fontSizeSp = mobileViewFontSizeSp,
            onChangeFontSize = { delta ->
              mobileViewFontSizeSp = (mobileViewFontSizeSp + delta).coerceIn(13f, 24f)
            },
            onCopyPageText = { text ->
              clipboardManager.setText(AnnotatedString(text))
              scope.launch { snackbarHostState.showSnackbar("Copied page text to clipboard") }
            },
            onRunOcrForPage = { pageIdx ->
              scope.launch { runOcrOnPage(pdf, pageIdx) }
            },
            modifier = Modifier.weight(1f).fillMaxWidth(),
          )
        } else {
          // Full-width Reading Canvas
          BoxWithConstraints(
            modifier =
              Modifier.weight(1f)
                .fillMaxWidth()
                .widthIn(max = 920.dp)
                .clipToBounds(),
            contentAlignment = Alignment.Center,
          ) {
            val maxBoxW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
            val maxBoxH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
            val pageState = renderedPageState
            val bmp = crispZoomBitmap ?: pageState?.second

            when {
              isEncrypted -> {
                SubtleEntranceBox(visible = true) {
                  Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(24.dp),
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

              readingMode == PdfViewerReadingMode.CONTINUOUS_VERTICAL && !isDoodleMode -> {
                val latestViewport by rememberUpdatedState(viewportSize)
                Box(
                  modifier =
                    Modifier.fillMaxSize()
                      .clipToBounds()
                      .onSizeChanged { viewportSize = it }
                      .testTag("viewer_vertical_viewport")
                      .pointerInput(pdf.id, swipeConfig) {
                        awaitEachGesture {
                          awaitFirstDown(requireUnconsumed = false)
                          var localZoom = zoomScale
                          var localPan = panOffset
                          var hasMultiTouch = false
                          try {
                            do {
                              val event = awaitPointerEvent()
                              val activeCount = event.changes.count { it.pressed }
                              if (activeCount >= 2) hasMultiTouch = true
                              val zoomChange = event.calculateZoom()
                              val panChange = event.calculatePan()
                              val centroid = event.calculateCentroid(useCurrent = true)
                              val anyConsumed = event.changes.any { it.isConsumed }
                              if ((hasMultiTouch || zoomChange != 1f) && activeCount > 0 && centroid.isSpecified) {
                                isGestureActive = true
                                val oldZoom = localZoom
                                val newZoom = (oldZoom * zoomChange).coerceIn(1f, swipeConfig.maxZoomScale)
                                localZoom = newZoom
                                zoomScale = newZoom
                                if (newZoom > swipeConfig.zoomResetThreshold) {
                                  savedPreviousZoom = newZoom
                                }
                                localPan =
                                  computeFocalZoomPan(
                                    currentZoom = oldZoom,
                                    nextZoom = newZoom,
                                    currentPan = localPan,
                                    panDelta = panChange,
                                    focalPoint = centroid,
                                    viewportSize = latestViewport,
                                    pageContentSize = latestViewport,
                                  )
                                panOffset = localPan
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                              } else if (activeCount == 1 && !anyConsumed && localZoom > swipeConfig.zoomResetThreshold && panChange != Offset.Zero) {
                                isGestureActive = true
                                localPan =
                                  clampPanOffset(
                                    rawPan = localPan + panChange,
                                    scale = localZoom,
                                    viewportSize = latestViewport,
                                    pageContentSize = latestViewport,
                                  )
                                panOffset = localPan
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                              }
                            } while (event.changes.any { it.pressed })
                          } finally {
                            isGestureActive = false
                            if (zoomScale <= 1.005f) {
                              zoomScale = 1f
                              panOffset = Offset.Zero
                            }
                          }
                        }
                      },
                ) {
                  LazyColumn(
                    state = verticalListState,
                    modifier =
                      Modifier.fillMaxSize().graphicsLayer {
                        scaleX = animatedZoom
                        scaleY = animatedZoom
                        translationX = animatedPanX
                        translationY = animatedPanY
                      },
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                  ) {
                    items(count = pdf.pageCount, key = { idx -> "${pdf.id}_${renderVersion}_$idx" }) { pageIdx ->
                      LaunchedEffect(pdf.id, renderVersion, pageIdx) {
                        if (verticalPageBitmaps[pageIdx] == null) {
                          val rendered = runCatching { onRenderPage(pdf, pageIdx) }.getOrNull()
                          if (rendered != null) verticalPageBitmaps[pageIdx] = rendered
                        }
                        if (pageAnalysisMap[pageIdx] == null) {
                          ensurePageAnalysis(pdf, pageIdx)
                        }
                      }
                      val pageBmp = verticalCrispBitmaps[pageIdx] ?: verticalPageBitmaps[pageIdx]
                      val pageAspect =
                        pageBmp?.let { it.width.toFloat() / it.height.coerceAtLeast(1) } ?: 0.707f
                      val availPageW = (maxBoxW - with(density) { 8.dp.toPx() }).coerceAtLeast(120f)
                      val fitDim =
                        computePageDisplayDimensionsPx(
                          viewportWidthPx = availPageW,
                          viewportHeightPx = (maxBoxH - with(density) { 12.dp.toPx() }).coerceAtLeast(160f),
                          pageAspect = pageAspect,
                          fitMode = fitMode,
                          pageWidthPt = pageAnalysisMap[pageIdx]?.analysis?.pageWidthPt ?: 595f,
                          densityScale = density.density,
                        )
                      val targetWDp = with(density) { fitDim.width.toDp() }
                      val targetHDp = with(density) { fitDim.height.toDp() }
                      val pageWords = pageWordsFor(pageIdx)
                      val latestWords by rememberUpdatedState(pageWords)
                      val pageSearchBoxes =
                        remember(searchResults, pageIdx) {
                          searchResults.filter { it.pageIndex == pageIdx }.flatMap { it.highlightBoxes }
                        }

                      Surface(
                        shadowElevation = 3.dp,
                        color = Color.White,
                        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                        modifier = Modifier.requiredSize(targetWDp, targetHDp).testTag("viewer_vertical_page_$pageIdx"),
                      ) {
                        Box(
                          modifier =
                            Modifier.fillMaxSize()
                              .pointerInput(pdf.id, pageIdx) {
                                detectTapGestures(
                                  onTap = {
                                    if (selectedPageIndex != null || showSelectTextHintBar) {
                                      clearSelection()
                                    }
                                  },
                                  onDoubleTap = { tapOffset ->
                                    val pw = size.width.toFloat().coerceAtLeast(1f)
                                    val ph = size.height.toFloat().coerceAtLeast(1f)
                                    val nx = (tapOffset.x / pw).coerceIn(0f, 1f)
                                    val ny = (tapOffset.y / ph).coerceIn(0f, 1f)
                                    val hitWord = PdfTextSelectionMath.findWordIndexAtPoint(latestWords, nx, ny)
                                    if (hitWord != null && zoomScale <= swipeConfig.zoomResetThreshold) {
                                      selectedPageIndex = pageIdx
                                      selectedWordStartIdx = hitWord
                                      selectedWordEndIdx = hitWord
                                      scannedOcrPromptPage = null
                                    } else {
                                      isGestureActive = false
                                      val res =
                                        resolveDoubleTapZoom(
                                          currentZoom = zoomScale,
                                          savedPreviousZoom = savedPreviousZoom,
                                          tapPoint = tapOffset,
                                          viewportSize = latestViewport,
                                          pageContentSize = latestViewport,
                                          config = swipeConfig,
                                        )
                                      zoomScale = res.nextZoom
                                      panOffset = res.nextPan
                                      savedPreviousZoom = res.savedPreviousZoom
                                    }
                                  },
                                  onLongPress = { pressOffset ->
                                    val pw = size.width.toFloat().coerceAtLeast(1f)
                                    val ph = size.height.toFloat().coerceAtLeast(1f)
                                    val nx = (pressOffset.x / pw).coerceIn(0f, 1f)
                                    val ny = (pressOffset.y / ph).coerceIn(0f, 1f)
                                    scope.launch {
                                      val analyzed = ensurePageAnalysis(pdf, pageIdx)
                                      val wordsNow =
                                        pageOcrWordsMap[pageIdx]?.takeIf { it.isNotEmpty() }
                                          ?: analyzed?.words.orEmpty()
                                      if (wordsNow.isNotEmpty()) {
                                        val hit =
                                          PdfTextSelectionMath.findNearestWordIndex(wordsNow, nx, ny, maxDistance = 0.25f)
                                            ?: 0
                                        selectedPageIndex = pageIdx
                                        selectedWordStartIdx = hit
                                        selectedWordEndIdx = hit
                                        scannedOcrPromptPage = null
                                      } else {
                                        selectedPageIndex = null
                                        scannedOcrPromptPage = pageIdx
                                      }
                                    }
                                  },
                                )
                              },
                        ) {
                          if (pageBmp != null) {
                            Image(
                              bitmap = pageBmp.asImageBitmap(),
                              contentDescription = "PDF Page ${pageIdx + 1}",
                              modifier = Modifier.fillMaxSize(),
                              contentScale = ContentScale.FillBounds,
                              filterQuality = FilterQuality.High,
                            )
                            PdfPageTextSelectionOverlay(
                              words = pageWords,
                              selectedStartIdx = if (selectedPageIndex == pageIdx) selectedWordStartIdx else null,
                              selectedEndIdx = if (selectedPageIndex == pageIdx) selectedWordEndIdx else null,
                              searchHighlights = pageSearchBoxes,
                              onSelectRange = { s, e ->
                                selectedPageIndex = pageIdx
                                selectedWordStartIdx = s
                                selectedWordEndIdx = e
                              },
                            )
                          } else {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                              CircularProgressIndicator(modifier = Modifier.size(28.dp))
                            }
                          }
                        }
                      }
                    }
                  }
                }
              }

              isLoadingPage && pageState == null -> CircularProgressIndicator()

              pageState != null && bmp != null -> {
                val aspect = pageState.second.width.toFloat() / pageState.second.height.coerceAtLeast(1)
                val computedPageSizePx =
                  remember(maxBoxW, maxBoxH, aspect, fitMode, pageAnalysisMap[currentPage]?.analysis?.pageWidthPt, density.density) {
                    computePageDisplayDimensionsPx(
                      viewportWidthPx = (maxBoxW - with(density) { 8.dp.toPx() }).coerceAtLeast(120f),
                      viewportHeightPx = (maxBoxH - with(density) { 8.dp.toPx() }).coerceAtLeast(120f),
                      pageAspect = aspect,
                      fitMode = fitMode,
                      pageWidthPt = pageAnalysisMap[currentPage]?.analysis?.pageWidthPt ?: 595f,
                      densityScale = density.density,
                    )
                  }
                val pageWidthDp = with(density) { computedPageSizePx.width.toDp() }
                val pageHeightDp = with(density) { computedPageSizePx.height.toDp() }

                val latestPage by rememberUpdatedState(currentPage)
                val latestPageCount by rememberUpdatedState(pdf.pageCount)
                val latestIsDoodle by rememberUpdatedState(isDoodleMode)
                val latestSelectionActive by rememberUpdatedState(selectedPageIndex != null)
                val latestTouchingQuickSig by rememberUpdatedState(isTouchingQuickSig)
                val latestHasPendingQuickSig by rememberUpdatedState(pendingQuickSignature != null)
                val latestPageSize by rememberUpdatedState(computedPageSizePx)
                val latestPageWords by rememberUpdatedState(pageWordsFor(currentPage))
                val minSwipeDistancePx = with(density) { swipeConfig.minSwipeDistanceDp.dp.toPx() }
                val swipeVelocityThresholdPx = with(density) { swipeConfig.swipeVelocityThresholdDpPerSec.dp.toPx() }

                Box(
                  modifier =
                    Modifier.fillMaxSize()
                      .clipToBounds()
                      .onSizeChanged { viewportSize = it }
                      .testTag("viewer_page_viewport")
                      .then(
                        if (!isDoodleMode) {
                          Modifier.pointerInput(pdf.id, swipeConfig) {
                            detectTapGestures(
                              onTap = {
                                if (latestHasPendingQuickSig) isQuickSigSelected = false
                                else if (latestSelectionActive || showSelectTextHintBar) clearSelection()
                              },
                              onDoubleTap = { tapOffset ->
                                if (latestIsDoodle || latestTouchingQuickSig) return@detectTapGestures
                                val vCenterX = viewportSize.width * 0.5f
                                val vCenterY = viewportSize.height * 0.5f
                                val curPageW = latestPageSize.width.toFloat().coerceAtLeast(1f)
                                val curPageH = latestPageSize.height.toFloat().coerceAtLeast(1f)
                                val localX = (tapOffset.x - vCenterX - panOffset.x) / zoomScale + curPageW * 0.5f
                                val localY = (tapOffset.y - vCenterY - panOffset.y) / zoomScale + curPageH * 0.5f
                                val nx = localX / curPageW
                                val ny = localY / curPageH
                                val hitWord =
                                  if (nx in 0f..1f && ny in 0f..1f) {
                                    PdfTextSelectionMath.findWordIndexAtPoint(latestPageWords, nx, ny)
                                  } else {
                                    null
                                  }
                                if (hitWord != null && zoomScale <= swipeConfig.zoomResetThreshold) {
                                  selectedPageIndex = latestPage
                                  selectedWordStartIdx = hitWord
                                  selectedWordEndIdx = hitWord
                                  scannedOcrPromptPage = null
                                } else {
                                  isGestureActive = false
                                  scope.launch { swipeDragAnim.snapTo(0f) }
                                  val res =
                                    resolveDoubleTapZoom(
                                      currentZoom = zoomScale,
                                      savedPreviousZoom = savedPreviousZoom,
                                      tapPoint = tapOffset,
                                      viewportSize = viewportSize,
                                      pageContentSize = latestPageSize,
                                      config = swipeConfig,
                                    )
                                  zoomScale = res.nextZoom
                                  panOffset = res.nextPan
                                  savedPreviousZoom = res.savedPreviousZoom
                                }
                              },
                              onLongPress = { pressOffset ->
                                if (latestIsDoodle || latestTouchingQuickSig) return@detectTapGestures
                                val vCenterX = viewportSize.width * 0.5f
                                val vCenterY = viewportSize.height * 0.5f
                                val curPageW = latestPageSize.width.toFloat().coerceAtLeast(1f)
                                val curPageH = latestPageSize.height.toFloat().coerceAtLeast(1f)
                                val localX = (pressOffset.x - vCenterX - panOffset.x) / zoomScale + curPageW * 0.5f
                                val localY = (pressOffset.y - vCenterY - panOffset.y) / zoomScale + curPageH * 0.5f
                                val nx = (localX / curPageW).coerceIn(0f, 1f)
                                val ny = (localY / curPageH).coerceIn(0f, 1f)
                                scope.launch {
                                  val analyzed = ensurePageAnalysis(pdf, latestPage)
                                  val wordsNow =
                                    pageOcrWordsMap[latestPage]?.takeIf { it.isNotEmpty() }
                                      ?: analyzed?.words.orEmpty()
                                  if (wordsNow.isNotEmpty()) {
                                    val hit =
                                      PdfTextSelectionMath.findNearestWordIndex(wordsNow, nx, ny, maxDistance = 0.25f)
                                        ?: 0
                                    selectedPageIndex = latestPage
                                    selectedWordStartIdx = hit
                                    selectedWordEndIdx = hit
                                    scannedOcrPromptPage = null
                                  } else {
                                    selectedPageIndex = null
                                    scannedOcrPromptPage = latestPage
                                  }
                                }
                              },
                            )
                          }.pointerInput(pdf.id, swipeConfig) {
                            val touchSlop = viewConfiguration.touchSlop
                            awaitEachGesture {
                              awaitFirstDown(requireUnconsumed = false)
                              var localZoom = zoomScale
                              var localPan = panOffset
                              var hasMultiTouch = false
                              var swipeAxisLocked: Boolean? = null
                              var totalDragX = 0f
                              var totalDragY = 0f
                              var localSwipeShiftX = 0f
                              val velocityTracker = VelocityTracker()

                              try {
                                do {
                                  val event = awaitPointerEvent()
                                  if (latestIsDoodle) continue
                                  val activeCount = event.changes.count { it.pressed }
                                  if (activeCount >= 2) hasMultiTouch = true
                                  val zoomChange = event.calculateZoom()
                                  val panChange = event.calculatePan()
                                  val centroid = event.calculateCentroid(useCurrent = true)
                                  val currentContentSize = latestPageSize

                                  if ((hasMultiTouch || zoomChange != 1f) && activeCount > 0 && centroid.isSpecified) {
                                    isGestureActive = true
                                    if (localSwipeShiftX != 0f) {
                                      localSwipeShiftX = 0f
                                      scope.launch { swipeDragAnim.snapTo(0f) }
                                    }
                                    swipeAxisLocked = false
                                    val oldZoom = localZoom
                                    val newZoom = (oldZoom * zoomChange).coerceIn(1f, swipeConfig.maxZoomScale)
                                    localZoom = newZoom
                                    zoomScale = newZoom
                                    if (newZoom > swipeConfig.zoomResetThreshold) {
                                      savedPreviousZoom = newZoom
                                    }
                                    localPan =
                                      computeFocalZoomPan(
                                        currentZoom = oldZoom,
                                        nextZoom = newZoom,
                                        currentPan = localPan,
                                        panDelta = panChange,
                                        focalPoint = centroid,
                                        viewportSize = viewportSize,
                                        pageContentSize = currentContentSize,
                                      )
                                    panOffset = localPan
                                    event.changes.forEach { if (it.positionChanged()) it.consume() }
                                  } else if (activeCount == 1 && !latestTouchingQuickSig) {
                                    val pointer = event.changes.firstOrNull()
                                    val anyConsumed = event.changes.any { it.isConsumed }
                                    val horizontalOverflows =
                                      currentContentSize.width * localZoom > viewportSize.width + 4f
                                    val verticalOverflows =
                                      currentContentSize.height * localZoom > viewportSize.height + 4f

                                    if (localZoom > swipeConfig.zoomResetThreshold || horizontalOverflows) {
                                      if (!anyConsumed && panChange != Offset.Zero) {
                                        isGestureActive = true
                                        localPan =
                                          clampPanOffset(
                                            rawPan = localPan + panChange,
                                            scale = localZoom,
                                            viewportSize = viewportSize,
                                            pageContentSize = currentContentSize,
                                          )
                                        panOffset = localPan
                                        event.changes.forEach { if (it.positionChanged()) it.consume() }
                                      }
                                    } else if (!hasMultiTouch && !anyConsumed && pointer != null && pointer.pressed) {
                                      totalDragX += panChange.x
                                      totalDragY += panChange.y
                                      if (swipeAxisLocked == null) {
                                        val absX = abs(totalDragX)
                                        val absY = abs(totalDragY)
                                        if (absX > touchSlop || absY > touchSlop) {
                                          swipeAxisLocked =
                                            !latestSelectionActive &&
                                              absX > absY * swipeConfig.horizontalDominanceRatio
                                        }
                                      }
                                      if (swipeAxisLocked == true) {
                                        isGestureActive = true
                                        velocityTracker.addPosition(pointer.uptimeMillis, pointer.position)
                                        val atBoundary =
                                          (totalDragX > 0f && latestPage == 0) ||
                                            (totalDragX < 0f && latestPage >= latestPageCount - 1)
                                        val damped =
                                          if (atBoundary) totalDragX * swipeConfig.edgeResistanceFactor
                                          else totalDragX
                                        val maxPreviewShift = viewportSize.width.toFloat().coerceAtLeast(240f) * 0.42f
                                        localSwipeShiftX = damped.coerceIn(-maxPreviewShift, maxPreviewShift)
                                        scope.launch { swipeDragAnim.snapTo(localSwipeShiftX) }
                                        event.changes.forEach { if (it.positionChanged()) it.consume() }
                                      } else if (verticalOverflows && panChange != Offset.Zero) {
                                        isGestureActive = true
                                        localPan =
                                          clampPanOffset(
                                            rawPan = localPan + panChange,
                                            scale = localZoom,
                                            viewportSize = viewportSize,
                                            pageContentSize = currentContentSize,
                                          )
                                        panOffset = localPan
                                        event.changes.forEach { if (it.positionChanged()) it.consume() }
                                      }
                                    }
                                  }
                                } while (event.changes.any { it.pressed })

                                val horizontalOverflowsEnd =
                                  latestPageSize.width * localZoom > viewportSize.width + 4f
                                if (
                                  !hasMultiTouch &&
                                  !latestTouchingQuickSig &&
                                  !latestSelectionActive &&
                                  !horizontalOverflowsEnd &&
                                  zoomScale <= swipeConfig.zoomResetThreshold &&
                                  swipeAxisLocked == true
                                ) {
                                  val velocityX =
                                    runCatching { velocityTracker.calculateVelocity().x }.getOrDefault(0f)
                                  val delta =
                                    resolveSwipePageDelta(
                                      dragOffsetX = localSwipeShiftX,
                                      velocityX = velocityX,
                                      currentPage = latestPage,
                                      pageCount = latestPageCount,
                                      viewportWidthPx = viewportSize.width.toFloat().coerceAtLeast(1f),
                                      minSwipeDistancePx = minSwipeDistancePx,
                                      velocityThresholdPxPerSec = swipeVelocityThresholdPx,
                                      config = swipeConfig,
                                    )
                                  if (delta != 0) {
                                    scope.launch { swipeDragAnim.snapTo(0f) }
                                    currentPage = (latestPage + delta).coerceIn(0, (latestPageCount - 1).coerceAtLeast(0))
                                  } else if (localSwipeShiftX != 0f) {
                                    scope.launch {
                                      swipeDragAnim.animateTo(0f, PocketMotionSpecs.quickSpring(reducedMotion))
                                    }
                                  }
                                } else if (localSwipeShiftX != 0f) {
                                  scope.launch {
                                    swipeDragAnim.animateTo(0f, PocketMotionSpecs.quickSpring(reducedMotion))
                                  }
                                }
                              } finally {
                                isGestureActive = false
                                if (zoomScale <= 1.005f) {
                                  zoomScale = 1f
                                  val stillOverflows =
                                    latestPageSize.width > viewportSize.width + 4 ||
                                      latestPageSize.height > viewportSize.height + 4
                                  if (!stillOverflows) {
                                    panOffset = Offset.Zero
                                  }
                                }
                              }
                            }
                          }
                        } else {
                          Modifier
                        }
                      ),
                  contentAlignment = Alignment.Center,
                ) {
                  val pageSearchBoxes =
                    remember(searchResults, pageState.first) {
                      searchResults.filter { it.pageIndex == pageState.first }.flatMap { it.highlightBoxes }
                    }
                  Surface(
                    shadowElevation = 4.dp,
                    color = Color.White,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                    modifier =
                      Modifier.requiredSize(pageWidthDp, pageHeightDp)
                        .onSizeChanged { pageSurfaceSize = it }
                        .graphicsLayer {
                          scaleX = animatedZoom
                          scaleY = animatedZoom
                          translationX = animatedPanX + swipeDragAnim.value
                          translationY = animatedPanY
                        },
                  ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                      AnimatedContent(
                        targetState = pageState,
                        transitionSpec = {
                          val dir =
                            when {
                              targetState.first > initialState.first -> 1
                              targetState.first < initialState.first -> -1
                              else -> 0
                            }
                          if (dir == 0 || reducedMotion) {
                            val ms = PocketMotionSpecs.duration(140, reducedMotion)
                            fadeIn(tween(ms)) togetherWith
                              fadeOut(tween((ms * 0.65f).toInt().coerceAtLeast(1)))
                          } else {
                            val ms = PocketMotionSpecs.duration(220, reducedMotion)
                            (slideInHorizontally(tween(ms)) { fullWidth ->
                              (fullWidth * 0.28f * dir).toInt()
                            } + fadeIn(tween(ms))) togetherWith
                              (slideOutHorizontally(tween(ms)) { fullWidth ->
                                -(fullWidth * 0.22f * dir).toInt()
                              } + fadeOut(tween((ms * 0.7f).toInt().coerceAtLeast(1))))
                          }
                        },
                        label = "viewer_page_crossfade",
                        modifier = Modifier.fillMaxSize(),
                      ) { (renderedIdx, basePageBmp) ->
                        val displayBmp =
                          if (renderedIdx == currentPage && crispZoomBitmap != null) crispZoomBitmap!!
                          else basePageBmp
                        Image(
                          bitmap = displayBmp.asImageBitmap(),
                          contentDescription = "PDF Page ${renderedIdx + 1}",
                          modifier = Modifier.fillMaxSize(),
                          contentScale = ContentScale.FillBounds,
                          filterQuality = FilterQuality.High,
                        )
                      }

                      if (!isDoodleMode) {
                        val renderedIdx = pageState.first
                        PdfPageTextSelectionOverlay(
                          words = pageWordsFor(renderedIdx),
                          selectedStartIdx = if (selectedPageIndex == renderedIdx) selectedWordStartIdx else null,
                          selectedEndIdx = if (selectedPageIndex == renderedIdx) selectedWordEndIdx else null,
                          searchHighlights = pageSearchBoxes,
                          onSelectRange = { s, e ->
                            selectedPageIndex = renderedIdx
                            selectedWordStartIdx = s
                            selectedWordEndIdx = e
                          },
                        )
                      }

                      val activeQuickSig = pendingQuickSignature
                      if (
                        activeQuickSig != null &&
                        quickSigPlacement.pageIndex == pageState.first &&
                        pageSurfaceSize.width > 0 &&
                        pageSurfaceSize.height > 0 &&
                        !isDoodleMode
                      ) {
                        InteractiveSignatureOverlay(
                          signatureId = "viewer_quick_sig",
                          styledBitmap = activeQuickSig,
                          normCenterX = quickSigPlacement.normCenterX,
                          normCenterY = quickSigPlacement.normCenterY,
                          widthFraction = quickSigPlacement.widthFraction,
                          rotationDegrees = quickSigPlacement.rotationDegrees,
                          pageWidthPx = pageSurfaceSize.width.toFloat(),
                          pageHeightPx = pageSurfaceSize.height.toFloat(),
                          isSelected = isQuickSigSelected,
                          isConfirmed = false,
                          testTagPrefix = "viewer_sig",
                          onSelect = { isQuickSigSelected = true },
                          onTouchActiveChange = { isTouchingQuickSig = it },
                          onTransformChange = { nextCx, nextCy, nextWf, nextRot ->
                            quickSigPlacement =
                              quickSigPlacement.copy(
                                normCenterX = nextCx,
                                normCenterY = nextCy,
                                widthFraction = nextWf,
                                rotationDegrees = nextRot,
                              )
                          },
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
                  if (isLoadingPage) {
                    LinearProgressIndicator(
                      modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
                    )
                  }
                }
              }

              else -> Text("Unable to render page.")
            }
          }
        }
      }

      // Slim Floating Page Controls ONLY when user switches to Paginated Horizontal Swipe Mode
      if (readingMode == PdfViewerReadingMode.PAGINATED_HORIZONTAL && !isMobileViewMode && !isEncrypted && !isDoodleMode) {
        Surface(
          shape = RoundedCornerShape(24.dp),
          color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
          tonalElevation = 4.dp,
          shadowElevation = 4.dp,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
          modifier =
            Modifier.align(Alignment.BottomCenter)
              .padding(bottom = 12.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
          ) {
            PocketBounceIconButton(
              onClick = { if (currentPage > 0) currentPage -= 1 },
              enabled = currentPage > 0,
              modifier = Modifier.size(48.dp).testTag("viewer_prev_page"),
            ) {
              Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous page")
            }
            val pillLabel =
              if (zoomScale > 1.04f) "${(zoomScale * 100).toInt()}%"
              else "${currentPage + 1}/${pdf.pageCount}"
            TextButton(
              onClick = {
                isGestureActive = false
                zoomScale = 1f
                panOffset = Offset.Zero
              },
              modifier = Modifier.testTag("viewer_zoom_reset"),
            ) {
              Text(
                text = pillLabel,
                style = PocketNumericTextStyle.copy(fontSize = MaterialTheme.typography.labelLarge.fontSize),
              )
            }
            PocketBounceIconButton(
              onClick = { if (currentPage < pdf.pageCount - 1) currentPage += 1 },
              enabled = currentPage < pdf.pageCount - 1,
              modifier = Modifier.size(48.dp).testTag("viewer_next_page"),
            ) {
              Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next page")
            }
          }
        }
      }
    }
  }

  // Secondary Actions Sheet (More Options): Download, Print, Reading Mode, Fit Mode, Select Text, Re-edit Image Project
  if (showMoreOptionsSheet && pdf != null) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
      onDismissRequest = { showMoreOptionsSheet = false },
      sheetState = sheetState,
      containerColor = MaterialTheme.colorScheme.surface,
      modifier = Modifier.testTag("viewer_more_options_sheet"),
    ) {
      Column(
        modifier =
          Modifier.fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text(
          text = "Document Options",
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

        if (hasLinkedImageProject && onReeditImageProject != null) {
          ViewerOptionSheetCard(
            icon = Icons.Rounded.PhotoLibrary,
            title = "Edit Image Project",
            subtitle = "Re-open source photos, crop, filter settings, and reorder pages",
            enabled = true,
            onClick = {
              showMoreOptionsSheet = false
              onReeditImageProject(pdf)
            },
            modifier = Modifier.testTag("viewer_reedit_image_project_option"),
          )
        }

        ViewerOptionSheetCard(
          icon = Icons.Rounded.SaveAlt,
          title = "Download PDF",
          subtitle = "Save a copy to your device storage",
          enabled = true,
          onClick = {
            showMoreOptionsSheet = false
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
            showMoreOptionsSheet = false
            onPrintPdf(pdf)
          },
          modifier = Modifier.testTag("viewer_print_option"),
        )

        ViewerOptionSheetCard(
          icon = Icons.Rounded.TextFields,
          title = "Select / Recognize Text",
          subtitle = "Highlight & copy PDF text (double-tap or long-press anytime)",
          enabled = !isEncrypted,
          onClick = {
            showMoreOptionsSheet = false
            isMobileViewMode = false
            scope.launch {
              val analyzed = ensurePageAnalysis(pdf, currentPage)
              val wordsNow = pageWordsFor(currentPage)
              if (wordsNow.isNotEmpty()) {
                selectedPageIndex = currentPage
                selectedWordStartIdx = 0
                selectedWordEndIdx = 0
                showSelectTextHintBar = true
                scannedOcrPromptPage = null
              } else {
                showSelectTextHintBar = true
                scannedOcrPromptPage = currentPage
              }
            }
          },
          modifier = Modifier.testTag("viewer_select_text_toggle"),
        )

        ViewerOptionSheetCard(
          icon =
            if (readingMode == PdfViewerReadingMode.CONTINUOUS_VERTICAL) Icons.Rounded.Swipe
            else Icons.Rounded.ViewDay,
          title =
            if (readingMode == PdfViewerReadingMode.CONTINUOUS_VERTICAL) "Switch to Horizontal Page Swipe"
            else "Switch to Continuous Vertical Scroll",
          subtitle = "Current mode: ${readingMode.label}",
          enabled = !isEncrypted,
          onClick = {
            val nextMode =
              if (readingMode == PdfViewerReadingMode.PAGINATED_HORIZONTAL) {
                PdfViewerReadingMode.CONTINUOUS_VERTICAL
              } else {
                PdfViewerReadingMode.PAGINATED_HORIZONTAL
              }
            readingMode = nextMode
            showMoreOptionsSheet = false
            if (nextMode == PdfViewerReadingMode.CONTINUOUS_VERTICAL) {
              scope.launch { verticalListState.scrollToItem(currentPage) }
            }
          },
          modifier = Modifier.testTag("viewer_reading_mode_toggle"),
        )

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = "Page Fit Mode",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
          )
          Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            PdfZoomFitMode.entries.forEach { modeOption ->
              FilterChip(
                selected = fitMode == modeOption,
                onClick = { fitMode = modeOption },
                label = { Text(modeOption.label, maxLines = 1) },
                modifier = Modifier.testTag("viewer_fit_${modeOption.name.lowercase()}"),
              )
            }
          }
        }
      }
    }
  }

  if (showSignatureDialog && pdf != null) {
    SignaturePadDialog(
      onApplySignature = { sigBitmap ->
        showSignatureDialog = false
        pendingQuickSignature = sigBitmap
        quickSigPlacement =
          SmartSignaturePlacement(
            pageIndex = currentPage,
            normCenterX = 0.5f,
            normCenterY = 0.72f,
            widthFraction = 0.30f,
            rotationDegrees = 0f,
            isConfirmed = false,
          )
        isQuickSigSelected = true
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
private fun MobileViewReaderSurface(
  pdf: ManagedPdfEntity,
  pageAnalysisMap: Map<Int, PdfContentTextEditor.PageInspectionResult>,
  pageOcrWordsMap: Map<Int, List<PdfWordBox>>,
  isRunningOcrForPage: Int?,
  fontSizeSp: Float,
  onChangeFontSize: (Float) -> Unit,
  onCopyPageText: (String) -> Unit,
  onRunOcrForPage: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(modifier = modifier.testTag("viewer_mobile_view_container")) {
    Surface(
      color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
      tonalElevation = 1.dp,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        PocketStatusPill(
          text = "Mobile Reading View",
          containerColor = MaterialTheme.colorScheme.primaryContainer,
          contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        )
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          PocketBounceIconButton(
            onClick = { onChangeFontSize(-1.5f) },
            modifier = Modifier.size(44.dp).testTag("viewer_mobile_font_smaller"),
          ) {
            Icon(Icons.Rounded.TextDecrease, contentDescription = "Smaller text")
          }
          Text(
            text = "${fontSizeSp.toInt()}sp",
            style = PocketNumericTextStyle,
          )
          PocketBounceIconButton(
            onClick = { onChangeFontSize(1.5f) },
            modifier = Modifier.size(44.dp).testTag("viewer_mobile_font_larger"),
          ) {
            Icon(Icons.Rounded.TextIncrease, contentDescription = "Larger text")
          }
        }
      }
    }

    LazyColumn(
      modifier = Modifier.weight(1f).fillMaxWidth(),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      items(count = pdf.pageCount, key = { idx -> "mobile_${pdf.id}_$idx" }) { pageIdx ->
        val ocrWords = pageOcrWordsMap[pageIdx]
        val analyzed = pageAnalysisMap[pageIdx]
        val effectiveWords =
          if (!ocrWords.isNullOrEmpty()) ocrWords else analyzed?.words.orEmpty()
        val isScanned =
          analyzed != null &&
            effectiveWords.isEmpty() &&
            analyzed.analysis.classification == PageTextClassification.SCANNED_NEEDS_OCR
        val reflow =
          remember(pageIdx, effectiveWords, isScanned) {
            PdfTextSelectionMath.buildMobileReflowPage(pageIdx, effectiveWords, needsOcr = isScanned)
          }

        SketchCard(
          seed = 70 + pageIdx,
          modifier = Modifier.fillMaxWidth().widthIn(max = 680.dp),
          containerColor = MaterialTheme.colorScheme.surface,
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Text(
                  text = "Page ${pageIdx + 1}",
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.primary,
                )
                if (reflow.isFromOcr) {
                  PocketStatusPill(
                    text = "OCR Text",
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                  )
                }
              }
              if (reflow.paragraphs.isNotEmpty()) {
                PocketBounceIconButton(
                  onClick = { onCopyPageText(reflow.paragraphs.joinToString("\n\n")) },
                  modifier = Modifier.size(44.dp),
                ) {
                  Icon(
                    Icons.Rounded.ContentCopy,
                    contentDescription = "Copy page ${pageIdx + 1}",
                    modifier = Modifier.size(18.dp),
                  )
                }
              }
            }

            when {
              analyzed == null -> {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                  Text("Extracting readable text…", style = MaterialTheme.typography.bodySmall)
                }
              }
              reflow.paragraphs.isNotEmpty() -> {
                reflow.paragraphs.forEach { para ->
                  Text(
                    text = para,
                    fontSize = fontSizeSp.sp,
                    lineHeight = (fontSizeSp * 1.48f).sp,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                }
              }
              reflow.needsOcr -> {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                  Text(
                    text = "This page is a scanned image without embedded digital text.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  if (isRunningOcrForPage == pageIdx) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                  } else {
                    PocketActionButton(
                      onClick = { onRunOcrForPage(pageIdx) },
                      text = "Recognize Text (OCR)",
                      idleIcon = Icons.Rounded.AutoAwesome,
                      modifier = Modifier.testTag("viewer_mobile_ocr_button"),
                    )
                  }
                }
              }
              else -> {
                Text(
                  text = "No readable text found on this page.",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }
    }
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
