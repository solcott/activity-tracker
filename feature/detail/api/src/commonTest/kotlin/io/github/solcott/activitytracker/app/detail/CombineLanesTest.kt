package io.github.solcott.activitytracker.app.detail

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.DurationText
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.Sport
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

class CombineLanesTest {
    private val did = Did("did:plc:alice")

    /** [start] and [end] are times of day on 2026-10-03, in UTC. */
    private fun activity(rkey: String, start: String, end: String): ActivityView {
        val from = Instant.parse("2026-10-03T${start}:00Z")
        val to = Instant.parse("2026-10-03T${end}:00Z")
        return ActivityView(
            uri = AtUri.of(did, Nsid.FEED_ACTIVITY, rkey),
            cid = Cid("bafy$rkey"),
            author = ProfileViewBasic(did = did, handle = Handle("alice.test")),
            record = ActivityRecord(Sport.RIDE, startedAt = from, elapsedTime = (to - from).inWholeSeconds, createdAt = to, utcOffset = 0),
            likeCount = 0,
            commentCount = 0,
            indexedAt = to,
        )
    }

    private val ride = ActivitySpan.of(activity("ride", "07:12", "08:31").record)
    private val watch = activity("watch", "07:10", "08:15")
    private val walk = activity("walk", "09:02", "09:40")

    private fun at(time: String) = Instant.parse("2026-10-03T${time}:00Z").epochSeconds

    @Test
    fun aWatchRecordingOfTheSameRideOverlaps() {
        assertEquals(
            AppText.named("combine_overlaps", AppText.Time(at("07:12"), 0), AppText.Time(at("08:15"), 0)),
            CombinePickerTexts.overlap(ride, watch),
        )
        assertTrue(CombineLanes.of(ride, listOf(watch, walk), watch).overlaps)
    }

    @Test
    fun aWalkAfterTheRideStarts31MinAfter() {
        assertEquals(AppText.named("combine_starts_after", DurationText.approximate(31.minutes)), CombinePickerTexts.overlap(ride, walk))
        assertFalse(CombineLanes.of(ride, listOf(watch, walk), walk).overlaps)
    }

    @Test
    fun aRecordingBeforeEndsBeforeThisOneStarts() {
        val early = activity("early", "06:00", "06:50")
        assertEquals(AppText.named("combine_ends_before", DurationText.approximate(22.minutes)), CombinePickerTexts.overlap(ride, early))
    }

    @Test
    fun theAxisSpansEveryCandidate() {
        val lane = CombineLanes.of(ride, listOf(watch, walk), walk)
        // 7:10 to 9:40 is 150 minutes: the ride from 2 to 81, the walk from 112 to the end.
        assertEquals(2.0 / 150, lane.ownStart, 1e-9)
        assertEquals(81.0 / 150, lane.ownEnd, 1e-9)
        assertEquals(112.0 / 150, lane.otherStart, 1e-9)
        assertEquals(1.0, lane.otherEnd, 1e-9)
    }
}
