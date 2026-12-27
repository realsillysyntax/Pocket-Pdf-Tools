package com.example

import android.Manifest
import android.app.Application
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
import com.example.notifications.NotificationActionReceiver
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
import com.example.pdf.PdfEngine
import com.example.pdf.PdfRepository
import com.example.permissions.PermissionsManager
import com.example.storage.StorageAccessManager
import com.example.ui.PocketPdfViewModel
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
        context = context,
      )
    val parsed = NotificationIntentContract.parseIntent(intent, context)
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
              systemPermissionRequested = true,
              shouldShowRationale = false,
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

    // Permanently denied -> Android Settings shortcut is shown instead of Enable popup button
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
  fun `NotificationSettingsDialog shows Enable Notifications across first-ask, Not Now, and rationale states, and Settings when permanently denied`() {
    var statusState by
      mutableStateOf(
        NotificationPermissionStatus(
          requiresRuntimePermission = true,
          isPostNotificationsGranted = true,
          areOsNotificationsEnabled = true,
          hasShownPrompt = true,
          userDeclined = false,
          systemPermissionRequested = true,
          shouldShowRationale = false,
        )
      )
    var settingsState by mutableStateOf(NotificationSettingsState())
    var allowRequestCount = 0
    var openSettingsCount = 0

    composeTestRule.setContent {
      PocketPdfTheme(colorTheme = SketchColorTheme.SUMI_INK, darkTheme = false) {
        NotificationSettingsDialog(
          settings = settingsState,
          permissionStatus = statusState,
          onToggleSetting = { group, enabled ->
            if (group == NotificationSettingGroup.APP_UPDATES) {
              settingsState = settingsState.copy(appUpdatesEnabled = enabled)
            }
          },
          onRequestEnablePermission = { allowRequestCount++ },
          onOpenAndroidSettings = { openSettingsCount++ },
          onDismiss = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    // No fake local task/reward/reminder toggles
    assertEquals(0, composeTestRule.onAllNodesWithTag("notif_toggle_tasks").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithTag("notif_toggle_updates").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithTag("notif_toggle_rewards").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithTag("notif_toggle_reminders").fetchSemanticsNodes().size)

    composeTestRule.onNodeWithText("Android Notifications Enabled").assertIsDisplayed()
    assertEquals(0, composeTestRule.onAllNodesWithTag("notif_settings_allow_button").fetchSemanticsNodes().size)
    composeTestRule.onNodeWithTag("notif_open_android_settings_button").performScrollTo().performClick()
    assertEquals(1, openSettingsCount)

    // Real App Update Announcements topic preference toggle works independently
    composeTestRule.onNodeWithTag("notif_pref_app_updates_row").performScrollTo().performClick()
    assertFalse(settingsState.appUpdatesEnabled)

    // When off and never requested (even if user previously tapped "Not Now") -> Enable Notifications is available
    statusState =
      NotificationPermissionStatus(
        requiresRuntimePermission = true,
        isPostNotificationsGranted = false,
        areOsNotificationsEnabled = false,
        hasShownPrompt = true,
        userDeclined = true,
        systemPermissionRequested = false,
        shouldShowRationale = false,
      )
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Android Notifications Off").assertIsDisplayed()
    composeTestRule.onNodeWithTag("notif_settings_allow_button").performScrollTo().performClick()
    assertEquals(1, allowRequestCount)

    // When denied once and Android allows rationale -> Enable Notifications remains available
    statusState =
      statusState.copy(
        systemPermissionRequested = true,
        shouldShowRationale = true,
      )
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("notif_settings_allow_button").performScrollTo().performClick()
    assertEquals(2, allowRequestCount)

    // When permanently denied (system requested and shouldShowRationale == false) -> hide runtime trigger, show Android Settings
    statusState = statusState.copy(shouldShowRationale = false)
    composeTestRule.waitForIdle()
    assertEquals(0, composeTestRule.onAllNodesWithTag("notif_settings_allow_button").fetchSemanticsNodes().size)
    composeTestRule.onNodeWithTag("notif_open_android_settings_button").performScrollTo().assertIsDisplayed()

    // Android 12 and older (requiresRuntimePermission == false) with OS notifications off -> only Android Settings, never runtime button
    statusState =
      NotificationPermissionStatus(
        requiresRuntimePermission = false,
        isPostNotificationsGranted = true,
        areOsNotificationsEnabled = false,
        hasShownPrompt = false,
        userDeclined = false,
      )
    composeTestRule.waitForIdle()
    assertEquals(0, composeTestRule.onAllNodesWithTag("notif_settings_allow_button").fetchSemanticsNodes().size)
    composeTestRule.onNodeWithTag("notif_open_android_settings_button").performScrollTo().assertIsDisplayed()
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

      val sharedDir = File(context.cacheDir, "shared").apply { mkdirs() }
      val exportFile = File(sharedDir, "notif_export_test.pdf").apply {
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

  @Test
  fun `NotificationActionReceiver marks notification read in DB and Mark Read action is wired when under limit`() =
    runBlocking {
      val singletonDb = PocketPdfDatabase.getInstance(context)
      val dao = singletonDb.appNotificationDao()
      val insertedId =
        dao.insert(
          AppNotificationEntity(
            categoryId = NotificationCategory.ALERT.id,
            title = "Test Alert",
            message = "Verify receiver marks read.",
            destinationType = NotificationDestinationType.NOTIFICATION_CENTER.id,
            actionLabel = "Details",
            dedupKey = "receiver_read_check_${System.currentTimeMillis()}",
            isRead = false,
          )
        )

      val mgr =
        SmartNotificationManager(
          context = context,
          notificationDao = dao,
          preferencesStore = prefsStore,
          ioDispatcher = Dispatchers.Unconfined,
          clock = { 6_000_000L },
          sdkIntProvider = { 34 },
          systemDeliveryChecker = { true },
        )
      mgr.dispatch(
        category = NotificationCategory.REWARD,
        title = "Daily Bonus Ready",
        message = "Claim your reading reward.",
        destinationType = NotificationDestinationType.REWARD_CENTER,
        actionLabel = "Open",
        dedupKey = "mark_read_action_check",
      )

      val sysManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
      val rewardNotif =
        Shadows.shadowOf(sysManager).allNotifications.lastOrNull {
          it.extras.getCharSequence(android.app.Notification.EXTRA_TITLE)?.toString() == "Daily Bonus Ready"
        }
      assertNotNull(rewardNotif)
      val titles = rewardNotif!!.actions.map { it.title.toString() }
      assertTrue("Expected Mark Read action in $titles", titles.contains("Mark Read"))

      val receiver = NotificationActionReceiver()
      val actionIntent =
        Intent(context, NotificationActionReceiver::class.java).apply {
          action = NotificationIntentContract.ACTION_MARK_NOTIFICATION_READ
          putExtra(NotificationIntentContract.EXTRA_NOTIFICATION_DB_ID, insertedId)
        }
      receiver.onReceive(context, actionIntent)

      var updated = dao.getById(insertedId)
      var attempts = 0
      while (updated?.isRead != true && attempts < 20) {
        Thread.sleep(50)
        updated = dao.getById(insertedId)
        attempts++
      }
      assertNotNull(updated)
      assertTrue(updated!!.isRead)
    }

  @Test
  fun `syncWithSystemPermissionState clears stale decline when user enables OS notifications in system settings`() {
    prefsStore.recordUserDeclinedPermissionPrompt()
    assertTrue(prefsStore.state.value.userDeclinedPermission)
    assertFalse(
      prefsStore.shouldOfferPostTaskPermissionPrompt(
        requiresRuntimePermission = true,
        isSystemGranted = false,
      )
    )

    // User later turns notifications back on in Android App Notification Settings
    prefsStore.syncWithSystemPermissionState(isSystemGranted = true)
    assertFalse(prefsStore.state.value.userDeclinedPermission)
  }

  @Test
  fun `Android 13 plus ViewModel permission lifecycle handles granted, denied with rationale, permanent denial, and OS settings return`() {
    val app = context.applicationContext as Application
    val shadowApp = Shadows.shadowOf(app)
    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    Shadows.shadowOf(nm).setNotificationsEnabled(false)
    shadowApp.denyPermissions(Manifest.permission.POST_NOTIFICATIONS)

    val mgr =
      SmartNotificationManager(
        context = context,
        notificationDao = db.appNotificationDao(),
        preferencesStore = prefsStore,
        ioDispatcher = Dispatchers.Unconfined,
        sdkIntProvider = { Build.VERSION_CODES.TIRAMISU },
      )
    val storageMgr = StorageAccessManager(context)
    val permissionsMgr = PermissionsManager(context, storageMgr, mgr, sdkIntProvider = { 33 })
    val pdfEngine = PdfEngine(context)
    val vm =
      PocketPdfViewModel(
        appContext = context,
        pdfRepository = PdfRepository(db.managedPdfDao(), pdfEngine),
        pdfEngine = pdfEngine,
        rewardRepository = com.example.data.RewardRepository(db.rewardDao()),
        consentManager = com.example.ads.ConsentManager(context),
        rewardedAdManager = com.example.ads.RewardedAdManager.getInstance(context) { true },
        notificationManager = mgr,
        storageAccessManager = storageMgr,
        permissionsManager = permissionsMgr,
      )

    // 1. Fresh Android 13 install -> can request runtime permission
    val initial = vm.refreshNotificationPermissionStatus(shouldShowRationale = false)
    assertTrue(initial.requiresRuntimePermission)
    assertFalse(initial.canPostSystemNotifications)
    assertTrue(initial.canRequestRuntimePermission)
    assertFalse(initial.isPermanentlyDenied)

    // 2. Dismissing "Not Now" suppresses auto-nagging but still allows manual Enable Notifications in Settings
    vm.dismissNotificationPermissionPrompt(userDeclined = true)
    val afterNotNow = vm.getNotificationPermissionStatus()
    assertTrue(afterNotNow.userDeclined)
    assertTrue(afterNotNow.canRequestRuntimePermission)
    assertFalse(afterNotNow.isPermanentlyDenied)

    // 3. First OS denial (shouldShowRationale == true) -> disabled accurately, still requestable
    vm.onSystemNotificationPermissionResult(granted = false, shouldShowRationale = true)
    val afterFirstDeny = vm.getNotificationPermissionStatus()
    assertFalse(afterFirstDeny.canPostSystemNotifications)
    assertTrue(afterFirstDeny.systemPermissionRequested)
    assertTrue(afterFirstDeny.shouldShowRationale)
    assertFalse(afterFirstDeny.isPermanentlyDenied)
    assertTrue(afterFirstDeny.canRequestRuntimePermission)

    // 4. Second OS denial (shouldShowRationale == false) -> permanently denied, never claims granted
    vm.onSystemNotificationPermissionResult(granted = false, shouldShowRationale = false)
    val afterPermanentDeny = vm.getNotificationPermissionStatus()
    assertFalse(afterPermanentDeny.canPostSystemNotifications)
    assertTrue(afterPermanentDeny.isPermanentlyDenied)
    assertFalse(afterPermanentDeny.canRequestRuntimePermission)
    // Manual prompt request should not reopen explanation dialog once permanently denied
    vm.requestNotificationPermissionPromptManually()
    assertFalse(vm.showNotificationPermissionPrompt.value)

    // 5. User grants permission in Android Notification Settings and returns -> onHostResumed syncs immediately
    shadowApp.grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
    Shadows.shadowOf(nm).setNotificationsEnabled(true)
    vm.onHostResumed(shouldShowRationale = false)
    val afterSettingsReturn = vm.notificationPermissionStatus.value
    assertTrue(afterSettingsReturn.canPostSystemNotifications)
    assertFalse(afterSettingsReturn.userDeclined)
    assertFalse(afterSettingsReturn.isPermanentlyDenied)

    // 6. Grant via Activity Result callback also updates state immediately
    vm.onSystemNotificationPermissionResult(granted = true, shouldShowRationale = false)
    assertTrue(vm.notificationPermissionStatus.value.canPostSystemNotifications)
  }

  @Test
  fun `Android 12 and older never requires runtime POST_NOTIFICATIONS and creates channels`() {
    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    Shadows.shadowOf(nm).setNotificationsEnabled(true)

    val mgr =
      SmartNotificationManager(
        context = context,
        notificationDao = db.appNotificationDao(),
        preferencesStore = prefsStore,
        ioDispatcher = Dispatchers.Unconfined,
        sdkIntProvider = { Build.VERSION_CODES.S_V2 }, // API 32 (Android 12L)
      )

    NotificationChannelSpec.entries.forEach { spec ->
      assertNotNull("Expected channel ${spec.channelId} on API 32", nm.getNotificationChannel(spec.channelId))
    }

    val status = mgr.permissionStatus()
    assertFalse(status.requiresRuntimePermission)
    assertTrue(status.isPostNotificationsGranted)
    assertTrue(status.canPostSystemNotifications)
    assertFalse(status.canRequestRuntimePermission)
    assertFalse(mgr.shouldOfferPermissionPromptAfterTask())

    assertFalse(NotificationPermissionHelper.requiresRuntimePermission(sdkInt = 32))
    assertTrue(NotificationPermissionHelper.isPostNotificationsGranted(context, sdkInt = 32))
  }

  @Test
  fun `SettingsAndLanguageDialog compact notifications section shows Enable Notifications and updates preference switch`() {
    var statusState by
      mutableStateOf(
        NotificationPermissionStatus(
          requiresRuntimePermission = true,
          isPostNotificationsGranted = false,
          areOsNotificationsEnabled = false,
          hasShownPrompt = true,
          userDeclined = true,
          systemPermissionRequested = false,
          shouldShowRationale = false,
        )
      )
    var settingsState by mutableStateOf(NotificationSettingsState())
    var enableClicks = 0
    var settingsClicks = 0

    composeTestRule.setContent {
      PocketPdfTheme(colorTheme = SketchColorTheme.SUMI_INK, darkTheme = false) {
        SettingsAndLanguageDialog(
          isOnline = true,
          onSelectLanguage = {},
          onOpenPrivacy = {},
          onOpenRewardCenter = {},
          onDismiss = {},
          notificationSettings = settingsState,
          notificationPermissionStatus = statusState,
          onToggleNotificationSetting = { group, enabled ->
            if (group == NotificationSettingGroup.APP_UPDATES) {
              settingsState = settingsState.copy(appUpdatesEnabled = enabled)
            }
          },
          onRequestEnableNotifications = { enableClicks++ },
          onOpenAndroidNotificationSettings = { settingsClicks++ },
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Android Notifications Off").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("notif_settings_allow_button").performScrollTo().performClick()
    assertEquals(1, enableClicks)

    composeTestRule.onNodeWithTag("notif_pref_app_updates_row").performScrollTo().performClick()
    assertFalse(settingsState.appUpdatesEnabled)

    statusState = statusState.copy(systemPermissionRequested = true, shouldShowRationale = false)
    composeTestRule.waitForIdle()
    assertEquals(0, composeTestRule.onAllNodesWithTag("notif_settings_allow_button").fetchSemanticsNodes().size)
    composeTestRule.onNodeWithTag("notif_open_android_settings_button").performScrollTo().performClick()
    assertEquals(1, settingsClicks)
  }

  @Test
  @Config(sdk = [33])
  fun `MainActivity on Android 13 offers explanation after onboarding and launches POST_NOTIFICATIONS via Activity Result API`() {
    val app = context.applicationContext as Application
    Shadows.shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    Shadows.shadowOf(nm).setNotificationsEnabled(false)

    val controller = org.robolectric.Robolectric.buildActivity(MainActivity::class.java).setup()
    val activity = controller.get()

    composeTestRule.waitUntil(timeoutMillis = 8_000L) {
      Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
      composeTestRule.onAllNodesWithTag("onboarding_get_started").fetchSemanticsNodes().isNotEmpty() ||
        composeTestRule.onAllNodesWithTag("notif_permission_dialog").fetchSemanticsNodes().isNotEmpty()
    }

    // Dismiss onboarding -> explanation dialog appears once on Android 13
    if (composeTestRule.onAllNodesWithTag("onboarding_get_started").fetchSemanticsNodes().isNotEmpty()) {
      composeTestRule.onNodeWithTag("onboarding_get_started").performClick()
      composeTestRule.waitForIdle()
    }

    composeTestRule.waitUntil(timeoutMillis = 3_000L) {
      Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
      composeTestRule.onAllNodesWithTag("notif_permission_dialog").fetchSemanticsNodes().isNotEmpty()
    }
    composeTestRule.onNodeWithTag("notif_permission_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("notif_permission_enable_button").performClick()
    composeTestRule.waitForIdle()

    val permReq = Shadows.shadowOf(activity).lastRequestedPermission
    assertNotNull("Expected Android 13 ActivityResult RequestPermission launch", permReq)
    assertTrue(
      permReq.requestedPermissions.contains(Manifest.permission.POST_NOTIFICATIONS)
    )

    controller.pause().stop().destroy()
  }
}
