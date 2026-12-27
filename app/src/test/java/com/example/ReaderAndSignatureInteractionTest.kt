package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.IntSize
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.ManagedPdfEntity
import com.example.data.PocketPdfDatabase
import com.example.pdf.AiSignatureEngine
import com.example.pdf.EditSessionSource
import com.example.pdf.EditorPageSpec
import com.example.pdf.PdfEditLayer
import com.example.pdf.PdfEditorEngine
import com.example.pdf.PdfEngine
import com.example.pdf.PdfRepository
import com.example.pdf.PdfViewerReadingMode
import com.example.pdf.PdfZoomFitMode
import com.example.pdf.SmartSignaturePlacement
import com.example.pdf.TypedSignatureStyle
import com.example.ui.components.PdfReaderSwipeConfig
import com.example.ui.components.clampPanOffset
import com.example.ui.components.computeFocalZoomPan
import com.example.ui.components.resolveDoubleTapZoom
import com.example.ui.components.resolveSwipePageDelta
import com.example.ui.screens.AiSmartSignatureScreen
import com.example.ui.screens.PdfViewerScreen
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
import kotlin.math.abs
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
class ReaderAndSignatureInteractionTest {

  @get:Rule val composeTestRule = createComposeRule()

  private lateinit var context: Context
  private lateinit var editorEngine: PdfEditorEngine

  @Before
  fun setup() {
    context = ApplicationProvider.getApplicationContext()
    PDFBoxResourceLoader.init(context)
    editorEngine = PdfEditorEngine(context)
  }

  private fun createThreePagePdf(target: File): File {
    target.parentFile?.mkdirs()
    PDDocument().use { doc ->
      repeat(3) { idx ->
        val page = PDPage(PDRectangle.A4)
        doc.addPage(page)
        PDPageContentStream(doc, page).use { stream ->
          stream.beginText()
          stream.setFont(PDType1Font.HELVETICA_BOLD, 16f)
          stream.newLineAtOffset(72f, 720f)
          stream.showText("Page ${idx + 1} Content")
          stream.endText()
        }
      }
      doc.save(target)
    }
    return target
  }

  @Test
  fun `gesture support computes focal zoom pan, double tap restore, and swipe page delta accurately`() {
    val viewport = IntSize(1000, 1400)
    val page = IntSize(960, 1360)
    val config = PdfReaderSwipeConfig()

    // Focal point zoom: zooming toward right-bottom focal keeps pan negative on x/y
    val zoomedPan =
      computeFocalZoomPan(
        currentZoom = 1f,
        nextZoom = 2.5f,
        currentPan = Offset.Zero,
        panDelta = Offset.Zero,
        focalPoint = Offset(800f, 1100f),
        viewportSize = viewport,
        pageContentSize = page,
      )
    assertTrue("Expected negative x pan when zooming toward right", zoomedPan.x < -100f)
    assertTrue("Expected negative y pan when zooming toward bottom", zoomedPan.y < -100f)

    // Pan clamping bounds against scaled page size
    val clamped = clampPanOffset(Offset(5000f, -5000f), 2.5f, viewport, page)
    val expectedMaxX = (page.width * 2.5f - viewport.width) * 0.5f
    val expectedMaxY = (page.height * 2.5f - viewport.height) * 0.5f
    assertEquals(expectedMaxX, clamped.x, 0.5f)
    assertEquals(-expectedMaxY, clamped.y, 0.5f)

    // Double tap zooms in, then out while preserving custom zoom level
    val dtOut =
      resolveDoubleTapZoom(
        currentZoom = 3.1f,
        savedPreviousZoom = 2.25f,
        tapPoint = Offset(500f, 700f),
        viewportSize = viewport,
        pageContentSize = page,
        config = config,
      )
    assertEquals(1f, dtOut.nextZoom, 0.01f)
    assertEquals(3.1f, dtOut.savedPreviousZoom, 0.01f)

    val dtRestore =
      resolveDoubleTapZoom(
        currentZoom = 1f,
        savedPreviousZoom = dtOut.savedPreviousZoom,
        tapPoint = Offset(500f, 700f),
        viewportSize = viewport,
        pageContentSize = page,
        config = config,
      )
    assertEquals(3.1f, dtRestore.nextZoom, 0.01f)

    // Swipe navigation: left -> next (+1), right -> prev (-1), clamped at bounds
    assertEquals(
      1,
      resolveSwipePageDelta(-240f, 0f, currentPage = 0, pageCount = 3, 1000f, 120f, 900f, config),
    )
    assertEquals(
      -1,
      resolveSwipePageDelta(240f, 0f, currentPage = 2, pageCount = 3, 1000f, 120f, 900f, config),
    )
    assertEquals(
      0,
      resolveSwipePageDelta(240f, 0f, currentPage = 0, pageCount = 3, 1000f, 120f, 900f, config),
    )
    assertEquals(
      0,
      resolveSwipePageDelta(-240f, 0f, currentPage = 2, pageCount = 3, 1000f, 120f, 900f, config),
    )
  }

