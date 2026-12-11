package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.index.IndexingLag
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/** How far behind Jetstream indexing is, as the log tells it ([IndexingLag]). */
class IndexingLagTest {
    private val start = Instant.parse("2026-12-10T22:00:00Z")
    private var now = start
    private val clock =
        object : Clock {
            override fun now() = now
        }
    private val lines = mutableListOf<String>()

    /** [count] events at [at] after the start, each [behind] the clock; the first one past an interval closes it. */
    private fun IndexingLag.events(at: Duration, behind: Duration, count: Int, collection: String = "app.activitytracker.feed.path") {
        now = start + at
        repeat(count) { indexed((now - behind).toEpochMilliseconds() * 1000, collection) }
    }

    @Test
    fun aBacklogLogsItsLagRateAndTimeToCatchUpThenCatchingUp() {
        val lag = IndexingLag(clock, debug = false, info = lines::add, debugLine = { lines += "debug: $it" })
        lag.events(at = 30.seconds, behind = 10.minutes, count = 60)
        lag.events(at = 60.seconds, behind = 10.minutes, count = 60)
        lag.events(at = 120.seconds, behind = 8.minutes, count = 120)
        lag.events(at = 180.seconds, behind = 9.minutes, count = 30)
        lag.events(at = 240.seconds, behind = 10.seconds, count = 60)
        lag.events(at = 300.seconds, behind = 10.seconds, count = 60)

        assertEquals(
            listOf(
                "Jetstream: 10m behind, 61 events in the last 1m (1/s)",
                "Jetstream: 8m behind, 60 events in the last 1m (1/s), about 4m to catch up",
                "Jetstream: 9m behind, 120 events in the last 1m (2/s), not catching up",
                "Jetstream: caught up, 30 events in the last 1m",
            ),
            lines,
        )
    }

    @Test
    fun debugLogsEveryTenSecondsWithTheBusiestCollections() {
        val lag = IndexingLag(clock, debug = true, info = lines::add, debugLine = { lines += "debug: $it" })
        lag.events(at = 5.seconds, behind = 1.seconds, count = 3, collection = "app.activitytracker.feed.like")
        lag.events(at = 10.seconds, behind = 1.seconds, count = 5)
        lag.events(at = 15.seconds, behind = 1.seconds, count = 1)

        assertEquals(listOf("debug: Jetstream: keeping up, 1s behind, 4 events; busiest: like 3, path 1"), lines)
    }
}
