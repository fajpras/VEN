package com.ven.app.ui.navigation

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.ven.app.R
import com.ven.app.data.api.ApiClient
import com.ven.app.data.api.ApiLogin
import com.ven.app.data.api.ApiNotifikasi
import com.ven.app.data.api.SessionManager
import kotlinx.coroutines.launch
import com.ven.app.data.preference.AppLanguage
import com.ven.app.data.preference.OnboardingPreferences
import com.ven.app.data.preference.ThemePreferences
import com.ven.app.ui.components.feature.AccountSwitcherBottomSheet
import com.ven.app.ui.screens.ai.AiChatScreen
import com.ven.app.ui.screens.ai.AiChatViewModel
import com.ven.app.ui.screens.auth.ForgotPasswordEvent
import com.ven.app.ui.screens.auth.ForgotPasswordScreen
import com.ven.app.ui.screens.auth.ForgotPasswordViewModel
import com.ven.app.ui.screens.auth.LoginRoute
import com.ven.app.ui.screens.auth.RegisterRoute
import com.ven.app.ui.screens.auth.ResetPasswordScreen
import com.ven.app.ui.screens.auth.VerifyOtpScreen
import com.ven.app.ui.screens.create.exhibit.CreateExhibitTemplateScreen
import com.ven.app.ui.screens.create.exhibit.CreateExhibitViewModel
import com.ven.app.ui.screens.create.exhibit.edit.EditExhibitRoute
import com.ven.app.ui.screens.create.exhibit.info.CreateExhibitInfoScreen
import com.ven.app.ui.screens.unity.UnityLoadingScreen
import com.ven.app.ui.screens.create.post.CreatePostRoute
import com.ven.app.ui.screens.explore.ExploreScreen
import com.ven.app.ui.screens.explore.ExploreViewModel
import com.ven.app.ui.screens.explore.PostsFeedScreen
import com.ven.app.ui.screens.explore.UserPostsFeedRoute
import com.ven.app.ui.screens.home.HomeScreen
import com.ven.app.ui.screens.home.HomeUiState
import com.ven.app.ui.screens.home.HomeViewModel
import com.ven.app.ui.screens.home.toFeedItem
import com.ven.app.ui.screens.maintenance.MaintenanceScreen
import com.ven.app.ui.screens.update.ForceUpdateScreen
import com.ven.app.ui.screens.update.OptionalUpdateDialog
import com.ven.app.ui.screens.onboarding.InterestRoute
import com.ven.app.ui.screens.onboarding.IntroRoute
import com.ven.app.ui.screens.profile.ProfileScreen
import com.ven.app.ui.screens.profile.ProfileViewModel
import com.ven.app.ui.screens.profile.UserProfileDetailScreen
import com.ven.app.ui.screens.requestmeeting.RequestMeetingEvent
import com.ven.app.ui.screens.requestmeeting.RequestMeetingScreen
import com.ven.app.ui.screens.requestmeeting.RequestMeetingViewModel
import com.ven.app.ui.screens.schedule.ScheduleScreen
import com.ven.app.ui.screens.schedule.ScheduleViewModel
import com.ven.app.ui.screens.settings.AccountStatusRoute
import com.ven.app.ui.screens.settings.ChangeEmailRoute
import com.ven.app.ui.screens.settings.ChangeEmailViewModel
import com.ven.app.ui.screens.settings.ChangePasswordRoute
import com.ven.app.ui.screens.settings.HistoryScreen
import com.ven.app.ui.screens.settings.LanguageScreen
import com.ven.app.ui.screens.settings.ProfileSettingsRoute
import com.ven.app.ui.screens.settings.SettingsHelpScreen
import com.ven.app.ui.screens.settings.SettingsPrivacyScreen
import com.ven.app.ui.screens.settings.SettingsScreen
import com.ven.app.ui.screens.settings.SettingsSuccessPopup
import com.ven.app.ui.screens.settings.ThemeScreen
import com.ven.app.ui.screens.settings.VerifyEmailRoute
import com.ven.app.ui.screens.splash.SplashScreen

private const val SETTINGS_SUCCESS_POPUP_KEY = "settings_success_popup"
private const val SELECT_HOME_TAB_KEY = "select_home_tab"

internal fun isOwnUserId(clickedUserId: String, currentUserId: String?): Boolean {
    if (clickedUserId.isBlank()) return false
    return clickedUserId == "me" || (!currentUserId.isNullOrBlank() && clickedUserId == currentUserId)
}

