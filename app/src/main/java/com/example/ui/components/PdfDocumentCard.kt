package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.data.ManagedPdfEntity
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.PocketBounceIconButton
import com.example.ui.theme.PocketMotionSpecs
import com.example.ui.theme.PocketNumericTextStyle
import com.example.ui.theme.SketchCard
import com.example.perf.PocketDateFormatters
import com.example.ui.theme.rememberAnimatedSelectionColor
import com.example.ui.theme.rememberPrefersReducedMotion
import java.io.File
import java.util.Locale

enum class PdfSortOrder {
  NEWEST,
  OLDEST,
  NAME_ASC,
  SIZE_DESC,
}

fun sortPdfList(pdfs: List<ManagedPdfEntity>, sortOrder: PdfSortOrder): List<ManagedPdfEntity> =
  when (sortOrder) {
    PdfSortOrder.NEWEST -> pdfs.sortedByDescending { it.modifiedAtMs }
    PdfSortOrder.OLDEST -> pdfs.sortedBy { it.modifiedAtMs }
    PdfSortOrder.NAME_ASC -> pdfs.sortedBy { it.displayName.lowercase() }
    PdfSortOrder.SIZE_DESC -> pdfs.sortedByDescending { it.fileSizeBytes }
  }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PdfDocumentRowCard(
  pdf: ManagedPdfEntity,
  isSelectionMode: Boolean,
  isSelected: Boolean,
  renderThumbnail: suspend (ManagedPdfEntity) -> Bitmap?,
  checkEncrypted: suspend (ManagedPdfEntity) -> Boolean,
  onClick: () -> Unit,
  onRunToolForPdf: (PdfToolAction, ManagedPdfEntity) -> Unit,
  onRename: (ManagedPdfEntity) -> Unit,
  onExport: (ManagedPdfEntity) -> Unit,
  onDelete: (ManagedPdfEntity) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val strings = LocalAppStrings.current
  var menuExpanded by remember { mutableStateOf(false) }

  val isLocked by
    produceState(initialValue = false, pdf.id, pdf.modifiedAtMs) {
      value = checkEncrypted(pdf)
    }

  val formattedDate =
    remember(pdf.modifiedAtMs) {
      PocketDateFormatters.formatShortCardDate(pdf.modifiedAtMs)
    }
  val sizeLabel =
    remember(pdf.fileSizeBytes) {
      val kb = (pdf.fileSizeBytes / 1024L).coerceAtLeast(1L)
      if (kb >= 1024L) String.format(Locale.US, "%.1f MB", kb / 1024f) else "$kb KB"
    }

  val reducedMotion = rememberPrefersReducedMotion()
  val animatedContainerColor =
    rememberAnimatedSelectionColor(
      isSelected = isSelected,
      selectedColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
      normalColor = MaterialTheme.colorScheme.surface,
    )

  SketchCard(
    seed = pdf.id.toInt(),
    modifier = modifier.fillMaxWidth().testTag("pdf_card_${pdf.id}"),
    containerColor = animatedContainerColor,
    onClick = onClick,
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 11.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      PdfPageThumbnail(
        pdf = pdf,
        renderThumbnail = renderThumbnail,
        isLocked = isLocked,
      )

      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          text = pdf.displayName.removeSuffix(".pdf"),
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        FlowRow(
          verticalArrangement = Arrangement.spacedBy(4.dp),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          PocketStatusPill(
            text = "${pdf.pageCount} pg",
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.align(Alignment.CenterVertically),
          )
          if (isLocked) {
            PocketStatusPill(
              text = "Locked",
              icon = Icons.Rounded.Lock,
              containerColor = MaterialTheme.colorScheme.secondaryContainer,
              contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
              modifier = Modifier.align(Alignment.CenterVertically),
            )
          }
          Text(
            text = "$sizeLabel • $formattedDate",
            style = PocketNumericTextStyle.copy(
              fontSize = MaterialTheme.typography.labelSmall.fontSize,
              fontWeight = FontWeight.Medium,
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.CenterVertically),
          )
        }
      }

      AnimatedContent(
        targetState = isSelectionMode,
        transitionSpec = { PocketMotionSpecs.iconMorphTransform(reducedMotion) },
        label = "pdf_card_trailing_action",
      ) { selectionActive ->
        if (selectionActive) {
          Checkbox(
            checked = isSelected,
            onCheckedChange = { onClick() },
            modifier = Modifier.testTag("pdf_select_checkbox_${pdf.id}"),
          )
        } else {
          Box {
            PocketBounceIconButton(
              onClick = { menuExpanded = true },
              modifier = Modifier.size(48.dp).testTag("pdf_menu_${pdf.id}"),
            ) {
              Icon(
                Icons.Rounded.MoreVert,
                contentDescription = "More actions for ${pdf.displayName}",
              )
            }
            DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
              DropdownMenuItem(
                text = { Text("View PDF") },
                leadingIcon = { Icon(Icons.Rounded.FileOpen, contentDescription = null) },
                onClick = {
                  menuExpanded = false
                  onClick()
                },
              )
              DropdownMenuItem(
                text = { Text(strings.editPdf) },
                leadingIcon = { Icon(Icons.Rounded.EditNote, contentDescription = null) },
                onClick = {
                  menuExpanded = false
                  onRunToolForPdf(PdfToolAction.EDIT_PDF, pdf)
                },
              )
              HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
              DropdownMenuItem(
                text = { Text(strings.compress) },
                leadingIcon = { Icon(Icons.Rounded.Compress, contentDescription = null) },
                onClick = {
                  menuExpanded = false
                  onRunToolForPdf(PdfToolAction.COMPRESS, pdf)
                },
              )
              DropdownMenuItem(
                text = { Text(if (isLocked) strings.unlockPdf else strings.lockPdf) },
                leadingIcon = {
                  Icon(
                    if (isLocked) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                    contentDescription = null,
                  )
                },
                onClick = {
                  menuExpanded = false
                  onRunToolForPdf(
                    if (isLocked) PdfToolAction.UNLOCK_PDF else PdfToolAction.LOCK_PDF,
                    pdf,
                  )
                },
              )
              DropdownMenuItem(
                text = { Text(strings.printPdf) },
                leadingIcon = { Icon(Icons.Rounded.Print, contentDescription = null) },
                onClick = {
                  menuExpanded = false
                  onRunToolForPdf(PdfToolAction.PRINT_PDF, pdf)
                },
              )
              HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
              DropdownMenuItem(
                text = { Text(strings.rename) },
                leadingIcon = { Icon(Icons.Rounded.DriveFileRenameOutline, contentDescription = null) },
                onClick = {
                  menuExpanded = false
                  onRename(pdf)
                },
              )
              DropdownMenuItem(
                text = { Text(strings.exportCopy) },
                leadingIcon = { Icon(Icons.Rounded.SaveAlt, contentDescription = null) },
                onClick = {
                  menuExpanded = false
                  onExport(pdf)
                },
              )
              DropdownMenuItem(
                text = { Text(strings.share) },
                leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null) },
                onClick = {
                  menuExpanded = false
                  sharePdfFile(context, pdf)
                },
              )
              HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
              DropdownMenuItem(
                text = {
                  Text(strings.delete, color = MaterialTheme.colorScheme.error)
                },
                leadingIcon = {
                  Icon(
                    Icons.Rounded.DeleteOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                  )
                },
                onClick = {
                  menuExpanded = false
                  onDelete(pdf)
                },
              )
            }
          }
        }
      }
    }
  }
}

fun sharePdfFile(context: Context, pdf: ManagedPdfEntity) {
  val file = File(pdf.filePath)
  if (!file.exists()) return
  val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
  val shareIntent =
    Intent(Intent.ACTION_SEND).apply {
      type = "application/pdf"
      putExtra(Intent.EXTRA_STREAM, uri)
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
  context.startActivity(Intent.createChooser(shareIntent, "Share ${pdf.displayName}"))
}
