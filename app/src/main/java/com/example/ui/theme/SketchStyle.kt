package com.example.ui.theme

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.takeOrElse
import com.example.perf.DevicePerformanceTier
import java.io.File
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Deterministic organic hand-drawn rounded box path used by Warm Elegance (and custom sketch themes)
 * so cards and badges retain authentic pen-inked curves without flickering.
 */
fun buildSketchRectPath(
  width: Float,
  height: Float,
  cornerRadiusPx: Float,
  wobblePx: Float,
  seed: Int,
  offsetX: Float = 0f,
  offsetY: Float = 0f,
): Path {
  val r = cornerRadiusPx.coerceAtMost(minOf(width, height) * 0.35f)
  val p1 = sin(seed * 1.37f) * wobblePx
  val p2 = sin(seed * 2.91f + 0.7f) * wobblePx
  val p3 = sin(seed * 4.13f + 1.4f) * wobblePx
  val p4 = sin(seed * 5.79f + 2.1f) * wobblePx

  return Path().apply {
    moveTo(offsetX + r, offsetY + p1 * 0.4f)
    quadraticTo(
      offsetX + width * 0.5f,
      offsetY - p2,
      offsetX + width - r,
      offsetY + p3 * 0.35f,
    )
    quadraticTo(
      offsetX + width + p1 * 0.2f,
      offsetY - p4 * 0.2f,
      offsetX + width + p2 * 0.35f,
      offsetY + r,
    )
    quadraticTo(
      offsetX + width + p3,
      offsetY + height * 0.5f,
      offsetX + width - p4 * 0.35f,
      offsetY + height - r,
    )
    quadraticTo(
      offsetX + width + p2 * 0.2f,
      offsetY + height + p1 * 0.2f,
      offsetX + width - r,
      offsetY + height + p3 * 0.35f,
    )
    quadraticTo(
      offsetX + width * 0.5f,
      offsetY + height + p4,
      offsetX + r,
      offsetY + height - p2 * 0.35f,
    )
    quadraticTo(
      offsetX - p1 * 0.2f,
      offsetY + height + p3 * 0.2f,
      offsetX - p4 * 0.35f,
      offsetY + height - r,
    )
    quadraticTo(
      offsetX - p1,
      offsetY + height * 0.5f,
      offsetX + p2 * 0.35f,
      offsetY + r,
    )
    quadraticTo(
      offsetX - p3 * 0.2f,
      offsetY - p2 * 0.2f,
      offsetX + r,
      offsetY + p1 * 0.4f,
    )
    close()
  }
}

fun buildChamferedPath(
  width: Float,
  height: Float,
  majorCutPx: Float,
  minorCutPx: Float,
  offsetX: Float = 0f,
  offsetY: Float = 0f,
): Path {
  val maxCut = minOf(width, height) * 0.42f
  val cMaj = majorCutPx.coerceIn(0f, maxCut)
  val cMin = minorCutPx.coerceIn(0f, maxCut)
  return Path().apply {
    moveTo(offsetX + cMaj, offsetY)
    lineTo(offsetX + width - cMin, offsetY)
    lineTo(offsetX + width, offsetY + cMin)
    lineTo(offsetX + width, offsetY + height - cMaj)
    lineTo(offsetX + width - cMaj, offsetY + height)
    lineTo(offsetX + cMin, offsetY + height)
    lineTo(offsetX, offsetY + height - cMin)
    lineTo(offsetX, offsetY + cMaj)
    close()
  }
}

/**
 * Renders the complete theme atmosphere (solid, gradient, bespoke geometric/botanical/paper texture,
 * validated custom color tint, or photo wallpaper with automatic readability scrim).
 */
