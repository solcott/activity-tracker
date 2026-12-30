package io.github.solcott.activitytracker.data.activity

import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityStreamData
import io.github.solcott.activitytracker.lexicon.app.ChannelSource
import io.github.solcott.activitytracker.lexicon.app.CombinedActivity
import io.github.solcott.activitytracker.lexicon.app.CombinedChannel
import io.github.solcott.activitytracker.lexicon.app.DetailCategory
import io.github.solcott.activitytracker.lexicon.app.INT_CHANNELS
import io.github.solcott.activitytracker.lexicon.app.MIN_MEMBERS
import io.github.solcott.activitytracker.lexicon.app.StreamChannel
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.WorkoutSet
import io.github.solcott.activitytracker.lexicon.app.narrower
import io.github.solcott.activitytracker.location.LocationSample
import kotlin.math.abs
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/** One recording a combined activity is built from: its whole record (every place's details laid over), its streams and its track. */
data class CombineMember(
    val uri: AtUri,
    val record: ActivityRecord,
    val streams: ActivityStreamData? = null,
    val track: List<LocationSample>? = null,
) {
    val start: Instant
        get() = record.startedAt

    val length: Duration
        get() = record.elapsedTime.coerceAtLeast(0).seconds

    val end: Instant
        get() = start + length
}

/** A stretch of time, from [start] to [end]. */
data class Span(val start: Instant, val end: Instant) {
    val length: Duration
        get() = end - start
}

/** A stretch [member] really recorded, in seconds since the combined activity's start. */
class Piece(val member: CombineMember, val from: Int, val to: Int) {
    constructor(
        member: CombineMember,
        span: Span,
        start: Instant,
    ) : this(member, (span.start - start).inWholeSeconds.toInt(), (span.end - start).inWholeSeconds.toInt())

    val length: Int
        get() = to - from

    operator fun contains(t: Int): Boolean = t in from..to
}

/** Pieces recorded at the same time: one leg of a combined activity, or all of it. */
class Group(val pieces: List<Piece>) {
    val from: Int = pieces.minOf { it.from }
    val to: Int = pieces.maxOf { it.to }
    val members: List<CombineMember> = pieces.map { it.member }.distinctBy { it.uri }

    /** How long [member]'s pieces in this group last, in seconds. */
    fun secondsOf(member: CombineMember): Int = pieces.filter { it.member.uri == member.uri }.sumOf { it.length }
}

/**
 * What [ActivityCombiner.combine] builds: the combined [record], without a polyline (the caller trims [route] by the athlete's privacy
 * zones, [RouteTrim.segmentedPolylineOf]), its [streams], and its full-resolution [route] in time order.
 */
class CombinedBuild(val record: ActivityRecord, val streams: ActivityStreamData?, val route: List<LocationSample>)

/**
 * Builds a combined activity from its members (`feed/combined-activities`). For each channel, at each moment, the combined activity takes
 * the sample of the highest-ranked member that has one then; members that follow one another join end to end, each a leg.
 *
 * Pure: the caller reads the members and writes what this returns.
 */
@Suppress("TooManyFunctions") // One per kind of thing members are merged by.
object ActivityCombiner {
    /**
     * The combined activity of [members] (at least two), starting from [base]'s title, description, photos, sport and visibility-defining
     * fields. [sources] is the ranking stored so far, if any: each channel keeps its order there, and members it doesn't name follow by the
     * default ranking ([rankings]); a channel stored with no members is left out.
     */
    fun combine(base: AtUri, members: List<CombineMember>, now: Instant, sources: List<ChannelSource> = emptyList()): CombinedBuild {
        require(members.size >= CombinedActivity.MIN_MEMBERS) { "A combined activity has at least ${CombinedActivity.MIN_MEMBERS} members" }
        require(members.size <= CombinedActivity.MAX_MEMBERS) { "A combined activity has at most ${CombinedActivity.MAX_MEMBERS} members" }
        val sorted = members.sortedWith(compareBy<CombineMember> { it.start }.thenBy { it.uri.value })
        val baseMember = sorted.firstOrNull { it.uri == base } ?: sorted.first()
        val rankings = rankings(sorted, sources)
        val covered = sorted.associate { it.uri to CombinedCoverage.of(it) }
        val start = covered.values.flatten().minOf { it.start }
        val groups = CombinedCoverage.groups(sorted.flatMap { member -> covered.getValue(member.uri).map { Piece(member, it, start) } })
        val streams = CombinedStreams.build(sorted, groups, rankings, start)
        val record =
            CombinedSummary.record(baseMember, sorted, groups, rankings, streams, start, now)
                .copy(
                    combined =
                        CombinedActivity(
                            members = sorted.map { it.uri },
                            sources = rankings.map { (channel, ranked) -> ChannelSource(channel, members = ranked) },
                        ),
                )
        val route = CombinedRoute.build(sorted, rankings[CombinedChannel.POSITION].orEmpty(), covered)
        return CombinedBuild(record, streams, route)
    }

