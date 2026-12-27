package com.example.notifications

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class ValidatedFcmPayload(
  val title: String,
  val body: String,
  val category: NotificationCategory,
  val destinationType: NotificationDestinationType,
  val actionLabel: String?,
  val dedupKey: String,
  val dedupWindowMs: Long,
)

sealed interface FcmHandleOutcome {
  data class Dispatched(val notificationId: Long) : FcmHandleOutcome

  data object SkippedDuplicateOrDisabled : FcmHandleOutcome

  data object IgnoredInvalidPayload : FcmHandleOutcome
}

/**
 * Validates, sanitizes, deduplicates, and routes incoming FCM payloads through Pocket PDF's
 * existing [SmartNotificationManager] infrastructure.
 */
class FcmMessageHandler(
  private val notificationManager: SmartNotificationManager,
) {
  suspend fun handleIncomingMessage(
    messageId: String?,
    from: String?,
    notificationTitle: String?,
    notificationBody: String?,
    data: Map<String, String>,
  ): FcmHandleOutcome =
    withContext(Dispatchers.IO) {
      val validated =
        parseAndValidatePayload(
          messageId = messageId,
          from = from,
          notificationTitle = notificationTitle,
          notificationBody = notificationBody,
          data = data,
        ) ?: return@withContext FcmHandleOutcome.IgnoredInvalidPayload

      val insertedId =
        notificationManager.dispatch(
          category = validated.category,
          title = validated.title,
          message = validated.body,
          destinationType = validated.destinationType,
          targetPdfId = null,
          actionLabel = validated.actionLabel,
          dedupKey = validated.dedupKey,
          dedupWindowMs = validated.dedupWindowMs,
        )

      if (insertedId != null && insertedId > 0L) {
        FcmHandleOutcome.Dispatched(insertedId)
      } else {
        FcmHandleOutcome.SkippedDuplicateOrDisabled
      }
    }

  companion object {
    const val MAX_TITLE_LENGTH = 100
    const val MAX_BODY_LENGTH = 500
    const val MAX_DEDUP_KEY_LENGTH = 96
    const val MAX_ACTION_LABEL_LENGTH = 24
    const val FCM_MESSAGE_DEDUP_WINDOW_MS = 24L * 60L * 60L * 1000L
    const val FCM_CONTENT_FALLBACK_DEDUP_WINDOW_MS = 60_000L

    fun parseAndValidatePayload(
      messageId: String?,
      from: String?,
      notificationTitle: String?,
      notificationBody: String?,
      data: Map<String, String>,
    ): ValidatedFcmPayload? {
      val rawBody = data["body"] ?: data["message"] ?: notificationBody
      val cleanBody = sanitizeText(rawBody, MAX_BODY_LENGTH)
      if (cleanBody.isBlank()) {
        return null
      }

      val rawTitle = data["title"] ?: notificationTitle
      val cleanTitle =
        sanitizeText(rawTitle, MAX_TITLE_LENGTH).ifBlank { "Pocket PDF" }

      val category =
        parseSafeCategory(
          rawCategory = data["category"] ?: data["type"],
          from = from,
        )
      val destination =
        parseSafeDestination(
          rawDestination = data["destination"] ?: data["destination_type"],
        )

      val cleanActionLabel =
        sanitizeText(data["action_label"], MAX_ACTION_LABEL_LENGTH)
          .takeIf { it.isNotBlank() }
          ?: "Open"

      val rawStableId = messageId?.trim()?.takeIf { it.isNotEmpty() }
        ?: data["dedup_id"]?.trim()?.takeIf { it.isNotEmpty() }
      val sanitizedId =
        rawStableId
          ?.replace(Regex("[^A-Za-z0-9_.:-]"), "_")
          ?.take(MAX_DEDUP_KEY_LENGTH - 4)
          ?.takeIf { it.isNotBlank() }

      val (dedupKey, dedupWindowMs) =
        if (sanitizedId != null) {
          "fcm_$sanitizedId" to FCM_MESSAGE_DEDUP_WINDOW_MS
        } else {
          "fcm_hash_${(cleanTitle + "|" + cleanBody).hashCode()}" to
            FCM_CONTENT_FALLBACK_DEDUP_WINDOW_MS
        }

      return ValidatedFcmPayload(
        title = cleanTitle,
        body = cleanBody,
        category = category,
        destinationType = destination,
        actionLabel = cleanActionLabel,
        dedupKey = dedupKey,
        dedupWindowMs = dedupWindowMs,
      )
    }

    fun parseSafeCategory(
      rawCategory: String?,
      @Suppress("UNUSED_PARAMETER") from: String? = null,
    ): NotificationCategory {
      return when (rawCategory?.trim()?.lowercase()) {
        "alert" -> NotificationCategory.ALERT
        "reward" -> NotificationCategory.REWARD
        "reminder" -> NotificationCategory.REMINDER
        "update", "announcement", null, "" -> NotificationCategory.UPDATE
        else -> NotificationCategory.UPDATE
      }
    }

    fun parseSafeDestination(rawDestination: String?): NotificationDestinationType {
      val normalized = rawDestination?.trim()?.lowercase()
      return when (normalized) {
        NotificationDestinationType.TOOLS.id -> NotificationDestinationType.TOOLS
        NotificationDestinationType.FILES.id -> NotificationDestinationType.FILES
        NotificationDestinationType.REWARD_CENTER.id -> NotificationDestinationType.REWARD_CENTER
        NotificationDestinationType.PHOTO_OCR.id -> NotificationDestinationType.PHOTO_OCR
        NotificationDestinationType.HOME_UPDATE.id -> NotificationDestinationType.HOME_UPDATE
        NotificationDestinationType.NOTIFICATION_CENTER.id ->
          NotificationDestinationType.NOTIFICATION_CENTER
        else -> NotificationDestinationType.NOTIFICATION_CENTER
      }
    }

    private fun sanitizeText(raw: String?, maxLength: Int): String {
      if (raw.isNullOrBlank()) return ""
      val collapsed = raw.replace(Regex("[\\u0000-\\u001F\\u007F]+"), " ").trim()
      return if (collapsed.length > maxLength) collapsed.take(maxLength).trimEnd() else collapsed
    }
  }
}
