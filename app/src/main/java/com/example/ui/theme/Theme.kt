package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

val LocalIsDarkSketchTheme = compositionLocalOf { true }
val LocalSketchColorTheme = compositionLocalOf { SketchColorTheme.SUMI_INK }
val LocalAppFontStyle = compositionLocalOf { AppFontStyle.SKETCH_HAND }

fun darkColorSchemeFor(theme: SketchColorTheme): ColorScheme =
  when (theme) {
    SketchColorTheme.SUMI_INK ->
      darkColorScheme(
        primary = SumiPrimaryDark,
        onPrimary = SumiOnPrimaryDark,
        primaryContainer = SumiPrimaryContainerDark,
        onPrimaryContainer = SumiOnPrimaryContainerDark,
        secondary = SumiSecondaryDark,
        onSecondary = SumiOnSecondaryDark,
        secondaryContainer = SumiSecondaryContainerDark,
        onSecondaryContainer = SumiOnSecondaryContainerDark,
        tertiary = SumiTertiaryDark,
        onTertiary = Color(0xFF0A2319),
        tertiaryContainer = Color(0xFF1F382C),
        onTertiaryContainer = Color(0xFFDDF0E6),
        background = SumiBgDark,
        onBackground = SumiOnSurfaceDark,
        surface = SumiSurfaceDark,
        onSurface = SumiOnSurfaceDark,
        surfaceVariant = SumiSurfaceVariantDark,
        onSurfaceVariant = SumiOnSurfaceVariantDark,
        surfaceContainerLowest = Color(0xFF0F0E0C),
        surfaceContainerLow = SumiSurfaceDark,
        surfaceContainer = SumiSurfaceVariantDark,
        surfaceContainerHigh = SumiSurfaceHighDark,
        outline = SumiOutlineDark,
        outlineVariant = SumiOutlineVariantDark,
        error = Color(0xFFF87171),
        onError = Color(0xFF450A0A),
        errorContainer = RoseContainerDark,
        onErrorContainer = Color(0xFFFEE2E2),
      )

    SketchColorTheme.BAUHAUS_PRINT ->
      darkColorScheme(
        primary = Color(0xFF60A5FA),
        onPrimary = Color(0xFF06183A),
        primaryContainer = Color(0xFF172554),
        onPrimaryContainer = Color(0xFFDBEAFE),
        secondary = Color(0xFF94A3B8),
        onSecondary = Color(0xFF0F172A),
        secondaryContainer = Color(0xFF1E293B),
        onSecondaryContainer = Color(0xFFE2E8F0),
        tertiary = Color(0xFF2DD4BF),
        onTertiary = Color(0xFF042F2E),
        tertiaryContainer = Color(0xFF134E4A),
        onTertiaryContainer = Color(0xFFCCFBF1),
        background = Color(0xFF0B0F17),
        onBackground = Color(0xFFF1F5F9),
        surface = Color(0xFF131924),
        onSurface = Color(0xFFF1F5F9),
        surfaceVariant = Color(0xFF1C2434),
        onSurfaceVariant = Color(0xFF94A3B8),
        surfaceContainerLowest = Color(0xFF070A10),
        surfaceContainerLow = Color(0xFF131924),
        surfaceContainer = Color(0xFF1C2434),
        surfaceContainerHigh = Color(0xFF253044),
        outline = Color(0xFF334155),
        outlineVariant = Color(0xFF1E293B),
        error = Color(0xFFF87171),
        onError = Color(0xFF450A0A),
        errorContainer = RoseContainerDark,
      )

    SketchColorTheme.BOTANICAL_PRESS ->
      darkColorScheme(
        primary = Color(0xFF7EC49E),
        onPrimary = Color(0xFF072214),
        primaryContainer = Color(0xFF19422C),
        onPrimaryContainer = Color(0xFFD5F0E0),
        secondary = Color(0xFFA3C585),
        onSecondary = Color(0xFF15220B),
        secondaryContainer = Color(0xFF2B3F1D),
        onSecondaryContainer = Color(0xFFE3F2D5),
        tertiary = Color(0xFFE0A765),
        onTertiary = Color(0xFF2D1904),
        tertiaryContainer = Color(0xFF4D2E0D),
        onTertiaryContainer = Color(0xFFFAE6CE),
        background = Color(0xFF0F1713),
        onBackground = Color(0xFFEAF2EC),
        surface = Color(0xFF17231C),
        onSurface = Color(0xFFEAF2EC),
        surfaceVariant = Color(0xFF213127),
        onSurfaceVariant = Color(0xFFB3C7B9),
        surfaceContainerLowest = Color(0xFF0B120E),
        surfaceContainerLow = Color(0xFF17231C),
        surfaceContainer = Color(0xFF213127),
        surfaceContainerHigh = Color(0xFF2C4034),
        outline = Color(0xFF5E7E69),
        outlineVariant = Color(0xFF2F4437),
        error = Color(0xFFF87171),
        onError = Color(0xFF450A0A),
        errorContainer = RoseContainerDark,
      )

    SketchColorTheme.TERRACOTTA_ATELIER ->
      darkColorScheme(
        primary = InkCoralDark,
        onPrimary = OnInkCoralDark,
        primaryContainer = InkCoralContainerDark,
        onPrimaryContainer = OnInkCoralContainerDark,
        secondary = InkSkyDark,
        onSecondary = OnInkSkyDark,
        secondaryContainer = InkSkyContainerDark,
        onSecondaryContainer = OnInkSkyContainerDark,
        tertiary = InkMintDark,
        onTertiary = OnInkMintDark,
        tertiaryContainer = InkMintContainerDark,
        onTertiaryContainer = OnInkMintContainerDark,
        background = SketchPadDark,
        onBackground = OnSketchPadDark,
        surface = SketchCardDark,
        onSurface = OnSketchCardDark,
        surfaceVariant = SketchMarginDark,
        onSurfaceVariant = OnSketchMarginDark,
        surfaceContainerLowest = SketchPadDark,
        surfaceContainerLow = SketchCardDark,
        surfaceContainer = SketchMarginDark,
        surfaceContainerHigh = Color(0xFF3E3126),
        outline = ChalkStrokeDark,
        outlineVariant = ChalkLineDark,
        error = RoseError,
        errorContainer = RoseContainerDark,
      )

    SketchColorTheme.NOCTURNE_GOUACHE ->
      darkColorScheme(
        primary = Color(0xFF818CF8),
        onPrimary = Color(0xFF0D1138),
        primaryContainer = Color(0xFF232A61),
        onPrimaryContainer = Color(0xFFE0E7FF),
        secondary = Color(0xFF38BDF8),
        onSecondary = Color(0xFF042133),
        secondaryContainer = Color(0xFF13344D),
        onSecondaryContainer = Color(0xFFE0F2FE),
        tertiary = Color(0xFF2DD4BF),
        onTertiary = Color(0xFF032824),
        tertiaryContainer = Color(0xFF113D38),
        onTertiaryContainer = Color(0xFFCCFBF1),
        background = Color(0xFF0B0E14),
        onBackground = Color(0xFFF1F5F9),
        surface = Color(0xFF131822),
        onSurface = Color(0xFFF1F5F9),
        surfaceVariant = Color(0xFF1B2230),
        onSurfaceVariant = Color(0xFF9AA5B8),
        surfaceContainerLowest = Color(0xFF07090E),
        surfaceContainerLow = Color(0xFF131822),
        surfaceContainer = Color(0xFF1B2230),
        surfaceContainerHigh = Color(0xFF242D3F),
        outline = Color(0xFF3B465E),
        outlineVariant = Color(0xFF222B3B),
        error = Color(0xFFFB7185),
        onError = Color(0xFF4C0519),
        errorContainer = RoseContainerDark,
      )

    SketchColorTheme.CYANOTYPE_STUDIO ->
      darkColorScheme(
        primary = Color(0xFF60A5FA),
        onPrimary = Color(0xFF071D3D),
        primaryContainer = Color(0xFF17325C),
        onPrimaryContainer = Color(0xFFDBEAFE),
        secondary = Color(0xFF38BDF8),
        onSecondary = Color(0xFF052033),
        secondaryContainer = Color(0xFF123554),
        onSecondaryContainer = Color(0xFFE0F2FE),
        tertiary = Color(0xFFCBD5E1),
        onTertiary = Color(0xFF0F172A),
        tertiaryContainer = Color(0xFF28374F),
        onTertiaryContainer = Color(0xFFF1F5F9),
        background = Color(0xFF0A111E),
        onBackground = Color(0xFFEFF6FF),
        surface = Color(0xFF111B2E),
        onSurface = Color(0xFFEFF6FF),
        surfaceVariant = Color(0xFF192740),
        onSurfaceVariant = Color(0xFFA3B8D4),
        surfaceContainerLowest = Color(0xFF070C16),
        surfaceContainerLow = Color(0xFF111B2E),
        surfaceContainer = Color(0xFF192740),
        surfaceContainerHigh = Color(0xFF223454),
        outline = Color(0xFF314669),
        outlineVariant = Color(0xFF1E2F4A),
        error = Color(0xFFFB7185),
        onError = Color(0xFF4C0519),
        errorContainer = RoseContainerDark,
      )
  }

