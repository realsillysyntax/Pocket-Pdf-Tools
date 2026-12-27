package com.example.notifications

import android.content.Intent
import androidx.annotation.DrawableRes
import com.example.R
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class NotificationCategory(
  val id: String,
  val displayLabel: String,
  val settingGroup: NotificationSettingGroup,
  val channelSpec: NotificationChannelSpec,
) {
  CONVERSION(
    id = "conversion",
    displayLabel = "Conversion",
    settingGroup = NotificationSettingGroup.TASK_COMPLETION,
    channelSpec = NotificationChannelSpec.TASKS,
  ),
  COMPRESSION(
    id = "compression",
    displayLabel = "Compression",
    settingGroup = NotificationSettingGroup.TASK_COMPLETION,
    channelSpec = NotificationChannelSpec.TASKS,
  ),
  OCR(
    id = "ocr",
    displayLabel = "OCR",
    settingGroup = NotificationSettingGroup.TASK_COMPLETION,
    channelSpec = NotificationChannelSpec.TASKS,
  ),
  EXPORT(
    id = "export",
    displayLabel = "Export",
    settingGroup = NotificationSettingGroup.TASK_COMPLETION,
    channelSpec = NotificationChannelSpec.EXPORTS,
  ),
  UPDATE(
    id = "update",
    displayLabel = "App Update",
    settingGroup = NotificationSettingGroup.APP_UPDATES,
    channelSpec = NotificationChannelSpec.UPDATES,
  ),
  REWARD(
    id = "reward",
    displayLabel = "Reward & Usage",
    settingGroup = NotificationSettingGroup.REWARDS,
    channelSpec = NotificationChannelSpec.REWARDS,
  ),
  REMINDER(
    id = "reminder",
    displayLabel = "Reminder",
    settingGroup = NotificationSettingGroup.REMINDERS,
    channelSpec = NotificationChannelSpec.REMINDERS,
  ),
  ALERT(
    id = "alert",
    displayLabel = "Important Alert",
    settingGroup = NotificationSettingGroup.TASK_COMPLETION,
    channelSpec = NotificationChannelSpec.IMPORTANT_ALERTS,
  );

  @DrawableRes
  fun smallIconRes(): Int =
    when (this) {
      CONVERSION -> R.drawable.ic_notif_convert
      COMPRESSION -> R.drawable.ic_notif_compress
      OCR -> R.drawable.ic_notif_ocr
      EXPORT -> R.drawable.ic_notif_export
      UPDATE -> R.drawable.ic_notif_update
      REWARD -> R.drawable.ic_notif_reward
      REMINDER -> R.drawable.ic_notif_reminder
      ALERT -> R.drawable.ic_notif_update
    }

  companion object {
    fun fromId(id: String?): NotificationCategory =
      entries.firstOrNull { it.id == id } ?: CONVERSION
  }
}

enum class NotificationSettingGroup {
  TASK_COMPLETION,
  APP_UPDATES,
  REWARDS,
  REMINDERS,
}

enum class NotificationChannelSpec(
  val channelId: String,
  val titleRes: Int,
  val descriptionRes: Int,
  val groupKey: String,
) {
  TASKS(
    channelId = "pocket_pdf_tasks",
    titleRes = R.string.notif_channel_tasks_name,
    descriptionRes = R.string.notif_channel_tasks_desc,
    groupKey = "com.egdarworks.pocketpdftools.TASKS",
  ),
  EXPORTS(
    channelId = "pocket_pdf_exports",
    titleRes = R.string.notif_channel_exports_name,
    descriptionRes = R.string.notif_channel_exports_desc,
    groupKey = "com.egdarworks.pocketpdftools.TASKS",
  ),
  IMPORTANT_ALERTS(
    channelId = "pocket_pdf_important_alerts",
    titleRes = R.string.notif_channel_alerts_name,
    descriptionRes = R.string.notif_channel_alerts_desc,
    groupKey = "com.egdarworks.pocketpdftools.TASKS",
  ),
  UPDATES(
    channelId = "pocket_pdf_updates",
    titleRes = R.string.notif_channel_updates_name,
    descriptionRes = R.string.notif_channel_updates_desc,
    groupKey = "com.egdarworks.pocketpdftools.UPDATES",
  ),
  REWARDS(
    channelId = "pocket_pdf_rewards",
    titleRes = R.string.notif_channel_rewards_name,
    descriptionRes = R.string.notif_channel_rewards_desc,
    groupKey = "com.egdarworks.pocketpdftools.UPDATES",
  ),
  REMINDERS(
    channelId = "pocket_pdf_reminders",
    titleRes = R.string.notif_channel_reminders_name,
    descriptionRes = R.string.notif_channel_reminders_desc,
    groupKey = "com.egdarworks.pocketpdftools.REMINDERS",
  ),
}

