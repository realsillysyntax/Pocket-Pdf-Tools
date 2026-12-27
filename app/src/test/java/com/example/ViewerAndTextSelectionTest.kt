package com.example

import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.ManagedPdfEntity
import com.example.pdf.PageTextClassification
import com.example.pdf.PdfContentTextEditor
import com.example.pdf.PdfEditorEngine
import com.example.pdf.PdfEngine
import com.example.pdf.PdfPageTextAnalysis
import com.example.pdf.PdfWordBox
import com.example.ui.components.PdfTextSelectionMath
import com.example.ui.screens.PdfViewerScreen
import com.example.ui.theme.PocketPdfTheme
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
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
class ViewerAndTextSelectionTest {

  @get:Rule val composeTestRule = createComposeRule()

  private lateinit var context: Context
  private lateinit var pdfEngine: PdfEngine
  private lateinit var editorEngine: PdfEditorEngine

  @Before
  fun setup() {
    context = ApplicationProvider.getApplicationContext()
    PDFBoxResourceLoader.init(context)
    pdfEngine = PdfEngine(context)
    editorEngine = PdfEditorEngine(context)
  }

  private fun createDigitalTwoPagePdf(file: File): File {
    PDDocument().use { doc ->
      val p1 = PDPage(PDRectangle.A4)
      doc.addPage(p1)
      PDPageContentStream(doc, p1).use { stream ->
        stream.beginText()
        stream.setFont(PDType1Font.HELVETICA_BOLD, 16f)
        stream.newLineAtOffset(56f, 750f)
        stream.showText("Quarter One Financial Summary")
        stream.endText()

        stream.beginText()
        stream.setFont(PDType1Font.HELVETICA, 12f)
        stream.setLeading(18f)
        stream.newLineAtOffset(56f, 710f)
        stream.showText("Alpha Beta Gamma line one text.")
        stream.newLine()
        stream.showText("Delta Epsilon Zeta line two text.")
        stream.endText()
      }

      val p2 = PDPage(PDRectangle.A4)
      doc.addPage(p2)
      PDPageContentStream(doc, p2).use { stream ->
        stream.beginText()
        stream.setFont(PDType1Font.HELVETICA_BOLD, 15f)
        stream.newLineAtOffset(56f, 750f)
        stream.showText("Appendix Section TargetNeedle Verification")
        stream.endText()

        stream.beginText()
        stream.setFont(PDType1Font.HELVETICA, 12f)
        stream.newLineAtOffset(56f, 715f)
        stream.showText("Detailed breakdown on second page.")
        stream.endText()
      }
      doc.save(file)
    }
    return file
  }

  private fun createScannedImageOnlyPdf(file: File): File {
    val bmp = Bitmap.createBitmap(420, 600, Bitmap.Config.ARGB_8888)
    Canvas(bmp).apply {
      drawColor(Color.WHITE)
      val p = Paint().apply { color = Color.DKGRAY; textSize = 28f }
      drawText("Scanned Receipt Total", 30f, 120f, p)
    }
    PDDocument().use { doc ->
      val page = PDPage(PDRectangle.A4)
      doc.addPage(page)
      val img = JPEGFactory.createFromImage(doc, bmp, 0.85f)
      PDPageContentStream(doc, page).use { stream ->
        stream.drawImage(img, 0f, 0f, page.mediaBox.width, page.mediaBox.height)
      }
      doc.save(file)
    }
    bmp.recycle()
    return file
  }

  private fun settleCompose(ticks: Int = 25) {
    repeat(ticks) {
      ShadowLooper.idleMainLooper()
      Thread.sleep(15)
      composeTestRule.waitForIdle()
    }
  }

