package com.example.ui.screens.about

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal object AboutCinemaPalette {
  val BgTop = Color(0xFF090B14)
  val BgMid = Color(0xFF0E1122)
  val BgBottom = Color(0xFF070910)
  val SurfaceCard = Color(0xFF12162A)
  val SurfaceElevated = Color(0xFF171B34)
  val SpotlightBg = Color(0xFF1C1738)
  val IndigoPrimary = Color(0xFF818CF8)
  val PurpleAccent = Color(0xFFA78BFA)
  val LavenderSoft = Color(0xFFD8CCFF)
  val BorderSubtle = Color(0xFF272C4D)
  val BorderAccent = Color(0xFF5D4DC4)
  val TextPrimary = Color(0xFFF3F4FA)
  val TextSecondary = Color(0xFFC2C8E0)
  val TextMuted = Color(0xFF8D96B8)
}

@Composable
internal fun AboutPocketPdfContent() {
  Column(
    modifier = Modifier.fillMaxWidth().testTag("about_content_column"),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(28.dp),
  ) {
    // Opening Hero
    Column(
      modifier = Modifier.fillMaxWidth().padding(top = 20.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      CinemaEyebrowPill(text = AboutCreditsContent.APP_BRAND_TITLE)
      Text(
        text = AboutCreditsContent.ABOUT_HEADING,
        style = MaterialTheme.typography.headlineLarge,
        fontWeight = FontWeight.Bold,
        color = AboutCinemaPalette.TextPrimary,
        textAlign = TextAlign.Center,
      )
      AboutCreditsContent.aboutOpeningParagraphs.forEach { paragraph ->
        Text(
          text = paragraph,
          style = MaterialTheme.typography.bodyLarge,
          lineHeight = 26.sp,
          color = AboutCinemaPalette.TextSecondary,
          textAlign = TextAlign.Center,
          modifier = Modifier.fillMaxWidth(0.95f),
        )
      }
    }

    CinemaSectionDivider()

    // Our Features
    Column(
      modifier = Modifier.fillMaxWidth(),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      CinemaSectionHeading(
        eyebrow = "WHAT WE BUILT",
        title = "Our Features",
      )
      AboutCreditsContent.aboutFeatureSections.forEach { feature ->
        AboutFeatureCard(feature = feature)
      }
    }

    CinemaSectionDivider()

    // Our Vision & Our Promise
    Column(
      modifier = Modifier.fillMaxWidth(),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      CinemaQuoteCard(
        title = AboutCreditsContent.VISION_TITLE,
        body = AboutCreditsContent.VISION_STATEMENT,
        testTag = "about_vision_card",
      )
      CinemaQuoteCard(
        title = AboutCreditsContent.PROMISE_TITLE,
        body = AboutCreditsContent.PROMISE_STATEMENT,
        testTag = "about_promise_card",
      )
    }

    CinemaSectionDivider()

    // FINAL SECTION: Team Members
    Column(
      modifier = Modifier.fillMaxWidth().testTag("about_team_final_section"),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      CinemaSectionHeading(
        eyebrow = "THE TEAM",
        title = AboutCreditsContent.TEAM_SECTION_TITLE,
      )
      AboutCreditsContent.teamMembers.forEach { member ->
        TeamMemberCard(member = member)
      }
      Spacer(Modifier.height(10.dp))
      Text(
        text = AboutCreditsContent.ABOUT_CLOSING_MESSAGE,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        color = AboutCinemaPalette.LavenderSoft,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
      )
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CreditsAndThanksContent() {
  Column(
    modifier = Modifier.fillMaxWidth().testTag("credits_content_column"),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(28.dp),
  ) {
    // Opening
    Column(
      modifier = Modifier.fillMaxWidth().padding(top = 20.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      CinemaEyebrowPill(text = AboutCreditsContent.APP_BRAND_TITLE)
      Text(
        text = AboutCreditsContent.CREDITS_OPENING_TITLE,
        style = MaterialTheme.typography.headlineLarge,
        fontWeight = FontWeight.Bold,
        color = AboutCinemaPalette.TextPrimary,
        textAlign = TextAlign.Center,
      )
      Text(
        text = AboutCreditsContent.CREDITS_SUBTITLE,
        style = MaterialTheme.typography.bodyLarge,
        lineHeight = 25.sp,
        color = AboutCinemaPalette.TextSecondary,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(0.92f),
      )
    }

    CinemaSectionDivider()

    // Our Contributors
    Column(
      modifier = Modifier.fillMaxWidth().testTag("credits_contributors_section"),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      CinemaSectionHeading(
        eyebrow = "WITH GRATITUDE",
        title = "Our Contributors",
      )
      FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        AboutCreditsContent.contributors.forEach { name ->
          ContributorCreditCard(name = name)
        }
      }
    }

    CinemaSectionDivider()

    // Special Thanks (Emon & Didarul)
    Column(
      modifier = Modifier.fillMaxWidth().testTag("credits_special_thanks_section"),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      CinemaSectionHeading(
        eyebrow = "HEARTFELT APPRECIATION",
        title = AboutCreditsContent.SPECIAL_THANKS_TITLE,
      )
      Surface(
        shape = RoundedCornerShape(20.dp),
        color = AboutCinemaPalette.SpotlightBg,
        border = BorderStroke(1.2.dp, AboutCinemaPalette.BorderAccent.copy(alpha = 0.78f)),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier =
            Modifier.fillMaxWidth()
              .background(
                Brush.verticalGradient(
                  colors =
                    listOf(
                      AboutCinemaPalette.PurpleAccent.copy(alpha = 0.14f),
                      Color.Transparent,
                    )
                )
              )
              .padding(horizontal = 20.dp, vertical = 22.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.Favorite,
            contentDescription = null,
            tint = AboutCinemaPalette.PurpleAccent,
            modifier = Modifier.size(28.dp),
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
          ) {
            AboutCreditsContent.specialThanksNames.forEach { honoree ->
              Surface(
                shape = RoundedCornerShape(14.dp),
                color = AboutCinemaPalette.IndigoPrimary.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, AboutCinemaPalette.PurpleAccent.copy(alpha = 0.6f)),
                modifier = Modifier.weight(1f),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                  horizontalArrangement = Arrangement.Center,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = AboutCinemaPalette.LavenderSoft,
                    modifier = Modifier.size(16.dp),
                  )
                  Spacer(Modifier.width(8.dp))
                  Text(
                    text = honoree,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = AboutCinemaPalette.TextPrimary,
                  )
                }
              }
            }
          }
          Text(
            text = AboutCreditsContent.SPECIAL_THANKS_MESSAGE,
            style = MaterialTheme.typography.bodyLarge,
            lineHeight = 25.sp,
            color = AboutCinemaPalette.TextSecondary,
            textAlign = TextAlign.Center,
          )
        }
      }
    }

    CinemaSectionDivider()

    // Global Supporters
    Column(
      modifier = Modifier.fillMaxWidth().testTag("credits_global_supporters_section"),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      CinemaSectionHeading(
        eyebrow = "AROUND THE WORLD",
        title = AboutCreditsContent.GLOBAL_SUPPORTERS_TITLE,
      )
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = AboutCinemaPalette.SurfaceCard,
        border = BorderStroke(1.dp, AboutCinemaPalette.BorderSubtle),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 20.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Surface(
            shape = CircleShape,
            color = AboutCinemaPalette.IndigoPrimary.copy(alpha = 0.14f),
            modifier = Modifier.size(44.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = Icons.Rounded.Language,
                contentDescription = null,
                tint = AboutCinemaPalette.IndigoPrimary,
                modifier = Modifier.size(22.dp),
              )
            }
          }
          Text(
            text = AboutCreditsContent.GLOBAL_SUPPORTERS_DESCRIPTION,
            style = MaterialTheme.typography.bodyLarge,
            lineHeight = 25.sp,
            color = AboutCinemaPalette.TextSecondary,
            textAlign = TextAlign.Center,
          )
        }
      }
    }

    CinemaSectionDivider()

    // Everyone Deserves Thanks
    Column(
      modifier = Modifier.fillMaxWidth().testTag("credits_everyone_thanks_section"),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      CinemaSectionHeading(
        eyebrow = "OUR COMMUNITY",
        title = AboutCreditsContent.EVERYONE_THANKS_TITLE,
      )
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = AboutCinemaPalette.SurfaceElevated,
        border = BorderStroke(1.dp, AboutCinemaPalette.BorderSubtle),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 20.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          AboutCreditsContent.everyoneThanksParagraphs.forEach { paragraph ->
            Text(
              text = paragraph,
              style = MaterialTheme.typography.bodyLarge,
              lineHeight = 25.sp,
              color = AboutCinemaPalette.TextSecondary,
              textAlign = TextAlign.Center,
            )
          }
        }
      }
    }

    CinemaSectionDivider()

    // Final Closing Screen
    Column(
      modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp).testTag("credits_final_closing_section"),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(
        text = AboutCreditsContent.CREDITS_CLOSING_LINE_1,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        color = AboutCinemaPalette.TextPrimary,
        textAlign = TextAlign.Center,
      )
      Text(
        text = AboutCreditsContent.CREDITS_CLOSING_LINE_2,
        style = MaterialTheme.typography.bodyLarge,
        color = AboutCinemaPalette.LavenderSoft,
        textAlign = TextAlign.Center,
      )
      Spacer(Modifier.height(4.dp))
      CinemaEyebrowPill(text = AboutCreditsContent.APP_BRAND_TITLE)
    }
  }
}

