package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.ui.components.SmartInAppUpdateCard
import com.example.ui.theme.PocketPdfTheme
import com.example.update.InAppUpdatePolicy
import com.example.update.InAppUpdateUiState
import com.example.update.PlayInAppUpdateManager
import com.google.android.play.core.appupdate.testing.FakeAppUpdateManager
import com.google.android.play.core.install.model.AppUpdateType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PlayInAppUpdateManagerTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun `selectUpdateType chooses immediate for high priority or stale builds and flexible otherwise`() {
    assertEquals(
      AppUpdateType.IMMEDIATE,
      InAppUpdatePolicy.selectUpdateType(
        updatePriority = 4,
        flexibleAllowed = true,
        immediateAllowed = true,
        stalenessDays = 1,
      ),
    )
    assertEquals(
      AppUpdateType.IMMEDIATE,
      InAppUpdatePolicy.selectUpdateType(
        updatePriority = 1,
        flexibleAllowed = true,
        immediateAllowed = true,
        stalenessDays = 14,
      ),
    )
    assertEquals(
      AppUpdateType.FLEXIBLE,
      InAppUpdatePolicy.selectUpdateType(
        updatePriority = 2,
        flexibleAllowed = true,
        immediateAllowed = true,
        stalenessDays = 3,
      ),
    )
    assertEquals(
      AppUpdateType.IMMEDIATE,
      InAppUpdatePolicy.selectUpdateType(
        updatePriority = 1,
        flexibleAllowed = false,
        immediateAllowed = true,
        stalenessDays = null,
      ),
    )
    assertNull(
      InAppUpdatePolicy.selectUpdateType(
        updatePriority = 5,
        flexibleAllowed = false,
        immediateAllowed = false,
        stalenessDays = null,
      ),
    )
  }

  @Test
  fun `optional prompt suppression respects 3 day cooldown and resets for newer version`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val prefs = context.getSharedPreferences("test_update_policy_prefs", Context.MODE_PRIVATE)
    prefs.edit().clear().commit()

    val t0 = 1_700_000_000_000L
    assertFalse(InAppUpdatePolicy.shouldSuppressOptionalPrompt(prefs, availableVersionCode = 4, nowMs = t0))

    InAppUpdatePolicy.recordOptionalDismissal(prefs, availableVersionCode = 4, nowMs = t0)
    // Suppressed within 3 days for version 4
    assertTrue(
      InAppUpdatePolicy.shouldSuppressOptionalPrompt(
        prefs,
        availableVersionCode = 4,
        nowMs = t0 + 2L * 24L * 60L * 60L * 1000L,
      )
    )
    // Not suppressed if Play has an even newer version (5)
    assertFalse(
      InAppUpdatePolicy.shouldSuppressOptionalPrompt(
        prefs,
        availableVersionCode = 5,
        nowMs = t0 + 1_000L,
      )
    )
    // Not suppressed after 3 days pass
    assertFalse(
      InAppUpdatePolicy.shouldSuppressOptionalPrompt(
        prefs,
        availableVersionCode = 4,
        nowMs = t0 + 3L * 24L * 60L * 60L * 1000L + 1L,
      )
    )
  }

  @Test
  fun `fake app update manager detects update and suppresses repeated optional prompt after dismissal`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    context.getSharedPreferences("pocket_pdf_in_app_updates", Context.MODE_PRIVATE).edit().clear().commit()

    val fakePlayManager = FakeAppUpdateManager(context)
    fakePlayManager.setUpdateAvailable(4, AppUpdateType.FLEXIBLE)

    val manager = PlayInAppUpdateManager(context, fakePlayManager)
    manager.checkForUpdates(forceUserInitiated = false)
    Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()

    val available = manager.uiState.value
    assertTrue("Expected Available state, got $available", available is InAppUpdateUiState.Available)
    available as InAppUpdateUiState.Available
    assertEquals(4, available.availableVersionCode)
    assertEquals(AppUpdateType.FLEXIBLE, available.updateType)
    assertFalse(available.isMandatory)

    // Dismissing records suppression
    manager.dismissOptionalUpdate()
    assertEquals(InAppUpdateUiState.Hidden, manager.uiState.value)

    // Subsequent automatic check does not re-nag for version 4
    val secondManager = PlayInAppUpdateManager(context, fakePlayManager)
    secondManager.checkForUpdates(forceUserInitiated = false)
    Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
    assertEquals(InAppUpdateUiState.Hidden, secondManager.uiState.value)

    // Manual check from Settings bypasses suppression
    secondManager.checkForUpdates(forceUserInitiated = true)
    Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
    assertTrue(secondManager.uiState.value is InAppUpdateUiState.Available)
  }

  @Test
  fun `smart in-app update card renders optional actions whats new and triggers callbacks`() {
    var updateClicked = false
    var laterClicked = false

    composeTestRule.setContent {
      PocketPdfTheme(darkTheme = false) {
        SmartInAppUpdateCard(
          state =
            InAppUpdateUiState.Available(
              availableVersionCode = 4,
              currentVersionName = "3.0",
              updateType = AppUpdateType.FLEXIBLE,
              isMandatory = false,
              totalBytes = 12L * 1024L * 1024L,
              stalenessDays = 2,
              whatsNewHighlights = InAppUpdatePolicy.defaultWhatsNewNotes(),
            ),
          onUpdateNow = { updateClicked = true },
          onLater = { laterClicked = true },
          onRestartToInstall = {},
          onRetryCheck = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("smart_in_app_update_card").assertIsDisplayed()
    composeTestRule.onNodeWithText("New Update Available").assertIsDisplayed()
    composeTestRule.onNodeWithText("Build 4").assertIsDisplayed()
    composeTestRule.onNodeWithText("What's New").assertIsDisplayed()

    composeTestRule.onNodeWithTag("update_later_button").performClick()
    assertTrue(laterClicked)

    composeTestRule.onNodeWithTag("update_now_button").performClick()
    assertTrue(updateClicked)
  }

  @Test
  fun `smart in-app update card hides Later for mandatory updates and shows Restart when downloaded`() {
    composeTestRule.setContent {
      PocketPdfTheme(darkTheme = true) {
        SmartInAppUpdateCard(
          state =
            InAppUpdateUiState.Available(
              availableVersionCode = 5,
              currentVersionName = "3.0",
              updateType = AppUpdateType.IMMEDIATE,
              isMandatory = true,
              totalBytes = 15L * 1024L * 1024L,
              stalenessDays = 5,
              whatsNewHighlights = listOf("Critical fix"),
            ),
          onUpdateNow = {},
          onLater = {},
          onRestartToInstall = {},
          onRetryCheck = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Important Update Ready").assertIsDisplayed()
    composeTestRule.onNodeWithTag("update_later_button").assertDoesNotExist()
  }

  @Test
  fun `smart in-app update card shows Restart to Install when flexible download completes`() {
    var restarted = false
    composeTestRule.setContent {
      PocketPdfTheme(darkTheme = false) {
        SmartInAppUpdateCard(
          state = InAppUpdateUiState.DownloadedReadyToInstall(availableVersionCode = 4),
          onUpdateNow = {},
          onLater = {},
          onRestartToInstall = { restarted = true },
          onRetryCheck = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Update Downloaded").assertIsDisplayed()
    composeTestRule.onNodeWithTag("update_restart_install_button").performClick()
    assertTrue(restarted)
  }
}
