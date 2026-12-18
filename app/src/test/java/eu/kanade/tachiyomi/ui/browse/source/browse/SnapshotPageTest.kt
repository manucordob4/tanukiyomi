package eu.kanade.tachiyomi.ui.browse.source.browse

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/**
 * Tanukiyomi-specific file
 */
class SnapshotPageTest {

    private val entries = (1..250).toList()

    @Test
    fun `pages split the list and say whether more follow`() {
        assertEquals((1..100).toList() to true, entries.pageOf(1))
        assertEquals((201..250).toList() to false, entries.pageOf(3))
    }

    @Test
    fun `a page past the end is empty`() {
        assertEquals(emptyList<Int>() to false, entries.pageOf(4))
    }

    @Test
    fun `an exact multiple has no page after its last`() {
        assertEquals((101..200).toList() to false, (1..200).toList().pageOf(2))
    }
}
