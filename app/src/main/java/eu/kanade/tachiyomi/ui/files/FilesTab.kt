package eu.kanade.tachiyomi.ui.files

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.SubcomposeAsyncImage
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.AppBarActions
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.tachiyomi.ui.files.FilesViewModel.Root
import eu.kanade.tachiyomi.ui.reader.ReaderActivity
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import logcat.LogPriority
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Book
import mihon.icons.materialsymbols.rounded.Edit
import mihon.icons.materialsymbols.rounded.Folder
import mihon.icons.materialsymbols.rounded.Image
import mihon.icons.materialsymbols.rounded.Refresh
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.util.system.logcat
import tachiyomi.i18n.MR
import tachiyomi.i18n.tnk.TNKMR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.screens.EmptyScreenAction
import tachiyomi.presentation.core.screens.LoadingScreen
import tachiyomi.source.local.io.RemoteComicConnection
import tachiyomi.source.local.io.RemoteComicProtocol

/**
 * Tanukiyomi-specific file
 */
@Composable
fun FilesTab() {
    val context = LocalContext.current
    val viewModel = metroViewModel<FilesViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    var connecting by rememberSaveable { mutableStateOf<RemoteComicProtocol?>(null) }

    val pickFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        try {
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (e: SecurityException) {
            // The folder still opens, until the app restarts
            viewModel.logcat(LogPriority.WARN, e) { "No lasting access to $uri" }
        }
        viewModel.setDeviceFolder(uri)
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is FilesViewModel.Event.Read ->
                    context.startActivity(ReaderActivity.newIntent(context, event.mangaId, event.chapterId, event.page))
                is FilesViewModel.Event.OpenError ->
                    context.toast(context.stringResource(TNKMR.strings.files_open_error, event.name))
                is FilesViewModel.Event.ConnectionError ->
                    context.toast(context.stringResource(TNKMR.strings.files_connection_error, event.message))
                FilesViewModel.Event.InvalidAddress -> {
                    val example = connecting?.let(::addressExample).orEmpty()
                    context.toast(context.stringResource(TNKMR.strings.files_invalid_address, example))
                }
                FilesViewModel.Event.Connected -> connecting = null
            }
        }
    }

    BackHandler(enabled = state.path.size > 1, onBack = viewModel::up)

    val root = state.root
    val rootAction = when (root) {
        Root.Device -> EmptyScreenAction(
            stringRes = TNKMR.strings.files_change_folder,
            icon = MaterialSymbols.Rounded.Folder,
            onClick = { pickFolder.launch(null) },
        )
        is Root.Share -> EmptyScreenAction(
            stringRes = TNKMR.strings.files_edit_connection,
            icon = MaterialSymbols.Rounded.Edit,
            onClick = { connecting = root.protocol },
        )
    }
    val rootActions = persistentListOf(rootAction)
    Scaffold(
        topBar = { scrollBehavior ->
            AppBar(
                // The root folder's own name is an internal one, such as "local"
                title = if (state.path.size > 1) state.path.last().name else stringResource(TNKMR.strings.label_files),
                heavyTitle = state.path.size <= 1,
                navigateUp = viewModel::up.takeIf { state.path.size > 1 },
                actions = {
                    val actions = buildList {
                        add(
                            AppBar.Action(
                                title = stringResource(MR.strings.action_webview_refresh),
                                icon = MaterialSymbols.Rounded.Refresh,
                                onClick = viewModel::refresh,
                            ),
                        )
                        when (root) {
                            Root.Device -> {
                                add(
                                    AppBar.OverflowAction(
                                        title = stringResource(TNKMR.strings.files_change_folder),
                                        onClick = { pickFolder.launch(null) },
                                    ),
                                )
                                if (!state.localSourceRoot) {
                                    add(
                                        AppBar.OverflowAction(
                                            title = stringResource(TNKMR.strings.files_reset_folder),
                                            onClick = { viewModel.setDeviceFolder(null) },
                                        ),
                                    )
                                }
                            }
                            is Root.Share -> {
                                add(
                                    AppBar.OverflowAction(
                                        title = stringResource(TNKMR.strings.files_edit_connection),
                                        onClick = { connecting = root.protocol },
                                    ),
                                )
                                add(
                                    AppBar.OverflowAction(
                                        title = stringResource(TNKMR.strings.files_remove_connection),
                                        onClick = { viewModel.disconnect(root.protocol) },
                                    ),
                                )
                            }
                        }
                    }
                    AppBarActions(actions.toPersistentList())
                },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { contentPadding ->
        Column(modifier = Modifier.padding(contentPadding)) {
            RootChips(
                selected = root,
                onDevice = { viewModel.openRoot(Root.Device) },
                onShare = { protocol ->
                    if (protocol in state.connections) viewModel.openRoot(Root.Share(protocol)) else connecting = protocol
                },
            )
            Box(modifier = Modifier.fillMaxSize()) {
                when {
                    state.loading -> LoadingScreen()
                    state.error || state.path.isEmpty() -> EmptyScreen(
                        stringRes = TNKMR.strings.files_list_error,
                        actions = rootActions,
                    )
                    state.items.isEmpty() -> EmptyScreen(
                        stringRes = TNKMR.strings.files_empty,
                        actions = rootActions.takeIf { state.path.size <= 1 },
                    )
                    else -> LazyVerticalGrid(
                        columns = GridCells.Adaptive(128.dp),
                        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
                        verticalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
                        modifier = Modifier.padding(horizontal = MaterialTheme.padding.small),
                    ) {
                        items(state.items, key = { it.thumbnail.toString() }) { item ->
                            FileItem(
                                item = item,
                                onClick = { if (item.directory) viewModel.enter(item) else viewModel.open(item) },
                            )
                        }
                    }
                }
            }
        }
    }

    connecting?.let { protocol ->
        ConnectionDialog(
            protocol = protocol,
            saved = state.connections[protocol],
            busy = state.connecting,
            onDismiss = { connecting = null },
            onConnect = { address, username, password, domain ->
                viewModel.connect(protocol, address, username, password, domain)
            },
        )
    }
}

private val offeredShares = RemoteComicProtocol.entries

private fun addressExample(protocol: RemoteComicProtocol) = when (protocol) {
    RemoteComicProtocol.WebDav -> "https://nas.local/dav/comics"
    RemoteComicProtocol.Smb -> "smb://nas.local/share/comics"
}

@Composable
private fun RootChips(selected: Root, onDevice: () -> Unit, onShare: (RemoteComicProtocol) -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
        modifier = Modifier
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = MaterialTheme.padding.medium),
    ) {
        FilterChip(
            selected = selected == Root.Device,
            onClick = onDevice,
            label = { Text(stringResource(TNKMR.strings.files_device)) },
        )
        offeredShares.forEach { protocol ->
            FilterChip(
                selected = selected == Root.Share(protocol),
                onClick = { onShare(protocol) },
                label = { Text(protocol.label) },
            )
        }
    }
}

