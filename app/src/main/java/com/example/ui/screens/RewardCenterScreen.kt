package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.FolderCopy
import androidx.compose.material.icons.filled.FontDownload
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ads.AdLoadState
import com.example.ads.ConsentStatusSummary
import com.example.ads.ConsentUiState
import com.example.ads.FeatureQuotaSnapshot
import com.example.ads.RewardBalances
import com.example.ads.RewardType
import com.example.data.RewardTransactionEntity
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.AppFontStyle
import com.example.perf.PocketDateFormatters
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.PocketActionButton
import com.example.ui.theme.PocketOutlinedActionButton
import com.example.ui.theme.PocketTonalActionButton
import com.example.ui.theme.LogoCrimson
import com.example.ui.theme.SketchCard
import com.example.ui.theme.SketchColorTheme
import com.example.ui.theme.SketchStickerBadge

@Composable
fun RewardCenterScreen(
  balances: RewardBalances,
  transactions: List<RewardTransactionEntity>,
  adLoadState: AdLoadState,
  consentState: ConsentUiState,
  onRequestUnlock: (RewardType) -> Unit,
  onRetryLoadAd: () -> Unit,
  onOpenPrivacyDisclosure: () -> Unit,
  onManageConsent: () -> Unit,
  isOnline: Boolean = true,
  activeTheme: SketchColorTheme = SketchColorTheme.SUMI_INK,
  unlockedThemes: Set<String> = setOf(SketchColorTheme.SUMI_INK.id),
  activeFont: AppFontStyle = AppFontStyle.SKETCH_HAND,
  unlockedFonts: Set<String> = setOf(AppFontStyle.SKETCH_HAND.id),
  onSelectOrUnlockTheme: (SketchColorTheme) -> Unit = {},
  onSelectOrUnlockFont: (AppFontStyle) -> Unit = {},
  dailyQuotas: List<FeatureQuotaSnapshot> = emptyList(),
) {
  var showHistoryExpanded by remember { mutableStateOf(true) }

  Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 680.dp).testTag("reward_center_list"),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // 1. Hand-drawn Hero Header
      item {
        RewardCenterHeroBanner(isOnline = isOnline)
      }

      // 2. Strict Offline Claim Block Banner
      if (!isOnline) {
        item {
          OfflineClaimBlockedCard()
        }
      }

      // 3. Current Allowance Strip
      item {
        AllowanceSummaryCard(balances = balances)
      }

      // 3b. Independent Daily Free Usage (10 free uses/day per online feature)
      if (dailyQuotas.isNotEmpty()) {
        item {
          SectionHeader(
            icon = Icons.Filled.Verified,
            title = "Daily Free Usage (10/day each)",
            subtitle = "Each online AI feature has its own independent 10 free daily uses. Earned credits never expire.",
          )
        }
        items(dailyQuotas, key = { "quota_${it.feature.id}" }) { quota ->
          SketchCard(
            seed = quota.feature.ordinal * 19 + 7,
            modifier = Modifier.fillMaxWidth().testTag("daily_quota_card_${quota.feature.id}"),
            containerColor = MaterialTheme.colorScheme.surface,
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = quota.feature.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                  )
                  Text(
                    text = quota.feature.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                SketchStickerBadge(
                  containerColor =
                    if (quota.freeRemainingToday > 0) MaterialTheme.colorScheme.secondaryContainer
                    else MaterialTheme.colorScheme.errorContainer,
                ) {
                  Text(
                    text = "${quota.freeRemainingToday}/${quota.dailyLimit} free",
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                  )
                }
              }
              androidx.compose.material3.LinearProgressIndicator(
                progress = { (quota.freeRemainingToday.toFloat() / quota.dailyLimit.toFloat()).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth(),
              )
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
                  text = "Saved credits: ${quota.savedCredits} (never expire)",
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.SemiBold,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
            }
          }
        }
      }

      // 3c. How Rewards Work Transparency Card
      item {
        SketchCard(
          seed = 93,
          modifier = Modifier.fillMaxWidth(),
          containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Text(
              text = "How Pocket PDF Rewards Work",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = "• Every online AI feature includes 10 separate free uses per day.\n• Watching rewarded ads is 100% optional — no forced or automatic ads.\n• Earned credits never expire and carry over across sessions.\n• Unlocked Themes & Fonts stay permanently available.\n• All offline PDF tools remain completely free without ads.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      // 4. Ad Readiness & Non-Blocking Status Banner
      item {
        AdStatusBanner(
          adLoadState = adLoadState,
          isOnline = isOnline,
          onRetryLoadAd = onRetryLoadAd,
        )
      }

      // 5. Sketchbook Themes Section (Unlock via Ad when Online)
      item {
        SectionHeader(
          icon = Icons.Filled.Palette,
          title = "Sketchbook Color Themes",
          subtitle = "Watch an ad while online to permanently unlock palettes for light & dark mode.",
        )
      }

      items(SketchColorTheme.entries, key = { "theme_${it.id}" }) { theme ->
        val unlocked = theme.isFreeDefault || theme.id in unlockedThemes
        val active = theme == activeTheme
        ThemeRewardCard(
          theme = theme,
          isUnlocked = unlocked,
          isActive = active,
          isOnline = isOnline,
          onActionClick = { onSelectOrUnlockTheme(theme) },
        )
      }

      // 6. Hand-Drawn & Studio Fonts Section (Unlock via Ad when Online)
      item {
        SectionHeader(
          icon = Icons.Filled.FontDownload,
          title = "Handwritten & Studio Fonts",
          subtitle = "Unlock authentic pen, brush, and typewriter typography across your workspace.",
        )
      }

      items(AppFontStyle.entries, key = { "font_${it.id}" }) { font ->
        val unlocked = font.isFreeDefault || font.id in unlockedFonts
        val active = font == activeFont
        FontRewardCard(
          font = font,
          isUnlocked = unlocked,
          isActive = active,
          isOnline = isOnline,
          onActionClick = { onSelectOrUnlockFont(font) },
        )
      }

      // 7. Batch Processing Allowances Section
      item {
        SectionHeader(
          icon = Icons.Filled.AutoAwesome,
          title = "Batch Workflow Credits",
          subtitle = "Claim extra batch credits while online. All core PDF tools remain free offline.",
        )
      }

      items(RewardType.entries, key = { it.id }) { rewardType ->
        RewardOfferCard(
          rewardType = rewardType,
          currentBalanceText = balances.allowanceText(rewardType),
          adReady = adLoadState is AdLoadState.Ready,
          isOnline = isOnline,
          onUnlockClick = { onRequestUnlock(rewardType) },
        )
      }

      // 8. Reward History Section
      item {
        SketchCard(
          seed = 61,
          modifier =
            Modifier.fillMaxWidth()
              .animateContentSize(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)),
          containerColor = MaterialTheme.colorScheme.surface,
        ) {
          Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(
                  Icons.Filled.History,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                  text = "Reward History (${transactions.size})",
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.SemiBold,
                )
              }
              TextButton(
                onClick = { showHistoryExpanded = !showHistoryExpanded },
                modifier = Modifier.testTag("toggle_reward_history_button"),
              ) {
                Text(if (showHistoryExpanded) "Hide" else "Show")
              }
            }

            AnimatedVisibility(
              visible = showHistoryExpanded,
              enter = fadeIn(),
              exit = fadeOut(),
            ) {
              if (transactions.isEmpty()) {
                Text(
                  text =
                    "No rewarded transactions yet. Verified theme, font & credit unlocks appear here.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.padding(top = 8.dp),
                )
              } else {
                Column(
                  modifier = Modifier.padding(top = 10.dp),
                  verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  transactions.take(20).forEach { tx ->
                    RewardTransactionRow(tx = tx)
                  }
                }
              }
            }
          }
        }
      }

      // 9. Consent, Privacy & Compliance Card
      item {
        PrivacyAndConsentCard(
          consentState = consentState,
          onOpenPrivacyDisclosure = onOpenPrivacyDisclosure,
          onManageConsent = onManageConsent,
        )
      }
    }
  }
}

