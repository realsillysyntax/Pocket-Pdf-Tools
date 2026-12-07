package com.example.ui.screens.editpdf

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatAlignLeft
import androidx.compose.material.icons.automirrored.rounded.FormatAlignRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material.icons.rounded.FormatAlignCenter
import androidx.compose.material.icons.rounded.FormatBold
import androidx.compose.material.icons.rounded.FormatItalic
import androidx.compose.material.icons.rounded.FormatUnderlined
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RotateLeft
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.pdf.AiFontMatchSuggestion
import com.example.pdf.AiSignatureEngine
import com.example.pdf.DocumentSignatureAnalysis
import com.example.pdf.EditorFontFamily
import com.example.pdf.EditorTextAlignment
import com.example.pdf.FontMatchQuality
import com.example.pdf.ImportedCustomFont
import com.example.pdf.PdfEditLayer
import com.example.pdf.PdfTextEditAction
import com.example.pdf.PdfTextEditOp
import com.example.pdf.PdfTextSpanElement
import com.example.pdf.TypedSignatureStyle
import com.example.pdf.resolveComposeFontFamily
import com.example.ui.theme.AiScanSweepBar
import com.example.ui.theme.AnimatedActionState
import com.example.ui.theme.PocketActionButton
import com.example.ui.theme.PocketBounceIconButton
import com.example.ui.theme.PocketMotionSpecs
import com.example.ui.theme.PocketOutlinedActionButton
import com.example.ui.theme.PocketTonalActionButton
import com.example.ui.theme.SketchCard
import com.example.ui.theme.rememberPrefersReducedMotion
import kotlinx.coroutines.launch

