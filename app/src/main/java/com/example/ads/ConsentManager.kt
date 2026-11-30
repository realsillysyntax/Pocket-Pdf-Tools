package com.example.ads

import android.app.Activity
import android.content.Context
import android.util.Log
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ConsentStatusSummary {
  CHECKING,
  OBTAINED,
  NOT_REQUIRED,
  REQUIRED_PENDING,
  TEST_FALLBACK_NPA,
  ERROR_NON_BLOCKING,
}

data class ConsentUiState(
  val status: ConsentStatusSummary = ConsentStatusSummary.CHECKING,
  val canRequestAds: Boolean = false,
  val useNonPersonalizedOnly: Boolean = false,
  val isPrivacyOptionsRequired: Boolean = false,
  val lastError: String? = null,
)

data class ConsentDecision(
  val canRequestAds: Boolean,
  val useNonPersonalizedOnly: Boolean,
)

/**
 * Handles Google User Messaging Platform (UMP) consent state and privacy options for GDPR
 * (EEA/UK) and CCPA / US State privacy regulations before requesting any rewarded ads.
 *
 * - In Stage 2 Production Mode: strictly respects UMP `canRequestAds()` and
 *   `privacyOptionsRequirementStatus`.
 * - In Stage 1 Test Mode: if UMP fails because Google's public sample App ID does not host a
 *   published Privacy & Messaging form for this package name, falls back safely to
 *   non-personalized test ads (npa=1) so Google Test Rewarded Ads can still be verified end-to-end.
 */
class ConsentManager(context: Context) {
  private val consentInformation: ConsentInformation =
    UserMessagingPlatform.getConsentInformation(context.applicationContext)

  private val _uiState =
    MutableStateFlow(
      ConsentUiState(
        status =
          if (consentInformation.canRequestAds()) ConsentStatusSummary.OBTAINED
          else ConsentStatusSummary.CHECKING,
        canRequestAds = consentInformation.canRequestAds(),
        isPrivacyOptionsRequired =
          consentInformation.privacyOptionsRequirementStatus ==
            ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED,
      )
    )
  val uiState: StateFlow<ConsentUiState> = _uiState.asStateFlow()

  fun buildConsentRequestParameters(): ConsentRequestParameters {
    return ConsentRequestParameters.Builder().setTagForUnderAgeOfConsent(false).build()
  }

  fun syncConsentFormResult(
    consentInfo: ConsentInformation,
    formErrorMessage: String? = null,
    isTestMode: Boolean = AdConfig.isTestMode,
  ): ConsentDecision {
    val sdkCanRequest = consentInfo.canRequestAds()
    val useTestFallback = !sdkCanRequest && isTestMode && formErrorMessage != null
    val canRequest = sdkCanRequest || useTestFallback
    val privacyRequired =
      consentInfo.privacyOptionsRequirementStatus ==
        ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
    val summary =
      when {
        useTestFallback -> ConsentStatusSummary.TEST_FALLBACK_NPA
        formErrorMessage != null && !sdkCanRequest -> ConsentStatusSummary.ERROR_NON_BLOCKING
        consentInfo.consentStatus == ConsentInformation.ConsentStatus.NOT_REQUIRED ->
          ConsentStatusSummary.NOT_REQUIRED
        sdkCanRequest -> ConsentStatusSummary.OBTAINED
        else -> ConsentStatusSummary.REQUIRED_PENDING
      }
    _uiState.value =
      ConsentUiState(
        status = summary,
        canRequestAds = canRequest,
        useNonPersonalizedOnly = useTestFallback,
        isPrivacyOptionsRequired = privacyRequired,
        lastError = formErrorMessage,
      )
    return ConsentDecision(canRequestAds = canRequest, useNonPersonalizedOnly = useTestFallback)
  }

  fun syncConsentInfoFailure(
    consentInfo: ConsentInformation,
    errorMessage: String?,
    isTestMode: Boolean = AdConfig.isTestMode,
  ): ConsentDecision {
    val sdkCanRequest = consentInfo.canRequestAds()
    val useTestFallback = !sdkCanRequest && isTestMode
    val canRequest = sdkCanRequest || useTestFallback
    _uiState.value =
      ConsentUiState(
        status =
          when {
            sdkCanRequest -> ConsentStatusSummary.OBTAINED
            useTestFallback -> ConsentStatusSummary.TEST_FALLBACK_NPA
            else -> ConsentStatusSummary.ERROR_NON_BLOCKING
          },
        canRequestAds = canRequest,
        useNonPersonalizedOnly = useTestFallback,
        isPrivacyOptionsRequired =
          consentInfo.privacyOptionsRequirementStatus ==
            ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED,
        lastError = errorMessage,
      )
    return ConsentDecision(canRequestAds = canRequest, useNonPersonalizedOnly = useTestFallback)
  }

  fun gatherConsent(activity: Activity, onConsentReadyToRequestAds: (Boolean) -> Unit) {
    var notifiedReady = false
    fun notifyOnce(useNpa: Boolean) {
      if (!notifiedReady) {
        notifiedReady = true
        onConsentReadyToRequestAds(useNpa)
      }
    }

    val params = buildConsentRequestParameters()

    consentInformation.requestConsentInfoUpdate(
      activity,
      params,
      {
        UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { formError ->
          if (formError != null) {
            Log.w(TAG, "UMP consent form error (${formError.errorCode}): ${formError.message}")
          }
          val decision =
            syncConsentFormResult(
              consentInfo = consentInformation,
              formErrorMessage = formError?.message,
            )
          if (decision.canRequestAds) {
            notifyOnce(decision.useNonPersonalizedOnly)
          }
        }
      },
      { requestError ->
        Log.w(
          TAG,
          "UMP requestConsentInfoUpdate failed (${requestError.errorCode}): ${requestError.message}",
        )
        val decision =
          syncConsentInfoFailure(
            consentInfo = consentInformation,
            errorMessage = requestError.message,
          )
        if (decision.canRequestAds) {
          notifyOnce(decision.useNonPersonalizedOnly)
        }
      },
    )

    if (consentInformation.canRequestAds()) {
      notifyOnce(false)
    }
  }

  fun showPrivacyOptionsForm(activity: Activity, onComplete: (String?) -> Unit) {
    UserMessagingPlatform.showPrivacyOptionsForm(activity) { formError ->
      syncConsentFormResult(
        consentInfo = consentInformation,
        formErrorMessage = formError?.message,
      )
      onComplete(formError?.message)
    }
  }

  companion object {
    private const val TAG = "ConsentManager"
  }
}
