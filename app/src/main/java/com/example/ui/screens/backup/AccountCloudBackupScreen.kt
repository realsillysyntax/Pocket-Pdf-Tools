package com.example.ui.screens.backup

import android.app.Activity
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.backup.BackupOperationProgress
import com.example.backup.CloudAccountState
import com.example.backup.CloudBackupConstants
import com.example.backup.CloudBackupCoordinator
import com.example.backup.RemoteBackupItem
import com.example.backup.RestoreConflictPolicy
import com.example.backup.RestoreSummary
import com.example.backup.formatBackupBytes
import java.util.Date
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountCloudBackupScreen(
  coordinator: CloudBackupCoordinator,
  isOnline: Boolean,
  onBack: () -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val snackbarHostState = remember { SnackbarHostState() }

  val accountState by coordinator.accountState.collectAsStateWithLifecycle()
  val settings by coordinator.settings.collectAsStateWithLifecycle()
  val history by coordinator.history.collectAsStateWithLifecycle()
  val progress by coordinator.progress.collectAsStateWithLifecycle()
  val remoteBackups by coordinator.remoteBackups.collectAsStateWithLifecycle()
  val isRefreshing by coordinator.isRefreshingBackups.collectAsStateWithLifecycle()
  val statusMessage by coordinator.statusMessage.collectAsStateWithLifecycle()
  val pendingResolution by coordinator.pendingDriveResolution.collectAsStateWithLifecycle()
  val restoreSummary by coordinator.lastRestoreSummary.collectAsStateWithLifecycle()

  var backupToRestore by remember { mutableStateOf<RemoteBackupItem?>(null) }
  var backupToDelete by remember { mutableStateOf<RemoteBackupItem?>(null) }
  var showSignOutConfirm by remember { mutableStateOf(false) }

  val driveAuthLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
      val data = if (result.resultCode == Activity.RESULT_OK) result.data else null
      scope.launch {
        coordinator.onDriveResolutionResult(context, data)
      }
    }

  val extraFilePickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) {
        scope.launch { coordinator.addExtraBackupFile(uri) }
      }
    }

  LaunchedEffect(pendingResolution) {
    val intent = pendingResolution ?: return@LaunchedEffect
    coordinator.consumePendingDriveResolution()
    runCatching {
      driveAuthLauncher.launch(IntentSenderRequest.Builder(intent).build())
    }.onFailure {
      coordinator.clearStatusMessage()
    }
  }

  LaunchedEffect(statusMessage) {
    val msg = statusMessage ?: return@LaunchedEffect
    snackbarHostState.showSnackbar(msg)
    coordinator.clearStatusMessage()
  }

  LaunchedEffect(accountState) {
    if (accountState is CloudAccountState.SignedIn && isOnline &&
      (accountState as CloudAccountState.SignedIn).isDriveAuthorized &&
      remoteBackups.isEmpty()
    ) {
      coordinator.refreshRemoteBackups(context, allowInteractivePrompt = false)
    }
  }

  val isBusy =
    progress is BackupOperationProgress.Collecting ||
      progress is BackupOperationProgress.Archiving ||
      progress is BackupOperationProgress.Validating ||
      progress is BackupOperationProgress.Uploading ||
      progress is BackupOperationProgress.Verifying ||
      progress is BackupOperationProgress.Downloading ||
      progress is BackupOperationProgress.Restoring

  Scaffold(
    contentWindowInsets = WindowInsets.safeDrawing,
    snackbarHost = { SnackbarHost(snackbarHostState) },
    topBar = {
      TopAppBar(
        title = {
          Text(
            text = "Account & Cloud Backup",
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        },
        navigationIcon = {
          IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("cloud_backup_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = "Back",
            )
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
      )
    },
  ) { innerPadding ->
    Box(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      Column(
        modifier =
          Modifier.fillMaxWidth()
            .widthIn(max = 600.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        if (!isOnline) {
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(14.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.WifiOff,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
              )
              Text(
                text = "You are offline. All PDF tools stay ready offline, and cloud backup/restore will resume when connected.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
              )
            }
          }
        }

        when (val acct = accountState) {
          is CloudAccountState.SignedOut,
          is CloudAccountState.SigningIn -> {
            SignedOutCard(
              isSigningIn = acct is CloudAccountState.SigningIn,
              isOnline = isOnline,
              onSignInClick = {
                scope.launch { coordinator.signInWithGoogle(context) }
              },
            )
          }

          is CloudAccountState.SignedIn -> {
            AccountHeaderCard(
              account = acct,
              isBusy = isBusy,
              onAuthorizeDrive = {
                scope.launch { coordinator.authorizeDrive(context, refreshAfter = true) }
              },
              onSwitchAccount = {
                scope.launch { coordinator.switchAccount(context) }
              },
              onSignOut = { showSignOutConfirm = true },
            )

            BackupStatusAndActionsCard(
              settings = settings,
              progress = progress,
              isBusy = isBusy,
              isOnline = isOnline,
              isDriveAuthorized = acct.isDriveAuthorized,
              remoteBackupCount = remoteBackups.size,
              onBackupNow = {
                scope.launch { coordinator.backupNow(context, isAutomatic = false) }
              },
              onOpenLatestRestore = {
                val latest = remoteBackups.firstOrNull()
                if (latest != null) {
                  backupToRestore = latest
                } else {
                  scope.launch { coordinator.refreshRemoteBackups(context, allowInteractivePrompt = true) }
                }
              },
            )

            BackupSettingsCard(
              settings = settings,
              onToggleAutoBackup = coordinator::setAutoBackupEnabled,
              onChangeSchedule = coordinator::updateAutoBackupSchedule,
              onUpdateCategories = coordinator::updateCategorySettings,
              onAddExtraFile = {
                extraFilePickerLauncher.launch(arrayOf("*/*"))
              },
              onRemoveExtraFile = coordinator::removeExtraBackupFile,
            )

            RemoteBackupsCard(
              backups = remoteBackups,
              isRefreshing = isRefreshing,
              isBusy = isBusy,
              isOnline = isOnline,
              onRefresh = {
                scope.launch { coordinator.refreshRemoteBackups(context, allowInteractivePrompt = true) }
              },
              onRestoreClick = { backupToRestore = it },
              onDeleteClick = { backupToDelete = it },
            )

            if (history.isNotEmpty()) {
              BackupHistoryCard(history = history)
            }
          }
        }

        // Honest privacy, encryption & zero-cost storage disclosure card
        PrivacyAndQuotaCard()
        Spacer(Modifier.height(12.dp))
      }
    }
  }

  backupToRestore?.let { item ->
    RestoreBackupDialog(
      backup = item,
      onDismiss = { backupToRestore = null },
      onConfirmRestore = { policy ->
        backupToRestore = null
        scope.launch {
          coordinator.restoreBackup(context, item, policy)
        }
      },
    )
  }

  backupToDelete?.let { item ->
    AlertDialog(
      onDismissRequest = { backupToDelete = null },
      icon = { Icon(Icons.Rounded.WarningAmber, contentDescription = null) },
      title = { Text("Delete Drive Backup?") },
      text = {
        Text(
          "This permanently deletes '${item.name}' (${formatBackupBytes(item.sizeBytes)}) from your Google Drive folder '${CloudBackupConstants.DRIVE_BACKUP_FOLDER_NAME}'. Local files on this device are not affected."
        )
      },
      confirmButton = {
        Button(
          onClick = {
            backupToDelete = null
            scope.launch { coordinator.deleteRemoteBackup(context, item) }
          },
          modifier = Modifier.testTag("confirm_delete_backup_button"),
        ) {
          Text("Delete")
        }
      },
      dismissButton = {
        TextButton(onClick = { backupToDelete = null }) {
          Text("Cancel")
        }
      },
    )
  }

  if (showSignOutConfirm) {
    AlertDialog(
      onDismissRequest = { showSignOutConfirm = false },
      title = { Text("Sign Out of Google?") },
      text = {
        Text(
          "Automatic backup will pause until you sign in again. All PDFs, drafts, and projects stay safely stored on this device."
        )
      },
      confirmButton = {
        Button(
          onClick = {
            showSignOutConfirm = false
            scope.launch { coordinator.signOut() }
          },
          modifier = Modifier.testTag("confirm_sign_out_button"),
        ) {
          Text("Sign Out")
        }
      },
      dismissButton = {
        TextButton(onClick = { showSignOutConfirm = false }) {
          Text("Cancel")
        }
      },
    )
  }

  restoreSummary?.let { summary ->
    RestoreSummaryDialog(
      summary = summary,
      onDismiss = { coordinator.clearRestoreSummary() },
    )
  }
}

