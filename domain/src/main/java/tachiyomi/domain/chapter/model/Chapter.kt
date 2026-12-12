package tachiyomi.domain.chapter.model

import kotlinx.serialization.json.JsonObject
import mihon.core.common.extensions.EMPTY
import kotlin.math.floor
import kotlin.time.Instant

data class Chapter(
    val id: Long,
    val mangaId: Long,
    val read: Boolean,
    val bookmark: Boolean,
    val lastPageRead: Int,
    val dateFetch: Instant,
    val sourceOrder: Long,
    val url: String,
    val name: String,
    val dateUpload: Instant?,
    val chapterNumber: Double,
    val scanlator: String?,
    // SY -->
    val lastModifiedAt: Long,
    val version: Long,
    // SY <--
    val memo: JsonObject,
) {
    val isRecognizedNumber: Boolean
        get() = chapterNumber >= 0f

    // TNK -->
    val isSubChapter: Boolean
        get() = isRecognizedNumber && chapterNumber != floor(chapterNumber)
    // TNK <--

    fun copyFrom(other: Chapter): Chapter {
        return copy(
            name = other.name,
            url = other.url,
            dateUpload = other.dateUpload,
            chapterNumber = other.chapterNumber,
            scanlator = other.scanlator?.trim().orEmpty(),
        )
    }

    companion object {
        fun create() = Chapter(
            id = -1,
            mangaId = -1,
            read = false,
            bookmark = false,
            lastPageRead = 0,
            dateFetch = Instant.fromEpochMilliseconds(0),
            sourceOrder = 0,
            url = "",
            name = "",
            dateUpload = null,
            chapterNumber = -1.0,
            scanlator = "",
            // SY -->
            lastModifiedAt = 0,
            version = 1,
            // SY <--
            memo = JsonObject.EMPTY,
        )
    }
}

// TNK -->

/** The scanlator to show, leaving out the "Unknown" some sources fill in when they don't know it. */
val Chapter.shownScanlator: String?
    get() = scanlator?.takeUnless { it.isBlank() || it.equals("Unknown", ignoreCase = true) }
// TNK <--
