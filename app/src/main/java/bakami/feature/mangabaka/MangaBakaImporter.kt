package bakami.feature.mangabaka

import androidx.compose.runtime.Immutable
import bakami.domain.manga.model.toDomainManga
import bakami.domain.source.interactor.UpdateMangaFromRemote
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.domain.manga.interactor.UpdateManga
import eu.kanade.domain.track.interactor.SyncChapterProgressWithTrack
import eu.kanade.domain.track.model.toDbTrack
import eu.kanade.domain.track.model.toDomainTrack
import eu.kanade.domain.track.service.TrackPreferences
import eu.kanade.tachiyomi.data.track.mangabaka.MangaBaka
import eu.kanade.tachiyomi.data.track.mangabaka.MangaBakaRemoteEntry
import eu.kanade.tachiyomi.data.track.mangabaka.normalizeTitle
import eu.kanade.tachiyomi.data.track.mangabaka.searchTitles
import eu.kanade.tachiyomi.data.track.mangabaka.sharesWord
import eu.kanade.tachiyomi.source.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import logcat.LogPriority
import tachiyomi.core.common.preference.getAndSet
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.category.interactor.GetCategories
import tachiyomi.domain.category.interactor.SetMangaCategories
import tachiyomi.domain.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.chapter.interactor.SetMangaDefaultChapterFlags
import tachiyomi.domain.history.interactor.GetHistory
import tachiyomi.domain.history.interactor.UpsertHistory
import tachiyomi.domain.history.model.HistoryUpdate
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.manga.interactor.NetworkToLocalManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.domain.track.interactor.DeleteTrack
import tachiyomi.domain.track.interactor.GetTracks
import tachiyomi.domain.track.interactor.UpsertTrack
import tachiyomi.domain.track.model.Track
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/**
 * Imports the MangaBaka library. It lives as long as the app so [MangaBakaImportWorker] runs it in the background
 * while the import screen, whenever it's open, shows its progress and lets the user review what didn't match.
 */
