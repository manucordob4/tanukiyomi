package eu.kanade.tachiyomi.network

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/**
 * Tanukiyomi-specific file
 */
class CookieImportTest {

    private val now = 1_700_000_000_000L
    private val future = "1900000000"

    @Test
    fun `parses netscape lines, skipping comments, blanks and bad lines`() {
        val text = """
            # Netscape HTTP Cookie File

            .example.com	TRUE	/	TRUE	$future	cf_clearance	abc
            #HttpOnly_site.org	FALSE	/path	FALSE	0	session	xyz
            old.com	FALSE	/	FALSE	1000	expired	v
            not a cookie line
            bad.com	FALSE	/	FALSE	notanumber	n	v
        """.trimIndent()

        val result = parseCookieFile(text, now)

        result.skipped shouldBe 3
        val (persistent, session) = result.cookies
        persistent.name shouldBe "cf_clearance"
        persistent.domain shouldBe "example.com"
        persistent.hostOnly shouldBe false
        persistent.secure shouldBe true
        persistent.httpOnly shouldBe false
        persistent.expiresAt shouldBe future.toLong() * 1000
        session.name shouldBe "session"
        session.hostOnly shouldBe true
        session.httpOnly shouldBe true
        session.persistent shouldBe false
        session.path shouldBe "/path"
        session.importUrl().toString() shouldBe "https://site.org/path"
    }

    @Test
    fun `parses json exports, skipping expired and malformed entries`() {
        val text = """
            [
              {"name": "a", "value": "1", "domain": ".example.com", "path": "/", "expirationDate": $future.5,
               "secure": true, "httpOnly": true, "hostOnly": false},
              {"name": "b", "value": "2", "domain": "example.com", "session": true},
              {"name": "c", "value": "3", "domain": "example.com", "expires": -1},
              {"name": "old", "value": "4", "domain": "example.com", "expirationDate": 1000},
              {"value": "no name", "domain": "example.com"},
              "nonsense"
            ]
        """.trimIndent()

        val result = parseCookieFile(text, now)

        result.skipped shouldBe 3
        result.cookies.map { it.name } shouldBe listOf("a", "b", "c")
        val first = result.cookies[0]
        first.domain shouldBe "example.com"
        first.hostOnly shouldBe false
        first.secure shouldBe true
        first.httpOnly shouldBe true
        first.expiresAt shouldBe future.toLong() * 1000 + 500
        result.cookies[1].hostOnly shouldBe true
        result.cookies[1].path shouldBe "/"
        result.cookies[1].persistent shouldBe false
        result.cookies[2].persistent shouldBe false
    }

    @Test
    fun `invalid json counts as one skipped entry`() {
        parseCookieFile("[not json", now) shouldBe CookieImport(emptyList(), 1)
    }

    @Test
    fun `rejects attribute injection, non-finite or string expiry, json null, and public suffixes`() {
        val netscape = """
            .example.com	TRUE	/	FALSE	NaN	bad_nan	1
            .example.com	TRUE	/	FALSE	Infinity	bad_inf	1
            .example.com	TRUE	/	FALSE	$future	injected	abc; domain=.evil.com
            .com	TRUE	/	FALSE	$future	tld	1
        """.trimIndent()
        parseCookieFile(netscape, now) shouldBe CookieImport(emptyList(), 4)

        val json = """
            [
              {"name": null, "value": null, "domain": null},
              {"name": "iso", "value": "1", "domain": "example.com", "expirationDate": "2020-01-01T00:00:00Z"},
              {"name": "semi", "value": "a; path=/", "domain": "example.com"},
              {"name": "tld", "value": "1", "domain": ".com", "hostOnly": false}
            ]
        """.trimIndent()
        parseCookieFile(json, now) shouldBe CookieImport(emptyList(), 4)
    }
}
