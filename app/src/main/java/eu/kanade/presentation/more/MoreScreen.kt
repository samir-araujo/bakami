package eu.kanade.presentation.more

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import bakami.core.designsystem.components.bottomDivider
import bakami.icons.materialsymbols.MaterialSymbols
import bakami.icons.materialsymbols.automirroredrounded.Help
import bakami.icons.materialsymbols.automirroredrounded.Label
import bakami.icons.materialsymbols.rounded.CloudOff
import bakami.icons.materialsymbols.rounded.Download
import bakami.icons.materialsymbols.rounded.Eyeglasses2
import bakami.icons.materialsymbols.rounded.Info
import bakami.icons.materialsymbols.rounded.QueryStats
import bakami.icons.materialsymbols.rounded.Settings
import bakami.icons.materialsymbols.rounded.Storage
import bakami.icons.materialsymbols.roundedfilled.VolunteerActivism
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.more.settings.widget.PreferenceChevron
import eu.kanade.presentation.more.settings.widget.PreferenceGroupHeader
import eu.kanade.presentation.more.settings.widget.SwitchPreferenceWidget
import eu.kanade.presentation.more.settings.widget.TextPreferenceWidget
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
    onClickAbout: () -> Unit,
) {
    val uriHandler = LocalUriHandler.current

    Scaffold(
        topBar = { AppBar(title = stringResource(MR.strings.label_more)) },
    ) { contentPadding ->
        ScrollbarLazyColumn(contentPadding = contentPadding) {
            item { PreferenceGroupHeader(stringResource(MR.strings.pref_category_downloads)) }
            item {
                SwitchPreferenceWidget(
                    modifier = Modifier.bottomDivider(),
                    title = stringResource(MR.strings.label_downloaded_only),
                    subtitle = stringResource(MR.strings.downloaded_only_summary),
                    icon = MaterialSymbols.Rounded.CloudOff,
                    checked = downloadedOnly,
                    onCheckedChanged = onDownloadedOnlyChange,
                )
            }
            item {
                SwitchPreferenceWidget(
                    modifier = Modifier.bottomDivider(),
                    title = stringResource(MR.strings.pref_incognito_mode),
                    subtitle = stringResource(MR.strings.pref_incognito_mode_summary),
                    icon = MaterialSymbols.Rounded.Eyeglasses2,
                    checked = incognitoMode,
                    onCheckedChanged = onIncognitoModeChange,
                )
            }
            item {
                val downloadQueueState = downloadQueueStateProvider()
                TextPreferenceWidget(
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
                    onPreferenceClick = onClickDownloadQueue,
                    widget = { PreferenceChevron() },
                )
            }

            item { PreferenceGroupHeader(stringResource(MR.strings.more_section_preferences)) }
            item {
                TextPreferenceWidget(
                    modifier = Modifier.bottomDivider(),
                    title = stringResource(MR.strings.categories),
                    subtitle = stringResource(MR.strings.more_categories_summary),
                    icon = MaterialSymbols.AutoMirroredRounded.Label,
                    onPreferenceClick = onClickCategories,
                    widget = { PreferenceChevron() },
                )
            }
            item {
                TextPreferenceWidget(
                    modifier = Modifier.bottomDivider(),
                    title = stringResource(MR.strings.label_stats),
                    subtitle = stringResource(MR.strings.more_stats_summary),
                    icon = MaterialSymbols.Rounded.QueryStats,
                    onPreferenceClick = onClickStats,
                    widget = { PreferenceChevron() },
                )
            }
            item {
                TextPreferenceWidget(
                    modifier = Modifier.bottomDivider(),
                    title = stringResource(MR.strings.label_data_storage),
                    subtitle = stringResource(MR.strings.more_data_storage_summary),
                    icon = MaterialSymbols.Rounded.Storage,
                    onPreferenceClick = onClickDataAndStorage,
                    widget = { PreferenceChevron() },
                )
            }
            item {
                TextPreferenceWidget(
                    modifier = Modifier.bottomDivider(),
                    title = stringResource(MR.strings.label_settings),
                    subtitle = stringResource(MR.strings.more_settings_summary),
                    icon = MaterialSymbols.Rounded.Settings,
                    onPreferenceClick = onClickSettings,
                    widget = { PreferenceChevron() },
                )
            }
            item {
                TextPreferenceWidget(
                    modifier = Modifier.bottomDivider(),
                    title = stringResource(MR.strings.label_support_us),
                    subtitle = stringResource(MR.strings.more_support_summary),
                    icon = MaterialSymbols.RoundedFilled.VolunteerActivism,
                    onPreferenceClick = { uriHandler.openUri(Constants.URL_SPONSOR) },
                    widget = { PreferenceChevron() },
                )
            }
            item {
                TextPreferenceWidget(
                    modifier = Modifier.bottomDivider(),
                    title = stringResource(MR.strings.pref_category_about),
                    subtitle = stringResource(MR.strings.more_about_summary, BuildConfig.VERSION_NAME),
                    icon = MaterialSymbols.Rounded.Info,
                    onPreferenceClick = onClickAbout,
                    widget = { PreferenceChevron() },
                )
            }
            item {
                TextPreferenceWidget(
                    title = stringResource(MR.strings.label_help),
                    subtitle = stringResource(MR.strings.more_help_summary),
                    icon = MaterialSymbols.AutoMirroredRounded.Help,
                    onPreferenceClick = { uriHandler.openUri(Constants.URL_HELP) },
                    widget = { PreferenceChevron() },
                )
            }
        }
    }
}
