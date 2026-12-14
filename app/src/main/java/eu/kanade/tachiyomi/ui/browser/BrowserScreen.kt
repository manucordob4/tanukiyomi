package eu.kanade.tachiyomi.ui.browser

import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import coil3.compose.AsyncImage
import coil3.network.NetworkHeaders
import coil3.network.httpHeaders
import coil3.request.ImageRequest
import com.kevinnzou.web.AccompanistWebViewClient
import com.kevinnzou.web.LoadingState
import com.kevinnzou.web.rememberWebViewNavigator
import com.kevinnzou.web.rememberWebViewState
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.presentation.webview.SaveCookiesOnLeave
import eu.kanade.tachiyomi.util.system.WebViewUtil
import eu.kanade.tachiyomi.util.system.setDefaultSettings
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.serialization.Serializable
import logcat.LogPriority
import mihon.core.navigation.LocalNavigator
import mihon.core.navigation.MangaRoute
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Close
import mihon.icons.materialsymbols.rounded.Refresh
import mihon.icons.materialsymbols.rounded.Save
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.util.system.logcat
import tachiyomi.i18n.MR
import tachiyomi.i18n.tnk.TNKMR
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import com.kevinnzou.web.WebView as ComposeWebView

/**
 * Tanukiyomi-specific file
 */
@Serializable
data object BrowserRoute : NavKey

@Composable
fun BrowserScreen(onNavigateUp: () -> Unit) {
    val context = LocalContext.current
    if (!remember { WebViewUtil.supportsWebView(context) }) {
        LaunchedEffect(Unit) {
            context.toast(MR.strings.information_webview_required, Toast.LENGTH_LONG)
            onNavigateUp()
        }
        return
    }
    val navigator = LocalNavigator.current
    val viewModel = metroViewModel<BrowserViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()

    var address by rememberSaveable { mutableStateOf("") }
    // The WebView doesn't outlive a trip to the saved entry, so it comes back on the last address
    val startUrl = remember { address.ifBlank { "about:blank" } }
    val webState = rememberWebViewState(url = startUrl)
    val webNavigator = rememberWebViewNavigator()
    var webView by remember { mutableStateOf<WebView?>(null) }
    SaveCookiesOnLeave()
    val focusManager = LocalFocusManager.current
    val webClient = remember {
        object : AccompanistWebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean =
                !BrowserViewModel.isWebUrl(request?.url?.toString().orEmpty())

            override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                // Not handling it kills the app along with the page
                logcat(LogPriority.ERROR) { "Browser renderer gone: crashed=${detail.didCrash()}" }
                context.toast(MR.strings.information_webview_crashed, Toast.LENGTH_LONG)
                onNavigateUp()
                return true
            }
        }
    }

    LaunchedEffect(webState.lastLoadedUrl) {
        webState.lastLoadedUrl?.takeIf { it != "about:blank" }?.let { address = it }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                BrowserViewModel.Event.NoImages -> context.toast(TNKMR.strings.browser_no_images)
                BrowserViewModel.Event.NoStorage -> context.toast(TNKMR.strings.browser_no_storage)
                is BrowserViewModel.Event.SaveError ->
                    context.toast(context.stringResource(TNKMR.strings.browser_save_error, event.message))
                is BrowserViewModel.Event.Saved -> {
                    context.toast(TNKMR.strings.browser_saved)
                    navigator.push(MangaRoute(event.mangaId))
                }
            }
        }
    }

    BackHandler(enabled = webNavigator.canGoBack) { webNavigator.navigateBack() }

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
            Column(modifier = Modifier.statusBarsPadding()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = MaterialTheme.padding.extraSmall),
                ) {
                    IconButton(onClick = onNavigateUp) {
                        Icon(MaterialSymbols.Rounded.Close, contentDescription = stringResource(MR.strings.action_close))
                    }
                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it },
                        placeholder = { Text(stringResource(TNKMR.strings.browser_address_hint)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(
                            onGo = {
                                webNavigator.loadUrl(BrowserViewModel.toUrl(address))
                                focusManager.clearFocus()
                            },
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .padding(vertical = MaterialTheme.padding.extraSmall),
                    )
                    IconButton(onClick = webNavigator::reload) {
                        Icon(
                            MaterialSymbols.Rounded.Refresh,
                            contentDescription = stringResource(MR.strings.action_webview_refresh),
                        )
                    }
                }
                when (val loading = webState.loadingState) {
                    is LoadingState.Loading -> LinearProgressIndicator(
                        progress = { loading.progress },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    else -> {}
                }
            }
        }
        Box(modifier = Modifier.weight(1f)) {
            ComposeWebView(
                state = webState,
                navigator = webNavigator,
                modifier = Modifier.fillMaxSize(),
                onCreated = {
                    it.setDefaultSettings()
                    // A single tab: links to a new one open here, through the same filter as any other
                    it.settings.setSupportMultipleWindows(false)
                    webView = it
                },
                client = webClient,
            )
            ExtendedFloatingActionButton(
                shape = CircleShape,
                text = { Text(stringResource(TNKMR.strings.browser_save_chapter)) },
                icon = { Icon(MaterialSymbols.Rounded.Save, contentDescription = null) },
                onClick = {
                    val view = webView ?: return@ExtendedFloatingActionButton
                    view.evaluateJavascript(BrowserViewModel.COLLECT_IMAGES) {
                        viewModel.review(it, view.settings.userAgentString)
                    }
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(MaterialTheme.padding.medium),
            )
        }
    }

    state.review?.let { review ->
        ReviewDialog(
            review = review,
            saving = state.saving,
            onToggle = viewModel::toggle,
            onSeriesChange = viewModel::setSeries,
            onChapterChange = viewModel::setChapter,
            onSave = viewModel::save,
            onDismiss = viewModel::dismissReview,
        )
    }
}

