package bakami.feature.discover

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.compose.collectAsLazyPagingItems
import bakami.core.navigation.GlobalSearchRoute
import bakami.core.navigation.LocalNavigator
import bakami.core.navigation.MangaRoute
import bakami.core.navigation.WebViewRoute
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.browse.BrowseSourceContent
import eu.kanade.tachiyomi.source.online.HttpSource
import eu.kanade.tachiyomi.ui.browse.source.browse.SourceFilterDialog
import tachiyomi.core.common.Constants
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.screens.LoadingScreen

@Composable
fun DiscoverContent(
    contentPadding: PaddingValues,
    snackbarHostState: SnackbarHostState,
) {
    val navigator = LocalNavigator.current
    val uriHandler = LocalUriHandler.current
    val viewModel = metroViewModel<DiscoverViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()

    if (state.isLoading) {
        LoadingScreen(Modifier.padding(contentPadding))
        return
    }
    if (state.options.isEmpty()) {
        EmptyScreen(MR.strings.information_empty_discover, modifier = Modifier.padding(contentPadding))
        return
    }

    val layoutDirection = LocalLayoutDirection.current
    Column(Modifier.padding(top = contentPadding.calculateTopPadding())) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = MaterialTheme.padding.medium),
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
        ) {
            items(state.options, key = { it.id }) { option ->
                FilterChip(
                    selected = option.id == state.selectedId,
                    onClick = { viewModel.select(option.id) },
                    label = { Text(option.name) },
                )
            }
        }

        val mangaPagerFlow by viewModel.mangaPagerFlow.collectAsStateWithLifecycle()
        BrowseSourceContent(
            source = state.selectedSource,
            mangaList = mangaPagerFlow.collectAsLazyPagingItems(),
            columns = viewModel.getColumns(LocalConfiguration.current.orientation),
            displayMode = viewModel.displayMode,
            snackbarHostState = snackbarHostState,
            contentPadding = PaddingValues(
                start = contentPadding.calculateStartPadding(layoutDirection),
                end = contentPadding.calculateEndPadding(layoutDirection),
                bottom = contentPadding.calculateBottomPadding(),
            ),
            onWebViewClick = f@{
                val httpSource = state.selectedSource as? HttpSource ?: return@f
                navigator.push(
                    WebViewRoute(
                        url = httpSource.getHomeUrl(),
                        initialTitle = httpSource.name,
                        sourceId = httpSource.id,
                    ),
                )
            },
            onHelpClick = { uriHandler.openUri(Constants.URL_HELP) },
            onLocalSourceHelpClick = {},
            onMangaClick = { manga ->
                if (state.isMangaBakaSelected) {
                    navigator.push(GlobalSearchRoute(manga.title))
                } else {
                    navigator.push(MangaRoute(manga.id, true))
                }
            },
            onMangaLongClick = {},
        )
    }

    val filterSheet by viewModel.filterSheet.collectAsStateWithLifecycle()
    filterSheet?.let { sheet ->
        SourceFilterDialog(
            onDismissRequest = viewModel::closeFilterSheet,
            filters = sheet.filters,
            onReset = viewModel::resetFilters,
            onFilter = viewModel::applyFilters,
            onUpdate = { viewModel.onFiltersEdited() },
        )
    }
}
