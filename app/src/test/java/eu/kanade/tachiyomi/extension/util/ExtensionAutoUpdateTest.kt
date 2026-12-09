package eu.kanade.tachiyomi.extension.util

import eu.kanade.domain.base.BasePreferences.ExtensionInstaller
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/**
 * Tanukiyomi-specific file
 */
class ExtensionAutoUpdateTest {

    @Test
    fun `system installers always need the user`() {
        canInstallUpdateSilently(ExtensionInstaller.LEGACY, isShared = true) { true } shouldBe false
        canInstallUpdateSilently(ExtensionInstaller.PACKAGEINSTALLER, isShared = true) { true } shouldBe false
    }

    @Test
    fun `private installer is silent`() {
        canInstallUpdateSilently(ExtensionInstaller.PRIVATE, isShared = true) { false } shouldBe true
    }

    @Test
    fun `shizuku is silent only when ready`() {
        canInstallUpdateSilently(ExtensionInstaller.SHIZUKU, isShared = true) { true } shouldBe true
        canInstallUpdateSilently(ExtensionInstaller.SHIZUKU, isShared = true) { false } shouldBe false
    }

    @Test
    fun `privately installed extensions are silent with any installer`() {
        ExtensionInstaller.entries.forEach {
            canInstallUpdateSilently(it, isShared = false) { false } shouldBe true
        }
    }
}
