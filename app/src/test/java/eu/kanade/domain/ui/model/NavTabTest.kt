package eu.kanade.domain.ui.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/**
 * Tanukiyomi-specific file
 */
class NavTabTest {

    @Test
    fun `a saved order round-trips`() {
        val order = listOf(NavTab.BROWSE, NavTab.FILES, NavTab.LIBRARY, NavTab.TODAY, NavTab.UPDATES)
        assertEquals(order, NavTab.deserializeOrder(NavTab.serializeOrder(order)))
    }

    @Test
    fun `an empty value gives the default order`() {
        assertEquals(NavTab.entries, NavTab.deserializeOrder(""))
    }

    @Test
    fun `unknown and repeated names are dropped and missing tabs are appended`() {
        assertEquals(
            listOf(NavTab.UPDATES, NavTab.TODAY, NavTab.LIBRARY, NavTab.BROWSE, NavTab.FILES),
            NavTab.deserializeOrder("UPDATES,FEED,UPDATES"),
        )
    }

    @Test
    fun `a saved History takes Today in its place`() {
        assertEquals(
            listOf(NavTab.LIBRARY, NavTab.TODAY, NavTab.UPDATES, NavTab.BROWSE, NavTab.FILES),
            NavTab.deserializeOrder("LIBRARY,HISTORY,UPDATES,BROWSE,FILES"),
        )
    }
}
