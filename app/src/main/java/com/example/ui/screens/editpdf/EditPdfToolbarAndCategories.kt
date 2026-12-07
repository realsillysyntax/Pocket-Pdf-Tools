package com.example.ui.screens.editpdf

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.FormatAlignLeft
import androidx.compose.material.icons.automirrored.rounded.FormatAlignRight
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FindReplace
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material.icons.rounded.FormatAlignCenter
import androidx.compose.material.icons.rounded.FormatBold
import androidx.compose.material.icons.rounded.FormatItalic
import androidx.compose.material.icons.rounded.FormatUnderlined
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Highlight
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material.icons.rounded.PanToolAlt
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.pdf.EditorFontFamily
import com.example.pdf.EditorScanProgress
import com.example.pdf.EditorScanStage
import com.example.pdf.EditorTextAlignment
import com.example.pdf.EditorToolMode
import com.example.pdf.FontMatchQuality
import com.example.pdf.ImportedCustomFont
import com.example.pdf.PageTextClassification
import com.example.pdf.PdfPageTextAnalysis
import com.example.pdf.PdfShapeType
import com.example.pdf.PdfTextEditOp
import com.example.pdf.PdfEditLayer
import com.example.pdf.PdfZoomFitMode
import com.example.pdf.TextMarkupType
import com.example.ui.theme.AiScanSweepBar
import com.example.ui.theme.AnimatedActionState
import com.example.ui.theme.PocketActionButton
import com.example.ui.theme.PocketBounceIconButton
import com.example.ui.theme.PocketMotionSpecs
import com.example.ui.theme.PocketNumericTextStyle
import com.example.ui.theme.SketchCard
import com.example.ui.theme.SketchDivider
import com.example.ui.theme.pocketPressScale
import com.example.ui.theme.rememberPrefersReducedMotion

enum class WorkspaceToolCategory(val label: String) {
  EDIT("Edit"),
  ANNOTATE("Annotate"),
  SIGN("Sign"),
  PAGES("Organize Pages"),
  AI_TOOLS("AI Tools"),
}

fun categoryForToolMode(mode: EditorToolMode): WorkspaceToolCategory? =
  when (mode) {
    EditorToolMode.REPLACE_TEXT,
    EditorToolMode.ADD_TEXT,
    EditorToolMode.TEXT_BOX,
    EditorToolMode.IMAGE -> WorkspaceToolCategory.EDIT
    EditorToolMode.MARKUP,
    EditorToolMode.DRAW,
    EditorToolMode.SHAPE -> WorkspaceToolCategory.ANNOTATE
    EditorToolMode.SIGNATURE -> WorkspaceToolCategory.SIGN
    EditorToolMode.PAGES -> WorkspaceToolCategory.PAGES
    EditorToolMode.SELECT,
    EditorToolMode.REDACT -> null
  }

@Composable
fun WorkspaceCompactTopBar(
  title: String,
  pageCount: Int,
  currentPageIndex: Int,
  hasUnsavedChanges: Boolean,
  canUndo: Boolean,
  canRedo: Boolean,
  isBusyBuilding: Boolean,
  topActionsModifier: Modifier = Modifier,
  onBack: () -> Unit,
  onUndo: () -> Unit,
  onRedo: () -> Unit,
  onPreview: () -> Unit,
  onSave: () -> Unit,
) {
  Surface(
    color = MaterialTheme.colorScheme.surface,
    tonalElevation = 1.dp,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        PocketBounceIconButton(
          onClick = onBack,
          modifier = Modifier.size(48.dp).testTag("edit_pdf_back_button"),
        ) {
          Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
        }

        Column(modifier = Modifier.weight(1f).padding(end = 4.dp)) {
          Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          if (pageCount > 0) {
            Text(
              text =
                "Page ${currentPageIndex + 1}/$pageCount" +
                  if (hasUnsavedChanges) " • Unsaved" else "",
              style = MaterialTheme.typography.labelSmall,
              color =
                if (hasUnsavedChanges) {
                  MaterialTheme.colorScheme.primary
                } else {
                  MaterialTheme.colorScheme.onSurfaceVariant
                },
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = topActionsModifier,
        ) {
          PocketBounceIconButton(
            onClick = onUndo,
            enabled = canUndo,
            modifier = Modifier.size(48.dp).testTag("edit_pdf_undo_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.Undo,
              contentDescription = "Undo",
              tint =
                if (canUndo) {
                  MaterialTheme.colorScheme.onSurface
                } else {
                  MaterialTheme.colorScheme.onSurface.copy(alpha = 0.34f)
                },
            )
          }
          PocketBounceIconButton(
            onClick = onRedo,
            enabled = canRedo,
            modifier = Modifier.size(48.dp).testTag("edit_pdf_redo_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.Redo,
              contentDescription = "Redo",
              tint =
                if (canRedo) {
                  MaterialTheme.colorScheme.onSurface
                } else {
                  MaterialTheme.colorScheme.onSurface.copy(alpha = 0.34f)
                },
            )
          }
          PocketBounceIconButton(
            onClick = onPreview,
            enabled = pageCount > 0 && !isBusyBuilding,
            modifier = Modifier.size(48.dp).testTag("edit_pdf_preview_button"),
          ) {
            Icon(Icons.Rounded.Visibility, contentDescription = "Preview Document")
          }
          PocketActionButton(
            onClick = onSave,
            enabled = pageCount > 0 && !isBusyBuilding,
            actionState = if (isBusyBuilding) AnimatedActionState.LOADING else AnimatedActionState.IDLE,
            idleIcon = Icons.Rounded.Save,
            text = "Save",
            loadingText = "Saving…",
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            modifier = Modifier.padding(end = 4.dp).testTag("edit_pdf_save_button"),
          )
        }
      }
      SketchDivider(seed = 19)
    }
  }
}

