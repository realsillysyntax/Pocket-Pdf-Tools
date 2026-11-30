package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ads.AdDisplayState
import com.example.ads.AdLoadState
import com.example.ads.DailyAllowanceManager
import com.example.ads.FeatureQuotaSnapshot
import com.example.ads.OnlineFeatureQuota
import com.example.ads.RewardBalances
import com.example.ads.RewardType
import com.example.data.RewardTransactionEntity
import com.example.ui.theme.AnimatedActionState
import com.example.ui.theme.AppFontStyle
import com.example.ui.theme.EmeraldSuccess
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
import kotlinx.coroutines.delay

@Composable
fun RewardsCenterScreen(
  balances: RewardBalances,
  dailyQuotas: List<FeatureQuotaSnapshot>,
  transactions: List<RewardTransactionEntity>,
  adLoadState: AdLoadState,
  isOnline: Boolean,
  activeTheme: SketchColorTheme,
  unlockedThemes: Set<String>,
  activeFont: AppFontStyle,
  unlockedFonts: Set<String>,
  onRequestUnlock: (RewardType) -> Unit,
  onRetryLoadAd: () -> Unit,
  onSelectOrUnlockTheme: (SketchColorTheme) -> Unit,
  onSelectOrUnlockFont: (AppFontStyle) -> Unit,
  onOpenThemeStudio: (() -> Unit)? = null,
  adDisplayState: AdDisplayState = AdDisplayState.Idle,
) {
  val reducedMotion = rememberPrefersReducedMotion()
  val identity = LocalPocketThemeIdentity.current
  var showHistory by remember { mutableStateOf(true) }
  var contentVisible by remember { mutableStateOf(false) }
  var recentTapRewardType by remember { mutableStateOf<RewardType?>(null) }

  LaunchedEffect(Unit) { contentVisible = true }
  LaunchedEffect(recentTapRewardType) {
    if (recentTapRewardType != null) {
      delay(650L)
      recentTapRewardType = null
    }
  }

  val isUnlimitedFree = DailyAllowanceManager.IS_UNLIMITED_LAUNCH_MODE
  val adReady = adLoadState is AdLoadState.Ready
  val animOcrCredits by
    animateIntAsState(
      targetValue = balances.batchOcrCredits,
      animationSpec = tween(PocketMotionSpecs.duration(280, reducedMotion)),
      label = "rc_ocr_credits",
    )
  val animConvCredits by
    animateIntAsState(
      targetValue = balances.batchConversionCredits,
      animationSpec = tween(PocketMotionSpecs.duration(280, reducedMotion)),
      label = "rc_conv_credits",
    )
  val animDocCredits by
    animateIntAsState(
      targetValue = balances.batchDocumentCredits,
      animationSpec = tween(PocketMotionSpecs.duration(280, reducedMotion)),
      label = "rc_doc_credits",
    )
  val passHoursRemaining = balances.remainingPassHours()
  val unlockedThemeCount =
    if (isUnlimitedFree) SketchColorTheme.entries.size
    else SketchColorTheme.entries.count { it.isFreeDefault || it.id in unlockedThemes }
  val unlockedFontCount =
    if (isUnlimitedFree) AppFontStyle.entries.size
    else AppFontStyle.entries.count { it.isFreeDefault || it.id in unlockedFonts }

  Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 760.dp).testTag("rewards_center_screen_list"),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
      // 1. Premium Current Rewards Dashboard Hero Card
      item {
        AnimatedVisibility(
          visible = contentVisible,
          enter = PocketMotionSpecs.panelEnter(reducedMotion),
          exit = PocketMotionSpecs.panelExit(reducedMotion),
        ) {
          RewardsDashboardHeroCard(
            ocrCredits = animOcrCredits,
            conversionCredits = animConvCredits,
            documentCredits = animDocCredits,
            passHoursRemaining = passHoursRemaining,
            isPassActive = balances.isAdvancedPassActive(),
            isUnlimitedFree = isUnlimitedFree,
            isOnline = isOnline,
            adLoadState = adLoadState,
            adReady = adReady,
            unlockedThemeCount = unlockedThemeCount,
            unlockedFontCount = unlockedFontCount,
            activeThemeName = activeTheme.displayName,
            activeFontName = activeFont.displayName,
            onRetryLoadAd = onRetryLoadAd,
          )
        }
      }

      // 2. Batch Tool Activation Cards with Progress Bars & Watch Ad Feedback
      item {
        SubtleEntranceBox(visible = contentVisible, delayMillis = 35) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          RewardsSectionHeader(
            icon = Icons.Rounded.Bolt,
            title = "Batch Tool Activation",
            subtitle =
              if (isUnlimitedFree) "Launch access is active — stack non-expiring batch credits with optional ads"
              else "Track batch credits & 24h Pro Pass activation; watch an ad anytime to recharge",
          )

          BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val twoColumn = maxWidth >= 560.dp
            val types = RewardType.entries
            if (twoColumn) {
              Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                types.chunked(2).forEach { pair ->
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                  ) {
                    pair.forEach { rewardType ->
                      BatchActivationDashboardCard(
                        rewardType = rewardType,
                        balances = balances,
                        isUnlimitedFree = isUnlimitedFree,
                        isOnline = isOnline,
                        adLoadState = adLoadState,
                        adDisplayState = adDisplayState,
                        isRecentlyTapped = recentTapRewardType == rewardType,
                        reducedMotion = reducedMotion,
                        onWatchAd = {
                          recentTapRewardType = rewardType
                          onRequestUnlock(rewardType)
                        },
                        modifier = Modifier.weight(1f),
                      )
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                  }
                }
              }
            } else {
              Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                types.forEach { rewardType ->
                  BatchActivationDashboardCard(
                    rewardType = rewardType,
                    balances = balances,
                    isUnlimitedFree = isUnlimitedFree,
                    isOnline = isOnline,
                    adLoadState = adLoadState,
                    adDisplayState = adDisplayState,
                    isRecentlyTapped = recentTapRewardType == rewardType,
                    reducedMotion = reducedMotion,
                    onWatchAd = {
                      recentTapRewardType = rewardType
                      onRequestUnlock(rewardType)
                    },
                    modifier = Modifier.fillMaxWidth(),
                  )
                }
              }
            }
          }
        }
        }
      }

      // 3. Online AI Tool Quotas Card
      if (dailyQuotas.isNotEmpty()) {
        item {
          SubtleEntranceBox(visible = contentVisible, delayMillis = 70) {
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            RewardsSectionHeader(
              icon = Icons.Rounded.Verified,
              title = "Online Tool Quotas",
              subtitle =
                if (isUnlimitedFree) "All online AI workflows are open for launch"
                else "Each online workflow tracks its own 10 free daily uses + saved credits",
            )

            Surface(
              shape = identity.cardShape,
              color = MaterialTheme.colorScheme.surfaceContainerLow,
              tonalElevation = 2.dp,
              border = BorderStroke(identity.cardStrokeWidth.coerceAtMost(1.25.dp), identity.accentRimColor.copy(alpha = 0.55f)),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(modifier = Modifier.fillMaxWidth()) {
                dailyQuotas.forEachIndexed { index, quota ->
                  val icon =
                    when (quota.feature) {
                      OnlineFeatureQuota.ONLINE_OCR -> Icons.Rounded.DocumentScanner
                      OnlineFeatureQuota.AI_SMART_SIGNATURE -> Icons.Rounded.AutoAwesome
                      OnlineFeatureQuota.ONLINE_BATCH_PROCESSING -> Icons.Rounded.Layers
                      OnlineFeatureQuota.OTHER_ONLINE_AI -> Icons.Rounded.CardGiftcard
                    }
                  OnlineQuotaDashboardRow(
                    quota = quota,
                    icon = icon,
                    isUnlimitedFree = isUnlimitedFree,
                    reducedMotion = reducedMotion,
                  )
                  if (index < dailyQuotas.lastIndex) {
                    HorizontalDivider(
                      color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                      modifier = Modifier.padding(horizontal = 16.dp),
                    )
                  }
                }
              }
            }
          }
          }
        }
      }

      // 4. Visual Themes Dashboard Grid
      item {
        SubtleEntranceBox(visible = contentVisible, delayMillis = 105) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            RewardsSectionHeader(
              icon = Icons.Rounded.Palette,
              title = "Themes & Visual Editions",
              subtitle = "Tap any theme to switch colors & card style instantly",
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
                  val unlocked = isUnlimitedFree || theme.isFreeDefault || theme.id in unlockedThemes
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

      // 5. Typography Specimen Card
      item {
        SubtleEntranceBox(visible = contentVisible, delayMillis = 140) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          RewardsSectionHeader(
            icon = Icons.Rounded.FontDownload,
            title = "App Typography",
            subtitle = "Instant typeface switching across headers, cards & buttons",
          )

          Surface(
            shape = identity.cardShape,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 2.dp,
            border = BorderStroke(identity.cardStrokeWidth.coerceAtMost(1.25.dp), identity.accentRimColor.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.fillMaxWidth()) {
              AppFontStyle.entries.forEachIndexed { index, font ->
                val unlocked = isUnlimitedFree || font.isFreeDefault || font.id in unlockedFonts
                val active = font == activeFont
                FontSpecimenRow(
                  font = font,
                  isUnlocked = unlocked,
                  isActive = active,
                  isOnline = isOnline,
                  reducedMotion = reducedMotion,
                  onClick = { onSelectOrUnlockFont(font) },
                )
                if (index < AppFontStyle.entries.lastIndex) {
                  HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                    modifier = Modifier.padding(horizontal = 16.dp),
                  )
                }
              }
            }
          }
        }
        }
      }

      // 6. Reward History Activity Card
      item {
        SubtleEntranceBox(visible = contentVisible, delayMillis = 175) {
        Surface(
          shape = identity.cardShape,
          color = MaterialTheme.colorScheme.surfaceContainerLow,
          tonalElevation = 2.dp,
          border = BorderStroke(identity.cardStrokeWidth.coerceAtMost(1.25.dp), identity.accentRimColor.copy(alpha = 0.55f)),
          modifier =
            Modifier.fillMaxWidth()
              .animateContentSize(spring(stiffness = Spring.StiffnessMediumLow)),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.History,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(20.dp),
                )
                Text(
                  text = "Reward History (${transactions.size})",
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                )
              }
              TextButton(
                onClick = { showHistory = !showHistory },
                modifier = Modifier.testTag("rc_history_toggle_button"),
              ) {
                Icon(
                  imageVector = if (showHistory) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(if (showHistory) "Hide" else "Show")
              }
            }

            AnimatedVisibility(
              visible = showHistory,
              enter = PocketMotionSpecs.panelEnter(reducedMotion),
              exit = PocketMotionSpecs.panelExit(reducedMotion),
            ) {
              if (transactions.isEmpty()) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.History,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.size(18.dp),
                  )
                  Text(
                    text = "No reward transactions yet. Verified rewards appear here.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                  transactions.take(12).forEach { tx ->
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                      ) {
                        Icon(
                          imageVector = Icons.Rounded.Verified,
                          contentDescription = null,
                          tint = EmeraldSuccess,
                          modifier = Modifier.size(16.dp),
                        )
                        Text(
                          text = tx.rewardTitle,
                          style = MaterialTheme.typography.bodySmall,
                          fontWeight = FontWeight.Medium,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                        )
                      }
                      Spacer(Modifier.width(8.dp))
                      Surface(
                        shape = RoundedCornerShape(identity.badgeRadius),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f),
                      ) {
                        Text(
                          text = "+${tx.deltaAmount}",
                          style = PocketNumericTextStyle.copy(
                            fontSize = MaterialTheme.typography.labelSmall.fontSize,
                          ),
                          color = MaterialTheme.colorScheme.onPrimaryContainer,
                          modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                      }
                    }
                  }
                }
              }
            }
          }
        }
        }
      }

      item { Spacer(Modifier.height(14.dp)) }
    }
  }
}

