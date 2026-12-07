package com.example.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

enum class ThemeCardBorderMode {
  SUMI_WASH,
  BAUHAUS_GRID,
  BOTANICAL_FOLIO,
  HAND_INKED_SKETCH,
  GOUACHE_FRAME,
  CYANOTYPE_PLATE;

  companion object {
    fun fromNameOrLegacy(raw: String?): ThemeCardBorderMode? =
      when (raw?.trim()) {
        "REFINED_HAIRLINE" -> SUMI_WASH
        "CLEAN_MINIMAL" -> BAUHAUS_GRID
        "ORGANIC_BOTANICAL" -> BOTANICAL_FOLIO
        "HAND_INKED_SKETCH" -> HAND_INKED_SKETCH
        "NEON_GLOW" -> GOUACHE_FRAME
        "CYBER_HUD" -> CYANOTYPE_PLATE
        else -> entries.firstOrNull { it.name == raw?.trim() }
      }
  }
}

enum class ThemeButtonStyleMode {
  SUMI_MATTE,
  BAUHAUS_BLOCK,
  BOTANICAL_PILL,
  LETTERPRESS_INK,
  GOUACHE_SOFT,
  CYANOTYPE_DRAFT,
}

enum class ThemeDividerMode {
  BRUSH_TAPER,
  ARCHITECTURAL_RULE,
  BOTANICAL_VINE,
  INK_WAVE,
  GALLERY_DOUBLE_RULE,
  DRAFTING_TICKS,
}

enum class ThemeMotionStyle {
  SUMI_ZEN,
  BAUHAUS_SNAP,
  BOTANICAL_SWAY,
  LETTERPRESS_STAMP,
  GOUACHE_GLIDE,
  DRAFTING_SLIDE,
}

enum class ThemeApplyEffectStyle {
  INK_BLOOM,
  GEOMETRIC_CURTAIN,
  PETAL_RIPPLE,
  PAPER_STAMP_PULSE,
  VELVET_SWEEP,
  BLUEPRINT_SCAN,
}

data class ThemeMotionProfile(
  val style: ThemeMotionStyle,
  val applyEffect: ThemeApplyEffectStyle,
  val springDamping: Float,
  val springStiffness: Float,
  val enterDurationMs: Int,
  val exitDurationMs: Int,
  val pressedScale: Float,
  val entranceOffsetDp: Float,
  val entranceScaleStart: Float,
)

enum class ThemeBackgroundMode(
  val id: String,
  val displayName: String,
  val description: String,
) {
  THEME_DEFAULT(
    id = "THEME_DEFAULT",
    displayName = "Theme Atmosphere",
    description = "Signature surface wash & lightweight artistic texture of your selected theme",
  ),
  SOLID(
    id = "SOLID",
    displayName = "Solid Clean",
    description = "Flat pure paper color backdrop for maximum reading focus",
  ),
  SUBTLE_GRADIENT(
    id = "SUBTLE_GRADIENT",
    displayName = "Subtle Wash",
    description = "Gentle two-tone watercolor wash matched to your theme palette",
  ),
  TEXTURED(
    id = "TEXTURED",
    displayName = "Artist Texture",
    description = "Washi grain, Swiss grid, herbarium linen, dot paper, canvas, or cyanotype",
  ),
  CUSTOM_COLOR(
    id = "CUSTOM_COLOR",
    displayName = "Custom Tint",
    description = "Pick a custom background tint with automatic contrast protection",
  ),
  CUSTOM_IMAGE(
    id = "CUSTOM_IMAGE",
    displayName = "Wallpaper Photo",
    description = "Use your own photo with an automatic adaptive readability scrim",
  );

  companion object {
    fun fromId(id: String?): ThemeBackgroundMode =
      entries.firstOrNull { it.id == id } ?: THEME_DEFAULT
  }
}

enum class BackgroundTextureKind {
  WASHI_GRAIN,
  SWISS_GRID,
  HERBARIUM_LINEN,
  SKETCH_PAPER,
  CANVAS_WEAVE,
  CYANOTYPE_PAPER,
}

data class ThemeBackgroundConfig(
  val mode: ThemeBackgroundMode = ThemeBackgroundMode.THEME_DEFAULT,
  val customColorHex: String = "#141311",
  val customImagePath: String? = null,
)

