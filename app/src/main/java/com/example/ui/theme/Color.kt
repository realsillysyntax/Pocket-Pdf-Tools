package com.example.ui.theme

import androidx.compose.ui.graphics.Color

enum class SketchColorTheme(
  val id: String,
  val displayName: String,
  val subtitle: String,
  val atmosphereTag: String,
  val motionTag: String,
  val previewPrimary: Color,
  val previewSecondary: Color,
  val previewTertiary: Color,
  val previewPaper: Color,
  val defaultDarkMode: Boolean,
  val isFreeDefault: Boolean = false,
) {
  SUMI_INK(
    id = "SUMI_INK",
    displayName = "Sumi Ink",
    subtitle = "Warm charcoal inkstone paper with vermilion hanko seal accents",
    atmosphereTag = "Sumi-e Minimal",
    motionTag = "Ink Bloom",
    previewPrimary = Color(0xFFE87D6B),
    previewSecondary = Color(0xFFD4B483),
    previewTertiary = Color(0xFF98B4A6),
    previewPaper = Color(0xFF141311),
    defaultDarkMode = true,
    isFreeDefault = true,
  ),
  BAUHAUS_PRINT(
    id = "BAUHAUS_PRINT",
    displayName = "Bauhaus Print",
    subtitle = "Gallery cotton white with ultramarine ink & architectural grid",
    atmosphereTag = "Swiss Editorial",
    motionTag = "Geometric Snap",
    previewPrimary = Color(0xFF1D4ED8),
    previewSecondary = Color(0xFFC82829),
    previewTertiary = Color(0xFFB45309),
    previewPaper = Color(0xFFF8F6F0),
    defaultDarkMode = false,
  ),
  BOTANICAL_PRESS(
    id = "BOTANICAL_PRESS",
    displayName = "Botanical Press",
    subtitle = "Soft herbarium sage linen with forest moss & pressed marigold",
    atmosphereTag = "Herbarium Folio",
    motionTag = "Organic Sway",
    previewPrimary = Color(0xFF275A41),
    previewSecondary = Color(0xFF4F6F46),
    previewTertiary = Color(0xFF9A5518),
    previewPaper = Color(0xFFF3F6EF),
    defaultDarkMode = false,
  ),
  TERRACOTTA_ATELIER(
    id = "TERRACOTTA_ATELIER",
    displayName = "Terracotta Atelier",
    subtitle = "Warm sun-baked parchment with hand-inked cards & kiln clay",
    atmosphereTag = "Letterpress Studio",
    motionTag = "Stamp Pulse",
    previewPrimary = Color(0xFFB44329),
    previewSecondary = Color(0xFF734A26),
    previewTertiary = Color(0xFF1F6B61),
    previewPaper = Color(0xFFFAF3E8),
    defaultDarkMode = false,
  ),
  NOCTURNE_GOUACHE(
    id = "NOCTURNE_GOUACHE",
    displayName = "Nocturne Gouache",
    subtitle = "Deep museum canvas slate with antique gold & dusty celadon",
    atmosphereTag = "Museum Gallery",
    motionTag = "Velvet Glide",
    previewPrimary = Color(0xFFE3B35A),
    previewSecondary = Color(0xFF83C2B2),
    previewTertiary = Color(0xFFDC8C82),
    previewPaper = Color(0xFF11151E),
    defaultDarkMode = true,
  ),
  CYANOTYPE_STUDIO(
    id = "CYANOTYPE_STUDIO",
    displayName = "Cyanotype Studio",
    subtitle = "Prussian blueprint paper with chalk-white architectural plates",
    atmosphereTag = "Architectural Print",
    motionTag = "Drafting Sweep",
    previewPrimary = Color(0xFFBCE3FF),
    previewSecondary = Color(0xFF87C5F5),
    previewTertiary = Color(0xFFF0BE6D),
    previewPaper = Color(0xFF0B203B),
    defaultDarkMode = true,
  );

  companion object {
    val DEFAULT_THEME: SketchColorTheme = SUMI_INK

    fun fromId(id: String?): SketchColorTheme =
      when (id) {
        null, "" -> SUMI_INK
        // Legacy v1 migrations
        "CLASSIC_INK" -> SUMI_INK
        "COBALT_BLUEPRINT" -> CYANOTYPE_STUDIO
        "MINT_NOTEBOOK" -> BOTANICAL_PRESS
        "LAVENDER_JOURNAL" -> NOCTURNE_GOUACHE
        "SUNSET_OCHRE" -> TERRACOTTA_ATELIER
        // Legacy v2 migrations
        "DARK_NIGHT" -> SUMI_INK
        "PURE_LIGHT" -> BAUHAUS_PRINT
        "NEON_GALAXY" -> NOCTURNE_GOUACHE
        "EMERALD_FOREST" -> BOTANICAL_PRESS
        "WARM_ELEGANCE" -> TERRACOTTA_ATELIER
        "CYBER_BLUE" -> CYANOTYPE_STUDIO
        else -> entries.firstOrNull { it.id == id } ?: SUMI_INK
      }
  }
}