enum class NotificationDestinationType(val id: String) {
  PDF_VIEWER("pdf_viewer"),
  DOCUMENT_VIEWER("document_viewer"),
  PHOTO_OCR("photo_ocr"),
  REWARD_CENTER("reward_center"),
  TOOLS("tools"),
  FILES("files"),
  HOME_UPDATE("home_update"),
  NOTIFICATION_CENTER("notification_center");

  companion object {
    fun fromId(id: String?): NotificationDestinationType =
      entries.firstOrNull { it.id == id } ?: NOTIFICATION_CENTER
  }
}

data class NotificationDeepLink(
  val notificationId: Long,
  val destinationType: NotificationDestinationType,
  val pdfId: Long? = null,
  val actionKind: String? = null,
)

object NotificationIntentContract {
  const val EXTRA_NOTIFICATION_DB_ID = "com.example.notifications.EXTRA_NOTIF_DB_ID"
  const val EXTRA_NOTIFICATION_TARGET = "com.example.notifications.EXTRA_NOTIF_TARGET"
  const val EXTRA_NOTIFICATION_PDF_ID = "com.example.notifications.EXTRA_NOTIF_PDF_ID"
  const val EXTRA_NOTIFICATION_FILE_PATH = "com.example.notifications.EXTRA_NOTIF_FILE_PATH"
  const val EXTRA_NOTIFICATION_MIME_TYPE = "com.example.notifications.EXTRA_NOTIF_MIME_TYPE"
  const val EXTRA_NOTIFICATION_ACTION_KIND = "com.example.notifications.EXTRA_NOTIF_ACTION_KIND"
  const val EXTRA_NOTIFICATION_AUTH_TOKEN = "com.example.notifications.EXTRA_NOTIF_AUTH_TOKEN"
  const val ACTION_OPEN_NOTIFICATION_TARGET = "com.example.notifications.ACTION_OPEN_TARGET"
  const val ACTION_MARK_NOTIFICATION_READ = "com.example.notifications.ACTION_MARK_READ"

  private const val PREFS_AUTH_NAME = "pocket_pdf_notif_auth"
  private const val KEY_AUTH_TOKEN = "internal_intent_auth_token"

  internal fun getOrCreateInternalAuthToken(context: android.content.Context): String {
    val appCtx = context.applicationContext
    val prefs = appCtx.getSharedPreferences(PREFS_AUTH_NAME, android.content.Context.MODE_PRIVATE)
    val existing = prefs.getString(KEY_AUTH_TOKEN, null)
    if (!existing.isNullOrBlank()) return existing
    val randomBytes = ByteArray(32)
    java.security.SecureRandom().nextBytes(randomBytes)
    val generated = android.util.Base64.encodeToString(
      randomBytes,
      android.util.Base64.NO_WRAP or android.util.Base64.URL_SAFE,
    )
    prefs.edit().putString(KEY_AUTH_TOKEN, generated).commit()
    return prefs.getString(KEY_AUTH_TOKEN, generated) ?: generated
  }

  private fun isValidAuthToken(context: android.content.Context, presented: String?): Boolean {
    if (presented.isNullOrBlank()) return false
    val expected = getOrCreateInternalAuthToken(context)
    return java.security.MessageDigest.isEqual(
      presented.toByteArray(Charsets.UTF_8),
      expected.toByteArray(Charsets.UTF_8),
    )
  }

  fun populateIntent(
    intent: Intent,
    notificationId: Long,
    destinationType: NotificationDestinationType,
    pdfId: Long? = null,
    filePath: String? = null,
    mimeType: String? = null,
    actionKind: String? = null,
    context: android.content.Context? = null,
  ): Intent =
    intent.apply {
      action = ACTION_OPEN_NOTIFICATION_TARGET
      putExtra(EXTRA_NOTIFICATION_DB_ID, notificationId)
      putExtra(EXTRA_NOTIFICATION_TARGET, destinationType.id)
      if (pdfId != null && pdfId > 0L) {
        putExtra(EXTRA_NOTIFICATION_PDF_ID, pdfId)
      }
      if (!filePath.isNullOrBlank()) {
        putExtra(EXTRA_NOTIFICATION_FILE_PATH, filePath)
      }
      if (!mimeType.isNullOrBlank()) {
        putExtra(EXTRA_NOTIFICATION_MIME_TYPE, mimeType)
      }
      if (!actionKind.isNullOrBlank()) {
        putExtra(EXTRA_NOTIFICATION_ACTION_KIND, actionKind)
      }
      if (context != null) {
        putExtra(EXTRA_NOTIFICATION_AUTH_TOKEN, getOrCreateInternalAuthToken(context))
      }
      addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    }

