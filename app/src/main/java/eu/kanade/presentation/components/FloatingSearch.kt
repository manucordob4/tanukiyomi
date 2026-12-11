package eu.kanade.presentation.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Close
import mihon.icons.materialsymbols.rounded.Search
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.secondaryItemAlpha

/**
 * Tanukiyomi-specific file
 *
 * A search field at the bottom of the screen, in reach of the thumb. It rests as a round button and opens into a
 * bar while a search is active. A long press on the button runs [onLongClick], and the keyboard's search key
 * [onSearch].
 */
@Composable
fun FloatingSearch(
    searchQuery: String?,
    onSearchQueryChange: (String?) -> Unit,
    onLongClick: (() -> Unit)?,
    onLongClickLabel: String?,
    modifier: Modifier = Modifier,
    onSearch: () -> Unit = {},
) {
    val isOpen = searchQuery != null
    BackHandler(enabled = isOpen) { onSearchQueryChange(null) }

    Surface(
        modifier = modifier
            // Rides above the keyboard instead of the whole window panning up under the status bar
            .imePadding()
            .animateContentSize()
            .then(if (isOpen) Modifier.fillMaxWidth() else Modifier),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        shadowElevation = 6.dp,
    ) {
        if (!isOpen) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .combinedClickable(
                        role = Role.Button,
                        onClick = { onSearchQueryChange("") },
                        onLongClickLabel = onLongClickLabel,
                        onLongClick = onLongClick,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = MaterialSymbols.Rounded.Search,
                    contentDescription = stringResource(MR.strings.action_search),
                )
            }
            return@Surface
        }

        val searchLabel = stringResource(MR.strings.action_search)
        val focusRequester = remember { FocusRequester() }
        val focusManager = LocalFocusManager.current
        // Only an empty field takes focus, so coming back to a search doesn't pop the keyboard up again
        LaunchedEffect(Unit) { if (searchQuery.isNullOrEmpty()) focusRequester.requestFocus() }

        Row(
            modifier = Modifier.padding(start = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(imageVector = MaterialSymbols.Rounded.Search, contentDescription = null)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp),
            ) {
                if (searchQuery.isNullOrEmpty()) {
                    Text(
                        text = stringResource(MR.strings.action_search_hint),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.secondaryItemAlpha(),
                        maxLines = 1,
                    )
                }
                BasicTextField(
                    value = searchQuery.orEmpty(),
                    onValueChange = onSearchQueryChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        // The hint is hidden once there's text, so the field keeps its own label
                        .semantics { contentDescription = searchLabel },
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            focusManager.clearFocus()
                            onSearch()
                        },
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.onPrimaryContainer),
                )
            }
            IconButton(
                onClick = {
                    focusManager.clearFocus()
                    onSearchQueryChange(null)
                },
                modifier = Modifier.size(56.dp),
            ) {
                Icon(
                    imageVector = MaterialSymbols.Rounded.Close,
                    contentDescription = stringResource(MR.strings.action_close),
                )
            }
        }
    }
}
