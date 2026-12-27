package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ads.AdDisplayState
import com.example.ads.AdLoadState
import com.example.ads.CreditCostConfig
import com.example.ads.CreditFeature
import com.example.ads.RewardBalances
import com.example.support.SupportKoriLauncher
import com.example.ui.theme.AnimatedActionState
import com.example.ui.theme.AppFontStyle
import com.example.ui.theme.LocalPocketThemeIdentity
import com.example.ui.theme.PocketActionButton
import com.example.ui.theme.PocketMotionSpecs
import com.example.ui.theme.PocketNumericTextStyle
import com.example.ui.theme.PocketOutlinedActionButton
import com.example.ui.theme.PocketTonalActionButton
import com.example.ui.theme.SketchColorTheme
import com.example.ui.theme.SubtleEntranceBox
import com.example.ui.theme.pocketPressScale
import com.example.ui.theme.rememberPrefersReducedMotion

private val SupportIndigoAccent = Color(0xFF6366F1)
private val SupportPurpleTint = Color(0xFFA78BFA)

@Composable
fun RewardsCenterScreen(
  balances: RewardBalances,
  adLoadState: AdLoadState,
  isOnline: Boolean,
  activeTheme: SketchColorTheme,
  unlockedThemes: Set<String>,
  activeFont: AppFontStyle,
  onWatchAdForCredits: () -> Unit,
  onSelectOrUnlockTheme: (SketchColorTheme) -> Unit,
  onSelectFont: (AppFontStyle) -> Unit,
  onOpenThemeStudio: (() -> Unit)? = null,
  adDisplayState: AdDisplayState = AdDisplayState.Idle,
  onRetryAdLoad: () -> Unit = {},
  onSupportPocketPdf: () -> Unit = {},
) {
  val context = LocalContext.current
  val reducedMotion = rememberPrefersReducedMotion()
  val identity = LocalPocketThemeIdentity.current
  var contentVisible by remember { mutableStateOf(false) }

  LaunchedEffect(Unit) { contentVisible = true }

  val animWalletCredits by
    animateIntAsState(
      targetValue = balances.effectiveTotalCredits,
      animationSpec = tween(PocketMotionSpecs.duration(280, reducedMotion)),
      label = "rc_unified_wallet_credits",
    )
  val creditsPerAd = remember(context) { CreditCostConfig.creditsPerRewardedAd(context) }

  Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 720.dp).testTag("rewards_center_screen_list"),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
      // 1. Support Pocket PDF
      item {
        AnimatedVisibility(
          visible = contentVisible,
          enter = PocketMotionSpecs.panelEnter(reducedMotion),
          exit = PocketMotionSpecs.panelExit(reducedMotion),
        ) {
          SupportPocketPdfSectionCard(
            onSupportClick = onSupportPocketPdf,
          )
        }
      }

      // 2. Unified Credit Wallet
      item {
        SubtleEntranceBox(visible = contentVisible, delayMillis = 25) {
          UnifiedCreditWalletCard(
            credits = animWalletCredits,
            welcomeCreditsGranted = balances.welcomeCreditsGranted,
          )
        }
      }

      // 3. Earn Free Credits (Single Watch Ad Button)
      item {
        SubtleEntranceBox(visible = contentVisible, delayMillis = 45) {
          EarnFreeCreditsCard(
            creditsPerAd = creditsPerAd,
            isOnline = isOnline,
            adLoadState = adLoadState,
            adDisplayState = adDisplayState,
            onWatchAdClick = onWatchAdForCredits,
            onRetryAdLoad = onRetryAdLoad,
          )
        }
      }

      // 4. Credit-Based Features (Clean, compact cost list)
      item {
        SubtleEntranceBox(visible = contentVisible, delayMillis = 65) {
          Column(
            modifier = Modifier.fillMaxWidth().testTag("rc_features_section"),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            RewardsSectionHeader(
              icon = Icons.Rounded.Bolt,
              title = "Credit-Based Features",
              subtitle = "All online & batch tools share your unified credit wallet.",
            )

            Surface(
              shape = identity.cardShape,
              color = MaterialTheme.colorScheme.surfaceContainerLow,
              tonalElevation = 1.dp,
              border =
                BorderStroke(
                  width = 1.dp,
                  color = identity.accentRimColor.copy(alpha = 0.36f),
                ),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(modifier = Modifier.fillMaxWidth()) {
                CreditFeature.entries.forEachIndexed { index, feature ->
                  val cost = remember(context, feature) { CreditCostConfig.costFor(feature, context) }
                  CreditFeatureCostRow(
                    feature = feature,
                    creditCost = cost,
                  )
                  if (index < CreditFeature.entries.lastIndex) {
                    HorizontalDivider(
                      color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.38f),
                      modifier = Modifier.padding(horizontal = 16.dp),
                    )
                  }
                }
              }
            }

            Text(
              text = "Offline reading, editing, merging, splitting, and single-page OCR remain free.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      // 5. Themes (Rewarded Ad Unlocks Only)
      item {
        SubtleEntranceBox(visible = contentVisible, delayMillis = 85) {
          Column(
            modifier = Modifier.fillMaxWidth().testTag("rc_themes_section"),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              RewardsSectionHeader(
                icon = Icons.Rounded.Palette,
                title = "Themes",
                subtitle = "Unlock permanently with one rewarded ad",
                modifier = Modifier.weight(1f),
              )
              if (onOpenThemeStudio != null) {
                PocketTonalActionButton(
                  onClick = onOpenThemeStudio,
                  text = "Theme Studio",
                  idleIcon = Icons.Rounded.Tune,
                  contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                  modifier = Modifier.testTag("rc_open_theme_studio_button"),
                )
              }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
              SketchColorTheme.entries.chunked(2).forEach { pair ->
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  pair.forEach { theme ->
                    val unlocked = theme.isFreeDefault || theme.id in unlockedThemes
                    val active = theme == activeTheme
                    ThemePreviewDashboardCard(
                      theme = theme,
                      isUnlocked = unlocked,
                      isActive = active,
                      isOnline = isOnline,
                      reducedMotion = reducedMotion,
                      onClick = { onSelectOrUnlockTheme(theme) },
                      modifier = Modifier.weight(1f),
                    )
                  }
                  if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
              }
            }
          }
        }
      }

      // 6. Fonts (Clean direct selection, no ad-unlocking)
      item {
        SubtleEntranceBox(visible = contentVisible, delayMillis = 105) {
          Column(
            modifier = Modifier.fillMaxWidth().testTag("rc_fonts_section"),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            RewardsSectionHeader(
              icon = Icons.Rounded.FontDownload,
              title = "Fonts",
              subtitle = "Choose a reading and interface typeface",
            )

            Surface(
              shape = identity.cardShape,
              color = MaterialTheme.colorScheme.surfaceContainerLow,
              tonalElevation = 1.dp,
              border =
                BorderStroke(
                  width = 1.dp,
                  color = identity.accentRimColor.copy(alpha = 0.36f),
                ),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(modifier = Modifier.fillMaxWidth()) {
                AppFontStyle.entries.forEachIndexed { index, font ->
                  FontSpecimenRow(
                    font = font,
                    isActive = font == activeFont,
                    reducedMotion = reducedMotion,
                    onClick = { onSelectFont(font) },
                  )
                  if (index < AppFontStyle.entries.lastIndex) {
                    HorizontalDivider(
                      color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.38f),
                      modifier = Modifier.padding(horizontal = 16.dp),
                    )
                  }
                }
              }
            }
          }
        }
      }

      item { Spacer(Modifier.height(16.dp)) }
    }
  }
}

