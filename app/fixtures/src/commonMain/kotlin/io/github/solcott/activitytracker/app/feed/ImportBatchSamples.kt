package io.github.solcott.activitytracker.app.feed

import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.calendar.DateRange
import io.github.solcott.activitytracker.app.calendar.RangePick
import io.github.solcott.activitytracker.app.fixtures.Fixed
import io.github.solcott.activitytracker.app.fixtures.PagedStates
import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.app.fixtures.fakeActivity
import io.github.solcott.activitytracker.app.fixtures.fakeActivityRecord
import io.github.solcott.activitytracker.app.fixtures.fakeProfileBasic
import io.github.solcott.activitytracker.app.fixtures.pagedSamples
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.Sport
import kotlin.time.Duration.Companion.days
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/** [ImportBatchScreen]'s states: Bob's imported rides and runs over two months. */
object ImportBatchSamples {
    // Without maps the cards are short, so a page's footer shows under them.
    private val activities: ImmutableList<ActivityView> = batch(listOf(10, 40), "3kimport", polyline = null) { 0 }

    val all: Map<String, ImportBatchState>
        get() = pagedSamples(activities, Unit) { ImportBatchState("Bob", it, viewerDid = Fixed.ALICE.value, eventSink = {}) }

    val loaded: ImportBatchState
        get() = all.getValue(SampleKind.LOADED)

    /** Three activities over three months, with routes. */
    private val withRoutes: ImmutableList<ActivityView> = batch(listOf(10, 40, 75), "3kimportroute") { it.toLong() }

    /**
     * States beyond the shared samples, which the native page's previews and snapshots draw too: three months of activities with routes,
     * and a like the session must sign in again to send.
     */
    val variants: Map<String, ImportBatchState>
        get() =
            mapOf(
                "threeMonths" to loaded.copy(activities = PagedStates.loaded(withRoutes)),
                "likeFailed" to loaded.copy(error = UiError(UiError.Kind.SignInAgain, null)),
                // A range tapped on the grid around the newest activity's day.
                "range" to
                    loaded.copy(activities = PagedStates.loaded(withRoutes)).let { state ->
                        val day = ImportBatchTexts.day(withRoutes.first())
                        state.copy(pick = RangePick(range = DateRange(day, day)))
                    },
            )

    /**
     * Bob's rides and runs in turn (a ride first), [daysAgo] a year back each, keyed [rkeyPrefix] and their index, with [polyline] and
     * [likeCount] of their index.
     */
    private fun batch(
        daysAgo: List<Int>,
        rkeyPrefix: String,
        polyline: String? = Fixed.POLYLINE,
        likeCount: (Int) -> Long,
    ): ImmutableList<ActivityView> =
        daysAgo
            .mapIndexed { i, days ->
                fakeActivity(
                    rkey = "$rkeyPrefix$i",
                    author = fakeProfileBasic(Fixed.BOB),
                    record =
                        fakeActivityRecord(
                            sport = if (i % 2 == 0) Sport.RIDE else Sport.RUN,
                            title = if (i % 2 == 0) "Evening Ride" else "Morning Run",
                            startedAt = Fixed.NOW - (365 + days).days,
                            polyline = polyline,
                        ),
                    likeCount = likeCount(i),
                    commentCount = 0,
                )
            }
            .toImmutableList()
}
