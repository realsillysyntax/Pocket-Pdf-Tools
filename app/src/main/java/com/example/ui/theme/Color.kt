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
    displayName = "Alabaster Studio",
    subtitle = "Pure gallery white with crisp slate surfaces & deep royal cobalt",
    atmosphereTag = "Classic Clean Light",
    motionTag = "Crisp Glide",
    previewPrimary = Color(0xFF1D4ED8),
    previewSecondary = Color(0xFF334155),
    previewTertiary = Color(0xFF0F766E),
    previewPaper = Color(0xFFF8FAFC),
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
    displayName = "Warm Ivory",
    subtitle = "Editorial soft ivory with crisp white cards & espresso burgundy",
    atmosphereTag = "Warm Minimal",
    motionTag = "Soft Settle",
    previewPrimary = Color(0xFF9E3B2B),
    previewSecondary = Color(0xFF5C4D42),
    previewTertiary = Color(0xFF285E54),
    previewPaper = Color(0xFFFAF8F4),
    defaultDarkMode = false,
  ),
  NOCTURNE_GOUACHE(
    id = "NOCTURNE_GOUACHE",
    displayName = "Obsidian Indigo",
    subtitle = "Deep midnight obsidian with luminous indigo & cool silver slate",
    atmosphereTag = "Modern Noir",
    motionTag = "Silk Glide",
    previewPrimary = Color(0xFF818CF8),
    previewSecondary = Color(0xFF38BDF8),
    previewTertiary = Color(0xFF2DD4BF),
    previewPaper = Color(0xFF0B0E14),
    defaultDarkMode = true,
  ),
  CYANOTYPE_STUDIO(
    id = "CYANOTYPE_STUDIO",
    displayName = "Midnight Sapphire",
    subtitle = "Deep architectural navy with glacial sapphire & refined slate",
    atmosphereTag = "Architectural Clean",
    motionTag = "Fluid Sweep",
    previewPrimary = Color(0xFF60A5FA),
    previewSecondary = Color(0xFF38BDF8),
    previewTertiary = Color(0xFFCBD5E1),
    previewPaper = Color(0xFF0A111E),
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
// Warm Ivory Minimal Palette Tokens
// =============================================================================
val InkCrimsonLight = Color(0xFF9E3B2B)
val OnInkCrimsonLight = Color(0xFFFFFFFF)
val InkCrimsonContainerLight = Color(0xFFF7E4E0)
val OnInkCrimsonContainerLight = Color(0xFF4D150D)

val InkCobaltLight = Color(0xFF5C4D42)
val OnInkCobaltLight = Color(0xFFFFFFFF)
val InkCobaltContainerLight = Color(0xFFEDE7E1)
val OnInkCobaltContainerLight = Color(0xFF2B221C)

val InkSageLight = Color(0xFF285E54)
val OnInkSageLight = Color(0xFFFFFFFF)
val InkSageContainerLight = Color(0xFFD9ECE7)
val OnInkSageContainerLight = Color(0xFF0E352E)

val SketchPaperLight = Color(0xFFFAF8F4)
val OnSketchPaperLight = Color(0xFF1C1917)
val SketchCardLight = Color(0xFFFFFFFF)
val OnSketchCardLight = Color(0xFF1C1917)
val SketchMarginLight = Color(0xFFF1ECE4)
val OnSketchMarginLight = Color(0xFF575049)
val InkStrokeLight = Color(0xFFD6CEC2)
val PencilLineLight = Color(0xFFE7E1D7)

val InkCoralDark = Color(0xFFE88B77)
val OnInkCoralDark = Color(0xFF240904)
val InkCoralContainerDark = Color(0xFF4B2118)
val OnInkCoralContainerDark = Color(0xFFFDE6E1)

val InkSkyDark = Color(0xFFD6C2B0)
val OnInkSkyDark = Color(0xFF241B14)
val InkSkyContainerDark = Color(0xFF3A3027)
val OnInkSkyContainerDark = Color(0xFFF4ECE4)

val InkMintDark = Color(0xFF72BFB0)
val OnInkMintDark = Color(0xFF052721)
val InkMintContainerDark = Color(0xFF163D36)
val OnInkMintContainerDark = Color(0xFFD8F2EC)

val SketchPadDark = Color(0xFF141210)
val OnSketchPadDark = Color(0xFFF5F0EA)
val SketchCardDark = Color(0xFF1D1A17)
val OnSketchCardDark = Color(0xFFF5F0EA)
val SketchMarginDark = Color(0xFF27231F)
val OnSketchMarginDark = Color(0xFFBDB4AA)
val ChalkStrokeDark = Color(0xFF433C36)
val ChalkLineDark = Color(0xFF2E2924)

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
