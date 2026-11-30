package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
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
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.CropFree
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.pdf.CompressionQuality
import com.example.pdf.EditablePdfImage
import com.example.pdf.ImageAdjustments
import com.example.pdf.ImageFilterPreset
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
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val reducedMotion = rememberPrefersReducedMotion()

  var stage by remember { mutableStateOf(StudioStage.SELECTION) }
  val images = remember { mutableStateListOf<EditablePdfImage>() }
  var activeEditIndex by remember { mutableIntStateOf(0) }
  var showAdjustPanel by remember { mutableStateOf(false) }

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
  var pdfFileName by remember { mutableStateOf(defaultName) }
  var passwordEnabled by remember { mutableStateOf(false) }
  var passwordText by remember { mutableStateOf("") }
  var whiteMargins by remember { mutableStateOf(true) }
  var compression by remember { mutableStateOf(CompressionQuality.MEDIUM) }
  var pageSize by remember { mutableStateOf(PdfPageSizeOption.A4) }
  var orientation by remember { mutableStateOf(PdfOrientationOption.AUTO) }

  var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

  fun appendUris(uris: List<Uri>) {
    uris.forEach { uri ->
      val name = ImageToPdfProcessor.resolveImageDisplayName(context, uri, images.size)
      images.add(
        EditablePdfImage(
          id = UUID.randomUUID().toString(),
          uri = uri,
          displayName = name,
        )
      )
    }
  }

  val galleryPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(30)) { uris ->
      if (uris.isNotEmpty()) appendUris(uris)
    }

  val cameraLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
      val uri = pendingCameraUri
      pendingCameraUri = null
      if (success && uri != null) appendUris(listOf(uri))
    }

  fun launchCameraCapture() {
    val dir = File(context.cacheDir, "studio_scans").apply { mkdirs() }
    val file = File(dir, "capture_${System.currentTimeMillis()}.jpg")
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    pendingCameraUri = uri
    runCatching { cameraLauncher.launch(uri) }.onFailure { pendingCameraUri = null }
  }

  fun launchGalleryPicker() {
    galleryPickerLauncher.launch(
      PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
    )
  }

  BackHandler {
    when (stage) {
      StudioStage.SELECTION -> onBack()
      StudioStage.EDITOR -> stage = StudioStage.SELECTION
      StudioStage.PAGES -> stage = StudioStage.EDITOR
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
          onLaunchGallery = ::launchGalleryPicker,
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
            onDeleteCurrent = {
              images.removeAt(safeIdx)
              if (images.isEmpty()) {
                stage = StudioStage.SELECTION
              } else {
                activeEditIndex = safeIdx.coerceAtMost(images.lastIndex)
              }
            },
            onPrev = { if (safeIdx > 0) activeEditIndex = safeIdx - 1 },
            onNext = { if (safeIdx < images.lastIndex) activeEditIndex = safeIdx + 1 },
            onUpdateItem = { updated -> images[safeIdx] = updated },
            onToggleAdjust = { showAdjustPanel = !showAdjustPanel },
            onDone = {
              if (!isProcessingDone) {
                scope.launch {
                  isProcessingDone = true
                  for (i in images.indices) {
                    processingStep = i + 1
                    delay(80)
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
          onBack = { stage = StudioStage.EDITOR },
          onEditPage = { idx ->
            activeEditIndex = idx
            showAdjustPanel = false
            stage = StudioStage.EDITOR
          },
          onMoveLeft = { idx ->
            if (idx > 0) {
              val item = images.removeAt(idx)
              images.add(idx - 1, item)
            }
          },
          onMoveRight = { idx ->
            if (idx < images.lastIndex) {
              val item = images.removeAt(idx)
              images.add(idx + 1, item)
            }
          },
          onRemovePage = { idx ->
            if (idx in images.indices) images.removeAt(idx)
            if (images.isEmpty()) stage = StudioStage.SELECTION
          },
          onAddMoreImages = ::launchGalleryPicker,
          onConvertClick = { showConvertSheet = true },
        )
      }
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
        onPreview = {
          showConvertSheet = false
          showPreviewDialog = true
        },
        onConvert = {
          val settings =
            ImageToPdfSettings(
              fileName = pdfFileName.ifBlank { defaultName },
              passwordEnabled = passwordEnabled,
              password = passwordText,
              whiteMargins = whiteMargins,
              compression = compression,
              pageSize = pageSize,
              orientation = orientation,
            )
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
      onBackToSettings = {
        showPreviewDialog = false
        showConvertSheet = true
      },
      onConvertNow = {
        val settings =
          ImageToPdfSettings(
            fileName = pdfFileName.ifBlank { defaultName },
            passwordEnabled = passwordEnabled,
            password = passwordText,
            whiteMargins = whiteMargins,
            compression = compression,
            pageSize = pageSize,
            orientation = orientation,
          )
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
    topBar = {
      TopAppBar(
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
          modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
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
      modifier = Modifier.fillMaxSize().padding(innerPadding),
    ) {
      // Tile 1: Camera Capture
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

      // Tile 2: Add from Gallery / Albums (Android Photo Picker)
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

      // Selected Images with numbered badges (1, 2, 3...)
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
  onToggleAdjust: () -> Unit,
  onDone: () -> Unit,
) {
  val context = LocalContext.current
  val reducedMotion = rememberPrefersReducedMotion()
  var previewBitmap by remember(item.uri) { mutableStateOf<Bitmap?>(null) }
  var thumbBitmap by remember(item.uri) { mutableStateOf<Bitmap?>(null) }
  var showBeforeOriginal by remember(item.id) { mutableStateOf(false) }
  val animatedRotation by
    animateFloatAsState(
      targetValue = item.rotationDegrees.toFloat(),
      animationSpec = PocketMotionSpecs.quickSpring(reducedMotion),
      label = "editor_image_rotation",
    )

  LaunchedEffect(item.uri) {
    previewBitmap = ImageToPdfProcessor.decodeSampledBitmap(context, item.uri, maxDimensionPx = 1280)
    thumbBitmap = ImageToPdfProcessor.decodeSampledBitmap(context, item.uri, maxDimensionPx = 140)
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
    topBar = {
      TopAppBar(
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
                )
              )
            },
            modifier = Modifier.size(48.dp).testTag("editor_reset_all"),
          ) {
            Icon(Icons.Rounded.RestartAlt, contentDescription = "Reset filter and adjustments")
          }
          PocketBounceIconButton(onClick = onDeleteCurrent, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Rounded.Delete, contentDescription = "Delete image")
          }
        },
      )
    },
  ) { innerPadding ->
    Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
      Column(modifier = Modifier.fillMaxSize()) {
        // Main Live Image Preview + Floating < 1/N > pill + Before/After badge
        Box(
          modifier =
            Modifier.weight(1f)
              .fillMaxWidth()
              .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
              .padding(12.dp),
          contentAlignment = Alignment.Center,
        ) {
          AnimatedContent(
            targetState = Pair(item.id, previewBitmap),
            transitionSpec = { PocketMotionSpecs.contentSwapTransform(reducedMotion) },
            label = "editor_preview_page_swap",
          ) { (_, bmp) ->
            if (bmp != null) {
              Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = item.displayName,
                colorFilter = liveColorFilter,
                contentScale = ContentScale.Fit,
                modifier =
                  Modifier.fillMaxSize()
                    .graphicsLayer { rotationZ = animatedRotation },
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

        // Adjust Sliders Panel OR 10-Filter Live Carousel
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 4.dp) {
          Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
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
                        modifier = Modifier.fillMaxWidth().height(56.dp).background(Color.DarkGray),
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

            // Bottom Editing Toolbar: Left | Right | Adjust | DONE
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              EditorToolIcon(
                icon = Icons.AutoMirrored.Rounded.RotateLeft,
                label = "Left",
                tag = "editor_rotate_left",
                onClick = { onUpdateItem(item.copy(rotationDegrees = (item.rotationDegrees - 90) % 360)) },
              )
              EditorToolIcon(
                icon = Icons.AutoMirrored.Rounded.RotateRight,
                label = "Right",
                tag = "editor_rotate_right",
                onClick = { onUpdateItem(item.copy(rotationDegrees = (item.rotationDegrees + 90) % 360)) },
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
        .padding(horizontal = 10.dp, vertical = 4.dp)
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
  onBack: () -> Unit,
  onEditPage: (Int) -> Unit,
  onMoveLeft: (Int) -> Unit,
  onMoveRight: (Int) -> Unit,
  onRemovePage: (Int) -> Unit,
  onAddMoreImages: () -> Unit,
  onConvertClick: () -> Unit,
) {
  val reducedMotion = rememberPrefersReducedMotion()
  val addMoreInteraction = remember { MutableInteractionSource() }
  Scaffold(
    containerColor = Color.Transparent,
    topBar = {
      TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
        title = {
          Text(
            text = title,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            fontWeight = FontWeight.Bold,
          )
        },
        navigationIcon = {
          PocketBounceIconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
          }
        },
      )
    },
    bottomBar = {
      Surface(tonalElevation = 6.dp, shadowElevation = 8.dp) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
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
                .pocketPressScale(addMoreInteraction, reducedMotion = reducedMotion),
          ) {
            Icon(Icons.Rounded.Add, contentDescription = "Add more images")
          }
          PocketActionButton(
            onClick = onConvertClick,
            enabled = images.isNotEmpty(),
            text = "Convert to PDF",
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
      modifier = Modifier.fillMaxSize().padding(innerPadding),
    ) {
      itemsIndexed(images, key = { _, item -> item.id }) { idx, item ->
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.surfaceVariant,
          border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth().animateItem(),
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
                modifier = Modifier.fillMaxSize(),
              )
              PocketStatusPill(
                text = "Page ${idx + 1}",
                containerColor = Color.Black.copy(alpha = 0.68f),
                contentColor = Color.White,
                modifier = Modifier.align(Alignment.TopStart).padding(6.dp),
              )
              Box(
                contentAlignment = Alignment.TopEnd,
                modifier =
                  Modifier.align(Alignment.TopEnd)
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable { onRemovePage(idx) },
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
                onClick = { onMoveLeft(idx) },
                enabled = idx > 0,
                modifier = Modifier.weight(1f).height(48.dp),
              ) {
                Icon(
                  Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                  contentDescription = "Move page earlier",
                  modifier = Modifier.size(20.dp),
                )
              }
              PocketBounceIconButton(
                onClick = { onMoveRight(idx) },
                enabled = idx < images.lastIndex,
                modifier = Modifier.weight(1f).height(48.dp),
              ) {
                Icon(
                  Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                  contentDescription = "Move page later",
                  modifier = Modifier.size(20.dp),
                )
              }
              PocketBounceIconButton(
                onClick = { onEditPage(idx) },
                modifier = Modifier.weight(1f).height(48.dp),
              ) {
                Icon(
                  Icons.Rounded.Edit,
                  contentDescription = "Edit page",
                  modifier = Modifier.size(18.dp),
                )
              }
            }
          }
        }
      }

      // "+ Add Images" tile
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
  onPreview: () -> Unit,
  onConvert: () -> Unit,
) {
  Column(
    modifier =
      Modifier.fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 8.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Text("Convert to PDF", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)

    OutlinedTextField(
      value = fileName,
      onValueChange = onFileNameChange,
      label = { Text("PDF File Name") },
      singleLine = true,
      modifier = Modifier.fillMaxWidth().testTag("convert_filename_input"),
    )

    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      Icon(Icons.Rounded.Lock, contentDescription = null)
      Text("Password Protection", style = MaterialTheme.typography.titleSmall)
    }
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
    if (passwordEnabled) {
      OutlinedTextField(
        value = password,
        onValueChange = onPasswordChange,
        label = { Text("PDF Password (min 3 chars)") },
        visualTransformation = PasswordVisualTransformation(),
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("convert_password_input"),
      )
    }

    // White Margins
    Row(
      modifier = Modifier.fillMaxWidth().clickable { onWhiteMarginsChange(!whiteMargins) },
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(Icons.Rounded.CropFree, contentDescription = null)
        Text("White Margins", style = MaterialTheme.typography.titleSmall)
      }
      Checkbox(checked = whiteMargins, onCheckedChange = onWhiteMarginsChange)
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
          modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { onPageSizeChange(opt) },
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
              .clickable { onOrientationChange(opt) },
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

    // PREVIEW & CONVERT Buttons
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
        enabled = fileName.isNotBlank() && (!passwordEnabled || password.trim().length >= 3),
        text = "CONVERT",
        idleIcon = Icons.Rounded.PictureAsPdf,
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.weight(1f).height(48.dp).testTag("convert_confirm_button"),
      )
    }
  }
}

