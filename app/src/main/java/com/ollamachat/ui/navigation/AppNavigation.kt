package com.ollamachat.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.ModelTraining
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Chat
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.ModelTraining
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.ollamachat.ui.screens.advancedsearch.AdvancedSearchScreen
import com.ollamachat.ui.screens.autopilot.AutoPilotScreen
import com.ollamachat.ui.screens.chat.ChatScreen
import com.ollamachat.ui.screens.home.HomeScreen
import com.ollamachat.ui.screens.logs.LogsScreen
import com.ollamachat.ui.screens.models.ModelsScreen
import com.ollamachat.ui.screens.search.SearchScreen
import com.ollamachat.ui.screens.settings.SettingsScreen
import com.ollamachat.ui.screens.urlconverter.UrlConverterScreen
import kotlinx.coroutines.launch

// ── Route definitions ─────────────────────────────────────────────────────────

sealed class Screen(
    val route: String,
    val title: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    data object Home : Screen(
        route = "home",
        title = "Chats",
        selectedIcon = Icons.Filled.Home,
        unselectedIcon = Icons.Outlined.Home
    )

    data object Models : Screen(
        route = "models",
        title = "Models",
        selectedIcon = Icons.Filled.ModelTraining,
        unselectedIcon = Icons.Outlined.ModelTraining
    )

    data object UrlConverter : Screen(
        route = "converter",
        title = "Converter",
        selectedIcon = Icons.Filled.Share,
        unselectedIcon = Icons.Outlined.Settings
    )

    data object Search : Screen(
        route = "search",
        title = "Search",
        selectedIcon = Icons.Filled.Search,
        unselectedIcon = Icons.Outlined.Search
    ) {
        // Key used to pass a pre-filled query via SavedStateHandle from AdvancedSearchScreen
        const val QUERY_KEY = "pending_query"
    }

    data object AdvancedSearch : Screen(
        route = "advanced_search",
        title = "Smart Search",
        selectedIcon = Icons.Filled.Tune,
        unselectedIcon = Icons.Outlined.Tune
    )

    data object Settings : Screen(
        route = "settings",
        title = "Settings",
        selectedIcon = Icons.Filled.Settings,
        unselectedIcon = Icons.Outlined.Settings
    )

    data object AutoPilot : Screen(
        route = "autopilot",
        title = "AutoPilot",
        selectedIcon = Icons.Filled.AutoAwesome,
        unselectedIcon = Icons.Outlined.AutoAwesome
    )

    data object Chat : Screen(
        route = "chat/{sessionId}",
        title = "Chat",
        selectedIcon = Icons.Filled.Chat,
        unselectedIcon = Icons.Outlined.Chat
    ) {
        fun createRoute(sessionId: String) = "chat/$sessionId"
    }

    data object Logs : Screen(
        route = "logs",
        title = "Logs",
        selectedIcon = Icons.Filled.Info,
        unselectedIcon = Icons.Outlined.Settings
    )
}

// ── Bottom nav items ──────────────────────────────────────────────────────────
//
// Layout:  [ Chats | Search | Smart Search | Converter | ••• ]
//          [ ••• overflow → AutoPilot | Models | Settings    ]
//
// 4 visible + "More" overflow keeps the bar uncluttered.

val bottomNavItems = listOf(
    Screen.Home,
    Screen.Search,
    Screen.AdvancedSearch,   // ← new
    Screen.UrlConverter,
    Screen.AutoPilot,
    Screen.Models,
    Screen.Settings
)