// =============================================================================
// Sumi Ink Palette Tokens (Default)
// =============================================================================
val SumiBgDark = Color(0xFF141311)
val SumiSurfaceDark = Color(0xFF1E1C19)
val SumiSurfaceVariantDark = Color(0xFF282521)
val SumiSurfaceHighDark = Color(0xFF332F2A)
val SumiPrimaryDark = Color(0xFFE87D6B)
val SumiOnPrimaryDark = Color(0xFF1F0704)
val SumiPrimaryContainerDark = Color(0xFF4A211B)
val SumiOnPrimaryContainerDark = Color(0xFFFDE4DF)
val SumiSecondaryDark = Color(0xFFD4B483)
val SumiOnSecondaryDark = Color(0xFF211809)
val SumiSecondaryContainerDark = Color(0xFF3E311E)
val SumiOnSecondaryContainerDark = Color(0xFFF5E9D6)
val SumiTertiaryDark = Color(0xFF98B4A6)
val SumiOutlineDark = Color(0xFF6A6358)
val SumiOutlineVariantDark = Color(0xFF3A352E)
val SumiOnSurfaceDark = Color(0xFFF3EFE7)
val SumiOnSurfaceVariantDark = Color(0xFFC4BCB0)

// =============================================================================
// Terracotta Atelier & Hand-Inked Paper Palette Tokens
// =============================================================================
val InkCrimsonLight = Color(0xFFB44329)
val OnInkCrimsonLight = Color(0xFFFFFDF9)
val InkCrimsonContainerLight = Color(0xFFF9E2DC)
val OnInkCrimsonContainerLight = Color(0xFF521509)

val InkCobaltLight = Color(0xFF734A26)
val OnInkCobaltLight = Color(0xFFFFFDF9)
val InkCobaltContainerLight = Color(0xFFF2E2CF)
val OnInkCobaltContainerLight = Color(0xFF3B220B)

val InkSageLight = Color(0xFF1F6B61)
val OnInkSageLight = Color(0xFFFFFDF9)
val InkSageContainerLight = Color(0xFFD4F0EA)
val OnInkSageContainerLight = Color(0xFF0B3B35)

val SketchPaperLight = Color(0xFFFAF3E8)
val OnSketchPaperLight = Color(0xFF261B13)
val SketchCardLight = Color(0xFFFFFDF7)
val OnSketchCardLight = Color(0xFF261B13)
val SketchMarginLight = Color(0xFFEFE3D0)
val OnSketchMarginLight = Color(0xFF5C4938)
val InkStrokeLight = Color(0xFF3D2B1E)
val PencilLineLight = Color(0xFFCBBBA4)

val InkCoralDark = Color(0xFFF08A72)
val OnInkCoralDark = Color(0xFF330C04)
val InkCoralContainerDark = Color(0xFF572216)
val OnInkCoralContainerDark = Color(0xFFFFE5DF)

val InkSkyDark = Color(0xFFDDB68A)
val OnInkSkyDark = Color(0xFF2B1A08)
val InkSkyContainerDark = Color(0xFF47321C)
val OnInkSkyContainerDark = Color(0xFFFCEFD9)

val InkMintDark = Color(0xFF6EC4B4)
val OnInkMintDark = Color(0xFF042B24)
val InkMintContainerDark = Color(0xFF13473E)
val OnInkMintContainerDark = Color(0xFFD4F5EE)

val SketchPadDark = Color(0xFF19130F)
val OnSketchPadDark = Color(0xFFF6EDE2)
val SketchCardDark = Color(0xFF241C16)
val OnSketchCardDark = Color(0xFFF6EDE2)
val SketchMarginDark = Color(0xFF32271E)
val OnSketchMarginDark = Color(0xFFC4B3A0)
val ChalkStrokeDark = Color(0xFFDECBB2)
val ChalkLineDark = Color(0xFF4F3F32)

// Semantic Status Accents
val EmeraldSuccess = Color(0xFF10B981)
val EmeraldContainerLight = Color(0xFFD1FAE5)
val EmeraldContainerDark = Color(0xFF064E3B)

val AmberWarning = Color(0xFFF59E0B)
val AmberContainerLight = Color(0xFFFEF3C7)
val AmberContainerDark = Color(0xFF78350F)

val RoseError = Color(0xFFEF4444)
val RoseContainerLight = Color(0xFFFEE2E2)
val RoseContainerDark = Color(0xFF7F1D1D)

// Brand Logo Accent
val LogoCrimson = Color(0xFFD4382C)
val HighlighterYellow = Color(0xFFF7E594)
