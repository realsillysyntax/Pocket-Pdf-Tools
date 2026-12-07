package com.example.ui.screens.document

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.document.ImageDocumentEngine
import com.example.document.ImageDocumentInfo
import java.io.File
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun ImageDocumentPane(
  info: ImageDocumentInfo,
  sourceFile: File,
  onConvertToPdf: () -> Unit,
  onRunOcr: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var bitmap by remember(sourceFile.absolutePath, sourceFile.lastModified()) {
    mutableStateOf<Bitmap?>(null)
  }
  var loadAttempted by remember(sourceFile.absolutePath, sourceFile.lastModified()) {
    mutableStateOf(false)
  }

  LaunchedEffect(sourceFile.absolutePath, sourceFile.lastModified()) {
    bitmap = withContext(Dispatchers.IO) { ImageDocumentEngine.decodeBitmapForViewer(sourceFile) }
    loadAttempted = true
  }

  var zoom by remember { mutableFloatStateOf(1f) }
  var pan by remember { mutableStateOf(Offset.Zero) }

  Column(modifier = modifier.fillMaxSize()) {
    Box(
      modifier =
        Modifier.weight(1f)
          .fillMaxWidth()
          .background(Color(0xFF0F172A))
          .clipToBounds()
          .pointerInput(Unit) {
            detectTransformGestures { _, panChange, zoomChange, _ ->
              val nextZoom = (zoom * zoomChange).coerceIn(1f, 5f)
              zoom = nextZoom
              pan =
                if (nextZoom <= 1.01f) Offset.Zero
                else Offset(
                  x = (pan.x + panChange.x).coerceIn(-1200f, 1200f),
                  y = (pan.y + panChange.y).coerceIn(-1200f, 1200f),
                )
            }
          }
          .pointerInput(Unit) {
            detectTapGestures(
              onDoubleTap = {
                if (zoom > 1.2f) {
                  zoom = 1f
                  pan = Offset.Zero
                } else {
                  zoom = 2.5f
                }
              }
            )
          }
          .testTag("image_viewer_canvas"),
      contentAlignment = Alignment.Center,
    ) {
      val bmp = bitmap
      when {
        !loadAttempted -> CircularProgressIndicator(color = Color.White)
        bmp == null -> {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              Icons.Rounded.BrokenImage,
              contentDescription = "Unable to decode image",
              tint = Color.White.copy(alpha = 0.7f),
              modifier = Modifier.size(48.dp),
            )
            Text("Unable to decode image file.", color = Color.White)
          }
        }
        else -> {
          Image(
            bitmap = bmp.asImageBitmap(),
            contentDescription = info.title,
            contentScale = ContentScale.Fit,
            modifier =
              Modifier.fillMaxSize().graphicsLayer {
                scaleX = zoom
                scaleY = zoom
                translationX = pan.x
                translationY = pan.y
              },
          )
        }
      }
    }

    Surface(
      color = MaterialTheme.colorScheme.surface,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        val kb = (info.fileSizeBytes / 1024L).coerceAtLeast(1L)
        val sizeStr = if (kb >= 1024L) String.format(Locale.US, "%.1f MB", kb / 1024f) else "$kb KB"
        Text(
          text = "${info.format.shortBadge} • ${info.widthPx}×${info.heightPx}px • Exif ${info.rotationDegrees}° • $sizeStr",
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.Medium,
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Button(
            onClick = onConvertToPdf,
            modifier = Modifier.weight(1f).testTag("image_convert_pdf_button"),
          ) {
            Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(" Convert to PDF")
          }
          OutlinedButton(
            onClick = onRunOcr,
            modifier = Modifier.weight(1f).testTag("image_extract_ocr_button"),
          ) {
            Icon(Icons.Rounded.DocumentScanner, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(" Extract Text")
          }
        }
      }
    }
  }
}
