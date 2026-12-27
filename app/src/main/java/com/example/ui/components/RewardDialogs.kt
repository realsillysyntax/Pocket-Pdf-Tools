package com.example.ui.components

import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.R
import com.example.ads.AdDisplayState
import com.example.ads.AdLoadState
import com.example.ads.ConsentStatusSummary
import com.example.ads.ConsentUiState
import com.example.ads.RewardType
import com.example.ads.RewardUnlockTarget
import com.example.ui.ToolResultModal
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.AnimatedActionState
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.PocketActionButton
import com.example.ui.theme.PocketMotionSpecs
import com.example.ui.theme.PocketOutlinedActionButton
import com.example.ui.theme.PocketTonalActionButton
import com.example.ui.theme.pocketPressScale
import com.example.ui.theme.rememberPrefersReducedMotion
import java.io.File
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun RewardConfirmationDialog(
  featureName: String,
  featureDescription: String,
  onConfirm: () -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
  adLoadState: AdLoadState = AdLoadState.Ready,
  isOnline: Boolean = true,
  onRetryLoad: () -> Unit = {},
) {
  val isAdReady = adLoadState is AdLoadState.Ready
  val isLoading = adLoadState is AdLoadState.Loading
  val reducedMotion = rememberPrefersReducedMotion()

  AlertDialog(
    onDismissRequest = onDismiss,
    modifier = modifier.testTag("reward_confirmation_dialog"),
    containerColor = MaterialTheme.colorScheme.surface,
    tonalElevation = 4.dp,
    icon = {
      Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.primaryContainer,
        border = BorderStroke(1.6.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.size(52.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = if (isOnline) Icons.Filled.PlayCircle else Icons.Filled.WifiOff,
            contentDescription = "Rewarded Advertisement",
            tint = if (isOnline) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            modifier = Modifier.size(30.dp),
          )
        }
      }
    },
    title = {
      Text(
        text = "Unlock $featureName",
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(
          shape = MaterialTheme.shapes.small,
          color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
          border = BorderStroke(1.4.dp, MaterialTheme.colorScheme.outline),
        ) {
          Text(
            text = "Watch a short rewarded advertisement to unlock $featureName.",
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.fillMaxWidth().padding(12.dp),
          )
        }

        Text(
          text = featureDescription,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (!isOnline || adLoadState !is AdLoadState.Ready) {
          Surface(
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(1.4.dp, MaterialTheme.colorScheme.outlineVariant),
          ) {
            AnimatedContent(
              targetState = Pair(isOnline, adLoadState),
              transitionSpec = { PocketMotionSpecs.contentSwapTransform(reducedMotion) },
              label = "reward_ad_status",
            ) { (online, loadState) ->
              Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                if (!online) {
                  Icon(
                    Icons.Filled.WifiOff,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp),
                  )
                  Text(
                    text = "Internet connection required to claim rewards. Connect to Wi-Fi or mobile data first.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                  )
                } else {
                  when (loadState) {
                    is AdLoadState.Ready -> Unit
                    is AdLoadState.Loading -> {
                      CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                      Text("Loading advertisement...", style = MaterialTheme.typography.bodySmall)
                    }
                    is AdLoadState.FailedToLoad -> {
                      Icon(
                        Icons.Filled.WarningAmber,
                        contentDescription = null,
                        tint = AmberWarning,
                        modifier = Modifier.size(18.dp),
                      )
                      Text(
                        text = loadState.message,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f),
                      )
                      TextButton(
                        onClick = onRetryLoad,
                        modifier = Modifier.testTag("dialog_retry_ad_button"),
                      ) {
                        Text("Retry")
                      }
                    }
                    is AdLoadState.Unavailable -> {
                      Icon(
                        Icons.Filled.Info,
                        contentDescription = null,
                        tint = AmberWarning,
                        modifier = Modifier.size(18.dp),
                      )
                      Text(
                        text = loadState.reason,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f),
                      )
                      TextButton(
                        onClick = onRetryLoad,
                        modifier = Modifier.testTag("dialog_retry_ad_button"),
                      ) {
                        Text("Retry")
                      }
                    }
                    is AdLoadState.ConsentPending -> {
                      Icon(
                        Icons.Filled.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                      )
                      Text(
                        text = "Checking privacy consent before loading ads...",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f),
                      )
                      TextButton(
                        onClick = onRetryLoad,
                        modifier = Modifier.testTag("dialog_retry_ad_button"),
                      ) {
                        Text("Retry")
                      }
                    }
                    is AdLoadState.ConfigInvalid -> {
                      Icon(
                        Icons.Filled.WarningAmber,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp),
                      )
                      Text(
                        text = loadState.reason,
                        style = MaterialTheme.typography.bodySmall,
                      )
                    }
                    is AdLoadState.Idle -> {
                      Text(
                        text = "Preparing rewarded advertisement...",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f),
                      )
                      TextButton(
                        onClick = onRetryLoad,
                        modifier = Modifier.testTag("dialog_retry_ad_button"),
                      ) {
                        Text("Retry")
                      }
                    }
                  }
                }
              }
            }
          }
        }

        Text(
          text = "Essential PDF viewing, editing, scanning, merging, splitting, and single-page OCR always remain free & offline.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    },
    confirmButton = {
      val buttonText =
        if (adLoadState is AdLoadState.FailedToLoad || adLoadState is AdLoadState.Unavailable) {
          "Retry Ad"
        } else {
          "Watch"
        }
      PocketActionButton(
        onClick = if (isAdReady) onConfirm else onRetryLoad,
        enabled = isOnline && !isLoading && adLoadState !is AdLoadState.ConfigInvalid,
        actionState = if (isLoading) AnimatedActionState.LOADING else AnimatedActionState.IDLE,
        text = buttonText,
        loadingText = "Loading...",
        idleIcon = if (isAdReady) Icons.Filled.PlayCircle else Icons.Filled.Refresh,
        modifier = Modifier.testTag("watch_advertisement_button"),
      )
    },
    dismissButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.testTag("not_now_button"),
      ) {
        Text("Not Now")
      }
    },
  )
}

