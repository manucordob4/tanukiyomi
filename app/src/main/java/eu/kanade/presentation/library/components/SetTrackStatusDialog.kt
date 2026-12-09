package eu.kanade.presentation.library.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import eu.kanade.presentation.track.TrackStatusSelector
import eu.kanade.presentation.track.components.TrackLogoIcon
import eu.kanade.tachiyomi.data.track.Tracker
import tachiyomi.i18n.MR
import tachiyomi.i18n.sy.SYMR
import tachiyomi.i18n.tnk.TNKMR
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Tanukiyomi-specific file
 *
 * Picks a tracker, skipped when there is only one, then the status to set on it.
 */
@Composable
fun SetTrackStatusDialog(
    trackers: List<Tracker>,
    onDismissRequest: () -> Unit,
    onConfirm: (Tracker, Long) -> Unit,
) {
    var selectedTrackerId by rememberSaveable { mutableStateOf(trackers.singleOrNull()?.id) }
    val selectedTracker = trackers.find { it.id == selectedTrackerId }

    if (selectedTracker == null) {
        TrackerPickerDialog(trackers, onDismissRequest, onPick = { selectedTrackerId = it.id })
        return
    }

    var status by rememberSaveable(selectedTracker.id) { mutableStateOf<Long?>(null) }
    Dialog(onDismissRequest = onDismissRequest) {
        // The selector is only the dialog's content; sheets elsewhere give it its background
        Surface(
            shape = AlertDialogDefaults.shape,
            color = AlertDialogDefaults.containerColor,
            tonalElevation = AlertDialogDefaults.TonalElevation,
        ) {
            TrackStatusSelector(
                // No tracker uses -1 as a status, so nothing shows as selected
                selection = status ?: -1L,
                onSelectionChange = { status = it },
                selections = remember(selectedTracker) {
                    selectedTracker.getStatusList().associateWith { selectedTracker.getStatus(it) }
                },
                onConfirm = {
                    status?.let { onConfirm(selectedTracker, it) }
                    onDismissRequest()
                },
                onDismissRequest = onDismissRequest,
                confirmEnabled = status != null,
            )
        }
    }
}

@Composable
fun TrackerPickerDialog(
    trackers: List<Tracker>,
    onDismissRequest: () -> Unit,
    onPick: (Tracker) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = {
            TextButton(onClick = onDismissRequest) {
                Text(stringResource(MR.strings.action_cancel))
            }
        },
        title = { Text(stringResource(SYMR.strings.select_tracker)) },
        text = {
            if (trackers.isEmpty()) {
                Text(stringResource(TNKMR.strings.tracker_picker_none_logged_in))
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    trackers.forEach {
                        TrackLogoIcon(it, onClick = { onPick(it) })
                    }
                }
            }
        },
    )
}
