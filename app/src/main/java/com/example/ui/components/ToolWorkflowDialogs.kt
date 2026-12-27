package com.example.ui.components

import android.net.Uri
import com.example.security.PdfPasswordPolicy
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Stars
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Swipe
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.ViewDay
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.BuildConfig
import com.example.backup.BackupOperationProgress
import com.example.backup.CloudAccountState
import com.example.backup.CloudBackupSettings
import com.example.data.ManagedPdfEntity
import com.example.notifications.NotificationPermissionStatus
import com.example.notifications.NotificationSettingGroup
import com.example.notifications.NotificationSettingsState
import com.example.pdf.CompressionQuality
import com.example.pdf.PdfViewerReadingMode
import com.example.storage.StorageAccessStatus
import com.example.ui.theme.AppFontStyle
import com.example.ui.theme.AppLanguage
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.LocalAppLanguage
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.PocketActionButton
import com.example.ui.theme.PocketMotionSpecs
import com.example.ui.theme.PocketOutlinedActionButton
import com.example.ui.theme.SketchCard
import com.example.ui.theme.SketchColorTheme
import com.example.ui.theme.SketchDivider
import com.example.ui.theme.SubtleEntranceBox
import com.example.ui.theme.pocketPressScale
import com.example.ui.theme.rememberAnimatedSelectionColor
import com.example.ui.theme.rememberPrefersReducedMotion