@Composable
private fun SectionHeader(icon: ImageVector, title: String, subtitle: String) {
  Row(
    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun OfflineClaimBlockedCard() {
  SketchCard(
    seed = 19,
    modifier = Modifier.fillMaxWidth().testTag("offline_claim_blocked_banner"),
    containerColor = MaterialTheme.colorScheme.errorContainer,
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Icon(
        Icons.Filled.WifiOff,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.error,
        modifier = Modifier.size(24.dp),
      )
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = "Offline — Reward Claiming Disabled",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onErrorContainer,
        )
        Text(
          text =
            "New themes, fonts, and credits can only be claimed while connected to the internet. Already unlocked styles and all PDF tools work 100% offline.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onErrorContainer,
        )
      }
    }
  }
}

@Composable
private fun ThemeRewardCard(
  theme: SketchColorTheme,
  isUnlocked: Boolean,
  isActive: Boolean,
  isOnline: Boolean,
  onActionClick: () -> Unit,
) {
  SketchCard(
    seed = theme.id.hashCode(),
    modifier = Modifier.fillMaxWidth().testTag("theme_reward_card_${theme.id}"),
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        // Palette color swatch trio
        Row(horizontalArrangement = Arrangement.spacedBy((-6).dp)) {
          Box(
            modifier =
              Modifier.size(28.dp)
                .clip(CircleShape)
                .background(theme.previewPrimary)
                .border(1.5.dp, MaterialTheme.colorScheme.outline, CircleShape)
          )
          Box(
            modifier =
              Modifier.size(28.dp)
                .clip(CircleShape)
                .background(theme.previewSecondary)
                .border(1.5.dp, MaterialTheme.colorScheme.outline, CircleShape)
          )
          Box(
            modifier =
              Modifier.size(28.dp)
                .clip(CircleShape)
                .background(theme.previewPaper)
                .border(1.5.dp, MaterialTheme.colorScheme.outline, CircleShape)
          )
        }

        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = theme.displayName,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
          )
          Text(
            text = theme.subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        SketchStickerBadge(
          containerColor =
            when {
              isActive -> MaterialTheme.colorScheme.primaryContainer
              isUnlocked -> MaterialTheme.colorScheme.secondaryContainer
              else -> MaterialTheme.colorScheme.surfaceVariant
            },
          tiltDegrees = -1.2f,
          seed = theme.id.hashCode() + 3,
        ) {
          Text(
            text =
              when {
                isActive -> "Active Theme"
                theme.isFreeDefault -> "Free Default"
                isUnlocked -> "Unlocked"
                else -> "Ad Unlock"
              },
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
          )
        }

        when {
          isActive -> {
            PocketOutlinedActionButton(
              onClick = {},
              enabled = false,
              text = "Active",
              idleIcon = Icons.Filled.Check,
              modifier = Modifier.testTag("theme_action_button_${theme.id}"),
            )
          }
          isUnlocked -> {
            PocketTonalActionButton(
              onClick = onActionClick,
              text = "Apply Theme",
              idleIcon = Icons.Filled.Check,
              modifier = Modifier.testTag("theme_action_button_${theme.id}"),
            )
          }
          else -> {
            PocketActionButton(
              onClick = onActionClick,
              enabled = isOnline,
              text = if (isOnline) "Watch Ad to Unlock" else "Online Required",
              idleIcon = if (isOnline) Icons.Filled.PlayCircle else Icons.Filled.Lock,
              modifier = Modifier.testTag("theme_action_button_${theme.id}"),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun FontRewardCard(
  font: AppFontStyle,
  isUnlocked: Boolean,
  isActive: Boolean,
  isOnline: Boolean,
  onActionClick: () -> Unit,
) {
  SketchCard(
    seed = font.id.hashCode(),
    modifier = Modifier.fillMaxWidth().testTag("font_reward_card_${font.id}"),
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text(
        text = font.displayName,
        style = MaterialTheme.typography.titleMedium.copy(fontFamily = font.displayFamily),
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
      )
      Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.outlineVariant),
      ) {
        Text(
          text = font.sampleText,
          style = MaterialTheme.typography.bodyLarge.copy(fontFamily = font.bodyFamily),
          modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        )
      }
      Text(
        text = font.description,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        SketchStickerBadge(
          containerColor =
            when {
              isActive -> MaterialTheme.colorScheme.primaryContainer
              isUnlocked -> MaterialTheme.colorScheme.secondaryContainer
              else -> MaterialTheme.colorScheme.surfaceVariant
            },
          tiltDegrees = -1.2f,
          seed = font.id.hashCode() + 5,
        ) {
          Text(
            text =
              when {
                isActive -> "Active Font"
                font.isFreeDefault -> "Free Default"
                isUnlocked -> "Unlocked"
                else -> "Ad Unlock"
              },
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
          )
        }

        when {
          isActive -> {
            PocketOutlinedActionButton(
              onClick = {},
              enabled = false,
              text = "Active",
              idleIcon = Icons.Filled.Check,
              modifier = Modifier.testTag("font_action_button_${font.id}"),
            )
          }
          isUnlocked -> {
            PocketTonalActionButton(
              onClick = onActionClick,
              text = "Apply Font",
              idleIcon = Icons.Filled.Check,
              modifier = Modifier.testTag("font_action_button_${font.id}"),
            )
          }
          else -> {
            PocketActionButton(
              onClick = onActionClick,
              enabled = isOnline,
              text = if (isOnline) "Watch Ad to Unlock" else "Online Required",
              idleIcon = if (isOnline) Icons.Filled.PlayCircle else Icons.Filled.Lock,
              modifier = Modifier.testTag("font_action_button_${font.id}"),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun RewardCenterHeroBanner(isOnline: Boolean) {
  val accent = MaterialTheme.colorScheme.primary
  val onAccent = MaterialTheme.colorScheme.onPrimary
  SketchCard(
    seed = 13,
    modifier = Modifier.fillMaxWidth(),
    containerColor = accent,
    contentColor = onAccent,
  ) {
    Box(modifier = Modifier.fillMaxWidth().height(172.dp).clip(MaterialTheme.shapes.medium)) {
      Image(
        painter = painterResource(id = R.drawable.img_reward_center_banner_1794581641131),
        contentDescription = "Reward Center Banner",
        modifier = Modifier.fillMaxSize(),
        contentScale = ContentScale.Crop,
      )
      Box(
        modifier =
          Modifier.fillMaxSize()
            .background(
              Brush.linearGradient(
                colors =
                  listOf(
                    accent.copy(alpha = 0.92f),
                    accent.copy(alpha = 0.80f),
                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.72f),
                  )
              )
            )
      )
      Column(
        modifier = Modifier.fillMaxSize().padding(18.dp),
        verticalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          SketchStickerBadge(
            containerColor = MaterialTheme.colorScheme.surface,
            strokeColor = MaterialTheme.colorScheme.outline,
            seed = 31,
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                Icons.Filled.Shield,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(14.dp),
              )
              Text(
                text = "REWARDS",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
              )
            }
          }
          Text(
            text = "Themes • Fonts • Batch",
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.94f),
          )
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            text = "Pocket PDF Reward Center",
            style = MaterialTheme.typography.headlineSmall,
            color = Color.White,
            fontWeight = FontWeight.Bold,
          )
          Text(
            text =
              "Watch an ad online to unlock custom themes, handwritten fonts & batch allowances. Core PDF tools stay 100% offline.",
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.94f),
          )
        }
      }
    }
  }
}

@Composable
private fun AllowanceSummaryCard(balances: RewardBalances) {
  SketchCard(
    seed = 29,
    modifier = Modifier.fillMaxWidth(),
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text(
        text = "Your Unlocked Allowances",
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
      )
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        AllowanceStatPill(
          label = "OCR",
          value = "${balances.batchOcrCredits}",
          modifier = Modifier.weight(1f),
        )
        AllowanceStatPill(
          label = "Convert",
          value = "${balances.batchConversionCredits}",
          modifier = Modifier.weight(1f),
        )
        AllowanceStatPill(
          label = "Batch",
          value = "${balances.batchDocumentCredits}",
          modifier = Modifier.weight(1f),
        )
        AllowanceStatPill(
          label = "24h Pass",
          value =
            if (balances.isAdvancedPassActive()) "${balances.remainingPassHours()}h" else "Off",
          modifier = Modifier.weight(1f),
        )
      }
    }
  }
}

