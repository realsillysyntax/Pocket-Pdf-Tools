package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import com.example.security.PdfPasswordPolicy
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.RotateLeft
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.CropFree
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.core.content.FileProvider
import com.example.pdf.CompressionQuality
import com.example.pdf.EditablePdfImage
import com.example.pdf.ImageAdjustments
import com.example.pdf.ImageCropRect
import com.example.pdf.ImageFilterPreset
import com.example.pdf.ImagePdfLayoutMath
import com.example.pdf.ImageScaleMode
import com.example.pdf.ImageToPdfProcessor
import com.example.pdf.ImageToPdfSettings
import com.example.pdf.PdfOrientationOption
import com.example.pdf.PdfPageSizeOption
import com.example.perf.PocketDateFormatters
import com.example.ui.components.PocketEmptyStateCard
import com.example.ui.components.PocketStatusPill
import com.example.ui.theme.PocketActionButton
import com.example.ui.theme.PocketBounceIconButton
import com.example.ui.theme.PocketMotionSpecs
import com.example.ui.theme.PocketNumericTextStyle
import com.example.ui.theme.PocketOutlinedActionButton
import com.example.ui.theme.pocketPressScale
import com.example.ui.theme.rememberPrefersReducedMotion
import java.io.File
import java.util.UUID
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class StudioStage {
  SELECTION,
  EDITOR,
  PAGES,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImageToPdfStudioScreen(
  onBack: () -> Unit,
  onConvertToPdf: (List<EditablePdfImage>, ImageToPdfSettings) -> Unit,
  initialImages: List<EditablePdfImage> = emptyList(),
  initialSettings: ImageToPdfSettings? = null,
  editingProjectId: String? = null,
  onSaveToExistingPdf: ((List<EditablePdfImage>, ImageToPdfSettings, String) -> Unit)? = null,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val reducedMotion = rememberPrefersReducedMotion()

  var stage by remember {
    mutableStateOf(if (initialImages.isNotEmpty()) StudioStage.PAGES else StudioStage.SELECTION)
  }
  val images = remember {
    mutableStateListOf<EditablePdfImage>().apply { addAll(initialImages) }
  }
  var activeEditIndex by remember { mutableIntStateOf(0) }
  var showAdjustPanel by remember { mutableStateOf(false) }
  var cropTargetIndex by remember { mutableStateOf<Int?>(null) }
  var pendingDeleteIndex by remember { mutableStateOf<Int?>(null) }

  // Processing progress overlay when tapping DONE
  var isProcessingDone by remember { mutableStateOf(false) }
  var processingStep by remember { mutableIntStateOf(0) }

  // Convert settings bottom sheet & Live PDF preview dialog
  var showConvertSheet by remember { mutableStateOf(false) }
  var showPreviewDialog by remember { mutableStateOf(false) }

  val defaultName = remember {
    val stamp = PocketDateFormatters.formatFileStamp()
    "Image to PDF $stamp"
  }
  var pdfFileName by remember { mutableStateOf(initialSettings?.fileName ?: defaultName) }
  var passwordEnabled by remember { mutableStateOf(initialSettings?.passwordEnabled ?: false) }
  var passwordText by remember { mutableStateOf(initialSettings?.password ?: "") }
  var whiteMargins by remember { mutableStateOf(initialSettings?.whiteMargins ?: true) }
  var compression by remember { mutableStateOf(initialSettings?.compression ?: CompressionQuality.MEDIUM) }
  var pageSize by remember { mutableStateOf(initialSettings?.pageSize ?: PdfPageSizeOption.A4) }
  var orientation by remember { mutableStateOf(initialSettings?.orientation ?: PdfOrientationOption.AUTO) }
  var scaleMode by remember { mutableStateOf(initialSettings?.scaleMode ?: ImageScaleMode.FIT) }

  var appliedInitialProjectKey by remember { mutableStateOf<String?>(null) }
  LaunchedEffect(editingProjectId, initialImages, initialSettings) {
    if (editingProjectId != null && appliedInitialProjectKey != editingProjectId && initialImages.isNotEmpty()) {
      appliedInitialProjectKey = editingProjectId
      images.clear()
      images.addAll(initialImages)
      initialSettings?.let { s ->
        pdfFileName = s.fileName
        passwordEnabled = s.passwordEnabled
        passwordText = s.password
        whiteMargins = s.whiteMargins
        compression = s.compression
        pageSize = s.pageSize
        orientation = s.orientation
        scaleMode = s.scaleMode
      }
      stage = StudioStage.PAGES
    }
  }

  var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
  var pendingInsertIndex by remember { mutableIntStateOf(-1) }
  var pendingReplaceIndex by remember { mutableIntStateOf(-1) }

  fun insertUrisAt(uris: List<Uri>, insertIndex: Int) {
    if (uris.isEmpty()) return
    val baseIdx = images.size
    val mapped =
      uris.mapIndexed { offset, uri ->
        val name = ImageToPdfProcessor.resolveImageDisplayName(context, uri, baseIdx + offset)
        EditablePdfImage(
          id = UUID.randomUUID().toString(),
          uri = uri,
          displayName = name,
        )
      }
    val safeIndex =
      if (insertIndex in 0..images.size) insertIndex else images.size
    images.addAll(safeIndex, mapped)
  }

  val galleryPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(30)) { uris ->
      val idx = pendingInsertIndex
      pendingInsertIndex = -1
      if (uris.isNotEmpty()) insertUrisAt(uris, idx)
    }

  val replaceImageLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      val idx = pendingReplaceIndex
      pendingReplaceIndex = -1
      if (uri != null && idx in images.indices) {
        val name = ImageToPdfProcessor.resolveImageDisplayName(context, uri, idx)
        images[idx] =
          EditablePdfImage(
            id = UUID.randomUUID().toString(),
            uri = uri,
            displayName = name,
          )
      }
    }

  val cameraLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
      val uri = pendingCameraUri
      pendingCameraUri = null
      if (success && uri != null) insertUrisAt(listOf(uri), images.size)
    }

  fun launchCameraCapture() {
    val dir = File(context.cacheDir, "studio_scans").apply { mkdirs() }
    val file = File(dir, "capture_${System.currentTimeMillis()}.jpg")
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    pendingCameraUri = uri
    runCatching { cameraLauncher.launch(uri) }.onFailure { pendingCameraUri = null }
  }

  fun launchGalleryPicker(insertAtIndex: Int = images.size) {
    pendingInsertIndex = insertAtIndex
    galleryPickerLauncher.launch(
      PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
    )
  }

  fun launchReplaceImage(targetIndex: Int) {
    pendingReplaceIndex = targetIndex
    replaceImageLauncher.launch(
      PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
    )
  }

  fun buildCurrentSettings(overrideName: String? = null): ImageToPdfSettings =
    ImageToPdfSettings(
      fileName = (overrideName ?: pdfFileName).ifBlank { defaultName },
      passwordEnabled = passwordEnabled,
      password = passwordText,
      whiteMargins = whiteMargins,
      compression = compression,
      pageSize = pageSize,
      orientation = orientation,
      scaleMode = scaleMode,
    )

  BackHandler {
    when (stage) {
      StudioStage.SELECTION -> onBack()
      StudioStage.EDITOR -> stage = StudioStage.SELECTION
      StudioStage.PAGES -> if (editingProjectId != null) onBack() else stage = StudioStage.EDITOR
    }
  }

  AnimatedContent(
    targetState = stage,
    transitionSpec = { PocketMotionSpecs.contentSwapTransform(reducedMotion) },
    label = "image_studio_stage",
  ) { currentStage ->
    when (currentStage) {
      StudioStage.SELECTION -> {
        SelectionStageScreen(
          images = images,
          onBack = onBack,
          onLaunchCamera = ::launchCameraCapture,
          onLaunchGallery = { launchGalleryPicker(images.size) },
          onRemoveImage = { idx -> if (idx in images.indices) images.removeAt(idx) },
          onImport = {
            if (images.isNotEmpty()) {
              activeEditIndex = 0
              showAdjustPanel = false
              stage = StudioStage.EDITOR
            }
          },
        )
      }

      StudioStage.EDITOR -> {
        val safeIdx = activeEditIndex.coerceIn(0, (images.size - 1).coerceAtLeast(0))
        val activeItem = images.getOrNull(safeIdx)
        if (activeItem == null) {
          stage = StudioStage.SELECTION
        } else {
          EditorStageScreen(
            item = activeItem,
            index = safeIdx,
            total = images.size,
            showAdjustPanel = showAdjustPanel,
            isProcessing = isProcessingDone,
            processingStep = processingStep,
            onBack = { stage = StudioStage.SELECTION },
            onDeleteCurrent = { pendingDeleteIndex = safeIdx },
            onPrev = { if (safeIdx > 0) activeEditIndex = safeIdx - 1 },
            onNext = { if (safeIdx < images.lastIndex) activeEditIndex = safeIdx + 1 },
            onUpdateItem = { updated -> images[safeIdx] = updated },
            onOpenCrop = { cropTargetIndex = safeIdx },
            onToggleAdjust = { showAdjustPanel = !showAdjustPanel },
            onDone = {
              if (!isProcessingDone) {
                scope.launch {
                  isProcessingDone = true
                  for (i in images.indices) {
                    processingStep = i + 1
                    delay(60)
                  }
                  isProcessingDone = false
                  stage = StudioStage.PAGES
                }
              }
            },
          )
        }
      }

      StudioStage.PAGES -> {
        PagesStageScreen(
          title = pdfFileName,
          images = images,
          isReeditingProject = editingProjectId != null,
          onBack = { if (editingProjectId != null) onBack() else stage = StudioStage.EDITOR },
          onEditPage = { idx ->
            activeEditIndex = idx
            showAdjustPanel = false
            stage = StudioStage.EDITOR
          },
          onRotatePage = { idx ->
            if (idx in images.indices) {
              val cur = images[idx]
              images[idx] = cur.copy(rotationDegrees = (cur.rotationDegrees + 90) % 360)
            }
          },
          onCropPage = { idx -> cropTargetIndex = idx },
          onDuplicatePage = { idx ->
            if (idx in images.indices) {
              val cur = images[idx]
              images.add(idx + 1, cur.copy(id = UUID.randomUUID().toString()))
            }
          },
          onReplacePage = { idx -> launchReplaceImage(idx) },
          onInsertImagesAt = { insertIdx -> launchGalleryPicker(insertIdx) },
          onMovePage = { fromIdx, toIdx ->
            if (fromIdx in images.indices && toIdx in images.indices && fromIdx != toIdx) {
              val moved = images.removeAt(fromIdx)
              images.add(toIdx, moved)
            }
          },
          onRequestDeletePage = { idx -> pendingDeleteIndex = idx },
          onAddMoreImages = { launchGalleryPicker(images.size) },
          onConvertClick = { showConvertSheet = true },
        )
      }
    }
  }

  cropTargetIndex?.let { idx ->
    val target = images.getOrNull(idx)
    if (target != null) {
      ImageStudioCropDialog(
        item = target,
        onApplyCrop = { nextCropRect ->
          images[idx] = target.copy(cropRect = nextCropRect)
          cropTargetIndex = null
        },
        onDismiss = { cropTargetIndex = null },
      )
    } else {
      cropTargetIndex = null
    }
  }

  pendingDeleteIndex?.let { idx ->
    val target = images.getOrNull(idx)
    if (target != null) {
      AlertDialog(
        onDismissRequest = { pendingDeleteIndex = null },
        modifier = Modifier.testTag("studio_delete_confirm_dialog"),
        title = { Text("Remove Page ${idx + 1}?", fontWeight = FontWeight.Bold) },
        text = { Text("Remove \"${target.displayName}\" from this PDF project?") },
        confirmButton = {
          PocketActionButton(
            onClick = {
              pendingDeleteIndex = null
              if (idx in images.indices) {
                images.removeAt(idx)
                if (images.isEmpty()) {
                  stage = StudioStage.SELECTION
                } else {
                  activeEditIndex = activeEditIndex.coerceAtMost(images.lastIndex)
                }
              }
            },
            text = "Remove",
            modifier = Modifier.testTag("page_delete_confirm_button"),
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

  if (showConvertSheet && images.isNotEmpty()) {
    ModalBottomSheet(
      onDismissRequest = { showConvertSheet = false },
      modifier = Modifier.testTag("convert_settings_sheet"),
    ) {
      ConvertSettingsSheetContent(
        fileName = pdfFileName,
        onFileNameChange = { pdfFileName = it },
        passwordEnabled = passwordEnabled,
        onPasswordEnabledChange = { passwordEnabled = it },
        password = passwordText,
        onPasswordChange = { passwordText = it },
        whiteMargins = whiteMargins,
        onWhiteMarginsChange = { whiteMargins = it },
        compression = compression,
        onCompressionChange = { compression = it },
        pageSize = pageSize,
        onPageSizeChange = { pageSize = it },
        orientation = orientation,
        onOrientationChange = { orientation = it },
        scaleMode = scaleMode,
        onScaleModeChange = { scaleMode = it },
        canUpdateExisting = editingProjectId != null && onSaveToExistingPdf != null,
        onPreview = {
          showConvertSheet = false
          showPreviewDialog = true
        },
        onUpdateExisting = {
          val pid = editingProjectId ?: return@ConvertSettingsSheetContent
          val settings = buildCurrentSettings()
          showConvertSheet = false
          onSaveToExistingPdf?.invoke(images.toList(), settings, pid)
        },
        onConvert = {
          val copyName =
            if (editingProjectId != null && pdfFileName.trim() == initialSettings?.fileName?.trim()) {
              "${pdfFileName.trim()} Copy"
            } else {
              pdfFileName
            }
          val settings = buildCurrentSettings(copyName)
          showConvertSheet = false
          onConvertToPdf(images.toList(), settings)
        },
      )
    }
  }

  if (showPreviewDialog && images.isNotEmpty()) {
    PdfPreviewDialog(
      images = images,
      whiteMargins = whiteMargins,
      pageSize = pageSize,
      orientation = orientation,
      scaleMode = scaleMode,
      canUpdateExisting = editingProjectId != null && onSaveToExistingPdf != null,
      onBackToSettings = {
        showPreviewDialog = false
        showConvertSheet = true
      },
      onUpdateExisting = {
        val pid = editingProjectId ?: return@PdfPreviewDialog
        val settings = buildCurrentSettings()
        showPreviewDialog = false
        onSaveToExistingPdf?.invoke(images.toList(), settings, pid)
      },
      onConvertNow = {
        val settings = buildCurrentSettings()
        showPreviewDialog = false
        onConvertToPdf(images.toList(), settings)
      },
      onDismiss = { showPreviewDialog = false },
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SelectionStageScreen(
  images: List<EditablePdfImage>,
  onBack: () -> Unit,
  onLaunchCamera: () -> Unit,
  onLaunchGallery: () -> Unit,
  onRemoveImage: (Int) -> Unit,
  onImport: () -> Unit,
) {
  Scaffold(
    containerColor = Color.Transparent,
    contentWindowInsets = WindowInsets.safeDrawing,
    topBar = {
      TopAppBar(
        windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top),
        colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
        title = { Text("Image Selection", fontWeight = FontWeight.Bold) },
        navigationIcon = {
          PocketBounceIconButton(
            onClick = onBack,
            modifier = Modifier.size(48.dp).testTag("studio_back_button"),
          ) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
          }
        },
        actions = {
          TextButton(
            onClick = onLaunchGallery,
            modifier = Modifier.testTag("studio_add_gallery_top"),
          ) {
            Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text("Gallery")
          }
        },
      )
    },
    bottomBar = {
      Surface(
        tonalElevation = 6.dp,
        shadowElevation = 8.dp,
        color = MaterialTheme.colorScheme.surface,
      ) {
        Column(
          modifier =
            Modifier.fillMaxWidth()
              .windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
              )
              .padding(horizontal = 12.dp, vertical = 10.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          if (images.isNotEmpty()) {
            LazyRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              itemsIndexed(images, key = { _, item -> item.id }) { idx, item ->
                Box(modifier = Modifier.size(64.dp).animateItem()) {
                  ImageThumb(
                    item = item,
                    maxDim = 180,
                    modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(10.dp)),
                  )
                  Box(
                    contentAlignment = Alignment.TopEnd,
                    modifier =
                      Modifier.align(Alignment.TopEnd)
                        .size(36.dp)
                        .clip(CircleShape)
                        .clickable { onRemoveImage(idx) },
                  ) {
                    Surface(
                      shape = CircleShape,
                      color = MaterialTheme.colorScheme.surfaceVariant,
                      modifier = Modifier.padding(2.dp).size(22.dp),
                    ) {
                      Box(contentAlignment = Alignment.Center) {
                        Icon(
                          Icons.Rounded.Close,
                          contentDescription = "Remove image",
                          modifier = Modifier.size(14.dp),
                        )
                      }
                    }
                  }
                }
              }
            }
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = if (images.isEmpty()) "Tap Gallery or Camera to pick images" else "${images.size} selected",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.SemiBold,
            )
            PocketActionButton(
              onClick = onImport,
              enabled = images.isNotEmpty(),
              text = "IMPORT (${images.size})",
              shape = RoundedCornerShape(24.dp),
              modifier = Modifier.testTag("studio_import_button"),
            )
          }
        }
      }
    },
  ) { innerPadding ->
    LazyVerticalGrid(
      columns = GridCells.Fixed(3),
      contentPadding = PaddingValues(12.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier.fillMaxSize().padding(innerPadding).consumeWindowInsets(innerPadding),
    ) {
      item {
        val camInteraction = remember { MutableInteractionSource() }
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.primaryContainer,
          modifier =
            Modifier.aspectRatio(1f)
              .pocketPressScale(camInteraction, pressedScale = 0.94f)
              .clip(RoundedCornerShape(14.dp))
              .clickable(interactionSource = camInteraction, indication = ripple(), onClick = onLaunchCamera)
              .testTag("studio_camera_tile"),
        ) {
          Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Icon(
              Icons.Rounded.CameraAlt,
              contentDescription = "Take Photo",
              tint = MaterialTheme.colorScheme.onPrimaryContainer,
              modifier = Modifier.size(34.dp),
            )
            Spacer(Modifier.height(4.dp))
            Text("Camera", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
          }
        }
      }

      item {
        val galleryInteraction = remember { MutableInteractionSource() }
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.secondaryContainer,
          modifier =
            Modifier.aspectRatio(1f)
              .pocketPressScale(galleryInteraction, pressedScale = 0.94f)
              .clip(RoundedCornerShape(14.dp))
              .clickable(interactionSource = galleryInteraction, indication = ripple(), onClick = onLaunchGallery)
              .testTag("studio_gallery_tile"),
        ) {
          Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Icon(
              Icons.Rounded.AddPhotoAlternate,
              contentDescription = "Pick Photos from Albums",
              tint = MaterialTheme.colorScheme.onSecondaryContainer,
              modifier = Modifier.size(34.dp),
            )
            Spacer(Modifier.height(4.dp))
            Text("Albums", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
          }
        }
      }

      itemsIndexed(images, key = { _, item -> item.id }) { idx, item ->
        Box(
          modifier =
            Modifier.aspectRatio(1f)
              .animateItem()
              .clip(RoundedCornerShape(14.dp))
              .border(2.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(14.dp))
        ) {
          ImageThumb(
            item = item,
            maxDim = 320,
            modifier = Modifier.fillMaxSize(),
          )
          Surface(
            shape = RoundedCornerShape(bottomStart = 10.dp),
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.align(Alignment.TopEnd),
          ) {
            Text(
              text = "${idx + 1}",
              color = MaterialTheme.colorScheme.onPrimary,
              style = PocketNumericTextStyle.copy(fontSize = MaterialTheme.typography.labelMedium.fontSize),
              modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
            )
          }
        }
      }

      if (images.isEmpty()) {
        item(span = { GridItemSpan(3) }) {
          PocketEmptyStateCard(
            icon = Icons.Rounded.AddPhotoAlternate,
            title = "Pick or Capture Photos",
            subtitle = "Select one or more photos from Albums or take fresh document photos with Camera to crop, enhance, and bundle into a PDF.",
            primaryCtaText = "Pick from Albums",
            primaryCtaIcon = Icons.Rounded.AddPhotoAlternate,
            onPrimaryCta = onLaunchGallery,
            secondaryCtaText = "Camera",
            secondaryCtaIcon = Icons.Rounded.CameraAlt,
            onSecondaryCta = onLaunchCamera,
            modifier = Modifier.padding(top = 6.dp),
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditorStageScreen(
  item: EditablePdfImage,
  index: Int,
  total: Int,
  showAdjustPanel: Boolean,
  isProcessing: Boolean,
  processingStep: Int,
  onBack: () -> Unit,
  onDeleteCurrent: () -> Unit,
  onPrev: () -> Unit,
  onNext: () -> Unit,
  onUpdateItem: (EditablePdfImage) -> Unit,
  onOpenCrop: () -> Unit,
  onToggleAdjust: () -> Unit,
  onDone: () -> Unit,
) {
  val context = LocalContext.current
  val reducedMotion = rememberPrefersReducedMotion()
  var orientedPreviewBitmap by remember(item.id) { mutableStateOf<Bitmap?>(null) }
  var thumbBitmap by remember(item.uri, item.rotationDegrees, item.cropRect) { mutableStateOf<Bitmap?>(null) }
  var showBeforeOriginal by remember(item.id) { mutableStateOf(false) }

  // Rotate & crop bitmap directly BEFORE layout so 90°/270° rotated images expand to fill container cleanly!
  LaunchedEffect(item.uri, item.rotationDegrees, item.cropRect) {
    orientedPreviewBitmap =
      ImageToPdfProcessor.renderEditedBitmap(
        context = context,
        item = item,
        maxDimensionPx = 1280,
        applyColorEffects = false,
        flattenTransparentOnWhite = true,
      )
    thumbBitmap =
      ImageToPdfProcessor.renderEditedBitmap(
        context = context,
        item = item,
        maxDimensionPx = 140,
        applyColorEffects = false,
        flattenTransparentOnWhite = true,
      )
  }

  val liveColorFilter =
    remember(item.filter, item.adjustments, showBeforeOriginal) {
      if (showBeforeOriginal) {
        null
      } else {
        val cm = ImageToPdfProcessor.buildCombinedColorMatrix(item.filter, item.adjustments)
        ColorFilter.colorMatrix(ColorMatrix(cm.array))
      }
    }

  Scaffold(
    containerColor = Color.Transparent,
    contentWindowInsets = WindowInsets.safeDrawing,
    topBar = {
      TopAppBar(
        windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top),
        colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
        title = {
          Text(
            text = item.displayName,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
          )
        },
        navigationIcon = {
          PocketBounceIconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
          }
        },
        actions = {
          PocketBounceIconButton(
            onClick = { showBeforeOriginal = !showBeforeOriginal },
            modifier = Modifier.size(48.dp).testTag("editor_compare_toggle"),
          ) {
            Icon(
              Icons.Rounded.Compare,
              contentDescription = if (showBeforeOriginal) "Showing Original" else "Compare Before/After",
              tint = if (showBeforeOriginal) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            )
          }
          PocketBounceIconButton(
            onClick = {
              showBeforeOriginal = false
              onUpdateItem(
                item.copy(
                  filter = ImageFilterPreset.ORIGINAL,
                  rotationDegrees = 0,
                  adjustments = ImageAdjustments(),
                  cropRect = ImageCropRect(),
                )
              )
            },
            modifier = Modifier.size(48.dp).testTag("editor_reset_all"),
          ) {
            Icon(Icons.Rounded.RestartAlt, contentDescription = "Reset filter, crop, and adjustments")
          }
          PocketBounceIconButton(onClick = onDeleteCurrent, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Rounded.Delete, contentDescription = "Delete image")
          }
        },
      )
    },
  ) { innerPadding ->
    Box(modifier = Modifier.fillMaxSize().padding(innerPadding).consumeWindowInsets(innerPadding)) {
      Column(modifier = Modifier.fillMaxSize()) {
        Box(
          modifier =
            Modifier.weight(1f)
              .fillMaxWidth()
              .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
              .padding(12.dp),
          contentAlignment = Alignment.Center,
        ) {
          AnimatedContent(
            targetState = Pair(item.id, orientedPreviewBitmap),
            transitionSpec = { PocketMotionSpecs.contentSwapTransform(reducedMotion) },
            label = "editor_preview_page_swap",
          ) { (_, bmp) ->
            if (bmp != null) {
              Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = item.displayName,
                colorFilter = liveColorFilter,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
              )
            }
          }

          androidx.compose.animation.AnimatedVisibility(
            visible = showBeforeOriginal,
            enter = fadeIn(tween(PocketMotionSpecs.duration(160, reducedMotion))) + scaleIn(initialScale = 0.9f),
            exit = fadeOut(tween(PocketMotionSpecs.duration(120, reducedMotion))) + scaleOut(targetScale = 0.9f),
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 6.dp),
          ) {
            Surface(
              shape = RoundedCornerShape(16.dp),
              color = Color.Black.copy(alpha = 0.72f),
            ) {
              Text(
                text = "BEFORE (Original)",
                color = Color.White,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
              )
            }
          }

          if (total > 1) {
            Surface(
              shape = RoundedCornerShape(24.dp),
              color = Color.Black.copy(alpha = 0.68f),
              modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 4.dp),
              ) {
                PocketBounceIconButton(
                  onClick = onPrev,
                  enabled = index > 0,
                  modifier = Modifier.size(48.dp).testTag("editor_prev_image"),
                ) {
                  Icon(
                    Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = "Previous image",
                    tint = Color.White,
                  )
                }
                Text(
                  text = "${index + 1}/$total",
                  color = Color.White,
                  style = PocketNumericTextStyle.copy(fontSize = MaterialTheme.typography.labelLarge.fontSize),
                  modifier = Modifier.padding(horizontal = 6.dp),
                )
                PocketBounceIconButton(
                  onClick = onNext,
                  enabled = index < total - 1,
                  modifier = Modifier.size(48.dp).testTag("editor_next_image"),
                ) {
                  Icon(
                    Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = "Next image",
                    tint = Color.White,
                  )
                }
              }
            }
          }
        }

        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 4.dp) {
          Column(
            modifier =
              Modifier.fillMaxWidth()
                .windowInsetsPadding(
                  WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
                )
                .padding(vertical = 8.dp)
          ) {
            AnimatedContent(
              targetState = showAdjustPanel,
              transitionSpec = { PocketMotionSpecs.contentSwapTransform(reducedMotion) },
              label = "editor_bottom_panel_swap",
            ) { adjusting ->
              if (adjusting) {
                AdjustSlidersPanel(
                  adjustments = item.adjustments,
                  onChange = { onUpdateItem(item.copy(adjustments = it)) },
                  onReset = { onUpdateItem(item.copy(adjustments = ImageAdjustments())) },
                )
              } else {
                LazyRow(
                  contentPadding = PaddingValues(horizontal = 12.dp),
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                  modifier = Modifier.fillMaxWidth().testTag("editor_filter_carousel"),
                ) {
                  items(ImageFilterPreset.entries) { preset ->
                    val selected = item.filter == preset
                    val filterInteraction = remember { MutableInteractionSource() }
                    val filterColorFilter =
                      remember(preset) {
                        val cm = ImageToPdfProcessor.buildCombinedColorMatrix(preset, ImageAdjustments())
                        ColorFilter.colorMatrix(ColorMatrix(cm.array))
                      }
                    val borderColor by
                      animateColorAsState(
                        targetValue =
                          if (selected) MaterialTheme.colorScheme.primary
                          else MaterialTheme.colorScheme.outlineVariant,
                        animationSpec = tween(PocketMotionSpecs.duration(160, reducedMotion)),
                        label = "filter_border_${preset.name}",
                      )
                    Column(
                      horizontalAlignment = Alignment.CenterHorizontally,
                      modifier =
                        Modifier.width(68.dp)
                          .pocketPressScale(filterInteraction, pressedScale = 0.93f, reducedMotion = reducedMotion)
                          .clip(RoundedCornerShape(10.dp))
                          .border(
                            width = if (selected) 2.5.dp else 1.dp,
                            color = borderColor,
                            shape = RoundedCornerShape(10.dp),
                          )
                          .clickable(interactionSource = filterInteraction, indication = ripple()) {
                            onUpdateItem(item.copy(filter = preset))
                          }
                          .testTag("filter_${preset.name.lowercase()}"),
                    ) {
                      Box(
                        modifier = Modifier.fillMaxWidth().height(56.dp).background(Color.White),
                        contentAlignment = Alignment.Center,
                      ) {
                        thumbBitmap?.let { tBmp ->
                          Image(
                            bitmap = tBmp.asImageBitmap(),
                            contentDescription = preset.label,
                            colorFilter = filterColorFilter,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                          )
                        }
                      }
                      Box(
                        modifier =
                          Modifier.fillMaxWidth()
                            .background(
                              if (selected) MaterialTheme.colorScheme.primary
                              else MaterialTheme.colorScheme.surfaceVariant
                            )
                            .padding(vertical = 3.dp),
                        contentAlignment = Alignment.Center,
                      ) {
                        Text(
                          text = preset.label,
                          style = MaterialTheme.typography.labelSmall,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                          color =
                            if (selected) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                      }
                    }
                  }
                }
              }
            }

            Spacer(Modifier.height(10.dp))

            // Bottom Editing Toolbar: Left | Right | Crop | Adjust | DONE
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              EditorToolIcon(
                icon = Icons.AutoMirrored.Rounded.RotateLeft,
                label = "Left",
                tag = "editor_rotate_left",
                onClick = {
                  val nextRot = ((item.rotationDegrees - 90) % 360 + 360) % 360
                  onUpdateItem(item.copy(rotationDegrees = nextRot))
                },
              )
              EditorToolIcon(
                icon = Icons.AutoMirrored.Rounded.RotateRight,
                label = "Right",
                tag = "editor_rotate_right",
                onClick = {
                  val nextRot = (item.rotationDegrees + 90) % 360
                  onUpdateItem(item.copy(rotationDegrees = nextRot))
                },
              )
              EditorToolIcon(
                icon = Icons.Rounded.Crop,
                label = "Crop",
                highlighted = !item.cropRect.isFullImage,
                tag = "editor_crop_button",
                onClick = onOpenCrop,
              )
              EditorToolIcon(
                icon = Icons.Rounded.Tune,
                label = "Adjust",
                highlighted = showAdjustPanel,
                tag = "editor_adjust_toggle",
                onClick = onToggleAdjust,
              )
              PocketOutlinedActionButton(
                onClick = onDone,
                text = "DONE",
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
                modifier = Modifier.testTag("editor_done_button"),
              )
            }
          }
        }
      }

      AnimatedVisibility(
        visible = isProcessing,
        enter = fadeIn(tween(PocketMotionSpecs.duration(180, reducedMotion))) + scaleIn(initialScale = 0.94f),
        exit = fadeOut(tween(PocketMotionSpecs.duration(140, reducedMotion))) + scaleOut(targetScale = 0.96f),
      ) {
        val animatedProgress by
          animateFloatAsState(
            targetValue = (processingStep.toFloat() / total.coerceAtLeast(1)).coerceIn(0f, 1f),
            animationSpec = tween(PocketMotionSpecs.duration(180, reducedMotion)),
            label = "editor_done_progress",
          )
        Box(
          modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f)),
          contentAlignment = Alignment.Center,
        ) {
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            modifier = Modifier.padding(32.dp).fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.padding(24.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier.fillMaxWidth(),
              )
              Text(
                text = "Processing...($processingStep/$total)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun ImageStudioCropDialog(
  item: EditablePdfImage,
  onApplyCrop: (ImageCropRect) -> Unit,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val density = LocalDensity.current
  var uncroppedBitmap by remember(item.uri, item.rotationDegrees) { mutableStateOf<Bitmap?>(null) }

  LaunchedEffect(item.uri, item.rotationDegrees) {
    uncroppedBitmap =
      ImageToPdfProcessor.renderEditedBitmap(
        context = context,
        item = item.copy(cropRect = ImageCropRect()),
        maxDimensionPx = 960,
        applyColorEffects = false,
        flattenTransparentOnWhite = true,
      )
  }

  var displayRect by remember(item.id, item.cropRect, item.rotationDegrees) {
    mutableStateOf(ImageToPdfProcessor.rotateCropRect(item.cropRect, item.rotationDegrees))
  }
  var imageContainerSize by remember { mutableStateOf(IntSize.Zero) }
  var activeDragCorner by remember { mutableIntStateOf(-1) } // 0=TL, 1=TR, 2=BL, 3=BR, 4=MOVE

  AlertDialog(
    onDismissRequest = onDismiss,
    modifier = Modifier.testTag("editor_crop_dialog"),
    title = { Text("Crop Image", fontWeight = FontWeight.Bold) },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        val bmp = uncroppedBitmap
        val bmpAspect =
          if (bmp != null) (bmp.width.toFloat() / bmp.height.coerceAtLeast(1)).coerceIn(0.35f, 2.8f)
          else 0.75f

        Box(
          modifier =
            Modifier.fillMaxWidth()
              .heightIn(max = 280.dp)
              .background(Color.Black.copy(alpha = 0.08f), RoundedCornerShape(10.dp))
              .padding(8.dp),
          contentAlignment = Alignment.Center,
        ) {
          Box(
            modifier =
              Modifier.aspectRatio(bmpAspect)
                .fillMaxSize()
                .onSizeChanged { imageContainerSize = it }
                .pointerInput(item.id) {
                  detectDragGestures(
                    onDragStart = { start ->
                      val w = size.width.toFloat().coerceAtLeast(1f)
                      val h = size.height.toFloat().coerceAtLeast(1f)
                      val r = displayRect
                      val corners =
                        listOf(
                          Offset(r.left * w, r.top * h),
                          Offset(r.right * w, r.top * h),
                          Offset(r.left * w, r.bottom * h),
                          Offset(r.right * w, r.bottom * h),
                        )
                      val tolPx = with(density) { 28.dp.toPx() }
                      val nearestIdx =
                        corners
                          .mapIndexed { idx, pt -> idx to (pt - start).getDistance() }
                          .minByOrNull { it.second }
                          ?.takeIf { it.second <= tolPx }
                          ?.first
                      activeDragCorner =
                        nearestIdx
                          ?: if (
                            start.x in (r.left * w)..(r.right * w) &&
                            start.y in (r.top * h)..(r.bottom * h)
                          ) 4 else -1
                    },
                    onDragEnd = { activeDragCorner = -1 },
                    onDragCancel = { activeDragCorner = -1 },
                    onDrag = { change, dragAmount ->
                      change.consume()
                      val w = imageContainerSize.width.toFloat().coerceAtLeast(1f)
                      val h = imageContainerSize.height.toFloat().coerceAtLeast(1f)
                      val dx = dragAmount.x / w
                      val dy = dragAmount.y / h
                      val cur = displayRect
                      val minSpan = 0.12f
                      displayRect =
                        when (activeDragCorner) {
                          0 -> cur.copy(
                            left = (cur.left + dx).coerceIn(0f, cur.right - minSpan),
                            top = (cur.top + dy).coerceIn(0f, cur.bottom - minSpan),
                          )
                          1 -> cur.copy(
                            right = (cur.right + dx).coerceIn(cur.left + minSpan, 1f),
                            top = (cur.top + dy).coerceIn(0f, cur.bottom - minSpan),
                          )
                          2 -> cur.copy(
                            left = (cur.left + dx).coerceIn(0f, cur.right - minSpan),
                            bottom = (cur.bottom + dy).coerceIn(cur.top + minSpan, 1f),
                          )
                          3 -> cur.copy(
                            right = (cur.right + dx).coerceIn(cur.left + minSpan, 1f),
                            bottom = (cur.bottom + dy).coerceIn(cur.top + minSpan, 1f),
                          )
                          4 -> {
                            val spanW = cur.right - cur.left
                            val spanH = cur.bottom - cur.top
                            val nl = (cur.left + dx).coerceIn(0f, 1f - spanW)
                            val nt = (cur.top + dy).coerceIn(0f, 1f - spanH)
                            ImageCropRect(nl, nt, nl + spanW, nt + spanH)
                          }
                          else -> cur
                        }.normalized()
                    },
                  )
                },
          ) {
            if (bmp != null) {
              Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "Crop preview",
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize(),
              )
            }
            Canvas(modifier = Modifier.fillMaxSize()) {
              val cl = displayRect.left * size.width
              val ct = displayRect.top * size.height
              val cr = displayRect.right * size.width
              val cb = displayRect.bottom * size.height
              val scrim = Color.Black.copy(alpha = 0.48f)
              drawRect(scrim, topLeft = Offset.Zero, size = Size(size.width, ct))
              drawRect(scrim, topLeft = Offset(0f, cb), size = Size(size.width, size.height - cb))
              drawRect(scrim, topLeft = Offset(0f, ct), size = Size(cl, cb - ct))
              drawRect(scrim, topLeft = Offset(cr, ct), size = Size(size.width - cr, cb - ct))

              drawRect(
                color = Color.White,
                topLeft = Offset(cl, ct),
                size = Size(cr - cl, cb - ct),
                style = Stroke(width = 2.5.dp.toPx()),
              )
              val rHandle = 6.dp.toPx()
              listOf(
                Offset(cl, ct),
                Offset(cr, ct),
                Offset(cl, cb),
                Offset(cr, cb),
              ).forEach { corner ->
                drawCircle(color = Color.White, radius = rHandle, center = corner)
                drawCircle(color = Color(0xFF1E3A8A), radius = rHandle * 0.55f, center = corner)
              }
            }
          }
        }

        // Aspect Presets + Reset
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          val presets = listOf(
            "Reset" to ImageCropRect(0f, 0f, 1f, 1f),
            "1:1" to ImageCropRect(0.15f, 0.15f, 0.85f, 0.85f),
            "Center" to ImageCropRect(0.10f, 0.12f, 0.90f, 0.88f),
          )
          presets.forEach { (label, rectPreset) ->
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = MaterialTheme.colorScheme.surfaceVariant,
              modifier =
                Modifier.weight(1f)
                  .clip(RoundedCornerShape(8.dp))
                  .clickable { displayRect = rectPreset }
                  .testTag("crop_preset_${label.lowercase().replace(":", "_")}"),
            ) {
              Text(
                text = label,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(vertical = 8.dp),
              )
            }
          }
        }
      }
    },
    confirmButton = {
      PocketActionButton(
        onClick = {
          val sourceRect =
            ImageToPdfProcessor.inverseRotateCropRect(displayRect, item.rotationDegrees)
          onApplyCrop(sourceRect)
        },
        text = "Apply Crop",
        modifier = Modifier.testTag("editor_crop_apply_button"),
      )
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}