fun lightColorSchemeFor(theme: SketchColorTheme): ColorScheme =
  when (theme) {
    SketchColorTheme.SUMI_INK ->
      lightColorScheme(
        primary = Color(0xFFB83B2B),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFF9E0DC),
        onPrimaryContainer = Color(0xFF4D130B),
        secondary = Color(0xFF7D623B),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFEFE6D6),
        onSecondaryContainer = Color(0xFF332613),
        tertiary = Color(0xFF3A6B58),
        onTertiary = Color(0xFFFFFFFF),
        tertiaryContainer = Color(0xFFD9EDE4),
        onTertiaryContainer = Color(0xFF123025),
        background = Color(0xFFF5F2EB),
        onBackground = Color(0xFF1A1815),
        surface = Color(0xFFFDFBF7),
        onSurface = Color(0xFF1A1815),
        surfaceVariant = Color(0xFFEBE5D9),
        onSurfaceVariant = Color(0xFF544E45),
        surfaceContainerLowest = Color(0xFFF5F2EB),
        surfaceContainerLow = Color(0xFFFDFBF7),
        surfaceContainer = Color(0xFFEBE5D9),
        surfaceContainerHigh = Color(0xFFDFD7C8),
        outline = Color(0xFF787064),
        outlineVariant = Color(0xFFD5CCB9),
        error = RoseError,
        errorContainer = RoseContainerLight,
      )

    SketchColorTheme.BAUHAUS_PRINT ->
      lightColorScheme(
        primary = Color(0xFF1D4ED8),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFDBEAFE),
        onPrimaryContainer = Color(0xFF1E3A8A),
        secondary = Color(0xFF334155),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFE2E8F0),
        onSecondaryContainer = Color(0xFF0F172A),
        tertiary = Color(0xFF0F766E),
        onTertiary = Color(0xFFFFFFFF),
        tertiaryContainer = Color(0xFFCCFBF1),
        onTertiaryContainer = Color(0xFF115E59),
        background = Color(0xFFF8FAFC),
        onBackground = Color(0xFF0F172A),
        surface = Color(0xFFFFFFFF),
        onSurface = Color(0xFF0F172A),
        surfaceVariant = Color(0xFFF1F5F9),
        onSurfaceVariant = Color(0xFF475569),
        surfaceContainerLowest = Color(0xFFF8FAFC),
        surfaceContainerLow = Color(0xFFFFFFFF),
        surfaceContainer = Color(0xFFF1F5F9),
        surfaceContainerHigh = Color(0xFFE2E8F0),
        outline = Color(0xFFCBD5E1),
        outlineVariant = Color(0xFFE2E8F0),
        error = RoseError,
        errorContainer = RoseContainerLight,
      )

    SketchColorTheme.BOTANICAL_PRESS ->
      lightColorScheme(
        primary = Color(0xFF275A41),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFDCEBDB),
        onPrimaryContainer = Color(0xFF123322),
        secondary = Color(0xFF4F6F46),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFE3EFE0),
        onSecondaryContainer = Color(0xFF22361C),
        tertiary = Color(0xFF9A5518),
        onTertiary = Color(0xFFFFFFFF),
        tertiaryContainer = Color(0xFFF9E5CE),
        onTertiaryContainer = Color(0xFF4A2506),
        background = Color(0xFFF3F6EF),
        onBackground = Color(0xFF16241B),
        surface = Color(0xFFFCFDF9),
        onSurface = Color(0xFF16241B),
        surfaceVariant = Color(0xFFE4ECE0),
        onSurfaceVariant = Color(0xFF3E5445),
        surfaceContainerLowest = Color(0xFFF3F6EF),
        surfaceContainerLow = Color(0xFFFCFDF9),
        surfaceContainer = Color(0xFFE4ECE0),
        surfaceContainerHigh = Color(0xFFD5E2CF),
        outline = Color(0xFF4F6E5A),
        outlineVariant = Color(0xFFC3D5C5),
        error = RoseError,
        errorContainer = RoseContainerLight,
      )

    SketchColorTheme.TERRACOTTA_ATELIER ->
      lightColorScheme(
        primary = InkCrimsonLight,
        onPrimary = OnInkCrimsonLight,
        primaryContainer = InkCrimsonContainerLight,
        onPrimaryContainer = OnInkCrimsonContainerLight,
        secondary = InkCobaltLight,
        onSecondary = OnInkCobaltLight,
        secondaryContainer = InkCobaltContainerLight,
        onSecondaryContainer = OnInkCobaltContainerLight,
        tertiary = InkSageLight,
        onTertiary = OnInkSageLight,
        tertiaryContainer = InkSageContainerLight,
        onTertiaryContainer = OnInkSageContainerLight,
        background = SketchPaperLight,
        onBackground = OnSketchPaperLight,
        surface = SketchCardLight,
        onSurface = OnSketchCardLight,
        surfaceVariant = SketchMarginLight,
        onSurfaceVariant = OnSketchMarginLight,
        surfaceContainerLowest = SketchPaperLight,
        surfaceContainerLow = Color(0xFFFFFFFF),
        surfaceContainer = SketchMarginLight,
        surfaceContainerHigh = Color(0xFFEAE3D8),
        outline = InkStrokeLight,
        outlineVariant = PencilLineLight,
        error = RoseError,
        errorContainer = RoseContainerLight,
      )

    SketchColorTheme.NOCTURNE_GOUACHE ->
      lightColorScheme(
        primary = Color(0xFF4F46E5),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFE0E7FF),
        onPrimaryContainer = Color(0xFF1E1B4B),
        secondary = Color(0xFF0284C7),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFE0F2FE),
        onSecondaryContainer = Color(0xFF0C4A6E),
        tertiary = Color(0xFF0D9488),
        onTertiary = Color(0xFFFFFFFF),
        tertiaryContainer = Color(0xFFCCFBF1),
        onTertiaryContainer = Color(0xFF134E4A),
        background = Color(0xFFF6F7FB),
        onBackground = Color(0xFF0F172A),
        surface = Color(0xFFFFFFFF),
        onSurface = Color(0xFF0F172A),
        surfaceVariant = Color(0xFFECEFF7),
        onSurfaceVariant = Color(0xFF475569),
        surfaceContainerLowest = Color(0xFFF6F7FB),
        surfaceContainerLow = Color(0xFFFFFFFF),
        surfaceContainer = Color(0xFFECEFF7),
        surfaceContainerHigh = Color(0xFFDFE4F2),
        outline = Color(0xFFCBD5E1),
        outlineVariant = Color(0xFFE2E8F0),
        error = RoseError,
        errorContainer = RoseContainerLight,
      )

    SketchColorTheme.CYANOTYPE_STUDIO ->
      lightColorScheme(
        primary = Color(0xFF0F4C81),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFDBEAFE),
        onPrimaryContainer = Color(0xFF0A2E52),
        secondary = Color(0xFF0284C7),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFE0F2FE),
        onSecondaryContainer = Color(0xFF0C4A6E),
        tertiary = Color(0xFF475569),
        onTertiary = Color(0xFFFFFFFF),
        tertiaryContainer = Color(0xFFE2E8F0),
        onTertiaryContainer = Color(0xFF1E293B),
        background = Color(0xFFF4F7FB),
        onBackground = Color(0xFF0B192C),
        surface = Color(0xFFFFFFFF),
        onSurface = Color(0xFF0B192C),
        surfaceVariant = Color(0xFFE8EEF7),
        onSurfaceVariant = Color(0xFF3D5270),
        surfaceContainerLowest = Color(0xFFF4F7FB),
        surfaceContainerLow = Color(0xFFFFFFFF),
        surfaceContainer = Color(0xFFE8EEF7),
        surfaceContainerHigh = Color(0xFFDAE3F2),
        outline = Color(0xFFC4D2E6),
        outlineVariant = Color(0xFFDCE5F2),
        error = RoseError,
        errorContainer = RoseContainerLight,
      )
  }

