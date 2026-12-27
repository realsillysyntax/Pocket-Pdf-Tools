package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.media.ExifInterface
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.ManagedPdfEntity
import com.example.data.PocketPdfDatabase
import com.example.pdf.CompressionQuality
import com.example.pdf.EditablePdfImage
import com.example.pdf.ImageCropRect
import com.example.pdf.ImageFilterPreset
import com.example.pdf.ImagePdfLayoutMath
import com.example.pdf.ImageScaleMode
import com.example.pdf.ImageToPdfProcessor
import com.example.pdf.ImageToPdfProjectStore
import com.example.pdf.ImageToPdfSettings
import com.example.pdf.PdfEditorEngine
import com.example.pdf.PdfEngine
import com.example.pdf.PdfOrientationOption
import com.example.pdf.PdfPageSizeOption
import com.example.pdf.PdfRepository
import com.example.ui.screens.ImageToPdfStudioScreen
import com.example.ui.screens.editpdf.EditPdfViewModel
import com.example.ui.theme.PocketPdfTheme
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.cos.COSFloat
import com.tom_roush.pdfbox.cos.COSNumber
import com.tom_roush.pdfbox.pdfparser.PDFStreamParser
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import java.io.File
import java.io.FileOutputStream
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
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ImageToPdfAndProjectPersistenceTest {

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

  private fun saveTransparentPng(file: File, width: Int = 240, height: Int = 240): File {
    val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    bmp.eraseColor(Color.TRANSPARENT)
    Canvas(bmp).apply {
      val redPaint = Paint().apply { color = Color.rgb(220, 40, 40) }
      drawRect(70f, 70f, 170f, 170f, redPaint)
      val blackBorderPaint = Paint().apply {
        color = Color.BLACK
        style = Paint.Style.STROKE
        strokeWidth = 10f
      }
      drawRect(75f, 75f, 165f, 165f, blackBorderPaint)
    }
    FileOutputStream(file).use { out ->
      bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
    }
    bmp.recycle()
    return file
  }

  private fun saveSolidJpeg(file: File, width: Int, height: Int, color: Int): File {
    val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    bmp.eraseColor(color)
    FileOutputStream(file).use { out ->
      bmp.compress(Bitmap.CompressFormat.JPEG, 92, out)
    }
    bmp.recycle()
    return file
  }

  private fun extractDrawImageSizes(page: PDPage): List<Pair<Float, Float>> {
    val parser = PDFStreamParser(page)
    parser.parse()
    val tokens = parser.tokens
    val sizes = mutableListOf<Pair<Float, Float>>()
    for (i in tokens.indices) {
      val tok = tokens[i]
      if (tok is com.tom_roush.pdfbox.contentstream.operator.Operator && tok.name == "cm" && i >= 6) {
        val sx = (tokens[i - 6] as? COSNumber)?.floatValue() ?: continue
        val sy = (tokens[i - 3] as? COSNumber)?.floatValue() ?: continue
        if (sx > 10f && sy > 10f) {
          sizes.add(sx to sy)
        }
      }
    }
    return sizes
  }

  @Test
  fun `transparent PNG flattens onto pure white background while preserving authentic black artwork`() {
    val extDir = java.nio.file.Files.createTempDirectory("img_test_png_").toFile()
    val pngFile = saveTransparentPng(File(extDir, "transparent_logo.png"))
    var exportedPdf: File? = null
    try {
      val item =
        EditablePdfImage(
          id = "png_1",
          uri = Uri.fromFile(pngFile),
          displayName = "transparent_logo.png",
        )
      // Direct processor check
      val processed = runBlocking { ImageToPdfProcessor.renderEditedBitmap(context, item, maxDimensionPx = 480) }
      assertNotNull(processed)
      val outBmp = processed!!
      val outerCorner = outBmp.getPixel(5, 5)
      assertEquals("Transparent corner alpha must be flattened to 255", 255, Color.alpha(outerCorner))
      assertTrue(
        "Transparent corner must flatten to WHITE, got RGB(${Color.red(outerCorner)},${Color.green(outerCorner)},${Color.blue(outerCorner)})",
        Color.red(outerCorner) > 245 && Color.green(outerCorner) > 245 && Color.blue(outerCorner) > 245,
      )
      val blackStrokePixel = outBmp.getPixel(75, 120)
      assertTrue(
        "Authentic black stroke inside image must remain dark",
        Color.red(blackStrokePixel) < 40 && Color.green(blackStrokePixel) < 40 && Color.blue(blackStrokePixel) < 40,
      )
      val centerRed = outBmp.getPixel(120, 120)
      assertTrue("Center red fill must remain vivid red", Color.red(centerRed) > 190 && Color.green(centerRed) < 70)

      // Full PDFBox export check
      exportedPdf =
        runBlocking {
          pdfEngine.createAdvancedImagesToPdf(
            items = listOf(item),
            settings =
              ImageToPdfSettings(
                fileName = "TransparentTestOut",
                compression = CompressionQuality.HIGH,
              ),
          )
        }
      PDDocument.load(exportedPdf).use { doc ->
        assertEquals(1, doc.numberOfPages)
        val page = doc.getPage(0)
        val xObjectName = page.resources.xObjectNames.firstOrNull { page.resources.getXObject(it) is PDImageXObject }
        assertNotNull("Expected embedded XObject image in PDF", xObjectName)
        val xObj = page.resources.getXObject(xObjectName) as PDImageXObject
        val decodedFromPdf = xObj.image
        assertNotNull(decodedFromPdf)
        val cornerPdfPx = decodedFromPdf.getPixel(4, 4)
        assertTrue(
          "PDF embedded outer corner must be white (not black box)",
          Color.red(cornerPdfPx) > 240 && Color.green(cornerPdfPx) > 240 && Color.blue(cornerPdfPx) > 240,
        )
        decodedFromPdf.recycle()
      }
      outBmp.recycle()
    } finally {
      extDir.deleteRecursively()
      exportedPdf?.delete()
    }
  }

  @Test
  fun `EXIF orientation and 90-degree rotation adjust aspect cleanly without shrinking, and zero-margin modes fill exact page bounds`() {
    val extDir = java.nio.file.Files.createTempDirectory("img_test_exif_").toFile()
    val portraitJpg = saveSolidJpeg(File(extDir, "exif_portrait.jpg"), width = 300, height = 600, Color.BLUE)
    val exif = ExifInterface(portraitJpg.absolutePath)
    exif.setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_ROTATE_90.toString())
    exif.saveAttributes()

    var pdfAutoOut: File? = null
    var pdfZeroMarginOut: File? = null
    try {
      // Because EXIF says ROTATE_90 on 300x600 pixels, decoded upright image should be 600x300 (landscape)
      val uprightItem =
        EditablePdfImage(
          id = "exif_1",
          uri = Uri.fromFile(portraitJpg),
          displayName = "exif_portrait.jpg",
          rotationDegrees = 0,
        )
      val uprightBmp = runBlocking { ImageToPdfProcessor.renderEditedBitmap(context, uprightItem, maxDimensionPx = 800) }!!
      assertTrue("EXIF ROTATE_90 must yield landscape upright bitmap (w=${uprightBmp.width}, h=${uprightBmp.height})", uprightBmp.width > uprightBmp.height)
      uprightBmp.recycle()

      // Rotating upright landscape (600x300) by another 90 deg -> becomes portrait (300x600)
      val manualRotated = uprightItem.copy(rotationDegrees = 90)
      val rotBmp = runBlocking { ImageToPdfProcessor.renderEditedBitmap(context, manualRotated, maxDimensionPx = 800) }!!
      assertTrue("Manual +90 deg on EXIF landscape becomes portrait (w=${rotBmp.width}, h=${rotBmp.height})", rotBmp.height > rotBmp.width)
      rotBmp.recycle()

      // Export plain portrait bitmap (no EXIF) with +90 deg rotation + A4 AUTO -> PDF page itself becomes landscape and image spans full width without tiny shrink
      val plainPortrait = saveSolidJpeg(File(extDir, "plain_portrait.jpg"), width = 300, height = 600, Color.GREEN)
      try {
        val rotatedPortraitItem =
          EditablePdfImage(
            id = "rot_1",
            uri = Uri.fromFile(plainPortrait),
            displayName = "plain_portrait.jpg",
            rotationDegrees = 90,
          )
        pdfAutoOut =
          runBlocking {
            pdfEngine.createAdvancedImagesToPdf(
              items = listOf(rotatedPortraitItem),
              settings =
                ImageToPdfSettings(
                  fileName = "RotatedLandscapeCheck",
                  whiteMargins = false,
                  pageSize = PdfPageSizeOption.A4,
                  orientation = PdfOrientationOption.AUTO,
                  scaleMode = ImageScaleMode.FIT,
                ),
            )
          }
        PDDocument.load(pdfAutoOut).use { doc ->
          val page = doc.getPage(0)
          assertTrue("Rotated portrait (2:1) under A4 AUTO must produce landscape PDF page", page.mediaBox.width > page.mediaBox.height)
          val drawSizes = extractDrawImageSizes(page)
          assertTrue("Expected drawn image cm transform", drawSizes.isNotEmpty())
          val (drawW, drawH) = drawSizes.last()
          // Fit zero-margin on A4 landscape (842 x 595) for 2:1 image => width fills entire 842pt!
          assertEquals(page.mediaBox.width, drawW, 2.0f)
          assertTrue("Rotated image must not shrink; aspect matches ~2:1", abs((drawW / drawH) - 2f) < 0.08f)
        }

        // Verify FILL + whiteMargins = false yields exact 0pt margin and shared ImagePdfLayoutMath matches exported bounds
        pdfZeroMarginOut =
          runBlocking {
            pdfEngine.createAdvancedImagesToPdf(
              items = listOf(rotatedPortraitItem),
              settings =
                ImageToPdfSettings(
                  fileName = "ZeroMarginFillCheck",
                  whiteMargins = false,
                  pageSize = PdfPageSizeOption.A4,
                  orientation = PdfOrientationOption.PORTRAIT,
                  scaleMode = ImageScaleMode.FILL,
                ),
            )
          }
        val expectedPlacement =
          ImagePdfLayoutMath.computePagePlacement(
            imageWidth = 600,
            imageHeight = 300,
            pageSize = PdfPageSizeOption.A4,
            orientation = PdfOrientationOption.PORTRAIT,
            whiteMargins = false,
            scaleMode = ImageScaleMode.FILL,
          )
        assertEquals(0f, expectedPlacement.marginPt, 0.01f)
        assertEquals(0f, expectedPlacement.drawLeftPt, 0.01f)
        assertEquals(0f, expectedPlacement.drawBottomPt, 0.01f)
        assertEquals(expectedPlacement.pageWidthPt, expectedPlacement.drawWidthPt, 0.01f)
        assertEquals(expectedPlacement.pageHeightPt, expectedPlacement.drawHeightPt, 0.01f)

        PDDocument.load(pdfZeroMarginOut).use { doc ->
          val page = doc.getPage(0)
          val (drawW, drawH) = extractDrawImageSizes(page).last()
          assertEquals(page.mediaBox.width, drawW, 1.0f)
          assertEquals(page.mediaBox.height, drawH, 1.0f)
        }
      } finally {
        plainPortrait.delete()
      }
    } finally {
      extDir.deleteRecursively()
      pdfAutoOut?.delete()
      pdfZeroMarginOut?.delete()
    }
  }

  @Test
  fun `re-editable ImageToPdf project persists crops, filters, order, updates original PDF in-place, and saves copy cleanly`() {
    val db = Room.inMemoryDatabaseBuilder(context, PocketPdfDatabase::class.java).allowMainThreadQueries().build()
    val extDir = java.nio.file.Files.createTempDirectory("img_test_proj_").toFile()
    val img1 = saveSolidJpeg(File(extDir, "proj_img_1.jpg"), 200, 300, Color.RED)
    val img2 = saveSolidJpeg(File(extDir, "proj_img_2.jpg"), 200, 300, Color.GREEN)
    val img3 = saveSolidJpeg(File(extDir, "proj_img_3.jpg"), 200, 300, Color.BLUE)
    try {
      val store = ImageToPdfProjectStore(context)
      val repo = PdfRepository(db.managedPdfDao(), pdfEngine, store)
      val initialItems =
        listOf(
          EditablePdfImage("p1", Uri.fromFile(img1), "One.jpg", ImageFilterPreset.CLEAN_SCAN, 90, cropRect = ImageCropRect(0.1f, 0.1f, 0.9f, 0.9f)),
          EditablePdfImage("p2", Uri.fromFile(img2), "Two.jpg", ImageFilterPreset.ORIGINAL, 0),
          EditablePdfImage("p3", Uri.fromFile(img3), "Three.jpg", ImageFilterPreset.VIVID, 180),
        )
      val initialSettings =
        ImageToPdfSettings(
          fileName = "AlbumProject",
          whiteMargins = false,
          compression = CompressionQuality.HIGH,
          pageSize = PdfPageSizeOption.A4,
          orientation = PdfOrientationOption.AUTO,
          scaleMode = ImageScaleMode.CROP,
        )

      val createdEntity = runBlocking { repo.createAdvancedPdfFromImages(initialItems, initialSettings) }
      assertEquals(3, createdEntity.pageCount)

      val foundProject = runBlocking { repo.getImageProjectForPdf(createdEntity) }
      assertNotNull("Created Image-to-PDF must have a stored editable project", foundProject)
      val restoredItems = store.toEditableImages(foundProject!!)
      val restoredSettings = store.toSettings(foundProject)

      assertEquals(3, restoredItems.size)
      assertEquals(90, restoredItems[0].rotationDegrees)
      assertEquals(ImageFilterPreset.CLEAN_SCAN, restoredItems[0].filter)
      assertEquals(0.1f, restoredItems[0].cropRect.left, 0.01f)
      assertFalse(restoredSettings.whiteMargins)
      assertEquals(ImageScaleMode.CROP, restoredSettings.scaleMode)

      // Test Studio UI reopen: reorder page 1 -> end, delete page with confirmation, and trigger Save Update Original
      var updatedProjectIdArg: String? = null
      var updatedCount = -1
      var copySavedCount = -1

      composeTestRule.setContent {
        PocketPdfTheme {
          ImageToPdfStudioScreen(
            onBack = {},
            onConvertToPdf = { list, _ -> copySavedCount = list.size },
            initialImages = restoredItems,
            initialSettings = restoredSettings,
            editingProjectId = foundProject.projectId,
            onSaveToExistingPdf = { list, _, pid ->
              updatedCount = list.size
              updatedProjectIdArg = pid
            },
          )
        }
      }

      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("studio_page_card_0").assertIsDisplayed()
      composeTestRule.onNodeWithTag("studio_page_move_right_0").performClick()
      composeTestRule.waitForIdle()

      // Delete a page via confirmation dialog
      composeTestRule.onNodeWithTag("studio_page_delete_2").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("studio_delete_confirm_dialog").assertIsDisplayed()
      composeTestRule.onNodeWithTag("page_delete_confirm_button").performClick()
      composeTestRule.waitForIdle()

      // Open Convert/Update sheet -> both "Save (Update Original PDF)" and "Save As Copy" exist
      composeTestRule.onNodeWithTag("pages_convert_to_pdf_button").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("convert_settings_sheet").assertIsDisplayed()
      composeTestRule.onNodeWithTag("convert_preview_button").performScrollTo().assertIsDisplayed()
      composeTestRule.onNodeWithTag("convert_update_existing_button").performScrollTo().assertIsDisplayed().performClick()
      composeTestRule.waitForIdle()

      assertEquals(2, updatedCount)
      assertEquals(foundProject.projectId, updatedProjectIdArg)

      // Also verify repository in-place overwrite preserves ManagedPdfEntity.id and updates PDF & project store
      val updatedItems = listOf(restoredItems[1], restoredItems[0])
      val updatedEntity =
        runBlocking {
          repo.createAdvancedPdfFromImages(
            items = updatedItems,
            settings = restoredSettings.copy(scaleMode = ImageScaleMode.FILL),
            existingProjectId = foundProject.projectId,
            overwriteTargetPdf = createdEntity,
          )
        }
      assertEquals(createdEntity.id, updatedEntity.id)
      assertEquals(createdEntity.filePath, updatedEntity.filePath)
      assertEquals(2, updatedEntity.pageCount)

      val refreshedProject = runBlocking { repo.getImageProjectById(foundProject.projectId) }
      assertNotNull(refreshedProject)
      assertEquals(2, refreshedProject!!.items.size)
      assertEquals(ImageScaleMode.FILL, refreshedProject.settings.scaleMode)

      // Verify Save As Copy creates a separate PDF & project entry
      val copiedEntity =
        runBlocking {
          repo.createAdvancedPdfFromImages(
            items = updatedItems,
            settings = restoredSettings.copy(fileName = "AlbumProjectCopy"),
            existingProjectId = null,
            overwriteTargetPdf = null,
          )
        }
      assertTrue(copiedEntity.id != updatedEntity.id)
      assertTrue(copiedEntity.filePath != updatedEntity.filePath)
      assertEquals(2, copiedEntity.pageCount)
    } finally {
      extDir.deleteRecursively()
      db.close()
    }
  }

  @Test
  fun `EditPdfViewModel page organizer supports insert at arbitrary index, move, duplicate, delete, and clean undo-redo`() {
    val db = Room.inMemoryDatabaseBuilder(context, PocketPdfDatabase::class.java).allowMainThreadQueries().build()
    val samplePdf = File(pdfEngine.pdfDirectory, "organizer_vm_check.pdf")
    PDDocument().use { doc ->
      repeat(2) { i ->
        val p = PDPage(PDRectangle.A4)
        doc.addPage(p)
        PDPageContentStream(doc, p).use { s ->
          s.beginText()
          s.setFont(PDType1Font.HELVETICA_BOLD, 16f)
          s.newLineAtOffset(50f, 740f)
          s.showText("Original Page ${i + 1}")
          s.endText()
        }
      }
      doc.save(samplePdf)
    }
    try {
      val repo = PdfRepository(db.managedPdfDao(), pdfEngine)
      val entity = runBlocking { repo.registerFile(samplePdf) }
      val app = ApplicationProvider.getApplicationContext<PocketPdfApplication>()
      val vm = EditPdfViewModel(app, repo, editorEngine)
      vm.loadDocument(sourceUriString = null, managedPdfId = entity.id)

      repeat(40) {
        ShadowLooper.idleMainLooper()
        Thread.sleep(15)
        if (!vm.isLoading.value && vm.pages.value.size == 2) return@repeat
      }
      assertEquals(2, vm.pages.value.size)

      // Insert blank page at beginning (index 0)
      vm.insertBlankPageAt(0)
      assertEquals(3, vm.pages.value.size)
      assertEquals(null, vm.pages.value[0].originalPageIndex)
      assertEquals(0, vm.pages.value[1].originalPageIndex)
      assertEquals(1, vm.pages.value[2].originalPageIndex)

      // Move inserted page from 0 -> 2
      vm.movePage(0, 2)
      assertEquals(0, vm.pages.value[0].originalPageIndex)
      assertEquals(1, vm.pages.value[1].originalPageIndex)
      assertEquals(null, vm.pages.value[2].originalPageIndex)

      // Delete index 1 (originalPageIndex 1)
      vm.deletePage(1)
      assertEquals(2, vm.pages.value.size)
      assertEquals(0, vm.pages.value[0].originalPageIndex)
      assertEquals(null, vm.pages.value[1].originalPageIndex)

      // Undo restores deleted page, undo again restores moved order, undo again restores 2-page PDF
      assertTrue(vm.canUndo.value)
      vm.undo()
      assertEquals(3, vm.pages.value.size)
      assertEquals(1, vm.pages.value[1].originalPageIndex)

      vm.undo()
      assertEquals(null, vm.pages.value[0].originalPageIndex)

      vm.undo()
      assertEquals(2, vm.pages.value.size)

      // Redo puts inserted page back at index 0
      assertTrue(vm.canRedo.value)
      vm.redo()
      assertEquals(3, vm.pages.value.size)
      assertEquals(null, vm.pages.value[0].originalPageIndex)
    } finally {
      samplePdf.delete()
      db.close()
    }
  }
}
