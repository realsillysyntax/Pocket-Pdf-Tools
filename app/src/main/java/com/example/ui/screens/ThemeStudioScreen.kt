package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AppFontStyle
import com.example.ui.theme.AppLanguage
import com.example.ui.theme.CustomAppThemeSpec
import com.example.ui.theme.CustomAppThemeValidator
import com.example.ui.theme.CustomThemeValidationResult
import com.example.ui.theme.LocalAppFontStyle
import com.example.ui.theme.LocalAppLanguage
import com.example.ui.theme.LocalPocketThemeIdentity
import com.example.ui.theme.PocketActionButton
import com.example.ui.theme.PocketBounceIconButton
import com.example.ui.theme.PocketMotionSpecs
import com.example.ui.theme.PocketOutlinedActionButton
import com.example.ui.theme.PocketPdfTheme
import com.example.ui.theme.PocketTonalActionButton
import com.example.ui.theme.SketchCard
import com.example.ui.theme.SketchColorTheme
import com.example.ui.theme.SketchDivider
import com.example.ui.theme.SketchStickerBadge
import com.example.ui.theme.SubtleEntranceBox
import com.example.ui.theme.ThemeApplyEffectOverlay
import com.example.ui.theme.ThemeBackgroundConfig
import com.example.ui.theme.ThemeBackgroundMode
import com.example.ui.theme.ThemeCardBorderMode
import com.example.ui.theme.parseHexColorOrNull
import com.example.ui.theme.pocketPressScale
import com.example.ui.theme.pocketThemedBackground
import com.example.ui.theme.rememberPrefersReducedMotion

private sealed interface ThemePreviewSelection {
  data class BuiltIn(val theme: SketchColorTheme) : ThemePreviewSelection

