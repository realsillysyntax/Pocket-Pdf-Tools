package com.example

import android.app.Application
import android.content.ComponentCallbacks2
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.example.ads.ConsentManager
import com.example.ads.RewardedAdManager
import com.example.data.PocketPdfDatabase
import com.example.data.RewardGrantOutcome
import com.example.data.RewardRepository
import com.example.notifications.FcmTopicManager
import com.example.notifications.NotificationPreferencesStore
import com.example.notifications.SmartNotificationManager
import com.example.pdf.PdfEngine
import com.example.pdf.PdfRepository
import com.example.perf.DevicePerformanceTier
import com.example.perf.PdfBoxInitializer
import com.example.perf.PerformanceTier
import com.example.perf.TempCacheCleanup
import com.example.permissions.PermissionsManager
import com.example.storage.StorageAccessManager
import com.example.support.AndroidCustomTabSupportKoriLauncher
import com.example.support.SupportKoriLauncher
import com.example.ui.theme.ThemeFontPrefs
import java.io.File

class PocketPdfApplication : Application(), ImageLoaderFactory {
  val database: PocketPdfDatabase by lazy { PocketPdfDatabase.getInstance(this) }
  val rewardRepository: RewardRepository by lazy { RewardRepository(database.rewardDao()) }
  val notificationPreferences: NotificationPreferencesStore by lazy {
    NotificationPreferencesStore(this)
  }
  val notificationManager: SmartNotificationManager by lazy {
    SmartNotificationManager(
      context = this,
      notificationDao = database.appNotificationDao(),
      preferencesStore = notificationPreferences,
    )
  }
  val fcmTopicManager: FcmTopicManager by lazy {
    FcmTopicManager(
      context = this,
      preferencesStore = notificationPreferences,
    )
  }
  private val pdfEngineLazy = lazy { PdfEngine(this) }
  val pdfEngine: PdfEngine by pdfEngineLazy
  val imageProjectStore: com.example.pdf.ImageToPdfProjectStore by lazy {
    com.example.pdf.ImageToPdfProjectStore(this)
  }
  val pdfRepository: PdfRepository by lazy {
    PdfRepository(database.managedPdfDao(), pdfEngine, imageProjectStore)
  }
  val consentManager: ConsentManager by lazy { ConsentManager(this) }
  val storageAccessManager: StorageAccessManager by lazy { StorageAccessManager(this) }
  val permissionsManager: PermissionsManager by lazy {
    PermissionsManager(
      context = this,
      storageAccessManager = storageAccessManager,
      notificationManager = notificationManager,
    )
  }
  val supportKoriLauncher: SupportKoriLauncher by lazy {
    AndroidCustomTabSupportKoriLauncher()
  }
  val engagementFrequencyStore: com.example.engagement.EngagementFrequencyStore by lazy {
    com.example.engagement.EngagementFrequencyStore(this)
  }
  val cloudBackupCoordinator: com.example.backup.CloudBackupCoordinator by lazy {
    com.example.backup.CloudBackupCoordinator(
      context = this,
      managedPdfDao = database.managedPdfDao(),
    )
  }

  val rewardedAdManager: RewardedAdManager by lazy {
    RewardedAdManager.getInstance(this) { verifiedEvent ->
      if (verifiedEvent.isPostTaskAd) {
        return@getInstance true
      }
      val legacyCredits =
        com.example.ads.DailyAllowanceManager(this@PocketPdfApplication)
          .readAndClearLegacySavedCredits()
      rewardRepository.ensureUnifiedWalletInitialized(legacySharedPrefsCredits = legacyCredits)
      val outcome = rewardRepository.recordVerifiedReward(verifiedEvent)
      val granted = outcome is RewardGrantOutcome.Granted
      if (granted) {
        val targetId = verifiedEvent.customTargetId
        val isThemeUnlock = targetId?.startsWith("THEME_") == true
        if (isThemeUnlock && targetId != null) {
          ThemeFontPrefs.unlockTargetById(this@PocketPdfApplication, targetId)
        }
        notificationManager.notifyRewardGranted(
          rewardTitle = verifiedEvent.customTitle ?: verifiedEvent.rewardType.title,
          transactionId = verifiedEvent.sessionId,
          unlockAmount = verifiedEvent.rewardType.unlockAmount,
          isCustomUnlock = isThemeUnlock,
        )
      }
      granted
    }
  }

  private val coilImageLoaderLazy = lazy {
    val tier = DevicePerformanceTier.profile(this).tier
    val memoryPercent =
      when (tier) {
        PerformanceTier.LOW -> 0.10
        PerformanceTier.STANDARD -> 0.14
        PerformanceTier.HIGH -> 0.18
      }
    val diskCacheBytes =
      when (tier) {
        PerformanceTier.LOW -> 8L * 1024L * 1024L
        PerformanceTier.STANDARD -> 12L * 1024L * 1024L
        PerformanceTier.HIGH -> 16L * 1024L * 1024L
      }
    ImageLoader.Builder(this)
      .memoryCache {
        MemoryCache.Builder(this)
          .maxSizePercent(memoryPercent)
          .build()
      }
      .diskCache {
        DiskCache.Builder()
          .directory(File(cacheDir, "coil_image_cache"))
          .maxSizeBytes(diskCacheBytes)
          .build()
      }
      .allowRgb565(true)
      .crossfade(true)
      .build()
  }

  override fun newImageLoader(): ImageLoader = coilImageLoaderLazy.value

  override fun onCreate() {
    super.onCreate()
    ThemeFontPrefs.syncFromContext(this)
    notificationManager.createNotificationChannels()
    fcmTopicManager.syncSubscription()
    PdfBoxInitializer.prewarmAsync(this)
    TempCacheCleanup.cleanStaleTempFilesAsync(this)
  }

  @Suppress("DEPRECATION")
  override fun onTrimMemory(level: Int) {
    super.onTrimMemory(level)
    if (pdfEngineLazy.isInitialized()) {
      pdfEngine.trimMemory(level)
    }
    if (coilImageLoaderLazy.isInitialized()) {
      coilImageLoaderLazy.value.memoryCache?.trimMemory(level)
    }
  }

  override fun onLowMemory() {
    super.onLowMemory()
    if (pdfEngineLazy.isInitialized()) {
      @Suppress("DEPRECATION")
      pdfEngine.trimMemory(ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL)
    }
    if (coilImageLoaderLazy.isInitialized()) {
      coilImageLoaderLazy.value.memoryCache?.clear()
    }
  }
}
