package bakami.feature.library

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.history.interactor.GetHistory
import tachiyomi.domain.history.interactor.GetNextChapters
import tachiyomi.domain.history.model.HistoryWithRelations
import tachiyomi.domain.manga.interactor.GetManga
import tachiyomi.domain.manga.model.Manga
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/** The library series read last, with the chapter to pick it up from, for the top of the library. */
@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
class ContinueReadingViewModel(
    getHistory: GetHistory,
    private val getNextChapters: GetNextChapters,
    private val getManga: GetManga,
) : ViewModel() {

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<ContinueReading?> = getHistory.subscribe("")
        .map { history ->
            history
                .filter { it.coverData.isMangaFavorite }
                .distinctBy { it.mangaId }
                .take(CANDIDATES)
        }
        .distinctUntilChanged()
        .mapLatest { candidates -> candidates.firstNotNullOfOrNull { toContinueReading(it) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5.seconds), null)

    private suspend fun toContinueReading(history: HistoryWithRelations): ContinueReading? {
        val chapter = getNextChapters.await(history.mangaId, history.chapterId, onlyUnread = false)
            .firstOrNull()
            ?: return null
        val manga = getManga.await(history.mangaId) ?: return null
        return ContinueReading(manga = manga, chapter = chapter, readAt = history.readAt)
    }

    private companion object {
        // Series read to the end have no chapter to continue, so a few recent ones are tried in turn
        const val CANDIDATES = 5
    }
}

@Immutable
data class ContinueReading(
    val manga: Manga,
    val chapter: Chapter,
    val readAt: Instant?,
)
