package io.github.solcott.activitytracker.app.login

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn

/** The app's one [SignInAsks], in snapshot state so the front page hears a shared page's ask (feed/signed-out-pages). */
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
@Inject
class SnapshotSignInAsks : SignInAsks {
    override var ask: SignInAsk? by mutableStateOf(null)
}
