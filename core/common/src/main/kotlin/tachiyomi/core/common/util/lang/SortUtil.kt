package tachiyomi.core.common.util.lang

import java.text.Collator
import java.util.Locale

private val collator by lazy {
    val locale = Locale.getDefault()
    Collator.getInstance(locale).apply {
        strength = Collator.PRIMARY
    }
}

fun String.compareToWithCollator(other: String): Int {
    return collator.compare(this, other)
}

// TNK -->
private val leadingArticle = Regex("^(the|an|a)\\s+", RegexOption.IGNORE_CASE)

/** From J2K: the title without a leading English "A", "An" or "The", for sorting. */
fun String.removeArticles(): String = replaceFirst(leadingArticle, "")
// TNK <--