@Composable
private fun EditorToolIcon(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  label: String,
  tag: String,
  highlighted: Boolean = false,
  onClick: () -> Unit,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val reducedMotion = rememberPrefersReducedMotion()
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier =
      Modifier.pocketPressScale(interactionSource, pressedScale = 0.90f, reducedMotion = reducedMotion)
        .clip(RoundedCornerShape(10.dp))
        .clickable(interactionSource = interactionSource, indication = ripple(), onClick = onClick)
        .padding(horizontal = 8.dp, vertical = 4.dp)
        .testTag(tag),
  ) {
    Icon(
      imageVector = icon,
      contentDescription = label,
      tint = if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
      modifier = Modifier.size(22.dp),
    )
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
    )
  }
}

@Composable
private fun AdjustSlidersPanel(
  adjustments: ImageAdjustments,
  onChange: (ImageAdjustments) -> Unit,
  onReset: () -> Unit,
) {
  Column(
    modifier =
      Modifier.fillMaxWidth()
        .heightIn(max = 210.dp)
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 16.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text("Image Adjustments", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
      TextButton(onClick = onReset, modifier = Modifier.testTag("adjust_reset_button")) {
        Text("Reset")
      }
    }
    AdjustSliderRow("Brightness", adjustments.brightness, -100f..100f) {
      onChange(adjustments.copy(brightness = it))
    }
    AdjustSliderRow("Contrast", adjustments.contrast, -50f..100f) {
      onChange(adjustments.copy(contrast = it))
    }
    AdjustSliderRow("Saturation", adjustments.saturation, -100f..100f) {
      onChange(adjustments.copy(saturation = it))
    }
    AdjustSliderRow("Exposure", adjustments.exposure, -50f..50f) {
      onChange(adjustments.copy(exposure = it))
    }
    AdjustSliderRow("Sharpness", adjustments.sharpness, 0f..100f) {
      onChange(adjustments.copy(sharpness = it))
    }
    AdjustSliderRow("Temperature", adjustments.temperature, -50f..50f) {
      onChange(adjustments.copy(temperature = it))
    }
  }
}

