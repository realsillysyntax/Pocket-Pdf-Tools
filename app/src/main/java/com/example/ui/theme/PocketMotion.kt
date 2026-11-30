package com.example.ui.theme

import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

/**
 * Shared state model for buttons and status strips supporting Idle, Loading, Success, and Error
 * visual transitions without blocking interactive responsiveness.
 */
enum class AnimatedActionState {
  IDLE,
  LOADING,
  SUCCESS,
  ERROR,
}

/**
 * Root-provided reduced motion preference so descendant composables avoid querying
 * Settings.Global repeatedly inside list items and cards.
 */
val LocalPrefersReducedMotion = compositionLocalOf<Boolean?> { null }

/**
 * Reads Android's system reduced-motion / animator duration scale safely once per context.
 * When `ANIMATOR_DURATION_SCALE == 0f`, transitions snap cleanly and continuous loops stay static.
 */
@Composable
fun rememberPrefersReducedMotion(): Boolean {
  LocalPrefersReducedMotion.current?.let { return it }
  val context = LocalContext.current
  return remember(context) {
    runCatching {
      Settings.Global.getFloat(
        context.contentResolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        1f,
      ) <= 0.01f
    }.getOrDefault(false)
  }
}

object PocketMotionSpecs {
  const val SCREEN_ENTER_MS = 230
  const val SCREEN_EXIT_MS = 170
  const val FAST_SWAP_MS = 160

  private val SilkyPainterEase = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
  private val CrispDraftEase = CubicBezierEasing(0.16f, 0.9f, 0.3f, 1f)

  fun duration(ms: Int, reducedMotion: Boolean): Int = if (reducedMotion) 1 else ms

  fun quickSpring(
    reducedMotion: Boolean = false,
    profile: ThemeMotionProfile? = null,
  ) =
    if (reducedMotion) {
      spring<Float>(dampingRatio = 1f, stiffness = Spring.StiffnessHigh)
    } else if (profile != null) {
      spring<Float>(dampingRatio = profile.springDamping, stiffness = profile.springStiffness)
    } else {
      spring<Float>(dampingRatio = 0.76f, stiffness = Spring.StiffnessMedium)
    }

  fun snappyBounceSpring(
    reducedMotion: Boolean = false,
    profile: ThemeMotionProfile? = null,
  ) =
    if (reducedMotion) {
      spring<Float>(dampingRatio = 1f, stiffness = Spring.StiffnessHigh)
    } else if (profile != null) {
      spring<Float>(
        dampingRatio = (profile.springDamping - 0.08f).coerceAtLeast(0.58f),
        stiffness = profile.springStiffness,
      )
    } else {
      spring<Float>(dampingRatio = 0.66f, stiffness = Spring.StiffnessMediumLow)
    }

  fun screenForwardEnter(
    reducedMotion: Boolean = false,
    profile: ThemeMotionProfile? = null,
  ): EnterTransition {
    if (reducedMotion) return fadeIn(tween(1))
    val style = profile?.style ?: ThemeMotionStyle.SUMI_ZEN
    val dur = profile?.enterDurationMs ?: SCREEN_ENTER_MS
    return when (style) {
      ThemeMotionStyle.SUMI_ZEN ->
        fadeIn(tween(dur, easing = SilkyPainterEase)) +
          slideInVertically(tween(dur, easing = SilkyPainterEase)) { it / 28 }

      ThemeMotionStyle.BAUHAUS_SNAP ->
        fadeIn(tween(dur, easing = CrispDraftEase)) +
          slideInHorizontally(tween(dur, easing = CrispDraftEase)) { it / 10 }

      ThemeMotionStyle.BOTANICAL_SWAY ->
        fadeIn(tween(dur, easing = SilkyPainterEase)) +
          scaleIn(initialScale = 0.968f, animationSpec = tween(dur, easing = SilkyPainterEase))

      ThemeMotionStyle.LETTERPRESS_STAMP ->
        fadeIn(tween(dur, easing = FastOutSlowInEasing)) +
          scaleIn(initialScale = 0.955f, animationSpec = spring(dampingRatio = 0.74f, stiffness = 420f)) +
          slideInHorizontally(tween(dur, easing = FastOutSlowInEasing)) { it / 18 }

      ThemeMotionStyle.GOUACHE_GLIDE ->
        fadeIn(tween(dur, easing = SilkyPainterEase)) +
          slideInHorizontally(tween(dur, easing = SilkyPainterEase)) { it / 13 }

      ThemeMotionStyle.DRAFTING_SLIDE ->
        fadeIn(tween(dur, easing = CrispDraftEase)) +
          slideInHorizontally(tween(dur, easing = CrispDraftEase)) { it / 12 }
    }
  }

