package com.apexdex.app.navigation

import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.DynamicFeed
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.AddBox
import androidx.compose.material.icons.rounded.DynamicFeed
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.apexdex.app.AppContainer
import com.apexdex.app.core.datastore.SessionState
import com.apexdex.app.feature.auth.AuthRoute
import com.apexdex.app.feature.auth.AuthViewModel
import com.apexdex.app.feature.dashboard.DashboardRoute
import com.apexdex.app.feature.dashboard.DashboardViewModel
import com.apexdex.app.feature.detail.ContentDetailRoute
import com.apexdex.app.feature.detail.ContentDetailViewModel
import com.apexdex.app.feature.explore.ExploreRoute
import com.apexdex.app.feature.explore.ExploreViewModel
import com.apexdex.app.feature.feed.FeedRoute
import com.apexdex.app.feature.feed.FeedViewModel
import com.apexdex.app.feature.notifications.NotificationsRoute
import com.apexdex.app.feature.notifications.NotificationsViewModel
import com.apexdex.app.feature.profile.CollectionDetailRoute
import com.apexdex.app.feature.profile.CollectionDetailViewModel
import com.apexdex.app.feature.profile.ProfileRoute
import com.apexdex.app.feature.profile.ProfileViewModel
import com.apexdex.app.feature.publish.PublishRoute
import com.apexdex.app.feature.publish.PublishViewModel
import com.apexdex.app.feature.social.MessagesRoute
import com.apexdex.app.feature.social.MessagesViewModel
import com.apexdex.app.ui.theme.ApexDexThemeTokens

object Routes {
    const val AUTH = "auth"
    const val FEED = "feed"
    const val EXPLORE = "explore"
    const val PUBLISH = "publish"
    const val PUBLISH_DRAFT = "publish/draft/{draftId}"
    const val PUBLISH_EDIT = "publish/edit/{contentId}"
    const val PROFILE_SELF = "profile_self"
    const val PROFILE_USER = "profile/{userId}"
    const val CONTENT_DETAIL = "contentDetail/{contentId}"
    const val DASHBOARD = "dashboard/{userId}"
    const val COLLECTION_DETAIL = "collectionDetail/{collectionId}"
    const val NOTIFICATIONS = "notifications"
    const val INBOX = "inbox"
    const val MESSAGES_THREAD = "messages/{otherUserId}"

    fun publishDraft(draftId: Long) = "publish/draft/$draftId"
    fun editContent(contentId: Int) = "publish/edit/$contentId"
    fun profile(userId: Int) = "profile/$userId"
    fun contentDetail(contentId: Int) = "contentDetail/$contentId"
    fun dashboard(userId: Int) = "dashboard/$userId"
    fun collectionDetail(collectionId: Int) = "collectionDetail/$collectionId"
    fun messagesThread(otherUserId: Int) = "messages/$otherUserId"
}

private data class BottomNavTab(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector
)

private val bottomNavTabs = listOf(
    BottomNavTab(Routes.FEED, "Feed", Icons.Outlined.DynamicFeed, Icons.Rounded.DynamicFeed),
    BottomNavTab(Routes.EXPLORE, "Explorar", Icons.Outlined.Search, Icons.Rounded.Search),
    BottomNavTab(Routes.PUBLISH, "Publicar", Icons.Outlined.AddBox, Icons.Rounded.AddBox),
    BottomNavTab(Routes.PROFILE_SELF, "Perfil", Icons.Outlined.PersonOutline, Icons.Rounded.Person)
)

