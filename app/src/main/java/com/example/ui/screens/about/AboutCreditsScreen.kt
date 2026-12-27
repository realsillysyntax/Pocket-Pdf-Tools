package com.example.ui.screens.about

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.rememberPrefersReducedMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

@Composable
fun AboutCreditsScreen(
  pageType: AboutCreditsPageType,
  onExit: () -> Unit,
  scrollState: ScrollState = rememberScrollState(),
  autoScrollSpeedDpPerSec: Float = 38f,
  initialStartDelayMs: Long = 700L,
  resumeAfterTouchDelayMs: Long = 1800L,
  endingHoldDelayMs: Long = 1500L,
  fadeOutDurationMs: Long = 520L,
  prefersReducedMotionOverride: Boolean? = null,
) {
  val density = LocalDensity.current
  val prefersReducedMotion = prefersReducedMotionOverride ?: rememberPrefersReducedMotion()

  var hasEntered by remember(pageType) { mutableStateOf(false) }
  var hasStartedAutoScroll by remember(pageType) { mutableStateOf(false) }
  var isManuallyPaused by remember(pageType, prefersReducedMotion) {
    mutableStateOf(prefersReducedMotion)
  }
  var isUserTouching by remember(pageType) { mutableStateOf(false) }
  var resumeCooldownActive by remember(pageType) { mutableStateOf(false) }
  var isExitingFadeOut by remember(pageType) { mutableStateOf(false) }
  var hasCalledExit by remember(pageType) { mutableStateOf(false) }

  fun triggerImmediateExit() {
    if (hasCalledExit) return
    hasCalledExit = true
    isExitingFadeOut = false
    onExit()
  }

  DisposableEffect(pageType) {
    onDispose {
      hasCalledExit = true
    }
  }

  BackHandler(enabled = !hasCalledExit) {
    triggerImmediateExit()
  }

  val screenAlpha by
    animateFloatAsState(
      targetValue =
        when {
          isExitingFadeOut -> 0f
          hasEntered -> 1f
          else -> 0f
        },
      animationSpec =
        tween(
          durationMillis =
            when {
              prefersReducedMotion -> 1
              isExitingFadeOut -> fadeOutDurationMs.toInt().coerceAtLeast(1)
              else -> 420
            }
        ),
      label = "about_credits_alpha",
    )

  // Initial smooth fade-in and brief opening pause before vertical auto-scroll starts
  LaunchedEffect(pageType) {
    hasEntered = true
    if (initialStartDelayMs > 0L && !prefersReducedMotion) {
      delay(initialStartDelayMs)
    }
    hasStartedAutoScroll = true
  }

  // Cooldown timer after manual touch/drag + fling settle before gently resuming auto-scroll
  LaunchedEffect(isUserTouching, scrollState.isScrollInProgress, resumeCooldownActive, isManuallyPaused) {
    if (!isUserTouching && !scrollState.isScrollInProgress && resumeCooldownActive && !isManuallyPaused) {
      delay(resumeAfterTouchDelayMs)
      resumeCooldownActive = false
    }
  }

  // Smooth frame-synced vertical auto-scroll (immediately yields on any user touch/drag)
  val shouldRunAutoScroll =
    hasStartedAutoScroll &&
      !prefersReducedMotion &&
      !isManuallyPaused &&
      !isUserTouching &&
      !resumeCooldownActive &&
      !isExitingFadeOut &&
      !hasCalledExit

  LaunchedEffect(shouldRunAutoScroll, pageType, autoScrollSpeedDpPerSec) {
    if (!shouldRunAutoScroll) return@LaunchedEffect
    while (isActive && scrollState.maxValue == Int.MAX_VALUE) {
      withFrameNanos { }
    }
    val speedPxPerSec = with(density) { autoScrollSpeedDpPerSec.coerceAtLeast(8f).dp.toPx() }
    var lastFrameNanos = 0L
    var pixelRemainder = 0f

    while (isActive && scrollState.value < scrollState.maxValue) {
      val stepPx =
        withFrameNanos { frameNanos ->
          if (lastFrameNanos == 0L) {
            lastFrameNanos = frameNanos
            return@withFrameNanos 0f
          }
          val dtSec = ((frameNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
          lastFrameNanos = frameNanos
          pixelRemainder += speedPxPerSec * dtSec
          val whole = pixelRemainder.toInt()
          if (whole > 0) {
            pixelRemainder -= whole
            whole.toFloat()
          } else {
            0f
          }
        }
      if (stepPx > 0f && !isUserTouching && !isManuallyPaused && !isExitingFadeOut && !hasCalledExit) {
        val remaining = (scrollState.maxValue - scrollState.value).toFloat()
        if (remaining <= 0f) break
        scrollState.scrollBy(minOf(stepPx, remaining))
      }
    }
  }

  // Natural ending detection (both auto-scroll completion and manual scroll to bottom)
  val isAtBottom by remember(scrollState) {
    derivedStateOf {
      scrollState.maxValue in 0 until Int.MAX_VALUE &&
        scrollState.value >= (scrollState.maxValue - 2).coerceAtLeast(0)
    }
  }

  LaunchedEffect(
    isAtBottom,
    hasStartedAutoScroll,
    isUserTouching,
    scrollState.isScrollInProgress,
    isManuallyPaused,
    isExitingFadeOut,
    hasCalledExit,
  ) {
    if (
      isAtBottom &&
        hasStartedAutoScroll &&
        !isUserTouching &&
        !scrollState.isScrollInProgress &&
        !isManuallyPaused &&
        !isExitingFadeOut &&
        !hasCalledExit
    ) {
      val holdMs = if (scrollState.maxValue <= 4) maxOf(endingHoldDelayMs, 3500L) else endingHoldDelayMs
      delay(holdMs)
      if (isAtBottom && !isUserTouching && !isManuallyPaused && !hasCalledExit) {
        isExitingFadeOut = true
      }
    }
  }

  // Smooth fade-out transition before returning cleanly to exact previous Settings screen
  LaunchedEffect(isExitingFadeOut) {
    if (isExitingFadeOut && !hasCalledExit) {
      delay(if (prefersReducedMotion) 1L else fadeOutDurationMs)
      triggerImmediateExit()
    }
  }

  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(
          Brush.verticalGradient(
            colors =
              listOf(
                AboutCinemaPalette.BgTop,
                AboutCinemaPalette.BgMid,
                AboutCinemaPalette.BgBottom,
              )
          )
        )
        .graphicsLayer { alpha = screenAlpha }
        .testTag("about_credits_screen"),
  ) {
    Column(modifier = Modifier.fillMaxSize()) {
      // Minimal dark top navigation bar with safe drawing insets
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        IconButton(
          onClick = { triggerImmediateExit() },
          modifier = Modifier.size(48.dp).testTag("about_credits_back_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = "Back",
            tint = AboutCinemaPalette.TextPrimary,
          )
        }

        Text(
          text = if (pageType == AboutCreditsPageType.ABOUT) "About Pocket PDF" else "Credits & Special Thanks",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
          color = AboutCinemaPalette.TextSecondary,
          modifier = Modifier.testTag("about_credits_top_title"),
        )

        Surface(
          onClick = {
            if (isManuallyPaused) {
              isManuallyPaused = false
              resumeCooldownActive = false
            } else {
              isManuallyPaused = true
            }
          },
          shape = CircleShape,
          color = AboutCinemaPalette.SurfaceElevated.copy(alpha = 0.92f),
          border = BorderStroke(1.dp, AboutCinemaPalette.BorderSubtle),
          modifier = Modifier.heightIn(min = 48.dp).testTag("about_credits_pause_toggle"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
          ) {
            if (isManuallyPaused) {
              Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = "Resume scrolling",
                tint = AboutCinemaPalette.LavenderSoft,
                modifier = Modifier.size(16.dp),
              )
            } else {
              Canvas(modifier = Modifier.size(14.dp)) {
                val barW = size.width * 0.24f
                val barH = size.height * 0.72f
                val topY = (size.height - barH) * 0.5f
                drawRoundRect(
                  color = AboutCinemaPalette.LavenderSoft,
                  topLeft = androidx.compose.ui.geometry.Offset(size.width * 0.16f, topY),
                  size = androidx.compose.ui.geometry.Size(barW, barH),
                  cornerRadius = androidx.compose.ui.geometry.CornerRadius(2f, 2f),
                )
                drawRoundRect(
                  color = AboutCinemaPalette.LavenderSoft,
                  topLeft = androidx.compose.ui.geometry.Offset(size.width * 0.60f, topY),
                  size = androidx.compose.ui.geometry.Size(barW, barH),
                  cornerRadius = androidx.compose.ui.geometry.CornerRadius(2f, 2f),
                )
              }
            }
            Text(
              text = if (isManuallyPaused) "Resume" else "Pause",
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.SemiBold,
              color = AboutCinemaPalette.TextPrimary,
            )
          }
        }
      }

      // Main cinematic scroll viewport
      Box(
        modifier =
          Modifier.weight(1f)
            .fillMaxWidth()
            .pointerInput(pageType) {
              awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                isUserTouching = true
                resumeCooldownActive = true
                do {
                  val event = awaitPointerEvent(PointerEventPass.Initial)
                } while (event.changes.any { it.pressed })
                isUserTouching = false
                resumeCooldownActive = true
              }
            }
            .testTag("about_credits_scroll_viewport"),
      ) {
        Column(
          modifier =
            Modifier.fillMaxSize()
              .verticalScroll(scrollState)
              .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
              .padding(horizontal = 20.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().widthIn(max = 620.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Spacer(Modifier.height(24.dp))
            when (pageType) {
              AboutCreditsPageType.ABOUT -> AboutPocketPdfContent()
              AboutCreditsPageType.CREDITS -> CreditsAndThanksContent()
            }
            Spacer(Modifier.height(140.dp))
          }
        }

        // Top subtle fade edge
        Box(
          modifier =
            Modifier.fillMaxWidth()
              .height(36.dp)
              .align(Alignment.TopCenter)
              .background(
                Brush.verticalGradient(
                  colors = listOf(AboutCinemaPalette.BgTop, Color.Transparent)
                )
              )
        )

        // Bottom subtle fade edge
        Box(
          modifier =
            Modifier.fillMaxWidth()
              .height(56.dp)
              .align(Alignment.BottomCenter)
              .background(
                Brush.verticalGradient(
                  colors = listOf(Color.Transparent, AboutCinemaPalette.BgBottom)
                )
              )
        )
      }
    }
  }
}