@Composable
fun WorkspaceCompactUtilityRow(
  pageCount: Int,
  currentPageIndex: Int,
  zoomScale: Float,
  fitMode: PdfZoomFitMode = PdfZoomFitMode.FIT_PAGE,
  onPrevPage: () -> Unit,
  onNextPage: () -> Unit,
  onOpenPageOrganizer: () -> Unit,
  onCycleFitMode: () -> Unit = {},
  onZoomOut: () -> Unit,
  onResetZoom: () -> Unit,
  onZoomIn: () -> Unit,
  onToggleFullScreen: () -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 1.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      PocketBounceIconButton(
        onClick = onPrevPage,
        enabled = currentPageIndex > 0,
        modifier = Modifier.size(48.dp).testTag("edit_pdf_prev_page"),
      ) {
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous page")
      }
      Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
        modifier = Modifier.clickable(onClick = onOpenPageOrganizer).testTag("edit_pdf_page_badge"),
      ) {
        Text(
          text = "${currentPageIndex + 1} / $pageCount",
          style = PocketNumericTextStyle.copy(fontSize = MaterialTheme.typography.labelLarge.fontSize),
          color = MaterialTheme.colorScheme.onPrimaryContainer,
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        )
      }
      PocketBounceIconButton(
        onClick = onNextPage,
        enabled = currentPageIndex < pageCount - 1,
        modifier = Modifier.size(48.dp).testTag("edit_pdf_next_page"),
      ) {
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next page")
      }
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
      Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
        onClick = onCycleFitMode,
        modifier = Modifier.heightIn(min = 34.dp).padding(end = 2.dp).testTag("edit_pdf_fit_mode_button"),
      ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)) {
          Text(
            text =
              when (fitMode) {
                PdfZoomFitMode.FIT_PAGE -> "Fit"
                PdfZoomFitMode.FIT_WIDTH -> "Width"
                PdfZoomFitMode.ACTUAL_SIZE -> "100%"
              },
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
          )
        }
      }
      PocketBounceIconButton(
        onClick = onZoomOut,
        enabled = zoomScale > 1f,
        modifier = Modifier.size(48.dp).testTag("edit_pdf_zoom_out"),
      ) {
        Icon(Icons.Rounded.ZoomOut, contentDescription = "Zoom out", modifier = Modifier.size(20.dp))
      }
      Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.clickable(onClick = onResetZoom),
      ) {
        Text(
          text = "${(zoomScale * 100).toInt()}%",
          style = PocketNumericTextStyle.copy(fontSize = MaterialTheme.typography.labelMedium.fontSize),
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
        )
      }
      PocketBounceIconButton(
        onClick = onZoomIn,
        enabled = zoomScale < 5f,
        modifier = Modifier.size(48.dp).testTag("edit_pdf_zoom_in"),
      ) {
        Icon(Icons.Rounded.ZoomIn, contentDescription = "Zoom in", modifier = Modifier.size(20.dp))
      }
      PocketBounceIconButton(
        onClick = onToggleFullScreen,
        modifier = Modifier.size(48.dp).testTag("edit_pdf_fullscreen_toggle"),
      ) {
        Icon(Icons.Rounded.Fullscreen, contentDescription = "Full screen workspace")
      }
    }
  }
}

