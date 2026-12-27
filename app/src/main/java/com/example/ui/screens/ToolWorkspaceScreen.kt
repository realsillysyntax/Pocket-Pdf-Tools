package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import com.example.security.PdfPasswordPolicy
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ManagedPdfEntity
import com.example.pdf.CompressionQuality
import com.example.pdf.CompressionReport
import com.example.ui.components.PocketStatusPill
import com.example.ui.components.sharePdfFile
import com.example.ui.theme.AiScanSweepBar
import com.example.ui.theme.PocketActionButton
import com.example.ui.theme.PocketBounceIconButton
import com.example.ui.theme.PocketMotionSpecs
import com.example.ui.theme.PocketNumericTextStyle
import com.example.ui.theme.PocketOutlinedActionButton
import com.example.ui.theme.PocketTonalActionButton
import com.example.ui.theme.SketchCard
import com.example.ui.theme.pocketPressScale
import com.example.ui.theme.rememberPrefersReducedMotion
import com.example.ui.theme.sketchPaperBackground
import java.io.File
import kotlinx.coroutines.launch

enum class DedicatedWorkspaceMode(val title: String) {
  COMPRESS("Compress PDF"),
  SPLIT("Split PDF"),
  MERGE("Merge PDFs"),
  LOCK("Lock PDF"),
  UNLOCK("Unlock PDF"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolWorkspaceScreen(
  mode: DedicatedWorkspaceMode,
  sourceFiles: List<File>,
  onBack: () -> Unit,
  onRenderFilePage: suspend (File, Int) -> Bitmap?,
  onGetPageCount: suspend (File) -> Int,
  onExecuteCompress: suspend (File, CompressionQuality) -> Pair<ManagedPdfEntity, CompressionReport>,
  onExecuteSplit: suspend (File, Int, Int, String) -> ManagedPdfEntity,
  onExecuteMerge: suspend (List<File>, String) -> ManagedPdfEntity,
  onExecuteLock: suspend (File, String) -> ManagedPdfEntity,
  onExecuteUnlock: suspend (File, String) -> ManagedPdfEntity,
  onOpenPreview: (Long) -> Unit,
  onDownloadCopy: (ManagedPdfEntity, Uri) -> Unit,
  onPrintPdf: (ManagedPdfEntity) -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val reducedMotion = rememberPrefersReducedMotion()

  val primaryFile = sourceFiles.firstOrNull()
  var previewBitmap by remember(primaryFile) { mutableStateOf<Bitmap?>(null) }
  var pageCount by remember(primaryFile) { mutableStateOf(1) }
  var isProcessing by remember { mutableStateOf(false) }
  var errorMessage by remember { mutableStateOf<String?>(null) }

  // Completed result state -> unlocks Final Actions (Preview, Save, Download, Print, Share)
  var completedPdf by remember { mutableStateOf<ManagedPdfEntity?>(null) }
  var resultSummary by remember { mutableStateOf<String?>(null) }

  // Merge reorderable list with stable unique keys so LazyColumn animateItem works cleanly
  val mergeFiles =
    remember(sourceFiles) {
      mutableStateListOf<Pair<String, File>>().apply {
        sourceFiles.forEachIndexed { i, f -> add("${i}_${f.absolutePath}" to f) }
      }
    }
  var mergeOutputName by remember { mutableStateOf("Merged_${System.currentTimeMillis() / 1000}") }

  // Compress state
  var selectedQuality by remember { mutableStateOf(CompressionQuality.MEDIUM) }

  // Split state
  var splitStart by remember { mutableStateOf("1") }
  var splitEnd by remember { mutableStateOf("1") }
  var splitOutputName by remember(primaryFile) {
    mutableStateOf("${primaryFile?.nameWithoutExtension ?: "Document"}_split")
  }

  // Lock / Unlock state
  var password by remember { mutableStateOf("") }

  val downloadLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
      val pdf = completedPdf
      if (uri != null && pdf != null) {
        onDownloadCopy(pdf, uri)
      }
    }

  LaunchedEffect(primaryFile) {
    if (primaryFile != null && primaryFile.exists()) {
      pageCount = onGetPageCount(primaryFile).coerceAtLeast(1)
      splitEnd = pageCount.toString()
      previewBitmap = onRenderFilePage(primaryFile, 0)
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
          Column {
            Text(mode.title, fontWeight = FontWeight.Bold)
            if (primaryFile != null && mode != DedicatedWorkspaceMode.MERGE) {
              Text(
                text = "${primaryFile.name} • $pageCount page(s)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        },
        navigationIcon = {
          PocketBounceIconButton(
            onClick = onBack,
            modifier = Modifier.size(48.dp).testTag("workspace_back_button"),
          ) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
          }
        },
      )
    },
    bottomBar = {
      // Contextual Bottom Editing Panel (or Final Actions Bar once completed)
      Surface(
        tonalElevation = 6.dp,
        shadowElevation = 10.dp,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        color = MaterialTheme.colorScheme.surface,
      ) {
        Column(
          modifier =
            Modifier.fillMaxWidth()
              .windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
              )
              .padding(horizontal = 16.dp, vertical = 14.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          AnimatedVisibility(
            visible = errorMessage != null,
            enter = PocketMotionSpecs.panelEnter(reducedMotion),
            exit = PocketMotionSpecs.panelExit(reducedMotion),
          ) {
            Text(
              text = errorMessage ?: "",
              color = MaterialTheme.colorScheme.error,
              style = MaterialTheme.typography.bodySmall,
              fontWeight = FontWeight.SemiBold,
            )
          }

          val panelStage =
            when {
              completedPdf != null -> 2
              isProcessing -> 1
              else -> 0
            }

          AnimatedContent(
            targetState = panelStage,
            transitionSpec = { PocketMotionSpecs.contentSwapTransform(reducedMotion) },
            label = "workspace_bottom_stage",
          ) { stage ->
            val resultPdf = completedPdf
            if (stage == 2 && resultPdf != null) {
              val badgeScale = remember { Animatable(if (reducedMotion) 1f else 0.72f) }
              LaunchedEffect(resultPdf.id) {
                if (!reducedMotion) {
                  badgeScale.animateTo(1f, animationSpec = PocketMotionSpecs.snappyBounceSpring(reducedMotion))
                }
              }
              Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Final Actions Panel: Preview | Download | Print | Share
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Icon(
                    Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier =
                      Modifier.graphicsLayer {
                        scaleX = badgeScale.value
                        scaleY = badgeScale.value
                      },
                  )
                  Text(
                    text = resultSummary ?: "Saved \"${resultPdf.displayName}\" to History",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                  )
                }
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  PocketActionButton(
                    onClick = { onOpenPreview(resultPdf.id) },
                    text = "Preview",
                    idleIcon = Icons.Rounded.Visibility,
                    modifier = Modifier.weight(1f).testTag("workspace_final_preview"),
                  )
                  PocketTonalActionButton(
                    onClick = { downloadLauncher.launch(resultPdf.displayName) },
                    text = "Download",
                    idleIcon = Icons.Rounded.Download,
                    modifier = Modifier.weight(1f).testTag("workspace_final_download"),
                  )
                }
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  PocketOutlinedActionButton(
                    onClick = { onPrintPdf(resultPdf) },
                    text = "Print",
                    idleIcon = Icons.Rounded.Print,
                    modifier = Modifier.weight(1f).testTag("workspace_final_print"),
                  )
                  PocketOutlinedActionButton(
                    onClick = { sharePdfFile(context, resultPdf) },
                    text = "Share",
                    idleIcon = Icons.Rounded.Share,
                    modifier = Modifier.weight(1f).testTag("workspace_final_share"),
                  )
                }
              }
            } else if (stage == 1) {
              AiScanSweepBar(
                isActive = isProcessing,
                label = "Processing ${mode.title}...",
                modifier = Modifier.padding(vertical = 8.dp),
              )
            } else {
              Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
              when (mode) {
              DedicatedWorkspaceMode.COMPRESS -> {
                val origKb = ((primaryFile?.length() ?: 0L) / 1024L).coerceAtLeast(1L)
                Text(
                  text = "Original Size: $origKb KB • Choose Compression Quality",
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = FontWeight.Bold,
                )
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  CompressionQuality.entries.forEach { q ->
                    val selected = selectedQuality == q
                    val pillInteraction = remember { MutableInteractionSource() }
                    val pillBg by
                      animateColorAsState(
                        targetValue =
                          if (selected) MaterialTheme.colorScheme.primary
                          else MaterialTheme.colorScheme.surfaceVariant,
                        animationSpec = tween(PocketMotionSpecs.duration(160, reducedMotion)),
                        label = "compress_pill_bg_${q.name}",
                      )
                    val pillTextColor by
                      animateColorAsState(
                        targetValue =
                          if (selected) MaterialTheme.colorScheme.onPrimary
                          else MaterialTheme.colorScheme.onSurfaceVariant,
                        animationSpec = tween(PocketMotionSpecs.duration(160, reducedMotion)),
                        label = "compress_pill_fg_${q.name}",
                      )
                    Surface(
                      shape = RoundedCornerShape(10.dp),
                      color = pillBg,
                      modifier =
                        Modifier.weight(1f)
                          .pocketPressScale(pillInteraction, pressedScale = 0.94f, reducedMotion = reducedMotion)
                          .clip(RoundedCornerShape(10.dp))
                          .clickable(interactionSource = pillInteraction, indication = ripple()) { selectedQuality = q }
                          .testTag("workspace_compress_${q.name.lowercase()}"),
                    ) {
                      Text(
                        text = q.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = pillTextColor,
                        modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
                      )
                    }
                  }
                }
                PocketActionButton(
                  enabled = primaryFile != null,
                  onClick = {
                    val file = primaryFile ?: return@PocketActionButton
                    scope.launch {
                      isProcessing = true
                      errorMessage = null
                      runCatching { onExecuteCompress(file, selectedQuality) }
                        .onSuccess { (saved, report) ->
                          completedPdf = saved
                          val oKb = (report.originalBytes / 1024L).coerceAtLeast(1L)
                          val nKb = (report.compressedBytes / 1024L).coerceAtLeast(1L)
                          resultSummary =
                            if (report.retainedOriginal) {
                              "Already optimized ($oKb KB). Original retained."
                            } else {
                              val sKb = (report.savedBytes / 1024L).coerceAtLeast(1L)
                              "Compressed: $oKb KB → $nKb KB (Saved $sKb KB / ${report.savedPercent}%)"
                            }
                        }
                        .onFailure { errorMessage = it.message ?: "Compression failed." }
                      isProcessing = false
                    }
                  },
                  text = "Compress PDF",
                  idleIcon = Icons.Rounded.Compress,
                  modifier = Modifier.fillMaxWidth().testTag("workspace_compress_action"),
                )
              }

              DedicatedWorkspaceMode.SPLIT -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  OutlinedTextField(
                    value = splitStart,
                    onValueChange = { splitStart = it.filter(Char::isDigit) },
                    label = { Text("Start Page") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                  )
                  OutlinedTextField(
                    value = splitEnd,
                    onValueChange = { splitEnd = it.filter(Char::isDigit) },
                    label = { Text("End Page") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                  )
                }
                OutlinedTextField(
                  value = splitOutputName,
                  onValueChange = { splitOutputName = it },
                  label = { Text("Output PDF Name") },
                  singleLine = true,
                  modifier = Modifier.fillMaxWidth(),
                )
                PocketActionButton(
                  enabled = primaryFile != null,
                  onClick = {
                    val file = primaryFile ?: return@PocketActionButton
                    scope.launch {
                      isProcessing = true
                      errorMessage = null
                      val s = splitStart.toIntOrNull() ?: 1
                      val e = splitEnd.toIntOrNull() ?: pageCount
                      runCatching { onExecuteSplit(file, s, e, splitOutputName) }
                        .onSuccess { saved ->
                          completedPdf = saved
                          resultSummary = "Extracted pages $s–$e into \"${saved.displayName}\""
                        }
                        .onFailure { errorMessage = it.message ?: "Split failed." }
                      isProcessing = false
                    }
                  },
                  text = "Split PDF",
                  idleIcon = Icons.Rounded.ContentCut,
                  modifier = Modifier.fillMaxWidth().testTag("workspace_split_action"),
                )
              }

              DedicatedWorkspaceMode.MERGE -> {
                OutlinedTextField(
                  value = mergeOutputName,
                  onValueChange = { mergeOutputName = it },
                  label = { Text("Merged PDF Name") },
                  singleLine = true,
                  modifier = Modifier.fillMaxWidth(),
                )
                PocketActionButton(
                  enabled = mergeFiles.size >= 2,
                  onClick = {
                    scope.launch {
                      isProcessing = true
                      errorMessage = null
                      runCatching { onExecuteMerge(mergeFiles.map { it.second }, mergeOutputName) }
                        .onSuccess { saved ->
                          completedPdf = saved
                          resultSummary = "Merged ${mergeFiles.size} PDFs into \"${saved.displayName}\""
                        }
                        .onFailure { errorMessage = it.message ?: "Merge failed." }
                      isProcessing = false
                    }
                  },
                  text = "Merge ${mergeFiles.size} PDFs",
                  idleIcon = Icons.Rounded.PictureAsPdf,
                  modifier = Modifier.fillMaxWidth().testTag("workspace_merge_action"),
                )
              }

              DedicatedWorkspaceMode.LOCK,
              DedicatedWorkspaceMode.UNLOCK -> {
                val isLock = mode == DedicatedWorkspaceMode.LOCK
                val lockValidation =
                  remember(isLock, password) {
                    if (isLock) PdfPasswordPolicy.validateNewLockPassword(password)
                    else PdfPasswordPolicy.ValidationResult.Valid
                  }
                val isPwdError =
                  isLock &&
                    password.isNotEmpty() &&
                    lockValidation is PdfPasswordPolicy.ValidationResult.Invalid
                OutlinedTextField(
                  value = password,
                  onValueChange = { password = it },
                  label = {
                    Text(
                      if (isLock) "Set AES-256 Password (min ${PdfPasswordPolicy.MIN_LENGTH} chars)"
                      else "Enter PDF Password"
                    )
                  },
                  isError = isPwdError,
                  supportingText =
                    if (isLock) {
                      {
                        val msg =
                          if (lockValidation is PdfPasswordPolicy.ValidationResult.Invalid && password.isNotEmpty()) {
                            lockValidation.reason
                          } else {
                            "AES-256 encryption: use 8+ chars with mixed letters, numbers, or symbols."
                          }
                        Text(msg)
                      }
                    } else null,
                  visualTransformation = PasswordVisualTransformation(),
                  singleLine = true,
                  modifier = Modifier.fillMaxWidth().testTag("workspace_password_input"),
                )
                val passwordReady =
                  if (isLock) lockValidation is PdfPasswordPolicy.ValidationResult.Valid
                  else password.isNotEmpty()
                PocketActionButton(
                  enabled = primaryFile != null && passwordReady,
                  onClick = {
                    val file = primaryFile ?: return@PocketActionButton
                    scope.launch {
                      isProcessing = true
                      errorMessage = null
                      runCatching {
                        if (isLock) onExecuteLock(file, password) else onExecuteUnlock(file, password)
                      }
                        .onSuccess { saved ->
                          completedPdf = saved
                          resultSummary =
                            if (isLock) "Locked copy saved as \"${saved.displayName}\""
                            else "Unlocked copy saved as \"${saved.displayName}\""
                        }
                        .onFailure { errorMessage = it.message ?: "Password operation failed." }
                      isProcessing = false
                    }
                  },
                  text = if (isLock) "Lock PDF" else "Unlock PDF",
                  idleIcon = if (isLock) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                  modifier = Modifier.fillMaxWidth().testTag("workspace_password_action"),
                )
              }
            }
              }
            }
          }
        }
      }
    },
  ) { innerPadding ->
    Box(
      modifier =
        Modifier.fillMaxSize()
          .sketchPaperBackground()
          .padding(innerPadding)
          .consumeWindowInsets(innerPadding)
          .padding(14.dp),
      contentAlignment = Alignment.Center,
    ) {
      if (mode == DedicatedWorkspaceMode.MERGE) {
        LazyColumn(
          modifier = Modifier.fillMaxSize(),
          verticalArrangement = Arrangement.spacedBy(8.dp),
          contentPadding = PaddingValues(bottom = 12.dp),
        ) {
          itemsIndexed(mergeFiles, key = { _, pair -> pair.first }) { idx, (_, file) ->
            SketchCard(seed = idx + 19, modifier = Modifier.fillMaxWidth().animateItem()) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                PocketStatusPill(
                  text = "${idx + 1}",
                  containerColor = MaterialTheme.colorScheme.primaryContainer,
                  contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Text(
                  text = file.name,
                  style = MaterialTheme.typography.titleSmall,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f),
                )
                PocketBounceIconButton(
                  enabled = idx > 0,
                  onClick = {
                    val item = mergeFiles.removeAt(idx)
                    mergeFiles.add(idx - 1, item)
                  },
                  modifier = Modifier.size(48.dp),
                ) {
                  Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move up")
                }
                PocketBounceIconButton(
                  enabled = idx < mergeFiles.lastIndex,
                  onClick = {
                    val item = mergeFiles.removeAt(idx)
                    mergeFiles.add(idx + 1, item)
                  },
                  modifier = Modifier.size(48.dp),
                ) {
                  Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move down")
                }
                PocketBounceIconButton(
                  enabled = mergeFiles.size > 2,
                  onClick = { mergeFiles.removeAt(idx) },
                  modifier = Modifier.size(48.dp),
                ) {
                  Icon(
                    Icons.Rounded.Delete,
                    contentDescription = "Remove",
                    tint = if (mergeFiles.size > 2) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                  )
                }
              }
            }
          }
        }
      } else {
        val bmp = previewBitmap
        if (bmp != null) {
          val aspect = bmp.width.toFloat() / bmp.height.coerceAtLeast(1)
          Surface(
            color = Color.White,
            shadowElevation = 4.dp,
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
          ) {
            Image(
              bitmap = bmp.asImageBitmap(),
              contentDescription = "Document preview",
              contentScale = ContentScale.Fit,
              modifier = Modifier.fillMaxWidth().aspectRatio(aspect),
            )
          }
        } else {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(
              if (mode == DedicatedWorkspaceMode.UNLOCK) Icons.Rounded.Lock else Icons.Rounded.PictureAsPdf,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(56.dp),
            )
            Text(
              text = primaryFile?.name ?: "Document Ready",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
            )
          }
        }
      }
    }
  }
}