  fun screenForwardExit(
    reducedMotion: Boolean = false,
    profile: ThemeMotionProfile? = null,
  ): ExitTransition {
    if (reducedMotion) return fadeOut(tween(1))
    val style = profile?.style ?: ThemeMotionStyle.SUMI_ZEN
    val dur = profile?.exitDurationMs ?: SCREEN_EXIT_MS
    return when (style) {
      ThemeMotionStyle.SUMI_ZEN ->
        fadeOut(tween(dur, easing = FastOutSlowInEasing)) +
          slideOutVertically(tween(dur)) { -it / 36 }

      ThemeMotionStyle.BAUHAUS_SNAP,
      ThemeMotionStyle.DRAFTING_SLIDE ->
        fadeOut(tween(dur, easing = CrispDraftEase)) +
          slideOutHorizontally(tween(dur, easing = CrispDraftEase)) { -it / 18 }

      ThemeMotionStyle.BOTANICAL_SWAY ->
        fadeOut(tween(dur, easing = SilkyPainterEase)) +
          scaleOut(targetScale = 0.985f, animationSpec = tween(dur))

      else ->
        fadeOut(tween(dur, easing = FastOutSlowInEasing)) +
          slideOutHorizontally(tween(dur, easing = FastOutSlowInEasing)) { -it / 24 }
    }
  }

  fun screenPopEnter(
    reducedMotion: Boolean = false,
    profile: ThemeMotionProfile? = null,
  ): EnterTransition {
    if (reducedMotion) return fadeIn(tween(1))
    val style = profile?.style ?: ThemeMotionStyle.SUMI_ZEN
    val dur = ((profile?.enterDurationMs ?: SCREEN_ENTER_MS) - 20).coerceAtLeast(130)
    return when (style) {
      ThemeMotionStyle.SUMI_ZEN ->
        fadeIn(tween(dur, easing = SilkyPainterEase)) +
          slideInVertically(tween(dur, easing = SilkyPainterEase)) { -it / 32 }

      ThemeMotionStyle.BOTANICAL_SWAY ->
        fadeIn(tween(dur, easing = SilkyPainterEase)) +
          scaleIn(initialScale = 0.98f, animationSpec = tween(dur))

      else ->
        fadeIn(tween(dur, easing = FastOutSlowInEasing)) +
          slideInHorizontally(tween(dur, easing = FastOutSlowInEasing)) { -it / 16 }
    }
  }

  fun screenPopExit(
    reducedMotion: Boolean = false,
    profile: ThemeMotionProfile? = null,
  ): ExitTransition {
    if (reducedMotion) return fadeOut(tween(1))
    val style = profile?.style ?: ThemeMotionStyle.SUMI_ZEN
    val dur = profile?.exitDurationMs ?: SCREEN_EXIT_MS
    return when (style) {
      ThemeMotionStyle.SUMI_ZEN ->
        fadeOut(tween(dur, easing = FastOutSlowInEasing)) +
          slideOutVertically(tween(dur)) { it / 28 }

      ThemeMotionStyle.BOTANICAL_SWAY ->
        fadeOut(tween(dur, easing = SilkyPainterEase)) +
          scaleOut(targetScale = 0.965f, animationSpec = tween(dur))

      else ->
        fadeOut(tween(dur, easing = FastOutSlowInEasing)) +
          slideOutHorizontally(tween(dur, easing = FastOutSlowInEasing)) { it / 14 }
    }
  }

