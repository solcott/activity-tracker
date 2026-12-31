package io.github.solcott.activitytracker.app.segment

import io.github.solcott.activitytracker.app.chart.PyramidChart
import io.github.solcott.activitytracker.app.record.TickRow
import io.github.solcott.activitytracker.app.record.TicksField
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.app.ClimbingStyle
import io.github.solcott.activitytracker.lexicon.app.ConsensusGrade
import io.github.solcott.activitytracker.lexicon.app.GradeSystem
import io.github.solcott.activitytracker.lexicon.app.Pyramid
import io.github.solcott.activitytracker.lexicon.app.PyramidGrade
import io.github.solcott.activitytracker.lexicon.app.PyramidKind
import io.github.solcott.activitytracker.lexicon.app.PyramidRoute
import io.github.solcott.activitytracker.lexicon.app.RouteConsensus
import io.github.solcott.activitytracker.lexicon.app.RouteViewBasic
import io.github.solcott.activitytracker.lexicon.app.SiteClimbing
import io.github.solcott.activitytracker.lexicon.app.SiteViewBasic
import io.github.solcott.activitytracker.lexicon.app.Tick
import io.github.solcott.activitytracker.lexicon.app.TickResult
import io.github.solcott.activitytracker.lexicon.app.TickView
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.collections.immutable.persistentListOf

/** What the apps say of routes and ticks (climbing/route-records, climbing/route-ticks). */
class RouteTextsTest {
    private val crag =
        SiteViewBasic(
            AtUri("at://did:plc:i/app.activitytracker.feed.site/lf"),
            kind = "crag",
            name = "Left Flank",
            climbing = SiteClimbing(area = "Red River Gorge"),
        )

    private fun route(
        name: String,
        grade: String?,
        style: String = ClimbingStyle.SPORT,
        system: String? = GradeSystem.YDS,
        length: Int? = 20,
    ) =
        RouteViewBasic(
            AtUri("at://did:plc:i/app.activitytracker.feed.route/${name.hashCode()}"),
            crag = crag,
            name = name,
            style = style,
            grade = grade,
            gradeSystem = system,
            length = length,
        )

    private val snyder = route("Return of Chris Snyder", "5.11c", length = 25)
    private val burrito = route("Breakfast Burrito", "5.10d")
    private val mary = route("Bathtub Mary", "5.10a")

    private fun dot(vararg texts: AppText) = AppText.dotted(texts.toList())!!

    @Test
    fun theSignsKickerNamesTheStyleAndLengthOrABoulderProblem() {
        val sport = AppText.named("route_kind_route", AppText.named("climbing_style_sport"))
        assertEquals(dot(sport, StatText.elevation(25.0, UnitSystem.Metric)), RouteTexts.kicker(snyder, UnitSystem.Metric))
        val problem = route("Mercy", "V4", ClimbingStyle.BOULDER, GradeSystem.V_SCALE, null)
        assertEquals(AppText.named("route_kind_boulder"), RouteTexts.kicker(problem, UnitSystem.Metric))
        assertEquals(dot(AppText.written("Left Flank"), AppText.written("Red River Gorge")), RouteTexts.cragLine(snyder))
    }

    @Test
    fun aRowReadsStyleAndLengthThenTheBestResultAfterACheck() {
        val line = dot(AppText.named("climbing_style_sport"), StatText.elevation(20.0, UnitSystem.Metric))
        assertEquals(line, RouteTexts.rowLine(burrito, UnitSystem.Metric))
        assertEquals(dot(line, AppText.written("")), RouteTexts.beforeBest(line))
        assertEquals(AppText.written(""), RouteTexts.beforeBest(null))
        assertEquals(AppText.Named("tick_result_flash", fallback = AppText.written("flash")), RouteTexts.rowBest(burrito, TickResult.FLASH))
        assertEquals(null, RouteTexts.rowBest(burrito, null))
    }

    @Test
    fun aSendsGoIsNamedFromTheSecondOn() {
        assertEquals(null, RouteTexts.go(null))
        assertEquals(null, RouteTexts.go(1))
        assertEquals(AppText.named("ticks_go_ordinal", AppText.named("segment_rank_ordinals_1")), RouteTexts.go(2))
        assertEquals(AppText.named("ticks_go_ordinal", AppText.named("segment_rank_ordinals_9")), RouteTexts.go(10))
        assertEquals(AppText.named("ticks_go_number", AppText.whole(11)), RouteTexts.go(11))
    }

    @Test
    fun anUngradedRoutesChipIsADash() {
        assertEquals(AppText.named("value_missing"), RouteTexts.gradeChip(null))
        assertEquals(AppText.written("5.11c"), RouteTexts.gradeChip("5.11c"))
    }

