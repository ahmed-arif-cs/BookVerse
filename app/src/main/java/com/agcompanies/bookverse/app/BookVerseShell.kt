package com.agcompanies.bookverse.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.LibraryBooks
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.DownloadDone
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavOptionsBuilder
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.agcompanies.bookverse.R
import com.agcompanies.bookverse.core.theme.AppColors
import com.agcompanies.bookverse.core.theme.AppRadii
import com.agcompanies.bookverse.core.theme.AppSpacing
import com.agcompanies.bookverse.core.theme.LocalReduceEffects
import com.agcompanies.bookverse.features.bookdetails.BookDetailsScreen
import com.agcompanies.bookverse.features.discover.DiscoverScreen
import com.agcompanies.bookverse.features.home.HomeScreen
import com.agcompanies.bookverse.features.library.LibraryScreen
import com.agcompanies.bookverse.features.reader.ReaderScreen
import com.agcompanies.bookverse.features.settings.SettingsScreen
import com.agcompanies.bookverse.features.writer.WriterIntroScreen
import com.agcompanies.bookverse.features.writer.WriterSubmissionScreen
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookVerseShell(
    viewModel: BookVerseViewModel,
    navController: NavHostController = rememberNavController(),
) {
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val destination = backStackEntry?.destination
    val reduceEffects = LocalReduceEffects.current

    val showSuggestion by viewModel.showReduceEffectsSuggestion.collectAsState()

    val isTopLevelTab = destination.isPrimaryTab()

    BackHandler(enabled = drawerState.isOpen) {
        scope.launch { drawerState.close() }
    }

    fun navigateTopLevel(route: BookVerseRoute) {
        val options: NavOptionsBuilder.() -> Unit = {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = route !is BookVerseRoute.Library
        }
        when (route) {
            BookVerseRoute.Home -> navController.navigate(BookVerseRoute.Home, options)
            BookVerseRoute.Discover -> navController.navigate(BookVerseRoute.Discover, options)
            is BookVerseRoute.Library -> navController.navigate(route, options)
            BookVerseRoute.Settings -> navController.navigate(BookVerseRoute.Settings, options)
            is BookVerseRoute.BookDetails -> navController.navigate(route, options)
            is BookVerseRoute.Reader -> navController.navigate(route, options)
            is BookVerseRoute.Placeholder -> navController.navigate(route, options)
            BookVerseRoute.WriterIntro -> navController.navigate(BookVerseRoute.WriterIntro, options)
            is BookVerseRoute.WriterSubmission -> navController.navigate(route, options)
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = isTopLevelTab,
        drawerContent = {
            BookVerseDrawerContent(
                destination = destination,
                reduceEffects = reduceEffects,
                onSelectDestination = { target ->
                    scope.launch { drawerState.close() }
                    when (target) {
                        is BookVerseRoute.Home,
                        is BookVerseRoute.Discover,
                        is BookVerseRoute.Library,
                        is BookVerseRoute.Settings -> navigateTopLevel(target)
                        is BookVerseRoute.Placeholder -> navController.navigate(target)
                        is BookVerseRoute.BookDetails -> navController.navigate(target)
                        is BookVerseRoute.Reader -> navController.navigate(target)
                        BookVerseRoute.WriterIntro -> navController.navigate(BookVerseRoute.WriterIntro)
                        is BookVerseRoute.WriterSubmission -> navController.navigate(target)
                    }
                },
            )
        },
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                containerColor = AppColors.Background,
                topBar = {
                    if (isTopLevelTab) {
                        CenterAlignedTopAppBar(
                            title = {
                                Text(
                                    text = stringResource(R.string.app_name),
                                    fontWeight = FontWeight.Bold,
                                )
                            },
                            navigationIcon = {
                                IconButton(
                                    onClick = { scope.launch { drawerState.open() } },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("drawer_menu_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Menu,
                                        contentDescription = stringResource(R.string.cd_open_menu),
                                    )
                                }
                            },
                            actions = {
                                IconButton(
                                    onClick = { navigateTopLevel(BookVerseRoute.Discover) },
                                    modifier = Modifier.minimumInteractiveComponentSize(),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Search,
                                        contentDescription = stringResource(R.string.cd_search_catalogue),
                                    )
                                }
                                IconButton(
                                    onClick = { navigateTopLevel(BookVerseRoute.Library(0)) },
                                    modifier = Modifier.minimumInteractiveComponentSize(),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.AccountCircle,
                                        contentDescription = stringResource(R.string.cd_reader_profile),
                                    )
                                }
                            },
                            colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                                containerColor = AppColors.Background,
                                titleContentColor = AppColors.TextPrimary,
                            ),
                        )
                    }
                },
                bottomBar = {
                    if (isTopLevelTab && !useRail) {
                        BookVerseBottomBar(
                            destination = destination,
                            reduceEffects = reduceEffects,
                            onNavigate = ::navigateTopLevel,
                        )
                    }
                },
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    if (isTopLevelTab && useRail) {
                        BookVerseNavigationRail(
                            destination = destination,
                            reduceEffects = reduceEffects,
                            onNavigate = ::navigateTopLevel,
                        )
                    }
                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        BookVerseNavHost(
                            navController = navController,
                            viewModel = viewModel,
                        )
                    }
                }
            }
        }
    }

    if (showSuggestion) {
        val dialogColor = if (reduceEffects) AppColors.Surface else AppColors.GlassSurface
        AlertDialog(
            onDismissRequest = viewModel::dismissReduceEffectsSuggestion,
            containerColor = dialogColor,
            title = { Text(stringResource(R.string.reduce_effects_suggestion_title)) },
            text = { Text(stringResource(R.string.reduce_effects_suggestion_body)) },
            confirmButton = {
                TextButton(
                    onClick = viewModel::acceptReduceEffectsSuggestion,
                    modifier = Modifier.testTag("reduce_effects_suggest_accept"),
                ) {
                    Text(stringResource(R.string.reduce_effects_suggestion_accept))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = viewModel::dismissReduceEffectsSuggestion,
                    modifier = Modifier.testTag("reduce_effects_suggest_decline"),
                ) {
                    Text(stringResource(R.string.reduce_effects_suggestion_decline))
                }
            },
        )
    }
}