@Composable
private fun RewardsDashboardHeroCard(
  ocrCredits: Int,
  conversionCredits: Int,
  documentCredits: Int,
  passHoursRemaining: Long,
  isPassActive: Boolean,
  isUnlimitedFree: Boolean,
  isOnline: Boolean,
  adLoadState: AdLoadState,
  adReady: Boolean,
  unlockedThemeCount: Int,
  unlockedFontCount: Int,
  activeThemeName: String,
  activeFontName: String,
  onRetryLoadAd: () -> Unit,
) {
  val identity = LocalPocketThemeIdentity.current
  val glowColor = identity.glowColor

  Surface(
    shape = identity.cardShape,
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    tonalElevation = 4.dp,
    border = BorderStroke(1.2.dp, identity.accentRimColor.copy(alpha = 0.75f)),
    modifier =
      Modifier.fillMaxWidth()
        .animateContentSize(spring(stiffness = Spring.StiffnessMediumLow))
        .testTag("rewards_balance_hero_card"),
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .drawBehind {
            drawCircle(
              brush =
                Brush.radialGradient(
                  colors = listOf(glowColor.copy(alpha = identity.glowAlpha.coerceAtLeast(0.14f)), Color.Transparent),
                  center = Offset(size.width * 0.92f, size.height * 0.08f),
                  radius = size.maxDimension * 0.55f,
                ),
              center = Offset(size.width * 0.92f, size.height * 0.08f),
              radius = size.maxDimension * 0.55f,
            )
          }
          .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.weight(1f),
        ) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(42.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = Icons.Rounded.WorkspacePremium,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(22.dp),
              )
            }
          }
          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = "Current Rewards",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = "$activeThemeName • $activeFontName",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        Surface(
          shape = RoundedCornerShape(999.dp),
          color =
            when {
              !isOnline -> MaterialTheme.colorScheme.errorContainer
              adReady -> EmeraldSuccess.copy(alpha = 0.16f)
              else -> MaterialTheme.colorScheme.surfaceVariant
            },
          border =
            BorderStroke(
              1.dp,
              when {
                !isOnline -> MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
                adReady -> EmeraldSuccess.copy(alpha = 0.45f)
                else -> MaterialTheme.colorScheme.outlineVariant
              },
            ),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
          ) {
            Box(
              modifier =
                Modifier.size(7.dp)
                  .clip(CircleShape)
                  .background(
                    when {
                      !isOnline -> MaterialTheme.colorScheme.error
                      adReady -> EmeraldSuccess
                      else -> MaterialTheme.colorScheme.primary
                    }
                  )
            )
            Text(
              text =
                when {
                  !isOnline -> "Offline"
                  adReady -> "Ad Ready"
                  adLoadState is AdLoadState.Loading -> "Loading Ad"
                  else -> "Ad Standby"
                },
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.SemiBold,
              color =
                when {
                  !isOnline -> MaterialTheme.colorScheme.onErrorContainer
                  adReady -> EmeraldSuccess
                  else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
          }
        }
      }

      // 2x2 Current Rewards KPI Dashboard Tiles
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          HeroRewardStatCard(
            icon = Icons.Rounded.DocumentScanner,
            label = "Batch OCR",
            value = "$ocrCredits",
            unit = "credits",
            highlightBadge = if (isUnlimitedFree && ocrCredits == 0) "Open" else null,
            modifier = Modifier.weight(1f),
          )
          HeroRewardStatCard(
            icon = Icons.Rounded.FolderCopy,
            label = "Batch Convert",
            value = "$conversionCredits",
            unit = "credits",
            highlightBadge = if (isUnlimitedFree && conversionCredits == 0) "Open" else null,
            modifier = Modifier.weight(1f),
          )
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          HeroRewardStatCard(
            icon = Icons.Rounded.Layers,
            label = "Batch Process",
            value = "$documentCredits",
            unit = "credits",
            highlightBadge = if (isUnlimitedFree && documentCredits == 0) "Open" else null,
            modifier = Modifier.weight(1f),
          )
          HeroRewardStatCard(
            icon = Icons.Rounded.Schedule,
            label = "24h Pro Pass",
            value = if (isPassActive) "${passHoursRemaining}h" else if (isUnlimitedFree) "Open" else "0h",
            unit = if (isPassActive) "active" else if (isUnlimitedFree) "launch" else "locked",
            highlightBadge = "$unlockedThemeCount/${SketchColorTheme.entries.size} Themes • $unlockedFontCount Fonts",
            modifier = Modifier.weight(1f),
          )
        }
      }

      if (!isOnline) {
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(12.dp))
              .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f))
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
            text = "Offline: core PDF tools work free offline; connect to internet to watch ads.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onErrorContainer,
          )
        }
      } else if (!adReady) {
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(12.dp))
              .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
              .padding(horizontal = 12.dp, vertical = 6.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text =
              if (adLoadState is AdLoadState.Loading) "Preparing rewarded video in background…"
              else "Rewarded video preloading on demand",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
          )
          TextButton(
            onClick = onRetryLoadAd,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
          ) {
            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Retry")
          }
        }
      }
    }
  }
}

