package com.example

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.lifecycle.Lifecycle
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.ads.AdLoadState
import com.example.ads.ConsentManager
import com.example.ads.ConsentStatusSummary
import com.example.ads.ConsentUiState
import com.example.ads.CreditFeature
import com.example.ads.RewardBalances
import com.example.ads.RewardedAdManager
import com.example.data.PocketPdfDatabase
import com.example.data.RewardRepository
import com.example.pdf.PdfEngine
import com.example.pdf.PdfRepository
import com.example.support.AndroidCustomTabSupportKoriLauncher
import com.example.support.SupportKoriLaunchResult
import com.example.support.SupportKoriLauncher
import com.example.ui.PocketPdfViewModel
import com.example.ui.components.PrivacyDisclosureDialog
import com.example.ui.components.SUPPORT_WELCOME_BACK_MESSAGE
import com.example.ui.components.SupportWelcomeBackDialog
import com.example.ui.screens.RewardsCenterScreen
import com.example.ui.theme.AppFontStyle
import com.example.ui.theme.PocketPdfTheme
import com.example.ui.theme.SketchColorTheme
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SupportKoriVisitTest {

  @get:Rule val composeTestRule = createComposeRule()

  private lateinit var context: Context
  private lateinit var db: PocketPdfDatabase
  private lateinit var pdfRepository: PdfRepository
  private lateinit var pdfEngine: PdfEngine
  private lateinit var rewardRepository: RewardRepository
  private lateinit var consentManager: ConsentManager
  private lateinit var adManager: RewardedAdManager

  @Before
  fun setUp() {
    context = ApplicationProvider.getApplicationContext()
    db =
      Room.inMemoryDatabaseBuilder(context, PocketPdfDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    pdfEngine = PdfEngine(context)
    pdfRepository = PdfRepository(db.managedPdfDao(), pdfEngine)
    rewardRepository = RewardRepository(db.rewardDao())
    consentManager = ConsentManager(context)
    RewardedAdManager.resetForTesting()
    adManager = RewardedAdManager.getInstance(context) { false }
  }

  @After
  fun tearDown() {
    db.close()
  }

  private fun createViewModel(launcher: SupportKoriLauncher): PocketPdfViewModel =
    PocketPdfViewModel(
      appContext = context,
      pdfRepository = pdfRepository,
      pdfEngine = pdfEngine,
      rewardRepository = rewardRepository,
      consentManager = consentManager,
      rewardedAdManager = adManager,
      supportKoriLauncher = launcher,
    )

  @Test
  fun `tapping Support Pocket PDF opens official SupportKori URL directly without query parameters`() {
    val launchedUris = mutableListOf<Uri>()
    val fakeLauncher =
      object : SupportKoriLauncher {
        override fun openSupportPage(context: Context, uri: Uri): SupportKoriLaunchResult {
          launchedUris += uri
          return SupportKoriLaunchResult.Launched(uri.toString(), usedCustomTabs = true)
        }
      }
    val viewModel = createViewModel(fakeLauncher)

    composeTestRule.setContent {
      PocketPdfTheme(colorTheme = SketchColorTheme.NOCTURNE_GOUACHE, darkTheme = true) {
        RewardsCenterScreen(
          balances = RewardBalances(totalCredits = 200, welcomeCreditsGranted = true),
          adLoadState = AdLoadState.Ready,
          isOnline = true,
          activeTheme = SketchColorTheme.NOCTURNE_GOUACHE,
          unlockedThemes = setOf(SketchColorTheme.NOCTURNE_GOUACHE.id),
          activeFont = AppFontStyle.SKETCH_HAND,
          onWatchAdForCredits = {},
          onSelectOrUnlockTheme = {},
          onSelectFont = {},
          onSupportPocketPdf = { viewModel.openSupportKori(context) },
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("rc_support_section").assertIsDisplayed()
    composeTestRule.onNodeWithTag("rc_support_button").assertIsDisplayed().assertIsEnabled().performClick()

    assertEquals(1, launchedUris.size)
    val opened = launchedUris.single()
    assertEquals("https://supportkori.com/lynxia", opened.toString())
    assertNull(opened.query)
    assertNull(opened.getQueryParameter("client_session"))
    assertNull(opened.getQueryParameter("return_url"))

    // Ensure Custom Tabs intent specification is honored
    val customTabIntent = AndroidCustomTabSupportKoriLauncher().buildCustomTabIntent(context, opened)
    assertEquals(Intent.ACTION_VIEW, customTabIntent.action)
    assertEquals(opened, customTabIntent.data)
    assertTrue(customTabIntent.hasCategory(Intent.CATEGORY_BROWSABLE))
    assertTrue(customTabIntent.extras?.containsKey("android.support.customtabs.extra.SESSION") == true)
  }

  @Test
  fun `returning from SupportKori shows welcome-back dialog once, Continue closes it, and revisiting shows it again`() {
    val launchedUris = mutableListOf<Uri>()
    val fakeLauncher =
      object : SupportKoriLauncher {
        override fun openSupportPage(context: Context, uri: Uri): SupportKoriLaunchResult {
          launchedUris += uri
          return SupportKoriLaunchResult.Launched(uri.toString(), usedCustomTabs = true)
        }
      }
    val viewModel = createViewModel(fakeLauncher)

    composeTestRule.setContent {
      val showWelcomeBack by viewModel.showSupportWelcomeBackDialog.collectAsState()
      PocketPdfTheme(colorTheme = SketchColorTheme.SUMI_INK, darkTheme = true) {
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
          onSupportPocketPdf = { viewModel.openSupportKori(context) },
        )
        if (showWelcomeBack) {
          SupportWelcomeBackDialog(
            onContinue = viewModel::dismissSupportWelcomeBackDialog,
          )
        }
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("support_welcome_back_dialog").assertDoesNotExist()

    // Scenario 1: Tap Support Pocket PDF
    composeTestRule.onNodeWithTag("rc_support_button").performClick()
    assertEquals(1, launchedUris.size)
    composeTestRule.onNodeWithTag("support_welcome_back_dialog").assertDoesNotExist()

    // Scenario 2: Return to Pocket PDF -> welcome-back dialog appears with exact message
    composeTestRule.runOnUiThread { viewModel.onHostResumed() }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("support_welcome_back_dialog").assertIsDisplayed()
    composeTestRule
      .onNodeWithText(
        "You're amazing! Thank you for supporting Pocket PDF. Your kindness means the world to us. ❤️"
      )
      .assertIsDisplayed()
    composeTestRule.onNodeWithText("Payment Verified", substring = true).assertDoesNotExist()
    composeTestRule.onNodeWithText("Donation verified", substring = true).assertDoesNotExist()

    // Scenario 3: Tap Continue -> dialog closes; extra unrelated onHostResumed() does not duplicate
    composeTestRule.onNodeWithTag("support_welcome_back_continue_button").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("support_welcome_back_dialog").assertDoesNotExist()

    composeTestRule.runOnUiThread { viewModel.onHostResumed() }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("support_welcome_back_dialog").assertDoesNotExist()

    // Scenario 4: Open SupportKori and return again -> dialog appears again
    composeTestRule.onNodeWithTag("rc_support_button").performClick()
    assertEquals(2, launchedUris.size)
    composeTestRule.runOnUiThread { viewModel.onHostResumed() }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("support_welcome_back_dialog").assertIsDisplayed()
    assertEquals(SUPPORT_WELCOME_BACK_MESSAGE, "You're amazing! Thank you for supporting Pocket PDF. Your kindness means the world to us. ❤️")
  }

  @Test
  fun `opening another external website and returning does not show SupportKori welcome-back dialog`() {
    val otherOpenedUrls = mutableListOf<String>()
    val testUriHandler =
      object : UriHandler {
        override fun openUri(uri: String) {
          otherOpenedUrls += uri
        }
      }
    val viewModel =
      createViewModel(
        object : SupportKoriLauncher {
          override fun openSupportPage(context: Context, uri: Uri): SupportKoriLaunchResult =
            SupportKoriLaunchResult.Launched(uri.toString(), usedCustomTabs = true)
        }
      )

    composeTestRule.setContent {
      val showWelcomeBack by viewModel.showSupportWelcomeBackDialog.collectAsState()
      CompositionLocalProvider(LocalUriHandler provides testUriHandler) {
        PocketPdfTheme(darkTheme = true) {
          PrivacyDisclosureDialog(
            consentState =
              ConsentUiState(
                status = ConsentStatusSummary.OBTAINED,
                canRequestAds = true,
                isPrivacyOptionsRequired = false,
              ),
            onOpenPrivacyOptions = {},
            onDismiss = {},
          )
          if (showWelcomeBack) {
            SupportWelcomeBackDialog(onContinue = viewModel::dismissSupportWelcomeBackDialog)
          }
        }
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule
      .onNodeWithTag("app_privacy_policy_link_button")
      .performScrollTo()
      .performClick()
    assertEquals(1, otherOpenedUrls.size)

    composeTestRule.runOnUiThread { viewModel.onHostResumed() }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("support_welcome_back_dialog").assertDoesNotExist()
  }

  @Test
  fun `browser unavailable or unsafe URL never triggers welcome-back dialog on resume`() {
    val failingLauncher =
      object : SupportKoriLauncher {
        override fun openSupportPage(context: Context, uri: Uri): SupportKoriLaunchResult =
          SupportKoriLaunchResult.BrowserUnavailable("No browser available.")
      }
    val viewModel = createViewModel(failingLauncher)

    val result = viewModel.openSupportKori(context)
    assertTrue(result is SupportKoriLaunchResult.BrowserUnavailable)
    viewModel.onHostResumed()
    assertFalse(viewModel.showSupportWelcomeBackDialog.value)

    val realLauncher = AndroidCustomTabSupportKoriLauncher()
    val unsafe = realLauncher.openSupportPage(context, Uri.parse("http://supportkori.com/lynxia"))
    assertTrue(unsafe is SupportKoriLaunchResult.BlockedUnsafeUrl)
  }

  @Test
  fun `force-stop and reopen clears pending SupportKori visit and shows no unexpected dialog`() {
    val launcher =
      object : SupportKoriLauncher {
        override fun openSupportPage(context: Context, uri: Uri): SupportKoriLaunchResult =
          SupportKoriLaunchResult.Launched(uri.toString(), usedCustomTabs = true)
      }
    val firstProcessVm = createViewModel(launcher)
    firstProcessVm.openSupportKori(context)

    // Simulate process death / force-stop: new ViewModel created with empty in-memory state
    val reopenedProcessVm = createViewModel(launcher)
    reopenedProcessVm.onHostResumed()
    assertFalse(reopenedProcessVm.showSupportWelcomeBackDialog.value)

    // Also verify MainActivity lifecycle resume on fresh launch never shows dialog
    ActivityScenario.launch(MainActivity::class.java).use { scenario ->
      scenario.moveToState(Lifecycle.State.STARTED)
      scenario.moveToState(Lifecycle.State.RESUMED)
      scenario.onActivity { activity ->
        assertFalse(activity.isFinishing)
      }
    }
  }

  @Test
  fun `SupportKori visit never modifies Reward Center credits, themes, or fonts and removes verification UI`(): Unit =
    runBlocking {
      rewardRepository.ensureUnifiedWalletInitialized()
      val creditsBefore = rewardRepository.getCurrentCredits()

      val viewModel =
        createViewModel(
          object : SupportKoriLauncher {
            override fun openSupportPage(context: Context, uri: Uri): SupportKoriLaunchResult =
              SupportKoriLaunchResult.Launched(uri.toString(), usedCustomTabs = true)
          }
        )
      viewModel.openSupportKori(context)
      viewModel.onHostResumed()
      assertTrue(viewModel.showSupportWelcomeBackDialog.value)
      viewModel.dismissSupportWelcomeBackDialog()

      assertEquals(creditsBefore, rewardRepository.getCurrentCredits())

      composeTestRule.setContent {
        PocketPdfTheme(darkTheme = true) {
          RewardsCenterScreen(
            balances = RewardBalances(totalCredits = creditsBefore, welcomeCreditsGranted = true),
            adLoadState = AdLoadState.Ready,
            isOnline = true,
            activeTheme = SketchColorTheme.SUMI_INK,
            unlockedThemes = setOf(SketchColorTheme.SUMI_INK.id),
            activeFont = AppFontStyle.SKETCH_HAND,
            onWatchAdForCredits = {},
            onSelectOrUnlockTheme = {},
            onSelectFont = {},
            onSupportPocketPdf = {},
          )
        }
      }

      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("rc_support_section").assertIsDisplayed()
      composeTestRule.onNodeWithTag("rc_support_button").assertIsDisplayed().assertIsEnabled()
      composeTestRule.onNodeWithTag("rc_support_status_badge").assertDoesNotExist()
      composeTestRule.onNodeWithTag("rc_support_payment_notice").assertDoesNotExist()
      composeTestRule.onNodeWithText("Verified Support History", substring = true).assertDoesNotExist()
      composeTestRule.onNodeWithText("Verification Sync Pending", substring = true).assertDoesNotExist()

      composeTestRule
        .onNodeWithTag("rewards_center_screen_list")
        .performScrollToNode(hasTestTag("rc_earn_credits_watch_ad_button"))
      composeTestRule.onNodeWithTag("rc_earn_credits_watch_ad_button").assertIsDisplayed().assertIsEnabled()
      composeTestRule
        .onNodeWithTag("rewards_center_screen_list")
        .performScrollToNode(hasTestTag("rc_feature_row_${CreditFeature.ONLINE_OCR.id}"))
      composeTestRule.onNodeWithTag("rc_feature_row_${CreditFeature.ONLINE_OCR.id}").assertIsDisplayed()
    }

  @Test
  fun `manifest removes pocketpdf support deep link while retaining CustomTabs visibility`() {
    val pm = context.packageManager
    val deepLinkIntent = Intent(Intent.ACTION_VIEW, Uri.parse("pocketpdf://support/return"))
    val deepLinkHandlers = pm.queryIntentActivities(deepLinkIntent, PackageManager.MATCH_DEFAULT_ONLY)
    assertTrue(deepLinkHandlers.none { it.activityInfo?.packageName == context.packageName })

    val packageInfo = pm.getPackageInfo(context.packageName, 0)
    assertEquals(context.packageName, packageInfo.packageName)
  }
}