@Composable
private fun SupportPocketPdfSectionCard(
  onSupportClick: () -> Unit,
) {
  val identity = LocalPocketThemeIdentity.current

  Surface(
    shape = identity.cardShape,
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    tonalElevation = 2.dp,
    border =
      BorderStroke(
        width = 1.dp,
        color = SupportIndigoAccent.copy(alpha = 0.36f),
      ),
    modifier = Modifier.fillMaxWidth().testTag("rc_support_section"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(18.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = SupportIndigoAccent.copy(alpha = 0.16f),
          border = BorderStroke(1.dp, SupportIndigoAccent.copy(alpha = 0.32f)),
          modifier = Modifier.size(42.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Rounded.Favorite,
              contentDescription = null,
              tint = SupportPurpleTint,
              modifier = Modifier.size(21.dp),
            )
          }
        }

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = "Support Pocket PDF",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
          )
          Text(
            text = "Official SupportKori Page",
            style = MaterialTheme.typography.labelSmall,
            color = SupportPurpleTint,
          )
        }
      }

      Text(
        text = "Your support helps us maintain Pocket PDF and build better features.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, SupportIndigoAccent.copy(alpha = 0.24f)),
        modifier =
          Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onSupportClick)
            .testTag("rc_support_link_row"),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.Language,
            contentDescription = null,
            tint = SupportPurpleTint,
            modifier = Modifier.size(18.dp),
          )
          Text(
            text = SupportKoriLauncher.SUPPORT_KORI_URL,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = SupportPurpleTint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
          Icon(
            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
            contentDescription = "Open SupportKori in browser",
            tint = SupportPurpleTint,
            modifier = Modifier.size(18.dp),
          )
        }
      }

      PocketActionButton(
        onClick = onSupportClick,
        text = "Support Pocket PDF",
        idleIcon = Icons.Rounded.Favorite,
        colors =
          ButtonDefaults.buttonColors(
            containerColor = SupportIndigoAccent,
            contentColor = Color.White,
          ),
        modifier = Modifier.fillMaxWidth().testTag("rc_support_button"),
      )
    }
  }
}

