package io.github.solcott.activitytracker.app.record

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.RouteMap
import io.github.solcott.activitytracker.app.detail.CombineLane
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.DateText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.data.sport.RateKind
import io.github.solcott.activitytracker.data.sport.SportCatalog
import io.github.solcott.activitytracker.data.training.PaceUnit
import io.github.solcott.activitytracker.data.units.UnitConversions
import io.github.solcott.activitytracker.data.units.UnitFactors.SECONDS_PER_MINUTE
import io.github.solcott.activitytracker.data.units.UnitSystem
import kotlin.math.abs
import kotlin.math.roundToLong
import kotlin.time.Instant
import kotlinx.datetime.FixedOffsetTimeZone
import kotlinx.datetime.UtcOffset
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime

/**
 * One line of a comparison's figures: its [label], each side's value (null where a side hasn't loaded), the file's difference, read as one.
 */
@Immutable
data class CompareFigureRow(
    val label: AppText,
    val other: AppText?,
    val file: AppText?,
    /** Signed, under the file's value ("+0.8 km", "−1:28"); null where they don't differ or a side is missing. */
    val difference: AppText?,
    /** The whole row for a screen reader: "Distance: Apple Watch 42.3 km, Edge 840 43.1 km, 0.8 km more". */
    val spoken: AppText,
)

/** One data channel either side holds: its [label], whether each side has it, and the row read as one ("Power: Edge 840 only"). */
@Immutable data class CompareStreamRow(val label: AppText, val other: Boolean, val file: Boolean, val spoken: AppText)

/** One line of the map's legend: where the route is and what recorded it, and whether it's the dashed one (the file's). */
@Immutable data class CompareLegendEntry(val text: AppText, val dashed: Boolean)

/**
 * What Compare says (feed/duplicate-compare, dev/shared-display-text): the reason line, each card's heading and its answer, the map and its
 * legend or the time lanes, the figures and their differences, the channels, the Combine line, and the choice bar's line. The Compose page
 * and the native one ask these.
 */
@Suppress("TooManyFunctions") // One page's words, each a small rule.
object DuplicateCompareTexts {
    val title: AppText = AppText.named("compare_title")
    val compare: AppText = AppText.named("compare_open")
    val sameGround: AppText = AppText.named("compare_same_ground")
    val whichLonger: AppText = AppText.named("compare_which_longer")
    val whatAdds: AppText = AppText.named("compare_what_adds")
    val retry: AppText = AppText.named("action_retry")
    val close: AppText = AppText.named("compare_close")

    /** Below this share of the file's route along the other's, they're different routes. */
    const val DIFFERENT_BELOW = 10

    /** "Compare with Morning Ride": the strip under Add a recording's From card, and the opened row's sheet. */
    fun compareWith(compare: DuplicateCompare): AppText = AppText.named("compare_with", otherName(compare))

    /** "Compare with Morning Ride", before Compare is open: for Add a recording's target or a duplicate's match. */
    fun compareWith(other: ExistingActivityPreview): AppText =
        AppText.named("compare_with", other.title?.let(AppText::written) ?: AppText.named("import_duplicate_untitled"))

    /** The other side by name: its title, an earlier row's default title, or Untitled activity. */
    fun otherName(compare: DuplicateCompare): AppText =
        compare.otherTitle?.let(AppText::written)
            ?: compare.otherDefaultTitle?.let(ImportActivityTexts::defaultTitle)
            ?: AppText.named("import_duplicate_untitled")

    /** "Same activity on another device · Sep 8, 2024 at 7:02 AM": why it's a duplicate (or what it's added to), with when it started. */
    fun reason(compare: DuplicateCompare): AppText {
        val duplicate = compare.duplicate
        val why =
            when {
                duplicate == null -> AppText.named("compare_reason_adding", otherName(compare))
                duplicate.exactCopy && duplicate.existing != null -> AppText.named("compare_reason_exact_log")
                duplicate.exactCopy -> AppText.named("compare_reason_exact_batch")
                duplicate.inBatchIndex != null -> AppText.named("import_reason_twice_in_batch")
                duplicate.hoursApart != 0 -> AppText.count("compare_reason_hours_apart", abs(duplicate.hoursApart))
                else -> AppText.named("import_reason_other_device")
            }
        val start = compare.file?.start ?: return why
        return AppText.dotted(why, ImportActivityTexts.start(start))
    }