  fun panelEnter(
    reducedMotion: Boolean = false,
    profile: ThemeMotionProfile? = null,
  ): EnterTransition =
    if (reducedMotion) {
      fadeIn(tween(1))
    } else {
      val damping = profile?.springDamping ?: 0.85f
      val stiffness = profile?.springStiffness ?: Spring.StiffnessMediumLow
      fadeIn(tween(profile?.enterDurationMs ?: 210, easing = FastOutSlowInEasing)) +
        expandVertically(spring(dampingRatio = damping, stiffness = stiffness))
    }

  fun panelExit(
    reducedMotion: Boolean = false,
    profile: ThemeMotionProfile? = null,
  ): ExitTransition =
    if (reducedMotion) {
      fadeOut(tween(1))
    } else {
      val dur = profile?.exitDurationMs ?: 155
      fadeOut(tween(dur)) + shrinkVertically(tween(dur + 20))
    }

  fun contentSwapTransform(
    reducedMotion: Boolean = false,
    profile: ThemeMotionProfile? = null,
  ): ContentTransform =
    if (reducedMotion) {
      fadeIn(tween(1)) togetherWith fadeOut(tween(1))
    } else {
      val dur = ((profile?.enterDurationMs ?: FAST_SWAP_MS) * 0.72f).toInt().coerceIn(120, 210)
      (fadeIn(tween(dur, easing = FastOutSlowInEasing)) +
        scaleIn(initialScale = profile?.entranceScaleStart ?: 0.96f, animationSpec = tween(dur))) togetherWith
        fadeOut(tween(105))
    }

  fun iconMorphTransform(reducedMotion: Boolean = false): ContentTransform =
    if (reducedMotion) {
      fadeIn(tween(1)) togetherWith fadeOut(tween(1))
    } else {
      (fadeIn(tween(150)) + scaleIn(initialScale = 0.72f, animationSpec = tween(160))) togetherWith
        (fadeOut(tween(100)) + scaleOut(targetScale = 0.72f, animationSpec = tween(100)))
    }
}

/**
 * Hardware-accelerated press & release spring scale using the active theme's [ThemeMotionProfile]
 * and a shared [interactionSource], so interactive elements never drop taps or trigger extra layout passes.
 */
@Composable
fun Modifier.pocketPressScale(
  interactionSource: MutableInteractionSource,
  enabled: Boolean = true,
  pressedScale: Float = LocalPocketThemeIdentity.current.motionProfile.pressedScale,
  reducedMotion: Boolean = rememberPrefersReducedMotion(),
): Modifier {
  val profile = LocalPocketThemeIdentity.current.motionProfile
  val isPressed by interactionSource.collectIsPressedAsState()
  val scale by
    animateFloatAsState(
      targetValue = if (enabled && isPressed && !reducedMotion) pressedScale else 1f,
      animationSpec = PocketMotionSpecs.quickSpring(reducedMotion, profile),
      label = "pocket_press_scale",
    )
  return this.graphicsLayer {
    scaleX = scale
    scaleY = scale
  }
}

/**
 * Subtle one-shot horizontal shake on error state changes, GPU-only via `translationX`.
 */
@Composable
fun rememberErrorShakeOffset(
  triggerKey: Any?,
  isError: Boolean,
  reducedMotion: Boolean = rememberPrefersReducedMotion(),
): Float {
  val offset = remember { Animatable(0f) }
  LaunchedEffect(triggerKey, isError) {
    if (isError && !reducedMotion) {
      offset.snapTo(0f)
      val deltas = listOf(-8f, 8f, -6f, 5f, -2f, 0f)
      deltas.forEach { target ->
        offset.animateTo(target, animationSpec = tween(durationMillis = 36, easing = LinearEasing))
      }
    } else {
      offset.snapTo(0f)
    }
  }
  return offset.value
}

/**
 * Instant-apply theme transition overlay: colors switch on frame 0 with zero sluggish fade lag,
 * while a lightweight, non-touch-blocking GPU Canvas draws each theme's bespoke artistic reveal
 * effect (ink bloom, geometric curtain, petal ripple, letterpress stamp, velvet sweep, or
 * blueprint scan) whenever the active theme changes.
 */
