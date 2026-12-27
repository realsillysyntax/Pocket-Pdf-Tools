package com.example.ui.screens.bookmaker

import android.content.Context
import android.graphics.Bitmap
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.PocketPdfApplication
import com.example.ads.CreditFeature
import com.example.ads.CreditReservationResult
import com.example.ads.DailyAllowanceManager
import com.example.bookmaker.BookBlock
import com.example.bookmaker.BookBlockType
import com.example.bookmaker.BookChapter
import com.example.bookmaker.BookCoverConfig
import com.example.bookmaker.BookCreationMode
import com.example.bookmaker.BookDraftRepository
import com.example.bookmaker.BookExportMode
import com.example.bookmaker.BookExportReport
import com.example.bookmaker.BookLayoutConfig
import com.example.bookmaker.BookOcrAndAiEngine
import com.example.bookmaker.BookPdfExporter
import com.example.bookmaker.BookProject
import com.example.bookmaker.BookScanProcessor
import com.example.bookmaker.BookScannedPage
import com.example.bookmaker.BookThemeCatalog
import com.example.bookmaker.BookThemeSpec
import com.example.bookmaker.CropRectNorm
import com.example.bookmaker.FontImportOutcome
import com.example.bookmaker.ImportedFontEntry
import com.example.bookmaker.ScanOcrStatus
import com.example.bookmaker.ThemeImportOutcome
import com.example.data.ManagedPdfEntity
import com.example.notifications.NotificationDestinationType
import com.example.notifications.SmartNotificationManager
import com.example.pdf.CompressionQuality
import com.example.pdf.ImageFilterPreset
import com.example.pdf.OcrLanguage
import com.example.pdf.OcrMode
import com.example.pdf.PdfEngine
import com.example.pdf.PdfRepository
import com.example.pdf.PhotoOcrEngine
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class BookMakerStage {
  HUB,
  WRITER,
  SCANNER,
  OCR_REVIEW,
  DESIGN_PREVIEW,
}

data class BookHubUiState(
  val projects: List<BookProject> = emptyList(),
  val recoveryProject: BookProject? = null,
  val importedThemes: List<BookThemeSpec> = emptyList(),
  val importedFonts: List<ImportedFontEntry> = emptyList(),
  val isLoading: Boolean = true,
)

data class BookOcrProgressState(
  val isRunning: Boolean = false,
  val currentPage: Int = 0,
  val totalPages: Int = 0,
  val statusMessage: String = "",
)

data class BookExportUiState(
  val isExporting: Boolean = false,
  val progressText: String = "",
  val lastReport: BookExportReport? = null,
  val savedPdfEntity: ManagedPdfEntity? = null,
)

