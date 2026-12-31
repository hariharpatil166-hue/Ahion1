@file:Suppress("ktlint:standard:max-line-length")

package eu.kanade.tachiyomi.ui.library

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastAny
import androidx.compose.ui.util.fastFilter
import androidx.compose.ui.util.fastMap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
import eu.kanade.core.preference.PreferenceMutableState
import eu.kanade.core.preference.asState
import eu.kanade.core.util.fastFilterNot
import eu.kanade.domain.base.BasePreferences
import eu.kanade.domain.chapter.interactor.SetReadStatus
import eu.kanade.domain.chapter.model.toSChapter
import eu.kanade.domain.manga.interactor.UpdateManga
import eu.kanade.domain.manga.model.toSManga
import eu.kanade.presentation.library.components.LibraryToolbarTitle
import eu.kanade.presentation.manga.DownloadAction
import eu.kanade.tachiyomi.data.cache.ChapterCountCache
import eu.kanade.tachiyomi.data.cache.CoverCache
import eu.kanade.tachiyomi.data.download.DownloadCache
import eu.kanade.tachiyomi.data.download.DownloadManager
import eu.kanade.tachiyomi.data.download.DownloadProvider
import eu.kanade.tachiyomi.data.epub.EpubExportJob
import eu.kanade.tachiyomi.data.library.LibraryClearJob
import eu.kanade.tachiyomi.data.library.LibraryUpdateWorker
import eu.kanade.tachiyomi.data.track.TrackerManager
import eu.kanade.tachiyomi.data.translation.TranslationJob
import eu.kanade.tachiyomi.data.translation.TranslationService
import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.source.getNameForMangaInfo
import eu.kanade.tachiyomi.source.isNovelSource
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.source.online.HttpSource
import eu.kanade.tachiyomi.ui.category.failureMessage
import eu.kanade.tachiyomi.util.chapter.getNextUnread
import eu.kanade.tachiyomi.util.removeCovers
import eu.kanade.tachiyomi.util.source.getMangaUrlOrNull
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.dropWhile
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.onSubscription
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import logcat.LogPriority
import mihon.core.common.utils.mutate
import mihon.core.metro.AppCoroutineScope
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.preference.CheckboxState
import tachiyomi.core.common.preference.TriState
import tachiyomi.core.common.preference.toCommonCheckboxState
import tachiyomi.core.common.util.lang.compareToWithCollator
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.category.interactor.GetCategories
import tachiyomi.domain.category.interactor.SetMangaCategories
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.chapter.interactor.GetBookmarkedChaptersByMangaId
import tachiyomi.domain.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.chapter.interactor.SearchChapterNames
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.history.interactor.GetNextChapters
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.library.model.LibraryPageSpec
import tachiyomi.domain.library.model.LibrarySort
import tachiyomi.domain.library.model.sort
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.manga.interactor.GetLibraryManga
import tachiyomi.domain.manga.interactor.GetLibraryMangaPaged
import tachiyomi.domain.manga.interactor.GetManga
import tachiyomi.domain.manga.interactor.SearchMangaMetadata
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.MangaUpdate
import tachiyomi.domain.manga.model.applyFilter
import tachiyomi.domain.manga.repository.MangaRepository
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.domain.track.interactor.GetTracksPerManga
import tachiyomi.domain.track.model.Track
import tachiyomi.domain.translation.repository.TranslatedChapterRepository
import tachiyomi.i18n.MR
import tachiyomi.source.local.isLocal
import tachiyomi.source.local.isLocalNovel
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlin.random.Random
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds

@AssistedInject
class LibraryViewModel(
    @Assisted private val type: LibraryType,
    private val appContext: Context,
    @AppCoroutineScope private val appScope: CoroutineScope,
    private val getLibraryManga: GetLibraryManga,
    private val getLibraryMangaPaged: GetLibraryMangaPaged,
    private val getCategories: GetCategories,
    private val getTracksPerManga: GetTracksPerManga,
    private val getNextChapters: GetNextChapters,
    private val getChaptersByMangaId: GetChaptersByMangaId,
    private val getBookmarkedChaptersByMangaId: GetBookmarkedChaptersByMangaId,
    private val setReadStatus: SetReadStatus,
    private val updateManga: UpdateManga,
    private val setMangaCategories: SetMangaCategories,
    private val searchChapterNames: SearchChapterNames,
    private val searchMangaMetadata: SearchMangaMetadata,
    private val getManga: GetManga,
    private val preferences: BasePreferences,
    private val libraryPreferences: LibraryPreferences,
    private val coverCache: CoverCache,
    private val sourceManager: SourceManager,
    private val downloadManager: DownloadManager,
    private val downloadCache: DownloadCache,
    private val trackerManager: TrackerManager,
    private val translatedChapterRepository: TranslatedChapterRepository,
    private val mangaRepository: MangaRepository,
    private val translationService: TranslationService,
    private val downloadProvider: DownloadProvider,
    private val networkHelper: eu.kanade.tachiyomi.network.NetworkHelper,
) : ViewModel() {

    val state: StateFlow<LibraryViewModel.State>
        field = MutableStateFlow<LibraryViewModel.State>(State())

    val snackbarHostState: SnackbarHostState = SnackbarHostState()

    private val itemCache = HashMap<Long, LibraryItem>()
    private val itemCacheMangaRef = HashMap<Long, LibraryManga>()
    private var itemCachePrefs: DisplayPreferences? = null

    // Snapshot of loaded sources for non-suspending lookups (paged items are built during composition).
    private val loadedSources: StateFlow<Map<Long, Source>> = sourceManager.sources
        .map { sources -> sources.associateBy { it.id } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    enum class LibraryType {
        All,
        Manga,
        Novel,
    }

    @AssistedFactory
    @ManualViewModelAssistedFactoryKey
    @ContributesIntoMap(AppScope::class)
    interface Factory : ManualViewModelAssistedFactory {
        fun create(type: LibraryType): LibraryViewModel
    }

    companion object {
        // Larger id lists are searched in memory instead of bound.
        // Below SQLite's 999 bound-variable limit before Android 11, leaving room for the other filters.
        private const val MAX_SQL_SEARCH_IDS = 500

        private val COUNT_INVALIDATION_WINDOW = 10.seconds

        private const val UNCATEGORIZED_QUICK_SCAN = 2_000L
        private const val PAGED_RETRY_BASE_MS = 1_000L
        private const val PAGED_RETRY_MAX_MS = 30_000L
    }

    /** Experimental: whether per-category DB pagination is active for this library. */
    val paginationEnabled: Boolean = getLibraryManga.isPaginationEnabled()

    // Tracks are only used by tracker filters and the tracker score sort, and loading every track is slow on
    // large libraries
    private val typedHubLibraryManga: Flow<List<LibraryManga>> = getLibraryManga.subscribe()
        .map { all ->
            when (type) {
                LibraryType.All -> all
                LibraryType.Manga -> all.filter { !it.manga.isNovel }
                LibraryType.Novel -> all.filter { it.manga.isNovel }
            }
        }
        .shareIn(viewModelScope, SharingStarted.Eagerly, replay = 1)

    private val tracks = combine(getCategories.subscribe(), getTrackingFiltersFlow()) { categories, trackingFilters ->
        trackingFilters.values.any { it != TriState.DISABLED } ||
            categories.any { it.sort.type == LibrarySort.Type.TrackerMean }
    }
        .distinctUntilChanged()
        .flatMapLatest { needsTracks -> if (needsTracks) getTracksPerManga.subscribe() else flowOf(emptyMap()) }

    // Read by plans when they load, so a tracker sync reloads the page in place instead of
    // rebuilding its pager (which resets the scroll position).
    private val pagedTracks = MutableStateFlow<Map<Long, List<Track>>?>(null)

    private val paging: LibraryPagingController? = if (paginationEnabled) {
        LibraryPagingController(
            viewModelScope,
            getLibraryMangaPaged,
            // The download cache replays its latest change to every collector.
            downloadCache.changes.drop(1),
            pagedTracks.filterNotNull().distinctUntilChanged().drop(1).map { },
            LibraryUpdateWorker.isRunningFlow(appContext),
        )
    } else {
        null
    }

    @Volatile
    private var pagedDisplayPreferences = DisplayPreferences(
        downloadBadge = libraryPreferences.downloadBadge.get(),
        unreadBadge = libraryPreferences.unreadBadge.get(),
        localBadge = libraryPreferences.localBadge.get(),
        languageBadge = libraryPreferences.languageBadge.get(),
    )

    init {
        FilteredLibraryStore.ensureLoaded(appContext)
        ChapterCountCache.ensureLoaded(appContext)
        combine(
            combine(
                FilteredLibraryStore.activeLibrary,
                FilteredLibraryStore.libraries,
                FilteredLibraryStore.libraryCategoryIds,
                FilteredLibraryStore.crossLibraryCategoryId,
            ) { active, libs, libCats, crossCat -> arrayOf(active, libs, libCats, crossCat) },
            combine(
                FilteredLibraryStore.sortByRank,
                FilteredLibraryStore.rankedOnly,
                FilteredLibraryStore.entryRanks,
                ::Triple,
            ),
            combine(
                FilteredLibraryStore.entryStatusOverrides,
                FilteredLibraryStore.statusFilter,
                FilteredLibraryStore.unlockedSecretSession,
                FilteredLibraryStore.secretPinHash,
            ) { statusMap, statusFilter, unlocked, pinHash ->
                arrayOf(statusMap, statusFilter, unlocked, pinHash)
            },
            ::Triple,
        )
            .onEach { (libArr, rankInfo, extraArr) ->
                val active = libArr[0] as Int
                @Suppress("UNCHECKED_CAST")
                val libs = libArr[1] as List<CustomLibrary>
                @Suppress("UNCHECKED_CAST")
                val libCats = libArr[2] as Map<Int, Set<Long>>
                val crossCat = libArr[3] as Long?
                val (sortByRank, rankedOnly, entryRanks) = rankInfo
                @Suppress("UNCHECKED_CAST")
                val statusOverrides = extraArr[0] as Map<Long, Int>
                val statusFilter = extraArr[1] as Int?
                val unlockedSecret = extraArr[2] as Boolean
                val pinHash = extraArr[3] as String?
                state.update {
                    it.copy(
                        activeLibrary = active,
                        libraries = libs,
                        library1Name = libs.firstOrNull { l -> l.id == 1 }?.name ?: "Library 1",
                        library2Name = libs.firstOrNull { l -> l.id == 2 }?.name ?: "Library 2",
                        libraryCategoryIds = libCats,
                        crossLibraryCategoryId = crossCat,
                        sortByRank = sortByRank,
                        rankedOnly = rankedOnly,
                        entryRanks = entryRanks,
                        entryStatusOverrides = statusOverrides,
                        statusFilter = statusFilter,
                        unlockedSecretSession = unlockedSecret,
                        hasSecretPin = !pinHash.isNullOrBlank(),
                    )
                }
            }
            .launchIn(viewModelScope)

        categoriesForTypeBase()
            .onEach { allCats ->
                state.update { it.copy(allTypeCategories = allCats) }
            }
            .launchIn(viewModelScope)

        typedHubLibraryManga
            .onEach { typedManga ->
                state.update { it.copy(hubLibraryManga = typedManga) }
                if (typedManga.isNotEmpty()) {
                    viewModelScope.launch(Dispatchers.IO) {
                        ChapterCountCache.syncFromLibrary(appContext, typedManga)
                    }
                }
            }
            .launchIn(viewModelScope)

        state.update { state ->
            state.copy(activeCategoryIndex = libraryPreferences.lastUsedCategory.get())
        }

        if (paging != null) {
            initPaged(paging)
        } else {
            initResident()
        }

        combine(
            libraryPreferences.categoryTabs.changes(),
            libraryPreferences.categoryNumberOfItems.changes(),
            libraryPreferences.showContinueReadingButton.changes(),
        ) { a, b, c -> arrayOf(a, b, c) }
            .onEach { (showCategoryTabs, showMangaCount, showMangaContinueButton) ->
                state.update { state ->
                    state.copy(
                        showCategoryTabs = showCategoryTabs,
                        showMangaCount = showMangaCount,
                        showMangaContinueButton = showMangaContinueButton,
                    )
                }
            }
            .launchIn(viewModelScope)

        combine(
            getLibraryItemPreferencesFlow(),
            getTrackingFiltersFlow(),
        ) { prefs, trackFilters ->
            listOf(
                prefs.filterDownloaded,
                prefs.filterUnread,
                prefs.filterStarted,
                prefs.filterBookmarked,
                prefs.filterCompleted,
                prefs.filterIntervalCustom,
                prefs.filterNoTags,
                prefs.filterNovel,
                prefs.filterChapterCount,
                *trackFilters.values.toTypedArray(),
            )
                .any { it != TriState.DISABLED } ||
                prefs.includedTags.isNotEmpty() ||
                prefs.excludedTags.isNotEmpty() ||
                prefs.rankedOnly ||
                prefs.crossLibraryCategoryId != null ||
                prefs.statusFilter != null
        }
            .distinctUntilChanged()
            .onEach {
                state.update { state ->
                    state.copy(hasActiveFilters = it)
                }
            }
            .launchIn(viewModelScope)
    }

    private fun initResident() {
        viewModelScope.launch(Dispatchers.IO) {
            val itemPreferencesFlow = getLibraryItemPreferencesFlow()
            val displayPreferencesFlow = getLibraryDisplayPreferencesFlow()

            // Subscribe to categories filtered by content type based on library type
            val categoriesFlow = categoriesForType()

            val searchWithChapterMatchesFlow = searchConfigFlow()

            val filteredLibraryDataFlow = combine(
                categoriesFlow,
                getFavoritesFlow(displayPreferencesFlow),
                combine(tracks, getTrackingFiltersFlow(), ::Pair),
                itemPreferencesFlow,
                getLibraryManga.isLoading(),
            ) { categories, favorites, tracksAndFilters, itemPreferences, isLoading ->
                val (tracksMap, trackingFilters) = tracksAndFilters

                val filteredFavorites = favorites
                    .applyFilters(tracksMap, trackingFilters, itemPreferences)

                val showSystemCategory = filteredFavorites.any {
                    it.libraryManga.categories.isEmpty() || it.libraryManga.categories.contains(0L)
                }

                LibraryData(
                    isInitialized = !isLoading,
                    showSystemCategory = showSystemCategory,
                    categories = categories,
                    favorites = filteredFavorites,
                    tracksMap = tracksMap,
                    loggedInTrackerIds = trackingFilters.keys,
                    sortByRank = itemPreferences.sortByRank,
                    entryRanks = itemPreferences.entryRanks,
                    explicitAllowedCategoryIds = itemPreferences.libraryCategoryIds[itemPreferences.activeLibrary],
                    crossLibraryCategoryId = itemPreferences.crossLibraryCategoryId,
                )
            }

            combine(filteredLibraryDataFlow, searchWithChapterMatchesFlow) { filteredData, searchConfig ->
                val spec = searchConfig.spec
                val searchedFavorites = if (spec == null) {
                    filteredData.favorites
                } else {
                    filteredData.favorites.fastFilter { manga ->
                        manga.matches(
                            spec,
                            searchConfig.chapterMatchIds,
                            searchConfig.metadataMatchIds,
                            searchConfig.searchContent,
                        )
                    }
                }

                filteredData.copy(favorites = searchedFavorites)
            }
                .collectLatest { libraryData ->
                    state.update { state ->
                        state.copy(libraryData = libraryData)
                    }
                }
        }

        viewModelScope.launch(Dispatchers.IO) {
            state
                .dropWhile { !it.libraryData.isInitialized }
                .map { it.libraryData }
                .distinctUntilChanged()
                .onEach {
                    state.update { state ->
                        if (state.isLoading) state else state.copy(isQueryRunning = true)
                    }
                }
                .map { data ->
                    val hideEmpty = data.crossLibraryCategoryId == null
                    data.favorites
                        .applyGrouping(
                            categories = data.categories,
                            showSystemCategory = data.showSystemCategory,
                            hideEmptyCategories = hideEmpty,
                            explicitAllowedCategoryIds = data.explicitAllowedCategoryIds,
                        )
                        .applySort(
                            itemCache,
                            data.tracksMap,
                            data.loggedInTrackerIds,
                            sortByRank = data.sortByRank,
                            entryRanks = data.entryRanks,
                        )
                }
                .collectLatest {
                    state.update { state ->
                        state.copy(
                            isLoading = false,
                            isQueryRunning = false,
                            groupedFavorites = it,
                        )
                    }
                }
        }
    }

    private fun searchConfigFlow(): Flow<SearchConfig> {
        // No debounce needed since search is committed on Enter key press
        val searchQueryFlow = state.map { it.searchQuery }.distinctUntilChanged()
        val prefsFlow = combine(
            libraryPreferences.searchChapterNames.changes(),
            libraryPreferences.searchChapterContent.changes(),
            libraryPreferences.useRegexSearch.changes(),
            libraryPreferences.searchAlternativeTitles.changes(),
            libraryPreferences.searchByUrl.changes(),
            ::SearchPrefs,
        )

        // Chapter-name matches when search is active.
        suspend fun chapterMatchIds(query: String?, prefs: SearchPrefs): Set<Long> {
            if (query.isNullOrEmpty() || !prefs.searchChapters) return emptySet()
            // For "chapter:" prefix, extract the actual query
            val actualQuery = if (query.startsWith("chapter:", true)) {
                query.substring("chapter:".length).trim()
            } else {
                query
            }
            if (actualQuery.isEmpty()) return emptySet()
            return withContext(Dispatchers.IO) { searchChapterNames.await(actualQuery).toSet() }
        }

        // Author/artist/description aren't in the library list, so their matches come from the DB.
        // Description stays gated behind the content pref in default search.
        suspend fun metadataMatchIds(query: String?, prefs: SearchPrefs): MetadataMatchIds {
            if (query.isNullOrEmpty()) return MetadataMatchIds()
            val parsed = LibrarySearchSpec.parse(query, prefs.useRegex, searchByUrl = false)
            suspend fun ids(
                author: Boolean = false,
                artist: Boolean = false,
                description: Boolean = false,
                altTitle: Boolean = false,
            ): MetadataMatchIds {
                val matches = withContext(Dispatchers.IO) {
                    searchMangaMetadata.await(
                        term = parsed.term,
                        regex = parsed.termRegex,
                        searchAuthor = author,
                        searchArtist = artist,
                        searchDescription = description,
                        searchAltTitle = altTitle,
                    )
                }
                return MetadataMatchIds(
                    author = matches.author,
                    artist = matches.artist,
                    description = matches.description,
                    altTitle = matches.altTitle,
                )
            }
            return when (parsed.field) {
                LibrarySearchSpec.Field.AUTHOR -> ids(author = true)
                LibrarySearchSpec.Field.ARTIST -> ids(artist = true)
                // Explicit desc:/description: prefix is an unambiguous request, so it runs
                // regardless of the content checkbox. The checkbox only gates description in
                // default (non-prefixed) search, where it adds an expensive full-text scan.
                LibrarySearchSpec.Field.DESCRIPTION -> ids(description = true)
                LibrarySearchSpec.Field.DEFAULT ->
                    ids(
                        author = true,
                        artist = true,
                        description = prefs.searchContent,
                        altTitle = prefs.searchAltTitles,
                    )
                else -> MetadataMatchIds()
            }
        }

        // Each config is built from one query and one preference snapshot, so match ids of an earlier
        // query are never paired with a newer one; a newer query cancels the older lookups.
        return combine(searchQueryFlow, prefsFlow, ::Pair).mapLatest { (query, prefs) ->
            coroutineScope {
                val chapterIds = async { chapterMatchIds(query, prefs) }
                val metadataIds = async { metadataMatchIds(query, prefs) }
                val spec = query?.let { LibrarySearchSpec.parse(it, prefs.useRegex, prefs.searchByUrl) }
                SearchConfig(spec, chapterIds.await(), metadataIds.await(), prefs.searchContent)
            }
        }
            // A failed lookup would end the flow and stop search from following later queries.
            .retryPagedQuery("search config")
    }

    // A failed metadata query would end the flow and leave the paged library loading for good; it is
    // retried with a growing delay instead.
    private fun <T> Flow<T>.retryPagedQuery(what: String): Flow<T> = retryWhen { cause, attempt ->
        if (cause is CancellationException) return@retryWhen false
        logcat(LogPriority.ERROR, cause) { "Paged library: $what failed, retrying" }
        delay((PAGED_RETRY_BASE_MS shl attempt.coerceAtMost(5L).toInt()).coerceAtMost(PAGED_RETRY_MAX_MS))
        true
    }

    // SQLite NOCASE: only ASCII letters fold, everything else compares by UTF-8 bytes, which order like
    // code points (not UTF-16 units, which put surrogates before U+E000..U+FFFF).
    private fun compareNoCase(a: String, b: String): Int {
        var i = 0
        var j = 0
        while (i < a.length && j < b.length) {
            val ca = a.codePointAt(i).let { if (it in 'A'.code..'Z'.code) it + 32 else it }
            val cb = b.codePointAt(j).let { if (it in 'A'.code..'Z'.code) it + 32 else it }
            if (ca != cb) return ca.compareTo(cb)
            i += Character.charCount(ca)
            j += Character.charCount(cb)
        }
        // One side ran out: the shorter one sorts first.
        return (i < a.length).compareTo(j < b.length)
    }

    private data class SearchPrefs(
        val searchChapters: Boolean,
        val searchContent: Boolean,
        val useRegex: Boolean,
        val searchAltTitles: Boolean,
        val searchByUrl: Boolean,
    )

    private fun initPaged(controller: LibraryPagingController) {
        val isNovel = pagedTypeIsNovel()
        // Subscribed before the first count, so a change landing during it still counts again.
        val totalFlow = controller.invalidations
            .onSubscription { emit(Unit) }
            .map { getLibraryMangaPaged.awaitFavoriteCount(isNovel) }
            .retryPagedQuery("favorite count")
            .distinctUntilChanged()
            .shareIn(viewModelScope, SharingStarted.Eagerly, replay = 1)
        // The full probe scans every favorite once they are all categorized, so the first answer checks only a few
        // and the probe follows only total and category changes eagerly.
        val uncategorizedFlow = channelFlow {
            // Subscribed before the probes run, so a change made while they run still triggers another.
            val changes = Channel<Unit>(Channel.CONFLATED)
            launch(start = CoroutineStart.UNDISPATCHED) {
                merge(
                    // The replayed current total is what the scans below answer.
                    totalFlow.drop(1).map { },
                    controller.categoryInvalidations(),
                    controller.slowInvalidations(COUNT_INVALIDATION_WINDOW),
                ).collect { changes.trySend(Unit) }
            }
            // Only a "yes" from the quick scan is final; a "no" waits for the full one, so the category
            // isn't hidden while that runs.
            val quick = getLibraryMangaPaged.awaitHasUncategorized(isNovel, UNCATEGORIZED_QUICK_SCAN)
            send(quick || getLibraryMangaPaged.awaitHasUncategorized(isNovel))
            for (change in changes) send(getLibraryMangaPaged.awaitHasUncategorized(isNovel))
        }
            .retryPagedQuery("uncategorized probe")
            .distinctUntilChanged()
        val metaFlow = combine(totalFlow, uncategorizedFlow, ::PagedMeta)
        // Paged mode never sees the whole list the resident path backfills is_novel from.
        viewModelScope.launch(Dispatchers.IO) {
            val novelSources = getLibraryManga.awaitSourceIds()
                .filter { sourceManager.get(it)?.isNovelSource() == true }
            mangaRepository.markFavoritesAsNovel(novelSources)
        }

        viewModelScope.launch(Dispatchers.IO) {
            controller.invalidations.collect { dropRemovedFromSelection() }
        }

        viewModelScope.launch(Dispatchers.IO) {
            combine(
                categoriesForType(),
                getLibraryItemPreferencesFlow(),
                searchConfigFlow().flatMapLatest { search ->
                    val spec = search.spec ?: return@flatMapLatest flowOf(search to emptySet())
                    // The first favorite from a matching source changes the total.
                    totalFlow.map { search to searchSourceIds(spec) }.retryPagedQuery("source search")
                }.distinctUntilChanged(),
                combine(tracks, getTrackingFiltersFlow(), ::Pair),
                combine(metaFlow, typedHubLibraryManga, ::Pair),
            ) { categories, prefs, searchAndSources, tracksAndFilters, metaAndHub ->
                val (search, searchSourceIds) = searchAndSources
                val (tracks, trackingFilters) = tracksAndFilters
                val (meta, hubManga) = metaAndHub
                pagedTracks.value = tracks
                val inputs = PagedInputs(
                    prefs = prefs,
                    search = search,
                    searchSourceIds = searchSourceIds,
                    tracks = tracks,
                    trackingFilters = trackingFilters,
                )
                val allowedIds = prefs.libraryCategoryIds[prefs.activeLibrary]
                val activeLibCatIds: Set<Long>? = if (
                    prefs.crossLibraryCategoryId == null &&
                    allowedIds == null &&
                    hubManga.isNotEmpty()
                ) {
                    HashSet<Long>().apply {
                        for (m in hubManga) {
                            val inSecret = prefs.secretLibraryIds.any { secId ->
                                m.id in prefs.customLibraryEntries[secId].orEmpty()
                            }
                            val inActiveLib = when {
                                prefs.activeLibrary in prefs.secretLibraryIds ->
                                    prefs.unlockedSecretSession && m.id in prefs.customLibraryEntries[prefs.activeLibrary].orEmpty()
                                prefs.activeLibrary == 1 ->
                                    (!inSecret || prefs.unlockedSecretSession) && m.id !in prefs.excludedFromDefaultLibraryIds
                                else ->
                                    (!inSecret || prefs.unlockedSecretSession) && m.id in prefs.customLibraryEntries[prefs.activeLibrary].orEmpty()
                            }
                            if (inActiveLib) {
                                if (m.categories.isEmpty()) add(0L) else addAll(m.categories)
                            }
                        }
                    }
                } else {
                    null
                }
                val hasUncategorizedInActive = when {
                    prefs.crossLibraryCategoryId != null -> meta.hasUncategorized
                    activeLibCatIds != null -> 0L in activeLibCatIds
                    hubManga.isNotEmpty() -> hubManga.any { m ->
                        val inSecret = prefs.secretLibraryIds.any { secId ->
                            m.id in prefs.customLibraryEntries[secId].orEmpty()
                        }
                        val inActiveLib = when {
                            prefs.activeLibrary in prefs.secretLibraryIds ->
                                prefs.unlockedSecretSession && m.id in prefs.customLibraryEntries[prefs.activeLibrary].orEmpty()
                            prefs.activeLibrary == 1 ->
                                (!inSecret || prefs.unlockedSecretSession) && m.id !in prefs.excludedFromDefaultLibraryIds
                            else ->
                                (!inSecret || prefs.unlockedSecretSession) && m.id in prefs.customLibraryEntries[prefs.activeLibrary].orEmpty()
                        }
                        inActiveLib && (m.categories.isEmpty() || 0L in m.categories)
                    }
                    else -> meta.hasUncategorized
                }
                val visible = categories.filter { cat ->
                    val systemOk = hasUncategorizedInActive || !cat.isSystemCategory
                    val libOk = when {
                        prefs.crossLibraryCategoryId != null -> true
                        allowedIds != null -> cat.isSystemCategory || cat.id in allowedIds
                        activeLibCatIds != null -> cat.id in activeLibCatIds
                        else -> true
                    }
                    systemOk && libOk
                }
                PagedLibrary(
                    data = LibraryData(
                        isInitialized = true,
                        showSystemCategory = hasUncategorizedInActive,
                        categories = categories,
                        tracksMap = tracks,
                        loggedInTrackerIds = trackingFilters.keys,
                        explicitAllowedCategoryIds = allowedIds,
                        crossLibraryCategoryId = prefs.crossLibraryCategoryId,
                    ),
                    grouped = visible.associateWith { emptyList() },
                    plans = visible.associate { it.id to pagedPlan(it, inputs) },
                    total = meta.total,
                )
            }
                .collectLatest { paged ->
                    state.update { state ->
                        state.copy(
                            isLoading = false,
                            isQueryRunning = false,
                            libraryData = paged.data,
                            groupedFavorites = paged.grouped,
                            pagedPlans = paged.plans,
                            pagedTotal = paged.total,
                        )
                    }
                    controller.retainPlans(paged.plans.values)
                }
        }

        // Counts scan big categories, so they only refresh on the slow window.
        viewModelScope.launch(Dispatchers.IO) {
            combine(
                state.map { it.pagedPlans }.distinctUntilChanged(),
                state.map { it.showMangaCount || !it.searchQuery.isNullOrEmpty() }.distinctUntilChanged(),
            ) { plans, wanted -> plans.takeIf { wanted } }
                .collectLatest { plans ->
                    // Counts the loaded in-memory list gave stay while their plan is unchanged; the pager may
                    // keep serving that list without loading it again.
                    state.update { state ->
                        val kept = state.pagedCounts.filterKeys { id ->
                            val plan = state.pagedPlans[id]
                            plan != null && !plan.hasExactCount && fallbackCountKeys[id] == plan.key
                        }
                        state.copy(pagedCounts = kept, pagedWholeCount = null)
                    }
                    val exact = plans?.values
                        ?.filter { it.hasExactCount }
                        ?.sortedBy { it.categoryId == 0L }
                        .orEmpty()
                    val wholeSpec = plans?.values
                        ?.takeIf { it.all { plan -> plan.matchesCountedBySql } }
                        ?.firstOrNull()
                        ?.spec
                    if (plans == null || (exact.isEmpty() && wholeSpec == null)) return@collectLatest
                    merge(flowOf(Unit), controller.slowInvalidations(COUNT_INVALIDATION_WINDOW))
                        .conflate()
                        .collect {
                            try {
                                publishExactCounts(plans, exact, wholeSpec)
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                // The next invalidation tries again.
                                logcat(LogPriority.ERROR, e) { "Paged library: count failed" }
                            }
                        }
                }
        }

        viewModelScope.launch(Dispatchers.IO) {
            getLibraryMangaPaged.buildingIndexes().collect { building ->
                state.update { it.copy(pagedBuildingIndexes = building) }
            }
        }

        viewModelScope.launch(Dispatchers.IO) {
            combine(getLibraryDisplayPreferencesFlow(), downloadCache.changes) { prefs, _ -> prefs }
                .collect { prefs ->
                    pagedDisplayPreferences = prefs
                    state.update { it.copy(pagedBadgeVersion = it.pagedBadgeVersion + 1) }
                }
        }
    }

    private suspend fun publishExactCounts(
        plans: Map<Long, LibraryPagedPlan>,
        exact: List<LibraryPagedPlan>,
        wholeSpec: LibraryPageSpec?,
    ) {
        // A count that lands after its plan changed is dropped, not shown for the new plan.
        for (plan in exact) {
            val count = getLibraryMangaPaged.awaitCount(plan.categoryId, plan.isNovel, plan.spec)
            state.update {
                if (it.pagedPlans[plan.categoryId]?.key != plan.key) return@update it
                it.copy(pagedCounts = it.pagedCounts + (plan.categoryId to count))
            }
        }
        if (wholeSpec != null) {
            val whole = getLibraryMangaPaged.awaitCount(LibraryPageSpec.ALL_CATEGORIES, pagedTypeIsNovel(), wholeSpec)
            state.update {
                if (it.pagedPlans != plans) return@update it
                it.copy(pagedWholeCount = whole)
            }
        }
    }

    private fun pagedTypeIsNovel(): Boolean? = when (type) {
        LibraryType.Manga -> false
        LibraryType.Novel -> true
        LibraryType.All -> null
    }

    // The plan each in-memory count was published for.
    private val fallbackCountKeys = ConcurrentHashMap<Long, Any>()

    private fun pagedPlan(category: Category, inputs: PagedInputs): LibraryPagedPlan {
        val prefs = inputs.prefs
        // The All tab still keeps a manga-only or novel-only category to its own type.
        val isNovel = pagedTypeIsNovel() ?: when (category.contentType) {
            Category.CONTENT_TYPE_MANGA -> false
            Category.CONTENT_TYPE_NOVEL -> true
            else -> null
        }
        val sortType = mapSort(category.sort)
        val search = inputs.search.spec?.let { pagedSearch(it, inputs) }
        val searchInMemory = search == PagedSearch.Unsupported
        val sortByRankActive = prefs.sortByRank && prefs.entryRanks.isNotEmpty()
        val inMemory = sortType == null || searchInMemory || sortByRankActive
        val spec = LibraryPageSpec(
            sortType = sortType ?: LibraryPageSpec.SORT_DATE_ADDED,
            sortAscending = category.sort.isAscending,
            filterUnread = prefs.filterUnread.toSpecInt(),
            filterStarted = prefs.filterStarted.toSpecInt(),
            filterBookmarked = prefs.filterBookmarked.toSpecInt(),
            filterCompleted = if (prefs.entryStatusOverrides.isEmpty()) prefs.filterCompleted.toSpecInt() else 0,
            filterIntervalCustom = if (prefs.skipOutsideReleasePeriod) prefs.filterIntervalCustom.toSpecInt() else 0,
            filterChapterCount = 0,
            filterChapterCountThreshold = prefs.filterChapterCountThreshold,
            excludedSourceIds = prefs.excludedExtensions.mapNotNull { it.toLongOrNull() },
            includedTags = sqlIncludedTags(prefs),
            search = (search as? PagedSearch.Sql)?.search,
        )

        val needsItemFilter = hasInMemoryFilters(prefs, inputs.trackingFilters)
        val dependsOnDownloads = prefs.downloadedFilter != TriState.DISABLED ||
            (inMemory && category.sort.type == LibrarySort.Type.DownloadedChapters)
        val key = PagedPlanKey(
            categoryId = category.id,
            sort = category.sort,
            isNovel = isNovel,
            spec = spec,
            inMemory = inMemory,
            prefs = prefs.takeIf { inMemory || needsItemFilter },
            trackingFilters = inputs.trackingFilters.takeIf { inMemory || needsItemFilter },
            search = inputs.search.takeIf { searchInMemory },
            randomSeed = libraryPreferences.randomSortSeed.get()
                .takeIf { category.sort.type == LibrarySort.Type.Random },
        )

        val filter = if (needsItemFilter && !inMemory) {
            // Built per load from the latest tracks; the filtered path reads the whole category each time.
            var built: Pair<Map<Long, List<Track>>, (LibraryItem) -> Boolean>? = null
            val predicate: (LibraryManga) -> Boolean = { manga ->
                val tracks = pagedTracks.value ?: inputs.tracks
                val passes = built?.takeIf { it.first === tracks }?.second
                    ?: itemFilter(tracks, inputs.trackingFilters, prefs) {
                        downloadManager.getDownloadCount(it.libraryManga.manga)
                    }.also { built = tracks to it }
                passes(LibraryItem(manga))
            }
            predicate
        } else {
            null
        }

        // SQL can't count what only an in-memory pass filters, so the loaded list is the count. Only the
        // newest pager load publishes, so an older one finishing late can't restore its count.
        fun publishingLoad(load: suspend () -> List<LibraryManga>): suspend (Boolean) -> List<LibraryManga> {
            val pagerLoads = AtomicInteger()
            return { publishCount ->
                val loadNumber = if (publishCount) pagerLoads.incrementAndGet() else 0
                load().also { result ->
                    if (publishCount) {
                        state.update { state ->
                            if (state.pagedPlans[category.id]?.key != key || loadNumber != pagerLoads.get()) {
                                return@update state
                            }
                            fallbackCountKeys[category.id] = key
                            state.copy(pagedCounts = state.pagedCounts + (category.id to result.size.toLong()))
                        }
                    }
                }
            }
        }

        val loadInMemory = if (inMemory) {
            val search = inputs.search.takeIf { searchInMemory }
            publishingLoad {
                val tracks = pagedTracks.value ?: inputs.tracks
                loadCategoryInMemory(category, isNovel, spec, prefs, tracks, inputs.trackingFilters, search)
            }
        } else {
            null
        }
        val loadFiltered = filter?.let {
            publishingLoad { getLibraryMangaPaged.awaitFiltered(category.id, isNovel, spec, it) }
        }

        return LibraryPagedPlan(
            key = key,
            categoryId = category.id,
            isNovel = isNovel,
            spec = spec,
            filter = filter,
            reloadOnDownloads = dependsOnDownloads,
            reloadOnTracks = inMemory || needsItemFilter,
            loadInMemory = loadInMemory,
            loadFiltered = loadFiltered,
            matchesCountedBySql = !searchInMemory && !needsItemFilter,
        )
    }

    private suspend fun loadPlanForSelection(plan: LibraryPagedPlan): List<LibraryManga>? = try {
        loadPlanFully(plan)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        logcat(LogPriority.ERROR, e) { "Paged library: selection load failed" }
        null
    }

    private suspend fun loadPlanFully(plan: LibraryPagedPlan): List<LibraryManga> {
        plan.loadInMemory?.let { return it(false) }
        plan.loadFiltered?.let { return it(false) }
        return getLibraryMangaPaged.awaitAll(plan.categoryId, plan.isNovel, plan.spec)
    }

    private suspend fun loadCategoryInMemory(
        category: Category,
        isNovel: Boolean?,
        spec: LibraryPageSpec,
        prefs: ItemPreferences,
        tracks: Map<Long, List<Track>>,
        trackingFilters: Map<Long, TriState>,
        search: SearchConfig?,
    ): List<LibraryManga> {
        val rows = getLibraryMangaPaged.awaitAll(category.id, isNovel, spec)
        val displayPreferences = pagedDisplayPreferences
        // The downloaded-chapters sort needs the counts even when the badge doesn't show them.
        val needsCounts = displayPreferences.downloadBadge || category.sort.type == LibrarySort.Type.DownloadedChapters
        val downloadCounts = if (needsCounts) {
            downloadManager.getDownloadCounts(rows.map { it.manga })
        } else {
            emptyMap()
        }
        var items = rows
            .map {
                buildLibraryItem(
                    it,
                    displayPreferences,
                    (downloadCounts[it.id] ?: 0).toLong(),
                    sourceManager.getOrStub(it.manga.source),
                )
            }
            .applyFilters(tracks, trackingFilters, prefs)
        val searchSpec = search?.spec
        if (searchSpec != null) {
            items = items.fastFilter {
                it.matches(searchSpec, search.chapterMatchIds, search.metadataMatchIds, search.searchContent)
            }
        }
        val byId = items.associateBy { it.id }
        val order = mapOf(category to items.map { it.id })
            .applySort(
                byId,
                tracks,
                trackingFilters.keys,
                pagedTieBreak = true,
                sortByRank = prefs.sortByRank,
                entryRanks = prefs.entryRanks,
            )[category]
            .orEmpty()
        return order.mapNotNull { byId[it]?.libraryManga }
    }

    private fun hasInMemoryFilters(prefs: ItemPreferences, trackingFilters: Map<Long, TriState>): Boolean {
        return prefs.activeLibrary != 1 ||
            prefs.excludedFromDefaultLibraryIds.isNotEmpty() ||
            prefs.crossLibraryCategoryId != null ||
            prefs.rankedOnly ||
            prefs.statusFilter != null ||
            prefs.entryStatusOverrides.isNotEmpty() ||
            prefs.secretLibraryIds.isNotEmpty() ||
            prefs.downloadedFilter != TriState.DISABLED ||
            prefs.filterNovel != TriState.DISABLED ||
            prefs.filterChapterCount != TriState.DISABLED ||
            prefs.filterNoTags != TriState.DISABLED ||
            prefs.includedTags.isNotEmpty() ||
            prefs.excludedTags.isNotEmpty() ||
            trackingFilters.values.any { it != TriState.DISABLED }
    }

    // SQLite lower() folds ASCII only, so non-ASCII tags are matched in memory alone.
    private fun sqlIncludedTags(prefs: ItemPreferences): List<String> {
        val tags = prefs.includedTags.map { it.trim() }.filter { it.isNotEmpty() }
        return if (tags.all { tag -> tag.isAscii() }) tags.map { it.lowercase() } else emptyList()
    }

    private suspend fun searchSourceIds(spec: LibrarySearchSpec): Set<Long> {
        val terms = when (spec.field) {
            LibrarySearchSpec.Field.SOURCE -> listOf(spec.term)
            LibrarySearchSpec.Field.DEFAULT -> spec.subTerms.map { it.text }
            else -> return emptySet()
        }
        return getLibraryManga.awaitSourceIds()
            .filterTo(HashSet()) { id ->
                val name = sourceManager.getOrStub(id).getNameForMangaInfo()
                terms.any { name.contains(it, ignoreCase = true) }
            }
    }

    private fun pagedSearch(spec: LibrarySearchSpec, inputs: PagedInputs): PagedSearch {
        if (spec.useRegex) return PagedSearch.Unsupported
        val config = inputs.search
        val metadata = config.metadataMatchIds
        fun like(text: String): String? = text.takeIf { it.isAscii() }?.let(::escapeLike)
        fun ids(ids: Collection<Long>): PagedSearch =
            if (ids.size > MAX_SQL_SEARCH_IDS) {
                PagedSearch.Unsupported
            } else {
                PagedSearch.Sql(LibraryPageSpec.Search(mangaIds = ids.toList()))
            }

        val textField = spec.field == LibrarySearchSpec.Field.TITLE ||
            spec.field == LibrarySearchSpec.Field.URL ||
            spec.field == LibrarySearchSpec.Field.TAG
        if (textField && spec.term.isEmpty()) {
            return if (spec.field == LibrarySearchSpec.Field.TAG) PagedSearch.Unsupported else PagedSearch.None
        }

        return when (spec.field) {
            LibrarySearchSpec.Field.ID -> ids(listOfNotNull(spec.term.toLongOrNull()))
            LibrarySearchSpec.Field.TITLE -> like(spec.term)
                ?.let { PagedSearch.Sql(LibraryPageSpec.Search(likeTerm = it, matchTitle = true)) }
                ?: PagedSearch.Unsupported
            LibrarySearchSpec.Field.URL -> like(spec.term)
                ?.let { PagedSearch.Sql(LibraryPageSpec.Search(likeTerm = it, matchUrl = true)) }
                ?: PagedSearch.Unsupported
            LibrarySearchSpec.Field.TAG -> like(spec.term)
                ?.takeIf { ',' !in spec.term }
                ?.let { PagedSearch.Sql(LibraryPageSpec.Search(likeTerm = it, matchGenre = true)) }
                ?: PagedSearch.Unsupported
            LibrarySearchSpec.Field.SOURCE ->
                PagedSearch.Sql(LibraryPageSpec.Search(sourceIds = inputs.searchSourceIds.toList()))
            LibrarySearchSpec.Field.AUTHOR -> ids(metadata.author)
            LibrarySearchSpec.Field.ARTIST -> ids(metadata.artist)
            LibrarySearchSpec.Field.DESCRIPTION -> ids(metadata.description)
            LibrarySearchSpec.Field.CHAPTER -> ids(config.chapterMatchIds)
            LibrarySearchSpec.Field.DEFAULT -> {
                if (spec.subTerms.isEmpty()) return PagedSearch.None
                val term = spec.subTerms.singleOrNull()?.takeIf { !it.negate } ?: return PagedSearch.Unsupported
                val likeTerm = like(term.text) ?: return PagedSearch.Unsupported
                val extraIds = HashSet<Long>()
                extraIds.addAll(metadata.author)
                extraIds.addAll(metadata.artist)
                extraIds.addAll(metadata.description)
                extraIds.addAll(metadata.altTitle)
                extraIds.addAll(config.chapterMatchIds)
                if (extraIds.size > MAX_SQL_SEARCH_IDS) return PagedSearch.Unsupported
                PagedSearch.Sql(
                    LibraryPageSpec.Search(
                        likeTerm = likeTerm,
                        matchTitle = true,
                        matchUrl = spec.searchByUrl,
                        matchGenre = config.searchContent,
                        sourceIds = inputs.searchSourceIds.toList(),
                        mangaIds = extraIds.toList(),
                    ),
                )
            }
        }
    }

    private fun String.isAscii(): Boolean = all { it.code < 128 }

    fun setPagedActive(active: Boolean) {
        paging?.setActive(active)
    }

    fun pagedItems(category: Category): Flow<PagingData<LibraryManga>>? {
        val controller = paging ?: return null
        val plan = state.value.pagedPlans[category.id] ?: return null
        return controller.flowFor(plan)
    }

    fun pagedItem(manga: LibraryManga): LibraryItem {
        val preferences = pagedDisplayPreferences
        val downloadCount = if (preferences.downloadBadge) {
            downloadManager.getDownloadCount(manga.manga).toLong()
        } else {
            0L
        }
        // Read from composition, so it can't wait on the source manager: use the loaded sources.
        return buildLibraryItem(manga, preferences, downloadCount, loadedSources.value[manga.manga.source])
    }

    private data class PagedMeta(val total: Long, val hasUncategorized: Boolean)

    private class PagedLibrary(
        val data: LibraryData,
        val grouped: Map<Category, List<Long>>,
        val plans: Map<Long, LibraryPagedPlan>,
        val total: Long,
    )

    private data class PagedInputs(
        val prefs: ItemPreferences,
        val search: SearchConfig,
        val searchSourceIds: Set<Long>,
        val tracks: Map<Long, List<Track>>,
        val trackingFilters: Map<Long, TriState>,
    )

    private data class PagedPlanKey(
        val categoryId: Long,
        val sort: LibrarySort,
        val isNovel: Boolean?,
        val spec: LibraryPageSpec,
        val inMemory: Boolean,
        val prefs: ItemPreferences?,
        val trackingFilters: Map<Long, TriState>?,
        val search: SearchConfig?,
        val randomSeed: Int?,
    )

    private sealed interface PagedSearch {
        data object None : PagedSearch
        data object Unsupported : PagedSearch
        data class Sql(val search: LibraryPageSpec.Search) : PagedSearch
    }

    private fun List<LibraryItem>.applyFilters(
        trackMap: Map<Long, List<Track>>,
        trackingFilter: Map<Long, TriState>,
        preferences: ItemPreferences,
    ): List<LibraryItem> {
        val downloadCounts = if (preferences.downloadedFilter != TriState.DISABLED) {
            downloadManager.getDownloadCounts(map { it.libraryManga.manga })
        } else {
            emptyMap()
        }
        val passes = itemFilter(trackMap, trackingFilter, preferences) { downloadCounts[it.id] ?: 0 }
        return fastFilter(passes)
    }

    private fun itemFilter(
        trackMap: Map<Long, List<Track>>,
        trackingFilter: Map<Long, TriState>,
        preferences: ItemPreferences,
        downloadCount: (LibraryItem) -> Int,
    ): (LibraryItem) -> Boolean {
        val skipOutsideReleasePeriod = preferences.skipOutsideReleasePeriod
        val filterDownloaded = preferences.downloadedFilter
        val filterUnread = preferences.filterUnread
        val filterStarted = preferences.filterStarted
        val filterBookmarked = preferences.filterBookmarked
        val filterCompleted = preferences.filterCompleted
        val filterIntervalCustom = preferences.filterIntervalCustom

        val isNotLoggedInAnyTrack = trackingFilter.isEmpty()

        @Suppress("ktlint:standard:max-line-length")
        val excludedTracks = trackingFilter.mapNotNullTo(HashSet()) {
            if (it.value ==
                TriState.ENABLED_NOT
            ) {
                it.key
            } else {
                null
            }
        }

        @Suppress("ktlint:standard:max-line-length")
        val includedTracks = trackingFilter.mapNotNullTo(HashSet()) {
            if (it.value ==
                TriState.ENABLED_IS
            ) {
                it.key
            } else {
                null
            }
        }
        val trackFiltersIsIgnored = includedTracks.isEmpty() && excludedTracks.isEmpty()
        val tagIncluded = preferences.includedTags
        val tagExcluded = preferences.excludedTags
        val tagCaseSensitive = preferences.tagCaseSensitive
        val normalizedIncluded = if (tagCaseSensitive) tagIncluded else tagIncluded.mapTo(HashSet()) { it.lowercase() }
        val normalizedExcluded = if (tagCaseSensitive) tagExcluded else tagExcluded.mapTo(HashSet()) { it.lowercase() }
        val tagIncludeModeAnd = preferences.tagIncludeModeAnd
        val tagExcludeModeAnd = preferences.tagExcludeModeAnd

        val excludedSourceIds: Set<Long> = preferences.excludedExtensions
            .takeIf { it.isNotEmpty() }
            ?.mapNotNullTo(HashSet()) { it.toLongOrNull() }
            .orEmpty()

        return filter@{
            val unlockedSecret = preferences.unlockedSecretSession
            val isInAnySecret = preferences.secretLibraryIds.any { secId ->
                it.id in preferences.customLibraryEntries[secId].orEmpty()
            }
            val crossCatId = preferences.crossLibraryCategoryId
            val libraryPasses = if (crossCatId != null) {
                (!isInAnySecret || unlockedSecret) && crossCatId in it.libraryManga.categories
            } else if (preferences.activeLibrary in preferences.secretLibraryIds) {
                unlockedSecret && it.id in preferences.customLibraryEntries[preferences.activeLibrary].orEmpty()
            } else if (preferences.activeLibrary == 1) {
                (!isInAnySecret || unlockedSecret) && it.id !in preferences.excludedFromDefaultLibraryIds
            } else {
                (!isInAnySecret || unlockedSecret) && it.id in preferences.customLibraryEntries[preferences.activeLibrary].orEmpty()
            }
            if (!libraryPasses) return@filter false

            if (preferences.rankedOnly && it.id !in preferences.entryRanks) return@filter false

            val effectiveStatus = preferences.entryStatusOverrides[it.id] ?: it.libraryManga.manga.status.toInt()
            val statusFilterVal = preferences.statusFilter
            if (statusFilterVal != null && effectiveStatus != statusFilterVal) return@filter false

            // Quick exit for some checks that are fast
            val downloadPasses = applyFilter(filterDownloaded) {
                it.libraryManga.manga.isLocal() ||
                    it.libraryManga.manga.isLocalNovel() ||
                    it.downloadCount > 0 ||
                    downloadCount(it) > 0
            }
            if (!downloadPasses) return@filter false

            val unreadPasses = applyFilter(filterUnread) { it.libraryManga.unreadCount > 0 }
            if (!unreadPasses) return@filter false

            val startedPasses = applyFilter(filterStarted) { it.libraryManga.hasStarted }
            if (!startedPasses) return@filter false

            val bookmarkedPasses = applyFilter(filterBookmarked) { it.libraryManga.hasBookmarks }
            if (!bookmarkedPasses) return@filter false

            val completedPasses = applyFilter(filterCompleted) {
                effectiveStatus == SManga.COMPLETED
            }
            if (!completedPasses) return@filter false

            val intervalPasses = if (skipOutsideReleasePeriod) {
                applyFilter(filterIntervalCustom) { it.libraryManga.manga.fetchInterval < 0 }
            } else {
                true
            }
            if (!intervalPasses) return@filter false

            // Tracking filter
            val trackingPasses = if (isNotLoggedInAnyTrack || trackFiltersIsIgnored) {
                true
            } else {
                val mangaTracks = trackMap[it.id].orEmpty()

                @Suppress("ktlint:standard:max-line-length")
                val isExcluded =
                    excludedTracks.isNotEmpty() && mangaTracks.fastAny { track -> track.trackerId in excludedTracks }

                @Suppress("ktlint:standard:max-line-length")
                val isIncluded =
                    includedTracks.isEmpty() || mangaTracks.fastAny { track -> track.trackerId in includedTracks }
                !isExcluded && isIncluded
            }
            if (!trackingPasses) return@filter false

            // Extension filter
            val extensionPasses = excludedSourceIds.isEmpty() ||
                it.libraryManga.manga.source !in excludedSourceIds
            if (!extensionPasses) return@filter false

            // Novel filter
            val novelPasses = applyFilter(preferences.filterNovel) { it.libraryManga.manga.isNovel }
            if (!novelPasses) return@filter false

            // Tags filter (more expensive, so do it last)
            if (
                normalizedIncluded.isEmpty() &&
                normalizedExcluded.isEmpty() &&
                preferences.filterNoTags == TriState.DISABLED
            ) {
                true
            } else {
                val mangaTags = it.libraryManga.manga.genre.orEmpty()

                val noTagsFilter = preferences.filterNoTags
                if (noTagsFilter != TriState.DISABLED) {
                    val hasNoTags = mangaTags.none { tag -> tag.isNotBlank() }
                    when (noTagsFilter) {
                        TriState.ENABLED_IS -> if (!hasNoTags) return@filter false
                        TriState.ENABLED_NOT -> if (hasNoTags) return@filter false
                    }
                }

                if (normalizedExcluded.isNotEmpty()) {
                    val hasExcludedTag = if (tagExcludeModeAnd) {
                        normalizedExcluded.all { excludedTag ->
                            mangaTags.any { tag -> normalizeTag(tag, tagCaseSensitive) == excludedTag }
                        }
                    } else {
                        mangaTags.any { tag -> normalizeTag(tag, tagCaseSensitive) in normalizedExcluded }
                    }
                    if (hasExcludedTag) return@filter false
                }

                if (normalizedIncluded.isNotEmpty()) {
                    val hasIncludedTag = if (tagIncludeModeAnd) {
                        normalizedIncluded.all { includedTag ->
                            mangaTags.any { tag -> normalizeTag(tag, tagCaseSensitive) == includedTag }
                        }
                    } else {
                        mangaTags.any { tag -> normalizeTag(tag, tagCaseSensitive) in normalizedIncluded }
                    }
                    if (!hasIncludedTag) return@filter false
                }

                true
            }

            // Chapter count filter (reads from weekly ChapterCountCache)
            val chapterCountPasses = applyFilter(preferences.filterChapterCount) {
                val cachedCount = ChapterCountCache.getEffectiveChapterCount(
                    mangaId = it.id,
                    sourceId = it.libraryManga.manga.source,
                    url = it.libraryManga.manga.url,
                    fallbackCount = it.libraryManga.totalChapters.toInt(),
                )
                cachedCount >= preferences.filterChapterCountThreshold
            }
            chapterCountPasses
        }
    }

    private fun normalizeTag(tag: String, caseSensitive: Boolean): String {
        val trimmedTag = tag.trim()
        return if (caseSensitive) trimmedTag else trimmedTag.lowercase()
    }

    private fun List<LibraryItem>.applyGrouping(
        categories: List<Category>,
        showSystemCategory: Boolean,
        hideEmptyCategories: Boolean = false,
        explicitAllowedCategoryIds: Set<Long>? = null,
    ): Map<Category, List</* LibraryItem */ Long>> {
        val visibleCategories = ArrayList<Category>(categories.size)
        for (category in categories) {
            if (showSystemCategory || !category.isSystemCategory) {
                visibleCategories += category
            }
        }
        if (visibleCategories.isEmpty()) return emptyMap()

        val visibleCategoryById = HashMap<Long, Category>(visibleCategories.size * 2)
        val groupedItems = LinkedHashMap<Category, MutableList<Long>>(visibleCategories.size)
        for (category in visibleCategories) {
            visibleCategoryById[category.id] = category
            groupedItems[category] = mutableListOf()
        }

        for (item in this) {
            val itemCategories = item.libraryManga.categories
            val normalizedIds = when {
                itemCategories.isEmpty() -> listOf(0L)
                itemCategories.size > 1 -> itemCategories.distinct()
                else -> itemCategories
            }
            for (categoryId in normalizedIds) {
                val category = visibleCategoryById[categoryId] ?: continue
                groupedItems[category]?.add(item.id)
            }
        }

        if (hideEmptyCategories) {
            groupedItems.entries.removeAll { (category, list) ->
                list.isEmpty() && (explicitAllowedCategoryIds == null || category.id !in explicitAllowedCategoryIds)
            }
        }

        return groupedItems
    }

    private suspend fun Map<Category, List</* LibraryItem */ Long>>.applySort(
        favoritesById: Map<Long, LibraryItem>,
        trackMap: Map<Long, List<Track>>,
        loggedInTrackerIds: Set<Long>,
        pagedTieBreak: Boolean = false,
        sortByRank: Boolean = false,
        entryRanks: Map<Long, Int> = emptyMap(),
    ): Map<Category, List</* LibraryItem */ Long>> {
        // Paged plans sort like SQLite's NOCASE, so titles keep their order when a category moves
        // between SQL and in-memory loads.
        val sortAlphabetically: (LibraryItem, LibraryItem) -> Int = if (pagedTieBreak) {
            { manga1, manga2 -> compareNoCase(manga1.libraryManga.manga.title, manga2.libraryManga.manga.title) }
        } else {
            { manga1, manga2 -> manga1.libraryManga.manga.title.compareToWithCollator(manga2.libraryManga.manga.title) }
        }

        val defaultTrackerScoreSortValue = -1.0
        val needsSourceName = keys.any { it.sort.type == LibrarySort.Type.SourceName }
        val needsTrackerMean = keys.any { it.sort.type == LibrarySort.Type.TrackerMean }
        val sourceNameCache = if (needsSourceName) {
            favoritesById.values
                .mapTo(HashSet()) { it.libraryManga.manga.source }
                .associateWithTo(HashMap()) { sourceManager.getOrStub(it).name }
        } else {
            null
        }
        val trackerScores = if (needsTrackerMean) {
            val trackerMap = trackerManager.getAll(loggedInTrackerIds).associateBy { e -> e.id }
            trackMap.mapValues { entry ->
                when {
                    entry.value.isEmpty() -> null
                    else ->
                        entry.value
                            .mapNotNull { trackerMap[it.trackerId]?.get10PointScore(it) }
                            .average()
                }
            }
        } else {
            emptyMap()
        }

        fun LibrarySort.comparator(): Comparator<LibraryItem> = Comparator { manga1, manga2 ->
            when (this.type) {
                LibrarySort.Type.Alphabetical -> {
                    sortAlphabetically(manga1, manga2)
                }
                LibrarySort.Type.LastRead -> {
                    compareValues(manga1.libraryManga.lastRead, manga2.libraryManga.lastRead)
                }
                LibrarySort.Type.LastUpdate -> {
                    compareValues(manga1.libraryManga.manga.lastUpdate, manga2.libraryManga.manga.lastUpdate)
                }
                LibrarySort.Type.UnreadCount -> when {
                    // Ensure unread content comes first
                    manga1.libraryManga.unreadCount == manga2.libraryManga.unreadCount -> 0
                    manga1.libraryManga.unreadCount == 0L -> if (this.isAscending) 1 else -1
                    manga2.libraryManga.unreadCount == 0L -> if (this.isAscending) -1 else 1
                    else -> manga1.libraryManga.unreadCount.compareTo(manga2.libraryManga.unreadCount)
                }
                LibrarySort.Type.TotalChapters -> {
                    manga1.libraryManga.totalChapters.compareTo(manga2.libraryManga.totalChapters)
                }
                LibrarySort.Type.DownloadedChapters -> {
                    manga1.downloadCount.compareTo(manga2.downloadCount)
                }
                LibrarySort.Type.LatestChapter -> {
                    compareValues(manga1.libraryManga.latestUpload, manga2.libraryManga.latestUpload)
                }
                LibrarySort.Type.ChapterFetchDate -> {
                    compareValues(manga1.libraryManga.chapterFetchedAt, manga2.libraryManga.chapterFetchedAt)
                }
                LibrarySort.Type.DateAdded -> {
                    compareValues(manga1.libraryManga.manga.favoriteAt, manga2.libraryManga.manga.favoriteAt)
                }
                LibrarySort.Type.TrackerMean -> {
                    val item1Score = trackerScores[manga1.id] ?: defaultTrackerScoreSortValue
                    val item2Score = trackerScores[manga2.id] ?: defaultTrackerScoreSortValue
                    item1Score.compareTo(item2Score)
                }
                LibrarySort.Type.SourceName -> {
                    // Resolved up front: source lookups suspend and comparators can't.
                    val sourceName1 = sourceNameCache!![manga1.libraryManga.manga.source].orEmpty()
                    val sourceName2 = sourceNameCache[manga2.libraryManga.manga.source].orEmpty()
                    sourceName1.compareToWithCollator(sourceName2)
                }
                LibrarySort.Type.Random -> {
                    error("Why Are We Still Here? Just To Suffer?")
                }
            }
        }

        val useRankSort = sortByRank && entryRanks.isNotEmpty()

        return mapValues { (key, value) ->
            if (key.sort.type == LibrarySort.Type.Random) {
                val shuffled = value.shuffled(Random(libraryPreferences.randomSortSeed.get()))
                return@mapValues if (useRankSort) {
                    shuffled.sortedBy { entryRanks[it] ?: Int.MAX_VALUE }
                } else {
                    shuffled
                }
            }

            val manga = value.mapNotNull { favoritesById[it] }

            val sorted = key.sort.comparator()
                .let { if (key.sort.isAscending) it else it.reversed() }
            // Paged SQL loads break ties on id in the sort direction; match them so ties keep their order
            // when a filter moves the category between SQL and in-memory loads.
            val baseComparator = when {
                !pagedTieBreak -> sorted.thenComparator(sortAlphabetically).thenBy { it.id }
                key.sort.isAscending -> sorted.thenBy { it.id }
                else -> sorted.thenByDescending { it.id }
            }
            val comparator = if (useRankSort) {
                compareBy<LibraryItem> { entryRanks[it.id] ?: Int.MAX_VALUE }.then(baseComparator)
            } else {
                baseComparator
            }

            manga.sortedWith(comparator).map { it.id }
        }
    }

    private fun getLibraryItemPreferencesFlow(): Flow<ItemPreferences> {
        return combine(
            combine(
                libraryPreferences.downloadBadge.changes(),
                libraryPreferences.unreadBadge.changes(),
                libraryPreferences.localBadge.changes(),
                libraryPreferences.languageBadge.changes(),
                libraryPreferences.autoUpdateMangaRestrictions.changes(),
                preferences.downloadedOnly.changes(),
            ) { arr -> arr },
            combine(
                libraryPreferences.filterDownloaded.changes(),
                libraryPreferences.filterUnread.changes(),
                libraryPreferences.filterStarted.changes(),
                libraryPreferences.filterBookmarked.changes(),
                libraryPreferences.filterCompleted.changes(),
                libraryPreferences.filterIntervalCustom().changes(),
                libraryPreferences.excludedExtensions.changes(),
                libraryPreferences.filterNovel().changes(),
            ) { arr -> arr },
            combine(
                libraryPreferences.includedTags.changes(),
                libraryPreferences.excludedTags.changes(),
                libraryPreferences.filterNoTags().changes(),
                libraryPreferences.tagIncludeMode.changes(),
                libraryPreferences.tagExcludeMode.changes(),
                libraryPreferences.tagCaseSensitive.changes(),
                libraryPreferences.filterChapterCount().changes(),
                libraryPreferences.filterChapterCountThreshold.changes(),
            ) { arr -> arr },
            combine(
                FilteredLibraryStore.activeLibrary,
                FilteredLibraryStore.excludedFromDefaultIds,
                FilteredLibraryStore.customLibraryEntries,
                FilteredLibraryStore.sortByRank,
                FilteredLibraryStore.rankedOnly,
                FilteredLibraryStore.entryRanks,
                FilteredLibraryStore.crossLibraryCategoryId,
                FilteredLibraryStore.entryStatusOverrides,
                FilteredLibraryStore.statusFilter,
                FilteredLibraryStore.unlockedSecretSession,
                FilteredLibraryStore.libraries,
                FilteredLibraryStore.libraryCategoryIds,
                ChapterCountCache.cacheVersion,
            ) { arr -> arr },
        ) { first, second, third, libraryFilter ->
            ItemPreferences(
                downloadBadge = first[0] as Boolean,
                unreadBadge = first[1] as Boolean,
                localBadge = first[2] as Boolean,
                languageBadge = first[3] as Boolean,
                skipOutsideReleasePeriod = LibraryPreferences.MANGA_OUTSIDE_RELEASE_PERIOD in (first[4] as Set<*>),
                globalFilterDownloaded = first[5] as Boolean,
                filterDownloaded = second[0] as TriState,
                filterUnread = second[1] as TriState,
                filterStarted = second[2] as TriState,
                filterBookmarked = second[3] as TriState,
                filterCompleted = second[4] as TriState,
                filterIntervalCustom = second[5] as TriState,
                excludedExtensions = @Suppress("UNCHECKED_CAST") (second[6] as Set<String>),
                filterNovel = second[7] as TriState,
                includedTags = @Suppress("UNCHECKED_CAST") (third[0] as Set<String>),
                excludedTags = @Suppress("UNCHECKED_CAST") (third[1] as Set<String>),
                filterNoTags = third[2] as TriState,
                tagIncludeModeAnd = third[3] as Boolean,
                tagExcludeModeAnd = third[4] as Boolean,
                tagCaseSensitive = third[5] as Boolean,
                filterChapterCount = third[6] as TriState,
                filterChapterCountThreshold = third[7] as Int,
                chapterCountCacheVersion = if ((third[6] as TriState) != TriState.DISABLED) {
                    libraryFilter[12] as Long
                } else {
                    0L
                },
                activeLibrary = libraryFilter[0] as Int,
                excludedFromDefaultLibraryIds = @Suppress("UNCHECKED_CAST") (libraryFilter[1] as Set<Long>),
                customLibraryEntries = @Suppress("UNCHECKED_CAST") (libraryFilter[2] as Map<Int, Set<Long>>),
                sortByRank = libraryFilter[3] as Boolean,
                rankedOnly = libraryFilter[4] as Boolean,
                entryRanks = @Suppress("UNCHECKED_CAST") (libraryFilter[5] as Map<Long, Int>),
                crossLibraryCategoryId = libraryFilter[6] as Long?,
                entryStatusOverrides = @Suppress("UNCHECKED_CAST") (libraryFilter[7] as Map<Long, Int>),
                statusFilter = libraryFilter[8] as Int?,
                unlockedSecretSession = libraryFilter[9] as Boolean,
                secretLibraryIds = @Suppress("UNCHECKED_CAST") (libraryFilter[10] as List<CustomLibrary>)
                    .filter { it.isSecret }
                    .mapTo(HashSet()) { it.id },
                libraryCategoryIds = @Suppress("UNCHECKED_CAST") (libraryFilter[11] as Map<Int, Set<Long>>),
            )
        }
    }

    private var isNovelBackfillDone = false

    private fun getFavoritesFlow(displayPreferencesFlow: Flow<DisplayPreferences>): Flow<List<LibraryItem>> {
        return combine(
            getLibraryManga.subscribe(),
            displayPreferencesFlow,
            downloadCache.changes.onStart { emit(Unit) },
        ) { libraryManga, preferences, _ ->
            if (!isNovelBackfillDone) {
                isNovelBackfillDone = true
                val toUpdate = libraryManga
                    .filter { !it.manga.isNovel }
                    .filter { sourceManager.get(it.manga.source)?.isNovelSource() == true }
                    .map { MangaUpdate(it.manga.id) { isNovel = true } }
                if (toUpdate.isNotEmpty()) {
                    viewModelScope.launch(Dispatchers.IO) { updateManga.awaitAll(toUpdate) }
                }
            }

            // If preferences or download cache changed, invalidate all cached items
            val prefsChanged = itemCachePrefs != preferences
            if (prefsChanged) {
                itemCache.clear()
                itemCacheMangaRef.clear()
                itemCachePrefs = preferences
            }

            val downloadCounts = if (preferences.downloadBadge) {
                downloadManager.getDownloadCounts(libraryManga.map { it.manga })
            } else {
                emptyMap()
            }

            val result = ArrayList<LibraryItem>(libraryManga.size)
            for (manga in libraryManga) {
                // Filter by library type
                when (type) {
                    LibraryType.All -> {}
                    LibraryType.Manga -> if (manga.manga.isNovel) continue
                    LibraryType.Novel -> if (!manga.manga.isNovel) continue
                }

                val cached = itemCache[manga.id]
                val cachedRef = itemCacheMangaRef[manga.id]

                val dlCount = if (preferences.downloadBadge) {
                    (downloadCounts[manga.id] ?: 0).toLong()
                } else {
                    0L
                }

                if (cached != null && cachedRef === manga && cached.downloadCount == dlCount) {
                    result.add(cached)
                    continue
                }

                val item = buildLibraryItem(manga, preferences, dlCount, sourceManager.getOrStub(manga.manga.source))
                itemCache[manga.id] = item
                itemCacheMangaRef[manga.id] = manga
                result.add(item)
            }

            if (itemCache.size > result.size + 100) {
                val currentIds = result.mapTo(HashSet(result.size)) { it.libraryManga.id }
                itemCache.keys.retainAll(currentIds)
                itemCacheMangaRef.keys.retainAll(currentIds)
            }

            result
        }
    }

    private fun buildLibraryItem(
        manga: LibraryManga,
        preferences: DisplayPreferences,
        downloadCount: Long,
        source: Source?,
    ): LibraryItem = LibraryItem(
        libraryManga = manga,
        downloadCount = downloadCount,
        unreadCount = if (preferences.unreadBadge) {
            manga.unreadCount
        } else {
            0
        },
        isLocal = if (preferences.localBadge) {
            manga.manga.isLocal()
        } else {
            false
        },
        sourceLanguage = if (preferences.languageBadge) {
            source?.lang.orEmpty()
        } else {
            ""
        },
        source = source,
    )

    private fun getLibraryDisplayPreferencesFlow(): Flow<DisplayPreferences> {
        return combine(
            libraryPreferences.downloadBadge.changes(),
            libraryPreferences.unreadBadge.changes(),
            libraryPreferences.localBadge.changes(),
            libraryPreferences.languageBadge.changes(),
        ) { downloadBadge, unreadBadge, localBadge, languageBadge ->
            DisplayPreferences(
                downloadBadge = downloadBadge,
                unreadBadge = unreadBadge,
                localBadge = localBadge,
                languageBadge = languageBadge,
            )
        }
    }

    /**
     * Flow of tracking filter preferences
     *
     * @return map of track id with the filter value
     */
    private fun getTrackingFiltersFlow(): Flow<Map<Long, TriState>> {
        return trackerManager.loggedInTrackersFlow().flatMapLatest { loggedInTrackers ->
            if (loggedInTrackers.isEmpty()) {
                flowOf(emptyMap())
            } else {
                val filterFlows = loggedInTrackers.map { tracker ->
                    libraryPreferences.filterTracking(tracker.id.toInt()).changes().map { tracker.id to it }
                }
                combine(filterFlows) { it.toMap() }
            }
        }
    }

    suspend fun getNextUnreadChapter(manga: Manga): Chapter? {
        return getChaptersByMangaId.await(manga.id, applyScanlatorFilter = true).getNextUnread(manga, downloadManager)
    }

    /**
     * Queues the amount specified of unread chapters from the list of selected manga
     */
    fun performDownloadAction(action: DownloadAction) {
        when (action) {
            DownloadAction.NEXT_1_CHAPTER -> downloadNextChapters(1)
            DownloadAction.NEXT_5_CHAPTERS -> downloadNextChapters(5)
            DownloadAction.NEXT_10_CHAPTERS -> downloadNextChapters(10)
            DownloadAction.NEXT_25_CHAPTERS -> downloadNextChapters(25)
            DownloadAction.UNREAD_CHAPTERS -> downloadNextChapters(null)
            DownloadAction.BOOKMARKED_CHAPTERS -> downloadBookmarkedChapters()
        }
        clearSelection()
    }

    private fun downloadNextChapters(amount: Int?) {
        val mangas = state.value.selectedManga
        appScope.launch {
            mangas.forEach { manga ->
                val chapters = getNextChapters.await(manga.id)
                    .fastFilterNot { chapter ->
                        downloadManager.getQueuedDownloadOrNull(chapter.id) != null ||
                            downloadManager.isChapterDownloaded(
                                chapter.name,
                                chapter.scanlator,
                                chapter.url,
                                manga.title,
                                manga.source,
                            )
                    }
                    .let { if (amount != null) it.take(amount) else it }

                downloadManager.downloadChapters(manga, chapters)
            }
        }
    }

    private fun downloadBookmarkedChapters() {
        val mangas = state.value.selectedManga
        appScope.launch {
            mangas.forEach { manga ->
                val chapters = getBookmarkedChaptersByMangaId.await(manga.id)
                    .fastFilterNot { chapter ->
                        downloadManager.getQueuedDownloadOrNull(chapter.id) != null ||
                            downloadManager.isChapterDownloaded(
                                chapter.name,
                                chapter.scanlator,
                                chapter.url,
                                manga.title,
                                manga.source,
                            )
                    }
                downloadManager.downloadChapters(manga, chapters)
            }
        }
    }

    /**
     * Queues all downloaded chapters from the selected novels for translation.
     * Only processes chapters that haven't been translated yet.
     */
    fun translateSelectedNovels() {
        val mangas = state.value.selectedManga.filter { manga ->
            manga.isNovel
        }
        clearSelection()
        appScope.launch {
            mangas.forEach { manga ->
                val chapters = getChaptersByMangaId.await(manga.id)
                // Queue all chapters for translation (TranslationService will skip already translated ones)
                translationService.enqueueAll(manga, chapters)
            }
            // Start background worker with notification
            TranslationJob.start(appContext)
        }
    }

    /**
     * Show confirmation dialog for marking mangas read/unread.
     */
    fun showMarkReadConfirmation(read: Boolean) {
        state.update {
            it.copy(dialog = Dialog.MarkReadConfirmation(read))
        }
    }

    /**
     * Marks mangas' chapters read status.
     */
    fun markReadSelection(read: Boolean) {
        val selection = state.value.selectedManga
        appScope.launch {
            selection.forEach { manga ->
                setReadStatus.await(
                    manga = manga,
                    read = read,
                )
            }
            val updates = selection.associate { manga ->
                manga.id to { libraryManga: LibraryManga ->
                    libraryManga.copy(
                        readCount = if (read) libraryManga.totalChapters else 0,
                        lastRead = if (read) Clock.System.now() else libraryManga.lastRead,
                    )
                }
            }
            getLibraryManga.applyBatchChapterUpdates(updates)
        }
        clearSelection()
    }

    /**
     * Remove the selected manga.
     *
     * @param mangas the list of manga to delete.
     * @param deleteFromLibrary whether to delete manga from library.
     * @param deleteChapters whether to delete downloaded chapters.
     * @param clearChaptersFromDb whether to delete chapter entries from database.
     */
    fun removeMangas(
        mangas: List<Manga>,
        deleteFromLibrary: Boolean,
        deleteChapters: Boolean,
        clearChaptersFromDb: Boolean = false,
        deleteTranslations: Boolean = false,
        clearCovers: Boolean = false,
        clearDescriptions: Boolean = false,
        clearTags: Boolean = false,
    ) {
        appScope.launch {
            if (deleteFromLibrary) {
                val toDelete = mangas.map {
                    it.removeCovers(coverCache)
                    MangaUpdate(it.id) {
                        favoriteAt = null
                    }
                }
                updateManga.awaitAll(toDelete)
            }

            if (deleteChapters) {
                deleteDownloadsBySource(mangas)
            }

            if (deleteTranslations) {
                mangas.forEach { manga ->
                    translatedChapterRepository.deleteAllForManga(
                        sourceManager.getOrStub(manga.source).toString(),
                        manga.title,
                    )
                }
            }

            val clearOperations = buildList {
                if (clearChaptersFromDb) add(LibraryClearJob.OP_CLEAR_CHAPTERS)
                if (clearCovers) add(LibraryClearJob.OP_CLEAR_COVERS)
                if (clearDescriptions) add(LibraryClearJob.OP_CLEAR_DESCRIPTIONS)
                if (clearTags) add(LibraryClearJob.OP_CLEAR_TAGS)
            }
            if (clearOperations.isNotEmpty()) {
                LibraryClearJob.start(appContext, mangas.map { it.id }, clearOperations)
            }

            if (!deleteFromLibrary && (deleteChapters || deleteTranslations)) {
                getLibraryManga.notifyChanged()
            }
        }
    }

    private suspend fun deleteDownloadsBySource(mangas: List<Manga>) {
        mangas.groupBy { it.source }.forEach { (sourceId, sourceMangas) ->
            val source = sourceManager.get(sourceId) as? HttpSource ?: return@forEach
            downloadManager.deleteMangas(sourceMangas, source)
        }
    }

    fun openCategoryActionsDialog(category: Category) {
        state.update { it.copy(dialog = Dialog.CategoryAction(category)) }
    }

    /**
     * Apply delete/clear operations to every favorite in a category. Works off ids fetched from the DB
     * and processes them in chunks so a category with 100k+ entries never materializes all at once.
     */
    fun removeCategoryMangas(
        categoryId: Long,
        deleteFromLibrary: Boolean,
        deleteChapters: Boolean,
        clearChaptersFromDb: Boolean = false,
        deleteTranslations: Boolean = false,
        clearCovers: Boolean = false,
        clearDescriptions: Boolean = false,
        clearTags: Boolean = false,
    ) {
        appScope.launch {
            val ids = mangaRepository.getFavoriteIdsForCategory(categoryId)
            if (ids.isEmpty()) return@launch

            val needsManga = deleteChapters || deleteTranslations || deleteFromLibrary
            ids.chunked(500).forEach { chunk ->
                val mangas = if (needsManga) {
                    mangaRepository.getMangaWithCountsLight(chunk).map { it.manga }
                } else {
                    emptyList()
                }

                if (deleteChapters) {
                    deleteDownloadsBySource(mangas)
                }

                if (deleteTranslations) {
                    mangas.forEach { manga ->
                        translatedChapterRepository.deleteAllForManga(
                            sourceManager.getOrStub(manga.source).toString(),
                            manga.title,
                        )
                    }
                }

                if (deleteFromLibrary) {
                    mangas.forEach { it.removeCovers(coverCache) }
                    updateManga.awaitAll(chunk.map { MangaUpdate(it) { favoriteAt = null } })
                }
            }

            val clearOperations = buildList {
                if (clearChaptersFromDb) add(LibraryClearJob.OP_CLEAR_CHAPTERS)
                if (clearCovers) add(LibraryClearJob.OP_CLEAR_COVERS)
                if (clearDescriptions) add(LibraryClearJob.OP_CLEAR_DESCRIPTIONS)
                if (clearTags) add(LibraryClearJob.OP_CLEAR_TAGS)
            }
            if (clearOperations.isNotEmpty()) {
                LibraryClearJob.start(appContext, ids, clearOperations)
            }

            if (!deleteFromLibrary && (deleteChapters || deleteTranslations)) {
                getLibraryManga.notifyChanged()
            }
        }
    }

    /**
     * Bulk update categories of manga using old and new common categories.
     *
     * @param mangaList the list of manga to move.
     * @param addCategories the categories to add for all mangas.
     * @param removeCategories the categories to remove in all mangas.
     */
    fun setMangaCategories(mangaList: List<Manga>, addCategories: List<Long>, removeCategories: List<Long>) {
        appScope.launch {
            val mangaIds = mangaList.map { it.id }
            val count = mangaIds.size

            logcat(LogPriority.DEBUG) {
                "Category change: ids=$count add=${addCategories.size} remove=${removeCategories.size} type=$type"
            }

            val result = setMangaCategories.update(mangaIds, addCategories, removeCategories)
            // Before the snackbar: showSnackbar suspends until it is gone
            clearSelection()
            result.failureMessage()?.let { message ->
                logcat(LogPriority.WARN) { "Category change: $result for $count manga" }
                snackbarHostState.showSnackbar(
                    message = appContext.stringResource(message),
                    duration = SnackbarDuration.Short,
                )
            }
        }
    }

    fun getDisplayMode(): PreferenceMutableState<LibraryDisplayMode> {
        return libraryPreferences.displayMode.asState(viewModelScope)
    }

    fun getColumnsForOrientation(isLandscape: Boolean): PreferenceMutableState<Int> {
        return (if (isLandscape) libraryPreferences.landscapeColumns else libraryPreferences.portraitColumns)
            .asState(viewModelScope)
    }

    suspend fun getRandomLibraryItemForCurrentCategory(): LibraryItem? {
        val state = state.value
        if (paging != null) {
            val plan = state.activeCategory?.let { state.pagedPlans[it.id] } ?: return null
            // The toolbar action has nowhere to catch a database error, so it just finds nothing.
            val manga = try {
                withContext(Dispatchers.IO) {
                    if (plan.hasExactCount) {
                        getLibraryMangaPaged.awaitRandom(plan.categoryId, plan.isNovel, plan.spec)
                    } else {
                        loadPlanFully(plan).randomOrNull()
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logcat(LogPriority.ERROR, e) { "Paged library: random pick failed" }
                null
            }
            return manga?.let(::pagedItem)
        }
        return state.getItemsForCategoryId(state.activeCategory?.id).randomOrNull()
    }

    /** All categories matching this tab's content type (unfiltered by active library). */
    private fun categoriesForTypeBase(): kotlinx.coroutines.flow.Flow<List<Category>> = when (type) {
        LibraryType.All -> getCategories.subscribe()
        LibraryType.Manga ->
            @Suppress("ktlint:standard:max-line-length")
            getCategories.subscribe().map { categories ->
                categories.filter {
                    it.contentType == Category.CONTENT_TYPE_ALL ||
                        it.contentType == Category.CONTENT_TYPE_MANGA
                }
            }
        LibraryType.Novel ->
            @Suppress("ktlint:standard:max-line-length")
            getCategories.subscribe().map { categories ->
                categories.filter {
                    it.contentType == Category.CONTENT_TYPE_ALL ||
                        it.contentType == Category.CONTENT_TYPE_NOVEL
                }
            }
    }

    /** Categories visible in this tab, scoped per library (or to the cross-library category filter). */
    private fun categoriesForType(): kotlinx.coroutines.flow.Flow<List<Category>> {
        return combine(
            categoriesForTypeBase(),
            FilteredLibraryStore.activeLibrary,
            FilteredLibraryStore.libraryCategoryIds,
            FilteredLibraryStore.crossLibraryCategoryId,
        ) { categories, activeLib, libCategoryMap, crossCatId ->
            if (crossCatId != null) {
                categories.filter { it.id == crossCatId }.ifEmpty { categories }
            } else {
                val allowedIds = libCategoryMap[activeLib]
                if (allowedIds == null) {
                    categories
                } else {
                    categories.filter { it.isSystemCategory || it.id in allowedIds }
                }
            }
        }
    }

    private fun TriState.toSpecInt(): Int = when (this) {
        TriState.DISABLED -> 0
        TriState.ENABLED_IS -> 1
        TriState.ENABLED_NOT -> 2
    }

    /** Null for sorts SQL can't express (source name, tracker, downloaded, random). */
    private fun mapSort(sort: LibrarySort): Int? = when (sort.type) {
        LibrarySort.Type.Alphabetical -> LibraryPageSpec.SORT_ALPHABETICAL
        LibrarySort.Type.LastRead -> LibraryPageSpec.SORT_LAST_READ
        LibrarySort.Type.LastUpdate -> LibraryPageSpec.SORT_LAST_UPDATE
        LibrarySort.Type.UnreadCount -> LibraryPageSpec.SORT_UNREAD_COUNT
        LibrarySort.Type.TotalChapters -> LibraryPageSpec.SORT_TOTAL_CHAPTERS
        LibrarySort.Type.LatestChapter -> LibraryPageSpec.SORT_LATEST_CHAPTER
        LibrarySort.Type.ChapterFetchDate -> LibraryPageSpec.SORT_CHAPTER_FETCH_DATE
        LibrarySort.Type.DateAdded -> LibraryPageSpec.SORT_DATE_ADDED
        else -> null
    }

    /** Escape LIKE wildcards so a literal term doesn't widen the SQL prefilter (pairs with ESCAPE '\'). */
    private fun escapeLike(text: String): String =
        text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")

    fun showSettingsDialog() {
        state.update { it.copy(dialog = Dialog.SettingsSheet) }
    }

    private var lastSelectionCategory: Long? = null
    private var selectAllJob: Job? = null

    fun clearSelection() {
        selectAllJob?.cancel()
        lastSelectionCategory = null
        state.update { it.copy(selection = setOf(), pagedSelection = emptyMap()) }
    }

    fun switchLibrary(library: Int) {
        clearSelection()
        FilteredLibraryStore.setActiveLibrary(appContext, library)
    }

    fun addLibrary(name: String): Int {
        return FilteredLibraryStore.addLibrary(appContext, name)
    }

    fun renameLibrary(library: Int, name: String) {
        FilteredLibraryStore.renameLibrary(appContext, library, name)
    }

    fun deleteLibrary(libraryId: Int) {
        if (state.value.activeLibrary == libraryId) {
            clearSelection()
        }
        FilteredLibraryStore.deleteLibrary(appContext, libraryId)
    }

    fun openChangeLibraryDialog() {
        val mangaList = state.value.selectedManga
        if (mangaList.isEmpty()) return
        val libraries = state.value.visibleLibraries
        val perManga = mangaList.map { manga ->
            FilteredLibraryStore.getLibraryIdsForEntry(manga.id).mapTo(HashSet()) { it.toLong() }
        }
        val preselected = libraries.toCommonCheckboxState({ it.id.toLong() }, perManga)
        state.update { it.copy(dialog = Dialog.ChangeLibrary(mangaList, preselected)) }
    }

    fun setMangaLibraries(
        mangaList: List<Manga>,
        addLibraries: List<Int>,
        removeLibraries: List<Int>,
    ) {
        val ids = mangaList.mapTo(HashSet()) { it.id }
        FilteredLibraryStore.updateEntriesLibraries(
            context = appContext,
            ids = ids,
            addLibraryIds = addLibraries.toSet(),
            removeLibraryIds = removeLibraries.toSet(),
        )
        clearSelection()
    }

    fun moveSelectionToOtherLibrary() {
        val selectedIds = state.value.selection
        if (selectedIds.isEmpty()) return
        val targetLibrary = if (state.value.activeLibrary == 1) 2 else 1
        FilteredLibraryStore.moveEntriesToLibrary(appContext, selectedIds, targetLibrary)
        clearSelection()
    }

    fun assignRankToSelection(rank: Int?): RankApplyResult? {
        val selectedIds = state.value.selection.toSet()
        if (selectedIds.isEmpty()) return null

        if (rank == null) {
            FilteredLibraryStore.setEntryRanks(appContext, selectedIds, null)
            clearSelection()
            return RankApplyResult.Applied(FilteredLibraryStore.entryRanks.value)
        }

        val result = FilteredLibraryStore.applyRankWithConflictCheck(
            context = appContext,
            mangaIds = selectedIds,
            targetRank = rank,
        )
        when (result) {
            is RankApplyResult.Applied -> {
                clearSelection()
                closeDialog()
            }
            is RankApplyResult.Conflict -> {
                val snapshot = state.value
                val knownTitles = snapshot.hubLibraryManga.associate { it.id to it.manga.title }
                val unlockedSecret = snapshot.unlockedSecretSession
                val initialTitles = result.conflictingMangaIds.map { id ->
                    when {
                        !unlockedSecret && FilteredLibraryStore.isEntryInAnySecretLibrary(id) ->
                            "Hidden entry (secret library)"
                        else -> knownTitles[id] ?: "Entry #$id"
                    }
                }
                state.update {
                    it.copy(
                        dialog = Dialog.RankConflict(
                            mangaIds = selectedIds,
                            targetRank = result.targetRank,
                            conflictingMangaIds = result.conflictingMangaIds,
                            conflictingTitles = initialTitles,
                        ),
                    )
                }

                val missingIds = result.conflictingMangaIds.filter { id ->
                    id !in knownTitles && (unlockedSecret || !FilteredLibraryStore.isEntryInAnySecretLibrary(id))
                }
                if (missingIds.isNotEmpty()) {
                    viewModelScope.launch(Dispatchers.IO) {
                        val resolved = try {
                            mangaRepository.getMangasByIds(missingIds).associate { it.id to it.title }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            logcat(LogPriority.WARN, e) { "Rank conflict title lookup failed" }
                            emptyMap()
                        }
                        if (resolved.isEmpty()) return@launch
                        val mergedTitles = result.conflictingMangaIds.mapIndexed { idx, id ->
                            resolved[id] ?: initialTitles[idx]
                        }
                        state.update { current ->
                            val open = current.dialog as? Dialog.RankConflict ?: return@update current
                            if (open.mangaIds != selectedIds || open.targetRank != result.targetRank) {
                                return@update current
                            }
                            current.copy(dialog = open.copy(conflictingTitles = mergedTitles))
                        }
                    }
                }
            }
        }
        return result
    }

    fun resolveRankConflict(
        mangaIds: Set<Long>,
        targetRank: Int,
        choice: RankConflictChoice,
    ): Int {
        val result = FilteredLibraryStore.applyRankWithConflictCheck(
            context = appContext,
            mangaIds = mangaIds,
            targetRank = targetRank,
            choice = choice,
        )
        clearSelection()
        closeDialog()
        return (result as? RankApplyResult.Applied)?.shiftedCount ?: 0
    }

    fun toggleSortByRank() {
        FilteredLibraryStore.setSortByRank(appContext, !state.value.sortByRank)
    }

    fun toggleRankedOnly() {
        FilteredLibraryStore.setRankedOnly(appContext, !state.value.rankedOnly)
    }

    fun setCrossLibraryCategoryFilter(categoryId: Long?) {
        clearSelection()
        FilteredLibraryStore.setCrossLibraryCategoryId(appContext, categoryId)
    }

    fun setLibraryCategories(libraryId: Int, categoryIds: Set<Long>?) {
        FilteredLibraryStore.setLibraryCategories(appContext, libraryId, categoryIds)
    }

    fun setStatusOverrideForSelection(status: Int?) {
        val selectedIds = state.value.selection
        if (selectedIds.isEmpty()) return
        FilteredLibraryStore.setEntryStatusOverrides(appContext, selectedIds, status)
        clearSelection()
    }

    fun setStatusFilter(status: Int?) {
        clearSelection()
        FilteredLibraryStore.setStatusFilter(appContext, status)
    }

    fun setLibrarySecret(libraryId: Int, secret: Boolean) {
        FilteredLibraryStore.setLibrarySecret(appContext, libraryId, secret)
    }

    fun setSecretPin(pin: String?) {
        FilteredLibraryStore.setSecretPin(appContext, pin)
    }

    fun unlockSecretLibrariesWithPin(pin: String): Boolean {
        if (!FilteredLibraryStore.verifySecretPin(pin)) return false
        clearSelection()
        FilteredLibraryStore.unlockSecretLibraries(appContext, switchToFirstSecret = true)
        return true
    }

    fun lockSecretLibraries() {
        clearSelection()
        FilteredLibraryStore.lockSecretLibraries(appContext)
    }

    fun toggleSelection(category: Category, manga: LibraryManga) {
        // A select-all still loading would otherwise add this entry back when it lands.
        selectAllJob?.cancel()
        state.update { state ->
            val newSelection = state.selection.mutate { set ->
                if (!set.remove(manga.id)) set.add(manga.id)
            }
            lastSelectionCategory = category.id.takeIf { newSelection.isNotEmpty() }
            state.copy(
                selection = newSelection,
                pagedSelection = state.pagedSelection.withPaged(newSelection, listOf(manga)),
            )
        }
    }

    /**
     * Selects all mangas between and including the given manga and the last pressed manga from the
     * same category as the given manga
     */
    fun toggleRangeSelection(category: Category, manga: LibraryManga, loaded: List<LibraryManga>? = null) {
        selectAllJob?.cancel()
        // The paged snapshot may not hold the earlier pick any more; the range then comes from the whole plan.
        val anchor = state.value.selection.lastOrNull()
        val plan = state.value.pagedPlans[category.id]
        if (paging != null && loaded != null && plan != null && anchor != null &&
            lastSelectionCategory == category.id && loaded.none { it.id == anchor }
        ) {
            selectRangeFromPlan(category, plan, anchor, manga)
            return
        }
        state.update { state ->
            val newSelection = state.selection.mutate { list ->
                val lastSelected = list.lastOrNull()
                if (lastSelectionCategory != category.id) {
                    list.add(manga.id)
                    return@mutate
                }

                val items = loaded?.fastMap { it.id } ?: state.getItemsForCategoryId(category.id).fastMap { it.id }
                val lastMangaIndex = items.indexOf(lastSelected)
                val curMangaIndex = items.indexOf(manga.id)

                val selectionRange = when {
                    lastMangaIndex < 0 || curMangaIndex < 0 -> {
                        list.add(manga.id)
                        return@mutate
                    }
                    lastMangaIndex < curMangaIndex -> lastMangaIndex..curMangaIndex
                    curMangaIndex < lastMangaIndex -> curMangaIndex..lastMangaIndex
                    // We shouldn't reach this point
                    else -> return@mutate
                }
                selectionRange.mapNotNull { items[it] }.let(list::addAll)
            }
            lastSelectionCategory = category.id
            state.copy(
                selection = newSelection,
                pagedSelection = state.pagedSelection.withPaged(newSelection, loaded ?: listOf(manga)),
            )
        }
    }

    // No resident list in paged mode, so selected entries are kept with their ids.
    private fun Map<Long, Manga>.withPaged(selection: Set<Long>, seen: List<LibraryManga>): Map<Long, Manga> {
        if (paging == null) return this
        val result = HashMap<Long, Manga>(selection.size)
        for (id in selection) this[id]?.let { result[id] = it }
        for (item in seen) if (item.id in selection) result[item.id] = item.manga
        return result
    }

    private fun selectRangeFromPlan(category: Category, plan: LibraryPagedPlan, anchor: Long, manga: LibraryManga) {
        selectAllJob = viewModelScope.launch(Dispatchers.IO) {
            val all = loadPlanForSelection(plan) ?: return@launch
            val ids = all.map { it.id }
            val from = ids.indexOf(anchor)
            val to = ids.indexOf(manga.id)
            val job = coroutineContext[Job]
            state.update { state ->
                if (job?.isActive == false) return@update state
                val newSelection = state.selection.mutate { set ->
                    if (from < 0 || to < 0) {
                        set.add(manga.id)
                    } else {
                        set.addAll(ids.subList(minOf(from, to), maxOf(from, to) + 1))
                    }
                }
                lastSelectionCategory = category.id
                state.copy(
                    selection = newSelection,
                    // The tapped row may have left the plan before the read; it is selected with its record.
                    pagedSelection = state.pagedSelection.withPaged(newSelection, if (to < 0) all + manga else all),
                )
            }
            dropRemovedFromSelection()
        }
    }

    // Paged mode keeps its own copy of selected entries, so one removed from the library elsewhere would
    // stay selected and bulk actions would still reach it. Plan-wide selections run it again once published,
    // since an entry removed while their read was pending can land after the invalidation's check.
    private suspend fun dropRemovedFromSelection() {
        val selected = state.value.pagedSelection.keys.toList()
        if (selected.isEmpty()) return
        val removed = try {
            val favorites = mangaRepository.getMangasByIds(selected)
                .filter { it.favorite }
                .mapTo(HashSet()) { it.id }
            selected.filterNot { it in favorites }.toSet()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e) { "Paged library: selection check failed" }
            return
        }
        if (removed.isEmpty()) return
        state.update {
            it.copy(selection = it.selection - removed, pagedSelection = it.pagedSelection - removed)
        }
    }

    private fun selectAllPaged(invert: Boolean) {
        val category = state.value.activeCategory ?: return
        val plan = state.value.pagedPlans[category.id] ?: return
        selectAllJob?.cancel()
        selectAllJob = viewModelScope.launch(Dispatchers.IO) {
            val all = loadPlanForSelection(plan) ?: return@launch
            // A selection change made while this loaded cancels it; the check here covers one made
            // after the load returned.
            val job = coroutineContext[Job]
            state.update { state ->
                if (job?.isActive == false) return@update state
                val newSelection = state.selection.mutate { set ->
                    if (invert) {
                        val (toRemove, toAdd) = all.map { it.id }.partition { it in set }
                        set.removeAll(toRemove.toSet())
                        set.addAll(toAdd)
                    } else {
                        all.mapTo(set) { it.id }
                    }
                }
                state.copy(
                    selection = newSelection,
                    pagedSelection = state.pagedSelection.withPaged(newSelection, all),
                )
            }
            dropRemovedFromSelection()
        }
    }

    fun selectAll() {
        if (paging != null) {
            lastSelectionCategory = null
            selectAllPaged(invert = false)
            return
        }
        lastSelectionCategory = null
        state.update { state ->
            val newSelection = state.selection.mutate { list ->
                state.getItemsForCategoryId(state.activeCategory?.id).map { it.id }.let(list::addAll)
            }
            state.copy(selection = newSelection)
        }
    }

    fun invertSelection() {
        if (paging != null) {
            lastSelectionCategory = null
            selectAllPaged(invert = true)
            return
        }
        lastSelectionCategory = null
        state.update { state ->
            val newSelection = state.selection.mutate { list ->
                val itemIds = state.getItemsForCategoryId(state.activeCategory?.id).fastMap { it.id }
                val (toRemove, toAdd) = itemIds.partition { it in list }
                list.removeAll(toRemove)
                list.addAll(toAdd)
            }
            state.copy(selection = newSelection)
        }
    }

    /**
     * Returns the URLs of the selected manga.
     * Uses the source's getMangaUrl method to get the proper URL for each manga.
     */
    suspend fun getSelectedMangaUrls(): List<String> {
        return state.value.selectedManga.mapNotNull { manga ->
            val source = sourceManager.get(manga.source) ?: return@mapNotNull null
            try {
                source.getMangaUrlOrNull(manga.toSManga()) ?: manga.url
            } catch (_: Exception) {
                null
            }
        }
    }

    /**
     * Update selected entries by delegating to [LibraryUpdateWorker] so updates respect
     * extension rate-limits, throttling, semaphores, and show progress notifications.
     */
    fun updateSelected(
        mangaList: List<Manga>,
        fetchChapters: Boolean,
        fetchDetails: Boolean,
        ignoreSkipRecentlyUpdated: Boolean,
    ) {
        if (mangaList.isEmpty()) return
        clearSelection()

        val context = appContext
        appScope.launch {
            val started = LibraryUpdateWorker.startNow(
                context = context,
                mangaIds = mangaList.map { it.id }.toLongArray(),
                fetchChapters = fetchChapters,
                fetchDetails = fetchDetails,
                ignoreSkipRecentlyUpdated = ignoreSkipRecentlyUpdated,
            )
            if (started) {
                snackbarHostState.showSnackbar(
                    message = context.stringResource(MR.strings.batch_updating_entries, mangaList.size),
                    duration = SnackbarDuration.Short,
                )
            } else {
                snackbarHostState.showSnackbar(
                    message = context.stringResource(MR.strings.update_already_running),
                    duration = SnackbarDuration.Short,
                )
            }
        }
    }

    fun search(query: String?) {
        // Update toolbar display, don't trigger filtering
        state.update { it.copy(toolbarQuery = query) }
    }

    fun commitSearch(query: String) {
        // Commit the search, triggering filtering
        state.update { it.copy(searchQuery = query.ifBlank { null }, isQueryRunning = true) }
    }

    fun clearSearch() {
        // Clear both toolbar and committed search
        state.update { it.copy(toolbarQuery = null, searchQuery = null, isQueryRunning = true) }
    }

    fun updateActiveCategoryIndex(index: Int) {
        val newIndex = state.updateAndGet { state ->
            state.copy(activeCategoryIndex = index)
        }
            .coercedActiveCategoryIndex

        libraryPreferences.lastUsedCategory.set(newIndex)
    }

    fun openChangeCategoryDialog() {
        viewModelScope.launch(Dispatchers.IO) {
            // Create a copy of selected manga
            val mangaList = state.value.selectedManga

            // Hide the default category because it has a different behavior than the ones from db.
            // Use allTypeCategories so hidden empty categories remain assignable.
            val categories = state.value.allTypeCategories.filter { it.id != 0L }

            val perManga = mangaList.map { manga -> getCategories.await(manga.id).mapTo(HashSet()) { it.id } }
            val preselected = categories.toCommonCheckboxState({ it.id }, perManga)

            state.update { it.copy(dialog = Dialog.ChangeCategory(mangaList, preselected)) }
        }
    }

    fun openDeleteMangaDialog() {
        state.update { it.copy(dialog = Dialog.DeleteManga(state.value.selectedManga)) }
    }

    fun openUpdateSelectedDialog() {
        state.update { it.copy(dialog = Dialog.UpdateSelected(state.value.selectedManga)) }
    }

    fun closeDialog() {
        state.update { it.copy(dialog = null) }
    }

    fun openMassImportDialog() {
        state.update { it.copy(dialog = Dialog.MassImport) }
    }

    fun openExportEpubDialog() {
        val selectedNovels = state.value.selectedManga.filter { manga ->
            manga.isNovel
        }
        if (selectedNovels.isEmpty()) {
            viewModelScope.launch(Dispatchers.IO) {
                withContext(Dispatchers.Main) {
                    snackbarHostState.showSnackbar("No novels selected for export")
                }
            }
            return
        }
        state.update { it.copy(dialog = Dialog.ExportEpub(selectedNovels)) }
    }

    @Suppress("ktlint:standard:max-line-length")
    fun exportNovelsAsEpub(
        mangaList: List<Manga>,
        uri: android.net.Uri,
        options: eu.kanade.presentation.library.components.EpubExportOptions = eu.kanade.presentation.library.components.EpubExportOptions(),
    ) {
        val context = appContext

        // Start the export job with notifications
        EpubExportJob.start(
            context = context,
            mangaIds = mangaList.map { it.id },
            outputUri = uri,
            downloadedOnly = options.downloadedOnly,
            translationMode = options.translationMode,
            joinVolumes = options.joinVolumes,
            includeChapterCount = options.includeChapterCount,
            includeChapterRange = options.includeChapterRange,
            includeStatus = options.includeStatus,
            includeVolumeNumber = options.includeVolumeNumber,
            includeCustomCss = options.includeCustomCss,
            includeCustomJs = options.includeCustomJs,
        )

        viewModelScope.launch(Dispatchers.IO) {
            withContext(Dispatchers.Main) {
                snackbarHostState.showSnackbar(
                    "EPUB export started for ${mangaList.size} novels",
                    duration = SnackbarDuration.Short,
                )
            }
        }
        clearSelection()
    }

    // Legacy method kept for reference - now using EpubExportJob instead
    @Suppress("ktlint:standard:max-line-length", "unused")
    private fun exportNovelsAsEpubLegacy(
        mangaList: List<Manga>,
        uri: android.net.Uri,
        options: eu.kanade.presentation.library.components.EpubExportOptions = eu.kanade.presentation.library.components.EpubExportOptions(),
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val context = appContext

                // Create a temp directory for the batch export
                val tempDir = java.io.File(context.cacheDir, "epub_batch_export")
                tempDir.mkdirs()

                val results = mutableListOf<String>()
                var successCount = 0
                var skippedCount = 0

                for ((index, manga) in mangaList.withIndex()) {
                    withContext(Dispatchers.Main) {
                        snackbarHostState.showSnackbar(
                            "Exporting ${index + 1}/${mangaList.size}: ${manga.title}",
                            duration = SnackbarDuration.Short,
                        )
                    }

                    try {
                        val source = sourceManager.get(manga.source)
                        if (source == null || !source.isNovelSource()) {
                            results.add("${manga.title}: Not a novel source")
                            continue
                        }

                        // The selected library Manga omits author/description (not kept resident);
                        // fetch the full record so the EPUB metadata is complete.
                        val exportManga = getManga.await(manga.id) ?: manga

                        val chapters = getChaptersByMangaId.await(manga.id)
                            .sortedBy { it.chapterNumber }

                        if (chapters.isEmpty()) {
                            results.add("${manga.title}: No chapters found")
                            continue
                        }

                        val epubChapters = mutableListOf<mihon.core.archive.EpubWriter.Chapter>()
                        var hasDownloads = false
                        var firstChapterNum = Double.MAX_VALUE
                        var lastChapterNum = Double.MIN_VALUE

                        val exportSourceName = sourceManager.getOrStub(manga.source).toString()

                        // Resolve every chapter's translations in a single novel scan instead of one
                        // directory scan per chapter (O(chapters) SAF walks on large novels).
                        val translationsByChapterId =
                            if (options.translationMode !=
                                tachiyomi.domain.translation.model.TranslationMode.ORIGINAL
                            ) {
                                try {
                                    translatedChapterRepository.getAllTranslationsForNovel(
                                        exportSourceName,
                                        manga.title,
                                        chapters.map {
                                            tachiyomi.domain.translation.model.ChapterRef(it.id, it.name, it.url)
                                        },
                                    )
                                } catch (e: Exception) {
                                    logcat(LogPriority.WARN, e) {
                                        "Failed to get translations for novel: ${manga.title}"
                                    }
                                    emptyMap()
                                }
                            } else {
                                emptyMap()
                            }

                        for ((chapterIndex, chapter) in chapters.withIndex()) {
                            // Check if chapter is downloaded first
                            val isDownloaded = downloadManager.isChapterDownloaded(
                                chapter.name,
                                chapter.scanlator,
                                chapter.url,
                                manga.title,
                                manga.source,
                            )

                            val chapterTranslations = translationsByChapterId[chapter.id].orEmpty()
                            val hasTranslation = chapterTranslations.isNotEmpty()

                            if (isDownloaded) hasDownloads = true

                            // Skip undownloaded chapters if downloadedOnly is true
                            if (options.downloadedOnly && !isDownloaded && !hasTranslation) {
                                continue
                            }

                            // Try to get translated content first if translation mode needs it
                            var content: String? = null
                            if (hasTranslation) {
                                content = chapterTranslations.firstOrNull()?.translatedContent
                            }

                            // Fall back to original content if no translation or not preferred
                            if (content == null && isDownloaded) {
                                // Get from disk
                                @Suppress("ktlint:standard:max-line-length")
                                try {
                                    val chapterDir = downloadProvider.findChapterDir(
                                        chapter.name,
                                        chapter.scanlator,
                                        chapter.url,
                                        manga.title,
                                        source,
                                    )

                                    if (chapterDir != null) {
                                        val htmlFiles = chapterDir.listFiles()?.filter {
                                            it.isFile && it.name?.endsWith(".html") == true
                                        }?.sortedBy { it.name } ?: emptyList()

                                        if (htmlFiles.isNotEmpty()) {
                                            val sb = StringBuilder()
                                            htmlFiles.forEachIndexed { i, file ->
                                                @Suppress("ktlint:standard:max-line-length")
                                                val fileContent =
                                                    context.contentResolver.openInputStream(file.uri)?.use {
                                                        it.bufferedReader().readText()
                                                    } ?: ""
                                                sb.append(fileContent)
                                                if (i < htmlFiles.size - 1) {
                                                    sb.append("\n\n")
                                                }
                                            }
                                            content = sb.toString()
                                        }
                                    }
                                } catch (e: Exception) {
                                    logcat(LogPriority.ERROR, e) {
                                        "Failed to read downloaded chapter: ${chapter.name}"
                                    }
                                }
                            }

                            // Fetch from source if still no content
                            if (content == null && !options.downloadedOnly) {
                                @Suppress("ktlint:standard:max-line-length")
                                try {
                                    if (source is HttpSource) {
                                        val pages = source.getPageList(chapter.toSChapter())
                                        if (pages.isNotEmpty()) {
                                            val page = pages.first()
                                            val pageText = if (page.text != null) {
                                                page.text
                                            } else if (page.imageUrl != null) {
                                                // For text-based novels, imageUrl may contain the actual text
                                                page.imageUrl
                                            } else {
                                                "<p>No content available</p>"
                                            }
                                            content = pageText ?: "<p>No content available</p>"
                                        } else {
                                            content = "<p>No pages found</p>"
                                        }
                                    }
                                } catch (e: Exception) {
                                    logcat(LogPriority.WARN, e) {
                                        "Failed to fetch chapter from source: ${chapter.name}"
                                    }
                                }
                            }

                            if (content != null) {
                                // Track chapter numbers for filename
                                val chNum = chapter.chapterNumber
                                if (chNum < firstChapterNum) firstChapterNum = chNum
                                if (chNum > lastChapterNum) lastChapterNum = chNum

                                epubChapters.add(
                                    mihon.core.archive.EpubWriter.Chapter(
                                        title = chapter.name,
                                        content = content,
                                        order = chapterIndex,
                                    ),
                                )
                            }
                        }

                        // Skip novels without any exported chapters
                        if (epubChapters.isEmpty()) {
                            if (options.downloadedOnly) {
                                results.add("${manga.title}: Skipped (no downloads)")
                                skippedCount++
                            } else {
                                results.add("${manga.title}: No chapters could be exported")
                            }
                            continue
                        }

                        // Get cover image
                        val coverImage = try {
                            exportManga.thumbnailUrl?.let { url ->
                                val request = okhttp3.Request.Builder().url(url).build()
                                networkHelper.client.newCall(request).execute().use { it.body.bytes() }
                            }
                        } catch (e: Exception) {
                            null
                        }

                        // Create EPUB metadata
                        val metadata = mihon.core.archive.EpubWriter.Metadata(
                            title = exportManga.title,
                            author = exportManga.author,
                            description = exportManga.description,
                            language = "en",
                            genres = exportManga.genre ?: emptyList(),
                            publisher = source.name,
                        )

                        // Build filename with options
                        val filenameBuilder = StringBuilder(sanitizeFilename(manga.title))
                        if (options.includeChapterCount) {
                            filenameBuilder.append(" [${epubChapters.size}ch]")
                        }
                        if (options.includeChapterRange && firstChapterNum != Double.MAX_VALUE) {
                            val firstCh = if (firstChapterNum == firstChapterNum.toLong().toDouble()) {
                                firstChapterNum.toLong().toString()
                            } else {
                                firstChapterNum.toString()
                            }
                            val lastCh = if (lastChapterNum == lastChapterNum.toLong().toDouble()) {
                                lastChapterNum.toLong().toString()
                            } else {
                                lastChapterNum.toString()
                            }
                            if (firstCh != lastCh) {
                                filenameBuilder.append(" [ch$firstCh-$lastCh]")
                            } else {
                                filenameBuilder.append(" [ch$firstCh]")
                            }
                        }
                        if (options.includeStatus) {
                            val statusStr = when (manga.status) {
                                SManga.ONGOING.toLong() -> "Ongoing"
                                SManga.COMPLETED.toLong() -> "Completed"
                                SManga.LICENSED.toLong() -> "Licensed"
                                SManga.PUBLISHING_FINISHED.toLong() -> "Finished"
                                SManga.CANCELLED.toLong() -> "Cancelled"
                                SManga.ON_HIATUS.toLong() -> "Hiatus"
                                else -> null
                            }
                            statusStr?.let { filenameBuilder.append(" [$it]") }
                        }
                        filenameBuilder.append(".epub")

                        // Write to temp file
                        val filename = filenameBuilder.toString()
                        val tempFile = java.io.File(tempDir, filename)
                        tempFile.outputStream().use { outputStream ->
                            mihon.core.archive.EpubWriter().write(
                                outputStream = outputStream,
                                metadata = metadata,
                                chapters = epubChapters,
                                coverImage = coverImage,
                            )
                        }

                        results.add("${manga.title}: Exported ${epubChapters.size} chapters")
                        successCount++
                    } catch (e: Exception) {
                        logcat(LogPriority.ERROR, e) { "Failed to export ${manga.title}" }
                        results.add("${manga.title}: Error - ${e.message}")
                    }
                }

                // Create a ZIP of all EPUBs if multiple
                if (mangaList.size > 1) {
                    context.contentResolver.openOutputStream(uri)?.use { outputStream ->
                        java.util.zip.ZipOutputStream(outputStream).use { zipOut ->
                            tempDir.listFiles()?.forEach { file ->
                                if (file.isFile && file.name.endsWith(".epub")) {
                                    val entry = java.util.zip.ZipEntry(file.name)
                                    zipOut.putNextEntry(entry)
                                    file.inputStream().use { input ->
                                        input.copyTo(zipOut)
                                    }
                                    zipOut.closeEntry()
                                }
                            }
                        }
                    }
                } else if (tempDir.listFiles()?.isNotEmpty() == true) {
                    // Single file, just copy
                    val singleFile = tempDir.listFiles()!!.first()
                    context.contentResolver.openOutputStream(uri)?.use { outputStream ->
                        singleFile.inputStream().use { input ->
                            input.copyTo(outputStream)
                        }
                    }
                }

                // Cleanup temp dir
                tempDir.deleteRecursively()

                withContext(Dispatchers.Main) {
                    val message = buildString {
                        append("Exported $successCount/${mangaList.size} novels")
                        if (skippedCount > 0) append(" ($skippedCount skipped)")
                    }
                    snackbarHostState.showSnackbar(message)
                }
            } catch (e: Exception) {
                logcat(LogPriority.ERROR, e) { "Batch EPUB export failed" }
                withContext(Dispatchers.Main) {
                    snackbarHostState.showSnackbar("Export failed: ${e.message}")
                }
            }
        }
        clearSelection()
    }

    private fun sanitizeFilename(name: String): String {
        return name.replace(Regex("[\\\\/:*?\"<>|]"), "_").take(200)
    }

    fun reloadLibraryFromDB() {
        viewModelScope.launch(Dispatchers.IO) {
            logcat { "LibraryViewModel: User requested library reload" }
            val library = getLibraryManga.refreshForced()
            logcat { "LibraryViewModel: Library reloaded with ${library.size} items" }
        }
    }

    /**
     * Find potential duplicate manga in the library based on title similarity.
     * Uses Levenshtein distance for fuzzy matching.
     */
    fun findDuplicates(): List<DuplicateGroup> {
        val favorites = state.value.libraryData.favorites
        if (favorites.size < 2) return emptyList()

        val duplicateGroups = mutableListOf<DuplicateGroup>()
        val processed = mutableSetOf<Long>()

        for (i in favorites.indices) {
            if (favorites[i].id in processed) continue

            val currentItem = favorites[i]
            val currentTitle = normalizeTitle(currentItem.libraryManga.manga.title)
            val group = mutableListOf(currentItem)

            for (j in i + 1 until favorites.size) {
                if (favorites[j].id in processed) continue

                val otherItem = favorites[j]
                val otherTitle = normalizeTitle(otherItem.libraryManga.manga.title)

                if (isSimilar(currentTitle, otherTitle)) {
                    group.add(otherItem)
                    processed.add(favorites[j].id)
                }
            }

            if (group.size > 1) {
                duplicateGroups.add(DuplicateGroup(group.toList()))
                processed.add(favorites[i].id)
            }
        }

        return duplicateGroups
    }

    private fun normalizeTitle(title: String): String {
        return title.lowercase()
            .replace(Regex("""[\[\(].*?[\]\)]"""), "") // Remove content in brackets/parentheses
            .replace(Regex("""[^a-z0-9\s]"""), "") // Remove non-alphanumeric except spaces
            .replace(Regex("""\s+"""), " ") // Normalize whitespace
            .trim()
    }

    private fun isSimilar(title1: String, title2: String): Boolean {
        // Exact match after normalization
        if (title1 == title2) return true

        // Check if one contains the other
        if (title1.contains(title2) || title2.contains(title1)) return true

        // Use Levenshtein distance for fuzzy matching
        val maxLen = maxOf(title1.length, title2.length)
        if (maxLen == 0) return true
        val distance = levenshteinDistance(title1, title2)
        val similarity = 1.0 - (distance.toDouble() / maxLen)
        return similarity >= 0.8 // 80% similarity threshold
    }

    private fun levenshteinDistance(s1: String, s2: String): Int {
        val dp = Array(s1.length + 1) { IntArray(s2.length + 1) }
        for (i in 0..s1.length) dp[i][0] = i
        for (j in 0..s2.length) dp[0][j] = j
        for (i in 1..s1.length) {
            for (j in 1..s2.length) {
                val cost = if (s1[i - 1] == s2[j - 1]) 0 else 1
                dp[i][j] = minOf(
                    dp[i - 1][j] + 1,
                    dp[i][j - 1] + 1,
                    dp[i - 1][j - 1] + cost,
                )
            }
        }
        return dp[s1.length][s2.length]
    }

    @Immutable
    data class CustomLibrary(
        val id: Int,
        val name: String,
        val isSecret: Boolean = false,
    )

    data class DuplicateGroup(val items: List<LibraryItem>)

    sealed interface Dialog {
        data class ChangeLibrary(
            val manga: List<Manga>,
            val initialSelection: List<CheckboxState<CustomLibrary>>,
        ) : Dialog
        data object SettingsSheet : Dialog
        data object MassImport : Dialog
        data object ImportEpub : Dialog
        data class ExportEpub(val manga: List<Manga>) : Dialog
        data class DuplicateDetection(val duplicates: List<DuplicateGroup>) : Dialog
        data class UpdateSelected(val manga: List<Manga>) : Dialog
        data class ChangeCategory(
            val manga: List<Manga>,
            val initialSelection: List<CheckboxState<Category>>,
        ) : Dialog

        data class DeleteManga(val manga: List<Manga>) : Dialog
        data class MarkReadConfirmation(val read: Boolean) : Dialog
        data class CategoryAction(val category: Category) : Dialog
        data class RankConflict(
            val mangaIds: Set<Long>,
            val targetRank: Int,
            val conflictingMangaIds: List<Long>,
            val conflictingTitles: List<String>,
        ) : Dialog
    }

    @Immutable
    private data class DisplayPreferences(
        val downloadBadge: Boolean,
        val unreadBadge: Boolean,
        val localBadge: Boolean,
        val languageBadge: Boolean,
    )

    @Immutable
    private data class ItemPreferences(
        val downloadBadge: Boolean,
        val unreadBadge: Boolean,
        val localBadge: Boolean,
        val languageBadge: Boolean,
        val skipOutsideReleasePeriod: Boolean,

        val globalFilterDownloaded: Boolean,
        val filterDownloaded: TriState,
        val filterUnread: TriState,
        val filterStarted: TriState,
        val filterBookmarked: TriState,
        val filterCompleted: TriState,
        val filterIntervalCustom: TriState,
        val excludedExtensions: Set<String>,
        val filterNovel: TriState,
        val includedTags: Set<String>,
        val excludedTags: Set<String>,
        val filterNoTags: TriState,
        val tagIncludeModeAnd: Boolean,
        val tagExcludeModeAnd: Boolean,
        val tagCaseSensitive: Boolean,
        val filterChapterCount: TriState = TriState.DISABLED,
        val filterChapterCountThreshold: Int = 10,
        val chapterCountCacheVersion: Long = 0L,
        val activeLibrary: Int = 1,
        val excludedFromDefaultLibraryIds: Set<Long> = emptySet(),
        val customLibraryEntries: Map<Int, Set<Long>> = emptyMap(),
        val sortByRank: Boolean = true,
        val rankedOnly: Boolean = false,
        val entryRanks: Map<Long, Int> = emptyMap(),
        val crossLibraryCategoryId: Long? = null,
        val entryStatusOverrides: Map<Long, Int> = emptyMap(),
        val statusFilter: Int? = null,
        val unlockedSecretSession: Boolean = false,
        val secretLibraryIds: Set<Int> = emptySet(),
        val libraryCategoryIds: Map<Int, Set<Long>> = emptyMap(),
    ) {
        val downloadedFilter: TriState
            get() = if (globalFilterDownloaded) TriState.ENABLED_IS else filterDownloaded
    }

    /**
     * Configuration for library search.
     */
    private data class SearchConfig(
        val spec: LibrarySearchSpec?,
        val chapterMatchIds: Set<Long>,
        val metadataMatchIds: MetadataMatchIds,
        // Gates in-memory tag/genre matching in default search, matching the "descriptions and
        // tags" content checkbox (description is already gated DB-side via metadataMatchIds).
        val searchContent: Boolean,
    )

    /** DB-resolved match id-sets for fields not held in the in-memory library list. */
    data class MetadataMatchIds(
        val author: Set<Long> = emptySet(),
        val artist: Set<Long> = emptySet(),
        val description: Set<Long> = emptySet(),
        val altTitle: Set<Long> = emptySet(),
    )

    @Immutable
    data class LibraryData(
        val isInitialized: Boolean = false,
        val showSystemCategory: Boolean = false,
        val categories: List<Category> = emptyList(),
        val favorites: List<LibraryItem> = emptyList(),
        val tracksMap: Map</* Manga */ Long, List<Track>> = emptyMap(),
        val loggedInTrackerIds: Set<Long> = emptySet(),
        val sortByRank: Boolean = true,
        val entryRanks: Map<Long, Int> = emptyMap(),
        val explicitAllowedCategoryIds: Set<Long>? = null,
        val crossLibraryCategoryId: Long? = null,
    ) {
        val favoritesById: Map<Long, LibraryItem> by lazy {
            HashMap<Long, LibraryItem>(favorites.size * 2).also { map ->
                for (item in favorites) map[item.id] = item
            }
        }
    }

    @Immutable
    data class State(
        val isInitialized: Boolean = false,
        val activeLibrary: Int = 1,
        val libraries: List<CustomLibrary> = listOf(
            CustomLibrary(1, "Library 1"),
            CustomLibrary(2, "Library 2"),
        ),
        val library1Name: String = "Library 1",
        val library2Name: String = "Library 2",
        val sortByRank: Boolean = true,
        val rankedOnly: Boolean = false,
        val entryRanks: Map<Long, Int> = emptyMap(),
        val libraryCategoryIds: Map<Int, Set<Long>> = emptyMap(),
        val crossLibraryCategoryId: Long? = null,
        val entryStatusOverrides: Map<Long, Int> = emptyMap(),
        val statusFilter: Int? = null,
        val unlockedSecretSession: Boolean = false,
        val hasSecretPin: Boolean = false,
        val allTypeCategories: List<Category> = emptyList(),
        val hubLibraryManga: List<LibraryManga> = emptyList(),
        val isLoading: Boolean = true,
        val isQueryRunning: Boolean = false,
        val toolbarQuery: String? = null, // What's shown in the search box
        val searchQuery: String? = null, // Committed search (triggers filtering)
        val selection: Set</* Manga */ Long> = setOf(),
        val hasActiveFilters: Boolean = false,
        val showCategoryTabs: Boolean = false,
        val showMangaCount: Boolean = false,
        val showMangaContinueButton: Boolean = false,
        val dialog: Dialog? = null,
        val libraryData: LibraryData = LibraryData(),
        val pagedPlans: Map<Long, LibraryPagedPlan> = emptyMap(),
        val pagedTotal: Long? = null,
        val pagedCounts: Map<Long, Long> = emptyMap(),
        val pagedWholeCount: Long? = null,
        val pagedSelection: Map<Long, Manga> = emptyMap(),
        val pagedBadgeVersion: Int = 0,
        val pagedBuildingIndexes: Boolean = false,
        private val activeCategoryIndex: Int = 0,
        private val groupedFavorites: Map<Category, List</* LibraryItem */ Long>> = emptyMap(),
    ) {
        val displayedCategories: List<Category> = groupedFavorites.keys.toList()

        val coercedActiveCategoryIndex = activeCategoryIndex.coerceIn(
            minimumValue = 0,
            maximumValue = displayedCategories.lastIndex.coerceAtLeast(0),
        )

        val activeCategory: Category? = displayedCategories.getOrNull(coercedActiveCategoryIndex)

        val isLibraryEmpty = pagedTotal?.let { it == 0L } ?: libraryData.favorites.isEmpty()

        val selectionMode = selection.isNotEmpty()

        val targetLibraryName: String
            get() = if (activeLibrary == 1) library2Name else library1Name

        val selectedCommonRank: Int?
            get() {
                if (selection.isEmpty()) return null
                val ranks = selection.map { entryRanks[it] }.distinct()
                return if (ranks.size == 1) ranks.first() else null
            }

        val hasAnySelectedRank: Boolean
            get() = selection.any { it in entryRanks }

        val visibleLibraries: List<CustomLibrary>
            get() = if (unlockedSecretSession) libraries else libraries.filterNot { it.isSecret }

        val hasSecretLibrary: Boolean
            get() = libraries.any { it.isSecret }

        val selectedCommonStatusOverride: Int?
            get() {
                if (selection.isEmpty()) return null
                val statuses = selection.map { entryStatusOverrides[it] }.distinct()
                return if (statuses.size == 1) statuses.first() else null
            }

        val hasAnySelectedStatusOverride: Boolean
            get() = selection.any { it in entryStatusOverrides }

        val selectedManga by lazy {
            selection.mapNotNull { libraryData.favoritesById[it]?.libraryManga?.manga ?: pagedSelection[it] }
        }

        fun getItemsForCategoryId(categoryId: Long?): List<LibraryItem> {
            if (categoryId == null) return emptyList()
            val category = displayedCategories.find { it.id == categoryId } ?: return emptyList()
            return getItemsForCategory(category)
        }

        fun getItemsForCategory(category: Category): List<LibraryItem> {
            return groupedFavorites[category].orEmpty().mapNotNull { libraryData.favoritesById[it] }
        }

        fun getItemCountForCategory(category: Category): Int? {
            if (!showMangaCount && searchQuery.isNullOrEmpty()) return null
            if (pagedTotal != null) return pagedCounts[category.id]?.toInt()
            return groupedFavorites[category]?.size
        }

        fun getToolbarTitle(
            defaultTitle: String,
            defaultCategoryTitle: String,
            page: Int,
        ): LibraryToolbarTitle {
            val category = displayedCategories.getOrNull(page) ?: return LibraryToolbarTitle(defaultTitle)
            val categoryName = category.let {
                if (it.isSystemCategory) defaultCategoryTitle else it.name
            }
            val title = if (showCategoryTabs) defaultTitle else categoryName
            val count = when {
                !showMangaCount -> null
                !showCategoryTabs -> getItemCountForCategory(category)
                pagedTotal != null -> pagedWholeCount?.toInt()
                else -> libraryData.favorites.size
            }
            return LibraryToolbarTitle(title, count)
        }
    }
}