data class PocketThemeIdentity(
  val themeId: String,
  val displayName: String,
  val subtitle: String,
  val atmosphereTag: String,
  val isDark: Boolean,
  val isCustomImported: Boolean = false,
  val cardBorderMode: ThemeCardBorderMode,
  val cardCornerRadius: Dp,
  val cardStrokeWidth: Dp,
  val cardShadowOffset: Dp,
  val cardElevationDp: Dp,
  val cardWobbleDp: Dp,
  val glowColor: Color,
  val glowAlpha: Float,
  val accentRimColor: Color,
  val buttonStyleMode: ThemeButtonStyleMode,
  val buttonShape: Shape,
  val cardShape: Shape,
  val badgeRadius: Dp,
  val badgeTiltDegrees: Float,
  val dividerMode: ThemeDividerMode,
  val defaultBgMode: ThemeBackgroundMode,
  val textureKind: BackgroundTextureKind,
  val gradientTop: Color,
  val gradientBottom: Color,
  val textureTint: Color,
  val textureAlpha: Float,
  val heroAccentColor: Color,
  val onHeroAccentColor: Color,
  val badgeHighlightColor: Color,
  val onBadgeHighlightColor: Color,
  val fabContainerColor: Color,
  val fabContentColor: Color,
  val fabBorderColor: Color,
  val fabIsWobbly: Boolean,
  val useSketchProgressBar: Boolean,
  val motionProfile: ThemeMotionProfile,
)

val LocalPocketThemeIdentity =
  compositionLocalOf {
    identityForBuiltIn(SketchColorTheme.SUMI_INK, isDark = true)
  }

val LocalThemeBackgroundConfig =
  compositionLocalOf { ThemeBackgroundConfig() }

val LocalActiveCustomTheme =
  compositionLocalOf<CustomAppThemeSpec?> { null }

fun computeRelativeLuminance(color: Color): Float {
  fun channel(c: Float): Float =
    if (c <= 0.03928f) c / 12.92f else ((c + 0.055f) / 1.055f).pow(2.4f)
  val r = channel(color.red)
  val g = channel(color.green)
  val b = channel(color.blue)
  return 0.2126f * r + 0.7152f * g + 0.0722f * b
}

fun contrastRatio(foreground: Color, background: Color): Float {
  val l1 = computeRelativeLuminance(foreground)
  val l2 = computeRelativeLuminance(background)
  val bright = max(l1, l2)
  val dark = min(l1, l2)
  return (bright + 0.05f) / (dark + 0.05f)
}

fun ensureAccessibleForeground(
  preferred: Color,
  background: Color,
  minRatio: Float = 4.5f,
): Color {
  if (contrastRatio(preferred, background) >= minRatio) return preferred
  val lightInk = Color(0xFFF8F6F0)
  val darkInk = Color(0xFF141311)
  return if (contrastRatio(lightInk, background) >= contrastRatio(darkInk, background)) {
    lightInk
  } else {
    darkInk
  }
}

fun parseHexColorOrNull(hex: String?): Color? {
  if (hex.isNullOrBlank()) return null
  val trimmed = hex.trim()
  if (!Regex("^#[0-9A-Fa-f]{6}([0-9A-Fa-f]{2})?$").matches(trimmed)) return null
  return runCatching { Color(android.graphics.Color.parseColor(trimmed)) }.getOrNull()
}

