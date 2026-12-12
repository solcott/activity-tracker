package io.github.solcott.activitytracker.app.search

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.data.di.SessionScope

/** The session's [SearchHandoff]: the waiting query as snapshot state. */
@SingleIn(SessionScope::class)
@ContributesBinding(SessionScope::class)
@Inject
class SessionSearchHandoff : SearchHandoff {
    override var pending: String? by mutableStateOf(null)
        private set

    override fun handOff(query: String) {
        pending = query
    }

    override fun taken(query: String) {
        if (pending == query) pending = null
    }
}
