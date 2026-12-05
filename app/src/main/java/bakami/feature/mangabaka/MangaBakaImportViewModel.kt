package bakami.feature.mangabaka

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import bakami.feature.mangabaka.MangaBakaImporter.Pick
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import eu.kanade.tachiyomi.data.track.mangabaka.MangaBakaRemoteEntry
import eu.kanade.tachiyomi.source.Source
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import tachiyomi.domain.manga.interactor.GetManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.source.service.SourceManager

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
class MangaBakaImportViewModel(
    private val context: Context,
    private val importer: MangaBakaImporter,
    private val sourceManager: SourceManager,
    private val getManga: GetManga,
) : ViewModel() {

    val state: StateFlow<MangaBakaImporter.State> = importer.state

    /** The sources to pick the main one from, or null while they load. */
    private val mutableSources = MutableStateFlow<List<Source>?>(null)
    val sources: StateFlow<List<Source>?> = mutableSources.asStateFlow()

    /** The entry the user is choosing a manga for in global search. */
    private var pendingEntry: MangaBakaRemoteEntry? = null

    private val eventChannel = Channel<Event>()
    val events = eventChannel.receiveAsFlow()

    init {
        viewModelScope.launch {
            mutableSources.value = sourceManager.getOnlineSources().sortedBy { it.name.lowercase() }
        }
    }

    override fun onCleared() {
        importer.clearFinished()
    }

    fun import(mainSource: Source) {
        importer.onQueued()
        MangaBakaImportWorker.start(context, mainSource.id)
    }

    fun cancel() {
        MangaBakaImportWorker.cancel(context)
        // A worker cancelled before it started never gets to clear the import itself
        importer.onStopped()
    }

    fun pick(entry: MangaBakaRemoteEntry) {
        pendingEntry = entry
    }

    fun onPicked(mangaId: Long) {
        val entry = pendingEntry ?: return
        pendingEntry = null
        viewModelScope.launch(Dispatchers.IO) {
            getManga.await(mangaId)?.let { onPicked(Pick(entry, it)) }
        }
    }

    fun onPicked(entry: MangaBakaRemoteEntry, manga: Manga) {
        viewModelScope.launch(Dispatchers.IO) { onPicked(Pick(entry, manga)) }
    }

    private suspend fun onPicked(pick: Pick) {
        if (importer.addPicked(pick)) {
            eventChannel.send(Event.Added(listOf(pick)))
        } else {
            eventChannel.send(Event.PickFailed(pick.manga.title))
        }
    }

    fun pickFirstCandidates() {
        viewModelScope.launch(Dispatchers.IO) {
            val added = importer.pickFirstCandidates()
            if (added.isNotEmpty()) eventChannel.send(Event.Added(added))
        }
    }

    fun undo(added: Event.Added) {
        viewModelScope.launch(Dispatchers.IO) { importer.undo(added.picks) }
    }

    fun ignore(entry: MangaBakaRemoteEntry) {
        importer.ignore(entry)
        viewModelScope.launch { eventChannel.send(Event.Ignored(entry)) }
    }

    fun undo(ignored: Event.Ignored) {
        importer.undoIgnore(ignored.entry)
    }

    sealed interface Event {
        data class Added(val picks: List<Pick>) : Event
        data class Ignored(val entry: MangaBakaRemoteEntry) : Event
        data class PickFailed(val title: String) : Event
    }
}
