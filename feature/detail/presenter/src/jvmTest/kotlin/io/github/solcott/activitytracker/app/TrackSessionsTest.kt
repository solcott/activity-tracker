package io.github.solcott.activitytracker.app

import io.github.solcott.activitytracker.app.detail.ActivityDetailEvent
import io.github.solcott.activitytracker.app.detail.isLiftRide
import io.github.solcott.activitytracker.app.detail.isTrackEffort
import io.github.solcott.activitytracker.app.detail.trackSessionsOf
import io.github.solcott.activitytracker.app.segment.EffortMarkKind
import io.github.solcott.activitytracker.app.segment.EffortTexts
import io.github.solcott.activitytracker.app.segment.PlaceSignLook
import io.github.solcott.activitytracker.app.segment.TrackTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.EffortView
import io.github.solcott.activitytracker.lexicon.app.PersonalMark
import io.github.solcott.activitytracker.lexicon.app.SegmentKind
import io.github.solcott.activitytracker.lexicon.app.SegmentViewBasic
import io.github.solcott.activitytracker.lexicon.app.TrackType
import io.github.solcott.activitytracker.lexicon.app.TrackView
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** An activity's lap tracks apart from its segments, one row per track (segments/lap-tracks). */
class TrackSessionsTest {
    private val activity = AtUri("at://did:plc:alice/${Nsid.FEED_ACTIVITY}/3kact")

    private fun uri(rkey: String) = AtUri("at://did:plc:importer/${Nsid.FEED_SEGMENT}/$rkey")

    @Suppress("LongParameterList") // Each case names what makes its effort differ.
    private fun effort(
        rkey: String,
        name: String,
        start: Long,
        elapsed: Long,
        track: TrackView? = null,
        laps: Int? = null,
        bestLapMs: Int? = null,
        rank: Int? = null,
        best: Boolean? = null,
    ) =
        EffortView(
            SegmentViewBasic(
                uri(rkey),
                name = name,
                sport = "run",
                distanceMeters = 400,
                kind = if (track != null) SegmentKind.TRACK else null,
                track = track,
            ),
            activity = activity,
            startOffset = start,
            elapsed = elapsed,
            startedOn = "2026-05-31",
            lapCount = laps,
            bestLapMs = bestLapMs,
            rank = rank,
            best = best,
        )

    @Test
    fun theActivityPageListsItsTracksInTheOrderRidden() {
        val efforts =
            listOf(
                effort(
                    "kart",
                    "Thunder Kart Circuit",
                    3_000,
                    871,
                    TrackView(TrackType.CIRCUIT, ranked = false),
                    laps = 15,
                    bestLapMs = 56_240,
                ),
                effort(
                    "oval",
                    "Highland High Track",
                    0,
                    1_920,
                    TrackView(TrackType.RUNNING, ranked = true),
                    18,
                    82_340,
                    rank = 4,
                    best = true,
                ),
                effort("ridge", "Ridge climb", 1_500, 300),
            )
        val rows = trackSessionsOf(efforts)
        assertEquals(listOf("Highland High Track", "Thunder Kart Circuit"), rows.map { it.name })
        assertEquals(ActivityDetailEvent.SegmentOpened(uri("oval")), rows[0].open)
    }

    @Test
    fun aRankedTracksRowTrailsItsBestLapWithPrAndRank() {
        val oval =
            effort("oval", "Highland High Track", 0, 1_920, TrackView(TrackType.RUNNING, ranked = true), 18, 82_340, rank = 4, best = true)
                .copy(personalMark = PersonalMark.PR, gainMs = 1_400)
        val row = trackSessionsOf(listOf(oval)).single()
        assertEquals(PlaceSignLook.Tartan, row.look)
        assertEquals("1:22.3", row.value)
        assertEquals(TrackTexts.bestLapLabel, row.valueLabel)
        assertEquals(EffortTexts.marks(oval), row.marks)
        assertEquals(listOf(EffortMarkKind.Solid, EffortMarkKind.Muted, EffortMarkKind.Place), row.marks.map { it.kind })
        assertEquals(
            AppText.dotted(AppText.named("track_kind_running"), AppText.dotted(TrackTexts.laps(18), TrackTexts.onTrack(1_920))),
            row.line,
        )
    }

    @Test
    fun anUnrankedTracksRowTrailsItsTimeOnTrack() {
        val pump = effort("pump", "Ridgeline Pump Track", 0, 1_380, TrackView(TrackType.PUMP, ranked = false))
        val row = trackSessionsOf(listOf(pump)).single()
        assertEquals("23:00", row.value)
        assertEquals(TrackTexts.onTrackLabel, row.valueLabel)
        assertEquals(AppText.named("track_kind_pump"), row.line)
        assertTrue(row.marks.isEmpty())
    }

    @Test
    fun trackEffortsStayOutOfTheSegmentsSection() {
        val efforts =
            listOf(
                effort("oval", "Highland High Track", 0, 1_920, TrackView(TrackType.RUNNING, ranked = true), 18, 82_340),
                effort("ridge", "Ridge climb", 1_500, 300),
            )
        val (tracks, rest) = efforts.partition(::isTrackEffort)
        assertEquals(listOf("Highland High Track"), tracks.map { it.segment.name })
        assertEquals(listOf("Ridge climb"), rest.filterNot(::isLiftRide).map { it.segment.name })
    }
}
