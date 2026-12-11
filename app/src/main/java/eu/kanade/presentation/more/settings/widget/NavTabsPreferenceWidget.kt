package eu.kanade.presentation.more.settings.widget

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.domain.ui.model.NavTab
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.ArrowDownward
import mihon.icons.materialsymbols.rounded.ArrowUpward
import tachiyomi.i18n.MR
import tachiyomi.i18n.tnk.TNKMR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

/**
 * Tanukiyomi-specific file
 * Shows or hides each main tab in the navigation bar and moves it along the bar.
 */
@Composable
fun NavTabsPreferenceWidget(uiPreferences: UiPreferences) {
    val order by uiPreferences.navTabOrder.collectAsState()
    Column {
        order.forEachIndexed { index, tab ->
            key(tab) {
                val shownPreference = uiPreferences.showNavTab(tab)
                val shown by shownPreference.collectAsState()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { uiPreferences.navTabOrder.set(order.move(index, index - 1)) },
                        enabled = index > 0,
                    ) {
                        Icon(
                            imageVector = MaterialSymbols.Rounded.ArrowUpward,
                            contentDescription = stringResource(TNKMR.strings.action_move_up),
                        )
                    }
                    IconButton(
                        onClick = { uiPreferences.navTabOrder.set(order.move(index, index + 1)) },
                        enabled = index < order.lastIndex,
                    ) {
                        Icon(
                            imageVector = MaterialSymbols.Rounded.ArrowDownward,
                            contentDescription = stringResource(TNKMR.strings.action_move_down),
                        )
                    }
                    SwitchPreferenceWidget(
                        modifier = Modifier.weight(1f),
                        title = stringResource(tab.titleRes),
                        checked = shown,
                        onCheckedChanged = shownPreference::set,
                    )
                }
            }
        }
    }
}

private val NavTab.titleRes
    get() = when (this) {
        NavTab.LIBRARY -> MR.strings.label_library
        NavTab.UPDATES -> MR.strings.label_recent_updates
        NavTab.HISTORY -> MR.strings.label_recent_manga
        NavTab.BROWSE -> MR.strings.browse
        NavTab.FILES -> TNKMR.strings.label_files
    }

private fun List<NavTab>.move(from: Int, to: Int): List<NavTab> = toMutableList().apply { add(to, removeAt(from)) }
