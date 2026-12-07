package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.ui.components.SettingsAndLanguageDialog
import com.example.ui.components.SmartInAppUpdateCard
import com.example.ui.screens.WhatsNewChangelogScreen
import com.example.ui.theme.PocketPdfTheme
import com.example.update.ChangelogCategory
import com.example.update.ChangelogEntry
import com.example.update.InAppUpdateUiState
import com.example.update.ReleaseChangelogRepository
import com.example.update.ReleaseNotesEntry
import com.google.android.play.core.install.model.AppUpdateType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReleaseChangelogTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun `parseReviewedManifest filters unreviewed drafts strips internal tags and sorts descending`() {
    val raw =
      """
      {
        "releases": [
          {
            "versionCode": 9,
            "versionName": "9.0",
            "releaseDate": "2027-01-10",
            "headline": "Draft Unreleased Build",
            "reviewed": false,
            "entries": [
              { "category": "NEW_FEATURES", "summary": "Draft feature" }
            ]
          },
          {
            "versionCode": 6,
            "versionName": "6.0",
            "releaseDate": "2026-10-29",
            "headline": "Older Reviewed Build",
            "reviewed": true,
            "entries": [
              { "category": "BUG_FIXES", "summary": "Fixed PDF zoom clipping." }
            ]
          },
          {
            "versionCode": 8,
            "versionName": "8.0",
            "releaseDate": "2026-12-04",
            "headline": "Current Reviewed Build",
            "reviewed": true,
            "entries": [
              { "category": "NEW_FEATURES", "summary": "TODO: strip internal placeholder" },
              { "category": "NEW_FEATURES", "summary": "[INTERNAL] debug toggle" },
              { "category": "IMPROVEMENTS", "summary": "Faster spreadsheet formula recalculation." }
            ]
          }
        ]
      }
      """.trimIndent()

    val parsed = ReleaseChangelogRepository.parseReviewedManifest(raw)
    assertEquals(listOf(8, 6), parsed.map { it.versionCode })

    val v8 = parsed.first()
    assertEquals(1, v8.entries.size)
    assertEquals(ChangelogCategory.IMPROVEMENTS, v8.entries.first().category)
    assertFalse(v8.categorizedSections.any { it.first == ChangelogCategory.NEW_FEATURES })
  }

  @Test
  fun `loadReviewedReleases reads bundled changelog and highlightsForPlayUpdate avoids fake fallback claims`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    ReleaseChangelogRepository.clearCacheForTest()

    val releases = ReleaseChangelogRepository.loadReviewedReleases(context)
    assertTrue(releases.size >= 3)
    assertEquals(8, releases.first().versionCode)

    val (knownEntry, knownHighlights) = ReleaseChangelogRepository.highlightsForPlayUpdate(context, 8)
    assertNotNull(knownEntry)
    assertEquals("8.0", knownEntry?.versionName)
    assertTrue(knownHighlights.isNotEmpty())

    val (unknownEntry, fallbackHighlights) = ReleaseChangelogRepository.highlightsForPlayUpdate(context, 999)
    assertNull(unknownEntry)
    assertTrue(fallbackHighlights.any { it.contains("Build 999") })
    assertFalse(fallbackHighlights.any { it.contains("AI model", ignoreCase = true) })
  }

  @Test
  fun `whatsNewChangelogScreen displays categorized sections switches versions and hides empty categories`() {
    val v8 =
      ReleaseNotesEntry(
        versionCode = 8,
        versionName = "8.0",
        releaseDate = "2026-12-04",
        headline = "Smaller Download & Universal Viewer",
        entries =
          listOf(
            ChangelogEntry(ChangelogCategory.NEW_FEATURES, "Added universal Office viewer."),
            ChangelogEntry(ChangelogCategory.PERFORMANCE_OPTIMIZATIONS, "Enabled R8 & ABI splits."),
          ),
      )
    val v7 =
      ReleaseNotesEntry(
        versionCode = 7,
        versionName = "7.0",
        releaseDate = "2026-11-18",
        headline = "Font Detection Upgrade",
        entries =
          listOf(
            ChangelogEntry(ChangelogCategory.BUG_FIXES, "Matched original PDF fonts on edit."),
          ),
      )

    var updateClicked = false
    var checkClicked = false

    composeTestRule.setContent {
      PocketPdfTheme(darkTheme = false) {
        WhatsNewChangelogScreen(
          onBack = {},
          inAppUpdateState =
            InAppUpdateUiState.Available(
              availableVersionCode = 8,
              currentVersionName = "7.0",
              updateType = AppUpdateType.FLEXIBLE,
              isMandatory = false,
              totalBytes = 42L * 1024L * 1024L,
              stalenessDays = 1,
              whatsNewHighlights = v8.topHighlights(),
              releaseNotes = v8,
            ),
          onStartInAppUpdate = { updateClicked = true },
          onCheckForUpdates = { checkClicked = true },
          initialVersionCode = 8,
          releasesOverride = listOf(v8, v7),
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("changelog_header_card").assertIsDisplayed()
    composeTestRule.onNodeWithText("Pocket PDF v8.0").assertIsDisplayed()
    composeTestRule.onNodeWithTag("changelog_section_NEW_FEATURES").assertIsDisplayed()
    composeTestRule
      .onNodeWithTag("changelog_lazy_column")
      .performScrollToNode(hasTestTag("changelog_section_PERFORMANCE_OPTIMIZATIONS"))
    composeTestRule.onNodeWithTag("changelog_section_PERFORMANCE_OPTIMIZATIONS").assertIsDisplayed()
    // Empty categories for v8 must not be shown
    composeTestRule.onNodeWithTag("changelog_section_BUG_FIXES").assertDoesNotExist()

    // Scroll back up to Play Update action & version chips
    composeTestRule
      .onNodeWithTag("changelog_lazy_column")
      .performScrollToNode(hasTestTag("changelog_play_update_banner"))
    composeTestRule.onNodeWithTag("changelog_update_now_button").performClick()
    assertTrue(updateClicked)

    // Switch version to v7.0
    composeTestRule
      .onNodeWithTag("changelog_lazy_column")
      .performScrollToNode(hasTestTag("changelog_version_selector"))
    composeTestRule.onNodeWithTag("changelog_version_chip_7").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Pocket PDF v7.0").assertIsDisplayed()
    composeTestRule.onNodeWithTag("changelog_section_BUG_FIXES").assertIsDisplayed()
    composeTestRule.onNodeWithTag("changelog_section_NEW_FEATURES").assertDoesNotExist()

    // Top bar Check Now button triggers check
    composeTestRule.onNodeWithTag("changelog_check_updates_button").performClick()
    assertTrue(checkClicked)
  }

  @Test
  fun `smartInAppUpdateCard renders view full changelog button and triggers callback`() {
    var openedVersion: Int? = null
    val sampleRelease =
      ReleaseNotesEntry(
        versionCode = 8,
        versionName = "8.0",
        releaseDate = "2026-12-04",
        headline = "Smaller Download & Faster Editor",
        entries =
          listOf(
            ChangelogEntry(ChangelogCategory.NEW_FEATURES, "Added multi-format document viewer."),
            ChangelogEntry(ChangelogCategory.PERFORMANCE_OPTIMIZATIONS, "Reduced release AAB size."),
          ),
      )

    composeTestRule.setContent {
      PocketPdfTheme(darkTheme = false) {
        SmartInAppUpdateCard(
          state =
            InAppUpdateUiState.Available(
              availableVersionCode = 8,
              currentVersionName = "7.0",
              updateType = AppUpdateType.FLEXIBLE,
              isMandatory = false,
              totalBytes = 40L * 1024L * 1024L,
              stalenessDays = 1,
              whatsNewHighlights = sampleRelease.topHighlights(),
              releaseNotes = sampleRelease,
            ),
          onUpdateNow = {},
          onLater = {},
          onRestartToInstall = {},
          onRetryCheck = {},
          onViewChangelog = { openedVersion = it },
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("update_view_changelog_button").assertIsDisplayed().performClick()
    assertEquals(8, openedVersion)
  }

  @Test
  fun `settingsDialog exposes whats new and changelog entry row`() {
    var settingsChangelogOpened = false

    composeTestRule.setContent {
      PocketPdfTheme(darkTheme = false) {
        SettingsAndLanguageDialog(
          isOnline = true,
          onSelectLanguage = {},
          onOpenPrivacy = {},
          onOpenRewardCenter = {},
          onDismiss = {},
          onCheckForUpdates = {},
          onOpenChangelog = { settingsChangelogOpened = true },
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule
      .onNodeWithTag("settings_changelog_button")
      .performScrollTo()
      .assertIsDisplayed()
      .performClick()
    assertTrue(settingsChangelogOpened)
  }
}
