package tachiyomi.domain.track.service

private val punctuationOrWhitespace = Regex("""[\p{P}\p{S}\s]+""")

/**
 * Tanukiyomi-specific file
 * Lowercases [title] and collapses every run of punctuation, symbols and whitespace into one space.
 */
fun normalizeTitle(title: String): String {
    return title.lowercase().replace(punctuationOrWhitespace, " ").trim()
}

/**
 * The only item whose title equals [title] once both are normalised, or null when none or several do.
 */
fun <T> List<T>.singleExactTitleMatch(title: String, titleOf: (T) -> String): T? {
    val wanted = normalizeTitle(title)
    if (wanted.isEmpty()) return null
    return singleOrNull { normalizeTitle(titleOf(it)) == wanted }
}
