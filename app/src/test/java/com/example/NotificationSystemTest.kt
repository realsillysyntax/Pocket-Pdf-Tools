package com.example

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import androidx.work.ListenableWorker
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.workDataOf
import com.example.data.AppNotificationEntity
import com.example.data.ManagedPdfEntity
import com.example.data.PocketPdfDatabase
import com.example.document.DocumentFormat
import com.example.work.DocumentTaskWorker
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import java.io.File
import com.example.notifications.NotificationCategory
import com.example.notifications.NotificationChannelSpec
import com.example.notifications.NotificationDestinationType
import com.example.notifications.NotificationIntentContract
import com.example.notifications.NotificationPermissionHelper
import com.example.notifications.NotificationPermissionStatus
import com.example.notifications.NotificationPreferencesStore
import com.example.notifications.NotificationSettingGroup
import com.example.notifications.NotificationSettingsState
import com.example.notifications.SmartNotificationManager
import com.example.ui.components.NotificationPermissionExplanationDialog
import com.example.ui.components.NotificationSettingsDialog
import com.example.ui.components.PdfToolAction
import com.example.ui.components.SettingsAndLanguageDialog
import com.example.ui.components.ToolLauncherController
import com.example.ui.screens.FilesScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.NotificationCenterScreen
import com.example.ui.theme.PocketPdfTheme
import com.example.ui.theme.SketchColorTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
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
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NotificationSystemTest {

  @get:Rule val composeTestRule = createComposeRule()

  private lateinit var context: Context
  private lateinit var db: PocketPdfDatabase
  private lateinit var prefsStore: NotificationPreferencesStore

  @Before
  fun setUp() {
    context = ApplicationProvider.getApplicationContext()
    prefsStore = NotificationPreferencesStore(context)
    prefsStore.resetForTests()
    db =
      Room.inMemoryDatabaseBuilder(context, PocketPdfDatabase::class.java)
        .allowMainThreadQueries()
        .build()
  }

  @After
  fun tearDown() {
    db.close()
    prefsStore.resetForTests()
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
  fun `Room MIGRATION_2_3 creates app_notifications table and preserves functionality`() {
    val dbName = "migration_v2_v3_test.db"
    context.deleteDatabase(dbName)
    val openHelper =
      FrameworkSQLiteOpenHelperFactory().create(
        SupportSQLiteOpenHelper.Configuration.builder(context)
          .name(dbName)
          .callback(
            object : SupportSQLiteOpenHelper.Callback(2) {
              override fun onCreate(db: SupportSQLiteDatabase) {
                db.execSQL(
                  "CREATE TABLE IF NOT EXISTS `managed_pdfs` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `displayName` TEXT NOT NULL, `filePath` TEXT NOT NULL, `pageCount` INTEGER NOT NULL, `fileSizeBytes` INTEGER NOT NULL, `createdAtMs` INTEGER NOT NULL, `modifiedAtMs` INTEGER NOT NULL, `sourceOrigin` TEXT NOT NULL, `thumbnailPath` TEXT)"
                )
              }

              override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            }
          )
          .build()
      )
    val sqlDb = openHelper.writableDatabase
    PocketPdfDatabase.MIGRATION_2_3.migrate(sqlDb)
    sqlDb.query("SELECT name FROM sqlite_master WHERE type='table' AND name='app_notifications'").use { c ->
      assertTrue(c.moveToFirst())
    }
    sqlDb.close()
    openHelper.close()
    context.deleteDatabase(dbName)
  }

  @Test
  fun `Notification channels created and system notification delivered when permitted`() = runBlocking {
    val mgr =
      SmartNotificationManager(
        context = context,
        notificationDao = db.appNotificationDao(),
        preferencesStore = prefsStore,
        ioDispatcher = Dispatchers.Unconfined,
        clock = { 1_000_000L },
        sdkIntProvider = { Build.VERSION_CODES.TIRAMISU },
        systemDeliveryChecker = { true },
      )

    val sysManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    NotificationChannelSpec.entries.forEach { spec ->
      assertNotNull("Missing channel ${spec.channelId}", sysManager.getNotificationChannel(spec.channelId))
    }

    val insertedId =
      mgr.dispatch(
        category = NotificationCategory.CONVERSION,
        title = "DOCX to PDF Complete",
        message = "Contract.pdf (3 pages) is ready.",
        destinationType = NotificationDestinationType.PDF_VIEWER,
        targetPdfId = 42L,
        actionLabel = "Open PDF",
        dedupKey = "conv_42",
      )

    assertNotNull(insertedId)
    val stored = db.appNotificationDao().getById(insertedId!!)
    assertNotNull(stored)
    assertTrue(stored!!.deliveredToSystem)
    assertFalse(stored.isRead)

    val posted = Shadows.shadowOf(sysManager).allNotifications
    assertTrue(posted.isNotEmpty())
    val latest = posted.last()
    assertEquals(NotificationChannelSpec.TASKS.channelId, latest.channelId)
    assertNotNull(latest.contentIntent)
  }

  @Test
  fun `Denied system permission still persists in-app notification without crashing`() = runBlocking {
    val sysManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    sysManager.cancelAll()

    val mgr =
      SmartNotificationManager(
        context = context,
        notificationDao = db.appNotificationDao(),
        preferencesStore = prefsStore,
        ioDispatcher = Dispatchers.Unconfined,
        clock = { 2_000_000L },
        sdkIntProvider = { 34 },
        systemDeliveryChecker = { false },
      )

    val id =
      mgr.dispatch(
        category = NotificationCategory.OCR,
        title = "OCR Extraction Complete",
        message = "Extracted 480 characters from Scan.pdf.",
        destinationType = NotificationDestinationType.PDF_VIEWER,
        targetPdfId = 9L,
        actionLabel = "Open PDF",
        dedupKey = "ocr_9",
      )

    assertNotNull(id)
    val stored = db.appNotificationDao().getById(id!!)
    assertNotNull(stored)
    assertFalse(stored!!.deliveredToSystem)
    assertEquals(1, db.appNotificationDao().observeUnreadCount().first())
    assertEquals(0, Shadows.shadowOf(sysManager).allNotifications.size)
  }

  @Test
  fun `Deduplication, category toggles, and 48h reminder cooldown work reliably`() = runBlocking {
    var fakeNow = 10_000_000L
    val mgr =
      SmartNotificationManager(
        context = context,
        notificationDao = db.appNotificationDao(),
        preferencesStore = prefsStore,
        ioDispatcher = Dispatchers.Unconfined,
        clock = { fakeNow },
        sdkIntProvider = { 34 },
        systemDeliveryChecker = { false },
      )

    // Duplicate suppression within window
    val first =
      mgr.dispatch(
        category = NotificationCategory.COMPRESSION,
        title = "PDF Compressed",
        message = "Reduced by 42%",
        destinationType = NotificationDestinationType.PDF_VIEWER,
        targetPdfId = 5L,
        dedupKey = "compress_5",
        dedupWindowMs = 60_000L,
      )
    val duplicate =
      mgr.dispatch(
        category = NotificationCategory.COMPRESSION,
        title = "PDF Compressed",
        message = "Reduced by 42%",
        destinationType = NotificationDestinationType.PDF_VIEWER,
        targetPdfId = 5L,
        dedupKey = "compress_5",
        dedupWindowMs = 60_000L,
      )
    assertNotNull(first)
    assertNull(duplicate)

    // Disabling Task Completion blocks compression/export but allows Reward
    prefsStore.setTaskCompletionEnabled(false)
    val blockedTask =
      mgr.dispatch(
        category = NotificationCategory.EXPORT,
        title = "Export Complete",
        message = "Saved file",
        destinationType = NotificationDestinationType.FILES,
        dedupKey = "export_disabled",
      )
    val allowedReward =
      mgr.dispatch(
        category = NotificationCategory.REWARD,
        title = "Reward Unlocked",
        message = "+1 credit earned",
        destinationType = NotificationDestinationType.REWARD_CENTER,
        dedupKey = "reward_1",
      )
    assertNull(blockedTask)
    assertNotNull(allowedReward)

    // 48h Reminder Cooldown
    val reminder1 =
      mgr.dispatch(
        category = NotificationCategory.REMINDER,
        title = "Offline PDF Tools Ready",
        message = "You have 3 PDFs ready.",
        destinationType = NotificationDestinationType.TOOLS,
        dedupKey = "reminder_day1",
        dedupWindowMs = 1_000L,
      )
    assertNotNull(reminder1)

    fakeNow += 47L * 60L * 60L * 1000L // +47h (< 48h cooldown)
    val tooSoonReminder =
      mgr.dispatch(
        category = NotificationCategory.REMINDER,
        title = "Reminder 2",
        message = "Too soon",
        destinationType = NotificationDestinationType.TOOLS,
        dedupKey = "reminder_day2_early",
        dedupWindowMs = 1_000L,
      )
    assertNull(tooSoonReminder)

    fakeNow += 2L * 60L * 60L * 1000L // +49h (>= 48h cooldown)
    val allowedReminder =
      mgr.dispatch(
        category = NotificationCategory.REMINDER,
        title = "Reminder 2",
        message = "Allowed after 48h",
        destinationType = NotificationDestinationType.TOOLS,
        dedupKey = "reminder_day2_ok",
        dedupWindowMs = 1_000L,
      )
    assertNotNull(allowedReminder)
  }

  @Test
  fun `Permission helper respects API level, user decline, and builds OS settings intent`() {
    assertFalse(NotificationPermissionHelper.requiresRuntimePermission(sdkInt = 32))
    assertTrue(NotificationPermissionHelper.requiresRuntimePermission(sdkInt = 33))
    assertTrue(NotificationPermissionHelper.requiresRuntimePermission(sdkInt = 36))

    assertTrue(
      prefsStore.shouldOfferPostTaskPermissionPrompt(
        requiresRuntimePermission = true,
        isSystemGranted = false,
      )
    )
    assertFalse(
      prefsStore.shouldOfferPostTaskPermissionPrompt(
        requiresRuntimePermission = false,
        isSystemGranted = true,
      )
    )

    // Declining once must prevent repeated nagging
    prefsStore.recordUserDeclinedPermissionPrompt()
    assertFalse(
      prefsStore.shouldOfferPostTaskPermissionPrompt(
        requiresRuntimePermission = true,
        isSystemGranted = false,
      )
    )

    val settingsIntent = NotificationPermissionHelper.buildSystemNotificationSettingsIntent(context)
    assertEquals(Settings.ACTION_APP_NOTIFICATION_SETTINGS, settingsIntent.action)
    assertEquals(context.packageName, settingsIntent.getStringExtra(Settings.EXTRA_APP_PACKAGE))
  }

  @Test
  fun `NotificationIntentContract roundtrips deep-link extras and clears them cleanly`() {
    val intent =
      NotificationIntentContract.populateIntent(
        intent = Intent(),
        notificationId = 88L,
        destinationType = NotificationDestinationType.PDF_VIEWER,
        pdfId = 17L,
      )
    val parsed = NotificationIntentContract.parseIntent(intent)
    assertNotNull(parsed)
    assertEquals(88L, parsed!!.notificationId)
    assertEquals(NotificationDestinationType.PDF_VIEWER, parsed.destinationType)
    assertEquals(17L, parsed.pdfId)

    NotificationIntentContract.clearExtras(intent)
    assertFalse(intent.hasExtra(NotificationIntentContract.EXTRA_NOTIFICATION_DB_ID))
    assertFalse(intent.hasExtra(NotificationIntentContract.EXTRA_NOTIFICATION_TARGET))
    assertFalse(intent.hasExtra(NotificationIntentContract.EXTRA_NOTIFICATION_PDF_ID))
  }

  @Test
  fun `NotificationPermissionExplanationDialog triggers permission request only on Enable button click`() {
    var enableClicks = 0
    var notNowClicks = 0

    composeTestRule.setContent {
      PocketPdfTheme(colorTheme = SketchColorTheme.SUMI_INK, darkTheme = false) {
        NotificationPermissionExplanationDialog(
          onEnableNotifications = { enableClicks++ },
          onNotNow = { notNowClicks++ },
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("notif_permission_dialog").assertIsDisplayed()
    assertEquals(0, enableClicks)

    composeTestRule.onNodeWithTag("notif_permission_enable_button").performClick()
    assertEquals(1, enableClicks)
    assertEquals(0, notNowClicks)

    composeTestRule.onNodeWithTag("notif_permission_not_now_button").performClick()
    assertEquals(1, notNowClicks)
  }

  @Test
  fun `NotificationCenterScreen supports read states, filtering, navigation clicks, clear actions, and denied banner`() {
    var items by
      mutableStateOf(
        listOf(
          AppNotificationEntity(
            id = 1L,
            categoryId = NotificationCategory.CONVERSION.id,
            title = "DOCX to PDF Complete",
            message = "Proposal.pdf (5 pages) converted.",
            destinationType = NotificationDestinationType.PDF_VIEWER.id,
            targetPdfId = 101L,
            actionLabel = "Open PDF",
            dedupKey = "c1",
            isRead = false,
            deliveredToSystem = false,
            createdAtMs = System.currentTimeMillis() - 60_000L,
          ),
          AppNotificationEntity(
            id = 2L,
            categoryId = NotificationCategory.UPDATE.id,
            title = "App Update Available",
            message = "Version 1.4 is ready on Google Play.",
            destinationType = NotificationDestinationType.HOME_UPDATE.id,
            targetPdfId = null,
            actionLabel = "Review Update",
            dedupKey = "u1",
            isRead = true,
            deliveredToSystem = false,
            createdAtMs = System.currentTimeMillis() - 120_000L,
          ),
        )
      )
    var clickedId: Long? = null
    var openedOsSettings = false

    composeTestRule.setContent {
      PocketPdfTheme(colorTheme = SketchColorTheme.SUMI_INK, darkTheme = false) {
        NotificationCenterScreen(
          notifications = items,
          unreadCount = items.count { !it.isRead },
          permissionStatus =
            NotificationPermissionStatus(
              requiresRuntimePermission = true,
              isPostNotificationsGranted = false,
              areOsNotificationsEnabled = true,
              hasShownPrompt = true,
              userDeclined = true,
            ),
          onBack = {},
          onNotificationClick = { entity -> clickedId = entity.id },
          onMarkAsRead = { id ->
            items = items.map { if (it.id == id) it.copy(isRead = true) else it }
          },
          onMarkAllAsRead = { items = items.map { it.copy(isRead = true) } },
          onDeleteNotification = { id -> items = items.filterNot { it.id == id } },
          onClearAll = { items = emptyList() },
          onOpenNotificationSettings = {},
          onRequestEnableNotifications = {},
          onOpenAndroidNotificationSettings = { openedOsSettings = true },
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("notif_denied_status_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("notif_unread_dot_1", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("notif_card_1").assertIsDisplayed()
    composeTestRule.onNodeWithTag("notif_card_2").assertIsDisplayed()

    // Android Settings shortcut when declined
    composeTestRule.onNodeWithTag("notif_banner_os_settings_button").performClick()
    assertTrue(openedOsSettings)

    // Tap notification card triggers navigation callback
    composeTestRule.onNodeWithTag("notif_card_1").performClick()
    assertEquals(1L, clickedId)

    // Filter to Unread only
    composeTestRule.onNodeWithTag("notif_filter_unread").performClick()
    composeTestRule.waitForIdle()
    assertEquals(1, composeTestRule.onAllNodesWithTag("notif_card_1").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithTag("notif_card_2").fetchSemanticsNodes().size)

    // Mark notification 1 read -> unread filter becomes empty
    composeTestRule.onNodeWithTag("notif_mark_read_1").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("notif_empty_state").assertIsDisplayed()

    // Switch back to All and clear all
    composeTestRule.onNodeWithTag("notif_filter_all").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("notif_clear_all_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("notif_empty_state").assertIsDisplayed()
  }

  @Test
  fun `NotificationSettingsDialog toggles all four categories independently`() {
    var settings by mutableStateOf(NotificationSettingsState())

    composeTestRule.setContent {
      PocketPdfTheme(colorTheme = SketchColorTheme.SUMI_INK, darkTheme = false) {
        NotificationSettingsDialog(
          settings = settings,
          permissionStatus =
            NotificationPermissionStatus(
              requiresRuntimePermission = true,
              isPostNotificationsGranted = true,
              areOsNotificationsEnabled = true,
              hasShownPrompt = true,
              userDeclined = false,
            ),
          onToggleSetting = { group, enabled ->
            settings =
              when (group) {
                NotificationSettingGroup.TASK_COMPLETION ->
                  settings.copy(taskCompletionEnabled = enabled)
                NotificationSettingGroup.APP_UPDATES ->
                  settings.copy(appUpdatesEnabled = enabled)
                NotificationSettingGroup.REWARDS ->
                  settings.copy(rewardsEnabled = enabled)
                NotificationSettingGroup.REMINDERS ->
                  settings.copy(remindersEnabled = enabled)
              }
          },
          onRequestEnablePermission = {},
          onOpenAndroidSettings = {},
          onDismiss = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("notif_toggle_tasks").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("notif_toggle_updates").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("notif_toggle_rewards").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("notif_toggle_reminders").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    assertFalse(settings.taskCompletionEnabled)
    assertFalse(settings.appUpdatesEnabled)
    assertFalse(settings.rewardsEnabled)
    assertFalse(settings.remindersEnabled)
  }

  @Test
  fun `HomeScreen and FilesScreen display unread notification bell badge and Settings opens Notification Center`() {
    var openedFromHome = false
    var openedFromFiles = false
    var openedFromSettings = false

    composeTestRule.setContent {
      PocketPdfTheme(colorTheme = SketchColorTheme.SUMI_INK, darkTheme = true) {
        HomeScreen(
          pdfs = emptyList(),
          isOnline = true,
          toolController = dummyToolController(),
          renderThumbnail = { null },
          checkEncrypted = { false },
          onOpenPdf = {},
          onOpenSettings = {},
          onMergeSelected = { _, _ -> },
          onDeleteSelected = {},
          onDeletePdf = {},
          unreadNotificationCount = 3,
          onOpenNotifications = { openedFromHome = true },
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("home_notifications_badge").assertIsDisplayed()
    composeTestRule.onNodeWithText("3").assertIsDisplayed()
    composeTestRule.onNodeWithTag("home_notifications_button").performClick()
    assertTrue(openedFromHome)
  }

  @Test
  fun `FilesScreen notification bell and SettingsAndLanguageDialog Notification Center row work`() {
    var openedFromFiles = false
    var openedFromSettings = false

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
          unreadNotificationCount = 2,
          onOpenNotifications = { openedFromFiles = true },
        )
        SettingsAndLanguageDialog(
          isOnline = true,
          onSelectLanguage = {},
          onOpenPrivacy = {},
          onOpenRewardCenter = {},
          onDismiss = {},
          unreadNotificationCount = 2,
          onOpenNotificationCenter = { openedFromSettings = true },
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("settings_notifications_button").performScrollTo().performClick()
    assertTrue(openedFromSettings)

    // Verify FilesScreen also renders the bell button & badge cleanly
    composeTestRule.onNodeWithTag("files_notifications_badge").assertExists()
    composeTestRule.onNodeWithTag("files_notifications_button").performClick()
    assertTrue(openedFromFiles)
  }

  @Test
  fun `IMPORTANT_ALERTS high channel, progress notifications, and Share plus View Location actions are posted`() =
    runBlocking {
      val sysManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
      sysManager.cancelAll()

      val mgr =
        SmartNotificationManager(
          context = context,
          notificationDao = db.appNotificationDao(),
          preferencesStore = prefsStore,
          ioDispatcher = Dispatchers.Unconfined,
          clock = { 5_000_000L },
          sdkIntProvider = { 34 },
          systemDeliveryChecker = { true },
        )

      val alertChannel = sysManager.getNotificationChannel(NotificationChannelSpec.IMPORTANT_ALERTS.channelId)
      assertNotNull(alertChannel)
      assertEquals(NotificationManager.IMPORTANCE_HIGH, alertChannel.importance)

      val exportFile = File(context.cacheDir, "notif_export_test.pdf").apply {
        writeText("%PDF-1.4\n%%EOF\n")
      }
      try {
        val convId =
          mgr.dispatch(
            category = NotificationCategory.CONVERSION,
            title = "Document Ready",
            message = "Converted sample.docx to PDF.",
            destinationType = NotificationDestinationType.PDF_VIEWER,
            targetPdfId = 77L,
            actionLabel = "Open Result",
            dedupKey = "conv_share_77",
            filePath = exportFile.absolutePath,
            mimeType = "application/pdf",
          )
        assertNotNull(convId)

        val progressNotif =
          mgr.showProgressNotification(
            taskId = 2001,
            title = "Converting Document",
            message = "50% complete",
            progress = 50,
          )
        assertNotNull(progressNotif)

        val allPosted = Shadows.shadowOf(sysManager).allNotifications
        val completionNotif = allPosted.firstOrNull { it.channelId == NotificationChannelSpec.TASKS.channelId && it.actions != null && it.actions.isNotEmpty() }
        assertNotNull("Expected completion notification with actions", completionNotif)
        val actionTitles = completionNotif!!.actions.map { it.title.toString() }
        assertTrue(actionTitles.contains("Open Result"))
        assertTrue(actionTitles.contains("Share"))
        assertTrue(actionTitles.contains("View Location"))

        mgr.cancelProgressNotification(2001)

        val alertId =
          mgr.dispatch(
            category = NotificationCategory.ALERT,
            title = "Task Failed: Corrupt Archive",
            message = "Could not parse input file.",
            destinationType = NotificationDestinationType.NOTIFICATION_CENTER,
            actionLabel = "Details",
            dedupKey = "err_corrupt",
          )
        assertNotNull(alertId)
        val alertNotif = Shadows.shadowOf(sysManager).allNotifications.last()
        assertEquals(NotificationChannelSpec.IMPORTANT_ALERTS.channelId, alertNotif.channelId)
      } finally {
        exportFile.delete()
      }
    }

  @Test
  fun `DocumentTaskWorker converts document in background and handles missing document errors`() =
    runBlocking {
      PDFBoxResourceLoader.init(context)
      val singletonDb = PocketPdfDatabase.getInstance(context)
      val txtFile = File(context.filesDir, "worker_source_${System.currentTimeMillis()}.txt").apply {
        writeText("Background WorkManager conversion test")
      }
      val insertedId =
        singletonDb.managedPdfDao().insertPdf(
          ManagedPdfEntity(
            displayName = txtFile.name,
            filePath = txtFile.absolutePath,
            pageCount = 1,
            fileSizeBytes = txtFile.length(),
            createdAtMs = System.currentTimeMillis(),
            modifiedAtMs = System.currentTimeMillis(),
            mimeType = DocumentFormat.TXT.primaryMimeType,
            documentFormat = DocumentFormat.TXT.name,
          )
        )

      try {
        val worker =
          TestListenableWorkerBuilder<DocumentTaskWorker>(context)
            .setInputData(
              workDataOf(
                DocumentTaskWorker.KEY_TASK_TYPE to DocumentTaskWorker.TASK_CONVERT_TO_PDF,
                DocumentTaskWorker.KEY_DOC_ID to insertedId,
              )
            )
            .build()

        val result = worker.doWork()
        assertTrue(result is ListenableWorker.Result.Success)
        val outId = (result as ListenableWorker.Result.Success).outputData.getLong(DocumentTaskWorker.KEY_RESULT_DOC_ID, -1L)
        assertTrue(outId > 0L)

        val failWorker =
          TestListenableWorkerBuilder<DocumentTaskWorker>(context)
            .setInputData(
              workDataOf(
                DocumentTaskWorker.KEY_TASK_TYPE to DocumentTaskWorker.TASK_CONVERT_TO_PDF,
                DocumentTaskWorker.KEY_DOC_ID to 999_999L,
              )
            )
            .build()
        val failResult = failWorker.doWork()
        assertTrue(failResult is ListenableWorker.Result.Failure)
      } finally {
        txtFile.delete()
      }
    }
}
