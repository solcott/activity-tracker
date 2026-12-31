package io.github.solcott.activitytracker.app.segment

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.HighlightTexts
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.data.units.UnitConversions
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.ClimbingStyle
import io.github.solcott.activitytracker.lexicon.app.GradeScale
import io.github.solcott.activitytracker.lexicon.app.GradeSystem
import io.github.solcott.activitytracker.lexicon.app.Pyramid
import io.github.solcott.activitytracker.lexicon.app.PyramidGrade
import io.github.solcott.activitytracker.lexicon.app.PyramidKind
import io.github.solcott.activitytracker.lexicon.app.PyramidPeriod
import io.github.solcott.activitytracker.lexicon.app.RouteConsensus
import io.github.solcott.activitytracker.lexicon.app.RouteView
import io.github.solcott.activitytracker.lexicon.app.RouteViewBasic
import io.github.solcott.activitytracker.lexicon.app.SegmentStatus
import io.github.solcott.activitytracker.lexicon.app.Tick
import io.github.solcott.activitytracker.lexicon.app.TickResult
import io.github.solcott.activitytracker.lexicon.app.TickSummary
import io.github.solcott.activitytracker.lexicon.app.TickView
import io.github.solcott.activitytracker.lexicon.app.isBoulder
import io.github.solcott.activitytracker.lexicon.app.isSend
import io.github.solcott.activitytracker.lexicon.app.sends
import kotlin.math.roundToInt
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/** A grade band's heading and its routes, easiest first, in a crag's Routes card and its Crag routes page (climbing/route-records). */
@Immutable data class RouteBand(val heading: AppText, val routes: ImmutableList<RouteViewBasic>)

/** One bar of a route's Grade card: a [grade] climbers said it felt like, how many ([climbers]), its share of the longest bar. */
@Immutable
data class GradeBar(val grade: String, val climbers: Int, val fraction: Double, val given: Boolean, val most: Boolean) {
    /** "5.11c: 7 say", for a screen reader. */
    val spoken: AppText
        get() = AppText.named("route_grade_bar_spoken", AppText.written(grade), RouteTexts.say(climbers))

    /** The count beside the bar ("7 say"). */
    val count: AppText
        get() = RouteTexts.say(climbers)
}

/**
 * A route's Grade card (climbing/route-ticks): the consensus [bars] in the system's order, empty without a consensus, and its [line] ("Most
 * say 5.11c, as given"; "Given 5.11c").
 */
@Immutable
data class GradeCard(val bars: ImmutableList<GradeBar>, val line: AppText) {
    val barCount: Int
        get() = bars.size

    fun barAt(index: Int): GradeBar = bars[index]
}

/** A ticked [route] and its [result], as the Routes strip and Routes card count them. */
@Immutable data class RouteTick(val route: RouteViewBasic, val result: String)

/** A result a tick sheet offers: its value, its label and what it means ("First go, no beta"). */
@Immutable data class ResultChoice(val result: String, val label: AppText, val meaning: AppText)

/** What the apps say about climbing routes and ticks (climbing/route-records, climbing/route-ticks), which both UIs ask by name. */
@Suppress("TooManyFunctions") // One per line of the route sign, rows, Grade card, tick strip and Routes card.
object RouteTexts {
    /** The most routes a crag's Routes card lists before "All N routes". */
    const val CARD_ROUTES = 8

    /** The fewest climbers a consensus is served with. */
    const val CONSENSUS_CLIMBERS = 3

    /** The goes [go] names by ordinal, as many as `segment_rank_ordinals` holds. */
    private const val ORDINAL_GOES = 10

    /** Whether [route] is a boulder problem: bouldering style or a boulder grade system. */
    fun isBoulder(route: RouteViewBasic): Boolean = route.style == ClimbingStyle.BOULDER || GradeSystem.isBoulder(route.gradeSystem)

    /** [view] as the basic view rows and chips take. */
    fun basic(view: RouteView): RouteViewBasic =
        RouteViewBasic(
            uri = view.uri,
            crag = view.crag,
            name = view.record.name,
            style = view.record.style,
            grade = view.record.grade,
            gradeSystem = view.record.gradeSystem,
            length = view.record.length,
            pitches = view.record.pitches,
            status = view.status,
        )

