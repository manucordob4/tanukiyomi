package tachiyomi.domain.readinglist.service

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore

/**
 * Tanukiyomi-specific file
 */
@Inject
@SingleIn(AppScope::class)
class ReadingListPreferences(
    preferenceStore: PreferenceStore,
) {

    /** The uid of the list Today and the widget follow, 0 for none. A uid, as list ids differ between devices. */
    val activeListUid: Preference<Long> = preferenceStore.getLong("tnk_active_reading_list_uid", NO_ACTIVE_LIST)

    companion object {
        const val NO_ACTIVE_LIST = 0L
    }
}
