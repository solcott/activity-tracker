package io.github.solcott.activitytracker.app.activitylist

import io.github.solcott.activitytracker.app.chart.LineChart
import io.github.solcott.activitytracker.app.chart.LinePoint
import io.github.solcott.activitytracker.app.detail.StructureTableTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.data.chart.ChartAxis
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.CardPreview
import io.github.solcott.activitytracker.lexicon.app.CardSet
import io.github.solcott.activitytracker.lexicon.app.ClimbResult
import io.github.solcott.activitytracker.lexicon.app.GradeScale
import io.github.solcott.activitytracker.lexicon.app.PoolLengths
import io.github.solcott.activitytracker.lexicon.app.TickSummary
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/** Builds the [EffortPicture] [CardPreviews] chose, from the small summaries on the record and the climb's ticks (feed/effort-pictures). */
@Suppress("TooManyFunctions") // One per kind of picture and the words each says.
object EffortPictures {
    /** How many exercises a card names before counting the rest. */
    const val CARD_EXERCISES = 4

    /** How many exercises the activity page names. */
    const val PAGE_EXERCISES = 8

    /** Up to this many routes are each labelled with their grade; with more, only the hardest. */
    const val LABELLED_ROUTES = 9

    /** The feed card's picture of [record], whose ticks sum up as [ticks]; null for None or nothing to draw. */
    fun card(record: ActivityRecord, ticks: TickSummary?, units: UnitSystem): EffortPicture? =
        of(CardPreviews.shown(record, ticks), record, ticks, units, CARD_EXERCISES)

    /** The activity page's: the card's, larger, and drawn even when the card shows None; null with a route, whose map leads the page. */
    fun page(record: ActivityRecord, ticks: TickSummary?, units: UnitSystem): EffortPicture? =
        if (record.polyline != null) null else of(CardPreviews.pictured(record, ticks), record, ticks, units, PAGE_EXERCISES)

    private fun of(kind: String, record: ActivityRecord, ticks: TickSummary?, units: UnitSystem, exercises: Int): EffortPicture? =
        when (kind) {
            CardPreview.SETS -> sets(record, units, exercises)
            CardPreview.LENGTHS -> lengths(record)
            CardPreview.ROUTES -> routes(ticks)
            CardPreview.RUNS -> runs(record, units)
            CardPreview.SPLITS ->
                CardPreviewCharts.splitsChart(record, units)?.let { line(kind, CardPreviewCharts.splitsCaption(record, units), it) }
            CardPreview.DEPTH ->
                CardPreviewCharts.depthChart(record, units)?.let { line(kind, CardPreviewCharts.depthCaption(record, units), it) }
            CardPreview.POWER -> profile(kind, record.powerProfile, record.maxPower, record.elapsedTime, ::watts)
            CardPreview.HEART_RATE -> profile(kind, record.heartRateProfile, record.maxHeartRate, record.elapsedTime, StatText::heartRate)
            else -> null
        }

    private fun line(kind: String, caption: AppText?, chart: LineChart) =
        EffortPicture(kind, CardPreviews.label(kind), listOfNotNull(caption).toImmutableList(), chart = chart)

