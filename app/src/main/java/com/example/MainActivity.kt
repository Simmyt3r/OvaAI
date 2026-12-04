package com.example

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
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.School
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.attemptAutoSignIn
import com.example.auth.authStateFlow
import com.example.auth.signOut
import com.example.data.StudioRepository
import com.example.paystack.PaystackRepository
import com.example.processing.BatchExportManager
import com.example.processing.PhotoFilterEngine
import com.example.ui.AccountPlansScreen
import com.example.ui.AdminDashboardScreen
import com.example.ui.AuthScreen
import com.example.ui.BatchStudioScreen
import com.example.ui.HistoryScreen
import com.example.ui.StudioToastBanner
import com.example.ui.TutorialsScreen
import com.example.ui.theme.BatchFilterStudioTheme
import com.example.ui.theme.StudioColors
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
    History(R.string.nav_history, Icons.Rounded.History, "nav_tab_history"),
    Account(R.string.nav_account, Icons.Rounded.Person, "nav_tab_account"),
    Admin(R.string.nav_admin, Icons.Rounded.AdminPanelSettings, "nav_tab_admin")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(StudioColors.Background.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(StudioColors.Background.toArgb())
        )

        setContent {
            BatchFilterStudioTheme {
                AppRoot()
            }
        }
    }
}

@Composable
private fun AppRoot() {
    val context = LocalContext.current
    val credentialManager = remember(context) { CredentialManager.create(context) }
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
        AuthScreen(onAuthSuccess = {})
    } else {
        key(signedInUser.uid) {
            AuthenticatedStudioShell(
                user = signedInUser,
                credentialManager = credentialManager
            )
        }
    }
}

@Composable
private fun AuthenticatedStudioShell(
    user: FirebaseUser,
    credentialManager: CredentialManager
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val scope = rememberCoroutineScope()

    val repository = remember(appContext) {
        val dbId = appContext.getString(R.string.firestore_database_id)
        StudioRepository(FirebaseFirestore.getInstance(dbId))
    }
    val paystackRepository = remember(appContext) {
        PaystackRepository(
            backendUrlProvider = { appContext.getString(R.string.paystack_backend_url) }
        )
    }

    val isAdmin by remember(user.uid, user.email, user.isEmailVerified) {
        repository.observeIsAdmin(user)
    }.collectAsStateWithLifecycle(initialValue = repository.isBootstrappedAdmin(user))

    LaunchedEffect(user.uid) {
        repository.ensureUserAccount(user)
    }

    val viewModel: BatchFilterViewModel = viewModel(
        key = user.uid,
        factory = viewModelFactory {
            initializer {
                BatchFilterViewModel(
                    filterEngine = PhotoFilterEngine(appContext),
                    exportManager = BatchExportManager(appContext),
                    repository = repository,
                    paystackRepository = paystackRepository,
                    cacheRootDir = appContext.cacheDir,
                    currentUserId = user.uid,
                    userEmail = user.email ?: ""
                )
            }
        }
    )

    val adminViewModel: AdminViewModel? = if (isAdmin) {
        viewModel(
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
    val paystackCheckoutState by viewModel.paystackCheckoutState.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    var currentTab by rememberSaveable { mutableStateOf(StudioTab.Studio) }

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
                    putExtra(Intent.EXTRA_TEXT, "$readyCount edited photo(s)")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                val chooser = Intent.createChooser(
                    shareIntent,
                    context.getString(R.string.share_chooser_title)
                )
                context.startActivity(chooser)
            }
        }

        launch {
            viewModel.shareRecipeEvents.collect { recipeSummary ->
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "OvaAI Look Recipe")
                    putExtra(Intent.EXTRA_TEXT, recipeSummary)
                }
                val chooser = Intent.createChooser(
                    shareIntent,
                    context.getString(R.string.share_look_recipe)
                )
                context.startActivity(chooser)
            }
        }

        launch {
            viewModel.scrollToProgressEvents.collect {
                delay(50)
                val state = viewModel.uiState.value
                val baseBeforeProgress = 5 + if (state.photos.isNotEmpty()) 1 else 0
                val visibleProgressIdx = listState.layoutInfo.visibleItemsInfo
                    .firstOrNull { it.key == "progress_panel" }?.index
                if (visibleProgressIdx == null) {
                    listState.animateScrollToItem(baseBeforeProgress)
                }
            }
        }

        launch {
            viewModel.scrollToExportEvents.collect {
                delay(50)
                val state = viewModel.uiState.value
                val baseBeforeProgress = 5 + if (state.photos.isNotEmpty()) 1 else 0
                val fallbackExportIdx = baseBeforeProgress + if (state.progress.visible) 1 else 0
                val visibleExportIdx = listState.layoutInfo.visibleItemsInfo
                    .firstOrNull { it.key == "step_03_export" }?.index
                listState.animateScrollToItem(visibleExportIdx ?: fallbackExportIdx)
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
                ActivityResultContracts.PickVisualMedia.ImageOnly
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
                                Color(0x263B3CE0),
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
                                onApplyBatch = viewModel::applyBatch,
                                onCancelWork = viewModel::cancelActiveWork,
                                onSaveToGallery = viewModel::saveToGallery,
                                onExportZip = viewModel::exportZip
                            )
                        }

                        StudioTab.Tutorials -> {
                            TutorialsScreen(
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
                                paystackCheckoutState = paystackCheckoutState,
                                isPaystackConfigured = viewModel.isPaystackConfigured,
                                isUsingBackendProxy = viewModel.isUsingBackendProxy,
                                isClaimingReferral = isClaimingReferral,
                                onSelectPlan = viewModel::selectSubscriptionPlan,
                                onToggleAutoRenewal = viewModel::toggleAutoRenewal,
                                onVerifyCheckout = viewModel::verifyPaystackCheckout,
                                onReopenCheckout = viewModel::reopenPaystackCheckout,
                                onDismissCheckout = viewModel::dismissPaystackCheckout,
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
                                fontSize = if (tabs.size > 4) 10.sp else 11.5.sp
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