@Composable
private fun ReviewDialog(
    review: BrowserViewModel.Review,
    saving: Pair<Int, Int>?,
    onToggle: (Int) -> Unit,
    onSeriesChange: (String) -> Unit,
    onChapterChange: (String) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize()) {
            Column(
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
                modifier = Modifier
                    .statusBarsPadding()
                    .padding(MaterialTheme.padding.medium),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(TNKMR.strings.browser_save_chapter),
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = onDismiss, enabled = saving == null) {
                        Icon(MaterialSymbols.Rounded.Close, contentDescription = stringResource(MR.strings.action_close))
                    }
                }
                OutlinedTextField(
                    value = review.series,
                    onValueChange = onSeriesChange,
                    label = { Text(stringResource(TNKMR.strings.browser_series)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = review.chapter,
                    onValueChange = onChapterChange,
                    label = { Text(stringResource(TNKMR.strings.browser_chapter)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = stringResource(TNKMR.strings.browser_pages_selected, review.selected.size, review.images.size),
                    style = MaterialTheme.typography.bodyMedium,
                )
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(110.dp),
                    horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
                    verticalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
                    modifier = Modifier.weight(1f),
                ) {
                    itemsIndexed(review.images) { index, url ->
                        val selected = index in review.selected
                        val headers = remember(url) {
                            NetworkHeaders.Builder().apply {
                                BrowserViewModel.imageHeaders(review.pageUrl, review.userAgent, url)
                                    .forEach { (name, value) -> set(name, value) }
                            }.build()
                        }
                        Box(
                            modifier = Modifier
                                .aspectRatio(MangaCover.Book.ratio)
                                .clip(MaterialTheme.shapes.small)
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                                .clickable(enabled = saving == null) { onToggle(index) },
                        ) {
                            AsyncImage(
                                model = ImageRequest.Builder(context).data(url).httpHeaders(headers).build(),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                alpha = if (selected) 1f else 0.35f,
                                modifier = Modifier.fillMaxSize(),
                            )
                            Checkbox(
                                checked = selected,
                                onCheckedChange = null,
                                modifier = Modifier.align(Alignment.TopEnd),
                            )
                        }
                    }
                }
                Button(
                    onClick = onSave,
                    enabled = saving == null && review.selected.isNotEmpty() &&
                        review.series.isNotBlank() && review.chapter.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        if (saving == null) {
                            stringResource(MR.strings.action_save)
                        } else {
                            stringResource(TNKMR.strings.browser_saving, saving.first, saving.second)
                        },
                    )
                }
            }
        }
    }
}
