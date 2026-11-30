package com.example.ui.screens.bookmaker

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.bookmaker.BookBlock
import com.example.bookmaker.BookBlockType
import com.example.bookmaker.BookChapter
import com.example.bookmaker.BookCoverTemplate
import com.example.bookmaker.BookOcrAndAiEngine
import com.example.bookmaker.BookProject
import com.example.bookmaker.BookTextAlignment
import com.example.bookmaker.BookThemeSpec
import com.example.bookmaker.CoverImagePlacement
import com.example.bookmaker.ImportedFontEntry
import com.example.ui.theme.PocketBounceIconButton
import com.example.ui.theme.PocketMotionSpecs
import com.example.ui.theme.rememberPrefersReducedMotion
import java.io.File

fun parseComposeColor(hex: String, fallback: Color): Color =
  runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(fallback)

fun ensureReadableComposeInk(fg: Color, bg: Color): Color {
  val l1 = fg.luminance()
  val l2 = bg.luminance()
  val contrast = (maxOf(l1, l2) + 0.05f) / (minOf(l1, l2) + 0.05f)
  if (contrast >= 4.0f) return fg
  return if (l2 > 0.45f) Color(0xFF18181B) else Color(0xFFFAFAFA)
}

fun fontFamilyForId(fontId: String, importedFonts: List<ImportedFontEntry>): FontFamily {
  return when (fontId) {
    "builtin_sans" -> FontFamily.SansSerif
    "builtin_mono" -> FontFamily.Monospace
    "builtin_serif", "builtin_hand" -> FontFamily.Serif
    else -> {
      val custom = importedFonts.firstOrNull { it.id == fontId }?.filePath?.let(::File)
      if (custom != null && custom.exists()) {
        runCatching { FontFamily(android.graphics.Typeface.createFromFile(custom)) }
          .getOrDefault(FontFamily.Serif)
      } else {
        FontFamily.Serif
      }
    }
  }
}

/**
 * Lightweight animated book icon illustration for the Home Screen & Book Maker Hub.
 */
@Composable
fun BookMakerHeroArtBadge(
  modifier: Modifier = Modifier,
  animate: Boolean = true,
) {
  val reduced = rememberPrefersReducedMotion()
  val tiltAnim = remember { Animatable(if (!animate || reduced) 0f else -8f) }
  androidx.compose.runtime.LaunchedEffect(animate, reduced) {
    if (animate && !reduced) {
      tiltAnim.animateTo(
        targetValue = 0f,
        animationSpec = PocketMotionSpecs.snappyBounceSpring(reducedMotion = false),
      )
    } else {
      tiltAnim.snapTo(0f)
    }
  }
  val tilt = tiltAnim.value

  Box(
    modifier = modifier.size(58.dp),
    contentAlignment = Alignment.Center,
  ) {
    // Back cover layer
    Surface(
      shape = RoundedCornerShape(10.dp),
      color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.22f),
      border = BorderStroke(1.3.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
      modifier =
        Modifier.size(46.dp)
          .graphicsLayer {
            rotationZ = -6f + tilt * 0.5f
            translationX = -4f
          },
    ) {}

    // Front cover with spine & icon
    Surface(
      shape = RoundedCornerShape(12.dp),
      color = MaterialTheme.colorScheme.primaryContainer,
      border = BorderStroke(1.6.dp, MaterialTheme.colorScheme.outline),
      modifier =
        Modifier.size(48.dp)
          .graphicsLayer {
            rotationZ = tilt
          },
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(
          imageVector = Icons.Rounded.AutoStories,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onPrimaryContainer,
          modifier = Modifier.size(26.dp),
        )
      }
    }
  }
}

sealed interface FlipPreviewPage {
  data object Cover : FlipPreviewPage
  data object TableOfContents : FlipPreviewPage
  data class ChapterPreview(val chapterIndex: Int, val chapter: BookChapter) : FlipPreviewPage
}

/**
 * Interactive 3D-inspired flip-book preview widget displaying Cover, TOC, and Chapter pages
 * with smooth horizontal turn transitions and GPU rotationY depth motion.
 */
