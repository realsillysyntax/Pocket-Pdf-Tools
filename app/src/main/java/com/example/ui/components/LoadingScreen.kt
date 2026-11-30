package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.LocalPocketThemeIdentity
import com.example.ui.theme.PocketMotionSpecs
import com.example.ui.theme.SketchCard
import com.example.ui.theme.SketchStickerBadge
import com.example.ui.theme.ThemeCardBorderMode
import com.example.ui.theme.buildChamferedPath
import com.example.ui.theme.buildSketchRectPath
import com.example.ui.theme.drawThemedProgress
import com.example.ui.theme.pocketThemedBackground
import com.example.ui.theme.rememberPrefersReducedMotion
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Theme-aware startup loading screen preserving the hand-drawn Pocket PDF logo while adapting
 * atmospheric paper/ink backdrops, hero frame geometry, and progress bar to the active artistic
 * visual identity (defaulting to Sumi Ink).
 */
@Composable
fun LoadingScreen(
  message: String = "Preparing your workspace...",
  subtitle: String = "Read • Scan • Sign • Organize",
  modifier: Modifier = Modifier,
) {
  val reducedMotion = rememberPrefersReducedMotion()
  val entryScale = remember { Animatable(if (reducedMotion) 1f else 0.95f) }
  val progressAnim = remember { Animatable(if (reducedMotion) 0.94f else 0.18f) }

  LaunchedEffect(reducedMotion) {
    if (reducedMotion) {
      entryScale.snapTo(1f)
      progressAnim.snapTo(0.94f)
    } else {
      entryScale.animateTo(
        targetValue = 1f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
      )
    }
  }

  LaunchedEffect(reducedMotion) {
    if (!reducedMotion) {
      progressAnim.animateTo(
        targetValue = 0.94f,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
      )
    }
  }

  val identity = LocalPocketThemeIdentity.current
  val isDark = identity.isDark
  val isSketchStyle = identity.cardBorderMode == ThemeCardBorderMode.HAND_INKED_SKETCH
  val isPlateStyle = identity.cardBorderMode == ThemeCardBorderMode.CYANOTYPE_PLATE
  val inkColor = MaterialTheme.colorScheme.outline
  val primaryColor = MaterialTheme.colorScheme.primary
  val secondaryColor = MaterialTheme.colorScheme.secondary
  val surfaceColor = MaterialTheme.colorScheme.surface
  val surfaceVariantColor = MaterialTheme.colorScheme.surfaceVariant
  val accentColor = identity.heroAccentColor
  val badgeColor = identity.badgeHighlightColor
  val badgeTextColor = identity.onBadgeHighlightColor

  val doodleFloat: Float
  val burstPulse: Float
  val penOrbit: Float
  if (!reducedMotion) {
    val infiniteTransition = rememberInfiniteTransition(label = "themed_loading_anim")
    val floatState by
      infiniteTransition.animateFloat(
        initialValue = -4f,
        targetValue = 4f,
        animationSpec =
          infiniteRepeatable(
            animation = tween(durationMillis = 1700, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
          ),
        label = "doodle_float",
      )
    val pulseState by
      infiniteTransition.animateFloat(
        initialValue = 0.95f,
        targetValue = 1.04f,
        animationSpec =
          infiniteRepeatable(
            animation = tween(durationMillis = 1300, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
          ),
        label = "burst_pulse",
      )
    val orbitState by
      infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec =
          infiniteRepeatable(
            animation = tween(durationMillis = 4800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
          ),
        label = "pen_orbit",
      )
    doodleFloat = floatState
    burstPulse = pulseState
    penOrbit = orbitState
  } else {
    doodleFloat = 0f
    burstPulse = 1f
    penOrbit = 0f
  }

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .pocketThemedBackground()
        .windowInsetsPadding(WindowInsets.safeDrawing)
        .padding(horizontal = 24.dp, vertical = 16.dp)
        .testTag("app_loading_screen"),
  ) {
    // Theme-matched background motifs
    Canvas(modifier = Modifier.fillMaxSize()) {
      val floatDy = doodleFloat.dp.toPx()
      if (isSketchStyle) {
        val doodleInk = inkColor.copy(alpha = if (isDark) 0.28f else 0.24f)
        val accentDoodle = accentColor.copy(alpha = if (isDark) 0.34f else 0.26f)
        val secondaryDoodle = secondaryColor.copy(alpha = if (isDark) 0.32f else 0.25f)

        drawSketchStar(
          center = Offset(size.width * 0.16f, size.height * 0.15f + floatDy * 0.6f),
          radius = 12.dp.toPx(),
          color = accentDoodle,
          strokeWidth = 2.dp.toPx(),
        )
        drawSketchStar(
          center = Offset(size.width * 0.25f, size.height * 0.11f - floatDy * 0.4f),
          radius = 6.dp.toPx(),
          color = doodleInk,
          strokeWidth = 1.6.dp.toPx(),
        )
        drawSketchLoop(
          origin = Offset(size.width * 0.78f, size.height * 0.14f - floatDy * 0.5f),
          scale = 1.dp.toPx(),
          color = secondaryDoodle,
          strokeWidth = 2.dp.toPx(),
        )
        val arcPath =
          Path().apply {
            moveTo(size.width * 0.10f, size.height * 0.80f + floatDy * 0.5f)
            quadraticTo(
              size.width * 0.22f,
              size.height * 0.72f,
              size.width * 0.30f,
              size.height * 0.83f - floatDy * 0.3f,
            )
          }
        drawPath(
          path = arcPath,
          color = doodleInk,
          style =
            Stroke(
              width = 1.8.dp.toPx(),
              cap = StrokeCap.Round,
              pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f),
            ),
        )
        drawMiniDocSketch(
          topLeft = Offset(size.width * 0.11f, size.height * 0.74f + floatDy * 0.4f),
          width = 24.dp.toPx(),
          height = 30.dp.toPx(),
          color = doodleInk,
          accent = accentDoodle,
        )
        drawSketchStar(
          center = Offset(size.width * 0.85f, size.height * 0.79f - floatDy * 0.6f),
          radius = 10.dp.toPx(),
          color = accentDoodle,
          strokeWidth = 1.8.dp.toPx(),
        )
      } else {
        // Sleek geometric / orbital arcs tailored to modern visual identities
        val ringTint = primaryColor.copy(alpha = if (isDark) 0.18f else 0.10f)
        val secTint = secondaryColor.copy(alpha = if (isDark) 0.16f else 0.10f)
        drawCircle(
          color = ringTint,
          radius = size.width * 0.42f * burstPulse,
          center = Offset(size.width * 0.5f, size.height * 0.38f),
          style = Stroke(width = 1.2.dp.toPx()),
        )
        drawCircle(
          color = secTint,
          radius = size.width * 0.58f,
          center = Offset(size.width * 0.5f, size.height * 0.38f + floatDy * 0.4f),
          style = Stroke(width = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 14f), 0f)),
        )
      }
    }

    Column(
      modifier = Modifier.fillMaxSize(),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Box(
        modifier =
          Modifier.weight(1f)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        contentAlignment = Alignment.Center,
      ) {
        Column(
          modifier =
            Modifier.fillMaxWidth()
              .padding(vertical = 12.dp)
              .graphicsLayer {
                scaleX = entryScale.value
                scaleY = entryScale.value
              },
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.Center,
        ) {
          Box(modifier = Modifier.size(184.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize()) {
              val center = Offset(size.width * 0.5f, size.height * 0.5f)
              val cardSize = 132.dp.toPx()
              val left = center.x - cardSize * 0.5f
              val top = center.y - cardSize * 0.5f

              drawCircle(
                color = accentColor.copy(alpha = if (isDark) 0.22f else 0.12f),
                radius = 70.dp.toPx() * burstPulse,
                center = center,
              )

              when {
                isSketchStyle -> {
                  val backPath =
                    buildSketchRectPath(
                      width = cardSize,
                      height = cardSize,
                      cornerRadiusPx = 28.dp.toPx(),
                      wobblePx = 2.6.dp.toPx(),
                      seed = 19,
                      offsetX = left + 5.dp.toPx(),
                      offsetY = top + 5.dp.toPx(),
                    )
                  drawPath(path = backPath, color = inkColor.copy(alpha = if (isDark) 0.5f else 0.85f))

                  val frontPath =
                    buildSketchRectPath(
                      width = cardSize,
                      height = cardSize,
                      cornerRadiusPx = 28.dp.toPx(),
                      wobblePx = 2.4.dp.toPx(),
                      seed = 11,
                      offsetX = left,
                      offsetY = top,
                    )
                  drawPath(path = frontPath, color = surfaceColor)
                  drawPath(
                    path = frontPath,
                    color = inkColor,
                    style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                  )

                  val rayAngles = listOf(-142f, -124f, -38f, 38f, 140f)
                  rayAngles.forEachIndexed { idx, deg ->
                    val rad = (deg * PI / 180.0).toFloat() + sin(penOrbit + idx) * 0.04f
                    val rInner = 71.dp.toPx()
                    val rOuter = (77.dp.toPx() + (idx % 2) * 3.5.dp.toPx()) * burstPulse
                    drawLine(
                      color = if (idx % 2 == 0) accentColor else inkColor.copy(alpha = 0.75f),
                      start = Offset(center.x + cos(rad) * rInner, center.y + sin(rad) * rInner),
                      end = Offset(center.x + cos(rad) * rOuter, center.y + sin(rad) * rOuter),
                      strokeWidth = 2.6.dp.toPx(),
                      cap = StrokeCap.Round,
                    )
                  }
                }

                isPlateStyle -> {
                  val platePath =
                    buildChamferedPath(
                      width = cardSize,
                      height = cardSize,
                      majorCutPx = 16.dp.toPx(),
                      minorCutPx = 6.dp.toPx(),
                      offsetX = left,
                      offsetY = top,
                    )
                  drawPath(path = platePath, color = surfaceColor)
                  drawPath(
                    path = platePath,
                    color = primaryColor,
                    style = Stroke(width = 1.8.dp.toPx()),
                  )
                }

                else -> {
                  val radiusPx = 28.dp.toPx()
                  if (identity.glowAlpha > 0.04f) {
                    drawRoundRect(
                      color = identity.glowColor.copy(alpha = identity.glowAlpha * 0.55f),
                      topLeft = Offset(left - 2.dp.toPx(), top - 2.dp.toPx()),
                      size = Size(cardSize + 4.dp.toPx(), cardSize + 4.dp.toPx()),
                      cornerRadius = CornerRadius(radiusPx + 2.dp.toPx(), radiusPx + 2.dp.toPx()),
                      style = Stroke(width = 4.dp.toPx()),
                    )
                  }
                  drawRoundRect(
                    color = surfaceColor,
                    topLeft = Offset(left, top),
                    size = Size(cardSize, cardSize),
                    cornerRadius = CornerRadius(radiusPx, radiusPx),
                  )
                  drawRoundRect(
                    brush = Brush.linearGradient(colors = listOf(primaryColor, secondaryColor)),
                    topLeft = Offset(left, top),
                    size = Size(cardSize, cardSize),
                    cornerRadius = CornerRadius(radiusPx, radiusPx),
                    style = Stroke(width = 1.8.dp.toPx()),
                  )
                }
              }
            }

            Image(
              painter = painterResource(id = R.drawable.img_pocket_pdf_logo),
              contentDescription = "Pocket PDF Tools logo",
              contentScale = ContentScale.Crop,
              modifier =
                Modifier.size(104.dp)
                  .graphicsLayer {
                    translationY = if (isSketchStyle) doodleFloat * 0.75f else doodleFloat * 0.45f
                    rotationZ = if (isSketchStyle) -2.0f + doodleFloat * 0.22f else 0f
                  }
                  .clip(RoundedCornerShape(22.dp))
                  .testTag("loading_logo_image"),
            )
          }

          Spacer(modifier = Modifier.height(18.dp))

          Text(
            text = "Pocket PDF Tools",
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
          )

          Canvas(modifier = Modifier.width(196.dp).height(10.dp)) {
            if (isSketchStyle) {
              val swoosh =
                Path().apply {
                  moveTo(6.dp.toPx(), 6.dp.toPx())
                  quadraticTo(size.width * 0.45f, 1.dp.toPx(), size.width - 8.dp.toPx(), 5.dp.toPx())
                }
              drawPath(
                path = swoosh,
                color = accentColor,
                style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round),
              )
              val secondaryStroke =
                Path().apply {
                  moveTo(28.dp.toPx(), 9.dp.toPx())
                  quadraticTo(size.width * 0.55f, 6.dp.toPx(), size.width - 30.dp.toPx(), 8.5.dp.toPx())
                }
              drawPath(
                path = secondaryStroke,
                color = primaryColor.copy(alpha = 0.45f),
                style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round),
              )
            } else {
              drawLine(
                brush = Brush.horizontalGradient(colors = listOf(Color.Transparent, primaryColor, secondaryColor, Color.Transparent)),
                start = Offset(16.dp.toPx(), size.height * 0.5f),
                end = Offset(size.width - 16.dp.toPx(), size.height * 0.5f),
                strokeWidth = 2.4.dp.toPx(),
                cap = StrokeCap.Round,
              )
            }
          }

          Spacer(modifier = Modifier.height(12.dp))

          SketchStickerBadge(
            containerColor = badgeColor,
            strokeColor = inkColor,
            seed = 23,
          ) {
            Text(
              text = subtitle,
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.Bold,
              color = badgeTextColor,
              textAlign = TextAlign.Center,
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            )
          }

          Spacer(modifier = Modifier.height(24.dp))

          Box(
            modifier =
              Modifier.width(220.dp).height(18.dp).testTag("loading_progress_indicator"),
          ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
              drawThemedProgress(
                progressFraction = progressAnim.value,
                fillColor = accentColor,
                hatchColor = secondaryColor,
                trackColor = surfaceVariantColor,
                outlineColor = inkColor,
                cornerRadiusPx = 9.dp.toPx(),
                useSketchStyle = identity.useSketchProgressBar,
              )
            }
          }

          Spacer(modifier = Modifier.height(12.dp))

          Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
          )
        }
      }

      Spacer(modifier = Modifier.height(8.dp))

      SketchStickerBadge(
        modifier = Modifier.padding(bottom = 4.dp),
        containerColor = surfaceColor,
        strokeColor = inkColor.copy(alpha = 0.8f),
        seed = 41,
      ) {
        Text(
          text = "POCKET PDF • ${identity.displayName.uppercase()}",
          style = MaterialTheme.typography.labelSmall,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
        )
      }
    }
  }
}

