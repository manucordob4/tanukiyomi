package eu.kanade.tachiyomi.data.backup.models

import kotlinx.serialization.Serializable
import kotlinx.serialization.protobuf.ProtoNumber
import tachiyomi.domain.readinglist.model.ReadingListEntryKey
import tachiyomi.domain.readinglist.model.ReadingListSnapshot

/**
 * Tanukiyomi-specific file
 */
@Serializable
data class BackupReadingList(
    @ProtoNumber(1) val uid: Long = 0,
    @ProtoNumber(2) val name: String = "",
    @ProtoNumber(3) val lastModifiedAt: Long = 0,
    @ProtoNumber(4) val deleted: Boolean = false,
    @ProtoNumber(5) val entries: List<BackupReadingListEntry> = emptyList(),
) {
    fun toSnapshot() = ReadingListSnapshot(
        uid = uid,
        name = name,
        lastModifiedAt = lastModifiedAt,
        deleted = deleted,
        entries = entries.map { ReadingListEntryKey(it.source, it.url) },
    )
}

@Serializable
data class BackupReadingListEntry(
    @ProtoNumber(1) val source: Long = 0,
    @ProtoNumber(2) val url: String = "",
)

fun ReadingListSnapshot.toBackupReadingList() = BackupReadingList(
    uid = uid,
    name = name,
    lastModifiedAt = lastModifiedAt,
    deleted = deleted,
    entries = entries.map { BackupReadingListEntry(it.source, it.url) },
)