@Composable
private fun AllowanceStatPill(label: String, value: String, modifier: Modifier = Modifier) {
  Surface(
    modifier = modifier,
    shape = MaterialTheme.shapes.small,
    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
    border = BorderStroke(1.4.dp, MaterialTheme.colorScheme.outline),
  ) {
    Column(
      modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      Text(
        text = value,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onPrimaryContainer,
      )
    }
  }
}

@Composable
private fun AdStatusBanner(
  adLoadState: AdLoadState,
  isOnline: Boolean,
  onRetryLoadAd: () -> Unit,
) {
  val (icon, tint, title, subtitle, showRetry) =
    if (!isOnline) {
      StatusTuple(
        Icons.Filled.WifiOff,
        MaterialTheme.colorScheme.error,
        "Offline Mode Active",
        "Connect to Wi-Fi or mobile data to load ads and claim rewards.",
        false,
      )
    } else {
      when (adLoadState) {
        is AdLoadState.Ready ->
          StatusTuple(
            Icons.Filled.CheckCircle,
            EmeraldSuccess,
            "Rewarded Ad Ready",
            "Live AdMob rewarded video preloaded and ready to claim unlocks.",
            false,
          )
        is AdLoadState.Loading ->
          StatusTuple(
            Icons.Filled.Refresh,
            MaterialTheme.colorScheme.primary,
            "Loading Advertisement...",
            "Preparing AdMob rewarded video in the background.",
            false,
          )
        is AdLoadState.Unavailable ->
          StatusTuple(
            Icons.Filled.Info,
            AmberWarning,
            "Advertisement Unavailable",
            adLoadState.reason,
            true,
          )
        is AdLoadState.FailedToLoad ->
          StatusTuple(
            if (adLoadState.isNetworkUnavailable) Icons.Filled.WifiOff else Icons.Filled.WarningAmber,
            AmberWarning,
            if (adLoadState.isNetworkUnavailable) "Network Unavailable" else "Ad Failed to Load",
            adLoadState.message,
            true,
          )
        is AdLoadState.ConsentPending ->
          StatusTuple(
            Icons.Filled.PrivacyTip,
            MaterialTheme.colorScheme.primary,
            "Consent Check Required",
            "Complete privacy consent before requesting ads. PDF tools remain offline-ready.",
            true,
          )
        is AdLoadState.ConfigInvalid ->
          StatusTuple(
            Icons.Filled.WarningAmber,
            MaterialTheme.colorScheme.error,
            "Ad Configuration Safety Block",
            adLoadState.reason,
            false,
          )
        is AdLoadState.Idle ->
          StatusTuple(
            Icons.Filled.Info,
            MaterialTheme.colorScheme.primary,
            "Ad Preloading",
            "Tap Retry to load the next rewarded video.",
            true,
          )
      }
    }

  SketchCard(
    seed = 43,
    modifier = Modifier.fillMaxWidth().testTag("ad_status_banner"),
    containerColor = MaterialTheme.colorScheme.surfaceVariant,
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      if (isOnline && adLoadState is AdLoadState.Loading) {
        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
      } else {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
      }
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Text(
          subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      if (showRetry) {
        PocketTonalActionButton(
          onClick = onRetryLoadAd,
          text = "Retry",
          modifier = Modifier.testTag("retry_load_ad_button"),
        )
      }
    }
  }
}