    /** What a side's column and the legend call it: its device, unless both have the same one; then where it is. */
    fun heading(side: CompareSide, beside: CompareSide?): AppText =
        side.device?.takeIf { it != beside?.device }?.let(AppText::written) ?: where(side)

    /** The other side's heading before it loads: where it is. */
    fun otherHeading(compare: DuplicateCompare): AppText =
        compare.other?.let { heading(it, compare.file) } ?: whereOf(compare.otherWhere, fileName = null)

    /** The file's heading: its device, or This file. */
    fun fileHeading(compare: DuplicateCompare): AppText =
        compare.file?.let { heading(it, compare.other) } ?: whereOf(CompareWhere.File, fileName = null)

    private fun where(side: CompareSide): AppText = whereOf(side.where, side.fileName)

    private fun whereOf(where: CompareWhere, fileName: String?): AppText =
        when (where) {
            CompareWhere.Log -> AppText.named("import_repeats_log")
            CompareWhere.Batch -> fileName?.let(AppText::written) ?: AppText.named("import_repeats_batch")
            CompareWhere.File -> AppText.named("compare_this_file")
        }

    /** "Couldn't load Morning Ride": each card's body while a side can't be read. */
    fun loadFailed(compare: DuplicateCompare): AppText? = compare.error?.let { AppText.named("compare_load_failed", otherName(compare)) }

    // Same ground?

    /** The first card's answer: how much of the route overlaps, the same route, the same time; null until there's an answer. */
    fun sameGroundAnswer(compare: DuplicateCompare): AppText? {
        if (compare.duplicate?.exactCopy == true) return AppText.named("compare_same_route")
        val percent = compare.overlapPercent
        return when {
            compare.noRoute ->
                lanes(compare)?.let { if (it.overlaps) AppText.named("compare_same_time") else AppText.named("compare_other_time") }
            percent == null -> null
            percent < DIFFERENT_BELOW -> AppText.named("compare_different_routes")
            else -> AppText.named("compare_overlap", AppText.named("unit_percent", AppText.whole(percent)))
        }
    }

    /**
     * Both routes on one map: the other side's in the athlete's route colour, the file's dashed in ink under it, the markers at the file's
     * ends. Null when neither has loaded a route.
     */
    fun routeMap(compare: DuplicateCompare): RouteMap? {
        val file = compare.file?.polyline
        val other = compare.other?.polyline
        return when {
            other != null -> RouteMap.of(other, compare.other.polylineGaps, second = file, secondGaps = compare.file?.polylineGaps)
            file != null -> RouteMap.of("", second = file, secondGaps = compare.file.polylineGaps)
            else -> null
        }
    }

    /** The legend under the map: one line per side, the other first, naming where it is and what recorded it, or that it has no route. */
    fun legend(compare: DuplicateCompare): List<CompareLegendEntry> =
        listOfNotNull(compare.other, compare.file).map { side ->
            val named = listOfNotNull(where(side), side.device?.let(AppText::written))
            val text = checkNotNull(AppText.dotted(if (side.polyline == null) named + AppText.named("compare_no_route") else named))
            CompareLegendEntry(text, dashed = side.where == CompareWhere.File)
        }

    /** With no route on either side, the two recordings' spans as lanes on one axis: the file's as "own", the other's beside it. */
    @Suppress("ReturnCount") // Null until both sides have loaded: a guard per side.
    fun lanes(compare: DuplicateCompare): CombineLane? {
        val file = compare.file ?: return null
        val other = compare.other ?: return null
        val fileEnd = file.start.epochSeconds + file.elapsedSeconds
        val otherEnd = other.start.epochSeconds + other.elapsedSeconds
        val from = minOf(file.start.epochSeconds, other.start.epochSeconds)
        val length = (maxOf(fileEnd, otherEnd) - from).coerceAtLeast(1).toDouble()
        fun at(epochSeconds: Long) = ((epochSeconds - from) / length).coerceIn(0.0, 1.0)
        return CombineLane(at(file.start.epochSeconds), at(fileEnd), at(other.start.epochSeconds), at(otherEnd))
    }

