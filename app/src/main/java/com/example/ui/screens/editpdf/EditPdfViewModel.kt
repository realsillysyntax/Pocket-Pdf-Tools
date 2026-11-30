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
import com.example.data.ManagedPdfEntity
import com.example.pdf.AiFontMatchSuggestion
import com.example.pdf.AiSignatureEngine
import com.example.pdf.DocumentSignatureAnalysis
import com.example.pdf.DoodleStrokeData
import com.example.pdf.EditSessionSource
import com.example.pdf.EditorDocumentSnapshot
import com.example.pdf.EditorFontFamily
import com.example.pdf.EditorPageSpec
import com.example.pdf.EditorTextAlignment
import com.example.pdf.EditorToolMode
import com.example.pdf.PdfEditLayer
import com.example.pdf.PdfEditorEngine
import com.example.pdf.PdfRepository
import com.example.pdf.PdfShapeType
import com.example.pdf.PdfTextSpanElement
import com.example.pdf.TextMarkupType
import com.example.perf.DevicePerformanceTier
import java.io.File
import java.util.UUID
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class EditPdfViewModel(
  application: Application,
  private val pdfRepository: PdfRepository,
  val editorEngine: PdfEditorEngine,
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

  private val _selectedTool = MutableStateFlow(EditorToolMode.SELECT)
  val selectedTool: StateFlow<EditorToolMode> = _selectedTool.asStateFlow()

  private val _selectedLayerId = MutableStateFlow<String?>(null)
  val selectedLayerId: StateFlow<String?> = _selectedLayerId.asStateFlow()

  private val _undoStack = MutableStateFlow<List<EditorDocumentSnapshot>>(emptyList())
  private val _redoStack = MutableStateFlow<List<EditorDocumentSnapshot>>(emptyList())

  val canUndo: StateFlow<Boolean> =
    _undoStack.combine(_pages) { stack, _ -> stack.isNotEmpty() }
      .stateIn(viewModelScope, SharingStarted.Eagerly, false)

  val canRedo: StateFlow<Boolean> =
    _redoStack.combine(_pages) { stack, _ -> stack.isNotEmpty() }
      .stateIn(viewModelScope, SharingStarted.Eagerly, false)

  val hasUnsavedChanges: StateFlow<Boolean> =
    _undoStack.combine(_redoStack) { undo, _ -> undo.isNotEmpty() }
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

  private val _previewPdfFile = MutableStateFlow<File?>(null)
  val previewPdfFile: StateFlow<File?> = _previewPdfFile.asStateFlow()

  private val _previewBitmaps = MutableStateFlow<List<Bitmap>>(emptyList())
  val previewBitmaps: StateFlow<List<Bitmap>> = _previewBitmaps.asStateFlow()

  private var gestureCheckpointSnapshot: EditorDocumentSnapshot? = null
  private var lastLoadedKey: String? = null
  private var pageRenderJob: Job? = null
  private var prefetchJob: Job? = null
  private val basePageCache = LruCache<String, Bitmap>(3)
  private val spansCache = LruCache<String, List<PdfTextSpanElement>>(8)

  fun loadDocument(sourceUriString: String?, managedPdfId: Long?) {
    val key = "${sourceUriString.orEmpty()}|${managedPdfId ?: -1L}"
    if (key == lastLoadedKey && _session.value != null) return
    lastLoadedKey = key

    viewModelScope.launch {
      _isLoading.value = true
      _errorMessage.value = null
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
        initializeFromSession(loaded)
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
      try {
        val unlocked = editorEngine.unlockExistingSession(active, password)
        initializeFromSession(unlocked)
      } catch (e: CancellationException) {
        throw e
      } catch (t: Throwable) {
        _statusMessage.value = t.localizedMessage ?: "Incorrect PDF password."
      } finally {
        _isLoading.value = false
      }
    }
  }

  private suspend fun initializeFromSession(loaded: EditSessionSource) {
    basePageCache.evictAll()
    spansCache.evictAll()
    _session.value = loaded
    _undoStack.value = emptyList()
    _redoStack.value = emptyList()
    _selectedLayerId.value = null
    if (loaded.isEncryptedLocked) {
      _pages.value = emptyList()
      _currentPageBitmap.value = null
      _extractedSpans.value = emptyList()
      return
    }
    val initialPages =
      (0 until loaded.originalPageCount.coerceAtLeast(1)).map { idx ->
        EditorPageSpec(originalPageIndex = idx)
      }
    _pages.value = initialPages
    _currentPageIndex.value = 0
    refreshCurrentPageRender()
  }

  fun selectPage(index: Int) {
    val maxIdx = (_pages.value.size - 1).coerceAtLeast(0)
    val clamped = index.coerceIn(0, maxIdx)
    if (clamped == _currentPageIndex.value) return
    _currentPageIndex.value = clamped
    _selectedLayerId.value = null
    _aiSignatureAnalysis.value = null
    pageRenderJob?.cancel()
    prefetchJob?.cancel()
    pageRenderJob = viewModelScope.launch { refreshCurrentPageRender() }
  }

  fun selectTool(mode: EditorToolMode) {
    _selectedTool.value = mode
    if (mode != EditorToolMode.SELECT) {
      _selectedLayerId.value = null
    }
  }

  fun selectLayer(layerId: String?) {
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

  private suspend fun refreshCurrentPageRender() {
    val sess = _session.value ?: return
    if (sess.isEncryptedLocked) return
    val list = _pages.value
    val idx = _currentPageIndex.value.coerceIn(0, (list.size - 1).coerceAtLeast(0))
    val spec = list.getOrNull(idx) ?: return
    val key = pageCacheKey(spec)

    val cachedBmp = basePageCache.get(key)?.takeIf { !it.isRecycled }
    val bmp =
      cachedBmp
        ?: editorEngine.renderBasePageBitmap(sess.workingPdf, spec, targetWidthPx = 1240)?.also {
          basePageCache.put(key, it)
        }
    _currentPageBitmap.value = bmp

    val cachedSpans = spansCache.get(key)
    val spans =
      cachedSpans
        ?: editorEngine.extractTextSpans(
          sess.workingPdf,
          spec.originalPageIndex,
          spec.rotationDeltaDegrees,
        ).also { spansCache.put(key, it) }
    _extractedSpans.value = spans

    scheduleAdjacentPrefetch(sess, list, idx)
  }

  private fun scheduleAdjacentPrefetch(
    sess: EditSessionSource,
    pages: List<EditorPageSpec>,
    currentIndex: Int,
  ) {
    if (!DevicePerformanceTier.profile(getApplication()).prefetchAdjacentPages) return
    val nextSpec = pages.getOrNull(currentIndex + 1) ?: return
    val nextKey = pageCacheKey(nextSpec)
    if (basePageCache.get(nextKey)?.takeIf { !it.isRecycled } != null) return
    prefetchJob?.cancel()
    prefetchJob =
      viewModelScope.launch {
        val prefetchedBmp = editorEngine.renderBasePageBitmap(sess.workingPdf, nextSpec, targetWidthPx = 1240)
        if (prefetchedBmp != null) {
          basePageCache.put(nextKey, prefetchedBmp)
        }
        if (spansCache.get(nextKey) == null) {
          val spans =
            editorEngine.extractTextSpans(
              sess.workingPdf,
              nextSpec.originalPageIndex,
              nextSpec.rotationDeltaDegrees,
            )
          spansCache.put(nextKey, spans)
        }
      }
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
  }

  fun undo() {
    val stack = _undoStack.value
    if (stack.isEmpty()) return
    val currentSnap = EditorDocumentSnapshot(_pages.value, _currentPageIndex.value)
    val prev = stack.last()
    val prevPage = _pages.value.getOrNull(_currentPageIndex.value)
    val restoredPage = prev.pages.getOrNull(prev.selectedPageIdx)
    _undoStack.value = stack.dropLast(1)
    _redoStack.value = (_redoStack.value + currentSnap).takeLast(50)
    _pages.value = prev.pages
    _currentPageIndex.value = prev.selectedPageIdx.coerceIn(0, (prev.pages.size - 1).coerceAtLeast(0))
    _selectedLayerId.value = null
    if (prevPage?.id != restoredPage?.id || prevPage?.rotationDeltaDegrees != restoredPage?.rotationDeltaDegrees) {
      viewModelScope.launch { refreshCurrentPageRender() }
    }
  }

  fun redo() {
    val stack = _redoStack.value
    if (stack.isEmpty()) return
    val currentSnap = EditorDocumentSnapshot(_pages.value, _currentPageIndex.value)
    val next = stack.last()
    val prevPage = _pages.value.getOrNull(_currentPageIndex.value)
    val restoredPage = next.pages.getOrNull(next.selectedPageIdx)
    _redoStack.value = stack.dropLast(1)
    _undoStack.value = (_undoStack.value + currentSnap).takeLast(50)
    _pages.value = next.pages
    _currentPageIndex.value = next.selectedPageIdx.coerceIn(0, (next.pages.size - 1).coerceAtLeast(0))
    _selectedLayerId.value = null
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

  fun insertImagePageAfterCurrent(uri: Uri) {
    val sess = _session.value ?: return
    viewModelScope.launch {
      try {
        val (file, _) = editorEngine.stageImageToSession(sess.sessionDir, uri)
        val insertIdx = (_currentPageIndex.value + 1).coerceIn(0, _pages.value.size)
        pushSnapshotAndUpdate(newSelectedPage = insertIdx) { list ->
          list.toMutableList().apply {
            add(insertIdx, EditorPageSpec(originalPageIndex = null, insertedImagePath = file.absolutePath))
          }
        }
        refreshCurrentPageRender()
        _statusMessage.value = "Inserted image page at page ${insertIdx + 1}"
      } catch (e: CancellationException) {
        throw e
      } catch (t: Throwable) {
        _statusMessage.value = t.localizedMessage ?: "Failed to insert image page."
      }
    }
  }

  fun insertBlankPageAfterCurrent() {
    val insertIdx = (_currentPageIndex.value + 1).coerceIn(0, _pages.value.size)
    pushSnapshotAndUpdate(newSelectedPage = insertIdx) { list ->
      list.toMutableList().apply {
        add(insertIdx, EditorPageSpec(originalPageIndex = null))
      }
    }
    viewModelScope.launch { refreshCurrentPageRender() }
    _statusMessage.value = "Inserted blank page at page ${insertIdx + 1}"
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
    val bmp = _currentPageBitmap.value ?: return
    viewModelScope.launch {
      _isAnalyzingSignature.value = true
      try {
        _aiSignatureAnalysis.value = AiSignatureEngine.analyzeDocumentPageWithAi(bmp)
      } catch (e: CancellationException) {
        throw e
      } catch (t: Throwable) {
        _statusMessage.value = t.localizedMessage ?: "AI page analysis could not complete."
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
          ),
          selectAfter = true,
        )
        _statusMessage.value = "Signature added — drag to reposition or resize"
      } catch (e: CancellationException) {
        throw e
      } catch (t: Throwable) {
        _statusMessage.value = t.localizedMessage ?: "Could not add signature layer."
      }
    }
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
        onSaved(saved)
      } catch (e: CancellationException) {
        throw e
      } catch (t: Throwable) {
        _statusMessage.value = t.localizedMessage ?: "Could not save edited PDF."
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
        onSaved()
      } catch (e: CancellationException) {
        throw e
      } catch (t: Throwable) {
        _statusMessage.value = t.localizedMessage ?: "Could not write to destination URI."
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
        _undoStack.value = emptyList()
        _redoStack.value = emptyList()
        _statusMessage.value = "Updated \"${updated.displayName}\""
        onSaved(updated)
      } catch (e: CancellationException) {
        throw e
      } catch (t: Throwable) {
        _statusMessage.value = t.localizedMessage ?: "Failed to update original PDF."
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
      ) as T
    }
  }
}
