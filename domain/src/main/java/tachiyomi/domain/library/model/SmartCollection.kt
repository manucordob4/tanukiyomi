package tachiyomi.domain.library.model

import kotlinx.serialization.Serializable

/**
 * Tanukiyomi-specific file
 * A library search saved under a name and shown as its own library page.
 *
 * @property uid stable across renames and devices, unlike a database id.
 * @property query a library search query, as typed in the library search bar.
 */
@Serializable
data class SmartCollection(
    val uid: String,
    val name: String,
    val query: String,
)
