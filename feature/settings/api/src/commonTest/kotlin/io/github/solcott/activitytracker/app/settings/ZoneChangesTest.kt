package io.github.solcott.activitytracker.app.settings

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.SportTraining
import io.github.solcott.activitytracker.lexicon.app.Threshold
import io.github.solcott.activitytracker.lexicon.app.TrainingDetails
import kotlin.test.Test
import kotlin.test.assertEquals

class ZoneChangesTest {
    private val saved = TrainingDetails(thresholdHeartRate = 168, functionalThresholdPower = 231)

    @Test
    fun nothingChangedNamesNothing() {
        assertEquals(emptyList(), ZoneChanges.of(saved, saved))
    }

    @Test
    fun namesThresholdsInFormOrderThenZoneKinds() {
        val after = saved.copy(functionalThresholdPower = 240, maxHeartRate = 190, powerZoneModel = "coggan7")
        assertEquals(
            listOf(
                AppText.named("zones_summary_max_heart_rate"),
                AppText.named("zones_summary_threshold_power"),
                AppText.named("zones_power_heading"),
            ),
            ZoneChanges.of(saved, after),
        )
    }

    @Test
    fun aSwitchCountsAsItsThreshold() {
        val after = saved.copy(autoUpdate = listOf(Threshold.MAX_HEART_RATE))
        assertEquals(listOf(AppText.named("zones_summary_max_heart_rate")), ZoneChanges.of(saved, after))
    }

    @Test
    fun aSportWithNoZonesOfItsOwnNamesWhatWasEntered() {
        val after = SportTraining(sport = Sport.RUN, thresholdSpeed = 3_700, speedZoneModel = "friel")
        assertEquals(
            listOf(AppText.named("zones_summary_threshold_pace"), AppText.named("zones_speed_heading")),
            ZoneChanges.of(null, after),
        )
        assertEquals(emptyList(), ZoneChanges.of(null, SportTraining(sport = Sport.RUN)))
    }
}
