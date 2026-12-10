package eu.kanade.tachiyomi.ui.stats

import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.AppBarActions
import eu.kanade.presentation.components.ExpressiveAppBar
import eu.kanade.presentation.more.stats.StatsScreenContent
import eu.kanade.presentation.more.stats.StatsScreenState
import mihon.core.navigation.LocalNavigator
import tachiyomi.i18n.MR
import tachiyomi.i18n.sy.SYMR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.LoadingScreen

@Composable
fun StatsScreen() {
    val navigator = LocalNavigator.current

    val viewModel = metroViewModel<StatsViewModel>()
    val state by viewModel.state.collectAsState()

    Scaffold(
        // TNK -->
        topBarScrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(),
        // TNK <--
        topBar = { scrollBehavior ->
            /* TNK --> */ ExpressiveAppBar /* TNK <-- */(
                title = stringResource(MR.strings.label_stats),
                navigateUp = navigator::pop,
                scrollBehavior = scrollBehavior,
                // SY -->
                actions = {
                    val allRead by viewModel.allRead.collectAsState()
                    AppBarActions(
                        listOf(
                            AppBar.OverflowAction(
                                title = if (allRead) {
                                    stringResource(SYMR.strings.ignore_non_library_entries)
                                } else {
                                    stringResource(SYMR.strings.include_all_read_entries)
                                },
                                onClick = viewModel::toggleReadManga,
                            ),
                        ),
                    )
                },
                // SY <--
            )
        },
    ) { paddingValues ->
        if (state is StatsScreenState.Loading) {
            LoadingScreen()
            return@Scaffold
        }

        StatsScreenContent(
            state = /* SY --> */state as? StatsScreenState.Success ?: return@Scaffold, /* SY <-- */
            paddingValues = paddingValues,
        )
    }
}
