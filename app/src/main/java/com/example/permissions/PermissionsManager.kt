package com.example.permissions

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import com.example.notifications.NotificationPermissionHelper
import com.example.notifications.NotificationPermissionStatus
import com.example.notifications.SmartNotificationManager
import com.example.storage.SaveUriResult
import com.example.storage.StorageAccessManager
import com.example.storage.StorageAccessStatus
import com.example.storage.StorageGrantOutcome
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Version-aware storage and media access tier aligned with Google Play Developer Program policies.
 *
 * Pocket PDF intentionally uses zero-permission system pickers (Android Photo Picker and Storage
 * Access Framework) plus optional persistent SAF folder grants instead of declaring prohibited
 * broad permissions (`READ_EXTERNAL_STORAGE`, `WRITE_EXTERNAL_STORAGE`, `READ_MEDIA_IMAGES`,
 * `READ_MEDIA_VIDEO`).
 */
enum class AndroidStorageTier {
  LEGACY_API_UNDER_29,
  SCOPED_ANDROID_10_TO_12,
  MODERN_ANDROID_13_PLUS,
}

enum class AccessCapability {
  DOCUMENT_FOLDER_ACCESS,
  DOCUMENT_PICKER_AND_EXPORT,
  MEDIA_PHOTO_PICKER,
  NOTIFICATIONS,
}

data class UnifiedPermissionState(
  val apiLevel: Int,
  val storageTier: AndroidStorageTier,
  val notificationStatus: NotificationPermissionStatus,
  val storageAccessStatus: StorageAccessStatus,
  val isPhotoPickerAvailable: Boolean,
  val canAccessAndSaveDocuments: Boolean = true,
  val hasPersistentFolderAccess: Boolean = storageAccessStatus.hasStoragePermission,
  val prohibitedLegacyPermissionsExcluded: Boolean = true,
)

