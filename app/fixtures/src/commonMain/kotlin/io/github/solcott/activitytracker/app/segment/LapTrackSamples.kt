package io.github.solcott.activitytracker.app.segment

import io.github.solcott.activitytracker.app.detail.ActivityDetailSamples
import io.github.solcott.activitytracker.app.detail.TrackSession
import io.github.solcott.activitytracker.app.detail.trackSessionsOf
import io.github.solcott.activitytracker.app.fixtures.ContentStates
import io.github.solcott.activitytracker.app.fixtures.Fixed
import io.github.solcott.activitytracker.app.fixtures.PagedStates
import io.github.solcott.activitytracker.app.fixtures.fakeEffort
import io.github.solcott.activitytracker.app.fixtures.fakeProfileBasic
import io.github.solcott.activitytracker.app.fixtures.fakeSegment
import io.github.solcott.activitytracker.app.fixtures.fakeSegmentBasic
import io.github.solcott.activitytracker.app.fixtures.fakeSegmentRecord
import io.github.solcott.activitytracker.data.segments.BoardMeta
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.EffortView
import io.github.solcott.activitytracker.lexicon.app.LeaderboardEntry
import io.github.solcott.activitytracker.lexicon.app.PersonalMark
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.SegmentKind
import io.github.solcott.activitytracker.lexicon.app.SegmentSource
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import io.github.solcott.activitytracker.lexicon.app.SegmentStatus
import io.github.solcott.activitytracker.lexicon.app.SegmentView
import io.github.solcott.activitytracker.lexicon.app.TrackType
import io.github.solcott.activitytracker.lexicon.app.TrackView
import io.github.solcott.activitytracker.lexicon.app.TrailAttributes
import io.github.solcott.activitytracker.lexicon.app.TrailSurface
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/**
 * Lap tracks (segments/lap-tracks): a page per kind of track, which [SegmentSamples.variants] lists, the best-lap board
 * [SegmentLeaderboardSamples.variants] lists, and a day's Tracks card for the activity page's samples.
 */
object LapTrackSamples {
    /** A lap track of [type] (segments/lap-tracks): an importer segment of kind `track`, [ranked] as the AppView says. */
    @Suppress("LongParameterList") // Each sample names what makes its track differ.
    fun track(
        rkey: String,
        name: String,
        sport: String,
        type: String,
        ranked: Boolean,
        lapMeters: Long,
        trail: TrailAttributes? = null,
    ): SegmentView =
        fakeSegment(
                rkey,
                record =
                    fakeSegmentRecord(
                        name = name,
                        sport = sport,
                        source = SegmentSource.OSM,
                        license = "ODbL-1.0",
                        kind = SegmentKind.TRACK,
                    ),
                distanceMeters = lapMeters,
                status = SegmentStatus.ACTIVE,
            )
            .copy(track = TrackView(type, ranked = ranked), trail = trail)

    /** A session on [track]: [laps] laps in [elapsed] seconds, its best lap [bestLapMs] when the AppView serves one. */
    @Suppress("LongParameterList") // Each sample names what makes its session differ.
    fun session(
        track: SegmentView,
        elapsed: Long,
        laps: Int?,
        bestLapMs: Int?,
        startOffset: Long = 600,
        startedOn: String = "2026-05-31",
        rank: Int? = null,
        best: Boolean? = null,
    ): EffortView =
        fakeEffort(fakeSegmentBasic(track), elapsed = elapsed, startOffset = startOffset, startedOn = startedOn, rank = rank, best = best)
            .copy(lapCount = laps, bestLapMs = bestLapMs)

    /**
     * Highland High Track, a 400 m running track under the ranked length: the sign's tartan and lap tile, the viewer's sessions with their
     * laps and time on the track, and the short-track line, with no board and no lap time.
     */
    val runningTrack: SegmentState
        get() {
            val oval =
                track("highland-high", "Highland High Track", SegmentSportGroup.RUN, TrackType.RUNNING, ranked = false, lapMeters = 400)
            return SegmentState(
                content = ContentStates.loaded(oval),
                polyline = oval.record.line,
                efforts =
                    persistentListOf(
                        session(oval, elapsed = 2_300, laps = 24, bestLapMs = null),
                        session(oval, elapsed = 1_530, laps = 15, bestLapMs = null, startOffset = 300, startedOn = "2026-05-24"),
                    ),
                starred = false,
            )
        }

    /** Highland High Track for a viewer with no sessions on it. */
    val runningTrackNoSessions: SegmentState
        get() = runningTrack.copy(efforts = persistentListOf())

    /** A 250 m velodrome under the ranked length: Your sessions, laps and time on the track, and the short-track line. */
    val velodrome: SegmentState
        get() {
            val oval =
                track("valley-velodrome", "Valley Velodrome", SegmentSportGroup.RIDE, TrackType.CYCLING, ranked = false, lapMeters = 250)
            return SegmentState(
                content = ContentStates.loaded(oval),
                polyline = oval.record.line,
                efforts = persistentListOf(session(oval, elapsed = 3_062, laps = 96, bestLapMs = null)),
                starred = false,
            )
        }

