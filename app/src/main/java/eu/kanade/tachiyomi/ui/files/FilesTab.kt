package eu.kanade.tachiyomi.ui.files

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.SubcomposeAsyncImage
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.AppBarActions
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.tachiyomi.data.coil.FileThumbnail
import eu.kanade.tachiyomi.ui.reader.ReaderActivity
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.collections.immutable.persistentListOf
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Book
import mihon.icons.materialsymbols.rounded.Folder
import mihon.icons.materialsymbols.rounded.Image
import mihon.icons.materialsymbols.rounded.Refresh
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR
import tachiyomi.i18n.tnk.TNKMR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.screens.EmptyScreenAction
import tachiyomi.presentation.core.screens.LoadingScreen
import tachiyomi.source.local.io.LocalBrowserFiles

/**
 * Tanukiyomi-specific file
 */
@Composable
fun FilesTab() {
    val context = LocalContext.current
    val viewModel = metroViewModel<FilesViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()

    val pickFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        viewModel.setRoot(uri)
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is FilesViewModel.Event.Read ->
                    context.startActivity(ReaderActivity.newIntent(context, event.mangaId, event.chapterId, event.page))
                is FilesViewModel.Event.OpenError ->
                    context.toast(context.stringResource(TNKMR.strings.files_open_error, event.name))
            }
        }
    }

    BackHandler(enabled = state.path.size > 1, onBack = viewModel::up)

    Scaffold(
        topBar = { scrollBehavior ->
            AppBar(
                title = state.path.lastOrNull()?.name ?: stringResource(TNKMR.strings.label_files),
                navigateUp = viewModel::up.takeIf { state.path.size > 1 },
                actions = {
                    AppBarActions(
                        persistentListOf(
                            AppBar.Action(
                                title = stringResource(MR.strings.action_webview_refresh),
                                icon = MaterialSymbols.Rounded.Refresh,
                                onClick = viewModel::refresh,
                            ),
                            AppBar.OverflowAction(
                                title = stringResource(TNKMR.strings.files_change_folder),
                                onClick = { pickFolder.launch(null) },
                            ),
                        ).let {
                            if (state.localSourceRoot) {
                                it
                            } else {
                                it.add(
                                    AppBar.OverflowAction(
                                        title = stringResource(TNKMR.strings.files_reset_folder),
                                        onClick = { viewModel.setRoot(null) },
                                    ),
                                )
                            }
                        },
                    )
                },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { contentPadding ->
        when {
            state.loading -> LoadingScreen(Modifier.padding(contentPadding))
            state.error || state.path.isEmpty() -> EmptyScreen(
                stringRes = TNKMR.strings.files_list_error,
                modifier = Modifier.padding(contentPadding),
                actions = persistentListOf(
                    EmptyScreenAction(
                        stringRes = TNKMR.strings.files_change_folder,
                        icon = MaterialSymbols.Rounded.Folder,
                        onClick = { pickFolder.launch(null) },
                    ),
                ),
            )
            state.entries.isEmpty() -> EmptyScreen(
                stringRes = TNKMR.strings.files_empty,
                modifier = Modifier.padding(contentPadding),
            )
            else -> LazyVerticalGrid(
                columns = GridCells.Adaptive(128.dp),
                contentPadding = contentPadding,
                horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
                modifier = Modifier.padding(horizontal = MaterialTheme.padding.small),
            ) {
                items(state.entries, key = { it.uri.toString() }) { entry ->
                    FileItem(
                        entry = entry,
                        onClick = { if (entry.directory) viewModel.enter(entry) else viewModel.open(entry) },
                    )
                }
            }
        }
    }
}

@Composable
private fun FileItem(entry: LocalBrowserFiles.Entry, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .padding(MaterialTheme.padding.extraSmall),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(MangaCover.Book.ratio)
                .clip(MaterialTheme.shapes.small)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            contentAlignment = Alignment.Center,
        ) {
            val fallback = when {
                entry.directory -> MaterialSymbols.Rounded.Folder
                entry.image -> MaterialSymbols.Rounded.Image
                else -> MaterialSymbols.Rounded.Book
            }
            SubcomposeAsyncImage(
                model = FileThumbnail(entry.uri, entry.name, entry.directory),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
                loading = { FileIcon(fallback) },
                error = { FileIcon(fallback) },
            )
        }
        Text(
            text = entry.name,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = MaterialTheme.padding.extraSmall),
        )
    }
}

@Composable
private fun FileIcon(icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth()) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(40.dp),
        )
    }
}
