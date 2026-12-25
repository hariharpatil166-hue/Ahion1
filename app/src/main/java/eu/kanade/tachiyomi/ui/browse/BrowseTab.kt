@file:Suppress("ktlint:standard:max-line-length")

package eu.kanade.tachiyomi.ui.browse

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.graphics.res.animatedVectorResource
import androidx.compose.animation.graphics.vector.AnimatedImageVector
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cafe.adriel.voyager.navigator.Navigator
import cafe.adriel.voyager.navigator.tab.LocalTabNavigator
import cafe.adriel.voyager.navigator.tab.TabOptions
import dev.icerock.moko.resources.StringResource
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.components.TabContent
import eu.kanade.presentation.components.TabbedScreen
import eu.kanade.presentation.util.Tab
import eu.kanade.presentation.util.rememberAnimatedVectorPainter
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.ui.browse.extension.ExtensionsViewModel
import eu.kanade.tachiyomi.ui.browse.extension.NovelExtensionsViewModel
import eu.kanade.tachiyomi.ui.browse.extension.extensionsTab
import eu.kanade.tachiyomi.ui.browse.extension.novelExtensionsTab
import eu.kanade.tachiyomi.ui.browse.migration.sources.migrateSourceTab
import eu.kanade.tachiyomi.ui.browse.migration.sources.novelMigrateSourceTab
import eu.kanade.tachiyomi.ui.browse.source.globalsearch.GlobalSearchScreen
import eu.kanade.tachiyomi.ui.browse.source.globalsearch.NovelGlobalSearchScreen
import eu.kanade.tachiyomi.ui.browse.source.novelSourcesTab
import eu.kanade.tachiyomi.ui.browse.source.sourcesTab
import eu.kanade.tachiyomi.ui.main.MainActivity
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.receiveAsFlow
import mihon.app.di.appGraph
import tachiyomi.i18n.MR
import tachiyomi.i18n.novel.TDMR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

private enum class BrowseContentMode {
    NOVELS,
    MANGA,
}

private object BrowseContentModeStore {
    private const val PREFS_NAME = "tsundoku_browse_ui"
    private const val KEY_MODE = "browse_content_mode"

    @Volatile
    private var initialized = false

    val mode = MutableStateFlow(BrowseContentMode.NOVELS)

    fun ensureLoaded(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            val raw = context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_MODE, null)
            mode.value = BrowseContentMode.entries.firstOrNull { it.name == raw } ?: BrowseContentMode.NOVELS
            initialized = true
        }
    }

    fun setMode(context: Context, newMode: BrowseContentMode) {
        mode.value = newMode
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_MODE, newMode.name)
            .apply()
    }
}

data object BrowseTab : Tab {

    override val options: TabOptions
        @Composable
        get() {
            val isSelected = LocalTabNavigator.current.current.key == key
            val enter = AnimatedImageVector.animatedVectorResource(R.drawable.animated_browse_enter)
            val exit = AnimatedImageVector.animatedVectorResource(R.drawable.animated_browse_exit)
            return TabOptions(
                index = 4u,
                title = stringResource(MR.strings.browse),
                icon = rememberAnimatedVectorPainter(enter, exit, isSelected),
            )
        }

    override suspend fun onReselect(navigator: Navigator) {
        val context = Injekt.get<Context>()
        val hideMangaUi = context.appGraph.basePreferences.hideMangaUi.get()
        BrowseContentModeStore.ensureLoaded(context)
        val openNovels = hideMangaUi || BrowseContentModeStore.mode.value == BrowseContentMode.NOVELS
        navigator.push(if (openNovels) NovelGlobalSearchScreen() else GlobalSearchScreen())
    }

    private val switchToExtensionTabChannel = Channel<Unit>(1, BufferOverflow.DROP_OLDEST)

    fun showExtension() {
        switchToExtensionTabChannel.trySend(Unit)
    }

