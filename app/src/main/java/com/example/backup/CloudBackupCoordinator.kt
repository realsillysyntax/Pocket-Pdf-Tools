package com.example.backup

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.ManagedPdfDao
import com.example.security.UriBoundaryValidator
import java.io.File
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Coordinates optional Google Sign-In, Google Drive `drive.file` authorization,
 * versioned archive backup/restore, WorkManager auto-backup scheduling, and local backup history.
 *
 * Completely decoupled from existing monetization, credits, ads, SupportKori, and offline PDF flows.
 */
class CloudBackupCoordinator(
  context: Context,
  managedPdfDao: ManagedPdfDao,
  val authManager: GoogleAuthManager = GoogleAuthManager(context),
  val preferencesStore: BackupPreferencesStore = BackupPreferencesStore(context),
  private val archiveEngine: BackupArchiveEngine = BackupArchiveEngine(context, managedPdfDao),
  private val driveClient: CloudBackupDriveClient = HttpGoogleDriveBackupClient(),
) {
  private val appContext = context.applicationContext
  private val operationMutex = Mutex()

  val accountState: StateFlow<CloudAccountState> = authManager.accountState
  val settings: StateFlow<CloudBackupSettings> = preferencesStore.settings
  val history: StateFlow<List<BackupHistoryRecord>> = preferencesStore.history

  private val _progress = MutableStateFlow<BackupOperationProgress>(BackupOperationProgress.Idle)
  val progress: StateFlow<BackupOperationProgress> = _progress.asStateFlow()

  private val _remoteBackups = MutableStateFlow<List<RemoteBackupItem>>(emptyList())
  val remoteBackups: StateFlow<List<RemoteBackupItem>> = _remoteBackups.asStateFlow()

  private val _isRefreshingBackups = MutableStateFlow(false)
  val isRefreshingBackups: StateFlow<Boolean> = _isRefreshingBackups.asStateFlow()

  private val _lastRestoreSummary = MutableStateFlow<RestoreSummary?>(null)
  val lastRestoreSummary: StateFlow<RestoreSummary?> = _lastRestoreSummary.asStateFlow()

  private val _statusMessage = MutableStateFlow<String?>(null)
  val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

  private val _pendingDriveResolution = MutableStateFlow<PendingIntent?>(null)
  val pendingDriveResolution: StateFlow<PendingIntent?> = _pendingDriveResolution.asStateFlow()

  private var pendingAfterAuthAction: PendingDriveAction = PendingDriveAction.NONE

  private enum class PendingDriveAction {
    NONE,
    REFRESH_BACKUPS,
    BACKUP_NOW,
  }

  fun clearStatusMessage() {
    _statusMessage.value = null
  }

  fun clearRestoreSummary() {
    _lastRestoreSummary.value = null
  }

  fun clearProgressIfTerminal() {
    when (_progress.value) {
      is BackupOperationProgress.Completed,
      is BackupOperationProgress.Failed -> _progress.value = BackupOperationProgress.Idle
      else -> Unit
    }
  }

  fun consumePendingDriveResolution() {
    _pendingDriveResolution.value = null
  }

  fun isOnline(): Boolean {
    val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
      ?: return false
    val network = cm.activeNetwork ?: return false
    val caps = cm.getNetworkCapabilities(network) ?: return false
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
  }

  suspend fun signInWithGoogle(context: Context): GoogleSignInOutcome {
    if (!isOnline()) {
      val msg = "Internet connection required to sign in with Google. All PDF tools continue to work offline."
      _statusMessage.value = msg
      return GoogleSignInOutcome.Error(msg)
    }
    val outcome = authManager.signInWithGoogle(context)
    when (outcome) {
      is GoogleSignInOutcome.Success -> {
        _statusMessage.value = "Signed in as ${outcome.account.email}. Connect Google Drive to enable backups."
        _remoteBackups.value = emptyList()
      }
      is GoogleSignInOutcome.Cancelled -> {
        _statusMessage.value = "Google sign-in cancelled."
      }
      is GoogleSignInOutcome.Error -> {
        _statusMessage.value = outcome.message
      }
    }
    return outcome
  }

  suspend fun switchAccount(context: Context): GoogleSignInOutcome {
    CloudBackupWorker.cancel(appContext)
    preferencesStore.clearAccountSessionMetadata()
    _remoteBackups.value = emptyList()
    _lastRestoreSummary.value = null
    return signInWithGoogle(context).also {
      if (it !is GoogleSignInOutcome.Success) {
        authManager.refreshState()
      }
    }
  }

  suspend fun signOut() {
    CloudBackupWorker.cancel(appContext)
    preferencesStore.clearAccountSessionMetadata()
    _remoteBackups.value = emptyList()
    _progress.value = BackupOperationProgress.Idle
    _lastRestoreSummary.value = null
    authManager.signOut()
    _statusMessage.value = "Signed out of Google. Local PDFs and projects remain safely on your device."
  }

  suspend fun authorizeDrive(context: Context, refreshAfter: Boolean = true): Boolean {
    if (!isOnline()) {
      _statusMessage.value = "Connect to the internet to authorize Google Drive."
      return false
    }
    pendingAfterAuthAction = if (refreshAfter) PendingDriveAction.REFRESH_BACKUPS else PendingDriveAction.NONE
    return when (val result = authManager.authorizeDriveAccess(context = context, forceRefresh = false)) {
      is DriveAuthResult.Authorized -> {
        _statusMessage.value = "Google Drive connected (${CloudBackupConstants.DRIVE_BACKUP_FOLDER_NAME})."
        if (refreshAfter) {
          refreshRemoteBackups(context, allowInteractivePrompt = false)
        }
        true
      }
      is DriveAuthResult.ResolutionRequired -> {
        _pendingDriveResolution.value = result.pendingIntent
        false
      }
      is DriveAuthResult.Cancelled -> {
        _statusMessage.value = "Google Drive authorization cancelled."
        false
      }
      is DriveAuthResult.Denied -> {
        _statusMessage.value = result.reason
        false
      }
      is DriveAuthResult.Error -> {
        _statusMessage.value = result.message
        false
      }
    }
  }

  suspend fun onDriveResolutionResult(context: Context, resultData: Intent?) {
    val action = pendingAfterAuthAction
    pendingAfterAuthAction = PendingDriveAction.NONE
    when (val res = authManager.handleDriveAuthorizationIntent(context, resultData)) {
      is DriveAuthResult.Authorized -> {
        _statusMessage.value = "Google Drive connected."
        when (action) {
          PendingDriveAction.BACKUP_NOW -> backupNow(context, isAutomatic = false)
          PendingDriveAction.REFRESH_BACKUPS -> refreshRemoteBackups(context, allowInteractivePrompt = false)
          PendingDriveAction.NONE -> refreshRemoteBackups(context, allowInteractivePrompt = false)
        }
      }
      is DriveAuthResult.Cancelled -> {
        _statusMessage.value = "Google Drive permission was cancelled."
      }
      is DriveAuthResult.Denied -> {
        _statusMessage.value = res.reason
      }
      is DriveAuthResult.Error -> {
        _statusMessage.value = res.message
      }
      is DriveAuthResult.ResolutionRequired -> {
        _pendingDriveResolution.value = res.pendingIntent
      }
    }
  }

  fun setAutoBackupEnabled(enabled: Boolean) {
    val updated = preferencesStore.updateSettings { it.copy(autoBackupEnabled = enabled) }
    if (enabled && accountState.value is CloudAccountState.SignedIn) {
      CloudBackupWorker.schedule(appContext, updated.autoBackupIntervalDays, updated.wifiOnly)
      _statusMessage.value =
        "Automatic backup scheduled every ${updated.autoBackupIntervalDays} day(s)${if (updated.wifiOnly) " on Wi-Fi" else ""}."
    } else {
      CloudBackupWorker.cancel(appContext)
      if (!enabled) {
        _statusMessage.value = "Automatic backup turned off."
      }
    }
  }

  fun updateAutoBackupSchedule(intervalDays: Int, wifiOnly: Boolean) {
    val updated =
      preferencesStore.updateSettings {
        it.copy(
          autoBackupIntervalDays = intervalDays.coerceIn(1, 30),
          wifiOnly = wifiOnly,
        )
      }
    if (updated.autoBackupEnabled && accountState.value is CloudAccountState.SignedIn) {
      CloudBackupWorker.schedule(appContext, updated.autoBackupIntervalDays, updated.wifiOnly)
    }
  }

  fun updateCategorySettings(transform: (CloudBackupSettings) -> CloudBackupSettings) {
    preferencesStore.updateSettings(transform)
  }

  suspend fun addExtraBackupFile(uri: Uri) =
    withContext(Dispatchers.IO) {
      if (UriBoundaryValidator.isPrivateInternalFileUri(appContext, uri)) {
        _statusMessage.value = "Private internal app files cannot be added manually."
        return@withContext
      }
      runCatching {
        appContext.contentResolver.takePersistableUriPermission(
          uri,
          Intent.FLAG_GRANT_READ_URI_PERMISSION,
        )
      }
      var displayName = uri.lastPathSegment ?: "document.pdf"
      var size = 0L
      runCatching {
        appContext.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
          val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
          val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
          if (cursor.moveToFirst()) {
            if (nameIdx != -1) cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let { displayName = it }
            if (sizeIdx != -1) size = cursor.getLong(sizeIdx).coerceAtLeast(0L)
          }
        }
      }
      val mime = appContext.contentResolver.getType(uri).orEmpty().ifBlank { "application/octet-stream" }
      preferencesStore.addSelectedExtraFile(
        SelectedBackupFile(
          uriString = uri.toString(),
          displayName = displayName,
          mimeType = mime,
          sizeBytes = size,
          addedAtEpochMs = System.currentTimeMillis(),
        )
      )
      _statusMessage.value = "Added '$displayName' to your backup selection."
    }

  fun removeExtraBackupFile(uriString: String) {
    preferencesStore.removeSelectedExtraFile(uriString)
  }

  suspend fun refreshRemoteBackups(
    context: Context = appContext,
    allowInteractivePrompt: Boolean = true,
  ) {
    val account = accountState.value as? CloudAccountState.SignedIn ?: return
    if (!isOnline()) {
      _statusMessage.value = "Offline — showing last known local backup history."
      return
    }
    _isRefreshingBackups.value = true
    try {
      val token = resolveDriveToken(context, allowInteractivePrompt, PendingDriveAction.REFRESH_BACKUPS)
        ?: return
      val folderId =
        try {
          driveClient.ensureBackupFolder(token, settings.value.lastDriveFolderId)
        } catch (_: DriveApiException.NotFound) {
          preferencesStore.clearCachedFolderId()
          driveClient.ensureBackupFolder(token, null)
        }
      preferencesStore.updateSettings { it.copy(lastDriveFolderId = folderId) }
      _remoteBackups.value = driveClient.listBackups(token, folderId, account.uid)
    } catch (e: DriveApiException.Unauthorized) {
      authManager.invalidateDriveToken()
      _statusMessage.value = e.message
    } catch (e: DriveApiException) {
      _statusMessage.value = e.message
    } catch (e: CancellationException) {
      throw e
    } catch (_: Exception) {
      _statusMessage.value = "Could not load backups from Google Drive right now."
    } finally {
      _isRefreshingBackups.value = false
    }
  }

  suspend fun backupNow(
    context: Context = appContext,
    isAutomatic: Boolean = false,
  ): Boolean {
    val account = accountState.value as? CloudAccountState.SignedIn
    if (account == null) {
      _statusMessage.value = "Sign in with Google to back up your documents."
      return false
    }
    if (!isOnline()) {
      val msg = "Internet connection required to upload backups to Google Drive."
      _progress.value = BackupOperationProgress.Failed(msg)
      _statusMessage.value = msg
      return false
    }
    if (!operationMutex.tryLock()) {
      _statusMessage.value = "Another backup or restore is already running."
      return false
    }

    var localArchive: LocalBackupArchive? = null
    return try {
      val token =
        resolveDriveToken(
          context = context,
          allowInteractivePrompt = !isAutomatic,
          nextAction = PendingDriveAction.BACKUP_NOW,
        ) ?: return false

      localArchive =
        archiveEngine.createBackupArchive(
          ownerUid = account.uid,
          ownerEmail = account.email,
          settings = settings.value,
          onProgress = { _progress.value = it },
        )

      _progress.value = BackupOperationProgress.Validating
      val validation =
        archiveEngine.validateBackupArchive(
          archiveFile = localArchive.file,
          expectedOwnerUid = account.uid,
          expectedArchiveSha256 = localArchive.sha256,
        )
      if (validation is BackupValidationResult.Invalid) {
        throw IllegalStateException("Archive validation failed: ${validation.reason}")
      }

      val folderId =
        try {
          driveClient.ensureBackupFolder(token, settings.value.lastDriveFolderId)
        } catch (_: DriveApiException.NotFound) {
          preferencesStore.clearCachedFolderId()
          driveClient.ensureBackupFolder(token, null)
        }
      preferencesStore.updateSettings { it.copy(lastDriveFolderId = folderId) }

      _progress.value = BackupOperationProgress.Uploading(0)
      val remote =
        driveClient.uploadBackupResumable(
          accessToken = token,
          folderId = folderId,
          archive = localArchive,
          onProgress = { pct -> _progress.value = BackupOperationProgress.Uploading(pct) },
        )

      _progress.value = BackupOperationProgress.Verifying
      val now = System.currentTimeMillis()
      preferencesStore.updateSettings { cur ->
        cur.copy(
          lastBackupAtMs = now,
          lastBackupSizeBytes = remote.sizeBytes,
          lastBackupName = remote.name,
          lastBackupSha256 = localArchive.sha256,
          lastBackupStatus = "Backed up successfully",
          lastBackupError = null,
          lastDriveFolderId = folderId,
        )
      }
      preferencesStore.recordBackupEvent(
        BackupHistoryRecord(
          id = localArchive.manifest.backupId,
          driveFileId = remote.driveFileId,
          archiveName = remote.name,
          createdAtEpochMs = now,
          sizeBytes = remote.sizeBytes,
          entryCount = localArchive.manifest.entries.size,
          sha256 = localArchive.sha256,
          status = "SUCCESS",
          isAutomatic = isAutomatic,
        )
      )
      _remoteBackups.value =
        (listOf(remote) + _remoteBackups.value.filterNot { it.driveFileId == remote.driveFileId })
          .sortedByDescending { it.createdAtEpochMs }

      val msg = "Backup verified on Google Drive (${formatBackupBytes(remote.sizeBytes)})."
      _progress.value = BackupOperationProgress.Completed(msg)
      _statusMessage.value = msg
      true
    } catch (e: DriveApiException.Unauthorized) {
      authManager.invalidateDriveToken()
      recordBackupFailure(e.message ?: "Google Drive session expired.", isAutomatic)
      false
    } catch (e: DriveApiException) {
      recordBackupFailure(e.message ?: "Google Drive upload failed.", isAutomatic)
      false
    } catch (e: CancellationException) {
      throw e
    } catch (t: Throwable) {
      recordBackupFailure(t.message ?: "Backup could not be completed.", isAutomatic)
      false
    } finally {
      localArchive?.file?.delete()
      archiveEngine.cleanupStagingFiles()
      operationMutex.unlock()
    }
  }

  suspend fun runAutomaticBackupIfAuthorized(): AutoBackupWorkerOutcome {
    if (!isOnline()) return AutoBackupWorkerOutcome.RetryLater
    val account = accountState.value as? CloudAccountState.SignedIn ?: return AutoBackupWorkerOutcome.Skipped
    val res = authManager.authorizeDriveAccess(context = appContext, forceRefresh = false)
    if (res !is DriveAuthResult.Authorized) {
      return AutoBackupWorkerOutcome.Skipped
    }
    return if (backupNow(context = appContext, isAutomatic = true)) {
      AutoBackupWorkerOutcome.Success
    } else {
      val lastErr = settings.value.lastBackupError.orEmpty()
      if (lastErr.contains("network", ignoreCase = true) || lastErr.contains("temporary", ignoreCase = true)) {
        AutoBackupWorkerOutcome.RetryLater
      } else {
        AutoBackupWorkerOutcome.Skipped
      }
    }
  }

  suspend fun restoreBackup(
    context: Context = appContext,
    backup: RemoteBackupItem,
    conflictPolicy: RestoreConflictPolicy,
  ): RestoreSummary? {
    val account = accountState.value as? CloudAccountState.SignedIn
    if (account == null) {
      _statusMessage.value = "Sign in with Google to restore a backup."
      return null
    }
    if (!isOnline()) {
      _statusMessage.value = "Connect to the internet to download your backup from Google Drive."
      return null
    }
    if (!operationMutex.tryLock()) {
      _statusMessage.value = "Another backup or restore is already running."
      return null
    }

    val downloadFile = File(appContext.cacheDir, "cloud_restore_staging/dl_${UUID.randomUUID().toString().take(8)}.zip")
    return try {
      val token = resolveDriveToken(context, allowInteractivePrompt = true, PendingDriveAction.NONE)
        ?: return null
      _progress.value = BackupOperationProgress.Downloading(0)
      driveClient.downloadBackup(
        accessToken = token,
        fileId = backup.driveFileId,
        destFile = downloadFile,
        expectedSizeBytes = backup.sizeBytes,
        onProgress = { pct -> _progress.value = BackupOperationProgress.Downloading(pct) },
      )
      val summary =
        archiveEngine.restoreFromArchive(
          archiveFile = downloadFile,
          expectedOwnerUid = account.uid,
          expectedArchiveSha256 = backup.sha256.takeIf { it.isNotBlank() },
          conflictPolicy = conflictPolicy,
          backupDisplayName = backup.name,
          onProgress = { _progress.value = it },
        )
      preferencesStore.updateSettings { it.copy(lastRestoreAtMs = System.currentTimeMillis()) }
      _lastRestoreSummary.value = summary
      val msg =
        "Restore finished: ${summary.totalRestoredItems} item(s) restored, ${summary.skippedDuplicates} skipped."
      _progress.value = BackupOperationProgress.Completed(msg)
      _statusMessage.value = msg
      summary
    } catch (e: DriveApiException.Unauthorized) {
      authManager.invalidateDriveToken()
      val msg = e.message ?: "Google Drive session expired."
      _progress.value = BackupOperationProgress.Failed(msg)
      _statusMessage.value = msg
      null
    } catch (e: CancellationException) {
      throw e
    } catch (t: Throwable) {
      val msg = t.message ?: "Backup could not be restored."
      _progress.value = BackupOperationProgress.Failed(msg)
      _statusMessage.value = msg
      null
    } finally {
      downloadFile.delete()
      archiveEngine.cleanupStagingFiles()
      operationMutex.unlock()
    }
  }

  suspend fun deleteRemoteBackup(context: Context = appContext, backup: RemoteBackupItem): Boolean {
    if (!isOnline()) {
      _statusMessage.value = "Connect to the internet to delete backups from Google Drive."
      return false
    }
    return try {
      val token = resolveDriveToken(context, allowInteractivePrompt = true, PendingDriveAction.NONE)
        ?: return false
      driveClient.deleteBackup(token, backup.driveFileId)
      _remoteBackups.value = _remoteBackups.value.filterNot { it.driveFileId == backup.driveFileId }
      preferencesStore.removeHistoryByDriveFileId(backup.driveFileId)
      _statusMessage.value = "Deleted '${backup.name}' from Google Drive."
      true
    } catch (e: DriveApiException.Unauthorized) {
      authManager.invalidateDriveToken()
      _statusMessage.value = e.message
      false
    } catch (e: CancellationException) {
      throw e
    } catch (t: Throwable) {
      _statusMessage.value = t.message ?: "Could not delete backup from Google Drive."
      false
    }
  }

  private suspend fun resolveDriveToken(
    context: Context,
    allowInteractivePrompt: Boolean,
    nextAction: PendingDriveAction,
  ): String? {
    return when (val authRes = authManager.authorizeDriveAccess(context = context, forceRefresh = false)) {
      is DriveAuthResult.Authorized -> authRes.accessToken
      is DriveAuthResult.ResolutionRequired -> {
        if (allowInteractivePrompt) {
          pendingAfterAuthAction = nextAction
          _pendingDriveResolution.value = authRes.pendingIntent
        }
        null
      }
      is DriveAuthResult.Cancelled -> {
        _statusMessage.value = "Google Drive authorization cancelled."
        null
      }
      is DriveAuthResult.Denied -> {
        _statusMessage.value = authRes.reason
        null
      }
      is DriveAuthResult.Error -> {
        _statusMessage.value = authRes.message
        null
      }
    }
  }

  private fun recordBackupFailure(message: String, isAutomatic: Boolean) {
    preferencesStore.updateSettings {
      it.copy(
        lastBackupStatus = "Backup failed",
        lastBackupError = message,
      )
    }
    preferencesStore.recordBackupEvent(
      BackupHistoryRecord(
        id = "fail_${UUID.randomUUID().toString().take(12)}",
        archiveName = "Backup attempt",
        createdAtEpochMs = System.currentTimeMillis(),
        sizeBytes = 0L,
        status = "FAILED",
        errorMessage = message,
        isAutomatic = isAutomatic,
      )
    )
    _progress.value = BackupOperationProgress.Failed(message)
    _statusMessage.value = message
  }
}
