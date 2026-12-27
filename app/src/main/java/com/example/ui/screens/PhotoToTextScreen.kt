package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.OfflineBolt
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.getSelectedText
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.example.ads.CreditCostConfig
import com.example.ads.CreditFeature
import com.example.ads.CreditReservationResult
import com.example.ads.DailyAllowanceManager
import com.example.pdf.ImageAdjustments
import com.example.pdf.ImageFilterPreset
import com.example.pdf.OcrLanguage
import com.example.pdf.OcrMode
import com.example.pdf.OcrProject
import com.example.pdf.OcrProjectRepository
import com.example.pdf.PhotoOcrEngine
import com.example.ui.components.PocketStatusPill
import com.example.ui.theme.AiScanSweepBar
import com.example.ui.theme.AnimatedActionState
import com.example.ui.theme.PocketActionButton
import com.example.ui.theme.PocketBounceIconButton
import com.example.ui.theme.PocketMotionSpecs
import com.example.ui.theme.PocketNumericTextStyle
import com.example.ui.theme.PocketOutlinedActionButton
import com.example.ui.theme.SketchCard
import com.example.ui.theme.pocketPressScale
import com.example.ui.theme.rememberPrefersReducedMotion
import java.io.File
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class OcrExportFormat(val label: String, val ext: String, val mime: String) {
  TXT("TXT", "txt", "text/plain"),
  PDF("PDF", "pdf", "application/pdf"),
  DOCX("DOCX", "docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhotoToTextScreen(
  isOnline: Boolean,
  onBack: () -> Unit,
  onSaveExportedPdfToHistory: (File, String) -> Unit,
  onOcrCompleted: (String) -> Unit = {},
  onExportCompleted: (String) -> Unit = {},
  initialSelectedUris: List<Uri> = emptyList(),
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val reducedMotion = rememberPrefersReducedMotion()
  val allowanceManager = remember(context) { DailyAllowanceManager(context.applicationContext) }
  val projectRepository = remember(context) { OcrProjectRepository(context.applicationContext) }
  val ocrCreditCost = remember(context) { CreditCostConfig.costFor(CreditFeature.ONLINE_OCR, context) }
  var unifiedCredits by remember { mutableIntStateOf(0) }

  // Selected images
  val selectedUris = remember { mutableStateListOf<Uri>().apply { addAll(initialSelectedUris) } }
  var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

  // Saved projects state
  val savedProjects = remember { mutableStateListOf<OcrProject>() }
  var activeProjectId by remember { mutableStateOf<String?>(null) }
  var activeProjectTitle by remember { mutableStateOf("OCR Project") }
  var hasUnsavedProjectEdits by remember { mutableStateOf(false) }
  var showSaveProjectDialog by remember { mutableStateOf(false) }
  var saveProjectTitleDraft by remember { mutableStateOf("") }
  var isSavingProject by remember { mutableStateOf(false) }

  LaunchedEffect(Unit) {
    val loaded = projectRepository.listProjects()
    savedProjects.clear()
    savedProjects.addAll(loaded)
    unifiedCredits = runCatching { allowanceManager.getUnifiedCredits() }.getOrDefault(0)
  }

  // Language & Mode
  var selectedLanguage by remember {
    mutableStateOf(PhotoOcrEngine.supportedLanguages.first { it.code == "en" })
  }
  val recentLanguageCodes = remember { mutableStateListOf("en", "bn", "hi", "ar", "es") }
  var ocrMode by remember { mutableStateOf(OcrMode.AUTO) }
  var showLanguageDialog by remember { mutableStateOf(false) }

  // Optional preprocessing
  var showPreprocessing by remember { mutableStateOf(false) }
  var selectedFilter by remember { mutableStateOf(ImageFilterPreset.ORIGINAL) }
  var contrast by remember { mutableFloatStateOf(0f) }
  var brightness by remember { mutableFloatStateOf(0f) }
  var rotationDegrees by remember { mutableIntStateOf(0) }

  // Privacy consent for Online OCR
  var hasOnlineConsent by remember { mutableStateOf(false) }
  var showOnlineConsentDialog by remember { mutableStateOf(false) }

  // Processing state
  var isProcessing by remember { mutableStateOf(false) }
  var progressCurrent by remember { mutableIntStateOf(0) }
  var progressTotal by remember { mutableIntStateOf(0) }
  var progressStatus by remember { mutableStateOf("") }
  var errorMessage by remember { mutableStateOf<String?>(null) }
  var activeJob by remember { mutableStateOf<Job?>(null) }

  // Results Editor state (backed by real TextFieldValue for selection, cursor, cut/copy/paste)
  var isInResultsView by remember { mutableStateOf(false) }
  var textFieldValue by remember { mutableStateOf(TextFieldValue("")) }
  val extractedText = textFieldValue.text
  var detectedLanguageLabel by remember { mutableStateOf("") }
  var lastUsedOnline by remember { mutableStateOf(false) }
  var showImagePreview by remember { mutableStateOf(false) }

  // Undo / Redo & Find
  val undoStack = remember { mutableStateListOf<TextFieldValue>() }
  val redoStack = remember { mutableStateListOf<TextFieldValue>() }
  var lastUndoPushMs by remember { mutableLongStateOf(0L) }
  var showFindBar by remember { mutableStateOf(false) }
  var findQuery by remember { mutableStateOf("") }
  var activeMatchIndex by remember { mutableIntStateOf(0) }

  // Export dialog
  var showExportDialog by remember { mutableStateOf(false) }
  var exportFormat by remember { mutableStateOf(OcrExportFormat.TXT) }
  var exportFileName by remember { mutableStateOf("OCR_Extract_${System.currentTimeMillis() / 1000}") }
  var isExporting by remember { mutableStateOf(false) }

  val effectiveOnline = PhotoOcrEngine.shouldUseOnline(selectedLanguage, ocrMode)

  val photoPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(10)) { uris ->
      if (uris.isNotEmpty()) {
        uris.forEach { uri ->
          if (!selectedUris.contains(uri)) selectedUris.add(uri)
        }
        errorMessage = null
      }
    }

  val cameraLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
      val uri = pendingCameraUri
      if (success && uri != null) {
        selectedUris.add(uri)
        errorMessage = null
      }
    }

  val createDocumentLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri ->
      if (uri != null) {
        scope.launch {
          isExporting = true
          runCatching {
            val sharedDir = File(context.cacheDir, "shared").apply { if (!exists()) mkdirs() }
            val tempFile = File(sharedDir, "ocr_export_${System.currentTimeMillis()}.${exportFormat.ext}")
            when (exportFormat) {
              OcrExportFormat.TXT -> PhotoOcrEngine.exportToTxt(extractedText, tempFile)
              OcrExportFormat.PDF -> PhotoOcrEngine.exportToUnicodePdf(extractedText, tempFile, context)
              OcrExportFormat.DOCX -> PhotoOcrEngine.exportToUnicodeDocx(extractedText, tempFile)
            }
            context.contentResolver.openOutputStream(uri)?.use { out ->
              tempFile.inputStream().use { it.copyTo(out) }
              out.flush()
            } ?: error("Unable to open export destination.")
            if (exportFormat == OcrExportFormat.PDF) {
              onSaveExportedPdfToHistory(tempFile, "${exportFileName.trim()}.pdf")
            }
          }.onSuccess {
            showToastSafe(context, "Saved ${exportFileName.trim()}.${exportFormat.ext}")
            onExportCompleted("${exportFileName.trim()}.${exportFormat.ext}")
            showExportDialog = false
          }.onFailure { err ->
            showToastSafe(context, "Save failed: ${err.message}", Toast.LENGTH_LONG)
          }
          isExporting = false
        }
      }
    }

  fun launchCamera() {
    runCatching {
      val scansDir = File(context.cacheDir, "scans").apply { if (!exists()) mkdirs() }
      val photoFile = File(scansDir, "ocr_cam_${System.currentTimeMillis()}.jpg")
      val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", photoFile)
      pendingCameraUri = uri
      cameraLauncher.launch(uri)
    }.onFailure {
      showToastSafe(context, "Camera unavailable: ${it.message}")
    }
  }

  fun updateTextWithUndo(newValue: TextFieldValue, forceCheckpoint: Boolean = false) {
    val previous = textFieldValue
    if (newValue.text == previous.text) {
      // Pure selection/cursor change
      textFieldValue = newValue
      return
    }
    val now = System.currentTimeMillis()
    val deltaLen = kotlin.math.abs(newValue.text.length - previous.text.length)
    val endedWord =
      newValue.text.length > previous.text.length &&
        newValue.selection.start > 0 &&
        newValue.text[newValue.selection.start - 1].isWhitespace()
    val shouldPush =
      forceCheckpoint ||
        undoStack.isEmpty() ||
        deltaLen > 1 ||
        endedWord ||
        (now - lastUndoPushMs > 750L)

    if (shouldPush) {
      undoStack.add(previous)
      if (undoStack.size > 80) undoStack.removeAt(0)
      lastUndoPushMs = now
    }
    redoStack.clear()
    textFieldValue = newValue
    hasUnsavedProjectEdits = true
  }

  fun performUndo() {
    if (undoStack.isEmpty()) return
    redoStack.add(textFieldValue)
    textFieldValue = undoStack.removeAt(undoStack.lastIndex)
    hasUnsavedProjectEdits = true
  }

  fun performRedo() {
    if (redoStack.isEmpty()) return
    undoStack.add(textFieldValue)
    textFieldValue = redoStack.removeAt(redoStack.lastIndex)
    hasUnsavedProjectEdits = true
  }

  fun performSelectAll() {
    if (textFieldValue.text.isEmpty()) return
    textFieldValue = textFieldValue.copy(selection = TextRange(0, textFieldValue.text.length))
  }

  fun performCopySelectionOrAll() {
    val hasSelection = !textFieldValue.selection.collapsed
    val textToCopy = if (hasSelection) textFieldValue.getSelectedText().text else textFieldValue.text
    if (textToCopy.isEmpty()) return
    copyToClipboard(context, textToCopy)
    Toast.makeText(
      context,
      if (hasSelection) "Copied selection to clipboard" else "Copied all text to clipboard",
      Toast.LENGTH_SHORT,
    ).show()
  }

  fun performCutSelection() {
    val sel = textFieldValue.selection
    if (sel.collapsed) return
    val minIdx = sel.min.coerceIn(0, textFieldValue.text.length)
    val maxIdx = sel.max.coerceIn(0, textFieldValue.text.length)
    if (minIdx >= maxIdx) return
    val selectedChunk = textFieldValue.text.substring(minIdx, maxIdx)
    copyToClipboard(context, selectedChunk)
    val nextText = textFieldValue.text.removeRange(minIdx, maxIdx)
    updateTextWithUndo(
      TextFieldValue(text = nextText, selection = TextRange(minIdx)),
      forceCheckpoint = true,
    )
  }

  fun performDeleteSelectionOrClear() {
    val sel = textFieldValue.selection
    if (!sel.collapsed) {
      val minIdx = sel.min.coerceIn(0, textFieldValue.text.length)
      val maxIdx = sel.max.coerceIn(0, textFieldValue.text.length)
      val nextText = textFieldValue.text.removeRange(minIdx, maxIdx)
      updateTextWithUndo(
        TextFieldValue(text = nextText, selection = TextRange(minIdx)),
        forceCheckpoint = true,
      )
    } else if (textFieldValue.text.isNotEmpty()) {
      updateTextWithUndo(
        TextFieldValue(text = "", selection = TextRange(0)),
        forceCheckpoint = true,
      )
    }
  }

  fun performPasteFromClipboard() {
    val clipText = readFromClipboard(context)
    if (clipText.isNullOrEmpty()) {
      Toast.makeText(context, "Clipboard is empty", Toast.LENGTH_SHORT).show()
      return
    }
    val curText = textFieldValue.text
    val minIdx = textFieldValue.selection.min.coerceIn(0, curText.length)
    val maxIdx = textFieldValue.selection.max.coerceIn(0, curText.length)
    val nextText = buildString {
      append(curText, 0, minIdx)
      append(clipText)
      append(curText, maxIdx, curText.length)
    }
    val cursor = minIdx + clipText.length
    updateTextWithUndo(
      TextFieldValue(text = nextText, selection = TextRange(cursor)),
      forceCheckpoint = true,
    )
  }

  fun saveProjectToDisk(titleInput: String) {
    scope.launch {
      isSavingProject = true
      runCatching {
        projectRepository.saveProject(
          existingId = activeProjectId,
          title = titleInput,
          text = extractedText,
          languageCode = selectedLanguage.code,
          detectedLanguage = detectedLanguageLabel.ifBlank { selectedLanguage.name },
          usedOnline = lastUsedOnline,
          ocrModeName = ocrMode.name,
          sourceUris = selectedUris.toList(),
        )
      }.onSuccess { saved ->
        activeProjectId = saved.id
        activeProjectTitle = saved.title
        hasUnsavedProjectEdits = false
        val reloaded = projectRepository.listProjects()
        savedProjects.clear()
        savedProjects.addAll(reloaded)
        showSaveProjectDialog = false
        showToastSafe(context, "Saved project \"${saved.title}\"")
      }.onFailure { err ->
        showToastSafe(context, "Save project failed: ${err.message}", Toast.LENGTH_LONG)
      }
      isSavingProject = false
    }
  }

  fun openSavedProject(project: OcrProject) {
    activeProjectId = project.id
    activeProjectTitle = project.title
    selectedUris.clear()
    project.imageFilePaths
      .map { File(it) }
      .filter { it.exists() }
      .forEach { selectedUris.add(Uri.fromFile(it)) }
    selectedLanguage =
      PhotoOcrEngine.supportedLanguages.firstOrNull { it.code == project.languageCode }
        ?: PhotoOcrEngine.supportedLanguages.first { it.code == "en" }
    ocrMode = runCatching { OcrMode.valueOf(project.ocrModeName) }.getOrDefault(OcrMode.AUTO)
    detectedLanguageLabel = project.detectedLanguage
    lastUsedOnline = project.usedOnline
    undoStack.clear()
    redoStack.clear()
    textFieldValue = TextFieldValue(text = project.text, selection = TextRange(project.text.length))
    hasUnsavedProjectEdits = false
    exportFileName = project.title.replace(Regex("[^A-Za-z0-9._ -]"), "_").ifBlank { "OCR_Export" }
    isInResultsView = true
  }

  fun startOcrExecution() {
    if (isProcessing) return
    if (selectedUris.isEmpty()) {
      errorMessage = "Please select at least one photo first."
      return
    }
    if (effectiveOnline && !isOnline) {
      errorMessage = "No internet connection for Online OCR. Switch to Offline (English) or reconnect."
      return
    }
    if (effectiveOnline && !hasOnlineConsent) {
      showOnlineConsentDialog = true
      return
    }

    errorMessage = null
    isProcessing = true
    progressCurrent = 0
    progressTotal = selectedUris.size
    progressStatus = "Preparing images…"

    activeJob?.cancel()
    activeJob =
      scope.launch {
        val operationId =
          if (effectiveOnline) "ocr_${java.util.UUID.randomUUID()}" else null
        var creditReserved = false
        if (operationId != null) {
          when (val reservation = allowanceManager.reserveForFeature(CreditFeature.ONLINE_OCR, operationId)) {
            is CreditReservationResult.InsufficientCredits -> {
              unifiedCredits = reservation.availableCredits
              isProcessing = false
              errorMessage =
                "Not enough credits (${reservation.availableCredits} available, ${reservation.requiredCredits} required). Open Rewards Center to earn free credits, or switch to Offline English OCR."
              return@launch
            }
            is CreditReservationResult.DuplicatePrevented -> {
              unifiedCredits = reservation.remainingCredits
              isProcessing = false
              return@launch
            }
            is CreditReservationResult.Reserved -> {
              unifiedCredits = reservation.remainingCredits
              creditReserved = true
            }
          }
        }

        runCatching {
          PhotoOcrEngine.recognizeBatch(
            context = context,
            uris = selectedUris.toList(),
            language = selectedLanguage,
            mode = ocrMode,
            isOnline = isOnline,
            filter = selectedFilter,
            adjustments = ImageAdjustments(brightness = brightness, contrast = contrast),
            rotationDegrees = rotationDegrees,
            onProgress = { cur, total, status ->
              progressCurrent = cur
              progressTotal = total
              progressStatus = status
            },
          )
        }.onSuccess { result ->
          isProcessing = false
          undoStack.clear()
          redoStack.clear()
          textFieldValue = TextFieldValue(text = result.combinedText, selection = TextRange(0))
          detectedLanguageLabel = result.detectedLanguage
          lastUsedOnline = result.usedOnline
          activeProjectId = null
          activeProjectTitle = "OCR Scan (${result.detectedLanguage})"
          hasUnsavedProjectEdits = result.combinedText.isNotBlank()
          isInResultsView = true
          if (result.combinedText.isBlank()) {
            showToastSafe(context, "No readable text found in the selected image(s).", Toast.LENGTH_LONG)
          } else {
            onOcrCompleted("Extracted text (${result.detectedLanguage}) from ${selectedUris.size} photo(s).")
          }
        }.onFailure { err ->
          isProcessing = false
          if (creditReserved && operationId != null) {
            withContext(NonCancellable) {
              runCatching { allowanceManager.refundForFeature(CreditFeature.ONLINE_OCR, operationId) }
              unifiedCredits = runCatching { allowanceManager.getUnifiedCredits() }.getOrDefault(unifiedCredits)
            }
          }
          errorMessage =
            if (creditReserved) {
              (err.message ?: "OCR failed.") + " Credits refunded to your wallet."
            } else {
              err.message ?: "OCR failed. Please try again."
            }
        }
      }
  }

  BackHandler {
    when {
      isProcessing -> {
        activeJob?.cancel()
        isProcessing = false
      }
      isInResultsView -> isInResultsView = false
      else -> onBack()
    }
  }

  var justCopiedNonce by remember { mutableIntStateOf(0) }
  var showCopiedBadge by remember { mutableStateOf(false) }
  LaunchedEffect(justCopiedNonce) {
    if (justCopiedNonce > 0) {
      showCopiedBadge = true
      delay(1200L)
      showCopiedBadge = false
    }
  }

  Scaffold(
    containerColor = Color.Transparent,
    contentWindowInsets = WindowInsets.safeDrawing,
    topBar = {
      TopAppBar(
        windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top),
        colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
        navigationIcon = {
          PocketBounceIconButton(
            onClick = {
              if (isInResultsView) isInResultsView = false else onBack()
            },
            modifier = Modifier.size(48.dp).testTag("photo_ocr_back_button"),
          ) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
          }
        },
        title = {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              text = if (isInResultsView) "OCR Results" else "Photo to Text",
              style = MaterialTheme.typography.titleLarge,
              fontWeight = FontWeight.Bold,
            )
            PocketStatusPill(
              text = if (effectiveOnline) "ONLINE" else "OFFLINE",
              containerColor =
                if (effectiveOnline) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.secondaryContainer,
              contentColor =
                if (effectiveOnline) MaterialTheme.colorScheme.onPrimaryContainer
                else MaterialTheme.colorScheme.onSecondaryContainer,
            )
          }
        },
        actions = {
          if (isInResultsView) {
            PocketBounceIconButton(
              onClick = { isInResultsView = false },
              modifier = Modifier.size(48.dp).testTag("photo_ocr_rerun_button"),
            ) {
              Icon(Icons.Rounded.Refresh, contentDescription = "Re-run OCR")
            }
          }
        },
      )
    },
  ) { innerPadding ->
    val ocrStage =
      when {
        isProcessing -> 0
        !isInResultsView -> 1
        else -> 2
      }
    AnimatedContent(
      targetState = ocrStage,
      transitionSpec = { PocketMotionSpecs.contentSwapTransform(reducedMotion) },
      modifier = Modifier.fillMaxSize().padding(innerPadding).consumeWindowInsets(innerPadding).imePadding(),
      label = "ocr_stage_transition",
    ) { stage ->
      if (stage == 0) {
        OcrProcessingView(
          current = progressCurrent,
          total = progressTotal,
          status = progressStatus,
          reducedMotion = reducedMotion,
          onCancel = {
            activeJob?.cancel()
            isProcessing = false
          },
        )
      } else if (stage == 1) {
        // STAGE 1: SETUP & IMAGE SELECTION
        Column(
          modifier =
            Modifier.fillMaxSize()
              .verticalScroll(rememberScrollState())
              .padding(horizontal = 16.dp, vertical = 12.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          // Saved OCR Projects (persistent across sessions)
          AnimatedVisibility(
            visible = savedProjects.isNotEmpty(),
            enter = PocketMotionSpecs.panelEnter(reducedMotion),
            exit = PocketMotionSpecs.panelExit(reducedMotion),
          ) {
            SketchCard(seed = 5, modifier = Modifier.fillMaxWidth()) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                      text = "Saved Text Projects",
                      style = MaterialTheme.typography.titleMedium,
                      fontWeight = FontWeight.Bold,
                    )
                  }
                  PocketStatusPill(
                    text = "${savedProjects.size}",
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                  )
                }
                savedProjects.forEach { proj ->
                  Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                    modifier =
                      Modifier.fillMaxWidth()
                        .clickable { openSavedProject(proj) }
                        .testTag("photo_ocr_project_${proj.id}"),
                  ) {
                    Row(
                      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                          text = proj.title,
                          style = MaterialTheme.typography.titleSmall,
                          fontWeight = FontWeight.SemiBold,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                        )
                        val stamp = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(proj.updatedAtMs))
                        Text(
                          text = "${proj.detectedLanguage} • ${proj.text.length} chars • $stamp",
                          style = MaterialTheme.typography.labelSmall,
                          color = MaterialTheme.colorScheme.onSurfaceVariant,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                        )
                      }
                      PocketBounceIconButton(
                        onClick = {
                          scope.launch {
                            projectRepository.deleteProject(proj.id)
                            savedProjects.removeAll { it.id == proj.id }
                            if (activeProjectId == proj.id) activeProjectId = null
                          }
                        },
                        modifier = Modifier.size(48.dp).testTag("photo_ocr_delete_project_${proj.id}"),
                      ) {
                        Icon(
                          Icons.Rounded.DeleteOutline,
                          contentDescription = "Delete project ${proj.title}",
                          tint = MaterialTheme.colorScheme.error,
                        )
                      }
                    }
                  }
                }
              }
            }
          }

          // Image Selection Card
          SketchCard(seed = 11, modifier = Modifier.fillMaxWidth()) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = "1. Select Photo(s)",
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                )
                PocketStatusPill(
                  text = "${selectedUris.size} selected",
                  containerColor =
                    if (selectedUris.isNotEmpty()) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceVariant,
                  contentColor =
                    if (selectedUris.isNotEmpty()) MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                PocketActionButton(
                  onClick = {
                    photoPickerLauncher.launch(
                      PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                  },
                  text = "Gallery",
                  idleIcon = Icons.Rounded.AddPhotoAlternate,
                  modifier = Modifier.weight(1f).testTag("photo_ocr_pick_gallery"),
                )
                PocketOutlinedActionButton(
                  onClick = { launchCamera() },
                  text = "Camera",
                  idleIcon = Icons.Rounded.CameraAlt,
                  modifier = Modifier.weight(1f).testTag("photo_ocr_take_photo"),
                )
              }

              AnimatedVisibility(
                visible = selectedUris.isNotEmpty(),
                enter = PocketMotionSpecs.panelEnter(reducedMotion),
                exit = PocketMotionSpecs.panelExit(reducedMotion),
              ) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                  itemsIndexed(selectedUris, key = { _, u -> u.toString() }) { index, uri ->
                    Box(modifier = Modifier.size(84.dp).animateItem()) {
                      AsyncImage(
                        model = uri,
                        contentDescription = "Selected photo ${index + 1}",
                        contentScale = ContentScale.Crop,
                        modifier =
                          Modifier.fillMaxSize()
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                      )
                      Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.align(Alignment.TopStart).padding(4.dp).size(20.dp),
                      ) {
                        Box(contentAlignment = Alignment.Center) {
                          Text(
                            text = "${index + 1}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimary,
                            fontWeight = FontWeight.Bold,
                          )
                        }
                      }
                      Box(
                        contentAlignment = Alignment.TopEnd,
                        modifier =
                          Modifier.align(Alignment.TopEnd)
                            .size(40.dp)
                            .clip(CircleShape)
                            .clickable { selectedUris.removeAt(index) },
                      ) {
                        Surface(
                          shape = CircleShape,
                          color = Color.Black.copy(alpha = 0.65f),
                          modifier = Modifier.padding(4.dp).size(22.dp),
                        ) {
                          Box(contentAlignment = Alignment.Center) {
                            Icon(
                              Icons.Rounded.Close,
                              contentDescription = "Remove",
                              tint = Color.White,
                              modifier = Modifier.size(14.dp),
                            )
                          }
                        }
                      }
                    }
                  }
                }
              }
            }
          }

          // Language & Hybrid Mode Card
          SketchCard(seed = 23, modifier = Modifier.fillMaxWidth()) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Text(
                text = "2. Language & OCR Mode",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
              )

              val langInteraction = remember { MutableInteractionSource() }
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                modifier =
                  Modifier.fillMaxWidth()
                    .pocketPressScale(langInteraction, reducedMotion = reducedMotion)
                    .clickable(interactionSource = langInteraction, indication = androidx.compose.material3.ripple()) {
                      showLanguageDialog = true
                    }
                    .testTag("photo_ocr_language_selector"),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                  ) {
                    Icon(Icons.Rounded.Language, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                      Text(
                        text = selectedLanguage.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                      )
                      Text(
                        text =
                          if (selectedLanguage.supportsOffline) "Works 100% Offline (On-Device)"
                          else "${selectedLanguage.nativeName} • Online Multilingual OCR",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                  }
                  Text(
                    text = "Change",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                  )
                }
              }

              // OCR Mode Chips
              Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                OcrMode.entries.forEach { mode ->
                  FilterChip(
                    selected = ocrMode == mode,
                    onClick = {
                      ocrMode = mode
                      if (mode == OcrMode.OFFLINE_ENGLISH) {
                        selectedLanguage = PhotoOcrEngine.supportedLanguages.first { it.code == "en" }
                      }
                      errorMessage = null
                    },
                    label = { Text(mode.label) },
                    leadingIcon = {
                      Icon(
                        imageVector =
                          if (mode == OcrMode.OFFLINE_ENGLISH) Icons.Rounded.OfflineBolt
                          else Icons.Rounded.Cloud,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                      )
                    },
                  )
                }
              }

              // Privacy / Mode indicator note
              Text(
                text =
                  if (!effectiveOnline) {
                    "Offline Mode: Images stay 100% on your device. Free & offline."
                  } else if (isOnline) {
                    "Online OCR: $ocrCreditCost credits per scan • $unifiedCredits credits in wallet."
                  } else {
                    "You are currently offline. Switch to Offline (English) or connect to the internet."
                  },
                style = MaterialTheme.typography.bodySmall,
                color =
                  if (effectiveOnline && !isOnline) MaterialTheme.colorScheme.error
                  else MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }

          // Optional Image Preprocessing Card
          SketchCard(seed = 37, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
              Row(
                modifier =
                  Modifier.fillMaxWidth().clickable { showPreprocessing = !showPreprocessing },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Icon(Icons.Rounded.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                  Text(
                    text = "3. Image Enhancement (Optional)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                  )
                }
                val chevronRotation by
                  animateFloatAsState(
                    targetValue = if (showPreprocessing) 180f else 0f,
                    animationSpec = tween(PocketMotionSpecs.duration(180, reducedMotion)),
                    label = "ocr_enhance_chevron",
                  )
                Icon(
                  imageVector = Icons.Rounded.ExpandMore,
                  contentDescription = "Toggle enhancement",
                  modifier = Modifier.graphicsLayer { rotationZ = chevronRotation },
                )
              }

              AnimatedVisibility(
                visible = showPreprocessing,
                enter = PocketMotionSpecs.panelEnter(reducedMotion),
                exit = PocketMotionSpecs.panelExit(reducedMotion),
              ) {
                Column {
                Spacer(Modifier.height(10.dp))
                val ocrFilters =
                  listOf(
                    ImageFilterPreset.ORIGINAL,
                    ImageFilterPreset.CLEAN_SCAN,
                    ImageFilterPreset.CLEAR_TEXT,
                    ImageFilterPreset.PURE_BW,
                    ImageFilterPreset.WHITEBOARD,
                    ImageFilterPreset.RECEIPT,
                    ImageFilterPreset.MAGIC_COLOR,
                  )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  items(ocrFilters) { filter ->
                    FilterChip(
                      selected = selectedFilter == filter,
                      onClick = { selectedFilter = filter },
                      label = { Text(filter.label) },
                    )
                  }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  Text("Rotation: $rotationDegrees°", style = MaterialTheme.typography.bodyMedium)
                  PocketOutlinedActionButton(
                    onClick = { rotationDegrees = (rotationDegrees + 90) % 360 },
                    text = "Rotate 90°",
                    idleIcon = Icons.AutoMirrored.Rounded.RotateRight,
                  )
                }
                Text("Contrast (${(contrast * 100).toInt()}%)", style = MaterialTheme.typography.labelMedium)
                Slider(value = contrast, onValueChange = { contrast = it }, valueRange = -0.5f..0.8f)
                Text("Brightness (${(brightness * 100).toInt()}%)", style = MaterialTheme.typography.labelMedium)
                Slider(value = brightness, onValueChange = { brightness = it }, valueRange = -0.5f..0.5f)
                }
              }
            }
          }

          AnimatedVisibility(
            visible = errorMessage != null,
            enter = PocketMotionSpecs.panelEnter(reducedMotion),
            exit = PocketMotionSpecs.panelExit(reducedMotion),
          ) {
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = MaterialTheme.colorScheme.errorContainer,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                  text = errorMessage.orEmpty(),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onErrorContainer,
                )
                if (effectiveOnline) {
                  TextButton(
                    onClick = {
                      ocrMode = OcrMode.OFFLINE_ENGLISH
                      selectedLanguage = PhotoOcrEngine.supportedLanguages.first { it.code == "en" }
                      errorMessage = null
                    },
                  ) {
                    Text("Switch to Offline English OCR")
                  }
                }
              }
            }
          }

          // Primary Extract Text Button
          PocketActionButton(
            onClick = { startOcrExecution() },
            enabled = selectedUris.isNotEmpty(),
            actionState = if (isProcessing) AnimatedActionState.LOADING else AnimatedActionState.IDLE,
            idleIcon = Icons.Rounded.DocumentScanner,
            text =
              if (effectiveOnline) "Extract Text (${selectedLanguage.name})"
              else "Extract Text Offline (English)",
            loadingText = "Scanning…",
            modifier = Modifier.fillMaxWidth().height(54.dp).testTag("photo_ocr_extract_button"),
          )
          Spacer(Modifier.height(16.dp))
        }
      } else {
        // STAGE 2: OCR RESULTS EDITOR
        Column(
          modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          // Metadata Row
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
              PocketStatusPill(
                text = detectedLanguageLabel.ifBlank { selectedLanguage.name },
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
              )
              PocketStatusPill(
                text = if (lastUsedOnline) "Online OCR" else "Offline OCR",
                containerColor =
                  if (lastUsedOnline) MaterialTheme.colorScheme.primaryContainer
                  else MaterialTheme.colorScheme.tertiaryContainer,
                contentColor =
                  if (lastUsedOnline) MaterialTheme.colorScheme.onPrimaryContainer
                  else MaterialTheme.colorScheme.onTertiaryContainer,
              )
              if (activeProjectId != null && !hasUnsavedProjectEdits) {
                PocketStatusPill(
                  text = "Saved",
                  containerColor = MaterialTheme.colorScheme.surfaceVariant,
                  contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            val wordCount =
              remember(extractedText) {
                extractedText.trim().split(Regex("\\s+")).count { it.isNotBlank() }
              }
            Text(
              text = "$wordCount words • ${extractedText.length} chars",
              style = PocketNumericTextStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }

          // Collapsible Original Image Preview
          AnimatedVisibility(
            visible = showImagePreview && selectedUris.isNotEmpty(),
            enter = PocketMotionSpecs.panelEnter(reducedMotion),
            exit = PocketMotionSpecs.panelExit(reducedMotion),
          ) {
            LazyRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.fillMaxWidth().height(120.dp),
            ) {
              itemsIndexed(selectedUris, key = { _, u -> u.toString() }) { idx, uri ->
                AsyncImage(
                  model = uri,
                  contentDescription = "Source photo ${idx + 1}",
                  contentScale = ContentScale.Fit,
                  modifier =
                    Modifier.height(120.dp)
                      .clip(RoundedCornerShape(8.dp))
                      .background(MaterialTheme.colorScheme.surfaceVariant),
                )
              }
            }
          }

          // Action Toolbar (Real selection, cut/copy/paste, undo/redo, find, save project)
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            PocketBounceIconButton(
              onClick = { performUndo() },
              enabled = undoStack.isNotEmpty(),
              modifier = Modifier.size(48.dp).testTag("photo_ocr_undo"),
            ) {
              Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo")
            }
            PocketBounceIconButton(
              onClick = { performRedo() },
              enabled = redoStack.isNotEmpty(),
              modifier = Modifier.size(48.dp).testTag("photo_ocr_redo"),
            ) {
              Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = "Redo")
            }
            PocketBounceIconButton(
              onClick = { performSelectAll() },
              enabled = extractedText.isNotEmpty(),
              modifier = Modifier.size(48.dp).testTag("photo_ocr_select_all"),
            ) {
              Icon(Icons.Rounded.SelectAll, contentDescription = "Select all")
            }
            PocketBounceIconButton(
              onClick = {
                performCopySelectionOrAll()
                justCopiedNonce++
              },
              enabled = extractedText.isNotEmpty(),
              modifier = Modifier.size(48.dp).testTag("photo_ocr_copy"),
            ) {
              AnimatedContent(
                targetState = showCopiedBadge,
                transitionSpec = { PocketMotionSpecs.iconMorphTransform(reducedMotion) },
                label = "ocr_copy_morph",
              ) { copied ->
                Icon(
                  if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                  contentDescription = "Copy text",
                  tint = if (copied) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                )
              }
            }
            PocketBounceIconButton(
              onClick = { performCutSelection() },
              enabled = !textFieldValue.selection.collapsed,
              modifier = Modifier.size(48.dp).testTag("photo_ocr_cut"),
            ) {
              Icon(Icons.Rounded.ContentCut, contentDescription = "Cut selected text")
            }
            PocketBounceIconButton(
              onClick = { performPasteFromClipboard() },
              modifier = Modifier.size(48.dp).testTag("photo_ocr_paste"),
            ) {
              Icon(Icons.Rounded.ContentPaste, contentDescription = "Paste")
            }
            PocketBounceIconButton(
              onClick = { performDeleteSelectionOrClear() },
              enabled = extractedText.isNotEmpty(),
              modifier = Modifier.size(48.dp).testTag("photo_ocr_delete"),
            ) {
              Icon(
                Icons.Rounded.DeleteOutline,
                contentDescription =
                  if (!textFieldValue.selection.collapsed) "Delete selection" else "Clear text",
              )
            }
            PocketBounceIconButton(
              onClick = { showFindBar = !showFindBar },
              modifier = Modifier.size(48.dp).testTag("photo_ocr_find_toggle"),
            ) {
              Icon(Icons.Rounded.Search, contentDescription = "Find text")
            }
            PocketBounceIconButton(
              onClick = { showImagePreview = !showImagePreview },
              enabled = selectedUris.isNotEmpty(),
              modifier = Modifier.size(48.dp).testTag("photo_ocr_preview_toggle"),
            ) {
              Icon(Icons.Rounded.Image, contentDescription = "Toggle original photo")
            }
            PocketBounceIconButton(
              onClick = {
                if (activeProjectId != null) {
                  saveProjectToDisk(activeProjectTitle)
                } else {
                  saveProjectTitleDraft =
                    extractedText.lineSequence().firstOrNull { it.isNotBlank() }?.take(32)?.trim()
                      ?: "OCR Note (${detectedLanguageLabel.ifBlank { selectedLanguage.name }})"
                  showSaveProjectDialog = true
                }
              },
              enabled = extractedText.isNotEmpty() && !isSavingProject,
              modifier = Modifier.size(48.dp).testTag("photo_ocr_save_project"),
            ) {
              Icon(
                Icons.Rounded.Save,
                contentDescription = "Save text project",
                tint = if (hasUnsavedProjectEdits) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
              )
            }
            PocketBounceIconButton(
              onClick = {
                val shareIntent =
                  Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, extractedText)
                  }
                context.startActivity(Intent.createChooser(shareIntent, "Share extracted text"))
              },
              enabled = extractedText.isNotBlank(),
              modifier = Modifier.size(48.dp).testTag("photo_ocr_share_text"),
            ) {
              Icon(Icons.Rounded.Share, contentDescription = "Share text")
            }
          }

          // Inline Find Bar with Real Selection Navigation
          AnimatedVisibility(
            visible = showFindBar,
            enter = PocketMotionSpecs.panelEnter(reducedMotion),
            exit = PocketMotionSpecs.panelExit(reducedMotion),
          ) {
            val matches =
              remember(extractedText, findQuery) {
                if (findQuery.isBlank()) emptyList()
                else Regex(Regex.escape(findQuery), RegexOption.IGNORE_CASE).findAll(extractedText).toList()
              }
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              OutlinedTextField(
                value = findQuery,
                onValueChange = { q ->
                  findQuery = q
                  activeMatchIndex = 0
                  if (q.isNotBlank()) {
                    Regex(Regex.escape(q), RegexOption.IGNORE_CASE).find(extractedText)?.let { first ->
                      textFieldValue =
                        textFieldValue.copy(selection = TextRange(first.range.first, first.range.last + 1))
                    }
                  }
                },
                singleLine = true,
                label = { Text("Find (${matches.size} matches)") },
                trailingIcon = {
                  PocketBounceIconButton(
                    onClick = { findQuery = ""; showFindBar = false },
                    modifier = Modifier.size(48.dp),
                  ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close find")
                  }
                },
                modifier = Modifier.weight(1f).testTag("photo_ocr_find_input"),
              )
              PocketBounceIconButton(
                enabled = matches.isNotEmpty(),
                onClick = {
                  if (matches.isNotEmpty()) {
                    val prev = (activeMatchIndex - 1 + matches.size) % matches.size
                    activeMatchIndex = prev
                    val m = matches[prev]
                    textFieldValue =
                      textFieldValue.copy(selection = TextRange(m.range.first, m.range.last + 1))
                  }
                },
                modifier = Modifier.size(48.dp),
              ) {
                Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Previous match")
              }
              PocketBounceIconButton(
                enabled = matches.isNotEmpty(),
                onClick = {
                  if (matches.isNotEmpty()) {
                    val next = (activeMatchIndex + 1) % matches.size
                    activeMatchIndex = next
                    val m = matches[next]
                    textFieldValue =
                      textFieldValue.copy(selection = TextRange(m.range.first, m.range.last + 1))
                  }
                },
                modifier = Modifier.size(48.dp),
              ) {
                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Next match")
              }
            }
          }

          // Selection count indicator when text is selected
          if (!textFieldValue.selection.collapsed) {
            val selectedCount = textFieldValue.selection.length
            Text(
              text = "$selectedCount character(s) selected",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary,
            )
          }

          // Genuine Editable Extracted Text Box
          OutlinedTextField(
            value = textFieldValue,
            onValueChange = { updateTextWithUndo(it) },
            modifier =
              Modifier.fillMaxWidth().weight(1f).testTag("photo_ocr_result_editor"),
            placeholder = { Text("Extracted text will appear here. You can edit it freely…") },
            textStyle = MaterialTheme.typography.bodyLarge,
          )

          // Export Action Row (TXT / PDF / DOCX)
          Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            PocketOutlinedActionButton(
              onClick = {
                exportFormat = OcrExportFormat.TXT
                showExportDialog = true
              },
              text = "TXT",
              idleIcon = Icons.Rounded.Description,
              enabled = extractedText.isNotBlank(),
              modifier = Modifier.weight(1f).testTag("photo_ocr_export_txt"),
            )
            PocketActionButton(
              onClick = {
                exportFormat = OcrExportFormat.PDF
                showExportDialog = true
              },
              text = "PDF",
              idleIcon = Icons.Rounded.PictureAsPdf,
              enabled = extractedText.isNotBlank(),
              modifier = Modifier.weight(1f).testTag("photo_ocr_export_pdf"),
            )
            PocketOutlinedActionButton(
              onClick = {
                exportFormat = OcrExportFormat.DOCX
                showExportDialog = true
              },
              text = "DOCX",
              idleIcon = Icons.Rounded.SaveAlt,
              enabled = extractedText.isNotBlank(),
              modifier = Modifier.weight(1f).testTag("photo_ocr_export_docx"),
            )
          }
        }
      }
    }
  }

  // Save OCR Project Dialog
  if (showSaveProjectDialog) {
    AlertDialog(
      onDismissRequest = { if (!isSavingProject) showSaveProjectDialog = false },
      title = { Text("Save OCR Text Project") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "Saves your edited text and a private copy of the photo(s) inside Pocket PDF. Original gallery images are never altered.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          OutlinedTextField(
            value = saveProjectTitleDraft,
            onValueChange = { saveProjectTitleDraft = it },
            singleLine = true,
            label = { Text("Project name") },
            modifier = Modifier.fillMaxWidth().testTag("photo_ocr_project_name_input"),
          )
        }
      },
      confirmButton = {
        PocketActionButton(
          enabled = saveProjectTitleDraft.isNotBlank() && !isSavingProject,
          text = "Save Project",
          onClick = { saveProjectToDisk(saveProjectTitleDraft) },
          modifier = Modifier.testTag("photo_ocr_confirm_save_project"),
        )
      },
      dismissButton = {
        TextButton(enabled = !isSavingProject, onClick = { showSaveProjectDialog = false }) {
          Text("Cancel")
        }
      },
    )
  }

  // Searchable Language Picker Dialog
  if (showLanguageDialog) {
    LanguagePickerDialog(
      selectedLanguage = selectedLanguage,
      recentCodes = recentLanguageCodes,
      onSelect = { lang ->
        selectedLanguage = lang
        recentLanguageCodes.remove(lang.code)
        recentLanguageCodes.add(0, lang.code)
        if (recentLanguageCodes.size > 6) recentLanguageCodes.removeAt(recentLanguageCodes.lastIndex)
        if (!lang.supportsOffline && ocrMode == OcrMode.OFFLINE_ENGLISH) {
          ocrMode = OcrMode.AUTO
        }
        errorMessage = null
        showLanguageDialog = false
      },
      onDismiss = { showLanguageDialog = false },
    )
  }

  // Online OCR Privacy Consent Dialog
  if (showOnlineConsentDialog) {
    AlertDialog(
      onDismissRequest = { showOnlineConsentDialog = false },
      title = { Text("Online Multilingual OCR") },
      text = {
        Text(
          "To recognize ${selectedLanguage.name}, your selected image(s) will be sent securely over HTTPS to our cloud service for text extraction. Pocket PDF does not store your images on any server.\n\nPrefer 100% offline? Choose Offline (English) instead."
        )
      },
      confirmButton = {
        PocketActionButton(
          onClick = {
            hasOnlineConsent = true
            showOnlineConsentDialog = false
            startOcrExecution()
          },
          text = "Continue Online",
        )
      },
      dismissButton = {
        TextButton(onClick = { showOnlineConsentDialog = false }) {
          Text("Cancel")
        }
      },
    )
  }

  // Export Preview & Save Dialog
  if (showExportDialog) {
    AlertDialog(
      onDismissRequest = { if (!isExporting) showExportDialog = false },
      title = { Text("Export as ${exportFormat.label}") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
            value = exportFileName,
            onValueChange = { exportFileName = it },
            singleLine = true,
            label = { Text("File name") },
            suffix = { Text(".${exportFormat.ext}") },
            modifier = Modifier.fillMaxWidth().testTag("photo_ocr_export_filename_input"),
          )
          Text(
            text = "Preview:",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
          )
          Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.fillMaxWidth().heightIn(max = 120.dp),
          ) {
            Text(
              text = extractedText.take(300) + if (extractedText.length > 300) "…" else "",
              modifier = Modifier.padding(10.dp),
              style = MaterialTheme.typography.bodySmall,
              maxLines = 6,
              overflow = TextOverflow.Ellipsis,
            )
          }
          if (isExporting) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
          }
        }
      },
      confirmButton = {
        PocketActionButton(
          enabled = !isExporting && exportFileName.isNotBlank(),
          actionState = if (isExporting) AnimatedActionState.LOADING else AnimatedActionState.IDLE,
          text = "Save to Device",
          loadingText = "Saving...",
          idleIcon = Icons.Rounded.SaveAlt,
          onClick = {
            createDocumentLauncher.launch("${exportFileName.trim()}.${exportFormat.ext}")
          },
          modifier = Modifier.testTag("photo_ocr_export_save_device"),
        )
      },
      dismissButton = {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          TextButton(
            enabled = !isExporting && exportFileName.isNotBlank(),
            onClick = {
              scope.launch {
                isExporting = true
                runCatching {
                  val sharedDir = File(context.cacheDir, "shared").apply { if (!exists()) mkdirs() }
                  val outFile = File(sharedDir, "${exportFileName.trim()}.${exportFormat.ext}")
                  when (exportFormat) {
                    OcrExportFormat.TXT -> PhotoOcrEngine.exportToTxt(extractedText, outFile)
                    OcrExportFormat.PDF -> {
                      PhotoOcrEngine.exportToUnicodePdf(extractedText, outFile, context)
                      onSaveExportedPdfToHistory(outFile, "${exportFileName.trim()}.pdf")
                    }
                    OcrExportFormat.DOCX -> PhotoOcrEngine.exportToUnicodeDocx(extractedText, outFile)
                  }
                  val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
                  val shareIntent =
                    Intent(Intent.ACTION_SEND).apply {
                      type = exportFormat.mime
                      putExtra(Intent.EXTRA_STREAM, uri)
                      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                  context.startActivity(Intent.createChooser(shareIntent, "Share ${exportFormat.label}"))
                  onExportCompleted("${exportFileName.trim()}.${exportFormat.ext}")
                }.onFailure {
                  showToastSafe(context, "Share failed: ${it.message}", Toast.LENGTH_LONG)
                }
                isExporting = false
                showExportDialog = false
              }
            },
          ) {
            Text("Share")
          }
          TextButton(enabled = !isExporting, onClick = { showExportDialog = false }) {
            Text("Cancel")
          }
        }
      },
    )
  }
}

