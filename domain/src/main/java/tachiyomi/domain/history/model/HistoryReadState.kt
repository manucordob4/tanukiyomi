package tachiyomi.domain.history.model

/**
 * Tanukiyomi-specific file
 * @param entryFinished whether the entry has no unread chapter outside its excluded scanlators.
 */
data class HistoryReadState(
    val chapterRead: Boolean,
    val entryFinished: Boolean,
)
