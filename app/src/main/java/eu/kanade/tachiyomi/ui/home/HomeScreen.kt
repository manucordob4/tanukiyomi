package eu.kanade.tachiyomi.ui.home

import androidx.compose.animation.graphics.res.animatedVectorResource
import androidx.compose.animation.graphics.res.rememberAnimatedVectorPainter
import androidx.compose.animation.graphics.vector.AnimatedImageVector
import androidx.compose.animation.togetherWith
import androidx.compose.material3.Badge
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.navigation3.runtime.NavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.result.LocalResultEventBus
import androidx.navigation3.runtime.result.ResultEffect
import eu.kanade.core.preference.asState
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.domain.ui.model.BrowseNavLongPress
import eu.kanade.domain.ui.model.NavTab
import eu.kanade.domain.ui.model.RecentsNavLongPress
import eu.kanade.presentation.components.FloatingNavItem
import eu.kanade.presentation.components.FloatingNavigationLayout
import eu.kanade.presentation.util.rememberAnimatedVectorPainter
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.ui.browse.BrowseShowExtensionsEvent
import eu.kanade.tachiyomi.ui.browse.BrowseTab
import eu.kanade.tachiyomi.ui.browse.FeedRefreshEvent
import eu.kanade.tachiyomi.ui.files.FilesTab
import eu.kanade.tachiyomi.ui.library.LibrarySearchEvent
import eu.kanade.tachiyomi.ui.library.LibraryTab
import eu.kanade.tachiyomi.ui.more.MoreTab
import eu.kanade.tachiyomi.ui.reader.ReaderActivity
import eu.kanade.tachiyomi.ui.today.TodayTab
import eu.kanade.tachiyomi.ui.updates.UpdatesTab
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import mihon.app.di.appGraph
import mihon.core.navigation.DownloadQueueRoute
import mihon.core.navigation.GlobalSearchRoute
import mihon.core.navigation.LocalNavigator
import mihon.core.navigation.MangaRoute
import mihon.core.navigation.Navigator
import mihon.core.navigation.NavigatorDisplay
import mihon.core.navigation.predictiveBackPop
import mihon.core.navigation.rememberNavigator
import mihon.core.navigation.rememberPredictiveBackNavEntryDecorator
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Folder
import mihon.icons.materialsymbols.roundedfilled.Folder
import mihon.icons.sy.materialsymbols.SYMaterialSymbols
import mihon.icons.sy.materialsymbols.rounded.LightMode
import mihon.icons.sy.materialsymbols.roundedfilled.LightMode
import mihon.presentation.core.util.isTabletUi
import soup.compose.material.motion.animation.materialFadeThroughIn
import soup.compose.material.motion.animation.materialFadeThroughOut
import tachiyomi.i18n.MR
import tachiyomi.i18n.tnk.TNKMR
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

@Serializable
sealed interface TopLevelRoute : NavKey {

    val reselectEventKey: String
        get() = "TabReselectEvent:$this"

    @Composable
    fun options(isSelected: Boolean): TabOptions

    @Serializable
    data object Library : TopLevelRoute {
        @Composable
        override fun options(isSelected: Boolean): TabOptions {
            val image = AnimatedImageVector.animatedVectorResource(R.drawable.animated_library)
            return TabOptions(
                title = stringResource(MR.strings.label_library),
                icon = rememberAnimatedVectorPainter(image, isSelected),
            )
        }
    }

    @Serializable
    data object Updates : TopLevelRoute {
        @Composable
        override fun options(isSelected: Boolean): TabOptions {
            val image = AnimatedImageVector.animatedVectorResource(R.drawable.animated_updates)
            return TabOptions(
                title = stringResource(MR.strings.label_recent_updates),
                icon = rememberAnimatedVectorPainter(image, isSelected),
            )
        }
    }

    @Serializable
    data object History : TopLevelRoute {
        @Composable
        override fun options(isSelected: Boolean): TabOptions {
            val image = AnimatedImageVector.animatedVectorResource(R.drawable.animated_history)
            return TabOptions(
                title = stringResource(MR.strings.label_recent_manga),
                icon = rememberAnimatedVectorPainter(image, isSelected),
            )
        }
    }

