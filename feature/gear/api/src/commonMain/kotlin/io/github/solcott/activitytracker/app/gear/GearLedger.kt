package io.github.solcott.activitytracker.app.gear

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.GearMainTotal
import io.github.solcott.activitytracker.lexicon.app.GearStarting
import io.github.solcott.activitytracker.lexicon.app.GearTotals
import io.github.solcott.activitytracker.lexicon.app.GearType
import io.github.solcott.activitytracker.lexicon.app.GearYearTotals
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/**
 * One year's bar on the gear page (gear/gear-usage): its [label] (the year, or Earlier for the years folded together, when [earlier]), its
 * [value] in the hero's measure, its height as a [fraction] of the busiest bar's, and what a screen reader says for it ([spoken]: "2025,
 * 1,480 km, 42 activities"; not `description`, a name Swift export leaves out). [year] is the year, or the latest of the folded years for
 * Earlier.
 */
@Immutable
data class GearYearBar(
    val year: Int,
    val earlier: Boolean,
    val label: AppText,
    val value: AppText,
    val fraction: Float,
    val spoken: AppText,
)

/** One activity type's row on the gear page: its name ([label]), its total in the hero's measure ([value]) over its activity [count]. */
@Immutable data class GearSportRow(val label: AppText, val value: AppText, val count: AppText)

/**
 * The gear page's usage, as both UIs lay it out (gear/gear-usage, design decisions 1 and 2): the item's main total as the [hero] with its
 * [heroLabel] and [heroNote], three more [figures], the rest as a label-and-value [table], a bar per year ([years], shown from two years)
 * and a row per activity type ([sports], shown from two types).
 */
