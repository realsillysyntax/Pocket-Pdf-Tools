package com.example

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.work.ListenableWorker
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.workDataOf
import com.example.data.ManagedPdfEntity
import com.example.data.PocketPdfDatabase
import com.example.document.DocumentFormat
import com.example.pdf.PdfEngine
import com.example.pdf.PdfRepository
import com.example.storage.PersistedPermissionRecord
import com.example.storage.StorageAccessManager
import com.example.storage.StorageAccessStatus
import com.example.storage.StorageGrantOutcome
import com.example.ui.components.PdfToolAction
import com.example.ui.components.SettingsAndLanguageDialog
import com.example.ui.components.StorageAccessPermissionDialog
import com.example.ui.components.StorageAccessStatusSection
import com.example.ui.components.ToolLauncherController
import com.example.ui.screens.FilesScreen
import com.example.ui.theme.PocketPdfTheme
import com.example.ui.theme.SketchColorTheme
import com.example.work.DocumentTaskWorker
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import java.io.File
import kotlinx.coroutines.runBlocking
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
class StorageAccessPermissionTest {

  @get:Rule val composeTestRule = createComposeRule()

  private lateinit var context: Context

  @Before
  fun setUp() {
    context = ApplicationProvider.getApplicationContext()
    context.getSharedPreferences(StorageAccessManager.PREFS_NAME, Context.MODE_PRIVATE)
      .edit()
      .clear()
      .commit()
  }

  @After
  fun tearDown() {
    context.getSharedPreferences(StorageAccessManager.PREFS_NAME, Context.MODE_PRIVATE)
      .edit()
      .clear()
      .commit()
  }

  private fun dummyToolController(): ToolLauncherController =
    ToolLauncherController(
      triggerTool = { _: PdfToolAction -> },
      triggerToolForPdf = { _, _ -> },
      openQuickCreate = {},
      openFeatureRequest = {},
      exportPdf = {},
      saveExportedFile = { _, _ -> },
      startRenamePdf = {},
    )

