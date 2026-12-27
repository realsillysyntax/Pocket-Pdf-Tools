package com.example.engagement

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ActiveEngagementDialog {
  NONE,
  DEFAULT_PDF_READER,
  SMART_REVIEW,
  PLAY_STORE_REVIEW_FALLBACK,
}

enum class EngagementInvitationType(val storageValue: String) {
  NONE("none"),
  DEFAULT_PDF_READER("default_pdf_reader"),
  SMART_REVIEW("smart_review");

  companion object {
    fun fromStorage(raw: String?): EngagementInvitationType =
      entries.firstOrNull { it.storageValue == raw } ?: NONE
  }
}

data class EngagementPreferencesState(
  val genuineAppLaunchCount: Int = 0,
  val hasCompletedFirstMeaningfulTask: Boolean = false,
  val firstMeaningfulTaskAtMs: Long = 0L,
  val lastInvitationShownAtMs: Long = 0L,
  val lastInvitationShownLaunchCount: Int = -1,
  val lastInvitationType: EngagementInvitationType = EngagementInvitationType.NONE,
  val defaultReaderPromptCount: Int = 0,
  val lastDefaultReaderPromptLaunchCount: Int = -1,
  val defaultReaderDismissedForever: Boolean = false,
  val defaultReaderConfirmedBySystem: Boolean = false,
  val defaultReaderUserDeclinedAtLeastOnce: Boolean = false,
  val reviewPromptCount: Int = 0,
  val lastReviewPromptLaunchCount: Int = -1,
  val reviewNeverAskAgain: Boolean = false,
  val reviewAcceptedOrAttempted: Boolean = false,
) {
  fun isDefaultReaderInvitationRelevant(isSystemConfirmedDefault: Boolean): Boolean =
    !isSystemConfirmedDefault && !defaultReaderDismissedForever
}

/**
 * Shared preference-backed frequency & persistence manager for:
 * - Genuine app launches (excluding Activity recreation / configuration changes)
 * - Meaningful task completion milestones
 * - Default PDF Reader invitation cadence & permanent dismissal
 * - Smart Play In-App Review cadence & permanent opt-out
 */