@Composable
private fun HeroRewardStatCard(
  icon: ImageVector,
  label: String,
  value: String,
  unit: String,
  highlightBadge: String? = null,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.50f)),
    modifier = modifier,
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
        modifier = Modifier.size(34.dp),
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
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(
          text = label,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Row(
          verticalAlignment = Alignment.Bottom,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Text(
            text = value,
            style = PocketNumericTextStyle.copy(
              fontSize = MaterialTheme.typography.titleMedium.fontSize,
              fontWeight = FontWeight.Bold,
            ),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
          )
          Text(
            text = unit,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        if (!highlightBadge.isNullOrBlank()) {
          Text(
            text = highlightBadge,
            style = MaterialTheme.typography.labelSmall,
            color = EmeraldSuccess,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}

@Composable
private fun BatchActivationDashboardCard(
  rewardType: RewardType,
  balances: RewardBalances,
  isUnlimitedFree: Boolean,
  isOnline: Boolean,
  adLoadState: AdLoadState,
  adDisplayState: AdDisplayState,
  isRecentlyTapped: Boolean,
  reducedMotion: Boolean,
  onWatchAd: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val identity = LocalPocketThemeIdentity.current
  val icon =
    when (rewardType) {
      RewardType.BATCH_OCR -> Icons.Rounded.DocumentScanner
      RewardType.BATCH_CONVERSION -> Icons.Rounded.FolderCopy
      RewardType.BATCH_DOCUMENT -> Icons.Rounded.Layers
      RewardType.ADVANCED_BATCH_PASS -> Icons.Rounded.AutoAwesome
    }

  val targetMax = if (rewardType == RewardType.ADVANCED_BATCH_PASS) 24 else 10
  val currentUnits =
    when (rewardType) {
      RewardType.BATCH_OCR -> balances.batchOcrCredits
      RewardType.BATCH_CONVERSION -> balances.batchConversionCredits
      RewardType.BATCH_DOCUMENT -> balances.batchDocumentCredits
      RewardType.ADVANCED_BATCH_PASS -> balances.remainingPassHours().toInt()
    }
  val isActivated = currentUnits > 0
  val targetFraction = (currentUnits.toFloat() / targetMax.toFloat()).coerceIn(0f, 1f)
  val animatedFraction by
    animateFloatAsState(
      targetValue = targetFraction,
      animationSpec = tween(durationMillis = PocketMotionSpecs.duration(420, reducedMotion)),
      label = "batch_activation_progress_${rewardType.id}",
    )

  val isShowingAdForThis =
    adDisplayState is AdDisplayState.Showing && adDisplayState.rewardType == rewardType
  val isJustGrantedThis =
    adDisplayState is AdDisplayState.RewardGranted && adDisplayState.rewardType == rewardType
  val watchButtonActionState =
    when {
      isJustGrantedThis -> AnimatedActionState.SUCCESS
      isShowingAdForThis || isRecentlyTapped -> AnimatedActionState.LOADING
      else -> AnimatedActionState.IDLE
    }

  val cardBorderColor by
    animateColorAsState(
      targetValue =
        when {
          isJustGrantedThis -> EmeraldSuccess
          isRecentlyTapped || isShowingAdForThis -> MaterialTheme.colorScheme.primary
          isActivated -> MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
          else -> identity.accentRimColor.copy(alpha = 0.55f)
        },
      animationSpec = tween(PocketMotionSpecs.duration(180, reducedMotion)),
      label = "batch_card_border_${rewardType.id}",
    )

  Surface(
    shape = identity.cardShape,
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    tonalElevation = if (isActivated) 3.dp else 1.5.dp,
    border = BorderStroke(if (isActivated || isRecentlyTapped) 1.5.dp else 1.dp, cardBorderColor),
    modifier = modifier.testTag("rc_earn_card_${rewardType.id}"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // Card Header: Icon + Title + Activation Pill
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color =
            if (isActivated) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
          modifier = Modifier.size(42.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = icon,
              contentDescription = null,
              tint =
                if (isActivated) MaterialTheme.colorScheme.onPrimaryContainer
                else MaterialTheme.colorScheme.onSecondaryContainer,
              modifier = Modifier.size(21.dp),
            )
          }
        }

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = rewardType.shortLabel,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = rewardType.title,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        Surface(
          shape = RoundedCornerShape(999.dp),
          color =
            when {
              isActivated -> EmeraldSuccess.copy(alpha = 0.16f)
              isUnlimitedFree -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f)
              else -> MaterialTheme.colorScheme.surfaceVariant
            },
        ) {
          Text(
            text =
              when {
                isActivated -> "Active"
                isUnlimitedFree -> "Open Now"
                else -> "Inactive"
              },
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color =
              when {
                isActivated -> EmeraldSuccess
                isUnlimitedFree -> MaterialTheme.colorScheme.onPrimaryContainer
                else -> MaterialTheme.colorScheme.onSurfaceVariant
              },
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
          )
        }
      }

      Text(
        text = rewardType.description,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )

      // Batch Tool Activation Progress Gauge
      Column(
        modifier = Modifier.fillMaxWidth().testTag("rc_batch_progress_${rewardType.id}"),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text =
              if (rewardType == RewardType.ADVANCED_BATCH_PASS) "Pass Activation"
              else "Batch Activation Charge",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Medium,
          )
          Text(
            text =
              if (rewardType == RewardType.ADVANCED_BATCH_PASS) {
                "$currentUnits / ${targetMax}h"
              } else {
                "$currentUnits / $targetMax credits"
              },
            style = PocketNumericTextStyle.copy(
              fontSize = MaterialTheme.typography.labelSmall.fontSize,
              fontWeight = FontWeight.Bold,
            ),
            color = if (isActivated) EmeraldSuccess else MaterialTheme.colorScheme.primary,
          )
        }

        Box(
          modifier =
            Modifier.fillMaxWidth()
              .height(8.dp)
              .clip(RoundedCornerShape(999.dp))
              .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
          Box(
            modifier =
              Modifier.fillMaxWidth(fraction = animatedFraction.coerceAtLeast(if (isUnlimitedFree) 0.14f else 0.04f))
                .fillMaxHeight()
                .clip(RoundedCornerShape(999.dp))
                .background(
                  Brush.horizontalGradient(
                    colors =
                      if (isActivated) {
                        listOf(EmeraldSuccess, MaterialTheme.colorScheme.secondary)
                      } else {
                        listOf(
                          MaterialTheme.colorScheme.primary,
                          MaterialTheme.colorScheme.secondary,
                        )
                      }
                  )
                )
          )
        }
      }

      // Footer: Reward Grant Badge + Interactive Watch Ad Button with Visual Feedback
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Surface(
            shape = RoundedCornerShape(identity.badgeRadius),
            color = identity.badgeHighlightColor,
          ) {
            Text(
              text = "+${rewardType.unlockAmount} ${rewardType.unitLabel}",
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              color = identity.onBadgeHighlightColor,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            )
          }
          Text(
            text =
              when {
                !isOnline -> "Internet required"
                adLoadState is AdLoadState.Ready -> "Video ready"
                adLoadState is AdLoadState.Loading -> "Preloading video…"
                else -> "Tap to claim"
              },
            style = MaterialTheme.typography.labelSmall,
            color =
              when {
                !isOnline -> MaterialTheme.colorScheme.error
                adLoadState is AdLoadState.Ready -> EmeraldSuccess
                else -> MaterialTheme.colorScheme.onSurfaceVariant
              },
          )
        }

        PocketActionButton(
          enabled = isOnline,
          onClick = onWatchAd,
          text = if (isOnline) "Watch Ad" else "Offline",
          loadingText = "Opening…",
          successText = "Granted!",
          actionState = watchButtonActionState,
          idleIcon = if (isOnline) Icons.Rounded.PlayCircle else Icons.Rounded.WifiOff,
          colors =
            if (isJustGrantedThis) {
              ButtonDefaults.buttonColors(
                containerColor = EmeraldSuccess,
                contentColor = Color.White,
              )
            } else {
              ButtonDefaults.buttonColors()
            },
          modifier = Modifier.testTag("rc_watch_ad_button_${rewardType.id}"),
        )
      }
    }
  }
}

