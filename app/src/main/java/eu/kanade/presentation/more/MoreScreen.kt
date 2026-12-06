package eu.kanade.presentation.more

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import bakami.core.designsystem.components.bottomDivider
import bakami.icons.materialsymbols.MaterialSymbols
import bakami.icons.materialsymbols.automirroredrounded.Help
import bakami.icons.materialsymbols.automirroredrounded.Label
import bakami.icons.materialsymbols.rounded.CloudOff
import bakami.icons.materialsymbols.rounded.Download
import bakami.icons.materialsymbols.rounded.Eyeglasses2
import bakami.icons.materialsymbols.rounded.Info
import bakami.icons.materialsymbols.rounded.KeyboardArrowRight
import bakami.icons.materialsymbols.rounded.QueryStats
import bakami.icons.materialsymbols.rounded.Settings
import bakami.icons.materialsymbols.rounded.Storage
import bakami.icons.materialsymbols.roundedfilled.VolunteerActivism
import eu.kanade.presentation.components.AppBar
import eu.kanade.tachiyomi.BuildConfig
import eu.kanade.tachiyomi.ui.more.DownloadQueueState
import tachiyomi.core.common.Constants
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.ScrollbarLazyColumn
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun MoreScreen(
    downloadQueueStateProvider: () -> DownloadQueueState,
    downloadedOnly: Boolean,
    onDownloadedOnlyChange: (Boolean) -> Unit,
    incognitoMode: Boolean,
    onIncognitoModeChange: (Boolean) -> Unit,
    onClickDownloadQueue: () -> Unit,
    onClickCategories: () -> Unit,
    onClickStats: () -> Unit,
    onClickDataAndStorage: () -> Unit,
    onClickSettings: () -> Unit,
    onClickSupport: () -> Unit,
    onClickAbout: () -> Unit,
) {
    val uriHandler = LocalUriHandler.current

    Scaffold(
        topBar = { AppBar(title = stringResource(MR.strings.label_more)) },
    ) { contentPadding ->
        ScrollbarLazyColumn(contentPadding = contentPadding) {
            item { GroupLabel(stringResource(MR.strings.pref_category_downloads)) }
            item {
                SwitchItem(
                    title = stringResource(MR.strings.label_downloaded_only),
                    subtitle = stringResource(MR.strings.downloaded_only_summary),
                    icon = MaterialSymbols.Rounded.CloudOff,
                    checked = downloadedOnly,
                    onCheckedChange = onDownloadedOnlyChange,
                )
            }
            item {
                SwitchItem(
                    title = stringResource(MR.strings.pref_incognito_mode),
                    subtitle = stringResource(MR.strings.pref_incognito_mode_summary),
                    icon = MaterialSymbols.Rounded.Eyeglasses2,
                    checked = incognitoMode,
                    onCheckedChange = onIncognitoModeChange,
                )
            }
            item {
                val downloadQueueState = downloadQueueStateProvider()
                LinkItem(
                    title = stringResource(MR.strings.label_download_queue),
                    subtitle = when (downloadQueueState) {
                        DownloadQueueState.Stopped -> null
                        is DownloadQueueState.Paused -> {
                            val pending = downloadQueueState.pending
                            if (pending == 0) {
                                stringResource(MR.strings.paused)
                            } else {
                                "${stringResource(MR.strings.paused)} • ${
                                    pluralStringResource(
                                        MR.plurals.download_queue_summary,
                                        count = pending,
                                        pending,
                                    )
                                }"
                            }
                        }
                        is DownloadQueueState.Downloading -> {
                            val pending = downloadQueueState.pending
                            pluralStringResource(MR.plurals.download_queue_summary, count = pending, pending)
                        }
                    },
                    icon = MaterialSymbols.Rounded.Download,
                    onClick = onClickDownloadQueue,
                    isLast = true,
                )
            }

            item { GroupLabel(stringResource(MR.strings.more_section_preferences)) }
            item {
                LinkItem(
                    title = stringResource(MR.strings.categories),
                    subtitle = stringResource(MR.strings.more_categories_summary),
                    icon = MaterialSymbols.AutoMirroredRounded.Label,
                    onClick = onClickCategories,
                )
            }
            item {
                LinkItem(
                    title = stringResource(MR.strings.label_stats),
                    subtitle = stringResource(MR.strings.more_stats_summary),
                    icon = MaterialSymbols.Rounded.QueryStats,
                    onClick = onClickStats,
                )
            }
            item {
                LinkItem(
                    title = stringResource(MR.strings.label_data_storage),
                    subtitle = stringResource(MR.strings.more_data_storage_summary),
                    icon = MaterialSymbols.Rounded.Storage,
                    onClick = onClickDataAndStorage,
                )
            }
            item {
                LinkItem(
                    title = stringResource(MR.strings.label_settings),
                    subtitle = stringResource(MR.strings.more_settings_summary),
                    icon = MaterialSymbols.Rounded.Settings,
                    onClick = onClickSettings,
                )
            }
            item {
                LinkItem(
                    title = stringResource(MR.strings.label_support_us),
                    subtitle = stringResource(MR.strings.more_support_summary),
                    icon = MaterialSymbols.RoundedFilled.VolunteerActivism,
                    onClick = onClickSupport,
                )
            }
            item {
                LinkItem(
                    title = stringResource(MR.strings.pref_category_about),
                    subtitle = stringResource(MR.strings.more_about_summary, BuildConfig.VERSION_NAME),
                    icon = MaterialSymbols.Rounded.Info,
                    onClick = onClickAbout,
                )
            }
            item {
                LinkItem(
                    title = stringResource(MR.strings.label_help),
                    subtitle = stringResource(MR.strings.more_help_summary),
                    icon = MaterialSymbols.AutoMirroredRounded.Help,
                    onClick = { uriHandler.openUri(Constants.URL_HELP) },
                    isLast = true,
                )
            }
        }
    }
}

@Composable
private fun GroupLabel(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 16.dp, top = 24.dp, end = 16.dp, bottom = 4.dp),
    )
}

@Composable
private fun SwitchItem(
    title: String,
    subtitle: String,
    icon: ImageVector,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Item(
        title = title,
        subtitle = subtitle,
        icon = icon,
        isLast = false,
        modifier = Modifier.toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange),
    ) {
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun LinkItem(
    title: String,
    subtitle: String?,
    icon: ImageVector,
    onClick: () -> Unit,
    isLast: Boolean = false,
) {
    Item(
        title = title,
        subtitle = subtitle,
        icon = icon,
        isLast = isLast,
        modifier = Modifier.clickable(onClick = onClick),
    ) {
        Icon(
            imageVector = MaterialSymbols.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun Item(
    title: String,
    subtitle: String?,
    icon: ImageVector,
    isLast: Boolean,
    modifier: Modifier,
    trailing: @Composable () -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (isLast) Modifier else Modifier.bottomDivider())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        trailing()
    }
}
