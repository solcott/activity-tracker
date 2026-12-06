package io.github.solcott.activitytracker.lexicon

import io.github.solcott.activitytracker.lexicon.app.BoardPeriod
import io.github.solcott.activitytracker.lexicon.app.ClubPrefsRecord
import io.github.solcott.activitytracker.lexicon.app.ClubRankBy
import io.github.solcott.activitytracker.lexicon.app.ClubStatSport
import io.github.solcott.activitytracker.lexicon.app.ClubStatsPeriod
import io.github.solcott.activitytracker.lexicon.app.GetClubLeaderboard
import io.github.solcott.activitytracker.lexicon.app.GetClubStats
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.SubSport
import io.github.solcott.activitytracker.lexicon.app.maxSpeedMmPerS
import io.github.solcott.activitytracker.lexicon.app.of
import io.github.solcott.activitytracker.lexicon.app.rankings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.time.Instant
import kotlinx.serialization.json.jsonObject

/** `actor.clubPrefs`' stats choices, the stats views as `AtJson` reads them, and [ClubStatSport] (clubs/club-stats). */
class ClubStatsRecordsTest {
    private val at = Instant.parse("2026-12-03T12:00:00Z")

    @Test
    fun statsChoicesRoundTrip() {
        val prefs = ClubPrefsRecord(updatedAt = at, statsHidden = true, statsHiddenClubs = listOf(Did("did:plc:lonepeak")))
        val json = AtJson.encodeToJsonElement(ClubPrefsRecord.serializer(), prefs).jsonObject
        assertEquals(prefs, AtJson.decodeFromJsonElement(ClubPrefsRecord.serializer(), json))
    }

    @Test
    fun statsChoicesAreOmittedUntilSet() {
        val json = AtJson.encodeToJsonElement(ClubPrefsRecord.serializer(), ClubPrefsRecord(updatedAt = at)).jsonObject
        assertFalse("statsHidden" in json)
        assertFalse("statsHiddenClubs" in json)
    }

    @Test
    fun statsOutputDecodes() {
        val text =
            """{"sport":"ride","period":"thisWeek",""" +
                """"total":{"distance":120000,"movingTime":18000,"elevationGain":900,"count":4,"members":3},""" +
                """"sports":["ride","run"]}"""
        val out = AtJson.decodeFromString(GetClubStats.Output.serializer(), text)
        assertEquals(120_000L, out.total.distance)
        assertEquals(listOf("ride", "run"), out.sports)
        assertNull(out.everCounted)
    }

    @Test
    fun leaderboardOutputDecodesNotListed() {
        val text = """{"entries":[],"own":{"listed":false}}"""
        val out = AtJson.decodeFromString(GetClubLeaderboard.Output.serializer(), text)
        assertEquals(false, out.own?.listed)
        assertNull(out.own?.entry)
    }

    @Test
    fun sportsMapToClubSports() {
        val cases =
            listOf(
                Triple(Sport.RIDE, null, ClubStatSport.RIDE),
                Triple(Sport.RIDE, SubSport.VIRTUAL, ClubStatSport.RIDE),
                Triple(Sport.RIDE, SubSport.INDOOR, ClubStatSport.RIDE),
                Triple(Sport.RIDE, SubSport.E_BIKE, ClubStatSport.E_BIKE),
                Triple(Sport.RIDE, SubSport.E_MOUNTAIN, ClubStatSport.E_BIKE),
                Triple(Sport.HANDCYCLE, null, ClubStatSport.RIDE),
                Triple(Sport.RUN, SubSport.TREADMILL, ClubStatSport.RUN),
                Triple(Sport.SWIM, SubSport.POOL, ClubStatSport.SWIM),
                Triple(Sport.WALK, null, ClubStatSport.HIKE),
                Triple(Sport.SNOWSHOE, null, ClubStatSport.HIKE),
                Triple(Sport.KAYAK, null, ClubStatSport.PADDLE),
                Triple(Sport.XC_SKI, SubSport.SKATE, ClubStatSport.NORDIC),
                Triple(Sport.SKI, SubSport.BACKCOUNTRY, ClubStatSport.NORDIC),
                Triple(Sport.SKI, null, ClubStatSport.ALPINE),
                Triple(Sport.SNOWBOARD, null, ClubStatSport.ALPINE),
                Triple(Sport.CLIMB, SubSport.BOULDERING, ClubStatSport.OTHER),
                Triple("someNewSport", null, ClubStatSport.OTHER),
            )
        cases.forEach { (sport, sub, expected) -> assertEquals(expected, ClubStatSport.of(sport, sub), "$sport/$sub") }
    }

    @Test
    fun otherRanksByTimeAndCountOnly() {
        assertEquals(listOf(ClubRankBy.MOVING_TIME, ClubRankBy.COUNT), ClubStatSport.rankings(ClubStatSport.OTHER))
        assertEquals(ClubRankBy.DISTANCE, ClubStatSport.rankings(ClubStatSport.RUN).first())
    }

    @Test
    fun capsComeFromSegmentGroups() {
        assertEquals(SegmentSportGroup.maxSpeedMmPerS(SegmentSportGroup.RIDE), ClubStatSport.maxSpeedMmPerS(ClubStatSport.E_BIKE))
        assertNull(ClubStatSport.maxSpeedMmPerS(ClubStatSport.SWIM))
        assertNull(ClubStatSport.maxSpeedMmPerS(ClubStatSport.OTHER))
    }

    @Test
    fun clubStatsPeriodsAreTheBoardPeriods() {
        // The AppView's period windows are the segment boards', so every club stats period must be one of them, in the same order.
        assertEquals(BoardPeriod.all.filter { it in ClubStatsPeriod.all }, ClubStatsPeriod.all)
    }
}
