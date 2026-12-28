package io.github.solcott.activitytracker.app.segment

import io.github.solcott.activitytracker.app.record.CragEvent
import io.github.solcott.activitytracker.app.record.CragField
import io.github.solcott.activitytracker.app.record.CragOption
import io.github.solcott.activitytracker.app.record.CragSource
import io.github.solcott.activitytracker.app.record.CragStripTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.ClimbingStyle
import io.github.solcott.activitytracker.lexicon.app.SiteClimbing
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.collections.immutable.persistentListOf

/** The crag's texts (sites/crags): Left Flank, a boulder field, and a crag OSM gives no grades or area. */
class CragTextsTest {
    private val leftFlank =
        SiteClimbing(
            styles = listOf(ClimbingStyle.SPORT, ClimbingStyle.TRAD),
            routes = 142,
            gradeSystem = "yds_class",
            gradeMin = "5.10a",
            gradeMax = "5.13d",
            rock = "sandstone",
            area = "Red River Gorge",
        )
    private val horsePens = SiteClimbing(styles = listOf(ClimbingStyle.BOULDER), routes = 230, gradeMin = "V0", gradeMax = "V9")
    private val noGrades = SiteClimbing(styles = listOf(ClimbingStyle.TRAD))

    private val sport = AppText.named("climbing_style_sport")
    private val trad = AppText.named("climbing_style_trad")
    private val crag = AppText.named("crag_site_kind")

    @Test
    fun theRoutesFigureNamesWhereItsCountIsFrom() {
        // Recorded routes lead; OpenStreetMap's larger count is named beside it, so 64 and 142 aren't two unexplained numbers.
        assertEquals(
            AppText.named("crag_routes_in_osm", AppText.count("crag_route_count", 142)),
            CragTexts.routesSource(leftFlank, activeRoutes = 64),
        )
        assertNull(CragTexts.routesSource(leftFlank.copy(routes = 64), activeRoutes = 64))
        assertNull(CragTexts.routesSource(leftFlank.copy(routes = 30), activeRoutes = 64))
        // With no recorded route the one count is OpenStreetMap's, and says so.
        assertEquals(
            AppText.named("crag_routes_in_osm", AppText.count("crag_route_count", 142)),
            CragTexts.routesSource(leftFlank, activeRoutes = 0),
        )
        assertNull(CragTexts.routesSource(leftFlank.copy(routes = null), activeRoutes = 0))
    }

    @Test
    fun leftFlankReadsItsStylesGradesRoutesAndArea() {
        assertEquals(AppText.dotted(sport, trad, crag), CragTexts.kicker(leftFlank))
        assertEquals(AppText.dotted(sport, trad, crag, AppText.written("Red River Gorge")), CragTexts.rowLine(leftFlank))
        assertEquals(SignGrades(boulder = false, low = "5.10a", high = "5.13d"), CragTexts.grades(leftFlank))
        assertEquals(AppText.written("5.10a–5.13d"), CragTexts.range(leftFlank))
        assertEquals(AppText.count("crag_route_count", 142), CragTexts.routeCount(leftFlank))
        // Its route records count once it has any active, as on the sign; none falls back to OSM's count.
        assertEquals(AppText.count("crag_route_count", 8), CragTexts.routeCount(leftFlank, activeRoutes = 8))
        assertEquals(AppText.count("crag_route_count", 142), CragTexts.routeCount(leftFlank, activeRoutes = 0))
        assertEquals(AppText.named("crag_figure_routes"), CragTexts.routesLabel(leftFlank))
        assertEquals(AppText.named("crag_about_rock", AppText.written("sandstone")), CragTexts.rock(leftFlank))
        assertFalse(CragTexts.isBoulderField(leftFlank))
    }

    @Test
    fun aBoulderFieldReadsBoulderingAndProblems() {
        assertTrue(CragTexts.isBoulderField(horsePens))
        assertEquals(AppText.named("crag_kind_bouldering"), CragTexts.kicker(horsePens))
        assertEquals(AppText.named("crag_kind_bouldering"), CragTexts.rowLine(horsePens), "no area, so the kicker alone")
        assertEquals(AppText.count("crag_problem_count", 230), CragTexts.routeCount(horsePens))
        assertEquals(AppText.named("crag_figure_problems"), CragTexts.routesLabel(horsePens))
        assertTrue(CragTexts.grades(horsePens).boulder)
    }

