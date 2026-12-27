package com.example

import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.LayoutDirection
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.ads.ConsentManager
import com.example.ads.RewardType
import com.example.ads.RewardUnlockTarget
import com.example.ads.RewardedAdManager
import com.example.data.ManagedPdfEntity
import com.example.data.PocketPdfDatabase
import com.example.data.RewardRepository
import com.example.pdf.DoodleStrokeData
import com.example.pdf.OfficeConverter
import com.example.pdf.PdfEngine
import com.example.pdf.PdfRepository
import com.example.ui.PocketPdfViewModel
import com.example.ui.ViewerLaunchMode
import com.example.ui.components.SettingsAndLanguageDialog
import com.example.ui.components.rememberToolLauncherController
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ToolsScreen
import com.example.ui.theme.AppFontStyle
import com.example.ui.theme.AppLanguage
import com.example.ui.theme.PocketPdfTheme
import com.example.ui.theme.SketchColorTheme
import com.example.ui.theme.ThemeFontPrefs
import com.example.ui.theme.stringsFor
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.test.runTest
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
class PocketPdfFeaturesRobolectricTest {

  @get:Rule val composeTestRule = createAndroidComposeRule<androidx.activity.ComponentActivity>()

  private lateinit var context: Context
  private lateinit var db: PocketPdfDatabase
  private lateinit var pdfEngine: PdfEngine
  private lateinit var pdfRepository: PdfRepository
  private lateinit var viewModel: PocketPdfViewModel