    @Composable
    override fun Content() {
        val context = LocalContext.current
        val basePreferences = remember { context.appGraph.basePreferences }
        val hideMangaUi by basePreferences.hideMangaUi.collectAsState()
        val hideMangaBrowseTabs = hideMangaUi

        remember(context) { BrowseContentModeStore.ensureLoaded(context) }
        val contentMode by BrowseContentModeStore.mode.collectAsState()

        // Hoisted for extensions tab's search bar
        val extensionsViewModel = metroViewModel<ExtensionsViewModel>()
        val extensionsSearchQuery by extensionsViewModel.searchQuery.collectAsStateWithLifecycle()

        val novelExtensionsViewModel = metroViewModel<NovelExtensionsViewModel>()
        val novelExtensionsState by novelExtensionsViewModel.state.collectAsStateWithLifecycle()

        val novelSources = novelSourcesTab()
        val novelExtensions = novelExtensionsTab(novelExtensionsViewModel)
        val novelMigrate = novelMigrateSourceTab()

        val tabs = if (hideMangaBrowseTabs) {
            listOf(
                novelSources.copy(titleRes = MR.strings.label_sources),
                novelExtensions.copy(titleRes = MR.strings.label_extensions),
                novelMigrate.copy(titleRes = MR.strings.label_migration),
            )
        } else {
            val mangaSources = sourcesTab()
            val mangaExtensions = extensionsTab(extensionsViewModel)
            val mangaMigrate = migrateSourceTab()
            val onSelectMode: (BrowseContentMode) -> Unit = { newMode ->
                BrowseContentModeStore.setMode(context, newMode)
            }

            listOf(
                mergeBrowseTabs(
                    titleRes = MR.strings.label_sources,
                    contentMode = contentMode,
                    novelTab = novelSources,
                    mangaTab = mangaSources,
                    searchEnabled = false,
                    onSelectMode = onSelectMode,
                ),
                mergeBrowseTabs(
                    titleRes = MR.strings.label_extensions,
                    contentMode = contentMode,
                    novelTab = novelExtensions,
                    mangaTab = mangaExtensions,
                    searchEnabled = true,
                    onSelectMode = onSelectMode,
                ),
                mergeBrowseTabs(
                    titleRes = MR.strings.label_migration,
                    contentMode = contentMode,
                    novelTab = novelMigrate,
                    mangaTab = mangaMigrate,
                    searchEnabled = false,
                    onSelectMode = onSelectMode,
                ),
            )
        }

        val extensionsTabIndex = 1
        val isNovelExtensionsActive = hideMangaBrowseTabs || contentMode == BrowseContentMode.NOVELS

        val state = rememberPagerState { tabs.size }

        BackHandler(
            enabled = state.currentPage == extensionsTabIndex &&
                isNovelExtensionsActive &&
                novelExtensionsState.searchQuery != null,
        ) {
            novelExtensionsViewModel.search(null)
        }

        TabbedScreen(
            titleRes = MR.strings.browse,
            tabs = tabs,
            state = state,
            searchQuery = when (state.currentPage) {
                extensionsTabIndex -> if (isNovelExtensionsActive) {
                    novelExtensionsState.searchQuery
                } else {
                    extensionsSearchQuery
                }
                else -> null
            },
            onChangeSearchQuery = { query ->
                when (state.currentPage) {
                    extensionsTabIndex -> if (isNovelExtensionsActive) {
                        novelExtensionsViewModel.search(query)
                    } else {
                        extensionsViewModel.search(query)
                    }
                }
            },
        )
        LaunchedEffect(Unit) {
            switchToExtensionTabChannel.receiveAsFlow()
                .collectLatest {
                    state.scrollToPage(extensionsTabIndex)
                }
        }

        LaunchedEffect(Unit) {
            (context as? MainActivity)?.ready = true
        }
    }
}

private fun mergeBrowseTabs(
    titleRes: StringResource,
    contentMode: BrowseContentMode,
    novelTab: TabContent,
    mangaTab: TabContent,
    searchEnabled: Boolean,
    onSelectMode: (BrowseContentMode) -> Unit,
): TabContent {
    val activeTab = if (contentMode == BrowseContentMode.NOVELS) novelTab else mangaTab
    val totalBadges = (novelTab.badgeNumber ?: 0) + (mangaTab.badgeNumber ?: 0)

    return TabContent(
        titleRes = titleRes,
        badgeNumber = totalBadges.takeIf { it > 0 },
        searchEnabled = searchEnabled,
        actions = activeTab.actions,
        content = { contentPadding, snackbarHostState ->
            val layoutDirection = LocalLayoutDirection.current
            val startPadding = contentPadding.calculateStartPadding(layoutDirection)
            val endPadding = contentPadding.calculateEndPadding(layoutDirection)
            val topPadding = contentPadding.calculateTopPadding()
            val bottomPadding = contentPadding.calculateBottomPadding()

            Column(modifier = Modifier.fillMaxSize()) {
                BrowseModeToggleBar(
                    selected = contentMode,
                    novelBadge = novelTab.badgeNumber,
                    mangaBadge = mangaTab.badgeNumber,
                    onSelect = onSelectMode,
                    modifier = Modifier.padding(
                        start = startPadding + 12.dp,
                        end = endPadding + 12.dp,
                        top = topPadding + 6.dp,
                        bottom = 4.dp,
                    ),
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) {
                    activeTab.content(
                        PaddingValues(
                            start = startPadding,
                            top = 0.dp,
                            end = endPadding,
                            bottom = bottomPadding,
                        ),
                        snackbarHostState,
                    )
                }
            }
        },
    )
}

@Composable
private fun BrowseModeToggleBar(
    selected: BrowseContentMode,
    novelBadge: Int?,
    mangaBadge: Int?,
    onSelect: (BrowseContentMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceColorAtElevation(2.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BrowseModeSegment(
                label = stringResource(TDMR.strings.label_novels),
                badgeCount = novelBadge,
                selected = selected == BrowseContentMode.NOVELS,
                onClick = { onSelect(BrowseContentMode.NOVELS) },
                modifier = Modifier.weight(1f),
            )
            BrowseModeSegment(
                label = stringResource(TDMR.strings.label_manga),
                badgeCount = mangaBadge,
                selected = selected == BrowseContentMode.MANGA,
                onClick = { onSelect(BrowseContentMode.MANGA) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun BrowseModeSegment(
    label: String,
    badgeCount: Int?,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(9.dp)
    val bgColor = if (selected) {
        MaterialTheme.colorScheme.secondaryContainer
    } else {
        Color.Transparent
    }
    val textColor = if (selected) {
        MaterialTheme.colorScheme.onSecondaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(bgColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        val displayText = if (badgeCount != null && badgeCount > 0) {
            "$label ($badgeCount)"
        } else {
            label
        }
        Text(
            text = displayText,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
