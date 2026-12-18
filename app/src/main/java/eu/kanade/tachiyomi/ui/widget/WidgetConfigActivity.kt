package eu.kanade.tachiyomi.ui.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.lifecycle.lifecycleScope
import eu.kanade.presentation.components.AppBar
import eu.kanade.tachiyomi.ui.base.activity.BaseActivity
import eu.kanade.tachiyomi.util.view.setComposeContent
import kotlinx.coroutines.launch
import tachiyomi.i18n.tnk.TNKMR
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.widget.WidgetContent

/**
 * Tanukiyomi-specific file
 * Chooses what a home screen widget shows, when it's added and again later from the launcher.
 */
class WidgetConfigActivity : BaseActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val appWidgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        // Backing out leaves the widget as it was, or not added
        setResult(RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        lifecycleScope.launch {
            // getGlanceIdBy throws for an id that isn't one of our Glance widgets
            val current = runCatching { WidgetContent.get(this@WidgetConfigActivity, appWidgetId) }
                .getOrElse {
                    finish()
                    return@launch
                }

            setComposeContent {
                Scaffold(
                    topBar = { AppBar(title = stringResource(TNKMR.strings.widget_config_title)) },
                ) { contentPadding ->
                    Column(modifier = Modifier.padding(contentPadding)) {
                        WidgetContent.entries.forEach { content ->
                            ListItem(
                                headlineContent = { Text(text = stringResource(content.label())) },
                                leadingContent = { RadioButton(selected = content == current, onClick = null) },
                                modifier = Modifier.selectable(
                                    selected = content == current,
                                    role = Role.RadioButton,
                                    onClick = { save(appWidgetId, content) },
                                ),
                            )
                        }
                        Text(
                            text = stringResource(TNKMR.strings.widget_config_summary),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(MaterialTheme.padding.medium),
                        )
                    }
                }
            }
        }
    }

    private fun save(appWidgetId: Int, content: WidgetContent) {
        lifecycleScope.launch {
            WidgetContent.set(this@WidgetConfigActivity, appWidgetId, content)
            setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))
            finish()
        }
    }

    private fun WidgetContent.label() = when (this) {
        WidgetContent.Updates -> TNKMR.strings.widget_content_updates
        WidgetContent.History -> TNKMR.strings.widget_content_history
        WidgetContent.ReadingList -> TNKMR.strings.active_list_widget_content
    }
}
