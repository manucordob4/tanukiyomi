package eu.kanade.tachiyomi.data.backup.create.creators

import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.data.backup.create.BackupOptions
import eu.kanade.tachiyomi.data.backup.models.BackupHistory
import eu.kanade.tachiyomi.data.backup.models.BackupManga
import eu.kanade.tachiyomi.data.backup.models.BackupMergeSettings
import eu.kanade.tachiyomi.data.backup.models.BackupMergedEntry
import eu.kanade.tachiyomi.data.backup.models.BackupReadingSession
import eu.kanade.tachiyomi.data.backup.models.toBackupChapter
import eu.kanade.tachiyomi.data.backup.models.toBackupTracking
import eu.kanade.tachiyomi.data.cache.CoverCache
import eu.kanade.tachiyomi.ui.reader.setting.ReadingMode
import exh.source.MERGED_SOURCE_ID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import logcat.LogPriority
import mihon.core.common.extensions.toByteArray
import mihon.core.common.extensions.toEpochMillisOrZero
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.category.repository.CategoryRepository
import tachiyomi.domain.category.repository.MangaPositionRepository
import tachiyomi.domain.chapter.repository.ChapterPageOffsetRepository
import tachiyomi.domain.chapter.repository.ChapterRepository
import tachiyomi.domain.history.repository.HistoryRepository
import tachiyomi.domain.history.repository.ReadingSessionRepository
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.repository.MangaMergeRepository
import tachiyomi.domain.manga.repository.MangaRepository
import tachiyomi.domain.track.repository.TrackRepository

@Inject
class MangaBackupCreator(
    private val mangaRepository: MangaRepository,
    private val chapterRepository: ChapterRepository,
    private val categoryRepository: CategoryRepository,
    private val historyRepository: HistoryRepository,
    private val trackRepository: TrackRepository,
    // SY -->
    private val mangaMergeRepository: MangaMergeRepository,
    // SY <--
    // TNK -->
    private val coverCache: CoverCache,
    private val mangaPositionRepository: MangaPositionRepository,
    private val chapterPageOffsetRepository: ChapterPageOffsetRepository,
    private val readingSessionRepository: ReadingSessionRepository,
    // TNK <--
) {

    /**
     * Builds the entries a chunk at a time, so only one chunk's chapters are held at once.
     */
    operator fun invoke(mangas: List<Manga>, options: BackupOptions): Flow<BackupManga> = flow {
        val chunkSize = if (options.customCovers) COVER_CHUNK_SIZE else CHUNK_SIZE
        mangas.chunked(chunkSize).forEach { chunk ->
            backupMangas(chunk, options).forEach { emit(it) }
        }
    }

    private suspend fun backupMangas(mangas: List<Manga>, options: BackupOptions): List<BackupManga> {
        val mangaIds = mangas.map { it.id }

        val excludedScanlatorsByMangaId = mangaRepository.getExcludedScanlatorsByMangaIds(mangaIds)
        // History is backed up by chapter URL, so it needs the chapters too
        val chaptersByMangaId = if (options.chapters || options.history) {
            chapterRepository.getChaptersByMangaIds(mangaIds)/* SY --> */.groupBy { it.mangaId } /* SY <-- */
        } else {
            emptyMap()
        }
        val categoriesByMangaId = if (options.categories) {
            categoryRepository.getCategoriesByMangaIds(mangaIds)
        } else {
            emptyMap()
        }
        // TNK -->
        val positionsByMangaId = if (options.categories) mangaPositionRepository.getByMangaIds(mangaIds) else emptyMap()
        val pageOffsetsByMangaId = if (options.chapters) chapterPageOffsetRepository.getByMangaIds(mangaIds) else emptyMap()
        // TNK <--
        // SY -->
        val tracksByMangaId = if (options.tracking) {
            trackRepository.getTracksByMangaIds(mangaIds).groupBy { it.mangaId }
        } else {
            emptyMap()
        }
        // SY <--
        val historyByMangaId = if (options.history) historyRepository.getHistoryByMangaIds(mangaIds) else emptyMap()
        // TNK -->
        val sessionsByChapterId = if (options.history) {
            readingSessionRepository.getByMangaIds(mangaIds).groupBy { it.chapterId }
        } else {
            emptyMap()
        }
        // TNK <--

        return mangas.map { manga ->
            val mangaObject = manga.toBackupManga(/* SY --> */options.customInfo/* SY <-- */)
            val chapters = chaptersByMangaId[manga.id].orEmpty()

            // SY -->
            if (manga.source == MERGED_SOURCE_ID) {
                mangaObject.mergedEntries = mangaMergeRepository.getEntriesById(manga.id).map { ref ->
                    val entryManga = mangaRepository.getMangaById(ref.mangaId)
                    BackupMergedEntry(
                        fetchChapterUpdates = ref.fetchChapterUpdates,
                        chapterPriority = ref.chapterPriority,
                        downloadChapters = ref.downloadChapters,
                        mangaUrl = entryManga.url,
                        mangaSourceId = entryManga.source,
                    )
                }
                mangaMergeRepository.getMergeSettings(manga.id)?.let { settings ->
                    val infoManga = settings.infoMangaId?.let { mangaRepository.getMangaById(it) }
                    mangaObject.mergeSettings = BackupMergeSettings(
                        chapterSortMode = settings.chapterSortMode,
                        infoMangaUrl = infoManga?.url.orEmpty(),
                        infoMangaSourceId = infoManga?.source ?: 0L,
                    )
                }
            }
            // SY <--

            mangaObject.excludedScanlators = excludedScanlatorsByMangaId[manga.id].orEmpty()

            // TNK -->
            if (options.customCovers && coverCache.hasCustomCover(manga.id)) {
                runCatching {
                    val file = coverCache.getCustomCoverFile(manga.id)
                    if (file.exists() && file.length() in 1..MAX_CUSTOM_COVER_BYTES) {
                        mangaObject.customCover = file.readBytes()
                    }
                }.onFailure { e ->
                    logcat(LogPriority.WARN, e) { "Couldn't read custom cover for ${manga.ogTitle}" }
                }
            }
            // TNK <--

            if (options.chapters) {
                // TNK -->
                val pageOffsets = pageOffsetsByMangaId[manga.id].orEmpty()
                // TNK <--
                mangaObject.chapters = chapters.map {
                    it.toBackupChapter()/* TNK --> */.apply { lastPageOffset = pageOffsets[url] ?: 0.0 } /* TNK <-- */
                }
            }

            if (options.categories) {
                mangaObject.categories = categoriesByMangaId[manga.id].orEmpty().map { it.order }
                // TNK -->
                val positions = positionsByMangaId[manga.id].orEmpty()
                mangaObject.categoryPositions = categoriesByMangaId[manga.id].orEmpty()
                    .mapNotNull { category -> positions[category.id]?.let { category.order to it } }
                    .toMap()
                // TNK <--
            }

            if (options.tracking) {
                mangaObject.tracking = tracksByMangaId[manga.id].orEmpty().map { it.toBackupTracking() }
            }

            if (options.history) {
                val chapterUrlsById = chapters.associate { it.id to it.url }
                mangaObject.history = historyByMangaId[manga.id].orEmpty().mapNotNull { history ->
                    // A chapter removed since its history was read takes that history with it
                    val url = chapterUrlsById[history.chapterId] ?: return@mapNotNull null
                    BackupHistory(
                        url,
                        history.readAt.toEpochMillisOrZero(),
                        history.readDuration,
                        // TNK -->
                        sessions = sessionsByChapterId[history.chapterId].orEmpty().map {
                            BackupReadingSession(it.startedAt.toEpochMilliseconds(), it.duration)
                        },
                        // TNK <--
                    )
                }
            }

            mangaObject
        }
    }

    private companion object {
        const val CHUNK_SIZE = 100
        const val COVER_CHUNK_SIZE = 20
        const val MAX_CUSTOM_COVER_BYTES = 10L * 1024 * 1024
    }
}