fun motionProfileForMode(mode: ThemeCardBorderMode): ThemeMotionProfile =
  when (mode) {
    ThemeCardBorderMode.SUMI_WASH ->
      ThemeMotionProfile(
        style = ThemeMotionStyle.SUMI_ZEN,
        applyEffect = ThemeApplyEffectStyle.INK_BLOOM,
        springDamping = 0.88f,
        springStiffness = 360f,
        enterDurationMs = 240,
        exitDurationMs = 180,
        pressedScale = 0.968f,
        entranceOffsetDp = 12f,
        entranceScaleStart = 0.985f,
      )

    ThemeCardBorderMode.BAUHAUS_GRID ->
      ThemeMotionProfile(
        style = ThemeMotionStyle.BAUHAUS_SNAP,
        applyEffect = ThemeApplyEffectStyle.GEOMETRIC_CURTAIN,
        springDamping = 0.78f,
        springStiffness = 540f,
        enterDurationMs = 175,
        exitDurationMs = 140,
        pressedScale = 0.952f,
        entranceOffsetDp = 16f,
        entranceScaleStart = 0.98f,
      )

    ThemeCardBorderMode.BOTANICAL_FOLIO ->
      ThemeMotionProfile(
        style = ThemeMotionStyle.BOTANICAL_SWAY,
        applyEffect = ThemeApplyEffectStyle.PETAL_RIPPLE,
        springDamping = 0.76f,
        springStiffness = 280f,
        enterDurationMs = 265,
        exitDurationMs = 195,
        pressedScale = 0.972f,
        entranceOffsetDp = 10f,
        entranceScaleStart = 0.96f,
      )

    ThemeCardBorderMode.HAND_INKED_SKETCH ->
      ThemeMotionProfile(
        style = ThemeMotionStyle.LETTERPRESS_STAMP,
        applyEffect = ThemeApplyEffectStyle.PAPER_STAMP_PULSE,
        springDamping = 0.66f,
        springStiffness = 420f,
        enterDurationMs = 210,
        exitDurationMs = 160,
        pressedScale = 0.955f,
        entranceOffsetDp = 14f,
        entranceScaleStart = 0.965f,
      )

    ThemeCardBorderMode.GOUACHE_FRAME ->
      ThemeMotionProfile(
        style = ThemeMotionStyle.GOUACHE_GLIDE,
        applyEffect = ThemeApplyEffectStyle.VELVET_SWEEP,
        springDamping = 0.92f,
        springStiffness = 265f,
        enterDurationMs = 275,
        exitDurationMs = 200,
        pressedScale = 0.970f,
        entranceOffsetDp = 18f,
        entranceScaleStart = 0.985f,
      )

    ThemeCardBorderMode.CYANOTYPE_PLATE ->
      ThemeMotionProfile(
        style = ThemeMotionStyle.DRAFTING_SLIDE,
        applyEffect = ThemeApplyEffectStyle.BLUEPRINT_SCAN,
        springDamping = 0.85f,
        springStiffness = 490f,
        enterDurationMs = 190,
        exitDurationMs = 145,
        pressedScale = 0.958f,
        entranceOffsetDp = 18f,
        entranceScaleStart = 0.99f,
      )
  }

