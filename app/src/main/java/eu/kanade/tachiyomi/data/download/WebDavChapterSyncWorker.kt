package eu.kanade.tachiyomi.data.download

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.util.system.workManager
import logcat.LogPriority
import mihon.app.di.AppGraph
import mihon.core.metro.metroGraph
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.manga.interactor.GetFavorites
import tachiyomi.domain.manga.interactor.GetManga
import tachiyomi.domain.source.service.SourceManager
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Tanukiyomi-specific file
 * Uploads the downloaded chapters of one entry, or of the whole library, with [WebDavChapterSync].
 */
class WebDavChapterSyncWorker(context: Context, workerParams: WorkerParameters) :
    CoroutineWorker(context, workerParams) {

    private val graph: AppGraph = context.metroGraph()

    @Inject private lateinit var chapterSync: WebDavChapterSync

    @Inject private lateinit var getManga: GetManga

    @Inject private lateinit var getFavorites: GetFavorites

    @Inject private lateinit var sourceManager: SourceManager

    override suspend fun doWork(): Result {
        graph.inject(this)
        if (!chapterSync.isEnabled) return Result.success()

        val mangaId = inputData.getLong(MANGA_ID_KEY, ALL_ENTRIES)
        val entries = if (mangaId == ALL_ENTRIES) getFavorites.await() else listOfNotNull(getManga.await(mangaId))
        // One entry failing leaves the others to upload
        val failed = entries.count { manga ->
            try {
                chapterSync.upload(manga, sourceManager.getOrStub(manga.source))
                false
            } catch (e: IOException) {
                logcat(LogPriority.ERROR, e) { "WebDAV chapter sync failed for ${manga.id}" }
                true
            }
        }
        return when {
            failed == 0 -> Result.success()
            // Uploads skip what the server already has, so a retry resumes where this one stopped
            runAttemptCount < MAX_ATTEMPTS -> Result.retry()
            else -> Result.failure()
        }
    }

    companion object {
        private const val TAG = "WebDavChapterSync"
        private const val MANGA_ID_KEY = "manga_id"
        private const val ALL_ENTRIES = -1L
        private const val MAX_ATTEMPTS = 5

        /** Uploads the chapters of [mangaId], or of every library entry when null. */
        fun enqueue(context: Context, mangaId: Long? = null) {
            val request = OneTimeWorkRequestBuilder<WebDavChapterSyncWorker>()
                .setConstraints(Constraints(requiredNetworkType = NetworkType.CONNECTED))
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
                .setInputData(workDataOf(MANGA_ID_KEY to (mangaId ?: ALL_ENTRIES)))
                .build()
            // Appended rather than kept, so a chapter finished during a running upload still gets its turn
            context.workManager.enqueueUniqueWork(
                "$TAG:${mangaId ?: "all"}",
                ExistingWorkPolicy.APPEND_OR_REPLACE,
                request,
            )
        }
    }
}
