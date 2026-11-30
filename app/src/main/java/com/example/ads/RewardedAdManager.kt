package com.example.ads

import android.app.Activity
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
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

  private var rewardedAd: RewardedAd? = null
  private var adLoadedAtEpochMs: Long = 0L
  private var activeSession: AdPresentationSession? = null
  private var retryAttempt = 0
  private var retryJob: Job? = null
  private var nonPersonalizedOnly = false
  private var isForegrounded = false

  private val _loadState = MutableStateFlow<AdLoadState>(AdLoadState.ConsentPending)
  val loadState: StateFlow<AdLoadState> = _loadState.asStateFlow()

  private val _displayState = MutableStateFlow<AdDisplayState>(AdDisplayState.Idle)
  val displayState: StateFlow<AdDisplayState> = _displayState.asStateFlow()

  private class AdPresentationSession(
    val sessionId: String,
    val sessionNonce: String,
    val rewardType: RewardType,
    val customTargetId: String? = null,
    val customTitle: String? = null,
    val customUnlockPhrase: String? = null,
    val isPostTaskAd: Boolean = false,
    val callback: RewardedAdCallback? = null,
    val rewardConsumed: AtomicBoolean = AtomicBoolean(false),
  )

  override fun onStart(owner: LifecycleOwner) {
    isForegrounded = true
    if (rewardedAd != null && isAdExpired()) {
      rewardedAd = null
      adLoadedAtEpochMs = 0L
      _loadState.value = AdLoadState.Idle
    }
    if (isSdkInitialized.get() && !isAdReady() && activeSession == null) {
      loadAd()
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
    if (rewardedAd != null && isAdExpired()) {
      rewardedAd = null
      adLoadedAtEpochMs = 0L
      if (_loadState.value is AdLoadState.Ready) {
        _loadState.value = AdLoadState.Idle
      }
      return false
    }
    return rewardedAd != null && activeSession == null
  }

  fun initializeAndLoadIfAllowed(canRequestAds: Boolean, useNonPersonalizedOnly: Boolean = false) {
    nonPersonalizedOnly = useNonPersonalizedOnly
    val validation = AdConfig.validateConfiguration()
    if (validation is AdConfigValidation.Invalid) {
      _loadState.value = AdLoadState.ConfigInvalid(validation.reason)
      return
    }
    if (!canRequestAds) {
      _loadState.value = AdLoadState.ConsentPending
      return
    }

    if (isSdkInitialized.get()) {
      loadAd()
      return
    }

    if (isSdkInitializing.compareAndSet(false, true)) {
      _loadState.value = AdLoadState.Loading
      if (AdConfig.isTestMode) {
        MobileAds.setRequestConfiguration(
          RequestConfiguration.Builder()
            .setTestDeviceIds(listOf(AdRequest.DEVICE_ID_EMULATOR))
            .build()
        )
      }
      MobileAds.initialize(appContext) {
        isSdkInitializing.set(false)
        isSdkInitialized.set(true)
        loadAd()
      }
    }
  }

  fun preloadRewardedAd(forceRetry: Boolean = false, callback: RewardedAdCallback? = null) {
    loadAd(forceRetry = forceRetry, callback = callback)
  }

  fun loadAd(forceRetry: Boolean = false, callback: RewardedAdCallback? = null) {
    val validation = AdConfig.validateConfiguration()
    if (validation is AdConfigValidation.Invalid) {
      _loadState.value = AdLoadState.ConfigInvalid(validation.reason)
      callback?.onAdFailed(validation.reason)
      return
    }
    if (!isSdkInitialized.get()) {
      _loadState.value = AdLoadState.ConsentPending
      callback?.onAdFailed("Privacy consent is pending before ads can load.")
      return
    }
    if (isAdReady()) {
      _loadState.value = AdLoadState.Ready
      callback?.onAdLoaded()
      return
    }
    if (!isNetworkAvailable()) {
      val offlineMsg = "Internet connection required to load and claim ads. PDF tools remain offline-ready."
      _loadState.value = AdLoadState.FailedToLoad(message = offlineMsg, isNetworkUnavailable = true)
      callback?.onAdFailed(offlineMsg)
      return
    }
    if (!isAdLoading.compareAndSet(false, true)) {
      return
    }

    if (forceRetry) {
      retryAttempt = 0
      retryJob?.cancel()
    }
    _loadState.value = AdLoadState.Loading

    val requestBuilder = AdRequest.Builder()
    if (nonPersonalizedOnly) {
      val extras = Bundle().apply { putString("npa", "1") }
      requestBuilder.addNetworkExtrasBundle(AdMobAdapter::class.java, extras)
    }

    RewardedAd.load(
      appContext,
      AdConfig.rewardedAdUnitId,
      requestBuilder.build(),
      object : RewardedAdLoadCallback() {
        override fun onAdLoaded(ad: RewardedAd) {
          isAdLoading.set(false)
          retryAttempt = 0
          retryJob?.cancel()
          rewardedAd = ad
          adLoadedAtEpochMs = System.currentTimeMillis()
          _loadState.value = AdLoadState.Ready
          callback?.onAdLoaded()
          Log.d(TAG, "RewardedAd loaded (testMode=${AdConfig.isTestMode})")
        }

        override fun onAdFailedToLoad(loadError: LoadAdError) {
          isAdLoading.set(false)
          rewardedAd = null
          adLoadedAtEpochMs = 0L
          val networkDown = !isNetworkAvailable()
          val friendlyMsg =
            if (networkDown) {
              "Network unavailable. Connect to the internet to claim rewards."
            } else if (loadError.code == AdRequest.ERROR_CODE_NO_FILL) {
              "No ad fill is available right now. Please try again in a moment."
            } else {
              "Ad could not be loaded right now (${loadError.message})."
            }
          _loadState.value =
            if (loadError.code == AdRequest.ERROR_CODE_NO_FILL && !networkDown) {
              AdLoadState.Unavailable(friendlyMsg)
            } else {
              AdLoadState.FailedToLoad(friendlyMsg, isNetworkUnavailable = networkDown)
            }
          callback?.onAdFailed(friendlyMsg)
          scheduleBoundedRetry()
        }
      },
    )
  }

  private fun scheduleBoundedRetry() {
    if (retryAttempt >= MAX_AUTO_RETRIES || !isForegrounded) return
    retryJob?.cancel()
    val delayMs = (1L shl retryAttempt) * INITIAL_RETRY_DELAY_MS
    retryAttempt++
    retryJob =
      scope.launch {
        delay(delayMs)
        if (isForegrounded && !isAdReady() && isSdkInitialized.get() && isNetworkAvailable()) {
          loadAd()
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
      is RewardUnlockTarget.Batch -> showRewardedAd(activity, target.rewardType, callback)
      is RewardUnlockTarget.Theme ->
        showAdInternal(
          activity = activity,
          rewardType = RewardType.BATCH_DOCUMENT,
          customTargetId = target.targetId,
          customTitle = target.title,
          customUnlockPhrase = target.rewardPromptPhrase,
          isPostTaskAd = false,
          callback = callback,
        )
      is RewardUnlockTarget.Font ->
        showAdInternal(
          activity = activity,
          rewardType = RewardType.BATCH_DOCUMENT,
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
        "Advertisement is still loading. Please try again in a moment."
      if (!isPostTaskAd) {
        _displayState.value = AdDisplayState.FailedToShow(rewardType, notReadyMsg)
      }
      callback?.onAdFailed(notReadyMsg)
      loadAd(forceRetry = true)
      return
    }
    val ad = rewardedAd ?: return

    val session =
      AdPresentationSession(
        sessionId = UUID.randomUUID().toString(),
        sessionNonce = UUID.randomUUID().toString(),
        rewardType = rewardType,
        customTargetId = customTargetId,
        customTitle = customTitle,
        customUnlockPhrase = customUnlockPhrase,
        isPostTaskAd = isPostTaskAd,
        callback = callback,
      )
    activeSession = session

    val ssvTag = customTargetId ?: rewardType.id
    val ssvOptions =
      ServerSideVerificationOptions.Builder()
        .setCustomData("pocketpdf:$ssvTag:${session.sessionNonce}")
        .build()
    ad.setServerSideVerificationOptions(ssvOptions)

    ad.fullScreenContentCallback =
      object : FullScreenContentCallback() {
        override fun onAdShowedFullScreenContent() {
          rewardedAd = null
          adLoadedAtEpochMs = 0L
          _loadState.value = AdLoadState.Idle
          if (!session.isPostTaskAd) {
            _displayState.value = AdDisplayState.Showing(session.sessionId, rewardType)
          }
        }

        override fun onAdFailedToShowFullScreenContent(adError: AdError) {
          rewardedAd = null
          adLoadedAtEpochMs = 0L
          activeSession = null
          val msg = "Could not display the advertisement (${adError.message})."
          if (!session.isPostTaskAd) {
            _displayState.value = AdDisplayState.FailedToShow(rewardType, msg)
          }
          session.callback?.onAdFailed(msg)
          loadAd(forceRetry = true)
        }

        override fun onAdDismissedFullScreenContent() {
          val finishedSession = activeSession
          activeSession = null
          val granted = finishedSession?.rewardConsumed?.get() == true
          if (finishedSession != null && !finishedSession.isPostTaskAd && !granted) {
            _displayState.value = AdDisplayState.DismissedWithoutReward(rewardType)
          }
          finishedSession?.callback?.onAdDismissed(rewardGranted = granted)
          loadAd()
        }
      }

    ad.show(activity) { rewardItem ->
      if (rewardItem.amount <= 0) {
        Log.w(TAG, "Ignored invalid zero/negative SDK reward amount: ${rewardItem.amount}")
        return@show
      }
      if (!isNetworkAvailable()) {
        Log.w(TAG, "Blocked reward claim because device went offline before verification.")
        if (!session.isPostTaskAd) {
          _displayState.value =
            AdDisplayState.FailedToShow(
              rewardType,
              "Connection lost before reward verification. Online connection is required to claim rewards.",
            )
        }
        return@show
      }
      val currentSession = activeSession
      if (currentSession == null || currentSession.sessionId != session.sessionId) {
        Log.w(TAG, "Ignored reward callback for inactive/mismatched session.")
        return@show
      }
      if (!currentSession.rewardConsumed.compareAndSet(false, true)) {
        Log.w(TAG, "Duplicate reward callback blocked for session ${session.sessionId}.")
        return@show
      }

      val event =
        VerifiedRewardEvent(
          sessionId = session.sessionId,
          sessionNonce = session.sessionNonce,
          rewardType = rewardType,
          adUnitId = AdConfig.rewardedAdUnitId,
          isTestMode = AdConfig.isTestMode,
          sdkRewardType = rewardItem.type,
          sdkRewardAmount = rewardItem.amount,
          grantedAtEpochMs = System.currentTimeMillis(),
          customTargetId = currentSession.customTargetId,
          customTitle = currentSession.customTitle,
          customUnlockPhrase = currentSession.customUnlockPhrase,
          isPostTaskAd = currentSession.isPostTaskAd,
        )

      scope.launch {
        val granted = onVerifiedRewardEarned(event)
        if (currentSession.isPostTaskAd) {
          // Keep post-task ads non-blocking without extra modal interruption
          return@launch
        }
        if (granted) {
          val unlockedLabel = currentSession.customUnlockPhrase ?: rewardType.rewardPromptPhrase
          _displayState.value =
            AdDisplayState.RewardGranted(
              sessionId = session.sessionId,
              rewardType = rewardType,
              transactionId = session.sessionId,
              message = "Unlocked $unlockedLabel!",
            )
          currentSession.callback?.onAdCompleted(event)
        } else {
          val dupMsg = "Duplicate or invalid reward transaction was prevented."
          _displayState.value = AdDisplayState.FailedToShow(rewardType, dupMsg)
          currentSession.callback?.onAdFailed(dupMsg)
        }
      }
    }
  }

  fun clearDisplayState() {
    if (_displayState.value !is AdDisplayState.Showing) {
      _displayState.value = AdDisplayState.Idle
    }
  }

  private fun isAdExpired(): Boolean =
    adLoadedAtEpochMs > 0L && (System.currentTimeMillis() - adLoadedAtEpochMs) >= AD_EXPIRATION_MS

  fun isNetworkAvailable(): Boolean {
    val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
      ?: return false
    val network = cm.activeNetwork ?: return false
    val caps = cm.getNetworkCapabilities(network) ?: return false
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
  }

  companion object {
    private const val TAG = "RewardedAdManager"
    private const val MAX_AUTO_RETRIES = 3
    private const val INITIAL_RETRY_DELAY_MS = 4_000L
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
