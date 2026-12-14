package eu.kanade.tachiyomi.ui.browser

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Tanukiyomi-specific file
 */
class BrowserUrlsTest {

    @Test
    fun `only web addresses open`() {
        assertTrue(BrowserViewModel.isWebUrl("https://example.com/a"))
        assertTrue(BrowserViewModel.isWebUrl("HTTP://example.com"))
        listOf(
            "intent://scan#Intent;scheme=zxing;end",
            "file:///sdcard/Download/a.html",
            "content://media/external/images/1",
            "tachiyomi://add-repo?url=x",
            "mihon://add-repo?url=x",
            "javascript:alert(1)",
            "data:text/html,<b>hi</b>",
            "",
        ).forEach { assertFalse(BrowserViewModel.isWebUrl(it), it) }
    }

    @Test
    fun `typed addresses always become web addresses`() {
        assertEquals("https://example.com/a", BrowserViewModel.toUrl(" https://example.com/a "))
        assertEquals("https://example.com:8080", BrowserViewModel.toUrl("example.com:8080"))
        assertEquals("https://duckduckgo.com/?q=one+piece", BrowserViewModel.toUrl("one piece"))
        listOf("file:///sdcard/a.html", "intent://x.y", "content://a.b/c", "javascript:alert(1)").forEach {
            assertTrue(BrowserViewModel.toUrl(it).startsWith("https://duckduckgo.com/?q="), it)
        }
    }
}
