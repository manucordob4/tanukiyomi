package tachiyomi.data.backup

import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import tachiyomi.data.InMemoryDatabase
import tachiyomi.data.chapter.ChapterRepositoryImpl
import tachiyomi.data.history.ReadingSessionRepositoryImpl
import tachiyomi.data.manga.MangaMergeRepositoryImpl
import tachiyomi.data.manga.MangaRepositoryImpl
import tachiyomi.data.track.TrackRepositoryImpl
import tachiyomi.domain.backup.model.RestoredHistory
import tachiyomi.domain.backup.model.RestoredManga
import tachiyomi.domain.backup.model.RestoredReadingSession
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.MangaUpdate
import kotlin.time.Instant

/**
 * Tanukiyomi-specific file
 */
class RestoreRepositoryReadingSessionTest {

    private val db = InMemoryDatabase()
    private val mangaRepository = MangaRepositoryImpl(db.database, db.driver)
    private val chapterRepository = ChapterRepositoryImpl(db.database)
    private val sessionRepository = ReadingSessionRepositoryImpl(db.database)
    private val restoreRepository = RestoreRepositoryImpl(
        database = db.database,
        mangaRepository = mangaRepository,
        chapterRepository = chapterRepository,
        trackRepository = TrackRepositoryImpl(db.database),
        mangaMergeRepository = MangaMergeRepositoryImpl(db.database),
    )

    @BeforeEach
    fun create() = runTest {
        db.create()
    }

    @AfterEach
    fun close() {
        db.close()
    }

    @Test
    fun `restored sessions land on the restored chapter`() = runTest {
        restore(mapOf("/c1" to listOf(1_000L, 2_000L), "/c2" to listOf(3_000L)))

        val mangaId = mangaId()
        val chapterIds = chapterRepository.getChapterByMangaId(mangaId).associate { it.url to it.id }
        sessionRepository.getByMangaId(mangaId).map { it.chapterId to it.startedAt.toEpochMilliseconds() } shouldContainExactly
            listOf(
                chapterIds.getValue("/c1") to 1_000L,
                chapterIds.getValue("/c1") to 2_000L,
                chapterIds.getValue("/c2") to 3_000L,
            )
    }

    @Test
    fun `restoring twice keeps one copy of each session`() = runTest {
        restore(mapOf("/c1" to listOf(1_000L, 2_000L)))
        restore(mapOf("/c1" to listOf(1_000L, 2_000L, 4_000L)))

        sessionRepository.getByMangaId(mangaId()).map { it.startedAt.toEpochMilliseconds() } shouldContainExactly
            listOf(1_000L, 2_000L, 4_000L)
    }

    @Test
    fun `a session whose chapter is missing is skipped`() = runTest {
        restore(mapOf("/gone" to listOf(1_000L)), chapterUrls = listOf("/c1"))

        sessionRepository.getByMangaId(mangaId()).shouldBeEmpty()
    }

    private suspend fun restore(sessionsByUrl: Map<String, List<Long>>, chapterUrls: List<String> = sessionsByUrl.keys.toList()) {
        val entry = RestoredManga(
            manga = Manga.create().copy(source = SOURCE, url = URL, ogTitle = "m", version = 1),
            chapters = chapterUrls.map { Chapter.create().copy(url = it, name = it, read = true, version = 1) },
            categoryIds = emptyList(),
            history = sessionsByUrl.map { (url, starts) ->
                RestoredHistory(
                    chapterUrl = url,
                    readAt = Instant.fromEpochMilliseconds(starts.max()),
                    readDuration = 10,
                    sessions = starts.map { RestoredReadingSession(Instant.fromEpochMilliseconds(it), 500) },
                )
            },
            tracks = emptyList(),
            excludedScanlators = emptyList(),
        )
        restoreRepository.restoreManga(listOf(entry), isSync = false) { MangaUpdate(it.id) {} }
    }

    private suspend fun mangaId(): Long = requireNotNull(mangaRepository.getMangaByUrlAndSourceId(URL, SOURCE)).id

    private companion object {
        const val SOURCE = 1L
        const val URL = "/m"
    }
}
