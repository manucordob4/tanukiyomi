package eu.kanade.presentation.browse

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import eu.kanade.tachiyomi.ui.reader.setting.ReadingMode
import tachiyomi.core.common.preference.Preference
import tachiyomi.domain.source.model.Source
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.RadioItem
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

/**
 * Tanukiyomi-specific file
 *
 * Picks the reading mode of the [source]'s entries that have none of their own.
 */
@Composable
fun SourceReadingModeDialog(
    source: Source,
    preference: Preference<Int>,
    onDismissRequest: () -> Unit,
) {
    val selected by preference.collectAsState()
    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(text = source.visualName) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                ReadingMode.entries.forEach { mode ->
                    RadioItem(
                        label = stringResource(mode.stringRes),
                        selected = mode.flagValue == selected,
                        onClick = {
                            preference.set(mode.flagValue)
                            onDismissRequest()
                        },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismissRequest) {
                Text(text = stringResource(MR.strings.action_cancel))
            }
        },
    )
}
