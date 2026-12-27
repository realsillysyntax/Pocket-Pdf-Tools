package com.example.pdf

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.core.content.res.ResourcesCompat
import com.example.R
import java.io.File
import java.util.UUID
import kotlinx.serialization.Serializable

@Serializable
enum class EditorFontFamily(val label: String) {
  SANS("Clean Sans"),
  SERIF("Classic Serif"),
  MONO("Typewriter Mono"),
  HANDWRITING("Handwriting"),
  SKETCH("Sketch Marker"),
  TYPEWRITER("Vintage Typewriter"),
}

@Serializable
enum class EditorTextAlignment(val label: String) {
  LEFT("Left"),
  CENTER("Center"),
  RIGHT("Right"),
}

enum class EditorToolMode(val label: String) {
  SELECT("Select"),
  ADD_TEXT("Add Text"),
  TEXT_BOX("Text Box"),
  REPLACE_TEXT("Edit Text"),
  IMAGE("Add Image"),
  MARKUP("Markup"),
  SHAPE("Shapes"),
  DRAW("Draw"),
  REDACT("Redact"),
  SIGNATURE("AI Sign"),
  PAGES("Pages"),
}

@Serializable
enum class PdfViewerReadingMode(val label: String) {
  PAGINATED_HORIZONTAL("Horizontal Swipe"),
  CONTINUOUS_VERTICAL("Vertical Scroll"),
}

@Serializable
enum class PdfZoomFitMode(val label: String) {
  FIT_PAGE("Fit Page"),
  FIT_WIDTH("Fit Width"),
  ACTUAL_SIZE("Actual Size"),
}

@Serializable
enum class FontMatchQuality(val label: String) {
  EXACT_MATCH("Exact Match"),
  IMPORTED_FONT("Imported Font"),
  CLOSE_SUBSTITUTE("Closest Substitute"),
  FALLBACK("Fallback Style"),
}

enum class EditorScanStage(
  val title: String,
  val baseProgress: Float,
) {
  OPENING_DOCUMENT("Opening Document", 0.14f),
  ANALYZING_STRUCTURE("Analyzing PDF Structure", 0.30f),
  DETECTING_TEXT_LAYOUT("Detecting Text & Layout", 0.50f),
  IDENTIFYING_FONTS("Identifying Fonts", 0.70f),
  RECOGNIZING_POSITIONS("Recognizing Text Positions", 0.86f),
  PREPARING_WORKSPACE("Preparing Editing Workspace", 0.96f),
  READY("Workspace Ready", 1.0f),
}

data class EditorScanProgress(
  val stage: EditorScanStage = EditorScanStage.OPENING_DOCUMENT,
  val progressFraction: Float = 0.08f,
  val detail: String = "Loading PDF stream...",
  val detectedFonts: List<String> = emptyList(),
  val spansRecognized: Int = 0,
  val isComplete: Boolean = false,
)

@Serializable
data class ImportedCustomFont(
  val id: String,
  val displayName: String,
  val filePath: String,
  val sha256: String,
  val isBold: Boolean = false,
  val isItalic: Boolean = false,
  val canEmbedInPdf: Boolean = true,
  val licenseNote: String = "Embeddable custom font",
  val addedAtMs: Long = System.currentTimeMillis(),
)

enum class PageTextClassification {
  TEXT_EDITABLE,
  SCANNED_NEEDS_OCR,
  COMPLEX_LAYOUT,
  BLANK_OR_EMPTY,
}

data class PdfPageTextAnalysis(
  val classification: PageTextClassification,
  val totalSpanCount: Int,
  val directlyEditableCount: Int,
  val imageCount: Int,
  val formXObjectCount: Int,
  val hasEncodingWarnings: Boolean,
  val statusMessage: String,
  val pageWidthPt: Float = 595f,
  val pageHeightPt: Float = 842f,
  val detectedFontFamilies: List<String> = emptyList(),
  val hasEmbeddedFonts: Boolean = false,
  val hasUnavailableFonts: Boolean = false,
)

