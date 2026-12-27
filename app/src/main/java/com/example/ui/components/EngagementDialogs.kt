package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.ui.theme.PocketActionButton
import com.example.ui.theme.PocketOutlinedActionButton

private val EngagementIndigoAccent = Color(0xFF4F46E5)
private val EngagementPurpleAccent = Color(0xFF7C3AED)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DefaultPdfReaderInvitationDialog(
  onMakeDefault: () -> Unit,
  onMaybeLater: () -> Unit,
  onDontAskAgain: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onMaybeLater,
    properties =
      DialogProperties(
        dismissOnBackPress = true,
        dismissOnClickOutside = true,
        usePlatformDefaultWidth = false,
      ),
    modifier =
      Modifier.fillMaxWidth()
        .widthIn(max = 420.dp)
        .padding(horizontal = 24.dp, vertical = 16.dp)
        .testTag("default_pdf_reader_dialog"),
    title = {
      EngagementDialogHeader(
        icon = Icons.Filled.PictureAsPdf,
        title = stringResource(R.string.default_pdf_title),
      )
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Text(
          text = stringResource(R.string.default_pdf_message),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
        )
        Column(
          modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          PocketActionButton(
            onClick = onMakeDefault,
            text = stringResource(R.string.default_pdf_confirm),
            idleIcon = Icons.Filled.PictureAsPdf,
            colors =
              ButtonDefaults.buttonColors(
                containerColor = EngagementIndigoAccent,
                contentColor = Color.White,
              ),
            modifier = Modifier.fillMaxWidth().testTag("default_pdf_confirm_button"),
          )
          FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            PocketOutlinedActionButton(
              onClick = onMaybeLater,
              text = stringResource(R.string.default_pdf_later),
              modifier = Modifier.testTag("default_pdf_later_button"),
            )
            TextButton(
              onClick = onDontAskAgain,
              modifier = Modifier.heightIn(min = 48.dp).testTag("default_pdf_never_button"),
            ) {
              Text(
                text = stringResource(R.string.default_pdf_never),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }
    },
    confirmButton = {},
  )
}

@Composable
fun SmartReviewInvitationDialog(
  onRatePocketPdf: () -> Unit,
  onMaybeLater: () -> Unit,
  onNeverAskAgain: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onMaybeLater,
    properties =
      DialogProperties(
        dismissOnBackPress = true,
        dismissOnClickOutside = true,
        usePlatformDefaultWidth = false,
      ),
    modifier =
      Modifier.fillMaxWidth()
        .widthIn(max = 420.dp)
        .padding(horizontal = 24.dp, vertical = 16.dp)
        .testTag("smart_review_dialog"),
    title = {
      EngagementDialogHeader(
        icon = Icons.Filled.Star,
        title = stringResource(R.string.review_title),
      )
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Text(
          text = stringResource(R.string.review_message),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
        )
        Column(
          modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          PocketActionButton(
            onClick = onRatePocketPdf,
            text = stringResource(R.string.review_rate_button),
            idleIcon = Icons.Filled.Star,
            colors =
              ButtonDefaults.buttonColors(
                containerColor = EngagementIndigoAccent,
                contentColor = Color.White,
              ),
            modifier = Modifier.fillMaxWidth().testTag("review_rate_button"),
          )
          PocketOutlinedActionButton(
            onClick = onMaybeLater,
            text = stringResource(R.string.review_maybe_later),
            modifier = Modifier.fillMaxWidth().testTag("review_later_button"),
          )
          TextButton(
            onClick = onNeverAskAgain,
            modifier = Modifier.heightIn(min = 48.dp).testTag("review_never_button"),
          ) {
            Text(
              text = stringResource(R.string.review_never_ask),
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    },
    confirmButton = {},
  )
}

@Composable
fun PlayStoreReviewFallbackDialog(
  onOpenPlayStore: () -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    properties =
      DialogProperties(
        dismissOnBackPress = true,
        dismissOnClickOutside = true,
        usePlatformDefaultWidth = false,
      ),
    modifier =
      Modifier.fillMaxWidth()
        .widthIn(max = 400.dp)
        .padding(horizontal = 24.dp, vertical = 16.dp)
        .testTag("review_play_store_fallback_dialog"),
    title = {
      EngagementDialogHeader(
        icon = Icons.Filled.Star,
        title = stringResource(R.string.review_fallback_title),
      )
    },
    text = {
      Text(
        text = stringResource(R.string.review_fallback_message),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
      )
    },
    confirmButton = {
      PocketActionButton(
        onClick = onOpenPlayStore,
        text = stringResource(R.string.review_open_play_store),
        idleIcon = Icons.Filled.Star,
        colors =
          ButtonDefaults.buttonColors(
            containerColor = EngagementIndigoAccent,
            contentColor = Color.White,
          ),
        modifier = Modifier.testTag("review_fallback_open_store_button"),
      )
    },
    dismissButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.heightIn(min = 48.dp).testTag("review_fallback_dismiss_button"),
      ) {
        Text("Not Now")
      }
    },
  )
}

@Composable
private fun EngagementDialogHeader(
  icon: ImageVector,
  title: String,
) {
  Column(
    modifier = Modifier.fillMaxWidth(),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Box(
      modifier =
        Modifier.size(54.dp)
          .clip(CircleShape)
          .background(Brush.linearGradient(listOf(EngagementIndigoAccent, EngagementPurpleAccent))),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = Color.White,
        modifier = Modifier.size(26.dp),
      )
    }
    Text(
      text = title,
      style = MaterialTheme.typography.titleLarge,
      fontWeight = FontWeight.Bold,
      textAlign = TextAlign.Center,
      color = MaterialTheme.colorScheme.onSurface,
    )
  }
}
