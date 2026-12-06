package eu.kanade.presentation.updates

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastAll
import androidx.compose.ui.util.fastAny
import bakami.core.designsystem.components.CoverBackdrop
import bakami.icons.materialsymbols.MaterialSymbols
import bakami.icons.materialsymbols.rounded.CalendarMonth
import bakami.icons.materialsymbols.rounded.FilterList
import bakami.icons.materialsymbols.rounded.FlipToBack
import bakami.icons.materialsymbols.rounded.Refresh
import bakami.icons.materialsymbols.rounded.SelectAll
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.AppBarActions
import eu.kanade.presentation.manga.components.ChapterDownloadAction
import eu.kanade.presentation.manga.components.MangaBottomActionMenu
import eu.kanade.tachiyomi.data.download.model.Download
import eu.kanade.tachiyomi.ui.updates.UpdatesItem
import eu.kanade.tachiyomi.ui.updates.UpdatesViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.FastScrollLazyColumn
import tachiyomi.presentation.core.components.material.PullRefresh
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.screens.LoadingScreen
import tachiyomi.presentation.core.theme.active
import kotlin.time.Duration.Companion.seconds

@Composable
fun UpdateScreen(
    state: UpdatesViewModel.State,
    snackbarHostState: SnackbarHostState,
    lastUpdated: Long,
    onClickCover: (UpdatesItem) -> Unit,
    onSelectAll: (Boolean) -> Unit,
    onInvertSelection: () -> Unit,
    onCalendarClicked: () -> Unit,
    onUpdateLibrary: suspend () -> Boolean,
    onDownloadChapter: (List<UpdatesItem>, ChapterDownloadAction) -> Unit,
    onMultiBookmarkClicked: (List<UpdatesItem>, bookmark: Boolean) -> Unit,
    onMultiMarkAsReadClicked: (List<UpdatesItem>, read: Boolean) -> Unit,
    onMultiDeleteClicked: (List<UpdatesItem>) -> Unit,
    onUpdateSelected: (UpdatesItem, Boolean, Boolean) -> Unit,
    onOpenChapter: (UpdatesItem) -> Unit,
    onFilterClicked: () -> Unit,
    hasActiveFilters: Boolean,
) {
    BackHandler(enabled = state.selectionMode) {
        onSelectAll(false)
    }

    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val isListAtTop by remember {
        derivedStateOf { listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0 }
    }

    Box {
        state.items.firstOrNull()?.let { latest ->
            CoverBackdrop(
                model = latest.update.coverData,
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.5f),
            )
        }
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                UpdatesAppBar(
                    onCalendarClicked = { onCalendarClicked() },
                    onUpdateLibrary = { scope.launch { val _ = onUpdateLibrary() } },
                    onFilterClicked = { onFilterClicked() },
                    hasFilters = hasActiveFilters,
                    actionModeCounter = state.selected.size,
                    onSelectAll = { onSelectAll(true) },
                    onInvertSelection = { onInvertSelection() },
                    onCancelActionMode = { onSelectAll(false) },
                    isListAtTop = isListAtTop,
                )
            },
            bottomBar = {
                UpdatesBottomBar(
                    selected = state.selected,
                    onDownloadChapter = onDownloadChapter,
                    onMultiBookmarkClicked = onMultiBookmarkClicked,
                    onMultiMarkAsReadClicked = onMultiMarkAsReadClicked,
                    onMultiDeleteClicked = onMultiDeleteClicked,
                )
            },
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        ) { contentPadding ->
            when {
                state.isLoading -> LoadingScreen(Modifier.padding(contentPadding))
                else -> {
                    var isRefreshing by remember { mutableStateOf(false) }

                    PullRefresh(
                        refreshing = isRefreshing,
                        onRefresh = {
                            scope.launch {
                                if (!onUpdateLibrary()) return@launch
                                // Fake refresh status but hide it after a second as it's a long running task
                                isRefreshing = true
                                delay(1.seconds)
                                isRefreshing = false
                            }
                        },
                        enabled = !state.selectionMode,
                        indicatorPadding = contentPadding,
                    ) {
                        if (state.items.isEmpty()) {
                            Column(
                                modifier = Modifier
                                    .padding(contentPadding)
                                    .fillMaxSize(),
                            ) {
                                UpdatesLastUpdatedHeader(lastUpdated = lastUpdated)
                                EmptyScreen(
                                    stringRes = if (hasActiveFilters) {
                                        MR.strings.error_no_match
                                    } else {
                                        MR.strings.information_no_recent
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        } else {
                            FastScrollLazyColumn(
                                state = listState,
                                contentPadding = contentPadding,
                            ) {
                                updatesLastUpdatedItem(lastUpdated)

                                updatesUiItems(
                                    uiModels = state.getUiModel(),
                                    selectionMode = state.selectionMode,
                                    onUpdateSelected = onUpdateSelected,
                                    onClickCover = onClickCover,
                                    onClickUpdate = onOpenChapter,
                                    onDownloadChapter = onDownloadChapter,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UpdatesAppBar(
    onCalendarClicked: () -> Unit,
    onUpdateLibrary: () -> Unit,
    onFilterClicked: () -> Unit,
    hasFilters: Boolean,
    // For action mode
    actionModeCounter: Int,
    onSelectAll: () -> Unit,
    onInvertSelection: () -> Unit,
    onCancelActionMode: () -> Unit,
    isListAtTop: Boolean,
    modifier: Modifier = Modifier,
) {
    // Follows the list itself rather than a scroll behaviour, whose tracking can stay scrolled at the top of the
    // list after a pull to refresh and hide the cover behind the bar
    val backgroundColor by animateColorAsState(
        when {
            actionModeCounter > 0 -> MaterialTheme.colorScheme.surfaceColorAtElevation(3.dp)
            isListAtTop -> Color.Transparent
            else -> MaterialTheme.colorScheme.surfaceContainer
        },
    )
    AppBar(
        modifier = modifier,
        title = stringResource(MR.strings.label_recent_updates),
        backgroundColor = backgroundColor,
        actions = {
            AppBarActions(
                listOf(
                    AppBar.Action(
                        title = stringResource(MR.strings.action_filter),
                        icon = MaterialSymbols.Rounded.FilterList,
                        iconTint = if (hasFilters) MaterialTheme.colorScheme.active else LocalContentColor.current,
                        onClick = onFilterClicked,
                    ),
                    AppBar.Action(
                        title = stringResource(MR.strings.action_view_upcoming),
                        icon = MaterialSymbols.Rounded.CalendarMonth,
                        onClick = onCalendarClicked,
                    ),
                    AppBar.Action(
                        title = stringResource(MR.strings.action_update_library),
                        icon = MaterialSymbols.Rounded.Refresh,
                        onClick = onUpdateLibrary,
                    ),
                ),
            )
        },
        actionModeCounter = actionModeCounter,
        onCancelActionMode = onCancelActionMode,
        actionModeActions = {
            AppBarActions(
                listOf(
                    AppBar.Action(
                        title = stringResource(MR.strings.action_select_all),
                        icon = MaterialSymbols.Rounded.SelectAll,
                        onClick = onSelectAll,
                    ),
                    AppBar.Action(
                        title = stringResource(MR.strings.action_select_inverse),
                        icon = MaterialSymbols.Rounded.FlipToBack,
                        onClick = onInvertSelection,
                    ),
                ),
            )
        },
    )
}

@Composable
private fun UpdatesBottomBar(
    selected: List<UpdatesItem>,
    onDownloadChapter: (List<UpdatesItem>, ChapterDownloadAction) -> Unit,
    onMultiBookmarkClicked: (List<UpdatesItem>, bookmark: Boolean) -> Unit,
    onMultiMarkAsReadClicked: (List<UpdatesItem>, read: Boolean) -> Unit,
    onMultiDeleteClicked: (List<UpdatesItem>) -> Unit,
) {
    MangaBottomActionMenu(
        visible = selected.isNotEmpty(),
        modifier = Modifier.fillMaxWidth(),
        onBookmarkClicked = {
            onMultiBookmarkClicked.invoke(selected, true)
        }.takeIf { selected.fastAny { !it.update.bookmark } },
        onRemoveBookmarkClicked = {
            onMultiBookmarkClicked.invoke(selected, false)
        }.takeIf { selected.fastAll { it.update.bookmark } },
        onMarkAsReadClicked = {
            onMultiMarkAsReadClicked(selected, true)
        }.takeIf { selected.fastAny { !it.update.read } },
        onMarkAsUnreadClicked = {
            onMultiMarkAsReadClicked(selected, false)
        }.takeIf { selected.fastAny { it.update.read || it.update.lastPageRead > 0 } },
        onDownloadClicked = {
            onDownloadChapter(selected, ChapterDownloadAction.START)
        }.takeIf {
            selected.fastAny { it.downloadStateProvider() != Download.State.DOWNLOADED }
        },
        onDeleteClicked = {
            onMultiDeleteClicked(selected)
        }.takeIf { selected.fastAny { it.downloadStateProvider() == Download.State.DOWNLOADED } },
    )
}

sealed interface UpdatesUiModel {
    data class Header(val date: LocalDate, val unreadCount: Int) : UpdatesUiModel
    data class Item(val item: UpdatesItem, val isLastOfDay: Boolean) : UpdatesUiModel
}
