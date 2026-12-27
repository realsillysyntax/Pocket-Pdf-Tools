package com.example.ads

import android.content.Context
import com.example.ui.theme.SketchColorTheme

/**
 * Unified list of credit-based online/batch features.
 * Offline reading, editing, single-page OCR, merging, splitting, and formatting remain 100% free.
 */
enum class CreditFeature(
  val id: String,
  val displayName: String,
  val subtitle: String,
  val defaultCost: Int = CreditCostConfig.DEFAULT_OPERATION_COST,
) {
  ONLINE_OCR(
    id = "ONLINE_OCR",
    displayName = "Online Multilingual OCR",
    subtitle = "Extract text in 30+ languages",
    defaultCost = 10,
  ),
  AI_SMART_SIGNATURE(
    id = "AI_SMART_SIGNATURE",
    displayName = "AI Smart Signature",
    subtitle = "Smart signature placement & ink analysis",
    defaultCost = 10,
  ),
  BATCH_OCR(
    id = "BATCH_OCR",
    displayName = "Batch OCR",
    subtitle = "Extract text across multiple PDFs",
    defaultCost = 10,
  ),
  BATCH_CONVERT(
    id = "BATCH_CONVERT",
    displayName = "Batch Convert",
    subtitle = "Convert multiple PDFs or images at once",
    defaultCost = 10,
  ),
  BATCH_PROCESS(
    id = "BATCH_PROCESS",
    displayName = "Batch Process",
    subtitle = "Bulk rotate, watermark, and inspect metadata",
    defaultCost = 10,
  );

  companion object {
    fun fromId(id: String): CreditFeature? = entries.firstOrNull { it.id == id }
  }
}

/**
 * Configurable credit cost & reward configuration for the single unified wallet.
 */
object CreditCostConfig {
  const val DEFAULT_OPERATION_COST = 10
  const val WELCOME_CREDITS_AMOUNT = 200
  const val CREDITS_PER_REWARDED_AD = 50

  private const val PREFS_NAME = "pocket_pdf_credit_cost_config"
  private const val KEY_COST_PREFIX = "feature_cost_"
  private const val KEY_AD_REWARD_AMOUNT = "credits_per_ad"

  fun costFor(feature: CreditFeature, context: Context? = null): Int {
    if (context == null) return feature.defaultCost
    val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    return prefs.getInt("$KEY_COST_PREFIX${feature.id}", feature.defaultCost).coerceAtLeast(1)
  }

  fun setCostFor(context: Context, feature: CreditFeature, cost: Int) {
    val sanitized = cost.coerceAtLeast(1)
    context.applicationContext
      .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      .edit()
      .putInt("$KEY_COST_PREFIX${feature.id}", sanitized)
      .apply()
  }

  fun creditsPerRewardedAd(context: Context? = null): Int {
    if (context == null) return CREDITS_PER_REWARDED_AD
    val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    return prefs.getInt(KEY_AD_REWARD_AMOUNT, CREDITS_PER_REWARDED_AD).coerceAtLeast(1)
  }
}

sealed interface CreditReservationResult {
  data class Reserved(
    val operationId: String,
    val feature: CreditFeature,
    val costDeducted: Int,
    val remainingCredits: Int,
  ) : CreditReservationResult

  data class DuplicatePrevented(
    val operationId: String,
    val remainingCredits: Int,
  ) : CreditReservationResult

  data class InsufficientCredits(
    val requiredCredits: Int,
    val availableCredits: Int,
  ) : CreditReservationResult
}

enum class RewardType(
  val id: String,
  val title: String,
  val shortLabel: String,
  val rewardPromptPhrase: String,
  val description: String,
  val unlockAmount: Int,
  val unitLabel: String,
  val passDurationMs: Long? = null,
) {
  UNIFIED_CREDITS(
    id = "UNIFIED_CREDITS",
    title = "Free Wallet Credits",
    shortLabel = "Wallet Credits",
    rewardPromptPhrase = "${CreditCostConfig.CREDITS_PER_REWARDED_AD} Wallet Credits",
    description =
      "Watch a short ad to add +${CreditCostConfig.CREDITS_PER_REWARDED_AD} credits to your unified wallet.",
    unlockAmount = CreditCostConfig.CREDITS_PER_REWARDED_AD,
    unitLabel = "credits",
  ),
  BATCH_OCR(
    id = "BATCH_OCR",
    title = "Wallet Credits",
    shortLabel = "Batch OCR",
    rewardPromptPhrase = "${CreditCostConfig.CREDITS_PER_REWARDED_AD} Wallet Credits",
    description = "Credits for your unified Pocket PDF wallet.",
    unlockAmount = CreditCostConfig.CREDITS_PER_REWARDED_AD,
    unitLabel = "credits",
  ),
  BATCH_CONVERSION(
    id = "BATCH_CONVERSION",
    title = "Wallet Credits",
    shortLabel = "Batch Convert",
    rewardPromptPhrase = "${CreditCostConfig.CREDITS_PER_REWARDED_AD} Wallet Credits",
    description = "Credits for your unified Pocket PDF wallet.",
    unlockAmount = CreditCostConfig.CREDITS_PER_REWARDED_AD,
    unitLabel = "credits",
  ),
  BATCH_DOCUMENT(
    id = "BATCH_DOCUMENT",
    title = "Wallet Credits",
    shortLabel = "Batch Process",
    rewardPromptPhrase = "${CreditCostConfig.CREDITS_PER_REWARDED_AD} Wallet Credits",
    description = "Credits for your unified Pocket PDF wallet.",
    unlockAmount = CreditCostConfig.CREDITS_PER_REWARDED_AD,
    unitLabel = "credits",
  ),
  ADVANCED_BATCH_PASS(
    id = "ADVANCED_BATCH_PASS",
    title = "Wallet Credits",
    shortLabel = "Advanced Tools",
    rewardPromptPhrase = "${CreditCostConfig.CREDITS_PER_REWARDED_AD} Wallet Credits",
    description = "Credits for your unified Pocket PDF wallet.",
    unlockAmount = CreditCostConfig.CREDITS_PER_REWARDED_AD,
    unitLabel = "credits",
  );

  companion object {
    fun fromId(id: String): RewardType? = entries.firstOrNull { it.id == id }
  }
}

