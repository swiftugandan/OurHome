package com.example

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.AiCoPilotRepository
import com.example.data.AppPreferences
import com.example.data.HouseholdRepository
import com.example.data.PreferencesRepository
import com.example.export.SpreadsheetBackupEngine
import com.example.firebase.configureAppCheck
import com.example.model.Household
import com.example.model.MemberRole
import com.example.model.ModuleType
import com.example.model.UiState
import com.example.notifications.CutoffReminderReceiver
import com.example.notifications.CutoffReminderScheduler
import com.example.share.IncomingSharePayload
import com.example.share.IncomingShareParser
import com.example.ui.auth.AuthScreen
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.example.ui.auth.HouseholdSetupScreen
import com.example.ui.auth.signOut
import com.example.ui.components.MainNavTab
import com.example.ui.components.OurHomeBottomBar
import com.example.ui.components.OurHomeNavRail
import com.example.ui.screens.BeneficiariesScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.InsightsScreen
import com.example.ui.screens.MembersScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.ProvidersScreen
import com.example.ui.screens.QuickCaptureScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SpreadsheetExportScreen
import com.example.ui.screens.TaskDetailScreen
import com.example.ui.theme.OurHomeTheme
import com.example.ui.viewmodel.HouseholdViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

object OurHomeRoutes {
    const val DASHBOARD = "dashboard"
    const val ALERTS = "alerts"
    const val INSIGHTS = "insights"
    const val SETTINGS = "settings"
    const val QUICK_CAPTURE = "quick_capture?module={module}&providerId={providerId}"
    const val TASK_DETAIL = "task_detail/{itemId}"
    const val PROVIDERS = "providers"
    const val BENEFICIARIES = "beneficiaries"
    const val MEMBERS = "members"
    const val SPREADSHEET_EXPORT = "spreadsheet_export"

    fun quickCapture(module: ModuleType = ModuleType.TODO, providerId: String? = null): String {
        val base = "quick_capture?module=${module.name}"
        return if (providerId.isNullOrBlank()) base else "$base&providerId=$providerId"
    }

    fun taskDetail(itemId: String): String = "task_detail/$itemId"
}

