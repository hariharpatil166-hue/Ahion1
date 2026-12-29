@file:Suppress("ktlint:standard:max-line-length")

package eu.kanade.tachiyomi.ui.home

import androidx.compose.material.icons.outlined.Home
import eu.kanade.tachiyomi.ui.theme.CinematicUiStore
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
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastForEach
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import cafe.adriel.voyager.navigator.tab.LocalTabNavigator
import cafe.adriel.voyager.navigator.tab.TabNavigator
import eu.kanade.presentation.util.Screen
import eu.kanade.presentation.util.isTabletUi
import eu.kanade.tachiyomi.ui.browse.BrowseTab
import eu.kanade.tachiyomi.ui.discover.DiscoverTab
import eu.kanade.tachiyomi.ui.download.DownloadQueueScreen
import eu.kanade.tachiyomi.ui.history.HistoryTab
import eu.kanade.tachiyomi.ui.library.FilteredLibraryStore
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
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Close
import kotlin.math.roundToInt
import soup.compose.material.motion.animation.materialFadeThroughIn
import soup.compose.material.motion.animation.materialFadeThroughOut
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.util.collectAsState

enum class NavBarPlacement(val label: String, val subtitle: String) {
    FLOATING_BUBBLE("Floating Bubble (Scorecard)", "Draggable glass pill; tap to expand, long-press for Secret Library"),
    BOTTOM_FLOATING("Bottom (Floating)", "Floating pill hovering above the bottom"),
    BOTTOM_LEFT_CORNER("Bottom Left Corner", "Compact floating bar anchored to the bottom-left corner"),
    BOTTOM_RIGHT_CORNER("Bottom Right Corner", "Compact floating bar anchored to the bottom-right corner"),
    BOTTOM_DOCKED("Bottom (Docked)", "Standard bar anchored at the bottom"),
    TOP_DOCKED("Top (Docked)", "Docked navigation bar at the top of the screen"),
    TOP_FLOATING("Top (Floating)", "Floating pill at the top of the screen"),
}