sealed interface RewardUnlockTarget {
  val targetId: String
  val title: String
  val rewardPromptPhrase: String
  val description: String

  data class WalletCredits(
    val creditsToEarn: Int = CreditCostConfig.CREDITS_PER_REWARDED_AD,
  ) : RewardUnlockTarget {
    override val targetId: String
      get() = RewardType.UNIFIED_CREDITS.id

    override val title: String
      get() = "Free Wallet Credits"

    override val rewardPromptPhrase: String
      get() = "$creditsToEarn Wallet Credits"

    override val description: String
      get() = "Watch a short rewarded ad to earn +$creditsToEarn credits for your unified wallet."
  }

  data class Batch(val rewardType: RewardType) : RewardUnlockTarget {
    override val targetId: String
      get() = RewardType.UNIFIED_CREDITS.id

    override val title: String
      get() = rewardType.title

    override val rewardPromptPhrase: String
      get() = rewardType.rewardPromptPhrase

    override val description: String
      get() = rewardType.description
  }

  data class Theme(val theme: SketchColorTheme) : RewardUnlockTarget {
    override val targetId: String
      get() = "THEME_${theme.id}"

    override val title: String
      get() = "${theme.displayName} Theme"

    override val rewardPromptPhrase: String
      get() = "${theme.displayName} Theme"

    override val description: String
      get() =
        "Permanently unlock the ${theme.displayName} theme. No wallet credits are deducted."
  }
}

sealed interface AdLoadState {
  data object Idle : AdLoadState

  data object ConsentPending : AdLoadState

  data class ConfigInvalid(val reason: String) : AdLoadState

  data object Loading : AdLoadState

  data object Ready : AdLoadState

  data class Unavailable(val reason: String) : AdLoadState

  data class FailedToLoad(val message: String, val isNetworkUnavailable: Boolean) : AdLoadState
}

sealed interface AdDisplayState {
  data object Idle : AdDisplayState

  data class Showing(val sessionId: String, val rewardType: RewardType) : AdDisplayState

  data class RewardGranted(
    val sessionId: String,
    val rewardType: RewardType,
    val transactionId: String,
    val message: String,
  ) : AdDisplayState

  data class DismissedWithoutReward(val rewardType: RewardType) : AdDisplayState

  data class FailedToShow(val rewardType: RewardType, val reason: String) : AdDisplayState
}

data class VerifiedRewardEvent(
  val sessionId: String,
  val sessionNonce: String,
  val rewardType: RewardType,
  val adUnitId: String,
  val isTestMode: Boolean,
  val sdkRewardType: String,
  val sdkRewardAmount: Int,
  val grantedAtEpochMs: Long,
  val customTargetId: String? = null,
  val customTitle: String? = null,
  val customUnlockPhrase: String? = null,
  val isPostTaskAd: Boolean = false,
  val ssvVerified: Boolean = false,
  val ssvTransactionId: String? = null,
)

/**
 * Unified credit wallet snapshot.
 */
data class RewardBalances(
  val totalCredits: Int = 0,
  val welcomeCreditsGranted: Boolean = false,
  val batchOcrCredits: Int = 0,
  val batchConversionCredits: Int = 0,
  val batchDocumentCredits: Int = 0,
  val advancedPassExpiresAtMs: Long = 0L,
) {
  val effectiveTotalCredits: Int
    get() =
      if (totalCredits > 0 || welcomeCreditsGranted) totalCredits
      else (batchOcrCredits + batchConversionCredits + batchDocumentCredits).coerceAtLeast(0)

  fun canAfford(cost: Int = CreditCostConfig.DEFAULT_OPERATION_COST): Boolean =
    effectiveTotalCredits >= cost
}
