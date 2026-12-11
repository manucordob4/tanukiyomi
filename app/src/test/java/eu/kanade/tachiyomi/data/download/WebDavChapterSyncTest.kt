package eu.kanade.tachiyomi.data.download

import eu.kanade.tachiyomi.data.backup.create.folderUrl
import io.kotest.matchers.shouldBe
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.jupiter.api.Test

/**
 * Tanukiyomi-specific file
 */
class WebDavChapterSyncTest {

    @Test
    fun `uploads only finished CBZ chapters the server lacks`() {
        val local = listOf(
            "Ch. 2.cbz",
            "Ch. 1.cbz",
            "Ch. 3.cbz_tmp",
            "Ch. 4",
            "ComicInfo.xml",
            ".nomedia",
        )
        val remote = listOf("Ch. 1.cbz", "Ch. 5.cbz", "Ch. 2.cbz.part")

        chaptersToUpload(local, remote) shouldBe listOf("Ch. 2.cbz")
        chaptersToUpload(local, emptyList()) shouldBe listOf("Ch. 1.cbz", "Ch. 2.cbz")
        chaptersToUpload(local, listOf("Ch. 1.cbz", "Ch. 2.cbz")) shouldBe emptyList()
    }

    @Test
    fun `puts chapters under the WebDAV folder by source and entry, without categories`() {
        val path = remoteChapterFolder("Tanukiyomi", "MangaDex (EN)", "One Piece")

        path shouldBe "Tanukiyomi/Chapters/MangaDex (EN)/One Piece"
        folderUrl("http://localhost:8080/dav".toHttpUrl(), path).toString() shouldBe
            "http://localhost:8080/dav/Tanukiyomi/Chapters/MangaDex%20(EN)/One%20Piece/"
    }
}