@Composable
private fun BookVerseNavHost(
    navController: NavHostController,
    viewModel: BookVerseViewModel,
) {
    val homeState by viewModel.homeCatalogue.collectAsState()
    val homeLanguage by viewModel.homeLanguage.collectAsState()
    val debugState by viewModel.debugState.collectAsState()
    val syncStatus by viewModel.catalogueSyncStatus.collectAsState()
    val continueReadingBook by viewModel.continueReadingBook.collectAsState()
    val searchState by viewModel.searchState.collectAsState()
    val searchResults by viewModel.searchResults.collectAsState()

    NavHost(
        navController = navController,
        startDestination = BookVerseRoute.Home,
    ) {
        composable<BookVerseRoute.Home> {
            HomeScreen(
                homeState = homeState,
                selectedLanguage = homeLanguage,
                debugState = debugState,
                continueReadingBook = continueReadingBook,
                isOfflineFallback = syncStatus.isOfflineFallback,
                onSelectLanguage = viewModel::selectHomeLanguage,
                onSelectDebugState = viewModel::setDebugState,
                onRetry = { viewModel.loadHomeCatalogue(forceRefresh = true) },
                onOpenBook = { id -> navController.navigate(BookVerseRoute.BookDetails(id)) },
            )
        }
        composable<BookVerseRoute.Discover> {
            DiscoverScreen(
                searchState = searchState,
                resultsState = searchResults,
                debugState = debugState,
                isOfflineFallback = syncStatus.isOfflineFallback,
                onQueryChange = viewModel::setSearchQuery,
                onFiltersChange = viewModel::setSearchFilters,
                onPageChange = viewModel::setSearchPage,
                onSelectDebugState = viewModel::setDebugState,
                onRetry = viewModel::retrySearch,
                onOpenBook = { id -> navController.navigate(BookVerseRoute.BookDetails(id)) },
            )
        }
        composable<BookVerseRoute.Library> { entry ->
            val route = entry.toRoute<BookVerseRoute.Library>()
            LibraryScreen(
                initialTabIndex = route.initialTabIndex,
                viewModel = viewModel,
                onOpenBook = { id -> navController.navigate(BookVerseRoute.BookDetails(id)) },
                onOpenReader = { id, location ->
                    navController.navigate(BookVerseRoute.Reader(bookId = id, initialLocation = location))
                },
            )
        }
        composable<BookVerseRoute.Settings> {
            SettingsScreen(
                viewModel = viewModel,
                onOpenAbout = { navController.navigate(BookVerseRoute.Placeholder("about", isStub = false)) },
                onOpenWriterMode = { navController.navigate(BookVerseRoute.WriterIntro) },
            )
        }
        composable<BookVerseRoute.BookDetails> { entry ->
            val route = entry.toRoute<BookVerseRoute.BookDetails>()
            BookDetailsScreen(
                bookId = route.bookId,
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onReadBook = { id -> navController.navigate(BookVerseRoute.Reader(bookId = id)) },
            )
        }
        composable<BookVerseRoute.Reader> { entry ->
            val route = entry.toRoute<BookVerseRoute.Reader>()
            ReaderScreen(
                bookId = route.bookId,
                initialLocation = route.initialLocation,
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
            )
        }
        composable<BookVerseRoute.Placeholder> { entry ->
            val route = entry.toRoute<BookVerseRoute.Placeholder>()
            PlaceholderScreen(
                titleKey = route.titleKey,
                isStub = route.isStub,
                onBack = { navController.popBackStack() },
            )
        }
        composable<BookVerseRoute.WriterIntro> {
            WriterIntroScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onOpenForm = { draftId ->
                    navController.navigate(BookVerseRoute.WriterSubmission(draftId = draftId))
                },
            )
        }
        composable<BookVerseRoute.WriterSubmission> { entry ->
            val route = entry.toRoute<BookVerseRoute.WriterSubmission>()
            WriterSubmissionScreen(
                initialDraftId = route.draftId,
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
            )
        }
    }
}

