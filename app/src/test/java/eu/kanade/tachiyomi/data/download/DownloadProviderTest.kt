package eu.kanade.tachiyomi.data.download

import eu.kanade.tachiyomi.util.lang.Hash.md5
import eu.kanade.tachiyomi.util.storage.DiskUtil
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.shouldBe
import io.mockk.mockk
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import tachiyomi.core.common.preference.InMemoryPreferenceStore
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.library.service.LibraryPreferences

class DownloadProviderTest {

    private fun provider(disallowNonAscii: Boolean): DownloadProvider {
        val preferences = LibraryPreferences(InMemoryPreferenceStore())
        preferences.disallowNonAsciiFilenames.set(disallowNonAscii)
        preferences.enableChapterNameHash.set(true)
        return DownloadProvider(mockk(relaxed = true), mockk(relaxed = true), preferences, mockk(relaxed = true), mockk(relaxed = true))
    }

    private fun dirNameBefore0210(name: String, scanlator: String?, url: String, disallowNonAscii: Boolean): String {
        val dirName = if (scanlator.isNullOrBlank()) name else "${scanlator}_$name"
        return DiskUtil.buildValidFilename(dirName, DiskUtil.MAX_FILE_NAME_BYTES - 11, disallowNonAscii) +
            "_" + md5(url).take(6)
    }

    private fun dirName0210(name: String, scanlator: String?, url: String, disallowNonAscii: Boolean): String {
        return DiskUtil.buildValidFilename(scanlator!!) + "_" +
            DiskUtil.buildValidFilename(name, DiskUtil.MAX_FILE_NAME_BYTES - 11, disallowNonAscii) +
            "_" + md5(url).take(6)
    }

    @ParameterizedTest
    @MethodSource("chapters")
    fun `finds chapters downloaded before 0_21_0 and names new ones the same`(
        name: String,
        scanlator: String?,
        disallowNonAscii: Boolean,
    ) {
        val provider = provider(disallowNonAscii)
        val expected = dirNameBefore0210(name, scanlator, URL, disallowNonAscii)

        provider.getValidChapterDirNames(name, scanlator, URL) shouldContain expected
        provider.getChapterDirName(name, scanlator, URL) shouldBe expected
    }

    @ParameterizedTest
    @MethodSource("chapters")
    fun `finds chapters downloaded by 0_21_0 and 0_21_1`(name: String, scanlator: String?, disallowNonAscii: Boolean) {
        if (scanlator.isNullOrBlank()) return

        provider(disallowNonAscii).getValidChapterDirNames(name, scanlator, URL) shouldContain
            dirName0210(name, scanlator, URL, disallowNonAscii)
    }

    @ParameterizedTest
    @MethodSource("blankScanlators")
    fun `names chapters with a blank scanlator as ones without`(scanlator: String) {
        val provider = provider(disallowNonAscii = false)

        provider.getChapterDirName("Chapter 1", scanlator, URL) shouldBe
            provider.getChapterDirName("Chapter 1", null, URL)
        provider.getValidChapterDirNames("Chapter 1", scanlator, URL) shouldBe
            provider.getValidChapterDirNames("Chapter 1", null, URL)
    }

    // TNK -->
    @Test
    fun `chapters named alike get their hashed names, others keep the plain one`() {
        val preferences = LibraryPreferences(InMemoryPreferenceStore())
        val provider = DownloadProvider(mockk(relaxed = true), mockk(relaxed = true), preferences, mockk(relaxed = true), mockk(relaxed = true))
        val first = Chapter.create().copy(id = 1, name = "Chapter 1", url = "/a")
        val second = Chapter.create().copy(id = 2, name = "Chapter 1", url = "/b")
        val other = Chapter.create().copy(id = 3, name = "Chapter 2", url = "/c")
        val chapters = listOf(first, second, other)

        val firstName = provider.getChapterDirName(first, chapters)
        val secondName = provider.getChapterDirName(second, chapters)

        firstName shouldBe "Chapter 1_" + md5("/a").take(6)
        secondName shouldBe "Chapter 1_" + md5("/b").take(6)
        provider.getValidChapterDirNames(first.name, first.scanlator, first.url) shouldContain firstName
        provider.getChapterDirName(other, chapters) shouldBe "Chapter 2"
    }
    // TNK <--

    companion object {
        private const val URL = "/chapter/1"

        @JvmStatic
        fun blankScanlators() = listOf("", "  ")

        @JvmStatic
        fun chapters() = listOf(
            Arguments.of("Chapter 1", "Group", false),
            Arguments.of(" Chapter 1", "Group", false),
            Arguments.of(".Chapter 1", "Group", false),
            Arguments.of("Chapter 1", "Group ", false),
            Arguments.of("Chapter 1", "A/B ", false),
            Arguments.of("Chapter ".repeat(40), "Group", false),
            Arguments.of("Chapter 1", "翻訳グループ", true),
            Arguments.of(" Chapter 1", null, false),
        )
    }
}
