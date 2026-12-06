package eu.kanade.presentation.history

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import bakami.app.di.appGraph
import bakami.core.designsystem.components.CoverBackdrop
import bakami.core.designsystem.components.SearchField
import bakami.core.designsystem.components.SectionHeader
import bakami.icons.materialsymbols.MaterialSymbols
import bakami.icons.materialsymbols.rounded.DeleteSweep
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.AppBarActions
import eu.kanade.presentation.components.relativeDateText
import eu.kanade.presentation.history.components.HistoryItem
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.presentation.util.rememberIs24HourSystem
import eu.kanade.tachiyomi.ui.history.HistoryViewModel
import kotlinx.datetime.LocalDate
import tachiyomi.domain.history.model.HistoryWithRelations
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.FastScrollLazyColumn
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.screens.LoadingScreen
import tachiyomi.presentation.core.util.collectAsState

@Composable
fun HistoryScreen(
    state: HistoryViewModel.State,
    snackbarHostState: SnackbarHostState,
    onSearchQueryChange: (String?) -> Unit,
    onClickCover: (mangaId: Long) -> Unit,
    onClickResume: (mangaId: Long, chapterId: Long) -> Unit,
    onClickFavorite: (mangaId: Long) -> Unit,
    onDialogChange: (HistoryViewModel.Dialog?) -> Unit,
) {
    val listState = rememberLazyListState()
    val isListAtTop by remember {
        derivedStateOf { listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0 }
    }
    val latest = state.list?.firstNotNullOfOrNull { (it as? HistoryUiModel.Item)?.item }

    Box {
        if (latest != null) {
            CoverBackdrop(
                model = latest.coverData,
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.5f),
            )
        }
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                // Clear at the top of the list, so the cover shows behind it
                val backgroundColor by animateColorAsState(
                    if (isListAtTop) Color.Transparent else MaterialTheme.colorScheme.surfaceContainer,
                )
                AppBar(
                    title = stringResource(MR.strings.history),
                    backgroundColor = backgroundColor,
                    actions = {
                        AppBarActions(
                            listOf(
                                AppBar.Action(
                                    title = stringResource(MR.strings.pref_clear_history),
                                    icon = MaterialSymbols.Rounded.DeleteSweep,
                                    onClick = { onDialogChange(HistoryViewModel.Dialog.DeleteAll) },
                                ),
                            ),
                        )
                    },
                )
            },
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        ) { contentPadding ->
            val history = state.list
            if (history == null) {
                LoadingScreen(Modifier.padding(contentPadding))
            } else {
                HistoryScreenContent(
                    history = history,
                    searchQuery = state.searchQuery,
                    listState = listState,
                    contentPadding = contentPadding,
                    onSearchQueryChange = onSearchQueryChange,
                    onClickCover = { item -> onClickCover(item.mangaId) },
                    onClickResume = { item -> onClickResume(item.mangaId, item.chapterId) },
                    onClickDelete = { item -> onDialogChange(HistoryViewModel.Dialog.Delete(item)) },
                    onClickFavorite = { item -> onClickFavorite(item.mangaId) },
                )
            }
        }
    }
}

@Composable
private fun HistoryScreenContent(
    history: List<HistoryUiModel>,
    searchQuery: String?,
    listState: LazyListState,
    contentPadding: PaddingValues,
    onSearchQueryChange: (String?) -> Unit,
    onClickCover: (HistoryWithRelations) -> Unit,
    onClickResume: (HistoryWithRelations) -> Unit,
    onClickDelete: (HistoryWithRelations) -> Unit,
    onClickFavorite: (HistoryWithRelations) -> Unit,
) {
    val context = LocalContext.current
    val locale = LocalLocale.current
    val is24HourSystem = rememberIs24HourSystem()
    val timeFormat by remember { context.appGraph.uiPreferences.timeFormat }.collectAsState()
    val timeFormatter = remember(timeFormat, locale, is24HourSystem) {
        UiPreferences.timeFormat(timeFormat, locale.platformLocale, is24HourSystem)
    }

    FastScrollLazyColumn(
        state = listState,
        contentPadding = contentPadding,
    ) {
        // Scrolls with the list, like the search box of the library
        item(key = "history-search") {
            SearchField(
                query = searchQuery,
                onQueryChange = onSearchQueryChange,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
        if (history.isEmpty()) {
            item(key = "history-empty") {
                EmptyScreen(
                    stringRes = if (searchQuery.isNullOrEmpty()) {
                        MR.strings.information_no_recent_manga
                    } else {
                        MR.strings.no_results_found
                    },
                    modifier = Modifier.fillParentMaxHeight(0.7f),
                )
            }
        }
        items(
            items = history,
            key = { it.key },
            contentType = {
                when (it) {
                    is HistoryUiModel.Header -> "header"
                    is HistoryUiModel.Item -> "item"
                }
            },
        ) { item ->
            when (item) {
                is HistoryUiModel.Header -> {
                    SectionHeader(
                        title = relativeDateText(item.date),
                        modifier = Modifier.animateItem(),
                    )
                }
                is HistoryUiModel.Item -> {
                    val value = item.item
                    HistoryItem(
                        modifier = Modifier.animateItem(),
                        history = value,
                        isLastOfDay = item.isLastOfDay,
                        timeFormatter = timeFormatter,
                        onClickCover = { onClickCover(value) },
                        onClickResume = { onClickResume(value) },
                        onClickDelete = { onClickDelete(value) },
                        onClickFavorite = { onClickFavorite(value) },
                    )
                }
            }
        }
    }
}

sealed interface HistoryUiModel {
    val key: String

    data class Header(val date: LocalDate) : HistoryUiModel {
        override val key: String get() = "history-header-$date"
    }

    data class Item(val item: HistoryWithRelations, val isLastOfDay: Boolean) : HistoryUiModel {
        override val key: String get() = "history-${item.id}"
    }
}

@PreviewLightDark
@Composable
internal fun HistoryScreenPreviews(
    @PreviewParameter(HistoryviewModelStateProvider::class)
    historyState: HistoryViewModel.State,
) {
    TachiyomiPreviewTheme {
        HistoryScreen(
            state = historyState,
            snackbarHostState = SnackbarHostState(),
            onSearchQueryChange = {},
            onClickCover = {},
            onClickResume = { _, _ -> run {} },
            onDialogChange = {},
            onClickFavorite = {},
        )
    }
}