@Composable
private fun UnifiedCreditWalletCard(
  credits: Int,
  welcomeCreditsGranted: Boolean,
) {
  val identity = LocalPocketThemeIdentity.current
  val glowColor = identity.glowColor

  Surface(
    shape = identity.cardShape,
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    tonalElevation = 3.dp,
    border = BorderStroke(1.1.dp, identity.accentRimColor.copy(alpha = 0.65f)),
    modifier =
      Modifier.fillMaxWidth()
        .testTag("rc_wallet_section"),
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .drawBehind {
            drawCircle(
              brush =
                Brush.radialGradient(
                  colors =
                    listOf(
                      glowColor.copy(alpha = identity.glowAlpha.coerceAtLeast(0.12f)),
                      Color.Transparent,
                    ),
                  center = Offset(size.width * 0.92f, size.height * 0.12f),
                  radius = size.maxDimension * 0.55f,
                ),
              center = Offset(size.width * 0.92f, size.height * 0.12f),
              radius = size.maxDimension * 0.55f,
            )
          }
          .padding(18.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Text(
        text = "Unified Credit Wallet",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
      )

      Row(
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = "$credits",
          style =
            PocketNumericTextStyle.copy(
              fontSize = MaterialTheme.typography.displaySmall.fontSize,
              fontWeight = FontWeight.Bold,
            ),
          color = MaterialTheme.colorScheme.primary,
          modifier = Modifier.testTag("rc_wallet_balance_value"),
        )
        Text(
          text = "Credits",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(bottom = 6.dp),
        )
      }

      Text(
        text =
          if (welcomeCreditsGranted && credits >= CreditCostConfig.WELCOME_CREDITS_AMOUNT) {
            "Includes ${CreditCostConfig.WELCOME_CREDITS_AMOUNT} welcome credits • Shared across all online tools."
          } else {
            "One balance shared across all online & batch PDF tools."
          },
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun EarnFreeCreditsCard(
  creditsPerAd: Int,
  isOnline: Boolean,
  adLoadState: AdLoadState,
  adDisplayState: AdDisplayState,
  onWatchAdClick: () -> Unit,
  onRetryAdLoad: () -> Unit = {},
) {
  val identity = LocalPocketThemeIdentity.current
  val isShowingAd = adDisplayState is AdDisplayState.Showing
  val isGranted = adDisplayState is AdDisplayState.RewardGranted
  val isLoading = adLoadState is AdLoadState.Loading

  val actionState =
    when {
      isGranted -> AnimatedActionState.SUCCESS
      isShowingAd || (isOnline && isLoading) -> AnimatedActionState.LOADING
      else -> AnimatedActionState.IDLE
    }

  Surface(
    shape = identity.cardShape,
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    tonalElevation = 2.dp,
    border = BorderStroke(1.dp, identity.accentRimColor.copy(alpha = 0.45f)),
    modifier = Modifier.fillMaxWidth().testTag("rc_earn_credits_section"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(18.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = "Earn Free Credits",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Surface(
          shape = RoundedCornerShape(999.dp),
          color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
        ) {
          Text(
            text = "+$creditsPerAd Credits",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
          )
        }
      }

      Text(
        text = "Watch a short ad to earn credits for your wallet.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      if (!isOnline) {
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(10.dp))
              .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f))
              .padding(horizontal = 12.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.WifiOff,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.size(16.dp),
          )
          Text(
            text = "Connect to the internet to watch rewarded ads.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onErrorContainer,
          )
        }
      } else if (adLoadState !is AdLoadState.Ready && adLoadState !is AdLoadState.Idle) {
        val statusMessage =
          when (adLoadState) {
            is AdLoadState.Loading -> "Loading rewarded advertisement..."
            is AdLoadState.Unavailable -> adLoadState.reason
            is AdLoadState.FailedToLoad -> adLoadState.message
            is AdLoadState.ConsentPending ->
              "Checking privacy consent before loading ads..."
            is AdLoadState.ConfigInvalid -> adLoadState.reason
            else -> ""
          }
        val showRetry =
          adLoadState is AdLoadState.Unavailable ||
            adLoadState is AdLoadState.FailedToLoad ||
            adLoadState is AdLoadState.ConsentPending
        if (statusMessage.isNotBlank()) {
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f))
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .testTag("rc_earn_credits_status_row"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(
              text = statusMessage,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.weight(1f),
            )
            if (showRetry) {
              TextButton(
                onClick = onRetryAdLoad,
                modifier = Modifier.testTag("rc_earn_credits_retry_button"),
              ) {
                Text("Retry")
              }
            }
          }
        }
      }

      PocketActionButton(
        enabled = isOnline && !isShowingAd && !isLoading,
        actionState = actionState,
        onClick = onWatchAdClick,
        text = if (isOnline) "Watch Ad" else "Offline",
        loadingText = if (isShowingAd) "Opening Ad..." else "Loading Ad...",
        successText = "+$creditsPerAd Added",
        idleIcon = if (isOnline) Icons.Rounded.PlayCircle else Icons.Rounded.WifiOff,
        modifier = Modifier.fillMaxWidth().testTag("rc_earn_credits_watch_ad_button"),
      )
    }
  }
}