internal fun statusLabel(status: Int): String = when (status) {
    SManga.ONGOING -> "Ongoing"
    SManga.COMPLETED -> "Completed"
    SManga.LICENSED -> "Licensed"
    SManga.PUBLISHING_FINISHED -> "Publishing Finished"
    SManga.CANCELLED -> "Cancelled"
    SManga.ON_HIATUS -> "On Hiatus"
    else -> "Unknown"
}

internal object FilteredLibraryStore {
    const val BACKUP_PREF_KEY = "tsundoku_filtered_libraries_backup_v1"

    private const val PREFS_NAME = "tsundoku_filtered_libraries"
    private const val KEY_ACTIVE_LIBRARY = "active_library"
    private const val KEY_SECONDARY_IDS = "secondary_library_ids"
    private const val KEY_LIBRARY_1_NAME = "library_1_name"
    private const val KEY_LIBRARY_2_NAME = "library_2_name"
    private const val KEY_LIBRARIES_JSON = "libraries_json"
    private const val KEY_NEXT_LIBRARY_ID = "next_library_id"
    private const val KEY_EXCLUDED_DEFAULT_IDS = "excluded_default_ids"
    private const val KEY_CUSTOM_ENTRIES_PREFIX = "library_entries_"
    private const val KEY_LIBRARY_CATS_PREFIX = "library_cats_"
    private const val KEY_CROSS_LIB_CATEGORY = "cross_lib_category"
    private const val KEY_ENTRY_RANKS = "entry_ranks"
    private const val KEY_SORT_BY_RANK = "sort_by_rank"
    private const val KEY_RANKED_ONLY = "ranked_only"
    private const val KEY_ENTRY_STATUS_OVERRIDES = "entry_status_overrides"
    private const val KEY_STATUS_FILTER = "status_filter"
    private const val KEY_SECRET_PIN_HASH = "secret_pin_hash"
    private const val MAX_NAME_LENGTH = 24

