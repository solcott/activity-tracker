package io.github.solcott.activitytracker.app.detail

import androidx.compose.runtime.Composable
import androidx.compose.runtime.NonRestartableComposable
import androidx.compose.ui.Modifier
import com.slack.circuit.codegen.annotations.CircuitInject
import dev.zacsweers.metro.AppScope

/**
 * An activity's page opened from its link by someone who isn't signed in (feed/signed-out-pages): the page itself, with its sign-in card.
 */
@CircuitInject(SharedActivityScreen::class, AppScope::class)
@Composable
@NonRestartableComposable
fun SharedActivityUi(state: ActivityDetailState, modifier: Modifier = Modifier) {
    ActivityDetailUi(state, modifier)
}
