package com.example.ui.screens.document

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Upgrade
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ManagedPdfEntity
import com.example.document.DocumentFormat
import com.example.document.DocumentSaveResult
import com.example.document.PresentationDocumentEngine
import com.example.document.SpreadsheetDocumentEngine
import com.example.document.TextMarkupDocumentEngine
import com.example.document.UniversalDocumentContent
import com.example.document.UniversalDocumentFacade
import com.example.document.WordOdfDocumentEngine
import com.example.ui.components.PocketStatusPill
import com.example.ui.components.sharePdfFile
import java.io.File
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UniversalDocumentViewerScreen(
  document: ManagedPdfEntity?,
  onBack: () -> Unit,
  onMarkOpened: (Long) -> Unit = {},
  onDocumentSaved: (ManagedPdfEntity) -> Unit = {},
  onConvertToPdf: (ManagedPdfEntity) -> Unit = {},
  onSaveAsUri: (File, Uri, DocumentFormat) -> Unit = { _, _, _ -> },
  onExportModernCopy: ((File, DocumentFormat) -> Unit)? = null,
  onOpenImageOcr: () -> Unit = {},
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val snackbarHostState = remember { SnackbarHostState() }

  val docFormat =
    remember(document?.id, document?.documentFormat, document?.filePath, document?.mimeType) {
      document?.let { DocumentFormat.fromManagedEntity(it) } ?: DocumentFormat.UNSUPPORTED
    }

  var isLoading by remember(document?.id) { mutableStateOf(true) }
  var loadError by remember(document?.id) { mutableStateOf<String?>(null) }
  var content by remember(document?.id) { mutableStateOf<UniversalDocumentContent?>(null) }
  var hasUnsavedChanges by remember(document?.id) { mutableStateOf(false) }
  var searchOpen by remember { mutableStateOf(false) }
  var searchQuery by remember { mutableStateOf("") }
  var menuOpen by remember { mutableStateOf(false) }
  var showInfoDialog by remember { mutableStateOf(false) }
  var isSaving by remember { mutableStateOf(false) }

  val saveAsLauncher =
    rememberLauncherForActivityResult(
      ActivityResultContracts.CreateDocument(docFormat.primaryMimeType)
    ) { destUri ->
      val doc = document ?: return@rememberLauncherForActivityResult
      if (destUri != null) {
        onSaveAsUri(File(doc.filePath), destUri, docFormat)
      }
    }

  LaunchedEffect(document?.id, document?.filePath, document?.modifiedAtMs) {
    val doc = document
    if (doc == null) {
      isLoading = false
      loadError = "Document record no longer exists."
      return@LaunchedEffect
    }
    isLoading = true
    loadError = null
    val sourceFile = File(doc.filePath)
    if (!sourceFile.exists()) {
      isLoading = false
      loadError = "The file '${doc.displayName}' could not be found on device storage."
      return@LaunchedEffect
    }
    onMarkOpened(doc.id)
    val loaded =
      withContext(Dispatchers.IO) {
        runCatching { UniversalDocumentFacade.loadDocument(sourceFile, doc.mimeType) }
      }
    loaded
      .onSuccess {
        content = it
        hasUnsavedChanges = false
        loadError = null
      }
      .onFailure { err ->
        content = null
        loadError = err.localizedMessage ?: "Unable to parse this document."
      }
    isLoading = false
  }

  fun performSave() {
    val doc = document ?: return
    val current = content ?: return
    if (current.isReadOnly || isSaving) return
    val sourceFile = File(doc.filePath)
    isSaving = true
    scope.launch {
      val saveResult =
        withContext(Dispatchers.IO) {
          when (current) {
            is UniversalDocumentContent.Word ->
              WordOdfDocumentEngine.saveWordOrOdt(current.doc, sourceFile, sourceFile)
            is UniversalDocumentContent.Spreadsheet ->
              SpreadsheetDocumentEngine.saveSpreadsheet(current.workbook, sourceFile, sourceFile)
            is UniversalDocumentContent.Presentation ->
              PresentationDocumentEngine.savePresentation(current.deck, sourceFile, sourceFile)
            is UniversalDocumentContent.TextMarkup ->
              TextMarkupDocumentEngine.saveTextOrMarkup(current.format, current.doc.editableText, sourceFile)
            is UniversalDocumentContent.Image ->
              DocumentSaveResult.Error("Images are read-only.")
          }
        }
      isSaving = false
      when (saveResult) {
        is DocumentSaveResult.Success -> {
          hasUnsavedChanges = false
          onDocumentSaved(doc)
          snackbarHostState.showSnackbar(saveResult.message)
        }
        is DocumentSaveResult.Error -> {
          snackbarHostState.showSnackbar(saveResult.message)
        }
      }
    }
  }

  fun exportLegacyToModern() {
    val doc = document ?: return
    val current = content ?: return
    val dir = File(doc.filePath).parentFile ?: context.filesDir
    val base = doc.displayName.substringBeforeLast('.')
    scope.launch {
      val created =
        withContext(Dispatchers.IO) {
          when (current) {
            is UniversalDocumentContent.Word -> {
              val dest = File(dir, "${base}_editable.docx")
              val res = WordOdfDocumentEngine.exportAsNewDocx(current.doc, dest)
              if (res is DocumentSaveResult.Success) dest to DocumentFormat.DOCX else null
            }
            is UniversalDocumentContent.Spreadsheet -> {
              val dest = File(dir, "${base}_editable.xlsx")
              val res = SpreadsheetDocumentEngine.exportAsNewXlsx(current.workbook, dest)
              if (res is DocumentSaveResult.Success) dest to DocumentFormat.XLSX else null
            }
            is UniversalDocumentContent.Presentation -> {
              val dest = File(dir, "${base}_editable.pptx")
              val res = PresentationDocumentEngine.exportAsNewPptx(current.deck, dest)
              if (res is DocumentSaveResult.Success) dest to DocumentFormat.PPTX else null
            }
            else -> null
          }
        }
      if (created != null) {
        val (outFile, outFmt) = created
        onExportModernCopy?.invoke(outFile, outFmt)
        snackbarHostState.showSnackbar("Created editable ${outFile.name}")
      } else {
        snackbarHostState.showSnackbar("Could not create editable modern copy.")
      }
    }
  }

  Scaffold(
    contentWindowInsets = WindowInsets.safeDrawing,
    snackbarHost = { SnackbarHost(snackbarHostState) },
    topBar = {
      TopAppBar(
        windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top),
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
        navigationIcon = {
          IconButton(
            onClick = onBack,
            modifier = Modifier.size(48.dp).testTag("universal_doc_back_button"),
          ) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
          }
        },
        title = {
          Column {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Text(
                text = document?.displayName ?: "Document",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
              )
              PocketStatusPill(
                text = docFormat.shortBadge,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
              )
            }
            if (hasUnsavedChanges) {
              Text(
                text = "Unsaved edits",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
              )
            }
          }
        },
        actions = {
          if (content != null && content !is UniversalDocumentContent.Image) {
            IconButton(
              onClick = {
                searchOpen = !searchOpen
                if (!searchOpen) searchQuery = ""
              },
              modifier = Modifier.size(48.dp).testTag("universal_doc_search_button"),
            ) {
              Icon(
                if (searchOpen) Icons.Rounded.Close else Icons.Rounded.Search,
                contentDescription = "Search inside document",
              )
            }
          }
          if (content != null && content?.isReadOnly == false) {
            IconButton(
              enabled = !isSaving,
              onClick = ::performSave,
              modifier = Modifier.size(48.dp).testTag("universal_doc_save_button"),
            ) {
              Icon(
                Icons.Rounded.Save,
                contentDescription = "Save document",
                tint =
                  if (hasUnsavedChanges) MaterialTheme.colorScheme.primary
                  else MaterialTheme.colorScheme.onSurface,
              )
            }
          }
          Box {
            IconButton(
              onClick = { menuOpen = true },
              modifier = Modifier.size(48.dp).testTag("universal_doc_more_button"),
            ) {
              Icon(Icons.Rounded.MoreVert, contentDescription = "Document options")
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
              if (document != null) {
                DropdownMenuItem(
                  text = { Text("Save As Copy") },
                  leadingIcon = { Icon(Icons.Rounded.SaveAlt, contentDescription = null) },
                  onClick = {
                    menuOpen = false
                    saveAsLauncher.launch(document.displayName)
                  },
                  modifier = Modifier.testTag("universal_doc_save_as_button"),
                )
                if (docFormat.supportsPdfConversion) {
                  DropdownMenuItem(
                    text = { Text("Convert to PDF") },
                    leadingIcon = { Icon(Icons.Rounded.PictureAsPdf, contentDescription = null) },
                    onClick = {
                      menuOpen = false
                      onConvertToPdf(document)
                    },
                    modifier = Modifier.testTag("universal_doc_convert_pdf_button"),
                  )
                }
                if (
                  onExportModernCopy != null &&
                  docFormat in setOf(DocumentFormat.DOC, DocumentFormat.XLS, DocumentFormat.PPT)
                ) {
                  val targetExt =
                    when (docFormat) {
                      DocumentFormat.DOC -> ".docx"
                      DocumentFormat.XLS -> ".xlsx"
                      else -> ".pptx"
                    }
                  DropdownMenuItem(
                    text = { Text("Save as Editable $targetExt") },
                    leadingIcon = { Icon(Icons.Rounded.Upgrade, contentDescription = null) },
                    onClick = {
                      menuOpen = false
                      exportLegacyToModern()
                    },
                  )
                }
                DropdownMenuItem(
                  text = { Text("Share") },
                  leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null) },
                  onClick = {
                    menuOpen = false
                    sharePdfFile(context, document)
                  },
                  modifier = Modifier.testTag("universal_doc_share_button"),
                )
              }
              DropdownMenuItem(
                text = { Text("Document Info") },
                leadingIcon = { Icon(Icons.Rounded.Info, contentDescription = null) },
                onClick = {
                  menuOpen = false
                  showInfoDialog = true
                },
              )
            }
          }
        },
      )
    },
  ) { innerPadding ->
    Column(
      modifier =
        Modifier.fillMaxSize()
          .padding(innerPadding)
          .consumeWindowInsets(innerPadding)
          .imePadding()
    ) {
      AnimatedVisibility(visible = searchOpen) {
        OutlinedTextField(
          value = searchQuery,
          onValueChange = { searchQuery = it },
          placeholder = { Text("Search text in document…") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp).testTag("universal_doc_search_input"),
        )
      }

      val activeContent = content
      val bannerNote = activeContent?.limitationNote
      if (bannerNote != null || activeContent?.isReadOnly == true) {
        val textToShow =
          bannerNote
            ?: if (docFormat.isImage) null else "Read-only preview. Convert to PDF or save an editable modern copy to make changes."
        if (textToShow != null) {
          Surface(
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth().testTag("universal_doc_limitation_banner"),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(Icons.Rounded.Info, contentDescription = null, modifier = Modifier.size(18.dp))
              Text(
                text = textToShow,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f),
              )
            }
          }
        }
      }

      when {
        isLoading -> {
          Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              CircularProgressIndicator()
              Text("Opening ${docFormat.shortBadge} document…")
            }
          }
        }
        loadError != null -> {
          Box(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            contentAlignment = Alignment.Center,
          ) {
            Surface(
              shape = RoundedCornerShape(16.dp),
              color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
              modifier = Modifier.fillMaxWidth().testTag("universal_doc_error_card"),
            ) {
              Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Icon(
                  Icons.Rounded.WarningAmber,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.error,
                  modifier = Modifier.size(40.dp),
                )
                Text(
                  text = "Unable to Open Document",
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                )
                Text(
                  text = loadError.orEmpty(),
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(onClick = onBack) { Text("Back to Library") }
              }
            }
          }
        }
        activeContent is UniversalDocumentContent.Word -> {
          WordDocumentPane(
            doc = activeContent.doc,
            searchQuery = searchQuery,
            onDocChange = { updated ->
              content = UniversalDocumentContent.Word(updated)
              hasUnsavedChanges = true
            },
            modifier = Modifier.weight(1f),
          )
        }
        activeContent is UniversalDocumentContent.Spreadsheet -> {
          SpreadsheetDocumentPane(
            workbook = activeContent.workbook,
            searchQuery = searchQuery,
            onWorkbookChange = { updated ->
              content = UniversalDocumentContent.Spreadsheet(updated)
              hasUnsavedChanges = true
            },
            modifier = Modifier.weight(1f),
          )
        }
        activeContent is UniversalDocumentContent.Presentation -> {
          PresentationDocumentPane(
            deck = activeContent.deck,
            searchQuery = searchQuery,
            onDeckChange = { updated ->
              content = UniversalDocumentContent.Presentation(updated)
              hasUnsavedChanges = true
            },
            modifier = Modifier.weight(1f),
          )
        }
        activeContent is UniversalDocumentContent.TextMarkup -> {
          TextMarkupDocumentPane(
            doc = activeContent.doc,
            searchQuery = searchQuery,
            onTextChange = { updated ->
              content = UniversalDocumentContent.TextMarkup(updated)
              hasUnsavedChanges = true
            },
            modifier = Modifier.weight(1f),
          )
        }
        activeContent is UniversalDocumentContent.Image && document != null -> {
          ImageDocumentPane(
            info = activeContent.info,
            sourceFile = File(document.filePath),
            onConvertToPdf = { onConvertToPdf(document) },
            onRunOcr = onOpenImageOcr,
            modifier = Modifier.weight(1f),
          )
        }
      }
    }
  }

  if (showInfoDialog && document != null) {
    val kb = (document.fileSizeBytes / 1024L).coerceAtLeast(1L)
    val sizeLabel = if (kb >= 1024L) String.format(Locale.US, "%.1f MB", kb / 1024f) else "$kb KB"
    AlertDialog(
      onDismissRequest = { showInfoDialog = false },
      title = { Text("Document Information") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text("Name: ${document.displayName}", fontWeight = FontWeight.SemiBold)
          Text("Format: ${docFormat.displayLabel}")
          Text("MIME: ${document.mimeType}")
          Text("Size: $sizeLabel")
          Text("Editable: ${if (docFormat.isEditableDirectly) "Yes (Direct Edit & Save)" else "Read-Only + Convert to PDF"}")
        }
      },
      confirmButton = {
        Button(onClick = { showInfoDialog = false }) { Text("Close") }
      },
    )
  }
}