@Composable
fun WorkspaceCategoryDock(
  dockListState: LazyListState,
  activeCategory: WorkspaceToolCategory?,
  selectedTool: EditorToolMode,
  canDeleteCurrentPage: Boolean,
  editTargetModifier: Modifier = Modifier,
  annotateTargetModifier: Modifier = Modifier,
  signTargetModifier: Modifier = Modifier,
  aiTargetModifier: Modifier = Modifier,
  moreTargetModifier: Modifier = Modifier,
  onSelectCategory: (WorkspaceToolCategory) -> Unit,
  onExitToolOrCategory: () -> Unit,
  onSelectTool: (EditorToolMode) -> Unit,
  onStartAddText: () -> Unit,
  onStartTextBox: () -> Unit,
  onLaunchImagePicker: () -> Unit,
  onLaunchAiFont: () -> Unit,
  onOpenSignature: () -> Unit,
  onRotateCurrentPage: () -> Unit,
  onDuplicateCurrentPage: () -> Unit,
  onInsertBlankPage: () -> Unit,
  onDeleteCurrentPage: () -> Unit,
  onOpenPageOrganizer: () -> Unit,
  onOpenMoreTools: () -> Unit,
) {
  val reducedMotion = rememberPrefersReducedMotion()

  AnimatedContent(
    targetState = activeCategory,
    transitionSpec = { PocketMotionSpecs.contentSwapTransform(reducedMotion) },
    label = "workspace_category_dock",
  ) { cat ->
    if (cat == null) {
      LazyRow(
        state = dockListState,
        modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp).testTag("edit_pdf_tool_dock"),
        contentPadding = PaddingValues(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        item {
          ToolDockPill(
            label = "Edit",
            icon = Icons.Rounded.Edit,
            selected = categoryForToolMode(selectedTool) == WorkspaceToolCategory.EDIT,
            tag = "category_edit",
            modifier = editTargetModifier,
            onClick = { onSelectCategory(WorkspaceToolCategory.EDIT) },
          )
        }
        item {
          ToolDockPill(
            label = "Annotate",
            icon = Icons.Rounded.Highlight,
            selected = categoryForToolMode(selectedTool) == WorkspaceToolCategory.ANNOTATE,
            tag = "category_annotate",
            modifier = annotateTargetModifier,
            onClick = { onSelectCategory(WorkspaceToolCategory.ANNOTATE) },
          )
        }
        item {
          ToolDockPill(
            label = "Sign",
            icon = Icons.Rounded.Draw,
            selected = selectedTool == EditorToolMode.SIGNATURE,
            tag = "category_sign",
            modifier = signTargetModifier,
            onClick = onOpenSignature,
          )
        }
        item {
          ToolDockPill(
            label = "Organize Pages",
            icon = Icons.Rounded.Layers,
            selected = false,
            tag = "category_pages",
            onClick = { onSelectCategory(WorkspaceToolCategory.PAGES) },
          )
        }
        item {
          ToolDockPill(
            label = "AI Tools",
            icon = Icons.Rounded.AutoAwesome,
            selected = categoryForToolMode(selectedTool) == WorkspaceToolCategory.AI_TOOLS,
            tag = "category_ai",
            modifier = aiTargetModifier,
            onClick = { onSelectCategory(WorkspaceToolCategory.AI_TOOLS) },
          )
        }
        item {
          ToolDockPill(
            label = "More Tools",
            icon = Icons.Rounded.MoreHoriz,
            selected = selectedTool == EditorToolMode.REDACT,
            tag = "dock_more_tools",
            modifier = moreTargetModifier,
            onClick = onOpenMoreTools,
          )
        }
      }
    } else {
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(start = 8.dp, end = 8.dp, bottom = 4.dp)
            .testTag("edit_pdf_tool_dock"),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        ToolDockPill(
          label = "Tools",
          icon = Icons.AutoMirrored.Rounded.ArrowBack,
          selected = false,
          tag = "edit_pdf_exit_tool_button",
          onClick = onExitToolOrCategory,
        )
        when (cat) {
          WorkspaceToolCategory.EDIT -> {
            ToolDockPill(
              label = "Select",
              icon = Icons.Rounded.PanToolAlt,
              selected = selectedTool == EditorToolMode.SELECT,
              tag = "dock_select",
              onClick = { onSelectTool(EditorToolMode.SELECT) },
            )
            ToolDockPill(
              label = "Edit Text",
              icon = Icons.Rounded.FindReplace,
              selected = selectedTool == EditorToolMode.REPLACE_TEXT,
              tag = "dock_replace_text",
              onClick = { onSelectTool(EditorToolMode.REPLACE_TEXT) },
            )
            ToolDockPill(
              label = "Add Text",
              icon = Icons.Rounded.TextFields,
              selected = selectedTool == EditorToolMode.ADD_TEXT,
              tag = "dock_add_text",
              onClick = onStartAddText,
            )
            ToolDockPill(
              label = "Text Box",
              icon = Icons.Rounded.CheckBoxOutlineBlank,
              selected = selectedTool == EditorToolMode.TEXT_BOX,
              tag = "dock_text_box",
              onClick = onStartTextBox,
            )
            ToolDockPill(
              label = "Image",
              icon = Icons.Rounded.AddPhotoAlternate,
              selected = selectedTool == EditorToolMode.IMAGE,
              tag = "dock_image",
              onClick = onLaunchImagePicker,
            )
          }
          WorkspaceToolCategory.ANNOTATE -> {
            ToolDockPill(
              label = "Select",
              icon = Icons.Rounded.PanToolAlt,
              selected = selectedTool == EditorToolMode.SELECT,
              tag = "dock_select",
              onClick = { onSelectTool(EditorToolMode.SELECT) },
            )
            ToolDockPill(
              label = "Markup",
              icon = Icons.Rounded.Highlight,
              selected = selectedTool == EditorToolMode.MARKUP,
              tag = "dock_markup",
              onClick = { onSelectTool(EditorToolMode.MARKUP) },
            )
            ToolDockPill(
              label = "Draw",
              icon = Icons.Rounded.Brush,
              selected = selectedTool == EditorToolMode.DRAW,
              tag = "dock_draw",
              onClick = { onSelectTool(EditorToolMode.DRAW) },
            )
            ToolDockPill(
              label = "Shapes",
              icon = Icons.Rounded.Category,
              selected = selectedTool == EditorToolMode.SHAPE,
              tag = "dock_shapes",
              onClick = { onSelectTool(EditorToolMode.SHAPE) },
            )
          }
          WorkspaceToolCategory.SIGN -> {
            ToolDockPill(
              label = "AI Sign",
              icon = Icons.Rounded.Draw,
              selected = true,
              tag = "dock_ai_sign",
              onClick = onOpenSignature,
            )
            ToolDockPill(
              label = "Select",
              icon = Icons.Rounded.PanToolAlt,
              selected = selectedTool == EditorToolMode.SELECT,
              tag = "dock_select",
              onClick = { onSelectTool(EditorToolMode.SELECT) },
            )
          }
          WorkspaceToolCategory.PAGES -> {
            ToolDockPill(
              label = "Rotate 90°",
              icon = Icons.Rounded.RotateRight,
              selected = false,
              tag = "page_quick_rotate",
              onClick = onRotateCurrentPage,
            )
            ToolDockPill(
              label = "Duplicate",
              icon = Icons.Rounded.ContentCopy,
              selected = false,
              tag = "page_quick_duplicate",
              onClick = onDuplicateCurrentPage,
            )
            ToolDockPill(
              label = "Blank Page",
              icon = Icons.Rounded.NoteAdd,
              selected = false,
              tag = "page_quick_blank",
              onClick = onInsertBlankPage,
            )
            if (canDeleteCurrentPage) {
              ToolDockPill(
                label = "Delete Page",
                icon = Icons.Rounded.Delete,
                selected = false,
                tag = "page_quick_delete",
                onClick = onDeleteCurrentPage,
              )
            }
            ToolDockPill(
              label = "All Pages",
              icon = Icons.Rounded.Layers,
              selected = false,
              tag = "dock_pages",
              onClick = onOpenPageOrganizer,
            )
          }
          WorkspaceToolCategory.AI_TOOLS -> {
            ToolDockPill(
              label = "Edit Text",
              icon = Icons.Rounded.FindReplace,
              selected = selectedTool == EditorToolMode.REPLACE_TEXT,
              tag = "dock_replace_text",
              onClick = { onSelectTool(EditorToolMode.REPLACE_TEXT) },
            )
            ToolDockPill(
              label = "AI Font",
              icon = Icons.Rounded.AutoAwesome,
              selected = false,
              tag = "dock_ai_font_match",
              onClick = onLaunchAiFont,
            )
            ToolDockPill(
              label = "AI Sign",
              icon = Icons.Rounded.Draw,
              selected = false,
              tag = "dock_ai_sign",
              onClick = onOpenSignature,
            )
            ToolDockPill(
              label = "Select",
              icon = Icons.Rounded.PanToolAlt,
              selected = selectedTool == EditorToolMode.SELECT,
              tag = "dock_select",
              onClick = { onSelectTool(EditorToolMode.SELECT) },
            )
          }
        }
      }
    }
  }
}

