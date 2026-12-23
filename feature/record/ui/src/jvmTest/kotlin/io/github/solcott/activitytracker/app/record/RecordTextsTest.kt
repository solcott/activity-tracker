package io.github.solcott.activitytracker.app.record

import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.LabeledText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.allStringResources
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.location.RecordingState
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
    fun withoutLocationAccessStartAsksForItAndOnceRefusedOnlySettingsIsOffered() {
        assertEquals(listOf(RecordAction.Start), actions(sample("noPermission")))
        assertTrue(sample("noPermission").enabled(RecordAction.Start))
        assertEquals(AppText.named("record_location_needed"), RecordTexts.readyNotice(sample("noPermission")))
        assertEquals(listOf(RecordAction.OpenSettings), actions(sample("locationRefused")))
        assertTrue(sample("locationRefused").enabled(RecordAction.OpenSettings))
        assertEquals(AppText.named("record_location_off"), RecordTexts.readyNotice(sample("locationRefused")))
        assertEquals(AppText.named("record_waiting_for_gps"), RecordTexts.readyNotice(sample("searching")))
        assertEquals(null, RecordTexts.readyNotice(sample(SampleKind.LOADED)))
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
            AppText.dotted(AppText.named("record_lap_number", AppText.whole(3)), AppText.named("record_lap_now")),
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
            listOf(RecordTexts.title, RecordTexts.recovered, RecordTexts.saveFailed) +
                listOf(RecordTexts.discardConfirm, RecordTexts.timeLabel, RecordTexts.finishQuestion) +
                listOf(RecordTexts.saveStepTitle, RecordTexts.lapLabel, RecordTexts.lapsTitle) +
                listOf(RecordTexts.recenter, RecordTexts.takePhoto, RecordTexts.photosFull, RecordTexts.photoTaken, RecordTexts.undo) +
                listOf(RecordTexts.editTiles, RecordTexts.chooseFigure, RecordTexts.sheetDown, RecordTexts.sheetUp) +
                listOf("ride", "run", "swim").flatMap { sport -> RecordAction.entries.map { RecordTexts.label(it, sport) } } +
                FigureKind.entries.flatMap { kind -> listOf("ride", "run").map { RecordTexts.tileLabel(kind, it) } } +
                samples.values.mapNotNull { RecordTexts.signalNotice(it) } +
                samples.values.mapNotNull { RecordTexts.readyNotice(it) } +
                samples.values.flatMap { state -> state.laps.map { RecordTexts.lap(it, UnitSystem.Metric).label } } +
                samples.values.flatMap { RecordTexts.finishSummary(it, UnitSystem.Metric) }.map { it.label } +
                samples.values.flatMap { state -> UnitSystem.entries.flatMap { RecordTexts.stats(state, it) } }.map { it.label }
        val missing = texts.filterIsInstance<AppText.Named>().map { it.name }.filterNot { it in Res.allStringResources }
        assertTrue(missing.isEmpty(), "No string for $missing")
    }

    private fun actions(state: RecordState) = RecordTexts.controls(state).map { it.action }

    private fun sample(name: String) = checkNotNull(samples[name]) { "no sample $name" }

    @Test
    fun theSegmentCardSaysHowFarAlongAndTheGapToTheBest() {
        val card = requireNotNull(sample("onSegment").segments.current)
        assertEquals(
            AppText.named("record_segment_progress_km", AppText.written("1.2"), AppText.written("2.0")),
            RecordTexts.segmentProgress(card, UnitSystem.Metric),
        )
        assertEquals(
            listOf(
                LabeledText(AppText.named("record_segment_elapsed"), AppText.written("4:02")),
                LabeledText(AppText.named("record_segment_vs_best"), AppText.written("\u22120:12")),
            ),
            RecordTexts.segmentFigures(card, UnitSystem.Metric),
        )
        val firstTime = requireNotNull(sample("onSegmentFirstTime").segments.current)
        assertEquals(
            LabeledText(AppText.named("record_segment_to_go"), StatText.distance(800.0, UnitSystem.Metric, 1)),
            RecordTexts.segmentFigures(firstTime, UnitSystem.Metric)[1],
        )
    }

    @Test
    fun aDoneSegmentComparesWithTheBest() {
        val done = requireNotNull(sample("segmentDone").segments.justDone)
        assertEquals(
            AppText.named("record_segment_faster", AppText.named("record_segment_seconds", AppText.whole(12L))),
            RecordTexts.versusBest(done),
        )
        assertEquals(AppText.named("record_segment_same"), RecordTexts.versusBest(done.copy(seconds = 403)))
        assertEquals(
            AppText.named("record_segment_slower", AppText.written("1:05")),
            RecordTexts.versusBest(done.copy(seconds = 468)),
        )
        val rows = sample("segments").segments.done
        assertEquals(AppText.named("record_segment_done_row"), RecordTexts.doneLine(rows[1]), "no best, nothing to compare")
        assertEquals(AppText.written("2:14"), RecordTexts.segmentTime(rows[0]))
    }

    @Test
    fun theSegmentStringsExist() {
        val names = Res.allStringResources.keys
        listOf(
                "record_segments",
                "record_segment_done",
                "record_segment_progress_km",
                "record_segment_progress_mi",
                "record_segment_elapsed",
                "record_segment_vs_best",
                "record_segment_to_go",
                "record_segment_faster",
                "record_segment_slower",
                "record_segment_same",
                "record_segment_done_row",
                "record_segment_seconds",
            )
            .forEach { assertTrue(it in names, it) }
    }

    @Test
    fun thePillSaysTheHeartRateOrTheSensorsState() {
        assertEquals(AppText.named("record_heart_not_paired"), RecordTexts.heartStatus(sample("recording").heart))
        assertEquals(AppText.named("record_heart_connecting"), RecordTexts.heartStatus(sample("heartConnecting").heart))
        assertEquals(AppText.named("record_heart_lost"), RecordTexts.heartStatus(sample("heartLost").heart))
        assertEquals(AppText.named("record_heart_rate_now", AppText.whole(152)), RecordTexts.heartStatus(sample("heartRate").heart))
        assertEquals(
            AppText.named("record_heart_waiting"),
            RecordTexts.heartStatus(HeartField(HeartSensorStatus.Connected)),
            "connected before its first reading",
        )
        assertEquals(
            AppText.named(
                "record_status_pill",
                AppText.named("gps_status_good"),
                AppText.named("record_heart_rate_now", AppText.whole(152)),
            ),
            RecordTexts.statusPill(sample("heartRate")),
        )
    }

    @Test
    fun aLostStrapIsSaidOnlyWhileRecording() {
        assertEquals(AppText.named("record_heart_lost_notice"), RecordTexts.heartNotice(sample("heartLost")))
        assertEquals(null, RecordTexts.heartNotice(sample("heartRate")))
        assertEquals(null, RecordTexts.heartNotice(sample("heartLost").copy(status = RecordingState.Status.Idle)))
    }

    @Test
    fun theZonesCardNamesTheCurrentZoneAndItsTime() {
        val zones = requireNotNull(sample("heartRate").heart.zones)
        assertEquals(AppText.dotted(zones.rows[2].title, zones.rows[2].time), RecordTexts.zoneLine(zones))
        assertEquals(AppText.named("record_no_heart_rate"), RecordTexts.zoneLine(zones.copy(current = null)))
        assertEquals(zones.rows[2], zones.currentRow)
        assertEquals(null, zones.copy(current = null).currentRow)
        assertEquals(null, zones.copy(current = zones.rows.size).currentRow, "an index past the rows has no row")
        assertTrue(sample("heartNoZones").heart.zonesMissing)
    }

    @Test
    fun theZonesCardShowsWhilePairedWithZonesOrWithoutThem() {
        assertTrue(sample("heartRate").heart.showsZones)
        assertTrue(sample("heartNoZones").heart.showsZones)
        assertFalse(HeartField().showsZones, "no sensor paired")
        assertFalse(HeartField(HeartSensorStatus.Connecting).showsZones, "paired before training is read")
    }

    @Test
    fun thePillShowsTheRateWithoutAUnit() {
        assertEquals(AppText.whole(152), RecordTexts.pillRate(sample("heartRate").heart))
        assertEquals(null, RecordTexts.pillRate(HeartField(HeartSensorStatus.Connected)))
    }

    @Test
    fun aConnectedStrapTakesMaxSpeedsTile() {
        val kinds = sample("heartRate").tiles.map { it.kind }
        assertTrue(FigureKind.HeartRate in kinds)
        assertFalse(FigureKind.MaxSpeed in kinds)
        assertEquals(AppText.named("unit_bpm", AppText.whole(141)), RecordTexts.bpm(141))
        assertEquals(AppText.named("value_missing"), RecordTexts.bpm(null))
    }

    @Test
    fun theHeartRateStringsExist() {
        val names = Res.allStringResources.keys
        listOf(
                "record_tile_heart_rate",
                "record_tile_average_heart_rate",
                "record_tile_max_heart_rate",
                "record_tile_lap_heart_rate",
                "record_heart_lost_notice",
                "record_no_heart_rate",
                "record_zones_missing",
                "record_set_zones",
                "record_heart_not_paired",
                "record_heart_connecting",
                "record_heart_lost",
                "record_heart_waiting",
                "record_heart_rate_now",
                "record_status_pill",
                "unit_bpm",
                "chart_heart_rate_zones",
            )
            .forEach { assertTrue(it in names, it) }
    }
}
