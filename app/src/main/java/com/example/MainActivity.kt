package com.example

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailDefaults
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.attemptAutoSignIn
import com.example.auth.authStateFlow
import com.example.auth.signOut
import com.example.billing.PlayBillingManager
import com.example.data.StudioRepository
import com.example.model.AiTutorialsCatalog
import com.example.model.UiState
import com.example.processing.BatchExportManager
import com.example.processing.CertificateExporter
import com.example.processing.PhotoFilterEngine
import com.example.processing.TutorialProgressStore
import com.example.processing.VideoFilterEngine
import com.example.ui.AccountPlansScreen
import com.example.ui.AdminDashboardScreen
import com.example.ui.AuthScreen
import com.example.ui.BatchStudioScreen
import com.example.ui.CertificatesScreen
import com.example.ui.HistoryScreen
import com.example.ui.StudioToastBanner
import com.example.ui.TutorialsScreen
import com.example.ui.theme.BatchFilterStudioTheme
import com.example.ui.theme.DarkStudioPalette
import com.example.ui.theme.LightStudioPalette
import com.example.ui.theme.StudioColors
import com.example.ui.theme.ThemePreferenceStore
import com.example.viewmodel.AdminViewModel
import com.example.viewmodel.BatchFilterViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class StudioTab(
    val titleRes: Int,
    val icon: ImageVector,
    val tag: String
) {
    Studio(R.string.nav_studio, Icons.Rounded.AutoAwesome, "nav_tab_studio"),
    Tutorials(R.string.nav_tutorials, Icons.Rounded.School, "nav_tab_tutorials"),
    Certificates(R.string.nav_certificates, Icons.Rounded.WorkspacePremium, "nav_tab_certificates"),
    History(R.string.nav_history, Icons.Rounded.History, "nav_tab_history"),
    Account(R.string.nav_account, Icons.Rounded.Person, "nav_tab_account"),
    Admin(R.string.nav_admin, Icons.Rounded.AdminPanelSettings, "nav_tab_admin")
}

private enum class GuestTab(
    val label: String,
    val icon: ImageVector,
    val tag: String
) {
    SignIn("Sign In", Icons.Rounded.AccountCircle, "guest_tab_signin"),
    LearnAi("Learn AI", Icons.Rounded.School, "guest_tab_tutorials")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val themeStore = ThemePreferenceStore(applicationContext)
        val initialDark = themeStore.isDarkTheme(defaultDark = true)
        enableEdgeToEdge(
            statusBarStyle = if (initialDark) {
                SystemBarStyle.dark(DarkStudioPalette.Background.toArgb())
            } else {
                SystemBarStyle.light(
                    LightStudioPalette.Background.toArgb(),
                    LightStudioPalette.Background.toArgb()
                )
            },
            navigationBarStyle = if (initialDark) {
                SystemBarStyle.dark(DarkStudioPalette.Background.toArgb())
            } else {
                SystemBarStyle.light(
                    LightStudioPalette.Background.toArgb(),
                    LightStudioPalette.Background.toArgb()
                )
            }
        )

        setContent {
            var isDarkTheme by rememberSaveable { mutableStateOf(initialDark) }
            val toggleTheme: () -> Unit = {
                val next = !isDarkTheme
                isDarkTheme = next
                themeStore.setDarkTheme(next)
            }

            DisposableEffect(isDarkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = if (isDarkTheme) {
                        SystemBarStyle.dark(DarkStudioPalette.Background.toArgb())
                    } else {
                        SystemBarStyle.light(
                            LightStudioPalette.Background.toArgb(),
                            LightStudioPalette.Background.toArgb()
                        )
                    },
                    navigationBarStyle = if (isDarkTheme) {
                        SystemBarStyle.dark(DarkStudioPalette.Background.toArgb())
                    } else {
                        SystemBarStyle.light(
                            LightStudioPalette.Background.toArgb(),
                            LightStudioPalette.Background.toArgb()
                        )
                    }
                )
                onDispose {}
            }

            BatchFilterStudioTheme(
                darkTheme = isDarkTheme,
                onToggleTheme = toggleTheme
            ) {
                AppRoot()
            }
        }
    }
}

