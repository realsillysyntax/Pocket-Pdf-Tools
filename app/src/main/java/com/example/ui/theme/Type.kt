package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

val PangolinFamily: FontFamily by lazy {
  FontFamily(
    Font(R.font.pangolin, FontWeight.Normal),
    Font(R.font.pangolin, FontWeight.Medium),
    Font(R.font.pangolin, FontWeight.SemiBold),
    Font(R.font.pangolin, FontWeight.Bold),
  )
}

val ComingSoonFamily: FontFamily by lazy {
  FontFamily(
    Font(R.font.coming_soon, FontWeight.Normal),
    Font(R.font.coming_soon, FontWeight.Medium),
    Font(R.font.coming_soon, FontWeight.SemiBold),
    Font(R.font.coming_soon, FontWeight.Bold),
  )
}

val ArchitectsDaughterFamily: FontFamily by lazy {
  FontFamily(
    Font(R.font.architects_daughter, FontWeight.Normal),
    Font(R.font.architects_daughter, FontWeight.Medium),
    Font(R.font.architects_daughter, FontWeight.SemiBold),
    Font(R.font.architects_daughter, FontWeight.Bold),
  )
}

val PatrickHandFamily: FontFamily by lazy {
  FontFamily(
    Font(R.font.patrick_hand, FontWeight.Normal),
    Font(R.font.patrick_hand, FontWeight.Medium),
    Font(R.font.patrick_hand, FontWeight.SemiBold),
    Font(R.font.patrick_hand, FontWeight.Bold),
  )
}

val CaveatBrushFamily: FontFamily by lazy {
  FontFamily(
    Font(R.font.caveat_brush, FontWeight.Normal),
    Font(R.font.caveat_brush, FontWeight.Medium),
    Font(R.font.caveat_brush, FontWeight.SemiBold),
    Font(R.font.caveat_brush, FontWeight.Bold),
  )
}

val IndieFlowerFamily: FontFamily by lazy {
  FontFamily(
    Font(R.font.indie_flower, FontWeight.Normal),
    Font(R.font.indie_flower, FontWeight.Medium),
    Font(R.font.indie_flower, FontWeight.SemiBold),
    Font(R.font.indie_flower, FontWeight.Bold),
  )
}

val KalamFamily: FontFamily by lazy {
  FontFamily(
    Font(R.font.kalam, FontWeight.Normal),
    Font(R.font.kalam, FontWeight.Medium),
    Font(R.font.kalam, FontWeight.SemiBold),
    Font(R.font.kalam, FontWeight.Bold),
  )
}

val SpecialEliteFamily: FontFamily by lazy {
  FontFamily(
    Font(R.font.special_elite, FontWeight.Normal),
    Font(R.font.special_elite, FontWeight.Medium),
    Font(R.font.special_elite, FontWeight.SemiBold),
    Font(R.font.special_elite, FontWeight.Bold),
  )
}

val JetBrainsMonoFamily: FontFamily by lazy {
  FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Medium),
    Font(R.font.jetbrains_mono, FontWeight.SemiBold),
    Font(R.font.jetbrains_mono, FontWeight.Bold),
  )
}

val PlusJakartaSansFamily: FontFamily by lazy {
  FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold),
  )
}

val PocketNumericTextStyle: TextStyle by lazy {
  TextStyle(
    fontFamily = JetBrainsMonoFamily,
    fontWeight = FontWeight.SemiBold,
    fontFeatureSettings = "tnum",
  )
}

