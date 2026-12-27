package com.example.ui.screens.editpdf

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.util.LruCache
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.PocketPdfApplication
import com.example.ads.CreditFeature
import com.example.ads.CreditReservationResult
import com.example.ads.DailyAllowanceManager
import com.example.data.ManagedPdfEntity
import com.example.notifications.NotificationDestinationType
import com.example.notifications.SmartNotificationManager
import com.example.pdf.AiFontMatchSuggestion
import com.example.pdf.AiSignatureEngine
import com.example.pdf.DocumentSignatureAnalysis
import com.example.pdf.DoodleStrokeData
import com.example.pdf.EditSessionSource
import com.example.pdf.EditorDocumentSnapshot
import com.example.pdf.EditorFontFamily
import com.example.pdf.EditorPageSpec
import com.example.pdf.EditorScanProgress
import com.example.pdf.EditorScanStage
import com.example.pdf.EditorTextAlignment
import com.example.pdf.EditorToolMode
import com.example.pdf.FontLibraryManager
import com.example.pdf.FontMatchQuality
import com.example.pdf.ImportedCustomFont
import com.example.pdf.PdfEditLayer
import com.example.pdf.PdfEditorEngine
import com.example.pdf.PdfPageTextAnalysis
import com.example.pdf.PdfRepository
import com.example.pdf.PdfShapeType
import com.example.pdf.PdfTextEditAction
import com.example.pdf.PdfTextEditOp
import com.example.pdf.PdfTextSpanElement
import com.example.pdf.TextMarkupType
import com.example.perf.DevicePerformanceTier
import java.io.File
import java.util.UUID
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface InlineTextEditSession {
  val sessionId: String
  val pageIndex: Int

  data class ExistingSpan(
    override val sessionId: String = UUID.randomUUID().toString(),
    override val pageIndex: Int,
    val span: PdfTextSpanElement,
    val draftOp: PdfTextEditOp,
  ) : InlineTextEditSession

  data class NewText(
    override val sessionId: String = UUID.randomUUID().toString(),
    override val pageIndex: Int,
    val draftLayer: PdfEditLayer.TextLayer,
  ) : InlineTextEditSession

  data class ExistingTextLayer(
    override val sessionId: String = UUID.randomUUID().toString(),
    override val pageIndex: Int,
    val draftLayer: PdfEditLayer.TextLayer,
  ) : InlineTextEditSession
}

