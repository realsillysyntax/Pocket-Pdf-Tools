package com.example.ui.screens.editpdf

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.pdf.EditorPageSpec
import com.example.ui.components.PocketStatusPill
import com.example.ui.theme.PocketActionButton
import com.example.ui.theme.PocketBounceIconButton
import com.example.ui.theme.PocketOutlinedActionButton

@Composable
fun PageOrganizerDialog(
  pages: List<EditorPageSpec>,
  currentPageIndex: Int,
  onSelectPage: (Int) -> Unit,
  onRotatePage: (Int) -> Unit,
  onMovePage: (Int, Int) -> Unit,
  onDuplicatePage: (Int) -> Unit,
  onDeletePage: (Int) -> Unit,
  onInsertBlankPage: () -> Unit,
  onInsertImagePage: () -> Unit,
  onInsertImageAt: ((Int) -> Unit)? = null,
  onReplacePageWithImage: ((Int) -> Unit)? = null,
  onDismiss: () -> Unit,
) {
  var pendingDeleteIndex by remember { mutableStateOf<Int?>(null) }

  pendingDeleteIndex?.let { delIdx ->
    if (delIdx in pages.indices && pages.size > 1) {
      AlertDialog(
        onDismissRequest = { pendingDeleteIndex = null },
        modifier = Modifier.testTag("organizer_delete_confirm_dialog"),
        title = { Text("Delete Page ${delIdx + 1}?", fontWeight = FontWeight.Bold) },
        text = { Text("Remove Page ${delIdx + 1} from this document? You can Undo anytime before saving.") },
        confirmButton = {
          PocketActionButton(
            onClick = {
              pendingDeleteIndex = null
              onDeletePage(delIdx)
            },
            text = "Delete",
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
            modifier = Modifier.testTag("organizer_delete_confirm_button"),
          )
        },
        dismissButton = {
          TextButton(onClick = { pendingDeleteIndex = null }) { Text("Cancel") }
        },
      )
    } else {
      pendingDeleteIndex = null
    }
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    modifier = Modifier.testTag("edit_pdf_page_organizer_dialog"),
    title = { Text("Organize Pages (${pages.size})", fontWeight = FontWeight.Bold) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          PocketOutlinedActionButton(
            onClick = onInsertBlankPage,
            text = "Blank Page",
            idleIcon = Icons.Rounded.NoteAdd,
            modifier = Modifier.weight(1f).testTag("organizer_insert_blank_button"),
          )
          PocketOutlinedActionButton(
            onClick = onInsertImagePage,
            text = "Image Page",
            idleIcon = Icons.Rounded.AddPhotoAlternate,
            modifier = Modifier.weight(1f).testTag("organizer_insert_image_button"),
          )
        }
        if (onInsertImageAt != null) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            TextButton(
              onClick = { onInsertImageAt(0) },
              modifier = Modifier.weight(1f).testTag("organizer_insert_start_button"),
            ) {
              Text("+ Start")
            }
            TextButton(
              onClick = { onInsertImageAt(pages.size) },
              modifier = Modifier.weight(1f).testTag("organizer_insert_end_button"),
            ) {
              Text("+ End")
            }
          }
        }

        LazyColumn(
          modifier = Modifier.fillMaxWidth().heightIn(max = 340.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          itemsIndexed(pages, key = { _, p -> p.id }) { idx, page ->
            val label =
              when {
                page.isBlankPage -> "Blank Page"
                page.isImagePage -> "Image Page"
                else -> "Original Page ${(page.originalPageIndex ?: 0) + 1}"
              }
            Surface(
              shape = RoundedCornerShape(12.dp),
              color =
                if (idx == currentPageIndex) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                else MaterialTheme.colorScheme.surfaceVariant,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
              onClick = {
                onSelectPage(idx)
                onDismiss()
              },
              modifier = Modifier.animateItem().testTag("organizer_page_item_$idx"),
            ) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text("Page ${idx + 1}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                  PocketStatusPill(
                    text = "${page.rotationDeltaDegrees}° • ${page.layers.size + page.textEdits.size} edits",
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                Text(
                  label,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.End,
                ) {
                  PocketBounceIconButton(onClick = { onRotatePage(idx) }, modifier = Modifier.size(44.dp)) {
                    Icon(Icons.Rounded.RotateRight, contentDescription = "Rotate page", modifier = Modifier.size(19.dp))
                  }
                  PocketBounceIconButton(
                    enabled = idx > 0,
                    onClick = { onMovePage(idx, idx - 1) },
                    modifier = Modifier.size(44.dp),
                  ) {
                    Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move up", modifier = Modifier.size(19.dp))
                  }
                  PocketBounceIconButton(
                    enabled = idx < pages.lastIndex,
                    onClick = { onMovePage(idx, idx + 1) },
                    modifier = Modifier.size(44.dp),
                  ) {
                    Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move down", modifier = Modifier.size(19.dp))
                  }
                  if (onInsertImageAt != null) {
                    PocketBounceIconButton(
                      onClick = { onInsertImageAt(idx + 1) },
                      modifier = Modifier.size(44.dp),
                    ) {
                      Icon(
                        Icons.Rounded.AddPhotoAlternate,
                        contentDescription = "Insert image after page",
                        modifier = Modifier.size(19.dp),
                      )
                    }
                  }
                  if (onReplacePageWithImage != null) {
                    PocketBounceIconButton(
                      onClick = { onReplacePageWithImage(idx) },
                      modifier = Modifier.size(44.dp),
                    ) {
                      Text(
                        "Rep",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                      )
                    }
                  }
                  PocketBounceIconButton(onClick = { onDuplicatePage(idx) }, modifier = Modifier.size(44.dp)) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Duplicate page", modifier = Modifier.size(19.dp))
                  }
                  PocketBounceIconButton(
                    enabled = pages.size > 1,
                    onClick = { pendingDeleteIndex = idx },
                    modifier = Modifier.size(44.dp),
                  ) {
                    Icon(
                      Icons.Rounded.Delete,
                      contentDescription = "Delete page",
                      tint =
                        if (pages.size > 1) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                      modifier = Modifier.size(19.dp),
                    )
                  }
                }
              }
            }
          }
        }
      }
    },
    confirmButton = { PocketActionButton(onClick = onDismiss, text = "Done") },
  )
}

