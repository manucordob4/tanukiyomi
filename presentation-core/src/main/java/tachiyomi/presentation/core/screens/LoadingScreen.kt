package tachiyomi.presentation.core.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import kotlinx.coroutines.delay
import tachiyomi.presentation.core.components.AppLoadingIndicator
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun LoadingScreen(modifier: Modifier = Modifier) {
    // TNK -->
    // Short loads show nothing rather than an indicator that flashes during the screen's own transition
    var showIndicator by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(400.milliseconds)
        showIndicator = true
    }
    // TNK <--
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        // TNK -->
        AnimatedVisibility(visible = showIndicator, enter = fadeIn() + scaleIn(initialScale = 0.6f)) {
            AppLoadingIndicator()
        }
        // TNK <--
    }
}