    /** A result's name ("Redpoint"), as written for one this app doesn't know; a boulder problem's redpoint is "Send". */
    fun result(result: String, boulder: Boolean = false): AppText =
        if (boulder && result == TickResult.REDPOINT) {
            AppText.named("tick_result_send")
        } else {
            AppText.Named("tick_result_$result", fallback = AppText.written(result))
        }

    /** What a result means ("First go, no beta"); null for one this app doesn't know. */
    fun meaning(result: String, boulder: Boolean = false): AppText? =
        when {
            boulder && result == TickResult.REDPOINT -> AppText.named("tick_result_send_meaning")
            result in TickResult.all -> AppText.named("tick_result_${result}_meaning")
            else -> null
        }

    /** Whether [result] reads with the send chip's dark outline. */
    fun isSend(result: String): Boolean = TickResult.isSend(result)

    /** The tick sheet's first choices: Onsight, Flash and Redpoint for a route; Flash, Send, Repeat and Attempt for a boulder problem. */
    fun firstChoices(boulder: Boolean): List<ResultChoice> = (if (boulder) BOULDER_RESULTS else FIRST_RESULTS).map { choice(it, boulder) }

    /** The route results More… opens: Pinkpoint, Repeat, Attempt, Top-rope and Follow; none for a boulder problem. */
    fun moreChoices(boulder: Boolean): List<ResultChoice> = if (boulder) emptyList() else MORE_RESULTS.map { choice(it, boulder = false) }

    /** More…'s choice, which opens [moreChoices]. */
    val more: ResultChoice
        get() = ResultChoice("", AppText.named("tick_result_more"), AppText.named("tick_result_more_meaning"))

    /** A grade's chip: the grade as written, or a dash with none. */
    fun gradeChip(grade: String?): AppText = grade?.trim()?.takeIf { it.isNotEmpty() }?.let(AppText::written) ?: StatText.missing

    /** A grade chip read aloud: "Grade 5.11c", or "No grade". */
    fun gradeSpoken(grade: String?): AppText =
        grade?.trim()?.takeIf { it.isNotEmpty() }?.let { AppText.named("route_grade_spoken", AppText.written(it)) }
            ?: AppText.named("route_grade_none_spoken")

    /** A route's length in [units]: "25 m", or "82 ft"; null without a length. */
    fun length(meters: Int?, units: UnitSystem): AppText? = meters?.takeIf { it > 0 }?.let { StatText.elevation(it.toDouble(), units) }

    /**
     * A length typed in [units] (metres, or feet for imperial) as the whole metres a route record holds; null when blank, not a number, or
     * outside 1 m to [RouteViewBasic.MAX_LENGTH].
     */
    fun metersOf(typed: String, units: UnitSystem): Int? {
        val value = typed.trim().toIntOrNull()?.takeIf { it > 0 } ?: return null
        val meters = (value / UnitConversions.toElevationUnit(1.0, units)).roundToInt()
        return meters.takeIf { it in 1..RouteViewBasic.MAX_LENGTH }
    }

    /** "4 pitches", only for more than one. */
    fun pitches(pitches: Int?): AppText? = pitches?.takeIf { it > 1 }?.let { AppText.count("route_pitches", it) }

    /** The style's name ("Sport"), or none for one this app doesn't know. */
    fun style(style: String): AppText? = CragTexts.style(style)

    /** The route sign's kicker: "Sport route · 25 m", "Trad route · 120 m · 4 pitches", "Boulder problem". */
    fun kicker(route: RouteViewBasic, units: UnitSystem): AppText {
        val kind =
            when {
                isBoulder(route) -> AppText.named("route_kind_boulder")
                else -> style(route.style)?.let { AppText.named("route_kind_route", it) } ?: AppText.named("route_kind_route_plain")
            }
        return AppText.dotted(listOfNotNull(kind, length(route.length, units), pitches(route.pitches))) ?: kind
    }

