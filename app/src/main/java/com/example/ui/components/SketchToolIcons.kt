package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Article
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CallMerge
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.FindInPage
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.ImageSearch
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Slideshow
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ManagedPdfEntity
import com.example.ui.theme.LocalPocketThemeIdentity
import com.example.ui.theme.ThemeCardBorderMode
import com.example.ui.theme.buildChamferedPath
import com.example.ui.theme.buildSketchRectPath

enum class PdfToolAction {
  IMAGE_TO_PDF,
  SMART_SCAN,
  IMPORT_PDF,
  COMPRESS,
  PDF_TO_JPG,
  MERGE_PDF,
  DOCX_TO_PDF,
  MORE,
  PPT_TO_PDF,
  PDF_TO_WORD,
  PDF_TO_PPT,
  SCAN_ID_CARD,
  PRINT_PDF,
  DOODLE,
  ADD_TEXT,
  SIGNATURE,
  LOCK_PDF,
  UNLOCK_PDF,
  SPLIT_ORGANIZE,
  PAGE_OCR,
  PHOTO_TO_TEXT,
  EDIT_PDF,
  BOOK_MAKER,
}

private data class ToolVisualGlyphSpec(
  val accentColor: Color,
  val primaryIcon: ImageVector,
  val overlayBadgeIcon: ImageVector? = null,
)