@Composable
fun RewardConfirmationDialog(
  rewardType: RewardType,
  adLoadState: AdLoadState,
  onConfirm: () -> Unit,
  onNotNow: () -> Unit,
  onRetryLoad: () -> Unit = {},
  isOnline: Boolean = true,
) {
  RewardConfirmationDialog(
    featureName = rewardType.rewardPromptPhrase,
    featureDescription = rewardType.description,
    onConfirm = onConfirm,
    onDismiss = onNotNow,
    adLoadState = adLoadState,
    isOnline = isOnline,
    onRetryLoad = onRetryLoad,
  )
}

@Composable
fun RewardUnlockConfirmationDialog(
  target: RewardUnlockTarget,
  adLoadState: AdLoadState,
  isOnline: Boolean,
  onConfirm: () -> Unit,
  onNotNow: () -> Unit,
  onRetryLoad: () -> Unit = {},
) {
  RewardConfirmationDialog(
    featureName = target.rewardPromptPhrase,
    featureDescription = target.description,
    onConfirm = onConfirm,
    onDismiss = onNotNow,
    adLoadState = adLoadState,
    isOnline = isOnline,
    onRetryLoad = onRetryLoad,
  )
}

@Composable
fun AdDisplayResultDialog(
  displayState: AdDisplayState,
  onRetryAd: () -> Unit,
  onDismiss: () -> Unit,
) {
  when (displayState) {
    is AdDisplayState.RewardGranted -> {
      val reducedMotion = rememberPrefersReducedMotion()
      val badgePop = remember { Animatable(if (reducedMotion) 1f else 0.72f) }
      LaunchedEffect(displayState.transactionId) {
        if (!reducedMotion) {
          badgePop.animateTo(1f, animationSpec = PocketMotionSpecs.snappyBounceSpring(reducedMotion))
        }
      }
      AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
          Icon(
            Icons.Filled.CheckCircle,
            contentDescription = "Reward unlocked",
            tint = EmeraldSuccess,
            modifier =
              Modifier.size(34.dp).graphicsLayer {
                scaleX = badgePop.value
                scaleY = badgePop.value
              },
          )
        },
        title = { Text("Reward Unlocked!") },
        text = {
          Text(
            text = displayState.message,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
          )
        },
        confirmButton = {
          PocketActionButton(
            onClick = onDismiss,
            text = "Continue",
            idleIcon = Icons.Filled.Check,
            modifier = Modifier.testTag("reward_success_ok_button"),
          )
        },
      )
    }
    is AdDisplayState.DismissedWithoutReward -> {
      AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
          Icon(
            Icons.Filled.Info,
            contentDescription = "No reward granted",
            tint = AmberWarning,
            modifier = Modifier.size(32.dp),
          )
        },
        title = { Text("Advertisement Closed Early") },
        text = {
          Text(
            text =
              "The rewarded video was closed before completion, so the reward was not unlocked. All standard PDF features remain fully available.",
            style = MaterialTheme.typography.bodyMedium,
          )
        },
        confirmButton = {
          TextButton(
            onClick = onDismiss,
            modifier = Modifier.testTag("dismissed_early_ok_button"),
          ) {
            Text("Continue")
          }
        },
      )
    }
    is AdDisplayState.FailedToShow -> {
      AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
          Icon(
            Icons.Filled.WarningAmber,
            contentDescription = "Ad unavailable",
            tint = AmberWarning,
            modifier = Modifier.size(32.dp),
          )
        },
        title = { Text("Advertisement Unavailable") },
        text = {
          Text(
            text = displayState.reason,
            style = MaterialTheme.typography.bodyMedium,
          )
        },
        confirmButton = {
          PocketTonalActionButton(
            onClick = {
              onDismiss()
              onRetryAd()
            },
            text = "Retry Load",
            idleIcon = Icons.Filled.Refresh,
            modifier = Modifier.testTag("retry_unavailable_ad_button"),
          )
        },
        dismissButton = {
          TextButton(
            onClick = onDismiss,
            modifier = Modifier.testTag("close_unavailable_ad_button"),
          ) {
            Text("Not Now")
          }
        },
      )
    }
    else -> Unit
  }
}

