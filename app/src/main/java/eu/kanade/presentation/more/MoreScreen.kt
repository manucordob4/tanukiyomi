package eu.kanade.presentation.more

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.more.settings.widget.SwitchPreferenceWidget
import eu.kanade.presentation.more.settings.widget.TextPreferenceWidget
import eu.kanade.presentation.more.settings.widget.cardIconColors
import eu.kanade.presentation.more.settings.widget.preferenceSegment
import eu.kanade.tachiyomi.ui.more.DownloadQueueState
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.automirroredrounded.Help
import mihon.icons.materialsymbols.automirroredrounded.Label
import mihon.icons.materialsymbols.rounded.CloudOff
import mihon.icons.materialsymbols.rounded.CollectionsBookmark
import mihon.icons.materialsymbols.rounded.Download
import mihon.icons.materialsymbols.rounded.Error
import mihon.icons.materialsymbols.rounded.Explore
import mihon.icons.materialsymbols.rounded.Eyeglasses2
import mihon.icons.materialsymbols.rounded.Folder
import mihon.icons.materialsymbols.rounded.FormatListNumbered
import mihon.icons.materialsymbols.rounded.Info
import mihon.icons.materialsymbols.rounded.Palette
import mihon.icons.materialsymbols.rounded.Public
import mihon.icons.materialsymbols.rounded.QueryStats
import mihon.icons.materialsymbols.rounded.Settings
import mihon.icons.materialsymbols.rounded.Storage
import mihon.icons.materialsymbols.rounded.Verified
import mihon.icons.sy.materialsymbols.SYMaterialSymbols
import mihon.icons.sy.materialsymbols.automirroredrounded.PlaylistAdd
import mihon.icons.sy.materialsymbols.rounded.History
import tachiyomi.core.common.Constants
import tachiyomi.i18n.MR
import tachiyomi.i18n.sy.SYMR
import tachiyomi.i18n.tnk.TNKMR
import tachiyomi.presentation.core.components.ScrollbarLazyColumn
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.ReadableWidth
import tachiyomi.presentation.core.util.plus

