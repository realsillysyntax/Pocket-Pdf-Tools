package com.example.ui.components

import android.text.format.DateFormat
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.backup.BackupOperationProgress
import com.example.backup.CloudAccountState
import com.example.backup.CloudBackupSettings
import com.example.backup.formatBackupBytes
import com.example.ui.theme.EmeraldSuccess
import java.util.Date

/**
 * Formats a real backup timestamp for user display. Never fabricates a date when no backup exists.
 */
@Composable
fun formatCloudBackupTimestamp(epochMs: Long?): String {
  if (epochMs == null || epochMs <= 0L) return "Not backed up yet"
  val context = LocalContext.current
  val dateStr = DateFormat.getMediumDateFormat(context).format(Date(epochMs))
  val timeStr = DateFormat.getTimeFormat(context).format(Date(epochMs))
  return "$dateStr, $timeStr"
}

/**
 * Resolves an honest, concise status summary string strictly from real auth, Drive, and progress state.
 */
fun resolveCloudBackupStatusLabel(
  accountState: CloudAccountState,
  settings: CloudBackupSettings,
  progress: BackupOperationProgress,
  isOnline: Boolean,
): String =
  when {
    progress is BackupOperationProgress.Collecting -> "Preparing documents…"
    progress is BackupOperationProgress.Archiving -> "Packaging backup (${progress.percent}%)…"
    progress is BackupOperationProgress.Validating -> "Verifying archive integrity…"
    progress is BackupOperationProgress.Uploading -> "Uploading to Google Drive (${progress.percent}%)…"
    progress is BackupOperationProgress.Verifying -> "Verifying upload on Google Drive…"
    progress is BackupOperationProgress.Downloading -> "Downloading backup (${progress.percent}%)…"
    progress is BackupOperationProgress.Restoring -> "Restoring documents…"
    progress is BackupOperationProgress.Failed -> progress.message
    accountState is CloudAccountState.SigningIn -> "Connecting to Google…"
    accountState is CloudAccountState.SignedOut -> "Not connected · Optional"
    !isOnline -> "Offline — local documents are safe"
    !settings.lastBackupError.isNullOrBlank() -> settings.lastBackupError
    settings.lastBackupAtMs != null && settings.lastBackupAtMs > 0L -> {
      val sizePart = if (settings.lastBackupSizeBytes > 0L) " (${formatBackupBytes(settings.lastBackupSizeBytes)})" else ""
      "Backed up to Google Drive$sizePart"
    }
    accountState is CloudAccountState.SignedIn && !accountState.isDriveAuthorized ->
      "Connected — authorize Google Drive to back up"
    else -> "Ready to create your first backup"
  }

/**
 * Minimal Premium Home Screen card that makes free Google Drive Cloud Backup & Restore
 * immediately discoverable while staying strictly optional, reassuring, and honest.
 */
