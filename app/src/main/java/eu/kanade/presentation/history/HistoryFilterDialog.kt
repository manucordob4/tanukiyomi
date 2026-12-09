// Adapted from https://github.com/komikku-app/komikku
// Copyright Cuong-Tran, Apache-2.0
package eu.kanade.presentation.history

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import eu.kanade.presentation.components.TabbedDialog
import eu.kanade.presentation.components.TabbedDialogPaddings
import tachiyomi.core.common.preference.getAndSet
import tachiyomi.domain.history.service.HistoryPreferences
import tachiyomi.i18n.MR
import tachiyomi.i18n.tnk.TNKMR
import tachiyomi.presentation.core.components.TriStateItem
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

/**
 * Tanukiyomi-specific file
 */
@Composable
fun HistoryFilterDialog(
    onDismissRequest: () -> Unit,
    historyPreferences: HistoryPreferences,
) {
    TabbedDialog(
        onDismissRequest = onDismissRequest,
        tabTitles = listOf(stringResource(MR.strings.action_filter)),
    ) {
        Column(modifier = Modifier.padding(vertical = TabbedDialogPaddings.Vertical)) {
            val filterUnfinishedEntry by historyPreferences.filterUnfinishedEntry.collectAsState()
            TriStateItem(
                label = stringResource(TNKMR.strings.action_filter_unfinished_entry),
                state = filterUnfinishedEntry,
                onClick = { historyPreferences.filterUnfinishedEntry.getAndSet { current -> current.next() } },
            )

            val filterUnfinishedChapter by historyPreferences.filterUnfinishedChapter.collectAsState()
            TriStateItem(
                label = stringResource(TNKMR.strings.action_filter_unfinished_chapter),
                state = filterUnfinishedChapter,
                onClick = { historyPreferences.filterUnfinishedChapter.getAndSet { current -> current.next() } },
            )
        }
    }
}