    @Serializable
    data object Browse : TopLevelRoute {
        @Composable
        override fun options(isSelected: Boolean): TabOptions {
            val enter = AnimatedImageVector.animatedVectorResource(R.drawable.animated_browse_enter)
            val exit = AnimatedImageVector.animatedVectorResource(R.drawable.animated_browse_exit)
            return TabOptions(
                title = stringResource(MR.strings.browse),
                icon = rememberAnimatedVectorPainter(enter, exit, isSelected),
            )
        }
    }

    // TNK -->
    @Serializable
    data object Today : TopLevelRoute {
        @Composable
        override fun options(isSelected: Boolean): TabOptions {
            return TabOptions(
                title = stringResource(MR.strings.relative_time_today),
                icon = rememberVectorPainter(
                    if (isSelected) SYMaterialSymbols.RoundedFilled.LightMode else SYMaterialSymbols.Rounded.LightMode,
                ),
            )
        }
    }

    @Serializable
    data object Files : TopLevelRoute {
        @Composable
        override fun options(isSelected: Boolean): TabOptions {
            return TabOptions(
                title = stringResource(TNKMR.strings.label_files),
                icon = rememberVectorPainter(
                    if (isSelected) MaterialSymbols.RoundedFilled.Folder else MaterialSymbols.Rounded.Folder,
                ),
            )
        }
    }
    // TNK <--

    @Serializable
    data object More : TopLevelRoute {
        @Composable
        override fun options(isSelected: Boolean): TabOptions {
            val enter = AnimatedImageVector.animatedVectorResource(R.drawable.animated_more_enter)
            val exit = AnimatedImageVector.animatedVectorResource(R.drawable.animated_more_exit)
            return TabOptions(
                title = stringResource(MR.strings.label_more),
                icon = rememberAnimatedVectorPainter(enter, exit, isSelected),
            )
        }
    }
}