@Composable
fun ContextualToolControlsStrip(
  selectedTool: EditorToolMode,
  extractedSpanCount: Int,
  pageTextAnalysis: PdfPageTextAnalysis? = null,
  defaultTextFont: EditorFontFamily,
  defaultTextSizeSp: Float,
  defaultTextColorArgb: Int,
  defaultTextAlignment: EditorTextAlignment,
  drawColor: Color,
  drawWidthPt: Float,
  markupType: TextMarkupType,
  markupColor: Color,
  markupStrokeWidthPt: Float,
  shapeType: PdfShapeType,
  shapeColor: Color,
  shapeStrokeWidthPt: Float,
  redactColor: Color,
  onDefaultTextFont: (EditorFontFamily) -> Unit,
  onDefaultTextSize: (Float) -> Unit,
  onDefaultTextColor: (Int) -> Unit,
  onDefaultTextAlignment: (EditorTextAlignment) -> Unit,
  onDrawColor: (Color) -> Unit,
  onDrawWidth: (Float) -> Unit,
  onMarkupType: (TextMarkupType) -> Unit,
  onMarkupColor: (Color) -> Unit,
  onMarkupStrokeWidth: (Float) -> Unit,
  onShapeType: (PdfShapeType) -> Unit,
  onShapeColor: (Color) -> Unit,
  onShapeStrokeWidth: (Float) -> Unit,
  onRedactColor: (Color) -> Unit,
  onOpenFontLibrary: () -> Unit = {},
  onExitTool: () -> Unit,
) {
  val reducedMotion = rememberPrefersReducedMotion()
  val inkPalette =
    remember {
      listOf(Color(0xFFD61F26), Color(0xFF1D4ED8), Color(0xFF111827), Color(0xFF15803D), Color(0xFFFACC15))
    }
  val textPalette =
    remember {
      listOf(
        Color(0xFF111827).toArgb(),
        Color(0xFF1E3A8A).toArgb(),
        Color(0xFFD61F26).toArgb(),
        Color(0xFF15803D).toArgb(),
      )
    }

  AnimatedContent(
    targetState = selectedTool,
    transitionSpec = { PocketMotionSpecs.contentSwapTransform(reducedMotion) },
    label = "contextual_tool_strip",
  ) { tool ->
    when (tool) {
      EditorToolMode.ADD_TEXT,
      EditorToolMode.TEXT_BOX -> {
        Surface(
          color = MaterialTheme.colorScheme.surfaceContainerLow,
          modifier = Modifier.fillMaxWidth().testTag("contextual_toolbar_text"),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Text(
              text = if (tool == EditorToolMode.TEXT_BOX) "Tap page to place box:" else "Tap anywhere on page to type:",
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.SemiBold,
            )
            FilterChip(
              selected = false,
              onClick = {
                val all = EditorFontFamily.entries
                onDefaultTextFont(all[(all.indexOf(defaultTextFont) + 1) % all.size])
              },
              label = { Text(defaultTextFont.label.substringBefore(" ")) },
              modifier = Modifier.testTag("ctx_text_font"),
            )
            PocketBounceIconButton(
              onClick = { onDefaultTextSize((defaultTextSizeSp - 2f).coerceAtLeast(10f)) },
              modifier = Modifier.size(48.dp).testTag("ctx_text_size_down"),
            ) {
              Icon(Icons.Rounded.Remove, contentDescription = "Smaller default text")
            }
            Text("${defaultTextSizeSp.toInt()}sp", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            PocketBounceIconButton(
              onClick = { onDefaultTextSize((defaultTextSizeSp + 2f).coerceAtMost(40f)) },
              modifier = Modifier.size(48.dp).testTag("ctx_text_size_up"),
            ) {
              Icon(Icons.Rounded.Add, contentDescription = "Larger default text")
            }
            PocketBounceIconButton(
              onClick = {
                val idx = textPalette.indexOf(defaultTextColorArgb)
                onDefaultTextColor(textPalette[(idx + 1) % textPalette.size])
              },
              modifier = Modifier.size(48.dp).testTag("ctx_text_color"),
            ) {
              Box(
                modifier =
                  Modifier.size(22.dp)
                    .clip(CircleShape)
                    .background(Color(defaultTextColorArgb))
                    .border(1.5.dp, MaterialTheme.colorScheme.outline, CircleShape)
              )
            }
            PocketBounceIconButton(
              onClick = {
                val all = EditorTextAlignment.entries
                onDefaultTextAlignment(all[(all.indexOf(defaultTextAlignment) + 1) % all.size])
              },
              modifier = Modifier.size(48.dp).testTag("ctx_text_align"),
            ) {
              val alignIcon =
                when (defaultTextAlignment) {
                  EditorTextAlignment.LEFT -> Icons.AutoMirrored.Rounded.FormatAlignLeft
                  EditorTextAlignment.CENTER -> Icons.Rounded.FormatAlignCenter
                  EditorTextAlignment.RIGHT -> Icons.AutoMirrored.Rounded.FormatAlignRight
                }
              Icon(alignIcon, contentDescription = "Default text alignment")
            }
            TextButton(onClick = onExitTool, modifier = Modifier.height(48.dp).testTag("ctx_tool_done_button")) {
              Text("Done")
            }
          }
        }
      }
      EditorToolMode.REPLACE_TEXT -> {
        val isScannedOrWarning =
          pageTextAnalysis?.classification == PageTextClassification.SCANNED_NEEDS_OCR ||
            pageTextAnalysis?.classification == PageTextClassification.COMPLEX_LAYOUT
        val statusText =
          pageTextAnalysis?.statusMessage?.takeIf { it.isNotBlank() }
            ?: if (extractedSpanCount > 0) {
              "$extractedSpanCount text block(s) ready — tap any text to edit."
            } else {
              "Scanned page detected — run OCR before existing text can be edited."
            }
        Surface(
          color =
            if (isScannedOrWarning) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
            else MaterialTheme.colorScheme.secondaryContainer,
          modifier = Modifier.fillMaxWidth().testTag("contextual_toolbar_replace"),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              text = statusText,
              style = MaterialTheme.typography.bodySmall,
              modifier = Modifier.weight(1f),
            )
            TextButton(
              onClick = onOpenFontLibrary,
              modifier = Modifier.height(48.dp).testTag("ctx_open_font_library"),
            ) {
              Text("Fonts")
            }
            TextButton(onClick = onExitTool, modifier = Modifier.height(48.dp).testTag("ctx_tool_done_button")) {
              Text("Done")
            }
          }
        }
      }
      EditorToolMode.DRAW -> {
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .background(MaterialTheme.colorScheme.surfaceVariant)
              .padding(horizontal = 8.dp, vertical = 1.dp)
              .testTag("contextual_toolbar_draw"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(
            modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            inkPalette.forEach { col ->
              CompactColorDot(col, selected = col == drawColor, onClick = { onDrawColor(col) })
            }
          }
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(2.5f to "S", 4.5f to "M", 8f to "L").forEach { (w, lbl) ->
              FilterChip(selected = drawWidthPt == w, onClick = { onDrawWidth(w) }, label = { Text(lbl) })
            }
            TextButton(onClick = onExitTool, modifier = Modifier.height(48.dp).testTag("ctx_tool_done_button")) {
              Text("Done")
            }
          }
        }
      }
      EditorToolMode.MARKUP -> {
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .background(MaterialTheme.colorScheme.surfaceVariant)
              .horizontalScroll(rememberScrollState())
              .padding(horizontal = 8.dp, vertical = 1.dp)
              .testTag("contextual_toolbar_markup"),
          horizontalArrangement = Arrangement.spacedBy(4.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          TextMarkupType.entries.forEach { mt ->
            FilterChip(
              selected = markupType == mt,
              onClick = { onMarkupType(mt) },
              label = { Text(mt.label) },
              modifier = Modifier.testTag("ctx_markup_${mt.name.lowercase()}"),
            )
          }
          inkPalette.forEach { col ->
            CompactColorDot(col, selected = col == markupColor, onClick = { onMarkupColor(col) })
          }
          listOf(1.8f to "Thin", 3.2f to "Med", 5.5f to "Thick").forEach { (w, lbl) ->
            FilterChip(
              selected = kotlin.math.abs(markupStrokeWidthPt - w) < 0.5f,
              onClick = { onMarkupStrokeWidth(w) },
              label = { Text(lbl) },
              modifier = Modifier.testTag("ctx_markup_${lbl.lowercase()}"),
            )
          }
          TextButton(onClick = onExitTool, modifier = Modifier.height(48.dp).testTag("ctx_tool_done_button")) {
            Text("Done")
          }
        }
      }
      EditorToolMode.SHAPE -> {
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .background(MaterialTheme.colorScheme.surfaceVariant)
              .horizontalScroll(rememberScrollState())
              .padding(horizontal = 8.dp, vertical = 1.dp)
              .testTag("contextual_toolbar_shape"),
          horizontalArrangement = Arrangement.spacedBy(4.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          PdfShapeType.entries.forEach { st ->
            FilterChip(selected = shapeType == st, onClick = { onShapeType(st) }, label = { Text(st.label) })
          }
          inkPalette.forEach { col ->
            CompactColorDot(col, selected = col == shapeColor, onClick = { onShapeColor(col) })
          }
          listOf(1.8f to "Thin", 3.0f to "Med", 5.0f to "Bold").forEach { (w, lbl) ->
            FilterChip(
              selected = kotlin.math.abs(shapeStrokeWidthPt - w) < 0.5f,
              onClick = { onShapeStrokeWidth(w) },
              label = { Text(lbl) },
            )
          }
          TextButton(onClick = onExitTool, modifier = Modifier.height(48.dp).testTag("ctx_tool_done_button")) {
            Text("Done")
          }
        }
      }
      EditorToolMode.REDACT -> {
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f))
              .padding(horizontal = 10.dp, vertical = 2.dp)
              .testTag("contextual_toolbar_redact"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text("Drag to Redact:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
          FilterChip(
            selected = redactColor == Color.Black,
            onClick = { onRedactColor(Color.Black) },
            label = { Text("Blackout") },
          )
          FilterChip(
            selected = redactColor == Color.White,
            onClick = { onRedactColor(Color.White) },
            label = { Text("Whiteout") },
          )
          Spacer(Modifier.weight(1f))
          TextButton(onClick = onExitTool, modifier = Modifier.height(48.dp).testTag("ctx_tool_done_button")) {
            Text("Done")
          }
        }
      }
      else -> Spacer(Modifier.height(0.dp))
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExpandableMoreToolsSheet(
  visible: Boolean,
  isFullScreen: Boolean,
  onDismiss: () -> Unit,
  onSelectEditTool: (EditorToolMode) -> Unit,
  onStartAddText: () -> Unit,
  onStartTextBox: () -> Unit,
  onInsertImage: () -> Unit,
  onLaunchAiFont: () -> Unit,
  onOpenSignature: () -> Unit,
  onOpenPageOrganizer: () -> Unit,
  onRotateCurrentPage: () -> Unit,
  onDuplicateCurrentPage: () -> Unit,
  onInsertBlankPage: () -> Unit,
  onToggleFullScreen: () -> Unit,
) {
  val reducedMotion = rememberPrefersReducedMotion()
  AnimatedVisibility(
    visible = visible,
    enter = fadeIn(tween(PocketMotionSpecs.duration(180, reducedMotion))),
    exit = fadeOut(tween(PocketMotionSpecs.duration(140, reducedMotion))),
    modifier = Modifier.fillMaxSize(),
  ) {
    BackHandler(enabled = visible) { onDismiss() }

    Box(
      modifier =
        Modifier.fillMaxSize()
          .background(Color.Black.copy(alpha = 0.42f))
          .pointerInput(Unit) { detectTapGestures(onTap = { onDismiss() }) },
      contentAlignment = Alignment.BottomCenter,
    ) {
      Surface(
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 6.dp,
        shadowElevation = 16.dp,
        modifier =
          Modifier.fillMaxWidth()
            .widthIn(max = 640.dp)
            .animateEnterExit(
              enter = slideInVertically(tween(PocketMotionSpecs.duration(220, reducedMotion))) { it / 2 },
              exit = slideOutVertically(tween(PocketMotionSpecs.duration(160, reducedMotion))) { it / 2 },
            )
            .pointerInput(Unit) { detectTapGestures {} }
            .testTag("more_tools_sheet"),
      ) {
        Column(
          modifier =
            Modifier.fillMaxWidth()
              .heightIn(max = 420.dp)
              .verticalScroll(rememberScrollState())
              .windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
              )
              .padding(horizontal = 16.dp, vertical = 8.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Box(
            modifier =
              Modifier.align(Alignment.CenterHorizontally)
                .width(36.dp)
                .height(4.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.outlineVariant)
          )
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text("All PDF Tools", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        PocketBounceIconButton(
          onClick = onDismiss,
          modifier = Modifier.size(48.dp).testTag("more_tools_close_button"),
        ) {
          Icon(Icons.Rounded.Close, contentDescription = "Close tools panel")
        }
      }

      MoreToolsGroupHeader("Edit & Content")
      FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        MoreToolChip("Select Layer", Icons.Rounded.PanToolAlt, "more_tool_select") {
          onDismiss(); onSelectEditTool(EditorToolMode.SELECT)
        }
        MoreToolChip("Add Text", Icons.Rounded.TextFields, "more_tool_add_text") {
          onDismiss(); onStartAddText()
        }
        MoreToolChip("Text Box", Icons.Rounded.CheckBoxOutlineBlank, "more_tool_text_box") {
          onDismiss(); onStartTextBox()
        }
        MoreToolChip("Insert Image", Icons.Rounded.AddPhotoAlternate, "more_tool_image") {
          onDismiss(); onInsertImage()
        }
      }

      MoreToolsGroupHeader("Annotate & Draw")
      FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        MoreToolChip("Markup / Highlight", Icons.Rounded.Highlight, "more_tool_markup") {
          onDismiss(); onSelectEditTool(EditorToolMode.MARKUP)
        }
        MoreToolChip("Freehand Draw", Icons.Rounded.Brush, "more_tool_draw") {
          onDismiss(); onSelectEditTool(EditorToolMode.DRAW)
        }
        MoreToolChip("Shapes & Arrows", Icons.Rounded.Category, "more_tool_shapes") {
          onDismiss(); onSelectEditTool(EditorToolMode.SHAPE)
        }
      }

      MoreToolsGroupHeader("AI, Sign & Privacy")
      FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        MoreToolChip("Edit PDF Text", Icons.Rounded.FindReplace, "more_tool_replace_text") {
          onDismiss(); onSelectEditTool(EditorToolMode.REPLACE_TEXT)
        }
        MoreToolChip("AI Font Match", Icons.Rounded.AutoAwesome, "more_tool_ai_font") {
          onDismiss(); onLaunchAiFont()
        }
        MoreToolChip("AI Signature", Icons.Rounded.Draw, "more_tool_ai_sign") {
          onDismiss(); onOpenSignature()
        }
        MoreToolChip("Redact / Blackout", Icons.Rounded.Block, "dock_redact") {
          onDismiss(); onSelectEditTool(EditorToolMode.REDACT)
        }
      }

      MoreToolsGroupHeader("Pages & View")
      FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        MoreToolChip("Page Organizer", Icons.Rounded.Layers, "more_tool_pages") {
          onDismiss(); onOpenPageOrganizer()
        }
        MoreToolChip("Rotate Page 90°", Icons.Rounded.RotateRight, "more_tool_rotate_page") {
          onDismiss(); onRotateCurrentPage()
        }
        MoreToolChip("Duplicate Page", Icons.Rounded.ContentCopy, "more_tool_duplicate_page") {
          onDismiss(); onDuplicateCurrentPage()
        }
        MoreToolChip("Insert Blank Page", Icons.Rounded.NoteAdd, "more_tool_blank_page") {
          onDismiss(); onInsertBlankPage()
        }
        MoreToolChip(
          label = if (isFullScreen) "Exit Full Screen" else "Full Screen Canvas",
          icon = if (isFullScreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
          tag = "more_tool_fullscreen",
        ) {
          onDismiss(); onToggleFullScreen()
        }
      }

      Spacer(Modifier.height(8.dp))
        }
      }
    }
  }
}

