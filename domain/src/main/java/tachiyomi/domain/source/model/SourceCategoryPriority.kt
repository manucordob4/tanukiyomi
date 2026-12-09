package tachiyomi.domain.source.model

import kotlinx.coroutines.flow.first
import tachiyomi.domain.source.repository.SourceCategoryRepository

/**
 * Tanukiyomi-specific file
 * The order of the first source category each source is in, by source ID. Sources in no category are left out.
 */
fun sourceCategoryPriority(categories: List<SourceCategory>, assignments: Map<Long, Set<Long>>): Map<Long, Long> {
    val orderById = categories.associate { it.id to it.order }
    return assignments
        .mapNotNull { (sourceId, categoryIds) ->
            categoryIds.mapNotNull { orderById[it] }.minOrNull()?.let { sourceId to it }
        }
        .toMap()
}

suspend fun SourceCategoryRepository.getSourceCategoryPriority(): Map<Long, Long> {
    return sourceCategoryPriority(getCategoriesAsFlow().first(), getAssignments())
}
