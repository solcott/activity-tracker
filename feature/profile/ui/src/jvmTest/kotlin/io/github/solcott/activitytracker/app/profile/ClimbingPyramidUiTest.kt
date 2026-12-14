package io.github.solcott.activitytracker.app.profile

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.lexicon.app.GradeSystem
import io.github.solcott.activitytracker.lexicon.app.PyramidKind
import kotlin.test.Test
import kotlin.test.assertEquals

/** The pyramid page (climbing/route-ticks): chips, figures, bars, a tapped grade's routes and the systems offered by name. */
@OptIn(ExperimentalTestApi::class)
class ClimbingPyramidUiTest {
    @Test
    fun thePyramidShowsItsChipsFiguresAndBars() = runComposeUiTest {
        setContent { AppPreview { ClimbingPyramidUi(ClimbingPyramidSamples.loaded) } }
        onNodeWithText("Routes").assertExists()
        onNodeWithText("Boulders").assertExists()
        onNodeWithText("12 months").assertExists()
        onNodeWithText("Most at").assertExists()
        assertEquals(7, onAllNodesWithTag(TestTags.PYRAMID_BAR).fetchSemanticsNodes().size)
    }

    @Test
    fun tappingAGradeAsksForItsRoutes() = runComposeUiTest {
        val events = mutableListOf<ClimbingPyramidEvent>()
        setContent { AppPreview { ClimbingPyramidUi(ClimbingPyramidSamples.loaded.copy(eventSink = { events += it })) } }
        onNodeWithContentDescription("5.11c: 5").performClick()
        assertEquals(ClimbingPyramidEvent.SelectGrade("5.11c"), events.last())
    }

    @Test
    fun aTappedGradeListsItsRoutes() = runComposeUiTest {
        setContent { AppPreview { ClimbingPyramidUi(ClimbingPyramidSamples.grade) } }
        onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("5.11c · 5 routes"))
        onNodeWithText("5.11c · 5 routes").assertExists()
    }

    @Test
    fun severalSystemsAreOfferedByName() = runComposeUiTest {
        val events = mutableListOf<ClimbingPyramidEvent>()
        setContent { AppPreview { ClimbingPyramidUi(ClimbingPyramidSamples.systems.copy(eventSink = { events += it })) } }
        assertEquals(PyramidKind.BOULDERS, ClimbingPyramidSamples.systems.shownKind)
        onNodeWithText("Font", substring = true).performClick()
        assertEquals(ClimbingPyramidEvent.SelectSystem(GradeSystem.FONT), events.last())
    }
}
