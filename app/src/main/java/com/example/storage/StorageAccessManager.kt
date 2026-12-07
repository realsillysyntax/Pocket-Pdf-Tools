package com.example.storage

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.provider.DocumentsContract
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class PersistedPermissionRecord(
  val uri: Uri,
  val isReadPermission: Boolean,
  val isWritePermission: Boolean,
)

data class StorageAccessStatus(
  val hasStoragePermission: Boolean = false,
  val hasReadAccess: Boolean = false,
  val hasWriteAccess: Boolean = false,
  val grantedFolderUri: Uri? = null,
  val grantedFolderName: String? = null,
  val hasShownPrompt: Boolean = false,
  val userDeclined: Boolean = false,
) {
  val hasFullReadWriteAccess: Boolean
    get() = hasStoragePermission && hasReadAccess && hasWriteAccess
}

enum class StorageGrantOutcome {
  GRANTED,
  ALREADY_EXISTS_PRESERVED,
  CANCELLED_OR_FAILED,
}

data class PersistedFolderPdf(
  val documentUri: Uri,
  val displayName: String,
  val sizeBytes: Long,
)

data class PersistedFolderDocument(
  val documentUri: Uri,
  val displayName: String,
  val mimeType: String,
  val format: com.example.document.DocumentFormat,
  val sizeBytes: Long,
)

sealed interface SaveUriResult {
  data class Success(val bytesWritten: Long) : SaveUriResult

  data class PermissionDenied(val message: String) : SaveUriResult

  data class SourceMissing(val message: String) : SaveUriResult

  data class WriteFailed(val message: String) : SaveUriResult
}