  data class Custom(val spec: CustomAppThemeSpec) : ThemePreviewSelection
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ThemeStudioScreen(
  activeTheme: SketchColorTheme,
  activeCustomTheme: CustomAppThemeSpec?,
  savedCustomThemes: List<CustomAppThemeSpec>,
  isDarkTheme: Boolean,
  backgroundConfig: ThemeBackgroundConfig,
  importCandidate: CustomAppThemeSpec?,
  importError: String?,
  onBack: () -> Unit,
  onApplyBuiltInTheme: (SketchColorTheme, Boolean, ThemeBackgroundConfig) -> Unit,
  onApplyCustomTheme: (CustomAppThemeSpec, Boolean, ThemeBackgroundConfig) -> Unit,
  onImportCustomThemeUri: (Uri) -> Unit,
  onPreviewSampleCustomTheme: () -> Unit,
  onConfirmImportCandidate: (saveAndApply: Boolean) -> Unit,
  onDismissImportCandidate: () -> Unit,
  onDeleteCustomTheme: (String) -> Unit,
  onSetWallpaperFromUri: (Uri) -> Unit,
  onClearWallpaperImage: () -> Unit,
) {
  val currentFont: AppFontStyle = LocalAppFontStyle.current
  val currentLanguage: AppLanguage = LocalAppLanguage.current
  val identity = LocalPocketThemeIdentity.current
  val clipboard = LocalClipboardManager.current
  val reducedMotion = rememberPrefersReducedMotion()
  var hasEntered by remember { mutableStateOf(false) }
  LaunchedEffect(Unit) { hasEntered = true }

  var previewSelection by remember {
    mutableStateOf<ThemePreviewSelection>(
      if (activeCustomTheme != null) ThemePreviewSelection.Custom(activeCustomTheme)
      else ThemePreviewSelection.BuiltIn(activeTheme)
    )
  }
  var previewDarkMode by remember { mutableStateOf(isDarkTheme) }
  var previewBgConfig by remember { mutableStateOf(backgroundConfig) }
  var hexInput by remember(backgroundConfig.customColorHex) { mutableStateOf(backgroundConfig.customColorHex) }
  var showSchemaHelper by remember { mutableStateOf(false) }

  // Keep custom image path & explicit committed changes reflected cleanly in preview
  LaunchedEffect(backgroundConfig.customImagePath) {
    if (backgroundConfig.customImagePath != previewBgConfig.customImagePath) {
      previewBgConfig =
        previewBgConfig.copy(
          customImagePath = backgroundConfig.customImagePath,
          mode =
            if (backgroundConfig.mode == ThemeBackgroundMode.CUSTOM_IMAGE) {
              ThemeBackgroundMode.CUSTOM_IMAGE
            } else {
              previewBgConfig.mode
            },
        )
    }
  }

  LaunchedEffect(importCandidate) {
    if (importCandidate != null) {
      previewSelection = ThemePreviewSelection.Custom(importCandidate)
      previewDarkMode = importCandidate.isDark
    }
  }

  val jsonImportLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) {
        onImportCustomThemeUri(uri)
      }
    }

  val wallpaperPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) {
        onSetWallpaperFromUri(uri)
      }
    }

  val isPreviewDifferentFromActive =
    when (val sel = previewSelection) {
      is ThemePreviewSelection.BuiltIn ->
        activeCustomTheme != null || sel.theme != activeTheme
      is ThemePreviewSelection.Custom ->
        activeCustomTheme?.id != sel.spec.id
    } || previewDarkMode != isDarkTheme || previewBgConfig != backgroundConfig

  Scaffold(
    containerColor = Color.Transparent,
    topBar = {
      Column {
        TopAppBar(
          colors =
            TopAppBarDefaults.topAppBarColors(
              containerColor = Color.Transparent,
            ),
          navigationIcon = {
            PocketBounceIconButton(
              onClick = onBack,
              modifier = Modifier.size(48.dp).testTag("theme_studio_back_button"),
            ) {
              Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
          },
          title = {
            Column {
              Text(
                text = "Theme & Visual Studio",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = "Active: ${identity.displayName} • ${identity.atmosphereTag}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          },
        )
        SketchDivider(seed = 21)
      }
    },
  ) { innerPadding ->
    Box(
      modifier =
        Modifier.fillMaxSize()
          .pocketThemedBackground()
          .padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      LazyColumn(
        modifier =
          Modifier.fillMaxSize()
            .widthIn(max = 760.dp)
            .testTag("theme_studio_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        // 1. Live Interactive Preview Stage
        item(key = "preview_stage") {
          SubtleEntranceBox(visible = hasEntered, delayMillis = 0) {
            LiveThemePreviewStage(
              previewSelection = previewSelection,
              previewDarkMode = previewDarkMode,
              previewBgConfig = previewBgConfig,
              activeFont = currentFont,
              activeLanguage = currentLanguage,
              isPendingApply = isPreviewDifferentFromActive,
              onTogglePreviewPolarity = { previewDarkMode = !previewDarkMode },
              onApply = {
                when (val sel = previewSelection) {
                  is ThemePreviewSelection.BuiltIn ->
                    onApplyBuiltInTheme(sel.theme, previewDarkMode, previewBgConfig)
                  is ThemePreviewSelection.Custom ->
                    onApplyCustomTheme(sel.spec, previewDarkMode, previewBgConfig)
                }
              },
            )
          }
        }

        // 2. Import Candidate / Validation Banner
        if (importCandidate != null || importError != null) {
          item(key = "import_status_card") {
            ImportCandidateBanner(
              candidate = importCandidate,
              errorMessage = importError,
              onSaveAndApply = {
                onConfirmImportCandidate(true)
              },
              onSaveOnly = {
                onConfirmImportCandidate(false)
              },
              onDiscard = onDismissImportCandidate,
            )
          }
        }

        // 3. Built-in Visual Identities (6 Complete Editions)
        item(key = "built_in_header") {
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.Palette,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
              )
              Text(
                text = "App Visual Editions",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
              )
            }
            Text(
              text = "Tap any theme to inspect its complete surfaces, borders, buttons, and atmosphere live above before applying.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        item(key = "built_in_grid") {
          SubtleEntranceBox(visible = hasEntered, delayMillis = 55) {
          BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val twoColumn = maxWidth >= 520.dp
            val themes = SketchColorTheme.entries
            if (twoColumn) {
              Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                themes.chunked(2).forEach { pair ->
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                  ) {
                    pair.forEach { theme ->
                      val isActive = activeCustomTheme == null && activeTheme == theme
                      val isPreviewing =
                        (previewSelection as? ThemePreviewSelection.BuiltIn)?.theme == theme
                      Box(modifier = Modifier.weight(1f)) {
                        BuiltInThemeEditionCard(
                          theme = theme,
                          isActive = isActive,
                          isPreviewing = isPreviewing,
                          onSelectPreview = {
                            previewSelection = ThemePreviewSelection.BuiltIn(theme)
                            previewDarkMode = theme.defaultDarkMode
                          },
                          onQuickApply = {
                            previewSelection = ThemePreviewSelection.BuiltIn(theme)
                            previewDarkMode = theme.defaultDarkMode
                            onApplyBuiltInTheme(theme, theme.defaultDarkMode, previewBgConfig)
                          },
                        )
                      }
                    }
                    if (pair.size == 1) {
                      Spacer(Modifier.weight(1f))
                    }
                  }
                }
              }
            } else {
              Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                themes.forEach { theme ->
                  val isActive = activeCustomTheme == null && activeTheme == theme
                  val isPreviewing =
                    (previewSelection as? ThemePreviewSelection.BuiltIn)?.theme == theme
                  BuiltInThemeEditionCard(
                    theme = theme,
                    isActive = isActive,
                    isPreviewing = isPreviewing,
                    onSelectPreview = {
                      previewSelection = ThemePreviewSelection.BuiltIn(theme)
                      previewDarkMode = theme.defaultDarkMode
                    },
                    onQuickApply = {
                      previewSelection = ThemePreviewSelection.BuiltIn(theme)
                      previewDarkMode = theme.defaultDarkMode
                      onApplyBuiltInTheme(theme, theme.defaultDarkMode, previewBgConfig)
                    },
                  )
                }
              }
            }
          }
          }
        }

        item(key = "divider_bg") { SketchDivider(seed = 29) }

        // 4. Background Customization Studio
        item(key = "background_studio") {
          SubtleEntranceBox(visible = hasEntered, delayMillis = 95) {
          BackgroundStudioSection(
            previewBgConfig = previewBgConfig,
            hexInput = hexInput,
            hasStoredWallpaper = !backgroundConfig.customImagePath.isNullOrBlank(),
            onSelectMode = { mode ->
              if (mode == ThemeBackgroundMode.CUSTOM_IMAGE && backgroundConfig.customImagePath.isNullOrBlank()) {
                wallpaperPickerLauncher.launch(
                  PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
              } else {
                previewBgConfig = previewBgConfig.copy(mode = mode)
              }
            },
            onHexInputChange = { next ->
              hexInput = next
              if (parseHexColorOrNull(next) != null) {
                previewBgConfig =
                  previewBgConfig.copy(
                    mode = ThemeBackgroundMode.CUSTOM_COLOR,
                    customColorHex = next.trim().uppercase(),
                  )
              }
            },
            onPickPresetSwatch = { hex ->
              hexInput = hex
              previewBgConfig =
                previewBgConfig.copy(
                  mode = ThemeBackgroundMode.CUSTOM_COLOR,
                  customColorHex = hex,
                )
            },
            onChooseWallpaper = {
              wallpaperPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
              )
            },
            onClearWallpaper = {
              previewBgConfig =
                previewBgConfig.copy(
                  mode = ThemeBackgroundMode.THEME_DEFAULT,
                  customImagePath = null,
                )
              onClearWallpaperImage()
            },
          )
          }
        }

        item(key = "divider_custom") { SketchDivider(seed = 33) }

        // 5. Custom Theme Import & Saved Library
        item(key = "custom_theme_import_header") {
          SubtleEntranceBox(visible = hasEntered, delayMillis = 130) {
            CustomThemeImportCard(
              showSchemaHelper = showSchemaHelper,
              onToggleSchemaHelper = { showSchemaHelper = !showSchemaHelper },
              onPickJsonFile = {
                jsonImportLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
              },
              onTrySample = onPreviewSampleCustomTheme,
              onCopySample = {
                clipboard.setText(AnnotatedString(CustomAppThemeValidator.sampleThemeJson()))
              },
            )
          }
        }

        if (savedCustomThemes.isNotEmpty()) {
          item(key = "saved_custom_header") {
            Text(
              text = "Saved Custom Themes (${savedCustomThemes.size})",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
            )
          }

          items(items = savedCustomThemes, key = { it.id }) { spec ->
            val isActive = activeCustomTheme?.id == spec.id
            val isPreviewing = (previewSelection as? ThemePreviewSelection.Custom)?.spec?.id == spec.id
            Box(modifier = Modifier.animateItem()) {
              SavedCustomThemeCard(
                spec = spec,
                isActive = isActive,
                isPreviewing = isPreviewing,
                onPreview = {
                  previewSelection = ThemePreviewSelection.Custom(spec)
                  previewDarkMode = spec.isDark
                },
                onApply = {
                  previewSelection = ThemePreviewSelection.Custom(spec)
                  previewDarkMode = spec.isDark
                  onApplyCustomTheme(spec, spec.isDark, previewBgConfig)
                },
                onDelete = {
                  if ((previewSelection as? ThemePreviewSelection.Custom)?.spec?.id == spec.id) {
                    previewSelection = ThemePreviewSelection.BuiltIn(activeTheme)
                  }
                  onDeleteCustomTheme(spec.id)
                },
              )
            }
          }
        }

        item { Spacer(Modifier.height(24.dp)) }
      }
    }
  }
}