fun identityForBuiltIn(
  theme: SketchColorTheme,
  isDark: Boolean = theme.defaultDarkMode,
): PocketThemeIdentity =
  when (theme) {
    SketchColorTheme.SUMI_INK ->
      PocketThemeIdentity(
        themeId = theme.id,
        displayName = theme.displayName,
        subtitle = theme.subtitle,
        atmosphereTag = theme.atmosphereTag,
        isDark = isDark,
        cardBorderMode = ThemeCardBorderMode.SUMI_WASH,
        cardCornerRadius = 14.dp,
        cardStrokeWidth = 1.dp,
        cardShadowOffset = 0.dp,
        cardElevationDp = 2.dp,
        cardWobbleDp = 0.dp,
        glowColor = if (isDark) SumiPrimaryDark else Color(0xFFB83B2B),
        glowAlpha = 0.0f,
        accentRimColor = if (isDark) Color(0xFF4A443C) else Color(0xFFD6CEC0),
        buttonStyleMode = ThemeButtonStyleMode.SUMI_MATTE,
        buttonShape = RoundedCornerShape(10.dp),
        cardShape = RoundedCornerShape(14.dp),
        badgeRadius = 7.dp,
        badgeTiltDegrees = 0f,
        dividerMode = ThemeDividerMode.BRUSH_TAPER,
        defaultBgMode = ThemeBackgroundMode.TEXTURED,
        textureKind = BackgroundTextureKind.WASHI_GRAIN,
        gradientTop = if (isDark) Color(0xFF171613) else Color(0xFFF7F4EE),
        gradientBottom = if (isDark) Color(0xFF11100E) else Color(0xFFEEE9DF),
        textureTint = if (isDark) Color(0xFFD4B483) else Color(0xFF7D623B),
        textureAlpha = if (isDark) 0.08f else 0.09f,
        heroAccentColor = if (isDark) Color(0xFFC84331) else Color(0xFFB83B2B),
        onHeroAccentColor = Color(0xFFFFFDF9),
        badgeHighlightColor = if (isDark) SumiSecondaryContainerDark else Color(0xFFECE2D0),
        onBadgeHighlightColor = if (isDark) SumiOnSecondaryContainerDark else Color(0xFF3B2C16),
        fabContainerColor = if (isDark) SumiPrimaryDark else Color(0xFFB83B2B),
        fabContentColor = if (isDark) SumiOnPrimaryDark else Color.White,
        fabBorderColor = if (isDark) SumiSecondaryDark.copy(alpha = 0.65f) else Color(0xFF6B2219),
        fabIsWobbly = false,
        useSketchProgressBar = false,
        motionProfile = motionProfileForMode(ThemeCardBorderMode.SUMI_WASH),
      )

    SketchColorTheme.BAUHAUS_PRINT ->
      PocketThemeIdentity(
        themeId = theme.id,
        displayName = theme.displayName,
        subtitle = theme.subtitle,
        atmosphereTag = theme.atmosphereTag,
        isDark = isDark,
        cardBorderMode = ThemeCardBorderMode.BAUHAUS_GRID,
        cardCornerRadius = 12.dp,
        cardStrokeWidth = 1.dp,
        cardShadowOffset = 0.dp,
        cardElevationDp = 2.dp,
        cardWobbleDp = 0.dp,
        glowColor = if (isDark) Color(0xFF60A5FA) else Color(0xFF1D4ED8),
        glowAlpha = 0.06f,
        accentRimColor = if (isDark) Color(0xFF334155) else Color(0xFFCBD5E1),
        buttonStyleMode = ThemeButtonStyleMode.BAUHAUS_BLOCK,
        buttonShape = RoundedCornerShape(10.dp),
        cardShape = RoundedCornerShape(12.dp),
        badgeRadius = 8.dp,
        badgeTiltDegrees = 0f,
        dividerMode = ThemeDividerMode.ARCHITECTURAL_RULE,
        defaultBgMode = ThemeBackgroundMode.TEXTURED,
        textureKind = BackgroundTextureKind.SWISS_GRID,
        gradientTop = if (isDark) Color(0xFF0D121C) else Color(0xFFFAFBFD),
        gradientBottom = if (isDark) Color(0xFF080B12) else Color(0xFFF1F5F9),
        textureTint = if (isDark) Color(0xFF60A5FA) else Color(0xFF1D4ED8),
        textureAlpha = 0.03f,
        heroAccentColor = if (isDark) Color(0xFF3B82F6) else Color(0xFF1D4ED8),
        onHeroAccentColor = Color.White,
        badgeHighlightColor = if (isDark) Color(0xFF172554) else Color(0xFFDBEAFE),
        onBadgeHighlightColor = if (isDark) Color(0xFFDBEAFE) else Color(0xFF1E3A8A),
        fabContainerColor = if (isDark) Color(0xFF60A5FA) else Color(0xFF1D4ED8),
        fabContentColor = if (isDark) Color(0xFF06183A) else Color.White,
        fabBorderColor = if (isDark) Color(0xFF93C5FD) else Color(0xFF1E40AF),
        fabIsWobbly = false,
        useSketchProgressBar = false,
        motionProfile = motionProfileForMode(ThemeCardBorderMode.BAUHAUS_GRID),
      )

    SketchColorTheme.BOTANICAL_PRESS ->
      PocketThemeIdentity(
        themeId = theme.id,
        displayName = theme.displayName,
        subtitle = theme.subtitle,
        atmosphereTag = theme.atmosphereTag,
        isDark = isDark,
        cardBorderMode = ThemeCardBorderMode.BOTANICAL_FOLIO,
        cardCornerRadius = 20.dp,
        cardStrokeWidth = 1.15.dp,
        cardShadowOffset = 0.dp,
        cardElevationDp = 3.dp,
        cardWobbleDp = 0.dp,
        glowColor = Color(0xFF275A41),
        glowAlpha = 0.0f,
        accentRimColor = if (isDark) Color(0xFF4E785F) else Color(0xFFA9C3B0),
        buttonStyleMode = ThemeButtonStyleMode.BOTANICAL_PILL,
        buttonShape = RoundedCornerShape(18.dp),
        cardShape = RoundedCornerShape(20.dp),
        badgeRadius = 12.dp,
        badgeTiltDegrees = 0f,
        dividerMode = ThemeDividerMode.BOTANICAL_VINE,
        defaultBgMode = ThemeBackgroundMode.TEXTURED,
        textureKind = BackgroundTextureKind.HERBARIUM_LINEN,
        gradientTop = if (isDark) Color(0xFF111A15) else Color(0xFFF5F8F1),
        gradientBottom = if (isDark) Color(0xFF0B120E) else Color(0xFFE9F0E3),
        textureTint = if (isDark) Color(0xFF7EC49E) else Color(0xFF275A41),
        textureAlpha = if (isDark) 0.11f else 0.09f,
        heroAccentColor = if (isDark) Color(0xFF2B6749) else Color(0xFF275A41),
        onHeroAccentColor = Color.White,
        badgeHighlightColor = if (isDark) Color(0xFF253C2D) else Color(0xFFDCEBDB),
        onBadgeHighlightColor = if (isDark) Color(0xFFDCEBDB) else Color(0xFF163523),
        fabContainerColor = if (isDark) Color(0xFF7EC49E) else Color(0xFF275A41),
        fabContentColor = if (isDark) Color(0xFF072214) else Color.White,
        fabBorderColor = if (isDark) Color(0xFFA9D8BE) else Color(0xFF1B402E),
        fabIsWobbly = false,
        useSketchProgressBar = false,
        motionProfile = motionProfileForMode(ThemeCardBorderMode.BOTANICAL_FOLIO),
      )

    SketchColorTheme.TERRACOTTA_ATELIER ->
      PocketThemeIdentity(
        themeId = theme.id,
        displayName = theme.displayName,
        subtitle = theme.subtitle,
        atmosphereTag = theme.atmosphereTag,
        isDark = isDark,
        cardBorderMode = ThemeCardBorderMode.HAND_INKED_SKETCH,
        cardCornerRadius = 16.dp,
        cardStrokeWidth = 1.dp,
        cardShadowOffset = 0.dp,
        cardElevationDp = 2.dp,
        cardWobbleDp = 0.dp,
        glowColor = if (isDark) InkCoralDark else InkCrimsonLight,
        glowAlpha = 0.05f,
        accentRimColor = if (isDark) ChalkStrokeDark else InkStrokeLight,
        buttonStyleMode = ThemeButtonStyleMode.LETTERPRESS_INK,
        buttonShape = RoundedCornerShape(12.dp),
        cardShape = RoundedCornerShape(16.dp),
        badgeRadius = 8.dp,
        badgeTiltDegrees = 0f,
        dividerMode = ThemeDividerMode.INK_WAVE,
        defaultBgMode = ThemeBackgroundMode.TEXTURED,
        textureKind = BackgroundTextureKind.SKETCH_PAPER,
        gradientTop = if (isDark) Color(0xFF161412) else Color(0xFFFCFBF8),
        gradientBottom = if (isDark) Color(0xFF0F0D0C) else Color(0xFFF4F0E8),
        textureTint = if (isDark) Color(0xFFD6C2B0) else InkCrimsonLight,
        textureAlpha = 0.035f,
        heroAccentColor = if (isDark) Color(0xFFD9725B) else InkCrimsonLight,
        onHeroAccentColor = Color.White,
        badgeHighlightColor = if (isDark) InkSkyContainerDark else InkCrimsonContainerLight,
        onBadgeHighlightColor = if (isDark) OnInkSkyContainerDark else OnInkCrimsonContainerLight,
        fabContainerColor = if (isDark) InkCoralDark else InkCrimsonLight,
        fabContentColor = if (isDark) OnInkCoralDark else Color.White,
        fabBorderColor = if (isDark) ChalkStrokeDark else Color(0xFF7D2D20),
        fabIsWobbly = false,
        useSketchProgressBar = false,
        motionProfile = motionProfileForMode(ThemeCardBorderMode.HAND_INKED_SKETCH),
      )

    SketchColorTheme.NOCTURNE_GOUACHE ->
      PocketThemeIdentity(
        themeId = theme.id,
        displayName = theme.displayName,
        subtitle = theme.subtitle,
        atmosphereTag = theme.atmosphereTag,
        isDark = isDark,
        cardBorderMode = ThemeCardBorderMode.GOUACHE_FRAME,
        cardCornerRadius = 16.dp,
        cardStrokeWidth = 1.dp,
        cardShadowOffset = 0.dp,
        cardElevationDp = 3.dp,
        cardWobbleDp = 0.dp,
        glowColor = if (isDark) Color(0xFF818CF8) else Color(0xFF4F46E5),
        glowAlpha = 0.09f,
        accentRimColor = if (isDark) Color(0xFF3B465E) else Color(0xFFCBD5E1),
        buttonStyleMode = ThemeButtonStyleMode.GOUACHE_SOFT,
        buttonShape = RoundedCornerShape(12.dp),
        cardShape = RoundedCornerShape(16.dp),
        badgeRadius = 8.dp,
        badgeTiltDegrees = 0f,
        dividerMode = ThemeDividerMode.GALLERY_DOUBLE_RULE,
        defaultBgMode = ThemeBackgroundMode.TEXTURED,
        textureKind = BackgroundTextureKind.CANVAS_WEAVE,
        gradientTop = if (isDark) Color(0xFF0E121B) else Color(0xFFF9FAFD),
        gradientBottom = if (isDark) Color(0xFF080A10) else Color(0xFFEEF1F8),
        textureTint = if (isDark) Color(0xFF818CF8) else Color(0xFF4F46E5),
        textureAlpha = 0.03f,
        heroAccentColor = if (isDark) Color(0xFF6366F1) else Color(0xFF4F46E5),
        onHeroAccentColor = Color.White,
        badgeHighlightColor = if (isDark) Color(0xFF232A61) else Color(0xFFE0E7FF),
        onBadgeHighlightColor = if (isDark) Color(0xFFE0E7FF) else Color(0xFF1E1B4B),
        fabContainerColor = if (isDark) Color(0xFF818CF8) else Color(0xFF4F46E5),
        fabContentColor = if (isDark) Color(0xFF0D1138) else Color.White,
        fabBorderColor = if (isDark) Color(0xFFA5B4FC) else Color(0xFF3730A3),
        fabIsWobbly = false,
        useSketchProgressBar = false,
        motionProfile = motionProfileForMode(ThemeCardBorderMode.GOUACHE_FRAME),
      )

    SketchColorTheme.CYANOTYPE_STUDIO ->
      PocketThemeIdentity(
        themeId = theme.id,
        displayName = theme.displayName,
        subtitle = theme.subtitle,
        atmosphereTag = theme.atmosphereTag,
        isDark = isDark,
        cardBorderMode = ThemeCardBorderMode.CYANOTYPE_PLATE,
        cardCornerRadius = 14.dp,
        cardStrokeWidth = 1.dp,
        cardShadowOffset = 0.dp,
        cardElevationDp = 3.dp,
        cardWobbleDp = 0.dp,
        glowColor = if (isDark) Color(0xFF60A5FA) else Color(0xFF0F4C81),
        glowAlpha = 0.09f,
        accentRimColor = if (isDark) Color(0xFF314669) else Color(0xFFC4D2E6),
        buttonStyleMode = ThemeButtonStyleMode.CYANOTYPE_DRAFT,
        buttonShape = RoundedCornerShape(10.dp),
        cardShape = RoundedCornerShape(14.dp),
        badgeRadius = 8.dp,
        badgeTiltDegrees = 0f,
        dividerMode = ThemeDividerMode.DRAFTING_TICKS,
        defaultBgMode = ThemeBackgroundMode.TEXTURED,
        textureKind = BackgroundTextureKind.CYANOTYPE_PAPER,
        gradientTop = if (isDark) Color(0xFF0D1628) else Color(0xFFF8FAFD),
        gradientBottom = if (isDark) Color(0xFF080E1B) else Color(0xFFEBF0F7),
        textureTint = if (isDark) Color(0xFF60A5FA) else Color(0xFF0F4C81),
        textureAlpha = 0.03f,
        heroAccentColor = if (isDark) Color(0xFF2563EB) else Color(0xFF0F4C81),
        onHeroAccentColor = Color.White,
        badgeHighlightColor = if (isDark) Color(0xFF17325C) else Color(0xFFDBEAFE),
        onBadgeHighlightColor = if (isDark) Color(0xFFDBEAFE) else Color(0xFF0A2E52),
        fabContainerColor = if (isDark) Color(0xFF60A5FA) else Color(0xFF0F4C81),
        fabContentColor = if (isDark) Color(0xFF071D3D) else Color.White,
        fabBorderColor = if (isDark) Color(0xFF93C5FD) else Color(0xFF0A3257),
        fabIsWobbly = false,
        useSketchProgressBar = false,
        motionProfile = motionProfileForMode(ThemeCardBorderMode.CYANOTYPE_PLATE),
      )
  }

