package io.github.solcott.activitytracker.lexicon

import io.github.solcott.activitytracker.lexicon.app.SegmentKind
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import io.github.solcott.activitytracker.lexicon.app.SegmentTracks
import io.github.solcott.activitytracker.lexicon.app.TrackType
import io.github.solcott.activitytracker.lexicon.app.TrackView
import io.github.solcott.activitytracker.lexicon.app.isRanked
import io.github.solcott.activitytracker.lexicon.app.minMeters
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SegmentTracksTest {
    @Test
    fun eachTypeHasOneGroup() {
        assertEquals(SegmentSportGroup.RUN, SegmentTracks.groupOf(TrackType.RUNNING))
        assertEquals(SegmentSportGroup.RIDE, SegmentTracks.groupOf(TrackType.CYCLING))
        assertEquals(SegmentSportGroup.RIDE, SegmentTracks.groupOf(TrackType.PUMP))
        assertEquals(SegmentSportGroup.RIDE, SegmentTracks.groupOf(TrackType.BMX))
        assertEquals(SegmentSportGroup.MOTOR, SegmentTracks.groupOf(TrackType.CIRCUIT))
        assertNull(SegmentTracks.groupOf(null))
        assertNull(SegmentTracks.groupOf("oval"))
        assertFalse(SegmentTracks.isPaired(TrackType.CIRCUIT, SegmentSportGroup.RIDE))
        assertTrue(SegmentTracks.isPaired(TrackType.PUMP, SegmentSportGroup.RIDE))
    }

    @Test
    fun runningAndCyclingTracksRankFromTheirLength() {
        assertFalse(SegmentTracks.isRanked(TrackType.CYCLING, 799, 800))
        assertTrue(SegmentTracks.isRanked(TrackType.CYCLING, 800, 800))
        assertTrue(SegmentTracks.isRanked(TrackType.RUNNING, 800, 800))
        assertFalse(SegmentTracks.isRanked(TrackType.RUNNING, 400, 800))
        assertTrue(SegmentTracks.isRanked(TrackType.CYCLING, 333, 300))
        assertFalse(SegmentTracks.isRanked(TrackType.CIRCUIT, 3600, 800))
        assertFalse(SegmentTracks.isRanked(TrackType.PUMP, 900, 800))
    }

    @Test
    fun aBestLapShowsOnRankedTracksAndCircuits() {
        assertTrue(SegmentTracks.showsBestLap(TrackType.CYCLING, ranked = true))
        assertTrue(SegmentTracks.showsBestLap(TrackType.CIRCUIT, ranked = false))
        assertFalse(SegmentTracks.showsBestLap(TrackType.RUNNING, ranked = false))
        assertFalse(SegmentTracks.countsLaps(TrackType.BMX))
        assertTrue(SegmentTracks.countsLaps(TrackType.CIRCUIT))
    }

    @Test
    fun aServedTrackIsRankedByItsView() {
        val ranked = TrackView(type = TrackType.CYCLING, ranked = true)
        assertTrue(SegmentSportGroup.isRanked(SegmentSportGroup.RIDE, SegmentKind.TRACK, ranked))
        assertFalse(SegmentSportGroup.isRanked(SegmentSportGroup.RIDE, SegmentKind.TRACK, null))
        assertFalse(
            SegmentSportGroup.isRanked(SegmentSportGroup.MOTOR, SegmentKind.TRACK, TrackView(type = TrackType.CIRCUIT, ranked = true)),
        )
        assertFalse(SegmentKind.isRanked(SegmentKind.TRACK))
        assertTrue(SegmentSportGroup.isRanked(SegmentSportGroup.RUN, null, null))
    }

    @Test
    fun tracksHaveTheirOwnMinimum() {
        assertEquals(50, SegmentSportGroup.minMeters(SegmentSportGroup.RIDE, SegmentKind.TRACK))
        assertEquals(500, SegmentSportGroup.minMeters(SegmentSportGroup.RIDE, null))
    }
}
