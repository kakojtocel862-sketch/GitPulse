package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.local.ThemeMode
import com.example.ui.AuthState
import com.example.ui.GitPulseViewModel
import com.example.ui.components.BranchSelectorSheet
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CommitDetailScreen
import com.example.ui.screens.CommitScreen
import com.example.ui.screens.FileEditorSheet
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.RepoBrowserSheet
import com.example.ui.screens.ReposScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.GitPulseTheme

private const val ROUTE_REPOS = "repos"
private const val ROUTE_HISTORY = "history"
private const val ROUTE_COMMIT = "commit"
private const val ROUTE_SETTINGS = "settings"
private const val ROUTE_COMMIT_DETAIL = "commit_detail/{sha}"

private data class NavDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

private val mainDestinations = listOf(
    NavDestination(ROUTE_REPOS, R.string.nav_repos, Icons.Rounded.FolderCopy, Icons.Outlined.FolderCopy),
    NavDestination(ROUTE_HISTORY, R.string.nav_history, Icons.Rounded.History, Icons.Outlined.History),
    NavDestination(ROUTE_COMMIT, R.string.nav_commit, Icons.Rounded.CloudUpload, Icons.Outlined.CloudUpload),
    NavDestination(ROUTE_SETTINGS, R.string.nav_settings, Icons.Rounded.Settings, Icons.Outlined.Settings),
)

class MainActivity : ComponentActivity() {
    private val appContainer by lazy { AppContainer(applicationContext) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: GitPulseViewModel = viewModel(
                factory = GitPulseViewModel.Factory(appContainer.gitHubRepository),
            )
            val preferences by viewModel.preferences.collectAsStateWithLifecycle()
            val darkTheme = when (preferences.themeMode) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }

