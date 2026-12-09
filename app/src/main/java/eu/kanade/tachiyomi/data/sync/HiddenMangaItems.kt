package eu.kanade.tachiyomi.data.sync

import eu.kanade.tachiyomi.data.backup.models.BackupHiddenManga
import eu.kanade.tachiyomi.data.backup.models.BackupSyncItem
import kotlinx.serialization.protobuf.ProtoBuf
import logcat.LogPriority
import logcat.logcat

/**
 * Tanukiyomi-specific file
 *
 * Hidden series as SyncYomi items, like [readingListItems]: the version is the last hide or show in milliseconds.
 */
internal const val ITEM_KIND_HIDDEN_MANGA = "tnk.hidden_manga"

internal fun hiddenMangaItems(entries: List<BackupHiddenManga>, protoBuf: ProtoBuf): List<BackupSyncItem> =
    entries.map { entry ->
        BackupSyncItem(
            kind = ITEM_KIND_HIDDEN_MANGA,
            key = "${entry.source}:${entry.url}",
            version = entry.lastModifiedAt,
            modifiedAt = entry.lastModifiedAt / 1000,
            payload = protoBuf.encodeToByteArray(BackupHiddenManga.serializer(), entry),
        )
    }

internal fun hiddenMangaFromItems(items: List<BackupSyncItem>, protoBuf: ProtoBuf): List<BackupHiddenManga> =
    items
        .filter { it.kind == ITEM_KIND_HIDDEN_MANGA }
        .mapNotNull { item ->
            try {
                protoBuf.decodeFromByteArray(BackupHiddenManga.serializer(), item.payload)
            } catch (e: IllegalArgumentException) {
                logcat("HiddenMangaItems", LogPriority.WARN) { "Skipped an unreadable ${item.kind} item: ${e::class.simpleName}" }
                null
            }
        }

/** Of each series, the hide or show made last; on a tie the show wins, so a series isn't hidden by mistake. */
internal fun mergeHiddenManga(local: List<BackupHiddenManga>, remote: List<BackupHiddenManga>): List<BackupHiddenManga> =
    (local + remote)
        .groupBy { it.source to it.url }
        .map { (_, copies) -> copies.maxWith(compareBy({ it.lastModifiedAt }, { it.deleted })) }