@Composable
private fun AppRoot() {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val progressStore = remember(appContext) { TutorialProgressStore(appContext) }
    val certificateExporter = remember(appContext) { CertificateExporter(appContext) }

    var completedToolIds by remember {
        mutableStateOf(progressStore.getCompletedToolIds())
    }
    var openCertificatesAfterSignIn by rememberSaveable { mutableStateOf(false) }

    val toggleToolCompleted: (String) -> Unit = { toolId ->
        val nextCompleted = !completedToolIds.contains(toolId)
        completedToolIds = progressStore.setToolCompleted(toolId, nextCompleted)
    }

    val currentUser by Firebase.auth
        .authStateFlow()
        .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {},
            onUnauthenticated = {},
            scope = this
        )
    }

    val signedInUser = currentUser
    if (signedInUser == null) {
        GuestLearningShell(
            completedToolIds = completedToolIds,
            onToggleToolCompleted = toggleToolCompleted,
            onSignInFromCertificate = {
                openCertificatesAfterSignIn = true
            }
        )
    } else {
        key(signedInUser.uid) {
            val initialTab = if (openCertificatesAfterSignIn) {
                StudioTab.Certificates
            } else {
                StudioTab.Studio
            }
            LaunchedEffect(signedInUser.uid) {
                if (openCertificatesAfterSignIn) {
                    openCertificatesAfterSignIn = false
                }
            }
            AuthenticatedStudioShell(
                user = signedInUser,
                credentialManager = credentialManager,
                initialTab = initialTab,
                completedToolIds = completedToolIds,
                progressStore = progressStore,
                certificateExporter = certificateExporter,
                onToggleToolCompleted = toggleToolCompleted
            )
        }
    }
}

