package com.example.notifications

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationChannelGroup
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.MainActivity
import com.example.R
import com.example.data.AppNotificationDao
import com.example.data.AppNotificationEntity
import java.io.File
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class NotificationPermissionStatus(
  val requiresRuntimePermission: Boolean,
  val isPostNotificationsGranted: Boolean,
  val areOsNotificationsEnabled: Boolean,
  val hasShownPrompt: Boolean,
  val userDeclined: Boolean,
  val systemPermissionRequested: Boolean = false,
  val shouldShowRationale: Boolean = false,
) {
  val canPostSystemNotifications: Boolean
    get() = areOsNotificationsEnabled && (!requiresRuntimePermission || isPostNotificationsGranted)

  val isPermanentlyDenied: Boolean
    get() =
      requiresRuntimePermission &&
        !isPostNotificationsGranted &&
        systemPermissionRequested &&
        !shouldShowRationale

  val canRequestRuntimePermission: Boolean
    get() =
      requiresRuntimePermission &&
        !isPostNotificationsGranted &&
        !isPermanentlyDenied
}

object NotificationPermissionHelper {
  fun requiresRuntimePermission(sdkInt: Int = Build.VERSION.SDK_INT): Boolean =
    sdkInt >= Build.VERSION_CODES.TIRAMISU

  fun isPostNotificationsGranted(
    context: Context,
    sdkInt: Int = Build.VERSION.SDK_INT,
  ): Boolean {
    if (!requiresRuntimePermission(sdkInt)) return true
    return ContextCompat.checkSelfPermission(
      context,
      Manifest.permission.POST_NOTIFICATIONS,
    ) == PackageManager.PERMISSION_GRANTED
  }

  fun areOsNotificationsEnabled(context: Context): Boolean =
    runCatching { NotificationManagerCompat.from(context).areNotificationsEnabled() }
      .getOrDefault(false)

  fun canPostSystemNotifications(
    context: Context,
    sdkInt: Int = Build.VERSION.SDK_INT,
  ): Boolean = areOsNotificationsEnabled(context) && isPostNotificationsGranted(context, sdkInt)

  fun buildSystemNotificationSettingsIntent(context: Context): Intent {
    val pkg = context.packageName
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
        putExtra(Settings.EXTRA_APP_PACKAGE, pkg)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    } else {
      Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.fromParts("package", pkg, null)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    }
  }

  fun openSystemNotificationSettings(context: Context): Boolean {
    val primary = buildSystemNotificationSettingsIntent(context)
    val launchedPrimary = runCatching { context.startActivity(primary) }.isSuccess
    if (launchedPrimary) return true
    val fallback =
      Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.fromParts("package", context.packageName, null)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    return runCatching { context.startActivity(fallback) }.isSuccess
  }
}

