package com.example.backup

import android.app.PendingIntent
import kotlinx.serialization.Serializable

object CloudBackupConstants {
  const val BACKUP_FORMAT_VERSION = 1
  const val DRIVE_BACKUP_FOLDER_NAME = "Pocket PDF Tools Backups"
  const val DRIVE_FILE_SCOPE = "https://www.googleapis.com/auth/drive.file"
  const val APP_PROP_ROLE = "pocketPdfRole"
  const val APP_PROP_ROLE_ROOT = "backup_root"
  const val APP_PROP_ROLE_ARCHIVE = "backup_archive"
  const val APP_PROP_BACKUP_ID = "backupId"
  const val APP_PROP_BACKUP_VERSION = "backupVersion"
  const val APP_PROP_APP_VERSION = "appVersionName"
  const val APP_PROP_OWNER_UID = "ownerUid"
  const val APP_PROP_ENTRY_COUNT = "entryCount"
  const val APP_PROP_SHA256 = "sha256"

  const val MANIFEST_ENTRY_NAME = "manifest.json"
  const val MAX_ZIP_ENTRIES = 5_000
  const val MAX_SINGLE_ENTRY_BYTES = 150L * 1024L * 1024L
  const val MAX_TOTAL_UNCOMPRESSED_BYTES = 750L * 1024L * 1024L
  const val MAX_ARCHIVE_BYTES = 500L * 1024L * 1024L

  const val ENCRYPTION_DISCLOSURE_LABEL = "NONE_DRIVE_TLS_AND_ACCOUNT_SCOPED"
}

sealed interface CloudAccountState {
  data object SignedOut : CloudAccountState

  data object SigningIn : CloudAccountState

  data class SignedIn(
    val uid: String,
    val email: String,
    val displayName: String? = null,
    val photoUrl: String? = null,
    val isDriveAuthorized: Boolean = false,
  ) : CloudAccountState
}

sealed interface GoogleSignInOutcome {
  data class Success(val account: CloudAccountState.SignedIn) : GoogleSignInOutcome

  data object Cancelled : GoogleSignInOutcome

  data class Error(val message: String) : GoogleSignInOutcome
}

sealed interface DriveAuthResult {
  data class Authorized(val accessToken: String) : DriveAuthResult

  data class ResolutionRequired(val pendingIntent: PendingIntent) : DriveAuthResult

  data class Denied(val reason: String) : DriveAuthResult

  data object Cancelled : DriveAuthResult

  data class Error(val message: String) : DriveAuthResult
}

@Serializable
data class BackupFileEntry(
  val archivePath: String,
  val category: String,
  val relativePath: String,
  val displayName: String,
  val sizeBytes: Long,
  val sha256: String,
  val mimeType: String = "application/octet-stream",
  val modifiedAtMs: Long = 0L,
)

@Serializable
data class BackupManagedPdfRecord(
  val archivePath: String,
  val displayName: String,
  val pageCount: Int,
  val fileSizeBytes: Long,
  val createdAtMs: Long,
  val modifiedAtMs: Long,
  val mimeType: String = "application/pdf",
  val documentFormat: String = "PDF",
  val isFavorite: Boolean = false,
)

@Serializable
data class BackupPreferencesSnapshot(
  val appLanguageCode: String? = null,
  val darkModeOverride: Boolean? = null,
  val pdfReadingMode: String? = null,
  val activeThemeId: String? = null,
  val unlockedThemeIds: List<String> = emptyList(),
  val activeFontId: String? = null,
  val activeCustomThemeId: String? = null,
  val savedCustomThemesJson: String? = null,
  val themeBgMode: String? = null,
  val themeBgCustomColor: String? = null,
  val themeBgImageArchivePath: String? = null,
)

@Serializable
data class BackupManifest(
  val backupId: String,
  val backupFormatVersion: Int = CloudBackupConstants.BACKUP_FORMAT_VERSION,
  val appVersionName: String,
  val appVersionCode: Int,
  val createdAtEpochMs: Long,
  val ownerUid: String,
  val ownerEmailMasked: String,
  val deviceModel: String = "",
  val deviceSdkInt: Int = 0,
  val encryptionScheme: String = CloudBackupConstants.ENCRYPTION_DISCLOSURE_LABEL,
  val includedCategories: List<String> = emptyList(),
  val entries: List<BackupFileEntry> = emptyList(),
  val managedPdfRecords: List<BackupManagedPdfRecord> = emptyList(),
  val preferences: BackupPreferencesSnapshot = BackupPreferencesSnapshot(),
)

@Serializable
data class SelectedBackupFile(
  val uriString: String,
  val displayName: String,
  val mimeType: String = "application/octet-stream",
  val sizeBytes: Long = 0L,
  val addedAtEpochMs: Long = 0L,
)