private data class StatusTuple(
  val icon: ImageVector,
  val tint: Color,
  val title: String,
  val subtitle: String,
  val showRetry: Boolean,
)

@Composable
private fun RewardOfferCard(
  rewardType: RewardType,
  currentBalanceText: String,
  adReady: Boolean,
  isOnline: Boolean,
  onUnlockClick: () -> Unit,
) {
  val icon =
    when (rewardType) {
      RewardType.BATCH_OCR -> Icons.Filled.DocumentScanner
      RewardType.BATCH_CONVERSION -> Icons.Filled.FolderCopy
      RewardType.BATCH_DOCUMENT -> Icons.Filled.Layers
      RewardType.ADVANCED_BATCH_PASS -> Icons.Filled.AutoAwesome
    }

  SketchCard(
    seed = rewardType.id.hashCode(),
    modifier = Modifier.fillMaxWidth().testTag("reward_card_${rewardType.id}"),
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Surface(
          shape = MaterialTheme.shapes.small,
          color = MaterialTheme.colorScheme.primaryContainer,
          border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
          modifier = Modifier.size(44.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
          }
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = rewardType.title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
          )
          Text(
            text = "Current: $currentBalanceText",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
          )
        }
      }

      Text(
        text = rewardType.description,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        SketchStickerBadge(
          containerColor = MaterialTheme.colorScheme.secondaryContainer,
          tiltDegrees = -1.5f,
          seed = rewardType.id.hashCode() + 9,
        ) {
          Text(
            text = "+${rewardType.unlockAmount} ${rewardType.unitLabel}",
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            fontWeight = FontWeight.SemiBold,
          )
        }

        PocketActionButton(
          onClick = onUnlockClick,
          enabled = isOnline,
          text =
            when {
              !isOnline -> "Online Required"
              adReady -> "Watch Ad to Unlock"
              else -> "Unlock via Ad"
            },
          idleIcon = if (isOnline) Icons.Filled.PlayCircle else Icons.Filled.Lock,
          modifier = Modifier.testTag("unlock_reward_button_${rewardType.id}"),
        )
      }
    }
  }
}