@Composable
private fun AdjustSliderRow(
  label: String,
  value: Float,
  range: ClosedFloatingPointRange<Float>,
  onValueChange: (Float) -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(label, style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(88.dp))
    Slider(
      value = value,
      onValueChange = onValueChange,
      valueRange = range,
      modifier = Modifier.weight(1f),
    )
    Text(
      text = "${value.toInt()}",
      style = MaterialTheme.typography.labelSmall,
      textAlign = TextAlign.End,
      modifier = Modifier.width(34.dp),
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PagesStageScreen(
  title: String,
  images: List<EditablePdfImage>,
  isReeditingProject: Boolean,
  onBack: () -> Unit,
  onEditPage: (Int) -> Unit,
  onRotatePage: (Int) -> Unit,
  onCropPage: (Int) -> Unit,
  onDuplicatePage: (Int) -> Unit,
  onReplacePage: (Int) -> Unit,
  onInsertImagesAt: (Int) -> Unit,
  onMovePage: (Int, Int) -> Unit,
  onRequestDeletePage: (Int) -> Unit,
  onAddMoreImages: () -> Unit,
  onConvertClick: () -> Unit,
) {
  val reducedMotion = rememberPrefersReducedMotion()
  val addMoreInteraction = remember { MutableInteractionSource() }
  val tileBounds = remember { mutableStateMapOf<String, Rect>() }
  var draggedItemId by remember { mutableStateOf<String?>(null) }
  var dragOffset by remember { mutableStateOf(Offset.Zero) }

  Scaffold(
    containerColor = Color.Transparent,
    contentWindowInsets = WindowInsets.safeDrawing,
    topBar = {
      TopAppBar(
        windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top),
        colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
        title = {
          Column {
            Text(
              text = title,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = "Hold & drag pages to reorder • ${images.size} page(s)",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        },
        navigationIcon = {
          PocketBounceIconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
          }
        },
        actions = {
          TextButton(
            onClick = { onInsertImagesAt(0) },
            modifier = Modifier.testTag("pages_insert_beginning_button"),
          ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(2.dp))
            Text("Start")
          }
        },
      )
    },
    bottomBar = {
      Surface(tonalElevation = 6.dp, shadowElevation = 8.dp) {
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
              )
              .padding(horizontal = 16.dp, vertical = 12.dp),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          OutlinedButton(
            onClick = onAddMoreImages,
            interactionSource = addMoreInteraction,
            shape = CircleShape,
            contentPadding = PaddingValues(0.dp),
            modifier =
              Modifier.size(48.dp)
                .pocketPressScale(addMoreInteraction, reducedMotion = reducedMotion)
                .testTag("pages_add_more_bottom_button"),
          ) {
            Icon(Icons.Rounded.Add, contentDescription = "Add more images at end")
          }
          PocketActionButton(
            onClick = onConvertClick,
            enabled = images.isNotEmpty(),
            text = if (isReeditingProject) "Save / Export PDF" else "Convert to PDF",
            idleIcon = Icons.Rounded.PictureAsPdf,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.weight(1f).height(48.dp).testTag("pages_convert_to_pdf_button"),
          )
        }
      }
    },
  ) { innerPadding ->
    LazyVerticalGrid(
      columns = GridCells.Fixed(2),
      contentPadding = PaddingValues(14.dp),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
      modifier = Modifier.fillMaxSize().padding(innerPadding).consumeWindowInsets(innerPadding),
    ) {
      itemsIndexed(images, key = { _, item -> item.id }) { idx, item ->
        val isDragging = draggedItemId == item.id
        var showPageMenu by remember(item.id) { mutableStateOf(false) }

        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.surfaceVariant,
          shadowElevation = if (isDragging) 12.dp else 1.dp,
          border =
            BorderStroke(
              width = if (isDragging) 2.2.dp else 1.2.dp,
              color = if (isDragging) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
            ),
          modifier =
            Modifier.fillMaxWidth()
              .zIndex(if (isDragging) 10f else 0f)
              .then(if (isDragging) Modifier else Modifier.animateItem())
              .onGloballyPositioned { coords ->
                tileBounds[item.id] = coords.boundsInParent()
              }
              .offset {
                if (isDragging) IntOffset(dragOffset.x.roundToInt(), dragOffset.y.roundToInt())
                else IntOffset.Zero
              }
              .pointerInput(item.id) {
                detectDragGesturesAfterLongPress(
                  onDragStart = {
                    draggedItemId = item.id
                    dragOffset = Offset.Zero
                  },
                  onDragEnd = {
                    draggedItemId = null
                    dragOffset = Offset.Zero
                  },
                  onDragCancel = {
                    draggedItemId = null
                    dragOffset = Offset.Zero
                  },
                  onDrag = { change, dragAmount ->
                    change.consume()
                    dragOffset += dragAmount
                    val activeBounds = tileBounds[item.id] ?: return@detectDragGesturesAfterLongPress
                    val activeCenter = activeBounds.center + dragOffset
                    val currentIndex = images.indexOfFirst { it.id == item.id }
                    if (currentIndex == -1) return@detectDragGesturesAfterLongPress
                    val hoveredEntry =
                      tileBounds.entries.firstOrNull { (otherId, rect) ->
                        otherId != item.id && rect.contains(activeCenter)
                      }
                    if (hoveredEntry != null) {
                      val targetIndex = images.indexOfFirst { it.id == hoveredEntry.key }
                      if (targetIndex in images.indices && targetIndex != currentIndex) {
                        val deltaBounds = hoveredEntry.value.topLeft - activeBounds.topLeft
                        onMovePage(currentIndex, targetIndex)
                        dragOffset -= deltaBounds
                      }
                    }
                  },
                )
              }
              .testTag("studio_page_card_$idx"),
        ) {
          Column {
            Box(
              modifier =
                Modifier.fillMaxWidth()
                  .aspectRatio(0.82f)
                  .background(Color.White)
                  .clickable { onEditPage(idx) },
            ) {
              ImageThumb(
                item = item,
                maxDim = 420,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().padding(4.dp),
              )
              PocketStatusPill(
                text = "Page ${idx + 1}",
                containerColor = Color.Black.copy(alpha = 0.72f),
                contentColor = Color.White,
                modifier =
                  Modifier.align(Alignment.TopStart)
                    .padding(6.dp)
                    .testTag("studio_page_badge_$idx"),
              )
              Icon(
                Icons.Rounded.DragIndicator,
                contentDescription = "Hold and drag to reorder",
                tint = Color.Black.copy(alpha = 0.55f),
                modifier = Modifier.align(Alignment.BottomStart).padding(6.dp).size(18.dp),
              )
              Box(
                contentAlignment = Alignment.TopEnd,
                modifier =
                  Modifier.align(Alignment.TopEnd)
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable { onRequestDeletePage(idx) }
                    .testTag("studio_page_delete_$idx"),
              ) {
                Surface(
                  shape = CircleShape,
                  color = Color.Black.copy(alpha = 0.65f),
                  modifier = Modifier.padding(6.dp).size(26.dp),
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Icon(
                      Icons.Rounded.Close,
                      contentDescription = "Remove page",
                      tint = Color.White,
                      modifier = Modifier.size(16.dp),
                    )
                  }
                }
              }
            }
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
              PocketBounceIconButton(
                onClick = { onMovePage(idx, idx - 1) },
                enabled = idx > 0,
                modifier = Modifier.weight(1f).height(48.dp).testTag("studio_page_move_left_$idx"),
              ) {
                Icon(
                  Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                  contentDescription = "Move page earlier",
                  modifier = Modifier.size(20.dp),
                )
              }
              PocketBounceIconButton(
                onClick = { onMovePage(idx, idx + 1) },
                enabled = idx < images.lastIndex,
                modifier = Modifier.weight(1f).height(48.dp).testTag("studio_page_move_right_$idx"),
              ) {
                Icon(
                  Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                  contentDescription = "Move page later",
                  modifier = Modifier.size(20.dp),
                )
              }
              PocketBounceIconButton(
                onClick = { onEditPage(idx) },
                modifier = Modifier.weight(1f).height(48.dp).testTag("studio_page_edit_$idx"),
              ) {
                Icon(
                  Icons.Rounded.Edit,
                  contentDescription = "Edit page",
                  modifier = Modifier.size(18.dp),
                )
              }
              Box(modifier = Modifier.weight(1f)) {
                PocketBounceIconButton(
                  onClick = { showPageMenu = true },
                  modifier = Modifier.fillMaxWidth().height(48.dp).testTag("studio_page_menu_$idx"),
                ) {
                  Icon(
                    Icons.Rounded.MoreVert,
                    contentDescription = "Page options",
                    modifier = Modifier.size(18.dp),
                  )
                }
                DropdownMenu(
                  expanded = showPageMenu,
                  onDismissRequest = { showPageMenu = false },
                ) {
                  DropdownMenuItem(
                    text = { Text("Rotate 90°") },
                    leadingIcon = { Icon(Icons.AutoMirrored.Rounded.RotateRight, contentDescription = null) },
                    onClick = {
                      showPageMenu = false
                      onRotatePage(idx)
                    },
                  )
                  DropdownMenuItem(
                    text = { Text("Crop Image") },
                    leadingIcon = { Icon(Icons.Rounded.Crop, contentDescription = null) },
                    onClick = {
                      showPageMenu = false
                      onCropPage(idx)
                    },
                  )
                  DropdownMenuItem(
                    text = { Text("Duplicate Page") },
                    leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null) },
                    onClick = {
                      showPageMenu = false
                      onDuplicatePage(idx)
                    },
                  )
                  DropdownMenuItem(
                    text = { Text("Replace Image") },
                    leadingIcon = { Icon(Icons.Rounded.SwapHoriz, contentDescription = null) },
                    onClick = {
                      showPageMenu = false
                      onReplacePage(idx)
                    },
                  )
                  DropdownMenuItem(
                    text = { Text("Insert Images After") },
                    leadingIcon = { Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null) },
                    onClick = {
                      showPageMenu = false
                      onInsertImagesAt(idx + 1)
                    },
                  )
                  if (idx > 0) {
                    DropdownMenuItem(
                      text = { Text("Move to First") },
                      leadingIcon = { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = null) },
                      onClick = {
                        showPageMenu = false
                        onMovePage(idx, 0)
                      },
                    )
                  }
                  if (idx < images.lastIndex) {
                    DropdownMenuItem(
                      text = { Text("Move to Last") },
                      leadingIcon = { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null) },
                      onClick = {
                        showPageMenu = false
                        onMovePage(idx, images.lastIndex)
                      },
                    )
                  }
                  DropdownMenuItem(
                    text = { Text("Delete Page", color = MaterialTheme.colorScheme.error) },
                    leadingIcon = {
                      Icon(Icons.Rounded.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    },
                    onClick = {
                      showPageMenu = false
                      onRequestDeletePage(idx)
                    },
                  )
                }
              }
            }
          }
        }
      }

      item {
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
          border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier =
            Modifier.fillMaxWidth()
              .aspectRatio(0.75f)
              .clip(RoundedCornerShape(14.dp))
              .clickable(onClick = onAddMoreImages)
              .testTag("pages_add_images_tile"),
        ) {
          Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(36.dp))
            Spacer(Modifier.height(6.dp))
            Text("Add Images", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
          }
        }
      }
    }
  }
}

