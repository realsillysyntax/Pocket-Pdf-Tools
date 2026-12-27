package com.example

import android.Manifest
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.app.ActivityCompat
import androidx.core.content.IntentCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.notifications.NotificationDeepLink
import com.example.notifications.NotificationDestinationType
import com.example.notifications.NotificationIntentContract
import com.example.notifications.NotificationPermissionHelper
import com.example.ui.PocketPdfViewModel
import com.example.ui.ViewerLaunchMode
import com.example.engagement.ActiveEngagementDialog
import com.example.engagement.DefaultPdfHandlerHelper
import com.example.ui.components.AdDisplayResultDialog
import com.example.ui.components.DefaultPdfReaderInvitationDialog
import com.example.ui.components.LoadingScreen
import com.example.ui.components.MinimalProcessingOverlay
import com.example.ui.components.NotificationPermissionExplanationDialog
import com.example.ui.components.NotificationSettingsDialog
import com.example.ui.components.PlayStoreReviewFallbackDialog
import com.example.ui.components.PrivacyDisclosureDialog
import com.example.ui.components.RewardUnlockConfirmationDialog
import com.example.ui.components.SettingsAndLanguageDialog
import com.example.ui.components.SmartReviewInvitationDialog
import com.example.ui.components.StorageAccessPermissionDialog
import com.example.ui.components.SupportWelcomeBackDialog
import com.example.ui.components.ToolResultDialog
import com.example.ui.components.rememberToolLauncherController
import com.example.pdf.PdfPrintHelper
import com.example.update.InAppUpdateUiState
import com.example.update.PlayInAppUpdateManager
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import com.example.document.DocumentFormat
import com.example.ui.screens.AiSmartSignatureScreen
import com.example.ui.screens.FilesScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ImageToPdfStudioScreen
import com.example.ui.screens.NotificationCenterScreen
import com.example.ui.screens.PdfViewerScreen
import com.example.ui.screens.PhotoToTextScreen
import com.example.ui.screens.RewardsCenterScreen
import com.example.ui.screens.ThemeStudioScreen
import com.example.ui.screens.ToolWorkspaceScreen
import com.example.ui.screens.ToolsScreen
import com.example.ui.screens.WhatsNewChangelogScreen
import com.example.ui.screens.about.AboutCreditsPageType
import com.example.ui.screens.about.AboutCreditsScreen
import com.example.ui.screens.bookmaker.BookMakerStudioFlow
import com.example.ui.screens.document.UniversalDocumentViewerScreen
import com.example.ui.screens.editpdf.EditPdfViewModel
import com.example.ui.screens.editpdf.EditPdfWorkspaceScreen
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalPocketThemeIdentity
import com.example.ui.theme.PocketBounceIconButton
import com.example.ui.theme.PocketMotionSpecs
import com.example.ui.theme.PocketPdfTheme
import com.example.ui.theme.SketchDivider
import com.example.ui.theme.ThemeApplyEffectOverlay
import com.example.ui.theme.ThemeCardBorderMode
import com.example.ui.theme.buildChamferedPath
import com.example.ui.theme.buildSketchRectPath
import com.example.ui.theme.pocketPressScale
import com.example.ui.theme.pocketThemedBackground
import com.example.ui.theme.rememberPrefersReducedMotion
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable

@Serializable data object HomeRoute

@Serializable data object FilesRoute

@Serializable data object ToolsRoute

@Serializable data object RewardCenterRoute

@Serializable
data class ImageToPdfRoute(
  val projectId: String? = null,
)

@Serializable data object ToolWorkspaceRoute

@Serializable data object PhotoToTextRoute

@Serializable
data class AiSmartSignatureRoute(
  val pdfId: Long,
  val pageIndex: Int = 0,
)

@Serializable
data class PdfViewerRoute(
  val pdfId: Long,
  val launchMode: String = ViewerLaunchMode.VIEW.name,
  val initialPageIndex: Int = 0,
  val initialScrollOffset: Int = 0,
  val initialReadingMode: String? = null,
  val initialIsMobileView: Boolean = false,
)

@Serializable
data class UniversalDocRoute(
  val docId: Long,
)

@Serializable
data class EditPdfRoute(
  val sourceUriString: String? = null,
  val managedPdfId: Long? = null,
  val initialPageIndex: Int = 0,
  val hasExplicitInitialPage: Boolean = false,
  val returnViewerScrollOffset: Int = 0,
  val returnViewerReadingMode: String? = null,
  val returnViewerIsMobileView: Boolean = false,
)

@Serializable data object BookMakerRoute

@Serializable data object ThemeStudioRoute

@Serializable data object NotificationCenterRoute

@Serializable
data class WhatsNewRoute(
  val targetVersionCode: Int? = null,
)

@Serializable
data class AboutCreditsRoute(
  val pageType: String = AboutCreditsPageType.ABOUT.name,
)

@Serializable data object AccountCloudBackupRoute

class MainActivity : ComponentActivity() {
  private val viewModel: PocketPdfViewModel by viewModels {
    PocketPdfViewModel.Factory(application as PocketPdfApplication)
  }

  private lateinit var playUpdateManager: PlayInAppUpdateManager
  private lateinit var inAppUpdateLauncher: ActivityResultLauncher<IntentSenderRequest>
  private lateinit var notificationPermissionLauncher: ActivityResultLauncher<String>
  private lateinit var storageTreePermissionLauncher: ActivityResultLauncher<Uri?>
  private lateinit var defaultPdfSelectionLauncher: ActivityResultLauncher<Intent>
  private val _pendingNotificationDeepLink = MutableStateFlow<NotificationDeepLink?>(null)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    configureAppCheck(this, intent)
    enableEdgeToEdge()

