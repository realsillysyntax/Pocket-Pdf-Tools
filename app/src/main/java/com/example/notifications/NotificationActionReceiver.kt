package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.PocketPdfApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Handles background notification action intents such as marking a notification read/dismissed
 * cleanly without holding UI threads.
 */
class NotificationActionReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent?) {
    if (intent == null) return
    val action = intent.action ?: return
    val notifId = intent.getLongExtra(NotificationIntentContract.EXTRA_NOTIFICATION_DB_ID, -1L)
    if (action == NotificationIntentContract.ACTION_MARK_NOTIFICATION_READ && notifId > 0L) {
      val pendingResult = goAsync()
      val app = context.applicationContext as? PocketPdfApplication
      CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
        try {
          app?.notificationManager?.markAsRead(notifId)
        } finally {
          pendingResult.finish()
        }
      }
    }
  }
}
