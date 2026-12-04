package io.github.solcott.activitytracker.location

import kotlin.math.roundToLong
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant

/**
 * A segment the live matcher looks for (record/live-segments): [id], its precision-6 [line] decoded, and the distances a pass must keep to
 * its start, end and line, the AppView's tolerance for its group and kind.
 */
data class LiveTarget(val id: String, val line: List<GeoPoint>, val startM: Double, val endM: Double, val corridorM: Double)

/** A pass under way on the segment [id]: when it began and how far along it has got, in meters. */
data class LiveOpen(val id: String, val start: Instant, val alongMeters: Double)

/**
 * A finished pass over the segment [id]: when it crossed the start line and the end line, as the AppView would time it, and its whole
 * [seconds], the effort's elapsed time ([SegmentPass.elapsedSeconds]).
 */
data class LiveDone(val id: String, val start: Instant, val end: Instant, val seconds: Long)

/** What the live matcher has found so far: passes under way and finished passes, in the order they finished. */
data class LiveResults(val open: List<LiveOpen> = emptyList(), val done: List<LiveDone> = emptyList())

/**
 * Matches a recording's track against [targets] while it grows (record/live-segments), with the AppView's own pass detection
 * ([SegmentGeometry.passes], [SegmentGeometry.openPass]) so a finished pass has the effort's time. The track is cut as its segment track
 * will be as far as is known mid-ride: into parts where two fixes are more than [breakSeconds] whole seconds and [breakMeters] apart (the
 * route's breaks, which a pass never spans), each without what [zones] hide and without its first [hiddenStartMeters]. A part's hidden end
 * isn't known until it ends, so a pass finishing within it still counts here.
 *
 * Feed it the whole track each time with [update]; it reads only the samples it hasn't seen. Per segment it keeps the sample its passes may
 * still change from, so each fix scans only what is near the segment and not yet settled, and segments not near the last fix are skipped.
 * Not thread-safe: one caller at a time.
 */
