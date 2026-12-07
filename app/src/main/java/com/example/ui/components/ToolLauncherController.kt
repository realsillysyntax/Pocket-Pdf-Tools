package com.example.ui.components

import android.app.Activity
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.data.ManagedPdfEntity
import com.example.document.DocumentFormat
import com.example.ui.PocketPdfViewModel
import com.example.ui.ViewerLaunchMode
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.PocketActionButton
import java.io.File

@Stable
class ToolLauncherController(
  val triggerTool: (PdfToolAction) -> Unit,
  val triggerToolForPdf: (PdfToolAction, ManagedPdfEntity) -> Unit,
  val openQuickCreate: () -> Unit,
  val openFeatureRequest: () -> Unit,
  val exportPdf: (ManagedPdfEntity) -> Unit,
  val saveExportedFile: (File, String) -> Unit,
  val startRenamePdf: (ManagedPdfEntity) -> Unit,
)

@Composable
fun rememberToolLauncherController(
  activity: Activity,
  viewModel: PocketPdfViewModel,
  pdfs: List<ManagedPdfEntity>,
  onNavigateToTools: () -> Unit,
  onOpenViewer: (Long, ViewerLaunchMode) -> Unit,
  onOpenImageToPdfStudio: () -> Unit = {},
  onOpenDirectWorkspace: () -> Unit = {},
  onOpenPhotoToText: () -> Unit = {},
  onOpenEditPdf: (String?, Long?) -> Unit = { _, _ -> },
  onOpenBookMaker: () -> Unit = {},
  onOpenUniversalViewer: (Long) -> Unit = {},
): ToolLauncherController {
  val context = LocalContext.current
  val strings = LocalAppStrings.current

  var showQuickCreate by remember { mutableStateOf(false) }
  var showMergeDialog by remember { mutableStateOf(false) }
  var showFeatureRequestDialog by remember { mutableStateOf(false) }
  var showNewNoteDialog by remember { mutableStateOf(false) }
  var renamingPdf by remember { mutableStateOf<ManagedPdfEntity?>(null) }
  var singlePickerTool by remember { mutableStateOf<PdfToolAction?>(null) }
  var passwordPrompt by remember { mutableStateOf<Pair<ManagedPdfEntity, Boolean>?>(null) } // Boolean = isLockMode
  var compressTargetPdf by remember { mutableStateOf<ManagedPdfEntity?>(null) }
  var showOcrSourceDialog by remember { mutableStateOf(false) }
  var pendingDirectAction by remember { mutableStateOf<PdfToolAction?>(null) }

  var showIdCardDialog by remember { mutableStateOf(false) }
  var idFrontUri by remember { mutableStateOf<Uri?>(null) }
  var idBackUri by remember { mutableStateOf<Uri?>(null) }
  var pendingExportPdf by remember { mutableStateOf<ManagedPdfEntity?>(null) }
  var pendingExportMime by remember { mutableStateOf("application/pdf") }

  val directSinglePdfLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      val action = pendingDirectAction
      pendingDirectAction = null
      if (uri == null || action == null) return@rememberLauncherForActivityResult
      when (action) {
        PdfToolAction.COMPRESS ->
          viewModel.launchDirectWorkspace(
            listOf(uri),
            com.example.ui.screens.DedicatedWorkspaceMode.COMPRESS,
            onOpenDirectWorkspace,
          )
        PdfToolAction.SPLIT_ORGANIZE ->
          viewModel.launchDirectWorkspace(
            listOf(uri),
            com.example.ui.screens.DedicatedWorkspaceMode.SPLIT,
            onOpenDirectWorkspace,
          )
        PdfToolAction.LOCK_PDF ->
          viewModel.launchDirectWorkspace(
            listOf(uri),
            com.example.ui.screens.DedicatedWorkspaceMode.LOCK,
            onOpenDirectWorkspace,
          )
        PdfToolAction.UNLOCK_PDF ->
          viewModel.launchDirectWorkspace(
            listOf(uri),
            com.example.ui.screens.DedicatedWorkspaceMode.UNLOCK,
            onOpenDirectWorkspace,
          )
        PdfToolAction.DOODLE -> viewModel.openDirectPdfInViewer(uri, ViewerLaunchMode.DOODLE)
        PdfToolAction.ADD_TEXT -> viewModel.openDirectPdfInViewer(uri, ViewerLaunchMode.ADD_TEXT)
        PdfToolAction.SIGNATURE -> viewModel.openDirectPdfInViewer(uri, ViewerLaunchMode.SIGNATURE)
        PdfToolAction.EDIT_PDF -> onOpenEditPdf(uri.toString(), null)
        PdfToolAction.PDF_TO_JPG,
        PdfToolAction.PDF_TO_WORD,
        PdfToolAction.PDF_TO_PPT,
        PdfToolAction.PAGE_OCR,
        PdfToolAction.PRINT_PDF -> viewModel.runDirectFileTool(uri, action, activity)
        else -> viewModel.importPdf(uri, openAfter = true)
      }
    }

  val directMultiPdfLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
      if (uris.size >= 2) {
        viewModel.launchDirectWorkspace(
          uris,
          com.example.ui.screens.DedicatedWorkspaceMode.MERGE,
          onOpenDirectWorkspace,
        )
      } else if (uris.size == 1) {
        viewModel.openExternalPdfUri(uris.first())
      }
    }

  val ocrImagePickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) viewModel.extractImageOcr(uri)
    }

  val importPdfLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) viewModel.importPdf(uri)
    }

  val docxPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) viewModel.convertDocxToPdf(uri)
    }

  val pptxPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) viewModel.convertPptxToPdf(uri)
    }

  val imagesToPdfLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(16)) { uris ->
      if (uris.isNotEmpty()) {
        viewModel.createPdfFromImages(
          uris = uris,
          outputName = "Images_${System.currentTimeMillis() / 1000}",
          enhanceScan = false,
        )
      }
    }

  val smartScanGalleryFallback =
    rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(12)) { uris ->
      if (uris.isNotEmpty()) {
        viewModel.createPdfFromImages(
          uris = uris,
          outputName = "Scan_${System.currentTimeMillis() / 1000}",
          enhanceScan = true,
        )
      }
    }

  val smartScanCameraLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
      val captured = viewModel.pendingCameraUri
      viewModel.pendingCameraUri = null
      if (success && captured != null) {
        viewModel.createPdfFromImages(
          uris = listOf(captured),
          outputName = "Scan_${System.currentTimeMillis() / 1000}",
          enhanceScan = true,
        )
      }
    }

  val idCardSidePicker =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) {
        if (viewModel.pendingIdCardSide == 1) idFrontUri = uri
        else if (viewModel.pendingIdCardSide == 2) idBackUri = uri
      }
    }

  val exportPdfLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) {
      destUri ->
      val target = pendingExportPdf
      pendingExportPdf = null
      if (destUri != null && target != null) {
        viewModel.exportPdfToUri(target, destUri)
      }
    }

  val exportAnyFileLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { destUri ->
      val source = viewModel.pendingExportSourceFile
      val targetPdfId = pendingExportPdf?.id
      val targetMime = pendingExportMime
      viewModel.pendingExportSourceFile = null
      pendingExportPdf = null
      pendingExportMime = "application/pdf"
      if (destUri != null && source != null && source.exists()) {
        viewModel.exportFileToUri(
          sourceFile = source,
          displayName = source.name,
          destinationUri = destUri,
          pdfId = targetPdfId,
          mimeType = targetMime,
        )
      }
    }

  fun launchSmartScanNow() {
    val scanUri = createTempScanUri(context)
    viewModel.pendingCameraUri = scanUri
    val launched =
      runCatching { smartScanCameraLauncher.launch(scanUri) }.isSuccess
    if (!launched) {
      viewModel.pendingCameraUri = null
      smartScanGalleryFallback.launch(
        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
      )
    }
  }

  fun executeForSinglePdf(action: PdfToolAction, pdf: ManagedPdfEntity) {
    val fmt = DocumentFormat.fromManagedEntity(pdf)
    if (!fmt.isPdf) {
      onOpenUniversalViewer(pdf.id)
      return
    }
    when (action) {
      PdfToolAction.COMPRESS -> compressTargetPdf = pdf
      PdfToolAction.PDF_TO_JPG -> viewModel.exportPdfToJpgs(pdf)
      PdfToolAction.PDF_TO_WORD -> viewModel.convertPdfToWord(pdf)
      PdfToolAction.PDF_TO_PPT -> viewModel.convertPdfToPpt(pdf)
      PdfToolAction.PRINT_PDF -> viewModel.printPdf(activity, pdf)
      PdfToolAction.DOODLE -> onOpenViewer(pdf.id, ViewerLaunchMode.DOODLE)
      PdfToolAction.ADD_TEXT -> onOpenViewer(pdf.id, ViewerLaunchMode.ADD_TEXT)
      PdfToolAction.SIGNATURE -> onOpenViewer(pdf.id, ViewerLaunchMode.SIGNATURE)
      PdfToolAction.LOCK_PDF -> passwordPrompt = pdf to true
      PdfToolAction.UNLOCK_PDF -> passwordPrompt = pdf to false
      PdfToolAction.SPLIT_ORGANIZE -> onOpenEditPdf(null, pdf.id)
      PdfToolAction.PAGE_OCR -> viewModel.extractSinglePageOcr(pdf, 0)
      PdfToolAction.EDIT_PDF -> onOpenEditPdf(null, pdf.id)
      else -> onOpenViewer(pdf.id, ViewerLaunchMode.VIEW)
    }
  }

  fun dispatchToolImmediate(action: PdfToolAction) {
    when (action) {
      PdfToolAction.MORE -> onNavigateToTools()
      PdfToolAction.IMAGE_TO_PDF -> onOpenImageToPdfStudio()
      PdfToolAction.PHOTO_TO_TEXT -> onOpenPhotoToText()
      PdfToolAction.BOOK_MAKER -> onOpenBookMaker()
      PdfToolAction.SMART_SCAN -> launchSmartScanNow()
      PdfToolAction.IMPORT_PDF -> importPdfLauncher.launch(arrayOf("*/*"))
      PdfToolAction.DOCX_TO_PDF ->
        docxPickerLauncher.launch(
          arrayOf(
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "application/msword",
            "application/vnd.oasis.opendocument.text",
            "*/*",
          )
        )
      PdfToolAction.PPT_TO_PDF ->
        pptxPickerLauncher.launch(
          arrayOf(
            "application/vnd.openxmlformats-officedocument.presentationml.presentation",
            "application/vnd.ms-powerpoint",
            "application/vnd.oasis.opendocument.presentation",
            "*/*",
          )
        )
      PdfToolAction.SCAN_ID_CARD -> {
        idFrontUri = null
        idBackUri = null
        showIdCardDialog = true
      }
      PdfToolAction.MERGE_PDF -> directMultiPdfLauncher.launch(arrayOf("application/pdf"))
      PdfToolAction.COMPRESS,
      PdfToolAction.PDF_TO_JPG,
      PdfToolAction.PDF_TO_WORD,
      PdfToolAction.PDF_TO_PPT,
      PdfToolAction.PRINT_PDF,
      PdfToolAction.DOODLE,
      PdfToolAction.ADD_TEXT,
      PdfToolAction.SIGNATURE,
      PdfToolAction.LOCK_PDF,
      PdfToolAction.UNLOCK_PDF,
      PdfToolAction.SPLIT_ORGANIZE,
      PdfToolAction.EDIT_PDF -> {
        pendingDirectAction = action
        directSinglePdfLauncher.launch(arrayOf("application/pdf"))
      }
      PdfToolAction.PAGE_OCR -> {
        showOcrSourceDialog = true
      }
    }
  }

  if (showQuickCreate) {
    QuickCreateDialog(
      onNewBlankNote = { showNewNoteDialog = true },
      onSmartScan = { launchSmartScanNow() },
      onImageToPdf = { onOpenImageToPdfStudio() },
      onImportPdf = { importPdfLauncher.launch(arrayOf("*/*")) },
      onDocxToPdf = {
        docxPickerLauncher.launch(
          arrayOf(
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "application/msword",
            "application/vnd.oasis.opendocument.text",
            "*/*",
          )
        )
      },
      onScanIdCard = {
        idFrontUri = null
        idBackUri = null
        showIdCardDialog = true
      },
      onDismiss = { showQuickCreate = false },
    )
  }

  compressTargetPdf?.let { target ->
    CompressionQualityDialog(
      fileName = target.displayName,
      originalSizeBytes = target.fileSizeBytes,
      onSelectQuality = { quality ->
        compressTargetPdf = null
        viewModel.compressPdf(target, quality)
      },
      onDismiss = { compressTargetPdf = null },
    )
  }

  if (showOcrSourceDialog) {
    OcrSourceDialog(
      onExtractFromPdf = {
        pendingDirectAction = PdfToolAction.PAGE_OCR
        directSinglePdfLauncher.launch(arrayOf("application/pdf"))
      },
      onExtractFromImage = {
        ocrImagePickerLauncher.launch(
          PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
      },
      onDismiss = { showOcrSourceDialog = false },
    )
  }

  singlePickerTool?.let { tool ->
    val pickerTitle =
      when (tool) {
        PdfToolAction.COMPRESS -> strings.compress
        PdfToolAction.PDF_TO_JPG -> strings.pdfToJpg
        PdfToolAction.PDF_TO_WORD -> strings.pdfToWord
        PdfToolAction.PDF_TO_PPT -> strings.pdfToPpt
        PdfToolAction.PRINT_PDF -> strings.printPdf
        PdfToolAction.DOODLE -> strings.doodle
        PdfToolAction.ADD_TEXT -> strings.addText
        PdfToolAction.SIGNATURE -> strings.signature
        PdfToolAction.LOCK_PDF -> strings.lockPdf
        PdfToolAction.UNLOCK_PDF -> strings.unlockPdf
        PdfToolAction.SPLIT_ORGANIZE -> strings.splitPages
        PdfToolAction.PAGE_OCR -> strings.pageOcr
        PdfToolAction.EDIT_PDF -> strings.editPdf
        else -> strings.pickPdfForTool
      }
    SinglePdfPickerDialog(
      title = "$pickerTitle — ${strings.pickPdfForTool}",
      pdfs = pdfs,
      onPickPdf = { chosen ->
        singlePickerTool = null
        executeForSinglePdf(tool, chosen)
      },
      onDismiss = { singlePickerTool = null },
    )
  }

  if (showMergeDialog) {
    MultiPdfSelectDialog(
      title = strings.mergePdf,
      pdfs = pdfs,
      requireAtLeastTwo = true,
      extraInputLabel = "Merged output name",
      extraInputDefault = "Merged_${System.currentTimeMillis() / 1000}",
      confirmLabel = strings.mergeSelected,
      onConfirm = { selected, outputName ->
        showMergeDialog = false
        viewModel.mergePdfs(selected, outputName)
      },
      onDismiss = { showMergeDialog = false },
    )
  }

  if (showIdCardDialog) {
    IdCardScannerDialog(
      frontUri = idFrontUri,
      backUri = idBackUri,
      onPickFront = {
        viewModel.pendingIdCardSide = 1
        idCardSidePicker.launch(
          PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
      },
      onPickBack = {
        viewModel.pendingIdCardSide = 2
        idCardSidePicker.launch(
          PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
      },
      onCreateIdPdf = {
        showIdCardDialog = false
        viewModel.createIdCardPdf(idFrontUri, idBackUri)
      },
      onDismiss = { showIdCardDialog = false },
    )
  }

  passwordPrompt?.let { (targetPdf, isLockMode) ->
    PdfPasswordDialog(
      isLockMode = isLockMode,
      pdfName = targetPdf.displayName,
      onConfirmPassword = { pwd ->
        passwordPrompt = null
        if (isLockMode) viewModel.lockPdf(targetPdf, pwd)
        else viewModel.unlockPdf(targetPdf, pwd)
      },
      onDismiss = { passwordPrompt = null },
    )
  }

  if (showFeatureRequestDialog) {
    FeatureRequestDialog(
      onSubmit = viewModel::submitFeatureRequest,
      onDismiss = { showFeatureRequestDialog = false },
    )
  }

  if (showNewNoteDialog) {
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    AlertDialog(
      onDismissRequest = { showNewNoteDialog = false },
      title = { Text(strings.newBlankPdf) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Document Title") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("new_pdf_title_input"),
          )
          OutlinedTextField(
            value = body,
            onValueChange = { body = it },
            label = { Text("Content") },
            minLines = 3,
            maxLines = 6,
            modifier = Modifier.fillMaxWidth().testTag("new_pdf_body_input"),
          )
        }
      },
      confirmButton = {
        PocketActionButton(
          onClick = {
            viewModel.createBlankNote(title, body)
            showNewNoteDialog = false
          },
          text = strings.createPdf,
          modifier = Modifier.testTag("create_new_pdf_confirm"),
        )
      },
      dismissButton = {
        TextButton(onClick = { showNewNoteDialog = false }) { Text(strings.cancel) }
      },
    )
  }

  renamingPdf?.let { target ->
    var newName by remember(target.id) { mutableStateOf(target.displayName.removeSuffix(".pdf")) }
    AlertDialog(
      onDismissRequest = { renamingPdf = null },
      title = { Text(strings.rename) },
      text = {
        OutlinedTextField(
          value = newName,
          onValueChange = { newName = it },
          label = { Text("File name") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("rename_pdf_input"),
        )
      },
      confirmButton = {
        PocketActionButton(
          onClick = {
            viewModel.renamePdf(target, newName)
            renamingPdf = null
          },
          text = strings.save,
          modifier = Modifier.testTag("rename_pdf_confirm"),
        )
      },
      dismissButton = { TextButton(onClick = { renamingPdf = null }) { Text(strings.cancel) } },
    )
  }

  return remember(activity, pdfs) {
    ToolLauncherController(
      triggerTool = ::dispatchToolImmediate,
      triggerToolForPdf = ::executeForSinglePdf,
      openQuickCreate = { showQuickCreate = true },
      openFeatureRequest = { showFeatureRequestDialog = true },
      exportPdf = { pdf ->
        val fmt = DocumentFormat.fromManagedEntity(pdf)
        if (fmt.isPdf) {
          pendingExportPdf = pdf
          exportPdfLauncher.launch(pdf.displayName)
        } else {
          pendingExportPdf = pdf
          pendingExportMime = fmt.primaryMimeType
          viewModel.pendingExportSourceFile = File(pdf.filePath)
          exportAnyFileLauncher.launch(pdf.displayName)
        }
      },
      saveExportedFile = { file, mime ->
        pendingExportMime = mime.ifBlank { "application/pdf" }
        viewModel.pendingExportSourceFile = file
        exportAnyFileLauncher.launch(file.name)
      },
      startRenamePdf = { pdf -> renamingPdf = pdf },
    )
  }
}

private fun createTempScanUri(context: Context): Uri {
  val scanDir = File(context.cacheDir, "scans").apply { mkdirs() }
  val imgFile = File(scanDir, "scan_${System.currentTimeMillis()}.jpg")
  return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", imgFile)
}
