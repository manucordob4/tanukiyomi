package eu.kanade.presentation.manga.components

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import eu.kanade.presentation.components.TanukiBadge
import eu.kanade.presentation.util.toDurationString
import eu.kanade.tachiyomi.util.storage.cacheImageDir
import eu.kanade.tachiyomi.util.storage.getUriCompat
import eu.kanade.tachiyomi.util.system.toShareIntent
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import logcat.LogPriority
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Share
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.history.model.MangaReadingTotals
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.asMangaCover
import tachiyomi.i18n.MR
import tachiyomi.i18n.tnk.TNKMR
import tachiyomi.presentation.core.components.heavy
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.secondaryItemAlpha
import java.io.File
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant

/**
 * Tanukiyomi-specific file
 * The card to share once an entry is finished, shown before it's shared as a picture. It holds only what's on it.
 */
@Composable
fun FinishedShareCardDialog(
    manga: Manga,
    chapterCount: Int,
    totals: MangaReadingTotals,
    onDismissRequest: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cardLayer = rememberGraphicsLayer()
    var sharing by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismissRequest,
        // The card has a fixed size, wider than the platform's dialog on a narrow phone
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FinishedShareCard(
                    manga = manga,
                    chapterCount = chapterCount,
                    totals = totals,
                    modifier = Modifier.drawWithContent {
                        cardLayer.record { this@drawWithContent.drawContent() }
                        drawLayer(cardLayer)
                    },
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onDismissRequest) {
                        Text(text = stringResource(MR.strings.action_close))
                    }
                    Button(
                        enabled = !sharing,
                        onClick = {
                            sharing = true
                            scope.launch {
                                try {
                                    val bitmap = cardLayer.toImageBitmap().asAndroidBitmap()
                                    val uri = withContext(Dispatchers.IO) { saveCard(context, manga.id, bitmap) }
                                    context.startActivity(uri.toShareIntent(context, type = "image/png"))
                                } catch (e: Exception) {
                                    logcat(LogPriority.ERROR, e) { "Failed to share the finished card" }
                                    context.toast(TNKMR.strings.finish_card_error)
                                } finally {
                                    sharing = false
                                }
                            }
                        },
                    ) {
                        Icon(
                            imageVector = MaterialSymbols.Rounded.Share,
                            contentDescription = null,
                            modifier = Modifier.size(ButtonDefaults.IconSize),
                        )
                        Text(
                            text = stringResource(MR.strings.action_share),
                            modifier = Modifier.padding(start = ButtonDefaults.IconSpacing),
                        )
                    }
                }
            }
        }
    }
}

/** A fixed size, so the picture looks the same whatever the screen it's made on. */
@Composable
private fun FinishedShareCard(
    manga: Manga,
    chapterCount: Int,
    totals: MangaReadingTotals,
    modifier: Modifier = Modifier,
) {
    val dates = remember(totals) { finishedDateRange(totals.firstStartedAt, totals.lastStartedAt) }
    Column(
        modifier = modifier
            .size(width = 300.dp, height = 375.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(20.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            // A hardware bitmap can't be drawn into the picture that's shared
            CompositionLocalProvider(LocalCoverSoftwareRendering provides true) {
                MangaCover.Book(
                    data = manga.asMangaCover(),
                    modifier = Modifier.width(96.dp),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(TNKMR.strings.series_finished_title).uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.08.em,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = manga.title,
                    style = MaterialTheme.typography.titleLarge.heavy(),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                )
                manga.author?.takeIf { it.isNotBlank() }?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Spacer(modifier = Modifier.weight(1f))
        FinishedFigures(chapterCount = chapterCount, totals = totals)
        if (dates != null) {
            Text(
                text = dates,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        Row(
            modifier = Modifier.padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TanukiBadge(size = 24.dp)
            Text(
                text = stringResource(MR.strings.app_name),
                style = MaterialTheme.typography.labelLarge.heavy(),
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

/** Chapters read, time read and days with reading, each left out while it has nothing to show. */
@Composable
fun FinishedFigures(chapterCount: Int, totals: MangaReadingTotals, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val figures = listOfNotNull(
        chapterCount.toString() to stringResource(TNKMR.strings.stats_chapters_read),
        // A duration under a second formats as nothing
        totals.duration.takeIf { it >= 1000 }?.let {
            it.milliseconds.toDurationString(context, fallback = "") to stringResource(TNKMR.strings.manga_stats_time_read)
        },
        totals.days.takeIf { it > 0 }?.let { it.toString() to stringResource(TNKMR.strings.stats_days_read) },
    )
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        figures.forEach { (value, label) ->
            Column(
                modifier = Modifier
                    .weight(1f)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(16.dp))
                    .padding(12.dp),
            ) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.headlineSmall.heavy(),
                    color = MaterialTheme.colorScheme.onSurface,
                    autoSize = TextAutoSize.StepBased(minFontSize = 14.sp, maxFontSize = 26.sp),
                    maxLines = 1,
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    modifier = Modifier.secondaryItemAlpha(),
                )
            }
        }
    }
}

private fun finishedDateRange(first: Instant?, last: Instant?): String? {
    if (first == null || last == null) return null
    val formatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
    val zone = ZoneId.systemDefault()
    val (start, end) = listOf(first, last).map {
        java.time.Instant.ofEpochMilli(it.toEpochMilliseconds()).atZone(zone).toLocalDate()
    }
    return if (start == end) start.format(formatter) else "${start.format(formatter)} – ${end.format(formatter)}"
}

private fun saveCard(context: Context, mangaId: Long, bitmap: Bitmap): Uri {
    // The layer may come back as a hardware bitmap, which can't be compressed
    val readable = if (bitmap.config == Bitmap.Config.HARDWARE) bitmap.copy(Bitmap.Config.ARGB_8888, false) else bitmap
    val file = File(context.cacheImageDir, "finished_$mangaId.png")
    file.parentFile?.mkdirs()
    file.outputStream().use { readable.compress(Bitmap.CompressFormat.PNG, 100, it) }
    return file.getUriCompat(context)
}