@Composable
private fun GuestLearningShell(
    completedToolIds: Set<String>,
    onToggleToolCompleted: (String) -> Unit,
    onSignInFromCertificate: () -> Unit
) {
    val context = LocalContext.current
    var guestTab by rememberSaveable { mutableStateOf(GuestTab.SignIn) }
    var guestToast by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(guestToast) {
        if (guestToast != null) {
            delay(2800L)
            guestToast = null
        }
    }

    BackHandler(enabled = guestTab != GuestTab.SignIn) {
        guestTab = GuestTab.SignIn
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioColors.Background)
    ) {
        val useNavigationRail = maxWidth >= 840.dp

        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useNavigationRail) {
                    GuestBottomNavigationBar(
                        currentTab = guestTab,
                        onTabSelected = { guestTab = it }
                    )
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                StudioColors.TopGlow,
                                StudioColors.Background.copy(alpha = 0f)
                            ),
                            endY = 760f
                        )
                    )
                    .padding(innerPadding)
            ) {
                if (useNavigationRail) {
                    GuestNavigationRail(
                        currentTab = guestTab,
                        onTabSelected = { guestTab = it }
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                ) {
                    when (guestTab) {
                        GuestTab.SignIn -> {
                            AuthScreen(
                                onAuthSuccess = {},
                                onExploreTutorials = { guestTab = GuestTab.LearnAi },
                                useEmbeddedContainer = true
                            )
                        }

                        GuestTab.LearnAi -> {
                            TutorialsScreen(
                                isSignedIn = false,
                                completedToolIds = completedToolIds,
                                certificateData = null,
                                isExportingCertificate = false,
                                onToggleToolCompleted = onToggleToolCompleted,
                                onRequestSignIn = {
                                    onSignInFromCertificate()
                                    guestTab = GuestTab.SignIn
                                },
                                onDownloadCertificatePdf = {
                                    onSignInFromCertificate()
                                    guestTab = GuestTab.SignIn
                                },
                                onSaveCertificatePng = {
                                    onSignInFromCertificate()
                                    guestTab = GuestTab.SignIn
                                },
                                onShareCertificatePdf = {
                                    onSignInFromCertificate()
                                    guestTab = GuestTab.SignIn
                                },
                                onCopyPromptSuccess = { msg -> guestToast = msg },
                                onSharePrompt = { subject, promptText ->
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, subject)
                                        putExtra(Intent.EXTRA_TEXT, promptText)
                                    }
                                    context.startActivity(
                                        Intent.createChooser(shareIntent, "Share AI prompt")
                                    )
                                }
                            )
                        }
                    }

                    StudioToastBanner(
                        message = guestToast,
                        onDismiss = { guestToast = null },
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthenticatedStudioShell(
    user: FirebaseUser,
    credentialManager: CredentialManager,
    initialTab: StudioTab,
    completedToolIds: Set<String>,
    progressStore: TutorialProgressStore,
    certificateExporter: CertificateExporter,
    onToggleToolCompleted: (String) -> Unit
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val scope = rememberCoroutineScope()

    val repository = remember(appContext) {
        val dbId = appContext.getString(R.string.firestore_database_id)
        StudioRepository(FirebaseFirestore.getInstance(dbId))
    }
    val billingManager = remember(appContext) {
        PlayBillingManager(
            context = appContext,
            backendUrlProvider = { appContext.getString(R.string.billing_backend_url) }
        )
    }

    val isAdmin by remember(user.uid, user.email, user.isEmailVerified) {
        repository.observeIsAdmin(user)
    }.collectAsStateWithLifecycle(initialValue = repository.isBootstrappedAdmin(user))

    LaunchedEffect(user.uid) {
        repository.ensureUserAccount(user)
    }

    val sessionViewModelStore = remember(user.uid) { ViewModelStore() }
    val sessionViewModelStoreOwner = remember(sessionViewModelStore) {
        object : ViewModelStoreOwner {
            override val viewModelStore: ViewModelStore = sessionViewModelStore
        }
    }
    DisposableEffect(sessionViewModelStore) {
        onDispose {
            sessionViewModelStore.clear()
        }
    }

    val viewModel: BatchFilterViewModel = viewModel(
        viewModelStoreOwner = sessionViewModelStoreOwner,
        key = user.uid,
        factory = viewModelFactory {
            initializer {
                BatchFilterViewModel(
                    filterEngine = PhotoFilterEngine(appContext),
                    videoEngine = VideoFilterEngine(appContext),
                    exportManager = BatchExportManager(appContext),
                    repository = repository,
                    billingManager = billingManager,
                    cacheRootDir = appContext.cacheDir,
                    currentUserId = user.uid,
                    userEmail = user.email ?: ""
                )
            }
        }
    )

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshBillingCatalogOnResume()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val adminViewModel: AdminViewModel? = if (isAdmin) {
        viewModel(
            viewModelStoreOwner = sessionViewModelStoreOwner,
            key = "admin_${user.uid}",
            factory = viewModelFactory {
                initializer {
                    AdminViewModel(
                        repository = repository,
                        adminUid = user.uid,
                        adminEmail = user.email ?: StudioRepository.OWNER_ADMIN_EMAIL
                    )
                }
            }
        )
    } else {
        null
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val previewBitmap by viewModel.previewBitmap.collectAsStateWithLifecycle()
    val accountState by viewModel.accountState.collectAsStateWithLifecycle()
    val globalConfig by viewModel.globalConfigState.collectAsStateWithLifecycle()
    val historyState by viewModel.historyState.collectAsStateWithLifecycle()
    val savedPresetsState by viewModel.savedPresetsState.collectAsStateWithLifecycle()
    val paymentsState by viewModel.paymentsState.collectAsStateWithLifecycle()
    val referralsState by viewModel.referralsState.collectAsStateWithLifecycle()
    val isClaimingReferral by viewModel.isClaimingReferral.collectAsStateWithLifecycle()
    val billingConnectionStatus by viewModel.billingConnectionStatus.collectAsStateWithLifecycle()
    val billingOffers by viewModel.billingOffers.collectAsStateWithLifecycle()
    val billingCheckoutState by viewModel.billingCheckoutState.collectAsStateWithLifecycle()
    val isRestoringPurchases by viewModel.isRestoringPurchases.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    var currentTab by rememberSaveable { mutableStateOf(initialTab) }
    var requestedTutorialToolId by rememberSaveable { mutableStateOf<String?>(null) }
    var isExportingCertificate by remember { mutableStateOf(false) }
    var exportingModuleId by remember { mutableStateOf<String?>(null) }

    val accountData = (accountState as? UiState.Success)?.data
    val recipientName = remember(accountData?.displayName, user.displayName) {
        accountData?.displayName?.takeIf { it.isNotBlank() }
            ?: user.displayName?.takeIf { it.isNotBlank() }
            ?: "OvaAI Creator"
    }
    val recipientEmail = remember(accountData?.email, user.email) {
        accountData?.email?.takeIf { it.isNotBlank() } ?: user.email.orEmpty()
    }
    val certificateData = remember(user.uid, recipientName, recipientEmail) {
        progressStore.buildCertificateData(
            userId = user.uid,
            displayName = recipientName,
            email = recipientEmail
        )
    }
    val completedModuleCertificates = remember(
        user.uid,
        recipientName,
        recipientEmail,
        completedToolIds
    ) {
        AiTutorialsCatalog.toolTutorials
            .filter { completedToolIds.contains(it.id) }
            .map { tool ->
                progressStore.buildModuleCertificate(
                    tool = tool,
                    userId = user.uid,
                    displayName = recipientName,
                    email = recipientEmail
                )
            }
    }
    val masterCertificate = remember(
        user.uid,
        recipientName,
        recipientEmail,
        completedToolIds
    ) {
        if (completedToolIds.size >= AiTutorialsCatalog.toolTutorials.size) {
            progressStore.buildMasterCertificate(
                userId = user.uid,
                displayName = recipientName,
                email = recipientEmail
            )
        } else {
            null
        }
    }
    val remainingTools = remember(completedToolIds) {
        AiTutorialsCatalog.toolTutorials.filterNot { completedToolIds.contains(it.id) }
    }

    val visibleTabs = remember(isAdmin) {
        if (isAdmin) StudioTab.entries else StudioTab.entries.filter { it != StudioTab.Admin }
    }

    LaunchedEffect(isAdmin) {
        if (!isAdmin && currentTab == StudioTab.Admin) {
            currentTab = StudioTab.Studio
        }
    }

    BackHandler(enabled = currentTab != StudioTab.Studio) {
        currentTab = StudioTab.Studio
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(),
        onResult = { uris ->
            if (uris.isNotEmpty()) {
                viewModel.addPhotos(uris)
            }
        }
    )

    LaunchedEffect(viewModel) {
        launch {
            viewModel.shareZipEvents.collect { zipUri ->
                val readyCount = viewModel.uiState.value.readyCount
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/zip"
                    putExtra(Intent.EXTRA_STREAM, zipUri)
                    putExtra(Intent.EXTRA_SUBJECT, "OvaAI export")
                    putExtra(
                        Intent.EXTRA_TEXT,
                        "$readyCount edited item(s) from OvaAI (silabs.com.ng)."
                    )
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(
                    Intent.createChooser(
                        shareIntent,
                        context.getString(R.string.share_chooser_title)
                    )
                )
            }
        }

        launch {
            viewModel.shareRecipeEvents.collect { summary ->
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "OvaAI Look Recipe")
                    putExtra(Intent.EXTRA_TEXT, summary)
                }
                context.startActivity(
                    Intent.createChooser(shareIntent, "Share look recipe")
                )
            }
        }

        launch {
            viewModel.scrollToProgressEvents.collect {
                val targetIndex = if (viewModel.uiState.value.photos.isNotEmpty()) 5 else 4
                listState.animateScrollToItem(targetIndex)
            }
        }

        launch {
            viewModel.scrollToExportEvents.collect {
                delay(240)
                val targetIndex = if (viewModel.uiState.value.photos.isNotEmpty()) 6 else 5
                listState.animateScrollToItem(targetIndex)
            }
        }

        launch {
            viewModel.upgradePromptEvents.collect {
                currentTab = StudioTab.Account
            }
        }
    }

    val launchPhotoPicker: () -> Unit = {
        photoPickerLauncher.launch(
            PickVisualMediaRequest(
                ActivityResultContracts.PickVisualMedia.ImageAndVideo
            )
        )
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioColors.Background)
    ) {
        val useNavigationRail = maxWidth >= 840.dp

        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useNavigationRail) {
                    StudioBottomNavigationBar(
                        tabs = visibleTabs,
                        currentTab = currentTab,
                        onTabSelected = { currentTab = it }
                    )
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                StudioColors.TopGlow,
                                StudioColors.Background.copy(alpha = 0f)
                            ),
                            endY = 700f
                        )
                    )
                    .padding(innerPadding)
            ) {
                if (useNavigationRail) {
                    StudioNavigationRail(
                        tabs = visibleTabs,
                        currentTab = currentTab,
                        onTabSelected = { currentTab = it }
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                ) {
                    when (currentTab) {
                        StudioTab.Studio -> {
                            BatchStudioScreen(
                                uiState = uiState,
                                accountState = accountState,
                                globalConfig = globalConfig,
                                previewBitmap = previewBitmap,
                                savedPresetsState = savedPresetsState,
                                listState = listState,
                                onQuotaClick = { currentTab = StudioTab.Account },
                                onAddPhotosClick = launchPhotoPicker,
                                onSelectPreviewPhoto = viewModel::selectPreviewPhoto,
                                onRemovePhoto = viewModel::removePhoto,
                                onClearBatch = viewModel::clearBatch,
                                onSelectFilter = viewModel::selectFilter,
                                onStrengthChange = viewModel::updateStrength,
                                onFullResolutionChange = viewModel::toggleFullResolution,
                                onAdjustmentsChange = viewModel::updateAdjustments,
                                onResetAdjustments = viewModel::resetAdjustments,
                                onSaveLook = viewModel::saveCustomLook,
                                onApplySavedPreset = viewModel::applyCustomPreset,
                                onDeleteSavedPreset = viewModel::deleteCustomPreset,
                                onTemplateSelected = viewModel::updateFilenameTemplate,
                                onCustomPrefixChange = viewModel::updateCustomPrefix,
                                onWatermarkToggle = viewModel::toggleWatermark,
                                onWatermarkTextChange = viewModel::updateWatermarkText,
                                onMuteVideoAudioChange = viewModel::toggleMuteVideoAudio,
                                onApplyBatch = viewModel::applyBatch,
                                onCancelWork = viewModel::cancelActiveWork,
                                onSaveToGallery = viewModel::saveToGallery,
                                onExportZip = viewModel::exportZip
                            )
                        }

                        StudioTab.Tutorials -> {
                            TutorialsScreen(
                                isSignedIn = true,
                                completedToolIds = completedToolIds,
                                certificateData = certificateData,
                                isExportingCertificate = isExportingCertificate,
                                onToggleToolCompleted = onToggleToolCompleted,
                                onRequestSignIn = {},
                                onDownloadCertificatePdf = {
                                    if (!isExportingCertificate) {
                                        scope.launch {
                                            isExportingCertificate = true
                                            val result = certificateExporter.exportCertificatePdf(
                                                data = certificateData,
                                                saveToDownloads = true
                                            )
                                            isExportingCertificate = false
                                            result.onSuccess { export ->
                                                if (export.savedToDeviceStorage) {
                                                    viewModel.showInfoMessage("Certificate PDF saved to Downloads/OvaAI!")
                                                } else {
                                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                        type = "application/pdf"
                                                        putExtra(Intent.EXTRA_STREAM, export.uri)
                                                        putExtra(Intent.EXTRA_SUBJECT, "OvaAI AI Photo Editing Certificate")
                                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                    }
                                                    context.startActivity(
                                                        Intent.createChooser(shareIntent, "Save or share certificate PDF")
                                                    )
                                                }
                                            }.onFailure { err ->
                                                viewModel.showInfoMessage(
                                                    err.localizedMessage ?: "Could not generate certificate PDF."
                                                )
                                            }
                                        }
                                    }
                                },
                                onSaveCertificatePng = {
                                    if (!isExportingCertificate) {
                                        scope.launch {
                                            isExportingCertificate = true
                                            val result = certificateExporter.exportCertificatePng(certificateData)
                                            isExportingCertificate = false
                                            result.onSuccess { export ->
                                                if (export.savedToDeviceStorage) {
                                                    viewModel.showInfoMessage("Certificate PNG saved to Pictures/OvaAI!")
                                                } else {
                                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                        type = "image/png"
                                                        putExtra(Intent.EXTRA_STREAM, export.uri)
                                                        putExtra(Intent.EXTRA_SUBJECT, "OvaAI AI Photo Editing Certificate")
                                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                    }
                                                    context.startActivity(
                                                        Intent.createChooser(shareIntent, "Save or share certificate image")
                                                    )
                                                }
                                            }.onFailure { err ->
                                                viewModel.showInfoMessage(
                                                    err.localizedMessage ?: "Could not save certificate image."
                                                )
                                            }
                                        }
                                    }
                                },
                                onShareCertificatePdf = {
                                    if (!isExportingCertificate) {
                                        scope.launch {
                                            isExportingCertificate = true
                                            val result = certificateExporter.exportCertificatePdf(
                                                data = certificateData,
                                                saveToDownloads = false
                                            )
                                            isExportingCertificate = false
                                            result.onSuccess { export ->
                                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                    type = "application/pdf"
                                                    putExtra(Intent.EXTRA_STREAM, export.uri)
                                                    putExtra(Intent.EXTRA_SUBJECT, "My OvaAI AI Photo Editing Certificate")
                                                    putExtra(
                                                        Intent.EXTRA_TEXT,
                                                        "I completed the OvaAI Photo School AI Editing course (${certificateData.certificateId}) by SiLab & Co. Technologies Ltd.!"
                                                    )
                                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                }
                                                context.startActivity(
                                                    Intent.createChooser(shareIntent, "Share certificate PDF")
                                                )
                                            }.onFailure { err ->
                                                viewModel.showInfoMessage(
                                                    err.localizedMessage ?: "Could not share certificate PDF."
                                                )
                                            }
                                        }
                                    }
                                },
                                onCopyPromptSuccess = viewModel::showInfoMessage,
                                onSharePrompt = { subject, promptText ->
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, subject)
                                        putExtra(Intent.EXTRA_TEXT, promptText)
                                    }
                                    context.startActivity(
                                        Intent.createChooser(shareIntent, "Share AI prompt")
                                    )
                                },
                                requestedToolId = requestedTutorialToolId,
                                onRequestedToolHandled = { requestedTutorialToolId = null }
                            )
                        }

                        StudioTab.Certificates -> {
                            CertificatesScreen(
                                recipientName = recipientName,
                                recipientEmail = recipientEmail,
                                completedCertificates = completedModuleCertificates,
                                masterCertificate = masterCertificate,
                                remainingTools = remainingTools,
                                exportingModuleId = exportingModuleId,
                                onDownloadPdf = { cert ->
                                    if (exportingModuleId == null) {
                                        scope.launch {
                                            exportingModuleId = cert.moduleId
                                            val result = certificateExporter.exportModuleCertificatePdf(
                                                data = cert,
                                                saveToDownloads = true
                                            )
                                            exportingModuleId = null
                                            result.onSuccess { export ->
                                                if (export.savedToDeviceStorage) {
                                                    viewModel.showInfoMessage("Saved PDF (${cert.verificationId}) to Downloads/OvaAI!")
                                                } else {
                                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                        type = "application/pdf"
                                                        putExtra(Intent.EXTRA_STREAM, export.uri)
                                                        putExtra(Intent.EXTRA_SUBJECT, "OvaAI Certificate · ${cert.moduleTitle}")
                                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                    }
                                                    context.startActivity(
                                                        Intent.createChooser(shareIntent, "Save or share certificate PDF")
                                                    )
                                                }
                                            }.onFailure { err ->
                                                viewModel.showInfoMessage(
                                                    err.localizedMessage ?: "Could not generate certificate PDF."
                                                )
                                            }
                                        }
                                    }
                                },
                                onSavePng = { cert ->
                                    if (exportingModuleId == null) {
                                        scope.launch {
                                            exportingModuleId = cert.moduleId
                                            val result = certificateExporter.exportModuleCertificatePng(cert)
                                            exportingModuleId = null
                                            result.onSuccess { export ->
                                                if (export.savedToDeviceStorage) {
                                                    viewModel.showInfoMessage("Saved picture (${cert.verificationId}) to Pictures/OvaAI!")
                                                } else {
                                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                        type = "image/png"
                                                        putExtra(Intent.EXTRA_STREAM, export.uri)
                                                        putExtra(Intent.EXTRA_SUBJECT, "OvaAI Certificate · ${cert.moduleTitle}")
                                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                    }
                                                    context.startActivity(
                                                        Intent.createChooser(shareIntent, "Save or share certificate image")
                                                    )
                                                }
                                            }.onFailure { err ->
                                                viewModel.showInfoMessage(
                                                    err.localizedMessage ?: "Could not save certificate image."
                                                )
                                            }
                                        }
                                    }
                                },
                                onSharePdf = { cert ->
                                    if (exportingModuleId == null) {
                                        scope.launch {
                                            exportingModuleId = cert.moduleId
                                            val result = certificateExporter.exportModuleCertificatePdf(
                                                data = cert,
                                                saveToDownloads = false
                                            )
                                            exportingModuleId = null
                                            result.onSuccess { export ->
                                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                    type = "application/pdf"
                                                    putExtra(Intent.EXTRA_STREAM, export.uri)
                                                    putExtra(Intent.EXTRA_SUBJECT, "OvaAI Certificate · ${cert.moduleTitle}")
                                                    putExtra(
                                                        Intent.EXTRA_TEXT,
                                                        "Verified OvaAI Certificate (${cert.verificationId}) for ${cert.moduleTitle} by SiLab & Co. Technologies Ltd."
                                                    )
                                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                }
                                                context.startActivity(
                                                    Intent.createChooser(shareIntent, "Share certificate PDF")
                                                )
                                            }.onFailure { err ->
                                                viewModel.showInfoMessage(
                                                    err.localizedMessage ?: "Could not share certificate PDF."
                                                )
                                            }
                                        }
                                    }
                                },
                                onCopyVerificationId = { id ->
                                    viewModel.showInfoMessage("Copied Verification ID: $id")
                                },
                                onOpenModuleLesson = { toolId ->
                                    requestedTutorialToolId = toolId
                                    currentTab = StudioTab.Tutorials
                                }
                            )
                        }

                        StudioTab.History -> {
                            HistoryScreen(
                                historyState = historyState,
                                thumbnailFileProvider = viewModel::historyThumbnailFile,
                                onReuseLook = { entry ->
                                    viewModel.applyHistoryLook(entry)
                                    currentTab = StudioTab.Studio
                                },
                                onShareRecipe = viewModel::shareHistoryRecipe,
                                onDeleteEntry = viewModel::deleteHistoryEntry
                            )
                        }

                        StudioTab.Account -> {
                            AccountPlansScreen(
                                accountState = accountState,
                                paymentsState = paymentsState,
                                referralsState = referralsState,
                                billingConnectionStatus = billingConnectionStatus,
                                billingOffers = billingOffers,
                                billingCheckoutState = billingCheckoutState,
                                subscriptionsEnabled = globalConfig.subscriptionsEnabled,
                                isUsingBackendVerifier = viewModel.isUsingBackendVerifier,
                                isRestoringPurchases = isRestoringPurchases,
                                isClaimingReferral = isClaimingReferral,
                                onSelectPlan = { tier, cycle ->
                                    viewModel.selectSubscriptionPlan(context.findActivity(), tier, cycle)
                                },
                                onRestorePurchases = viewModel::restoreGooglePlayPurchases,
                                onManageInPlay = { activeTier ->
                                    viewModel.manageSubscriptionInPlay(context, activeTier)
                                },
                                onDismissCheckout = viewModel::dismissBillingCheckout,
                                onClaimReferralCode = viewModel::claimReferralCode,
                                onShareReferralInvite = { code ->
                                    val inviteText = "Try OvaAI (silabs.com.ng) for batch photo filtering! Sign in with Google, enter my referral code $code, and subscribe to unlock perks."
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, "Join me on OvaAI")
                                        putExtra(Intent.EXTRA_TEXT, inviteText)
                                    }
                                    context.startActivity(
                                        Intent.createChooser(shareIntent, "Invite a friend to OvaAI")
                                    )
                                },
                                onShowInfoMessage = viewModel::showInfoMessage,
                                onSignOut = {
                                    signOut(
                                        credentialManager = credentialManager,
                                        scope = scope
                                    )
                                }
                            )
                        }

                        StudioTab.Admin -> {
                            if (isAdmin && adminViewModel != null) {
                                val usersState by adminViewModel.usersState.collectAsStateWithLifecycle()
                                val metrics by adminViewModel.metricsState.collectAsStateWithLifecycle()
                                val adminMembersState by adminViewModel.adminMembersState.collectAsStateWithLifecycle()
                                val auditLogsState by adminViewModel.auditLogsState.collectAsStateWithLifecycle()
                                val adminGlobalConfig by adminViewModel.globalConfigState.collectAsStateWithLifecycle()
                                val selectedUserDetail by adminViewModel.selectedUserDetail.collectAsStateWithLifecycle()
                                val isMutating by adminViewModel.isMutating.collectAsStateWithLifecycle()
                                val statusFeedback by adminViewModel.statusFeedback.collectAsStateWithLifecycle()

                                AdminDashboardScreen(
                                    currentAdminUid = user.uid,
                                    usersState = usersState,
                                    metrics = metrics,
                                    adminMembersState = adminMembersState,
                                    auditLogsState = auditLogsState,
                                    globalConfig = adminGlobalConfig,
                                    selectedUserDetail = selectedUserDetail,
                                    isMutating = isMutating,
                                    statusFeedback = statusFeedback,
                                    onClearFeedback = adminViewModel::clearFeedback,
                                    onOpenUserDetail = adminViewModel::openUserDetail,
                                    onCloseUserDetail = adminViewModel::closeUserDetail,
                                    onApplyUserPlan = adminViewModel::updateUserPlan,
                                    onResetUserQuota = adminViewModel::resetUserQuota,
                                    onToggleUserAutoRenewal = adminViewModel::toggleUserAutoRenewal,
                                    onSetUserSuspended = adminViewModel::setUserAccountStatus,
                                    onSetUserLifetimeAccess = adminViewModel::setUserLifetimeAccess,
                                    onMergeDuplicateAccounts = adminViewModel::mergeDuplicateAccounts,
                                    onGrantAdminAccess = adminViewModel::grantAdminAccess,
                                    onRevokeAdminAccess = adminViewModel::revokeAdminAccess,
                                    onSaveGlobalConfig = adminViewModel::saveGlobalConfig
                                )
                            }
                        }
                    }

                    StudioToastBanner(
                        message = uiState.toastMessage,
                        onDismiss = viewModel::dismissToast,
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }
            }
        }
    }
}

