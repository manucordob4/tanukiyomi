// Adapted from https://github.com/komikku-app/komikku
// Copyright Cuong-Tran, Apache-2.0
package tachiyomi.domain.history.service

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.preference.TriState
import tachiyomi.core.common.preference.getEnum

/**
 * Tanukiyomi-specific file
 */
@Inject
@SingleIn(AppScope::class)
class HistoryPreferences(
    preferenceStore: PreferenceStore,
) {

    val filterUnfinishedEntry: Preference<TriState> = preferenceStore.getEnum(
        "pref_filter_history_unfinished_entry",
        TriState.DISABLED,
    )

    val filterUnfinishedChapter: Preference<TriState> = preferenceStore.getEnum(
        "pref_filter_history_unfinished_chapter",
        TriState.DISABLED,
    )

    /** Minutes of reading a day to aim for; 0 turns the goal off. */
    val dailyReadingGoal: Preference<Int> = preferenceStore.getInt("pref_daily_reading_goal_minutes", 0)
}