@Composable
fun SettingsAndLanguageDialog(
  @Suppress("UNUSED_PARAMETER") isDarkTheme: Boolean = true,
  @Suppress("UNUSED_PARAMETER") isOnline: Boolean,
  onSelectLanguage: (AppLanguage) -> Unit,
  @Suppress("UNUSED_PARAMETER") onToggleDarkMode: () -> Unit = {},
  onOpenPrivacy: () -> Unit,
  onOpenRewardCenter: () -> Unit,
  onDismiss: () -> Unit,
  onCheckForUpdates: (() -> Unit)? = null,
  unreadNotificationCount: Int = 0,
  onOpenNotificationCenter: (() -> Unit)? = null,
  notificationSettings: NotificationSettingsState? = null,
  notificationPermissionStatus: NotificationPermissionStatus? = null,
  onToggleNotificationSetting: (NotificationSettingGroup, Boolean) -> Unit = { _, _ -> },
  onRequestEnableNotifications: () -> Unit = {},
  onOpenAndroidNotificationSettings: () -> Unit = {},
  @Suppress("UNUSED_PARAMETER") storageAccessStatus: StorageAccessStatus? = null,
  @Suppress("UNUSED_PARAMETER") onRequestStorageAccess: () -> Unit = {},
  onOpenChangelog: (() -> Unit)? = null,
  onOpenAbout: (() -> Unit)? = null,
  onOpenCredits: (() -> Unit)? = null,
  isDefaultPdfReader: Boolean = false,
  onRequestDefaultPdfReader: (() -> Unit)? = null,
  readingMode: PdfViewerReadingMode = PdfViewerReadingMode.PAGINATED_HORIZONTAL,
  onSelectReadingMode: ((PdfViewerReadingMode) -> Unit)? = null,
  onOpenCloudBackup: (() -> Unit)? = null,
  cloudBackupBadge: String? = null,
  cloudAccountState: CloudAccountState? = null,
  cloudBackupSettings: CloudBackupSettings? = null,
  cloudBackupProgress: BackupOperationProgress = BackupOperationProgress.Idle,
) {
  val strings = LocalAppStrings.current
  val currentLang = LocalAppLanguage.current
  var selectedReadingMode by remember(readingMode) { mutableStateOf(readingMode) }

  AlertDialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
    modifier =
      Modifier.fillMaxWidth()
        .widthIn(max = 460.dp)
        .padding(horizontal = 20.dp, vertical = 24.dp)
        .testTag("settings_dialog"),
    title = {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = MaterialTheme.colorScheme.primaryContainer,
          modifier = Modifier.size(34.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Rounded.Settings,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onPrimaryContainer,
              modifier = Modifier.size(18.dp),
            )
          }
        }
        Text(
          text = strings.settings,
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.Bold,
        )
      }
    },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        // Permanent top section: Account & Cloud Backup (always accessible, never required)
        if (onOpenCloudBackup != null) {
          val isSignedIn = cloudAccountState is CloudAccountState.SignedIn
          val signedInEmail = (cloudAccountState as? CloudAccountState.SignedIn)?.email
          val hasVerifiedBackup =
            isSignedIn &&
              cloudBackupSettings?.lastBackupAtMs != null &&
              cloudBackupSettings.lastBackupError.isNullOrBlank()
          val subtitleText =
            if (isSignedIn && cloudBackupSettings != null) {
              val statusLine =
                resolveCloudBackupStatusLabel(
                  accountState = cloudAccountState,
                  settings = cloudBackupSettings,
                  progress = cloudBackupProgress,
                  isOnline = isOnline,
                )
              val dateLine = formatCloudBackupTimestamp(cloudBackupSettings.lastBackupAtMs)
              "${signedInEmail.orEmpty()}\nLast backup: $dateLine · $statusLine"
            } else {
              "Connect your Google Account to protect and restore your documents."
            }
          Column(
            modifier = Modifier.fillMaxWidth().testTag("settings_cloud_backup_section"),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            SettingsSectionLabel(text = "ACCOUNT & CLOUD BACKUP")
            Surface(
              onClick = {
                onDismiss()
                onOpenCloudBackup()
              },
              shape = RoundedCornerShape(14.dp),
              color =
                if (hasVerifiedBackup) EmeraldSuccess.copy(alpha = 0.08f)
                else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.36f),
              border =
                BorderStroke(
                  1.dp,
                  if (hasVerifiedBackup) EmeraldSuccess.copy(alpha = 0.38f)
                  else MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
                ),
              modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("settings_cloud_backup_button"),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Surface(
                  shape = RoundedCornerShape(10.dp),
                  color =
                    if (hasVerifiedBackup) EmeraldSuccess.copy(alpha = 0.16f)
                    else MaterialTheme.colorScheme.primaryContainer,
                  modifier = Modifier.size(36.dp),
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Icon(
                      imageVector = if (hasVerifiedBackup) Icons.Filled.CloudDone else Icons.Rounded.Cloud,
                      contentDescription = null,
                      tint = if (hasVerifiedBackup) EmeraldSuccess else MaterialTheme.colorScheme.onPrimaryContainer,
                      modifier = Modifier.size(20.dp),
                    )
                  }
                }
                Column(
                  modifier = Modifier.weight(1f),
                  verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    Text(
                      text = "Account & Cloud Backup",
                      style = MaterialTheme.typography.bodyMedium,
                      fontWeight = FontWeight.Bold,
                      color = MaterialTheme.colorScheme.onSurface,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                      modifier = Modifier.weight(1f, fill = false),
                    )
                    if (!cloudBackupBadge.isNullOrBlank()) {
                      Surface(
                        shape = RoundedCornerShape(999.dp),
                        color =
                          if (isSignedIn) EmeraldSuccess.copy(alpha = 0.16f)
                          else MaterialTheme.colorScheme.surfaceContainerHighest,
                      ) {
                        Text(
                          text = cloudBackupBadge,
                          style = MaterialTheme.typography.labelSmall,
                          fontWeight = FontWeight.SemiBold,
                          color = if (isSignedIn) EmeraldSuccess else MaterialTheme.colorScheme.onSurfaceVariant,
                          modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                      }
                    }
                  }
                  Text(
                    text = subtitleText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("settings_cloud_backup_status"),
                  )
                }
                Icon(
                  imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                  contentDescription = "Manage Account & Cloud Backup",
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(20.dp),
                )
              }
            }
          }
        }

        // Language
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          SettingsSectionLabel(text = strings.language.uppercase())
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
          ) {
            Column(modifier = Modifier.fillMaxWidth()) {
              val languageRows = AppLanguage.entries.chunked(2)
              languageRows.forEachIndexed { rowIndex, rowLanguages ->
                if (rowIndex > 0) {
                  HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                  )
                }
                Row(
                  modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                ) {
                  rowLanguages.forEachIndexed { colIndex, lang ->
                    if (colIndex > 0) {
                      Box(
                        modifier =
                          Modifier.fillMaxHeight()
                            .width(1.dp)
                            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                      )
                    }
                    val selected = lang == currentLang
                    Row(
                      modifier =
                        Modifier.weight(1f)
                          .heightIn(min = 48.dp)
                          .background(
                            if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.58f)
                            else androidx.compose.ui.graphics.Color.Transparent
                          )
                          .clickable { onSelectLanguage(lang) }
                          .padding(horizontal = 14.dp, vertical = 10.dp)
                          .testTag("lang_chip_${lang.code}"),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                      Text(
                        text = lang.nativeName.substringBefore(" ("),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        color =
                          if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                          else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                      )
                      if (selected) {
                        Icon(
                          imageVector = Icons.Filled.Check,
                          contentDescription = null,
                          tint = MaterialTheme.colorScheme.primary,
                          modifier = Modifier.size(16.dp),
                        )
                      }
                    }
                  }
                  if (rowLanguages.size == 1) {
                    Box(
                      modifier =
                        Modifier.fillMaxHeight()
                          .width(1.dp)
                          .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                    )
                    Spacer(Modifier.weight(1f))
                  }
                }
              }
            }
          }
        }

        // Reading Mode Settings
        Column(
          modifier = Modifier.fillMaxWidth().testTag("settings_reading_mode_section"),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          SettingsSectionLabel(text = "Reading Mode Settings")
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
          ) {
            Column(modifier = Modifier.fillMaxWidth().selectableGroup()) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text(
                  text = "Current Mode",
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = FontWeight.SemiBold,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Surface(
                  shape = RoundedCornerShape(999.dp),
                  color = MaterialTheme.colorScheme.primaryContainer,
                  modifier = Modifier.testTag("settings_reading_mode_current"),
                ) {
                  Text(
                    text = selectedReadingMode.label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                  )
                }
              }
              SettingsRowDivider()
              SettingsReadingModeOptionRow(
                icon = Icons.Rounded.ViewDay,
                title = "Vertical Scroll",
                subtitle = "Continuous vertical PDF page scrolling",
                selected = selectedReadingMode == PdfViewerReadingMode.CONTINUOUS_VERTICAL,
                onClick = {
                  selectedReadingMode = PdfViewerReadingMode.CONTINUOUS_VERTICAL
                  onSelectReadingMode?.invoke(PdfViewerReadingMode.CONTINUOUS_VERTICAL)
                },
                modifier = Modifier.testTag("settings_reading_mode_vertical"),
              )
              SettingsRowDivider()
              SettingsReadingModeOptionRow(
                icon = Icons.Rounded.Swipe,
                title = "Horizontal Swipe",
                subtitle = "Page-by-page horizontal navigation",
                selected = selectedReadingMode == PdfViewerReadingMode.PAGINATED_HORIZONTAL,
                onClick = {
                  selectedReadingMode = PdfViewerReadingMode.PAGINATED_HORIZONTAL
                  onSelectReadingMode?.invoke(PdfViewerReadingMode.PAGINATED_HORIZONTAL)
                },
                modifier = Modifier.testTag("settings_reading_mode_horizontal"),
              )
            }
          }
        }

        // General Actions
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          SettingsSectionLabel(text = "GENERAL")
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
          ) {
            Column(modifier = Modifier.fillMaxWidth()) {
              SettingsActionRow(
                icon = Icons.Rounded.CardGiftcard,
                title = "Rewards Center",
                tag = "settings_rewards_button",
                onClick = {
                  onDismiss()
                  onOpenRewardCenter()
                },
              )
              if (onOpenNotificationCenter != null) {
                SettingsRowDivider()
                SettingsActionRow(
                  icon = Icons.Rounded.NotificationsActive,
                  title = "Notification Center",
                  trailingBadge = if (unreadNotificationCount > 0) unreadNotificationCount.toString() else null,
                  tag = "settings_notifications_button",
                  onClick = {
                    onDismiss()
                    onOpenNotificationCenter()
                  },
                )
              }
              if (onRequestDefaultPdfReader != null) {
                SettingsRowDivider()
                SettingsActionRow(
                  icon = Icons.Filled.PictureAsPdf,
                  title = "Default PDF Reader",
                  trailingBadge = if (isDefaultPdfReader) "Default" else "Set Up",
                  tag = "settings_default_pdf_button",
                  onClick = {
                    onDismiss()
                    onRequestDefaultPdfReader()
                  },
                )
              }
              if (onCheckForUpdates != null) {
                SettingsRowDivider()
                SettingsActionRow(
                  icon = Icons.Rounded.SystemUpdate,
                  title = "Check for Updates",
                  tag = "settings_check_updates_button",
                  onClick = {
                    onDismiss()
                    onCheckForUpdates()
                  },
                )
              }
              if (onOpenChangelog != null) {
                SettingsRowDivider()
                SettingsActionRow(
                  icon = Icons.Rounded.AutoAwesome,
                  title = "What's New & Changelog",
                  trailingBadge = "v${BuildConfig.VERSION_NAME}",
                  tag = "settings_changelog_button",
                  onClick = {
                    onDismiss()
                    onOpenChangelog()
                  },
                )
              }
              SettingsRowDivider()
              SettingsActionRow(
                icon = Icons.Rounded.PrivacyTip,
                title = "Privacy & Ad Consent",
                tag = "settings_privacy_button",
                onClick = {
                  onDismiss()
                  onOpenPrivacy()
                },
              )
            }
          }
        }

        // Notifications
        if (notificationSettings != null && notificationPermissionStatus != null) {
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SettingsSectionLabel(text = "NOTIFICATIONS")
            NotificationSettingsSection(
              settings = notificationSettings,
              permissionStatus = notificationPermissionStatus,
              onToggleSetting = onToggleNotificationSetting,
              onRequestEnablePermission = onRequestEnableNotifications,
              onOpenAndroidSettings = onOpenAndroidNotificationSettings,
              compact = true,
            )
          }
        }

        // About & Credits
        if (onOpenAbout != null || onOpenCredits != null) {
          Column(
            modifier = Modifier.fillMaxWidth().testTag("settings_about_section"),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            SettingsSectionLabel(text = "ABOUT")
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = MaterialTheme.colorScheme.surfaceContainerLow,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
            ) {
              Column(modifier = Modifier.fillMaxWidth()) {
                if (onOpenAbout != null) {
                  SettingsActionRow(
                    icon = Icons.Rounded.Info,
                    title = "About Pocket PDF",
                    tag = "settings_about_button",
                    onClick = {
                      onDismiss()
                      onOpenAbout()
                    },
                  )
                }
                if (onOpenAbout != null && onOpenCredits != null) {
                  SettingsRowDivider()
                }
                if (onOpenCredits != null) {
                  SettingsActionRow(
                    icon = Icons.Rounded.Favorite,
                    title = "Credits & Special Thanks",
                    tag = "settings_credits_button",
                    onClick = {
                      onDismiss()
                      onOpenCredits()
                    },
                  )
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
        text = strings.done,
        idleIcon = Icons.Filled.Check,
        modifier = Modifier.testTag("settings_close_button"),
      )
    },
  )
}

