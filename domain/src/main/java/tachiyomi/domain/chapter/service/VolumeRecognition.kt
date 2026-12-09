package tachiyomi.domain.chapter.service

/**
 * Tanukiyomi-specific file
 * Recognizes the volume of a chapter from its name, e.g. "Vol.28 Ch.281", "Volume 3", "v02 c10" or "Tomo 3".
 * Conservative: a name that is unclear about its volume has none.
 */
object VolumeRecognition {

    private const val NUMBER = """([0-9]+(?:\.[0-9]+)?)"""

    /**
     * A volume word right before its number, e.g. Vol.28, Volume 3, Volumen 2, Tomo 3, Tome 1
     */
    private val volumeWord = Regex("""\b(?:vol|volume|volumen|tomo|tome)\.?[\s_-]*$NUMBER\b""")

    /**
     * A bare v right before its number, e.g. v02
     */
    private val shortVolume = Regex("""\bv\.?$NUMBER\b""")

    /**
     * A chapter number. A bare v after one is a version, e.g. Ch.5 v2.
     */
    private val chapterNumber = Regex("""\b(?:c|ch|chap|chapter|cap|capitulo|capítulo|ep|episode)\.?[\s_-]*[0-9]""")

    /**
     * Returns the volume of [chapterName], e.g. "28" or "3.5", or `null` when it has none or several.
     */
    fun parseVolume(mangaTitle: String, chapterName: String): String? {
        val name = chapterName.lowercase().replace(mangaTitle.lowercase(), "")
        val shortVolumes = shortVolume.findAll(name).filterNot { chapterNumber.containsMatchIn(name.take(it.range.first)) }
        val volumes = (volumeWord.findAll(name) + shortVolumes)
            .map { it.groupValues[1].toBigDecimal().stripTrailingZeros().toPlainString() }
            .toSet()
        return volumes.singleOrNull()
    }
}
