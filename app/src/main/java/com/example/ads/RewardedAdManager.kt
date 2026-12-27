package com.example.ads

import android.app.Activity
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
import android.os.Looper
import android.util.Log
import androidx.annotation.VisibleForTesting
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.google.ads.mediation.admob.AdMobAdapter
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.RequestConfiguration
import com.google.android.gms.ads.initialization.AdapterStatus
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.google.android.gms.ads.rewarded.ServerSideVerificationOptions
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

interface RewardedAdCallback {
  fun onAdLoaded() {}

  fun onAdCompleted(event: VerifiedRewardEvent)

  fun onAdDismissed(rewardGranted: Boolean)

  fun onAdFailed(errorMessage: String)
}

/**
 * Thread-safe singleton, lifecycle-aware manager for Google AdMob Rewarded Ads.
 *
 * Guarantees:
 * - Strictly online-only for showing/claiming ads: if offline, reward claiming is blocked
 *   while all on-device PDF services remain 100% functional.
 * - Supports both explicit Reward Center claims (Themes, Fonts, Batch allowances) and
 *   non-blocking post-task ads shown after PDF workflows complete when online.
 * - Single `MobileAds.initialize()` call guarded by [AtomicBoolean].
 * - Strict session nonce + [AtomicBoolean] guard preventing duplicate reward grants.
 */