@Composable
fun FullScreenFloatingOverlay(
  currentPageIndex: Int,
  pageCount: Int,
  canUndo: Boolean,
  canRedo: Boolean,
  onUndo: () -> Unit,
  onRedo: () -> Unit,
  onPrevPage: () -> Unit,
  onNextPage: () -> Unit,
  onExitFullScreen: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(24.dp),
    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
    tonalElevation = 6.dp,
    shadowElevation = 8.dp,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
    modifier =
      modifier
        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
        .padding(top = 8.dp, end = 8.dp)
        .testTag("fullscreen_floating_bar"),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(2.dp),
      modifier = Modifier.padding(horizontal = 4.dp),
    ) {
      PocketBounceIconButton(
        onClick = onUndo,
        enabled = canUndo,
        modifier = Modifier.size(48.dp).testTag("edit_pdf_fullscreen_undo_button"),
      ) {
        Icon(
          Icons.AutoMirrored.Rounded.Undo,
          contentDescription = "Undo",
          tint =
            if (canUndo) MaterialTheme.colorScheme.onSurface
            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.34f),
        )
      }
      PocketBounceIconButton(
        onClick = onRedo,
        enabled = canRedo,
        modifier = Modifier.size(48.dp).testTag("edit_pdf_fullscreen_redo_button"),
      ) {
        Icon(
          Icons.AutoMirrored.Rounded.Redo,
          contentDescription = "Redo",
          tint =
            if (canRedo) MaterialTheme.colorScheme.onSurface
            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.34f),
        )
      }
      if (pageCount > 1) {
        PocketBounceIconButton(
          onClick = onPrevPage,
          enabled = currentPageIndex > 0,
          modifier = Modifier.size(48.dp).testTag("edit_pdf_fullscreen_prev_page"),
        ) {
          Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous page")
        }
        Text(
          text = "${currentPageIndex + 1}/$pageCount",
          style = PocketNumericTextStyle.copy(fontSize = MaterialTheme.typography.labelMedium.fontSize),
          modifier = Modifier.padding(horizontal = 2.dp),
        )
        PocketBounceIconButton(
          onClick = onNextPage,
          enabled = currentPageIndex < pageCount - 1,
          modifier = Modifier.size(48.dp).testTag("edit_pdf_fullscreen_next_page"),
        ) {
          Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next page")
        }
      }
      PocketBounceIconButton(
        onClick = onExitFullScreen,
        modifier = Modifier.size(48.dp).testTag("edit_pdf_exit_fullscreen_button"),
      ) {
        Icon(Icons.Rounded.FullscreenExit, contentDescription = "Exit full screen")
      }
    }
  }
}

