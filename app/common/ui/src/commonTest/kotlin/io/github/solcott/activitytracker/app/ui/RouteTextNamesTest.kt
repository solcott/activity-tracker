package io.github.solcott.activitytracker.app.ui

import io.github.solcott.activitytracker.app.chart.PyramidChart
import io.github.solcott.activitytracker.app.segment.RouteTexts
import io.github.solcott.activitytracker.app.segment.RouteTick
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.allPluralStringResources
import io.github.solcott.activitytracker.composeApp.resources.allStringResources
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.app.ClimbingStyle
import io.github.solcott.activitytracker.lexicon.app.ConsensusGrade
import io.github.solcott.activitytracker.lexicon.app.GradeSystem
import io.github.solcott.activitytracker.lexicon.app.Pyramid
import io.github.solcott.activitytracker.lexicon.app.PyramidGrade
import io.github.solcott.activitytracker.lexicon.app.PyramidKind
import io.github.solcott.activitytracker.lexicon.app.PyramidPeriod
import io.github.solcott.activitytracker.lexicon.app.PyramidRoute
import io.github.solcott.activitytracker.lexicon.app.RouteConsensus
import io.github.solcott.activitytracker.lexicon.app.RouteViewBasic
import io.github.solcott.activitytracker.lexicon.app.SiteViewBasic
import io.github.solcott.activitytracker.lexicon.app.Tick
import io.github.solcott.activitytracker.lexicon.app.TickResult
import io.github.solcott.activitytracker.lexicon.app.TickSummary
import io.github.solcott.activitytracker.lexicon.app.TickView
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import kotlin.test.Test
import kotlin.test.assertTrue

/** Every string the route and tick texts choose exists (climbing/route-records, climbing/route-ticks; dev/shared-display-text). */
class RouteTextNamesTest {
    private val crag = SiteViewBasic(AtUri("at://did:plc:i/app.activitytracker.feed.site/lf"), kind = "crag", name = "Left Flank")
    private val route =
        RouteViewBasic(
            AtUri("at://did:plc:i/app.activitytracker.feed.route/r"),
            crag = crag,
            name = "Return of Chris Snyder",
            style = ClimbingStyle.SPORT,
            grade = "5.11c",
            gradeSystem = GradeSystem.YDS,
            length = 25,
            pitches = 2,
        )
    private val boulder = route.copy(style = ClimbingStyle.BOULDER, grade = "V4", gradeSystem = GradeSystem.V_SCALE)
    private val tick = Tick(StrongRef(route.uri, Cid("bafy")), result = TickResult.REDPOINT, feltGrade = "5.11b", note = "Clipped")
    private val tickView = TickView(tick, route = route, firstSend = true)
    private val pyramid =
        Pyramid(
            kind = PyramidKind.ROUTES,
            gradeSystem = GradeSystem.YDS,
            sends = 1,
            grades =
                listOf(
                    PyramidGrade(
                        "5.11c",
                        index = 46,
                        routes = listOf(PyramidRoute(route, result = "flash", startedOn = "2026-05-01", activity = route.uri)),
                    ),
                ),
            hardest = "5.11c",
        )

    private fun consensus(grade: String) = RouteConsensus(climbers = 3, grades = listOf(ConsensusGrade(grade, climbers = 3)))

    @Test
    fun everyStyleResultAndSystemNamesAString() {
        assertAllExist(
            ClimbingStyle.all.mapNotNull(RouteTexts::style) +
                TickResult.all.flatMap { listOfNotNull(RouteTexts.result(it), RouteTexts.meaning(it)) } +
                listOf(true, false).flatMap { b ->
                    (RouteTexts.firstChoices(b) + RouteTexts.moreChoices(b)).flatMap { listOf(it.label, it.meaning) }
                } +
                listOf(RouteTexts.more.label, RouteTexts.more.meaning, RouteTexts.result(TickResult.REDPOINT, boulder = true)) +
                GradeSystem.all.map(RouteTexts::system),
        )
    }