@Composable
fun ThemeApplyEffectOverlay(
  effectTriggerKey: Any?,
  modifier: Modifier = Modifier,
  skipInitialEmission: Boolean = true,
) {
  val identity = LocalPocketThemeIdentity.current
  val reducedMotion = rememberPrefersReducedMotion()
  val progress = remember { Animatable(1f) }
  var skipFirst by remember { mutableStateOf(skipInitialEmission) }

  LaunchedEffect(effectTriggerKey) {
    if (skipFirst) {
      skipFirst = false
      return@LaunchedEffect
    }
    if (reducedMotion) {
      progress.snapTo(1f)
      return@LaunchedEffect
    }
    progress.snapTo(0f)
    progress.animateTo(
      targetValue = 1f,
      animationSpec = tween(durationMillis = 480, easing = CubicBezierEasing(0.18f, 0.9f, 0.32f, 1f)),
    )
  }

  val t = progress.value
  if (t >= 0.999f || reducedMotion) return

  val primaryColor = MaterialTheme.colorScheme.primary
  val secondaryColor = MaterialTheme.colorScheme.secondary
  val heroAccent = identity.heroAccentColor
  val effectStyle = identity.motionProfile.applyEffect

  Canvas(modifier = modifier.fillMaxSize()) {
    val alphaOut = (1f - t).coerceIn(0f, 1f)
    when (effectStyle) {
      ThemeApplyEffectStyle.INK_BLOOM -> {
        val origin = Offset(size.width * 0.5f, size.height * 0.34f)
        val maxR = size.maxDimension * 0.85f
        val radius = maxR * t
        drawCircle(
          brush =
            Brush.radialGradient(
              colors =
                listOf(
                  Color.Transparent,
                  heroAccent.copy(alpha = 0.22f * alphaOut),
                  primaryColor.copy(alpha = 0.14f * alphaOut),
                  Color.Transparent,
                ),
              center = origin,
              radius = radius.coerceAtLeast(1f),
            ),
          radius = radius,
          center = origin,
        )
        drawCircle(
          color = heroAccent.copy(alpha = 0.55f * alphaOut),
          radius = radius * 0.72f,
          center = origin,
          style = Stroke(width = (3.5f * alphaOut + 0.5f).dp.toPx()),
        )
      }

      ThemeApplyEffectStyle.GEOMETRIC_CURTAIN -> {
        val bandShift = (t * 1.4f - 0.2f)
        val bandCenter = size.width * bandShift
        val bandWidth = size.width * 0.28f
        val path =
          Path().apply {
            moveTo(bandCenter - bandWidth, 0f)
            lineTo(bandCenter + bandWidth * 0.35f, 0f)
            lineTo(bandCenter - bandWidth * 0.15f, size.height)
            lineTo(bandCenter - bandWidth * 1.5f, size.height)
            close()
          }
        drawPath(path = path, color = primaryColor.copy(alpha = 0.18f * alphaOut))
        val accentBand =
          Path().apply {
            moveTo(bandCenter + bandWidth * 0.35f, 0f)
            lineTo(bandCenter + bandWidth * 0.55f, 0f)
            lineTo(bandCenter + bandWidth * 0.05f, size.height)
            lineTo(bandCenter - bandWidth * 0.15f, size.height)
            close()
          }
        drawPath(path = accentBand, color = secondaryColor.copy(alpha = 0.34f * alphaOut))
      }

      ThemeApplyEffectStyle.PETAL_RIPPLE -> {
        val center = Offset(size.width * 0.5f, size.height * 0.45f)
        val maxR = size.maxDimension * 0.78f
        for (ring in 0..2) {
          val localT = ((t - ring * 0.10f) / 0.80f).coerceIn(0f, 1f)
          if (localT > 0f) {
            val ringAlpha = (1f - localT) * 0.40f
            drawCircle(
              color = if (ring % 2 == 0) primaryColor.copy(alpha = ringAlpha) else secondaryColor.copy(alpha = ringAlpha),
              radius = maxR * localT,
              center = center,
              style = Stroke(width = (2.5f - ring * 0.5f).dp.toPx()),
            )
          }
        }
      }

      ThemeApplyEffectStyle.PAPER_STAMP_PULSE -> {
        val pad = (12.dp.toPx()) * (1f - t * 0.6f)
        drawRoundRect(
          color = heroAccent.copy(alpha = 0.45f * alphaOut),
          topLeft = Offset(pad, pad),
          size = Size((size.width - pad * 2f).coerceAtLeast(1f), (size.height - pad * 2f).coerceAtLeast(1f)),
          cornerRadius = CornerRadius(18.dp.toPx(), 18.dp.toPx()),
          style = Stroke(width = 3.dp.toPx() * alphaOut),
        )
        drawCircle(
          color = primaryColor.copy(alpha = 0.16f * alphaOut),
          radius = size.maxDimension * 0.65f * t,
          center = Offset(size.width * 0.5f, size.height * 0.45f),
        )
      }

      ThemeApplyEffectStyle.VELVET_SWEEP -> {
        val sweepX = size.width * (t * 1.6f - 0.3f)
        val sheenWidth = size.width * 0.55f
        val brush =
          Brush.linearGradient(
            colors =
              listOf(
                Color.Transparent,
                primaryColor.copy(alpha = 0.22f * alphaOut),
                secondaryColor.copy(alpha = 0.14f * alphaOut),
                Color.Transparent,
              ),
            start = Offset(sweepX - sheenWidth, 0f),
            end = Offset(sweepX + sheenWidth, size.height * 0.7f),
          )
        drawRect(brush = brush)
      }

      ThemeApplyEffectStyle.BLUEPRINT_SCAN -> {
        val ruleY = size.height * t
        val washHeight = 56.dp.toPx()
        val washBrush =
          Brush.verticalGradient(
            colors =
              listOf(
                Color.Transparent,
                primaryColor.copy(alpha = 0.20f * alphaOut),
                primaryColor.copy(alpha = 0.05f * alphaOut),
              ),
            startY = (ruleY - washHeight).coerceAtLeast(0f),
            endY = ruleY,
          )
        drawRect(
          brush = washBrush,
          topLeft = Offset(0f, (ruleY - washHeight).coerceAtLeast(0f)),
          size = Size(size.width, washHeight),
        )
        drawLine(
          color = primaryColor.copy(alpha = 0.72f * alphaOut),
          start = Offset(0f, ruleY),
          end = Offset(size.width, ruleY),
          strokeWidth = 2.dp.toPx(),
        )
      }
    }
  }
}

