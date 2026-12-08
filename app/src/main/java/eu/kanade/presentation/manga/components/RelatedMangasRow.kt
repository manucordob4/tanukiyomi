// Adapted from https://github.com/komikku-app/komikku
// Copyright Cuong-Tran, Apache-2.0

package eu.kanade.presentation.manga.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import eu.kanade.presentation.browse.components.GlobalSearchCardRow
import eu.kanade.presentation.browse.components.GlobalSearchLoadingResultItem
import eu.kanade.tachiyomi.ui.manga.RelatedMangas
import tachiyomi.domain.manga.model.Manga
import tachiyomi.i18n.tnk.TNKMR
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Tanukiyomi-specific file
 * Entries the source found by the words of the shown entry's title.
 */
@Composable
fun RelatedMangasRow(
    relatedMangas: RelatedMangas,
    getManga: @Composable (Manga) -> State<Manga>,
    onMangaClick: (Manga) -> Unit,
    onMangaLongClick: (Manga) -> Unit,
    onLoadClick: () -> Unit,
) {
    Column {
        Text(
            text = stringResource(TNKMR.strings.pref_source_related_mangas),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(
                horizontal = MaterialTheme.padding.medium,
                vertical = MaterialTheme.padding.small,
            ),
        )
        if (relatedMangas.mangas.isNotEmpty()) {
            GlobalSearchCardRow(
                titles = relatedMangas.mangas,
                getManga = getManga,
                onClick = onMangaClick,
                onLongClick = onMangaLongClick,
            )
        }
        if (relatedMangas.isLoading) {
            GlobalSearchLoadingResultItem()
        }
        if (!relatedMangas.isRequested) {
            TextButton(
                onClick = onLoadClick,
                modifier = Modifier.padding(horizontal = MaterialTheme.padding.small),
            ) {
                Text(text = stringResource(TNKMR.strings.action_load_related_mangas))
            }
        }
    }
}
