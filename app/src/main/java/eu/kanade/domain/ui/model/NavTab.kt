package eu.kanade.domain.ui.model

/**
 * Tanukiyomi-specific file
 * A main tab the user can hide from the navigation bar or move. More is left out: it always shows, last.
 */
enum class NavTab {
    TODAY,
    LIBRARY,
    UPDATES,
    BROWSE,
    FILES,
    ;

    companion object {
        fun serializeOrder(order: List<NavTab>): String = order.joinToString(",") { it.name }

        /**
         * Unknown names are dropped and tabs the saved order lacks are added after it, in their default order. Today
         * takes the place History had, as History moved to More.
         */
        fun deserializeOrder(value: String): List<NavTab> {
            val saved = value.split(",")
                .map { name -> if (name == "HISTORY") TODAY.name else name }
                .mapNotNull { name -> entries.find { it.name == name } }
                .distinct()
            return saved + entries.filterNot { it in saved }
        }
    }
}
