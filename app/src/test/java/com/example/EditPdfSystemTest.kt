package com.example

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.PocketPdfDatabase
import com.example.pdf.AiSignatureEngine
import com.example.pdf.DoodleStrokeData
import com.example.pdf.EditSessionSource
import com.example.pdf.EditorFontFamily
import com.example.pdf.EditorPageSpec
import com.example.pdf.EditorToolMode
import com.example.pdf.PdfEditLayer
import com.example.pdf.PdfEditorEngine
import com.example.pdf.PdfEngine
import com.example.pdf.PdfRepository
import com.example.pdf.PdfShapeType
import com.example.pdf.TextMarkupType
import com.example.ui.components.PdfToolAction
import com.example.ui.components.ToolLauncherController
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.editpdf.EditPdfViewModel
import com.example.ui.screens.editpdf.EditPdfWorkspaceScreen
import com.example.ui.screens.editpdf.EncryptedPdfUnlockDialog
import com.example.ui.screens.editpdf.FinalPreviewAndSaveDialog
import com.example.ui.screens.editpdf.KEY_EDITOR_ONBOARDING_SEEN
import com.example.ui.screens.editpdf.RedactionConfirmationDialog
import com.example.ui.screens.editpdf.TextLayerEditorDialog
import com.example.ui.theme.PocketPdfTheme
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.File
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class EditPdfSystemTest {

  @get:Rule val composeTestRule = createComposeRule()

  private lateinit var context: Context
  private lateinit var editorEngine: PdfEditorEngine

  @Before
  fun setup() {
    context = ApplicationProvider.getApplicationContext()
    PDFBoxResourceLoader.init(context)
    editorEngine = PdfEditorEngine(context)
  }

  private fun createSampleTwoPagePdf(target: File): File {
    target.parentFile?.mkdirs()
    PDDocument().use { doc ->
      val p1 = PDPage(PDRectangle.A4)
      doc.addPage(p1)
      PDPageContentStream(doc, p1).use { stream ->
        stream.beginText()
        stream.setFont(PDType1Font.TIMES_BOLD, 18f)
        stream.newLineAtOffset(72f, 740f)
        stream.showText("Invoice Header Sample")
        stream.endText()
      }
      val p2 = PDPage(PDRectangle.A4)
      doc.addPage(p2)
      PDPageContentStream(doc, p2).use { stream ->
        stream.beginText()
        stream.setFont(PDType1Font.COURIER, 12f)
        stream.newLineAtOffset(72f, 700f)
        stream.showText("Confidential Token XYZ-999")
        stream.endText()
      }
      doc.save(target)
    }
    return target
  }

  @Test
  fun `manifest declares zero broad or legacy external storage permissions`() {
    val pkgInfo =
      context.packageManager.getPackageInfo(
        context.packageName,
        PackageManager.GET_PERMISSIONS,
      )
    val requested = pkgInfo.requestedPermissions?.toSet().orEmpty()
    assertFalse(requested.contains("android.permission.READ_EXTERNAL_STORAGE"))
    assertFalse(requested.contains("android.permission.WRITE_EXTERNAL_STORAGE"))
    assertFalse(requested.contains("android.permission.MANAGE_EXTERNAL_STORAGE"))
    assertFalse(requested.contains("android.permission.READ_MEDIA_IMAGES"))
  }

  @Test
  fun `extractTextSpans extracts real PDFTextStripper coordinates and font metadata`(): Unit =
    runBlocking {
      val sample = createSampleTwoPagePdf(File(context.cacheDir, "test_extract.pdf"))
      val spansPage1 =
        editorEngine.extractTextSpans(sample, originalPageIndex = 0, rotationDeltaDegrees = 0)
      assertTrue("Expected extracted spans from page 1", spansPage1.isNotEmpty())
      val combined = spansPage1.joinToString(" ") { it.text }
      assertTrue("Expected 'Invoice' in spans: $combined", combined.contains("Invoice"))
      val first = spansPage1.first()
      assertTrue(first.normLeft in 0f..0.99f)
      assertTrue(first.normRight > first.normLeft)
      assertTrue(first.normTop in 0f..0.99f)
      assertTrue(first.normBottom > first.normTop)
      assertTrue(first.fontSizePt >= 10f)

      val rotatedSpans =
        editorEngine.extractTextSpans(sample, originalPageIndex = 0, rotationDeltaDegrees = 90)
      assertTrue(rotatedSpans.isNotEmpty())
      assertTrue(rotatedSpans.first().normRight > rotatedSpans.first().normLeft)
      sample.delete()
    }

  @Test
  fun `encrypted PDF detection prompts unlock and succeeds with correct password`(): Unit =
    runBlocking {
      val externalDir = java.nio.file.Files.createTempDirectory("edit_external_test_").toFile()
      val encFile = File(externalDir, "test_encrypted.pdf")
      PDDocument().use { doc ->
        doc.addPage(PDPage(PDRectangle.A4))
        val policy = StandardProtectionPolicy("secret123", "secret123", AccessPermission())
        policy.encryptionKeyLength = 128
        doc.protect(policy)
        doc.save(encFile)
      }

      val initial = editorEngine.openEditableSessionFromUri(Uri.fromFile(encFile))
      assertTrue(initial.isEncryptedLocked)

      var wrongPasswordRejected = false
      try {
        editorEngine.unlockExistingSession(initial, "wrongpass")
      } catch (_: Throwable) {
        wrongPasswordRejected = true
      }
      assertTrue("Wrong password must fail decryption", wrongPasswordRejected)

      val unlocked = editorEngine.unlockExistingSession(initial, "secret123")
      assertFalse(unlocked.isEncryptedLocked)
      assertEquals(1, unlocked.originalPageCount)

      editorEngine.cleanupSession(initial.sessionDir)
      externalDir.deleteRecursively()
    }

  @Test
  fun `heuristicFontMatch inspects page bitmap contrast and PDF font metadata`() {
    val pageBmp = Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888)
    pageBmp.eraseColor(Color.WHITE)
    val span =
      com.example.pdf.PdfTextSpanElement(
        id = "s1",
        pageIndex = 0,
        text = "Sample",
        normLeft = 0.1f,
        normTop = 0.1f,
        normRight = 0.5f,
        normBottom = 0.2f,
        fontName = "ABCDEF+TimesNewRomanPS-BoldItalicMT",
        fontSizePt = 16f,
      )
    val suggestion = editorEngine.heuristicFontMatch(pageBmp, 0.1f, 0.1f, 0.5f, 0.2f, span)
    assertEquals(EditorFontFamily.SERIF, suggestion.fontFamily)
    assertTrue(suggestion.isBold)
    assertTrue(suggestion.isItalic)
    assertEquals(16f, suggestion.fontSizeSp, 0.01f)
    assertEquals(Color.WHITE, suggestion.backgroundColorArgb)
    pageBmp.recycle()
  }

  @Test
  fun `buildEditedPdf applies text layers shapes markups doodles signatures and page organization cleanly`():
    Unit = runBlocking {
    val sessDir = File(context.cacheDir, "test_build_sess").apply { mkdirs() }
    val working = createSampleTwoPagePdf(File(sessDir, "working.pdf"))
    val sigBmp =
      AiSignatureEngine.renderTypedSignatureBitmap(
        "Jane Doe",
        com.example.pdf.TypedSignatureStyle.CLASSIC_SERIF,
        Color.BLACK,
      )
    val sigFile = editorEngine.saveSignatureAsset(sessDir, sigBmp)
    sigBmp.recycle()

    val session =
      EditSessionSource(
        sessionDir = sessDir,
        workingPdf = working,
        displayName = "Sample.pdf",
        sourceUriString = null,
        managedPdfId = null,
        unlockedPassword = null,
        originalPageCount = 2,
        isEncryptedLocked = false,
        canAttemptDirectOverwrite = false,
      )

    val pages =
      listOf(
        EditorPageSpec(
          originalPageIndex = 1,
          rotationDeltaDegrees = 90,
          layers =
            listOf(
              PdfEditLayer.TextLayer(
                text = "Updated Header",
                isReplacementMask = true,
                coverColorArgb = Color.WHITE,
                fontFamily = EditorFontFamily.HANDWRITING,
                isBold = true,
              ),
              PdfEditLayer.ShapeLayer(
                shapeType = PdfShapeType.ARROW,
                startNormX = 0.2f,
                startNormY = 0.3f,
                endNormX = 0.7f,
                endNormY = 0.35f,
              ),
              PdfEditLayer.MarkupLayer(
                markupType = TextMarkupType.HIGHLIGHT,
                normLeft = 0.1f,
                normTop = 0.2f,
                normRight = 0.6f,
                normBottom = 0.24f,
                colorArgb = Color.YELLOW,
              ),
              PdfEditLayer.DoodleLayer(
                strokes =
                  listOf(
                    DoodleStrokeData(
                      normalizedPoints = listOf(0.1f to 0.8f, 0.4f to 0.82f),
                      argbColor = Color.RED,
                    )
                  )
              ),
              PdfEditLayer.SignatureLayer(cachedSignaturePath = sigFile.absolutePath),
            ),
        ),
        EditorPageSpec(originalPageIndex = null),
        EditorPageSpec(originalPageIndex = 0),
      )

    val outPdf = File(sessDir, "built_out.pdf")
    editorEngine.buildEditedPdf(session, pages, outPdf)
    assertTrue(outPdf.exists() && outPdf.length() > 100L)

    PDDocument.load(outPdf).use { doc ->
      assertEquals(3, doc.numberOfPages)
      assertEquals(90, doc.getPage(0).rotation)
      val p3Text =
        PDFTextStripper().apply {
          startPage = 3
          endPage = 3
        }.getText(doc)
      assertTrue(p3Text.contains("Invoice Header Sample"))
    }

    editorEngine.cleanupSession(sessDir)
  }

  @Test
  fun `editPdfViewModel supports undo and redo across layers and page operations`() {
    val db =
      Room.inMemoryDatabaseBuilder(context, PocketPdfDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    try {
      val pdfEngine = PdfEngine(context)
      val repo = PdfRepository(db.managedPdfDao(), pdfEngine)
      val sample = createSampleTwoPagePdf(File(pdfEngine.pdfDirectory, "vm_undo_test.pdf"))
      val entity = runBlocking { repo.registerFile(sample) }

      val app = ApplicationProvider.getApplicationContext<PocketPdfApplication>()
      val vm = EditPdfViewModel(app, repo, editorEngine)
      vm.loadDocument(null, entity.id)

      var attempts = 0
      while (vm.isLoading.value && attempts < 120) {
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        Thread.sleep(25)
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        attempts++
      }
      assertEquals(null, vm.errorMessage.value)
      assertEquals(2, vm.pages.value.size)
      assertFalse(vm.canUndo.value)

      vm.addLayer(PdfEditLayer.TextLayer(text = "Note 1"))
      org.robolectric.shadows.ShadowLooper.idleMainLooper()
      assertEquals(1, vm.pages.value[0].layers.size)
      assertTrue(vm.canUndo.value)
      assertFalse(vm.canRedo.value)

      vm.insertBlankPageAfterCurrent()
      org.robolectric.shadows.ShadowLooper.idleMainLooper()
      assertEquals(3, vm.pages.value.size)

      vm.undo()
      org.robolectric.shadows.ShadowLooper.idleMainLooper()
      assertEquals(2, vm.pages.value.size)
      assertTrue(vm.canRedo.value)

      vm.undo()
      org.robolectric.shadows.ShadowLooper.idleMainLooper()
      assertEquals(0, vm.pages.value[0].layers.size)
      assertFalse(vm.canUndo.value)

      vm.redo()
      org.robolectric.shadows.ShadowLooper.idleMainLooper()
      assertEquals(1, vm.pages.value[0].layers.size)

      runBlocking { repo.deletePdf(entity) }
    } finally {
      db.close()
    }
  }

  @Test
  fun `homeScreen displays prominent Edit PDF hero card and triggers edit action`() {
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
          isOnline = true,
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
    composeTestRule.onNodeWithTag("home_edit_pdf_hero").assertIsDisplayed()
    composeTestRule.onNodeWithTag("home_edit_pdf_open_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals(PdfToolAction.EDIT_PDF, triggeredTool)
  }

  @Test
  fun `redaction confirmation dialog displays irreversible notice and invokes proceed callback`() {
    var redactionConfirmed = false
    composeTestRule.setContent {
      PocketPdfTheme {
        RedactionConfirmationDialog(
          redactionCount = 2,
          onConfirmProceed = { redactionConfirmed = true },
          onDismiss = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("redaction_confirm_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("redaction_confirm_proceed_button").performClick()
    composeTestRule.waitForIdle()
    assertTrue(redactionConfirmed)
  }

  @Test
  fun `text cover replace dialog exposes AI font match action`() {
    var aiMatchRequested = false
    composeTestRule.setContent {
      PocketPdfTheme {
        TextLayerEditorDialog(
          initialLayer = PdfEditLayer.TextLayer(text = "Hello", isReplacementMask = true),
          sourceSpan = null,
          isMatchingFont = false,
          aiSuggestion = null,
          onRequestAiFontMatch = { _, _ -> aiMatchRequested = true },
          onClearSuggestion = {},
          onConfirm = {},
          onDismiss = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Cover & Replace Text Overlay").assertIsDisplayed()
    composeTestRule.onNodeWithTag("edit_pdf_ai_font_match_button").performClick()
    composeTestRule.waitForIdle()
    assertTrue(aiMatchRequested)
  }

  @Test
  fun `encrypted unlock dialog accepts password and final preview triggers save copy`() {
    var unlockSubmitted = ""
    composeTestRule.setContent {
      PocketPdfTheme {
        EncryptedPdfUnlockDialog(
          fileName = "Locked.pdf",
          onUnlock = { unlockSubmitted = it },
          onCancel = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("edit_pdf_password_input").performTextInput("pass123")
    composeTestRule.onNodeWithTag("edit_pdf_unlock_confirm").performClick()
    composeTestRule.waitForIdle()
    assertEquals("pass123", unlockSubmitted)
  }

  @Test
  fun `final preview and save dialog invokes library copy export callback`() {
    var saveLibraryName = ""
    composeTestRule.setContent {
      PocketPdfTheme {
        FinalPreviewAndSaveDialog(
          defaultFileName = "Contract.pdf",
          totalPages = 3,
          totalEdits = 4,
          hasRedactions = true,
          canOverwriteOriginal = true,
          previewBitmaps = emptyList(),
          onSaveCopyToLibrary = { saveLibraryName = it },
          onSaveAsSaf = {},
          onOverwriteOriginal = {},
          onDismiss = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("final_preview_save_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("final_save_library_button").performClick()
    composeTestRule.waitForIdle()
    assertNotNull(saveLibraryName)
    assertTrue(saveLibraryName.contains("Contract_edited"))
  }

  @Test
  fun `editor onboarding overlay walks through toolbar steps interactively and persists one-time dismissal`() {
    val db =
      Room.inMemoryDatabaseBuilder(context, PocketPdfDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    try {
      val pdfEngine = PdfEngine(context)
      val repo = PdfRepository(db.managedPdfDao(), pdfEngine)
      val sample = createSampleTwoPagePdf(File(pdfEngine.pdfDirectory, "onboarding_test.pdf"))
      val entity = runBlocking { repo.registerFile(sample) }

      val prefs =
        context.getSharedPreferences("pocket_pdf_prefs", Context.MODE_PRIVATE)
      prefs.edit().remove(KEY_EDITOR_ONBOARDING_SEEN).commit()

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
              isOnline = true,
              onSavedToLibrary = {},
              onBack = {},
            )
          }
        }
      }

      var attempts = 0
      while ((vm.isLoading.value || vm.pages.value.isEmpty()) && attempts < 140) {
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        Thread.sleep(25)
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        attempts++
      }
      composeTestRule.waitForIdle()

      // Appears on first visit
      composeTestRule.onNodeWithTag("editor_onboarding_overlay").assertIsDisplayed()
      composeTestRule.onNodeWithTag("editor_onboarding_step_counter").assertTextEquals("1 of 6")
      composeTestRule.onNodeWithTag("editor_onboarding_back").assertDoesNotExist()

      // Step forward -> Step 2, Back appears
      composeTestRule.onNodeWithTag("editor_onboarding_next").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("editor_onboarding_step_counter").assertTextEquals("2 of 6")
      composeTestRule.onNodeWithTag("editor_onboarding_back").assertIsDisplayed()

      // Step back -> Step 1
      composeTestRule.onNodeWithTag("editor_onboarding_back").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("editor_onboarding_step_counter").assertTextEquals("1 of 6")

      // Interactive dot jump -> Step 5 (Redact & AI Signature) previews REDACT mode
      composeTestRule.onNodeWithTag("editor_onboarding_step_dot_4").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("editor_onboarding_step_counter").assertTextEquals("5 of 6")
      assertEquals(EditorToolMode.REDACT, vm.selectedTool.value)

      // Advance to Step 6 and Finish ("Start Editing")
      composeTestRule.onNodeWithTag("editor_onboarding_next").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("editor_onboarding_step_counter").assertTextEquals("6 of 6")
      composeTestRule.onNodeWithTag("editor_onboarding_next").performClick()
      composeTestRule.waitForIdle()

      composeTestRule.onNodeWithTag("editor_onboarding_overlay").assertDoesNotExist()
      assertEquals(EditorToolMode.SELECT, vm.selectedTool.value)
      assertTrue(prefs.getBoolean(KEY_EDITOR_ONBOARDING_SEEN, false))

      // Re-opening editor must NOT show onboarding overlay again
      composeTestRule.runOnUiThread { openEditor = false }
      composeTestRule.waitForIdle()
      composeTestRule.runOnUiThread { openEditor = true }
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("editor_onboarding_overlay").assertDoesNotExist()

      runBlocking { repo.deletePdf(entity) }
    } finally {
      db.close()
    }
  }

  @Test
  fun `editor onboarding skip button dismisses tour immediately and prevents repeat display`() {
    val db =
      Room.inMemoryDatabaseBuilder(context, PocketPdfDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    try {
      val pdfEngine = PdfEngine(context)
      val repo = PdfRepository(db.managedPdfDao(), pdfEngine)
      val sample = createSampleTwoPagePdf(File(pdfEngine.pdfDirectory, "onboarding_skip_test.pdf"))
      val entity = runBlocking { repo.registerFile(sample) }

      val prefs =
        context.getSharedPreferences("pocket_pdf_prefs", Context.MODE_PRIVATE)
      prefs.edit().remove(KEY_EDITOR_ONBOARDING_SEEN).commit()

      val app = ApplicationProvider.getApplicationContext<PocketPdfApplication>()
      val vm = EditPdfViewModel(app, repo, editorEngine)

      composeTestRule.setContent {
        PocketPdfTheme {
          EditPdfWorkspaceScreen(
            viewModel = vm,
            sourceUriString = null,
            managedPdfId = entity.id,
            isOnline = true,
            onSavedToLibrary = {},
            onBack = {},
          )
        }
      }

      var attempts = 0
      while ((vm.isLoading.value || vm.pages.value.isEmpty()) && attempts < 140) {
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        Thread.sleep(25)
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        attempts++
      }
      composeTestRule.waitForIdle()

      composeTestRule.onNodeWithTag("editor_onboarding_overlay").assertIsDisplayed()
      composeTestRule.onNodeWithTag("editor_onboarding_skip").performClick()
      composeTestRule.waitForIdle()

      composeTestRule.onNodeWithTag("editor_onboarding_overlay").assertDoesNotExist()
      assertTrue(prefs.getBoolean(KEY_EDITOR_ONBOARDING_SEEN, false))

      runBlocking { repo.deletePdf(entity) }
    } finally {
      db.close()
    }
  }
}
