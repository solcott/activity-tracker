package io.github.solcott.activitytracker.app.profile

import androidx.compose.runtime.Composable
import androidx.compose.runtime.NonRestartableComposable
import androidx.compose.ui.Modifier
import com.slack.circuit.codegen.annotations.CircuitInject
import dev.zacsweers.metro.AppScope

/** A profile opened from its link by someone who isn't signed in (profile/signed-out-profile): the page itself, with its sign-in card. */
@CircuitInject(SharedProfileScreen::class, AppScope::class)
@Composable
@NonRestartableComposable
fun SharedProfileUi(state: ProfileState, modifier: Modifier = Modifier) {
    ProfileUi(state, modifier)
}