    private fun sets(record: ActivityRecord, units: UnitSystem, shown: Int): EffortPicture? {
        val sets = record.setPreview?.ifEmpty { null } ?: return null
        val heaviest = sets.maxOf { it.weight ?: 0 }
        val most = sets.maxOf { it.reps ?: 0 }
        // One row per exercise in the order first done, so a circuit's rounds share it.
        val byExercise = sets.groupBy { it.exercise ?: it.category }.values.toList()
        val rows =
            byExercise.take(shown).map { done ->
                ExerciseRow(
                    StructureTableTexts.exercise(done.first().exercise, done.first().category),
                    done.map { block(it, heaviest, most) }.toImmutableList(),
                    exerciseSummary(done, units),
                )
            }
        val tile = byExercise.flatMapIndexed { group, done ->
            done.mapIndexed { i, set ->
                block(set, heaviest, most).let { PictureBar(it.length, gapBefore = group > 0 && i == 0, outlined = it.outlined) }
            }
        }
        return EffortPicture(
            CardPreview.SETS,
            CardPreviews.label(CardPreview.SETS),
            listOfNotNull(
                    AppText.count("picture_sets", record.setCount?.takeIf { it >= sets.size } ?: sets.size),
                    record.setVolume?.takeIf { it > 0 }?.let { StatText.totalWeight(it, units) },
                )
                .toImmutableList(),
            sets = SetsPicture(rows.toImmutableList(), AppText.countOrNull("picture_more", byExercise.size - rows.size), barsPicture(tile)),
        )
    }

    /**
     * [set]'s block: its weight beside the [heaviest], or its reps beside the [most] where no set has a weight; an outline with neither.
     */
    private fun block(set: CardSet, heaviest: Int, most: Int): SetBlock {
        val weight = set.weight ?: 0
        val reps = set.reps ?: 0
        return when {
            heaviest > 0 && weight > 0 -> SetBlock(weight.toDouble() / heaviest)
            heaviest == 0 && most > 0 && reps > 0 -> SetBlock(reps.toDouble() / most)
            heaviest > 0 || most > 0 -> SetBlock(NO_WEIGHT_LENGTH, outlined = true)
            else -> SetBlock(1.0)
        }
    }

    /** "3 × 10 · 90 kg": how many sets of how many reps, or the sets alone when their reps differ, and the heaviest weight. */
    fun exerciseSummary(done: List<CardSet>, units: UnitSystem): AppText {
        val reps = done.map { it.reps }.distinct().singleOrNull()?.takeIf { it > 0 }
        val count = if (reps != null) times(AppText.whole(done.size), AppText.whole(reps)) else AppText.count("picture_sets", done.size)
        val weight = done.maxOf { it.weight ?: 0 }.takeIf { it > 0 } ?: return count
        return AppText.dotted(count, StatText.setWeight(weight.toLong(), units))
    }

    private fun lengths(record: ActivityRecord): EffortPicture? {
        val times = CardPreviews.lengths(record) ?: return null
        val swum = times.filter { it > 0 }
        val slowest = swum.max()
        val fastest = swum.min()
        val rested = record.lengthRests.orEmpty().toSet()
        val bars = times.mapIndexed { i, time ->
            val speed = if (time <= 0) 0.0 else if (slowest == fastest) 1.0 else (slowest - time).toDouble() / (slowest - fastest)
            PictureBar(SLOWEST_BAR + (1 - SLOWEST_BAR) * speed, gapBefore = i > 0 && i - 1 in rested)
        }
        val count = record.lengthCount?.takeIf { it >= times.size } ?: times.size
        val pool = record.poolLength?.takeIf { it > 0 }?.let(::poolLength)
        val caption = if (pool != null) times(AppText.whole(count), pool) else AppText.count("picture_lengths", count)
        return EffortPicture(
            CardPreview.LENGTHS,
            CardPreviews.label(CardPreview.LENGTHS),
            persistentListOf(caption),
            bars = barsPicture(bars),
        )
    }

    /** "25 yd" for a yard pool, else "25 m", as the activity page's own figure says it ([PoolLengths]). */
    private fun poolLength(centimeters: Int): AppText =
        PoolLengths.wholeYards(centimeters)?.let { AppText.named("unit_pool_yd", AppText.whole(it)) }
            ?: AppText.named("unit_elevation_m", AppText.whole(PoolLengths.wholeMeters(centimeters)))

