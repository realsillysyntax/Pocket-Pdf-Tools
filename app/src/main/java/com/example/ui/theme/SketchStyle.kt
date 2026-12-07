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
      // Alabaster Studio: ultra-clean atmospheric wash + whisper-soft top-right ambient cobalt bloom
      val glowCenter = Offset(size.width * 0.88f, size.height * 0.08f)
      val glowRadius = (size.maxDimension * 0.56f).coerceAtLeast(1f)
      drawCircle(
        brush =
          Brush.radialGradient(
            colors =
              listOf(
                identity.glowColor.copy(alpha = if (identity.isDark) 0.11f else 0.06f),
                Color.Transparent,
              ),
            center = glowCenter,
            radius = glowRadius,
          ),
        radius = glowRadius,
        center = glowCenter,
      )
      val dotColor = identity.textureTint.copy(alpha = identity.textureAlpha * 0.65f)
      val step = 34.dp.toPx()
      var y = step
      while (y < size.height) {
        var x = step
        while (x < size.width) {
          drawCircle(color = dotColor, radius = 0.75.dp.toPx(), center = Offset(x, y))
          x += step
        }
        y += step
      }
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
      // Warm Ivory Minimal: soft linen horizontal grain + warm corner light wash
      val glowCenter = Offset(size.width * 0.14f, size.height * 0.08f)
      val glowRadius = (size.maxDimension * 0.58f).coerceAtLeast(1f)
      drawCircle(
        brush =
          Brush.radialGradient(
            colors =
              listOf(
                identity.glowColor.copy(alpha = if (identity.isDark) 0.09f else 0.045f),
                Color.Transparent,
              ),
            center = glowCenter,
            radius = glowRadius,
          ),
        radius = glowRadius,
        center = glowCenter,
      )
      val fiberColor = identity.textureTint.copy(alpha = identity.textureAlpha * 0.55f)
      val step = 32.dp.toPx()
      var y = step
      while (y < size.height) {
        drawLine(fiberColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 0.45.dp.toPx())
        y += step
      }
    }

    BackgroundTextureKind.CANVAS_WEAVE -> {
      // Obsidian Indigo: sleek radial indigo aura + subtle ambient depth
      val glowCenter = Offset(size.width * 0.84f, size.height * 0.10f)
      val glowRadius = (size.maxDimension * 0.62f).coerceAtLeast(1f)
      drawCircle(
        brush =
          Brush.radialGradient(
            colors =
              listOf(
                identity.glowColor.copy(alpha = if (identity.isDark) 0.14f else 0.07f),
                secondaryAccent.copy(alpha = if (identity.isDark) 0.04f else 0.02f),
                Color.Transparent,
              ),
            center = glowCenter,
            radius = glowRadius,
          ),
        radius = glowRadius,
        center = glowCenter,
      )
    }

    BackgroundTextureKind.CYANOTYPE_PAPER -> {
      // Midnight Sapphire: serene architectural wash + whisper-quiet corner radial glow
      val glowCenter = Offset(size.width * 0.90f, size.height * 0.09f)
      val glowRadius = (size.maxDimension * 0.60f).coerceAtLeast(1f)
      drawCircle(
        brush =
          Brush.radialGradient(
            colors =
              listOf(
                identity.glowColor.copy(alpha = if (identity.isDark) 0.14f else 0.06f),
                Color.Transparent,
              ),
            center = glowCenter,
            radius = glowRadius,
          ),
        radius = glowRadius,
        center = glowCenter,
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
  val resolvedShadowOffset = 0.dp

  val resolvedOutlineColor =
    when (identity.cardBorderMode) {
      ThemeCardBorderMode.HAND_INKED_SKETCH -> strokeColor.copy(alpha = if (isDark) 0.65f else 0.75f)
      ThemeCardBorderMode.BAUHAUS_GRID -> strokeColor.copy(alpha = if (isDark) 0.65f else 0.75f)
      ThemeCardBorderMode.GOUACHE_FRAME -> strokeColor.copy(alpha = if (isDark) 0.55f else 0.72f)
      ThemeCardBorderMode.CYANOTYPE_PLATE -> strokeColor.copy(alpha = if (isDark) 0.60f else 0.72f)
      ThemeCardBorderMode.BOTANICAL_FOLIO -> strokeColor.copy(alpha = 0.56f)
      ThemeCardBorderMode.SUMI_WASH -> strokeColor.copy(alpha = if (isDark) 0.58f else 0.42f)
    }

  val clipShape = identity.cardShape
  val interactionSource = if (onClick != null) remember { MutableInteractionSource() } else null
  val pressScale: Float
  if (interactionSource != null) {
    val isPressed by interactionSource.collectIsPressedAsState()
    val activePress = isPressed && !reducedMotion
    val animatedScale by
      animateFloatAsStateCompat(
        targetValue = if (activePress) identity.motionProfile.pressedScale else 1f,
        reducedMotion = reducedMotion,
        label = "theme_card_press_scale",
      )
    pressScale = animatedScale
  } else {
    pressScale = 1f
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
        }
        .drawWithCache {
          val radiusPx = resolvedCornerRadius.toPx()
          val strokePx = resolvedStrokeWidth.toPx()

          when (identity.cardBorderMode) {
            ThemeCardBorderMode.HAND_INKED_SKETCH -> {
              // Warm Ivory Minimal: clean rounded card + subtle ambient lift
              val cr = CornerRadius(radiusPx, radiusPx)
              val dropY = if (isDark) 2.5.dp.toPx() else 1.8.dp.toPx()
              val dropColor = if (isDark) Color.Black.copy(alpha = 0.22f) else Color(0xFF1C1917).copy(alpha = 0.045f)
              val borderStroke = Stroke(width = strokePx)
              onDrawBehind {
                drawRoundRect(color = dropColor, topLeft = Offset(0f, dropY), size = size, cornerRadius = cr)
                drawRoundRect(color = containerColor, topLeft = Offset.Zero, size = size, cornerRadius = cr)
                drawRoundRect(color = resolvedOutlineColor, topLeft = Offset.Zero, size = size, cornerRadius = cr, style = borderStroke)
              }
            }

            ThemeCardBorderMode.BAUHAUS_GRID -> {
              // Alabaster Studio: crisp gallery card + whisper hairline border
              val cr = CornerRadius(radiusPx, radiusPx)
              val dropY = if (isDark) 2.dp.toPx() else 1.5.dp.toPx()
              val dropColor = if (isDark) Color.Black.copy(alpha = 0.24f) else Color(0xFF0F172A).copy(alpha = 0.04f)
              val borderStroke = Stroke(width = strokePx)
              onDrawBehind {
                drawRoundRect(color = dropColor, topLeft = Offset(0f, dropY), size = size, cornerRadius = cr)
                drawRoundRect(color = containerColor, topLeft = Offset.Zero, size = size, cornerRadius = cr)
                drawRoundRect(color = resolvedOutlineColor, topLeft = Offset.Zero, size = size, cornerRadius = cr, style = borderStroke)
              }
            }

            ThemeCardBorderMode.CYANOTYPE_PLATE -> {
              // Midnight Sapphire: crisp modern rounded architectural card
              val cr = CornerRadius(radiusPx, radiusPx)
              val dropY = if (isDark) 2.5.dp.toPx() else 1.8.dp.toPx()
              val dropColor = if (isDark) Color.Black.copy(alpha = 0.28f) else Color(0xFF0F4C81).copy(alpha = 0.05f)
              val borderStroke = Stroke(width = strokePx)
              onDrawBehind {
                drawRoundRect(color = dropColor, topLeft = Offset(0f, dropY), size = size, cornerRadius = cr)
                drawRoundRect(color = containerColor, topLeft = Offset.Zero, size = size, cornerRadius = cr)
                drawRoundRect(color = resolvedOutlineColor, topLeft = Offset.Zero, size = size, cornerRadius = cr, style = borderStroke)
              }
            }

            ThemeCardBorderMode.GOUACHE_FRAME -> {
              // Obsidian Indigo: sleek glass-bordered rounded card with subtle top rim sheen
              val cr = CornerRadius(radiusPx, radiusPx)
              val dropY = if (isDark) 3.dp.toPx() else 2.dp.toPx()
              val dropColor = if (isDark) Color.Black.copy(alpha = 0.30f) else Color(0xFF0F172A).copy(alpha = 0.045f)
              val borderStroke = Stroke(width = strokePx)
              val sheenCol =
                if (isDark) Color.White.copy(alpha = 0.08f)
                else Color.White.copy(alpha = 0.65f)
              onDrawBehind {
                drawRoundRect(color = dropColor, topLeft = Offset(0f, dropY), size = size, cornerRadius = cr)
                drawRoundRect(color = containerColor, topLeft = Offset.Zero, size = size, cornerRadius = cr)
                drawRoundRect(color = resolvedOutlineColor, topLeft = Offset.Zero, size = size, cornerRadius = cr, style = borderStroke)
                drawLine(
                  color = sheenCol,
                  start = Offset(radiusPx, 0.75.dp.toPx()),
                  end = Offset((size.width - radiusPx).coerceAtLeast(radiusPx), 0.75.dp.toPx()),
                  strokeWidth = 0.75.dp.toPx(),
                )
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

  Box(
    modifier =
      modifier
        .drawWithCache {
          val radiusPx = identity.badgeRadius.toPx()
          val cr = CornerRadius(radiusPx, radiusPx)
          val borderCol = strokeColor.copy(alpha = 0.44f)
          val borderStroke = Stroke(width = 1.dp.toPx())
          onDrawBehind {
            drawRoundRect(color = containerColor, cornerRadius = cr)
            drawRoundRect(color = borderCol, cornerRadius = cr, style = borderStroke)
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
              val brush =
                Brush.horizontalGradient(
                  colors =
                    listOf(
                      Color.Transparent,
                      color.copy(alpha = 0.50f),
                      identity.heroAccentColor.copy(alpha = 0.40f),
                      Color.Transparent,
                    ),
                )
              val w = 1.dp.toPx()
              onDrawBehind {
                drawLine(brush = brush, start = Offset(0f, yMid), end = Offset(size.width, yMid), strokeWidth = w)
              }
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
              val brush =
                Brush.horizontalGradient(
                  colors =
                    listOf(
                      Color.Transparent,
                      color.copy(alpha = 0.45f),
                      identity.glowColor.copy(alpha = 0.38f),
                      Color.Transparent,
                    ),
                )
              val w = 1.dp.toPx()
              onDrawBehind {
                drawLine(brush = brush, start = Offset(0f, yMid), end = Offset(size.width, yMid), strokeWidth = w)
              }
            }

            ThemeDividerMode.DRAFTING_TICKS -> {
              val brush =
                Brush.horizontalGradient(
                  colors =
                    listOf(
                      Color.Transparent,
                      identity.glowColor.copy(alpha = 0.35f),
                      color.copy(alpha = 0.45f),
                      Color.Transparent,
                    ),
                )
              val w = 1.dp.toPx()
              onDrawBehind {
                drawLine(brush = brush, start = Offset(0f, yMid), end = Offset(size.width, yMid), strokeWidth = w)
              }
            }

            ThemeDividerMode.ARCHITECTURAL_RULE -> {
              val lineCol = color.copy(alpha = 0.45f)
              val w = 0.9.dp.toPx()
              onDrawBehind {
                drawLine(color = lineCol, start = Offset(0f, yMid), end = Offset(size.width, yMid), strokeWidth = w)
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
