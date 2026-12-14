package eu.kanade.tachiyomi.ui.browser

import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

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

    @Test
    fun `only web and base64 images are saved`() {
        assertTrue(BrowserViewModel.isImageUrl("https://cdn.example.com/1.jpg"))
        assertTrue(BrowserViewModel.isImageUrl("data:image/png;base64,iVBORw0K"))
        listOf(
            "data:text/html;base64,PGI+",
            "data:image/svg+xml,<svg/>",
            "file:///sdcard/1.jpg",
            "content://media/1",
            "blob:https://example.com/x",
        ).forEach { assertFalse(BrowserViewModel.isImageUrl(it), it) }
    }

    @Test
    fun `data images decode only as base64`() {
        assertArrayEquals("hi".toByteArray(), BrowserViewModel.decodeDataImage("data:image/png;base64,aGk="))
        assertThrows<IllegalArgumentException> { BrowserViewModel.decodeDataImage("data:image/png,hi") }
        assertThrows<IllegalArgumentException> { BrowserViewModel.decodeDataImage("data:image/png;base64,**") }
    }

    @Test
    fun `other origins get only the page origin as referrer`() {
        val page = "https://user:pass@site.com/read/1?token=secret#p2"
        assertEquals(
            "https://site.com/read/1?token=secret",
            BrowserViewModel.imageHeaders(page, "UA", "https://site.com/img/1.jpg")["Referer"],
        )
        assertEquals("https://site.com/", BrowserViewModel.imageHeaders(page, "UA", "https://cdn.net/1.jpg")["Referer"])
        assertEquals(null, BrowserViewModel.imageHeaders(page, "UA", "http://site.com/1.jpg")["Referer"])
        assertEquals(null, BrowserViewModel.imageHeaders(page, "UA", "data:image/png;base64,aGk=")["Referer"])
    }

    @Test
    fun `header values stay ASCII`() {
        val headers = BrowserViewModel.imageHeaders("https://site.com/capítulo", "Móvil UA", "https://site.com/1.jpg")
        assertEquals("https://site.com/cap%C3%ADtulo", headers["Referer"])
        assertFalse("User-Agent" in headers)
    }
}
