package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.LocalPocketThemeIdentity
import com.example.ui.theme.PocketActionButton
import com.example.ui.theme.PocketBounceIconButton
import com.example.ui.theme.PocketMotionSpecs
import com.example.ui.theme.PocketOutlinedActionButton
import com.example.ui.theme.SketchCard
import com.example.ui.theme.SketchStickerBadge
import com.example.ui.theme.rememberPrefersReducedMotion
import com.example.update.InAppUpdateUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SmartInAppUpdateCard(
  state: InAppUpdateUiState,
  onUpdateNow: () -> Unit,
  onLater: () -> Unit,
  onRestartToInstall: () -> Unit,
  onRetryCheck: () -> Unit,
  modifier: Modifier = Modifier,
  onViewChangelog: ((Int) -> Unit)? = null,
) {
  val reducedMotion = rememberPrefersReducedMotion()
  AnimatedVisibility(
    visible = state !is InAppUpdateUiState.Hidden,
    enter =
      if (reducedMotion) {
        fadeIn(tween(1))
      } else {
        fadeIn(tween(240)) +
          slideInVertically(tween(260)) { -it / 4 } +
          expandVertically(spring(stiffness = Spring.StiffnessMediumLow))
      },
    exit =
      if (reducedMotion) {
        fadeOut(tween(1))
      } else {
        fadeOut(tween(170)) + shrinkVertically(tween(190))
      },
    modifier = modifier,
  ) {
    SketchCard(
      seed = 404,
      containerColor = MaterialTheme.colorScheme.surface,
      modifier =
        Modifier.fillMaxWidth()
          .animateContentSize(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow))
          .testTag("smart_in_app_update_card"),
    ) {
      AnimatedContent(
        targetState = state,
        contentKey = { it::class.simpleName ?: "update" },
        transitionSpec = { PocketMotionSpecs.contentSwapTransform(reducedMotion) },
        label = "update_card_stage_transition",
      ) { activeState ->
        Column(
          modifier = Modifier.fillMaxWidth().padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          when (activeState) {
            is InAppUpdateUiState.Available -> {
              // Subtle one-shot attention pop when update notice appears (zero continuous CPU cost)
              val logoScale = remember { Animatable(if (reducedMotion) 1f else 0.88f) }
              LaunchedEffect(activeState.availableVersionCode, reducedMotion) {
                if (!reducedMotion) {
                  logoScale.snapTo(0.88f)
                  logoScale.animateTo(1f, PocketMotionSpecs.snappyBounceSpring(false))
                } else {
                  logoScale.snapTo(1f)
                }
              }

              val identity = LocalPocketThemeIdentity.current
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Surface(
                  shape = CircleShape,
                  color = identity.heroAccentColor,
                  border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
                  modifier =
                    Modifier.size(46.dp).graphicsLayer {
                      scaleX = logoScale.value
                      scaleY = logoScale.value
                    },
                ) {
                  Image(
                    painter = painterResource(id = R.drawable.img_pocket_pdf_logo),
                    contentDescription = "Pocket PDF Logo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.clip(CircleShape),
                  )
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    Text(
                      text = if (activeState.isMandatory) "Important Update Ready" else "New Update Available",
                      style = MaterialTheme.typography.titleMedium,
                      fontWeight = FontWeight.Bold,
                    )
                    SketchStickerBadge(
                      containerColor =
                        if (activeState.isMandatory) MaterialTheme.colorScheme.errorContainer
                        else MaterialTheme.colorScheme.primaryContainer,
                    ) {
                      Text(
                        text = "Build ${activeState.availableVersionCode}",
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color =
                          if (activeState.isMandatory) MaterialTheme.colorScheme.onErrorContainer
                          else MaterialTheme.colorScheme.onPrimaryContainer,
                      )
                    }
                  }
                  val sizeText = formatUpdateBytes(activeState.totalBytes)
                  Text(
                    text =
                      buildString {
                        append("Current: v${activeState.currentVersionName}")
                        if (sizeText != null) append(" • $sizeText")
                      },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }

                if (!activeState.isMandatory) {
                  PocketBounceIconButton(
                    onClick = onLater,
                    modifier = Modifier.size(48.dp).testTag("update_dismiss_icon"),
                  ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Dismiss update notice", modifier = Modifier.size(20.dp))
                  }
                }
              }

              Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Column(
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                  verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    Icon(
                      Icons.Rounded.AutoAwesome,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(15.dp),
                    )
                    Text(
                      text = "What's New",
                      style = MaterialTheme.typography.labelLarge,
                      fontWeight = FontWeight.Bold,
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    activeState.releaseNotes?.let { notes ->
                      Text(
                        text = "v${notes.versionName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold,
                      )
                    }
                  }
                  activeState.releaseNotes?.categorizedSections?.takeIf { it.isNotEmpty() }?.let { sections ->
                    FlowRow(
                      horizontalArrangement = Arrangement.spacedBy(6.dp),
                      verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                      sections.take(3).forEach { (category, items) ->
                        Surface(
                          shape = RoundedCornerShape(8.dp),
                          color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                        ) {
                          Text(
                            text = "${category.sectionTitle} • ${items.size}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                          )
                        }
                      }
                    }
                  }
                  activeState.whatsNewHighlights.forEach { bullet ->
                    Text(
                      text = "• $bullet",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  if (onViewChangelog != null) {
                    TextButton(
                      onClick = { onViewChangelog(activeState.availableVersionCode) },
                      modifier = Modifier.align(Alignment.End).testTag("update_view_changelog_button"),
                    ) {
                      Text(
                        text = "View Full Changelog",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                      )
                      Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                      )
                    }
                  }
                }
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                if (!activeState.isMandatory) {
                  PocketOutlinedActionButton(
                    onClick = onLater,
                    text = "Later",
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.weight(1f).testTag("update_later_button"),
                  )
                }
                val updateAccent = LocalPocketThemeIdentity.current
                PocketActionButton(
                  onClick = onUpdateNow,
                  text = "Update Now",
                  idleIcon = Icons.Rounded.SystemUpdate,
                  colors =
                    ButtonDefaults.buttonColors(
                      containerColor = updateAccent.heroAccentColor,
                      contentColor = updateAccent.onHeroAccentColor,
                    ),
                  modifier = Modifier.weight(1.4f).testTag("update_now_button"),
                )
              }
            }

            is InAppUpdateUiState.Downloading -> {
              val animatedProgress by
                animateFloatAsState(
                  targetValue = activeState.progressFraction,
                  animationSpec = tween(PocketMotionSpecs.duration(240, reducedMotion)),
                  label = "play_update_progress",
                )
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Icon(Icons.Rounded.SystemUpdate, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "Downloading update via Google Play…",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                  )
                  val pct = (animatedProgress * 100).toInt()
                  Text(
                    text = if (activeState.totalBytes > 0L) "$pct% complete • You can keep using Pocket PDF" else "Preparing download…",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
              if (activeState.totalBytes > 0L) {
                LinearProgressIndicator(
                  progress = { animatedProgress },
                  modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp)),
                )
              } else {
                LinearProgressIndicator(
                  modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp)),
                )
              }
            }

            is InAppUpdateUiState.DownloadedReadyToInstall -> {
              val checkScale = remember { Animatable(if (reducedMotion) 1f else 0.72f) }
              LaunchedEffect(reducedMotion) {
                if (!reducedMotion) {
                  checkScale.animateTo(1f, PocketMotionSpecs.snappyBounceSpring(false))
                } else {
                  checkScale.snapTo(1f)
                }
              }
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Box(
                  modifier =
                    Modifier.size(38.dp)
                      .graphicsLayer {
                        scaleX = checkScale.value
                        scaleY = checkScale.value
                      }
                      .clip(CircleShape)
                      .background(EmeraldSuccess.copy(alpha = 0.16f)),
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = EmeraldSuccess)
                }
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "Update Downloaded",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                  )
                  Text(
                    text = "Restart Pocket PDF to finish installing Build ${activeState.availableVersionCode}.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
              PocketActionButton(
                onClick = onRestartToInstall,
                text = "Restart to Install",
                idleIcon = Icons.Rounded.RestartAlt,
                modifier = Modifier.fillMaxWidth().testTag("update_restart_install_button"),
              )
            }

            is InAppUpdateUiState.StatusMessage -> {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Icon(
                  imageVector = if (activeState.isError) Icons.Rounded.WarningAmber else Icons.Rounded.CheckCircle,
                  contentDescription = null,
                  tint = if (activeState.isError) MaterialTheme.colorScheme.error else EmeraldSuccess,
                )
                Text(
                  text = activeState.message,
                  style = MaterialTheme.typography.bodySmall,
                  modifier = Modifier.weight(1f),
                )
                if (activeState.isError) {
                  PocketOutlinedActionButton(
                    onClick = onRetryCheck,
                    text = "Retry",
                    idleIcon = Icons.Rounded.Refresh,
                  )
                }
                PocketBounceIconButton(onClick = onLater, modifier = Modifier.size(48.dp)) {
                  Icon(Icons.Rounded.Close, contentDescription = "Dismiss", modifier = Modifier.size(18.dp))
                }
              }
            }

            InAppUpdateUiState.Hidden -> Unit
          }
        }
      }
    }
  }
}

private fun formatUpdateBytes(bytes: Long): String? {
  if (bytes <= 0L) return null
  val mb = bytes / (1024f * 1024f)
  return if (mb >= 1f) String.format("%.1f MB", mb) else "${(bytes / 1024).coerceAtLeast(1)} KB"
}
