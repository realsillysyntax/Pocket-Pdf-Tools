package com.example.bookmaker

import com.example.pdf.ImageAdjustments
import com.example.pdf.ImageFilterPreset
import java.util.UUID
import kotlinx.serialization.Serializable

@Serializable
enum class BookCreationMode {
  WRITE,
  SCAN,
}

@Serializable
enum class BookBlockType(val label: String, val shortTag: String) {
  HEADING_1("Heading 1", "H1"),
  HEADING_2("Heading 2", "H2"),
  HEADING_3("Heading 3", "H3"),
  PARAGRAPH("Paragraph", "P"),
  BULLET_LIST("Bulleted List", "•"),
  NUMBERED_LIST("Numbered List", "1."),
  QUOTATION("Quotation", "“ ”"),
  IMAGE("Image & Caption", "IMG"),
  FOOTNOTE("Footnote", "fn"),
  PAGE_BREAK("Page Break", "—"),
}

@Serializable
enum class BookTextAlignment(val label: String) {
  LEFT("Left"),
  CENTER("Center"),
  RIGHT("Right"),
  JUSTIFY("Justify"),
  AUTO_RTL("Auto (RTL)"),
}

@Serializable
data class BookBlock(
  val id: String = UUID.randomUUID().toString(),
  val type: BookBlockType = BookBlockType.PARAGRAPH,
  val text: String = "",
  val caption: String = "",
  val imagePath: String? = null,
  val isBold: Boolean = false,
  val isItalic: Boolean = false,
  val isUnderline: Boolean = false,
  val fontSizeSp: Float = 13f,
  val colorHex: String = "#1C1917",
  val alignment: BookTextAlignment = BookTextAlignment.LEFT,
  val lineSpacingMultiplier: Float = 1.35f,
  val paragraphSpacingDp: Float = 8f,
)

@Serializable
data class BookChapter(
  val id: String = UUID.randomUUID().toString(),
  val title: String = "Chapter 1",
  val blocks: List<BookBlock> = listOf(BookBlock()),
  val startOnNewPage: Boolean = true,
)

@Serializable
enum class ScanOcrStatus {
  PENDING,
  PROCESSING,
  COMPLETED,
  FAILED,
  NEEDS_RETAKE,
}

@Serializable
data class PageQualityReport(
  val brightnessScore: Float = 0.65f,     // 0..1
  val sharpnessScore: Float = 0.7f,       // 0..1
  val edgeClipRisk: Boolean = false,
  val isTooDark: Boolean = false,
  val isBlurry: Boolean = false,
  val warnings: List<String> = emptyList(),
) {
  val hasIssues: Boolean
    get() = isTooDark || isBlurry || edgeClipRisk || warnings.isNotEmpty()
}

@Serializable
data class CropRectNorm(
  val left: Float = 0f,
  val top: Float = 0f,
  val right: Float = 1f,
  val bottom: Float = 1f,
) {
  val isFullFrame: Boolean
    get() = left <= 0.01f && top <= 0.01f && right >= 0.99f && bottom >= 0.99f
}

@Serializable
data class BookScannedPage(
  val id: String = UUID.randomUUID().toString(),
  val orderIndex: Int = 0,
  val originalImagePath: String,
  val processedImagePath: String? = null,
  val rotationDegrees: Int = 0,
  val filterPresetName: String = ImageFilterPreset.CLEAN_SCAN.name,
  val brightness: Float = 0f,
  val contrast: Float = 10f,
  val sharpness: Float = 15f,
  val denoiseStrength: Float = 0.25f,
  val shadowCleanup: Boolean = true,
  val cropRect: CropRectNorm = CropRectNorm(),
  val qualityReport: PageQualityReport = PageQualityReport(),
  val ocrStatus: ScanOcrStatus = ScanOcrStatus.PENDING,
  val ocrText: String = "",
  val detectedLanguage: String = "",
  val confidenceScore: Float = 0f, // 0..1
  val uncertainSpans: List<String> = emptyList(),
  val detectedHeadings: List<String> = emptyList(),
  val hasColumnsOrTables: Boolean = false,
  val structureNote: String = "",
  val usedOnlineOcr: Boolean = false,
  val errorMessage: String? = null,
  val isReviewed: Boolean = false,
) {
  fun resolveFilterPreset(): ImageFilterPreset =
    runCatching { ImageFilterPreset.valueOf(filterPresetName) }
      .getOrDefault(ImageFilterPreset.CLEAN_SCAN)

  fun toImageAdjustments(): ImageAdjustments =
    ImageAdjustments(
      brightness = brightness,
      contrast = contrast,
      sharpness = sharpness,
    )
}

