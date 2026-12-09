package tachiyomi.domain.chapter.repository

/**
 * Tanukiyomi-specific file
 * How far into a chapter's last page read the long strip was left, as a fraction of that page's height. It only
 * means something on the page the chapter's last page read points to.
 */
interface ChapterPageOffsetRepository {

    suspend fun get(chapterId: Long): Double

    suspend fun set(chapterId: Long, offset: Double)

    /** Manga id to the offset of each of its chapters that has one, by chapter url. */
    suspend fun getByMangaIds(mangaIds: List<Long>): Map<Long, Map<String, Double>>
}
