package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.PocketPdfDatabase
import com.example.pdf.AiSignatureEngine
import com.example.pdf.DoodleStrokeData
import com.example.pdf.EditSessionSource
import com.example.pdf.EditorFontFamily
import com.example.pdf.EditorTextAlignment
import com.example.pdf.EditorToolMode
import com.example.pdf.PdfEditLayer
import com.example.pdf.PdfEditorEngine
import com.example.pdf.PdfEngine
import com.example.pdf.PdfRepository
import com.example.pdf.TextMarkupType
import com.example.pdf.TypedSignatureStyle
import com.example.ui.screens.editpdf.EditPdfViewModel
import com.example.ui.screens.editpdf.EditPdfWorkspaceScreen
import com.example.ui.screens.editpdf.KEY_EDITOR_ONBOARDING_SEEN
import com.example.ui.theme.PocketPdfTheme
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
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
class WorkspaceRedesignAndUndoTest {

  @get:Rule val composeTestRule = createComposeRule()

  private lateinit var context: Context
  private lateinit var editorEngine: PdfEditorEngine

  @Before
  fun setup() {
    context = ApplicationProvider.getApplicationContext()
    PDFBoxResourceLoader.init(context)
    editorEngine = PdfEditorEngine(context)
  }

  private fun createMixedSizePdf(target: File): File {
    target.parentFile?.mkdirs()
    PDDocument().use { doc ->
      // Page 1: Standard A4 Portrait
      val p1 = PDPage(PDRectangle.A4)
      doc.addPage(p1)
      PDPageContentStream(doc, p1).use { stream ->
        stream.beginText()
        stream.setFont(PDType1Font.HELVETICA_BOLD, 16f)
        stream.newLineAtOffset(64f, 740f)
        stream.showText("A4 Portrait Contract Page")
        stream.endText()
      }
      // Page 2: US Letter Landscape
      val p2 = PDPage(PDRectangle(792f, 612f))
      doc.addPage(p2)
      PDPageContentStream(doc, p2).use { stream ->
        stream.beginText()
        stream.setFont(PDType1Font.COURIER, 14f)
        stream.newLineAtOffset(72f, 520f)
        stream.showText("Landscape Appendix Chart")
        stream.endText()
      }
      doc.save(target)
    }
    return target
  }

  private fun waitForWorkspaceReady(vm: EditPdfViewModel) {
    var attempts = 0
    while ((vm.isLoading.value || vm.pages.value.isEmpty() || vm.currentPageBitmap.value == null) && attempts < 240) {
      ShadowLooper.idleMainLooper()
      Thread.sleep(25)
      ShadowLooper.idleMainLooper()
      attempts++
    }
    composeTestRule.waitForIdle()
  }