@Composable
private fun SettingsSectionLabel(text: String) {
  Text(
    text = text,
    style = MaterialTheme.typography.labelMedium,
    fontWeight = FontWeight.Bold,
    color = MaterialTheme.colorScheme.primary,
    modifier = Modifier.padding(horizontal = 4.dp),
  )
}

@Composable
private fun SettingsReadingModeOptionRow(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  title: String,
  subtitle: String,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .heightIn(min = 56.dp)
        .background(
          if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.34f)
          else androidx.compose.ui.graphics.Color.Transparent
        )
        .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
        .padding(horizontal = 14.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Surface(
      shape = RoundedCornerShape(9.dp),
      color =
        if (selected) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surfaceContainerHigh,
      modifier = Modifier.size(34.dp),
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint =
            if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(18.dp),
        )
      }
    }
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(
        text = title,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    RadioButton(
      selected = selected,
      onClick = null,
    )
  }
}

@Composable
private fun SettingsRowDivider() {
  HorizontalDivider(
    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
    modifier = Modifier.padding(horizontal = 14.dp),
  )
}

@Composable
private fun SettingsActionRow(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  title: String,
  tag: String,
  trailingBadge: String? = null,
  onClick: () -> Unit,
) {
  val reducedMotion = rememberPrefersReducedMotion()
  val rowInteraction = remember { MutableInteractionSource() }
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .heightIn(min = 48.dp)
        .pocketPressScale(rowInteraction, reducedMotion = reducedMotion)
        .clickable(
          interactionSource = rowInteraction,
          indication = androidx.compose.material3.ripple(),
          onClick = onClick,
        )
        .padding(horizontal = 14.dp, vertical = 10.dp)
        .testTag(tag),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Surface(
      shape = RoundedCornerShape(9.dp),
      color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
      modifier = Modifier.size(32.dp),
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(17.dp),
        )
      }
    }
    Text(
      text = title,
      style = MaterialTheme.typography.bodyMedium,
      fontWeight = FontWeight.Medium,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f),
    )
    if (!trailingBadge.isNullOrBlank()) {
      Surface(
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f),
      ) {
        Text(
          text = trailingBadge,
          style = MaterialTheme.typography.labelSmall,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.onPrimaryContainer,
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
      }
    }
    Icon(
      imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
      contentDescription = null,
      tint = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.size(18.dp),
    )
  }
}