@Composable
private fun SignedOutCard(
  isSigningIn: Boolean,
  isOnline: Boolean,
  onSignInClick: () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
    modifier = Modifier.fillMaxWidth().testTag("cloud_backup_signed_out_card"),
  ) {
    Column(
      modifier = Modifier.padding(20.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.primaryContainer,
          modifier = Modifier.size(44.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Rounded.Cloud,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onPrimaryContainer,
              modifier = Modifier.size(24.dp),
            )
          }
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Back up to your Google Drive",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
          )
          Text(
            text = "Optional & free — uses your own Google Drive quota",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      Text(
        text = "Sign in with Google to save your PDFs, Book Maker drafts, Image-to-PDF projects, OCR notes, saved signatures, and reading preferences into a visible '${CloudBackupConstants.DRIVE_BACKUP_FOLDER_NAME}' folder in your Google Drive.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      Text(
        text = "Pocket PDF Tools stays 100% usable without signing in. No credits, ads, or subscriptions are required for backups.",
        style = MaterialTheme.typography.bodySmall,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.primary,
      )

      Button(
        onClick = onSignInClick,
        enabled = !isSigningIn && isOnline,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("google_sign_in_button"),
      ) {
        if (isSigningIn) {
          CircularProgressIndicator(
            modifier = Modifier.size(18.dp),
            strokeWidth = 2.dp,
            color = MaterialTheme.colorScheme.onPrimary,
          )
          Spacer(Modifier.width(10.dp))
          Text("Signing in…")
        } else {
          Icon(Icons.Rounded.Verified, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(8.dp))
          Text("Sign in with Google")
        }
      }
    }
  }
}

