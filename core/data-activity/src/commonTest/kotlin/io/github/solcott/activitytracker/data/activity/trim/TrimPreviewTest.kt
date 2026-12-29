package io.github.solcott.activitytracker.data.activity.trim

import io.github.solcott.activitytracker.lexicon.app.ActivityStreamData
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Instant

/** The totals the trim screen shows for a kept span (feed/activity-trim). */
class TrimPreviewTest {
    /** An hour climbing 1 m every 10 s. */
    private val times = (0..3_600 step 10).toList()
    private val climb =
        TrimInput(
            Instant.parse("2026-12-26T00:41:23Z"),
            3_600,
            ActivityStreamData(time = times, altitude = times.map { it * 10 }),
            emptyList(),
        )
    private val firstHalf = KeptSpan(0, 1_800)

    private fun gain(typed: Boolean) =
        TrimPreview.of(climb).totals(TrimTotals(null, 3_600, 3_600, 360.0, gainTyped = typed), firstHalf).gainMeters!!

    @Test fun aRecordedGainLosesWhatWasClimbedInThePartCut() = assertTrue(gain(typed = false) < 250.0)

    /** It says nothing about where it was climbed (feed/figure-corrections), and saving the trim leaves it too. */
    @Test fun aTypedGainStays() = assertEquals(360.0, gain(typed = true))
}
