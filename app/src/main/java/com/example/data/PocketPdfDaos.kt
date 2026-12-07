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

  @Query("SELECT COUNT(*) FROM reward_transactions WHERE sessionNonce = :nonce")
  suspend fun countByNonce(nonce: String): Int

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun insertTransaction(transaction: RewardTransactionEntity): Long

  @Transaction
  suspend fun grantRewardAtomically(
    transaction: RewardTransactionEntity,
    rewardTypeId: String,
    grantAmount: Int,
    passDurationMs: Long?,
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
    val updated =
      when (rewardTypeId) {
        "BATCH_OCR" ->
          current.copy(
            batchOcrCredits = current.batchOcrCredits + grantAmount,
            updatedAtMs = nowMs,
          )
        "BATCH_CONVERSION" ->
          current.copy(
            batchConversionCredits = current.batchConversionCredits + grantAmount,
            updatedAtMs = nowMs,
          )
        "BATCH_DOCUMENT" ->
          current.copy(
            batchDocumentCredits = current.batchDocumentCredits + grantAmount,
            updatedAtMs = nowMs,
          )
        "ADVANCED_BATCH_PASS" -> {
          val baseTime = maxOf(current.advancedPassExpiresAtMs, nowMs)
          current.copy(
            advancedPassExpiresAtMs = baseTime + (passDurationMs ?: 86_400_000L),
            updatedAtMs = nowMs,
          )
        }
        else -> current
      }
    upsertBalance(updated)
    return true
  }

  @Transaction
  suspend fun consumeCreditAtomically(rewardTypeId: String, nowMs: Long): Boolean {
    val current = getBalance() ?: return false
    return when (rewardTypeId) {
      "BATCH_OCR" -> {
        if (current.batchOcrCredits <= 0) false
        else {
          upsertBalance(current.copy(batchOcrCredits = current.batchOcrCredits - 1, updatedAtMs = nowMs))
          true
        }
      }
      "BATCH_CONVERSION" -> {
        if (current.batchConversionCredits <= 0) false
        else {
          upsertBalance(
            current.copy(
              batchConversionCredits = current.batchConversionCredits - 1,
              updatedAtMs = nowMs,
            )
          )
          true
        }
      }
      "BATCH_DOCUMENT" -> {
        if (current.batchDocumentCredits <= 0) false
        else {
          upsertBalance(
            current.copy(
              batchDocumentCredits = current.batchDocumentCredits - 1,
              updatedAtMs = nowMs,
            )
          )
          true
        }
      }
      "ADVANCED_BATCH_PASS" -> current.advancedPassExpiresAtMs > nowMs
      else -> false
    }
  }
}

@Dao
interface ManagedPdfDao {
  @Query("SELECT * FROM managed_pdfs ORDER BY modifiedAtMs DESC")
  fun observeAllPdfs(): Flow<List<ManagedPdfEntity>>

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
