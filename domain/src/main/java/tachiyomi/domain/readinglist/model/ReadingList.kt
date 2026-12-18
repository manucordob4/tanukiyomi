package tachiyomi.domain.readinglist.model

/**
 * Tanukiyomi-specific file
 * An ordered list of series the user reads one after another, apart from categories.
 */
data class ReadingList(
    val id: Long,
    val uid: Long,
    val name: String,
    val entryCount: Long,
)

/**
 * A list as it travels in backups and sync, with its entries named by source and url since ids differ between
 * devices. Whole lists replace each other: the one changed last wins.
 */
data class ReadingListSnapshot(
    val uid: Long,
    val name: String,
    val lastModifiedAt: Long,
    val deleted: Boolean,
    val entries: List<ReadingListEntryKey>,
)

data class ReadingListEntryKey(val source: Long, val url: String)

/** The snapshots from [incoming] that are newer than the local list with the same uid, or that are new here. */
fun newerThanLocal(local: List<ReadingListSnapshot>, incoming: List<ReadingListSnapshot>): List<ReadingListSnapshot> {
    val localByUid = local.associateBy { it.uid }
    val copyComparator = compareBy<ReadingListSnapshot> { it.lastModifiedAt }.thenBy { it.entries.size }
    return incoming
        .groupBy { it.uid }
        .map { (_, copies) -> copies.maxWith(copyComparator) }
        .filter { snapshot ->
            val localList = localByUid[snapshot.uid] ?: return@filter !snapshot.deleted
            snapshot.lastModifiedAt > localList.lastModifiedAt ||
                (snapshot.lastModifiedAt == localList.lastModifiedAt && snapshot.entries.size > localList.entries.size)
        }
}