@Composable
fun RedactionConfirmationDialog(
  redactionCount: Int,
  onConfirmProceed: () -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    modifier = Modifier.testTag("redaction_confirm_dialog"),
    icon = {
      Icon(Icons.Rounded.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
    },
    title = { Text("Apply Permanent Redactions?", fontWeight = FontWeight.Bold) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          "You have $redactionCount redaction/whiteout area(s). When saved or previewed, pages containing redactions are permanently flattened so underlying PDF text and vectors inside redacted regions are destroyed and cannot be recovered.",
          style = MaterialTheme.typography.bodyMedium,
        )
        Text(
          "Saving as a new copy is recommended to keep your original file intact.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    },
    confirmButton = {
      PocketActionButton(
        onClick = onConfirmProceed,
        text = "Apply & Continue",
        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
        modifier = Modifier.testTag("redaction_confirm_proceed_button"),
      )
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

@Composable
fun FinalPreviewAndSaveDialog(
  defaultFileName: String,
  totalPages: Int,
  totalEdits: Int,
  hasRedactions: Boolean,
  canOverwriteOriginal: Boolean,
  previewBitmaps: List<Bitmap>,
  onSaveCopyToLibrary: (String) -> Unit,
  onSaveAsSaf: (String) -> Unit,
  onOverwriteOriginal: () -> Unit,
  onDismiss: () -> Unit,
) {
  var saveName by remember(defaultFileName) {
    mutableStateOf("${defaultFileName.removeSuffix(".pdf")}_edited")
  }
  var confirmOverwrite by remember { mutableStateOf(false) }

  if (confirmOverwrite) {
    AlertDialog(
      onDismissRequest = { confirmOverwrite = false },
      modifier = Modifier.testTag("confirm_overwrite_original_dialog"),
      title = { Text("Overwrite Original PDF?", fontWeight = FontWeight.Bold) },
      text = {
        Text(
          "This will replace \"$defaultFileName\" in your library with your edited pages" +
            if (hasRedactions) " and permanently flatten redacted pages." else "."
        )
      },
      confirmButton = {
        PocketActionButton(
          onClick = {
            confirmOverwrite = false
            onOverwriteOriginal()
          },
          text = "Yes, Overwrite",
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
          modifier = Modifier.testTag("confirm_overwrite_button"),
        )
      },
      dismissButton = { TextButton(onClick = { confirmOverwrite = false }) { Text("Cancel") } },
    )
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    modifier = Modifier.testTag("final_preview_save_dialog"),
    title = { Text("Final Document Preview", fontWeight = FontWeight.Bold) },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          "$totalPages page(s) • $totalEdits edit layer(s)" +
            if (hasRedactions) " • Redactions flattened" else "",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.primary,
        )

        if (previewBitmaps.isNotEmpty()) {
          LazyColumn(
            modifier = Modifier.fillMaxWidth().height(190.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            itemsIndexed(previewBitmaps) { idx, bmp ->
              Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color.White,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
              ) {
                Column(modifier = Modifier.fillMaxWidth().padding(6.dp)) {
                  Text(
                    "Preview — Page ${idx + 1}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF475569),
                  )
                  Spacer(Modifier.height(4.dp))
                  val ratio = bmp.width.toFloat() / bmp.height.coerceAtLeast(1)
                  Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Final preview page ${idx + 1}",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth().aspectRatio(ratio).background(Color.White),
                  )
                }
              }
            }
          }
        }

        OutlinedTextField(
          value = saveName,
          onValueChange = { saveName = it },
          label = { Text("Edited file name") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("final_save_name_input"),
        )

        PocketActionButton(
          enabled = saveName.isNotBlank(),
          onClick = { onSaveCopyToLibrary(saveName) },
          text = "Save Copy to Library",
          idleIcon = Icons.Rounded.Save,
          modifier = Modifier.fillMaxWidth().testTag("final_save_library_button"),
        )

        PocketOutlinedActionButton(
          enabled = saveName.isNotBlank(),
          onClick = { onSaveAsSaf(saveName) },
          text = "Save As (Choose Device Folder)",
          idleIcon = Icons.Rounded.SaveAlt,
          modifier = Modifier.fillMaxWidth().testTag("final_save_as_saf_button"),
        )

        if (canOverwriteOriginal) {
          TextButton(
            onClick = { confirmOverwrite = true },
            modifier = Modifier.fillMaxWidth().testTag("final_overwrite_original_button"),
          ) {
            Text("Overwrite Original File", color = MaterialTheme.colorScheme.error)
          }
        }
      }
    },
    confirmButton = {},
    dismissButton = { TextButton(onClick = onDismiss) { Text("Keep Editing") } },
  )
}

@Composable
fun EncryptedPdfUnlockDialog(
  fileName: String,
  onUnlock: (String) -> Unit,
  onCancel: () -> Unit,
) {
  var password by remember { mutableStateOf("") }
  AlertDialog(
    onDismissRequest = onCancel,
    modifier = Modifier.testTag("edit_pdf_unlock_dialog"),
    icon = { Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
    title = { Text("Password Required", fontWeight = FontWeight.Bold) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("\"$fileName\" is encrypted. Enter the password to open it safely in Edit PDF.")
        OutlinedTextField(
          value = password,
          onValueChange = { password = it },
          label = { Text("PDF Password") },
          singleLine = true,
          visualTransformation = PasswordVisualTransformation(),
          modifier = Modifier.fillMaxWidth().testTag("edit_pdf_password_input"),
        )
      }
    },
    confirmButton = {
      PocketActionButton(
        enabled = password.isNotEmpty(),
        onClick = { onUnlock(password) },
        text = "Unlock & Edit",
        modifier = Modifier.testTag("edit_pdf_unlock_confirm"),
      )
    },
    dismissButton = { TextButton(onClick = onCancel) { Text("Cancel") } },
  )
}

@Composable
fun UnsavedChangesExitDialog(
  onDiscardAndExit: () -> Unit,
  onSaveBeforeExit: () -> Unit,
  onKeepEditing: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onKeepEditing,
    modifier = Modifier.testTag("unsaved_changes_exit_dialog"),
    title = { Text("Unsaved PDF Edits", fontWeight = FontWeight.Bold) },
    text = {
      Text("You have unsaved edits in this session. Would you like to preview & save before closing?")
    },
    confirmButton = {
      PocketActionButton(onClick = onSaveBeforeExit, text = "Preview & Save")
    },
    dismissButton = {
      Row {
        TextButton(onClick = onDiscardAndExit) {
          Text("Discard", color = MaterialTheme.colorScheme.error)
        }
        TextButton(onClick = onKeepEditing) { Text("Keep Editing") }
      }
    },
  )
}
