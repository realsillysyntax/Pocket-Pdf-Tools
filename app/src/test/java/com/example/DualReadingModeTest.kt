package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.ads.ConsentManager
import com.example.ads.RewardedAdManager
import com.example.data.ManagedPdfEntity
import com.example.data.PocketPdfDatabase
import com.example.data.RewardRepository
import com.example.pdf.PdfEngine
import com.example.pdf.PdfRepository
import com.example.pdf.PdfViewerReadingMode
import com.example.ui.PocketPdfViewModel
import com.example.ui.components.SettingsAndLanguageDialog
import com.example.ui.components.VisiblePageBounds
import com.example.ui.components.computeVerticalRenderRetentionWindow
import com.example.ui.components.resolveDominantVisiblePage
import com.example.ui.screens.PdfViewerScreen
import com.example.ui.theme.PocketPdfTheme
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
class DualReadingModeTest {

  @get:Rule val composeTestRule = createComposeRule()

  private lateinit var context: Context

  @Before
  fun setup() {
    context = ApplicationProvider.getApplicationContext()
    PDFBoxResourceLoader.init(context)
    RewardedAdManager.resetForTesting()
    context.getSharedPreferences("pocket_pdf_prefs", Context.MODE_PRIVATE).edit().clear().commit()
  }

  @After
  fun tearDown() {
    context.getSharedPreferences("pocket_pdf_prefs", Context.MODE_PRIVATE).edit().clear().commit()
  }

  private fun createMultiPagePdf(target: File, pages: Int): File {
    target.parentFile?.mkdirs()
    PDDocument().use { doc ->
      for (i in 1..pages) {
        val page = PDPage(PDRectangle.A4)
        doc.addPage(page)
        PDPageContentStream(doc, page).use { stream ->
          stream.beginText()
          stream.setFont(PDType1Font.HELVETICA_BOLD, 14f)
          stream.newLineAtOffset(56f, 740f)
          stream.showText("Document Page $i Content")
          stream.endText()
        }
      }
      doc.save(target)
    }
    return target
  }

  private fun settle(ticks: Int = 15) {
    repeat(ticks) {
      ShadowLooper.idleMainLooper()
      Thread.sleep(10)
      composeTestRule.waitForIdle()
    }
  }

