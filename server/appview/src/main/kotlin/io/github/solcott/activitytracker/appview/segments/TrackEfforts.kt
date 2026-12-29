package io.github.solcott.activitytracker.appview.segments

import io.github.solcott.activitytracker.appview.db.Segments
import io.github.solcott.activitytracker.lexicon.app.PassTolerance
import io.github.solcott.activitytracker.lexicon.app.SegmentKind
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import io.github.solcott.activitytracker.lexicon.app.SegmentStatus
import io.github.solcott.activitytracker.lexicon.app.SegmentTracks
import io.github.solcott.activitytracker.lexicon.app.TrackType
import io.github.solcott.activitytracker.lexicon.app.maxSpeedMmPerS
import io.github.solcott.activitytracker.lexicon.app.passTolerance
import io.github.solcott.activitytracker.lexicon.app.ranked
import io.github.solcott.activitytracker.lexicon.app.unranked
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.SegmentGeometry
import io.github.solcott.activitytracker.location.SegmentPass
import io.github.solcott.activitytracker.location.TimedPoint
import kotlin.math.roundToLong
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greaterEq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.notInList
import org.jetbrains.exposed.v1.core.or

// Lap tracks (segments/lap-tracks): which tracks rank their best laps, and an activity's one effort on a track.

/** Which tracks are ranked: decided when read from [rankedMeters], so a change applies at the next read with no rematch. */
internal object Tracks {
    /** The shortest a running or cycling track may be round to be ranked, in meters (`LAP_TRACK_RANKED_METERS`). */
    @Volatile var rankedMeters: Int = SegmentTracks.DEFAULT_RANKED_METERS

    /** Whether a track of [type], [distanceM] round, is ranked now. */
    fun isRanked(type: String?, distanceM: Long): Boolean = SegmentTracks.isRanked(type, distanceM, rankedMeters)

    /** [isRanked] over `segments`: a ranked track. */
    fun rankedSql(): Op<Boolean> =
        (Segments.kind eq SegmentKind.TRACK) and
            (Segments.trackType inList RANKED_TYPES) and
            (Segments.distanceM greaterEq rankedMeters.toLong())

    private val RANKED_TYPES = listOf(TrackType.RUNNING, TrackType.CYCLING)
}

/**
 * A segment boards rank (segments/segment-leaderboards): an active segment of a ranked kind outside the unranked groups, or a ranked track.
 * It says nothing about who may see it: each caller adds its own serving check.
 */
internal fun rankedSegment(): Op<Boolean> =
    (Segments.status eq SegmentStatus.ACTIVE) and
        (((Segments.kind inList SegmentKind.ranked) and (Segments.sport notInList SegmentSportGroup.unranked)) or Tracks.rankedSql())

/**
 * An activity's one effort on a track: when it began, in whole seconds from the activity's start ([offsetS]), its time on the track
 * ([elapsedS]), its [lapCount] and [bestLapMs] (both null on a pump or BMX track, the best lap also when no lap was within the cap), and
 * for each piece with laps, the stretch from its first lap's start to its last lap's end, for its elevation and line fit.
 */
internal data class TrackEffort(
    val offsetS: Long,
    val elapsedS: Long,
    val lapCount: Int?,
    val bestLapMs: Long?,
    val spans: List<TrackSpan>,
)

/** A piece of a track with laps, and the stretch of it from its first lap's start to its last lap's end. */
internal data class TrackSpan(val piece: List<TimedPoint>, val pass: SegmentPass)

/**
 * The effort [pieces] give on a track of [type] in [group] whose line is [line] (its reference points [ref], [lengthM] round), or null: its
 * laps ([SegmentGeometry.laps]) summed over the pieces, the best within the group's speed cap; or on a pump or BMX track its time within
 * the line's corridor ([SegmentGeometry.timeWithin]), once one piece spends [SegmentTracks.MIN_TIME_WITHIN_S] there.
 */
@Suppress("LongParameterList") // The track's pieces, and the track as matched.
internal fun trackEffortOf(
    pieces: List<List<TimedPoint>>,
    line: List<GeoPoint>,
    ref: List<GeoPoint>,
    type: String?,
    group: String,
    lengthM: Double,
): TrackEffort? {
    val tolerance = SegmentSportGroup.passTolerance(group, SegmentKind.TRACK)
    return if (SegmentTracks.countsLaps(type)) lapEffortOf(pieces, ref, group, lengthM, tolerance)
    else timeWithinEffortOf(pieces, line, tolerance)
}

/** A pump or BMX track's effort: its time within the line's corridor, once one piece spends long enough there. */
private fun timeWithinEffortOf(pieces: List<List<TimedPoint>>, line: List<GeoPoint>, tolerance: PassTolerance): TrackEffort? {
    val within = pieces.mapNotNull { SegmentGeometry.timeWithin(it, line, tolerance.corridorM.toDouble()) }
    return if (within.none { it.seconds >= SegmentTracks.MIN_TIME_WITHIN_S }) null
    else
        TrackEffort(
            offsetS = within.first().firstEntry.roundToLong(),
            elapsedS = within.sumOf { it.seconds }.roundToLong(),
            lapCount = null,
            bestLapMs = null,
            spans = emptyList(),
        )
}

/** A lapped track's effort: its laps summed over the pieces, the best within the group's speed cap. */
private fun lapEffortOf(
    pieces: List<List<TimedPoint>>,
    ref: List<GeoPoint>,
    group: String,
    lengthM: Double,
    tolerance: PassTolerance,
): TrackEffort? {
    val byPiece =
        pieces
            .map { it to SegmentGeometry.laps(it, ref, tolerance.startM.toDouble(), tolerance.corridorM.toDouble()) }
            .filter { it.second.isNotEmpty() }
    if (byPiece.isEmpty()) return null
    val laps = byPiece.flatMap { it.second }
    // A lap faster than the cap still counts, but is never a best lap: `millis * cap >= meters * 1e6`.
    val cap = SegmentSportGroup.maxSpeedMmPerS(group)
    val best = laps.map { it.millis }.filter { it.toDouble() * cap >= lengthM * MICROS_PER_METER_MS }.minOrNull()
    val spans = byPiece.map { (piece, pieceLaps) -> TrackSpan(piece, SegmentPass(pieceLaps.first().start, pieceLaps.last().end)) }
    return TrackEffort(
        offsetS = spans.first().pass.start.roundToLong(),
        elapsedS = spans.sumOf { it.pass.end - it.pass.start }.roundToLong(),
        lapCount = laps.size,
        bestLapMs = best,
        spans = spans,
    )
}

/** Meters to millimetres, times seconds to milliseconds: what a lap's millis times a cap in mm/s is compared with. */
private const val MICROS_PER_METER_MS = 1_000_000.0
