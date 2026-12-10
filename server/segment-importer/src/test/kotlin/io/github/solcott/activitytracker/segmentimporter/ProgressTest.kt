package io.github.solcott.activitytracker.segmentimporter

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.seconds

/** How a long step's progress lines read, and how often they come ([Progress]). */
class ProgressTest {
    private var nanos = 0L
    private val lines = mutableListOf<String>()

    private fun progress(total: Int) = Progress("Deduplicating candidates", total, every = 30.seconds, log = lines::add, now = { nanos })

    @Test
    fun logsTheCountRateAndTimeLeftOncePerInterval() {
        val progress = progress(total = 1_000)
        nanos = 10.seconds.inWholeNanoseconds
        progress.advance(100)
        nanos = 30.seconds.inWholeNanoseconds
        progress.advance(150)
        nanos = 45.seconds.inWholeNanoseconds
        progress.advance(50)
        nanos = 60.seconds.inWholeNanoseconds
        progress.advance(100)
        nanos = 65.seconds.inWholeNanoseconds
        progress.finish()

        assertEquals(
            listOf(
                "Deduplicating candidates: 1000 to do",
                "Deduplicating candidates: 250 of 1000 (25%), 8/s, 30s so far, about 1m 30s left",
                "Deduplicating candidates: 400 of 1000 (40%), 6/s, 1m so far, about 1m 30s left",
                "Deduplicating candidates: 400 of 1000 done in 1m 5s",
            ),
            lines,
        )
    }

    @Test
    fun anEmptyStepFinishesAtOnce() {
        val progress = progress(total = 0)
        progress.finish()

        assertEquals(listOf("Deduplicating candidates: 0 to do", "Deduplicating candidates: 0 of 0 done in 0s"), lines)
    }
}
