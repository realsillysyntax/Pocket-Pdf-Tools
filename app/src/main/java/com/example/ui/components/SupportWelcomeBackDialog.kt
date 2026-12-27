package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.LocalPocketThemeIdentity
import com.example.ui.theme.PocketActionButton
import com.example.ui.theme.PocketMotionSpecs
import com.example.ui.theme.rememberPrefersReducedMotion

private val SupportWelcomeIndigo = Color(0xFF6366F1)
private val SupportWelcomePurple = Color(0xFFA78BFA)

const val SUPPORT_WELCOME_BACK_MESSAGE =
  "You're amazing! Thank you for supporting Pocket PDF. Your kindness means the world to us. ❤️"

@Composable
fun SupportWelcomeBackDialog(
  onContinue: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val reducedMotion = rememberPrefersReducedMotion()
  val identity = LocalPocketThemeIdentity.current

  val cardAlpha = remember { Animatable(if (reducedMotion) 1f else 0f) }
  val cardScale = remember { Animatable(if (reducedMotion) 1f else 0.92f) }
  val heartScale = remember { Animatable(if (reducedMotion) 1f else 0.72f) }

  LaunchedEffect(reducedMotion) {
    if (reducedMotion) {
      cardAlpha.snapTo(1f)
      cardScale.snapTo(1f)
      heartScale.snapTo(1f)
    } else {
      cardAlpha.animateTo(
        targetValue = 1f,
        animationSpec =
          tween(
            durationMillis = PocketMotionSpecs.duration(220, reducedMotion),
            easing = FastOutSlowInEasing,
          ),
      )
    }
  }

  LaunchedEffect(reducedMotion) {
    if (!reducedMotion) {
      cardScale.animateTo(
        targetValue = 1f,
        animationSpec = spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMediumLow),
      )
    }
  }

  LaunchedEffect(reducedMotion) {
    if (!reducedMotion) {
      heartScale.animateTo(
        targetValue = 1f,
        animationSpec = spring(dampingRatio = 0.64f, stiffness = Spring.StiffnessMediumLow),
      )
    }
  }

  Dialog(
    onDismissRequest = onContinue,
    properties =
      DialogProperties(
        usePlatformDefaultWidth = false,
        dismissOnBackPress = true,
        dismissOnClickOutside = true,
      ),
  ) {
    Surface(
      shape = identity.cardShape,
      color = MaterialTheme.colorScheme.surfaceContainerLow,
      tonalElevation = 6.dp,
      border = BorderStroke(1.2.dp, SupportWelcomeIndigo.copy(alpha = 0.44f)),
      modifier =
        modifier
          .fillMaxWidth()
          .widthIn(max = 420.dp)
          .padding(horizontal = 24.dp)
          .graphicsLayer {
            alpha = cardAlpha.value
            scaleX = cardScale.value
            scaleY = cardScale.value
          }
          .testTag("support_welcome_back_dialog"),
    ) {
      Column(
        modifier =
          Modifier.fillMaxWidth()
            .drawBehind {
              drawCircle(
                brush =
                  Brush.radialGradient(
                    colors =
                      listOf(
                        SupportWelcomeIndigo.copy(alpha = 0.22f),
                        SupportWelcomePurple.copy(alpha = 0.08f),
                        Color.Transparent,
                      ),
                    center = Offset(size.width * 0.5f, size.height * 0.16f),
                    radius = size.maxDimension * 0.58f,
                  ),
                radius = size.maxDimension * 0.58f,
                center = Offset(size.width * 0.5f, size.height * 0.16f),
              )
            }
            .padding(horizontal = 24.dp, vertical = 26.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        Surface(
          shape = CircleShape,
          color = Color.Transparent,
          border = BorderStroke(1.2.dp, SupportWelcomePurple.copy(alpha = 0.52f)),
          modifier =
            Modifier.size(68.dp).graphicsLayer {
              scaleX = heartScale.value
              scaleY = heartScale.value
            },
        ) {
          Box(
            modifier =
              Modifier.background(
                Brush.linearGradient(
                  colors =
                    listOf(
                      SupportWelcomeIndigo.copy(alpha = 0.28f),
                      SupportWelcomePurple.copy(alpha = 0.20f),
                    ),
                ),
              ),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Rounded.Favorite,
              contentDescription = "Thank you for supporting Pocket PDF",
              tint = SupportWelcomePurple,
              modifier = Modifier.size(32.dp),
            )
          }
        }

        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = "Welcome Back",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
          )

          Text(
            text = SUPPORT_WELCOME_BACK_MESSAGE,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.testTag("support_welcome_back_message"),
          )
        }

        Spacer(Modifier.height(2.dp))

        PocketActionButton(
          onClick = onContinue,
          text = "Continue",
          shape = RoundedCornerShape(14.dp),
          colors =
            ButtonDefaults.buttonColors(
              containerColor = SupportWelcomeIndigo,
              contentColor = Color.White,
            ),
          modifier =
            Modifier.fillMaxWidth()
              .heightIn(min = 48.dp)
              .testTag("support_welcome_back_continue_button"),
        )
      }
    }
  }
}