  @Test
  fun `toolbar reading mode selector switches cleanly without reloading cached pages and preserves position`() {
    val pdfFile = createMultiPagePdf(File(context.cacheDir, "dual_mode_switch_10p.pdf"), pages = 10)
    try {
      val entity =
        ManagedPdfEntity(
          id = 501L,
          displayName = "Guide_10p.pdf",
          filePath = pdfFile.absolutePath,
          pageCount = 10,
          fileSizeBytes = pdfFile.length(),
        )
      val renderCounts = HashMap<Int, AtomicInteger>()
      val bitmap = Bitmap.createBitmap(595, 842, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.WHITE) }
      var observedModeCallback: PdfViewerReadingMode? = null

      composeTestRule.setContent {
        PocketPdfTheme {
          PdfViewerScreen(
            pdf = entity,
            renderVersion = 1L,
            initialReadingMode = PdfViewerReadingMode.PAGINATED_HORIZONTAL,
            initialPageIndex = 3,
            onBack = {},
            onReadingModeChanged = { observedModeCallback = it },
            onRenderPage = { _, idx ->
              renderCounts.getOrPut(idx) { AtomicInteger(0) }.incrementAndGet()
              bitmap
            },
            onCheckEncrypted = { false },
            onPrintPdf = {},
            onExportPdf = { _, _ -> },
            onOpenEditor = {},
          )
        }
      }

      settle()

      // Persistent Reading Mode selector must NOT take space above the PDF; available inside Reader Options sheet
      composeTestRule.onNodeWithTag("viewer_reading_mode_selector").assertDoesNotExist()
      composeTestRule.onNodeWithText("4/10").assertIsDisplayed()

      // Swipe to page 5 ("5/10", index 4)
      composeTestRule.onNodeWithTag("viewer_page_viewport").performTouchInput { swipeLeft() }
      settle()
      composeTestRule.onNodeWithText("5/10").assertIsDisplayed()

      val page4RendersBeforeSwitch = renderCounts[4]?.get() ?: 0
      assertTrue(page4RendersBeforeSwitch >= 1)

      // Open Reader Options -> switch to Vertical Scroll -> preserves page 5 and skips redundant reload
      composeTestRule.onNodeWithTag("viewer_more_options_button").performClick()
      settle()
      composeTestRule.onNodeWithTag("viewer_reading_mode_selector").performScrollTo().assertIsDisplayed()
      composeTestRule.onNodeWithTag("viewer_mode_vertical_scroll").assertIsDisplayed().assertIsNotSelected()
      composeTestRule.onNodeWithTag("viewer_mode_horizontal_swipe").assertIsDisplayed().assertIsSelected()
      composeTestRule.onNodeWithTag("viewer_mode_vertical_scroll").performClick()
      settle()
      assertEquals(PdfViewerReadingMode.CONTINUOUS_VERTICAL, observedModeCallback)
      composeTestRule.onNodeWithTag("viewer_mode_vertical_scroll").assertIsSelected()
      composeTestRule.onNodeWithTag("viewer_mode_horizontal_swipe").assertIsNotSelected()
      composeTestRule.onNodeWithTag("viewer_vertical_viewport").assertIsDisplayed()
      composeTestRule.onNodeWithTag("viewer_side_page_indicator").assertIsDisplayed()
      composeTestRule.onNodeWithText("5 / 10").assertIsDisplayed()

      // Switch back to Horizontal Swipe from Reader Options -> still at "5/10" without re-decoding cached page 5
      composeTestRule.onNodeWithTag("viewer_mode_horizontal_swipe").performClick()
      settle()
      assertEquals(PdfViewerReadingMode.PAGINATED_HORIZONTAL, observedModeCallback)
      composeTestRule.onNodeWithTag("viewer_page_viewport").assertIsDisplayed()
      composeTestRule.onNodeWithText("5/10").assertIsDisplayed()
      assertEquals(page4RendersBeforeSwitch, renderCounts[4]?.get() ?: 0)
    } finally {
      pdfFile.delete()
    }
  }

  @Test
  fun `viewModel persists reading mode preference in local preferences for subsequently opened PDFs`() {
    val db =
      Room.inMemoryDatabaseBuilder(context, PocketPdfDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    try {
      val pdfEngine = PdfEngine(context)
      val repo = PdfRepository(db.managedPdfDao(), pdfEngine)
      val rewardRepo = RewardRepository(db.rewardDao())
      val consentManager = ConsentManager(context)
      val adManager = RewardedAdManager.getInstance(context) { false }

      val vm1 =
        PocketPdfViewModel(
          appContext = context,
          pdfRepository = repo,
          pdfEngine = pdfEngine,
          rewardRepository = rewardRepo,
          consentManager = consentManager,
          rewardedAdManager = adManager,
        )
      // Fallback when no preference has been saved yet is Horizontal Swipe and unchosen state
      assertEquals(PdfViewerReadingMode.PAGINATED_HORIZONTAL, vm1.pdfReadingMode.value)
      assertFalse(vm1.hasChosenReadingMode.value)

      vm1.setPdfReadingMode(PdfViewerReadingMode.CONTINUOUS_VERTICAL)
      assertEquals(PdfViewerReadingMode.CONTINUOUS_VERTICAL, vm1.pdfReadingMode.value)
      assertTrue(vm1.hasChosenReadingMode.value)

      // Recreating ViewModel simulates opening subsequent PDFs / app restarts / device reboots
      val vm2 =
        PocketPdfViewModel(
          appContext = context,
          pdfRepository = repo,
          pdfEngine = pdfEngine,
          rewardRepository = rewardRepo,
          consentManager = consentManager,
          rewardedAdManager = adManager,
        )
      assertEquals(PdfViewerReadingMode.CONTINUOUS_VERTICAL, vm2.pdfReadingMode.value)
      assertTrue(vm2.hasChosenReadingMode.value)

      // Switching back persists Horizontal Swipe as well
      vm2.setPdfReadingMode(PdfViewerReadingMode.PAGINATED_HORIZONTAL)
      val vm3 =
        PocketPdfViewModel(
          appContext = context,
          pdfRepository = repo,
          pdfEngine = pdfEngine,
          rewardRepository = rewardRepo,
          consentManager = consentManager,
          rewardedAdManager = adManager,
        )
      assertEquals(PdfViewerReadingMode.PAGINATED_HORIZONTAL, vm3.pdfReadingMode.value)
      assertTrue(vm3.hasChosenReadingMode.value)

      // Corrupted/unreadable preference value falls back safely to Horizontal Swipe without crashing
      context
        .getSharedPreferences("pocket_pdf_prefs", Context.MODE_PRIVATE)
        .edit()
        .putString("pdf_viewer_reading_mode", "CORRUPTED_UNKNOWN_MODE")
        .commit()
      val vmCorrupted =
        PocketPdfViewModel(
          appContext = context,
          pdfRepository = repo,
          pdfEngine = pdfEngine,
          rewardRepository = rewardRepo,
          consentManager = consentManager,
          rewardedAdManager = adManager,
        )
      assertEquals(PdfViewerReadingMode.PAGINATED_HORIZONTAL, vmCorrupted.pdfReadingMode.value)
      assertFalse(vmCorrupted.hasChosenReadingMode.value)
    } finally {
      db.close()
    }
  }

  @Test
  fun `vertical scroll renders lazily around viewport without decoding distant pages simultaneously`() {
    val pdfFile = createMultiPagePdf(File(context.cacheDir, "lazy_25p.pdf"), pages = 25)
    try {
      val entity =
        ManagedPdfEntity(
          id = 502L,
          displayName = "LargeManual_25p.pdf",
          filePath = pdfFile.absolutePath,
          pageCount = 25,
          fileSizeBytes = pdfFile.length(),
        )
      val renderedPages = LinkedHashSet<Int>()
      val bitmap = Bitmap.createBitmap(595, 842, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.WHITE) }

      composeTestRule.setContent {
        PocketPdfTheme {
          PdfViewerScreen(
            pdf = entity,
            renderVersion = 1L,
            initialReadingMode = PdfViewerReadingMode.CONTINUOUS_VERTICAL,
            onBack = {},
            onRenderPage = { _, idx ->
              synchronized(renderedPages) { renderedPages.add(idx) }
              bitmap
            },
            onCheckEncrypted = { false },
            onPrintPdf = {},
            onExportPdf = { _, _ -> },
            onOpenEditor = {},
          )
        }
      }

      settle(20)
      composeTestRule.onNodeWithTag("viewer_vertical_viewport").assertIsDisplayed()

      // Only the first visible page(s) + small prefetch window should be rendered — never all 25
      val renderedSnapshot = synchronized(renderedPages) { renderedPages.toSet() }
      assertTrue("Expected at least page 0 to render", renderedSnapshot.contains(0))
      assertTrue(
        "Expected lazy rendering to render only near-viewport pages, got $renderedSnapshot",
        renderedSnapshot.size <= 6,
      )
      assertFalse("Distant page 24 must not be rendered initially", renderedSnapshot.contains(24))
    } finally {
      pdfFile.delete()
    }
  }

  @Test
  fun `vertical scroll supports zoom reset pill and coexists with Mobile View toggle`() {
    val pdfFile = createMultiPagePdf(File(context.cacheDir, "vertical_zoom_mobile.pdf"), pages = 4)
    try {
      val entity =
        ManagedPdfEntity(
          id = 503L,
          displayName = "ZoomAndMobile.pdf",
          filePath = pdfFile.absolutePath,
          pageCount = 4,
          fileSizeBytes = pdfFile.length(),
        )
      val bitmap = Bitmap.createBitmap(595, 842, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.WHITE) }

      composeTestRule.setContent {
        PocketPdfTheme {
          PdfViewerScreen(
            pdf = entity,
            renderVersion = 1L,
            initialReadingMode = PdfViewerReadingMode.CONTINUOUS_VERTICAL,
            onBack = {},
            onRenderPage = { _, _ -> bitmap },
            onCheckEncrypted = { false },
            onPrintPdf = {},
            onExportPdf = { _, _ -> },
            onOpenEditor = {},
          )
        }
      }

      settle()
      composeTestRule.onNodeWithTag("viewer_vertical_page_0").performTouchInput { doubleClick() }
      settle()
      composeTestRule.onNodeWithTag("viewer_vertical_zoom_reset").assertIsDisplayed().performClick()
      settle()
      composeTestRule.onNodeWithTag("viewer_vertical_zoom_reset").assertDoesNotExist()

      // Mobile View and Page View toggle smoothly without showing persistent reading mode bar above PDF
      composeTestRule.onNodeWithTag("viewer_reading_mode_selector").assertDoesNotExist()
      composeTestRule.onNodeWithTag("viewer_mobile_view_button").performClick()
      settle()
      composeTestRule.onNodeWithTag("viewer_mobile_view_container").assertIsDisplayed()
      composeTestRule.onNodeWithTag("viewer_reading_mode_selector").assertDoesNotExist()

      composeTestRule.onNodeWithTag("viewer_mobile_view_button").performClick()
      settle()
      composeTestRule.onNodeWithTag("viewer_reading_mode_selector").assertDoesNotExist()
      composeTestRule.onNodeWithTag("viewer_vertical_viewport").assertIsDisplayed()
    } finally {
      pdfFile.delete()
    }
  }

  @Test
  fun `retention window bounds and dominant visible page resolution behave deterministically`() {
    val lowTierWindow =
      computeVerticalRenderRetentionWindow(
        firstVisibleIdx = 12,
        lastVisibleIdx = 13,
        currentPage = 12,
        pageCount = 40,
        keepRadius = 2,
        prefetchRadius = 0,
      )
    assertEquals(setOf(10, 11, 12, 13, 14, 15), lowTierWindow.retainPages)
    assertEquals(listOf(12, 13), lowTierWindow.prefetchPages)
    assertFalse(lowTierWindow.retainPages.contains(0))
    assertFalse(lowTierWindow.retainPages.contains(25))

    // When page 2 is mostly scrolled off above the viewport and page 3 covers viewport center, pick 3
    val dominant =
      resolveDominantVisiblePage(
        visibleItems =
          listOf(
            VisiblePageBounds(index = 2, offsetPx = -900, sizePx = 1000),
            VisiblePageBounds(index = 3, offsetPx = 120, sizePx = 1000),
          ),
        viewportHeightPx = 1200,
        pageCount = 10,
        fallbackPage = 2,
      )
    assertEquals(3, dominant)
  }

  @Test
  fun `first-time reading mode dialog shows once, requires selection, persists choice, and skips on reopen`() {
    val pdfFile = createMultiPagePdf(File(context.cacheDir, "first_time_dialog.pdf"), pages = 4)
    val db =
      Room.inMemoryDatabaseBuilder(context, PocketPdfDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    try {
      val pdfEngine = PdfEngine(context)
      val repo = PdfRepository(db.managedPdfDao(), pdfEngine)
      val rewardRepo = RewardRepository(db.rewardDao())
      val consentManager = ConsentManager(context)
      val adManager = RewardedAdManager.getInstance(context) { false }
      val vm =
        PocketPdfViewModel(
          appContext = context,
          pdfRepository = repo,
          pdfEngine = pdfEngine,
          rewardRepository = rewardRepo,
          consentManager = consentManager,
          rewardedAdManager = adManager,
        )
      val entity =
        ManagedPdfEntity(
          id = 504L,
          displayName = "WelcomeGuide.pdf",
          filePath = pdfFile.absolutePath,
          pageCount = 4,
          fileSizeBytes = pdfFile.length(),
        )
      val bitmap = Bitmap.createBitmap(595, 842, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.WHITE) }

      var reopenVersion by mutableStateOf(1L)
      composeTestRule.setContent {
        val chosenMode by vm.pdfReadingMode.collectAsState()
        val hasChosen by vm.hasChosenReadingMode.collectAsState()
        PocketPdfTheme {
          PdfViewerScreen(
            pdf = entity,
            renderVersion = reopenVersion,
            initialReadingMode = chosenMode,
            syncedReadingMode = chosenMode,
            requiresFirstTimeReadingModeSelection = !hasChosen,
            onBack = {},
            onReadingModeChanged = vm::setPdfReadingMode,
            onRenderPage = { _, _ -> bitmap },
            onCheckEncrypted = { false },
            onPrintPdf = {},
            onExportPdf = { _, _ -> },
            onOpenEditor = {},
          )
        }
      }

      settle()

      composeTestRule.onNodeWithTag("reading_mode_selection_dialog").assertIsDisplayed()
      composeTestRule.onNodeWithText("Choose Your Reading Mode").assertIsDisplayed()
      composeTestRule
        .onNodeWithText("Select how you prefer to read your PDFs. You can change this anytime in Settings.")
        .assertIsDisplayed()
      composeTestRule.onNodeWithTag("reading_mode_choice_vertical_scroll").assertIsDisplayed()
      composeTestRule.onNodeWithTag("reading_mode_choice_horizontal_swipe").assertIsDisplayed()
      composeTestRule.onNodeWithTag("reading_mode_continue_button").assertIsNotEnabled()

      // Choose Vertical Scroll and confirm with Continue
      composeTestRule.onNodeWithTag("reading_mode_choice_vertical_scroll").performClick()
      composeTestRule.onNodeWithTag("reading_mode_continue_button").assertIsEnabled().performClick()
      settle()

      assertTrue(vm.hasChosenReadingMode.value)
      assertEquals(PdfViewerReadingMode.CONTINUOUS_VERTICAL, vm.pdfReadingMode.value)
      composeTestRule.onNodeWithTag("reading_mode_selection_dialog").assertDoesNotExist()
      composeTestRule.onNodeWithTag("viewer_vertical_viewport").assertIsDisplayed()

      // Reopening with a fresh ViewModel skips the first-time dialog and applies Vertical Scroll
      val vmRestarted =
        PocketPdfViewModel(
          appContext = context,
          pdfRepository = repo,
          pdfEngine = pdfEngine,
          rewardRepository = rewardRepo,
          consentManager = consentManager,
          rewardedAdManager = adManager,
        )
      assertTrue(vmRestarted.hasChosenReadingMode.value)
      assertEquals(PdfViewerReadingMode.CONTINUOUS_VERTICAL, vmRestarted.pdfReadingMode.value)
      reopenVersion = 2L
      settle()
      composeTestRule.onNodeWithTag("reading_mode_selection_dialog").assertDoesNotExist()
    } finally {
      db.close()
      pdfFile.delete()
    }
  }

  @Test
  fun `first-time dialog persists Horizontal Swipe even when matching default fallback`() {
    val pdfFile = createMultiPagePdf(File(context.cacheDir, "first_time_horizontal.pdf"), pages = 3)
    try {
      val entity =
        ManagedPdfEntity(
          id = 505L,
          displayName = "HorizontalChoice.pdf",
          filePath = pdfFile.absolutePath,
          pageCount = 3,
          fileSizeBytes = pdfFile.length(),
        )
      val bitmap = Bitmap.createBitmap(595, 842, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.WHITE) }
      var hasChosen by mutableStateOf(false)
      var persistedMode by mutableStateOf(PdfViewerReadingMode.PAGINATED_HORIZONTAL)

      composeTestRule.setContent {
        PocketPdfTheme {
          PdfViewerScreen(
            pdf = entity,
            renderVersion = 1L,
            initialReadingMode = persistedMode,
            syncedReadingMode = persistedMode,
            requiresFirstTimeReadingModeSelection = !hasChosen,
            onBack = {},
            onReadingModeChanged = { chosen ->
              persistedMode = chosen
              hasChosen = true
            },
            onRenderPage = { _, _ -> bitmap },
            onCheckEncrypted = { false },
            onPrintPdf = {},
            onExportPdf = { _, _ -> },
            onOpenEditor = {},
          )
        }
      }

      settle()
      composeTestRule.onNodeWithTag("reading_mode_selection_dialog").assertIsDisplayed()
      composeTestRule.onNodeWithTag("reading_mode_choice_horizontal_swipe").performClick()
      composeTestRule.onNodeWithTag("reading_mode_continue_button").assertIsEnabled().performClick()
      settle()

      assertTrue(hasChosen)
      assertEquals(PdfViewerReadingMode.PAGINATED_HORIZONTAL, persistedMode)
      composeTestRule.onNodeWithTag("reading_mode_selection_dialog").assertDoesNotExist()
      composeTestRule.onNodeWithTag("viewer_page_viewport").assertIsDisplayed()
    } finally {
      pdfFile.delete()
    }
  }

  @Test
  fun `reading mode settings section updates preference, skips first-time dialog, and live-syncs open reader`() {
    val pdfFile = createMultiPagePdf(File(context.cacheDir, "settings_live_sync.pdf"), pages = 6)
    val db =
      Room.inMemoryDatabaseBuilder(context, PocketPdfDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    try {
      val pdfEngine = PdfEngine(context)
      val repo = PdfRepository(db.managedPdfDao(), pdfEngine)
      val rewardRepo = RewardRepository(db.rewardDao())
      val consentManager = ConsentManager(context)
      val adManager = RewardedAdManager.getInstance(context) { false }
      val vm =
        PocketPdfViewModel(
          appContext = context,
          pdfRepository = repo,
          pdfEngine = pdfEngine,
          rewardRepository = rewardRepo,
          consentManager = consentManager,
          rewardedAdManager = adManager,
        )
      val entity =
        ManagedPdfEntity(
          id = 506L,
          displayName = "SettingsSync.pdf",
          filePath = pdfFile.absolutePath,
          pageCount = 6,
          fileSizeBytes = pdfFile.length(),
        )
      val bitmap = Bitmap.createBitmap(595, 842, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.WHITE) }

      var showSettings by mutableStateOf(true)
      var modeState by mutableStateOf(vm.pdfReadingMode.value)
      var hasChosenState by mutableStateOf(vm.hasChosenReadingMode.value)

      composeTestRule.setContent {
        PocketPdfTheme {
          if (showSettings) {
            SettingsAndLanguageDialog(
              isOnline = true,
              onSelectLanguage = {},
              readingMode = modeState,
              onSelectReadingMode = { next ->
                vm.setPdfReadingMode(next)
                modeState = vm.pdfReadingMode.value
                hasChosenState = vm.hasChosenReadingMode.value
              },
              onOpenPrivacy = {},
              onOpenRewardCenter = {},
              onDismiss = { showSettings = false },
            )
          } else {
            PdfViewerScreen(
              pdf = entity,
              renderVersion = 1L,
              initialReadingMode = modeState,
              syncedReadingMode = modeState,
              requiresFirstTimeReadingModeSelection = !hasChosenState,
              initialPageIndex = 2,
              onBack = {},
              onReadingModeChanged = { next ->
                vm.setPdfReadingMode(next)
                modeState = vm.pdfReadingMode.value
                hasChosenState = vm.hasChosenReadingMode.value
              },
              onRenderPage = { _, _ -> bitmap },
              onCheckEncrypted = { false },
              onPrintPdf = {},
              onExportPdf = { _, _ -> },
              onOpenEditor = {},
            )
          }
        }
      }

      settle()

      // Verify Settings shows Reading Mode Settings section and switches mode immediately
      composeTestRule.onNodeWithTag("settings_reading_mode_section").performScrollTo().assertIsDisplayed()
      composeTestRule.onNodeWithTag("settings_reading_mode_current").assertIsDisplayed()
      composeTestRule.onNodeWithTag("settings_reading_mode_horizontal").assertIsSelected()
      composeTestRule.onNodeWithTag("settings_reading_mode_vertical").performScrollTo().performClick()
      settle()

      assertEquals(PdfViewerReadingMode.CONTINUOUS_VERTICAL, vm.pdfReadingMode.value)
      assertTrue(vm.hasChosenReadingMode.value)
      composeTestRule.onNodeWithTag("settings_reading_mode_vertical").assertIsSelected()

      // Dismiss settings -> open PDF opens directly in Vertical Scroll at page 3 with NO first-time dialog and NO persistent top bar
      showSettings = false
      settle()
      composeTestRule.onNodeWithTag("reading_mode_selection_dialog").assertDoesNotExist()
      composeTestRule.onNodeWithTag("viewer_reading_mode_selector").assertDoesNotExist()
      composeTestRule.onNodeWithTag("viewer_vertical_viewport").assertIsDisplayed()
      composeTestRule.onNodeWithTag("viewer_vertical_page_2").assertIsDisplayed()

      // Simulate external Settings update while viewer stays mounted -> syncs immediately while keeping page 3
      vm.setPdfReadingMode(PdfViewerReadingMode.PAGINATED_HORIZONTAL)
      modeState = vm.pdfReadingMode.value
      settle()
      composeTestRule.onNodeWithTag("viewer_page_viewport").assertIsDisplayed()
      composeTestRule.onNodeWithText("3/6").assertIsDisplayed()
    } finally {
      db.close()
      pdfFile.delete()
    }
  }
}
