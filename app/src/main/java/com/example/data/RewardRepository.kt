package com.example.data

import com.example.ads.CreditCostConfig
import com.example.ads.CreditFeature
import com.example.ads.CreditReservationResult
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
        val unified =
          if (entity.unifiedCredits > 0 || entity.welcomeCreditsGranted) entity.unifiedCredits
          else (entity.batchOcrCredits + entity.batchConversionCredits + entity.batchDocumentCredits)
        RewardBalances(
          totalCredits = unified.coerceAtLeast(0),
          welcomeCreditsGranted = entity.welcomeCreditsGranted,
          batchOcrCredits = entity.batchOcrCredits,
          batchConversionCredits = entity.batchConversionCredits,
          batchDocumentCredits = entity.batchDocumentCredits,
          advancedPassExpiresAtMs = entity.advancedPassExpiresAtMs,
        )
      }
    }

  val transactions: Flow<List<RewardTransactionEntity>> = rewardDao.observeTransactions()

  suspend fun ensureUnifiedWalletInitialized(
    legacySharedPrefsCredits: Int = 0,
    welcomeCreditsAmount: Int = CreditCostConfig.WELCOME_CREDITS_AMOUNT,
    nowMs: Long = System.currentTimeMillis(),
  ): RewardBalances {
    val entity =
      rewardDao.ensureUnifiedWalletInitialized(
        legacySharedPrefsCredits = legacySharedPrefsCredits,
        welcomeCreditsAmount = welcomeCreditsAmount,
        nowMs = nowMs,
      )
    return RewardBalances(
      totalCredits = entity.unifiedCredits.coerceAtLeast(0),
      welcomeCreditsGranted = entity.welcomeCreditsGranted,
      batchOcrCredits = entity.batchOcrCredits,
      batchConversionCredits = entity.batchConversionCredits,
      batchDocumentCredits = entity.batchDocumentCredits,
      advancedPassExpiresAtMs = entity.advancedPassExpiresAtMs,
    )
  }

  suspend fun getCurrentCredits(): Int {
    val entity = rewardDao.getBalance() ?: return 0
    return if (entity.unifiedCredits > 0 || entity.welcomeCreditsGranted) {
      entity.unifiedCredits.coerceAtLeast(0)
    } else {
      (entity.batchOcrCredits + entity.batchConversionCredits + entity.batchDocumentCredits)
        .coerceAtLeast(0)
    }
  }

  suspend fun recordVerifiedReward(event: VerifiedRewardEvent): RewardGrantOutcome {
    if (event.sdkRewardAmount <= 0) {
      return RewardGrantOutcome.DuplicateRejected
    }

    val isThemeTarget = event.customTargetId?.startsWith("THEME_") == true
    val effectiveRewardTypeId = event.customTargetId ?: event.rewardType.id
    val effectiveTitle = event.customTitle ?: event.rewardType.title
    // Theme unlocks grant 1 permanent unlock without modifying wallet credits; wallet ad grants add credits
    val effectiveDelta = if (isThemeTarget) 0 else event.rewardType.unlockAmount
    val effectiveTransactionId =
      event.ssvTransactionId?.trim()?.takeIf { it.isNotEmpty() } ?: event.sessionId
    val verificationLabel =
      when {
        event.ssvVerified && !event.ssvTransactionId.isNullOrBlank() -> "VERIFIED_ADMOB_SSV"
        event.isTestMode -> "VERIFIED_TEST_SDK_CALLBACK"
        else -> "VERIFIED_SDK_CALLBACK"
      }

    val entity =
      RewardTransactionEntity(
        transactionId = effectiveTransactionId,
        sessionNonce = event.sessionNonce,
        rewardTypeId = effectiveRewardTypeId,
        rewardTitle = effectiveTitle,
        deltaAmount = effectiveDelta,
        adUnitId = event.adUnitId,
        isTestMode = event.isTestMode,
        sdkRewardType = event.sdkRewardType,
        sdkRewardAmount = event.sdkRewardAmount,
        verificationStatus = verificationLabel,
        grantedAtEpochMs = event.grantedAtEpochMs,
        expiresAtEpochMs = null,
      )
    val granted =
      rewardDao.grantRewardAtomically(
        transaction = entity,
        rewardTypeId = effectiveRewardTypeId,
        grantAmount = effectiveDelta,
        nowMs = event.grantedAtEpochMs,
      )
    return if (granted) {
      RewardGrantOutcome.Granted(transactionId = entity.transactionId, rewardType = event.rewardType)
    } else {
      RewardGrantOutcome.DuplicateRejected
    }
  }

  suspend fun reserveCreditsForOperation(
    operationId: String,
    feature: CreditFeature,
    cost: Int = CreditCostConfig.DEFAULT_OPERATION_COST,
    nowMs: Long = System.currentTimeMillis(),
  ): CreditReservationResult {
    val status =
      rewardDao.reserveCreditsAtomically(
        operationId = operationId,
        featureId = feature.id,
        featureTitle = feature.displayName,
        cost = cost,
        nowMs = nowMs,
      )
    val availableAfter = getCurrentCredits()
    return when (status) {
      1 ->
        CreditReservationResult.Reserved(
          operationId = operationId,
          feature = feature,
          costDeducted = cost,
          remainingCredits = availableAfter,
        )
      0 ->
        CreditReservationResult.DuplicatePrevented(
          operationId = operationId,
          remainingCredits = availableAfter,
        )
      else ->
        CreditReservationResult.InsufficientCredits(
          requiredCredits = cost,
          availableCredits = availableAfter,
        )
    }
  }

  suspend fun refundCreditsForOperation(
    operationId: String,
    feature: CreditFeature,
    cost: Int = CreditCostConfig.DEFAULT_OPERATION_COST,
    nowMs: Long = System.currentTimeMillis(),
  ): Boolean =
    rewardDao.refundCreditsAtomically(
      operationId = operationId,
      featureId = feature.id,
      featureTitle = feature.displayName,
      cost = cost,
      nowMs = nowMs,
    )

  suspend fun consumeAllowance(
    rewardType: RewardType,
    cost: Int = CreditCostConfig.DEFAULT_OPERATION_COST,
    nowMs: Long = System.currentTimeMillis(),
  ): Boolean = rewardDao.consumeCreditAtomically(cost = cost, featureId = rewardType.id, nowMs = nowMs)
}