@Composable
fun QuickCreateDialog(
  onNewBlankNote: () -> Unit,
  onSmartScan: () -> Unit,
  onImageToPdf: () -> Unit,
  onImportPdf: () -> Unit,
  onDocxToPdf: () -> Unit,
  onScanIdCard: () -> Unit,
  onDismiss: () -> Unit,
) {
  val strings = LocalAppStrings.current
  AlertDialog(
    onDismissRequest = onDismiss,
    modifier = Modifier.testTag("quick_create_dialog"),
    title = { Text(strings.createPdf, fontWeight = FontWeight.Bold) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        QuickCreateOptionRow(Icons.Filled.Add, strings.newBlankPdf) {
          onDismiss()
          onNewBlankNote()
        }
        QuickCreateOptionRow(Icons.Filled.CameraAlt, strings.smartScan) {
          onDismiss()
          onSmartScan()
        }
        QuickCreateOptionRow(Icons.Filled.Image, strings.imageToPdf) {
          onDismiss()
          onImageToPdf()
        }
        QuickCreateOptionRow(Icons.Filled.FileOpen, strings.importPdf) {
          onDismiss()
          onImportPdf()
        }
        QuickCreateOptionRow(Icons.Filled.Description, strings.docxToPdf) {
          onDismiss()
          onDocxToPdf()
        }
        QuickCreateOptionRow(Icons.Filled.Badge, strings.scanIdCard) {
          onDismiss()
          onScanIdCard()
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) { Text(strings.cancel) }
    },
  )
}

