package io.github.solcott.activitytracker.app.text

import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.SubSport
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Instant

class CardStatsTextTest {
    @Test fun strengthHidesAZeroDistance() = assertFalse(CardStatsText.showsLength(Sport.STRENGTH, 0.0))

    @Test fun strengthHidesAnAbsentDistance() = assertFalse(CardStatsText.showsLength(Sport.STRENGTH, null))

    @Test fun anIndoorClimbShowsItsAscent() = assertTrue(CardStatsText.showsLength(Sport.CLIMB, 120.0))

    @Test fun aRunShowsAnAbsentDistanceAsADash() = assertTrue(CardStatsText.showsLength(Sport.RUN, null))

    private val start = Instant.parse("2026-12-20T07:00:00Z")

    private fun labels(record: ActivityRecord) = CardStatsText.of(record, UnitSystem.Metric).map { (it.label as AppText.Named).name }

    private val strength =
        ActivityRecord(sport = Sport.STRENGTH, startedAt = start, elapsedTime = 3_134, createdAt = start)
            .copy(avgHeartRate = 118, calories = 386, setCount = 8)

    @Test
    fun aSportWithoutARateFillsItsRowWithWhatItHas() {
        assertEquals(listOf("stat_time", "stat_heart_rate", "stat_calories"), labels(strength))
        assertEquals(
            listOf("stat_time", "stat_calories", "detail_section_sets"),
            labels(strength.copy(avgHeartRate = null)),
            "a hidden one leaves no gap",
        )
        assertEquals(listOf("stat_time"), labels(strength.copy(avgHeartRate = null, calories = null, setCount = null)))
    }

    @Test
    fun anIndoorRideShowsItsPowerInPlaceOfSpeed() {
        val ride = strength.copy(sport = Sport.RIDE, subSport = SubSport.INDOOR, distance = 32_100, avgSpeed = 8_900, avgPower = 205)
        assertEquals(listOf("stat_distance", "stat_time", "stat_avg_power"), labels(ride))
        assertEquals(listOf("stat_distance", "stat_time", "stat_speed"), labels(ride.copy(avgPower = null)))
        assertEquals(listOf("stat_distance", "stat_time", "stat_speed"), labels(ride.copy(subSport = null)), "outdoors speed is measured")
    }
}