@Serializable
data class BackupHistoryRecord(
  val id: String,
  val driveFileId: String? = null,
  val archiveName: String,
  val createdAtEpochMs: Long,
  val sizeBytes: Long,
  val entryCount: Int = 0,
  val sha256: String = "",
  val status: String,
  val errorMessage: String? = null,
  val isAutomatic: Boolean = false,
)

data class CloudBackupSettings(
  val autoBackupEnabled: Boolean = false,
  val autoBackupIntervalDays: Int = 7,
  val wifiOnly: Boolean = true,
  val includeLibraryPdfs: Boolean = true,
  val includeBookMaker: Boolean = true,
  val includeImageProjects: Boolean = true,
  val includeOcrProjects: Boolean = true,
  val includeSignatures: Boolean = true,
  val includePreferences: Boolean = true,
  val selectedExtraFiles: List<SelectedBackupFile> = emptyList(),
  val lastBackupAtMs: Long? = null,
  val lastBackupSizeBytes: Long = 0L,
  val lastBackupName: String? = null,
  val lastBackupSha256: String? = null,
  val lastBackupStatus: String = "Not backed up yet",
  val lastBackupError: String? = null,
  val lastRestoreAtMs: Long? = null,
  val lastDriveFolderId: String? = null,
  val hasSeenIntroDialog: Boolean = false,
  val homeCardDismissed: Boolean = false,
)

data class RemoteBackupItem(
  val driveFileId: String,
  val name: String,
  val sizeBytes: Long,
  val createdAtEpochMs: Long,
  val backupId: String = "",
  val backupVersion: Int = CloudBackupConstants.BACKUP_FORMAT_VERSION,
  val appVersionName: String = "",
  val ownerUid: String = "",
  val entryCount: Int = 0,
  val sha256: String = "",
  val description: String = "",
)

enum class RestoreConflictPolicy(val label: String, val subtitle: String) {
  KEEP_EXISTING(
    label = "Keep existing (Recommended)",
    subtitle = "Skip items already on this device so nothing is overwritten.",
  ),
  DUPLICATE_COPY(
    label = "Keep both copies",
    subtitle = "Restore conflicting files alongside existing ones with a new name.",
  ),
  REPLACE_EXISTING(
    label = "Replace existing",
    subtitle = "Overwrite matching local files after creating a rollback copy.",
  ),
}

data class RestoreSummary(
  val backupName: String,
  val restoredPdfFiles: Int = 0,
  val restoredBookProjects: Int = 0,
  val restoredImageProjects: Int = 0,
  val restoredOcrProjects: Int = 0,
  val restoredSignatures: Int = 0,
  val restoredCustomFonts: Int = 0,
  val restoredUserSelectedFiles: Int = 0,
  val restoredPreferences: Boolean = false,
  val skippedDuplicates: Int = 0,
  val renamedDuplicates: Int = 0,
  val failedEntries: List<String> = emptyList(),
  val rolledBack: Boolean = false,
) {
  val totalRestoredItems: Int
    get() =
      restoredPdfFiles +
        restoredBookProjects +
        restoredImageProjects +
        restoredOcrProjects +
        restoredSignatures +
        restoredCustomFonts +
        restoredUserSelectedFiles
}

sealed interface BackupOperationProgress {
  data object Idle : BackupOperationProgress

  data class Collecting(val label: String = "Collecting supported files…") : BackupOperationProgress

  data class Archiving(val percent: Int) : BackupOperationProgress

  data object Validating : BackupOperationProgress

  data class Uploading(val percent: Int) : BackupOperationProgress

  data object Verifying : BackupOperationProgress

  data class Downloading(val percent: Int) : BackupOperationProgress

  data class Restoring(val percent: Int) : BackupOperationProgress

  data class Completed(val message: String) : BackupOperationProgress

  data class Failed(val message: String) : BackupOperationProgress
}

data class LocalBackupArchive(
  val file: java.io.File,
  val manifest: BackupManifest,
  val sha256: String,
  val sizeBytes: Long,
)

fun maskEmailForMetadata(email: String): String {
  val trimmed = email.trim()
  val at = trimmed.indexOf('@')
  if (at <= 1 || at >= trimmed.length - 1) return "***"
  val local = trimmed.substring(0, at)
  val domain = trimmed.substring(at)
  val prefix = local.take(2)
  return "$prefix***$domain"
}

fun formatBackupBytes(bytes: Long): String {
  if (bytes <= 0L) return "0 B"
  val kb = 1024.0
  val mb = kb * 1024.0
  val gb = mb * 1024.0
  return when {
    bytes >= gb -> String.format(java.util.Locale.US, "%.2f GB", bytes / gb)
    bytes >= mb -> String.format(java.util.Locale.US, "%.2f MB", bytes / mb)
    bytes >= kb -> String.format(java.util.Locale.US, "%.1f KB", bytes / kb)
    else -> "$bytes B"
  }
}
