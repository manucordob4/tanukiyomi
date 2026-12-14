package eu.kanade.tachiyomi.data.backup.create

import eu.kanade.tachiyomi.BuildConfig
import io.kotest.matchers.shouldBe
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.jupiter.api.Test

/**
 * Tanukiyomi-specific file
 */
class WebDavBackupClientTest {

    private val folder = "https://dav.example.com/remote.php/dav/files/me/Tanukiyomi/".toHttpUrl()

    @Test
    fun `parses file names and skips folders`() {
        val xml = """
            <?xml version="1.0" encoding="utf-8"?>
            <d:multistatus xmlns:d="DAV:">
              <d:response>
                <d:href>/remote.php/dav/files/me/Tanukiyomi/</d:href>
                <d:propstat><d:prop><d:resourcetype><d:collection/></d:resourcetype></d:prop></d:propstat>
              </d:response>
              <d:response>
                <d:href>/remote.php/dav/files/me/Tanukiyomi/a%20backup.tachibk</d:href>
                <d:propstat><d:prop><d:resourcetype/></d:prop></d:propstat>
              </d:response>
              <d:response>
                <d:href>https://dav.example.com/remote.php/dav/files/me/Tanukiyomi/other.tachibk</d:href>
                <d:propstat><d:prop><d:resourcetype/></d:prop></d:propstat>
              </d:response>
              <d:response>
                <d:href>/remote.php/dav/files/me/Tanukiyomi/sub/</d:href>
                <d:propstat><d:prop><d:resourcetype><d:collection/></d:resourcetype></d:prop></d:propstat>
              </d:response>
            </d:multistatus>
        """.trimIndent()

        parsePropfindFileNames(xml, folder) shouldBe listOf("a backup.tachibk", "other.tachibk")
    }

    @Test
    fun `parses any namespace prefix or none`() {
        val prefixed = """
            <D:multistatus xmlns:D="DAV:">
              <D:response><D:href>backup.tachibk</D:href><D:propstat><D:prop><D:resourcetype/></D:prop></D:propstat></D:response>
            </D:multistatus>
        """.trimIndent()
        val unprefixed = """
            <multistatus xmlns="DAV:">
              <response><href>backup.tachibk</href><propstat><prop><resourcetype/></prop></propstat></response>
            </multistatus>
        """.trimIndent()

        parsePropfindFileNames(prefixed, folder) shouldBe listOf("backup.tachibk")
        parsePropfindFileNames(unprefixed, folder) shouldBe listOf("backup.tachibk")
    }

    @Test
    fun `keeps the newest automatic backups and ignores other files`() {
        val prefix = BuildConfig.APPLICATION_ID
        val names = listOf(
            "${prefix}_2026-01-03_10-00.tachibk",
            "${prefix}_2026-01-05_10-00.tachibk",
            "${prefix}_2026-01-01_10-00.tachibk",
            "${prefix}_2026-01-04_10-00.tachibk",
            "${prefix}_2026-01-02_10-00.tachibk",
            "${prefix}_2026-01-06_10-00-30.tachibk",
            "manual.tachibk",
            "notes.txt",
        )

        backupsToDelete(names, keep = 4) shouldBe listOf(
            "${prefix}_2026-01-02_10-00.tachibk",
            "${prefix}_2026-01-01_10-00.tachibk",
        )
        backupsToDelete(names.take(3), keep = 4) shouldBe emptyList()
    }

    @Test
    fun `builds the folder and file URLs`() {
        val server = "http://192.168.1.10:8080".toHttpUrl()

        folderUrl(server, "Tanukiyomi").toString() shouldBe "http://192.168.1.10:8080/Tanukiyomi/"
        folderUrl(server, "/backups/my phone/").toString() shouldBe "http://192.168.1.10:8080/backups/my%20phone/"
        folderUrl("https://host/dav/".toHttpUrl(), "").toString() shouldBe "https://host/dav/"
        fileUrl(folderUrl(server, "Tanukiyomi"), "a.tachibk").toString() shouldBe
            "http://192.168.1.10:8080/Tanukiyomi/a.tachibk"
    }

