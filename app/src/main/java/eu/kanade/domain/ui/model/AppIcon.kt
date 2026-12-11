package eu.kanade.domain.ui.model

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import dev.icerock.moko.resources.StringResource
import eu.kanade.tachiyomi.ui.main.MainActivity
import tachiyomi.i18n.tnk.TNKMR

/**
 * Tanukiyomi-specific file
 *
 * Launcher icons, each an activity alias of [MainActivity] in the manifest. Exactly one is enabled.
 */
enum class AppIcon(val alias: String, val titleRes: StringResource) {
    // Named as the launcher entry was before icons could be chosen, keeping the shortcuts made then
    DEFAULT("MainActivity", TNKMR.strings.app_icon_default),
    NIGHT("IconNight", TNKMR.strings.app_icon_night),
    MATCHA("IconMatcha", TNKMR.strings.app_icon_matcha),
    SAKURA("IconSakura", TNKMR.strings.app_icon_sakura),
    ;

    /**
     * Shows this icon in the launcher instead of the others, if it isn't already. Launchers may drop it from the home
     * screen, and the system closes the app's task opened through the icon it hides, so it's called as the app leaves.
     */
    fun apply(context: Context) {
        val packageManager = context.packageManager
        val shown = entries.filter { icon ->
            when (packageManager.getComponentEnabledSetting(icon.component(context))) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
                PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> icon == DEFAULT
                else -> false
            }
        }
        if (shown == listOf(this)) return
        // Enabled first, so the app is never left without a launcher entry
        val ordered = listOf(this) + entries.filter { it != this }
        ordered.forEach { icon ->
            val state = if (icon == this) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            }
            packageManager.setComponentEnabledSetting(icon.component(context), state, PackageManager.DONT_KILL_APP)
        }
    }

    // Alias names resolve against the manifest's namespace, which differs from the application ID
    private fun component(context: Context) =
        ComponentName(context.packageName, "${MainActivity::class.java.packageName}.$alias")
}