@Composable
fun PrivacyDisclosureDialog(
  consentState: ConsentUiState,
  onOpenPrivacyOptions: () -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val uriHandler = LocalUriHandler.current
  val reducedMotion = rememberPrefersReducedMotion()
  val appPrivacyUrl = stringResource(R.string.privacy_policy_url).trim()
  val googleAdsPrivacyUrl = stringResource(R.string.google_ads_privacy_url).trim()
  var linkOpenError by remember { mutableStateOf<String?>(null) }
  var showFullNotice by remember { mutableStateOf(false) }

  fun openExternalLink(url: String) {
    runCatching { uriHandler.openUri(url) }
      .onFailure {
        linkOpenError = "No web browser available to open $url"
      }
      .onSuccess {
        linkOpenError = null
      }
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    modifier = modifier.testTag("privacy_disclosure_dialog"),
    icon = {
      Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.primaryContainer,
        border = BorderStroke(1.6.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.size(48.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            Icons.Filled.PrivacyTip,
            contentDescription = "Privacy Policy & Data Disclosure",
            tint = MaterialTheme.colorScheme.primary,
          )
        }
      }
    },
    title = {
      Text(
        text = "Privacy Policy & User Data",
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
      )
    },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text(
          text = "Document Processing & Optional Cloud AI",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
        )
        Text(
          text =
            "Pocket PDF Tools (Egdar Works) processes PDF viewing, editing, merging, splitting, Office conversion, signatures, and offline English ML Kit OCR locally on your device. When you explicitly choose optional online AI features (online multilingual OCR, AI signature placement analysis, or AI font matching), only the selected page image or cropped text snippet is sent over HTTPS via Firebase AI Logic (Gemini), protected by Firebase App Check. Document contents are NEVER sent to advertising services.",
          style = MaterialTheme.typography.bodySmall,
        )

        Text(
          text = "Advertising & Notifications (AdMob, UMP & FCM)",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
        )
        Text(
          text =
            "Google Mobile Ads SDK may process your Advertising ID, approximate IP-based location, and ad diagnostics when online, governed by your GDPR/CCPA consent in Google UMP. Firebase Cloud Messaging (FCM) delivers optional update announcements without saving raw device push tokens in app storage.",
          style = MaterialTheme.typography.bodySmall,
        )

        Text(
          text = "Privacy Policy Links",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
        )

        if (appPrivacyUrl.isNotEmpty()) {
          val appLinkInteraction = remember { MutableInteractionSource() }
          Surface(
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
            modifier =
              Modifier.fillMaxWidth()
                .pocketPressScale(appLinkInteraction, pressedScale = 0.965f, reducedMotion = reducedMotion)
                .clip(MaterialTheme.shapes.small)
                .clickable(interactionSource = appLinkInteraction, indication = ripple()) { openExternalLink(appPrivacyUrl) }
                .testTag("app_privacy_policy_link_button"),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                  text = "Pocket PDF Tools Privacy Policy",
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = FontWeight.SemiBold,
                  color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Text(
                  text = appPrivacyUrl,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.primary,
                  textDecoration = TextDecoration.Underline,
                )
              }
              Icon(
                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                contentDescription = "Open Pocket PDF Tools Privacy Policy",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
              )
            }
          }
        }

        val googleLinkInteraction = remember { MutableInteractionSource() }
        Surface(
          shape = MaterialTheme.shapes.small,
          color = MaterialTheme.colorScheme.surfaceVariant,
          border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
          modifier =
            Modifier.fillMaxWidth()
              .pocketPressScale(googleLinkInteraction, pressedScale = 0.965f, reducedMotion = reducedMotion)
              .clip(MaterialTheme.shapes.small)
              .clickable(interactionSource = googleLinkInteraction, indication = ripple()) { openExternalLink(googleAdsPrivacyUrl) }
              .testTag("google_ad_privacy_link_button"),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = "Google Advertising & Partner Data Policy",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Text(
                text = googleAdsPrivacyUrl,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                textDecoration = TextDecoration.Underline,
              )
            }
            Icon(
              imageVector = Icons.AutoMirrored.Filled.OpenInNew,
              contentDescription = "Open Google Advertising Privacy Policy",
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(18.dp),
            )
          }
        }

        Surface(
          shape = MaterialTheme.shapes.small,
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
          border = BorderStroke(1.4.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier =
            Modifier.fillMaxWidth()
              .clip(MaterialTheme.shapes.small)
              .clickable { showFullNotice = !showFullNotice }
              .testTag("in_app_privacy_notice_toggle"),
        ) {
          Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                text = "Read In-App Privacy Notice (Egdar Works)",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
              )
              Icon(
                imageVector =
                  if (showFullNotice) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                contentDescription =
                  if (showFullNotice) "Collapse privacy notice" else "Expand privacy notice",
                modifier = Modifier.size(20.dp),
              )
            }
            AnimatedVisibility(
              visible = showFullNotice,
              enter = PocketMotionSpecs.panelEnter(reducedMotion),
              exit = PocketMotionSpecs.panelExit(reducedMotion),
            ) {
              Column(
                modifier = Modifier.padding(top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Text(
                  text =
                    "1. Local Files & Storage: Imported documents, projects, and reward credits are stored privately on-device. Sensitive user files and session prefs are excluded from cloud backup and device transfer.\n" +
                      "2. Optional Cloud AI & Messaging: Online OCR, AI Signature analysis, and AI Font Matching use Firebase AI Logic (Gemini) protected by Firebase App Check (reCAPTCHA Enterprise) only when invoked. Firebase Cloud Messaging delivers update announcements.\n" +
                      "3. Permissions & Control: Requests network permissions, AD_ID (for UMP-consented ads), and optional notification permission (POST_NOTIFICATIONS on Android 13+); broad external storage permissions are never requested.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }

        linkOpenError?.let { err ->
          Text(
            text = err,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.error,
          )
        }

        Text(
          text =
            "Current Consent State: " +
              when (consentState.status) {
                ConsentStatusSummary.OBTAINED -> "Consent Obtained"
                ConsentStatusSummary.NOT_REQUIRED -> "Not Required in Region"
                ConsentStatusSummary.REQUIRED_PENDING -> "Consent Pending"
                ConsentStatusSummary.TEST_FALLBACK_NPA -> "Non-Personalized Ads"
                ConsentStatusSummary.CHECKING -> "Checking..."
                ConsentStatusSummary.ERROR_NON_BLOCKING -> "Offline / Deferred (Non-blocking)"
              },
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.primary,
        )
      }
    },
    confirmButton = {
      PocketActionButton(
        onClick = onDismiss,
        text = "Close",
        modifier = Modifier.testTag("privacy_close_button"),
      )
    },
    dismissButton = {
      if (consentState.isPrivacyOptionsRequired) {
        TextButton(
          onClick = {
            onDismiss()
            onOpenPrivacyOptions()
          },
          modifier = Modifier.testTag("manage_consent_dialog_button"),
        ) {
          Text("Manage Consent")
        }
      }
    },
  )
}

