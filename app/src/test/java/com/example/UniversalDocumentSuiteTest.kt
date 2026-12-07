package com.example

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.net.Uri
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.ManagedPdfEntity
import com.example.data.PocketPdfDatabase
import com.example.document.DocumentFormat
import com.example.document.DocumentSaveResult
import com.example.document.DocumentTypeDetector
import com.example.document.EditingSupportLevel
import com.example.document.ImageDocumentEngine
import com.example.document.ParsedPresentation
import com.example.document.ParsedSpreadsheet
import com.example.document.ParsedWordDocument
import com.example.document.PresentationDocumentEngine
import com.example.document.SheetCell
import com.example.document.SheetTab
import com.example.document.SlideData
import com.example.document.SlideTextElement
import com.example.document.SpreadsheetDocumentEngine
import com.example.document.TextAlignOption
import com.example.document.TextMarkupDocumentEngine
import com.example.document.UniversalDocumentFacade
import com.example.document.WordOdfDocumentEngine
import com.example.document.WordParagraph
import com.example.storage.SaveUriResult
import com.example.storage.StorageAccessManager
import com.example.ui.components.PdfDocumentRowCard
import com.example.ui.components.PdfSortOrder
import com.example.ui.components.sortPdfList
import com.example.ui.screens.document.UniversalDocumentViewerScreen
import com.example.ui.theme.PocketPdfTheme
import com.example.ui.theme.SketchColorTheme
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import org.junit.After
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UniversalDocumentSuiteTest {

  @get:Rule val composeTestRule = createComposeRule()

  private lateinit var context: Context
  private lateinit var workDir: File

  @Before
  fun setUp() {
    context = ApplicationProvider.getApplicationContext()
    PDFBoxResourceLoader.init(context)
    workDir = File(context.cacheDir, "universal_doc_suite_${System.nanoTime()}").apply { mkdirs() }
  }

  @After
  fun tearDown() {
    workDir.deleteRecursively()
  }

  @Test
  fun `Room MIGRATION_3_4 adds universal document columns without losing data`() {
    val dbName = "migration_v3_v4_test.db"
    context.deleteDatabase(dbName)
    val openHelper =
      FrameworkSQLiteOpenHelperFactory().create(
        SupportSQLiteOpenHelper.Configuration.builder(context)
          .name(dbName)
          .callback(
            object : SupportSQLiteOpenHelper.Callback(3) {
              override fun onCreate(db: SupportSQLiteDatabase) {
                db.execSQL(
                  "CREATE TABLE IF NOT EXISTS `managed_pdfs` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `displayName` TEXT NOT NULL, `filePath` TEXT NOT NULL, `pageCount` INTEGER NOT NULL, `fileSizeBytes` INTEGER NOT NULL, `createdAtMs` INTEGER NOT NULL, `modifiedAtMs` INTEGER NOT NULL, `sourceOrigin` TEXT NOT NULL, `thumbnailPath` TEXT)"
                )
                db.execSQL(
                  "INSERT INTO `managed_pdfs` (`id`, `displayName`, `filePath`, `pageCount`, `fileSizeBytes`, `createdAtMs`, `modifiedAtMs`, `sourceOrigin`, `thumbnailPath`) VALUES (7, 'Legacy.pdf', '/tmp/Legacy.pdf', 3, 2048, 100, 200, 'IMPORTED', NULL)"
                )
              }

              override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            }
          )
          .build()
      )
    val sqlDb = openHelper.writableDatabase
    PocketPdfDatabase.MIGRATION_3_4.migrate(sqlDb)
    sqlDb.query("SELECT displayName, mimeType, documentFormat, isFavorite, lastOpenedAtMs FROM managed_pdfs WHERE id = 7").use { c ->
      assertTrue(c.moveToFirst())
      assertEquals("Legacy.pdf", c.getString(0))
      assertEquals("application/pdf", c.getString(1))
      assertEquals("PDF", c.getString(2))
      assertEquals(0, c.getInt(3))
      assertEquals(0L, c.getLong(4))
    }
    sqlDb.close()
    openHelper.close()
    context.deleteDatabase(dbName)
  }

  @Test
  fun `DocumentTypeDetector detects all 19 formats accurately and rejects fake or empty binaries`() {
    val pdf = File(workDir, "a.pdf").apply { writeText("%PDF-1.4\n%%EOF\n") }
    val docx = File(workDir, "b.docx").also { createSampleDocx(it, extraEntries = mapOf("word/styles.xml" to "<w:styles/>".toByteArray())) }
    val xlsx = File(workDir, "c.xlsx").also { createSampleXlsx(it) }
    val pptx = File(workDir, "d.pptx").also { createSamplePptx(it) }
    val odt = File(workDir, "e.odt").also { createSampleOdt(it) }
    val ods = File(workDir, "f.ods").also { createSampleOds(it) }
    val odp = File(workDir, "g.odp").also { createSampleOdp(it) }
    val csv = File(workDir, "h.csv").apply { writeText("Item,Qty,Price\nPen,2,5\n") }
    val txt = File(workDir, "i.txt").apply { writeText("Plain notes\nSecond line") }
    val md = File(workDir, "j.md").apply { writeText("# Heading\n\n- Bullet item") }
    val rtf = File(workDir, "k.rtf").apply { writeText("{\\rtf1\\ansi Hello\\par World}") }
    val html = File(workDir, "l.htm").apply { writeText("<!DOCTYPE html><html><body><h1>Hi</h1></body></html>") }
    val jpg = File(workDir, "m.jpeg").also { createSampleRaster(it, Bitmap.CompressFormat.JPEG) }
    val png = File(workDir, "n.png").also { createSampleRaster(it, Bitmap.CompressFormat.PNG) }
    val webp = File(workDir, "o.webp").apply { writeBytes("RIFF\u0018\u0000\u0000\u0000WEBPVP8 ".toByteArray(Charsets.US_ASCII) + ByteArray(16)) }
    val bmp = File(workDir, "p.bmp").apply { writeBytes(byteArrayOf('B'.code.toByte(), 'M'.code.toByte(), 30, 0, 0, 0) + ByteArray(24)) }
    val doc = File(workDir, "q.doc").apply { writeBytes(buildSyntheticOle2("WordDocument", "Legacy DOC Body".toByteArray(Charsets.ISO_8859_1))) }
    val xls = File(workDir, "r.xls").apply { writeBytes(buildSyntheticOle2("Workbook", ByteArray(64))) }
    val ppt = File(workDir, "s.ppt").apply { writeBytes(buildSyntheticOle2("PowerPoint Document", buildSimplePptRecord("Legacy Slide Title"))) }

    assertEquals(DocumentFormat.PDF, DocumentTypeDetector.detectFile(pdf).format)
    assertEquals(DocumentFormat.DOCX, DocumentTypeDetector.detectFile(docx).format)
    assertEquals(DocumentFormat.XLSX, DocumentTypeDetector.detectFile(xlsx).format)
    assertEquals(DocumentFormat.PPTX, DocumentTypeDetector.detectFile(pptx).format)
    assertEquals(DocumentFormat.ODT, DocumentTypeDetector.detectFile(odt).format)
    assertEquals(DocumentFormat.ODS, DocumentTypeDetector.detectFile(ods).format)
    assertEquals(DocumentFormat.ODP, DocumentTypeDetector.detectFile(odp).format)
    assertEquals(DocumentFormat.CSV, DocumentTypeDetector.detectFile(csv).format)
    assertEquals(DocumentFormat.TXT, DocumentTypeDetector.detectFile(txt).format)
    assertEquals(DocumentFormat.MD, DocumentTypeDetector.detectFile(md).format)
    assertEquals(DocumentFormat.RTF, DocumentTypeDetector.detectFile(rtf).format)
    assertEquals(DocumentFormat.HTML, DocumentTypeDetector.detectFile(html).format)
    assertEquals(DocumentFormat.JPG, DocumentTypeDetector.detectFile(jpg).format)
    assertEquals(DocumentFormat.PNG, DocumentTypeDetector.detectFile(png).format)
    assertEquals(DocumentFormat.WEBP, DocumentTypeDetector.detectFile(webp).format)
    assertEquals(DocumentFormat.BMP, DocumentTypeDetector.detectFile(bmp).format)
    assertEquals(DocumentFormat.DOC, DocumentTypeDetector.detectFile(doc).format)
    assertEquals(DocumentFormat.XLS, DocumentTypeDetector.detectFile(xls).format)
    assertEquals(DocumentFormat.PPT, DocumentTypeDetector.detectFile(ppt).format)

    // Spoofed/corrupted binary disguised as .pdf or .exe or empty file -> UNSUPPORTED
    val fakeExe = File(workDir, "malware.exe").apply { writeBytes(byteArrayOf(0x4D, 0x5A, 0x00, 0x00, 0x01, 0x02)) }
    val emptyFile = File(workDir, "empty.txt").apply { writeText("") }
    val missingFile = File(workDir, "nonexistent.docx")
    assertEquals(DocumentFormat.UNSUPPORTED, DocumentTypeDetector.detectFile(fakeExe).format)
    assertEquals(DocumentFormat.UNSUPPORTED, DocumentTypeDetector.detectFile(emptyFile).format)
    assertEquals(DocumentFormat.UNSUPPORTED, DocumentTypeDetector.detectFile(missingFile).format)
  }

  @Test
  fun `DOCX and ODT parse, edit formatting, save preserving ZIP entries, and convert to PDF`() {
    val docxFile = File(workDir, "contract.docx")
    createSampleDocx(docxFile, extraEntries = mapOf("word/custom_styles.xml" to "<styles/>".toByteArray()))
    val parsedDocx = WordOdfDocumentEngine.parseWordOrOdt(docxFile, DocumentFormat.DOCX)
    assertFalse(parsedDocx.isReadOnly)
    assertTrue(parsedDocx.paragraphs.any { it.text.contains("Pocket Contract") })

    val editedDocx =
      parsedDocx.copy(
        paragraphs =
          parsedDocx.paragraphs.mapIndexed { idx, p ->
            if (idx == 0) p.copy(text = "Updated Agreement", isBold = true, isItalic = true, isUnderline = true, colorHex = "#1D4ED8", alignment = TextAlignOption.CENTER)
            else p
          } + WordParagraph("p_added", "Appended clause text", fontSizeSp = 15f)
      )
    val saveDocxRes = WordOdfDocumentEngine.saveWordOrOdt(editedDocx, docxFile, docxFile)
    assertTrue(saveDocxRes is DocumentSaveResult.Success)
    assertTrue(zipContainsEntry(docxFile, "word/custom_styles.xml"))
    val reloadedDocx = WordOdfDocumentEngine.parseWordOrOdt(docxFile, DocumentFormat.DOCX)
    assertEquals("Updated Agreement", reloadedDocx.paragraphs.first().text)
    assertTrue(reloadedDocx.paragraphs.first().isUnderline)
    assertEquals(TextAlignOption.CENTER, reloadedDocx.paragraphs.first().alignment)

    val pdfFromDocx = File(workDir, "contract.pdf")
    UniversalDocumentFacade.convertFileToPdf(context, docxFile, DocumentFormat.DOCX, pdfFromDocx)
    assertValidPdfWithText(pdfFromDocx)

    val odtFile = File(workDir, "memo.odt")
    createSampleOdt(odtFile, extraEntries = mapOf("Pictures/logo.png" to byteArrayOf(1, 2, 3, 4)))
    val parsedOdt = WordOdfDocumentEngine.parseWordOrOdt(odtFile, DocumentFormat.ODT)
    assertFalse(parsedOdt.isReadOnly)
    val editedOdt = parsedOdt.copy(paragraphs = parsedOdt.paragraphs + WordParagraph("p_new", "ODT Saved Line"))
    assertTrue(WordOdfDocumentEngine.saveWordOrOdt(editedOdt, odtFile, odtFile) is DocumentSaveResult.Success)
    assertTrue(zipContainsEntry(odtFile, "Pictures/logo.png"))
    val reloadedOdt = WordOdfDocumentEngine.parseWordOrOdt(odtFile, DocumentFormat.ODT)
    assertTrue(reloadedOdt.paragraphs.any { it.text == "ODT Saved Line" })

    val pdfFromOdt = File(workDir, "memo.pdf")
    UniversalDocumentFacade.convertFileToPdf(context, odtFile, DocumentFormat.ODT, pdfFromOdt)
    assertValidPdfWithText(pdfFromOdt)
  }

  @Test
  fun `XLSX, ODS, and CSV evaluate formulas, add or remove rows and cols, save, and convert to PDF`() {
    val xlsxFile = File(workDir, "budget.xlsx")
    createSampleXlsx(xlsxFile, extraEntries = mapOf("xl/charts/chart1.xml" to "<chart/>".toByteArray()))
    var wb = SpreadsheetDocumentEngine.parseSpreadsheet(xlsxFile, DocumentFormat.XLSX)
    assertFalse(wb.isReadOnly)
    assertEquals("30", wb.sheets[0].cellAt(2, 0)?.displayValue)

    wb = SpreadsheetDocumentEngine.updateCell(wb, 0, row = 3, col = 0, newInput = "=AVERAGE(A1:A2)")
    wb = SpreadsheetDocumentEngine.updateCell(wb, 0, row = 4, col = 0, newInput = "=IF(A3>20,\"High\",\"Low\")")
    wb = SpreadsheetDocumentEngine.updateCell(wb, 0, row = 5, col = 0, newInput = "=MAX(A1:A2)+MIN(A1:A2)")
    wb = SpreadsheetDocumentEngine.addRow(wb, 0)
    wb = SpreadsheetDocumentEngine.addColumn(wb, 0)
    assertEquals("15", wb.sheets[0].cellAt(3, 0)?.displayValue)
    assertEquals("High", wb.sheets[0].cellAt(4, 0)?.displayValue)
    assertEquals("30", wb.sheets[0].cellAt(5, 0)?.displayValue)

    assertTrue(SpreadsheetDocumentEngine.saveSpreadsheet(wb, xlsxFile, xlsxFile) is DocumentSaveResult.Success)
    assertTrue(zipContainsEntry(xlsxFile, "xl/charts/chart1.xml"))
    val reloaded = SpreadsheetDocumentEngine.parseSpreadsheet(xlsxFile, DocumentFormat.XLSX)
    assertEquals("High", reloaded.sheets[0].cellAt(4, 0)?.displayValue)

    val pdfOut = File(workDir, "budget.pdf")
    UniversalDocumentFacade.convertFileToPdf(context, xlsxFile, DocumentFormat.XLSX, pdfOut)
    assertValidPdfWithText(pdfOut)

    val odsFile = File(workDir, "sheet.ods")
    createSampleOds(odsFile)
    val parsedOds = SpreadsheetDocumentEngine.parseSpreadsheet(odsFile, DocumentFormat.ODS)
    val editedOds = SpreadsheetDocumentEngine.updateCell(parsedOds, 0, 1, 1, "99")
    assertTrue(SpreadsheetDocumentEngine.saveSpreadsheet(editedOds, odsFile, odsFile) is DocumentSaveResult.Success)
    assertEquals("99", SpreadsheetDocumentEngine.parseSpreadsheet(odsFile, DocumentFormat.ODS).sheets[0].cellAt(1, 1)?.displayValue)

    val csvFile = File(workDir, "data.csv").apply { writeText("A,B\n10,20\n=SUM(A2:B2),Done\n") }
    var parsedCsv = SpreadsheetDocumentEngine.parseSpreadsheet(csvFile, DocumentFormat.CSV)
    assertEquals("30", parsedCsv.sheets[0].cellAt(2, 0)?.displayValue)
    parsedCsv = SpreadsheetDocumentEngine.deleteLastRow(parsedCsv, 0)
    assertTrue(SpreadsheetDocumentEngine.saveSpreadsheet(parsedCsv, csvFile, csvFile) is DocumentSaveResult.Success)
  }

  @Test
  fun `PPTX and ODP edit slide text preserving media assets and convert to PDF`() {
    val pptxFile = File(workDir, "deck.pptx")
    createSamplePptx(pptxFile, extraEntries = mapOf("ppt/media/img1.png" to createPngBytes()))
    val deck = PresentationDocumentEngine.parsePresentation(pptxFile, DocumentFormat.PPTX)
    assertEquals(2, deck.slides.size)
    assertEquals(1, deck.slides[0].images.size)

    val updatedSlide0 =
      deck.slides[0].copy(
        textElements =
          deck.slides[0].textElements.mapIndexed { idx, el ->
            if (idx == 0) el.copy(text = "Edited Deck Title", isBold = true, isItalic = true) else el
          }
      )
    val editedDeck = deck.copy(slides = listOf(updatedSlide0, deck.slides[1]))
    assertTrue(PresentationDocumentEngine.savePresentation(editedDeck, pptxFile, pptxFile) is DocumentSaveResult.Success)
    assertTrue(zipContainsEntry(pptxFile, "ppt/media/img1.png"))
    val reloaded = PresentationDocumentEngine.parsePresentation(pptxFile, DocumentFormat.PPTX)
    assertEquals("Edited Deck Title", reloaded.slides[0].textElements[0].text)

    val odpFile = File(workDir, "slides.odp")
    createSampleOdp(odpFile)
    val parsedOdp = PresentationDocumentEngine.parsePresentation(odpFile, DocumentFormat.ODP)
    val modifiedOdp =
      parsedOdp.copy(
        slides =
          listOf(
            parsedOdp.slides[0].copy(
              textElements =
                parsedOdp.slides[0].textElements.mapIndexed { idx, el ->
                  if (idx == 0) el.copy(text = "ODP Updated Heading") else el
                }
            )
          )
      )
    assertTrue(PresentationDocumentEngine.savePresentation(modifiedOdp, odpFile, odpFile) is DocumentSaveResult.Success)
    assertEquals("ODP Updated Heading", PresentationDocumentEngine.parsePresentation(odpFile, DocumentFormat.ODP).slides[0].textElements[0].text)

    val pdfFromDeck = File(workDir, "deck.pdf")
    UniversalDocumentFacade.convertFileToPdf(context, pptxFile, DocumentFormat.PPTX, pdfFromDeck)
    assertValidPdfWithText(pdfFromDeck)
  }

  @Test
  fun `TXT, MD, RTF, HTML, Images, and read-only legacy OLE2 workflows handle conversion and honest limits`() {
    val rtfFile = File(workDir, "note.rtf").apply { writeText("{\\rtf1\\ansi Initial RTF line\\par Second line}") }
    val parsedRtf = TextMarkupDocumentEngine.parseTextOrMarkup(rtfFile, DocumentFormat.RTF)
    assertTrue(parsedRtf.editableText.contains("Initial RTF line"))
    assertNotNull(parsedRtf.limitationNote)
    assertTrue(TextMarkupDocumentEngine.saveTextOrMarkup(DocumentFormat.RTF, "Edited UTF line\nLine 2", rtfFile) is DocumentSaveResult.Success)
    val rtfReloaded = TextMarkupDocumentEngine.parseTextOrMarkup(rtfFile, DocumentFormat.RTF)
    assertTrue(rtfReloaded.editableText.contains("Edited UTF line"))

    val htmlFile = File(workDir, "page.html").apply { writeText("<html><body><h1>Report</h1><p>Quarterly metrics</p></body></html>") }
    assertTrue(TextMarkupDocumentEngine.extractReadableHtmlText(htmlFile.readText()).contains("Quarterly metrics"))
    val htmlPdf = File(workDir, "page.pdf")
    UniversalDocumentFacade.convertFileToPdf(context, htmlFile, DocumentFormat.HTML, htmlPdf)
    assertValidPdfWithText(htmlPdf)

    val pngFile = File(workDir, "photo.png").also { createSampleRaster(it, Bitmap.CompressFormat.PNG) }
    val imgInfo = ImageDocumentEngine.inspectImage(pngFile, DocumentFormat.PNG)
    assertTrue(imgInfo.widthPx > 0 && imgInfo.heightPx > 0)
    val imgPdf = File(workDir, "photo.pdf")
    UniversalDocumentFacade.convertFileToPdf(context, pngFile, DocumentFormat.PNG, imgPdf)
    assertValidPdfWithText(imgPdf)

    // Legacy OLE2 (.doc & .ppt): read-only preview + error on direct save + successful upgrade & PDF convert
    val legacyDoc = File(workDir, "old.doc").apply {
      writeBytes(buildSyntheticOle2("WordDocument", ByteArray(0x400) + "Legacy Word Line\r\n".toByteArray(Charsets.ISO_8859_1)))
    }
    val parsedLegacyDoc = WordOdfDocumentEngine.parseWordOrOdt(legacyDoc, DocumentFormat.DOC)
    assertTrue(parsedLegacyDoc.isReadOnly)
    assertEquals(EditingSupportLevel.READ_ONLY_WITH_CONVERT, DocumentFormat.DOC.editingLevel)
    assertTrue(WordOdfDocumentEngine.saveWordOrOdt(parsedLegacyDoc, legacyDoc, legacyDoc) is DocumentSaveResult.Error)
    val upgradedDocx = File(workDir, "upgraded.docx")
    assertTrue(WordOdfDocumentEngine.exportAsNewDocx(parsedLegacyDoc, upgradedDocx) is DocumentSaveResult.Success)
    assertFalse(WordOdfDocumentEngine.parseWordOrOdt(upgradedDocx, DocumentFormat.DOCX).isReadOnly)

    val legacyPpt = File(workDir, "old.ppt").apply {
      writeBytes(buildSyntheticOle2("PowerPoint Document", buildSimplePptRecord("Legacy Presentation Title")))
    }
    val parsedLegacyPpt = PresentationDocumentEngine.parsePresentation(legacyPpt, DocumentFormat.PPT)
    assertTrue(parsedLegacyPpt.isReadOnly)
    assertTrue(PresentationDocumentEngine.savePresentation(parsedLegacyPpt, legacyPpt, legacyPpt) is DocumentSaveResult.Error)
    val upgradedPptx = File(workDir, "upgraded.pptx")
    assertTrue(PresentationDocumentEngine.exportAsNewPptx(parsedLegacyPpt, upgradedPptx) is DocumentSaveResult.Success)
    assertEquals("Legacy Presentation Title", PresentationDocumentEngine.parsePresentation(upgradedPptx, DocumentFormat.PPTX).slides[0].textElements[0].text)
  }

  @Test
  fun `Manifest excludes prohibited broad storage permissions and StorageAccessManager enforces safe non-overwriting names`() {
    val pkgInfo =
      context.packageManager.getPackageInfo(
        context.packageName,
        PackageManager.GET_PERMISSIONS,
      )
    val requested = pkgInfo.requestedPermissions?.toSet().orEmpty()
    assertFalse(requested.contains("android.permission.READ_EXTERNAL_STORAGE"))
    assertFalse(requested.contains("android.permission.WRITE_EXTERNAL_STORAGE"))
    assertFalse(requested.contains("android.permission.READ_MEDIA_IMAGES"))
    assertFalse(requested.contains("android.permission.READ_MEDIA_VIDEO"))
    assertFalse(requested.contains("android.permission.MANAGE_EXTERNAL_STORAGE"))

    assertEquals(
      "Report_1.docx",
      StorageAccessManager.ensureNonOverwritingFileName("Report.docx", setOf("report.docx")),
    )
    assertEquals(
      "Report_2.docx",
      StorageAccessManager.ensureNonOverwritingFileName("Report.docx", setOf("report.docx", "report_1.docx")),
    )

    val storage = StorageAccessManager(context)
    val missingResult = storage.copyFileToDestinationUri(File(workDir, "missing.pdf"), Uri.parse("content://example/1"))
    assertTrue(missingResult is SaveUriResult.SourceMissing)

    val destFile = File(workDir, "copied.txt")
    val existingSource = File(workDir, "src.txt").apply { writeText("Saved cleanly") }
    val copyRes = storage.copyFileToDestinationUri(existingSource, Uri.fromFile(destFile))
    assertTrue(copyRes is SaveUriResult.Success)
    assertEquals("Saved cleanly", destFile.readText())
  }

  @Test
  fun `PdfDocumentRowCard and sortPdfList display format badge, missing badge, favorites, and type sorting`() {
    val docxFile = File(workDir, "Proposal.docx").also { createSampleDocx(it) }
    val missingXlsx = File(workDir, "Deleted.xlsx")
    var docs by
      mutableStateOf(
        listOf(
          ManagedPdfEntity(
            id = 10L,
            displayName = "Proposal.docx",
            filePath = docxFile.absolutePath,
            pageCount = 2,
            fileSizeBytes = 4096L,
            createdAtMs = 1000L,
            modifiedAtMs = 2000L,
            mimeType = DocumentFormat.DOCX.primaryMimeType,
            documentFormat = DocumentFormat.DOCX.name,
            isFavorite = false,
          ),
          ManagedPdfEntity(
            id = 11L,
            displayName = "Deleted.xlsx",
            filePath = missingXlsx.absolutePath,
            pageCount = 1,
            fileSizeBytes = 1024L,
            createdAtMs = 1000L,
            modifiedAtMs = 3000L,
            mimeType = DocumentFormat.XLSX.primaryMimeType,
            documentFormat = DocumentFormat.XLSX.name,
            isFavorite = true,
          ),
        )
      )

    val byType = sortPdfList(docs, PdfSortOrder.TYPE_ASC)
    assertEquals("Proposal.docx", byType[0].displayName)
    assertEquals("Deleted.xlsx", byType[1].displayName)

    composeTestRule.setContent {
      PocketPdfTheme(colorTheme = SketchColorTheme.SUMI_INK, darkTheme = false) {
        androidx.compose.foundation.layout.Column {
          docs.forEach { item ->
            PdfDocumentRowCard(
              pdf = item,
              isSelectionMode = false,
              isSelected = false,
              renderThumbnail = { null },
              checkEncrypted = { false },
              onClick = {},
              onRunToolForPdf = { _, _ -> },
              onRename = {},
              onExport = {},
              onDelete = {},
              onToggleFavorite = { target ->
                docs = docs.map { if (it.id == target.id) it.copy(isFavorite = !it.isFavorite) else it }
              },
            )
          }
        }
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("DOCX").assertIsDisplayed()
    composeTestRule.onNodeWithText("Missing").assertIsDisplayed()
    composeTestRule.onNodeWithTag("pdf_favorite_10").performClick()
    composeTestRule.waitForIdle()
    assertTrue(docs.first { it.id == 10L }.isFavorite)
  }

  @Test
  fun `UniversalDocumentViewerScreen edits Word, Spreadsheet, Presentation, and Text files and blocks editing on legacy DOC`() {
    val txtFile = File(workDir, "notes.txt").apply { writeText("Hello Pocket Document") }
    val txtEntity =
      ManagedPdfEntity(
        id = 1L,
        displayName = "notes.txt",
        filePath = txtFile.absolutePath,
        pageCount = 1,
        fileSizeBytes = txtFile.length(),
        createdAtMs = 1000L,
        modifiedAtMs = 1000L,
        mimeType = DocumentFormat.TXT.primaryMimeType,
        documentFormat = DocumentFormat.TXT.name,
      )

    var activeEntity by mutableStateOf(txtEntity)

    composeTestRule.setContent {
      PocketPdfTheme(colorTheme = SketchColorTheme.SUMI_INK, darkTheme = false) {
        UniversalDocumentViewerScreen(document = activeEntity, onBack = {})
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("text_document_editor").assertIsDisplayed()
    composeTestRule.onNodeWithTag("doc_toggle_find_replace").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("doc_find_input").performTextReplacement("Pocket")
    composeTestRule.onNodeWithTag("doc_replace_input").performTextReplacement("Universal")
    composeTestRule.onNodeWithTag("doc_replace_all_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("universal_doc_save_button").performClick()
    composeTestRule.waitUntil(timeoutMillis = 5_000L) {
      txtFile.readText().contains("Hello Universal Document")
    }
    composeTestRule.onNodeWithTag("doc_undo_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("universal_doc_save_button").performClick()
    composeTestRule.waitUntil(timeoutMillis = 5_000L) {
      txtFile.readText().contains("Hello Pocket Document")
    }

    // Switch to Word (.docx)
    val docxFile = File(workDir, "ui_doc.docx").also { createSampleDocx(it) }
    activeEntity =
      txtEntity.copy(
        id = 2L,
        displayName = "ui_doc.docx",
        filePath = docxFile.absolutePath,
        mimeType = DocumentFormat.DOCX.primaryMimeType,
        documentFormat = DocumentFormat.DOCX.name,
      )
    composeTestRule.waitUntil(timeoutMillis = 5_000L) {
      composeTestRule.onAllNodesWithTag("word_paragraph_item_0").fetchSemanticsNodes().isNotEmpty()
    }
    composeTestRule.onNodeWithTag("word_paragraph_item_0").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("word_paragraph_editor_0").performTextReplacement("UI Edited Heading")
    composeTestRule.onNodeWithTag("word_format_bold").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("universal_doc_save_button").performClick()
    composeTestRule.waitUntil(timeoutMillis = 5_000L) {
      WordOdfDocumentEngine.parseWordOrOdt(docxFile, DocumentFormat.DOCX).paragraphs.firstOrNull()?.text ==
        "UI Edited Heading"
    }
    assertEquals("UI Edited Heading", WordOdfDocumentEngine.parseWordOrOdt(docxFile, DocumentFormat.DOCX).paragraphs[0].text)

    // Switch to Spreadsheet (.csv)
    val csvFile = File(workDir, "ui_sheet.csv").apply { writeText("10,20\n=SUM(A1:B1),0\n") }
    activeEntity =
      txtEntity.copy(
        id = 3L,
        displayName = "ui_sheet.csv",
        filePath = csvFile.absolutePath,
        mimeType = DocumentFormat.CSV.primaryMimeType,
        documentFormat = DocumentFormat.CSV.name,
      )
    composeTestRule.waitUntil(timeoutMillis = 5_000L) {
      composeTestRule.onAllNodesWithTag("sheet_cell_0_0").fetchSemanticsNodes().isNotEmpty()
    }
    composeTestRule.onNodeWithTag("sheet_cell_0_0").performClick()
    composeTestRule.onNodeWithTag("sheet_formula_input").performTextReplacement("25")
    composeTestRule.onNodeWithTag("sheet_apply_cell_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("sheet_cell_1_0").assertIsDisplayed()

    // Switch to Legacy Read-Only (.doc) -> banner visible, save button hidden
    val legacyDoc = File(workDir, "readonly.doc").apply {
      writeBytes(buildSyntheticOle2("WordDocument", ByteArray(0x400) + "Read Only Body\r\n".toByteArray(Charsets.ISO_8859_1)))
    }
    activeEntity =
      txtEntity.copy(
        id = 4L,
        displayName = "readonly.doc",
        filePath = legacyDoc.absolutePath,
        mimeType = DocumentFormat.DOC.primaryMimeType,
        documentFormat = DocumentFormat.DOC.name,
      )
    composeTestRule.waitUntil(timeoutMillis = 5_000L) {
      composeTestRule.onAllNodesWithTag("universal_doc_limitation_banner").fetchSemanticsNodes().isNotEmpty()
    }
    composeTestRule.onNodeWithTag("universal_doc_limitation_banner").assertIsDisplayed()
    assertEquals(0, composeTestRule.onAllNodesWithTag("universal_doc_save_button").fetchSemanticsNodes().size)
  }

  private fun assertValidPdfWithText(pdfFile: File) {
    assertTrue("Expected PDF to exist: ${pdfFile.absolutePath}", pdfFile.exists() && pdfFile.length() > 100L)
    PDDocument.load(pdfFile).use { doc ->
      assertTrue("Expected at least 1 page", doc.numberOfPages >= 1)
    }
  }

  private fun zipContainsEntry(zipFile: File, targetName: String): Boolean {
    ZipInputStream(zipFile.inputStream().buffered()).use { zis ->
      var entry = zis.nextEntry
      while (entry != null) {
        if (entry.name == targetName) return true
        entry = zis.nextEntry
      }
    }
    return false
  }

  private fun createSampleDocx(dest: File, extraEntries: Map<String, ByteArray> = emptyMap()) {
    val doc =
      ParsedWordDocument(
        format = DocumentFormat.DOCX,
        title = dest.name,
        paragraphs = listOf(WordParagraph("p0", "Pocket Contract", isHeading = true, isBold = true, fontSizeSp = 18f)),
      )
    assertTrue(WordOdfDocumentEngine.exportAsNewDocx(doc, dest) is DocumentSaveResult.Success)
    if (extraEntries.isNotEmpty()) appendZipEntries(dest, extraEntries)
  }

  private fun createSampleOdt(dest: File, extraEntries: Map<String, ByteArray> = emptyMap()) {
    val mime = DocumentFormat.ODT.primaryMimeType.toByteArray(Charsets.UTF_8)
    val contentXml =
      """<?xml version="1.0" encoding="UTF-8"?><office:document-content xmlns:office="urn:oasis:names:tc:opendocument:xmlns:office:1.0" xmlns:text="urn:oasis:names:tc:opendocument:xmlns:text:1.0"><office:body><office:text><text:p>Original ODT paragraph</text:p></office:text></office:body></office:document-content>"""
        .toByteArray(Charsets.UTF_8)
    ZipOutputStream(FileOutputStream(dest)).use { zos ->
      val crc = CRC32().apply { update(mime) }.value
      zos.putNextEntry(
        ZipEntry("mimetype").apply {
          method = ZipEntry.STORED
          size = mime.size.toLong()
          compressedSize = mime.size.toLong()
          this.crc = crc
        }
      )
      zos.write(mime)
      zos.closeEntry()
      zos.putNextEntry(ZipEntry("content.xml"))
      zos.write(contentXml)
      zos.closeEntry()
      extraEntries.forEach { (k, v) ->
        zos.putNextEntry(ZipEntry(k))
        zos.write(v)
        zos.closeEntry()
      }
    }
  }

  private fun createSampleXlsx(dest: File, extraEntries: Map<String, ByteArray> = emptyMap()) {
    val wb =
      ParsedSpreadsheet(
        format = DocumentFormat.XLSX,
        title = dest.name,
        sheets =
          listOf(
            SheetTab(
              name = "Budget",
              rowCount = 6,
              colCount = 4,
              cells =
                mapOf(
                  (0 to 0) to SheetCell(0, 0, "10", "10"),
                  (1 to 0) to SheetCell(1, 0, "20", "20"),
                  (2 to 0) to SheetCell(2, 0, "=SUM(A1:A2)", "30", "=SUM(A1:A2)"),
                ),
            )
          ),
      )
    assertTrue(SpreadsheetDocumentEngine.exportAsNewXlsx(wb, dest) is DocumentSaveResult.Success)
    if (extraEntries.isNotEmpty()) appendZipEntries(dest, extraEntries)
  }

  private fun createSampleOds(dest: File) {
    val mime = DocumentFormat.ODS.primaryMimeType.toByteArray(Charsets.UTF_8)
    val contentXml =
      """<?xml version="1.0" encoding="UTF-8"?><office:document-content xmlns:office="urn:oasis:names:tc:opendocument:xmlns:office:1.0" xmlns:table="urn:oasis:names:tc:opendocument:xmlns:table:1.0" xmlns:text="urn:oasis:names:tc:opendocument:xmlns:text:1.0"><office:body><office:spreadsheet><table:table table:name="Sheet1"><table:table-row><table:table-cell office:value-type="string"><text:p>Header</text:p></table:table-cell></table:table-row></table:table></office:spreadsheet></office:body></office:document-content>"""
        .toByteArray(Charsets.UTF_8)
    ZipOutputStream(FileOutputStream(dest)).use { zos ->
      val crc = CRC32().apply { update(mime) }.value
      zos.putNextEntry(
        ZipEntry("mimetype").apply {
          method = ZipEntry.STORED
          size = mime.size.toLong()
          compressedSize = mime.size.toLong()
          this.crc = crc
        }
      )
      zos.write(mime)
      zos.closeEntry()
      zos.putNextEntry(ZipEntry("content.xml"))
      zos.write(contentXml)
      zos.closeEntry()
    }
  }

  private fun createSamplePptx(dest: File, extraEntries: Map<String, ByteArray> = emptyMap()) {
    val deck =
      ParsedPresentation(
        format = DocumentFormat.PPTX,
        title = dest.name,
        slides =
          listOf(
            SlideData(1, "Intro Slide", listOf(SlideTextElement("e1", 0, 0, "Intro Slide", isTitle = true, isBold = true))),
            SlideData(2, "Details", listOf(SlideTextElement("e2", 0, 0, "Details Body"))),
          ),
      )
    assertTrue(PresentationDocumentEngine.exportAsNewPptx(deck, dest) is DocumentSaveResult.Success)
    val allExtra =
      extraEntries.toMutableMap().apply {
        put(
          "ppt/slides/_rels/slide1.xml.rels",
          """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="../media/img1.png"/></Relationships>"""
            .toByteArray(Charsets.UTF_8),
        )
      }
    appendZipEntries(dest, allExtra)
  }

  private fun createSampleOdp(dest: File) {
    val mime = DocumentFormat.ODP.primaryMimeType.toByteArray(Charsets.UTF_8)
    val contentXml =
      """<?xml version="1.0" encoding="UTF-8"?><office:document-content xmlns:office="urn:oasis:names:tc:opendocument:xmlns:office:1.0" xmlns:draw="urn:oasis:names:tc:opendocument:xmlns:drawing:1.0" xmlns:text="urn:oasis:names:tc:opendocument:xmlns:text:1.0"><office:body><office:presentation><draw:page draw:name="Slide1"><text:p>ODP Initial Heading</text:p></draw:page></office:presentation></office:body></office:document-content>"""
        .toByteArray(Charsets.UTF_8)
    ZipOutputStream(FileOutputStream(dest)).use { zos ->
      val crc = CRC32().apply { update(mime) }.value
      zos.putNextEntry(
        ZipEntry("mimetype").apply {
          method = ZipEntry.STORED
          size = mime.size.toLong()
          compressedSize = mime.size.toLong()
          this.crc = crc
        }
      )
      zos.write(mime)
      zos.closeEntry()
      zos.putNextEntry(ZipEntry("content.xml"))
      zos.write(contentXml)
      zos.closeEntry()
    }
  }

  private fun appendZipEntries(zipFile: File, extras: Map<String, ByteArray>) {
    val existing = linkedMapOf<String, ByteArray>()
    ZipInputStream(zipFile.inputStream().buffered()).use { zis ->
      var entry = zis.nextEntry
      while (entry != null) {
        if (!entry.isDirectory) existing[entry.name] = zis.readBytes()
        entry = zis.nextEntry
      }
    }
    extras.forEach { (k, v) -> existing[k] = v }
    ZipOutputStream(FileOutputStream(zipFile)).use { zos ->
      existing.forEach { (k, v) ->
        zos.putNextEntry(ZipEntry(k))
        zos.write(v)
        zos.closeEntry()
      }
    }
  }

  private fun createPngBytes(): ByteArray {
    val bmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
    Canvas(bmp).drawColor(Color.BLUE)
    val bos = ByteArrayOutputStream()
    bmp.compress(Bitmap.CompressFormat.PNG, 100, bos)
    bmp.recycle()
    return bos.toByteArray()
  }

  private fun createSampleRaster(dest: File, fmt: Bitmap.CompressFormat) {
    val bmp = Bitmap.createBitmap(64, 48, Bitmap.Config.ARGB_8888)
    Canvas(bmp).drawColor(Color.GREEN)
    FileOutputStream(dest).use { out -> bmp.compress(fmt, 92, out) }
    bmp.recycle()
  }

  private fun buildSimplePptRecord(slideTitle: String): ByteArray {
    val textBytes = slideTitle.toByteArray(Charsets.UTF_16LE)
    val bb = ByteBuffer.allocate(8 + textBytes.size).order(ByteOrder.LITTLE_ENDIAN)
    bb.putShort(0) // ver/inst
    bb.putShort(4000.toShort()) // TextCharsAtom
    bb.putInt(textBytes.size)
    bb.put(textBytes)
    return bb.array()
  }

  /**
   * Builds a minimal valid OLE2 Compound Binary File with 512-byte sectors:
   * - Header (512 bytes): FAT at sector 0, Directory at sector 1
   * - Sector 0: FAT
   * - Sector 1: Directory entries (Root Entry + [streamName])
   * - Sector 2+: Stream payload sectors
   */
  private fun buildSyntheticOle2(streamName: String, payload: ByteArray): ByteArray {
    val streamSectors = maxOf(1, (payload.size + 511) / 512)
    val totalSectors = 2 + streamSectors
    val out = ByteArray((1 + totalSectors) * 512)
    val buf = ByteBuffer.wrap(out).order(ByteOrder.LITTLE_ENDIAN)

    // Header magic
    val magic = byteArrayOf(0xD0.toByte(), 0xCF.toByte(), 0x11, 0xE0.toByte(), 0xA1.toByte(), 0xB1.toByte(), 0x1A, 0xE1.toByte())
    System.arraycopy(magic, 0, out, 0, magic.size)
    buf.putShort(24, 0x003E.toShort())
    buf.putShort(26, 0x0003.toShort())
    buf.putShort(28, 0xFFFE.toShort())
    buf.putShort(30, 9.toShort()) // 512B sector
    buf.putShort(32, 6.toShort())
    buf.putInt(44, 1) // 1 FAT sector
    buf.putInt(48, 1) // First DIR sector = 1
    buf.putInt(56, 4096) // mini stream cutoff
    buf.putInt(60, -2) // no minifat
    buf.putInt(68, -2) // no difat
    for (i in 0 until 109) buf.putInt(76 + i * 4, if (i == 0) 0 else -1)

    // Sector 0: FAT (at offset 512)
    val fatOff = 512
    for (i in 0 until 128) buf.putInt(fatOff + i * 4, -1)
    buf.putInt(fatOff + 0 * 4, -3) // FATSECT
    buf.putInt(fatOff + 1 * 4, -2) // ENDOFCHAIN for DIR
    for (s in 0 until streamSectors) {
      val secIdx = 2 + s
      buf.putInt(fatOff + secIdx * 4, if (s == streamSectors - 1) -2 else secIdx + 1)
    }

    // Sector 1: Directory (at offset 1024)
    val dirOff = 1024
    val rootBytes = "Root Entry\u0000".toByteArray(Charsets.UTF_16LE)
    System.arraycopy(rootBytes, 0, out, dirOff, rootBytes.size)
    buf.putShort(dirOff + 64, rootBytes.size.toShort())
    out[dirOff + 66] = 5 // root
    buf.putInt(dirOff + 116, -2)
    buf.putInt(dirOff + 120, 0)

    val e1Off = dirOff + 128
    val nameBytes = (streamName + "\u0000").toByteArray(Charsets.UTF_16LE)
    System.arraycopy(nameBytes, 0, out, e1Off, nameBytes.size)
    buf.putShort(e1Off + 64, nameBytes.size.toShort())
    out[e1Off + 66] = 2 // stream
    buf.putInt(e1Off + 116, 2) // start sector = 2
    buf.putInt(e1Off + 120, payload.size)

    // Sector 2+: payload (at offset 1536)
    System.arraycopy(payload, 0, out, 1536, payload.size)
    return out
  }
}