@Composable
private fun ConnectionDialog(
    protocol: RemoteComicProtocol,
    saved: RemoteComicConnection?,
    busy: Boolean,
    onDismiss: () -> Unit,
    onConnect: (address: String, username: String, password: String, domain: String) -> Unit,
) {
    var address by rememberSaveable { mutableStateOf(saved?.address.orEmpty()) }
    var username by rememberSaveable { mutableStateOf(saved?.username.orEmpty()) }
    // Not saved with the activity's state, which can be written to disk
    var password by remember { mutableStateOf(saved?.password.orEmpty()) }
    var domain by rememberSaveable { mutableStateOf(saved?.domain.orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(TNKMR.strings.files_connect, protocol.label)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small)) {
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text(stringResource(TNKMR.strings.files_address)) },
                    placeholder = { Text(addressExample(protocol)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text(stringResource(TNKMR.strings.files_username)) },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text(stringResource(TNKMR.strings.files_password)) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                )
                if (protocol == RemoteComicProtocol.Smb) {
                    OutlinedTextField(
                        value = domain,
                        onValueChange = { domain = it },
                        label = { Text(stringResource(TNKMR.strings.files_domain)) },
                        singleLine = true,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !busy && address.isNotBlank(),
                onClick = { onConnect(address, username, password, domain) },
            ) {
                Text(stringResource(MR.strings.action_ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(MR.strings.action_cancel))
            }
        },
    )
}

@Composable
private fun FileItem(item: FilesViewModel.Item, onClick: () -> Unit) {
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
                item.directory -> MaterialSymbols.Rounded.Folder
                item.image -> MaterialSymbols.Rounded.Image
                else -> MaterialSymbols.Rounded.Book
            }
            SubcomposeAsyncImage(
                model = item.thumbnail,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
                loading = { FileIcon(fallback) },
                error = { FileIcon(fallback) },
            )
        }
        Text(
            text = item.name,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = MaterialTheme.padding.extraSmall),
        )
    }
}

@Composable
private fun FileIcon(icon: ImageVector) {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth()) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(40.dp),
        )
    }
}
