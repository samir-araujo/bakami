package bakami.feature.library

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import bakami.core.designsystem.components.glass
import bakami.icons.materialsymbols.MaterialSymbols
import bakami.icons.materialsymbols.rounded.Close
import bakami.icons.materialsymbols.rounded.FilterList
import bakami.icons.materialsymbols.rounded.MoreVert
import bakami.icons.materialsymbols.rounded.Search
import bakami.icons.materialsymbols.roundedfilled.PlayArrow
import coil3.compose.AsyncImage
import eu.kanade.presentation.util.relativeTimeSpanString
import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.manga.model.asMangaCover
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.theme.active
import tachiyomi.presentation.core.util.collectAsState

/** Height of the floating top bar, below the status bar. */
val LibraryTopBarHeight = 56.dp

@Composable
fun LibraryTopBar(
    showDiscover: Boolean,
    onShowDiscoverChange: (Boolean) -> Unit,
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
            .padding(horizontal = 16.dp),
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
        if (!showDiscover) {
            IconButton(onClick = onClickFilter) {
                Icon(
                    imageVector = MaterialSymbols.Rounded.FilterList,
                    contentDescription = stringResource(MR.strings.action_filter),
                    tint = if (hasActiveFilters) MaterialTheme.colorScheme.active else LocalContentColor.current,
                )
            }
            Spacer(Modifier.width(8.dp))
            Box {
                var expanded by remember { mutableStateOf(false) }
                IconButton(onClick = { expanded = true }) {
                    Icon(
                        imageVector = MaterialSymbols.Rounded.MoreVert,
                        contentDescription = stringResource(MR.strings.action_menu_overflow_description),
                    )
                }
                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    listOf(
                        MR.strings.action_update_library to onClickGlobalUpdate,
                        MR.strings.action_update_category to onClickRefresh,
                        MR.strings.action_open_random_manga to onClickOpenRandomManga,
                    ).forEach { (title, onClick) ->
                        DropdownMenuItem(
                            text = { Text(stringResource(title)) },
                            onClick = {
                                expanded = false
                                onClick()
                            },
                        )
                    }
                }
            }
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

@Composable
fun ContinueReadingHero(
    item: ContinueReading,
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

@Composable
fun LibrarySearchField(
    query: String?,
    onQueryChange: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current
    BasicTextField(
        value = query.orEmpty(),
        onValueChange = { onQueryChange(it.ifEmpty { null }) },
        modifier = modifier,
        textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        decorationBox = { innerTextField ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    .padding(start = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = MaterialSymbols.Rounded.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
                Box(Modifier.weight(1f)) {
                    if (query.isNullOrEmpty()) {
                        Text(
                            text = stringResource(MR.strings.action_search_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    innerTextField()
                }
                if (!query.isNullOrEmpty()) {
                    IconButton(onClick = { onQueryChange(null) }) {
                        Icon(
                            imageVector = MaterialSymbols.Rounded.Close,
                            contentDescription = stringResource(MR.strings.action_reset),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        },
    )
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
        LibraryFilterChip(
            text = stringResource(MR.strings.all),
            selected = !hasActiveFilters,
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
            LibraryFilterChip(
                text = stringResource(title),
                selected = selected,
                onClick = { preference.set(if (selected) TriState.DISABLED else TriState.ENABLED_IS) },
            )
        }
    }
}

@Composable
private fun LibraryFilterChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val shape = CircleShape
    Text(
        text = text,
        modifier = Modifier
            .clip(shape)
            .then(if (selected) Modifier.background(MaterialTheme.colorScheme.primary, shape) else Modifier)
            .selectable(selected = selected, role = Role.Checkbox, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        style = MaterialTheme.typography.labelMedium,
        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Clip,
    )
}
