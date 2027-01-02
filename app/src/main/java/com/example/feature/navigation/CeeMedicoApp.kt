package com.example.feature.navigation

import android.annotation.SuppressLint
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.core.design.CeeCard
import com.example.core.design.CeeMedicoTheme
import com.example.core.design.LocalIsOnline
import com.example.data.di.AppContainer
import com.example.domain.model.AccountStatus
import com.example.domain.model.ExamModule
import com.example.feature.analytics.AnalyticsScreen
import com.example.feature.auth.AuthScreen
import com.example.feature.auth.BlockedAccessScreen
import com.example.feature.auth.GoogleSignInHelper
import com.example.feature.bookmarks.BookmarksScreen
import com.example.feature.cards.StudyCardReaderScreen
import com.example.feature.cards.StudyCardsScreen
import com.example.feature.cards.StudyCardsViewModel
import com.example.feature.dashboard.DashboardScreen
import com.example.feature.dashboard.DashboardViewModel
import com.example.feature.history.HistoryScreen
import com.example.feature.leaderboard.LeaderboardScreen
import com.example.feature.mistakes.MistakesScreen
import com.example.feature.mock.MockConfigScreen
import com.example.feature.mock.MockExamScreen
import com.example.feature.mock.MockExamViewModel
import com.example.feature.mock.MockResultScreen
import com.example.feature.practice.PracticeHubScreen
import com.example.feature.practice.PracticeSessionScreen
import com.example.feature.practice.PracticeViewModel
import com.example.feature.profile.ProfileScreen
import com.example.feature.pyq.DailyPyqScreen
import com.example.feature.pyq.PyqBankScreen
import com.example.feature.schedule.ScheduleScreen
import com.example.feature.session.SessionViewModel
import com.example.feature.settings.MoreHubScreen
import com.example.feature.settings.SettingsScreen
import com.example.feature.subscription.SubscriptionScreen
import com.example.core.common.NotificationsHelper
import com.example.domain.model.AppUpdateEvaluator
import com.example.domain.model.AppUpdateStatus
import com.example.feature.update.AppUpdatePromptDialog
import kotlinx.coroutines.launch

private data class TopLevelTab<T : Any>(
    val route: T,
    val label: String,
    val icon: ImageVector,
    val tag: String
)

private val TOP_LEVEL_TABS = listOf(
    TopLevelTab(DashboardRoute, "Home", Icons.Rounded.Home, "nav_home"),
    TopLevelTab(PracticeRoute, "Practice", Icons.Rounded.Quiz, "nav_practice"),
    TopLevelTab(MockRoute, "Mock", Icons.Rounded.Timer, "nav_mock"),
    TopLevelTab(StudyCardsRoute, "Cards", Icons.Rounded.MenuBook, "nav_cards"),
    TopLevelTab(MoreRoute, "More", Icons.Rounded.Apps, "nav_more")
)

