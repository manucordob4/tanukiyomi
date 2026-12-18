package eu.kanade.tachiyomi.ui.reader.setting

import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.InMemoryPreferenceStore
import tachiyomi.core.common.preference.getEnum

/**
 * Tanukiyomi-specific file
 */
class ReaderProfileTest {

    private val manga = ReaderProfile(id = "a", name = "Manga")
    private val webtoon = ReaderProfile(id = "b", name = "Webtoon")
    private val profiles = listOf(manga, webtoon)

    @Test
    fun `finds the profile assigned to a series by source and url`() {
        val assignments = mapOf(readerProfileKey(1, "/x") to "b")
        profiles.assignedTo(assignments, readerProfileKey(1, "/x")) shouldBe webtoon
        profiles.assignedTo(assignments, readerProfileKey(2, "/x")) shouldBe null
    }

    @Test
    fun `a series whose profile was deleted reads with the global settings`() {
        val assignments = mapOf(readerProfileKey(1, "/x") to "gone")
        profiles.assignedTo(assignments, readerProfileKey(1, "/x")) shouldBe null
    }

    @Test
    fun `orientation comes from the entry, then the profile, then the global setting`() {
        val unset = ReaderOrientation.DEFAULT.flagValue
        val portrait = ReaderOrientation.PORTRAIT.flagValue
        val landscape = ReaderOrientation.LANDSCAPE.flagValue
        val free = ReaderOrientation.FREE.flagValue
        resolveOrientation(portrait, landscape, free) shouldBe portrait
        resolveOrientation(unset, landscape, free) shouldBe landscape
        resolveOrientation(unset, unset, free) shouldBe free
    }

    private enum class Side { LEFT, RIGHT }

    private class Fixture {
        val base = InMemoryPreferenceStore()
        val active = MutableStateFlow<ReaderProfile?>(null)
        val store = ReaderProfileStore(base, active) { key, value ->
            val profile = active.value!!
            active.value = profile.copy(values = if (value == null) profile.values - key else profile.values + (key to value))
        }
        val crop = store.getBoolean("crop", false)
        val scale = store.getInt("scale", 1)
        val side = store.getEnum("side", Side.LEFT)
    }

    @Test
    fun `without a profile the global values are read and written`() {
        with(Fixture()) {
            crop.set(true)
            crop.get() shouldBe true
        }
    }

    @Test
    fun `a profile's values win and its edits leave the global ones alone`() {
        with(Fixture()) {
            scale.set(2)
            active.value = ReaderProfile(id = "p", name = "P", values = mapOf("scale" to "3", "side" to "RIGHT"))
            scale.get() shouldBe 3
            side.get() shouldBe Side.RIGHT
            // Not in the profile, so the global value
            crop.get() shouldBe false

            crop.set(true)
            active.value!!.values["crop"] shouldBe "true"
            crop.get() shouldBe true

            active.value = null
            crop.get() shouldBe false
            scale.get() shouldBe 2
        }
    }

    @Test
    fun `changes follow the profile coming and going`() {
        with(Fixture()) {
            active.value = ReaderProfile(id = "p", name = "P", values = mapOf("scale" to "4"))
            runBlocking { scale.changes().first() } shouldBe 4
            active.value = null
            runBlocking { scale.changes().first() } shouldBe 1
        }
    }

    @Test
    fun `stored values capture every profile setting as the profile keeps it`() {
        with(Fixture()) {
            active.value = ReaderProfile(id = "p", name = "P", values = mapOf("side" to "RIGHT"))
            store.storedValues() shouldBe mapOf("crop" to "false", "scale" to "1", "side" to "RIGHT")
        }
    }
}