private data class PrimaryNavItem(
    val route: BookVerseRoute,
    val labelRes: Int,
    val icon: ImageVector,
    val tag: String,
    val matches: (NavDestination?) -> Boolean,
)

@Composable
private fun rememberPrimaryNavItems(): List<PrimaryNavItem> = listOf(
    PrimaryNavItem(
        route = BookVerseRoute.Home,
        labelRes = R.string.nav_home,
        icon = Icons.Outlined.Home,
        tag = "bottom_nav_home",
        matches = { it?.hasRoute<BookVerseRoute.Home>() == true },
    ),
    PrimaryNavItem(
        route = BookVerseRoute.Discover,
        labelRes = R.string.nav_discover,
        icon = Icons.Outlined.Explore,
        tag = "bottom_nav_discover",
        matches = { it?.hasRoute<BookVerseRoute.Discover>() == true },
    ),
    PrimaryNavItem(
        route = BookVerseRoute.Library(0),
        labelRes = R.string.nav_library,
        icon = Icons.AutoMirrored.Outlined.LibraryBooks,
        tag = "bottom_nav_library",
        matches = { it?.hasRoute<BookVerseRoute.Library>() == true },
    ),
    PrimaryNavItem(
        route = BookVerseRoute.Settings,
        labelRes = R.string.nav_settings,
        icon = Icons.Outlined.Settings,
        tag = "bottom_nav_settings",
        matches = { it?.hasRoute<BookVerseRoute.Settings>() == true },
    ),
)

@Composable
private fun BookVerseBottomBar(
    destination: NavDestination?,
    reduceEffects: Boolean,
    onNavigate: (BookVerseRoute) -> Unit,
) {
    val items = rememberPrimaryNavItems()
    val containerColor = if (reduceEffects) AppColors.Surface else AppColors.GlassSurface
    Surface(
        color = containerColor,
        border = BorderStroke(1.dp, if (reduceEffects) AppColors.Border else AppColors.GlassBorder),
        shadowElevation = if (reduceEffects) 0.dp else 4.dp,
    ) {
        NavigationBar(
            containerColor = Color.Transparent,
            tonalElevation = 0.dp,
        ) {
            items.forEach { item ->
                NavigationBarItem(
                    selected = item.matches(destination),
                    onClick = { onNavigate(item.route) },
                    icon = { Icon(item.icon, contentDescription = null) },
                    label = { Text(stringResource(item.labelRes), maxLines = 1) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = AppColors.DeepTeal,
                        selectedTextColor = AppColors.DeepTeal,
                        indicatorColor = AppColors.Secondary,
                        unselectedIconColor = AppColors.TextSecondary,
                        unselectedTextColor = AppColors.TextSecondary,
                    ),
                    modifier = Modifier.testTag(item.tag),
                )
            }
        }
    }
}

@Composable
private fun BookVerseNavigationRail(
    destination: NavDestination?,
    reduceEffects: Boolean,
    onNavigate: (BookVerseRoute) -> Unit,
) {
    val items = rememberPrimaryNavItems()
    Surface(
        color = if (reduceEffects) AppColors.Surface else AppColors.GlassSurface,
        border = BorderStroke(1.dp, AppColors.Border),
    ) {
        NavigationRail(containerColor = Color.Transparent) {
            items.forEach { item ->
                NavigationRailItem(
                    selected = item.matches(destination),
                    onClick = { onNavigate(item.route) },
                    icon = { Icon(item.icon, contentDescription = null) },
                    label = { Text(stringResource(item.labelRes), maxLines = 1) },
                    colors = NavigationRailItemDefaults.colors(
                        selectedIconColor = AppColors.DeepTeal,
                        selectedTextColor = AppColors.DeepTeal,
                        indicatorColor = AppColors.Secondary,
                    ),
                    modifier = Modifier.testTag(item.tag),
                )
            }
        }
    }
}

