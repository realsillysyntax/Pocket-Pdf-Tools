package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.FileDownloadDone
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.TipsAndUpdates
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AppNotificationEntity
import com.example.notifications.NotificationCategory
import com.example.notifications.NotificationPermissionStatus
import com.example.notifications.formatNotificationTimestamp
import com.example.ui.theme.PocketActionButton
import com.example.ui.theme.PocketBounceIconButton
import com.example.ui.theme.PocketMotionSpecs
import com.example.ui.theme.SketchDivider
import com.example.ui.theme.SubtleEntranceBox
import com.example.ui.theme.pocketPressScale
import com.example.ui.theme.rememberPrefersReducedMotion

private val IndigoAccent = Color(0xFF4F46E5)
private val PurpleAccent = Color(0xFF7C3AED)

private enum class NotificationFilter(val label: String) {
  ALL("All"),
  UNREAD("Unread"),
  TASKS("Tasks"),
  EXPORTS("Exports"),
  UPDATES("Updates"),
  REWARDS("Rewards"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationCenterScreen(
  notifications: List<AppNotificationEntity>,
  unreadCount: Int,
  permissionStatus: NotificationPermissionStatus,
  onBack: () -> Unit,
  onNotificationClick: (AppNotificationEntity) -> Unit,
  onMarkAsRead: (Long) -> Unit,
  onMarkAllAsRead: () -> Unit,
  onDeleteNotification: (Long) -> Unit,
  onClearAll: () -> Unit,
  onOpenNotificationSettings: () -> Unit,
  onRequestEnableNotifications: () -> Unit,
  onOpenAndroidNotificationSettings: () -> Unit,
) {
  val reducedMotion = rememberPrefersReducedMotion()
  var selectedFilter by remember { mutableStateOf(NotificationFilter.ALL) }
  var hasEntered by remember { mutableStateOf(false) }
  LaunchedEffect(Unit) { hasEntered = true }

  val filteredItems =
    remember(notifications, selectedFilter) {
      when (selectedFilter) {
        NotificationFilter.ALL -> notifications
        NotificationFilter.UNREAD -> notifications.filter { !it.isRead }
        NotificationFilter.TASKS ->
          notifications.filter {
            val cat = NotificationCategory.fromId(it.categoryId)
            cat == NotificationCategory.CONVERSION ||
              cat == NotificationCategory.COMPRESSION ||
              cat == NotificationCategory.OCR ||
              cat == NotificationCategory.ALERT
          }
        NotificationFilter.EXPORTS ->
          notifications.filter {
            NotificationCategory.fromId(it.categoryId) == NotificationCategory.EXPORT
          }
        NotificationFilter.UPDATES ->
          notifications.filter {
            NotificationCategory.fromId(it.categoryId) == NotificationCategory.UPDATE
          }
        NotificationFilter.REWARDS ->
          notifications.filter {
            val cat = NotificationCategory.fromId(it.categoryId)
            cat == NotificationCategory.REWARD || cat == NotificationCategory.REMINDER
          }
      }
    }

  Scaffold(
    containerColor = Color.Transparent,
    contentWindowInsets = WindowInsets.safeDrawing,
    topBar = {
      Column {
        TopAppBar(
          windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top),
          colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
          navigationIcon = {
            PocketBounceIconButton(
              onClick = onBack,
              modifier = Modifier.size(48.dp).testTag("notif_back_button"),
            ) {
              Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
          },
          title = {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(
                text = "Notifications",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              if (unreadCount > 0) {
                Surface(
                  shape = RoundedCornerShape(999.dp),
                  color = IndigoAccent,
                ) {
                  Text(
                    text = "$unreadCount",
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                  )
                }
              }
            }
          },
          actions = {
            if (unreadCount > 0) {
              PocketBounceIconButton(
                onClick = onMarkAllAsRead,
                modifier = Modifier.size(48.dp).testTag("notif_mark_all_read_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.DoneAll,
                  contentDescription = "Mark all as read",
                  tint = IndigoAccent,
                )
              }
            }
            if (notifications.isNotEmpty()) {
              PocketBounceIconButton(
                onClick = onClearAll,
                modifier = Modifier.size(48.dp).testTag("notif_clear_all_button"),
              ) {
                Icon(
                  imageVector = Icons.Outlined.DeleteSweep,
                  contentDescription = "Clear all notifications",
                )
              }
            }
            PocketBounceIconButton(
              onClick = onOpenNotificationSettings,
              modifier = Modifier.size(48.dp).testTag("notif_open_settings_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.Settings,
                contentDescription = "Notification settings",
              )
            }
          },
        )
        SketchDivider(seed = 83)
      }
    },
  ) { innerPadding ->
    Box(
      modifier = Modifier.fillMaxSize().padding(innerPadding).consumeWindowInsets(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      LazyColumn(
        modifier = Modifier.fillMaxSize().widthIn(max = 680.dp).testTag("notification_center_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        // Non-intrusive notice when Android system notification permission is off
        if (!permissionStatus.canPostSystemNotifications) {
          item(key = "os_permission_notice") {
            SubtleEntranceBox(visible = hasEntered, delayMillis = 0) {
              Surface(
                shape = RoundedCornerShape(16.dp),
                color = IndigoAccent.copy(alpha = 0.09f),
                border = BorderStroke(1.dp, IndigoAccent.copy(alpha = 0.30f)),
                modifier = Modifier.fillMaxWidth().testTag("notif_denied_status_card"),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(14.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                  Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = IndigoAccent.copy(alpha = 0.16f),
                    modifier = Modifier.size(40.dp),
                  ) {
                    Box(contentAlignment = Alignment.Center) {
                      Icon(
                        imageVector = Icons.Outlined.NotificationsOff,
                        contentDescription = null,
                        tint = IndigoAccent,
                        modifier = Modifier.size(20.dp),
                      )
                    }
                  }
                  Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                  ) {
                    Text(
                      text = "System alerts are turned off",
                      style = MaterialTheme.typography.titleSmall,
                      fontWeight = FontWeight.Bold,
                    )
                    Text(
                      text =
                        when {
                          permissionStatus.canRequestRuntimePermission && permissionStatus.shouldShowRationale ->
                            "Permission was denied earlier. Tap Enable to turn on alerts; your In-App Notification Center keeps everything either way."
                          permissionStatus.canRequestRuntimePermission ->
                            "Enable alerts so finished PDF conversions, exports, OCR & updates appear in your shade."
                          permissionStatus.isPermanentlyDenied ->
                            "System permission was denied in Android. Open Android Settings anytime to re-enable alerts."
                          else ->
                            "Your In-App Notification Center still saves every conversion, export, OCR & reward update."
                        },
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  if (permissionStatus.canRequestRuntimePermission) {
                    PocketActionButton(
                      onClick = onRequestEnableNotifications,
                      text = "Enable",
                      colors =
                        ButtonDefaults.buttonColors(
                          containerColor = IndigoAccent,
                          contentColor = Color.White,
                        ),
                      contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                      modifier = Modifier.testTag("notif_banner_enable_button"),
                    )
                  } else {
                    TextButton(
                      onClick = onOpenAndroidNotificationSettings,
                      modifier = Modifier.testTag("notif_banner_os_settings_button"),
                    ) {
                      Text(
                        text = "Settings",
                        color = IndigoAccent,
                        fontWeight = FontWeight.Bold,
                      )
                    }
                  }
                }
              }
            }
          }
        }

        // Category Filter Row
        item(key = "filter_row") {
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            NotificationFilter.entries.forEach { filter ->
              val selected = selectedFilter == filter
              FilterChip(
                selected = selected,
                onClick = { selectedFilter = filter },
                label = {
                  val suffix =
                    if (filter == NotificationFilter.UNREAD && unreadCount > 0) " ($unreadCount)"
                    else ""
                  Text("${filter.label}$suffix")
                },
                colors =
                  FilterChipDefaults.filterChipColors(
                    selectedContainerColor = IndigoAccent.copy(alpha = 0.16f),
                    selectedLabelColor = IndigoAccent,
                  ),
                modifier = Modifier.testTag("notif_filter_${filter.name.lowercase()}"),
              )
            }
          }
        }

        if (filteredItems.isEmpty()) {
          item(key = "empty_state") {
            NotificationEmptyStateCard(
              isFiltered = selectedFilter != NotificationFilter.ALL,
              onShowAll = { selectedFilter = NotificationFilter.ALL },
            )
          }
        } else {
          items(filteredItems, key = { it.id }) { item ->
            NotificationItemCard(
              item = item,
              reducedMotion = reducedMotion,
              onClick = { onNotificationClick(item) },
              onMarkRead = { onMarkAsRead(item.id) },
              onDelete = { onDeleteNotification(item.id) },
              modifier = Modifier.animateItem(),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun NotificationItemCard(
  item: AppNotificationEntity,
  reducedMotion: Boolean,
  onClick: () -> Unit,
  onMarkRead: () -> Unit,
  onDelete: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val category = remember(item.categoryId) { NotificationCategory.fromId(item.categoryId) }
  val interactionSource = remember { MutableInteractionSource() }
  val containerColor by
    animateColorAsState(
      targetValue =
        if (!item.isRead) IndigoAccent.copy(alpha = 0.08f)
        else MaterialTheme.colorScheme.surfaceContainerLow,
      animationSpec = tween(PocketMotionSpecs.duration(180, reducedMotion)),
      label = "notif_card_bg",
    )
  val borderColor by
    animateColorAsState(
      targetValue =
        if (!item.isRead) IndigoAccent.copy(alpha = 0.38f)
        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
      animationSpec = tween(PocketMotionSpecs.duration(180, reducedMotion)),
      label = "notif_card_border",
    )
  val accentColor =
    when (category) {
      NotificationCategory.ALERT -> MaterialTheme.colorScheme.error
      NotificationCategory.UPDATE,
      NotificationCategory.REWARD -> PurpleAccent
      else -> IndigoAccent
    }
  val shape = RoundedCornerShape(16.dp)

  Surface(
    shape = shape,
    color = containerColor,
    border = BorderStroke(if (!item.isRead) 1.3.dp else 1.dp, borderColor),
    modifier =
      modifier
        .fillMaxWidth()
        .pocketPressScale(interactionSource, pressedScale = 0.98f, reducedMotion = reducedMotion)
        .clip(shape)
        .clickable(
          interactionSource = interactionSource,
          indication = ripple(),
          role = Role.Button,
          onClick = onClick,
        )
        .testTag("notif_card_${item.id}"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      verticalAlignment = Alignment.Top,
    ) {
      // Category icon badge
      Box(modifier = Modifier.padding(top = 2.dp)) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = accentColor.copy(alpha = if (!item.isRead) 0.16f else 0.10f),
          modifier = Modifier.size(42.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = categoryIcon(category),
              contentDescription = category.displayLabel,
              tint = accentColor,
              modifier = Modifier.size(21.dp),
            )
          }
        }
        if (!item.isRead) {
          Box(
            modifier =
              Modifier.align(Alignment.TopEnd)
                .size(10.dp)
                .clip(CircleShape)
                .background(PurpleAccent)
                .testTag("notif_unread_dot_${item.id}")
          )
        }
      }

      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Surface(
            shape = RoundedCornerShape(999.dp),
            color = accentColor.copy(alpha = 0.12f),
          ) {
            Text(
              text = category.displayLabel,
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.SemiBold,
              color = accentColor,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            )
          }
          Text(
            text = formatNotificationTimestamp(item.createdAtMs),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        Text(
          text = item.title,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = if (!item.isRead) FontWeight.Bold else FontWeight.SemiBold,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )

        Text(
          text = item.message,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 3,
          overflow = TextOverflow.Ellipsis,
        )

        Row(
          modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Text(
              text = item.actionLabel ?: "Open",
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.Bold,
              color = accentColor,
            )
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
              contentDescription = null,
              tint = accentColor,
              modifier = Modifier.size(16.dp),
            )
          }

          Row(verticalAlignment = Alignment.CenterVertically) {
            AnimatedVisibility(visible = !item.isRead) {
              PocketBounceIconButton(
                onClick = onMarkRead,
                modifier = Modifier.size(48.dp).testTag("notif_mark_read_${item.id}"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Check,
                  contentDescription = "Mark as read",
                  tint = IndigoAccent,
                  modifier = Modifier.size(18.dp),
                )
              }
            }
            PocketBounceIconButton(
              onClick = onDelete,
              modifier = Modifier.size(48.dp).testTag("notif_delete_${item.id}"),
            ) {
              Icon(
                imageVector = Icons.Rounded.DeleteOutline,
                contentDescription = "Clear notification",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun NotificationEmptyStateCard(
  isFiltered: Boolean,
  onShowAll: () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    border = BorderStroke(1.dp, IndigoAccent.copy(alpha = 0.22f)),
    modifier = Modifier.fillMaxWidth().padding(top = 18.dp).testTag("notif_empty_state"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 32.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Box(
        modifier =
          Modifier.size(64.dp)
            .clip(CircleShape)
            .background(
              Brush.linearGradient(
                listOf(IndigoAccent.copy(alpha = 0.16f), PurpleAccent.copy(alpha = 0.18f))
              )
            ),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.Rounded.NotificationsNone,
          contentDescription = null,
          tint = IndigoAccent,
          modifier = Modifier.size(32.dp),
        )
      }
      Text(
        text = if (isFiltered) "No matching notifications" else "You're all caught up",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
      )
      Text(
        text =
          if (isFiltered) "No notifications match this filter right now."
          else
            "Completed PDF conversions, compressions, OCR scans, exports, updates & rewards will appear here.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      if (isFiltered) {
        Spacer(Modifier.height(4.dp))
        PocketActionButton(
          onClick = onShowAll,
          text = "Show All Notifications",
          colors = ButtonDefaults.buttonColors(containerColor = IndigoAccent, contentColor = Color.White),
        )
      }
    }
  }
}

private fun categoryIcon(category: NotificationCategory): ImageVector =
  when (category) {
    NotificationCategory.CONVERSION -> Icons.Rounded.SwapHoriz
    NotificationCategory.COMPRESSION -> Icons.Rounded.Compress
    NotificationCategory.OCR -> Icons.Rounded.DocumentScanner
    NotificationCategory.EXPORT -> Icons.Rounded.FileDownloadDone
    NotificationCategory.UPDATE -> Icons.Rounded.SystemUpdate
    NotificationCategory.REWARD -> Icons.Rounded.CardGiftcard
    NotificationCategory.REMINDER -> Icons.Rounded.TipsAndUpdates
    NotificationCategory.ALERT -> Icons.Rounded.WarningAmber
  }
