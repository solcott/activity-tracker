package io.github.solcott.activitytracker.app.segment

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.allPluralStringResources
import io.github.solcott.activitytracker.composeApp.resources.allStringResources
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What a lap track's page, board and browse chip say (segments/lap-tracks, segments/segment-page, segments/segment-leaderboards). */
class LapTrackTextsTest {
    private val tracks =
        listOf(
            LapTrackSamples.runningTrack,
            LapTrackSamples.runningTrackNoSessions,
            LapTrackSamples.velodrome,
            LapTrackSamples.cycleCircuit,
            LapTrackSamples.kartCircuit,
            LapTrackSamples.pumpTrack,
        )

    @Test
    fun aRankedTrackShowsBestLapsAndNoTimeGoal() {
        val track = LapTrackSamples.cycleCircuit
        assertTrue(track.segment!!.ranksEfforts)
        assertTrue(track.showsBoards)
        assertEquals(TrackTexts.bestLaps, track.leaderboardTitle)
        assertEquals(SegmentPageTexts.efforts(lift = false), track.effortsHeading)
        assertNull(track.unrankedNote(UnitSystem.Metric))
        assertNull(track.timeGoal)
        assertFalse(track.isLift)
    }

    @Test
    fun anUnrankedTrackListsYourSessionsWithItsLine() {
        listOf(LapTrackSamples.runningTrack, LapTrackSamples.velodrome, LapTrackSamples.kartCircuit, LapTrackSamples.pumpTrack).forEach {
            track ->
            val segment = track.segment!!
            assertFalse(segment.ranksEfforts, segment.record.name)
            assertFalse(track.showsBoards, segment.record.name)
            assertEquals(TrackTexts.yourSessions, track.effortsHeading, segment.record.name)
            assertEquals(TrackTexts.unranked(segment.track!!, UnitSystem.Metric), track.unrankedNote(UnitSystem.Metric))
        }
    }

    @Test
    fun theSignTakesTheTrackLookAndLapTile() {
        val sign = LapTrackSamples.runningTrack.sign(UnitSystem.Metric)!!
        assertEquals(PlaceSignLook.Tartan, sign.look)
        assertTrue(sign.showsLap)
        assertTrue(sign.showsLaneLines)
        assertEquals(AppText.whole(400), sign.lap!!.value)
        val kart = LapTrackSamples.kartCircuit.sign(UnitSystem.Metric)!!
        assertEquals(PlaceSignLook.Kerb, kart.look)
        assertTrue(kart.showsKerb)
        assertFalse(sign.figures.any { it.label == TrackTexts.lapFigure }, "the tile says the lap once")
        assertEquals(PlaceSignLook.Trail, LapTrackSamples.pumpTrack.sign(UnitSystem.Metric)!!.look)
        assertEquals(
            listOf(TrackTexts.lapFigure),
            SegmentPageTexts.figures(LapTrackSamples.runningTrack.segment!!, null, UnitSystem.Metric).map { it.label },
        )
    }

    @Test
    fun theBoardRanksBestLapsToTheTenth() {
        val board = LapTrackSamples.bestLaps
        assertTrue(board.bestLaps)
        assertEquals(TrackTexts.bestLaps, board.title)
        val first = board.entries.items.first()
        assertEquals(AppText.written("5:01.8"), SegmentBoardTexts.time(first))
        assertEquals(AppText.dotted(SegmentBoardTexts.effortDay(first), TrackTexts.laps(12)), board.day(first))
        assertEquals(LapTimeFormat.behindFirst(8_100), board.gap)
        assertFalse(SegmentLeaderboardState("Ridge").bestLaps)
    }

    @Test
    fun browseOffersMotor() {
        assertEquals(listOf(SegmentSportGroup.MOTOR), BrowseSport.MOTOR.groups)
        assertEquals(BrowseSecondRow.NONE, BrowseSport.MOTOR.secondRow)
        // Named for the Motor string, with the group's token as its fallback, as every sport group's chip is.
        assertEquals("segment_sport_motor", assertIs<AppText.Named>(SegmentBrowseTexts.sportChip(BrowseSport.MOTOR)).name)
    }

    @Test
    fun everyTrackNameHasItsString() {
        val texts =
            tracks.flatMap { state ->
                val segment = state.segment!!
                listOfNotNull(
                    state.leaderboardTitle,
                    state.effortsHeading,
                    state.unrankedNote(UnitSystem.Metric),
                    state.unrankedNote(UnitSystem.Imperial),
                    SegmentPageTexts.signKicker(segment),
                    SegmentPageTexts.heading(segment),
                ) + state.efforts.flatMap { listOfNotNull(EffortTexts.track(it), TrackTexts.valueLabel(it)) }
            } + LapTrackSamples.bestLaps.let { listOfNotNull(it.title, it.gap) }
        val missing = texts.flatMap(::names).distinct().filterNot { it in Res.allStringResources || it in Res.allPluralStringResources }
        assertTrue(missing.isEmpty(), "No string for $missing")
    }

    private fun names(text: AppText): List<String> =
        when (text) {
            is AppText.Named -> listOf(text.name) + text.args.flatMap(::names)
            is AppText.Plural -> listOf(text.name) + text.args.flatMap(::names)
            else -> emptyList()
        }
}
