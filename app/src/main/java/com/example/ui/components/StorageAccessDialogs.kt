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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.storage.StorageAccessStatus
import com.example.ui.theme.PocketActionButton
import com.example.ui.theme.SubtleEntranceBox

private val StorageIndigoAccent = Color(0xFF4F46E5)
private val StoragePurpleAccent = Color(0xFF7C3AED)

@Composable
fun StorageAccessPermissionDialog(
  onAllowStorageAccess: () -> Unit,
  onNotNow: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onNotNow,
    modifier = Modifier.testTag("storage_permission_dialog"),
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
                  listOf(StorageIndigoAccent, StoragePurpleAccent)
                )
              ),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Rounded.FolderOpen,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(28.dp),
          )
        }
        Text(
          text = "Allow Storage & File Access",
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
            "Choose a folder on your device so Pocket PDF can save exported PDFs and read your documents seamlessly.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SubtleEntranceBox(visible = true, delayMillis = 0) {
          StorageBenefitRow(
            icon = Icons.Rounded.CreateNewFolder,
            title = "Storage Permission",
            subtitle = "Save exported PDFs, scans, and conversions directly to your chosen folder.",
          )
        }
        SubtleEntranceBox(visible = true, delayMillis = 45) {
          StorageBenefitRow(
            icon = Icons.Rounded.FolderOpen,
            title = "File Access Permission",
            subtitle = "Open and import PDFs from that folder offline without picking one by one.",
          )
        }
        SubtleEntranceBox(visible = true, delayMillis = 90) {
          StorageBenefitRow(
            icon = Icons.Rounded.Shield,
            title = "Scoped Privacy & Safe Saving",
            subtitle = "Only the folder you choose is accessed, and existing files are never overwritten.",
          )
        }
      }
    },
    confirmButton = {
      PocketActionButton(
        onClick = onAllowStorageAccess,
        text = "Allow Storage & Access",
        idleIcon = Icons.Rounded.FolderOpen,
        colors =
          ButtonDefaults.buttonColors(
            containerColor = StorageIndigoAccent,
            contentColor = Color.White,
          ),
        modifier = Modifier.testTag("storage_permission_allow_button"),
      )
    },
    dismissButton = {
      TextButton(
        onClick = onNotNow,
        modifier = Modifier.heightIn(min = 48.dp).testTag("storage_permission_not_now_button"),
      ) {
        Text("Not Now")
      }
    },
  )
}

@Composable
private fun StorageBenefitRow(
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
      color = StorageIndigoAccent.copy(alpha = 0.12f),
      modifier = Modifier.size(34.dp),
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = StorageIndigoAccent,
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
fun StorageAccessStatusSection(
  status: StorageAccessStatus,
  onRequestStorageAccess: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(14.dp),
    color =
      if (status.hasStoragePermission) StorageIndigoAccent.copy(alpha = 0.08f)
      else MaterialTheme.colorScheme.surfaceContainerLow,
    border =
      BorderStroke(
        1.dp,
        if (status.hasStoragePermission) StorageIndigoAccent.copy(alpha = 0.30f)
        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
      ),
    modifier = modifier.fillMaxWidth().testTag("storage_access_status_card"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Icon(
          imageVector =
            if (status.hasStoragePermission) Icons.Rounded.CheckCircle
            else Icons.Rounded.Lock,
          contentDescription = null,
          tint =
            if (status.hasStoragePermission) StorageIndigoAccent
            else MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(20.dp),
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text =
              if (status.hasStoragePermission) "Storage & File Access Granted"
              else "Storage & File Access",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
          )
          Text(
            text =
              if (status.hasStoragePermission) {
                "Connected folder: ${status.grantedFolderName ?: "Device Folder"} • Existing permission preserved."
              } else {
                "Grant scoped folder permission to read PDFs and save exports seamlessly."
              },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      if (!status.hasStoragePermission) {
        PocketActionButton(
          onClick = onRequestStorageAccess,
          text = "Allow Storage & Access",
          idleIcon = Icons.Rounded.FolderOpen,
          colors =
            ButtonDefaults.buttonColors(
              containerColor = StorageIndigoAccent,
              contentColor = Color.White,
            ),
          modifier = Modifier.fillMaxWidth().testTag("storage_settings_allow_button"),
        )
      }
    }
  }
}
