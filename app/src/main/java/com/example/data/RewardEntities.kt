package com.example.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "reward_balances")
data class RewardBalanceEntity(
  @PrimaryKey val id: Int = 1,
  val unifiedCredits: Int = 0,
  val welcomeCreditsGranted: Boolean = false,
  val batchOcrCredits: Int = 0,
  val batchConversionCredits: Int = 0,
  val batchDocumentCredits: Int = 0,
  val advancedPassExpiresAtMs: Long = 0L,
  val updatedAtMs: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "reward_transactions",
  indices = [
    Index(value = ["sessionNonce"], unique = true),
    Index(value = ["grantedAtEpochMs"]),
  ],
)
data class RewardTransactionEntity(
  @PrimaryKey val transactionId: String,
  val sessionNonce: String,
  val rewardTypeId: String,
  val rewardTitle: String,
  val deltaAmount: Int,
  val adUnitId: String,
  val isTestMode: Boolean,
  val sdkRewardType: String,
  val sdkRewardAmount: Int,
  val verificationStatus: String,
  val grantedAtEpochMs: Long,
  val expiresAtEpochMs: Long? = null,
)

@Entity(
  tableName = "managed_pdfs",
  indices = [Index(value = ["modifiedAtMs"])],
)
data class ManagedPdfEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val displayName: String,
  val filePath: String,
  val pageCount: Int,
  val fileSizeBytes: Long,
  val createdAtMs: Long = System.currentTimeMillis(),
  val modifiedAtMs: Long = System.currentTimeMillis(),
  val mimeType: String = "application/pdf",
  val documentFormat: String = "PDF",
  val sourceUriString: String? = null,
  val isFavorite: Boolean = false,
  val lastOpenedAtMs: Long = 0L,
)