private fun Manga.toBackupManga(/* SY --> */includeCustomInfo: Boolean/* SY <-- */) =
    BackupManga(
        url = this.url,
        // SY -->
        title = this.ogTitle,
        artist = this.ogArtist,
        author = this.ogAuthor,
        description = this.ogDescription,
        genre = this.ogGenre.orEmpty(),
        status = this.ogStatus.toInt(),
        thumbnailUrl = this.ogThumbnailUrl,
        // SY <--
        favorite = this.favorite,
        source = this.source,
        dateAdded = this.favoriteAt.toEpochMillisOrZero(),
        viewer = (this.viewerFlags.toInt() and ReadingMode.MASK),
        viewer_flags = this.viewerFlags.toInt(),
        chapterFlags = this.chapterFlags.toInt(),
        updateStrategy = this.updateStrategy,
        // SY -->
        lastModifiedAt = this.lastModifiedAt,
        version = this.version,
        // SY <--
        notes = this.notes,
        initialized = this.initialized,
        memo = this.memo.toByteArray(),
        nextUpdate = this.nextUpdate.toEpochMillisOrZero(),
        // SY -->
    ).also { backupManga ->
        if (includeCustomInfo) {
            backupManga.customTitle = userTitle
            backupManga.customArtist = userArtist
            backupManga.customAuthor = userAuthor
            backupManga.customThumbnailUrl = userThumbnailUrl
            backupManga.customDescription = userDescription
            backupManga.customGenre = userGenre
            backupManga.customStatus = userStatus?.toInt() ?: 0
        }
    }
// SY <--