@Composable
private fun ConvertSettingsSheetContent(
  fileName: String,
  onFileNameChange: (String) -> Unit,
  passwordEnabled: Boolean,
  onPasswordEnabledChange: (Boolean) -> Unit,
  password: String,
  onPasswordChange: (String) -> Unit,
  whiteMargins: Boolean,
  onWhiteMarginsChange: (Boolean) -> Unit,
  compression: CompressionQuality,
  onCompressionChange: (CompressionQuality) -> Unit,
  pageSize: PdfPageSizeOption,
  onPageSizeChange: (PdfPageSizeOption) -> Unit,
  orientation: PdfOrientationOption,
  onOrientationChange: (PdfOrientationOption) -> Unit,
  scaleMode: ImageScaleMode,
  onScaleModeChange: (ImageScaleMode) -> Unit,
  canUpdateExisting: Boolean,
  onPreview: () -> Unit,
  onUpdateExisting: () -> Unit,
  onConvert: () -> Unit,
) {
  Column(
    modifier =
      Modifier.fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .imePadding()
        .padding(horizontal = 20.dp, vertical = 8.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Text(
      text = if (canUpdateExisting) "Update or Save Copy" else "Convert to PDF",
      style = MaterialTheme.typography.headlineSmall,
      fontWeight = FontWeight.Bold,
    )

    OutlinedTextField(
      value = fileName,
      onValueChange = onFileNameChange,
      label = { Text("PDF File Name") },
      singleLine = true,
      modifier = Modifier.fillMaxWidth().testTag("convert_filename_input"),
    )

    Row(
      modifier = Modifier.fillMaxWidth().clickable { onPasswordEnabledChange(!passwordEnabled) },
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(Icons.Rounded.Lock, contentDescription = null)
        Text("Enable Password", style = MaterialTheme.typography.titleSmall)
      }
      Checkbox(checked = passwordEnabled, onCheckedChange = onPasswordEnabledChange)
    }
    val passwordValidation =
      remember(passwordEnabled, password) {
        if (passwordEnabled) PdfPasswordPolicy.validateNewLockPassword(password)
        else PdfPasswordPolicy.ValidationResult.Valid
      }
    if (passwordEnabled) {
      val showValidationError =
        password.isNotEmpty() && passwordValidation is PdfPasswordPolicy.ValidationResult.Invalid
      OutlinedTextField(
        value = password,
        onValueChange = onPasswordChange,
        label = { Text("PDF Password (min ${PdfPasswordPolicy.MIN_LENGTH} chars)") },
        isError = showValidationError,
        supportingText = {
          val msg =
            when {
              canUpdateExisting && password.isBlank() ->
                "For your security, passwords are not saved on disk. Re-enter a password to keep this PDF locked."
              passwordValidation is PdfPasswordPolicy.ValidationResult.Invalid && password.isNotEmpty() ->
                passwordValidation.reason
              else -> "Protected with AES-256 encryption (8+ chars, mixed character types)."
            }
          Text(msg)
        },
        visualTransformation = PasswordVisualTransformation(),
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("convert_password_input"),
      )
    }

    // White Margins
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .clickable { onWhiteMarginsChange(!whiteMargins) }
          .testTag("white_margins_row"),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(Icons.Rounded.CropFree, contentDescription = null)
        Text("White Margins", style = MaterialTheme.typography.titleSmall)
      }
      Checkbox(
        checked = whiteMargins,
        onCheckedChange = onWhiteMarginsChange,
        modifier = Modifier.testTag("white_margins_checkbox"),
      )
    }

    // Image Scaling
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      Icon(Icons.Rounded.AspectRatio, contentDescription = null, modifier = Modifier.size(20.dp))
      Text("Image Scaling", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
    }
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      items(ImageScaleMode.entries) { mode ->
        val selected = scaleMode == mode
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
          modifier =
            Modifier.clip(RoundedCornerShape(10.dp))
              .clickable { onScaleModeChange(mode) }
              .testTag("scale_mode_${mode.name.lowercase()}"),
        ) {
          Text(
            text = mode.label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
          )
        }
      }
    }

    // Compression Settings
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      Icon(Icons.Rounded.Compress, contentDescription = null, modifier = Modifier.size(20.dp))
      Text("Compression Settings", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
      CompressionQuality.entries.forEach { q ->
        val selected = compression == q
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
          modifier =
            Modifier.weight(1f)
              .clip(RoundedCornerShape(10.dp))
              .clickable { onCompressionChange(q) },
        ) {
          Text(
            text = q.label,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 10.dp),
          )
        }
      }
    }

    // PDF Page Size
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(20.dp))
      Text("PDF Page Size", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
    }
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      items(PdfPageSizeOption.entries) { opt ->
        val selected = pageSize == opt
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
          modifier =
            Modifier.clip(RoundedCornerShape(10.dp))
              .clickable { onPageSizeChange(opt) }
              .testTag("page_size_${opt.name.lowercase()}"),
        ) {
          Text(
            text = opt.label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
          )
        }
      }
    }

    // Orientation
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      Icon(Icons.Rounded.ScreenRotation, contentDescription = null, modifier = Modifier.size(20.dp))
      Text("Orientation", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
      PdfOrientationOption.entries.forEach { opt ->
        val selected = orientation == opt
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
          modifier =
            Modifier.weight(1f)
              .clip(RoundedCornerShape(10.dp))
              .clickable { onOrientationChange(opt) }
              .testTag("orientation_${opt.name.lowercase()}"),
        ) {
          Text(
            text = opt.label,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 10.dp),
          )
        }
      }
    }

    Spacer(Modifier.height(6.dp))

    val isInputValid =
      fileName.isNotBlank() &&
        (!passwordEnabled || passwordValidation is PdfPasswordPolicy.ValidationResult.Valid)
    if (canUpdateExisting) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(bottom = 18.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        PocketActionButton(
          onClick = onUpdateExisting,
          enabled = isInputValid,
          text = "Save (Update Original PDF)",
          idleIcon = Icons.Rounded.Save,
          shape = RoundedCornerShape(24.dp),
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("convert_update_existing_button"),
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          PocketOutlinedActionButton(
            onClick = onPreview,
            text = "PREVIEW",
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.weight(1f).height(48.dp).testTag("convert_preview_button"),
          )
          PocketOutlinedActionButton(
            onClick = onConvert,
            enabled = isInputValid,
            text = "Save As Copy",
            idleIcon = Icons.Rounded.PictureAsPdf,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.weight(1f).height(48.dp).testTag("convert_confirm_button"),
          )
        }
      }
    } else {
      Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        PocketOutlinedActionButton(
          onClick = onPreview,
          text = "PREVIEW",
          shape = RoundedCornerShape(24.dp),
          modifier = Modifier.weight(1f).height(48.dp).testTag("convert_preview_button"),
        )
        PocketActionButton(
          onClick = onConvert,
          enabled = isInputValid,
          text = "CONVERT",
          idleIcon = Icons.Rounded.PictureAsPdf,
          shape = RoundedCornerShape(24.dp),
          modifier = Modifier.weight(1f).height(48.dp).testTag("convert_confirm_button"),
        )
      }
    }
  }
}

