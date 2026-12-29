package io.github.solcott.activitytracker.data.activity

import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.ActivityDive
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityStreamData
import io.github.solcott.activitytracker.lexicon.app.CombinedActivity
import io.github.solcott.activitytracker.lexicon.app.Leg
import io.github.solcott.activitytracker.lexicon.app.Length
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.TypedFigure
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Instant

/** Which figures of a recording can be typed (feed/figure-corrections). */
class FigureCorrectionsTest {
    private val bare =
        ActivityRecord(
            sport = Sport.RUN,
            startedAt = Instant.parse("2026-12-08T13:00:00Z"),
            elapsedTime = 2712,
            createdAt = Instant.parse("2026-12-08T14:00:00Z"),
        )
    private val full =
        bare.copy(
            distance = 8200,
            elevationGain = 50,
            avgTemperature = 200,
            avgHeartRate = 140,
            maxHeartRate = 160,
            avgPower = 210,
            calories = 500,
        )
    private val time = ActivityStreamData(time = listOf(0, 10))

    private fun offered(record: ActivityRecord, streams: ActivityStreamData? = time, hasTrack: Boolean = false) =
        FigureCorrections.offered(record, hasTrack, streams)

    @Test fun onlyDistanceCanReplaceARecordedFigure() = assertEquals(setOf(TypedFigure.DISTANCE), offered(full))

    @Test fun everythingADeviceLeftOutCanBeTyped() = assertEquals(FigureCorrections.ALL.toSet(), offered(bare))

    @Test
    fun aChartCountsAsRecordedThoughItsFigureIsMissing() {
        val charts = listOf(null, 1)
        assertEquals(FigureCorrections.ALL.toSet() - TypedFigure.ELEVATION_GAIN, offered(bare, time.copy(altitude = charts)))
        assertEquals(FigureCorrections.ALL.toSet() - TypedFigure.AVG_TEMPERATURE, offered(bare, time.copy(temperature = charts)))
        assertEquals(
            FigureCorrections.ALL.toSet() - TypedFigure.AVG_HEART_RATE - TypedFigure.MAX_HEART_RATE,
            offered(bare, time.copy(heartRate = charts)),
        )
        assertEquals(FigureCorrections.ALL.toSet() - TypedFigure.AVG_POWER, offered(bare, time.copy(power = charts)))
        assertEquals(FigureCorrections.ALL.toSet(), offered(bare, time.copy(power = listOf(null, null))), "an empty chart holds nothing")
    }

    @Test
    fun oneHeartRateCanBeTypedBesideTheOther() {
        assertEquals(setOf(TypedFigure.DISTANCE, TypedFigure.MAX_HEART_RATE), offered(full.copy(maxHeartRate = null)))
    }

    @Test
    fun aRecordedZeroIsNoneButForATemperature() {
        val zeros = full.copy(distance = 0, elevationGain = 0, avgTemperature = 0, avgHeartRate = 0, avgPower = 0, calories = 0)
        assertEquals(
            FigureCorrections.ALL.toSet() - TypedFigure.AVG_TEMPERATURE - TypedFigure.MAX_HEART_RATE,
            offered(zeros),
        )
        assertNull(zeros.recorded(TypedFigure.CALORIES))
    }

    @Test
    fun whateverElseSaysHowFarLocksDistance() {
        assertEquals(emptySet(), offered(full, hasTrack = true), "a track, however short")
        assertEquals(emptySet(), offered(full.copy(polyline = "_p~iF~ps|U")), "a route line")
        assertEquals(emptySet(), offered(full.copy(lengthCount = 40)))
        assertEquals(emptySet(), offered(full, time.copy(lengths = listOf(Length(start = 0, elapsed = 30)))))
        val leg = Leg(start = 0, elapsed = 5, sport = Sport.RUN)
        assertEquals(setOf(TypedFigure.DISTANCE), offered(full, time.copy(legs = listOf(leg))))
        assertEquals(emptySet(), offered(full, time.copy(legs = listOf(leg, leg.copy(start = 5)))))
        assertEquals(setOf(TypedFigure.CALORIES), offered(full.copy(calories = null), hasTrack = true), "the rest stays offered")
    }

    @Test
    fun divesAndCombinedActivitiesOfferNothing() {
        assertEquals(emptySet(), offered(bare.copy(sport = Sport.DIVE)))
        assertEquals(emptySet(), offered(bare.copy(dive = ActivityDive())))
        val members = listOf("a", "b").map { AtUri("at://did:plc:alice/app.activitytracker.feed.activity/$it") }
        assertEquals(emptySet(), offered(bare.copy(combined = CombinedActivity(members = members))))
    }

    @Test
    fun aTypedFigureStaysTheirs() {
        val typed = full.copy(typedFigures = listOf(TypedFigure.CALORIES, TypedFigure.DISTANCE), recordedDistance = 8000)
        assertEquals(setOf(TypedFigure.CALORIES, TypedFigure.DISTANCE), offered(typed))
        assertEquals(8000, typed.recorded(TypedFigure.DISTANCE))
        assertNull(typed.recorded(TypedFigure.CALORIES))
        assertEquals(listOf(true, false), listOf(TypedFigure.CALORIES, TypedFigure.DISTANCE).map(typed::isAdded))
    }
}
