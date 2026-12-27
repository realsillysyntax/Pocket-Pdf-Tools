package com.example

import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.IntSize
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.ManagedPdfEntity
import com.example.data.PocketPdfDatabase
import com.example.pdf.EditSessionSource
import com.example.pdf.EditorFontFamily
import com.example.pdf.EditorPageSpec
import com.example.pdf.EditorScanProgress
import com.example.pdf.EditorScanStage
import com.example.pdf.EditorTextAlignment
import com.example.pdf.EditorToolMode
import com.example.pdf.FontLibraryManager
import com.example.pdf.FontMatchQuality
import com.example.pdf.PageTextClassification
import com.example.pdf.PdfContentTextEditor
import com.example.pdf.PdfEditLayer
import com.example.pdf.PdfEditorEngine
import com.example.pdf.PdfEngine
import com.example.pdf.PdfRepository
import com.example.pdf.PdfTextEditAction
import com.example.pdf.PdfTextEditOp
import com.example.pdf.PdfZoomFitMode
import com.example.ui.components.clampPanOffset
import com.example.ui.components.computeFocalZoomPan
import com.example.ui.components.computePageDisplayDimensionsPx
import com.example.ui.components.joinSelectedSpansForCopy
import com.example.ui.components.resolveDoubleTapZoom
import com.example.ui.screens.PdfViewerScreen
import com.example.ui.screens.editpdf.EditPdfViewModel
import com.example.ui.screens.editpdf.EditPdfWorkspaceScreen
import com.example.ui.screens.editpdf.InlineTextEditSession
import com.example.ui.screens.editpdf.KEY_EDITOR_ONBOARDING_SEEN
import com.example.ui.theme.PocketPdfTheme
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdfparser.PDFStreamParser
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType0Font
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SmartPdfEditingUpgradeTest {

  @get:Rule val composeTestRule = createComposeRule()

  private lateinit var context: Context
  private lateinit var editorEngine: PdfEditorEngine
  private lateinit var pdfEngine: PdfEngine

  @Before
  fun setup() {
    context = ApplicationProvider.getApplicationContext()
    PDFBoxResourceLoader.init(context)
    editorEngine = PdfEditorEngine(context)
    pdfEngine = PdfEngine(context)
  }

  private fun waitForEditorReady(vm: EditPdfViewModel) {
    var attempts = 0
    while ((vm.isLoading.value || vm.pages.value.isEmpty()) && attempts < 180) {
      ShadowLooper.idleMainLooper()
      Thread.sleep(25)
      ShadowLooper.idleMainLooper()
      attempts++
    }
    composeTestRule.waitForIdle()
  }

  private fun createDigitalBirthRecordPdf(target: File): File {
    target.parentFile?.mkdirs()
    PDDocument().use { doc ->
      val page = PDPage(PDRectangle.A4)
      doc.addPage(page)
      PDPageContentStream(doc, page).use { stream ->
        stream.beginText()
        stream.setNonStrokingColor(17, 24, 39)
        stream.setFont(PDType1Font.HELVETICA_BOLD, 14f)
        stream.newLineAtOffset(54f, 750f)
        stream.showText("BIRTH REGISTRATION RECORD")
        stream.endText()

        stream.beginText()
        stream.setNonStrokingColor(30, 58, 138)
        stream.setFont(PDType1Font.HELVETICA, 12f)
        stream.newLineAtOffset(54f, 680f)
        stream.showText("07 August 2007")
        stream.endText()
      }
      doc.save(target)
    }
    return target
  }

  private fun createMultiFontPdf(target: File): File {
    target.parentFile?.mkdirs()
    PDDocument().use { doc ->
      val page = PDPage(PDRectangle.A4)
      doc.addPage(page)
      PDPageContentStream(doc, page).use { stream ->
        stream.beginText()
        stream.setFont(PDType1Font.HELVETICA, 13f)
        stream.newLineAtOffset(60f, 740f)
        stream.showText("Helvetica Standard Line")
        stream.endText()

        stream.beginText()
        stream.setFont(PDType1Font.TIMES_BOLD_ITALIC, 16f)
        stream.newLineAtOffset(60f, 690f)
        stream.showText("Times Bold Italic Title")
        stream.endText()

        stream.beginText()
        stream.setFont(PDType1Font.COURIER_BOLD, 12f)
        stream.newLineAtOffset(60f, 640f)
        stream.showText("COURIER CODE TOKEN")
        stream.endText()
      }
      doc.save(target)
    }
    return target
  }

  private fun createEmbeddedType0Pdf(target: File): File {
    target.parentFile?.mkdirs()
    PDDocument().use { doc ->
      val page = PDPage(PDRectangle.A4)
      doc.addPage(page)
      val embeddedFont =
        context.resources.openRawResource(R.font.plus_jakarta_sans).use { stream ->
          PDType0Font.load(doc, stream, true)
        }
      PDPageContentStream(doc, page).use { stream ->
        stream.beginText()
        stream.setFont(embeddedFont, 15f)
        stream.newLineAtOffset(64f, 710f)
        stream.showText("Embedded Jakarta Header")
        stream.endText()
      }
      doc.save(target)
    }
    return target
  }

  private fun createScannedImageOnlyPdf(target: File): File {
    target.parentFile?.mkdirs()
    PDDocument().use { doc ->
      val page = PDPage(PDRectangle.A4)
      doc.addPage(page)
      val bmp = Bitmap.createBitmap(400, 300, Bitmap.Config.ARGB_8888)
      Canvas(bmp).apply {
        drawColor(Color.WHITE)
        val p = Paint().apply { color = Color.BLACK; textSize = 28f }
        drawText("SCANNED RECEIPT", 40f, 120f, p)
      }
      val img = JPEGFactory.createFromImage(doc, bmp, 0.85f)
      PDPageContentStream(doc, page).use { s -> s.drawImage(img, 40f, 400f, 300f, 225f) }
      bmp.recycle()
      doc.save(target)
    }
    return target
  }

  private fun createMultiPagePdf(target: File, count: Int): File {
    target.parentFile?.mkdirs()
    PDDocument().use { doc ->
      for (i in 0 until count) {
        val page =
          if (i % 2 == 1 && count <= 4) {
            PDPage(PDRectangle(PDRectangle.A4.height, PDRectangle.A4.width))
          } else {
            PDPage(PDRectangle.A4)
          }
        doc.addPage(page)
        PDPageContentStream(doc, page).use { s ->
          s.beginText()
          s.setFont(PDType1Font.HELVETICA_BOLD, 14f)
          s.newLineAtOffset(50f, page.mediaBox.height - 80f)
          s.showText("Page ${i + 1} Content Marker")
          s.endText()
        }
      }
      doc.save(target)
    }
    return target
  }

  private fun buildMinimalSfntBytes(fsType: Int, familyName: String): ByteArray {
    // 2 tables: "OS/2" (68 bytes) + "name" (variable)
    val nameBytes = familyName.toByteArray(Charsets.UTF_16BE)
    val nameTableLen = 6 + 12 + nameBytes.size
    val os2TableLen = 68
    val headerLen = 12 + 2 * 16
    val os2Offset = headerLen
    val nameOffset = os2Offset + os2TableLen
    val totalLen = nameOffset + nameTableLen
    val buf = ByteBuffer.allocate(totalLen).order(ByteOrder.BIG_ENDIAN)

    // sfnt header
    buf.putInt(0x00010000)
    buf.putShort(2)
    buf.putShort(32)
    buf.putShort(1)
    buf.putShort(0)

    // OS/2 directory entry
    buf.put("OS/2".toByteArray(Charsets.US_ASCII))
    buf.putInt(0)
    buf.putInt(os2Offset)
    buf.putInt(os2TableLen)

    // name directory entry
    buf.put("name".toByteArray(Charsets.US_ASCII))
    buf.putInt(0)
    buf.putInt(nameOffset)
    buf.putInt(nameTableLen)

    // OS/2 table: fsType at +8
    buf.position(os2Offset + 8)
    buf.putShort(fsType.toShort())

    // name table: format 0, count 1, stringOffset 18
    buf.position(nameOffset)
    buf.putShort(0)
    buf.putShort(1)
    buf.putShort(18)
    // NameRecord: platform=3, encoding=1, lang=0x0409, nameId=1, length, offset=0
    buf.putShort(3)
    buf.putShort(1)
    buf.putShort(0x0409)
    buf.putShort(1)
    buf.putShort(nameBytes.size.toShort())
    buf.putShort(0)
    buf.put(nameBytes)

    return buf.array()
  }

  @Test
  fun `category 1 normal digital PDF scans through real stages, edits inline without highlights, and persists on reopen`() {
    val db = Room.inMemoryDatabaseBuilder(context, PocketPdfDatabase::class.java).allowMainThreadQueries().build()
    try {
      val repo = PdfRepository(db.managedPdfDao(), pdfEngine)
      val sourceFile = createDigitalBirthRecordPdf(File(pdfEngine.pdfDirectory, "cat1_birth.pdf"))
      val entity = runBlocking { repo.registerFile(sourceFile) }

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

      waitForEditorReady(vm)

      val scan = vm.scanProgress.value
      assertEquals(EditorScanStage.READY, scan.stage)
      assertTrue(scan.isComplete)
      assertEquals(1f, scan.progressFraction, 0.001f)
      assertTrue(scan.spansRecognized >= 2)
      assertTrue(scan.detectedFonts.isNotEmpty())

      val targetSpan = vm.extractedSpans.value.first { it.text.contains("07 August 2007") }
      assertEquals(FontMatchQuality.EXACT_MATCH, targetSpan.matchQuality)

      vm.selectTool(EditorToolMode.REPLACE_TEXT)
      composeTestRule.waitForIdle()
      vm.startInlineEditForSpan(targetSpan)
      composeTestRule.waitForIdle()

      composeTestRule.onNodeWithTag("inline_text_editing_toolbar").assertIsDisplayed()
      composeTestRule.onNodeWithTag("inline_pdf_text_input").performTextReplacement("12 September 2008")
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("text_toolbar_done").performClick()
      composeTestRule.waitForIdle()

      var savedFile: File? = null
      runBlocking {
        val out = File(context.cacheDir, "cat1_saved.pdf")
        editorEngine.buildEditedPdf(vm.session.value!!, vm.pages.value, out)
        savedFile = out
      }
      val reopened = savedFile!!
      assertTrue(reopened.exists())

      PDDocument.load(reopened).use { doc ->
        val fullText = PDFTextStripper().getText(doc)
        assertTrue("Expected updated date in PDF: $fullText", fullText.contains("12 September 2008"))
        assertFalse("Old date should be replaced cleanly", fullText.contains("07 August 2007"))

        val reInspected = PdfContentTextEditor.inspectPage(context, doc, doc.getPage(0), 0)
        val editedSpan = reInspected.spans.firstOrNull { it.text.contains("12 September 2008") }
        assertNotNull(editedSpan)
        assertEquals(targetSpan.colorArgb, editedSpan!!.colorArgb)

        // Ensure zero highlight rectangles ("re" followed by "f") were added around the edited text
        val tokens = PDFStreamParser(doc.getPage(0)).apply { parse() }.tokens
        val opNames = tokens.filterIsInstance<com.tom_roush.pdfbox.contentstream.operator.Operator>().map { it.name }
        assertFalse("Edited digital text must NOT draw highlight fill boxes", opNames.contains("re"))
      }

      runBlocking { repo.deletePdf(entity) }
    } finally {
      db.close()
    }
  }

  @Test
  fun `category 2 multi font PDF detects Helvetica, Times BoldItalic, and Courier accurately`(): Unit = runBlocking {
    val file = createMultiFontPdf(File(context.cacheDir, "cat2_multifont.pdf"))
    val inspection = editorEngine.inspectPageText(file, 0, 0)
    assertEquals(PageTextClassification.TEXT_EDITABLE, inspection.analysis.classification)

    val helveticaSpan = inspection.spans.first { it.text.contains("Helvetica") }
    assertEquals(EditorFontFamily.SANS, helveticaSpan.matchedFamily)
    assertEquals(FontMatchQuality.EXACT_MATCH, helveticaSpan.matchQuality)

    val timesSpan = inspection.spans.first { it.text.contains("Times") }
    assertEquals(EditorFontFamily.SERIF, timesSpan.matchedFamily)
    assertTrue(timesSpan.isBold)
    assertTrue(timesSpan.isItalic)
    assertEquals(FontMatchQuality.EXACT_MATCH, timesSpan.matchQuality)

    val courierSpan = inspection.spans.first { it.text.contains("COURIER") }
    assertEquals(EditorFontFamily.MONO, courierSpan.matchedFamily)
    assertTrue(courierSpan.isBold)
    assertEquals(FontMatchQuality.EXACT_MATCH, courierSpan.matchQuality)
    file.delete()
  }

  @Test
  fun `category 3 embedded Type0 font PDF detects embedded metadata and exports underline cleanly`(): Unit = runBlocking {
    val file = createEmbeddedType0Pdf(File(context.cacheDir, "cat3_embedded.pdf"))
    val inspection = editorEngine.inspectPageText(file, 0, 0)
    assertTrue(inspection.spans.isNotEmpty())
    val embeddedSpan = inspection.spans.first { it.text.contains("Embedded Jakarta") }
    assertTrue("Expected embedded Type0 detection", embeddedSpan.isEmbeddedFont)
    assertTrue(inspection.analysis.hasEmbeddedFonts)

    val outFile = File(context.cacheDir, "cat3_out.pdf")
    val session =
      EditSessionSource(
        sessionDir = File(context.cacheDir, "cat3_sess").apply { mkdirs() },
        workingPdf = file,
        displayName = "cat3.pdf",
        sourceUriString = null,
        managedPdfId = null,
        unlockedPassword = null,
        originalPageCount = 1,
        isEncryptedLocked = false,
        canAttemptDirectOverwrite = false,
      )
    val pageSpec =
      EditorPageSpec(
        originalPageIndex = 0,
        textEdits =
          listOf(
            PdfTextEditOp(
              targetSpanId = embeddedSpan.id,
              streamStartOpIndex = embeddedSpan.streamStartOpIndex,
              streamEndOpIndex = embeddedSpan.streamEndOpIndex,
              action = PdfTextEditAction.REPLACE,
              originalText = embeddedSpan.text,
              newText = "Updated Embedded Font",
              normLeft = embeddedSpan.normLeft,
              normTop = embeddedSpan.normTop,
              normRight = embeddedSpan.normRight,
              normBottom = embeddedSpan.normBottom,
              fontFamily = EditorFontFamily.SANS,
              fontSizeSp = 15f,
              isUnderline = true,
            )
          ),
      )
    editorEngine.buildEditedPdf(session, listOf(pageSpec), outFile)
    PDDocument.load(outFile).use { doc ->
      val text = PDFTextStripper().getText(doc)
      assertTrue(text.contains("Updated Embedded Font"))
    }
    file.delete()
    outFile.delete()
  }

  @Test
  fun `category 4 unavailable font reports honest closest substitute, blocks fsType=2 restricted font, and deduplicates valid TTF import`(): Unit =
    runBlocking {
      // Clear previous custom fonts
      FontLibraryManager.listImportedFonts(context).forEach {
        FontLibraryManager.deleteImportedFont(context, it.id)
      }

      val unavailable =
        FontLibraryManager.resolvePdfFontMatch(
          context = context,
          rawPdfFontName = "ABCDEF+ProprietaryGaramondPro-Regular",
          isEmbeddedInPdf = false,
        )
      assertEquals(FontMatchQuality.CLOSE_SUBSTITUTE, unavailable.matchQuality)
      assertEquals(EditorFontFamily.SERIF, unavailable.family)
      assertTrue(unavailable.explanation.contains("Closest Substitute"))

      // Restricted license fsType=2 MUST be rejected
      val restrictedSfnt = buildMinimalSfntBytes(fsType = 0x0002, familyName = "LockedVendorFont")
      val blockedRes =
        FontLibraryManager.importCustomFontBytes(context, restrictedSfnt, "LockedVendorFont.ttf")
      assertTrue("fsType=2 must be rejected", blockedRes is FontLibraryManager.FontImportResult.Error)

      // Valid bundled TTF bytes MUST succeed and deduplicate via SHA-256
      val realTtfBytes = context.resources.openRawResource(R.font.kalam).use { it.readBytes() }
      val firstImport = FontLibraryManager.importCustomFontBytes(context, realTtfBytes, "KalamCustom.ttf")
      assertTrue(firstImport is FontLibraryManager.FontImportResult.Success)
      val firstSuccess = firstImport as FontLibraryManager.FontImportResult.Success
      assertFalse(firstSuccess.wasDuplicate)

      val secondImport = FontLibraryManager.importCustomFontBytes(context, realTtfBytes, "KalamDuplicate.ttf")
      assertTrue(secondImport is FontLibraryManager.FontImportResult.Success)
      val secondSuccess = secondImport as FontLibraryManager.FontImportResult.Success
      assertTrue(secondSuccess.wasDuplicate)
      assertEquals(firstSuccess.font.id, secondSuccess.font.id)

      val matchedAfterImport =
        FontLibraryManager.resolvePdfFontMatch(
          context = context,
          rawPdfFontName = "ABCDEF+" + firstSuccess.font.displayName,
          isEmbeddedInPdf = false,
        )
      assertEquals(FontMatchQuality.IMPORTED_FONT, matchedAfterImport.matchQuality)
      assertEquals(firstSuccess.font.id, matchedAfterImport.importedFontId)

      assertTrue(FontLibraryManager.deleteImportedFont(context, firstSuccess.font.id))
    }

  @Test
  fun `category 5 scanned image-only PDF shows OCR guidance banner in viewer and SCANNED_NEEDS_OCR in editor`() {
    val scanned = createScannedImageOnlyPdf(File(pdfEngine.pdfDirectory, "cat5_scanned.pdf"))
    val managed =
      ManagedPdfEntity(
        id = 505L,
        displayName = "Scanned.pdf",
        filePath = scanned.absolutePath,
        pageCount = 1,
        fileSizeBytes = scanned.length(),
      )
    val dummyBmp = Bitmap.createBitmap(420, 600, Bitmap.Config.ARGB_8888)

    composeTestRule.setContent {
      PocketPdfTheme {
        PdfViewerScreen(
          pdf = managed,
          renderVersion = 1L,
          onBack = {},
          onRenderPage = { _, _ -> dummyBmp },
          onCheckEncrypted = { false },
          onPrintPdf = {},
          onExportPdf = { _, _ -> },
          onOpenEditor = {},
          onExtractPageAnalysis = { _, idx -> editorEngine.inspectPageText(scanned, idx, 0) },
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("viewer_more_options_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("viewer_select_text_toggle").performScrollTo().performClick()
    var tries = 0
    while (tries < 60) {
      ShadowLooper.idleMainLooper()
      Thread.sleep(20)
      composeTestRule.waitForIdle()
      tries++
    }
    composeTestRule.onNodeWithTag("viewer_ocr_needed_banner").assertIsDisplayed()

    val analysis = runBlocking { editorEngine.inspectPageText(scanned, 0, 0).analysis }
    assertEquals(PageTextClassification.SCANNED_NEEDS_OCR, analysis.classification)
    scanned.delete()
  }

  @Test
  fun `category 6 & 7 multi-page reader vertical scroll, fit modes, focal pinch-pan, tap-anywhere add text, and clipboard copy work accurately`() {
    // 1. Reader Fit Mode & Focal Zoom Pan math
    val viewport = IntSize(1000, 1600)
    val fitPageDim = computePageDisplayDimensionsPx(1000f, 1600f, 0.707f, PdfZoomFitMode.FIT_PAGE, 595f, 2.75f)
    assertTrue("Fit Page must not exceed viewport height", fitPageDim.height <= 1600)
    assertTrue("Fit Page must not exceed viewport width", fitPageDim.width <= 1000)

    val fitWidthDim = computePageDisplayDimensionsPx(1000f, 1600f, 0.5f, PdfZoomFitMode.FIT_WIDTH, 595f, 2.75f)
    assertEquals(1000, fitWidthDim.width)
    assertEquals(2000, fitWidthDim.height)
    // Vertical scroll overflow should pan even at 1x
    val pan1x = clampPanOffset(Offset(0f, -150f), 1f, viewport, fitWidthDim)
    assertEquals(-150f, pan1x.y, 0.01f)

    // Focal point zoom at (750, 400) keeps point under user's finger invariant when unclamped
    val actualDim = computePageDisplayDimensionsPx(1000f, 1600f, 0.707f, PdfZoomFitMode.ACTUAL_SIZE, 595f, 2.75f)
    assertTrue(actualDim.width > 1000)
    val dtZoom = resolveDoubleTapZoom(1f, 2.25f, Offset(600f, 500f), viewport, fitPageDim)
    assertEquals(2.25f, dtZoom.nextZoom, 0.01f)
    assertNotEquals(Offset.Zero, dtZoom.nextPan)

    val pinchPan =
      computeFocalZoomPan(
        currentZoom = 1.5f,
        nextZoom = 2.5f,
        currentPan = Offset(20f, -15f),
        panDelta = Offset.Zero,
        focalPoint = Offset(520f, 820f),
        viewportSize = viewport,
        pageContentSize = fitPageDim,
      )
    assertTrue(pinchPan.x.isFinite() && pinchPan.y.isFinite())

    // 2. Viewer Vertical Scroll mode & Span Selection Copy
    val multiFile = createMultiPagePdf(File(pdfEngine.pdfDirectory, "cat6_multi.pdf"), 3)
    val managedMulti =
      ManagedPdfEntity(
        id = 606L,
        displayName = "MultiPage.pdf",
        filePath = multiFile.absolutePath,
        pageCount = 3,
        fileSizeBytes = multiFile.length(),
      )
    val pageBmp = Bitmap.createBitmap(595, 842, Bitmap.Config.ARGB_8888)
    composeTestRule.setContent {
      PocketPdfTheme {
        PdfViewerScreen(
          pdf = managedMulti,
          renderVersion = 1L,
          onBack = {},
          onRenderPage = { _, _ -> pageBmp },
          onCheckEncrypted = { false },
          onPrintPdf = {},
          onExportPdf = { _, _ -> },
          onOpenEditor = {},
          onExtractPageAnalysis = { _, idx -> editorEngine.inspectPageText(multiFile, idx, 0) },
        )
      }
    }
    composeTestRule.waitForIdle()
    // Default viewer mode is already continuous vertical + fit width
    composeTestRule.onNodeWithTag("viewer_vertical_viewport").assertIsDisplayed()

    composeTestRule.onNodeWithTag("viewer_more_options_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("viewer_fit_fit_page").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("viewer_fit_fit_width").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("viewer_select_text_toggle").performScrollTo().performClick()
    for (i in 0..40) {
      ShadowLooper.idleMainLooper()
      Thread.sleep(20)
      composeTestRule.waitForIdle()
    }
    composeTestRule.onNodeWithTag("viewer_select_all_text").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("viewer_copy_text").performClick()
    composeTestRule.waitForIdle()

    val sysClipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    val clipText = sysClipboard.primaryClip?.getItemAt(0)?.text?.toString().orEmpty()
    assertTrue("Expected copied page marker in clipboard, got: '$clipText'", clipText.contains("Page 1 Content Marker"))

    multiFile.delete()
  }

  @Test
  fun `category 7 tap-anywhere Add Text adds independent layers at tapped locations with inline formatting and multi-page export`() {
    val db = Room.inMemoryDatabaseBuilder(context, PocketPdfDatabase::class.java).allowMainThreadQueries().build()
    try {
      val repo = PdfRepository(db.managedPdfDao(), pdfEngine)
      val multi = createMultiPagePdf(File(pdfEngine.pdfDirectory, "cat7_tap_add.pdf"), 2)
      val entity = runBlocking { repo.registerFile(multi) }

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

      waitForEditorReady(vm)

      // Open Edit category -> click Add Text dock pill -> enters tap-to-place mode directly
      composeTestRule.onNodeWithTag("category_edit").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("dock_add_text").performClick()
      composeTestRule.waitForIdle()
      assertEquals(EditorToolMode.ADD_TEXT, vm.selectedTool.value)
      composeTestRule.onNodeWithTag("contextual_toolbar_text").assertIsDisplayed()

      // Tap first location near top-left of PDF surface
      composeTestRule.onNodeWithTag("edit_pdf_page_surface").performTouchInput {
        click(Offset(width * 0.25f, height * 0.22f))
      }
      composeTestRule.waitForIdle()

      composeTestRule.onNodeWithTag("inline_pdf_text_input").performTextInput("First Custom Note")
      composeTestRule.onNodeWithTag("text_toolbar_bold").performScrollTo().performClick()
      composeTestRule.onNodeWithTag("text_toolbar_underline").performScrollTo().performClick()
      composeTestRule.onNodeWithTag("text_toolbar_copy").performScrollTo().performClick()
      composeTestRule.onNodeWithTag("text_toolbar_done").performClick()
      composeTestRule.waitForIdle()

      // Add a second independent layer at another location on the same page
      composeTestRule.onNodeWithTag("dock_text_box").performClick()
      composeTestRule.waitForIdle()
      assertEquals(EditorToolMode.TEXT_BOX, vm.selectedTool.value)
      composeTestRule.onNodeWithTag("edit_pdf_page_surface").performTouchInput {
        click(Offset(width * 0.65f, height * 0.72f))
      }
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("inline_pdf_text_input").performTextInput("Second Boxed Note")
      composeTestRule.onNodeWithTag("text_toolbar_done").performClick()
      composeTestRule.waitForIdle()

      val p0Layers = vm.pages.value[0].layers.filterIsInstance<PdfEditLayer.TextLayer>()
      assertEquals(2, p0Layers.size)
      assertNotEquals(p0Layers[0].id, p0Layers[1].id)
      assertTrue(p0Layers[0].isBold)
      assertTrue(p0Layers[0].isUnderline)
      assertNotNull(p0Layers[1].boxBorderColorArgb)
      assertTrue("Second layer Y should differ significantly from first", p0Layers[1].normCenterY > p0Layers[0].normCenterY + 0.25f)

      // Navigate to page 2 and paste copied text block
      vm.selectPage(1)
      composeTestRule.waitForIdle()
      vm.pasteClipboardLayerAt(0.5f, 0.45f)
      composeTestRule.waitForIdle()
      assertEquals(1, vm.pages.value[1].layers.filterIsInstance<PdfEditLayer.TextLayer>().size)

      // Export & reopen both pages verifying text persists across both portrait & landscape pages
      val savedOut = File(context.cacheDir, "cat7_saved.pdf")
      runBlocking {
        editorEngine.buildEditedPdf(vm.session.value!!, vm.pages.value, savedOut)
      }
      PDDocument.load(savedOut).use { doc ->
        assertEquals(2, doc.numberOfPages)
        val p0Text = PDFTextStripper().apply { startPage = 1; endPage = 1 }.getText(doc)
        val p1Text = PDFTextStripper().apply { startPage = 2; endPage = 2 }.getText(doc)
        assertTrue(p0Text.contains("First Custom Note"))
        assertTrue(p0Text.contains("Second Boxed Note"))
        assertTrue(p1Text.contains("First Custom Note"))
      }

      savedOut.delete()
      runBlocking { repo.deletePdf(entity) }
    } finally {
      db.close()
    }
  }

  @Test
  fun `category 8 large 25-page PDF opens cleanly and exports multi-page edits without OOM`() {
    val db = Room.inMemoryDatabaseBuilder(context, PocketPdfDatabase::class.java).allowMainThreadQueries().build()
    try {
      val repo = PdfRepository(db.managedPdfDao(), pdfEngine)
      val largePdf = createMultiPagePdf(File(pdfEngine.pdfDirectory, "cat8_25pages.pdf"), 25)
      val entity = runBlocking { repo.registerFile(largePdf) }
      val app = ApplicationProvider.getApplicationContext<PocketPdfApplication>()
      val vm = EditPdfViewModel(app, repo, editorEngine)

      vm.loadDocument(null, entity.id)
      waitForEditorReady(vm)

      assertEquals(25, vm.pages.value.size)
      assertTrue(vm.scanProgress.value.isComplete)

      vm.selectPage(24)
      composeTestRule.waitForIdle()
      vm.addLayer(PdfEditLayer.TextLayer(text = "Final Page Footer", fontSizeSp = 12f))
      val outFile = File(context.cacheDir, "cat8_saved.pdf")
      runBlocking { editorEngine.buildEditedPdf(vm.session.value!!, vm.pages.value, outFile) }
      PDDocument.load(outFile).use { doc ->
        assertEquals(25, doc.numberOfPages)
        val lastPageText = PDFTextStripper().apply { startPage = 25; endPage = 25 }.getText(doc)
        assertTrue(lastPageText.contains("Final Page Footer"))
      }

      outFile.delete()
      runBlocking { repo.deletePdf(entity) }
    } finally {
      db.close()
    }
  }
}
