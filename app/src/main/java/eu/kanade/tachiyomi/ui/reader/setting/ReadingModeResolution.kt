package eu.kanade.tachiyomi.ui.reader.setting

/**
 * Tanukiyomi-specific file
 *
 * The reading mode to read with: the entry's own, else its reader profile's, else its source's, else the one
 * [detectedMode] guesses from the entry, else the global [defaultMode]. Modes are flag values, where [ReadingMode.DEFAULT] means unset.
 */
fun resolveReadingMode(
    entryMode: Int,
    profileMode: Int,
    sourceMode: Int,
    detectedMode: () -> Int?,
    defaultMode: Int,
): Int {
    val unset = ReadingMode.DEFAULT.flagValue
    return entryMode.takeIf { it != unset }
        ?: profileMode.takeIf { it != unset }
        ?: sourceMode.takeIf { it != unset }
        ?: detectedMode()
        ?: defaultMode
}
