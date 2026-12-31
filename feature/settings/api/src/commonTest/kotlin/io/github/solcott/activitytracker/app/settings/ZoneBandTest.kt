package io.github.solcott.activitytracker.app.settings

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.data.chart.ZoneTone
import io.github.solcott.activitytracker.data.training.EffectiveTraining
import io.github.solcott.activitytracker.data.training.PaceUnit
import io.github.solcott.activitytracker.data.training.Zone
import io.github.solcott.activitytracker.data.training.ZoneBasis
import io.github.solcott.activitytracker.data.training.ZoneKind
import io.github.solcott.activitytracker.data.training.ZoneModels
import io.github.solcott.activitytracker.data.training.ZoneName
import io.github.solcott.activitytracker.lexicon.app.Sport
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/** Which zones a closed set shows as blocks, and how the blocks stand in rows ("Zone blocks", ui/settings-layout). */
class ZoneBandTest {
    private val some: ImmutableList<Zone> = persistentListOf(Zone("1", ZoneName.Recovery, low = 0, high = null))

    private fun summary(
        sport: String?,
        heartRate: ImmutableList<Zone>? = some,
        power: ImmutableList<Zone>? = some,
        speed: ImmutableList<Zone>? = some,
    ) =
        ZoneSummary(
            sport = sport,
            kinds = ZoneKindOption.forSport(sport),
            training = EffectiveTraining(),
            override = null,
            paceUnit = PaceUnit.PerKilometer,
            heartRateModel = ZoneModels.defaultHeartRate,
            heartRateZones = heartRate,
            powerModel = ZoneModels.defaultPower,
            powerZones = power,
            speedModel = ZoneModels.frielRunningPace,
            speedZones = speed,
        )

    @Test
    fun eachSportShowsTheKindItIsTrainedBy() {
        assertEquals(ZoneKind.HeartRate, summary(null).bandKind)
        assertEquals(ZoneKind.Speed, summary(Sport.RUN).bandKind)
        assertEquals(ZoneKind.Speed, summary(Sport.SWIM).bandKind)
        assertEquals(ZoneKind.Power, summary(Sport.RIDE).bandKind)
        assertEquals(ZoneKind.Power, summary(Sport.ROW).bandKind)
        for (sport in listOf(Sport.XC_SKI, Sport.WALK, Sport.HIKE)) assertEquals(ZoneKind.HeartRate, summary(sport).bandKind)
    }

    @Test
    fun withoutItsOwnKindASetShowsAnotherItOffers() {
        assertEquals(ZoneKind.HeartRate, summary(Sport.RUN, speed = null).bandKind)
        assertEquals(ZoneKind.Power, summary(Sport.RUN, speed = null, heartRate = null).bandKind)
        assertEquals(ZoneKind.HeartRate, summary(Sport.RIDE, power = null).bandKind)
        assertEquals(ZoneKind.Speed, summary(Sport.SWIM, heartRate = null).bandKind)
        assertEquals(ZoneKind.HeartRate, summary(Sport.SWIM, speed = null).bandKind)
        assertEquals(ZoneKind.Power, summary(null, heartRate = null).bandKind)
        // A walk offers heart rate alone, whatever else could be worked out.
        assertNull(summary(Sport.WALK, heartRate = null).bandKind)
    }

    @Test
    fun aSetWithNoZonesSaysWhichThresholdToEnter() {
        fun missing(sport: String?) = TrainingZonesTexts.bandMissing(summary(sport, null, null, null))
        assertEquals(ZoneTexts.missing(ZoneBasis.ThresholdHeartRate), missing(null))
        assertEquals(ZoneTexts.missing(ZoneBasis.ThresholdPace), missing(Sport.RUN))
        assertEquals(ZoneTexts.missing(ZoneBasis.FunctionalThresholdPower), missing(Sport.RIDE))
        assertNull(TrainingZonesTexts.bandMissing(summary(null)))
        assertEquals(AppText.named("zones_needs_threshold_heart_rate"), missing(null))
    }

    /** Each row's size, so the zones stay in order: the first row holds the lowest. */
    private fun rows(count: Int, bandWidth: Double, textWidth: Double): List<Int> {
        val rows = ZoneBand.rowCount(count, bandWidth, textWidth)
        return List(rows) { ZoneBand.rowSize(count, rows, it) }
    }

    @Test
    fun aPhoneHoldsFiveOnARowAndSevenAsFourOverThree() {
        for (width in listOf(360.0, 392.0)) {
            assertEquals(listOf(3), rows(3, width, 58.0))
            assertEquals(listOf(4), rows(4, width, 58.0))
            assertEquals(listOf(5), rows(5, width, 58.0))
            assertEquals(listOf(4, 3), rows(7, width, 58.0))
        }
        assertEquals(listOf(5), rows(5, 360.0, 58.0))
        assertEquals(listOf(3, 2), rows(5, 360.0, 62.0))
    }

    @Test
    fun aWideGroupHoldsSevenOnARow() {
        assertEquals(listOf(6), rows(6, 600.0, 62.0))
        assertEquals(listOf(7), rows(7, 600.0, 62.0))
    }

    @Test
    fun largeTextTakesAsManyRowsAsItNeeds() {
        assertEquals(listOf(3, 2), rows(5, 360.0, 105.0))
        assertEquals(listOf(3, 2, 2), rows(7, 360.0, 105.0))
        assertEquals(listOf(2, 2, 2, 1), rows(7, 360.0, 140.0))
        // A range wider than the whole band still has a row of its own.
        assertEquals(listOf(1, 1, 1), rows(3, 100.0, 140.0))
        assertEquals(emptyList(), rows(0, 360.0, 58.0))
    }

    @Test
    fun onlyLightPurpleTakesWhite() {
        for (tone in ZoneTone.entries) {
            assertFalse(ZoneBand.takesLightInk(tone, darkTheme = true))
            assertEquals(tone == ZoneTone.Purple, ZoneBand.takesLightInk(tone, darkTheme = false))
        }
        assertTrue(ZoneBand.takesLightInk(ZoneTone.Purple, darkTheme = false))
    }
}
