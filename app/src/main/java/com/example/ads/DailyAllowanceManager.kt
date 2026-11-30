package com.example.ads

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class OnlineFeatureQuota(
  val id: String,
  val displayName: String,
  val subtitle: String,
  val dailyFreeLimit: Int = 10,
  val creditsPerRewardedAd: Int = 5,
) {
  ONLINE_OCR(
    id = "online_ocr",
    displayName = "Online Multilingual OCR",
    subtitle = "30+ languages supported",
    dailyFreeLimit = 10,
    creditsPerRewardedAd = 5,
  ),
  AI_SMART_SIGNATURE(
    id = "ai_smart_signature",
    displayName = "AI Smart Signature",
    subtitle = "Layout, contrast & placement analysis",
    dailyFreeLimit = 10,
    creditsPerRewardedAd = 5,
  ),
  OTHER_ONLINE_AI(
    id = "other_online_ai",
    displayName = "Other Online AI Features",
    subtitle = "Smart document assistance",
    dailyFreeLimit = 10,
    creditsPerRewardedAd = 5,
  ),
  ONLINE_BATCH_PROCESSING(
    id = "online_batch_processing",
    displayName = "Online Batch Processing",
    subtitle = "Multi-page cloud batch tasks",
    dailyFreeLimit = 10,
    creditsPerRewardedAd = 5,
  ),
}

data class FeatureQuotaSnapshot(
  val feature: OnlineFeatureQuota,
  val freeRemainingToday: Int,
  val dailyLimit: Int,
  val savedCredits: Int,
  val nextResetLabel: String,
)

enum class QuotaConsumeResult {
  USED_DAILY_FREE,
  USED_SAVED_CREDIT,
  INSUFFICIENT_QUOTA,
}

/**
 * Manages independent daily free allowances (10/day per online feature) and persistent,
 * non-expiring earned credit balances per feature category.
 *
 * - Daily free counters reset automatically on each new calendar date.
 * - Earned credits never expire and are never reset when daily free usage resets.
 * - Duplicate reward transaction IDs are rejected to prevent double-granting.
 */
class DailyAllowanceManager(context: Context) {

  private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
  private val dateFormatter = SimpleDateFormat("yyyy-MM-dd", Locale.US)

  private val _snapshots = MutableStateFlow(buildSnapshots())
  val snapshots: StateFlow<List<FeatureQuotaSnapshot>> = _snapshots.asStateFlow()

  private fun todayKey(): String = dateFormatter.format(Date())

  private fun nextResetLabel(): String {
    val now = Calendar.getInstance()
    val hoursLeft = 23 - now.get(Calendar.HOUR_OF_DAY)
    val minsLeft = 59 - now.get(Calendar.MINUTE)
    return "Resets in ${hoursLeft}h ${minsLeft}m (daily)"
  }

  private fun getUsedToday(feature: OnlineFeatureQuota): Int {
    val storedDate = prefs.getString("${KEY_DATE_PREFIX}${feature.id}", null)
    val today = todayKey()
    if (storedDate != today) {
      prefs.edit()
        .putString("${KEY_DATE_PREFIX}${feature.id}", today)
        .putInt("${KEY_USED_PREFIX}${feature.id}", 0)
        .apply()
      return 0
    }
    return prefs.getInt("${KEY_USED_PREFIX}${feature.id}", 0).coerceIn(0, feature.dailyFreeLimit)
  }

  fun getFreeRemainingToday(feature: OnlineFeatureQuota): Int {
    return (feature.dailyFreeLimit - getUsedToday(feature)).coerceAtLeast(0)
  }

  fun getSavedCredits(feature: OnlineFeatureQuota): Int {
    return prefs.getInt("${KEY_CREDITS_PREFIX}${feature.id}", 0).coerceAtLeast(0)
  }

  fun getTotalSavedCredits(): Int {
    return OnlineFeatureQuota.entries.sumOf { getSavedCredits(it) }
  }

  fun getSnapshot(feature: OnlineFeatureQuota): FeatureQuotaSnapshot {
    return FeatureQuotaSnapshot(
      feature = feature,
      freeRemainingToday = getFreeRemainingToday(feature),
      dailyLimit = feature.dailyFreeLimit,
      savedCredits = getSavedCredits(feature),
      nextResetLabel = nextResetLabel(),
    )
  }

  private fun buildSnapshots(): List<FeatureQuotaSnapshot> {
    return OnlineFeatureQuota.entries.map { getSnapshot(it) }
  }

  fun refresh() {
    _snapshots.value = buildSnapshots()
  }

  /**
   * Consumes 1 unit for [feature]: uses daily free allowance FIRST; only deducts 1 saved credit
   * when today's free allowance is 0. Never allows negative balances.
   */
  @Synchronized
  fun consumeOnAccepted(feature: OnlineFeatureQuota): QuotaConsumeResult {
    if (IS_UNLIMITED_LAUNCH_MODE) {
      return QuotaConsumeResult.USED_DAILY_FREE
    }
    val usedToday = getUsedToday(feature)
    if (usedToday < feature.dailyFreeLimit) {
      prefs.edit()
        .putString("${KEY_DATE_PREFIX}${feature.id}", todayKey())
        .putInt("${KEY_USED_PREFIX}${feature.id}", usedToday + 1)
        .apply()
      refresh()
      return QuotaConsumeResult.USED_DAILY_FREE
    }

    val credits = getSavedCredits(feature)
    if (credits > 0) {
      prefs.edit()
        .putInt("${KEY_CREDITS_PREFIX}${feature.id}", (credits - 1).coerceAtLeast(0))
        .apply()
      refresh()
      return QuotaConsumeResult.USED_SAVED_CREDIT
    }

    return QuotaConsumeResult.INSUFFICIENT_QUOTA
  }

  /**
   * Grants non-expiring credits ONLY after a verified Google Mobile Ads reward callback.
   * Rejects duplicate transaction IDs and non-positive amounts.
   */
  @Synchronized
  fun grantVerifiedAdCredits(
    feature: OnlineFeatureQuota,
    transactionId: String,
    amount: Int = feature.creditsPerRewardedAd,
  ): Boolean {
    if (amount <= 0 || transactionId.isBlank()) return false
    val seen = prefs.getStringSet(KEY_SEEN_TX_IDS, emptySet()).orEmpty().toMutableSet()
    if (transactionId in seen) return false

    seen.add(transactionId)
    val current = getSavedCredits(feature)
    prefs.edit()
      .putInt("${KEY_CREDITS_PREFIX}${feature.id}", current + amount)
      .putStringSet(KEY_SEEN_TX_IDS, seen)
      .apply()
    refresh()
    return true
  }

  companion object {
    /** Set to false when going live to enforce the 10/day free allowances & credit wallet. */
    const val IS_UNLIMITED_LAUNCH_MODE = true

    private const val PREFS_NAME = "pocket_pdf_hybrid_quotas"
    private const val KEY_DATE_PREFIX = "daily_date_"
    private const val KEY_USED_PREFIX = "daily_used_"
    private const val KEY_CREDITS_PREFIX = "saved_credits_"
    private const val KEY_SEEN_TX_IDS = "verified_tx_ids"
  }
}
