// Adapted from https://github.com/komikku-app/komikku
// Copyright Cuong-Tran, Apache-2.0
package tachiyomi.domain.history.model

/**
 * Tanukiyomi-specific file
 * @param entryFinished whether the entry has no unread chapter outside its excluded scanlators.
 */
data class HistoryReadState(
    val chapterRead: Boolean,
    val entryFinished: Boolean,
)