@Composable
fun CeeMedicoApp(
    container: AppContainer,
    pendingDeepLinkRoute: String?,
    onDeepLinkConsumed: () -> Unit
) {
    val authUid by container.authRepository.authUserIdFlow.collectAsStateWithLifecycle(
        initialValue = container.firebaseService.auth.currentUser?.uid
    )
    val settings by container.preferences.settingsFlow.collectAsStateWithLifecycle(
        initialValue = com.example.core.datastore.UserSettings()
    )

    val isOnline by container.connectivityMonitor.isOnlineFlow.collectAsStateWithLifecycle(
        initialValue = container.connectivityMonitor.isCurrentlyOnline()
    )

    val appContext = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val observedUpdateStatus by container.appUpdateRepository.observeUpdateStatus()
        .collectAsStateWithLifecycle(initialValue = AppUpdateStatus.Checking)
    var manualUpdateStatus by remember { mutableStateOf<AppUpdateStatus?>(null) }
    var isRecheckingUpdate by remember { mutableStateOf(false) }
    var dismissedOptionalUpdateVersion by remember { mutableStateOf<String?>(null) }
    var lastNotifiedVersionKey by remember { mutableStateOf<String?>(null) }

    val effectiveUpdateStatus = manualUpdateStatus ?: observedUpdateStatus

    LaunchedEffect(observedUpdateStatus) {
        if (observedUpdateStatus !is AppUpdateStatus.Checking) {
            manualUpdateStatus = null
        }
    }

    LaunchedEffect(effectiveUpdateStatus) {
        val available = effectiveUpdateStatus as? AppUpdateStatus.UpdateAvailable ?: return@LaunchedEffect
        val versionKey = "${available.config.latestVersionName}_${available.config.latestVersionCode}"
        if (lastNotifiedVersionKey != versionKey) {
            lastNotifiedVersionKey = versionKey
            val targetUrl = AppUpdateEvaluator.sanitizeDownloadUrl(available.config.downloadUrl)
            NotificationsHelper.showUpdateNotification(
                context = appContext,
                title = available.config.title,
                body = "${available.config.message} Tap to download from $targetUrl",
                downloadUrl = targetUrl
            )
        }
    }

    val performManualUpdateCheck: (onResult: (String) -> Unit) -> Unit = { onResult ->
        scope.launch {
            isRecheckingUpdate = true
            val result = container.appUpdateRepository.checkForUpdate()
            manualUpdateStatus = result
            isRecheckingUpdate = false
            when (result) {
                is AppUpdateStatus.UpToDate -> {
                    dismissedOptionalUpdateVersion = null
                    onResult("You are using the latest version.")
                }
                is AppUpdateStatus.UpdateAvailable -> {
                    dismissedOptionalUpdateVersion = null
                    onResult("New update available! Please update the app.")
                }
                is AppUpdateStatus.CheckUnavailable -> onResult(result.reason)
                AppUpdateStatus.Checking -> Unit
            }
        }
    }

    CeeMedicoTheme(
        themeMode = settings.themeMode,
        accentPreset = settings.accentPreset
    ) {
        CompositionLocalProvider(LocalIsOnline provides isOnline) {
            if (authUid.isNullOrBlank()) {
                AuthScreen(
                    authRepository = container.authRepository,
                    onAuthenticated = {}
                )
            } else {
                val uid = authUid!!
                key(uid) {
                    AuthenticatedAppShell(
                        uid = uid,
                        container = container,
                        pendingDeepLinkRoute = pendingDeepLinkRoute,
                        onDeepLinkConsumed = onDeepLinkConsumed,
                        onCheckForUpdate = performManualUpdateCheck
                    )
                }
            }

            val updateAvailable = effectiveUpdateStatus as? AppUpdateStatus.UpdateAvailable
            val updateKey = updateAvailable?.let {
                "${it.config.latestVersionName}_${it.config.latestVersionCode}"
            }
            if (updateAvailable != null && (updateAvailable.config.forceUpdate || dismissedOptionalUpdateVersion != updateKey)) {
                AppUpdatePromptDialog(
                    status = updateAvailable,
                    isRechecking = isRecheckingUpdate,
                    onRecheck = {
                        scope.launch {
                            isRecheckingUpdate = true
                            manualUpdateStatus = container.appUpdateRepository.checkForUpdate()
                            isRecheckingUpdate = false
                        }
                    },
                    onDismissLater = if (!updateAvailable.config.forceUpdate) {
                        { dismissedOptionalUpdateVersion = updateKey }
                    } else {
                        null
                    }
                )
            }
        }
    }
}