@Composable
fun HomeScreen() {
    val tabNavigator = rememberNavigator(/* TNK --> */ rememberStartTab() /* TNK <-- */)
    val navigator = LocalNavigator.current

    // SY -->
    val scope = rememberCoroutineScope()
    val uiPreferences = LocalContext.current.appGraph.uiPreferences
    val alwaysShowLabel by remember { uiPreferences.bottomBarLabels.asState(scope) }
    // TNK -->
    val iconsOnly by remember { uiPreferences.navIconsOnly.asState(scope) }
    // TNK <--
    // SY <--
    // TNK -->
    val context = LocalContext.current
    val browseNavLongPress by remember { uiPreferences.browseNavLongPress.asState(scope) }
    val recentsNavLongPress by remember { uiPreferences.recentsNavLongPress.asState(scope) }
    val shownTabs by remember { uiPreferences.shownTabsChanges() }.collectAsState(remember { uiPreferences.getShownTabs() })
    // TNK <--
    val resultEventBus = LocalResultEventBus.current
    val tabletUi = isTabletUi()
    // TNK -->
    // Material 3 Expressive's floating navigation replaces the navigation suite
    var bottomNavVisible by rememberSaveable { mutableStateOf(true) }
    ResultEffect<ShowBottomNavEvent> { bottomNavVisible = it.visible }
    val navItems = shownTabs.map {
        val onLongClick: (() -> Unit)? = when (it) {
            TopLevelRoute.Browse -> {
                {
                    when (browseNavLongPress) {
                        BrowseNavLongPress.EXTENSIONS -> {
                            resultEventBus.sendResult(BrowseShowExtensionsEvent)
                            tabNavigator.replaceAll(TopLevelRoute.Browse)
                        }
                        BrowseNavLongPress.GLOBAL_SEARCH -> navigator.push(GlobalSearchRoute())
                    }
                }
            }
            TopLevelRoute.Updates, /* TNK --> */ TopLevelRoute.Today /* TNK <-- */ -> {
                {
                    when (recentsNavLongPress) {
                        RecentsNavLongPress.DOWNLOAD_QUEUE -> navigator.push(DownloadQueueRoute)
                        RecentsNavLongPress.RESUME_READING -> scope.launch {
                            val chapter = context.appGraph.getNextChapters.await(
                                onlyUnread = false,
                                // TNK -->
                                chapterFilter = context.appGraph.hideFilteredChapters,
                                // TNK <--
                            )
                                .firstOrNull()
                            if (chapter != null) {
                                context.startActivity(
                                    ReaderActivity.newIntent(context, chapter.mangaId, chapter.id),
                                )
                            } else {
                                context.toast(MR.strings.no_next_chapter)
                            }
                        }
                    }
                }
            }
            else -> null
        }
        val onLongClickLabel = when (it) {
            TopLevelRoute.Browse -> when (browseNavLongPress) {
                BrowseNavLongPress.EXTENSIONS -> stringResource(MR.strings.label_extensions)
                BrowseNavLongPress.GLOBAL_SEARCH -> stringResource(MR.strings.action_global_search)
            }
            TopLevelRoute.Updates, /* TNK --> */ TopLevelRoute.Today /* TNK <-- */ -> when (recentsNavLongPress) {
                RecentsNavLongPress.DOWNLOAD_QUEUE -> stringResource(MR.strings.label_download_queue)
                RecentsNavLongPress.RESUME_READING -> stringResource(MR.strings.action_resume)
            }
            else -> null
        }
        val selected = tabNavigator.current == it
        val options = it.options(selected)
        FloatingNavItem(
            key = it,
            title = options.title,
            icon = options.icon,
            selected = selected,
            badge = tabBadge(it),
            onClick = {
                if (!selected) {
                    tabNavigator.replaceAll(it)
                } else {
                    resultEventBus.sendResult(resultKey = it.reselectEventKey, result = Unit)
                }
            },
            onLongClick = onLongClick,
            onLongClickLabel = onLongClickLabel,
        )
    }

    FloatingNavigationLayout(
        compact = !tabletUi,
        barVisible = bottomNavVisible,
        alwaysShowLabel = /* SY --> */ alwaysShowLabel /* SY <-- */,
        iconsOnly = iconsOnly,
        items = navItems,
    ) {
        // TNK <--
        val tabStateHolder = rememberSaveableStateHolder()
        NavigatorDisplay(
            navigator = tabNavigator,
            entryDecorators = listOf(
                remember(tabStateHolder) {
                    NavEntryDecorator { entry ->
                        tabStateHolder.SaveableStateProvider(entry.contentKey) { entry.Content() }
                    }
                },
                rememberPredictiveBackNavEntryDecorator(tabNavigator),
            ),
            transitionSpec = { spec },
            popTransitionSpec = { spec },
            predictivePopTransitionSpec = { predictiveBackPop() },
            entryProvider = entryProvider {
                entry<TopLevelRoute.Library> {
                    LibraryTab()
                }

                entry<TopLevelRoute.Updates> {
                    UpdatesTab()
                }

                entry<TopLevelRoute.Browse> {
                    BrowseTab()
                }

                // TNK -->
                entry<TopLevelRoute.Today> {
                    TodayTab()
                }

                entry<TopLevelRoute.Files> {
                    FilesTab()
                }
                // TNK <--

                entry<TopLevelRoute.More> {
                    MoreTab()
                }
            },
        )
    }

    // SY -->
    // Saved, so coming back to home from another screen isn't taken for selecting the tab again
    var lastSelectedTab by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(tabNavigator.current) {
        val current = tabNavigator.current.toString()
        if (current == lastSelectedTab) return@LaunchedEffect
        lastSelectedTab = current
        if (tabNavigator.current == TopLevelRoute.Browse) resultEventBus.sendResult(FeedRefreshEvent)
    }
    // SY <--

    ResultEffect<TabEvent> {
        val route = when (it) {
            is TabEvent.Library -> {
                if (it.query != null) resultEventBus.sendResult(LibrarySearchEvent(it.query))
                TopLevelRoute.Library
            }
            TabEvent.Updates -> TopLevelRoute.Updates
            is TabEvent.Browse -> {
                if (it.toExtensions) resultEventBus.sendResult(BrowseShowExtensionsEvent)
                TopLevelRoute.Browse
            }
            is TabEvent.More -> TopLevelRoute.More
        }
        tabNavigator.replaceAll(route)

        if (it is TabEvent.Library && it.mangaIdToOpen != null) {
            navigator.push(MangaRoute(it.mangaIdToOpen))
        }
        if (it is TabEvent.More && it.toDownloads) {
            navigator.push(DownloadQueueRoute)
        }
    }
}

