package com.example.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
  tableName = "app_notifications",
  indices = [
    Index(value = ["createdAtMs"]),
    Index(value = ["isRead"]),
    Index(value = ["dedupKey"]),
  ],
)
data class AppNotificationEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val categoryId: String,
  val title: String,
  val message: String,
  val destinationType: String,
  val targetPdfId: Long? = null,
  val actionLabel: String? = null,
  val dedupKey: String,
  val isRead: Boolean = false,
  val deliveredToSystem: Boolean = false,
  val createdAtMs: Long = System.currentTimeMillis(),
)