@Composable
private fun LiveThemePreviewStage(
  previewSelection: ThemePreviewSelection,
  previewDarkMode: Boolean,
  previewBgConfig: ThemeBackgroundConfig,
  activeFont: AppFontStyle,
  activeLanguage: AppLanguage,
  isPendingApply: Boolean,
  onTogglePreviewPolarity: () -> Unit,
  onApply: () -> Unit,
) {
  val previewBuiltIn =
    (previewSelection as? ThemePreviewSelection.BuiltIn)?.theme ?: SketchColorTheme.SUMI_INK
  val previewCustom = (previewSelection as? ThemePreviewSelection.Custom)?.spec
  val previewTitle = previewCustom?.name ?: previewBuiltIn.displayName

  Surface(
    modifier = Modifier.fillMaxWidth().testTag("theme_studio_preview_stage"),
    shape = RoundedCornerShape(20.dp),
    border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
    color = MaterialTheme.colorScheme.surface,
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      // Live mini themed stage rendered inside an isolated PocketPdfTheme!
      PocketPdfTheme(
        darkTheme = previewDarkMode,
        language = activeLanguage,
        colorTheme = previewBuiltIn,
        fontStyle = activeFont,
        customTheme = previewCustom,
        backgroundConfig = previewBgConfig,
      ) {
        val idPreview = LocalPocketThemeIdentity.current
        Box(
          modifier =
            Modifier.fillMaxWidth()
              .pocketThemedBackground()
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "LIVE PREVIEW • $previewTitle",
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.primary,
                )
                Text(
                  text = "${idPreview.atmosphereTag} • ${previewBgConfig.mode.displayName}",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f),
                )
              }

              Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
                modifier =
                  Modifier.clip(RoundedCornerShape(12.dp))
                    .clickable(role = Role.Button, onClick = onTogglePreviewPolarity)
                    .testTag("theme_preview_polarity_toggle"),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  Icon(
                    imageVector = if (previewDarkMode) Icons.Filled.DarkMode else Icons.Filled.LightMode,
                    contentDescription = "Toggle light or dark preview",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                  )
                  Text(
                    text = if (previewDarkMode) "Dark" else "Light",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }

            SketchCard(seed = 91, modifier = Modifier.fillMaxWidth()) {
              Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(36.dp),
                  ) {
                    Box(contentAlignment = Alignment.Center) {
                      Icon(
                        imageVector = Icons.Filled.Description,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp),
                      )
                    }
                  }
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = "Quarterly_Brief.pdf",
                      style = MaterialTheme.typography.titleSmall,
                      fontWeight = FontWeight.Bold,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      text = "12 pages • Offline ready",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  SketchStickerBadge(
                    containerColor = idPreview.badgeHighlightColor,
                    strokeColor = MaterialTheme.colorScheme.outline,
                  ) {
                    Text(
                      text = "PDF",
                      style = MaterialTheme.typography.labelSmall,
                      fontWeight = FontWeight.Bold,
                      color = idPreview.onBadgeHighlightColor,
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                  }
                }

                SketchDivider(seed = 4)

                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  PocketActionButton(
                    onClick = onApply,
                    text = "Primary",
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                  )
                  PocketOutlinedActionButton(
                    onClick = onTogglePreviewPolarity,
                    text = "Outline",
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                  )
                }
              }
            }
          }

          Box(modifier = Modifier.matchParentSize()) {
            ThemeApplyEffectOverlay(
              effectTriggerKey = "${idPreview.themeId}_${previewDarkMode}",
              skipInitialEmission = true,
            )
          }
        }
      }

      // Action bar outside preview scope
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text =
            if (isPendingApply) "Previewing changes — tap Apply to update entire app"
            else "Currently active across all Pocket PDF screens",
          style = MaterialTheme.typography.labelMedium,
          color =
            if (isPendingApply) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.weight(1f).padding(end = 10.dp),
        )
        PocketActionButton(
          onClick = onApply,
          text = if (isPendingApply) "Apply Theme" else "Active",
          idleIcon = Icons.Filled.Check,
          enabled = isPendingApply,
          modifier = Modifier.testTag("theme_studio_apply_button"),
        )
      }
    }
  }
}