class StorageAccessManager(
  context: Context,
  private val nowProvider: () -> Long = System::currentTimeMillis,
  private val persistedPermissionsProvider: (() -> List<PersistedPermissionRecord>)? = null,
  private val takePersistablePermissionAction: ((Uri, Int) -> Unit)? = null,
) {
  private val appContext = context.applicationContext
  private val prefs: SharedPreferences =
    appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  private val _status = MutableStateFlow(computeStatus())
  val status: StateFlow<StorageAccessStatus> = _status.asStateFlow()

  private fun readPersistedPermissions(): List<PersistedPermissionRecord> {
    if (persistedPermissionsProvider != null) {
      return persistedPermissionsProvider.invoke()
    }
    return runCatching {
      appContext.contentResolver.persistedUriPermissions.map { perm ->
        PersistedPermissionRecord(
          uri = perm.uri,
          isReadPermission = perm.isReadPermission,
          isWritePermission = perm.isWritePermission,
        )
      }
    }.getOrDefault(emptyList())
  }

  private fun computeStatus(): StorageAccessStatus {
    val persisted = readPersistedPermissions()
    val savedUriStr = prefs.getString(KEY_GRANTED_FOLDER_URI, null)
    val savedUri = savedUriStr?.let { runCatching { Uri.parse(it) }.getOrNull() }

    val matchingSaved =
      if (savedUri != null) {
        persisted.firstOrNull {
          it.uri == savedUri && (it.isReadPermission || it.isWritePermission)
        }
      } else {
        null
      }

    val activeRecord =
      matchingSaved
        ?: persisted.firstOrNull { it.isReadPermission && it.isWritePermission }
        ?: persisted.firstOrNull { it.isReadPermission || it.isWritePermission }

    val hasPermission = activeRecord != null
    val resolvedName =
      if (activeRecord != null) {
        prefs.getString(KEY_GRANTED_FOLDER_NAME, null)
          ?.takeIf { it.isNotBlank() }
          ?: extractReadableFolderName(activeRecord.uri)
      } else {
        null
      }

    return StorageAccessStatus(
      hasStoragePermission = hasPermission,
      hasReadAccess = activeRecord?.isReadPermission == true,
      hasWriteAccess = activeRecord?.isWritePermission == true,
      grantedFolderUri = activeRecord?.uri,
      grantedFolderName = resolvedName,
      hasShownPrompt = prefs.getBoolean(KEY_HAS_SHOWN_PROMPT, false),
      userDeclined = prefs.getBoolean(KEY_USER_DECLINED, false),
    )
  }

  fun refreshStatus(): StorageAccessStatus {
    val fresh = computeStatus()
    _status.value = fresh
    return fresh
  }

  fun hasExistingStoragePermission(): Boolean {
    return refreshStatus().hasStoragePermission
  }

  fun shouldOfferStorageAccessPrompt(): Boolean {
    val current = refreshStatus()
    // Never re-ask or overwrite when storage & access permissions already exist.
    if (current.hasStoragePermission) return false
    return !current.hasShownPrompt && !current.userDeclined
  }

  fun recordExplanationShown() {
    prefs.edit()
      .putBoolean(KEY_HAS_SHOWN_PROMPT, true)
      .putLong(KEY_LAST_PROMPTED_AT, nowProvider())
      .apply()
    refreshStatus()
  }

  fun recordUserDeclined() {
    prefs.edit()
      .putBoolean(KEY_HAS_SHOWN_PROMPT, true)
      .putBoolean(KEY_USER_DECLINED, true)
      .putLong(KEY_LAST_PROMPTED_AT, nowProvider())
      .apply()
    refreshStatus()
  }

  /**
   * Registers a granted Storage Access Framework folder URI with persistent read + write access.
   *
   * Strict non-overwrite rule: If an active storage/access permission already exists and
   * [allowOverwrite] is false, this method preserves the existing permission and returns
   * [StorageGrantOutcome.ALREADY_EXISTS_PRESERVED] without modifying or overwriting it.
   */
  fun registerGrantedFolderUri(
    uri: Uri?,
    allowOverwrite: Boolean = false,
  ): StorageGrantOutcome {
    val existing = refreshStatus()
    if (existing.hasStoragePermission && !allowOverwrite) {
      return StorageGrantOutcome.ALREADY_EXISTS_PRESERVED
    }

    if (uri == null) {
      if (!existing.hasStoragePermission) {
        recordUserDeclined()
      }
      return StorageGrantOutcome.CANCELLED_OR_FAILED
    }

    val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
    val persistedOk =
      runCatching {
        if (takePersistablePermissionAction != null) {
          takePersistablePermissionAction.invoke(uri, flags)
        } else {
          appContext.contentResolver.takePersistableUriPermission(uri, flags)
        }
      }.isSuccess

    if (!persistedOk) {
      return StorageGrantOutcome.CANCELLED_OR_FAILED
    }

    val folderName = extractReadableFolderName(uri)
    prefs.edit()
      .putString(KEY_GRANTED_FOLDER_URI, uri.toString())
      .putString(KEY_GRANTED_FOLDER_NAME, folderName)
      .putBoolean(KEY_HAS_SHOWN_PROMPT, true)
      .putBoolean(KEY_USER_DECLINED, false)
      .putLong(KEY_LAST_PROMPTED_AT, nowProvider())
      .apply()

    refreshStatus()
    return StorageGrantOutcome.GRANTED
  }

  fun listDocumentsInGrantedFolder(): List<PersistedFolderDocument> {
    val current = refreshStatus()
    val treeUri = current.grantedFolderUri ?: return emptyList()
    if (!current.hasReadAccess) return emptyList()

    return runCatching {
      val docId = DocumentsContract.getTreeDocumentId(treeUri)
      val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, docId)
      val projection =
        arrayOf(
          DocumentsContract.Document.COLUMN_DOCUMENT_ID,
          DocumentsContract.Document.COLUMN_DISPLAY_NAME,
          DocumentsContract.Document.COLUMN_MIME_TYPE,
          DocumentsContract.Document.COLUMN_SIZE,
        )
      buildList {
        appContext.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
          val idCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
          val nameCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
          val mimeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
          val sizeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
          while (cursor.moveToNext()) {
            val childId = if (idCol >= 0) cursor.getString(idCol) else null
            val name = if (nameCol >= 0) cursor.getString(nameCol) else "Document"
            val mime = if (mimeCol >= 0) cursor.getString(mimeCol) else ""
            val size = if (sizeCol >= 0) cursor.getLong(sizeCol) else 0L
            val resolvedFmt =
              com.example.document.DocumentFormat.fromExtension(name.substringAfterLast('.', ""))
                ?: com.example.document.DocumentFormat.fromMimeType(mime)
            if (!childId.isNullOrBlank() && resolvedFmt != null && resolvedFmt != com.example.document.DocumentFormat.UNSUPPORTED) {
              val itemUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, childId)
              add(
                PersistedFolderDocument(
                  documentUri = itemUri,
                  displayName = name,
                  mimeType = resolvedFmt.primaryMimeType,
                  format = resolvedFmt,
                  sizeBytes = size,
                )
              )
            }
          }
        }
      }
    }.getOrDefault(emptyList())
  }

  fun listPdfDocumentsInGrantedFolder(): List<PersistedFolderPdf> =
    listDocumentsInGrantedFolder()
      .filter { it.format == com.example.document.DocumentFormat.PDF }
      .map {
        PersistedFolderPdf(
          documentUri = it.documentUri,
          displayName = it.displayName,
          sizeBytes = it.sizeBytes,
        )
      }

  fun tryTakePersistableUriPermission(uri: Uri, writeable: Boolean = false): Boolean {
    val flags =
      if (writeable) {
        Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
      } else {
        Intent.FLAG_GRANT_READ_URI_PERMISSION
      }
    return runCatching {
      if (takePersistablePermissionAction != null) {
        takePersistablePermissionAction.invoke(uri, flags)
      } else {
        appContext.contentResolver.takePersistableUriPermission(uri, flags)
      }
    }.isSuccess
  }

  fun checkUriAccessible(uri: Uri): Boolean =
    runCatching {
      appContext.contentResolver.openAssetFileDescriptor(uri, "r")?.use { true } ?: false
    }.getOrDefault(false)

  fun copyFileToDestinationUri(sourceFile: File, destUri: Uri): SaveUriResult {
    if (!sourceFile.exists() || !sourceFile.canRead()) {
      return SaveUriResult.SourceMissing("Source file is missing or was deleted.")
    }
    return try {
      appContext.contentResolver.openOutputStream(destUri)?.use { out ->
        sourceFile.inputStream().use { input ->
          val copied = input.copyTo(out)
          out.flush()
          SaveUriResult.Success(copied)
        }
      } ?: SaveUriResult.WriteFailed("Destination provider returned a null output stream.")
    } catch (se: SecurityException) {
      SaveUriResult.PermissionDenied(
        se.localizedMessage ?: "Permission denied for destination location."
      )
    } catch (e: Exception) {
      SaveUriResult.WriteFailed(
        e.localizedMessage ?: "Unable to write file to selected destination."
      )
    }
  }

  fun saveFileToGrantedFolder(
    sourceFile: File,
    desiredFileName: String,
    mimeType: String = "application/pdf",
  ): Uri? {
    val current = refreshStatus()
    val treeUri = current.grantedFolderUri ?: return null
    if (!current.hasWriteAccess || !sourceFile.exists()) return null

    return runCatching {
      val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
      val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, rootDocId)
      val existingNames =
        listDocumentsInGrantedFolder().map { it.displayName.lowercase() }.toSet()
      val nonOverwritingName = ensureNonOverwritingFileName(desiredFileName, existingNames)

      val createdUri =
        DocumentsContract.createDocument(
          appContext.contentResolver,
          parentDocUri,
          mimeType,
          nonOverwritingName,
        ) ?: return null

      appContext.contentResolver.openOutputStream(createdUri)?.use { out ->
        sourceFile.inputStream().use { input -> input.copyTo(out) }
      }
      createdUri
    }.getOrNull()
  }

  fun resetForTests() {
    prefs.edit().clear().commit()
    _status.value = computeStatus()
  }

  companion object {
    const val PREFS_NAME = "pocket_pdf_storage_access_prefs"
    private const val KEY_GRANTED_FOLDER_URI = "storage_granted_folder_uri"
    private const val KEY_GRANTED_FOLDER_NAME = "storage_granted_folder_name"
    private const val KEY_HAS_SHOWN_PROMPT = "storage_has_shown_prompt"
    private const val KEY_USER_DECLINED = "storage_user_declined"
    private const val KEY_LAST_PROMPTED_AT = "storage_last_prompted_at"

    fun extractReadableFolderName(uri: Uri): String {
      val last = uri.lastPathSegment?.substringAfterLast(':')?.trim().orEmpty()
      if (last.isNotBlank()) {
        return last.substringAfterLast('/').ifBlank { "Selected Folder" }
      }
      return "Selected Folder"
    }

    fun ensureNonOverwritingFileName(
      desiredName: String,
      existingLowerNames: Set<String>,
    ): String {
      val clean = desiredName.trim().ifBlank { "Document.pdf" }
      if (clean.lowercase() !in existingLowerNames) return clean
      val dotIdx = clean.lastIndexOf('.')
      val base = if (dotIdx > 0) clean.substring(0, dotIdx) else clean
      val ext = if (dotIdx > 0) clean.substring(dotIdx) else ""
      var suffix = 1
      while ("${base}_$suffix$ext".lowercase() in existingLowerNames) {
        suffix++
      }
      return "${base}_$suffix$ext"
    }
  }
}
