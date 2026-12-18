package eu.kanade.presentation.more.guide

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.icerock.moko.resources.StringResource
import kotlinx.coroutines.launch
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.DoneAll
import mihon.icons.materialsymbols.rounded.Folder
import mihon.icons.materialsymbols.rounded.FormatListNumbered
import mihon.icons.materialsymbols.rounded.Public
import mihon.icons.materialsymbols.rounded.QueryStats
import mihon.icons.sy.materialsymbols.SYMaterialSymbols
import mihon.icons.sy.materialsymbols.rounded.LightMode
import tachiyomi.i18n.MR
import tachiyomi.i18n.tnk.TNKMR
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource

private class GuidePage(val icon: ImageVector, val title: StringResource, val text: StringResource)

private val pages = listOf(
    GuidePage(SYMaterialSymbols.Rounded.LightMode, TNKMR.strings.guide_today_title, TNKMR.strings.guide_today_text),
    GuidePage(MaterialSymbols.Rounded.QueryStats, TNKMR.strings.guide_stats_title, TNKMR.strings.guide_stats_text),
    GuidePage(
        MaterialSymbols.Rounded.FormatListNumbered,
        TNKMR.strings.guide_reading_lists_title,
        TNKMR.strings.guide_reading_lists_text,
    ),
    GuidePage(MaterialSymbols.Rounded.Folder, TNKMR.strings.guide_files_title, TNKMR.strings.guide_files_text),
    GuidePage(MaterialSymbols.Rounded.DoneAll, TNKMR.strings.guide_local_tracker_title, TNKMR.strings.guide_local_tracker_text),
    GuidePage(MaterialSymbols.Rounded.Public, TNKMR.strings.guide_browser_title, TNKMR.strings.guide_browser_text),
)

/**
 * Tanukiyomi-specific file
 * Pages showing what Tanukiyomi adds, shown once after onboarding and again from About.
 */
@Composable
fun FeatureGuideDialog(onDismissRequest: () -> Unit) {
    val pagerState = rememberPagerState { pages.size }
    val scope = rememberCoroutineScope()
    val isLastPage = pagerState.currentPage == pages.lastIndex
    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(text = stringResource(TNKMR.strings.guide_title)) },
        text = {
            // Large text or a short landscape screen can make a page taller than the dialog
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.padding.medium),
            ) {
                HorizontalPager(state = pagerState) { index ->
                    val page = pages[index]
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
                    ) {
                        Icon(
                            imageVector = page.icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(48.dp),
                        )
                        Text(
                            text = stringResource(page.title),
                            style = MaterialTheme.typography.titleMedium,
                            textAlign = TextAlign.Center,
                        )
                        Text(text = stringResource(page.text), textAlign = TextAlign.Center)
                    }
                }
                Text(
                    text = "${pagerState.currentPage + 1} / ${pages.size}",
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )
            }
        },
        confirmButton = {
            Row {
                if (!isLastPage) {
                    TextButton(onClick = onDismissRequest) { Text(text = stringResource(TNKMR.strings.guide_skip)) }
                }
                TextButton(
                    onClick = {
                        if (isLastPage) {
                            onDismissRequest()
                        } else {
                            scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                        }
                    },
                ) {
                    Text(text = stringResource(if (isLastPage) MR.strings.action_ok else TNKMR.strings.guide_next))
                }
            }
        },
    )
}