@Inject
@SingleIn(AppScope::class)
class MangaBakaImporter(
    private val mangaBaka: MangaBaka,
    private val sourceManager: SourceManager,
    private val getTracks: GetTracks,
    private val upsertTrack: UpsertTrack,
    private val syncChapterProgressWithTrack: SyncChapterProgressWithTrack,
    private val networkToLocalManga: NetworkToLocalManga,
    private val updateMangaFromRemote: UpdateMangaFromRemote,
    private val updateManga: UpdateManga,
    private val setMangaDefaultChapterFlags: SetMangaDefaultChapterFlags,
    private val getCategories: GetCategories,
    private val setMangaCategories: SetMangaCategories,
    private val libraryPreferences: LibraryPreferences,
    private val trackPreferences: TrackPreferences,
    private val deleteTrack: DeleteTrack,
    private val getChaptersByMangaId: GetChaptersByMangaId,
    private val getHistory: GetHistory,
    private val upsertHistory: UpsertHistory,
) {

    private val mutableState = MutableStateFlow<State>(State.Idle)
    val state: StateFlow<State> = mutableState.asStateFlow()

    /** Shows the import as started until [MangaBakaImportWorker] runs it. */
    fun onQueued() {
        mutableState.value = State.Importing(done = 0, total = 0)
    }

    /**
     * Forgets an import stopped before it finished, so the import screen offers to start again. Stopped while
     * searching other sources, it keeps what was left unmatched with the results found so far.
     */
    fun onStopped() {
        mutableState.update { state ->
            when (state) {
                is State.Importing -> State.Idle
                is State.Done -> state.copy(unmatched = state.unmatched.map { it.copy(searching = false) })
                else -> state
            }
        }
    }

    /** Forgets a finished import with nothing left to review, so the next visit to the import screen can start another. */
    fun clearFinished() {
        mutableState.update { state ->
            val hasNothingToReview = state is State.Done && state.pending.isEmpty()
            if (state is State.Error || hasNothingToReview) State.Idle else state
        }
    }

    suspend fun import(mainSource: Source) {
        mutableState.value = State.Importing(done = 0, total = 0)
        val ignoredIds = trackPreferences.mangabakaIgnoredImports.get()
        val remoteEntries = try {
            mangaBaka.getLibrary().filter { "${it.track.remote_id}" !in ignoredIds }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e)
            mutableState.value = State.Error
            return
        }

        val linkedTracks = getTracks.await()
            .filter { it.trackerId == mangaBaka.id }
            .associateBy { it.remoteId }
        val claimedMangaIds = ConcurrentHashMap.newKeySet<Long>()
        claimedMangaIds += linkedTracks.values.map { it.mangaId }
        val total = remoteEntries.size
        val doneCount = AtomicInteger()
        mutableState.value = State.Importing(done = 0, total = total)

        // Kept low since every entry searches the same main source, which may rate limit or block us
        val parallelism = Semaphore(IMPORT_PARALLELISM)
        val unmatched = coroutineScope {
            remoteEntries
                .map { entry ->
                    async {
                        val unmatched = parallelism.withPermit {
                            importEntry(mainSource, entry, linkedTracks[entry.track.remote_id], claimedMangaIds)
                        }
                        val done = doneCount.incrementAndGet()
                        // Entries finish out of order, so never move the progress backwards
                        mutableState.update { state ->
                            if (state is State.Importing && state.done > done) state else State.Importing(done, total)
                        }
                        unmatched
                    }
                }
                .awaitAll()
                .filterNotNull()
        }

        mutableState.value = State.Done(unmatched)
        searchOtherSources(mainSource, unmatched.map { it.entry })
    }

    /** Imports one entry and returns it when it still needs a manga picked by the user. */
    private suspend fun importEntry(
        mainSource: Source,
        entry: MangaBakaRemoteEntry,
        linkedTrack: Track?,
        claimedMangaIds: MutableSet<Long>,
    ): Unmatched? {
        return try {
            if (linkedTrack != null) {
                refresh(linkedTrack, entry)
                return null
            }
            val search = searchSource(mainSource, entry)
            val match = search.match
            // A manga holds one MangaBaka entry, so a second entry matching it is left for the user to pick
            if (match != null && claimedMangaIds.add(match.id)) {
                addToLibrary(match, entry)
                null
            } else {
                Unmatched(entry, mapOf(mainSource to search), searching = true)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logcat(LogPriority.WARN, e) { "Could not import ${entry.track.title}" }
            if (linkedTrack == null) Unmatched(entry, emptyMap(), searching = true) else null
        }
    }

    /** Adds the results of every other source to the [entries] left unmatched, as global search would show them. */
    private suspend fun searchOtherSources(mainSource: Source, entries: List<MangaBakaRemoteEntry>) {
        val otherSources = sourceManager.getOnlineSources()
            .filter { it.id != mainSource.id }
            .sortedBy { it.name.lowercase() }
        val parallelism = Semaphore(IMPORT_PARALLELISM)
        coroutineScope {
            for (entry in entries) {
                launch {
                    val resultsBySource = otherSources
                        .map { source ->
                            async {
                                val search = parallelism.withPermit {
                                    try {
                                        searchSource(source, entry)
                                    } catch (e: CancellationException) {
                                        throw e
                                    } catch (e: Exception) {
                                        logcat(LogPriority.WARN, e) { "Could not search ${source.name}" }
                                        null
                                    }
                                }
                                search?.let { source to it }
                            }
                        }
                        .awaitAll()
                        .filterNotNull()
                    updateUnmatched(entry) { it.copy(candidates = it.candidates + resultsBySource, searching = false) }
                }
            }
        }
    }

    /**
     * Searches [source] by each title of [entry] until a result matches one of them, and returns the results related
     * to the entry with the match first.
     */
    private suspend fun searchSource(source: Source, entry: MangaBakaRemoteEntry): SourceSearch {
        val knownTitles = entry.titles.map { normalizeTitle(it.title) }.filter { it.isNotEmpty() }.toSet()
        val results = mutableListOf<Manga>()
        var match: Manga? = null
        // shortcut: some series have dozens of titles; searching them all would hammer the source
        val queries = searchTitles(entry.track.title, entry.titles, source.lang).take(MAX_TITLE_SEARCHES)
        for (query in queries) {
            val page = source.getSearchManga(1, query, source.getFilterList()).mangas
                .map { it.toDomainManga(source.id) }
            results += page
            match = page.firstOrNull { normalizeTitle(it.title) in knownTitles }
            if (match != null) break
        }
        val entryTitles = entry.titles.map { it.title }
        // Some sources, like Asura Scans, list their popular series when nothing matches the query
        val relatedResults = results.distinctBy { it.url }.filter { it == match || sharesWord(it.title, entryTitles) }
        val localResults = networkToLocalManga(relatedResults)
        val localMatch = localResults.firstOrNull { it.url == match?.url }
        return SourceSearch(localMatch, localResults.sortedBy { it != localMatch })
    }

    private fun updateUnmatched(entry: MangaBakaRemoteEntry, function: (Unmatched) -> Unmatched) {
        mutableState.update { state ->
            if (state !is State.Done) return@update state
            state.copy(unmatched = state.unmatched.map { if (it.entry == entry) function(it) else it })
        }
    }

    /** Picks the first candidate of every entry whose sources all answered, skipping a manga already picked. */
    suspend fun pickFirstCandidates(): List<Pick> {
        val state = mutableState.value as? State.Done ?: return emptyList()
        val picks = state.pending
            .filter { !it.searching && !it.adding }
            .mapNotNull { unmatched -> unmatched.firstCandidate?.let { Pick(unmatched.entry, it) } }
            // A manga holds one MangaBaka entry, so the other entries whose first candidate it is are left to pick
            .distinctBy { it.manga.id }
        val parallelism = Semaphore(IMPORT_PARALLELISM)
        return coroutineScope {
            picks
                .map { pick -> async { pick.takeIf { parallelism.withPermit { addPicked(it) } } } }
                .awaitAll()
                .filterNotNull()
        }
    }

    /** Adds the picked manga and links it to the entry, returning whether it was added. */
    suspend fun addPicked(pick: Pick): Boolean {
        // A second tap, on this result or another one, would link a second manga to the entry
        var isFirstPick = false
        updateUnmatched(pick.entry) {
            isFirstPick = !it.adding
            it.copy(adding = true)
        }
        if (!isFirstPick) return false

        return try {
            addToLibrary(pick.manga, pick.entry)
            updateUnmatched(pick.entry) { it.copy(adding = false, dismissed = true) }
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logcat(LogPriority.WARN, e) { "Could not add ${pick.manga.title}" }
            updateUnmatched(pick.entry) { it.copy(adding = false) }
            false
        }
    }

    /** Unlinks the manga of [picks], and removes them from the library unless they were already there. */
    suspend fun undo(picks: List<Pick>) {
        for ((entry, manga) in picks) {
            deleteTrack.await(manga.id, mangaBaka.id)
            if (!manga.favorite) {
                updateManga.awaitUpdateFavorite(manga.id, false)
            }
            updateUnmatched(entry) { it.copy(dismissed = false) }
        }
    }

    fun ignore(entry: MangaBakaRemoteEntry) {
        trackPreferences.mangabakaIgnoredImports.getAndSet { it + "${entry.track.remote_id}" }
        updateUnmatched(entry) { it.copy(dismissed = true) }
    }

    fun undoIgnore(entry: MangaBakaRemoteEntry) {
        trackPreferences.mangabakaIgnoredImports.getAndSet { it - "${entry.track.remote_id}" }
        updateUnmatched(entry) { it.copy(dismissed = false) }
    }

    private suspend fun refresh(linkedTrack: Track, entry: MangaBakaRemoteEntry) {
        val refreshedTrack = linkedTrack.toDbTrack()
            .apply { copyPersonalFrom(entry.track) }
            .toDomainTrack()!!
        upsertTrack.await(refreshedTrack)
        syncChapterProgressWithTrack.await(linkedTrack.mangaId, refreshedTrack, mangaBaka)
        recordLastRead(linkedTrack.mangaId, entry)
    }

    private suspend fun addToLibrary(manga: Manga, entry: MangaBakaRemoteEntry) {
        if (!manga.favorite) {
            val _ = updateMangaFromRemote(manga, fetchDetails = true, fetchChapters = true).getOrThrow()
            setMangaDefaultChapterFlags.await(manga)
            val defaultCategoryId = libraryPreferences.defaultCategory.get().toLong()
            if (getCategories.await().any { it.id == defaultCategoryId }) {
                setMangaCategories.await(manga.id, listOf(defaultCategoryId))
            }
            updateManga.awaitUpdateFavorite(manga.id, true)
        }

        val track = entry.track.toDomainTrack(idRequired = false)!!.copy(mangaId = manga.id)
        upsertTrack.await(track)
        syncChapterProgressWithTrack.await(manga.id, track, mangaBaka)
        recordLastRead(manga.id, entry)
    }

    /** Dates the chapter at the entry's progress with when it changed on MangaBaka, unless read here since. */
    private suspend fun recordLastRead(mangaId: Long, entry: MangaBakaRemoteEntry) {
        val updatedAt = entry.updatedAt ?: return
        val progress = entry.track.last_chapter_read
        // Adding an entry or rating it also changes it, so a date without progress isn't a read
        if (progress <= 0) return
        val lastReadHere = getHistory.await(mangaId).mapNotNull { it.readAt }.maxOrNull()
        if (lastReadHere != null && lastReadHere >= updatedAt) return

        val lastReadChapter = getChaptersByMangaId.await(mangaId)
            .filter { it.isRecognizedNumber && it.chapterNumber <= progress }
            .maxByOrNull { it.chapterNumber }
            ?: return
        upsertHistory.await(HistoryUpdate(lastReadChapter.id, updatedAt, sessionReadDuration = 0))
    }

    /**
     * An entry not found in the main source, with what searching its titles in each source returned. Dismissed
     * entries, picked or ignored, stay here hidden so undoing puts them back in place.
     */
    @Immutable
    data class Unmatched(
        val entry: MangaBakaRemoteEntry,
        val candidates: Map<Source, SourceSearch>,
        val searching: Boolean,
        val adding: Boolean = false,
        val dismissed: Boolean = false,
    ) {
        /** The match of the first source that has one, or else the first result shown. */
        val firstCandidate: Manga? =
            candidates.values.firstNotNullOfOrNull { it.match }
                ?: candidates.values.firstNotNullOfOrNull { it.results.firstOrNull() }
    }

    data class Pick(val entry: MangaBakaRemoteEntry, val manga: Manga)

    /** The results of a source related to an entry, with [match] when one has one of its titles. */
    @Immutable
    data class SourceSearch(val match: Manga?, val results: List<Manga>)

    @Immutable
    sealed interface State {
        data object Idle : State
        data class Importing(val done: Int, val total: Int) : State
        data class Done(val unmatched: List<Unmatched>) : State {
            val pending = unmatched.filterNot { it.dismissed }

            /** Whether every source answered for every entry, so picking the first candidates sees them all. */
            val canPickFirstCandidates = pending.none { it.searching } && pending.any { it.firstCandidate != null }
        }
        data object Error : State
    }

    private companion object {
        const val IMPORT_PARALLELISM = 5
        const val MAX_TITLE_SEARCHES = 4
    }
}
