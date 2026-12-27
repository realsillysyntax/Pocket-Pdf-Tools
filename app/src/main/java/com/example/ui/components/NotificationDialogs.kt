package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.notifications.NotificationPermissionStatus
import com.example.notifications.NotificationSettingGroup
import com.example.notifications.NotificationSettingsState
import com.example.ui.theme.PocketActionButton
import com.example.ui.theme.PocketOutlinedActionButton
import com.example.ui.theme.SubtleEntranceBox

private val DialogIndigoAccent = Color(0xFF4F46E5)
private val DialogPurpleAccent = Color(0xFF7C3AED)

@Composable
fun NotificationPermissionExplanationDialog(
  onEnableNotifications: () -> Unit,
  onNotNow: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onNotNow,
    modifier = Modifier.testTag("notif_permission_dialog"),
    title = {
      Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Box(
          modifier =
            Modifier.size(58.dp)
              .clip(CircleShape)
              .background(
                Brush.linearGradient(
                  listOf(DialogIndigoAccent, DialogPurpleAccent)
                )
              ),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Rounded.NotificationsActive,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(28.dp),
          )
        }
        Text(
          text = "Stay Updated on Your PDF Tasks",
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.Bold,
        )
      }
    },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text(
          text =
            "Get helpful, quiet alerts when your documents finish processing — never spam or noisy promotions.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SubtleEntranceBox(visible = true, delayMillis = 0) {
          PermissionBenefitRow(
            icon = Icons.Rounded.TaskAlt,
            title = "Conversions, Compression & OCR",
            subtitle = "Know right away when Word/PDF conversions, compression, or OCR finish.",
          )
        }
        SubtleEntranceBox(visible = true, delayMillis = 45) {
          PermissionBenefitRow(
            icon = Icons.Rounded.SystemUpdate,
            title = "Exports & Important Updates",
            subtitle = "Confirm exported files and important Google Play app updates.",
          )
        }
        SubtleEntranceBox(visible = true, delayMillis = 90) {
          PermissionBenefitRow(
            icon = Icons.Rounded.CardGiftcard,
            title = "Full Control Anytime",
            subtitle = "Customize every notification category in Settings or turn them off anytime.",
          )
        }
      }
    },
    confirmButton = {
      PocketActionButton(
        onClick = onEnableNotifications,
        text = "Enable Notifications",
        idleIcon = Icons.Rounded.NotificationsActive,
        colors =
          ButtonDefaults.buttonColors(
            containerColor = DialogIndigoAccent,
            contentColor = Color.White,
          ),
        modifier = Modifier.testTag("notif_permission_enable_button"),
      )
    },
    dismissButton = {
      TextButton(
        onClick = onNotNow,
        modifier = Modifier.heightIn(min = 48.dp).testTag("notif_permission_not_now_button"),
      ) {
        Text("Not Now")
      }
    },
  )
}

@Composable
private fun PermissionBenefitRow(
  icon: ImageVector,
  title: String,
  subtitle: String,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(10.dp),
    verticalAlignment = Alignment.Top,
  ) {
    Surface(
      shape = RoundedCornerShape(10.dp),
      color = DialogIndigoAccent.copy(alpha = 0.12f),
      modifier = Modifier.size(34.dp),
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = DialogIndigoAccent,
          modifier = Modifier.size(18.dp),
        )
      }
    }
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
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
fun NotificationSettingsDialog(
  settings: NotificationSettingsState,
  permissionStatus: NotificationPermissionStatus,
  onToggleSetting: (NotificationSettingGroup, Boolean) -> Unit,
  onRequestEnablePermission: () -> Unit,
  onOpenAndroidSettings: () -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    modifier = Modifier.testTag("notification_settings_dialog"),
    title = {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = DialogIndigoAccent.copy(alpha = 0.14f),
          modifier = Modifier.size(36.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Rounded.NotificationsActive,
              contentDescription = null,
              tint = DialogIndigoAccent,
              modifier = Modifier.size(20.dp),
            )
          }
        }
        Text(
          text = "Notification Settings",
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.Bold,
        )
      }
    },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        NotificationSettingsSection(
          settings = settings,
          permissionStatus = permissionStatus,
          onToggleSetting = onToggleSetting,
          onRequestEnablePermission = onRequestEnablePermission,
          onOpenAndroidSettings = onOpenAndroidSettings,
        )
      }
    },
    confirmButton = {
      PocketActionButton(
        onClick = onDismiss,
        text = "Done",
        idleIcon = Icons.Rounded.Check,
        colors =
          ButtonDefaults.buttonColors(
            containerColor = DialogIndigoAccent,
            contentColor = Color.White,
          ),
        modifier = Modifier.testTag("notification_settings_done_button"),
      )
    },
  )
}

