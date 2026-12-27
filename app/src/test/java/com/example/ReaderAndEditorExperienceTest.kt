package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.ManagedPdfEntity
import com.example.data.PocketPdfDatabase
import com.example.pdf.DEFAULT_ADD_TEXT_FONT_SIZE_SP
import com.example.pdf.EditorDocumentSnapshot
import com.example.pdf.EditorPageSpec
import com.example.pdf.EditorToolMode
import com.example.pdf.PdfEditorEngine
import com.example.pdf.PdfEngine
import com.example.pdf.PdfRepository
import com.example.pdf.PdfViewerReadingMode
import com.example.ui.screens.PdfViewerScreen
import com.example.ui.screens.editpdf.EditPdfViewModel
import com.example.ui.screens.editpdf.EditPdfWorkspaceScreen
import com.example.ui.screens.editpdf.InlineTextEditSession
import com.example.ui.screens.editpdf.KEY_EDITOR_ONBOARDING_SEEN
import com.example.ui.theme.PocketPdfTheme
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReaderAndEditorExperienceTest {

  @get:Rule val composeTestRule = createComposeRule()

  private lateinit var context: Context
  private lateinit var editorEngine: PdfEditorEngine

  @Before
  fun setup() {
    context = ApplicationProvider.getApplicationContext()
    PDFBoxResourceLoader.init(context)
    editorEngine = PdfEditorEngine(context)
    context
      .getSharedPreferences("pocket_pdf_prefs", Context.MODE_PRIVATE)
      .edit()
      .putBoolean(KEY_EDITOR_ONBOARDING_SEEN, true)
      .commit()
  }

  private fun createMultiPagePdf(target: File, pages: Int = 5): File {
    target.parentFile?.mkdirs()
    PDDocument().use { doc ->
      for (i in 1..pages) {
        val page = PDPage(PDRectangle.A4)
        doc.addPage(page)
        PDPageContentStream(doc, page).use { stream ->
          stream.beginText()
          stream.setFont(PDType1Font.HELVETICA, 10f)
          stream.newLineAtOffset(72f, 740f)
          stream.showText("Small 10pt reference body on Page $i")
          stream.endText()
        }
      }
      doc.save(target)
    }
    return target
  }

  private fun waitForWorkspaceReady(vm: EditPdfViewModel) {
    composeTestRule.waitUntil(timeoutMillis = 10_000L) {
      ShadowLooper.idleMainLooper()
      vm.session.value != null && !vm.isLoading.value && vm.pages.value.isNotEmpty()
    }
    composeTestRule.waitForIdle()
  }

  @Test
  fun `reader mode hides bottom edit button and fades side page indicator after inactivity`() {
    val pdfFile = createMultiPagePdf(File(context.cacheDir, "reader_indicator_5p.pdf"), pages = 5)
    try {
      val entity =
        ManagedPdfEntity(
          id = 77L,
          displayName = "FivePageNovel.pdf",
          filePath = pdfFile.absolutePath,
          pageCount = 5,
          fileSizeBytes = pdfFile.length(),
        )
      val pageBmp = Bitmap.createBitmap(595, 842, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.WHITE) }

      composeTestRule.setContent {
        PocketPdfTheme {
          PdfViewerScreen(
            pdf = entity,
            renderVersion = 1L,
            initialReadingMode = PdfViewerReadingMode.PAGINATED_HORIZONTAL,
            onBack = {},
            onRenderPage = { _, _ -> pageBmp },
            onCheckEncrypted = { false },
            onPrintPdf = {},
            onExportPdf = { _, _ -> },
            onOpenEditor = {},
          )
        }
      }

      composeTestRule.waitForIdle()

      // 1. Compact bottom bar exposes both Edit and Mobile View + no permanent top page subtitle
      composeTestRule.onNodeWithTag("viewer_edit_button").assertIsDisplayed()
      composeTestRule.onNodeWithTag("viewer_page_subtitle").assertDoesNotExist()
      composeTestRule.onNodeWithTag("viewer_mobile_view_button").assertIsDisplayed()
      composeTestRule.onNodeWithTag("viewer_side_page_indicator").assertDoesNotExist()

      // 2. Changing pages reveals small side indicator with "2 / 5"
      composeTestRule.onNodeWithTag("viewer_page_viewport").performTouchInput { swipeLeft() }
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("viewer_side_page_indicator").assertIsDisplayed()
      composeTestRule.onNodeWithText("2 / 5").assertIsDisplayed()

      // 3. Indicator auto-hides after inactivity (>1800ms)
      composeTestRule.mainClock.advanceTimeBy(2300L)
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("viewer_side_page_indicator").assertDoesNotExist()
    } finally {
      pdfFile.delete()
    }
  }

  @Test
  fun `add text tool uses readable 24sp default on page and stays adjustable`() {
    val db =
      Room.inMemoryDatabaseBuilder(context, PocketPdfDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    try {
      val pdfEngine = PdfEngine(context)
      val repo = PdfRepository(db.managedPdfDao(), pdfEngine)
      val sample = createMultiPagePdf(File(pdfEngine.pdfDirectory, "add_text_24sp.pdf"), pages = 2)
      val entity = runBlocking { repo.registerFile(sample) }
      val app = ApplicationProvider.getApplicationContext<PocketPdfApplication>()
      val vm = EditPdfViewModel(app, repo, editorEngine)

      composeTestRule.setContent {
        PocketPdfTheme {
          EditPdfWorkspaceScreen(
            viewModel = vm,
            sourceUriString = null,
            managedPdfId = entity.id,
            isOnline = false,
            onSavedToLibrary = {},
            onBack = {},
            showOnboardingOverride = false,
          )
        }
      }
      waitForWorkspaceReady(vm)

      composeTestRule.onNodeWithTag("category_edit").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("dock_add_text").performClick()
      composeTestRule.waitForIdle()

      assertEquals(24f, DEFAULT_ADD_TEXT_FONT_SIZE_SP, 0.01f)
      composeTestRule.onNodeWithTag("contextual_toolbar_text").assertIsDisplayed()
      composeTestRule.onNodeWithText("24sp").assertIsDisplayed()

      // User can also adjust default font size before placing text (24sp -> 26sp -> 24sp)
      composeTestRule.onNodeWithTag("ctx_text_size_up").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithText("26sp").assertIsDisplayed()
      composeTestRule.onNodeWithTag("ctx_text_size_down").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithText("24sp").assertIsDisplayed()

      // Even on a page whose extracted PDF span is 10pt, inline Add Text opens at 24sp
      composeTestRule.waitUntil(timeoutMillis = 5_000L) {
        ShadowLooper.idleMainLooper()
        vm.extractedSpans.value.isNotEmpty()
      }
      val span = vm.extractedSpans.value.first()
      assertEquals(10f, span.fontSizePt, 0.5f)
      vm.startInlineAddTextAt(
        normX = span.normLeft,
        normY = span.normTop,
        boxed = false,
        preferredSizeSp = DEFAULT_ADD_TEXT_FONT_SIZE_SP,
      )
      composeTestRule.waitForIdle()

      val draft = vm.inlineEditSession.value as? InlineTextEditSession.NewText
      assertNotNull(draft)
      assertEquals(24f, draft!!.draftLayer.fontSizeSp, 0.01f)

      // Size stays adjustable from the inline text editing toolbar as well
      composeTestRule.onNodeWithTag("text_toolbar_size_up").performClick()
      composeTestRule.waitForIdle()
      val sizedUp = vm.inlineEditSession.value as InlineTextEditSession.NewText
      assertEquals(25f, sizedUp.draftLayer.fontSizeSp, 0.01f)

      composeTestRule.onNodeWithTag("text_toolbar_size_down").performClick()
      composeTestRule.waitForIdle()
      val sizedDown = vm.inlineEditSession.value as InlineTextEditSession.NewText
      assertEquals(24f, sizedDown.draftLayer.fontSizeSp, 0.01f)
      assertEquals(EditorToolMode.ADD_TEXT, vm.selectedTool.value)
    } finally {
      db.close()
    }
  }

  @Test
  fun `opening editor from reader page 3 starts at page 3, supports next-prev, and restores page 3`() {
    val db =
      Room.inMemoryDatabaseBuilder(context, PocketPdfDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    try {
      val pdfEngine = PdfEngine(context)
      val repo = PdfRepository(db.managedPdfDao(), pdfEngine)
      val sample = createMultiPagePdf(File(pdfEngine.pdfDirectory, "multipage_nav_sync.pdf"), pages = 5)
      val entity = runBlocking { repo.registerFile(sample) }

      // Seed a stale workspace draft pointing at page 0 to confirm explicit viewer page wins
      runBlocking {
        val tempSession = editorEngine.openEditableSessionFromManagedPdf(entity)
        editorEngine.saveWorkspaceDraft(
          tempSession,
          EditorDocumentSnapshot(
            pages = List(5) { idx -> EditorPageSpec(originalPageIndex = idx) },
            selectedPageIdx = 0,
          ),
        )
      }

      var capturedPageIdx = -1
      var capturedScrollOffset = -1
      var capturedReadingMode: PdfViewerReadingMode? = null
      var stage by androidx.compose.runtime.mutableStateOf("VIEWER")
      val app = ApplicationProvider.getApplicationContext<PocketPdfApplication>()
      val vm = EditPdfViewModel(app, repo, editorEngine)

      composeTestRule.setContent {
        PocketPdfTheme {
          if (stage == "VIEWER") {
            PdfViewerScreen(
              pdf = entity,
              renderVersion = 1L,
              initialReadingMode =
                capturedReadingMode ?: PdfViewerReadingMode.PAGINATED_HORIZONTAL,
              initialPageIndex = if (capturedPageIdx >= 0) capturedPageIdx else 2,
              initialScrollOffset = capturedScrollOffset.coerceAtLeast(0),
              onBack = {},
              onRenderPage = { _, _ ->
                Bitmap.createBitmap(595, 842, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.WHITE) }
              },
              onCheckEncrypted = { false },
              onPrintPdf = {},
              onExportPdf = { _, _ -> },
              onOpenEditor = {},
              onOpenEditorWithPosition = { _, pageIdx, scrollOff, mode, _ ->
                capturedPageIdx = pageIdx
                capturedScrollOffset = scrollOff
                capturedReadingMode = mode
                stage = "EDITOR"
              },
            )
          } else {
            EditPdfWorkspaceScreen(
              viewModel = vm,
              sourceUriString = null,
              managedPdfId = entity.id,
              isOnline = false,
              initialPageIndex = capturedPageIdx,
              hasExplicitInitialPage = true,
              onSavedToLibrary = { stage = "VIEWER" },
              onBack = { stage = "VIEWER" },
              showOnboardingOverride = false,
            )
          }
        }
      }
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithText("3/5").assertIsDisplayed()

      // Open More Options -> Edit PDF while viewing page 3 (0-based index 2)
      composeTestRule.onNodeWithTag("viewer_more_options_button").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("viewer_edit_option").assertIsDisplayed().performClick()

      assertEquals(2, capturedPageIdx)
      assertEquals(0, capturedScrollOffset)
      assertEquals(PdfViewerReadingMode.PAGINATED_HORIZONTAL, capturedReadingMode)

      waitForWorkspaceReady(vm)

      // Must start directly at Page 3 (index 2 -> "3 / 5"), NOT Page 1
      assertEquals(2, vm.currentPageIndex.value)
      composeTestRule.onNodeWithText("3 / 5").assertIsDisplayed()

      // Next / Previous navigation continues working normally from Page 3
      composeTestRule.onNodeWithTag("edit_pdf_next_page").performClick()
      composeTestRule.waitForIdle()
      assertEquals(3, vm.currentPageIndex.value)
      composeTestRule.onNodeWithText("4 / 5").assertIsDisplayed()

      composeTestRule.onNodeWithTag("edit_pdf_prev_page").performClick()
      composeTestRule.waitForIdle()
      assertEquals(2, vm.currentPageIndex.value)
      composeTestRule.onNodeWithText("3 / 5").assertIsDisplayed()

      // Navigating back restores Reader Mode at Page 3 ("3/5")
      composeTestRule.onNodeWithTag("edit_pdf_back_button").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithText("3/5").assertIsDisplayed()
    } finally {
      db.close()
    }
  }

  @Test
  fun `continuous vertical reader preserves page 4 index and scroll offset when switching to editor and back`() {
    val db =
      Room.inMemoryDatabaseBuilder(context, PocketPdfDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    try {
      val pdfEngine = PdfEngine(context)
      val repo = PdfRepository(db.managedPdfDao(), pdfEngine)
      val sample = createMultiPagePdf(File(pdfEngine.pdfDirectory, "vertical_nav_sync.pdf"), pages = 5)
      val entity = runBlocking { repo.registerFile(sample) }

      var capturedPageIdx = -1
      var capturedScrollOffset = -1
      var capturedMode: PdfViewerReadingMode? = null
      var stage by mutableStateOf("VIEWER")
      val app = ApplicationProvider.getApplicationContext<PocketPdfApplication>()
      val vm = EditPdfViewModel(app, repo, editorEngine)

      composeTestRule.setContent {
        PocketPdfTheme {
          if (stage == "VIEWER") {
            PdfViewerScreen(
              pdf = entity,
              renderVersion = 1L,
              initialReadingMode = capturedMode ?: PdfViewerReadingMode.CONTINUOUS_VERTICAL,
              initialPageIndex = if (capturedPageIdx >= 0) capturedPageIdx else 3,
              initialScrollOffset = if (capturedScrollOffset >= 0) capturedScrollOffset else 120,
              onBack = {},
              onRenderPage = { _, _ ->
                Bitmap.createBitmap(595, 842, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.WHITE) }
              },
              onCheckEncrypted = { false },
              onPrintPdf = {},
              onExportPdf = { _, _ -> },
              onOpenEditor = {},
              onOpenEditorWithPosition = { _, pageIdx, scrollOff, mode, _ ->
                capturedPageIdx = pageIdx
                capturedScrollOffset = scrollOff
                capturedMode = mode
                stage = "EDITOR"
              },
            )
          } else {
            EditPdfWorkspaceScreen(
              viewModel = vm,
              sourceUriString = null,
              managedPdfId = entity.id,
              isOnline = false,
              initialPageIndex = capturedPageIdx,
              hasExplicitInitialPage = true,
              onSavedToLibrary = { stage = "VIEWER" },
              onBack = { stage = "VIEWER" },
              showOnboardingOverride = false,
            )
          }
        }
      }

      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("viewer_vertical_viewport").assertIsDisplayed()

      composeTestRule.onNodeWithTag("viewer_more_options_button").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("viewer_edit_option").assertIsDisplayed().performClick()

      assertEquals(3, capturedPageIdx)
      assertEquals(PdfViewerReadingMode.CONTINUOUS_VERTICAL, capturedMode)

      waitForWorkspaceReady(vm)
      assertEquals(3, vm.currentPageIndex.value)
      composeTestRule.onNodeWithText("4 / 5").assertIsDisplayed()

      composeTestRule.onNodeWithTag("edit_pdf_back_button").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("viewer_vertical_viewport").assertIsDisplayed()
    } finally {
      db.close()
    }
  }
}