    /** The crag and its area under the route's name ("Left Flank · Red River Gorge"), which opens the crag. */
    fun cragLine(route: RouteViewBasic): AppText =
        AppText.dotted(listOfNotNull(AppText.written(route.crag.name), CragTexts.area(route.crag.climbing)))
            ?: AppText.written(route.crag.name)

    /** A route row's line: style and length (and pitches), "Sport · 20 m"; null with none of them. */
    fun rowLine(route: RouteViewBasic, units: UnitSystem): AppText? =
        AppText.dotted(listOfNotNull(style(route.style), length(route.length, units), pitches(route.pitches)))

    /** What stands before the check icon and [rowBest] on a route row: [line] and the dot after it ("Sport · 20 m · "), or nothing. */
    fun beforeBest(line: AppText?): AppText = AppText.written("").let { end -> line?.let { AppText.dotted(it, end) } ?: end }

    /** The viewer's best result ending a route row ("Flash"), which a check icon leads; null with none. */
    fun rowBest(route: RouteViewBasic, best: String?): AppText? = best?.let { result(it, isBoulder(route)) }

    /** A row's ascents ("22 ascents"); null at none. */
    fun ascents(count: Int?): AppText? = count?.takeIf { it > 0 }?.let { AppText.count("route_row_ascents", it) }

    /** The route sign: the crag's sandstone sign with the grade in its tile, the kicker, the crag line, and Ascents and Climbers. */
    fun sign(view: RouteView, units: UnitSystem): PlaceSign {
        val route = basic(view)
        val grade = route.grade?.trim()?.takeIf { it.isNotEmpty() }
        val figures =
            listOfNotNull(
                view.ascents.takeIf { it > 0 }?.let { SignFigure(AppText.whole(it), AppText.named("route_figure_ascents")) },
                view.climbers.takeIf { it > 0 }?.let { SignFigure(AppText.whole(it), AppText.named("route_figure_climbers")) },
            )
        return PlaceSign(
            look = PlaceSignLook.Crag,
            kicker = kicker(route, units),
            name = route.name,
            status = PlaceSign.statusMark(view.status?.takeIf { it == SegmentStatus.PROPOSED || it == SegmentStatus.DUPLICATE }),
            figures = figures.toImmutableList(),
            grades = SignGrades(isBoulder(route), grade, grade),
            subtitle = cragLine(route),
        )
    }

    /** "7 say", "1 says". */
    fun say(climbers: Int): AppText = AppText.count("route_grade_say", climbers)

    /**
     * The route's Grade card: a bar per grade of [consensus] in the system's order (unknown grades after), the given grade marked, the most
     * said marked, and the line naming it; with no consensus, or under [CONSENSUS_CLIMBERS] climbers, only "Given 5.11c".
     */
    fun gradeCard(given: String?, system: String?, consensus: RouteConsensus?): GradeCard {
        val grades = consensus?.takeIf { it.climbers >= CONSENSUS_CLIMBERS }?.grades.orEmpty().filter { it.climbers > 0 }
        val givenIndex = GradeScale.index(system, given)
        fun isGiven(grade: String) = grade == given || (givenIndex != null && GradeScale.index(system, grade) == givenIndex)
        if (grades.isEmpty()) {
            val line = given?.let { AppText.named("route_grade_given", AppText.written(it)) } ?: AppText.named("route_grade_not_given")
            return GradeCard(persistentListOf(), line)
        }
        val ordered = grades.sortedWith(compareBy(nullsLast()) { GradeScale.index(system, it.grade) })
        val top = ordered.maxOf { it.climbers }
        val most = ordered.first { it.climbers == top }
        val bars = ordered.map { GradeBar(it.grade, it.climbers, it.climbers.toDouble() / top, isGiven(it.grade), it === most) }
        val line =
            when {
                given == null -> AppText.named("route_grade_most_given", AppText.written(most.grade), StatText.missing)
                isGiven(most.grade) -> AppText.named("route_grade_most_as_given", AppText.written(most.grade))
                else -> AppText.named("route_grade_most_given", AppText.written(most.grade), AppText.written(given))
            }
        return GradeCard(bars.toImmutableList(), line)
    }

