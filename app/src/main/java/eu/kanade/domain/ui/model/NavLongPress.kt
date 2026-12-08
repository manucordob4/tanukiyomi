// Adapted from https://github.com/null2264/yokai
// Copyright Ahmad Ansori Palembani, AshbornXS, Apache-2.0
package eu.kanade.domain.ui.model

import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.MR

/**
 * Tanukiyomi-specific file
 * What a long press on the Browse navigation item does.
 */
enum class BrowseNavLongPress(val titleRes: StringResource) {
    EXTENSIONS(MR.strings.label_extensions),
    GLOBAL_SEARCH(MR.strings.action_global_search),
}

/** What a long press on the Updates or History navigation item does. */
enum class RecentsNavLongPress(val titleRes: StringResource) {
    DOWNLOAD_QUEUE(MR.strings.label_download_queue),
    RESUME_READING(MR.strings.action_resume),
}