@SuppressLint("UnusedBoxWithConstraintsScope")
@Composable
private fun AuthenticatedAppShell(
    uid: String,
    container: AppContainer,
    pendingDeepLinkRoute: String?,
    onDeepLinkConsumed: () -> Unit,
    onCheckForUpdate: (onResult: (String) -> Unit) -> Unit
) {
    val context: Context = LocalContext.current.applicationContext
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val scope = rememberCoroutineScope()

    val performSignOut: () -> Unit = {
        GoogleSignInHelper.signOut(credentialManager, scope)
    }

    val sessionViewModel: SessionViewModel = viewModel(
        key = "session_$uid",
        factory = viewModelFactory {
            initializer { SessionViewModel(container, context, uid) }
        }
    )
    val dashboardViewModel: DashboardViewModel = viewModel(
        key = "dashboard_$uid",
        factory = viewModelFactory {
            initializer { DashboardViewModel(container, uid) }
        }
    )
    val practiceViewModel: PracticeViewModel = viewModel(
        key = "practice_$uid",
        factory = viewModelFactory {
            initializer { PracticeViewModel(container, uid) }
        }
    )
    val mockExamViewModel: MockExamViewModel = viewModel(
        key = "mock_$uid",
        factory = viewModelFactory {
            initializer { MockExamViewModel(container, uid) }
        }
    )
    val studyCardsViewModel: StudyCardsViewModel = viewModel(
        key = "cards_$uid",
        factory = viewModelFactory {
            initializer { StudyCardsViewModel(container, uid) }
        }
    )

    val session by sessionViewModel.state.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    var showSubscriptionPrompt by remember { mutableStateOf(false) }

    LaunchedEffect(session.profile) {
        mockExamViewModel.setProfile(session.profile)
    }

    LaunchedEffect(pendingDeepLinkRoute) {
        val target = pendingDeepLinkRoute ?: return@LaunchedEffect
        when (target) {
            "daily_pyq" -> navController.navigate(DailyPyqRoute)
            "schedule" -> navController.navigate(ScheduleRoute)
            "subscription" -> navController.navigate(SubscriptionRoute)
            "dashboard" -> navController.navigate(DashboardRoute) {
                popUpTo(navController.graph.findStartDestination().id) { inclusive = false }
                launchSingleTop = true
            }
        }
        onDeepLinkConsumed()
    }

    if (session.access.status == AccountStatus.BLOCKED) {
        BlockedAccessScreen(
            email = session.profile.email,
            reason = session.access.statusBannerMessage,
            onSignOut = performSignOut
        )
        return
    }

    fun requirePremiumOrRun(action: () -> Unit) {
        if (session.access.canAccessPremiumContent) {
            action()
        } else {
            showSubscriptionPrompt = true
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val isFullScreenSession = currentDestination?.let { dest ->
        dest.hasRoute<PracticeSessionRoute>() ||
            dest.hasRoute<MockExamRoute>() ||
            dest.hasRoute<StudyCardReaderRoute>()
    } ?: false

    val isTopLevel = currentDestination?.let { dest ->
        TOP_LEVEL_TABS.any { tab -> dest.hasRoute(tab.route::class) }
    } ?: true

    val showNavigationChrome = !isFullScreenSession && isTopLevel

    fun navigateTopLevel(route: Any) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = if (isFullScreenSession) WindowInsets(0, 0, 0, 0) else WindowInsets.safeDrawing,
            bottomBar = {
                if (showNavigationChrome && !useRail) {
                    NavigationBar {
                        TOP_LEVEL_TABS.forEach { tab ->
                            val selected = currentDestination?.hasRoute(tab.route::class) == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTopLevel(tab.route) },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (showNavigationChrome && useRail) {
                    NavigationRail(
                        modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing)
                    ) {
                        TOP_LEVEL_TABS.forEach { tab ->
                            val selected = currentDestination?.hasRoute(tab.route::class) == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopLevel(tab.route) },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("${tab.tag}_rail")
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = DashboardRoute,
                        modifier = if (useRail && !isFullScreenSession) {
                            Modifier.widthIn(max = 960.dp)
                        } else {
                            Modifier.fillMaxSize()
                        }
                    ) {
                        composable<DashboardRoute> {
                            DashboardScreen(
                                session = session,
                                viewModel = dashboardViewModel,
                                lastSyncedLabel = sessionViewModel.formattedLastSynced(),
                                onSelectModule = { sessionViewModel.selectModule(it) },
                                onToggleTheme = { sessionViewModel.toggleQuickTheme() },
                                onSyncNow = { sessionViewModel.syncNow() },
                                onOpenProfile = { navController.navigate(ProfileRoute) },
                                onOpenNotifications = { navController.navigate(ScheduleRoute) },
                                onOpenSubscription = { navController.navigate(SubscriptionRoute) },
                                onStartMockExam = { navigateTopLevel(MockRoute) },
                                onResumeActiveExam = {
                                    requirePremiumOrRun {
                                        mockExamViewModel.restoreSavedExam(session.selectedModule) {
                                            navController.navigate(MockExamRoute)
                                        }
                                    }
                                },
                                onOpenPractice = { navigateTopLevel(PracticeRoute) },
                                onOpenStudyCards = { navigateTopLevel(StudyCardsRoute) },
                                onOpenDailyPyq = { navController.navigate(DailyPyqRoute) },
                                onOpenMistakes = { navController.navigate(MistakesRoute) },
                                onOpenLeaderboard = { navController.navigate(LeaderboardRoute) },
                                onOpenResult = { attemptId -> navController.navigate(MockResultRoute(attemptId)) }
                            )
                        }

                        composable<PracticeRoute> {
                            PracticeHubScreen(
                                module = session.selectedModule,
                                viewModel = practiceViewModel,
                                onLaunchSession = {
                                    requirePremiumOrRun { navController.navigate(PracticeSessionRoute) }
                                }
                            )
                        }

                        composable<PracticeSessionRoute> {
                            PracticeSessionScreen(
                                viewModel = practiceViewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable<MockRoute> {
                            MockConfigScreen(
                                selectedModule = session.selectedModule,
                                practiceViewModel = practiceViewModel,
                                mockExamViewModel = mockExamViewModel,
                                onSelectModule = { sessionViewModel.selectModule(it) },
                                onStartExam = {
                                    requirePremiumOrRun { navController.navigate(MockExamRoute) }
                                }
                            )
                        }

                        composable<MockExamRoute> {
                            MockExamScreen(
                                viewModel = mockExamViewModel,
                                onSubmitted = { attemptId ->
                                    navController.navigate(MockResultRoute(attemptId)) {
                                        popUpTo<MockExamRoute> { inclusive = true }
                                    }
                                },
                                onExitWithoutSubmit = { navController.popBackStack() }
                            )
                        }

                        composable<MockResultRoute> { backStackEntry ->
                            val route = backStackEntry.toRoute<MockResultRoute>()
                            MockResultScreen(
                                attemptId = route.attemptId,
                                viewModel = mockExamViewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable<StudyCardsRoute> {
                            StudyCardsScreen(
                                module = session.selectedModule,
                                studyCardsPathOverride = session.settings.studyCardsPathOverride,
                                viewModel = studyCardsViewModel,
                                onOpenCard = {
                                    requirePremiumOrRun { navController.navigate(StudyCardReaderRoute) }
                                }
                            )
                        }

                        composable<StudyCardReaderRoute> {
                            StudyCardReaderScreen(
                                bookmarkModule = session.selectedModule,
                                viewModel = studyCardsViewModel,
                                fontScale = session.settings.readerFontScale,
                                onFontScaleChange = { sessionViewModel.setReaderFontScale(it) },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable<MoreRoute> {
                            MoreHubScreen(
                                session = session,
                                onOpenDailyPyq = { navController.navigate(DailyPyqRoute) },
                                onOpenPyqBank = { navController.navigate(PyqBankRoute) },
                                onOpenMistakes = { navController.navigate(MistakesRoute) },
                                onOpenBookmarks = { navController.navigate(BookmarksRoute) },
                                onOpenAnalytics = { navController.navigate(AnalyticsRoute) },
                                onOpenLeaderboard = { navController.navigate(LeaderboardRoute) },
                                onOpenSchedule = { navController.navigate(ScheduleRoute) },
                                onOpenHistory = { navController.navigate(HistoryRoute) },
                                onOpenSubscription = { navController.navigate(SubscriptionRoute) },
                                onOpenProfile = { navController.navigate(ProfileRoute) },
                                onOpenSettings = { navController.navigate(SettingsRoute) }
                            )
                        }

                        composable<DailyPyqRoute> {
                            DailyPyqScreen(
                                module = session.selectedModule,
                                dashboardViewModel = dashboardViewModel,
                                mockExamViewModel = mockExamViewModel,
                                onStartQuiz = {
                                    requirePremiumOrRun { navController.navigate(MockExamRoute) }
                                },
                                onOpenLeaderboard = { navController.navigate(LeaderboardRoute) },
                                onOpenResult = { attemptId -> navController.navigate(MockResultRoute(attemptId)) },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable<PyqBankRoute> {
                            PyqBankScreen(
                                module = session.selectedModule,
                                container = container,
                                practiceViewModel = practiceViewModel,
                                onStartPractice = {
                                    requirePremiumOrRun { navController.navigate(PracticeSessionRoute) }
                                },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable<MistakesRoute> {
                            MistakesScreen(
                                uid = uid,
                                module = session.selectedModule,
                                container = container,
                                practiceViewModel = practiceViewModel,
                                onStartRevision = {
                                    requirePremiumOrRun { navController.navigate(PracticeSessionRoute) }
                                },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable<BookmarksRoute> {
                            BookmarksScreen(
                                uid = uid,
                                module = session.selectedModule,
                                container = container,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable<AnalyticsRoute> {
                            AnalyticsScreen(
                                uid = uid,
                                module = session.selectedModule,
                                container = container,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable<LeaderboardRoute> {
                            LeaderboardScreen(
                                uid = uid,
                                module = session.selectedModule,
                                container = container,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable<ScheduleRoute> {
                            ScheduleScreen(
                                module = session.selectedModule,
                                container = container,
                                mockExamViewModel = mockExamViewModel,
                                onStartScheduledExam = {
                                    requirePremiumOrRun { navController.navigate(MockExamRoute) }
                                },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable<HistoryRoute> {
                            HistoryScreen(
                                uid = uid,
                                module = session.selectedModule,
                                container = container,
                                onOpenResult = { attemptId -> navController.navigate(MockResultRoute(attemptId)) },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable<SubscriptionRoute> {
                            SubscriptionScreen(
                                session = session,
                                container = container,
                                onRefreshAccess = { sessionViewModel.syncNow() },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable<ProfileRoute> {
                            ProfileScreen(
                                session = session,
                                onSelectModule = { sessionViewModel.selectModule(it) },
                                onUpdatePublicName = { sessionViewModel.updatePublicName(it) },
                                onRefreshAccess = { sessionViewModel.syncNow() },
                                onDeleteAccount = { onErr -> sessionViewModel.deleteAccount(onErr) },
                                onClearActionMessage = { sessionViewModel.clearActionMessage() },
                                onOpenSubscription = { navController.navigate(SubscriptionRoute) },
                                onSignOut = performSignOut,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable<SettingsRoute> {
                            SettingsScreen(
                                session = session,
                                lastSyncedLabel = sessionViewModel.formattedLastSynced(),
                                onSelectModule = { sessionViewModel.selectModule(it) },
                                onThemeModeChange = { sessionViewModel.setThemeMode(it) },
                                onAccentPresetChange = { sessionViewModel.setAccentPreset(it) },
                                onFontScaleChange = { sessionViewModel.setReaderFontScale(it) },
                                onNotificationPrefChange = { d, e, s, a ->
                                    sessionViewModel.setNotificationPreference(d, e, s, a)
                                },
                                onAutoSyncChange = { sessionViewModel.setAutoSyncEnabled(it) },
                                onStudyPathOverrideChange = { sessionViewModel.setStudyCardsPathOverride(it) },
                                onSyncNow = { sessionViewModel.syncNow() },
                                onCheckForUpdate = onCheckForUpdate,
                                onSignOut = performSignOut,
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }
                }
            }
        }
    }

    if (session.needsCourseSelection) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Choose Your Examination Course") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Select your target exam track. Study Cards remain shared globally across all courses, while MCQs, mocks, analytics, and schedules filter to your chosen course.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    ExamModule.entries.forEach { mod ->
                        CeeCard(
                            onClick = { sessionViewModel.selectModule(mod) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("first_course_${mod.id}")
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(mod.displayName, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    mod.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { sessionViewModel.selectModule(ExamModule.NMCLE) }) {
                    Text("Continue with NMCLE")
                }
            }
        )
    }

    if (showSubscriptionPrompt) {
        AlertDialog(
            onDismissRequest = { showSubscriptionPrompt = false },
            title = { Text(session.access.statusBannerTitle) },
            text = {
                Text(
                    "${session.access.statusBannerMessage}\n\nYour 1-day free trial has ended or your payment is awaiting verification. Open Subscription & Plans to activate via WhatsApp or check status."
                )
            },
            confirmButton = {
                Button(onClick = {
                    showSubscriptionPrompt = false
                    navController.navigate(SubscriptionRoute)
                }) {
                    Text(
                        if (session.access.status == AccountStatus.PENDING) {
                            "Check Status"
                        } else {
                            "View Plans"
                        }
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showSubscriptionPrompt = false }) {
                    Text("Close")
                }
            }
        )
    }
}