fun identityForCustom(
  spec: CustomAppThemeSpec,
  darkOverride: Boolean? = null,
): PocketThemeIdentity {
  val isDark = darkOverride ?: spec.isDark
  val primary = parseHexColorOrNull(spec.primaryHex) ?: SumiPrimaryDark
  val secondary = parseHexColorOrNull(spec.secondaryHex) ?: SumiSecondaryDark
  val bg = parseHexColorOrNull(spec.backgroundHex) ?: SumiBgDark
  val onPrimary = ensureAccessibleForeground(Color.White, primary)
  val borderMode =
    ThemeCardBorderMode.fromNameOrLegacy(spec.cardStyle) ?: ThemeCardBorderMode.SUMI_WASH
  val bgMode = ThemeBackgroundMode.fromId(spec.backgroundMode)
  val isPlate = borderMode == ThemeCardBorderMode.CYANOTYPE_PLATE
  val isBauhaus = borderMode == ThemeCardBorderMode.BAUHAUS_GRID

  val btnShape =
    when {
      isPlate || isBauhaus -> RoundedCornerShape(10.dp)
      borderMode == ThemeCardBorderMode.BOTANICAL_FOLIO -> RoundedCornerShape(18.dp)
      else -> RoundedCornerShape(12.dp)
    }
  val cr =
    when {
      isBauhaus -> 12.dp
      isPlate -> 14.dp
      borderMode == ThemeCardBorderMode.BOTANICAL_FOLIO -> 20.dp
      else -> 16.dp
    }
  val crShape = RoundedCornerShape(cr)

  return PocketThemeIdentity(
    themeId = spec.id,
    displayName = spec.name,
    subtitle = spec.description.ifBlank { "Custom imported artistic theme" },
    atmosphereTag = "Custom Edition",
    isDark = isDark,
    isCustomImported = true,
    cardBorderMode = borderMode,
    cardCornerRadius = cr,
    cardStrokeWidth = 1.dp,
    cardShadowOffset = 0.dp,
    cardElevationDp = 3.dp,
    cardWobbleDp = 0.dp,
    glowColor = primary,
    glowAlpha = 0.08f,
    accentRimColor = secondary.copy(alpha = 0.45f),
    buttonStyleMode =
      when (borderMode) {
        ThemeCardBorderMode.CYANOTYPE_PLATE -> ThemeButtonStyleMode.CYANOTYPE_DRAFT
        ThemeCardBorderMode.GOUACHE_FRAME -> ThemeButtonStyleMode.GOUACHE_SOFT
        ThemeCardBorderMode.BOTANICAL_FOLIO -> ThemeButtonStyleMode.BOTANICAL_PILL
        ThemeCardBorderMode.HAND_INKED_SKETCH -> ThemeButtonStyleMode.LETTERPRESS_INK
        ThemeCardBorderMode.BAUHAUS_GRID -> ThemeButtonStyleMode.BAUHAUS_BLOCK
        ThemeCardBorderMode.SUMI_WASH -> ThemeButtonStyleMode.SUMI_MATTE
      },
    buttonShape = btnShape,
    cardShape = crShape,
    badgeRadius = 8.dp,
    badgeTiltDegrees = 0f,
    dividerMode =
      when (borderMode) {
        ThemeCardBorderMode.CYANOTYPE_PLATE -> ThemeDividerMode.DRAFTING_TICKS
        ThemeCardBorderMode.GOUACHE_FRAME -> ThemeDividerMode.GALLERY_DOUBLE_RULE
        ThemeCardBorderMode.BOTANICAL_FOLIO -> ThemeDividerMode.BOTANICAL_VINE
        ThemeCardBorderMode.HAND_INKED_SKETCH -> ThemeDividerMode.INK_WAVE
        ThemeCardBorderMode.BAUHAUS_GRID -> ThemeDividerMode.ARCHITECTURAL_RULE
        ThemeCardBorderMode.SUMI_WASH -> ThemeDividerMode.BRUSH_TAPER
      },
    defaultBgMode = bgMode,
    textureKind =
      when (borderMode) {
        ThemeCardBorderMode.CYANOTYPE_PLATE -> BackgroundTextureKind.CYANOTYPE_PAPER
        ThemeCardBorderMode.GOUACHE_FRAME -> BackgroundTextureKind.CANVAS_WEAVE
        ThemeCardBorderMode.BOTANICAL_FOLIO -> BackgroundTextureKind.HERBARIUM_LINEN
        ThemeCardBorderMode.HAND_INKED_SKETCH -> BackgroundTextureKind.SKETCH_PAPER
        ThemeCardBorderMode.BAUHAUS_GRID -> BackgroundTextureKind.SWISS_GRID
        ThemeCardBorderMode.SUMI_WASH -> BackgroundTextureKind.WASHI_GRAIN
      },
    gradientTop = bg,
    gradientBottom = bg.copy(
      red = (bg.red * 0.90f).coerceIn(0f, 1f),
      green = (bg.green * 0.90f).coerceIn(0f, 1f),
      blue = (bg.blue * 0.90f).coerceIn(0f, 1f),
    ),
    textureTint = primary,
    textureAlpha = 0.04f,
    heroAccentColor = primary,
    onHeroAccentColor = onPrimary,
    badgeHighlightColor = secondary.copy(alpha = 0.22f),
    onBadgeHighlightColor = ensureAccessibleForeground(secondary, bg),
    fabContainerColor = primary,
    fabContentColor = onPrimary,
    fabBorderColor = secondary,
    fabIsWobbly = false,
    useSketchProgressBar = false,
    motionProfile = motionProfileForMode(borderMode),
  )
}