    @Test
    fun twelveClimbersMostSayTheGivenGrade() {
        val consensus =
            RouteConsensus(
                climbers = 12,
                grades =
                    listOf(
                        ConsensusGrade("5.11d", climbers = 2),
                        ConsensusGrade("5.11b", climbers = 3),
                        ConsensusGrade("5.11c", climbers = 7),
                    ),
            )
        val card = RouteTexts.gradeCard("5.11c", GradeSystem.YDS, consensus)
        assertEquals(listOf("5.11b", "5.11c", "5.11d"), card.bars.map { it.grade })
        assertEquals(listOf(false, true, false), card.bars.map { it.most })
        assertEquals(listOf(false, true, false), card.bars.map { it.given })
        assertEquals(AppText.named("route_grade_most_as_given", AppText.written("5.11c")), card.line)
    }

    @Test
    fun mostSayingAnotherGradeNamesBoth() {
        val consensus =
            RouteConsensus(climbers = 4, grades = listOf(ConsensusGrade("5.11b", climbers = 3), ConsensusGrade("5.11c", climbers = 1)))
        val card = RouteTexts.gradeCard("5.11c", GradeSystem.YDS, consensus)
        assertEquals(AppText.named("route_grade_most_given", AppText.written("5.11b"), AppText.written("5.11c")), card.line)
    }

    @Test
    fun twoClimbersShowOnlyTheGivenGrade() {
        val card =
            RouteTexts.gradeCard(
                "5.11c",
                GradeSystem.YDS,
                RouteConsensus(climbers = 2, grades = listOf(ConsensusGrade("5.11c", climbers = 2))),
            )
        assertTrue(card.bars.isEmpty())
        assertEquals(AppText.named("route_grade_given", AppText.written("5.11c")), card.line)
    }

    @Test
    fun routesFallIntoGradeBandsEasiestFirstThenOtherSystemsAndUngraded() {
        val french = route("Pilier", "6a", system = GradeSystem.FRENCH)
        val bare = route("Unknown", null)
        val bands = RouteTexts.bands(listOf(mary, burrito, snyder, french, bare), GradeSystem.YDS)
        assertEquals(
            listOf(
                AppText.written("5.10"),
                AppText.written("5.11"),
                AppText.named("route_crag_other_grades"),
                AppText.named("route_crag_ungraded"),
            ),
            bands.map { it.heading },
        )
        assertEquals(listOf(mary, burrito), bands.first().routes)
    }

    @Test
    fun styleChipsShowOnlyWithTwoStyles() {
        assertTrue(!RouteTexts.showsStyleChips(mapOf(ClimbingStyle.SPORT to 12)))
        assertTrue(RouteTexts.showsStyleChips(mapOf(ClimbingStyle.SPORT to 58, ClimbingStyle.TRAD to 6)))
    }

    @Test
    fun theClosedStripCountsTicksAndNamesTheHardestSend() {
        val ticks =
            listOf(RouteTick(mary, TickResult.ONSIGHT), RouteTick(burrito, TickResult.FLASH), RouteTick(snyder, TickResult.REDPOINT))
        assertEquals(
            AppText.Plural(
                "ticks_strip_summary",
                3,
                kotlinx.collections.immutable.persistentListOf(AppText.whole(3), AppText.written("5.11c")),
            ),
            RouteTexts.stripSummary(ticks),
        )
        assertEquals(AppText.named("ticks_strip_none"), RouteTexts.stripSummary(emptyList()))
        assertEquals(AppText.count("ticks_strip_count", 1), RouteTexts.stripSummary(listOf(RouteTick(snyder, TickResult.ATTEMPT))))
    }

    @Test
    fun aTickFeltSofterReadsItsResultAndFeltGrade() {
        val tick = Tick(StrongRef(snyder.uri, Cid("bafy")), result = TickResult.REDPOINT, feltGrade = "5.11b")
        assertEquals(
            AppText.named(
                "ticks_tick_felt",
                AppText.Named("tick_result_redpoint", fallback = AppText.written("redpoint")),
                AppText.written("5.11b"),
            ),
            RouteTexts.tickLine(snyder, tick),
        )
        val asGiven = tick.copy(feltGrade = "5.11c")
        assertEquals(AppText.Named("tick_result_redpoint", fallback = AppText.written("redpoint")), RouteTexts.tickLine(snyder, asGiven))
    }

    @Test
    fun aBoulderProblemOffersFlashSendRepeatAndAttempt() {
        assertEquals(
            listOf(TickResult.FLASH, TickResult.REDPOINT, TickResult.REPEAT, TickResult.ATTEMPT),
            RouteTexts.firstChoices(boulder = true).map { it.result },
        )
        assertEquals(AppText.named("tick_result_send"), RouteTexts.firstChoices(boulder = true)[1].label)
        assertTrue(RouteTexts.moreChoices(boulder = true).isEmpty())
        assertEquals(listOf(TickResult.ONSIGHT, TickResult.FLASH, TickResult.REDPOINT), RouteTexts.firstChoices(false).map { it.result })
        assertEquals(5, RouteTexts.moreChoices(false).size)
    }

    @Test
    fun anUnknownResultReadsAsWrittenAndIsNoSend() {
        assertEquals("dogged", (RouteTexts.result("dogged") as AppText.Named).fallback.let { (it as AppText.Written).text })
        assertTrue(!RouteTexts.isSend("dogged"))
        assertTrue(!RouteTexts.isSend(TickResult.ATTEMPT))
        assertTrue(RouteTexts.isSend(TickResult.REPEAT))
    }

