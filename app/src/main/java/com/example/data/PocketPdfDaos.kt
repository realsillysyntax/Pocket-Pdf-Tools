package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface RewardDao {
  @Query("SELECT * FROM reward_balances WHERE id = 1")
  fun observeBalance(): Flow<RewardBalanceEntity?>

  @Query("SELECT * FROM reward_balances WHERE id = 1")
  suspend fun getBalance(): RewardBalanceEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertBalance(balance: RewardBalanceEntity)

  @Query("SELECT * FROM reward_transactions ORDER BY grantedAtEpochMs DESC")
  fun observeTransactions(): Flow<List<RewardTransactionEntity>>

  @Query("SELECT COUNT(*) FROM reward_transactions")
  suspend fun countAllTransactions(): Int

  @Query("SELECT COUNT(*) FROM reward_transactions WHERE sessionNonce = :nonce")
  suspend fun countByNonce(nonce: String): Int

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun insertTransaction(transaction: RewardTransactionEntity): Long

  @Transaction
  suspend fun ensureUnifiedWalletInitialized(
    legacySharedPrefsCredits: Int,
    welcomeCreditsAmount: Int,
    nowMs: Long,
  ): RewardBalanceEntity {
    val existing = getBalance()
    val txCount = countAllTransactions()

    // Fold any legacy Room columns if unifiedCredits is 0 while legacy columns hold balance
    val legacyRoomSum =
      if (existing != null) {
        (existing.batchOcrCredits + existing.batchConversionCredits + existing.batchDocumentCredits)
          .coerceAtLeast(0)
      } else {
        0
      }

    var baseCredits =
      when {
        existing == null -> 0
        existing.unifiedCredits > 0 -> existing.unifiedCredits
        else -> legacyRoomSum
      }

    var welcomeAlreadyGranted =
      existing?.welcomeCreditsGranted == true ||
        baseCredits > 0 ||
        txCount > 0 ||
        countByNonce(WELCOME_NONCE) > 0

    // Fold legacy SharedPreferences saved credits at most once
    if (legacySharedPrefsCredits > 0 && countByNonce(LEGACY_PREFS_MIGRATION_NONCE) == 0) {
      val migTx =
        RewardTransactionEntity(
          transactionId = "tx_legacy_prefs_migration",
          sessionNonce = LEGACY_PREFS_MIGRATION_NONCE,
          rewardTypeId = "LEGACY_MIGRATION",
          rewardTitle = "Migrated Saved Credits",
          deltaAmount = legacySharedPrefsCredits,
          adUnitId = "internal",
          isTestMode = false,
          sdkRewardType = "migration",
          sdkRewardAmount = legacySharedPrefsCredits,
          verificationStatus = "MIGRATED_EXISTING_CREDITS",
          grantedAtEpochMs = nowMs,
        )
      if (insertTransaction(migTx) != -1L) {
        baseCredits += legacySharedPrefsCredits
        welcomeAlreadyGranted = true
      }
    }

    // Grant 200 Welcome Credits ONCE only for genuinely new eligible users
    if (!welcomeAlreadyGranted && welcomeCreditsAmount > 0) {
      val welcomeTx =
        RewardTransactionEntity(
          transactionId = "tx_welcome_credits_v1",
          sessionNonce = WELCOME_NONCE,
          rewardTypeId = "WELCOME_CREDITS",
          rewardTitle = "Welcome Credits",
          deltaAmount = welcomeCreditsAmount,
          adUnitId = "internal",
          isTestMode = false,
          sdkRewardType = "welcome_bonus",
          sdkRewardAmount = welcomeCreditsAmount,
          verificationStatus = "WELCOME_BONUS_ONCE",
          grantedAtEpochMs = nowMs,
        )
      if (insertTransaction(welcomeTx) != -1L) {
        baseCredits += welcomeCreditsAmount
        welcomeAlreadyGranted = true
      }
    }

    val updated =
      (existing ?: RewardBalanceEntity(id = 1)).copy(
        unifiedCredits = baseCredits.coerceAtLeast(0),
        welcomeCreditsGranted = welcomeAlreadyGranted,
        updatedAtMs = if (existing == null) nowMs else existing.updatedAtMs,
      )
    if (existing == null || existing != updated) {
      upsertBalance(updated)
    }
    return updated
  }

  @Transaction
  suspend fun grantRewardAtomically(
    transaction: RewardTransactionEntity,
    rewardTypeId: String,
    grantAmount: Int,
    nowMs: Long,
  ): Boolean {
    if (countByNonce(transaction.sessionNonce) > 0) {
      return false
    }
    val insertedRow = insertTransaction(transaction)
    if (insertedRow == -1L) {
      return false
    }
    val current = getBalance() ?: RewardBalanceEntity(id = 1)
    // Theme unlocks stay permanent in ThemeFontPrefs without modifying wallet credits
    val isThemeUnlock = rewardTypeId.startsWith("THEME_")
    val currentUnified =
      if (current.unifiedCredits > 0 || current.welcomeCreditsGranted) current.unifiedCredits
      else (current.batchOcrCredits + current.batchConversionCredits + current.batchDocumentCredits)

    val updated =
      if (isThemeUnlock) {
        current.copy(updatedAtMs = nowMs)
      } else {
        current.copy(
          unifiedCredits = (currentUnified + grantAmount).coerceAtLeast(0),
          welcomeCreditsGranted = true,
          updatedAtMs = nowMs,
        )
      }
    upsertBalance(updated)
    return true
  }

  /**
   * Atomically deducts [cost] from the unified wallet with operationId idempotency
   * to prevent duplicate deductions from repeated taps.
   * Returns:
   *  1 = reserved & deducted
   *  0 = duplicate operationId prevented
   * -1 = insufficient credits
   */
  @Transaction
  suspend fun reserveCreditsAtomically(
    operationId: String,
    featureId: String,
    featureTitle: String,
    cost: Int,
    nowMs: Long,
  ): Int {
    if (cost <= 0) return 1
    val chargeNonce = "charge_$operationId"
    if (countByNonce(chargeNonce) > 0) {
      return 0
    }
    val current = getBalance() ?: RewardBalanceEntity(id = 1)
    val available =
      if (current.unifiedCredits > 0 || current.welcomeCreditsGranted) current.unifiedCredits
      else (current.batchOcrCredits + current.batchConversionCredits + current.batchDocumentCredits)
    if (available < cost) {
      return -1
    }
    val debitTx =
      RewardTransactionEntity(
        transactionId = "op_$operationId",
        sessionNonce = chargeNonce,
        rewardTypeId = featureId,
        rewardTitle = featureTitle,
        deltaAmount = -cost,
        adUnitId = "wallet_debit",
        isTestMode = false,
        sdkRewardType = "wallet_spend",
        sdkRewardAmount = cost,
        verificationStatus = "UNIFIED_WALLET_DEBIT",
        grantedAtEpochMs = nowMs,
      )
    if (insertTransaction(debitTx) == -1L) {
      return 0
    }
    upsertBalance(
      current.copy(
        unifiedCredits = (available - cost).coerceAtLeast(0),
        welcomeCreditsGranted = true,
        updatedAtMs = nowMs,
      )
    )
    return 1
  }

  /**
   * Refunds [cost] back to the unified wallet if the operation failed before processing completed.
   * Guarded by both chargeNonce existence and refundNonce idempotency.
   */
  @Transaction
  suspend fun refundCreditsAtomically(
    operationId: String,
    featureId: String,
    featureTitle: String,
    cost: Int,
    nowMs: Long,
  ): Boolean {
    if (cost <= 0) return false
    val chargeNonce = "charge_$operationId"
    val refundNonce = "refund_$operationId"
    if (countByNonce(chargeNonce) == 0 || countByNonce(refundNonce) > 0) {
      return false
    }
    val refundTx =
      RewardTransactionEntity(
        transactionId = "rf_$operationId",
        sessionNonce = refundNonce,
        rewardTypeId = featureId,
        rewardTitle = "Refund: $featureTitle",
        deltaAmount = cost,
        adUnitId = "wallet_refund",
        isTestMode = false,
        sdkRewardType = "wallet_refund",
        sdkRewardAmount = cost,
        verificationStatus = "PRE_PROCESSING_REFUND",
        grantedAtEpochMs = nowMs,
      )
    if (insertTransaction(refundTx) == -1L) {
      return false
    }
    val current = getBalance() ?: RewardBalanceEntity(id = 1)
    upsertBalance(
      current.copy(
        unifiedCredits = (current.unifiedCredits + cost).coerceAtLeast(0),
        updatedAtMs = nowMs,
      )
    )
    return true
  }

  @Transaction
  suspend fun consumeCreditAtomically(cost: Int, featureId: String, nowMs: Long): Boolean {
    val opId = "${featureId}_${nowMs}_${java.util.UUID.randomUUID().toString().take(8)}"
    return reserveCreditsAtomically(
      operationId = opId,
      featureId = featureId,
      featureTitle = featureId,
      cost = cost,
      nowMs = nowMs,
    ) == 1
  }

  companion object {
    const val WELCOME_NONCE = "welcome_credits_once_v1"
    const val LEGACY_PREFS_MIGRATION_NONCE = "legacy_prefs_credits_migration_v1"
  }
}