@Composable
private fun AccountHeaderCard(
  account: CloudAccountState.SignedIn,
  isBusy: Boolean,
  onAuthorizeDrive: () -> Unit,
  onSwitchAccount: () -> Unit,
  onSignOut: () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
    modifier = Modifier.fillMaxWidth().testTag("cloud_backup_account_card"),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Box(
          modifier =
            Modifier.size(44.dp)
              .clip(CircleShape)
              .background(MaterialTheme.colorScheme.primaryContainer),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = (account.displayName ?: account.email).take(1).uppercase(),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
          )
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = account.displayName ?: "Google Account",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = account.email,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.testTag("signed_in_email_text"),
          )
        }
        Surface(
          shape = RoundedCornerShape(999.dp),
          color =
            if (account.isDriveAuthorized) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.secondaryContainer,
        ) {
          Text(
            text = if (account.isDriveAuthorized) "Drive Ready" else "Needs Drive",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color =
              if (account.isDriveAuthorized) MaterialTheme.colorScheme.onPrimaryContainer
              else MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
          )
        }
      }

      if (!account.isDriveAuthorized) {
        OutlinedButton(
          onClick = onAuthorizeDrive,
          enabled = !isBusy,
          modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("authorize_drive_button"),
        ) {
          Icon(Icons.Rounded.Folder, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(8.dp))
          Text("Connect Google Drive (drive.file)")
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedButton(
          onClick = onSwitchAccount,
          enabled = !isBusy,
          modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("switch_account_button"),
        ) {
          Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text("Switch", maxLines = 1)
        }
        OutlinedButton(
          onClick = onSignOut,
          enabled = !isBusy,
          modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("sign_out_button"),
        ) {
          Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text("Sign Out", maxLines = 1)
        }
      }
    }
  }
}