            GitPulseTheme(
                darkTheme = darkTheme,
                dynamicColor = preferences.useDynamicColor,
            ) {
                GitPulseRoot(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun GitPulseRoot(viewModel: GitPulseViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val stagedChanges by viewModel.stagedChanges.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    Crossfade(targetState = uiState.authState, label = "auth_crossfade") { auth ->
        when (auth) {
            AuthState.Checking -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }

            AuthState.SignedOut -> {
                AuthScreen(
                    isSigningIn = uiState.isSigningIn,
                    authError = uiState.authError,
                    onSignIn = viewModel::signIn,
                    onClearError = viewModel::clearAuthError,
                )
            }

            is AuthState.Authenticated -> {
                MainAuthenticatedScaffold(
                    user = auth.user,
                    viewModel = viewModel,
                    snackbarHostState = snackbarHostState,
                    stagedCount = stagedChanges.size,
                    preferences = preferences,
                )
            }
        }
    }
}

@Composable
private fun MainAuthenticatedScaffold(
    user: com.example.data.remote.GitHubUser,
    viewModel: GitPulseViewModel,
    snackbarHostState: SnackbarHostState,
    stagedCount: Int,
    preferences: com.example.data.local.UserPreferences,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val stagedChanges by viewModel.stagedChanges.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    var showBranchSheet by remember { mutableStateOf(false) }
    var showRepoBrowser by remember { mutableStateOf(false) }

    fun navigateTab(route: String) {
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
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        shape = RoundedCornerShape(18.dp),
                        containerColor = MaterialTheme.colorScheme.inverseSurface,
                        contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                    )
                }
            },
            bottomBar = {
                if (!useRail && currentRoute?.startsWith("commit_detail") != true) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        mainDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTab(dest.route) },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (dest.route == ROUTE_COMMIT && stagedCount > 0) {
                                                Badge { Text(stagedCount.toString()) }
                                            }
                                        },
                                    ) {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = stringResource(dest.labelRes),
                                        )
                                    }
                                },
                                label = {
                                    Text(
                                        text = stringResource(dest.labelRes),
                                        maxLines = 1,
                                    )
                                },
                                modifier = Modifier.testTag("nav_${dest.route}"),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxHeight(),
                    ) {
                        mainDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTab(dest.route) },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (dest.route == ROUTE_COMMIT && stagedCount > 0) {
                                                Badge { Text(stagedCount.toString()) }
                                            }
                                        },
                                    ) {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = stringResource(dest.labelRes),
                                        )
                                    }
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag("rail_${dest.route}"),
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = ROUTE_REPOS,
                    modifier = Modifier.weight(1f),
                ) {
                    composable(ROUTE_REPOS) {
                        ReposScreen(
                            user = user,
                            repos = uiState.repos,
                            isLoading = uiState.isLoadingRepos,
                            error = uiState.reposError,
                            searchQuery = uiState.repoSearchQuery,
                            activeFilter = uiState.repoFilter,
                            selectedRepoFullName = uiState.selectedRepo?.fullName,
                            onSearchChange = viewModel::updateRepoSearch,
                            onFilterChange = viewModel::updateRepoFilter,
                            onRefresh = { viewModel.loadRepositories(restorePrevious = false) },
                            onSelectRepo = { repo ->
                                viewModel.selectRepository(repo)
                                navigateTab(ROUTE_HISTORY)
                            },
                        )
                    }

                    composable(ROUTE_HISTORY) {
                        HistoryScreen(
                            repo = uiState.selectedRepo,
                            branch = uiState.selectedBranch,
                            commits = uiState.commits,
                            isLoading = uiState.isLoadingCommits,
                            error = uiState.commitsError,
                            searchQuery = uiState.commitSearchQuery,
                            onSearchChange = viewModel::updateCommitSearch,
                            onOpenBranchSheet = { showBranchSheet = true },
                            onRefresh = viewModel::refreshCommits,
                            onCommitClick = { sha ->
                                viewModel.loadCommitDetail(sha)
                                navController.navigate("commit_detail/$sha")
                            },
                            onGoToRepos = { navigateTab(ROUTE_REPOS) },
                        )
                    }

                    composable(
                        route = ROUTE_COMMIT_DETAIL,
                        arguments = listOf(navArgument("sha") { type = NavType.StringType }),
                    ) { backStackEntry ->
                        val sha = backStackEntry.arguments?.getString("sha").orEmpty()
                        CommitDetailScreen(
                            detail = uiState.selectedCommitDetail,
                            isLoading = uiState.isLoadingCommitDetail,
                            error = uiState.commitDetailError,
                            onBack = {
                                viewModel.clearCommitDetail()
                                navController.popBackStack()
                            },
                            onRetry = { if (sha.isNotBlank()) viewModel.loadCommitDetail(sha) },
                        )
                    }

                    composable(ROUTE_COMMIT) {
                        CommitScreen(
                            repo = uiState.selectedRepo,
                            branch = uiState.selectedBranch,
                            stagedChanges = stagedChanges,
                            commitTitle = uiState.commitTitle,
                            commitDescription = uiState.commitDescription,
                            isPushing = uiState.isPushing,
                            onOpenBranchSheet = { showBranchSheet = true },
                            onOpenRepoBrowser = {
                                viewModel.browseDirectory("")
                                showRepoBrowser = true
                            },
                            onCreateNewFile = { viewModel.openNewFileEditor("") },
                            onEditStaged = viewModel::openStagedFileEditor,
                            onRemoveStaged = viewModel::removeStagedChange,
                            onTitleChange = viewModel::updateCommitTitle,
                            onDescriptionChange = viewModel::updateCommitDescription,
                            onPrefixClick = viewModel::appendCommitPrefix,
                            onCommitAndPush = viewModel::commitAndPush,
                            onGoToRepos = { navigateTab(ROUTE_REPOS) },
                        )
                    }

                    composable(ROUTE_SETTINGS) {
                        SettingsScreen(
                            user = user,
                            preferences = preferences,
                            onThemeModeChange = viewModel::setThemeMode,
                            onDynamicColorChange = viewModel::setDynamicColor,
                            onSignOut = viewModel::signOut,
                        )
                    }
                }
            }
        }
    }

    if (showBranchSheet && uiState.selectedRepo != null) {
        BranchSelectorSheet(
            branches = uiState.branches,
            selectedBranch = uiState.selectedBranch,
            defaultBranch = uiState.selectedRepo!!.defaultBranch,
            isCreating = uiState.isCreatingBranch,
            onSelectBranch = viewModel::selectBranch,
            onCreateBranch = viewModel::createBranch,
            onDismiss = { showBranchSheet = false },
        )
    }

    if (showRepoBrowser && uiState.selectedRepo != null) {
        RepoBrowserSheet(
            browserState = uiState.browserState,
            onNavigateDir = viewModel::browseDirectory,
            onSelectFile = { path -> viewModel.openRepoFileEditor(path) },
            onNewFileInDir = { dir -> viewModel.openNewFileEditor(dir) },
            onDismiss = { showRepoBrowser = false },
        )
    }

    val editorState = uiState.editorState
    if (editorState != null) {
        FileEditorSheet(
            editorState = editorState,
            onPathChange = viewModel::updateEditorPath,
            onContentChange = viewModel::updateEditorContent,
            onToggleDelete = viewModel::toggleEditorDelete,
            onSave = { viewModel.saveEditorToStage {} },
            onDismiss = viewModel::dismissEditor,
        )
    }
}