private fun DrawScope.drawSketchStar(
  center: Offset,
  radius: Float,
  color: Color,
  strokeWidth: Float,
) {
  val inner = radius * 0.28f
  val path =
    Path().apply {
      moveTo(center.x, center.y - radius)
      quadraticTo(center.x + inner * 0.4f, center.y - inner * 0.4f, center.x + radius, center.y)
      quadraticTo(center.x + inner * 0.4f, center.y + inner * 0.4f, center.x, center.y + radius)
      quadraticTo(center.x - inner * 0.4f, center.y + inner * 0.4f, center.x - radius, center.y)
      quadraticTo(center.x - inner * 0.4f, center.y - inner * 0.4f, center.x, center.y - radius)
      close()
    }
  drawPath(
    path = path,
    color = color,
    style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round),
  )
}

private fun DrawScope.drawSketchLoop(
  origin: Offset,
  scale: Float,
  color: Color,
  strokeWidth: Float,
) {
  val path =
    Path().apply {
      moveTo(origin.x, origin.y)
      cubicTo(
        origin.x + 14f * scale,
        origin.y - 14f * scale,
        origin.x + 26f * scale,
        origin.y + 8f * scale,
        origin.x + 12f * scale,
        origin.y + 12f * scale,
      )
      cubicTo(
        origin.x + 2f * scale,
        origin.y + 14f * scale,
        origin.x + 10f * scale,
        origin.y - 6f * scale,
        origin.x + 28f * scale,
        origin.y - 4f * scale,
      )
    }
  drawPath(
    path = path,
    color = color,
    style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round),
  )
}