    @Test
    fun `keeps credentials only on the same host and port without leaving https`() {
        val https = "https://dav.example.com/a".toHttpUrl()
        val http = "http://dav.example.com/a".toHttpUrl()

        redirectKeepsCredentials(https, "https://dav.example.com/b".toHttpUrl()) shouldBe true
        redirectKeepsCredentials(http, "https://dav.example.com/b".toHttpUrl()) shouldBe true
        redirectKeepsCredentials(http, "http://dav.example.com/b".toHttpUrl()) shouldBe true
        redirectKeepsCredentials(https, http) shouldBe false
        redirectKeepsCredentials(https, "https://dav.example.com:8443/b".toHttpUrl()) shouldBe false
        redirectKeepsCredentials("http://dav.example.com:8080/a".toHttpUrl(), "https://dav.example.com/b".toHttpUrl()) shouldBe false
        redirectKeepsCredentials(https, "https://other.example.com/a".toHttpUrl()) shouldBe false
    }

    @Test
    fun `skips parent traversal, self hrefs, trailing slash folders, and non-2xx propstats`() {
        val xml = """
            <d:multistatus xmlns:d="DAV:">
              <d:response>
                <d:href>/remote.php/dav/files/me/Tanukiyomi</d:href>
                <d:propstat><d:prop><d:resourcetype/></d:prop><d:status>HTTP/1.1 200 OK</d:status></d:propstat>
              </d:response>
              <d:response>
                <d:href>/remote.php/dav/files/me/Tanukiyomi/%2E%2E</d:href>
                <d:propstat><d:prop><d:resourcetype/></d:prop><d:status>HTTP/1.1 200 OK</d:status></d:propstat>
              </d:response>
              <d:response>
                <d:href>/remote.php/dav/files/me/Tanukiyomi/missing.tachibk</d:href>
                <d:propstat><d:prop><d:resourcetype/></d:prop><d:status>HTTP/1.1 404 Not Found</d:status></d:propstat>
              </d:response>
              <d:response>
                <d:href>/remote.php/dav/files/me/Tanukiyomi/valid.tachibk</d:href>
                <d:propstat><d:prop><d:resourcetype/></d:prop><d:status>HTTP/1.1 200 OK</d:status></d:propstat>
              </d:response>
            </d:multistatus>
        """.trimIndent()

        parsePropfindFileNames(xml, folder) shouldBe listOf("valid.tachibk")
    }

    @Test
    fun `moves the MOVE destination along with a redirect`() {
        val from = "http://dav.example.com/files/me/Chapters/a.cbz.part".toHttpUrl()
        val destination = "http://dav.example.com/files/me/Chapters/a.cbz".toHttpUrl()

        redirectedDestination(from, "https://dav.example.com/files/me/Chapters/a.cbz.part".toHttpUrl(), destination) shouldBe
            "https://dav.example.com/files/me/Chapters/a.cbz".toHttpUrl()
        redirectedDestination(from, "http://dav.example.com/dav/files/me/Chapters/a.cbz.part".toHttpUrl(), destination) shouldBe
            "http://dav.example.com/dav/files/me/Chapters/a.cbz".toHttpUrl()
        redirectedDestination(from, "http://dav.example.com/remote/me/Chapters/a.cbz.part".toHttpUrl(), destination) shouldBe
            "http://dav.example.com/remote/me/Chapters/a.cbz".toHttpUrl()
    }

    @Test
    fun `keeps the MOVE destination path when the redirect renames the file`() {
        val from = "http://dav.example.com/files/a.cbz.part".toHttpUrl()
        val destination = "http://dav.example.com/files/a.cbz".toHttpUrl()

        redirectedDestination(from, "https://dav.example.com/other/b.part".toHttpUrl(), destination) shouldBe
            "https://dav.example.com/files/a.cbz".toHttpUrl()
    }
}