/**
 * Primary Material 3 button enhanced with theme-aware spring press-scale, smooth width morphing,
 * and animated Idle / Loading / Success / Error icon & label transitions.
 */
@Composable
fun PocketActionButton(
  onClick: () -> Unit,
  text: String,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  actionState: AnimatedActionState = AnimatedActionState.IDLE,
  idleIcon: ImageVector? = null,
  loadingText: String = text,
  successText: String = text,
  errorText: String = text,
  shape: Shape = LocalPocketThemeIdentity.current.buttonShape,
  colors: ButtonColors = ButtonDefaults.buttonColors(),
  contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
) {
  val reducedMotion = rememberPrefersReducedMotion()
  val profile = LocalPocketThemeIdentity.current.motionProfile
  val interactionSource = remember { MutableInteractionSource() }
  val shakeX = rememberErrorShakeOffset(actionState, actionState == AnimatedActionState.ERROR, reducedMotion)
  val isPressed by interactionSource.collectIsPressedAsState()
  val pressElevation by
    animateFloatAsState(
      targetValue = if (enabled && isPressed) 0.5f else 2.5f,
      animationSpec = tween(PocketMotionSpecs.duration(110, reducedMotion)),
      label = "pocket_btn_elev",
    )

  Button(
    onClick = onClick,
    enabled = enabled && actionState != AnimatedActionState.LOADING,
    interactionSource = interactionSource,
    shape = shape,
    colors = colors,
    elevation = ButtonDefaults.buttonElevation(defaultElevation = pressElevation.dp, pressedElevation = 0.5.dp),
    contentPadding = contentPadding,
    modifier =
      modifier
        .pocketPressScale(interactionSource, enabled = enabled, reducedMotion = reducedMotion)
        .graphicsLayer { translationX = shakeX }
        .animateContentSize(
          spring(dampingRatio = profile.springDamping, stiffness = profile.springStiffness)
        ),
  ) {
    ActionButtonInnerContent(
      actionState = actionState,
      idleIcon = idleIcon,
      text = text,
      loadingText = loadingText,
      successText = successText,
      errorText = errorText,
      reducedMotion = reducedMotion,
    )
  }
}

