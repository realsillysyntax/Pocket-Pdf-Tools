package com.example.perf

import android.app.ActivityManager
import android.content.Context
import android.graphics.Bitmap
import android.os.Build

enum class PerformanceTier {
  LOW,
  STANDARD,
  HIGH,
}

data class DevicePerformanceProfile(
  val tier: PerformanceTier,
  val memoryClassMb: Int,
  val isLowRamDevice: Boolean,
  val pdfPageCacheKb: Int,
  val pdfThumbCacheKb: Int,
  val maxOcrImageDimPx: Int,
  val maxScanImageDimPx: Int,
  val maxWallpaperDimPx: Int,
  val thumbnailBitmapConfig: Bitmap.Config,
  val prefetchAdjacentPages: Boolean,
)

/**
 * Classifies the host device at runtime using Android ActivityManager RAM signals so caches,
 * image decode bounds, and background prefetch adapt cleanly across low-end, mid-range, and
 * flagship phones without degrading document readability.
 */
object DevicePerformanceTier {

  @Volatile private var cachedProfile: DevicePerformanceProfile? = null

  fun profile(context: Context): DevicePerformanceProfile {
    cachedProfile?.let { return it }
    return synchronized(this) {
      cachedProfile ?: computeProfile(context.applicationContext).also { cachedProfile = it }
    }
  }

  internal fun computeProfile(context: Context): DevicePerformanceProfile {
    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    val isLowRam = am?.isLowRamDevice ?: false
    val memClassMb = (am?.memoryClass ?: 256).coerceAtLeast(64)
    val processors = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)

    val tier =
      when {
        isLowRam || memClassMb <= 128 -> PerformanceTier.LOW
        memClassMb >= 384 && processors >= 6 -> PerformanceTier.HIGH
        else -> PerformanceTier.STANDARD
      }

    return when (tier) {
      PerformanceTier.LOW ->
        DevicePerformanceProfile(
          tier = tier,
          memoryClassMb = memClassMb,
          isLowRamDevice = isLowRam,
          pdfPageCacheKb = 6 * 1024,
          pdfThumbCacheKb = 2 * 1024,
          maxOcrImageDimPx = 1280,
          maxScanImageDimPx = 1280,
          maxWallpaperDimPx = 960,
          thumbnailBitmapConfig = Bitmap.Config.RGB_565,
          prefetchAdjacentPages = false,
        )
      PerformanceTier.STANDARD ->
        DevicePerformanceProfile(
          tier = tier,
          memoryClassMb = memClassMb,
          isLowRamDevice = isLowRam,
          pdfPageCacheKb = 12 * 1024,
          pdfThumbCacheKb = 4 * 1024,
          maxOcrImageDimPx = 1600,
          maxScanImageDimPx = 1600,
          maxWallpaperDimPx = 1280,
          thumbnailBitmapConfig = Bitmap.Config.RGB_565,
          prefetchAdjacentPages = true,
        )
      PerformanceTier.HIGH ->
        DevicePerformanceProfile(
          tier = tier,
          memoryClassMb = memClassMb,
          isLowRamDevice = isLowRam,
          pdfPageCacheKb = 20 * 1024,
          pdfThumbCacheKb = 6 * 1024,
          maxOcrImageDimPx = 1800,
          maxScanImageDimPx = 1800,
          maxWallpaperDimPx = 1600,
          thumbnailBitmapConfig =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) Bitmap.Config.ARGB_8888
            else Bitmap.Config.RGB_565,
          prefetchAdjacentPages = true,
        )
    }
  }
}
