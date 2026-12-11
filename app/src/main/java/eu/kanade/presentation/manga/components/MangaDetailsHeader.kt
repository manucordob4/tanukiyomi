package eu.kanade.presentation.manga.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImagePainter
import coil3.request.ImageRequest
import coil3.request.crossfade
import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.util.system.copyToClipboard
import mihon.app.di.appGraph
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.roundedfilled.Warning
import tachiyomi.domain.manga.model.Manga
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.heavy
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.clickableNoIndication
import tachiyomi.presentation.core.util.collectAsState
import tachiyomi.presentation.core.util.secondaryItemAlpha

/**
 * Tanukiyomi-specific file
 * The top of the entry screen: the cover beside the status and source, the title and the authors, with [actions]
 * under the authors when given.
 */
@Composable
fun MangaDetailsHeader(
    isTabletUi: Boolean,
    appBarPadding: Dp,
    manga: Manga,
    source: Source,
    sourceName: String,
    isStubSource: Boolean,
    onCoverClick: () -> Unit,
    doSearch: (query: String, global: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    actions: (@Composable () -> Unit)? = null,
) {
    val context = LocalContext.current
    val uiPreferences = remember { context.appGraph.uiPreferences }
    val usePanoramaCover by uiPreferences.usePanoramaCoverMangaInfo.collectAsState()
    val topAlignCover by uiPreferences.topAlignCover.collectAsState()
    var coverIsWide by remember(manga.thumbnailUrl, manga.coverLastModified) { mutableStateOf(false) }
    val cover = if (usePanoramaCover && coverIsWide) MangaCover.Panorama else MangaCover.Book
    val coverSize = if (isTabletUi) 140.dp else 100.dp

    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .padding(start = 16.dp, top = appBarPadding + 16.dp, end = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = if (topAlignCover || actions != null) Alignment.Top else Alignment.CenterVertically,
        ) {
            cover(
                modifier = if (cover == MangaCover.Panorama) {
                    Modifier.sizeIn(maxHeight = coverSize)
                } else {
                    Modifier.width(coverSize)
                },
                data = ImageRequest.Builder(context)
                    .data(manga)
                    .crossfade(true)
                    .build(),
                contentDescription = stringResource(MR.strings.manga_cover),
                shape = MaterialTheme.shapes.medium,
                onClick = onCoverClick,
                onSuccess = { state: AsyncImagePainter.State.Success ->
                    val image = state.result.image
                    coverIsWide = image.height.toFloat() / image.width <= WIDE_COVER_RATIO
                },
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                StatusAndSource(
                    status = manga.status,
                    source = source,
                    sourceName = sourceName,
                    isStubSource = isStubSource,
                    doSearch = doSearch,
                )
                Title(title = manga.title, maxFontSize = if (isTabletUi) 44.sp else 30.sp, doSearch = doSearch)
                Authors(author = manga.author, artist = manga.artist, doSearch = doSearch)
                if (actions != null) {
                    Column(modifier = Modifier.padding(top = 6.dp)) { actions() }
                }
            }
        }
    }
}

@Composable
private fun StatusAndSource(
    status: Long,
    source: Source,
    sourceName: String,
    isStubSource: Boolean,
    doSearch: (query: String, global: Boolean) -> Unit,
) {
    val captionStyle = MaterialTheme.typography.labelMedium.copy(
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.08.em,
        color = MaterialTheme.colorScheme.primary,
    )
    ProvideTextStyle(captionStyle) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text = statusText(status).uppercase(), maxLines = 1)
            Text(text = " · ", maxLines = 1)
            if (isStubSource) {
                Icon(
                    imageVector = MaterialSymbols.RoundedFilled.Warning,
                    contentDescription = null,
                    modifier = Modifier
                        .padding(end = 4.dp)
                        .size(14.dp),
                    tint = MaterialTheme.colorScheme.error,
                )
            }
            Text(
                text = sourceName.uppercase(),
                modifier = Modifier.clickableNoIndication { doSearch(source.query(), false) },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun statusText(status: Long): String {
    return stringResource(
        when (status) {
            SManga.ONGOING.toLong() -> MR.strings.ongoing
            SManga.COMPLETED.toLong() -> MR.strings.completed
            SManga.LICENSED.toLong() -> MR.strings.licensed
            SManga.PUBLISHING_FINISHED.toLong() -> MR.strings.publishing_finished
            SManga.CANCELLED.toLong() -> MR.strings.cancelled
            SManga.ON_HIATUS.toLong() -> MR.strings.on_hiatus
            else -> MR.strings.unknown
        },
    )
}

@Composable
private fun Title(
    title: String,
    maxFontSize: TextUnit,
    doSearch: (query: String, global: Boolean) -> Unit,
) {
    val context = LocalContext.current
    Text(
        text = title.ifBlank { stringResource(MR.strings.unknown_title) },
        style = MaterialTheme.typography.headlineLarge.heavy(),
        autoSize = TextAutoSize.StepBased(minFontSize = 20.sp, maxFontSize = maxFontSize),
        maxLines = 3,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.clickableNoIndication(
            onLongClick = { if (title.isNotBlank()) context.copyToClipboard(title, title) },
            onClick = { if (title.isNotBlank()) doSearch(title, true) },
        ),
    )
}

@Composable
private fun Authors(
    author: String?,
    artist: String?,
    doSearch: (query: String, global: Boolean) -> Unit,
) {
    val context = LocalContext.current
    val names = listOfNotNull(
        author?.takeIf { it.isNotBlank() },
        artist?.takeIf { it.isNotBlank() && it != author },
    )
    ProvideTextStyle(MaterialTheme.typography.bodyMedium) {
        FlowRow(modifier = Modifier.secondaryItemAlpha()) {
            if (names.isEmpty()) {
                Text(text = stringResource(MR.strings.unknown_author))
            }
            names.forEachIndexed { index, name ->
                Text(
                    text = if (index < names.lastIndex) "$name, " else name,
                    modifier = Modifier.clickableNoIndication(
                        onLongClick = { context.copyToClipboard(name, name) },
                        onClick = { doSearch(name, true) },
                    ),
                )
            }
        }
    }
}