@Composable
fun NotificationSettingsSection(
  settings: NotificationSettingsState,
  permissionStatus: NotificationPermissionStatus,
  onToggleSetting: (NotificationSettingGroup, Boolean) -> Unit,
  onRequestEnablePermission: () -> Unit,
  onOpenAndroidSettings: () -> Unit,
  modifier: Modifier = Modifier,
  compact: Boolean = false,
) {
  val canShowEnableButton = permissionStatus.canRequestRuntimePermission

  val statusTitle =
    if (permissionStatus.canPostSystemNotifications) "Android Notifications Enabled"
    else "Android Notifications Off"

  val statusSubtitle =
    when {
      permissionStatus.canPostSystemNotifications ->
        if (compact) "Task completion and update alerts appear in Android's notification shade."
        else "Local PDF task alerts and updates appear in Android's notification shade even when the app is closed."
      permissionStatus.canRequestRuntimePermission && permissionStatus.shouldShowRationale ->
        "Permission was denied earlier. Tap Enable Notifications to receive alerts for finished PDF tasks and updates."
      permissionStatus.canRequestRuntimePermission ->
        "Allow Pocket PDF to notify you when PDF conversions, compression, OCR, exports, and updates finish."
      permissionStatus.isPermanentlyDenied ->
        "Notification permission was denied in Android. Open Android Settings to turn notifications on."
      else ->
        "System notifications are currently off in Android Settings. Open Android Settings to enable or adjust channels."
    }

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    if (compact) {
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(
                imageVector =
                  if (permissionStatus.canPostSystemNotifications) Icons.Rounded.CheckCircle
                  else Icons.Rounded.NotificationsOff,
                contentDescription = null,
                tint =
                  if (permissionStatus.canPostSystemNotifications) DialogIndigoAccent
                  else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
              )
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                  text = statusTitle,
                  style = MaterialTheme.typography.bodyMedium,
                  fontWeight = FontWeight.Medium,
                )
                Text(
                  text = statusSubtitle,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              if (canShowEnableButton) {
                PocketActionButton(
                  onClick = onRequestEnablePermission,
                  text = "Enable Notifications",
                  idleIcon = Icons.Rounded.NotificationsActive,
                  colors =
                    ButtonDefaults.buttonColors(
                      containerColor = DialogIndigoAccent,
                      contentColor = Color.White,
                    ),
                  modifier = Modifier.weight(1f).testTag("notif_settings_allow_button"),
                )
              }
              PocketOutlinedActionButton(
                onClick = onOpenAndroidSettings,
                text = if (canShowEnableButton) "Settings" else "Android Settings",
                idleIcon = Icons.Rounded.Settings,
                modifier =
                  Modifier.let { m -> if (canShowEnableButton) m else m.weight(1f) }
                    .testTag("notif_open_android_settings_button"),
              )
            }
          }
          HorizontalDivider(
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
            modifier = Modifier.padding(horizontal = 14.dp),
          )
          AppUpdateAnnouncementPreferenceRow(
            enabled = settings.appUpdatesEnabled,
            onToggle = { onToggleSetting(NotificationSettingGroup.APP_UPDATES, it) },
            compact = true,
          )
        }
      }
      return@Column
    }

    // System Permission Status Card + Enable Notifications / Android Settings actions
    Surface(
      shape = RoundedCornerShape(14.dp),
      color =
        if (permissionStatus.canPostSystemNotifications) DialogIndigoAccent.copy(alpha = 0.08f)
        else MaterialTheme.colorScheme.surfaceContainerLow,
      border =
        BorderStroke(
          1.dp,
          if (permissionStatus.canPostSystemNotifications) DialogIndigoAccent.copy(alpha = 0.30f)
          else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
        ),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Icon(
            imageVector =
              if (permissionStatus.canPostSystemNotifications) Icons.Rounded.CheckCircle
              else Icons.Rounded.NotificationsOff,
            contentDescription = null,
            tint =
              if (permissionStatus.canPostSystemNotifications) DialogIndigoAccent
              else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
          )
          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = statusTitle,
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.SemiBold,
            )
            Text(
              text = statusSubtitle,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          if (canShowEnableButton) {
            PocketActionButton(
              onClick = onRequestEnablePermission,
              text = "Enable Notifications",
              idleIcon = Icons.Rounded.NotificationsActive,
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = DialogIndigoAccent,
                  contentColor = Color.White,
                ),
              modifier = Modifier.weight(1f).testTag("notif_settings_allow_button"),
            )
          }
          PocketOutlinedActionButton(
            onClick = onOpenAndroidSettings,
            text = "Android Settings",
            idleIcon = Icons.Rounded.Settings,
            modifier = Modifier.weight(1f).testTag("notif_open_android_settings_button"),
          )
        }
      }
    }

    // Separate topic subscription preference for Pocket PDF announcement channel
    Surface(
      shape = RoundedCornerShape(14.dp),
      color = MaterialTheme.colorScheme.surfaceContainerLow,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
    ) {
      AppUpdateAnnouncementPreferenceRow(
        enabled = settings.appUpdatesEnabled,
        onToggle = { onToggleSetting(NotificationSettingGroup.APP_UPDATES, it) },
        compact = false,
      )
    }
  }
}

@Composable
private fun AppUpdateAnnouncementPreferenceRow(
  enabled: Boolean,
  onToggle: (Boolean) -> Unit,
  compact: Boolean,
) {
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .heightIn(min = 48.dp)
        .toggleable(
          value = enabled,
          role = Role.Switch,
          onValueChange = onToggle,
        )
        .padding(horizontal = 14.dp, vertical = if (compact) 10.dp else 12.dp)
        .testTag("notif_pref_app_updates_row"),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(
        text = "App Update Announcements",
        style = if (compact) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.titleSmall,
        fontWeight = if (compact) FontWeight.Medium else FontWeight.SemiBold,
      )
      Text(
        text = "Subscribe to release & feature announcements (separate from OS popup permission).",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    Switch(
      checked = enabled,
      onCheckedChange = null,
      modifier = Modifier.testTag("notif_pref_app_updates_switch"),
    )
  }
}