data class PdfTextSpanElement(
  val id: String,
  val pageIndex: Int,
  val text: String,
  val normLeft: Float,
  val normTop: Float,
  val normRight: Float,
  val normBottom: Float,
  val fontName: String,
  val fontSizePt: Float,
  val colorArgb: Int = Color.parseColor("#111827"),
  val isBold: Boolean = false,
  val isItalic: Boolean = false,
  val streamStartOpIndex: Int = -1,
  val streamEndOpIndex: Int = -1,
  val isDirectlyEditable: Boolean = false,
  val warningReason: String? = null,
  val isEmbeddedFont: Boolean = false,
  val fontWeightNumeric: Int = if (isBold) 700 else 400,
  val inferredLineSpacing: Float = 1.2f,
  val inferredAlignment: EditorTextAlignment = EditorTextAlignment.LEFT,
  val matchedFamily: EditorFontFamily = EditorFontFamily.SANS,
  val matchQuality: FontMatchQuality = FontMatchQuality.CLOSE_SUBSTITUTE,
  val matchSummary: String = "",
  val importedFontId: String? = null,
) {
  val normCenterX: Float
    get() = ((normLeft + normRight) * 0.5f).coerceIn(0.02f, 0.98f)

  val normCenterY: Float
    get() = ((normTop + normBottom) * 0.5f).coerceIn(0.02f, 0.98f)

  val widthFraction: Float
    get() = (normRight - normLeft).coerceIn(0.12f, 0.92f)
}

@Serializable
data class PdfWordBox(
  val id: String,
  val pageIndex: Int,
  val lineIndex: Int,
  val wordIndexInPage: Int,
  val text: String,
  val normLeft: Float,
  val normTop: Float,
  val normRight: Float,
  val normBottom: Float,
  val isFromOcr: Boolean = false,
) {
  val normCenterX: Float
    get() = ((normLeft + normRight) * 0.5f).coerceIn(0f, 1f)

  val normCenterY: Float
    get() = ((normTop + normBottom) * 0.5f).coerceIn(0f, 1f)
}

@Serializable
enum class PdfTextEditAction {
  REPLACE,
  DELETE,
}

@Serializable
data class PdfTextEditOp(
  val id: String = UUID.randomUUID().toString(),
  val targetSpanId: String,
  val streamStartOpIndex: Int,
  val streamEndOpIndex: Int,
  val action: PdfTextEditAction,
  val originalText: String,
  val newText: String = "",
  val normLeft: Float,
  val normTop: Float,
  val normRight: Float,
  val normBottom: Float,
  val fontFamily: EditorFontFamily = EditorFontFamily.SANS,
  val fontSizeSp: Float = 12f,
  val colorArgb: Int = Color.parseColor("#111827"),
  val isBold: Boolean = false,
  val isItalic: Boolean = false,
  val alignment: EditorTextAlignment = EditorTextAlignment.LEFT,
  val useOverlayFallback: Boolean = false,
  val fallbackCoverColorArgb: Int = Color.WHITE,
  val overrideFontFamily: Boolean = false,
  val origColorArgb: Int = colorArgb,
  val origFontSizePt: Float = fontSizeSp,
  val isUnderline: Boolean = false,
  val lineSpacingMultiplier: Float = 1.2f,
  val importedFontId: String? = null,
  val fontMatchQuality: FontMatchQuality = FontMatchQuality.CLOSE_SUBSTITUTE,
  val detectedFontRawName: String = "",
)

data class AiFontMatchSuggestion(
  val fontFamily: EditorFontFamily,
  val fontSizeSp: Float,
  val colorArgb: Int,
  val isBold: Boolean,
  val isItalic: Boolean,
  val alignment: EditorTextAlignment,
  val letterSpacingEm: Float,
  val backgroundColorArgb: Int,
  val confidenceNote: String,
  val usedCloudAi: Boolean,
  val matchQuality: FontMatchQuality = FontMatchQuality.CLOSE_SUBSTITUTE,
  val detectedFontName: String = "",
  val lineSpacingMultiplier: Float = 1.2f,
  val importedFontId: String? = null,
)

const val DEFAULT_ADD_TEXT_FONT_SIZE_SP = 24f