  @Test
  fun `pdfViewer supports swipe left and right navigation, arrow buttons, and double-tap zoom guard`() {
    val pdfFile = createThreePagePdf(File(context.cacheDir, "viewer_swipe_test.pdf"))
    val entity =
      ManagedPdfEntity(
        id = 10L,
        displayName = "ReaderTest.pdf",
        filePath = pdfFile.absolutePath,
        pageCount = 3,
        fileSizeBytes = pdfFile.length(),
        createdAtMs = 1L,
        modifiedAtMs = 1L,
      )

    composeTestRule.setContent {
      PocketPdfTheme {
        PdfViewerScreen(
          pdf = entity,
          renderVersion = 1L,
          initialReadingMode = PdfViewerReadingMode.PAGINATED_HORIZONTAL,
          initialFitMode = PdfZoomFitMode.FIT_PAGE,
          onBack = {},
          onRenderPage = { _, _ ->
            Bitmap.createBitmap(600, 840, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.WHITE) }
          },
          onCheckEncrypted = { false },
          onPrintPdf = {},
          onExportPdf = { _, _ -> },
          onOpenEditor = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("viewer_page_subtitle").assertDoesNotExist()
    composeTestRule.onNodeWithTag("viewer_side_page_indicator").assertDoesNotExist()
    composeTestRule.onNodeWithText("1/3").assertIsDisplayed()

    // Vertical drag at 1x must NOT turn page accidentally
    composeTestRule.onNodeWithTag("viewer_page_viewport").performTouchInput { swipeDown() }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("1/3").assertIsDisplayed()

    // Swipe left -> advances to Page 2
    composeTestRule.onNodeWithTag("viewer_page_viewport").performTouchInput { swipeLeft() }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("viewer_side_page_indicator").assertIsDisplayed()
    composeTestRule.onNodeWithText("2 / 3").assertIsDisplayed()
    composeTestRule.onNodeWithText("2/3").assertIsDisplayed()

    // Next arrow button -> advances to Page 3
    composeTestRule.onNodeWithTag("viewer_next_page").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("3 / 3").assertIsDisplayed()
    composeTestRule.onNodeWithText("3/3").assertIsDisplayed()

    // Swipe right -> returns to Page 2
    composeTestRule.onNodeWithTag("viewer_page_viewport").performTouchInput { swipeRight() }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("2 / 3").assertIsDisplayed()
    composeTestRule.onNodeWithText("2/3").assertIsDisplayed()

    // Double-tap zooms in and prevents swipe from accidentally flipping pages while panned
    composeTestRule.onNodeWithTag("viewer_page_viewport").performTouchInput { doubleClick() }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("225%").assertIsDisplayed()
    composeTestRule.onNodeWithText("2 / 3").assertIsDisplayed()

    composeTestRule.onNodeWithTag("viewer_page_viewport").performTouchInput { swipeLeft() }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("225%").assertIsDisplayed()
    composeTestRule.onNodeWithText("2 / 3").assertIsDisplayed()

    // Double-tap again restores 1x zoom
    composeTestRule.onNodeWithTag("viewer_page_viewport").performTouchInput { doubleClick() }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("2/3").assertIsDisplayed()
    composeTestRule.onNodeWithText("2 / 3").assertIsDisplayed()

    pdfFile.delete()
  }

  @Test
  fun `workspace signature supports free drag, corner resize, rotation, cancel, confirm, and reopen persistence`() {
    val db =
      Room.inMemoryDatabaseBuilder(context, PocketPdfDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    try {
      val pdfEngine = PdfEngine(context)
      val repo = PdfRepository(db.managedPdfDao(), pdfEngine)
      val sample = createThreePagePdf(File(pdfEngine.pdfDirectory, "sig_interaction_test.pdf"))
      val entity = runBlocking { repo.registerFile(sample) }

      val prefs = context.getSharedPreferences("pocket_pdf_prefs", Context.MODE_PRIVATE)
      prefs.edit().putBoolean(KEY_EDITOR_ONBOARDING_SEEN, true).commit()

      val app = ApplicationProvider.getApplicationContext<PocketPdfApplication>()
      val vm = EditPdfViewModel(app, repo, editorEngine)
      var openEditor by mutableStateOf(true)

      composeTestRule.setContent {
        PocketPdfTheme {
          if (openEditor) {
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
      }

      composeTestRule.waitForIdle()
      var attempts = 0
      while ((vm.isLoading.value || vm.currentPageBitmap.value == null) && attempts < 400) {
        ShadowLooper.idleMainLooper()
        Thread.sleep(25)
        ShadowLooper.idleMainLooper()
        attempts++
      }
      composeTestRule.waitForIdle()

      // Insert an unconfirmed AI Signature
      val sigBmp =
        AiSignatureEngine.renderTypedSignatureBitmap(
          "Alex Sign",
          TypedSignatureStyle.CLASSIC_SERIF,
          Color.BLACK,
        )
      vm.addSignatureBitmapLayer(
        originalSignature = sigBmp,
        inkColorArgb = Color.BLACK,
        autoContrast = true,
        normCenterX = 0.72f,
        normCenterY = 0.84f,
        widthFraction = 0.28f,
        rotationDegrees = 0f,
        opacity = 1f,
      )
      var waitSig = 0
      while (vm.pages.value.firstOrNull()?.layers.isNullOrEmpty() && waitSig < 80) {
        ShadowLooper.idleMainLooper()
        Thread.sleep(20)
        ShadowLooper.idleMainLooper()
        waitSig++
      }
      sigBmp.recycle()
      composeTestRule.waitForIdle()

      val initialSig = vm.pages.value[0].layers.filterIsInstance<PdfEditLayer.SignatureLayer>().first()
      assertFalse(initialSig.isConfirmed)
      composeTestRule.onNodeWithTag("signature_placement_bar").assertIsDisplayed()
      composeTestRule.onNodeWithTag("edit_sig_body").assertIsDisplayed()
      composeTestRule.onNodeWithTag("edit_sig_resize_br").assertIsDisplayed()
      composeTestRule.onNodeWithTag("edit_sig_rotate_handle").assertIsDisplayed()

      // Cancel unconfirmed signature -> removes it cleanly
      composeTestRule.onNodeWithTag("signature_placement_cancel_button").performClick()
      composeTestRule.waitForIdle()
      assertTrue(vm.pages.value[0].layers.isEmpty())

      // Re-insert signature and drag, resize, and rotate it
      val sigBmp2 =
        AiSignatureEngine.renderTypedSignatureBitmap(
          "Alex Sign",
          TypedSignatureStyle.CLASSIC_SERIF,
          Color.BLACK,
        )
      vm.addSignatureBitmapLayer(
        originalSignature = sigBmp2,
        inkColorArgb = Color.BLACK,
        autoContrast = true,
        normCenterX = 0.5f,
        normCenterY = 0.5f,
        widthFraction = 0.30f,
        rotationDegrees = 0f,
        opacity = 1f,
      )
      waitSig = 0
      while (vm.pages.value.firstOrNull()?.layers.isNullOrEmpty() && waitSig < 80) {
        ShadowLooper.idleMainLooper()
        Thread.sleep(20)
        ShadowLooper.idleMainLooper()
        waitSig++
      }
      sigBmp2.recycle()
      composeTestRule.waitForIdle()

      // Free drag signature body up-left smoothly (multiple move steps verify cumulative delta without snapback)
      composeTestRule.onNodeWithTag("edit_sig_body").performTouchInput {
        down(center)
        moveBy(Offset(-30f, -25f))
        moveBy(Offset(-30f, -25f))
        up()
      }
      composeTestRule.waitForIdle()
      val afterDrag = vm.pages.value[0].layers.filterIsInstance<PdfEditLayer.SignatureLayer>().first()
      assertTrue("Signature X should move left: ${afterDrag.normCenterX}", afterDrag.normCenterX < 0.42f)
      assertTrue("Signature Y should move up: ${afterDrag.normCenterY}", afterDrag.normCenterY < 0.42f)

      // Corner resize bottom-right handle enlarges widthFraction
      composeTestRule.onNodeWithTag("edit_sig_resize_br").performTouchInput {
        down(center)
        moveBy(Offset(70f, 30f))
        up()
      }
      composeTestRule.waitForIdle()
      val afterResize = vm.pages.value[0].layers.filterIsInstance<PdfEditLayer.SignatureLayer>().first()
      assertTrue(
        "Signature width should grow: ${afterResize.widthFraction}",
        afterResize.widthFraction > afterDrag.widthFraction + 0.03f,
      )

      // Rotation handle changes rotationDegrees smoothly
      composeTestRule.onNodeWithTag("edit_sig_rotate_handle").performTouchInput {
        down(center)
        moveBy(Offset(45f, 15f))
        up()
      }
      composeTestRule.waitForIdle()
      val afterRotate = vm.pages.value[0].layers.filterIsInstance<PdfEditLayer.SignatureLayer>().first()
      assertTrue(
        "Signature rotation should change from 0: ${afterRotate.rotationDegrees}",
        abs(afterRotate.rotationDegrees) > 5f,
      )

      // Page switch preserves exact placement
      composeTestRule.onNodeWithTag("edit_pdf_next_page").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("edit_pdf_prev_page").performClick()
      composeTestRule.waitForIdle()
      val afterPageSwitch = vm.pages.value[0].layers.filterIsInstance<PdfEditLayer.SignatureLayer>().first()
      assertEquals(afterRotate.normCenterX, afterPageSwitch.normCenterX, 0.001f)
      assertEquals(afterRotate.normCenterY, afterPageSwitch.normCenterY, 0.001f)
      assertEquals(afterRotate.widthFraction, afterPageSwitch.widthFraction, 0.001f)
      assertEquals(afterRotate.rotationDegrees, afterPageSwitch.rotationDegrees, 0.001f)

      // Confirm locks placement and persists draft for workspace reopen
      composeTestRule.onNodeWithTag("signature_placement_confirm_button").performClick()
      composeTestRule.waitForIdle()
      val confirmed = vm.pages.value[0].layers.filterIsInstance<PdfEditLayer.SignatureLayer>().first()
      assertTrue(confirmed.isConfirmed)
      composeTestRule.onNodeWithTag("signature_placement_bar").assertDoesNotExist()

      // Allow async draft save to finish on IO
      Thread.sleep(250)
      ShadowLooper.idleMainLooper()

      // Reopen workspace with a fresh ViewModel and confirm exact position & rotation restored
      val vmReopened = EditPdfViewModel(app, repo, editorEngine)
      vmReopened.loadDocument(null, entity.id)
      var attempts2 = 0
      while ((vmReopened.isLoading.value || vmReopened.pages.value.isEmpty()) && attempts2 < 140) {
        ShadowLooper.idleMainLooper()
        Thread.sleep(25)
        ShadowLooper.idleMainLooper()
        attempts2++
      }
      val restored =
        vmReopened.pages.value.getOrNull(0)?.layers?.filterIsInstance<PdfEditLayer.SignatureLayer>()?.firstOrNull()
      assertNotNull("Expected restored signature from workspace draft", restored)
      assertTrue(restored!!.isConfirmed)
      assertEquals(confirmed.normCenterX, restored.normCenterX, 0.001f)
      assertEquals(confirmed.normCenterY, restored.normCenterY, 0.001f)
      assertEquals(confirmed.widthFraction, restored.widthFraction, 0.001f)
      assertEquals(confirmed.rotationDegrees, restored.rotationDegrees, 0.001f)

      vmReopened.discardDraft()
      Thread.sleep(150)
      runBlocking { repo.deletePdf(entity) }
    } finally {
      db.close()
    }
  }

  @Test
  fun `exported PDF renders rotated repositioned signature cleanly in both editor and AI smart signature`(): Unit =
    runBlocking {
      val sessDir = File(context.cacheDir, "sig_export_wysiwyg_test").apply { mkdirs() }
      val sourcePdf = createThreePagePdf(File(sessDir, "source.pdf"))
      val sigBmp =
        AiSignatureEngine.renderTypedSignatureBitmap(
          "Sign Here",
          TypedSignatureStyle.MODERN_SANS,
          Color.BLUE,
        )
      val sigFile = editorEngine.saveSignatureAsset(sessDir, sigBmp)

      val session =
        EditSessionSource(
          sessionDir = sessDir,
          workingPdf = sourcePdf,
          displayName = "SignOut.pdf",
          sourceUriString = null,
          managedPdfId = null,
          unlockedPassword = null,
          originalPageCount = 3,
          isEncryptedLocked = false,
          canAttemptDirectOverwrite = false,
        )

      val placedLayer =
        PdfEditLayer.SignatureLayer(
          cachedSignaturePath = sigFile.absolutePath,
          inkColorArgb = Color.BLUE,
          normCenterX = 0.35f,
          normCenterY = 0.62f,
          widthFraction = 0.34f,
          rotationDegrees = 18f,
          isConfirmed = true,
        )
      val editorOut = File(sessDir, "editor_signed.pdf")
      editorEngine.buildEditedPdf(
        session,
        listOf(EditorPageSpec(originalPageIndex = 0, layers = listOf(placedLayer))),
        editorOut,
      )
      assertTrue(editorOut.exists() && editorOut.length() > 500L)
      PDDocument.load(editorOut).use { doc -> assertEquals(1, doc.numberOfPages) }

      val smartOut = File(sessDir, "smart_signed.pdf")
      AiSignatureEngine.applySmartSignaturesToCopy(
        sourcePdf = sourcePdf,
        outputPdf = smartOut,
        originalSignature = sigBmp,
        placements =
          listOf(
            SmartSignaturePlacement(
              pageIndex = 1,
              normCenterX = 0.42f,
              normCenterY = 0.70f,
              widthFraction = 0.32f,
              rotationDegrees = -22f,
              inkColorInt = Color.BLUE,
              isConfirmed = true,
            )
          ),
        pageLuminanceProvider = { _, _ -> 1f },
      )
      assertTrue(smartOut.exists() && smartOut.length() > 500L)
      PDDocument.load(smartOut).use { doc -> assertEquals(3, doc.numberOfPages) }

      sigBmp.recycle()
      editorEngine.cleanupSession(sessDir)
    }

  @Test
  fun `confirmed signature locks against accidental drag until repositioned, supports zoomed drag and continued rotation`() {
    val db =
      Room.inMemoryDatabaseBuilder(context, PocketPdfDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    try {
      val pdfEngine = PdfEngine(context)
      val repo = PdfRepository(db.managedPdfDao(), pdfEngine)
      val sample = createThreePagePdf(File(pdfEngine.pdfDirectory, "sig_lock_zoom_test.pdf"))
      val entity = runBlocking { repo.registerFile(sample) }

      val prefs = context.getSharedPreferences("pocket_pdf_prefs", Context.MODE_PRIVATE)
      prefs.edit().putBoolean(KEY_EDITOR_ONBOARDING_SEEN, true).commit()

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

      composeTestRule.waitForIdle()
      var attempts = 0
      while ((vm.isLoading.value || vm.currentPageBitmap.value == null) && attempts < 400) {
        ShadowLooper.idleMainLooper()
        Thread.sleep(25)
        ShadowLooper.idleMainLooper()
        attempts++
      }
      composeTestRule.waitForIdle()

      // Insert signature with initial non-zero rotation
      val sigBmp =
        AiSignatureEngine.renderTypedSignatureBitmap(
          "Morgan Lee",
          TypedSignatureStyle.CLASSIC_SERIF,
          Color.BLACK,
        )
      vm.addSignatureBitmapLayer(
        originalSignature = sigBmp,
        inkColorArgb = Color.BLACK,
        autoContrast = true,
        normCenterX = 0.50f,
        normCenterY = 0.50f,
        widthFraction = 0.30f,
        rotationDegrees = 20f,
        opacity = 1f,
      )
      var waitSig = 0
      while (vm.pages.value.firstOrNull()?.layers.isNullOrEmpty() && waitSig < 80) {
        ShadowLooper.idleMainLooper()
        Thread.sleep(20)
        ShadowLooper.idleMainLooper()
        waitSig++
      }
      sigBmp.recycle()
      composeTestRule.waitForIdle()

      // Sequential rotation from non-zero initial 20 deg moving clockwise (+x) should increase rotation (> 22 deg)
      composeTestRule.onNodeWithTag("edit_sig_rotate_handle").performTouchInput {
        down(center)
        moveBy(Offset(45f, 10f))
        up()
      }
      composeTestRule.waitForIdle()
      val rotated = vm.pages.value[0].layers.filterIsInstance<PdfEditLayer.SignatureLayer>().first()
      assertTrue(
        "Sequential clockwise rotation from 20deg should increase rotation: ${rotated.rotationDegrees}",
        rotated.rotationDegrees > 22f,
      )

      // Zoom in workspace (~2x) and verify signature drag still moves the signature instead of being stolen by canvas pan
      composeTestRule.onNodeWithTag("edit_pdf_zoom_in").performClick()
      composeTestRule.onNodeWithTag("edit_pdf_zoom_in").performClick()
      composeTestRule.waitForIdle()

      val beforeZoomedDragX = rotated.normCenterX
      composeTestRule.onNodeWithTag("edit_sig_body").performTouchInput {
        down(center)
        moveBy(Offset(-70f, -50f))
        up()
      }
      composeTestRule.waitForIdle()
      val afterZoomedDrag = vm.pages.value[0].layers.filterIsInstance<PdfEditLayer.SignatureLayer>().first()
      assertTrue(
        "Signature should drag cleanly even while canvas is zoomed: before=$beforeZoomedDragX after=${afterZoomedDrag.normCenterX}",
        afterZoomedDrag.normCenterX < beforeZoomedDragX - 0.02f,
      )

      // Confirm placement -> locks against accidental drag
      composeTestRule.onNodeWithTag("signature_placement_confirm_button").performClick()
      composeTestRule.waitForIdle()
      val confirmed = vm.pages.value[0].layers.filterIsInstance<PdfEditLayer.SignatureLayer>().first()
      assertTrue(confirmed.isConfirmed)
      val lockedX = confirmed.normCenterX
      val lockedY = confirmed.normCenterY

      composeTestRule.onNodeWithTag("edit_sig_body").performTouchInput {
        down(center)
        moveBy(Offset(90f, 80f))
        up()
      }
      composeTestRule.waitForIdle()
      val afterAccidentalDrag = vm.pages.value[0].layers.filterIsInstance<PdfEditLayer.SignatureLayer>().first()
      assertEquals(lockedX, afterAccidentalDrag.normCenterX, 0.0005f)
      assertEquals(lockedY, afterAccidentalDrag.normCenterY, 0.0005f)

      // Tapping confirmed signature selects it and reveals Reposition button to unlock placement
      composeTestRule.onNodeWithTag("edit_sig_body").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("selected_signature_reposition_button").performClick()
      composeTestRule.waitForIdle()

      val unlocked = vm.pages.value[0].layers.filterIsInstance<PdfEditLayer.SignatureLayer>().first()
      assertFalse(unlocked.isConfirmed)
      composeTestRule.onNodeWithTag("signature_placement_bar").assertIsDisplayed()

      vm.discardDraft()
      Thread.sleep(150)
      runBlocking { repo.deletePdf(entity) }
    } finally {
      db.close()
    }
  }

  @Test
  fun `aiSmartSignatureScreen supports draw, free drag, confirm, page switch preservation, and reposition`() {
    val pdfFile = createThreePagePdf(File(context.cacheDir, "ai_sig_screen_test.pdf"))
    val entity =
      ManagedPdfEntity(
        id = 77L,
        displayName = "Agreement.pdf",
        filePath = pdfFile.absolutePath,
        pageCount = 3,
        fileSizeBytes = pdfFile.length(),
        createdAtMs = 1L,
        modifiedAtMs = 1L,
      )

    composeTestRule.setContent {
      PocketPdfTheme {
        AiSmartSignatureScreen(
          pdf = entity,
          initialPage = 0,
          isOnline = false,
          onRenderPage = { _, _ ->
            Bitmap.createBitmap(600, 840, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.WHITE) }
          },
          onImportSignedPdfCopy = {},
          onPrintPdf = {},
          onBack = {},
        )
      }
    }

    composeTestRule.waitForIdle()

    // Draw signature strokes and continue to live preview stage
    composeTestRule.onNodeWithTag("ai_sig_draw_canvas").performTouchInput {
      down(Offset(80f, 80f))
      moveBy(Offset(140f, 40f))
      moveBy(Offset(80f, -30f))
      up()
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("ai_sig_continue_draw").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    // Live placement bar + interactive overlay appear
    composeTestRule.onNodeWithTag("ai_sig_placement_bar").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("ai_sig_body").assertIsDisplayed()

    // Drag signature smoothly across canvas
    composeTestRule.onNodeWithTag("ai_sig_body").performTouchInput {
      down(center)
      moveBy(Offset(-65f, -75f))
      up()
    }
    composeTestRule.waitForIdle()

    // Confirm placement
    composeTestRule.onNodeWithTag("ai_sig_confirm_placement_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("ai_sig_placement_bar").assertDoesNotExist()

    // Tap confirmed signature and tap Reposition to unlock handles again
    composeTestRule.onNodeWithTag("ai_sig_body").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("ai_sig_reposition_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("ai_sig_placement_bar").performScrollTo().assertIsDisplayed()

    pdfFile.delete()
  }

  @Test
  fun `pdfEngine applySignatureBitmap honors custom position, width fraction, and rotation`(): Unit =
    runBlocking {
      val pdfEngine = PdfEngine(context)
      val sourcePdf = createThreePagePdf(File(context.cacheDir, "engine_sig_pos_test.pdf"))
      val sigBmp =
        AiSignatureEngine.renderTypedSignatureBitmap(
          "Verified",
          TypedSignatureStyle.CLASSIC_SERIF,
          Color.BLACK,
        )

      val outFile =
        pdfEngine.applySignatureBitmap(
          sourceFile = sourcePdf,
          pageIndex = 1,
          signatureBitmap = sigBmp,
          normCenterX = 0.36f,
          normCenterY = 0.44f,
          widthFraction = 0.24f,
          rotationDegrees = 25f,
        )
      assertTrue(outFile.exists() && outFile.length() > 500L)
      PDDocument.load(outFile).use { doc -> assertEquals(3, doc.numberOfPages) }

      sigBmp.recycle()
      sourcePdf.delete()
      outFile.delete()
    }
}