@Serializable
enum class BookBackgroundPattern(val label: String) {
  SOLID("Solid Paper"),
  LIGHT_TEXTURE("Light Grain"),
  CLASSIC_CREAM("Classic Cream"),
  MINIMAL_GRID("Minimal Rule"),
  ELEGANT_BORDER("Ornamental Frame"),
  CUSTOM_IMAGE("Custom Image"),
}

@Serializable
data class BookThemeSpec(
  val id: String,
  val name: String,
  val description: String,
  val category: String,
  val backgroundHex: String,
  val surfaceHex: String,
  val textHex: String,
  val headingHex: String,
  val accentHex: String,
  val pattern: BookBackgroundPattern = BookBackgroundPattern.SOLID,
  val headingFontStyle: String = "SERIF",
  val bodyFontStyle: String = "SERIF",
  val isCustomImported: Boolean = false,
  val licenseNote: String = "Built-in Pocket PDF Studio Theme",
)

@Serializable
enum class BookCoverTemplate(val label: String, val styleHint: String) {
  CLASSIC("Classic", "Centered frame with serif rule"),
  MODERN("Modern", "Bold geometric color block"),
  ACADEMIC("Academic", "Formal crest bar & clean grid"),
  RELIGIOUS("Religious", "Double ornamental border & emblem"),
  MINIMAL("Minimal", "Wide whitespace & quiet ink"),
  CREATIVE("Creative", "Diagonal studio band & expressive type"),
  EDUCATIONAL("Educational", "Structured badge & clear chapter cues"),
}

@Serializable
enum class CoverImagePlacement(val label: String) {
  CENTER_FRAME("Center Art"),
  TOP_BANNER("Top Banner"),
  FULL_BLEED("Full Cover"),
  BADGE_BOTTOM("Bottom Accent"),
}

@Serializable
data class BookCoverConfig(
  val template: BookCoverTemplate = BookCoverTemplate.CLASSIC,
  val backgroundHex: String = "#1F2937",
  val accentHex: String = "#D97706",
  val titleColorHex: String = "#FFFFFF",
  val subtitleColorHex: String = "#E5E7EB",
  val titleFontSizeSp: Float = 28f,
  val subtitleFontSizeSp: Float = 15f,
  val alignment: BookTextAlignment = BookTextAlignment.CENTER,
  val showDecorativeBorder: Boolean = true,
  val showDecorativeEmblem: Boolean = true,
  val coverImagePath: String? = null,
  val coverBackgroundImagePath: String? = null,
  val imagePlacement: CoverImagePlacement = CoverImagePlacement.CENTER_FRAME,
  val topSpacingDp: Float = 36f,
)

@Serializable
enum class BookPageSize(val label: String, val widthPt: Int, val heightPt: Int) {
  A4("A4 (210×297mm)", 595, 842),
  A5("A5 (148×210mm)", 420, 595),
  LETTER("US Letter", 612, 792),
  TRADE_6X9("Book 6×9 in", 432, 648),
}

@Serializable
enum class BookOrientation(val label: String) {
  PORTRAIT("Portrait"),
  LANDSCAPE("Landscape"),
}

@Serializable
enum class BookMarginPreset(val label: String, val horizontalPt: Int, val verticalPt: Int) {
  NARROW("Narrow", 32, 36),
  NORMAL("Standard", 48, 52),
  WIDE("Wide Book", 64, 64),
  CUSTOM("Custom", 52, 54),
}

@Serializable
data class BookLayoutConfig(
  val pageSize: BookPageSize = BookPageSize.A5,
  val orientation: BookOrientation = BookOrientation.PORTRAIT,
  val marginPreset: BookMarginPreset = BookMarginPreset.NORMAL,
  val customMarginPt: Int = 48,
  val lineSpacingMultiplier: Float = 1.38f,
  val paragraphSpacingDp: Float = 8f,
  val interiorBackgroundHex: String = "#FFFDF7",
  val interiorBackgroundPattern: BookBackgroundPattern = BookBackgroundPattern.CLASSIC_CREAM,
  val interiorBackgroundImagePath: String? = null,
  val showHeaders: Boolean = true,
  val headerText: String = "",
  val showFooters: Boolean = true,
  val footerText: String = "",
  val showPageNumbers: Boolean = true,
  val includeTableOfContents: Boolean = true,
  val headingFontId: String = "builtin_serif",
  val bodyFontId: String = "builtin_serif",
  val bodyFontSizeSp: Float = 12.5f,
)

