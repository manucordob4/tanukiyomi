package tachiyomi.domain.chapter.interactor

import dev.zacsweers.metro.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.chapter.repository.ChapterRepository
import tachiyomi.domain.manga.interactor.GetMergeSettings
import tachiyomi.domain.manga.model.MergeSettings

/**
 * SY-specific file
 */
@Inject
class GetMergedChaptersByMangaId(
    private val chapterRepository: ChapterRepository,
    private val getMergeSettings: GetMergeSettings,
) {

    suspend fun await(
        mangaId: Long,
        dedupe: Boolean = true,
        applyScanlatorFilter: Boolean = false,
    ): List<Chapter> {
        return try {
            val rawSortMode = sortModeOf(getMergeSettings.await(mangaId))
            val sortMode = if (dedupe || rawSortMode == MergeSettings.CHAPTER_SORT_CONCATENATE) {
                rawSortMode
            } else {
                MergeSettings.CHAPTER_SORT_NONE
            }
            val chapters = chapterRepository.getDedupedMergedChapters(
                mangaId,
                /* TNK --> */ querySortMode(sortMode) /* TNK <-- */,
                applyScanlatorFilter,
            )
            applyPriorityOrder(chapters, dedupe, sortMode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e)
            emptyList()
        }
    }

    suspend fun subscribe(
        mangaId: Long,
        dedupe: Boolean = true,
        applyScanlatorFilter: Boolean = false,
    ): Flow<List<Chapter>> {
        return getMergeSettings.subscribe(mangaId)
            .map { settings ->
                val rawSortMode = sortModeOf(settings)
                if (dedupe || rawSortMode == MergeSettings.CHAPTER_SORT_CONCATENATE) {
                    rawSortMode
                } else {
                    MergeSettings.CHAPTER_SORT_NONE
                }
            }
            .distinctUntilChanged()
            .flatMapLatest { sortMode ->
                chapterRepository.getDedupedMergedChaptersAsFlow(
                    mangaId,
                    /* TNK --> */ querySortMode(sortMode) /* TNK <-- */,
                    applyScanlatorFilter,
                )
                    .map { chapters -> applyPriorityOrder(chapters, dedupe, sortMode) }
            }
            .catch { e ->
                if (e is CancellationException) throw e
                logcat(LogPriority.ERROR, e)
                emit(emptyList())
            }
    }

    private fun sortModeOf(settings: MergeSettings?): Int =
        settings?.chapterSortMode ?: MergeSettings.CHAPTER_SORT_NONE

    // TNK -->
    // The query keeps every chapter for concatenation, as for keep all; the order is applied after
    private fun querySortMode(sortMode: Int): Int =
        if (sortMode == MergeSettings.CHAPTER_SORT_CONCATENATE) MergeSettings.CHAPTER_SORT_NONE else sortMode

    /**
     * Gives the chapters, which come grouped by entry in priority order, a source order that reads the
     * entries one after another: the last entry's newest chapter first, the first entry's oldest last.
     */
    private fun applyConcatenatedOrder(chapters: List<Chapter>): List<Chapter> {
        return chapters.groupBy { it.mangaId }.values
            .reversed()
            .flatMap { entryChapters -> entryChapters.sortedBy { it.sourceOrder } }
            .mapIndexed { index, chapter -> chapter.copy(sourceOrder = index.toLong()) }
    }
    // TNK <--

    private fun applyPriorityOrder(chapters: List<Chapter>, dedupe: Boolean, sortMode: Int): List<Chapter> {
        // TNK -->
        if (sortMode == MergeSettings.CHAPTER_SORT_CONCATENATE) return applyConcatenatedOrder(chapters)
        // TNK <--
        return if (!dedupe || sortMode != MergeSettings.CHAPTER_SORT_PRIORITY) {
            chapters
        } else {
            // Orders by chapter number; an unrecognized chapter stays after the number preceding it in its own source.
            val keyed = chapters.groupBy { it.mangaId }.flatMap { (_, sourceChapters) ->
                var anchor = Double.NEGATIVE_INFINITY
                var sinceAnchor = 0
                sourceChapters.sortedBy { it.sourceOrder }.map { chapter ->
                    val key = if (chapter.isRecognizedNumber) {
                        anchor = chapter.chapterNumber
                        sinceAnchor = 0
                        chapter.chapterNumber to 0
                    } else {
                        anchor to (1 + sinceAnchor++)
                    }
                    chapter to key
                }
            }
            keyed
                .sortedWith(compareBy({ it.second.first }, { it.second.second }))
                .map { it.first }
                .reversed()
                .mapIndexed { index, chapter -> chapter.copy(sourceOrder = index.toLong()) }
        }
    }
}