    @Volatile
    private var initialized = false

    val activeLibrary = MutableStateFlow(1)
    val libraries = MutableStateFlow(
        listOf(
            LibraryViewModel.CustomLibrary(1, "Library 1"),
            LibraryViewModel.CustomLibrary(2, "Library 2"),
        ),
    )
    val excludedFromDefaultIds = MutableStateFlow<Set<Long>>(emptySet())
    val customLibraryEntries = MutableStateFlow<Map<Int, Set<Long>>>(emptyMap())
    val libraryCategoryIds = MutableStateFlow<Map<Int, Set<Long>>>(emptyMap())
    val crossLibraryCategoryId = MutableStateFlow<Long?>(null)
    val entryRanks = MutableStateFlow<Map<Long, Int>>(emptyMap())
    val sortByRank = MutableStateFlow(true)
    val rankedOnly = MutableStateFlow(false)
    val entryStatusOverrides = MutableStateFlow<Map<Long, Int>>(emptyMap())
    val statusFilter = MutableStateFlow<Int?>(null)
    val secretPinHash = MutableStateFlow<String?>(null)
    val unlockedSecretSession = MutableStateFlow(false)
    val membershipVersion = MutableStateFlow(0L)

    private fun bumpMembershipVersion() {
        membershipVersion.value = membershipVersion.value + 1L
    }