@Dao
interface ManagedPdfDao {
  @Query("SELECT * FROM managed_pdfs ORDER BY modifiedAtMs DESC")
  fun observeAllPdfs(): Flow<List<ManagedPdfEntity>>

  @Query("SELECT * FROM managed_pdfs ORDER BY modifiedAtMs DESC")
  suspend fun getAllPdfsSnapshot(): List<ManagedPdfEntity>

  @Query("SELECT * FROM managed_pdfs WHERE id = :id")
  suspend fun getPdfById(id: Long): ManagedPdfEntity?

  @Query("SELECT COUNT(*) FROM managed_pdfs")
  suspend fun countPdfs(): Int

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertPdf(pdf: ManagedPdfEntity): Long

  @Update
  suspend fun updatePdf(pdf: ManagedPdfEntity)

  @Query("UPDATE managed_pdfs SET isFavorite = :isFavorite WHERE id = :id")
  suspend fun setFavorite(id: Long, isFavorite: Boolean)

  @Query("UPDATE managed_pdfs SET lastOpenedAtMs = :openedAtMs WHERE id = :id")
  suspend fun touchLastOpened(id: Long, openedAtMs: Long)

  @Query("DELETE FROM managed_pdfs WHERE id = :id")
  suspend fun deletePdfById(id: Long)
}