    /**
     * [members] in groups recorded at the same time, by when each really recorded ([CombinedCoverage.of]): the members of each group, in
     * order. A convenience over [CombinedCoverage.groups].
     */
    fun groups(members: List<CombineMember>): List<List<CombineMember>> {
        val start = members.flatMap { CombinedCoverage.of(it) }.minOf { it.start }
        return CombinedCoverage.groups(members.flatMap { member -> CombinedCoverage.of(member).map { Piece(member, it, start) } }).map {
            it.members
        }
    }

    /**
     * For each channel some member has, the members that have it, best first: [stored]'s order for the channel, then the default — the
     * member with more of the channel first (samples, track points, or simply having laps, legs, sets, lengths or dive data), an earlier
     * start breaking a tie. A channel [stored] with no members is left out of the combined activity (`feed/combined-sources`): it ranks no
     * member.
     */
    fun rankings(members: List<CombineMember>, stored: List<ChannelSource> = emptyList()): Map<String, List<AtUri>> {
        val byStart = members.sortedWith(compareBy<CombineMember> { it.start }.thenBy { it.uri.value })
        return CHANNELS.mapNotNull { channel ->
                val amounts = byStart.associate { it.uri to amountOf(it, channel) }
                val having = byStart.filter { amounts.getValue(it.uri) > 0 }.sortedByDescending { amounts.getValue(it.uri) }.map { it.uri }
                if (having.isEmpty()) return@mapNotNull null
                val entry = stored.firstOrNull { it.channel == channel }
                if (entry != null && entry.members.isEmpty()) return@mapNotNull channel to emptyList()
                val chosen = entry?.members.orEmpty().filter { it in having }.distinct()
                channel to (chosen + (having - chosen.toSet()))
            }
            .toMap()
    }

    /**
     * Each detail category's narrowest visibility among [members]' (each a category → tier map), for a new combined activity: a category no
     * member sets starts at [DetailCategory.defaultWhenUnset].
     */
    fun narrowestTiers(activity: String, members: List<Map<String, String>>): Map<String, String> =
        DetailCategory.all.associateWith { category ->
            members
                .mapNotNull { it[category] }
                .ifEmpty { listOf(DetailCategory.defaultWhenUnset(category, activity)) }
                .fold(activity) { narrowest, tier -> Visibility.narrower(narrowest, tier) }
        }

    /** How much of [channel] [member] has: samples, track points, or 1 for having laps and the like at all. */
    private fun amountOf(member: CombineMember, channel: String): Int {
        val streams = member.streams
        val samples = ActivityStreamData.INT_CHANNELS.firstOrNull { it.token == channel }
        return when (channel) {
            samples?.token -> streams?.let { samples.read(it) }?.count { it != null } ?: 0
            CombinedChannel.POSITION -> member.track?.size ?: 0
            StreamChannel.GEARS -> if (streams?.gears.isNullOrEmpty()) 0 else 1
            CombinedChannel.LAPS -> if (streams?.laps.isNullOrEmpty()) 0 else 1
            CombinedChannel.LEGS -> if (streams?.legs.isNullOrEmpty()) 0 else 1
            CombinedChannel.SETS -> if (streams?.sets.isNullOrEmpty()) 0 else 1
            CombinedChannel.LENGTHS -> if (streams?.lengths.isNullOrEmpty()) 0 else 1
            CombinedChannel.DIVE -> if (hasDiveData(member)) 1 else 0
            else -> 0
        }
    }

    private fun hasDiveData(member: CombineMember): Boolean {
        val streams = member.streams
        return member.record.dive != null ||
            !streams?.gasSwitches.isNullOrEmpty() ||
            !streams?.diveAlerts.isNullOrEmpty() ||
            !streams?.tankPressures.isNullOrEmpty()
    }

