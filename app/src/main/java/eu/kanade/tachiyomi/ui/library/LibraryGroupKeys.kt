// Adapted from https://github.com/Jays2Kings/tachiyomiJ2K
// Copyright Jays2Kings, Apache-2.0
package eu.kanade.tachiyomi.ui.library

import android.content.Context
import eu.kanade.tachiyomi.util.system.LocaleHelper
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.domain.library.model.LibraryGroup
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.i18n.MR

/**
 * Tanukiyomi-specific file
 * Group names an entry belongs to when the library is grouped by tag, author or language, from J2K.
 * The library and the library update worker share it, so refreshing a group updates exactly the entries it shows.
 * An entry with no value goes to the "Unknown" group.
 */
suspend fun Manga.libraryGroupKeys(groupType: Int, context: Context, sourceManager: SourceManager): List<String> {
    val rawKeys = when (groupType) {
        LibraryGroup.BY_TAG -> genre.orEmpty()
        LibraryGroup.BY_AUTHOR -> author.orEmpty().split(",")
        LibraryGroup.BY_LANGUAGE -> listOf(
            LocaleHelper.getSourceDisplayName(sourceManager.getOrStub(source).lang.ifBlank { null }, context),
        )
        else -> emptyList()
    }
    val keys = rawKeys
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinctBy { it.lowercase() }
    return keys.ifEmpty { listOf(context.stringResource(MR.strings.unknown)) }
}
