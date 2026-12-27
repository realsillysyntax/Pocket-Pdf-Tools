package com.example

import android.Manifest
import android.app.Activity
import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.pm.ResolveInfo
import android.os.Bundle
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.ads.ConsentManager
import com.example.ads.RewardedAdManager
import com.example.data.PocketPdfDatabase
import com.example.data.RewardRepository
import com.example.engagement.ActiveEngagementDialog
import com.example.engagement.DefaultPdfHandlerChecker
import com.example.engagement.DefaultPdfHandlerHelper
import com.example.engagement.EngagementFrequencyStore
import com.example.engagement.InAppReviewGateway
import com.example.engagement.PlayStoreListingHelper
import com.example.engagement.ReviewLaunchOutcome
import com.example.notifications.NotificationPreferencesStore
import com.example.notifications.SmartNotificationManager
import com.example.pdf.PdfEngine
import com.example.pdf.PdfRepository
import com.example.permissions.PermissionsManager
import com.example.storage.StorageAccessManager
import com.example.ui.PocketPdfViewModel
import com.example.ui.ToolResultModal
import com.example.ui.components.DefaultPdfReaderInvitationDialog
import com.example.ui.components.PlayStoreReviewFallbackDialog
import com.example.ui.components.SettingsAndLanguageDialog
import com.example.ui.components.SmartReviewInvitationDialog
import com.example.ui.theme.PocketPdfTheme
import com.example.ui.theme.SketchColorTheme
import kotlinx.coroutines.Dispatchers
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DefaultReaderAndReviewEngagementTest {

  @get:Rule val composeTestRule = createComposeRule()

  private lateinit var context: Context
  private lateinit var db: PocketPdfDatabase
  private lateinit var engagementStore: EngagementFrequencyStore
  private lateinit var notifPrefsStore: NotificationPreferencesStore

  private fun clearFileProviderCacheForTests() {
    runCatching {
      val sCacheField = androidx.core.content.FileProvider::class.java.getDeclaredField("sCache")
      sCacheField.isAccessible = true
      (sCacheField.get(null) as? MutableMap<*, *>)?.clear()
    }
  }

  @Before
  fun setUp() {
    clearFileProviderCacheForTests()
    context = ApplicationProvider.getApplicationContext()
    context.getSharedPreferences("pocket_pdf_prefs", Context.MODE_PRIVATE).edit().clear().commit()
    (context.applicationContext as? PocketPdfApplication)?.engagementFrequencyStore?.resetForTests()
    engagementStore = EngagementFrequencyStore(context)
    engagementStore.resetForTests()
    notifPrefsStore = NotificationPreferencesStore(context)
    notifPrefsStore.resetForTests()
    db =
      Room.inMemoryDatabaseBuilder(context, PocketPdfDatabase::class.java)
        .allowMainThreadQueries()
        .build()
  }

  @After
  fun tearDown() {
    db.close()
    engagementStore.resetForTests()
    (context.applicationContext as? PocketPdfApplication)?.engagementFrequencyStore?.resetForTests()
    notifPrefsStore.resetForTests()
    context.getSharedPreferences("pocket_pdf_prefs", Context.MODE_PRIVATE).edit().clear().commit()
    clearFileProviderCacheForTests()
  }

  private class FakeDefaultPdfChecker(
    var defaultConfirmed: Boolean = false,
  ) : DefaultPdfHandlerChecker {
    var createdIntentsCount = 0

    override fun resolveDefaultPdfHandlerPackage(context: Context): String? =
      if (defaultConfirmed) context.packageName else "android"

    override fun isPocketPdfDefaultPdfHandler(context: Context): Boolean = defaultConfirmed

    override fun createSelectionFlowIntent(context: Context): Intent {
      createdIntentsCount++
      return DefaultPdfHandlerHelper.buildPdfViewIntent(
        android.net.Uri.parse("content://${context.packageName}.fileprovider/shared/${DefaultPdfHandlerHelper.SAMPLE_PDF_FILENAME}")
      ).apply {
        putExtra(DefaultPdfHandlerHelper.EXTRA_DEFAULT_CHECK_FLOW, true)
      }
    }
  }

  private class FakeReviewGateway(
    var nextOutcome: ReviewLaunchOutcome = ReviewLaunchOutcome.FlowCompleted,
  ) : InAppReviewGateway {
    var launchCalls = 0

    override fun launchInAppReview(activity: Activity, onComplete: (ReviewLaunchOutcome) -> Unit) {
      launchCalls++
      onComplete(nextOutcome)
    }
  }

  private fun buildViewModel(
    markOnboardingDone: Boolean = true,
    markNotificationFlowDone: Boolean = true,
    sdkInt: Int = 33,
    defaultChecker: DefaultPdfHandlerChecker = FakeDefaultPdfChecker(defaultConfirmed = false),
    reviewGateway: InAppReviewGateway = FakeReviewGateway(),
    store: EngagementFrequencyStore = engagementStore,
  ): PocketPdfViewModel {
    if (markOnboardingDone) {
      context
        .getSharedPreferences("pocket_pdf_prefs", Context.MODE_PRIVATE)
        .edit()
        .putBoolean("onboarding_completed_v3", true)
        .commit()
    }
    if (markNotificationFlowDone) {
      notifPrefsStore.recordExplanationShown()
    }
    val notifManager =
      SmartNotificationManager(
        context = context,
        notificationDao = db.appNotificationDao(),
        preferencesStore = notifPrefsStore,
        ioDispatcher = Dispatchers.Unconfined,
        sdkIntProvider = { sdkInt },
      )
    val storageManager = StorageAccessManager(context)
    val permissionsManager = PermissionsManager(context, storageManager, notifManager) { sdkInt }
    val pdfEngine = PdfEngine(context)
    return PocketPdfViewModel(
      appContext = context,
      pdfRepository = PdfRepository(db.managedPdfDao(), pdfEngine),
      pdfEngine = pdfEngine,
      rewardRepository = RewardRepository(db.rewardDao()),
      consentManager = ConsentManager(context),
      rewardedAdManager = RewardedAdManager.getInstance(context) { true },
      notificationManager = notifManager,
      storageAccessManager = storageManager,
      permissionsManager = permissionsManager,
      engagementStore = store,
      defaultPdfHandlerChecker = defaultChecker,
      inAppReviewGateway = reviewGateway,
    )
  }

  @Test
  fun `first-time default-reader invitation appears only after notification flow is dismissed or completed`() {
    val shadowApp = Shadows.shadowOf(context.applicationContext as Application)
    shadowApp.denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
    val fakeChecker = FakeDefaultPdfChecker(defaultConfirmed = false)
    val vm =
      buildViewModel(
        markOnboardingDone = false,
        markNotificationFlowDone = false,
        sdkInt = 33,
        defaultChecker = fakeChecker,
      )

    // Still on onboarding -> neither notification permission nor default-reader dialog shows
    assertTrue(vm.showOnboarding.value)
    assertEquals(ActiveEngagementDialog.NONE, vm.activeEngagementDialog.value)

    // Complete onboarding -> Notification permission prompt shows FIRST (never overlapped)
    vm.dismissOnboarding()
    assertTrue(vm.showNotificationPermissionPrompt.value)
    assertEquals(ActiveEngagementDialog.NONE, vm.activeEngagementDialog.value)

    // Tapping "Enable Notifications" launches OS dialog (do NOT show default reader underneath OS dialog)
    vm.dismissNotificationPermissionPrompt(userDeclined = false)
    assertFalse(vm.showNotificationPermissionPrompt.value)
    assertEquals(ActiveEngagementDialog.NONE, vm.activeEngagementDialog.value)

    // After system permission result completes -> Default PDF Reader invitation displays cleanly
    vm.onSystemNotificationPermissionResult(granted = true, shouldShowRationale = false)
    assertEquals(ActiveEngagementDialog.DEFAULT_PDF_READER, vm.activeEngagementDialog.value)
    assertEquals(1, engagementStore.state.value.defaultReaderPromptCount)
  }

  @Test
  fun `first-time default-reader invitation also appears cleanly when notification explanation is dismissed with Not Now`() {
    val shadowApp = Shadows.shadowOf(context.applicationContext as Application)
    shadowApp.denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
    val vm =
      buildViewModel(
        markOnboardingDone = false,
        markNotificationFlowDone = false,
        sdkInt = 33,
      )

    vm.dismissOnboarding()
    assertTrue(vm.showNotificationPermissionPrompt.value)

    vm.dismissNotificationPermissionPrompt(userDeclined = true)
    assertFalse(vm.showNotificationPermissionPrompt.value)
    assertEquals(ActiveEngagementDialog.DEFAULT_PDF_READER, vm.activeEngagementDialog.value)
  }

  @Test
  fun `default PDF handler already selected suppresses default-reader invitation permanently and verifies PackageManager helper`() {
    val shadowPm = Shadows.shadowOf(context.packageManager)
    val probeIntent =
      DefaultPdfHandlerHelper.buildPdfViewIntent(
        android.net.Uri.parse("content://${context.packageName}.fileprovider/shared/${DefaultPdfHandlerHelper.SAMPLE_PDF_FILENAME}")
      )
    val ownResolveInfo =
      ResolveInfo().apply {
        activityInfo =
          ActivityInfo().apply {
            packageName = context.packageName
            name = MainActivity::class.java.name
          }
      }
    @Suppress("DEPRECATION")
    shadowPm.addResolveInfoForIntent(probeIntent, ownResolveInfo)
    assertTrue(DefaultPdfHandlerHelper.isPocketPdfDefaultPdfHandler(context))

    val shadowApp = Shadows.shadowOf(context.applicationContext as Application)
    shadowApp.denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
    val fakeChecker = FakeDefaultPdfChecker(defaultConfirmed = true)
    val vm =
      buildViewModel(
        markOnboardingDone = false,
        markNotificationFlowDone = false,
        sdkInt = 33,
        defaultChecker = fakeChecker,
      )

    assertTrue(vm.isPocketPdfDefaultReader.value)
    vm.dismissOnboarding()
    vm.dismissNotificationPermissionPrompt(userDeclined = true)

    // Never shows default reader invitation when Android confirms Pocket PDF is already default
    assertEquals(ActiveEngagementDialog.NONE, vm.activeEngagementDialog.value)
    assertEquals(0, engagementStore.state.value.defaultReaderPromptCount)
    assertFalse(engagementStore.state.value.isDefaultReaderInvitationRelevant(true))
  }

  @Test
  fun `user declines default selection launches supported flow, never claims default without Android confirmation, and shows no error`() {
    val fakeChecker = FakeDefaultPdfChecker(defaultConfirmed = false)
    val vm = buildViewModel(defaultChecker = fakeChecker)

    // Launch selection flow via Make Default
    val selectionIntent = vm.requestDefaultPdfSelectionIntent(fromInvitationDialog = true)
    assertNotNull(selectionIntent)
    assertEquals(Intent.ACTION_VIEW, selectionIntent?.action)
    assertEquals("application/pdf", selectionIntent?.type)
    assertEquals(ActiveEngagementDialog.NONE, vm.activeEngagementDialog.value)

    // User cancels / selects another app ("Just Once") -> checker still reports NOT default
    vm.onDefaultPdfSelectionFlowReturned()
    assertFalse(vm.isPocketPdfDefaultReader.value)
    assertFalse(vm.engagementState.value.defaultReaderConfirmedBySystem)
    assertTrue(vm.engagementState.value.defaultReaderUserDeclinedAtLeastOnce)
    assertNull(vm.statusBanner.value) // No error or fake "default set" claim

    // If user returns later after actually confirming "Always" in Android, status updates accurately
    fakeChecker.defaultConfirmed = true
    assertNull(vm.requestDefaultPdfSelectionIntent(fromInvitationDialog = false))
    assertTrue(vm.isPocketPdfDefaultReader.value)
    assertTrue(vm.engagementState.value.defaultReaderConfirmedBySystem)
  }

  @Test
  fun `default reader repeat frequency enforces 50 genuine app launches, task completion, same-session limit, and permanent dismissal`() {
    val fakeChecker = FakeDefaultPdfChecker(defaultConfirmed = false)

    // Launch 1: user sees Review or Default? Pre-mark review accepted so we isolate Default Reader repeat cadence.
    engagementStore.recordReviewRateAccepted()
    val vm1 = buildViewModel(defaultChecker = fakeChecker)
    vm1.onHostCreated(isInitialCreation = true)
    vm1.onMeaningfulTaskCompleted()
    assertEquals(ActiveEngagementDialog.DEFAULT_PDF_READER, vm1.activeEngagementDialog.value)
    vm1.onDefaultPdfReaderMaybeLater()
    assertEquals(ActiveEngagementDialog.NONE, vm1.activeEngagementDialog.value)

    // Same session -> additional tasks do NOT re-show prompt
    vm1.onMeaningfulTaskCompleted()
    assertEquals(ActiveEngagementDialog.NONE, vm1.activeEngagementDialog.value)

    // Simulate 49 genuine app launches -> still suppressed even after task completion
    repeat(49) {
      val vm = buildViewModel(defaultChecker = fakeChecker)
      vm.onHostCreated(isInitialCreation = true)
      vm.onMeaningfulTaskCompleted()
      assertEquals(ActiveEngagementDialog.NONE, vm.activeEngagementDialog.value)
    }
    assertEquals(50, engagementStore.state.value.genuineAppLaunchCount)

    // Launch 51 (50 genuine launches since launch 1 prompt):
    val vm51 = buildViewModel(defaultChecker = fakeChecker)
    vm51.onHostCreated(isInitialCreation = true)
    // Does NOT interrupt before task completion
    assertEquals(ActiveEngagementDialog.NONE, vm51.activeEngagementDialog.value)
    // Shows once a meaningful task completes
    vm51.onMeaningfulTaskCompleted()
    assertEquals(ActiveEngagementDialog.DEFAULT_PDF_READER, vm51.activeEngagementDialog.value)

    // User taps Don't Ask Again -> persisted permanently even after 60 more launches
    vm51.onDefaultPdfReaderDontAskAgain()
    assertTrue(engagementStore.state.value.defaultReaderDismissedForever)
    repeat(60) { engagementStore.recordGenuineAppLaunch() }
    val vmFuture = buildViewModel(defaultChecker = fakeChecker)
    vmFuture.onHostCreated(isInitialCreation = true)
    vmFuture.onMeaningfulTaskCompleted()
    assertEquals(ActiveEngagementDialog.NONE, vmFuture.activeEngagementDialog.value)
  }

  @Test
  fun `first successful meaningful task triggers Smart Review when not blocked by onboarding or permission dialogs`() {
    val vm = buildViewModel(markOnboardingDone = true, markNotificationFlowDone = true)
    vm.onHostCreated(isInitialCreation = true)
    assertEquals(ActiveEngagementDialog.NONE, vm.activeEngagementDialog.value)
    assertFalse(vm.engagementState.value.hasCompletedFirstMeaningfulTask)

    vm.onMeaningfulTaskCompleted()
    assertTrue(vm.engagementState.value.hasCompletedFirstMeaningfulTask)
    assertEquals(ActiveEngagementDialog.SMART_REVIEW, vm.activeEngagementDialog.value)
    assertEquals(1, vm.engagementState.value.reviewPromptCount)
  }

  @Test
  fun `review Maybe Later respects 50 genuine launches and Never Ask Again persists across restarts`() {
    val vm1 = buildViewModel()
    vm1.onHostCreated(isInitialCreation = true)
    vm1.onMeaningfulTaskCompleted()
    assertEquals(ActiveEngagementDialog.SMART_REVIEW, vm1.activeEngagementDialog.value)
    vm1.onReviewMaybeLater()
    assertEquals(ActiveEngagementDialog.NONE, vm1.activeEngagementDialog.value)

    // 49 genuine launches later: still blocked
    repeat(49) { engagementStore.recordGenuineAppLaunch() }
    assertFalse(engagementStore.shouldOfferReviewAfterTask())

    // 50th genuine launch after dismissal: eligible again on task completion
    engagementStore.recordGenuineAppLaunch()
    assertTrue(engagementStore.shouldOfferReviewAfterTask())
    val vm51 = buildViewModel()
    vm51.onHostCreated(isInitialCreation = true)
    vm51.onMeaningfulTaskCompleted()
    assertEquals(ActiveEngagementDialog.SMART_REVIEW, vm51.activeEngagementDialog.value)

    // Tap Never Ask Again -> new store/VM instance still stays opted out permanently
    vm51.onReviewNeverAskAgain()
    val freshStoreAfterRestart = EngagementFrequencyStore(context)
    assertTrue(freshStoreAfterRestart.state.value.reviewNeverAskAgain)
    repeat(100) { freshStoreAfterRestart.recordGenuineAppLaunch() }
    assertFalse(freshStoreAfterRestart.shouldOfferReviewAfterTask())
  }

  @Test
  fun `Play In-App Review API completion never claims submission and failure offers Play Store fallback`() {
    val activity = Robolectric.buildActivity(Activity::class.java).setup().get()

    // 1. Failure -> fallback dialog
    val failingGateway =
      FakeReviewGateway(nextOutcome = ReviewLaunchOutcome.ApiUnavailable("Play Store missing"))
    val vmFail = buildViewModel(reviewGateway = failingGateway)
    vmFail.onHostCreated(isInitialCreation = true)
    vmFail.onMeaningfulTaskCompleted()
    assertEquals(ActiveEngagementDialog.SMART_REVIEW, vmFail.activeEngagementDialog.value)

    vmFail.onRatePocketPdfSelected(activity)
    assertEquals(1, failingGateway.launchCalls)
    assertTrue(vmFail.engagementState.value.reviewAcceptedOrAttempted)
    assertEquals(ActiveEngagementDialog.PLAY_STORE_REVIEW_FALLBACK, vmFail.activeEngagementDialog.value)
    assertNull(vmFail.statusBanner.value)

    val marketIntent = PlayStoreListingHelper.buildMarketIntent(context)
    assertEquals("market://details?id=${context.packageName}", marketIntent.data.toString())
    val webIntent = PlayStoreListingHelper.buildWebListingIntent(context)
    assertEquals(
      "https://play.google.com/store/apps/details?id=${context.packageName}",
      webIntent.data.toString(),
    )

    // 2. Success -> flow completes silently without fake "Review submitted" claim and stops re-prompting
    engagementStore.resetForTests()
    val successGateway = FakeReviewGateway(nextOutcome = ReviewLaunchOutcome.FlowCompleted)
    val vmSuccess = buildViewModel(reviewGateway = successGateway)
    vmSuccess.onHostCreated(isInitialCreation = true)
    vmSuccess.onMeaningfulTaskCompleted()
    vmSuccess.onRatePocketPdfSelected(activity)
    assertEquals(1, successGateway.launchCalls)
    assertEquals(ActiveEngagementDialog.NONE, vmSuccess.activeEngagementDialog.value)
    assertNull(vmSuccess.statusBanner.value)
    repeat(60) { engagementStore.recordGenuineAppLaunch() }
    assertFalse(engagementStore.shouldOfferReviewAfterTask())
  }

  @Test
  fun `app restart increments genuine launches while Activity configuration change recreate does not`() {
    val appStore = (context.applicationContext as PocketPdfApplication).engagementFrequencyStore

    // Controller 1 (First genuine app launch)
    val controller1 = Robolectric.buildActivity(MainActivity::class.java)
    try {
      controller1.create(null).start().resume()
      Shadows.shadowOf(Looper.getMainLooper()).idle()
      assertEquals(1, appStore.state.value.genuineAppLaunchCount)
      assertEquals(1, EngagementFrequencyStore(context).state.value.genuineAppLaunchCount)

      // Recreate Activity (simulates rotation / configuration change with savedInstanceState != null & same VM)
      controller1.recreate()
      Shadows.shadowOf(Looper.getMainLooper()).idle()
      assertEquals(1, appStore.state.value.genuineAppLaunchCount)
    } finally {
      runCatching { controller1.pause().stop().destroy() }
    }

    // Also verify ViewModel guard directly against synthetic non-initial recreation & Bundle restore
    val vm = buildViewModel(store = appStore)
    vm.onHostCreated(isInitialCreation = true)
    assertEquals(2, appStore.state.value.genuineAppLaunchCount)
    vm.onHostCreated(isInitialCreation = false)
    vm.onHostCreated(isInitialCreation = true) // Same ViewModel session still only counts once
    assertEquals(2, appStore.state.value.genuineAppLaunchCount)

    // Genuine restart (fresh process/ViewModel + savedInstanceState == null)
    val controller2 = Robolectric.buildActivity(MainActivity::class.java)
    try {
      controller2.create(null).start().resume()
      Shadows.shadowOf(Looper.getMainLooper()).idle()
      assertEquals(3, appStore.state.value.genuineAppLaunchCount)
      assertEquals(3, EngagementFrequencyStore(context).state.value.genuineAppLaunchCount)
    } finally {
      runCatching { controller2.pause().stop().destroy() }
    }
  }

  @Test
  fun `no overlapping dialogs with notification permission, tool result modal, or between review and default reader`() {
    val vm = buildViewModel(markOnboardingDone = true, markNotificationFlowDone = true)
    vm.onHostCreated(isInitialCreation = true)

    // Seed an active ToolResultModal via conversion/OCR output state
    vm.run {
      // Simulate ViewModel holding an active modal via reflection-free path: run image/text or check dismissal
      val field = PocketPdfViewModel::class.java.getDeclaredField("_toolResultModal")
      field.isAccessible = true
      @Suppress("UNCHECKED_CAST")
      val flow = field.get(this) as kotlinx.coroutines.flow.MutableStateFlow<ToolResultModal?>
      flow.value = ToolResultModal.TextOutput("OCR Result", "Sample text")
    }

    // Completing task while ToolResultModal is visible MUST NOT overlap an engagement dialog
    vm.onMeaningfulTaskCompleted()
    assertEquals(ActiveEngagementDialog.NONE, vm.activeEngagementDialog.value)

    // Dismissing ToolResultModal cleanly evaluates pending engagement -> displays SMART_REVIEW alone
    vm.dismissToolResultModal()
    assertEquals(ActiveEngagementDialog.SMART_REVIEW, vm.activeEngagementDialog.value)

    // Dismiss SMART_REVIEW -> DEFAULT_PDF_READER does NOT immediately stack in the same session
    vm.onReviewMaybeLater()
    vm.onMeaningfulTaskCompleted()
    assertEquals(ActiveEngagementDialog.NONE, vm.activeEngagementDialog.value)
  }

  @Test
  fun `engagement dialogs and settings row render cleanly in light and dark themes with required buttons`() {
    var stage by mutableIntStateOf(0)
    var madeDefault = false
    var maybeLaterDefault = false
    var neverDefault = false
    var rated = false
    var maybeLaterReview = false
    var neverReview = false
    var openedStore = false
    var settingsDefaultClicked = false

    composeTestRule.setContent {
      when (stage) {
        0 ->
          PocketPdfTheme(darkTheme = true, colorTheme = SketchColorTheme.SUMI_INK) {
            DefaultPdfReaderInvitationDialog(
              onMakeDefault = { madeDefault = true },
              onMaybeLater = { maybeLaterDefault = true },
              onDontAskAgain = { neverDefault = true },
            )
          }
        1 ->
          PocketPdfTheme(darkTheme = false, colorTheme = SketchColorTheme.SUMI_INK) {
            SmartReviewInvitationDialog(
              onRatePocketPdf = { rated = true },
              onMaybeLater = { maybeLaterReview = true },
              onNeverAskAgain = { neverReview = true },
            )
          }
        2 ->
          PocketPdfTheme(darkTheme = false, colorTheme = SketchColorTheme.SUMI_INK) {
            PlayStoreReviewFallbackDialog(
              onOpenPlayStore = { openedStore = true },
              onDismiss = {},
            )
          }
        else ->
          PocketPdfTheme(darkTheme = false, colorTheme = SketchColorTheme.SUMI_INK) {
            SettingsAndLanguageDialog(
              isOnline = true,
              onSelectLanguage = {},
              onOpenPrivacy = {},
              onOpenRewardCenter = {},
              onDismiss = {},
              isDefaultPdfReader = false,
              onRequestDefaultPdfReader = { settingsDefaultClicked = true },
            )
          }
      }
    }

    composeTestRule.onNodeWithTag("default_pdf_reader_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithText("Make PDF Tasks Easy").assertIsDisplayed()
    composeTestRule.onNodeWithTag("default_pdf_confirm_button").performClick()
    composeTestRule.onNodeWithTag("default_pdf_later_button").performClick()
    composeTestRule.onNodeWithTag("default_pdf_never_button").performClick()
    assertTrue(madeDefault && maybeLaterDefault && neverDefault)

    stage = 1
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("smart_review_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithText("Enjoying Pocket PDF?").assertIsDisplayed()
    composeTestRule.onNodeWithTag("review_rate_button").performClick()
    composeTestRule.onNodeWithTag("review_later_button").performClick()
    composeTestRule.onNodeWithTag("review_never_button").performClick()
    assertTrue(rated && maybeLaterReview && neverReview)

    stage = 2
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("review_play_store_fallback_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("review_fallback_open_store_button").performClick()
    assertTrue(openedStore)

    stage = 3
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("settings_default_pdf_button").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("Set Up").assertIsDisplayed()
    composeTestRule.onNodeWithTag("settings_default_pdf_button").performClick()
    assertTrue(settingsDefaultClicked)
  }

  @Test
  fun `internal default check probe uri is recognized and does not duplicate user documents`() {
    val uri = DefaultPdfHandlerHelper.prepareDefaultCheckSamplePdfUri(context)
    assertNotNull(uri)
    val intent = Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/pdf")
    assertTrue(DefaultPdfHandlerHelper.isInternalDefaultCheckUri(uri, context.packageName, intent))

    // Normal user PDFs are NOT treated as internal probe URIs
    val normalUri = android.net.Uri.parse("content://com.android.providers.downloads.documents/document/42")
    assertFalse(DefaultPdfHandlerHelper.isInternalDefaultCheckUri(normalUri, context.packageName, null))
  }
}
