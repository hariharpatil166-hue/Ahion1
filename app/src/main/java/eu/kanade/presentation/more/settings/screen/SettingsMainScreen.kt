@file:Suppress("ktlint:standard:max-line-length")

package eu.kanade.presentation.more.settings.screen

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.GetApp
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.ColorUtils
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.Navigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.more.settings.screen.about.AboutScreen
import eu.kanade.presentation.util.LocalBackPress
import eu.kanade.presentation.util.Screen
import mihon.app.di.appGraph
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.automirroredrounded.ChromeReaderMode
import mihon.icons.materialsymbols.rounded.Code
import mihon.icons.materialsymbols.rounded.CollectionsBookmark
import mihon.icons.materialsymbols.rounded.Download
import mihon.icons.materialsymbols.rounded.Explore
import mihon.icons.materialsymbols.rounded.Info
import mihon.icons.materialsymbols.rounded.Palette
import mihon.icons.materialsymbols.rounded.Search
import mihon.icons.materialsymbols.rounded.Security
import mihon.icons.materialsymbols.rounded.Storage
import mihon.icons.materialsymbols.rounded.Sync
import tachiyomi.i18n.MR
import tachiyomi.i18n.novel.TDMR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import cafe.adriel.voyager.core.screen.Screen as VoyagerScreen

object SettingsMainScreen : Screen() {

    @Composable
    override fun Content() {
        Content(twoPane = false)
    }

    @Composable
    private fun getPalerSurface(): Color {
        val surface = MaterialTheme.colorScheme.surface
        val dark = isSystemInDarkTheme()
        return remember(surface, dark) {
            val arr = FloatArray(3)
            ColorUtils.colorToHSL(surface.toArgb(), arr)
            arr[2] = if (dark) {
                arr[2] - 0.05f
            } else {
                arr[2] + 0.02f
            }.coerceIn(0f, 1f)
            Color.hsl(arr[0], arr[1], arr[2])
        }
    }

