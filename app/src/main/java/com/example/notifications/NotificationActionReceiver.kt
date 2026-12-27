package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import com.example.PocketPdfApplication
import com.example.data.PocketPdfDatabase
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
      val appCtx = context.applicationContext
      val app = appCtx as? PocketPdfApplication
      CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
        try {
          val manager = app?.notificationManager
          if (manager != null) {
            manager.markAsRead(notifId)
          } else {
            runCatching {
              PocketPdfDatabase.getInstance(appCtx).appNotificationDao().markAsRead(notifId)
              val reqCode = (notifId and 0x7FFFFFFFL).toInt().coerceAtLeast(1)
              NotificationManagerCompat.from(appCtx).cancel(reqCode)
            }
          }
        } finally {
          pendingResult?.finish()
        }
      }
    }
  }
}