private fun DrawScope.drawMiniDocSketch(
  topLeft: Offset,
  width: Float,
  height: Float,
  color: Color,
  accent: Color,
) {
  val fold = width * 0.3f
  val doc =
    Path().apply {
      moveTo(topLeft.x, topLeft.y)
      lineTo(topLeft.x + width - fold, topLeft.y)
      lineTo(topLeft.x + width, topLeft.y + fold)
      lineTo(topLeft.x + width, topLeft.y + height)
      lineTo(topLeft.x, topLeft.y + height)
      close()
    }
  drawPath(
    path = doc,
    color = color,
    style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
  )
  drawLine(
    color = accent,
    start = Offset(topLeft.x + width * 0.22f, topLeft.y + height * 0.45f),
    end = Offset(topLeft.x + width * 0.78f, topLeft.y + height * 0.45f),
    strokeWidth = 1.8.dp.toPx(),
    cap = StrokeCap.Round,
  )
  drawLine(
    color = color,
    start = Offset(topLeft.x + width * 0.22f, topLeft.y + height * 0.65f),
    end = Offset(topLeft.x + width * 0.65f, topLeft.y + height * 0.65f),
    strokeWidth = 1.5.dp.toPx(),
    cap = StrokeCap.Round,
  )
}

/**
 * Theme-adaptive translucent modal overlay displayed during active PDF/OCR processing tasks.
 */
