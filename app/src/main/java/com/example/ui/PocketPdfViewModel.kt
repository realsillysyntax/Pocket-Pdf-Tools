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
import com.example.ads.CreditCostConfig
import com.example.ads.CreditFeature
import com.example.ads.CreditReservationResult
import com.example.ads.DailyAllowanceManager
import com.example.ads.RewardBalances
import com.example.ads.RewardType
import com.example.ads.RewardUnlockTarget
import com.example.ads.RewardedAdManager
import com.example.data.AppNotificationEntity
import com.example.data.ManagedPdfEntity
import com.example.data.RewardRepository
import com.example.data.RewardTransactionEntity
import com.example.document.DocumentFormat
import com.example.document.DocumentTypeDetector
import com.example.engagement.ActiveEngagementDialog
import com.example.engagement.AndroidPlayInAppReviewGateway
import com.example.engagement.DefaultPdfHandlerChecker
import com.example.engagement.DefaultPdfHandlerHelper
import com.example.engagement.EngagementFrequencyStore
import com.example.engagement.EngagementPreferencesState
import com.example.engagement.InAppReviewGateway
import com.example.engagement.PlayStoreListingHelper
import com.example.engagement.ReviewLaunchOutcome
import com.example.notifications.FcmTopicManager
import com.example.notifications.NotificationDestinationType
import com.example.notifications.NotificationPermissionHelper
import com.example.notifications.NotificationPermissionStatus
import com.example.notifications.NotificationSettingGroup
import com.example.notifications.NotificationSettingsState
import com.example.notifications.SmartNotificationManager
import com.example.notifications.TopicSubscriptionState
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
import com.example.pdf.PdfViewerReadingMode
import com.example.pdf.TextMarkupType
import com.example.permissions.PermissionsManager
import com.example.security.UriBoundaryValidator
import com.example.storage.SaveUriResult
import com.example.storage.StorageAccessManager
import com.example.storage.StorageAccessStatus
import com.example.storage.StorageGrantOutcome
import com.example.support.AndroidCustomTabSupportKoriLauncher
import com.example.support.SupportKoriLaunchResult
import com.example.support.SupportKoriLauncher
import com.example.work.BackgroundDocumentWorkScheduler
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
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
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
  val isUniversalDocument: Boolean = false,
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
  private val notificationManager: SmartNotificationManager? = null,
  private val storageAccessManager: StorageAccessManager? = null,
  private val permissionsManager: PermissionsManager? = null,
  private val supportKoriLauncher: SupportKoriLauncher = AndroidCustomTabSupportKoriLauncher(),
  private val fcmTopicManager: FcmTopicManager? = null,
  private val engagementStore: EngagementFrequencyStore = EngagementFrequencyStore(appContext),
  private val defaultPdfHandlerChecker: DefaultPdfHandlerChecker = DefaultPdfHandlerHelper,
  private val inAppReviewGateway: InAppReviewGateway = AndroidPlayInAppReviewGateway(),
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

  private val _showSupportWelcomeBackDialog = MutableStateFlow(false)
  val showSupportWelcomeBackDialog: StateFlow<Boolean> =
    _showSupportWelcomeBackDialog.asStateFlow()
  private var pendingSupportKoriVisit = false

  private val _currentLanguage =
    MutableStateFlow(AppLanguage.fromCode(prefs.getString(KEY_LANGUAGE, AppLanguage.ENGLISH.code)))
  val currentLanguage: StateFlow<AppLanguage> = _currentLanguage.asStateFlow()

  private val _isDarkModeOverride =
    MutableStateFlow(
      if (prefs.contains(KEY_DARK_MODE)) prefs.getBoolean(KEY_DARK_MODE, false) else null
    )
  val isDarkModeOverride: StateFlow<Boolean?> = _isDarkModeOverride.asStateFlow()

  private val _pdfReadingMode = MutableStateFlow(readPersistedReadingMode())
  val pdfReadingMode: StateFlow<PdfViewerReadingMode> = _pdfReadingMode.asStateFlow()

  private val _hasChosenReadingMode = MutableStateFlow(readHasChosenReadingMode())
  val hasChosenReadingMode: StateFlow<Boolean> = _hasChosenReadingMode.asStateFlow()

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
    maybeOfferNotificationPermissionExplanation()
    if (!_showNotificationPermissionPrompt.value) {
      maybeOfferDefaultReaderAfterNotificationFlow()
    }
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

  val notifications: StateFlow<List<AppNotificationEntity>> =
    (notificationManager?.allNotifications ?: kotlinx.coroutines.flow.flowOf(emptyList()))
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
      )

  val unreadNotificationCount: StateFlow<Int> =
    (notificationManager?.unreadCount ?: kotlinx.coroutines.flow.flowOf(0))
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = 0,
      )

  val notificationSettings: StateFlow<NotificationSettingsState> =
    notificationManager?.preferencesStore?.state
      ?: MutableStateFlow(NotificationSettingsState()).asStateFlow()

  private var latestShouldShowRationale: Boolean = false

  private val _notificationPermissionStatus =
    MutableStateFlow(computeNotificationPermissionStatus())
  val notificationPermissionStatus: StateFlow<NotificationPermissionStatus> =
    _notificationPermissionStatus.asStateFlow()

  private val _showNotificationPermissionPrompt = MutableStateFlow(false)
  val showNotificationPermissionPrompt: StateFlow<Boolean> =
    _showNotificationPermissionPrompt.asStateFlow()

  val storageAccessStatus: StateFlow<StorageAccessStatus> =
    storageAccessManager?.status
      ?: MutableStateFlow(StorageAccessStatus()).asStateFlow()

  private val _showStoragePermissionPrompt = MutableStateFlow(false)
  val showStoragePermissionPrompt: StateFlow<Boolean> =
    _showStoragePermissionPrompt.asStateFlow()

  val engagementState: StateFlow<EngagementPreferencesState> = engagementStore.state

  private val _isPocketPdfDefaultReader =
    MutableStateFlow(checkIsPocketPdfDefaultPdfHandler())
  val isPocketPdfDefaultReader: StateFlow<Boolean> = _isPocketPdfDefaultReader.asStateFlow()

  private val _activeEngagementDialog = MutableStateFlow(ActiveEngagementDialog.NONE)
  val activeEngagementDialog: StateFlow<ActiveEngagementDialog> =
    _activeEngagementDialog.asStateFlow()

  private var hasRecordedLaunchForSession = false
  private var hasShownEngagementDialogThisSession = false
  private var permissionDialogActiveOrJustHandled = false
  private var pendingDefaultSelectionFlowReturn = false
  private var pendingEngagementEvaluationAfterModal = false
  private var hasExternalDocumentOpenInSession = false

  var pendingCameraUri: Uri? = null
  var pendingIdCardSide: Int = 0 // 1 = front, 2 = back
  var pendingExportSourceFile: File? = null

  private val connectivityManager =
    appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
  private val networkCallback =
    object : ConnectivityManager.NetworkCallback() {
      override fun onAvailable(network: Network) {
        viewModelScope.launch {
          if (networkOnlineOverrideForTest == null) {
            val wasOffline = !_isOnline.value
            _isOnline.value = true
            if (wasOffline && consentState.value.canRequestAds) {
              rewardedAdManager.onNetworkRestored()
            }
            if (
              fcmTopicManager != null &&
                notificationSettings.value.appUpdatesEnabled &&
                fcmTopicManager.subscriptionState.value != TopicSubscriptionState.SUBSCRIBED
            ) {
              syncAnnouncementTopicSubscription()
            }
          }
        }
      }

      override fun onLost(network: Network) {
        viewModelScope.launch {
          if (networkOnlineOverrideForTest == null) {
            _isOnline.value = checkNetworkOnline()
          }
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
            runCatching {
              val legacyCredits = DailyAllowanceManager(appContext).readAndClearLegacySavedCredits()
              rewardRepository.ensureUnifiedWalletInitialized(
                legacySharedPrefsCredits = legacyCredits
              )
            }
          }
        }
      } finally {
        _isInitialLoading.value = false
        if (prefs.getBoolean(KEY_ONBOARDING_DONE, false)) {
          viewModelScope.launch(Dispatchers.IO) {
            runCatching {
              val docCount = pdfRepository.countPdfs()
              notificationManager?.maybeNotifyGentleReminder(docCount)
            }
          }
        }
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

  private fun readPersistedReadingMode(): PdfViewerReadingMode {
    val raw = runCatching { prefs.getString(KEY_PDF_READING_MODE, null) }.getOrNull()
    return PdfViewerReadingMode.entries.firstOrNull { it.name == raw }
      ?: PdfViewerReadingMode.PAGINATED_HORIZONTAL
  }

  private fun readHasChosenReadingMode(): Boolean =
    runCatching {
      val raw = prefs.getString(KEY_PDF_READING_MODE, null)
      raw != null && PdfViewerReadingMode.entries.any { it.name == raw }
    }.getOrDefault(false)

  fun setPdfReadingMode(mode: PdfViewerReadingMode) {
    if (_pdfReadingMode.value != mode) {
      _pdfReadingMode.value = mode
    }
    if (!_hasChosenReadingMode.value) {
      _hasChosenReadingMode.value = true
    }
    prefs.edit().putString(KEY_PDF_READING_MODE, mode.name).apply()
  }

  fun refreshPreferencesAfterBackupRestore() {
    _currentLanguage.value = AppLanguage.fromCode(prefs.getString(KEY_LANGUAGE, AppLanguage.ENGLISH.code))
    _isDarkModeOverride.value =
      if (prefs.contains(KEY_DARK_MODE)) prefs.getBoolean(KEY_DARK_MODE, false) else null
    _pdfReadingMode.value = readPersistedReadingMode()
    _hasChosenReadingMode.value = readHasChosenReadingMode()
    ThemeFontPrefs.syncFromContext(appContext)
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

  // ---------------------------------------------------------------------------
  // Smart Notification Center & Permission Flow
  // ---------------------------------------------------------------------------

  private fun computeNotificationPermissionStatus(
    shouldShowRationale: Boolean = latestShouldShowRationale,
  ): NotificationPermissionStatus {
    notificationManager?.permissionStatus(shouldShowRationale)?.let { return it }
    val requiresRuntime = NotificationPermissionHelper.requiresRuntimePermission()
    val isGranted = NotificationPermissionHelper.isPostNotificationsGranted(appContext)
    return NotificationPermissionStatus(
      requiresRuntimePermission = requiresRuntime,
      isPostNotificationsGranted = isGranted,
      areOsNotificationsEnabled = NotificationPermissionHelper.areOsNotificationsEnabled(appContext),
      hasShownPrompt = false,
      userDeclined = false,
      systemPermissionRequested = false,
      shouldShowRationale = requiresRuntime && !isGranted && shouldShowRationale,
    )
  }

  fun refreshNotificationPermissionStatus(
    shouldShowRationale: Boolean = latestShouldShowRationale,
  ): NotificationPermissionStatus {
    latestShouldShowRationale = shouldShowRationale
    val live = computeNotificationPermissionStatus(shouldShowRationale)
    _notificationPermissionStatus.value = live
    return live
  }

  fun getNotificationPermissionStatus(): NotificationPermissionStatus =
    refreshNotificationPermissionStatus(latestShouldShowRationale)

  private fun maybeOfferNotificationPermissionExplanation(): Boolean {
    val mgr = notificationManager
    if (mgr != null && mgr.shouldOfferPermissionPromptAfterTask()) {
      mgr.preferencesStore.recordExplanationShown()
      refreshNotificationPermissionStatus()
      permissionDialogActiveOrJustHandled = true
      _showNotificationPermissionPrompt.value = true
      return true
    }
    return false
  }

  private fun isNotificationPermissionFlowCompleted(): Boolean {
    if (!NotificationPermissionHelper.requiresRuntimePermission()) return true
    if (NotificationPermissionHelper.isPostNotificationsGranted(appContext)) return true
    val mgr = notificationManager ?: return true
    val s = mgr.preferencesStore.state.value
    return s.hasShownPermissionPrompt || s.userDeclinedPermission || s.systemPermissionRequested
  }

  private fun checkIsPocketPdfDefaultPdfHandler(): Boolean {
    val confirmed =
      runCatching { defaultPdfHandlerChecker.isPocketPdfDefaultPdfHandler(appContext) }
        .getOrDefault(false)
    engagementStore.syncDefaultReaderSystemStatus(confirmed)
    return confirmed
  }

  fun refreshDefaultPdfReaderStatus(): Boolean {
    val confirmed = checkIsPocketPdfDefaultPdfHandler()
    _isPocketPdfDefaultReader.value = confirmed
    return confirmed
  }

  fun onHostCreated(isInitialCreation: Boolean, hasIncomingExternalDocument: Boolean = false) {
    if (hasIncomingExternalDocument) {
      hasExternalDocumentOpenInSession = true
    }
    if (isInitialCreation && !hasRecordedLaunchForSession) {
      hasRecordedLaunchForSession = true
      engagementStore.recordGenuineAppLaunch()
    }
    refreshDefaultPdfReaderStatus()
  }

  private fun canShowEngagementDialogNow(): Boolean {
    if (_activeEngagementDialog.value != ActiveEngagementDialog.NONE) return false
    if (hasShownEngagementDialogThisSession) return false
    if (_showOnboarding.value) return false
    if (_showNotificationPermissionPrompt.value) return false
    if (_showStoragePermissionPrompt.value) return false
    if (_isBusy.value) return false
    if (_toolResultModal.value != null) return false
    if (_pendingUnlockTarget.value != null) return false
    if (_showSupportWelcomeBackDialog.value) return false
    if (_showPrivacyDialog.value) return false
    return true
  }

  private fun maybeOfferDefaultReaderAfterNotificationFlow(): Boolean {
    if (hasExternalDocumentOpenInSession || _pendingViewerNav.value != null) return false
    if (!canShowEngagementDialogNow()) return false
    val isDefault = refreshDefaultPdfReaderStatus()
    val notificationDone = isNotificationPermissionFlowCompleted()
    if (
      engagementStore.shouldOfferDefaultReaderAfterNotificationFlow(
        isSystemConfirmedDefault = isDefault,
        notificationFlowCompleted = notificationDone,
      )
    ) {
      engagementStore.recordDefaultReaderPromptShown()
      hasShownEngagementDialogThisSession = true
      _activeEngagementDialog.value = ActiveEngagementDialog.DEFAULT_PDF_READER
      return true
    }
    return false
  }

  private fun evaluateEngagementAfterTask(): Boolean {
    if (!canShowEngagementDialogNow()) return false
    val isDefault = refreshDefaultPdfReaderStatus()
    val notificationDone = isNotificationPermissionFlowCompleted()

    // Never show review immediately after a permission dialog in the same action; require a fresh
    // meaningful task once the permission dialog is behind the user.
    if (!permissionDialogActiveOrJustHandled && engagementStore.shouldOfferReviewAfterTask()) {
      engagementStore.recordReviewPromptShown()
      hasShownEngagementDialogThisSession = true
      _activeEngagementDialog.value = ActiveEngagementDialog.SMART_REVIEW
      return true
    }
    permissionDialogActiveOrJustHandled = false

    if (
      engagementStore.shouldOfferDefaultReaderAfterTask(
        isSystemConfirmedDefault = isDefault,
        notificationFlowCompleted = notificationDone,
      )
    ) {
      engagementStore.recordDefaultReaderPromptShown()
      hasShownEngagementDialogThisSession = true
      _activeEngagementDialog.value = ActiveEngagementDialog.DEFAULT_PDF_READER
      return true
    }
    return false
  }

  fun onMeaningfulTaskCompleted() {
    if (_showOnboarding.value) return
    engagementStore.recordMeaningfulTaskCompleted()
    if (maybeOfferNotificationPermissionExplanation()) {
      // Never overlap notification permission prompt with default-reader or review invitations.
      return
    }
    if (_toolResultModal.value != null || _isBusy.value) {
      pendingEngagementEvaluationAfterModal = true
      return
    }
    evaluateEngagementAfterTask()
  }

  fun requestDefaultPdfSelectionIntent(fromInvitationDialog: Boolean = true): android.content.Intent? {
    if (fromInvitationDialog) {
      _activeEngagementDialog.value = ActiveEngagementDialog.NONE
    }
    if (refreshDefaultPdfReaderStatus()) {
      _statusBanner.value = "Pocket PDF is already set as your default PDF reader."
      return null
    }
    val intent = defaultPdfHandlerChecker.createSelectionFlowIntent(appContext)
    if (intent != null) {
      pendingDefaultSelectionFlowReturn = true
    }
    return intent
  }

  fun onDefaultPdfReaderMaybeLater() {
    _activeEngagementDialog.value = ActiveEngagementDialog.NONE
    engagementStore.recordDefaultReaderDismissed(dismissForever = false, userDeclined = false)
  }

  fun onDefaultPdfReaderDontAskAgain() {
    _activeEngagementDialog.value = ActiveEngagementDialog.NONE
    engagementStore.recordDefaultReaderDismissed(dismissForever = true)
  }

  fun onDefaultPdfSelectionFlowReturned() {
    if (!pendingDefaultSelectionFlowReturn) {
      refreshDefaultPdfReaderStatus()
      return
    }
    pendingDefaultSelectionFlowReturn = false
    val confirmed = refreshDefaultPdfReaderStatus()
    if (confirmed) {
      _statusBanner.value = "Pocket PDF is now your default PDF reader."
    } else {
      // User declined or picked another app ("Just Once" / other viewer) — never claim default,
      // never show an error, and never interrupt work.
      engagementStore.recordDefaultReaderDismissed(dismissForever = false, userDeclined = true)
    }
  }

  fun onRatePocketPdfSelected(activity: Activity) {
    _activeEngagementDialog.value = ActiveEngagementDialog.NONE
    engagementStore.recordReviewRateAccepted()
    inAppReviewGateway.launchInAppReview(activity) { outcome ->
      when (outcome) {
        ReviewLaunchOutcome.FlowCompleted -> Unit
        is ReviewLaunchOutcome.ApiUnavailable -> {
          _activeEngagementDialog.value = ActiveEngagementDialog.PLAY_STORE_REVIEW_FALLBACK
        }
      }
    }
  }

  fun onReviewMaybeLater() {
    _activeEngagementDialog.value = ActiveEngagementDialog.NONE
    engagementStore.recordReviewMaybeLater()
  }

  fun onReviewNeverAskAgain() {
    _activeEngagementDialog.value = ActiveEngagementDialog.NONE
    engagementStore.recordReviewNeverAskAgain()
  }

  fun onOpenPlayStoreListing(context: Context) {
    _activeEngagementDialog.value = ActiveEngagementDialog.NONE
    PlayStoreListingHelper.openPlayStoreListing(context)
  }

  fun dismissPlayStoreReviewFallback() {
    _activeEngagementDialog.value = ActiveEngagementDialog.NONE
  }

  fun requestNotificationPermissionPromptManually() {
    val current = getNotificationPermissionStatus()
    if (current.canPostSystemNotifications) {
      // Already granted — preserve existing grant and do not overwrite or re-ask.
      return
    }
    if (current.canRequestRuntimePermission) {
      permissionDialogActiveOrJustHandled = true
      _showNotificationPermissionPrompt.value = true
    }
  }

  fun dismissNotificationPermissionPrompt(userDeclined: Boolean) {
    _showNotificationPermissionPrompt.value = false
    if (userDeclined) {
      notificationManager?.preferencesStore?.recordUserDeclinedPermissionPrompt()
    }
    val updated = getNotificationPermissionStatus()
    permissionDialogActiveOrJustHandled = true
    // If the user tapped "Not Now" (or runtime prompt isn't launchable), notification flow is now
    // dismissed, so offer Default PDF Reader cleanly without stacking over a system dialog.
    if (userDeclined || !updated.canRequestRuntimePermission) {
      maybeOfferDefaultReaderAfterNotificationFlow()
    }
  }

  fun refreshStorageAccessStatus(): StorageAccessStatus {
    permissionsManager?.refreshAll()
    return storageAccessManager?.refreshStatus() ?: StorageAccessStatus()
  }

  fun requestStorageAccessPromptManually() {
    val storage = storageAccessManager ?: return
    if (storage.hasExistingStoragePermission()) {
      // Already granted — preserve existing permission and never overwrite.
      _statusBanner.value =
        "Storage & file access already granted (${storage.status.value.grantedFolderName ?: "Device Folder"})."
      return
    }
    _showStoragePermissionPrompt.value = true
  }

  fun dismissStoragePermissionPrompt(userDeclined: Boolean) {
    _showStoragePermissionPrompt.value = false
    if (userDeclined) {
      storageAccessManager?.recordUserDeclined()
    }
  }

  fun onStorageTreePermissionResult(uri: Uri?) {
    _showStoragePermissionPrompt.value = false
    val storage = storageAccessManager ?: return
    when (storage.registerGrantedFolderUri(uri, allowOverwrite = false)) {
      StorageGrantOutcome.ALREADY_EXISTS_PRESERVED -> {
        _statusBanner.value = "Existing storage & file access permission preserved."
      }
      StorageGrantOutcome.GRANTED -> {
        val folderName = storage.status.value.grantedFolderName ?: "Device Folder"
        _statusBanner.value = "Storage & file access enabled for \"$folderName\"."
      }
      StorageGrantOutcome.CANCELLED_OR_FAILED -> {
        if (uri != null) {
          _statusBanner.value = "Could not persist folder access. One-time file picking stays ready."
        }
      }
    }
  }

  fun importFromConnectedStorageFolder() {
    val storage = storageAccessManager ?: return
    if (!storage.hasExistingStoragePermission()) {
      requestStorageAccessPromptManually()
      return
    }
    viewModelScope.launch {
      _busyMessage.value = "Checking connected folder..."
      _isBusy.value = true
      try {
        val folderDocs = withContext(Dispatchers.IO) { storage.listDocumentsInGrantedFolder() }
        val existingNames = pdfs.value.map { it.displayName.lowercase() }.toSet()
        val toImport = folderDocs.filter { it.displayName.lowercase() !in existingNames }.take(20)
        var importedCount = 0
        withContext(Dispatchers.IO) {
          toImport.forEach { item ->
            runCatching {
              pdfRepository.importDocument(item.documentUri)
              importedCount++
            }
          }
        }
        _statusBanner.value =
          if (importedCount > 0) {
            "Imported $importedCount document${if (importedCount == 1) "" else "s"} from connected folder."
          } else {
            "Connected folder is up to date — no existing files overwritten."
          }
      } finally {
        _isBusy.value = false
      }
    }
  }

  private fun syncAnnouncementTopicSubscription() {
    val updatesEnabled =
      notificationManager?.preferencesStore?.state?.value?.appUpdatesEnabled ?: true
    fcmTopicManager?.syncSubscription(
      updatesEnabled = updatesEnabled,
    )
  }

  fun onSystemNotificationPermissionResult(
    granted: Boolean,
    shouldShowRationale: Boolean = false,
  ) {
    _showNotificationPermissionPrompt.value = false
    permissionDialogActiveOrJustHandled = true
    latestShouldShowRationale = if (granted) false else shouldShowRationale
    notificationManager?.preferencesStore?.recordSystemPermissionOutcome(granted)
    permissionsManager?.refreshAll()
    val updated = refreshNotificationPermissionStatus(latestShouldShowRationale)
    syncAnnouncementTopicSubscription()
    _statusBanner.value =
      when {
        granted && updated.canPostSystemNotifications ->
          "Notifications enabled for PDF tasks & updates."
        granted && !updated.areOsNotificationsEnabled ->
          "Permission granted, but Android notifications are turned off in System Settings."
        else ->
          "Notifications stay off. Your In-App Notification Center will still keep task updates."
      }
    maybeOfferDefaultReaderAfterNotificationFlow()
  }

  fun openAndroidNotificationSettings() {
    NotificationPermissionHelper.openSystemNotificationSettings(appContext)
  }

  fun setNotificationSetting(group: NotificationSettingGroup, enabled: Boolean) {
    notificationManager?.preferencesStore?.setSettingGroupEnabled(group, enabled)
    syncAnnouncementTopicSubscription()
  }

  fun markNotificationRead(id: Long) {
    viewModelScope.launch { notificationManager?.markAsRead(id) }
  }

  fun markAllNotificationsRead() {
    viewModelScope.launch { notificationManager?.markAllAsRead() }
  }

  fun deleteNotification(id: Long) {
    viewModelScope.launch { notificationManager?.deleteNotification(id) }
  }

  fun clearAllNotifications() {
    viewModelScope.launch { notificationManager?.clearAllNotifications() }
  }

  fun notifyExternalOcrComplete(summary: String) {
    notificationManager?.notifyOcrComplete(
      title = "Photo OCR Complete",
      summary = summary,
      destination = NotificationDestinationType.PHOTO_OCR,
    )
    onMeaningfulTaskCompleted()
  }

  fun notifyExternalExportComplete(fileName: String) {
    notificationManager?.notifyExportComplete(
      fileName = fileName,
      detail = "Exported document ready to open or share.",
      destination = NotificationDestinationType.FILES,
    )
    onMeaningfulTaskCompleted()
  }

  fun initializeConsentAndAds(activity: Activity, forceRetry: Boolean = false) {
    consentManager.gatherConsent(
      activity = activity,
      forceRetry = forceRetry,
      onConsentBlockedOrFailed = { errorMsg ->
        if (!consentManager.uiState.value.canRequestAds && !errorMsg.isNullOrBlank()) {
          rewardedAdManager.onConsentError(errorMsg)
        }
      },
      onConsentReadyToRequestAds = { useNpa ->
        rewardedAdManager.initializeAndLoadIfAllowed(
          canRequestAds = true,
          useNonPersonalizedOnly = useNpa,
          manualRetry = forceRetry,
        )
      },
    )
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
    if (theme.isFreeDefault || theme.id in unlockedThemes.value) {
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
    val isUnlocked = theme.isFreeDefault || theme.id in unlockedThemes.value
    if (isUnlocked) {
      ThemeFontPrefs.setActiveTheme(appContext, theme)
      applyDarkOverrideAndBg(darkMode = darkMode, bgConfig = bgConfig)
      _statusBanner.value = "Applied ${theme.displayName} theme"
    } else {
      requestUnlockTarget(RewardUnlockTarget.Theme(theme))
    }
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
            UriBoundaryValidator.requireExternalImportUri(appContext, uri)
            permissionsManager?.tryPersistOpenedUri(uri, writeable = false)
            appContext.contentResolver.openInputStream(uri)?.use { stream ->
              val bytes =
                try {
                  com.example.security.OfficeArchiveSecurity.readStreamWithLimit(
                    stream,
                    64L * 1024L,
                    "theme file",
                  )
                } catch (_: com.example.security.OfficeArchiveSecurity.UnsafeArchiveException) {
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
    ThemeFontPrefs.setActiveFont(appContext, font)
    _statusBanner.value = "Applied font: ${font.displayName}"
  }

  fun requestEarnCreditsAd() {
    val amount = CreditCostConfig.creditsPerRewardedAd(appContext)
    requestUnlockTarget(RewardUnlockTarget.WalletCredits(amount))
  }

  @Suppress("UNUSED_PARAMETER")
  fun requestRewardPrompt(rewardType: RewardType) {
    requestEarnCreditsAd()
  }

  fun onRewardsCenterEntered(activity: Activity? = null) {
    if (!isOnlineNow()) return
    val state = consentState.value
    if (state.canRequestAds) {
      if (!rewardedAdManager.isAdReady()) {
        rewardedAdManager.initializeAndLoadIfAllowed(
          canRequestAds = true,
          useNonPersonalizedOnly = state.useNonPersonalizedOnly,
          manualRetry = false,
        )
      }
    } else if (activity != null) {
      initializeConsentAndAds(activity, forceRetry = false)
    }
  }

  fun requestUnlockTarget(target: RewardUnlockTarget) {
    if (!isOnlineNow()) {
      _pendingUnlockTarget.value = null
      _statusBanner.value =
        "Internet connection required to claim rewards. Your PDF tools still work offline."
      return
    }
    _pendingUnlockTarget.value = target
    val loadState = rewardedAdManager.loadState.value
    if (loadState is AdLoadState.Idle && consentState.value.canRequestAds) {
      rewardedAdManager.initializeAndLoadIfAllowed(
        canRequestAds = true,
        useNonPersonalizedOnly = consentState.value.useNonPersonalizedOnly,
        manualRetry = false,
      )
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
    if (!isOnlineNow()) {
      _statusBanner.value = "Internet connection required to retry loading advertisements."
      return
    }
    val state = consentManager.uiState.value
    if (state.canRequestAds) {
      rewardedAdManager.initializeAndLoadIfAllowed(
        canRequestAds = true,
        useNonPersonalizedOnly = state.useNonPersonalizedOnly,
        manualRetry = true,
      )
    } else if (activity != null) {
      initializeConsentAndAds(activity, forceRetry = true)
    } else {
      _statusBanner.value = "Consent is required before requesting rewarded ads."
    }
  }

  fun clearAdDisplayState() {
    rewardedAdManager.clearDisplayState()
  }

  fun openSupportKori(context: Context): SupportKoriLaunchResult {
    val result =
      supportKoriLauncher.openSupportPage(
        context = context,
        uri = Uri.parse(SupportKoriLauncher.SUPPORT_KORI_URL),
      )
    when (result) {
      is SupportKoriLaunchResult.Launched -> {
        pendingSupportKoriVisit = true
      }
      is SupportKoriLaunchResult.BrowserUnavailable -> {
        pendingSupportKoriVisit = false
        _statusBanner.value = result.reason
      }
      is SupportKoriLaunchResult.BlockedUnsafeUrl -> {
        pendingSupportKoriVisit = false
        _statusBanner.value = "Blocked unsafe support URL."
      }
    }
    return result
  }

  fun onHostResumed(shouldShowRationale: Boolean = latestShouldShowRationale) {
    val canPost = NotificationPermissionHelper.canPostSystemNotifications(appContext)
    notificationManager?.preferencesStore?.syncWithSystemPermissionState(canPost)
    permissionsManager?.refreshAll()
    storageAccessManager?.refreshStatus()
    refreshNotificationPermissionStatus(shouldShowRationale)
    if (pendingDefaultSelectionFlowReturn) {
      onDefaultPdfSelectionFlowReturned()
    } else {
      refreshDefaultPdfReaderStatus()
    }
    syncAnnouncementTopicSubscription()
    if (pendingSupportKoriVisit) {
      pendingSupportKoriVisit = false
      _showSupportWelcomeBackDialog.value = true
    }
  }

  fun dismissSupportWelcomeBackDialog() {
    _showSupportWelcomeBackDialog.value = false
  }

  fun clearStatusBanner() {
    _statusBanner.value = null
  }

  fun dismissToolResultModal() {
    _toolResultModal.value = null
    if (pendingEngagementEvaluationAfterModal) {
      pendingEngagementEvaluationAfterModal = false
      evaluateEngagementAfterTask()
    }
  }

  // ===========================================================================
  // IMMEDIATE-EXECUTION PDF FEATURES (100% On-Device, Online & Offline)
  // ===========================================================================

  fun importPdf(uri: Uri, openAfter: Boolean = true) {
    runTaskImmediate("Importing document") {
      UriBoundaryValidator.requireExternalImportUri(appContext, uri)
      permissionsManager?.tryPersistOpenedUri(uri, writeable = false)
      val saved = pdfRepository.importDocument(uri)
      val format = DocumentFormat.fromManagedEntity(saved)
      if (openAfter) {
        _pendingViewerNav.value =
          PendingViewerNavigation(
            pdfId = saved.id,
            mode = ViewerLaunchMode.VIEW,
            isUniversalDocument = !format.isPdf,
          )
      }
      "Imported \"${saved.displayName}\" (${format.shortBadge})"
    }
  }

  fun importInternalSignedPdf(signedFile: File) {
    runTaskImmediate("Saving signed PDF copy") {
      val allowedCacheSigned = File(appContext.cacheDir, "signed_exports")
      val isKnownInternal =
        UriBoundaryValidator.isWithinDirectory(signedFile, allowedCacheSigned) ||
          UriBoundaryValidator.isWithinDirectory(signedFile, appContext.filesDir)
      require(isKnownInternal && signedFile.exists()) {
        "Signed PDF file could not be verified."
      }
      val savedFile = pdfEngine.saveAsCopy(signedFile, signedFile.nameWithoutExtension)
      val saved = pdfRepository.registerFile(savedFile)
      _pendingViewerNav.value =
        PendingViewerNavigation(
          pdfId = saved.id,
          mode = ViewerLaunchMode.VIEW,
          isUniversalDocument = false,
        )
      "Opened \"${saved.displayName}\" (PDF)"
    }
  }

  fun rejectBlockedExternalImport() {
    _statusBanner.value = "Cannot open files from internal app storage."
  }

  fun openExternalPdfUri(uri: Uri) {
    openExternalDocumentUris(listOf(uri))
  }

  fun openExternalDocumentUris(uris: List<Uri>) {
    if (uris.isEmpty()) return
    runTaskImmediate("Opening document") {
      var firstOpened: Pair<ManagedPdfEntity, DocumentFormat>? = null
      var importedCount = 0
      var lastError: String? = null
      uris.forEach { uri ->
        val result =
          runCatching {
            UriBoundaryValidator.requireExternalImportUri(appContext, uri)
            permissionsManager?.tryPersistOpenedUri(uri, writeable = false)
            pdfRepository.importDocument(uri)
          }
        result
          .onSuccess { saved ->
            importedCount++
            if (firstOpened == null) {
              firstOpened = saved to DocumentFormat.fromManagedEntity(saved)
            }
          }
          .onFailure { err ->
            lastError = err.localizedMessage ?: "Unsupported or unreadable file."
          }
      }
      val primary = firstOpened
      if (primary == null) {
        throw IllegalArgumentException(lastError ?: "Selected file format is not supported.")
      }
      _pendingViewerNav.value =
        PendingViewerNavigation(
          pdfId = primary.first.id,
          mode = ViewerLaunchMode.VIEW,
          isUniversalDocument = !primary.second.isPdf,
        )
      if (importedCount > 1) {
        "Imported $importedCount documents; opened \"${primary.first.displayName}\""
      } else {
        "Opened \"${primary.first.displayName}\" (${primary.second.shortBadge})"
      }
    }
  }

  suspend fun ensurePdfReadable(doc: ManagedPdfEntity): ManagedPdfEntity? =
    pdfRepository.ensureDocumentFileAvailable(doc)

  private suspend fun requireAvailableDocument(doc: ManagedPdfEntity): ManagedPdfEntity =
    pdfRepository.ensureDocumentFileAvailable(doc)
      ?: throw IllegalStateException(
        "\"${doc.displayName}\" was moved, deleted, or is no longer accessible. Please select the file again."
      )

  fun convertDocumentToPdf(doc: ManagedPdfEntity, backgroundIfLarge: Boolean = false) {
    viewModelScope.launch {
      val resolved =
        withContext(Dispatchers.IO) { pdfRepository.ensureDocumentFileAvailable(doc) }
      if (resolved == null) {
        val msg = "\"${doc.displayName}\" was moved or deleted from storage. Re-import the file to continue."
        _statusBanner.value = msg
        notificationManager?.notifyProcessingError("Convert to PDF", msg)
        return@launch
      }
      val file = File(resolved.filePath)
      if (backgroundIfLarge && file.length() > 512_000L) {
        BackgroundDocumentWorkScheduler.enqueueConversionToPdf(appContext, resolved.id)
        _statusBanner.value = "Converting \"${resolved.displayName}\" in background…"
        return@launch
      }
      runTaskImmediate("Converting to PDF") {
        val converted = pdfRepository.convertDocumentToPdf(resolved)
        _pendingViewerNav.value = PendingViewerNavigation(converted.id, ViewerLaunchMode.VIEW, false)
        notificationManager?.notifyConversionComplete(
          title = "PDF Conversion Complete",
          message = "Converted \"${resolved.displayName}\" to \"${converted.displayName}\" (${converted.pageCount} page(s)).",
          pdfId = converted.id,
          filePath = converted.filePath,
        )
        onMeaningfulTaskCompleted()
        "Converted to \"${converted.displayName}\""
      }
    }
  }

  fun toggleFavorite(doc: ManagedPdfEntity) {
    viewModelScope.launch {
      runCatching { pdfRepository.toggleFavorite(doc) }
    }
  }

  fun markDocumentOpened(docId: Long) {
    viewModelScope.launch {
      runCatching { pdfRepository.markDocumentOpened(docId) }
    }
  }

  fun refreshDocumentStats(doc: ManagedPdfEntity) {
    viewModelScope.launch {
      runCatching { pdfRepository.refreshDocumentFileStats(doc) }
    }
  }

  fun registerConvertedCopy(file: File, format: DocumentFormat, openAfter: Boolean = true) {
    runTaskImmediate("Saving ${format.shortBadge} copy") {
      val saved = pdfRepository.registerDocumentFile(file, format)
      if (openAfter) {
        _pendingViewerNav.value =
          PendingViewerNavigation(saved.id, ViewerLaunchMode.VIEW, !format.isPdf)
      }
      "Saved \"${saved.displayName}\""
    }
  }

  fun saveFileAsToUri(
    sourceFile: File,
    destinationUri: Uri,
    format: DocumentFormat,
  ) {
    runTaskImmediate("Saving ${sourceFile.name}") {
      val result =
        permissionsManager?.saveDocumentToUriSafely(sourceFile, destinationUri)
          ?: storageAccessManager?.copyFileToDestinationUri(sourceFile, destinationUri)
          ?: run {
            pdfEngine.copyFileToUri(sourceFile, destinationUri)
            SaveUriResult.Success(sourceFile.length())
          }
      when (result) {
        is SaveUriResult.Success -> {
          notificationManager?.notifyExportComplete(
            fileName = sourceFile.name,
            detail = "Saved a copy to your chosen storage location.",
            filePath = sourceFile.absolutePath,
            mimeType = format.primaryMimeType,
          )
          onMeaningfulTaskCompleted()
          "Saved \"${sourceFile.name}\" successfully"
        }
        is SaveUriResult.PermissionDenied -> throw SecurityException(result.message)
        is SaveUriResult.SourceMissing -> throw IllegalStateException(result.message)
        is SaveUriResult.WriteFailed -> throw IllegalStateException(result.message)
      }
    }
  }

  fun saveExportedPdfToLibrary(builtFile: File, desiredName: String) {
    viewModelScope.launch {
      runCatching {
        val saved = pdfRepository.saveBuiltFileToLibrary(builtFile, desiredName)
        _statusBanner.value = "Saved \"${saved.displayName}\" to library"
        notificationManager?.notifyExportComplete(
          fileName = saved.displayName,
          detail = "Saved OCR PDF copy to Pocket PDF library (${saved.pageCount} page(s)).",
          pdfId = saved.id,
        )
        onMeaningfulTaskCompleted()
      }.onFailure { err ->
        _statusBanner.value = err.message ?: "Could not save exported PDF copy."
      }
    }
  }

  fun openDirectPdfInViewer(uri: Uri, mode: ViewerLaunchMode) {
    runTaskImmediate("Opening PDF") {
      UriBoundaryValidator.requireExternalImportUri(appContext, uri)
      permissionsManager?.tryPersistOpenedUri(uri, writeable = false)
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
      uris.forEach {
        UriBoundaryValidator.requireExternalImportUri(appContext, it)
        permissionsManager?.tryPersistOpenedUri(it, writeable = false)
      }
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
    if (UriBoundaryValidator.isPrivateInternalFileUri(appContext, uri)) {
      rejectBlockedExternalImport()
      return
    }
    permissionsManager?.tryPersistOpenedUri(uri, writeable = false)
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
          notificationManager?.notifyConversionComplete(
            title = "PDF to JPG Complete",
            message = "Exported ${jpgs.size} JPG page(s) from \"${file.name}\".",
            destination = NotificationDestinationType.FILES,
            dedupSuffix = "jpg_${file.name}_${jpgs.size}",
          )
          onMeaningfulTaskCompleted()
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
          notificationManager?.notifyConversionComplete(
            title = "PDF to Word Complete",
            message = "Converted \"${file.name}\" to ${docx.name}.",
            destination = NotificationDestinationType.FILES,
            dedupSuffix = "pdf2docx_${docx.name}",
          )
          onMeaningfulTaskCompleted()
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
          notificationManager?.notifyConversionComplete(
            title = "PDF to PPT Complete",
            message = "Converted \"${file.name}\" to ${pptx.name}.",
            destination = NotificationDestinationType.FILES,
            dedupSuffix = "pdf2ppt_${pptx.name}",
          )
          onMeaningfulTaskCompleted()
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
          notificationManager?.notifyOcrComplete(
            title = "Page OCR Complete",
            summary = "Extracted offline text from \"${file.name}\" (Page 1).",
            destination = NotificationDestinationType.PHOTO_OCR,
            dedupSuffix = "ocr_uri_${file.name}",
          )
          onMeaningfulTaskCompleted()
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
    val summary =
      if (report.retainedOriginal) "Already optimized."
      else "Saved ${report.savedPercent}% (${(report.compressedBytes / 1024L).coerceAtLeast(1L)} KB)."
    notificationManager?.notifyCompressionComplete(
      fileName = saved.displayName,
      summary = summary,
      pdfId = saved.id,
    )
    onMeaningfulTaskCompleted()
    return saved to report
  }

  suspend fun executeDirectSplit(
    file: File,
    startPage: Int,
    endPage: Int,
    outputName: String,
  ): ManagedPdfEntity {
    val split = pdfEngine.splitPdf(file, startPage, endPage, outputName)
    val saved = pdfRepository.registerFile(split)
    notificationManager?.notifyConversionComplete(
      title = "PDF Split Complete",
      message = "Extracted pages $startPage–$endPage into \"${saved.displayName}\".",
      pdfId = saved.id,
    )
    onMeaningfulTaskCompleted()
    return saved
  }

  suspend fun executeDirectMerge(files: List<File>, outputName: String): ManagedPdfEntity {
    val merged = pdfEngine.mergePdfs(files, outputName)
    val saved = pdfRepository.registerFile(merged)
    notificationManager?.notifyConversionComplete(
      title = "PDF Merge Complete",
      message = "Merged ${files.size} PDFs into \"${saved.displayName}\" (${saved.pageCount} pages).",
      pdfId = saved.id,
    )
    onMeaningfulTaskCompleted()
    return saved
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
      notificationManager?.notifyConversionComplete(
        title = if (enhanceScan) "Smart Scan PDF Ready" else "Image to PDF Complete",
        message = "Created \"${saved.displayName}\" (${saved.pageCount} pages).",
        pdfId = saved.id,
      )
      onMeaningfulTaskCompleted()
      "Saved \"${saved.displayName}\" (${saved.pageCount} pages)"
    }
  }

  suspend fun getImageProjectForPdf(pdf: ManagedPdfEntity): com.example.pdf.ImageProjectRecord? =
    pdfRepository.getImageProjectForPdf(pdf)

  suspend fun getImageProjectById(projectId: String): com.example.pdf.ImageProjectRecord? =
    pdfRepository.getImageProjectById(projectId)

  fun toEditableImages(record: com.example.pdf.ImageProjectRecord): List<EditablePdfImage> =
    com.example.pdf.ImageToPdfProjectStore(appContext).toEditableImages(record)

  fun toImageToPdfSettings(record: com.example.pdf.ImageProjectRecord): ImageToPdfSettings =
    com.example.pdf.ImageToPdfProjectStore(appContext).toSettings(record)

  fun createAdvancedPdfFromImages(
    items: List<EditablePdfImage>,
    settings: ImageToPdfSettings,
    existingProjectId: String? = null,
    overwriteTargetPdf: ManagedPdfEntity? = null,
    onCompleted: (ManagedPdfEntity) -> Unit = {},
  ) {
    if (items.isEmpty()) return
    val isUpdate = overwriteTargetPdf != null
    runTaskImmediate(
      if (isUpdate) "Updating PDF (${items.size} image(s))"
      else "Converting ${items.size} image(s) to PDF"
    ) {
      val saved =
        pdfRepository.createAdvancedPdfFromImages(
          items = items,
          settings = settings,
          existingProjectId = existingProjectId,
          overwriteTargetPdf = overwriteTargetPdf,
        )
      onCompleted(saved)
      if (!isUpdate) {
        _pendingViewerNav.value = PendingViewerNavigation(saved.id)
      }
      notificationManager?.notifyConversionComplete(
        title = if (isUpdate) "Image PDF Updated" else "Image to PDF Complete",
        message =
          if (isUpdate) "Updated \"${saved.displayName}\" (${saved.pageCount} pages)."
          else "Created \"${saved.displayName}\" (${saved.pageCount} pages).",
        pdfId = saved.id,
      )
      onMeaningfulTaskCompleted()
      if (isUpdate) "Updated \"${saved.displayName}\" (${saved.pageCount} pages)"
      else "Created \"${saved.displayName}\" (${saved.pageCount} pages)"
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
      notificationManager?.notifyConversionComplete(
        title = "ID Card PDF Complete",
        message = "Created \"${saved.displayName}\".",
        pdfId = saved.id,
      )
      onMeaningfulTaskCompleted()
      "Created ID Card PDF \"${saved.displayName}\""
    }
  }

  fun convertDocxToPdf(uri: Uri, openAfter: Boolean = true) {
    runTaskImmediate("Converting DOCX to PDF") {
      UriBoundaryValidator.requireExternalImportUri(appContext, uri)
      permissionsManager?.tryPersistOpenedUri(uri, writeable = false)
      val saved = pdfRepository.convertDocxToPdf(uri)
      if (openAfter) _pendingViewerNav.value = PendingViewerNavigation(saved.id)
      notificationManager?.notifyConversionComplete(
        title = "DOCX to PDF Complete",
        message = "Converted Word document to \"${saved.displayName}\" (${saved.pageCount} pages).",
        pdfId = saved.id,
      )
      onMeaningfulTaskCompleted()
      "Converted Word document to \"${saved.displayName}\" (${saved.pageCount} pages)"
    }
  }

  fun convertPptxToPdf(uri: Uri, openAfter: Boolean = true) {
    runTaskImmediate("Converting PPT to PDF") {
      UriBoundaryValidator.requireExternalImportUri(appContext, uri)
      permissionsManager?.tryPersistOpenedUri(uri, writeable = false)
      val saved = pdfRepository.convertPptxToPdf(uri)
      if (openAfter) _pendingViewerNav.value = PendingViewerNavigation(saved.id)
      notificationManager?.notifyConversionComplete(
        title = "PPT to PDF Complete",
        message = "Converted slides to \"${saved.displayName}\" (${saved.pageCount} pages).",
        pdfId = saved.id,
      )
      onMeaningfulTaskCompleted()
      "Converted slides to \"${saved.displayName}\" (${saved.pageCount} pages)"
    }
  }

  fun compressPdf(
    pdf: ManagedPdfEntity,
    quality: CompressionQuality = CompressionQuality.MEDIUM,
  ) {
    runTaskImmediate("Compressing PDF (${quality.label})") {
      val available = requireAvailableDocument(pdf)
      val (saved, report) = pdfRepository.compressPdf(available, quality)
      val origKb = (report.originalBytes / 1024L).coerceAtLeast(1L)
      val newKb = (report.compressedBytes / 1024L).coerceAtLeast(1L)
      val summary =
        if (report.retainedOriginal) {
          "Already optimized (${origKb} KB)."
        } else {
          val savedKb = (report.savedBytes / 1024L).coerceAtLeast(1L)
          "${origKb} KB → ${newKb} KB (Saved ${savedKb} KB / ${report.savedPercent}%)"
        }
      notificationManager?.notifyCompressionComplete(
        fileName = saved.displayName,
        summary = summary,
        pdfId = saved.id,
      )
      onMeaningfulTaskCompleted()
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
      val available = requireAvailableDocument(pdf)
      val jpgFiles = pdfEngine.exportPagesAsJpgs(File(available.filePath))
      _toolResultModal.value =
        ToolResultModal.ExportedFiles(
          title = "PDF to JPG Complete",
          subtitle = "${jpgFiles.size} JPG images saved locally for \"${available.displayName}\".",
          files = jpgFiles,
          mimeType = "image/jpeg",
        )
      notificationManager?.notifyConversionComplete(
        title = "PDF to JPG Complete",
        message = "Exported ${jpgFiles.size} JPG image(s) for \"${available.displayName}\".",
        pdfId = available.id,
      )
      onMeaningfulTaskCompleted()
      "Exported ${jpgFiles.size} JPG page(s)"
    }
  }

  fun convertPdfToWord(pdf: ManagedPdfEntity) {
    runTaskImmediate("Converting PDF to Word (.docx)") {
      val available = requireAvailableDocument(pdf)
      val docx = pdfEngine.convertPdfToDocx(File(available.filePath))
      _toolResultModal.value =
        ToolResultModal.ExportedFiles(
          title = "PDF to Word Complete",
          subtitle = "Editable Word (.docx) document ready to save or share.",
          files = listOf(docx),
          mimeType = "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        )
      notificationManager?.notifyConversionComplete(
        title = "PDF to Word Complete",
        message = "Converted \"${available.displayName}\" to ${docx.name}.",
        pdfId = available.id,
        destination = NotificationDestinationType.FILES,
      )
      onMeaningfulTaskCompleted()
      "Converted \"${available.displayName}\" to ${docx.name}"
    }
  }

  fun convertPdfToPpt(pdf: ManagedPdfEntity) {
    runTaskImmediate("Converting PDF to PPT (.pptx)") {
      val available = requireAvailableDocument(pdf)
      val pptx = pdfEngine.convertPdfToPptx(File(available.filePath))
      _toolResultModal.value =
        ToolResultModal.ExportedFiles(
          title = "PDF to PPT Complete",
          subtitle = "PowerPoint (.pptx) presentation ready to save or share.",
          files = listOf(pptx),
          mimeType = "application/vnd.openxmlformats-officedocument.presentationml.presentation",
        )
      notificationManager?.notifyConversionComplete(
        title = "PDF to PPT Complete",
        message = "Converted \"${available.displayName}\" to ${pptx.name}.",
        pdfId = available.id,
        destination = NotificationDestinationType.FILES,
      )
      onMeaningfulTaskCompleted()
      "Converted \"${available.displayName}\" to ${pptx.name}"
    }
  }

  fun lockPdf(pdf: ManagedPdfEntity, password: String) {
    runTaskImmediate("Locking PDF") {
      val available = requireAvailableDocument(pdf)
      val saved = pdfRepository.lockPdf(available, password)
      "Locked copy saved as \"${saved.displayName}\""
    }
  }

  fun unlockPdf(pdf: ManagedPdfEntity, password: String) {
    runTaskImmediate("Unlocking PDF") {
      val available = requireAvailableDocument(pdf)
      val saved = pdfRepository.unlockPdf(available, password)
      _pendingViewerNav.value = PendingViewerNavigation(saved.id)
      "Unlocked copy saved as \"${saved.displayName}\""
    }
  }

  fun printPdf(activity: Activity, pdf: ManagedPdfEntity) {
    viewModelScope.launch {
      val resolved = withContext(Dispatchers.IO) { pdfRepository.ensureDocumentFileAvailable(pdf) }
      if (resolved == null) {
        _statusBanner.value = "\"${pdf.displayName}\" was moved or deleted from storage."
        return@launch
      }
      PdfPrintHelper.printPdf(activity, File(resolved.filePath), resolved.displayName)
    }
  }

  fun mergePdfs(selected: List<ManagedPdfEntity>, outputName: String) {
    if (selected.size < 2) {
      _statusBanner.value = "Select at least 2 PDFs to merge."
      return
    }
    runTaskImmediate("Merging PDFs") {
      val resolvedList = selected.map { requireAvailableDocument(it) }
      val saved = pdfRepository.mergePdfs(resolvedList, outputName)
      _pendingViewerNav.value = PendingViewerNavigation(saved.id)
      notificationManager?.notifyConversionComplete(
        title = "PDF Merge Complete",
        message = "Merged ${resolvedList.size} PDFs into \"${saved.displayName}\" (${saved.pageCount} pages).",
        pdfId = saved.id,
      )
      onMeaningfulTaskCompleted()
      "Merged into \"${saved.displayName}\" (${saved.pageCount} pages)"
    }
  }

  fun splitPdf(pdf: ManagedPdfEntity, startPage: Int, endPage: Int, outputName: String) {
    runTaskImmediate("Splitting PDF") {
      val available = requireAvailableDocument(pdf)
      val saved = pdfRepository.splitPdf(available, startPage, endPage, outputName)
      notificationManager?.notifyConversionComplete(
        title = "PDF Split Complete",
        message = "Extracted pages $startPage–$endPage into \"${saved.displayName}\".",
        pdfId = saved.id,
      )
      onMeaningfulTaskCompleted()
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
    widthFraction: Float = 0.28f,
    rotationDegrees: Float = 0f,
  ) {
    runTaskImmediate("Applying signature") {
      pdfRepository.applySignature(
        pdf = pdf,
        pageIndex = pageIndex,
        signatureBitmap = signatureBitmap,
        normX = normX,
        normY = normY,
        widthFraction = widthFraction,
        rotationDegrees = rotationDegrees,
      )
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
      val available = requireAvailableDocument(pdf)
      val copy = pdfRepository.savePdfAsCopy(available, newDisplayName)
      _pendingViewerNav.value = PendingViewerNavigation(copy.id)
      notificationManager?.notifyExportComplete(
        fileName = copy.displayName,
        detail = "Saved copy (${copy.pageCount} pages).",
        pdfId = copy.id,
      )
      onMeaningfulTaskCompleted()
      "Saved copy as \"${copy.displayName}\" (original preserved)"
    }
  }

  suspend fun searchPdf(pdf: ManagedPdfEntity, query: String): List<PdfSearchMatch> =
    runCatching {
      val available = ensurePdfReadable(pdf) ?: return@runCatching emptyList()
      pdfEngine.searchTextInPdf(File(available.filePath), query)
    }.getOrDefault(emptyList())

  fun extractSinglePageOcr(pdf: ManagedPdfEntity, pageIndex: Int) {
    runTaskImmediate("Extracting text offline") {
      val available = requireAvailableDocument(pdf)
      val text = pdfEngine.extractTextOffline(File(available.filePath), pageIndex)
      _toolResultModal.value =
        ToolResultModal.TextOutput(
          title = "OCR Text — ${available.displayName} (Page ${pageIndex + 1})",
          content = text,
        )
      notificationManager?.notifyOcrComplete(
        title = "OCR Complete",
        summary = "Extracted text from \"${available.displayName}\" (Page ${pageIndex + 1}).",
        destination = NotificationDestinationType.PDF_VIEWER,
        pdfId = available.id,
      )
      onMeaningfulTaskCompleted()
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
      notificationManager?.notifyOcrComplete(
        title = "Image OCR Complete",
        summary = "Extracted readable text offline from your document photo.",
        destination = NotificationDestinationType.PHOTO_OCR,
        dedupSuffix = "img_ocr_${uri.lastPathSegment ?: "scan"}",
      )
      onMeaningfulTaskCompleted()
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
    viewModelScope.launch {
      val resolved = withContext(Dispatchers.IO) { pdfRepository.ensureDocumentFileAvailable(pdf) }
      if (resolved == null) {
        _statusBanner.value = "\"${pdf.displayName}\" was moved or deleted from storage."
        return@launch
      }
      exportFileToUri(File(resolved.filePath), resolved.displayName, destinationUri, pdfId = resolved.id)
    }
  }

  fun exportFileToUri(
    sourceFile: File,
    displayName: String,
    destinationUri: Uri,
    pdfId: Long? = null,
    mimeType: String = "application/pdf",
  ) {
    runTaskImmediate("Exporting $displayName") {
      val saveRes = permissionsManager?.saveDocumentToUriSafely(sourceFile, destinationUri)
      when (saveRes) {
        is SaveUriResult.PermissionDenied -> throw SecurityException(saveRes.message)
        is SaveUriResult.SourceMissing -> throw IllegalStateException(saveRes.message)
        is SaveUriResult.WriteFailed -> throw IllegalStateException(saveRes.message)
        is SaveUriResult.Success, null -> {
          if (saveRes == null) {
            pdfEngine.copyFileToUri(sourceFile, destinationUri)
          }
        }
      }
      notificationManager?.notifyExportComplete(
        fileName = displayName,
        detail = "Saved a copy to device storage.",
        pdfId = pdfId,
        filePath = sourceFile.absolutePath,
        mimeType = mimeType,
      )
      onMeaningfulTaskCompleted()
      "Exported \"$displayName\" successfully"
    }
  }

  suspend fun renderPage(pdf: ManagedPdfEntity, pageIndex: Int, widthPx: Int = 1440): Bitmap? {
    val available = ensurePdfReadable(pdf) ?: return null
    return pdfEngine.renderPageBitmap(File(available.filePath), pageIndex, widthPx)
  }

  suspend fun renderThumbnail(pdf: ManagedPdfEntity): Bitmap? {
    val available = ensurePdfReadable(pdf) ?: return null
    return pdfEngine.renderThumbnailBitmap(File(available.filePath), available.modifiedAtMs)
  }

  suspend fun isPdfEncrypted(pdf: ManagedPdfEntity): Boolean {
    val available = ensurePdfReadable(pdf) ?: return false
    return pdfEngine.isPdfEncrypted(File(available.filePath))
  }

  suspend fun extractSelectablePageAnalysis(
    pdf: ManagedPdfEntity,
    pageIndex: Int,
  ): com.example.pdf.PdfContentTextEditor.PageInspectionResult {
    val available = ensurePdfReadable(pdf)
      ?: return com.example.pdf.PdfContentTextEditor.PageInspectionResult(
        spans = emptyList(),
        analysis = com.example.pdf.PdfPageTextAnalysis(
          classification = com.example.pdf.PageTextClassification.BLANK_OR_EMPTY,
          totalSpanCount = 0,
          directlyEditableCount = 0,
          imageCount = 0,
          formXObjectCount = 0,
          hasEncodingWarnings = false,
          statusMessage = "PDF file is unavailable.",
        ),
      )
    return pdfEngine.inspectPageTextSpans(File(available.filePath), pageIndex)
  }

  suspend fun recognizeScannedPageWords(
    pdf: ManagedPdfEntity,
    pageIndex: Int,
  ): List<com.example.pdf.PdfWordBox> {
    val available = ensurePdfReadable(pdf) ?: return emptyList()
    return pdfEngine.recognizeScannedPageWords(File(available.filePath), pageIndex)
  }

  // ===========================================================================
  // CREDIT-BASED BATCH WORKFLOWS (Unified Wallet with Dedup & Pre-Failure Refund)
  // ===========================================================================

  fun tryRunBatchOcr(selected: List<ManagedPdfEntity>) {
    if (selected.isEmpty()) {
      _statusBanner.value = "Select at least 1 PDF for Batch OCR."
      return
    }
    runCreditProtectedBatchTask(
      feature = CreditFeature.BATCH_OCR,
      busyLabel = "Running Batch OCR",
    ) {
      val resolved = selected.map { requireAvailableDocument(it) }
      val sb = StringBuilder()
      resolved.forEach { pdf ->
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
          title = "Batch OCR Output (${resolved.size} documents)",
          content = sb.toString().trim(),
        )
      notificationManager?.notifyOcrComplete(
        title = "Batch OCR Complete",
        summary = "Extracted text from ${resolved.size} PDF document(s).",
        destination = NotificationDestinationType.FILES,
        dedupSuffix = "batch_ocr_${resolved.size}",
      )
      onMeaningfulTaskCompleted()
      "Batch OCR completed for ${resolved.size} documents"
    }
  }

  fun tryRunBatchPdfToPng(selected: List<ManagedPdfEntity>) {
    if (selected.isEmpty()) {
      _statusBanner.value = "Select at least 1 PDF for Batch Conversion."
      return
    }
    runCreditProtectedBatchTask(
      feature = CreditFeature.BATCH_CONVERT,
      busyLabel = "Exporting pages to PNG",
    ) {
      val resolved = selected.map { requireAvailableDocument(it) }
      val allFiles = mutableListOf<File>()
      resolved.forEach { pdf -> allFiles.addAll(pdfEngine.exportPagesAsPngs(File(pdf.filePath))) }
      _toolResultModal.value =
        ToolResultModal.ExportedFiles(
          title = "Batch PNG Export Complete",
          subtitle = "Exported ${allFiles.size} PNG page images locally.",
          files = allFiles,
          mimeType = "image/png",
        )
      notificationManager?.notifyConversionComplete(
        title = "Batch PNG Export Complete",
        message = "Exported ${allFiles.size} PNG pages from ${resolved.size} PDF(s).",
        destination = NotificationDestinationType.FILES,
        dedupSuffix = "batch_png_${allFiles.size}",
      )
      onMeaningfulTaskCompleted()
      "Converted ${allFiles.size} pages to PNG"
    }
  }

  fun tryRunBatchRotate(selected: List<ManagedPdfEntity>, degrees: Int = 90) {
    if (selected.isEmpty()) {
      _statusBanner.value = "Select at least 1 PDF to rotate."
      return
    }
    runCreditProtectedBatchTask(
      feature = CreditFeature.BATCH_PROCESS,
      busyLabel = "Rotating PDFs",
    ) {
      val resolved = selected.map { requireAvailableDocument(it) }
      resolved.forEach { pdf ->
        val ops = (0 until pdf.pageCount).map { PageEditOperation(it, degrees) }
        pdfRepository.organizePages(pdf, ops)
      }
      "Rotated all pages (+${degrees}°) across ${resolved.size} PDFs"
    }
  }

  fun tryRunBatchStamp(selected: List<ManagedPdfEntity>, stampText: String) {
    if (selected.isEmpty()) {
      _statusBanner.value = "Select at least 1 PDF to stamp."
      return
    }
    runCreditProtectedBatchTask(
      feature = CreditFeature.BATCH_PROCESS,
      busyLabel = "Applying batch stamp",
    ) {
      val resolved = selected.map { requireAvailableDocument(it) }
      val created = pdfRepository.stampBatch(resolved, stampText)
      "Stamped ${created.size} PDFs with \"${stampText.ifBlank { "CONFIDENTIAL" }}\""
    }
  }

  fun tryRunBatchMetadataInspect(selected: List<ManagedPdfEntity>) {
    if (selected.isEmpty()) {
      _statusBanner.value = "Select at least 1 PDF to inspect."
      return
    }
    runCreditProtectedBatchTask(
      feature = CreditFeature.BATCH_PROCESS,
      busyLabel = "Inspecting metadata",
    ) {
      val resolved = selected.map { requireAvailableDocument(it) }
      val report = pdfEngine.inspectPdfMetadata(resolved.map { File(it.filePath) })
      _toolResultModal.value = ToolResultModal.MetadataReport(report)
      "Inspected metadata for ${report.size} PDFs"
    }
  }

  private fun runCreditProtectedBatchTask(
    feature: CreditFeature,
    busyLabel: String,
    block: suspend () -> String,
  ) {
    if (_isBusy.value) return
    val operationId = "${feature.id}_${UUID.randomUUID()}"
    viewModelScope.launch {
      _busyMessage.value = "$busyLabel..."
      _isBusy.value = true
      var reservedCost = 0
      var succeeded = false
      try {
        val legacyCredits =
          withContext(Dispatchers.IO) { DailyAllowanceManager(appContext).readAndClearLegacySavedCredits() }
        withContext(Dispatchers.IO) {
          rewardRepository.ensureUnifiedWalletInitialized(legacySharedPrefsCredits = legacyCredits)
        }
        val cost = CreditCostConfig.costFor(feature, appContext)
        when (
          val reservation =
            withContext(Dispatchers.IO) {
              rewardRepository.reserveCreditsForOperation(
                operationId = operationId,
                feature = feature,
                cost = cost,
              )
            }
        ) {
          is CreditReservationResult.InsufficientCredits -> {
            _statusBanner.value =
              "Not enough credits (${reservation.availableCredits} available, ${reservation.requiredCredits} required). Open Rewards Center to earn free credits."
            return@launch
          }
          is CreditReservationResult.DuplicatePrevented -> return@launch
          is CreditReservationResult.Reserved -> {
            reservedCost = reservation.costDeducted
          }
        }
        _statusBanner.value = block().ifBlank { busyLabel }
        succeeded = true
      } catch (t: Throwable) {
        if (reservedCost > 0) {
          withContext(NonCancellable + Dispatchers.IO) {
            runCatching {
              rewardRepository.refundCreditsForOperation(
                operationId = operationId,
                feature = feature,
                cost = reservedCost,
              )
            }
          }
        }
        val errMsg = t.message ?: "Operation could not be completed."
        _statusBanner.value =
          if (reservedCost > 0) "$errMsg Credits refunded to your wallet." else errMsg
        notificationManager?.notifyProcessingError(busyLabel, errMsg)
      } finally {
        _isBusy.value = false
      }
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
        val errMsg = t.message ?: "Operation could not be completed."
        _statusBanner.value = errMsg
        notificationManager?.notifyProcessingError(busyLabel, errMsg)
      } finally {
        _isBusy.value = false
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
        notificationManager = app.notificationManager,
        storageAccessManager = app.storageAccessManager,
        permissionsManager = app.permissionsManager,
        supportKoriLauncher = app.supportKoriLauncher,
        fcmTopicManager = app.fcmTopicManager,
        engagementStore = app.engagementFrequencyStore,
      ) as T
    }
  }

  companion object {
    private const val PREFS_NAME = "pocket_pdf_prefs"
    private const val KEY_LANGUAGE = "app_language"
    private const val KEY_DARK_MODE = "dark_mode_override"
    private const val KEY_PDF_READING_MODE = "pdf_viewer_reading_mode"
    private const val KEY_FEATURE_REQUESTS = "feature_requests"
    private const val KEY_ONBOARDING_DONE = "onboarding_completed_v3"
  }
}