@Composable
fun Modifier.pocketThemedBackground(
  overrideIdentity: PocketThemeIdentity? = null,
  overrideBgConfig: ThemeBackgroundConfig? = null,
  overrideBaseColor: Color? = null,
): Modifier {
  val context = LocalContext.current
  val identity = overrideIdentity ?: LocalPocketThemeIdentity.current
  val bgConfig = overrideBgConfig ?: LocalThemeBackgroundConfig.current
  val baseColor = overrideBaseColor ?: MaterialTheme.colorScheme.background
  val secondaryAccent = MaterialTheme.colorScheme.secondary

  val wallpaperBitmap by
    produceState<ImageBitmap?>(
      initialValue = null,
      key1 = bgConfig.mode,
      key2 = bgConfig.customImagePath,
    ) {
      val path = bgConfig.customImagePath
      value =
        if (bgConfig.mode == ThemeBackgroundMode.CUSTOM_IMAGE && !path.isNullOrBlank()) {
          withContext(Dispatchers.IO) {
            runCatching {
              val file = File(path)
              if (file.exists()) {
                val maxDim = DevicePerformanceTier.profile(context).maxWallpaperDimPx
                val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.absolutePath, boundsOpts)
                var sample = 1
                val outMax = maxOf(boundsOpts.outWidth, boundsOpts.outHeight)
                if (outMax > maxDim && maxDim > 0) {
                  while (outMax / (sample * 2) >= maxDim) {
                    sample *= 2
                  }
                }
                val decodeOpts =
                  BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.RGB_565
                  }
                BitmapFactory.decodeFile(file.absolutePath, decodeOpts)?.asImageBitmap()
              } else {
                null
              }
            }.getOrNull()
          }
        } else {
          null
        }
    }

  return this.drawWithCache {
    val activeBitmap = wallpaperBitmap
    if (bgConfig.mode == ThemeBackgroundMode.CUSTOM_IMAGE && activeBitmap != null) {
      val srcW = activeBitmap.width.toFloat().coerceAtLeast(1f)
      val srcH = activeBitmap.height.toFloat().coerceAtLeast(1f)
      val scale = maxOf(size.width / srcW, size.height / srcH)
      val dstW = (srcW * scale).roundToInt().coerceAtLeast(1)
      val dstH = (srcH * scale).roundToInt().coerceAtLeast(1)
      val dstOffset = IntOffset(((size.width - dstW) * 0.5f).roundToInt(), ((size.height - dstH) * 0.5f).roundToInt())
      val dstSize = IntSize(dstW, dstH)
      val scrimBrush =
        Brush.verticalGradient(
          colors =
            listOf(
              baseColor.copy(alpha = if (identity.isDark) 0.72f else 0.76f),
              baseColor.copy(alpha = if (identity.isDark) 0.84f else 0.86f),
            ),
        )
      return@drawWithCache onDrawBehind {
        drawImage(image = activeBitmap, dstOffset = dstOffset, dstSize = dstSize)
        drawRect(brush = scrimBrush)
      }
    }

    val effectiveMode =
      when (bgConfig.mode) {
        ThemeBackgroundMode.THEME_DEFAULT -> identity.defaultBgMode
        ThemeBackgroundMode.CUSTOM_IMAGE -> identity.defaultBgMode
        else -> bgConfig.mode
      }

    when (effectiveMode) {
      ThemeBackgroundMode.SOLID -> {
        onDrawBehind { drawRect(color = baseColor) }
      }

      ThemeBackgroundMode.CUSTOM_COLOR -> {
        val rawCustom = parseHexColorOrNull(bgConfig.customColorHex) ?: baseColor
        val customLum = computeRelativeLuminance(rawCustom)
        val safeBase =
          if (identity.isDark && customLum > 0.32f) {
            lerp(rawCustom, baseColor, 0.72f)
          } else if (!identity.isDark && customLum < 0.25f) {
            lerp(rawCustom, baseColor, 0.74f)
          } else {
            rawCustom
          }
        val bottomTone =
          lerp(
            safeBase,
            if (identity.isDark) Color(0xFF03050C) else Color(0xFFE2E8F0),
            0.22f,
          )
        val bgBrush = Brush.verticalGradient(colors = listOf(safeBase, bottomTone))
        val glowCenter = Offset(size.width * 0.85f, size.height * 0.12f)
        val glowRadius = (size.maxDimension * 0.55f).coerceAtLeast(1f)
        val glowBrush =
          Brush.radialGradient(
            colors = listOf(identity.glowColor.copy(alpha = 0.14f), Color.Transparent),
            center = glowCenter,
            radius = glowRadius,
          )
        onDrawBehind {
          drawRect(brush = bgBrush)
          drawCircle(brush = glowBrush, center = glowCenter, radius = glowRadius)
        }
      }

      ThemeBackgroundMode.SUBTLE_GRADIENT -> {
        val bgBrush =
          Brush.verticalGradient(colors = listOf(identity.gradientTop, identity.gradientBottom))
        val glowCenter = Offset(size.width * 0.88f, size.height * 0.10f)
        val glowRadius = (size.maxDimension * 0.52f).coerceAtLeast(1f)
        val glowBrush =
          Brush.radialGradient(
            colors =
              listOf(
                identity.glowColor.copy(alpha = identity.glowAlpha.coerceAtLeast(0.10f) * 0.75f),
                Color.Transparent,
              ),
            center = glowCenter,
            radius = glowRadius,
          )
        onDrawBehind {
          drawRect(brush = bgBrush)
          drawCircle(brush = glowBrush, center = glowCenter, radius = glowRadius)
        }
      }

      else -> {
        val bgBrush =
          Brush.verticalGradient(colors = listOf(identity.gradientTop, identity.gradientBottom))
        onDrawBehind {
          drawRect(brush = bgBrush)
          drawThemeAtmosphereTexture(
            identity = identity,
            secondaryAccent = secondaryAccent,
          )
        }
      }
    }
  }
}