  @Test
  fun `Grants read write folder permission when missing and preserves without overwriting when already granted`() {
    val activePerms = mutableListOf<PersistedPermissionRecord>()
    var takeCalls = 0
    val mgr =
      StorageAccessManager(
        context = context,
        persistedPermissionsProvider = { activePerms.toList() },
        takePersistablePermissionAction = { uri, flags ->
          takeCalls++
          activePerms.add(
            PersistedPermissionRecord(
              uri = uri,
              isReadPermission = (flags and Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0,
              isWritePermission = (flags and Intent.FLAG_GRANT_WRITE_URI_PERMISSION) != 0,
            )
          )
        },
      )

    assertTrue(mgr.shouldOfferStorageAccessPrompt())
    assertFalse(mgr.hasExistingStoragePermission())

    val firstFolder = Uri.parse("content://com.android.externalstorage.documents/tree/primary%3ADocuments")
    val firstOutcome = mgr.registerGrantedFolderUri(firstFolder)
    assertEquals(StorageGrantOutcome.GRANTED, firstOutcome)
    assertEquals(1, takeCalls)
    assertTrue(mgr.hasExistingStoragePermission())
    assertTrue(mgr.status.value.hasFullReadWriteAccess)
    assertEquals(firstFolder, mgr.status.value.grantedFolderUri)
    assertEquals("Documents", mgr.status.value.grantedFolderName)
    assertFalse(mgr.shouldOfferStorageAccessPrompt())

    // Attempting to register another URI when permission already exists MUST NOT overwrite.
    val secondFolder = Uri.parse("content://com.android.externalstorage.documents/tree/primary%3ADownload")
    val secondOutcome = mgr.registerGrantedFolderUri(secondFolder)
    assertEquals(StorageGrantOutcome.ALREADY_EXISTS_PRESERVED, secondOutcome)
    assertEquals(1, takeCalls) // Never invoked again
    assertEquals(firstFolder, mgr.status.value.grantedFolderUri)
    assertEquals("Documents", mgr.status.value.grantedFolderName)
  }

  @Test
  fun `Existing persisted permission detected on startup prevents prompt and overwrite`() {
    val preExistingFolder = Uri.parse("content://com.android.externalstorage.documents/tree/primary%3APocketPDF")
    val mgr =
      StorageAccessManager(
        context = context,
        persistedPermissionsProvider = {
          listOf(
            PersistedPermissionRecord(
              uri = preExistingFolder,
              isReadPermission = true,
              isWritePermission = true,
            )
          )
        },
      )

    assertTrue(mgr.hasExistingStoragePermission())
    assertFalse(mgr.shouldOfferStorageAccessPrompt())
    assertEquals("PocketPDF", mgr.status.value.grantedFolderName)
    assertEquals(
      StorageGrantOutcome.ALREADY_EXISTS_PRESERVED,
      mgr.registerGrantedFolderUri(
        Uri.parse("content://com.android.externalstorage.documents/tree/primary%3AOther")
      ),
    )
    assertEquals(preExistingFolder, mgr.status.value.grantedFolderUri)
  }

  @Test
  fun `Declining storage prompt respects choice and non-overwriting file naming prevents collisions`() {
    val mgr = StorageAccessManager(context = context, persistedPermissionsProvider = { emptyList() })
    assertTrue(mgr.shouldOfferStorageAccessPrompt())

    mgr.recordUserDeclined()
    assertFalse(mgr.shouldOfferStorageAccessPrompt())

    val existing = setOf("report.pdf", "report_1.pdf")
    assertEquals(
      "report_2.pdf",
      StorageAccessManager.ensureNonOverwritingFileName("report.pdf", existing),
    )
    assertEquals(
      "fresh.pdf",
      StorageAccessManager.ensureNonOverwritingFileName("fresh.pdf", existing),
    )
  }

  @Test
  fun `StorageAccessPermissionDialog triggers callbacks only when user acts`() {
    var allowClicks = 0
    var notNowClicks = 0

    composeTestRule.setContent {
      PocketPdfTheme(colorTheme = SketchColorTheme.SUMI_INK, darkTheme = false) {
        StorageAccessPermissionDialog(
          onAllowStorageAccess = { allowClicks++ },
          onNotNow = { notNowClicks++ },
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("storage_permission_dialog").assertIsDisplayed()
    assertEquals(0, allowClicks)

    composeTestRule.onNodeWithTag("storage_permission_allow_button").performClick()
    assertEquals(1, allowClicks)

    composeTestRule.onNodeWithTag("storage_permission_not_now_button").performClick()
    assertEquals(1, notNowClicks)
  }

  @Test
  fun `StorageAccessStatusSection preserves granted state cleanly and omits overwrite CTA`() {
    composeTestRule.setContent {
      PocketPdfTheme(colorTheme = SketchColorTheme.SUMI_INK, darkTheme = false) {
        StorageAccessStatusSection(
          status =
            StorageAccessStatus(
              hasStoragePermission = true,
              hasReadAccess = true,
              hasWriteAccess = true,
              grantedFolderUri = Uri.parse("content://example/tree/Documents"),
              grantedFolderName = "Documents",
            ),
          onRequestStorageAccess = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("storage_access_status_card").assertIsDisplayed()
    composeTestRule.onNodeWithText("Storage & File Access Granted").assertIsDisplayed()
    assertEquals(
      0,
      composeTestRule.onAllNodesWithTag("storage_settings_allow_button").fetchSemanticsNodes().size,
    )
  }

  @Test
  fun `FilesScreen omits unnecessary Storage Permission card when not connected`() {
    composeTestRule.setContent {
      PocketPdfTheme(colorTheme = SketchColorTheme.SUMI_INK, darkTheme = true) {
        FilesScreen(
          pdfs = emptyList(),
          toolController = dummyToolController(),
          renderThumbnail = { null },
          checkEncrypted = { false },
          onOpenPdf = {},
          onOpenSettings = {},
          onMergeSelected = { _, _ -> },
          onDeleteSelected = {},
          onDeletePdf = {},
          storageAccessStatus = StorageAccessStatus(hasStoragePermission = false),
          onRequestStorageAccess = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    assertEquals(0, composeTestRule.onAllNodesWithTag("files_storage_access_card").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithTag("storage_settings_allow_button").fetchSemanticsNodes().size)
  }

  @Test
  fun `SettingsAndLanguageDialog omits Storage Permission card cleanly`() {
    composeTestRule.setContent {
      PocketPdfTheme(colorTheme = SketchColorTheme.SUMI_INK, darkTheme = true) {
        SettingsAndLanguageDialog(
          isOnline = true,
          onSelectLanguage = {},
          onOpenPrivacy = {},
          onOpenRewardCenter = {},
          onDismiss = {},
          storageAccessStatus = StorageAccessStatus(hasStoragePermission = false),
          onRequestStorageAccess = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    assertEquals(0, composeTestRule.onAllNodesWithTag("storage_access_status_card").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithTag("storage_settings_allow_button").fetchSemanticsNodes().size)
  }

  @Test
  fun `PdfRepository preserves sourceUriString, rehydrates deleted local copy, and returns null when permanently gone`() =
    runBlocking {
      PDFBoxResourceLoader.init(context)
      val db =
        Room.inMemoryDatabaseBuilder(context, PocketPdfDatabase::class.java)
          .allowMainThreadQueries()
          .build()
      val engine = PdfEngine(context)
      val repo = PdfRepository(db.managedPdfDao(), engine)
      val externalDir = java.nio.file.Files.createTempDirectory("saf_external_test_").toFile()
      val externalSource = File(externalDir, "saf_persist_source_${System.currentTimeMillis()}.pdf")
      try {
        PDDocument().use { doc ->
          doc.addPage(PDPage())
          doc.save(externalSource)
        }
        val sourceUri = Uri.fromFile(externalSource)
        val imported = repo.importPdf(sourceUri)
        assertEquals(sourceUri.toString(), imported.sourceUriString)
        val internalFile = File(imported.filePath)
        assertTrue(internalFile.exists())

        // Simulate OS clearing or internal file loss while source URI remains readable
        assertTrue(internalFile.delete())
        assertFalse(internalFile.exists())

        val rehydrated = repo.ensureDocumentFileAvailable(imported)
        assertNotNull(rehydrated)
        assertTrue(File(rehydrated!!.filePath).exists())

        // Simulate both internal copy AND external source being deleted/revoked -> null cleanly without crash
        File(rehydrated.filePath).delete()
        externalSource.delete()
        val unavailable = repo.ensureDocumentFileAvailable(rehydrated)
        assertNull(unavailable)
      } finally {
        externalDir.deleteRecursively()
        db.close()
      }
    }

  @Test
  fun `DocumentTaskWorker compress fails cleanly without crash when file is missing`() =
    runBlocking {
      PDFBoxResourceLoader.init(context)
      val singletonDb = PocketPdfDatabase.getInstance(context)
      val missingPath = File(context.filesDir, "missing_compress_${System.currentTimeMillis()}.pdf").absolutePath
      val insertedId =
        singletonDb.managedPdfDao().insertPdf(
          ManagedPdfEntity(
            displayName = "GoneFile.pdf",
            filePath = missingPath,
            pageCount = 2,
            fileSizeBytes = 1024L,
            createdAtMs = System.currentTimeMillis(),
            modifiedAtMs = System.currentTimeMillis(),
            mimeType = DocumentFormat.PDF.primaryMimeType,
            documentFormat = DocumentFormat.PDF.name,
          )
        )
      try {
        val worker =
          TestListenableWorkerBuilder<DocumentTaskWorker>(context)
            .setInputData(
              workDataOf(
                DocumentTaskWorker.KEY_TASK_TYPE to DocumentTaskWorker.TASK_COMPRESS_PDF,
                DocumentTaskWorker.KEY_DOC_ID to insertedId,
              )
            )
            .build()
        val result = worker.doWork()
        assertTrue(result is ListenableWorker.Result.Failure)
      } finally {
        singletonDb.managedPdfDao().deletePdfById(insertedId)
      }
    }
}
