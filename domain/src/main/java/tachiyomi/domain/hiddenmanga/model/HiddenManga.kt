package tachiyomi.domain.hiddenmanga.model

import tachiyomi.domain.manga.model.Manga

/**
 * Tanukiyomi-specific file
 * An entry the user hid from browse, global search and feeds. [title] is kept to list it.
 */
data class HiddenManga(
    val source: Long,
    val url: String,
    val title: String,
)

/** Drops the entries in [hidden] from this list. */
fun List<Manga>.withoutHidden(hidden: List<HiddenManga>): List<Manga> {
    if (hidden.isEmpty()) return this
    val hiddenKeys = hidden.mapTo(HashSet()) { it.source to it.url }
    return filterNot { (it.source to it.url) in hiddenKeys }
}