fun colorSchemeForCustom(
  spec: CustomAppThemeSpec,
  darkTheme: Boolean = spec.isDark,
): ColorScheme {
  val primary = parseHexColorOrNull(spec.primaryHex) ?: SumiPrimaryDark
  val secondary = parseHexColorOrNull(spec.secondaryHex) ?: SumiSecondaryDark
  val tertiary = parseHexColorOrNull(spec.tertiaryHex) ?: SumiTertiaryDark

  val rawBg = parseHexColorOrNull(spec.backgroundHex) ?: SumiBgDark
  val rawSurface = parseHexColorOrNull(spec.surfaceHex) ?: SumiSurfaceDark
  val rawSurfaceVar = parseHexColorOrNull(spec.surfaceVariantHex) ?: SumiSurfaceVariantDark
  val outline = parseHexColorOrNull(spec.outlineHex) ?: SumiOutlineDark

  val bg =
    if (darkTheme == spec.isDark) rawBg
    else if (darkTheme) lerp(rawBg, Color(0xFF141311), 0.78f)
    else lerp(rawBg, Color(0xFFF8F6F0), 0.84f)

  val surface =
    if (darkTheme == spec.isDark) rawSurface
    else if (darkTheme) lerp(rawSurface, Color(0xFF1E1C19), 0.78f)
    else lerp(rawSurface, Color(0xFFFFFFFF), 0.86f)

  val surfaceVariant =
    if (darkTheme == spec.isDark) rawSurfaceVar
    else if (darkTheme) lerp(rawSurfaceVar, Color(0xFF282521), 0.78f)
    else lerp(rawSurfaceVar, Color(0xFFECE9E0), 0.82f)

  val onPrimary = ensureAccessibleForeground(Color.White, primary)
  val onSecondary = ensureAccessibleForeground(Color.White, secondary)
  val onTertiary = ensureAccessibleForeground(Color.White, tertiary)
  val onBg = ensureAccessibleForeground(if (darkTheme) Color(0xFFF3EFE7) else Color(0xFF141311), bg)
  val onSurface = ensureAccessibleForeground(if (darkTheme) Color(0xFFF3EFE7) else Color(0xFF141311), surface)
  val onSurfaceVariant =
    ensureAccessibleForeground(if (darkTheme) Color(0xFFC4BCB0) else Color(0xFF4B4A45), surfaceVariant)

  val primaryContainer = lerp(surfaceVariant, primary, if (darkTheme) 0.34f else 0.20f)
  val onPrimaryContainer = ensureAccessibleForeground(onSurface, primaryContainer)
  val secondaryContainer = lerp(surfaceVariant, secondary, if (darkTheme) 0.30f else 0.18f)
  val onSecondaryContainer = ensureAccessibleForeground(onSurface, secondaryContainer)
  val tertiaryContainer = lerp(surfaceVariant, tertiary, if (darkTheme) 0.28f else 0.16f)
  val onTertiaryContainer = ensureAccessibleForeground(onSurface, tertiaryContainer)

  return if (darkTheme) {
    darkColorScheme(
      primary = primary,
      onPrimary = onPrimary,
      primaryContainer = primaryContainer,
      onPrimaryContainer = onPrimaryContainer,
      secondary = secondary,
      onSecondary = onSecondary,
      secondaryContainer = secondaryContainer,
      onSecondaryContainer = onSecondaryContainer,
      tertiary = tertiary,
      onTertiary = onTertiary,
      tertiaryContainer = tertiaryContainer,
      onTertiaryContainer = onTertiaryContainer,
      background = bg,
      onBackground = onBg,
      surface = surface,
      onSurface = onSurface,
      surfaceVariant = surfaceVariant,
      onSurfaceVariant = onSurfaceVariant,
      surfaceContainerLowest = bg,
      surfaceContainerLow = surface,
      surfaceContainer = surfaceVariant,
      surfaceContainerHigh = lerp(surfaceVariant, Color.White, 0.08f),
      outline = outline,
      outlineVariant = lerp(outline, surface, 0.55f),
      error = Color(0xFFF87171),
      errorContainer = RoseContainerDark,
    )
  } else {
    lightColorScheme(
      primary = primary,
      onPrimary = onPrimary,
      primaryContainer = primaryContainer,
      onPrimaryContainer = onPrimaryContainer,
      secondary = secondary,
      onSecondary = onSecondary,
      secondaryContainer = secondaryContainer,
      onSecondaryContainer = onSecondaryContainer,
      tertiary = tertiary,
      onTertiary = onTertiary,
      tertiaryContainer = tertiaryContainer,
      onTertiaryContainer = onTertiaryContainer,
      background = bg,
      onBackground = onBg,
      surface = surface,
      onSurface = onSurface,
      surfaceVariant = surfaceVariant,
      onSurfaceVariant = onSurfaceVariant,
      surfaceContainerLowest = bg,
      surfaceContainerLow = surface,
      surfaceContainer = surfaceVariant,
      surfaceContainerHigh = lerp(surfaceVariant, Color.Black, 0.06f),
      outline = outline,
      outlineVariant = lerp(outline, surface, 0.65f),
      error = RoseError,
      errorContainer = RoseContainerLight,
    )
  }
}

