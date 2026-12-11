package eu.kanade.tachiyomi.ui.today

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.result.LocalResultEventBus
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.today.TodayScreen
import eu.kanade.tachiyomi.ui.home.TabEvent
import eu.kanade.tachiyomi.ui.home.TopLevelRoute
import eu.kanade.tachiyomi.ui.main.MainActivity
import eu.kanade.tachiyomi.ui.reader.ReaderActivity
import kotlinx.coroutines.flow.collectLatest
import mihon.core.navigation.GlobalSearchRoute
import mihon.core.navigation.LocalNavigator
import mihon.core.navigation.MangaRoute
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR

/**
 * Tanukiyomi-specific file
 */
@Composable
fun TodayTab() {
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    val resultEventBus = LocalResultEventBus.current
    val snackbarHostState = remember { SnackbarHostState() }

    val viewModel = metroViewModel<TodayViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()

    TodayScreen(
        state = state,
        snackbarHostState = snackbarHostState,
        onClickSearch = { navigator.push(GlobalSearchRoute()) },
        onClickResume = viewModel::resume,
        onClickManga = { navigator.push(MangaRoute(it)) },
        onClickHistory = { navigator.push(TopLevelRoute.History) },
        onClickChapter = { context.startActivity(ReaderActivity.newIntent(context, it.mangaId, it.chapterId)) },
        onClickAllUpdates = { resultEventBus.sendResult<TabEvent>(TabEvent.Updates) },
        onClickBrowse = { resultEventBus.sendResult<TabEvent>(TabEvent.Browse()) },
    )

    // Back from the reader, or on a new day
    LifecycleResumeEffect(Unit) {
        viewModel.refreshReadingWeek()
        onPauseOrDispose {}
    }

    LaunchedEffect(state.loaded) {
        if (state.loaded) {
            (context as? MainActivity)?.ready = true
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collectLatest { event ->
            when (event) {
                is TodayViewModel.Event.OpenChapter -> {
                    val chapter = event.chapter
                    if (chapter != null) {
                        context.startActivity(ReaderActivity.newIntent(context, chapter.mangaId, chapter.id))
                    } else {
                        snackbarHostState.showSnackbar(context.stringResource(MR.strings.no_next_chapter))
                    }
                }
            }
        }
    }
}