@Composable
private fun QuickCreateOptionRow(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  label: String,
  onClick: () -> Unit,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val shape = RoundedCornerShape(12.dp)
  Surface(
    shape = shape,
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.28f)),
    modifier =
      Modifier.fillMaxWidth()
        .pocketPressScale(interactionSource, pressedScale = 0.97f)
        .clip(shape)
        .clickable(interactionSource = interactionSource, indication = androidx.compose.material3.ripple(), onClick = onClick),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.size(38.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(20.dp),
          )
        }
      }
      Text(
        label,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.weight(1f),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Icon(
        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
fun SinglePdfPickerDialog(
  title: String,
  pdfs: List<ManagedPdfEntity>,
  onPickPdf: (ManagedPdfEntity) -> Unit,
  onDismiss: () -> Unit,
) {
  val strings = LocalAppStrings.current
  AlertDialog(
    onDismissRequest = onDismiss,
    modifier = Modifier.testTag("single_pdf_picker_dialog"),
    title = { Text(title, fontWeight = FontWeight.Bold) },
    text = {
      if (pdfs.isEmpty()) {
        PocketEmptyStateCard(
          icon = Icons.Filled.PictureAsPdf,
          title = "No PDFs Available",
          subtitle = strings.noPdfsYet,
          seed = 81,
        )
      } else {
        LazyColumn(
          modifier = Modifier.height(290.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          items(pdfs, key = { it.id }) { pdf ->
            SketchCard(
              seed = pdf.id.toInt(),
              modifier = Modifier.fillMaxWidth(),
              onClick = { onPickPdf(pdf) },
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text(
                  text = pdf.displayName,
                  style = MaterialTheme.typography.titleSmall,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                PocketStatusPill(
                  text = "${pdf.pageCount}p",
                  containerColor = MaterialTheme.colorScheme.primaryContainer,
                  contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                )
              }
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) { Text(strings.cancel) }
    },
  )
}

@Composable
fun MultiPdfSelectDialog(
  title: String,
  pdfs: List<ManagedPdfEntity>,
  requireAtLeastTwo: Boolean,
  extraInputLabel: String?,
  extraInputDefault: String,
  confirmLabel: String,
  onConfirm: (List<ManagedPdfEntity>, String) -> Unit,
  onDismiss: () -> Unit,
) {
  val strings = LocalAppStrings.current
  val selectedIds = remember { mutableStateListOf<Long>() }
  var extraValue by remember { mutableStateOf(extraInputDefault) }
  val minRequired = if (requireAtLeastTwo) 2 else 1

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title, fontWeight = FontWeight.Bold) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (extraInputLabel != null) {
          OutlinedTextField(
            value = extraValue,
            onValueChange = { extraValue = it },
            label = { Text(extraInputLabel) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
        }
        if (pdfs.isEmpty()) {
          Text(strings.noPdfsYet)
        } else {
          LazyColumn(modifier = Modifier.height(220.dp)) {
            items(pdfs, key = { it.id }) { pdf ->
              val checked = pdf.id in selectedIds
              Row(
                modifier =
                  Modifier.fillMaxWidth()
                    .clickable { if (checked) selectedIds.remove(pdf.id) else selectedIds.add(pdf.id) }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Checkbox(
                  checked = checked,
                  onCheckedChange = { isChecked ->
                    if (isChecked) selectedIds.add(pdf.id) else selectedIds.remove(pdf.id)
                  },
                )
                Text(
                  text = "${pdf.displayName} (${pdf.pageCount}p)",
                  style = MaterialTheme.typography.bodyMedium,
                )
              }
            }
          }
        }
      }
    },
    confirmButton = {
      PocketActionButton(
        enabled = selectedIds.size >= minRequired,
        onClick = {
          val selected = pdfs.filter { it.id in selectedIds }
          onConfirm(selected, extraValue)
        },
        text = confirmLabel,
        modifier = Modifier.testTag("multi_pdf_confirm"),
      )
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text(strings.cancel) } },
  )
}

@Composable
fun IdCardScannerDialog(
  frontUri: Uri?,
  backUri: Uri?,
  onPickFront: () -> Unit,
  onPickBack: () -> Unit,
  onCreateIdPdf: () -> Unit,
  onDismiss: () -> Unit,
) {
  val strings = LocalAppStrings.current
  AlertDialog(
    onDismissRequest = onDismiss,
    modifier = Modifier.testTag("id_card_dialog"),
    title = { Text(strings.scanIdCard, fontWeight = FontWeight.Bold) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val frontContainer =
          rememberAnimatedSelectionColor(
            isSelected = frontUri != null,
            selectedColor = MaterialTheme.colorScheme.tertiaryContainer,
            normalColor = MaterialTheme.colorScheme.surfaceVariant,
          )
        val backContainer =
          rememberAnimatedSelectionColor(
            isSelected = backUri != null,
            selectedColor = MaterialTheme.colorScheme.tertiaryContainer,
            normalColor = MaterialTheme.colorScheme.surfaceVariant,
          )
        SketchCard(
          seed = 101,
          modifier = Modifier.fillMaxWidth(),
          containerColor = frontContainer,
          onClick = onPickFront,
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(strings.frontSide, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            PocketStatusPill(
              text = if (frontUri != null) "Ready" else strings.pickOrCapture,
              icon = if (frontUri != null) Icons.Filled.CheckCircle else Icons.Filled.CameraAlt,
              containerColor =
                if (frontUri != null) EmeraldSuccess.copy(alpha = 0.16f)
                else MaterialTheme.colorScheme.surface,
              contentColor = if (frontUri != null) EmeraldSuccess else MaterialTheme.colorScheme.primary,
            )
          }
        }

        SketchCard(
          seed = 102,
          modifier = Modifier.fillMaxWidth(),
          containerColor = backContainer,
          onClick = onPickBack,
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(strings.backSide, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            PocketStatusPill(
              text = if (backUri != null) "Ready" else strings.pickOrCapture,
              icon = if (backUri != null) Icons.Filled.CheckCircle else Icons.Filled.CameraAlt,
              containerColor =
                if (backUri != null) EmeraldSuccess.copy(alpha = 0.16f)
                else MaterialTheme.colorScheme.surface,
              contentColor = if (backUri != null) EmeraldSuccess else MaterialTheme.colorScheme.primary,
            )
          }
        }
      }
    },
    confirmButton = {
      PocketActionButton(
        enabled = frontUri != null || backUri != null,
        onClick = onCreateIdPdf,
        text = strings.createIdPdf,
        modifier = Modifier.testTag("create_id_pdf_button"),
      )
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text(strings.cancel) } },
  )
}

@Composable
fun PdfPasswordDialog(
  isLockMode: Boolean,
  pdfName: String,
  onConfirmPassword: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  val strings = LocalAppStrings.current
  var password by remember { mutableStateOf("") }
  val lockValidation =
    remember(isLockMode, password) {
      if (isLockMode) PdfPasswordPolicy.validateNewLockPassword(password)
      else PdfPasswordPolicy.ValidationResult.Valid
    }
  val isPwdError =
    isLockMode && password.isNotEmpty() && lockValidation is PdfPasswordPolicy.ValidationResult.Invalid

  AlertDialog(
    onDismissRequest = onDismiss,
    modifier = Modifier.testTag("pdf_password_dialog"),
    icon = {
      Icon(
        imageVector = if (isLockMode) Icons.Filled.Lock else Icons.Filled.LockOpen,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
      )
    },
    title = {
      Text(
        text = if (isLockMode) "${strings.lockPdf}: $pdfName" else "${strings.unlockPdf}: $pdfName",
        fontWeight = FontWeight.Bold,
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(strings.enterPassword, style = MaterialTheme.typography.bodySmall)
        OutlinedTextField(
          value = password,
          onValueChange = { password = it },
          label = { Text(if (isLockMode) strings.passwordHint else strings.enterPassword) },
          isError = isPwdError,
          supportingText =
            if (isLockMode) {
              {
                val hint =
                  if (lockValidation is PdfPasswordPolicy.ValidationResult.Invalid && password.isNotEmpty()) {
                    lockValidation.reason
                  } else {
                    "AES-256 encryption: use 8+ characters with mixed types."
                  }
                Text(hint)
              }
            } else null,
          singleLine = true,
          visualTransformation = PasswordVisualTransformation(),
          modifier = Modifier.fillMaxWidth().testTag("pdf_password_input"),
        )
      }
    },
    confirmButton = {
      PocketActionButton(
        enabled =
          if (isLockMode) lockValidation is PdfPasswordPolicy.ValidationResult.Valid
          else password.isNotEmpty(),
        onClick = { onConfirmPassword(password) },
        text = if (isLockMode) strings.confirmLock else strings.confirmUnlock,
        idleIcon = if (isLockMode) Icons.Filled.Lock else Icons.Filled.LockOpen,
        modifier = Modifier.testTag("pdf_password_confirm"),
      )
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text(strings.cancel) } },
  )
}

