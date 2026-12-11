package eu.kanade.tachiyomi.ui.browse.source

import androidx.activity.compose.BackHandler
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import eu.kanade.presentation.browse.SourceCategoriesDialog
import eu.kanade.presentation.browse.SourceOptionsDialog
import eu.kanade.presentation.browse.SourceReadingModeDialog
import eu.kanade.presentation.browse.SourcesScreen
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.TabContent
import eu.kanade.tachiyomi.ui.browse.source.browse.BrowseSourceViewModel.Listing
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import mihon.core.navigation.BrowseSourceRoute
import mihon.core.navigation.ExtensionDetailsRoute
import mihon.core.navigation.GlobalSearchRoute
import mihon.core.navigation.LocalNavigator
import mihon.core.navigation.SmartSearchConfig
import mihon.core.navigation.SmartSearchRoute
import mihon.core.navigation.SourceFeedRoute
import mihon.core.navigation.SourcePreferencesRoute
import mihon.core.navigation.SourcesFilterRoute
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.FilterList
import mihon.icons.materialsymbols.rounded.TravelExplore
import tachiyomi.i18n.MR
import tachiyomi.i18n.sy.SYMR
import tachiyomi.i18n.tnk.TNKMR
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun sourcesTab(
    // SY -->
    smartSearchConfig: SmartSearchConfig? = null,
    // SY <--
): TabContent {
    val navigator = LocalNavigator.current
    // SY -->
    val viewModel =
        assistedMetroViewModel<SourcesViewModel, SourcesViewModel.Factory> {
            create(smartSearchConfig = smartSearchConfig)
        }
    // SY <--
    val state by viewModel.state.collectAsStateWithLifecycle()
    // TNK -->
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val nsfwOnly by viewModel.nsfwOnly.collectAsStateWithLifecycle()
    // TNK <--

    return TabContent(
        // SY -->
        titleRes = when (smartSearchConfig == null) {
            true -> MR.strings.label_sources
            false -> SYMR.strings.find_in_another_source
        },
        // TNK -->
        searchEnabled = true,
        searchQuery = searchQuery,
        onChangeSearchQuery = viewModel::search,
        // TNK <--
        actions = listOf(
            AppBar.Action(
                title = stringResource(MR.strings.action_global_search),
                icon = MaterialSymbols.Rounded.TravelExplore,
                onClick = { navigator.push(GlobalSearchRoute(smartSearchConfig?.origTitle ?: "")) },
            ),
            // TNK -->
            AppBar.OverflowAction(
                title = stringResource(
                    if (nsfwOnly) TNKMR.strings.action_show_all_sources else TNKMR.strings.action_show_nsfw_sources_only,
                ),
                onClick = viewModel::toggleNsfwOnly,
            ),
            // TNK <--
        ).let {
            when (smartSearchConfig) {
                null -> {
                    it.plus(
                        AppBar.Action(
                            title = stringResource(MR.strings.action_filter),
                            icon = MaterialSymbols.Rounded.FilterList,
                            onClick = { navigator.push(SourcesFilterRoute) },
                        ),
                    )
                }
                else -> it
            }
        },
        // SY <--
        content = { contentPadding, snackbarHostState ->
            // TNK -->
            BackHandler(enabled = searchQuery != null) {
                viewModel.search(null)
            }
            // TNK <--

            SourcesScreen(
                state = state,
                contentPadding = contentPadding,
                onClickItem = { source, /* TNK --> */ tappedListing /* TNK <-- */ ->
                    // TNK -->
                    val openLatest = tappedListing == Listing.Popular &&
                        source.supportsLatest &&
                        viewModel.openLatestByDefault
                    val listing = if (openLatest) Listing.Latest else tappedListing
                    // TNK <--
                    // SY -->
                    val route = when {
                        smartSearchConfig != null -> SmartSearchRoute(source.id, smartSearchConfig)
                        listing == Listing.Popular && state.useNewSourceNavigation -> SourceFeedRoute(source.id)
                        else -> BrowseSourceRoute(source.id, listing.query)
                    }
                    navigator.push(route)
                    // SY <--
                },
                onClickPin = viewModel::togglePin,
                onLongClickItem = viewModel::showSourceDialog,
                // SY -->
                onLongClickCategoryHeader = { categoryId ->
                    navigator.push(GlobalSearchRoute(categoryId = categoryId))
                },
                // SY <--
            )

            // SY -->
            when (val dialog = state.dialog) {
                is SourcesViewModel.Dialog.SourceLongClick -> {
                    val source = dialog.source
                    // TNK -->
                    val extension = remember(source.id) { viewModel.extensionOf(source) }
                    // TNK <--
                    SourceOptionsDialog(
                        source = source,
                        onClickPin = {
                            viewModel.togglePin(source)
                            viewModel.closeDialog()
                        },
                        onClickDisable = {
                            viewModel.toggleSource(source)
                            viewModel.closeDialog()
                        },
                        onClickSetCategories = {
                            viewModel.showSourceCategoriesDialog(source)
                        },
                        onClickToggleDataSaver = {
                            viewModel.toggleExcludeFromDataSaver(source)
                            viewModel.closeDialog()
                        }.takeIf { state.dataSaverEnabled },
                        // TNK -->
                        onClickReadingMode = { viewModel.showSourceReadingModeDialog(source) },
                        onClickSettings = extension?.let {
                            {
                                viewModel.closeDialog()
                                val route = if (viewModel.isConfigurable(source, extension)) {
                                    SourcePreferencesRoute(source.id)
                                } else {
                                    ExtensionDetailsRoute(extension.pkgName)
                                }
                                navigator.push(route)
                            }
                        },
                        onClickUninstall = extension?.let { { viewModel.askToUninstall(it) } },
                        // TNK <--
                        onDismiss = viewModel::closeDialog,
                    )
                }
                is SourcesViewModel.Dialog.SourceCategories -> {
                    val source = dialog.source
                    SourceCategoriesDialog(
                        source = source,
                        categories = state.categories,
                        currentCategoryIds = state.assignments[source.id] ?: emptySet(),
                        onCreateCategory = { viewModel.createCategory(it) },
                        onClickCategories = { categoryIds ->
                            viewModel.setSourceCategories(source, categoryIds)
                            viewModel.closeDialog()
                        },
                        onDismissRequest = viewModel::closeDialog,
                    )
                }
                // TNK -->
                is SourcesViewModel.Dialog.SourceReadingMode -> {
                    val source = dialog.source
                    SourceReadingModeDialog(
                        source = source,
                        preference = remember(source.id) { viewModel.sourceReadingMode(source) },
                        onDismissRequest = viewModel::closeDialog,
                    )
                }
                is SourcesViewModel.Dialog.UninstallExtension -> AlertDialog(
                    onDismissRequest = viewModel::closeDialog,
                    title = { Text(text = dialog.extension.name) },
                    text = { Text(text = stringResource(TNKMR.strings.uninstall_extension_confirm)) },
                    confirmButton = {
                        TextButton(onClick = { viewModel.uninstall(dialog.extension) }) {
                            Text(text = stringResource(MR.strings.ext_uninstall))
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = viewModel::closeDialog) {
                            Text(text = stringResource(MR.strings.action_cancel))
                        }
                    },
                )
                // TNK <--
                null -> Unit
            }
            // SY <--

            val internalErrString = stringResource(MR.strings.internal_error)
            val invalidCategoryString = stringResource(SYMR.strings.invalid_category_name)
            LaunchedEffect(Unit) {
                viewModel.events.collectLatest { event ->
                    when (event) {
                        SourcesViewModel.Event.FailedFetchingSources -> {
                            launch { snackbarHostState.showSnackbar(internalErrString) }
                        }
                        SourcesViewModel.Event.InvalidCategoryName -> {
                            launch { snackbarHostState.showSnackbar(invalidCategoryString) }
                        }
                    }
                }
            }
        },
    )
}
