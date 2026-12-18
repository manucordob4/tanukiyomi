package eu.kanade.presentation.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import eu.kanade.presentation.category.components.CategoryCreateDialog
import eu.kanade.presentation.category.components.CategoryRenameDialog
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.ArrowDownward
import mihon.icons.materialsymbols.rounded.ArrowUpward
import mihon.icons.materialsymbols.rounded.Delete
import tachiyomi.domain.library.model.SmartCollection
import tachiyomi.i18n.MR
import tachiyomi.i18n.tnk.TNKMR
import tachiyomi.presentation.core.i18n.stringResource
import java.util.UUID

/**
 * Tanukiyomi-specific file
 * Saves the library search as a smart collection, and renames, reorders and deletes the saved ones.
 *
 * @param showsInLibrary false when the library is grouped by something other than categories, which hides the
 * collections' pages.
 */
@Composable
fun SmartCollectionsDialog(
    collections: List<SmartCollection>,
    currentQuery: String?,
    showsInLibrary: Boolean,
    onDismissRequest: () -> Unit,
    onChange: (List<SmartCollection>) -> Unit,
) {
    var isSaving by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<SmartCollection?>(null) }
    var deleting by remember { mutableStateOf<SmartCollection?>(null) }
    val queryToSave = currentQuery?.trim()?.takeIf { it.isNotEmpty() }
    val names = collections.map { it.name }

    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(stringResource(TNKMR.strings.smart_collection_title)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                if (collections.isEmpty()) {
                    Text(
                        text = stringResource(TNKMR.strings.smart_collection_empty),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else if (!showsInLibrary) {
                    Text(
                        text = stringResource(TNKMR.strings.smart_collection_grouping_hint),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                collections.forEachIndexed { index, collection ->
                    ListItem(
                        modifier = Modifier.clickable { renaming = collection },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = { Text(collection.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        supportingContent = {
                            Text(collection.query, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        },
                        trailingContent = {
                            Row {
                                IconButton(
                                    onClick = { onChange(collections.move(index, index - 1)) },
                                    enabled = index > 0,
                                ) {
                                    Icon(
                                        imageVector = MaterialSymbols.Rounded.ArrowUpward,
                                        contentDescription = stringResource(TNKMR.strings.action_move_up),
                                    )
                                }
                                IconButton(
                                    onClick = { onChange(collections.move(index, index + 1)) },
                                    enabled = index < collections.lastIndex,
                                ) {
                                    Icon(
                                        imageVector = MaterialSymbols.Rounded.ArrowDownward,
                                        contentDescription = stringResource(TNKMR.strings.action_move_down),
                                    )
                                }
                                IconButton(onClick = { deleting = collection }) {
                                    Icon(
                                        imageVector = MaterialSymbols.Rounded.Delete,
                                        contentDescription = stringResource(MR.strings.action_delete),
                                    )
                                }
                            }
                        },
                    )
                }
            }
        },
        confirmButton = {
            if (queryToSave != null) {
                TextButton(onClick = { isSaving = true }) {
                    Text(stringResource(TNKMR.strings.smart_collection_action_save))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismissRequest) {
                Text(stringResource(MR.strings.action_close))
            }
        },
    )

    if (isSaving && queryToSave != null) {
        CategoryCreateDialog(
            onDismissRequest = { isSaving = false },
            onCreate = { name ->
                onChange(collections + SmartCollection(uid = UUID.randomUUID().toString(), name = name, query = queryToSave))
            },
            categories = names,
            title = stringResource(TNKMR.strings.smart_collection_action_save),
            extraMessage = queryToSave,
            alreadyExistsError = TNKMR.strings.smart_collection_exists,
        )
    }

    renaming?.let { collection ->
        CategoryRenameDialog(
            onDismissRequest = { renaming = null },
            onRename = { name ->
                onChange(collections.map { if (it.uid == collection.uid) it.copy(name = name) else it })
            },
            categories = names,
            category = collection.name,
            title = stringResource(TNKMR.strings.smart_collection_rename),
        )
    }

    deleting?.let { collection ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(stringResource(MR.strings.action_delete)) },
            text = { Text(stringResource(TNKMR.strings.smart_collection_delete_confirm, collection.name)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onChange(collections.filterNot { it.uid == collection.uid })
                        deleting = null
                    },
                ) {
                    Text(stringResource(MR.strings.action_ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { deleting = null }) {
                    Text(stringResource(MR.strings.action_cancel))
                }
            },
        )
    }
}

private fun List<SmartCollection>.move(from: Int, to: Int): List<SmartCollection> =
    toMutableList().apply { add(to, removeAt(from)) }