    @Test
    fun theRoutesCardOrdersHardestFirstAndCountsNewSends() {
        fun view(route: RouteViewBasic, result: String, first: Boolean) =
            TickView(Tick(StrongRef(route.uri, Cid("bafy")), result = result), route = route, firstSend = first)
        val ticks =
            listOf(view(mary, TickResult.ONSIGHT, false), view(burrito, TickResult.FLASH, true), view(snyder, TickResult.REDPOINT, true))
        assertEquals(listOf(snyder, burrito, mary), RouteTexts.cardOrder(ticks).map { it.route })
        val figures = RouteTexts.cardFigures(ticks)
        assertEquals(listOf(AppText.whole(3), AppText.written("5.11c"), AppText.whole(2)), figures.map { it.value })
        val noSends = RouteTexts.cardFigures(listOf(view(mary, TickResult.ATTEMPT, false)))
        assertEquals(1, noSends.size)
    }

    /** The form's Routes strip lists its ticks as the Routes card does, hardest first, each keeping its index in the field. */
    @Test
    fun theTicksStripListsHardestFirst() {
        fun row(route: RouteViewBasic, result: String) = TickRow(Tick(StrongRef(route.uri, Cid("bafy")), result = result), route)
        val field =
            TicksField(
                persistentListOf(row(mary, TickResult.ONSIGHT), row(burrito, TickResult.FLASH), row(snyder, TickResult.REDPOINT)),
            )
        assertEquals(listOf(snyder, burrito, mary), field.shown.map { it.row.route })
        assertEquals(listOf(2, 1, 0), field.shown.map { it.index })
    }

    @Test
    fun aPyramidFoldsTheEasierGradesPastEight() {
        val grades =
            (0 until 11).map { i ->
                PyramidGrade(
                    "g$i",
                    index = i,
                    routes = List(i + 1) { PyramidRoute(mary, result = "flash", startedOn = "2026-01-01", activity = mary.uri) },
                )
            }
        val chart =
            PyramidChart.of(Pyramid(PyramidKind.ROUTES, gradeSystem = GradeSystem.YDS, sends = 66, grades = grades, hardest = "g10"))
        assertEquals(8, chart.bars.size)
        assertEquals("g10", chart.bars.first().grade)
        assertNull(chart.bars.last().grade)
        assertEquals(AppText.named("pyramid_easier"), chart.bars.last().label)
        assertEquals(1 + 2 + 3 + 4, chart.bars.last().count)
        assertEquals(
            AppText.Plural("pyramid_description", 66, persistentListOf(AppText.whole(66), AppText.written("g10"), AppText.written("g10"))),
            chart.description,
        )
    }

    /** "All 64 routes", and one route said as one. */
    @Test
    fun allCountsItsRoutesAsAPlural() {
        assertEquals(AppText.Plural("route_crag_all", 1, persistentListOf(AppText.whole(1))), RouteTexts.all(1, boulderField = false))
        assertEquals(AppText.count("route_crag_all_problems", 214), RouteTexts.all(214, boulderField = true))
    }

    /** A row's ascents read "22 ascents"; none at none. */
    @Test
    fun aRowsAscentsSayWhatTheyCount() {
        assertEquals(AppText.count("route_row_ascents", 22), RouteTexts.ascents(22))
        assertEquals(AppText.count("route_row_ascents", 1), RouteTexts.ascents(1))
        assertNull(RouteTexts.ascents(0))
        assertNull(RouteTexts.ascents(null))
    }

    /** A route's length in the viewer's units: "25 m", or "82 ft"; none without one. */
    @Test
    fun aLengthFollowsTheViewersUnits() {
        assertEquals(StatText.elevation(25.0, UnitSystem.Metric), RouteTexts.length(25, UnitSystem.Metric))
        assertEquals(StatText.elevation(25.0, UnitSystem.Imperial), RouteTexts.length(25, UnitSystem.Imperial))
        assertEquals(AppText.named("unit_elevation_ft", AppText.written("82")), RouteTexts.length(25, UnitSystem.Imperial))
        assertNull(RouteTexts.length(null, UnitSystem.Imperial))
        assertNull(RouteTexts.length(0, UnitSystem.Metric))
    }

    /** A typed length in the athlete's units, as whole metres: 100 ft is 30 m; nothing outside 1 m to the most a route may be. */
    @Test
    fun aTypedLengthIsSavedInWholeMetres() {
        assertEquals(30, RouteTexts.metersOf("100", UnitSystem.Imperial))
        assertEquals(30, RouteTexts.metersOf("30", UnitSystem.Metric))
        assertNull(RouteTexts.metersOf("", UnitSystem.Metric))
        assertNull(RouteTexts.metersOf("0", UnitSystem.Metric))
        assertNull(RouteTexts.metersOf("9999", UnitSystem.Imperial), "over the longest route")
    }
}