    /**
     * [routes] in grade bands for a crag's Routes card and Crag routes page: a heading per band of the crag's [system] (5.10, 5.11; V3;
     * 6a), easiest first, then routes in other systems under "Other grades" and ungraded ones under "Ungraded", in the order given.
     */
    fun bands(routes: List<RouteViewBasic>, system: String?): List<RouteBand> {
        val heading = linkedMapOf<String, MutableList<RouteViewBasic>>()
        val other = mutableListOf<RouteViewBasic>()
        val ungraded = mutableListOf<RouteViewBasic>()
        routes.forEach { route ->
            val sameSystem = system == null || route.gradeSystem == null || route.gradeSystem == system
            val band = if (sameSystem) GradeScale.band(route.gradeSystem ?: system, route.grade) else null
            when {
                route.grade.isNullOrBlank() -> ungraded += route
                band == null -> other += route
                else -> heading.getOrPut(band) { mutableListOf() } += route
            }
        }
        return heading.map { (band, list) -> RouteBand(AppText.written(band), list.toImmutableList()) } +
            listOfNotNull(
                other.takeIf { it.isNotEmpty() }?.let { RouteBand(AppText.named("route_crag_other_grades"), it.toImmutableList()) },
                ungraded.takeIf { it.isNotEmpty() }?.let { RouteBand(AppText.named("route_crag_ungraded"), it.toImmutableList()) },
            )
    }

    /** "All 64 routes" ("All 214 problems" at a boulder field). */
    fun all(total: Int, boulderField: Boolean): AppText =
        AppText.count(if (boulderField) "route_crag_all_problems" else "route_crag_all", total)

    /** Whether a crag's routes show style chips: only with routes of two or more styles. */
    fun showsStyleChips(styleCounts: Map<String, Int>): Boolean = styleCounts.count { it.value > 0 } >= 2

    /** A style chip: "Sport 58"; the style as written for one this app doesn't know. */
    fun styleChip(style: String, count: Int): AppText =
        AppText.named("route_crag_style_count", style(style) ?: AppText.written(style), AppText.whole(count))

    /** The grade of the hardest send among [ticks]: in the system most sends are graded in, its highest index; null with no graded send. */
    fun hardestSend(ticks: List<RouteTick>): String? {
        val sends = ticks.filter { TickResult.isSend(it.result) && it.route.grade != null }
        val system = sends.groupingBy { it.route.gradeSystem }.eachCount().maxByOrNull { it.value }?.key
        return sends.filter { it.route.gradeSystem == system }.maxByOrNull { GradeScale.index(system, it.route.grade) ?: -1 }?.route?.grade
    }

    /** The closed Routes strip: "3 routes · hardest 5.11c", "2 routes" with no graded send, or "None". */
    fun stripSummary(ticks: List<RouteTick>): AppText {
        val hardest = hardestSend(ticks)
        return when {
            ticks.isEmpty() -> AppText.named("ticks_strip_none")
            hardest == null -> AppText.count("ticks_strip_count", ticks.size)
            else -> AppText.Plural("ticks_strip_summary", ticks.size, persistentListOf(AppText.whole(ticks.size), AppText.written(hardest)))
        }
    }

    /** A tick's line in the open strip: its result, and the felt grade when it differs from the route's ("Redpoint · felt 5.11b"). */
    fun tickLine(route: RouteViewBasic, tick: Tick): AppText {
        val result = result(tick.result, isBoulder(route))
        val felt = feltOrNull(route, tick) ?: return result
        return AppText.named("ticks_tick_felt", result, AppText.written(felt))
    }

    /** The Felt like value's caption: "Given 5.11c"; null for an ungraded route. */
    fun feltGiven(route: RouteViewBasic): AppText? = route.grade?.let { AppText.named("ticks_sheet_felt_given", AppText.written(it)) }

