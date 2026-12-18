package eu.kanade.presentation.today

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.util.toDurationString
import eu.kanade.tachiyomi.ui.today.ReadingStreakViewModel
import tachiyomi.i18n.MR
import tachiyomi.i18n.tnk.TNKMR
import tachiyomi.presentation.core.components.CardShape
import tachiyomi.presentation.core.components.heavy
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes

/**
 * Tanukiyomi-specific file
 * The days read in a row and, when a goal is set, today's progress toward it. Hidden until there is either.
 */
@Composable
fun ReadingStreakSection(modifier: Modifier = Modifier) {
    val viewModel = metroViewModel<ReadingStreakViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    // Back from the reader, or on a new day
    LifecycleResumeEffect(Unit) {
        viewModel.refresh()
        onPauseOrDispose {}
    }

    val current = state ?: return
    val streak = current.streak.current
    if (streak == 0 && current.goalMinutes == 0) return

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(TNKMR.strings.streak_title).uppercase(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = pluralStringResource(TNKMR.plurals.streak_days, streak, streak),
            style = MaterialTheme.typography.displaySmall.heavy(),
            color = MaterialTheme.colorScheme.primary,
        )
        if (!current.readToday) {
            Text(
                text = stringResource(
                    if (streak > 0) TNKMR.strings.streak_keep_hint else TNKMR.strings.streak_start_hint,
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (current.goalMinutes > 0) {
            val context = LocalContext.current
            val none = stringResource(MR.strings.minute_short, 0)
            val goal = current.goalMinutes.minutes
            val read = current.todayDuration.milliseconds.inWholeMinutes.minutes
            LinearProgressIndicator(
                progress = { (read / goal).toFloat().coerceAtMost(1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
            )
            Text(
                text = if (read >= goal) {
                    stringResource(TNKMR.strings.streak_goal_reached)
                } else {
                    stringResource(
                        TNKMR.strings.streak_goal_progress,
                        read.toDurationString(context, fallback = none),
                        goal.toDurationString(context, fallback = none),
                    )
                },
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}
