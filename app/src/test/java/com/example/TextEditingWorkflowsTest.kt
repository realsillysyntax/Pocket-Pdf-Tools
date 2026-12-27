package com.example

import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.ManagedPdfEntity
import com.example.data.PocketPdfDatabase
import com.example.pdf.EditorFontFamily
import com.example.pdf.EditorToolMode
import com.example.pdf.OcrPageResult
import com.example.pdf.OcrProjectRepository
import com.example.pdf.PageTextClassification
import com.example.pdf.PdfContentTextEditor
import com.example.pdf.PdfEditLayer
import com.example.pdf.PdfEditorEngine
import com.example.pdf.PdfEngine
import com.example.pdf.PdfRepository
import com.example.pdf.PdfTextEditOp
import com.example.pdf.PhotoOcrEngine
import com.example.ui.screens.PhotoToTextScreen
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
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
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
class TextEditingWorkflowsTest {

  @get:Rule val composeTestRule = createComposeRule()

  private lateinit var context: Context
  private lateinit var editorEngine: PdfEditorEngine

  @Before
  fun setup() {
    context = ApplicationProvider.getApplicationContext()
    PDFBoxResourceLoader.init(context)
    editorEngine = PdfEditorEngine(context)
    PhotoOcrEngine.offlineRecognizerOverride = null
  }

  @After
  fun tearDown() {
    PhotoOcrEngine.offlineRecognizerOverride = null
  }

  private fun idleFor(condition: () -> Boolean) {
    var attempts = 0
    while (condition() && attempts < 180) {
      ShadowLooper.idleMainLooper()
      Thread.sleep(25)
      ShadowLooper.idleMainLooper()
      attempts++
    }
    composeTestRule.waitForIdle()
  }

  private fun createTestPhotoFile(name: String): File {
    val externalDir = java.nio.file.Files.createTempDirectory("ocr_ext_photo_").toFile()
    val file = File(externalDir, name)
    file.parentFile?.mkdirs()
    val bmp = Bitmap.createBitmap(160, 100, Bitmap.Config.ARGB_8888)
    bmp.eraseColor(Color.WHITE)
    FileOutputStream(file).use { out ->
      bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
      out.flush()
    }
    bmp.recycle()
    return file
  }