@Composable
private fun BackupStatusAndActionsCard(
  settings: com.example.backup.CloudBackupSettings,
  progress: BackupOperationProgress,
  isBusy: Boolean,
  isOnline: Boolean,
  isDriveAuthorized: Boolean,
  remoteBackupCount: Int,
  onBackupNow: () -> Unit,
  onOpenLatestRestore: () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text(
        text = "CLOUD BACKUP STATUS",
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
      )

      StatusInfoRow("Folder", CloudBackupConstants.DRIVE_BACKUP_FOLDER_NAME)
      StatusInfoRow(
        "Last Backup",
        settings.lastBackupAtMs?.let(::formatTimestamp) ?: "Not backed up yet",
      )
      StatusInfoRow("Last Size", formatBackupBytes(settings.lastBackupSizeBytes))
      StatusInfoRow("Status", settings.lastBackupStatus)

      if (progress !is BackupOperationProgress.Idle) {
        val (label, pct) = describeProgress(progress)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color =
              if (progress is BackupOperationProgress.Failed) MaterialTheme.colorScheme.error
              else MaterialTheme.colorScheme.onSurfaceVariant,
          )
          if (isBusy) {
            if (pct != null) {
              LinearProgressIndicator(
                progress = { (pct / 100f).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth(),
              )
            } else {
              LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Button(
          onClick = onBackupNow,
          enabled = !isBusy && isOnline,
          modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("backup_now_button"),
        ) {
          Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text(if (isDriveAuthorized) "Backup Now" else "Connect & Back Up", maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        OutlinedButton(
          onClick = onOpenLatestRestore,
          enabled = !isBusy && isOnline,
          modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("restore_backup_button"),
        ) {
          Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text(if (remoteBackupCount > 0) "Restore" else "Find Backups", maxLines = 1)
        }
      }
    }
  }
}

@Composable
private fun BackupSettingsCard(
  settings: com.example.backup.CloudBackupSettings,
  onToggleAutoBackup: (Boolean) -> Unit,
  onChangeSchedule: (Int, Boolean) -> Unit,
  onUpdateCategories: ((com.example.backup.CloudBackupSettings) -> com.example.backup.CloudBackupSettings) -> Unit,
  onAddExtraFile: () -> Unit,
  onRemoveExtraFile: (String) -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text(
        text = "BACKUP PREFERENCES",
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
      )

      ToggleRow(
        icon = Icons.Rounded.Schedule,
        title = "Automatic Backup",
        subtitle = "Optional WorkManager backup on battery-safe idle schedule",
        checked = settings.autoBackupEnabled,
        testTag = "auto_backup_switch",
        onCheckedChange = onToggleAutoBackup,
      )

      if (settings.autoBackupEnabled) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          listOf(1 to "Daily", 3 to "Every 3d", 7 to "Weekly").forEach { (days, label) ->
            FilterChip(
              selected = settings.autoBackupIntervalDays == days,
              onClick = { onChangeSchedule(days, settings.wifiOnly) },
              label = { Text(label) },
              modifier = Modifier.heightIn(min = 48.dp),
            )
          }
        }
        ToggleRow(
          icon = Icons.Rounded.Cloud,
          title = "Wi-Fi Only",
          subtitle = "Avoid mobile data charges during automatic backups",
          checked = settings.wifiOnly,
          testTag = "wifi_only_switch",
          onCheckedChange = { onChangeSchedule(settings.autoBackupIntervalDays, it) },
        )
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

      Text(
        text = "WHAT TO INCLUDE",
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      ToggleRow(
        icon = Icons.Rounded.Description,
        title = "Library PDFs & Documents",
        subtitle = "App-owned saved PDFs and converted documents",
        checked = settings.includeLibraryPdfs,
        onCheckedChange = { v -> onUpdateCategories { it.copy(includeLibraryPdfs = v) } },
      )
      ToggleRow(
        icon = Icons.Rounded.Folder,
        title = "Book Maker Projects",
        subtitle = "Drafts, chapters, formatting, images, and book themes",
        checked = settings.includeBookMaker,
        onCheckedChange = { v -> onUpdateCategories { it.copy(includeBookMaker = v) } },
      )
      ToggleRow(
        icon = Icons.Rounded.TaskAlt,
        title = "Image-to-PDF Projects",
        subtitle = "Saved source photos and non-destructive crop/filter state",
        checked = settings.includeImageProjects,
        onCheckedChange = { v -> onUpdateCategories { it.copy(includeImageProjects = v) } },
      )
      ToggleRow(
        icon = Icons.Rounded.Verified,
        title = "OCR Notes & Signatures",
        subtitle = "Saved Photo OCR workspaces & signatures",
        checked = settings.includeOcrProjects && settings.includeSignatures,
        onCheckedChange = { v ->
          onUpdateCategories { it.copy(includeOcrProjects = v, includeSignatures = v) }
        },
      )
      ToggleRow(
        icon = Icons.Filled.Check,
        title = "Reading, Theme & Font Settings",
        subtitle = "Non-sensitive preferences & custom fonts",
        checked = settings.includePreferences,
        onCheckedChange = { v -> onUpdateCategories { it.copy(includePreferences = v) } },
      )

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text("Selected Device Files", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
          Text(
            "Only files you explicitly pick are added (no broad storage scan).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        OutlinedButton(
          onClick = onAddExtraFile,
          modifier = Modifier.heightIn(min = 48.dp).testTag("add_backup_file_button"),
        ) {
          Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(4.dp))
          Text("Add")
        }
      }

      settings.selectedExtraFiles.forEach { file ->
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = file.displayName,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
          IconButton(onClick = { onRemoveExtraFile(file.uriString) }) {
            Icon(Icons.Filled.Delete, contentDescription = "Remove ${file.displayName}", modifier = Modifier.size(18.dp))
          }
        }
      }
    }
  }
}

