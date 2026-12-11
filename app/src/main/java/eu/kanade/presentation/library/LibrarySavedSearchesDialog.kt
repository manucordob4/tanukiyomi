package eu.kanade.presentation.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Delete
import tachiyomi.i18n.MR
import tachiyomi.i18n.sy.SYMR
import tachiyomi.i18n.tnk.TNKMR
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Tanukiyomi-specific file
 */
@Composable
fun LibrarySavedSearchesDialog(
    savedSearches: Set<String>,
    currentQuery: String?,
    onDismissRequest: () -> Unit,
    onLoad: (String) -> Unit,
    onSave: (String) -> Unit,
    onDelete: (String) -> Unit,
) {
    val queryToSave = currentQuery?.trim()?.takeIf { it.isNotEmpty() && it !in savedSearches }
    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(stringResource(SYMR.strings.saved_searches)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                if (savedSearches.isEmpty()) {
                    Text(
                        text = stringResource(TNKMR.strings.saved_searches_empty),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                savedSearches.sortedWith(String.CASE_INSENSITIVE_ORDER).forEach { query ->
                    ListItem(
                        modifier = Modifier.clickable {
                            onLoad(query)
                            onDismissRequest()
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = { Text(query, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                        trailingContent = {
                            IconButton(onClick = { onDelete(query) }) {
                                Icon(
                                    imageVector = MaterialSymbols.Rounded.Delete,
                                    contentDescription = stringResource(MR.strings.action_delete),
                                )
                            }
                        },
                    )
                }
            }
        },
        confirmButton = {
            if (queryToSave != null) {
                TextButton(onClick = { onSave(queryToSave) }) {
                    Text(stringResource(TNKMR.strings.action_save_search))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismissRequest) {
                Text(stringResource(MR.strings.action_close))
            }
        },
    )
}
