package com.example

import android.content.Context
import android.provider.Settings
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.ads.AdLoadState
import com.example.ads.FeatureQuotaSnapshot
import com.example.ads.OnlineFeatureQuota
import com.example.ads.RewardBalances
import com.example.data.ManagedPdfEntity
import com.example.pdf.AiFontMatchSuggestion
import com.example.pdf.CompressionReport
import com.example.pdf.EditorFontFamily
import com.example.pdf.EditorTextAlignment
import com.example.pdf.PdfEditLayer
import com.example.ui.components.SmartInAppUpdateCard
import com.example.ui.screens.AiSmartSignatureScreen
import com.example.ui.screens.DedicatedWorkspaceMode
import com.example.ui.screens.PhotoToTextScreen
import com.example.ui.screens.RewardsCenterScreen
import com.example.ui.screens.ToolWorkspaceScreen
import com.example.ui.screens.editpdf.TextLayerEditorDialog
import com.example.ui.theme.AnimatedActionState
import com.example.ui.theme.AppFontStyle
import com.example.ui.theme.PocketActionButton
import com.example.ui.theme.PocketPdfTheme
import com.example.ui.theme.SketchColorTheme
import com.example.ui.theme.rememberPrefersReducedMotion
import com.example.update.InAppUpdateUiState
import com.google.android.play.core.install.model.AppUpdateType
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MotionAndAnimationQaTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun `rememberPrefersReducedMotion reflects system animator duration scale`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val originalScale =
      Settings.Global.getFloat(
        context.contentResolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        1f,
      )
    try {
      Settings.Global.putFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
      var prefersReducedWhenZero: Boolean? = null
      composeTestRule.setContent { prefersReducedWhenZero = rememberPrefersReducedMotion() }
      composeTestRule.waitForIdle()
      assertEquals(true, prefersReducedWhenZero)
    } finally {
      Settings.Global.putFloat(
        context.contentResolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        originalScale,
      )
    }
  }

  @Test
  fun `rememberPrefersReducedMotion returns false when animator duration scale is normal`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val originalScale =
      Settings.Global.getFloat(
        context.contentResolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        1f,
      )
    try {
      Settings.Global.putFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
      var prefersReducedWhenNormal: Boolean? = null
      composeTestRule.setContent { prefersReducedWhenNormal = rememberPrefersReducedMotion() }
      composeTestRule.waitForIdle()
      assertEquals(false, prefersReducedWhenNormal)
    } finally {
      Settings.Global.putFloat(
        context.contentResolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        originalScale,
      )
    }
  }

  @Test
  fun `PocketActionButton transitions across Idle Loading Success and Error states`() {
    var actionState by mutableStateOf(AnimatedActionState.IDLE)
    var clicks = 0

    composeTestRule.setContent {
      PocketPdfTheme {
        PocketActionButton(
          onClick = { clicks++ },
          text = "Save PDF",
          loadingText = "Saving PDF...",
          successText = "Saved!",
          errorText = "Retry Save",
          actionState = actionState,
          idleIcon = Icons.Filled.AutoAwesome,
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Save PDF").assertIsDisplayed().performClick()
    assertEquals(1, clicks)

    // Loading state renders CircularProgressIndicator (infinite transition), so pause autoAdvance
    composeTestRule.mainClock.autoAdvance = false
    actionState = AnimatedActionState.LOADING
    composeTestRule.mainClock.advanceTimeBy(120)
    composeTestRule.onNodeWithText("Saving PDF...").assertIsDisplayed()
    composeTestRule.onNodeWithText("Saving PDF...").assertIsNotEnabled()

    // Resume finite transitions for Success -> Error
    actionState = AnimatedActionState.SUCCESS
    composeTestRule.mainClock.autoAdvance = true
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Saved!").assertIsDisplayed().performClick()
    assertEquals(2, clicks)

    actionState = AnimatedActionState.ERROR
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Retry Save").assertIsDisplayed().performClick()
    assertEquals(3, clicks)
  }

  @Test
  fun `SmartInAppUpdateCard morphs across Available Downloading Downloaded and Hidden stages`() {
    var uiState by
      mutableStateOf<InAppUpdateUiState>(
        InAppUpdateUiState.Available(
          availableVersionCode = 7,
          currentVersionName = "3.0",
          updateType = AppUpdateType.FLEXIBLE,
          isMandatory = false,
          totalBytes = 4_500_000L,
          stalenessDays = 2,
          whatsNewHighlights = listOf("Smoother editing & motion polish"),
        )
      )
    var updateNowClicks = 0
    var laterClicks = 0
    var restartClicks = 0

    composeTestRule.setContent {
      PocketPdfTheme {
        SmartInAppUpdateCard(
          state = uiState,
          onUpdateNow = { updateNowClicks++ },
          onLater = { laterClicks++ },
          onRestartToInstall = { restartClicks++ },
          onRetryCheck = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("smart_in_app_update_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("update_now_button").performClick()
    assertEquals(1, updateNowClicks)
    composeTestRule.onNodeWithTag("update_later_button").performClick()
    assertEquals(1, laterClicks)

    uiState =
      InAppUpdateUiState.Downloading(
        availableVersionCode = 7,
        bytesDownloaded = 2_250_000L,
        totalBytes = 4_500_000L,
      )
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Downloading update via Google Play…").assertIsDisplayed()

    uiState = InAppUpdateUiState.DownloadedReadyToInstall(availableVersionCode = 7)
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("update_restart_install_button").assertIsDisplayed().performClick()
    assertEquals(1, restartClicks)

    uiState = InAppUpdateUiState.Hidden
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("smart_in_app_update_card").assertDoesNotExist()
  }

  @Test
  fun `RewardsCenterScreen animates cards and toggles reward history cleanly`() {
    val quotas =
      OnlineFeatureQuota.entries.map { feature ->
        FeatureQuotaSnapshot(
          feature = feature,
          freeRemainingToday = 10,
          dailyLimit = 10,
          savedCredits = 5,
          nextResetLabel = "Resets daily",
        )
      }

    composeTestRule.setContent {
      PocketPdfTheme {
        RewardsCenterScreen(
          balances = RewardBalances(batchOcrCredits = 5),
          dailyQuotas = quotas,
          transactions = emptyList(),
          adLoadState = AdLoadState.Ready,
          isOnline = true,
          activeTheme = SketchColorTheme.SUMI_INK,
          unlockedThemes = setOf(SketchColorTheme.SUMI_INK.id),
          activeFont = AppFontStyle.SKETCH_HAND,
          unlockedFonts = setOf(AppFontStyle.SKETCH_HAND.id),
          onRequestUnlock = {},
          onRetryLoadAd = {},
          onSelectOrUnlockTheme = {},
          onSelectOrUnlockFont = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("rewards_balance_hero_card").assertIsDisplayed()
    composeTestRule
      .onNodeWithTag("rewards_center_screen_list")
      .performScrollToNode(hasTestTag("rc_history_toggle_button"))
    composeTestRule.onNodeWithTag("rc_history_toggle_button").assertIsDisplayed()
    composeTestRule.onNodeWithText("Hide").assertIsDisplayed()
    composeTestRule.onNodeWithTag("rc_history_toggle_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Show").assertIsDisplayed()
  }

  @Test
  fun `ToolWorkspaceScreen renders Compress controls cleanly without infinite animation lock`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val dummyPdf = File(context.cacheDir, "motion_qa_sample.pdf").apply { writeText("%PDF-1.4") }

    composeTestRule.setContent {
      PocketPdfTheme {
        ToolWorkspaceScreen(
          mode = DedicatedWorkspaceMode.COMPRESS,
          sourceFiles = listOf(dummyPdf),
          onBack = {},
          onRenderFilePage = { _, _ -> null },
          onGetPageCount = { 1 },
          onExecuteCompress = { f, _ ->
            ManagedPdfEntity(
              id = 1L,
              displayName = f.name,
              filePath = f.absolutePath,
              pageCount = 1,
              fileSizeBytes = 100L,
            ) to CompressionReport(outputFile = f, originalBytes = 1000L, compressedBytes = 400L)
          },
          onExecuteSplit = { f, _, _, name ->
            ManagedPdfEntity(2L, name, f.absolutePath, 1, 100L)
          },
          onExecuteMerge = { _, name ->
            ManagedPdfEntity(3L, name, dummyPdf.absolutePath, 1, 100L)
          },
          onExecuteLock = { f, _ -> ManagedPdfEntity(4L, f.name, f.absolutePath, 1, 100L) },
          onExecuteUnlock = { f, _ -> ManagedPdfEntity(5L, f.name, f.absolutePath, 1, 100L) },
          onOpenPreview = {},
          onDownloadCopy = { _, _ -> },
          onPrintPdf = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("workspace_compress_high").assertIsDisplayed()
    composeTestRule.onNodeWithTag("workspace_compress_action").assertIsDisplayed()
  }

  @Test
  fun `PhotoToTextScreen and AiSmartSignatureScreen stabilize after transitions`() {
    var showSignature by mutableStateOf(false)
    val dummyEntity =
      ManagedPdfEntity(
        id = 10L,
        displayName = "MotionQA.pdf",
        filePath = "/tmp/motion_qa.pdf",
        pageCount = 1,
        fileSizeBytes = 256L,
      )

    composeTestRule.setContent {
      PocketPdfTheme {
        if (!showSignature) {
          PhotoToTextScreen(
            isOnline = true,
            onBack = {},
            onSaveExportedPdfToHistory = { _, _ -> },
          )
        } else {
          AiSmartSignatureScreen(
            pdf = dummyEntity,
            initialPage = 0,
            isOnline = true,
            onRenderPage = { _, _ -> null },
            onImportSignedPdfCopy = {},
            onPrintPdf = {},
            onBack = {},
          )
        }
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("photo_ocr_pick_gallery").assertIsDisplayed()
    composeTestRule.onNodeWithTag("photo_ocr_extract_button").performScrollTo().assertIsDisplayed()

    showSignature = true
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("ai_sig_draw_canvas").assertIsDisplayed()
    composeTestRule.onNodeWithTag("ai_sig_continue_draw").performScrollTo().assertIsDisplayed()
  }

  @Test
  fun `TextLayerEditorDialog shows honest AI scan beam only while matching and reveals suggestion cleanly`() {
    var isMatching by mutableStateOf(false)
    var suggestion by mutableStateOf<AiFontMatchSuggestion?>(null)
    var confirmedLayer: PdfEditLayer.TextLayer? = null

    composeTestRule.setContent {
      PocketPdfTheme {
        TextLayerEditorDialog(
          initialLayer = PdfEditLayer.TextLayer(text = "Clause 4.2"),
          sourceSpan = null,
          isMatchingFont = isMatching,
          aiSuggestion = suggestion,
          onRequestAiFontMatch = { _, _ -> isMatching = true },
          onClearSuggestion = { suggestion = null },
          onConfirm = { confirmedLayer = it },
          onDismiss = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("edit_pdf_ai_font_match_button").assertIsDisplayed()

    // Activate AiScanSweepBar (infinite shimmer when active): pause autoAdvance to avoid waitForIdle timeout
    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.onNodeWithTag("edit_pdf_ai_font_match_button").performClick()
    composeTestRule.mainClock.advanceTimeBy(120)
    assertTrue(isMatching)
    composeTestRule.onNodeWithText("Scanning nearby fonts & weights...").assertIsDisplayed()

    // Complete real AI match -> shimmer stops and suggestion card animates into view
    isMatching = false
    suggestion =
      AiFontMatchSuggestion(
        fontFamily = EditorFontFamily.SERIF,
        fontSizeSp = 14f,
        colorArgb = android.graphics.Color.BLACK,
        isBold = true,
        isItalic = false,
        alignment = EditorTextAlignment.LEFT,
        letterSpacingEm = 0f,
        backgroundColorArgb = android.graphics.Color.WHITE,
        confidenceNote = "Matched nearby serif heading.",
        usedCloudAi = false,
      )
    composeTestRule.mainClock.autoAdvance = true
    composeTestRule.waitForIdle()

    assertFalse(isMatching)
    composeTestRule.onNodeWithTag("ai_font_match_result_card").performScrollTo().assertIsDisplayed()
    composeTestRule
      .onNodeWithTag("ai_font_match_apply_button")
      .performScrollTo()
      .assertIsDisplayed()
      .performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("edit_pdf_text_confirm_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals(EditorFontFamily.SERIF, confirmedLayer?.fontFamily)
  }
}
