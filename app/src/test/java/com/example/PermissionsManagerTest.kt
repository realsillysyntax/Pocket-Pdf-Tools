package com.example

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.PocketPdfDatabase
import com.example.notifications.NotificationPreferencesStore
import com.example.notifications.SmartNotificationManager
import com.example.permissions.AccessCapability
import com.example.permissions.AndroidStorageTier
import com.example.permissions.PermissionsManager
import com.example.storage.PersistedPermissionRecord
import com.example.storage.StorageAccessManager
import com.example.storage.StorageGrantOutcome
import kotlinx.coroutines.Dispatchers
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PermissionsManagerTest {

  private lateinit var context: Context
  private lateinit var db: PocketPdfDatabase
  private lateinit var notifPrefs: NotificationPreferencesStore

  @Before
  fun setUp() {
    context = ApplicationProvider.getApplicationContext()
    notifPrefs = NotificationPreferencesStore(context)
    notifPrefs.resetForTests()
    context.getSharedPreferences(StorageAccessManager.PREFS_NAME, Context.MODE_PRIVATE)
      .edit()
      .clear()
      .commit()
    db =
      Room.inMemoryDatabaseBuilder(context, PocketPdfDatabase::class.java)
        .allowMainThreadQueries()
        .build()
  }

  @After
  fun tearDown() {
    db.close()
    notifPrefs.resetForTests()
    context.getSharedPreferences(StorageAccessManager.PREFS_NAME, Context.MODE_PRIVATE)
      .edit()
      .clear()
      .commit()
  }

  @Test
  fun `PermissionsManager resolves storage tiers across Android versions cleanly`() {
    val activePerms = mutableListOf<PersistedPermissionRecord>()
    val storageMgr =
      StorageAccessManager(
        context = context,
        persistedPermissionsProvider = { activePerms.toList() },
      )
    val notifMgr =
      SmartNotificationManager(
        context = context,
        notificationDao = db.appNotificationDao(),
        preferencesStore = notifPrefs,
        ioDispatcher = Dispatchers.Unconfined,
      )
    val mgr = PermissionsManager(context, storageMgr, notifMgr)

    assertEquals(AndroidStorageTier.LEGACY_API_UNDER_29, mgr.resolveStorageTier(24))
    assertEquals(AndroidStorageTier.LEGACY_API_UNDER_29, mgr.resolveStorageTier(28))
    assertEquals(AndroidStorageTier.SCOPED_ANDROID_10_TO_12, mgr.resolveStorageTier(29))
    assertEquals(AndroidStorageTier.SCOPED_ANDROID_10_TO_12, mgr.resolveStorageTier(32))
    assertEquals(AndroidStorageTier.MODERN_ANDROID_13_PLUS, mgr.resolveStorageTier(33))
    assertEquals(AndroidStorageTier.MODERN_ANDROID_13_PLUS, mgr.resolveStorageTier(36))
  }

  @Test
  fun `PermissionsManager enforces non-overwrite and zero-permission Play-compliant pickers`() {
    val activePerms = mutableListOf<PersistedPermissionRecord>()
    val storageMgr =
      StorageAccessManager(
        context = context,
        persistedPermissionsProvider = { activePerms.toList() },
        takePersistablePermissionAction = { uri, flags ->
          activePerms.add(
            PersistedPermissionRecord(
              uri = uri,
              isReadPermission = (flags and Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0,
              isWritePermission = (flags and Intent.FLAG_GRANT_WRITE_URI_PERMISSION) != 0,
            )
          )
        },
      )
    val notifMgr =
      SmartNotificationManager(
        context = context,
        notificationDao = db.appNotificationDao(),
        preferencesStore = notifPrefs,
        ioDispatcher = Dispatchers.Unconfined,
        sdkIntProvider = { Build.VERSION_CODES.TIRAMISU },
        systemDeliveryChecker = { false },
      )
    val pm = PermissionsManager(context, storageMgr, notifMgr)

    // Zero-permission document & media capabilities are always ready without prompting
    assertTrue(pm.isCapabilityAlreadyGranted(AccessCapability.DOCUMENT_PICKER_AND_EXPORT))
    assertTrue(pm.isCapabilityAlreadyGranted(AccessCapability.MEDIA_PHOTO_PICKER))
    assertFalse(pm.shouldRequestPermission(AccessCapability.DOCUMENT_PICKER_AND_EXPORT))
    assertFalse(pm.shouldRequestPermission(AccessCapability.MEDIA_PHOTO_PICKER))

    // Persistent folder access can be requested before grant, then preserved without overwrite
    assertFalse(pm.isCapabilityAlreadyGranted(AccessCapability.DOCUMENT_FOLDER_ACCESS))
    assertTrue(pm.shouldRequestPermission(AccessCapability.DOCUMENT_FOLDER_ACCESS))

    val folderA = Uri.parse("content://com.android.externalstorage.documents/tree/primary%3ADocuments")
    val folderB = Uri.parse("content://com.android.externalstorage.documents/tree/primary%3ADownload")

    assertEquals(StorageGrantOutcome.GRANTED, pm.registerFolderAccessPreservingExisting(folderA))
    assertTrue(pm.isCapabilityAlreadyGranted(AccessCapability.DOCUMENT_FOLDER_ACCESS))
    assertFalse(pm.shouldRequestPermission(AccessCapability.DOCUMENT_FOLDER_ACCESS))

    assertEquals(
      StorageGrantOutcome.ALREADY_EXISTS_PRESERVED,
      pm.registerFolderAccessPreservingExisting(folderB),
    )
    assertEquals(folderA, pm.unifiedState.value.storageAccessStatus.grantedFolderUri)
    assertTrue(pm.unifiedState.value.prohibitedLegacyPermissionsExcluded)
  }

  @Test
  fun `App manifest preserves existing permissions and excludes prohibited broad storage permissions`() {
    val pkgInfo =
      context.packageManager.getPackageInfo(
        context.packageName,
        PackageManager.GET_PERMISSIONS,
      )
    val requested = pkgInfo.requestedPermissions?.toSet() ?: emptySet()

    // Existing permissions preserved
    assertTrue(Manifest.permission.INTERNET in requested)
    assertTrue(Manifest.permission.ACCESS_NETWORK_STATE in requested)
    assertTrue(Manifest.permission.POST_NOTIFICATIONS in requested)

    // Google Play policy: broad storage/media permissions must not be requested
    assertFalse(Manifest.permission.READ_EXTERNAL_STORAGE in requested)
    assertFalse(Manifest.permission.WRITE_EXTERNAL_STORAGE in requested)
    assertFalse("android.permission.READ_MEDIA_IMAGES" in requested)
    assertFalse("android.permission.READ_MEDIA_VIDEO" in requested)
    assertFalse("android.permission.MANAGE_EXTERNAL_STORAGE" in requested)
  }
}