@Composable
fun BookFlipPreviewStage(
  project: BookProject,
  theme: BookThemeSpec,
  importedFonts: List<ImportedFontEntry>,
  modifier: Modifier = Modifier,
) {
  val reducedMotion = rememberPrefersReducedMotion()
  val pages =
    remember(project.chapters, project.layoutConfig.includeTableOfContents) {
      buildList {
        add(FlipPreviewPage.Cover)
        if (project.layoutConfig.includeTableOfContents) {
          add(FlipPreviewPage.TableOfContents)
        }
        project.chapters.forEachIndexed { idx, ch ->
          add(FlipPreviewPage.ChapterPreview(idx, ch))
        }
      }
    }

  var pageIndex by remember(pages.size) { mutableIntStateOf(0) }
  var turnDirection by remember { mutableIntStateOf(1) }
  val safeIndex = pageIndex.coerceIn(0, (pages.size - 1).coerceAtLeast(0))
  val current = pages.getOrNull(safeIndex) ?: FlipPreviewPage.Cover

  val headingFamily = remember(project.layoutConfig.headingFontId, importedFonts) {
    fontFamilyForId(project.layoutConfig.headingFontId, importedFonts)
  }
  val bodyFamily = remember(project.layoutConfig.bodyFontId, importedFonts) {
    fontFamilyForId(project.layoutConfig.bodyFontId, importedFonts)
  }

  val density = LocalDensity.current.density
  val flipAngle by animateFloatAsState(
    targetValue = 0f,
    animationSpec = tween(PocketMotionSpecs.duration(260, reducedMotion)),
    label = "book_flip_subtle",
  )

  Column(
    modifier = modifier.fillMaxWidth(),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Box(
      modifier =
        Modifier.widthIn(max = 260.dp)
          .fillMaxWidth()
          .aspectRatio(
            if (project.layoutConfig.orientation.name == "LANDSCAPE") 1.25f else 0.75f,
            matchHeightConstraintsFirst = false,
          )
          .graphicsLayer {
            cameraDistance = 14f * density
            rotationY = flipAngle
          },
      contentAlignment = Alignment.Center,
    ) {
      AnimatedContent(
        targetState = safeIndex,
        modifier = Modifier.fillMaxSize(),
        transitionSpec = {
          if (reducedMotion) {
            fadeIn(tween(1)) togetherWith fadeOut(tween(1))
          } else {
            val dir = turnDirection
            ContentTransform(
              targetContentEnter =
                fadeIn(tween(240, easing = FastOutSlowInEasing)) +
                  slideInHorizontally(tween(260, easing = FastOutSlowInEasing)) { w ->
                    (w * 0.28f * dir).toInt()
                  },
              initialContentExit =
                fadeOut(tween(160)) +
                  slideOutHorizontally(tween(200)) { w -> (-w * 0.22f * dir).toInt() },
            )
          }
        },
        label = "flip_book_page_transition",
      ) { idx ->
        val page = pages.getOrElse(idx) { FlipPreviewPage.Cover }
        Surface(
          shape = RoundedCornerShape(topEnd = 14.dp, bottomEnd = 14.dp, topStart = 4.dp, bottomStart = 4.dp),
          shadowElevation = 6.dp,
          border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
          modifier = Modifier.fillMaxSize().testTag("book_flip_preview_page_$idx"),
        ) {
          Box(modifier = Modifier.fillMaxSize()) {
            when (page) {
              is FlipPreviewPage.Cover ->
                CoverPreviewCanvas(
                  project = project,
                  headingFamily = headingFamily,
                  bodyFamily = bodyFamily,
                )
              is FlipPreviewPage.TableOfContents ->
                TocPreviewCanvas(
                  project = project,
                  theme = theme,
                  headingFamily = headingFamily,
                  bodyFamily = bodyFamily,
                )
              is FlipPreviewPage.ChapterPreview ->
                InteriorChapterPreviewCanvas(
                  project = project,
                  theme = theme,
                  chapter = page.chapter,
                  chapterNumber = page.chapterIndex + 1,
                  pageNumber = idx + 1,
                  totalPages = pages.size,
                  headingFamily = headingFamily,
                  bodyFamily = bodyFamily,
                )
            }

            // Left book-spine depth gradient
            Box(
              modifier =
                Modifier.fillMaxHeight()
                  .width(12.dp)
                  .align(Alignment.CenterStart)
                  .background(
                    Brush.horizontalGradient(
                      colors = listOf(Color.Black.copy(alpha = 0.22f), Color.Transparent)
                    )
                  )
            )
          }
        }
      }
    }

    // Turn page controls
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      PocketBounceIconButton(
        onClick = {
          if (safeIndex > 0) {
            turnDirection = -1
            pageIndex = safeIndex - 1
          }
        },
        enabled = safeIndex > 0,
        modifier = Modifier.size(48.dp).testTag("flip_prev_page"),
      ) {
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous page")
      }

      val label =
        when (current) {
          is FlipPreviewPage.Cover -> "Cover Page"
          is FlipPreviewPage.TableOfContents -> "Table of Contents"
          is FlipPreviewPage.ChapterPreview ->
            "Ch ${current.chapterIndex + 1}: ${current.chapter.title.take(22)}"
        }
      Text(
        text = "$label  •  ${safeIndex + 1} / ${pages.size}",
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )

      PocketBounceIconButton(
        onClick = {
          if (safeIndex < pages.lastIndex) {
            turnDirection = 1
            pageIndex = safeIndex + 1
          }
        },
        enabled = safeIndex < pages.lastIndex,
        modifier = Modifier.size(48.dp).testTag("flip_next_page"),
      ) {
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next page")
      }
    }
  }
}