@Composable
private fun MoreToolsGroupHeader(text: String) {
  Text(
    text = text,
    style = MaterialTheme.typography.labelLarge,
    fontWeight = FontWeight.Bold,
    color = MaterialTheme.colorScheme.primary,
  )
}

@Composable
private fun MoreToolChip(
  label: String,
  icon: ImageVector,
  tag: String,
  onClick: () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(12.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
    onClick = onClick,
    modifier = Modifier.heightIn(min = 48.dp).testTag(tag),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(18.dp),
      )
      Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
    }
  }
}

@Composable
fun ToolDockPill(
  label: String,
  icon: ImageVector,
  selected: Boolean,
  tag: String,
  modifier: Modifier = Modifier,
  onClick: () -> Unit,
) {
  val reducedMotion = rememberPrefersReducedMotion()
  val interactionSource = remember { MutableInteractionSource() }
  val containerColor by
    animateColorAsState(
      targetValue = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
      animationSpec = tween(PocketMotionSpecs.duration(170, reducedMotion)),
      label = "dock_pill_bg",
    )
  val borderColor by
    animateColorAsState(
      targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
      animationSpec = tween(PocketMotionSpecs.duration(170, reducedMotion)),
      label = "dock_pill_border",
    )
  val iconTint by
    animateColorAsState(
      targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
      animationSpec = tween(PocketMotionSpecs.duration(170, reducedMotion)),
      label = "dock_pill_tint",
    )
  val iconScale by
    animateFloatAsState(
      targetValue = if (selected) 1.08f else 1f,
      animationSpec = PocketMotionSpecs.quickSpring(reducedMotion),
      label = "dock_pill_icon_scale",
    )

  Surface(
    shape = RoundedCornerShape(12.dp),
    color = containerColor,
    border = BorderStroke(width = if (selected) 1.6.dp else 1.dp, color = borderColor),
    interactionSource = interactionSource,
    onClick = onClick,
    modifier =
      modifier
        .height(48.dp)
        .pocketPressScale(interactionSource, pressedScale = 0.94f, reducedMotion = reducedMotion)
        .semantics { contentDescription = label }
        .testTag(tag),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = iconTint,
        modifier =
          Modifier.size(18.dp).graphicsLayer {
            scaleX = iconScale
            scaleY = iconScale
          },
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
        maxLines = 1,
      )
    }
  }
}

