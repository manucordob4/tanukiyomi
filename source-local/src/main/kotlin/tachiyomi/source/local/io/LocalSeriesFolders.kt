package tachiyomi.source.local.io

import com.hippo.unifile.UniFile
import tachiyomi.core.common.storage.extension
import tachiyomi.core.common.storage.nameWithoutExtension
import tachiyomi.core.common.util.system.ImageUtil

internal const val MAX_GROUP_DEPTH = 4

/**
 * Tanukiyomi-specific file
 * Returns the subfolder -> children map when [children] only group series folders instead of holding
 * a series' chapters, or `null` when this folder itself should be treated as a series.
 */
internal fun findGroupSubfolderChildren(
    children: List<UniFile>,
    allowHiddenFiles: Boolean = false,
): Map<UniFile, List<UniFile>>? {
    val visibleChildren = if (allowHiddenFiles) children else children.filterNot(::isHidden)
    if (visibleChildren.any(::isChapterFile)) return null

    var holdsSeries = false
    val subfolderChildren = LinkedHashMap<UniFile, List<UniFile>>()
    for (subfolder in visibleChildren.filter { it.isDirectory }) {
        val rawGrandchildren = subfolder.listFiles().orEmpty().toList()
        val grandchildren = if (allowHiddenFiles) rawGrandchildren else rawGrandchildren.filterNot(::isHidden)
        val hasNestedContent = grandchildren.any { it.isDirectory || isChapterFile(it) }
        // Non-cover images alongside chapter folders/archives (e.g. banner.jpg, fanart.jpg) stay part of a series
        if (!hasNestedContent && grandchildren.any(::isPageImage)) return null
        if (hasNestedContent) holdsSeries = true
        subfolderChildren[subfolder] = rawGrandchildren
    }
    return subfolderChildren.takeIf { holdsSeries }
}

internal fun isGroupFolder(
    children: List<UniFile>,
    allowHiddenFiles: Boolean = false,
): Boolean = findGroupSubfolderChildren(children, allowHiddenFiles) != null

private fun isHidden(file: UniFile) = file.name.orEmpty().startsWith('.')

private fun isChapterFile(file: UniFile) =
    file.isFile &&
        (Archive.isSupported(file) || file.extension.equals("epub", true) || CstrArchive.isCstrName(file.name))

// A series folder's own cover would otherwise make the group above it look like a series
private fun isPageImage(file: UniFile) =
    file.isFile && !file.nameWithoutExtension.equals("cover", ignoreCase = true) && ImageUtil.isImage(file.name)
