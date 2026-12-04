package bakami.feature.discover

import android.content.res.Configuration
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.PagingSource
import androidx.paging.PagingState
import androidx.paging.cachedIn
import androidx.paging.map
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import eu.kanade.core.preference.asState
import eu.kanade.domain.source.interactor.GetEnabledSources
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.data.track.mangabaka.MangaBaka
import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.source.model.FilterList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.manga.interactor.GetManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.source.interactor.GetRemoteManga
import tachiyomi.domain.source.model.Pin
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.source.local.isLocal
import kotlin.time.Duration.Companion.seconds

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
class DiscoverViewModel(
    getEnabledSources: GetEnabledSources,
    private val sourcePreferences: SourcePreferences,
    private val libraryPreferences: LibraryPreferences,
    private val getRemoteManga: GetRemoteManga,
    private val getManga: GetManga,
    private val mangaBaka: MangaBaka,
    private val sourceManager: SourceManager,
) : ViewModel() {

    val displayMode: LibraryDisplayMode by sourcePreferences.sourceDisplayMode.asState(viewModelScope)

    val state: StateFlow<State> = combine(
        getEnabledSources.subscribe(),
        mangaBaka.isLoggedInFlow,
        sourcePreferences.discoverSource.changes(),
    ) { sources, isMangaBakaLoggedIn, savedChoice ->
        val sourceOptions = sources
            .filterNot { it.isUsedLast || it.isLocal() }
            .sortedByDescending { Pin.Pinned in it.pin }
            .map { Option(it.id, it.visualName) }
        val options = if (isMangaBakaLoggedIn) {
            listOf(Option(MANGABAKA_OPTION_ID, mangaBaka.name)) + sourceOptions
        } else {
            sourceOptions
        }
        val optionIds = options.map { it.id }
        val lastUsedSource = sourcePreferences.lastUsedSource.get()
        val selectedId = savedChoice.takeIf { it in optionIds }
            ?: lastUsedSource.takeIf { it in optionIds }
            ?: optionIds.firstOrNull()
        State(
            options = options,
            selectedId = selectedId,
            selectedSource = selectedId?.let { sourceManager.get(it) },
            isLoading = false,
        )
    }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5.seconds), State())

    val mangaPagerFlow: StateFlow<Flow<PagingData<StateFlow<Manga>>>> = state
        .map { it.selectedId }
        .distinctUntilChanged()
        .map { selectedId ->
            when (selectedId) {
                null -> emptyFlow()
                MANGABAKA_OPTION_ID -> mangaBakaPager()
                else -> sourcePager(selectedId)
            }
        }
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyFlow())

    fun select(id: Long) {
        sourcePreferences.discoverSource.set(id)
    }

    fun getColumns(orientation: Int): GridCells {
        val columns = if (orientation == Configuration.ORIENTATION_LANDSCAPE) {
            libraryPreferences.landscapeColumns
        } else {
            libraryPreferences.portraitColumns
        }.get()
        return if (columns == 0) GridCells.Adaptive(128.dp) else GridCells.Fixed(columns)
    }

    private fun sourcePager(sourceId: Long): Flow<PagingData<StateFlow<Manga>>> {
        return Pager(PagingConfig(pageSize = 25)) {
            getRemoteManga(sourceId, GetRemoteManga.QUERY_POPULAR, FilterList())
        }.flow.map { pagingData ->
            pagingData.map { manga ->
                getManga.subscribe(manga.url, manga.source)
                    .map { it ?: manga }
                    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5.seconds), manga)
            }
        }
            .cachedIn(viewModelScope)
    }

    private fun mangaBakaPager(): Flow<PagingData<StateFlow<Manga>>> {
        return Pager(PagingConfig(pageSize = 12)) { MangaBakaTrendingPagingSource(mangaBaka) }
            .flow
            .map { pagingData -> pagingData.map<Manga, StateFlow<Manga>> { MutableStateFlow(it) } }
            .cachedIn(viewModelScope)
    }

    @Immutable
    data class Option(val id: Long, val name: String)

    @Immutable
    data class State(
        val options: List<Option> = emptyList(),
        val selectedId: Long? = null,
        val selectedSource: Source? = null,
        val isLoading: Boolean = true,
    ) {
        val isMangaBakaSelected: Boolean get() = selectedId == MANGABAKA_OPTION_ID
    }

    companion object {
        // Source IDs are never negative, so this can't clash with an installed source
        private const val MANGABAKA_OPTION_ID = -2L
    }
}

/** Series trending on MangaBaka, as [Manga] that exist only for display: they have no source or library entry. */
private class MangaBakaTrendingPagingSource(
    private val mangaBaka: MangaBaka,
) : PagingSource<Int, Manga>() {

    override fun getRefreshKey(state: PagingState<Int, Manga>): Int? = null

    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, Manga> {
        val page = params.key ?: 1
        return try {
            val items = mangaBaka.getTrending(page)
            val mangas = items.map { item ->
                Manga.create().copy(
                    url = item.id.toString(),
                    title = item.chooseBestTitle(),
                    thumbnailUrl = item.cover.x250.x1,
                    description = item.description,
                    initialized = true,
                )
            }
            LoadResult.Page(
                data = mangas,
                prevKey = null,
                nextKey = (page + 1).takeIf { items.isNotEmpty() },
            )
        } catch (e: Exception) {
            LoadResult.Error(e)
        }
    }
}
