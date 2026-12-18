package tachiyomi.presentation.widget

import android.content.Context
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.state.PreferencesGlanceStateDefinition

/**
 * Tanukiyomi-specific file
 * What a home screen grid widget shows, chosen for each widget.
 */
enum class WidgetContent {
    Updates,
    History,
    ReadingList,
    ;

    companion object {
        internal val key = stringPreferencesKey("tnk_widget_content")

        internal fun fromStored(value: String?): WidgetContent = entries.find { it.name == value } ?: Updates

        suspend fun get(context: Context, appWidgetId: Int): WidgetContent {
            val glanceId = GlanceAppWidgetManager(context).getGlanceIdBy(appWidgetId)
            return fromStored(getAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId)[key])
        }

        suspend fun set(context: Context, appWidgetId: Int, content: WidgetContent) {
            val glanceId = GlanceAppWidgetManager(context).getGlanceIdBy(appWidgetId)
            updateAppWidgetState(context, glanceId) { it[key] = content.name }
            UpdatesGridGlanceWidget().update(context, glanceId)
            WidgetManager.refreshShownContents(context)
        }
    }
}