/**
 * Tonal M3 button with theme-aware spring press-scale, icon morphing, and state transitions.
 */
@Composable
fun PocketTonalActionButton(
  onClick: () -> Unit,
  text: String,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  actionState: AnimatedActionState = AnimatedActionState.IDLE,
  idleIcon: ImageVector? = null,
  loadingText: String = text,
  successText: String = text,
  errorText: String = text,
  shape: Shape = LocalPocketThemeIdentity.current.buttonShape,
  colors: ButtonColors = ButtonDefaults.filledTonalButtonColors(),
  border: BorderStroke? = null,
  contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
) {
  val reducedMotion = rememberPrefersReducedMotion()
  val profile = LocalPocketThemeIdentity.current.motionProfile
  val interactionSource = remember { MutableInteractionSource() }
  val shakeX = rememberErrorShakeOffset(actionState, actionState == AnimatedActionState.ERROR, reducedMotion)

  FilledTonalButton(
    onClick = onClick,
    enabled = enabled && actionState != AnimatedActionState.LOADING,
    interactionSource = interactionSource,
    shape = shape,
    colors = colors,
    border = border,
    contentPadding = contentPadding,
    modifier =
      modifier
        .pocketPressScale(interactionSource, enabled = enabled, reducedMotion = reducedMotion)
        .graphicsLayer { translationX = shakeX }
        .animateContentSize(
          spring(dampingRatio = profile.springDamping, stiffness = profile.springStiffness)
        ),
  ) {
    ActionButtonInnerContent(
      actionState = actionState,
      idleIcon = idleIcon,
      text = text,
      loadingText = loadingText,
      successText = successText,
      errorText = errorText,
      reducedMotion = reducedMotion,
    )
  }
}

/**
 * Outlined M3 button with theme-aware spring press-scale, icon morphing, and state transitions.
 */
@Composable
fun PocketOutlinedActionButton(
  onClick: () -> Unit,
  text: String,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  actionState: AnimatedActionState = AnimatedActionState.IDLE,
  idleIcon: ImageVector? = null,
  loadingText: String = text,
  successText: String = text,
  errorText: String = text,
  shape: Shape = LocalPocketThemeIdentity.current.buttonShape,
  border: BorderStroke? = LocalPocketThemeIdentity.current.defaultOutlinedBorder(MaterialTheme.colorScheme.outline),
  colors: ButtonColors = ButtonDefaults.outlinedButtonColors(),
  contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
) {
  val reducedMotion = rememberPrefersReducedMotion()
  val profile = LocalPocketThemeIdentity.current.motionProfile
  val interactionSource = remember { MutableInteractionSource() }
  val shakeX = rememberErrorShakeOffset(actionState, actionState == AnimatedActionState.ERROR, reducedMotion)

  OutlinedButton(
    onClick = onClick,
    enabled = enabled && actionState != AnimatedActionState.LOADING,
    interactionSource = interactionSource,
    shape = shape,
    border = border,
    colors = colors,
    contentPadding = contentPadding,
    modifier =
      modifier
        .pocketPressScale(interactionSource, enabled = enabled, reducedMotion = reducedMotion)
        .graphicsLayer { translationX = shakeX }
        .animateContentSize(
          spring(dampingRatio = profile.springDamping, stiffness = profile.springStiffness)
        ),
  ) {
    ActionButtonInnerContent(
      actionState = actionState,
      idleIcon = idleIcon,
      text = text,
      loadingText = loadingText,
      successText = successText,
      errorText = errorText,
      reducedMotion = reducedMotion,
    )
  }
}

