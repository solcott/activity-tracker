package io.github.solcott.activitytracker.lexicon

import io.github.solcott.activitytracker.lexicon.app.SportTraining
import io.github.solcott.activitytracker.lexicon.app.Threshold
import io.github.solcott.activitytracker.lexicon.app.ThresholdEntry
import io.github.solcott.activitytracker.lexicon.app.ThresholdValue
import io.github.solcott.activitytracker.lexicon.app.TrainingDetails
import io.github.solcott.activitytracker.lexicon.app.TrainingSetAt
import io.github.solcott.activitytracker.lexicon.app.thresholdSetAt
import io.github.solcott.activitytracker.lexicon.app.thresholdValue
import io.github.solcott.activitytracker.lexicon.app.thresholdValues
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Instant

/** A training's thresholds read from the defaults or a sport's override, with when each took effect. */
class TrainingThresholdsTest {
    private val nov1 = Instant.parse("2026-11-01T00:00:00Z")
    private val nov5 = Instant.parse("2026-11-05T00:00:00Z")
    private val nov9 = Instant.parse("2026-11-09T00:00:00Z")
    private val ftp = Threshold.FUNCTIONAL_THRESHOLD_POWER

    private val training =
        TrainingDetails(
            functionalThresholdPower = 280,
            setAt = TrainingSetAt(functionalThresholdPower = nov5),
            sports =
                listOf(
                    SportTraining(
                        sport = "ride",
                        functionalThresholdPower = 300,
                        thresholdSpeed = 9_000,
                        setAt = TrainingSetAt(functionalThresholdPower = nov9),
                    ),
                ),
            history =
                listOf(
                    ThresholdEntry(threshold = ftp, value = 260, setAt = nov1),
                    ThresholdEntry(threshold = ftp, value = 280, setAt = nov5),
                    ThresholdEntry(threshold = ftp, value = 999),
                    ThresholdEntry(threshold = ftp, value = 290, sport = "ride", setAt = nov1),
                ),
        )

    @Test
    fun valuesAndTimesComeFromTheDefaultsOrTheOverride() {
        assertEquals(280, training.thresholdValue(ftp))
        assertEquals(300, training.thresholdValue(ftp, "ride"))
        assertEquals(9_000, training.thresholdValue(Threshold.THRESHOLD_SPEED, "ride"))
        assertNull(training.thresholdValue(Threshold.THRESHOLD_SPEED), "threshold speed is per sport only")
        assertNull(training.thresholdValue(ftp, "run"), "a sport with no override has no value of its own")
        assertEquals(nov9, training.thresholdSetAt(ftp, "ride"))
        assertEquals(nov5, training.thresholdSetAt(ftp))
    }

    @Test
    fun everyValueEachTookOnceInOrderUndatedLeftOut() {
        assertEquals(listOf(ThresholdValue(260, nov1), ThresholdValue(280, nov5)), training.thresholdValues(ftp))
        assertEquals(listOf(ThresholdValue(290, nov1), ThresholdValue(300, nov9)), training.thresholdValues(ftp, "ride"))
    }
}