@Composable
fun AppNavHost(
    showExplore: Boolean = false,
    navigateTo: String? = null,
    onNavigateToConsumed: () -> Unit = {},
    sessionExpiredTick: Int = 0,
) {
    val context = LocalContext.current
    val themePreferences = remember { ThemePreferences.getInstance(context) }
    val sessionManager = remember { SessionManager.getInstance(context) }
    val onboardingPreferences = remember { OnboardingPreferences.getInstance(context) }
    val coroutineScope = rememberCoroutineScope()
    val currentTheme by themePreferences.themeMode.collectAsStateWithLifecycle()
    var currentLanguage by remember { mutableStateOf(AppLanguage.current()) }

    val isLoggedIn by sessionManager.isLoggedInFlow.collectAsStateWithLifecycle()
    val activeUser by sessionManager.activeUser.collectAsStateWithLifecycle()
    val savedAccounts by sessionManager.savedAccounts.collectAsStateWithLifecycle()
    val activeUserId = activeUser?.idPengguna.orEmpty()
    var isAccountSwitcherOpen by remember { mutableStateOf(false) }
    val maintenanceState by ApiClient.maintenanceState.collectAsStateWithLifecycle()
    val appUpdateState by ApiClient.appUpdateState.collectAsStateWithLifecycle()
    var dismissedUpdateVersionCode by rememberSaveable { mutableStateOf(0) }

    LaunchedEffect(Unit) {
        ApiClient.checkAppStatus()
    }

    LifecycleResumeEffect(Unit) {
        val job = coroutineScope.launch {
            ApiClient.checkAppStatus()
        }
        onPauseOrDispose { job.cancel() }
    }

    val startDestination = if (showExplore) Screen.Home.route else Screen.Splash.route
    val navController = rememberNavController()
    val forgotViewModel: ForgotPasswordViewModel = viewModel()
    val homeViewModel: HomeViewModel = viewModel { HomeViewModel(autoLoad = false) }
    val exploreViewModel: ExploreViewModel = viewModel { ExploreViewModel(autoLoad = false) }
    val profileViewModel: ProfileViewModel = viewModel()
    val scheduleViewModel: ScheduleViewModel = viewModel { ScheduleViewModel(autoLoad = false) }
    val aiChatViewModel: AiChatViewModel = viewModel()
    val createExhibitViewModel: CreateExhibitViewModel = viewModel()
    val createExhibitState by createExhibitViewModel.uiState.collectAsStateWithLifecycle()
    val forgotState by forgotViewModel.uiState.collectAsStateWithLifecycle()
    val changeEmailViewModel: ChangeEmailViewModel = viewModel()

    LaunchedEffect(isLoggedIn, activeUserId) {
        if (isLoggedIn && activeUserId.isNotBlank()) {
            homeViewModel.onSessionReady(activeUserId)
            exploreViewModel.onSessionReady(activeUserId)
            profileViewModel.onSessionReady(activeUserId)
            scheduleViewModel.onSessionReady(activeUserId)
            aiChatViewModel.onSessionReady(activeUserId)
        } else if (!isLoggedIn) {
            homeViewModel.resetSession()
            exploreViewModel.resetSession()
            profileViewModel.resetSession()
            scheduleViewModel.resetSession()
            aiChatViewModel.resetSession()
        }
    }

    val refreshAllFeeds: () -> Unit = {
        homeViewModel.muatUlang(filterSeen = false)
        exploreViewModel.muatUlang(filterSeen = false)
        profileViewModel.refreshPostsAndExhibits()
    }

    val navigateToProfileOrOwnTab: (String) -> Unit = { clickedUserId ->
        val currentUserId = sessionManager.getUser()?.idPengguna
        if (isOwnUserId(clickedUserId, currentUserId)) {
            runCatching {
                navController.getBackStackEntry(Screen.Home.route)
                    .savedStateHandle[SELECT_HOME_TAB_KEY] = BottomNavTab.Profile.name
            }
            if (!navController.popBackStack(Screen.Home.route, inclusive = false)) {
                navController.navigate(Screen.Home.route) {
                    launchSingleTop = true
                }
            }
        } else if (clickedUserId.isNotBlank()) {
            navController.navigate(Screen.UserProfile.createRoute(clickedUserId))
        }
    }

    LaunchedEffect(Unit) {
        forgotViewModel.events.collect { event ->
            when (event) {
                ForgotPasswordEvent.NavigateToVerifyOtp -> {
                    navController.navigate(Screen.VerifyOtp.route)
                }
                ForgotPasswordEvent.NavigateToResetPassword -> {
                    navController.navigate(Screen.ResetPassword.route)
                }
                ForgotPasswordEvent.NavigateBackToVerifyOtp -> {
                    if (!navController.popBackStack(Screen.VerifyOtp.route, inclusive = false)) {
                        navController.navigate(Screen.VerifyOtp.route)
                    }
                }
                ForgotPasswordEvent.NavigateToLogin -> {
                    navController.navigate(Screen.Login.route) {
                        popUpTo(Screen.Login.route) { inclusive = true }
                    }
                }
                ForgotPasswordEvent.NavigateToHome -> {
                    navController.navigate(Screen.Home.route) {
                        popUpTo(Screen.Login.route) { inclusive = true }
                    }
                }
            }
        }
    }

    LaunchedEffect(sessionExpiredTick) {
        if (sessionExpiredTick > 0) {
            navController.navigate(Screen.Login.route) {
                popUpTo(0) { inclusive = true }
                launchSingleTop = true
            }
        }
    }

    LaunchedEffect(navigateTo, isLoggedIn) {
        val target = navigateTo?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        if (isLoggedIn) {
            when (target) {
                com.ven.app.util.FcmTokenManager.NAV_NOTIFICATIONS -> {
                    navController.navigate(Screen.Notifications.route) {
                        launchSingleTop = true
                    }
                }
                com.ven.app.util.FcmTokenManager.NAV_SCHEDULE -> {
                    runCatching {
                        navController.getBackStackEntry(Screen.Home.route)
                            .savedStateHandle[SELECT_HOME_TAB_KEY] = BottomNavTab.Schedule.name
                    }
                    if (!navController.popBackStack(Screen.Home.route, inclusive = false)) {
                        navController.navigate(Screen.Home.route) {
                            launchSingleTop = true
                        }
                    }
                }
            }
            onNavigateToConsumed()
        }
    }

    NavHost(
        navController = navController,
        startDestination = startDestination,
        enterTransition = { fadeIn(tween(220)) },
        exitTransition = { fadeOut(tween(180)) },
        popEnterTransition = { fadeIn(tween(180)) },
        popExitTransition = { fadeOut(tween(220)) },
    ) {
        composable(Screen.Splash.route) {
            SplashScreen(
                onSplashFinished = {
                    val introDone = onboardingPreferences.isIntroDone()
                    if (isLoggedIn && !introDone) {
                        // Pengguna lama yang sudah login tidak perlu melihat intro.
                        onboardingPreferences.markIntroDone()
                    }
                    val target = StartDestinationResolver.resolve(
                        showExplore = showExplore,
                        isLoggedIn = isLoggedIn,
                        introDone = introDone,
                    )
                    navController.navigate(target.route) {
                        popUpTo(Screen.Splash.route) { inclusive = true }
                        launchSingleTop = true
                    }
                },
            )
        }

        composable(Screen.Intro.route) {
            IntroRoute(
                onFinished = {
                    val target = if (isLoggedIn) Screen.Home else Screen.Login
                    if (target == Screen.Home) {
                        homeViewModel.muatUlang(filterSeen = false)
                        exploreViewModel.muatUlang(filterSeen = false)
                    }
                    navController.navigate(target.route) {
                        popUpTo(Screen.Intro.route) { inclusive = true }
                    }
                },
            )
        }

        composable(Screen.Login.route) {
            val canGoBack = navController.previousBackStackEntry != null
            LoginRoute(
                onNavigateToHome = {
                    navController.navigate(Screen.Home.route) {
                        popUpTo(0) { inclusive = true }
                        launchSingleTop = true
                    }
                },
                onNavigateToOnboarding = {
                    navController.navigate(Screen.OnboardingInterest.route) {
                        popUpTo(0) { inclusive = true }
                        launchSingleTop = true
                    }
                },
                onNavigateToRegister = {
                    navController.navigate(Screen.Register.route)
                },
                onForgotPassword = {
                    forgotViewModel.resetFlow()
                    navController.navigate(Screen.ForgotPassword.route)
                },
                onBackClick = if (canGoBack) {
                    { navController.popBackStack() }
                } else {
                    null
                },
            )
        }

        composable(Screen.Register.route) {
            val canGoBack = navController.previousBackStackEntry != null
            RegisterRoute(
                onNavigateToOnboarding = {
                    navController.navigate(Screen.OnboardingInterest.route) {
                        popUpTo(Screen.Register.route) { inclusive = true }
                    }
                },
                onNavigateToHome = {
                    homeViewModel.muatUlang(filterSeen = false)
                    exploreViewModel.muatUlang(filterSeen = false)
                    navController.navigate(Screen.Home.route) {
                        popUpTo(0) { inclusive = true }
                    }
                },
                onNavigateToLogin = {
                    if (!navController.popBackStack()) {
                        navController.navigate(Screen.Login.route) {
                            popUpTo(Screen.Register.route) { inclusive = true }
                        }
                    }
                },
                onBackClick = if (canGoBack) {
                    { navController.popBackStack() }
                } else {
                    null
                },
            )
        }

        composable(Screen.OnboardingInterest.route) {
            InterestRoute(
                onFinished = {
                    sessionManager.getUser()?.let { pengguna ->
                        sessionManager.updateUser(pengguna.copy(onboardingSelesai = true))
                    }
                    homeViewModel.muatUlang(filterSeen = false)
                    exploreViewModel.muatUlang(filterSeen = false)
                    navController.navigate(Screen.Home.route) {
                        popUpTo(0) { inclusive = true }
                    }
                },
                onSessionExpired = {
                    navController.navigate(Screen.Login.route) {
                        popUpTo(0) { inclusive = true }
                    }
                },
            )
        }

        composable(Screen.ForgotPassword.route) {
            ForgotPasswordScreen(
                state = forgotState,
                onEmailChange = forgotViewModel::onEmailChange,
                onSendOtpClick = forgotViewModel::sendOtp,
                onBackClick = { navController.popBackStack() },
            )
        }

        composable(Screen.VerifyOtp.route) {
            VerifyOtpScreen(
                state = forgotState,
                onOtpChange = forgotViewModel::onOtpChange,
                onVerifyClick = forgotViewModel::verifyOtp,
                onResendClick = forgotViewModel::resendOtp,
                onBackClick = { navController.popBackStack() },
            )
        }

        composable(Screen.ResetPassword.route) {
            ResetPasswordScreen(
                state = forgotState,
                onNewPasswordChange = forgotViewModel::onNewPasswordChange,
                onConfirmPasswordChange = forgotViewModel::onConfirmPasswordChange,
                onResetClick = { forgotViewModel.resetPassword(toHome = false) },
                onBackClick = { navController.popBackStack() },
                onResendOtpClick = forgotViewModel::resendOtpFromResetScreen,
            )
        }

        composable(Screen.Home.route) { homeBackStackEntry ->
            val requestedTabName by homeBackStackEntry.savedStateHandle
                .getStateFlow<String?>(SELECT_HOME_TAB_KEY, null)
                .collectAsStateWithLifecycle()
            val requestedTab = remember(requestedTabName) {
                requestedTabName?.let { name ->
                    runCatching { BottomNavTab.valueOf(name) }.getOrNull()
                }
            }

            MainHomeScreen(
                homeViewModel = homeViewModel,
                exploreViewModel = exploreViewModel,
                profileViewModel = profileViewModel,
                scheduleViewModel = scheduleViewModel,
                aiChatViewModel = aiChatViewModel,
                initialTab = if (showExplore) BottomNavTab.Explore else BottomNavTab.Home,
                requestedTab = requestedTab,
                onRequestedTabConsumed = {
                    homeBackStackEntry.savedStateHandle[SELECT_HOME_TAB_KEY] = null
                },
                onRequestMeetingClick = { postId ->
                    navController.navigate(Screen.RequestMeeting.createRoute(postId))
                },
                onNavigateToSettings = {
                    navController.navigate(Screen.Settings.route)
                },
                onNavigateToPostsFeed = { postId, userId ->
                    navController.navigate(Screen.PostsFeed.createRoute(postId = postId, userId = userId))
                },
                onNavigateToCreatePost = {
                    navController.navigate(Screen.CreatePost.route)
                },
                onNavigateToExhibitEditor = { id ->
                    navController.navigate(Screen.CreateExhibitEditor.createRoute(id.ifBlank { "template01" }))
                },
                onNavigateToEditExhibit = { exhibitId ->
                    navController.navigate(Screen.EditExhibit.createRoute(exhibitId))
                },
                onNavigateToEditExhibit3d = { exhibitId, title ->
                    navController.navigate(
                        Screen.CreateExhibitEditor.createRoute(
                            templateId = "template01",
                            title = title,
                            editRoomId = exhibitId.toString(),
                        ),
                    )
                },
                onNavigateToExhibitViewer = { id, roomId ->
                    navController.navigate(Screen.ViewExhibit.createRoute(id, roomId))
                },
                onNavigateToUserProfile = navigateToProfileOrOwnTab,
                onNavigateToScheduleHistory = {
                    navController.navigate(Screen.SettingsHistory.route)
                },
                onNavigateToNotifications = {
                    navController.navigate(Screen.Notifications.route)
                },
                onSwitchAccountClick = {
                    isAccountSwitcherOpen = true
                },
            )
        }

        composable(Screen.Notifications.route) {
            com.ven.app.ui.screens.notifications.NotificationListScreen(
                onBackClick = { navController.popBackStack() },
                onOpenScheduleDeepLink = { _ ->
                    navController.popBackStack()
                },
            )
        }

        composable(Screen.CreatePost.route) {
            CreatePostRoute(
                onCloseClick = { navController.popBackStack() },
                onPostSuccess = {
                    refreshAllFeeds()
                    navController.popBackStack()
                },
                onPlaceInExhibition = { exhibitId, templateId, exhibitTitle, tipe, placement ->
                    refreshAllFeeds()
                    com.ven.app.util.UnityLauncher.pendingArtworkPlacement = placement
                    navController.navigate(
                        Screen.CreateExhibitEditor.createRoute(
                            templateId = templateId,
                            title = exhibitTitle,
                            tipe = tipe,
                            editRoomId = exhibitId.toString(),
                        ),
                    ) {
                        popUpTo(Screen.CreatePost.route) { inclusive = true }
                    }
                },
                onNavigateToExhibit = {
                    navController.navigate(Screen.CreateExhibit.route) {
                        popUpTo(Screen.CreatePost.route) { inclusive = true }
                        launchSingleTop = true
                    }
                },
            )
        }

        composable(
            route = Screen.EditPost.route,
            arguments = listOf(
                navArgument("postId") {
                    type = NavType.StringType
                    defaultValue = ""
                },
            ),
        ) { backStackEntry ->
            val postId = backStackEntry.arguments?.getString("postId").orEmpty()
            CreatePostRoute(
                editingPostId = postId,
                onCloseClick = { navController.popBackStack() },
                onPostSuccess = {
                    refreshAllFeeds()
                    navController.popBackStack()
                },
                onNavigateToExhibit = {},
            )
        }

        composable(
            route = Screen.EditExhibit.route,
            arguments = listOf(
                navArgument("exhibitId") {
                    type = NavType.StringType
                    defaultValue = ""
                },
            ),
        ) { backStackEntry ->
            val exhibitId = backStackEntry.arguments?.getString("exhibitId").orEmpty()
            EditExhibitRoute(
                exhibitId = exhibitId,
                onBackClick = { navController.popBackStack() },
                onSaved = {
                    refreshAllFeeds()
                    navController.popBackStack()
                },
                onOpen3dEditor = { templateId, title, tipe, bannerUrl ->
                    navController.navigate(
                        Screen.CreateExhibitEditor.createRoute(
                            templateId = templateId,
                            title = title,
                            bannerUrl = bannerUrl,
                            tipe = tipe,
                            editRoomId = exhibitId,
                        ),
                    )
                },
            )
        }

        composable(Screen.CreateExhibit.route) {
            CreateExhibitTemplateScreen(
                viewModel = createExhibitViewModel,
                onCloseClick = {
                    createExhibitViewModel.clearTemporaryData()
                    navController.popBackStack()
                },
                onNavigateToPost = {
                    createExhibitViewModel.clearTemporaryData()
                    navController.navigate(Screen.CreatePost.route) {
                        popUpTo(Screen.CreateExhibit.route) { inclusive = true }
                        launchSingleTop = true
                    }
                },
                onTemplateSelected = { _ ->
                    navController.navigate(Screen.CreateExhibitInfo.route)
                },
            )
        }

        composable(Screen.CreateExhibitInfo.route) {
            val context = LocalContext.current
            CreateExhibitInfoScreen(
                state = createExhibitState,
                onCloseClick = {
                    navController.popBackStack()
                },
                onTitleChange = createExhibitViewModel::onTitleChange,
                onDescriptionChange = createExhibitViewModel::onDescriptionChange,
                onBannerSelected = createExhibitViewModel::onBannerSelected,
                onNextClick = {
                    createExhibitViewModel.validateAndProceedToEditor(context) {
                        val latest = createExhibitViewModel.uiState.value
                        val template = latest.selectedTemplate ?: latest.templates.firstOrNull() ?: createExhibitState.selectedTemplate ?: createExhibitState.templates.first()
                        val finalTemplateId = template.unityTemplateId.ifBlank { template.id }

                        var resolvedBanner = latest.bannerUrl
                        if (resolvedBanner.isBlank()) {
                            latest.bannerUri?.let { bannerUri ->
                                try {
                                    val cacheBanner = java.io.File(context.cacheDir, "exhibit_banner_preview.jpg")
                                    context.contentResolver.openInputStream(bannerUri)?.use { input ->
                                        cacheBanner.outputStream().use { output -> input.copyTo(output) }
                                    }
                                    resolvedBanner = cacheBanner.absolutePath
                                } catch (_: Exception) {}
                            }
                        }

                        navController.navigate(
                            Screen.CreateExhibitEditor.createRoute(
                                templateId = finalTemplateId,
                                title = latest.title,
                                description = latest.description,
                                bannerUrl = resolvedBanner,
                                tipe = template.tipe,
                            )
                        )
                    }
                },
                onNavigateToPost = {
                    createExhibitViewModel.clearTemporaryData()
                    navController.navigate(Screen.CreatePost.route) {
                        popUpTo(Screen.CreateExhibit.route) { inclusive = true }
                        launchSingleTop = true
                    }
                },
            )
        }

        composable(
            route = Screen.CreateExhibitEditor.route,
            arguments = listOf(
                navArgument("templateId") {
                    type = NavType.StringType
                    defaultValue = "template01"
                },
                navArgument("title") {
                    type = NavType.StringType
                    defaultValue = ""
                },
                navArgument("description") {
                    type = NavType.StringType
                    defaultValue = ""
                },
                navArgument("bannerUrl") {
                    type = NavType.StringType
                    defaultValue = ""
                },
                navArgument("tipe") {
                    type = NavType.StringType
                    defaultValue = "kecil"
                },
                navArgument("editRoomId") {
                    type = NavType.StringType
                    defaultValue = ""
                },
            ),
        ) { backStackEntry ->
            val templateId = backStackEntry.arguments?.getString("templateId") ?: "template01"
            val title = backStackEntry.arguments?.getString("title") ?: ""
            val description = backStackEntry.arguments?.getString("description") ?: ""
            val bannerUrl = backStackEntry.arguments?.getString("bannerUrl") ?: ""
            val tipe = backStackEntry.arguments?.getString("tipe") ?: "kecil"
            val editRoomId = backStackEntry.arguments?.getString("editRoomId").orEmpty()
            UnityLoadingScreen(
                targetId = templateId,
                title = title,
                description = description,
                bannerUrl = bannerUrl,
                tipe = tipe,
                isEditor = true,
                editRoomId = editRoomId,
                onBackClick = {
                    createExhibitViewModel.clearTemporaryData()
                    refreshAllFeeds()
                    if (!navController.popBackStack(Screen.Home.route, inclusive = false)) {
                        navController.navigate(Screen.Home.route) {
                            popUpTo(0)
                        }
                    }
                },
            )
        }

        composable(
            route = Screen.ViewExhibit.route,
            arguments = listOf(
                navArgument("exhibitId") {
                    type = NavType.StringType
                    defaultValue = ""
                },
                navArgument("roomId") {
                    type = NavType.IntType
                    defaultValue = -1
                },
            ),
        ) { backStackEntry ->
            val exhibitId = backStackEntry.arguments?.getString("exhibitId") ?: ""
            val roomId = backStackEntry.arguments?.getInt("roomId")?.takeIf { it > 0 }
            UnityLoadingScreen(
                targetId = exhibitId,
                isEditor = false,
                roomId = roomId,
                onBackClick = {
                    refreshAllFeeds()
                    navController.popBackStack()
                },
            )
        }

        composable(
            route = Screen.PostsFeed.route,
            arguments = listOf(
                navArgument("postId") {
                    type = NavType.StringType
                    defaultValue = ""
                },
                navArgument("userId") {
                    type = NavType.StringType
                    defaultValue = ""
                },
            ),
        ) { backStackEntry ->
            val postId = backStackEntry.arguments?.getString("postId").orEmpty()
            val userId = backStackEntry.arguments?.getString("userId").orEmpty()
            val exploreFeed by exploreViewModel.uiState.collectAsStateWithLifecycle()
            val homeFeed by homeViewModel.uiState.collectAsStateWithLifecycle()
            val finalPosts = when {
                userId.isNotBlank() -> emptyList()
                else -> (exploreFeed.feedPosts + homeFeed.posts.map { it.toFeedItem() }).distinctBy { it.id }
            }

            if (userId.isNotBlank()) {
                UserPostsFeedRoute(
                    userId = userId,
                    initialPostId = postId.ifBlank { null },
                    onBackClick = { navController.popBackStack() },
                    onRequestMeetingClick = { id ->
                        navController.navigate(Screen.RequestMeeting.createRoute(id))
                    },
                    onView3dClick = { id ->
                        navController.navigate(Screen.ViewExhibit.createRoute(id))
                    },
                    onUserClick = navigateToProfileOrOwnTab,
                    onEditPostClick = { editPostId ->
                        navController.navigate(Screen.EditPost.createRoute(editPostId))
                    },
                    profileViewModel = profileViewModel,
                )
            } else {
                PostsFeedScreen(
                    posts = finalPosts,
                    isRefreshing = exploreFeed.isRefreshing || homeFeed.isRefreshing,
                    onRefresh = {
                        exploreViewModel.muatUlang(filterSeen = true)
                        homeViewModel.muatUlang(filterSeen = true)
                    },
                    onBackClick = { navController.popBackStack() },
                    onRequestMeetingClick = { id ->
                        navController.navigate(Screen.RequestMeeting.createRoute(id))
                    },
                    onView3dClick = { id ->
                        navController.navigate(Screen.ViewExhibit.createRoute(id))
                    },
                    initialPostId = postId.ifBlank { null },
                    onUserClick = navigateToProfileOrOwnTab,
                )
            }
        }

        composable(
            route = Screen.UserProfile.route,
            arguments = listOf(
                navArgument("userId") {
                    type = NavType.StringType
                    defaultValue = ""
                },
            ),
        ) { backStackEntry ->
            val userId = backStackEntry.arguments?.getString("userId").orEmpty()
            UserProfileDetailScreen(
                userId = userId,
                onBackClick = { navController.popBackStack() },
                onMediaClick = { media ->
                    navController.navigate(Screen.PostsFeed.createRoute(postId = media.id, userId = userId))
                },
                onExhibitClick = { exhibitId ->
                    navController.navigate(Screen.ViewExhibit.createRoute(exhibitId))
                },
            )
        }

        composable(Screen.AiChat.route) {
            AiChatScreen(
                onTabSelected = { tab ->
                    when (tab) {
                        BottomNavTab.Home -> navController.navigate(Screen.Home.route)
                        BottomNavTab.Schedule -> navController.navigate(Screen.Schedule.route)
                        BottomNavTab.Explore -> navController.navigate(Screen.Explore.route)
                        BottomNavTab.Profile -> navController.navigate(Screen.Profile.route)
                        BottomNavTab.Ai -> { }
                    }
                },
                onOpenExhibition = { exhibitId ->
                    navController.navigate(Screen.ViewExhibit.createRoute(exhibitId))
                },
                onOpenArtwork = { artworkId ->
                    navController.navigate(Screen.PostsFeed.createRoute(postId = artworkId))
                },
                viewModel = aiChatViewModel,
            )
        }

        composable(Screen.RequestMeeting.route) { backStackEntry ->
            val postId = backStackEntry.arguments?.getString("postId").orEmpty()
            val requestViewModel: RequestMeetingViewModel = viewModel()
            val requestState by requestViewModel.uiState.collectAsStateWithLifecycle()

            LaunchedEffect(postId) {
                requestViewModel.setTargetId(postId)
            }

            LaunchedEffect(Unit) {
                requestViewModel.events.collect { event ->
                    when (event) {
                        RequestMeetingEvent.RequestSuccess -> {
                            scheduleViewModel.refresh()
                            navController.popBackStack()
                        }
                    }
                }
            }

            RequestMeetingScreen(
                state = requestState,
                onBackClick = { navController.popBackStack() },
                onDaySelected = requestViewModel::onDaySelected,
                onPrevMonth = requestViewModel::onPrevMonth,
                onNextMonth = requestViewModel::onNextMonth,
                onHourChange = requestViewModel::onHourChange,
                onMinuteChange = requestViewModel::onMinuteChange,
                onDurationSelected = requestViewModel::onDurationSelected,
                onMessageChange = requestViewModel::onMessageChange,
                onSendRequestClick = requestViewModel::sendRequest,
            )
        }

        composable(Screen.Settings.route) { backStackEntry ->
            val successPopupName by backStackEntry.savedStateHandle
                .getStateFlow<String?>(SETTINGS_SUCCESS_POPUP_KEY, null)
                .collectAsStateWithLifecycle()
            val successPopup = remember(successPopupName) {
                successPopupName?.let { name ->
                    runCatching { SettingsSuccessPopup.valueOf(name) }.getOrNull()
                }
            }

            var isLoggingOut by remember { mutableStateOf(false) }
            var logoutError by remember { mutableStateOf<String?>(null) }

            SettingsScreen(
                onBackClick = { navController.popBackStack() },
                onNavigateToProfile = { navController.navigate(Screen.SettingsProfile.route) },
                onNavigateToChangeEmail = { navController.navigate(Screen.SettingsEmail.route) },
                onNavigateToChangePassword = { navController.navigate(Screen.SettingsPassword.route) },
                onNavigateToAccountStatus = { navController.navigate(Screen.SettingsAccountStatus.route) },
                onNavigateToHistory = { navController.navigate(Screen.SettingsHistory.route) },
                onNavigateToTheme = { navController.navigate(Screen.SettingsTheme.route) },
                onNavigateToLanguage = { navController.navigate(Screen.SettingsLanguage.route) },
                onNavigateToPrivacyPolicy = { navController.navigate(Screen.SettingsPrivacy.route) },
                onNavigateToHelp = { navController.navigate(Screen.SettingsHelp.route) },
                isLoggingOut = isLoggingOut,
                logoutError = logoutError,
                onDismissLogoutError = { logoutError = null },
                successPopup = successPopup,
                onDismissSuccessPopup = {
                    backStackEntry.savedStateHandle[SETTINGS_SUCCESS_POPUP_KEY] = null
                },
                onSwitchAccountClick = {
                    isAccountSwitcherOpen = true
                },
                onAddAccountClick = {
                    navController.navigate(Screen.Login.route) {
                        launchSingleTop = true
                    }
                },
                onLogoutConfirmed = {
                    if (isLoggingOut) return@SettingsScreen
                    if (!com.ven.app.util.NetworkMonitor.isInternetAvailable(context)) {
                        logoutError = com.ven.app.core.localization.AppStrings.get(R.string.error_logout_offline)
                        return@SettingsScreen
                    }
                    coroutineScope.launch {
                        isLoggingOut = true
                        logoutError = null
                        val result = ApiLogin.logout()
                        val isExpiredOnServer =
                            (result.exceptionOrNull() as? com.ven.app.data.api.ApiHttpException)?.statusCode == 401
                        if (result.isSuccess || isExpiredOnServer) {
                            isLoggingOut = false
                            sessionManager.clearSession()
                            navController.navigate(Screen.Login.route) {
                                popUpTo(0) { inclusive = true }
                            }
                        } else {
                            isLoggingOut = false
                            logoutError = result.exceptionOrNull()?.message?.takeIf { it.isNotBlank() }
                                ?: com.ven.app.core.localization.AppStrings.get(R.string.error_logout_offline)
                        }
                    }
                },
            )
        }

        composable(Screen.SettingsProfile.route) {
            ProfileSettingsRoute(
                onBackClick = { navController.popBackStack() },
                onSaved = { navController.popBackStack() },
                onSessionExpired = {
                    navController.navigate(Screen.Login.route) {
                        popUpTo(0) { inclusive = true }
                    }
                },
            )
        }

        composable(Screen.SettingsEmail.route) {
            ChangeEmailRoute(
                viewModel = changeEmailViewModel,
                onBackClick = { navController.popBackStack() },
                onOtpSent = {
                    navController.navigate(Screen.SettingsVerifyEmail.route)
                },
            )
        }

        composable(
            route = Screen.SettingsVerifyEmail.route,
            arguments = listOf(
                navArgument("email") {
                    type = NavType.StringType
                    defaultValue = ""
                },
            ),
        ) {
            VerifyEmailRoute(
                viewModel = changeEmailViewModel,
                onBackClick = { navController.popBackStack() },
                onVerified = {
                    runCatching {
                        navController.getBackStackEntry(Screen.Settings.route)
                            .savedStateHandle[SETTINGS_SUCCESS_POPUP_KEY] =
                            SettingsSuccessPopup.EmailChanged.name
                    }
                    changeEmailViewModel.resetState()
                    navController.popBackStack(Screen.Settings.route, inclusive = false)
                },
            )
        }

        composable(Screen.SettingsPassword.route) {
            ChangePasswordRoute(
                onBackClick = { navController.popBackStack() },
                onSaved = {
                    navController.previousBackStackEntry
                        ?.savedStateHandle
                        ?.set(SETTINGS_SUCCESS_POPUP_KEY, SettingsSuccessPopup.PasswordChanged.name)
                    navController.popBackStack()
                },
            )
        }

        composable(Screen.SettingsTheme.route) {
            ThemeScreen(
                currentTheme = currentTheme,
                onThemeSelected = { newTheme ->
                    themePreferences.setThemeMode(newTheme)
                },
                onBackClick = { navController.popBackStack() },
            )
        }

        composable(Screen.SettingsLanguage.route) {
            LanguageScreen(
                currentLanguage = currentLanguage,
                onLanguageSelected = { language ->
                    currentLanguage = language
                    AppLanguage.select(language)
                },
                onBackClick = { navController.popBackStack() },
            )
        }

        composable(Screen.SettingsAccountStatus.route) {
            AccountStatusRoute(
                onBackClick = { navController.popBackStack() },
                onDeactivated = {
                    sessionManager.clearSession()
                    navController.navigate(Screen.Login.route) {
                        popUpTo(0) { inclusive = true }
                    }
                },
            )
        }

        composable(Screen.SettingsHistory.route) {
            com.ven.app.ui.screens.history.PrivateHistoryScreen(
                onBackClick = { navController.popBackStack() },
            )
        }

        composable(Screen.SettingsPrivacy.route) {
            SettingsPrivacyScreen(
                onBackClick = { navController.popBackStack() },
            )
        }

        composable(Screen.SettingsHelp.route) {
            SettingsHelpScreen(
                onBackClick = { navController.popBackStack() },
                onNavigateToChangePassword = { navController.navigate(Screen.SettingsPassword.route) },
                onNavigateToChangeEmail = { navController.navigate(Screen.SettingsEmail.route) },
                onNavigateToAccountStatus = { navController.navigate(Screen.SettingsAccountStatus.route) },
            )
        }
    }

    if (isAccountSwitcherOpen) {
        AccountSwitcherBottomSheet(
            accounts = savedAccounts,
            activeAccountId = activeUserId,
            onSelectAccount = { account ->
                isAccountSwitcherOpen = false
                if (account.idPengguna != activeUserId || !isLoggedIn) {
                    val switched = sessionManager.switchAccount(account.idPengguna)
                    if (switched) {
                        if (!navController.popBackStack(Screen.Home.route, inclusive = false)) {
                            navController.navigate(Screen.Home.route) {
                                popUpTo(0) { inclusive = true }
                                launchSingleTop = true
                            }
                        }
                    } else {
                        navController.navigate(Screen.Login.route) {
                            popUpTo(0) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                }
            },
            onAddAccount = {
                isAccountSwitcherOpen = false
                navController.navigate(Screen.Login.route) {
                    launchSingleTop = true
                }
            },
            onRemoveAccount = { account ->
                sessionManager.removeSavedAccount(account.idPengguna)
            },
            onDismissRequest = { isAccountSwitcherOpen = false },
        )
    }

    if (maintenanceState.active) {
        MaintenanceScreen(
            message = maintenanceState.message,
            startsAt = maintenanceState.startsAt,
            endsAt = maintenanceState.endsAt,
            onRetry = { ApiClient.checkAppStatus() },
        )
    } else if (appUpdateState.forceUpdate) {
        ForceUpdateScreen(
            state = appUpdateState,
            onRetry = { ApiClient.checkAppStatus() },
        )
    } else if (
        appUpdateState.updateAvailable &&
        dismissedUpdateVersionCode < appUpdateState.latestVersionCode
    ) {
        OptionalUpdateDialog(
            state = appUpdateState,
            onDismiss = { dismissedUpdateVersionCode = appUpdateState.latestVersionCode },
        )
    }
}

@Composable
fun MainHomeScreen(
    homeViewModel: HomeViewModel = viewModel(),
    exploreViewModel: ExploreViewModel = viewModel(),
    profileViewModel: ProfileViewModel = viewModel(),
    scheduleViewModel: ScheduleViewModel = viewModel(),
    aiChatViewModel: AiChatViewModel = viewModel(),
    uiState: HomeUiState = HomeUiState(),
    initialTab: BottomNavTab = BottomNavTab.Home,
    requestedTab: BottomNavTab? = null,
    onRequestedTabConsumed: () -> Unit = {},
    onRequestMeetingClick: (postId: String) -> Unit = {},
    onNavigateToSettings: () -> Unit = {},
    onNavigateToPostsFeed: (postId: String, userId: String) -> Unit = { _, _ -> },
    onNavigateToCreatePost: () -> Unit = {},
    onNavigateToExhibitEditor: (templateIdOrExhibitId: String) -> Unit = {},
    onNavigateToEditExhibit: (exhibitId: String) -> Unit = {},
    onNavigateToEditExhibit3d: (exhibitId: String, title: String) -> Unit = { _, _ -> },
    onNavigateToExhibitViewer: (exhibitId: String, roomId: Int?) -> Unit = { _, _ -> },
    onNavigateToUserProfile: (userId: String) -> Unit = {},
    onNavigateToScheduleHistory: () -> Unit = {},
    onNavigateToNotifications: () -> Unit = {},
    onSwitchAccountClick: () -> Unit = {},
) {
    val context = LocalContext.current
    val sessionManager = remember { SessionManager.getInstance(context) }
    var currentTab by rememberSaveable { mutableStateOf(initialTab) }
    val homeListState = rememberLazyListState()
    val exploreGridState = rememberLazyGridState()
    val scope = rememberCoroutineScope()
    var lastHomeTapTime by remember { mutableStateOf(0L) }
    var lastExploreTapTime by remember { mutableStateOf(0L) }
    val profileState by profileViewModel.uiState.collectAsStateWithLifecycle()
    val liveHomeState by homeViewModel.uiState.collectAsStateWithLifecycle()
    var unreadNotifications by remember { mutableStateOf(0) }

    val refreshUnreadNotifications: () -> Unit = {
        if (sessionManager.isLoggedIn()) {
            scope.launch {
                ApiNotifikasi.getNotifikasi(page = 1, perPage = 1).onSuccess {
                    unreadNotifications = it.unreadCount
                }
            }
        } else {
            unreadNotifications = 0
        }
    }

    LaunchedEffect(Unit) {
        refreshUnreadNotifications()
    }

    LaunchedEffect(requestedTab) {
        if (requestedTab != null) {
            currentTab = requestedTab
            onRequestedTabConsumed()
        }
    }

    val handleUserClick: (String) -> Unit = { clickedUserId ->
        val currentUserId = sessionManager.getUser()?.idPengguna
        if (isOwnUserId(clickedUserId, currentUserId)) {
            currentTab = BottomNavTab.Profile
        } else if (clickedUserId.isNotBlank()) {
            onNavigateToUserProfile(clickedUserId)
        }
    }

    LaunchedEffect(currentTab) {
        if (currentTab == BottomNavTab.Home) {
            refreshUnreadNotifications()
            if (liveHomeState.posts.isEmpty() && !liveHomeState.isLoading) {
                homeViewModel.muatUlang(filterSeen = false)
            }
        }
        if (currentTab == BottomNavTab.Profile && profileState.profile == null) {
            profileViewModel.muat()
        }
    }

    LifecycleResumeEffect(Unit) {
        refreshUnreadNotifications()
        if (currentTab == BottomNavTab.Home && liveHomeState.posts.isEmpty() && !liveHomeState.isLoading) {
            homeViewModel.muatUlang(filterSeen = false)
        }
        if (currentTab == BottomNavTab.Profile) {
            profileViewModel.refreshPostsAndExhibits()
        }
        onPauseOrDispose { }
    }

    val handleCreateClick = {
        onNavigateToCreatePost()
    }

    Crossfade(
        targetState = currentTab,
        animationSpec = tween(durationMillis = 200),
        label = "MainHomeScreenTabCrossfade",
    ) { tab ->
        when (tab) {
            BottomNavTab.Home -> {
                HomeScreen(
                    uiState = liveHomeState,
                    listState = homeListState,
                    onTabSelected = { currentTab = it },
                    onTabReselected = { reselectedTab ->
                        if (reselectedTab == BottomNavTab.Home) {
                            val now = System.currentTimeMillis()
                            if (now - lastHomeTapTime <= 450L) {
                                scope.launch {
                                    homeListState.animateScrollToItem(0)
                                }
                                homeViewModel.muatUlang(filterSeen = true)
                                lastHomeTapTime = 0L
                            } else {
                                lastHomeTapTime = now
                                scope.launch {
                                    homeListState.animateScrollToItem(0)
                                }
                            }
                        }
                    },
                    onRefresh = { homeViewModel.muatUlang(filterSeen = true) },
                    onCreateClick = handleCreateClick,
                    onSettingsClick = onNavigateToSettings,
                    onRequestMeetingClick = onRequestMeetingClick,
                    onView3dClick = { pameranId -> pameranId?.let { onNavigateToExhibitViewer(it, null) } ?: onNavigateToExhibitViewer("tpl_small", null) },
                    onBannerClick = { eventId -> onNavigateToExhibitViewer(eventId, null) },
                    onLoadMore = homeViewModel::loadNextChunk,
                    onUserClick = handleUserClick,
                    onNotificationClick = onNavigateToNotifications,
                    unreadNotificationCount = unreadNotifications,
                )
            }
            BottomNavTab.Schedule -> {
                ScheduleScreen(
                    onTabSelected = { currentTab = it },
                    onHistoryClick = onNavigateToScheduleHistory,
                    viewModel = scheduleViewModel,
                    onJoinRoom = { exhibitId, roomId ->
                        onNavigateToExhibitViewer(exhibitId?.ifBlank { "4" } ?: "4", roomId)
                    },
                )
            }
            BottomNavTab.Ai -> {
                AiChatScreen(
                    onTabSelected = { currentTab = it },
                    onOpenExhibition = { exhibitId -> onNavigateToExhibitViewer(exhibitId, null) },
                    onOpenArtwork = { artworkId -> onNavigateToPostsFeed(artworkId, "") },
                    viewModel = aiChatViewModel,
                )
            }
            BottomNavTab.Explore -> {
                ExploreScreen(
                    onTabSelected = { currentTab = it },
                    gridState = exploreGridState,
                    onTabReselected = { reselectedTab ->
                        if (reselectedTab == BottomNavTab.Explore) {
                            val now = System.currentTimeMillis()
                            if (now - lastExploreTapTime <= 450L) {
                                scope.launch {
                                    exploreGridState.animateScrollToItem(0)
                                }
                                exploreViewModel.muatUlang(filterSeen = true)
                                lastExploreTapTime = 0L
                            } else {
                                lastExploreTapTime = now
                                scope.launch {
                                    exploreGridState.animateScrollToItem(0)
                                }
                            }
                        }
                    },
                    onRefresh = { exploreViewModel.muatUlang(filterSeen = true) },
                    onMediaClick = { media -> onNavigateToPostsFeed(media.id, "") },
                    onExhibitClick = { exhibit -> onNavigateToExhibitViewer(exhibit.id, null) },
                    onAccountClick = handleUserClick,
                    viewModel = exploreViewModel,
                )
            }
            BottomNavTab.Profile -> {
                ProfileScreen(
                    uiState = profileState,
                    onTabSelected = { currentTab = it },
                    onCreateClick = handleCreateClick,
                    onMenuClick = onNavigateToSettings,
                    onProfileTabChange = profileViewModel::pilihTab,
                    onSkillSheetToggle = profileViewModel::aturSkillSheet,
                    onRetryClick = profileViewModel::muat,
                    onMediaClick = { media ->
                        if (profileState.selectedTab == com.ven.app.ui.screens.profile.ProfileTab.Exhibits) {
                            onNavigateToExhibitViewer(media.id, null)
                        } else {
                            onNavigateToPostsFeed(media.id, "me")
                        }
                    },
                    onEditExhibitInfoClick = onNavigateToEditExhibit,
                    onEditExhibit3dClick = onNavigateToEditExhibit3d,
                    onDeleteExhibitClick = profileViewModel::hapusPameran,
                    onSwitchAccountClick = onSwitchAccountClick,
                )
            }
        }
    }
}
