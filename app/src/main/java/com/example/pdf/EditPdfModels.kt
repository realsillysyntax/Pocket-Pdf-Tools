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

enum class EditorFontFamily(val label: String) {
  SANS("Clean Sans"),
  SERIF("Classic Serif"),
  MONO("Typewriter Mono"),
  HANDWRITING("Handwriting"),
  SKETCH("Sketch Marker"),
  TYPEWRITER("Vintage Typewriter"),
}

enum class EditorTextAlignment(val label: String) {
  LEFT("Left"),
  CENTER("Center"),
  RIGHT("Right"),
}

enum class EditorToolMode(val label: String) {
  SELECT("Select"),
  ADD_TEXT("Add Text"),
  TEXT_BOX("Text Box"),
  REPLACE_TEXT("Cover & Replace"),
  IMAGE("Add Image"),
  MARKUP("Markup"),
  SHAPE("Shapes"),
  DRAW("Draw"),
  REDACT("Redact"),
  SIGNATURE("AI Sign"),
  PAGES("Pages"),
}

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
) {
  val normCenterX: Float
    get() = ((normLeft + normRight) * 0.5f).coerceIn(0.02f, 0.98f)

  val normCenterY: Float
    get() = ((normTop + normBottom) * 0.5f).coerceIn(0.02f, 0.98f)

  val widthFraction: Float
    get() = (normRight - normLeft).coerceIn(0.12f, 0.92f)
}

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
)

sealed interface PdfEditLayer {
  val id: String

  data class TextLayer(
    override val id: String = UUID.randomUUID().toString(),
    val text: String,
    val normCenterX: Float = 0.5f,
    val normCenterY: Float = 0.35f,
    val widthFraction: Float = 0.55f,
    val heightFractionHint: Float = 0.06f,
    val fontFamily: EditorFontFamily = EditorFontFamily.SANS,
    val fontSizeSp: Float = 15f,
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
  ) : PdfEditLayer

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
  ) : PdfEditLayer

  data class MarkupLayer(
    override val id: String = UUID.randomUUID().toString(),
    val markupType: TextMarkupType,
    val normLeft: Float,
    val normTop: Float,
    val normRight: Float,
    val normBottom: Float,
    val colorArgb: Int,
  ) : PdfEditLayer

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

  data class DoodleLayer(
    override val id: String = UUID.randomUUID().toString(),
    val strokes: List<DoodleStrokeData>,
  ) : PdfEditLayer

  data class RedactionLayer(
    override val id: String = UUID.randomUUID().toString(),
    val normLeft: Float,
    val normTop: Float,
    val normRight: Float,
    val normBottom: Float,
    val fillColorArgb: Int = Color.BLACK,
  ) : PdfEditLayer
}

data class EditorPageSpec(
  val id: String = UUID.randomUUID().toString(),
  val originalPageIndex: Int?,
  val insertedImagePath: String? = null,
  val rotationDeltaDegrees: Int = 0,
  val layers: List<PdfEditLayer> = emptyList(),
) {
  val isBlankPage: Boolean
    get() = originalPageIndex == null && insertedImagePath == null

  val isImagePage: Boolean
    get() = originalPageIndex == null && insertedImagePath != null

  val hasRedactions: Boolean
    get() = layers.any { it is PdfEditLayer.RedactionLayer }
}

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
): Typeface {
  val style =
    when {
      isBold && isItalic -> Typeface.BOLD_ITALIC
      isBold -> Typeface.BOLD
      isItalic -> Typeface.ITALIC
      else -> Typeface.NORMAL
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

fun resolveComposeFontFamily(family: EditorFontFamily): FontFamily =
  when (family) {
    EditorFontFamily.SANS ->
      FontFamily(
        Font(R.font.plus_jakarta_sans, FontWeight.Normal),
        Font(R.font.plus_jakarta_sans, FontWeight.Bold),
        Font(R.font.plus_jakarta_sans, FontWeight.Normal, FontStyle.Italic),
      )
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