@Composable
private fun RewardTransactionRow(tx: RewardTransactionEntity) {
  val dateStr =
    remember(tx.grantedAtEpochMs) {
      PocketDateFormatters.formatTransactionDate(tx.grantedAtEpochMs)
    }
  Surface(
    shape = MaterialTheme.shapes.small,
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
    modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Icon(
        Icons.Filled.Verified,
        contentDescription = "Verified reward",
        tint = EmeraldSuccess,
        modifier = Modifier.size(20.dp),
      )
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = tx.rewardTitle,
          style = MaterialTheme.typography.bodyMedium,
          fontWeight = FontWeight.Medium,
        )
        Text(
          text = "$dateStr • ${if (tx.isTestMode) "TEST" else "LIVE"} • ${tx.transactionId.take(8)}",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Text(
        text = "+${tx.deltaAmount}",
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = EmeraldSuccess,
      )
    }
  }
}

@Composable
private fun PrivacyAndConsentCard(
  consentState: ConsentUiState,
  onOpenPrivacyDisclosure: () -> Unit,
  onManageConsent: () -> Unit,
) {
  SketchCard(
    seed = 77,
    modifier = Modifier.fillMaxWidth(),
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          Icons.Filled.PrivacyTip,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
        )
        Text(
          text = "Privacy & UMP Ad Consent",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.SemiBold,
        )
      }
      Text(
        text =
          "PDF documents, scanned images, and OCR text stay strictly on your device and are never shared with advertising services.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text =
          "Consent status: " +
            when (consentState.status) {
              ConsentStatusSummary.OBTAINED -> "Obtained (Ads Ready)"
              ConsentStatusSummary.NOT_REQUIRED -> "Not Required in Region"
              ConsentStatusSummary.REQUIRED_PENDING -> "Required / Pending"
              ConsentStatusSummary.TEST_FALLBACK_NPA -> "Non-Personalized Ads"
              ConsentStatusSummary.CHECKING -> "Checking..."
              ConsentStatusSummary.ERROR_NON_BLOCKING -> "Offline / Non-blocking"
            },
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
      )
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        PocketOutlinedActionButton(
          onClick = onOpenPrivacyDisclosure,
          text = "Privacy Policy",
          border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
          modifier = Modifier.testTag("open_privacy_disclosure_button"),
        )
        if (consentState.isPrivacyOptionsRequired) {
          PocketTonalActionButton(
            onClick = onManageConsent,
            text = "Ad Consent",
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.testTag("manage_ad_consent_button"),
          )
        }
      }
    }
  }
}