val AppShapes =
  Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(11.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
  )

@Composable
fun PocketPdfTheme(
  darkTheme: Boolean = SketchColorTheme.DEFAULT_THEME.defaultDarkMode,
  language: AppLanguage = AppLanguage.ENGLISH,
  colorTheme: SketchColorTheme = SketchColorTheme.SUMI_INK,
  fontStyle: AppFontStyle = AppFontStyle.SKETCH_HAND,
  customTheme: CustomAppThemeSpec? = null,
  backgroundConfig: ThemeBackgroundConfig = ThemeBackgroundConfig(),
  content: @Composable () -> Unit,
) {
  val colorScheme =
    remember(customTheme, darkTheme, colorTheme) {
      if (customTheme != null) {
        colorSchemeForCustom(customTheme, darkTheme = darkTheme)
      } else if (darkTheme) {
        darkColorSchemeFor(colorTheme)
      } else {
        lightColorSchemeFor(colorTheme)
      }
    }

  val reducedMotion = rememberPrefersReducedMotion()

  val identity =
    remember(customTheme, colorTheme, darkTheme) {
      if (customTheme != null) {
        identityForCustom(customTheme, darkOverride = darkTheme)
      } else {
        identityForBuiltIn(colorTheme, isDark = darkTheme)
      }
    }

  val shapes = remember(identity) { shapesForIdentity(identity) }
  val typography = remember(fontStyle) { typographyFor(fontStyle) }
  val strings = remember(language) { stringsFor(language) }
  val layoutDir = if (language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
  val view = LocalView.current
  if (!view.isInEditMode) {
    LaunchedEffect(view, darkTheme) {
      val window = (view.context as? Activity)?.window ?: return@LaunchedEffect
      val controller = WindowCompat.getInsetsController(window, view)
      controller.isAppearanceLightStatusBars = !darkTheme
      controller.isAppearanceLightNavigationBars = !darkTheme
    }
  }

  CompositionLocalProvider(
    LocalIsDarkSketchTheme provides darkTheme,
    LocalAppLanguage provides language,
    LocalAppStrings provides strings,
    LocalSketchColorTheme provides colorTheme,
    LocalAppFontStyle provides fontStyle,
    LocalPocketThemeIdentity provides identity,
    LocalThemeBackgroundConfig provides backgroundConfig,
    LocalActiveCustomTheme provides customTheme,
    LocalPrefersReducedMotion provides reducedMotion,
    LocalLayoutDirection provides layoutDir,
  ) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = typography,
      shapes = shapes,
      content = content,
    )
  }
}
