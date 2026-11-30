package com.example.data

import com.example.ads.RewardBalances
import com.example.ads.RewardType
import com.example.ads.VerifiedRewardEvent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

sealed interface RewardGrantOutcome {
  data class Granted(val transactionId: String, val rewardType: RewardType) : RewardGrantOutcome

  data object DuplicateRejected : RewardGrantOutcome
}

class RewardRepository(private val rewardDao: RewardDao) {
  val balances: Flow<RewardBalances> =
    rewardDao.observeBalance().map { entity ->
      if (entity == null) {
        RewardBalances()
      } else {
        RewardBalances(
          batchOcrCredits = entity.batchOcrCredits,
          batchConversionCredits = entity.batchConversionCredits,
          batchDocumentCredits = entity.batchDocumentCredits,
          advancedPassExpiresAtMs = entity.advancedPassExpiresAtMs,
        )
      }
    }

  val transactions: Flow<List<RewardTransactionEntity>> = rewardDao.observeTransactions()

  suspend fun recordVerifiedReward(event: VerifiedRewardEvent): RewardGrantOutcome {
    if (event.sdkRewardAmount <= 0) {
      return RewardGrantOutcome.DuplicateRejected
    }

    val isCustomTarget = !event.customTargetId.isNullOrBlank()
    val effectiveRewardTypeId = event.customTargetId ?: event.rewardType.id
    val effectiveTitle = event.customTitle ?: event.rewardType.title
    val effectiveDelta = if (isCustomTarget) 1 else event.rewardType.unlockAmount
    val effectivePassDuration = if (isCustomTarget) null else event.rewardType.passDurationMs

    val expiresAt =
      effectivePassDuration?.let { duration ->
        val current = rewardDao.getBalance()?.advancedPassExpiresAtMs ?: 0L
        maxOf(current, event.grantedAtEpochMs) + duration
      }

    val entity =
      RewardTransactionEntity(
        transactionId = event.sessionId,
        sessionNonce = event.sessionNonce,
        rewardTypeId = effectiveRewardTypeId,
        rewardTitle = effectiveTitle,
        deltaAmount = effectiveDelta,
        adUnitId = event.adUnitId,
        isTestMode = event.isTestMode,
        sdkRewardType = event.sdkRewardType,
        sdkRewardAmount = event.sdkRewardAmount,
        verificationStatus = "VERIFIED_SDK_CALLBACK",
        grantedAtEpochMs = event.grantedAtEpochMs,
        expiresAtEpochMs = expiresAt,
      )
    val granted =
      rewardDao.grantRewardAtomically(
        transaction = entity,
        rewardTypeId = effectiveRewardTypeId,
        grantAmount = effectiveDelta,
        passDurationMs = effectivePassDuration,
        nowMs = event.grantedAtEpochMs,
      )
    return if (granted) {
      RewardGrantOutcome.Granted(transactionId = entity.transactionId, rewardType = event.rewardType)
    } else {
      RewardGrantOutcome.DuplicateRejected
    }
  }

  suspend fun consumeAllowance(rewardType: RewardType, nowMs: Long = System.currentTimeMillis()): Boolean =
    rewardDao.consumeCreditAtomically(rewardType.id, nowMs)
}