@Composable
private fun tabBadge(tab: TopLevelRoute): (@Composable () -> Unit)? {
    val context = LocalContext.current
    val count by produceState(initialValue = 0, tab) {
        val graph = context.appGraph
        when (tab) {
            is TopLevelRoute.Updates -> {
                combine(
                    graph.libraryPreferences.newShowUpdatesCount.changes(),
                    graph.libraryPreferences.newUpdatesCount.changes(),
                ) { show, count ->
                    if (show) count else 0
                }
                    .collectLatest { value = it }
            }

            is TopLevelRoute.Browse -> {
                graph.sourcePreferences.extensionUpdatesCount.changes()
                    // TNK -->
                    .combine(graph.sourcePreferences.hideExtensionUpdatesBadge.changes()) { count, hide ->
                        if (hide) 0 else count
                    }
                    // TNK <--
                    .collectLatest { value = it }
            }

            else -> value = 0
        }
    }
    if (count <= 0) return null
    return {
        Badge {
            val desc = when (tab) {
                is TopLevelRoute.Updates -> pluralStringResource(
                    MR.plurals.notification_chapters_generic,
                    count = count,
                    count,
                )

                is TopLevelRoute.Browse -> pluralStringResource(
                    MR.plurals.update_check_notification_ext_updates,
                    count = count,
                    count,
                )

                else -> null
            }
            Text(
                text = count.toString(),
                modifier = Modifier.semantics {
                    if (desc != null) contentDescription = desc
                },
            )
        }
    }
}

sealed interface TabEvent {
    data class Library(val mangaIdToOpen: Long? = null, val query: String? = null) : TabEvent
    data object Updates : TabEvent
    data class Browse(val toExtensions: Boolean = false) : TabEvent
    data class More(val toDownloads: Boolean) : TabEvent
}

@Suppress("ConstPropertyName")
private const val TabFadeDuration = 200

data class ShowBottomNavEvent(val visible: Boolean)

data class TabOptions(
    val title: String,
    val icon: Painter,
)

private val spec = materialFadeThroughIn(
    initialScale = /* TNK --> */ 0.98f /* TNK <-- */,
    durationMillis = TabFadeDuration,
) togetherWith materialFadeThroughOut(durationMillis = TabFadeDuration)

// TNK -->
private fun NavTab.route(): TopLevelRoute = when (this) {
    NavTab.TODAY -> TopLevelRoute.Today
    NavTab.LIBRARY -> TopLevelRoute.Library
    NavTab.UPDATES -> TopLevelRoute.Updates
    NavTab.BROWSE -> TopLevelRoute.Browse
    NavTab.FILES -> TopLevelRoute.Files
}

/** The tabs shown in the navigation bar, in the user's order; More always shows, last. */
private fun orderedShownTabs(order: List<NavTab>, isShown: (NavTab) -> Boolean): List<TopLevelRoute> =
    order.filter(isShown).map { it.route() } + TopLevelRoute.More

private fun UiPreferences.getShownTabs(): List<TopLevelRoute> = orderedShownTabs(navTabOrder.get()) { showNavTab(it).get() }

private fun UiPreferences.shownTabsChanges(): Flow<List<TopLevelRoute>> {
    val shownFlows = NavTab.entries.map { tab -> showNavTab(tab).changes().map { shown -> tab to shown } }
    return combine(navTabOrder.changes(), combine(shownFlows) { it.toMap() }) { order, shown ->
        orderedShownTabs(order) { shown.getValue(it) }
    }
}

/** Opens on the first tab of the bar, which is Today unless the user hid or moved it. */
@Composable
private fun rememberStartTab(): TopLevelRoute {
    val uiPreferences = LocalContext.current.appGraph.uiPreferences
    return remember { uiPreferences.getShownTabs().first() }
}
// TNK <--
