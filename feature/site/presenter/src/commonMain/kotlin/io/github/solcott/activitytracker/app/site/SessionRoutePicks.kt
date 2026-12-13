package io.github.solcott.activitytracker.app.site

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.data.di.SessionScope

/** The session's [RoutePicks]: the waiting route as snapshot state. */
@SingleIn(SessionScope::class)
@ContributesBinding(SessionScope::class)
@Inject
class SessionRoutePicks : RoutePicks {
    override var pending: PickedRoute? by mutableStateOf(null)
        private set

    override fun pick(route: PickedRoute) {
        pending = route
    }

    override fun taken(route: PickedRoute) {
        if (pending == route) pending = null
    }
}