@Immutable
data class GearLedger(
    /** The main total's value: "3,200 km", "41,000 m", "12", "120 h". */
    val hero: AppText,
    /** What the hero counts: Distance, Vertical, Dives, Moving time. */
    val heroLabel: AppText,
    /** The line under the hero: its label, then any starting usage ("Distance · includes 2,000 km before tracking"). */
    val heroNote: AppText,
    /** Three more totals, in the order for the item's main total, a zero one giving its place to the next. */
    val figures: ImmutableList<GearFigure>,
    /** The other totals that aren't zero, as label-and-value rows. */
    val table: ImmutableList<GearFigure>,
    /** Oldest first; empty when the item was used in fewer than two years. */
    val years: ImmutableList<GearYearBar>,
    /** Most used first; empty when the item was used for fewer than two activity types. */
    val sports: ImmutableList<GearSportRow>,
) {
    /** Whether the By year card shows. */
    val showsYears: Boolean
        get() = years.isNotEmpty()

    /** Whether the By sport card shows. */
    val showsSports: Boolean
        get() = sports.isNotEmpty()

    /** The hero's line while [bar] is selected: "2025 · 1,480 km of 3,200 km"; [heroNote] when nothing is ([bar] null). */
    fun yearNote(bar: GearYearBar?): AppText = bar?.let { AppText.named("gear_ledger_year_note", it.label, it.value, hero) } ?: heroNote

    /** [yearNote] for the bar at [index] in [years]; [heroNote] for -1 or an index out of range (Swift's selection, an index). */
    fun yearNoteAt(index: Int): AppText = yearNote(years.getOrNull(index))

    companion object {
        /** The most bars By year shows: the busiest of more years fold into Earlier, the leftmost. */
        const val MAX_YEARS: Int = 6

        /** The ledger of [page]'s usage in [units]. */
        fun of(page: GearPage, units: UnitSystem): GearLedger {
            val usage = page.usage
            val main = GearType.mainTotal(page.gear.type)
            val heroMeasure = heroMeasure(main)
            val hero = heroMeasure.value(usage.totals, units)
            val heroLabel = heroMeasure.label
            val starting = startingText(usage.starting, units)
            val heroNote = starting?.let { AppText.named("gear_total_joined", heroLabel, it) } ?: heroLabel
            val candidates = order(main).filter { it != heroMeasure }
            val nonZero = candidates.filter { it.amount(usage.totals) > 0 }
            val figures = (nonZero + candidates.filter { it in CORE && it !in nonZero }).take(FIGURES)
            val table = nonZero.filter { it !in figures }
            return GearLedger(
                hero = hero,
                heroLabel = heroLabel,
                heroNote = heroNote,
                figures = figures.map { GearFigure(it.labelBeside(heroMeasure), it.value(usage.totals, units)) }.toImmutableList(),
                table = table.map { GearFigure(it.labelBeside(heroMeasure), it.value(usage.totals, units)) }.toImmutableList(),
                years = years(usage.byYear, heroMeasure, units),
                sports = sports(page, heroMeasure, units),
            )
        }

        private const val FIGURES = 3

        /**
         * What a figure is called beside [hero]: the metres descended are Vertical where they lead (skis, a board), and Descent beside a
         * distance or time, where "Vertical" next to Elevation gain reads as a second, disagreeing climb.
         */
        private fun Measure.labelBeside(hero: Measure): AppText =
            if (this == Measure.Vertical && hero != Measure.Vertical) AppText.named("stat_descent") else label

        private fun startingText(starting: GearStarting?, units: UnitSystem): AppText? {
            val parts =
                listOfNotNull(
                    starting?.distance?.takeIf { it > 0 }?.let { GearTexts.distance(it, units) },
                    starting?.time?.takeIf { it > 0 }?.let { GearTexts.hours(it) },
                )
            val joined = parts.reduceOrNull { joined, next -> AppText.named("gear_total_joined", joined, next) } ?: return null
            return AppText.named("gear_ledger_starting", joined)
        }

        private fun years(rows: List<GearYearTotals>, measure: Measure, units: UnitSystem): ImmutableList<GearYearBar> {
            if (rows.size < 2) return persistentListOf()
            val oldestFirst = rows.sortedBy { it.year }
            val shown: List<ShownYear> =
                if (oldestFirst.size <= MAX_YEARS) {
                    oldestFirst.map { ShownYear(it.year, earlier = false, it.totals) }
                } else {
                    val folded = oldestFirst.dropLast(MAX_YEARS - 1)
                    listOf(ShownYear(folded.last().year, earlier = true, folded.map { it.totals }.reduce(::sum))) +
                        oldestFirst.takeLast(MAX_YEARS - 1).map { ShownYear(it.year, earlier = false, it.totals) }
                }
            val busiest = shown.maxOf { measure.amount(it.totals) }.coerceAtLeast(1)
            return shown
                .map { (year, earlier, totals) ->
                    val label = if (earlier) AppText.named("gear_ledger_earlier") else AppText.written(year.toString())
                    val value = measure.value(totals, units)
                    GearYearBar(
                        year = year,
                        earlier = earlier,
                        label = label,
                        value = value,
                        fraction = measure.amount(totals).toFloat() / busiest,
                        spoken = AppText.named("gear_ledger_year_description", label, value, activities(totals.activities)),
                    )
                }
                .toImmutableList()
        }

        private fun sports(page: GearPage, measure: Measure, units: UnitSystem): ImmutableList<GearSportRow> {
            val rows = page.usage.bySport
            if (rows.size < 2) return persistentListOf()
            return rows
                .map {
                    GearSportRow(
                        LabelText.activityType(ActivityType(it.sport, it.subSport)),
                        measure.value(it.totals, units),
                        activities(it.totals.activities),
                    )
                }
                .toImmutableList()
        }

        private fun activities(count: Long): AppText =
            AppText.Plural(
                "gear_total_activities",
                count.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
                persistentListOf(AppText.whole(count)),
            )

        private fun sum(a: GearTotals, b: GearTotals) =
            GearTotals(
                activities = a.activities + b.activities,
                movingTime = a.movingTime + b.movingTime,
                distance = a.distance + b.distance,
                elevationGain = a.elevationGain + b.elevationGain,
                elevationLoss = a.elevationLoss + b.elevationLoss,
                days = a.days + b.days,
                dives = if (a.dives == null && b.dives == null) null else (a.dives ?: 0) + (b.dives ?: 0),
                bottomTime = if (a.bottomTime == null && b.bottomTime == null) null else (a.bottomTime ?: 0) + (b.bottomTime ?: 0),
            )

        private fun heroMeasure(main: GearMainTotal): Measure =
            when (main) {
                GearMainTotal.DISTANCE -> Measure.Distance
                GearMainTotal.DAYS_AND_VERTICAL -> Measure.Vertical
                GearMainTotal.DIVES -> Measure.Dives
                GearMainTotal.TIME -> Measure.MovingTime
            }

        /** Every total in the order the figures take them for [main]; the hero's own is skipped by the caller. */
        private fun order(main: GearMainTotal): List<Measure> =
            when (main) {
                GearMainTotal.DISTANCE ->
                    listOf(Measure.Activities, Measure.MovingTime, Measure.Days, Measure.ElevationGain, Measure.Vertical, Measure.Dives)
                GearMainTotal.DAYS_AND_VERTICAL ->
                    listOf(Measure.Days, Measure.Activities, Measure.MovingTime, Measure.Distance, Measure.ElevationGain)
                GearMainTotal.DIVES -> listOf(Measure.Days, Measure.MovingTime, Measure.Distance, Measure.BottomTime, Measure.Activities)
                GearMainTotal.TIME ->
                    listOf(Measure.Activities, Measure.Days, Measure.Distance, Measure.ElevationGain, Measure.Vertical, Measure.Dives)
            }.let { lead -> lead + Measure.entries.filter { it !in lead } }

        /** The three a figure row always has room for, shown even at zero so a new item's ledger isn't empty. */
        private val CORE = setOf(Measure.Activities, Measure.MovingTime, Measure.Days)
    }
}