    private fun sha256Hex(input: String): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun ensureLoaded(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

            val loadedLibs = prefs.getString(KEY_LIBRARIES_JSON, null)?.let { raw ->
                runCatching {
                    val arr = org.json.JSONArray(raw)
                    buildList {
                        for (i in 0 until arr.length()) {
                            val obj = arr.getJSONObject(i)
                            val id = obj.getInt("id")
                            add(
                                LibraryViewModel.CustomLibrary(
                                    id = id,
                                    name = obj.getString("name"),
                                    isSecret = if (id == 1) false else obj.optBoolean("isSecret", false),
                                ),
                            )
                        }
                    }
                }.getOrNull()
            }?.takeIf { it.isNotEmpty() } ?: run {
                val name1 = prefs.getString(KEY_LIBRARY_1_NAME, null)?.trim()?.ifEmpty { null } ?: "Library 1"
                val name2 = prefs.getString(KEY_LIBRARY_2_NAME, null)?.trim()?.ifEmpty { null } ?: "Library 2"
                val migrated = listOf(
                    LibraryViewModel.CustomLibrary(1, name1, false),
                    LibraryViewModel.CustomLibrary(2, name2, false),
                )
                val legacySecondary = prefs.getStringSet(KEY_SECONDARY_IDS, emptySet())
                    .orEmpty()
                    .mapNotNullTo(HashSet()) { it.toLongOrNull() }
                if (legacySecondary.isNotEmpty()) {
                    val serialized = legacySecondary.mapTo(HashSet()) { it.toString() }
                    prefs.edit()
                        .putStringSet("${KEY_CUSTOM_ENTRIES_PREFIX}2", serialized)
                        .putStringSet(KEY_EXCLUDED_DEFAULT_IDS, serialized)
                        .apply()
                }
                saveLibrariesList(prefs, migrated)
                migrated
            }

            libraries.value = loadedLibs
            val savedActive = prefs.getInt(KEY_ACTIVE_LIBRARY, 1)
            val activeObj = loadedLibs.firstOrNull { it.id == savedActive }
            // Never launch directly into a locked secret library on cold start
            activeLibrary.value = if (activeObj != null && (!activeObj.isSecret || unlockedSecretSession.value)) {
                savedActive
            } else {
                1
            }

            excludedFromDefaultIds.value = prefs.getStringSet(KEY_EXCLUDED_DEFAULT_IDS, emptySet())
                .orEmpty()
                .mapNotNullTo(HashSet()) { it.toLongOrNull() }

            val entriesMap = HashMap<Int, Set<Long>>()
            for (lib in loadedLibs) {
                if (lib.id == 1) continue
                entriesMap[lib.id] = prefs.getStringSet("$KEY_CUSTOM_ENTRIES_PREFIX${lib.id}", emptySet())
                    .orEmpty()
                    .mapNotNullTo(HashSet()) { it.toLongOrNull() }
            }
            customLibraryEntries.value = entriesMap

            val catsMap = HashMap<Int, Set<Long>>()
            for (lib in loadedLibs) {
                val catKey = "$KEY_LIBRARY_CATS_PREFIX${lib.id}"
                if (prefs.contains(catKey)) {
                    catsMap[lib.id] = prefs.getStringSet(catKey, emptySet())
                        .orEmpty()
                        .mapNotNullTo(HashSet()) { it.toLongOrNull() }
                }
            }
            libraryCategoryIds.value = catsMap

            val savedCrossCat = prefs.getLong(KEY_CROSS_LIB_CATEGORY, -1L)
            crossLibraryCategoryId.value = savedCrossCat.takeIf { it >= 0L }

            entryRanks.value = prefs.getStringSet(KEY_ENTRY_RANKS, emptySet())
                .orEmpty()
                .mapNotNull { entry ->
                    val parts = entry.split(':')
                    if (parts.size != 2) return@mapNotNull null
                    val id = parts[0].toLongOrNull() ?: return@mapNotNull null
                    val rank = parts[1].toIntOrNull() ?: return@mapNotNull null
                    id to rank
                }
                .toMap()
            sortByRank.value = prefs.getBoolean(KEY_SORT_BY_RANK, true)
            rankedOnly.value = prefs.getBoolean(KEY_RANKED_ONLY, false)

            entryStatusOverrides.value = prefs.getStringSet(KEY_ENTRY_STATUS_OVERRIDES, emptySet())
                .orEmpty()
                .mapNotNull { entry ->
                    val parts = entry.split(':')
                    if (parts.size != 2) return@mapNotNull null
                    val id = parts[0].toLongOrNull() ?: return@mapNotNull null
                    val status = parts[1].toIntOrNull() ?: return@mapNotNull null
                    id to status
                }
                .toMap()
            val savedStatusFilter = prefs.getInt(KEY_STATUS_FILTER, -1)
            statusFilter.value = savedStatusFilter.takeIf { it >= 0 }
            secretPinHash.value = prefs.getString(KEY_SECRET_PIN_HASH, null)?.takeIf { it.isNotBlank() }

            initialized = true
            bumpMembershipVersion()
        }
    }

    private fun saveLibrariesList(prefs: android.content.SharedPreferences, list: List<LibraryViewModel.CustomLibrary>) {
        val arr = org.json.JSONArray()
        list.forEach { lib ->
            arr.put(
                org.json.JSONObject()
                    .put("id", lib.id)
                    .put("name", lib.name)
                    .put("isSecret", if (lib.id == 1) false else lib.isSecret),
            )
        }
        prefs.edit().putString(KEY_LIBRARIES_JSON, arr.toString()).apply()
    }

    fun isEntryInAnySecretLibrary(mangaId: Long): Boolean {
        val entries = customLibraryEntries.value
        return libraries.value.any { lib -> lib.isSecret && mangaId in entries[lib.id].orEmpty() }
    }

    fun isEntryInLibrary(
        mangaId: Long,
        libraryId: Int,
        includeLockedSecret: Boolean = unlockedSecretSession.value,
    ): Boolean {
        val target = libraries.value.firstOrNull { it.id == libraryId }
        if (target?.isSecret == true) {
            if (!includeLockedSecret) return false
            return mangaId in customLibraryEntries.value[libraryId].orEmpty()
        }
        if (!includeLockedSecret && isEntryInAnySecretLibrary(mangaId)) {
            return false
        }
        return if (libraryId == 1) {
            mangaId !in excludedFromDefaultIds.value
        } else {
            mangaId in customLibraryEntries.value[libraryId].orEmpty()
        }
    }

    fun isEntryInActiveLibrary(mangaId: Long): Boolean {
        return isEntryInLibrary(mangaId, activeLibrary.value)
    }

    fun getEffectiveStatus(mangaId: Long, websiteStatus: Long): Int {
        return entryStatusOverrides.value[mangaId] ?: websiteStatus.toInt()
    }

    fun setActiveLibrary(context: Context, libraryId: Int) {
        val targetLib = libraries.value.firstOrNull { it.id == libraryId }
        val target = if (targetLib != null && (!targetLib.isSecret || unlockedSecretSession.value)) {
            libraryId
        } else {
            1
        }
        activeLibrary.value = target
        bumpMembershipVersion()
        // Never persist a secret library as startup activeLibrary
        val persisted = if (targetLib?.isSecret == true) 1 else target
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_ACTIVE_LIBRARY, persisted)
            .apply()
    }

    fun addLibrary(context: Context, rawName: String): Int {
        synchronized(this) {
            ensureLoaded(context)
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val maxExisting = libraries.value.maxOfOrNull { it.id } ?: 2
            val newId = maxOf(prefs.getInt(KEY_NEXT_LIBRARY_ID, maxExisting + 1), maxExisting + 1)
            val cleaned = rawName.trim().take(MAX_NAME_LENGTH).ifEmpty { "Library $newId" }
            val updated = libraries.value + LibraryViewModel.CustomLibrary(newId, cleaned, false)
            libraries.value = updated
            customLibraryEntries.value = customLibraryEntries.value + (newId to emptySet())
            saveLibrariesList(prefs, updated)
            prefs.edit().putInt(KEY_NEXT_LIBRARY_ID, newId + 1).apply()
            bumpMembershipVersion()
            return newId
        }
    }

    fun renameLibrary(context: Context, libraryId: Int, rawName: String) {
        synchronized(this) {
            ensureLoaded(context)
            val cleaned = rawName.trim().take(MAX_NAME_LENGTH).ifEmpty { "Library $libraryId" }
            val updated = libraries.value.map {
                if (it.id == libraryId) it.copy(name = cleaned) else it
            }
            libraries.value = updated
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            saveLibrariesList(prefs, updated)
        }
    }

    fun deleteLibrary(context: Context, libraryId: Int) {
        if (libraryId == 1) return
        synchronized(this) {
            ensureLoaded(context)
            val updated = libraries.value.filterNot { it.id == libraryId }
            libraries.value = updated
            customLibraryEntries.value = customLibraryEntries.value - libraryId
            libraryCategoryIds.value = libraryCategoryIds.value - libraryId
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            saveLibrariesList(prefs, updated)
            prefs.edit()
                .remove("$KEY_CUSTOM_ENTRIES_PREFIX$libraryId")
                .remove("$KEY_LIBRARY_CATS_PREFIX$libraryId")
                .apply()
            if (activeLibrary.value == libraryId) {
                setActiveLibrary(context, 1)
            } else {
                bumpMembershipVersion()
            }
        }
    }

    fun setLibrarySecret(context: Context, libraryId: Int, secret: Boolean) {
        if (libraryId == 1) return
        synchronized(this) {
            ensureLoaded(context)
            val updated = libraries.value.map {
                if (it.id == libraryId) it.copy(isSecret = secret) else it
            }
            libraries.value = updated
            if (secret) {
                // Keep secret session unlocked right after marking secret so user can finish organizing
                unlockedSecretSession.value = true
            }
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            saveLibrariesList(prefs, updated)
            bumpMembershipVersion()
        }
    }

    fun setSecretPin(context: Context, pin: String?) {
        synchronized(this) {
            ensureLoaded(context)
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val cleaned = pin?.trim().orEmpty()
            if (cleaned.isEmpty()) {
                secretPinHash.value = null
                prefs.edit().remove(KEY_SECRET_PIN_HASH).apply()
            } else {
                val hashed = sha256Hex(cleaned)
                secretPinHash.value = hashed
                prefs.edit().putString(KEY_SECRET_PIN_HASH, hashed).apply()
            }
        }
    }

    fun verifySecretPin(pin: String): Boolean {
        val stored = secretPinHash.value
        if (stored.isNullOrBlank()) return true
        return sha256Hex(pin.trim()) == stored
    }

    fun unlockSecretLibraries(context: Context, switchToFirstSecret: Boolean = true) {
        synchronized(this) {
            ensureLoaded(context)
            unlockedSecretSession.value = true
            if (switchToFirstSecret) {
                val firstSecret = libraries.value.firstOrNull { it.isSecret }
                if (firstSecret != null) {
                    activeLibrary.value = firstSecret.id
                }
            }
            bumpMembershipVersion()
        }
    }

    fun lockSecretLibraries(context: Context) {
        synchronized(this) {
            ensureLoaded(context)
            unlockedSecretSession.value = false
            val currentLib = libraries.value.firstOrNull { it.id == activeLibrary.value }
            if (currentLib?.isSecret == true) {
                activeLibrary.value = 1
                context.applicationContext
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putInt(KEY_ACTIVE_LIBRARY, 1)
                    .apply()
            }
            bumpMembershipVersion()
        }
    }

    fun getLibraryIdsForEntry(mangaId: Long): Set<Int> {
        val result = HashSet<Int>()
        if (mangaId !in excludedFromDefaultIds.value) {
            result.add(1)
        }
        customLibraryEntries.value.forEach { (libId, ids) ->
            if (mangaId in ids) result.add(libId)
        }
        return result
    }

    fun updateEntriesLibraries(
        context: Context,
        ids: Set<Long>,
        addLibraryIds: Set<Int>,
        removeLibraryIds: Set<Int>,
    ) {
        if (ids.isEmpty()) return
        synchronized(this) {
            ensureLoaded(context)
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val editor = prefs.edit()

            var excluded = excludedFromDefaultIds.value
            if (1 in addLibraryIds) excluded = excluded - ids
            if (1 in removeLibraryIds) excluded = excluded + ids
            if (excluded != excludedFromDefaultIds.value) {
                excludedFromDefaultIds.value = excluded
                editor.putStringSet(KEY_EXCLUDED_DEFAULT_IDS, excluded.mapTo(HashSet()) { it.toString() })
            }

            val entriesMap = customLibraryEntries.value.toMutableMap()
            for (libId in (addLibraryIds + removeLibraryIds)) {
                if (libId == 1) continue
                var set = entriesMap[libId].orEmpty()
                if (libId in addLibraryIds) set = set + ids
                if (libId in removeLibraryIds) set = set - ids
                entriesMap[libId] = set
                editor.putStringSet("$KEY_CUSTOM_ENTRIES_PREFIX$libId", set.mapTo(HashSet()) { it.toString() })
            }
            customLibraryEntries.value = entriesMap
            editor.apply()
            bumpMembershipVersion()
        }
    }

    fun moveEntriesToLibrary(context: Context, ids: Set<Long>, targetLibrary: Int) {
        val current = activeLibrary.value
        updateEntriesLibraries(
            context = context,
            ids = ids,
            addLibraryIds = setOf(targetLibrary),
            removeLibraryIds = if (current != targetLibrary) setOf(current) else emptySet(),
        )
    }

    fun setEntryRanks(context: Context, ids: Set<Long>, rank: Int?) {
        if (ids.isEmpty()) return
        synchronized(this) {
            ensureLoaded(context)
            val updated = entryRanks.value.toMutableMap()
            if (rank == null) {
                ids.forEach { updated.remove(it) }
            } else {
                val safeRank = rank.coerceAtLeast(0)
                ids.forEach { updated[it] = safeRank }
            }
            persistEntryRanksLocked(context, updated)
        }
    }

    fun applyRankWithConflictCheck(
        context: Context,
        mangaIds: Set<Long>,
        targetRank: Int,
        choice: RankConflictChoice? = null,
    ): RankApplyResult {
        if (mangaIds.isEmpty()) return RankApplyResult.Applied(entryRanks.value)
        synchronized(this) {
            ensureLoaded(context)
            val result = resolveRankUpdate(
                current = entryRanks.value,
                targetIds = mangaIds,
                targetRank = targetRank,
                choice = choice,
            )
            if (result is RankApplyResult.Applied) {
                persistEntryRanksLocked(context, result.ranks)
            }
            return result
        }
    }

    private fun persistEntryRanksLocked(context: Context, updated: Map<Long, Int>) {
        entryRanks.value = updated
        val serialized = updated.entries.mapTo(HashSet()) { "${it.key}:${it.value}" }
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY_ENTRY_RANKS, serialized)
            .apply()
    }

    fun setEntryStatusOverrides(context: Context, ids: Set<Long>, status: Int?) {
        if (ids.isEmpty()) return
        synchronized(this) {
            ensureLoaded(context)
            val updated = entryStatusOverrides.value.toMutableMap()
            if (status == null) {
                ids.forEach { updated.remove(it) }
            } else {
                ids.forEach { updated[it] = status }
            }
            entryStatusOverrides.value = updated
            val serialized = updated.entries.mapTo(HashSet()) { "${it.key}:${it.value}" }
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putStringSet(KEY_ENTRY_STATUS_OVERRIDES, serialized)
                .apply()
        }
    }

    fun setStatusFilter(context: Context, status: Int?) {
        statusFilter.value = status
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_STATUS_FILTER, status ?: -1)
            .apply()
    }

    fun setSortByRank(context: Context, enabled: Boolean) {
        sortByRank.value = enabled
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_SORT_BY_RANK, enabled)
            .apply()
    }

    fun setRankedOnly(context: Context, enabled: Boolean) {
        rankedOnly.value = enabled
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_RANKED_ONLY, enabled)
            .apply()
    }

    fun setCrossLibraryCategoryId(context: Context, categoryId: Long?) {
        crossLibraryCategoryId.value = categoryId
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_CROSS_LIB_CATEGORY, categoryId ?: -1L)
            .apply()
    }

    fun setLibraryCategories(context: Context, libraryId: Int, categoryIds: Set<Long>?) {
        synchronized(this) {
            ensureLoaded(context)
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val key = "$KEY_LIBRARY_CATS_PREFIX$libraryId"
            if (categoryIds == null) {
                libraryCategoryIds.value = libraryCategoryIds.value - libraryId
                prefs.edit().remove(key).apply()
            } else {
                libraryCategoryIds.value = libraryCategoryIds.value + (libraryId to categoryIds)
                prefs.edit().putStringSet(key, categoryIds.mapTo(HashSet()) { it.toString() }).apply()
            }
            bumpMembershipVersion()
        }
    }

    fun exportBackupJson(
        context: Context,
        mangas: List<Manga>,
        categories: List<Category>,
    ): String {
        synchronized(this) {
            ensureLoaded(context)
            val keyByMangaId = mangas.associate { it.id to "${it.source}|${it.url}" }
            val nameByCategoryId = categories
                .filterNot { it.isSystemCategory }
                .associate { it.id to it.name }

            val root = org.json.JSONObject()
            root.put("version", 2)

            val libsArr = org.json.JSONArray()
            libraries.value.forEach { lib ->
                libsArr.put(
                    org.json.JSONObject()
                        .put("id", lib.id)
                        .put("name", lib.name)
                        .put("isSecret", if (lib.id == 1) false else lib.isSecret),
                )
            }
            root.put("libraries", libsArr)

            val excludedArr = org.json.JSONArray()
            excludedFromDefaultIds.value.mapNotNull { keyByMangaId[it] }.forEach { excludedArr.put(it) }
            root.put("excludedDefaultKeys", excludedArr)

            val entriesObj = org.json.JSONObject()
            customLibraryEntries.value.forEach { (libId, ids) ->
                val arr = org.json.JSONArray()
                ids.mapNotNull { keyByMangaId[it] }.forEach { arr.put(it) }
                entriesObj.put(libId.toString(), arr)
            }
            root.put("customEntries", entriesObj)

            val catsObj = org.json.JSONObject()
            libraryCategoryIds.value.forEach { (libId, catIds) ->
                val arr = org.json.JSONArray()
                catIds.mapNotNull { nameByCategoryId[it] }.forEach { arr.put(it) }
                catsObj.put(libId.toString(), arr)
            }
            root.put("libraryCategoryNames", catsObj)

            crossLibraryCategoryId.value?.let { crossId ->
                nameByCategoryId[crossId]?.let { root.put("crossLibraryCategoryName", it) }
            }

            val ranksObj = org.json.JSONObject()
            entryRanks.value.forEach { (mangaId, rank) ->
                keyByMangaId[mangaId]?.let { key -> ranksObj.put(key, rank) }
            }
            root.put("entryRanks", ranksObj)

            val statusObj = org.json.JSONObject()
            entryStatusOverrides.value.forEach { (mangaId, status) ->
                keyByMangaId[mangaId]?.let { key -> statusObj.put(key, status) }
            }
            root.put("entryStatusOverrides", statusObj)

            root.put("sortByRank", sortByRank.value)
            root.put("rankedOnly", rankedOnly.value)
            secretPinHash.value?.let { root.put("secretPinHash", it) }

            return root.toString()
        }
    }

    fun importBackupJson(
        context: Context,
        rawJson: String,
        mangas: List<Manga>,
        categories: List<Category>,
    ) {
        synchronized(this) {
            ensureLoaded(context)
            val root = runCatching { org.json.JSONObject(rawJson) }.getOrNull() ?: return
            val mangaIdByKey = mangas.associate { "${it.source}|${it.url}" to it.id }
            val categoryIdByName = categories
                .filterNot { it.isSystemCategory }
                .associate { it.name to it.id }

            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val editor = prefs.edit()

            val loadedLibs = root.optJSONArray("libraries")?.let { arr ->
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)
                        val id = obj.getInt("id")
                        add(
                            LibraryViewModel.CustomLibrary(
                                id = id,
                                name = obj.getString("name"),
                                isSecret = if (id == 1) false else obj.optBoolean("isSecret", false),
                            ),
                        )
                    }
                }
            }?.takeIf { it.isNotEmpty() }

            if (loadedLibs != null) {
                libraries.value = loadedLibs
                saveLibrariesList(prefs, loadedLibs)
                val maxId = loadedLibs.maxOfOrNull { it.id } ?: 2
                editor.putInt(KEY_NEXT_LIBRARY_ID, maxId + 1)
            }

            root.optJSONArray("excludedDefaultKeys")?.let { arr ->
                val excluded = HashSet<Long>()
                for (i in 0 until arr.length()) {
                    mangaIdByKey[arr.optString(i)]?.let { excluded.add(it) }
                }
                excludedFromDefaultIds.value = excluded
                editor.putStringSet(KEY_EXCLUDED_DEFAULT_IDS, excluded.mapTo(HashSet()) { it.toString() })
            }

            root.optJSONObject("customEntries")?.let { entriesObj ->
                val newMap = HashMap<Int, Set<Long>>()
                val keys = entriesObj.keys()
                while (keys.hasNext()) {
                    val keyStr = keys.next()
                    val libId = keyStr.toIntOrNull() ?: continue
                    if (libId == 1) continue
                    val arr = entriesObj.optJSONArray(keyStr) ?: continue
                    val idSet = HashSet<Long>()
                    for (i in 0 until arr.length()) {
                        mangaIdByKey[arr.optString(i)]?.let { idSet.add(it) }
                    }
                    newMap[libId] = idSet
                    editor.putStringSet("$KEY_CUSTOM_ENTRIES_PREFIX$libId", idSet.mapTo(HashSet()) { it.toString() })
                }
                customLibraryEntries.value = newMap
            }

            root.optJSONObject("libraryCategoryNames")?.let { catsObj ->
                val newCats = HashMap<Int, Set<Long>>()
                val keys = catsObj.keys()
                while (keys.hasNext()) {
                    val keyStr = keys.next()
                    val libId = keyStr.toIntOrNull() ?: continue
                    val arr = catsObj.optJSONArray(keyStr) ?: continue
                    val catIds = HashSet<Long>()
                    for (i in 0 until arr.length()) {
                        categoryIdByName[arr.optString(i)]?.let { catIds.add(it) }
                    }
                    newCats[libId] = catIds
                    editor.putStringSet("$KEY_LIBRARY_CATS_PREFIX$libId", catIds.mapTo(HashSet()) { it.toString() })
                }
                libraryCategoryIds.value = newCats
            }

            val crossCatName = root.optString("crossLibraryCategoryName", "").takeIf { it.isNotEmpty() }
            val crossId = crossCatName?.let { categoryIdByName[it] }
            crossLibraryCategoryId.value = crossId
            editor.putLong(KEY_CROSS_LIB_CATEGORY, crossId ?: -1L)

            root.optJSONObject("entryRanks")?.let { ranksObj ->
                val ranksMap = HashMap<Long, Int>()
                val keys = ranksObj.keys()
                while (keys.hasNext()) {
                    val keyStr = keys.next()
                    val mangaId = mangaIdByKey[keyStr] ?: continue
                    ranksMap[mangaId] = ranksObj.optInt(keyStr, 0).coerceAtLeast(0)
                }
                entryRanks.value = ranksMap
                editor.putStringSet(
                    KEY_ENTRY_RANKS,
                    ranksMap.entries.mapTo(HashSet()) { "${it.key}:${it.value}" },
                )
            }

            root.optJSONObject("entryStatusOverrides")?.let { statusObj ->
                val statusMap = HashMap<Long, Int>()
                val keys = statusObj.keys()
                while (keys.hasNext()) {
                    val keyStr = keys.next()
                    val mangaId = mangaIdByKey[keyStr] ?: continue
                    statusMap[mangaId] = statusObj.optInt(keyStr, SManga.UNKNOWN)
                }
                entryStatusOverrides.value = statusMap
                editor.putStringSet(
                    KEY_ENTRY_STATUS_OVERRIDES,
                    statusMap.entries.mapTo(HashSet()) { "${it.key}:${it.value}" },
                )
            }

            if (root.has("sortByRank")) {
                val s = root.optBoolean("sortByRank", true)
                sortByRank.value = s
                editor.putBoolean(KEY_SORT_BY_RANK, s)
            }
            if (root.has("rankedOnly")) {
                val r = root.optBoolean("rankedOnly", false)
                rankedOnly.value = r
                editor.putBoolean(KEY_RANKED_ONLY, r)
            }
            if (root.has("secretPinHash")) {
                val hash = root.optString("secretPinHash", "").takeIf { it.isNotBlank() }
                secretPinHash.value = hash
                if (hash != null) editor.putString(KEY_SECRET_PIN_HASH, hash) else editor.remove(KEY_SECRET_PIN_HASH)
            }

            unlockedSecretSession.value = false
            activeLibrary.value = 1
            editor.putInt(KEY_ACTIVE_LIBRARY, 1)
            editor.apply()
            bumpMembershipVersion()
        }
    }
}
enum class RankConflictChoice {
    /** Share targetRank with existing entries (tie allowed; nobody else moves). */
    JOIN_RANK,