@Serializable
sealed interface PdfEditLayer {
  val id: String

  @Serializable
  data class TextLayer(
    override val id: String = UUID.randomUUID().toString(),
    val text: String,
    val normCenterX: Float = 0.5f,
    val normCenterY: Float = 0.35f,
    val widthFraction: Float = 0.55f,
    val heightFractionHint: Float = 0.06f,
    val fontFamily: EditorFontFamily = EditorFontFamily.SANS,
    val fontSizeSp: Float = DEFAULT_ADD_TEXT_FONT_SIZE_SP,
    val colorArgb: Int = Color.parseColor("#111827"),
    val isBold: Boolean = false,
    val isItalic: Boolean = false,
    val alignment: EditorTextAlignment = EditorTextAlignment.LEFT,
    val letterSpacingEm: Float = 0f,
    val lineHeightMultiplier: Float = 1.2f,
    val rotationDegrees: Float = 0f,
    val isBoxed: Boolean = false,
    val boxFillColorArgb: Int? = null,
    val boxBorderColorArgb: Int? = Color.parseColor("#1D4ED8"),
    val paddingDp: Float = 8f,
    val isReplacementMask: Boolean = false,
    val coverColorArgb: Int? = Color.WHITE,
    val isUnderline: Boolean = false,
    val importedFontId: String? = null,
  ) : PdfEditLayer

  @Serializable
  data class ImageLayer(
    override val id: String = UUID.randomUUID().toString(),
    val cachedImagePath: String,
    val normCenterX: Float = 0.5f,
    val normCenterY: Float = 0.5f,
    val widthFraction: Float = 0.38f,
    val aspectRatio: Float = 1f,
    val rotationDegrees: Float = 0f,
    val opacity: Float = 1f,
  ) : PdfEditLayer

  @Serializable
  data class SignatureLayer(
    override val id: String = UUID.randomUUID().toString(),
    val cachedSignaturePath: String,
    val inkColorArgb: Int = Color.parseColor("#0F172A"),
    val autoContrast: Boolean = true,
    val backgroundLuminance: Float = 1f,
    val normCenterX: Float = 0.72f,
    val normCenterY: Float = 0.84f,
    val widthFraction: Float = 0.28f,
    val aspectRatio: Float = 2.6f,
    val rotationDegrees: Float = 0f,
    val opacity: Float = 1f,
    val isConfirmed: Boolean = true,
  ) : PdfEditLayer

  @Serializable
  data class MarkupLayer(
    override val id: String = UUID.randomUUID().toString(),
    val markupType: TextMarkupType,
    val normLeft: Float,
    val normTop: Float,
    val normRight: Float,
    val normBottom: Float,
    val colorArgb: Int,
    val strokeWidthPt: Float = 2.4f,
  ) : PdfEditLayer

  @Serializable
  data class ShapeLayer(
    override val id: String = UUID.randomUUID().toString(),
    val shapeType: PdfShapeType,
    val startNormX: Float,
    val startNormY: Float,
    val endNormX: Float,
    val endNormY: Float,
    val strokeColorArgb: Int = Color.parseColor("#D61F26"),
    val fillColorArgb: Int? = null,
    val strokeWidthPt: Float = 2.5f,
  ) : PdfEditLayer

  @Serializable
  data class DoodleLayer(
    override val id: String = UUID.randomUUID().toString(),
    val strokes: List<DoodleStrokeData>,
  ) : PdfEditLayer

  @Serializable
  data class RedactionLayer(
    override val id: String = UUID.randomUUID().toString(),
    val normLeft: Float,
    val normTop: Float,
    val normRight: Float,
    val normBottom: Float,
    val fillColorArgb: Int = Color.BLACK,
  ) : PdfEditLayer
}