@Composable
fun HomeCloudBackupCard(
  accountState: CloudAccountState,
  settings: CloudBackupSettings,
  progress: BackupOperationProgress,
  isOnline: Boolean,
  onConnectOrManage: () -> Unit,
  onBackupNow: () -> Unit,
  onRestore: () -> Unit,
  onDismissReminder: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val isSignedIn = accountState is CloudAccountState.SignedIn
  val isBusy =
    progress is BackupOperationProgress.Collecting ||
      progress is BackupOperationProgress.Archiving ||
      progress is BackupOperationProgress.Validating ||
      progress is BackupOperationProgress.Uploading ||
      progress is BackupOperationProgress.Verifying ||
      progress is BackupOperationProgress.Downloading ||
      progress is BackupOperationProgress.Restoring

  // When signed out and dismissed, keep a quiet, compact chip so the feature always stays accessible.
  if (!isSignedIn && settings.homeCardDismissed) {
    Surface(
      onClick = onConnectOrManage,
      shape = RoundedCornerShape(14.dp),
      color = MaterialTheme.colorScheme.surfaceContainerLow,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
      modifier =
        modifier
          .fillMaxWidth()
          .heightIn(min = 48.dp)
          .testTag("home_backup_minimized_chip"),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.Cloud,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(18.dp),
        )
        Text(
          text = "Cloud Backup · Optional Google Drive backup",
          style = MaterialTheme.typography.bodySmall,
          fontWeight = FontWeight.Medium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        Text(
          text = "Open",
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.primary,
        )
        Icon(
          imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
          contentDescription = "Open Account & Cloud Backup",
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(18.dp),
        )
      }
    }
    return
  }

  Surface(
    shape = RoundedCornerShape(18.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    border =
      BorderStroke(
        width = 1.dp,
        color =
          if (isSignedIn && settings.lastBackupAtMs != null && settings.lastBackupError.isNullOrBlank()) {
            EmeraldSuccess.copy(alpha = 0.35f)
          } else {
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
          },
      ),
    modifier =
      modifier
        .fillMaxWidth()
        .animateContentSize()
        .clickable(onClick = onConnectOrManage)
        .testTag(if (isSignedIn) "home_backup_card_signed_in" else "home_backup_card_signed_out"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        val hasVerifiedBackup = isSignedIn && settings.lastBackupAtMs != null && settings.lastBackupError.isNullOrBlank()
        val badgeContainer =
          when {
            !isOnline && isSignedIn -> MaterialTheme.colorScheme.surfaceContainerHighest
            hasVerifiedBackup -> EmeraldSuccess.copy(alpha = 0.14f)
            else -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f)
          }
        val badgeTint =
          when {
            !isOnline && isSignedIn -> MaterialTheme.colorScheme.onSurfaceVariant
            hasVerifiedBackup -> EmeraldSuccess
            else -> MaterialTheme.colorScheme.onPrimaryContainer
          }
        val badgeIcon =
          when {
            !isOnline && isSignedIn -> Icons.Filled.CloudOff
            hasVerifiedBackup -> Icons.Filled.CloudDone
            else -> Icons.Rounded.Cloud
          }

        Surface(
          shape = RoundedCornerShape(12.dp),
          color = badgeContainer,
          modifier = Modifier.size(40.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = badgeIcon,
              contentDescription = null,
              tint = badgeTint,
              modifier = Modifier.size(22.dp),
            )
          }
        }

        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
          Text(
            text = if (isSignedIn) "Your Documents Are Connected" else "Keep Your Documents Safe",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
          )
          if (isSignedIn) {
            val signedIn = accountState as CloudAccountState.SignedIn
            Text(
              text = signedIn.email,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.testTag("home_backup_account_email"),
            )
          } else {
            Text(
              text =
                "Connect your Google Account to back up your PDFs and projects. Restore them anytime, even after reinstalling the app.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        if (!isSignedIn) {
          IconButton(
            onClick = onDismissReminder,
            modifier = Modifier.testTag("home_backup_dismiss_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Close,
              contentDescription = "Minimize backup reminder",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(18.dp),
            )
          }
        }
      }

      if (isSignedIn) {
        val statusText = resolveCloudBackupStatusLabel(accountState, settings, progress, isOnline)
        val lastBackupLabel = formatCloudBackupTimestamp(settings.lastBackupAtMs)

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = "Last backup: $lastBackupLabel",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag("home_backup_last_date"),
          )
          Text(
            text = statusText,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color =
              if (!settings.lastBackupError.isNullOrBlank() || progress is BackupOperationProgress.Failed) {
                MaterialTheme.colorScheme.error
              } else {
                MaterialTheme.colorScheme.onSurface
              },
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.testTag("home_backup_status_text"),
          )
        }

        if (isBusy) {
          val pct =
            when (progress) {
              is BackupOperationProgress.Archiving -> progress.percent / 100f
              is BackupOperationProgress.Uploading -> progress.percent / 100f
              is BackupOperationProgress.Downloading -> progress.percent / 100f
              else -> null
            }
          if (pct != null) {
            LinearProgressIndicator(
              progress = { pct.coerceIn(0f, 1f) },
              modifier = Modifier.fillMaxWidth().height(5.dp),
            )
          } else {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth().height(5.dp))
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Button(
            onClick = onBackupNow,
            enabled = !isBusy,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("home_backup_now_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.UploadFile,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
              text = "Backup Now",
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          OutlinedButton(
            onClick = onRestore,
            enabled = !isBusy,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("home_backup_restore_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Download,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
              text = "Restore",
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      } else {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Button(
            onClick = onConnectOrManage,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("home_backup_connect_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Cloud,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
              text = "Connect Google Account",
              fontWeight = FontWeight.SemiBold,
            )
          }
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Shield,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(14.dp),
            )
            Text(
              text = "Free cloud backup using your own Google Drive.",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }
  }
}

/**
 * Compact, one-time welcome dialog introducing optional Google Drive backup.
 * Never blocks app usage and never repeats once answered.
 */
@Composable
fun CloudBackupIntroDialog(
  onConnectGoogleAccount: () -> Unit,
  onMaybeLater: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onMaybeLater,
    properties = DialogProperties(usePlatformDefaultWidth = false),
    modifier =
      Modifier.fillMaxWidth()
        .widthIn(max = 420.dp)
        .padding(horizontal = 24.dp)
        .testTag("cloud_backup_intro_dialog"),
    icon = {
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.size(48.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = Icons.Rounded.Cloud,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(26.dp),
          )
        }
      }
    },
    title = {
      Text(
        text = "Protect Your Documents with Google",
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
          text =
            "Your important PDFs and projects don't have to stay on just one device. Connect your Google Account and keep a backup in your own Google Drive. You can restore your documents whenever you reinstall the app or switch phones.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.surfaceContainerLow,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Shield,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(16.dp),
            )
            Text(
              text = "Optional and free using your own Google Drive. Pocket PDF Tools continues to work offline without signing in.",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = onConnectGoogleAccount,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.heightIn(min = 48.dp).testTag("backup_intro_connect_button"),
      ) {
        Text("Connect Google Account")
      }
    },
    dismissButton = {
      TextButton(
        onClick = onMaybeLater,
        modifier = Modifier.heightIn(min = 48.dp).testTag("backup_intro_later_button"),
      ) {
        Text("Maybe Later")
      }
    },
  )
}