@Composable
private fun RemoteBackupsCard(
  backups: List<RemoteBackupItem>,
  isRefreshing: Boolean,
  isBusy: Boolean,
  isOnline: Boolean,
  onRefresh: () -> Unit,
  onRestoreClick: (RemoteBackupItem) -> Unit,
  onDeleteClick: (RemoteBackupItem) -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
    modifier = Modifier.fillMaxWidth().testTag("remote_backups_card"),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = "GOOGLE DRIVE BACKUPS",
          style = MaterialTheme.typography.labelSmall,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.primary,
        )
        IconButton(
          onClick = onRefresh,
          enabled = !isRefreshing && !isBusy && isOnline,
          modifier = Modifier.testTag("refresh_drive_backups_button"),
        ) {
          if (isRefreshing) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
          } else {
            Icon(Icons.Filled.Refresh, contentDescription = "Refresh Drive backups")
          }
        }
      }

      if (backups.isEmpty()) {
        Text(
          text = "No backups found yet in '${CloudBackupConstants.DRIVE_BACKUP_FOLDER_NAME}'. Tap Backup Now to create your first cloud snapshot.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      } else {
        backups.forEachIndexed { idx, item ->
          if (idx > 0) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
          }
          Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = formatTimestamp(item.createdAtEpochMs),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
              )
              Text(
                text = "${formatBackupBytes(item.sizeBytes)} • ${item.entryCount} files • v${item.appVersionName.ifBlank { "?" }}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            TextButton(
              onClick = { onRestoreClick(item) },
              enabled = !isBusy && isOnline,
              modifier = Modifier.heightIn(min = 48.dp),
            ) {
              Text("Restore")
            }
            IconButton(
              onClick = { onDeleteClick(item) },
              enabled = !isBusy && isOnline,
            ) {
              Icon(
                imageVector = Icons.Rounded.DeleteOutline,
                contentDescription = "Delete backup ${item.name}",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun BackupHistoryCard(history: List<com.example.backup.BackupHistoryRecord>) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
        Text(
          text = "RECENT HISTORY",
          style = MaterialTheme.typography.labelSmall,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.primary,
        )
      }
      history.take(5).forEach { entry ->
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "${formatTimestamp(entry.createdAtEpochMs)}${if (entry.isAutomatic) " (Auto)" else ""}",
              style = MaterialTheme.typography.bodySmall,
              fontWeight = FontWeight.Medium,
            )
            Text(
              text = entry.errorMessage ?: "${formatBackupBytes(entry.sizeBytes)} • ${entry.entryCount} files",
              style = MaterialTheme.typography.labelSmall,
              color =
                if (entry.status == "FAILED") MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          Text(
            text = if (entry.status == "SUCCESS") "OK" else "Failed",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = if (entry.status == "SUCCESS") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
          )
        }
      }
    }
  }
}