enum class AppFontStyle(
  val id: String,
  val displayName: String,
  val sampleText: String,
  val description: String,
  val isFreeDefault: Boolean = false,
) {
  SKETCH_HAND(
    id = "SKETCH_HAND",
    displayName = "Simple Hand-Drawn",
    sampleText = "Clean, simple upright handwriting for everyday PDF notes",
    description = "Neat Pangolin headers paired with clean Patrick Hand body text.",
    isFreeDefault = true,
  ),
  COMING_SOON_NOTE(
    id = "COMING_SOON_NOTE",
    displayName = "Casual Pencil Print",
    sampleText = "Light, airy notebook lettering with gentle spacing",
    description = "Clean Coming Soon pencil lettering across headers and cards.",
  ),
  ARCHITECTS_SKETCH(
    id = "ARCHITECTS_SKETCH",
    displayName = "Architects Marker",
    sampleText = "Bold drafting-pen labels for technical plans & checklists",
    description = "Classic Architects Daughter marker headlines with Patrick Hand body.",
  ),
  CAVEAT_BRUSH(
    id = "CAVEAT_BRUSH",
    displayName = "Caveat Brush Script",
    sampleText = "Expressive brush lettering for bold titles",
    description = "Organic ink-brush headers paired with flowing Kalam pen body text.",
  ),
  INDIE_MARKER(
    id = "INDIE_MARKER",
    displayName = "Indie Notebook Doodle",
    sampleText = "Playful fineliner journal handwriting",
    description = "Lighthearted Indie Flower titles paired with smooth notebook body copy.",
  ),
  CALLIGRAPHY_PEN(
    id = "CALLIGRAPHY_PEN",
    displayName = "Kalam Calligraphy Pen",
    sampleText = "Warm fountain-pen strokes across every page",
    description = "Consistent slanted fountain-pen elegance across titles, buttons & cards.",
  ),
  STUDIO_TYPEWRITER(
    id = "STUDIO_TYPEWRITER",
    displayName = "Vintage Typewriter",
    sampleText = "Drafting studio stamps & crisp mono notes",
    description = "Distressed Special Elite typewriter headings with clean technical body type.",
  );

  val displayFamily: FontFamily
    get() =
      when (this) {
        SKETCH_HAND -> PangolinFamily
        COMING_SOON_NOTE -> ComingSoonFamily
        ARCHITECTS_SKETCH -> ArchitectsDaughterFamily
        CAVEAT_BRUSH -> CaveatBrushFamily
        INDIE_MARKER -> IndieFlowerFamily
        CALLIGRAPHY_PEN -> KalamFamily
        STUDIO_TYPEWRITER -> SpecialEliteFamily
      }

  val bodyFamily: FontFamily
    get() =
      when (this) {
        SKETCH_HAND -> PatrickHandFamily
        COMING_SOON_NOTE -> ComingSoonFamily
        ARCHITECTS_SKETCH -> PatrickHandFamily
        CAVEAT_BRUSH -> KalamFamily
        INDIE_MARKER -> PatrickHandFamily
        CALLIGRAPHY_PEN -> KalamFamily
        STUDIO_TYPEWRITER -> KalamFamily
      }

  companion object {
    fun fromId(id: String?): AppFontStyle =
      entries.firstOrNull { it.id == id } ?: SKETCH_HAND
  }
}

fun typographyFor(fontStyle: AppFontStyle): Typography {
  val display = fontStyle.displayFamily
  val body = fontStyle.bodyFamily
  return Typography(
    displayLarge =
      TextStyle(
        fontFamily = display,
        fontWeight = FontWeight.Bold,
        fontSize = 38.sp,
        lineHeight = 46.sp,
        letterSpacing = (-0.3).sp,
      ),
    displayMedium =
      TextStyle(
        fontFamily = display,
        fontWeight = FontWeight.Bold,
        fontSize = 33.sp,
        lineHeight = 41.sp,
        letterSpacing = (-0.2).sp,
      ),
    displaySmall =
      TextStyle(
        fontFamily = display,
        fontWeight = FontWeight.Bold,
        fontSize = 29.sp,
        lineHeight = 37.sp,
      ),
    headlineLarge =
      TextStyle(
        fontFamily = display,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 33.sp,
        letterSpacing = (-0.1).sp,
      ),
    headlineMedium =
      TextStyle(
        fontFamily = display,
        fontWeight = FontWeight.Bold,
        fontSize = 23.sp,
        lineHeight = 30.sp,
        letterSpacing = 0.sp,
      ),
    headlineSmall =
      TextStyle(
        fontFamily = display,
        fontWeight = FontWeight.Bold,
        fontSize = 20.5.sp,
        lineHeight = 27.sp,
        letterSpacing = 0.sp,
      ),
    titleLarge =
      TextStyle(
        fontFamily = display,
        fontWeight = FontWeight.Bold,
        fontSize = 19.sp,
        lineHeight = 25.5.sp,
      ),
    titleMedium =
      TextStyle(
        fontFamily = display,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.5.sp,
      ),
    titleSmall =
      TextStyle(
        fontFamily = display,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.5.sp,
        lineHeight = 20.sp,
      ),
    bodyLarge =
      TextStyle(
        fontFamily = body,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 23.sp,
      ),
    bodyMedium =
      TextStyle(
        fontFamily = body,
        fontWeight = FontWeight.Normal,
        fontSize = 14.5.sp,
        lineHeight = 20.5.sp,
      ),
    bodySmall =
      TextStyle(
        fontFamily = body,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.5.sp,
      ),
    labelLarge =
      TextStyle(
        fontFamily = body,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 19.sp,
        letterSpacing = 0.1.sp,
      ),
    labelMedium =
      TextStyle(
        fontFamily = body,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.5.sp,
        lineHeight = 16.5.sp,
        letterSpacing = 0.15.sp,
      ),
    labelSmall =
      TextStyle(
        fontFamily = body,
        fontWeight = FontWeight.Medium,
        fontSize = 11.5.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.2.sp,
      ),
  )
}

val Typography: Typography by lazy { typographyFor(AppFontStyle.SKETCH_HAND) }
