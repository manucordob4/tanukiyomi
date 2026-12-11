package eu.kanade.tachiyomi.ui.main

/**
 * Tanukiyomi-specific file
 *
 * [MainActivity] as the manifest declares it. The name `MainActivity` is left to the default launcher icon's alias, so
 * home screen shortcuts made before the app icon could be chosen still point at an icon, and the app opens itself
 * through this name, which no icon choice disables.
 */
class MainActivityHost : MainActivity()
