// Adapted from https://github.com/joyeli/Yakuyomi (BrowseAnchorLoadJob, BrowseAnchorLoadManager)
// Copyright joyeli, GPL-3.0
package eu.kanade.tachiyomi.data.browse

import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.data.notification.Notifications
import eu.kanade.tachiyomi.source.CatalogueSource
import eu.kanade.tachiyomi.ui.browse.source.browse.AnchorCrawl
import eu.kanade.tachiyomi.ui.browse.source.browse.BrowseSnapshotStore
import eu.kanade.tachiyomi.util.system.cancelNotification
import eu.kanade.tachiyomi.util.system.notificationBuilder
import eu.kanade.tachiyomi.util.system.notify
import eu.kanade.tachiyomi.util.system.setForegroundSafely
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import logcat.LogPriority
import mihon.app.di.AppGraph
import mihon.core.metro.metroGraph
import mihon.domain.manga.model.toDomainManga
import tachiyomi.core.common.i18n.pluralStringResource
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.manga.interactor.NetworkToLocalManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.i18n.tnk.TNKMR
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.random.Random

/**
 * Tanukiyomi-specific file
 * Loads a source's Latest list down to its anchor, the entry read up to last time, into its offline snapshot.
 * Sources ban a burst of pages however it's paced, so each run fetches a few pages and schedules the next a few
 * minutes later, until it finds the anchor or the list ends. Stopped, it resumes from the page it reached.
 */
class BrowseAnchorCrawlWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    @Inject private lateinit var sourceManager: SourceManager

    @Inject private lateinit var networkToLocalManga: NetworkToLocalManga

    private val store = BrowseSnapshotStore(context)

    init {
        context.metroGraph<AppGraph>().inject(this)
    }

    override suspend fun getForegroundInfo(): ForegroundInfo = ForegroundInfo(
        ID_PROGRESS,
        progressNotification(store.crawl()?.let { sourceManager.getOrStub(it.sourceId).name }.orEmpty(), loaded = 0),
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC else 0,
    )

    override suspend fun doWork(): Result {
        applicationContext.cancelNotification(ID_WAITING)
        val crawl = store.crawl() ?: return Result.success()
        val sourceId = crawl.sourceId
        val source = sourceManager.get(sourceId) as? CatalogueSource
        val anchor = store.anchor(sourceId)
        if (source == null || anchor == null) {
            store.setCrawl(null)
            return Result.success()
        }
        setForegroundSafely()

        // A crawl resumed past its first page carries on the list it saved; only url, title and cover are kept
        val loaded = LinkedHashMap<String, Manga>()
        if (crawl.nextPage > 1) {
            store.load(sourceId)?.entries.orEmpty().forEach {
                loaded[it.url] =
                    Manga.create().copy(url = it.url, ogTitle = it.title, ogThumbnailUrl = it.thumbnailUrl, source = sourceId)
            }
        }

        var page = crawl.nextPage
        var finished = false
        var fetched = 0
        for (i in 0 until PAGES_PER_BATCH) {
            // A list with no end, or an anchor the source dropped, would be loaded for ever
            if (page > MAX_PAGES) {
                finished = true
                break
            }
            val mangasPage = try {
                source.getLatestUpdates(page)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logcat(LogPriority.WARN, e) { "Anchor crawl of ${source.name} failed on page $page" }
                break
            }
            fetched++
            val local = networkToLocalManga(mangasPage.mangas.map { it.toDomainManga(sourceId) })
            local.forEach { loaded.putIfAbsent(it.url, it) }
            page++
            if (local.any { it.url == anchor } || !mangasPage.hasNextPage || mangasPage.mangas.isEmpty()) {
                finished = true
                break
            }
            delay(PAGE_DELAY_MS + Random.nextLong(PAGE_DELAY_JITTER_MS))
        }

        // Loading another source replaced this crawl; its file is no longer ours to write
        if (store.crawl()?.sourceId != sourceId) return Result.success()
        val entries = loaded.values.toList()
        val anchorIndex = entries.indexOfFirst { it.url == anchor }
        // The anchor closes the list: what's after it was read before
        store.save(sourceId, if (anchorIndex >= 0) entries.take(anchorIndex + 1) else entries)
        store.setCrawl(AnchorCrawl(sourceId, page))
        // Lets an open browse screen know the list now exists
        setProgress(workDataOf(PROGRESS_LOADED to entries.size))

        val failedBatches = inputData.getInt(KEY_FAILED_BATCHES, 0)
        when (val step = nextCrawlStep(finished, fetched, failedBatches)) {
            CrawlStep.Finish -> {
                store.setCrawl(null)
                notifyDone(source.name, newEntries = if (anchorIndex >= 0) anchorIndex else entries.size, anchorIndex >= 0)
            }
            // Likely banned for now; loading again carries on from here
            CrawlStep.Pause -> notifyPaused(source.name)
            is CrawlStep.Continue -> if (!isStopped) continueLater(source.name, entries.size, step.failedBatches)
        }
        return Result.success()
    }

    /**
     * Rests between batches out of a worker rather than in one, so no service holds the app for the hours a long list
     * takes. The next batch waits on this one and goes with it when the load is stopped.
     */
    private fun continueLater(sourceName: String, loaded: Int, failedBatches: Int) {
        val next = batchRequest(
            initialDelayMs = (BATCH_PAUSE_MS * (0.8 + Random.nextDouble() * 0.4)).toLong(),
            failedBatches = failedBatches,
        )
        WorkManager.getInstance(applicationContext).enqueueUniqueWork(TAG, ExistingWorkPolicy.APPEND_OR_REPLACE, next)
        // The progress notification leaves with the foreground service; this one keeps Stop at hand during the rest
        applicationContext.notify(
            ID_WAITING,
            progressNotification(sourceName, loaded, cancelId = next.id) {
                setOngoing(false)
                setTimeoutAfter(BATCH_PAUSE_MS * 2)
            },
        )
    }

    private fun progressNotification(
        sourceName: String,
        loaded: Int,
        cancelId: UUID = id,
        block: NotificationCompat.Builder.() -> Unit = {},
    ) =
        applicationContext.notificationBuilder(Notifications.CHANNEL_COMMON) {
            setContentTitle(applicationContext.stringResource(TNKMR.strings.browse_anchor_loading, sourceName))
            setContentText(applicationContext.pluralStringResource(TNKMR.plurals.browse_anchor_loaded, loaded, loaded))
            setSmallIcon(android.R.drawable.stat_sys_download)
            setOngoing(true)
            setOnlyAlertOnce(true)
            addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                applicationContext.stringResource(TNKMR.strings.action_stop),
                WorkManager.getInstance(applicationContext).createCancelPendingIntent(cancelId),
            )
            block()
        }.build()

    private fun notifyDone(sourceName: String, newEntries: Int, foundAnchor: Boolean) {
        applicationContext.cancelNotification(ID_PROGRESS)
        applicationContext.notify(ID_RESULT, Notifications.CHANNEL_COMMON) {
            setContentTitle(sourceName)
            setContentText(
                if (foundAnchor) {
                    applicationContext.pluralStringResource(TNKMR.plurals.browse_anchor_found, newEntries, newEntries)
                } else {
                    applicationContext.stringResource(TNKMR.strings.browse_anchor_not_found)
                },
            )
            setSmallIcon(android.R.drawable.stat_sys_download_done)
            setAutoCancel(true)
        }
    }

    private fun notifyPaused(sourceName: String) {
        applicationContext.cancelNotification(ID_PROGRESS)
        applicationContext.notify(ID_RESULT, Notifications.CHANNEL_COMMON) {
            setContentTitle(sourceName)
            setContentText(applicationContext.stringResource(TNKMR.strings.browse_anchor_paused))
            setSmallIcon(android.R.drawable.stat_sys_warning)
            setAutoCancel(true)
        }
    }

    companion object {
        const val TAG = "BrowseAnchorCrawl"
        private const val PROGRESS_LOADED = "loaded"
        private const val ID_PROGRESS = -801
        private const val ID_RESULT = -802
        private const val ID_WAITING = -803
        private const val KEY_FAILED_BATCHES = "failed_batches"

        private const val PAGES_PER_BATCH = 5
        private const val PAGE_DELAY_MS = 1_000L
        private const val PAGE_DELAY_JITTER_MS = 500L
        private const val BATCH_PAUSE_MS = 2 * 60_000L
        private const val MAX_PAGES = 1_000

        /** Loads [sourceId]'s Latest list down to its anchor, from where a stopped load left off. */
        fun start(context: Context, sourceId: Long) {
            val store = BrowseSnapshotStore(context)
            if (store.crawl()?.sourceId != sourceId) store.setCrawl(AnchorCrawl(sourceId, nextPage = 1))
            val request = batchRequest(initialDelayMs = 0, failedBatches = 0)
            WorkManager.getInstance(context).enqueueUniqueWork(TAG, ExistingWorkPolicy.REPLACE, request)
        }

        private fun batchRequest(initialDelayMs: Long, failedBatches: Int) =
            OneTimeWorkRequestBuilder<BrowseAnchorCrawlWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setInitialDelay(initialDelayMs, TimeUnit.MILLISECONDS)
                .setInputData(workDataOf(KEY_FAILED_BATCHES to failedBatches))
                .addTag(TAG)
                .build()
    }
}

internal sealed interface CrawlStep {
    data object Finish : CrawlStep
    data object Pause : CrawlStep
    data class Continue(val failedBatches: Int) : CrawlStep
}

/** What follows a batch that [fetched] pages; a few batches in a row that fetch nothing pause the crawl. */
internal fun nextCrawlStep(finished: Boolean, fetched: Int, failedBatches: Int): CrawlStep {
    if (finished) return CrawlStep.Finish
    val failed = if (fetched == 0) failedBatches + 1 else 0
    return if (failed >= MAX_FAILED_BATCHES) CrawlStep.Pause else CrawlStep.Continue(failed)
}

private const val MAX_FAILED_BATCHES = 3
