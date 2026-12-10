package eu.kanade.tachiyomi.util.view

import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import android.view.View
import android.view.Window
import android.view.WindowManager
import android.view.inspector.WindowInspector

fun Window.setSecureScreen(enabled: Boolean) {
    if (enabled) {
        setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
    } else {
        clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }
}

// TNK -->
private const val DIALOG_BLUR_RADIUS_DP = 16

/**
 * Blurs the content of this window while one of the app's dialogs is open over it. Done in the app rather than with
 * the window blur flags, which many devices don't support. Does nothing below Android 12.
 */
fun Window.blurBehindDialogs() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
    val content = decorView.findViewById<View>(android.R.id.content)
    val radius = DIALOG_BLUR_RADIUS_DP * decorView.resources.displayMetrics.density
    val blur = RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.CLAMP)
    decorView.viewTreeObserver.addOnWindowFocusChangeListener { hasFocus ->
        // Menus and other popups are panels, so only a dialog is an application window besides this one
        val isDialogOpen = !hasFocus && WindowInspector.getGlobalWindowViews().any { view ->
            val type = (view.layoutParams as? WindowManager.LayoutParams)?.type
            view !== decorView && type == WindowManager.LayoutParams.TYPE_APPLICATION
        }
        content.setRenderEffect(if (isDialogOpen) blur else null)
    }
}
// TNK <--