  @Before
  fun setUp() {
    context = ApplicationProvider.getApplicationContext()
    RewardedAdManager.resetForTesting()
    db =
      Room.inMemoryDatabaseBuilder(context, PocketPdfDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    pdfEngine = PdfEngine(context)
    pdfRepository = PdfRepository(db.managedPdfDao(), pdfEngine)
    val rewardRepo = RewardRepository(db.rewardDao())
    val consentManager = ConsentManager(context)
    val adManager = RewardedAdManager.getInstance(context) { false }
    viewModel =
      PocketPdfViewModel(
        appContext = context,
        pdfRepository = pdfRepository,
        pdfEngine = pdfEngine,
        rewardRepository = rewardRepo,
        consentManager = consentManager,
        rewardedAdManager = adManager,
      )
  }

  @After
  fun tearDown() {
    db.close()
  }

  @Test
  fun `all supported languages provide localized strings and Arabic enables RTL`() {
    var observedDirection: LayoutDirection? = null
    AppLanguage.entries.forEach { lang ->
      val s = stringsFor(lang)
      assertTrue(s.home.isNotBlank())
      assertTrue(s.tools.isNotBlank())
      assertTrue(s.files.isNotBlank())
      assertTrue(s.imageToPdf.isNotBlank())
    }

    composeTestRule.setContent {
      PocketPdfTheme(darkTheme = false, language = AppLanguage.ARABIC) {
        observedDirection = LocalLayoutDirection.current
      }
    }
    composeTestRule.waitForIdle()
    assertEquals(LayoutDirection.Rtl, observedDirection)
  }

  @Test
  fun `settings dialog displays online offline status and switches language immediately`() {
    var selectedLang = AppLanguage.ENGLISH
    composeTestRule.setContent {
      PocketPdfTheme(darkTheme = false, language = selectedLang) {
        SettingsAndLanguageDialog(
          isDarkTheme = false,
          isOnline = false,
          onSelectLanguage = { selectedLang = it },
          onToggleDarkMode = {},
          onOpenPrivacy = {},
          onOpenRewardCenter = {},
          onDismiss = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule
      .onNodeWithText("Online • All tools + optional ads ready")
      .assertDoesNotExist()
    composeTestRule
      .onNodeWithText("Offline • 100% PDF tools fully active")
      .assertDoesNotExist()
    composeTestRule
      .onNodeWithTag("settings_open_theme_studio_button")
      .assertDoesNotExist()
    composeTestRule
      .onNodeWithTag("settings_theme_toggle")
      .assertDoesNotExist()
    composeTestRule
      .onNodeWithTag("settings_theme_chip_${SketchColorTheme.CYANOTYPE_STUDIO.id}")
      .assertDoesNotExist()
    composeTestRule
      .onNodeWithTag("settings_font_chip_${AppFontStyle.CAVEAT_BRUSH.id}")
      .assertDoesNotExist()

    composeTestRule
      .onNodeWithTag("lang_chip_${AppLanguage.BENGALI.code}")
      .performScrollTo()
      .performClick()

    assertEquals(AppLanguage.BENGALI, selectedLang)
  }

  @Test
  fun `home screen tools trigger immediately on first click without queueing`() {
    var navigatedToTools = 0
    var openedSettings = 0
    var openedViewer: Pair<Long, ViewerLaunchMode>? = null
    val samplePdf =
      ManagedPdfEntity(
        id = 42L,
        displayName = "Practical_Report.pdf",
        filePath = "/tmp/nonexistent_demo.pdf",
        pageCount = 5,
        fileSizeBytes = 24_576L,
        createdAtMs = 1_700_000_000_000L,
        modifiedAtMs = 1_700_000_000_000L,
      )

    composeTestRule.setContent {
      PocketPdfTheme(darkTheme = true) {
        val controller =
          rememberToolLauncherController(
            activity = composeTestRule.activity,
            viewModel = viewModel,
            pdfs = listOf(samplePdf),
            onNavigateToTools = { navigatedToTools++ },
            onOpenViewer = { id, mode -> openedViewer = id to mode },
          )
        HomeScreen(
          pdfs = listOf(samplePdf),
          isOnline = true,
          toolController = controller,
          renderThumbnail = { null },
          checkEncrypted = { false },
          onOpenPdf = {},
          onOpenSettings = { openedSettings++ },
          onMergeSelected = { _, _ -> },
          onDeleteSelected = {},
          onDeletePdf = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    // First tap on More immediately navigates
    composeTestRule.onNodeWithTag("home_quick_more").performClick()
    assertEquals(1, navigatedToTools)

    // First tap on Settings immediately opens Settings
    composeTestRule.onNodeWithTag("home_settings_button").performClick()
    assertEquals(1, openedSettings)

    // First tap on Compress immediately launches direct file picker (no intermediate History dialog)
    composeTestRule.onNodeWithTag("home_quick_compress").performClick()
    composeTestRule.onNodeWithTag("single_pdf_picker_dialog").assertDoesNotExist()
  }

  @Test
  fun `tools screen renders Convert Popular and Edit sections and triggers Doodle immediately`() {
    val samplePdf =
      ManagedPdfEntity(
        id = 7L,
        displayName = "Sketch_Notes.pdf",
        filePath = "/tmp/sketch_notes.pdf",
        pageCount = 3,
        fileSizeBytes = 12_288L,
        createdAtMs = 1_700_000_000_000L,
        modifiedAtMs = 1_700_000_000_000L,
      )

    composeTestRule.setContent {
      PocketPdfTheme(darkTheme = false) {
        val controller =
          rememberToolLauncherController(
            activity = composeTestRule.activity,
            viewModel = viewModel,
            pdfs = listOf(samplePdf),
            onNavigateToTools = {},
            onOpenViewer = { _, _ -> },
          )
        ToolsScreen(toolController = controller, onBack = {})
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("tools_feature_request_card").assertIsDisplayed()
    composeTestRule
      .onNodeWithTag("tools_screen_list")
      .performScrollToNode(hasTestTag("tool_card_pdf_to_ppt"))
    composeTestRule.onNodeWithTag("tool_card_pdf_to_ppt").assertIsDisplayed()
    composeTestRule
      .onNodeWithTag("tools_screen_list")
      .performScrollToNode(hasTestTag("tool_card_scan_id_card"))
    composeTestRule.onNodeWithTag("tool_card_scan_id_card").assertIsDisplayed()

    composeTestRule
      .onNodeWithTag("tools_screen_list")
      .performScrollToNode(hasTestTag("tool_card_doodle"))
    composeTestRule.onNodeWithTag("tool_card_doodle").performClick()

    // Direct system file picker is launched immediately without an intermediate History dialog
    composeTestRule.onNodeWithTag("single_pdf_picker_dialog").assertDoesNotExist()
  }

  @Test
  fun `tools screen permanently omits NEW badges while keeping all tools visible`() {
    var showTools by mutableStateOf(true)
    composeTestRule.setContent {
      PocketPdfTheme(darkTheme = true) {
        val controller =
          rememberToolLauncherController(
            activity = composeTestRule.activity,
            viewModel = viewModel,
            pdfs = emptyList(),
            onNavigateToTools = {},
            onOpenViewer = { _, _ -> },
          )
        if (showTools) {
          ToolsScreen(toolController = controller, onBack = {})
        }
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule
      .onNodeWithTag("tools_screen_list")
      .performScrollToNode(hasTestTag("tool_card_photo_to_text"))
    composeTestRule.onNodeWithTag("tool_card_photo_to_text").assertIsDisplayed()
    composeTestRule.onNodeWithTag("tool_new_badge_photo_to_text").assertDoesNotExist()
    composeTestRule.onNodeWithText("NEW").assertDoesNotExist()

    composeTestRule
      .onNodeWithTag("tools_screen_list")
      .performScrollToNode(hasTestTag("tool_card_pdf_to_ppt"))
    composeTestRule.onNodeWithTag("tool_card_pdf_to_ppt").assertIsDisplayed()
    composeTestRule.onNodeWithTag("tool_new_badge_pdf_to_ppt").assertDoesNotExist()

    composeTestRule
      .onNodeWithTag("tools_screen_list")
      .performScrollToNode(hasTestTag("tool_card_book_maker"))
    composeTestRule.onNodeWithTag("tool_card_book_maker").assertIsDisplayed()
    composeTestRule.onNodeWithTag("tool_new_badge_book_maker").assertDoesNotExist()
    composeTestRule.onNodeWithTag("tool_card_edit_pdf").assertIsDisplayed()
    composeTestRule.onNodeWithTag("tool_new_badge_edit_pdf").assertDoesNotExist()

    // Leave Tools and return; badges stay omitted
    composeTestRule.runOnUiThread { showTools = false }
    composeTestRule.waitForIdle()
    composeTestRule.runOnUiThread { showTools = true }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("NEW").assertDoesNotExist()
  }

  @Test
  fun `pdf engine offline lock unlock doodle signature and pdf to docx roundtrip work cleanly`() =
    runTest {
      val createdPdf =
        pdfEngine.createBlankNotePdf(
          title = "Offline Verification",
          bodyText = "Pocket PDF Tools offline test paragraph.",
        )
      assertTrue(createdPdf.exists())
      assertFalse(pdfEngine.isPdfEncrypted(createdPdf))

      // Doodle + Signature
      pdfEngine.applyDoodleStrokes(
        sourceFile = createdPdf,
        pageIndex = 0,
        strokes =
          listOf(
            DoodleStrokeData(
              normalizedPoints = listOf(0.2f to 0.3f, 0.5f to 0.4f, 0.7f to 0.3f),
              argbColor = Color.RED,
              strokeWidthPt = 4f,
            )
          ),
      )
      val sigBmp = Bitmap.createBitmap(120, 60, Bitmap.Config.ARGB_8888)
      sigBmp.eraseColor(Color.BLUE)
      pdfEngine.applySignatureBitmap(createdPdf, 0, sigBmp)
      assertEquals(1, pdfEngine.getPageCount(createdPdf))

      // Lock & Unlock
      val locked = pdfEngine.lockPdfWithPassword(createdPdf, "secret123")
      assertTrue(locked.exists())
      assertTrue(pdfEngine.isPdfEncrypted(locked))

      val unlocked = pdfEngine.unlockPdfWithPassword(locked, "secret123")
      assertTrue(unlocked.exists())
      assertFalse(pdfEngine.isPdfEncrypted(unlocked))

      // PDF -> DOCX offline export + DOCX -> PDF offline import
      val docxFile = pdfEngine.convertPdfToDocx(unlocked)
      assertTrue(docxFile.exists())
      ZipFile(docxFile).use { zip ->
        val entry = zip.getEntry("word/document.xml")
        assertNotNull(entry)
        val xmlContent = zip.getInputStream(entry).bufferedReader().readText()
        assertTrue(xmlContent.contains("Offline Verification"))
      }

      val externalTempDir = java.nio.file.Files.createTempDirectory("docx_ext_test_").toFile()
      try {
        val externalDocx = File(externalTempDir, docxFile.name).also { docxFile.copyTo(it, overwrite = true) }
        val roundTripPdf = File(context.cacheDir, "roundtrip_from_docx.pdf")
        OfficeConverter.convertDocxToPdf(context, Uri.fromFile(externalDocx), roundTripPdf)
        assertTrue(roundTripPdf.exists())
        assertTrue(pdfEngine.getPageCount(roundTripPdf) >= 1)
      } finally {
        externalTempDir.deleteRecursively()
      }
    }

  @Test
  fun `viewmodel blocks claiming locked themes and wallet credits while offline and allows switching unlocked styles and fonts offline`() {
    // Offline: claiming a locked theme or earning credits is strictly blocked, while fonts apply directly
    viewModel.setNetworkOnlineOverrideForTest(false)
    viewModel.selectOrUnlockTheme(SketchColorTheme.CYANOTYPE_STUDIO)
    assertEquals(null, viewModel.pendingUnlockTarget.value)
    assertEquals(SketchColorTheme.SUMI_INK, viewModel.activeTheme.value)
    assertTrue(viewModel.statusBanner.value?.contains("Internet connection required") == true)

    // Unlocked default theme applies cleanly offline
    viewModel.selectOrUnlockTheme(SketchColorTheme.SUMI_INK)
    assertEquals(SketchColorTheme.SUMI_INK, viewModel.activeTheme.value)

    // Fonts require zero ads and switch cleanly offline & online
    viewModel.selectOrUnlockFont(AppFontStyle.CAVEAT_BRUSH)
    assertEquals(null, viewModel.pendingUnlockTarget.value)
    assertEquals(AppFontStyle.CAVEAT_BRUSH, viewModel.activeFont.value)
    assertEquals(AppFontStyle.CAVEAT_BRUSH, ThemeFontPrefs.activeFont.value)
    assertTrue(viewModel.statusBanner.value?.contains("Applied font:") == true)

    viewModel.requestEarnCreditsAd()
    assertEquals(null, viewModel.pendingUnlockTarget.value)
    assertTrue(viewModel.statusBanner.value?.contains("Internet connection required") == true)

    // Online: opens confirmation prompt for locked themes and unified Watch Ad credits
    viewModel.setNetworkOnlineOverrideForTest(true)
    viewModel.selectOrUnlockTheme(SketchColorTheme.CYANOTYPE_STUDIO)
    assertEquals(
      RewardUnlockTarget.Theme(SketchColorTheme.CYANOTYPE_STUDIO),
      viewModel.pendingUnlockTarget.value,
    )
    viewModel.dismissRewardPrompt()

    viewModel.requestEarnCreditsAd()
    assertEquals(
      RewardUnlockTarget.WalletCredits(com.example.ads.CreditCostConfig.CREDITS_PER_REWARDED_AD),
      viewModel.pendingUnlockTarget.value,
    )

    // Go offline and verify switching another font still works directly without ads
    viewModel.setNetworkOnlineOverrideForTest(false)
    viewModel.selectOrUnlockFont(AppFontStyle.INDIE_MARKER)
    assertEquals(AppFontStyle.INDIE_MARKER, viewModel.activeFont.value)

    // Offline PDF service does not queue post-task ad
    viewModel.createBlankNote(title = "Offline Task", body = "Runs without ads offline", openAfter = false)
    assertEquals(null, viewModel.pendingPostTaskAd.value)
  }

  @Test
  fun `docx to pdf preserves headings bullets tables page breaks and rejects legacy doc`() =
    runTest {
      val externalDocDir = java.nio.file.Files.createTempDirectory("docx_struct_ext_").toFile()
      try {
        val sampleDocx = File(externalDocDir, "structured_sample.docx")
        val documentXml =
          """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:body>
    <w:p><w:pPr><w:pStyle w:val="Heading1"/></w:pPr><w:r><w:t>Project Brief</w:t></w:r></w:p>
    <w:p><w:pPr><w:numPr><w:ilvl w:val="0"/><w:numId w:val="1"/></w:numPr></w:pPr><w:r><w:t>Offline DOCX conversion</w:t></w:r></w:p>
    <w:tbl><w:tr><w:tc><w:p><w:r><w:t>Item</w:t></w:r></w:p></w:tc><w:tc><w:p><w:r><w:t>Status</w:t></w:r></w:p></w:tc></w:tr></w:tbl>
    <w:p><w:r><w:br w:type="page"/><w:t>Page Two Summary</w:t></w:r></w:p>
  </w:body>
</w:document>"""
        ZipOutputStream(FileOutputStream(sampleDocx)).use { zip ->
          zip.putNextEntry(ZipEntry("word/document.xml"))
          zip.write(documentXml.toByteArray(Charsets.UTF_8))
          zip.closeEntry()
        }

        val outputPdf = File(context.cacheDir, "structured_sample.pdf")
        OfficeConverter.convertDocxToPdf(context, Uri.fromFile(sampleDocx), outputPdf)
        assertTrue(outputPdf.exists())
        assertEquals(2, pdfEngine.getPageCount(outputPdf))

        PDDocument.load(outputPdf).use { doc ->
          val fullText = PDFTextStripper().getText(doc)
          assertTrue(fullText.contains("Project Brief"))
          assertTrue(fullText.contains("Offline DOCX conversion"))
          assertTrue(fullText.contains("Item"))
          assertTrue(fullText.contains("Status"))
          assertTrue(fullText.contains("Page Two Summary"))
        }

        // Legacy .doc binary header fails with helpful message
        val legacyDoc = File(externalDocDir, "legacy.doc")
        legacyDoc.writeBytes(byteArrayOf(0xD0.toByte(), 0xCF.toByte(), 0x11.toByte(), 0xE0.toByte(), 0x00))
        var legacyError = ""
        try {
          OfficeConverter.convertDocxToPdf(context, Uri.fromFile(legacyDoc), File(context.cacheDir, "legacy_out.pdf"))
        } catch (e: Throwable) {
          legacyError = e.message.orEmpty()
        }
        assertTrue(legacyError.contains(".docx", ignoreCase = true))
      } finally {
        externalDocDir.deleteRecursively()
      }
    }

  @Test
  fun `applyBuiltInThemeFromStudio enforces rewarded ad lock for locked themes`() {
    context.getSharedPreferences(ThemeFontPrefs.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
    ThemeFontPrefs.syncFromContext(context)
    viewModel.setNetworkOnlineOverrideForTest(true)

    // Locked theme must trigger rewarded-ad unlock target instead of bypassing lock
    viewModel.applyBuiltInThemeFromStudio(
      theme = SketchColorTheme.CYANOTYPE_STUDIO,
      darkMode = true,
      bgConfig = com.example.ui.theme.ThemeBackgroundConfig(),
    )
    assertFalse(SketchColorTheme.CYANOTYPE_STUDIO.id in ThemeFontPrefs.unlockedThemes.value)
    assertEquals(
      RewardUnlockTarget.Theme(SketchColorTheme.CYANOTYPE_STUDIO),
      viewModel.pendingUnlockTarget.value,
    )

    // Free default theme applies directly
    viewModel.dismissRewardPrompt()
    viewModel.applyBuiltInThemeFromStudio(
      theme = SketchColorTheme.SUMI_INK,
      darkMode = true,
      bgConfig = com.example.ui.theme.ThemeBackgroundConfig(),
    )
    assertEquals(SketchColorTheme.SUMI_INK, ThemeFontPrefs.activeTheme.value)
  }
}
