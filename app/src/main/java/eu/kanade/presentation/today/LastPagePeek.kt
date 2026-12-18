package eu.kanade.presentation.today

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImagePainter
import coil3.compose.rememberAsyncImagePainter
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import eu.kanade.tachiyomi.data.cache.LastPageThumbnails
import tachiyomi.i18n.tnk.TNKMR
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.time.Instant

/**
 * Tanukiyomi-specific file
 * The page the entry was left on, as a small sheet sticking out of its cover. Nothing when there's no thumbnail.
 */
@Composable
fun LastPagePeek(mangaId: Long, readAt: Instant?, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    // Keyed on the read time: the reader overwrites the same file each time it closes
    val request = remember(mangaId, readAt) {
        ImageRequest.Builder(context)
            .data(LastPageThumbnails.file(context, mangaId))
            .memoryCachePolicy(CachePolicy.DISABLED)
            .diskCachePolicy(CachePolicy.DISABLED)
            // A set size lets it load before it's drawn, so nothing takes room until there's a picture
            .size(LastPageThumbnails.MAX_SIDE)
            .build()
    }
    val painter = rememberAsyncImagePainter(request)
    val state by painter.state.collectAsState()
    if (state !is AsyncImagePainter.State.Success) return

    val shape = RoundedCornerShape(4.dp)
    Image(
        painter = painter,
        contentDescription = stringResource(TNKMR.strings.last_page_thumbnail),
        contentScale = ContentScale.Crop,
        modifier = modifier
            .width(48.dp)
            .aspectRatio(0.7f)
            .shadow(4.dp, shape)
            .clip(shape)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape),
    )
}