@Composable
private fun GuestBottomNavigationBar(
    currentTab: GuestTab,
    onTabSelected: (GuestTab) -> Unit
) {
    Column(modifier = Modifier.background(StudioColors.Panel)) {
        HorizontalDivider(thickness = 1.dp, color = StudioColors.BorderLine)
        NavigationBar(
            containerColor = StudioColors.Panel,
            tonalElevation = 0.dp,
            windowInsets = NavigationBarDefaults.windowInsets
        ) {
            GuestTab.entries.forEach { tab ->
                val selected = tab == currentTab
                NavigationBarItem(
                    selected = selected,
                    onClick = { onTabSelected(tab) },
                    icon = {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.label
                        )
                    },
                    label = {
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.5.sp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = StudioColors.AccentOn,
                        selectedTextColor = StudioColors.Accent,
                        indicatorColor = StudioColors.Accent,
                        unselectedIconColor = StudioColors.TextMuted,
                        unselectedTextColor = StudioColors.TextMuted
                    ),
                    modifier = Modifier.testTag(tab.tag)
                )
            }
        }
    }
}

@Composable
private fun GuestNavigationRail(
    currentTab: GuestTab,
    onTabSelected: (GuestTab) -> Unit
) {
    Row(modifier = Modifier.fillMaxHeight()) {
        NavigationRail(
            containerColor = StudioColors.Panel,
            windowInsets = NavigationRailDefaults.windowInsets,
            modifier = Modifier.fillMaxHeight()
        ) {
            Spacer(modifier = Modifier.height(16.dp))
            GuestTab.entries.forEach { tab ->
                val selected = tab == currentTab
                NavigationRailItem(
                    selected = selected,
                    onClick = { onTabSelected(tab) },
                    icon = {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.label
                        )
                    },
                    label = {
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelMedium
                        )
                    },
                    colors = NavigationRailItemDefaults.colors(
                        selectedIconColor = StudioColors.AccentOn,
                        selectedTextColor = StudioColors.Accent,
                        indicatorColor = StudioColors.Accent,
                        unselectedIconColor = StudioColors.TextMuted,
                        unselectedTextColor = StudioColors.TextMuted
                    ),
                    modifier = Modifier.testTag(tab.tag)
                )
            }
        }
        VerticalDivider(thickness = 1.dp, color = StudioColors.BorderLine)
    }
}