    /** "Overlaps 7:12 AM to 8:15 AM", on the file's clock, or that they don't; null until both have loaded. */
    @Suppress("ReturnCount") // Null until both sides have loaded: a guard per side.
    fun lanesOverlap(compare: DuplicateCompare): AppText? {
        val file = compare.file ?: return null
        val other = compare.other ?: return null
        val from = maxOf(file.start.epochSeconds, other.start.epochSeconds)
        val to = minOf(file.start.epochSeconds + file.elapsedSeconds, other.start.epochSeconds + other.elapsedSeconds)
        val offset = file.start.utcOffsetMinutes
        return if (to > from) AppText.named("combine_overlaps", AppText.Time(from, offset), AppText.Time(to, offset))
        else AppText.named("compare_no_overlap")
    }

    /** The lanes in words for a screen reader: the file's lane, the other's, and their overlap. */
    fun lanesLabel(compare: DuplicateCompare, side: CompareSide): AppText =
        AppText.named(
            "compare_lane",
            heading(side, if (side.where == CompareWhere.File) compare.other else compare.file),
            AppText.Time(side.start.epochSeconds, compare.file?.start?.utcOffsetMinutes),
            AppText.Time(side.start.epochSeconds + side.elapsedSeconds, compare.file?.start?.utcOffsetMinutes),
        )

    /**
     * The lanes as a screen reader hears them, one description for the drawn lanes: the other's [lanesLabel], then the file's. Null until
     * either has loaded.
     */
    fun lanesSpoken(compare: DuplicateCompare): AppText? =
        listOfNotNull(compare.other, compare.file)
            .map { lanesLabel(compare, it) }
            .reduceOrNull { first, next -> AppText.named("compare_lanes_pair", first, next) }

    // Which is longer?

    /** "This file, by 0.8 km", "In your log, by 0.8 km" or "Identical": by distance, else by moving time. Null until both have loaded. */
    @Suppress("ReturnCount") // Null until both sides have loaded: a guard per side.
    fun longerAnswer(compare: DuplicateCompare, units: UnitSystem): AppText? {
        val file = compare.file ?: return null
        val other = compare.other ?: return null
        val fileMeters = file.distanceMeters
        val otherMeters = other.distanceMeters
        if (fileMeters != null && otherMeters != null) {
            val apart = fileMeters - otherMeters
            if (abs(apart) < SAME_METERS) return AppText.named("compare_identical")
            return AppText.named(
                "compare_longer_by",
                heading(if (apart > 0) file else other, if (apart > 0) other else file),
                StatText.distance(abs(apart), units),
            )
        }
        val fileSeconds = file.movingSeconds ?: file.elapsedSeconds
        val otherSeconds = other.movingSeconds ?: other.elapsedSeconds
        val apart = fileSeconds - otherSeconds
        if (abs(apart) < SAME_SECONDS) return AppText.named("compare_identical")
        return AppText.named(
            "compare_longer_by",
            heading(if (apart > 0) file else other, if (apart > 0) other else file),
            AppText.written(StatText.duration(abs(apart))),
        )
    }

