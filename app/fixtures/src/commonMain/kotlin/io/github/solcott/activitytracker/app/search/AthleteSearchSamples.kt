package io.github.solcott.activitytracker.app.search

import io.github.solcott.activitytracker.app.fixtures.Fixed
import io.github.solcott.activitytracker.app.fixtures.PagedStates
import io.github.solcott.activitytracker.app.fixtures.People
import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.app.fixtures.pagedSamples
import io.github.solcott.activitytracker.app.people.RowFollows
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import kotlinx.collections.immutable.persistentListOf

object AthleteSearchSamples {
    /** The follow actions of the samples' viewer, Alice. */
    val follows: RowFollows = RowFollows(viewer = Fixed.ALICE)

    /** What a search finds: people Alice follows and people she doesn't, in the search's order. */
    val results = persistentListOf(People.stranger, People.mutual, People.follower, People.followed, People.requested)

    /** Results for a typed query; each state has its own text field. */
    val all: Map<String, AthleteSearchState>
        get() = pagedSamples(results, Unit) { AthleteSearchState(textFieldStateOf("bo"), it, follows = follows, eventSink = {}) }

    /** Nothing typed yet, and no recent searches. */
    val blank: AthleteSearchState
        get() = all.getValue(SampleKind.END).copy(query = textFieldStateOf(), results = PagedStates.end(emptyList(), Unit))

    /** Nothing typed yet, with recent searches, which keep who they are and nothing else (graph/recent-searches). */
    val recent: AthleteSearchState
        get() = blank.copy(recent = persistentListOf(People.asRecent(People.mutual), People.asRecent(People.stranger)))

    /**
     * Beyond ui/content-loading's states: nothing typed with and without recent searches, a query nothing matched, and Segments mode, which
     * the native page draws with the shared browse screen embedded.
     */
    val variants: Map<String, AthleteSearchState>
        get() =
            mapOf(
                "blank" to blank,
                "recent" to recent,
                // People Alice follows on Bluesky after her recent searches (graph/bluesky-suggestions).
                "bluesky" to recent.copy(bluesky = BlueskySuggestionsSamples.glimpse),
                "noMatch" to blank.copy(query = textFieldStateOf("zzz")),
                "segments" to all.getValue(SampleKind.LOADED).copy(mode = SearchMode.Segments),
            )
}
