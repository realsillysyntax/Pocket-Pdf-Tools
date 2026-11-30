package com.example.ui

import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.annotation.VisibleForTesting
import com.example.PocketPdfApplication
import com.example.ads.AdDisplayState
import com.example.ads.AdLoadState
import com.example.ads.ConsentManager
import com.example.ads.ConsentUiState
import com.example.ads.RewardBalances
import com.example.ads.RewardType
import com.example.ads.RewardUnlockTarget
import com.example.ads.RewardedAdManager
import com.example.data.ManagedPdfEntity
import com.example.data.RewardRepository
import com.example.data.RewardTransactionEntity
import com.example.pdf.CompressionQuality
import com.example.pdf.DoodleStrokeData
import com.example.pdf.EditablePdfImage
import com.example.pdf.ImageToPdfSettings
import com.example.pdf.PageEditOperation
import com.example.pdf.PdfEngine
import com.example.pdf.PdfMetadataInfo
import com.example.pdf.PdfPrintHelper
import com.example.pdf.PdfRepository
import com.example.pdf.PdfSearchMatch
import com.example.pdf.PdfShapeType
import com.example.pdf.TextMarkupType
import com.example.ui.theme.AppFontStyle
import com.example.ui.theme.AppLanguage
import com.example.ui.theme.CustomAppThemeSpec
import com.example.ui.theme.CustomAppThemeValidator
import com.example.ui.theme.CustomThemeValidationResult
import com.example.ui.theme.SketchColorTheme
import com.example.ui.theme.ThemeBackgroundConfig
import com.example.ui.theme.ThemeBackgroundMode
import com.example.ui.theme.ThemeFontPrefs
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

sealed interface ToolResultModal {
  data class TextOutput(val title: String, val content: String) : ToolResultModal

  data class MetadataReport(val items: List<PdfMetadataInfo>) : ToolResultModal

  data class ExportedFiles(
    val title: String,
    val subtitle: String,
    val files: List<File>,
    val mimeType: String,
  ) : ToolResultModal
}

enum class ViewerLaunchMode {
  VIEW,
  DOODLE,
  SIGNATURE,
  ADD_TEXT,
}

data class PendingViewerNavigation(
  val pdfId: Long,
  val mode: ViewerLaunchMode = ViewerLaunchMode.VIEW,
)

data class DirectWorkspaceSession(
  val mode: com.example.ui.screens.DedicatedWorkspaceMode,
  val stagedFiles: List<File>,
)