@Composable
fun MinimalProcessingOverlay(
  message: String = "Processing PDF...",
  modifier: Modifier = Modifier,
) {
  val identity = LocalPocketThemeIdentity.current
  val reducedMotion = rememberPrefersReducedMotion()
  val cardScale = remember { Animatable(if (reducedMotion) 1f else 0.93f) }
  LaunchedEffect(reducedMotion) {
    if (!reducedMotion) {
      cardScale.animateTo(1f, PocketMotionSpecs.quickSpring(false))
    } else {
      cardScale.snapTo(1f)
    }
  }

  val progressSweep =
    if (!reducedMotion) {
      val infiniteTransition = rememberInfiniteTransition(label = "processing_themed")
      val sweep by
        infiniteTransition.animateFloat(
          initialValue = 0.2f,
          targetValue = 0.92f,
          animationSpec =
            infiniteRepeatable(
              animation = tween(durationMillis = 1000, easing = FastOutSlowInEasing),
              repeatMode = RepeatMode.Reverse,
            ),
          label = "overlay_sweep",
        )
      sweep
    } else {
      0.65f
    }

  val inkColor = MaterialTheme.colorScheme.outline
  val surfaceVariantColor = MaterialTheme.colorScheme.surfaceVariant
  val primaryColor = MaterialTheme.colorScheme.primary
  val secondaryColor = MaterialTheme.colorScheme.secondary

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(MaterialTheme.colorScheme.background.copy(alpha = 0.78f))
        .testTag("processing_overlay"),
    contentAlignment = Alignment.Center,
  ) {
    SketchCard(
      seed = 55,
      modifier =
        Modifier.padding(24.dp).graphicsLayer {
          scaleX = cardScale.value
          scaleY = cardScale.value
        },
      containerColor = MaterialTheme.colorScheme.surface,
    ) {
      Column(
        modifier = Modifier.padding(horizontal = 28.dp, vertical = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Box(modifier = Modifier.width(164.dp).height(14.dp)) {
          Canvas(modifier = Modifier.fillMaxSize()) {
            drawThemedProgress(
              progressFraction = progressSweep,
              fillColor = primaryColor,
              hatchColor = secondaryColor,
              trackColor = surfaceVariantColor,
              outlineColor = inkColor,
              cornerRadiusPx = 7.dp.toPx(),
              useSketchStyle = identity.useSketchProgressBar,
            )
          }
        }
        Text(
          text = message,
          style = MaterialTheme.typography.bodyLarge,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }
    }
  }
}
