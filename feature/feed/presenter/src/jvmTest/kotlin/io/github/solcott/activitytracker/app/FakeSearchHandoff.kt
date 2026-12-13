package io.github.solcott.activitytracker.app

import io.github.solcott.activitytracker.app.search.SearchHandoff

/** A [SearchHandoff] holding the last query handed to Search, as the session's does. */
class FakeSearchHandoff : SearchHandoff {
    override var pending: String? = null
        private set

    override fun handOff(query: String) {
        pending = query
    }

    override fun taken(query: String) {
        if (pending == query) pending = null
    }
}