    /**
     * The figures, a row each where either side has it: distance, moving time, climb, the sport's speed or pace, average heart rate. Each
     * difference sits under the file's value.
     */
    fun figures(compare: DuplicateCompare, units: UnitSystem): List<CompareFigureRow> {
        val file = compare.file
        val other = compare.other
        val sides = listOfNotNull(file, other)
        val sport = compare.type.sport
        val rows = mutableListOf<CompareFigureRow>()
        fun row(label: AppText, value: (CompareSide) -> AppText?, difference: (CompareSide, CompareSide) -> AppText?) {
            if (sides.none { value(it) != null }) return
            val otherValue = other?.let(value)
            val fileValue = file?.let(value)
            val apart = file?.takeIf { fileValue != null }?.let { f -> other?.takeIf { otherValue != null }?.let { difference(f, it) } }
            rows += CompareFigureRow(label, otherValue, fileValue, apart, figureDescription(compare, label, otherValue, fileValue, apart))
        }
        row(AppText.named("stat_distance"), { s -> s.distanceMeters?.let { StatText.distance(it, units) } }) { f, o ->
            apart(f.distanceMeters, o.distanceMeters)?.let { signed(it, SAME_METERS) { m -> StatText.distance(m, units) } }
        }
        row(AppText.named("stat_moving_time"), { s -> AppText.written(StatText.duration(s.moving)) }) { f, o ->
            signed((f.moving - o.moving).toDouble(), SAME_SECONDS.toDouble()) { AppText.written(StatText.duration(it.roundToLong())) }
        }
        row(AppText.named("compare_climb"), { s -> s.climbMeters?.let { StatText.elevation(it, units) } }) { f, o ->
            apart(f.climbMeters, o.climbMeters)?.let { signed(it, SAME_CLIMB) { m -> StatText.elevation(m, units) } }
        }
        rateOf(sport, units)?.let { rate -> row(rate.label, { s -> rate.text(s) }) { f, o -> rate.difference(f, o) } }
        row(AppText.named("stat_heart_rate"), { s -> s.avgHeartRate?.let(StatText::heartRate) }) { f, o ->
            apart(f.avgHeartRate?.toDouble(), o.avgHeartRate?.toDouble())?.let {
                signed(it, 1.0) { bpm -> StatText.heartRate(bpm.roundToLong().toInt()) }
            }
        }
        return rows
    }

    /** [file] less [other], or null when either is missing. */
    private fun apart(file: Double?, other: Double?): Double? = if (file != null && other != null) file - other else null

    private val CompareSide.moving: Long
        get() = movingSeconds ?: elapsedSeconds

    /** "+0.8 km" or "−0.8 km" for [apart], or null when it's under [same]. */
    private fun signed(apart: Double, same: Double, text: (Double) -> AppText): AppText? =
        if (abs(apart) < same) null else AppText.named(if (apart > 0) "compare_more" else "compare_less", text(abs(apart)))

    /** The sport's average rate, its label, how it reads and how two differ; null for a sport whose distance means little. */
    private fun rateOf(sport: String, units: UnitSystem): Rate? {
        val label = StatText.rate(sport, 1.0, 1, units)?.label ?: return null
        return Rate(label, SportCatalog.rate(sport), units)
    }

    private class Rate(val label: AppText, val kind: RateKind, val units: UnitSystem) {
        private val pace = if (kind == RateKind.SwimPace) PaceUnit.swim(units) else PaceUnit.distance(units)

        @Suppress("ReturnCount") // Null for a side without a distance or a time.
        fun text(side: CompareSide): AppText? {
            val meters = side.distanceMeters?.takeIf { it > 0 } ?: return null
            val seconds = side.moving.takeIf { it > 0 } ?: return null
            return when (kind) {
                RateKind.Speed -> StatText.speed(UnitConversions.averageSpeed(meters, seconds), units)
                RateKind.Pace -> StatText.pace(meters, seconds, units)
                RateKind.SwimPace -> StatText.swimPace(meters, seconds, units)
                RateKind.None -> null
            }
        }

        @Suppress("ReturnCount") // Null for a side without a distance.
        fun difference(file: CompareSide, other: CompareSide): AppText? {
            val fileMeters = file.distanceMeters ?: return null
            val otherMeters = other.distanceMeters ?: return null
            return when (kind) {
                RateKind.Speed -> {
                    val apart =
                        (UnitConversions.averageSpeed(fileMeters, file.moving) ?: 0) -
                            (UnitConversions.averageSpeed(otherMeters, other.moving) ?: 0)
                    signed(apart.toDouble(), SAME_SPEED_MM) { StatText.speed(it.roundToLong(), units) }
                }
                RateKind.Pace -> {
                    val apart = pace.secondsOver(fileMeters, file.moving) - pace.secondsOver(otherMeters, other.moving)
                    signed(apart, 1.0) { StatText.pace(pace.meters, it.roundToLong(), units) }
                }
                RateKind.SwimPace -> {
                    val apart = pace.secondsOver(fileMeters, file.moving) - pace.secondsOver(otherMeters, other.moving)
                    signed(apart, 1.0) { StatText.swimPace(pace.meters, it.roundToLong(), units) }
                }
                RateKind.None -> null
            }
        }
    }

