package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.LocalPocketThemeIdentity
import com.example.ui.theme.PocketActionButton
import com.example.ui.theme.PocketOutlinedActionButton
import com.example.ui.theme.SketchCard
import com.example.ui.theme.SketchStickerBadge
import com.example.ui.theme.rememberPrefersReducedMotion
import com.example.update.ChangelogCategory
import com.example.update.ChangelogEntry
import com.example.update.InAppUpdateUiState
import com.example.update.ReleaseChangelogRepository
import com.example.update.ReleaseNotesEntry

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WhatsNewChangelogScreen(
  onBack: () -> Unit,
  inAppUpdateState: InAppUpdateUiState = InAppUpdateUiState.Hidden,
  onStartInAppUpdate: () -> Unit = {},
  onCompleteFlexibleUpdate: () -> Unit = {},
  onCheckForUpdates: () -> Unit = {},
  initialVersionCode: Int? = null,
  releasesOverride: List<ReleaseNotesEntry>? = null,
) {
  val context = LocalContext.current
  val reducedMotion = rememberPrefersReducedMotion()
  val identity = LocalPocketThemeIdentity.current

  val releases =
    remember(context, releasesOverride) {
      releasesOverride ?: ReleaseChangelogRepository.loadReviewedReleases(context)
    }

  var selectedVersionCode by
    remember(releases, initialVersionCode) {
      mutableIntStateOf(
        releases.firstOrNull { it.versionCode == initialVersionCode }?.versionCode
          ?: releases.firstOrNull { it.versionCode == BuildConfig.VERSION_CODE }?.versionCode
          ?: releases.firstOrNull()?.versionCode
          ?: BuildConfig.VERSION_CODE
      )
    }

  val activeRelease = releases.firstOrNull { it.versionCode == selectedVersionCode } ?: releases.firstOrNull()
  var sectionsVisible by remember(selectedVersionCode) { mutableStateOf(false) }
  LaunchedEffect(selectedVersionCode) { sectionsVisible = true }

  Scaffold(
    containerColor = Color.Transparent,
    contentWindowInsets = WindowInsets.safeDrawing,
    topBar = {
      TopAppBar(
        windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top),
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
        navigationIcon = {
          IconButton(
            onClick = onBack,
            modifier = Modifier.size(48.dp).testTag("changelog_back_button"),
          ) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
          }
        },
        title = {
          Column {
            Text(
              text = "Release Notes",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = "Installed: v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        },
        actions = {
          IconButton(
            onClick = onCheckForUpdates,
            modifier = Modifier.size(48.dp).testTag("changelog_check_updates_button"),
          ) {
            Icon(Icons.Rounded.Refresh, contentDescription = "Check for updates")
          }
        },
      )
    },
  ) { innerPadding ->
    Box(
      modifier = Modifier.fillMaxSize().padding(innerPadding).consumeWindowInsets(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      LazyColumn(
        modifier = Modifier.fillMaxSize().widthIn(max = 720.dp).testTag("changelog_lazy_column"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        // Play Update Banner inside Release Notes when an update or download is ready
        if (inAppUpdateState is InAppUpdateUiState.Available ||
          inAppUpdateState is InAppUpdateUiState.DownloadedReadyToInstall ||
          inAppUpdateState is InAppUpdateUiState.StatusMessage
        ) {
          item {
            ChangelogUpdateActionCard(
              state = inAppUpdateState,
              onStartUpdate = onStartInAppUpdate,
              onRestartToInstall = onCompleteFlexibleUpdate,
              onRetryCheck = onCheckForUpdates,
            )
          }
        }

        // Version Selector Strip when multiple reviewed versions exist
        if (releases.size > 1) {
          item {
            LazyRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.fillMaxWidth().testTag("changelog_version_selector"),
            ) {
              items(releases, key = { it.versionCode }) { rel ->
                val isSelected = rel.versionCode == activeRelease?.versionCode
                val label =
                  if (rel.versionCode == BuildConfig.VERSION_CODE) "v${rel.versionName} • Current"
                  else "v${rel.versionName}"
                FilterChip(
                  selected = isSelected,
                  onClick = { selectedVersionCode = rel.versionCode },
                  label = { Text(label, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium) },
                  colors =
                    FilterChipDefaults.filterChipColors(
                      selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                      selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                  modifier = Modifier.testTag("changelog_version_chip_${rel.versionCode}"),
                )
              }
            }
          }
        }

        if (activeRelease == null) {
          item {
            SketchCard(
              seed = 91,
              containerColor = MaterialTheme.colorScheme.surface,
              modifier = Modifier.fillMaxWidth().testTag("changelog_empty_card"),
            ) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Text(
                  text = "Pocket PDF v${BuildConfig.VERSION_NAME}",
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                )
                Text(
                  text = "No reviewed release notes are bundled for this build yet. Check Google Play for update availability.",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                PocketOutlinedActionButton(
                  onClick = onCheckForUpdates,
                  text = "Check Google Play",
                  idleIcon = Icons.Rounded.SystemUpdate,
                )
              }
            }
          }
        } else {
          // Restrained Header Card
          item {
            SketchCard(
              seed = 808,
              containerColor = MaterialTheme.colorScheme.surface,
              modifier = Modifier.fillMaxWidth().testTag("changelog_header_card"),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
              ) {
                Surface(
                  shape = CircleShape,
                  color = identity.heroAccentColor,
                  border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
                  modifier = Modifier.size(50.dp),
                ) {
                  Image(
                    painter = painterResource(id = R.drawable.img_pocket_pdf_logo),
                    contentDescription = "Pocket PDF",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.clip(CircleShape),
                  )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    Text(
                      text = "Pocket PDF v${activeRelease.versionName}",
                      style = MaterialTheme.typography.titleLarge,
                      fontWeight = FontWeight.Bold,
                    )
                    SketchStickerBadge(containerColor = MaterialTheme.colorScheme.primaryContainer) {
                      Text(
                        text = "Build ${activeRelease.versionCode}",
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                      )
                    }
                  }
                  Text(
                    text = activeRelease.formattedDateLabel(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  Text(
                    text = activeRelease.headline,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                }
              }
            }
          }

          // Categorized Change Sections (only non-empty categories are returned by categorizedSections)
          val sections = activeRelease.categorizedSections
          itemsIndexed(sections, key = { _, (cat, _) -> "${activeRelease.versionCode}_${cat.id}" }) { idx, (category, items) ->
            AnimatedVisibility(
              visible = sectionsVisible,
              enter =
                if (reducedMotion) {
                  fadeIn(tween(1))
                } else {
                  fadeIn(tween(durationMillis = 220, delayMillis = (idx * 45).coerceAtMost(200))) +
                    expandVertically(tween(240))
                },
            ) {
              ChangelogCategoryCard(
                category = category,
                items = items,
              )
            }
          }

          // Subtle Footer verifying Play Delivery
          item {
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = MaterialTheme.colorScheme.surfaceContainerLow,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Text(
                    text = "Google Play Updates",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                  )
                  Text(
                    text = "Downloads and installs are handled safely by Google Play.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                PocketOutlinedActionButton(
                  onClick = onCheckForUpdates,
                  text = "Check Now",
                  idleIcon = Icons.Rounded.SystemUpdate,
                  modifier = Modifier.testTag("changelog_footer_check_button"),
                )
              }
            }
            Spacer(modifier = Modifier.height(12.dp))
          }
        }
      }
    }
  }
}

@Composable
private fun ChangelogCategoryCard(
  category: ChangelogCategory,
  items: List<ChangelogEntry>,
) {
  val style = categoryVisualStyle(category)
  SketchCard(
    seed = 500 + category.ordinal,
    containerColor = MaterialTheme.colorScheme.surface,
    modifier = Modifier.fillMaxWidth().testTag("changelog_section_${category.id}"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(15.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Box(
          modifier =
            Modifier.size(32.dp)
              .clip(RoundedCornerShape(9.dp))
              .background(style.containerColor),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = style.icon,
            contentDescription = null,
            tint = style.contentColor,
            modifier = Modifier.size(18.dp),
          )
        }
        Text(
          text = category.sectionTitle,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.weight(1f))
        Text(
          text = "${items.size}",
          style = MaterialTheme.typography.labelSmall,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { entry ->
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top,
          ) {
            Box(
              modifier =
                Modifier.padding(top = 7.dp)
                  .size(6.dp)
                  .clip(CircleShape)
                  .background(style.contentColor)
            )
            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
              Text(
                text = entry.summary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
              if (!entry.detail.isNullOrBlank()) {
                Text(
                  text = entry.detail,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun ChangelogUpdateActionCard(
  state: InAppUpdateUiState,
  onStartUpdate: () -> Unit,
  onRestartToInstall: () -> Unit,
  onRetryCheck: () -> Unit,
) {
  val identity = LocalPocketThemeIdentity.current
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
    modifier = Modifier.fillMaxWidth().testTag("changelog_play_update_banner"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Icon(
        imageVector =
          when (state) {
            is InAppUpdateUiState.DownloadedReadyToInstall -> Icons.Rounded.CheckCircle
            else -> Icons.Rounded.SystemUpdate
          },
        contentDescription = null,
        tint =
          if (state is InAppUpdateUiState.DownloadedReadyToInstall) EmeraldSuccess
          else MaterialTheme.colorScheme.primary,
      )
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        when (state) {
          is InAppUpdateUiState.Available -> {
            Text(
              text = "Build ${state.availableVersionCode} Available on Google Play",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = "Ready to download and install via Play Store.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          is InAppUpdateUiState.DownloadedReadyToInstall -> {
            Text(
              text = "Build ${state.availableVersionCode} Ready to Install",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = "Restart Pocket PDF to finish updating.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          is InAppUpdateUiState.StatusMessage -> {
            Text(
              text = state.message,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
          else -> Unit
        }
      }
      when (state) {
        is InAppUpdateUiState.Available -> {
          PocketActionButton(
            onClick = onStartUpdate,
            text = "Update",
            idleIcon = Icons.Rounded.SystemUpdate,
            colors =
              ButtonDefaults.buttonColors(
                containerColor = identity.heroAccentColor,
                contentColor = identity.onHeroAccentColor,
              ),
            modifier = Modifier.testTag("changelog_update_now_button"),
          )
        }
        is InAppUpdateUiState.DownloadedReadyToInstall -> {
          PocketActionButton(
            onClick = onRestartToInstall,
            text = "Restart",
            idleIcon = Icons.Rounded.RestartAlt,
            modifier = Modifier.testTag("changelog_restart_install_button"),
          )
        }
        is InAppUpdateUiState.StatusMessage -> {
          if (state.isError) {
            PocketOutlinedActionButton(
              onClick = onRetryCheck,
              text = "Retry",
              idleIcon = Icons.Rounded.Refresh,
            )
          }
        }
        else -> Unit
      }
    }
  }
}

private data class CategoryStyle(
  val icon: ImageVector,
  val containerColor: Color,
  val contentColor: Color,
)

@Composable
private fun categoryVisualStyle(category: ChangelogCategory): CategoryStyle =
  when (category) {
    ChangelogCategory.NEW_FEATURES ->
      CategoryStyle(
        icon = Icons.Rounded.AutoAwesome,
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.primary,
      )
    ChangelogCategory.IMPROVEMENTS ->
      CategoryStyle(
        icon = Icons.Rounded.TrendingUp,
        containerColor = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.secondary,
      )
    ChangelogCategory.PERFORMANCE_OPTIMIZATIONS ->
      CategoryStyle(
        icon = Icons.Rounded.Speed,
        containerColor = EmeraldSuccess.copy(alpha = 0.14f),
        contentColor = EmeraldSuccess,
      )
    ChangelogCategory.BUG_FIXES ->
      CategoryStyle(
        icon = Icons.Rounded.BugReport,
        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.tertiary,
      )
    ChangelogCategory.UI_UX_ENHANCEMENTS ->
      CategoryStyle(
        icon = Icons.Rounded.Palette,
        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
      )
    ChangelogCategory.SECURITY_STABILITY ->
      CategoryStyle(
        icon = Icons.Rounded.VerifiedUser,
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
      )
  }