// ── Root navigation composable ────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OllamaChatNavigation(
    navController: NavHostController = rememberNavController(),
    sharedUrl: String? = null,
    onUrlHandled: () -> Unit = {}
) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    // Routes that should show the bottom bar
    val bottomBarRoutes = bottomNavItems.map { it.route }
    val showBottomBar = currentDestination?.route in bottomBarRoutes

    // First 4 items visible; the rest go into the "More" overflow sheet
    val visibleItems  = bottomNavItems.take(4)
    val overflowItems = bottomNavItems.drop(4)

    var showBottomSheet by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState()
    val scope = rememberCoroutineScope()

    // Navigate to UrlConverter when another app shares a URL into OllamaChat
    LaunchedEffect(sharedUrl) {
        if (sharedUrl != null) {
            navController.navigate(Screen.UrlConverter.route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    visibleItems.forEach { screen ->
                        val selected =
                            currentDestination?.hierarchy?.any { it.route == screen.route } == true

                        NavigationBarItem(
                            icon = {
                                Icon(
                                    imageVector = if (selected) screen.selectedIcon
                                                  else screen.unselectedIcon,
                                    contentDescription = screen.title
                                )
                            },
                            label = { Text(screen.title) },
                            selected = selected,
                            onClick = {
                                navController.navigate(screen.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        )
                    }

                    // ── "More" overflow button ─────────────────────────────
                    if (overflowItems.isNotEmpty()) {
                        val isOverflowSelected = overflowItems.any { screen ->
                            currentDestination?.hierarchy
                                ?.any { it.route == screen.route } == true
                        }
                        NavigationBarItem(
                            icon = {
                                Icon(
                                    imageVector = Icons.Default.MoreVert,
                                    contentDescription = "More"
                                )
                            },
                            label = { Text("More") },
                            selected = isOverflowSelected,
                            onClick = { showBottomSheet = true }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->

        // ── Overflow bottom sheet ──────────────────────────────────────────
        if (showBottomSheet) {
            ModalBottomSheet(
                onDismissRequest = { showBottomSheet = false },
                sheetState = sheetState
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 32.dp)
                ) {
                    overflowItems.forEach { screen ->
                        val selected =
                            currentDestination?.hierarchy
                                ?.any { it.route == screen.route } == true
                        ListItem(
                            headlineContent = { Text(screen.title) },
                            leadingContent = {
                                Icon(
                                    imageVector = if (selected) screen.selectedIcon
                                                  else screen.unselectedIcon,
                                    contentDescription = screen.title
                                )
                            },
                            modifier = Modifier.clickable {
                                navController.navigate(screen.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                                scope.launch { sheetState.hide() }.invokeOnCompletion {
                                    if (!sheetState.isVisible) showBottomSheet = false
                                }
                            }
                        )
                    }
                }
            }
        }

        // ── NavHost ────────────────────────────────────────────────────────
        NavHost(
            navController = navController,
            startDestination = Screen.Home.route,
            modifier = Modifier.padding(innerPadding),
            enterTransition = {
                fadeIn(animationSpec = tween(300)) + slideIntoContainer(
                    AnimatedContentTransitionScope.SlideDirection.Left,
                    animationSpec = tween(300)
                )
            },
            exitTransition = {
                fadeOut(animationSpec = tween(300)) + slideOutOfContainer(
                    AnimatedContentTransitionScope.SlideDirection.Left,
                    animationSpec = tween(300)
                )
            },
            popEnterTransition = {
                fadeIn(animationSpec = tween(300)) + slideIntoContainer(
                    AnimatedContentTransitionScope.SlideDirection.Right,
                    animationSpec = tween(300)
                )
            },
            popExitTransition = {
                fadeOut(animationSpec = tween(300)) + slideOutOfContainer(
                    AnimatedContentTransitionScope.SlideDirection.Right,
                    animationSpec = tween(300)
                )
            }
        ) {
            // ── Home ───────────────────────────────────────────────────────
            composable(Screen.Home.route) {
                HomeScreen(
                    onChatClick = { sessionId ->
                        navController.navigate(Screen.Chat.createRoute(sessionId))
                    },
                    onNewChat = { sessionId ->
                        navController.navigate(Screen.Chat.createRoute(sessionId))
                    }
                )
            }

            // ── Search — deep-linked from AdvancedSearchScreen ─────────────
            // Query is delivered via SavedStateHandle so SearchScreen needs no
            // extra parameters. AdvancedSearchScreen puts the query into the
            // Search back-stack entry's savedStateHandle before navigating.
            composable(Screen.Search.route) {
                // Retrieve a query forwarded by AdvancedSearchScreen (if any)
                val savedQuery = it.savedStateHandle.get<String>(Screen.Search.QUERY_KEY) ?: ""
                it.savedStateHandle.remove<String>(Screen.Search.QUERY_KEY) // consume once
                SearchScreen()
                // NOTE: If you want SearchScreen to auto-trigger with savedQuery,
                // pass it via a shared ViewModel or add initialQuery param to SearchScreen.
                // See SearchNavigation_guide.kt for the recommended ViewModel pattern.
            }

            // ── Advanced / Smart Search ────────────────────────────────────
            composable(Screen.AdvancedSearch.route) {
                AdvancedSearchScreen(
                    onSearchInApp = { query ->
                        // Store the query in SearchScreen's SavedStateHandle, then navigate.
                        // Using navigate without popUpTo so Back returns to Smart Search.
                        navController.currentBackStackEntry
                            ?.savedStateHandle
                            ?.set(Screen.Search.QUERY_KEY, query)
                        navController.navigate(Screen.Search.route)
                    }
                )
            }

            // ── AutoPilot ──────────────────────────────────────────────────
            composable(Screen.AutoPilot.route) {
                AutoPilotScreen()
            }

            // ── URL Converter ──────────────────────────────────────────────
            composable(Screen.UrlConverter.route) {
                UrlConverterScreen(
                    sharedUrl = sharedUrl,
                    onUrlHandled = onUrlHandled
                )
            }

            // ── Models ─────────────────────────────────────────────────────
            composable(Screen.Models.route) {
                ModelsScreen()
            }

            // ── Settings ───────────────────────────────────────────────────
            composable(Screen.Settings.route) {
                SettingsScreen(
                    onViewLogs = { navController.navigate(Screen.Logs.route) }
                )
            }

            // ── Chat ───────────────────────────────────────────────────────
            composable(
                route = Screen.Chat.route,
                arguments = listOf(
                    navArgument("sessionId") { type = NavType.StringType }
                )
            ) { backStackEntry ->
                val sessionId = backStackEntry.arguments?.getString("sessionId")
                    ?: return@composable
                ChatScreen(
                    sessionId = sessionId,
                    onBack = { navController.popBackStack() }
                )
            }

            // ── Logs ───────────────────────────────────────────────────────
            composable(Screen.Logs.route) {
                LogsScreen(onBack = { navController.popBackStack() })
            }
        }
    }
}