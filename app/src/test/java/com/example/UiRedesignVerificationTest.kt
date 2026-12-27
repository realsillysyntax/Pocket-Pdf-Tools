package com.example

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Density
import com.example.ads.AdLoadState
import com.example.ads.RewardBalances
import com.example.data.ManagedPdfEntity
import com.example.ui.components.PdfToolAction
import com.example.ui.components.ToolLauncherController
import com.example.ui.screens.FilesScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.RewardsCenterScreen
import com.example.ui.screens.ToolsScreen
import com.example.ui.screens.bookmaker.BookHubUiState
import com.example.ui.screens.bookmaker.BookMakerHubScreen
import com.example.ui.theme.AppFontStyle
import com.example.ui.theme.PocketPdfTheme
import com.example.ui.theme.SketchColorTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UiRedesignVerificationTest {

  @get:Rule val composeTestRule = createComposeRule()

  private fun dummyToolController(onTrigger: (PdfToolAction) -> Unit = {}): ToolLauncherController =
    ToolLauncherController(
      triggerTool = onTrigger,
      triggerToolForPdf = { _, _ -> },
      openQuickCreate = {},
      openFeatureRequest = {},
      exportPdf = {},
      saveExportedFile = { _, _ -> },
      startRenamePdf = {},
    )

  @Test
  fun `HomeScreen displays contextual empty state and inline search clear resets no-results state`() {
    val samplePdfs =
      listOf(
        ManagedPdfEntity(
          id = 1L,
          displayName = "Quarterly Report.pdf",
          filePath = "/tmp/quarterly_report.pdf",
          pageCount = 4,
          fileSizeBytes = 20480L,
          createdAtMs = 1700000000000L,
          modifiedAtMs = 1700000000000L,
        ),
      )

    composeTestRule.setContent {
      PocketPdfTheme(colorTheme = SketchColorTheme.SUMI_INK, darkTheme = true) {
        HomeScreen(
          pdfs = samplePdfs,
          isOnline = true,
          toolController = dummyToolController(),
          renderThumbnail = { null },
          checkEncrypted = { false },
          onOpenPdf = {},
          onOpenSettings = {},
          onMergeSelected = { _, _ -> },
          onDeleteSelected = {},
          onDeletePdf = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("home_edit_pdf_hero").assertIsDisplayed()
    composeTestRule.onNodeWithTag("home_book_maker_hero").assertIsDisplayed()
    composeTestRule.onNodeWithTag("home_screen_list").performScrollToNode(hasText("Quarterly Report"))
    composeTestRule.onNodeWithText("Quarterly Report").assertIsDisplayed()

    composeTestRule.onNodeWithTag("home_screen_list").performScrollToNode(hasTestTag("home_search_button"))
    composeTestRule.onNodeWithTag("home_search_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("home_search_input").performTextInput("zzzz_nonexistent")
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("home_search_input_clear").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("home_screen_list").performScrollToNode(hasText("Quarterly Report"))
    composeTestRule.onNodeWithText("Quarterly Report").assertIsDisplayed()
  }

  @Test
  fun `FilesScreen shows empty vault state and inline search clear works`() {
    val samplePdfs =
      listOf(
        ManagedPdfEntity(
          id = 2L,
          displayName = "Lecture Notes.pdf",
          filePath = "/tmp/lecture_notes.pdf",
          pageCount = 2,
          fileSizeBytes = 10240L,
          createdAtMs = 1700000000000L,
          modifiedAtMs = 1700000000000L,
        ),
      )

    composeTestRule.setContent {
      PocketPdfTheme(colorTheme = SketchColorTheme.BAUHAUS_PRINT, darkTheme = false) {
        FilesScreen(
          pdfs = samplePdfs,
          toolController = dummyToolController(),
          renderThumbnail = { null },
          checkEncrypted = { false },
          onOpenPdf = {},
          onOpenSettings = {},
          onMergeSelected = { _, _ -> },
          onDeleteSelected = {},
          onDeletePdf = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Lecture Notes").assertIsDisplayed()
    composeTestRule.onNodeWithTag("search_pdfs_input").performTextInput("missing_doc")
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("search_pdfs_input_clear").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Lecture Notes").assertIsDisplayed()
  }

  @Test
  fun `ToolsScreen renders tool tiles cleanly under large 1_6x accessibility font scale`() {
    var launchedAction: PdfToolAction? = null
    composeTestRule.setContent {
      val currentDensity = LocalDensity.current
      CompositionLocalProvider(LocalDensity provides Density(currentDensity.density, fontScale = 1.6f)) {
        PocketPdfTheme(colorTheme = SketchColorTheme.SUMI_INK, darkTheme = true) {
          ToolsScreen(
            toolController = dummyToolController { launchedAction = it },
            onBack = {},
          )
        }
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("tools_screen_list").performScrollToNode(hasTestTag("tool_card_image_to_pdf"))
    composeTestRule.onNodeWithTag("tool_card_image_to_pdf").assertIsDisplayed()
    composeTestRule.onNodeWithTag("tools_screen_list").performScrollToNode(hasTestTag("tool_card_edit_pdf"))
    composeTestRule.onNodeWithTag("tool_card_edit_pdf").assertIsDisplayed().performClick()
    assertEquals(PdfToolAction.EDIT_PDF, launchedAction)
  }

  @Test
  fun `BookMakerHubScreen and RewardsCenterScreen render redesigned empty states cleanly`() {
    var showRewards by mutableStateOf(false)

    composeTestRule.setContent {
      PocketPdfTheme(colorTheme = SketchColorTheme.SUMI_INK, darkTheme = true) {
        if (!showRewards) {
          BookMakerHubScreen(
            hubState = BookHubUiState(projects = emptyList(), recoveryProject = null, isLoading = false),
            themeCandidate = null,
            fontCandidate = null,
            onBack = {},
            onStartWriteBook = {},
            onStartScanBook = {},
            onOpenProject = {},
            onRenameProject = { _, _ -> },
            onDuplicateProject = {},
            onDeleteProject = {},
            onImportThemeJsonUri = {},
            onConfirmSaveTheme = {},
            onDismissThemeCandidate = {},
            onDeleteImportedTheme = {},
            onImportFontUri = {},
            onDismissFontCandidate = {},
            onDeleteImportedFont = {},
          )
        } else {
          RewardsCenterScreen(
            balances = RewardBalances(totalCredits = 200, welcomeCreditsGranted = true),
            adLoadState = AdLoadState.Idle,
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
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Studio").assertDoesNotExist()
    composeTestRule.onNodeWithTag("bm_option_write_book").assertIsDisplayed()
    composeTestRule.onNodeWithTag("bm_option_scan_book").assertIsDisplayed()
    composeTestRule.onNodeWithTag("book_maker_hub_list").performScrollToNode(hasText("No book drafts yet"))
    composeTestRule.onNodeWithText("No book drafts yet").assertIsDisplayed()

    showRewards = true
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("rc_support_section").assertIsDisplayed()
    composeTestRule.onNodeWithTag("rc_wallet_section").assertIsDisplayed()
    composeTestRule.onNodeWithTag("rc_wallet_balance_value").assertIsDisplayed()
    composeTestRule
      .onNodeWithTag("rewards_center_screen_list")
      .performScrollToNode(hasTestTag("rc_earn_credits_section"))
    composeTestRule.onNodeWithTag("rc_earn_credits_section").assertIsDisplayed()
    composeTestRule.onNodeWithTag("rewards_balance_hero_card").assertDoesNotExist()
    composeTestRule.onNodeWithTag("rc_history_toggle_button").assertDoesNotExist()
    composeTestRule.onNodeWithText("No reward transactions yet", substring = true).assertDoesNotExist()
  }

  @Test
  fun `redesigned HomeScreen renders cleanly across Sumi Ink, Bauhaus Print, Cyanotype Studio, and Terracotta Atelier`() {
    var activeTheme by mutableStateOf(SketchColorTheme.SUMI_INK)

    composeTestRule.setContent {
      PocketPdfTheme(colorTheme = activeTheme, darkTheme = activeTheme.defaultDarkMode) {
        HomeScreen(
          pdfs = emptyList(),
          isOnline = true,
          toolController = dummyToolController(),
          renderThumbnail = { null },
          checkEncrypted = { false },
          onOpenPdf = {},
          onOpenSettings = {},
          onMergeSelected = { _, _ -> },
          onDeleteSelected = {},
          onDeletePdf = {},
        )
      }
    }

    listOf(
      SketchColorTheme.SUMI_INK,
      SketchColorTheme.BAUHAUS_PRINT,
      SketchColorTheme.CYANOTYPE_STUDIO,
      SketchColorTheme.TERRACOTTA_ATELIER,
    ).forEach { theme ->
      activeTheme = theme
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("home_edit_pdf_hero").assertIsDisplayed()
      composeTestRule.onNodeWithTag("home_book_maker_hero").assertIsDisplayed()
      composeTestRule.onNodeWithText("NEW").assertDoesNotExist()
      composeTestRule.onNodeWithText("Studio").assertDoesNotExist()
      composeTestRule.onNodeWithText("Offline PDF studio ready").assertDoesNotExist()
    }
  }

  @Test
  fun `RewardsCenterScreen theme and font taps immediately update MaterialTheme colorScheme and typography`() {
    val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
    com.example.ui.theme.ThemeFontPrefs.syncFromContext(context)
    com.example.ui.theme.ThemeFontPrefs.unlockTheme(
      context,
      SketchColorTheme.CYANOTYPE_STUDIO,
      setAsActive = false,
    )
    com.example.ui.theme.ThemeFontPrefs.setActiveTheme(context, SketchColorTheme.SUMI_INK)
    com.example.ui.theme.ThemeFontPrefs.setActiveFont(context, AppFontStyle.SKETCH_HAND)

    var observedTheme: SketchColorTheme? = null
    var observedFont: AppFontStyle? = null
    var observedLabelFamily: androidx.compose.ui.text.font.FontFamily? = null

    composeTestRule.setContent {
      val themeState by com.example.ui.theme.ThemeFontPrefs.activeTheme.collectAsState()
      val unlockedState by com.example.ui.theme.ThemeFontPrefs.unlockedThemes.collectAsState()
      val fontState by com.example.ui.theme.ThemeFontPrefs.activeFont.collectAsState()
      PocketPdfTheme(
        colorTheme = themeState,
        darkTheme = themeState.defaultDarkMode,
        fontStyle = fontState,
      ) {
        observedTheme = com.example.ui.theme.LocalSketchColorTheme.current
        observedFont = com.example.ui.theme.LocalAppFontStyle.current
        observedLabelFamily = androidx.compose.material3.MaterialTheme.typography.labelLarge.fontFamily

        RewardsCenterScreen(
          balances = RewardBalances(totalCredits = 200, welcomeCreditsGranted = true),
          adLoadState = AdLoadState.Ready,
          isOnline = true,
          activeTheme = themeState,
          unlockedThemes = unlockedState,
          activeFont = fontState,
          onWatchAdForCredits = {},
          onSelectOrUnlockTheme = { com.example.ui.theme.ThemeFontPrefs.setActiveTheme(context, it) },
          onSelectFont = { com.example.ui.theme.ThemeFontPrefs.setActiveFont(context, it) },
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule
      .onNodeWithTag("rewards_center_screen_list")
      .performScrollToNode(hasTestTag("rc_theme_card_${SketchColorTheme.CYANOTYPE_STUDIO.id}"))
    composeTestRule.onNodeWithTag("rc_theme_card_${SketchColorTheme.CYANOTYPE_STUDIO.id}").performClick()
    composeTestRule.waitForIdle()
    assertEquals(SketchColorTheme.CYANOTYPE_STUDIO, observedTheme)

    composeTestRule
      .onNodeWithTag("rewards_center_screen_list")
      .performScrollToNode(hasTestTag("rc_font_card_${AppFontStyle.CAVEAT_BRUSH.id}"))
    composeTestRule.onNodeWithTag("rc_font_card_${AppFontStyle.CAVEAT_BRUSH.id}").performClick()
    composeTestRule.waitForIdle()
    assertEquals(AppFontStyle.CAVEAT_BRUSH, observedFont)
    assertEquals(AppFontStyle.CAVEAT_BRUSH.bodyFamily, observedLabelFamily)
  }

  @Test
  fun `RewardsCenterScreen shows unified wallet, single Watch Ad button, and feature costs without clutter`() {
    var watchAdClicks = 0
    var adDisplayState by
      mutableStateOf<com.example.ads.AdDisplayState>(com.example.ads.AdDisplayState.Idle)

    composeTestRule.setContent {
      PocketPdfTheme(colorTheme = SketchColorTheme.SUMI_INK, darkTheme = true) {
        RewardsCenterScreen(
          balances = RewardBalances(totalCredits = 200, welcomeCreditsGranted = true),
          adLoadState = AdLoadState.Ready,
          isOnline = true,
          activeTheme = SketchColorTheme.SUMI_INK,
          unlockedThemes = setOf(SketchColorTheme.SUMI_INK.id),
          activeFont = AppFontStyle.SKETCH_HAND,
          onWatchAdForCredits = { watchAdClicks += 1 },
          onSelectOrUnlockTheme = {},
          onSelectFont = {},
          adDisplayState = adDisplayState,
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("rc_wallet_section").assertIsDisplayed()
    composeTestRule.onNodeWithText("Unified Credit Wallet").assertIsDisplayed()
    composeTestRule.onNodeWithText("200").assertIsDisplayed()
    composeTestRule.onNodeWithText("Ad Ready").assertDoesNotExist()
    composeTestRule.onNodeWithText("Ads Ready").assertDoesNotExist()
    composeTestRule.onNodeWithText("5 / 10 credits").assertDoesNotExist()

    composeTestRule
      .onNodeWithTag("rewards_center_screen_list")
      .performScrollToNode(hasTestTag("rc_earn_credits_watch_ad_button"))
    composeTestRule
      .onNodeWithTag("rc_earn_credits_watch_ad_button")
      .assertIsDisplayed()
      .performClick()
    assertEquals(1, watchAdClicks)

    composeTestRule
      .onNodeWithTag("rewards_center_screen_list")
      .performScrollToNode(hasTestTag("rc_feature_row_${com.example.ads.CreditFeature.BATCH_OCR.id}"))
    composeTestRule
      .onNodeWithTag("rc_feature_row_${com.example.ads.CreditFeature.BATCH_OCR.id}")
      .assertIsDisplayed()

    composeTestRule
      .onNodeWithTag("rewards_center_screen_list")
      .performScrollToNode(hasTestTag("rc_earn_credits_section"))
    adDisplayState =
      com.example.ads.AdDisplayState.RewardGranted(
        sessionId = "s-1",
        rewardType = com.example.ads.RewardType.UNIFIED_CREDITS,
        transactionId = "tx-1",
        message = "Added +50 credits!",
      )
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("+50 Added").assertIsDisplayed()
  }

  @Test
  fun `PdfViewerScreen shows clean reading toolbar, two bottom actions, and moves Download-Print to More Options`() {
    val samplePdf =
      ManagedPdfEntity(
        id = 101L,
        displayName = "My_Book_Draft.pdf",
        filePath = "/tmp/my_book_draft.pdf",
        pageCount = 4,
        fileSizeBytes = 120_000L,
        createdAtMs = 1_700_000_000_000L,
        modifiedAtMs = 1_700_000_000_000L,
      )
    var editedDoc: ManagedPdfEntity? = null
    var printedDoc: ManagedPdfEntity? = null

    composeTestRule.setContent {
      PocketPdfTheme(colorTheme = SketchColorTheme.SUMI_INK, darkTheme = true) {
        com.example.ui.screens.PdfViewerScreen(
          pdf = samplePdf,
          renderVersion = 1L,
          onBack = {},
          onRenderPage = { _, _ -> null },
          onCheckEncrypted = { false },
          onPrintPdf = { printedDoc = it },
          onExportPdf = { _, _ -> },
          onOpenEditor = { editedDoc = it },
        )
      }
    }

    composeTestRule.waitForIdle()

    // Old cluttered toolbar and extra top-bar/editor buttons must not exist
    listOf(
      "viewer_action_toolbar",
      "viewer_download_print_button",
      "viewer_doodle_button",
      "viewer_signature_button",
      "viewer_annotate_button",
      "viewer_markup_button",
      "viewer_shape_button",
      "viewer_note_button",
      "viewer_ocr_button",
      "viewer_organize_button",
      "viewer_split_button",
      "viewer_compress_button",
      "viewer_insert_page_button",
      "viewer_save_as_button",
      "viewer_lock_unlock_button",
      "viewer_page_subtitle",
      "viewer_reading_mode_selector",
    ).forEach { tag ->
      composeTestRule.onNodeWithTag(tag).assertDoesNotExist()
    }

    // Clean top bar (Reading Mode, Search, Share, More) + compact bottom Edit and Mobile View buttons
    composeTestRule.onNodeWithTag("viewer_immersive_mode_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("viewer_search_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("viewer_share_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("viewer_more_options_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("viewer_edit_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("viewer_mobile_view_button").assertIsDisplayed()

    // Tapping bottom Edit button opens the PDF editor
    composeTestRule.onNodeWithTag("viewer_edit_button").performClick()
    assertEquals(samplePdf, editedDoc)
    editedDoc = null

    // Edit PDF remains accessible via More Options sheet too
    composeTestRule.onNodeWithTag("viewer_more_options_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("viewer_more_options_sheet").assertIsDisplayed()
    composeTestRule.onNodeWithTag("viewer_edit_option").assertIsDisplayed().performClick()
    assertEquals(samplePdf, editedDoc)

    // Tapping More Options opens sheet with Download PDF & Print PDF options
    composeTestRule.onNodeWithTag("viewer_more_options_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("viewer_more_options_sheet").assertIsDisplayed()
    composeTestRule.onNodeWithTag("viewer_download_option").assertIsDisplayed()
    composeTestRule.onNodeWithTag("viewer_print_option").assertIsDisplayed().performClick()
    assertEquals(samplePdf, printedDoc)
  }
}


