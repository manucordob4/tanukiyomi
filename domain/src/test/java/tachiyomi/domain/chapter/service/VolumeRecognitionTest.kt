package tachiyomi.domain.chapter.service

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode

/**
 * Tanukiyomi-specific file
 */
@Execution(ExecutionMode.CONCURRENT)
class VolumeRecognitionTest {

    private fun volume(name: String, title: String = "Some Manga") = VolumeRecognition.parseVolume(title, name)

    @Test
    fun `Vol prefix`() {
        volume("Vol.28 Ch.281") shouldBe "28"
        volume("Vol. 28 Ch. 281: Title") shouldBe "28"
        volume("vol 2 chapter 5") shouldBe "2"
        volume("Vol-3 Ch-10") shouldBe "3"
        volume("Vol_4 Ch_1") shouldBe "4"
    }

    @Test
    fun `Volume and its translations`() {
        volume("Volume 3") shouldBe "3"
        volume("Volume 3 Chapter 21: The End") shouldBe "3"
        volume("Volumen 7 Capítulo 60") shouldBe "7"
        volume("Tomo 3") shouldBe "3"
        volume("Tomo 12 Capitulo 100") shouldBe "12"
        volume("Tome 1 Chapitre 2") shouldBe "1"
    }

    @Test
    fun `Short v prefix`() {
        volume("v02 c10") shouldBe "2"
        volume("Some Manga v01") shouldBe "1"
        volume("v.5 c.40") shouldBe "5"
    }

    @Test
    fun `Leading zeros and decimals`() {
        volume("Vol.003 Ch.10") shouldBe "3"
        volume("Vol.10 Ch.100") shouldBe "10"
        volume("Vol.0 Ch.0: Prologue") shouldBe "0"
        volume("Vol.2.5 Extra") shouldBe "2.5"
        volume("Vol.2.50 Extra") shouldBe "2.5"
    }

    @Test
    fun `Same volume written twice`() {
        volume("Vol.2 Ch.10 (Volume 2)") shouldBe "2"
    }

    @Test
    fun `Different volumes are unclear`() {
        volume("Vol.1 + Vol.2") shouldBe null
        volume("v01 Vol.2") shouldBe null
    }

    @Test
    fun `No volume`() {
        volume("Chapter 281") shouldBe null
        volume("Ch.281: Title") shouldBe null
        volume("281") shouldBe null
        volume("") shouldBe null
        volume("Vol.TBD Ch.5") shouldBe null
    }

    @Test
    fun `Version after the chapter number is not a volume`() {
        volume("Ch.5 v2") shouldBe null
        volume("c010 v2") shouldBe null
        volume("Chapter 12 v3: Fixed") shouldBe null
        volume("#12 v2") shouldBe null
        volume("005 v2") shouldBe null
        volume("第12話 v2") shouldBe null
        volume("Part 1 v2") shouldBe null
        volume("Oneshot v2") shouldBe null
        volume("Vol.1 Ch.5 v2") shouldBe "1"
    }

    @Test
    fun `Underscore-separated names and short manga titles`() {
        volume("One_Piece_Vol1_Ch2", title = "One Piece") shouldBe "1"
        volume("Vol.3 Ch.12", title = "V") shouldBe "3"
    }

    @Test
    fun `Words starting like volume words`() {
        volume("Chapter 3: Volcano 2") shouldBe null
        volume("Chapter 3: Revolver 2") shouldBe null
        volume("Tomodachi 3") shouldBe null
        volume("Ch.4: Volleyball") shouldBe null
        volume("Version 2 Chapter 3") shouldBe null
        volume("Season 3 Chapter 20") shouldBe null
        volume("S3 Chapter 20") shouldBe null
    }

    @Test
    fun `Volume in the manga title is ignored`() {
        volume("Vol 2 Chapter 1", title = "Vol 2") shouldBe null
        volume("Tomo-chan wa Onnanoko Vol.4 Ch.50", title = "Tomo-chan wa Onnanoko") shouldBe "4"
    }

    @Test
    fun `Blank manga title`() {
        volume("Vol.5 Ch.1", title = "") shouldBe "5"
    }
}