class MainActivity : ComponentActivity() {
    private var deepLinkItemId by mutableStateOf<String?>(null)
    private var pendingSharePayload by mutableStateOf<IncomingSharePayload?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        if (savedInstanceState == null) {
            handleIncomingIntent(intent)
        }
        enableEdgeToEdge()
        setContent {
            OurHomeRootApp(
                pendingDeepLinkItemId = deepLinkItemId,
                onConsumeDeepLink = { deepLinkItemId = null },
                pendingSharePayload = pendingSharePayload,
                onConsumeSharePayload = { pendingSharePayload = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(incoming: Intent?) {
        val itemId = incoming?.getStringExtra(CutoffReminderReceiver.EXTRA_ITEM_ID)
        if (!itemId.isNullOrBlank()) {
            deepLinkItemId = itemId
            return
        }
        if (IncomingShareParser.isSupportedIncomingIntent(incoming) && incoming != null) {
            val intentCopy = Intent(incoming)
            lifecycleScope.launch(Dispatchers.IO) {
                val extracted = IncomingShareParser.extractFromIntent(applicationContext, intentCopy)
                if (extracted != null) {
                    withContext(Dispatchers.Main) {
                        pendingSharePayload = extracted
                    }
                }
            }
        }
    }
}

@Composable
private fun OurHomeRootApp(
    pendingDeepLinkItemId: String?,
    onConsumeDeepLink: () -> Unit,
    pendingSharePayload: IncomingSharePayload?,
    onConsumeSharePayload: () -> Unit
) {
    val context = LocalContext.current
    val app = context.applicationContext as Application
    val prefsRepo = remember(app) { PreferencesRepository(app) }
    val prefs by prefsRepo.preferencesFlow.collectAsStateWithLifecycle(initialValue = AppPreferences())
    val darkTheme = prefs.darkModeOverride ?: isSystemInDarkTheme()

    val auth = remember { Firebase.auth }
    var currentUser by remember { mutableStateOf(auth.currentUser) }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    OurHomeTheme(darkTheme = darkTheme) {
        val user = currentUser
        if (user == null) {
            AuthScreen(
                onAuthSuccess = {
                    currentUser = auth.currentUser
                }
            )
        } else {
            key(user.uid) {
                AuthenticatedOurHomeShell(
                    app = app,
                    user = user,
                    preferencesRepository = prefsRepo,
                    pendingDeepLinkItemId = pendingDeepLinkItemId,
                    onConsumeDeepLink = onConsumeDeepLink,
                    pendingSharePayload = pendingSharePayload,
                    onConsumeSharePayload = onConsumeSharePayload,
                    onSignedOut = {
                        currentUser = null
                    }
                )
            }
        }
    }
}

@Composable
private fun AuthenticatedOurHomeShell(
    app: Application,
    user: FirebaseUser,
    preferencesRepository: PreferencesRepository,
    pendingDeepLinkItemId: String?,
    onConsumeDeepLink: () -> Unit,
    pendingSharePayload: IncomingSharePayload?,
    onConsumeSharePayload: () -> Unit,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: HouseholdViewModel = viewModel(
        key = user.uid,
        factory = viewModelFactory {
            initializer {
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                HouseholdViewModel(
                    repository = HouseholdRepository(db = db, auth = Firebase.auth),
                    aiRepository = AiCoPilotRepository(),
                    preferencesRepository = preferencesRepository,
                    reminderScheduler = CutoffReminderScheduler(app),
                    backupEngine = SpreadsheetBackupEngine(app),
                    currentUserId = user.uid
                )
            }
        }
    )

    val snackbarHostState = remember { SnackbarHostState() }
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val userProfileState by viewModel.userProfileState.collectAsStateWithLifecycle()
    val activeHouseholdId by viewModel.activeHouseholdId.collectAsStateWithLifecycle()
    val householdState by viewModel.householdState.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    val handleSignOut: () -> Unit = {
        signOut(
            credentialManager = credentialManager,
            scope = scope,
            onSignOutComplete = onSignedOut
        )
    }

    val loadedHousehold = (householdState as? UiState.Success)?.data

    when {
        userProfileState is UiState.Loading -> {
            LoadingWorkspaceBox()
        }
        userProfileState is UiState.Error -> {
            val err = (userProfileState as UiState.Error).message
            Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { padding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(24.dp)
                    )
                }
            }
        }
        activeHouseholdId.isNullOrBlank() -> {
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets(0, 0, 0, 0)
            ) { _ ->
                HouseholdSetupScreen(
                    userDisplayName = user.displayName?.substringBefore(" ") ?: "Friend",
                    isBusy = isBusy,
                    onCreateHousehold = { name -> viewModel.createHousehold(name) },
                    onJoinHousehold = { code -> viewModel.joinHousehold(code) },
                    onScanQrBitmap = { bmp -> viewModel.extractInviteCode(bmp) },
                    onSignOut = handleSignOut
                )
            }
        }
        householdState is UiState.Loading && loadedHousehold == null -> {
            LoadingWorkspaceBox()
        }
        householdState is UiState.Error -> {
            val err = (householdState as UiState.Error).message
            Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { padding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Unable to open household",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                        Button(onClick = { viewModel.leaveHousehold() }) {
                            Text("Create or Join Another Home")
                        }
                        OutlinedButton(onClick = handleSignOut) {
                            Text("Sign Out")
                        }
                    }
                }
            }
        }
        loadedHousehold == null -> {
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets(0, 0, 0, 0)
            ) { _ ->
                HouseholdSetupScreen(
                    userDisplayName = user.displayName?.substringBefore(" ") ?: "Friend",
                    isBusy = isBusy,
                    onCreateHousehold = { name -> viewModel.createHousehold(name) },
                    onJoinHousehold = { code -> viewModel.joinHousehold(code) },
                    onScanQrBitmap = { bmp -> viewModel.extractInviteCode(bmp) },
                    onSignOut = handleSignOut
                )
            }
        }
        else -> {
            HouseholdNavShell(
                viewModel = viewModel,
                household = loadedHousehold,
                snackbarHostState = snackbarHostState,
                pendingDeepLinkItemId = pendingDeepLinkItemId,
                onConsumeDeepLink = onConsumeDeepLink,
                pendingSharePayload = pendingSharePayload,
                onConsumeSharePayload = onConsumeSharePayload,
                onSignOut = handleSignOut
            )
        }
    }
}