  @Test
  fun `default viewer uses fit-width continuous vertical layout, two bottom actions, search highlightBoxes, and jump to page`() {
    val pdfFile = createDigitalTwoPagePdf(File(context.cacheDir, "viewer_search_default.pdf"))
    try {
      // 1. Verify PdfEngine.searchTextInPdf populates highlightBoxes on match
      val matches = runBlocking { pdfEngine.searchTextInPdf(pdfFile, "TargetNeedle") }
      assertEquals(1, matches.size)
      assertEquals(1, matches[0].pageIndex)
      assertTrue("Expected non-empty word highlight boxes", matches[0].highlightBoxes.isNotEmpty())
      val box = matches[0].highlightBoxes.first()
      assertTrue(box.normLeft in 0f..1f && box.normRight > box.normLeft)
      assertTrue(box.normTop in 0f..1f && box.normBottom > box.normTop)

      val entity =
        ManagedPdfEntity(
          id = 11L,
          displayName = "Report_2026_Long_Document_Name.pdf",
          filePath = pdfFile.absolutePath,
          pageCount = 2,
          fileSizeBytes = pdfFile.length(),
        )
      val pageBmp = Bitmap.createBitmap(595, 842, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.WHITE) }

      composeTestRule.setContent {
        PocketPdfTheme {
          PdfViewerScreen(
            pdf = entity,
            renderVersion = 1L,
            onBack = {},
            onRenderPage = { _, _ -> pageBmp },
            onCheckEncrypted = { false },
            onPrintPdf = {},
            onExportPdf = { _, _ -> },
            onOpenEditor = {},
            onSearchPdf = { doc, q -> pdfEngine.searchTextInPdf(File(doc.filePath), q) },
            onExtractPageAnalysis = { doc, idx -> editorEngine.inspectPageText(File(doc.filePath), idx, 0) },
          )
        }
      }

      settleCompose(15)
      composeTestRule.onNodeWithTag("viewer_vertical_viewport").assertIsDisplayed()
      composeTestRule.onNodeWithTag("viewer_mobile_view_button").assertIsDisplayed()
      composeTestRule.onNodeWithTag("viewer_edit_button").assertIsDisplayed()
      composeTestRule.onNodeWithTag("viewer_reading_mode_selector").assertDoesNotExist()
      composeTestRule.onNodeWithTag("viewer_page_subtitle").assertDoesNotExist()
      composeTestRule.onNodeWithTag("viewer_search_button").assertIsDisplayed().performClick()
      composeTestRule.waitForIdle()

      composeTestRule.onNodeWithTag("viewer_search_input").performTextInput("TargetNeedle")
      settleCompose(25)

      // Match counter & automatic jump to Page 2 shown in transient side indicator
      composeTestRule.onNodeWithText("1/1").assertIsDisplayed()
      composeTestRule.onNodeWithTag("viewer_side_page_indicator").assertIsDisplayed()
      composeTestRule.onNodeWithText("2 / 2").assertIsDisplayed()
    } finally {
      pdfFile.delete()
    }
  }

  @Test
  fun `digital PDF extracts words cleanly, expands handle selection ranges, copies exact string, and Mobile View reflows without OCR`() {
    val pdfFile = createDigitalTwoPagePdf(File(context.cacheDir, "viewer_words_mobile.pdf"))
    try {
      // 1. Verify PdfContentTextEditor extracts word-level boxes & MobileReflow joins cleanly
      val inspection = runBlocking { editorEngine.inspectPageText(pdfFile, 0, 0) }
      assertEquals(PageTextClassification.TEXT_EDITABLE, inspection.analysis.classification)
      assertTrue("Expected extracted word boxes", inspection.words.size >= 8)

      val alphaIdx = inspection.words.indexOfFirst { it.text == "Alpha" }
      val deltaIdx = inspection.words.indexOfFirst { it.text == "Delta" }
      assertTrue(alphaIdx >= 0 && deltaIdx > alphaIdx)

      val hitIdx =
        PdfTextSelectionMath.findWordIndexAtPoint(
          words = inspection.words,
          normX = inspection.words[alphaIdx].normCenterX,
          normY = inspection.words[alphaIdx].normCenterY,
        )
      assertEquals(alphaIdx, hitIdx)

      val copiedSnippet = PdfTextSelectionMath.joinSelectedWordsForCopy(inspection.words, alphaIdx, deltaIdx)
      assertTrue(copiedSnippet.contains("Alpha Beta Gamma line one text."))
      assertTrue(copiedSnippet.contains("Delta"))

      val merged = PdfTextSelectionMath.mergeSameLineSelectionRects(inspection.words, alphaIdx, deltaIdx)
      assertEquals("Two lines should merge into 2 line selection rects", 2, merged.size)

      // 2. Compose UI: Mobile View reflows digital text without invoking OCR & supports font scaling
      var ocrInvocations = 0
      val entity =
        ManagedPdfEntity(
          id = 12L,
          displayName = "DigitalReport.pdf",
          filePath = pdfFile.absolutePath,
          pageCount = 2,
          fileSizeBytes = pdfFile.length(),
        )
      val pageBmp = Bitmap.createBitmap(595, 842, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.WHITE) }

      composeTestRule.setContent {
        PocketPdfTheme {
          PdfViewerScreen(
            pdf = entity,
            renderVersion = 1L,
            onBack = {},
            onRenderPage = { _, _ -> pageBmp },
            onCheckEncrypted = { false },
            onPrintPdf = {},
            onExportPdf = { _, _ -> },
            onOpenEditor = {},
            onExtractPageAnalysis = { doc, idx -> editorEngine.inspectPageText(File(doc.filePath), idx, 0) },
            onRecognizeScannedPageWords = { _, _ ->
              ocrInvocations += 1
              emptyList()
            },
          )
        }
      }

      settleCompose(20)
      composeTestRule.onNodeWithTag("viewer_mobile_view_button").performClick()
      settleCompose(25)

      composeTestRule.onNodeWithTag("viewer_mobile_view_container").assertIsDisplayed()
      assertTrue(
        composeTestRule
          .onAllNodesWithText("Alpha Beta Gamma line one text.", substring = true)
          .fetchSemanticsNodes()
          .isNotEmpty()
      )
      assertEquals("Digital PDF must not run OCR for Mobile View", 0, ocrInvocations)

      // Font scale controls
      composeTestRule.onNodeWithText("16sp").assertIsDisplayed()
      composeTestRule.onNodeWithTag("viewer_mobile_font_larger").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("viewer_mobile_font_smaller").performClick()
      composeTestRule.waitForIdle()

      // Switch back to Page View -> open More Options -> Select Text -> Select All -> Copy
      composeTestRule.onNodeWithTag("viewer_mobile_view_button").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("viewer_more_options_button").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("viewer_select_text_toggle").performScrollTo().performClick()
      settleCompose(25)

      composeTestRule.onNodeWithTag("viewer_select_all_text").assertIsDisplayed().performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("viewer_copy_text").assertIsDisplayed().performClick()
      composeTestRule.waitForIdle()

      val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
      val clip = clipboard.primaryClip?.getItemAt(0)?.text?.toString().orEmpty()
      assertTrue("Expected Quarter One Financial Summary in clipboard, got: '$clip'", clip.contains("Quarter One Financial Summary"))
      assertTrue(clip.contains("Alpha Beta Gamma"))
    } finally {
      pdfFile.delete()
    }
  }

  @Test
  fun `scanned PDF prompts for on-demand OCR and marks OCR words cleanly when recognized`() {
    val scanned = createScannedImageOnlyPdf(File(context.cacheDir, "viewer_scanned_ocr.pdf"))
    try {
      val entity =
        ManagedPdfEntity(
          id = 13L,
          displayName = "ScannedReceipt.pdf",
          filePath = scanned.absolutePath,
          pageCount = 1,
          fileSizeBytes = scanned.length(),
        )
      val pageBmp = Bitmap.createBitmap(420, 600, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.WHITE) }
      var ocrCalls = 0
      val simulatedOcrWords =
        listOf(
          PdfWordBox(
            id = "ocr_0_0",
            pageIndex = 0,
            lineIndex = 0,
            wordIndexInPage = 0,
            text = "Scanned",
            normLeft = 0.1f,
            normTop = 0.2f,
            normRight = 0.25f,
            normBottom = 0.24f,
            isFromOcr = true,
          ),
          PdfWordBox(
            id = "ocr_0_1",
            pageIndex = 0,
            lineIndex = 0,
            wordIndexInPage = 1,
            text = "Receipt",
            normLeft = 0.27f,
            normTop = 0.2f,
            normRight = 0.42f,
            normBottom = 0.24f,
            isFromOcr = true,
          ),
          PdfWordBox(
            id = "ocr_0_2",
            pageIndex = 0,
            lineIndex = 0,
            wordIndexInPage = 2,
            text = "Total",
            normLeft = 0.44f,
            normTop = 0.2f,
            normRight = 0.56f,
            normBottom = 0.24f,
            isFromOcr = true,
          ),
        )

      composeTestRule.setContent {
        PocketPdfTheme {
          PdfViewerScreen(
            pdf = entity,
            renderVersion = 1L,
            onBack = {},
            onRenderPage = { _, _ -> pageBmp },
            onCheckEncrypted = { false },
            onPrintPdf = {},
            onExportPdf = { _, _ -> },
            onOpenEditor = {},
            onExtractPageAnalysis = { _, _ ->
              PdfContentTextEditor.PageInspectionResult(
                spans = emptyList(),
                analysis =
                  PdfPageTextAnalysis(
                    classification = PageTextClassification.SCANNED_NEEDS_OCR,
                    totalSpanCount = 0,
                    directlyEditableCount = 0,
                    imageCount = 1,
                    formXObjectCount = 0,
                    hasEncodingWarnings = false,
                    statusMessage = "Scanned image page",
                  ),
                words = emptyList(),
                isOcrRecognized = false,
              )
            },
            onRecognizeScannedPageWords = { _, _ ->
              ocrCalls += 1
              simulatedOcrWords
            },
          )
        }
      }

      settleCompose(15)
      assertEquals("OCR must stay on-demand until user asks", 0, ocrCalls)

      // Open More Options -> Select / Recognize Text -> shows prompt & Recognize CTA
      composeTestRule.onNodeWithTag("viewer_more_options_button").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("viewer_select_text_toggle").performScrollTo().performClick()
      settleCompose(20)

      composeTestRule.onNodeWithTag("viewer_ocr_needed_banner").assertIsDisplayed()
      composeTestRule.onNodeWithTag("viewer_ocr_run_button").assertIsDisplayed().performClick()
      settleCompose(25)

      assertEquals(1, ocrCalls)
      composeTestRule.onNodeWithTag("viewer_ocr_source_badge").assertIsDisplayed()
      composeTestRule.onNodeWithTag("viewer_copy_text").assertIsDisplayed().performClick()
      composeTestRule.waitForIdle()

      val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
      val clip = clipboard.primaryClip?.getItemAt(0)?.text?.toString().orEmpty()
      assertEquals("Scanned Receipt Total", clip)
    } finally {
      scanned.delete()
    }
  }
}