private data class NavBarConfig(
    val placement: NavBarPlacement = NavBarPlacement.FLOATING_BUBBLE,
    val showLabels: Boolean = false,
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
                ?: NavBarPlacement.FLOATING_BUBBLE
            val showLabels = prefs.getBoolean(KEY_SHOW_LABELS, false)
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
        DiscoverTab,
        UpdatesTab,
        HistoryTab,
        BrowseTab,
        MoreTab,
    )

    private val JOINED_TABS = listOf(
        NovelsTab,
        DiscoverTab,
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

        remember(context) {
            HomeNavBarStore.ensureLoaded(context)
            FilteredLibraryStore.ensureLoaded(context)
            CinematicUiStore.ensureLoaded(context)
        }
        val navConfig by HomeNavBarStore.config.collectAsState()
        val libraries by FilteredLibraryStore.libraries.collectAsState()
        val unlockedSecret by FilteredLibraryStore.unlockedSecretSession.collectAsState()
        val secretPinHash by FilteredLibraryStore.secretPinHash.collectAsState()
        val hasSecretLibrary = libraries.any { it.isSecret }
        var showNavStyleDialog by remember { mutableStateOf(false) }
        var showSecretPinDialog by remember { mutableStateOf(false) }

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

                    val onLongPressSecretOrStyle: () -> Unit = {
                        when {
                            unlockedSecret && hasSecretLibrary -> {
                                FilteredLibraryStore.lockSecretLibraries(context)
                            }
                            hasSecretLibrary -> {
                                if (!secretPinHash.isNullOrBlank()) {
                                    showSecretPinDialog = true
                                } else {
                                    FilteredLibraryStore.unlockSecretLibraries(context, switchToFirstSecret = true)
                                    tabNavigator.current = if (isJoined || hideMangaUi) NovelsTab else LibraryTab
                                }
                            }
                            else -> {
                                showNavStyleDialog = true
                            }
                        }
                    }

                    when (navConfig.placement) {
                        NavBarPlacement.FLOATING_BUBBLE -> {
                            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                                tabContent()
                                AnimatedVisibility(
                                    visible = showNav,
                                    enter = fadeIn(),
                                    exit = fadeOut(),
                                    modifier = Modifier.fillMaxSize(),
                                ) {
                                    FloatingScorecardNav(
                                        tabs = tabs,
                                        showLabels = navConfig.showLabels,
                                        maxWidth = maxWidth,
                                        maxHeight = maxHeight,
                                        secretUnlocked = unlockedSecret && hasSecretLibrary,
                                        onLongPressBubble = onLongPressSecretOrStyle,
                                        onOpenStyleDialog = { showNavStyleDialog = true },
                                    )
                                }
                            }
                        }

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

                        NavBarPlacement.BOTTOM_FLOATING,
                        NavBarPlacement.BOTTOM_LEFT_CORNER,
                        NavBarPlacement.BOTTOM_RIGHT_CORNER,
                        -> {
                            val barAlignment = when (navConfig.placement) {
                                NavBarPlacement.BOTTOM_LEFT_CORNER -> Alignment.BottomStart
                                NavBarPlacement.BOTTOM_RIGHT_CORNER -> Alignment.BottomEnd
                                else -> Alignment.BottomCenter
                            }
                            val isCorner = navConfig.placement != NavBarPlacement.BOTTOM_FLOATING
                            Box(modifier = Modifier.fillMaxSize()) {
                                tabContent()
                                AnimatedVisibility(
                                    visible = showNav,
                                    enter = slideInVertically { it } + fadeIn(),
                                    exit = slideOutVertically { it } + fadeOut(),
                                    modifier = Modifier
                                        .align(barAlignment)
                                        .navigationBarsPadding()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                ) {
                                    FloatingNavigationPill(
                                        tabs = tabs,
                                        showLabels = if (isCorner) false else navConfig.showLabels,
                                        compact = isCorner,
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

            if (showSecretPinDialog) {
                var pinInput by remember { mutableStateOf("") }
                var pinError by remember { mutableStateOf(false) }

                AlertDialog(
                    onDismissRequest = { showSecretPinDialog = false },
                    title = { Text("Secret Library") },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = pinInput,
                                onValueChange = { input ->
                                    if (input.length <= 4 && input.all { it.isDigit() }) {
                                        pinInput = input
                                        pinError = false
                                    }
                                },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                placeholder = { Text("Enter 4-digit PIN") },
                                isError = pinError,
                                supportingText = {
                                    if (pinError) Text("Incorrect PIN") else Text("Unlock hidden library")
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    },
                    confirmButton = {
                        TextButton(
                            enabled = pinInput.length == 4,
                            onClick = {
                                if (FilteredLibraryStore.verifySecretPin(pinInput)) {
                                    FilteredLibraryStore.unlockSecretLibraries(context, switchToFirstSecret = true)
                                    showSecretPinDialog = false
                                    tabNavigator.current = if (isJoined || hideMangaUi) NovelsTab else LibraryTab
                                } else {
                                    pinError = true
                                    pinInput = ""
                                }
                            },
                        ) {
                            Text("Unlock")
                        }
                    },
                    dismissButton = {
                        Row {
                            TextButton(
                                onClick = {
                                    showSecretPinDialog = false
                                    showNavStyleDialog = true
                                },
                            ) {
                                Text("Nav Style")
                            }
                            TextButton(onClick = { showSecretPinDialog = false }) {
                                Text("Cancel")
                            }
                        }
                    },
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
                FiveSlotNavRow(
                    tabs = tabs,
                    showLabels = showLabels,
                    isDarkGlass = false,
                    onLongPress = onLongPressBar,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = if (showLabels) 6.dp else 8.dp),
                )
                if (isTop) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                }
            }
        }
    }

    @OptIn(ExperimentalFoundationApi::class)
    @Composable
    private fun FloatingScorecardNav(
        tabs: List<eu.kanade.presentation.util.Tab>,
        showLabels: Boolean,
        maxWidth: androidx.compose.ui.unit.Dp,
        maxHeight: androidx.compose.ui.unit.Dp,
        secretUnlocked: Boolean,
        onLongPressBubble: () -> Unit,
        onOpenStyleDialog: () -> Unit,
    ) {
        val tabNavigator = LocalTabNavigator.current
        val haptic = LocalHapticFeedback.current
        val density = LocalDensity.current

        var expanded by remember { mutableStateOf(false) }

        val maxWidthPx = with(density) { maxWidth.toPx() }
        val maxHeightPx = with(density) { maxHeight.toPx() }
        val bubbleSizePx = with(density) { 58.dp.toPx() }
        val marginPx = with(density) { 16.dp.toPx() }

        var offsetX by remember(maxWidthPx) {
            mutableFloatStateOf((maxWidthPx - bubbleSizePx - marginPx).coerceAtLeast(marginPx))
        }
        var offsetY by remember(maxHeightPx) {
            mutableFloatStateOf((maxHeightPx * 0.78f).coerceIn(marginPx * 3f, (maxHeightPx - bubbleSizePx - marginPx * 4f).coerceAtLeast(marginPx * 3f)))
        }

        Box(modifier = Modifier.fillMaxSize()) {
            if (expanded) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                            indication = null,
                            onClick = { expanded = false },
                        ),
                )

                Surface(
                    shape = RoundedCornerShape(30.dp),
                    color = Color(0xEB12151E),
                    shadowElevation = 14.dp,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (secretUnlocked) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                        } else {
                            Color.White.copy(alpha = 0.22f)
                        },
                    ),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 14.dp)
                        .fillMaxWidth()
                        .animateContentSize(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FiveSlotNavRow(
                            tabs = tabs,
                            showLabels = showLabels,
                            isDarkGlass = true,
                            onLongPress = onOpenStyleDialog,
                            modifier = Modifier.weight(1f),
                        )
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.10f))
                                .combinedClickable(
                                    onClick = { expanded = false },
                                    onLongClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        expanded = false
                                        onLongPressBubble()
                                    },
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = MaterialSymbols.Rounded.Close,
                                contentDescription = "Collapse",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            } else {
                val activeTab = tabs.firstOrNull { it::class == tabNavigator.current::class } ?: tabs.first()
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = Color(0xE812151E),
                    shadowElevation = 12.dp,
                    border = BorderStroke(
                        width = 1.2.dp,
                        color = if (secretUnlocked) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            Color.White.copy(alpha = 0.26f)
                        },
                    ),
                    modifier = Modifier
                        .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
                        .pointerInput(maxWidthPx, maxHeightPx) {
                            detectDragGestures(
                                onDragEnd = {
                                    val mid = (maxWidthPx - bubbleSizePx) / 2f
                                    offsetX = if (offsetX < mid) {
                                        marginPx
                                    } else {
                                        (maxWidthPx - bubbleSizePx - marginPx).coerceAtLeast(marginPx)
                                    }
                                },
                            ) { change, dragAmount ->
                                change.consume()
                                offsetX = (offsetX + dragAmount.x).coerceIn(
                                    marginPx,
                                    (maxWidthPx - bubbleSizePx - marginPx).coerceAtLeast(marginPx),
                                )
                                offsetY = (offsetY + dragAmount.y).coerceIn(
                                    marginPx * 3f,
                                    (maxHeightPx - bubbleSizePx - marginPx * 4f).coerceAtLeast(marginPx * 3f),
                                )
                            }
                        }
                        .clip(RoundedCornerShape(28.dp))
                        .combinedClickable(
                            onClick = { expanded = true },
                            onLongClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onLongPressBubble()
                            },
                        ),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            painter = activeTab.options.icon!!,
                            contentDescription = activeTab.options.title,
                            tint = Color.White,
                            modifier = Modifier.size(22.dp),
                        )
                        if (secretUnlocked) {
                            Icon(
                                imageVector = Icons.Outlined.LockOpen,
                                contentDescription = "Secret unlocked",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun FloatingNavigationPill(
        tabs: List<eu.kanade.presentation.util.Tab>,
        showLabels: Boolean,
        onLongPressBar: () -> Unit,
        compact: Boolean = false,
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = Color(0xEB12151E),
            tonalElevation = 6.dp,
            shadowElevation = 10.dp,
            border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.24f)),
            modifier = if (compact) Modifier.width(284.dp) else Modifier.fillMaxWidth(),
        ) {
            FiveSlotNavRow(
                tabs = tabs,
                showLabels = showLabels,
                isDarkGlass = true,
                onLongPress = onLongPressBar,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = if (showLabels) 6.dp else 8.dp),
            )
        }
    }

    @OptIn(ExperimentalFoundationApi::class)
    @Composable
    private fun FiveSlotNavRow(
        tabs: List<eu.kanade.presentation.util.Tab>,
        showLabels: Boolean,
        isDarkGlass: Boolean,
        onLongPress: () -> Unit,
        modifier: Modifier = Modifier,
    ) {
        val context = LocalContext.current
        val tabNavigator = LocalTabNavigator.current
        val haptic = LocalHapticFeedback.current
        val cinematicHubEnabled by CinematicUiStore.cinematicHubEnabled.collectAsState()

        val primaryLibTab = tabs.firstOrNull { it is NovelsTab } ?: tabs.firstOrNull { it is LibraryTab } ?: tabs.first()
        val updatesOrSecondTab = tabs.firstOrNull { it is UpdatesTab } ?: tabs.firstOrNull { it is HistoryTab }
        val browseTab = tabs.firstOrNull { it is BrowseTab } ?: BrowseTab
        val moreTab = tabs.firstOrNull { it is MoreTab } ?: MoreTab

        val isOnLibTab = tabNavigator.current::class == primaryLibTab::class
        val homeCinematicSelected = isOnLibTab && cinematicHubEnabled
        val libraryGridSelected = isOnLibTab && !cinematicHubEnabled

        Row(
            modifier = modifier,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Slot 1: Library (Grid View)
            CustomNavBarItem(
                tab = primaryLibTab,
                showLabel = showLabels,
                onLongPress = onLongPress,
                isDarkGlass = isDarkGlass,
                selectedOverride = libraryGridSelected,
                onClickOverride = {
                    CinematicUiStore.setCinematicHubEnabled(context, false)
                    tabNavigator.current = primaryLibTab
                },
                modifier = Modifier.weight(1f),
            )

            // Slot 2: Updates (long-press opens History)
            if (updatesOrSecondTab != null) {
                CustomNavBarItem(
                    tab = updatesOrSecondTab,
                    showLabel = showLabels,
                    onLongPress = { tabNavigator.current = HistoryTab },
                    isDarkGlass = isDarkGlass,
                    modifier = Modifier.weight(1f),
                )
            }

            // Slot 3 (CENTER): Home (Cinematic Media Hub)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(18.dp))
                    .combinedClickable(
                        onClick = {
                            CinematicUiStore.setCinematicHubEnabled(context, true)
                            tabNavigator.current = primaryLibTab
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
                Surface(
                    shape = CircleShape,
                    color = if (homeCinematicSelected) Color(0xFF38BDF8) else Color(0xFF38BDF8).copy(alpha = 0.18f),
                    border = BorderStroke(
                        1.dp,
                        if (homeCinematicSelected) Color.White.copy(alpha = 0.65f) else Color(0xFF38BDF8).copy(alpha = 0.50f),
                    ),
                    modifier = Modifier.size(40.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Home,
                            contentDescription = "Home (Cinematic Mode)",
                            tint = if (homeCinematicSelected) Color(0xFF06131D) else Color(0xFF38BDF8),
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                if (showLabels) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Home",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (homeCinematicSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (homeCinematicSelected) Color(0xFF38BDF8) else if (isDarkGlass) Color.White.copy(alpha = 0.72f) else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }

            // Slot 4: Browse
            CustomNavBarItem(
                tab = browseTab,
                showLabel = showLabels,
                onLongPress = onLongPress,
                isDarkGlass = isDarkGlass,
                modifier = Modifier.weight(1f),
            )

            // Slot 5: More
            CustomNavBarItem(
                tab = moreTab,
                showLabel = showLabels,
                onLongPress = onLongPress,
                isDarkGlass = isDarkGlass,
                modifier = Modifier.weight(1f),
            )
        }
    }

    @OptIn(ExperimentalFoundationApi::class)
    @Composable
    private fun CustomNavBarItem(
        tab: eu.kanade.presentation.util.Tab,
        showLabel: Boolean,
        onLongPress: () -> Unit,
        modifier: Modifier = Modifier,
        isDarkGlass: Boolean = false,
        selectedOverride: Boolean? = null,
        onClickOverride: (() -> Unit)? = null,
    ) {
        val tabNavigator = LocalTabNavigator.current
        val navigator = LocalNavigator.currentOrThrow
        val scope = rememberCoroutineScope()
        val haptic = LocalHapticFeedback.current
        val selected = selectedOverride ?: (tabNavigator.current::class == tab::class)
        val badge = tabBadge(tab)

        val indicatorColor = when {
            !selected -> Color.Transparent
            isDarkGlass -> MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
            else -> MaterialTheme.colorScheme.secondaryContainer
        }
        val iconTint = when {
            isDarkGlass && selected -> Color.White
            isDarkGlass -> Color.White.copy(alpha = 0.68f)
            selected -> MaterialTheme.colorScheme.onSecondaryContainer
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        }
        val labelColor = when {
            isDarkGlass && selected -> Color.White
            isDarkGlass -> Color.White.copy(alpha = 0.68f)
            selected -> MaterialTheme.colorScheme.onSurface
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        }

        Column(
            modifier = modifier
                .clip(RoundedCornerShape(16.dp))
                .combinedClickable(
                    onClick = {
                        if (onClickOverride != null) {
                            onClickOverride()
                        } else if (!selected) {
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