private fun DrawScope.drawThemeAtmosphereTexture(
  identity: PocketThemeIdentity,
  secondaryAccent: Color,
) {
  when (identity.textureKind) {
    BackgroundTextureKind.WASHI_GRAIN -> {
      // Quiet Japanese washi paper fibers + subtle vermilion seal mark in top corner
      val fiberColor = identity.textureTint.copy(alpha = identity.textureAlpha)
      val altFiber = secondaryAccent.copy(alpha = identity.textureAlpha * 0.65f)
      for (i in 0 until 26) {
        val x1 = (sin(i * 12.9898f) * 0.5f + 0.5f) * size.width
        val y1 = (sin(i * 78.233f + 1.1f) * 0.5f + 0.5f) * size.height
        val len = (14f + (i % 4) * 7f).dp.toPx()
        val dy = ((i % 3) - 1) * 3.dp.toPx()
        drawLine(
          color = if (i % 3 == 0) altFiber else fiberColor,
          start = Offset(x1, y1),
          end = Offset(x1 + len, y1 + dy),
          strokeWidth = 0.85.dp.toPx(),
          cap = StrokeCap.Round,
        )
      }
      // Subtle horizon ink wash band at very bottom
      drawRect(
        brush =
          Brush.verticalGradient(
            colors = listOf(Color.Transparent, identity.heroAccentColor.copy(alpha = 0.05f)),
            startY = size.height * 0.72f,
            endY = size.height,
          ),
      )
    }

    BackgroundTextureKind.SWISS_GRID -> {
      // Clean Bauhaus architectural drafting grid + subtle primary geometric corner block
      val step = 36.dp.toPx()
      val lineColor = identity.textureTint.copy(alpha = identity.textureAlpha)
      var gx = step
      while (gx < size.width) {
        drawLine(lineColor, Offset(gx, 0f), Offset(gx, size.height), strokeWidth = 0.65.dp.toPx())
        gx += step
      }
      var gy = step
      while (gy < size.height) {
        drawLine(lineColor, Offset(0f, gy), Offset(size.width, gy), strokeWidth = 0.65.dp.toPx())
        gy += step
      }
      drawCircle(
        color = identity.heroAccentColor.copy(alpha = 0.06f),
        radius = size.width * 0.24f,
        center = Offset(size.width * 0.92f, size.height * 0.08f),
      )
    }

    BackgroundTextureKind.HERBARIUM_LINEN -> {
      // Botanical pressed-paper weave + serene curved botanical stem arcs
      val step = 28.dp.toPx()
      val weaveColor = identity.textureTint.copy(alpha = identity.textureAlpha * 0.55f)
      var y = step
      while (y < size.height) {
        drawLine(weaveColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 0.55.dp.toPx())
        y += step
      }
      val arcStroke = identity.textureTint.copy(alpha = 0.14f)
      drawCircle(
        color = arcStroke,
        radius = size.width * 0.62f,
        center = Offset(size.width * 0.96f, size.height * 0.06f),
        style = Stroke(width = 1.15.dp.toPx()),
      )
      drawCircle(
        color = arcStroke.copy(alpha = 0.09f),
        radius = size.width * 0.84f,
        center = Offset(size.width * 0.96f, size.height * 0.06f),
        style = Stroke(width = 0.85.dp.toPx()),
      )
    }

    BackgroundTextureKind.SKETCH_PAPER -> {
      // Warm sketchbook dot-grid paper + terracotta margin line
      val spacing = 22.dp.toPx()
      val dotRadius = 1.05.dp.toPx()
      val dotPaint = identity.textureTint.copy(alpha = identity.textureAlpha)

      var y = spacing * 0.6f
      while (y < size.height) {
        var x = spacing * 0.6f
        while (x < size.width) {
          drawCircle(color = dotPaint, radius = dotRadius, center = Offset(x, y))
          x += spacing
        }
        y += spacing
      }

      val marginX = 20.dp.toPx()
      if (size.width > marginX * 4f) {
        drawLine(
          color = identity.heroAccentColor.copy(alpha = 0.12f),
          start = Offset(marginX, 0f),
          end = Offset(marginX, size.height),
          strokeWidth = 1.dp.toPx(),
        )
      }
    }

    BackgroundTextureKind.CANVAS_WEAVE -> {
      // Gallery gouache fine cross-linen weave + quiet frame margin line
      val weaveStep = 24.dp.toPx()
      val vColor = identity.textureTint.copy(alpha = identity.textureAlpha * 0.45f)
      val hColor = secondaryAccent.copy(alpha = identity.textureAlpha * 0.35f)
      var x = weaveStep
      while (x < size.width) {
        drawLine(vColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 0.5.dp.toPx())
        x += weaveStep
      }
      var y = weaveStep
      while (y < size.height) {
        drawLine(hColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 0.5.dp.toPx())
        y += weaveStep
      }
    }

    BackgroundTextureKind.CYANOTYPE_PAPER -> {
      // Crisp Prussian blue architectural blueprint grid + subtle margin crop marks
      val gridStep = 26.dp.toPx()
      val gridColor = identity.textureTint.copy(alpha = identity.textureAlpha * 0.55f)
      var gx = gridStep
      while (gx < size.width) {
        drawLine(gridColor, Offset(gx, 0f), Offset(gx, size.height), strokeWidth = 0.65.dp.toPx())
        gx += gridStep
      }
      var gy = gridStep
      while (gy < size.height) {
        drawLine(gridColor, Offset(0f, gy), Offset(size.width, gy), strokeWidth = 0.65.dp.toPx())
        gy += gridStep
      }
      val tickLen = 14.dp.toPx()
      val margin = 12.dp.toPx()
      val markColor = identity.textureTint.copy(alpha = 0.24f)
      drawLine(markColor, Offset(margin, margin), Offset(margin + tickLen, margin), strokeWidth = 1.dp.toPx())
      drawLine(markColor, Offset(margin, margin), Offset(margin, margin + tickLen), strokeWidth = 1.dp.toPx())
      drawLine(
        markColor,
        Offset(size.width - margin - tickLen, size.height - margin),
        Offset(size.width - margin, size.height - margin),
        strokeWidth = 1.dp.toPx(),
      )
    }
  }
}

/**
 * Backward-compatible alias that now renders the active theme's full atmosphere & background config.
 */