@Composable
private fun PdfPreviewDialog(
  images: List<EditablePdfImage>,
  whiteMargins: Boolean,
  pageSize: PdfPageSizeOption,
  orientation: PdfOrientationOption,
  scaleMode: ImageScaleMode,
  canUpdateExisting: Boolean,
  onBackToSettings: () -> Unit,
  onUpdateExisting: () -> Unit,
  onConvertNow: () -> Unit,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  AlertDialog(
    onDismissRequest = onDismiss,
    modifier = Modifier.testTag("pdf_preview_dialog"),
    title = { Text("PDF Preview (${images.size} pages • ${pageSize.label})", fontWeight = FontWeight.Bold) },
    text = {
      LazyColumn(
        modifier = Modifier.height(380.dp).fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        itemsIndexed(images, key = { _, item -> item.id }) { idx, item ->
          var renderedBmp by remember(item.uri, item.rotationDegrees, item.cropRect, item.filter, item.adjustments) {
            mutableStateOf<Bitmap?>(null)
          }
          LaunchedEffect(item.uri, item.rotationDegrees, item.cropRect, item.filter, item.adjustments) {
            renderedBmp =
              ImageToPdfProcessor.renderEditedBitmap(
                context = context,
                item = item,
                maxDimensionPx = 640,
                applyColorEffects = true,
                flattenTransparentOnWhite = true,
              )
          }
          val bmp = renderedBmp
          val placement =
            remember(bmp?.width, bmp?.height, pageSize, orientation, whiteMargins, scaleMode) {
              ImagePdfLayoutMath.computePagePlacement(
                imageWidth = bmp?.width ?: 595,
                imageHeight = bmp?.height ?: 842,
                pageSize = pageSize,
                orientation = orientation,
                whiteMargins = whiteMargins,
                scaleMode = scaleMode,
              )
            }

          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Surface(
              color = Color.White,
              shadowElevation = 4.dp,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
              modifier = Modifier.fillMaxWidth().aspectRatio(placement.pageAspectRatio),
            ) {
              BoxWithConstraints(modifier = Modifier.fillMaxSize().clipToBounds()) {
                val contentAreaLeft = (placement.marginPt / placement.pageWidthPt) * maxWidth.value
                val contentAreaTop = (placement.marginPt / placement.pageHeightPt) * maxHeight.value
                val contentAreaW = (placement.availWidthPt / placement.pageWidthPt) * maxWidth.value
                val contentAreaH = (placement.availHeightPt / placement.pageHeightPt) * maxHeight.value

                Box(
                  modifier =
                    Modifier.offset(x = contentAreaLeft.dp, y = contentAreaTop.dp)
                      .size(width = contentAreaW.dp, height = contentAreaH.dp)
                      .let { if (placement.clipToContentBounds) it.clipToBounds() else it },
                  contentAlignment = Alignment.Center,
                ) {
                  if (bmp != null) {
                    val imgW = (placement.drawWidthPt / placement.pageWidthPt) * this@BoxWithConstraints.maxWidth.value
                    val imgH = (placement.drawHeightPt / placement.pageHeightPt) * this@BoxWithConstraints.maxHeight.value
                    Image(
                      bitmap = bmp.asImageBitmap(),
                      contentDescription = item.displayName,
                      contentScale =
                        if (scaleMode == ImageScaleMode.FILL) ContentScale.FillBounds else ContentScale.Fit,
                      modifier = Modifier.size(width = imgW.dp, height = imgH.dp),
                    )
                  }
                }
              }
            }
            Text(
              text = "Page ${idx + 1} • ${scaleMode.label}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(top = 4.dp),
            )
          }
        }
      }
    },
    confirmButton = {
      if (canUpdateExisting) {
        PocketActionButton(onClick = onUpdateExisting, text = "SAVE", idleIcon = Icons.Rounded.Save)
      } else {
        PocketActionButton(onClick = onConvertNow, text = "CONVERT", idleIcon = Icons.Rounded.PictureAsPdf)
      }
    },
    dismissButton = {
      TextButton(onClick = onBackToSettings) { Text("Settings") }
    },
  )
}

@Composable
private fun ImageThumb(
  item: EditablePdfImage,
  maxDim: Int,
  modifier: Modifier = Modifier,
  contentScale: ContentScale = ContentScale.Crop,
) {
  val context = LocalContext.current
  var bitmap by remember(item.uri, item.rotationDegrees, item.cropRect, maxDim) {
    mutableStateOf<Bitmap?>(null)
  }
  LaunchedEffect(item.uri, item.rotationDegrees, item.cropRect, maxDim) {
    bitmap =
      ImageToPdfProcessor.renderEditedBitmap(
        context = context,
        item = item,
        maxDimensionPx = maxDim,
        applyColorEffects = false,
        flattenTransparentOnWhite = true,
      )
  }
  val colorFilter =
    remember(item.filter, item.adjustments) {
      val cm = ImageToPdfProcessor.buildCombinedColorMatrix(item.filter, item.adjustments)
      ColorFilter.colorMatrix(ColorMatrix(cm.array))
    }
  val bmp = bitmap
  if (bmp != null) {
    Image(
      bitmap = bmp.asImageBitmap(),
      contentDescription = item.displayName,
      colorFilter = colorFilter,
      contentScale = contentScale,
      modifier = modifier,
    )
  } else {
    Box(modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant))
  }
}
