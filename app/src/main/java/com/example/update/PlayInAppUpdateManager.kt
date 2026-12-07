package com.example.update

import android.app.Activity
import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import com.example.BuildConfig
import com.example.notifications.SmartNotificationManager
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.ActivityResult
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface InAppUpdateUiState {
  data object Hidden : InAppUpdateUiState

  data class Available(
    val availableVersionCode: Int,
    val currentVersionName: String,
    val updateType: Int,
    val isMandatory: Boolean,
    val totalBytes: Long,
    val stalenessDays: Int?,
    val whatsNewHighlights: List<String>,
    val releaseNotes: ReleaseNotesEntry? = null,
  ) : InAppUpdateUiState

  data class Downloading(
    val availableVersionCode: Int,
    val bytesDownloaded: Long,
    val totalBytes: Long,
  ) : InAppUpdateUiState {
    val progressFraction: Float
      get() =
        if (totalBytes > 0L) (bytesDownloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
        else 0f
  }

  data class DownloadedReadyToInstall(
    val availableVersionCode: Int,
  ) : InAppUpdateUiState

  data class StatusMessage(
    val message: String,
    val isError: Boolean,
  ) : InAppUpdateUiState
}

/**
 * Pure decision & cooldown policy helper so update rules are fast and unit-testable.
 */
object InAppUpdatePolicy {
  private const val OPTIONAL_DISMISS_COOLDOWN_MS = 3L * 24L * 60L * 60L * 1000L // 3 days
  private const val HIGH_PRIORITY_THRESHOLD = 4

  fun selectUpdateType(
    updatePriority: Int,
    flexibleAllowed: Boolean,
    immediateAllowed: Boolean,
    stalenessDays: Int?,
  ): Int? {
    val wantsImmediate =
      updatePriority >= HIGH_PRIORITY_THRESHOLD || (stalenessDays != null && stalenessDays >= 14)
    return when {
      wantsImmediate && immediateAllowed -> AppUpdateType.IMMEDIATE
      flexibleAllowed -> AppUpdateType.FLEXIBLE
      immediateAllowed -> AppUpdateType.IMMEDIATE
      else -> null
    }
  }

  fun isMandatoryUpdate(updateType: Int, updatePriority: Int): Boolean {
    return updateType == AppUpdateType.IMMEDIATE && updatePriority >= HIGH_PRIORITY_THRESHOLD
  }

  fun shouldSuppressOptionalPrompt(
    prefs: SharedPreferences,
    availableVersionCode: Int,
    nowMs: Long = System.currentTimeMillis(),
  ): Boolean {
    val dismissedVersion = prefs.getInt(KEY_DISMISSED_VERSION_CODE, -1)
    if (availableVersionCode > dismissedVersion) {
      return false
    }
    val dismissedAtMs = prefs.getLong(KEY_DISMISSED_AT_MS, 0L)
    return (nowMs - dismissedAtMs) < OPTIONAL_DISMISS_COOLDOWN_MS
  }

  fun recordOptionalDismissal(
    prefs: SharedPreferences,
    availableVersionCode: Int,
    nowMs: Long = System.currentTimeMillis(),
  ) {
    prefs.edit()
      .putInt(KEY_DISMISSED_VERSION_CODE, availableVersionCode)
      .putLong(KEY_DISMISSED_AT_MS, nowMs)
      .apply()
  }

  fun defaultWhatsNewNotes(): List<String> =
    listOf(
      "Latest stability & performance improvements for Pocket PDF",
      "Enhanced PDF viewing, editing, and document tools",
      "Delivered safely & directly via Google Play",
    )

  const val KEY_DISMISSED_VERSION_CODE = "dismissed_version_code"
  const val KEY_DISMISSED_AT_MS = "dismissed_at_ms"
}

/**
 * Coordinates Google's official Play In-App Updates API (`AppUpdateManager`).
 * Google Play manages 100% of download, verification, and installation.
 */
class PlayInAppUpdateManager(
  context: Context,
  private val appUpdateManager: AppUpdateManager =
    AppUpdateManagerFactory.create(context.applicationContext),
  private val notificationManager: SmartNotificationManager? = null,
) {

  private val appContext = context.applicationContext
  private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  private val _uiState = MutableStateFlow<InAppUpdateUiState>(InAppUpdateUiState.Hidden)
  val uiState: StateFlow<InAppUpdateUiState> = _uiState.asStateFlow()

  private var latestAppUpdateInfo: AppUpdateInfo? = null
  private var activeUpdateType: Int = AppUpdateType.FLEXIBLE
  private var activeVersionCode: Int = BuildConfig.VERSION_CODE
  private var isListenerRegistered = false
  private var lastAutomaticCheckMs = 0L

  private val installStateListener = InstallStateUpdatedListener { state ->
    when (state.installStatus()) {
      InstallStatus.PENDING,
      InstallStatus.DOWNLOADING -> {
        _uiState.value =
          InAppUpdateUiState.Downloading(
            availableVersionCode = activeVersionCode,
            bytesDownloaded = state.bytesDownloaded(),
            totalBytes = state.totalBytesToDownload(),
          )
      }
      InstallStatus.DOWNLOADED -> {
        _uiState.value = InAppUpdateUiState.DownloadedReadyToInstall(activeVersionCode)
        notificationManager?.notifyAppUpdateDownloaded(activeVersionCode)
      }
      InstallStatus.CANCELED -> {
        unregisterListenerIfNeeded()
        if (activeUpdateType == AppUpdateType.FLEXIBLE && activeVersionCode > 0) {
          InAppUpdatePolicy.recordOptionalDismissal(prefs, activeVersionCode)
        }
        _uiState.value =
          InAppUpdateUiState.StatusMessage(
            message = "Update paused. You can update anytime from Settings or Google Play.",
            isError = false,
          )
      }
      InstallStatus.FAILED -> {
        unregisterListenerIfNeeded()
        _uiState.value =
          InAppUpdateUiState.StatusMessage(
            message = "Google Play update could not complete (code ${state.installErrorCode()}). Please try again later.",
            isError = true,
          )
      }
      InstallStatus.INSTALLED -> {
        unregisterListenerIfNeeded()
        _uiState.value = InAppUpdateUiState.Hidden
      }
      else -> Unit
    }
  }

  /**
   * Checks Google Play for updates.
   * - [forceUserInitiated] = true when tapped from Settings -> Check for Updates (bypasses cooldown
   *   and displays an "up to date" or error message if appropriate).
   * - [forceUserInitiated] = false for automatic launch/resume checks (silent if unavailable or suppressed).
   */
  fun checkForUpdates(
    activityResultLauncher: ActivityResultLauncher<IntentSenderRequest>? = null,
    forceUserInitiated: Boolean = false,
  ) {
    val now = System.currentTimeMillis()
    if (!forceUserInitiated && (now - lastAutomaticCheckMs) < AUTO_CHECK_MIN_INTERVAL_MS) {
      // Still check silently for any stalled DOWNLOADED or DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS
      resumeInProgressIfNeeded(activityResultLauncher)
      return
    }
    lastAutomaticCheckMs = now

    runCatching {
      appUpdateManager.appUpdateInfo
        .addOnSuccessListener { info ->
          handleAppUpdateInfo(
            info = info,
            activityResultLauncher = activityResultLauncher,
            forceUserInitiated = forceUserInitiated,
          )
        }
        .addOnFailureListener { error ->
          Log.w(TAG, "Play In-App Update check unavailable: ${error.message}")
          if (forceUserInitiated) {
            _uiState.value =
              InAppUpdateUiState.StatusMessage(
                message = "Unable to check Google Play right now. Please verify your Play Store connection.",
                isError = true,
              )
          }
        }
    }.onFailure { error ->
      Log.w(TAG, "Play In-App Update invocation failed: ${error.message}")
    }
  }

  /**
   * Always called on `onResume()` so stalled Immediate updates resume cleanly and downloaded
   * Flexible updates prompt the user to restart and install.
   */
  fun resumeInProgressIfNeeded(
    activityResultLauncher: ActivityResultLauncher<IntentSenderRequest>? = null,
  ) {
    runCatching {
      appUpdateManager.appUpdateInfo.addOnSuccessListener { info ->
        when {
          info.installStatus() == InstallStatus.DOWNLOADED -> {
            activeVersionCode = info.availableVersionCode()
            _uiState.value = InAppUpdateUiState.DownloadedReadyToInstall(activeVersionCode)
          }
          info.updateAvailability() == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS &&
            info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE) &&
            activityResultLauncher != null -> {
            activeUpdateType = AppUpdateType.IMMEDIATE
            activeVersionCode = info.availableVersionCode()
            launchPlayUpdateFlow(info, AppUpdateType.IMMEDIATE, activityResultLauncher)
          }
        }
      }
    }
  }

  private fun handleAppUpdateInfo(
    info: AppUpdateInfo,
    activityResultLauncher: ActivityResultLauncher<IntentSenderRequest>?,
    forceUserInitiated: Boolean,
  ) {
    latestAppUpdateInfo = info
    activeVersionCode = info.availableVersionCode()

    if (info.installStatus() == InstallStatus.DOWNLOADED) {
      _uiState.value = InAppUpdateUiState.DownloadedReadyToInstall(info.availableVersionCode())
      notificationManager?.notifyAppUpdateDownloaded(info.availableVersionCode())
      return
    }

    if (info.updateAvailability() == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS &&
      info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE) &&
      activityResultLauncher != null
    ) {
      activeUpdateType = AppUpdateType.IMMEDIATE
      launchPlayUpdateFlow(info, AppUpdateType.IMMEDIATE, activityResultLauncher)
      return
    }

    if (info.updateAvailability() != UpdateAvailability.UPDATE_AVAILABLE) {
      if (forceUserInitiated) {
        _uiState.value =
          InAppUpdateUiState.StatusMessage(
            message = "You're already on the latest version of Pocket PDF (v${BuildConfig.VERSION_NAME}).",
            isError = false,
          )
      }
      return
    }

    val selectedType =
      InAppUpdatePolicy.selectUpdateType(
        updatePriority = info.updatePriority(),
        flexibleAllowed = info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE),
        immediateAllowed = info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE),
        stalenessDays = info.clientVersionStalenessDays(),
      )

    if (selectedType == null) {
      if (forceUserInitiated) {
        _uiState.value =
          InAppUpdateUiState.StatusMessage(
            message = "An update is preparing on Google Play. Please check again shortly.",
            isError = false,
          )
      }
      return
    }

    val isMandatory = InAppUpdatePolicy.isMandatoryUpdate(selectedType, info.updatePriority())
    if (!forceUserInitiated &&
      !isMandatory &&
      InAppUpdatePolicy.shouldSuppressOptionalPrompt(prefs, info.availableVersionCode())
    ) {
      return
    }

    activeUpdateType = selectedType
    val (releaseNotes, whatsNewBullets) =
      ReleaseChangelogRepository.highlightsForPlayUpdate(
        context = appContext,
        availableVersionCode = info.availableVersionCode(),
      )
    _uiState.value =
      InAppUpdateUiState.Available(
        availableVersionCode = info.availableVersionCode(),
        currentVersionName = BuildConfig.VERSION_NAME,
        updateType = selectedType,
        isMandatory = isMandatory,
        totalBytes = info.totalBytesToDownload(),
        stalenessDays = info.clientVersionStalenessDays(),
        whatsNewHighlights = whatsNewBullets,
        releaseNotes = releaseNotes,
      )
    notificationManager?.notifyAppUpdateAvailable(
      versionCode = info.availableVersionCode(),
      isMandatory = isMandatory,
      versionSummary = releaseNotes?.headline,
    )
  }

  /**
   * Starts Google Play's official Flexible or Immediate update flow when the user clicks "Update Now".
   */
  fun startUpdateFlow(launcher: ActivityResultLauncher<IntentSenderRequest>) {
    val info = latestAppUpdateInfo
    if (info == null) {
      checkForUpdates(activityResultLauncher = launcher, forceUserInitiated = true)
      return
    }
    launchPlayUpdateFlow(info, activeUpdateType, launcher)
  }

  private fun launchPlayUpdateFlow(
    info: AppUpdateInfo,
    updateType: Int,
    launcher: ActivityResultLauncher<IntentSenderRequest>,
  ) {
    if (updateType == AppUpdateType.FLEXIBLE) {
      registerListenerIfNeeded()
    }
    val options = AppUpdateOptions.newBuilder(updateType).build()
    val started =
      runCatching {
        appUpdateManager.startUpdateFlowForResult(info, launcher, options)
      }.getOrElse { err ->
        Log.e(TAG, "Failed to launch Play In-App Update flow", err)
        false
      }

    if (!started) {
      unregisterListenerIfNeeded()
      _uiState.value =
        InAppUpdateUiState.StatusMessage(
          message = "Could not start Google Play update. Please update directly from the Play Store.",
          isError = true,
        )
    }
  }

  fun onActivityUpdateResult(resultCode: Int) {
    when (resultCode) {
      Activity.RESULT_OK -> {
        if (activeUpdateType == AppUpdateType.IMMEDIATE) {
          _uiState.value = InAppUpdateUiState.Hidden
        }
      }
      Activity.RESULT_CANCELED -> {
        unregisterListenerIfNeeded()
        if (activeUpdateType == AppUpdateType.FLEXIBLE && activeVersionCode > 0) {
          InAppUpdatePolicy.recordOptionalDismissal(prefs, activeVersionCode)
          _uiState.value = InAppUpdateUiState.Hidden
        } else {
          _uiState.value =
            InAppUpdateUiState.StatusMessage(
              message = "This update is recommended to continue safely. Tap Retry when ready.",
              isError = true,
            )
        }
      }
      ActivityResult.RESULT_IN_APP_UPDATE_FAILED -> {
        unregisterListenerIfNeeded()
        _uiState.value =
          InAppUpdateUiState.StatusMessage(
            message = "Google Play update failed to start. Please try again later.",
            isError = true,
          )
      }
    }
  }

  fun dismissOptionalUpdate() {
    val current = _uiState.value
    if (current is InAppUpdateUiState.Available && !current.isMandatory) {
      InAppUpdatePolicy.recordOptionalDismissal(prefs, current.availableVersionCode)
      _uiState.value = InAppUpdateUiState.Hidden
    } else if (current is InAppUpdateUiState.StatusMessage) {
      _uiState.value = InAppUpdateUiState.Hidden
    }
  }

  fun completeFlexibleUpdate() {
    runCatching {
      appUpdateManager.completeUpdate()
    }.onFailure { err ->
      Log.e(TAG, "completeUpdate failed", err)
      _uiState.value =
        InAppUpdateUiState.StatusMessage(
          message = "Unable to restart automatically. Please reopen Pocket PDF to finish updating.",
          isError = true,
        )
    }
  }

  private fun registerListenerIfNeeded() {
    if (!isListenerRegistered) {
      appUpdateManager.registerListener(installStateListener)
      isListenerRegistered = true
    }
  }

  private fun unregisterListenerIfNeeded() {
    if (isListenerRegistered) {
      runCatching { appUpdateManager.unregisterListener(installStateListener) }
      isListenerRegistered = false
    }
  }

  fun release() {
    unregisterListenerIfNeeded()
  }

  companion object {
    private const val TAG = "PlayInAppUpdate"
    private const val PREFS_NAME = "pocket_pdf_in_app_updates"
    private const val AUTO_CHECK_MIN_INTERVAL_MS = 6L * 60L * 60L * 1000L // Check at most every 6h automatically
  }
}
