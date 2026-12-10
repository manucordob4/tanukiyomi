package eu.kanade.tachiyomi.ui.library

import tachiyomi.domain.library.service.LibraryPreferences

/**
 * Tanukiyomi-specific file
 *
 * Categories to pre-check when an entry is added to the library, if the user wants them remembered.
 */
fun LibraryPreferences.lastAddedCategoryIds(): Set<Long> {
    if (!rememberLastCategories.get()) return emptySet()
    return lastAddedCategories.get().mapNotNull(String::toLongOrNull).toSet()
}

/** Remembers the categories picked for an entry added to the library; an empty pick keeps the last one. */
fun LibraryPreferences.rememberAddedCategories(categoryIds: Collection<Long>) {
    if (categoryIds.isEmpty()) return
    lastAddedCategories.set(categoryIds.map(Long::toString).toSet())
}