class RewardedAdManager
private constructor(
  context: Context,
  private val onVerifiedRewardEarned: suspend (VerifiedRewardEvent) -> Boolean,
) : DefaultLifecycleObserver {
  private val appContext = context.applicationContext
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

  private val isSdkInitialized = AtomicBoolean(false)
  private val isSdkInitializing = AtomicBoolean(false)
  private val isAdLoading = AtomicBoolean(false)
  private val isPreparingSsvSession = AtomicBoolean(false)

  @Volatile private var ssvVerifier: RewardSsvVerifier = HttpRewardSsvVerifier()
  @Volatile private var ssvEnforcementOverrideForTesting: Boolean? = null

  private var rewardedAd: RewardedAd? = null
  private var adLoadedAtEpochMs: Long = 0L
  private var activeSession: AdPresentationSession? = null
  private var retryAttempt = 0
  private var consecutiveFailures = 0
  private var lastFailureEpochMs = 0L
  private var nextAllowedAutoLoadAtEpochMs = 0L
  private var rateLimitedUntilEpochMs = 0L
  private var retryJob: Job? = null
  private var nonPersonalizedOnly = false
  private var isForegrounded = false

  @Volatile private var loadRequestsInitiatedCount = 0

  private val _loadState = MutableStateFlow<AdLoadState>(AdLoadState.ConsentPending)
  val loadState: StateFlow<AdLoadState> = _loadState.asStateFlow()

  private val _displayState = MutableStateFlow<AdDisplayState>(AdDisplayState.Idle)
  val displayState: StateFlow<AdDisplayState> = _displayState.asStateFlow()

  private fun isSsvRequired(): Boolean =
    ssvEnforcementOverrideForTesting ?: AdConfig.requireServerSideVerification

  private class AdPresentationSession(
    val sessionId: String,
    val sessionNonce: String,
    val sessionToken: String? = null,
    val expectedSsvTargetId: String? = null,
    val rewardType: RewardType,
    val customTargetId: String? = null,
    val customTitle: String? = null,
    val customUnlockPhrase: String? = null,
    val isPostTaskAd: Boolean = false,
    val callback: RewardedAdCallback? = null,
    val rewardConsumed: AtomicBoolean = AtomicBoolean(false),
    val rewardGrantedSuccessfully: AtomicBoolean = AtomicBoolean(false),
  )

  private fun runOnMainThread(block: () -> Unit) {
    if (Looper.myLooper() == Looper.getMainLooper()) {
      block()
    } else {
      scope.launch { block() }
    }
  }

  private fun clearLoadedAdIfExpired() {
    if (rewardedAd != null && isAdExpired()) {
      Log.i(TAG, "Clearing expired cached RewardedAd object")
      rewardedAd = null
      adLoadedAtEpochMs = 0L
      if (_loadState.value is AdLoadState.Ready) {
        _loadState.value = AdLoadState.Idle
      }
    }
  }

  override fun onStart(owner: LifecycleOwner) {
    isForegrounded = true
    clearLoadedAdIfExpired()
    if (isSdkInitialized.get() && !isAdReady() && activeSession == null) {
      loadAd(forceRetry = false)
    }
  }

  override fun onStop(owner: LifecycleOwner) {
    isForegrounded = false
    retryJob?.cancel()
    retryJob = null
  }

  override fun onDestroy(owner: LifecycleOwner) {
    owner.lifecycle.removeObserver(this)
    retryJob?.cancel()
    retryJob = null
  }

  /** Returns true when a non-expired AdMob rewarded video ad is loaded and ready to display. */
  fun isAdReady(): Boolean {
    clearLoadedAdIfExpired()
    return rewardedAd != null && activeSession == null
  }

  fun onConsentError(reason: String) {
    runOnMainThread {
      if (!isSdkInitialized.get()) {
        val networkDown = !isNetworkAvailable()
        val msg =
          if (networkDown) {
            "Internet connection required for privacy check before loading ads."
          } else {
            "Privacy consent check could not finish ($reason). Tap Retry."
          }
        Log.w(TAG, "UMP consent blocked ad initialization (networkDown=$networkDown): $reason")
        _loadState.value = AdLoadState.FailedToLoad(message = msg, isNetworkUnavailable = networkDown)
      }
    }
  }

  fun onNetworkRestored() {
    runOnMainThread {
      if (isSdkInitialized.get() && !isAdReady() && activeSession == null) {
        val wasNetworkError = (_loadState.value as? AdLoadState.FailedToLoad)?.isNetworkUnavailable == true
        if (wasNetworkError) {
          nextAllowedAutoLoadAtEpochMs = 0L
          retryAttempt = 0
        }
        Log.i(TAG, "Network restored; checking rewarded ad preload (wasNetworkError=$wasNetworkError)")
        loadAd(forceRetry = false)
      }
    }
  }

  fun initializeAndLoadIfAllowed(
    canRequestAds: Boolean,
    useNonPersonalizedOnly: Boolean = false,
    manualRetry: Boolean = false,
  ) {
    runOnMainThread {
      nonPersonalizedOnly = useNonPersonalizedOnly
      val validation = AdConfig.validateConfiguration()
      if (validation is AdConfigValidation.Invalid) {
        Log.e(TAG, "Ad configuration invalid: ${validation.reason}")
        _loadState.value = AdLoadState.ConfigInvalid(validation.reason)
        return@runOnMainThread
      }
      if (!canRequestAds) {
        Log.i(TAG, "Deferring SDK initialization: privacy consent pending")
        _loadState.value = AdLoadState.ConsentPending
        return@runOnMainThread
      }

      if (isSdkInitialized.get()) {
        loadAd(forceRetry = manualRetry)
        return@runOnMainThread
      }

      if (isSdkInitializing.compareAndSet(false, true)) {
        _loadState.value = AdLoadState.Loading
        Log.i(
          TAG,
          "Initializing MobileAds SDK (testMode=${AdConfig.isTestMode}, appId=${AdConfig.maskedId(AdConfig.admobAppId)}, unit=${AdConfig.maskedId(AdConfig.rewardedAdUnitId)})",
        )
        if (AdConfig.isTestMode) {
          val testDevices =
            (listOf(AdRequest.DEVICE_ID_EMULATOR) + AdConfig.configuredTestDeviceIds()).distinct()
          MobileAds.setRequestConfiguration(
            RequestConfiguration.Builder().setTestDeviceIds(testDevices).build()
          )
        }
        MobileAds.initialize(appContext) { initStatus ->
          runOnMainThread {
            isSdkInitializing.set(false)
            isSdkInitialized.set(true)
            val adapterSummary =
              initStatus.adapterStatusMap.entries.joinToString("; ") { (adapterName, status) ->
                val shortName = adapterName.substringAfterLast('.')
                val stateLabel =
                  if (status.initializationState == AdapterStatus.State.READY) "READY" else "NOT_READY"
                "$shortName=$stateLabel"
              }
            Log.i(
              TAG,
              "MobileAds SDK initialized (testMode=${AdConfig.isTestMode}, adapters=[$adapterSummary])",
            )
            loadAd(forceRetry = false)
          }
        }
      }
    }
  }

  fun preloadRewardedAd(forceRetry: Boolean = false, callback: RewardedAdCallback? = null) {
    loadAd(forceRetry = forceRetry, callback = callback)
  }

  fun loadAd(forceRetry: Boolean = false, callback: RewardedAdCallback? = null) {
    runOnMainThread {
      val validation = AdConfig.validateConfiguration()
      if (validation is AdConfigValidation.Invalid) {
        Log.e(TAG, "Blocked ad request due to invalid AdConfig: ${validation.reason}")
        _loadState.value = AdLoadState.ConfigInvalid(validation.reason)
        callback?.onAdFailed(validation.reason)
        return@runOnMainThread
      }
      if (!isSdkInitialized.get()) {
        Log.i(TAG, "Skipped ad request: MobileAds SDK waiting on consent/initialization")
        _loadState.value = AdLoadState.ConsentPending
        callback?.onAdFailed("Privacy consent is pending before ads can load.")
        return@runOnMainThread
      }
      if (isAdReady()) {
        _loadState.value = AdLoadState.Ready
        callback?.onAdLoaded()
        return@runOnMainThread
      }
      if (!isNetworkAvailable()) {
        val offlineMsg =
          "Internet connection required to load and claim ads. PDF tools remain offline-ready."
        Log.w(TAG, "Skipped ad request: network unavailable")
        _loadState.value =
          AdLoadState.FailedToLoad(message = offlineMsg, isNetworkUnavailable = true)
        callback?.onAdFailed(offlineMsg)
        return@runOnMainThread
      }

      val now = System.currentTimeMillis()
      if (now < rateLimitedUntilEpochMs) {
        val remainingSec = ((rateLimitedUntilEpochMs - now + 999L) / 1000L).coerceAtLeast(1L)
        val cooldownMsg =
          "AdMob temporarily rate-limited requests for this unit. Please wait ${remainingSec}s and try again."
        Log.w(TAG, "Blocked ad request during AdMob rate-limit cooldown (${remainingSec}s remaining)")
        _loadState.value = AdLoadState.FailedToLoad(cooldownMsg, isNetworkUnavailable = false)
        callback?.onAdFailed(cooldownMsg)
        return@runOnMainThread
      }

      if (!forceRetry && now < nextAllowedAutoLoadAtEpochMs) {
        val remainingSec = ((nextAllowedAutoLoadAtEpochMs - now + 999L) / 1000L).coerceAtLeast(1L)
        Log.i(TAG, "Skipping automatic ad preload during retry backoff (${remainingSec}s remaining)")
        val existingMsg =
          when (val cur = _loadState.value) {
            is AdLoadState.Unavailable -> cur.reason
            is AdLoadState.FailedToLoad -> cur.message
            else -> "Ad temporarily unavailable; retry in ${remainingSec}s."
          }
        callback?.onAdFailed(existingMsg)
        return@runOnMainThread
      }

      if (forceRetry && lastFailureEpochMs > 0L && (now - lastFailureEpochMs) < MANUAL_RETRY_DEBOUNCE_MS) {
        Log.i(TAG, "Debounced rapid manual retry tap within ${MANUAL_RETRY_DEBOUNCE_MS}ms")
        return@runOnMainThread
      }

      if (!isAdLoading.compareAndSet(false, true)) {
        Log.i(TAG, "Ad load request already in flight; keeping single-flight request")
        return@runOnMainThread
      }

      retryJob?.cancel()
      retryJob = null
      _loadState.value = AdLoadState.Loading
      loadRequestsInitiatedCount++

      val requestBuilder = AdRequest.Builder()
      if (nonPersonalizedOnly) {
        val extras = Bundle().apply { putString("npa", "1") }
        requestBuilder.addNetworkExtrasBundle(AdMobAdapter::class.java, extras)
      }

      Log.i(
        TAG,
        "Ad request started (unit=${AdConfig.maskedId(AdConfig.rewardedAdUnitId)}, testMode=${AdConfig.isTestMode}, npa=$nonPersonalizedOnly, requestNo=$loadRequestsInitiatedCount)",
      )

      RewardedAd.load(
        appContext,
        AdConfig.rewardedAdUnitId,
        requestBuilder.build(),
        object : RewardedAdLoadCallback() {
          override fun onAdLoaded(ad: RewardedAd) {
            isAdLoading.set(false)
            retryAttempt = 0
            consecutiveFailures = 0
            lastFailureEpochMs = 0L
            nextAllowedAutoLoadAtEpochMs = 0L
            rateLimitedUntilEpochMs = 0L
            retryJob?.cancel()
            retryJob = null
            rewardedAd = ad
            adLoadedAtEpochMs = System.currentTimeMillis()
            _loadState.value = AdLoadState.Ready
            callback?.onAdLoaded()
            val adapterName =
              ad.responseInfo?.mediationAdapterClassName?.substringAfterLast('.') ?: "AdMob"
            Log.i(
              TAG,
              "RewardedAd loaded successfully (unit=${AdConfig.maskedId(AdConfig.rewardedAdUnitId)}, testMode=${AdConfig.isTestMode}, adapter=$adapterName)",
            )
          }

          override fun onAdFailedToLoad(loadError: LoadAdError) {
            handleLoadFailure(
              errorCode = loadError.code,
              errorDomain = loadError.domain,
              errorMessage = loadError.message,
              callback = callback,
            )
          }
        },
      )
    }
  }

  private fun handleLoadFailure(
    errorCode: Int,
    errorDomain: String,
    errorMessage: String,
    callback: RewardedAdCallback?,
  ) {
    isAdLoading.set(false)
    rewardedAd = null
    adLoadedAtEpochMs = 0L
    val now = System.currentTimeMillis()
    lastFailureEpochMs = now
    val networkDown = !isNetworkAvailable()

    val logMessage =
      "RewardedAd could not load (code=$errorCode, domain=$errorDomain, message=$errorMessage, unit=${AdConfig.maskedId(AdConfig.rewardedAdUnitId)}, testMode=${AdConfig.isTestMode}, networkDown=$networkDown)"
    if (errorCode == AdRequest.ERROR_CODE_NO_FILL || networkDown) {
      Log.w(TAG, logMessage)
    } else {
      Log.e(TAG, logMessage)
    }

    val isTooManyFailedRequests =
      errorCode == AdRequest.ERROR_CODE_INVALID_REQUEST &&
        errorMessage.contains("Too many recently failed requests", ignoreCase = true)
    val isNonRetryableError =
      errorCode == AdRequest.ERROR_CODE_INVALID_REQUEST ||
        errorCode == AdRequest.ERROR_CODE_APP_ID_MISSING ||
        errorCode == AdRequest.ERROR_CODE_INVALID_AD_STRING

    if (isTooManyFailedRequests) {
      rateLimitedUntilEpochMs = now + RATE_LIMIT_COOLDOWN_MS
      nextAllowedAutoLoadAtEpochMs = now + RATE_LIMIT_COOLDOWN_MS
    } else if (isNonRetryableError) {
      nextAllowedAutoLoadAtEpochMs = now + NON_RETRYABLE_COOLDOWN_MS
    } else {
      consecutiveFailures++
      val backoffShift = (consecutiveFailures - 1).coerceIn(0, 3)
      val cooldownMs = (INITIAL_RETRY_DELAY_MS shl backoffShift).coerceAtMost(MAX_RETRY_BACKOFF_MS)
      nextAllowedAutoLoadAtEpochMs = now + cooldownMs
    }

    val friendlyMsg =
      when {
        networkDown -> "Network unavailable. Connect to the internet to claim rewards."
        isTooManyFailedRequests ->
          "Ad request paused after repeated failures (code $errorCode: $errorMessage). Wait 60s or ensure a Standard Rewarded ad unit ID is configured."
        isNonRetryableError ->
          "Ad request rejected (code $errorCode: $errorMessage)."
        errorCode == AdRequest.ERROR_CODE_NO_FILL ->
          "No ad inventory is available right now (code $errorCode: $errorMessage)."
        errorCode == AdRequest.ERROR_CODE_NETWORK_ERROR ->
          "Network error while fetching advertisement (code $errorCode: $errorMessage)."
        else ->
          "Ad could not be loaded (code $errorCode: $errorMessage)."
      }

    _loadState.value =
      if (errorCode == AdRequest.ERROR_CODE_NO_FILL && !networkDown) {
        AdLoadState.Unavailable(friendlyMsg)
      } else {
        AdLoadState.FailedToLoad(friendlyMsg, isNetworkUnavailable = networkDown)
      }
    callback?.onAdFailed(friendlyMsg)

    val shouldAutoRetry =
      !isNonRetryableError &&
        !networkDown &&
        errorCode != AdRequest.ERROR_CODE_NO_FILL
    if (shouldAutoRetry) {
      scheduleBoundedRetry()
    } else {
      retryJob?.cancel()
      retryJob = null
    }
  }

  private fun scheduleBoundedRetry() {
    if (retryAttempt >= MAX_AUTO_RETRIES || !isForegrounded) return
    retryJob?.cancel()
    val delayMs = (INITIAL_RETRY_DELAY_MS shl retryAttempt.coerceAtMost(2)).coerceAtMost(MAX_RETRY_BACKOFF_MS)
    retryAttempt++
    retryJob =
      scope.launch {
        delay(delayMs)
        if (isForegrounded && !isAdReady() && isSdkInitialized.get() && isNetworkAvailable()) {
          loadAd(forceRetry = false)
        }
      }
  }

  /**
   * Displays a preloaded AdMob ad when the user chooses to unlock a batch reward, theme, or font.
   * Strictly requires active internet connectivity; offline claim attempts are rejected.
   */
  fun showRewardedAd(
    activity: Activity,
    rewardType: RewardType,
    callback: RewardedAdCallback? = null,
  ) {
    showAdInternal(
      activity = activity,
      rewardType = rewardType,
      customTargetId = null,
      customTitle = null,
      customUnlockPhrase = null,
      isPostTaskAd = false,
      callback = callback,
    )
  }

  fun showUnlockAd(
    activity: Activity,
    target: RewardUnlockTarget,
    callback: RewardedAdCallback? = null,
  ) {
    when (target) {
      is RewardUnlockTarget.WalletCredits ->
        showAdInternal(
          activity = activity,
          rewardType = RewardType.UNIFIED_CREDITS,
          customTargetId = null,
          customTitle = target.title,
          customUnlockPhrase = target.rewardPromptPhrase,
          isPostTaskAd = false,
          callback = callback,
        )
      is RewardUnlockTarget.Batch -> showRewardedAd(activity, target.rewardType, callback)
      is RewardUnlockTarget.Theme ->
        showAdInternal(
          activity = activity,
          rewardType = RewardType.UNIFIED_CREDITS,
          customTargetId = target.targetId,
          customTitle = target.title,
          customUnlockPhrase = target.rewardPromptPhrase,
          isPostTaskAd = false,
          callback = callback,
        )
    }
  }

  /**
   * Non-blocking post-task ad shown after a PDF operation finishes when online & an ad is ready.
   * Silently returns false if offline, busy, or ad is still preloading.
   */
  fun showPostTaskAdIfOnline(activity: Activity): Boolean {
    if (!isNetworkAvailable() || !isAdReady() || activeSession != null || activity.isFinishing) {
      return false
    }
    showAdInternal(
      activity = activity,
      rewardType = RewardType.BATCH_DOCUMENT,
      customTargetId = "POST_TASK_BONUS",
      customTitle = "Task Completion Bonus",
      customUnlockPhrase = "Post-Task Completion Ad",
      isPostTaskAd = true,
      callback = null,
    )
    return true
  }

  private fun showAdInternal(
    activity: Activity,
    rewardType: RewardType,
    customTargetId: String?,
    customTitle: String?,
    customUnlockPhrase: String?,
    isPostTaskAd: Boolean,
    callback: RewardedAdCallback?,
  ) {
    val validation = AdConfig.validateConfiguration()
    if (validation is AdConfigValidation.Invalid) {
      if (!isPostTaskAd) {
        _displayState.value = AdDisplayState.FailedToShow(rewardType, validation.reason)
      }
      callback?.onAdFailed(validation.reason)
      return
    }
    if (!isNetworkAvailable()) {
      val offlineMsg =
        "Internet connection required to watch ads and claim rewards. Offline claiming is disabled."
      if (!isPostTaskAd) {
        _displayState.value = AdDisplayState.FailedToShow(rewardType, offlineMsg)
      }
      callback?.onAdFailed(offlineMsg)
      return
    }
    if (activeSession != null) {
      callback?.onAdFailed("An advertisement is already in progress.")
      return
    }
    if (!isAdReady()) {
      val notReadyMsg =
        when (val cur = _loadState.value) {
          is AdLoadState.Unavailable -> cur.reason
          is AdLoadState.FailedToLoad -> cur.message
          is AdLoadState.ConfigInvalid -> cur.reason
          is AdLoadState.ConsentPending -> "Privacy consent is pending before ads can load."
          else -> "Advertisement is still loading. Please try again in a moment."
        }
      if (!isPostTaskAd) {
        _displayState.value = AdDisplayState.FailedToShow(rewardType, notReadyMsg)
      }
      callback?.onAdFailed(notReadyMsg)
      if (!isPostTaskAd) {
        loadAd(forceRetry = false)
      }
      return
    }
    val ad = rewardedAd ?: return
    val ssvTag = (customTargetId ?: rewardType.id).trim().uppercase()

    if (isSsvRequired() && !isPostTaskAd) {
      if (!isPreparingSsvSession.compareAndSet(false, true)) {
        callback?.onAdFailed("Preparing reward verification session. Please wait.")
        return
      }
      scope.launch {
        try {
          val prepResult =
            withContext(Dispatchers.IO) {
              ssvVerifier.prepareRewardSession(AdConfig.rewardedAdUnitId, ssvTag)
            }
          when (prepResult) {
            is RewardSsvSessionResult.Prepared -> {
              if (activity.isFinishing || activity.isDestroyed) {
                callback?.onAdFailed("Screen closed before advertisement could start.")
                return@launch
              }
              val currentAd = rewardedAd
              if (currentAd == null || activeSession != null || !isNetworkAvailable()) {
                val msg = "Advertisement is no longer ready. Please try again."
                _displayState.value = AdDisplayState.FailedToShow(rewardType, msg)
                callback?.onAdFailed(msg)
                return@launch
              }
              val session =
                AdPresentationSession(
                  sessionId = prepResult.sessionId,
                  sessionNonce = prepResult.sessionNonce,
                  sessionToken = prepResult.sessionToken,
                  expectedSsvTargetId = ssvTag,
                  rewardType = rewardType,
                  customTargetId = customTargetId,
                  customTitle = customTitle,
                  customUnlockPhrase = customUnlockPhrase,
                  isPostTaskAd = false,
                  callback = callback,
                )
              launchAdPresentation(
                activity = activity,
                ad = currentAd,
                session = session,
                ssvCustomData = prepResult.customData,
              )
            }
            is RewardSsvSessionResult.Unconfigured -> {
              _displayState.value = AdDisplayState.FailedToShow(rewardType, prepResult.reason)
              callback?.onAdFailed(prepResult.reason)
            }
            is RewardSsvSessionResult.Rejected -> {
              _displayState.value = AdDisplayState.FailedToShow(rewardType, prepResult.reason)
              callback?.onAdFailed(prepResult.reason)
            }
            is RewardSsvSessionResult.NetworkError -> {
              _displayState.value = AdDisplayState.FailedToShow(rewardType, prepResult.reason)
              callback?.onAdFailed(prepResult.reason)
            }
          }
        } finally {
          isPreparingSsvSession.set(false)
        }
      }
      return
    }

    val nonce = UUID.randomUUID().toString()
    val session =
      AdPresentationSession(
        sessionId = UUID.randomUUID().toString(),
        sessionNonce = nonce,
        sessionToken = null,
        expectedSsvTargetId = ssvTag,
        rewardType = rewardType,
        customTargetId = customTargetId,
        customTitle = customTitle,
        customUnlockPhrase = customUnlockPhrase,
        isPostTaskAd = isPostTaskAd,
        callback = callback,
      )
    launchAdPresentation(
      activity = activity,
      ad = ad,
      session = session,
      ssvCustomData = "pocketpdf:$ssvTag:$nonce",
    )
  }

  private fun launchAdPresentation(
    activity: Activity,
    ad: RewardedAd,
    session: AdPresentationSession,
    ssvCustomData: String,
  ) {
    activeSession = session
    val ssvOptions =
      ServerSideVerificationOptions.Builder()
        .setCustomData(ssvCustomData)
        .build()
    ad.setServerSideVerificationOptions(ssvOptions)

    ad.fullScreenContentCallback =
      object : FullScreenContentCallback() {
        override fun onAdShowedFullScreenContent() {
          rewardedAd = null
          adLoadedAtEpochMs = 0L
          _loadState.value = AdLoadState.Idle
          Log.i(
            TAG,
            "RewardedAd displayed full screen (sessionId=${session.sessionId}, target=${session.customTargetId ?: session.rewardType.id})",
          )
          if (!session.isPostTaskAd) {
            _displayState.value = AdDisplayState.Showing(session.sessionId, session.rewardType)
          }
        }

        override fun onAdFailedToShowFullScreenContent(adError: AdError) {
          rewardedAd = null
          adLoadedAtEpochMs = 0L
          activeSession = null
          Log.e(
            TAG,
            "RewardedAd failed to display (code=${adError.code}, domain=${adError.domain}, message=${adError.message}, sessionId=${session.sessionId})",
          )
          val msg = "Could not display the advertisement (code ${adError.code}: ${adError.message})."
          if (!session.isPostTaskAd) {
            _displayState.value = AdDisplayState.FailedToShow(session.rewardType, msg)
          }
          session.callback?.onAdFailed(msg)
          loadAd(forceRetry = true)
        }

        override fun onAdDismissedFullScreenContent() {
          val finishedSession = activeSession
          activeSession = null
          val consumed = finishedSession?.rewardConsumed?.get() == true
          val granted = finishedSession?.rewardGrantedSuccessfully?.get() == true
          Log.i(
            TAG,
            "RewardedAd dismissed (sessionId=${finishedSession?.sessionId ?: session.sessionId}, rewardConsumed=$consumed, rewardGranted=$granted)",
          )
          if (finishedSession != null && !finishedSession.isPostTaskAd && !consumed) {
            _displayState.value = AdDisplayState.DismissedWithoutReward(session.rewardType)
          }
          finishedSession?.callback?.onAdDismissed(rewardGranted = granted)
          loadAd(forceRetry = false)
        }
      }

    ad.show(activity) { rewardItem ->
      processVerifiedSdkReward(
        session = session,
        sdkRewardType = rewardItem.type,
        sdkRewardAmount = rewardItem.amount,
      )
    }
  }

  private fun processVerifiedSdkReward(
    session: AdPresentationSession,
    sdkRewardType: String,
    sdkRewardAmount: Int,
  ) {
    Log.i(
      TAG,
      "onUserEarnedReward callback received (sessionId=${session.sessionId}, sdkType=$sdkRewardType, sdkAmount=$sdkRewardAmount)",
    )
    if (sdkRewardAmount <= 0) {
      Log.w(TAG, "Ignored invalid zero/negative SDK reward amount: $sdkRewardAmount")
      return
    }
    if (!isNetworkAvailable()) {
      Log.w(TAG, "Blocked reward claim because device went offline before verification.")
      if (!session.isPostTaskAd) {
        _displayState.value =
          AdDisplayState.FailedToShow(
            session.rewardType,
            "Connection lost before reward verification. Online connection is required to claim rewards.",
          )
      }
      return
    }
    val currentSession = activeSession
    if (currentSession == null || currentSession.sessionId != session.sessionId) {
      Log.w(TAG, "Ignored reward callback for inactive/mismatched session.")
      return
    }
    if (!currentSession.rewardConsumed.compareAndSet(false, true)) {
      Log.w(TAG, "Duplicate reward callback blocked for session ${session.sessionId}.")
      return
    }

    val baseEvent =
      VerifiedRewardEvent(
        sessionId = session.sessionId,
        sessionNonce = session.sessionNonce,
        rewardType = session.rewardType,
        adUnitId = AdConfig.rewardedAdUnitId,
        isTestMode = AdConfig.isTestMode,
        sdkRewardType = sdkRewardType,
        sdkRewardAmount = sdkRewardAmount,
        grantedAtEpochMs = System.currentTimeMillis(),
        customTargetId = currentSession.customTargetId,
        customTitle = currentSession.customTitle,
        customUnlockPhrase = currentSession.customUnlockPhrase,
        isPostTaskAd = currentSession.isPostTaskAd,
      )

    scope.launch {
      if (currentSession.isPostTaskAd) {
        // Keep post-task ads non-blocking without extra modal interruption
        onVerifiedRewardEarned(baseEvent)
        return@launch
      }

      val finalEvent =
        if (isSsvRequired()) {
          val token = currentSession.sessionToken
          if (token.isNullOrBlank()) {
            val errMsg = "Missing server verification token for reward session."
            Log.e(TAG, "Blocked reward grant: $errMsg (sessionId=${session.sessionId})")
            _displayState.value = AdDisplayState.FailedToShow(session.rewardType, errMsg)
            currentSession.callback?.onAdFailed(errMsg)
            return@launch
          }
          val claimResult =
            withContext(Dispatchers.IO) {
              ssvVerifier.claimVerifiedReward(currentSession.sessionId, token)
            }
          when (claimResult) {
            is RewardSsvClaimResult.Verified -> {
              val expectedTarget = currentSession.expectedSsvTargetId
              if (
                claimResult.transactionId.isBlank() ||
                  (expectedTarget != null && !claimResult.targetId.equals(expectedTarget, ignoreCase = true))
              ) {
                val errMsg = "Server verification reward target mismatch."
                Log.e(TAG, "$errMsg (sessionId=${session.sessionId})")
                _displayState.value = AdDisplayState.FailedToShow(session.rewardType, errMsg)
                currentSession.callback?.onAdFailed(errMsg)
                return@launch
              }
              baseEvent.copy(
                ssvVerified = true,
                ssvTransactionId = claimResult.transactionId,
              )
            }
            is RewardSsvClaimResult.Pending -> {
              Log.w(TAG, "Reward SSV verification still pending (sessionId=${session.sessionId})")
              _displayState.value = AdDisplayState.FailedToShow(session.rewardType, claimResult.reason)
              currentSession.callback?.onAdFailed(claimResult.reason)
              return@launch
            }
            is RewardSsvClaimResult.Rejected -> {
              Log.w(TAG, "Reward SSV claim rejected (sessionId=${session.sessionId}): ${claimResult.reason}")
              _displayState.value = AdDisplayState.FailedToShow(session.rewardType, claimResult.reason)
              currentSession.callback?.onAdFailed(claimResult.reason)
              return@launch
            }
            is RewardSsvClaimResult.Unconfigured -> {
              Log.e(TAG, "Reward SSV verification unconfigured (sessionId=${session.sessionId})")
              _displayState.value = AdDisplayState.FailedToShow(session.rewardType, claimResult.reason)
              currentSession.callback?.onAdFailed(claimResult.reason)
              return@launch
            }
            is RewardSsvClaimResult.NetworkError -> {
              Log.w(TAG, "Reward SSV verification network error (sessionId=${session.sessionId})")
              _displayState.value = AdDisplayState.FailedToShow(session.rewardType, claimResult.reason)
              currentSession.callback?.onAdFailed(claimResult.reason)
              return@launch
            }
          }
        } else {
          baseEvent
        }

      val granted = onVerifiedRewardEarned(finalEvent)
      if (granted) {
        currentSession.rewardGrantedSuccessfully.set(true)
        val unlockedLabel =
          currentSession.customUnlockPhrase ?: session.rewardType.rewardPromptPhrase
        val txId = finalEvent.ssvTransactionId ?: session.sessionId
        Log.i(
          TAG,
          "Verified reward granted cleanly (sessionId=${session.sessionId}, ssv=${finalEvent.ssvVerified})",
        )
        _displayState.value =
          AdDisplayState.RewardGranted(
            sessionId = session.sessionId,
            rewardType = session.rewardType,
            transactionId = txId,
            message = "Unlocked $unlockedLabel!",
          )
        currentSession.callback?.onAdCompleted(finalEvent)
      } else {
        Log.w(TAG, "Duplicate or invalid reward transaction prevented (sessionId=${session.sessionId})")
        val dupMsg = "Duplicate or invalid reward transaction was prevented."
        _displayState.value = AdDisplayState.FailedToShow(session.rewardType, dupMsg)
        currentSession.callback?.onAdFailed(dupMsg)
      }
    }
  }

  fun clearDisplayState() {
    if (_displayState.value !is AdDisplayState.Showing) {
      _displayState.value = AdDisplayState.Idle
    }
  }

  @VisibleForTesting
  internal fun setSsvVerifierForTesting(verifier: RewardSsvVerifier) {
    ssvVerifier = verifier
  }

  @VisibleForTesting
  internal fun setSsvEnforcementOverrideForTesting(enabled: Boolean?) {
    ssvEnforcementOverrideForTesting = enabled
  }

  @VisibleForTesting
  internal fun startTestSessionForVerification(
    sessionId: String = UUID.randomUUID().toString(),
    sessionNonce: String = UUID.randomUUID().toString(),
    rewardType: RewardType = RewardType.UNIFIED_CREDITS,
    callback: RewardedAdCallback? = null,
    sessionToken: String? = null,
    expectedSsvTargetId: String? = rewardType.id,
  ): String {
    val session =
      AdPresentationSession(
        sessionId = sessionId,
        sessionNonce = sessionNonce,
        sessionToken = sessionToken,
        expectedSsvTargetId = expectedSsvTargetId,
        rewardType = rewardType,
        callback = callback,
      )
    activeSession = session
    _displayState.value = AdDisplayState.Showing(sessionId, rewardType)
    return sessionId
  }

  @VisibleForTesting
  internal fun dispatchSdkRewardForTesting(
    sdkRewardType: String = "credits",
    sdkRewardAmount: Int = 1,
    sessionIdOverride: String? = null,
  ) {
    val targetSession =
      activeSession?.let {
        if (sessionIdOverride == null || it.sessionId == sessionIdOverride) {
          it
        } else {
          AdPresentationSession(
            sessionId = sessionIdOverride,
            sessionNonce = "mismatch-nonce",
            rewardType = it.rewardType,
          )
        }
      }
        ?: AdPresentationSession(
          sessionId = sessionIdOverride ?: "orphan-session",
          sessionNonce = "orphan-nonce",
          rewardType = RewardType.UNIFIED_CREDITS,
        )
    processVerifiedSdkReward(
      session = targetSession,
      sdkRewardType = sdkRewardType,
      sdkRewardAmount = sdkRewardAmount,
    )
  }

  @VisibleForTesting
  internal fun dismissSessionForTesting() {
    val finishedSession = activeSession
    activeSession = null
    val granted = finishedSession?.rewardConsumed?.get() == true
    if (finishedSession != null && !finishedSession.isPostTaskAd && !granted) {
      _displayState.value = AdDisplayState.DismissedWithoutReward(finishedSession.rewardType)
    }
    finishedSession?.callback?.onAdDismissed(rewardGranted = granted)
  }

  @VisibleForTesting
  internal fun setSdkInitializedForTesting(initialized: Boolean) {
    isSdkInitialized.set(initialized)
  }

  @VisibleForTesting
  internal fun simulateLoadFailureForTesting(
    errorCode: Int,
    errorMessage: String,
    errorDomain: String = "com.google.android.gms.ads",
  ) {
    handleLoadFailure(
      errorCode = errorCode,
      errorDomain = errorDomain,
      errorMessage = errorMessage,
      callback = null,
    )
  }

  @VisibleForTesting
  internal fun getLoadRequestCountForTesting(): Int = loadRequestsInitiatedCount

  private var networkOverrideForTesting: Boolean? = null

  @VisibleForTesting
  internal fun setNetworkOverrideForTesting(online: Boolean?) {
    networkOverrideForTesting = online
  }

  private fun isAdExpired(): Boolean =
    adLoadedAtEpochMs > 0L && (System.currentTimeMillis() - adLoadedAtEpochMs) >= AD_EXPIRATION_MS

  fun isNetworkAvailable(): Boolean {
    networkOverrideForTesting?.let { return it }
    val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
      ?: return false
    val network = cm.activeNetwork ?: return false
    val caps = cm.getNetworkCapabilities(network) ?: return false
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
  }

  companion object {
    private const val TAG = "RewardedAdManager"
    private const val MAX_AUTO_RETRIES = 2
    private const val INITIAL_RETRY_DELAY_MS = 15_000L
    private const val MAX_RETRY_BACKOFF_MS = 120_000L
    private const val NON_RETRYABLE_COOLDOWN_MS = 60_000L
    private const val RATE_LIMIT_COOLDOWN_MS = 60_000L
    private const val MANUAL_RETRY_DEBOUNCE_MS = 3_000L
    private const val AD_EXPIRATION_MS = 55 * 60 * 1000L

    @Volatile private var instance: RewardedAdManager? = null

    fun getInstance(
      context: Context,
      onVerifiedRewardEarned: suspend (VerifiedRewardEvent) -> Boolean = { true },
    ): RewardedAdManager {
      return instance
        ?: synchronized(this) {
          instance
            ?: RewardedAdManager(context.applicationContext, onVerifiedRewardEarned).also {
              instance = it
            }
        }
    }

    @VisibleForTesting
    internal fun resetForTesting() {
      synchronized(this) { instance = null }
    }
  }
}