  private fun createVerificationTextPdfWithLogo(target: File): File {
    target.parentFile?.mkdirs()
    val logo = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888)
    logo.eraseColor(Color.rgb(200, 30, 30))
    PDDocument().use { doc ->
      val page = PDPage(PDRectangle.A4)
      doc.addPage(page)
      val xLogo = LosslessFactory.createFromImage(doc, logo)
      PDPageContentStream(doc, page).use { cs ->
        cs.drawImage(xLogo, 60f, 740f, 44f, 44f)

        cs.beginText()
        cs.setNonStrokingColor(30, 58, 138)
        cs.setFont(PDType1Font.HELVETICA_BOLD, 13f)
        cs.newLineAtOffset(72f, 700f)
        cs.showText("OFFICE OF THE REGISTRAR GENERAL")
        cs.endText()

        cs.beginText()
        cs.setNonStrokingColor(0, 0, 0)
        cs.setFont(PDType1Font.HELVETICA, 10f)
        cs.newLineAtOffset(72f, 640f)
        cs.showText("07 August 2007")
        cs.endText()

        cs.beginText()
        cs.setNonStrokingColor(0, 0, 0)
        cs.setFont(PDType1Font.HELVETICA, 10f)
        cs.newLineAtOffset(460f, 640f)
        cs.showText("MALE")
        cs.endText()
      }
      doc.save(target)
    }
    logo.recycle()
    return target
  }

  private fun createScannedImageOnlyPdf(target: File): File {
    target.parentFile?.mkdirs()
    val scanBmp = Bitmap.createBitmap(200, 280, Bitmap.Config.ARGB_8888)
    scanBmp.eraseColor(Color.rgb(245, 245, 240))
    PDDocument().use { doc ->
      val page = PDPage(PDRectangle.A4)
      doc.addPage(page)
      val img = LosslessFactory.createFromImage(doc, scanBmp)
      PDPageContentStream(doc, page).use { cs ->
        cs.drawImage(img, 0f, 0f, PDRectangle.A4.width, PDRectangle.A4.height)
      }
      doc.save(target)
    }
    scanBmp.recycle()
    return target
  }

  @Test
  fun `photo to text complete workflow extracts edits undo redo copy paste saves reopens and exports`() {
    // Clean any existing test projects first
    val repo = OcrProjectRepository(context)
    runBlocking {
      repo.listProjects().forEach { repo.deleteProject(it.id) }
    }

    val sourcePhoto = createTestPhotoFile("ocr_source_receipt.png")
    val originalPhotoBytes = sourcePhoto.readBytes()

    val extractedSample = "Invoice #1042\nTotal: 500 USD\nStatus: Unpaid"
    PhotoOcrEngine.offlineRecognizerOverride = { _, pageIdx ->
      OcrPageResult(
        pageIndex = pageIdx,
        text = extractedSample,
        detectedLanguage = "English (Offline)",
        usedOnline = false,
      )
    }

    var reopenTrigger by mutableStateOf(0)
    var uriParam by mutableStateOf(listOf(Uri.fromFile(sourcePhoto)))

    composeTestRule.setContent {
      PocketPdfTheme {
        when (reopenTrigger) {
          0 -> {
            PhotoToTextScreen(
              isOnline = false,
              onBack = {},
              onSaveExportedPdfToHistory = { _, _ -> },
              initialSelectedUris = uriParam,
            )
          }
          1 -> Unit
          else -> {
            PhotoToTextScreen(
              isOnline = false,
              onBack = {},
              onSaveExportedPdfToHistory = { _, _ -> },
              initialSelectedUris = emptyList(),
            )
          }
        }
      }
    }
    composeTestRule.waitForIdle()

    // Extract text from photo
    composeTestRule.onNodeWithTag("photo_ocr_extract_button").performScrollTo().performClick()
    idleFor {
      composeTestRule.runCatching {
        composeTestRule.onNodeWithTag("photo_ocr_result_editor").fetchSemanticsNode()
      }.isFailure
    }

    composeTestRule.onNodeWithTag("photo_ocr_result_editor").assertIsDisplayed()
    composeTestRule.onNodeWithTag("photo_ocr_result_editor").assertTextContains("Invoice #1042", substring = true)

    // Edit existing words & add new text
    val editedV1 = "Invoice #1042\nTotal: 750 USD\nStatus: Paid"
    composeTestRule.onNodeWithTag("photo_ocr_result_editor").performTextReplacement(editedV1)
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("photo_ocr_result_editor").assertTextContains("Total: 750 USD", substring = true)

    // Undo and Redo
    composeTestRule.onNodeWithTag("photo_ocr_undo").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("photo_ocr_result_editor").assertTextContains("Total: 500 USD", substring = true)

    composeTestRule.onNodeWithTag("photo_ocr_redo").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("photo_ocr_result_editor").assertTextContains("Total: 750 USD", substring = true)

    // Select All + Copy -> verify system clipboard -> Delete -> Undo
    composeTestRule.onNodeWithTag("photo_ocr_select_all").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("photo_ocr_copy").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    val clipText = clipboard.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()
    assertEquals(editedV1, clipText)

    composeTestRule.onNodeWithTag("photo_ocr_delete").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("photo_ocr_undo").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("photo_ocr_result_editor").assertTextContains("Status: Paid", substring = true)

    // Append text
    val finalEdited = "Invoice #1042\nTotal: 750 USD\nStatus: Paid\nVerified by Pocket PDF"
    composeTestRule.onNodeWithTag("photo_ocr_result_editor").performTextReplacement(finalEdited)
    composeTestRule.waitForIdle()

    // Save as persistent OCR project
    composeTestRule.onNodeWithTag("photo_ocr_save_project").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("photo_ocr_project_name_input").performTextReplacement("Receipt Note 1042")
    composeTestRule.onNodeWithTag("photo_ocr_confirm_save_project").performClick()
    idleFor { runBlocking { repo.listProjects().isEmpty() } }

    val savedProjects = runBlocking { repo.listProjects() }
    assertEquals(1, savedProjects.size)
    val savedProject = savedProjects.first()
    assertEquals("Receipt Note 1042", savedProject.title)
    assertEquals(finalEdited, savedProject.text)

    // Close and reopen PhotoToTextScreen completely fresh
    composeTestRule.runOnUiThread { reopenTrigger = 1 }
    composeTestRule.waitForIdle()
    composeTestRule.runOnUiThread { reopenTrigger = 2 }
    composeTestRule.waitForIdle()
    idleFor {
      composeTestRule.runCatching {
        composeTestRule.onNodeWithTag("photo_ocr_project_${savedProject.id}").fetchSemanticsNode()
      }.isFailure
    }

    composeTestRule.onNodeWithTag("photo_ocr_project_${savedProject.id}").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("photo_ocr_result_editor").assertIsDisplayed()
    composeTestRule.onNodeWithTag("photo_ocr_result_editor").assertTextContains("Verified by Pocket PDF", substring = true)

    // Verify original image was NOT silently overwritten
    assertArrayEquals(originalPhotoBytes, sourcePhoto.readBytes())

    // Export as TXT & PDF and verify output files contain actual edited text
    val txtOut = File(context.cacheDir, "verified_ocr_export.txt")
    val pdfOut = File(context.cacheDir, "verified_ocr_export.pdf")
    runBlocking {
      PhotoOcrEngine.exportToTxt(finalEdited, txtOut)
      PhotoOcrEngine.exportToUnicodePdf(finalEdited, pdfOut, context)
    }
    assertTrue(txtOut.exists())
    assertEquals(finalEdited, txtOut.readText(Charsets.UTF_8))

    assertTrue(pdfOut.exists() && pdfOut.length() > 100L)
    PDDocument.load(pdfOut).use { exportedDoc ->
      val extractedFromPdf = PDFTextStripper().getText(exportedDoc)
      assertTrue("Expected edited OCR text inside exported PDF: $extractedFromPdf", extractedFromPdf.contains("Invoice #1042"))
      assertTrue(extractedFromPdf.contains("750 USD"))
      assertTrue(extractedFromPdf.contains("Verified by Pocket PDF"))
    }

    runBlocking { repo.deleteProject(savedProject.id) }
    sourcePhoto.delete()
    txtOut.delete()
    pdfOut.delete()
  }

  @Test
  fun `pdf text editing matches font and color without highlight, deletes, adds text, preserves unaffected content, and persists across reopen`() {
    val db =
      Room.inMemoryDatabaseBuilder(context, PocketPdfDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    try {
      val pdfEngine = PdfEngine(context)
      val repo = PdfRepository(db.managedPdfDao(), pdfEngine)
      val sourcePdf = createVerificationTextPdfWithLogo(File(pdfEngine.pdfDirectory, "birth_verification.pdf"))
      val originalPdfBytes = sourcePdf.readBytes()
      val entity = runBlocking { repo.registerFile(sourcePdf) }

      val prefs = context.getSharedPreferences("pocket_pdf_prefs", Context.MODE_PRIVATE)
      prefs.edit().putBoolean(KEY_EDITOR_ONBOARDING_SEEN, true).commit()

      val app = ApplicationProvider.getApplicationContext<PocketPdfApplication>()
      val vm = EditPdfViewModel(app, repo, editorEngine)
      var savedEntity: ManagedPdfEntity? = null

      composeTestRule.setContent {
        PocketPdfTheme {
          EditPdfWorkspaceScreen(
            viewModel = vm,
            sourceUriString = null,
            managedPdfId = entity.id,
            isOnline = false,
            onSavedToLibrary = { savedEntity = it },
            onBack = {},
          )
        }
      }

      idleFor { vm.isLoading.value || vm.pages.value.isEmpty() || vm.pageTextAnalysis.value == null }

      val analysis = vm.pageTextAnalysis.value
      assertNotNull(analysis)
      assertEquals(PageTextClassification.TEXT_EDITABLE, analysis!!.classification)
      assertTrue(analysis.directlyEditableCount >= 3)

      val spans = vm.extractedSpans.value
      val dobSpan = spans.firstOrNull { it.text.contains("07 August 2007") }
      val sexSpan = spans.firstOrNull { it.text == "MALE" }
      assertNotNull("Expected DOB span in PDF", dobSpan)
      assertNotNull("Expected MALE span in PDF", sexSpan)

      // Verify exact font, size, color auto-matching (regression fix for user screenshot)
      val draft = vm.createTextEditDraftFromSpan(dobSpan!!)
      assertEquals(EditorFontFamily.SANS, draft.fontFamily)
      assertFalse(draft.overrideFontFamily)
      assertEquals(Color.BLACK, draft.colorArgb)
      assertTrue("Expected ~10pt matched size, got ${draft.fontSizeSp}", draft.fontSizeSp in 9.5f..10.5f)
      assertFalse(draft.isBold)
      assertFalse(draft.useOverlayFallback)

      // Switch to Edit -> Edit Text toolbar cleanly
      composeTestRule.onNodeWithTag("category_edit").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("dock_replace_text").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("contextual_toolbar_replace").assertIsDisplayed()

      // Perform genuine text edit (replace "07 August 2007" -> "15 September 2009"), keeping matched font & black ink
      vm.applyStreamTextEdit(draft.copy(newText = "15 September 2009"))
      composeTestRule.waitForIdle()
      assertEquals(null, vm.selectedLayerId.value)

      // Delete "MALE" text span
      vm.deleteExistingPdfSpan(sexSpan!!)
      composeTestRule.waitForIdle()

      // Add new selectable text block
      vm.addLayer(
        PdfEditLayer.TextLayer(
          text = "Verified Record",
          normCenterX = 0.5f,
          normCenterY = 0.85f,
          fontFamily = EditorFontFamily.SANS,
          fontSizeSp = 11f,
          colorArgb = Color.rgb(30, 58, 138),
        ),
        selectAfter = false,
      )
      composeTestRule.waitForIdle()

      // Verify Undo & Redo work cleanly across stream edits
      vm.undo() // removes Added Text
      composeTestRule.waitForIdle()
      assertEquals(0, vm.pages.value.first().layers.size)
      vm.redo() // restores Added Text
      composeTestRule.waitForIdle()
      assertEquals(1, vm.pages.value.first().layers.size)

      // Save As Copy via UI Preview & Save modal so original file stays preserved
      composeTestRule.onNodeWithTag("edit_pdf_save_button").performClick()
      idleFor { vm.isBusyBuilding.value || vm.previewBitmaps.value.isEmpty() }

      composeTestRule.onNodeWithTag("final_preview_save_dialog").assertIsDisplayed()
      composeTestRule.onNodeWithTag("final_save_library_button").performScrollTo().performClick()
      idleFor { savedEntity == null || vm.isBusyBuilding.value }

      val exported = savedEntity
      assertNotNull("Expected saved PDF entity (status=${vm.statusMessage.value})", exported)
      val outFile = File(exported!!.filePath)
      assertTrue(outFile.exists())

      // Verify original PDF was preserved unmodified when using Save Copy
      assertArrayEquals(originalPdfBytes, sourcePdf.readBytes())

      // Reopen exported PDF and verify text changes, font, color, zero highlight, and intact logo/text/dimensions
      PDDocument.load(outFile).use { reopenedDoc ->
        assertEquals(1, reopenedDoc.numberOfPages)
        val reopenedPage = reopenedDoc.getPage(0)
        assertEquals(PDRectangle.A4.width, reopenedPage.mediaBox.width, 1f)
        assertEquals(PDRectangle.A4.height, reopenedPage.mediaBox.height, 1f)

        val imageCount =
          reopenedPage.resources.xObjectNames.count { name ->
            runCatching { reopenedPage.resources.getXObject(name) is PDImageXObject }.getOrDefault(false)
          }
        assertEquals("Expected embedded logo image to remain intact", 1, imageCount)

        val fullText = PDFTextStripper().getText(reopenedDoc)
        assertTrue("Expected updated text in reopened PDF: $fullText", fullText.contains("15 September 2009"))
        assertTrue("Expected added text in reopened PDF: $fullText", fullText.contains("Verified Record"))
        assertTrue("Expected unaffected heading in reopened PDF: $fullText", fullText.contains("OFFICE OF THE REGISTRAR GENERAL"))
        assertFalse("Old text must be removed from PDF: $fullText", fullText.contains("07 August 2007"))
        assertFalse("Deleted text must be removed from PDF: $fullText", Regex("\\bMALE\\b").containsMatchIn(fullText))

        // Verify zero highlight/rectangle operator was injected in stream for the edited span
        val rawStreamText = reopenedPage.contents.readBytes().toString(Charsets.ISO_8859_1)
        assertFalse("Edited PDF stream must not draw fake highlight rectangles ('re f')", rawStreamText.contains(" re\nf"))

        val reInspected = PdfContentTextEditor.inspectPage(context, reopenedDoc, reopenedPage, pageIndex = 0)
        val updatedSpan = reInspected.spans.firstOrNull { it.text.contains("15 September 2009") }
        assertNotNull("Expected updated text span to remain selectable/editable in reopened PDF", updatedSpan)
        assertEquals(Color.BLACK, updatedSpan!!.colorArgb)
        assertTrue("Expected preserved ~10pt font size, got ${updatedSpan.fontSizePt}", updatedSpan.fontSizePt in 9.5f..10.5f)
      }

      runBlocking {
        repo.deletePdf(entity)
        repo.deletePdf(exported)
      }
    } finally {
      db.close()
    }
  }

  @Test
  fun `scanned pdf reports OCR required guidance cleanly in workspace and viewModel`() {
    val db =
      Room.inMemoryDatabaseBuilder(context, PocketPdfDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    try {
      val pdfEngine = PdfEngine(context)
      val repo = PdfRepository(db.managedPdfDao(), pdfEngine)
      val scannedPdf = createScannedImageOnlyPdf(File(pdfEngine.pdfDirectory, "scanned_only.pdf"))
      val entity = runBlocking { repo.registerFile(scannedPdf) }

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
          )
        }
      }

      idleFor { vm.isLoading.value || vm.pages.value.isEmpty() || vm.pageTextAnalysis.value == null }

      val analysis = vm.pageTextAnalysis.value
      assertNotNull(analysis)
      assertEquals(PageTextClassification.SCANNED_NEEDS_OCR, analysis!!.classification)
      assertTrue(analysis.statusMessage.contains("OCR", ignoreCase = true))

      composeTestRule.onNodeWithTag("category_edit").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("dock_replace_text").performClick()
      composeTestRule.waitForIdle()

      composeTestRule.onNodeWithTag("contextual_toolbar_replace").assertIsDisplayed()
      composeTestRule.onNodeWithText("OCR", substring = true).assertIsDisplayed()

      runBlocking { repo.deletePdf(entity) }
    } finally {
      db.close()
    }
  }
}
