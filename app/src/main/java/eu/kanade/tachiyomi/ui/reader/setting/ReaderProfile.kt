package eu.kanade.tachiyomi.ui.reader.setting

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.serialization.Serializable
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore

/**
 * Tanukiyomi-specific file
 *
 * A named set of reader settings that the series it's assigned to read with instead of the global ones.
 */
@Serializable
data class ReaderProfile(
    val id: String,
    val name: String,
    /** Flag value; [ReadingMode.DEFAULT] leaves it to the global settings. An entry's own reading mode still wins. */
    val readingMode: Int = ReadingMode.DEFAULT.flagValue,
    /** Flag value; [ReaderOrientation.DEFAULT] leaves it to the global settings. An entry's own one still wins. */
    val orientation: Int = ReaderOrientation.DEFAULT.flagValue,
    /** Each setting as its preference stores it, by preference key. */
    val values: Map<String, String> = emptyMap(),
)

/** Identifies a series across devices, unlike its local id, since profile assignments sync. */
fun readerProfileKey(source: Long, url: String): String = "$source:$url"

/** The profile assigned to [seriesKey], or null when it has none or its profile was deleted on another device. */
fun List<ReaderProfile>.assignedTo(assignments: Map<String, String>, seriesKey: String): ReaderProfile? {
    val profileId = assignments[seriesKey] ?: return null
    return find { it.id == profileId }
}

/** The orientation to read with: the entry's own, else its profile's, else the global [defaultOrientation]. */
fun resolveOrientation(entryOrientation: Int, profileOrientation: Int, defaultOrientation: Int): Int {
    val unset = ReaderOrientation.DEFAULT.flagValue
    return entryOrientation.takeIf { it != unset }
        ?: profileOrientation.takeIf { it != unset }
        ?: defaultOrientation
}

/**
 * Preferences that read the [active] profile's value ahead of [base]'s, and write to that profile while one is
 * active, so a series' profile applies without touching the global settings.
 */
class ReaderProfileStore(
    private val base: PreferenceStore,
    private val active: StateFlow<ReaderProfile?>,
    private val write: (key: String, value: String?) -> Unit,
) : PreferenceStore by base {

    private val created = mutableListOf<ProfilePreference<*>>()

    /** The value of every preference this store made, as a profile stores it. */
    fun storedValues(): Map<String, String> = created.associate { it.key() to it.storedValue() }

    override fun getInt(key: String, defaultValue: Int): Preference<Int> =
        profilePreference(base.getInt(key, defaultValue), String::toIntOrNull, Int::toString)

    override fun getBoolean(key: String, defaultValue: Boolean): Preference<Boolean> =
        profilePreference(base.getBoolean(key, defaultValue), String::toBooleanStrictOrNull, Boolean::toString)

    override fun <T> getObjectFromString(
        key: String,
        defaultValue: T,
        serializer: (T) -> String,
        deserializer: (String) -> T,
    ): Preference<T> = profilePreference(
        base.getObjectFromString(key, defaultValue, serializer, deserializer),
        deserializer,
        serializer,
    )

    private fun <T> profilePreference(
        preference: Preference<T>,
        parse: (String) -> T?,
        format: (T) -> String,
    ): Preference<T> = ProfilePreference(preference, parse, format).also(created::add)

    private inner class ProfilePreference<T>(
        private val base: Preference<T>,
        private val parse: (String) -> T?,
        private val format: (T) -> String,
    ) : Preference<T> {

        fun storedValue(): String = format(get())

        private fun valueIn(profile: ReaderProfile?): T? = profile?.values?.get(key())?.let(parse)

        override fun key(): String = base.key()

        override fun get(): T = valueIn(active.value) ?: base.get()

        override fun set(value: T) {
            if (active.value != null) write(key(), format(value)) else base.set(value)
        }

        override fun isSet(): Boolean = valueIn(active.value) != null || base.isSet()

        override fun delete() {
            if (active.value != null) write(key(), null) else base.delete()
        }

        override fun defaultValue(): T = base.defaultValue()

        override fun changes(): Flow<T> = combine(base.changes(), active) { value, profile -> valueIn(profile) ?: value }
            .distinctUntilChanged()

        override fun stateIn(scope: CoroutineScope): StateFlow<T> =
            changes().stateIn(scope, SharingStarted.Eagerly, get())
    }
}