class LiveSegmentMatcher(
    targets: List<LiveTarget>,
    private val zones: List<PrivacyCircle> = emptyList(),
    private val hiddenStartMeters: Double = 0.0,
    private val breakSeconds: Long = Long.MAX_VALUE,
    private val breakMeters: Double = 0.0,
) {
    private class Target(val target: LiveTarget) {
        val ref: List<GeoPoint> = SegmentGeometry.resample(target.line)
        val cells: Set<Long> = SegmentCells.cellsOf(target.line)

        /** The index in the current piece its passes may still change from. */
        var scanFrom = 0
    }

    private val targets = targets.filter { it.line.size >= 2 }.map(::Target)

    /** The track's samples read so far, and the first one's time, the clock its pieces run on. */
    private var read = 0
    private var origin: Instant? = null
    private var walked = 0.0
    private var last: LocationSample? = null

    /** The shown stretches of track; only the last still grows. */
    private val pieces = mutableListOf<MutableList<TimedPoint>>()
    private var lastShown: LocationSample? = null
    private val done = mutableListOf<LiveDone>()
    private var open: List<LiveOpen> = emptyList()

    /** The results once [track], the recording's whole track so far (earlier samples unchanged), is read. */
    fun update(track: List<LocationSample>): LiveResults {
        if (track.size < read) reset()
        if (track.size == read) return LiveResults(open, done.toList())
        for (i in read until track.size) add(track[i])
        read = track.size
        match()
        return LiveResults(open, done.toList())
    }

    private fun reset() {
        read = 0
        origin = null
        walked = 0.0
        last = null
        pieces.clear()
        lastShown = null
        done.clear()
        open = emptyList()
        targets.forEach { it.scanFrom = 0 }
    }

    private fun add(sample: LocationSample) {
        val start = origin ?: sample.time.also { origin = it }
        // A break starts a new part, which hides its own start: its first fix is as the track's first.
        val previous = last?.takeUnless { breaksBetween(it, sample) }
        last = sample
        if (previous == null) walked = 0.0 else walked += TrackMath.distanceMeters(previous, sample)
        // The hidden start: nothing until the part is that far along, then a fresh piece.
        if (walked < hiddenStartMeters) return
        val shown =
            if (previous == null || walked - TrackMath.distanceMeters(previous, sample) < hiddenStartMeters) {
                TrackMath.trimPieces(listOf(sample), zones)
            } else {
                TrackMath.trimPieces(listOf(previous, sample), zones)
            }
        shown.forEachIndexed { index, part ->
            val continues = index == 0 && lastShown != null && part.first() == lastShown && pieces.isNotEmpty()
            if (continues) {
                pieces.last() += part.drop(1).map { it.timed(start) }
            } else {
                newPiece()
                pieces.last() += part.map { it.timed(start) }
            }
        }
        lastShown = shown.lastOrNull()?.lastOrNull()?.takeIf { it == sample }
    }

    private fun breaksBetween(a: LocationSample, b: LocationSample): Boolean =
        (b.time - a.time).inWholeSeconds > breakSeconds && TrackMath.distanceMeters(a, b) > breakMeters

    private fun newPiece() {
        pieces += mutableListOf<TimedPoint>()
        targets.forEach { it.scanFrom = 0 }
    }

    private fun match() {
        val piece = pieces.lastOrNull()
        val start = origin
        if (piece == null || piece.size < 2 || start == null) {
            open = emptyList()
            return
        }
        val here = piece.last()
        val near = SegmentCells.cellsOf(GeoPoint(here.lat, here.lng))
        open = targets.mapNotNull { target -> scan(target, piece, start, near) }
    }

    /** Moves [target]'s scan along [piece], adding the passes it finished to [done]; the pass still open on it, if any. */
    private fun scan(target: Target, piece: List<TimedPoint>, start: Instant, near: Set<Long>): LiveOpen? {
        val here = GeoPoint(piece.last().lat, piece.last().lng)
        // A segment away from the last fix is skipped, unless samples near it are still unsettled.
        if (target.cells.none { it in near } && target.scanFrom >= piece.lastIndex - 1) {
            target.scanFrom = maxOf(target.scanFrom, piece.lastIndex - 1)
            return null
        }
        val from = target.scanFrom
        val sub = piece.subList(from, piece.size)
        val t = target.target
        val passes = SegmentGeometry.passes(sub, target.ref, t.startM, t.endM, t.corridorM)
        // A pass is settled once the track has left the end circle: more samples can't move its end then.
        val settled = SegmentGeometry.distanceMeters(here, target.ref.last()) > t.endM
        val confirmed = if (settled) passes else passes.dropLast(1)
        for (pass in confirmed) {
            done += LiveDone(t.id, start + seconds(pass.start), start + seconds(pass.end), pass.elapsedSeconds)
            target.scanFrom = maxOf(target.scanFrom, from + (sub.indexOfLast { it.t <= pass.end } - 1).coerceAtLeast(0))
        }
        val pending = passes.size > confirmed.size
        val rest = piece.subList(target.scanFrom, piece.size)
        val openPass = if (pending) null else SegmentGeometry.openPass(rest, target.ref, t.startM, t.endM, t.corridorM)
        val atStart = SegmentGeometry.distanceMeters(here, target.ref.first()) <= t.startM
        if (!pending && openPass == null && !atStart) target.scanFrom = maxOf(target.scanFrom, piece.lastIndex - 1)
        return openPass?.let { LiveOpen(t.id, start + seconds(it.start), it.alongMeters) }
    }

    private fun LocationSample.timed(origin: Instant) =
        TimedPoint(latitude, longitude, (time - origin).inWholeMilliseconds / MILLIS_PER_SECOND.toDouble(), altitude)

    private fun seconds(value: Double) = (value * MILLIS_PER_SECOND).roundToLong().milliseconds
}

private const val MILLIS_PER_SECOND = 1_000L