@Composable
fun EditorScanningOverlay(
  scanProgress: EditorScanProgress,
  modifier: Modifier = Modifier,
) {
  val reducedMotion = rememberPrefersReducedMotion()
  val animatedFraction by
    animateFloatAsState(
      targetValue = scanProgress.progressFraction.coerceIn(0.05f, 1f),
      animationSpec = tween(PocketMotionSpecs.duration(240, reducedMotion)),
      label = "editor_scan_progress",
    )
  val checklistStages = remember { EditorScanStage.entries.filter { it != EditorScanStage.READY } }
  val activeOrdinal = scanProgress.stage.ordinal

  SketchCard(
    seed = 77,
    modifier =
      modifier
        .padding(24.dp)
        .widthIn(max = 420.dp)
        .fillMaxWidth()
        .testTag("editor_scanning_overlay"),
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(20.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.AutoAwesome,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(22.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = scanProgress.stage.title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
          )
          Text(
            text = scanProgress.detail,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Text(
          text = "${(animatedFraction * 100).toInt()}%",
          style = PocketNumericTextStyle,
          color = MaterialTheme.colorScheme.primary,
          fontWeight = FontWeight.Bold,
        )
      }

      LinearProgressIndicator(
        progress = { animatedFraction },
        modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
      )

      AiScanSweepBar(
        isActive = !scanProgress.isComplete,
        label = scanProgress.stage.title,
        modifier = Modifier.fillMaxWidth(),
      )

      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        checklistStages.forEach { st ->
          val done = activeOrdinal > st.ordinal || scanProgress.isComplete
          val active = activeOrdinal == st.ordinal && !scanProgress.isComplete
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = if (done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
              contentDescription = null,
              tint =
                when {
                  done -> MaterialTheme.colorScheme.primary
                  active -> MaterialTheme.colorScheme.secondary
                  else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                },
              modifier = Modifier.size(16.dp),
            )
            Text(
              text = st.title,
              style = MaterialTheme.typography.labelMedium,
              fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
              color =
                when {
                  done || active -> MaterialTheme.colorScheme.onSurface
                  else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                },
            )
          }
        }
      }

      if (scanProgress.detectedFonts.isNotEmpty() || scanProgress.spansRecognized > 0) {
        Text(
          text =
            buildString {
              if (scanProgress.spansRecognized > 0) append("${scanProgress.spansRecognized} text regions")
              if (scanProgress.detectedFonts.isNotEmpty()) {
                if (isNotEmpty()) append(" • ")
                append("Fonts: ${scanProgress.detectedFonts.take(3).joinToString(", ")}")
              }
            },
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.primary,
          fontWeight = FontWeight.SemiBold,
        )
      }
    }
  }
}