@Composable
private fun CinemaEyebrowPill(text: String) {
  Surface(
    shape = CircleShape,
    color = AboutCinemaPalette.IndigoPrimary.copy(alpha = 0.14f),
    border = BorderStroke(1.dp, AboutCinemaPalette.PurpleAccent.copy(alpha = 0.45f)),
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelLarge,
      fontWeight = FontWeight.SemiBold,
      letterSpacing = 0.8.sp,
      color = AboutCinemaPalette.LavenderSoft,
      modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
    )
  }
}

@Composable
private fun CinemaSectionHeading(
  eyebrow: String,
  title: String,
) {
  Column(
    modifier = Modifier.fillMaxWidth(),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    Text(
      text = eyebrow,
      style = MaterialTheme.typography.labelSmall,
      letterSpacing = 1.6.sp,
      fontWeight = FontWeight.SemiBold,
      color = AboutCinemaPalette.PurpleAccent,
      textAlign = TextAlign.Center,
    )
    Text(
      text = title,
      style = MaterialTheme.typography.headlineSmall,
      fontWeight = FontWeight.Bold,
      color = AboutCinemaPalette.TextPrimary,
      textAlign = TextAlign.Center,
    )
  }
}

@Composable
private fun CinemaSectionDivider() {
  HorizontalDivider(
    color = AboutCinemaPalette.IndigoPrimary.copy(alpha = 0.22f),
    modifier = Modifier.fillMaxWidth(0.55f).padding(vertical = 4.dp),
  )
}

