package com.example

import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import com.example.ui.components.SettingsAndLanguageDialog
import com.example.ui.screens.about.AboutCreditsContent
import com.example.ui.screens.about.AboutCreditsPageType
import com.example.ui.screens.about.AboutCreditsScreen
import com.example.ui.theme.PocketPdfTheme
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
class AboutAndCreditsCenterTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun `settings ABOUT section launches About and Credits and returns cleanly to Settings`() {
    var showSettings by mutableStateOf(true)
    var activePage by mutableStateOf<AboutCreditsPageType?>(null)
    var returnHomeCount by mutableIntStateOf(0)

    composeTestRule.setContent {
      PocketPdfTheme {
        if (activePage != null) {
          AboutCreditsScreen(
            pageType = activePage!!,
            onExit = {
              activePage = null
              showSettings = true
            },
          )
        } else if (showSettings) {
          SettingsAndLanguageDialog(
            isOnline = true,
            onSelectLanguage = {},
            onOpenPrivacy = {},
            onOpenRewardCenter = {},
            onDismiss = { showSettings = false },
            onOpenAbout = {
              showSettings = false
              activePage = AboutCreditsPageType.ABOUT
            },
            onOpenCredits = {
              showSettings = false
              activePage = AboutCreditsPageType.CREDITS
            },
          )
        } else {
          returnHomeCount += 1
        }
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("settings_about_section").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("ABOUT").assertIsDisplayed()
    composeTestRule.onNodeWithText("About Pocket PDF").assertIsDisplayed()
    composeTestRule.onNodeWithText("Credits & Special Thanks").assertIsDisplayed()
    composeTestRule.onNodeWithText("Discover Pocket PDF and the people behind it.").assertDoesNotExist()
    composeTestRule.onNodeWithText("A little appreciation for everyone who helped us.").assertDoesNotExist()

    // Open About Pocket PDF
    composeTestRule.onNodeWithTag("settings_about_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("about_credits_screen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("about_content_column").assertIsDisplayed()

    // Exit returns straight back to Settings (never Home)
    composeTestRule.onNodeWithTag("about_credits_back_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("settings_dialog").assertIsDisplayed()
    assertEquals(0, returnHomeCount)

    // Open Credits & Special Thanks
    composeTestRule.onNodeWithTag("settings_credits_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("about_credits_screen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("credits_content_column").assertIsDisplayed()
  }

  @Test
  fun `about screen verifies features, vision, promise, and Team Members as final section`() {
    val scrollState = ScrollState(0)

    composeTestRule.setContent {
      PocketPdfTheme {
        AboutCreditsScreen(
          pageType = AboutCreditsPageType.ABOUT,
          onExit = {},
          scrollState = scrollState,
          prefersReducedMotionOverride = true,
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Pocket PDF Tools").assertIsDisplayed()
    composeTestRule.onNodeWithText("Your Documents. Your Control.").assertIsDisplayed()

    listOf(
      "PDF Reader",
      "PDF Editor",
      "Image to PDF",
      "OCR & Text Recognition",
      "Document Tools",
      "AI-Powered Tools",
    ).forEach { featureTitle ->
      composeTestRule.onNodeWithText(featureTitle).performScrollTo().assertIsDisplayed()
    }

    composeTestRule.onNodeWithTag("about_vision_card").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("about_promise_card").performScrollTo().assertIsDisplayed()

    // Team Members must be the final section at the very end of About
    composeTestRule.onNodeWithTag("about_team_final_section").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("The People Behind Pocket PDF").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("Edgarworks").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("Founder & Creator").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("ChatGPT").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("AI Development Assistant").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("Google AI Studio").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("Development Platform").performScrollTo().assertIsDisplayed()
    composeTestRule
      .onNodeWithText("Built with passion. Improved with ideas. Made for everyone.")
      .performScrollTo()
      .assertIsDisplayed()

    val promiseBounds =
      composeTestRule.onNodeWithTag("about_promise_card").fetchSemanticsNode().boundsInRoot
    val teamBounds =
      composeTestRule.onNodeWithTag("about_team_final_section").fetchSemanticsNode().boundsInRoot
    assertTrue(
      "Team section must appear below Our Promise (promiseBottom=${promiseBounds.bottom}, teamTop=${teamBounds.top})",
      teamBounds.top >= promiseBounds.bottom - 1f,
    )
  }

  @Test
  fun `credits screen displays all clean contributors, Special Thanks for Emon and Didarul, and Global Supporters`() {
    val expectedContributors =
      listOf(
        "Asif",
        "Borshon",
        "Emon",
        "Imtiaz",
        "Md Jahid Hasan",
        "Shuvo",
        "Tonmoy",
        "Adil Ahonaf",
        "Didarul",
        "Maruf",
        "Mehedi",
        "Raju",
        "Shadhin Shahriar",
        "Majedul",
        "Tuhin",
        "Sezan",
      )

    assertEquals(expectedContributors, AboutCreditsContent.contributors)
    AboutCreditsContent.contributors.forEach { name ->
      assertFalse("Unexpected suffix in $name", name.contains("Bhai", ignoreCase = true))
      assertFalse("Unexpected suffix in $name", name.contains("Pilot", ignoreCase = true))
      assertFalse("Unexpected handle in $name", name.contains("@"))
      assertFalse("Unexpected phone digits in $name", name.any { it.isDigit() })
    }

    composeTestRule.setContent {
      PocketPdfTheme {
        AboutCreditsScreen(
          pageType = AboutCreditsPageType.CREDITS,
          onExit = {},
          prefersReducedMotionOverride = true,
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Behind Pocket PDF").assertIsDisplayed()
    composeTestRule
      .onNodeWithText("Every suggestion, every test, and every bit of support helped us improve.")
      .assertIsDisplayed()

    expectedContributors.forEach { contributor ->
      assertTrue(
        "Expected contributor $contributor to be present",
        composeTestRule.onAllNodesWithText(contributor).fetchSemanticsNodes().isNotEmpty(),
      )
    }

    // Special Thanks prominently recognizes Emon and Didarul
    composeTestRule.onNodeWithTag("credits_special_thanks_section").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("Special Thanks").assertIsDisplayed()
    composeTestRule
      .onNodeWithText(
        "Your support, feedback, and contribution made a special difference to the Pocket PDF journey. Thank you!"
      )
      .performScrollTo()
      .assertIsDisplayed()

    // Global Supporters
    composeTestRule.onNodeWithTag("credits_global_supporters_section").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("Global Supporters").assertIsDisplayed()
    composeTestRule
      .onNodeWithText(
        "Special thanks to everyone from different countries around the world who supported Pocket PDF through feedback, encouragement, testing, and valuable suggestions. Your support means a lot to us."
      )
      .performScrollTo()
      .assertIsDisplayed()

    // Everyone Deserves Thanks + Closing
    composeTestRule.onNodeWithTag("credits_everyone_thanks_section").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("Everyone Deserves Thanks").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("credits_final_closing_section").performScrollTo().assertIsDisplayed()
    composeTestRule
      .onNodeWithText("Made with passion. Supported by people. Improved together.")
      .performScrollTo()
      .assertIsDisplayed()
    composeTestRule
      .onNodeWithText("Thank you for being part of Pocket PDF.")
      .performScrollTo()
      .assertIsDisplayed()
  }

  @Test
  fun `auto scroll progresses slowly, yields to manual scroll and pause, and auto-returns at ending`() {
    val scrollState = ScrollState(0)
    var exitCount by mutableIntStateOf(0)

    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.setContent {
      PocketPdfTheme {
        AboutCreditsScreen(
          pageType = AboutCreditsPageType.ABOUT,
          onExit = { exitCount += 1 },
          scrollState = scrollState,
          autoScrollSpeedDpPerSec = 42f,
          initialStartDelayMs = 200L,
          resumeAfterTouchDelayMs = 1000L,
          endingHoldDelayMs = 300L,
          fadeOutDurationMs = 200L,
          prefersReducedMotionOverride = false,
        )
      }
    }

    composeTestRule.mainClock.advanceTimeByFrame()
    assertEquals(0, scrollState.value)

    // Advance clock past start delay and several animation frames
    composeTestRule.mainClock.advanceTimeBy(250L)
    repeat(20) { composeTestRule.mainClock.advanceTimeBy(32L) }
    val scrolledAfterStart = scrollState.value
    assertTrue("Expected smooth auto-scroll to advance (>0), got $scrolledAfterStart", scrolledAfterStart > 0)

    // Pause control stops auto-scroll cleanly
    composeTestRule.onNodeWithTag("about_credits_pause_toggle").performClick()
    composeTestRule.mainClock.advanceTimeByFrame()
    val pausedValue = scrollState.value
    repeat(10) { composeTestRule.mainClock.advanceTimeBy(32L) }
    assertEquals(pausedValue, scrollState.value)

    // Manual swipe works without resistance even while paused
    composeTestRule.onNodeWithTag("about_credits_scroll_viewport").performTouchInput { swipeUp() }
    composeTestRule.mainClock.advanceTimeByFrame()
    assertTrue(
      "Expected manual swipe to advance scroll (paused=$pausedValue, current=${scrollState.value})",
      scrollState.value > pausedValue,
    )

    // Resume and jump near the end -> natural ending waits briefly and exits once
    composeTestRule.onNodeWithTag("about_credits_pause_toggle").performClick()
    composeTestRule.mainClock.advanceTimeByFrame()
    composeTestRule.runOnUiThread {
      kotlinx.coroutines.runBlocking {
        scrollState.scrollTo((scrollState.maxValue - 20).coerceAtLeast(0))
      }
    }
    repeat(40) { composeTestRule.mainClock.advanceTimeBy(50L) }

    assertEquals("Expected single automatic return at natural ending", 1, exitCount)
  }

  @Test
  fun `android back during active animation triggers immediate single exit without duplicates`() {
    val scrollState = ScrollState(0)
    var exitCount by mutableIntStateOf(0)
    var backDispatcher: androidx.activity.OnBackPressedDispatcher? = null

    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.setContent {
      PocketPdfTheme {
        backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
        AboutCreditsScreen(
          pageType = AboutCreditsPageType.CREDITS,
          onExit = { exitCount += 1 },
          scrollState = scrollState,
          initialStartDelayMs = 100L,
          prefersReducedMotionOverride = false,
        )
      }
    }

    composeTestRule.mainClock.advanceTimeBy(150L)
    repeat(10) { composeTestRule.mainClock.advanceTimeBy(32L) }
    assertTrue("Expected active scroll before Back", scrollState.value > 0 && exitCount == 0)

    composeTestRule.runOnUiThread {
      backDispatcher?.onBackPressed()
      backDispatcher?.onBackPressed()
    }
    composeTestRule.mainClock.advanceTimeByFrame()

    assertEquals("Android Back must exit immediately and only once", 1, exitCount)
  }
}
