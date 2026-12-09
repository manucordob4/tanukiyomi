package tachiyomi.domain.chapter.service

import kotlin.math.abs
import kotlin.math.floor

private const val CHAPTER_NUMBER_EPSILON = 1e-4

/**
 * Tanukiyomi-specific file
 *
 * Index of the chapter whose number is the one typed, or -1. A whole number falls back to its lowest
 * sub-chapter regardless of sort direction, so "15" still finds 15.1 before 15.5 when there is no 15.
 */
fun <T> List<T>.indexOfChapterNumber(query: String, chapterNumber: (T) -> Double): Int {
    val number = query.trim().replace(',', '.').toDoubleOrNull()
        ?.takeIf { it >= 0 }
        ?: return -1
    val exact = indexOfFirst {
        val value = chapterNumber(it)
        value >= 0 && abs(value - number) < CHAPTER_NUMBER_EPSILON
    }
    if (exact != -1 || abs(number - floor(number)) >= CHAPTER_NUMBER_EPSILON) return exact
    val whole = floor(number).toLong()
    return withIndex()
        .filter { (_, item) ->
            val value = chapterNumber(item)
            value >= 0 && floor(value + CHAPTER_NUMBER_EPSILON).toLong() == whole
        }
        .minByOrNull { (_, item) -> chapterNumber(item) }
        ?.index
        ?: -1
}