class SmartNotificationManager(
  context: Context,
  private val notificationDao: AppNotificationDao,
  val preferencesStore: NotificationPreferencesStore,
  private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
  private val clock: () -> Long = System::currentTimeMillis,
  private val sdkIntProvider: () -> Int = { Build.VERSION.SDK_INT },
  private val systemDeliveryChecker: (Context) -> Boolean = { ctx ->
    NotificationPermissionHelper.canPostSystemNotifications(ctx, sdkIntProvider())
  },
) {
  private val appContext = context.applicationContext
  private val appScope = CoroutineScope(SupervisorJob() + ioDispatcher)
  private val dispatchMutex = Mutex()

  val allNotifications: Flow<List<AppNotificationEntity>> = notificationDao.observeAll()
  val unreadCount: Flow<Int> = notificationDao.observeUnreadCount()

  init {
    createNotificationChannels()
  }

  fun createNotificationChannels() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
    val manager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
      ?: return

    val groups =
      listOf(
        NotificationChannelGroup("com.egdarworks.pocketpdftools.TASKS", "Document Tasks & Exports"),
        NotificationChannelGroup("com.egdarworks.pocketpdftools.UPDATES", "Updates & Rewards"),
        NotificationChannelGroup("com.egdarworks.pocketpdftools.REMINDERS", "Workspace Reminders"),
      )
    manager.createNotificationChannelGroups(groups)

    val channels =
      NotificationChannelSpec.entries.map { spec ->
        val importance =
          when (spec) {
            NotificationChannelSpec.IMPORTANT_ALERTS -> NotificationManager.IMPORTANCE_HIGH
            NotificationChannelSpec.REMINDERS -> NotificationManager.IMPORTANCE_LOW
            else -> NotificationManager.IMPORTANCE_DEFAULT
          }
        NotificationChannel(
          spec.channelId,
          appContext.getString(spec.titleRes),
          importance,
        ).apply {
          description = appContext.getString(spec.descriptionRes)
          group = spec.groupKey
          enableLights(true)
          lightColor = INDIGO_ACCENT_COLOR_INT
        }
      }
    manager.createNotificationChannels(channels)
  }

  fun permissionStatus(shouldShowRationale: Boolean = false): NotificationPermissionStatus {
    val sdkInt = sdkIntProvider()
    val requiresRuntime = NotificationPermissionHelper.requiresRuntimePermission(sdkInt)
    val granted = NotificationPermissionHelper.isPostNotificationsGranted(appContext, sdkInt)
    val osEnabled = NotificationPermissionHelper.areOsNotificationsEnabled(appContext)
    val pref = preferencesStore.state.value
    return NotificationPermissionStatus(
      requiresRuntimePermission = requiresRuntime,
      isPostNotificationsGranted = granted,
      areOsNotificationsEnabled = osEnabled,
      hasShownPrompt = pref.hasShownPermissionPrompt,
      userDeclined = pref.userDeclinedPermission,
      systemPermissionRequested = pref.systemPermissionRequested,
      shouldShowRationale = requiresRuntime && !granted && shouldShowRationale,
    )
  }

  fun shouldOfferPermissionPromptAfterTask(): Boolean {
    val sdkInt = sdkIntProvider()
    return preferencesStore.shouldOfferPostTaskPermissionPrompt(
      requiresRuntimePermission = NotificationPermissionHelper.requiresRuntimePermission(sdkInt),
      isSystemGranted = systemDeliveryChecker(appContext),
    )
  }

  suspend fun dispatch(
    category: NotificationCategory,
    title: String,
    message: String,
    destinationType: NotificationDestinationType,
    targetPdfId: Long? = null,
    actionLabel: String? = null,
    dedupKey: String,
    dedupWindowMs: Long = DEFAULT_DEDUP_WINDOW_MS,
    filePath: String? = null,
    mimeType: String? = null,
  ): Long? {
    val cleanTitle = title.trim()
    val cleanMessage = message.trim()
    if (cleanTitle.isBlank() || cleanMessage.isBlank()) return null

    if (category != NotificationCategory.ALERT && !preferencesStore.state.value.isCategoryEnabled(category)) {
      return null
    }

    return dispatchMutex.withLock {
      val now = clock()
      if (category == NotificationCategory.REMINDER && !preferencesStore.canSendReminderNow(now)) {
        return@withLock null
      }

      val previous = notificationDao.getLatestByDedupKey(dedupKey)
      if (previous != null && (now - previous.createdAtMs) < dedupWindowMs) {
        return@withLock null
      }

      val entity =
        AppNotificationEntity(
          categoryId = category.id,
          title = cleanTitle,
          message = cleanMessage,
          destinationType = destinationType.id,
          targetPdfId = targetPdfId,
          actionLabel = actionLabel,
          dedupKey = dedupKey,
          isRead = false,
          deliveredToSystem = false,
          createdAtMs = now,
        )

      val insertedId = notificationDao.insert(entity)
      if (category == NotificationCategory.REMINDER) {
        preferencesStore.recordReminderSent(now)
      }
      notificationDao.pruneOld(keepCount = 150)

      if (systemDeliveryChecker(appContext)) {
        val posted =
          postSystemNotification(
            notificationId = insertedId,
            category = category,
            title = cleanTitle,
            message = cleanMessage,
            destinationType = destinationType,
            targetPdfId = targetPdfId,
            actionLabel = actionLabel,
            filePath = filePath,
            mimeType = mimeType,
          )
        if (posted) {
          notificationDao.markDeliveredToSystem(insertedId, true)
        }
      }

      insertedId
    }
  }

  fun notifyAsync(
    category: NotificationCategory,
    title: String,
    message: String,
    destinationType: NotificationDestinationType,
    targetPdfId: Long? = null,
    actionLabel: String? = null,
    dedupKey: String,
    dedupWindowMs: Long = DEFAULT_DEDUP_WINDOW_MS,
    filePath: String? = null,
    mimeType: String? = null,
  ) {
    appScope.launch {
      runCatching {
        dispatch(
          category = category,
          title = title,
          message = message,
          destinationType = destinationType,
          targetPdfId = targetPdfId,
          actionLabel = actionLabel,
          dedupKey = dedupKey,
          dedupWindowMs = dedupWindowMs,
          filePath = filePath,
          mimeType = mimeType,
        )
      }
    }
  }

  @SuppressLint("MissingPermission")
  fun buildProgressNotification(
    taskId: Int,
    title: String,
    message: String,
    progress: Int,
    maxProgress: Int = 100,
    indeterminate: Boolean = false,
  ): Notification {
    createNotificationChannels()
    val tapIntent =
      NotificationIntentContract.populateIntent(
        Intent(appContext, MainActivity::class.java),
        notificationId = -1L,
        destinationType = NotificationDestinationType.FILES,
        actionKind = "progress",
        context = appContext,
      )
    val safeProgressReqCode = -((taskId and 0x0FFFFFFF).coerceAtLeast(1))
    val tapPending =
      PendingIntent.getActivity(
        appContext,
        safeProgressReqCode,
        tapIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )
    return NotificationCompat.Builder(appContext, NotificationChannelSpec.TASKS.channelId)
      .setSmallIcon(R.drawable.ic_notif_convert)
      .setContentTitle(title)
      .setContentText(message)
      .setOngoing(true)
      .setOnlyAlertOnce(true)
      .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
      .setProgress(maxProgress, progress.coerceIn(0, maxProgress), indeterminate)
      .setPriority(NotificationCompat.PRIORITY_LOW)
      .setContentIntent(tapPending)
      .build()
  }

  @SuppressLint("MissingPermission")
  fun showProgressNotification(
    taskId: Int,
    title: String,
    message: String,
    progress: Int,
    maxProgress: Int = 100,
    indeterminate: Boolean = false,
  ): Notification {
    val notification =
      buildProgressNotification(taskId, title, message, progress, maxProgress, indeterminate)
    if (systemDeliveryChecker(appContext)) {
      runCatching { NotificationManagerCompat.from(appContext).notify(taskId, notification) }
    }
    return notification
  }

  fun cancelProgressNotification(taskId: Int) {
    runCatching { NotificationManagerCompat.from(appContext).cancel(taskId) }
  }

  fun buildMarkReadPendingIntent(
    notificationId: Long,
    requestCode: Int =
      (((notificationId % 400_000_000L).toInt()).coerceAtLeast(1) * 5) + 4,
  ): PendingIntent {
    val markReadIntent =
      Intent(appContext, NotificationActionReceiver::class.java).apply {
        action = NotificationIntentContract.ACTION_MARK_NOTIFICATION_READ
        putExtra(NotificationIntentContract.EXTRA_NOTIFICATION_DB_ID, notificationId)
      }
    return PendingIntent.getBroadcast(
      appContext,
      requestCode,
      markReadIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
  }

  @SuppressLint("MissingPermission")
  private fun postSystemNotification(
    notificationId: Long,
    category: NotificationCategory,
    title: String,
    message: String,
    destinationType: NotificationDestinationType,
    targetPdfId: Long?,
    actionLabel: String?,
    filePath: String?,
    mimeType: String?,
  ): Boolean {
    return runCatching {
      createNotificationChannels()
      val safeSlot = ((notificationId % 400_000_000L).toInt()).coerceAtLeast(1)
      val baseCode = safeSlot * 5

      val tapIntent =
        NotificationIntentContract.populateIntent(
          Intent(appContext, MainActivity::class.java),
          notificationId = notificationId,
          destinationType = destinationType,
          pdfId = targetPdfId,
          filePath = filePath,
          mimeType = mimeType,
          actionKind = "tap",
          context = appContext,
        )
      val tapPendingIntent =
        PendingIntent.getActivity(
          appContext,
          baseCode,
          tapIntent,
          PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

      val builder =
        NotificationCompat.Builder(appContext, category.channelSpec.channelId)
          .setSmallIcon(category.smallIconRes())
          .setContentTitle(title)
          .setContentText(message)
          .setStyle(NotificationCompat.BigTextStyle().bigText(message))
          .setColor(INDIGO_ACCENT_COLOR_INT)
          .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
          .setCategory(
            when (category) {
              NotificationCategory.REMINDER -> NotificationCompat.CATEGORY_REMINDER
              NotificationCategory.UPDATE -> NotificationCompat.CATEGORY_RECOMMENDATION
              NotificationCategory.ALERT -> NotificationCompat.CATEGORY_ERROR
              else -> NotificationCompat.CATEGORY_STATUS
            }
          )
          .setPriority(
            when (category) {
              NotificationCategory.ALERT -> NotificationCompat.PRIORITY_HIGH
              NotificationCategory.REMINDER -> NotificationCompat.PRIORITY_LOW
              else -> NotificationCompat.PRIORITY_DEFAULT
            }
          )
          .setAutoCancel(true)
          .setOnlyAlertOnce(true)
          .setContentIntent(tapPendingIntent)

      var actionCount = 0

      // Distinct Action 1: Open Result / Primary CTA
      if (!actionLabel.isNullOrBlank()) {
        val openActionIntent =
          NotificationIntentContract.populateIntent(
            Intent(appContext, MainActivity::class.java),
            notificationId = notificationId,
            destinationType = destinationType,
            pdfId = targetPdfId,
            filePath = filePath,
            mimeType = mimeType,
            actionKind = "open_result",
            context = appContext,
          )
        val openPending =
          PendingIntent.getActivity(
            appContext,
            baseCode + 1,
            openActionIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
          )
        builder.addAction(0, actionLabel, openPending)
        actionCount++
      }

      // Distinct Action 2: Share exported/processed file when available via FileProvider
      if (!filePath.isNullOrBlank()) {
        val file = File(filePath)
        val shareUri =
          if (file.exists()) {
            runCatching {
              FileProvider.getUriForFile(appContext, "${appContext.packageName}.fileprovider", file)
            }.getOrNull()
          } else null
        if (shareUri != null) {
          val resolvedMime = mimeType ?: "application/pdf"
          val sendIntent =
            Intent(Intent.ACTION_SEND).apply {
              type = resolvedMime
              putExtra(Intent.EXTRA_STREAM, shareUri)
              addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
          val chooser =
            Intent.createChooser(sendIntent, "Share Document").apply {
              addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
          val sharePending =
            PendingIntent.getActivity(
              appContext,
              baseCode + 2,
              chooser,
              PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
          builder.addAction(0, "Share", sharePending)
          actionCount++
        }
      }

      // Distinct Action 3: View Location in Files library for task/export notifications
      if (
        category in setOf(
          NotificationCategory.CONVERSION,
          NotificationCategory.COMPRESSION,
          NotificationCategory.EXPORT,
        ) && destinationType != NotificationDestinationType.FILES
      ) {
        val locationIntent =
          NotificationIntentContract.populateIntent(
            Intent(appContext, MainActivity::class.java),
            notificationId = notificationId,
            destinationType = NotificationDestinationType.FILES,
            pdfId = targetPdfId,
            actionKind = "view_location",
            context = appContext,
          )
        val locationPending =
          PendingIntent.getActivity(
            appContext,
            baseCode + 3,
            locationIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
          )
        builder.addAction(0, "View Location", locationPending)
        actionCount++
      }

      // Background broadcast action to mark read & dismiss without opening UI when slot < 3
      if (actionCount < 3) {
        builder.addAction(0, "Mark Read", buildMarkReadPendingIntent(notificationId, baseCode + 4))
      }

      val notifIdInt = (notificationId and 0x7FFFFFFFL).toInt().coerceAtLeast(1)
      NotificationManagerCompat.from(appContext).notify(notifIdInt, builder.build())
      true
    }.getOrDefault(false)
  }

  // -------------------------------------------------------------------------
  // Domain-specific typed helpers (clean dedup keys & correct deep links)
  // -------------------------------------------------------------------------

  fun notifyConversionComplete(
    title: String,
    message: String,
    pdfId: Long? = null,
    destination: NotificationDestinationType =
      if (pdfId != null && pdfId > 0L) NotificationDestinationType.PDF_VIEWER
      else NotificationDestinationType.FILES,
    dedupSuffix: String = title,
    filePath: String? = null,
    mimeType: String? = "application/pdf",
  ) {
    notifyAsync(
      category = NotificationCategory.CONVERSION,
      title = title,
      message = message,
      destinationType = destination,
      targetPdfId = pdfId,
      actionLabel = if (pdfId != null) "Open Result" else "View",
      dedupKey = "conv_${pdfId ?: dedupSuffix}",
      dedupWindowMs = TASK_DEDUP_WINDOW_MS,
      filePath = filePath,
      mimeType = mimeType,
    )
  }

  fun notifyCompressionComplete(
    fileName: String,
    summary: String,
    pdfId: Long? = null,
    filePath: String? = null,
  ) {
    notifyAsync(
      category = NotificationCategory.COMPRESSION,
      title = "PDF Compression Complete",
      message = "\"$fileName\" — $summary",
      destinationType =
        if (pdfId != null && pdfId > 0L) NotificationDestinationType.PDF_VIEWER
        else NotificationDestinationType.FILES,
      targetPdfId = pdfId,
      actionLabel = "Open PDF",
      dedupKey = "compress_${pdfId ?: fileName}",
      dedupWindowMs = TASK_DEDUP_WINDOW_MS,
      filePath = filePath,
      mimeType = "application/pdf",
    )
  }

  fun notifyOcrComplete(
    title: String = "OCR Text Extracted",
    summary: String,
    destination: NotificationDestinationType = NotificationDestinationType.PHOTO_OCR,
    pdfId: Long? = null,
    dedupSuffix: String = title,
    filePath: String? = null,
  ) {
    notifyAsync(
      category = NotificationCategory.OCR,
      title = title,
      message = summary,
      destinationType = destination,
      targetPdfId = pdfId,
      actionLabel = "View Text",
      dedupKey = "ocr_${pdfId ?: dedupSuffix}",
      dedupWindowMs = TASK_DEDUP_WINDOW_MS,
      filePath = filePath,
      mimeType = "text/plain",
    )
  }

  fun notifyExportComplete(
    fileName: String,
    detail: String = "Document saved and ready to open or share.",
    pdfId: Long? = null,
    destination: NotificationDestinationType =
      if (pdfId != null && pdfId > 0L) NotificationDestinationType.PDF_VIEWER
      else NotificationDestinationType.FILES,
    filePath: String? = null,
    mimeType: String? = "application/pdf",
  ) {
    notifyAsync(
      category = NotificationCategory.EXPORT,
      title = "Document Export Complete",
      message = "\"$fileName\" — $detail",
      destinationType = destination,
      targetPdfId = pdfId,
      actionLabel = if (pdfId != null) "Open Result" else "Open Files",
      dedupKey = "export_${pdfId ?: fileName}",
      dedupWindowMs = TASK_DEDUP_WINDOW_MS,
      filePath = filePath,
      mimeType = mimeType,
    )
  }

  fun notifyBatchComplete(
    title: String,
    completedCount: Int,
    totalCount: Int,
    firstPdfId: Long? = null,
    firstFilePath: String? = null,
  ) {
    notifyAsync(
      category = NotificationCategory.CONVERSION,
      title = title,
      message = "Processed $completedCount of $totalCount document(s) successfully.",
      destinationType = NotificationDestinationType.FILES,
      targetPdfId = firstPdfId,
      actionLabel = "View Location",
      dedupKey = "batch_${title}_$completedCount",
      dedupWindowMs = TASK_DEDUP_WINDOW_MS,
      filePath = firstFilePath,
    )
  }

  fun notifyProcessingError(
    taskName: String,
    reason: String,
    dedupSuffix: String = taskName,
  ) {
    notifyAsync(
      category = NotificationCategory.ALERT,
      title = "Task Failed: $taskName",
      message = reason.ifBlank { "Unable to finish $taskName. Please verify the file and try again." },
      destinationType = NotificationDestinationType.NOTIFICATION_CENTER,
      actionLabel = "Details",
      dedupKey = "err_${dedupSuffix}_${reason.hashCode()}",
      dedupWindowMs = TASK_DEDUP_WINDOW_MS,
    )
  }

  fun notifyAppUpdateAvailable(
    versionCode: Int,
    isMandatory: Boolean,
    versionSummary: String? = null,
  ) {
    val cleanSummary = versionSummary?.trim()?.takeIf { it.isNotEmpty() }
    val body =
      if (cleanSummary != null) {
        "Build $versionCode is ready on Google Play: $cleanSummary"
      } else {
        "Build $versionCode is ready on Google Play. Tap to review changes and update."
      }
    notifyAsync(
      category = NotificationCategory.UPDATE,
      title = if (isMandatory) "Important Pocket PDF Update" else "Pocket PDF Update Available",
      message = body,
      destinationType = NotificationDestinationType.HOME_UPDATE,
      actionLabel = "Update",
      dedupKey = "update_avail_$versionCode",
      dedupWindowMs = UPDATE_DEDUP_WINDOW_MS,
    )
  }

  fun notifyAppUpdateDownloaded(versionCode: Int) {
    notifyAsync(
      category = NotificationCategory.UPDATE,
      title = "Update Ready to Install",
      message = "Pocket PDF v$versionCode finished downloading. Restart to apply the update.",
      destinationType = NotificationDestinationType.HOME_UPDATE,
      actionLabel = "Install",
      dedupKey = "update_downloaded_$versionCode",
      dedupWindowMs = UPDATE_DEDUP_WINDOW_MS,
    )
  }

  fun notifyRewardGranted(
    rewardTitle: String,
    transactionId: String,
    unlockAmount: Int,
    isCustomUnlock: Boolean,
  ) {
    val body =
      if (isCustomUnlock) "Unlocked \"$rewardTitle\" for your Pocket PDF studio."
      else "Added +$unlockAmount \"$rewardTitle\" credit(s) to your account."
    notifyAsync(
      category = NotificationCategory.REWARD,
      title = "Reward Credited",
      message = body,
      destinationType = NotificationDestinationType.REWARD_CENTER,
      actionLabel = "Rewards",
      dedupKey = "reward_tx_$transactionId",
      dedupWindowMs = REWARD_TX_DEDUP_WINDOW_MS,
    )
  }

  fun maybeNotifyGentleReminder(documentCount: Int) {
    if (documentCount <= 0) return
    notifyAsync(
      category = NotificationCategory.REMINDER,
      title = "Offline PDF Tools Ready",
      message = "You have $documentCount document(s) in Pocket PDF ready to sign, compress, or convert anytime offline.",
      destinationType = NotificationDestinationType.TOOLS,
      actionLabel = "Open Tools",
      dedupKey = "reminder_workspace",
      dedupWindowMs = NotificationPreferencesStore.REMINDER_MIN_COOLDOWN_MS,
    )
  }

  suspend fun markAsRead(notificationId: Long) {
    if (notificationId <= 0L) return
    notificationDao.markAsRead(notificationId)
    runCatching {
      val reqCode = (notificationId and 0x7FFFFFFFL).toInt().coerceAtLeast(1)
      NotificationManagerCompat.from(appContext).cancel(reqCode)
    }
  }

  suspend fun markAllAsRead() {
    notificationDao.markAllAsRead()
    runCatching { NotificationManagerCompat.from(appContext).cancelAll() }
  }

  suspend fun deleteNotification(notificationId: Long) {
    if (notificationId <= 0L) return
    notificationDao.deleteById(notificationId)
    runCatching {
      val reqCode = (notificationId and 0x7FFFFFFFL).toInt().coerceAtLeast(1)
      NotificationManagerCompat.from(appContext).cancel(reqCode)
    }
  }

  suspend fun clearAllNotifications() {
    notificationDao.clearAll()
    runCatching { NotificationManagerCompat.from(appContext).cancelAll() }
  }

  companion object {
    const val INDIGO_ACCENT_COLOR_INT = 0xFF4F46E5.toInt()
    const val DEFAULT_DEDUP_WINDOW_MS = 60_000L
    const val TASK_DEDUP_WINDOW_MS = 20_000L
    const val UPDATE_DEDUP_WINDOW_MS = 24L * 60L * 60L * 1000L
    const val REWARD_TX_DEDUP_WINDOW_MS = 365L * 24L * 60L * 60L * 1000L
  }
}
