package com.example.ui.screens.editpdf

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.FindReplace
import androidx.compose.material.icons.rounded.Highlight
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.PanToolAlt
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.Icon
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.pdf.EditorToolMode
import com.example.ui.components.PocketStatusPill
import com.example.ui.theme.PocketActionButton
import com.example.ui.theme.PocketMotionSpecs
import com.example.ui.theme.PocketNumericTextStyle
import com.example.ui.theme.PocketOutlinedActionButton
import com.example.ui.theme.rememberPrefersReducedMotion

enum class EditorOnboardingTarget {
  DOCK_SELECT,
  DOCK_TEXT,
  DOCK_REPLACE_AI,
  DOCK_CREATIVE,
  DOCK_REDACT_SIGN,
  TOP_ACTIONS,
}

data class EditorOnboardingStep(
  val id: String,
  val sectionBadge: String,
  val title: String,
  val description: String,
  val tip: String,
  val icon: ImageVector,
  val toolbarIcons: List<Pair<ImageVector, String>>,
  val target: EditorOnboardingTarget,
  val dockScrollIndex: Int,
  val previewToolMode: EditorToolMode,
)

val DEFAULT_EDITOR_ONBOARDING_STEPS: List<EditorOnboardingStep> =
  listOf(
    EditorOnboardingStep(
      id = "select",
      sectionBadge = "Tool Dock",
      title = "Select, Move & Resize",
      description =
        "Use Select to tap any text, shape, image, or signature on the page so you can drag, resize, or adjust its styling.",
      tip = "Double-tap any text overlay on the page to edit it right away.",
      icon = Icons.Rounded.PanToolAlt,
      toolbarIcons =
        listOf(
          Icons.Rounded.PanToolAlt to "Select",
          Icons.Rounded.Layers to "Layer Inspector",
        ),
      target = EditorOnboardingTarget.DOCK_SELECT,
      dockScrollIndex = 0,
      previewToolMode = EditorToolMode.SELECT,
    ),
    EditorOnboardingStep(
      id = "text",
      sectionBadge = "Text Tools",
      title = "Add Text & Callout Boxes",
      description =
        "Place clean text annotations or bordered Text Boxes anywhere on your PDF with custom fonts, alignment, and colors.",
      tip = "Tap Add Text or Text Box, then tap the page where you want it.",
      icon = Icons.Rounded.TextFields,
      toolbarIcons =
        listOf(
          Icons.Rounded.TextFields to "Add Text",
          Icons.Rounded.CheckBoxOutlineBlank to "Text Box",
        ),
      target = EditorOnboardingTarget.DOCK_TEXT,
      dockScrollIndex = 1,
      previewToolMode = EditorToolMode.ADD_TEXT,
    ),
    EditorOnboardingStep(
      id = "replace_ai",
      sectionBadge = "AI Smart Edit",
      title = "Replace Text & AI Font Match",
      description =
        "Detect original PDF text blocks to cover and rewrite them seamlessly. AI Font inspects nearby ink and typography to match style automatically.",
      tip = "Dashed outlines show editable text spans detected on the page.",
      icon = Icons.Rounded.FindReplace,
      toolbarIcons =
        listOf(
          Icons.Rounded.FindReplace to "Replace Text",
          Icons.Rounded.AutoAwesome to "AI Font",
        ),
      target = EditorOnboardingTarget.DOCK_REPLACE_AI,
      dockScrollIndex = 3,
      previewToolMode = EditorToolMode.REPLACE_TEXT,
    ),
    EditorOnboardingStep(
      id = "creative",
      sectionBadge = "Annotate",
      title = "Images, Markup, Shapes & Draw",
      description =
        "Insert photos, highlight or underline key lines, add crisp shapes and arrows, or sketch freehand directly on the page.",
      tip = "Colors, highlight modes, and pen thickness appear in the strip above.",
      icon = Icons.Rounded.Brush,
      toolbarIcons =
        listOf(
          Icons.Rounded.AddPhotoAlternate to "Image",
          Icons.Rounded.Highlight to "Markup",
          Icons.Rounded.Category to "Shapes",
          Icons.Rounded.Brush to "Draw",
        ),
      target = EditorOnboardingTarget.DOCK_CREATIVE,
      dockScrollIndex = 6,
      previewToolMode = EditorToolMode.DRAW,
    ),
    EditorOnboardingStep(
      id = "redact_sign",
      sectionBadge = "Security & Sign",
      title = "Redact & AI Signature",
      description =
        "Mask sensitive information with Blackout or Whiteout redaction, or sign documents with AI-assisted contrast and placement.",
      tip = "Redactions permanently flatten when you preview and save your PDF.",
      icon = Icons.Rounded.Draw,
      toolbarIcons =
        listOf(
          Icons.Rounded.Block to "Redact",
          Icons.Rounded.Draw to "AI Sign",
        ),
      target = EditorOnboardingTarget.DOCK_REDACT_SIGN,
      dockScrollIndex = 8,
      previewToolMode = EditorToolMode.REDACT,
    ),
    EditorOnboardingStep(
      id = "top_actions",
      sectionBadge = "History & Export",
      title = "Undo, Pages & Save",
      description =
        "Step backward or forward anytime with Undo and Redo, tap the page badge or Pages tool to organize pages, then tap Save to export.",
      tip = "Zoom in up to 400% anytime using the pinch gesture or zoom controls.",
      icon = Icons.Rounded.Save,
      toolbarIcons =
        listOf(
          Icons.AutoMirrored.Rounded.Undo to "Undo",
          Icons.AutoMirrored.Rounded.Redo to "Redo",
          Icons.Rounded.Layers to "Pages",
          Icons.Rounded.Save to "Save",
        ),
      target = EditorOnboardingTarget.TOP_ACTIONS,
      dockScrollIndex = 11,
      previewToolMode = EditorToolMode.SELECT,
    ),
  )

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditPdfOnboardingOverlay(
  visible: Boolean,
  steps: List<EditorOnboardingStep>,
  currentStepIndex: Int,
  targetBounds: Map<EditorOnboardingTarget, Rect>,
  onSelectStep: (Int) -> Unit,
  onNext: () -> Unit,
  onBackStep: () -> Unit,
  onSkip: () -> Unit,
  onFinish: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val reducedMotion = rememberPrefersReducedMotion()

  AnimatedVisibility(
    visible = visible && steps.isNotEmpty(),
    enter = fadeIn(tween(PocketMotionSpecs.duration(220, reducedMotion))),
    exit = fadeOut(tween(PocketMotionSpecs.duration(180, reducedMotion))),
    modifier = modifier.fillMaxSize(),
  ) {
    BackHandler(enabled = visible) { onSkip() }

    val safeIndex = currentStepIndex.coerceIn(0, steps.lastIndex)
    val currentStep = steps[safeIndex]
    val isFirstStep = safeIndex == 0
    val isLastStep = safeIndex == steps.lastIndex

    val density = LocalDensity.current
    val spotlightPaddingPx = with(density) { 6.dp.toPx() }
    val rawSpotlight = targetBounds[currentStep.target]

    val hasMeasuredTarget = rawSpotlight != null && rawSpotlight.width > 0f && rawSpotlight.height > 0f
    val animLeft by
      animateFloatAsState(
        targetValue = (rawSpotlight?.left ?: 0f) - spotlightPaddingPx,
        animationSpec = PocketMotionSpecs.quickSpring(reducedMotion),
        label = "spotlight_left",
      )
    val animTop by
      animateFloatAsState(
        targetValue = (rawSpotlight?.top ?: 0f) - spotlightPaddingPx,
        animationSpec = PocketMotionSpecs.quickSpring(reducedMotion),
        label = "spotlight_top",
      )
    val animRight by
      animateFloatAsState(
        targetValue = (rawSpotlight?.right ?: 0f) + spotlightPaddingPx,
        animationSpec = PocketMotionSpecs.quickSpring(reducedMotion),
        label = "spotlight_right",
      )
    val animBottom by
      animateFloatAsState(
        targetValue = (rawSpotlight?.bottom ?: 0f) + spotlightPaddingPx,
        animationSpec = PocketMotionSpecs.quickSpring(reducedMotion),
        label = "spotlight_bottom",
      )

    val pulseAlpha =
      if (reducedMotion) {
        0.8f
      } else {
        val transition = rememberInfiniteTransition(label = "onboarding_spotlight_pulse")
        val value by
          transition.animateFloat(
            initialValue = 0.4f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(950), RepeatMode.Reverse),
            label = "spotlight_ring_alpha",
          )
        value
      }

    val spotlightColor = MaterialTheme.colorScheme.primary
    val spotlightHaloColor = MaterialTheme.colorScheme.primaryContainer

    BoxWithConstraints(
      modifier =
        Modifier.fillMaxSize()
          .testTag("editor_onboarding_overlay")
          .pointerInput(hasMeasuredTarget, safeIndex, animLeft, animTop, animRight, animBottom) {
            detectTapGestures { offset ->
              if (
                hasMeasuredTarget &&
                  offset.x in animLeft..animRight &&
                  offset.y in animTop..animBottom
              ) {
                if (isLastStep) onFinish() else onNext()
              }
            }
          },
    ) {
      val containerHeightPx = with(density) { maxHeight.toPx() }
      val targetIsInUpperHalf =
        hasMeasuredTarget && ((animTop + animBottom) * 0.5f) < (containerHeightPx * 0.45f)

      // Spotlight Scrim Canvas
      Canvas(
        modifier =
          Modifier.fillMaxSize().graphicsLayer {
            compositingStrategy = CompositingStrategy.Offscreen
          },
      ) {
        drawRect(color = Color.Black.copy(alpha = 0.68f))

        if (hasMeasuredTarget && animRight > animLeft && animBottom > animTop) {
          val cutoutTopLeft = Offset(animLeft.coerceAtLeast(0f), animTop.coerceAtLeast(0f))
          val cutoutSize =
            Size(
              width = (animRight - cutoutTopLeft.x).coerceAtLeast(1f),
              height = (animBottom - cutoutTopLeft.y).coerceAtLeast(1f),
            )
          val radius = CornerRadius(14.dp.toPx(), 14.dp.toPx())

          drawRoundRect(
            color = Color.Transparent,
            topLeft = cutoutTopLeft,
            size = cutoutSize,
            cornerRadius = radius,
            blendMode = BlendMode.Clear,
          )

          drawRoundRect(
            color = spotlightHaloColor.copy(alpha = 0.35f * pulseAlpha),
            topLeft = cutoutTopLeft - Offset(3.dp.toPx(), 3.dp.toPx()),
            size = Size(cutoutSize.width + 6.dp.toPx(), cutoutSize.height + 6.dp.toPx()),
            cornerRadius = CornerRadius(17.dp.toPx(), 17.dp.toPx()),
            style = Stroke(width = 3.dp.toPx()),
          )

          drawRoundRect(
            color = spotlightColor.copy(alpha = pulseAlpha),
            topLeft = cutoutTopLeft,
            size = cutoutSize,
            cornerRadius = radius,
            style = Stroke(width = 2.dp.toPx()),
          )
        }
      }

      // Coachmark Card positioned away from the highlighted spotlight target
      val cardAlignment =
        when {
          !hasMeasuredTarget -> Alignment.Center
          targetIsInUpperHalf -> Alignment.BottomCenter
          else -> Alignment.Center
        }

      Box(
        modifier =
          Modifier.fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(
              start = 16.dp,
              end = 16.dp,
              top = if (targetIsInUpperHalf) 64.dp else 12.dp,
              bottom = if (targetIsInUpperHalf) 12.dp else 96.dp,
            ),
        contentAlignment = cardAlignment,
      ) {
        Surface(
          shape = RoundedCornerShape(22.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.3.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
          tonalElevation = 6.dp,
          shadowElevation = 14.dp,
          modifier =
            Modifier.fillMaxWidth()
              .widthIn(max = 420.dp)
              .pointerInput(Unit) { detectTapGestures {} }
              .testTag("editor_onboarding_card"),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            // Pinned Top Bar: Section pill + step count + Skip
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                PocketStatusPill(
                  text = currentStep.sectionBadge,
                  containerColor = MaterialTheme.colorScheme.primaryContainer,
                  contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Text(
                  text = "${safeIndex + 1} of ${steps.size}",
                  style = PocketNumericTextStyle.copy(fontSize = MaterialTheme.typography.labelMedium.fontSize),
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.testTag("editor_onboarding_step_counter"),
                )
              }

              TextButton(
                onClick = onSkip,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier.height(48.dp).testTag("editor_onboarding_skip"),
              ) {
                Text(
                  text = "Skip",
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = FontWeight.SemiBold,
                )
              }
            }

            // Scrollable Step Body (shrinks gracefully on compact screens while keeping header & controls visible)
            Column(
              modifier =
                Modifier.fillMaxWidth()
                  .weight(1f, fill = false)
                  .verticalScroll(rememberScrollState()),
            ) {
              AnimatedContent(
                targetState = currentStep,
                transitionSpec = { PocketMotionSpecs.contentSwapTransform(reducedMotion) },
                label = "editor_onboarding_step_content",
              ) { step ->
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                  ) {
                    Surface(
                      shape = RoundedCornerShape(14.dp),
                      color = MaterialTheme.colorScheme.primaryContainer,
                      border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                      modifier = Modifier.size(44.dp),
                    ) {
                      Box(contentAlignment = Alignment.Center) {
                        Icon(
                          imageVector = step.icon,
                          contentDescription = null,
                          tint = MaterialTheme.colorScheme.onPrimaryContainer,
                          modifier = Modifier.size(22.dp),
                        )
                      }
                    }
                    Text(
                      text = step.title,
                      style = MaterialTheme.typography.titleLarge,
                      fontWeight = FontWeight.Bold,
                      modifier = Modifier.weight(1f).testTag("editor_onboarding_title"),
                    )
                  }

                  Text(
                    text = step.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )

                  // Key Toolbar Feature Pills
                  FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    step.toolbarIcons.forEach { (toolIcon, toolLabel) ->
                      Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                      ) {
                        Row(
                          modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                          verticalAlignment = Alignment.CenterVertically,
                          horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                          Icon(
                            imageVector = toolIcon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp),
                          )
                          Text(
                            text = toolLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                          )
                        }
                      }
                    }
                  }

                  // Helpful Pro Tip
                  Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth(),
                  ) {
                    Row(
                      modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                      Icon(
                        imageVector = Icons.Rounded.Lightbulb,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(18.dp),
                      )
                      Text(
                        text = step.tip,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                      )
                    }
                  }
                }
              }
            }

            // Pinned Interactive Step Indicator Dots
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.Center,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              steps.forEachIndexed { index, step ->
                val isSelected = index == safeIndex
                val dotWidthDp by
                  animateFloatAsState(
                    targetValue = if (isSelected) 22f else 8f,
                    animationSpec = PocketMotionSpecs.quickSpring(reducedMotion),
                    label = "step_dot_width_$index",
                  )
                Box(
                  contentAlignment = Alignment.Center,
                  modifier =
                    Modifier.weight(1f)
                      .height(48.dp)
                      .clip(CircleShape)
                      .clickable { onSelectStep(index) }
                      .semantics {
                        contentDescription = "Step ${index + 1}: ${step.title}"
                      }
                      .testTag("editor_onboarding_step_dot_$index"),
                ) {
                  Box(
                    modifier =
                      Modifier.width(dotWidthDp.dp)
                        .height(8.dp)
                        .clip(CircleShape)
                        .background(
                          if (isSelected) {
                            MaterialTheme.colorScheme.primary
                          } else {
                            MaterialTheme.colorScheme.outlineVariant
                          }
                        )
                  )
                }
              }
            }

            // Pinned Bottom Navigation Buttons
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              if (!isFirstStep) {
                PocketOutlinedActionButton(
                  onClick = onBackStep,
                  text = "Back",
                  idleIcon = Icons.AutoMirrored.Rounded.ArrowBack,
                  modifier = Modifier.testTag("editor_onboarding_back"),
                )
              } else {
                Text(
                  text = if (hasMeasuredTarget) "Tap highlighted area or Next" else "Guided toolbar tour",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f).padding(end = 8.dp),
                )
              }

              PocketActionButton(
                onClick = { if (isLastStep) onFinish() else onNext() },
                text = if (isLastStep) "Start Editing" else "Next",
                idleIcon = if (isLastStep) Icons.Rounded.Check else Icons.AutoMirrored.Rounded.ArrowForward,
                modifier = Modifier.testTag("editor_onboarding_next"),
              )
            }
          }
        }
      }
    }
  }
}