@Composable
private fun PdfPreviewDialog(
  images: List<EditablePdfImage>,
  whiteMargins: Boolean,
  pageSize: PdfPageSizeOption,
  orientation: PdfOrientationOption,
  onBackToSettings: () -> Unit,
  onConvertNow: () -> Unit,
  onDismiss: () -> Unit,
) {
  val aspectRatio =
    when (orientation) {
      PdfOrientationOption.LANDSCAPE -> 1.41f
      PdfOrientationOption.PORTRAIT -> 0.71f
      PdfOrientationOption.AUTO -> 0.75f
    }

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
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Surface(
              color = Color.White,
              shadowElevation = 4.dp,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
              modifier = Modifier.fillMaxWidth().aspectRatio(aspectRatio),
            ) {
              Box(
                modifier = Modifier.fillMaxSize().padding(if (whiteMargins) 16.dp else 0.dp),
                contentAlignment = Alignment.Center,
              ) {
                ImageThumb(
                  item = item,
                  maxDim = 640,
                  modifier = Modifier.fillMaxSize(),
                  contentScale = ContentScale.Fit,
                )
              }
            }
            Text(
              text = "Page ${idx + 1}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(top = 4.dp),
            )
          }
        }
      }
    },
    confirmButton = {
      PocketActionButton(onClick = onConvertNow, text = "CONVERT", idleIcon = Icons.Rounded.PictureAsPdf)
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
  var bitmap by remember(item.uri, maxDim) { mutableStateOf<Bitmap?>(null) }
  LaunchedEffect(item.uri, maxDim) {
    bitmap = ImageToPdfProcessor.decodeSampledBitmap(context, item.uri, maxDimensionPx = maxDim)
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
      modifier = modifier.graphicsLayer { rotationZ = item.rotationDegrees.toFloat() },
    )
  } else {
    Box(modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant))
  }
}
