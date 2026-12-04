package io.github.solcott.activitytracker.app.record

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import com.slack.circuit.retained.rememberRetained
import io.github.solcott.activitytracker.data.segments.LivePrivacy
import io.github.solcott.activitytracker.data.segments.LiveSegment
import io.github.solcott.activitytracker.data.segments.LiveSegmentSource
import io.github.solcott.activitytracker.data.segments.LiveSegmentStore
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.SegmentSport
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.LiveDone
import io.github.solcott.activitytracker.location.LiveOpen
import io.github.solcott.activitytracker.location.LiveSegmentMatcher
import io.github.solcott.activitytracker.location.LocationSample
import io.github.solcott.activitytracker.location.SegmentGeometry
import kotlin.math.roundToLong
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.withContext

/** Live segments as Record shows them: the field, and the line of the segment the athlete is on (precision 5), the map's highlight. */
internal class LiveSegmentsShown(val field: LiveSegmentsField, val highlight: String?)

/**
 * The live segments (record/live-segments): loaded from [source] for [type]'s segment sport group around [position], and matched against
 * [track] off the main thread, as it grows. Only for the athlete: nothing here writes anything. A pass that finished within
 * [JUST_DONE_WITHIN] of being seen shows as just done for [JUST_DONE_FOR]; one found catching up after Record was away doesn't.
 */
@Composable
internal fun rememberLiveSegments(
    source: LiveSegmentSource,
    type: ActivityType,
    position: GeoPoint?,
    track: () -> List<LocationSample>,
    now: Instant,
    clock: Clock,
): LiveSegmentsShown {
    val group = SegmentSport.of(type.sport, type.subSport)?.group

    // Loaded again whenever the tiles around the athlete change, or the sport's group.
    val tiles = position?.let { LiveSegmentStore.tilesAround(it) }
    var loaded by rememberRetained { mutableStateOf<List<LiveSegment>>(emptyList()) }
    val latestPosition by rememberUpdatedState(position)
    LaunchedEffect(group, tiles) {
        val here = latestPosition
        loaded = if (group == null || here == null) emptyList() else source.near(here, group)
    }
    // Nothing is matched until the zones are known: matching without them would count passes the segment track won't hold.
    val cut = rememberLivePrivacy(source)

    // Names outlive the tiles they were loaded with, so a done segment keeps its name after the athlete rides out of its tile.
    val known = rememberRetained { mutableMapOf<String, LiveSegment>() }
    loaded.forEach { known[it.uri] = it }

    val matcher =
        remember(loaded.map { it.uri }, cut) {
            if (cut == null || loaded.isEmpty()) null
            else LiveSegmentMatcher(loaded.map { it.target }, cut.zones, cut.hiddenStartMeters, cut.breakSeconds, cut.breakMeters)
        }
    var open by rememberRetained { mutableStateOf<List<LiveOpen>>(emptyList()) }
    // Every pass done on this ride, in the order they finished: a matcher made for new tiles knows only their segments, so what earlier
    // ones found is kept here.
    var done by rememberRetained { mutableStateOf<List<LiveDone>>(emptyList()) }
    var justDone by rememberRetained { mutableStateOf<LiveDone?>(null) }
    val latestTrack by rememberUpdatedState(track)
    // A new recording starts with no track: what the last one found goes.
    LaunchedEffect(Unit) {
        snapshotFlow { latestTrack().isEmpty() }
            .collect { empty ->
                if (empty) {
                    done = emptyList()
                    justDone = null
                }
            }
    }
    LaunchedEffect(matcher) {
        if (matcher == null) {
            open = emptyList()
            return@LaunchedEffect
        }
        snapshotFlow { latestTrack() }
            .conflate()
            .collect { growing ->
                @Suppress("InjectDispatcher") // Pure CPU work with nothing to swap in tests; presenters have no dispatcher to inject.
                val found = withContext(Dispatchers.Default) { matcher.update(growing) }
                val fresh = found.done.filter { it !in done }
                justDone = fresh.lastOrNull { clock.now() - it.end <= JUST_DONE_WITHIN } ?: justDone
                if (fresh.isNotEmpty()) done = (done + fresh).sortedBy { it.end }
                open = found.open
            }
    }
    LaunchedEffect(justDone) {
        if (justDone != null) {
            delay(JUST_DONE_FOR)
            justDone = null
        }
    }

    return shownOf(open, done, justDone, known, now)
}

/** Read [source]'s privacy, again every [PRIVACY_RETRY] while it can't be read; null until then. */
@Composable
private fun rememberLivePrivacy(source: LiveSegmentSource): LivePrivacy? {
    var privacy by rememberRetained { mutableStateOf<LivePrivacy?>(null) }
    LaunchedEffect(Unit) {
        while (privacy == null) {
            privacy = source.privacy()
            if (privacy == null) delay(PRIVACY_RETRY)
        }
    }
    return privacy
}

/** What Record shows of [open] passes (the one nearest its end as the card), [done] ones (latest first) and [justDone]. */
private fun shownOf(
    open: List<LiveOpen>,
    done: List<LiveDone>,
    justDone: LiveDone?,
    known: Map<String, LiveSegment>,
    now: Instant,
): LiveSegmentsShown {
    val current =
        open
            .mapNotNull { pass -> known[pass.id]?.let { it to pass } }
            .minByOrNull { (segment, pass) -> segment.lengthMeters - pass.alongMeters }
    val card = current?.let { (segment, pass) ->
        val elapsed = (now - pass.start).inWholeSeconds.coerceAtLeast(0)
        val length = segment.lengthMeters.toDouble()
        val gap = segment.bestSeconds?.let { best -> elapsed - (best * pass.alongMeters / length).roundToLong() }
        LiveSegmentCard(segment.name, pass.alongMeters.coerceAtMost(length), length, elapsed, gap)
    }
    fun row(pass: LiveDone) =
        DoneSegmentRow(
            key = "${pass.id}@${pass.start.toEpochMilliseconds()}",
            name = known[pass.id]?.name.orEmpty(),
            seconds = pass.seconds,
            bestSeconds = known[pass.id]?.bestSeconds?.toLong(),
        )
    return LiveSegmentsShown(
        LiveSegmentsField(
            current = card,
            done = done.asReversed().map(::row).toImmutableList(),
            justDone = justDone?.let(::row),
        ),
        highlight = current?.first?.line?.let(SegmentGeometry::toPrecision5),
    )
}

/** How recently a pass must have finished, when first seen, to show as just done. */
internal val JUST_DONE_WITHIN = 10.seconds

/** How long Record waits before reading privacy zones again that couldn't be read. */
internal val PRIVACY_RETRY = 30.seconds

/** How long the Segment done card shows. */
internal val JUST_DONE_FOR = 8.seconds
