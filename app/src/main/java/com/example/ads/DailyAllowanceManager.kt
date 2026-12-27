package com.example.ads

import android.content.Context
import com.example.data.PocketPdfDatabase
import com.example.data.RewardRepository
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Legacy-compatible bridge to the single unified Room credit wallet.
 * Eliminates separate per-feature daily limits and separate per-feature saved credit pools
 * while migrating any previously saved credits cleanly into the unified wallet.
 */
class DailyAllowanceManager(context: Context) {
  private val appContext = context.applicationContext
  private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
  private val rewardRepository: RewardRepository by lazy {
    RewardRepository(PocketPdfDatabase.getInstance(appContext).rewardDao())
  }

  fun readAndClearLegacySavedCredits(): Int {
    if (prefs.getBoolean(KEY_MIGRATED_TO_UNIFIED, false)) return 0
    val legacyTotal =
      LEGACY_FEATURE_IDS.sumOf { id -> prefs.getInt("${KEY_CREDITS_PREFIX}$id", 0).coerceAtLeast(0) }
    prefs.edit().putBoolean(KEY_MIGRATED_TO_UNIFIED, true).apply()
    return legacyTotal
  }

  suspend fun getUnifiedCredits(): Int =
    withContext(Dispatchers.IO) {
      val legacy = readAndClearLegacySavedCredits()
      rewardRepository.ensureUnifiedWalletInitialized(legacySharedPrefsCredits = legacy).effectiveTotalCredits
    }

  suspend fun reserveForFeature(
    feature: CreditFeature,
    operationId: String = UUID.randomUUID().toString(),
  ): CreditReservationResult =
    withContext(Dispatchers.IO) {
      val legacy = readAndClearLegacySavedCredits()
      rewardRepository.ensureUnifiedWalletInitialized(legacySharedPrefsCredits = legacy)
      val cost = CreditCostConfig.costFor(feature, appContext)
      rewardRepository.reserveCreditsForOperation(
        operationId = operationId,
        feature = feature,
        cost = cost,
      )
    }

  suspend fun refundForFeature(
    feature: CreditFeature,
    operationId: String,
  ): Boolean =
    withContext(Dispatchers.IO) {
      val cost = CreditCostConfig.costFor(feature, appContext)
      rewardRepository.refundCreditsForOperation(
        operationId = operationId,
        feature = feature,
        cost = cost,
      )
    }

  companion object {
    private const val PREFS_NAME = "pocket_pdf_hybrid_quotas"
    private const val KEY_CREDITS_PREFIX = "saved_credits_"
    private const val KEY_MIGRATED_TO_UNIFIED = "migrated_to_unified_wallet_v1"
    private val LEGACY_FEATURE_IDS =
      listOf(
        "online_ocr",
        "ai_smart_signature",
        "other_online_ai",
        "online_batch_processing",
      )
  }
}
