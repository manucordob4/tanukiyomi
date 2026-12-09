package tachiyomi.domain.chapter.service

/**
 * Tanukiyomi-specific file
 * Recognizes the volume of a chapter from its name, e.g. "Vol.28 Ch.281", "Volume 3", "v02 c10" or "Tomo 3".
 * Conservative: a name that is unclear about its volume has none.
 */
object VolumeRecognition {

    private const val NUMBER = """([0-9]+(?:\.[0-9]+)?)"""
    private const val START = """(?<![a-zA-Z0-9])"""
    private const val END = """(?![a-zA-Z0-9])"""

    /**
     * A volume word right before its number, e.g. Vol.28, Volume 3, Volumen 2, Tomo 3, Tome 1
     */
    private val volumeWord = Regex("""$START(?:vol|volume|volumen|tomo|tome)\.?[\s_-]*$NUMBER$END""")

    /**
     * A bare v right before its number, e.g. v02
     */
    private val shortVolume = Regex("""${START}v\.?$NUMBER$END""")

    /**
     * A chapter, episode, part or oneshot marker. A bare v after one is a version, e.g. Ch.5 v2, #12 v2, 005 v2.
     */
    private val chapterIndicator = Regex(
        """$START(?:c|ch|chap|chapter|cap|capitulo|capítulo|ep|episode|part|oneshot|one[\s_-]*shot)(?:\.?[\s_-]*[0-9]|$END)|#\s*[0-9]+|第\s*[0-9]+\s*[話話]?|^[0-9]+$""",
    )

    /**
     * Returns the volume of [chapterName], e.g. "28" or "3.5", or `null` when it has none or several.
     */
    fun parseVolume(mangaTitle: String, chapterName: String): String? {
        val trimmedTitle = mangaTitle.trim().lowercase()
        val lower = chapterName.lowercase()
        val name = if (trimmedTitle.length >= 3) {
            val titlePattern = Regex("""$START${Regex.escape(trimmedTitle)}$END""")
            lower.replace(titlePattern, " ")
        } else {
            lower
        }
        val shortVolumes = shortVolume.findAll(name).filterNot { match ->
            chapterIndicator.containsMatchIn(name.take(match.range.first).trim())
        }
        val volumes = (volumeWord.findAll(name) + shortVolumes)
            .map { it.groupValues[1].toBigDecimal().stripTrailingZeros().toPlainString() }
            .toSet()
        return volumes.singleOrNull()
    }
}