  @Test
  fun `smart category dock, contextual toolbars, and expandable More Tools sheet organize tools cleanly`() {
    val db =
      Room.inMemoryDatabaseBuilder(context, PocketPdfDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    try {
      val pdfEngine = PdfEngine(context)
      val repo = PdfRepository(db.managedPdfDao(), pdfEngine)
      val sample = createMixedSizePdf(File(pdfEngine.pdfDirectory, "smart_dock_test.pdf"))
      val entity = runBlocking { repo.registerFile(sample) }

      context.getSharedPreferences("pocket_pdf_prefs", Context.MODE_PRIVATE)
        .edit()
        .putBoolean(KEY_EDITOR_ONBOARDING_SEEN, true)
        .commit()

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

      // Initially shows only compact 6-category dock, NOT all 11 individual tools simultaneously
      composeTestRule.onNodeWithTag("category_edit").assertIsDisplayed()
      composeTestRule.onNodeWithTag("category_annotate").assertIsDisplayed()
      composeTestRule.onNodeWithTag("category_sign").assertIsDisplayed()
      composeTestRule.onNodeWithTag("category_pages").performScrollTo().assertIsDisplayed()
      composeTestRule.onNodeWithTag("category_ai").performScrollTo().assertIsDisplayed()
      composeTestRule.onNodeWithTag("dock_more_tools").performScrollTo().assertIsDisplayed()
      composeTestRule.onNodeWithTag("dock_markup").assertDoesNotExist()
      composeTestRule.onNodeWithTag("dock_redact").assertDoesNotExist()

      // Expanding Edit reveals Edit sub-tools, and Tools/Exit collapses cleanly back
      composeTestRule.onNodeWithTag("category_edit").performScrollTo().performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("dock_add_text").assertIsDisplayed()
      composeTestRule.onNodeWithTag("dock_image").assertIsDisplayed()
      composeTestRule.onNodeWithTag("edit_pdf_exit_tool_button").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("dock_add_text").assertDoesNotExist()

      // Expanding Annotate -> Markup reveals contextual Highlight/Underline/Strike + thickness strip
      composeTestRule.onNodeWithTag("category_annotate").performScrollTo().performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("dock_markup").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("contextual_toolbar_markup").assertIsDisplayed()
      composeTestRule.onNodeWithTag("ctx_markup_underline").performClick()
      composeTestRule.onNodeWithTag("ctx_markup_thick").performScrollTo().performClick()
      composeTestRule.waitForIdle()
      assertEquals(EditorToolMode.MARKUP, vm.selectedTool.value)

      // Clicking Done on contextual toolbar exits tool and returns to compact category dock
      composeTestRule.onNodeWithTag("ctx_tool_done_button").performScrollTo().performClick()
      composeTestRule.waitForIdle()
      assertEquals(EditorToolMode.SELECT, vm.selectedTool.value)
      composeTestRule.onNodeWithTag("category_edit").assertIsDisplayed()

      // Expandable More Tools bottom sheet reveals grouped tools including Redact and dismisses cleanly
      composeTestRule.onNodeWithTag("dock_more_tools").performScrollTo().performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("more_tools_sheet").assertIsDisplayed()
      composeTestRule.onNodeWithTag("dock_redact").performScrollTo().performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("more_tools_sheet").assertDoesNotExist()
      assertEquals(EditorToolMode.REDACT, vm.selectedTool.value)
      composeTestRule.onNodeWithTag("contextual_toolbar_redact").assertIsDisplayed()

      runBlocking { repo.deletePdf(entity) }
    } finally {
      db.close()
    }
  }

  @Test
  fun `immersive fullscreen mode hides workspace chrome and restores smoothly`() {
    val db =
      Room.inMemoryDatabaseBuilder(context, PocketPdfDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    try {
      val pdfEngine = PdfEngine(context)
      val repo = PdfRepository(db.managedPdfDao(), pdfEngine)
      val sample = createMixedSizePdf(File(pdfEngine.pdfDirectory, "fullscreen_test.pdf"))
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

      composeTestRule.onNodeWithTag("edit_pdf_fullscreen_toggle").performClick()
      composeTestRule.waitForIdle()

      composeTestRule.onNodeWithTag("fullscreen_floating_bar").assertIsDisplayed()
      composeTestRule.onNodeWithTag("edit_pdf_exit_fullscreen_button").assertIsDisplayed()
      composeTestRule.onNodeWithTag("edit_pdf_tool_dock").assertDoesNotExist()
      composeTestRule.onNodeWithTag("edit_pdf_save_button").assertDoesNotExist()

      // Exit full screen restores top bar & category dock
      composeTestRule.onNodeWithTag("edit_pdf_exit_fullscreen_button").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("fullscreen_floating_bar").assertDoesNotExist()
      composeTestRule.onNodeWithTag("edit_pdf_tool_dock").assertIsDisplayed()
      composeTestRule.onNodeWithTag("edit_pdf_save_button").assertIsDisplayed()

      runBlocking { repo.deletePdf(entity) }
    } finally {
      db.close()
    }
  }

  @Test
  fun `contextual text formatting and image crop support real Undo and Redo`() {
    val db =
      Room.inMemoryDatabaseBuilder(context, PocketPdfDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    try {
      val pdfEngine = PdfEngine(context)
      val repo = PdfRepository(db.managedPdfDao(), pdfEngine)
      val sample = createMixedSizePdf(File(pdfEngine.pdfDirectory, "inspector_crop_undo.pdf"))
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

      // Text layer contextual controls: font, size, alignment
      val textLayer = PdfEditLayer.TextLayer(text = "Inspector Target", fontFamily = EditorFontFamily.SANS)
      vm.addLayer(textLayer, selectAfter = true)
      composeTestRule.waitForIdle()

      composeTestRule.onNodeWithTag("selected_layer_inspector").assertIsDisplayed()
      composeTestRule.onNodeWithTag("selected_text_font_cycle").performClick()
      composeTestRule.onNodeWithTag("selected_text_size_up").performClick()
      composeTestRule.onNodeWithTag("selected_text_align_cycle").performClick()
      composeTestRule.waitForIdle()

      val updatedTxt = vm.pages.value[0].layers.filterIsInstance<PdfEditLayer.TextLayer>().first()
      assertEquals(EditorFontFamily.SERIF, updatedTxt.fontFamily)
      assertEquals(17f, updatedTxt.fontSizeSp, 0.01f)
      assertEquals(EditorTextAlignment.CENTER, updatedTxt.alignment)

      // Image layer + crop dialog produces real cropped asset and is Undoable/Redoable
      val sessDir = vm.session.value!!.sessionDir
      val wideImgFile = File(sessDir, "wide_test.png")
      val wideBmp = Bitmap.createBitmap(200, 100, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.CYAN) }
      FileOutputStream(wideImgFile).use { wideBmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
      wideBmp.recycle()

      val imgLayer =
        PdfEditLayer.ImageLayer(
          cachedImagePath = wideImgFile.absolutePath,
          aspectRatio = 2.0f,
          widthFraction = 0.45f,
        )
      vm.addLayer(imgLayer, selectAfter = true)
      composeTestRule.waitForIdle()

      composeTestRule.onNodeWithTag("selected_image_crop_button").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("image_crop_dialog").assertIsDisplayed()
      composeTestRule.onNodeWithText("1:1 Square").performClick()
      composeTestRule.onNodeWithTag("image_crop_apply_button").performClick()

      var waitCrop = 0
      while (
        vm.pages.value[0].layers.filterIsInstance<PdfEditLayer.ImageLayer>().first().cachedImagePath ==
          wideImgFile.absolutePath &&
          waitCrop < 80
      ) {
        ShadowLooper.idleMainLooper()
        Thread.sleep(20)
        ShadowLooper.idleMainLooper()
        waitCrop++
      }
      composeTestRule.waitForIdle()

      val croppedImg = vm.pages.value[0].layers.filterIsInstance<PdfEditLayer.ImageLayer>().first()
      assertNotEquals(wideImgFile.absolutePath, croppedImg.cachedImagePath)
      assertTrue(File(croppedImg.cachedImagePath).exists())
      assertEquals(1.0f, croppedImg.aspectRatio, 0.08f)

      // Undo reverts crop cleanly back to original wide image path & aspect ratio
      composeTestRule.onNodeWithTag("edit_pdf_undo_button").performClick()
      composeTestRule.waitForIdle()
      val revertedImg = vm.pages.value[0].layers.filterIsInstance<PdfEditLayer.ImageLayer>().first()
      assertEquals(wideImgFile.absolutePath, revertedImg.cachedImagePath)
      assertEquals(2.0f, revertedImg.aspectRatio, 0.01f)

      // Redo restores cropped asset cleanly
      composeTestRule.onNodeWithTag("edit_pdf_redo_button").performClick()
      composeTestRule.waitForIdle()
      val redoneImg = vm.pages.value[0].layers.filterIsInstance<PdfEditLayer.ImageLayer>().first()
      assertEquals(croppedImg.cachedImagePath, redoneImg.cachedImagePath)

      runBlocking { repo.deletePdf(entity) }
    } finally {
      db.close()
    }
  }

  @Test
  fun `mixed consecutive Undo and Redo works across text, markup, doodle, signature, and pages without recording zoom or page switch`() {
    val db =
      Room.inMemoryDatabaseBuilder(context, PocketPdfDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    try {
      val pdfEngine = PdfEngine(context)
      val repo = PdfRepository(db.managedPdfDao(), pdfEngine)
      val sample = createMixedSizePdf(File(pdfEngine.pdfDirectory, "mixed_undo_redo.pdf"))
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

      // Undo and Redo buttons disabled initially
      composeTestRule.onNodeWithTag("edit_pdf_undo_button").assertIsNotEnabled()
      composeTestRule.onNodeWithTag("edit_pdf_redo_button").assertIsNotEnabled()

      // Zooming and page navigation must NOT create Undo entries
      composeTestRule.onNodeWithTag("edit_pdf_zoom_in").performClick()
      composeTestRule.onNodeWithTag("edit_pdf_next_page").performClick()
      composeTestRule.onNodeWithTag("edit_pdf_prev_page").performClick()
      composeTestRule.waitForIdle()
      assertFalse(vm.canUndo.value)
      composeTestRule.onNodeWithTag("edit_pdf_undo_button").assertIsNotEnabled()

      // Action 1: Add Text
      val txt = PdfEditLayer.TextLayer(text = "Clause A", normCenterX = 0.3f, normCenterY = 0.25f)
      vm.addLayer(txt, selectAfter = true)

      // Action 2: Gesture move Text
      vm.beginGestureCheckpoint()
      vm.updateLayerInPlace(txt.copy(normCenterX = 0.52f, normCenterY = 0.41f))
      vm.endGestureCheckpoint()

      // Action 3: Add Underline Markup with strokeWidthPt
      vm.addLayer(
        PdfEditLayer.MarkupLayer(
          markupType = TextMarkupType.UNDERLINE,
          normLeft = 0.2f,
          normTop = 0.5f,
          normRight = 0.7f,
          normBottom = 0.54f,
          colorArgb = Color.BLUE,
          strokeWidthPt = 5.5f,
        ),
        selectAfter = false,
      )

      // Action 4: Add Freehand Doodle
      vm.addDoodleLayer(listOf(DoodleStrokeData(listOf(0.1f to 0.1f, 0.3f to 0.2f), Color.RED)))

      // Action 5: Insert Signature & Action 6: Confirm Signature
      val sigBmp = AiSignatureEngine.renderTypedSignatureBitmap("Taylor", TypedSignatureStyle.CLASSIC_SERIF, Color.BLACK)
      vm.addSignatureBitmapLayer(sigBmp, Color.BLACK, true, 0.6f, 0.75f, 0.3f, 12f, 1f)
      var waitSig = 0
      while (vm.pages.value[0].layers.none { it is PdfEditLayer.SignatureLayer } && waitSig < 80) {
        ShadowLooper.idleMainLooper()
        Thread.sleep(20)
        ShadowLooper.idleMainLooper()
        waitSig++
      }
      sigBmp.recycle()
      val sigId = vm.pages.value[0].layers.filterIsInstance<PdfEditLayer.SignatureLayer>().first().id
      vm.confirmSignaturePlacement(sigId)

      // Action 7: Rotate Page 2 (Landscape) & Action 8: Duplicate Page 1
      vm.rotatePage(1, 90)
      vm.duplicatePage(0)
      composeTestRule.waitForIdle()

      composeTestRule.onNodeWithTag("edit_pdf_undo_button").assertIsEnabled()
      assertEquals(3, vm.pages.value.size)
      assertEquals(4, vm.pages.value[0].layers.size)
      assertEquals(90, vm.pages.value[2].rotationDeltaDegrees)

      // Undo Action 8 (Duplicate) -> back to 2 pages
      composeTestRule.onNodeWithTag("edit_pdf_undo_button").performClick()
      composeTestRule.waitForIdle()
      assertEquals(2, vm.pages.value.size)
      composeTestRule.onNodeWithTag("edit_pdf_redo_button").assertIsEnabled()

      // Undo Action 7 (Rotate Page 2) -> rotation back to 0
      composeTestRule.onNodeWithTag("edit_pdf_undo_button").performClick()
      composeTestRule.waitForIdle()
      assertEquals(0, vm.pages.value[1].rotationDeltaDegrees)

      // Undo Action 6 & 5 (Confirm Sig & Add Sig) -> 3 layers remain on Page 0
      composeTestRule.onNodeWithTag("edit_pdf_undo_button").performClick()
      composeTestRule.onNodeWithTag("edit_pdf_undo_button").performClick()
      composeTestRule.waitForIdle()
      assertEquals(3, vm.pages.value[0].layers.size)
      assertTrue(vm.pages.value[0].layers.none { it is PdfEditLayer.SignatureLayer })

      // Undo Action 4 (Doodle) & Action 3 (Markup) & Action 2 (Move Text) -> Text back at original coords (0.3f, 0.25f)
      composeTestRule.onNodeWithTag("edit_pdf_undo_button").performClick()
      composeTestRule.onNodeWithTag("edit_pdf_undo_button").performClick()
      composeTestRule.onNodeWithTag("edit_pdf_undo_button").performClick()
      composeTestRule.waitForIdle()
      val revertedTxt = vm.pages.value[0].layers.filterIsInstance<PdfEditLayer.TextLayer>().first()
      assertEquals(0.3f, revertedTxt.normCenterX, 0.001f)
      assertEquals(0.25f, revertedTxt.normCenterY, 0.001f)

      // Undo Action 1 (Add Text) -> empty layers and Undo button disabled
      composeTestRule.onNodeWithTag("edit_pdf_undo_button").performClick()
      composeTestRule.waitForIdle()
      assertTrue(vm.pages.value[0].layers.isEmpty())
      composeTestRule.onNodeWithTag("edit_pdf_undo_button").assertIsNotEnabled()

      // Redo all 8 actions consecutively -> exact full state restored
      repeat(8) {
        composeTestRule.onNodeWithTag("edit_pdf_redo_button").performClick()
      }
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("edit_pdf_redo_button").assertIsNotEnabled()
      assertEquals(3, vm.pages.value.size)
      assertEquals(4, vm.pages.value[0].layers.size)
      val redoneText = vm.pages.value[0].layers.filterIsInstance<PdfEditLayer.TextLayer>().first()
      assertEquals(0.52f, redoneText.normCenterX, 0.001f)
      assertEquals(90, vm.pages.value[2].rotationDeltaDegrees)

      // Verify export of mixed-size multi-page PDF after Undo/Redo cycle succeeds cleanly
      val outPdf = File(vm.session.value!!.sessionDir, "mixed_redo_export.pdf")
      runBlocking {
        editorEngine.buildEditedPdf(vm.session.value!!, vm.pages.value, outPdf)
      }
      assertTrue(outPdf.exists() && outPdf.length() > 500L)
      PDDocument.load(outPdf).use { doc -> assertEquals(3, doc.numberOfPages) }

      runBlocking { repo.deletePdf(entity) }
    } finally {
      db.close()
    }
  }
}
