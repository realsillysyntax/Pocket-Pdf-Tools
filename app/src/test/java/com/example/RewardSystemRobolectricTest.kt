package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.ads.AdConfig
import com.example.ads.AdConfigValidation
import com.example.ads.AdLoadState
import com.example.ads.ConsentStatusSummary
import com.example.ads.ConsentUiState
import com.example.ads.RewardBalances
import com.example.ads.RewardType
import com.example.ads.VerifiedRewardEvent
import com.example.data.PocketPdfDatabase
import com.example.data.RewardGrantOutcome
import com.example.data.RewardRepository
import com.example.ui.components.RewardConfirmationDialog
import com.example.ui.screens.RewardCenterScreen
import com.example.ui.theme.AppFontStyle
import com.example.ui.theme.PocketPdfTheme
import com.example.ui.theme.SketchColorTheme
import com.example.ui.theme.ThemeFontPrefs
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RewardSystemRobolectricTest {

  @get:Rule val composeTestRule = createComposeRule()

  private lateinit var db: PocketPdfDatabase
  private lateinit var repository: RewardRepository

  @Before
  fun setUp() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    db =
      Room.inMemoryDatabaseBuilder(context, PocketPdfDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    repository = RewardRepository(db.rewardDao())
  }

  @After
  fun tearDown() {
    db.close()
  }

  @Test
  fun `ad config blocks test ids in production mode`() {
    val result =
      AdConfig.validateConfiguration(
        testMode = false,
        appId = AdConfig.OFFICIAL_TEST_APP_ID,
        unitId = AdConfig.OFFICIAL_TEST_REWARDED_AD_UNIT_ID,
      )
    assertTrue(result is AdConfigValidation.Invalid)
  }

  @Test
  fun `ad config validates official test ids in test mode`() {
    val result =
      AdConfig.validateConfiguration(
        testMode = true,
        appId = AdConfig.OFFICIAL_TEST_APP_ID,
        unitId = AdConfig.OFFICIAL_TEST_REWARDED_AD_UNIT_ID,
      )
    assertTrue(result is AdConfigValidation.Valid)
  }

  @Test
  fun `ad config uses real production AdMob IDs from gradle properties`() {
    assertFalse(AdConfig.isTestMode)
    assertFalse(AdConfig.isUsingTestAdUnit)
    assertEquals("ca-app-pub-1921514214121911~6977017941", AdConfig.admobAppId)
    assertEquals("ca-app-pub-1921514214121911/2943384103", AdConfig.rewardedAdUnitId)
    assertTrue(AdConfig.validateConfiguration() is AdConfigValidation.Valid)
  }

  @Test
  fun `ad config accepts valid production format ids when not test prefix`() {
    val result =
      AdConfig.validateConfiguration(
        testMode = false,
        appId = "ca-app-pub-1234567890123456~1234567890",
        unitId = "ca-app-pub-1234567890123456/0987654321",
      )
    assertTrue(result is AdConfigValidation.Valid)
  }

  @Test
  fun `duplicate reward with same session nonce is rejected`() = runTest {
    val event =
      VerifiedRewardEvent(
        sessionId = "tx-1",
        sessionNonce = "nonce-unique-1",
        rewardType = RewardType.BATCH_OCR,
        adUnitId = AdConfig.OFFICIAL_TEST_REWARDED_AD_UNIT_ID,
        isTestMode = true,
        sdkRewardType = "coins",
        sdkRewardAmount = 1,
        grantedAtEpochMs = 1_000_000L,
      )

    val firstOutcome = repository.recordVerifiedReward(event)
    val secondOutcome = repository.recordVerifiedReward(event.copy(sessionId = "tx-2"))

    assertTrue(firstOutcome is RewardGrantOutcome.Granted)
    assertTrue(secondOutcome is RewardGrantOutcome.DuplicateRejected)

    val balance = repository.balances.first()
    assertEquals(5, balance.batchOcrCredits)
    val transactions = repository.transactions.first()
    assertEquals(1, transactions.size)
  }

  @Test
  fun `consuming batch credits deducts accurately and prevents negative balance`() = runTest {
    val event =
      VerifiedRewardEvent(
        sessionId = "tx-conv-1",
        sessionNonce = "nonce-conv-1",
        rewardType = RewardType.BATCH_CONVERSION,
        adUnitId = AdConfig.OFFICIAL_TEST_REWARDED_AD_UNIT_ID,
        isTestMode = true,
        sdkRewardType = "reward",
        sdkRewardAmount = 1,
        grantedAtEpochMs = 2_000_000L,
      )
    repository.recordVerifiedReward(event)

    repeat(5) { assertTrue(repository.consumeAllowance(RewardType.BATCH_CONVERSION)) }
    assertFalse(repository.consumeAllowance(RewardType.BATCH_CONVERSION))
    assertEquals(0, repository.balances.first().batchConversionCredits)
  }

  @Test
  fun `reward confirmation dialog shows Watch and Not Now and handles Not Now cleanly`() {
    var declined = false
    var watched = false

    composeTestRule.setContent {
      PocketPdfTheme(darkTheme = false) {
        RewardConfirmationDialog(
          rewardType = RewardType.BATCH_OCR,
          adLoadState = AdLoadState.Ready,
          onConfirm = { watched = true },
          onNotNow = { declined = true },
          onRetryLoad = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule
      .onNodeWithText("Watch a short rewarded advertisement to unlock 5 Extra Batch OCR credits.")
      .assertIsDisplayed()
    composeTestRule.onNodeWithText("Watch").assertIsDisplayed()
    composeTestRule.onNodeWithText("Not Now").performClick()

    assertTrue(declined)
    assertFalse(watched)
  }

  @Test
  fun `reusable reward confirmation dialog invokes onConfirm when Watch is clicked`() {
    var confirmed = false
    var dismissed = false

    composeTestRule.setContent {
      PocketPdfTheme(darkTheme = true) {
        RewardConfirmationDialog(
          featureName = "Batch OCR Queue",
          featureDescription = "Process multiple PDFs offline in a single queue.",
          onConfirm = { confirmed = true },
          onDismiss = { dismissed = true },
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Unlock Batch OCR Queue").assertIsDisplayed()
    composeTestRule.onNodeWithText("Watch").performClick()

    assertTrue(confirmed)
    assertFalse(dismissed)
  }

  @Test
  fun `reward center renders live online indicator themes fonts and batch reward cards`() {
    composeTestRule.setContent {
      PocketPdfTheme(darkTheme = true) {
        RewardCenterScreen(
          balances = RewardBalances(batchOcrCredits = 5),
          adLoadState = AdLoadState.Ready,
          consentState =
            ConsentUiState(status = ConsentStatusSummary.OBTAINED, canRequestAds = true),
          onRequestUnlock = {},
          onRetryLoadAd = {},
          onOpenPrivacyDisclosure = {},
          onManageConsent = {},
          isOnline = true,
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("REWARDS").assertIsDisplayed()

    // Check theme & font unlock cards exist and are enabled when online
    composeTestRule
      .onNodeWithTag("reward_center_list")
      .performScrollToNode(hasTestTag("theme_reward_card_${SketchColorTheme.CYANOTYPE_STUDIO.id}"))
    composeTestRule
      .onNodeWithTag("theme_action_button_${SketchColorTheme.CYANOTYPE_STUDIO.id}")
      .assertIsDisplayed()
      .assertIsEnabled()

    composeTestRule
      .onNodeWithTag("reward_center_list")
      .performScrollToNode(hasTestTag("font_reward_card_${AppFontStyle.CAVEAT_BRUSH.id}"))
    composeTestRule
      .onNodeWithTag("font_action_button_${AppFontStyle.CAVEAT_BRUSH.id}")
      .assertIsDisplayed()
      .assertIsEnabled()

    RewardType.entries.forEach { rewardType ->
      composeTestRule
        .onNodeWithTag("reward_center_list")
        .performScrollToNode(hasTestTag("reward_card_${rewardType.id}"))
      composeTestRule.onNodeWithTag("reward_card_${rewardType.id}").assertIsDisplayed()
    }
    composeTestRule.onNodeWithTag("toggle_reward_history_button").assertDoesNotExist()
    composeTestRule.onNodeWithText("Reward History", substring = true).assertDoesNotExist()
  }

  @Test
  fun `reward center blocks claiming locked themes fonts and batch credits when offline`() {
    composeTestRule.setContent {
      PocketPdfTheme(darkTheme = false) {
        RewardCenterScreen(
          balances = RewardBalances(),
          adLoadState = AdLoadState.FailedToLoad("Offline", isNetworkUnavailable = true),
          consentState =
            ConsentUiState(status = ConsentStatusSummary.OBTAINED, canRequestAds = true),
          onRequestUnlock = {},
          onRetryLoadAd = {},
          onOpenPrivacyDisclosure = {},
          onManageConsent = {},
          isOnline = false,
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("offline_claim_blocked_banner").assertIsDisplayed()

    composeTestRule
      .onNodeWithTag("reward_center_list")
      .performScrollToNode(hasTestTag("theme_reward_card_${SketchColorTheme.BOTANICAL_PRESS.id}"))
    composeTestRule
      .onNodeWithTag("theme_action_button_${SketchColorTheme.BOTANICAL_PRESS.id}")
      .assertIsNotEnabled()

    composeTestRule
      .onNodeWithTag("reward_center_list")
      .performScrollToNode(hasTestTag("font_reward_card_${AppFontStyle.STUDIO_TYPEWRITER.id}"))
    composeTestRule
      .onNodeWithTag("font_action_button_${AppFontStyle.STUDIO_TYPEWRITER.id}")
      .assertIsNotEnabled()

    composeTestRule
      .onNodeWithTag("reward_center_list")
      .performScrollToNode(hasTestTag("reward_card_${RewardType.BATCH_OCR.id}"))
    composeTestRule
      .onNodeWithTag("unlock_reward_button_${RewardType.BATCH_OCR.id}")
      .assertIsNotEnabled()
  }

  @Test
  fun `theme and font rewards record transaction and unlock persistently`() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val themeEvent =
      VerifiedRewardEvent(
        sessionId = "tx-theme-1",
        sessionNonce = "nonce-theme-1",
        rewardType = RewardType.BATCH_DOCUMENT,
        adUnitId = AdConfig.rewardedAdUnitId,
        isTestMode = false,
        sdkRewardType = "theme",
        sdkRewardAmount = 1,
        grantedAtEpochMs = 4_000_000L,
        customTargetId = "THEME_${SketchColorTheme.NOCTURNE_GOUACHE.id}",
        customTitle = "Nocturne Gouache Theme",
        customUnlockPhrase = "Nocturne Gouache Theme",
      )

    val outcome = repository.recordVerifiedReward(themeEvent)
    assertTrue(outcome is RewardGrantOutcome.Granted)
    assertTrue(ThemeFontPrefs.unlockTargetById(context, themeEvent.customTargetId!!))
    assertTrue(SketchColorTheme.NOCTURNE_GOUACHE.id in ThemeFontPrefs.unlockedThemes.value)
    assertEquals(SketchColorTheme.NOCTURNE_GOUACHE, ThemeFontPrefs.activeTheme.value)
  }

  @Test
  fun `zero sdk reward amount is rejected by repository`() = runTest {
    val invalidEvent =
      VerifiedRewardEvent(
        sessionId = "tx-zero",
        sessionNonce = "nonce-zero",
        rewardType = RewardType.BATCH_OCR,
        adUnitId = AdConfig.OFFICIAL_TEST_REWARDED_AD_UNIT_ID,
        isTestMode = true,
        sdkRewardType = "coins",
        sdkRewardAmount = 0,
        grantedAtEpochMs = 3_000_000L,
      )
    val outcome = repository.recordVerifiedReward(invalidEvent)
    assertTrue(outcome is RewardGrantOutcome.DuplicateRejected)
    assertEquals(0, repository.balances.first().batchOcrCredits)
  }

  @Test
  fun `rewarded ad manager singleton tracks ready state and invokes failure callback when not loaded`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    com.example.ads.RewardedAdManager.resetForTesting()
    val first = com.example.ads.RewardedAdManager.getInstance(context) { true }
    val second = com.example.ads.RewardedAdManager.getInstance(context) { true }
    assertTrue(first === second)
    assertFalse(first.isAdReady())
    assertTrue(first.loadState.value is AdLoadState.ConsentPending)
    assertTrue(first.displayState.value is com.example.ads.AdDisplayState.Idle)

    var failedReason: String? = null
    first.loadAd(
      callback =
        object : com.example.ads.RewardedAdCallback {
          override fun onAdCompleted(event: VerifiedRewardEvent) {}

          override fun onAdDismissed(rewardGranted: Boolean) {}

          override fun onAdFailed(errorMessage: String) {
            failedReason = errorMessage
          }
        }
    )
    assertTrue(!failedReason.isNullOrBlank())
  }

  @Test
  fun `consent manager blocks production ads until UMP canRequestAds is true and tracks privacy options`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val consentManager = com.example.ads.ConsentManager(context)
    val fakeConsentInfo =
      object : com.google.android.ump.ConsentInformation {
        override fun getConsentStatus(): Int =
          com.google.android.ump.ConsentInformation.ConsentStatus.REQUIRED

        override fun getPrivacyOptionsRequirementStatus():
          com.google.android.ump.ConsentInformation.PrivacyOptionsRequirementStatus =
          com.google.android.ump.ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED

        override fun canRequestAds(): Boolean = false

        override fun isConsentFormAvailable(): Boolean = true

        override fun requestConsentInfoUpdate(
          activity: android.app.Activity,
          params: com.google.android.ump.ConsentRequestParameters,
          onConsentInfoUpdateSuccessListener:
            com.google.android.ump.ConsentInformation.OnConsentInfoUpdateSuccessListener,
          onConsentInfoUpdateFailureListener:
            com.google.android.ump.ConsentInformation.OnConsentInfoUpdateFailureListener,
        ) {}

        override fun reset() {}
      }

    val prodDecision =
      consentManager.syncConsentInfoFailure(
        consentInfo = fakeConsentInfo,
        errorMessage = "Consent required",
        isTestMode = false,
      )
    assertFalse(prodDecision.canRequestAds)
    assertTrue(consentManager.uiState.value.isPrivacyOptionsRequired)
    assertEquals(
      ConsentStatusSummary.ERROR_NON_BLOCKING,
      consentManager.uiState.value.status,
    )

    val testDecision =
      consentManager.syncConsentFormResult(
        consentInfo = fakeConsentInfo,
        formErrorMessage = "No message configured for test app ID",
        isTestMode = true,
      )
    assertTrue(testDecision.canRequestAds)
    assertTrue(testDecision.useNonPersonalizedOnly)
    assertEquals(
      ConsentStatusSummary.TEST_FALLBACK_NPA,
      consentManager.uiState.value.status,
    )
  }

  @Test
  fun `main activity initializes UMP consent flow without crashing`() {
    androidx.test.core.app.ActivityScenario.launch(MainActivity::class.java).use { scenario ->
      scenario.onActivity { activity ->
        assertFalse(activity.isFinishing)
      }
    }
  }

  @Test
  fun `privacy disclosure dialog displays clickable privacy policy link and expands notice`() {
    var openedUrl: String? = null
    val testUriHandler =
      object : androidx.compose.ui.platform.UriHandler {
        override fun openUri(uri: String) {
          openedUrl = uri
        }
      }

    composeTestRule.setContent {
      androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.ui.platform.LocalUriHandler provides testUriHandler
      ) {
        PocketPdfTheme(darkTheme = false) {
          com.example.ui.components.PrivacyDisclosureDialog(
            consentState =
              ConsentUiState(
                status = ConsentStatusSummary.OBTAINED,
                canRequestAds = true,
                isPrivacyOptionsRequired = true,
              ),
            onOpenPrivacyOptions = {},
            onDismiss = {},
          )
        }
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Privacy Policy & User Data").assertIsDisplayed()

    composeTestRule
      .onNodeWithTag("app_privacy_policy_link_button")
      .performScrollTo()
      .performClick()
    assertEquals("https://sites.google.com/view/edgar-works-pocket-pdf-tools/home", openedUrl)

    composeTestRule
      .onNodeWithTag("google_ad_privacy_link_button")
      .performScrollTo()
      .performClick()
    assertEquals("https://policies.google.com/technologies/ads", openedUrl)

    composeTestRule
      .onNodeWithTag("in_app_privacy_notice_toggle")
      .performScrollTo()
      .performClick()
    composeTestRule
      .onNodeWithText(
        "1. Local Files & Storage: Imported PDFs, scanned images, annotations, and earned reward credits are stored strictly on-device in private app storage and a local Room database.\n" +
          "2. Permissions: Only network permissions (INTERNET, ACCESS_NETWORK_STATE) and the Advertising ID (AD_ID) used by Google Mobile Ads SDK are included; broad file storage permissions are never requested.\n" +
          "3. User Control: You can decline optional rewarded ads or update GDPR/CCPA consent anytime without losing access to any core PDF tool."
      )
      .performScrollTo()
      .assertIsDisplayed()
  }

  @Test
  fun `loading screen displays brand title progress indicator and custom message`() {
    composeTestRule.setContent {
      PocketPdfTheme(darkTheme = false) {
        com.example.ui.components.LoadingScreen(
          message = "Preparing your offline PDF workspace..."
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("app_loading_screen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("loading_logo_image").assertIsDisplayed()
    composeTestRule.onNodeWithTag("loading_progress_indicator").assertIsDisplayed()
    composeTestRule.onNodeWithText("Pocket PDF Tools").assertIsDisplayed()
    composeTestRule.onNodeWithText("Preparing your offline PDF workspace...").assertIsDisplayed()
  }

  @Test
  fun `minimal processing overlay displays task message in dark theme`() {
    composeTestRule.setContent {
      PocketPdfTheme(darkTheme = true) {
        com.example.ui.components.MinimalProcessingOverlay(message = "Merging PDFs...")
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("processing_overlay").assertIsDisplayed()
    composeTestRule.onNodeWithText("Merging PDFs...").assertIsDisplayed()
  }
}