@Composable
fun InlineTextEditingToolbar(
  inlineSession: InlineTextEditSession,
  importedFonts: List<ImportedCustomFont>,
  hasClipboard: Boolean,
  onOpenFontPicker: () -> Unit,
  onUpdateOp: ((PdfTextEditOp) -> PdfTextEditOp) -> Unit,
  onUpdateLayer: ((PdfEditLayer.TextLayer) -> PdfEditLayer.TextLayer) -> Unit,
  onCopy: () -> Unit,
  onCut: () -> Unit,
  onPaste: () -> Unit,
  onDelete: () -> Unit,
  onDone: () -> Unit,
) {
  val palette =
    remember {
      listOf(
        Color(0xFF111827).toArgb(),
        Color(0xFF1E3A8A).toArgb(),
        Color(0xFFD61F26).toArgb(),
        Color(0xFF15803D).toArgb(),
        Color(0xFF6B21A8).toArgb(),
      )
    }

  val fontLabel: String
  val matchBadge: String?
  val fontSizeSp: Float
  val isBold: Boolean
  val isItalic: Boolean
  val isUnderline: Boolean
  val colorArgb: Int
  val alignment: EditorTextAlignment

  when (inlineSession) {
    is InlineTextEditSession.ExistingSpan -> {
      val op = inlineSession.draftOp
      val importedName = importedFonts.firstOrNull { it.id == op.importedFontId }?.displayName
      fontLabel = importedName ?: op.fontFamily.label.substringBefore(" ")
      matchBadge =
        when (op.fontMatchQuality) {
          FontMatchQuality.EXACT_MATCH -> "Exact"
          FontMatchQuality.IMPORTED_FONT -> "Custom"
          FontMatchQuality.CLOSE_SUBSTITUTE -> "Similar"
          FontMatchQuality.FALLBACK -> "Fallback"
        }
      fontSizeSp = op.fontSizeSp
      isBold = op.isBold
      isItalic = op.isItalic
      isUnderline = op.isUnderline
      colorArgb = op.colorArgb
      alignment = op.alignment
    }
    is InlineTextEditSession.NewText,
    is InlineTextEditSession.ExistingTextLayer -> {
      val layer =
        if (inlineSession is InlineTextEditSession.NewText) inlineSession.draftLayer
        else (inlineSession as InlineTextEditSession.ExistingTextLayer).draftLayer
      val importedName = importedFonts.firstOrNull { it.id == layer.importedFontId }?.displayName
      fontLabel = importedName ?: layer.fontFamily.label.substringBefore(" ")
      matchBadge = if (importedName != null) "Custom" else null
      fontSizeSp = layer.fontSizeSp
      isBold = layer.isBold
      isItalic = layer.isItalic
      isUnderline = layer.isUnderline
      colorArgb = layer.colorArgb
      alignment = layer.alignment
    }
  }

  Surface(
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    tonalElevation = 2.dp,
    modifier = Modifier.fillMaxWidth().testTag("inline_text_editing_toolbar"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(start = 6.dp, end = 8.dp, top = 2.dp, bottom = 2.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Row(
        modifier =
          Modifier.weight(1f)
            .horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        FilterChip(
          selected = true,
          onClick = onOpenFontPicker,
          leadingIcon = { Icon(Icons.Rounded.FontDownload, contentDescription = null, modifier = Modifier.size(16.dp)) },
          label = {
            Text(
              text = if (matchBadge != null) "$fontLabel • $matchBadge" else fontLabel,
              maxLines = 1,
            )
          },
          modifier = Modifier.testTag("text_toolbar_font_picker"),
        )

        PocketBounceIconButton(
          onClick = {
            val next = (fontSizeSp - 1f).coerceAtLeast(6f)
            onUpdateOp { it.copy(fontSizeSp = next) }
            onUpdateLayer { it.copy(fontSizeSp = next) }
          },
          modifier = Modifier.size(48.dp).testTag("text_toolbar_size_down"),
        ) {
          Icon(Icons.Rounded.Remove, contentDescription = "Smaller font size")
        }
        Text(
          text = "${fontSizeSp.toInt()}pt",
          style = MaterialTheme.typography.labelMedium,
          fontWeight = FontWeight.Bold,
        )
        PocketBounceIconButton(
          onClick = {
            val next = (fontSizeSp + 1f).coerceAtMost(72f)
            onUpdateOp { it.copy(fontSizeSp = next) }
            onUpdateLayer { it.copy(fontSizeSp = next) }
          },
          modifier = Modifier.size(48.dp).testTag("text_toolbar_size_up"),
        ) {
          Icon(Icons.Rounded.Add, contentDescription = "Larger font size")
        }

        FilterChip(
          selected = isBold,
          onClick = {
            onUpdateOp { it.copy(isBold = !it.isBold, overrideFontFamily = true) }
            onUpdateLayer { it.copy(isBold = !it.isBold) }
          },
          label = { Icon(Icons.Rounded.FormatBold, contentDescription = "Bold") },
          modifier = Modifier.testTag("text_toolbar_bold"),
        )
        FilterChip(
          selected = isItalic,
          onClick = {
            onUpdateOp { it.copy(isItalic = !it.isItalic, overrideFontFamily = true) }
            onUpdateLayer { it.copy(isItalic = !it.isItalic) }
          },
          label = { Icon(Icons.Rounded.FormatItalic, contentDescription = "Italic") },
          modifier = Modifier.testTag("text_toolbar_italic"),
        )
        FilterChip(
          selected = isUnderline,
          onClick = {
            onUpdateOp { it.copy(isUnderline = !it.isUnderline) }
            onUpdateLayer { it.copy(isUnderline = !it.isUnderline) }
          },
          label = { Icon(Icons.Rounded.FormatUnderlined, contentDescription = "Underline") },
          modifier = Modifier.testTag("text_toolbar_underline"),
        )

        PocketBounceIconButton(
          onClick = {
            val idx = palette.indexOf(colorArgb)
            val nextCol = palette[(idx + 1) % palette.size]
            onUpdateOp { it.copy(colorArgb = nextCol) }
            onUpdateLayer { it.copy(colorArgb = nextCol) }
          },
          modifier = Modifier.size(48.dp).testTag("text_toolbar_color"),
        ) {
          Box(
            modifier =
              Modifier.size(22.dp)
                .clip(CircleShape)
                .background(Color(colorArgb))
                .border(1.5.dp, MaterialTheme.colorScheme.outline, CircleShape)
          )
        }

        PocketBounceIconButton(
          onClick = {
            val all = EditorTextAlignment.entries
            val next = all[(all.indexOf(alignment) + 1) % all.size]
            onUpdateOp { it.copy(alignment = next) }
            onUpdateLayer { it.copy(alignment = next) }
          },
          modifier = Modifier.size(48.dp).testTag("text_toolbar_align"),
        ) {
          val alignIcon =
            when (alignment) {
              EditorTextAlignment.LEFT -> Icons.AutoMirrored.Rounded.FormatAlignLeft
              EditorTextAlignment.CENTER -> Icons.Rounded.FormatAlignCenter
              EditorTextAlignment.RIGHT -> Icons.AutoMirrored.Rounded.FormatAlignRight
            }
          Icon(alignIcon, contentDescription = "Cycle alignment")
        }

        PocketBounceIconButton(
          onClick = onCopy,
          modifier = Modifier.size(48.dp).testTag("text_toolbar_copy"),
        ) {
          Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy text")
        }
        PocketBounceIconButton(
          onClick = onCut,
          modifier = Modifier.size(48.dp).testTag("text_toolbar_cut"),
        ) {
          Icon(Icons.Rounded.ContentCut, contentDescription = "Cut text")
        }
        if (hasClipboard) {
          PocketBounceIconButton(
            onClick = onPaste,
            modifier = Modifier.size(48.dp).testTag("text_toolbar_paste"),
          ) {
            Icon(Icons.Rounded.ContentPaste, contentDescription = "Paste text")
          }
        }
        PocketBounceIconButton(
          onClick = onDelete,
          modifier = Modifier.size(48.dp).testTag("text_toolbar_delete"),
        ) {
          Icon(Icons.Rounded.Delete, contentDescription = "Delete text", tint = MaterialTheme.colorScheme.error)
        }
      }
      PocketActionButton(
        onClick = onDone,
        text = "Done",
        idleIcon = Icons.Rounded.Check,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
        modifier = Modifier.testTag("text_toolbar_done"),
      )
    }
  }
}

@Composable
private fun CompactColorDot(color: Color, selected: Boolean, onClick: () -> Unit) {
  val reducedMotion = rememberPrefersReducedMotion()
  val interactionSource = remember { MutableInteractionSource() }
  val scale by
    animateFloatAsState(
      targetValue = if (selected) 1.12f else 1f,
      animationSpec = PocketMotionSpecs.quickSpring(reducedMotion),
      label = "color_dot_scale",
    )
  Box(
    contentAlignment = Alignment.Center,
    modifier =
      Modifier.size(48.dp)
        .clip(CircleShape)
        .clickable(interactionSource = interactionSource, indication = androidx.compose.material3.ripple(), onClick = onClick),
  ) {
    Box(
      modifier =
        Modifier.size(22.dp)
          .pocketPressScale(interactionSource, pressedScale = 0.88f, reducedMotion = reducedMotion)
          .graphicsLayer {
            scaleX = scale
            scaleY = scale
          }
          .clip(CircleShape)
          .background(color)
          .border(
            width = if (selected) 2.5.dp else 1.2.dp,
            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline,
            shape = CircleShape,
          )
    )
  }
}