@Composable
fun SketchToolBadgeIcon(
  tool: PdfToolAction,
  modifier: Modifier = Modifier,
  circleSize: Dp = 54.dp,
  seed: Int = tool.ordinal + 5,
) {
  val identity = LocalPocketThemeIdentity.current
  val isDark = identity.isDark
  val inkColor = MaterialTheme.colorScheme.outline
  val circleBg =
    if (isDark) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface

  val spec =
    when (tool) {
      PdfToolAction.IMAGE_TO_PDF ->
        ToolVisualGlyphSpec(
          accentColor = Color(0xFFE11D48),
          primaryIcon = Icons.Rounded.AddPhotoAlternate,
          overlayBadgeIcon = Icons.Rounded.PictureAsPdf,
        )
      PdfToolAction.SMART_SCAN ->
        ToolVisualGlyphSpec(
          accentColor = Color(0xFF2563EB),
          primaryIcon = Icons.Rounded.DocumentScanner,
        )
      PdfToolAction.IMPORT_PDF ->
        ToolVisualGlyphSpec(
          accentColor = Color(0xFFD97706),
          primaryIcon = Icons.Rounded.FolderOpen,
        )
      PdfToolAction.COMPRESS ->
        ToolVisualGlyphSpec(
          accentColor = Color(0xFFDC2626),
          primaryIcon = Icons.Rounded.Compress,
        )
      PdfToolAction.PDF_TO_JPG ->
        ToolVisualGlyphSpec(
          accentColor = Color(0xFFE11D48),
          primaryIcon = Icons.Rounded.Collections,
          overlayBadgeIcon = Icons.Rounded.Image,
        )
      PdfToolAction.MERGE_PDF ->
        ToolVisualGlyphSpec(
          accentColor = Color(0xFFF59E0B),
          primaryIcon = Icons.Rounded.CallMerge,
        )
      PdfToolAction.DOCX_TO_PDF ->
        ToolVisualGlyphSpec(
          accentColor = Color(0xFF2563EB),
          primaryIcon = Icons.Rounded.Description,
          overlayBadgeIcon = Icons.Rounded.SwapHoriz,
        )
      PdfToolAction.MORE ->
        ToolVisualGlyphSpec(
          accentColor = Color(0xFF10B981),
          primaryIcon = Icons.Rounded.GridView,
        )
      PdfToolAction.PPT_TO_PDF ->
        ToolVisualGlyphSpec(
          accentColor = Color(0xFFEA580C),
          primaryIcon = Icons.Rounded.Slideshow,
          overlayBadgeIcon = Icons.Rounded.PictureAsPdf,
        )
      PdfToolAction.PDF_TO_WORD ->
        ToolVisualGlyphSpec(
          accentColor = Color(0xFF1D4ED8),
          primaryIcon = Icons.Rounded.Article,
          overlayBadgeIcon = Icons.Rounded.SwapHoriz,
        )
      PdfToolAction.PDF_TO_PPT ->
        ToolVisualGlyphSpec(
          accentColor = Color(0xFFEA580C),
          primaryIcon = Icons.Rounded.Slideshow,
          overlayBadgeIcon = Icons.Rounded.SwapHoriz,
        )
      PdfToolAction.SCAN_ID_CARD ->
        ToolVisualGlyphSpec(
          accentColor = Color(0xFF0D9488),
          primaryIcon = Icons.Rounded.Badge,
        )
      PdfToolAction.PRINT_PDF ->
        ToolVisualGlyphSpec(
          accentColor = Color(0xFF3B82F6),
          primaryIcon = Icons.Rounded.Print,
        )
      PdfToolAction.DOODLE ->
        ToolVisualGlyphSpec(
          accentColor = Color(0xFF8B5CF6),
          primaryIcon = Icons.Rounded.Draw,
        )
      PdfToolAction.ADD_TEXT ->
        ToolVisualGlyphSpec(
          accentColor = Color(0xFF10B981),
          primaryIcon = Icons.Rounded.TextFields,
        )
      PdfToolAction.SIGNATURE ->
        ToolVisualGlyphSpec(
          accentColor = Color(0xFF7C3AED),
          primaryIcon = Icons.Rounded.Gesture,
        )
      PdfToolAction.LOCK_PDF ->
        ToolVisualGlyphSpec(
          accentColor = Color(0xFF2563EB),
          primaryIcon = Icons.Rounded.Lock,
        )
      PdfToolAction.UNLOCK_PDF ->
        ToolVisualGlyphSpec(
          accentColor = Color(0xFF0284C7),
          primaryIcon = Icons.Rounded.LockOpen,
        )
      PdfToolAction.SPLIT_ORGANIZE ->
        ToolVisualGlyphSpec(
          accentColor = Color(0xFFDB2777),
          primaryIcon = Icons.Rounded.ContentCut,
        )
      PdfToolAction.PAGE_OCR ->
        ToolVisualGlyphSpec(
          accentColor = Color(0xFF0F766E),
          primaryIcon = Icons.Rounded.FindInPage,
        )
      PdfToolAction.PHOTO_TO_TEXT ->
        ToolVisualGlyphSpec(
          accentColor = Color(0xFF0284C7),
          primaryIcon = Icons.Rounded.ImageSearch,
        )
      PdfToolAction.EDIT_PDF ->
        ToolVisualGlyphSpec(
          accentColor = Color(0xFFE11D48),
          primaryIcon = Icons.Rounded.EditNote,
        )
      PdfToolAction.BOOK_MAKER ->
        ToolVisualGlyphSpec(
          accentColor = Color(0xFFD97706),
          primaryIcon = Icons.Rounded.AutoStories,
        )
    }

  Box(
    modifier =
      modifier
        .size(circleSize)
        .drawBehind {
          when (identity.cardBorderMode) {
            ThemeCardBorderMode.HAND_INKED_SKETCH -> {
              val offsetPx = 2.dp.toPx()
              val w = size.width - offsetPx
              val h = size.height - offsetPx
              val shadowPath =
                buildSketchRectPath(
                  width = w,
                  height = h,
                  cornerRadiusPx = w * 0.36f,
                  wobblePx = 1.4.dp.toPx(),
                  seed = seed,
                  offsetX = offsetPx,
                  offsetY = offsetPx,
                )
              drawPath(path = shadowPath, color = inkColor.copy(alpha = if (isDark) 0.4f else 0.72f))

              val path =
                buildSketchRectPath(
                  width = w,
                  height = h,
                  cornerRadiusPx = w * 0.36f,
                  wobblePx = 1.4.dp.toPx(),
                  seed = seed,
                )
              drawPath(path = path, color = circleBg)
              drawPath(
                path = path,
                color = inkColor,
                style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
              )
            }

            ThemeCardBorderMode.CYANOTYPE_PLATE -> {
              val plate =
                buildChamferedPath(
                  width = size.width,
                  height = size.height,
                  majorCutPx = 9.dp.toPx(),
                  minorCutPx = 3.dp.toPx(),
                )
              drawPath(path = plate, color = circleBg)
              drawPath(
                path = plate,
                color = identity.accentRimColor.copy(alpha = 0.80f),
                style = Stroke(width = 1.25.dp.toPx()),
              )
            }

            ThemeCardBorderMode.BAUHAUS_GRID -> {
              val cr = androidx.compose.ui.geometry.CornerRadius(size.width * 0.22f, size.width * 0.22f)
              val off = 1.8.dp.toPx()
              drawRoundRect(
                color = inkColor.copy(alpha = if (isDark) 0.45f else 0.72f),
                topLeft = androidx.compose.ui.geometry.Offset(off, off),
                size = size,
                cornerRadius = cr,
              )
              drawRoundRect(color = circleBg, cornerRadius = cr)
              drawRoundRect(
                color = inkColor.copy(alpha = 0.80f),
                cornerRadius = cr,
                style = Stroke(width = 1.3.dp.toPx()),
              )
            }

            ThemeCardBorderMode.GOUACHE_FRAME -> {
              val cr = androidx.compose.ui.geometry.CornerRadius(size.width * 0.30f, size.width * 0.30f)
              drawRoundRect(color = circleBg, cornerRadius = cr)
              drawRoundRect(
                color = identity.accentRimColor.copy(alpha = 0.65f),
                cornerRadius = cr,
                style = Stroke(width = 1.2.dp.toPx()),
              )
            }

            else -> {
              val cr = androidx.compose.ui.geometry.CornerRadius(size.width * 0.34f, size.width * 0.34f)
              drawRoundRect(color = circleBg, cornerRadius = cr)
              drawRoundRect(
                color = spec.accentColor.copy(alpha = 0.32f),
                cornerRadius = cr,
                style = Stroke(width = 1.15.dp.toPx()),
              )
            }
          }
        },
    contentAlignment = Alignment.Center,
  ) {
    Surface(
      shape = RoundedCornerShape(circleSize * 0.28f),
      color = spec.accentColor.copy(alpha = if (isDark) 0.24f else 0.14f),
      modifier = Modifier.size(circleSize * 0.72f),
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(
          imageVector = spec.primaryIcon,
          contentDescription = null,
          tint = spec.accentColor,
          modifier = Modifier.size(circleSize * 0.44f),
        )
      }
    }

    spec.overlayBadgeIcon?.let { miniIcon ->
      Surface(
        shape = CircleShape,
        color = spec.accentColor,
        border = BorderStroke(1.5.dp, circleBg),
        modifier =
          Modifier.size(circleSize * 0.34f)
            .align(Alignment.BottomEnd)
            .offset(x = (-2).dp, y = (-2).dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = miniIcon,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(circleSize * 0.20f),
          )
        }
      }
    }
  }
}

