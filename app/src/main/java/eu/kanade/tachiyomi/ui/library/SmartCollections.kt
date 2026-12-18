package eu.kanade.tachiyomi.ui.library

import mihon.domain.library.model.search.QueryNode
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.library.model.LibrarySort
import tachiyomi.domain.library.model.SmartCollection
import tachiyomi.domain.library.model.plus

/**
 * Tanukiyomi-specific file
 * Page id of a smart collection: below 0 so it can't match a category, which are 0 (Default) and up, and derived from
 * the uid so the page keeps its collapsed state when collections are reordered.
 */
val SmartCollection.categoryId: Long
    get() = -(uid.hashCode().toLong() and 0xFFFFFFFFL) - 1

/** Only meaningful with the library grouped by category, the one grouping smart collections show in. */
val Category.isSmartCollection: Boolean
    get() = id < 0

/**
 * The library pages of [collections], in their order, each with the [items] its query [matches]. The pages carry
 * [sort], which they all share, so the sort settings show the one in use.
 */
fun smartCollectionPages(
    collections: List<SmartCollection>,
    items: List<LibraryItem>,
    sort: LibrarySort,
    matches: (QueryNode, LibraryItem) -> Boolean,
): Map<Category, List</* LibraryItem */ Long>> {
    return collections.withIndex().associate { (index, collection) ->
        val queryNode = QueryNode.from(collection.query)
        val page = Category(
            id = collection.categoryId,
            name = collection.name,
            order = index.toLong(),
            flags = sort.type + sort.direction,
        )
        page to items.filter { matches(queryNode, it) }.map { it.id }
    }
}