    private fun runs(record: ActivityRecord, units: UnitSystem): EffortPicture? {
        val runs = record.skiRuns?.take(ActivityRecord.MAX_SKI_RUNS)?.ifEmpty { null } ?: return null
        val longest = runs.maxOf { it.descent }
        val bars = runs.map { PictureBar(if (longest > 0) it.descent.coerceAtLeast(0).toDouble() / longest else 1.0) }
        val total = runs.sumOf { it.descent.coerceAtLeast(0) }.takeIf { it > 0 }
        return EffortPicture(
            CardPreview.RUNS,
            CardPreviews.label(CardPreview.RUNS),
            listOfNotNull(AppText.count("picture_runs", runs.size), total?.let { StatText.elevation(it.toDouble(), units) })
                .toImmutableList(),
            bars = barsPicture(bars),
        )
    }

    private fun routes(ticks: TickSummary?): EffortPicture? {
        val climbs = CardPreviews.climbs(ticks) ?: return null
        val places = climbs.map(::gradePlace)
        val low = places.min()
        val span = places.max() - low
        val hardest = places.indexOf(places.max())
        val lines = climbs.mapIndexed { i, climb ->
            RouteLine(
                height = if (span > 0) EASIEST_ROUTE + (1 - EASIEST_ROUTE) * (places[i] - low) / span else 1.0,
                sent = climb.sent,
                label = AppText.written(climb.grade).takeIf { climbs.size <= LABELLED_ROUTES || i == hardest },
            )
        }
        val sent = AppText.named("picture_routes_sent", AppText.whole(climbs.count { it.sent }), AppText.whole(climbs.size))
        return EffortPicture(
            CardPreview.ROUTES,
            CardPreviews.label(CardPreview.ROUTES),
            persistentListOf(sent),
            routes = RoutesPicture(lines.toImmutableList()),
        )
    }

    /** How far up its own system's scale a climb's grade is, 0 to 1: the only way to place grades of two systems on one picture. */
    private fun gradePlace(climb: ClimbResult): Double =
        (GradeScale.index(climb.gradeSystem, climb.grade) ?: 0).toDouble() / GradeScale.grades(climb.gradeSystem).lastIndex.coerceAtLeast(1)

    /** Averages over equal parts of [elapsed] as a line at the middle of each, broken over the parts with no reading. */
    private fun profile(kind: String, values: List<Int>?, max: Int?, elapsed: Long, text: (Int) -> AppText): EffortPicture? {
        val parts = CardPreviews.profile(values, elapsed) ?: return null
        val step = elapsed.toDouble() / parts.size
        val held = parts.withIndex().filter { it.value > 0 }
        val points = held.map { (i, value) -> LinePoint((i + HALF) * step, value.toDouble(), gapBefore = i > 0 && parts[i - 1] <= 0) }
        val floor = if (kind == CardPreview.POWER) listOf(0.0) else emptyList()
        val caption = AppText.named("chart_max_only", text(maxOf(max ?: 0, held.maxOf { it.value })))
        return line(
            kind,
            caption,
            LineChart(
                points = points.toImmutableList(),
                xMin = 0.0,
                xMax = elapsed.toDouble(),
                axis = ChartAxis.of(points.map { it.y } + floor),
                yTicks = persistentListOf(),
                xTicks = persistentListOf(),
                readouts =
                    held
                        .map { (i, value) -> AppText.dotted(AppText.written(StatText.duration(((i + HALF) * step).toLong())), text(value)) }
                        .toImmutableList(),
                description = caption,
            ),
        )
    }

    private fun watts(value: Int) = AppText.named("unit_watts", AppText.whole(value))

    private fun times(count: AppText, of: AppText) = AppText.named("picture_times", count, of)

    /** A set with no weight among weighted ones, as long as this of the heaviest. */
    private const val NO_WEIGHT_LENGTH = 0.35

    /** The slowest length's bar and the easiest route's line, so neither looks like nothing was done. */
    private const val SLOWEST_BAR = 0.45
    private const val EASIEST_ROUTE = 0.3

    private const val HALF = 0.5
}