@Composable
fun PdfPageThumbnail(
  pdf: ManagedPdfEntity,
  renderThumbnail: suspend (ManagedPdfEntity) -> Bitmap?,
  isLocked: Boolean = false,
  modifier: Modifier = Modifier,
) {
  val thumbBitmap by
    produceState<Bitmap?>(initialValue = null, pdf.id, pdf.modifiedAtMs, isLocked) {
      value = if (isLocked) null else renderThumbnail(pdf)
    }

  Surface(
    modifier = modifier.size(width = 52.dp, height = 66.dp),
    shape = RoundedCornerShape(10.dp),
    color = if (isLocked) MaterialTheme.colorScheme.secondaryContainer else Color.White,
    border = BorderStroke(1.3.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
    tonalElevation = 1.dp,
  ) {
    val bmp = thumbBitmap
    Box(modifier = Modifier.fillMaxSize()) {
      when {
        isLocked -> {
          Column(
            modifier = Modifier.fillMaxSize().padding(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
          ) {
            Icon(
              imageVector = Icons.Rounded.Lock,
              contentDescription = "Locked PDF",
              tint = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.size(22.dp),
            )
            Text(
              text = "Locked",
              style = MaterialTheme.typography.labelSmall,
              fontSize = 9.sp,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
          }
        }
        bmp != null -> {
          Image(
            bitmap = bmp.asImageBitmap(),
            contentDescription = "Thumbnail of ${pdf.displayName}",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(9.dp)),
          )
        }
        else -> {
          Box(
            modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f)),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Rounded.PictureAsPdf,
              contentDescription = "PDF Document",
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(24.dp),
            )
          }
        }
      }
    }
  }
}
