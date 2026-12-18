package eu.kanade.presentation.reader.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import eu.kanade.tachiyomi.ui.reader.setting.ReaderProfile
import eu.kanade.tachiyomi.ui.reader.setting.ReaderSettingsViewModel
import eu.kanade.tachiyomi.ui.reader.setting.assignedTo
import eu.kanade.tachiyomi.ui.reader.setting.readerProfileKey
import mihon.app.di.appGraph
import tachiyomi.i18n.MR
import tachiyomi.i18n.tnk.TNKMR
import tachiyomi.presentation.core.components.RadioItem
import tachiyomi.presentation.core.components.SettingsDropdown
import tachiyomi.presentation.core.components.SettingsItemsPaddings
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

/**
 * Tanukiyomi-specific file
 *
 * The profile the open series reads with, and a way to save the current settings as a new one.
 */
@Composable
internal fun ColumnScope.ReaderProfileItems(viewModel: ReaderSettingsViewModel) {
    val profiles by viewModel.profiles.collectAsState()
    val activeProfile by viewModel.preferences.activeProfile.collectAsState()
    var showSaveDialog by rememberSaveable { mutableStateOf(false) }

    SettingsDropdown(
        label = stringResource(TNKMR.strings.reader_profile_title),
        options = listOf(stringResource(TNKMR.strings.reader_profile_none)) + profiles.map { it.name },
        selectedIndex = profiles.indexOfFirst { it.id == activeProfile?.id } + 1,
        onSelect = { index -> viewModel.setProfile(profiles.getOrNull(index - 1)?.id) },
    )
    activeProfile?.let {
        Text(
            text = stringResource(TNKMR.strings.reader_profile_edits_hint, it.name),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = SettingsItemsPaddings.Horizontal),
        )
    }
    TextButton(
        onClick = { showSaveDialog = true },
        modifier = Modifier.padding(horizontal = SettingsItemsPaddings.Horizontal / 2),
    ) {
        Text(stringResource(TNKMR.strings.reader_profile_save_current))
    }

    if (showSaveDialog) {
        ReaderProfileNameDialog(
            title = stringResource(TNKMR.strings.reader_profile_save_current),
            initialName = "",
            onDismissRequest = { showSaveDialog = false },
            onConfirm = viewModel::saveAsProfile,
        )
    }
}

/**
 * Asks for a profile's name; [onDelete], when given, also offers to delete it.
 */
@Composable
fun ReaderProfileNameDialog(
    title: String,
    initialName: String,
    onDismissRequest: () -> Unit,
    onConfirm: (String) -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    var name by rememberSaveable { mutableStateOf(initialName) }
    var confirmingDelete by rememberSaveable { mutableStateOf(false) }
    if (confirmingDelete && onDelete != null) {
        AlertDialog(
            onDismissRequest = onDismissRequest,
            text = { Text(stringResource(TNKMR.strings.reader_profile_delete_confirm, initialName)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDelete()
                        onDismissRequest()
                    },
                ) {
                    Text(stringResource(MR.strings.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissRequest) {
                    Text(stringResource(MR.strings.action_cancel))
                }
            },
        )
        return
    }
    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(TNKMR.strings.reader_profile_name)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank(),
                onClick = {
                    onConfirm(name.trim())
                    onDismissRequest()
                },
            ) {
                Text(stringResource(MR.strings.action_save))
            }
        },
        dismissButton = {
            if (onDelete != null) {
                TextButton(onClick = { confirmingDelete = true }) {
                    Text(stringResource(MR.strings.action_delete))
                }
            }
            TextButton(onClick = onDismissRequest) {
                Text(stringResource(MR.strings.action_cancel))
            }
        },
    )
}

/**
 * Picks the profile the series with [source] and [url] reads with.
 */
@Composable
fun SeriesReaderProfileDialog(source: Long, url: String, onDismissRequest: () -> Unit) {
    val context = LocalContext.current
    val preferences = remember { context.appGraph.readerPreferences }
    val profiles by preferences.readerProfiles.collectAsState()
    val assignments by preferences.readerProfileAssignments.collectAsState()
    val seriesKey = readerProfileKey(source, url)
    ReaderProfilePickerDialog(
        profiles = profiles,
        selectedId = profiles.assignedTo(assignments, seriesKey)?.id,
        onSelect = { preferences.assignReaderProfile(seriesKey, it) },
        onDismissRequest = onDismissRequest,
    )
}

/**
 * Picks a profile, null for the global settings.
 */
@Composable
private fun ReaderProfilePickerDialog(
    profiles: List<ReaderProfile>,
    selectedId: String?,
    onSelect: (String?) -> Unit,
    onDismissRequest: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(stringResource(TNKMR.strings.reader_profile_title)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                if (profiles.isEmpty()) {
                    Text(stringResource(TNKMR.strings.reader_profile_empty))
                    return@Column
                }
                val options = listOf(null to stringResource(TNKMR.strings.reader_profile_none)) +
                    profiles.map { it.id to it.name }
                options.forEach { (id, name) ->
                    RadioItem(
                        label = name,
                        selected = id == selectedId,
                        onClick = {
                            onSelect(id)
                            onDismissRequest()
                        },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismissRequest) {
                Text(stringResource(MR.strings.action_cancel))
            }
        },
    )
}
