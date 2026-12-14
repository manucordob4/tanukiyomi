package eu.kanade.presentation.manga.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import coil3.request.ImageRequest
import coil3.request.allowHardware
import eu.kanade.presentation.util.rememberResourceBitmapPainter
import eu.kanade.tachiyomi.R

// TNK -->
/** Whether covers decode to software bitmaps, provided once at the root rather than read by every cover. */
val LocalCoverSoftwareRendering = compositionLocalOf { false }
// TNK <--

enum class MangaCover(val ratio: Float) {
    Square(1f / 1f),
    Book(2f / 3f),

    // TNK -->
    Panorama(3f / 2f),
    // TNK <--
    ;

    @Composable
    operator fun invoke(
        data: Any?,
        modifier: Modifier = Modifier,
        contentDescription: String = "",
        shape: Shape = MaterialTheme.shapes.extraSmall,
        onClick: (() -> Unit)? = null,
        // TNK -->
        contentScale: ContentScale = ContentScale.Crop,
        onSuccess: ((AsyncImagePainter.State.Success) -> Unit)? = null,
        // TNK <--
    ) {
        // TNK -->
        val context = LocalContext.current
        val softwareRendering = LocalCoverSoftwareRendering.current
        val model = remember(data, softwareRendering) {
            when {
                !softwareRendering -> data
                data is ImageRequest -> data.newBuilder().allowHardware(false).build()
                else -> ImageRequest.Builder(context).data(data).allowHardware(false).build()
            }
        }
        // TNK <--
        AsyncImage(
            model = /* TNK --> */ model /* TNK <-- */,
            placeholder = ColorPainter(CoverPlaceholderColor),
            error = rememberResourceBitmapPainter(id = R.drawable.cover_error),
            contentDescription = contentDescription,
            modifier = modifier
                .aspectRatio(ratio)
                .clip(shape)
                .then(
                    if (onClick != null) {
                        Modifier.clickable(
                            role = Role.Button,
                            onClick = onClick,
                        )
                    } else {
                        Modifier
                    },
                ),
            contentScale = /* TNK --> */ contentScale, /* TNK <-- */
            // TNK -->
            onSuccess = onSuccess,
            // TNK <--
        )
    }
}

private val CoverPlaceholderColor = Color(0x1F888888)

// TNK -->

/**
 * Height to width ratio at or under which a cover is wide enough to be shown as a [MangaCover.Panorama].
 */
internal const val WIDE_COVER_RATIO = 0.75f
// TNK <--