@Composable
private fun LoadingWorkspaceBox() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center
    ) {
        CircularProgressIndicator()
    }
}

@Composable
private fun HouseholdNavShell(
    viewModel: HouseholdViewModel,
    household: Household,
    snackbarHostState: SnackbarHostState,
    pendingDeepLinkItemId: String?,
    onConsumeDeepLink: () -> Unit,
    pendingSharePayload: IncomingSharePayload?,
    onConsumeSharePayload: () -> Unit,
    onSignOut: () -> Unit
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val membersList by viewModel.members.collectAsStateWithLifecycle()
    val role by viewModel.currentMemberRole.collectAsStateWithLifecycle()

    LaunchedEffect(pendingDeepLinkItemId) {
        if (!pendingDeepLinkItemId.isNullOrBlank()) {
            navController.navigate(OurHomeRoutes.taskDetail(pendingDeepLinkItemId))
            onConsumeDeepLink()
        }
    }

    val shellContext = LocalContext.current

    LaunchedEffect(pendingSharePayload, membersList) {
        val share = pendingSharePayload ?: return@LaunchedEffect
        if (membersList.isEmpty()) return@LaunchedEffect
        onConsumeSharePayload()
        if (role == MemberRole.READ_ONLY) {
            viewModel.showMessage(shellContext.getString(R.string.shared_email_readonly_error))
        } else {
            viewModel.receiveIncomingShare(share)
            navController.navigate(
                OurHomeRoutes.quickCapture(viewModel.filters.value.moduleType)
            ) {
                launchSingleTop = true
            }
        }
    }

    val unreadCount = notifications.count { !it.read }
    val canCreate = role != MemberRole.READ_ONLY

    val currentTab = when (currentRoute) {
        OurHomeRoutes.ALERTS -> MainNavTab.ALERTS
        OurHomeRoutes.INSIGHTS -> MainNavTab.INSIGHTS
        OurHomeRoutes.SETTINGS -> MainNavTab.SETTINGS
        else -> MainNavTab.HOME
    }

    val showChrome = currentRoute in setOf(
        OurHomeRoutes.DASHBOARD,
        OurHomeRoutes.ALERTS,
        OurHomeRoutes.INSIGHTS,
        OurHomeRoutes.SETTINGS
    )

    fun navigateTopTab(tab: MainNavTab) {
        val target = when (tab) {
            MainNavTab.HOME -> OurHomeRoutes.DASHBOARD
            MainNavTab.ALERTS -> OurHomeRoutes.ALERTS
            MainNavTab.INSIGHTS -> OurHomeRoutes.INSIGHTS
            MainNavTab.SETTINGS -> OurHomeRoutes.SETTINGS
        }
        navController.navigate(target) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            contentWindowInsets = if (showChrome) ScaffoldDefaults.contentWindowInsets else WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (showChrome && !isWideScreen) {
                    OurHomeBottomBar(
                        currentTab = currentTab,
                        unreadAlertsCount = unreadCount,
                        canCreate = canCreate,
                        onSelectTab = { navigateTopTab(it) },
                        onQuickCaptureClick = {
                            navController.navigate(
                                OurHomeRoutes.quickCapture(viewModel.filters.value.moduleType)
                            )
                        }
                    )
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (showChrome) Modifier.padding(innerPadding) else Modifier)
            ) {
                if (showChrome && isWideScreen) {
                    OurHomeNavRail(
                        currentTab = currentTab,
                        unreadAlertsCount = unreadCount,
                        canCreate = canCreate,
                        onSelectTab = { navigateTopTab(it) },
                        onQuickCaptureClick = {
                            navController.navigate(
                                OurHomeRoutes.quickCapture(viewModel.filters.value.moduleType)
                            )
                        }
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = OurHomeRoutes.DASHBOARD,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        composable(OurHomeRoutes.DASHBOARD) {
                            DashboardScreen(
                                viewModel = viewModel,
                                household = household,
                                onOpenTask = { itemId ->
                                    navController.navigate(OurHomeRoutes.taskDetail(itemId))
                                },
                                onOpenQuickCapture = { module ->
                                    navController.navigate(OurHomeRoutes.quickCapture(module))
                                },
                                onOpenInsights = { navigateTopTab(MainNavTab.INSIGHTS) },
                                onOpenSettings = { navigateTopTab(MainNavTab.SETTINGS) }
                            )
                        }

                        composable(OurHomeRoutes.ALERTS) {
                            NotificationsScreen(
                                viewModel = viewModel,
                                onOpenTask = { itemId ->
                                    navController.navigate(OurHomeRoutes.taskDetail(itemId))
                                }
                            )
                        }

                        composable(OurHomeRoutes.INSIGHTS) {
                            InsightsScreen(
                                viewModel = viewModel,
                                onOpenTask = { itemId ->
                                    navController.navigate(OurHomeRoutes.taskDetail(itemId))
                                }
                            )
                        }

                        composable(OurHomeRoutes.SETTINGS) {
                            SettingsScreen(
                                viewModel = viewModel,
                                household = household,
                                onOpenMembers = { navController.navigate(OurHomeRoutes.MEMBERS) },
                                onOpenBeneficiaries = { navController.navigate(OurHomeRoutes.BENEFICIARIES) },
                                onOpenProviders = { navController.navigate(OurHomeRoutes.PROVIDERS) },
                                onOpenSpreadsheetExport = { navController.navigate(OurHomeRoutes.SPREADSHEET_EXPORT) },
                                onSignOut = onSignOut
                            )
                        }

                        composable(
                            route = OurHomeRoutes.QUICK_CAPTURE,
                            arguments = listOf(
                                navArgument("module") {
                                    type = NavType.StringType
                                    defaultValue = ModuleType.TODO.name
                                },
                                navArgument("providerId") {
                                    type = NavType.StringType
                                    nullable = true
                                    defaultValue = null
                                }
                            )
                        ) { entry ->
                            val moduleName = entry.arguments?.getString("module")
                            val initialModule = runCatching {
                                ModuleType.valueOf(moduleName ?: ModuleType.TODO.name)
                            }.getOrDefault(ModuleType.TODO)
                            val providerId = entry.arguments?.getString("providerId")

                            QuickCaptureScreen(
                                viewModel = viewModel,
                                initialModule = initialModule,
                                preselectedProviderId = providerId,
                                onNavigateBack = { navController.popBackStack() },
                                onOpenProviders = { navController.navigate(OurHomeRoutes.PROVIDERS) }
                            )
                        }

                        composable(
                            route = OurHomeRoutes.TASK_DETAIL,
                            arguments = listOf(
                                navArgument("itemId") { type = NavType.StringType }
                            )
                        ) { entry ->
                            val itemId = entry.arguments?.getString("itemId").orEmpty()
                            TaskDetailScreen(
                                viewModel = viewModel,
                                itemId = itemId,
                                onNavigateBack = { navController.popBackStack() }
                            )
                        }

                        composable(OurHomeRoutes.PROVIDERS) {
                            ProvidersScreen(
                                viewModel = viewModel,
                                onNavigateBack = { navController.popBackStack() },
                                onUseProviderForTask = { providerId ->
                                    navController.navigate(
                                        OurHomeRoutes.quickCapture(
                                            module = viewModel.filters.value.moduleType,
                                            providerId = providerId
                                        )
                                    ) {
                                        popUpTo(OurHomeRoutes.DASHBOARD) {
                                            inclusive = false
                                        }
                                    }
                                }
                            )
                        }

                        composable(OurHomeRoutes.BENEFICIARIES) {
                            BeneficiariesScreen(
                                viewModel = viewModel,
                                onNavigateBack = { navController.popBackStack() }
                            )
                        }

                        composable(OurHomeRoutes.MEMBERS) {
                            MembersScreen(
                                viewModel = viewModel,
                                household = household,
                                onNavigateBack = { navController.popBackStack() }
                            )
                        }

                        composable(OurHomeRoutes.SPREADSHEET_EXPORT) {
                            SpreadsheetExportScreen(
                                viewModel = viewModel,
                                household = household,
                                onNavigateBack = { navController.popBackStack() }
                            )
                        }
                    }
                }
            }
        }
    }
}