    /** Whether the tick sheet shows Felt like: only for a route graded in a known system. */
    fun offersFelt(route: RouteViewBasic): Boolean = GradeScale.index(route.gradeSystem, route.grade) != null

    /** The tick sheet's subtitle: "5.11c · Sport · 25 m · Left Flank". */
    fun sheetLine(route: RouteViewBasic, units: UnitSystem): AppText =
        AppText.dotted(
            listOfNotNull(
                route.grade?.let(AppText::written),
                style(route.style),
                length(route.length, units),
                AppText.written(route.crag.name),
            ),
        ) ?: AppText.written(route.crag.name)

    /**
     * Which go a send took, from its second on ("2nd go", "Go 14"); null for a first go, any other result or a count the AppView didn't
     * serve.
     */
    fun go(go: Int?): AppText? =
        when {
            go == null || go < 2 -> null
            go <= ORDINAL_GOES -> AppText.named("ticks_go_ordinal", AppText.named("segment_rank_ordinals_${go - 1}"))
            else -> AppText.named("ticks_go_number", AppText.whole(go))
        }

    /**
     * The badge under [tick]'s line on the Routes card when it is its athlete's new hardest send (climbing/route-ticks); null otherwise.
     */
    fun cardBadge(tick: TickView): AppText? = HighlightTexts.hardestSend.takeIf { tick.hardestYet == true }

    /**
     * An activity Routes card row's line: the go, the felt grade and the note ("2nd go · felt 5.11b · “Clipped the chains at last”"); null
     * with none.
     */
    fun cardLine(tick: TickView): AppText? {
        val go = go(tick.go)
        val felt = feltOrNull(tick.route, tick.tick)?.let { AppText.named("activity_routes_felt", AppText.written(it)) }
        val note = tick.tick.note?.trim()?.takeIf { it.isNotEmpty() }?.let { AppText.named("activity_routes_quoted", AppText.written(it)) }
        return AppText.dotted(listOfNotNull(go, felt, note))
    }

    /** An activity's ticks for its Routes card: hardest first (by grade index in each system, sends before others), then as climbed. */
    fun cardOrder(ticks: List<TickView>): List<TickView> = hardestFirst(ticks.map { RouteTick(it.route, it.tick.result) }).map { ticks[it] }

    /**
     * The indices of [ticks] hardest first, as the Routes card and the form's Routes strip list them: by grade index in each system, sends
     * before others, then as climbed.
     */
    fun hardestFirst(ticks: List<RouteTick>): List<Int> =
        ticks.indices.sortedWith(
            compareByDescending<Int> { GradeScale.index(ticks[it].route.gradeSystem, ticks[it].route.grade) ?: -1 }
                .thenByDescending { TickResult.isSend(ticks[it].result) }
                .thenBy { it },
        )

    /** The Routes card's figures: Routes, Hardest send (with a send) and New (above zero). */
    fun cardFigures(ticks: List<TickView>): List<SignFigure> {
        val hardest = hardestSend(ticks.map { RouteTick(it.route, it.tick.result) })
        val new = ticks.count { it.firstSend }
        return listOfNotNull(
            SignFigure(AppText.whole(ticks.size), AppText.named("activity_routes_figure_routes")),
            hardest?.let { SignFigure(AppText.written(it), AppText.named("activity_routes_figure_hardest")) },
            new.takeIf { it > 0 }?.let { SignFigure(AppText.whole(it), AppText.named("activity_routes_figure_new")) },
        )
    }

    /** A feed card's Hardest figure from its tick summary, with a graded send; null otherwise, so the sport's figures show. */
    fun cardHardest(summary: TickSummary?): SignFigure? =
        summary?.takeIf { it.sends > 0 }?.hardestGrade?.let { SignFigure(AppText.written(it), AppText.named("card_figure_hardest")) }

    /** A feed card's Routes figure from its tick summary; null without one. */
    fun cardRoutes(summary: TickSummary?): SignFigure? =
        summary?.takeIf { it.sends > 0 }?.let { SignFigure(AppText.whole(it.count), AppText.named("card_figure_routes")) }

