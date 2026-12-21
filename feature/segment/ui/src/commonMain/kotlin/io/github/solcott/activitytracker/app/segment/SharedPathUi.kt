package io.github.solcott.activitytracker.app.segment

import androidx.compose.runtime.Composable
import androidx.compose.runtime.NonRestartableComposable
import androidx.compose.ui.Modifier
import com.slack.circuit.codegen.annotations.CircuitInject
import dev.zacsweers.metro.AppScope

/**
 * A trail opened from its link by someone who isn't signed in (segments/signed-out-segment-pages): the page itself, with its sign-in card.
 */
@CircuitInject(SharedPathScreen::class, AppScope::class)
@Composable
@NonRestartableComposable
fun SharedPathUi(state: PathState, modifier: Modifier = Modifier) {
    PathUi(state, modifier)
}