    /** Riverside Cycle Circuit, a ranked 3.6 km cycle circuit: Best laps to the tenth with its leader, and the viewer's sessions. */
    val cycleCircuit: SegmentState
        get() {
            val loop = riverside
            val best = session(loop, elapsed = 3_240, laps = 10, bestLapMs = 309_900, best = true, rank = 14)
            return SegmentState(
                content = ContentStates.loaded(loop),
                polyline = loop.record.line,
                efforts =
                    persistentListOf(
                        best,
                        session(loop, elapsed = 3_062, laps = 9, bestLapMs = 318_400, startOffset = 300, startedOn = "2026-05-24"),
                    ),
                starred = false,
                leaderboard =
                    LeaderboardSummary(
                        leader =
                            LeaderboardEntry(
                                1,
                                athlete = fakeProfileBasic(Fixed.BOB),
                                effort = session(loop, elapsed = 3_780, laps = 12, bestLapMs = 301_800),
                            ),
                        viewer = LeaderboardEntry(14, athlete = fakeProfileBasic(Fixed.ALICE), effort = best),
                    ),
            )
        }

    private val riverside: SegmentView
        get() =
            track(
                "riverside-circuit",
                "Riverside Cycle Circuit",
                SegmentSportGroup.RIDE,
                TrackType.CYCLING,
                ranked = true,
                lapMeters = 3_600,
            )

    /** Thunder Kart Circuit, a motor circuit: its laps and best lap listed, never ranked. */
    val kartCircuit: SegmentState
        get() {
            val circuit =
                track("thunder-kart", "Thunder Kart Circuit", SegmentSportGroup.MOTOR, TrackType.CIRCUIT, ranked = false, lapMeters = 1_100)
            return SegmentState(
                content = ContentStates.loaded(circuit),
                polyline = circuit.record.line,
                efforts =
                    persistentListOf(
                        session(circuit, elapsed = 871, laps = 15, bestLapMs = 56_240),
                        session(circuit, elapsed = 702, laps = 12, bestLapMs = 57_910, startOffset = 300, startedOn = "2026-05-17"),
                    ),
                starred = false,
            )
        }

    /** Ridgeline Pump Track, a dirt pump track: time on the track alone, never ranked. */
    val pumpTrack: SegmentState
        get() {
            val pump =
                track(
                    "ridgeline-pump",
                    "Ridgeline Pump Track",
                    SegmentSportGroup.RIDE,
                    TrackType.PUMP,
                    ranked = false,
                    lapMeters = 140,
                    trail = TrailAttributes(surfaces = listOf(TrailSurface("dirt", percent = 100))),
                )
            return SegmentState(
                content = ContentStates.loaded(pump),
                polyline = pump.record.line,
                efforts = persistentListOf(session(pump, elapsed = 1_380, laps = null, bestLapMs = null)),
                starred = false,
            )
        }

    /**
     * Riverside Cycle Circuit's board of best laps (segments/lap-tracks): each athlete's best lap to the tenth over "of N laps", and the
     * viewer pinned at 14 with their gap to the tenth.
     */
    val bestLaps: SegmentLeaderboardState
        get() {
            val loop = riverside
            fun entry(rank: Int, athlete: ProfileViewBasic, laps: Int, bestLapMs: Int) =
                LeaderboardEntry(
                    rank,
                    athlete = athlete,
                    effort = session(loop, elapsed = laps * 315L, laps = laps, bestLapMs = bestLapMs, rank = rank),
                )
            val viewer = entry(14, fakeProfileBasic(Fixed.ALICE), 10, 309_900)
            return SegmentLeaderboardState(
                loop.record.name,
                entries =
                    PagedStates.end(
                        listOf(
                            entry(1, fakeProfileBasic(Fixed.BOB), 12, 301_800),
                            entry(2, fakeProfileBasic(Fixed.CAROL), 8, 304_650),
                            entry(3, fakeProfileBasic(DAVE, displayName = "Dave"), 11, 305_100),
                        ),
                        BoardMeta(viewer),
                    ),
                viewerEntry = viewer,
            )
        }

    /**
     * A ride's lap tracks (segments/lap-tracks): a ranked cycle circuit's best lap with its PR and rank, a velodrome under the ranked
     * length with its laps and time on the track, and a pump track's time on the track alone.
     */
    val trackSessions: ImmutableList<TrackSession>
        get() =
            trackSessionsOf(
                listOf(
                        session(riverside, elapsed = 3_240, laps = 10, bestLapMs = 309_900, startOffset = 0, best = true, rank = 4)
                            .copy(personalMark = PersonalMark.PR, gainMs = 1_400),
                        session(checkNotNull(velodrome.segment), elapsed = 1_860, laps = 48, bestLapMs = null, startOffset = 4_000),
                        session(checkNotNull(pumpTrack.segment), elapsed = 1_380, laps = null, bestLapMs = null, startOffset = 6_000),
                    )
                    .map { it.copy(activity = ActivityDetailSamples.activity.uri) },
            )
}

private val DAVE = Did("did:plc:dave")
