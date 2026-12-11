// Adapted from https://github.com/HaoweiLi97/mihon_img_upscale
// Copyright HaoweiLi97, Apache-2.0
package tachiyomi.source.local.io

import android.content.Context
import tachiyomi.core.common.util.system.ImageUtil
import java.io.File
import java.security.MessageDigest

/**
 * Tanukiyomi-specific file
 * A comic opened from the Files tab: a local-source entry whose URL names the file or folder itself, so the
 * reader, history and progress work as for any other entry.
 */
object LocalBook {
    /** Followed by a document URI. */
    const val FILE_PREFIX = "local-file:"

    /** Followed by `//<protocol>/<connection id>/<archive|directory>/<path>`. */
    const val REMOTE_PREFIX = "local-remote:"

    fun isBook(url: String): Boolean = isFileBook(url) || isRemoteBook(url)

    fun isFileBook(url: String): Boolean = url.startsWith(FILE_PREFIX)

    fun isRemoteBook(url: String): Boolean = url.startsWith(REMOTE_PREFIX)

    /** Where a book's cover is kept: the folder is the user's, so nothing is written to it. */
    fun coverFile(context: Context, url: String): File {
        val hash = MessageDigest.getInstance("SHA-256").digest(url.toByteArray()).joinToString("") { "%02x".format(it) }
        return File(context.filesDir, "files_covers/$hash.jpg")
    }

    fun isImageName(name: String): Boolean = extension(name) in imageExtensions

    fun isComicName(name: String): Boolean = extension(name) in comicExtensions

    private fun extension(name: String) = name.substringAfterLast('.', "").lowercase()

    private val imageExtensions = ImageUtil.ImageType.entries.map { it.extension }.toSet() + setOf("jpeg", "jpe", "heic")

    private val comicExtensions = setOf("zip", "cbz", "rar", "cbr", "7z", "cb7", "tar", "cbt", "epub", CstrArchive.EXTENSION)
}