    /** A grade system's name ("YDS"); as written for one this app doesn't know. */
    fun system(system: String): AppText = AppText.Named("grade_system_$system", fallback = AppText.written(system))

    /** Every result that is a send, for tests and for both UIs' outline choice. */
    val sendResults: Set<String>
        get() = TickResult.sends

    /** A pyramid's figures: Hardest, Sends and Most at (the grade with the most routes); Hardest and Most at left out with no grade. */
    fun pyramidFigures(pyramid: Pyramid): List<SignFigure> {
        val most = pyramid.grades.filter { it.routes.isNotEmpty() }.sortedByDescending { it.index }.maxByOrNull { it.routes.size }?.grade
        return listOfNotNull(
            pyramid.hardest?.let { SignFigure(AppText.written(it), AppText.named("pyramid_figure_hardest")) },
            SignFigure(AppText.whole(pyramid.sends), AppText.named("pyramid_figure_sends")),
            most?.let { SignFigure(AppText.written(it), AppText.named("pyramid_figure_most")) },
        )
    }

    /** A pyramid grade's line under the chart: "5.11c · 5 routes". */
    fun pyramidGrade(grade: PyramidGrade): AppText =
        AppText.Plural(
            "pyramid_grade_routes",
            grade.routes.size,
            persistentListOf(AppText.written(grade.grade), AppText.whole(grade.routes.size)),
        )

    /** The pyramid's kind chip: Routes or Boulders. */
    fun pyramidKind(kind: String): AppText = AppText.named(if (kind == PyramidKind.BOULDERS) "pyramid_boulders" else "pyramid_routes")

    /** The pyramid's period: 12 months or All time. */
    fun pyramidPeriod(period: String): AppText =
        AppText.named(if (period == PyramidPeriod.ALL) "pyramid_period_all" else "pyramid_period_year")

    /**
     * The profile's Climbing card figures: the hardest route and the hardest boulder among [pyramids] (each the hardest in its kind's
     * system with the most sends), each left out without one.
     */
    fun climbingFigures(pyramids: List<Pyramid>): List<SignFigure> =
        listOfNotNull(
            leading(pyramids, PyramidKind.ROUTES)?.hardest?.let {
                SignFigure(AppText.written(it), AppText.named("profile_climbing_hardest_route"))
            },
            leading(pyramids, PyramidKind.BOULDERS)?.hardest?.let {
                SignFigure(AppText.written(it), AppText.named("profile_climbing_hardest_boulder"))
            },
        )

    /** The pyramid of [kind] with the most sends, the one a chip shows first; null with none. */
    fun leading(pyramids: List<Pyramid>, kind: String): Pyramid? =
        pyramids.filter { it.kind == kind && it.sends > 0 }.maxByOrNull { it.sends }

    /** The Climbing card's line: "47 sends in 12 months". */
    fun climbingSends(pyramids: List<Pyramid>): AppText = AppText.count("profile_climbing_sends", pyramids.sumOf { it.sends })

    /** A known result's choice; every result the sheet offers is in [TickResult.all], so it has a meaning. */
    private fun choice(value: String, boulder: Boolean): ResultChoice =
        ResultChoice(value, result(value, boulder), meaning(value, boulder) ?: AppText.written(""))

    private fun feltOrNull(route: RouteViewBasic, tick: Tick): String? {
        val felt = tick.feltGrade?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val same =
            felt == route.grade ||
                (GradeScale.index(route.gradeSystem, felt)?.let { it == GradeScale.index(route.gradeSystem, route.grade) } == true)
        return felt.takeUnless { same }
    }

    private val FIRST_RESULTS = persistentListOf(TickResult.ONSIGHT, TickResult.FLASH, TickResult.REDPOINT)
    private val MORE_RESULTS =
        persistentListOf(TickResult.PINKPOINT, TickResult.REPEAT, TickResult.ATTEMPT, TickResult.TOP_ROPE, TickResult.FOLLOW)
    private val BOULDER_RESULTS = persistentListOf(TickResult.FLASH, TickResult.REDPOINT, TickResult.REPEAT, TickResult.ATTEMPT)
}