@Composable
private fun StudioBottomNavigationBar(
    tabs: List<StudioTab>,
    currentTab: StudioTab,
    onTabSelected: (StudioTab) -> Unit
) {
    Column(modifier = Modifier.background(StudioColors.Panel)) {
        HorizontalDivider(thickness = 1.dp, color = StudioColors.BorderLine)
        NavigationBar(
            containerColor = StudioColors.Panel,
            tonalElevation = 0.dp,
            windowInsets = NavigationBarDefaults.windowInsets
        ) {
            tabs.forEach { tab ->
                val selected = tab == currentTab
                NavigationBarItem(
                    selected = selected,
                    onClick = { onTabSelected(tab) },
                    icon = {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = stringResource(tab.titleRes)
                        )
                    },
                    label = {
                        Text(
                            text = stringResource(tab.titleRes),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = when {
                                    tabs.size >= 6 -> 8.5.sp
                                    tabs.size == 5 -> 9.5.sp
                                    else -> 11.5.sp
                                }
                            ),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = StudioColors.AccentOn,
                        selectedTextColor = StudioColors.Accent,
                        indicatorColor = StudioColors.Accent,
                        unselectedIconColor = StudioColors.TextMuted,
                        unselectedTextColor = StudioColors.TextMuted
                    ),
                    modifier = Modifier.testTag(tab.tag)
                )
            }
        }
    }
}