@Composable
private fun OcrProcessingView(
  current: Int,
  total: Int,
  status: String,
  reducedMotion: Boolean,
  onCancel: () -> Unit,
) {
  val rawProgress = if (total > 0) (current.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
  val animatedProgress by
    animateFloatAsState(
      targetValue = rawProgress,
      animationSpec = tween(PocketMotionSpecs.duration(220, reducedMotion)),
      label = "ocr_progress",
    )

  Column(
    modifier = Modifier.fillMaxSize().padding(32.dp),
    verticalArrangement = Arrangement.Center,
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    CircularProgressIndicator(modifier = Modifier.size(56.dp))
    Spacer(Modifier.height(16.dp))
    AiScanSweepBar(
      isActive = true,
      label = status.ifBlank { "Scanning & extracting text…" },
      modifier = Modifier.fillMaxWidth(0.85f),
    )
    if (total > 0) {
      Spacer(Modifier.height(12.dp))
      LinearProgressIndicator(
        progress = { animatedProgress },
        modifier = Modifier.fillMaxWidth(0.75f),
      )
      Spacer(Modifier.height(4.dp))
      Text(
        text = "$current of $total photo(s)",
        style = PocketNumericTextStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    Spacer(Modifier.height(20.dp))
    PocketOutlinedActionButton(
      onClick = onCancel,
      text = "Cancel",
      idleIcon = Icons.Rounded.Close,
    )
  }
}

@Composable
private fun LanguagePickerDialog(
  selectedLanguage: OcrLanguage,
  recentCodes: List<String>,
  onSelect: (OcrLanguage) -> Unit,
  onDismiss: () -> Unit,
) {
  var query by remember { mutableStateOf("") }
  val filtered =
    remember(query) {
      if (query.isBlank()) PhotoOcrEngine.supportedLanguages
      else {
        val q = query.trim().lowercase()
        PhotoOcrEngine.supportedLanguages.filter {
          it.name.lowercase().contains(q) ||
            it.nativeName.lowercase().contains(q) ||
            it.code.lowercase().contains(q)
        }
      }
    }
  val recents =
    remember(recentCodes) {
      recentCodes.mapNotNull { code -> PhotoOcrEngine.supportedLanguages.firstOrNull { it.code == code } }
    }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Select OCR Language") },
    text = {
      Column(modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp)) {
        OutlinedTextField(
          value = query,
          onValueChange = { query = it },
          singleLine = true,
          placeholder = { Text("Search language (e.g. Bengali, Arabic)…") },
          leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
          modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        if (query.isBlank() && recents.isNotEmpty()) {
          Text("Recent", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
          LazyRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            contentPadding = PaddingValues(vertical = 4.dp),
          ) {
            items(recents) { lang ->
              FilterChip(
                selected = lang.code == selectedLanguage.code,
                onClick = { onSelect(lang) },
                label = { Text(lang.name) },
              )
            }
          }
          HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
        }
        LazyColumn(modifier = Modifier.weight(1f)) {
          items(filtered, key = { it.code }) { lang ->
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .clickable { onSelect(lang) }
                  .padding(vertical = 10.dp, horizontal = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = lang.name,
                  style = MaterialTheme.typography.bodyLarge,
                  fontWeight = if (lang.code == selectedLanguage.code) FontWeight.Bold else FontWeight.Normal,
                )
                if (lang.nativeName != lang.name) {
                  Text(
                    text = lang.nativeName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(
                  shape = RoundedCornerShape(6.dp),
                  color =
                    if (lang.supportsOffline) MaterialTheme.colorScheme.secondaryContainer
                    else MaterialTheme.colorScheme.primaryContainer,
                ) {
                  Text(
                    text = if (lang.supportsOffline) "Offline" else "Online",
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    style = MaterialTheme.typography.labelSmall,
                  )
                }
                if (lang.code == selectedLanguage.code) {
                  Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary)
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

private fun copyToClipboard(context: Context, text: String) {
  val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
  clipboard.setPrimaryClip(ClipData.newPlainText("OCR Text", text))
}

private fun readFromClipboard(context: Context): String? {
  val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return null
  val clip = clipboard.primaryClip ?: return null
  if (clip.itemCount <= 0) return null
  return clip.getItemAt(0).coerceToText(context)?.toString()
}

private fun showToastSafe(context: Context, message: String, duration: Int = Toast.LENGTH_SHORT) {
  if (Looper.myLooper() == Looper.getMainLooper()) {
    Toast.makeText(context, message, duration).show()
  } else {
    Handler(Looper.getMainLooper()).post {
      Toast.makeText(context, message, duration).show()
    }
  }
}