@Serializable
data class ImportedFontEntry(
  val id: String,
  val displayName: String,
  val filePath: String,
  val format: String, // TTF or OTF
  val licenseAcknowledgement: String = "User-imported font (check font license before commercial publishing)",
  val importedAtMs: Long = System.currentTimeMillis(),
  val isBuiltIn: Boolean = false,
)

@Serializable
enum class BookExportMode(val title: String, val subtitle: String) {
  ORIGINAL_SCANNED_PDF(
    title = "Original Scanned PDF",
    subtitle = "Preserves exact scanned page images in order with selectable quality & compression.",
  ),
  EDITABLE_TEXT_BOOK_PDF(
    title = "Editable Text Book PDF",
    subtitle = "Generates selectable, searchable book PDF with cover, TOC, theme, fonts & page numbers.",
  ),
}

@Serializable
data class BookProject(
  val id: String = UUID.randomUUID().toString(),
  val title: String = "Untitled Book",
  val subtitle: String = "",
  val author: String = "",
  val mode: BookCreationMode = BookCreationMode.WRITE,
  val languageCode: String = "auto",
  val chapters: List<BookChapter> = listOf(BookChapter(title = "Chapter 1")),
  val scannedPages: List<BookScannedPage> = emptyList(),
  val selectedThemeId: String = "classic_book",
  val coverConfig: BookCoverConfig = BookCoverConfig(),
  val layoutConfig: BookLayoutConfig = BookLayoutConfig(),
  val ocrReviewConfirmed: Boolean = false,
  val lastStepRoute: String = "editor",
  val createdAtMs: Long = System.currentTimeMillis(),
  val modifiedAtMs: Long = System.currentTimeMillis(),
) {
  val reviewedPageCount: Int
    get() = scannedPages.count { it.isReviewed }

  val completedOcrCount: Int
    get() = scannedPages.count { it.ocrStatus == ScanOcrStatus.COMPLETED }

  val allScannedPagesReviewed: Boolean
    get() = scannedPages.isNotEmpty() && scannedPages.all { it.isReviewed }

  val wordCountEstimate: Int
    get() {
      val chapterWords =
        chapters.sumOf { ch ->
          ch.blocks.sumOf { b -> b.text.trim().split(Regex("\\s+")).count { it.isNotBlank() } }
        }
      return chapterWords
    }
}