    /** Take targetRank exclusively; push existing entries at targetRank and below down by +1. */
    TAKE_AND_SHIFT,
}

sealed interface RankApplyResult {
    data class Applied(
        val ranks: Map<Long, Int>,
        val shiftedCount: Int = 0,
    ) : RankApplyResult

    data class Conflict(
        val targetRank: Int,
        val conflictingMangaIds: List<Long>,
    ) : RankApplyResult
}

/**
 * Resolves leaderboard rank assignment (#0/#1 = best, higher number = lower rank).
 * Coerces negative values to 0 to match FilteredLibraryStore.setEntryRanks.
 */
fun resolveRankUpdate(
    current: Map<Long, Int>,
    targetIds: Set<Long>,
    targetRank: Int,
    choice: RankConflictChoice? = null,
): RankApplyResult {
    if (targetIds.isEmpty()) return RankApplyResult.Applied(current)
    val safeRank = targetRank.coerceAtLeast(0)

    // Exclude selected manga so re-saving their own rank never triggers a false conflict
    val conflicts = current
        .filter { (id, r) -> id !in targetIds && r == safeRank }
        .keys
        .toList()

    if (conflicts.isEmpty() || choice == RankConflictChoice.JOIN_RANK) {
        val updated = current.toMutableMap()
        targetIds.forEach { updated[it] = safeRank }
        return RankApplyResult.Applied(ranks = updated, shiftedCount = 0)
    }

    if (choice == null) {
        return RankApplyResult.Conflict(
            targetRank = safeRank,
            conflictingMangaIds = conflicts,
        )
    }

    // TAKE_AND_SHIFT:
    // If moving a single entry UP from an exclusive old rank (e.g., #13 -> #10), shift only
    // #10..#12 so entries below #13 stay untouched and don't create a gap.
    // Otherwise (unranked, tied, moving down, or multi-select), shift all r >= safeRank by +1.
    val singleId = targetIds.singleOrNull()
    val oldRank = singleId?.let { current[it] }
    val hasPeersAtOldRank = oldRank != null &&
        current.any { (id, r) -> id != singleId && r == oldRank }
    val upperBound = if (oldRank != null && safeRank < oldRank && !hasPeersAtOldRank) {
        oldRank
    } else {
        null
    }

    var shiftedCount = 0
    val updated = current.toMutableMap()
    for ((id, r) in current) {
        if (id in targetIds) continue
        if (r >= safeRank && (upperBound == null || r < upperBound)) {
            updated[id] = r + 1
            shiftedCount++
        }
    }
    targetIds.forEach { updated[it] = safeRank }

    return RankApplyResult.Applied(ranks = updated, shiftedCount = shiftedCount)
}

@Composable
fun RankConflictDialog(
    targetLabel: String,
    targetRank: Int,
    conflictingTitles: List<String>,
    onDismissRequest: () -> Unit,
    onJoinRank: () -> Unit,
    onTakeAndShift: () -> Unit,
) {
    val existingPreview = remember(conflictingTitles) {
        if (conflictingTitles.size <= 3) {
            conflictingTitles.joinToString(", ")
        } else {
            conflictingTitles.take(3).joinToString(", ") + " +${conflictingTitles.size - 3} more"
        }
    }

    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text("Rank #$targetRank is already taken") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "$existingPreview already holds rank #$targetRank. Choose how to place $targetLabel:",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Button(
                    onClick = onTakeAndShift,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Upgrade to #$targetRank (push others down)")
                }
                OutlinedButton(
                    onClick = onJoinRank,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Join rank #$targetRank (tie)")
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismissRequest) {
                Text("Cancel")
            }
        },
    )
}
