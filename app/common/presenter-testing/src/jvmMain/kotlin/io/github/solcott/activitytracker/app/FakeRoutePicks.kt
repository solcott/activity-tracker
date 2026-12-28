package io.github.solcott.activitytracker.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.solcott.activitytracker.app.site.PickedRoute
import io.github.solcott.activitytracker.app.site.RoutePicks

/** The hand-back from Add a missing route, as the session binds it: the waiting route as snapshot state. */
class FakeRoutePicks : RoutePicks {
    override var pending: PickedRoute? by mutableStateOf(null)
        private set

    override fun pick(route: PickedRoute) {
        pending = route
    }

    override fun taken(route: PickedRoute) {
        if (pending == route) pending = null
    }
}
