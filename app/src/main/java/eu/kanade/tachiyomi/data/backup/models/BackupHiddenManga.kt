package eu.kanade.tachiyomi.data.backup.models

import kotlinx.serialization.Serializable
import kotlinx.serialization.protobuf.ProtoNumber
import tachiyomi.domain.hiddenmanga.model.HiddenManga

/**
 * Tanukiyomi-specific file
 */
@Serializable
data class BackupHiddenManga(
    @ProtoNumber(1) val source: Long = 0,
    @ProtoNumber(2) val url: String = "",
    @ProtoNumber(3) val title: String = "",
    @ProtoNumber(4) val lastModifiedAt: Long = 0,
    @ProtoNumber(5) val deleted: Boolean = false,
) {
    fun toHiddenManga() = HiddenManga(source, url, title, lastModifiedAt, deleted)
}

fun HiddenManga.toBackupHiddenManga() = BackupHiddenManga(source, url, title, lastModifiedAt, deleted)
