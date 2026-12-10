package eu.kanade.presentation.browse.components

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import eu.kanade.domain.source.service.SourcePreferences
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.TriState
import tachiyomi.core.common.preference.getAndSet
import tachiyomi.i18n.MR
import tachiyomi.i18n.tnk.TNKMR
import tachiyomi.presentation.core.components.TriStateItem
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

/**
 * Tanukiyomi-specific file
 *
 * Filters the entries every source lists, on what's already loaded, so the source isn't asked again.
 */
@Composable
fun BrowseEntryFilterDialog(
    sourcePreferences: SourcePreferences,
    onDismissRequest: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(stringResource(TNKMR.strings.browse_entry_filter)) },
        text = {
            Column {
                FilterItem(stringResource(MR.strings.in_library), sourcePreferences.browseFilterInLibrary)
                FilterItem(stringResource(TNKMR.strings.browse_filter_started), sourcePreferences.browseFilterStarted)
                FilterItem(stringResource(TNKMR.strings.browse_filter_details), sourcePreferences.browseFilterDetails)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismissRequest) {
                Text(stringResource(MR.strings.action_ok))
            }
        },
    )
}

@Composable
private fun FilterItem(label: String, preference: Preference<TriState>) {
    val state by preference.collectAsState()
    TriStateItem(label = label, state = state, onClick = { preference.getAndSet { it.next() } })
}