    val app = application as PocketPdfApplication
    playUpdateManager = PlayInAppUpdateManager(this, notificationManager = app.notificationManager)
    inAppUpdateLauncher =
      registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        playUpdateManager.onActivityUpdateResult(result.resultCode)
      }
    notificationPermissionLauncher =
      registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        viewModel.onSystemNotificationPermissionResult(
          granted = granted,
          shouldShowRationale = shouldShowNotificationPermissionRationale(),
        )
      }
    storageTreePermissionLauncher =
      registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { treeUri ->
        viewModel.onStorageTreePermissionResult(treeUri)
      }
    defaultPdfSelectionLauncher =
      registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        viewModel.onDefaultPdfSelectionFlowReturned()
      }

    viewModel.onHostCreated(
      isInitialCreation = (savedInstanceState == null),
      hasIncomingExternalDocument = hasExternalDocumentIntent(intent),
    )

    lifecycle.addObserver(app.rewardedAdManager)

    // Defer UMP consent, Mobile Ads init, and Play In-App Updates check until after the first
    // frame is posted so initial composition / startup never contends with network or Binder work.
    window.decorView.post {
      if (!isFinishing && !isDestroyed) {
        viewModel.initializeConsentAndAds(this)
        playUpdateManager.checkForUpdates(activityResultLauncher = inAppUpdateLauncher)
      }
    }

    // Handle PDF opened from Android File Manager, Downloads, Email, Browser, or Share sheet
    handleIncomingPdfIntent(intent)
    handleNotificationDeepLinkIntent(intent)

    setContent {
      val darkOverride by viewModel.isDarkModeOverride.collectAsStateWithLifecycle()
      val currentLanguage by viewModel.currentLanguage.collectAsStateWithLifecycle()
      val activeTheme by viewModel.activeTheme.collectAsStateWithLifecycle()
      val activeCustomTheme by viewModel.activeCustomTheme.collectAsStateWithLifecycle()
      val backgroundConfig by viewModel.backgroundConfig.collectAsStateWithLifecycle()
      val activeFont by viewModel.activeFont.collectAsStateWithLifecycle()
      val isInitialLoading by viewModel.isInitialLoading.collectAsStateWithLifecycle()
      val isDarkTheme = darkOverride ?: (activeCustomTheme?.isDark ?: activeTheme.defaultDarkMode)

      // Keep system status/navigation bar contrast and transparency synced with Pocket PDF's
      // active dark/light theme across Android 15+ edge-to-edge and legacy versions.
      DisposableEffect(isDarkTheme) {
        enableEdgeToEdge(
          statusBarStyle =
            SystemBarStyle.auto(
              lightScrim = AndroidColor.TRANSPARENT,
              darkScrim = AndroidColor.TRANSPARENT,
            ) { isDarkTheme },
          navigationBarStyle =
            SystemBarStyle.auto(
              lightScrim = AndroidColor.TRANSPARENT,
              darkScrim = AndroidColor.TRANSPARENT,
            ) { isDarkTheme },
        )
        onDispose {}
      }

      PocketPdfTheme(
        darkTheme = isDarkTheme,
        language = currentLanguage,
        colorTheme = activeTheme,
        fontStyle = activeFont,
        customTheme = activeCustomTheme,
        backgroundConfig = backgroundConfig,
      ) {
        val strings = LocalAppStrings.current
        val reducedMotion = rememberPrefersReducedMotion()
        Crossfade(
          targetState = isInitialLoading,
          animationSpec = tween(durationMillis = PocketMotionSpecs.duration(260, reducedMotion)),
          label = "startup_loading_crossfade",
        ) { loading ->
          if (loading) {
            LoadingScreen(
              message = strings.loadingWorkspace,
              subtitle = strings.loadingSubtitle,
            )
          } else {
            PocketPdfRootApp(
              activity = this,
              viewModel = viewModel,
              isDarkTheme = isDarkTheme,
              playUpdateManager = playUpdateManager,
              inAppUpdateLauncher = inAppUpdateLauncher,
              pendingNotificationDeepLinkFlow = _pendingNotificationDeepLink.asStateFlow(),
              onConsumePendingDeepLink = { _pendingNotificationDeepLink.value = null },
              onRequestSystemNotificationPermission = ::requestSystemPostNotificationsPermission,
              onRequestSystemStorageAccess = ::requestSystemStorageAccessPermission,
              onRequestDefaultPdfReader = ::launchDefaultPdfReaderSelection,
            )
          }
        }
      }
    }
  }

  override fun onResume() {
    super.onResume()
    if (::playUpdateManager.isInitialized && ::inAppUpdateLauncher.isInitialized) {
      playUpdateManager.resumeInProgressIfNeeded(inAppUpdateLauncher)
    }
    viewModel.onHostResumed(shouldShowRationale = shouldShowNotificationPermissionRationale())
  }

  override fun onDestroy() {
    if (::playUpdateManager.isInitialized) {
      playUpdateManager.release()
    }
    super.onDestroy()
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    handleIncomingPdfIntent(intent)
    handleNotificationDeepLinkIntent(intent)
  }

  private fun handleNotificationDeepLinkIntent(intent: Intent?) {
    val parsed = NotificationIntentContract.parseIntent(intent, this) ?: return
    _pendingNotificationDeepLink.value = parsed
    NotificationIntentContract.clearExtras(intent)
  }

  private fun shouldShowNotificationPermissionRationale(): Boolean =
    NotificationPermissionHelper.requiresRuntimePermission() &&
      ActivityCompat.shouldShowRequestPermissionRationale(
        this,
        Manifest.permission.POST_NOTIFICATIONS,
      )

  private fun requestSystemPostNotificationsPermission() {
    val shouldShowRationale = shouldShowNotificationPermissionRationale()
    val status = viewModel.refreshNotificationPermissionStatus(shouldShowRationale)
    if (status.canPostSystemNotifications) {
      // Already granted — preserve existing grant without re-prompting.
      viewModel.dismissNotificationPermissionPrompt(userDeclined = false)
      viewModel.onHostResumed(shouldShowRationale)
      return
    }
    if (!status.requiresRuntimePermission) {
      // Android 12 and older do not use the runtime POST_NOTIFICATIONS permission.
      return
    }
    if (status.isPermanentlyDenied) {
      // System dialog can no longer be shown; UI reflects disabled state with Open Settings button
      // without repeatedly launching dialogs or automatically opening Android Settings.
      return
    }
    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
  }

  private fun requestSystemStorageAccessPermission() {
    if (viewModel.refreshStorageAccessStatus().hasStoragePermission) {
      // Already exists — preserve existing granted folder permission without overwriting.
      viewModel.requestStorageAccessPromptManually()
      return
    }
    storageTreePermissionLauncher.launch(null)
  }

  private fun launchDefaultPdfReaderSelection(fromInvitationDialog: Boolean) {
    val selectionIntent =
      viewModel.requestDefaultPdfSelectionIntent(fromInvitationDialog = fromInvitationDialog)
        ?: return
    runCatching {
      defaultPdfSelectionLauncher.launch(selectionIntent)
    }.onFailure {
      viewModel.onDefaultPdfSelectionFlowReturned()
    }
  }

  private fun hasExternalDocumentIntent(intent: Intent?): Boolean {
    if (intent == null) return false
    val action = intent.action ?: return false
    if (action != Intent.ACTION_VIEW && action != Intent.ACTION_SEND && action != Intent.ACTION_SEND_MULTIPLE) {
      return false
    }
    val dataUri = intent.data
    if (DefaultPdfHandlerHelper.isInternalDefaultCheckUri(dataUri, packageName, intent)) {
      return false
    }
    return dataUri != null ||
      IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java) != null ||
      !IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java).isNullOrEmpty()
  }

  private fun handleIncomingPdfIntent(intent: Intent?) {
    if (intent == null) return
    val dataUri = intent.data
    if (DefaultPdfHandlerHelper.isInternalDefaultCheckUri(dataUri, packageName, intent)) {
      viewModel.onDefaultPdfSelectionFlowReturned()
      return
    }
    val uris: List<Uri> =
      when (intent.action) {
        Intent.ACTION_VIEW -> listOfNotNull(dataUri)
        Intent.ACTION_SEND ->
          listOfNotNull(IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java))
        Intent.ACTION_SEND_MULTIPLE ->
          IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
            .orEmpty()
            .filterNotNull()
        else -> emptyList()
      }
    if (uris.isNotEmpty()) {
      val safeUris =
        uris.filterNot { uri ->
          com.example.security.UriBoundaryValidator.isPrivateInternalFileUri(this, uri) ||
            com.example.security.UriBoundaryValidator.isOwnFileProviderUri(this, uri)
        }
      if (safeUris.isNotEmpty()) {
        viewModel.openExternalDocumentUris(safeUris)
      } else {
        // Every supplied URI targeted internal app storage or non-exported FileProvider; invoke
        // external rejection path cleanly so no private bytes are read.
        viewModel.rejectBlockedExternalImport()
      }
    }
  }

  companion object {
    private const val TAG = "MainActivity"
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PocketPdfRootApp(
  activity: ComponentActivity,
  viewModel: PocketPdfViewModel,
  isDarkTheme: Boolean,
  playUpdateManager: PlayInAppUpdateManager,
  inAppUpdateLauncher: ActivityResultLauncher<IntentSenderRequest>,
  pendingNotificationDeepLinkFlow: StateFlow<NotificationDeepLink?>,
  onConsumePendingDeepLink: () -> Unit,
  onRequestSystemNotificationPermission: () -> Unit,
  onRequestSystemStorageAccess: () -> Unit,
  onRequestDefaultPdfReader: (Boolean) -> Unit,
) {
  val strings = LocalAppStrings.current
  val navController = rememberNavController()
  val backStackEntry by navController.currentBackStackEntryAsState()
  val currentDest = backStackEntry?.destination
  val lifecycleOwner = LocalLifecycleOwner.current

  val isHomeRoute = currentDest?.hasRoute<HomeRoute>() == true || currentDest == null
  val isFilesRoute = currentDest?.hasRoute<FilesRoute>() == true
  val isRewardRoute = currentDest?.hasRoute<RewardCenterRoute>() == true
  val isPrimaryTabRoute = isHomeRoute || isFilesRoute

  val pdfs by viewModel.pdfs.collectAsStateWithLifecycle()
  val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
  val pendingPostTaskAd by viewModel.pendingPostTaskAd.collectAsStateWithLifecycle()
  val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
  val busyMessage by viewModel.busyMessage.collectAsStateWithLifecycle()
  val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
  val pendingViewerNav by viewModel.pendingViewerNav.collectAsStateWithLifecycle()
  val notifications by viewModel.notifications.collectAsStateWithLifecycle()
  val unreadNotificationCount by viewModel.unreadNotificationCount.collectAsStateWithLifecycle()
  val notificationSettings by viewModel.notificationSettings.collectAsStateWithLifecycle()
  val showNotificationPermissionPrompt by
    viewModel.showNotificationPermissionPrompt.collectAsStateWithLifecycle()
  val storageAccessStatus by viewModel.storageAccessStatus.collectAsStateWithLifecycle()
  val pendingNotificationDeepLink by
    pendingNotificationDeepLinkFlow.collectAsStateWithLifecycle()
  val preferredReadingMode by viewModel.pdfReadingMode.collectAsStateWithLifecycle()
  val hasChosenReadingMode by viewModel.hasChosenReadingMode.collectAsStateWithLifecycle()

  var showSettingsDialog by remember { mutableStateOf(false) }
  var showNotificationSettingsDialog by remember { mutableStateOf(false) }
  val notificationPermissionStatus by
    viewModel.notificationPermissionStatus.collectAsStateWithLifecycle()

  DisposableEffect(lifecycleOwner, activity) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        val rationale =
          NotificationPermissionHelper.requiresRuntimePermission() &&
            ActivityCompat.shouldShowRequestPermissionRationale(
              activity,
              Manifest.permission.POST_NOTIFICATIONS,
            )
        viewModel.onHostResumed(shouldShowRationale = rationale)
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  fun openNotificationDestination(link: NotificationDeepLink) {
    if (link.notificationId > 0L) {
      viewModel.markNotificationRead(link.notificationId)
    }
    when (link.destinationType) {
      NotificationDestinationType.DOCUMENT_VIEWER -> {
        val id = link.pdfId
        if (id != null && id > 0L) {
          navController.navigate(UniversalDocRoute(id)) { launchSingleTop = true }
        } else {
          navController.navigate(FilesRoute) { launchSingleTop = true }
        }
      }
      NotificationDestinationType.PDF_VIEWER -> {
        val id = link.pdfId
        if (id != null && id > 0L) {
          val doc = pdfs.firstOrNull { it.id == id }
          if (doc != null && !DocumentFormat.fromManagedEntity(doc).isPdf) {
            navController.navigate(UniversalDocRoute(id)) { launchSingleTop = true }
          } else {
            navController.navigate(PdfViewerRoute(id, ViewerLaunchMode.VIEW.name)) {
              launchSingleTop = true
            }
          }
        } else {
          navController.navigate(FilesRoute) { launchSingleTop = true }
        }
      }
      NotificationDestinationType.PHOTO_OCR -> {
        navController.navigate(PhotoToTextRoute) { launchSingleTop = true }
      }
      NotificationDestinationType.REWARD_CENTER -> {
        navController.navigate(RewardCenterRoute) { launchSingleTop = true }
      }
      NotificationDestinationType.TOOLS -> {
        navController.navigate(ToolsRoute) { launchSingleTop = true }
      }
      NotificationDestinationType.FILES -> {
        navController.navigate(FilesRoute) { launchSingleTop = true }
      }
      NotificationDestinationType.HOME_UPDATE -> {
        navController.navigate(HomeRoute) {
          popUpTo<HomeRoute> { inclusive = false }
          launchSingleTop = true
        }
        playUpdateManager.checkForUpdates(
          activityResultLauncher = inAppUpdateLauncher,
          forceUserInitiated = true,
        )
      }
      NotificationDestinationType.NOTIFICATION_CENTER -> {
        navController.navigate(NotificationCenterRoute) { launchSingleTop = true }
      }
    }
  }

  val toolController =
    rememberToolLauncherController(
      activity = activity,
      viewModel = viewModel,
      pdfs = pdfs,
      onNavigateToTools = {
        navController.navigate(ToolsRoute) { launchSingleTop = true }
      },
      onOpenViewer = { id, mode ->
        navController.navigate(PdfViewerRoute(id, mode.name)) { launchSingleTop = true }
      },
      onOpenImageToPdfStudio = {
        navController.navigate(ImageToPdfRoute()) { launchSingleTop = true }
      },
      onOpenDirectWorkspace = {
        navController.navigate(ToolWorkspaceRoute) { launchSingleTop = true }
      },
      onOpenPhotoToText = {
        navController.navigate(PhotoToTextRoute) { launchSingleTop = true }
      },
      onOpenEditPdf = { uriStr, pdfId ->
        navController.navigate(EditPdfRoute(sourceUriString = uriStr, managedPdfId = pdfId)) {
          launchSingleTop = true
        }
      },
      onOpenBookMaker = {
        navController.navigate(BookMakerRoute) { launchSingleTop = true }
      },
      onOpenUniversalViewer = { docId ->
        navController.navigate(UniversalDocRoute(docId)) { launchSingleTop = true }
      },
    )

  LaunchedEffect(pendingNotificationDeepLink) {
    val link = pendingNotificationDeepLink ?: return@LaunchedEffect
    onConsumePendingDeepLink()
    openNotificationDestination(link)
  }

  LaunchedEffect(pendingViewerNav) {
    val nav = pendingViewerNav ?: return@LaunchedEffect
    viewModel.consumePendingViewerNav()
    if (nav.isUniversalDocument) {
      navController.navigate(UniversalDocRoute(nav.pdfId)) { launchSingleTop = true }
    } else {
      navController.navigate(PdfViewerRoute(nav.pdfId, nav.mode.name)) { launchSingleTop = true }
    }
  }

  var wasOnlineForConsent by remember { mutableStateOf(isOnline) }
  LaunchedEffect(isOnline) {
    if (!wasOnlineForConsent && isOnline && !viewModel.consentState.value.canRequestAds) {
      viewModel.initializeConsentAndAds(activity)
    }
    wasOnlineForConsent = isOnline
  }

  // Voluntary rewarded ads only: never trigger automatic or forced post-task ads.
  LaunchedEffect(pendingPostTaskAd) {
    if (pendingPostTaskAd != null) {
      viewModel.consumePendingPostTaskAd()
    }
  }

  val snackbarHostState = remember { SnackbarHostState() }
  LaunchedEffect(statusBanner) {
    val msg = statusBanner ?: return@LaunchedEffect
    snackbarHostState.showSnackbar(msg)
    viewModel.clearStatusBanner()
  }

  val rootIdentity = LocalPocketThemeIdentity.current

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useNavRail = maxWidth >= 600.dp
    // Only top-level tabs and RewardsCenter use the root Scaffold chrome; sub-screens manage their
    // own Scaffold/WindowInsets so top bars, bottom toolbars, and fullscreen canvases draw edge-to-edge.
    val ownsChromeInRoot = isPrimaryTabRoute || isRewardRoute

    Scaffold(
      modifier = Modifier.fillMaxSize(),
      contentWindowInsets = if (ownsChromeInRoot) WindowInsets.safeDrawing else WindowInsets(0, 0, 0, 0),
      snackbarHost = {
        SnackbarHost(
          hostState = snackbarHostState,
          modifier =
            if (!ownsChromeInRoot) {
              Modifier.windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
              )
            } else {
              Modifier
            },
        )
      },
      topBar = {
        if (isRewardRoute) {
          Column {
            TopAppBar(
              windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top),
              colors =
                TopAppBarDefaults.topAppBarColors(
                  containerColor = MaterialTheme.colorScheme.surface,
                ),
              navigationIcon = {
                PocketBounceIconButton(onClick = { navController.popBackStack() }) {
                  Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
              },
              title = {
                Text(
                  text = "Rewards Center",
                  style = MaterialTheme.typography.titleLarge,
                  fontWeight = FontWeight.Bold,
                )
              },
            )
            SketchDivider(seed = 5)
          }
        }
      },
      bottomBar = {
        if (isPrimaryTabRoute && !useNavRail) {
          PocketPdfBottomBar(
            isHomeSelected = isHomeRoute,
            isFilesSelected = isFilesRoute,
            homeLabel = strings.home,
            filesLabel = strings.files,
            onSelectHome = {
              navController.navigate(HomeRoute) {
                popUpTo<HomeRoute> { saveState = true }
                launchSingleTop = true
                restoreState = true
              }
            },
            onSelectFiles = {
              navController.navigate(FilesRoute) {
                popUpTo<HomeRoute> { saveState = true }
                launchSingleTop = true
                restoreState = true
              }
            },
            onCenterAddClick = toolController.openQuickCreate,
          )
        }
      },
    ) { innerPadding ->
      Box(
        modifier =
          Modifier.fillMaxSize()
            .pocketThemedBackground()
            .let { mod ->
              if (ownsChromeInRoot) mod.padding(innerPadding).consumeWindowInsets(innerPadding)
              else mod
            }
      ) {
        Row(modifier = Modifier.fillMaxSize()) {
          if (isPrimaryTabRoute && useNavRail) {
            NavigationRail(
              containerColor = MaterialTheme.colorScheme.surface,
              windowInsets = WindowInsets(0, 0, 0, 0),
            ) {
              NavigationRailItem(
                selected = isHomeRoute,
                onClick = {
                  navController.navigate(HomeRoute) {
                    popUpTo<HomeRoute> { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                  }
                },
                icon = {
                  Icon(
                    if (isHomeRoute) Icons.Rounded.Home else Icons.Outlined.Home,
                    contentDescription = strings.home,
                  )
                },
                label = { Text(strings.home) },
              )
              NavigationRailItem(
                selected = false,
                onClick = toolController.openQuickCreate,
                icon = { Icon(Icons.Rounded.Add, contentDescription = strings.createPdf) },
                label = { Text(strings.createPdf) },
              )
              NavigationRailItem(
                selected = isFilesRoute,
                onClick = {
                  navController.navigate(FilesRoute) {
                    popUpTo<HomeRoute> { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                  }
                },
                icon = {
                  Icon(
                    if (isFilesRoute) Icons.Rounded.Folder else Icons.Outlined.Folder,
                    contentDescription = strings.files,
                  )
                },
                label = { Text(strings.files) },
              )
              NavigationRailItem(
                selected = false,
                onClick = { navController.navigate(ToolsRoute) { launchSingleTop = true } },
                icon = { Icon(Icons.Rounded.GridView, contentDescription = strings.tools) },
                label = { Text(strings.tools) },
              )
            }
          }

          Box(modifier = Modifier.weight(1f).fillMaxSize()) {
            val reducedMotion = rememberPrefersReducedMotion()
            val motionProfile = rootIdentity.motionProfile
            NavHost(
              navController = navController,
              startDestination = HomeRoute,
              enterTransition = { PocketMotionSpecs.screenForwardEnter(reducedMotion, motionProfile) },
              exitTransition = { PocketMotionSpecs.screenForwardExit(reducedMotion, motionProfile) },
              popEnterTransition = { PocketMotionSpecs.screenPopEnter(reducedMotion, motionProfile) },
              popExitTransition = { PocketMotionSpecs.screenPopExit(reducedMotion, motionProfile) },
            ) {
              composable<HomeRoute> {
                val inAppUpdateState by playUpdateManager.uiState.collectAsStateWithLifecycle()
                val cloudCoordinator =
                  (activity.application as PocketPdfApplication).cloudBackupCoordinator
                val homeCloudAccount by cloudCoordinator.accountState.collectAsStateWithLifecycle()
                val homeCloudSettings by cloudCoordinator.settings.collectAsStateWithLifecycle()
                val homeCloudProgress by cloudCoordinator.progress.collectAsStateWithLifecycle()
                HomeScreen(
                  pdfs = pdfs,
                  isOnline = isOnline,
                  toolController = toolController,
                  renderThumbnail = viewModel::renderThumbnail,
                  checkEncrypted = viewModel::isPdfEncrypted,
                  onOpenPdf = { id ->
                    val doc = pdfs.firstOrNull { it.id == id }
                    if (doc != null && !DocumentFormat.fromManagedEntity(doc).isPdf) {
                      navController.navigate(UniversalDocRoute(id)) { launchSingleTop = true }
                    } else {
                      navController.navigate(PdfViewerRoute(id, ViewerLaunchMode.VIEW.name)) {
                        launchSingleTop = true
                      }
                    }
                  },
                  onOpenSettings = {
                    val rationale =
                      NotificationPermissionHelper.requiresRuntimePermission() &&
                        ActivityCompat.shouldShowRequestPermissionRationale(
                          activity,
                          Manifest.permission.POST_NOTIFICATIONS,
                        )
                    viewModel.refreshNotificationPermissionStatus(rationale)
                    showSettingsDialog = true
                  },
                  onOpenRewards = {
                    navController.navigate(RewardCenterRoute) { launchSingleTop = true }
                  },
                  inAppUpdateState = inAppUpdateState,
                  onStartInAppUpdate = { playUpdateManager.startUpdateFlow(inAppUpdateLauncher) },
                  onDismissOptionalUpdate = { playUpdateManager.dismissOptionalUpdate() },
                  onCompleteFlexibleUpdate = { playUpdateManager.completeFlexibleUpdate() },
                  onRetryUpdateCheck = {
                    playUpdateManager.checkForUpdates(
                      activityResultLauncher = inAppUpdateLauncher,
                      forceUserInitiated = true,
                    )
                  },
                  onMergeSelected = viewModel::mergePdfs,
                  onDeleteSelected = viewModel::deleteSelectedPdfs,
                  onDeletePdf = viewModel::deletePdf,
                  unreadNotificationCount = unreadNotificationCount,
                  onOpenNotifications = {
                    val rationale =
                      NotificationPermissionHelper.requiresRuntimePermission() &&
                        ActivityCompat.shouldShowRequestPermissionRationale(
                          activity,
                          Manifest.permission.POST_NOTIFICATIONS,
                        )
                    viewModel.refreshNotificationPermissionStatus(rationale)
                    navController.navigate(NotificationCenterRoute) { launchSingleTop = true }
                  },
                  onToggleFavorite = viewModel::toggleFavorite,
                  onConvertToPdf = { doc -> viewModel.convertDocumentToPdf(doc, backgroundIfLarge = true) },
                  onViewUpdateChangelog = { ver ->
                    navController.navigate(WhatsNewRoute(targetVersionCode = ver)) {
                      launchSingleTop = true
                    }
                  },
                  cloudAccountState = homeCloudAccount,
                  cloudBackupSettings = homeCloudSettings,
                  cloudBackupProgress = homeCloudProgress,
                  onOpenCloudBackup = {
                    navController.navigate(AccountCloudBackupRoute) { launchSingleTop = true }
                  },
                  onCloudBackupNow = {
                    navController.navigate(AccountCloudBackupRoute) { launchSingleTop = true }
                  },
                  onCloudBackupRestore = {
                    navController.navigate(AccountCloudBackupRoute) { launchSingleTop = true }
                  },
                  onDismissCloudBackupReminder = {
                    cloudCoordinator.preferencesStore.setHomeCardDismissed(true)
                  },
                )
              }

              composable<FilesRoute> {
                FilesScreen(
                  pdfs = pdfs,
                  toolController = toolController,
                  renderThumbnail = viewModel::renderThumbnail,
                  checkEncrypted = viewModel::isPdfEncrypted,
                  onOpenPdf = { id ->
                    val doc = pdfs.firstOrNull { it.id == id }
                    if (doc != null && !DocumentFormat.fromManagedEntity(doc).isPdf) {
                      navController.navigate(UniversalDocRoute(id)) { launchSingleTop = true }
                    } else {
                      navController.navigate(PdfViewerRoute(id, ViewerLaunchMode.VIEW.name)) {
                        launchSingleTop = true
                      }
                    }
                  },
                  onOpenSettings = {
                    val rationale =
                      NotificationPermissionHelper.requiresRuntimePermission() &&
                        ActivityCompat.shouldShowRequestPermissionRationale(
                          activity,
                          Manifest.permission.POST_NOTIFICATIONS,
                        )
                    viewModel.refreshNotificationPermissionStatus(rationale)
                    showSettingsDialog = true
                  },
                  onMergeSelected = viewModel::mergePdfs,
                  onDeleteSelected = viewModel::deleteSelectedPdfs,
                  onDeletePdf = viewModel::deletePdf,
                  unreadNotificationCount = unreadNotificationCount,
                  onOpenNotifications = {
                    val rationale =
                      NotificationPermissionHelper.requiresRuntimePermission() &&
                        ActivityCompat.shouldShowRequestPermissionRationale(
                          activity,
                          Manifest.permission.POST_NOTIFICATIONS,
                        )
                    viewModel.refreshNotificationPermissionStatus(rationale)
                    navController.navigate(NotificationCenterRoute) { launchSingleTop = true }
                  },
                  storageAccessStatus = storageAccessStatus,
                  onRequestStorageAccess = viewModel::requestStorageAccessPromptManually,
                  onSyncConnectedFolder = viewModel::importFromConnectedStorageFolder,
                  onToggleFavorite = viewModel::toggleFavorite,
                  onConvertToPdf = { doc -> viewModel.convertDocumentToPdf(doc, backgroundIfLarge = true) },
                )
              }

              composable<NotificationCenterRoute> {
                NotificationCenterScreen(
                  notifications = notifications,
                  unreadCount = unreadNotificationCount,
                  permissionStatus = notificationPermissionStatus,
                  onBack = { navController.popBackStack() },
                  onNotificationClick = { entity ->
                    openNotificationDestination(
                      NotificationDeepLink(
                        notificationId = entity.id,
                        destinationType = NotificationDestinationType.fromId(entity.destinationType),
                        pdfId = entity.targetPdfId,
                      )
                    )
                  },
                  onMarkAsRead = viewModel::markNotificationRead,
                  onMarkAllAsRead = viewModel::markAllNotificationsRead,
                  onDeleteNotification = viewModel::deleteNotification,
                  onClearAll = viewModel::clearAllNotifications,
                  onOpenNotificationSettings = {
                    val rationale =
                      NotificationPermissionHelper.requiresRuntimePermission() &&
                        ActivityCompat.shouldShowRequestPermissionRationale(
                          activity,
                          Manifest.permission.POST_NOTIFICATIONS,
                        )
                    viewModel.refreshNotificationPermissionStatus(rationale)
                    showNotificationSettingsDialog = true
                  },
                  onRequestEnableNotifications = onRequestSystemNotificationPermission,
                  onOpenAndroidNotificationSettings = viewModel::openAndroidNotificationSettings,
                )
              }

              composable<ToolsRoute> {
                ToolsScreen(
                  toolController = toolController,
                  onBack = { navController.popBackStack() },
                )
              }

              composable<RewardCenterRoute> {
                RewardCenterRouteContent(
                  activity = activity,
                  viewModel = viewModel,
                  isOnline = isOnline,
                  onOpenThemeStudio = {
                    navController.navigate(ThemeStudioRoute) { launchSingleTop = true }
                  },
                )
              }

              composable<ThemeStudioRoute> {
                ThemeStudioRouteContent(
                  viewModel = viewModel,
                  isDarkTheme = isDarkTheme,
                  onBack = { navController.popBackStack() },
                )
              }

              composable<PdfViewerRoute> { entry ->
                val route = entry.toRoute<PdfViewerRoute>()
                val pdf = pdfs.firstOrNull { it.id == route.pdfId }
                val launchMode =
                  runCatching { ViewerLaunchMode.valueOf(route.launchMode) }
                    .getOrDefault(ViewerLaunchMode.VIEW)
                val initialReadingMode =
                  route.initialReadingMode
                    ?.let { raw ->
                      runCatching { com.example.pdf.PdfViewerReadingMode.valueOf(raw) }.getOrNull()
                    }
                    ?: preferredReadingMode
                var linkedImageProject by remember(pdf?.id, pdf?.filePath) {
                  mutableStateOf<com.example.pdf.ImageProjectRecord?>(null)
                }
                LaunchedEffect(pdf?.id, pdf?.filePath, pdf?.modifiedAtMs) {
                  linkedImageProject = pdf?.let { viewModel.getImageProjectForPdf(it) }
                }
                PdfViewerScreen(
                  pdf = pdf,
                  renderVersion = pdf?.modifiedAtMs ?: 0L,
                  initialMode = launchMode,
                  initialReadingMode = initialReadingMode,
                  syncedReadingMode = preferredReadingMode,
                  requiresFirstTimeReadingModeSelection = !hasChosenReadingMode && route.initialReadingMode == null,
                  initialPageIndex = route.initialPageIndex,
                  initialScrollOffset = route.initialScrollOffset,
                  initialIsMobileView = route.initialIsMobileView,
                  hasLinkedImageProject = linkedImageProject != null,
                  onBack = {
                    navController.popBackStack()
                    viewModel.onMeaningfulTaskCompleted()
                  },
                  onReadingModeChanged = viewModel::setPdfReadingMode,
                  onRenderPage = { doc, pageIdx -> viewModel.renderPage(doc, pageIdx) },
                  onCheckEncrypted = viewModel::isPdfEncrypted,
                  onEnsurePdfReadable = viewModel::ensurePdfReadable,
                  onPrintPdf = { doc -> viewModel.printPdf(activity, doc) },
                  onExportPdf = viewModel::exportPdfToUri,
                  onOpenEditor = { doc ->
                    navController.navigate(
                      EditPdfRoute(sourceUriString = null, managedPdfId = doc.id)
                    ) { launchSingleTop = true }
                  },
                  onOpenEditorWithPosition = { doc, pageIdx, scrollOff, rMode, mobileView ->
                    navController.navigate(
                      EditPdfRoute(
                        sourceUriString = null,
                        managedPdfId = doc.id,
                        initialPageIndex = pageIdx,
                        hasExplicitInitialPage = true,
                        returnViewerScrollOffset = scrollOff,
                        returnViewerReadingMode = rMode.name,
                        returnViewerIsMobileView = mobileView,
                      )
                    ) { launchSingleTop = true }
                  },
                  onReeditImageProject = { _ ->
                    linkedImageProject?.projectId?.let { pid ->
                      navController.navigate(ImageToPdfRoute(projectId = pid)) {
                        launchSingleTop = true
                      }
                    }
                  },
                  onSearchPdf = viewModel::searchPdf,
                  onUnlockPdf = viewModel::unlockPdf,
                  onAddAnnotation = viewModel::addTextAnnotation,
                  onApplyDoodle = viewModel::applyDoodle,
                  onApplySignature = viewModel::applySignature,
                  onOpenAiSmartSignature = { doc, pageIdx ->
                    navController.navigate(AiSmartSignatureRoute(doc.id, pageIdx)) {
                      launchSingleTop = true
                    }
                  },
                  onRenderCrispPage = { doc, pageIdx, widthPx ->
                    viewModel.renderPage(doc, pageIdx, widthPx)
                  },
                  onApplySignatureAt = { doc, pageIdx, bmp, nx, ny, wf, rot ->
                    viewModel.applySignature(
                      pdf = doc,
                      pageIndex = pageIdx,
                      signatureBitmap = bmp,
                      normX = nx,
                      normY = ny,
                      widthFraction = wf,
                      rotationDegrees = rot,
                    )
                  },
                  onExtractPageAnalysis = viewModel::extractSelectablePageAnalysis,
                  onRecognizeScannedPageWords = viewModel::recognizeScannedPageWords,
                )
              }

              composable<UniversalDocRoute> { entry ->
                val route = entry.toRoute<UniversalDocRoute>()
                val doc = pdfs.firstOrNull { it.id == route.docId }
                UniversalDocumentViewerScreen(
                  document = doc,
                  onBack = {
                    navController.popBackStack()
                    viewModel.onMeaningfulTaskCompleted()
                  },
                  onMarkOpened = viewModel::markDocumentOpened,
                  onDocumentSaved = viewModel::refreshDocumentStats,
                  onConvertToPdf = { target -> viewModel.convertDocumentToPdf(target, backgroundIfLarge = true) },
                  onSaveAsUri = viewModel::saveFileAsToUri,
                  onExportModernCopy = { file, fmt -> viewModel.registerConvertedCopy(file, fmt, openAfter = true) },
                  onOpenImageOcr = { navController.navigate(PhotoToTextRoute) { launchSingleTop = true } },
                )
              }

              composable<AiSmartSignatureRoute> { entry ->
                val route = entry.toRoute<AiSmartSignatureRoute>()
                val pdf = pdfs.firstOrNull { it.id == route.pdfId }
                if (pdf != null) {
                  AiSmartSignatureScreen(
                    pdf = pdf,
                    initialPage = route.pageIndex,
                    isOnline = isOnline,
                    onRenderPage = { doc, pageIdx -> viewModel.renderPage(doc, pageIdx) },
                    onImportSignedPdfCopy = { file ->
                      viewModel.importInternalSignedPdf(file)
                    },
                    onPrintPdf = { file ->
                      PdfPrintHelper.printPdf(activity, file, file.name)
                    },
                    onBack = { navController.popBackStack() },
                  )
                }
              }

              composable<ImageToPdfRoute> { entry ->
                val route = entry.toRoute<ImageToPdfRoute>()
                var loadedProject by remember(route.projectId) {
                  mutableStateOf<com.example.pdf.ImageProjectRecord?>(null)
                }
                var isResolvingProject by remember(route.projectId) {
                  mutableStateOf(route.projectId != null)
                }
                LaunchedEffect(route.projectId) {
                  val pid = route.projectId
                  if (pid != null) {
                    isResolvingProject = true
                    loadedProject = viewModel.getImageProjectById(pid)
                    isResolvingProject = false
                  } else {
                    loadedProject = null
                    isResolvingProject = false
                  }
                }
                if (isResolvingProject) {
                  LoadingScreen(
                    message = "Restoring Image Project",
                    subtitle = "Loading saved pages, crops, and filters…",
                  )
                } else {
                  val rec = loadedProject
                  val targetPdf =
                    rec?.let { r ->
                      pdfs.firstOrNull { it.id == r.managedPdfId || it.filePath == r.pdfFilePath }
                    }
                  ImageToPdfStudioScreen(
                    onBack = { navController.popBackStack() },
                    onConvertToPdf = { items, settings ->
                      viewModel.createAdvancedPdfFromImages(items, settings) {
                        navController.popBackStack()
                      }
                    },
                    initialImages = rec?.let { viewModel.toEditableImages(it) }.orEmpty(),
                    initialSettings = rec?.let { viewModel.toImageToPdfSettings(it) },
                    editingProjectId = rec?.projectId,
                    onSaveToExistingPdf =
                      if (targetPdf != null && rec != null) {
                        { items, settings, pid ->
                          viewModel.createAdvancedPdfFromImages(
                            items = items,
                            settings = settings,
                            existingProjectId = pid,
                            overwriteTargetPdf = targetPdf,
                          ) {
                            navController.popBackStack()
                          }
                        }
                      } else {
                        null
                      },
                  )
                }
              }

              composable<PhotoToTextRoute> {
                PhotoToTextScreen(
                  isOnline = isOnline,
                  onBack = { navController.popBackStack() },
                  onSaveExportedPdfToHistory = { file, fileName ->
                    viewModel.saveExportedPdfToLibrary(file, fileName)
                  },
                  onOcrCompleted = viewModel::notifyExternalOcrComplete,
                  onExportCompleted = viewModel::notifyExternalExportComplete,
                )
              }

              composable<ToolWorkspaceRoute> {
                val session by viewModel.directWorkspaceSession.collectAsStateWithLifecycle()
                val activeSession = session
                if (activeSession != null) {
                  ToolWorkspaceScreen(
                    mode = activeSession.mode,
                    sourceFiles = activeSession.stagedFiles,
                    onBack = {
                      viewModel.clearDirectWorkspaceSession()
                      navController.popBackStack()
                    },
                    onRenderFilePage = viewModel::renderFilePage,
                    onGetPageCount = viewModel::getFilePageCount,
                    onExecuteCompress = viewModel::executeDirectCompress,
                    onExecuteSplit = viewModel::executeDirectSplit,
                    onExecuteMerge = viewModel::executeDirectMerge,
                    onExecuteLock = viewModel::executeDirectLock,
                    onExecuteUnlock = viewModel::executeDirectUnlock,
                    onOpenPreview = { pdfId ->
                      viewModel.clearDirectWorkspaceSession()
                      navController.popBackStack()
                      navController.navigate(PdfViewerRoute(pdfId)) { launchSingleTop = true }
                    },
                    onDownloadCopy = viewModel::exportPdfToUri,
                    onPrintPdf = { doc -> viewModel.printPdf(activity, doc) },
                  )
                }
              }

              composable<EditPdfRoute> { entry ->
                val route = entry.toRoute<EditPdfRoute>()
                val editVm: EditPdfViewModel =
                  viewModel(
                    viewModelStoreOwner = entry,
                    factory = EditPdfViewModel.Factory(activity.application as PocketPdfApplication),
                  )
                EditPdfWorkspaceScreen(
                  viewModel = editVm,
                  sourceUriString = route.sourceUriString,
                  managedPdfId = route.managedPdfId,
                  isOnline = isOnline,
                  initialPageIndex = route.initialPageIndex,
                  hasExplicitInitialPage = route.hasExplicitInitialPage,
                  onSavedToLibrary = { saved ->
                    val returningToSameViewer =
                      route.hasExplicitInitialPage &&
                        saved.id == route.managedPdfId &&
                        navController.previousBackStackEntry?.destination?.hasRoute<PdfViewerRoute>() == true
                    navController.popBackStack()
                    if (!returningToSameViewer) {
                      navController.navigate(
                        PdfViewerRoute(
                          pdfId = saved.id,
                          launchMode = ViewerLaunchMode.VIEW.name,
                          initialPageIndex = if (route.hasExplicitInitialPage) route.initialPageIndex else 0,
                          initialScrollOffset = if (route.hasExplicitInitialPage) route.returnViewerScrollOffset else 0,
                          initialReadingMode = route.returnViewerReadingMode,
                          initialIsMobileView = route.returnViewerIsMobileView,
                        )
                      ) {
                        launchSingleTop = true
                      }
                    }
                    viewModel.onMeaningfulTaskCompleted()
                  },
                  onBack = { navController.popBackStack() },
                )
              }

              composable<BookMakerRoute> {
                BookMakerStudioFlow(
                  onExitBookMaker = { navController.popBackStack() },
                  onOpenPdfViewer = { pdfId ->
                    navController.navigate(PdfViewerRoute(pdfId, ViewerLaunchMode.VIEW.name)) {
                      launchSingleTop = true
                    }
                    viewModel.onMeaningfulTaskCompleted()
                  },
                )
              }

              composable<WhatsNewRoute> { entry ->
                val route = entry.toRoute<WhatsNewRoute>()
                val inAppUpdateState by playUpdateManager.uiState.collectAsStateWithLifecycle()
                WhatsNewChangelogScreen(
                  onBack = { navController.popBackStack() },
                  inAppUpdateState = inAppUpdateState,
                  onStartInAppUpdate = { playUpdateManager.startUpdateFlow(inAppUpdateLauncher) },
                  onCompleteFlexibleUpdate = { playUpdateManager.completeFlexibleUpdate() },
                  onCheckForUpdates = {
                    playUpdateManager.checkForUpdates(
                      activityResultLauncher = inAppUpdateLauncher,
                      forceUserInitiated = true,
                    )
                  },
                  initialVersionCode = route.targetVersionCode,
                )
              }

              composable<AboutCreditsRoute> { entry ->
                val route = entry.toRoute<AboutCreditsRoute>()
                val pageType = AboutCreditsPageType.fromRouteValue(route.pageType)
                AboutCreditsScreen(
                  pageType = pageType,
                  onExit = {
                    if (navController.currentBackStackEntry?.destination?.hasRoute<AboutCreditsRoute>() == true) {
                      navController.popBackStack()
                      showSettingsDialog = true
                    }
                  },
                )
              }

              composable<AccountCloudBackupRoute> {
                val app = activity.application as PocketPdfApplication
                com.example.ui.screens.backup.AccountCloudBackupScreen(
                  coordinator = app.cloudBackupCoordinator,
                  isOnline = isOnline,
                  onBack = {
                    viewModel.refreshPreferencesAfterBackupRestore()
                    navController.popBackStack()
                  },
                )
              }
            }

            androidx.compose.animation.AnimatedVisibility(
              visible = isBusy,
              enter =
                if (reducedMotion) fadeIn(tween(1))
                else fadeIn(tween(160)) + scaleIn(initialScale = 0.96f, animationSpec = tween(180)),
              exit =
                if (reducedMotion) fadeOut(tween(1))
                else fadeOut(tween(140)) + scaleOut(targetScale = 0.96f, animationSpec = tween(140)),
            ) {
              MinimalProcessingOverlay(message = busyMessage)
            }
          }
        }
      }
    }

    ThemeApplyEffectOverlay(
      effectTriggerKey = "${rootIdentity.themeId}_${rootIdentity.isDark}",
      modifier = Modifier.fillMaxSize(),
    )
  }

  MainDialogsHost(
    activity = activity,
    viewModel = viewModel,
    isOnline = isOnline,
    showSettingsDialog = showSettingsDialog,
    onDismissSettings = { showSettingsDialog = false },
    showNotificationSettingsDialog = showNotificationSettingsDialog,
    onDismissNotificationSettings = { showNotificationSettingsDialog = false },
    unreadNotificationCount = unreadNotificationCount,
    notificationSettings = notificationSettings,
    notificationPermissionStatus = notificationPermissionStatus,
    storageAccessStatus = storageAccessStatus,
    onOpenNotificationCenter = {
      navController.navigate(NotificationCenterRoute) { launchSingleTop = true }
    },
    onRequestSystemNotificationPermission = onRequestSystemNotificationPermission,
    onRequestSystemStorageAccess = onRequestSystemStorageAccess,
    onOpenRewardCenter = {
      navController.navigate(RewardCenterRoute) { launchSingleTop = true }
    },
    onCheckForUpdates = {
      playUpdateManager.checkForUpdates(
        activityResultLauncher = inAppUpdateLauncher,
        forceUserInitiated = true,
      )
    },
    onOpenChangelog = {
      navController.navigate(WhatsNewRoute()) { launchSingleTop = true }
    },
    onOpenAbout = {
      navController.navigate(AboutCreditsRoute(AboutCreditsPageType.ABOUT.name)) {
        launchSingleTop = true
      }
    },
    onOpenCredits = {
      navController.navigate(AboutCreditsRoute(AboutCreditsPageType.CREDITS.name)) {
        launchSingleTop = true
      }
    },
    onOpenCloudBackup = {
      navController.navigate(AccountCloudBackupRoute) { launchSingleTop = true }
    },
    isHomeRoute = isHomeRoute,
    onRequestDefaultPdfReader = onRequestDefaultPdfReader,
    onSaveExportedFileCopy = toolController.saveExportedFile,
  )
}

@Composable
private fun RewardCenterRouteContent(
  activity: ComponentActivity,
  viewModel: PocketPdfViewModel,
  isOnline: Boolean,
  onOpenThemeStudio: () -> Unit,
) {
  val balances by viewModel.balances.collectAsStateWithLifecycle()
  val adLoadState by viewModel.adLoadState.collectAsStateWithLifecycle()
  val activeTheme by viewModel.activeTheme.collectAsStateWithLifecycle()
  val unlockedThemes by viewModel.unlockedThemes.collectAsStateWithLifecycle()
  val activeFont by viewModel.activeFont.collectAsStateWithLifecycle()
  val adDisplayState by viewModel.adDisplayState.collectAsStateWithLifecycle()

  LaunchedEffect(Unit) {
    viewModel.onRewardsCenterEntered(activity)
  }

  RewardsCenterScreen(
    balances = balances,
    adLoadState = adLoadState,
    isOnline = isOnline,
    activeTheme = activeTheme,
    unlockedThemes = unlockedThemes,
    activeFont = activeFont,
    onWatchAdForCredits = viewModel::requestEarnCreditsAd,
    onSelectOrUnlockTheme = viewModel::selectOrUnlockTheme,
    onSelectFont = viewModel::selectOrUnlockFont,
    onOpenThemeStudio = onOpenThemeStudio,
    adDisplayState = adDisplayState,
    onRetryAdLoad = { viewModel.retryLoadAd(activity) },
    onSupportPocketPdf = { viewModel.openSupportKori(activity) },
  )
}

@Composable
private fun ThemeStudioRouteContent(
  viewModel: PocketPdfViewModel,
  isDarkTheme: Boolean,
  onBack: () -> Unit,
) {
  val activeTheme by viewModel.activeTheme.collectAsStateWithLifecycle()
  val activeCustomTheme by viewModel.activeCustomTheme.collectAsStateWithLifecycle()
  val savedCustomThemes by viewModel.savedCustomThemes.collectAsStateWithLifecycle()
  val backgroundConfig by viewModel.backgroundConfig.collectAsStateWithLifecycle()
  val themeImportCandidate by viewModel.themeImportCandidate.collectAsStateWithLifecycle()
  val themeImportError by viewModel.themeImportError.collectAsStateWithLifecycle()

  ThemeStudioScreen(
    activeTheme = activeTheme,
    activeCustomTheme = activeCustomTheme,
    savedCustomThemes = savedCustomThemes,
    isDarkTheme = isDarkTheme,
    backgroundConfig = backgroundConfig,
    importCandidate = themeImportCandidate,
    importError = themeImportError,
    onBack = onBack,
    onApplyBuiltInTheme = viewModel::applyBuiltInThemeFromStudio,
    onApplyCustomTheme = viewModel::applyCustomThemeFromStudio,
    onImportCustomThemeUri = viewModel::importCustomThemeFromUri,
    onPreviewSampleCustomTheme = viewModel::previewSampleCustomTheme,
    onConfirmImportCandidate = viewModel::confirmSaveCustomTheme,
    onDismissImportCandidate = viewModel::dismissCustomThemeImport,
    onDeleteCustomTheme = viewModel::deleteCustomTheme,
    onSetWallpaperFromUri = viewModel::setCustomBackgroundImage,
    onClearWallpaperImage = viewModel::clearCustomBackgroundImage,
  )
}

@Composable
private fun MainDialogsHost(
  activity: ComponentActivity,
  viewModel: PocketPdfViewModel,
  isOnline: Boolean,
  showSettingsDialog: Boolean,
  onDismissSettings: () -> Unit,
  showNotificationSettingsDialog: Boolean,
  onDismissNotificationSettings: () -> Unit,
  unreadNotificationCount: Int,
  notificationSettings: com.example.notifications.NotificationSettingsState,
  notificationPermissionStatus: com.example.notifications.NotificationPermissionStatus,
  storageAccessStatus: com.example.storage.StorageAccessStatus,
  onOpenNotificationCenter: () -> Unit,
  onRequestSystemNotificationPermission: () -> Unit,
  onRequestSystemStorageAccess: () -> Unit,
  onOpenRewardCenter: () -> Unit,
  onCheckForUpdates: () -> Unit,
  onOpenChangelog: () -> Unit,
  onOpenAbout: () -> Unit,
  onOpenCredits: () -> Unit,
  onOpenCloudBackup: () -> Unit,
  isHomeRoute: Boolean,
  onRequestDefaultPdfReader: (Boolean) -> Unit,
  onSaveExportedFileCopy: (java.io.File, String) -> Unit,
) {
  val pendingUnlockTarget by viewModel.pendingUnlockTarget.collectAsStateWithLifecycle()
  val adLoadState by viewModel.adLoadState.collectAsStateWithLifecycle()
  val adDisplayState by viewModel.adDisplayState.collectAsStateWithLifecycle()
  val showPrivacyDialog by viewModel.showPrivacyDialog.collectAsStateWithLifecycle()
  val consentState by viewModel.consentState.collectAsStateWithLifecycle()
  val toolResultModal by viewModel.toolResultModal.collectAsStateWithLifecycle()
  val showOnboarding by viewModel.showOnboarding.collectAsStateWithLifecycle()
  val showNotificationPermissionPrompt by
    viewModel.showNotificationPermissionPrompt.collectAsStateWithLifecycle()
  val showStoragePermissionPrompt by
    viewModel.showStoragePermissionPrompt.collectAsStateWithLifecycle()
  val preferredReadingMode by viewModel.pdfReadingMode.collectAsStateWithLifecycle()
  val showSupportWelcomeBackDialog by
    viewModel.showSupportWelcomeBackDialog.collectAsStateWithLifecycle()
  val isDefaultPdfReader by viewModel.isPocketPdfDefaultReader.collectAsStateWithLifecycle()
  val activeEngagementDialog by viewModel.activeEngagementDialog.collectAsStateWithLifecycle()
  val cloudBackupCoordinator = (activity.application as PocketPdfApplication).cloudBackupCoordinator
  val cloudAccountState by cloudBackupCoordinator.accountState.collectAsStateWithLifecycle()
  val cloudBackupSettings by cloudBackupCoordinator.settings.collectAsStateWithLifecycle()
  val cloudBackupProgress by cloudBackupCoordinator.progress.collectAsStateWithLifecycle()
  val cloudBackupBadge =
    when (cloudAccountState) {
      is com.example.backup.CloudAccountState.SignedIn -> "Signed In"
      is com.example.backup.CloudAccountState.SigningIn -> "Connecting"
      is com.example.backup.CloudAccountState.SignedOut -> "Optional"
    }

  if (showSettingsDialog) {
    SettingsAndLanguageDialog(
      isOnline = isOnline,
      onSelectLanguage = viewModel::setLanguage,
      readingMode = preferredReadingMode,
      onSelectReadingMode = viewModel::setPdfReadingMode,
      onOpenPrivacy = { viewModel.setShowPrivacyDialog(true) },
      onOpenRewardCenter = onOpenRewardCenter,
      onDismiss = onDismissSettings,
      onCheckForUpdates = onCheckForUpdates,
      onOpenChangelog = onOpenChangelog,
      onOpenAbout = onOpenAbout,
      onOpenCredits = onOpenCredits,
      onOpenCloudBackup = onOpenCloudBackup,
      cloudBackupBadge = cloudBackupBadge,
      cloudAccountState = cloudAccountState,
      cloudBackupSettings = cloudBackupSettings,
      cloudBackupProgress = cloudBackupProgress,
      isDefaultPdfReader = isDefaultPdfReader,
      onRequestDefaultPdfReader = { onRequestDefaultPdfReader(false) },
      unreadNotificationCount = unreadNotificationCount,
      onOpenNotificationCenter = onOpenNotificationCenter,
      notificationSettings = notificationSettings,
      notificationPermissionStatus = notificationPermissionStatus,
      onToggleNotificationSetting = viewModel::setNotificationSetting,
      onRequestEnableNotifications = onRequestSystemNotificationPermission,
      onOpenAndroidNotificationSettings = viewModel::openAndroidNotificationSettings,
      storageAccessStatus = storageAccessStatus,
      onRequestStorageAccess = viewModel::requestStorageAccessPromptManually,
    )
  }

  if (showNotificationSettingsDialog) {
    NotificationSettingsDialog(
      settings = notificationSettings,
      permissionStatus = notificationPermissionStatus,
      onToggleSetting = viewModel::setNotificationSetting,
      onRequestEnablePermission = onRequestSystemNotificationPermission,
      onOpenAndroidSettings = viewModel::openAndroidNotificationSettings,
      onDismiss = onDismissNotificationSettings,
    )
  }

  if (showNotificationPermissionPrompt) {
    NotificationPermissionExplanationDialog(
      onEnableNotifications = {
        viewModel.dismissNotificationPermissionPrompt(userDeclined = false)
        onRequestSystemNotificationPermission()
      },
      onNotNow = {
        viewModel.dismissNotificationPermissionPrompt(userDeclined = true)
      },
    )
  }

  if (showStoragePermissionPrompt) {
    StorageAccessPermissionDialog(
      onAllowStorageAccess = {
        viewModel.dismissStoragePermissionPrompt(userDeclined = false)
        onRequestSystemStorageAccess()
      },
      onNotNow = {
        viewModel.dismissStoragePermissionPrompt(userDeclined = true)
      },
    )
  }

  pendingUnlockTarget?.let { target ->
    RewardUnlockConfirmationDialog(
      target = target,
      adLoadState = adLoadState,
      isOnline = isOnline,
      onConfirm = { viewModel.confirmAndWatchRewardedAd(activity) },
      onNotNow = viewModel::dismissRewardPrompt,
      onRetryLoad = { viewModel.retryLoadAd(activity) },
    )
  }

  AdDisplayResultDialog(
    displayState = adDisplayState,
    onRetryAd = { viewModel.retryLoadAd(activity) },
    onDismiss = viewModel::clearAdDisplayState,
  )

  if (showPrivacyDialog) {
    PrivacyDisclosureDialog(
      consentState = consentState,
      onOpenPrivacyOptions = { viewModel.openPrivacyOptions(activity) },
      onDismiss = { viewModel.setShowPrivacyDialog(false) },
    )
  }

  toolResultModal?.let { modal ->
    ToolResultDialog(
      modal = modal,
      onSaveFileCopy = onSaveExportedFileCopy,
      onDismiss = viewModel::dismissToolResultModal,
    )
  }

  if (showOnboarding) {
    com.example.ui.components.OnboardingDialog(
      onDismiss = viewModel::dismissOnboarding,
    )
  }

  if (showSupportWelcomeBackDialog) {
    SupportWelcomeBackDialog(
      onContinue = viewModel::dismissSupportWelcomeBackDialog,
    )
  }

  val hasBlockingDialog =
    showOnboarding ||
      showNotificationPermissionPrompt ||
      showStoragePermissionPrompt ||
      pendingUnlockTarget != null ||
      showPrivacyDialog ||
      toolResultModal != null ||
      showSupportWelcomeBackDialog

  val shouldShowCloudBackupIntro =
    !hasBlockingDialog &&
      !showSettingsDialog &&
      !showNotificationSettingsDialog &&
      isHomeRoute &&
      activeEngagementDialog == ActiveEngagementDialog.NONE &&
      cloudAccountState is com.example.backup.CloudAccountState.SignedOut &&
      !cloudBackupSettings.hasSeenIntroDialog

  if (shouldShowCloudBackupIntro) {
    com.example.ui.components.CloudBackupIntroDialog(
      onConnectGoogleAccount = {
        cloudBackupCoordinator.preferencesStore.markIntroDialogSeen()
        onOpenCloudBackup()
      },
      onMaybeLater = {
        cloudBackupCoordinator.preferencesStore.markIntroDialogSeen()
      },
    )
  } else if (!hasBlockingDialog) {
    when (activeEngagementDialog) {
      ActiveEngagementDialog.DEFAULT_PDF_READER -> {
        DefaultPdfReaderInvitationDialog(
          onMakeDefault = { onRequestDefaultPdfReader(true) },
          onMaybeLater = viewModel::onDefaultPdfReaderMaybeLater,
          onDontAskAgain = viewModel::onDefaultPdfReaderDontAskAgain,
        )
      }
      ActiveEngagementDialog.SMART_REVIEW -> {
        SmartReviewInvitationDialog(
          onRatePocketPdf = { viewModel.onRatePocketPdfSelected(activity) },
          onMaybeLater = viewModel::onReviewMaybeLater,
          onNeverAskAgain = viewModel::onReviewNeverAskAgain,
        )
      }
      ActiveEngagementDialog.PLAY_STORE_REVIEW_FALLBACK -> {
        PlayStoreReviewFallbackDialog(
          onOpenPlayStore = { viewModel.onOpenPlayStoreListing(activity) },
          onDismiss = viewModel::dismissPlayStoreReviewFallback,
        )
      }
      ActiveEngagementDialog.NONE -> Unit
    }
  }
}

@Composable
private fun PocketPdfBottomBar(
  isHomeSelected: Boolean,
  isFilesSelected: Boolean,
  homeLabel: String,
  filesLabel: String,
  onSelectHome: () -> Unit,
  onSelectFiles: () -> Unit,
  onCenterAddClick: () -> Unit,
) {
  val inkColor = MaterialTheme.colorScheme.outline
  Box(
    modifier = Modifier.fillMaxWidth(),
    contentAlignment = Alignment.BottomCenter,
  ) {
    Surface(
      color = MaterialTheme.colorScheme.surface,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column {
        SketchDivider(seed = 11)
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .height(64.dp)
              .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
              .padding(horizontal = 24.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          BottomBarTabItem(
            selected = isHomeSelected,
            icon = if (isHomeSelected) Icons.Rounded.Home else Icons.Outlined.Home,
            label = homeLabel,
            tag = "nav_tab_home",
            onClick = onSelectHome,
            modifier = Modifier.weight(1f),
          )
          Spacer(modifier = Modifier.size(72.dp))
          BottomBarTabItem(
            selected = isFilesSelected,
            icon = if (isFilesSelected) Icons.Rounded.Folder else Icons.Outlined.Folder,
            label = filesLabel,
            tag = "nav_tab_files",
            onClick = onSelectFiles,
            modifier = Modifier.weight(1f),
          )
        }
        Spacer(modifier = Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
      }
    }

    // Elevated center theme-adaptive '+' Create FAB with spring bounce & press rotation
    val identity = LocalPocketThemeIdentity.current
    val fabInteraction = remember { MutableInteractionSource() }
    val reducedMotion = rememberPrefersReducedMotion()
    val fabPressed by fabInteraction.collectIsPressedAsState()
    val fabRotation by
      animateFloatAsState(
        targetValue = if (fabPressed && !reducedMotion) 22f else 0f,
        animationSpec = PocketMotionSpecs.quickSpring(reducedMotion),
        label = "center_fab_rotate",
      )
    Box(
      modifier =
        Modifier.align(Alignment.TopCenter)
          .offset(y = (-16).dp)
          .size(58.dp)
          .pocketPressScale(fabInteraction, pressedScale = 0.92f, reducedMotion = reducedMotion)
          .drawBehind {
            val r = size.width * 0.5f
            drawCircle(color = identity.fabContainerColor, radius = r)
            drawCircle(
              color = identity.fabBorderColor.copy(alpha = 0.75f),
              radius = r,
              style = Stroke(width = 1.2.dp.toPx()),
            )
          }
          .clip(CircleShape)
          .clickable(
            interactionSource = fabInteraction,
            indication = ripple(),
            role = Role.Button,
            onClick = onCenterAddClick,
          )
          .testTag("bottom_center_add_button"),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = Icons.Rounded.Add,
        contentDescription = "Create PDF",
        tint = identity.fabContentColor,
        modifier = Modifier.size(30.dp).graphicsLayer { rotationZ = fabRotation },
      )
    }
  }
}

@Composable
private fun BottomBarTabItem(
  selected: Boolean,
  icon: ImageVector,
  label: String,
  tag: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val reducedMotion = rememberPrefersReducedMotion()
  val interactionSource = remember { MutableInteractionSource() }
  val color by
    animateColorAsState(
      targetValue =
        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
      animationSpec = tween(PocketMotionSpecs.duration(180, reducedMotion)),
      label = "bottom_tab_color",
    )
  val indicatorBg by
    animateColorAsState(
      targetValue =
        if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
        else Color.Transparent,
      animationSpec = tween(PocketMotionSpecs.duration(180, reducedMotion)),
      label = "bottom_tab_pill_bg",
    )
  val iconScale by
    animateFloatAsState(
      targetValue = if (selected && !reducedMotion) 1.06f else 1f,
      animationSpec = PocketMotionSpecs.quickSpring(reducedMotion),
      label = "bottom_tab_icon_scale",
    )

  Column(
    modifier =
      modifier
        .height(58.dp)
        .pocketPressScale(interactionSource, pressedScale = 0.94f, reducedMotion = reducedMotion)
        .clip(MaterialTheme.shapes.small)
        .clickable(
          interactionSource = interactionSource,
          indication = ripple(),
          role = Role.Tab,
          onClick = onClick,
        )
        .testTag(tag),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    Box(
      modifier =
        Modifier.clip(CircleShape)
          .background(indicatorBg)
          .padding(horizontal = 16.dp, vertical = 3.dp),
      contentAlignment = Alignment.Center,
    ) {
      AnimatedContent(
        targetState = icon,
        transitionSpec = { PocketMotionSpecs.iconMorphTransform(reducedMotion) },
        label = "bottom_tab_icon_morph",
      ) { currentIcon ->
        Icon(
          imageVector = currentIcon,
          contentDescription = label,
          tint = color,
          modifier =
            Modifier.size(21.dp).graphicsLayer {
              scaleX = iconScale
              scaleY = iconScale
            },
        )
      }
    }
    Spacer(modifier = Modifier.height(2.dp))
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
      color = color,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}
