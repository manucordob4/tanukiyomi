// Adapted from https://github.com/komikku-app/komikku
// Copyright Cuong-Tran, Apache-2.0

package eu.kanade.presentation.browse.components

import androidx.activity.compose.BackHandler
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import eu.kanade.presentation.category.components.ChangeCategoryDialog
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.AppBarActions
import eu.kanade.presentation.manga.DuplicateMangaDialog
import eu.kanade.tachiyomi.ui.browse.BulkFavoriteViewModel
import eu.kanade.tachiyomi.ui.browse.BulkFavoriteViewModel.Dialog
import mihon.core.navigation.CategoryRoute
import mihon.core.navigation.LocalNavigator
import mihon.core.navigation.MangaRoute
import mihon.feature.migration.dialog.MigrateMangaDialog
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.FlipToBack
import mihon.icons.materialsymbols.rounded.SelectAll
import mihon.icons.materialsymbols.roundedfilled.CheckBox
import mihon.icons.materialsymbols.roundedfilled.Favorite
import tachiyomi.i18n.MR
import tachiyomi.i18n.tnk.TNKMR
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Tanukiyomi-specific file
 *
 * Dialogs of [BulkFavoriteViewModel], and leaving selection mode on back.
 */
@Composable
fun BulkFavoriteDialogs(viewModel: BulkFavoriteViewModel) {
    val navigator = LocalNavigator.current
    val state by viewModel.state.collectAsState()

    BackHandler(enabled = state.selectionMode) {
        viewModel.toggleSelectionMode(false)
    }

    when (val dialog = state.dialog) {
        is Dialog.ChangeCategory -> ChangeCategoryDialog(
            initialSelection = dialog.initialSelection,
            onDismissRequest = viewModel::dismissDialog,
            onEditCategories = {
                viewModel.dismissDialog()
                navigator.push(CategoryRoute)
            },
            onConfirm = { include, exclude -> viewModel.setCategories(dialog.mangas, include, exclude) },
        )
        is Dialog.AddDuplicateManga -> DuplicateMangaDialog(
            duplicates = dialog.duplicates,
            onDismissRequest = viewModel::dismissDialog,
            onConfirm = { viewModel.addToLibrary(dialog.manga) },
            onOpenManga = { navigator.push(MangaRoute(it.id)) },
            onMigrate = { viewModel.showMigrateDialog(dialog.manga, it, continueFrom = null) },
        )
        is Dialog.BulkDuplicate -> DuplicateMangaDialog(
            duplicates = dialog.duplicates,
            onDismissRequest = viewModel::dismissDialog,
            onConfirm = { viewModel.addSelectionToLibrary(dialog.index + 1) },
            onOpenManga = { navigator.push(MangaRoute(it.id)) },
            onMigrate = { viewModel.showMigrateDialog(dialog.manga, it, continueFrom = dialog.index) },
            targetTitle = dialog.manga.title,
            onAllowAllDuplicates = viewModel::allowAllDuplicates,
            onSkipDuplicate = { viewModel.skipDuplicate(dialog.manga, dialog.index) },
            onSkipAllDuplicates = { viewModel.skipAllDuplicates(dialog.index) },
        )
        is Dialog.Migrate -> MigrateMangaDialog(
            current = dialog.current,
            target = dialog.target,
            // Initiated from the context of [dialog.target] so we show [dialog.current].
            onClickTitle = { navigator.push(MangaRoute(dialog.current.id)) },
            onDismissRequest = viewModel::dismissDialog,
            onComplete = {
                val continueFrom = dialog.continueFrom
                if (continueFrom != null) {
                    viewModel.onMigrated(dialog.target, continueFrom)
                } else {
                    viewModel.dismissDialog()
                }
            },
        )
        is Dialog.RemoveManga -> RemoveMangaDialog(
            onDismissRequest = viewModel::dismissDialog,
            onConfirm = { viewModel.removeFromLibrary(dialog.manga) },
            mangaToRemove = dialog.manga,
        )
        is Dialog.AddOrHide -> AlertDialog(
            onDismissRequest = viewModel::dismissDialog,
            title = { Text(text = dialog.manga.title) },
            confirmButton = {
                TextButton(onClick = { viewModel.toggleLibrary(dialog.manga) }) {
                    Text(text = stringResource(MR.strings.add_to_library))
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.hide(dialog.manga) }) {
                    Text(text = stringResource(TNKMR.strings.action_hide_series))
                }
            },
        )
        null -> {}
    }
}

/** Toolbar shown instead of a screen's own while entries are being selected. */
@Composable
fun BulkSelectionToolbar(
    selectedCount: Int,
    isRunning: Boolean,
    onClickClearSelection: () -> Unit,
    onClickAddToLibrary: () -> Unit,
    onClickSelectAll: () -> Unit,
    onClickInvertSelection: () -> Unit,
) {
    AppBar(
        titleContent = { Text(text = "$selectedCount") },
        actions = {
            AppBarActions(
                listOf(
                    AppBar.Action(
                        title = stringResource(MR.strings.action_select_all),
                        icon = MaterialSymbols.Rounded.SelectAll,
                        onClick = onClickSelectAll,
                    ),
                    AppBar.Action(
                        title = stringResource(MR.strings.action_select_inverse),
                        icon = MaterialSymbols.Rounded.FlipToBack,
                        onClick = onClickInvertSelection,
                    ),
                    AppBar.Action(
                        title = stringResource(MR.strings.add_to_library),
                        icon = MaterialSymbols.RoundedFilled.Favorite,
                        onClick = onClickAddToLibrary,
                        enabled = selectedCount > 0 && !isRunning,
                    ),
                ),
            )
        },
        isActionMode = true,
        onCancelActionMode = onClickClearSelection,
    )
}

/** Toolbar action that starts selecting entries. */
@Composable
fun bulkSelectAction(onClick: () -> Unit): AppBar.Action {
    return AppBar.Action(
        title = stringResource(TNKMR.strings.action_bulk_select),
        icon = MaterialSymbols.RoundedFilled.CheckBox,
        onClick = onClick,
    )
}