@Composable
fun Modifier.sketchPaperBackground(
  paperColor: Color = MaterialTheme.colorScheme.background,
  dotColor: Color = MaterialTheme.colorScheme.outlineVariant,
  marginRuleColor: Color = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
): Modifier = pocketThemedBackground(overrideBaseColor = paperColor)

/**
 * Theme-adaptive container card that shifts surface borders, corners, shadows, and press
 * mechanics authentically across Sumi Ink, Bauhaus Print, Botanical Press, Terracotta Atelier,
 * Nocturne Gouache, and Cyanotype Studio.
 */
@Composable
fun SketchCard(
  modifier: Modifier = Modifier,
  seed: Int = 1,
  containerColor: Color = MaterialTheme.colorScheme.surface,
  contentColor: Color = MaterialTheme.colorScheme.onSurface,
  strokeColor: Color = MaterialTheme.colorScheme.outline,
  shadowColor: Color? = null,
  cornerRadius: Dp = Dp.Unspecified,
  strokeWidth: Dp = Dp.Unspecified,
  shadowOffset: Dp = Dp.Unspecified,
  onClick: (() -> Unit)? = null,
  content: @Composable BoxScope.() -> Unit,
) {
  val identity = LocalPocketThemeIdentity.current
  val isDark = identity.isDark
  val reducedMotion = rememberPrefersReducedMotion()

  val resolvedCornerRadius = cornerRadius.takeOrElse { identity.cardCornerRadius }
  val resolvedStrokeWidth = strokeWidth.takeOrElse { identity.cardStrokeWidth }
  val resolvedShadowOffset =
    shadowOffset.takeOrElse { identity.cardShadowOffset }
      .let { requested ->
        if (
          identity.cardBorderMode == ThemeCardBorderMode.HAND_INKED_SKETCH ||
          identity.cardBorderMode == ThemeCardBorderMode.BAUHAUS_GRID
        ) {
          requested
        } else {
          0.dp
        }
      }

  val resolvedOutlineColor =
    when (identity.cardBorderMode) {
      ThemeCardBorderMode.HAND_INKED_SKETCH -> strokeColor
      ThemeCardBorderMode.BAUHAUS_GRID -> strokeColor.copy(alpha = if (isDark) 0.72f else 0.82f)
      ThemeCardBorderMode.GOUACHE_FRAME -> identity.accentRimColor.copy(alpha = 0.78f)
      ThemeCardBorderMode.CYANOTYPE_PLATE -> identity.accentRimColor.copy(alpha = 0.82f)
      ThemeCardBorderMode.BOTANICAL_FOLIO -> strokeColor.copy(alpha = 0.56f)
      ThemeCardBorderMode.SUMI_WASH -> strokeColor.copy(alpha = if (isDark) 0.58f else 0.42f)
    }

  val resolvedShadow =
    shadowColor
      ?: when {
        identity.cardBorderMode == ThemeCardBorderMode.BAUHAUS_GRID ->
          if (isDark) identity.accentRimColor.copy(alpha = 0.45f)
          else Color(0xFF18181B).copy(alpha = 0.85f)
        isDark -> Color.Black.copy(alpha = 0.52f)
        else -> strokeColor.copy(alpha = 0.80f)
      }

  val clipShape = identity.cardShape
  val interactionSource = if (onClick != null) remember { MutableInteractionSource() } else null
  val pressScale: Float
  val pressShift: Float
  if (interactionSource != null) {
    val isPressed by interactionSource.collectIsPressedAsState()
    val activePress = isPressed && !reducedMotion
    val animatedScale by
      animateFloatAsStateCompat(
        targetValue = if (activePress) identity.motionProfile.pressedScale else 1f,
        reducedMotion = reducedMotion,
        label = "theme_card_press_scale",
      )
    val animatedShift by
      animateFloatAsStateCompat(
        targetValue = if (activePress) 1f else 0f,
        reducedMotion = reducedMotion,
        label = "theme_card_press_shift",
      )
    pressScale = animatedScale
    pressShift = animatedShift
  } else {
    pressScale = 1f
    pressShift = 0f
  }

  val interactionModifier =
    if (onClick != null && interactionSource != null) {
      Modifier.clip(clipShape)
        .clickable(
          interactionSource = interactionSource,
          indication = ripple(),
          role = Role.Button,
          onClick = onClick,
        )
    } else {
      Modifier
    }

  Box(
    modifier =
      modifier
        .graphicsLayer {
          if (pressScale != 1f) {
            scaleX = pressScale
            scaleY = pressScale
          }
          if (resolvedShadowOffset > 0.dp && pressShift != 0f) {
            val shiftPx = resolvedShadowOffset.toPx() * 0.28f * pressShift
            translationX = shiftPx
            translationY = shiftPx
          }
        }
        .padding(end = resolvedShadowOffset, bottom = resolvedShadowOffset)
        .drawWithCache {
          val radiusPx = resolvedCornerRadius.toPx()
          val strokePx = resolvedStrokeWidth.toPx()

          when (identity.cardBorderMode) {
            ThemeCardBorderMode.HAND_INKED_SKETCH -> {
              val wobblePx = 1.7.dp.toPx()
              val baseShadowOffsetPx = resolvedShadowOffset.toPx()
              val idleShadowPath =
                buildSketchRectPath(
                  width = size.width,
                  height = size.height,
                  cornerRadiusPx = radiusPx,
                  wobblePx = wobblePx,
                  seed = seed,
                  offsetX = baseShadowOffsetPx,
                  offsetY = baseShadowOffsetPx,
                )
              val cardPath =
                buildSketchRectPath(
                  width = size.width,
                  height = size.height,
                  cornerRadiusPx = radiusPx,
                  wobblePx = wobblePx,
                  seed = seed,
                )
              val borderStroke =
                Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
              onDrawBehind {
                val activeShadowPath =
                  if (pressShift == 0f) {
                    idleShadowPath
                  } else {
                    val offsetPx = baseShadowOffsetPx * (1f - 0.35f * pressShift)
                    buildSketchRectPath(
                      width = size.width,
                      height = size.height,
                      cornerRadiusPx = radiusPx,
                      wobblePx = wobblePx,
                      seed = seed,
                      offsetX = offsetPx,
                      offsetY = offsetPx,
                    )
                  }
                drawPath(path = activeShadowPath, color = resolvedShadow)
                drawPath(path = cardPath, color = containerColor)
                drawPath(path = cardPath, color = resolvedOutlineColor, style = borderStroke)
              }
            }

            ThemeCardBorderMode.BAUHAUS_GRID -> {
              val cr = CornerRadius(radiusPx, radiusPx)
              val baseShadowPx = resolvedShadowOffset.toPx()
              val borderStroke = Stroke(width = strokePx)
              val barWidth = 18.dp.toPx().coerceAtMost(size.width * 0.22f)
              val barHeight = 3.dp.toPx()
              val barStartX = radiusPx + 4.dp.toPx()
              val barColor = identity.heroAccentColor
              onDrawBehind {
                if (baseShadowPx > 0.5f) {
                  val activeOffset = baseShadowPx * (1f - 0.5f * pressShift)
                  drawRoundRect(
                    color = resolvedShadow,
                    topLeft = Offset(activeOffset, activeOffset),
                    size = size,
                    cornerRadius = cr,
                  )
                }
                drawRoundRect(
                  color = containerColor,
                  topLeft = Offset.Zero,
                  size = size,
                  cornerRadius = cr,
                )
                drawRoundRect(
                  color = resolvedOutlineColor,
                  topLeft = Offset.Zero,
                  size = size,
                  cornerRadius = cr,
                  style = borderStroke,
                )
                drawRect(
                  color = barColor,
                  topLeft = Offset(barStartX, 0f),
                  size = Size(barWidth, barHeight),
                )
              }
            }

            ThemeCardBorderMode.CYANOTYPE_PLATE -> {
              val majCut = 8.dp.toPx()
              val minCut = 2.dp.toPx()
              val platePath =
                buildChamferedPath(
                  width = size.width,
                  height = size.height,
                  majorCutPx = majCut,
                  minorCutPx = minCut,
                )
              val borderStroke = Stroke(width = strokePx)
              val accentLen = 14.dp.toPx().coerceAtMost(size.width * 0.24f)
              val accentY = 1.dp.toPx()
              val accentStrokeWidth = 1.8.dp.toPx()
              val tickColor = identity.accentRimColor.copy(alpha = 0.90f)
              onDrawBehind {
                drawPath(path = platePath, color = containerColor)
                drawPath(path = platePath, color = resolvedOutlineColor, style = borderStroke)
                drawLine(
                  color = tickColor,
                  start = Offset(majCut + 2.dp.toPx(), accentY),
                  end = Offset(majCut + accentLen, accentY),
                  strokeWidth = accentStrokeWidth,
                )
              }
            }

            ThemeCardBorderMode.GOUACHE_FRAME -> {
              val cr = CornerRadius(radiusPx, radiusPx)
              val matInset = 4.dp.toPx()
              val innerCr = CornerRadius((radiusPx - matInset).coerceAtLeast(2f), (radiusPx - matInset).coerceAtLeast(2f))
              val borderStroke = Stroke(width = strokePx)
              val innerStroke = Stroke(width = 0.75.dp.toPx())
              val innerCol = resolvedOutlineColor.copy(alpha = 0.34f)
              val dropY = if (isDark) 3.dp.toPx() else 2.dp.toPx()
              val dropColor = if (isDark) Color.Black.copy(alpha = 0.26f) else Color.Black.copy(alpha = 0.05f)
              onDrawBehind {
                drawRoundRect(color = dropColor, topLeft = Offset(0f, dropY), size = size, cornerRadius = cr)
                drawRoundRect(color = containerColor, topLeft = Offset.Zero, size = size, cornerRadius = cr)
                drawRoundRect(color = resolvedOutlineColor, topLeft = Offset.Zero, size = size, cornerRadius = cr, style = borderStroke)
                if (size.width > matInset * 4f && size.height > matInset * 4f) {
                  drawRoundRect(
                    color = innerCol,
                    topLeft = Offset(matInset, matInset),
                    size = Size(size.width - matInset * 2f, size.height - matInset * 2f),
                    cornerRadius = innerCr,
                    style = innerStroke,
                  )
                }
              }
            }

            ThemeCardBorderMode.BOTANICAL_FOLIO -> {
              val cr = CornerRadius(radiusPx, radiusPx)
              val dropY = if (isDark) 2.5.dp.toPx() else 2.dp.toPx()
              val dropColor = if (isDark) Color.Black.copy(alpha = 0.20f) else Color(0xFF275A41).copy(alpha = 0.06f)
              val borderStroke = Stroke(width = strokePx)
              val leafAccent = identity.accentRimColor.copy(alpha = 0.35f)
              val rSmall = 10.dp.toPx()
              onDrawBehind {
                drawRoundRect(color = dropColor, topLeft = Offset(0f, dropY), size = size, cornerRadius = cr)
                drawRoundRect(color = containerColor, topLeft = Offset.Zero, size = size, cornerRadius = cr)
                drawRoundRect(color = resolvedOutlineColor, topLeft = Offset.Zero, size = size, cornerRadius = cr, style = borderStroke)
                drawCircle(
                  color = leafAccent,
                  radius = rSmall,
                  center = Offset(size.width - radiusPx * 0.45f, radiusPx * 0.45f),
                  style = Stroke(width = 1.dp.toPx()),
                )
              }
            }

            ThemeCardBorderMode.SUMI_WASH -> {
              val cr = CornerRadius(radiusPx, radiusPx)
              val dropY = if (isDark) 2.5.dp.toPx() else 1.8.dp.toPx()
              val dropColor = if (isDark) Color.Black.copy(alpha = 0.24f) else Color.Black.copy(alpha = 0.04f)
              val borderStroke = Stroke(width = strokePx)
              val markWidth = 24.dp.toPx().coerceAtMost(size.width * 0.25f)
              val markColor = identity.heroAccentColor.copy(alpha = 0.55f)
              onDrawBehind {
                drawRoundRect(color = dropColor, topLeft = Offset(0f, dropY), size = size, cornerRadius = cr)
                drawRoundRect(color = containerColor, topLeft = Offset.Zero, size = size, cornerRadius = cr)
                drawRoundRect(color = resolvedOutlineColor, topLeft = Offset.Zero, size = size, cornerRadius = cr, style = borderStroke)
                drawLine(
                  color = markColor,
                  start = Offset(radiusPx, 1.dp.toPx()),
                  end = Offset(radiusPx + markWidth, 1.dp.toPx()),
                  strokeWidth = 1.6.dp.toPx(),
                  cap = StrokeCap.Round,
                )
              }
            }
          }
        }
        .then(interactionModifier)
  ) {
    CompositionLocalProvider(LocalContentColor provides contentColor) {
      content()
    }
  }
}

