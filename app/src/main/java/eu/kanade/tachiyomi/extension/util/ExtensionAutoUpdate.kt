package eu.kanade.tachiyomi.extension.util

import eu.kanade.domain.base.BasePreferences.ExtensionInstaller

/**
 * Tanukiyomi-specific file
 *
 * Whether an update can be installed without the user confirming it. A privately installed extension is
 * always updated privately, whatever installer is set.
 */
fun canInstallUpdateSilently(
    installer: ExtensionInstaller,
    isShared: Boolean,
    isShizukuReady: () -> Boolean,
): Boolean {
    if (!isShared) return true
    return when (installer) {
        ExtensionInstaller.PRIVATE -> true
        ExtensionInstaller.SHIZUKU -> isShizukuReady()
        ExtensionInstaller.LEGACY, ExtensionInstaller.PACKAGEINSTALLER -> false
    }
}