    private fun figureDescription(compare: DuplicateCompare, label: AppText, other: AppText?, file: AppText?, apart: AppText?): AppText {
        val values =
            listOfNotNull(
                other?.let { AppText.named("text_space_pair", otherHeading(compare), it) },
                file?.let { AppText.named("text_space_pair", fileHeading(compare), it) },
                apart,
            )
        return AppText.named("compare_row_description", label, checkNotNull(AppText.joined(values)))
    }

    // What does each add?

    /** "Edge 840 adds 3", or "Nothing new" when the file adds no channel; null until both have loaded. */
    @Suppress("ReturnCount") // Null until both sides have loaded: a guard per side.
    fun addsAnswer(compare: DuplicateCompare): AppText? {
        val file = compare.file ?: return null
        val other = compare.other ?: return null
        val added = file.channels.count { it !in other.channels }
        return if (added == 0) AppText.named("compare_nothing_new")
        else AppText.count("compare_adds", added).let { AppText.named("text_space_pair", heading(file, other), it) }
    }

    /** A row per channel either side has, in [CompareChannel.all]'s order. */
    fun streams(compare: DuplicateCompare): List<CompareStreamRow> {
        val file = compare.file?.channels.orEmpty()
        val other = compare.other?.channels.orEmpty()
        return CompareChannel.all
            .filter { it in file || it in other }
            .map { channel ->
                val label = channelLabel(channel)
                val holder =
                    when {
                        channel in file && channel in other -> AppText.named("compare_both")
                        channel in file -> AppText.named("compare_only", fileHeading(compare))
                        else -> AppText.named("compare_only", otherHeading(compare))
                    }
                CompareStreamRow(
                    label,
                    other = channel in other,
                    file = channel in file,
                    AppText.named("compare_row_description", label, holder),
                )
            }
    }

    /** A channel's name: Heart rate, Power, Cadence, Altitude, Temperature, Depth, Water temperature. */
    fun channelLabel(channel: String): AppText = AppText.named("compare_channel_${channel.camelToSnake()}")

    private fun String.camelToSnake(): String = replace(Regex("[A-Z]")) { "_" + it.value.lowercase() }

    // Combine and the bar

    /** With Combine chosen, what it keeps, in `feed/combined-activities`' terms; null otherwise. */
    fun combineLine(compare: DuplicateCompare): AppText? {
        val duplicate = compare.duplicate?.takeIf { it.action == DuplicateAction.Combine } ?: return null
        return if (duplicate.existing != null) AppText.named("compare_combine_keeps", otherName(compare))
        else AppText.named("compare_combine_keeps_batch", otherName(compare))
    }

    /** "Sep 8 · what should the import do?", and why Combine isn't offered while the logged activity uploads; null with no choice. */
    fun barLine(compare: DuplicateCompare): AppText? {
        val duplicate = compare.duplicate ?: return null
        val question = AppText.named("compare_bar_question")
        val line = compare.file?.start?.let { AppText.dotted(day(it), question) } ?: question
        return if (duplicate.stillUploading) AppText.dotted(line, AppText.named("compare_combine_waits", otherName(compare))) else line
    }

    /** The choices the bar offers, in order, Combine left out while the logged activity is still uploading. */
    fun choices(compare: DuplicateCompare): List<DuplicateChoice> = compare.duplicate?.let(ImportActivityTexts::duplicateChoices).orEmpty()

    /** "Sep 8": the day the file started, on its clock. */
    private fun day(start: ImportStart): AppText {
        val zone = FixedOffsetTimeZone(UtcOffset(seconds = start.utcOffsetMinutes * SECONDS_PER_MINUTE))
        val local = Instant.fromEpochSeconds(start.epochSeconds).toLocalDateTime(zone)
        return DateText.monthDay(local.month.number, local.day)
    }

    private const val SAME_METERS = 50.0
    private const val SAME_SECONDS = 1L
    private const val SAME_CLIMB = 1.0
    private const val SAME_SPEED_MM = 100.0
}
