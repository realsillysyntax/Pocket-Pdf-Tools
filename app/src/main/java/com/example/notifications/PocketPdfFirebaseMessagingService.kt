package com.example.notifications

import com.example.PocketPdfApplication
import com.example.data.PocketPdfDatabase
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Handles Firebase Cloud Messaging token refreshes and foreground/data-only remote messages.
 *
 * Background notification-payload messages are placed in the Android system tray automatically by
 * FCM using the manifest's default channel (`pocket_pdf_updates`) and icon.
 * Foreground messages are validated and displayed via [SmartNotificationManager].
 */
class PocketPdfFirebaseMessagingService : FirebaseMessagingService() {
  override fun onNewToken(token: String) {
    super.onNewToken(token)
    // Never log or expose the full registration token.
    if (token.isBlank()) return
    val app = applicationContext as? PocketPdfApplication
    app?.fcmTopicManager?.onNewTokenReceived(hasValidToken = true)
  }

  override fun onMessageReceived(message: RemoteMessage) {
    super.onMessageReceived(message)
    val appCtx = applicationContext
    val app = appCtx as? PocketPdfApplication
    val notificationManager =
      app?.notificationManager
        ?: SmartNotificationManager(
          context = appCtx,
          notificationDao = PocketPdfDatabase.getInstance(appCtx).appNotificationDao(),
          preferencesStore = NotificationPreferencesStore(appCtx),
        )

    val handler = FcmMessageHandler(notificationManager)
    runBlocking(Dispatchers.IO) {
      withTimeoutOrNull(MESSAGE_HANDLE_TIMEOUT_MS) {
        handler.handleIncomingMessage(
          messageId = message.messageId,
          from = message.from,
          notificationTitle = message.notification?.title,
          notificationBody = message.notification?.body,
          data = message.data,
        )
      }
    }
  }

  companion object {
    private const val MESSAGE_HANDLE_TIMEOUT_MS = 8_000L
  }
}