class PermissionsManager(
  context: Context,
  private val storageAccessManager: StorageAccessManager,
  private val notificationManager: SmartNotificationManager,
  private val sdkIntProvider: () -> Int = { Build.VERSION.SDK_INT },
) {
  private val appContext = context.applicationContext

  private val _unifiedState = MutableStateFlow(computeUnifiedState())
  val unifiedState: StateFlow<UnifiedPermissionState> = _unifiedState.asStateFlow()

  fun resolveStorageTier(sdkInt: Int = sdkIntProvider()): AndroidStorageTier =
    when {
      sdkInt >= Build.VERSION_CODES.TIRAMISU -> AndroidStorageTier.MODERN_ANDROID_13_PLUS
      sdkInt >= Build.VERSION_CODES.Q -> AndroidStorageTier.SCOPED_ANDROID_10_TO_12
      else -> AndroidStorageTier.LEGACY_API_UNDER_29
    }

  private fun computeUnifiedState(): UnifiedPermissionState {
    val sdk = sdkIntProvider()
    val notif = notificationManager.permissionStatus()
    val storage = storageAccessManager.refreshStatus()
    val pickerAvailable =
      runCatching {
        ActivityResultContracts.PickVisualMedia.isPhotoPickerAvailable(appContext)
      }.getOrDefault(false)
    return UnifiedPermissionState(
      apiLevel = sdk,
      storageTier = resolveStorageTier(sdk),
      notificationStatus = notif,
      storageAccessStatus = storage,
      isPhotoPickerAvailable = pickerAvailable,
      canAccessAndSaveDocuments = true,
      hasPersistentFolderAccess = storage.hasStoragePermission,
      prohibitedLegacyPermissionsExcluded = true,
    )
  }

  fun refreshAll(): UnifiedPermissionState {
    val updated = computeUnifiedState()
    _unifiedState.value = updated
    return updated
  }

  /**
   * Returns true if the capability is already granted or available without requiring any new
   * runtime prompt. Ensures callers never overwrite or re-request existing permissions.
   */
  fun isCapabilityAlreadyGranted(capability: AccessCapability): Boolean =
    when (capability) {
      AccessCapability.DOCUMENT_FOLDER_ACCESS -> storageAccessManager.hasExistingStoragePermission()
      AccessCapability.DOCUMENT_PICKER_AND_EXPORT -> true
      AccessCapability.MEDIA_PHOTO_PICKER -> true
      AccessCapability.NOTIFICATIONS -> notificationManager.permissionStatus().canPostSystemNotifications
    }

  /**
   * Returns whether a runtime/SAF consent prompt should be offered for [capability].
   * Always returns false when the capability already exists or when zero-permission system pickers
   * apply (e.g. Photo Picker & SAF single-document pickers).
   */
  fun shouldRequestPermission(capability: AccessCapability): Boolean {
    if (isCapabilityAlreadyGranted(capability)) return false
    return when (capability) {
      AccessCapability.DOCUMENT_FOLDER_ACCESS -> storageAccessManager.shouldOfferStorageAccessPrompt()
      AccessCapability.NOTIFICATIONS -> notificationManager.shouldOfferPermissionPromptAfterTask()
      AccessCapability.DOCUMENT_PICKER_AND_EXPORT -> false
      AccessCapability.MEDIA_PHOTO_PICKER -> false
    }
  }

  fun registerFolderAccessPreservingExisting(uri: Uri?): StorageGrantOutcome {
    val outcome = storageAccessManager.registerGrantedFolderUri(uri, allowOverwrite = false)
    refreshAll()
    return outcome
  }

  fun buildImagePickerRequest(): PickVisualMediaRequest =
    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)

  /**
   * Saves [sourceFile] without overwriting existing files: prefers an already-granted persistent
   * SAF folder first, or Android 10+ MediaStore Downloads when running on API 29+.
   */
  fun saveDocumentSafely(
    sourceFile: File,
    desiredFileName: String,
    mimeType: String = "application/pdf",
  ): Uri? {
    if (!sourceFile.exists()) return null

    if (storageAccessManager.hasExistingStoragePermission()) {
      storageAccessManager.saveFileToGrantedFolder(
        sourceFile = sourceFile,
        desiredFileName = desiredFileName,
        mimeType = mimeType,
      )?.let { return it }
    }

    if (sdkIntProvider() >= Build.VERSION_CODES.Q) {
      return saveToPublicDownloadsMediaStore(sourceFile, desiredFileName, mimeType)
    }

    return null
  }

  private fun saveToPublicDownloadsMediaStore(
    sourceFile: File,
    desiredFileName: String,
    mimeType: String,
  ): Uri? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
    val resolver = appContext.contentResolver
    val cleanName = desiredFileName.trim().ifBlank { "Document.pdf" }
    val values =
      ContentValues().apply {
        put(MediaStore.Downloads.DISPLAY_NAME, cleanName)
        put(MediaStore.Downloads.MIME_TYPE, mimeType)
        put(
          MediaStore.Downloads.RELATIVE_PATH,
          "${Environment.DIRECTORY_DOWNLOADS}/PocketPDF",
        )
        put(MediaStore.Downloads.IS_PENDING, 1)
      }
    val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
    val insertedUri = runCatching { resolver.insert(collection, values) }.getOrNull() ?: return null
    val written =
      runCatching {
        resolver.openOutputStream(insertedUri)?.use { out ->
          sourceFile.inputStream().use { input -> input.copyTo(out) }
        } ?: error("Null output stream")
        val doneValues = ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }
        resolver.update(insertedUri, doneValues, null, null)
        true
      }.getOrDefault(false)

    if (!written) {
      runCatching { resolver.delete(insertedUri, null, null) }
      return null
    }
    return insertedUri
  }

  fun saveDocumentToUriSafely(sourceFile: File, destUri: Uri): SaveUriResult =
    storageAccessManager.copyFileToDestinationUri(sourceFile, destUri)

  fun tryPersistOpenedUri(uri: Uri, writeable: Boolean = false): Boolean =
    storageAccessManager.tryTakePersistableUriPermission(uri, writeable)

  fun openNotificationSettings(): Boolean =
    NotificationPermissionHelper.openSystemNotificationSettings(appContext)
}