@Composable
fun ToolResultDialog(
  modal: ToolResultModal,
  onSaveFileCopy: ((File, String) -> Unit)? = null,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val clipboard = LocalClipboardManager.current
  val reducedMotion = rememberPrefersReducedMotion()
  val scope = rememberCoroutineScope()
  var copiedRecently by remember { mutableStateOf(false) }

  fun shareSingleFile(file: File, mimeType: String) {
    if (!file.exists()) return
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent =
      Intent(Intent.ACTION_SEND).apply {
        type = mimeType
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }
    context.startActivity(Intent.createChooser(intent, file.name))
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(
        text =
          when (modal) {
            is ToolResultModal.TextOutput -> modal.title
            is ToolResultModal.MetadataReport -> "Batch PDF Metadata Inspector"
            is ToolResultModal.ExportedFiles -> modal.title
          },
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
      )
    },
    text = {
      Column(
        modifier = Modifier.height(320.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        when (modal) {
          is ToolResultModal.TextOutput -> {
            SelectionContainer {
              Text(
                text = modal.content,
                style = MaterialTheme.typography.bodyMedium,
              )
            }
          }
          is ToolResultModal.MetadataReport -> {
            modal.items.forEach { info ->
              Card(
                colors =
                  CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                  )
              ) {
                Column(
                  modifier = Modifier.fillMaxWidth().padding(12.dp),
                  verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  Text(info.fileName, fontWeight = FontWeight.SemiBold)
                  Text(
                    "${info.pageCount} pages • ${info.pageSizeSummary} • ${info.fileSizeBytes / 1024} KB",
                    style = MaterialTheme.typography.labelSmall,
                  )
                  Text("Title: ${info.title}", style = MaterialTheme.typography.bodySmall)
                  Text("Author: ${info.author}", style = MaterialTheme.typography.bodySmall)
                  Text("Producer: ${info.producer}", style = MaterialTheme.typography.bodySmall)
                }
              }
            }
          }
          is ToolResultModal.ExportedFiles -> {
            Text(
              text = modal.subtitle,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            modal.files.forEachIndexed { idx, file ->
              val sizeKb = (file.length() / 1024L).coerceAtLeast(1L)
              Card(
                colors =
                  CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                  )
              ) {
                Column(
                  modifier = Modifier.fillMaxWidth().padding(12.dp),
                  verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Text(
                    text = file.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                  )
                  Text(
                    text = "${sizeKb} KB",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (onSaveFileCopy != null) {
                      PocketTonalActionButton(
                        onClick = { onSaveFileCopy(file, modal.mimeType) },
                        text = "Save Copy",
                        modifier = Modifier.testTag("export_save_file_$idx"),
                      )
                    }
                    OutlinedButtonCompat(
                      label = "Share",
                      onClick = { shareSingleFile(file, modal.mimeType) },
                      tag = "export_share_file_$idx",
                    )
                  }
                }
              }
            }
          }
        }
      }
    },
    confirmButton = {
      PocketActionButton(
        onClick = onDismiss,
        text = "Done",
        idleIcon = Icons.Filled.Check,
        modifier = Modifier.testTag("tool_result_close_button"),
      )
    },
    dismissButton = {
      if (modal is ToolResultModal.TextOutput) {
        TextButton(
          onClick = {
            clipboard.setText(AnnotatedString(modal.content))
            copiedRecently = true
            scope.launch {
              delay(1200)
              copiedRecently = false
            }
          },
          modifier = Modifier.testTag("tool_result_copy_button"),
        ) {
          AnimatedContent(
            targetState = copiedRecently,
            transitionSpec = { PocketMotionSpecs.iconMorphTransform(reducedMotion) },
            label = "tool_result_copy_morph",
          ) { copied ->
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector = if (copied) Icons.Filled.Check else Icons.Filled.ContentCopy,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
              )
              Spacer(Modifier.width(4.dp))
              Text(if (copied) "Copied" else "Copy")
            }
          }
        }
      }
    },
  )
}

@Composable
private fun OutlinedButtonCompat(label: String, onClick: () -> Unit, tag: String) {
  PocketOutlinedActionButton(
    onClick = onClick,
    text = label,
    idleIcon = Icons.Filled.Share,
    border = BorderStroke(1.3.dp, MaterialTheme.colorScheme.outline),
    modifier = Modifier.testTag(tag),
  )
}
