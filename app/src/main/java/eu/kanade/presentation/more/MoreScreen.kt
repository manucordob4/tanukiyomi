package eu.kanade.presentation.more

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.more.settings.widget.SwitchPreferenceWidget
import eu.kanade.presentation.more.settings.widget.TextPreferenceWidget
import eu.kanade.presentation.more.settings.widget.preferenceSegment
import eu.kanade.tachiyomi.R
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
import mihon.icons.materialsymbols.rounded.FormatListNumbered
import mihon.icons.materialsymbols.rounded.Info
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

@Composable
fun MoreScreen(
    downloadQueueStateProvider: () -> DownloadQueueState,
    downloadedOnly: Boolean,
    onDownloadedOnlyChange: (Boolean) -> Unit,
    incognitoMode: Boolean,
    onIncognitoModeChange: (Boolean) -> Unit,
    // SY -->
    showNavUpdates: Boolean,
    showNavHistory: Boolean,
    // SY <--
    // TNK -->
    showNavLibrary: Boolean,
    showNavBrowse: Boolean,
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
        ScrollbarLazyColumn(contentPadding = contentPadding) {
            item { MoreHeader() }
            groups.forEachIndexed { groupIndex, rows ->
                if (groupIndex > 0) item { Spacer(Modifier.height(GroupGap)) }
                itemsIndexed(rows) { index, row ->
                    val (container, tint) = iconColors(index)
                    row(Modifier.preferenceSegment(index, rows.size), container, tint)
                }
            }
            item { Spacer(Modifier.height(GroupGap)) }
        }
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

@Composable
private fun iconColors(index: Int): Pair<Color, Color> {
    val colors = MaterialTheme.colorScheme
    return when (index % 3) {
        0 -> colors.primaryContainer to colors.onPrimaryContainer
        1 -> colors.secondaryContainer to colors.onSecondaryContainer
        else -> colors.tertiaryContainer to colors.onTertiaryContainer
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MoreHeader() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 32.dp, bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(96.dp)
                .background(MaterialTheme.colorScheme.primaryContainer, MaterialShapes.Cookie9Sided.toShape()),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_mihon),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(56.dp),
            )
        }
        Text(
            text = stringResource(MR.strings.app_name),
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(top = 12.dp),
        )
    }
}

private val GroupGap = 16.dp
// TNK <--