    @Test
    fun aCragWithNoGradesShowsTheGlyphAlone() {
        val grades = CragTexts.grades(noGrades)
        assertNull(grades.low)
        assertNull(grades.high)
        assertNull(CragTexts.range(noGrades))
        assertNull(CragTexts.routeCount(noGrades))
        assertNull(CragTexts.area(noGrades))
        assertEquals(AppText.dotted(trad, crag), CragTexts.kicker(noGrades))
        assertEquals(crag, CragTexts.kicker(null))
    }

    @Test
    fun theStripReadsWhereItsChoiceCameFrom() {
        val left = CragOption("at://crag/left", "Left Flank", distance = 40, fromTrack = true)
        val driveBy = CragOption("at://crag/driveby", "Drive-By Crag", distance = 310)
        val name = AppText.written("Left Flank")
        assertEquals(
            AppText.named("crag_strip_from_track", name),
            CragStripTexts.summary(CragField(chosen = left, source = CragSource.Track)),
        )
        assertEquals(AppText.named("crag_strip_chosen", name), CragStripTexts.summary(CragField(chosen = left, source = CragSource.Pick)))
        assertEquals(AppText.named("crag_strip_none_chosen"), CragStripTexts.summary(CragField()))
        val metric = UnitSystem.Metric
        assertEquals(
            AppText.dotted(AppText.named("crag_strip_track_pick"), StatText.distance(40.0, metric)),
            CragStripTexts.line(left, metric),
        )
        assertEquals(AppText.named("crag_strip_distance", StatText.distance(310.0, metric)), CragStripTexts.line(driveBy, metric))
        assertEquals(
            AppText.written("Red River Gorge"),
            CragStripTexts.line(CragOption("at://crag/x", "X", area = "Red River Gorge"), metric),
        )
        assertNull(CragStripTexts.line(CragOption("at://crag/x", "X"), metric))
    }

    /** sites/crags: with no crag near a track, the athlete's own under Your crags, each with its visits, then None. */
    @Test
    fun theStripListsTheAthletesCragsWithTheirVisits() {
        val left = CragOption("at://crag/left", "Left Flank", area = "Red River Gorge", visits = 12)
        val field = CragField(yours = persistentListOf(left))
        val metric = UnitSystem.Metric
        assertEquals(CragStripTexts.yoursTitle, CragStripTexts.listedTitle(field))
        val listed = CragStripTexts.listed(field, metric)
        assertEquals(listOf("at://crag/left", CragStripTexts.NONE_KEY), listed.map { it.key })
        assertEquals(AppText.count("crag_strip_visits", 12), listed.first().line)
        assertNull(CragStripTexts.listedTitle(CragField(nearby = persistentListOf(left))))
        assertNull(CragStripTexts.listedTitle(CragField()), "no visits: None and the search only")
    }

    @Test
    fun theStripListsNearbyCragsThenNoneAndPicksByKey() {
        val left = CragOption("at://crag/left", "Left Flank", distance = 40, fromTrack = true)
        val field = CragField(nearby = persistentListOf(left), chosen = left, source = CragSource.Track)
        val metric = UnitSystem.Metric
        assertEquals(listOf("at://crag/left", CragStripTexts.NONE_KEY), CragStripTexts.listed(field, metric).map { it.key })
        assertEquals(CragStripTexts.none, CragStripTexts.listed(field, metric).last().title)
        assertEquals("at://crag/left", CragStripTexts.selected(field))
        assertEquals(CragStripTexts.NONE_KEY, CragStripTexts.selected(CragField()))
        assertEquals(CragEvent.Pick("at://crag/left"), CragStripTexts.pick("at://crag/left"))
        assertEquals(CragEvent.Pick(null), CragStripTexts.pick(CragStripTexts.NONE_KEY))
        assertTrue(CragStripTexts.results(field, metric).isEmpty())
    }
}
