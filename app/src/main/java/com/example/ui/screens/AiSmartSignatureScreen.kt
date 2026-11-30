package com.example.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint as AndroidPaint
import android.graphics.Path as AndroidPath
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.NavigateBefore
import androidx.compose.material.icons.automirrored.rounded.NavigateNext
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.ads.DailyAllowanceManager
import com.example.ads.OnlineFeatureQuota
import com.example.ads.QuotaConsumeResult
import com.example.data.ManagedPdfEntity
import com.example.pdf.AiSignatureEngine
import com.example.pdf.DocumentSignatureAnalysis
import com.example.pdf.SmartSignaturePlacement
import com.example.pdf.TypedSignatureStyle
import com.example.ui.components.PocketEmptyStateCard
import com.example.ui.components.PocketStatusPill
import com.example.ui.theme.AiScanSweepBar
import com.example.ui.theme.AnimatedActionState
import com.example.ui.theme.PocketActionButton
import com.example.ui.theme.PocketBounceIconButton
import com.example.ui.theme.PocketMotionSpecs
import com.example.ui.theme.PocketNumericTextStyle
import com.example.ui.theme.PocketOutlinedActionButton
import com.example.ui.theme.SketchCard
import com.example.ui.theme.rememberPrefersReducedMotion
import java.io.File
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private val SignatureInkPresets =
  listOf(
    "Black" to Color(0xFF0F172A),
    "Dark Blue" to Color(0xFF1E3A8A),
    "Blue" to Color(0xFF1D4ED8),
    "White" to Color(0xFFF8FAFC),
  )

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiSmartSignatureScreen(
  pdf: ManagedPdfEntity,
  initialPage: Int,
  isOnline: Boolean,
  onRenderPage: suspend (ManagedPdfEntity, Int) -> Bitmap?,
  onImportSignedPdfCopy: (File) -> Unit,
  onPrintPdf: (File) -> Unit,
  onBack: () -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val reducedMotion = rememberPrefersReducedMotion()
  val allowanceManager = remember(context) { DailyAllowanceManager(context.applicationContext) }
  var sigQuotaSnapshot by remember {
    mutableStateOf(allowanceManager.getSnapshot(OnlineFeatureQuota.AI_SMART_SIGNATURE))
  }

  // Stage: 0 = Create/Choose Signature, 1 = AI Analyze & Live Preview
  var stage by remember { mutableIntStateOf(0) }
  var createTab by remember { mutableIntStateOf(0) } // 0=Draw, 1=Upload, 2=Type, 3=Saved

  // User's original recoverable signature bitmap
  var originalSignatureBitmap by remember { mutableStateOf<Bitmap?>(null) }

  // Draw state
  val drawnStrokes = remember { mutableStateListOf<List<Offset>>() }
  var activeStroke by remember { mutableStateOf<List<Offset>>(emptyList()) }
  var drawThickness by remember { mutableFloatStateOf(7f) }
  var drawInkColor by remember { mutableStateOf(SignatureInkPresets[0].second) }

  // Upload state
  var removeUploadBg by remember { mutableStateOf(true) }

  // Type state
  var typedName by remember { mutableStateOf("") }
  var typedStyle by remember { mutableStateOf(TypedSignatureStyle.CLASSIC_SERIF) }

  // Saved vault
  var savedSignatureFiles by remember { mutableStateOf(AiSignatureEngine.listSavedSignatures(context)) }

  // Live Preview & Multi-placement state
  var currentPage by remember { mutableIntStateOf(initialPage.coerceIn(0, (pdf.pageCount - 1).coerceAtLeast(0))) }
  var pageBitmap by remember { mutableStateOf<Bitmap?>(null) }
  var isLoadingPage by remember { mutableStateOf(true) }
  var showBeforePreview by remember { mutableStateOf(false) }

  val placements = remember { mutableStateListOf<SmartSignaturePlacement>() }
  var selectedPlacementId by remember { mutableStateOf<Long?>(null) }
  val undoHistory = remember { mutableStateListOf<List<SmartSignaturePlacement>>() }
  val redoHistory = remember { mutableStateListOf<List<SmartSignaturePlacement>>() }

  // AI Analysis state
  var hasAiConsent by remember { mutableStateOf(false) }
  var showAiConsentDialog by remember { mutableStateOf(false) }
  var isAnalyzing by remember { mutableStateOf(false) }
  var aiAnalysis by remember { mutableStateOf<DocumentSignatureAnalysis?>(null) }
  var aiError by remember { mutableStateOf<String?>(null) }

  // Export state
  var isExporting by remember { mutableStateOf(false) }
  var exportedSignedFile by remember { mutableStateOf<File?>(null) }

  val uploadSigLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) {
        scope.launch {
          runCatching {
            AiSignatureEngine.loadAndCleanUploadedSignature(context, uri, removeUploadBg)
          }.onSuccess { bmp ->
            originalSignatureBitmap = bmp
            Toast.makeText(context, "Signature loaded & background cleaned", Toast.LENGTH_SHORT).show()
          }.onFailure { err ->
            Toast.makeText(context, "Failed to load signature: ${err.message}", Toast.LENGTH_LONG).show()
          }
        }
      }
    }

  val saveAsDocumentLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
      val file = exportedSignedFile ?: return@rememberLauncherForActivityResult
      if (uri != null) {
        scope.launch {
          runCatching {
            context.contentResolver.openOutputStream(uri)?.use { out ->
              file.inputStream().use { it.copyTo(out) }
            }
          }.onSuccess {
            Toast.makeText(context, "Signed PDF saved to device", Toast.LENGTH_SHORT).show()
          }.onFailure {
            Toast.makeText(context, "Save failed: ${it.message}", Toast.LENGTH_LONG).show()
          }
        }
      }
    }

  LaunchedEffect(stage, currentPage) {
    if (stage == 1) {
      isLoadingPage = true
      pageBitmap = onRenderPage(pdf, currentPage)
      isLoadingPage = false
    }
  }

  fun pushUndoSnapshot() {
    undoHistory.add(placements.toList())
    if (undoHistory.size > 25) undoHistory.removeAt(0)
    redoHistory.clear()
  }

  fun updateSelectedPlacement(transform: (SmartSignaturePlacement) -> SmartSignaturePlacement) {
    val idx = placements.indexOfFirst { it.id == selectedPlacementId }
    if (idx >= 0) {
      placements[idx] = transform(placements[idx])
    }
  }

  fun enterLivePreview(sigBmp: Bitmap) {
    originalSignatureBitmap = sigBmp
    if (placements.isEmpty()) {
      val initial =
        SmartSignaturePlacement(
          pageIndex = currentPage,
          inkColorInt = drawInkColor.toArgb(),
        )
      placements.add(initial)
      selectedPlacementId = initial.id
    }
    stage = 1
  }

  fun runAiDocumentAnalysis() {
    val bmp = pageBitmap
    if (bmp == null) {
      aiError = "Page is still loading. Please wait."
      return
    }
    if (!isOnline) {
      aiError = "Offline mode: AI analysis requires internet. On-device Auto Contrast & manual placement remain active."
      return
    }
    if (!hasAiConsent) {
      showAiConsentDialog = true
      return
    }
    val consume = allowanceManager.consumeOnAccepted(OnlineFeatureQuota.AI_SMART_SIGNATURE)
    sigQuotaSnapshot = allowanceManager.getSnapshot(OnlineFeatureQuota.AI_SMART_SIGNATURE)
    if (consume == QuotaConsumeResult.INSUFFICIENT_QUOTA) {
      aiError =
        "Today's 10 free AI Smart Signature analyses are finished and you have 0 saved credits. Visit the Rewards Center on Home to earn optional credits, or place & style manually."
      return
    }
    aiError = null
    isAnalyzing = true
    scope.launch {
      runCatching {
        AiSignatureEngine.analyzeDocumentPageWithAi(bmp)
      }.onSuccess { result ->
        isAnalyzing = false
        aiAnalysis = result
        // Apply first suggestion preview automatically while letting user review & adjust
        val first = result.suggestions.firstOrNull()
        if (first != null) {
          pushUndoSnapshot()
          val parsedInk =
            runCatching { AndroidColor.parseColor(result.recommendedInkHex) }
              .getOrDefault(drawInkColor.toArgb())
          updateSelectedPlacement {
            it.copy(
              normCenterX = first.normCenterX,
              normCenterY = first.normCenterY,
              widthFraction = first.widthFraction,
              rotationDegrees = first.rotationDegrees,
              inkColorInt = parsedInk,
            )
          }
        }
      }.onFailure { err ->
        isAnalyzing = false
        aiError = "AI analysis unavailable (${err.message ?: "network error"}). You can still place & style manually."
      }
    }
  }

  BackHandler {
    if (stage == 1) stage = 0 else onBack()
  }

  Scaffold(
    containerColor = Color.Transparent,
    topBar = {
      TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
        navigationIcon = {
          PocketBounceIconButton(
            onClick = { if (stage == 1) stage = 0 else onBack() },
            modifier = Modifier.size(48.dp),
          ) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
          }
        },
        title = {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              text = "AI Smart Signature",
              style = MaterialTheme.typography.titleLarge,
              fontWeight = FontWeight.Bold,
            )
            PocketStatusPill(
              text = if (stage == 0) "CREATE" else "PREVIEW",
              containerColor = MaterialTheme.colorScheme.primaryContainer,
              contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            )
          }
        },
        actions = {
          if (stage == 1) {
            PocketBounceIconButton(
              onClick = { showBeforePreview = !showBeforePreview },
              modifier = Modifier.size(48.dp).testTag("ai_sig_before_after_toggle"),
            ) {
              Icon(
                Icons.Rounded.Compare,
                contentDescription = "Before / After Preview",
                tint = if (showBeforePreview) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
              )
            }
          }
        },
      )
    },
  ) { innerPadding ->
    AnimatedContent(
      targetState = stage,
      transitionSpec = { PocketMotionSpecs.contentSwapTransform(reducedMotion) },
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      label = "ai_sig_stage_transition",
    ) { currentStage ->
      if (currentStage == 0) {
        // STAGE 0: CREATE / UPLOAD / TYPE / SAVED OWN SIGNATURE
        Column(modifier = Modifier.fillMaxSize()) {
          TabRow(selectedTabIndex = createTab) {
            Tab(selected = createTab == 0, onClick = { createTab = 0 }, text = { Text("Draw") }, icon = { Icon(Icons.Rounded.Draw, null, Modifier.size(18.dp)) })
            Tab(selected = createTab == 1, onClick = { createTab = 1 }, text = { Text("Upload") }, icon = { Icon(Icons.Rounded.Image, null, Modifier.size(18.dp)) })
            Tab(selected = createTab == 2, onClick = { createTab = 2 }, text = { Text("Type") }, icon = { Icon(Icons.Rounded.TextFields, null, Modifier.size(18.dp)) })
            Tab(selected = createTab == 3, onClick = { createTab = 3 }, text = { Text("Saved") }, icon = { Icon(Icons.Rounded.FolderOpen, null, Modifier.size(18.dp)) })
          }

          AnimatedContent(
            targetState = createTab,
            transitionSpec = { PocketMotionSpecs.contentSwapTransform(reducedMotion) },
            modifier = Modifier.fillMaxSize(),
            label = "ai_sig_create_tab",
          ) { activeCreateTab ->
          Column(
            modifier =
              Modifier.fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            when (activeCreateTab) {
              0 -> {
                // Draw own signature
                Text("Draw your own signature", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Box(
                  modifier =
                    Modifier.fillMaxWidth()
                      .height(210.dp)
                      .clip(RoundedCornerShape(14.dp))
                      .background(if (drawInkColor == Color(0xFFF8FAFC)) Color(0xFF1E293B) else Color.White)
                      .border(1.5.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                      .pointerInput(Unit) {
                        detectDragGestures(
                          onDragStart = { pos -> activeStroke = listOf(pos) },
                          onDrag = { change, _ ->
                            change.consume()
                            activeStroke = activeStroke + change.position
                          },
                          onDragEnd = {
                            if (activeStroke.size > 1) drawnStrokes.add(activeStroke)
                            activeStroke = emptyList()
                          },
                        )
                      }
                      .testTag("ai_sig_draw_canvas"),
                ) {
                  Canvas(modifier = Modifier.fillMaxSize()) {
                    fun drawPath(pts: List<Offset>) {
                      if (pts.size < 2) return
                      val p = Path().apply {
                        moveTo(pts.first().x, pts.first().y)
                        pts.drop(1).forEach { lineTo(it.x, it.y) }
                      }
                      drawPath(
                        path = p,
                        color = drawInkColor,
                        style = Stroke(width = drawThickness, cap = StrokeCap.Round, join = StrokeJoin.Round),
                      )
                    }
                    drawnStrokes.forEach { drawPath(it) }
                    drawPath(activeStroke)
                  }
                }

                // Ink color + Thickness
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(2.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text("Ink:", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(end = 4.dp))
                  SignatureInkPresets.forEach { (label, color) ->
                    Box(
                      contentAlignment = Alignment.Center,
                      modifier = Modifier.size(48.dp).clip(CircleShape).clickable { drawInkColor = color },
                    ) {
                      Surface(
                        shape = CircleShape,
                        color = color,
                        border = BorderStroke(if (drawInkColor == color) 3.dp else 1.dp, MaterialTheme.colorScheme.primary),
                        modifier = Modifier.size(30.dp),
                      ) {}
                    }
                  }
                  Spacer(Modifier.weight(1f))
                  TextButton(onClick = { if (drawnStrokes.isNotEmpty()) drawnStrokes.removeAt(drawnStrokes.lastIndex) }) {
                    Text("Undo")
                  }
                  TextButton(onClick = { drawnStrokes.clear() }) {
                    Text("Clear")
                  }
                }

                Text("Stroke Thickness (${drawThickness.toInt()}px)", style = MaterialTheme.typography.labelMedium)
                Slider(value = drawThickness, onValueChange = { drawThickness = it }, valueRange = 3f..16f)

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                  PocketOutlinedActionButton(
                    enabled = drawnStrokes.isNotEmpty(),
                    onClick = {
                      val bmp = renderDrawnStrokesToBitmap(drawnStrokes, drawInkColor.toArgb(), drawThickness)
                      AiSignatureEngine.saveSignatureToVault(context, bmp)
                      savedSignatureFiles = AiSignatureEngine.listSavedSignatures(context)
                      Toast.makeText(context, "Signature saved for future documents", Toast.LENGTH_SHORT).show()
                    },
                    text = "Save",
                    idleIcon = Icons.Rounded.BookmarkAdd,
                    modifier = Modifier.weight(1f),
                  )
                  PocketActionButton(
                    enabled = drawnStrokes.isNotEmpty(),
                    onClick = {
                      val bmp = renderDrawnStrokesToBitmap(drawnStrokes, drawInkColor.toArgb(), drawThickness)
                      enterLivePreview(bmp)
                    },
                    text = "Continue to Preview",
                    idleIcon = Icons.Rounded.AutoAwesome,
                    modifier = Modifier.weight(1.4f).testTag("ai_sig_continue_draw"),
                  )
                }
              }

              1 -> {
                // Upload own signature image
                Text("Upload an image of your own signature", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  Text("Auto-clean paper background", style = MaterialTheme.typography.bodyMedium)
                  Switch(checked = removeUploadBg, onCheckedChange = { removeUploadBg = it })
                }
                PocketOutlinedActionButton(
                  onClick = {
                    uploadSigLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                  },
                  text = "Choose Signature Image",
                  idleIcon = Icons.Rounded.Image,
                  modifier = Modifier.fillMaxWidth(),
                )
                AnimatedVisibility(
                  visible = originalSignatureBitmap != null,
                  enter = PocketMotionSpecs.panelEnter(reducedMotion),
                  exit = PocketMotionSpecs.panelExit(reducedMotion),
                ) {
                  originalSignatureBitmap?.let { bmp ->
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                      Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth().height(150.dp),
                      ) {
                        Image(
                          bitmap = bmp.asImageBitmap(),
                          contentDescription = "Uploaded signature preview",
                          contentScale = ContentScale.Fit,
                          modifier = Modifier.fillMaxSize().padding(12.dp),
                        )
                      }
                      PocketActionButton(
                        onClick = { enterLivePreview(bmp) },
                        text = "Use Uploaded Signature",
                        modifier = Modifier.fillMaxWidth(),
                      )
                    }
                  }
                }
              }

              2 -> {
                // Type own name
                Text("Type your own name", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                  value = typedName,
                  onValueChange = { typedName = it },
                  singleLine = true,
                  label = { Text("Your full name or initials") },
                  placeholder = { Text("e.g., Alex Morgan") },
                  modifier = Modifier.fillMaxWidth(),
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  items(TypedSignatureStyle.entries) { style ->
                    FilterChip(
                      selected = typedStyle == style,
                      onClick = { typedStyle = style },
                      label = { Text(style.label) },
                    )
                  }
                }
                val previewBmp =
                  remember(typedName, typedStyle, drawInkColor) {
                    if (typedName.isBlank()) null
                    else AiSignatureEngine.renderTypedSignatureBitmap(typedName, typedStyle, drawInkColor.toArgb())
                  }
                AnimatedVisibility(
                  visible = previewBmp != null,
                  enter = PocketMotionSpecs.panelEnter(reducedMotion),
                  exit = PocketMotionSpecs.panelExit(reducedMotion),
                ) {
                  if (previewBmp != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                      Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth().height(120.dp),
                      ) {
                        Image(
                          bitmap = previewBmp.asImageBitmap(),
                          contentDescription = "Typed signature preview",
                          contentScale = ContentScale.Fit,
                          modifier = Modifier.fillMaxSize().padding(12.dp),
                        )
                      }
                      PocketActionButton(
                        onClick = { enterLivePreview(previewBmp) },
                        text = "Continue to Preview",
                        idleIcon = Icons.Rounded.AutoAwesome,
                        modifier = Modifier.fillMaxWidth(),
                      )
                    }
                  }
                }
              }

              3 -> {
                // Saved Signatures Vault
                Text("Saved Signatures", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (savedSignatureFiles.isEmpty()) {
                  PocketEmptyStateCard(
                    icon = Icons.Rounded.Draw,
                    title = "No Saved Signatures",
                    subtitle = "No saved signatures yet. Draw a signature and tap Save to reuse it on future documents.",
                    primaryCtaText = "Draw Signature",
                    primaryCtaIcon = Icons.Rounded.Draw,
                    onPrimaryCta = { createTab = 0 },
                  )
                } else {
                  savedSignatureFiles.forEach { file ->
                    val bmp = remember(file.absolutePath) { BitmapFactory.decodeFile(file.absolutePath) }
                    if (bmp != null) {
                      SketchCard(
                        seed = file.name.hashCode(),
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { enterLivePreview(bmp) },
                      ) {
                        Row(
                          modifier = Modifier.fillMaxWidth().padding(12.dp),
                          verticalAlignment = Alignment.CenterVertically,
                          horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                          Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Saved signature",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.height(60.dp).weight(1f),
                          )
                          PocketBounceIconButton(
                            onClick = {
                              file.delete()
                              savedSignatureFiles = AiSignatureEngine.listSavedSignatures(context)
                            },
                            modifier = Modifier.size(48.dp),
                          ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete saved signature")
                          }
                        }
                      }
                    }
                  }
                }
              }
            }
          }
          }
        }
      } else {
        // STAGE 1: AI DOCUMENT ANALYSIS & LIVE PREVIEW WORKSPACE
        val activePlacement = placements.firstOrNull { it.id == selectedPlacementId }
        val bgLuminance =
          remember(pageBitmap, activePlacement?.normCenterX, activePlacement?.normCenterY, activePlacement?.widthFraction) {
            val bmp = pageBitmap
            val pl = activePlacement
            if (bmp != null && pl != null) {
              AiSignatureEngine.detectRegionBackgroundLuminance(bmp, pl.normCenterX, pl.normCenterY, pl.widthFraction)
            } else {
              1f
            }
          }

        Column(
          modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          // AI Analyze & Page Switcher Row
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            PocketActionButton(
              onClick = { runAiDocumentAnalysis() },
              enabled = !isAnalyzing && pageBitmap != null,
              actionState = if (isAnalyzing) AnimatedActionState.LOADING else AnimatedActionState.IDLE,
              idleIcon = Icons.Rounded.AutoAwesome,
              text = "AI Analyze (${sigQuotaSnapshot.freeRemainingToday}/${sigQuotaSnapshot.dailyLimit})",
              loadingText = "Analyzing…",
              modifier = Modifier.testTag("ai_sig_analyze_button"),
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
              PocketBounceIconButton(
                enabled = currentPage > 0,
                onClick = { currentPage-- },
                modifier = Modifier.size(48.dp),
              ) {
                Icon(Icons.AutoMirrored.Rounded.NavigateBefore, contentDescription = "Previous page")
              }
              Text(
                "Page ${currentPage + 1}/${pdf.pageCount.coerceAtLeast(1)}",
                style = PocketNumericTextStyle.copy(fontSize = MaterialTheme.typography.labelLarge.fontSize),
              )
              PocketBounceIconButton(
                enabled = currentPage < pdf.pageCount - 1,
                onClick = { currentPage++ },
                modifier = Modifier.size(48.dp),
              ) {
                Icon(Icons.AutoMirrored.Rounded.NavigateNext, contentDescription = "Next page")
              }
            }
          }

          AiScanSweepBar(
            isActive = isAnalyzing,
            label = "Analyzing document layout & ink…",
            modifier = Modifier.fillMaxWidth(),
          )

          AnimatedVisibility(
            visible = aiError != null,
            enter = PocketMotionSpecs.panelEnter(reducedMotion),
            exit = PocketMotionSpecs.panelExit(reducedMotion),
          ) {
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = MaterialTheme.colorScheme.errorContainer,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text = aiError.orEmpty(),
                modifier = Modifier.padding(10.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
              )
            }
          }

          // AI Analysis Summary & Placement Suggestion Chips
          AnimatedVisibility(
            visible = aiAnalysis != null,
            enter = PocketMotionSpecs.panelEnter(reducedMotion),
            exit = PocketMotionSpecs.panelExit(reducedMotion),
          ) {
            aiAnalysis?.let { analysis ->
              SketchCard(seed = 77, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                  Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PocketStatusPill(
                      text = "BG: ${analysis.backgroundTone.uppercase()}",
                      containerColor = MaterialTheme.colorScheme.secondaryContainer,
                      contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                    PocketStatusPill(
                      text = "Ink: ${analysis.recommendedInkName}",
                      containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                      contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    )
                  }
                  Text(analysis.summary, style = MaterialTheme.typography.bodySmall)
                  LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(analysis.suggestions) { suggestion ->
                      FilterChip(
                        selected = false,
                        onClick = {
                          pushUndoSnapshot()
                          updateSelectedPlacement {
                            it.copy(
                              pageIndex = currentPage,
                              normCenterX = suggestion.normCenterX,
                              normCenterY = suggestion.normCenterY,
                              widthFraction = suggestion.widthFraction,
                              rotationDegrees = suggestion.rotationDegrees,
                            )
                          }
                        },
                        label = { Text(suggestion.label) },
                      )
                    }
                  }
                }
              }
            }
          }

          // Interactive Live PDF Page Preview
          BoxWithConstraints(
            modifier =
              Modifier.fillMaxWidth()
                .aspectRatio(0.72f)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .border(1.5.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp)),
          ) {
            val containerW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
            val containerH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
            val density = LocalDensity.current

            if (isLoadingPage) {
              CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            } else {
              AnimatedContent(
                targetState = currentPage to pageBitmap,
                transitionSpec = {
                  val ms = PocketMotionSpecs.duration(140, reducedMotion)
                  fadeIn(tween(ms)) togetherWith fadeOut(tween((ms * 0.7f).toInt().coerceAtLeast(1)))
                },
                label = "ai_sig_page_crossfade",
                modifier = Modifier.fillMaxSize(),
              ) { (_, bmp) ->
                if (bmp != null) {
                  Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "PDF page preview",
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier.fillMaxSize(),
                  )
                } else {
                  Box(modifier = Modifier.fillMaxSize())
                }
              }

              // Render placements on current page (unless Before Preview is active)
              if (!showBeforePreview && originalSignatureBitmap != null) {
                placements.filter { it.pageIndex == currentPage }.forEach { pl ->
                  val isSelected = pl.id == selectedPlacementId
                  val styledBmp =
                    remember(originalSignatureBitmap, pl, bgLuminance) {
                      AiSignatureEngine.renderStyledSignatureBitmap(
                        originalSignature = originalSignatureBitmap!!,
                        inkColorInt = pl.inkColorInt,
                        autoContrast = pl.autoContrast,
                        backgroundLuminance = bgLuminance,
                        opacity = pl.opacity,
                        rotationDegrees = pl.rotationDegrees,
                      )
                    }
                  val sigWpx = (containerW * pl.widthFraction).coerceIn(48f, containerW * 0.85f)
                  val ratio = styledBmp.height.toFloat() / styledBmp.width.coerceAtLeast(1)
                  val sigHpx = sigWpx * ratio
                  val offsetX = (pl.normCenterX * containerW - sigWpx / 2f).roundToInt()
                  val offsetY = (pl.normCenterY * containerH - sigHpx / 2f).roundToInt()

                  Box(
                    modifier =
                      Modifier.offset { IntOffset(offsetX, offsetY) }
                        .size(
                          width = with(density) { sigWpx.toDp() },
                          height = with(density) { sigHpx.toDp() },
                        )
                        .border(
                          width = if (isSelected) 1.5.dp else 0.dp,
                          color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                          shape = RoundedCornerShape(4.dp),
                        )
                        .pointerInput(pl.id) {
                          detectTransformGestures { _, pan, zoom, rotation ->
                            selectedPlacementId = pl.id
                            val idx = placements.indexOfFirst { it.id == pl.id }
                            if (idx >= 0) {
                              val cur = placements[idx]
                              placements[idx] =
                                cur.copy(
                                  normCenterX = (cur.normCenterX + pan.x / containerW).coerceIn(0.08f, 0.92f),
                                  normCenterY = (cur.normCenterY + pan.y / containerH).coerceIn(0.08f, 0.92f),
                                  widthFraction = (cur.widthFraction * zoom).coerceIn(0.12f, 0.65f),
                                  rotationDegrees = (cur.rotationDegrees + rotation).coerceIn(-45f, 45f),
                                )
                            }
                          }
                        },
                  ) {
                    Image(
                      bitmap = styledBmp.asImageBitmap(),
                      contentDescription = "Signature placement",
                      contentScale = ContentScale.Fit,
                      modifier = Modifier.fillMaxSize(),
                    )
                  }
                }
              }

              androidx.compose.animation.AnimatedVisibility(
                visible = showBeforePreview,
                enter = fadeIn(tween(PocketMotionSpecs.duration(160, reducedMotion))),
                exit = fadeOut(tween(PocketMotionSpecs.duration(120, reducedMotion))),
                modifier = Modifier.align(Alignment.TopCenter).padding(8.dp),
              ) {
                Surface(
                  color = Color.Black.copy(alpha = 0.7f),
                  shape = RoundedCornerShape(8.dp),
                ) {
                  Text(
                    "BEFORE (Original Page)",
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                  )
                }
              }
            }
          }

          // Editing Controls Panel
          AnimatedVisibility(
            visible = activePlacement != null,
            enter = PocketMotionSpecs.panelEnter(reducedMotion),
            exit = PocketMotionSpecs.panelExit(reducedMotion),
          ) {
          activePlacement?.let { activePlacement ->
            SketchCard(seed = 41, modifier = Modifier.fillMaxWidth()) {
              Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // Toolbar: Undo, Redo, Add Another, Reset, Remove
                Row(
                  modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  PocketBounceIconButton(
                    enabled = undoHistory.isNotEmpty(),
                    onClick = {
                      redoHistory.add(placements.toList())
                      val prev = undoHistory.removeAt(undoHistory.lastIndex)
                      placements.clear()
                      placements.addAll(prev)
                    },
                    modifier = Modifier.size(48.dp),
                  ) {
                    Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo")
                  }
                  PocketBounceIconButton(
                    enabled = redoHistory.isNotEmpty(),
                    onClick = {
                      undoHistory.add(placements.toList())
                      val next = redoHistory.removeAt(redoHistory.lastIndex)
                      placements.clear()
                      placements.addAll(next)
                    },
                    modifier = Modifier.size(48.dp),
                  ) {
                    Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = "Redo")
                  }
                  PocketOutlinedActionButton(
                    onClick = {
                      pushUndoSnapshot()
                      val added =
                        SmartSignaturePlacement(
                          pageIndex = currentPage,
                          normCenterX = 0.5f,
                          normCenterY = 0.5f,
                          inkColorInt = activePlacement.inkColorInt,
                        )
                      placements.add(added)
                      selectedPlacementId = added.id
                    },
                    text = "Add Copy",
                    idleIcon = Icons.Rounded.Add,
                  )
                  PocketBounceIconButton(
                    onClick = {
                      pushUndoSnapshot()
                      updateSelectedPlacement {
                        it.copy(normCenterX = 0.72f, normCenterY = 0.84f, widthFraction = 0.28f, rotationDegrees = 0f, opacity = 1f)
                      }
                    },
                    modifier = Modifier.size(48.dp),
                  ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Reset placement")
                  }
                  PocketBounceIconButton(
                    onClick = {
                      pushUndoSnapshot()
                      placements.removeAll { it.id == activePlacement.id }
                      selectedPlacementId = placements.firstOrNull()?.id
                    },
                    modifier = Modifier.size(48.dp),
                  ) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove signature")
                  }
                }

                // Auto Contrast & Ink Color
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  Text("Auto Contrast & Blend", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                  Switch(
                    checked = activePlacement.autoContrast,
                    onCheckedChange = { checked ->
                      pushUndoSnapshot()
                      updateSelectedPlacement { it.copy(autoContrast = checked) }
                    },
                  )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                  Text("Ink:", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(end = 4.dp))
                  SignatureInkPresets.forEach { (_, color) ->
                    val argb = color.toArgb()
                    Box(
                      contentAlignment = Alignment.Center,
                      modifier =
                        Modifier.size(48.dp).clip(CircleShape).clickable {
                          pushUndoSnapshot()
                          updateSelectedPlacement { it.copy(inkColorInt = argb) }
                        },
                    ) {
                      Surface(
                        shape = CircleShape,
                        color = color,
                        border = BorderStroke(if (activePlacement.inkColorInt == argb) 3.dp else 1.dp, MaterialTheme.colorScheme.primary),
                        modifier = Modifier.size(28.dp),
                      ) {}
                    }
                  }
                }

                Text("Size (${(activePlacement.widthFraction * 100).toInt()}%)", style = MaterialTheme.typography.labelMedium)
                Slider(
                  value = activePlacement.widthFraction,
                  onValueChange = { v -> updateSelectedPlacement { it.copy(widthFraction = v) } },
                  valueRange = 0.12f..0.60f,
                )

                Text("Rotation (${activePlacement.rotationDegrees.toInt()}°)", style = MaterialTheme.typography.labelMedium)
                Slider(
                  value = activePlacement.rotationDegrees,
                  onValueChange = { v -> updateSelectedPlacement { it.copy(rotationDegrees = v) } },
                  valueRange = -45f..45f,
                )

                Text("Opacity (${(activePlacement.opacity * 100).toInt()}%)", style = MaterialTheme.typography.labelMedium)
                Slider(
                  value = activePlacement.opacity,
                  onValueChange = { v -> updateSelectedPlacement { it.copy(opacity = v) } },
                  valueRange = 0.2f..1.0f,
                )
              }
            }
          }
          }

          // Apply & Export Signed Copy CTA
          PocketActionButton(
            enabled = !isExporting && placements.isNotEmpty() && originalSignatureBitmap != null,
            actionState =
              when {
                isExporting -> AnimatedActionState.LOADING
                exportedSignedFile != null -> AnimatedActionState.SUCCESS
                else -> AnimatedActionState.IDLE
              },
            idleIcon = Icons.Rounded.Check,
            text = "Apply & Save Signed Copy",
            loadingText = "Applying Signature…",
            successText = "Signed Copy Ready",
            onClick = {
              val sigBmp = originalSignatureBitmap ?: return@PocketActionButton
              isExporting = true
              scope.launch {
                runCatching {
                  val sourceFile = File(pdf.filePath)
                  val baseName = pdf.displayName.removeSuffix(".pdf")
                  val outFile = File(context.cacheDir, "${baseName}_Signed_${System.currentTimeMillis()}.pdf")
                  AiSignatureEngine.applySmartSignaturesToCopy(
                    sourcePdf = sourceFile,
                    outputPdf = outFile,
                    originalSignature = sigBmp,
                    placements = placements.toList(),
                    pageLuminanceProvider = { _, _ -> bgLuminance },
                  )
                }.onSuccess { signedFile ->
                  isExporting = false
                  exportedSignedFile = signedFile
                  onImportSignedPdfCopy(signedFile)
                }.onFailure { err ->
                  isExporting = false
                  Toast.makeText(context, "Export failed: ${err.message}", Toast.LENGTH_LONG).show()
                }
              }
            },
            modifier = Modifier.fillMaxWidth().height(54.dp).testTag("ai_sig_apply_button"),
          )
          Spacer(Modifier.height(16.dp))
        }
      }
    }
  }

  // Explicit Privacy Consent Dialog before uploading PDF page to Firebase AI Logic
  if (showAiConsentDialog) {
    AlertDialog(
      onDismissRequest = { showAiConsentDialog = false },
      title = { Text("AI Document Analysis") },
      text = {
        Text(
          "To suggest optimal signature placement, contrast, and visual matching, only the current PDF page image will be sent securely over HTTPS to our cloud service. Pocket PDF does not store your document on any server.\n\nYour own signature is never generated or imitated by AI."
        )
      },
      confirmButton = {
        PocketActionButton(
          onClick = {
            hasAiConsent = true
            showAiConsentDialog = false
            runAiDocumentAnalysis()
          },
          text = "Analyze Page",
          idleIcon = Icons.Rounded.AutoAwesome,
        )
      },
      dismissButton = {
        TextButton(onClick = { showAiConsentDialog = false }) { Text("Cancel") }
      },
    )
  }

  // Export Complete Dialog (Save / Download / Share / Print / Preserves Original)
  exportedSignedFile?.let { signedFile ->
    AlertDialog(
      onDismissRequest = { exportedSignedFile = null },
      title = { Text("Signed PDF Ready") },
      text = {
        Text(
          "Your signed copy has been created and added to History. The original PDF remains completely untouched."
        )
      },
      confirmButton = {
        PocketActionButton(
          onClick = {
            exportedSignedFile = null
            onBack()
          },
          text = "Done",
          idleIcon = Icons.Rounded.Check,
        )
      },
      dismissButton = {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          PocketBounceIconButton(onClick = { saveAsDocumentLauncher.launch(signedFile.name) }, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Rounded.SaveAlt, contentDescription = "Save to device")
          }
          PocketBounceIconButton(
            onClick = {
              val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", signedFile)
              val share =
                Intent(Intent.ACTION_SEND).apply {
                  type = "application/pdf"
                  putExtra(Intent.EXTRA_STREAM, uri)
                  addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
              context.startActivity(Intent.createChooser(share, "Share signed PDF"))
            },
            modifier = Modifier.size(48.dp),
          ) {
            Icon(Icons.Rounded.Share, contentDescription = "Share signed PDF")
          }
          PocketBounceIconButton(onClick = { onPrintPdf(signedFile) }, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Rounded.Print, contentDescription = "Print signed PDF")
          }
        }
      },
    )
  }
}