fun shapesForIdentity(identity: PocketThemeIdentity): Shapes =
  when (identity.cardBorderMode) {
    ThemeCardBorderMode.CYANOTYPE_PLATE ->
      Shapes(
        extraSmall = RoundedCornerShape(6.dp),
        small = RoundedCornerShape(10.dp),
        medium = RoundedCornerShape(14.dp),
        large = RoundedCornerShape(18.dp),
        extraLarge = RoundedCornerShape(24.dp),
      )

    ThemeCardBorderMode.BAUHAUS_GRID ->
      Shapes(
        extraSmall = RoundedCornerShape(6.dp),
        small = RoundedCornerShape(10.dp),
        medium = RoundedCornerShape(12.dp),
        large = RoundedCornerShape(16.dp),
        extraLarge = RoundedCornerShape(20.dp),
      )

    ThemeCardBorderMode.BOTANICAL_FOLIO ->
      Shapes(
        extraSmall = RoundedCornerShape(10.dp),
        small = RoundedCornerShape(14.dp),
        medium = RoundedCornerShape(20.dp),
        large = RoundedCornerShape(24.dp),
        extraLarge = RoundedCornerShape(28.dp),
      )

    else ->
      Shapes(
        extraSmall = RoundedCornerShape(8.dp),
        small = RoundedCornerShape(12.dp),
        medium = RoundedCornerShape(identity.cardCornerRadius),
        large = RoundedCornerShape(18.dp),
        extraLarge = RoundedCornerShape(24.dp),
      )
  }

fun PocketThemeIdentity.defaultOutlinedBorder(outlineColor: Color): BorderStroke =
  when (buttonStyleMode) {
    ThemeButtonStyleMode.BAUHAUS_BLOCK -> BorderStroke(1.dp, accentRimColor.copy(alpha = 0.85f))
    ThemeButtonStyleMode.LETTERPRESS_INK -> BorderStroke(1.dp, accentRimColor.copy(alpha = 0.85f))
    ThemeButtonStyleMode.CYANOTYPE_DRAFT -> BorderStroke(1.dp, accentRimColor.copy(alpha = 0.80f))
    ThemeButtonStyleMode.GOUACHE_SOFT -> BorderStroke(1.dp, accentRimColor.copy(alpha = 0.80f))
    else -> BorderStroke(1.1.dp, outlineColor)
  }