/**
 * IconButton with tactile spring press bounce shaped by the active theme's motion profile,
 * preserving standard 48dp accessibility touch targets.
 */
@Composable
fun PocketBounceIconButton(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  content: @Composable () -> Unit,
) {
  val reducedMotion = rememberPrefersReducedMotion()
  val interactionSource = remember { MutableInteractionSource() }
  val profile = LocalPocketThemeIdentity.current.motionProfile
  IconButton(
    onClick = onClick,
    enabled = enabled,
    interactionSource = interactionSource,
    modifier =
      modifier.pocketPressScale(
        interactionSource = interactionSource,
        enabled = enabled,
        pressedScale = (profile.pressedScale - 0.05f).coerceAtLeast(0.88f),
        reducedMotion = reducedMotion,
      ),
    content = content,
  )
}

@Composable
private fun RowScope.ActionButtonInnerContent(
  actionState: AnimatedActionState,
  idleIcon: ImageVector?,
  text: String,
  loadingText: String,
  successText: String,
  errorText: String,
  reducedMotion: Boolean,
) {
  val tint = LocalContentColor.current
  val hasIconSlot = idleIcon != null || actionState != AnimatedActionState.IDLE
  if (hasIconSlot) {
    AnimatedContent(
      targetState = actionState,
      transitionSpec = { PocketMotionSpecs.iconMorphTransform(reducedMotion) },
      label = "action_btn_icon",
    ) { state ->
      when (state) {
        AnimatedActionState.LOADING ->
          CircularProgressIndicator(
            modifier = Modifier.size(16.dp),
            strokeWidth = 2.dp,
            color = tint,
          )
        AnimatedActionState.SUCCESS ->
          Icon(
            imageVector = Icons.Filled.Check,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(18.dp),
          )
        AnimatedActionState.ERROR ->
          Icon(
            imageVector = Icons.Filled.ErrorOutline,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(18.dp),
          )
        AnimatedActionState.IDLE ->
          if (idleIcon != null) {
            Icon(
              imageVector = idleIcon,
              contentDescription = null,
              tint = tint,
              modifier = Modifier.size(18.dp),
            )
          }
      }
    }
    Spacer(Modifier.width(6.dp))
  }

  val displayLabel =
    when (actionState) {
      AnimatedActionState.IDLE -> text
      AnimatedActionState.LOADING -> loadingText
      AnimatedActionState.SUCCESS -> successText
      AnimatedActionState.ERROR -> errorText
    }
  Text(
    text = displayLabel,
    fontWeight = FontWeight.SemiBold,
    maxLines = 1,
    overflow = TextOverflow.Ellipsis,
  )
}

/**
 * Lightweight bounded AI scanning shimmer beam.
 * IMPORTANT: Only starts its infinite sweep coroutine while [isActive] is true and reduced motion
 * is disabled, so idle screens and closed dialogs burn zero animation frames.
 */
