package com.example.ads

import com.example.ui.theme.AppFontStyle
import com.example.ui.theme.SketchColorTheme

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
  BATCH_OCR(
    id = "BATCH_OCR",
    title = "Extra Batch OCR Processing",
    shortLabel = "Batch OCR",
    rewardPromptPhrase = "5 Extra Batch OCR credits",
    description =
      "Unlock +5 queue runs for multi-document offline OCR text extraction across multiple PDFs at once.",
    unlockAmount = 5,
    unitLabel = "credits",
  ),
  BATCH_CONVERSION(
    id = "BATCH_CONVERSION",
    title = "Additional Batch Conversion Allowance",
    shortLabel = "Batch Convert",
    rewardPromptPhrase = "5 Batch Conversion credits",
    description =
      "Unlock +5 batch conversion runs to export multi-page PDFs into PNGs or convert bulk image sets.",
    unlockAmount = 5,
    unitLabel = "credits",
  ),
  BATCH_DOCUMENT(
    id = "BATCH_DOCUMENT",
    title = "Extra Batch Document Processing",
    shortLabel = "Batch Process",
    rewardPromptPhrase = "5 Batch Document Processing credits",
    description =
      "Unlock +5 multi-file document jobs for batch page rotation and automated workspace merging.",
    unlockAmount = 5,
    unitLabel = "credits",
  ),
  ADVANCED_BATCH_PASS(
    id = "ADVANCED_BATCH_PASS",
    title = "Temporary Advanced Batch Tools Pass",
    shortLabel = "Advanced Pass",
    rewardPromptPhrase = "24-hour access to Advanced Batch Tools",
    description =
      "Unlock 24-hour access to Batch Stamp/Watermark and Batch PDF Metadata Inspector.",
    unlockAmount = 24,
    unitLabel = "hours",
    passDurationMs = 86_400_000L,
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

  data class Batch(val rewardType: RewardType) : RewardUnlockTarget {
    override val targetId: String
      get() = rewardType.id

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
        "Permanently unlock the ${theme.displayName} color palette for both light and dark sketchbook modes."
  }

  data class Font(val font: AppFontStyle) : RewardUnlockTarget {
    override val targetId: String
      get() = "FONT_${font.id}"

    override val title: String
      get() = "${font.displayName} Font"

    override val rewardPromptPhrase: String
      get() = "${font.displayName} Font"

    override val description: String
      get() =
        "Permanently unlock ${font.displayName}: ${font.description}"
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
)

data class RewardBalances(
  val batchOcrCredits: Int = 0,
  val batchConversionCredits: Int = 0,
  val batchDocumentCredits: Int = 0,
  val advancedPassExpiresAtMs: Long = 0L,
) {
  fun isAdvancedPassActive(nowMs: Long = System.currentTimeMillis()): Boolean =
    advancedPassExpiresAtMs > nowMs

  fun remainingPassHours(nowMs: Long = System.currentTimeMillis()): Long {
    val diff = advancedPassExpiresAtMs - nowMs
    return if (diff <= 0L) 0L else (diff + 3_599_999L) / 3_600_000L
  }

  fun hasAllowanceFor(type: RewardType, nowMs: Long = System.currentTimeMillis()): Boolean =
    when (type) {
      RewardType.BATCH_OCR -> batchOcrCredits > 0
      RewardType.BATCH_CONVERSION -> batchConversionCredits > 0
      RewardType.BATCH_DOCUMENT -> batchDocumentCredits > 0
      RewardType.ADVANCED_BATCH_PASS -> isAdvancedPassActive(nowMs)
    }

  fun allowanceText(type: RewardType, nowMs: Long = System.currentTimeMillis()): String =
    when (type) {
      RewardType.BATCH_OCR -> "$batchOcrCredits left"
      RewardType.BATCH_CONVERSION -> "$batchConversionCredits left"
      RewardType.BATCH_DOCUMENT -> "$batchDocumentCredits left"
      RewardType.ADVANCED_BATCH_PASS ->
        if (isAdvancedPassActive(nowMs)) "${remainingPassHours(nowMs)}h active" else "Locked"
    }
}