@Serializable
data class EditorPageSpec(
  val id: String = UUID.randomUUID().toString(),
  val originalPageIndex: Int?,
  val insertedImagePath: String? = null,
  val rotationDeltaDegrees: Int = 0,
  val layers: List<PdfEditLayer> = emptyList(),
  val textEdits: List<PdfTextEditOp> = emptyList(),
) {
  val isBlankPage: Boolean
    get() = originalPageIndex == null && insertedImagePath == null

  val isImagePage: Boolean
    get() = originalPageIndex == null && insertedImagePath != null

  val hasRedactions: Boolean
    get() = layers.any { it is PdfEditLayer.RedactionLayer }
}

@Serializable
data class EditorDocumentSnapshot(
  val pages: List<EditorPageSpec>,
  val selectedPageIdx: Int,
)

data class EditSessionSource(
  val sessionDir: File,
  val workingPdf: File,
  val displayName: String,
  val sourceUriString: String?,
  val managedPdfId: Long?,
  val unlockedPassword: String?,
  val originalPageCount: Int,
  val isEncryptedLocked: Boolean,
  val canAttemptDirectOverwrite: Boolean,
)

fun resolveAndroidTypeface(
  context: Context,
  family: EditorFontFamily,
  isBold: Boolean,
  isItalic: Boolean,
  importedFontId: String? = null,
): Typeface {
  val style =
    when {
      isBold && isItalic -> Typeface.BOLD_ITALIC
      isBold -> Typeface.BOLD
      isItalic -> Typeface.ITALIC
      else -> Typeface.NORMAL
    }
  if (!importedFontId.isNullOrBlank()) {
    val importedFile = FontLibraryManager.resolveImportedFontFile(context, importedFontId)
    if (importedFile != null && importedFile.exists()) {
      runCatching {
        val loaded = Typeface.createFromFile(importedFile)
        return Typeface.create(loaded, style)
      }
    }
  }
  val resId =
    when (family) {
      EditorFontFamily.SANS -> R.font.plus_jakarta_sans
      EditorFontFamily.SERIF -> null
      EditorFontFamily.MONO -> R.font.jetbrains_mono
      EditorFontFamily.HANDWRITING -> R.font.kalam
      EditorFontFamily.SKETCH -> R.font.pangolin
      EditorFontFamily.TYPEWRITER -> R.font.special_elite
    }
  val base =
    if (resId != null) {
      runCatching { ResourcesCompat.getFont(context, resId) }.getOrNull()
    } else {
      null
    }
      ?: when (family) {
        EditorFontFamily.SANS -> Typeface.SANS_SERIF
        EditorFontFamily.SERIF -> Typeface.SERIF
        EditorFontFamily.MONO -> Typeface.MONOSPACE
        EditorFontFamily.HANDWRITING,
        EditorFontFamily.SKETCH -> Typeface.SANS_SERIF
        EditorFontFamily.TYPEWRITER -> Typeface.MONOSPACE
      }
  return Typeface.create(base, style)
}

fun resolveComposeFontFamily(
  family: EditorFontFamily,
  context: Context? = null,
  importedFontId: String? = null,
): FontFamily {
  if (context != null && !importedFontId.isNullOrBlank()) {
    val importedFile = FontLibraryManager.resolveImportedFontFile(context, importedFontId)
    if (importedFile != null && importedFile.exists()) {
      runCatching {
        return FontFamily(Font(importedFile))
      }
    }
  }
  return when (family) {
    EditorFontFamily.SANS -> FontFamily.SansSerif
    EditorFontFamily.SERIF -> FontFamily.Serif
    EditorFontFamily.MONO ->
      FontFamily(
        Font(R.font.jetbrains_mono, FontWeight.Normal),
        Font(R.font.jetbrains_mono, FontWeight.Bold),
      )
    EditorFontFamily.HANDWRITING ->
      FontFamily(
        Font(R.font.kalam, FontWeight.Normal),
        Font(R.font.kalam, FontWeight.Bold),
      )
    EditorFontFamily.SKETCH ->
      FontFamily(
        Font(R.font.pangolin, FontWeight.Normal),
        Font(R.font.pangolin, FontWeight.Bold),
      )
    EditorFontFamily.TYPEWRITER ->
      FontFamily(
        Font(R.font.special_elite, FontWeight.Normal),
        Font(R.font.special_elite, FontWeight.Bold),
      )
  }
}