    @Composable
    fun Content(twoPane: Boolean) {
        val navigator = LocalNavigator.currentOrThrow
        val backPress = LocalBackPress.currentOrThrow
        val context = LocalContext.current
        val basePreferences = remember { context.appGraph.basePreferences }
        val hideMangaUi by basePreferences.hideMangaUi.collectAsState()

        val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
        val containerColor = when {
            twoPane -> getPalerSurface()
            isDark -> Color(0xFF0B0C10)
            else -> Color(0xFFF3F5F9)
        }
        val cardColor = if (isDark) Color(0xFF141823) else MaterialTheme.colorScheme.surface
        val cardBorder = if (isDark) Color.White.copy(alpha = 0.08f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        val dividerColor = if (isDark) Color.White.copy(alpha = 0.06f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)

        val topBarState = rememberTopAppBarState()
        val visibleSections = remember(hideMangaUi) {
            sections.mapNotNull { sec ->
                val filtered = sec.items.filterNot { hideMangaUi && it.isMangaOnly }
                if (filtered.isEmpty()) null else sec.copy(items = filtered)
            }
        }
        val activeScreenClass = if (twoPane) navigator.items.firstOrNull()?.let { it::class } else null

        Scaffold(
            topBarScrollBehavior = TopAppBarDefaults.pinnedScrollBehavior(topBarState),
            topBar = { scrollBehavior ->
                AppBar(
                    title = stringResource(MR.strings.label_settings),
                    navigateUp = backPress::invoke,
                    scrollBehavior = scrollBehavior,
                )
            },
            containerColor = containerColor,
            content = { contentPadding ->
                val listState = rememberLazyListState()
                if (twoPane && activeScreenClass != null) {
                    val targetSecIdx = visibleSections.indexOfFirst { sec ->
                        sec.items.any { it.screen::class == activeScreenClass }
                    }
                    LaunchedEffect(Unit) {
                        if (targetSecIdx >= 0) {
                            listState.animateScrollToItem(targetSecIdx + 1)
                        }
                    }
                }

                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(
                        top = contentPadding.calculateTopPadding() + 8.dp,
                        bottom = contentPadding.calculateBottomPadding() + 28.dp,
                        start = 16.dp,
                        end = 16.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    item(key = "settings_search_bar") {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = cardColor,
                            border = BorderStroke(1.dp, cardBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { navigator.navigate(SettingsSearchScreen(), twoPane) },
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    imageVector = MaterialSymbols.Rounded.Search,
                                    contentDescription = stringResource(MR.strings.action_search),
                                    tint = Color(0xFF38BDF8),
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = "Search settings...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    visibleSections.forEach { section ->
                        item(key = "sec_${section.title}") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(horizontal = 4.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(3.dp)
                                            .height(13.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(section.accent),
                                    )
                                    Text(
                                        text = section.title,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.0.sp,
                                        color = section.accent,
                                    )
                                }

                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = cardColor,
                                    border = BorderStroke(1.dp, cardBorder),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        section.items.forEachIndexed { idx, item ->
                                            val isSelected = twoPane && activeScreenClass == item.screen::class
                                            SettingsDashboardRow(
                                                title = stringResource(item.titleRes),
                                                subtitle = item.formatSubtitle(),
                                                icon = item.icon,
                                                accent = item.accent,
                                                selected = isSelected,
                                                onClick = { navigator.navigate(item.screen, twoPane) },
                                            )
                                            if (idx < section.items.lastIndex) {
                                                HorizontalDivider(
                                                    color = dividerColor,
                                                    thickness = 0.5.dp,
                                                    modifier = Modifier.padding(start = 68.dp, end = 16.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
        )
    }

    @Composable
    private fun SettingsDashboardRow(
        title: String,
        subtitle: String?,
        icon: ImageVector,
        accent: Color,
        selected: Boolean,
        onClick: () -> Unit,
    ) {
        val bg = if (selected) accent.copy(alpha = 0.14f) else Color.Transparent
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(bg)
                .clickable(onClick = onClick)
                .padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(21.dp),
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.size(20.dp),
            )
        }
    }

    private fun Navigator.navigate(screen: VoyagerScreen, twoPane: Boolean) {
        if (twoPane) replaceAll(screen) else push(screen)
    }

    private data class Section(
        val title: String,
        val accent: Color,
        val items: List<Item>,
    )

    private data class Item(
        val titleRes: StringResource,
        val subtitleRes: StringResource? = null,
        val formatSubtitle: @Composable () -> String? = { subtitleRes?.let { stringResource(it) } },
        val icon: ImageVector,
        val accent: Color,
        val screen: VoyagerScreen,
        val isMangaOnly: Boolean = false,
    )

    private val sections = listOf(
        Section(
            title = "LOOK & EXPERIENCE",
            accent = Color(0xFFA855F7),
            items = listOf(
                Item(
                    titleRes = MR.strings.pref_category_appearance,
                    subtitleRes = MR.strings.pref_appearance_summary,
                    icon = MaterialSymbols.Rounded.Palette,
                    accent = Color(0xFFA855F7),
                    screen = SettingsAppearanceScreen,
                ),
                Item(
                    titleRes = MR.strings.pref_category_library,
                    subtitleRes = MR.strings.pref_library_summary,
                    icon = MaterialSymbols.Rounded.CollectionsBookmark,
                    accent = Color(0xFF38BDF8),
                    screen = SettingsLibraryScreen,
                ),
            ),
        ),
        Section(
            title = "READING & DOWNLOADS",
            accent = Color(0xFFF97316),
            items = listOf(
                Item(
                    titleRes = TDMR.strings.pref_category_manga_reader,
                    subtitleRes = TDMR.strings.pref_manga_reader_summary,
                    icon = MaterialSymbols.AutoMirroredRounded.ChromeReaderMode,
                    accent = Color(0xFFF97316),
                    screen = SettingsReaderScreen,
                    isMangaOnly = true,
                ),
                Item(
                    titleRes = TDMR.strings.pref_category_novel_reader,
                    subtitleRes = TDMR.strings.pref_novel_reader_summary,
                    icon = MaterialSymbols.AutoMirroredRounded.ChromeReaderMode,
                    accent = Color(0xFF14B8A6),
                    screen = SettingsNovelReaderScreen,
                ),
                Item(
                    titleRes = MR.strings.pref_category_downloads,
                    subtitleRes = MR.strings.pref_downloads_summary,
                    icon = MaterialSymbols.Rounded.Download,
                    accent = Color(0xFF10B981),
                    screen = SettingsDownloadScreen,
                ),
                Item(
                    titleRes = TDMR.strings.pref_category_novel_downloads,
                    subtitleRes = TDMR.strings.pref_novel_request_throttling_summary,
                    icon = Icons.Outlined.GetApp,
                    accent = Color(0xFF06B6D4),
                    screen = SettingsNovelDownloadScreen,
                ),
                Item(
                    titleRes = TDMR.strings.pref_category_translation,
                    subtitleRes = TDMR.strings.pref_translation_enabled_summary,
                    icon = Icons.Outlined.Translate,
                    accent = Color(0xFF6366F1),
                    screen = SettingsTranslationScreen,
                ),
            ),
        ),
        Section(
            title = "DISCOVERY & SYNC",
            accent = Color(0xFFEC4899),
            items = listOf(
                Item(
                    titleRes = MR.strings.pref_category_tracking,
                    subtitleRes = MR.strings.pref_tracking_summary,
                    icon = MaterialSymbols.Rounded.Sync,
                    accent = Color(0xFFEC4899),
                    screen = SettingsTrackingScreen,
                ),
                Item(
                    titleRes = MR.strings.browse,
                    subtitleRes = MR.strings.pref_browse_summary,
                    icon = MaterialSymbols.Rounded.Explore,
                    accent = Color(0xFF3B82F6),
                    screen = SettingsBrowseScreen,
                ),
            ),
        ),
        Section(
            title = "SYSTEM & INFO",
            accent = Color(0xFFF59E0B),
            items = listOf(
                Item(
                    titleRes = MR.strings.label_data_storage,
                    subtitleRes = MR.strings.pref_backup_summary,
                    icon = MaterialSymbols.Rounded.Storage,
                    accent = Color(0xFFF59E0B),
                    screen = SettingsDataScreen,
                ),
                Item(
                    titleRes = MR.strings.pref_category_security,
                    subtitleRes = MR.strings.pref_security_summary,
                    icon = MaterialSymbols.Rounded.Security,
                    accent = Color(0xFFEF4444),
                    screen = SettingsSecurityScreen,
                ),
                Item(
                    titleRes = MR.strings.pref_category_advanced,
                    subtitleRes = MR.strings.pref_advanced_summary,
                    icon = MaterialSymbols.Rounded.Code,
                    accent = Color(0xFF94A3B8),
                    screen = SettingsAdvancedScreen,
                ),
                Item(
                    titleRes = MR.strings.pref_category_about,
                    formatSubtitle = {
                        "${stringResource(MR.strings.app_name)} ${AboutScreen.getVersionName(withBuildDate = false)}"
                    },
                    icon = MaterialSymbols.Rounded.Info,
                    accent = Color(0xFF38BDF8),
                    screen = AboutScreen,
                ),
            ),
        ),
    )
}
