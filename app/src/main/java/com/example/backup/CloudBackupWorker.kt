package com.example.backup

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.PocketPdfApplication
import java.util.concurrent.TimeUnit

/**
 * Optional, constraint-respecting background backup worker.
 *
 * - Runs ONLY when the user explicitly enables Automatic Backup and is signed in.
 * - Requires network (unmetered Wi-Fi by default), non-low battery, and non-low storage.
 * - Never shows foreground-service notifications and never prompts silently if OAuth consent is missing.
 */
class CloudBackupWorker(
  appContext: Context,
  workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {

  override suspend fun doWork(): Result {
    val app = applicationContext as? PocketPdfApplication ?: return Result.success()
    val coordinator = app.cloudBackupCoordinator
    val settings = coordinator.settings.value
    if (!settings.autoBackupEnabled) {
      return Result.success()
    }
    if (coordinator.accountState.value !is CloudAccountState.SignedIn) {
      return Result.success()
    }
    return when (coordinator.runAutomaticBackupIfAuthorized()) {
      AutoBackupWorkerOutcome.Success,
      AutoBackupWorkerOutcome.Skipped -> Result.success()
      AutoBackupWorkerOutcome.RetryLater -> Result.retry()
    }
  }

  companion object {
    const val UNIQUE_WORK_NAME = "pocket_pdf_cloud_auto_backup"

    fun schedule(
      context: Context,
      intervalDays: Int,
      wifiOnly: Boolean,
    ) {
      val safeDays = intervalDays.coerceIn(1, 30).toLong()
      val constraints =
        Constraints.Builder()
          .setRequiredNetworkType(if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
          .setRequiresBatteryNotLow(true)
          .setRequiresStorageNotLow(true)
          .build()
      val request =
        PeriodicWorkRequestBuilder<CloudBackupWorker>(safeDays, TimeUnit.DAYS)
          .setConstraints(constraints)
          .build()
      WorkManager.getInstance(context.applicationContext)
        .enqueueUniquePeriodicWork(
          UNIQUE_WORK_NAME,
          ExistingPeriodicWorkPolicy.UPDATE,
          request,
        )
    }

    fun cancel(context: Context) {
      WorkManager.getInstance(context.applicationContext)
        .cancelUniqueWork(UNIQUE_WORK_NAME)
    }
  }
}

enum class AutoBackupWorkerOutcome {
  Success,
  Skipped,
  RetryLater,
}
