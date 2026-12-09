package tachiyomi.source.local.io

import com.hippo.unifile.UniFile
import tachiyomi.core.common.storage.extension
import tachiyomi.core.common.storage.nameWithoutExtension
import tachiyomi.core.common.util.system.ImageUtil

/**
 * Tanukiyomi-specific file
 * Whether a folder with these [children] only groups series folders instead of holding a series' chapters.
 *
 * A folder holds a series if it has chapter archives, or a subfolder with images in it. It groups series if a
 * subfolder has chapter archives or folders of its own. Anything else, like an empty folder, stays a series.
 */
internal fun isGroupFolder(children: List<UniFile>): Boolean {
    val visibleChildren = children.filterNot(::isHidden)
    if (visibleChildren.any(::isChapterFile)) return false

    var holdsSeries = false
    for (subfolder in visibleChildren.filter { it.isDirectory }) {
        val grandchildren = subfolder.listFiles().orEmpty().filterNot(::isHidden)
        if (grandchildren.any(::isPageImage)) return false
        if (grandchildren.any { it.isDirectory || isChapterFile(it) }) holdsSeries = true
    }
    return holdsSeries
}

private fun isHidden(file: UniFile) = file.name.orEmpty().startsWith('.')

private fun isChapterFile(file: UniFile) =
    file.isFile && (Archive.isSupported(file) || file.extension.equals("epub", ignoreCase = true))

// A series folder's own cover would otherwise make the group above it look like a series
private fun isPageImage(file: UniFile) =
    file.isFile && !file.nameWithoutExtension.equals("cover", ignoreCase = true) && ImageUtil.isImage(file.name)
