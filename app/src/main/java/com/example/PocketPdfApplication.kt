package com.example

import android.app.Application
import android.content.ComponentCallbacks2
import com.example.ads.ConsentManager
import com.example.ads.RewardedAdManager
import com.example.data.PocketPdfDatabase
import com.example.data.RewardGrantOutcome
import com.example.data.RewardRepository
import com.example.pdf.PdfEngine
import com.example.pdf.PdfRepository
import com.example.perf.PdfBoxInitializer
import com.example.perf.TempCacheCleanup
import com.example.ui.theme.ThemeFontPrefs

class PocketPdfApplication : Application() {
  val database: PocketPdfDatabase by lazy { PocketPdfDatabase.getInstance(this) }
  val rewardRepository: RewardRepository by lazy { RewardRepository(database.rewardDao()) }
  private val pdfEngineLazy = lazy { PdfEngine(this) }
  val pdfEngine: PdfEngine by pdfEngineLazy
  val pdfRepository: PdfRepository by lazy { PdfRepository(database.managedPdfDao(), pdfEngine) }
  val consentManager: ConsentManager by lazy { ConsentManager(this) }

  val rewardedAdManager: RewardedAdManager by lazy {
    RewardedAdManager.getInstance(this) { verifiedEvent ->
      if (verifiedEvent.isPostTaskAd) {
        return@getInstance true
      }
      val outcome = rewardRepository.recordVerifiedReward(verifiedEvent)
      val granted = outcome is RewardGrantOutcome.Granted
      if (granted) {
        verifiedEvent.customTargetId?.let { targetId ->
          ThemeFontPrefs.unlockTargetById(this@PocketPdfApplication, targetId)
        }
      }
      granted
    }
  }

  override fun onCreate() {
    super.onCreate()
    ThemeFontPrefs.syncFromContext(this)
    PdfBoxInitializer.prewarmAsync(this)
    TempCacheCleanup.cleanStaleTempFilesAsync(this)
  }

  @Suppress("DEPRECATION")
  override fun onTrimMemory(level: Int) {
    super.onTrimMemory(level)
    if (pdfEngineLazy.isInitialized()) {
      pdfEngine.trimMemory(level)
    }
  }

  override fun onLowMemory() {
    super.onLowMemory()
    if (pdfEngineLazy.isInitialized()) {
      @Suppress("DEPRECATION")
      pdfEngine.trimMemory(ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL)
    }
  }
}