@Composable
private fun OnlineQuotaDashboardRow(
  quota: FeatureQuotaSnapshot,
  icon: ImageVector,
  isUnlimitedFree: Boolean,
  reducedMotion: Boolean,
) {
  Column(
    modifier =
      Modifier.fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 12.dp)
        .testTag("rc_daily_usage_${quota.feature.id}"),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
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
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(
          text = quota.feature.displayName,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = quota.feature.subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Surface(
        shape = RoundedCornerShape(999.dp),
        color =
          if (isUnlimitedFree || quota.freeRemainingToday > 0) EmeraldSuccess.copy(alpha = 0.14f)
          else MaterialTheme.colorScheme.errorContainer,
      ) {
        Text(
          text = if (isUnlimitedFree) "Open" else "${quota.freeRemainingToday}/${quota.dailyLimit}",
          style = MaterialTheme.typography.labelSmall,
          fontWeight = FontWeight.Bold,
          color =
            if (isUnlimitedFree || quota.freeRemainingToday > 0) EmeraldSuccess
            else MaterialTheme.colorScheme.onErrorContainer,
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
      }
    }

    val animatedProgress by
      animateFloatAsState(
        targetValue =
          if (isUnlimitedFree) 1f
          else (quota.freeRemainingToday.toFloat() / quota.dailyLimit.toFloat()).coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = PocketMotionSpecs.duration(340, reducedMotion)),
        label = "quota_progress_${quota.feature.id}",
      )
    LinearProgressIndicator(
      progress = { animatedProgress },
      modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(4.dp)),
    )
    if (!isUnlimitedFree) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = quota.nextResetLabel,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
          text = "Saved: ${quota.savedCredits}",
          style = MaterialTheme.typography.labelSmall,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.primary,
        )
      }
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
                  drawRect(
                    color = theme.previewPrimary,
                    topLeft = Offset.Zero,
                    size = androidx.compose.ui.geometry.Size(size.width * 0.28f, 4.dp.toPx()),
                  )
                  drawCircle(
                    color = theme.previewTertiary,
                    radius = 12.dp.toPx(),
                    center = Offset(size.width * 0.88f, size.height * 0.25f),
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
                  drawLine(
                    color = theme.previewPrimary.copy(alpha = 0.35f),
                    start = Offset(12.dp.toPx(), 0f),
                    end = Offset(12.dp.toPx(), size.height),
                    strokeWidth = 1.dp.toPx(),
                  )
                }
                SketchColorTheme.NOCTURNE_GOUACHE -> {
                  drawRoundRect(
                    color = theme.previewPrimary.copy(alpha = 0.45f),
                    topLeft = Offset(4.dp.toPx(), 4.dp.toPx()),
                    size = androidx.compose.ui.geometry.Size(size.width - 8.dp.toPx(), size.height - 8.dp.toPx()),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx()),
                  )
                }
                SketchColorTheme.CYANOTYPE_STUDIO -> {
                  val step = 12.dp.toPx()
                  val lineCol = theme.previewPrimary.copy(alpha = 0.18f)
                  var gx = step
                  while (gx < size.width) {
                    drawLine(lineCol, Offset(gx, 0f), Offset(gx, size.height), strokeWidth = 0.6.dp.toPx())
                    gx += step
                  }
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
                modifier =
                  Modifier.size(9.dp)
                    .clip(CircleShape)
                    .background(theme.previewSecondary)
              )
              Box(
                modifier =
                  Modifier.size(9.dp)
                    .clip(CircleShape)
                    .background(theme.previewTertiary)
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
  isUnlocked: Boolean,
  isActive: Boolean,
  isOnline: Boolean,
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
        .clickable(enabled = isUnlocked || isOnline, onClick = onClick)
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

    AnimatedContent(
      targetState = Pair(isUnlocked, isActive),
      transitionSpec = { PocketMotionSpecs.contentSwapTransform(reducedMotion) },
      label = "rc_font_action_${font.id}",
    ) { (unlockedState, activeState) ->
      if (unlockedState) {
        PocketTonalActionButton(
          enabled = !activeState,
          onClick = onClick,
          text = if (activeState) "Active" else "Apply",
          idleIcon = Icons.Rounded.CheckCircle,
          modifier = Modifier.testTag("rc_font_action_${font.id}"),
        )
      } else {
        PocketOutlinedActionButton(
          enabled = isOnline,
          onClick = onClick,
          text = "Unlock",
          idleIcon = Icons.Rounded.Lock,
          modifier = Modifier.testTag("rc_font_action_${font.id}"),
        )
      }
    }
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