@Composable
private fun BuiltInThemeEditionCard(
  theme: SketchColorTheme,
  isActive: Boolean,
  isPreviewing: Boolean,
  onSelectPreview: () -> Unit,
  onQuickApply: () -> Unit,
) {
  val cardIdentity = remember(theme) { com.example.ui.theme.identityForBuiltIn(theme) }
  val reducedMotion = rememberPrefersReducedMotion()
  val borderColor by
    animateColorAsState(
      targetValue =
        when {
          isActive -> MaterialTheme.colorScheme.primary
          isPreviewing -> MaterialTheme.colorScheme.secondary
          else -> MaterialTheme.colorScheme.outline
        },
      animationSpec = tween(PocketMotionSpecs.duration(180, reducedMotion)),
      label = "edition_card_border_${theme.id}",
    )
  val containerColor by
    animateColorAsState(
      targetValue =
        if (isActive || isPreviewing) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f)
        else MaterialTheme.colorScheme.surface,
      animationSpec = tween(PocketMotionSpecs.duration(180, reducedMotion)),
      label = "edition_card_bg_${theme.id}",
    )

  SketchCard(
    seed = theme.ordinal + 51,
    containerColor = containerColor,
    strokeColor = borderColor,
    onClick = onSelectPreview,
    modifier = Modifier.fillMaxWidth().testTag("theme_studio_card_${theme.id}"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              text = theme.displayName,
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
            )
            if (theme == SketchColorTheme.SUMI_INK) {
              Surface(
                shape = RoundedCornerShape(6.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
              ) {
                Text(
                  text = "DEFAULT",
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.onSecondaryContainer,
                  modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                )
              }
            }
          }
          Text(
            text = "${theme.atmosphereTag} • ${theme.motionTag}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
          )
        }

        // 4-pigment swatch preview
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          listOf(theme.previewPaper, theme.previewPrimary, theme.previewSecondary, theme.previewTertiary).forEach { swatch ->
            Box(
              modifier =
                Modifier.size(16.dp)
                  .clip(CircleShape)
                  .background(swatch)
                  .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f), CircleShape)
            )
          }
        }
      }

      Text(
        text = theme.subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Surface(
          shape = RoundedCornerShape(8.dp),
          color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
          Text(
            text = cardStyleLabel(cardIdentity.cardBorderMode),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          )
        }

        if (isActive) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.Check,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(16.dp),
            )
            Text(
              text = "Active",
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.primary,
            )
          }
        } else {
          PocketTonalActionButton(
            onClick = onQuickApply,
            text = if (isPreviewing) "Apply Now" else "Preview & Use",
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            modifier = Modifier.testTag("theme_studio_apply_${theme.id}"),
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BackgroundStudioSection(
  previewBgConfig: ThemeBackgroundConfig,
  hexInput: String,
  hasStoredWallpaper: Boolean,
  onSelectMode: (ThemeBackgroundMode) -> Unit,
  onHexInputChange: (String) -> Unit,
  onPickPresetSwatch: (String) -> Unit,
  onChooseWallpaper: () -> Unit,
  onClearWallpaper: () -> Unit,
) {
  val presetBgColors =
    listOf(
      "#141311" to "Sumi",
      "#F8F6F0" to "Cotton",
      "#F3F6EF" to "Sage",
      "#FAF3E8" to "Parchment",
      "#11151E" to "Museum",
      "#0B203B" to "Cyanotype",
      "#1D4ED8" to "Cobalt",
      "#B44329" to "Terracotta",
    )

  SketchCard(seed = 73, modifier = Modifier.fillMaxWidth()) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Filled.Wallpaper,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(20.dp),
        )
        Text(
          text = "Background Atmosphere",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
        )
      }

      Text(
        text = previewBgConfig.mode.description,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        ThemeBackgroundMode.entries.forEach { mode ->
          val selected = previewBgConfig.mode == mode
          FilterChip(
            selected = selected,
            onClick = { onSelectMode(mode) },
            label = { Text(mode.displayName) },
            leadingIcon =
              if (selected) {
                { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
              } else null,
            colors = FilterChipDefaults.filterChipColors(),
            modifier = Modifier.testTag("bg_mode_chip_${mode.id}"),
          )
        }
      }

      val reducedMotion = rememberPrefersReducedMotion()
      AnimatedVisibility(
        visible = previewBgConfig.mode == ThemeBackgroundMode.CUSTOM_COLOR,
        enter = PocketMotionSpecs.panelEnter(reducedMotion),
        exit = PocketMotionSpecs.panelExit(reducedMotion),
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            presetBgColors.forEach { (hex, label) ->
              val swatchColor = parseHexColorOrNull(hex) ?: Color.Black
              val selected = previewBgConfig.customColorHex.equals(hex, ignoreCase = true)
              val swatchInteraction = remember { MutableInteractionSource() }
              val swatchBorderColor by
                animateColorAsState(
                  targetValue =
                    if (selected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                  animationSpec = tween(PocketMotionSpecs.duration(160, reducedMotion)),
                  label = "bg_swatch_border_$hex",
                )
              Surface(
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(width = if (selected) 2.dp else 1.dp, color = swatchBorderColor),
                modifier =
                  Modifier.pocketPressScale(swatchInteraction, reducedMotion = reducedMotion)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(
                      interactionSource = swatchInteraction,
                      indication = null,
                      role = Role.Button,
                    ) { onPickPresetSwatch(hex) }
                    .testTag("bg_swatch_${hex.removePrefix("#")}"),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Box(
                    modifier =
                      Modifier.size(14.dp)
                        .clip(CircleShape)
                        .background(swatchColor)
                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f), CircleShape)
                  )
                  Text(label, style = MaterialTheme.typography.labelSmall)
                }
              }
            }
          }

          val isValidHex = parseHexColorOrNull(hexInput) != null
          OutlinedTextField(
            value = hexInput,
            onValueChange = onHexInputChange,
            label = { Text("Custom Background Hex (#RRGGBB)") },
            singleLine = true,
            isError = hexInput.isNotBlank() && !isValidHex,
            supportingText = {
              Text(
                if (isValidHex) "Valid color • Automatic contrast protection enabled"
                else "Enter 6-digit hex like #111827"
              )
            },
            modifier = Modifier.fillMaxWidth().testTag("bg_custom_hex_input"),
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        PocketOutlinedActionButton(
          onClick = onChooseWallpaper,
          text = if (hasStoredWallpaper) "Change Photo" else "Wallpaper Photo",
          idleIcon = Icons.Filled.Image,
          modifier = Modifier.weight(1f).testTag("bg_pick_wallpaper_button"),
        )
        if (hasStoredWallpaper) {
          PocketOutlinedActionButton(
            onClick = onClearWallpaper,
            text = "Clear Photo",
            idleIcon = Icons.Outlined.Delete,
            modifier = Modifier.weight(1f).testTag("bg_clear_wallpaper_button"),
          )
        }
      }
    }
  }
}

