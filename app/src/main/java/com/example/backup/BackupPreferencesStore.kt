package com.example.backup

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Persists strictly non-sensitive cloud backup preferences and local backup history.
 *
 * Security invariants:
 * - Never stores OAuth access tokens, refresh tokens, passwords, or client secrets.
 * - Excluded from OS Auto Backup & device transfer in `backup_rules.xml` and `data_extraction_rules.xml`.
 */
class BackupPreferencesStore(context: Context) {
  private val appContext = context.applicationContext
  private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
  private val json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    prettyPrint = false
  }

  private val _settings = MutableStateFlow(readSettings())
  val settings: StateFlow<CloudBackupSettings> = _settings.asStateFlow()

  private val _history = MutableStateFlow(readHistory())
  val history: StateFlow<List<BackupHistoryRecord>> = _history.asStateFlow()

  fun currentSettings(): CloudBackupSettings = _settings.value

  fun currentHistory(): List<BackupHistoryRecord> = _history.value

  fun updateSettings(transform: (CloudBackupSettings) -> CloudBackupSettings): CloudBackupSettings {
    val updated = transform(_settings.value)
    writeSettings(updated)
    _settings.value = updated
    return updated
  }

  fun recordBackupEvent(entry: BackupHistoryRecord) {
    val next = (listOf(entry) + _history.value.filterNot { it.id == entry.id }).take(MAX_HISTORY_ITEMS)
    prefs.edit().putString(KEY_HISTORY_JSON, json.encodeToString(next)).apply()
    _history.value = next
  }

  fun removeHistoryByDriveFileId(driveFileId: String) {
    val next = _history.value.filterNot { it.driveFileId == driveFileId }
    prefs.edit().putString(KEY_HISTORY_JSON, json.encodeToString(next)).apply()
    _history.value = next
  }

  fun addSelectedExtraFile(file: SelectedBackupFile) {
    updateSettings { cur ->
      val deduped = cur.selectedExtraFiles.filterNot { it.uriString == file.uriString }
      cur.copy(selectedExtraFiles = (listOf(file) + deduped).take(MAX_EXTRA_FILES))
    }
  }

  fun removeSelectedExtraFile(uriString: String) {
    updateSettings { cur ->
      cur.copy(selectedExtraFiles = cur.selectedExtraFiles.filterNot { it.uriString == uriString })
    }
  }

  fun clearCachedFolderId() {
    updateSettings { it.copy(lastDriveFolderId = null) }
  }

  fun clearAccountSessionMetadata() {
    // Keep non-sensitive user preferences (category toggles, intro seen) but clear account-scoped Drive folder cache
    updateSettings { cur ->
      cur.copy(
        autoBackupEnabled = false,
        lastDriveFolderId = null,
      )
    }
  }

  fun markIntroDialogSeen() {
    if (!_settings.value.hasSeenIntroDialog) {
      updateSettings { it.copy(hasSeenIntroDialog = true) }
    }
  }

  fun setHomeCardDismissed(dismissed: Boolean) {
    if (_settings.value.homeCardDismissed != dismissed) {
      updateSettings { it.copy(homeCardDismissed = dismissed) }
    }
  }

  private fun readSettings(): CloudBackupSettings {
    val extraFilesRaw = prefs.getString(KEY_SELECTED_EXTRA_FILES, null)
    val extraFiles =
      if (extraFilesRaw.isNullOrBlank()) {
        emptyList()
      } else {
        runCatching { json.decodeFromString<List<SelectedBackupFile>>(extraFilesRaw) }
          .getOrDefault(emptyList())
      }
    return CloudBackupSettings(
      autoBackupEnabled = prefs.getBoolean(KEY_AUTO_BACKUP_ENABLED, false),
      autoBackupIntervalDays = prefs.getInt(KEY_AUTO_BACKUP_INTERVAL_DAYS, 7).coerceIn(1, 30),
      wifiOnly = prefs.getBoolean(KEY_WIFI_ONLY, true),
      includeLibraryPdfs = prefs.getBoolean(KEY_INCLUDE_PDFS, true),
      includeBookMaker = prefs.getBoolean(KEY_INCLUDE_BOOK_MAKER, true),
      includeImageProjects = prefs.getBoolean(KEY_INCLUDE_IMAGE_PROJECTS, true),
      includeOcrProjects = prefs.getBoolean(KEY_INCLUDE_OCR_PROJECTS, true),
      includeSignatures = prefs.getBoolean(KEY_INCLUDE_SIGNATURES, true),
      includePreferences = prefs.getBoolean(KEY_INCLUDE_PREFS, true),
      selectedExtraFiles = extraFiles,
      lastBackupAtMs = prefs.getLong(KEY_LAST_BACKUP_AT_MS, 0L).takeIf { it > 0L },
      lastBackupSizeBytes = prefs.getLong(KEY_LAST_BACKUP_SIZE_BYTES, 0L).coerceAtLeast(0L),
      lastBackupName = prefs.getString(KEY_LAST_BACKUP_NAME, null),
      lastBackupSha256 = prefs.getString(KEY_LAST_BACKUP_SHA256, null),
      lastBackupStatus = prefs.getString(KEY_LAST_BACKUP_STATUS, null) ?: "Not backed up yet",
      lastBackupError = prefs.getString(KEY_LAST_BACKUP_ERROR, null),
      lastRestoreAtMs = prefs.getLong(KEY_LAST_RESTORE_AT_MS, 0L).takeIf { it > 0L },
      lastDriveFolderId = prefs.getString(KEY_LAST_DRIVE_FOLDER_ID, null),
      hasSeenIntroDialog = prefs.getBoolean(KEY_HAS_SEEN_INTRO_DIALOG, false),
      homeCardDismissed = prefs.getBoolean(KEY_HOME_CARD_DISMISSED, false),
    )
  }

  private fun writeSettings(s: CloudBackupSettings) {
    prefs.edit()
      .putBoolean(KEY_AUTO_BACKUP_ENABLED, s.autoBackupEnabled)
      .putInt(KEY_AUTO_BACKUP_INTERVAL_DAYS, s.autoBackupIntervalDays.coerceIn(1, 30))
      .putBoolean(KEY_WIFI_ONLY, s.wifiOnly)
      .putBoolean(KEY_INCLUDE_PDFS, s.includeLibraryPdfs)
      .putBoolean(KEY_INCLUDE_BOOK_MAKER, s.includeBookMaker)
      .putBoolean(KEY_INCLUDE_IMAGE_PROJECTS, s.includeImageProjects)
      .putBoolean(KEY_INCLUDE_OCR_PROJECTS, s.includeOcrProjects)
      .putBoolean(KEY_INCLUDE_SIGNATURES, s.includeSignatures)
      .putBoolean(KEY_INCLUDE_PREFS, s.includePreferences)
      .putString(KEY_SELECTED_EXTRA_FILES, json.encodeToString(s.selectedExtraFiles))
      .putLong(KEY_LAST_BACKUP_AT_MS, s.lastBackupAtMs ?: 0L)
      .putLong(KEY_LAST_BACKUP_SIZE_BYTES, s.lastBackupSizeBytes.coerceAtLeast(0L))
      .putString(KEY_LAST_BACKUP_NAME, s.lastBackupName)
      .putString(KEY_LAST_BACKUP_SHA256, s.lastBackupSha256)
      .putString(KEY_LAST_BACKUP_STATUS, s.lastBackupStatus)
      .putString(KEY_LAST_BACKUP_ERROR, s.lastBackupError)
      .putLong(KEY_LAST_RESTORE_AT_MS, s.lastRestoreAtMs ?: 0L)
      .putString(KEY_LAST_DRIVE_FOLDER_ID, s.lastDriveFolderId)
      .putBoolean(KEY_HAS_SEEN_INTRO_DIALOG, s.hasSeenIntroDialog)
      .putBoolean(KEY_HOME_CARD_DISMISSED, s.homeCardDismissed)
      .apply()
  }

  private fun readHistory(): List<BackupHistoryRecord> {
    val raw = prefs.getString(KEY_HISTORY_JSON, null) ?: return emptyList()
    return runCatching { json.decodeFromString<List<BackupHistoryRecord>>(raw) }
      .getOrDefault(emptyList())
  }

  companion object {
    const val PREFS_NAME = "pocket_pdf_cloud_backup_prefs"
    private const val MAX_HISTORY_ITEMS = 20
    private const val MAX_EXTRA_FILES = 30

    private const val KEY_AUTO_BACKUP_ENABLED = "auto_backup_enabled"
    private const val KEY_AUTO_BACKUP_INTERVAL_DAYS = "auto_backup_interval_days"
    private const val KEY_WIFI_ONLY = "wifi_only"
    private const val KEY_INCLUDE_PDFS = "include_library_pdfs"
    private const val KEY_INCLUDE_BOOK_MAKER = "include_book_maker"
    private const val KEY_INCLUDE_IMAGE_PROJECTS = "include_image_projects"
    private const val KEY_INCLUDE_OCR_PROJECTS = "include_ocr_projects"
    private const val KEY_INCLUDE_SIGNATURES = "include_signatures"
    private const val KEY_INCLUDE_PREFS = "include_preferences"
    private const val KEY_SELECTED_EXTRA_FILES = "selected_extra_files_json"
    private const val KEY_LAST_BACKUP_AT_MS = "last_backup_at_ms"
    private const val KEY_LAST_BACKUP_SIZE_BYTES = "last_backup_size_bytes"
    private const val KEY_LAST_BACKUP_NAME = "last_backup_name"
    private const val KEY_LAST_BACKUP_SHA256 = "last_backup_sha256"
    private const val KEY_LAST_BACKUP_STATUS = "last_backup_status"
    private const val KEY_LAST_BACKUP_ERROR = "last_backup_error"
    private const val KEY_LAST_RESTORE_AT_MS = "last_restore_at_ms"
    private const val KEY_LAST_DRIVE_FOLDER_ID = "last_drive_folder_id"
    private const val KEY_HAS_SEEN_INTRO_DIALOG = "has_seen_intro_dialog"
    private const val KEY_HOME_CARD_DISMISSED = "home_card_dismissed"
    private const val KEY_HISTORY_JSON = "backup_history_json"
  }
}