object BookThemeCatalog {
  val builtInThemes: List<BookThemeSpec> =
    listOf(
      BookThemeSpec(
        id = "classic_book",
        name = "Classic Book",
        description = "Warm cream paper, deep charcoal ink, timeless literary margins",
        category = "Classic",
        backgroundHex = "#FAF5E8",
        surfaceHex = "#FFFDF8",
        textHex = "#1E1B18",
        headingHex = "#7C2D12",
        accentHex = "#B45309",
        pattern = BookBackgroundPattern.CLASSIC_CREAM,
        headingFontStyle = "SERIF",
        bodyFontStyle = "SERIF",
      ),
      BookThemeSpec(
        id = "modern_minimal",
        name = "Modern Minimal",
        description = "Crisp white canvas, geometric sans headings, clean rhythm",
        category = "Modern",
        backgroundHex = "#FFFFFF",
        surfaceHex = "#F8FAFC",
        textHex = "#0F172A",
        headingHex = "#0F172A",
        accentHex = "#2563EB",
        pattern = BookBackgroundPattern.SOLID,
        headingFontStyle = "SANS",
        bodyFontStyle = "SANS",
      ),
      BookThemeSpec(
        id = "academic",
        name = "Academic",
        description = "Structured scholarly tone with slate headings and wide readability",
        category = "Academic",
        backgroundHex = "#F8FAFC",
        surfaceHex = "#FFFFFF",
        textHex = "#1E293B",
        headingHex = "#1E3A8A",
        accentHex = "#0284C7",
        pattern = BookBackgroundPattern.MINIMAL_GRID,
        headingFontStyle = "SERIF",
        bodyFontStyle = "SERIF",
      ),
      BookThemeSpec(
        id = "educational",
        name = "Educational",
        description = "Friendly teal-accent study guide layout for textbooks & notes",
        category = "Educational",
        backgroundHex = "#F4FBF8",
        surfaceHex = "#FFFFFF",
        textHex = "#132A24",
        headingHex = "#0F766E",
        accentHex = "#0D9488",
        pattern = BookBackgroundPattern.LIGHT_TEXTURE,
        headingFontStyle = "SANS",
        bodyFontStyle = "SERIF",
      ),
      BookThemeSpec(
        id = "religious_book",
        name = "Religious Book",
        description = "Dignified ivory folio with emerald & gold ornamental framing",
        category = "Religious",
        backgroundHex = "#FCF8EC",
        surfaceHex = "#FFFDF6",
        textHex = "#1A1814",
        headingHex = "#14532D",
        accentHex = "#A16207",
        pattern = BookBackgroundPattern.ELEGANT_BORDER,
        headingFontStyle = "SERIF",
        bodyFontStyle = "SERIF",
      ),
      BookThemeSpec(
        id = "elegant",
        name = "Elegant",
        description = "Editorial burgundy titles on silk-ivory pages",
        category = "Creative",
        backgroundHex = "#FDFBF7",
        surfaceHex = "#F7F1EB",
        textHex = "#292023",
        headingHex = "#881337",
        accentHex = "#BE185D",
        pattern = BookBackgroundPattern.ELEGANT_BORDER,
        headingFontStyle = "SERIF",
        bodyFontStyle = "SERIF",
      ),
      BookThemeSpec(
        id = "vintage",
        name = "Vintage",
        description = "Aged parchment tone, sepia ink, classic monograph atmosphere",
        category = "Classic",
        backgroundHex = "#F3E8D2",
        surfaceHex = "#FAF1DE",
        textHex = "#342619",
        headingHex = "#5C2D12",
        accentHex = "#92400E",
        pattern = BookBackgroundPattern.CLASSIC_CREAM,
        headingFontStyle = "TYPEWRITER",
        bodyFontStyle = "SERIF",
      ),
      BookThemeSpec(
        id = "newspaper_style",
        name = "Newspaper Style",
        description = "High-contrast newsprint gray with crisp editorial rules",
        category = "Editorial",
        backgroundHex = "#F4F4F0",
        surfaceHex = "#FAFAF7",
        textHex = "#111827",
        headingHex = "#111827",
        accentHex = "#DC2626",
        pattern = BookBackgroundPattern.LIGHT_TEXTURE,
        headingFontStyle = "SERIF",
        bodyFontStyle = "SERIF",
      ),
      BookThemeSpec(
        id = "childrens_book",
        name = "Children's Book",
        description = "Bright playful indigo & amber accents with roomy story spacing",
        category = "Creative",
        backgroundHex = "#FFFBEB",
        surfaceHex = "#FFFFFF",
        textHex = "#1E1B4B",
        headingHex = "#4338CA",
        accentHex = "#EA580C",
        pattern = BookBackgroundPattern.SOLID,
        headingFontStyle = "SANS",
        bodyFontStyle = "SANS",
      ),
      BookThemeSpec(
        id = "professional_report",
        name = "Professional Report",
        description = "Executive charcoal & steel navy layout for business manuals",
        category = "Business",
        backgroundHex = "#FFFFFF",
        surfaceHex = "#F1F5F9",
        textHex = "#0F172A",
        headingHex = "#1E293B",
        accentHex = "#0369A1",
        pattern = BookBackgroundPattern.MINIMAL_GRID,
        headingFontStyle = "SANS",
        bodyFontStyle = "SANS",
      ),
    )

  val builtInFontEntries: List<ImportedFontEntry> =
    listOf(
      ImportedFontEntry("builtin_serif", "Classic Book Serif", "", "SYSTEM", "Built-in Android Serif", 0L, isBuiltIn = true),
      ImportedFontEntry("builtin_sans", "Modern Clean Sans", "", "SYSTEM", "Built-in Android Sans", 0L, isBuiltIn = true),
      ImportedFontEntry("builtin_mono", "Typewriter Mono", "", "SYSTEM", "Built-in Android Monospace", 0L, isBuiltIn = true),
      ImportedFontEntry("builtin_hand", "Storybook Hand", "", "BUNDLED", "Built-in Bundled Caveat/Indie", 0L, isBuiltIn = true),
    )

  fun findById(id: String, imported: List<BookThemeSpec>): BookThemeSpec =
    (builtInThemes + imported).firstOrNull { it.id == id } ?: builtInThemes.first()
}