@Composable
private fun BookVerseDrawerContent(
    destination: NavDestination?,
    reduceEffects: Boolean,
    onSelectDestination: (BookVerseRoute) -> Unit,
) {
    val containerColor = if (reduceEffects) AppColors.Surface else AppColors.GlassSurface
    val borderColor = if (reduceEffects) AppColors.Border else AppColors.GlassBorder
    val drawerShape = RoundedCornerShape(
        topEnd = AppRadii.Drawer,
        bottomEnd = AppRadii.Drawer,
    )

    CompositionLocalProvider(LocalContentColor provides AppColors.TextPrimary) {
        Box(
            modifier = Modifier
                .widthIn(min = 240.dp, max = 336.dp)
                .fillMaxHeight()
                .background(color = containerColor, shape = drawerShape)
                .border(width = 1.dp, color = borderColor, shape = drawerShape)
                .testTag("navigation_drawer"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .statusBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = AppSpacing.Large, vertical = AppSpacing.Medium),
            ) {
            // Logo placeholder header (preserves AGENTS.md C1)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.Medium),
            ) {
                Surface(
                    shape = RoundedCornerShape(AppRadii.Card),
                    color = AppColors.Secondary,
                    border = BorderStroke(1.dp, AppColors.Border),
                    modifier = Modifier.size(48.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.MenuBook,
                            contentDescription = stringResource(R.string.logo_placeholder),
                            tint = AppColors.DeepTeal,
                        )
                    }
                }
                Column {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        text = stringResource(R.string.app_tagline),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = stringResource(R.string.logo_placeholder),
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = AppColors.PrimaryDark,
                            letterSpacing = 0.8.sp,
                        ),
                    )
                }
            }

            Spacer(Modifier.height(AppSpacing.Large))

            // Profile card
            Surface(
                shape = RoundedCornerShape(AppRadii.Card),
                color = AppColors.Surface,
                border = BorderStroke(1.dp, AppColors.Border),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(AppSpacing.Medium),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = CircleShape,
                        color = AppColors.Secondary,
                        modifier = Modifier.size(40.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.AccountCircle,
                                contentDescription = null,
                                tint = AppColors.DeepTeal,
                            )
                        }
                    }
                    Spacer(Modifier.width(AppSpacing.Medium))
                    Column {
                        Text(
                            text = stringResource(R.string.drawer_profile_title),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = stringResource(R.string.drawer_profile_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }

            Spacer(Modifier.height(AppSpacing.Medium))
            HorizontalDivider(color = AppColors.Border)
            Spacer(Modifier.height(AppSpacing.Small))

            val drawerItemColors = NavigationDrawerItemDefaults.colors(
                selectedContainerColor = AppColors.Secondary,
                selectedIconColor = AppColors.DeepTeal,
                selectedTextColor = AppColors.DeepTeal,
                unselectedContainerColor = Color.Transparent,
                unselectedIconColor = AppColors.TextPrimary,
                unselectedTextColor = AppColors.TextPrimary,
            )

            DrawerEntry(
                label = stringResource(R.string.nav_home),
                icon = Icons.Outlined.Home,
                selected = destination?.hasRoute<BookVerseRoute.Home>() == true,
                colors = drawerItemColors,
                tag = "drawer_home",
                onClick = { onSelectDestination(BookVerseRoute.Home) },
            )
            DrawerEntry(
                label = stringResource(R.string.nav_discover),
                icon = Icons.Outlined.Explore,
                selected = destination?.hasRoute<BookVerseRoute.Discover>() == true,
                colors = drawerItemColors,
                tag = "drawer_discover",
                onClick = { onSelectDestination(BookVerseRoute.Discover) },
            )
            DrawerEntry(
                label = stringResource(R.string.drawer_my_library),
                icon = Icons.AutoMirrored.Outlined.LibraryBooks,
                selected = destination?.hasRoute<BookVerseRoute.Library>() == true,
                colors = drawerItemColors,
                tag = "drawer_library",
                onClick = { onSelectDestination(BookVerseRoute.Library(0)) },
            )
            DrawerEntry(
                label = stringResource(R.string.drawer_downloads),
                icon = Icons.Outlined.DownloadDone,
                selected = false,
                colors = drawerItemColors,
                tag = "drawer_downloads",
                onClick = { onSelectDestination(BookVerseRoute.Library(0)) },
            )
            DrawerEntry(
                label = stringResource(R.string.drawer_bookmarks),
                icon = Icons.Outlined.BookmarkBorder,
                selected = false,
                colors = drawerItemColors,
                tag = "drawer_bookmarks",
                onClick = { onSelectDestination(BookVerseRoute.Library(1)) },
            )
            DrawerEntry(
                label = stringResource(R.string.drawer_history),
                icon = Icons.Outlined.History,
                selected = false,
                colors = drawerItemColors,
                tag = "drawer_history",
                onClick = { onSelectDestination(BookVerseRoute.Library(2)) },
            )
            DrawerEntry(
                label = stringResource(R.string.drawer_lists),
                icon = Icons.Outlined.FolderCopy,
                selected = false,
                colors = drawerItemColors,
                tag = "drawer_lists",
                onClick = { onSelectDestination(BookVerseRoute.Library(3)) },
            )
            DrawerEntry(
                label = stringResource(R.string.drawer_achievements),
                icon = Icons.Outlined.EmojiEvents,
                selected = false,
                colors = drawerItemColors,
                tag = "drawer_achievements",
                onClick = { onSelectDestination(BookVerseRoute.Placeholder("achievements", isStub = false)) },
            )
            DrawerEntry(
                label = stringResource(R.string.drawer_become_writer),
                icon = Icons.Outlined.EditNote,
                selected = destination?.hasRoute<BookVerseRoute.WriterIntro>() == true ||
                    destination?.hasRoute<BookVerseRoute.WriterSubmission>() == true,
                colors = drawerItemColors,
                tag = "drawer_become_writer",
                onClick = { onSelectDestination(BookVerseRoute.WriterIntro) },
            )

            HorizontalDivider(color = AppColors.Border, modifier = Modifier.padding(vertical = AppSpacing.Small))

            DrawerEntry(
                label = stringResource(R.string.nav_settings),
                icon = Icons.Outlined.Settings,
                selected = destination?.hasRoute<BookVerseRoute.Settings>() == true,
                colors = drawerItemColors,
                tag = "drawer_settings",
                onClick = { onSelectDestination(BookVerseRoute.Settings) },
            )
            DrawerEntry(
                label = stringResource(R.string.drawer_help),
                icon = Icons.AutoMirrored.Outlined.HelpOutline,
                selected = false,
                colors = drawerItemColors,
                tag = "drawer_help",
                onClick = { onSelectDestination(BookVerseRoute.Placeholder("help", isStub = false)) },
            )
            DrawerEntry(
                label = stringResource(R.string.drawer_about),
                icon = Icons.Outlined.Info,
                selected = false,
                colors = drawerItemColors,
                tag = "drawer_about",
                onClick = { onSelectDestination(BookVerseRoute.Placeholder("about", isStub = false)) },
            )
            DrawerEntry(
                label = stringResource(R.string.drawer_share),
                icon = Icons.Outlined.Share,
                selected = false,
                isStub = true,
                colors = drawerItemColors,
                tag = "drawer_share",
                onClick = { onSelectDestination(BookVerseRoute.Placeholder("share", isStub = true)) },
            )
            DrawerEntry(
                label = stringResource(R.string.drawer_rate_us),
                icon = Icons.Outlined.StarOutline,
                selected = false,
                isStub = true,
                colors = drawerItemColors,
                tag = "drawer_rate_us",
                onClick = { onSelectDestination(BookVerseRoute.Placeholder("rate_us", isStub = true)) },
            )
        }
        }
    }
}

@Composable
private fun DrawerEntry(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    colors: androidx.compose.material3.NavigationDrawerItemColors,
    tag: String,
    onClick: () -> Unit,
    isStub: Boolean = false,
) {
    NavigationDrawerItem(
        label = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(label, modifier = Modifier.weight(1f))
                if (isStub) {
                    Spacer(Modifier.width(AppSpacing.Small))
                    Text(
                        text = stringResource(R.string.stub_badge),
                        style = MaterialTheme.typography.labelSmall.copy(color = AppColors.PrimaryDark),
                    )
                }
            }
        },
        icon = { Icon(icon, contentDescription = null) },
        selected = selected,
        onClick = onClick,
        colors = colors,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag(tag),
    )
}

private fun NavDestination?.isPrimaryTab(): Boolean {
    if (this == null) return true
    return hasRoute<BookVerseRoute.Home>() ||
        hasRoute<BookVerseRoute.Discover>() ||
        hasRoute<BookVerseRoute.Library>() ||
        hasRoute<BookVerseRoute.Settings>()
}
