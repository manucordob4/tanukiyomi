package eu.kanade.presentation.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import mihon.app.di.appGraph
import tachiyomi.presentation.core.util.collectAsState

/**
 * Tanukiyomi-specific file
 *
 * Whether pulling down may refresh, which the user can turn off for the library, entries and Updates.
 */
@Composable
fun isPullToRefreshEnabled(): Boolean {
    val context = LocalContext.current
    val enabled by remember { context.appGraph.libraryPreferences.pullToRefresh }.collectAsState()
    return enabled
}
