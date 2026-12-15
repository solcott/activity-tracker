package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.chart.PyramidChart
import io.github.solcott.activitytracker.app.segment.RouteTexts
import io.github.solcott.activitytracker.app.ui.chart.PyramidBars
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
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
import kotlin.test.Test
import kotlin.test.assertEquals

/** The shared route pieces (climbing/route-records, climbing/route-ticks; DESIGN.md "Grade chip", "Result chip", "Pyramid chart"). */
@OptIn(ExperimentalTestApi::class)
class RoutePartsUiTest {
    private val burrito =
        RouteViewBasic(
            AtUri("at://did:plc:i/app.activitytracker.feed.route/bb"),
            crag = SiteViewBasic(AtUri("at://did:plc:i/app.activitytracker.feed.site/lf"), kind = "crag", name = "Left Flank"),
            name = "Breakfast Burrito",
            style = ClimbingStyle.SPORT,
            grade = "5.10d",
            gradeSystem = GradeSystem.YDS,
            length = 20,
        )

    @Test
    fun aRouteRowReadsItsLineWithTheBestResultAndItsAscents() = runComposeUiTest {
        var opened = 0
        setContent { AppPreview(width = null) { RouteRow(burrito, onClick = { opened++ }, best = TickResult.FLASH, ascents = 22) } }
        onNodeWithText("Breakfast Burrito").assertIsDisplayed()
        // The check before the result is an icon, read as its alternate text.
        onNodeWithText("Sport · 20 m · ✓\u00A0Flash").assertIsDisplayed()
        // Shown as "22", spoken as "22 ascents".
        onNodeWithContentDescription("22 ascents").assertIsDisplayed()
        onNodeWithContentDescription("Grade 5.10d", useUnmergedTree = true).assertIsDisplayed()
        onNodeWithText("Breakfast Burrito").performClick()
        assertEquals(1, opened)
    }

    @Test
    fun anUngradedRoutesChipHoldsADash() = runComposeUiTest {
        setContent { AppPreview(width = null) { GradeChip(null) } }
        onNodeWithContentDescription("No grade", useUnmergedTree = true).assertIsDisplayed()
        onNodeWithTag(TestTags.GRADE_CHIP, useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun aSendsChipHasTheDarkOutlineAndAnAttemptsTheLight() = runComposeUiTest {
        setContent {
            AppPreview(width = null) {
                Column {
                    ResultChip(TickResult.REDPOINT)
                    ResultChip(TickResult.ATTEMPT)
                    ResultChip(TickResult.REDPOINT, boulder = true)
                }
            }
        }
        onAllNodesWithTag(TestTags.RESULT_CHIP_SEND, useUnmergedTree = true).assertCountEquals(2)
        onAllNodesWithTag(TestTags.RESULT_CHIP_OTHER, useUnmergedTree = true).assertCountEquals(1)
        onNodeWithText("Attempt").assertIsDisplayed()
        onNodeWithText("Send").assertIsDisplayed()
    }

    @Test
    fun theGradeCardDrawsABarPerGradeAndItsLine() = runComposeUiTest {
        val consensus =
            RouteConsensus(
                climbers = 12,
                grades =
                    listOf(
                        ConsensusGrade("5.11b", climbers = 3),
                        ConsensusGrade("5.11c", climbers = 7),
                        ConsensusGrade("5.11d", climbers = 2),
                    ),
            )
        setContent { AppPreview(width = null) { GradeBars(RouteTexts.gradeCard("5.11c", GradeSystem.YDS, consensus)) } }
        onAllNodesWithTag(TestTags.GRADE_BAR).assertCountEquals(3)
        onNodeWithContentDescription("5.11c: 7 say").assertIsDisplayed()
        onNodeWithText("Most say 5.11c, as given").assertIsDisplayed()
    }

    @Test
    fun aPyramidFoldsPastEightGradesAndReadsAsOneSentence() = runComposeUiTest {
        val grades =
            (0 until 11).map { i ->
                PyramidGrade(
                    "5.${i}",
                    index = i,
                    routes = List(i + 1) { PyramidRoute(burrito, result = "flash", startedOn = "2026-01-01", activity = burrito.uri) },
                )
            }
        val chart =
            PyramidChart.of(Pyramid(PyramidKind.ROUTES, gradeSystem = GradeSystem.YDS, sends = 66, grades = grades, hardest = "5.10"))
        setContent { AppPreview(width = null) { PyramidBars(chart) } }
        onAllNodesWithTag(TestTags.PYRAMID_BAR, useUnmergedTree = true).assertCountEquals(8)
        onNodeWithContentDescription("66 sends, hardest 5.10, most at 5.10").assertIsDisplayed()
    }

    @Test
    fun tappingAPyramidGradeOpensIt() = runComposeUiTest {
        val grades =
            listOf(
                PyramidGrade(
                    "5.11c",
                    index = 46,
                    routes = listOf(PyramidRoute(burrito, result = "flash", startedOn = "2026-01-01", activity = burrito.uri)),
                ),
            )
        val chart =
            PyramidChart.of(Pyramid(PyramidKind.ROUTES, gradeSystem = GradeSystem.YDS, sends = 1, grades = grades, hardest = "5.11c"))
        var tapped: String? = null
        setContent { AppPreview(width = null) { PyramidBars(chart, onGrade = { tapped = it }) } }
        onNodeWithContentDescription("5.11c: 1").performClick()
        assertEquals("5.11c", tapped)
    }
}
