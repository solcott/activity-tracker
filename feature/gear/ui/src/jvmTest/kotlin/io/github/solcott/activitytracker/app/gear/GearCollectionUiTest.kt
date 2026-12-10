package io.github.solcott.activitytracker.app.gear

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.app.record.GearCollectionOption
import io.github.solcott.activitytracker.app.record.GearEvent
import io.github.solcott.activitytracker.app.record.GearField
import io.github.solcott.activitytracker.app.record.GearOption
import io.github.solcott.activitytracker.app.record.GearPicker
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.GearType
import io.github.solcott.activitytracker.lexicon.app.Visibility
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.collections.immutable.persistentListOf

/** Gear collections on the gear list, their own page and the gear picker (gear/gear-collections). */
@OptIn(ExperimentalTestApi::class)
class GearCollectionUiTest {
    @Test
    fun theGearListShowsCollectionsWithTheirItemCounts() = runComposeUiTest {
        val events = mutableListOf<GearListEvent>()
        val state = GearListSamples.all.getValue(SampleKind.LOADED).copy(eventSink = { events += it })
        setContent { AppPreview { GearListUi(state) } }
        onNodeWithText("Collections").assertExists()
        onNodeWithText("4 items").assertExists()
        onNodeWithText("Race kit").performClick()
        onNodeWithText("New collection").performClick()
        assertEquals(listOf(GearListEvent.OpenCollection("3kcol1"), GearListEvent.AddCollection), events)
    }

    @Test
    fun aCollectionMarksItsRetiredWetsuit() = runComposeUiTest {
        setContent { AppPreview { GearCollectionUi(GearCollectionSamples.all.getValue(SampleKind.LOADED)) } }
        onNodeWithText("Cold water setup").assertExists()
        onNodeWithText("Wetsuit").assertExists()
        onNodeWithText("Retired", substring = true).assertExists()
    }

    @Test
    fun deleteCollectionIsAnActionAtTheEnd() = runComposeUiTest {
        val events = mutableListOf<GearCollectionEvent>()
        val state = GearCollectionSamples.all.getValue(SampleKind.LOADED).copy(eventSink = { events += it })
        setContent { AppPreview { GearCollectionUi(state) } }
        onNodeWithText("Edit").assertExists()
        onNodeWithText("Delete collection").performScrollTo().performClick()
        assertEquals(GearCollectionEvent.Delete, events.last())
    }

    @Test
    fun theEditorsBarNamesAReorder() = runComposeUiTest {
        setContent { AppPreview { EditGearCollectionUi(EditGearCollectionSamples.all.getValue("reordered")) } }
        onNodeWithText("1 change").assertExists()
        onAllNodesWithText("Items").assertCountEquals(2)
    }

    @Test
    fun aMemberMovesWithoutDraggingThroughItsAccessibilityActions() = runComposeUiTest {
        val events = mutableListOf<EditGearCollectionEvent>()
        val state = EditGearCollectionSamples.all.getValue(SampleKind.LOADED).copy(eventSink = { events += it })
        setContent { AppPreview { EditGearCollectionUi(state) } }
        fun actions(label: String) = onNode(hasCustomAction(label)).fetchSemanticsNode().config[SemanticsActions.CustomActions]
        runOnIdle { actions("Move Aero helmet up").single { it.label == "Move Aero helmet up" }.action() }
        assertEquals(listOf<EditGearCollectionEvent>(EditGearCollectionEvent.Move(1, 0)), events)
        assertEquals(listOf("Move Tarmac down"), actions("Move Tarmac down").map { it.label }, "the first row can't move up")
        assertEquals(listOf("Move Race shoes up"), actions("Move Race shoes up").map { it.label }, "the last row can't move down")
    }

    @Test
    fun aMemberMovesAndIsRemovedFromItsMenu() = runComposeUiTest {
        val events = mutableListOf<EditGearCollectionEvent>()
        val state = EditGearCollectionSamples.all.getValue(SampleKind.LOADED).copy(eventSink = { events += it })
        setContent { AppPreview { EditGearCollectionUi(state) } }
        onNodeWithContentDescription("Options for Aero helmet").performClick()
        onNodeWithText("Move up").performClick()
        onNodeWithContentDescription("Options for Tarmac").performClick()
        onNodeWithText("Move up").assertDoesNotExist()
        onNodeWithText("Remove").performClick()
        assertEquals(listOf(EditGearCollectionEvent.Move(1, 0), EditGearCollectionEvent.Remove(state.members.first().rkey)), events)
    }

    @Test
    fun thePickerOffersCollectionsAndSaysWhatTheLimitLeftOut() = runComposeUiTest {
        val events = mutableListOf<GearEvent>()
        val field =
            GearField(
                options = persistentListOf(GearOption(TARMAC, "Tarmac", GearType.BIKE, visibility = Visibility.PUBLIC)),
                collections = persistentListOf(GearCollectionOption("3kit", "Race kit", 4)),
                notAdded = 2,
                eventSink = { events += it },
            )
        setContent { AppPreview { GearPicker(field) } }
        onNodeWithText("No gear").performClick()
        onNodeWithText("2 items weren't added: an activity lists at most 16.").assertExists()
        onNodeWithText("Add collection").performClick()
        onNodeWithText("Race kit · 4 items").performClick()
        assertEquals(listOf<GearEvent>(GearEvent.AddCollection("3kit")), events)
    }

    private companion object {
        val TARMAC = AtUri("at://did:plc:alice/${Nsid.GEAR_ITEM}/3tarmac")
    }
}

private fun hasCustomAction(label: String) =
    SemanticsMatcher("has the custom action \"$label\"") { node ->
        node.config.getOrNull(SemanticsActions.CustomActions).orEmpty().any { it.label == label }
    }
