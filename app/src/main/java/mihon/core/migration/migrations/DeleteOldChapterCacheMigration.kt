package mihon.core.migration.migrations

import android.content.Context
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import mihon.core.migration.Migration
import mihon.core.migration.MigrationContext
import java.io.File

/**
 * Tanukiyomi-specific file
 * Deletes the chapter cache folder used before the cache moved to `chapter_cache`, which "Clear chapter cache"
 * doesn't reach.
 */
@Inject
@ContributesIntoSet(AppScope::class)
class DeleteOldChapterCacheMigration(
    private val context: Context,
) : Migration {
    override val version: Float = 87f

    override suspend fun invoke(migrationContext: MigrationContext): Boolean = withContext(Dispatchers.IO) {
        File(context.cacheDir, "chapter_disk_cache").deleteRecursively()
        return@withContext true
    }
}