  fun parseIntent(intent: Intent?, context: android.content.Context): NotificationDeepLink? {
    if (intent == null) return null
    val hasInternalExtra =
      intent.hasExtra(EXTRA_NOTIFICATION_TARGET) ||
        intent.hasExtra(EXTRA_NOTIFICATION_DB_ID) ||
        intent.hasExtra(EXTRA_NOTIFICATION_PDF_ID) ||
        intent.hasExtra(EXTRA_NOTIFICATION_FILE_PATH) ||
        intent.hasExtra(EXTRA_NOTIFICATION_MIME_TYPE) ||
        intent.hasExtra(EXTRA_NOTIFICATION_ACTION_KIND) ||
        intent.action == ACTION_OPEN_NOTIFICATION_TARGET
    if (hasInternalExtra) {
      if (!isValidAuthToken(context, intent.getStringExtra(EXTRA_NOTIFICATION_AUTH_TOKEN))) {
        return null
      }
      val dbId = intent.getLongExtra(EXTRA_NOTIFICATION_DB_ID, -1L)
      val target = NotificationDestinationType.fromId(intent.getStringExtra(EXTRA_NOTIFICATION_TARGET))
      val pdfId = intent.getLongExtra(EXTRA_NOTIFICATION_PDF_ID, -1L).takeIf { it > 0L }
      val actionKind = intent.getStringExtra(EXTRA_NOTIFICATION_ACTION_KIND)
      return NotificationDeepLink(
        notificationId = dbId,
        destinationType = target,
        pdfId = pdfId,
        actionKind = actionKind,
      )
    }

    // Background FCM notification tap (launched via MAIN/LAUNCHER intent with FCM data extras)
    val isFcmLaunch =
      intent.hasExtra(EXTRA_FCM_MESSAGE_ID) || intent.hasExtra(EXTRA_FCM_FROM)
    val rawRemoteDest =
      intent.getStringExtra(EXTRA_FCM_DESTINATION)
        ?: intent.getStringExtra(EXTRA_FCM_DESTINATION_TYPE)
    if (!isFcmLaunch || rawRemoteDest.isNullOrBlank()) {
      return null
    }
    return NotificationDeepLink(
      notificationId = -1L,
      destinationType = FcmMessageHandler.parseSafeDestination(rawRemoteDest),
      pdfId = null,
      actionKind = "fcm_tap",
    )
  }

  fun clearExtras(intent: Intent?) {
    intent?.removeExtra(EXTRA_NOTIFICATION_DB_ID)
    intent?.removeExtra(EXTRA_NOTIFICATION_TARGET)
    intent?.removeExtra(EXTRA_NOTIFICATION_PDF_ID)
    intent?.removeExtra(EXTRA_NOTIFICATION_FILE_PATH)
    intent?.removeExtra(EXTRA_NOTIFICATION_MIME_TYPE)
    intent?.removeExtra(EXTRA_NOTIFICATION_ACTION_KIND)
    intent?.removeExtra(EXTRA_NOTIFICATION_AUTH_TOKEN)
    intent?.removeExtra(EXTRA_FCM_DESTINATION)
    intent?.removeExtra(EXTRA_FCM_DESTINATION_TYPE)
    intent?.removeExtra(EXTRA_FCM_MESSAGE_ID)
    intent?.removeExtra(EXTRA_FCM_FROM)
  }

  private const val EXTRA_FCM_MESSAGE_ID = "google.message_id"
  private const val EXTRA_FCM_FROM = "from"
  private const val EXTRA_FCM_DESTINATION = "destination"
  private const val EXTRA_FCM_DESTINATION_TYPE = "destination_type"
}

fun formatNotificationTimestamp(
  createdAtMs: Long,
  nowMs: Long = System.currentTimeMillis(),
): String {
  val diff = (nowMs - createdAtMs).coerceAtLeast(0L)
  val minuteMs = 60_000L
  val hourMs = 60L * minuteMs
  val dayMs = 24L * hourMs
  return when {
    diff < minuteMs -> "Just now"
    diff < hourMs -> "${diff / minuteMs}m ago"
    diff < dayMs -> "${diff / hourMs}h ago"
    diff < 2 * dayMs -> "Yesterday"
    else -> SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(createdAtMs))
  }
}