@Composable
fun SelectedLayerInspectorStrip(
  layer: PdfEditLayer,
  importedFonts: List<ImportedCustomFont> = emptyList(),
  onEditText: (PdfEditLayer.TextLayer) -> Unit,
  onUpdateLayer: (PdfEditLayer) -> Unit,
  onOpenFontPicker: () -> Unit = {},
  onCopyTextLayer: () -> Unit = {},
  onCutTextLayer: () -> Unit = {},
  onUnlockSignature: (String) -> Unit = {},
  onCropImage: (PdfEditLayer.ImageLayer) -> Unit = {},
  onDelete: () -> Unit,
  onClearSelection: () -> Unit,
) {
  val textSwatches =
    remember {
      listOf(
        Color(0xFF111827).toArgb(),
        Color(0xFF1E3A8A).toArgb(),
        Color(0xFFD61F26).toArgb(),
        Color(0xFF15803D).toArgb(),
        Color(0xFF6B21A8).toArgb(),
      )
    }

  SketchCard(
    seed = 91,
    modifier =
      Modifier.fillMaxWidth()
        .padding(horizontal = 6.dp, vertical = 2.dp)
        .animateContentSize()
        .testTag("selected_layer_inspector"),
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 2.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      when (layer) {
        is PdfEditLayer.TextLayer -> {
          val importedFontLabel =
            importedFonts.firstOrNull { it.id == layer.importedFontId }?.displayName
          PocketTonalActionButton(
            onClick = { onEditText(layer) },
            text = "Edit Text",
            idleIcon = Icons.Rounded.Edit,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            modifier = Modifier.testTag("selected_text_edit_button"),
          )
          FilterChip(
            selected = false,
            onClick = {
              val all = EditorFontFamily.entries
              val next = all[(all.indexOf(layer.fontFamily) + 1) % all.size]
              onUpdateLayer(layer.copy(fontFamily = next, importedFontId = null))
            },
            label = {
              Text(
                text = importedFontLabel ?: layer.fontFamily.label.substringBefore(" "),
                maxLines = 1,
              )
            },
            modifier = Modifier.testTag("selected_text_font_cycle"),
          )
          PocketBounceIconButton(
            onClick = {
              onUpdateLayer(layer.copy(fontSizeSp = (layer.fontSizeSp - 2f).coerceAtLeast(9f)))
            },
            modifier = Modifier.size(48.dp).testTag("selected_text_size_down"),
          ) {
            Icon(Icons.Rounded.Remove, contentDescription = "Smaller text size")
          }
          Text(
            text = "${layer.fontSizeSp.toInt()}sp",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
          )
          PocketBounceIconButton(
            onClick = {
              onUpdateLayer(layer.copy(fontSizeSp = (layer.fontSizeSp + 2f).coerceAtMost(44f)))
            },
            modifier = Modifier.size(48.dp).testTag("selected_text_size_up"),
          ) {
            Icon(Icons.Rounded.Add, contentDescription = "Larger text size")
          }
          PocketBounceIconButton(
            onClick = {
              val idx = textSwatches.indexOf(layer.colorArgb)
              val nextColor = textSwatches[(idx + 1) % textSwatches.size]
              onUpdateLayer(layer.copy(colorArgb = nextColor))
            },
            modifier = Modifier.size(48.dp).testTag("selected_text_color_cycle"),
          ) {
            Box(
              modifier =
                Modifier.size(22.dp)
                  .clip(CircleShape)
                  .background(Color(layer.colorArgb))
                  .border(1.5.dp, MaterialTheme.colorScheme.outline, CircleShape)
            )
          }
          PocketBounceIconButton(
            onClick = {
              val all = EditorTextAlignment.entries
              val next = all[(all.indexOf(layer.alignment) + 1) % all.size]
              onUpdateLayer(layer.copy(alignment = next))
            },
            modifier = Modifier.size(48.dp).testTag("selected_text_align_cycle"),
          ) {
            val alignIcon =
              when (layer.alignment) {
                EditorTextAlignment.LEFT -> Icons.AutoMirrored.Rounded.FormatAlignLeft
                EditorTextAlignment.CENTER -> Icons.Rounded.FormatAlignCenter
                EditorTextAlignment.RIGHT -> Icons.AutoMirrored.Rounded.FormatAlignRight
              }
            Icon(alignIcon, contentDescription = "Cycle text alignment")
          }
          PocketBounceIconButton(
            onClick = onOpenFontPicker,
            modifier = Modifier.size(48.dp).testTag("selected_text_font_picker_button"),
          ) {
            Icon(Icons.Rounded.FontDownload, contentDescription = "Open font library")
          }
          FilterChip(
            selected = layer.isBold,
            onClick = { onUpdateLayer(layer.copy(isBold = !layer.isBold)) },
            label = { Icon(Icons.Rounded.FormatBold, contentDescription = "Bold") },
            modifier = Modifier.testTag("selected_text_bold"),
          )
          FilterChip(
            selected = layer.isItalic,
            onClick = { onUpdateLayer(layer.copy(isItalic = !layer.isItalic)) },
            label = { Icon(Icons.Rounded.FormatItalic, contentDescription = "Italic") },
            modifier = Modifier.testTag("selected_text_italic"),
          )
          FilterChip(
            selected = layer.isUnderline,
            onClick = { onUpdateLayer(layer.copy(isUnderline = !layer.isUnderline)) },
            label = { Icon(Icons.Rounded.FormatUnderlined, contentDescription = "Underline") },
            modifier = Modifier.testTag("selected_text_underline"),
          )
          PocketBounceIconButton(
            onClick = onCopyTextLayer,
            modifier = Modifier.size(48.dp).testTag("selected_text_copy"),
          ) {
            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy text")
          }
          PocketBounceIconButton(
            onClick = onCutTextLayer,
            modifier = Modifier.size(48.dp).testTag("selected_text_cut"),
          ) {
            Icon(Icons.Rounded.ContentCut, contentDescription = "Cut text")
          }
        }
        is PdfEditLayer.ImageLayer -> {
          Text("Image", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
          PocketTonalActionButton(
            onClick = { onCropImage(layer) },
            text = "Crop",
            idleIcon = Icons.Rounded.Crop,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            modifier = Modifier.testTag("selected_image_crop_button"),
          )
          PocketBounceIconButton(
            onClick = {
              onUpdateLayer(layer.copy(widthFraction = (layer.widthFraction - 0.06f).coerceAtLeast(0.10f)))
            },
            modifier = Modifier.size(48.dp),
          ) {
            Icon(Icons.Rounded.Remove, contentDescription = "Shrink image")
          }
          PocketBounceIconButton(
            onClick = {
              onUpdateLayer(layer.copy(widthFraction = (layer.widthFraction + 0.06f).coerceAtMost(0.92f)))
            },
            modifier = Modifier.size(48.dp),
          ) {
            Icon(Icons.Rounded.Add, contentDescription = "Enlarge image")
          }
          PocketBounceIconButton(
            onClick = { onUpdateLayer(layer.copy(rotationDegrees = (layer.rotationDegrees - 15f) % 360f)) },
            modifier = Modifier.size(48.dp),
          ) {
            Icon(Icons.Rounded.RotateLeft, contentDescription = "Rotate left")
          }
          PocketBounceIconButton(
            onClick = { onUpdateLayer(layer.copy(rotationDegrees = (layer.rotationDegrees + 15f) % 360f)) },
            modifier = Modifier.size(48.dp),
          ) {
            Icon(Icons.Rounded.RotateRight, contentDescription = "Rotate right")
          }
          FilterChip(
            selected = layer.opacity < 0.9f,
            onClick = {
              val nextOpacity = if (layer.opacity > 0.85f) 0.65f else if (layer.opacity > 0.5f) 0.4f else 1f
              onUpdateLayer(layer.copy(opacity = nextOpacity))
            },
            label = { Text("${(layer.opacity * 100).toInt()}%") },
          )
        }
        is PdfEditLayer.SignatureLayer -> {
          Text("Signature", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
          if (layer.isConfirmed) {
            PocketTonalActionButton(
              onClick = { onUnlockSignature(layer.id) },
              text = "Reposition",
              idleIcon = Icons.Rounded.Edit,
              contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
              modifier = Modifier.testTag("selected_signature_reposition_button"),
            )
          }
          PocketBounceIconButton(
            onClick = {
              onUpdateLayer(layer.copy(widthFraction = (layer.widthFraction - 0.05f).coerceAtLeast(0.12f)))
            },
            modifier = Modifier.size(48.dp),
          ) {
            Icon(Icons.Rounded.Remove, contentDescription = "Shrink signature")
          }
          PocketBounceIconButton(
            onClick = {
              onUpdateLayer(layer.copy(widthFraction = (layer.widthFraction + 0.05f).coerceAtMost(0.75f)))
            },
            modifier = Modifier.size(48.dp),
          ) {
            Icon(Icons.Rounded.Add, contentDescription = "Enlarge signature")
          }
          PocketBounceIconButton(
            onClick = { onUpdateLayer(layer.copy(rotationDegrees = (layer.rotationDegrees + 10f) % 360f)) },
            modifier = Modifier.size(48.dp),
          ) {
            Icon(Icons.Rounded.RotateRight, contentDescription = "Rotate signature")
          }
        }
        is PdfEditLayer.RedactionLayer -> {
          Text(
            text = "Redaction (flattens on save)",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.error,
            fontWeight = FontWeight.Bold,
          )
        }
        is PdfEditLayer.ShapeLayer -> {
          Text(layer.shapeType.label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
          listOf(1.8f to "Thin", 3.0f to "Med", 5.0f to "Bold").forEach { (w, lbl) ->
            FilterChip(
              selected = kotlin.math.abs(layer.strokeWidthPt - w) < 0.6f,
              onClick = { onUpdateLayer(layer.copy(strokeWidthPt = w)) },
              label = { Text(lbl) },
            )
          }
        }
        is PdfEditLayer.MarkupLayer -> {
          Text(layer.markupType.label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
          if (layer.markupType != com.example.pdf.TextMarkupType.HIGHLIGHT) {
            listOf(1.8f to "Thin", 3.2f to "Med", 5.5f to "Thick").forEach { (w, lbl) ->
              FilterChip(
                selected = kotlin.math.abs(layer.strokeWidthPt - w) < 0.6f,
                onClick = { onUpdateLayer(layer.copy(strokeWidthPt = w)) },
                label = { Text(lbl) },
              )
            }
          }
        }
        is PdfEditLayer.DoodleLayer -> {
          Text("Freehand Ink", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        }
      }

      PocketBounceIconButton(
        onClick = onDelete,
        modifier = Modifier.size(48.dp).testTag("selected_layer_delete_button"),
      ) {
        Icon(Icons.Rounded.Delete, contentDescription = "Remove layer", tint = MaterialTheme.colorScheme.error)
      }
      TextButton(
        onClick = onClearSelection,
        modifier = Modifier.testTag("selected_layer_done_button"),
      ) {
        Text("Done")
      }
    }
  }
}

@Composable
fun ImageCropDialog(
  layer: PdfEditLayer.ImageLayer,
  onConfirmCrop: (leftFrac: Float, topFrac: Float, rightFrac: Float, bottomFrac: Float) -> Unit,
  onDismiss: () -> Unit,
) {
  val previewBitmap = remember(layer.cachedImagePath) { BitmapFactory.decodeFile(layer.cachedImagePath) }
  var leftTrim by remember(layer.id) { mutableFloatStateOf(0f) }
  var rightTrim by remember(layer.id) { mutableFloatStateOf(0f) }
  var topTrim by remember(layer.id) { mutableFloatStateOf(0f) }
  var bottomTrim by remember(layer.id) { mutableFloatStateOf(0f) }

  val leftFrac = leftTrim.coerceIn(0f, 0.42f)
  val rightFrac = (1f - rightTrim).coerceIn(leftFrac + 0.15f, 1f)
  val topFrac = topTrim.coerceIn(0f, 0.42f)
  val bottomFrac = (1f - bottomTrim).coerceIn(topFrac + 0.15f, 1f)

  AlertDialog(
    onDismissRequest = onDismiss,
    modifier = Modifier.testTag("image_crop_dialog"),
    title = { Text("Crop Image", fontWeight = FontWeight.Bold) },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        if (previewBitmap != null) {
          val aspect = previewBitmap.width.toFloat() / previewBitmap.height.coerceAtLeast(1)
          Box(
            modifier =
              Modifier.fillMaxWidth()
                .height(170.dp)
                .background(Color(0xFF0F172A), RoundedCornerShape(10.dp))
                .padding(8.dp),
            contentAlignment = Alignment.Center,
          ) {
            Box(modifier = Modifier.fillMaxSize()) {
              Image(
                bitmap = previewBitmap.asImageBitmap(),
                contentDescription = "Crop preview",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
              )
              Canvas(modifier = Modifier.fillMaxSize()) {
                val cl = leftFrac * size.width
                val ct = topFrac * size.height
                val cw = ((rightFrac - leftFrac) * size.width).coerceAtLeast(8f)
                val ch = ((bottomFrac - topFrac) * size.height).coerceAtLeast(8f)
                drawRect(
                  color = Color(0xFF38BDF8),
                  topLeft = Offset(cl, ct),
                  size = androidx.compose.ui.geometry.Size(cw, ch),
                  style = Stroke(width = 2.dp.toPx()),
                )
              }
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            FilterChip(
              selected = leftTrim == 0f && rightTrim == 0f && topTrim == 0f && bottomTrim == 0f,
              onClick = {
                leftTrim = 0f; rightTrim = 0f; topTrim = 0f; bottomTrim = 0f
              },
              label = { Text("Original") },
            )
            FilterChip(
              selected = false,
              onClick = {
                if (aspect > 1.05f) {
                  val targetW = 1f / aspect
                  val trim = ((1f - targetW) * 0.5f).coerceIn(0f, 0.4f)
                  leftTrim = trim; rightTrim = trim; topTrim = 0f; bottomTrim = 0f
                } else {
                  val targetH = aspect
                  val trim = ((1f - targetH) * 0.5f).coerceIn(0f, 0.4f)
                  leftTrim = 0f; rightTrim = 0f; topTrim = trim; bottomTrim = trim
                }
              },
              label = { Text("1:1 Square") },
            )
            FilterChip(
              selected = false,
              onClick = {
                leftTrim = 0.08f; rightTrim = 0.08f; topTrim = 0.08f; bottomTrim = 0.08f
              },
              label = { Text("Trim Edges") },
            )
          }
        }

        Text("Left Crop: ${(leftFrac * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
        Slider(value = leftTrim, onValueChange = { leftTrim = it }, valueRange = 0f..0.40f)
        Text("Right Crop: ${(rightTrim * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
        Slider(value = rightTrim, onValueChange = { rightTrim = it }, valueRange = 0f..0.40f)
        Text("Top Crop: ${(topFrac * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
        Slider(value = topTrim, onValueChange = { topTrim = it }, valueRange = 0f..0.40f)
        Text("Bottom Crop: ${(bottomTrim * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
        Slider(value = bottomTrim, onValueChange = { bottomTrim = it }, valueRange = 0f..0.40f)
      }
    },
    confirmButton = {
      PocketActionButton(
        onClick = { onConfirmCrop(leftFrac, topFrac, rightFrac, bottomFrac) },
        text = "Apply Crop",
        idleIcon = Icons.Rounded.Check,
        modifier = Modifier.testTag("image_crop_apply_button"),
      )
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

@Composable
fun TextLayerEditorDialog(
  initialLayer: PdfEditLayer.TextLayer,
  sourceSpan: PdfTextSpanElement?,
  isMatchingFont: Boolean,
  aiSuggestion: AiFontMatchSuggestion?,
  onRequestAiFontMatch: (PdfEditLayer.TextLayer, PdfTextSpanElement?) -> Unit,
  onClearSuggestion: () -> Unit,
  onConfirm: (PdfEditLayer.TextLayer) -> Unit,
  onDismiss: () -> Unit,
) {
  val reducedMotion = rememberPrefersReducedMotion()
  var text by remember(initialLayer.id) { mutableStateOf(initialLayer.text) }
  var fontFamily by remember(initialLayer.id) { mutableStateOf(initialLayer.fontFamily) }
  var fontSizeSp by remember(initialLayer.id) { mutableFloatStateOf(initialLayer.fontSizeSp) }
  var colorArgb by remember(initialLayer.id) { mutableIntStateOf(initialLayer.colorArgb) }
  var isBold by remember(initialLayer.id) { mutableStateOf(initialLayer.isBold) }
  var isItalic by remember(initialLayer.id) { mutableStateOf(initialLayer.isItalic) }
  var alignment by remember(initialLayer.id) { mutableStateOf(initialLayer.alignment) }
  var letterSpacingEm by remember(initialLayer.id) { mutableFloatStateOf(initialLayer.letterSpacingEm) }
  var lineHeightMult by remember(initialLayer.id) { mutableFloatStateOf(initialLayer.lineHeightMultiplier) }
  var widthFraction by remember(initialLayer.id) { mutableFloatStateOf(initialLayer.widthFraction) }
  var rotationDeg by remember(initialLayer.id) { mutableFloatStateOf(initialLayer.rotationDegrees) }
  var isBoxed by remember(initialLayer.id) { mutableStateOf(initialLayer.isBoxed) }
  var boxFillArgb by remember(initialLayer.id) { mutableStateOf(initialLayer.boxFillColorArgb) }
  var boxBorderArgb by remember(initialLayer.id) { mutableStateOf(initialLayer.boxBorderColorArgb) }
  var coverColorArgb by remember(initialLayer.id) { mutableStateOf(initialLayer.coverColorArgb) }

  val textInkSwatches =
    remember(initialLayer.colorArgb) {
      listOf(
        initialLayer.colorArgb,
        Color.Black.toArgb(),
        Color(0xFF111827).toArgb(),
        Color(0xFF334155).toArgb(),
        Color(0xFF1E3A8A).toArgb(),
        Color(0xFFD61F26).toArgb(),
        Color(0xFF15803D).toArgb(),
        Color(0xFF6B21A8).toArgb(),
        Color.White.toArgb(),
      ).distinct()
    }

  val draftLayer =
    initialLayer.copy(
      text = text,
      fontFamily = fontFamily,
      fontSizeSp = fontSizeSp,
      colorArgb = colorArgb,
      isBold = isBold,
      isItalic = isItalic,
      alignment = alignment,
      letterSpacingEm = letterSpacingEm,
      lineHeightMultiplier = lineHeightMult,
      widthFraction = widthFraction,
      rotationDegrees = rotationDeg,
      isBoxed = isBoxed,
      boxFillColorArgb = boxFillArgb,
      boxBorderColorArgb = boxBorderArgb,
      coverColorArgb = coverColorArgb,
    )

  AlertDialog(
    onDismissRequest = {
      onClearSuggestion()
      onDismiss()
    },
    modifier = Modifier.testTag("text_layer_editor_dialog"),
    title = {
      Text(
        text =
          when {
            initialLayer.isReplacementMask -> "Cover & Replace Text Overlay"
            isBoxed -> "Customize Text Box"
            else -> "Add / Edit Text"
          },
        fontWeight = FontWeight.Bold,
      )
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (initialLayer.isReplacementMask) {
          Surface(
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.secondaryContainer,
          ) {
            Text(
              text = "Replaces existing page text cleanly while matching nearby styling.",
              style = MaterialTheme.typography.bodySmall,
              modifier = Modifier.padding(8.dp),
            )
          }
        }

        OutlinedTextField(
          value = text,
          onValueChange = { text = it },
          label = { Text("Text content") },
          minLines = 2,
          maxLines = 5,
          modifier = Modifier.fillMaxWidth().testTag("edit_pdf_text_input"),
        )

        // Live preview chip
        Surface(
          shape = MaterialTheme.shapes.small,
          color = Color(coverColorArgb ?: boxFillArgb ?: Color.White.toArgb()),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = text.ifBlank { "Sample preview text" },
            color = Color(colorArgb),
            fontFamily = resolveComposeFontFamily(fontFamily),
            fontSize = fontSizeSp.coerceIn(11f, 24f).sp,
            fontWeight = if (isBold) FontWeight.Bold else FontWeight.Normal,
            fontStyle = if (isItalic) FontStyle.Italic else FontStyle.Normal,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
          )
        }

        // AI Font Matching Trigger + Scan Beam + Animated Result Card
        PocketTonalActionButton(
          onClick = { onRequestAiFontMatch(draftLayer, sourceSpan) },
          enabled = !isMatchingFont,
          actionState = if (isMatchingFont) AnimatedActionState.LOADING else AnimatedActionState.IDLE,
          idleIcon = Icons.Rounded.AutoAwesome,
          text = "AI Font Match Nearby Text",
          loadingText = "Analyzing nearby typography...",
          modifier = Modifier.fillMaxWidth().testTag("edit_pdf_ai_font_match_button"),
        )

        AiScanSweepBar(
          isActive = isMatchingFont,
          label = "Scanning nearby fonts & weights...",
          modifier = Modifier.fillMaxWidth(),
        )

        AnimatedVisibility(
          visible = aiSuggestion != null,
          enter = PocketMotionSpecs.panelEnter(reducedMotion),
          exit = PocketMotionSpecs.panelExit(reducedMotion),
        ) {
          aiSuggestion?.let { aiSuggestion ->
            Surface(
              shape = MaterialTheme.shapes.small,
              color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
              modifier = Modifier.fillMaxWidth().testTag("ai_font_match_result_card"),
            ) {
              Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    text = "${aiSuggestion.fontFamily.label} • ${aiSuggestion.fontSizeSp.toInt()}sp",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                  )
                  Text(
                    text = if (aiSuggestion.usedCloudAi) "Cloud AI" else "Local Match",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                  )
                }
                Text(aiSuggestion.confidenceNote, style = MaterialTheme.typography.bodySmall)
                PocketActionButton(
                  onClick = {
                    fontFamily = aiSuggestion.fontFamily
                    fontSizeSp = aiSuggestion.fontSizeSp
                    colorArgb = aiSuggestion.colorArgb
                    isBold = aiSuggestion.isBold
                    isItalic = aiSuggestion.isItalic
                    alignment = aiSuggestion.alignment
                    letterSpacingEm = aiSuggestion.letterSpacingEm
                    if (initialLayer.isReplacementMask) {
                      coverColorArgb = aiSuggestion.backgroundColorArgb
                    }
                  },
                  text = "Apply AI Font Match",
                  idleIcon = Icons.Rounded.AutoAwesome,
                  modifier = Modifier.fillMaxWidth().testTag("ai_font_match_apply_button"),
                )
              }
            }
          }
        }

        Text("Font Style", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          items(EditorFontFamily.entries) { ff ->
            FilterChip(
              selected = fontFamily == ff,
              onClick = { fontFamily = ff },
              label = { Text(ff.label) },
            )
          }
        }

        // Bold / Italic / Alignment
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          FilterChip(
            selected = isBold,
            onClick = { isBold = !isBold },
            label = { Icon(Icons.Rounded.FormatBold, contentDescription = "Bold") },
          )
          FilterChip(
            selected = isItalic,
            onClick = { isItalic = !isItalic },
            label = { Icon(Icons.Rounded.FormatItalic, contentDescription = "Italic") },
          )
          Spacer(Modifier.width(4.dp))
          FilterChip(
            selected = alignment == EditorTextAlignment.LEFT,
            onClick = { alignment = EditorTextAlignment.LEFT },
            label = { Icon(Icons.AutoMirrored.Rounded.FormatAlignLeft, contentDescription = "Left") },
          )
          FilterChip(
            selected = alignment == EditorTextAlignment.CENTER,
            onClick = { alignment = EditorTextAlignment.CENTER },
            label = { Icon(Icons.Rounded.FormatAlignCenter, contentDescription = "Center") },
          )
          FilterChip(
            selected = alignment == EditorTextAlignment.RIGHT,
            onClick = { alignment = EditorTextAlignment.RIGHT },
            label = { Icon(Icons.AutoMirrored.Rounded.FormatAlignRight, contentDescription = "Right") },
          )
        }

        Text("Text Color", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
          items(textInkSwatches) { swatch ->
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier.size(48.dp).clip(CircleShape).clickable { colorArgb = swatch },
            ) {
              Box(
                modifier =
                  Modifier.size(28.dp)
                    .clip(CircleShape)
                    .background(Color(swatch))
                    .border(
                      width = if (colorArgb == swatch) 3.dp else 1.2.dp,
                      color = if (colorArgb == swatch) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                      shape = CircleShape,
                    )
              )
            }
          }
        }

        Text("Size: ${"%.1f".format(fontSizeSp)} pt", style = MaterialTheme.typography.bodySmall)
        Slider(value = fontSizeSp.coerceIn(6f, 72f), onValueChange = { fontSizeSp = it }, valueRange = 6f..72f)

        Text("Width: ${(widthFraction * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
        Slider(value = widthFraction, onValueChange = { widthFraction = it }, valueRange = 0.16f..0.92f)

        Text("Letter Spacing: ${"%.2f".format(letterSpacingEm)} em", style = MaterialTheme.typography.bodySmall)
        Slider(value = letterSpacingEm, onValueChange = { letterSpacingEm = it }, valueRange = -0.04f..0.16f)

        Text("Line Height: ${"%.2f".format(lineHeightMult)}x", style = MaterialTheme.typography.bodySmall)
        Slider(value = lineHeightMult, onValueChange = { lineHeightMult = it }, valueRange = 0.9f..2.0f)

        Text("Rotation: ${rotationDeg.toInt()}°", style = MaterialTheme.typography.bodySmall)
        Slider(value = rotationDeg, onValueChange = { rotationDeg = it }, valueRange = -45f..45f)

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text("Text Box Frame & Fill", style = MaterialTheme.typography.bodyMedium)
          Switch(
            checked = isBoxed,
            onCheckedChange = {
              isBoxed = it
              if (it && boxFillArgb == null) boxFillArgb = Color(0xFFFFFBEB).toArgb()
              if (it && boxBorderArgb == null) boxBorderArgb = Color(0xFF1D4ED8).toArgb()
            },
          )
        }
      }
    },
    confirmButton = {
      PocketActionButton(
        enabled = text.isNotBlank(),
        onClick = {
          onClearSuggestion()
          onConfirm(draftLayer)
        },
        text = "Apply",
        modifier = Modifier.testTag("edit_pdf_text_confirm_button"),
      )
    },
    dismissButton = {
      TextButton(
        onClick = {
          onClearSuggestion()
          onDismiss()
        }
      ) {
        Text("Cancel")
      }
    },
  )
}

@Composable
fun PdfSpanTextEditorDialog(
  initialEdit: PdfTextEditOp,
  sourceSpan: PdfTextSpanElement?,
  canRevert: Boolean,
  isMatchingFont: Boolean,
  aiSuggestion: AiFontMatchSuggestion?,
  onRequestAiFontMatch: (PdfTextEditOp, PdfTextSpanElement?) -> Unit,
  onClearSuggestion: () -> Unit,
  onApply: (PdfTextEditOp) -> Unit,
  onDeleteText: (PdfTextEditOp) -> Unit,
  onRevert: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  val reducedMotion = rememberPrefersReducedMotion()
  var text by remember(initialEdit.id) { mutableStateOf(initialEdit.newText) }
  var fontFamily by remember(initialEdit.id) { mutableStateOf(initialEdit.fontFamily) }
  var fontSizeSp by remember(initialEdit.id) { mutableFloatStateOf(initialEdit.fontSizeSp.coerceIn(6f, 72f)) }
  var colorArgb by remember(initialEdit.id) { mutableIntStateOf(initialEdit.colorArgb) }
  var isBold by remember(initialEdit.id) { mutableStateOf(initialEdit.isBold) }
  var isItalic by remember(initialEdit.id) { mutableStateOf(initialEdit.isItalic) }
  var overrideFontFamily by remember(initialEdit.id) { mutableStateOf(initialEdit.overrideFontFamily) }

  val textInkSwatches =
    remember(initialEdit.origColorArgb) {
      listOf(
        initialEdit.origColorArgb,
        Color.Black.toArgb(),
        Color(0xFF111827).toArgb(),
        Color(0xFF334155).toArgb(),
        Color(0xFF1E3A8A).toArgb(),
        Color(0xFFD61F26).toArgb(),
        Color(0xFF15803D).toArgb(),
        Color(0xFF6B21A8).toArgb(),
        Color.White.toArgb(),
      ).distinct()
    }

  val draftOp =
    initialEdit.copy(
      action = PdfTextEditAction.REPLACE,
      newText = text,
      fontFamily = fontFamily,
      fontSizeSp = fontSizeSp,
      colorArgb = colorArgb,
      isBold = isBold,
      isItalic = isItalic,
      overrideFontFamily = overrideFontFamily,
    )

  AlertDialog(
    onDismissRequest = {
      onClearSuggestion()
      onDismiss()
    },
    modifier = Modifier.testTag("pdf_span_text_editor_dialog"),
    title = { Text("Edit Existing PDF Text", fontWeight = FontWeight.Bold) },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().heightIn(max = 470.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Surface(
          shape = MaterialTheme.shapes.small,
          color =
            if (initialEdit.useOverlayFallback) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
            else MaterialTheme.colorScheme.secondaryContainer,
        ) {
          Text(
            text =
              if (initialEdit.useOverlayFallback) {
                sourceSpan?.warningReason
                  ?: "Complex text layout detected. Edits match nearby font styling while preserving surrounding page content."
              } else {
                val detectedFont = sourceSpan?.fontName?.substringAfter('+')?.ifBlank { fontFamily.label } ?: fontFamily.label
                "Matched \"$detectedFont\" (${"%.1f".format(initialEdit.origFontSizePt)}pt) and page ink color."
              },
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(8.dp),
          )
        }

        OutlinedTextField(
          value = text,
          onValueChange = { text = it },
          label = { Text("PDF text content") },
          minLines = 1,
          maxLines = 5,
          modifier = Modifier.fillMaxWidth().testTag("edit_pdf_text_input"),
        )

        // Clean preview with exact document ink and background — zero highlight
        Surface(
          shape = MaterialTheme.shapes.small,
          color = Color(initialEdit.fallbackCoverColorArgb),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = text.ifBlank { "Text will be deleted if left empty" },
            color = Color(colorArgb),
            fontFamily = resolveComposeFontFamily(fontFamily),
            fontSize = fontSizeSp.coerceIn(10f, 24f).sp,
            fontWeight = if (isBold) FontWeight.Bold else FontWeight.Normal,
            fontStyle = if (isItalic) FontStyle.Italic else FontStyle.Normal,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
          )
        }

        PocketTonalActionButton(
          onClick = { onRequestAiFontMatch(draftOp, sourceSpan) },
          enabled = !isMatchingFont,
          actionState = if (isMatchingFont) AnimatedActionState.LOADING else AnimatedActionState.IDLE,
          idleIcon = Icons.Rounded.AutoAwesome,
          text = "AI Font Match Nearby Text",
          loadingText = "Matching typography...",
          modifier = Modifier.fillMaxWidth().testTag("edit_pdf_ai_font_match_button"),
        )

        AiScanSweepBar(
          isActive = isMatchingFont,
          label = "Scanning document fonts & colors...",
          modifier = Modifier.fillMaxWidth(),
        )

        AnimatedVisibility(
          visible = aiSuggestion != null,
          enter = PocketMotionSpecs.panelEnter(reducedMotion),
          exit = PocketMotionSpecs.panelExit(reducedMotion),
        ) {
          aiSuggestion?.let { suggestion ->
            Surface(
              shape = MaterialTheme.shapes.small,
              color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
              modifier = Modifier.fillMaxWidth().testTag("ai_font_match_result_card"),
            ) {
              Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                  text = "${suggestion.fontFamily.label} • ${"%.1f".format(suggestion.fontSizeSp)}pt",
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = FontWeight.Bold,
                )
                Text(suggestion.confidenceNote, style = MaterialTheme.typography.bodySmall)
                PocketActionButton(
                  onClick = {
                    fontFamily = suggestion.fontFamily
                    fontSizeSp = suggestion.fontSizeSp.coerceIn(6f, 72f)
                    colorArgb = suggestion.colorArgb
                    isBold = suggestion.isBold
                    isItalic = suggestion.isItalic
                    overrideFontFamily = false
                  },
                  text = "Apply Match",
                  idleIcon = Icons.Rounded.AutoAwesome,
                  modifier = Modifier.fillMaxWidth().testTag("ai_font_match_apply_button"),
                )
              }
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text("Font Family", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
          if (!overrideFontFamily && !initialEdit.useOverlayFallback) {
            Text(
              "Keeping Original Font",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary,
              fontWeight = FontWeight.SemiBold,
            )
          }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          if (!initialEdit.useOverlayFallback) {
            item {
              FilterChip(
                selected = !overrideFontFamily,
                onClick = {
                  overrideFontFamily = false
                  fontFamily = initialEdit.fontFamily
                  isBold = initialEdit.isBold
                  isItalic = initialEdit.isItalic
                },
                label = { Text("Document Font") },
              )
            }
          }
          items(EditorFontFamily.entries) { ff ->
            FilterChip(
              selected = overrideFontFamily && fontFamily == ff,
              onClick = {
                fontFamily = ff
                overrideFontFamily = true
              },
              label = { Text(ff.label) },
            )
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          FilterChip(
            selected = isBold,
            onClick = {
              isBold = !isBold
              overrideFontFamily = true
            },
            label = { Icon(Icons.Rounded.FormatBold, contentDescription = "Bold") },
          )
          FilterChip(
            selected = isItalic,
            onClick = {
              isItalic = !isItalic
              overrideFontFamily = true
            },
            label = { Icon(Icons.Rounded.FormatItalic, contentDescription = "Italic") },
          )
          Spacer(Modifier.weight(1f))
          PocketBounceIconButton(
            onClick = { fontSizeSp = (fontSizeSp - 0.5f).coerceAtLeast(6f) },
            modifier = Modifier.size(48.dp),
          ) {
            Icon(Icons.Rounded.Remove, contentDescription = "Decrease font size")
          }
          Text("${"%.1f".format(fontSizeSp)} pt", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
          PocketBounceIconButton(
            onClick = { fontSizeSp = (fontSizeSp + 0.5f).coerceAtMost(72f) },
            modifier = Modifier.size(48.dp),
          ) {
            Icon(Icons.Rounded.Add, contentDescription = "Increase font size")
          }
        }

        Slider(
          value = fontSizeSp,
          onValueChange = { fontSizeSp = it },
          valueRange = 6f..72f,
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text("Text Color", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
          if (colorArgb == initialEdit.origColorArgb) {
            Text(
              "Matched Ink",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary,
              fontWeight = FontWeight.SemiBold,
            )
          }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
          items(textInkSwatches) { swatch ->
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier.size(48.dp).clip(CircleShape).clickable { colorArgb = swatch },
            ) {
              Box(
                modifier =
                  Modifier.size(28.dp)
                    .clip(CircleShape)
                    .background(Color(swatch))
                    .border(
                      width = if (colorArgb == swatch) 3.dp else 1.2.dp,
                      color = if (colorArgb == swatch) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                      shape = CircleShape,
                    )
              )
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedButton(
            onClick = {
              onClearSuggestion()
              onDeleteText(draftOp.copy(action = PdfTextEditAction.DELETE, newText = ""))
            },
            modifier = Modifier.weight(1f).testTag("edit_pdf_delete_span_button"),
          ) {
            Icon(Icons.Rounded.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Delete Text", color = MaterialTheme.colorScheme.error, maxLines = 1)
          }
          if (canRevert) {
            OutlinedButton(
              onClick = {
                onClearSuggestion()
                onRevert(initialEdit.id)
              },
              modifier = Modifier.weight(1f).testTag("edit_pdf_revert_span_button"),
            ) {
              Text("Revert", maxLines = 1)
            }
          }
        }
      }
    },
    confirmButton = {
      PocketActionButton(
        onClick = {
          onClearSuggestion()
          if (text.isBlank()) {
            onDeleteText(draftOp.copy(action = PdfTextEditAction.DELETE, newText = ""))
          } else {
            onApply(draftOp)
          }
        },
        text = "Apply",
        modifier = Modifier.testTag("edit_pdf_text_confirm_button"),
      )
    },
    dismissButton = {
      TextButton(
        onClick = {
          onClearSuggestion()
          onDismiss()
        }
      ) {
        Text("Cancel")
      }
    },
  )
}

@Composable
fun IntegratedAiSignatureDialog(
  pageBitmap: Bitmap?,
  isAnalyzing: Boolean,
  analysis: DocumentSignatureAnalysis?,
  isOnline: Boolean,
  onAnalyzePage: () -> Unit,
  onInsertSignature: (
    signatureBitmap: Bitmap,
    inkColorArgb: Int,
    autoContrast: Boolean,
    normX: Float,
    normY: Float,
    widthFraction: Float,
    rotationDegrees: Float,
    opacity: Float,
  ) -> Unit,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val reducedMotion = rememberPrefersReducedMotion()

  var activeTab by remember { mutableIntStateOf(0) }
  val drawnStrokes = remember { mutableStateListOf<List<Offset>>() }
  val currentStroke = remember { mutableStateListOf<Offset>() }
  var drawW by remember { mutableFloatStateOf(1f) }
  var drawH by remember { mutableFloatStateOf(1f) }

  var uploadedBitmap by remember { mutableStateOf<Bitmap?>(null) }
  var cleanBg by remember { mutableStateOf(true) }
  var lastUploadedUri by remember { mutableStateOf<Uri?>(null) }

  var typedName by remember { mutableStateOf("") }
  var typedStyle by remember { mutableStateOf(TypedSignatureStyle.CLASSIC_SERIF) }

  var savedVaultFiles by remember { mutableStateOf(AiSignatureEngine.listSavedSignatures(context)) }
  var selectedVaultBitmap by remember { mutableStateOf<Bitmap?>(null) }

  var inkColorArgb by remember { mutableIntStateOf(android.graphics.Color.parseColor("#0F172A")) }
  var autoContrast by remember { mutableStateOf(true) }
  var widthFraction by remember { mutableFloatStateOf(0.28f) }
  var rotationDeg by remember { mutableFloatStateOf(0f) }
  var opacity by remember { mutableFloatStateOf(1f) }
  var targetNormX by remember { mutableFloatStateOf(0.72f) }
  var targetNormY by remember { mutableFloatStateOf(0.84f) }

  val uploadPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) {
        lastUploadedUri = uri
        scope.launch {
          uploadedBitmap = AiSignatureEngine.loadAndCleanUploadedSignature(context, uri, cleanBg)
        }
      }
    }

  LaunchedEffect(analysis) {
    analysis?.suggestions?.firstOrNull()?.let { first ->
      targetNormX = first.normCenterX
      targetNormY = first.normCenterY
      widthFraction = first.widthFraction
      rotationDeg = first.rotationDegrees
    }
    analysis?.recommendedInkHex?.let { hex ->
      runCatching { android.graphics.Color.parseColor(hex) }.getOrNull()?.let { inkColorArgb = it }
    }
  }

  fun resolveCurrentSignatureBitmap(): Bitmap? =
    when (activeTab) {
      0 -> {
        if (drawnStrokes.isEmpty()) null
        else {
          val bmpW = 720
          val bmpH = 260
          Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888).apply {
            val c = android.graphics.Canvas(this)
            val p =
              Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.BLACK
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                strokeWidth = 7.5f
              }
            val sx = bmpW / drawW.coerceAtLeast(1f)
            val sy = bmpH / drawH.coerceAtLeast(1f)
            drawnStrokes.forEach { pts ->
              if (pts.size < 2) return@forEach
              val path = AndroidPath()
              path.moveTo(pts.first().x * sx, pts.first().y * sy)
              for (i in 1 until pts.size) path.lineTo(pts[i].x * sx, pts[i].y * sy)
              c.drawPath(path, p)
            }
          }
        }
      }
      1 -> uploadedBitmap
      2 -> if (typedName.isBlank()) null else AiSignatureEngine.renderTypedSignatureBitmap(typedName, typedStyle, inkColorArgb)
      else -> selectedVaultBitmap
    }

  val activeSignature = resolveCurrentSignatureBitmap()

  AlertDialog(
    onDismissRequest = onDismiss,
    modifier = Modifier.testTag("integrated_ai_signature_dialog"),
    title = { Text("AI Smart Signature", fontWeight = FontWeight.Bold) },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().heightIn(max = 470.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        TabRow(selectedTabIndex = activeTab) {
          listOf("Draw", "Upload", "Type", "Vault").forEachIndexed { idx, label ->
            Tab(selected = activeTab == idx, onClick = { activeTab = idx }, text = { Text(label, maxLines = 1) })
          }
        }

        AnimatedContent(
          targetState = activeTab,
          transitionSpec = { PocketMotionSpecs.contentSwapTransform(reducedMotion) },
          label = "integrated_sig_tab",
        ) { selectedTab ->
        when (selectedTab) {
          0 -> {
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = Color.White,
              border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
              modifier = Modifier.fillMaxWidth().height(150.dp),
            ) {
              Canvas(
                modifier =
                  Modifier.fillMaxSize()
                    .onSizeChanged { sz ->
                      drawW = sz.width.toFloat().coerceAtLeast(1f)
                      drawH = sz.height.toFloat().coerceAtLeast(1f)
                    }
                    .pointerInput(Unit) {
                      detectDragGestures(
                        onDragStart = { s ->
                          currentStroke.clear()
                          currentStroke.add(s)
                        },
                        onDrag = { ch, _ ->
                          ch.consume()
                          currentStroke.add(ch.position)
                        },
                        onDragEnd = {
                          if (currentStroke.size >= 2) drawnStrokes.add(currentStroke.toList())
                          currentStroke.clear()
                        },
                        onDragCancel = { currentStroke.clear() },
                      )
                    }
              ) {
                val baseY = size.height * 0.78f
                drawLine(
                  color = Color(0xFF94A3B8),
                  start = Offset(20.dp.toPx(), baseY),
                  end = Offset(size.width - 20.dp.toPx(), baseY),
                  strokeWidth = 1.4.dp.toPx(),
                  pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
                )
                fun drawPts(pts: List<Offset>) {
                  if (pts.size < 2) return
                  val p =
                    Path().apply {
                      moveTo(pts.first().x, pts.first().y)
                      for (i in 1 until pts.size) lineTo(pts[i].x, pts[i].y)
                    }
                  drawPath(p, Color(inkColorArgb), style = Stroke(3.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
                drawnStrokes.forEach { drawPts(it) }
                drawPts(currentStroke)
              }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              TextButton(onClick = { drawnStrokes.clear() }) { Text("Clear Pad") }
              if (activeSignature != null) {
                TextButton(
                  onClick = {
                    AiSignatureEngine.saveSignatureToVault(context, activeSignature)
                    savedVaultFiles = AiSignatureEngine.listSavedSignatures(context)
                  }
                ) {
                  Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(4.dp))
                  Text("Save to Vault")
                }
              }
            }
          }

          1 -> {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PocketOutlinedActionButton(
              onClick = {
                uploadPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
              },
              text = if (uploadedBitmap == null) "Pick Signature Image" else "Change Image",
              modifier = Modifier.fillMaxWidth(),
            )
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text("Remove Paper Background", style = MaterialTheme.typography.bodySmall)
              Switch(
                checked = cleanBg,
                onCheckedChange = { checked ->
                  cleanBg = checked
                  lastUploadedUri?.let { uri ->
                    scope.launch {
                      uploadedBitmap = AiSignatureEngine.loadAndCleanUploadedSignature(context, uri, checked)
                    }
                  }
                },
              )
            }
            uploadedBitmap?.let { bmp ->
              Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "Cleaned signature",
                modifier = Modifier.fillMaxWidth().height(90.dp).background(Color(0xFFF8FAFC)),
                contentScale = ContentScale.Fit,
              )
            }
            }
          }

          2 -> {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedTextField(
                value = typedName,
                onValueChange = { typedName = it },
                label = { Text("Your Signature Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
              )
              LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(TypedSignatureStyle.entries) { st ->
                  FilterChip(
                    selected = typedStyle == st,
                    onClick = { typedStyle = st },
                    label = { Text(st.label) },
                  )
                }
              }
            }
          }

          else -> {
            if (savedVaultFiles.isEmpty()) {
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  modifier = Modifier.padding(14.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Icon(Icons.Rounded.Draw, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                  Text(
                    "No saved signatures yet. Draw or upload and tap Save to Vault.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            } else {
              LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(savedVaultFiles) { file ->
                  val bmp = remember(file.absolutePath) { BitmapFactory.decodeFile(file.absolutePath) }
                  if (bmp != null) {
                    Surface(
                      shape = RoundedCornerShape(8.dp),
                      color = Color.White,
                      border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
                      modifier =
                        Modifier.size(width = 110.dp, height = 64.dp).clickable { selectedVaultBitmap = bmp },
                    ) {
                      Image(bitmap = bmp.asImageBitmap(), contentDescription = "Saved signature", contentScale = ContentScale.Fit)
                    }
                  }
                }
              }
            }
          }
        }
        }

        PocketTonalActionButton(
          onClick = onAnalyzePage,
          enabled = isOnline && pageBitmap != null && !isAnalyzing,
          actionState = if (isAnalyzing) AnimatedActionState.LOADING else AnimatedActionState.IDLE,
          idleIcon = Icons.Rounded.AutoAwesome,
          text = if (isOnline) "AI Suggest Placement & Ink" else "AI Suggestions (Requires Online)",
          loadingText = "Analyzing layout & ink...",
          modifier = Modifier.fillMaxWidth().testTag("edit_pdf_ai_analyze_sig_button"),
        )

        AiScanSweepBar(
          isActive = isAnalyzing,
          label = "Analyzing document layout & ink...",
          modifier = Modifier.fillMaxWidth(),
        )

        AnimatedVisibility(
          visible = analysis != null,
          enter = PocketMotionSpecs.panelEnter(reducedMotion),
          exit = PocketMotionSpecs.panelExit(reducedMotion),
        ) {
          analysis?.let { info ->
            Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.secondaryContainer) {
              Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("${info.typographyStyle} • Ink: ${info.recommendedInkName}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Text(info.summary, style = MaterialTheme.typography.bodySmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  items(info.suggestions) { s ->
                    FilterChip(
                      selected = targetNormX == s.normCenterX && targetNormY == s.normCenterY,
                      onClick = {
                        targetNormX = s.normCenterX
                        targetNormY = s.normCenterY
                        widthFraction = s.widthFraction
                      },
                      label = { Text(s.label) },
                    )
                  }
                }
              }
            }
          }
        }

        // Ink Colors & Auto-Contrast
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState())) {
            listOf(
              Color(0xFF0F172A).toArgb(),
              Color(0xFF1E3A8A).toArgb(),
              Color(0xFFD61F26).toArgb(),
              Color.White.toArgb(),
            ).forEach { col ->
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(48.dp).clip(CircleShape).clickable { inkColorArgb = col },
              ) {
                Box(
                  modifier =
                    Modifier.size(26.dp)
                      .clip(CircleShape)
                      .background(Color(col))
                      .border(
                        width = if (inkColorArgb == col) 3.dp else 1.2.dp,
                        color = if (inkColorArgb == col) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                        shape = CircleShape,
                      )
                )
              }
            }
          }
          Spacer(Modifier.width(4.dp))
          Text("Auto-Contrast", style = MaterialTheme.typography.bodySmall)
          Spacer(Modifier.width(4.dp))
          Switch(checked = autoContrast, onCheckedChange = { autoContrast = it })
        }

        Text("Size: ${(widthFraction * 100).toInt()}% • Opacity: ${(opacity * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
        Slider(value = widthFraction, onValueChange = { widthFraction = it }, valueRange = 0.14f..0.60f)
        Slider(value = opacity, onValueChange = { opacity = it }, valueRange = 0.25f..1.0f)
      }
    },
    confirmButton = {
      PocketActionButton(
        enabled = activeSignature != null,
        onClick = {
          val bmp = activeSignature ?: return@PocketActionButton
          onInsertSignature(
            bmp,
            inkColorArgb,
            autoContrast,
            targetNormX,
            targetNormY,
            widthFraction,
            rotationDeg,
            opacity,
          )
        },
        text = "Insert Signature",
        modifier = Modifier.testTag("integrated_sig_insert_button"),
      )
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

@Composable
fun FontPickerAndImportDialog(
  detectedFontName: String?,
  matchQuality: FontMatchQuality?,
  activeFamily: EditorFontFamily,
  activeImportedFontId: String?,
  importedFonts: List<ImportedCustomFont>,
  onSelectBuiltInFamily: (EditorFontFamily) -> Unit,
  onSelectImportedFont: (ImportedCustomFont) -> Unit,
  onDeleteImportedFont: (String) -> Unit,
  onLaunchImportFont: () -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    modifier = Modifier.testTag("font_picker_dialog"),
    title = { Text("Document Font & Library", fontWeight = FontWeight.Bold) },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (!detectedFontName.isNullOrBlank() && matchQuality != null) {
          val containerColor =
            when (matchQuality) {
              FontMatchQuality.EXACT_MATCH,
              FontMatchQuality.IMPORTED_FONT -> MaterialTheme.colorScheme.secondaryContainer
              FontMatchQuality.CLOSE_SUBSTITUTE,
              FontMatchQuality.FALLBACK -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.72f)
            }
          Surface(shape = MaterialTheme.shapes.small, color = containerColor) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Text(
                text = "PDF Font: $detectedFontName • ${matchQuality.label}",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
              )
              Text(
                text =
                  when (matchQuality) {
                    FontMatchQuality.EXACT_MATCH ->
                      "Exact built-in metric match selected automatically."
                    FontMatchQuality.IMPORTED_FONT ->
                      "Matched to an imported font installed in your app vault."
                    FontMatchQuality.CLOSE_SUBSTITUTE ->
                      "Original font is not bundled locally. Selected ${activeFamily.label} as Closest Substitute (never mislabeled as exact). You can import a licensed .ttf/.otf font below."
                    FontMatchQuality.FALLBACK ->
                      "Embedded font metadata unavailable. Using closest style fallback."
                  },
                style = MaterialTheme.typography.bodySmall,
              )
            }
          }
        }

        Text("Built-in App & Standard Fonts", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          items(EditorFontFamily.entries) { ff ->
            FilterChip(
              selected = activeImportedFontId == null && activeFamily == ff,
              onClick = { onSelectBuiltInFamily(ff) },
              label = { Text(ff.label) },
              modifier = Modifier.testTag("font_family_option_${ff.name}"),
            )
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Imported Custom Fonts (${importedFonts.size})",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
          )
          PocketTonalActionButton(
            onClick = onLaunchImportFont,
            text = "Import .TTF/.OTF",
            idleIcon = Icons.Rounded.UploadFile,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            modifier = Modifier.testTag("font_import_button"),
          )
        }

        if (importedFonts.isEmpty()) {
          Text(
            text = "No custom fonts imported yet. Import a licensed .ttf or .otf file from your device when a document uses custom typography.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        } else {
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            importedFonts.forEach { font ->
              val selected = activeImportedFontId == font.id
              Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                onClick = { onSelectImportedFont(font) },
                modifier = Modifier.fillMaxWidth().testTag("font_imported_${font.id}"),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(font.displayName, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Text(
                      font.licenseNote,
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                  PocketBounceIconButton(
                    onClick = { onDeleteImportedFont(font.id) },
                    modifier = Modifier.size(48.dp).testTag("font_delete_${font.id}"),
                  ) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Delete imported font", tint = MaterialTheme.colorScheme.error)
                  }
                }
              }
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) { Text("Close") }
    },
  )
}
