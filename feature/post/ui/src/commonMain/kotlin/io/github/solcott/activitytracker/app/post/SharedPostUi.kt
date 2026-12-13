package io.github.solcott.activitytracker.app.post

import androidx.compose.runtime.Composable
import androidx.compose.runtime.NonRestartableComposable
import androidx.compose.ui.Modifier
import com.slack.circuit.codegen.annotations.CircuitInject
import dev.zacsweers.metro.AppScope

/** A post's page opened from its link by someone who isn't signed in (feed/signed-out-pages): the page itself, with its sign-in card. */
@CircuitInject(SharedPostScreen::class, AppScope::class)
@Composable
@NonRestartableComposable
fun SharedPostUi(state: PostPageState, modifier: Modifier = Modifier) {
    PostPageUi(state, modifier)
}
