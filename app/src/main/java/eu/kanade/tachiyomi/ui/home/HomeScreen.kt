@file:Suppress("ktlint:standard:max-line-length")

package eu.kanade.tachiyomi.ui.home

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteItem
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.material3.adaptive.navigationsuite.rememberNavigationSuiteScaffoldState
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastForEach
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import cafe.adriel.voyager.navigator.tab.LocalTabNavigator
import cafe.adriel.voyager.navigator.tab.TabNavigator
import eu.kanade.presentation.util.Screen
import eu.kanade.presentation.util.isTabletUi
import eu.kanade.tachiyomi.ui.browse.BrowseTab
import eu.kanade.tachiyomi.ui.download.DownloadQueueScreen
import eu.kanade.tachiyomi.ui.history.HistoryTab
import eu.kanade.tachiyomi.ui.library.LibraryTab
import eu.kanade.tachiyomi.ui.library.NovelsTab
import eu.kanade.tachiyomi.ui.manga.MangaScreen
import eu.kanade.tachiyomi.ui.more.MoreTab
import eu.kanade.tachiyomi.ui.updates.UpdatesTab
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import mihon.app.di.appGraph
import soup.compose.material.motion.animation.materialFadeThroughIn
import soup.compose.material.motion.animation.materialFadeThroughOut
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.util.collectAsState

enum class NavBarPlacement(val label: String, val subtitle: String) {
    BOTTOM_DOCKED("Bottom (Docked)", "Standard bar anchored at the bottom"),
    BOTTOM_FLOATING("Bottom (Floating)", "Floating pill hovering above the bottom"),
    TOP_DOCKED("Top (Docked)", "Docked navigation bar at the top of the screen"),
    TOP_FLOATING("Top (Floating)", "Floating pill at the top of the screen"),
}

private data class NavBarConfig(
    val placement: NavBarPlacement = NavBarPlacement.BOTTOM_DOCKED,
    val showLabels: Boolean = true,
)

private object HomeNavBarStore {
    private const val PREFS_NAME = "tsundoku_nav_bar"
    private const val KEY_PLACEMENT = "placement"
    private const val KEY_SHOW_LABELS = "show_labels"

    @Volatile
    private var initialized = false

    val config = MutableStateFlow(NavBarConfig())

    fun ensureLoaded(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val savedPlacement = prefs.getString(KEY_PLACEMENT, null)
                ?.let { name -> NavBarPlacement.entries.firstOrNull { it.name == name } }
                ?: NavBarPlacement.BOTTOM_DOCKED
            val showLabels = prefs.getBoolean(KEY_SHOW_LABELS, true)
            config.value = NavBarConfig(
                placement = savedPlacement,
                showLabels = showLabels,
            )
            initialized = true
        }
    }

    fun setPlacement(context: Context, placement: NavBarPlacement) {
        config.value = config.value.copy(placement = placement)
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PLACEMENT, placement.name)
            .apply()
    }

    fun setShowLabels(context: Context, showLabels: Boolean) {
        config.value = config.value.copy(showLabels = showLabels)
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_SHOW_LABELS, showLabels)
            .apply()
    }
}

object HomeScreen : Screen() {

    private val librarySearchEvent = Channel<String>()
    private val openTabEvent = Channel<Tab>()
    private val showBottomNavEvent = Channel<Boolean>()
    private val openNavStyleDialogEvent = Channel<Unit>(Channel.CONFLATED)

    // Counts tab changes, so deferred navigation can tell the user moved on. Snapshot state so a
    // waiting caller can observe it.
    var userTabChanges by mutableIntStateOf(0)
        private set

    @Suppress("ConstPropertyName")
    private const val TabFadeDuration = 200

    @Suppress("ConstPropertyName")
    private const val TabNavigatorKey = "HomeTabs"

    private val TABS = listOf(
        NovelsTab,
        LibraryTab,
        UpdatesTab,
        HistoryTab,
        BrowseTab,
        MoreTab,
    )

    private val JOINED_TABS = listOf(
        NovelsTab,
        UpdatesTab,
        HistoryTab,
        BrowseTab,
        MoreTab,
    )

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val context = LocalContext.current
        val libraryPreferences = remember { context.appGraph.libraryPreferences }
        val basePreferences = remember { context.appGraph.basePreferences }
        val isJoined by libraryPreferences.joinedLibrary.collectAsState()
        val hideMangaUi by basePreferences.hideMangaUi.collectAsState()
        val tabs = if (isJoined || hideMangaUi) JOINED_TABS else TABS

