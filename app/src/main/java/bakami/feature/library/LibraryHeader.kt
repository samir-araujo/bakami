package bakami.feature.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import bakami.core.designsystem.components.PillChip
import bakami.core.designsystem.components.glass
import bakami.icons.materialsymbols.MaterialSymbols
import bakami.icons.materialsymbols.rounded.FilterList
import bakami.icons.materialsymbols.roundedfilled.PlayArrow
import coil3.compose.AsyncImage
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.AppBarActions
import eu.kanade.presentation.util.relativeTimeSpanString
import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.manga.model.asMangaCover
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.theme.active
import tachiyomi.presentation.core.util.collectAsState

/** Height of the floating top bar, below the status bar. Matches the Material top app bar, so the actions sit where the series screen has them. */
val LibraryTopBarHeight = 64.dp

@Composable
fun LibraryTopBar(
    showDiscover: Boolean,
    onShowDiscoverChange: (Boolean) -> Unit,
    canFilter: Boolean,
    hasActiveFilters: Boolean,
    onClickFilter: () -> Unit,
    onClickGlobalUpdate: () -> Unit,
    onClickRefresh: () -> Unit,
    onClickOpenRandomManga: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(LibraryTopBarHeight)
            .padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .height(40.dp)
                .glass(CircleShape)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LibraryTopBarTab(
                text = stringResource(MR.strings.label_library),
                selected = !showDiscover,
                onClick = { onShowDiscoverChange(false) },
            )
            LibraryTopBarTab(
                text = stringResource(MR.strings.label_discover),
                selected = showDiscover,
                onClick = { onShowDiscoverChange(true) },
            )
        }
        Spacer(Modifier.weight(1f))
        val filterAction = AppBar.Action(
            title = stringResource(MR.strings.action_filter),
            icon = MaterialSymbols.Rounded.FilterList,
            iconTint = if (hasActiveFilters) MaterialTheme.colorScheme.active else null,
            onClick = onClickFilter,
        )
        val actions = if (showDiscover) {
            listOfNotNull(filterAction.takeIf { canFilter })
        } else {
            listOf(
                filterAction,
                AppBar.OverflowAction(
                    title = stringResource(MR.strings.action_update_library),
                    onClick = onClickGlobalUpdate,
                ),
                AppBar.OverflowAction(
                    title = stringResource(MR.strings.action_update_category),
                    onClick = onClickRefresh,
                ),
                AppBar.OverflowAction(
                    title = stringResource(MR.strings.action_open_random_manga),
                    onClick = onClickOpenRandomManga,
                ),
            )
        }
        // Its own row, as in a top app bar, so the overflow menu opens under the button
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppBarActions(actions = actions)
        }
    }
}

@Composable
private fun LibraryTopBarTab(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxHeight()
            .clip(CircleShape)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = if (selected) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodySmall,
            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

/**
 * Fades the content out as it scrolls under the floating top bar, which ends at [topBarBottom], so solid buttons
 * and text don't show through it. Covers are left to scroll under it.
 */
@Composable
fun Modifier.fadeUnderTopBar(topBarBottom: Dp): Modifier {
    val density = LocalDensity.current
    val fadeStartPx = with(density) { topBarBottom.toPx() }
    val fadeRangePx = with(density) { 48.dp.toPx() }
    var contentAlpha by remember { mutableFloatStateOf(1f) }
    return onGloballyPositioned {
        val top = it.positionInRoot().y
        contentAlpha = (1f - (fadeStartPx - top) / fadeRangePx).coerceIn(0f, 1f)
    }
        .graphicsLayer { alpha = contentAlpha }
}

@Composable
fun ContinueReadingHero(
    item: ContinueReading,
    topBarBottom: Dp,
    onClickResume: () -> Unit,
    onClickManga: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val screenHeight = LocalConfiguration.current.screenHeightDp.dp
    val background = MaterialTheme.colorScheme.background
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height((screenHeight * 0.62f).coerceAtMost(520.dp))
            .clickable(onClick = onClickManga),
    ) {
        AsyncImage(
            model = item.manga.asMangaCover(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize(),
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        0f to background.copy(alpha = 0.2f),
                        0.5f to background.copy(alpha = 0.6f),
                        1f to background,
                    ),
                ),
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fadeUnderTopBar(topBarBottom)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(MR.strings.library_continue_reading).uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    letterSpacing = 0.05.em,
                )
                Text(
                    text = item.manga.title,
                    style = MaterialTheme.typography.headlineMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val readAt = item.readAt?.let { relativeTimeSpanString(it.toEpochMilliseconds()) }
                Text(
                    text = listOfNotNull(item.chapter.name, item.chapter.scanlator, readAt)
                        .filter { it.isNotBlank() }
                        .joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Button(
                onClick = onClickResume,
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
            ) {
                Icon(
                    imageVector = MaterialSymbols.RoundedFilled.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(stringResource(MR.strings.action_resume))
            }
        }
    }
}

/** The common library filters as one-tap chips. Unselected chips have no background, so only active ones stand out. */
@Composable
fun LibraryFilterChips(
    libraryPreferences: LibraryPreferences,
    hasActiveFilters: Boolean,
    onClickAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PillChip(
            text = stringResource(MR.strings.all),
            selected = !hasActiveFilters,
            role = Role.Checkbox,
            onClick = onClickAll,
        )
        listOf(
            MR.strings.action_filter_unread to libraryPreferences.filterUnread,
            MR.strings.label_downloaded to libraryPreferences.filterDownloaded,
            MR.strings.label_started to libraryPreferences.filterStarted,
            MR.strings.completed to libraryPreferences.filterCompleted,
        ).forEach { (title, preference) ->
            val state by preference.collectAsState()
            val selected = state == TriState.ENABLED_IS
            PillChip(
                text = stringResource(title),
                selected = selected,
                role = Role.Checkbox,
                onClick = { preference.set(if (selected) TriState.DISABLED else TriState.ENABLED_IS) },
            )
        }
    }
}