@Composable
private fun animateFloatAsStateCompat(
  targetValue: Float,
  reducedMotion: Boolean,
  label: String,
): androidx.compose.runtime.State<Float> =
  androidx.compose.animation.core.animateFloatAsState(
    targetValue = targetValue,
    animationSpec = PocketMotionSpecs.quickSpring(reducedMotion),
    label = label,
  )

/**
 * Theme-adaptive badge / pill tag: hand-cut paper sticker in Terracotta Atelier, chamfered plate in
 * Cyanotype Studio, architectural tag in Bauhaus Print, and matte artistic pills across Sumi Ink,
 * Botanical Press, and Nocturne Gouache.
 */
@Composable
fun SketchStickerBadge(
  modifier: Modifier = Modifier,
  containerColor: Color = MaterialTheme.colorScheme.tertiaryContainer,
  strokeColor: Color = MaterialTheme.colorScheme.outline,
  tiltDegrees: Float = Float.NaN,
  seed: Int = 7,
  content: @Composable BoxScope.() -> Unit,
) {
  val identity = LocalPocketThemeIdentity.current
  val effectiveTilt =
    if (identity.cardBorderMode == ThemeCardBorderMode.HAND_INKED_SKETCH) {
      if (tiltDegrees.isNaN()) identity.badgeTiltDegrees else tiltDegrees
    } else {
      0f
    }

  Box(
    modifier =
      modifier
        .graphicsLayer { if (effectiveTilt != 0f) rotationZ = effectiveTilt }
        .drawWithCache {
          val radiusPx = identity.badgeRadius.toPx()
          when (identity.cardBorderMode) {
            ThemeCardBorderMode.HAND_INKED_SKETCH -> {
              val wobble = 1.25.dp.toPx()
              val path =
                buildSketchRectPath(
                  width = size.width,
                  height = size.height,
                  cornerRadiusPx = radiusPx,
                  wobblePx = wobble,
                  seed = seed,
                )
              val shadowPath =
                buildSketchRectPath(
                  width = size.width,
                  height = size.height,
                  cornerRadiusPx = radiusPx,
                  wobblePx = wobble,
                  seed = seed,
                  offsetX = 1.6.dp.toPx(),
                  offsetY = 1.6.dp.toPx(),
                )
              val shadowCol = strokeColor.copy(alpha = 0.45f)
              val borderStroke =
                Stroke(width = 1.3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
              onDrawBehind {
                drawPath(path = shadowPath, color = shadowCol)
                drawPath(path = path, color = containerColor)
                drawPath(path = path, color = strokeColor, style = borderStroke)
              }
            }

            ThemeCardBorderMode.CYANOTYPE_PLATE -> {
              val platePath =
                buildChamferedPath(
                  width = size.width,
                  height = size.height,
                  majorCutPx = 6.dp.toPx(),
                  minorCutPx = 2.dp.toPx(),
                )
              val borderCol = identity.accentRimColor.copy(alpha = 0.78f)
              val borderStroke = Stroke(width = 1.1.dp.toPx())
              onDrawBehind {
                drawPath(path = platePath, color = containerColor)
                drawPath(path = platePath, color = borderCol, style = borderStroke)
              }
            }

            ThemeCardBorderMode.BAUHAUS_GRID -> {
              val cr = CornerRadius(radiusPx, radiusPx)
              val borderStroke = Stroke(width = 1.25.dp.toPx())
              val borderCol = strokeColor.copy(alpha = 0.78f)
              onDrawBehind {
                drawRoundRect(
                  color = borderCol.copy(alpha = 0.35f),
                  topLeft = Offset(1.5.dp.toPx(), 1.5.dp.toPx()),
                  size = size,
                  cornerRadius = cr,
                )
                drawRoundRect(color = containerColor, cornerRadius = cr)
                drawRoundRect(color = borderCol, cornerRadius = cr, style = borderStroke)
              }
            }

            else -> {
              val cr = CornerRadius(radiusPx, radiusPx)
              val borderCol =
                strokeColor.copy(
                  alpha = if (identity.cardBorderMode == ThemeCardBorderMode.GOUACHE_FRAME) 0.65f else 0.44f
                )
              val borderStroke = Stroke(width = 1.dp.toPx())
              onDrawBehind {
                drawRoundRect(color = containerColor, cornerRadius = cr)
                drawRoundRect(color = borderCol, cornerRadius = cr, style = borderStroke)
              }
            }
          }
        },
    content = content,
  )
}

/**
 * Theme-adaptive section divider: Sumi brush taper, Bauhaus architectural rule, Botanical leaf vine,
 * hand-drawn ink wave, gallery double rule, or cyanotype drafting ticks.
 */
@Composable
fun SketchDivider(
  modifier: Modifier = Modifier,
  color: Color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
  strokeWidth: Dp = 1.2.dp,
  seed: Int = 3,
) {
  val identity = LocalPocketThemeIdentity.current
  Spacer(
    modifier =
      modifier
        .fillMaxWidth()
        .height(6.dp)
        .drawWithCache {
          val yMid = size.height * 0.5f
          when (identity.dividerMode) {
            ThemeDividerMode.INK_WAVE -> {
              val amp = 1.35.dp.toPx()
              val segments = 8
              val step = size.width / segments.toFloat()
              val path = Path().apply {
                moveTo(0f, yMid)
                for (i in 0 until segments) {
                  val x1 = i * step + step * 0.5f
                  val x2 = (i + 1) * step
                  val dir = if ((i + seed) % 2 == 0) 1f else -1f
                  val yControl = yMid + dir * amp * (0.65f + 0.35f * sin((i + seed) * 1.7f))
                  quadraticTo(x1, yControl, x2, yMid + dir * amp * 0.15f)
                }
              }
              val stroke =
                Stroke(
                  width = strokeWidth.toPx(),
                  cap = StrokeCap.Round,
                  join = StrokeJoin.Round,
                )
              onDrawBehind { drawPath(path = path, color = color, style = stroke) }
            }

            ThemeDividerMode.BOTANICAL_VINE -> {
              val amp = 1.15.dp.toPx()
              val path = Path().apply {
                moveTo(0f, yMid)
                quadraticTo(size.width * 0.25f, yMid - amp, size.width * 0.5f, yMid)
                quadraticTo(size.width * 0.75f, yMid + amp, size.width, yMid)
              }
              val lineColor = identity.accentRimColor.copy(alpha = 0.65f)
              val stroke = Stroke(width = strokeWidth.toPx(), cap = StrokeCap.Round)
              onDrawBehind { drawPath(path = path, color = lineColor, style = stroke) }
            }

            ThemeDividerMode.GALLERY_DOUBLE_RULE -> {
              val gap = 1.2.dp.toPx()
              val outerCol = identity.accentRimColor.copy(alpha = 0.52f)
              val innerCol = color.copy(alpha = 0.30f)
              val wOuter = 1.1.dp.toPx()
              val wInner = 0.7.dp.toPx()
              onDrawBehind {
                drawLine(outerCol, Offset(0f, yMid - gap), Offset(size.width, yMid - gap), strokeWidth = wOuter)
                drawLine(innerCol, Offset(size.width * 0.08f, yMid + gap), Offset(size.width * 0.92f, yMid + gap), strokeWidth = wInner)
              }
            }

            ThemeDividerMode.DRAFTING_TICKS -> {
              val notch = 16.dp.toPx()
              val rimColor = identity.accentRimColor.copy(alpha = 0.65f)
              val accentColor = identity.heroAccentColor.copy(alpha = 0.9f)
              val leftStart = Offset(0f, yMid)
              val leftEnd = Offset((size.width - notch * 1.5f).coerceAtLeast(0f), yMid)
              val rightStart = Offset((size.width - notch).coerceAtLeast(0f), yMid)
              val rightEnd = Offset(size.width, yMid)
              val w1 = 1.dp.toPx()
              val w2 = 1.8.dp.toPx()
              onDrawBehind {
                drawLine(color = rimColor, start = leftStart, end = leftEnd, strokeWidth = w1)
                drawLine(color = accentColor, start = rightStart, end = rightEnd, strokeWidth = w2)
              }
            }

            ThemeDividerMode.ARCHITECTURAL_RULE -> {
              val lineCol = color.copy(alpha = 0.50f)
              val accentCol = identity.heroAccentColor.copy(alpha = 0.85f)
              val barW = 24.dp.toPx().coerceAtMost(size.width * 0.25f)
              val w = 1.15.dp.toPx()
              onDrawBehind {
                drawLine(color = lineCol, start = Offset(0f, yMid), end = Offset(size.width, yMid), strokeWidth = w)
                drawLine(color = accentCol, start = Offset(0f, yMid), end = Offset(barW, yMid), strokeWidth = w * 1.8f)
              }
            }

            ThemeDividerMode.BRUSH_TAPER -> {
              val brush =
                Brush.horizontalGradient(
                  colors =
                    listOf(
                      Color.Transparent,
                      color.copy(alpha = 0.60f),
                      identity.heroAccentColor.copy(alpha = 0.45f),
                      Color.Transparent,
                    ),
                )
              val start = Offset(0f, yMid)
              val end = Offset(size.width, yMid)
              val w = 1.15.dp.toPx()
              onDrawBehind { drawLine(brush = brush, start = start, end = end, strokeWidth = w) }
            }
          }
        }
  )
}

/**
 * Draws a theme-aware progress bar: hand-drawn diagonal hatch for Warm Elegance, sleek glowing
 * gradient progress bar for modern editions.
 */
fun DrawScope.drawThemedProgress(
  progressFraction: Float,
  fillColor: Color,
  hatchColor: Color,
  trackColor: Color,
  outlineColor: Color,
  cornerRadiusPx: Float,
  useSketchStyle: Boolean,
) {
  if (useSketchStyle) {
    drawSketchHatchProgress(
      progressFraction = progressFraction,
      fillColor = fillColor,
      hatchColor = hatchColor,
      trackColor = trackColor,
      outlineColor = outlineColor,
      cornerRadiusPx = cornerRadiusPx,
    )
    return
  }

  val w = size.width.coerceAtLeast(1f)
  val h = size.height.coerceAtLeast(1f)
  val cr = CornerRadius(cornerRadiusPx, cornerRadiusPx)

  drawRoundRect(
    color = trackColor,
    topLeft = Offset.Zero,
    size = Size(w, h),
    cornerRadius = cr,
  )

  val fillWidth = (w * progressFraction.coerceIn(0f, 1f)).coerceAtLeast(cornerRadiusPx)
  if (progressFraction > 0.01f) {
    drawRoundRect(
      brush = Brush.horizontalGradient(colors = listOf(fillColor, lerp(fillColor, hatchColor, 0.35f))),
      topLeft = Offset.Zero,
      size = Size(fillWidth, h),
      cornerRadius = cr,
    )
  }

  drawRoundRect(
    color = outlineColor.copy(alpha = 0.55f),
    topLeft = Offset.Zero,
    size = Size(w, h),
    cornerRadius = cr,
    style = Stroke(width = 1.dp.toPx()),
  )
}

/**
 * Draws hand-inked diagonal marker hatch lines inside a clipping/progress rect.
 */
fun DrawScope.drawSketchHatchProgress(
  progressFraction: Float,
  fillColor: Color,
  hatchColor: Color,
  trackColor: Color,
  outlineColor: Color,
  cornerRadiusPx: Float,
) {
  val strokePx = 2.dp.toPx()
  val shadowOffset = 2.5.dp.toPx()
  val w = (size.width - shadowOffset).coerceAtLeast(1f)
  val h = (size.height - shadowOffset).coerceAtLeast(1f)

  drawRoundRect(
    color = outlineColor.copy(alpha = 0.75f),
    topLeft = Offset(shadowOffset, shadowOffset),
    size = Size(w, h),
    cornerRadius = CornerRadius(cornerRadiusPx, cornerRadiusPx),
  )

  drawRoundRect(
    color = trackColor,
    topLeft = Offset.Zero,
    size = Size(w, h),
    cornerRadius = CornerRadius(cornerRadiusPx, cornerRadiusPx),
  )

  val fillWidth = (w * progressFraction.coerceIn(0f, 1f)).coerceAtLeast(cornerRadiusPx)
  if (progressFraction > 0.01f) {
    drawRoundRect(
      color = fillColor,
      topLeft = Offset.Zero,
      size = Size(fillWidth, h),
      cornerRadius = CornerRadius(cornerRadiusPx, cornerRadiusPx),
    )

    val stripeStep = 10.dp.toPx()
    var sx = 4.dp.toPx()
    while (sx < fillWidth - 4.dp.toPx()) {
      val xTop = (sx + 4.dp.toPx()).coerceAtMost(fillWidth - 2.dp.toPx())
      drawLine(
        color = hatchColor.copy(alpha = 0.28f),
        start = Offset(sx, h - 2.dp.toPx()),
        end = Offset(xTop, 2.dp.toPx()),
        strokeWidth = 1.6.dp.toPx(),
        cap = StrokeCap.Round,
      )
      sx += stripeStep
    }
  }

  drawRoundRect(
    color = outlineColor,
    topLeft = Offset.Zero,
    size = Size(w, h),
    cornerRadius = CornerRadius(cornerRadiusPx, cornerRadiusPx),
    style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
  )
}

@Composable
fun SketchSurfaceContainer(
  modifier: Modifier = Modifier,
  containerColor: Color = MaterialTheme.colorScheme.surface,
  content: @Composable () -> Unit,
) {
  Surface(
    modifier = modifier,
    shape = MaterialTheme.shapes.medium,
    color = containerColor,
    content = content,
  )
}
