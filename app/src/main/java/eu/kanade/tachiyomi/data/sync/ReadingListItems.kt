package eu.kanade.tachiyomi.data.sync

import eu.kanade.tachiyomi.data.backup.models.BackupReadingList
import eu.kanade.tachiyomi.data.backup.models.BackupSyncItem
import kotlinx.serialization.protobuf.ProtoBuf
import logcat.LogPriority
import logcat.logcat

/**
 * Tanukiyomi-specific file
 *
 * Reading lists as SyncYomi items, for servers that merge the backup themselves and keep only the fields they know.
 * The version is the list's last change in milliseconds, so the newest list wins whether the server compares
 * versions or modification times.
 */
internal const val ITEM_KIND_READING_LIST = "tnk.reading_list"

internal fun readingListItems(lists: List<BackupReadingList>, protoBuf: ProtoBuf): List<BackupSyncItem> =
    lists.map { list ->
        BackupSyncItem(
            kind = ITEM_KIND_READING_LIST,
            key = "uid:${list.uid}",
            version = list.lastModifiedAt,
            modifiedAt = list.lastModifiedAt / 1000,
            payload = protoBuf.encodeToByteArray(BackupReadingList.serializer(), list),
        )
    }

internal fun readingListsFromItems(items: List<BackupSyncItem>, protoBuf: ProtoBuf): List<BackupReadingList> =
    items
        .filter { it.kind == ITEM_KIND_READING_LIST }
        .mapNotNull { item ->
            try {
                protoBuf.decodeFromByteArray(BackupReadingList.serializer(), item.payload)
            } catch (e: IllegalArgumentException) {
                logcat("ReadingListItems", LogPriority.WARN) { "Skipped an unreadable ${item.kind} item: ${e::class.simpleName}" }
                null
            }
        }

/**
 * Of each list, the copy changed last. On a tie the copy with more entries wins, since a device drops the entries
 * it doesn't have without changing the list's time.
 */
internal fun mergeReadingLists(local: List<BackupReadingList>, remote: List<BackupReadingList>): List<BackupReadingList> =
    (local + remote)
        .groupBy { it.uid }
        .map { (_, copies) -> copies.maxWith(compareBy({ it.lastModifiedAt }, { it.entries.size })) }
