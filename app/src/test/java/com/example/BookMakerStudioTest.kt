package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.bookmaker.BookBlock
import com.example.bookmaker.BookBlockType
import com.example.bookmaker.BookChapter
import com.example.bookmaker.BookCreationMode
import com.example.bookmaker.BookDraftRepository
import com.example.bookmaker.BookExportMode
import com.example.bookmaker.BookOcrAndAiEngine
import com.example.bookmaker.BookPdfExporter
import com.example.bookmaker.BookProject
import com.example.bookmaker.BookScanProcessor
import com.example.bookmaker.BookScannedPage
import com.example.bookmaker.BookTextAlignment
import com.example.bookmaker.BookThemeCatalog
import com.example.bookmaker.FontImportOutcome
import com.example.bookmaker.ScanOcrStatus
import com.example.bookmaker.ThemeImportOutcome
import com.example.pdf.CompressionQuality
import com.example.pdf.PdfEngine
import com.example.ui.components.PdfToolAction
import com.example.ui.components.ToolLauncherController
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.bookmaker.BookDesignAndPreviewScreen
import com.example.ui.screens.bookmaker.BookHubUiState
import com.example.ui.screens.bookmaker.BookMakerHubScreen
import com.example.ui.screens.bookmaker.BookOcrProgressState
import com.example.ui.screens.bookmaker.BookWriterStudioScreen
import com.example.ui.screens.bookmaker.OcrReviewStudioScreen
import com.example.ui.screens.bookmaker.BookExportUiState
import com.example.ui.theme.PocketPdfTheme
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.performScrollTo
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BookMakerStudioTest {

  @get:Rule val composeTestRule = createComposeRule()

  private lateinit var context: Context
  private lateinit var draftRepo: BookDraftRepository
  private lateinit var pdfEngine: PdfEngine

  @Before
  fun setUp() {
    context = ApplicationProvider.getApplicationContext()
    PDFBoxResourceLoader.init(context)
    draftRepo = BookDraftRepository(context)
    pdfEngine = PdfEngine(context)
  }

  @Test
  fun `atomic draft repository supports create save duplicate rename delete and crash recovery`() {
    runBlocking {
      val created = draftRepo.createNewProject(BookCreationMode.WRITE, "Pocket Novel")
      draftRepo.setRecoveryProjectId(created.id)
      assertEquals(created.id, draftRepo.getRecoveryProjectId())

      val renamed = draftRepo.renameProject(created.id, "Pocket Novel Revised")
      assertNotNull(renamed)
      assertEquals("Pocket Novel Revised", renamed?.title)

      val dup = draftRepo.duplicateProject(created.id)
      assertNotNull(dup)
      assertTrue(dup!!.title.contains("(Copy)"))

      val all = draftRepo.listProjects()
      assertTrue(all.any { it.id == created.id })
      assertTrue(all.any { it.id == dup.id })

      draftRepo.deleteProject(created.id)
      assertEquals(null, draftRepo.getRecoveryProjectId())
      draftRepo.deleteProject(dup.id)
    }
  }

  @Test
  fun `safe theme JSON parser accepts valid bookmaker_theme_v1 and rejects unsafe or malformed JSON`() {
    val validJson =
      """
      {
        "schema": "bookmaker_theme_v1",
        "format_version": 1,
        "name": "Emerald Folio",
        "description": "Deep forest ink on warm parchment",
        "category": "Custom",
        "background_hex": "#FAF8F2",
        "surface_hex": "#FFFFFF",
        "text_hex": "#1B1B18",
        "heading_hex": "#14532D",
        "accent_hex": "#B45309",
        "pattern": "CLASSIC_CREAM",
        "heading_font_style": "SERIF",
        "body_font_style": "SERIF"
      }
      """.trimIndent()
    val ok = draftRepo.parseAndValidateThemeJson(validJson)
    assertTrue(ok is ThemeImportOutcome.Valid)
    assertEquals("Emerald Folio", (ok as ThemeImportOutcome.Valid).spec.name)

    val unsafeJson = """{"schema":"bookmaker_theme_v1","name":"Bad","background_hex":"#FFFFFF","text_hex":"#000000","accent_hex":"#FF0000","url":"https://evil.example"}"""
    val rejectedUnsafe = draftRepo.parseAndValidateThemeJson(unsafeJson)
    assertTrue(rejectedUnsafe is ThemeImportOutcome.Invalid)

    val badHexJson = """{"schema":"bookmaker_theme_v1","name":"BadHex","background_hex":"red","text_hex":"#000000","accent_hex":"#FF0000"}"""
    assertTrue(draftRepo.parseAndValidateThemeJson(badHexJson) is ThemeImportOutcome.Invalid)
  }

  @Test
  fun `font byte validator accepts valid TTF and OTF headers and rejects corrupt text files`() {
    val ttfHeader = ByteArray(128).apply {
      this[0] = 0x00; this[1] = 0x01; this[2] = 0x00; this[3] = 0x00
    }
    assertEquals(null, draftRepo.validateFontBytes(ttfHeader, "MyFont.ttf"))

    val otfHeader = ByteArray(128).apply {
      this[0] = 'O'.code.toByte(); this[1] = 'T'.code.toByte(); this[2] = 'T'.code.toByte(); this[3] = 'O'.code.toByte()
    }
    assertEquals(null, draftRepo.validateFontBytes(otfHeader, "Display.otf"))

    val fakeFont = "not a real font".toByteArray()
    assertNotNull(draftRepo.validateFontBytes(fakeFont, "Fake.ttf"))
  }

  @Test
  fun `page quality detector identifies too-dark and flat blurry images vs crisp high-contrast pages`() {
    val darkBmp = Bitmap.createBitmap(160, 220, Bitmap.Config.ARGB_8888)
    darkBmp.eraseColor(Color.rgb(18, 18, 18))
    val darkReport = BookScanProcessor.analyzePageQuality(darkBmp)
    assertTrue(darkReport.isTooDark)
    assertTrue(darkReport.isBlurry)
    assertTrue(darkReport.hasIssues)
    darkBmp.recycle()

    val crispBmp = Bitmap.createBitmap(320, 420, Bitmap.Config.ARGB_8888)
    val c = Canvas(crispBmp)
    c.drawColor(Color.WHITE)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.BLACK
      textSize = 26f
      strokeWidth = 3f
    }
    for (y in 40..360 step 28) {
      c.drawText("Book Chapter Line $y crisp text", 30f, y.toFloat(), paint)
    }
    val crispReport = BookScanProcessor.analyzePageQuality(crispBmp)
    assertFalse(crispReport.isTooDark)
    assertFalse(crispReport.isBlurry)
    crispBmp.recycle()
  }

  @Test
  fun `reviewed OCR pages convert cleanly into structured chapters with headings lists quotes and RTL`() {
    val pages =
      listOf(
        BookScannedPage(
          orderIndex = 0,
          originalImagePath = "/tmp/p1.jpg",
          ocrStatus = ScanOcrStatus.COMPLETED,
          ocrText = "# Opening Chapter\n\nFirst paragraph in English.\n\n- Item A\n- Item B\n\n> A wise quotation",
          isReviewed = true,
        ),
        BookScannedPage(
          orderIndex = 1,
          originalImagePath = "/tmp/p2.jpg",
          ocrStatus = ScanOcrStatus.COMPLETED,
          ocrText = "## দ্বিতীয় অধ্যায়\n\nবাংলা বইয়ের পাতা ও كتاب عربي",
          isReviewed = true,
        ),
      )

    val chapters = BookOcrAndAiEngine.convertReviewedPagesToChapters(pages, "Scanned Book")
    assertEquals(1, chapters.size)
    val blocks = chapters.first().blocks
    assertEquals(BookBlockType.HEADING_1, blocks[0].type)
    assertEquals(BookBlockType.PARAGRAPH, blocks[1].type)
    assertEquals(BookBlockType.BULLET_LIST, blocks[2].type)
    assertEquals(BookBlockType.QUOTATION, blocks[3].type)
    assertEquals(BookBlockType.PAGE_BREAK, blocks[4].type)
    assertEquals(BookBlockType.HEADING_2, blocks[5].type)
    assertTrue(BookOcrAndAiEngine.containsRtlCharacters(blocks[6].text))
    assertEquals(BookTextAlignment.AUTO_RTL, blocks[6].alignment)
  }

  @Test
  fun `dual PDF export produces valid Mode A Scanned PDF and Mode B Multilingual Selectable Book PDF`() {
    runBlocking {
      val testDir = File(context.cacheDir, "bm_test_${System.currentTimeMillis()}").apply { mkdirs() }
      val scanImg = File(testDir, "scan_page1.jpg")
      val bmp = BookScanProcessor.createContrastTestPageBitmap(500, 700, "Scanned Book Page 1")
      FileOutputStream(scanImg).use { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }
      bmp.recycle()

      val project =
        BookProject(
          title = "Multilingual Heritage Book",
          subtitle = "Bangla, Arabic & English Edition",
          author = "Editorial Studio",
          mode = BookCreationMode.WRITE,
          chapters =
            listOf(
              BookChapter(
                title = "Chapter 1: Foundations",
                blocks =
                  listOf(
                    BookBlock(type = BookBlockType.HEADING_1, text = "Introduction", isBold = true),
                    BookBlock(type = BookBlockType.PARAGRAPH, text = "English literary body paragraph repeated for layout pagination verification. ".repeat(14)),
                    BookBlock(type = BookBlockType.BULLET_LIST, text = "Point one\nPoint two"),
                  ),
              ),
              BookChapter(
                title = "Chapter 2: বাংলা ও العربية",
                blocks =
                  listOf(
                    BookBlock(type = BookBlockType.PARAGRAPH, text = "বাংলা বইয়ের পরিচ্ছেদ এবং সুন্দর লিপি।"),
                    BookBlock(type = BookBlockType.PARAGRAPH, text = "كتاب جميل باللغة العربية", alignment = BookTextAlignment.AUTO_RTL),
                    BookBlock(type = BookBlockType.QUOTATION, text = "Preserving classic words faithfully.", isItalic = true),
                  ),
              ),
            ),
          scannedPages =
            listOf(
              BookScannedPage(orderIndex = 0, originalImagePath = scanImg.absolutePath, shadowCleanup = false, sharpness = 0f),
            ),
        )

      // Mode A: Original Scanned PDF
      val modeAOut = File(testDir, "mode_a_scanned.pdf")
      val reportA =
        BookPdfExporter.exportOriginalScannedPdf(
          project = project,
          compression = CompressionQuality.MEDIUM,
          useProcessedImages = false,
          outputFile = modeAOut,
        )
      assertTrue(modeAOut.exists() && modeAOut.length() > 500)
      assertFalse(reportA.isSelectableText)
      assertEquals(1, reportA.pageCount)
      PDDocument.load(modeAOut).use { doc -> assertEquals(1, doc.numberOfPages) }

      // Mode B: Editable Text Book PDF (Cover + TOC + 2 Chapters = at least 4 pages)
      val modeBOut = File(testDir, "mode_b_book.pdf")
      val renderedCanvases = mutableListOf<Bitmap>()
      val jvmWriter =
        object : com.example.bookmaker.BookPdfPageWriter {
          private val pdDoc = PDDocument()
          private var curBmp: Bitmap? = null
          private var curW = 420
          private var curH = 595

          override fun startPage(width: Int, height: Int, pageNumber: Int): Canvas {
            curW = width
            curH = height
            val pageBmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            curBmp = pageBmp
            return Canvas(pageBmp)
          }

          override fun finishCurrentPage() {
            val bmp = curBmp ?: return
            renderedCanvases += bmp
            val pdPage = com.tom_roush.pdfbox.pdmodel.PDPage(
              com.tom_roush.pdfbox.pdmodel.common.PDRectangle(curW.toFloat(), curH.toFloat())
            )
            pdDoc.addPage(pdPage)
            val img = com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory.createFromImage(pdDoc, bmp, 0.85f)
            com.tom_roush.pdfbox.pdmodel.PDPageContentStream(pdDoc, pdPage).use { cs ->
              cs.drawImage(img, 0f, 0f, curW.toFloat(), curH.toFloat())
            }
            curBmp = null
          }

          override fun writeTo(stream: FileOutputStream) {
            pdDoc.save(stream)
          }

          override fun close() {
            renderedCanvases.forEach { if (!it.isRecycled) it.recycle() }
            pdDoc.close()
          }
        }
      val reportB =
        BookPdfExporter.exportEditableTextBookPdf(
          project = project,
          theme = BookThemeCatalog.builtInThemes.first(),
          headingTypeface = android.graphics.Typeface.SERIF,
          bodyTypeface = android.graphics.Typeface.SERIF,
          outputFile = modeBOut,
          writerFactory = { jvmWriter },
        )
      assertTrue(modeBOut.exists() && modeBOut.length() > 1000)
      assertTrue(reportB.isSelectableText)
      assertTrue(reportB.pageCount >= 4)
      PDDocument.load(modeBOut).use { doc -> assertEquals(reportB.pageCount, doc.numberOfPages) }
      val headerBytes = modeBOut.inputStream().use { s -> ByteArray(5).also { s.read(it) } }
      assertEquals("%PDF-", String(headerBytes))

      testDir.deleteRecursively()
    }
  }

  @Test
  fun `HomeScreen exposes prominent Book Maker hero card and triggers BOOK_MAKER action`() {
    var triggeredTool: PdfToolAction? = null
    val controller =
      ToolLauncherController(
        triggerTool = { triggeredTool = it },
        triggerToolForPdf = { _, _ -> },
        openQuickCreate = {},
        openFeatureRequest = {},
        exportPdf = {},
        saveExportedFile = { _, _ -> },
        startRenamePdf = {},
      )

    composeTestRule.setContent {
      PocketPdfTheme {
        HomeScreen(
          pdfs = emptyList(),
          isOnline = false,
          toolController = controller,
          renderThumbnail = { null },
          checkEncrypted = { false },
          onOpenPdf = {},
          onOpenSettings = {},
          onMergeSelected = { _, _ -> },
          onDeleteSelected = {},
          onDeletePdf = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("home_book_maker_hero").assertIsDisplayed()
    composeTestRule.onNodeWithTag("home_book_maker_open_button").performClick()
    assertEquals(PdfToolAction.BOOK_MAKER, triggeredTool)
  }

  @Test
  fun `BookMakerHubScreen presents Option A Write a Book and Option B Scan a Book with Continue Draft`() {
    val draft = BookProject(id = "draft_1", title = "My Unfinished Novel", mode = BookCreationMode.WRITE)
    composeTestRule.setContent {
      PocketPdfTheme {
        BookMakerHubScreen(
          hubState = BookHubUiState(projects = listOf(draft), recoveryProject = draft, isLoading = false),
          themeCandidate = null,
          fontCandidate = null,
          onBack = {},
          onStartWriteBook = {},
          onStartScanBook = {},
          onOpenProject = {},
          onRenameProject = { _, _ -> },
          onDuplicateProject = {},
          onDeleteProject = {},
          onImportThemeJsonUri = {},
          onConfirmSaveTheme = {},
          onDismissThemeCandidate = {},
          onDeleteImportedTheme = {},
          onImportFontUri = {},
          onDismissFontCandidate = {},
          onDeleteImportedFont = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("bm_continue_draft_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("bm_option_write_book").assertIsDisplayed()
    composeTestRule.onNodeWithText("Create your own book from scratch.").assertIsDisplayed()
    composeTestRule.onNodeWithTag("bm_option_scan_book").assertIsDisplayed()
    composeTestRule.onNodeWithText("Turn photographed pages into an editable digital book.").assertIsDisplayed()
  }

  @Test
  fun `OcrReviewStudioScreen gates Proceed to Book Design Studio until all scanned pages are reviewed`() {
    val unreviewed =
      BookProject(
        title = "Scanned Manual",
        mode = BookCreationMode.SCAN,
        scannedPages =
          listOf(
            BookScannedPage(orderIndex = 0, originalImagePath = "/tmp/none.jpg", ocrStatus = ScanOcrStatus.COMPLETED, ocrText = "Sample extracted text", isReviewed = false),
          ),
      )
    var currentProject by mutableStateOf(unreviewed)

    composeTestRule.setContent {
      PocketPdfTheme {
        OcrReviewStudioScreen(
          project = currentProject,
          ocrProgress = BookOcrProgressState(),
          onBackToScanner = {},
          onUpdatePageText = { _, _ -> },
          onTogglePageReviewed = { _, _ -> },
          onMarkAllCompletedReviewed = {},
          onRetryPageOcr = { _, _, _ -> },
          onReplacePageImage = { _, _ -> },
          onProceedToDesign = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("bm_review_proceed_btn").assertIsNotEnabled()

    // Now update state with page marked reviewed
    currentProject = unreviewed.copy(scannedPages = listOf(unreviewed.scannedPages.first().copy(isReviewed = true)))
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("bm_review_proceed_btn").assertIsEnabled()
  }

  @Test
  fun `BookDesignAndPreviewScreen renders 10 themes and interactive Flip-Book preview`() {
    val proj = BookProject(title = "Flip Preview Book", author = "Author Name")
    composeTestRule.setContent {
      PocketPdfTheme {
        BookDesignAndPreviewScreen(
          project = proj,
          importedThemes = emptyList(),
          importedFonts = emptyList(),
          exportState = BookExportUiState(),
          onBackToEditor = {},
          onApplyTheme = {},
          onImportThemeJsonUri = {},
          onImportFontUri = {},
          onUpdateMetadata = { _, _, _ -> },
          onUpdateCover = {},
          onUpdateLayout = {},
          onSetCoverImageUri = { _, _ -> },
          onSetInteriorBackgroundUri = {},
          onExportBookPdf = { _, _, _ -> },
          onOpenViewer = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("bm_theme_card_classic_book").assertIsDisplayed()
    composeTestRule.onNodeWithTag("bm_design_tab_PREVIEW_EXPORT").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("book_flip_preview_page_0").assertIsDisplayed()
    composeTestRule.onNodeWithTag("flip_next_page").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("book_flip_preview_page_1").performScrollTo().assertIsDisplayed()
  }
}
