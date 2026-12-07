package com.example.ui.screens.bookmaker

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.PocketPdfApplication
import com.example.bookmaker.BookCreationMode
import com.example.bookmaker.BookExportMode
import com.example.bookmaker.BookThemeCatalog
import com.example.pdf.CompressionQuality
import com.example.ui.theme.PocketMotionSpecs
import com.example.ui.theme.rememberPrefersReducedMotion

@Composable
fun BookMakerStudioFlow(
  onExitBookMaker: () -> Unit,
  onOpenPdfViewer: (Long) -> Unit,
) {
  val app = LocalContext.current.applicationContext as PocketPdfApplication
  val bmViewModel: BookMakerViewModel = viewModel(factory = BookMakerViewModel.Factory(app))

  val stage by bmViewModel.stage.collectAsStateWithLifecycle()
  val hubState by bmViewModel.hubState.collectAsStateWithLifecycle()
  val activeProject by bmViewModel.activeProject.collectAsStateWithLifecycle()
  val ocrProgress by bmViewModel.ocrProgress.collectAsStateWithLifecycle()
  val exportState by bmViewModel.exportState.collectAsStateWithLifecycle()
  val statusBanner by bmViewModel.statusBanner.collectAsStateWithLifecycle()
  val themeCandidate by bmViewModel.themePreviewCandidate.collectAsStateWithLifecycle()
  val fontCandidate by bmViewModel.fontPreviewCandidate.collectAsStateWithLifecycle()
  val onlineConsentGranted by bmViewModel.onlineOcrConsentGranted.collectAsStateWithLifecycle()
  val autoSaveLabel by bmViewModel.autoSaveLabel.collectAsStateWithLifecycle()
  val canUndo by bmViewModel.canUndo.collectAsStateWithLifecycle()
  val canRedo by bmViewModel.canRedo.collectAsStateWithLifecycle()

  val reducedMotion = rememberPrefersReducedMotion()
  val snackbarHostState = remember { SnackbarHostState() }

  LaunchedEffect(statusBanner) {
    val msg = statusBanner ?: return@LaunchedEffect
    snackbarHostState.showSnackbar(msg)
    bmViewModel.clearBanner()
  }

  // System Back Handling inside secondary stages
  BackHandler(enabled = stage != BookMakerStage.HUB) {
    when (stage) {
      BookMakerStage.HUB -> onExitBookMaker()
      BookMakerStage.WRITER,
      BookMakerStage.SCANNER -> bmViewModel.returnToHub()
      BookMakerStage.OCR_REVIEW -> bmViewModel.navigateToStage(BookMakerStage.SCANNER)
      BookMakerStage.DESIGN_PREVIEW -> {
        val mode = activeProject?.mode ?: BookCreationMode.WRITE
        bmViewModel.navigateToStage(
          if (mode == BookCreationMode.WRITE) BookMakerStage.WRITER else BookMakerStage.OCR_REVIEW
        )
      }
    }
  }

  Scaffold(
    containerColor = Color.Transparent,
    contentWindowInsets = WindowInsets.safeDrawing,
    snackbarHost = { SnackbarHost(snackbarHostState) },
  ) { innerPadding ->
    Box(modifier = Modifier.fillMaxSize().padding(innerPadding).consumeWindowInsets(innerPadding).imePadding()) {
      AnimatedContent(
        targetState = stage,
        transitionSpec = {
          if (targetState == BookMakerStage.HUB) {
            PocketMotionSpecs.screenPopEnter(reducedMotion) togetherWith PocketMotionSpecs.screenPopExit(reducedMotion)
          } else {
            PocketMotionSpecs.screenForwardEnter(reducedMotion) togetherWith PocketMotionSpecs.screenForwardExit(reducedMotion)
          }
        },
        label = "book_maker_stage_transition",
      ) { currentStage ->
        when (currentStage) {
          BookMakerStage.HUB -> {
            BookMakerHubScreen(
              hubState = hubState,
              themeCandidate = themeCandidate,
              fontCandidate = fontCandidate,
              onBack = onExitBookMaker,
              onStartWriteBook = { title -> bmViewModel.startWriteBook(title) },
              onStartScanBook = { title -> bmViewModel.startScanBook(title) },
              onOpenProject = { proj -> bmViewModel.openExistingProject(proj) },
              onRenameProject = { id, t -> bmViewModel.renameProject(id, t) },
              onDuplicateProject = { id -> bmViewModel.duplicateProject(id) },
              onDeleteProject = { id -> bmViewModel.deleteProject(id) },
              onImportThemeJsonUri = { uri -> bmViewModel.previewThemeJsonUri(uri) },
              onConfirmSaveTheme = { bmViewModel.confirmSaveCandidateTheme(applyToCurrentBook = true) },
              onDismissThemeCandidate = { bmViewModel.dismissThemeCandidate() },
              onDeleteImportedTheme = { id -> bmViewModel.deleteImportedTheme(id) },
              onImportFontUri = { uri -> bmViewModel.importFontUri(uri) },
              onDismissFontCandidate = { bmViewModel.dismissFontCandidate() },
              onDeleteImportedFont = { id -> bmViewModel.deleteImportedFont(id) },
            )
          }

          BookMakerStage.WRITER -> {
            val proj = activeProject ?: return@AnimatedContent
            val theme = BookThemeCatalog.findById(proj.selectedThemeId, hubState.importedThemes)
            BookWriterStudioScreen(
              project = proj,
              theme = theme,
              importedFonts = hubState.importedFonts,
              autoSaveLabel = autoSaveLabel,
              canUndo = canUndo,
              canRedo = canRedo,
              onBack = { bmViewModel.returnToHub() },
              onUndo = { bmViewModel.undoChapters() },
              onRedo = { bmViewModel.redoChapters() },
              onUpdateMetadata = { t, s, a -> bmViewModel.updateMetadata(t, s, a) },
              onAddChapter = { bmViewModel.addChapter() },
              onRenameChapter = { id, t -> bmViewModel.renameChapter(id, t) },
              onDuplicateChapter = { id -> bmViewModel.duplicateChapter(id) },
              onDeleteChapter = { id -> bmViewModel.deleteChapter(id) },
              onMoveChapter = { id, d -> bmViewModel.moveChapter(id, d) },
              onToggleChapterPageBreak = { id -> bmViewModel.toggleChapterPageBreak(id) },
              onAddBlock = { chId, bType -> bmViewModel.addBlock(chId, bType) },
              onUpdateBlock = { chId, b -> bmViewModel.updateBlock(chId, b) },
              onDeleteBlock = { chId, bId -> bmViewModel.deleteBlock(chId, bId) },
              onMoveBlock = { chId, bId, d -> bmViewModel.moveBlock(chId, bId, d) },
              onAttachImageBlock = { chId, uri -> bmViewModel.addImageBlockFromUri(chId, uri) },
              onOpenDesignAndExport = {
                bmViewModel.flushSaveNow()
                bmViewModel.navigateToStage(BookMakerStage.DESIGN_PREVIEW)
              },
            )
          }

          BookMakerStage.SCANNER -> {
            val proj = activeProject ?: return@AnimatedContent
            BookScannerStudioScreen(
              project = proj,
              ocrProgress = ocrProgress,
              onlineConsentGranted = onlineConsentGranted,
              isOnline = bmViewModel.isOnlineNow(),
              onBack = { bmViewModel.returnToHub() },
              onAddScanUris = { uris -> bmViewModel.addScanPagesFromUris(uris) },
              onAddCameraFile = { f -> bmViewModel.addCapturedScanFile(f) },
              onReplaceScanUri = { id, uri -> bmViewModel.replaceScanPageWithUri(id, uri) },
              onRemovePage = { id -> bmViewModel.removeScanPage(id) },
              onMovePage = { id, d -> bmViewModel.moveScanPage(id, d) },
              onUpdatePreprocess = { id, flt, rot, br, co, sh, dn, sc, cr ->
                bmViewModel.updateScanPreprocess(id, flt, rot, br, co, sh, dn, sc, cr)
              },
              onSelectLanguage = { code -> bmViewModel.setLanguageCode(code) },
              onGrantOnlineConsent = { bmViewModel.grantOnlineOcrConsent() },
              onRunOcrBatch = { lang, mode, pendingOnly -> bmViewModel.runOcrBatch(lang, mode, pendingOnly) },
              onOpenReviewStudio = { bmViewModel.navigateToStage(BookMakerStage.OCR_REVIEW) },
              onExportOriginalScannedPdf = {
                bmViewModel.navigateToStage(BookMakerStage.DESIGN_PREVIEW)
                bmViewModel.exportBookPdf(BookExportMode.ORIGINAL_SCANNED_PDF, CompressionQuality.MEDIUM, true)
              },
            )
          }

          BookMakerStage.OCR_REVIEW -> {
            val proj = activeProject ?: return@AnimatedContent
            OcrReviewStudioScreen(
              project = proj,
              ocrProgress = ocrProgress,
              onBackToScanner = { bmViewModel.navigateToStage(BookMakerStage.SCANNER) },
              onUpdatePageText = { id, txt -> bmViewModel.updateReviewedPageText(id, txt) },
              onTogglePageReviewed = { id, rev -> bmViewModel.setPageReviewed(id, rev) },
              onMarkAllCompletedReviewed = { bmViewModel.markAllCompletedPagesReviewed() },
              onRetryPageOcr = { id, lang, mode -> bmViewModel.retrySinglePageOcr(id, lang, mode) },
              onReplacePageImage = { id, uri -> bmViewModel.replaceScanPageWithUri(id, uri) },
              onProceedToDesign = { bmViewModel.proceedFromReviewToDesign() },
            )
          }

          BookMakerStage.DESIGN_PREVIEW -> {
            val proj = activeProject ?: return@AnimatedContent
            BookDesignAndPreviewScreen(
              project = proj,
              importedThemes = hubState.importedThemes,
              importedFonts = hubState.importedFonts,
              exportState = exportState,
              onBackToEditor = {
                bmViewModel.navigateToStage(
                  if (proj.mode == BookCreationMode.WRITE) BookMakerStage.WRITER else BookMakerStage.OCR_REVIEW
                )
              },
              onApplyTheme = { t -> bmViewModel.applyTheme(t) },
              onImportThemeJsonUri = { uri -> bmViewModel.previewThemeJsonUri(uri) },
              onImportFontUri = { uri -> bmViewModel.importFontUri(uri) },
              onUpdateMetadata = { t, s, a -> bmViewModel.updateMetadata(t, s, a) },
              onUpdateCover = { fn -> bmViewModel.updateCoverConfig(fn) },
              onUpdateLayout = { fn -> bmViewModel.updateLayoutConfig(fn) },
              onSetCoverImageUri = { uri, asBg -> bmViewModel.setCoverImageFromUri(uri, asBg) },
              onSetInteriorBackgroundUri = { uri -> bmViewModel.setInteriorBackgroundImageFromUri(uri) },
              onExportBookPdf = { mode, comp, useProc -> bmViewModel.exportBookPdf(mode, comp, useProc) },
              onOpenViewer = onOpenPdfViewer,
            )
          }
        }
      }
    }
  }
}