@Dao
interface AppNotificationDao {
  @Query("SELECT * FROM app_notifications ORDER BY createdAtMs DESC, id DESC")
  fun observeAll(): Flow<List<AppNotificationEntity>>

  @Query("SELECT COUNT(*) FROM app_notifications WHERE isRead = 0")
  fun observeUnreadCount(): Flow<Int>

  @Query("SELECT * FROM app_notifications WHERE id = :id")
  suspend fun getById(id: Long): AppNotificationEntity?

  @Query("SELECT * FROM app_notifications WHERE dedupKey = :dedupKey ORDER BY createdAtMs DESC LIMIT 1")
  suspend fun getLatestByDedupKey(dedupKey: String): AppNotificationEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insert(notification: AppNotificationEntity): Long

  @Query("UPDATE app_notifications SET deliveredToSystem = :delivered WHERE id = :id")
  suspend fun markDeliveredToSystem(id: Long, delivered: Boolean = true)

  @Query("UPDATE app_notifications SET isRead = 1 WHERE id = :id")
  suspend fun markAsRead(id: Long)

  @Query("UPDATE app_notifications SET isRead = 1 WHERE isRead = 0")
  suspend fun markAllAsRead()

  @Query("DELETE FROM app_notifications WHERE id = :id")
  suspend fun deleteById(id: Long)

  @Query("DELETE FROM app_notifications")
  suspend fun clearAll()

  @Query(
    """
    DELETE FROM app_notifications
    WHERE id NOT IN (
      SELECT id FROM app_notifications ORDER BY createdAtMs DESC, id DESC LIMIT :keepCount
    )
    """
  )
  suspend fun pruneOld(keepCount: Int = 150)
}
