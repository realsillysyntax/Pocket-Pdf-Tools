package com.example

import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.PocketPdfDatabase
import com.example.notifications.FcmHandleOutcome
import com.example.notifications.FcmMessageHandler
import com.example.notifications.FcmTopicManager
import com.example.notifications.FcmTopicOperator
import com.example.notifications.NotificationChannelSpec
import com.example.notifications.NotificationDestinationType
import com.example.notifications.NotificationIntentContract
import com.example.notifications.NotificationPreferencesStore
import com.example.notifications.PocketPdfFirebaseMessagingService
import com.example.notifications.SmartNotificationManager
import com.example.notifications.TopicSubscriptionState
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
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FcmMessagingIntegrationTest {

  private lateinit var context: Context
  private lateinit var db: PocketPdfDatabase
  private lateinit var prefsStore: NotificationPreferencesStore

  @Before
  fun setUp() {
    context = ApplicationProvider.getApplicationContext()
    prefsStore = NotificationPreferencesStore(context)
    prefsStore.resetForTests()
    context.getSharedPreferences(FcmTopicManager.PREFS_NAME, Context.MODE_PRIVATE)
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
    prefsStore.resetForTests()
    context.getSharedPreferences(FcmTopicManager.PREFS_NAME, Context.MODE_PRIVATE)
      .edit()
      .clear()
      .commit()
  }

  @Test
  fun `FcmMessageHandler validates, sanitizes, deduplicates, and posts through SmartNotificationManager`() =
    runBlocking {
      val sysManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
      sysManager.cancelAll()

      val mgr =
        SmartNotificationManager(
          context = context,
          notificationDao = db.appNotificationDao(),
          preferencesStore = prefsStore,
          ioDispatcher = Dispatchers.Unconfined,
          clock = { 10_000_000L },
          sdkIntProvider = { 34 },
          systemDeliveryChecker = { true },
        )
      val handler = FcmMessageHandler(mgr)

      // 1. Blank/invalid payloads are ignored safely
      val invalid =
        handler.handleIncomingMessage(
          messageId = "msg_empty",
          from = "/topics/pocket_pdf_updates",
          notificationTitle = "Title only",
          notificationBody = "   \n\t ",
          data = emptyMap(),
        )
      assertEquals(FcmHandleOutcome.IgnoredInvalidPayload, invalid)

      // 2. Valid topic announcement displays via UPDATES channel and safe destination
      val outcome =
        handler.handleIncomingMessage(
          messageId = "msg_v11_release",
          from = "/topics/pocket_pdf_updates",
          notificationTitle = "Pocket PDF v11 Notice",
          notificationBody = "Check out faster PDF export\nand crisp page rendering.",
          data =
            mapOf(
              "destination" to "tools",
              "category" to "update",
              "action_label" to "Explore Tools",
            ),
        )
      assertTrue(outcome is FcmHandleOutcome.Dispatched)

      val stored = db.appNotificationDao().observeAll().first()
      assertEquals(1, stored.size)
      assertEquals("Pocket PDF v11 Notice", stored.first().title)
      assertEquals(NotificationDestinationType.TOOLS.id, stored.first().destinationType)
      assertTrue(stored.first().deliveredToSystem)

      val posted = Shadows.shadowOf(sysManager).allNotifications
      assertTrue(posted.any { it.channelId == NotificationChannelSpec.UPDATES.channelId })

      // 3. Replaying the same messageId is deduplicated cleanly
      val duplicate =
        handler.handleIncomingMessage(
          messageId = "msg_v11_release",
          from = "/topics/pocket_pdf_updates",
          notificationTitle = "Pocket PDF v11 Notice",
          notificationBody = "Check out faster PDF export\nand crisp page rendering.",
          data = mapOf("destination" to "tools"),
        )
      assertEquals(FcmHandleOutcome.SkippedDuplicateOrDisabled, duplicate)
      assertEquals(1, db.appNotificationDao().observeAll().first().size)
    }

  @Test
  fun `FcmMessageHandler rejects unsafe destinations and clamps oversized strings`() {
    val longTitle = "A".repeat(200)
    val longBody = "B".repeat(800)
    val parsed =
      FcmMessageHandler.parseAndValidatePayload(
        messageId = null,
        from = "/topics/pocket_pdf_updates",
        notificationTitle = null,
        notificationBody = null,
        data =
          mapOf(
            "title" to longTitle,
            "message" to longBody,
            "destination" to "https://malicious.example.com/steal",
            "category" to "unknown_custom",
          ),
      )

    assertNotNull(parsed)
    assertEquals(FcmMessageHandler.MAX_TITLE_LENGTH, parsed!!.title.length)
    assertEquals(FcmMessageHandler.MAX_BODY_LENGTH, parsed.body.length)
    assertEquals(NotificationDestinationType.NOTIFICATION_CENTER, parsed.destinationType)
  }

  @Test
  fun `FcmTopicManager respects user update preference and does not unsubscribe when OS permission is denied`() {
    val subscribedTopics = mutableListOf<String>()
    val unsubscribedTopics = mutableListOf<String>()
    var tokenChecks = 0

    val fakeOperator =
      object : FcmTopicOperator {
        override fun subscribe(topic: String, onComplete: (Boolean) -> Unit) {
          subscribedTopics.add(topic)
          onComplete(true)
        }

        override fun unsubscribe(topic: String, onComplete: (Boolean) -> Unit) {
          unsubscribedTopics.add(topic)
          onComplete(true)
        }

        override fun ensureTokenInitialized(onComplete: (Boolean) -> Unit) {
          tokenChecks++
          onComplete(true)
        }
      }

    val topicMgr =
      FcmTopicManager(
        context = context,
        preferencesStore = prefsStore,
        topicOperator = fakeOperator,
      )

    // Default preference is appUpdatesEnabled=true -> subscribes to pocket_pdf_updates
    // even if Android OS notification permission was denied/not granted yet
    topicMgr.syncSubscription()
    assertEquals(listOf(FcmTopicManager.ANNOUNCEMENT_TOPIC), subscribedTopics)
    assertEquals(TopicSubscriptionState.SUBSCRIBED, topicMgr.subscriptionState.value)
    assertTrue(unsubscribedTopics.isEmpty())
    assertTrue(tokenChecks >= 1)

    // Subsequent syncs while still enabled do not spam duplicate subscribes
    topicMgr.syncSubscription()
    assertEquals(1, subscribedTopics.size)

    // User disables App Update Announcements preference -> unsubscribes cleanly
    prefsStore.setAppUpdatesEnabled(false)
    topicMgr.syncSubscription()
    assertEquals(listOf(FcmTopicManager.ANNOUNCEMENT_TOPIC), unsubscribedTopics)
    assertEquals(TopicSubscriptionState.UNSUBSCRIBED, topicMgr.subscriptionState.value)

    // Token refresh while disabled stays unsubscribed
    topicMgr.onNewTokenReceived(hasValidToken = true)
    assertEquals(TopicSubscriptionState.UNSUBSCRIBED, topicMgr.subscriptionState.value)
    assertEquals(1, subscribedTopics.size)

    // User re-enables App Update Announcements + token refresh -> re-subscribes without storing raw token
    prefsStore.setAppUpdatesEnabled(true)
    topicMgr.syncSubscription()
    topicMgr.onNewTokenReceived(hasValidToken = true)
    assertEquals(3, subscribedTopics.size)
    assertEquals(TopicSubscriptionState.SUBSCRIBED, topicMgr.subscriptionState.value)

    val fcmPrefsAll =
      context.getSharedPreferences(FcmTopicManager.PREFS_NAME, Context.MODE_PRIVATE).all
    assertEquals(setOf("fcm_topic_updates_state"), fcmPrefsAll.keys)
  }

  @Test
  fun `FcmMessageHandler archives foreground announcements when OS permission denied and skips when update preference is disabled`() =
    runBlocking {
      val sysManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
      sysManager.cancelAll()

      val mgr =
        SmartNotificationManager(
          context = context,
          notificationDao = db.appNotificationDao(),
          preferencesStore = prefsStore,
          ioDispatcher = Dispatchers.Unconfined,
          clock = { 20_000_000L },
          sdkIntProvider = { 33 },
          systemDeliveryChecker = { false },
        )
      val handler = FcmMessageHandler(mgr)

      // 1. OS notification permission denied, appUpdatesEnabled=true -> saved in Notification Center, no shade notification
      val archivedOutcome =
        handler.handleIncomingMessage(
          messageId = "msg_denied_os_perm",
          from = "/topics/pocket_pdf_updates",
          notificationTitle = "Pocket PDF v12 Ready",
          notificationBody = "Includes improved notification settings.",
          data = mapOf("category" to "update", "destination" to "home_update"),
        )
      assertTrue(archivedOutcome is FcmHandleOutcome.Dispatched)
      val stored = db.appNotificationDao().observeAll().first()
      assertEquals(1, stored.size)
      assertFalse(stored.first().deliveredToSystem)
      assertEquals(0, Shadows.shadowOf(sysManager).allNotifications.size)

      // 2. User disables App Update Announcements -> skipped
      prefsStore.setAppUpdatesEnabled(false)
      val skippedOutcome =
        handler.handleIncomingMessage(
          messageId = "msg_updates_pref_off",
          from = "/topics/pocket_pdf_updates",
          notificationTitle = "Disabled Announcement",
          notificationBody = "Should not be stored when updates preference is off.",
          data = mapOf("category" to "update", "destination" to "tools"),
        )
      assertEquals(FcmHandleOutcome.SkippedDuplicateOrDisabled, skippedOutcome)
      assertEquals(1, db.appNotificationDao().observeAll().first().size)
    }

  @Test
  fun `NotificationIntentContract parses and clears background FCM tap extras safely`() {
    val normalLaunchIntent = Intent(Intent.ACTION_MAIN)
    assertNull(NotificationIntentContract.parseIntent(normalLaunchIntent, context))

    val fcmTapIntent =
      Intent(Intent.ACTION_MAIN).apply {
        putExtra("google.message_id", "0:123456%abcdef")
        putExtra("from", "/topics/pocket_pdf_updates")
        putExtra("destination", "reward_center")
      }
    val parsed = NotificationIntentContract.parseIntent(fcmTapIntent, context)
    assertNotNull(parsed)
    assertEquals(NotificationDestinationType.REWARD_CENTER, parsed!!.destinationType)

    NotificationIntentContract.clearExtras(fcmTapIntent)
    assertNull(NotificationIntentContract.parseIntent(fcmTapIntent, context))

    // Malicious or unrecognized destination extra falls back cleanly to NOTIFICATION_CENTER
    val unsafeTapIntent =
      Intent(Intent.ACTION_MAIN).apply {
        putExtra("google.message_id", "0:999%xyz")
        putExtra("destination", "javascript:alert(1)")
      }
    val unsafeParsed = NotificationIntentContract.parseIntent(unsafeTapIntent, context)
    assertNotNull(unsafeParsed)
    assertEquals(NotificationDestinationType.NOTIFICATION_CENTER, unsafeParsed!!.destinationType)
  }

  @Test
  fun `AndroidManifest registers PocketPdfFirebaseMessagingService as non-exported with updates default channel`() {
    val serviceInfo =
      context.packageManager.getServiceInfo(
        ComponentName(context, PocketPdfFirebaseMessagingService::class.java),
        PackageManager.GET_META_DATA,
      )
    assertFalse("FCM service must have android:exported=\"false\"", serviceInfo.exported)

    val appInfo =
      context.packageManager.getApplicationInfo(
        context.packageName,
        PackageManager.GET_META_DATA,
      )
    val defaultChannel =
      appInfo.metaData?.getString("com.google.firebase.messaging.default_notification_channel_id")
    assertEquals(NotificationChannelSpec.UPDATES.channelId, defaultChannel)
  }

  @Test
  fun `PocketPdfFirebaseMessagingService handles onNewToken without storing raw token and ignores blank tokens`() {
    val service =
      org.robolectric.Robolectric.buildService(PocketPdfFirebaseMessagingService::class.java)
        .create()
        .get()

    service.onNewToken("   ")
    service.onNewToken("test_fcm_token_value_should_never_be_persisted")

    val fcmPrefsAll =
      context.getSharedPreferences(FcmTopicManager.PREFS_NAME, Context.MODE_PRIVATE).all
    assertFalse(
      fcmPrefsAll.values.any { it.toString().contains("test_fcm_token_value") }
    )
  }
}