@Composable
private fun CustomThemeImportCard(
  showSchemaHelper: Boolean,
  onToggleSchemaHelper: () -> Unit,
  onPickJsonFile: () -> Unit,
  onTrySample: () -> Unit,
  onCopySample: () -> Unit,
) {
  SketchCard(seed = 81, modifier = Modifier.fillMaxWidth()) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Filled.FileUpload,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(20.dp),
        )
        Text(
          text = "Custom Theme Import",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
        )
      }

      Text(
        text = "Import a validated Pocket PDF JSON theme (${CustomAppThemeSpec.SCHEMA_V1}) from files, preview it live, and save it for reuse.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        PocketActionButton(
          onClick = onPickJsonFile,
          text = "Import JSON",
          idleIcon = Icons.Filled.FileUpload,
          modifier = Modifier.weight(1f).testTag("theme_import_json_button"),
        )
        PocketTonalActionButton(
          onClick = onTrySample,
          text = "Try Sample",
          idleIcon = Icons.Filled.Palette,
          modifier = Modifier.weight(1f).testTag("theme_try_sample_button"),
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        TextButton(onClick = onToggleSchemaHelper) {
          Icon(Icons.Filled.Code, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(6.dp))
          Text(if (showSchemaHelper) "Hide JSON Format" else "View JSON Format")
        }
        TextButton(onClick = onCopySample) {
          Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(6.dp))
          Text("Copy Sample JSON")
        }
      }

      val reducedMotion = rememberPrefersReducedMotion()
      AnimatedVisibility(
        visible = showSchemaHelper,
        enter = PocketMotionSpecs.panelEnter(reducedMotion),
        exit = PocketMotionSpecs.panelExit(reducedMotion),
      ) {
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = MaterialTheme.colorScheme.surfaceVariant,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
          Text(
            text = CustomAppThemeValidator.sampleThemeJson(),
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(10.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun ImportCandidateBanner(
  candidate: CustomAppThemeSpec?,
  errorMessage: String?,
  onSaveAndApply: () -> Unit,
  onSaveOnly: () -> Unit,
  onDiscard: () -> Unit,
) {
  if (errorMessage != null) {
    SketchCard(
      seed = 85,
      containerColor = MaterialTheme.colorScheme.errorContainer,
      contentColor = MaterialTheme.colorScheme.onErrorContainer,
      strokeColor = MaterialTheme.colorScheme.error,
      modifier = Modifier.fillMaxWidth().testTag("theme_import_error_card"),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(Icons.Outlined.Info, contentDescription = null)
          Text(
            text = "Theme Validation Rejected",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
          )
        }
        Text(text = errorMessage, style = MaterialTheme.typography.bodySmall)
        PocketOutlinedActionButton(onClick = onDiscard, text = "Dismiss")
      }
    }
    return
  }

  if (candidate != null) {
    SketchCard(
      seed = 86,
      containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
      strokeColor = MaterialTheme.colorScheme.primary,
      modifier = Modifier.fillMaxWidth().testTag("theme_import_candidate_card"),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = "Imported Theme Ready: ${candidate.name}",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
        )
        Text(
          text = candidate.description.ifBlank { "Validated ${candidate.schema} palette" },
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          PocketActionButton(
            onClick = onSaveAndApply,
            text = "Save & Apply",
            idleIcon = Icons.Filled.Check,
            modifier = Modifier.weight(1f).testTag("theme_custom_preview_save_apply"),
          )
          PocketTonalActionButton(
            onClick = onSaveOnly,
            text = "Save Only",
            modifier = Modifier.weight(1f),
          )
          TextButton(onClick = onDiscard) {
            Text("Discard")
          }
        }
      }
    }
  }
}

