package eu.kanade.presentation.manga.components

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import tachiyomi.domain.manga.model.Manga

/**
 * Tanukiyomi-specific file
 * The entry's cover, blurred and faded into the theme's background, behind the whole entry screen, and the screen's
 * entrance.
 */
@Composable
fun MangaCoverBackdrop(manga: Manga, modifier: Modifier = Modifier) {
    val background = MaterialTheme.colorScheme.background
    // Without blur, before Android 12, a sharp cover would fight with the text
    val canBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    Box(modifier = modifier) {
        AsyncImage(
            model = ImageRequest.Builder(LocalContext.current)
                .data(manga)
                // Blurred heavily, so a small image looks the same and costs far less
                .size(BACKDROP_SIZE_PX)
                .crossfade(true)
                .build(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .blur(32.dp)
                .alpha(if (canBlur) 0.45f else 0.15f),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithContent {
                    drawRect(
                        brush = Brush.verticalGradient(
                            0f to background.copy(alpha = 0.35f),
                            0.5f to background.copy(alpha = 0.75f),
                            1f to background.copy(alpha = 0.9f),
                        ),
                    )
                },
        )
    }
}

/** Fades the entry screen in once its data has loaded, instead of it appearing all at once. */
@Composable
fun Modifier.entranceFade(): Modifier {
    val alpha = remember { Animatable(0f) }
    LaunchedEffect(Unit) { alpha.animateTo(1f, tween(durationMillis = 220)) }
    return graphicsLayer { this.alpha = alpha.value }
}

private const val BACKDROP_SIZE_PX = 256