private fun renderDrawnStrokesToBitmap(
  strokes: List<List<Offset>>,
  inkColorInt: Int,
  thickness: Float,
): Bitmap {
  var minX = Float.MAX_VALUE
  var minY = Float.MAX_VALUE
  var maxX = Float.MIN_VALUE
  var maxY = Float.MIN_VALUE
  strokes.flatten().forEach { pt ->
    if (pt.x < minX) minX = pt.x
    if (pt.y < minY) minY = pt.y
    if (pt.x > maxX) maxX = pt.x
    if (pt.y > maxY) maxY = pt.y
  }
  if (minX == Float.MAX_VALUE) {
    return Bitmap.createBitmap(200, 100, Bitmap.Config.ARGB_8888)
  }
  val pad = 28f
  val w = ((maxX - minX) + pad * 2).toInt().coerceAtLeast(120)
  val h = ((maxY - minY) + pad * 2).toInt().coerceAtLeast(80)
  val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
  val canvas = AndroidCanvas(bmp)
  val paint =
    AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
      color = inkColorInt
      style = AndroidPaint.Style.STROKE
      strokeWidth = thickness * 1.4f
      strokeCap = AndroidPaint.Cap.ROUND
      strokeJoin = AndroidPaint.Join.ROUND
    }
  strokes.forEach { pts ->
    if (pts.size > 1) {
      val path = AndroidPath().apply {
        moveTo(pts.first().x - minX + pad, pts.first().y - minY + pad)
        pts.drop(1).forEach { lineTo(it.x - minX + pad, it.y - minY + pad) }
      }
      canvas.drawPath(path, paint)
    }
  }
  return bmp
}
