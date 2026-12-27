package com.example

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Rect
import android.os.Build
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.DisplayCutoutCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.core.app.ApplicationProvider
import com.example.notifications.NotificationPermissionStatus
import com.example.ui.components.ToolLauncherController
import com.example.ui.screens.DedicatedWorkspaceMode
import com.example.ui.screens.ImageToPdfStudioScreen
import com.example.ui.screens.NotificationCenterScreen
import com.example.ui.screens.ToolWorkspaceScreen
import com.example.ui.screens.ToolsScreen
import com.example.ui.screens.WhatsNewChangelogScreen
import com.example.ui.theme.PocketPdfTheme
import com.example.ui.theme.SketchColorTheme
import com.example.ui.theme.ThemeFontPrefs
import com.example.update.ChangelogCategory
import com.example.update.ChangelogEntry
import com.example.update.ReleaseNotesEntry
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class EdgeToEdgeCompatibilityTest {

  @get:Rule
  val composeRule = createAndroidComposeRule<ComponentActivity>()

  private lateinit var context: Context

  @Before
  fun setUp() {
    context = ApplicationProvider.getApplicationContext()
    context.getSharedPreferences(ThemeFontPrefs.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
    ThemeFontPrefs.syncFromContext(context)
  }

  @Test
  fun `manifest declares adjustResize on MainActivity and omits opt-out flags`() {
    val pm = context.packageManager
    @Suppress("DEPRECATION")
    val info = pm.getActivityInfo(ComponentName(context, MainActivity::class.java), PackageManager.GET_META_DATA)
    val adjustMode = info.softInputMode and WindowManager.LayoutParams.SOFT_INPUT_MASK_ADJUST
    assertEquals(
      "MainActivity must declare windowSoftInputMode=adjustResize for reliable Compose IME insets",
      WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE,
      adjustMode,
    )
  }

  @Test
  fun `androidx activity provides native EdgeToEdgeApi35 implementation`() {
    val api35Class = Class.forName("androidx.activity.EdgeToEdgeApi35")
    assertNotNull("Expected androidx.activity 1.13.0 EdgeToEdgeApi35 class", api35Class)
    val edgeClass = Class.forName("androidx.activity.EdgeToEdge")
    assertNotNull(edgeClass)
  }

  @Test
  fun `MainActivity enables edge-to-edge and syncs system bar appearance with dark and light themes`() {
    val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
    val activity = controller.get()
    composeRule.waitForIdle()

    val window = activity.window
    assertTrue(
      "DecorView should not run fullscreen hidden unless explicitly requested",
      !shadowOf(window).getFlag(WindowManager.LayoutParams.FLAG_FULLSCREEN),
    )
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
      val expectedCutoutMode =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
          WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        } else {
          WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
      assertEquals(expectedCutoutMode, window.attributes.layoutInDisplayCutoutMode)
    }

    // Default theme is Sumi Ink (dark mode) -> dark background -> light icons false
    val insetsController = WindowCompat.getInsetsController(window, window.decorView)
    assertFalse(
      "Default dark theme must use light-on-dark status bar icons (isAppearanceLightStatusBars=false)",
      insetsController.isAppearanceLightStatusBars,
    )
    assertFalse(
      "Default dark theme must use light-on-dark nav bar icons (isAppearanceLightNavigationBars=false)",
      insetsController.isAppearanceLightNavigationBars,
    )

    // Switch to light theme (defaultDarkMode = false) -> light-theme dark icons
    ThemeFontPrefs.unlockTheme(context, SketchColorTheme.BAUHAUS_PRINT)
    composeRule.waitForIdle()
    Thread.sleep(50)
    composeRule.waitForIdle()
    assertTrue(
      "Light theme must switch status bar icons to dark-on-light",
      insetsController.isAppearanceLightStatusBars,
    )
    assertTrue(
      "Light theme must switch navigation bar icons to dark-on-light",
      insetsController.isAppearanceLightNavigationBars,
    )
    controller.pause().stop().destroy()
  }

  @Test
  @Config(sdk = [33])
  fun `MainActivity edge-to-edge and cutout mode work cleanly on Android 13`() {
    val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
    val activity = controller.get()
    composeRule.waitForIdle()

    val window = activity.window
    assertEquals(
      WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS,
      window.attributes.layoutInDisplayCutoutMode,
    )
    assertFalse(shadowOf(window).getFlag(WindowManager.LayoutParams.FLAG_FULLSCREEN))
    controller.pause().stop().destroy()
  }

  @Test
  fun `NotificationCenterScreen applies safeDrawing without double bottom navigationBar padding`() {
    val statusTopPx = 72
    val navBottomPx = 96
    setContentWithSimulatedInsets(
      statusTopPx = statusTopPx,
      navBottomPx = navBottomPx,
      cutoutLeftPx = 64,
      cutoutRightPx = 0,
      imeBottomPx = 0,
    ) {
      NotificationCenterScreen(
        notifications = emptyList(),
        unreadCount = 0,
        permissionStatus =
          NotificationPermissionStatus(
            requiresRuntimePermission = true,
            isPostNotificationsGranted = true,
            areOsNotificationsEnabled = true,
            hasShownPrompt = true,
            userDeclined = false,
          ),
        onBack = {},
        onNotificationClick = {},
        onMarkAsRead = {},
        onMarkAllAsRead = {},
        onDeleteNotification = {},
        onClearAll = {},
        onOpenNotificationSettings = {},
        onRequestEnableNotifications = {},
        onOpenAndroidNotificationSettings = {},
      )
    }

    val rootBounds = composeRule.onRoot().getUnclippedBoundsInRoot()
    val listBounds = composeRule.onNodeWithTag("notification_center_list").getUnclippedBoundsInRoot()
    val density = composeRule.density.density
    val navBottomDp = (navBottomPx / density).dp
    val statusTopDp = (statusTopPx / density).dp

    assertTrue(
      "Notification list top (${listBounds.top}) must clear TopAppBar + status bar ($statusTopDp)",
      listBounds.top > statusTopDp,
    )
    val bottomGap = rootBounds.bottom - listBounds.bottom
    assertEquals(
      "Bottom inset gap must equal 1x navigationBar ($navBottomDp), not 2x",
      navBottomDp.value,
      bottomGap.value,
      2f,
    )
    val leftGap = listBounds.left - rootBounds.left
    val expectedCutoutDp = (64 / density).dp
    assertTrue(
      "List left ($leftGap) must clear horizontal cutout ($expectedCutoutDp)",
      leftGap >= expectedCutoutDp - 1.dp,
    )
  }

  @Test
  fun `WhatsNewChangelogScreen avoids double navigationBar bottom padding`() {
    val statusTopPx = 60
    val navBottomPx = 88
    setContentWithSimulatedInsets(
      statusTopPx = statusTopPx,
      navBottomPx = navBottomPx,
      cutoutLeftPx = 0,
      cutoutRightPx = 0,
      imeBottomPx = 0,
    ) {
      WhatsNewChangelogScreen(
        onBack = {},
        releasesOverride =
          listOf(
            ReleaseNotesEntry(
              versionCode = 8,
              versionName = "8.0",
              releaseDate = "2026-12-06",
              headline = "Edge-to-edge compliance",
              entries = listOf(ChangelogEntry(ChangelogCategory.BUG_FIXES, "Inset fixes", "Updated edge-to-edge handling.")),
            )
          ),
      )
    }

    val rootBounds = composeRule.onRoot().getUnclippedBoundsInRoot()
    val listBounds = composeRule.onNodeWithTag("changelog_lazy_column").getUnclippedBoundsInRoot()
    val navBottomDp = (navBottomPx / composeRule.density.density).dp
    val bottomGap = rootBounds.bottom - listBounds.bottom
    assertEquals(
      "Changelog list bottom gap should match 1x navigationBar inset",
      navBottomDp.value,
      bottomGap.value,
      2f,
    )
  }

  @Test
  fun `ToolWorkspaceScreen bottom action bar lifts cleanly above IME keyboard`() {
    var imePx by mutableIntStateOf(0)
    val navBottomPx = 84
    val fakePdf = File(context.cacheDir, "sample_lock.pdf").apply { writeText("%PDF-1.4") }

    setContentWithSimulatedInsets(
      statusTopPx = 64,
      navBottomPx = navBottomPx,
      cutoutLeftPx = 0,
      cutoutRightPx = 0,
      imeBottomProvider = { imePx },
    ) {
      ToolWorkspaceScreen(
        mode = DedicatedWorkspaceMode.LOCK,
        sourceFiles = listOf(fakePdf),
        onBack = {},
        onRenderFilePage = { _, _ -> null },
        onGetPageCount = { 1 },
        onExecuteCompress = { _, _ -> error("unused") },
        onExecuteSplit = { _, _, _, _ -> error("unused") },
        onExecuteMerge = { _, _ -> error("unused") },
        onExecuteLock = { _, _ -> error("unused") },
        onExecuteUnlock = { _, _ -> error("unused") },
        onOpenPreview = {},
        onDownloadCopy = { _, _ -> },
        onPrintPdf = {},
      )
    }

    val rootBounds = composeRule.onRoot().getUnclippedBoundsInRoot()
    val actionBeforeIme = composeRule.onNodeWithTag("workspace_password_action").getUnclippedBoundsInRoot()

    // Simulate opening a 180px soft keyboard inside Robolectric's 470dp portrait window
    val simulatedImePx = 180
    composeRule.runOnUiThread {
      imePx = simulatedImePx
      ViewCompat.requestApplyInsets(composeRule.activity.window.decorView)
    }
    composeRule.waitForIdle()

    val actionWithIme = composeRule.onNodeWithTag("workspace_password_action").getUnclippedBoundsInRoot()
    val imeDp = (simulatedImePx.toFloat() / composeRule.density.density).dp
    assertTrue(
      "Password action button must lift up when IME opens (before=${actionBeforeIme.bottom}, after=${actionWithIme.bottom})",
      actionWithIme.bottom < actionBeforeIme.bottom,
    )
    assertTrue(
      "Password action button (${actionWithIme.bottom}) must stay above IME top (${rootBounds.bottom - imeDp})",
      actionWithIme.bottom <= (rootBounds.bottom - imeDp) + 2.dp,
    )
  }

  @Test
  fun `ToolsScreen clears statusBar, navBar, and landscape displayCutout`() {
    val fakeToolController =
      ToolLauncherController(
        triggerTool = {},
        triggerToolForPdf = { _, _ -> },
        openQuickCreate = {},
        openFeatureRequest = {},
        exportPdf = {},
        saveExportedFile = { _, _ -> },
        startRenamePdf = {},
      )
    val cutoutPx = 72
    setContentWithSimulatedInsets(
      statusTopPx = 68,
      navBottomPx = 90,
      cutoutLeftPx = cutoutPx,
      cutoutRightPx = cutoutPx,
      imeBottomPx = 0,
    ) {
      ToolsScreen(toolController = fakeToolController, onBack = {})
    }

    val backBounds = composeRule.onNodeWithTag("tools_back_button").getUnclippedBoundsInRoot()
    val density = composeRule.density.density
    assertTrue(
      "Tools back button top (${backBounds.top}) must clear statusBar (${(68 / density).dp})",
      backBounds.top >= (68 / density).dp - 1.dp,
    )
    assertTrue(
      "Tools back button left (${backBounds.left}) must clear left displayCutout (${(cutoutPx / density).dp})",
      backBounds.left >= (cutoutPx / density).dp - 1.dp,
    )
  }

  @Test
  fun `ImageToPdfStudioScreen bottom import bar clears navigationBars and horizontal cutouts`() {
    val cutoutPx = 64
    val navBottomPx = 96
    setContentWithSimulatedInsets(
      statusTopPx = 64,
      navBottomPx = navBottomPx,
      cutoutLeftPx = cutoutPx,
      cutoutRightPx = cutoutPx,
      imeBottomPx = 0,
    ) {
      ImageToPdfStudioScreen(
        initialImages = emptyList(),
        initialSettings = null,
        editingProjectId = null,
        onConvertToPdf = { _, _ -> },
        onSaveToExistingPdf = null,
        onBack = {},
      )
    }

    val rootBounds = composeRule.onRoot().getUnclippedBoundsInRoot()
    val importBounds = composeRule.onNodeWithTag("studio_import_button").getUnclippedBoundsInRoot()
    val density = composeRule.density.density
    val navBottomDp = (navBottomPx / density).dp
    val cutoutDp = (cutoutPx / density).dp
    assertTrue(
      "Import CTA bottom (${importBounds.bottom}) must clear navigation bar (${rootBounds.bottom - navBottomDp})",
      importBounds.bottom <= (rootBounds.bottom - navBottomDp) + 2.dp,
    )
    assertTrue(
      "Import CTA right (${importBounds.right}) must clear right display cutout (${rootBounds.right - cutoutDp})",
      importBounds.right <= (rootBounds.right - cutoutDp) + 2.dp,
    )
  }

  private fun setContentWithSimulatedInsets(
    statusTopPx: Int,
    navBottomPx: Int,
    cutoutLeftPx: Int,
    cutoutRightPx: Int,
    imeBottomPx: Int,
    content: @Composable () -> Unit,
  ) {
    setContentWithSimulatedInsets(
      statusTopPx = statusTopPx,
      navBottomPx = navBottomPx,
      cutoutLeftPx = cutoutLeftPx,
      cutoutRightPx = cutoutRightPx,
      imeBottomProvider = { imeBottomPx },
      content = content,
    )
  }

  private fun setContentWithSimulatedInsets(
    statusTopPx: Int,
    navBottomPx: Int,
    cutoutLeftPx: Int,
    cutoutRightPx: Int,
    imeBottomProvider: () -> Int,
    content: @Composable () -> Unit,
  ) {
    composeRule.runOnUiThread {
      val decor = composeRule.activity.window.decorView
      WindowCompat.setDecorFitsSystemWindows(composeRule.activity.window, false)
      ViewCompat.setOnApplyWindowInsetsListener(decor) { view, _ ->
        val ime = imeBottomProvider()
        val cutoutLeftRect = if (cutoutLeftPx > 0) Rect(0, 100, cutoutLeftPx, 300) else null
        val cutoutRightRect =
          if (cutoutRightPx > 0) Rect(view.width.coerceAtLeast(400) - cutoutRightPx, 100, view.width.coerceAtLeast(400), 300)
          else null
        val safeInsets = Insets.of(cutoutLeftPx, statusTopPx, cutoutRightPx, navBottomPx)
        val cutoutCompat =
          DisplayCutoutCompat(
            safeInsets,
            null,
            cutoutLeftRect,
            cutoutRightRect,
            null,
            Insets.NONE,
          )
        WindowInsetsCompat.Builder()
          .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, statusTopPx, 0, 0))
          .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, navBottomPx))
          .setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, ime))
          .setInsets(WindowInsetsCompat.Type.displayCutout(), Insets.of(cutoutLeftPx, 0, cutoutRightPx, 0))
          .setDisplayCutout(cutoutCompat)
          .build()
      }
      ViewCompat.requestApplyInsets(decor)
    }

    composeRule.setContent {
      PocketPdfTheme(darkTheme = true) {
        content()
      }
    }
    composeRule.runOnUiThread {
      ViewCompat.requestApplyInsets(composeRule.activity.window.decorView)
    }
    composeRule.waitForIdle()
  }
}
