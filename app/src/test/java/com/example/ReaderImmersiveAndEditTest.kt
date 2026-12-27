package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.ManagedPdfEntity
import com.example.pdf.PdfViewerReadingMode
import com.example.ui.screens.PdfViewerScreen
import com.example.ui.theme.PocketPdfTheme
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReaderImmersiveAndEditTest {

  @get:Rule val composeTestRule = createAndroidComposeRule<ComponentActivity>()

  private lateinit var context: Context

  @Before
  fun setUp() {
    context = ApplicationProvider.getApplicationContext()
    PDFBoxResourceLoader.init(context)
  }

  private fun createSamplePdf(name: String, pages: Int = 4): File {
    val target = File(context.cacheDir, name)
    target.parentFile?.mkdirs()
    PDDocument().use { doc ->
      for (i in 1..pages) {
        val page = PDPage(PDRectangle.A4)
        doc.addPage(page)
        PDPageContentStream(doc, page).use { stream ->
          stream.beginText()
          stream.setFont(PDType1Font.HELVETICA_BOLD, 14f)
          stream.newLineAtOffset(56f, 740f)
          stream.showText("Immersive Reader Page $i")
          stream.endText()
        }
      }
      doc.save(target)
    }
    return target
  }

  private fun settle(ticks: Int = 12) {
    repeat(ticks) {
      ShadowLooper.idleMainLooper()
      Thread.sleep(10)
      composeTestRule.waitForIdle()
    }
  }

  @Test
  fun `immersive reading mode hides toolbars, expands viewport, reveals controls on tap, and exits cleanly via Exit or Back`() {
    val pdfFile = createSamplePdf("immersive_reader_test.pdf", pages = 4)
    try {
      val entity =
        ManagedPdfEntity(
          id = 801L,
          displayName = "Novel_Chapter_One.pdf",
          filePath = pdfFile.absolutePath,
          pageCount = 4,
          fileSizeBytes = pdfFile.length(),
        )
      val bitmap = Bitmap.createBitmap(595, 842, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.WHITE) }
      var backExitCount = 0

      composeTestRule.setContent {
        PocketPdfTheme(darkTheme = true) {
          androidx.activity.compose.BackHandler { backExitCount += 1 }
          PdfViewerScreen(
            pdf = entity,
            renderVersion = 1L,
            initialReadingMode = PdfViewerReadingMode.PAGINATED_HORIZONTAL,
            initialPageIndex = 1,
            onBack = { backExitCount += 1 },
            onRenderPage = { _, _ -> bitmap },
            onCheckEncrypted = { false },
            onPrintPdf = {},
            onExportPdf = { _, _ -> },
            onOpenEditor = {},
          )
        }
      }

      settle()

      // 1. Opening PDF gives clean reading UI without persistent Scroll/Swipe bar above PDF
      composeTestRule.onNodeWithTag("viewer_reading_mode_selector").assertDoesNotExist()
      composeTestRule.onNodeWithTag("viewer_top_bar").assertIsDisplayed()
      composeTestRule.onNodeWithTag("viewer_bottom_bar").assertIsDisplayed()
      composeTestRule.onNodeWithTag("viewer_edit_button").assertIsDisplayed().assertIsEnabled()
      composeTestRule.onNodeWithTag("viewer_mobile_view_button").assertIsDisplayed().assertIsEnabled()
      composeTestRule.onNodeWithTag("viewer_immersive_mode_button").assertIsDisplayed()

      val normalViewportHeight = composeTestRule.onNodeWithTag("viewer_page_viewport").getUnclippedBoundsInRoot().let {
        it.bottom - it.top
      }

      // 2. Enter Immersive Reading Mode -> hides top bar, bottom bar, and expands reading viewport
      composeTestRule.onNodeWithTag("viewer_immersive_mode_button").performClick()
      settle()

      composeTestRule.onNodeWithTag("viewer_top_bar").assertDoesNotExist()
      composeTestRule.onNodeWithTag("viewer_bottom_bar").assertDoesNotExist()
      composeTestRule.onNodeWithTag("viewer_prev_page").assertDoesNotExist()
      composeTestRule.onNodeWithTag("viewer_next_page").assertDoesNotExist()
      composeTestRule.onNodeWithTag("viewer_immersive_hint_pill").assertIsDisplayed()

      val immersiveViewportHeight = composeTestRule.onNodeWithTag("viewer_page_viewport").getUnclippedBoundsInRoot().let {
        it.bottom - it.top
      }
      assertTrue(
        "Expected immersive viewport ($immersiveViewportHeight) to be taller than normal viewport ($normalViewportHeight)",
        immersiveViewportHeight > normalViewportHeight,
      )

      // 3. Tapping the page reveals controls temporarily (including Edit, Mobile View, and Exit Reading Mode)
      composeTestRule.onNodeWithTag("viewer_page_viewport").performTouchInput { click() }
      composeTestRule.mainClock.advanceTimeBy(400L)
      settle()

      composeTestRule.onNodeWithTag("viewer_top_bar").assertIsDisplayed()
      composeTestRule.onNodeWithTag("viewer_bottom_bar").assertIsDisplayed()
      composeTestRule.onNodeWithTag("viewer_edit_button").assertIsDisplayed()
      composeTestRule.onNodeWithTag("viewer_mobile_view_button").assertIsDisplayed()
      composeTestRule.onNodeWithTag("viewer_exit_immersive_button").assertIsDisplayed()

      // Can exit cleanly via the accessible Exit Reading Mode button
      composeTestRule.onNodeWithTag("viewer_exit_immersive_button").performClick()
      settle()
      composeTestRule.onNodeWithTag("viewer_top_bar").assertIsDisplayed()
      composeTestRule.onNodeWithTag("viewer_exit_immersive_button").assertDoesNotExist()

      // Re-enter Immersive Mode and verify controls auto-hide after inactivity (>3200ms)
      composeTestRule.onNodeWithTag("viewer_immersive_mode_button").performClick()
      settle()
      composeTestRule.onNodeWithTag("viewer_page_viewport").performTouchInput { click() }
      composeTestRule.mainClock.advanceTimeBy(400L)
      settle()
      composeTestRule.onNodeWithTag("viewer_top_bar").assertIsDisplayed()

      composeTestRule.mainClock.advanceTimeBy(3600L)
      settle()
      composeTestRule.onNodeWithTag("viewer_top_bar").assertDoesNotExist()
      composeTestRule.onNodeWithTag("viewer_bottom_bar").assertDoesNotExist()

      // 4. System Back exits Immersive Reading Mode first without leaving the PDF viewer
      composeTestRule.runOnUiThread {
        composeTestRule.activity.onBackPressedDispatcher.onBackPressed()
      }
      settle()
      assertEquals(0, backExitCount)
      composeTestRule.onNodeWithTag("viewer_top_bar").assertIsDisplayed()
      composeTestRule.onNodeWithTag("viewer_bottom_bar").assertIsDisplayed()

      // Pressing Back again exits the PDF viewer via parent navigation backstack
      composeTestRule.runOnUiThread {
        composeTestRule.activity.onBackPressedDispatcher.onBackPressed()
      }
      settle()
      assertEquals(1, backExitCount)
    } finally {
      pdfFile.delete()
    }
  }

  @Test
  fun `bottom Edit opens real editor with exact reading position and Mobile View toggles separately`() {
    val pdfFile = createSamplePdf("edit_and_mobile_view.pdf", pages = 3)
    try {
      val entity =
        ManagedPdfEntity(
          id = 802L,
          displayName = "Workbook.pdf",
          filePath = pdfFile.absolutePath,
          pageCount = 3,
          fileSizeBytes = pdfFile.length(),
        )
      val bitmap = Bitmap.createBitmap(595, 842, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.WHITE) }
      var capturedPage = -1
      var capturedMode: PdfViewerReadingMode? = null
      var capturedMobileView: Boolean? = null

      composeTestRule.setContent {
        PocketPdfTheme(darkTheme = true) {
          PdfViewerScreen(
            pdf = entity,
            renderVersion = 1L,
            initialReadingMode = PdfViewerReadingMode.CONTINUOUS_VERTICAL,
            initialPageIndex = 2,
            onBack = {},
            onRenderPage = { _, _ -> bitmap },
            onCheckEncrypted = { false },
            onPrintPdf = {},
            onExportPdf = { _, _ -> },
            onOpenEditor = {},
            onOpenEditorWithPosition = { _, pageIdx, _, rMode, mobileView ->
              capturedPage = pageIdx
              capturedMode = rMode
              capturedMobileView = mobileView
            },
          )
        }
      }

      settle()

      // Both Edit and Mobile View are separately displayed and usable
      composeTestRule.onNodeWithTag("viewer_edit_button").assertIsDisplayed().assertIsEnabled()
      composeTestRule.onNodeWithTag("viewer_mobile_view_button").assertIsDisplayed().assertIsEnabled()

      // Switch reading mode through More Options sheet
      composeTestRule.onNodeWithTag("viewer_more_options_button").performClick()
      settle()
      composeTestRule.onNodeWithTag("viewer_reading_mode_selector").performScrollTo().assertIsDisplayed()
      composeTestRule.onNodeWithTag("viewer_mode_horizontal_swipe").performClick()
      settle()

      // Dismiss sheet via sheet immersive option or back
      composeTestRule.runOnUiThread {
        composeTestRule.activity.onBackPressedDispatcher.onBackPressed()
      }
      settle()
      composeTestRule.onNodeWithTag("viewer_page_viewport").assertIsDisplayed()

      // Toggle Mobile View and return to Page View
      composeTestRule.onNodeWithTag("viewer_mobile_view_button").performClick()
      settle()
      composeTestRule.onNodeWithTag("viewer_mobile_view_container").assertIsDisplayed()
      composeTestRule.onNodeWithText("Page View").assertIsDisplayed()
      composeTestRule.onNodeWithTag("viewer_mobile_view_button").performClick()
      settle()
      composeTestRule.onNodeWithTag("viewer_page_viewport").assertIsDisplayed()

      // Tap restored Edit button -> launches editor with exact page & reading mode
      composeTestRule.onNodeWithTag("viewer_edit_button").performClick()
      settle()
      assertEquals(2, capturedPage)
      assertEquals(PdfViewerReadingMode.PAGINATED_HORIZONTAL, capturedMode)
      assertEquals(false, capturedMobileView)
    } finally {
      pdfFile.delete()
    }
  }
}
