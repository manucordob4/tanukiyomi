package tachiyomi.domain.chapter.service

import kotlin.math.floor

/**
 * Tanukiyomi-specific file
 *
 * Index of the chapter whose number is the one typed, or -1. A whole number falls back to its first
 * sub-chapter, so "15" still finds 15.5 when there is no 15.
 */
fun <T> List<T>.indexOfChapterNumber(query: String, chapterNumber: (T) -> Double): Int {
    val number = query.trim().replace(',', '.').toDoubleOrNull()
        ?.takeIf { it >= 0 }
        ?: return -1
    val exact = indexOfFirst { chapterNumber(it) == number }
    if (exact != -1 || number != floor(number)) return exact
    return indexOfFirst { chapterNumber(it) >= 0 && floor(chapterNumber(it)) == number }
}
