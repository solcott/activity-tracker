package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.chart.PyramidChart
import io.github.solcott.activitytracker.app.segment.RouteTexts
import io.github.solcott.activitytracker.app.ui.GradeBars
import io.github.solcott.activitytracker.app.ui.GradeChip
import io.github.solcott.activitytracker.app.ui.ResultChip
import io.github.solcott.activitytracker.app.ui.RouteRow
import io.github.solcott.activitytracker.app.ui.chart.PyramidBars
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.ClimbingStyle
import io.github.solcott.activitytracker.lexicon.app.ConsensusGrade
import io.github.solcott.activitytracker.lexicon.app.GradeSystem
import io.github.solcott.activitytracker.lexicon.app.Pyramid
import io.github.solcott.activitytracker.lexicon.app.PyramidGrade
import io.github.solcott.activitytracker.lexicon.app.PyramidKind
import io.github.solcott.activitytracker.lexicon.app.PyramidRoute
import io.github.solcott.activitytracker.lexicon.app.RouteConsensus
import io.github.solcott.activitytracker.lexicon.app.RouteViewBasic
import io.github.solcott.activitytracker.lexicon.app.SiteViewBasic
import io.github.solcott.activitytracker.lexicon.app.TickResult

private val leftFlank = SiteViewBasic(AtUri("at://did:plc:importer/app.activitytracker.feed.site/lf"), kind = "crag", name = "Left Flank")

private fun route(name: String, grade: String?, length: Int? = 20, style: String = ClimbingStyle.SPORT, system: String? = GradeSystem.YDS) =
    RouteViewBasic(
        AtUri("at://did:plc:importer/app.activitytracker.feed.route/${name.hashCode()}"),
        crag = leftFlank,
        name = name,
        style = style,
        grade = grade,
        gradeSystem = system,
        length = length,
    )

/** The grade chip and result chips (DESIGN.md "Grade chip", "Result chip"): a send's dark outline, another result's light one. */
@PreviewTest
@PreviewComponentVariants
@Composable
private fun RouteChips() {
    ComponentPreview {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GradeChip("5.11c")
                GradeChip("V4")
                GradeChip(null)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ResultChip(TickResult.ONSIGHT)
                ResultChip(TickResult.REDPOINT)
                ResultChip(TickResult.ATTEMPT)
                ResultChip(TickResult.TOP_ROPE)
            }
        }
    }
}

/** Route rows (climbing/route-records): style and length with the viewer's best result, ascents trailing, and an ungraded route. */
@PreviewTest
@PreviewComponentVariants
@Composable
private fun RouteRows() {
    ComponentPreview {
        Column {
            RouteRow(route("Bathtub Mary", "5.10a"), onClick = {}, ascents = 41)
            RouteRow(route("Breakfast Burrito", "5.10d"), onClick = {}, best = TickResult.FLASH, ascents = 22)
            RouteRow(route("Return of Chris Snyder", "5.11c", 25), onClick = {}, ascents = 38)
            RouteRow(route("Unnamed Crack", null, null, ClimbingStyle.TRAD), onClick = {})
        }
    }
}

/** A route's Grade card bars (climbing/route-ticks): the most said in violet, the given grade bold, and its line. */
@PreviewTest
@PreviewComponentVariants
@Composable
private fun RouteGradeBars() {
    val consensus =
        RouteConsensus(
            climbers = 12,
            grades =
                listOf(ConsensusGrade("5.11b", climbers = 3), ConsensusGrade("5.11c", climbers = 7), ConsensusGrade("5.11d", climbers = 2)),
        )
    ComponentPreview { GradeBars(RouteTexts.gradeCard("5.11c", GradeSystem.YDS, consensus), Modifier.padding(16.dp)) }
}

/** The pyramid (DESIGN.md "Pyramid chart"): centred violet bars, hardest on top, past 8 grades the easier ones folded. */
@PreviewTest
@PreviewComponentVariants
@Composable
private fun RoutePyramid() {
    RoutePyramidPreview(compact = false)
}

/** The still mini-pyramid of the profile's Climbing card. */
@PreviewTest
@PreviewComponentVariants
@Composable
private fun RoutePyramidCompact() {
    RoutePyramidPreview(compact = true)
}

@Composable
private fun RoutePyramidPreview(compact: Boolean) {
    val grades = listOf("5.10a", "5.10b", "5.10c", "5.10d", "5.11a", "5.11b", "5.11c", "5.11d", "5.12a")
    val counts = listOf(14, 12, 11, 8, 7, 6, 5, 2, 1)
    val bathtub = route("Bathtub Mary", "5.10a")
    val pyramid =
        Pyramid(
            kind = PyramidKind.ROUTES,
            gradeSystem = GradeSystem.YDS,
            sends = counts.sum(),
            grades =
                grades.mapIndexed { i, grade ->
                    PyramidGrade(
                        grade,
                        index = 40 + i,
                        routes =
                            List(counts[i]) { PyramidRoute(bathtub, result = "flash", startedOn = "2026-05-01", activity = bathtub.uri) },
                    )
                },
            hardest = "5.12a",
        )
    ComponentPreview {
        Column(Modifier.padding(16.dp)) {
            if (compact) PyramidBars(PyramidChart.of(pyramid), compact = true)
            else PyramidBars(PyramidChart.of(pyramid), selected = "5.11c", onGrade = {})
        }
    }
}
