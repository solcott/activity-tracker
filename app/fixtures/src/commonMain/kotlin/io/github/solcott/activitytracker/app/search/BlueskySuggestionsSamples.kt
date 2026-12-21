package io.github.solcott.activitytracker.app.search

import io.github.solcott.activitytracker.app.fixtures.Fixed
import io.github.solcott.activitytracker.app.fixtures.People
import io.github.solcott.activitytracker.app.fixtures.pagedSamples
import io.github.solcott.activitytracker.app.people.BlueskyGlimpse
import io.github.solcott.activitytracker.app.people.RowFollows
import kotlinx.collections.immutable.persistentListOf

/** See all of the athlete's Bluesky suggestions (graph/bluesky-suggestions), and the few the empty feed and Search show. */
object BlueskySuggestionsSamples {
    private val follows = RowFollows(viewer = Fixed.ALICE)

    /** People Alice follows on Bluesky who use the app, none of whom she follows here yet. */
    val suggestions = persistentListOf(People.stranger, People.follower)

    /** The empty feed's and Search's few. */
    val glimpse: BlueskyGlimpse = BlueskyGlimpse(suggestions, follows)

    val all: Map<String, BlueskySuggestionsState>
        get() = pagedSamples(suggestions, Unit) { BlueskySuggestionsState(it, follows = follows, eventSink = {}) }
}
