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
import com.example.ads.CreditCostConfig
import com.example.ads.CreditFeature
import com.example.ads.CreditReservationResult
import com.example.ads.RewardBalances
import com.example.ads.RewardSsvClaimResult
import com.example.ads.RewardSsvSessionResult
import com.example.ads.RewardSsvVerifier
import com.example.ads.RewardType
import com.example.ads.VerifiedRewardEvent
import com.example.data.PocketPdfDatabase
import com.example.data.RewardGrantOutcome
import com.example.data.RewardRepository
import com.example.ui.components.RewardConfirmationDialog
import com.example.ui.screens.RewardsCenterScreen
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
  fun `debug build strictly isolates test AdMob IDs from production revenue IDs`() {
    assertTrue(AdConfig.isTestMode)
    assertTrue(AdConfig.isUsingTestAdUnit)
    assertEquals(AdConfig.OFFICIAL_TEST_APP_ID, AdConfig.admobAppId)
    assertEquals(AdConfig.OFFICIAL_TEST_REWARDED_AD_UNIT_ID, AdConfig.rewardedAdUnitId)
    assertTrue(AdConfig.validateConfiguration() is AdConfigValidation.Valid)

    val maskedApp = AdConfig.maskedId("ca-app-pub-1921514214121911~6977017941")
    val maskedUnit = AdConfig.maskedId("ca-app-pub-1921514214121911/2538461907")
    assertFalse(maskedApp.contains("1921514214121911"))
    assertTrue(maskedApp.endsWith("7941"))
    assertFalse(maskedUnit.contains("1921514214121911"))
    assertTrue(maskedUnit.endsWith("1907"))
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
        rewardType = RewardType.UNIFIED_CREDITS,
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
    assertEquals(CreditCostConfig.CREDITS_PER_REWARDED_AD, balance.totalCredits)
    val transactions = repository.transactions.first()
    assertEquals(1, transactions.size)
  }

  @Test
  fun `consuming unified credits deducts accurately and prevents negative balance`() = runTest {
    val event =
      VerifiedRewardEvent(
        sessionId = "tx-conv-1",
        sessionNonce = "nonce-conv-1",
        rewardType = RewardType.UNIFIED_CREDITS,
        adUnitId = AdConfig.OFFICIAL_TEST_REWARDED_AD_UNIT_ID,
        isTestMode = true,
        sdkRewardType = "reward",
        sdkRewardAmount = 1,
        grantedAtEpochMs = 2_000_000L,
      )
    repository.recordVerifiedReward(event)

    // 50 credits earned, 10 credits per operation => 5 successful consumptions, 6th denied
    repeat(5) { assertTrue(repository.consumeAllowance(RewardType.UNIFIED_CREDITS)) }
    assertFalse(repository.consumeAllowance(RewardType.UNIFIED_CREDITS))
    assertEquals(0, repository.balances.first().totalCredits)
  }

  @Test
  fun `welcome credits are granted once to new users and legacy balances are never reset`() =
    runTest {
      val initial = repository.ensureUnifiedWalletInitialized(legacySharedPrefsCredits = 0)
      assertEquals(CreditCostConfig.WELCOME_CREDITS_AMOUNT, initial.totalCredits)
      assertTrue(initial.welcomeCreditsGranted)

      // Calling initialization again never duplicates the 200 welcome credits
      val second = repository.ensureUnifiedWalletInitialized(legacySharedPrefsCredits = 0)
      assertEquals(CreditCostConfig.WELCOME_CREDITS_AMOUNT, second.totalCredits)

      // Existing users with legacy credits preserve their existing balance without resetting
      val legacyDb =
        Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext<Context>(),
            PocketPdfDatabase::class.java,
          )
          .allowMainThreadQueries()
          .build()
      try {
        val legacyRepo = RewardRepository(legacyDb.rewardDao())
        val migrated = legacyRepo.ensureUnifiedWalletInitialized(legacySharedPrefsCredits = 35)
        assertEquals(35, migrated.totalCredits)
        assertTrue(migrated.welcomeCreditsGranted)
        val afterSecondInit = legacyRepo.ensureUnifiedWalletInitialized(legacySharedPrefsCredits = 0)
        assertEquals(35, afterSecondInit.totalCredits)
      } finally {
        legacyDb.close()
      }

      // Reserving credits deducts from the unified wallet and prevents duplicate operationIds
      val res1 =
        repository.reserveCreditsForOperation(
          operationId = "op-unique-1",
          feature = CreditFeature.BATCH_OCR,
          cost = CreditCostConfig.DEFAULT_OPERATION_COST,
        )
      assertTrue(res1 is CreditReservationResult.Reserved)
      assertEquals(190, repository.getCurrentCredits())

      val dup =
        repository.reserveCreditsForOperation(
          operationId = "op-unique-1",
          feature = CreditFeature.BATCH_OCR,
          cost = CreditCostConfig.DEFAULT_OPERATION_COST,
        )
      assertTrue(dup is CreditReservationResult.DuplicatePrevented)
      assertEquals(190, repository.getCurrentCredits())

      // Refunding before processing failure restores credits exactly once
      assertTrue(
        repository.refundCreditsForOperation(
          operationId = "op-unique-1",
          feature = CreditFeature.BATCH_OCR,
          cost = CreditCostConfig.DEFAULT_OPERATION_COST,
        )
      )
      assertEquals(200, repository.getCurrentCredits())
      assertFalse(
        repository.refundCreditsForOperation(
          operationId = "op-unique-1",
          feature = CreditFeature.BATCH_OCR,
          cost = CreditCostConfig.DEFAULT_OPERATION_COST,
        )
      )
    }

  @Test
  fun `reward confirmation dialog shows Watch and Not Now and handles Not Now cleanly`() {
    var declined = false
    var watched = false

    composeTestRule.setContent {
      PocketPdfTheme(darkTheme = false) {
        RewardConfirmationDialog(
          rewardType = RewardType.UNIFIED_CREDITS,
          adLoadState = AdLoadState.Ready,
          onConfirm = { watched = true },
          onNotNow = { declined = true },
          onRetryLoad = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule
      .onNodeWithText("Watch a short rewarded advertisement to unlock 50 Wallet Credits.")
      .assertIsDisplayed()
    composeTestRule.onNodeWithText("Rewarded video ready").assertDoesNotExist()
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
  fun `reward center renders unified wallet, single Watch Ad button, theme unlock, and direct font selection`() {
    composeTestRule.setContent {
      PocketPdfTheme(darkTheme = true) {
        RewardsCenterScreen(
          balances = RewardBalances(totalCredits = 200, welcomeCreditsGranted = true),
          adLoadState = AdLoadState.Ready,
          isOnline = true,
          activeTheme = SketchColorTheme.SUMI_INK,
          unlockedThemes = setOf(SketchColorTheme.SUMI_INK.id),
          activeFont = AppFontStyle.SKETCH_HAND,
          onWatchAdForCredits = {},
          onSelectOrUnlockTheme = {},
          onSelectFont = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("rc_support_section").assertIsDisplayed()
    composeTestRule.onNodeWithTag("rc_wallet_section").assertIsDisplayed()
    composeTestRule.onNodeWithTag("rc_wallet_balance_value").assertIsDisplayed()
    composeTestRule
      .onNodeWithTag("rewards_center_screen_list")
      .performScrollToNode(hasTestTag("rc_earn_credits_section"))
    composeTestRule.onNodeWithTag("rc_earn_credits_section").assertIsDisplayed()
    composeTestRule
      .onNodeWithTag("rewards_center_screen_list")
      .performScrollToNode(hasTestTag("rc_earn_credits_watch_ad_button"))
    composeTestRule
      .onNodeWithTag("rc_earn_credits_watch_ad_button")
      .assertIsDisplayed()
      .assertIsEnabled()

    // Ensure clutter labels are absent
    composeTestRule.onNodeWithText("Ads Ready", substring = true).assertDoesNotExist()
    composeTestRule.onNodeWithText("Ad Ready", substring = true).assertDoesNotExist()
    composeTestRule.onNodeWithText("0/10", substring = true).assertDoesNotExist()
    composeTestRule.onNodeWithText("Reward History", substring = true).assertDoesNotExist()

    // Credit-based feature cost list
    CreditFeature.entries.forEach { feature ->
      composeTestRule
        .onNodeWithTag("rewards_center_screen_list")
        .performScrollToNode(hasTestTag("rc_feature_row_${feature.id}"))
      composeTestRule.onNodeWithTag("rc_feature_row_${feature.id}").assertIsDisplayed()
    }

    // Themes keep rewarded ad unlocking
    composeTestRule
      .onNodeWithTag("rewards_center_screen_list")
      .performScrollToNode(hasTestTag("rc_theme_card_${SketchColorTheme.CYANOTYPE_STUDIO.id}"))
    composeTestRule
      .onNodeWithTag("rc_theme_action_${SketchColorTheme.CYANOTYPE_STUDIO.id}")
      .assertIsDisplayed()
      .assertIsEnabled()

    // Fonts are directly selectable with no ad unlock gate
    composeTestRule
      .onNodeWithTag("rewards_center_screen_list")
      .performScrollToNode(hasTestTag("rc_font_card_${AppFontStyle.CAVEAT_BRUSH.id}"))
    composeTestRule
      .onNodeWithTag("rc_font_action_${AppFontStyle.CAVEAT_BRUSH.id}")
      .assertIsDisplayed()
      .assertIsEnabled()
  }

  @Test
  fun `reward center blocks Watch Ad and locked themes offline while keeping fonts selectable`() {
    composeTestRule.setContent {
      PocketPdfTheme(darkTheme = false) {
        RewardsCenterScreen(
          balances = RewardBalances(totalCredits = 200, welcomeCreditsGranted = true),
          adLoadState = AdLoadState.FailedToLoad("Offline", isNetworkUnavailable = true),
          isOnline = false,
          activeTheme = SketchColorTheme.SUMI_INK,
          unlockedThemes = setOf(SketchColorTheme.SUMI_INK.id),
          activeFont = AppFontStyle.SKETCH_HAND,
          onWatchAdForCredits = {},
          onSelectOrUnlockTheme = {},
          onSelectFont = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule
      .onNodeWithTag("rewards_center_screen_list")
      .performScrollToNode(hasTestTag("rc_earn_credits_watch_ad_button"))
    composeTestRule.onNodeWithTag("rc_earn_credits_watch_ad_button").assertIsNotEnabled()

    composeTestRule
      .onNodeWithTag("rewards_center_screen_list")
      .performScrollToNode(hasTestTag("rc_theme_card_${SketchColorTheme.BOTANICAL_PRESS.id}"))
    composeTestRule
      .onNodeWithTag("rc_theme_action_${SketchColorTheme.BOTANICAL_PRESS.id}")
      .assertIsNotEnabled()

    composeTestRule
      .onNodeWithTag("rewards_center_screen_list")
      .performScrollToNode(hasTestTag("rc_font_card_${AppFontStyle.STUDIO_TYPEWRITER.id}"))
    composeTestRule
      .onNodeWithTag("rc_font_action_${AppFontStyle.STUDIO_TYPEWRITER.id}")
      .assertIsEnabled()
  }

  @Test
  fun `theme reward unlocks permanently without deducting wallet credits`() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    repository.ensureUnifiedWalletInitialized()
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
        ssvVerified = true,
        ssvTransactionId = "admob_ssv_tx_theme_1",
      )

    val outcome = repository.recordVerifiedReward(themeEvent)
    assertTrue(outcome is RewardGrantOutcome.Granted)
    assertTrue(ThemeFontPrefs.unlockTargetById(context, themeEvent.customTargetId!!))
    assertTrue(SketchColorTheme.NOCTURNE_GOUACHE.id in ThemeFontPrefs.unlockedThemes.value)
    assertEquals(SketchColorTheme.NOCTURNE_GOUACHE, ThemeFontPrefs.activeTheme.value)
    assertEquals(
      CreditCostConfig.WELCOME_CREDITS_AMOUNT,
      repository.balances.first().totalCredits,
    )
  }

  @Test
  fun `zero sdk reward amount is rejected by repository`() = runTest {
    val invalidEvent =
      VerifiedRewardEvent(
        sessionId = "tx-zero",
        sessionNonce = "nonce-zero",
        rewardType = RewardType.UNIFIED_CREDITS,
        adUnitId = AdConfig.OFFICIAL_TEST_REWARDED_AD_UNIT_ID,
        isTestMode = true,
        sdkRewardType = "coins",
        sdkRewardAmount = 0,
        grantedAtEpochMs = 3_000_000L,
      )
    val outcome = repository.recordVerifiedReward(invalidEvent)
    assertTrue(outcome is RewardGrantOutcome.DuplicateRejected)
    assertEquals(0, repository.balances.first().totalCredits)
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
        "1. Local Files & Storage: Imported documents, projects, and reward credits are stored privately on-device. Sensitive user files and session prefs are excluded from cloud backup and device transfer.\n" +
          "2. Optional Cloud AI & Messaging: Online OCR, AI Signature analysis, and AI Font Matching use Firebase AI Logic (Gemini) protected by Firebase App Check (reCAPTCHA Enterprise) only when invoked. Firebase Cloud Messaging delivers update announcements.\n" +
          "3. Permissions & Control: Requests network permissions, AD_ID (for UMP-consented ads), and optional notification permission (POST_NOTIFICATIONS on Android 13+); broad external storage permissions are never requested."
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

  @Test
  fun `daily allowance manager shares single unified wallet across online features and supports idempotent refunds`() =
    runTest {
      val context = ApplicationProvider.getApplicationContext<Context>()
      val allowanceManager = com.example.ads.DailyAllowanceManager(context)
      val initialCredits = allowanceManager.getUnifiedCredits()
      assertTrue(initialCredits >= CreditCostConfig.DEFAULT_OPERATION_COST)

      val opBatch = "test-batch-${System.nanoTime()}"
      val batchRes = allowanceManager.reserveForFeature(CreditFeature.BATCH_OCR, opBatch)
      assertTrue(batchRes is CreditReservationResult.Reserved)
      assertEquals(
        initialCredits - CreditCostConfig.costFor(CreditFeature.BATCH_OCR, context),
        allowanceManager.getUnifiedCredits(),
      )

      val opOcr = "test-ocr-${System.nanoTime()}"
      val ocrRes = allowanceManager.reserveForFeature(CreditFeature.ONLINE_OCR, opOcr)
      assertTrue(ocrRes is CreditReservationResult.Reserved)
      assertEquals(
        initialCredits -
          CreditCostConfig.costFor(CreditFeature.BATCH_OCR, context) -
          CreditCostConfig.costFor(CreditFeature.ONLINE_OCR, context),
        allowanceManager.getUnifiedCredits(),
      )

      assertTrue(allowanceManager.refundForFeature(CreditFeature.ONLINE_OCR, opOcr))
      assertFalse(allowanceManager.refundForFeature(CreditFeature.ONLINE_OCR, opOcr))
      assertEquals(
        initialCredits - CreditCostConfig.costFor(CreditFeature.BATCH_OCR, context),
        allowanceManager.getUnifiedCredits(),
      )
    }

  @Test
  fun `rewarded ad manager grants credits only inside verified reward callback and blocks duplicates or early dismissal`() =
    runTest {
      val context = ApplicationProvider.getApplicationContext<Context>()
      com.example.ads.RewardedAdManager.resetForTesting()
      repository.ensureUnifiedWalletInitialized()
      val initialCredits = repository.getCurrentCredits()

      val manager =
        com.example.ads.RewardedAdManager.getInstance(context) { event ->
          repository.recordVerifiedReward(event) is RewardGrantOutcome.Granted
        }
      manager.setNetworkOverrideForTesting(true)

      try {
        // 1. Early dismissal before onUserEarnedReward -> 0 credits added, DismissedWithoutReward shown
        manager.startTestSessionForVerification(sessionId = "early-1", sessionNonce = "early-n1")
        manager.dismissSessionForTesting()
        assertTrue(manager.displayState.value is com.example.ads.AdDisplayState.DismissedWithoutReward)
        assertEquals(initialCredits, repository.getCurrentCredits())
        manager.clearDisplayState()

        // 2. Offline reward callback -> blocked without crediting wallet
        manager.setNetworkOverrideForTesting(false)
        manager.startTestSessionForVerification(sessionId = "offline-1", sessionNonce = "off-n1")
        manager.dispatchSdkRewardForTesting(sdkRewardType = "coins", sdkRewardAmount = 1)
        assertTrue(manager.displayState.value is com.example.ads.AdDisplayState.FailedToShow)
        assertEquals(initialCredits, repository.getCurrentCredits())
        manager.dismissSessionForTesting()
        manager.clearDisplayState()

        // 3. Valid online reward callback -> grants +50 credits once; duplicate callback blocked
        manager.setNetworkOverrideForTesting(true)
        val sessionId =
          manager.startTestSessionForVerification(sessionId = "valid-1", sessionNonce = "val-n1")
        manager.dispatchSdkRewardForTesting(sdkRewardType = "coins", sdkRewardAmount = 1)
        manager.dispatchSdkRewardForTesting(sdkRewardType = "coins", sdkRewardAmount = 1)
        val deadline = System.currentTimeMillis() + 5_000L
        while (
          manager.displayState.value is com.example.ads.AdDisplayState.Showing &&
            System.currentTimeMillis() < deadline
        ) {
          org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
          Thread.sleep(10)
        }
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()

        assertEquals(
          initialCredits + CreditCostConfig.CREDITS_PER_REWARDED_AD,
          repository.getCurrentCredits(),
        )
        val state = manager.displayState.value
        assertTrue(state is com.example.ads.AdDisplayState.RewardGranted)
        assertEquals(sessionId, (state as com.example.ads.AdDisplayState.RewardGranted).sessionId)

        // Dismissing after reward does NOT overwrite RewardGranted with DismissedWithoutReward
        manager.dismissSessionForTesting()
        assertTrue(manager.displayState.value is com.example.ads.AdDisplayState.RewardGranted)
      } finally {
        manager.setNetworkOverrideForTesting(null)
        com.example.ads.RewardedAdManager.resetForTesting()
      }
    }

  @Test
  fun `rewarded ad manager surfaces consent failure state with retry capability`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    com.example.ads.RewardedAdManager.resetForTesting()
    val manager = com.example.ads.RewardedAdManager.getInstance(context) { true }
    manager.setNetworkOverrideForTesting(true)
    try {
      manager.onConsentError("Network timeout")
      val state = manager.loadState.value
      assertTrue(state is AdLoadState.FailedToLoad)
      assertTrue((state as AdLoadState.FailedToLoad).message.contains("Network timeout"))
    } finally {
      manager.setNetworkOverrideForTesting(null)
      com.example.ads.RewardedAdManager.resetForTesting()
    }
  }

  @Test
  fun `reward center shows unavailable and retry control when ad fill is missing`() {
    var retried = false
    composeTestRule.setContent {
      PocketPdfTheme(darkTheme = false) {
        RewardsCenterScreen(
          balances = RewardBalances(totalCredits = 200, welcomeCreditsGranted = true),
          adLoadState = AdLoadState.Unavailable("No ad inventory is available right now. Please try again in a moment."),
          isOnline = true,
          activeTheme = SketchColorTheme.SUMI_INK,
          unlockedThemes = setOf(SketchColorTheme.SUMI_INK.id),
          activeFont = AppFontStyle.SKETCH_HAND,
          onWatchAdForCredits = {},
          onSelectOrUnlockTheme = {},
          onSelectFont = {},
          onRetryAdLoad = { retried = true },
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule
      .onNodeWithTag("rewards_center_screen_list")
      .performScrollToNode(hasTestTag("rc_earn_credits_retry_button"))
    composeTestRule.onNodeWithTag("rc_earn_credits_status_row").assertIsDisplayed()
    composeTestRule.onNodeWithTag("rc_earn_credits_retry_button").performClick()
    assertTrue(retried)
  }

  @Test
  fun `rewarded ad manager pauses requests during Error code 1 rate limit and respects failure backoff`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    com.example.ads.RewardedAdManager.resetForTesting()
    val manager = com.example.ads.RewardedAdManager.getInstance(context) { true }
    manager.setNetworkOverrideForTesting(true)
    manager.setSdkInitializedForTesting(true)
    try {
      org.robolectric.shadows.ShadowLog.clear()
      // Simulate NO_FILL -> transitions to Unavailable with real code, logs warning (not Error), and enforces backoff
      manager.simulateLoadFailureForTesting(
        errorCode = com.google.android.gms.ads.AdRequest.ERROR_CODE_NO_FILL,
        errorMessage = "No fill.",
      )
      val unavail = manager.loadState.value
      assertTrue(unavail is AdLoadState.Unavailable)
      assertTrue((unavail as AdLoadState.Unavailable).reason.contains("code 3"))
      val noFillErrors =
        org.robolectric.shadows.ShadowLog.getLogsForTag("RewardedAdManager")
          .filter { it.type == android.util.Log.ERROR }
      assertTrue("NO_FILL should not emit Log.e errors", noFillErrors.isEmpty())

      val countBeforeAutoPreload = manager.getLoadRequestCountForTesting()
      manager.preloadRewardedAd(forceRetry = false)
      org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
      assertEquals(countBeforeAutoPreload, manager.getLoadRequestCountForTesting())

      // Simulate Error code 1 "Too many recently failed requests" -> blocks even manual retries for 60s
      manager.simulateLoadFailureForTesting(
        errorCode = com.google.android.gms.ads.AdRequest.ERROR_CODE_INVALID_REQUEST,
        errorMessage = "Error building request URL: Too many recently failed requests for ad unit ID",
      )
      val rateLimitedState = manager.loadState.value
      assertTrue(rateLimitedState is AdLoadState.FailedToLoad)
      assertTrue((rateLimitedState as AdLoadState.FailedToLoad).message.contains("code 1"))

      val countBeforeManualRetry = manager.getLoadRequestCountForTesting()
      manager.preloadRewardedAd(forceRetry = true)
      org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
      assertEquals(countBeforeManualRetry, manager.getLoadRequestCountForTesting())
    } finally {
      manager.setNetworkOverrideForTesting(null)
      com.example.ads.RewardedAdManager.resetForTesting()
    }
  }

  @Test
  fun `reward confirmation dialog disables action while loading and enables retry on error`() {
    var retried = false
    val loadState = androidx.compose.runtime.mutableStateOf<AdLoadState>(AdLoadState.Loading)

    composeTestRule.setContent {
      PocketPdfTheme(darkTheme = false) {
        RewardConfirmationDialog(
          rewardType = RewardType.UNIFIED_CREDITS,
          adLoadState = loadState.value,
          onConfirm = {},
          onNotNow = {},
          onRetryLoad = { retried = true },
          isOnline = true,
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("watch_advertisement_button").assertIsNotEnabled()

    loadState.value =
      AdLoadState.FailedToLoad("No ad inventory is available right now.", isNetworkUnavailable = false)
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("watch_advertisement_button").assertIsEnabled().performClick()
    assertTrue(retried)
  }

  @Test
  fun `production reward events grant on valid SDK callback and still reject duplicates and SSV replays`() = runTest {
    assertFalse(com.example.ads.AdConfig.requireServerSideVerification)
    repository.ensureUnifiedWalletInitialized()
    val startCredits = repository.getCurrentCredits()

    // Zero-amount SDK callback is rejected
    val zeroEvent =
      VerifiedRewardEvent(
        sessionId = "prod-zero-1",
        sessionNonce = "nonce-zero-1",
        rewardType = RewardType.UNIFIED_CREDITS,
        adUnitId = "ca-app-pub-1921514214121911/2538461907",
        isTestMode = false,
        sdkRewardType = "credits",
        sdkRewardAmount = 0,
        grantedAtEpochMs = 4_999_000L,
        ssvVerified = false,
        ssvTransactionId = null,
      )
    assertTrue(repository.recordVerifiedReward(zeroEvent) is RewardGrantOutcome.DuplicateRejected)
    assertEquals(startCredits, repository.getCurrentCredits())

    // Legitimate production client callback grants +50 credits when SSV is optional
    val clientProdEvent =
      zeroEvent.copy(
        sessionId = "prod-client-1",
        sessionNonce = "nonce-client-1",
        sdkRewardAmount = 1,
        grantedAtEpochMs = 5_000_000L,
      )
    assertTrue(repository.recordVerifiedReward(clientProdEvent) is RewardGrantOutcome.Granted)
    assertEquals(startCredits + CreditCostConfig.CREDITS_PER_REWARDED_AD, repository.getCurrentCredits())
    assertEquals(
      "VERIFIED_SDK_CALLBACK",
      repository.transactions.first().first { it.transactionId == "prod-client-1" }.verificationStatus,
    )

    // Replaying the same sessionNonce is rejected
    val replayedNonceEvent = clientProdEvent.copy(sessionId = "prod-client-2")
    assertTrue(repository.recordVerifiedReward(replayedNonceEvent) is RewardGrantOutcome.DuplicateRejected)
    assertEquals(startCredits + CreditCostConfig.CREDITS_PER_REWARDED_AD, repository.getCurrentCredits())

    // Verified SSV event grants credits once with VERIFIED_ADMOB_SSV; replaying transactionId is blocked
    val ssvVerifiedEvent =
      clientProdEvent.copy(
        sessionId = "prod-ssv-1",
        sessionNonce = "nonce-ssv-1",
        ssvVerified = true,
        ssvTransactionId = "admob_ssv_tx_001",
        grantedAtEpochMs = 5_001_000L,
      )
    assertTrue(repository.recordVerifiedReward(ssvVerifiedEvent) is RewardGrantOutcome.Granted)
    assertEquals(startCredits + (CreditCostConfig.CREDITS_PER_REWARDED_AD * 2), repository.getCurrentCredits())
    assertEquals(
      "VERIFIED_ADMOB_SSV",
      repository.transactions.first().first { it.transactionId == "admob_ssv_tx_001" }.verificationStatus,
    )

    val replayedTxEvent =
      ssvVerifiedEvent.copy(
        sessionId = "prod-ssv-2",
        sessionNonce = "nonce-ssv-2",
      )
    assertTrue(repository.recordVerifiedReward(replayedTxEvent) is RewardGrantOutcome.DuplicateRejected)
    assertEquals(startCredits + (CreditCostConfig.CREDITS_PER_REWARDED_AD * 2), repository.getCurrentCredits())
  }

  @Test
  fun `rewarded ad manager enforces SSV fail-closed gating before granting production credits`() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    com.example.ads.RewardedAdManager.resetForTesting()
    repository.ensureUnifiedWalletInitialized()
    val startCredits = repository.getCurrentCredits()

    val manager =
      com.example.ads.RewardedAdManager.getInstance(context) { event ->
        repository.recordVerifiedReward(event) is RewardGrantOutcome.Granted
      }
    manager.setNetworkOverrideForTesting(true)
    manager.setSsvEnforcementOverrideForTesting(true)

    try {
      // 1. Default HttpRewardSsvVerifier with unconfigured/blank SSV URL fails closed
      manager.startTestSessionForVerification(
        sessionId = "ssv-unconf-1",
        sessionNonce = "nonce-unconf-1",
        sessionToken = "a".repeat(64),
      )
      manager.dispatchSdkRewardForTesting(sdkRewardType = "credits", sdkRewardAmount = 1)
      val unconfDeadline = System.currentTimeMillis() + 3_000L
      while (
        manager.displayState.value is com.example.ads.AdDisplayState.Showing &&
          System.currentTimeMillis() < unconfDeadline
      ) {
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        Thread.sleep(10)
      }
      org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
      assertTrue(manager.displayState.value is com.example.ads.AdDisplayState.FailedToShow)
      assertEquals(startCredits, repository.getCurrentCredits())
      manager.dismissSessionForTesting()
      manager.clearDisplayState()

      // 2. Pending / Rejected server claim fails closed with 0 credits granted
      var claimToReturn: RewardSsvClaimResult =
        RewardSsvClaimResult.Pending("Awaiting Google AdMob SSV callback.")
      manager.setSsvVerifierForTesting(
        object : RewardSsvVerifier {
          override suspend fun prepareRewardSession(
            adUnitId: String,
            targetId: String,
          ): RewardSsvSessionResult =
            RewardSsvSessionResult.Prepared(
              sessionId = "rew_test_01",
              sessionNonce = "nonce_test_01",
              sessionToken = "tok_" + "b".repeat(60),
              customData = "pocketpdf.$targetId.nonce_test_01",
            )

          override suspend fun claimVerifiedReward(
            sessionId: String,
            sessionToken: String,
          ): RewardSsvClaimResult = claimToReturn
        }
      )

      manager.startTestSessionForVerification(
        sessionId = "rew_test_01",
        sessionNonce = "nonce_test_01",
        sessionToken = "tok_" + "b".repeat(60),
        expectedSsvTargetId = "UNIFIED_CREDITS",
      )
      manager.dispatchSdkRewardForTesting(sdkRewardType = "credits", sdkRewardAmount = 1)
      val pendDeadline = System.currentTimeMillis() + 3_000L
      while (
        manager.displayState.value is com.example.ads.AdDisplayState.Showing &&
          System.currentTimeMillis() < pendDeadline
      ) {
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        Thread.sleep(10)
      }
      org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
      assertTrue(manager.displayState.value is com.example.ads.AdDisplayState.FailedToShow)
      assertEquals(startCredits, repository.getCurrentCredits())
      manager.dismissSessionForTesting()
      manager.clearDisplayState()

      // 3. Verified server claim grants +50 credits cleanly and records VERIFIED_ADMOB_SSV
      claimToReturn =
        RewardSsvClaimResult.Verified(
          sessionId = "rew_test_02",
          transactionId = "admob_ssv_verified_9001",
          targetId = "UNIFIED_CREDITS",
          creditsGranted = 50,
        )
      manager.startTestSessionForVerification(
        sessionId = "rew_test_02",
        sessionNonce = "nonce_test_02",
        sessionToken = "tok_" + "c".repeat(60),
        expectedSsvTargetId = "UNIFIED_CREDITS",
      )
      manager.dispatchSdkRewardForTesting(sdkRewardType = "credits", sdkRewardAmount = 1)
      val okDeadline = System.currentTimeMillis() + 3_000L
      while (
        manager.displayState.value is com.example.ads.AdDisplayState.Showing &&
          System.currentTimeMillis() < okDeadline
      ) {
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        Thread.sleep(10)
      }
      org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
      val grantedState = manager.displayState.value
      assertTrue(grantedState is com.example.ads.AdDisplayState.RewardGranted)
      assertEquals(
        "admob_ssv_verified_9001",
        (grantedState as com.example.ads.AdDisplayState.RewardGranted).transactionId,
      )
      assertEquals(startCredits + CreditCostConfig.CREDITS_PER_REWARDED_AD, repository.getCurrentCredits())
      val txs = repository.transactions.first()
      assertEquals("VERIFIED_ADMOB_SSV", txs.first().verificationStatus)
      assertEquals("admob_ssv_verified_9001", txs.first().transactionId)
    } finally {
      manager.setSsvEnforcementOverrideForTesting(null)
      manager.setNetworkOverrideForTesting(null)
      com.example.ads.RewardedAdManager.resetForTesting()
    }
  }

  @Test
  fun `rewarded ad manager optional SSV default grants 50 credits without backend dependency`() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    com.example.ads.RewardedAdManager.resetForTesting()
    repository.ensureUnifiedWalletInitialized()
    val startCredits = repository.getCurrentCredits()

    val manager =
      com.example.ads.RewardedAdManager.getInstance(context) { event ->
        repository.recordVerifiedReward(event) is RewardGrantOutcome.Granted
      }
    manager.setNetworkOverrideForTesting(true)
    // Explicitly leave enforcement override null so production default (false) applies
    manager.setSsvEnforcementOverrideForTesting(null)
    manager.setSsvVerifierForTesting(
      object : RewardSsvVerifier {
        override suspend fun prepareRewardSession(
          adUnitId: String,
          targetId: String,
        ): RewardSsvSessionResult =
          RewardSsvSessionResult.NetworkError("SSV backend unavailable")

        override suspend fun claimVerifiedReward(
          sessionId: String,
          sessionToken: String,
        ): RewardSsvClaimResult =
          RewardSsvClaimResult.NetworkError("SSV backend unavailable")
      }
    )

    try {
      assertFalse(com.example.ads.AdConfig.requireServerSideVerification)
      manager.startTestSessionForVerification(
        sessionId = "opt-ssv-1",
        sessionNonce = "nonce-opt-ssv-1",
      )
      // Duplicate reward callbacks on the same session must still grant only once
      manager.dispatchSdkRewardForTesting(sdkRewardType = "credits", sdkRewardAmount = 1)
      manager.dispatchSdkRewardForTesting(sdkRewardType = "credits", sdkRewardAmount = 1)
      val deadline = System.currentTimeMillis() + 3_000L
      while (
        manager.displayState.value is com.example.ads.AdDisplayState.Showing &&
          System.currentTimeMillis() < deadline
      ) {
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        Thread.sleep(10)
      }
      org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
      assertTrue(manager.displayState.value is com.example.ads.AdDisplayState.RewardGranted)
      assertEquals(startCredits + CreditCostConfig.CREDITS_PER_REWARDED_AD, repository.getCurrentCredits())
    } finally {
      manager.setNetworkOverrideForTesting(null)
      com.example.ads.RewardedAdManager.resetForTesting()
    }
  }
}