@Composable
fun FeatureRequestDialog(
  onSubmit: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  val strings = LocalAppStrings.current
  var text by remember { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = onDismiss,
    modifier = Modifier.testTag("feature_request_dialog"),
    title = { Text(strings.requestNewFeature, fontWeight = FontWeight.Bold) },
    text = {
      OutlinedTextField(
        value = text,
        onValueChange = { text = it },
        label = { Text(strings.featurePromptHint) },
        minLines = 3,
        maxLines = 5,
        modifier = Modifier.fillMaxWidth().testTag("feature_request_input"),
      )
    },
    confirmButton = {
      PocketActionButton(
        enabled = text.isNotBlank(),
        onClick = {
          onSubmit(text)
          onDismiss()
        },
        text = strings.submitRequest,
        modifier = Modifier.testTag("feature_request_submit"),
      )
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text(strings.cancel) } },
  )
}

@Composable
fun CompressionQualityDialog(
  fileName: String,
  originalSizeBytes: Long,
  onSelectQuality: (CompressionQuality) -> Unit,
  onDismiss: () -> Unit,
) {
  val strings = LocalAppStrings.current
  val origKb = (originalSizeBytes / 1024L).coerceAtLeast(1L)
  AlertDialog(
    onDismissRequest = onDismiss,
    modifier = Modifier.testTag("compression_quality_dialog"),
    title = { Text("Compress PDF Quality", fontWeight = FontWeight.Bold) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "\"$fileName\" • Original size: $origKb KB",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
          text = "Saves a new compressed copy without overwriting your original file.",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        CompressionQuality.entries.forEach { quality ->
          SketchCard(
            seed = quality.ordinal + 31,
            modifier =
              Modifier.fillMaxWidth()
                .testTag("compress_quality_${quality.name.lowercase()}"),
            onClick = { onSelectQuality(quality) },
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "${quality.label} Quality",
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.Bold,
                )
                Text(
                  text = quality.subtitle,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Icon(
                imageVector = Icons.Filled.Compress,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
              )
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) { Text(strings.cancel) }
    },
  )
}

@Composable
fun OcrSourceDialog(
  onExtractFromPdf: () -> Unit,
  onExtractFromImage: () -> Unit,
  onDismiss: () -> Unit,
) {
  val strings = LocalAppStrings.current
  AlertDialog(
    onDismissRequest = onDismiss,
    modifier = Modifier.testTag("ocr_source_dialog"),
    title = { Text("Offline OCR — Extract Text", fontWeight = FontWeight.Bold) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "Extract selectable, copyable text 100% offline on your device.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        QuickCreateOptionRow(Icons.Filled.Description, "Extract from a PDF Page") {
          onDismiss()
          onExtractFromPdf()
        }
        QuickCreateOptionRow(Icons.Filled.Image, "Extract from a Document Image / Photo") {
          onDismiss()
          onExtractFromImage()
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) { Text(strings.cancel) }
    },
  )
}