    /**
     * [data] with its times moved [offsetSeconds] later, for an activity that starts that much earlier; samples before it start go. The gas
     * breathed at the new start is a switch at 0, an alert before it goes, and a lap, length, set or leg that started before it starts
     * at 0.
     */
    internal fun shifted(data: ActivityStreamData, offsetSeconds: Int): ActivityStreamData {
        if (offsetSeconds == 0) return data
        val keep = data.time.indices.filter { data.time[it] + offsetSeconds >= 0 }
        fun <T> List<T>.kept() = keep.map { this[it] }
        val moved =
            data.copy(
                time = keep.map { data.time[it] + offsetSeconds },
                gears = data.gears?.mapNotNull { gear -> gear.copy(time = gear.time + offsetSeconds).takeIf { it.time >= 0 } },
                gasSwitches =
                    data.gasSwitches?.let { switches ->
                        val moved = switches.map { it.copy(time = it.time + offsetSeconds) }
                        val before = moved.lastOrNull { it.time <= 0 }?.copy(time = 0)
                        listOfNotNull(before) + moved.filter { it.time > 0 }
                    },
                diveAlerts = data.diveAlerts?.mapNotNull { alert -> alert.copy(time = alert.time + offsetSeconds).takeIf { it.time >= 0 } },
                laps = data.laps?.mapNotNull { shift(it.start, it.elapsed, offsetSeconds)?.let { start -> it.copy(start = start) } },
                lengths = data.lengths?.mapNotNull { shift(it.start, it.elapsed, offsetSeconds)?.let { start -> it.copy(start = start) } },
                // A member's own; a combined activity holds none (feed/length-editor).
                recordedLengths = null,
                sets = data.sets?.let { shiftedSets(it, offsetSeconds) },
                legs = data.legs?.mapNotNull { shift(it.start, it.elapsed, offsetSeconds)?.let { start -> it.copy(start = start) } },
                tankPressures = data.tankPressures?.map { it.copy(pressure = it.pressure.kept()) },
            )
        return ActivityStreamData.INT_CHANNELS.fold(moved) { shifted, channel -> channel.with(shifted, channel.read(data)?.kept()) }
    }

    /**
     * [sets] with each recorded start moved [offsetSeconds] later, without those over by the new start; one with no start stays as it is.
     */
    private fun shiftedSets(sets: List<WorkoutSet>, offsetSeconds: Int): List<WorkoutSet> = sets.mapNotNull { set ->
        val start = set.start ?: return@mapNotNull set
        shift(start, set.elapsed ?: 0, offsetSeconds)?.let { set.copy(start = it) }
    }

    /** A span's start moved [offsetSeconds] later, at 0 if it began before the new start; null if it ended by then. */
    private fun shift(start: Int, elapsed: Int, offsetSeconds: Int): Int? {
        val moved = start + offsetSeconds
        return if (moved + elapsed <= 0) null else moved.coerceAtLeast(0)
    }

    /** Seconds from [start] to [member]'s start. */
    internal fun offsetOf(member: CombineMember, start: Instant): Int = (member.start - start).inWholeSeconds.toInt()

    /** Every channel a combined activity ranks, in a fixed order: the stream channels, then the rest. */
    val CHANNELS: List<String> =
        ActivityStreamData.INT_CHANNELS.map { it.token } +
            listOf(
                StreamChannel.GEARS,
                CombinedChannel.POSITION,
                CombinedChannel.LAPS,
                CombinedChannel.LEGS,
                CombinedChannel.SETS,
                CombinedChannel.LENGTHS,
                CombinedChannel.DIVE,
            )

    /**
     * A member supplies a sample at a moment when it has one this many seconds away at most, or within its own usual recording interval if
     * that's longer (dive computers log every 10 s or so).
     */
    const val SAMPLE_TOLERANCE_SECONDS = 5

    /** The usual interval between [times] (sorted seconds): their median gap. */
    internal fun usualInterval(times: List<Int>): Int {
        if (times.size < 2) return 0
        val gaps = times.zipWithNext { a, b -> b - a }.filter { it > 0 }.sorted()
        return gaps.getOrNull(gaps.size / 2) ?: 0
    }

    /** The index in sorted [times] closest to [t], if within [tolerance] seconds. */
    internal fun nearest(times: List<Int>, t: Int, tolerance: Int): Int? {
        if (times.isEmpty()) return null
        val found = times.binarySearch(t)
        val index =
            if (found >= 0) {
                found
            } else {
                val after = -found - 1
                listOf(after - 1, after).filter { it in times.indices }.minBy { abs(times[it] - t) }
            }
        return index.takeIf { abs(times[it] - t) <= tolerance }
    }
}
