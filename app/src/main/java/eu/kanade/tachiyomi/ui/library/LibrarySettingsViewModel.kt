package eu.kanade.tachiyomi.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import eu.kanade.domain.base.BasePreferences
import eu.kanade.tachiyomi.data.track.TrackerManager
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.TriState
import tachiyomi.core.common.preference.getAndSet
import tachiyomi.domain.category.interactor.SetDisplayMode
import tachiyomi.domain.category.interactor.SetSortModeForCategory
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.domain.library.model.LibrarySort
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.manga.interactor.GetLibraryManga
import kotlin.time.Duration.Companion.seconds

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class)
class LibrarySettingsViewModel(
    val preferences: BasePreferences,
    val libraryPreferences: LibraryPreferences,
    private val setDisplayMode: SetDisplayMode,
    private val setSortModeForCategory: SetSortModeForCategory,
    trackerManager: TrackerManager,
    getLibraryManga: GetLibraryManga,
) : ViewModel() {

    val trackersFlow = trackerManager.loggedInTrackersFlow()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5.seconds.inWholeMilliseconds),
            initialValue = trackerManager.loggedInTrackers(),
        )

    /** Every genre in the library, once each whatever its case or spacing, alphabetically. */
    val genresFlow = getLibraryManga.subscribe()
        .map { library ->
            library
                .flatMap { it.manga.genre.orEmpty() }
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinctBy { it.lowercase() }
                .sortedWith(String.CASE_INSENSITIVE_ORDER)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5.seconds.inWholeMilliseconds), emptyList())

    fun genreFilter(genre: String, included: Set<String>, excluded: Set<String>): TriState {
        return when {
            included.any { it.equals(genre, ignoreCase = true) } -> TriState.ENABLED_IS
            excluded.any { it.equals(genre, ignoreCase = true) } -> TriState.ENABLED_NOT
            else -> TriState.DISABLED
        }
    }

    fun toggleGenre(genre: String) {
        val included = libraryPreferences.filterGenresIncluded
        val excluded = libraryPreferences.filterGenresExcluded
        val next = genreFilter(genre, included.get(), excluded.get()).next()
        val withoutGenre = { genres: Set<String> ->
            genres.filterNotTo(mutableSetOf()) { it.equals(genre, ignoreCase = true) }
        }
        included.set(withoutGenre(included.get()).apply { if (next == TriState.ENABLED_IS) add(genre) })
        excluded.set(withoutGenre(excluded.get()).apply { if (next == TriState.ENABLED_NOT) add(genre) })
    }

    fun toggleFilter(preference: (LibraryPreferences) -> Preference<TriState>) {
        preference(libraryPreferences).getAndSet {
            it.next()
        }
    }

    fun clearFilters() {
        listOf(
            libraryPreferences.filterDownloaded,
            libraryPreferences.filterUnread,
            libraryPreferences.filterStarted,
            libraryPreferences.filterBookmarked,
            libraryPreferences.filterCompleted,
            libraryPreferences.filterIntervalCustom,
            *trackersFlow.value.map { libraryPreferences.filterTracking(it.id.toInt()) }.toTypedArray(),
        ).forEach { it.set(TriState.DISABLED) }
        libraryPreferences.filterGenresIncluded.delete()
        libraryPreferences.filterGenresExcluded.delete()
    }

    fun toggleTracker(id: Int) {
        toggleFilter { libraryPreferences.filterTracking(id) }
    }

    fun setDisplayMode(mode: LibraryDisplayMode) {
        setDisplayMode.await(mode)
    }

    fun setSort(category: Category?, mode: LibrarySort.Type, direction: LibrarySort.Direction) {
        viewModelScope.launch {
            setSortModeForCategory.await(category, mode, direction)
        }
    }
}