class EngagementFrequencyStore(
  context: Context,
  private val nowProvider: () -> Long = System::currentTimeMillis,
) {
  private val prefs: SharedPreferences =
    context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  private val _state = MutableStateFlow(readState())
  val state: StateFlow<EngagementPreferencesState> = _state.asStateFlow()

  private fun readState(): EngagementPreferencesState =
    EngagementPreferencesState(
      genuineAppLaunchCount = prefs.getInt(KEY_GENUINE_LAUNCH_COUNT, 0),
      hasCompletedFirstMeaningfulTask = prefs.getBoolean(KEY_FIRST_TASK_COMPLETED, false),
      firstMeaningfulTaskAtMs = prefs.getLong(KEY_FIRST_TASK_AT_MS, 0L),
      lastInvitationShownAtMs = prefs.getLong(KEY_LAST_INVITATION_AT_MS, 0L),
      lastInvitationShownLaunchCount = prefs.getInt(KEY_LAST_INVITATION_LAUNCH_COUNT, -1),
      lastInvitationType =
        EngagementInvitationType.fromStorage(prefs.getString(KEY_LAST_INVITATION_TYPE, null)),
      defaultReaderPromptCount = prefs.getInt(KEY_DEFAULT_READER_PROMPT_COUNT, 0),
      lastDefaultReaderPromptLaunchCount = prefs.getInt(KEY_LAST_DEFAULT_PROMPT_LAUNCH, -1),
      defaultReaderDismissedForever = prefs.getBoolean(KEY_DEFAULT_READER_DISMISSED_FOREVER, false),
      defaultReaderConfirmedBySystem = prefs.getBoolean(KEY_DEFAULT_READER_CONFIRMED, false),
      defaultReaderUserDeclinedAtLeastOnce = prefs.getBoolean(KEY_DEFAULT_READER_DECLINED, false),
      reviewPromptCount = prefs.getInt(KEY_REVIEW_PROMPT_COUNT, 0),
      lastReviewPromptLaunchCount = prefs.getInt(KEY_LAST_REVIEW_PROMPT_LAUNCH, -1),
      reviewNeverAskAgain = prefs.getBoolean(KEY_REVIEW_NEVER_ASK_AGAIN, false),
      reviewAcceptedOrAttempted = prefs.getBoolean(KEY_REVIEW_ACCEPTED, false),
    )

  fun recordGenuineAppLaunch(): Int {
    val nextCount = _state.value.genuineAppLaunchCount + 1
    prefs.edit().putInt(KEY_GENUINE_LAUNCH_COUNT, nextCount).apply()
    _state.value = _state.value.copy(genuineAppLaunchCount = nextCount)
    return nextCount
  }

  /**
   * Records a meaningful completed task (conversion, export, OCR, merge/split/compress, save/read).
   * Returns true if this is the user's very first meaningful task completion.
   */
  fun recordMeaningfulTaskCompleted(): Boolean {
    val current = _state.value
    if (current.hasCompletedFirstMeaningfulTask) {
      return false
    }
    val now = nowProvider()
    prefs.edit()
      .putBoolean(KEY_FIRST_TASK_COMPLETED, true)
      .putLong(KEY_FIRST_TASK_AT_MS, now)
      .apply()
    _state.value =
      current.copy(
        hasCompletedFirstMeaningfulTask = true,
        firstMeaningfulTaskAtMs = now,
      )
    return true
  }

  /**
   * Keeps persisted system default confirmation strictly synced with Android's PackageManager.
   * Never claims Pocket PDF is default unless Android confirms it.
   */
  fun syncDefaultReaderSystemStatus(isSystemConfirmedDefault: Boolean) {
    val current = _state.value
    if (current.defaultReaderConfirmedBySystem != isSystemConfirmedDefault) {
      prefs.edit().putBoolean(KEY_DEFAULT_READER_CONFIRMED, isSystemConfirmedDefault).apply()
      _state.value = current.copy(defaultReaderConfirmedBySystem = isSystemConfirmedDefault)
    }
  }

  fun shouldOfferDefaultReaderAfterNotificationFlow(
    isSystemConfirmedDefault: Boolean,
    notificationFlowCompleted: Boolean,
  ): Boolean {
    if (!notificationFlowCompleted) return false
    val current = _state.value
    if (!current.isDefaultReaderInvitationRelevant(isSystemConfirmedDefault)) return false
    return current.defaultReaderPromptCount == 0
  }

  fun shouldOfferDefaultReaderAfterTask(
    isSystemConfirmedDefault: Boolean,
    notificationFlowCompleted: Boolean,
  ): Boolean {
    if (!notificationFlowCompleted) return false
    val current = _state.value
    if (!current.isDefaultReaderInvitationRelevant(isSystemConfirmedDefault)) return false
    if (!current.hasCompletedFirstMeaningfulTask) return false
    if (current.defaultReaderPromptCount == 0) {
      return true
    }
    val lastLaunch = current.lastDefaultReaderPromptLaunchCount
    if (lastLaunch < 0) return true
    return (current.genuineAppLaunchCount - lastLaunch) >= REPEAT_INVITATION_LAUNCH_INTERVAL
  }

  fun recordDefaultReaderPromptShown() {
    val current = _state.value
    val now = nowProvider()
    val nextCount = current.defaultReaderPromptCount + 1
    prefs.edit()
      .putInt(KEY_DEFAULT_READER_PROMPT_COUNT, nextCount)
      .putInt(KEY_LAST_DEFAULT_PROMPT_LAUNCH, current.genuineAppLaunchCount)
      .putLong(KEY_LAST_INVITATION_AT_MS, now)
      .putInt(KEY_LAST_INVITATION_LAUNCH_COUNT, current.genuineAppLaunchCount)
      .putString(KEY_LAST_INVITATION_TYPE, EngagementInvitationType.DEFAULT_PDF_READER.storageValue)
      .apply()
    _state.value =
      current.copy(
        defaultReaderPromptCount = nextCount,
        lastDefaultReaderPromptLaunchCount = current.genuineAppLaunchCount,
        lastInvitationShownAtMs = now,
        lastInvitationShownLaunchCount = current.genuineAppLaunchCount,
        lastInvitationType = EngagementInvitationType.DEFAULT_PDF_READER,
      )
  }

  fun recordDefaultReaderDismissed(dismissForever: Boolean = false, userDeclined: Boolean = false) {
    val current = _state.value
    val forever = current.defaultReaderDismissedForever || dismissForever
    val declined = current.defaultReaderUserDeclinedAtLeastOnce || userDeclined || !dismissForever
    prefs.edit()
      .putBoolean(KEY_DEFAULT_READER_DISMISSED_FOREVER, forever)
      .putBoolean(KEY_DEFAULT_READER_DECLINED, declined)
      .apply()
    _state.value =
      current.copy(
        defaultReaderDismissedForever = forever,
        defaultReaderUserDeclinedAtLeastOnce = declined,
      )
  }

  fun shouldOfferReviewAfterTask(): Boolean {
    val current = _state.value
    if (!current.hasCompletedFirstMeaningfulTask) return false
    if (current.reviewNeverAskAgain || current.reviewAcceptedOrAttempted) return false
    if (current.reviewPromptCount == 0) {
      return true
    }
    val lastLaunch = current.lastReviewPromptLaunchCount
    if (lastLaunch < 0) return true
    return (current.genuineAppLaunchCount - lastLaunch) >= REPEAT_INVITATION_LAUNCH_INTERVAL
  }

  fun recordReviewPromptShown() {
    val current = _state.value
    val now = nowProvider()
    val nextCount = current.reviewPromptCount + 1
    prefs.edit()
      .putInt(KEY_REVIEW_PROMPT_COUNT, nextCount)
      .putInt(KEY_LAST_REVIEW_PROMPT_LAUNCH, current.genuineAppLaunchCount)
      .putLong(KEY_LAST_INVITATION_AT_MS, now)
      .putInt(KEY_LAST_INVITATION_LAUNCH_COUNT, current.genuineAppLaunchCount)
      .putString(KEY_LAST_INVITATION_TYPE, EngagementInvitationType.SMART_REVIEW.storageValue)
      .apply()
    _state.value =
      current.copy(
        reviewPromptCount = nextCount,
        lastReviewPromptLaunchCount = current.genuineAppLaunchCount,
        lastInvitationShownAtMs = now,
        lastInvitationShownLaunchCount = current.genuineAppLaunchCount,
        lastInvitationType = EngagementInvitationType.SMART_REVIEW,
      )
  }

  fun recordReviewRateAccepted() {
    val current = _state.value
    prefs.edit().putBoolean(KEY_REVIEW_ACCEPTED, true).apply()
    _state.value = current.copy(reviewAcceptedOrAttempted = true)
  }

  fun recordReviewMaybeLater() {
    // Repeat cadence uses lastReviewPromptLaunchCount recorded when prompt was displayed;
    // keep reviewNeverAskAgain = false and reviewAcceptedOrAttempted = false.
  }

  fun recordReviewNeverAskAgain() {
    val current = _state.value
    prefs.edit().putBoolean(KEY_REVIEW_NEVER_ASK_AGAIN, true).apply()
    _state.value = current.copy(reviewNeverAskAgain = true)
  }

  fun resetForTests() {
    prefs.edit().clear().commit()
    _state.value = readState()
  }

  companion object {
    const val PREFS_NAME = "pocket_pdf_engagement_prefs"
    const val REPEAT_INVITATION_LAUNCH_INTERVAL = 50

    private const val KEY_GENUINE_LAUNCH_COUNT = "engagement_genuine_launch_count"
    private const val KEY_FIRST_TASK_COMPLETED = "engagement_first_task_completed"
    private const val KEY_FIRST_TASK_AT_MS = "engagement_first_task_at_ms"
    private const val KEY_LAST_INVITATION_AT_MS = "engagement_last_invitation_at_ms"
    private const val KEY_LAST_INVITATION_LAUNCH_COUNT = "engagement_last_invitation_launch_count"
    private const val KEY_LAST_INVITATION_TYPE = "engagement_last_invitation_type"
    private const val KEY_DEFAULT_READER_PROMPT_COUNT = "engagement_default_reader_prompt_count"
    private const val KEY_LAST_DEFAULT_PROMPT_LAUNCH = "engagement_last_default_prompt_launch"
    private const val KEY_DEFAULT_READER_DISMISSED_FOREVER =
      "engagement_default_reader_dismissed_forever"
    private const val KEY_DEFAULT_READER_CONFIRMED = "engagement_default_reader_confirmed"
    private const val KEY_DEFAULT_READER_DECLINED = "engagement_default_reader_declined"
    private const val KEY_REVIEW_PROMPT_COUNT = "engagement_review_prompt_count"
    private const val KEY_LAST_REVIEW_PROMPT_LAUNCH = "engagement_last_review_prompt_launch"
    private const val KEY_REVIEW_NEVER_ASK_AGAIN = "engagement_review_never_ask_again"
    private const val KEY_REVIEW_ACCEPTED = "engagement_review_accepted"
  }
}
