package com.example.ui.screens.about

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.ui.graphics.vector.ImageVector

enum class AboutCreditsPageType {
  ABOUT,
  CREDITS;

  companion object {
    fun fromRouteValue(value: String?): AboutCreditsPageType =
      entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: ABOUT
  }
}

data class AboutFeatureSectionItem(
  val title: String,
  val icon: ImageVector,
  val highlights: List<String>,
)

data class TeamMemberEntry(
  val name: String,
  val role: String,
  val description: String,
  val icon: ImageVector,
)

object AboutCreditsContent {

  const val APP_BRAND_TITLE = "Pocket PDF Tools"

  // About Pocket PDF Copy
  const val ABOUT_HEADING = "Your Documents. Your Control."
  val aboutOpeningParagraphs =
    listOf(
      "Pocket PDF is an all-in-one document companion designed to make working with PDFs and digital documents easier, smarter, and more convenient.",
      "From reading and editing PDFs to converting images and managing documents, Pocket PDF brings useful document tools together in one convenient place.",
    )

  val aboutFeatureSections =
    listOf(
      AboutFeatureSectionItem(
        title = "PDF Reader",
        icon = Icons.Rounded.AutoStories,
        highlights =
          listOf(
            "Comfortable PDF reading experience with Vertical Scroll, Swipe Pages, and Mobile Reading View.",
            "Smooth page navigation, double-tap and pinch zoom, and adaptable page fit modes.",
            "Easy document viewing with instant in-document search and text selection.",
          ),
      ),
      AboutFeatureSectionItem(
        title = "PDF Editor",
        icon = Icons.Rounded.EditNote,
        highlights =
          listOf(
            "Add and customize text or text boxes with font, size, color, and alignment controls.",
            "Edit supported PDF content, draw annotations, highlight, insert images, redact, and sign.",
            "Organize, reorder, rotate, insert, and delete PDF pages.",
            "Undo and redo editing actions reliably before saving.",
          ),
      ),
      AboutFeatureSectionItem(
        title = "Image to PDF",
        icon = Icons.Rounded.PhotoLibrary,
        highlights =
          listOf(
            "Convert images into clean PDF documents.",
            "Crop, rotate, adjust, and apply filters directly inside the studio.",
            "Organize and reorder pages before conversion.",
          ),
      ),
      AboutFeatureSectionItem(
        title = "OCR & Text Recognition",
        icon = Icons.Rounded.DocumentScanner,
        highlights =
          listOf(
            "Extract text from supported images and scanned documents with Photo to Text and Page OCR.",
            "Available offline and online recognition support.",
          ),
      ),
      AboutFeatureSectionItem(
        title = "Document Tools",
        icon = Icons.Rounded.Build,
        highlights =
          listOf(
            "Convenient PDF utilities including Merge, Split, Compress, Lock, Unlock, Smart Scan, ID Card Scan, and Print.",
            "Document conversion and viewing support across DOCX, PPT, JPG, Word, Excel, and PowerPoint.",
          ),
      ),
      AboutFeatureSectionItem(
        title = "AI-Powered Tools",
        icon = Icons.Rounded.AutoAwesome,
        highlights =
          listOf(
            "AI Smart Signature analyzes document pages to recommend natural signature placement and contrast-matched ink.",
            "AI Font Match detects nearby font style, size, and color so edited text blends smoothly.",
            "Cloud AI OCR assists Photo to Text extraction for complex scans when online, alongside offline recognition.",
          ),
      ),
    )

  const val VISION_TITLE = "Our Vision"
  const val VISION_STATEMENT =
    "To make document management simple, accessible, and convenient for everyone."

  const val PROMISE_TITLE = "Our Promise"
  const val PROMISE_STATEMENT =
    "We believe useful document tools should be easy to access, comfortable to use, and available whenever you need them."

  const val TEAM_SECTION_TITLE = "The People Behind Pocket PDF"
  val teamMembers =
    listOf(
      TeamMemberEntry(
        name = "Edgarworks",
        role = "Founder & Creator",
        description = "Product vision, design direction, and continuous refinement.",
        icon = Icons.Rounded.Person,
      ),
      TeamMemberEntry(
        name = "ChatGPT",
        role = "AI Development Assistant",
        description = "Ideas, engineering guidance, and iterative problem-solving support.",
        icon = Icons.Rounded.AutoAwesome,
      ),
      TeamMemberEntry(
        name = "Google AI Studio",
        role = "Development Platform",
        description = "Interactive build environment powering rapid engineering and delivery.",
        icon = Icons.Rounded.Code,
      ),
    )
  const val ABOUT_CLOSING_MESSAGE = "Built with passion. Improved with ideas. Made for everyone."

  // Credits & Special Thanks Copy
  const val CREDITS_OPENING_TITLE = "Behind Pocket PDF"
  const val CREDITS_SUBTITLE =
    "Every suggestion, every test, and every bit of support helped us improve."

  val contributors =
    listOf(
      "Asif",
      "Borshon",
      "Emon",
      "Imtiaz",
      "Md Jahid Hasan",
      "Shuvo",
      "Tonmoy",
      "Adil Ahonaf",
      "Didarul",
      "Maruf",
      "Mehedi",
      "Raju",
      "Shadhin Shahriar",
      "Majedul",
      "Tuhin",
      "Sezan",
    )

  const val SPECIAL_THANKS_TITLE = "Special Thanks"
  val specialThanksNames = listOf("Emon", "Didarul")
  const val SPECIAL_THANKS_MESSAGE =
    "Your support, feedback, and contribution made a special difference to the Pocket PDF journey. Thank you!"

  const val GLOBAL_SUPPORTERS_TITLE = "Global Supporters"
  const val GLOBAL_SUPPORTERS_DESCRIPTION =
    "Special thanks to everyone from different countries around the world who supported Pocket PDF through feedback, encouragement, testing, and valuable suggestions. Your support means a lot to us."

  const val EVERYONE_THANKS_TITLE = "Everyone Deserves Thanks"
  val everyoneThanksParagraphs =
    listOf(
      "Whether you tested the app, reported a bug, suggested an improvement, shared feedback, or simply encouraged us — every contribution matters.",
      "Pocket PDF would not be the same without your support.",
      "Thank you for being part of our journey.",
    )

  const val CREDITS_CLOSING_LINE_1 = "Made with passion. Supported by people. Improved together."
  const val CREDITS_CLOSING_LINE_2 = "Thank you for being part of Pocket PDF."
}