@Composable
private fun CreditFeatureCostRow(
  feature: CreditFeature,
  creditCost: Int,
) {
  val icon =
    when (feature) {
      CreditFeature.ONLINE_OCR -> Icons.Rounded.DocumentScanner
      CreditFeature.AI_SMART_SIGNATURE -> Icons.Rounded.AutoAwesome
      CreditFeature.BATCH_OCR -> Icons.Rounded.CardGiftcard
      CreditFeature.BATCH_CONVERT -> Icons.Rounded.FolderCopy
      CreditFeature.BATCH_PROCESS -> Icons.Rounded.Layers
    }

  Row(
    modifier =
      Modifier.fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 14.dp)
        .testTag("rc_feature_row_${feature.id}"),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Surface(
      shape = RoundedCornerShape(10.dp),
      color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
      modifier = Modifier.size(36.dp),
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(18.dp),
        )
      }
    }

    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(
        text = feature.displayName,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = feature.subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }

    Surface(
      shape = RoundedCornerShape(999.dp),
      color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f),
    ) {
      Text(
        text = "$creditCost credits",
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
      )
    }
  }
}

@Composable
private fun ThemePreviewDashboardCard(
  theme: SketchColorTheme,
  isUnlocked: Boolean,
  isActive: Boolean,
  isOnline: Boolean,
  reducedMotion: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val borderColor by
    animateColorAsState(
      targetValue =
        if (isActive) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
      animationSpec = tween(PocketMotionSpecs.duration(180, reducedMotion)),
      label = "theme_tile_border_${theme.id}",
    )
  val containerColor by
    animateColorAsState(
      targetValue =
        if (isActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.34f)
        else MaterialTheme.colorScheme.surfaceContainerLow,
      animationSpec = tween(PocketMotionSpecs.duration(180, reducedMotion)),
      label = "theme_tile_bg_${theme.id}",
    )

  val tileInteraction = remember { MutableInteractionSource() }
  Surface(
    shape = RoundedCornerShape(18.dp),
    color = containerColor,
    tonalElevation = if (isActive) 3.dp else 1.dp,
    border = BorderStroke(if (isActive) 2.dp else 1.dp, borderColor),
    modifier =
      modifier
        .pocketPressScale(tileInteraction, enabled = isUnlocked || isOnline, reducedMotion = reducedMotion)
        .clip(RoundedCornerShape(18.dp))
        .clickable(
          interactionSource = tileInteraction,
          indication = null,
          enabled = isUnlocked || isOnline,
          onClick = onClick,
        )
        .testTag("rc_theme_card_${theme.id}"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(10.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .height(60.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(theme.previewPaper)
            .drawBehind {
              when (theme) {
                SketchColorTheme.SUMI_INK -> {
                  drawLine(
                    color = theme.previewSecondary.copy(alpha = 0.85f),
                    start = Offset(10.dp.toPx(), 6.dp.toPx()),
                    end = Offset(34.dp.toPx(), 6.dp.toPx()),
                    strokeWidth = 2.5.dp.toPx(),
                  )
                }
                SketchColorTheme.BAUHAUS_PRINT -> {
                  drawCircle(
                    brush =
                      Brush.radialGradient(
                        colors = listOf(theme.previewPrimary.copy(alpha = 0.14f), Color.Transparent),
                        center = Offset(size.width * 0.88f, size.height * 0.18f),
                        radius = 28.dp.toPx(),
                      ),
                    radius = 28.dp.toPx(),
                    center = Offset(size.width * 0.88f, size.height * 0.18f),
                  )
                }
                SketchColorTheme.BOTANICAL_PRESS -> {
                  drawCircle(
                    color = theme.previewPrimary.copy(alpha = 0.22f),
                    radius = 22.dp.toPx(),
                    center = Offset(size.width * 0.92f, size.height * 0.12f),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.2.dp.toPx()),
                  )
                }
                SketchColorTheme.TERRACOTTA_ATELIER -> {
                  drawCircle(
                    brush =
                      Brush.radialGradient(
                        colors = listOf(theme.previewPrimary.copy(alpha = 0.10f), Color.Transparent),
                        center = Offset(size.width * 0.15f, size.height * 0.20f),
                        radius = 26.dp.toPx(),
                      ),
                    radius = 26.dp.toPx(),
                    center = Offset(size.width * 0.15f, size.height * 0.20f),
                  )
                }
                SketchColorTheme.NOCTURNE_GOUACHE -> {
                  drawCircle(
                    brush =
                      Brush.radialGradient(
                        colors = listOf(theme.previewPrimary.copy(alpha = 0.24f), Color.Transparent),
                        center = Offset(size.width * 0.86f, size.height * 0.18f),
                        radius = 30.dp.toPx(),
                      ),
                    radius = 30.dp.toPx(),
                    center = Offset(size.width * 0.86f, size.height * 0.18f),
                  )
                }
                SketchColorTheme.CYANOTYPE_STUDIO -> {
                  drawCircle(
                    brush =
                      Brush.radialGradient(
                        colors = listOf(theme.previewPrimary.copy(alpha = 0.22f), Color.Transparent),
                        center = Offset(size.width * 0.88f, size.height * 0.20f),
                        radius = 30.dp.toPx(),
                      ),
                    radius = 30.dp.toPx(),
                    center = Offset(size.width * 0.88f, size.height * 0.20f),
                  )
                }
              }
            }
            .padding(9.dp)
      ) {
        Column(
          modifier = Modifier.fillMaxSize(),
          verticalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Box(
              modifier =
                Modifier.width(40.dp)
                  .height(7.dp)
                  .clip(RoundedCornerShape(4.dp))
                  .background(theme.previewPrimary)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
              Box(
                modifier = Modifier.size(9.dp).clip(CircleShape).background(theme.previewSecondary)
              )
              Box(
                modifier = Modifier.size(9.dp).clip(CircleShape).background(theme.previewTertiary)
              )
            }
          }
          Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Box(
              modifier =
                Modifier.weight(1f)
                  .height(14.dp)
                  .clip(RoundedCornerShape(6.dp))
                  .background(theme.previewPrimary.copy(alpha = 0.24f))
            )
            Box(
              modifier =
                Modifier.width(22.dp)
                  .height(14.dp)
                  .clip(RoundedCornerShape(6.dp))
                  .background(theme.previewSecondary.copy(alpha = 0.78f))
            )
          }
        }

        if (isActive) {
          Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.align(Alignment.TopEnd).size(20.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = "Active",
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(14.dp),
              )
            }
          }
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = theme.displayName,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = "${theme.atmosphereTag} • ${theme.motionTag}",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      AnimatedContent(
        targetState = Pair(isUnlocked, isActive),
        transitionSpec = { PocketMotionSpecs.contentSwapTransform(reducedMotion) },
        label = "rc_theme_action_${theme.id}",
      ) { (unlockedState, activeState) ->
        if (unlockedState) {
          PocketTonalActionButton(
            enabled = !activeState,
            onClick = onClick,
            text = if (activeState) "Active" else "Apply",
            idleIcon = Icons.Rounded.CheckCircle,
            modifier = Modifier.fillMaxWidth().testTag("rc_theme_action_${theme.id}"),
          )
        } else {
          PocketOutlinedActionButton(
            enabled = isOnline,
            onClick = onClick,
            text = "Unlock",
            idleIcon = Icons.Rounded.Lock,
            modifier = Modifier.fillMaxWidth().testTag("rc_theme_action_${theme.id}"),
          )
        }
      }
    }
  }
}