@Composable
private fun PrivacyAndQuotaCard() {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(Icons.Rounded.Shield, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
        Text(
          text = "Privacy & Storage Details",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
        )
      }
      Text(
        text = "• Stored in your own Google Drive quota (Google's standard Drive storage and API rate limits apply; storage is not unlimited).\n• Uses least-privilege 'drive.file' scope — Pocket PDF Tools can only access backup files it creates.\n• Transfers use HTTPS and SHA-256 integrity checks. Backups are NOT client-side password-encrypted; lock sensitive PDFs with a password before backing up.\n• PDF passwords, OAuth tokens, and wallet/ad prefs are never included in backup archives.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun RestoreBackupDialog(
  backup: RemoteBackupItem,
  onDismiss: () -> Unit,
  onConfirmRestore: (RestoreConflictPolicy) -> Unit,
) {
  var selectedPolicy by remember { mutableStateOf(RestoreConflictPolicy.KEEP_EXISTING) }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Restore Backup") },
    text = {
      Column(
        modifier = Modifier.selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = "Backup from ${formatTimestamp(backup.createdAtEpochMs)} (${formatBackupBytes(backup.sizeBytes)}, ${backup.entryCount} files). Archive integrity is verified before restoring.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        RestoreConflictPolicy.entries.forEach { policy ->
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable { selectedPolicy = policy }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            RadioButton(
              selected = selectedPolicy == policy,
              onClick = { selectedPolicy = policy },
            )
            Column(modifier = Modifier.weight(1f)) {
              Text(policy.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
              Text(policy.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = { onConfirmRestore(selectedPolicy) },
        modifier = Modifier.testTag("confirm_restore_backup_button"),
      ) {
        Text("Restore Now")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Cancel")
      }
    },
  )
}

@Composable
private fun RestoreSummaryDialog(
  summary: RestoreSummary,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    icon = { Icon(Icons.Rounded.TaskAlt, contentDescription = null) },
    title = { Text("Restore Complete") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("PDFs & Documents: ${summary.restoredPdfFiles}")
        Text("Book Maker Projects: ${summary.restoredBookProjects}")
        Text("Image-to-PDF Projects: ${summary.restoredImageProjects}")
        Text("OCR Projects: ${summary.restoredOcrProjects}")
        Text("Signatures: ${summary.restoredSignatures}")
        Text("Custom Fonts: ${summary.restoredCustomFonts}")
        if (summary.restoredUserSelectedFiles > 0) {
          Text("Selected Device Files: ${summary.restoredUserSelectedFiles}")
        }
        Text("Preferences Restored: ${if (summary.restoredPreferences) "Yes" else "No"}")
        if (summary.skippedDuplicates > 0) {
          Text("Skipped Existing: ${summary.skippedDuplicates}")
        }
        if (summary.renamedDuplicates > 0) {
          Text("Renamed Copies: ${summary.renamedDuplicates}")
        }
        if (summary.failedEntries.isNotEmpty()) {
          Text(
            "Partial warnings: ${summary.failedEntries.size} item(s) could not be remapped.",
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodySmall,
          )
        }
      }
    },
    confirmButton = {
      Button(onClick = onDismiss) {
        Text("Done")
      }
    },
  )
}

@Composable
private fun StatusInfoRow(label: String, value: String) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
      text = value,
      style = MaterialTheme.typography.bodySmall,
      fontWeight = FontWeight.SemiBold,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.padding(start = 12.dp),
    )
  }
}

@Composable
private fun ToggleRow(
  icon: ImageVector,
  title: String,
  subtitle: String,
  checked: Boolean,
  testTag: String? = null,
  onCheckedChange: (Boolean) -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    Column(modifier = Modifier.weight(1f)) {
      Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
      Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      modifier = if (testTag != null) Modifier.testTag(testTag) else Modifier,
    )
  }
}

private fun describeProgress(progress: BackupOperationProgress): Pair<String, Int?> =
  when (progress) {
    BackupOperationProgress.Idle -> "" to null
    is BackupOperationProgress.Collecting -> progress.label to null
    is BackupOperationProgress.Archiving -> "Creating backup archive (${progress.percent}%)…" to progress.percent
    BackupOperationProgress.Validating -> "Validating archive integrity (SHA-256)…" to null
    is BackupOperationProgress.Uploading -> "Uploading to Google Drive (${progress.percent}%)…" to progress.percent
    BackupOperationProgress.Verifying -> "Verifying upload on Google Drive…" to null
    is BackupOperationProgress.Downloading -> "Downloading from Google Drive (${progress.percent}%)…" to progress.percent
    is BackupOperationProgress.Restoring -> "Restoring verified files (${progress.percent}%)…" to progress.percent
    is BackupOperationProgress.Completed -> progress.message to 100
    is BackupOperationProgress.Failed -> progress.message to null
  }

private fun formatTimestamp(epochMs: Long): String {
  if (epochMs <= 0L) return "Unknown"
  return runCatching {
    DateFormat.format("MMM d, yyyy • h:mm a", Date(epochMs)).toString()
  }.getOrDefault("Unknown")
}
