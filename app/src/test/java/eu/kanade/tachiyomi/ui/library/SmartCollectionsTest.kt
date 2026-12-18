package eu.kanade.tachiyomi.ui.library

import io.kotest.matchers.shouldBe
import mihon.feature.library.LibrarySearchExtras
import mihon.feature.library.matches
import org.junit.jupiter.api.Test
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.library.model.LibrarySort
import tachiyomi.domain.library.model.SmartCollection
import tachiyomi.domain.library.model.sort
import tachiyomi.domain.manga.model.Manga

/**
 * Tanukiyomi-specific file
 */
class SmartCollectionsTest {

    private fun item(id: Long, title: String, genres: List<String> = emptyList()) = LibraryItem(
        libraryManga = LibraryManga(
            manga = Manga.create().copy(id = id, ogTitle = title, ogGenre = genres),
            categories = listOf(0),
            totalChapters = 0,
            readCount = 0,
            bookmarkCount = 0,
            latestUpload = null,
            chapterFetchedAt = null,
            lastRead = null,
        ),
        downloadCount = 0,
        unreadCount = 0,
        isLocal = false,
        sourceName = "source",
        sourceLanguage = "en",
        badges = LibraryItem.Badges(0, 0, false, false, "", false, null),
    )

    private val items = listOf(
        item(1, "Frieren", listOf("Fantasy", "Drama")),
        item(2, "Dungeon Meshi", listOf("Fantasy", "Comedy")),
        item(3, "Blue Period", listOf("Drama")),
    )

    private val sort = LibrarySort(LibrarySort.Type.LastRead, LibrarySort.Direction.Descending)

    private fun pages(vararg collections: SmartCollection) = smartCollectionPages(collections.toList(), items, sort) { node, item ->
        node.matches(item, LibrarySearchExtras())
    }

    @Test
    fun `holds the entries each query matches, exclusions included`() {
        val pages = pages(
            SmartCollection(uid = "a", name = "Fantasy", query = "genre:fantasy"),
            SmartCollection(uid = "b", name = "Drama, no fantasy", query = "genre:drama -genre:fantasy"),
        )

        pages.map { (page, ids) -> page.name to ids } shouldBe listOf(
            "Fantasy" to listOf(1L, 2L),
            "Drama, no fantasy" to listOf(3L),
        )
    }

    @Test
    fun `keeps the collections' order and an empty page for a query without matches`() {
        val pages = pages(
            SmartCollection(uid = "z", name = "None", query = "genre:horror"),
            SmartCollection(uid = "y", name = "All", query = ""),
        )

        pages.keys.map { it.name } shouldBe listOf("None", "All")
        pages.values.toList() shouldBe listOf(emptyList(), listOf(1L, 2L, 3L))
    }

    @Test
    fun `pages carry the shared sort and ids no category can have`() {
        val collection = SmartCollection(uid = "a", name = "Fantasy", query = "genre:fantasy")
        val page = pages(collection).keys.single()

        page.sort shouldBe sort
        page.isSmartCollection shouldBe true
        page.id shouldBe collection.categoryId
        (page.id < 0) shouldBe true
    }
}