@Composable
fun OnboardingDialog(
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    modifier = Modifier.testTag("onboarding_dialog"),
    title = {
      Text(
        text = "Welcome to Pocket PDF",
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
      )
    },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text(
          text = "Read, edit, scan, and publish PDFs cleanly in one pocket studio.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SubtleEntranceBox(visible = true, delayMillis = 0) {
          OnboardingTipRow(
            icon = Icons.Filled.EditNote,
            title = "Complete PDF Editor",
            subtitle = "Add text, AI-matched fonts, signatures, highlights, drawings, and page edits.",
          )
        }
        SubtleEntranceBox(visible = true, delayMillis = 55) {
          OnboardingTipRow(
            icon = Icons.Filled.AutoStories,
            title = "Book Maker & OCR",
            subtitle = "Write formatted books or scan physical pages into searchable digital books.",
          )
        }
        SubtleEntranceBox(visible = true, delayMillis = 110) {
          OnboardingTipRow(
            icon = Icons.Filled.Shield,
            title = "Offline-First Privacy",
            subtitle = "Your documents stay private on-device with zero broad storage permissions.",
          )
        }
      }
    },
    confirmButton = {
      PocketActionButton(
        onClick = onDismiss,
        text = "Let's Go",
        idleIcon = Icons.Filled.Check,
        modifier = Modifier.testTag("onboarding_get_started"),
      )
    },
  )
}

@Composable
private fun OnboardingTipRow(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  title: String,
  subtitle: String,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(10.dp),
    verticalAlignment = Alignment.Top,
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = MaterialTheme.colorScheme.primary,
      modifier = Modifier.padding(top = 2.dp),
    )
    Column(modifier = Modifier.weight(1f)) {
      Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
      Text(
        subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}
