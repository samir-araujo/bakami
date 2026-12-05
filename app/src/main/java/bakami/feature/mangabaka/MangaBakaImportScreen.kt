package bakami.feature.mangabaka

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.result.ResultEffect
import bakami.core.navigation.GlobalSearchRoute
import bakami.core.navigation.LocalNavigator
import bakami.core.navigation.MangaRoute
import bakami.feature.mangabaka.MangaBakaImportViewModel.Event
import bakami.feature.mangabaka.MangaBakaImporter.State
import bakami.feature.mangabaka.MangaBakaImporter.Unmatched
import bakami.icons.materialsymbols.MaterialSymbols
import bakami.icons.materialsymbols.roundedfilled.VisibilityOff
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.browse.components.GlobalSearchCardRow
import eu.kanade.presentation.browse.components.GlobalSearchLoadingResultItem
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.more.settings.widget.TextPreferenceWidget
import eu.kanade.tachiyomi.ui.browse.source.globalsearch.GlobalSearchPickEvent
import kotlinx.coroutines.launch
import tachiyomi.core.common.i18n.pluralStringResource
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.domain.manga.model.Manga
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.Badge
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.screens.LoadingScreen

@Composable
fun MangaBakaImportScreen() {
    val navigator = LocalNavigator.current
    val viewModel = metroViewModel<MangaBakaImportViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val sources by viewModel.sources.collectAsStateWithLifecycle()

    val context = LocalContext.current

    ResultEffect<GlobalSearchPickEvent> { viewModel.onPicked(it.mangaId) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            // A new event replaces the snackbar of the previous one, which can no longer be undone
            snackbarHostState.currentSnackbarData?.dismiss()
            launch {
                when (event) {
                    is Event.PickFailed -> snackbarHostState.showSnackbar(
                        context.stringResource(MR.strings.mangaBakaImportScreen_pickFailed, event.title),
                    )
                    is Event.Added -> {
                        val result = snackbarHostState.showSnackbar(
                            message = event.picks.singleOrNull()
                                ?.let { context.stringResource(MR.strings.mangaBakaImportScreen_added, it.manga.title) }
                                ?: context.pluralStringResource(
                                    MR.plurals.mangaBakaImportScreen_addedMany,
                                    event.picks.size,
                                    event.picks.size,
                                ),
                            actionLabel = context.stringResource(MR.strings.mangaBakaImportScreen_undo),
                        )
                        if (result == SnackbarResult.ActionPerformed) viewModel.undo(event)
                    }
                    is Event.Ignored -> {
                        val result = snackbarHostState.showSnackbar(
                            message = context.stringResource(
                                MR.strings.mangaBakaImportScreen_ignored,
                                event.entry.track.title,
                            ),
                            actionLabel = context.stringResource(MR.strings.mangaBakaImportScreen_undo),
                        )
                        if (result == SnackbarResult.ActionPerformed) viewModel.undo(event)
                    }
                }
            }
        }
    }

    val pendingCount = (state as? State.Done)?.pending?.size ?: 0
    Scaffold(
        topBar = {
            AppBar(
                title = stringResource(MR.strings.mangaBakaImportScreen_title),
                subtitle = if (pendingCount > 0) {
                    pluralStringResource(MR.plurals.mangaBakaImportScreen_toReview, pendingCount, pendingCount)
                } else {
                    null
                },
                navigateUp = navigator::pop,
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { paddingValues ->
        val modifier = Modifier.padding(paddingValues)
        when (val current = state) {
            State.Error -> EmptyScreen(MR.strings.mangaBakaImportScreen_error, modifier)
            State.Idle -> {
                val sourceList = sources
                when {
                    sourceList == null -> LoadingScreen(modifier)
                    sourceList.isEmpty() -> EmptyScreen(MR.strings.mangaBakaImportScreen_noSources, modifier)
                    else -> LazyColumn(modifier) {
                        item { Hint(stringResource(MR.strings.mangaBakaImportScreen_pickSource)) }
                        items(sourceList, key = { it.id }) { source ->
                            TextPreferenceWidget(
                                title = source.name,
                                subtitle = source.lang,
                                onPreferenceClick = { viewModel.import(source) },
                            )
                        }
                    }
                }
            }
            is State.Importing -> Column(
                modifier = modifier.fillMaxSize().padding(MaterialTheme.padding.medium),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (current.total == 0) {
                    LinearProgressIndicator()
                } else {
                    LinearProgressIndicator(progress = { current.done.toFloat() / current.total })
                    Text(stringResource(MR.strings.mangaBakaImportScreen_progress, current.done, current.total))
                }
                Text(
                    text = stringResource(MR.strings.mangaBakaImportScreen_inBackground),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                TextButton(onClick = viewModel::cancel) {
                    Text(stringResource(MR.strings.action_cancel))
                }
            }
            is State.Done -> if (current.pending.isEmpty()) {
                EmptyScreen(MR.strings.mangaBakaImportScreen_done, modifier)
            } else {
                LazyColumn(modifier) {
                    item { Hint(stringResource(MR.strings.mangaBakaImportScreen_unmatched)) }
                    item {
                        FilledTonalButton(
                            onClick = viewModel::pickFirstCandidates,
                            enabled = current.canPickFirstCandidates,
                            modifier = Modifier
                                .padding(horizontal = MaterialTheme.padding.medium)
                                .padding(bottom = MaterialTheme.padding.medium),
                        ) {
                            Text(stringResource(MR.strings.mangaBakaImportScreen_pickFirstCandidates))
                        }
                    }
                    items(current.pending, key = { it.entry.track.remote_id }) { unmatched ->
                        UnmatchedItem(
                            unmatched = unmatched,
                            onSearchAgain = {
                                viewModel.pick(unmatched.entry)
                                navigator.push(GlobalSearchRoute(unmatched.entry.track.title, pickManga = true))
                            },
                            onIgnore = { viewModel.ignore(unmatched.entry) },
                            onPick = { viewModel.onPicked(unmatched.entry, it) },
                            onOpen = { navigator.push(MangaRoute(it.id, fromSource = true)) },
                            modifier = Modifier.animateItem(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun UnmatchedItem(
    unmatched: Unmatched,
    onSearchAgain: () -> Unit,
    onIgnore: () -> Unit,
    onPick: (Manga) -> Unit,
    onOpen: (Manga) -> Unit,
    modifier: Modifier = Modifier,
) {
    val sourcesWithResults = unmatched.candidates.filterValues { it.results.isNotEmpty() }
    Column(modifier) {
        HorizontalDivider()
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(
                        onClickLabel = stringResource(MR.strings.mangaBakaImportScreen_searchAgain),
                        onClick = onSearchAgain,
                    )
                    .padding(MaterialTheme.padding.medium),
            ) {
                Text(text = unmatched.entry.track.title, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = stringResource(MR.strings.mangaBakaImportScreen_searchAgain),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            IconButton(onClick = onIgnore, enabled = !unmatched.adding) {
                Icon(
                    imageVector = MaterialSymbols.RoundedFilled.VisibilityOff,
                    contentDescription = stringResource(MR.strings.mangaBakaImportScreen_ignore),
                )
            }
        }
        if (unmatched.adding) {
            GlobalSearchLoadingResultItem()
            return@Column
        }
        sourcesWithResults.forEach { (source, search) ->
            Text(
                text = source.name,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = MaterialTheme.padding.medium),
            )
            GlobalSearchCardRow(
                titles = search.results,
                getManga = { rememberUpdatedState(it) },
                onClick = onPick,
                onLongClick = onOpen,
                coverBadgeEnd = { manga ->
                    if (manga == search.match) Badge(stringResource(MR.strings.mangaBakaImportScreen_sameTitle))
                },
            )
        }
        when {
            unmatched.searching -> GlobalSearchLoadingResultItem()
            sourcesWithResults.isEmpty() -> Hint(stringResource(MR.strings.no_results_found))
        }
    }
}

@Composable
private fun Hint(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.padding(MaterialTheme.padding.medium),
    )
}
