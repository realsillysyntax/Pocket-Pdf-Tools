package com.example

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.IntentCompat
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
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import com.example.ui.PocketPdfViewModel
import com.example.ui.ViewerLaunchMode
import com.example.ui.components.AdDisplayResultDialog
import com.example.ui.components.LoadingScreen
import com.example.ui.components.MinimalProcessingOverlay
import com.example.ui.components.PrivacyDisclosureDialog
import com.example.ui.components.RewardUnlockConfirmationDialog
import com.example.ui.components.SettingsAndLanguageDialog
import com.example.ui.components.ToolResultDialog
import com.example.ui.components.rememberToolLauncherController
import com.example.pdf.PdfPrintHelper
import com.example.update.InAppUpdateUiState
import com.example.update.PlayInAppUpdateManager
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import com.example.ui.screens.AiSmartSignatureScreen
import com.example.ui.screens.FilesScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ImageToPdfStudioScreen
import com.example.ui.screens.PdfViewerScreen
import com.example.ui.screens.PhotoToTextScreen
import com.example.ui.screens.RewardsCenterScreen
import com.example.ui.screens.ThemeStudioScreen
import com.example.ui.screens.ToolWorkspaceScreen
import com.example.ui.screens.ToolsScreen
import com.example.ui.screens.bookmaker.BookMakerStudioFlow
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
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.serialization.Serializable

@Serializable data object HomeRoute

@Serializable data object FilesRoute

@Serializable data object ToolsRoute

@Serializable data object RewardCenterRoute

@Serializable data object ImageToPdfRoute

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
)

@Serializable
data class EditPdfRoute(
  val sourceUriString: String? = null,
  val managedPdfId: Long? = null,
)

@Serializable data object BookMakerRoute

@Serializable data object ThemeStudioRoute

class MainActivity : ComponentActivity() {
  private val viewModel: PocketPdfViewModel by viewModels {
    PocketPdfViewModel.Factory(application as PocketPdfApplication)
  }

  private lateinit var consentInformation: ConsentInformation
  private val isMobileAdsInitializeCalled = AtomicBoolean(false)
  private lateinit var playUpdateManager: PlayInAppUpdateManager
  private lateinit var inAppUpdateLauncher: ActivityResultLauncher<IntentSenderRequest>

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    configureAppCheck(this, intent)
    enableEdgeToEdge()

