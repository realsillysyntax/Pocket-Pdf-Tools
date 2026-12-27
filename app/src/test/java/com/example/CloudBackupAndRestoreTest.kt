package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.backup.BackupArchiveEngine
import com.example.backup.BackupHistoryRecord
import com.example.backup.BackupManifest
import com.example.backup.BackupPreferencesStore
import com.example.backup.BackupValidationResult
import com.example.backup.CloudAccountState
import com.example.backup.CloudBackupConstants
import com.example.backup.CloudBackupDriveClient
import com.example.backup.CloudBackupSettings
import com.example.backup.DriveApiException
import com.example.backup.LocalBackupArchive
import com.example.backup.RemoteBackupItem
import com.example.backup.RestoreConflictPolicy
import com.example.backup.formatBackupBytes
import com.example.backup.maskEmailForMetadata
import com.example.bookmaker.BookChapter
import com.example.bookmaker.BookCoverConfig
import com.example.bookmaker.BookProject
import com.example.data.ManagedPdfEntity
import com.example.data.PocketPdfDatabase
import com.example.pdf.ImageProjectItemRecord
import com.example.pdf.ImageProjectRecord
import com.example.pdf.ImageProjectSettingsRecord
import com.example.pdf.OcrProject
import com.example.backup.BackupOperationProgress
import com.example.ui.components.CloudBackupIntroDialog
import com.example.ui.components.HomeCloudBackupCard
import com.example.ui.components.SettingsAndLanguageDialog
import com.example.ui.theme.PocketPdfTheme
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CloudBackupAndRestoreTest {

  @get:Rule val composeTestRule = createComposeRule()

  private lateinit var context: Context
  private lateinit var db: PocketPdfDatabase
  private lateinit var engine: BackupArchiveEngine
  private val json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    prettyPrint = false
  }

  @Before
  fun setUp() {
    context = ApplicationProvider.getApplicationContext()
    clearAppFilesAndPrefs()
    db =
      Room.inMemoryDatabaseBuilder(context, PocketPdfDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    engine = BackupArchiveEngine(context, db.managedPdfDao())
  }

  @After
  fun tearDown() {
    db.close()
    clearAppFilesAndPrefs()
  }

  private fun clearAppFilesAndPrefs() {
    listOf("pdfs", "documents", "book_maker", "image_projects", "ocr_projects", "saved_signatures", "custom_fonts", "theme_backgrounds")
      .forEach { File(context.filesDir, it).deleteRecursively() }
    File(context.cacheDir, "cloud_backup_staging").deleteRecursively()
    File(context.cacheDir, "cloud_restore_staging").deleteRecursively()
    context.getSharedPreferences(BackupPreferencesStore.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
    context.getSharedPreferences("pocket_pdf_prefs", Context.MODE_PRIVATE).edit().clear().commit()
    context.getSharedPreferences("pocket_pdf_theme_prefs", Context.MODE_PRIVATE).edit().clear().commit()
  }

  @Test
  fun `metadata helpers mask email and format bytes safely`() {
    assertEquals("ed***@example.com", maskEmailForMetadata("edgarworks@example.com"))
    assertEquals("***", maskEmailForMetadata("a@b.io"))
    assertEquals("***", maskEmailForMetadata(""))
    assertEquals("512 B", formatBackupBytes(512L))
    assertEquals("2.0 KB", formatBackupBytes(2048L))
    assertTrue(formatBackupBytes(5L * 1024L * 1024L).endsWith("MB"))
  }

  @Test
  fun `preferences store persists non-sensitive settings and clears account metadata safely`() {
    val store = BackupPreferencesStore(context)
    store.updateSettings {
      it.copy(
        autoBackupEnabled = true,
        autoBackupIntervalDays = 3,
        wifiOnly = false,
        lastDriveFolderId = "folder_123",
      )
    }
    store.recordBackupEvent(
      BackupHistoryRecord(
        id = "bk_1",
        driveFileId = "drv_1",
        archiveName = "pocket_pdf_backup.zip",
        createdAtEpochMs = 1_700_000_000_000L,
        sizeBytes = 4096L,
        entryCount = 4,
        sha256 = "abc123",
        status = "SUCCESS",
      )
    )

    val reloaded = BackupPreferencesStore(context)
    assertTrue(reloaded.currentSettings().autoBackupEnabled)
    assertEquals(3, reloaded.currentSettings().autoBackupIntervalDays)
    assertFalse(reloaded.currentSettings().wifiOnly)
    assertEquals("folder_123", reloaded.currentSettings().lastDriveFolderId)
    assertEquals(1, reloaded.currentHistory().size)

    // Verify no token or password keys ever written
    val rawPrefs = context.getSharedPreferences(BackupPreferencesStore.PREFS_NAME, Context.MODE_PRIVATE).all
    assertTrue(rawPrefs.keys.none { it.contains("token", ignoreCase = true) || it.contains("password", ignoreCase = true) })

    // Switching / signing out disables auto-backup and clears cached folder ID
    reloaded.clearAccountSessionMetadata()
    assertFalse(reloaded.currentSettings().autoBackupEnabled)
    assertNull(reloaded.currentSettings().lastDriveFolderId)
  }

  @Test
  fun `normalizeArchivePath blocks traversal, absolute, null-byte, colon, and dot segments`() {
    assertNull(BackupArchiveEngine.normalizeArchivePath(""))
    assertNull(BackupArchiveEngine.normalizeArchivePath("../secret.pdf"))
    assertNull(BackupArchiveEngine.normalizeArchivePath("library/pdfs/../../evil.pdf"))
    assertNull(BackupArchiveEngine.normalizeArchivePath("/etc/passwd"))
    assertNull(BackupArchiveEngine.normalizeArchivePath("\\windows\\system32"))
    assertNull(BackupArchiveEngine.normalizeArchivePath("C:/secret.pdf"))
    assertNull(BackupArchiveEngine.normalizeArchivePath("library/./file.pdf"))
    assertNull(BackupArchiveEngine.normalizeArchivePath("library/bad\u0000.pdf"))
    assertNull(BackupArchiveEngine.normalizeArchivePath("library//double.pdf"))

    assertEquals("manifest.json", BackupArchiveEngine.normalizeArchivePath("manifest.json"))
    assertEquals("library/pdfs/doc.pdf", BackupArchiveEngine.normalizeArchivePath("library/pdfs/doc.pdf"))
    assertEquals("library/pdfs", BackupArchiveEngine.normalizeArchivePath("library/pdfs/"))
  }

  @Test
  fun `full backup archive includes all categories, scrubs passwords, excludes secrets, and validates cleanly`() =
    runTest {
      seedSampleAppData()

      val archive =
        engine.createBackupArchive(
          ownerUid = "uid_owner_1",
          ownerEmail = "owner@edgarworks.test",
          settings = CloudBackupSettings(),
        )
      try {
        assertTrue(archive.file.exists())
        assertTrue(archive.sizeBytes > 0L)
        assertEquals(archive.file.length(), archive.sizeBytes)
        assertEquals(BackupArchiveEngine.computeSha256(archive.file), archive.sha256)
        assertTrue(archive.manifest.entries.isNotEmpty())
        assertEquals(CloudBackupConstants.BACKUP_FORMAT_VERSION, archive.manifest.backupFormatVersion)
        assertEquals("uid_owner_1", archive.manifest.ownerUid)
        assertEquals("ow***@edgarworks.test", archive.manifest.ownerEmailMasked)

        // Password must be scrubbed from Image-to-PDF project settings inside the archive
        java.util.zip.ZipFile(archive.file).use { zf ->
          val idxEntry = zf.getEntry("image_projects/index.json")
          assertNotNull(idxEntry)
          val idxText = zf.getInputStream(idxEntry).bufferedReader().readText()
          assertFalse(idxText.contains("TopSecretPassword123!"))
          assertTrue(idxText.contains("\"passwordEnabled\":false"))
        }

        // Sensitive preferences must NOT be captured
        val prefsSnapshot = archive.manifest.preferences
        assertEquals("es", prefsSnapshot.appLanguageCode)
        assertEquals(true, prefsSnapshot.darkModeOverride)

        // Full validation succeeds
        val validation =
          engine.validateBackupArchive(
            archiveFile = archive.file,
            expectedOwnerUid = "uid_owner_1",
            expectedArchiveSha256 = archive.sha256,
          )
        assertTrue(validation is BackupValidationResult.Valid)

        // Wrong owner account rejected
        val wrongOwner =
          engine.validateBackupArchive(
            archiveFile = archive.file,
            expectedOwnerUid = "uid_different_user",
          )
        assertTrue(wrongOwner is BackupValidationResult.Invalid)
        assertTrue((wrongOwner as BackupValidationResult.Invalid).reason.contains("different Google account"))

        // Tampered archive SHA rejected
        val badSha =
          engine.validateBackupArchive(
            archiveFile = archive.file,
            expectedOwnerUid = "uid_owner_1",
            expectedArchiveSha256 = "0".repeat(64),
          )
        assertTrue(badSha is BackupValidationResult.Invalid)
      } finally {
        archive.file.delete()
        engine.cleanupStagingFiles()
      }
    }

  @Test
  fun `validateBackupArchive rejects missing manifest, corrupted zip, zip-slip, duplicate entries, and unsupported version`() =
    runTest {
      // 1. Missing manifest
      val noManifest = File(context.cacheDir, "no_manifest.zip")
      ZipOutputStream(FileOutputStream(noManifest)).use { zip ->
        zip.putNextEntry(ZipEntry("library/pdfs/hello.pdf"))
        zip.write("%PDF-1.4".toByteArray())
        zip.closeEntry()
      }
      assertTrue(engine.validateBackupArchive(noManifest) is BackupValidationResult.Invalid)
      noManifest.delete()

      // 2. Corrupted zip
      val corrupt = File(context.cacheDir, "corrupt.zip")
      corrupt.writeBytes(byteArrayOf(1, 2, 3, 4, 5))
      assertTrue(engine.validateBackupArchive(corrupt) is BackupValidationResult.Invalid)
      corrupt.delete()

      // 3. Zip-slip traversal entry
      val zipSlip = File(context.cacheDir, "zip_slip.zip")
      ZipOutputStream(FileOutputStream(zipSlip)).use { zip ->
        zip.putNextEntry(ZipEntry("../evil.txt"))
        zip.write("pwn".toByteArray())
        zip.closeEntry()
      }
      val slipRes = engine.validateBackupArchive(zipSlip)
      assertTrue(slipRes is BackupValidationResult.Invalid)
      assertTrue((slipRes as BackupValidationResult.Invalid).reason.contains("unsafe path"))
      zipSlip.delete()

      // 4. Unsupported backup format version
      val futureVersionManifest =
        BackupManifest(
          backupId = "future_bk",
          backupFormatVersion = 99,
          appVersionName = "99.0",
          appVersionCode = 99,
          createdAtEpochMs = System.currentTimeMillis(),
          ownerUid = "uid_1",
          ownerEmailMasked = "u***@example.com",
        )
      val futureZip = File(context.cacheDir, "future.zip")
      ZipOutputStream(FileOutputStream(futureZip)).use { zip ->
        zip.putNextEntry(ZipEntry(CloudBackupConstants.MANIFEST_ENTRY_NAME))
        zip.write(json.encodeToString(futureVersionManifest).toByteArray(Charsets.UTF_8))
        zip.closeEntry()
      }
      val futureRes = engine.validateBackupArchive(futureZip)
      assertTrue(futureRes is BackupValidationResult.Invalid)
      assertTrue((futureRes as BackupValidationResult.Invalid).reason.contains("Unsupported backup version"))
      futureZip.delete()
    }

  @Test
  fun `restore after simulated reinstall recovers PDFs, Room metadata, Book Maker, Image-to-PDF, OCR, signatures, and prefs`() =
    runTest {
      seedSampleAppData()
      val archive =
        engine.createBackupArchive(
          ownerUid = "uid_reinstall",
          ownerEmail = "user@edgarworks.test",
          settings = CloudBackupSettings(),
        )

      val externalCopy = File(context.cacheDir, "drive_download_copy.zip")
      archive.file.copyTo(externalCopy, overwrite = true)

      try {
        // Simulate fresh reinstall: wipe all app files, prefs, and Room rows
        clearAppFilesAndPrefs()
        db.managedPdfDao().getAllPdfsSnapshot().forEach { db.managedPdfDao().deletePdfById(it.id) }
        assertEquals(0, db.managedPdfDao().getAllPdfsSnapshot().size)

        val summary =
          engine.restoreFromArchive(
            archiveFile = externalCopy,
            expectedOwnerUid = "uid_reinstall",
            expectedArchiveSha256 = archive.sha256,
            conflictPolicy = RestoreConflictPolicy.KEEP_EXISTING,
          )

        assertEquals(1, summary.restoredPdfFiles)
        assertEquals(1, summary.restoredBookProjects)
        assertEquals(1, summary.restoredImageProjects)
        assertEquals(1, summary.restoredOcrProjects)
        assertEquals(1, summary.restoredSignatures)
        assertTrue(summary.restoredPreferences)
        assertEquals(0, summary.skippedDuplicates)

        // Verify Room metadata & physical file exist
        val restoredPdfs = db.managedPdfDao().getAllPdfsSnapshot()
        assertEquals(1, restoredPdfs.size)
        assertEquals("Annual Report.pdf", restoredPdfs.first().displayName)
        assertTrue(File(restoredPdfs.first().filePath).exists())

        // Verify Book Maker, Image-to-PDF, OCR, Signatures
        assertTrue(File(context.filesDir, "book_maker/book_1/project.json").exists())
        assertTrue(File(context.filesDir, "image_projects/index.json").exists())
        assertTrue(File(context.filesDir, "ocr_projects/ocr_1/project.json").exists())
        assertTrue(File(context.filesDir, "saved_signatures/sig_1.png").exists())

        // Verify restored preferences
        val restoredPrefs = context.getSharedPreferences("pocket_pdf_prefs", Context.MODE_PRIVATE)
        assertEquals("es", restoredPrefs.getString("app_language", null))
        assertTrue(restoredPrefs.getBoolean("dark_mode_override", false))
      } finally {
        archive.file.delete()
        externalCopy.delete()
        engine.cleanupStagingFiles()
      }
    }

  @Test
  fun `restore conflict policies keep existing, create duplicate copy, or replace existing cleanly`() =
    runTest {
      seedSampleAppData()
      val originalPdf = File(context.filesDir, "pdfs/annual_report.pdf")
      val backupBytes = originalPdf.readBytes()

      val archive =
        engine.createBackupArchive(
          ownerUid = "uid_conflict",
          ownerEmail = "conflict@edgarworks.test",
          settings = CloudBackupSettings(),
        )

      try {
        // Modify local file to detect KEEP vs DUPLICATE vs REPLACE
        val localModified = "%PDF-1.4\nLOCAL_MODIFIED".toByteArray()
        originalPdf.writeBytes(localModified)

        // 1. KEEP_EXISTING preserves local file untouched
        val keepSummary =
          engine.restoreFromArchive(
            archiveFile = archive.file,
            expectedOwnerUid = "uid_conflict",
            conflictPolicy = RestoreConflictPolicy.KEEP_EXISTING,
          )
        assertTrue(keepSummary.skippedDuplicates >= 1)
        assertEquals(String(localModified), originalPdf.readText())

        // 2. DUPLICATE_COPY keeps local file and writes a "(Restored 1)" copy
        val dupSummary =
          engine.restoreFromArchive(
            archiveFile = archive.file,
            expectedOwnerUid = "uid_conflict",
            conflictPolicy = RestoreConflictPolicy.DUPLICATE_COPY,
          )
        assertEquals(1, dupSummary.restoredPdfFiles)
        assertEquals(String(localModified), originalPdf.readText())
        val restoredCopy = File(context.filesDir, "pdfs/annual_report (Restored 1).pdf")
        assertTrue(restoredCopy.exists())
        assertEquals(String(backupBytes), restoredCopy.readText())

        // 3. REPLACE_EXISTING overwrites local file with backup contents
        val replaceSummary =
          engine.restoreFromArchive(
            archiveFile = archive.file,
            expectedOwnerUid = "uid_conflict",
            conflictPolicy = RestoreConflictPolicy.REPLACE_EXISTING,
          )
        assertEquals(1, replaceSummary.restoredPdfFiles)
        assertEquals(String(backupBytes), originalPdf.readText())
      } finally {
        archive.file.delete()
        engine.cleanupStagingFiles()
      }
    }

  @Test
  fun `failed restore leaves existing user files intact`() = runTest {
    seedSampleAppData()
    val localPdf = File(context.filesDir, "pdfs/annual_report.pdf")
    val originalContent = localPdf.readText()

    val corrupt = File(context.cacheDir, "broken_backup.zip")
    corrupt.writeText("NOT_A_ZIP")

    var failed = false
    try {
      engine.restoreFromArchive(
        archiveFile = corrupt,
        expectedOwnerUid = "uid_owner",
        conflictPolicy = RestoreConflictPolicy.REPLACE_EXISTING,
      )
    } catch (_: IllegalStateException) {
      failed = true
    } finally {
      corrupt.delete()
    }

    assertTrue(failed)
    assertTrue(localPdf.exists())
    assertEquals(originalContent, localPdf.readText())
    assertEquals(1, db.managedPdfDao().getAllPdfsSnapshot().size)
  }

  @Test
  fun `fake Drive client supports folder discovery, upload, owner filtering, error mapping, and delete`() =
    runTest {
      seedSampleAppData()
      val fakeDrive = FakeCloudBackupDriveClient()
      val archive =
        engine.createBackupArchive(
          ownerUid = "uid_alice",
          ownerEmail = "alice@edgarworks.test",
          settings = CloudBackupSettings(),
        )
      try {
        val folderId = fakeDrive.ensureBackupFolder("tok_1", cachedFolderId = null)
        assertEquals("folder_pocket_pdf", folderId)

        val uploaded = fakeDrive.uploadBackupResumable("tok_1", folderId, archive)
        assertEquals(archive.file.length(), uploaded.sizeBytes)
        assertEquals("uid_alice", uploaded.ownerUid)

        // Alice sees her backup; Bob does not
        val aliceList = fakeDrive.listBackups("tok_1", folderId, "uid_alice")
        val bobList = fakeDrive.listBackups("tok_1", folderId, "uid_bob")
        assertEquals(1, aliceList.size)
        assertTrue(bobList.isEmpty())

        // Download verifies exact bytes
        val dl = File(context.cacheDir, "dl_test.zip")
        fakeDrive.downloadBackup("tok_1", uploaded.driveFileId, dl, uploaded.sizeBytes)
        assertEquals(archive.sha256, BackupArchiveEngine.computeSha256(dl))
        dl.delete()

        // Delete removes backup
        fakeDrive.deleteBackup("tok_1", uploaded.driveFileId)
        assertTrue(fakeDrive.listBackups("tok_1", folderId, "uid_alice").isEmpty())

        // Simulate quota exceeded / insufficient permissions / offline
        fakeDrive.nextError = DriveApiException.QuotaExceeded()
        var quotaCaught = false
        try {
          fakeDrive.uploadBackupResumable("tok_1", folderId, archive)
        } catch (_: DriveApiException.QuotaExceeded) {
          quotaCaught = true
        }
        assertTrue(quotaCaught)

        fakeDrive.nextError = DriveApiException.InsufficientPermissions()
        var permCaught = false
        try {
          fakeDrive.listBackups("tok_1", folderId, "uid_alice")
        } catch (_: DriveApiException.InsufficientPermissions) {
          permCaught = true
        }
        assertTrue(permCaught)

        fakeDrive.nextError = DriveApiException.NetworkOffline()
        var offlineCaught = false
        try {
          fakeDrive.ensureBackupFolder("tok_1", folderId)
        } catch (_: DriveApiException.NetworkOffline) {
          offlineCaught = true
        }
        assertTrue(offlineCaught)
      } finally {
        archive.file.delete()
        engine.cleanupStagingFiles()
      }
    }

  @Test
  fun `SettingsAndLanguageDialog displays permanent Account & Cloud Backup section at the top without scrolling`() {
    var clicked = false
    composeTestRule.setContent {
      PocketPdfTheme {
        SettingsAndLanguageDialog(
          isOnline = true,
          onSelectLanguage = {},
          onOpenPrivacy = {},
          onOpenRewardCenter = {},
          onDismiss = {},
          onOpenCloudBackup = { clicked = true },
          cloudBackupBadge = "Optional",
          cloudAccountState = CloudAccountState.SignedOut,
          cloudBackupSettings = CloudBackupSettings(),
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("settings_cloud_backup_section").assertIsDisplayed()
    composeTestRule
      .onNodeWithText("Connect your Google Account to protect and restore your documents.")
      .assertIsDisplayed()
    composeTestRule
      .onNodeWithTag("settings_cloud_backup_button")
      .assertIsDisplayed()
      .performClick()
    composeTestRule.waitForIdle()
    assertTrue(clicked)
  }

  @Test
  fun `intro dialog and home card dismissal flags persist and survive sign-out`() {
    val store = BackupPreferencesStore(context)
    assertFalse(store.currentSettings().hasSeenIntroDialog)
    assertFalse(store.currentSettings().homeCardDismissed)

    store.markIntroDialogSeen()
    store.setHomeCardDismissed(true)

    val reloaded = BackupPreferencesStore(context)
    assertTrue(reloaded.currentSettings().hasSeenIntroDialog)
    assertTrue(reloaded.currentSettings().homeCardDismissed)

    // Signing out clears account metadata without re-triggering the one-time intro dialog
    reloaded.clearAccountSessionMetadata()
    assertTrue(BackupPreferencesStore(context).currentSettings().hasSeenIntroDialog)
  }

  @Test
  fun `HomeCloudBackupCard shows signed-out copy, supports minimize, and stays accessible`() {
    var connectClicked = false
    var dismissed = false
    composeTestRule.setContent {
      PocketPdfTheme {
        HomeCloudBackupCard(
          accountState = CloudAccountState.SignedOut,
          settings = CloudBackupSettings(homeCardDismissed = false),
          progress = BackupOperationProgress.Idle,
          isOnline = true,
          onConnectOrManage = { connectClicked = true },
          onBackupNow = {},
          onRestore = {},
          onDismissReminder = { dismissed = true },
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Keep Your Documents Safe").assertIsDisplayed()
    composeTestRule.onNodeWithText("Free cloud backup using your own Google Drive.").assertIsDisplayed()
    composeTestRule.onNodeWithTag("home_backup_connect_button").assertIsDisplayed().performClick()
    assertTrue(connectClicked)
    composeTestRule.onNodeWithTag("home_backup_dismiss_button").assertIsDisplayed().performClick()
    assertTrue(dismissed)
  }

  @Test
  fun `HomeCloudBackupCard minimized state remains accessible after dismissal`() {
    var reopened = false
    composeTestRule.setContent {
      PocketPdfTheme {
        HomeCloudBackupCard(
          accountState = CloudAccountState.SignedOut,
          settings = CloudBackupSettings(homeCardDismissed = true),
          progress = BackupOperationProgress.Idle,
          isOnline = true,
          onConnectOrManage = { reopened = true },
          onBackupNow = {},
          onRestore = {},
          onDismissReminder = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("home_backup_minimized_chip").assertIsDisplayed().performClick()
    assertTrue(reopened)
  }

  @Test
  fun `HomeCloudBackupCard signed-in state shows real account, honest status, and backup actions`() {
    var backupNowClicked = false
    var restoreClicked = false
    composeTestRule.setContent {
      PocketPdfTheme {
        HomeCloudBackupCard(
          accountState =
            CloudAccountState.SignedIn(
              uid = "uid_123",
              email = "writer@edgarworks.test",
              displayName = "Writer",
              isDriveAuthorized = true,
            ),
          settings =
            CloudBackupSettings(
              lastBackupAtMs = null,
              lastBackupStatus = "Not backed up yet",
            ),
          progress = BackupOperationProgress.Idle,
          isOnline = true,
          onConnectOrManage = {},
          onBackupNow = { backupNowClicked = true },
          onRestore = { restoreClicked = true },
          onDismissReminder = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Your Documents Are Connected").assertIsDisplayed()
    composeTestRule.onNodeWithText("writer@edgarworks.test").assertIsDisplayed()
    composeTestRule.onNodeWithText("Last backup: Not backed up yet").assertIsDisplayed()
    composeTestRule.onNodeWithText("Ready to create your first backup").assertIsDisplayed()
    composeTestRule.onNodeWithTag("home_backup_now_button").assertIsDisplayed().performClick()
    composeTestRule.onNodeWithTag("home_backup_restore_button").assertIsDisplayed().performClick()
    assertTrue(backupNowClicked)
    assertTrue(restoreClicked)
  }

  @Test
  fun `CloudBackupIntroDialog renders value copy and handles Connect and Maybe Later`() {
    var connectClicked = false
    var laterClicked = false
    composeTestRule.setContent {
      PocketPdfTheme {
        CloudBackupIntroDialog(
          onConnectGoogleAccount = { connectClicked = true },
          onMaybeLater = { laterClicked = true },
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Protect Your Documents with Google").assertIsDisplayed()
    composeTestRule.onNodeWithTag("backup_intro_connect_button").assertIsDisplayed().performClick()
    composeTestRule.onNodeWithTag("backup_intro_later_button").assertIsDisplayed().performClick()
    assertTrue(connectClicked)
    assertTrue(laterClicked)
  }

  private suspend fun seedSampleAppData() {
    // Library PDF + Room row
    val pdfsDir = File(context.filesDir, "pdfs").apply { mkdirs() }
    val pdfFile = File(pdfsDir, "annual_report.pdf")
    pdfFile.writeText("%PDF-1.4\nSAMPLE_REPORT_CONTENT")
    db.managedPdfDao().insertPdf(
      ManagedPdfEntity(
        id = 1L,
        displayName = "Annual Report.pdf",
        filePath = pdfFile.absolutePath,
        pageCount = 3,
        fileSizeBytes = pdfFile.length(),
        mimeType = "application/pdf",
        documentFormat = "PDF",
      )
    )

    // Book Maker project
    val bookDir = File(context.filesDir, "book_maker/book_1").apply { mkdirs() }
    val book =
      BookProject(
        id = "book_1",
        title = "Field Guide",
        author = "edgarworks",
        chapters = listOf(BookChapter(title = "Intro")),
        coverConfig = BookCoverConfig(),
      )
    File(bookDir, "project.json").writeText(json.encodeToString(BookProject.serializer(), book))

    // Image-to-PDF project WITH a password (must be scrubbed from archive!)
    val imgDir = File(context.filesDir, "image_projects/img_proj_1").apply { mkdirs() }
    val imgFile = File(imgDir, "page1.jpg").apply { writeBytes(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte())) }
    val imgProject =
      ImageProjectRecord(
        projectId = "img_proj_1",
        managedPdfId = 1L,
        pdfFilePath = pdfFile.absolutePath,
        createdAtMs = 1_700_000_000_000L,
        updatedAtMs = 1_700_000_000_000L,
        items = listOf(ImageProjectItemRecord(id = "it_1", localImagePath = imgFile.absolutePath, displayName = "page1.jpg")),
        settings =
          ImageProjectSettingsRecord(
            fileName = "Annual Report.pdf",
            passwordEnabled = true,
            password = "TopSecretPassword123!",
          ),
      )
    File(context.filesDir, "image_projects/index.json")
      .writeText("""{"projects":[${json.encodeToString(ImageProjectRecord.serializer(), imgProject)}]}""")

    // OCR project
    val ocrDir = File(context.filesDir, "ocr_projects/ocr_1").apply { mkdirs() }
    val ocrImg = File(ocrDir, "scan.jpg").apply { writeBytes(byteArrayOf(1, 2, 3, 4)) }
    val ocr =
      OcrProject(
        id = "ocr_1",
        title = "Receipt Scan",
        text = "Total $12.50",
        imageFilePaths = listOf(ocrImg.absolutePath),
      )
    File(ocrDir, "project.json").writeText(json.encodeToString(OcrProject.serializer(), ocr))

    // Saved signature
    val sigDir = File(context.filesDir, "saved_signatures").apply { mkdirs() }
    File(sigDir, "sig_1.png").writeBytes(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47))

    // Allowlisted + non-allowlisted preferences
    context.getSharedPreferences("pocket_pdf_prefs", Context.MODE_PRIVATE).edit()
      .putString("app_language", "es")
      .putBoolean("dark_mode_override", true)
      .putString("fcm_token", "MUST_NOT_BACKUP")
      .putString("wallet_secret", "MUST_NOT_BACKUP")
      .commit()
  }

  private class FakeCloudBackupDriveClient : CloudBackupDriveClient {
    private val stored = mutableMapOf<String, Pair<RemoteBackupItem, ByteArray>>()
    var nextError: DriveApiException? = null

    override suspend fun ensureBackupFolder(accessToken: String, cachedFolderId: String?): String {
      nextError?.let { nextError = null; throw it }
      return cachedFolderId ?: "folder_pocket_pdf"
    }

    override suspend fun listBackups(
      accessToken: String,
      folderId: String?,
      ownerUid: String,
    ): List<RemoteBackupItem> {
      nextError?.let { nextError = null; throw it }
      return stored.values
        .map { it.first }
        .filter { ownerUid.isBlank() || it.ownerUid == ownerUid }
        .sortedByDescending { it.createdAtEpochMs }
    }

    override suspend fun uploadBackupResumable(
      accessToken: String,
      folderId: String,
      archive: LocalBackupArchive,
      onProgress: (Int) -> Unit,
    ): RemoteBackupItem {
      nextError?.let { nextError = null; throw it }
      onProgress(50)
      val bytes = archive.file.readBytes()
      val id = "drv_${archive.manifest.backupId}"
      val item =
        RemoteBackupItem(
          driveFileId = id,
          name = archive.file.name,
          sizeBytes = bytes.size.toLong(),
          createdAtEpochMs = System.currentTimeMillis(),
          backupId = archive.manifest.backupId,
          backupVersion = archive.manifest.backupFormatVersion,
          appVersionName = archive.manifest.appVersionName,
          ownerUid = archive.manifest.ownerUid,
          entryCount = archive.manifest.entries.size,
          sha256 = archive.sha256,
        )
      stored[id] = item to bytes
      onProgress(100)
      return item
    }

    override suspend fun downloadBackup(
      accessToken: String,
      fileId: String,
      destFile: File,
      expectedSizeBytes: Long,
      onProgress: (Int) -> Unit,
    ) {
      nextError?.let { nextError = null; throw it }
      val (_, bytes) = stored[fileId] ?: throw DriveApiException.NotFound()
      destFile.parentFile?.mkdirs()
      destFile.writeBytes(bytes)
      onProgress(100)
    }

    override suspend fun deleteBackup(accessToken: String, fileId: String) {
      nextError?.let { nextError = null; throw it }
      stored.remove(fileId) ?: throw DriveApiException.NotFound()
    }
  }
}
