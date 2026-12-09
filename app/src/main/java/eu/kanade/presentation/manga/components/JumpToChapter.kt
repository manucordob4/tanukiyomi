package eu.kanade.presentation.manga.components

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import eu.kanade.tachiyomi.ui.manga.ChapterList
import tachiyomi.domain.chapter.service.indexOfChapterNumber
import tachiyomi.i18n.MR
import tachiyomi.i18n.tnk.TNKMR
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Tanukiyomi-specific file
 *
 * Text field for a chapter number. [found] is false when the typed number matches no chapter.
 */
@Composable
fun ChapterNumberField(
    value: String,
    onValueChange: (String) -> Unit,
    found: Boolean,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val notFound = value.isNotBlank() && !found
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        label = { Text(text = stringResource(TNKMR.strings.chapter_number_hint)) },
        supportingText = if (notFound) {
            { Text(text = stringResource(TNKMR.strings.no_chapter_with_number, value.trim())) }
        } else {
            null
        },
        isError = notFound,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Go),
        keyboardActions = KeyboardActions(onGo = { if (found) onSubmit() }),
    )
}

/**
 * Asks for a chapter number. [indexOf] gives the matching chapter's index or -1, and [onJump] gets it.
 */
@Composable
fun JumpToChapterDialog(
    onDismissRequest: () -> Unit,
    indexOf: (String) -> Int,
    onJump: (Int) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val index = remember(query, indexOf) { indexOf(query) }
    val jump = {
        onJump(index)
        onDismissRequest()
    }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(text = stringResource(TNKMR.strings.action_jump_to_chapter)) },
        text = {
            ChapterNumberField(
                value = query,
                onValueChange = { query = it },
                found = index != -1,
                onSubmit = jump,
                modifier = Modifier.focusRequester(focusRequester),
            )
        },
        dismissButton = {
            TextButton(onClick = onDismissRequest) {
                Text(text = stringResource(MR.strings.action_cancel))
            }
        },
        confirmButton = {
            TextButton(onClick = jump, enabled = index != -1) {
                Text(text = stringResource(MR.strings.action_ok))
            }
        },
    )
}

fun List<ChapterList>.indexOfChapterNumber(query: String): Int =
    indexOfChapterNumber(query) { (it as? ChapterList.Item)?.chapter?.chapterNumber ?: -1.0 }

/**
 * Scrolls the manga screen's list to the chapter at [index] of [chapters], which fill the end of the list.
 */
suspend fun LazyListState.scrollToChapter(chapters: List<ChapterList>, index: Int, scrollOffset: Int = 0) {
    scrollToItem(layoutInfo.totalItemsCount - chapters.size + index, scrollOffset)
}
