package com.example.work

import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.PocketPdfApplication
import com.example.data.PocketPdfDatabase
import com.example.notifications.NotificationCategory
import com.example.notifications.NotificationDestinationType
import com.example.notifications.NotificationPreferencesStore
import com.example.notifications.SmartNotificationManager
import com.example.pdf.CompressionQuality
import com.example.pdf.PdfEngine
import com.example.pdf.PdfRepository
import java.io.File

/**
 * Reliable background document worker powered by Jetpack WorkManager + dataSync ForegroundInfo.
 * Continues processing conversion, compression, and batch stamping even when the user leaves the
 * app, updating real progress notifications and posting actionable completion/error notifications.
 */
class DocumentTaskWorker(
  appContext: Context,
  params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

  override suspend fun doWork(): Result {
    val taskType = inputData.getString(KEY_TASK_TYPE) ?: return Result.failure()
    val app = applicationContext as? PocketPdfApplication
    val db = app?.database ?: PocketPdfDatabase.getInstance(applicationContext)
    val engine = app?.pdfEngine ?: PdfEngine(applicationContext)
    val repository = app?.pdfRepository ?: PdfRepository(db.managedPdfDao(), engine)
    val notifManager =
      app?.notificationManager
        ?: SmartNotificationManager(
          context = applicationContext,
          notificationDao = db.appNotificationDao(),
          preferencesStore = NotificationPreferencesStore(applicationContext),
        )

    val progressNotifId = (id.hashCode() and 0x0FFFFFFF).coerceAtLeast(20_000)

    return try {
      when (taskType) {
        TASK_CONVERT_TO_PDF -> {
          val docId = inputData.getLong(KEY_DOC_ID, -1L)
          val entity =
            repository.getPdfById(docId)
              ?: return failWithAlert(notifManager, progressNotifId, "Document Conversion", "Document record not found.")
          val sourceFile = File(entity.filePath)
          if (!sourceFile.exists()) {
            return failWithAlert(notifManager, progressNotifId, "Document Conversion", "Source file '${entity.displayName}' is missing.")
          }

          promoteForegroundSafe(notifManager, progressNotifId, "Converting to PDF", "Processing ${entity.displayName}…", 20)
          setProgress(workDataOf(KEY_PROGRESS to 25))

          val outputPdf = repository.convertDocumentToPdf(entity)
          setProgress(workDataOf(KEY_PROGRESS to 100, KEY_RESULT_DOC_ID to outputPdf.id))
          notifManager.cancelProgressNotification(progressNotifId)

          notifManager.dispatch(
            category = NotificationCategory.CONVERSION,
            title = "PDF Conversion Complete",
            message = "\"${outputPdf.displayName}\" (${outputPdf.pageCount} page(s)) is ready.",
            destinationType = NotificationDestinationType.PDF_VIEWER,
            targetPdfId = outputPdf.id,
            actionLabel = "Open Result",
            dedupKey = "bg_conv_${outputPdf.id}",
            filePath = outputPdf.filePath,
            mimeType = "application/pdf",
          )
          Result.success(workDataOf(KEY_RESULT_DOC_ID to outputPdf.id))
        }
        TASK_COMPRESS_PDF -> {
          val docId = inputData.getLong(KEY_DOC_ID, -1L)
          val qualityName = inputData.getString(KEY_QUALITY) ?: CompressionQuality.MEDIUM.name
          val quality = runCatching { CompressionQuality.valueOf(qualityName) }.getOrDefault(CompressionQuality.MEDIUM)
          val entity =
            repository.getPdfById(docId)
              ?: return failWithAlert(notifManager, progressNotifId, "PDF Compression", "PDF record not found.")

          promoteForegroundSafe(notifManager, progressNotifId, "Compressing PDF", "Optimizing ${entity.displayName}…", 30)
          setProgress(workDataOf(KEY_PROGRESS to 30))

          val (saved, report) = repository.compressPdf(entity, quality)
          setProgress(workDataOf(KEY_PROGRESS to 100, KEY_RESULT_DOC_ID to saved.id))
          notifManager.cancelProgressNotification(progressNotifId)

          val summary =
            if (report.retainedOriginal) "Already compact (${report.originalBytes / 1024} KB)."
            else "Reduced by ${report.savedPercent}%."
          notifManager.dispatch(
            category = NotificationCategory.COMPRESSION,
            title = "PDF Compression Complete",
            message = "\"${saved.displayName}\" — $summary",
            destinationType = NotificationDestinationType.PDF_VIEWER,
            targetPdfId = saved.id,
            actionLabel = "Open PDF",
            dedupKey = "bg_compress_${saved.id}_${report.compressedBytes}",
            filePath = saved.filePath,
            mimeType = "application/pdf",
          )
          Result.success(workDataOf(KEY_RESULT_DOC_ID to saved.id))
        }
        TASK_BATCH_STAMP -> {
          val docIds = inputData.getLongArray(KEY_DOC_IDS)?.toList().orEmpty()
          val stampText = inputData.getString(KEY_STAMP_TEXT)?.ifBlank { "CONFIDENTIAL" } ?: "CONFIDENTIAL"
          val entities = docIds.mapNotNull { repository.getPdfById(it) }
          if (entities.isEmpty()) {
            return failWithAlert(notifManager, progressNotifId, "Batch Watermark", "No valid PDFs selected.")
          }

          promoteForegroundSafe(notifManager, progressNotifId, "Stamping ${entities.size} PDFs", "Applying '$stampText'…", 15)
          val stamped = mutableListOf<Long>()
          var firstPath: String? = null
          entities.forEachIndexed { idx, pdf ->
            val pct = (((idx + 1) * 90) / entities.size).coerceIn(10, 95)
            notifManager.showProgressNotification(
              progressNotifId,
              "Stamping PDFs (${idx + 1}/${entities.size})",
              pdf.displayName,
              pct,
            )
            setProgress(workDataOf(KEY_PROGRESS to pct))
            val out = repository.stampBatch(listOf(pdf), stampText)
            out.firstOrNull()?.let {
              stamped.add(it.id)
              if (firstPath == null) firstPath = it.filePath
            }
          }
          notifManager.cancelProgressNotification(progressNotifId)
          notifManager.dispatch(
            category = NotificationCategory.CONVERSION,
            title = "Batch Watermark Complete",
            message = "Processed ${stamped.size} of ${entities.size} document(s) successfully.",
            destinationType = NotificationDestinationType.FILES,
            targetPdfId = stamped.firstOrNull(),
            actionLabel = "View Location",
            dedupKey = "bg_batch_${stamped.firstOrNull()}_${stamped.size}",
            filePath = firstPath,
            mimeType = "application/pdf",
          )
          Result.success(workDataOf(KEY_RESULT_DOC_ID to (stamped.firstOrNull() ?: -1L)))
        }
        else -> failWithAlert(notifManager, progressNotifId, "Document Task", "Unknown task type: $taskType")
      }
    } catch (t: Throwable) {
      notifManager.cancelProgressNotification(progressNotifId)
      failWithAlert(
        notifManager,
        progressNotifId,
        taskType,
        t.localizedMessage ?: "Background document task failed.",
      )
    }
  }

  private suspend fun promoteForegroundSafe(
    notifManager: SmartNotificationManager,
    notifId: Int,
    title: String,
    message: String,
    progress: Int,
  ) {
    val notification = notifManager.buildProgressNotification(notifId, title, message, progress)
    val fgInfo =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        ForegroundInfo(notifId, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
      } else {
        ForegroundInfo(notifId, notification)
      }
    runCatching { setForeground(fgInfo) }
  }

  private suspend fun failWithAlert(
    notifManager: SmartNotificationManager,
    notifId: Int,
    taskName: String,
    reason: String,
  ): Result {
    notifManager.cancelProgressNotification(notifId)
    notifManager.dispatch(
      category = NotificationCategory.ALERT,
      title = "Task Failed: $taskName",
      message = reason,
      destinationType = NotificationDestinationType.NOTIFICATION_CENTER,
      actionLabel = "Details",
      dedupKey = "bg_err_${taskName}_${reason.hashCode()}",
    )
    return Result.failure(workDataOf(KEY_ERROR_MESSAGE to reason))
  }

  companion object {
    const val KEY_TASK_TYPE = "task_type"
    const val KEY_DOC_ID = "doc_id"
    const val KEY_DOC_IDS = "doc_ids"
    const val KEY_QUALITY = "quality"
    const val KEY_STAMP_TEXT = "stamp_text"
    const val KEY_PROGRESS = "progress"
    const val KEY_RESULT_DOC_ID = "result_doc_id"
    const val KEY_ERROR_MESSAGE = "error_message"

    const val TASK_CONVERT_TO_PDF = "convert_to_pdf"
    const val TASK_COMPRESS_PDF = "compress_pdf"
    const val TASK_BATCH_STAMP = "batch_stamp"
  }
}

