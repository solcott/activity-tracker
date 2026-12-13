package io.github.solcott.activitytracker.app.segment

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.EffortView
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import io.github.solcott.activitytracker.lexicon.app.SegmentViewBasic
import io.github.solcott.activitytracker.lexicon.app.TrackType
import io.github.solcott.activitytracker.lexicon.app.TrackView
import io.github.solcott.activitytracker.lexicon.app.TrailAttributes
import io.github.solcott.activitytracker.lexicon.app.TrailSurface
import io.github.solcott.activitytracker.lexicon.app.TrailSurfaces
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** What a lap track's sign and efforts say (segments/lap-tracks). */
class TrackTextsTest {
    private fun session(track: TrackView, laps: Int?, bestLapMs: Int?, elapsed: Long = 871) =
        EffortView(
            SegmentViewBasic(
                AtUri("at://did:plc:importer/app.activitytracker.feed.segment/t"),
                name = "Track",
                sport = "run",
                distanceMeters = 400,
                track = track,
            ),
            activity = AtUri("at://did:plc:alice/app.activitytracker.feed.activity/a"),
            startOffset = 0,
            elapsed = elapsed,
            startedOn = "2026-05-01",
            lapCount = laps,
            bestLapMs = bestLapMs,
        )

    @Test
    fun lapTimesAreCutToTheTenth() {
        assertEquals("52.8", LapTimeFormat.format(52_890))
        assertEquals("2:58.1", LapTimeFormat.format(178_199))
        assertEquals("1:02:03.4", LapTimeFormat.format(3_723_450))
        assertEquals("0.0", LapTimeFormat.format(0))
    }

    @Test
    fun aGapUnderAMinuteIsSaidInSeconds() {
        assertEquals(AppText.named("leaderboard_behind_first_lap_seconds", AppText.written("3.4")), LapTimeFormat.behindFirst(3_490))
        assertEquals(AppText.named("leaderboard_behind_first", AppText.written("1:05.2")), LapTimeFormat.behindFirst(65_200))
    }

    @Test
    fun eachTypeTakesItsKindAndLook() {
        val paved = TrailAttributes(surfaces = listOf(TrailSurface(TrailSurfaces.PAVED, percent = 100)))
        val cases =
            listOf(
                Triple(TrackView(TrackType.RUNNING, ranked = true), "track_kind_running", PlaceSignLook.Tartan),
                Triple(TrackView(TrackType.CYCLING, ranked = true), "track_kind_cycle_circuit", PlaceSignLook.Kerb),
                Triple(TrackView(TrackType.CYCLING, ranked = false), "track_kind_velodrome", PlaceSignLook.Kerb),
                Triple(TrackView(TrackType.CIRCUIT, ranked = false), "track_kind_circuit", PlaceSignLook.Kerb),
                Triple(TrackView(TrackType.PUMP, ranked = false), "track_kind_pump", PlaceSignLook.Trail),
                Triple(TrackView(TrackType.BMX, ranked = false), "track_kind_bmx", PlaceSignLook.Trail),
            )
        cases.forEach { (track, kind, look) ->
            assertEquals(AppText.named(kind), TrackTexts.kind(track), track.type)
            assertEquals(look, TrackTexts.look(track, null), track.type)
        }
        assertEquals(PlaceSignLook.Paved, TrackTexts.look(TrackView(TrackType.PUMP, ranked = false), paved))
        assertEquals(PlaceSignLook.Kerb, TrackTexts.look(TrackView(TrackType.CIRCUIT, ranked = false), paved))
    }

    @Test
    fun aShortLapIsSaidInMetresAsTheTileShowsIt() {
        assertEquals(StatText.elevation(400.0, UnitSystem.Metric), TrackTexts.length(400, UnitSystem.Metric))
        assertEquals(StatText.distance(3_600.0, UnitSystem.Metric), TrackTexts.length(3_600, UnitSystem.Metric))
        assertEquals(StatText.distance(400.0, UnitSystem.Imperial), TrackTexts.length(400, UnitSystem.Imperial))
        assertEquals(
            AppText.named("track_sign_lap_spoken", StatText.elevation(400.0, UnitSystem.Metric)),
            TrackTexts.lap(400, UnitSystem.Metric).spoken,
        )
    }

    @Test
    fun theKickerIsTheKindThenTheSportGroup() {
        assertEquals(
            AppText.dotted(AppText.named("track_kind_circuit"), SegmentTexts.sportGroup(SegmentSportGroup.MOTOR)),
            TrackTexts.kicker(TrackView(TrackType.CIRCUIT, ranked = false), SegmentSportGroup.MOTOR),
        )
    }

    @Test
    fun eachUnrankedTrackSaysWhy() {
        assertNull(TrackTexts.unranked(TrackView(TrackType.RUNNING, ranked = true), UnitSystem.Metric))
        assertEquals(
            AppText.named("track_unranked_circuit"),
            TrackTexts.unranked(TrackView(TrackType.CIRCUIT, ranked = false), UnitSystem.Metric),
        )
        assertEquals(
            AppText.named("track_unranked_pump"),
            TrackTexts.unranked(TrackView(TrackType.PUMP, ranked = false), UnitSystem.Metric),
        )
        assertEquals(AppText.named("track_unranked_bmx"), TrackTexts.unranked(TrackView(TrackType.BMX, ranked = false), UnitSystem.Metric))
        val short = TrackTexts.unranked(TrackView(TrackType.CYCLING, ranked = false), UnitSystem.Metric) as AppText.Named
        assertEquals("track_unranked_short", short.name)
    }

    @Test
    fun aBestLapLeadsAndTheTimeOnTrackFollows() {
        val circuit = session(TrackView(TrackType.CIRCUIT, ranked = false), laps = 15, bestLapMs = 56_240)
        assertEquals("56.2", TrackTexts.value(circuit))
        assertEquals(TrackTexts.bestLapLabel, TrackTexts.valueLabel(circuit))
        assertEquals(AppText.dotted(TrackTexts.laps(15), TrackTexts.onTrack(871)), TrackTexts.detail(circuit))
    }

    @Test
    fun withoutABestLapTheTimeOnTrackLeads() {
        val velodrome = session(TrackView(TrackType.CYCLING, ranked = false), laps = 96, bestLapMs = null, elapsed = 3_062)
        assertEquals("51:02", TrackTexts.value(velodrome))
        assertEquals(TrackTexts.onTrackLabel, TrackTexts.valueLabel(velodrome))
        assertEquals(AppText.dotted(listOf(TrackTexts.laps(96))), TrackTexts.detail(velodrome))
        val pump = session(TrackView(TrackType.PUMP, ranked = false), laps = null, bestLapMs = null)
        assertEquals(AppText.named("track_kind_pump"), TrackTexts.rowLine(pump))
    }
}