@Composable
private fun StudioNavigationRail(
    tabs: List<StudioTab>,
    currentTab: StudioTab,
    onTabSelected: (StudioTab) -> Unit
) {
    Row(modifier = Modifier.fillMaxHeight()) {
        NavigationRail(
            containerColor = StudioColors.Panel,
            windowInsets = NavigationRailDefaults.windowInsets,
            modifier = Modifier.fillMaxHeight()
        ) {
            Spacer(modifier = Modifier.height(16.dp))
            tabs.forEach { tab ->
                val selected = tab == currentTab
                NavigationRailItem(
                    selected = selected,
                    onClick = { onTabSelected(tab) },
                    icon = {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = stringResource(tab.titleRes)
                        )
                    },
                    label = {
                        Text(
                            text = stringResource(tab.titleRes),
                            style = MaterialTheme.typography.labelMedium
                        )
                    },
                    colors = NavigationRailItemDefaults.colors(
                        selectedIconColor = StudioColors.AccentOn,
                        selectedTextColor = StudioColors.Accent,
                        indicatorColor = StudioColors.Accent,
                        unselectedIconColor = StudioColors.TextMuted,
                        unselectedTextColor = StudioColors.TextMuted
                    ),
                    modifier = Modifier.testTag(tab.tag)
                )
            }
        }
        VerticalDivider(thickness = 1.dp, color = StudioColors.BorderLine)
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