class EditPdfViewModel(
  application: Application,
  private val pdfRepository: PdfRepository,
  val editorEngine: PdfEditorEngine,
  private val notificationManager: SmartNotificationManager? = null,
) : AndroidViewModel(application) {

  private val _session = MutableStateFlow<EditSessionSource?>(null)
  val session: StateFlow<EditSessionSource?> = _session.asStateFlow()

  private val _pages = MutableStateFlow<List<EditorPageSpec>>(emptyList())
  val pages: StateFlow<List<EditorPageSpec>> = _pages.asStateFlow()

  private val _currentPageIndex = MutableStateFlow(0)
  val currentPageIndex: StateFlow<Int> = _currentPageIndex.asStateFlow()

  private val _currentPageBitmap = MutableStateFlow<Bitmap?>(null)
  val currentPageBitmap: StateFlow<Bitmap?> = _currentPageBitmap.asStateFlow()

  private val _extractedSpans = MutableStateFlow<List<PdfTextSpanElement>>(emptyList())
  val extractedSpans: StateFlow<List<PdfTextSpanElement>> = _extractedSpans.asStateFlow()

  private val _pageTextAnalysis = MutableStateFlow<PdfPageTextAnalysis?>(null)
  val pageTextAnalysis: StateFlow<PdfPageTextAnalysis?> = _pageTextAnalysis.asStateFlow()

  private val _selectedTool = MutableStateFlow(EditorToolMode.SELECT)
  val selectedTool: StateFlow<EditorToolMode> = _selectedTool.asStateFlow()

  private val _selectedLayerId = MutableStateFlow<String?>(null)
  val selectedLayerId: StateFlow<String?> = _selectedLayerId.asStateFlow()

  private val _undoStack = MutableStateFlow<List<EditorDocumentSnapshot>>(emptyList())
  private val _redoStack = MutableStateFlow<List<EditorDocumentSnapshot>>(emptyList())
  private val _hasRestoredDraft = MutableStateFlow(false)

  val canUndo: StateFlow<Boolean> =
    _undoStack.combine(_pages) { stack, _ -> stack.isNotEmpty() }
      .stateIn(viewModelScope, SharingStarted.Eagerly, false)

  val canRedo: StateFlow<Boolean> =
    _redoStack.combine(_pages) { stack, _ -> stack.isNotEmpty() }
      .stateIn(viewModelScope, SharingStarted.Eagerly, false)

  val hasUnsavedChanges: StateFlow<Boolean> =
    _undoStack.combine(_hasRestoredDraft) { undo, restored -> undo.isNotEmpty() || restored }
      .stateIn(viewModelScope, SharingStarted.Eagerly, false)

  private val _isLoading = MutableStateFlow(true)
  val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

  private val _isBusyBuilding = MutableStateFlow(false)
  val isBusyBuilding: StateFlow<Boolean> = _isBusyBuilding.asStateFlow()

  private val _buildProgress = MutableStateFlow(0f)
  val buildProgress: StateFlow<Float> = _buildProgress.asStateFlow()

  private val _buildProgressText = MutableStateFlow("")
  val buildProgressText: StateFlow<String> = _buildProgressText.asStateFlow()

  private val _errorMessage = MutableStateFlow<String?>(null)
  val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

  private val _statusMessage = MutableStateFlow<String?>(null)
  val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

  private val _isMatchingFont = MutableStateFlow(false)
  val isMatchingFont: StateFlow<Boolean> = _isMatchingFont.asStateFlow()

  private val _aiFontSuggestion = MutableStateFlow<AiFontMatchSuggestion?>(null)
  val aiFontSuggestion: StateFlow<AiFontMatchSuggestion?> = _aiFontSuggestion.asStateFlow()

  private val _aiSignatureAnalysis = MutableStateFlow<DocumentSignatureAnalysis?>(null)
  val aiSignatureAnalysis: StateFlow<DocumentSignatureAnalysis?> = _aiSignatureAnalysis.asStateFlow()

  private val _isAnalyzingSignature = MutableStateFlow(false)
  val isAnalyzingSignature: StateFlow<Boolean> = _isAnalyzingSignature.asStateFlow()

  private val _scanProgress = MutableStateFlow(EditorScanProgress())
  val scanProgress: StateFlow<EditorScanProgress> = _scanProgress.asStateFlow()

  private val _inlineEditSession = MutableStateFlow<InlineTextEditSession?>(null)
  val inlineEditSession: StateFlow<InlineTextEditSession?> = _inlineEditSession.asStateFlow()

  private val _importedFonts =
    MutableStateFlow<List<ImportedCustomFont>>(FontLibraryManager.listImportedFonts(application))
  val importedFonts: StateFlow<List<ImportedCustomFont>> = _importedFonts.asStateFlow()

  private val _copiedLayerClipboard = MutableStateFlow<PdfEditLayer?>(null)
  val copiedLayerClipboard: StateFlow<PdfEditLayer?> = _copiedLayerClipboard.asStateFlow()

  private val _previewPdfFile = MutableStateFlow<File?>(null)
  val previewPdfFile: StateFlow<File?> = _previewPdfFile.asStateFlow()

  private val _previewBitmaps = MutableStateFlow<List<Bitmap>>(emptyList())
  val previewBitmaps: StateFlow<List<Bitmap>> = _previewBitmaps.asStateFlow()

  private var gestureCheckpointSnapshot: EditorDocumentSnapshot? = null
  private var lastLoadedKey: String? = null
  private var pendingInitialPageIndex: Int = 0
  private var pendingHasExplicitInitialPage: Boolean = false
  private var pageRenderJob: Job? = null
  private var prefetchJob: Job? = null
  private var draftSaveJob: Job? = null
  private val basePageCache = LruCache<String, Bitmap>(3)
  private val spansCache = LruCache<String, List<PdfTextSpanElement>>(8)
  private val analysisCache = LruCache<String, PdfPageTextAnalysis>(8)

  fun loadDocument(
    sourceUriString: String?,
    managedPdfId: Long?,
    initialPageIndex: Int = 0,
    hasExplicitInitialPage: Boolean = false,
  ) {
    val key = "${sourceUriString.orEmpty()}|${managedPdfId ?: -1L}"
    if (key == lastLoadedKey && _session.value != null) return
    lastLoadedKey = key
    pendingInitialPageIndex = initialPageIndex.coerceAtLeast(0)
    pendingHasExplicitInitialPage = hasExplicitInitialPage || initialPageIndex > 0

    viewModelScope.launch {
      _isLoading.value = true
      _errorMessage.value = null
      _inlineEditSession.value = null
      _scanProgress.value =
        EditorScanProgress(
          stage = EditorScanStage.OPENING_DOCUMENT,
          progressFraction = 0.08f,
          detail = "Reading PDF file stream…",
        )
      try {
        editorEngine.cleanupSession(_session.value?.sessionDir)
        val loaded =
          when {
            managedPdfId != null && managedPdfId > 0L -> {
              val entity =
                pdfRepository.getPdfById(managedPdfId)
                  ?: throw IllegalStateException("Document not found in library.")
              editorEngine.openEditableSessionFromManagedPdf(entity)
            }
            !sourceUriString.isNullOrBlank() -> {
              editorEngine.openEditableSessionFromUri(Uri.parse(sourceUriString))
            }
            else -> throw IllegalArgumentException("No PDF selected to edit.")
          }
        _scanProgress.value =
          EditorScanProgress(
            stage = EditorScanStage.ANALYZING_STRUCTURE,
            progressFraction = 0.28f,
            detail = "Inspecting ${loaded.originalPageCount.coerceAtLeast(1)} page(s) & catalog…",
          )
        initializeFromSession(loaded, reportScanTelemetry = true)
      } catch (e: CancellationException) {
        throw e
      } catch (t: Throwable) {
        _errorMessage.value = t.localizedMessage ?: "Failed to open PDF for editing."
      } finally {
        _isLoading.value = false
      }
    }
  }

  fun unlockEncryptedDocument(password: String) {
    val active = _session.value ?: return
    viewModelScope.launch {
      _isLoading.value = true
      _errorMessage.value = null
      _scanProgress.value =
        EditorScanProgress(
          stage = EditorScanStage.OPENING_DOCUMENT,
          progressFraction = 0.14f,
          detail = "Unlocking encrypted PDF…",
        )
      try {
        val unlocked = editorEngine.unlockExistingSession(active, password)
        initializeFromSession(unlocked, reportScanTelemetry = true)
      } catch (e: CancellationException) {
        throw e
      } catch (t: Throwable) {
        _statusMessage.value = t.localizedMessage ?: "Incorrect PDF password."
      } finally {
        _isLoading.value = false
      }
    }
  }

  private suspend fun initializeFromSession(
    loaded: EditSessionSource,
    reportScanTelemetry: Boolean = false,
  ) {
    basePageCache.evictAll()
    spansCache.evictAll()
    analysisCache.evictAll()
    _session.value = loaded
    _undoStack.value = emptyList()
    _redoStack.value = emptyList()
    _selectedLayerId.value = null
    _inlineEditSession.value = null
    _hasRestoredDraft.value = false
    if (loaded.isEncryptedLocked) {
      _pages.value = emptyList()
      _currentPageBitmap.value = null
      _extractedSpans.value = emptyList()
      _pageTextAnalysis.value = null
      _scanProgress.value =
        EditorScanProgress(
          stage = EditorScanStage.READY,
          progressFraction = 1f,
          detail = "Password required",
        )
      return
    }
    val restoredDraft = editorEngine.loadWorkspaceDraft(loaded)
    if (restoredDraft != null) {
      _pages.value = restoredDraft.pages
      val maxIdx = (restoredDraft.pages.size - 1).coerceAtLeast(0)
      val resolvedPageIdx =
        if (pendingHasExplicitInitialPage) pendingInitialPageIndex.coerceIn(0, maxIdx)
        else restoredDraft.selectedPageIdx.coerceIn(0, maxIdx)
      _currentPageIndex.value = resolvedPageIdx
      _hasRestoredDraft.value =
        restoredDraft.pages.any {
          it.layers.isNotEmpty() || it.textEdits.isNotEmpty() || it.rotationDeltaDegrees != 0 || it.originalPageIndex == null
        }
      val unconfirmedSig =
        restoredDraft.pages
          .getOrNull(resolvedPageIdx)
          ?.layers
          ?.filterIsInstance<PdfEditLayer.SignatureLayer>()
          ?.lastOrNull { !it.isConfirmed }
      _selectedLayerId.value = unconfirmedSig?.id
      refreshCurrentPageRender(reportScanTelemetry = reportScanTelemetry)
      return
    }
    val initialPages =
      (0 until loaded.originalPageCount.coerceAtLeast(1)).map { idx ->
        EditorPageSpec(originalPageIndex = idx)
      }
    _pages.value = initialPages
    _currentPageIndex.value = pendingInitialPageIndex.coerceIn(0, (initialPages.size - 1).coerceAtLeast(0))
    refreshCurrentPageRender(reportScanTelemetry = reportScanTelemetry)
  }

  fun selectPage(index: Int) {
    val maxIdx = (_pages.value.size - 1).coerceAtLeast(0)
    val clamped = index.coerceIn(0, maxIdx)
    if (clamped == _currentPageIndex.value) return
    if (_inlineEditSession.value != null) {
      commitInlineEdit(switchToSelect = false)
    }
    _currentPageIndex.value = clamped
    val unconfirmedSig =
      _pages.value
        .getOrNull(clamped)
        ?.layers
        ?.filterIsInstance<PdfEditLayer.SignatureLayer>()
        ?.lastOrNull { !it.isConfirmed }
    _selectedLayerId.value = unconfirmedSig?.id
    _aiSignatureAnalysis.value = null
    persistDraftAsync()
    pageRenderJob?.cancel()
    prefetchJob?.cancel()
    pageRenderJob = viewModelScope.launch { refreshCurrentPageRender(reportScanTelemetry = false) }
  }

  fun selectTool(mode: EditorToolMode) {
    if (_inlineEditSession.value != null && mode != _selectedTool.value) {
      commitInlineEdit(switchToSelect = false)
    }
    _selectedTool.value = mode
    if (mode != EditorToolMode.SELECT) {
      _selectedLayerId.value = null
    }
  }

  fun selectLayer(layerId: String?) {
    val active = _inlineEditSession.value
    val activeLayerId = (active as? InlineTextEditSession.ExistingTextLayer)?.draftLayer?.id
    if (active != null && (layerId == null || layerId != activeLayerId)) {
      commitInlineEdit(switchToSelect = false)
    }
    _selectedLayerId.value = layerId
  }

  fun clearStatus() {
    _statusMessage.value = null
  }

  fun clearAiFontSuggestion() {
    _aiFontSuggestion.value = null
  }

  fun clearPreview() {
    _previewBitmaps.value.forEach { if (!it.isRecycled) it.recycle() }
    _previewBitmaps.value = emptyList()
    _previewPdfFile.value?.delete()
    _previewPdfFile.value = null
  }

  private fun pageCacheKey(spec: EditorPageSpec): String =
    "${spec.originalPageIndex ?: spec.id}_${spec.insertedImagePath.orEmpty()}_${spec.rotationDeltaDegrees}"

  private suspend fun refreshCurrentPageRender(reportScanTelemetry: Boolean = false) {
    val sess = _session.value ?: return
    if (sess.isEncryptedLocked) return
    val list = _pages.value
    val idx = _currentPageIndex.value.coerceIn(0, (list.size - 1).coerceAtLeast(0))
    val spec = list.getOrNull(idx) ?: return
    val key = pageCacheKey(spec)

    if (reportScanTelemetry) {
      _scanProgress.value =
        EditorScanProgress(
          stage = EditorScanStage.DETECTING_TEXT_LAYOUT,
          progressFraction = 0.45f,
          detail = "Parsing PDF content stream & layout…",
        )
    }

    val cachedSpans = spansCache.get(key)
    val cachedAnalysis = analysisCache.get(key)
    if (cachedSpans != null && cachedAnalysis != null) {
      _extractedSpans.value = cachedSpans
      _pageTextAnalysis.value = cachedAnalysis
    } else {
      val inspection =
        editorEngine.inspectPageText(
          sess.workingPdf,
          spec.originalPageIndex,
          spec.rotationDeltaDegrees,
        )
      if (reportScanTelemetry) {
        val detectedFontCount = inspection.analysis.detectedFontFamilies.size
        _scanProgress.value =
          EditorScanProgress(
            stage = EditorScanStage.IDENTIFYING_FONTS,
            progressFraction = 0.64f,
            detail =
              if (detectedFontCount > 0) "Identified $detectedFontCount font style(s) on page…"
              else "Checking typography & font resources…",
          )
      }
      spansCache.put(key, inspection.spans)
      analysisCache.put(key, inspection.analysis)
      _extractedSpans.value = inspection.spans
      _pageTextAnalysis.value = inspection.analysis
    }

    if (reportScanTelemetry) {
      _scanProgress.value =
        EditorScanProgress(
          stage = EditorScanStage.RECOGNIZING_POSITIONS,
          progressFraction = 0.80f,
          detail = "Mapping ${_extractedSpans.value.size} text region coordinate(s)…",
        )
    }

    val cachedBmp = basePageCache.get(key)?.takeIf { !it.isRecycled }
    val bmp =
      cachedBmp
        ?: editorEngine.renderBasePageBitmap(sess.workingPdf, spec, targetWidthPx = 1240)?.also {
          basePageCache.put(key, it)
        }
    _currentPageBitmap.value = bmp

    if (reportScanTelemetry) {
      val fontsList = _pageTextAnalysis.value?.detectedFontFamilies.orEmpty()
      _scanProgress.value =
        EditorScanProgress(
          stage = EditorScanStage.PREPARING_WORKSPACE,
          progressFraction = 0.94f,
          detail = "Preparing editing canvas…",
          detectedFonts = fontsList,
          spansRecognized = _extractedSpans.value.size,
        )
      _scanProgress.value =
        EditorScanProgress(
          stage = EditorScanStage.READY,
          progressFraction = 1f,
          detail = "Ready",
          detectedFonts = fontsList,
          spansRecognized = _extractedSpans.value.size,
          isComplete = true,
        )
    }

    scheduleAdjacentPrefetch(sess, list, idx)
  }

  private fun scheduleAdjacentPrefetch(
    sess: EditSessionSource,
    pages: List<EditorPageSpec>,
    currentIndex: Int,
  ) {
    if (!DevicePerformanceTier.profile(getApplication()).prefetchAdjacentPages) return
    val candidateSpecs = listOfNotNull(pages.getOrNull(currentIndex + 1), pages.getOrNull(currentIndex - 1))
    if (candidateSpecs.isEmpty()) return
    prefetchJob?.cancel()
    prefetchJob =
      viewModelScope.launch {
        for (spec in candidateSpecs) {
          val key = pageCacheKey(spec)
          if (basePageCache.get(key)?.takeIf { !it.isRecycled } == null) {
            val prefetchedBmp = editorEngine.renderBasePageBitmap(sess.workingPdf, spec, targetWidthPx = 1240)
            if (prefetchedBmp != null) {
              basePageCache.put(key, prefetchedBmp)
            }
          }
          if (spansCache.get(key) == null || analysisCache.get(key) == null) {
            val inspection =
              editorEngine.inspectPageText(
                sess.workingPdf,
                spec.originalPageIndex,
                spec.rotationDeltaDegrees,
              )
            spansCache.put(key, inspection.spans)
            analysisCache.put(key, inspection.analysis)
          }
        }
      }
  }

  private fun persistDraftAsync() {
    val sess = _session.value ?: return
    if (sess.isEncryptedLocked || _pages.value.isEmpty()) return
    val snap = EditorDocumentSnapshot(_pages.value, _currentPageIndex.value)
    draftSaveJob?.cancel()
    draftSaveJob =
      viewModelScope.launch {
        runCatching { editorEngine.saveWorkspaceDraft(sess, snap) }
      }
  }

  fun discardDraft() {
    val sess = _session.value ?: return
    draftSaveJob?.cancel()
    _hasRestoredDraft.value = false
    viewModelScope.launch { runCatching { editorEngine.clearWorkspaceDraft(sess) } }
  }

  private fun pushSnapshotAndUpdate(
    newSelectedPage: Int = _currentPageIndex.value,
    mutate: (List<EditorPageSpec>) -> List<EditorPageSpec>,
  ) {
    val currentSnap = EditorDocumentSnapshot(_pages.value, _currentPageIndex.value)
    val updated = mutate(_pages.value)
    if (updated == _pages.value) return
    _undoStack.value = (_undoStack.value + currentSnap).takeLast(50)
    _redoStack.value = emptyList()
    _pages.value = updated
    _currentPageIndex.value = newSelectedPage.coerceIn(0, (updated.size - 1).coerceAtLeast(0))
    persistDraftAsync()
  }

  fun undo() {
    val stack = _undoStack.value
    if (stack.isEmpty()) return
    _inlineEditSession.value = null
    val currentSnap = EditorDocumentSnapshot(_pages.value, _currentPageIndex.value)
    val prev = stack.last()
    val prevPage = _pages.value.getOrNull(_currentPageIndex.value)
    val restoredPage = prev.pages.getOrNull(prev.selectedPageIdx)
    _undoStack.value = stack.dropLast(1)
    _redoStack.value = (_redoStack.value + currentSnap).takeLast(50)
    _pages.value = prev.pages
    _currentPageIndex.value = prev.selectedPageIdx.coerceIn(0, (prev.pages.size - 1).coerceAtLeast(0))
    _selectedLayerId.value = null
    persistDraftAsync()
    if (prevPage?.id != restoredPage?.id || prevPage?.rotationDeltaDegrees != restoredPage?.rotationDeltaDegrees) {
      viewModelScope.launch { refreshCurrentPageRender() }
    }
  }

  fun redo() {
    val stack = _redoStack.value
    if (stack.isEmpty()) return
    _inlineEditSession.value = null
    val currentSnap = EditorDocumentSnapshot(_pages.value, _currentPageIndex.value)
    val next = stack.last()
    val prevPage = _pages.value.getOrNull(_currentPageIndex.value)
    val restoredPage = next.pages.getOrNull(next.selectedPageIdx)
    _redoStack.value = stack.dropLast(1)
    _undoStack.value = (_undoStack.value + currentSnap).takeLast(50)
    _pages.value = next.pages
    _currentPageIndex.value = next.selectedPageIdx.coerceIn(0, (next.pages.size - 1).coerceAtLeast(0))
    _selectedLayerId.value = null
    persistDraftAsync()
    if (prevPage?.id != restoredPage?.id || prevPage?.rotationDeltaDegrees != restoredPage?.rotationDeltaDegrees) {
      viewModelScope.launch { refreshCurrentPageRender() }
    }
  }

  fun beginGestureCheckpoint() {
    if (gestureCheckpointSnapshot == null) {
      gestureCheckpointSnapshot = EditorDocumentSnapshot(_pages.value, _currentPageIndex.value)
    }
  }

  fun endGestureCheckpoint() {
    val snap = gestureCheckpointSnapshot ?: return
    gestureCheckpointSnapshot = null
    if (snap.pages != _pages.value) {
      _undoStack.value = (_undoStack.value + snap).takeLast(50)
      _redoStack.value = emptyList()
      persistDraftAsync()
    }
  }

  fun updateLayerInPlace(layer: PdfEditLayer) {
    val pageIdx = _currentPageIndex.value
    val list = _pages.value.toMutableList()
    val page = list.getOrNull(pageIdx) ?: return
    val nextLayers = page.layers.map { if (it.id == layer.id) layer else it }
    list[pageIdx] = page.copy(layers = nextLayers)
    _pages.value = list
  }

  fun addLayer(layer: PdfEditLayer, selectAfter: Boolean = true) {
    val pageIdx = _currentPageIndex.value
    pushSnapshotAndUpdate { list ->
      list.mapIndexed { idx, spec ->
        if (idx == pageIdx) spec.copy(layers = spec.layers + layer) else spec
      }
    }
    if (selectAfter) {
      _selectedLayerId.value = layer.id
      _selectedTool.value = EditorToolMode.SELECT
    }
  }

  fun updateLayerWithUndo(layer: PdfEditLayer) {
    val pageIdx = _currentPageIndex.value
    pushSnapshotAndUpdate { list ->
      list.mapIndexed { idx, spec ->
        if (idx == pageIdx) {
          spec.copy(layers = spec.layers.map { if (it.id == layer.id) layer else it })
        } else {
          spec
        }
      }
    }
  }

  fun deleteSelectedLayer() {
    val targetId = _selectedLayerId.value ?: return
    val pageIdx = _currentPageIndex.value
    pushSnapshotAndUpdate { list ->
      list.mapIndexed { idx, spec ->
        if (idx == pageIdx) spec.copy(layers = spec.layers.filterNot { it.id == targetId }) else spec
      }
    }
    _selectedLayerId.value = null
  }

  fun createTextEditDraftFromSpan(span: PdfTextSpanElement): PdfTextEditOp {
    val existing =
      _pages.value
        .getOrNull(_currentPageIndex.value)
        ?.textEdits
        ?.firstOrNull { it.targetSpanId == span.id }
    if (existing != null) {
      return if (existing.action == PdfTextEditAction.DELETE) {
        existing.copy(action = PdfTextEditAction.REPLACE, newText = existing.originalText)
      } else {
        existing
      }
    }
    val bmp = _currentPageBitmap.value
    val match =
      editorEngine.heuristicFontMatch(
        pageBitmap = bmp,
        normLeft = span.normLeft,
        normTop = span.normTop,
        normRight = span.normRight,
        normBottom = span.normBottom,
        extractedSpan = span,
      )
    return PdfTextEditOp(
      targetSpanId = span.id,
      streamStartOpIndex = span.streamStartOpIndex,
      streamEndOpIndex = span.streamEndOpIndex,
      action = PdfTextEditAction.REPLACE,
      originalText = span.text,
      newText = span.text,
      normLeft = span.normLeft,
      normTop = span.normTop,
      normRight = span.normRight,
      normBottom = span.normBottom,
      fontFamily = match.fontFamily,
      fontSizeSp = match.fontSizeSp,
      colorArgb = match.colorArgb,
      isBold = match.isBold,
      isItalic = match.isItalic,
      isUnderline = false,
      alignment = match.alignment,
      lineSpacingMultiplier = match.lineSpacingMultiplier,
      useOverlayFallback = !span.isDirectlyEditable,
      fallbackCoverColorArgb = match.backgroundColorArgb,
      overrideFontFamily = false,
      origColorArgb = match.colorArgb,
      origFontSizePt = match.fontSizeSp,
      importedFontId = match.importedFontId ?: span.importedFontId,
      fontMatchQuality = match.matchQuality,
      detectedFontRawName = span.fontName.ifBlank { match.detectedFontName },
    )
  }

  fun startInlineEditForSpan(span: PdfTextSpanElement) {
    val active = _inlineEditSession.value
    if (active is InlineTextEditSession.ExistingSpan && active.span.id == span.id) return
    if (active != null) {
      commitInlineEdit(switchToSelect = false)
    }
    val draft = createTextEditDraftFromSpan(span)
    _selectedLayerId.value = null
    _inlineEditSession.value =
      InlineTextEditSession.ExistingSpan(
        pageIndex = _currentPageIndex.value,
        span = span,
        draftOp = draft,
      )
  }

  fun startInlineAddTextAt(
    normX: Float,
    normY: Float,
    boxed: Boolean,
    preferredFont: EditorFontFamily? = null,
    preferredSizeSp: Float? = null,
    preferredColorArgb: Int? = null,
    preferredAlignment: EditorTextAlignment? = null,
  ) {
    if (_inlineEditSession.value != null) {
      commitInlineEdit(switchToSelect = false)
    }
    val clampedX = normX.coerceIn(0.24f, 0.76f)
    val clampedY = normY.coerceIn(0.08f, 0.92f)
    val nearestSpan =
      _extractedSpans.value.minByOrNull { s ->
        val dx = s.normCenterX - clampedX
        val dy = s.normCenterY - clampedY
        dx * dx + dy * dy
      }
    val targetSize =
      (preferredSizeSp ?: com.example.pdf.DEFAULT_ADD_TEXT_FONT_SIZE_SP).coerceIn(8f, 72f)
    val targetFamily = preferredFont ?: nearestSpan?.matchedFamily ?: EditorFontFamily.SANS
    val targetColor = preferredColorArgb ?: Color.parseColor("#111827")
    val targetAlignment = preferredAlignment ?: EditorTextAlignment.LEFT
    val draft =
      PdfEditLayer.TextLayer(
        text = "",
        normCenterX = clampedX,
        normCenterY = clampedY,
        widthFraction = 0.50f,
        heightFractionHint = 0.06f,
        fontFamily = targetFamily,
        fontSizeSp = targetSize,
        colorArgb = targetColor,
        isBold = false,
        isItalic = false,
        isUnderline = false,
        alignment = targetAlignment,
        importedFontId = null,
        boxFillColorArgb = if (boxed) Color.WHITE else null,
        boxBorderColorArgb = if (boxed) Color.parseColor("#374151") else null,
      )
    _selectedLayerId.value = null
    _inlineEditSession.value =
      InlineTextEditSession.NewText(
        pageIndex = _currentPageIndex.value,
        draftLayer = draft,
      )
  }

  fun startInlineEditForTextLayer(layer: PdfEditLayer.TextLayer) {
    val active = _inlineEditSession.value
    if (active is InlineTextEditSession.ExistingTextLayer && active.draftLayer.id == layer.id) return
    if (active != null) {
      commitInlineEdit(switchToSelect = false)
    }
    _selectedLayerId.value = layer.id
    _inlineEditSession.value =
      InlineTextEditSession.ExistingTextLayer(
        pageIndex = _currentPageIndex.value,
        draftLayer = layer,
      )
  }

  fun updateInlineDraftOp(transform: (PdfTextEditOp) -> PdfTextEditOp) {
    val active = _inlineEditSession.value as? InlineTextEditSession.ExistingSpan ?: return
    _inlineEditSession.value = active.copy(draftOp = transform(active.draftOp))
  }

  fun updateInlineDraftLayer(transform: (PdfEditLayer.TextLayer) -> PdfEditLayer.TextLayer) {
    when (val active = _inlineEditSession.value) {
      is InlineTextEditSession.NewText -> {
        _inlineEditSession.value = active.copy(draftLayer = transform(active.draftLayer))
      }
      is InlineTextEditSession.ExistingTextLayer -> {
        val next = transform(active.draftLayer)
        _inlineEditSession.value = active.copy(draftLayer = next)
        updateLayerInPlace(next)
      }
      else -> Unit
    }
  }

  fun commitInlineEdit(switchToSelect: Boolean = true) {
    when (val active = _inlineEditSession.value) {
      null -> Unit
      is InlineTextEditSession.ExistingSpan -> {
        _inlineEditSession.value = null
        val op = active.draftOp
        if (op.newText.isBlank()) {
          applyStreamTextEdit(op.copy(action = PdfTextEditAction.DELETE, newText = ""))
        } else {
          applyStreamTextEdit(op)
        }
      }
      is InlineTextEditSession.NewText -> {
        _inlineEditSession.value = null
        if (active.draftLayer.text.isNotBlank()) {
          addLayer(active.draftLayer, selectAfter = switchToSelect)
          _statusMessage.value = "Text added to page ${_currentPageIndex.value + 1}"
        }
      }
      is InlineTextEditSession.ExistingTextLayer -> {
        _inlineEditSession.value = null
        if (active.draftLayer.text.isBlank()) {
          _selectedLayerId.value = active.draftLayer.id
          deleteSelectedLayer()
        } else {
          updateLayerWithUndo(active.draftLayer)
        }
      }
    }
  }

  fun cancelInlineEdit() {
    _inlineEditSession.value = null
  }

  fun deleteInlineOrSelectedText() {
    when (val active = _inlineEditSession.value) {
      is InlineTextEditSession.ExistingSpan -> {
        _inlineEditSession.value = null
        applyStreamTextEdit(active.draftOp.copy(action = PdfTextEditAction.DELETE, newText = ""))
      }
      is InlineTextEditSession.NewText -> {
        _inlineEditSession.value = null
      }
      is InlineTextEditSession.ExistingTextLayer -> {
        _inlineEditSession.value = null
        _selectedLayerId.value = active.draftLayer.id
        deleteSelectedLayer()
      }
      null -> deleteSelectedLayer()
    }
  }

  fun copyActiveTextToClipboard(): String? {
    when (val active = _inlineEditSession.value) {
      is InlineTextEditSession.ExistingSpan -> {
        val text = active.draftOp.newText.ifBlank { active.draftOp.originalText }
        val op = active.draftOp
        _copiedLayerClipboard.value =
          PdfEditLayer.TextLayer(
            text = text,
            fontFamily = op.fontFamily,
            fontSizeSp = op.fontSizeSp,
            colorArgb = op.colorArgb,
            isBold = op.isBold,
            isItalic = op.isItalic,
            isUnderline = op.isUnderline,
            alignment = op.alignment,
            importedFontId = op.importedFontId,
          )
        _statusMessage.value = "Copied text"
        return text
      }
      is InlineTextEditSession.NewText -> {
        val text = active.draftLayer.text
        if (text.isNotBlank()) {
          _copiedLayerClipboard.value = active.draftLayer.copy(id = UUID.randomUUID().toString())
          _statusMessage.value = "Copied text"
          return text
        }
        return null
      }
      is InlineTextEditSession.ExistingTextLayer -> {
        val text = active.draftLayer.text
        _copiedLayerClipboard.value = active.draftLayer.copy(id = UUID.randomUUID().toString())
        _statusMessage.value = "Copied text"
        return text
      }
      null -> {
        val layerId = _selectedLayerId.value ?: return null
        val selected =
          _pages.value
            .getOrNull(_currentPageIndex.value)
            ?.layers
            ?.firstOrNull { it.id == layerId }
            ?: return null
        if (selected is PdfEditLayer.TextLayer) {
          _copiedLayerClipboard.value = selected.copy(id = UUID.randomUUID().toString())
          _statusMessage.value = "Copied text block"
          return selected.text
        }
        return null
      }
    }
  }

  fun cutActiveTextLayer(): String? {
    val copied = copyActiveTextToClipboard()
    deleteInlineOrSelectedText()
    if (copied != null) {
      _statusMessage.value = "Cut text"
    }
    return copied
  }

  fun pasteClipboardLayerAt(normX: Float = 0.5f, normY: Float = 0.5f) {
    val clip = _copiedLayerClipboard.value as? PdfEditLayer.TextLayer ?: return
    val pasted =
      clip.copy(
        id = UUID.randomUUID().toString(),
        normCenterX = normX.coerceIn(0.15f, 0.85f),
        normCenterY = normY.coerceIn(0.10f, 0.90f),
      )
    addLayer(pasted, selectAfter = true)
    _statusMessage.value = "Pasted text"
  }

  fun importCustomFontFromUri(uri: Uri, applyToActiveText: Boolean = true): ImportedCustomFont? {
    return when (val result = FontLibraryManager.importCustomFontFromUri(getApplication(), uri)) {
      is FontLibraryManager.FontImportResult.Success -> {
        val imported = result.font
        _importedFonts.value = FontLibraryManager.listImportedFonts(getApplication())
        if (applyToActiveText) {
          when (_inlineEditSession.value) {
            is InlineTextEditSession.ExistingSpan -> {
              updateInlineDraftOp {
                it.copy(
                  importedFontId = imported.id,
                  overrideFontFamily = true,
                  fontMatchQuality = FontMatchQuality.IMPORTED_FONT,
                )
              }
            }
            is InlineTextEditSession.NewText,
            is InlineTextEditSession.ExistingTextLayer -> {
              updateInlineDraftLayer { it.copy(importedFontId = imported.id) }
            }
            null -> {
              val selId = _selectedLayerId.value
              val selLayer =
                _pages.value
                  .getOrNull(_currentPageIndex.value)
                  ?.layers
                  ?.filterIsInstance<PdfEditLayer.TextLayer>()
                  ?.firstOrNull { it.id == selId }
              if (selLayer != null) {
                updateLayerWithUndo(selLayer.copy(importedFontId = imported.id))
              }
            }
          }
        }
        _statusMessage.value =
          if (result.wasDuplicate) "Selected existing font \"${imported.displayName}\""
          else "Imported font \"${imported.displayName}\""
        imported
      }
      is FontLibraryManager.FontImportResult.Error -> {
        _statusMessage.value = result.reason
        null
      }
    }
  }

  fun deleteCustomFont(fontId: String) {
    if (FontLibraryManager.deleteImportedFont(getApplication(), fontId)) {
      _importedFonts.value = FontLibraryManager.listImportedFonts(getApplication())
      _statusMessage.value = "Removed imported font"
    }
  }

  fun applyStreamTextEdit(op: PdfTextEditOp) {
    val pageIdx = _currentPageIndex.value
    pushSnapshotAndUpdate { list ->
      list.mapIndexed { idx, spec ->
        if (idx == pageIdx) {
          val filtered = spec.textEdits.filterNot { it.targetSpanId == op.targetSpanId || it.id == op.id }
          spec.copy(textEdits = filtered + op)
        } else {
          spec
        }
      }
    }
    _selectedLayerId.value = null
    _statusMessage.value =
      when {
        op.action == PdfTextEditAction.DELETE -> "Text deleted from page"
        op.useOverlayFallback -> "Text updated with matched style"
        else -> "PDF text updated cleanly"
      }
  }

  fun deleteExistingPdfSpan(span: PdfTextSpanElement) {
    val draft = createTextEditDraftFromSpan(span)
    applyStreamTextEdit(draft.copy(action = PdfTextEditAction.DELETE, newText = ""))
  }

  fun revertStreamTextEdit(editId: String) {
    val pageIdx = _currentPageIndex.value
    pushSnapshotAndUpdate { list ->
      list.mapIndexed { idx, spec ->
        if (idx == pageIdx) {
          spec.copy(textEdits = spec.textEdits.filterNot { it.id == editId })
        } else {
          spec
        }
      }
    }
    _statusMessage.value = "Restored original PDF text"
  }

  fun addDoodleLayer(strokes: List<DoodleStrokeData>) {
    if (strokes.isEmpty()) return
    addLayer(PdfEditLayer.DoodleLayer(strokes = strokes), selectAfter = false)
    _statusMessage.value = "Freehand strokes added to page ${_currentPageIndex.value + 1}"
  }

  fun addImageFromUri(uri: Uri) {
    val sess = _session.value ?: return
    viewModelScope.launch {
      try {
        val (file, aspect) = editorEngine.stageImageToSession(sess.sessionDir, uri)
        addLayer(
          PdfEditLayer.ImageLayer(
            cachedImagePath = file.absolutePath,
            aspectRatio = aspect,
          ),
          selectAfter = true,
        )
        _statusMessage.value = "Image added — drag to position or resize"
      } catch (e: CancellationException) {
        throw e
      } catch (t: Throwable) {
        _statusMessage.value = t.localizedMessage ?: "Could not load selected image."
      }
    }
  }

  fun cropImageLayer(
    layerId: String,
    leftFrac: Float,
    topFrac: Float,
    rightFrac: Float,
    bottomFrac: Float,
  ) {
    val sess = _session.value ?: return
    val currentLayer =
      _pages.value
        .getOrNull(_currentPageIndex.value)
        ?.layers
        ?.filterIsInstance<PdfEditLayer.ImageLayer>()
        ?.firstOrNull { it.id == layerId }
        ?: return
    viewModelScope.launch {
      try {
        val cropped =
          editorEngine.cropImageAsset(
            sessionDir = sess.sessionDir,
            sourceImagePath = currentLayer.cachedImagePath,
            leftFrac = leftFrac,
            topFrac = topFrac,
            rightFrac = rightFrac,
            bottomFrac = bottomFrac,
          )
        if (cropped != null) {
          val (newFile, newAspect) = cropped
          updateLayerWithUndo(
            currentLayer.copy(
              cachedImagePath = newFile.absolutePath,
              aspectRatio = newAspect,
            )
          )
          _statusMessage.value = "Image cropped"
        }
      } catch (e: CancellationException) {
        throw e
      } catch (t: Throwable) {
        _statusMessage.value = t.localizedMessage ?: "Could not crop image."
      }
    }
  }

  fun insertImagePageAfterCurrent(uri: Uri) {
    val insertIdx = (_currentPageIndex.value + 1).coerceIn(0, _pages.value.size)
    insertImagePagesAt(insertIdx, listOf(uri))
  }

  fun insertImagePagesAt(insertIndex: Int, uris: List<Uri>) {
    val sess = _session.value ?: return
    if (uris.isEmpty()) return
    viewModelScope.launch {
      try {
        val stagedSpecs =
          uris.map { uri ->
            val (file, _) = editorEngine.stageImageToSession(sess.sessionDir, uri)
            EditorPageSpec(originalPageIndex = null, insertedImagePath = file.absolutePath)
          }
        val clampedIdx = insertIndex.coerceIn(0, _pages.value.size)
        pushSnapshotAndUpdate(newSelectedPage = clampedIdx) { list ->
          list.toMutableList().apply { addAll(clampedIdx, stagedSpecs) }
        }
        refreshCurrentPageRender()
        _statusMessage.value =
          if (stagedSpecs.size == 1) "Inserted image page at page ${clampedIdx + 1}"
          else "Inserted ${stagedSpecs.size} image pages at page ${clampedIdx + 1}"
      } catch (e: CancellationException) {
        throw e
      } catch (t: Throwable) {
        _statusMessage.value = t.localizedMessage ?: "Failed to insert image page."
      }
    }
  }

  fun replacePageWithImage(index: Int, uri: Uri) {
    val sess = _session.value ?: return
    if (index !in _pages.value.indices) return
    viewModelScope.launch {
      try {
        val (file, _) = editorEngine.stageImageToSession(sess.sessionDir, uri)
        pushSnapshotAndUpdate(newSelectedPage = index) { list ->
          list.mapIndexed { idx, spec ->
            if (idx == index) {
              EditorPageSpec(
                originalPageIndex = null,
                insertedImagePath = file.absolutePath,
                rotationDeltaDegrees = 0,
              )
            } else {
              spec
            }
          }
        }
        refreshCurrentPageRender()
        _statusMessage.value = "Replaced page ${index + 1} with selected image"
      } catch (e: CancellationException) {
        throw e
      } catch (t: Throwable) {
        _statusMessage.value = t.localizedMessage ?: "Failed to replace page with image."
      }
    }
  }

  fun insertBlankPageAfterCurrent() {
    val insertIdx = (_currentPageIndex.value + 1).coerceIn(0, _pages.value.size)
    insertBlankPageAt(insertIdx)
  }

  fun insertBlankPageAt(insertIndex: Int) {
    val clampedIdx = insertIndex.coerceIn(0, _pages.value.size)
    pushSnapshotAndUpdate(newSelectedPage = clampedIdx) { list ->
      list.toMutableList().apply {
        add(clampedIdx, EditorPageSpec(originalPageIndex = null))
      }
    }
    viewModelScope.launch { refreshCurrentPageRender() }
    _statusMessage.value = "Inserted blank page at page ${clampedIdx + 1}"
  }

  fun rotatePage(index: Int, deltaDegrees: Int = 90) {
    pushSnapshotAndUpdate { list ->
      list.mapIndexed { idx, spec ->
        if (idx == index) {
          val nextRot = ((spec.rotationDeltaDegrees + deltaDegrees) % 360 + 360) % 360
          spec.copy(rotationDeltaDegrees = nextRot)
        } else {
          spec
        }
      }
    }
    if (index == _currentPageIndex.value) {
      viewModelScope.launch { refreshCurrentPageRender() }
    }
  }

  fun movePage(fromIndex: Int, toIndex: Int) {
    if (fromIndex !in _pages.value.indices || toIndex !in _pages.value.indices || fromIndex == toIndex) return
    pushSnapshotAndUpdate(newSelectedPage = toIndex) { list ->
      list.toMutableList().apply {
        val item = removeAt(fromIndex)
        add(toIndex, item)
      }
    }
    viewModelScope.launch { refreshCurrentPageRender() }
  }

  fun duplicatePage(index: Int) {
    val target = _pages.value.getOrNull(index) ?: return
    val copySpec = target.copy(id = UUID.randomUUID().toString())
    pushSnapshotAndUpdate(newSelectedPage = index + 1) { list ->
      list.toMutableList().apply { add(index + 1, copySpec) }
    }
    viewModelScope.launch { refreshCurrentPageRender() }
  }

  fun deletePage(index: Int) {
    if (_pages.value.size <= 1) {
      _statusMessage.value = "A PDF must keep at least 1 page."
      return
    }
    if (index !in _pages.value.indices) return
    val nextSel = (_currentPageIndex.value).coerceAtMost(_pages.value.size - 2)
    pushSnapshotAndUpdate(newSelectedPage = nextSel) { list ->
      list.toMutableList().apply { removeAt(index) }
    }
    _selectedLayerId.value = null
    viewModelScope.launch { refreshCurrentPageRender() }
  }

  fun createReplacementLayerFromSpan(span: PdfTextSpanElement): PdfEditLayer.TextLayer {
    val bmp = _currentPageBitmap.value
    val match =
      editorEngine.heuristicFontMatch(
        pageBitmap = bmp,
        normLeft = span.normLeft,
        normTop = span.normTop,
        normRight = span.normRight,
        normBottom = span.normBottom,
        extractedSpan = span,
      )
    return PdfEditLayer.TextLayer(
      text = span.text,
      normCenterX = span.normCenterX,
      normCenterY = span.normCenterY,
      widthFraction = (span.widthFraction + 0.04f).coerceIn(0.18f, 0.90f),
      heightFractionHint = ((span.normBottom - span.normTop) + 0.012f).coerceIn(0.03f, 0.25f),
      fontFamily = match.fontFamily,
      fontSizeSp = match.fontSizeSp,
      colorArgb = match.colorArgb,
      isBold = match.isBold,
      isItalic = match.isItalic,
      alignment = match.alignment,
      lineHeightMultiplier = match.lineSpacingMultiplier,
      importedFontId = match.importedFontId ?: span.importedFontId,
      isReplacementMask = true,
      coverColorArgb = match.backgroundColorArgb,
    )
  }

  fun runAiFontMatch(
    normLeft: Float,
    normTop: Float,
    normRight: Float,
    normBottom: Float,
    extractedSpan: PdfTextSpanElement?,
    isOnline: Boolean,
  ) {
    viewModelScope.launch {
      _isMatchingFont.value = true
      try {
        val result =
          editorEngine.matchFontForRegion(
            pageBitmap = _currentPageBitmap.value,
            normLeft = normLeft,
            normTop = normTop,
            normRight = normRight,
            normBottom = normBottom,
            extractedSpan = extractedSpan,
            isOnline = isOnline,
          )
        _aiFontSuggestion.value = result
      } catch (e: CancellationException) {
        throw e
      } catch (t: Throwable) {
        _statusMessage.value = t.localizedMessage ?: "AI Font Match could not complete."
      } finally {
        _isMatchingFont.value = false
      }
    }
  }

  fun analyzePageForSignature() {
    if (_isAnalyzingSignature.value) return
    val bmp = _currentPageBitmap.value ?: return
    viewModelScope.launch {
      _isAnalyzingSignature.value = true
      val allowanceManager = DailyAllowanceManager(getApplication())
      val operationId = "edit_aisig_${UUID.randomUUID()}"
      var creditReserved = false
      try {
        when (
          val reservation =
            allowanceManager.reserveForFeature(CreditFeature.AI_SMART_SIGNATURE, operationId)
        ) {
          is CreditReservationResult.InsufficientCredits -> {
            _statusMessage.value =
              "Not enough credits (${reservation.availableCredits} available, ${reservation.requiredCredits} required). Open Rewards Center to earn free credits."
            return@launch
          }
          is CreditReservationResult.DuplicatePrevented -> return@launch
          is CreditReservationResult.Reserved -> {
            creditReserved = true
          }
        }
        _aiSignatureAnalysis.value = AiSignatureEngine.analyzeDocumentPageWithAi(bmp)
      } catch (e: CancellationException) {
        if (creditReserved) {
          withContext(NonCancellable + Dispatchers.IO) {
            runCatching {
              allowanceManager.refundForFeature(CreditFeature.AI_SMART_SIGNATURE, operationId)
            }
          }
        }
        throw e
      } catch (t: Throwable) {
        if (creditReserved) {
          withContext(NonCancellable + Dispatchers.IO) {
            runCatching {
              allowanceManager.refundForFeature(CreditFeature.AI_SMART_SIGNATURE, operationId)
            }
          }
        }
        val baseMsg = t.localizedMessage ?: "AI page analysis could not complete."
        _statusMessage.value =
          if (creditReserved) "$baseMsg Credits refunded to your wallet." else baseMsg
      } finally {
        _isAnalyzingSignature.value = false
      }
    }
  }

  fun addSignatureBitmapLayer(
    originalSignature: Bitmap,
    inkColorArgb: Int,
    autoContrast: Boolean,
    normCenterX: Float,
    normCenterY: Float,
    widthFraction: Float,
    rotationDegrees: Float,
    opacity: Float,
  ) {
    val sess = _session.value ?: return
    viewModelScope.launch {
      try {
        val file = editorEngine.saveSignatureAsset(sess.sessionDir, originalSignature)
        val bgLum =
          _currentPageBitmap.value?.let { bmp ->
            AiSignatureEngine.detectRegionBackgroundLuminance(bmp, normCenterX, normCenterY, widthFraction)
          } ?: 1f
        val aspect = originalSignature.width.toFloat() / originalSignature.height.coerceAtLeast(1)
        addLayer(
          PdfEditLayer.SignatureLayer(
            cachedSignaturePath = file.absolutePath,
            inkColorArgb = inkColorArgb,
            autoContrast = autoContrast,
            backgroundLuminance = bgLum,
            normCenterX = normCenterX,
            normCenterY = normCenterY,
            widthFraction = widthFraction,
            aspectRatio = aspect.coerceIn(0.6f, 6f),
            rotationDegrees = rotationDegrees,
            opacity = opacity,
            isConfirmed = false,
          ),
          selectAfter = true,
        )
        _statusMessage.value = "Drag, resize, or rotate your signature, then tap Confirm"
      } catch (e: CancellationException) {
        throw e
      } catch (t: Throwable) {
        _statusMessage.value = t.localizedMessage ?: "Could not add signature layer."
      }
    }
  }

  fun confirmSignaturePlacement(layerId: String) {
    pushSnapshotAndUpdate { list ->
      list.map { spec ->
        spec.copy(
          layers =
            spec.layers.map { layer ->
              if (layer is PdfEditLayer.SignatureLayer && layer.id == layerId) {
                layer.copy(isConfirmed = true)
              } else {
                layer
              }
            }
        )
      }
    }
    if (_selectedLayerId.value == layerId) {
      _selectedLayerId.value = null
    }
    _statusMessage.value = "Signature placement confirmed"
  }

  fun unlockSignaturePlacement(layerId: String) {
    pushSnapshotAndUpdate { list ->
      list.map { spec ->
        spec.copy(
          layers =
            spec.layers.map { layer ->
              if (layer is PdfEditLayer.SignatureLayer && layer.id == layerId) {
                layer.copy(isConfirmed = false)
              } else {
                layer
              }
            }
        )
      }
    }
    _selectedLayerId.value = layerId
    _statusMessage.value = "Drag, resize, or rotate your signature, then tap Confirm"
  }

  fun cancelUnconfirmedSignature(layerId: String) {
    pushSnapshotAndUpdate { list ->
      list.map { spec ->
        spec.copy(layers = spec.layers.filterNot { it.id == layerId })
      }
    }
    if (_selectedLayerId.value == layerId) {
      _selectedLayerId.value = null
    }
    _statusMessage.value = "Signature placement cancelled"
  }

  fun buildFinalPreview() {
    val sess = _session.value ?: return
    viewModelScope.launch {
      _isBusyBuilding.value = true
      _buildProgress.value = 0f
      _buildProgressText.value = "Preparing preview..."
      try {
        clearPreview()
        val previewOut = File(sess.sessionDir, "preview_${System.currentTimeMillis()}.pdf")
        editorEngine.buildEditedPdf(sess, _pages.value, previewOut) { p, label ->
          _buildProgress.value = p
          _buildProgressText.value = label
        }
        val rendered = mutableListOf<Bitmap>()
        val pageSpecs = _pages.value.indices.map { EditorPageSpec(originalPageIndex = it) }
        for (spec in pageSpecs.take(12)) {
          val bmp = editorEngine.renderBasePageBitmap(previewOut, spec, targetWidthPx = 920)
          if (bmp != null) rendered.add(bmp)
        }
        _previewPdfFile.value = previewOut
        _previewBitmaps.value = rendered
      } catch (e: CancellationException) {
        throw e
      } catch (t: Throwable) {
        _statusMessage.value = t.localizedMessage ?: "Failed to build preview."
      } finally {
        _isBusyBuilding.value = false
      }
    }
  }

  fun saveCopyToLibrary(newName: String, onSaved: (ManagedPdfEntity) -> Unit) {
    val sess = _session.value ?: return
    viewModelScope.launch {
      _isBusyBuilding.value = true
      _buildProgress.value = 0f
      _buildProgressText.value = "Saving edited PDF..."
      try {
        val tempBuilt = File(sess.sessionDir, "export_lib_${System.currentTimeMillis()}.pdf")
        editorEngine.buildEditedPdf(sess, _pages.value, tempBuilt) { p, label ->
          _buildProgress.value = p
          _buildProgressText.value = label
        }
        val saved = pdfRepository.saveBuiltFileToLibrary(tempBuilt, newName)
        tempBuilt.delete()
        _undoStack.value = emptyList()
        _redoStack.value = emptyList()
        _statusMessage.value = "Saved \"${saved.displayName}\" to Pocket PDF Library"
        notificationManager?.notifyExportComplete(
          fileName = saved.displayName,
          detail = "Edited copy saved to library (${saved.pageCount} pages).",
          pdfId = saved.id,
          filePath = saved.filePath,
        )
        onSaved(saved)
      } catch (e: CancellationException) {
        throw e
      } catch (t: Throwable) {
        val msg = t.localizedMessage ?: "Could not save edited PDF."
        _statusMessage.value = msg
        notificationManager?.notifyProcessingError("Save Edited PDF", msg)
      } finally {
        _isBusyBuilding.value = false
      }
    }
  }

  fun saveToSafUri(destUri: Uri, onSaved: () -> Unit = {}) {
    val sess = _session.value ?: return
    viewModelScope.launch {
      _isBusyBuilding.value = true
      _buildProgress.value = 0f
      _buildProgressText.value = "Exporting PDF..."
      try {
        val tempBuilt = File(sess.sessionDir, "export_saf_${System.currentTimeMillis()}.pdf")
        editorEngine.buildEditedPdf(sess, _pages.value, tempBuilt) { p, label ->
          _buildProgress.value = p
          _buildProgressText.value = label
        }
        editorEngine.copyPdfToUri(tempBuilt, destUri)
        tempBuilt.delete()
        _undoStack.value = emptyList()
        _redoStack.value = emptyList()
        _statusMessage.value = "Saved edited PDF to selected location"
        notificationManager?.notifyExportComplete(
          fileName = sess.displayName.ifBlank { "Edited Document" },
          detail = "Edited PDF exported to device storage.",
          pdfId = sess.managedPdfId,
          destination =
            if (sess.managedPdfId != null) NotificationDestinationType.PDF_VIEWER
            else NotificationDestinationType.FILES,
        )
        onSaved()
      } catch (e: CancellationException) {
        throw e
      } catch (t: Throwable) {
        val msg = t.localizedMessage ?: "Could not write to destination URI."
        _statusMessage.value = msg
        notificationManager?.notifyProcessingError("Export Edited PDF", msg)
      } finally {
        _isBusyBuilding.value = false
      }
    }
  }

  fun overwriteOriginalInLibrary(onSaved: (ManagedPdfEntity) -> Unit) {
    val sess = _session.value ?: return
    val id = sess.managedPdfId ?: return
    viewModelScope.launch {
      _isBusyBuilding.value = true
      _buildProgress.value = 0f
      _buildProgressText.value = "Updating original PDF..."
      try {
        val tempBuilt = File(sess.sessionDir, "export_overwrite_${System.currentTimeMillis()}.pdf")
        editorEngine.buildEditedPdf(sess, _pages.value, tempBuilt) { p, label ->
          _buildProgress.value = p
          _buildProgressText.value = label
        }
        val updated = pdfRepository.overwriteManagedPdfFile(id, tempBuilt)
        tempBuilt.delete()
        editorEngine.clearWorkspaceDraft(sess)
        basePageCache.evictAll()
        spansCache.evictAll()
        analysisCache.evictAll()
        _hasRestoredDraft.value = false
        _undoStack.value = emptyList()
        _redoStack.value = emptyList()
        _statusMessage.value = "Updated \"${updated.displayName}\""
        notificationManager?.notifyExportComplete(
          fileName = updated.displayName,
          detail = "Updated document saved (${updated.pageCount} pages).",
          pdfId = updated.id,
          filePath = updated.filePath,
        )
        onSaved(updated)
      } catch (e: CancellationException) {
        throw e
      } catch (t: Throwable) {
        val msg = t.localizedMessage ?: "Failed to update original PDF."
        _statusMessage.value = msg
        notificationManager?.notifyProcessingError("Update Original PDF", msg)
      } finally {
        _isBusyBuilding.value = false
      }
    }
  }

  override fun onCleared() {
    pageRenderJob?.cancel()
    prefetchJob?.cancel()
    basePageCache.evictAll()
    spansCache.evictAll()
    analysisCache.evictAll()
    clearPreview()
    editorEngine.cleanupSession(_session.value?.sessionDir)
    super.onCleared()
  }

  class Factory(private val app: PocketPdfApplication) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      return EditPdfViewModel(
        application = app,
        pdfRepository = app.pdfRepository,
        editorEngine = PdfEditorEngine(app.applicationContext),
        notificationManager = app.notificationManager,
      ) as T
    }
  }
}