class BookMakerViewModel(
  private val appContext: Context,
  private val draftRepo: BookDraftRepository,
  private val pdfRepository: PdfRepository,
  private val pdfEngine: PdfEngine,
  private val notificationManager: SmartNotificationManager? = null,
) : ViewModel() {

  private val _stage = MutableStateFlow(BookMakerStage.HUB)
  val stage: StateFlow<BookMakerStage> = _stage.asStateFlow()

  private val _hubState = MutableStateFlow(BookHubUiState())
  val hubState: StateFlow<BookHubUiState> = _hubState.asStateFlow()

  private val _activeProject = MutableStateFlow<BookProject?>(null)
  val activeProject: StateFlow<BookProject?> = _activeProject.asStateFlow()

  private val _ocrProgress = MutableStateFlow(BookOcrProgressState())
  val ocrProgress: StateFlow<BookOcrProgressState> = _ocrProgress.asStateFlow()

  private val _exportState = MutableStateFlow(BookExportUiState())
  val exportState: StateFlow<BookExportUiState> = _exportState.asStateFlow()

  private val _statusBanner = MutableStateFlow<String?>(null)
  val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

  private val _themePreviewCandidate = MutableStateFlow<ThemeImportOutcome?>(null)
  val themePreviewCandidate: StateFlow<ThemeImportOutcome?> = _themePreviewCandidate.asStateFlow()

  private val _fontPreviewCandidate = MutableStateFlow<FontImportOutcome?>(null)
  val fontPreviewCandidate: StateFlow<FontImportOutcome?> = _fontPreviewCandidate.asStateFlow()

  private val _onlineOcrConsentGranted = MutableStateFlow(false)
  val onlineOcrConsentGranted: StateFlow<Boolean> = _onlineOcrConsentGranted.asStateFlow()

  private val _autoSaveLabel = MutableStateFlow("Saved")
  val autoSaveLabel: StateFlow<String> = _autoSaveLabel.asStateFlow()

  private val undoStack = ArrayDeque<List<BookChapter>>()
  private val redoStack = ArrayDeque<List<BookChapter>>()
  private val _canUndo = MutableStateFlow(false)
  val canUndo: StateFlow<Boolean> = _canUndo.asStateFlow()
  private val _canRedo = MutableStateFlow(false)
  val canRedo: StateFlow<Boolean> = _canRedo.asStateFlow()

  private var autoSaveJob: Job? = null

  init {
    refreshHub()
  }

  fun refreshHub() {
    viewModelScope.launch {
      val projects = draftRepo.listProjects()
      val recoveryId = draftRepo.getRecoveryProjectId()
      val recovery = recoveryId?.let { id -> projects.firstOrNull { it.id == id } }
      val themes = draftRepo.listImportedThemes()
      val fonts = draftRepo.listImportedFonts()
      _hubState.value =
        BookHubUiState(
          projects = projects,
          recoveryProject = recovery,
          importedThemes = themes,
          importedFonts = fonts,
          isLoading = false,
        )
    }
  }

  fun navigateToStage(next: BookMakerStage) {
    _activeProject.value?.let { current ->
      val updated = current.copy(lastStepRoute = next.name)
      _activeProject.value = updated
      viewModelScope.launch { draftRepo.saveProject(updated) }
    }
    _stage.value = next
  }

  fun startWriteBook(title: String = "Untitled Book") {
    viewModelScope.launch {
      val project = draftRepo.createNewProject(BookCreationMode.WRITE, title)
      draftRepo.setRecoveryProjectId(project.id)
      clearUndoRedo()
      _activeProject.value = project
      _stage.value = BookMakerStage.WRITER
      refreshHub()
    }
  }

  fun startScanBook(title: String = "Scanned Book") {
    viewModelScope.launch {
      val project = draftRepo.createNewProject(BookCreationMode.SCAN, title)
      draftRepo.setRecoveryProjectId(project.id)
      clearUndoRedo()
      _activeProject.value = project
      _stage.value = BookMakerStage.SCANNER
      refreshHub()
    }
  }

  fun openExistingProject(project: BookProject) {
    viewModelScope.launch {
      val fresh = draftRepo.loadProject(project.id) ?: project
      draftRepo.setRecoveryProjectId(fresh.id)
      clearUndoRedo()
      _activeProject.value = fresh
      _stage.value =
        when (fresh.lastStepRoute) {
          BookMakerStage.WRITER.name -> BookMakerStage.WRITER
          BookMakerStage.SCANNER.name -> BookMakerStage.SCANNER
          BookMakerStage.OCR_REVIEW.name -> BookMakerStage.OCR_REVIEW
          BookMakerStage.DESIGN_PREVIEW.name ->
            if (fresh.mode == BookCreationMode.SCAN && !fresh.allScannedPagesReviewed) {
              BookMakerStage.OCR_REVIEW
            } else {
              BookMakerStage.DESIGN_PREVIEW
            }
          else -> if (fresh.mode == BookCreationMode.WRITE) BookMakerStage.WRITER else BookMakerStage.SCANNER
        }
    }
  }

  fun returnToHub() {
    flushSaveNow()
    _stage.value = BookMakerStage.HUB
    refreshHub()
  }

  fun duplicateProject(projectId: String) {
    viewModelScope.launch {
      val dup = draftRepo.duplicateProject(projectId)
      if (dup != null) {
        _statusBanner.value = "Duplicated \"${dup.title}\""
        refreshHub()
      }
    }
  }

  fun renameProject(projectId: String, newTitle: String) {
    viewModelScope.launch {
      val renamed = draftRepo.renameProject(projectId, newTitle)
      if (renamed != null) {
        if (_activeProject.value?.id == renamed.id) {
          _activeProject.value = renamed
        }
        refreshHub()
      }
    }
  }

  fun deleteProject(projectId: String) {
    viewModelScope.launch {
      draftRepo.deleteProject(projectId)
      if (_activeProject.value?.id == projectId) {
        _activeProject.value = null
        _stage.value = BookMakerStage.HUB
      }
      refreshHub()
    }
  }

  fun flushSaveNow() {
    autoSaveJob?.cancel()
    val current = _activeProject.value ?: return
    viewModelScope.launch {
      val saved = draftRepo.saveProject(current)
      _activeProject.value = saved
      _autoSaveLabel.value = "Saved"
      refreshHub()
    }
  }

  fun clearBanner() {
    _statusBanner.value = null
  }

  fun clearExportReport() {
    _exportState.update { it.copy(lastReport = null, savedPdfEntity = null) }
  }

  private fun mutateProject(recordChapterUndo: Boolean = false, transform: (BookProject) -> BookProject) {
    val current = _activeProject.value ?: return
    if (recordChapterUndo) {
      undoStack.addLast(current.chapters)
      if (undoStack.size > 30) undoStack.removeFirst()
      redoStack.clear()
      syncUndoFlags()
    }
    val next = transform(current)
    _activeProject.value = next
    scheduleAutoSave()
  }

  private fun scheduleAutoSave() {
    _autoSaveLabel.value = "Saving..."
    autoSaveJob?.cancel()
    autoSaveJob =
      viewModelScope.launch {
        delay(450)
        val p = _activeProject.value ?: return@launch
        draftRepo.saveProject(p)
        _autoSaveLabel.value = "Saved"
      }
  }

  private fun clearUndoRedo() {
    undoStack.clear()
    redoStack.clear()
    syncUndoFlags()
  }

  private fun syncUndoFlags() {
    _canUndo.value = undoStack.isNotEmpty()
    _canRedo.value = redoStack.isNotEmpty()
  }

  fun undoChapters() {
    val current = _activeProject.value ?: return
    val prev = undoStack.removeLastOrNull() ?: return
    redoStack.addLast(current.chapters)
    syncUndoFlags()
    _activeProject.value = current.copy(chapters = prev)
    scheduleAutoSave()
  }

  fun redoChapters() {
    val current = _activeProject.value ?: return
    val next = redoStack.removeLastOrNull() ?: return
    undoStack.addLast(current.chapters)
    syncUndoFlags()
    _activeProject.value = current.copy(chapters = next)
    scheduleAutoSave()
  }

  // -------------------- BOOK METADATA & CHAPTERS --------------------

  fun updateMetadata(title: String? = null, subtitle: String? = null, author: String? = null) {
    mutateProject { p ->
      p.copy(
        title = title ?: p.title,
        subtitle = subtitle ?: p.subtitle,
        author = author ?: p.author,
      )
    }
  }

  fun addChapter(title: String = "") {
    mutateProject(recordChapterUndo = true) { p ->
      val nextIdx = p.chapters.size + 1
      val ch =
        BookChapter(
          title = title.ifBlank { "Chapter $nextIdx" },
          blocks = listOf(BookBlock(type = BookBlockType.PARAGRAPH, text = "")),
        )
      p.copy(chapters = p.chapters + ch)
    }
  }

  fun renameChapter(chapterId: String, newTitle: String) {
    mutateProject(recordChapterUndo = true) { p ->
      p.copy(chapters = p.chapters.map { if (it.id == chapterId) it.copy(title = newTitle) else it })
    }
  }

  fun toggleChapterPageBreak(chapterId: String) {
    mutateProject(recordChapterUndo = true) { p ->
      p.copy(chapters = p.chapters.map { if (it.id == chapterId) it.copy(startOnNewPage = !it.startOnNewPage) else it })
    }
  }

  fun duplicateChapter(chapterId: String) {
    mutateProject(recordChapterUndo = true) { p ->
      val idx = p.chapters.indexOfFirst { it.id == chapterId }
      if (idx == -1) return@mutateProject p
      val orig = p.chapters[idx]
      val copy =
        orig.copy(
          id = UUID.randomUUID().toString(),
          title = "${orig.title} (Copy)",
          blocks = orig.blocks.map { it.copy(id = UUID.randomUUID().toString()) },
        )
      val list = p.chapters.toMutableList().apply { add(idx + 1, copy) }
      p.copy(chapters = list)
    }
  }

  fun deleteChapter(chapterId: String) {
    mutateProject(recordChapterUndo = true) { p ->
      if (p.chapters.size <= 1) {
        _statusBanner.value = "A book needs at least one chapter."
        return@mutateProject p
      }
      p.copy(chapters = p.chapters.filterNot { it.id == chapterId })
    }
  }

  fun moveChapter(chapterId: String, delta: Int) {
    mutateProject(recordChapterUndo = true) { p ->
      val idx = p.chapters.indexOfFirst { it.id == chapterId }
      val target = idx + delta
      if (idx == -1 || target !in p.chapters.indices) return@mutateProject p
      val list = p.chapters.toMutableList()
      val item = list.removeAt(idx)
      list.add(target, item)
      p.copy(chapters = list)
    }
  }

  fun addBlock(chapterId: String, type: BookBlockType) {
    mutateProject(recordChapterUndo = true) { p ->
      val defaultSize =
        when (type) {
          BookBlockType.HEADING_1 -> 20f
          BookBlockType.HEADING_2 -> 16.5f
          BookBlockType.HEADING_3 -> 14.5f
          BookBlockType.FOOTNOTE -> 10.5f
          else -> p.layoutConfig.bodyFontSizeSp
        }
      val block =
        BookBlock(
          type = type,
          fontSizeSp = defaultSize,
          isBold = type in setOf(BookBlockType.HEADING_1, BookBlockType.HEADING_2, BookBlockType.HEADING_3),
          isItalic = type == BookBlockType.QUOTATION,
        )
      p.copy(
        chapters =
          p.chapters.map { ch ->
            if (ch.id == chapterId) ch.copy(blocks = ch.blocks + block) else ch
          }
      )
    }
  }

  fun updateBlock(chapterId: String, block: BookBlock, recordUndo: Boolean = false) {
    mutateProject(recordChapterUndo = recordUndo) { p ->
      p.copy(
        chapters =
          p.chapters.map { ch ->
            if (ch.id == chapterId) {
              ch.copy(blocks = ch.blocks.map { if (it.id == block.id) block else it })
            } else {
              ch
            }
          }
      )
    }
  }

  fun deleteBlock(chapterId: String, blockId: String) {
    mutateProject(recordChapterUndo = true) { p ->
      p.copy(
        chapters =
          p.chapters.map { ch ->
            if (ch.id == chapterId) {
              val remaining = ch.blocks.filterNot { it.id == blockId }
              ch.copy(blocks = remaining.ifEmpty { listOf(BookBlock()) })
            } else {
              ch
            }
          }
      )
    }
  }

  fun moveBlock(chapterId: String, blockId: String, delta: Int) {
    mutateProject(recordChapterUndo = true) { p ->
      p.copy(
        chapters =
          p.chapters.map { ch ->
            if (ch.id == chapterId) {
              val idx = ch.blocks.indexOfFirst { it.id == blockId }
              val target = idx + delta
              if (idx != -1 && target in ch.blocks.indices) {
                val list = ch.blocks.toMutableList()
                val item = list.removeAt(idx)
                list.add(target, item)
                ch.copy(blocks = list)
              } else ch
            } else ch
          }
      )
    }
  }

  fun addImageBlockFromUri(chapterId: String, uri: Uri, caption: String = "") {
    val project = _activeProject.value ?: return
    viewModelScope.launch {
      try {
        val localFile = draftRepo.copyUriImageToProject(project.id, uri, filePrefix = "chapter_img")
        val block =
          BookBlock(
            type = BookBlockType.IMAGE,
            imagePath = localFile.absolutePath,
            caption = caption,
          )
        mutateProject(recordChapterUndo = true) { p ->
          p.copy(
            chapters =
              p.chapters.map { ch ->
                if (ch.id == chapterId) ch.copy(blocks = ch.blocks + block) else ch
              }
          )
        }
      } catch (t: Throwable) {
        _statusBanner.value = t.message ?: "Failed to attach image."
      }
    }
  }

  // -------------------- SCAN BOOK WORKFLOW --------------------

  fun addScanPagesFromUris(uris: List<Uri>) {
    val project = _activeProject.value ?: return
    if (uris.isEmpty()) return
    viewModelScope.launch {
      try {
        val origDir = draftRepo.projectOriginalsDir(project.id)
        val procDir = draftRepo.projectProcessedDir(project.id)
        val added = mutableListOf<BookScannedPage>()
        val startIndex = project.scannedPages.size

        uris.forEachIndexed { idx, uri ->
          val copied =
            draftRepo.copyUriImageToProject(
              projectId = project.id,
              uri = uri,
              targetFolder = origDir,
              filePrefix = "scan_${startIndex + idx + 1}",
            )
          val initialPage =
            createScannedPageWithAnalysis(
              copiedFile = copied,
              orderIndex = startIndex + idx,
              processedDir = procDir,
            )
          added += initialPage
        }

        mutateProject { p ->
          val merged = (p.scannedPages + added).mapIndexed { i, pg -> pg.copy(orderIndex = i) }
          p.copy(scannedPages = merged)
        }
      } catch (t: Throwable) {
        _statusBanner.value = t.message ?: "Could not import scanned page(s)."
      }
    }
  }

  fun addCapturedScanFile(file: File) {
    val project = _activeProject.value ?: return
    viewModelScope.launch {
      try {
        val origDir = draftRepo.projectOriginalsDir(project.id)
        val procDir = draftRepo.projectProcessedDir(project.id)
        val uri = Uri.fromFile(file)
        val copied =
          draftRepo.copyUriImageToProject(
            projectId = project.id,
            uri = uri,
            targetFolder = origDir,
            filePrefix = "cam_${project.scannedPages.size + 1}",
          )
        val page = createScannedPageWithAnalysis(copied, project.scannedPages.size, procDir)
        mutateProject { p ->
          val merged = (p.scannedPages + page).mapIndexed { i, pg -> pg.copy(orderIndex = i) }
          p.copy(scannedPages = merged)
        }
      } catch (t: Throwable) {
        _statusBanner.value = t.message ?: "Could not add camera photo."
      }
    }
  }

  fun replaceScanPageWithUri(pageId: String, uri: Uri) {
    val project = _activeProject.value ?: return
    viewModelScope.launch {
      try {
        val origDir = draftRepo.projectOriginalsDir(project.id)
        val procDir = draftRepo.projectProcessedDir(project.id)
        val copied = draftRepo.copyUriImageToProject(project.id, uri, origDir, filePrefix = "retake")
        val existingIdx = project.scannedPages.indexOfFirst { it.id == pageId }.coerceAtLeast(0)
        val fresh = createScannedPageWithAnalysis(copied, existingIdx, procDir).copy(id = pageId)
        mutateProject { p ->
          p.copy(scannedPages = p.scannedPages.map { if (it.id == pageId) fresh else it })
        }
        _statusBanner.value = "Page ${existingIdx + 1} replaced."
      } catch (t: Throwable) {
        _statusBanner.value = t.message ?: "Could not replace scanned page."
      }
    }
  }

  private suspend fun createScannedPageWithAnalysis(
    copiedFile: File,
    orderIndex: Int,
    processedDir: File,
  ): BookScannedPage =
    withContext(Dispatchers.IO) {
      val baseBmp = android.graphics.BitmapFactory.decodeFile(copiedFile.absolutePath)
      val bounds = if (baseBmp != null) BookScanProcessor.detectDocumentBounds(baseBmp) else CropRectNorm()
      if (baseBmp != null && !baseBmp.isRecycled) baseBmp.recycle()

      val seed =
        BookScannedPage(
          orderIndex = orderIndex,
          originalImagePath = copiedFile.absolutePath,
          cropRect = bounds,
        )
      val (procFile, quality) = BookScanProcessor.processAndSavePagePreview(seed, processedDir, 1280)
      seed.copy(
        processedImagePath = procFile.absolutePath,
        qualityReport = quality,
      )
    }

  fun updateScanPreprocess(
    pageId: String,
    filter: ImageFilterPreset? = null,
    rotationDelta: Int? = null,
    brightness: Float? = null,
    contrast: Float? = null,
    sharpness: Float? = null,
    denoise: Float? = null,
    shadowCleanup: Boolean? = null,
    cropRect: CropRectNorm? = null,
  ) {
    val project = _activeProject.value ?: return
    val current = project.scannedPages.firstOrNull { it.id == pageId } ?: return
    val updated =
      current.copy(
        filterPresetName = filter?.name ?: current.filterPresetName,
        rotationDegrees =
          if (rotationDelta != null) ((current.rotationDegrees + rotationDelta) % 360 + 360) % 360
          else current.rotationDegrees,
        brightness = brightness ?: current.brightness,
        contrast = contrast ?: current.contrast,
        sharpness = sharpness ?: current.sharpness,
        denoiseStrength = denoise ?: current.denoiseStrength,
        shadowCleanup = shadowCleanup ?: current.shadowCleanup,
        cropRect = cropRect ?: current.cropRect,
      )
    mutateProject { p ->
      p.copy(scannedPages = p.scannedPages.map { if (it.id == pageId) updated else it })
    }
    viewModelScope.launch {
      runCatching {
        val procDir = draftRepo.projectProcessedDir(project.id)
        val (procFile, quality) = BookScanProcessor.processAndSavePagePreview(updated, procDir, 1280)
        mutateProject { p ->
          p.copy(
            scannedPages =
              p.scannedPages.map {
                if (it.id == pageId) {
                  it.copy(processedImagePath = procFile.absolutePath, qualityReport = quality)
                } else it
              }
          )
        }
      }
    }
  }

  fun removeScanPage(pageId: String) {
    mutateProject { p ->
      val next = p.scannedPages.filterNot { it.id == pageId }.mapIndexed { i, pg -> pg.copy(orderIndex = i) }
      p.copy(scannedPages = next)
    }
  }

  fun moveScanPage(pageId: String, delta: Int) {
    mutateProject { p ->
      val idx = p.scannedPages.indexOfFirst { it.id == pageId }
      val target = idx + delta
      if (idx == -1 || target !in p.scannedPages.indices) return@mutateProject p
      val list = p.scannedPages.toMutableList()
      val item = list.removeAt(idx)
      list.add(target, item)
      p.copy(scannedPages = list.mapIndexed { i, pg -> pg.copy(orderIndex = i) })
    }
  }

  fun setLanguageCode(code: String) {
    mutateProject { p -> p.copy(languageCode = code) }
  }

  fun grantOnlineOcrConsent() {
    _onlineOcrConsentGranted.value = true
  }

  fun isOnlineNow(): Boolean {
    val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
    val net = cm.activeNetwork ?: return false
    val caps = cm.getNetworkCapabilities(net) ?: return false
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
      caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
  }

  fun runOcrBatch(
    language: OcrLanguage,
    mode: OcrMode,
    onlyFailedOrPending: Boolean = true,
  ) {
    if (_ocrProgress.value.isRunning) return
    val project = _activeProject.value ?: return
    val targets =
      project.scannedPages.sortedBy { it.orderIndex }.filter { pg ->
        if (onlyFailedOrPending) pg.ocrStatus != ScanOcrStatus.COMPLETED else true
      }
    if (targets.isEmpty()) {
      _stage.value = BookMakerStage.OCR_REVIEW
      return
    }
    val requiresOnline = BookOcrAndAiEngine.requiresOnlineMode(language, mode)
    if (requiresOnline) {
      if (!_onlineOcrConsentGranted.value) {
        _statusBanner.value = "Please confirm online OCR consent before uploading page images."
        return
      }
      if (!isOnlineNow()) {
        _statusBanner.value = "Internet required for ${language.name} OCR & AI layout detection."
        return
      }
    }

    viewModelScope.launch {
      _ocrProgress.value = BookOcrProgressState(true, 0, targets.size, "Preparing scanned pages...")
      val allowanceManager = if (requiresOnline) DailyAllowanceManager(appContext) else null
      val operationId = if (requiresOnline) "bm_ocr_${UUID.randomUUID()}" else null
      var creditReserved = false
      var successCount = 0
      var failCount = 0

      try {
        if (requiresOnline && allowanceManager != null && operationId != null) {
          when (
            val reservation =
              allowanceManager.reserveForFeature(CreditFeature.BATCH_OCR, operationId)
          ) {
            is CreditReservationResult.InsufficientCredits -> {
              _ocrProgress.value = BookOcrProgressState(isRunning = false)
              _statusBanner.value =
                "Not enough credits (${reservation.availableCredits} available, ${reservation.requiredCredits} required). Open Rewards Center to earn free credits."
              return@launch
            }
            is CreditReservationResult.DuplicatePrevented -> {
              _ocrProgress.value = BookOcrProgressState(isRunning = false)
              return@launch
            }
            is CreditReservationResult.Reserved -> {
              creditReserved = true
            }
          }
        }

        targets.forEachIndexed { idx, pg ->
          _ocrProgress.value =
            BookOcrProgressState(
              isRunning = true,
              currentPage = idx + 1,
              totalPages = targets.size,
              statusMessage = "Analyzing page ${pg.orderIndex + 1} (${idx + 1}/${targets.size})...",
            )
          val outcome =
            BookOcrAndAiEngine.processSinglePage(
              page = pg,
              language = language,
              mode = mode,
              isOnline = isOnlineNow(),
              onlineConsentGranted = _onlineOcrConsentGranted.value,
            )
          if (outcome.success) successCount++ else failCount++
          mutateProject { p ->
            p.copy(
              scannedPages = p.scannedPages.map { cur -> if (cur.id == pg.id) outcome.updatedPage else cur }
            )
          }
        }

        if (creditReserved && operationId != null && successCount == 0) {
          withContext(NonCancellable + Dispatchers.IO) {
            runCatching { allowanceManager?.refundForFeature(CreditFeature.BATCH_OCR, operationId) }
          }
          creditReserved = false
        }

        _ocrProgress.value = BookOcrProgressState(isRunning = false)
        flushSaveNow()
        if (successCount > 0) {
          notificationManager?.notifyOcrComplete(
            title = "Book OCR Complete",
            summary = "Extracted text from $successCount scanned page(s) in \"${project.title}\".",
            destination = NotificationDestinationType.TOOLS,
            dedupSuffix = "book_${project.id}_${successCount}",
          )
        }
        _statusBanner.value =
          if (failCount == 0) {
            "OCR finished for $successCount page(s). Please review extracted text carefully."
          } else if (successCount == 0 && requiresOnline) {
            "Online OCR failed on $failCount page(s). Credits refunded to your wallet."
          } else {
            "$successCount succeeded, $failCount failed. Retry failed pages or edit manually in Review Studio."
          }
        navigateToStage(BookMakerStage.OCR_REVIEW)
      } catch (t: Throwable) {
        if (creditReserved && operationId != null) {
          withContext(NonCancellable + Dispatchers.IO) {
            runCatching { allowanceManager?.refundForFeature(CreditFeature.BATCH_OCR, operationId) }
          }
        }
        _ocrProgress.value = BookOcrProgressState(isRunning = false)
        _statusBanner.value =
          if (creditReserved) {
            "${t.message ?: "Book OCR failed."} Credits refunded to your wallet."
          } else {
            t.message ?: "Book OCR failed."
          }
      }
    }
  }

  fun retrySinglePageOcr(pageId: String, language: OcrLanguage, mode: OcrMode) {
    if (_ocrProgress.value.isRunning) return
    val project = _activeProject.value ?: return
    val target = project.scannedPages.firstOrNull { it.id == pageId } ?: return
    val requiresOnline = BookOcrAndAiEngine.requiresOnlineMode(language, mode)
    if (requiresOnline) {
      if (!_onlineOcrConsentGranted.value) {
        _statusBanner.value = "Please confirm online OCR consent before uploading page images."
        return
      }
      if (!isOnlineNow()) {
        _statusBanner.value = "Internet required for ${language.name} OCR & AI layout detection."
        return
      }
    }

    viewModelScope.launch {
      _ocrProgress.value = BookOcrProgressState(true, 1, 1, "Retrying page ${target.orderIndex + 1}...")
      val allowanceManager = if (requiresOnline) DailyAllowanceManager(appContext) else null
      val operationId = if (requiresOnline) "bm_retry_${UUID.randomUUID()}" else null
      var creditReserved = false

      try {
        if (requiresOnline && allowanceManager != null && operationId != null) {
          when (
            val reservation =
              allowanceManager.reserveForFeature(CreditFeature.ONLINE_OCR, operationId)
          ) {
            is CreditReservationResult.InsufficientCredits -> {
              _ocrProgress.value = BookOcrProgressState()
              _statusBanner.value =
                "Not enough credits (${reservation.availableCredits} available, ${reservation.requiredCredits} required). Open Rewards Center to earn free credits."
              return@launch
            }
            is CreditReservationResult.DuplicatePrevented -> {
              _ocrProgress.value = BookOcrProgressState()
              return@launch
            }
            is CreditReservationResult.Reserved -> {
              creditReserved = true
            }
          }
        }

        val outcome =
          BookOcrAndAiEngine.processSinglePage(
            page = target,
            language = language,
            mode = mode,
            isOnline = isOnlineNow(),
            onlineConsentGranted = _onlineOcrConsentGranted.value,
          )
        mutateProject { p ->
          p.copy(scannedPages = p.scannedPages.map { if (it.id == pageId) outcome.updatedPage else it })
        }
        if (creditReserved && !outcome.success && operationId != null) {
          withContext(NonCancellable + Dispatchers.IO) {
            runCatching { allowanceManager?.refundForFeature(CreditFeature.ONLINE_OCR, operationId) }
          }
          _statusBanner.value =
            (outcome.updatedPage.errorMessage ?: "Page OCR failed.") + " Credits refunded to your wallet."
        }
        _ocrProgress.value = BookOcrProgressState()
        flushSaveNow()
      } catch (t: Throwable) {
        if (creditReserved && operationId != null) {
          withContext(NonCancellable + Dispatchers.IO) {
            runCatching { allowanceManager?.refundForFeature(CreditFeature.ONLINE_OCR, operationId) }
          }
        }
        _ocrProgress.value = BookOcrProgressState()
        _statusBanner.value =
          if (creditReserved) {
            "${t.message ?: "Page OCR failed."} Credits refunded to your wallet."
          } else {
            t.message ?: "Page OCR failed."
          }
      }
    }
  }

  fun updateReviewedPageText(pageId: String, newText: String) {
    mutateProject { p ->
      p.copy(
        scannedPages =
          p.scannedPages.map { pg ->
            if (pg.id == pageId) pg.copy(ocrText = newText) else pg
          }
      )
    }
  }

  fun setPageReviewed(pageId: String, reviewed: Boolean) {
    mutateProject { p ->
      p.copy(
        scannedPages =
          p.scannedPages.map { pg ->
            if (pg.id == pageId) pg.copy(isReviewed = reviewed) else pg
          }
      )
    }
  }

  fun markAllCompletedPagesReviewed() {
    mutateProject { p ->
      p.copy(
        scannedPages =
          p.scannedPages.map { pg ->
            if (pg.ocrStatus == ScanOcrStatus.COMPLETED || pg.ocrText.isNotBlank()) pg.copy(isReviewed = true)
            else pg
          }
      )
    }
  }

  /**
   * Mandatory Gate: Only unlocks Book Design Studio when all scanned pages are marked reviewed.
   */
  fun proceedFromReviewToDesign(): Boolean {
    val project = _activeProject.value ?: return false
    if (!project.allScannedPagesReviewed) {
      _statusBanner.value = "Please review and confirm all scanned pages (${project.reviewedPageCount}/${project.scannedPages.size}) before designing your book."
      return false
    }
    val convertedChapters = BookOcrAndAiEngine.convertReviewedPagesToChapters(project.scannedPages, project.title)
    mutateProject(recordChapterUndo = true) { p ->
      p.copy(
        chapters = convertedChapters,
        ocrReviewConfirmed = true,
      )
    }
    flushSaveNow()
    navigateToStage(BookMakerStage.DESIGN_PREVIEW)
    return true
  }

  // -------------------- DESIGN, THEMES, COVER & CUSTOM FONTS --------------------

  fun applyTheme(theme: BookThemeSpec) {
    mutateProject { p ->
      val headFont =
        when (theme.headingFontStyle) {
          "SANS" -> "builtin_sans"
          "TYPEWRITER" -> "builtin_mono"
          else -> "builtin_serif"
        }
      val bodyFont =
        when (theme.bodyFontStyle) {
          "SANS" -> "builtin_sans"
          "TYPEWRITER" -> "builtin_mono"
          else -> "builtin_serif"
        }
      p.copy(
        selectedThemeId = theme.id,
        layoutConfig =
          p.layoutConfig.copy(
            interiorBackgroundHex = theme.backgroundHex,
            interiorBackgroundPattern = theme.pattern,
            headingFontId = headFont,
            bodyFontId = bodyFont,
          ),
        coverConfig =
          p.coverConfig.copy(
            backgroundHex = theme.headingHex,
            accentHex = theme.accentHex,
            titleColorHex = "#FFFFFF",
            subtitleColorHex = "#F3F4F6",
          ),
      )
    }
  }

  fun updateCoverConfig(transform: (BookCoverConfig) -> BookCoverConfig) {
    mutateProject { p -> p.copy(coverConfig = transform(p.coverConfig)) }
  }

  fun updateLayoutConfig(transform: (BookLayoutConfig) -> BookLayoutConfig) {
    mutateProject { p -> p.copy(layoutConfig = transform(p.layoutConfig)) }
  }

  fun setCoverImageFromUri(uri: Uri, asBackground: Boolean) {
    val project = _activeProject.value ?: return
    viewModelScope.launch {
      try {
        val file = draftRepo.copyUriImageToProject(project.id, uri, filePrefix = if (asBackground) "cover_bg" else "cover_art")
        updateCoverConfig { c ->
          if (asBackground) c.copy(coverBackgroundImagePath = file.absolutePath)
          else c.copy(coverImagePath = file.absolutePath)
        }
      } catch (t: Throwable) {
        _statusBanner.value = t.message ?: "Could not load cover image."
      }
    }
  }

  fun setInteriorBackgroundImageFromUri(uri: Uri) {
    val project = _activeProject.value ?: return
    viewModelScope.launch {
      try {
        val file = draftRepo.copyUriImageToProject(project.id, uri, filePrefix = "page_bg")
        updateLayoutConfig { l ->
          l.copy(
            interiorBackgroundImagePath = file.absolutePath,
            interiorBackgroundPattern = com.example.bookmaker.BookBackgroundPattern.CUSTOM_IMAGE,
          )
        }
      } catch (t: Throwable) {
        _statusBanner.value = t.message ?: "Could not load background image."
      }
    }
  }

  fun previewThemeJsonUri(uri: Uri) {
    viewModelScope.launch {
      _themePreviewCandidate.value = draftRepo.importThemeFromUri(uri)
    }
  }

  fun confirmSaveCandidateTheme(applyToCurrentBook: Boolean = true) {
    val outcome = _themePreviewCandidate.value
    if (outcome is ThemeImportOutcome.Valid) {
      viewModelScope.launch {
        draftRepo.saveImportedTheme(outcome.spec)
        if (applyToCurrentBook && _activeProject.value != null) {
          applyTheme(outcome.spec)
        }
        _themePreviewCandidate.value = null
        _statusBanner.value = "Imported theme \"${outcome.spec.name}\"."
        refreshHub()
      }
    } else {
      _themePreviewCandidate.value = null
    }
  }

  fun dismissThemeCandidate() {
    _themePreviewCandidate.value = null
  }

  fun deleteImportedTheme(themeId: String) {
    viewModelScope.launch {
      draftRepo.deleteImportedTheme(themeId)
      refreshHub()
    }
  }

  fun importFontUri(uri: Uri) {
    viewModelScope.launch {
      val outcome = draftRepo.importFontFromUri(uri)
      _fontPreviewCandidate.value = outcome
      if (outcome is FontImportOutcome.Valid) {
        refreshHub()
      }
    }
  }

  fun applyCandidateFont(asHeading: Boolean, asBody: Boolean) {
    val outcome = _fontPreviewCandidate.value
    if (outcome is FontImportOutcome.Valid && _activeProject.value != null) {
      updateLayoutConfig { l ->
        l.copy(
          headingFontId = if (asHeading) outcome.entry.id else l.headingFontId,
          bodyFontId = if (asBody) outcome.entry.id else l.bodyFontId,
        )
      }
      _statusBanner.value = "Applied font \"${outcome.entry.displayName}\"."
    }
    _fontPreviewCandidate.value = null
  }

  fun dismissFontCandidate() {
    _fontPreviewCandidate.value = null
  }

  fun deleteImportedFont(fontId: String) {
    viewModelScope.launch {
      draftRepo.deleteImportedFont(fontId)
      refreshHub()
    }
  }

  // -------------------- DUAL PDF EXPORT --------------------

  fun exportBookPdf(
    mode: BookExportMode,
    compression: CompressionQuality = CompressionQuality.MEDIUM,
    useProcessedScans: Boolean = true,
  ) {
    val project = _activeProject.value ?: return
    val baseName =
      project.title
        .replace(Regex("[^A-Za-z0-9._ -]"), "_")
        .trim()
        .ifBlank { "PocketBook" }
    val suffix = if (mode == BookExportMode.ORIGINAL_SCANNED_PDF) "_Scanned" else "_Book"
    val fileName = "${baseName}${suffix}_${System.currentTimeMillis() % 10000}.pdf"
    val targetFile = File(pdfEngine.pdfDirectory, fileName)

    viewModelScope.launch {
      _exportState.value = BookExportUiState(isExporting = true, progressText = "Preparing book PDF...")
      try {
        val report =
          when (mode) {
            BookExportMode.ORIGINAL_SCANNED_PDF -> {
              BookPdfExporter.exportOriginalScannedPdf(
                project = project,
                compression = compression,
                useProcessedImages = useProcessedScans,
                outputFile = targetFile,
                onProgress = { cur, tot ->
                  _exportState.update { it.copy(progressText = "Packaging scanned page $cur / $tot...") }
                },
              )
            }
            BookExportMode.EDITABLE_TEXT_BOOK_PDF -> {
              val theme = BookThemeCatalog.findById(project.selectedThemeId, _hubState.value.importedThemes)
              val fonts = _hubState.value.importedFonts
              val headTf = draftRepo.resolveTypeface(project.layoutConfig.headingFontId, fonts)
              val bodyTf = draftRepo.resolveTypeface(project.layoutConfig.bodyFontId, fonts)
              BookPdfExporter.exportEditableTextBookPdf(
                project = project,
                theme = theme,
                headingTypeface = headTf,
                bodyTypeface = bodyTf,
                outputFile = targetFile,
                onProgress = { cur, tot ->
                  _exportState.update { it.copy(progressText = "Typesetting page $cur / $tot...") }
                },
              )
            }
          }

        val registered = pdfRepository.registerFile(report.outputFile)
        _exportState.value =
          BookExportUiState(
            isExporting = false,
            progressText = "",
            lastReport = report,
            savedPdfEntity = registered,
          )
        _statusBanner.value = "Book PDF saved to Library (${report.pageCount} pages)."
        notificationManager?.notifyExportComplete(
          fileName = registered.displayName,
          detail = "Book PDF exported to Library (${report.pageCount} pages).",
          pdfId = registered.id,
          filePath = registered.filePath,
        )
      } catch (t: Throwable) {
        val msg = t.message ?: "Book PDF export failed."
        _exportState.value = BookExportUiState(isExporting = false)
        _statusBanner.value = msg
        notificationManager?.notifyProcessingError("Book PDF Export", msg)
      }
    }
  }

  class Factory(private val app: PocketPdfApplication) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      return BookMakerViewModel(
        appContext = app.applicationContext,
        draftRepo = BookDraftRepository(app.applicationContext),
        pdfRepository = app.pdfRepository,
        pdfEngine = app.pdfEngine,
        notificationManager = app.notificationManager,
      ) as T
    }
  }
}