    @Test
    fun everyRouteLineAndGradeCardNamesAString() {
        assertAllExist(
            listOf(route, boulder, route.copy(style = "slab", grade = null)).flatMap {
                UnitSystem.entries.flatMap { units ->
                    listOfNotNull(
                        RouteTexts.kicker(it, units),
                        RouteTexts.rowLine(it, units),
                        RouteTexts.beforeBest(RouteTexts.rowLine(it, units)),
                        RouteTexts.rowBest(it, TickResult.FLASH),
                        RouteTexts.length(30, units),
                    )
                } + listOf(RouteTexts.gradeChip(it.grade), RouteTexts.gradeSpoken(it.grade))
            } +
                listOf(
                    RouteTexts.gradeCard("5.11c", GradeSystem.YDS, consensus("5.11c")).line,
                    RouteTexts.gradeCard("5.11c", GradeSystem.YDS, consensus("5.11b")).line,
                    RouteTexts.gradeCard(null, GradeSystem.YDS, consensus("5.11b")).line,
                    RouteTexts.gradeCard("5.11c", GradeSystem.YDS, null).line,
                    RouteTexts.gradeCard(null, null, null).line,
                    RouteTexts.gradeCard("5.11c", GradeSystem.YDS, consensus("5.11c")).bars.first().spoken,
                    RouteTexts.all(64, false),
                    RouteTexts.all(64, true),
                    RouteTexts.styleChip(ClimbingStyle.SPORT, 58),
                ) +
                RouteTexts.bands(listOf(route, boulder, route.copy(grade = null)), GradeSystem.YDS).map { it.heading },
        )
    }

    @Test
    fun everyTickCardAndPyramidTextNamesAString() {
        val empty = pyramid.copy(grades = emptyList(), sends = 0, hardest = null)
        val summary = TickSummary(1, sends = 1, firstSends = 1, hardestGrade = "5.11c")
        assertAllExist(
            listOf(
                RouteTexts.stripSummary(emptyList()),
                RouteTexts.stripSummary(listOf(RouteTick(route, TickResult.ATTEMPT))),
                RouteTexts.stripSummary(listOf(RouteTick(route, TickResult.FLASH))),
                RouteTexts.tickLine(route, tick),
                RouteTexts.sheetLine(route, UnitSystem.Imperial),
                RouteTexts.pyramidGrade(pyramid.grades.first()),
                RouteTexts.pyramidKind(PyramidKind.ROUTES),
                RouteTexts.pyramidKind(PyramidKind.BOULDERS),
                RouteTexts.pyramidPeriod(PyramidPeriod.YEAR),
                RouteTexts.pyramidPeriod(PyramidPeriod.ALL),
                RouteTexts.climbingSends(listOf(pyramid)),
                PyramidChart.of(pyramid).description,
                PyramidChart.of(empty).description,
            ) +
                listOfNotNull(RouteTexts.feltGiven(route), RouteTexts.cardLine(tickView), RouteTexts.go(2), RouteTexts.go(14)) +
                (RouteTexts.cardFigures(listOf(tickView)) +
                        RouteTexts.pyramidFigures(pyramid) +
                        RouteTexts.climbingFigures(listOf(pyramid)))
                    .map { it.label } +
                PyramidChart.of(pyramid).bars.map { it.spoken } +
                listOfNotNull(RouteTexts.cardHardest(summary), RouteTexts.cardRoutes(summary)).map { it.label },
        )
    }

    @Test
    fun everyFormAndPageLabelNamesAString() {
        assertAllExist(LABELS.map { AppText.named(it) })
    }

    private fun assertAllExist(texts: List<AppText>) {
        val missing =
            texts.flatMap(::names).distinct().filterNot {
                it in Res.allStringResources || it in Res.allPluralStringResources || isStringArrayItem(it)
            }
        assertTrue(missing.isEmpty(), "No string for $missing")
    }

    private fun names(text: AppText): List<String> =
        when (text) {
            is AppText.Written,
            is AppText.Zone,
            is AppText.Time -> emptyList()
            is AppText.Named -> listOf(text.name) + text.args.flatMap(::names)
            is AppText.Plural -> listOf(text.name) + text.args.flatMap(::names)
        }

    private companion object {
        val LABELS =
            listOf(
                "ticks_strip_title",
                "ticks_strip_add",
                "ticks_sheet_result",
                "ticks_sheet_felt",
                "ticks_sheet_felt_easier",
                "ticks_sheet_felt_harder",
                "ticks_sheet_note",
                "ticks_sheet_add",
                "ticks_sheet_remove",
                "ticks_add_title",
                "ticks_add_search",
                "ticks_add_crag_routes",
                "edit_change_routes",
                "detail_category_ticks",
                "detail_category_ticks_help",
                "activity_routes_card",
                "route_grade_card",
                "route_ascents_card",
                "route_ascents_none",
                "route_ascent_you",
                "route_crag_routes",
                "route_crag_style_all",
                "route_crag_none",
                "route_crag_search",
                "route_crag_search_hint",
                "route_crag_no_results",
                "route_crag_routes_title",
                "route_create_title",
                "route_create_missing",
                "route_create_name",
                "route_create_style",
                "route_create_grade",
                "route_create_grade_system",
                "route_create_length",
                "route_create_pitches",
                "route_create_crag",
                "route_create_publishes",
                "route_create_publish",
                "route_create_duplicate",
                "route_create_tick_instead",
                "route_create_public",
                "pyramid_title",
                "pyramid_caption",
                "pyramid_system",
                "profile_climbing_card",
            )
    }
}