@Composable
private fun AboutFeatureCard(feature: AboutFeatureSectionItem) {
  Surface(
    shape = RoundedCornerShape(18.dp),
    color = AboutCinemaPalette.SurfaceCard,
    border = BorderStroke(1.dp, AboutCinemaPalette.BorderSubtle),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = AboutCinemaPalette.IndigoPrimary.copy(alpha = 0.14f),
          border = BorderStroke(1.dp, AboutCinemaPalette.IndigoPrimary.copy(alpha = 0.35f)),
          modifier = Modifier.size(40.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = feature.icon,
              contentDescription = null,
              tint = AboutCinemaPalette.IndigoPrimary,
              modifier = Modifier.size(20.dp),
            )
          }
        }
        Text(
          text = feature.title,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          color = AboutCinemaPalette.TextPrimary,
        )
      }

      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        feature.highlights.forEach { bullet ->
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.CheckCircle,
              contentDescription = null,
              tint = AboutCinemaPalette.PurpleAccent.copy(alpha = 0.85f),
              modifier = Modifier.padding(top = 3.dp).size(15.dp),
            )
            Text(
              text = bullet,
              style = MaterialTheme.typography.bodyMedium,
              lineHeight = 22.sp,
              color = AboutCinemaPalette.TextSecondary,
              modifier = Modifier.weight(1f),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun CinemaQuoteCard(
  title: String,
  body: String,
  testTag: String,
) {
  Surface(
    shape = RoundedCornerShape(18.dp),
    color = AboutCinemaPalette.SurfaceElevated,
    border = BorderStroke(1.dp, AboutCinemaPalette.BorderAccent.copy(alpha = 0.42f)),
    modifier = Modifier.fillMaxWidth().testTag(testTag),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = AboutCinemaPalette.LavenderSoft,
        textAlign = TextAlign.Center,
      )
      Text(
        text = body,
        style = MaterialTheme.typography.bodyLarge,
        lineHeight = 25.sp,
        color = AboutCinemaPalette.TextSecondary,
        textAlign = TextAlign.Center,
      )
    }
  }
}

@Composable
private fun TeamMemberCard(member: TeamMemberEntry) {
  Surface(
    shape = RoundedCornerShape(18.dp),
    color = AboutCinemaPalette.SpotlightBg.copy(alpha = 0.85f),
    border = BorderStroke(1.dp, AboutCinemaPalette.BorderAccent.copy(alpha = 0.48f)),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Surface(
        shape = CircleShape,
        color = AboutCinemaPalette.IndigoPrimary.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, AboutCinemaPalette.PurpleAccent.copy(alpha = 0.55f)),
        modifier = Modifier.size(46.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = member.icon,
            contentDescription = null,
            tint = AboutCinemaPalette.LavenderSoft,
            modifier = Modifier.size(22.dp),
          )
        }
      }
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
          text = member.name,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          color = AboutCinemaPalette.TextPrimary,
        )
        Text(
          text = member.role,
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.SemiBold,
          color = AboutCinemaPalette.PurpleAccent,
        )
        Text(
          text = member.description,
          style = MaterialTheme.typography.bodySmall,
          lineHeight = 19.sp,
          color = AboutCinemaPalette.TextSecondary,
        )
      }
    }
  }
}

@Composable
private fun ContributorCreditCard(name: String) {
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = AboutCinemaPalette.SurfaceCard,
    border = BorderStroke(1.dp, AboutCinemaPalette.BorderSubtle),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Icon(
        imageVector = Icons.Rounded.Verified,
        contentDescription = null,
        tint = AboutCinemaPalette.IndigoPrimary.copy(alpha = 0.85f),
        modifier = Modifier.size(16.dp),
      )
      Text(
        text = name,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = AboutCinemaPalette.TextPrimary,
      )
    }
  }
}
