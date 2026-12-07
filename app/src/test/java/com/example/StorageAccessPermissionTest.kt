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
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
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
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
  fun `FilesScreen shows Storage and File Access card when not granted`() {
    var requestedAccess = 0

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
          onRequestStorageAccess = { requestedAccess++ },
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("files_storage_access_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("storage_settings_allow_button").performClick()
    assertEquals(1, requestedAccess)
  }

  @Test
  fun `SettingsAndLanguageDialog shows Storage and File Access section and triggers request`() {
    var requestedAccess = 0

    composeTestRule.setContent {
      PocketPdfTheme(colorTheme = SketchColorTheme.SUMI_INK, darkTheme = true) {
        SettingsAndLanguageDialog(
          isOnline = true,
          onSelectLanguage = {},
          onOpenPrivacy = {},
          onOpenRewardCenter = {},
          onDismiss = {},
          storageAccessStatus = StorageAccessStatus(hasStoragePermission = false),
          onRequestStorageAccess = { requestedAccess++ },
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("storage_settings_allow_button").performScrollTo().performClick()
    assertEquals(1, requestedAccess)
  }
}