        remember(context) { HomeNavBarStore.ensureLoaded(context) }
        val navConfig by HomeNavBarStore.config.collectAsState()
        var showNavStyleDialog by remember { mutableStateOf(false) }

        TabNavigator(
            tab = NovelsTab,
            key = TabNavigatorKey,
        ) { tabNavigator ->
            // Provide usable navigator to content screen
            CompositionLocalProvider(LocalNavigator provides navigator) {
                val tabletUi = isTabletUi()

                val tabContent: @Composable () -> Unit = {
                    AnimatedContent(
                        targetState = tabNavigator.current,
                        transitionSpec = {
                            materialFadeThroughIn(
                                initialScale = 1f,
                                durationMillis = TabFadeDuration,
                            ) togetherWith materialFadeThroughOut(durationMillis = TabFadeDuration)
                        },
                        label = "tabContent",
                    ) {
                        tabNavigator.saveableState(key = "currentTab", it) {
                            it.Content()
                        }
                    }
                }

                if (tabletUi) {
                    val navigationSuiteType = NavigationSuiteType.NavigationRail
                    val navigationSuiteState = rememberNavigationSuiteScaffoldState()
                    LaunchedEffect(navigationSuiteState) {
                        navigationSuiteState.show()
                        showBottomNavEvent.receiveAsFlow().collectLatest {
                            navigationSuiteState.show()
                        }
                    }

                    NavigationSuiteScaffold(
                        navigationSuiteType = navigationSuiteType,
                        state = navigationSuiteState,
                        navigationSuiteColors = NavigationSuiteDefaults.colors(
                            navigationRailContainerColor = MaterialTheme.colorScheme
                                .surfaceColorAtElevation(3.dp),
                        ),
                        navigationItemVerticalArrangement = Arrangement.Center,
                        navigationItems = {
                            tabs.fastForEach { NavigationSuiteItem(it, navigationSuiteType) }
                        },
                    ) {
                        tabContent()
                    }
                } else {
                    var showNav by remember { mutableStateOf(true) }
                    LaunchedEffect(Unit) {
                        showBottomNavEvent.receiveAsFlow().collectLatest { show ->
                            showNav = show
                        }
                    }

                    when (navConfig.placement) {
                        NavBarPlacement.BOTTOM_DOCKED -> {
                            Column(modifier = Modifier.fillMaxSize()) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                        .then(
                                            if (showNav) {
                                                Modifier.consumeWindowInsets(WindowInsets.navigationBars)
                                            } else {
                                                Modifier
                                            },
                                        ),
                                ) {
                                    tabContent()
                                }
                                AnimatedVisibility(
                                    visible = showNav,
                                    enter = expandVertically(expandFrom = Alignment.Bottom) + fadeIn(),
                                    exit = shrinkVertically(shrinkTowards = Alignment.Bottom) + fadeOut(),
                                ) {
                                    DockedNavigationBar(
                                        tabs = tabs,
                                        isTop = false,
                                        showLabels = navConfig.showLabels,
                                        onLongPressBar = { showNavStyleDialog = true },
                                    )
                                }
                            }
                        }

                        NavBarPlacement.BOTTOM_FLOATING -> {
                            Box(modifier = Modifier.fillMaxSize()) {
                                tabContent()
                                AnimatedVisibility(
                                    visible = showNav,
                                    enter = slideInVertically { it } + fadeIn(),
                                    exit = slideOutVertically { it } + fadeOut(),
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .navigationBarsPadding()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                ) {
                                    FloatingNavigationPill(
                                        tabs = tabs,
                                        showLabels = navConfig.showLabels,
                                        onLongPressBar = { showNavStyleDialog = true },
                                    )
                                }
                            }
                        }

                        NavBarPlacement.TOP_DOCKED -> {
                            Column(modifier = Modifier.fillMaxSize()) {
                                AnimatedVisibility(
                                    visible = showNav,
                                    enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
                                    exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut(),
                                ) {
                                    DockedNavigationBar(
                                        tabs = tabs,
                                        isTop = true,
                                        showLabels = navConfig.showLabels,
                                        onLongPressBar = { showNavStyleDialog = true },
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                        .then(
                                            if (showNav) {
                                                Modifier.consumeWindowInsets(WindowInsets.statusBars)
                                            } else {
                                                Modifier
                                            },
                                        ),
                                ) {
                                    tabContent()
                                }
                            }
                        }

                        NavBarPlacement.TOP_FLOATING -> {
                            Column(modifier = Modifier.fillMaxSize()) {
                                AnimatedVisibility(
                                    visible = showNav,
                                    enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
                                    exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut(),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .statusBarsPadding()
                                            .padding(horizontal = 12.dp, vertical = 6.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        FloatingNavigationPill(
                                            tabs = tabs,
                                            showLabels = navConfig.showLabels,
                                            onLongPressBar = { showNavStyleDialog = true },
                                        )
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                        .then(
                                            if (showNav) {
                                                Modifier.consumeWindowInsets(WindowInsets.statusBars)
                                            } else {
                                                Modifier
                                            },
                                        ),
                                ) {
                                    tabContent()
                                }
                            }
                        }
                    }
                }
            }

            if (showNavStyleDialog) {
                NavBarStyleDialog(
                    config = navConfig,
                    onSelectPlacement = { placement ->
                        HomeNavBarStore.setPlacement(context, placement)
                    },
                    onToggleLabels = { showLabels ->
                        HomeNavBarStore.setShowLabels(context, showLabels)
                    },
                    onDismiss = { showNavStyleDialog = false },
                )
            }

            val goToNovelsTab = { tabNavigator.current = NovelsTab }

            BackHandler(enabled = tabNavigator.current != NovelsTab, onBack = goToNovelsTab)

            LaunchedEffect(Unit) {
                // Every way of switching tabs counts: bar, rail, back to Novels and opened tabs.
                launch {
                    snapshotFlow { tabNavigator.current }.drop(1).collect { userTabChanges++ }
                }
                launch {
                    openNavStyleDialogEvent.receiveAsFlow().collectLatest {
                        showNavStyleDialog = true
                    }
                }
                launch {
                    librarySearchEvent.receiveAsFlow().collectLatest {
                        goToNovelsTab()
                        NovelsTab.search(it)
                    }
                }
                launch {
                    openTabEvent.receiveAsFlow().collectLatest {
                        tabNavigator.current = when (it) {
                            is Tab.Library -> if (isJoined || hideMangaUi) NovelsTab else LibraryTab
                            Tab.Updates -> UpdatesTab
                            Tab.History -> HistoryTab
                            is Tab.Browse -> {
                                if (it.toExtensions) {
                                    BrowseTab.showExtension()
                                }
                                BrowseTab
                            }
                            is Tab.More -> MoreTab
                        }

                        if (it is Tab.Library && it.mangaIdToOpen != null) {
                            navigator.push(MangaScreen(it.mangaIdToOpen))
                        }
                        if (it is Tab.More && it.toDownloads) {
                            navigator.push(DownloadQueueScreen())
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun DockedNavigationBar(
        tabs: List<eu.kanade.presentation.util.Tab>,
        isTop: Boolean,
        showLabels: Boolean,
        onLongPressBar: () -> Unit,
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceColorAtElevation(3.dp),
            tonalElevation = 3.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (isTop) Modifier.statusBarsPadding() else Modifier.navigationBarsPadding()),
            ) {
                if (!isTop) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = if (showLabels) 6.dp else 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    tabs.fastForEach { tab ->
                        CustomNavBarItem(
                            tab = tab,
                            showLabel = showLabels,
                            onLongPress = onLongPressBar,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                if (isTop) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                }
            }
        }
    }

    @Composable
    private fun FloatingNavigationPill(
        tabs: List<eu.kanade.presentation.util.Tab>,
        showLabels: Boolean,
        onLongPressBar: () -> Unit,
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceColorAtElevation(6.dp),
            tonalElevation = 6.dp,
            shadowElevation = 8.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = if (showLabels) 6.dp else 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                tabs.fastForEach { tab ->
                    CustomNavBarItem(
                        tab = tab,
                        showLabel = showLabels,
                        onLongPress = onLongPressBar,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }

    @OptIn(ExperimentalFoundationApi::class)
    @Composable
    private fun CustomNavBarItem(
        tab: eu.kanade.presentation.util.Tab,
        showLabel: Boolean,
        onLongPress: () -> Unit,
        modifier: Modifier = Modifier,
    ) {
        val tabNavigator = LocalTabNavigator.current
        val navigator = LocalNavigator.currentOrThrow
        val scope = rememberCoroutineScope()
        val haptic = LocalHapticFeedback.current
        val selected = tabNavigator.current::class == tab::class
        val badge = tabBadge(tab)

        val indicatorColor = if (selected) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            Color.Transparent
        }
        val iconTint = if (selected) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        }
        val labelColor = if (selected) {
            MaterialTheme.colorScheme.onSurface
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        }

        Column(
            modifier = modifier
                .clip(RoundedCornerShape(16.dp))
                .combinedClickable(
                    onClick = {
                        if (!selected) {
                            tabNavigator.current = tab
                        } else {
                            scope.launch { tab.onReselect(navigator) }
                        }
                    },
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLongPress()
                    },
                )
                .padding(vertical = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(indicatorColor)
                    .padding(horizontal = 14.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (badge != null) {
                    BadgedBox(badge = { badge() }) {
                        Icon(
                            painter = tab.options.icon!!,
                            contentDescription = tab.options.title,
                            tint = iconTint,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                } else {
                    Icon(
                        painter = tab.options.icon!!,
                        contentDescription = tab.options.title,
                        tint = iconTint,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            if (showLabel) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = tab.options.title,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    color = labelColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }

    @Composable
    private fun NavBarStyleDialog(
        config: NavBarConfig,
        onSelectPlacement: (NavBarPlacement) -> Unit,
        onToggleLabels: (Boolean) -> Unit,
        onDismiss: () -> Unit,
    ) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Navigation Bar Style") },
            text = {
                Column {
                    NavBarPlacement.entries.forEach { placement ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSelectPlacement(placement) }
                                .padding(vertical = 8.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = config.placement == placement,
                                onClick = null,
                            )
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = placement.label,
                                    style = MaterialTheme.typography.bodyLarge,
                                )
                                Text(
                                    text = placement.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onToggleLabels(!config.showLabels) }
                            .padding(vertical = 6.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = "Show Labels",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Text(
                                text = "Turn off for compact icon-only bar",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = config.showLabels,
                            onCheckedChange = onToggleLabels,
                        )
                    }

                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Tip: Long-press any navigation icon anytime to reopen this menu.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = onDismiss) {
                    Text("Done")
                }
            },
        )
    }

    @Composable
    private fun NavigationSuiteItem(
        tab: eu.kanade.presentation.util.Tab,
        navigationSuiteType: NavigationSuiteType,
    ) {
        val tabNavigator = LocalTabNavigator.current
        val navigator = LocalNavigator.currentOrThrow
        val scope = rememberCoroutineScope()
        val selected = tabNavigator.current::class == tab::class
        NavigationSuiteItem(
            navigationSuiteType = navigationSuiteType,
            selected = selected,
            onClick = {
                if (!selected) {
                    tabNavigator.current = tab
                } else {
                    scope.launch { tab.onReselect(navigator) }
                }
            },
            icon = {
                Icon(
                    painter = tab.options.icon!!,
                    contentDescription = tab.options.title,
                )
            },
            label = {
                Text(
                    text = tab.options.title,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            badge = tabBadge(tab),
        )
    }

    @Composable
    private fun tabBadge(tab: eu.kanade.presentation.util.Tab): (@Composable () -> Unit)? {
        val context = LocalContext.current
        val count by produceState(initialValue = 0, tab) {
            val graph = context.appGraph
            when (tab) {
                is UpdatesTab -> {
                    combine(
                        graph.libraryPreferences.newShowUpdatesCount.changes(),
                        graph.libraryPreferences.newUpdatesCount.changes(),
                    ) { show, count ->
                        if (show) count else 0
                    }
                        .collectLatest { value = it }
                }

                is BrowseTab -> {
                    graph.sourcePreferences.extensionUpdatesCount.changes()
                        .collectLatest { value = it }
                }

                else -> value = 0
            }
        }
        if (count <= 0) return null
        return {
            Badge {
                val desc = when (tab) {
                    is UpdatesTab -> pluralStringResource(
                        MR.plurals.notification_chapters_generic,
                        count = count,
                        count,
                    )

                    is BrowseTab -> pluralStringResource(
                        MR.plurals.update_check_notification_ext_updates,
                        count = count,
                        count,
                    )

                    else -> null
                }
                Text(
                    text = count.toString(),
                    modifier = Modifier.semantics {
                        if (desc != null) contentDescription = desc
                    },
                )
            }
        }
    }

    suspend fun search(query: String) {
        librarySearchEvent.send(query)
    }

    suspend fun openTab(tab: Tab) {
        openTabEvent.send(tab)
    }

    suspend fun showBottomNav(show: Boolean) {
        showBottomNavEvent.send(show)
    }

    fun openNavBarStyleDialog() {
        openNavStyleDialogEvent.trySend(Unit)
    }

    sealed interface Tab {
        data class Library(val mangaIdToOpen: Long? = null) : Tab
        data object Updates : Tab
        data object History : Tab
        data class Browse(val toExtensions: Boolean = false) : Tab
        data class More(val toDownloads: Boolean = false) : Tab
    }
}
