package com.example.notifications

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class NotificationSettingsState(
  val taskCompletionEnabled: Boolean = true,
  val appUpdatesEnabled: Boolean = true,
  val rewardsEnabled: Boolean = true,
  val remindersEnabled: Boolean = true,
  val hasShownPermissionPrompt: Boolean = false,
  val userDeclinedPermission: Boolean = false,
  val systemPermissionRequested: Boolean = false,
  val lastPromptedAtMs: Long = 0L,
  val lastReminderAtMs: Long = 0L,
) {
  fun isGroupEnabled(group: NotificationSettingGroup): Boolean =
    when (group) {
      NotificationSettingGroup.TASK_COMPLETION -> taskCompletionEnabled
      NotificationSettingGroup.APP_UPDATES -> appUpdatesEnabled
      NotificationSettingGroup.REWARDS -> rewardsEnabled
      NotificationSettingGroup.REMINDERS -> remindersEnabled
    }

  fun isCategoryEnabled(category: NotificationCategory): Boolean =
    isGroupEnabled(category.settingGroup)
}

class NotificationPreferencesStore(
  context: Context,
  private val nowProvider: () -> Long = System::currentTimeMillis,
) {
  private val prefs: SharedPreferences =
    context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  private val _state = MutableStateFlow(readState())
  val state: StateFlow<NotificationSettingsState> = _state.asStateFlow()

  private fun readState(): NotificationSettingsState =
    NotificationSettingsState(
      taskCompletionEnabled = prefs.getBoolean(KEY_TASKS_ENABLED, true),
      appUpdatesEnabled = prefs.getBoolean(KEY_UPDATES_ENABLED, true),
      rewardsEnabled = prefs.getBoolean(KEY_REWARDS_ENABLED, true),
      remindersEnabled = prefs.getBoolean(KEY_REMINDERS_ENABLED, true),
      hasShownPermissionPrompt = prefs.getBoolean(KEY_HAS_SHOWN_PROMPT, false),
      userDeclinedPermission = prefs.getBoolean(KEY_USER_DECLINED, false),
      systemPermissionRequested = prefs.getBoolean(KEY_SYSTEM_REQUESTED, false),
      lastPromptedAtMs = prefs.getLong(KEY_LAST_PROMPTED_AT, 0L),
      lastReminderAtMs = prefs.getLong(KEY_LAST_REMINDER_AT, 0L),
    )

  fun setTaskCompletionEnabled(enabled: Boolean) {
    prefs.edit().putBoolean(KEY_TASKS_ENABLED, enabled).apply()
    _state.value = _state.value.copy(taskCompletionEnabled = enabled)
  }

  fun setAppUpdatesEnabled(enabled: Boolean) {
    prefs.edit().putBoolean(KEY_UPDATES_ENABLED, enabled).apply()
    _state.value = _state.value.copy(appUpdatesEnabled = enabled)
  }

  fun setRewardsEnabled(enabled: Boolean) {
    prefs.edit().putBoolean(KEY_REWARDS_ENABLED, enabled).apply()
    _state.value = _state.value.copy(rewardsEnabled = enabled)
  }

  fun setRemindersEnabled(enabled: Boolean) {
    prefs.edit().putBoolean(KEY_REMINDERS_ENABLED, enabled).apply()
    _state.value = _state.value.copy(remindersEnabled = enabled)
  }

  fun setSettingGroupEnabled(group: NotificationSettingGroup, enabled: Boolean) {
    when (group) {
      NotificationSettingGroup.TASK_COMPLETION -> setTaskCompletionEnabled(enabled)
      NotificationSettingGroup.APP_UPDATES -> setAppUpdatesEnabled(enabled)
      NotificationSettingGroup.REWARDS -> setRewardsEnabled(enabled)
      NotificationSettingGroup.REMINDERS -> setRemindersEnabled(enabled)
    }
  }

  fun recordExplanationShown() {
    val now = nowProvider()
    prefs.edit()
      .putBoolean(KEY_HAS_SHOWN_PROMPT, true)
      .putLong(KEY_LAST_PROMPTED_AT, now)
      .apply()
    _state.value = _state.value.copy(hasShownPermissionPrompt = true, lastPromptedAtMs = now)
  }

  fun recordUserDeclinedPermissionPrompt() {
    val now = nowProvider()
    prefs.edit()
      .putBoolean(KEY_HAS_SHOWN_PROMPT, true)
      .putBoolean(KEY_USER_DECLINED, true)
      .putLong(KEY_LAST_PROMPTED_AT, now)
      .apply()
    _state.value =
      _state.value.copy(
        hasShownPermissionPrompt = true,
        userDeclinedPermission = true,
        lastPromptedAtMs = now,
      )
  }

  fun recordSystemPermissionOutcome(granted: Boolean) {
    val now = nowProvider()
    prefs.edit()
      .putBoolean(KEY_HAS_SHOWN_PROMPT, true)
      .putBoolean(KEY_SYSTEM_REQUESTED, true)
      .putBoolean(KEY_USER_DECLINED, !granted)
      .putLong(KEY_LAST_PROMPTED_AT, now)
      .apply()
    _state.value =
      _state.value.copy(
        hasShownPermissionPrompt = true,
        systemPermissionRequested = true,
        userDeclinedPermission = !granted,
        lastPromptedAtMs = now,
      )
  }

  fun canSendReminderNow(nowMs: Long = nowProvider()): Boolean {
    val current = _state.value
    if (!current.remindersEnabled) return false
    val elapsed = nowMs - current.lastReminderAtMs
    return current.lastReminderAtMs == 0L || elapsed >= REMINDER_MIN_COOLDOWN_MS
  }

  fun recordReminderSent(nowMs: Long = nowProvider()) {
    prefs.edit().putLong(KEY_LAST_REMINDER_AT, nowMs).apply()
    _state.value = _state.value.copy(lastReminderAtMs = nowMs)
  }

  fun syncWithSystemPermissionState(isSystemGranted: Boolean) {
    val current = _state.value
    if (isSystemGranted && current.userDeclinedPermission) {
      prefs.edit().putBoolean(KEY_USER_DECLINED, false).apply()
      _state.value = current.copy(userDeclinedPermission = false)
    }
  }

  fun shouldOfferPostTaskPermissionPrompt(
    requiresRuntimePermission: Boolean,
    isSystemGranted: Boolean,
  ): Boolean {
    if (!requiresRuntimePermission || isSystemGranted) return false
    val s = _state.value
    // Never nag automatically if we've already shown the explanation, user declined, or already
    // launched the OS permission request once. Manual taps in Settings still respect OS rationale.
    return !s.hasShownPermissionPrompt && !s.userDeclinedPermission && !s.systemPermissionRequested
  }

  fun resetForTests() {
    prefs.edit().clear().commit()
    _state.value = readState()
  }

  companion object {
    const val PREFS_NAME = "pocket_pdf_notification_prefs"
    const val REMINDER_MIN_COOLDOWN_MS = 48L * 60L * 60L * 1000L // At most once every 48 hours

    private const val KEY_TASKS_ENABLED = "notif_tasks_enabled"
    private const val KEY_UPDATES_ENABLED = "notif_updates_enabled"
    private const val KEY_REWARDS_ENABLED = "notif_rewards_enabled"
    private const val KEY_REMINDERS_ENABLED = "notif_reminders_enabled"
    private const val KEY_HAS_SHOWN_PROMPT = "notif_has_shown_prompt"
    private const val KEY_USER_DECLINED = "notif_user_declined"
    private const val KEY_SYSTEM_REQUESTED = "notif_system_requested"
    private const val KEY_LAST_PROMPTED_AT = "notif_last_prompted_at"
    private const val KEY_LAST_REMINDER_AT = "notif_last_reminder_at"
  }
}