@Composable
fun AppNavGraph(
    container: AppContainer,
    sessionState: SessionState,
    deepLinkUri: Uri? = null,
    onDeepLinkConsumed: () -> Unit = {}
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    var feedRetapTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(sessionState.hasEnteredApp, sessionState.isLoggedIn) {
        if (sessionState.hasEnteredApp && currentRoute == Routes.AUTH) {
            navController.navigate(Routes.FEED) {
                popUpTo(Routes.AUTH) { inclusive = true }
            }
        } else if (!sessionState.hasEnteredApp && currentRoute != null && currentRoute != Routes.AUTH) {
            navController.navigate(Routes.AUTH) {
                popUpTo(0) { inclusive = true }
            }
        }
    }

    LaunchedEffect(deepLinkUri, sessionState.hasEnteredApp) {
        if (deepLinkUri != null && sessionState.hasEnteredApp) {
            val host = deepLinkUri.host
            val idSegment = deepLinkUri.lastPathSegment?.toIntOrNull()
            when (host) {
                "content" -> if (idSegment != null) navController.navigate(Routes.contentDetail(idSegment))
                "profile" -> if (idSegment != null) navController.navigate(Routes.profile(idSegment))
                "messages" -> if (idSegment != null) {
                    navController.navigate(Routes.messagesThread(idSegment))
                } else {
                    navController.navigate(Routes.INBOX)
                }
                "notifications" -> navController.navigate(Routes.NOTIFICATIONS)
            }
            onDeepLinkConsumed()
        }
    }

    val showBottomBar = currentRoute in setOf(
        Routes.FEED,
        Routes.EXPLORE,
        Routes.PUBLISH,
        Routes.PROFILE_SELF
    )

    val colors = ApexDexThemeTokens.colors

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (showBottomBar) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp
                ) {
                    Column {
                        HorizontalDivider(thickness = 0.5.dp, color = colors.borderSubtle)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .windowInsetsPadding(NavigationBarDefaults.windowInsets)
                                .height(52.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            bottomNavTabs.forEach { tab ->
                                val selected = currentRoute == tab.route
                                val interactionSource = remember { MutableInteractionSource() }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .clickable(
                                            interactionSource = interactionSource,
                                            indication = null
                                        ) {
                                            if (tab.route == Routes.FEED && currentRoute == Routes.FEED) {
                                                feedRetapTick++
                                            } else {
                                                navController.navigate(tab.route) {
                                                    popUpTo(navController.graph.findStartDestination().id) {
                                                        saveState = true
                                                    }
                                                    launchSingleTop = true
                                                    restoreState = true
                                                }
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.icon,
                                        contentDescription = tab.label,
                                        tint = if (selected) MaterialTheme.colorScheme.primary else colors.textSecondary,
                                        modifier = Modifier.size(27.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = if (sessionState.hasEnteredApp) Routes.FEED else Routes.AUTH,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(Routes.AUTH) {
                val vm: AuthViewModel = viewModel(
                    factory = simpleFactory { AuthViewModel(container.authRepository) }
                )
                AuthRoute(viewModel = vm)
            }

            composable(Routes.FEED) {
                val vm: FeedViewModel = viewModel(
                    factory = simpleFactory {
                        FeedViewModel(
                            contentRepository = container.contentRepository,
                            authRepository = container.authRepository,
                            notificationRepository = container.notificationRepository,
                            socialRepository = container.socialRepository,
                            userRepository = container.userRepository,
                            networkStatusProvider = container.connectivityObserver,
                            batteryStatusProvider = container.batteryMonitor
                        )
                    }
                )
                FeedRoute(
                    viewModel = vm,
                    onContentClick = { id -> navController.navigate(Routes.contentDetail(id)) },
                    onAuthorClick = { uid -> navController.navigate(Routes.profile(uid)) },
                    onOpenAuth = { navController.navigate(Routes.AUTH) },
                    onOpenNotifications = { navController.navigate(Routes.NOTIFICATIONS) },
                    onOpenMessages = { navController.navigate(Routes.INBOX) },
                    onOpenExplore = {
                        navController.navigate(Routes.EXPLORE) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onEditContent = { cid -> navController.navigate(Routes.editContent(cid)) },
                    reTapTick = feedRetapTick
                )
            }

            composable(Routes.EXPLORE) {
                val vm: ExploreViewModel = viewModel(
                    factory = simpleFactory {
                        ExploreViewModel(
                            contentRepository = container.contentRepository,
                            userRepository = container.userRepository,
                            networkStatusProvider = container.connectivityObserver,
                            batteryStatusProvider = container.batteryMonitor
                        )
                    }
                )
                ExploreRoute(
                    viewModel = vm,
                    onContentClick = { id -> navController.navigate(Routes.contentDetail(id)) },
                    onUserClick = { uid -> navController.navigate(Routes.profile(uid)) }
                )
            }

            composable(Routes.PUBLISH) {
                val vm: PublishViewModel = viewModel(
                    factory = simpleFactory {
                        PublishViewModel(
                            contentRepository = container.contentRepository,
                            authRepository = container.authRepository,
                            recordingCoordinator = container.recordingCoordinator,
                            locationTracker = container.locationTracker,
                            networkStatusProvider = container.connectivityObserver,
                            batteryStatusProvider = container.batteryMonitor,
                            vehicleLabelExtractor = container.vehicleAiScanner
                        )
                    }
                )
                PublishRoute(
                    viewModel = vm,
                    cameraHelper = container.cameraAndFileHelper,
                    onOpenAuth = { navController.navigate(Routes.AUTH) },
                    onPublishedSuccess = { createdId ->
                        navController.navigate(Routes.contentDetail(createdId))
                    }
                )
            }

            composable(
                route = Routes.PUBLISH_DRAFT,
                arguments = listOf(navArgument("draftId") { type = NavType.LongType })
            ) { entry ->
                val draftId = entry.arguments?.getLong("draftId") ?: return@composable
                val vm: PublishViewModel = viewModel(
                    key = "publish_draft_$draftId",
                    factory = simpleFactory {
                        PublishViewModel(
                            contentRepository = container.contentRepository,
                            authRepository = container.authRepository,
                            recordingCoordinator = container.recordingCoordinator,
                            locationTracker = container.locationTracker,
                            networkStatusProvider = container.connectivityObserver,
                            batteryStatusProvider = container.batteryMonitor,
                            vehicleLabelExtractor = container.vehicleAiScanner,
                            initialDraftId = draftId
                        )
                    }
                )
                PublishRoute(
                    viewModel = vm,
                    cameraHelper = container.cameraAndFileHelper,
                    showBackButton = true,
                    onBackClick = { navController.popBackStack() },
                    onOpenAuth = { navController.navigate(Routes.AUTH) },
                    onPublishedSuccess = { createdId ->
                        navController.navigate(Routes.contentDetail(createdId)) {
                            popUpTo(Routes.PUBLISH_DRAFT) { inclusive = true }
                        }
                    }
                )
            }

            composable(
                route = Routes.PUBLISH_EDIT,
                arguments = listOf(navArgument("contentId") { type = NavType.IntType })
            ) { entry ->
                val contentId = entry.arguments?.getInt("contentId") ?: return@composable
                val vm: PublishViewModel = viewModel(
                    key = "publish_edit_$contentId",
                    factory = simpleFactory {
                        PublishViewModel(
                            contentRepository = container.contentRepository,
                            authRepository = container.authRepository,
                            recordingCoordinator = container.recordingCoordinator,
                            locationTracker = container.locationTracker,
                            networkStatusProvider = container.connectivityObserver,
                            batteryStatusProvider = container.batteryMonitor,
                            vehicleLabelExtractor = container.vehicleAiScanner,
                            initialEditContentId = contentId
                        )
                    }
                )
                PublishRoute(
                    viewModel = vm,
                    cameraHelper = container.cameraAndFileHelper,
                    showBackButton = true,
                    onBackClick = { navController.popBackStack() },
                    onOpenAuth = { navController.navigate(Routes.AUTH) },
                    onPublishedSuccess = { _ ->
                        navController.popBackStack()
                    }
                )
            }

            composable(Routes.PROFILE_SELF) {
                val vm: ProfileViewModel = viewModel(
                    key = "profile_self_${sessionState.userId}",
                    factory = simpleFactory {
                        ProfileViewModel(
                            requestedUserId = null,
                            userRepository = container.userRepository,
                            contentRepository = container.contentRepository,
                            socialRepository = container.socialRepository,
                            authRepository = container.authRepository,
                            notificationRepository = container.notificationRepository,
                            deviceAdaptationProvider = container.deviceAdaptationMonitor,
                            analyticsRepository = container.analyticsRepository
                        )
                    }
                )
                ProfileRoute(
                    viewModel = vm,
                    showBackButton = false,
                    onBackClick = {},
                    onContentClick = { id -> navController.navigate(Routes.contentDetail(id)) },
                    onAuthorClick = { uid -> navController.navigate(Routes.profile(uid)) },
                    onOpenAuth = { navController.navigate(Routes.AUTH) },
                    onOpenInbox = { navController.navigate(Routes.INBOX) },
                    onOpenMessageThread = { uid -> navController.navigate(Routes.messagesThread(uid)) },
                    onOpenDashboard = { uid -> navController.navigate(Routes.dashboard(uid)) },
                    onOpenCollection = { cid -> navController.navigate(Routes.collectionDetail(cid)) },
                    onOpenNotifications = { navController.navigate(Routes.NOTIFICATIONS) },
                    onOpenDraft = { draftId -> navController.navigate(Routes.publishDraft(draftId)) },
                    cameraHelper = container.cameraAndFileHelper
                )
            }

            composable(
                route = Routes.PROFILE_USER,
                arguments = listOf(navArgument("userId") { type = NavType.IntType })
            ) { entry ->
                val userId = entry.arguments?.getInt("userId") ?: return@composable
                val vm: ProfileViewModel = viewModel(
                    key = "profile_$userId",
                    factory = simpleFactory {
                        ProfileViewModel(
                            requestedUserId = userId,
                            userRepository = container.userRepository,
                            contentRepository = container.contentRepository,
                            socialRepository = container.socialRepository,
                            authRepository = container.authRepository,
                            notificationRepository = container.notificationRepository,
                            deviceAdaptationProvider = container.deviceAdaptationMonitor,
                            analyticsRepository = container.analyticsRepository
                        )
                    }
                )
                ProfileRoute(
                    viewModel = vm,
                    showBackButton = true,
                    onBackClick = { navController.popBackStack() },
                    onContentClick = { id -> navController.navigate(Routes.contentDetail(id)) },
                    onAuthorClick = { uid ->
                        if (uid != userId) navController.navigate(Routes.profile(uid))
                    },
                    onOpenAuth = { navController.navigate(Routes.AUTH) },
                    onOpenInbox = { navController.navigate(Routes.INBOX) },
                    onOpenMessageThread = { uid -> navController.navigate(Routes.messagesThread(uid)) },
                    onOpenDashboard = { uid -> navController.navigate(Routes.dashboard(uid)) },
                    onOpenCollection = { cid -> navController.navigate(Routes.collectionDetail(cid)) },
                    onOpenNotifications = { navController.navigate(Routes.NOTIFICATIONS) }
                )
            }

            composable(
                route = Routes.CONTENT_DETAIL,
                arguments = listOf(navArgument("contentId") { type = NavType.IntType })
            ) { entry ->
                val contentId = entry.arguments?.getInt("contentId") ?: return@composable
                val vm: ContentDetailViewModel = viewModel(
                    key = "detail_$contentId",
                    factory = simpleFactory {
                        ContentDetailViewModel(
                            contentId = contentId,
                            contentRepository = container.contentRepository,
                            socialRepository = container.socialRepository,
                            userRepository = container.userRepository,
                            authRepository = container.authRepository
                        )
                    }
                )
                ContentDetailRoute(
                    viewModel = vm,
                    onBackClick = { navController.popBackStack() },
                    onAuthorClick = { uid -> navController.navigate(Routes.profile(uid)) },
                    onOpenAuth = { navController.navigate(Routes.AUTH) },
                    onEditContent = { cid -> navController.navigate(Routes.editContent(cid)) }
                )
            }

            composable(
                route = Routes.DASHBOARD,
                arguments = listOf(navArgument("userId") { type = NavType.IntType })
            ) { entry ->
                val userId = entry.arguments?.getInt("userId") ?: return@composable
                val vm: DashboardViewModel = viewModel(
                    key = "dashboard_$userId",
                    factory = simpleFactory {
                        DashboardViewModel(
                            requestedUserId = userId,
                            analyticsRepository = container.analyticsRepository,
                            contentRepository = container.contentRepository,
                            authRepository = container.authRepository,
                            socialRepository = container.socialRepository,
                            userRepository = container.userRepository,
                            networkStatusProvider = container.connectivityObserver
                        )
                    }
                )
                DashboardRoute(
                    viewModel = vm,
                    onBackClick = { navController.popBackStack() },
                    onContentClick = { cid -> navController.navigate(Routes.contentDetail(cid)) },
                    onAuthorClick = { uid -> navController.navigate(Routes.profile(uid)) }
                )
            }

            composable(
                route = Routes.COLLECTION_DETAIL,
                arguments = listOf(navArgument("collectionId") { type = NavType.IntType })
            ) { entry ->
                val collectionId = entry.arguments?.getInt("collectionId") ?: return@composable
                val vm: CollectionDetailViewModel = viewModel(
                    key = "collection_$collectionId",
                    factory = simpleFactory {
                        CollectionDetailViewModel(
                            collectionId = collectionId,
                            socialRepository = container.socialRepository,
                            contentRepository = container.contentRepository,
                            authRepository = container.authRepository,
                            userRepository = container.userRepository
                        )
                    }
                )
                CollectionDetailRoute(
                    viewModel = vm,
                    onBackClick = { navController.popBackStack() },
                    onContentClick = { cid -> navController.navigate(Routes.contentDetail(cid)) },
                    onAuthorClick = { uid -> navController.navigate(Routes.profile(uid)) }
                )
            }

            composable(Routes.NOTIFICATIONS) {
                val vm: NotificationsViewModel = viewModel(
                    key = "notifications_${sessionState.userId}",
                    factory = simpleFactory {
                        NotificationsViewModel(
                            notificationRepository = container.notificationRepository,
                            authRepository = container.authRepository
                        )
                    }
                )
                NotificationsRoute(
                    viewModel = vm,
                    onBackClick = { navController.popBackStack() },
                    onContentClick = { cid -> navController.navigate(Routes.contentDetail(cid)) },
                    onProfileClick = { uid -> navController.navigate(Routes.profile(uid)) },
                    onMessagesClick = { navController.navigate(Routes.INBOX) },
                    onMessageThreadClick = { uid -> navController.navigate(Routes.messagesThread(uid)) }
                )
            }

            composable(Routes.INBOX) {
                val vm: MessagesViewModel = viewModel(
                    key = "messages_inbox_${sessionState.userId}",
                    factory = simpleFactory {
                        MessagesViewModel(
                            initialOtherUserId = null,
                            socialRepository = container.socialRepository,
                            userRepository = container.userRepository,
                            authRepository = container.authRepository,
                            contentRepository = container.contentRepository
                        )
                    }
                )
                MessagesRoute(
                    viewModel = vm,
                    onBackClick = { navController.popBackStack() },
                    onContentClick = { cid -> navController.navigate(Routes.contentDetail(cid)) }
                )
            }

            composable(
                route = Routes.MESSAGES_THREAD,
                arguments = listOf(navArgument("otherUserId") { type = NavType.IntType })
            ) { entry ->
                val otherUserId = entry.arguments?.getInt("otherUserId") ?: return@composable
                val vm: MessagesViewModel = viewModel(
                    key = "messages_thread_$otherUserId",
                    factory = simpleFactory {
                        MessagesViewModel(
                            initialOtherUserId = otherUserId,
                            socialRepository = container.socialRepository,
                            userRepository = container.userRepository,
                            authRepository = container.authRepository,
                            contentRepository = container.contentRepository
                        )
                    }
                )
                MessagesRoute(
                    viewModel = vm,
                    onBackClick = { navController.popBackStack() },
                    onContentClick = { cid -> navController.navigate(Routes.contentDetail(cid)) }
                )
            }
        }
    }
}

@Suppress("UNCHECKED_CAST")
private inline fun <reified VM : ViewModel> simpleFactory(
    crossinline creator: () -> VM
): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return creator() as T
    }
}
