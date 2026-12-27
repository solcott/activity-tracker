package io.github.solcott.activitytracker.app.detail

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.fixtures.fakeEffort
import io.github.solcott.activitytracker.app.fixtures.fakeSegment
import io.github.solcott.activitytracker.app.fixtures.fakeSegmentBasic
import io.github.solcott.activitytracker.app.fixtures.fakeSegmentRecord
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.lexicon.app.PersonalMark
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The Segments card's marks (segments/segment-efforts): under the name, in order, read as one with the row. */
@OptIn(ExperimentalTestApi::class)
class SegmentEffortsUiTest {
    private fun segment(name: String) = fakeSegmentBasic(fakeSegment(name, record = fakeSegmentRecord(name = name)))

    private val marked = fakeEffort(segment("Rattler"), rank = 2, mark = PersonalMark.PR, gainMs = 12_000)

    @Test
    fun aPrLeadsItsGainAndPlaceUnderTheName() = runComposeUiTest {
        setContent { AppPreview { SegmentEffortsCard(groupEfforts(listOf(marked)), onOpen = {}) } }
        val name = onNodeWithText("Rattler", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val marks =
            listOf("Personal record", "12 seconds faster", "2nd overall").map {
                onNodeWithContentDescription(it, useUnmergedTree = true).getUnclippedBoundsInRoot()
            }
        assertTrue(marks.all { it.top >= name.bottom })
        assertEquals(marks.sortedBy { it.left }, marks)
        onNodeWithText("1 PR").assertExists()
    }

    @Test
    fun theRowReadsItsMarksInOneItem() = runComposeUiTest {
        setContent { AppPreview { SegmentEffortsCard(groupEfforts(listOf(marked)), onOpen = {}) } }
        val row = onNodeWithText("Rattler").fetchSemanticsNode().config
        assertEquals(
            listOf("Personal record", "12 seconds faster", "2nd overall"),
            row.getOrNull(SemanticsProperties.ContentDescription)?.takeLast(3),
        )
    }

    @Test
    fun anOrdinaryEffortHasNoMarksAndTheHeadingNoCount() = runComposeUiTest {
        // The fastest so far, from an AppView that serves no marks: nothing stands in for them.
        setContent { AppPreview { SegmentEffortsCard(groupEfforts(listOf(fakeEffort(segment("Ghost"), best = true))), onOpen = {}) } }
        onNodeWithText("Ghost").assertExists()
        onNodeWithContentDescription("Personal record", useUnmergedTree = true).assertDoesNotExist()
        onNodeWithText("PR", substring = true, useUnmergedTree = true).assertDoesNotExist()
    }
}
