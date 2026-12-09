package tachiyomi.domain.hiddenmanga.model

import tachiyomi.domain.manga.model.Manga

/**
 * Tanukiyomi-specific file
 * An entry the user hid from browse, global search and feeds. [title] is kept to list it.
 * An entry shown again is kept as [deleted] so sync can tell other devices; the change made last wins.
 */
data class HiddenManga(
    val source: Long,
    val url: String,
    val title: String,
    val lastModifiedAt: Long = 0,
    val deleted: Boolean = false,
)

/** The entries from [incoming] that are newer than the local entry for the same series, or hidden and new here. */
fun hiddenMangaNewerThanLocal(local: List<HiddenManga>, incoming: List<HiddenManga>): List<HiddenManga> {
    val localByKey = local.associateBy { it.source to it.url }
    val copyComparator = compareBy<HiddenManga> { it.lastModifiedAt }.thenBy { it.deleted }
    return incoming
        .groupBy { it.source to it.url }
        .map { (_, copies) -> copies.maxWith(copyComparator) }
        .filter { entry ->
            val localEntry = localByKey[entry.source to entry.url] ?: return@filter !entry.deleted
            entry.lastModifiedAt > localEntry.lastModifiedAt ||
                (entry.lastModifiedAt == localEntry.lastModifiedAt && entry.deleted && !localEntry.deleted)
        }
}

/** Drops the entries in [hidden] from this list. */
fun List<Manga>.withoutHidden(hidden: List<HiddenManga>): List<Manga> {
    if (hidden.isEmpty()) return this
    val hiddenKeys = hidden.mapTo(HashSet()) { it.source to it.url }
    return filterNot { (it.source to it.url) in hiddenKeys }
}
