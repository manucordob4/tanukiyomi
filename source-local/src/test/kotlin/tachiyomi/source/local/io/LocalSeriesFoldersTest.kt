package tachiyomi.source.local.io

import com.hippo.unifile.UniFile
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode

/**
 * Tanukiyomi-specific file
 */
@Execution(ExecutionMode.CONCURRENT)
class LocalSeriesFoldersTest {

    @Test
    fun `A folder with chapter archives is a series`() {
        isGroupFolder(listOf(file("Ch. 1.cbz"), file("Ch. 2.cbz"))) shouldBe false
    }

    @Test
    fun `A folder with an epub is a series`() {
        isGroupFolder(listOf(file("Volume 1.epub"))) shouldBe false
    }

    @Test
    fun `A folder whose subfolders hold images is a series`() {
        isGroupFolder(listOf(folder("Ch. 1", file("001.jpg"), file("002.png")))) shouldBe false
    }

    @Test
    fun `A folder whose subfolders are series is a group`() {
        val series = folder("Series", folder("Ch. 1", file("001.jpg")), file("cover.jpg"))
        isGroupFolder(listOf(series)) shouldBe true
    }

    @Test
    fun `A folder whose subfolders hold chapter archives is a group`() {
        val series = folder("Series", file("Ch. 1.cbz"), file("cover.jpg"), file("ComicInfo.xml"))
        isGroupFolder(listOf(series)) shouldBe true
    }

    @Test
    fun `A cover in a series folder doesn't make its group a series`() {
        val series = folder("Series", file("cover.png"), folder("Ch. 1", file("001.jpg")))
        isGroupFolder(listOf(series, file("cover.jpg"))) shouldBe true
    }

    @Test
    fun `An empty folder stays a series`() {
        isGroupFolder(emptyList()) shouldBe false
    }

    @Test
    fun `Chapter folders of images without an extension stay a series`() {
        isGroupFolder(listOf(folder("Ch. 1", file("page1")), folder("Ch. 2", file("page2")))) shouldBe false
    }

    @Test
    fun `Hidden folders and files are ignored`() {
        val hiddenSeries = folder(".trash", folder("Ch. 1", file("001.jpg")))
        isGroupFolder(listOf(hiddenSeries, file(".hidden.cbz"))) shouldBe false
        isGroupFolder(listOf(hiddenSeries), allowHiddenFiles = true) shouldBe true
    }

    @Test
    fun `Non-cover artwork alongside chapters stays a group`() {
        val series = folder("Series", file("banner.jpg"), file("fanart.png"), folder("Ch. 1", file("001.jpg")))
        isGroupFolder(listOf(series)) shouldBe true
    }

    private fun file(name: String): UniFile = mockk {
        every { this@mockk.name } returns name
        every { isFile } returns true
        every { isDirectory } returns false
    }

    private fun folder(name: String, vararg children: UniFile): UniFile = mockk {
        every { this@mockk.name } returns name
        every { isFile } returns false
        every { isDirectory } returns true
        every { listFiles() } returns arrayOf(*children)
    }
}