class PocketPdfViewModel(
  private val appContext: Context,
  private val pdfRepository: PdfRepository,
  private val pdfEngine: PdfEngine,
  private val rewardRepository: RewardRepository,
  private val consentManager: ConsentManager,
  private val rewardedAdManager: RewardedAdManager,
) : ViewModel() {

  private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  val pdfs: StateFlow<List<ManagedPdfEntity>> =
    pdfRepository.allPdfs.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = emptyList(),
    )

  val balances: StateFlow<RewardBalances> =
    rewardRepository.balances.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = RewardBalances(),
    )

  val transactions: StateFlow<List<RewardTransactionEntity>> =
    rewardRepository.transactions.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = emptyList(),
    )

  val consentState: StateFlow<ConsentUiState> = consentManager.uiState
  val adLoadState: StateFlow<AdLoadState> = rewardedAdManager.loadState
  val adDisplayState: StateFlow<AdDisplayState> = rewardedAdManager.displayState

  private val _currentLanguage =
    MutableStateFlow(AppLanguage.fromCode(prefs.getString(KEY_LANGUAGE, AppLanguage.ENGLISH.code)))
  val currentLanguage: StateFlow<AppLanguage> = _currentLanguage.asStateFlow()

  private val _isDarkModeOverride =
    MutableStateFlow(
      if (prefs.contains(KEY_DARK_MODE)) prefs.getBoolean(KEY_DARK_MODE, false) else null
    )
  val isDarkModeOverride: StateFlow<Boolean?> = _isDarkModeOverride.asStateFlow()

  private val _showOnboarding =
    MutableStateFlow(!prefs.getBoolean(KEY_ONBOARDING_DONE, false))
  val showOnboarding: StateFlow<Boolean> = _showOnboarding.asStateFlow()

  private val _directWorkspaceSession = MutableStateFlow<DirectWorkspaceSession?>(null)
  val directWorkspaceSession: StateFlow<DirectWorkspaceSession?> = _directWorkspaceSession.asStateFlow()

  fun clearDirectWorkspaceSession() {
    _directWorkspaceSession.value = null
  }

  fun dismissOnboarding() {
    prefs.edit().putBoolean(KEY_ONBOARDING_DONE, true).apply()
    _showOnboarding.value = false
  }

  val activeTheme: StateFlow<SketchColorTheme> = ThemeFontPrefs.activeTheme
  val activeFont: StateFlow<AppFontStyle> = ThemeFontPrefs.activeFont
  val unlockedThemes: StateFlow<Set<String>> = ThemeFontPrefs.unlockedThemes
  val unlockedFonts: StateFlow<Set<String>> = ThemeFontPrefs.unlockedFonts
  val savedCustomThemes: StateFlow<List<CustomAppThemeSpec>> = ThemeFontPrefs.savedCustomThemes
  val activeCustomTheme: StateFlow<CustomAppThemeSpec?> = ThemeFontPrefs.activeCustomTheme
  val backgroundConfig: StateFlow<ThemeBackgroundConfig> = ThemeFontPrefs.backgroundConfig

  private val _themeImportCandidate = MutableStateFlow<CustomAppThemeSpec?>(null)
  val themeImportCandidate: StateFlow<CustomAppThemeSpec?> = _themeImportCandidate.asStateFlow()

  private val _themeImportError = MutableStateFlow<String?>(null)
  val themeImportError: StateFlow<String?> = _themeImportError.asStateFlow()

  private var networkOnlineOverrideForTest: Boolean? = null

  private val _isOnline = MutableStateFlow(checkNetworkOnline())
  val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

  private val _pendingUnlockTarget = MutableStateFlow<RewardUnlockTarget?>(null)
  val pendingUnlockTarget: StateFlow<RewardUnlockTarget?> = _pendingUnlockTarget.asStateFlow()

  private val _pendingPostTaskAd = MutableStateFlow<Long?>(null)
  val pendingPostTaskAd: StateFlow<Long?> = _pendingPostTaskAd.asStateFlow()

  private val _isInitialLoading = MutableStateFlow(true)
  val isInitialLoading: StateFlow<Boolean> = _isInitialLoading.asStateFlow()

  private val _isBusy = MutableStateFlow(false)
  val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

  private val _busyMessage = MutableStateFlow("Processing document...")
  val busyMessage: StateFlow<String> = _busyMessage.asStateFlow()

  private val _statusBanner = MutableStateFlow<String?>(null)
  val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

  private val _toolResultModal = MutableStateFlow<ToolResultModal?>(null)
  val toolResultModal: StateFlow<ToolResultModal?> = _toolResultModal.asStateFlow()

  private val _showPrivacyDialog = MutableStateFlow(false)
  val showPrivacyDialog: StateFlow<Boolean> = _showPrivacyDialog.asStateFlow()

  private val _pendingViewerNav = MutableStateFlow<PendingViewerNavigation?>(null)
  val pendingViewerNav: StateFlow<PendingViewerNavigation?> = _pendingViewerNav.asStateFlow()

  var pendingCameraUri: Uri? = null
  var pendingIdCardSide: Int = 0 // 1 = front, 2 = back
  var pendingExportSourceFile: File? = null

  private val connectivityManager =
    appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
  private val networkCallback =
    object : ConnectivityManager.NetworkCallback() {
      override fun onAvailable(network: Network) {
        if (networkOnlineOverrideForTest == null) {
          _isOnline.value = true
          if (consentState.value.canRequestAds) {
            rewardedAdManager.initializeAndLoadIfAllowed(
              canRequestAds = true,
              useNonPersonalizedOnly = consentState.value.useNonPersonalizedOnly,
            )
          }
        }
      }

      override fun onLost(network: Network) {
        if (networkOnlineOverrideForTest == null) {
          _isOnline.value = checkNetworkOnline()
        }
      }
    }

  init {
    ThemeFontPrefs.syncFromContext(appContext)
    runCatching { connectivityManager?.registerDefaultNetworkCallback(networkCallback) }
    viewModelScope.launch {
      try {
        withTimeoutOrNull(2_000L) {
          withContext(Dispatchers.IO) {
            runCatching { pdfRepository.ensureStarterSampleIfEmpty() }
          }
        }
      } finally {
        _isInitialLoading.value = false
      }
    }
  }

  override fun onCleared() {
    runCatching { connectivityManager?.unregisterNetworkCallback(networkCallback) }
    super.onCleared()
  }

  private fun checkNetworkOnline(): Boolean {
    networkOnlineOverrideForTest?.let { return it }
    val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
      ?: return false
    val network = cm.activeNetwork ?: return false
    val caps = cm.getNetworkCapabilities(network) ?: return false
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
  }

  private fun isOnlineNow(): Boolean {
    val online = checkNetworkOnline()
    _isOnline.value = online
    return online
  }

  @VisibleForTesting
  internal fun setNetworkOnlineOverrideForTest(online: Boolean?) {
    networkOnlineOverrideForTest = online
    _isOnline.value = online ?: checkNetworkOnline()
  }

  fun setLanguage(language: AppLanguage) {
    _currentLanguage.value = language
    prefs.edit().putString(KEY_LANGUAGE, language.code).apply()
  }

  fun toggleDarkMode(currentlyDark: Boolean) {
    val next = !currentlyDark
    _isDarkModeOverride.value = next
    prefs.edit().putBoolean(KEY_DARK_MODE, next).apply()
  }

  fun submitFeatureRequest(suggestion: String) {
    val clean = suggestion.trim()
    if (clean.isBlank()) return
    val existing = prefs.getStringSet(KEY_FEATURE_REQUESTS, emptySet()).orEmpty().toMutableSet()
    existing.add(clean)
    prefs.edit().putStringSet(KEY_FEATURE_REQUESTS, existing).apply()
    _statusBanner.value = "Thanks! Suggestion saved: \"$clean\""
  }

  fun consumePendingViewerNav() {
    _pendingViewerNav.value = null
  }

  fun openPdfDirectly(pdfId: Long, mode: ViewerLaunchMode = ViewerLaunchMode.VIEW) {
    _pendingViewerNav.value = PendingViewerNavigation(pdfId, mode)
  }

  fun initializeConsentAndAds(activity: Activity) {
    consentManager.gatherConsent(activity) { useNpa ->
      rewardedAdManager.initializeAndLoadIfAllowed(
        canRequestAds = true,
        useNonPersonalizedOnly = useNpa,
      )
    }
  }

  fun openPrivacyOptions(activity: Activity) {
    consentManager.showPrivacyOptionsForm(activity) { err ->
      if (err != null) {
        _statusBanner.value = "Privacy form could not open right now: $err"
      } else {
        val state = consentManager.uiState.value
        rewardedAdManager.initializeAndLoadIfAllowed(
          canRequestAds = state.canRequestAds,
          useNonPersonalizedOnly = state.useNonPersonalizedOnly,
        )
      }
    }
  }

  fun setShowPrivacyDialog(show: Boolean) {
    _showPrivacyDialog.value = show
  }

  fun selectOrUnlockTheme(theme: SketchColorTheme) {
    if (com.example.ads.DailyAllowanceManager.IS_UNLIMITED_LAUNCH_MODE || theme.isFreeDefault || theme.id in unlockedThemes.value) {
      if (ThemeFontPrefs.setActiveTheme(appContext, theme)) {
        prefs.edit().remove(KEY_DARK_MODE).apply()
        _isDarkModeOverride.value = null
        _statusBanner.value = "Applied theme: ${theme.displayName}"
      } else {
        requestUnlockTarget(RewardUnlockTarget.Theme(theme))
      }
    } else {
      requestUnlockTarget(RewardUnlockTarget.Theme(theme))
    }
  }

  fun applyBuiltInThemeFromStudio(
    theme: SketchColorTheme,
    darkMode: Boolean,
    bgConfig: ThemeBackgroundConfig,
  ) {
    ThemeFontPrefs.unlockTheme(appContext, theme, setAsActive = true)
    applyDarkOverrideAndBg(darkMode = darkMode, bgConfig = bgConfig)
    _statusBanner.value = "Applied ${theme.displayName} theme"
  }

  fun applyCustomThemeFromStudio(
    spec: CustomAppThemeSpec,
    darkMode: Boolean,
    bgConfig: ThemeBackgroundConfig,
  ) {
    ThemeFontPrefs.saveCustomTheme(appContext, spec, setAsActive = true)
    applyDarkOverrideAndBg(darkMode = darkMode, bgConfig = bgConfig)
    _statusBanner.value = "Applied custom theme: ${spec.name}"
  }

  private fun applyDarkOverrideAndBg(
    darkMode: Boolean,
    bgConfig: ThemeBackgroundConfig,
  ) {
    _isDarkModeOverride.value = darkMode
    prefs.edit().putBoolean(KEY_DARK_MODE, darkMode).apply()
    if (bgConfig.mode == ThemeBackgroundMode.CUSTOM_COLOR) {
      if (!ThemeFontPrefs.setCustomBackgroundColor(appContext, bgConfig.customColorHex)) {
        ThemeFontPrefs.setBackgroundMode(appContext, ThemeBackgroundMode.THEME_DEFAULT)
      }
    } else {
      ThemeFontPrefs.setBackgroundMode(appContext, bgConfig.mode)
    }
  }

  fun selectCustomTheme(customId: String) {
    if (ThemeFontPrefs.selectCustomTheme(appContext, customId)) {
      prefs.edit().remove(KEY_DARK_MODE).apply()
      _isDarkModeOverride.value = null
      val name = ThemeFontPrefs.activeCustomTheme.value?.name ?: "Custom Theme"
      _statusBanner.value = "Applied custom theme: $name"
    }
  }

  fun deleteCustomTheme(customId: String) {
    ThemeFontPrefs.deleteCustomTheme(appContext, customId)
    _statusBanner.value = "Removed saved custom theme"
  }

  fun setBackgroundMode(mode: ThemeBackgroundMode) {
    ThemeFontPrefs.setBackgroundMode(appContext, mode)
  }

  fun setCustomBackgroundTint(hex: String) {
    if (!ThemeFontPrefs.setCustomBackgroundColor(appContext, hex)) {
      _statusBanner.value = "Invalid hex tint. Use format #RRGGBB."
    }
  }

  fun setCustomBackgroundImage(uri: Uri) {
    viewModelScope.launch {
      val result =
        withContext(Dispatchers.IO) {
          ThemeFontPrefs.setCustomBackgroundImageFromUri(appContext, uri)
        }
      result
        .onSuccess {
          _statusBanner.value = "Background wallpaper updated with contrast protection"
        }
        .onFailure { err ->
          _statusBanner.value = err.message ?: "Could not load wallpaper image"
        }
    }
  }

  fun clearCustomBackgroundImage() {
    ThemeFontPrefs.clearCustomBackgroundImage(appContext)
    _statusBanner.value = "Restored theme atmosphere background"
  }

  fun importCustomThemeFromUri(uri: Uri) {
    viewModelScope.launch {
      _themeImportError.value = null
      val rawResult =
        withContext(Dispatchers.IO) {
          runCatching {
            appContext.contentResolver.openInputStream(uri)?.use { stream ->
              val bytes = stream.readBytes()
              if (bytes.size > 64 * 1024) {
                error("Theme file exceeds the 64 KB safety limit.")
              }
              bytes.toString(Charsets.UTF_8)
            } ?: error("Unable to open selected file.")
          }
        }
      rawResult
        .onSuccess { raw ->
          when (val validation = CustomAppThemeValidator.parseAndValidate(raw)) {
            is CustomThemeValidationResult.Valid -> {
              _themeImportCandidate.value = validation.spec
              _themeImportError.value = null
            }
            is CustomThemeValidationResult.Invalid -> {
              _themeImportCandidate.value = null
              _themeImportError.value = validation.reason
            }
          }
        }
        .onFailure { err ->
          _themeImportCandidate.value = null
          _themeImportError.value = err.message ?: "Failed to read theme JSON file."
        }
    }
  }

  fun previewSampleCustomTheme() {
    when (val res = CustomAppThemeValidator.parseAndValidate(CustomAppThemeValidator.sampleThemeJson())) {
      is CustomThemeValidationResult.Valid -> {
        _themeImportCandidate.value = res.spec
        _themeImportError.value = null
      }
      is CustomThemeValidationResult.Invalid -> {
        _themeImportError.value = res.reason
      }
    }
  }

  fun confirmSaveCustomTheme(applyNow: Boolean) {
    val candidate = _themeImportCandidate.value ?: return
    ThemeFontPrefs.saveCustomTheme(appContext, candidate, setAsActive = applyNow)
    if (applyNow) {
      prefs.edit().remove(KEY_DARK_MODE).apply()
      _isDarkModeOverride.value = null
    }
    _themeImportCandidate.value = null
    _themeImportError.value = null
    _statusBanner.value =
      if (applyNow) "Saved & applied custom theme: ${candidate.name}"
      else "Saved custom theme: ${candidate.name}"
  }

  fun dismissCustomThemeImport() {
    _themeImportCandidate.value = null
    _themeImportError.value = null
  }

  fun selectOrUnlockFont(font: AppFontStyle) {
    if (com.example.ads.DailyAllowanceManager.IS_UNLIMITED_LAUNCH_MODE || font.isFreeDefault || font.id in unlockedFonts.value) {
      if (ThemeFontPrefs.setActiveFont(appContext, font)) {
        _statusBanner.value = "Applied font: ${font.displayName}"
      } else {
        requestUnlockTarget(RewardUnlockTarget.Font(font))
      }
    } else {
      requestUnlockTarget(RewardUnlockTarget.Font(font))
    }
  }

  fun requestRewardPrompt(rewardType: RewardType) {
    requestUnlockTarget(RewardUnlockTarget.Batch(rewardType))
  }

  fun requestUnlockTarget(target: RewardUnlockTarget) {
    if (!isOnlineNow()) {
      _pendingUnlockTarget.value = null
      _statusBanner.value =
        "Internet connection required to claim rewards. Your PDF tools still work offline."
      return
    }
    _pendingUnlockTarget.value = target
    if (rewardedAdManager.loadState.value !is AdLoadState.Ready && consentState.value.canRequestAds) {
      rewardedAdManager.initializeAndLoadIfAllowed(
        canRequestAds = true,
        useNonPersonalizedOnly = consentState.value.useNonPersonalizedOnly,
      )
      rewardedAdManager.preloadRewardedAd(forceRetry = true)
    }
  }

  fun dismissRewardPrompt() {
    _pendingUnlockTarget.value = null
  }

  fun confirmAndWatchRewardedAd(activity: Activity) {
    val target = _pendingUnlockTarget.value ?: return
    _pendingUnlockTarget.value = null
    if (!isOnlineNow()) {
      _statusBanner.value =
        "Offline claiming is blocked. Connect to the internet to watch an ad and claim rewards."
      return
    }
    rewardedAdManager.showUnlockAd(activity, target)
  }

  fun consumePendingPostTaskAd() {
    _pendingPostTaskAd.value = null
  }

  fun tryShowPostTaskAd(activity: Activity): Boolean {
    _pendingPostTaskAd.value = null
    if (!isOnlineNow()) return false
    return rewardedAdManager.showPostTaskAdIfOnline(activity)
  }

  fun retryLoadAd(activity: Activity? = null) {
    val state = consentManager.uiState.value
    if (state.canRequestAds) {
      rewardedAdManager.initializeAndLoadIfAllowed(
        canRequestAds = true,
        useNonPersonalizedOnly = state.useNonPersonalizedOnly,
      )
      rewardedAdManager.preloadRewardedAd(forceRetry = true)
    } else if (activity != null) {
      initializeConsentAndAds(activity)
    } else {
      _statusBanner.value = "Consent is required before requesting rewarded ads."
    }
  }

  fun clearAdDisplayState() {
    rewardedAdManager.clearDisplayState()
  }

  fun clearStatusBanner() {
    _statusBanner.value = null
  }

  fun dismissToolResultModal() {
    _toolResultModal.value = null
  }

  // ===========================================================================
  // IMMEDIATE-EXECUTION PDF FEATURES (100% On-Device, Online & Offline)
  // ===========================================================================

  fun importPdf(uri: Uri, openAfter: Boolean = true) {
    runTaskImmediate("Importing PDF") {
      val saved = pdfRepository.importPdf(uri)
      if (openAfter) _pendingViewerNav.value = PendingViewerNavigation(saved.id)
      "Imported \"${saved.displayName}\" (${saved.pageCount} pages)"
    }
  }

  fun openExternalPdfUri(uri: Uri) {
    runTaskImmediate("Opening PDF") {
      val saved = pdfRepository.importPdf(uri)
      _pendingViewerNav.value = PendingViewerNavigation(saved.id)
      "Opened \"${saved.displayName}\" (${saved.pageCount} pages)"
    }
  }

  fun openDirectPdfInViewer(uri: Uri, mode: ViewerLaunchMode) {
    runTaskImmediate("Opening PDF") {
      val saved = pdfRepository.importPdf(uri)
      _pendingViewerNav.value = PendingViewerNavigation(saved.id, mode)
      "Opened \"${saved.displayName}\""
    }
  }

  fun launchDirectWorkspace(
    uris: List<Uri>,
    mode: com.example.ui.screens.DedicatedWorkspaceMode,
    onReady: () -> Unit,
  ) {
    if (uris.isEmpty()) return
    runTaskImmediate("Preparing ${mode.title}") {
      val staged = uris.map { pdfEngine.stageTempPdfFromUri(it) }
      _directWorkspaceSession.value = DirectWorkspaceSession(mode, staged)
      onReady()
      "Ready for ${mode.title}"
    }
  }

  fun runDirectFileTool(
    uri: Uri,
    action: com.example.ui.components.PdfToolAction,
    activity: Activity,
  ) {
    when (action) {
      com.example.ui.components.PdfToolAction.PDF_TO_JPG ->
        runTaskImmediate("Exporting PDF to JPG") {
          val file = pdfEngine.stageTempPdfFromUri(uri)
          val jpgs = pdfEngine.exportPagesAsJpgs(file)
          _toolResultModal.value =
            ToolResultModal.ExportedFiles(
              title = "PDF to JPG Complete",
              subtitle = "${jpgs.size} JPG image(s) ready to save or share.",
              files = jpgs,
              mimeType = "image/jpeg",
            )
          "Exported ${jpgs.size} JPG page(s)"
        }
      com.example.ui.components.PdfToolAction.PDF_TO_WORD ->
        runTaskImmediate("Converting PDF to Word") {
          val file = pdfEngine.stageTempPdfFromUri(uri)
          val docx = pdfEngine.convertPdfToDocx(file)
          _toolResultModal.value =
            ToolResultModal.ExportedFiles(
              title = "PDF to Word Complete",
              subtitle = "Editable Word (.docx) document ready to save or share.",
              files = listOf(docx),
              mimeType = "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            )
          "Converted to ${docx.name}"
        }
      com.example.ui.components.PdfToolAction.PDF_TO_PPT ->
        runTaskImmediate("Converting PDF to PPT") {
          val file = pdfEngine.stageTempPdfFromUri(uri)
          val pptx = pdfEngine.convertPdfToPptx(file)
          _toolResultModal.value =
            ToolResultModal.ExportedFiles(
              title = "PDF to PPT Complete",
              subtitle = "PowerPoint (.pptx) presentation ready to save or share.",
              files = listOf(pptx),
              mimeType = "application/vnd.openxmlformats-officedocument.presentationml.presentation",
            )
          "Converted to ${pptx.name}"
        }
      com.example.ui.components.PdfToolAction.PAGE_OCR ->
        runTaskImmediate("Extracting text offline") {
          val file = pdfEngine.stageTempPdfFromUri(uri)
          val text = pdfEngine.extractTextOffline(file, 0)
          _toolResultModal.value =
            ToolResultModal.TextOutput(
              title = "OCR Text — ${file.name} (Page 1)",
              content = text,
            )
          "Extracted text offline"
        }
      com.example.ui.components.PdfToolAction.PRINT_PDF ->
        runTaskImmediate("Preparing Print") {
          val file = pdfEngine.stageTempPdfFromUri(uri)
          PdfPrintHelper.printPdf(activity, file, file.name)
          "Opened print dialog for \"${file.name}\""
        }
      else -> Unit
    }
  }

  suspend fun renderFilePage(file: File, pageIndex: Int): Bitmap? =
    pdfEngine.renderPageBitmap(file, pageIndex, 1080)

  suspend fun getFilePageCount(file: File): Int = pdfEngine.getPageCount(file)

  suspend fun executeDirectCompress(
    file: File,
    quality: CompressionQuality,
  ): Pair<ManagedPdfEntity, com.example.pdf.CompressionReport> {
    val report = pdfEngine.compressPdf(file, quality)
    val finalFile =
      if (report.retainedOriginal) {
        pdfEngine.saveAsCopy(file, file.nameWithoutExtension)
      } else {
        report.outputFile
      }
    val saved = pdfRepository.registerFile(finalFile)
    return saved to report
  }

  suspend fun executeDirectSplit(
    file: File,
    startPage: Int,
    endPage: Int,
    outputName: String,
  ): ManagedPdfEntity {
    val split = pdfEngine.splitPdf(file, startPage, endPage, outputName)
    return pdfRepository.registerFile(split)
  }

  suspend fun executeDirectMerge(files: List<File>, outputName: String): ManagedPdfEntity {
    val merged = pdfEngine.mergePdfs(files, outputName)
    return pdfRepository.registerFile(merged)
  }

  suspend fun executeDirectLock(file: File, password: String): ManagedPdfEntity {
    val locked = pdfEngine.lockPdfWithPassword(file, password)
    return pdfRepository.registerFile(locked)
  }

  suspend fun executeDirectUnlock(file: File, password: String): ManagedPdfEntity {
    val unlocked = pdfEngine.unlockPdfWithPassword(file, password)
    return pdfRepository.registerFile(unlocked)
  }

  fun createBlankNote(title: String, body: String, openAfter: Boolean = true) {
    runTaskImmediate("Creating PDF note") {
      val saved = pdfRepository.createBlankNotePdf(title, body)
      if (openAfter) _pendingViewerNav.value = PendingViewerNavigation(saved.id)
      "Created \"${saved.displayName}\""
    }
  }

  fun createPdfFromImages(
    uris: List<Uri>,
    outputName: String,
    enhanceScan: Boolean = false,
    openAfter: Boolean = true,
  ) {
    if (uris.isEmpty()) return
    runTaskImmediate(if (enhanceScan) "Enhancing Smart Scan" else "Converting images to PDF") {
      val saved = pdfRepository.createPdfFromImages(uris, outputName, enhanceScan = enhanceScan)
      if (openAfter) _pendingViewerNav.value = PendingViewerNavigation(saved.id)
      "Saved \"${saved.displayName}\" (${saved.pageCount} pages)"
    }
  }

  fun createAdvancedPdfFromImages(
    items: List<EditablePdfImage>,
    settings: ImageToPdfSettings,
    onCompleted: (ManagedPdfEntity) -> Unit = {},
  ) {
    if (items.isEmpty()) return
    runTaskImmediate("Converting ${items.size} image(s) to PDF") {
      val saved = pdfRepository.createAdvancedPdfFromImages(items, settings)
      onCompleted(saved)
      _pendingViewerNav.value = PendingViewerNavigation(saved.id)
      "Created \"${saved.displayName}\" (${saved.pageCount} pages)"
    }
  }

  fun createIdCardPdf(frontUri: Uri?, backUri: Uri?, openAfter: Boolean = true) {
    runTaskImmediate("Creating ID Card PDF") {
      val saved =
        pdfRepository.createIdCardPdf(
          frontUri = frontUri,
          backUri = backUri,
          outputName = "IDCard_${System.currentTimeMillis() / 1000}",
        )
      if (openAfter) _pendingViewerNav.value = PendingViewerNavigation(saved.id)
      "Created ID Card PDF \"${saved.displayName}\""
    }
  }

  fun convertDocxToPdf(uri: Uri, openAfter: Boolean = true) {
    runTaskImmediate("Converting DOCX to PDF") {
      val saved = pdfRepository.convertDocxToPdf(uri)
      if (openAfter) _pendingViewerNav.value = PendingViewerNavigation(saved.id)
      "Converted Word document to \"${saved.displayName}\" (${saved.pageCount} pages)"
    }
  }

  fun convertPptxToPdf(uri: Uri, openAfter: Boolean = true) {
    runTaskImmediate("Converting PPT to PDF") {
      val saved = pdfRepository.convertPptxToPdf(uri)
      if (openAfter) _pendingViewerNav.value = PendingViewerNavigation(saved.id)
      "Converted slides to \"${saved.displayName}\" (${saved.pageCount} pages)"
    }
  }

  fun compressPdf(
    pdf: ManagedPdfEntity,
    quality: CompressionQuality = CompressionQuality.MEDIUM,
  ) {
    runTaskImmediate("Compressing PDF (${quality.label})") {
      val (saved, report) = pdfRepository.compressPdf(pdf, quality)
      val origKb = (report.originalBytes / 1024L).coerceAtLeast(1L)
      val newKb = (report.compressedBytes / 1024L).coerceAtLeast(1L)
      if (report.retainedOriginal) {
        "Already optimized (${origKb} KB). Original file retained without creating a larger copy."
      } else {
        val savedKb = (report.savedBytes / 1024L).coerceAtLeast(1L)
        "Compressed (${quality.label}) \"${saved.displayName}\": ${origKb} KB → ${newKb} KB (Saved ${savedKb} KB / ${report.savedPercent}%)"
      }
    }
  }

  fun exportPdfToJpgs(pdf: ManagedPdfEntity) {
    runTaskImmediate("Exporting PDF to JPG") {
      val jpgFiles = pdfEngine.exportPagesAsJpgs(File(pdf.filePath))
      _toolResultModal.value =
        ToolResultModal.ExportedFiles(
          title = "PDF to JPG Complete",
          subtitle = "${jpgFiles.size} JPG images saved locally for \"${pdf.displayName}\".",
          files = jpgFiles,
          mimeType = "image/jpeg",
        )
      "Exported ${jpgFiles.size} JPG page(s)"
    }
  }

  fun convertPdfToWord(pdf: ManagedPdfEntity) {
    runTaskImmediate("Converting PDF to Word (.docx)") {
      val docx = pdfEngine.convertPdfToDocx(File(pdf.filePath))
      _toolResultModal.value =
        ToolResultModal.ExportedFiles(
          title = "PDF to Word Complete",
          subtitle = "Editable Word (.docx) document ready to save or share.",
          files = listOf(docx),
          mimeType = "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        )
      "Converted \"${pdf.displayName}\" to ${docx.name}"
    }
  }

  fun convertPdfToPpt(pdf: ManagedPdfEntity) {
    runTaskImmediate("Converting PDF to PPT (.pptx)") {
      val pptx = pdfEngine.convertPdfToPptx(File(pdf.filePath))
      _toolResultModal.value =
        ToolResultModal.ExportedFiles(
          title = "PDF to PPT Complete",
          subtitle = "PowerPoint (.pptx) presentation ready to save or share.",
          files = listOf(pptx),
          mimeType = "application/vnd.openxmlformats-officedocument.presentationml.presentation",
        )
      "Converted \"${pdf.displayName}\" to ${pptx.name}"
    }
  }

  fun lockPdf(pdf: ManagedPdfEntity, password: String) {
    runTaskImmediate("Locking PDF") {
      val saved = pdfRepository.lockPdf(pdf, password)
      "Locked copy saved as \"${saved.displayName}\""
    }
  }

  fun unlockPdf(pdf: ManagedPdfEntity, password: String) {
    runTaskImmediate("Unlocking PDF") {
      val saved = pdfRepository.unlockPdf(pdf, password)
      _pendingViewerNav.value = PendingViewerNavigation(saved.id)
      "Unlocked copy saved as \"${saved.displayName}\""
    }
  }

  fun printPdf(activity: Activity, pdf: ManagedPdfEntity) {
    val file = File(pdf.filePath)
    if (!file.exists()) {
      _statusBanner.value = "PDF file could not be found."
      return
    }
    PdfPrintHelper.printPdf(activity, file, pdf.displayName)
  }

  fun mergePdfs(selected: List<ManagedPdfEntity>, outputName: String) {
    if (selected.size < 2) {
      _statusBanner.value = "Select at least 2 PDFs to merge."
      return
    }
    runTaskImmediate("Merging PDFs") {
      val saved = pdfRepository.mergePdfs(selected, outputName)
      _pendingViewerNav.value = PendingViewerNavigation(saved.id)
      "Merged into \"${saved.displayName}\" (${saved.pageCount} pages)"
    }
  }

  fun splitPdf(pdf: ManagedPdfEntity, startPage: Int, endPage: Int, outputName: String) {
    runTaskImmediate("Splitting PDF") {
      val saved = pdfRepository.splitPdf(pdf, startPage, endPage, outputName)
      "Extracted pages $startPage–$endPage into \"${saved.displayName}\""
    }
  }

  fun addTextAnnotation(pdf: ManagedPdfEntity, pageIndex: Int, text: String) {
    runTaskImmediate("Saving text annotation") {
      pdfRepository.addTextAnnotation(pdf, pageIndex, text)
      "Annotation saved to page ${pageIndex + 1}"
    }
  }

  fun applyDoodle(pdf: ManagedPdfEntity, pageIndex: Int, strokes: List<DoodleStrokeData>) {
    runTaskImmediate("Saving doodle") {
      pdfRepository.applyDoodle(pdf, pageIndex, strokes)
      "Doodle saved to page ${pageIndex + 1}"
    }
  }

  fun applySignature(
    pdf: ManagedPdfEntity,
    pageIndex: Int,
    signatureBitmap: Bitmap,
    normX: Float = 0.72f,
    normY: Float = 0.84f,
  ) {
    runTaskImmediate("Applying signature") {
      pdfRepository.applySignature(pdf, pageIndex, signatureBitmap, normX, normY)
      "Signature stamped onto page ${pageIndex + 1}"
    }
  }

  fun organizePages(pdf: ManagedPdfEntity, operations: List<PageEditOperation>) {
    runTaskImmediate("Updating pages") {
      pdfRepository.organizePages(pdf, operations)
      "Saved ${operations.size} pages in \"${pdf.displayName}\""
    }
  }

  fun addTextMarkup(
    pdf: ManagedPdfEntity,
    pageIndex: Int,
    markupType: TextMarkupType,
    startXNorm: Float,
    startYNorm: Float,
    endXNorm: Float,
    endYNorm: Float,
    argbColor: Int,
  ) {
    runTaskImmediate("Applying ${markupType.label.lowercase()}") {
      pdfRepository.addTextMarkup(
        pdf, pageIndex, markupType, startXNorm, startYNorm, endXNorm, endYNorm, argbColor
      )
      "${markupType.label} saved to page ${pageIndex + 1}"
    }
  }

  fun addShape(
    pdf: ManagedPdfEntity,
    pageIndex: Int,
    shapeType: PdfShapeType,
    startXNorm: Float,
    startYNorm: Float,
    endXNorm: Float,
    endYNorm: Float,
    argbColor: Int,
  ) {
    runTaskImmediate("Adding ${shapeType.label.lowercase()}") {
      pdfRepository.addShape(
        pdf, pageIndex, shapeType, startXNorm, startYNorm, endXNorm, endYNorm, argbColor
      )
      "${shapeType.label} saved to page ${pageIndex + 1}"
    }
  }

  fun addStickyNote(
    pdf: ManagedPdfEntity,
    pageIndex: Int,
    noteTitle: String,
    noteBody: String,
  ) {
    runTaskImmediate("Adding note") {
      pdfRepository.addStickyNote(pdf, pageIndex, noteTitle, noteBody)
      "Note saved to page ${pageIndex + 1}"
    }
  }

  fun insertBlankPage(pdf: ManagedPdfEntity, afterPageIndex: Int) {
    runTaskImmediate("Inserting blank page") {
      pdfRepository.insertBlankPage(pdf, afterPageIndex)
      "Inserted blank page after page ${afterPageIndex + 1}"
    }
  }

  fun savePdfAsCopy(pdf: ManagedPdfEntity, newDisplayName: String) {
    runTaskImmediate("Saving copy") {
      val copy = pdfRepository.savePdfAsCopy(pdf, newDisplayName)
      _pendingViewerNav.value = PendingViewerNavigation(copy.id)
      "Saved copy as \"${copy.displayName}\" (original preserved)"
    }
  }

  suspend fun searchPdf(pdf: ManagedPdfEntity, query: String): List<PdfSearchMatch> =
    runCatching { pdfEngine.searchTextInPdf(File(pdf.filePath), query) }.getOrDefault(emptyList())

  fun extractSinglePageOcr(pdf: ManagedPdfEntity, pageIndex: Int) {
    runTaskImmediate("Extracting text offline") {
      val text = pdfEngine.extractTextOffline(File(pdf.filePath), pageIndex)
      _toolResultModal.value =
        ToolResultModal.TextOutput(
          title = "OCR Text — ${pdf.displayName} (Page ${pageIndex + 1})",
          content = text,
        )
      "Extracted text offline from page ${pageIndex + 1}"
    }
  }

  fun extractImageOcr(uri: Uri) {
    runTaskImmediate("Extracting text from image offline") {
      val text = pdfEngine.extractTextFromImageUri(uri)
      _toolResultModal.value =
        ToolResultModal.TextOutput(
          title = "OCR Text — Image Scan",
          content = text,
        )
      "Extracted text offline from image"
    }
  }

  fun renamePdf(pdf: ManagedPdfEntity, newName: String) {
    runTaskImmediate("Renaming PDF") {
      pdfRepository.renamePdf(pdf, newName)
      "Renamed document"
    }
  }

  fun deletePdf(pdf: ManagedPdfEntity) {
    runTaskImmediate("Removing PDF") {
      pdfRepository.deletePdf(pdf)
      "Removed \"${pdf.displayName}\""
    }
  }

  fun deleteSelectedPdfs(selected: List<ManagedPdfEntity>) {
    if (selected.isEmpty()) return
    runTaskImmediate("Deleting selected PDFs") {
      selected.forEach { pdfRepository.deletePdf(it) }
      "Deleted ${selected.size} PDF(s)"
    }
  }

  fun exportPdfToUri(pdf: ManagedPdfEntity, destinationUri: Uri) {
    exportFileToUri(File(pdf.filePath), pdf.displayName, destinationUri)
  }

  fun exportFileToUri(sourceFile: File, displayName: String, destinationUri: Uri) {
    runTaskImmediate("Exporting $displayName") {
      pdfEngine.copyFileToUri(sourceFile, destinationUri)
      "Exported \"$displayName\" successfully"
    }
  }

  suspend fun renderPage(pdf: ManagedPdfEntity, pageIndex: Int, widthPx: Int = 1440): Bitmap? =
    pdfEngine.renderPageBitmap(File(pdf.filePath), pageIndex, widthPx)

  suspend fun renderThumbnail(pdf: ManagedPdfEntity): Bitmap? =
    pdfEngine.renderThumbnailBitmap(File(pdf.filePath), pdf.modifiedAtMs)

  suspend fun isPdfEncrypted(pdf: ManagedPdfEntity): Boolean =
    pdfEngine.isPdfEncrypted(File(pdf.filePath))

  // ===========================================================================
  // OPTIONAL BATCH WORKFLOWS (Immediate execution; Reward Center stays optional)
  // ===========================================================================

  fun tryRunBatchOcr(selected: List<ManagedPdfEntity>) {
    if (selected.isEmpty()) {
      _statusBanner.value = "Select at least 1 PDF for Batch OCR."
      return
    }
    runTaskImmediate("Running Batch OCR") {
      val sb = StringBuilder()
      selected.forEach { pdf ->
        val file = File(pdf.filePath)
        sb.appendLine("=== ${pdf.displayName} (${pdf.pageCount} pages) ===")
        for (p in 0 until pdf.pageCount) {
          val pageText = pdfEngine.extractTextOffline(file, p)
          sb.appendLine("--- Page ${p + 1} ---")
          sb.appendLine(pageText)
          sb.appendLine()
        }
      }
      _toolResultModal.value =
        ToolResultModal.TextOutput(
          title = "Batch OCR Output (${selected.size} documents)",
          content = sb.toString().trim(),
        )
      "Batch OCR completed for ${selected.size} documents"
    }
  }

  fun tryRunBatchPdfToPng(selected: List<ManagedPdfEntity>) {
    if (selected.isEmpty()) {
      _statusBanner.value = "Select at least 1 PDF for Batch Conversion."
      return
    }
    runTaskImmediate("Exporting pages to PNG") {
      val allFiles = mutableListOf<File>()
      selected.forEach { pdf -> allFiles.addAll(pdfEngine.exportPagesAsPngs(File(pdf.filePath))) }
      _toolResultModal.value =
        ToolResultModal.ExportedFiles(
          title = "Batch PNG Export Complete",
          subtitle = "Exported ${allFiles.size} PNG page images locally.",
          files = allFiles,
          mimeType = "image/png",
        )
      "Converted ${allFiles.size} pages to PNG"
    }
  }

  fun tryRunBatchRotate(selected: List<ManagedPdfEntity>, degrees: Int = 90) {
    if (selected.isEmpty()) {
      _statusBanner.value = "Select at least 1 PDF to rotate."
      return
    }
    runTaskImmediate("Rotating PDFs") {
      selected.forEach { pdf ->
        val ops = (0 until pdf.pageCount).map { PageEditOperation(it, degrees) }
        pdfRepository.organizePages(pdf, ops)
      }
      "Rotated all pages (+${degrees}°) across ${selected.size} PDFs"
    }
  }

  fun tryRunBatchStamp(selected: List<ManagedPdfEntity>, stampText: String) {
    if (selected.isEmpty()) {
      _statusBanner.value = "Select at least 1 PDF to stamp."
      return
    }
    runTaskImmediate("Applying batch stamp") {
      val created = pdfRepository.stampBatch(selected, stampText)
      "Stamped ${created.size} PDFs with \"${stampText.ifBlank { "CONFIDENTIAL" }}\""
    }
  }

  fun tryRunBatchMetadataInspect(selected: List<ManagedPdfEntity>) {
    if (selected.isEmpty()) {
      _statusBanner.value = "Select at least 1 PDF to inspect."
      return
    }
    runTaskImmediate("Inspecting metadata") {
      val report = pdfEngine.inspectPdfMetadata(selected.map { File(it.filePath) })
      _toolResultModal.value = ToolResultModal.MetadataReport(report)
      "Inspected metadata for ${report.size} PDFs"
    }
  }

  private fun runTaskImmediate(busyLabel: String, block: suspend () -> String) {
    viewModelScope.launch {
      _busyMessage.value = "$busyLabel..."
      _isBusy.value = true
      var succeeded = false
      try {
        _statusBanner.value = block().ifBlank { busyLabel }
        succeeded = true
      } catch (t: Throwable) {
        _statusBanner.value = t.message ?: "Operation could not be completed."
      } finally {
        _isBusy.value = false
        if (succeeded && isOnlineNow()) {
          if (rewardedAdManager.isAdReady()) {
            _pendingPostTaskAd.value = System.currentTimeMillis()
          } else if (consentState.value.canRequestAds) {
            rewardedAdManager.preloadRewardedAd()
          }
        }
      }
    }
  }

  class Factory(private val app: PocketPdfApplication) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      return PocketPdfViewModel(
        appContext = app.applicationContext,
        pdfRepository = app.pdfRepository,
        pdfEngine = app.pdfEngine,
        rewardRepository = app.rewardRepository,
        consentManager = app.consentManager,
        rewardedAdManager = app.rewardedAdManager,
      ) as T
    }
  }

  companion object {
    private const val PREFS_NAME = "pocket_pdf_prefs"
    private const val KEY_LANGUAGE = "app_language"
    private const val KEY_DARK_MODE = "dark_mode_override"
    private const val KEY_FEATURE_REQUESTS = "feature_requests"
    private const val KEY_ONBOARDING_DONE = "onboarding_completed_v3"
  }
}