object BackgroundDocumentWorkScheduler {

  fun enqueueConversionToPdf(context: Context, docId: Long) {
    enqueueUnique(
      context = context,
      uniqueName = "convert_doc_$docId",
      data =
        Data.Builder()
          .putString(DocumentTaskWorker.KEY_TASK_TYPE, DocumentTaskWorker.TASK_CONVERT_TO_PDF)
          .putLong(DocumentTaskWorker.KEY_DOC_ID, docId)
          .build(),
    )
  }

  fun enqueueCompression(context: Context, docId: Long, quality: CompressionQuality) {
    enqueueUnique(
      context = context,
      uniqueName = "compress_pdf_$docId",
      data =
        Data.Builder()
          .putString(DocumentTaskWorker.KEY_TASK_TYPE, DocumentTaskWorker.TASK_COMPRESS_PDF)
          .putLong(DocumentTaskWorker.KEY_DOC_ID, docId)
          .putString(DocumentTaskWorker.KEY_QUALITY, quality.name)
          .build(),
    )
  }

  fun enqueueBatchStamp(context: Context, docIds: List<Long>, stampText: String) {
    enqueueUnique(
      context = context,
      uniqueName = "batch_stamp_${docIds.hashCode()}",
      data =
        Data.Builder()
          .putString(DocumentTaskWorker.KEY_TASK_TYPE, DocumentTaskWorker.TASK_BATCH_STAMP)
          .putLongArray(DocumentTaskWorker.KEY_DOC_IDS, docIds.toLongArray())
          .putString(DocumentTaskWorker.KEY_STAMP_TEXT, stampText)
          .build(),
    )
  }

  private fun enqueueUnique(context: Context, uniqueName: String, data: Data) {
    val req =
      OneTimeWorkRequestBuilder<DocumentTaskWorker>()
        .setInputData(data)
        .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
        .build()
    runCatching {
      WorkManager.getInstance(context.applicationContext)
        .enqueueUniqueWork(uniqueName, ExistingWorkPolicy.REPLACE, req)
    }
  }
}
