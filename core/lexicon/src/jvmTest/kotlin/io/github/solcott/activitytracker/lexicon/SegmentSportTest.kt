package io.github.solcott.activitytracker.lexicon

import io.github.solcott.activitytracker.lexicon.app.PassTolerance
import io.github.solcott.activitytracker.lexicon.app.SegmentBoard
import io.github.solcott.activitytracker.lexicon.app.SegmentKind
import io.github.solcott.activitytracker.lexicon.app.SegmentSport
import io.github.solcott.activitytracker.lexicon.app.SegmentSport.Grouped
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.SubSport
import io.github.solcott.activitytracker.lexicon.app.isKnown
import io.github.solcott.activitytracker.lexicon.app.maxSpeedMmPerS
import io.github.solcott.activitytracker.lexicon.app.minMeters
import io.github.solcott.activitytracker.lexicon.app.of
import io.github.solcott.activitytracker.lexicon.app.passTolerance
import java.lang.reflect.Modifier
import kotlin.test.Test
import kotlin.test.assertEquals

/** Pins every known [Sport] to its segment group, so a new sport gets a deliberate choice. */
class SegmentSportTest {
    private val grouped =
        mapOf(
            Sport.RIDE to SegmentSportGroup.RIDE,
            Sport.HANDCYCLE to SegmentSportGroup.RIDE,
            Sport.RUN to SegmentSportGroup.RUN,
            Sport.HIKE to SegmentSportGroup.HIKE,
            Sport.WALK to SegmentSportGroup.HIKE,
            Sport.RUCKING to SegmentSportGroup.HIKE,
            Sport.SNOWSHOE to SegmentSportGroup.HIKE,
            Sport.XC_SKI to SegmentSportGroup.NORDIC,
            Sport.SKI to SegmentSportGroup.ALPINE,
            Sport.SNOWBOARD to SegmentSportGroup.ALPINE,
            Sport.SNOWMOBILE to SegmentSportGroup.SNOWMOBILE,
            Sport.KAYAK to SegmentSportGroup.PADDLE,
            Sport.CANOE to SegmentSportGroup.PADDLE,
            Sport.SUP to SegmentSportGroup.PADDLE,
            Sport.ROW to SegmentSportGroup.PADDLE,
            Sport.WHITEWATER to SegmentSportGroup.PADDLE,
            Sport.MOTORCYCLE to SegmentSportGroup.MOTOR,
            Sport.KARTING to SegmentSportGroup.MOTOR,
            Sport.CAR_TRACK_DAY to SegmentSportGroup.MOTOR,
        )

    private fun constants(type: Class<*>): List<String> =
        type.declaredFields.filter { Modifier.isStatic(it.modifiers) && it.type == String::class.java }.map { it.get(null) as String }

    @Test
    fun everyKnownSportIsPinned() {
        val sports = constants(Sport::class.java)
        check(sports.size > 50) { "reflection found ${sports.size} sports" }
        for (sport in sports) {
            val expected = grouped[sport]?.let { Grouped(it) }
            assertEquals(expected, SegmentSport.of(sport, null), sport)
        }
    }

    @Test
    fun indoorAndVirtualHaveNoGroup() {
        for (sub in listOf(SubSport.INDOOR, SubSport.VIRTUAL, SubSport.TREADMILL, SubSport.INDOOR_TRACK)) {
            for (sport in grouped.keys) assertEquals(null, SegmentSport.of(sport, sub), "$sport:$sub")
        }
    }

    @Test
    fun outdoorSubSportsKeepTheirGroup() {
        assertEquals(Grouped(SegmentSportGroup.RUN), SegmentSport.of(Sport.RUN, SubSport.TRAIL))
        assertEquals(Grouped(SegmentSportGroup.RUN), SegmentSport.of(Sport.RUN, SubSport.TRACK))
        assertEquals(Grouped(SegmentSportGroup.RIDE), SegmentSport.of(Sport.RIDE, SubSport.MOUNTAIN))
        assertEquals(Grouped(SegmentSportGroup.RIDE), SegmentSport.of(Sport.RIDE, SubSport.GRAVEL))
        assertEquals(Grouped(SegmentSportGroup.NORDIC), SegmentSport.of(Sport.XC_SKI, SubSport.SKATE))
        assertEquals(Grouped(SegmentSportGroup.HIKE), SegmentSport.of(Sport.WALK, SubSport.NORDIC))
    }

    @Test
    fun eBikesAreRidesMarkedEBike() {
        assertEquals(Grouped(SegmentSportGroup.RIDE, eBike = true), SegmentSport.of(Sport.RIDE, SubSport.E_BIKE))
        assertEquals(Grouped(SegmentSportGroup.RIDE, eBike = true), SegmentSport.of(Sport.RIDE, SubSport.E_MOUNTAIN))
    }