/** A bar before it is worded: its [year] (the latest folded one when [earlier]) and its [totals]. */
private data class ShownYear(val year: Int, val earlier: Boolean, val totals: GearTotals)

/** One of an item's totals: what it's called, how much of it a [GearTotals] holds, and how that reads in the athlete's units. */
private enum class Measure(val label: AppText) {
    Activities(AppText.named("gear_page_activity_count")),
    MovingTime(AppText.named("gear_page_moving_time")),
    Days(AppText.named("gear_page_days")),
    Distance(AppText.named("gear_page_distance")),
    ElevationGain(AppText.named("gear_page_elevation_gain")),
    Vertical(AppText.named("gear_page_elevation_loss")),
    Dives(AppText.named("gear_page_dives")),
    BottomTime(AppText.named("gear_page_bottom_time"));

    fun amount(totals: GearTotals): Long =
        when (this) {
            Activities -> totals.activities
            MovingTime -> totals.movingTime
            Days -> totals.days
            Distance -> totals.distance
            ElevationGain -> totals.elevationGain
            Vertical -> totals.elevationLoss
            Dives -> totals.dives ?: 0
            BottomTime -> totals.bottomTime ?: 0
        }

    fun value(totals: GearTotals, units: UnitSystem): AppText =
        when (this) {
            Activities -> AppText.whole(totals.activities)
            MovingTime -> GearTexts.hours(totals.movingTime)
            Days -> AppText.whole(totals.days)
            Distance -> GearTexts.distance(totals.distance, units)
            ElevationGain -> StatText.elevation(totals.elevationGain.toDouble(), units)
            Vertical -> StatText.elevation(totals.elevationLoss.toDouble(), units)
            Dives -> AppText.whole(totals.dives ?: 0)
            BottomTime -> AppText.written(StatText.duration(totals.bottomTime ?: 0))
        }
}
