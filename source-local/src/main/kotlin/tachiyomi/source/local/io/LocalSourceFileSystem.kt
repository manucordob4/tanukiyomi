package tachiyomi.source.local.io

import android.content.Context
import androidx.core.net.toUri
import com.hippo.unifile.UniFile
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import tachiyomi.domain.storage.service.StorageManager

@Inject
@SingleIn(AppScope::class)
class LocalSourceFileSystem(
    private val storageManager: StorageManager,
    // TNK -->
    private val context: Context,
    // TNK <--
) {

    // TNK -->
    /** The file or folder a [LocalBook.FILE_PREFIX] URL names, if it can still be read. */
    fun resolveBook(url: String): UniFile? {
        if (!LocalBook.isFileBook(url)) return null
        return UniFile.fromUri(context, url.removePrefix(LocalBook.FILE_PREFIX).toUri())
            ?.takeIf { it.exists() && it.canRead() }
    }
    // TNK <--

    fun getBaseDirectory(): UniFile? {
        return storageManager.getLocalSourceDirectory()
    }

    fun getFilesInBaseDirectory(): List<UniFile> {
        return getBaseDirectory()?.listFiles().orEmpty().toList()
    }

    fun getMangaDirectory(name: String): UniFile? {
        // TNK -->
        // A series inside grouping folders has its path from the base directory as its name
        return name.split('/')
            .filter { it.isNotEmpty() }
            .fold(getBaseDirectory()) { directory, segment -> directory?.findFile(segment) }
            // TNK <--
            ?.takeIf { it.isDirectory }
    }

    fun getFilesInMangaDirectory(name: String): List<UniFile> {
        return getMangaDirectory(name)?.listFiles().orEmpty().toList()
    }
}
