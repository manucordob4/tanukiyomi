package eu.kanade.tachiyomi.ui.browser

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/**
 * Tanukiyomi-specific file
 */
class BrowserTitlesTest {

    @Test
    fun `a chapter number in the page title splits it`() {
        assertEquals("One Piece" to "Chapter 1100", BrowserViewModel.guessTitles("One Piece Chapter 1100 - Some Site"))
        assertEquals("Dandadan" to "Capítulo 12.5", BrowserViewModel.guessTitles("Dandadan - Capítulo 12.5 | Lector"))
    }

    @Test
    fun `without a chapter the site name is dropped`() {
        assertEquals("Some Oneshot" to "Chapter 1", BrowserViewModel.guessTitles("Some Oneshot - Some Site"))
    }
}