@Composable
private fun SavedCustomThemeCard(
  spec: CustomAppThemeSpec,
  isActive: Boolean,
  isPreviewing: Boolean,
  onPreview: () -> Unit,
  onApply: () -> Unit,
  onDelete: () -> Unit,
) {
  val c1 = parseHexColorOrNull(spec.backgroundHex) ?: Color.Black
  val c2 = parseHexColorOrNull(spec.primaryHex) ?: Color.Magenta
  val c3 = parseHexColorOrNull(spec.secondaryHex) ?: Color.Cyan

  SketchCard(
    seed = spec.id.hashCode(),
    strokeColor =
      if (isActive) MaterialTheme.colorScheme.primary
      else if (isPreviewing) MaterialTheme.colorScheme.secondary
      else MaterialTheme.colorScheme.outline,
    onClick = onPreview,
    modifier = Modifier.fillMaxWidth().testTag("saved_custom_theme_card_${spec.id}"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        listOf(c1, c2, c3).forEach { col ->
          Box(
            modifier =
              Modifier.size(16.dp)
                .clip(CircleShape)
                .background(col)
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f), CircleShape)
          )
        }
      }
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = spec.name,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
        )
        Text(
          text = spec.description.ifBlank { spec.cardStyle },
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      if (!isActive) {
        PocketTonalActionButton(
          onClick = onApply,
          text = "Apply",
          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
        )
      } else {
        Text(
          text = "Active",
          style = MaterialTheme.typography.labelMedium,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.primary,
        )
      }
      PocketBounceIconButton(onClick = onDelete) {
        Icon(
          imageVector = Icons.Outlined.Delete,
          contentDescription = "Delete ${spec.name}",
          tint = MaterialTheme.colorScheme.error,
        )
      }
    }
  }
}

private fun cardStyleLabel(mode: ThemeCardBorderMode): String =
  when (mode) {
    ThemeCardBorderMode.SUMI_WASH -> "Washi Wash"
    ThemeCardBorderMode.BAUHAUS_GRID -> "Bauhaus Offset"
    ThemeCardBorderMode.BOTANICAL_FOLIO -> "Herbarium Folio"
    ThemeCardBorderMode.HAND_INKED_SKETCH -> "Hand-Inked Paper"
    ThemeCardBorderMode.GOUACHE_FRAME -> "Gallery Mat Frame"
    ThemeCardBorderMode.CYANOTYPE_PLATE -> "Cyanotype Plate"
  }