@Composable
fun MoreScreen(
    downloadQueueStateProvider: () -> DownloadQueueState,
    downloadedOnly: Boolean,
    onDownloadedOnlyChange: (Boolean) -> Unit,
    incognitoMode: Boolean,
    onIncognitoModeChange: (Boolean) -> Unit,
    // TNK -->
    einkMode: Boolean,
    onEinkModeChange: (Boolean) -> Unit,
    // TNK <--
    // SY -->
    showNavUpdates: Boolean,
    showNavHistory: Boolean,
    // SY <--
    // TNK -->
    showNavLibrary: Boolean,
    showNavBrowse: Boolean,
    showNavFiles: Boolean,
    // TNK <--
    onClickDownloadQueue: () -> Unit,
    onClickCategories: () -> Unit,
    onClickStats: () -> Unit,
    onClickDataAndStorage: () -> Unit,
    onClickSettings: () -> Unit,
    onClickAbout: () -> Unit,
    // SY -->
    onClickBatchAdd: () -> Unit,
    onClickUpdates: () -> Unit,
    onClickHistory: () -> Unit,
    // SY <--
    // TNK -->
    onClickLibraryUpdateErrors: () -> Unit,
    onClickReadingLists: () -> Unit,
    onClickLibrary: () -> Unit,
    onClickBrowse: () -> Unit,
    onClickFiles: () -> Unit,
    onClickBrowser: () -> Unit,
    // TNK <--
) {
    val uriHandler = LocalUriHandler.current
    // TNK -->
    val downloadQueueState = downloadQueueStateProvider()
    val downloadQueueSummary = when (downloadQueueState) {
        DownloadQueueState.Stopped -> null
        is DownloadQueueState.Paused -> {
            val pending = downloadQueueState.pending
            if (pending == 0) {
                stringResource(MR.strings.paused)
            } else {
                "${stringResource(MR.strings.paused)} • ${
                    pluralStringResource(MR.plurals.download_queue_summary, count = pending, pending)
                }"
            }
        }
        is DownloadQueueState.Downloading -> {
            val pending = downloadQueueState.pending
            pluralStringResource(MR.plurals.download_queue_summary, count = pending, pending)
        }
    }

    val modes = listOf<MoreRow>(
        { modifier, _, _ ->
            SwitchPreferenceWidget(
                modifier = modifier,
                title = stringResource(MR.strings.label_downloaded_only),
                subtitle = stringResource(MR.strings.downloaded_only_summary),
                icon = MaterialSymbols.Rounded.CloudOff,
                checked = downloadedOnly,
                onCheckedChanged = onDownloadedOnlyChange,
            )
        },
        { modifier, _, _ ->
            SwitchPreferenceWidget(
                modifier = modifier,
                title = stringResource(MR.strings.pref_incognito_mode),
                subtitle = stringResource(MR.strings.pref_incognito_mode_summary),
                icon = MaterialSymbols.Rounded.Eyeglasses2,
                checked = incognitoMode,
                onCheckedChanged = onIncognitoModeChange,
            )
        },
        { modifier, _, _ ->
            SwitchPreferenceWidget(
                modifier = modifier,
                title = stringResource(TNKMR.strings.pref_eink_mode),
                subtitle = stringResource(TNKMR.strings.pref_eink_mode_summary),
                icon = MaterialSymbols.Rounded.Palette,
                checked = einkMode,
                onCheckedChanged = onEinkModeChange,
            )
        },
    )
    val shortcuts = buildList {
        if (!showNavLibrary) {
            add(moreLink(stringResource(MR.strings.label_library), MaterialSymbols.Rounded.CollectionsBookmark, onClickLibrary))
        }
        // SY -->
        if (!showNavUpdates) {
            add(moreLink(stringResource(MR.strings.label_recent_updates), MaterialSymbols.Rounded.Verified, onClickUpdates))
        }
        if (!showNavHistory) {
            add(moreLink(stringResource(MR.strings.label_recent_manga), SYMaterialSymbols.Rounded.History, onClickHistory))
        }
        // SY <--
        if (!showNavBrowse) {
            add(moreLink(stringResource(MR.strings.browse), MaterialSymbols.Rounded.Explore, onClickBrowse))
        }
        // TNK -->
        if (!showNavFiles) {
            add(moreLink(stringResource(TNKMR.strings.label_files), MaterialSymbols.Rounded.Folder, onClickFiles))
        }
        // TNK <--
        add(
            moreLink(
                stringResource(MR.strings.label_download_queue),
                MaterialSymbols.Rounded.Download,
                onClickDownloadQueue,
                downloadQueueSummary,
            ),
        )
        add(moreLink(stringResource(MR.strings.categories), MaterialSymbols.AutoMirroredRounded.Label, onClickCategories))
        add(moreLink(stringResource(MR.strings.label_stats), MaterialSymbols.Rounded.QueryStats, onClickStats))
        add(
            moreLink(
                stringResource(TNKMR.strings.label_library_update_errors),
                MaterialSymbols.Rounded.Error,
                onClickLibraryUpdateErrors,
            ),
        )
        add(
            moreLink(
                stringResource(TNKMR.strings.label_reading_lists),
                MaterialSymbols.Rounded.FormatListNumbered,
                onClickReadingLists,
            ),
        )
        add(moreLink(stringResource(TNKMR.strings.label_browser), MaterialSymbols.Rounded.Public, onClickBrowser))
        add(moreLink(stringResource(MR.strings.label_data_storage), MaterialSymbols.Rounded.Storage, onClickDataAndStorage))
        // SY -->
        add(moreLink(stringResource(SYMR.strings.eh_batch_add), SYMaterialSymbols.AutoMirroredRounded.PlaylistAdd, onClickBatchAdd))
        // SY <--
    }
    val app = listOf(
        moreLink(stringResource(MR.strings.label_settings), MaterialSymbols.Rounded.Settings, onClickSettings),
        moreLink(stringResource(MR.strings.pref_category_about), MaterialSymbols.Rounded.Info, onClickAbout),
        moreLink(
            title = stringResource(MR.strings.label_help),
            icon = MaterialSymbols.AutoMirroredRounded.Help,
            onClick = { uriHandler.openUri(Constants.URL_HELP) },
        ),
    )
    val groups = listOf(modes, shortcuts, app)

    Scaffold { contentPadding ->
        // TNK -->
        ReadableWidth { readablePadding ->
            // TNK <--
            ScrollbarLazyColumn(contentPadding = contentPadding + readablePadding) {
                item { LogoHeader(iconPadding = PaddingValues(top = 32.dp, bottom = 24.dp)) }
                groups.forEachIndexed { groupIndex, rows ->
                    if (groupIndex > 0) item { Spacer(Modifier.height(GroupGap)) }
                    itemsIndexed(rows) { index, row ->
                        val (container, tint) = cardIconColors(index)
                        row(Modifier.preferenceSegment(index, rows.size), container, tint)
                    }
                }
                item { Spacer(Modifier.height(GroupGap)) }
            }
            // TNK -->
        }
        // TNK <--
    }
    // TNK <--
}

// TNK -->
private typealias MoreRow = @Composable (modifier: Modifier, iconContainer: Color, iconTint: Color) -> Unit

private fun moreLink(title: String, icon: ImageVector, onClick: () -> Unit, subtitle: String? = null): MoreRow =
    { modifier, iconContainer, iconTint ->
        TextPreferenceWidget(
            modifier = modifier,
            title = title,
            subtitle = subtitle,
            icon = icon,
            iconTint = iconTint,
            iconContainerColor = iconContainer,
            onPreferenceClick = onClick,
        )
    }

private val GroupGap = 16.dp
// TNK <--
