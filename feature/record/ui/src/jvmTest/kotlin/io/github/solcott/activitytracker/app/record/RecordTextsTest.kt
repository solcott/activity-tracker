package io.github.solcott.activitytracker.app.record

import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.LabeledText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.allStringResources
import io.github.solcott.activitytracker.data.units.UnitSystem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What the recording screen says and offers, for the shared and the native screen (record/gps-recording, dev/shared-display-text). */
class RecordTextsTest {
    private val samples = RecordSamples.all + RecordSamples.variants

    @Test
    fun eachPhaseOffersItsControlsInOrder() {
        assertEquals(listOf(RecordAction.Start), actions(sample(SampleKind.LOADED)))
        assertEquals(listOf(RecordAction.Start, RecordAction.StartWithoutGps), actions(sample("searching")))
        assertEquals(listOf(RecordAction.Pause, RecordAction.Finish), actions(sample("recording")))
        assertEquals(listOf(RecordAction.Resume, RecordAction.Finish), actions(sample("paused")))
        assertEquals(listOf(RecordAction.SaveRide, RecordAction.KeepGoing, RecordAction.Discard), actions(sample("finishing")))
        assertEquals(listOf(RecordAction.Save), actions(sample("saveStep")))
    }

    @Test
    fun theTypeIsChosenOnlyBeforeRecording() {
        assertTrue(RecordTexts.typeChangeable(sample(SampleKind.LOADED)))
        assertFalse(RecordTexts.typeChangeable(sample("recording")))
        assertFalse(RecordTexts.typeChangeable(sample("paused")))
    }

    @Test
    fun startWaitsForAFix() {
        assertFalse(sample("searching").enabled(RecordAction.Start))
        assertTrue(sample(SampleKind.LOADED).enabled(RecordAction.Start))
    }

    @Test
    fun aWeakOrLostSignalIsSaidInTheSheet() {
        assertEquals(AppText.named("record_gps_weak_notice"), RecordTexts.signalNotice(sample("weak")))
        assertEquals(AppText.named("record_gps_lost_notice"), RecordTexts.signalNotice(sample("lost")))
        assertEquals(null, RecordTexts.signalNotice(sample("recording")))
    }

    @Test
    fun lapsReadNewestFirstWithTheCurrentMarked() {
        val laps = sample("laps").laps.map { RecordTexts.lap(it, UnitSystem.Metric).label }
        assertEquals(
            AppText.named("activity_form_line", AppText.named("record_lap_number", AppText.whole(3)), AppText.named("record_lap_now")),
            laps[0],
        )
        assertEquals(AppText.named("record_lap_number", AppText.whole(2)), laps[1])
    }

    @Test
    fun aRideReadsItsTimeDistanceSpeedAndClimb() {
        val ride = sample("recording")
        assertEquals(AppText.written("42:00"), RecordTexts.elapsed(ride))
        assertEquals(
            listOf(
                LabeledText(AppText.named("stat_distance"), StatText.distance(15_300.0, UnitSystem.Metric)),
                checkNotNull(StatText.rate("ride", 15_300.0, 2_400, UnitSystem.Metric)),
                LabeledText(AppText.named("stat_elevation"), StatText.elevation(180.0, UnitSystem.Metric)),
            ),
            RecordTexts.stats(ride, UnitSystem.Metric),
        )
    }

    @Test
    fun aRunInMilesReadsItsPacePerMileAndClimbInFeet() {
        val stats = RecordTexts.stats(sample("run"), UnitSystem.Imperial)
        assertEquals(AppText.named("stat_pace"), stats[1].label)
        assertEquals(StatText.pace(15_300.0, 2_400, UnitSystem.Imperial), stats[1].value)
        assertEquals(StatText.elevation(180.0, UnitSystem.Imperial), stats[2].value)
    }

    @Test
    fun everyNameTheScreenChoosesHasItsString() {
        val texts =
            listOf(RecordTexts.title, RecordTexts.recovered, RecordTexts.saveFailed, RecordTexts.locationOff) +
                listOf(RecordTexts.openSettings, RecordTexts.discardConfirm, RecordTexts.timeLabel, RecordTexts.finishQuestion) +
                listOf(RecordTexts.saveStepTitle, RecordTexts.waitingForGps, RecordTexts.lapLabel, RecordTexts.lapsTitle) +
                listOf(RecordTexts.recenter, RecordTexts.takePhoto, RecordTexts.photosFull, RecordTexts.photoTaken, RecordTexts.undo) +
                listOf(RecordTexts.editTiles, RecordTexts.chooseFigure, RecordTexts.sheetDown, RecordTexts.sheetUp) +
                listOf("ride", "run", "swim").flatMap { sport -> RecordAction.entries.map { RecordTexts.label(it, sport) } } +
                FigureKind.entries.flatMap { kind -> listOf("ride", "run").map { RecordTexts.tileLabel(kind, it) } } +
                samples.values.mapNotNull { RecordTexts.signalNotice(it) } +
                samples.values.flatMap { state -> state.laps.map { RecordTexts.lap(it, UnitSystem.Metric).label } } +
                samples.values.flatMap { RecordTexts.finishSummary(it, UnitSystem.Metric) }.map { it.label } +
                samples.values.flatMap { state -> UnitSystem.entries.flatMap { RecordTexts.stats(state, it) } }.map { it.label }
        val missing = texts.filterIsInstance<AppText.Named>().map { it.name }.filterNot { it in Res.allStringResources }
        assertTrue(missing.isEmpty(), "No string for $missing")
    }

    private fun actions(state: RecordState) = RecordTexts.controls(state).map { it.action }

    private fun sample(name: String) = checkNotNull(samples[name]) { "no sample $name" }
}