    @Test
    fun resortSkiingIsAlpineAndBackcountryIsSki() {
        assertEquals(Grouped(SegmentSportGroup.SKI), SegmentSport.of(Sport.SKI, SubSport.BACKCOUNTRY))
        assertEquals(Grouped(SegmentSportGroup.ALPINE), SegmentSport.of(Sport.SKI, null))
        assertEquals(Grouped(SegmentSportGroup.ALPINE), SegmentSport.of(Sport.SKI, SubSport.RACE))
        assertEquals(Grouped(SegmentSportGroup.ALPINE), SegmentSport.of(Sport.SNOWBOARD, null))
        assertEquals(null, SegmentSport.of(Sport.SKI, SubSport.INDOOR))
    }

    @Test
    fun whitewaterIsPaddleWithItsOwnBoard() {
        assertEquals(Grouped(SegmentSportGroup.PADDLE), SegmentSport.of(Sport.WHITEWATER, null))
        assertEquals(Sport.WHITEWATER, SegmentBoard.of(Sport.WHITEWATER, null))
        assertEquals(null, SegmentSport.of(Sport.WHITEWATER, SubSport.INDOOR))
    }

    @Test
    fun winterSportsMapToTheirGroups() {
        assertEquals(Grouped(SegmentSportGroup.SNOWMOBILE), SegmentSport.of(Sport.SNOWMOBILE, null))
        assertEquals(Grouped(SegmentSportGroup.HIKE), SegmentSport.of(Sport.SNOWSHOE, null))
        val all = constants(Sport::class.java) + constants(SubSport::class.java)
        for (sport in constants(Sport::class.java)) {
            for (sub in listOf(null) + all) {
                check(SegmentSport.of(sport, sub)?.group != SegmentSportGroup.SLED) { "$sport:$sub maps to sled" }
            }
        }
    }

    @Test
    fun groupsAreInAppOrder() {
        assertEquals(
            listOf("ride", "run", "hike", "ski", "alpine", "nordic", "sled", "snowmobile", "paddle", "motor"),
            SegmentSportGroup.all,
        )
    }

    @Test
    fun alpineRunsHaveAWiderPassTolerance() {
        val wide = PassTolerance(startM = 40, endM = 40, corridorM = 50)
        val usual = PassTolerance(startM = 25, endM = 25, corridorM = 30)
        assertEquals(wide, SegmentSportGroup.passTolerance(SegmentSportGroup.ALPINE, null))
        assertEquals(wide, SegmentSportGroup.passTolerance(SegmentSportGroup.ALPINE, SegmentKind.RUN))
        assertEquals(usual, SegmentSportGroup.passTolerance(SegmentSportGroup.ALPINE, SegmentKind.LIFT))
        assertEquals(usual, SegmentSportGroup.passTolerance(SegmentSportGroup.SKI, null))
    }

    @Test
    fun motorsportsAreMotorAndMotocrossIsNot() {
        assertEquals(Grouped(SegmentSportGroup.MOTOR), SegmentSport.of(Sport.MOTORCYCLE, null))
        assertEquals(Grouped(SegmentSportGroup.MOTOR), SegmentSport.of(Sport.KARTING, null))
        assertEquals(Grouped(SegmentSportGroup.MOTOR), SegmentSport.of(Sport.CAR_TRACK_DAY, null))
        assertEquals(null, SegmentSport.of(Sport.MOTOCROSS, null))
        assertEquals(null, SegmentSport.of(Sport.ATV, null))
        assertEquals(null, SegmentSport.of(Sport.OVERLAND, null))
    }

    @Test
    fun kindsDefaultToRun() {
        assertEquals(SegmentKind.RUN, SegmentKind.of(null))
        assertEquals(true, SegmentKind.isKnown(null))
        assertEquals(true, SegmentKind.isKnown(SegmentKind.LIFT))
        assertEquals(false, SegmentKind.isKnown("tunnel"))
    }

    @Test
    fun everyGroupHasAMinimumLength() {
        val minimums = SegmentSportGroup.all.associateWith { SegmentSportGroup.minMeters(it) }
        assertEquals(
            mapOf(
                SegmentSportGroup.RIDE to 500,
                SegmentSportGroup.RUN to 200,
                SegmentSportGroup.HIKE to 200,
                SegmentSportGroup.SKI to 200,
                SegmentSportGroup.ALPINE to 200,
                SegmentSportGroup.NORDIC to 200,
                SegmentSportGroup.SLED to 200,
                SegmentSportGroup.SNOWMOBILE to 200,
                SegmentSportGroup.PADDLE to 200,
                SegmentSportGroup.MOTOR to 200,
            ),
            minimums,
        )
    }

    @Test
    fun everyGroupHasALeaderboardSpeedCap() {
        val caps = SegmentSportGroup.all.associateWith { SegmentSportGroup.maxSpeedMmPerS(it) }
        assertEquals(
            mapOf(
                SegmentSportGroup.RIDE to 27_778,
                SegmentSportGroup.RUN to 11_111,
                SegmentSportGroup.HIKE to 8_333,
                SegmentSportGroup.SKI to 33_333,
                SegmentSportGroup.ALPINE to 33_333,
                SegmentSportGroup.NORDIC to 33_333,
                SegmentSportGroup.SLED to 33_333,
                SegmentSportGroup.SNOWMOBILE to 41_667,
                SegmentSportGroup.PADDLE to 6_944,
                SegmentSportGroup.MOTOR to 83_333,
            ),
            caps,
        )
    }
}