@Composable
private fun CoverPreviewCanvas(
  project: BookProject,
  headingFamily: FontFamily,
  bodyFamily: FontFamily,
) {
  val cover = project.coverConfig
  val bg = parseComposeColor(cover.backgroundHex, Color(0xFF1F2937))
  val accent = parseComposeColor(cover.accentHex, Color(0xFFD97706))
  val titleCol = ensureReadableComposeInk(parseComposeColor(cover.titleColorHex, Color.White), bg)
  val subCol = ensureReadableComposeInk(parseComposeColor(cover.subtitleColorHex, Color(0xFFE5E7EB)), bg)
  val textAlign =
    when (cover.alignment) {
      BookTextAlignment.LEFT -> TextAlign.Start
      BookTextAlignment.RIGHT -> TextAlign.End
      BookTextAlignment.AUTO_RTL ->
        if (BookOcrAndAiEngine.containsRtlCharacters(project.title)) TextAlign.End else TextAlign.Center
      else -> TextAlign.Center
    }

  Box(
    modifier = Modifier.fillMaxSize().background(bg),
  ) {
    if (!cover.coverBackgroundImagePath.isNullOrBlank()) {
      AsyncImage(
        model = File(cover.coverBackgroundImagePath),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
      Box(modifier = Modifier.fillMaxSize().background(bg.copy(alpha = 0.62f)))
    }

    if (cover.coverImagePath != null && cover.imagePlacement == CoverImagePlacement.FULL_BLEED) {
      AsyncImage(
        model = File(cover.coverImagePath),
        contentDescription = "Cover image",
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
      Box(modifier = Modifier.fillMaxSize().background(bg.copy(alpha = 0.56f)))
    }

    if (cover.template == BookCoverTemplate.MODERN) {
      Box(modifier = Modifier.fillMaxHeight().width(14.dp).background(accent))
    } else if (cover.template == BookCoverTemplate.ACADEMIC) {
      Box(modifier = Modifier.fillMaxWidth().height(26.dp).background(accent).align(Alignment.TopCenter))
    }

    val frameModifier =
      if (cover.showDecorativeBorder) {
        Modifier.fillMaxSize().padding(14.dp).border(1.5.dp, accent.copy(alpha = 0.85f))
      } else {
        Modifier.fillMaxSize().padding(14.dp)
      }

    Column(
      modifier = frameModifier.padding(16.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.SpaceBetween,
    ) {
      Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        if (cover.coverImagePath != null && cover.imagePlacement == CoverImagePlacement.TOP_BANNER) {
          AsyncImage(
            model = File(cover.coverImagePath),
            contentDescription = "Cover banner",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxWidth().height(92.dp).clip(RoundedCornerShape(8.dp)),
          )
          Spacer(Modifier.height(12.dp))
        } else {
          Spacer(Modifier.height((cover.topSpacingDp * 0.45f).coerceIn(8f, 34f).dp))
        }

        Text(
          text = project.title.ifBlank { "Untitled Book" },
          color = titleCol,
          fontFamily = headingFamily,
          fontWeight = FontWeight.Bold,
          fontSize = (cover.titleFontSizeSp * 0.78f).coerceIn(16f, 30f).sp,
          textAlign = textAlign,
          modifier = Modifier.fillMaxWidth(),
        )

        if (cover.showDecorativeEmblem) {
          Spacer(Modifier.height(8.dp))
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            Box(modifier = Modifier.width(34.dp).height(2.dp).background(accent))
            Box(modifier = Modifier.padding(horizontal = 6.dp).size(6.dp).clip(CircleShape).background(accent))
            Box(modifier = Modifier.width(34.dp).height(2.dp).background(accent))
          }
        }

        if (project.subtitle.isNotBlank()) {
          Spacer(Modifier.height(8.dp))
          Text(
            text = project.subtitle,
            color = subCol,
            fontFamily = bodyFamily,
            fontSize = (cover.subtitleFontSizeSp * 0.85f).coerceIn(11f, 18f).sp,
            textAlign = textAlign,
            modifier = Modifier.fillMaxWidth(),
          )
        }
      }

      if (cover.coverImagePath != null && cover.imagePlacement == CoverImagePlacement.CENTER_FRAME) {
        AsyncImage(
          model = File(cover.coverImagePath),
          contentDescription = "Cover emblem",
          contentScale = ContentScale.Crop,
          modifier = Modifier.size(110.dp).clip(RoundedCornerShape(10.dp)).border(1.dp, accent, RoundedCornerShape(10.dp)),
        )
      }

      if (project.author.isNotBlank()) {
        Text(
          text = "By ${project.author}",
          color = titleCol,
          fontFamily = bodyFamily,
          fontWeight = FontWeight.SemiBold,
          fontSize = 13.sp,
          textAlign = textAlign,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    }
  }
}

@Composable
private fun TocPreviewCanvas(
  project: BookProject,
  theme: BookThemeSpec,
  headingFamily: FontFamily,
  bodyFamily: FontFamily,
) {
  val bg = parseComposeColor(project.layoutConfig.interiorBackgroundHex, parseComposeColor(theme.backgroundHex, Color.White))
  val ink = ensureReadableComposeInk(parseComposeColor(theme.textHex, Color.Black), bg)
  val head = ensureReadableComposeInk(parseComposeColor(theme.headingHex, ink), bg)
  val accent = parseComposeColor(theme.accentHex, head)

  Column(
    modifier = Modifier.fillMaxSize().background(bg).padding(22.dp).verticalScroll(rememberScrollState()),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Text(
      text = "Table of Contents",
      color = head,
      fontFamily = headingFamily,
      fontWeight = FontWeight.Bold,
      fontSize = 18.sp,
    )
    HorizontalDivider(color = accent.copy(alpha = 0.6f), thickness = 1.5.dp)
    Spacer(Modifier.height(4.dp))
    project.chapters.forEachIndexed { idx, ch ->
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = ch.title.ifBlank { "Chapter ${idx + 1}" },
          color = ink,
          fontFamily = bodyFamily,
          fontSize = 12.5.sp,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        Text(
          text = "${idx + 3}",
          color = head,
          fontFamily = bodyFamily,
          fontWeight = FontWeight.SemiBold,
          fontSize = 12.5.sp,
        )
      }
    }
  }
}

@Composable
private fun InteriorChapterPreviewCanvas(
  project: BookProject,
  theme: BookThemeSpec,
  chapter: BookChapter,
  chapterNumber: Int,
  pageNumber: Int,
  totalPages: Int,
  headingFamily: FontFamily,
  bodyFamily: FontFamily,
) {
  val bg = parseComposeColor(project.layoutConfig.interiorBackgroundHex, parseComposeColor(theme.backgroundHex, Color.White))
  val ink = ensureReadableComposeInk(parseComposeColor(theme.textHex, Color.Black), bg)
  val head = ensureReadableComposeInk(parseComposeColor(theme.headingHex, ink), bg)
  val accent = parseComposeColor(theme.accentHex, head)

  Box(modifier = Modifier.fillMaxSize().background(bg)) {
    if (!project.layoutConfig.interiorBackgroundImagePath.isNullOrBlank()) {
      AsyncImage(
        model = File(project.layoutConfig.interiorBackgroundImagePath!!),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
      Box(modifier = Modifier.fillMaxSize().background(bg.copy(alpha = 0.84f)))
    }

    Column(
      modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 14.dp),
    ) {
      if (project.layoutConfig.showHeaders) {
        Text(
          text = project.layoutConfig.headerText.ifBlank { project.title },
          color = ink.copy(alpha = 0.6f),
          fontFamily = bodyFamily,
          fontSize = 10.sp,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(6.dp))
      }

      Column(
        modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = chapter.title.ifBlank { "Chapter $chapterNumber" },
          color = head,
          fontFamily = headingFamily,
          fontWeight = FontWeight.Bold,
          fontSize = 17.sp,
        )
        HorizontalDivider(color = accent.copy(alpha = 0.55f), thickness = 1.2.dp)

        chapter.blocks.forEach { block ->
          PreviewBlockRenderer(
            block = block,
            ink = ink,
            head = head,
            accent = accent,
            headingFamily = headingFamily,
            bodyFamily = bodyFamily,
          )
        }
      }

      if (project.layoutConfig.showFooters || project.layoutConfig.showPageNumbers) {
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
          Text(
            text = if (project.layoutConfig.showFooters) project.layoutConfig.footerText else "",
            color = ink.copy(alpha = 0.58f),
            fontFamily = bodyFamily,
            fontSize = 10.sp,
          )
          if (project.layoutConfig.showPageNumbers) {
            Text(
              text = "$pageNumber / $totalPages",
              color = ink.copy(alpha = 0.68f),
              fontFamily = bodyFamily,
              fontSize = 10.sp,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun PreviewBlockRenderer(
  block: BookBlock,
  ink: Color,
  head: Color,
  accent: Color,
  headingFamily: FontFamily,
  bodyFamily: FontFamily,
) {
  when (block.type) {
    BookBlockType.PAGE_BREAK -> {
      HorizontalDivider(color = accent.copy(alpha = 0.4f), thickness = 1.dp)
      Text("— Page Break —", color = accent, fontSize = 9.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
    BookBlockType.IMAGE -> {
      if (!block.imagePath.isNullOrBlank()) {
        AsyncImage(
          model = File(block.imagePath),
          contentDescription = block.caption.ifBlank { "Book image" },
          contentScale = ContentScale.Fit,
          modifier = Modifier.fillMaxWidth().height(110.dp).clip(RoundedCornerShape(8.dp)),
        )
      }
      if (block.caption.isNotBlank()) {
        Text(
          text = block.caption,
          color = ink.copy(alpha = 0.72f),
          fontFamily = bodyFamily,
          fontStyle = FontStyle.Italic,
          fontSize = 10.sp,
          textAlign = TextAlign.Center,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    }
    else -> {
      val displayText =
        when (block.type) {
          BookBlockType.BULLET_LIST -> block.text.lines().filter { it.isNotBlank() }.joinToString("\n") { "• $it" }
          BookBlockType.NUMBERED_LIST ->
            block.text.lines().filter { it.isNotBlank() }.mapIndexed { i, s -> "${i + 1}. $s" }.joinToString("\n")
          else -> block.text
        }
      val isHeading = block.type in setOf(BookBlockType.HEADING_1, BookBlockType.HEADING_2, BookBlockType.HEADING_3)
      val color = if (isHeading) head else ink
      val align =
        when (block.alignment) {
          BookTextAlignment.CENTER -> TextAlign.Center
          BookTextAlignment.RIGHT -> TextAlign.End
          BookTextAlignment.AUTO_RTL ->
            if (BookOcrAndAiEngine.containsRtlCharacters(displayText)) TextAlign.End else TextAlign.Start
          else -> TextAlign.Start
        }

      Row(modifier = Modifier.fillMaxWidth()) {
        if (block.type == BookBlockType.QUOTATION) {
          Box(modifier = Modifier.width(3.dp).height(24.dp).background(accent))
          Spacer(Modifier.width(8.dp))
        }
        Text(
          text = displayText,
          color = color,
          fontFamily = if (isHeading) headingFamily else bodyFamily,
          fontWeight = if (isHeading || block.isBold) FontWeight.Bold else FontWeight.Normal,
          fontStyle = if (block.isItalic || block.type == BookBlockType.QUOTATION) FontStyle.Italic else FontStyle.Normal,
          textDecoration = if (block.isUnderline) TextDecoration.Underline else TextDecoration.None,
          fontSize = (block.fontSizeSp * 0.9f).coerceIn(10f, 20f).sp,
          textAlign = align,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    }
  }
}