@Composable
fun AiScanSweepBar(
  isActive: Boolean,
  label: String,
  modifier: Modifier = Modifier,
  accentColor: Color = MaterialTheme.colorScheme.primary,
) {
  val reducedMotion = rememberPrefersReducedMotion()
  val profile = LocalPocketThemeIdentity.current.motionProfile
  AnimatedVisibility(
    visible = isActive,
    enter = PocketMotionSpecs.panelEnter(reducedMotion, profile),
    exit = PocketMotionSpecs.panelExit(reducedMotion, profile),
    modifier = modifier,
  ) {
    val sweepFraction =
      if (!reducedMotion && isActive) {
        val transition = rememberInfiniteTransition(label = "ai_scan_sweep")
        val value by
          transition.animateFloat(
            initialValue = -0.35f,
            targetValue = 1.35f,
            animationSpec =
              infiniteRepeatable(
                animation = tween(durationMillis = 1250, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Restart,
              ),
            label = "ai_scan_beam_x",
          )
        value
      } else {
        0.5f
      }

    Surface(
      shape = RoundedCornerShape(10.dp),
      color = accentColor.copy(alpha = 0.08f),
      border = BorderStroke(1.dp, accentColor.copy(alpha = 0.28f)),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Box(modifier = Modifier.fillMaxWidth()) {
        Canvas(modifier = Modifier.fillMaxWidth().height(34.dp)) {
          val beamWidth = size.width * 0.36f
          val startX = (sweepFraction * size.width) - beamWidth * 0.5f
          val brush =
            Brush.horizontalGradient(
              colors = listOf(Color.Transparent, accentColor.copy(alpha = 0.22f), Color.Transparent),
              startX = startX,
              endX = startX + beamWidth,
            )
          drawRoundRect(
            brush = brush,
            topLeft = Offset.Zero,
            size = Size(size.width, size.height),
            cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
          )
        }
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 7.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          CircularProgressIndicator(
            modifier = Modifier.size(14.dp),
            strokeWidth = 2.dp,
            color = accentColor,
          )
          Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = accentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}

/**
 * Lightweight animated entrance wrapper using GPU transforms only, adopting the active theme's
 * motion style (e.g. vertical ink settle, horizontal Bauhaus snap, organic botanical bloom).
 */
@Composable
fun SubtleEntranceBox(
  visible: Boolean,
  delayMillis: Int = 0,
  modifier: Modifier = Modifier,
  content: @Composable () -> Unit,
) {
  val reducedMotion = rememberPrefersReducedMotion()
  val profile = LocalPocketThemeIdentity.current.motionProfile
  val targetAlpha = if (visible) 1f else 0f
  val targetOffset = if (visible || reducedMotion) 0f else profile.entranceOffsetDp
  val targetScale = if (visible || reducedMotion) 1f else profile.entranceScaleStart
  val effectiveDelay = if (reducedMotion) 0 else delayMillis

  val alpha by
    animateFloatAsState(
      targetValue = targetAlpha,
      animationSpec =
        tween(
          durationMillis = PocketMotionSpecs.duration(profile.enterDurationMs, reducedMotion),
          delayMillis = effectiveDelay,
        ),
      label = "entrance_alpha",
    )
  val offsetVal by
    animateFloatAsState(
      targetValue = targetOffset,
      animationSpec =
        tween(
          durationMillis = PocketMotionSpecs.duration(profile.enterDurationMs, reducedMotion),
          delayMillis = effectiveDelay,
          easing = FastOutSlowInEasing,
        ),
      label = "entrance_offset",
    )
  val scaleVal by
    animateFloatAsState(
      targetValue = targetScale,
      animationSpec =
        if (reducedMotion) tween(1)
        else spring(dampingRatio = profile.springDamping, stiffness = profile.springStiffness),
      label = "entrance_scale",
    )

  val horizontalEntrance =
    profile.style == ThemeMotionStyle.BAUHAUS_SNAP ||
      profile.style == ThemeMotionStyle.DRAFTING_SLIDE

  Box(
    modifier =
      modifier.graphicsLayer {
        this.alpha = alpha
        if (horizontalEntrance) {
          translationX = offsetVal
        } else {
          translationY = offsetVal
        }
        scaleX = scaleVal
        scaleY = scaleVal
      }
  ) {
    content()
  }
}

/**
 * Smooth animated container background tint helper for selection / active states.
 */
@Composable
fun rememberAnimatedSelectionColor(
  isSelected: Boolean,
  selectedColor: Color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
  normalColor: Color = MaterialTheme.colorScheme.surface,
): Color {
  val reducedMotion = rememberPrefersReducedMotion()
  val color by
    animateColorAsState(
      targetValue = if (isSelected) selectedColor else normalColor,
      animationSpec = tween(PocketMotionSpecs.duration(180, reducedMotion)),
      label = "selection_tint",
    )
  return color
}
