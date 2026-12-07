package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.ui.screens.ThemeStudioScreen
import com.example.ui.theme.CustomAppThemeSpec
import com.example.ui.theme.CustomAppThemeValidator
import com.example.ui.theme.CustomThemeValidationResult
import com.example.ui.theme.PocketPdfTheme
import com.example.ui.theme.SketchColorTheme
import com.example.ui.theme.ThemeApplyEffectOverlay
import com.example.ui.theme.ThemeBackgroundConfig
import com.example.ui.theme.ThemeBackgroundMode
import com.example.ui.theme.ThemeCardBorderMode
import com.example.ui.theme.ThemeFontPrefs
import com.example.ui.theme.colorSchemeForCustom
import com.example.ui.theme.computeRelativeLuminance
import com.example.ui.theme.contrastRatio
import com.example.ui.theme.darkColorSchemeFor
import com.example.ui.theme.identityForBuiltIn
import com.example.ui.theme.lightColorSchemeFor
import com.example.ui.theme.shapesForIdentity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ThemeSystemRedesignTest {

  @get:Rule val composeTestRule = createComposeRule()

  private lateinit var context: Context

  @Before
  fun setUp() {
    context = ApplicationProvider.getApplicationContext()
    context.getSharedPreferences(ThemeFontPrefs.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
    ThemeFontPrefs.syncFromContext(context)
  }

  @Test
  fun `fresh install defaults to Sumi Ink with charcoal washi palette and persists across sync`() {
    assertEquals(SketchColorTheme.SUMI_INK, ThemeFontPrefs.activeTheme.value)
    assertTrue(SketchColorTheme.SUMI_INK.defaultDarkMode)
    assertEquals(ThemeBackgroundMode.THEME_DEFAULT, ThemeFontPrefs.backgroundConfig.value.mode)
    assertNull(ThemeFontPrefs.activeCustomTheme.value)

    val darkScheme = darkColorSchemeFor(SketchColorTheme.SUMI_INK)
    assertTrue(
      "Sumi Ink background should have deep charcoal ink luminance",
      computeRelativeLuminance(darkScheme.background) < 0.05f,
    )
    assertTrue(contrastRatio(darkScheme.onBackground, darkScheme.background) >= 4.5f)
    assertTrue(contrastRatio(darkScheme.onSurface, darkScheme.surface) >= 4.5f)
  }

  @Test
  fun `legacy v1 and v2 theme IDs migrate cleanly to artistic 6-theme editions`() {
    // v1 legacy IDs
    assertEquals(SketchColorTheme.SUMI_INK, SketchColorTheme.fromId("CLASSIC_INK"))
    assertEquals(SketchColorTheme.CYANOTYPE_STUDIO, SketchColorTheme.fromId("COBALT_BLUEPRINT"))
    assertEquals(SketchColorTheme.BOTANICAL_PRESS, SketchColorTheme.fromId("MINT_NOTEBOOK"))
    assertEquals(SketchColorTheme.NOCTURNE_GOUACHE, SketchColorTheme.fromId("LAVENDER_JOURNAL"))
    assertEquals(SketchColorTheme.TERRACOTTA_ATELIER, SketchColorTheme.fromId("SUNSET_OCHRE"))

    // v2 legacy IDs
    assertEquals(SketchColorTheme.SUMI_INK, SketchColorTheme.fromId("DARK_NIGHT"))
    assertEquals(SketchColorTheme.BAUHAUS_PRINT, SketchColorTheme.fromId("PURE_LIGHT"))
    assertEquals(SketchColorTheme.NOCTURNE_GOUACHE, SketchColorTheme.fromId("NEON_GALAXY"))
    assertEquals(SketchColorTheme.BOTANICAL_PRESS, SketchColorTheme.fromId("EMERALD_FOREST"))
    assertEquals(SketchColorTheme.TERRACOTTA_ATELIER, SketchColorTheme.fromId("WARM_ELEGANCE"))
    assertEquals(SketchColorTheme.CYANOTYPE_STUDIO, SketchColorTheme.fromId("CYBER_BLUE"))
  }

  @Test
  fun `all 6 artistic editions define distinct borders motions effects and satisfy WCAG contrast in light and dark`() {
    val identities = SketchColorTheme.entries.map { identityForBuiltIn(it) }
    assertEquals(6, identities.map { it.cardBorderMode }.toSet().size)
    assertEquals(6, identities.map { it.motionProfile.style }.toSet().size)
    assertEquals(6, identities.map { it.motionProfile.applyEffect }.toSet().size)

    SketchColorTheme.entries.forEach { theme ->
      listOf(darkColorSchemeFor(theme), lightColorSchemeFor(theme)).forEach { scheme ->
        assertTrue(
          "${theme.displayName} onBackground contrast >= 4.5",
          contrastRatio(scheme.onBackground, scheme.background) >= 4.5f,
        )
        assertTrue(
          "${theme.displayName} onSurface contrast >= 4.5",
          contrastRatio(scheme.onSurface, scheme.surface) >= 4.5f,
        )
        assertTrue(
          "${theme.displayName} onPrimary contrast >= 4.5",
          contrastRatio(scheme.onPrimary, scheme.primary) >= 4.5f,
        )
      }
    }

    val cyanotypeShapes = shapesForIdentity(identityForBuiltIn(SketchColorTheme.CYANOTYPE_STUDIO))
    val botanicalShapes = shapesForIdentity(identityForBuiltIn(SketchColorTheme.BOTANICAL_PRESS))
    assertFalse(cyanotypeShapes.medium == botanicalShapes.medium)

    // Sumi Ink and Botanical Press remain preserved; the other 4 enforce clean classic modern geometry
    assertEquals("Sumi Ink", SketchColorTheme.SUMI_INK.displayName)
    assertEquals("Botanical Press", SketchColorTheme.BOTANICAL_PRESS.displayName)
    assertEquals("Alabaster Studio", SketchColorTheme.BAUHAUS_PRINT.displayName)
    assertEquals("Warm Ivory", SketchColorTheme.TERRACOTTA_ATELIER.displayName)
    assertEquals("Obsidian Indigo", SketchColorTheme.NOCTURNE_GOUACHE.displayName)
    assertEquals("Midnight Sapphire", SketchColorTheme.CYANOTYPE_STUDIO.displayName)

    identities.forEach { id ->
      assertEquals("${id.displayName} should have 0 wobble", 0f, id.cardWobbleDp.value, 0.001f)
      assertEquals("${id.displayName} should have 0 hard shadow offset", 0f, id.cardShadowOffset.value, 0.001f)
      assertEquals("${id.displayName} should have straight badges", 0f, id.badgeTiltDegrees, 0.001f)
      assertFalse("${id.displayName} FAB should not wobble", id.fabIsWobbly)
      assertFalse("${id.displayName} progress bar should be sleek", id.useSketchProgressBar)
    }
  }

  @Test
  fun `background modes and custom hex tint persist cleanly and reject invalid hex`() {
    ThemeFontPrefs.setBackgroundMode(context, ThemeBackgroundMode.SUBTLE_GRADIENT)
    assertFalse(ThemeFontPrefs.setCustomBackgroundColor(context, "not-a-hex"))
    assertEquals(ThemeBackgroundMode.SUBTLE_GRADIENT, ThemeFontPrefs.backgroundConfig.value.mode)

    assertTrue(ThemeFontPrefs.setCustomBackgroundColor(context, "#12182b"))
    ThemeFontPrefs.syncFromContext(context)
    assertEquals(ThemeBackgroundMode.CUSTOM_COLOR, ThemeFontPrefs.backgroundConfig.value.mode)
    assertEquals("#12182B", ThemeFontPrefs.backgroundConfig.value.customColorHex)
  }

  @Test
  fun `CustomAppThemeValidator accepts valid schema and rejects malicious or malformed inputs`() {
    val sample = CustomAppThemeValidator.sampleThemeJson()
    val validRes = CustomAppThemeValidator.parseAndValidate(sample)
    assertTrue(validRes is CustomThemeValidationResult.Valid)
    val spec = (validRes as CustomThemeValidationResult.Valid).spec
    assertEquals("CUSTOM_AURORA_VELVET", spec.id)

    val customScheme = colorSchemeForCustom(spec, darkTheme = spec.isDark)
    assertTrue(contrastRatio(customScheme.onBackground, customScheme.background) >= 4.5f)
    assertTrue(contrastRatio(customScheme.onPrimary, customScheme.primary) >= 4.5f)

    // Persist and restore custom theme
    ThemeFontPrefs.saveCustomTheme(context, spec, setAsActive = true)
    ThemeFontPrefs.syncFromContext(context)
    assertEquals(spec.id, ThemeFontPrefs.activeCustomTheme.value?.id)
    assertEquals(1, ThemeFontPrefs.savedCustomThemes.value.size)

    // Delete custom theme
    ThemeFontPrefs.deleteCustomTheme(context, spec.id)
    assertNull(ThemeFontPrefs.activeCustomTheme.value)

    // Unsafe / invalid payloads must be rejected cleanly
    assertTrue(
      CustomAppThemeValidator.parseAndValidate("""<script>alert(1)</script>""")
        is CustomThemeValidationResult.Invalid
    )
    assertTrue(
      CustomAppThemeValidator.parseAndValidate(sample.replace("#A78BFA", "https://evil.com"))
        is CustomThemeValidationResult.Invalid
    )
    assertTrue(
      CustomAppThemeValidator.parseAndValidate(sample.replace("Aurora Velvet", "eval(payload)"))
        is CustomThemeValidationResult.Invalid
    )
    assertTrue(
      CustomAppThemeValidator.parseAndValidate(sample.replace("#A78BFA", "#GGGGGG"))
        is CustomThemeValidationResult.Invalid
    )
    assertTrue(
      CustomAppThemeValidator.parseAndValidate("""{"schema":"other_v2","id":"x","name":"x","primaryHex":"#111111","secondaryHex":"#222222","backgroundHex":"#000000","surfaceHex":"#111111","surfaceVariantHex":"#222222"}""")
        is CustomThemeValidationResult.Invalid
    )
  }

  @Test
  fun `ThemeStudioScreen previews theme live before committing on Apply Theme`() {
    var appliedBuiltIn: SketchColorTheme? = null
    var appliedBg: ThemeBackgroundConfig? = null
    var savedSampleClicked = false

    composeTestRule.setContent {
      PocketPdfTheme {
        ThemeStudioScreen(
          activeTheme = SketchColorTheme.SUMI_INK,
          activeCustomTheme = null,
          savedCustomThemes = emptyList(),
          isDarkTheme = true,
          backgroundConfig = ThemeBackgroundConfig(),
          importCandidate = null,
          importError = null,
          onBack = {},
          onApplyBuiltInTheme = { theme, _, bg ->
            appliedBuiltIn = theme
            appliedBg = bg
          },
          onApplyCustomTheme = { _, _, _ -> },
          onImportCustomThemeUri = {},
          onPreviewSampleCustomTheme = { savedSampleClicked = true },
          onConfirmImportCandidate = {},
          onDismissImportCandidate = {},
          onDeleteCustomTheme = {},
          onSetWallpaperFromUri = {},
          onClearWallpaperImage = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("theme_studio_preview_stage").assertIsDisplayed()

    // Select Cyanotype Studio to preview live (must NOT apply until Apply button is pressed)
    composeTestRule
      .onNodeWithTag("theme_studio_screen")
      .performScrollToNode(hasTestTag("theme_studio_card_${SketchColorTheme.CYANOTYPE_STUDIO.id}"))
    composeTestRule.onNodeWithTag("theme_studio_card_${SketchColorTheme.CYANOTYPE_STUDIO.id}").performClick()
    composeTestRule.waitForIdle()
    assertNull(appliedBuiltIn)

    // Scroll back up to preview Apply Theme button and commit
    composeTestRule
      .onNodeWithTag("theme_studio_screen")
      .performScrollToNode(hasTestTag("theme_studio_apply_button"))
    composeTestRule.onNodeWithTag("theme_studio_apply_button").assertIsEnabled().performClick()
    composeTestRule.waitForIdle()

    assertEquals(SketchColorTheme.CYANOTYPE_STUDIO, appliedBuiltIn)
    assertNotNull(appliedBg)

    // Verify sample JSON helper triggers
    composeTestRule
      .onNodeWithTag("theme_studio_screen")
      .performScrollToNode(hasTestTag("theme_try_sample_button"))
    composeTestRule.onNodeWithTag("theme_try_sample_button").performClick()
    assertTrue(savedSampleClicked)
  }

  @Test
  fun `ThemeStudioScreen maps artistic editions to distinct card border modes`() {
    val editions =
      listOf(
        SketchColorTheme.SUMI_INK,
        SketchColorTheme.BAUHAUS_PRINT,
        SketchColorTheme.BOTANICAL_PRESS,
        SketchColorTheme.TERRACOTTA_ATELIER,
        SketchColorTheme.NOCTURNE_GOUACHE,
        SketchColorTheme.CYANOTYPE_STUDIO,
      )
    editions.forEach { edition ->
      assertEquals(
        when (edition) {
          SketchColorTheme.SUMI_INK -> ThemeCardBorderMode.SUMI_WASH
          SketchColorTheme.BAUHAUS_PRINT -> ThemeCardBorderMode.BAUHAUS_GRID
          SketchColorTheme.BOTANICAL_PRESS -> ThemeCardBorderMode.BOTANICAL_FOLIO
          SketchColorTheme.TERRACOTTA_ATELIER -> ThemeCardBorderMode.HAND_INKED_SKETCH
          SketchColorTheme.NOCTURNE_GOUACHE -> ThemeCardBorderMode.GOUACHE_FRAME
          SketchColorTheme.CYANOTYPE_STUDIO -> ThemeCardBorderMode.CYANOTYPE_PLATE
        },
        identityForBuiltIn(edition).cardBorderMode,
      )
    }
  }

  @Test
  fun `ThemeApplyEffectOverlay composes cleanly across all 6 theme transitions`() {
    var current = androidx.compose.runtime.mutableStateOf(SketchColorTheme.SUMI_INK)
    composeTestRule.setContent {
      PocketPdfTheme(colorTheme = current.value, darkTheme = current.value.defaultDarkMode) {
        ThemeApplyEffectOverlay(
          effectTriggerKey = current.value.id,
          skipInitialEmission = false,
        )
      }
    }
    composeTestRule.waitForIdle()
    SketchColorTheme.entries.forEach { theme ->
      current.value = theme
      composeTestRule.waitForIdle()
    }
  }
}
