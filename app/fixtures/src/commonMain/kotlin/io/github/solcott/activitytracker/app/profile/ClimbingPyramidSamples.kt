package io.github.solcott.activitytracker.app.profile

import io.github.solcott.activitytracker.app.fixtures.ContentStates
import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.app.fixtures.fakeBoulderPyramid
import io.github.solcott.activitytracker.app.fixtures.fakeFontPyramid
import io.github.solcott.activitytracker.app.fixtures.fakePyramids
import io.github.solcott.activitytracker.app.fixtures.fakeRoutePyramid
import io.github.solcott.activitytracker.lexicon.app.Pyramid
import io.github.solcott.activitytracker.lexicon.app.PyramidKind
import io.github.solcott.activitytracker.lexicon.app.PyramidPeriod
import io.github.solcott.uistate.ContentState
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/** Alice's pyramid page (climbing/route-ticks) in each state it shows. */
object ClimbingPyramidSamples {
    private val pyramids: ImmutableList<Pyramid>
        get() = fakePyramids().toImmutableList()

    private fun state(content: ContentState<ImmutableList<Pyramid>>) = ClimbingPyramidState(content, name = "Alice")

    val loading: ClimbingPyramidState
        get() = state(ContentStates.loading(persistentListOf()))

    val failed: ClimbingPyramidState
        get() = state(ContentStates.failed(persistentListOf()))

    /** Her routes over the last 12 months: 5.12a (1) down to 5.10c (11). */
    val loaded: ClimbingPyramidState
        get() = state(ContentStates.loaded(pyramids))

    /** No sends she may see. */
    val empty: ClimbingPyramidState
        get() = state(ContentStates.loaded(persistentListOf()))

    val refreshing: ClimbingPyramidState
        get() = state(ContentStates.refreshing(pyramids))

    val refreshFailed: ClimbingPyramidState
        get() = state(ContentStates.refreshFailed(pyramids))

    /** 5.11c tapped: its five routes listed under the chart. */
    val grade: ClimbingPyramidState
        get() = loaded.copy(grade = "5.11c")

    /** Boulders chosen, all time, with a Font trip beside the V-scale: the V-scale shown and Font offered by name. */
    val systems: ClimbingPyramidState
        get() =
            state(ContentStates.loaded(persistentListOf(fakeRoutePyramid(), fakeBoulderPyramid(), fakeFontPyramid())))
                .copy(kind = PyramidKind.BOULDERS, period = PyramidPeriod.ALL)

    val all: Map<String, ClimbingPyramidState>
        get() =
            mapOf(
                SampleKind.LOADING to loading,
                SampleKind.FAILED to failed,
                SampleKind.EMPTY to empty,
                SampleKind.LOADED to loaded,
                SampleKind.REFRESHING to refreshing,
                SampleKind.REFRESH_FAILED to refreshFailed,
                "grade" to grade,
                "systems" to systems,
            )
}
