package eu.kanade.presentation.reader

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import coil3.ImageLoader
import coil3.compose.AsyncImage
import coil3.decode.DataSource
import coil3.decode.ImageSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.SourceFetchResult
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.Options
import eu.kanade.presentation.components.AdaptiveSheet
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.ui.reader.model.ReaderPage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Refresh
import okio.buffer
import okio.source
import tachiyomi.i18n.MR
import tachiyomi.i18n.sy.SYMR
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Tanukiyomi-specific file
 *
 * Thumbnails of the chapter's [pages], loading each one as it comes into view, like the viewer does.
 */
@Composable
fun ReaderPageGrid(
    pages: List<ReaderPage>,
    currentPageIndex: Int,
    onClickPage: (Int) -> Unit,
    onDismissRequest: () -> Unit,
) {
    val state = rememberLazyGridState(currentPageIndex.coerceAtLeast(0))
    AdaptiveSheet(onDismissRequest = onDismissRequest) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(96.dp),
            state = state,
            modifier = Modifier.heightIn(min = 200.dp, max = 600.dp),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            itemsIndexed(items = pages, key = { _, page -> page.index }) { index, page ->
                PageThumbnail(
                    page = page,
                    current = index == currentPageIndex,
                    onClick = { onClickPage(index) },
                )
            }
        }
    }
}

@Composable
private fun PageThumbnail(
    page: ReaderPage,
    current: Boolean,
    onClick: () -> Unit,
) {
    val status by page.statusFlow.collectAsState()
    LaunchedEffect(page) {
        if (page.status !is Page.State.Ready) {
            // Some loaders read the archive or the disk right away
            withContext(Dispatchers.IO) { page.chapter.pageLoader?.loadPage(page) }
        }
    }

    Column(
        modifier = Modifier
            .clip(MaterialTheme.shapes.small)
            .clickable(onClickLabel = stringResource(SYMR.strings.page_preview_page_go_to), onClick = onClick)
            .semantics { selected = current },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.7f)
                .clip(MaterialTheme.shapes.small)
                .then(
                    if (current) {
                        Modifier.border(2.dp, MaterialTheme.colorScheme.primary, MaterialTheme.shapes.small)
                    } else {
                        Modifier
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            when (status) {
                Page.State.Ready -> {
                    val context = LocalContext.current
                    val request = remember(page) {
                        ImageRequest.Builder(context)
                            .data(page)
                            .fetcherFactory(ReaderPageFetcher)
                            .memoryCacheKey("reader-page-${page.chapter.chapter.id}-${page.index}")
                            .diskCachePolicy(CachePolicy.DISABLED)
                            .build()
                    }
                    AsyncImage(
                        model = request,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        alignment = Alignment.TopCenter,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                is Page.State.Error -> IconButton(onClick = { page.chapter.pageLoader?.retryPage(page) }) {
                    Icon(
                        imageVector = MaterialSymbols.Rounded.Refresh,
                        contentDescription = stringResource(MR.strings.action_retry),
                    )
                }
                else -> CircularProgressIndicator(modifier = Modifier.size(24.dp))
            }
        }
        Text(text = page.number.toString(), style = MaterialTheme.typography.bodySmall)
    }
}

private object ReaderPageFetcher : Fetcher.Factory<ReaderPage> {
    override fun create(data: ReaderPage, options: Options, imageLoader: ImageLoader): Fetcher? {
        val stream = data.stream ?: return null
        return object : Fetcher {
            override suspend fun fetch(): FetchResult = SourceFetchResult(
                source = ImageSource(source = stream().source().buffer(), fileSystem = options.fileSystem),
                mimeType = null,
                dataSource = DataSource.DISK,
            )
        }
    }
}