    playUpdateManager = PlayInAppUpdateManager(this)
    inAppUpdateLauncher =
      registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        playUpdateManager.onActivityUpdateResult(result.resultCode)
      }

    val app = application as PocketPdfApplication
    lifecycle.addObserver(app.rewardedAdManager)

    // Defer UMP consent, Mobile Ads init, and Play In-App Updates check until after the first
    // frame is posted so initial composition / startup never contends with network or Binder work.
    window.decorView.post {
      if (!isFinishing && !isDestroyed) {
        initializeUmpConsentAndAds(app)
        playUpdateManager.checkForUpdates(activityResultLauncher = inAppUpdateLauncher)
      }
    }

    // Handle PDF opened from Android File Manager, Downloads, Email, Browser, or Share sheet
    handleIncomingPdfIntent(intent)

    setContent {
      val darkOverride by viewModel.isDarkModeOverride.collectAsStateWithLifecycle()
      val currentLanguage by viewModel.currentLanguage.collectAsStateWithLifecycle()
      val activeTheme by viewModel.activeTheme.collectAsStateWithLifecycle()
      val activeCustomTheme by viewModel.activeCustomTheme.collectAsStateWithLifecycle()
      val backgroundConfig by viewModel.backgroundConfig.collectAsStateWithLifecycle()
      val activeFont by viewModel.activeFont.collectAsStateWithLifecycle()
      val isInitialLoading by viewModel.isInitialLoading.collectAsStateWithLifecycle()
      val isDarkTheme = darkOverride ?: (activeCustomTheme?.isDark ?: activeTheme.defaultDarkMode)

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
  }

  private fun handleIncomingPdfIntent(intent: Intent?) {
    if (intent == null) return
    val uri: Uri? =
      when (intent.action) {
        Intent.ACTION_VIEW -> intent.data
        Intent.ACTION_SEND -> IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
        else -> null
      }
    if (uri != null) {
      viewModel.openExternalPdfUri(uri)
    }
  }

  private fun initializeUmpConsentAndAds(app: PocketPdfApplication) {
    consentInformation = UserMessagingPlatform.getConsentInformation(this)

    val params =
      ConsentRequestParameters.Builder()
        .setTagForUnderAgeOfConsent(false)
        .build()

    consentInformation.requestConsentInfoUpdate(
      this,
      params,
      {
        UserMessagingPlatform.loadAndShowConsentFormIfRequired(this) { loadAndShowError ->
          if (loadAndShowError != null) {
            Log.w(
              TAG,
              "UMP consent form error (${loadAndShowError.errorCode}): ${loadAndShowError.message}",
            )
          }
          val decision =
            app.consentManager.syncConsentFormResult(
              consentInfo = consentInformation,
              formErrorMessage = loadAndShowError?.message,
            )
          if (decision.canRequestAds) {
            initializeMobileAdsSdkOnce(
              app = app,
              useNonPersonalizedOnly = decision.useNonPersonalizedOnly,
            )
          }
        }
      },
      { requestConsentError ->
        Log.w(
          TAG,
          "UMP consent update failed (${requestConsentError.errorCode}): ${requestConsentError.message}",
        )
        val decision =
          app.consentManager.syncConsentInfoFailure(
            consentInfo = consentInformation,
            errorMessage = requestConsentError.message,
          )
        if (decision.canRequestAds) {
          initializeMobileAdsSdkOnce(
            app = app,
            useNonPersonalizedOnly = decision.useNonPersonalizedOnly,
          )
        }
      },
    )

    if (consentInformation.canRequestAds()) {
      app.consentManager.syncConsentFormResult(consentInfo = consentInformation)
      initializeMobileAdsSdkOnce(app = app, useNonPersonalizedOnly = false)
    }
  }

  private fun initializeMobileAdsSdkOnce(
    app: PocketPdfApplication,
    useNonPersonalizedOnly: Boolean,
  ) {
    if (isMobileAdsInitializeCalled.getAndSet(true)) return
    app.rewardedAdManager.initializeAndLoadIfAllowed(
      canRequestAds = true,
      useNonPersonalizedOnly = useNonPersonalizedOnly,
    )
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
) {
  val strings = LocalAppStrings.current
  val navController = rememberNavController()
  val backStackEntry by navController.currentBackStackEntryAsState()
  val currentDest = backStackEntry?.destination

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

  var showSettingsDialog by remember { mutableStateOf(false) }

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
        navController.navigate(ImageToPdfRoute) { launchSingleTop = true }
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
    )

  LaunchedEffect(pendingViewerNav) {
    val nav = pendingViewerNav ?: return@LaunchedEffect
    viewModel.consumePendingViewerNav()
    navController.navigate(PdfViewerRoute(nav.pdfId, nav.mode.name)) { launchSingleTop = true }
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

    Scaffold(
      modifier = Modifier.fillMaxSize(),
      snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
      topBar = {
        if (isRewardRoute) {
          Column {
            TopAppBar(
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
            .padding(innerPadding)
            .consumeWindowInsets(innerPadding)
      ) {
        Row(modifier = Modifier.fillMaxSize()) {
          if (isPrimaryTabRoute && useNavRail) {
            NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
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
                HomeScreen(
                  pdfs = pdfs,
                  isOnline = isOnline,
                  toolController = toolController,
                  renderThumbnail = viewModel::renderThumbnail,
                  checkEncrypted = viewModel::isPdfEncrypted,
                  onOpenPdf = { id ->
                    navController.navigate(PdfViewerRoute(id, ViewerLaunchMode.VIEW.name))
                  },
                  onOpenSettings = { showSettingsDialog = true },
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
                )
              }

              composable<FilesRoute> {
                FilesScreen(
                  pdfs = pdfs,
                  toolController = toolController,
                  renderThumbnail = viewModel::renderThumbnail,
                  checkEncrypted = viewModel::isPdfEncrypted,
                  onOpenPdf = { id ->
                    navController.navigate(PdfViewerRoute(id, ViewerLaunchMode.VIEW.name))
                  },
                  onOpenSettings = { showSettingsDialog = true },
                  onMergeSelected = viewModel::mergePdfs,
                  onDeleteSelected = viewModel::deleteSelectedPdfs,
                  onDeletePdf = viewModel::deletePdf,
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
                PdfViewerScreen(
                  pdf = pdf,
                  renderVersion = pdf?.modifiedAtMs ?: 0L,
                  initialMode = launchMode,
                  onBack = { navController.popBackStack() },
                  onRenderPage = { doc, pageIdx -> viewModel.renderPage(doc, pageIdx) },
                  onCheckEncrypted = viewModel::isPdfEncrypted,
                  onPrintPdf = { doc -> viewModel.printPdf(activity, doc) },
                  onExportPdf = viewModel::exportPdfToUri,
                  onOpenEditor = { doc ->
                    navController.navigate(
                      EditPdfRoute(sourceUriString = null, managedPdfId = doc.id)
                    ) { launchSingleTop = true }
                  },
                  onUnlockPdf = viewModel::unlockPdf,
                  onAddAnnotation = viewModel::addTextAnnotation,
                  onApplyDoodle = viewModel::applyDoodle,
                  onApplySignature = viewModel::applySignature,
                  onOpenAiSmartSignature = { doc, pageIdx ->
                    navController.navigate(AiSmartSignatureRoute(doc.id, pageIdx)) {
                      launchSingleTop = true
                    }
                  },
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
                      viewModel.openExternalPdfUri(Uri.fromFile(file))
                    },
                    onPrintPdf = { file ->
                      PdfPrintHelper.printPdf(activity, file, file.name)
                    },
                    onBack = { navController.popBackStack() },
                  )
                }
              }

              composable<ImageToPdfRoute> {
                ImageToPdfStudioScreen(
                  onBack = { navController.popBackStack() },
                  onConvertToPdf = { items, settings ->
                    viewModel.createAdvancedPdfFromImages(items, settings) {
                      navController.popBackStack()
                    }
                  },
                )
              }

              composable<PhotoToTextRoute> {
                PhotoToTextScreen(
                  isOnline = isOnline,
                  onBack = { navController.popBackStack() },
                  onSaveExportedPdfToHistory = { file, _ ->
                    viewModel.openExternalPdfUri(Uri.fromFile(file))
                  },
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
                  onSavedToLibrary = { saved ->
                    navController.popBackStack()
                    navController.navigate(PdfViewerRoute(saved.id, ViewerLaunchMode.VIEW.name)) {
                      launchSingleTop = true
                    }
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
    onOpenRewardCenter = {
      navController.navigate(RewardCenterRoute) { launchSingleTop = true }
    },
    onCheckForUpdates = {
      playUpdateManager.checkForUpdates(
        activityResultLauncher = inAppUpdateLauncher,
        forceUserInitiated = true,
      )
    },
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
  val dailyAllowanceManager =
    remember(activity) { com.example.ads.DailyAllowanceManager(activity.applicationContext) }
  val dailyQuotas by dailyAllowanceManager.snapshots.collectAsStateWithLifecycle()
  val balances by viewModel.balances.collectAsStateWithLifecycle()
  val transactions by viewModel.transactions.collectAsStateWithLifecycle()
  val adLoadState by viewModel.adLoadState.collectAsStateWithLifecycle()
  val activeTheme by viewModel.activeTheme.collectAsStateWithLifecycle()
  val unlockedThemes by viewModel.unlockedThemes.collectAsStateWithLifecycle()
  val activeFont by viewModel.activeFont.collectAsStateWithLifecycle()
  val unlockedFonts by viewModel.unlockedFonts.collectAsStateWithLifecycle()
  val adDisplayState by viewModel.adDisplayState.collectAsStateWithLifecycle()

  RewardsCenterScreen(
    balances = balances,
    dailyQuotas = dailyQuotas,
    transactions = transactions,
    adLoadState = adLoadState,
    isOnline = isOnline,
    activeTheme = activeTheme,
    unlockedThemes = unlockedThemes,
    activeFont = activeFont,
    unlockedFonts = unlockedFonts,
    onRequestUnlock = viewModel::requestRewardPrompt,
    onRetryLoadAd = { viewModel.retryLoadAd(activity) },
    onSelectOrUnlockTheme = viewModel::selectOrUnlockTheme,
    onSelectOrUnlockFont = viewModel::selectOrUnlockFont,
    onOpenThemeStudio = onOpenThemeStudio,
    adDisplayState = adDisplayState,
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
  onOpenRewardCenter: () -> Unit,
  onCheckForUpdates: () -> Unit,
  onSaveExportedFileCopy: (java.io.File, String) -> Unit,
) {
  val pendingUnlockTarget by viewModel.pendingUnlockTarget.collectAsStateWithLifecycle()
  val adLoadState by viewModel.adLoadState.collectAsStateWithLifecycle()
  val adDisplayState by viewModel.adDisplayState.collectAsStateWithLifecycle()
  val showPrivacyDialog by viewModel.showPrivacyDialog.collectAsStateWithLifecycle()
  val consentState by viewModel.consentState.collectAsStateWithLifecycle()
  val toolResultModal by viewModel.toolResultModal.collectAsStateWithLifecycle()
  val showOnboarding by viewModel.showOnboarding.collectAsStateWithLifecycle()

  if (showSettingsDialog) {
    SettingsAndLanguageDialog(
      isOnline = isOnline,
      onSelectLanguage = viewModel::setLanguage,
      onOpenPrivacy = { viewModel.setShowPrivacyDialog(true) },
      onOpenRewardCenter = onOpenRewardCenter,
      onDismiss = onDismissSettings,
      onCheckForUpdates = onCheckForUpdates,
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
    modifier = Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars),
    contentAlignment = Alignment.BottomCenter,
  ) {
    Surface(
      color = MaterialTheme.colorScheme.surface,
      modifier = Modifier.fillMaxWidth().height(64.dp),
    ) {
      Column {
        SketchDivider(seed = 11)
        Row(
          modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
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
            if (identity.fabIsWobbly) {
              val offsetPx = 2.5.dp.toPx()
              val d = size.width - offsetPx
              val shadow =
                buildSketchRectPath(
                  width = d,
                  height = d,
                  cornerRadiusPx = d * 0.5f,
                  wobblePx = 1.4.dp.toPx(),
                  seed = 31,
                  offsetX = offsetPx,
                  offsetY = offsetPx,
                )
              drawPath(shadow, color = inkColor.copy(alpha = 0.85f))
              val circle =
                buildSketchRectPath(
                  width = d,
                  height = d,
                  cornerRadiusPx = d * 0.5f,
                  wobblePx = 1.4.dp.toPx(),
                  seed = 37,
                )
              drawPath(circle, color = identity.fabContainerColor)
              drawPath(
                circle,
                color = identity.fabBorderColor,
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
              )
            } else if (identity.cardBorderMode == ThemeCardBorderMode.CYANOTYPE_PLATE) {
              val plate =
                buildChamferedPath(
                  width = size.width,
                  height = size.height,
                  majorCutPx = 12.dp.toPx(),
                  minorCutPx = 12.dp.toPx(),
                )
              drawPath(plate, color = identity.fabContainerColor)
              drawPath(plate, color = identity.fabBorderColor, style = Stroke(width = 1.6.dp.toPx()))
            } else if (identity.cardBorderMode == ThemeCardBorderMode.BAUHAUS_GRID) {
              val cr = CornerRadius(14.dp.toPx(), 14.dp.toPx())
              val off = 2.5.dp.toPx()
              drawRoundRect(
                color = inkColor.copy(alpha = 0.78f),
                topLeft = Offset(off, off),
                size = size,
                cornerRadius = cr,
              )
              drawRoundRect(color = identity.fabContainerColor, cornerRadius = cr)
              drawRoundRect(
                color = identity.fabBorderColor,
                cornerRadius = cr,
                style = Stroke(width = 1.6.dp.toPx()),
              )
            } else {
              val r = size.width * 0.5f
              drawCircle(color = identity.fabContainerColor, radius = r)
              drawCircle(
                color = identity.fabBorderColor,
                radius = r,
                style = Stroke(width = 1.5.dp.toPx()),
              )
              if (identity.cardBorderMode == ThemeCardBorderMode.GOUACHE_FRAME) {
                drawCircle(
                  color = identity.fabBorderColor.copy(alpha = 0.45f),
                  radius = r - 3.5.dp.toPx(),
                  style = Stroke(width = 0.8.dp.toPx()),
                )
              }
            }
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
