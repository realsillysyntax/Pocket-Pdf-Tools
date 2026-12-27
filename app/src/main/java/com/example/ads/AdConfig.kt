package com.example.ads

import com.example.BuildConfig

sealed interface AdConfigValidation {
  data object Valid : AdConfigValidation

  data class Invalid(val reason: String) : AdConfigValidation
}

/**
 * Central AdMob configuration separating Stage 1 (Test Mode) from Stage 2 (Production Mode).
 *
 * Production IDs are never hardcoded here; they are injected at build time via gradle.properties
 * or environment variables only when POCKET_PDF_USE_PRODUCTION_ADS=true.
 */
object AdConfig {
  const val OFFICIAL_TEST_APP_ID = "ca-app-pub-3940256099942544~3347511713"
  const val OFFICIAL_TEST_REWARDED_AD_UNIT_ID = "ca-app-pub-3940256099942544/5224354917"
  const val TEST_PUBLISHER_PREFIX = "ca-app-pub-3940256099942544"

  private val appIdRegex = Regex("^ca-app-pub-\\d{16}~\\d{10}$")
  private val adUnitIdRegex = Regex("^ca-app-pub-\\d{16}/\\d{10}$")

  val isTestMode: Boolean
    get() = BuildConfig.IS_AD_TEST_MODE

  val admobAppId: String
    get() = BuildConfig.ADMOB_APP_ID

  val rewardedAdUnitId: String
    get() = BuildConfig.ADMOB_REWARDED_AD_UNIT_ID

  val isUsingTestAdUnit: Boolean
    get() = rewardedAdUnitId.startsWith(TEST_PUBLISHER_PREFIX)

  val ssvBaseUrl: String
    get() = BuildConfig.ADMOB_SSV_BASE_URL.trim().trimEnd('/')

  val isSsvConfigured: Boolean
    get() = isValidHttpsSsvUrl(ssvBaseUrl)

  /**
   * Server-side verification is optional for this release so legitimate client-side
   * `onUserEarnedReward` callbacks are never blocked by Cloudflare SSV availability.
   */
  val requireServerSideVerification: Boolean
    get() = false

  fun isValidHttpsSsvUrl(rawUrl: String): Boolean {
    val trimmed = rawUrl.trim()
    if (!trimmed.startsWith("https://", ignoreCase = true)) return false
    if (trimmed.any { it.isWhitespace() }) return false
    val uri = runCatching { java.net.URI(trimmed) }.getOrNull() ?: return false
    if (!uri.scheme.equals("https", ignoreCase = true)) return false
    if (!uri.userInfo.isNullOrBlank()) return false
    val host = uri.host?.trim()?.lowercase().orEmpty()
    if (host.isBlank() || !host.contains('.')) return false
    if (host == "localhost" || host.endsWith(".local")) return false
    return true
  }

  fun validateConfiguration(
    testMode: Boolean = isTestMode,
    appId: String = admobAppId,
    unitId: String = rewardedAdUnitId,
  ): AdConfigValidation {
    if (testMode) {
      if (appId != OFFICIAL_TEST_APP_ID || unitId != OFFICIAL_TEST_REWARDED_AD_UNIT_ID) {
        return AdConfigValidation.Invalid(
          "Test Mode must strictly use Google's official test AdMob App ID and Rewarded Ad Unit ID."
        )
      }
      return AdConfigValidation.Valid
    }

    // Production safety checks: prevent blank IDs, invalid formats, or test IDs in production
    if (appId.isBlank() || unitId.isBlank()) {
      return AdConfigValidation.Invalid(
        "Production AdMob App ID or Rewarded Ad Unit ID is missing."
      )
    }
    if (appId.startsWith(TEST_PUBLISHER_PREFIX) || unitId.startsWith(TEST_PUBLISHER_PREFIX)) {
      return AdConfigValidation.Invalid(
        "Safety check blocked test AdMob IDs from running in Production Mode."
      )
    }
    if (!appIdRegex.matches(appId)) {
      return AdConfigValidation.Invalid("Production AdMob App ID format is invalid.")
    }
    if (!adUnitIdRegex.matches(unitId)) {
      return AdConfigValidation.Invalid("Production Rewarded Ad Unit ID format is invalid.")
    }
    return AdConfigValidation.Valid
  }

  fun configuredTestDeviceIds(): List<String> {
    if (!isTestMode) return emptyList()
    return BuildConfig.ADMOB_TEST_DEVICE_IDS
      .split(',', ';', ' ')
      .map { it.trim() }
      .filter { it.isNotEmpty() }
      .distinct()
  }

  /**
   * Returns a safe masked representation for diagnostic logs (never prints full production IDs).
   */
  fun maskedId(id: String): String {
    if (id.isBlank()) return "<empty>"
    if (id.startsWith(TEST_PUBLISHER_PREFIX)) {
      val tail = id.takeLast(4)
      return "$TEST_PUBLISHER_PREFIX/...$tail(test)"
    }
    val separatorIdx = id.indexOfAny(charArrayOf('~', '/'))
    if (separatorIdx <= 0 || separatorIdx >= id.length - 1) {
      return "ca-app-pub-***${id.takeLast(4)}"
    }
    val separator = id[separatorIdx]
    val suffix = id.substring(separatorIdx + 1)
    return "ca-app-pub-************${separator}******${suffix.takeLast(4)}"
  }
}
