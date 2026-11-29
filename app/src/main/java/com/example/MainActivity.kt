package com.example

import android.net.Uri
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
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
import com.example.auth.AuthManager
import com.example.auth.AuthScreen
import com.example.data.AdminRepository
import com.example.data.MediaHelper
import com.example.data.PinPost
import com.example.data.PinspirationRepository
import com.example.data.PreferencesStore
import com.example.data.ThemeMode
import com.example.data.UserProfile
import com.example.ui.components.CreateEditBoardDialog
import com.example.ui.components.MonetizationPremiumSheet
import com.example.ui.components.SaveToBoardSheet
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.BoardDetailScreen
import com.example.ui.screens.CreatePostScreen
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MessagesScreen
import com.example.ui.screens.PinDetailScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.theme.PinspirationTheme
import com.example.viewmodel.PinspirationViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

object Routes {
    const val HOME = "home"
    const val EXPLORE = "explore"
    const val CREATE = "create"
    const val MESSAGES = "messages"
    const val PROFILE = "profile"
    const val SEARCH = "search?q={q}"
    const val PIN_DETAIL = "pin/{postId}"
    const val BOARD_DETAIL = "board/{boardId}"
    const val ADMIN = "admin"

    fun search(q: String = "") = "search?q=${Uri.encode(q)}"
    fun pinDetail(postId: String) = "pin/${Uri.encode(postId)}"
    fun boardDetail(boardId: String) = "board/${Uri.encode(boardId)}"
}

private data class NavTabItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val mainTabs = listOf(
    NavTabItem(Routes.HOME, "Home", Icons.Filled.Home, Icons.Outlined.Home),
    NavTabItem(Routes.EXPLORE, "Explore", Icons.Filled.Explore, Icons.Outlined.Explore),
    NavTabItem(Routes.CREATE, "Create", Icons.Filled.AddCircle, Icons.Outlined.AddCircleOutline),
    NavTabItem(Routes.MESSAGES, "Messages", Icons.Filled.ChatBubble, Icons.Outlined.ChatBubbleOutline),
    NavTabItem(Routes.PROFILE, "Profile", Icons.Filled.Person, Icons.Outlined.PersonOutline)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AppRoot()
        }
    }
}

@Composable
private fun AppRoot() {
    val context = LocalContext.current
    val prefs = remember(context) { PreferencesStore(context) }
    val themeMode by prefs.themeMode.collectAsStateWithLifecycle(initialValue = ThemeMode.SYSTEM)
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth -> currentUser = auth.currentUser }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    PinspirationTheme(darkTheme = darkTheme) {
        val user = currentUser
        if (user == null) {
            AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
        } else {
            val uid = user.uid
            key(uid) {
                PinspirationAuthenticatedApp(
                    currentUserId = uid,
                    prefs = prefs
                )
            }
        }
    }
}