@Composable
private fun FontSpecimenRow(
  font: AppFontStyle,
  isActive: Boolean,
  reducedMotion: Boolean,
  onClick: () -> Unit,
) {
  val rowBg by
    animateColorAsState(
      targetValue =
        if (isActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
        else Color.Transparent,
      animationSpec = tween(PocketMotionSpecs.duration(180, reducedMotion)),
      label = "font_row_bg_${font.id}",
    )

  Row(
    modifier =
      Modifier.fillMaxWidth()
        .background(rowBg)
        .clickable(onClick = onClick)
        .padding(horizontal = 16.dp, vertical = 14.dp)
        .testTag("rc_font_card_${font.id}"),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
      Text(
        text = font.displayName,
        style = MaterialTheme.typography.titleSmall.copy(fontFamily = font.displayFamily),
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = "Aa Bb • ${font.sampleText}",
        style = MaterialTheme.typography.bodySmall.copy(fontFamily = font.bodyFamily),
        color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }

    PocketTonalActionButton(
      enabled = !isActive,
      onClick = onClick,
      text = if (isActive) "Active" else "Apply",
      idleIcon = Icons.Rounded.CheckCircle,
      modifier = Modifier.testTag("rc_font_action_${font.id}"),
    )
  }
}

@Composable
private fun RewardsSectionHeader(
  icon: ImageVector,
  title: String,
  subtitle: String,
  modifier: Modifier = Modifier,
) {
  Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(20.dp),
      )
      Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
      )
    }
    Text(
      text = subtitle,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}