@Composable
private fun PinspirationAuthenticatedApp(
    currentUserId: String,
    prefs: PreferencesStore
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: PinspirationViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                PinspirationViewModel(
                    repository = PinspirationRepository(db),
                    adminRepository = AdminRepository(db),
                    prefs = prefs,
                    currentUserId = currentUserId
                )
            }
        }
    )

    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val profile by viewModel.currentUserProfile.collectAsStateWithLifecycle()
    val privateSettings by viewModel.privateSettings.collectAsStateWithLifecycle()
    val discoveryPosts by viewModel.allDiscoveryPosts.collectAsStateWithLifecycle()
    val myCreatedPosts by viewModel.myCreatedPosts.collectAsStateWithLifecycle()
    val creators by viewModel.activeCreators.collectAsStateWithLifecycle()
    val myBoards by viewModel.myBoards.collectAsStateWithLifecycle()
    val savedPosts by viewModel.savedPosts.collectAsStateWithLifecycle()
    val likedPostIds by viewModel.likedPostIds.collectAsStateWithLifecycle()
    val following by viewModel.followingList.collectAsStateWithLifecycle()
    val followers by viewModel.followersList.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val categories by viewModel.activeCategories.collectAsStateWithLifecycle()
    val platformConfig by viewModel.platformConfig.collectAsStateWithLifecycle()
    val comments by viewModel.activePostComments.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val recentSearches by viewModel.recentSearches.collectAsStateWithLifecycle()
    val feedPageSize by viewModel.feedPageSize.collectAsStateWithLifecycle()

    val adminUsers by viewModel.adminUsers.collectAsStateWithLifecycle()
    val adminPosts by viewModel.adminPosts.collectAsStateWithLifecycle()
    val adminReports by viewModel.adminReports.collectAsStateWithLifecycle()
    val adminComments by viewModel.adminComments.collectAsStateWithLifecycle()
    val adminCategories by viewModel.adminCategories.collectAsStateWithLifecycle()

    val savedPostIds = remember(savedPosts) { savedPosts.map { it.postId }.toSet() }
    val unreadNotifications = remember(notifications) { notifications.count { !it.readState } }
    val isPremiumUser = privateSettings.premiumPlan != "FREE" || profile?.creatorTier == "PREMIUM"

    var pinPendingSave by remember { mutableStateOf<PinPost?>(null) }
    var showCreateBoardFromSheet by remember { mutableStateOf(false) }
    var showPremiumSheet by remember { mutableStateOf(false) }
    var inboxInitialSegment by remember { mutableStateOf(0) }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val showBottomChrome = currentRoute in setOf(
        Routes.HOME, Routes.EXPLORE, Routes.CREATE, Routes.MESSAGES, Routes.PROFILE
    )

    val sharePin: (PinPost) -> Unit = { post ->
        val linkText = if (post.sourceLink.isNotBlank()) "\n${post.sourceLink}" else ""
        MediaHelper.shareText(
            context = context,
            subject = "${post.title} — Pinspiration",
            body = "Check out \"${post.title}\" by @${post.authorUsername} on Pinspiration!$linkText"
        )
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val isWideScreen = maxWidth >= 600.dp
        val masonryColumns = if (maxWidth >= 840.dp) 4 else if (maxWidth >= 600.dp) 3 else 2

        val navigateToTab: (String) -> Unit = { route ->
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }

        Row(modifier = Modifier.fillMaxSize()) {
            if (isWideScreen && showBottomChrome) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxHeight()
                ) {
                    mainTabs.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationRailItem(
                            selected = selected,
                            onClick = { navigateToTab(tab.route) },
                            icon = {
                                NavTabIcon(tab, selected, unreadNotifications)
                            },
                            label = { Text(tab.label) },
                            modifier = Modifier.testTag("nav_rail_${tab.route}")
                        )
                    }
                }
            }

            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                bottomBar = {
                    if (!isWideScreen && showBottomChrome) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 2.dp
                        ) {
                            mainTabs.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        if (tab.route == Routes.MESSAGES) inboxInitialSegment = 0
                                        navigateToTab(tab.route)
                                    },
                                    icon = { NavTabIcon(tab, selected, unreadNotifications) },
                                    label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.testTag("nav_bar_${tab.route}")
                                )
                            }
                        }
                    }
                },
                modifier = Modifier.weight(1f)
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = Routes.HOME
                    ) {
                        composable(Routes.HOME) {
                            HomeScreen(
                                posts = discoveryPosts,
                                creators = creators,
                                following = following,
                                savedPostIds = savedPostIds,
                                unreadNotificationsCount = unreadNotifications,
                                platformConfig = platformConfig,
                                isPremiumUser = isPremiumUser,
                                feedPageSize = feedPageSize,
                                columns = masonryColumns,
                                onOpenSearch = { navController.navigate(Routes.search("")) },
                                onOpenNotifications = {
                                    inboxInitialSegment = 1
                                    navigateToTab(Routes.MESSAGES)
                                },
                                onPinClick = { navController.navigate(Routes.pinDetail(it.id)) },
                                onSaveClick = { pinPendingSave = it },
                                onShareClick = sharePin,
                                onCreatorClick = { navController.navigate(Routes.search(it.username)) },
                                onUpgradeClick = { showPremiumSheet = true },
                                onLoadMore = { viewModel.loadMoreFeedItems() }
                            )
                        }

                        composable(Routes.EXPLORE) {
                            ExploreScreen(
                                categories = categories,
                                posts = discoveryPosts,
                                savedPostIds = savedPostIds,
                                platformConfig = platformConfig,
                                isPremiumUser = isPremiumUser,
                                columns = masonryColumns,
                                onOpenSearchWithQuery = { q -> navController.navigate(Routes.search(q)) },
                                onPinClick = { navController.navigate(Routes.pinDetail(it.id)) },
                                onSaveClick = { pinPendingSave = it },
                                onShareClick = sharePin,
                                onUpgradeClick = { showPremiumSheet = true }
                            )
                        }

                        composable(Routes.CREATE) {
                            CreatePostScreen(
                                categories = categories,
                                onPublishPin = { t, d, c, tags, mt, mr, vu, ar, sl, vis, dl, onPub ->
                                    viewModel.publishPin(t, d, c, tags, mt, mr, vu, ar, sl, vis, dl, onPub)
                                },
                                onPinPublishedOpen = { newId ->
                                    navController.navigate(Routes.pinDetail(newId))
                                }
                            )
                        }

                        composable(Routes.MESSAGES) {
                            MessagesScreen(
                                currentUserId = currentUserId,
                                messages = messages,
                                notifications = notifications,
                                creators = creators,
                                initialSegment = inboxInitialSegment,
                                onSendMessage = { recId, recName, body ->
                                    viewModel.sendDirectMessage(recId, recName, body)
                                },
                                onMarkNotificationRead = { viewModel.markNotificationRead(it) },
                                onMarkAllNotificationsRead = { viewModel.markAllNotificationsRead() },
                                onOpenPin = { postId -> navController.navigate(Routes.pinDetail(postId)) }
                            )
                        }

                        composable(Routes.PROFILE) {
                            val activeProfile = profile ?: UserProfile(
                                id = currentUserId,
                                userId = currentUserId,
                                displayName = Firebase.auth.currentUser?.displayName ?: "Pinspiration Creator",
                                username = "creator"
                            )
                            ProfileScreen(
                                profile = activeProfile,
                                followersCount = maxOf(followers.size, activeProfile.followersCount.toInt()),
                                followingCount = maxOf(following.size, activeProfile.followingCount.toInt()),
                                createdPosts = myCreatedPosts,
                                boards = myBoards,
                                savedPosts = savedPosts,
                                currentPlan = privateSettings.premiumPlan,
                                themeMode = themeMode,
                                isAdminUser = viewModel.isAdminUser,
                                onEditProfile = { n, u, b, a -> viewModel.updateMyProfile(n, u, b, a) },
                                onShareProfile = {
                                    MediaHelper.shareText(
                                        context = context,
                                        subject = "${activeProfile.displayName} on Pinspiration",
                                        body = "Follow @${activeProfile.username} on Pinspiration — Discover. Save. Create. Inspire."
                                    )
                                },
                                onCycleTheme = {
                                    val next = when (themeMode) {
                                        ThemeMode.SYSTEM -> ThemeMode.LIGHT
                                        ThemeMode.LIGHT -> ThemeMode.DARK
                                        ThemeMode.DARK -> ThemeMode.SYSTEM
                                    }
                                    viewModel.setThemeMode(next)
                                    viewModel.emitMessage("Theme: ${next.name.lowercase().replaceFirstChar { it.uppercase() }}")
                                },
                                onOpenPremiumSheet = { showPremiumSheet = true },
                                onOpenAdminDashboard = { navController.navigate(Routes.ADMIN) },
                                onCreateBoard = { t, d, c, v -> viewModel.createBoard(t, d, c, v) },
                                onUpdateBoard = { id, t, d, c, v -> viewModel.updateBoard(id, t, d, c, v) },
                                onDeleteBoard = { id -> viewModel.deleteBoard(id) },
                                onOpenBoard = { board -> navController.navigate(Routes.boardDetail(board.id)) },
                                onOpenPin = { postId -> navController.navigate(Routes.pinDetail(postId)) },
                                onUnsavePin = { saved -> viewModel.unsavePin(saved) },
                                onSignOut = {
                                    AuthManager.signOut(credentialManager, scope)
                                }
                            )
                        }

                        composable(
                            route = Routes.SEARCH,
                            arguments = listOf(navArgument("q") { type = NavType.StringType; defaultValue = "" })
                        ) { entry ->
                            val q = entry.arguments?.getString("q").orEmpty()
                            SearchScreen(
                                initialQuery = q,
                                posts = discoveryPosts,
                                creators = creators,
                                categories = categories,
                                recentSearches = recentSearches,
                                savedPostIds = savedPostIds,
                                platformConfig = platformConfig,
                                isPremiumUser = isPremiumUser,
                                columns = masonryColumns,
                                onRecordSearch = { viewModel.recordSearch(it) },
                                onClearRecentSearches = { viewModel.clearRecentSearches() },
                                onBack = { navController.popBackStack() },
                                onPinClick = { navController.navigate(Routes.pinDetail(it.id)) },
                                onSaveClick = { pinPendingSave = it },
                                onShareClick = sharePin,
                                onCreatorClick = { navController.navigate(Routes.search(it.username)) },
                                onUpgradeClick = { showPremiumSheet = true }
                            )
                        }

                        composable(
                            route = Routes.PIN_DETAIL,
                            arguments = listOf(navArgument("postId") { type = NavType.StringType })
                        ) { entry ->
                            val postId = entry.arguments?.getString("postId").orEmpty()
                            val post = viewModel.findPostById(postId)
                            if (post != null) {
                                val moreFromCreator = remember(discoveryPosts, post) {
                                    discoveryPosts.filter { it.authorId == post.authorId && it.id != post.id }.take(8)
                                }
                                val related = remember(discoveryPosts, post) {
                                    discoveryPosts.filter { it.id != post.id }
                                        .sortedByDescending { if (it.category == post.category) 2 else 0 }
                                        .take(8)
                                }
                                val isFollowingCreator = following.any { it.followedId == post.authorId }
                                PinDetailScreen(
                                    post = post,
                                    currentUserId = currentUserId,
                                    isLiked = post.id in likedPostIds,
                                    isSaved = post.id in savedPostIds,
                                    isFollowingCreator = isFollowingCreator,
                                    comments = comments,
                                    moreFromCreator = moreFromCreator,
                                    relatedPosts = related,
                                    platformConfig = platformConfig,
                                    onObserveComments = { viewModel.observeCommentsFor(it) },
                                    onBack = { navController.popBackStack() },
                                    onToggleLike = { viewModel.toggleLike(post) },
                                    onSaveClick = { pinPendingSave = post },
                                    onShareClick = { sharePin(post) },
                                    onFollowClick = { viewModel.toggleFollowCreator(post.authorId, post.authorName) },
                                    onCreatorClick = { navController.navigate(Routes.search(post.authorUsername)) },
                                    onHashtagClick = { q -> navController.navigate(Routes.search(q)) },
                                    onPostComment = { text, replyTo -> viewModel.postComment(post, text, replyTo) },
                                    onReportPost = { reason, details ->
                                        viewModel.submitReport("POST", post.id, reason, details)
                                    },
                                    onBlockCreator = {
                                        viewModel.blockCreator(post.authorId, post.authorName)
                                        navController.popBackStack()
                                    },
                                    onDeleteMyPost = {
                                        viewModel.deleteMyPost(post.id) { navController.popBackStack() }
                                    },
                                    onOpenRelatedPin = { rel -> navController.navigate(Routes.pinDetail(rel.id)) },
                                    onDownloadFeedback = { msg -> viewModel.emitMessage(msg) }
                                )
                            }
                        }

                        composable(
                            route = Routes.BOARD_DETAIL,
                            arguments = listOf(navArgument("boardId") { type = NavType.StringType })
                        ) { entry ->
                            val boardId = entry.arguments?.getString("boardId").orEmpty()
                            val board = myBoards.firstOrNull { it.id == boardId }
                            if (board != null) {
                                val boardPins = savedPosts.filter { it.boardId == board.id }
                                BoardDetailScreen(
                                    board = board,
                                    savedPosts = boardPins,
                                    onBack = { navController.popBackStack() },
                                    onOpenPin = { postId -> navController.navigate(Routes.pinDetail(postId)) },
                                    onRemovePin = { saved -> viewModel.unsavePin(saved) }
                                )
                            }
                        }

                        composable(Routes.ADMIN) {
                            if (viewModel.isAdminUser) {
                                AdminDashboardScreen(
                                    users = adminUsers,
                                    posts = adminPosts,
                                    reports = adminReports,
                                    comments = adminComments,
                                    categories = adminCategories,
                                    platformConfig = platformConfig,
                                    onBack = { navController.popBackStack() },
                                    onTogglePostCuration = { p, feat, spon -> viewModel.adminTogglePostCuration(p, feat, spon) },
                                    onDeletePost = { viewModel.adminDeletePost(it) },
                                    onResolveReport = { id, status -> viewModel.adminResolveReport(id, status) },
                                    onModerateComment = { id, status -> viewModel.adminModerateComment(id, status) },
                                    onDeleteComment = { viewModel.adminDeleteComment(it) },
                                    onUpdateUser = { id, st, tier -> viewModel.adminUpdateUser(id, st, tier) },
                                    onSeedCategories = { viewModel.adminSeedCategories() },
                                    onUpsertCategory = { id, n, h, o, a -> viewModel.adminUpsertCategory(id, n, h, o, a) },
                                    onDeleteCategory = { viewModel.adminDeleteCategory(it) },
                                    onSavePlatformConfig = { viewModel.adminSavePlatformConfig(it) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (pinPendingSave != null) {
        val targetPin = pinPendingSave!!
        SaveToBoardSheet(
            post = targetPin,
            boards = myBoards,
            onDismiss = { pinPendingSave = null },
            onSelectBoard = { boardId -> viewModel.savePinToBoard(targetPin, boardId) },
            onCreateNewBoard = { showCreateBoardFromSheet = true }
        )
    }

    if (showCreateBoardFromSheet) {
        CreateEditBoardDialog(
            onDismiss = { showCreateBoardFromSheet = false },
            onConfirm = { t, d, c, v -> viewModel.createBoard(t, d, c, v) }
        )
    }

    if (showPremiumSheet) {
        MonetizationPremiumSheet(
            currentPlan = privateSettings.premiumPlan,
            monthlyPrice = platformConfig.premiumPriceMonthly,
            onDismiss = { showPremiumSheet = false },
            onSelectPlan = { plan -> viewModel.updateSubscriptionPlan(plan) }
        )
    }
}

@Composable
private fun NavTabIcon(
    tab: NavTabItem,
    selected: Boolean,
    unreadNotifications: Int
) {
    val icon = if (selected) tab.selectedIcon else tab.unselectedIcon
    if (tab.route == Routes.MESSAGES && unreadNotifications > 0) {
        BadgedBox(
            badge = {
                Badge(containerColor = MaterialTheme.colorScheme.primary) {
                    Text(unreadNotifications.coerceAtMost(99).toString())
                }
            }
        ) {
            Icon(imageVector = icon, contentDescription = tab.label)
        }
    } else {
        Icon(imageVector = icon, contentDescription = tab.label)
    }
}
