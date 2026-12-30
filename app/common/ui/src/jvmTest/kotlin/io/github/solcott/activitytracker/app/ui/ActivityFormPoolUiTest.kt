package io.github.solcott.activitytracker.app.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.record.EntryFigure
import io.github.solcott.activitytracker.app.record.EntrySamples
import io.github.solcott.activitytracker.app.record.PoolEvent
import io.github.solcott.activitytracker.app.record.PoolField
import io.github.solcott.activitytracker.app.record.PoolKind
import io.github.solcott.activitytracker.app.record.PoolSamples
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroup
import io.github.solcott.activitytracker.app.ui.adaptive.AppHighlight
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The Pool strip and the distance its lengths give (record/manual-entry), from the samples. */
@OptIn(ExperimentalTestApi::class)
class ActivityFormPoolUiTest {
    private val events = mutableListOf<PoolEvent>()
    private var shown by mutableStateOf(PoolSamples.none)

    /** The strip over [field], which follows the pool picked as the editor would. */
    private fun ComposeUiTest.strip(field: PoolField, enabled: Boolean = true, fontScale: Float = 1f) {
        shown = field
        val sink = { event: PoolEvent ->
            events += event
            if (event is PoolEvent.PoolPicked) shown = shown.copy(kind = event.kind)
        }
        setContent {
            AppPreview {
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                    AppGroup(top = 0.dp, inset = 0.dp) {
                        ActivityFormPoolStrip(shown.copy(eventSink = sink), isOpen = true, enabled = enabled, onToggle = {})
                    }
                }
            }
        }
    }

    @Test
    fun theStripSaysThePoolTheLengthsAndTheirSum() = runComposeUiTest {
        strip(PoolSamples.yards)
        onNodeWithText("64 × 25 yd").assertIsDisplayed()
        onNodeWithText("64 × 25 yd = 1,600 yd (1.46 km)").assertIsDisplayed()
        onNodeWithTag(ActivityFormPoolTags.LENGTHS).assertTextContains("64")
        onAllNodesWithTag(ActivityFormPoolTags.OTHER).assertCountEquals(0)
        onAllNodesWithTag(ActivityFormPoolTags.CLEAR).assertCountEquals(0)
    }

    @Test
    fun aPoolIsPickedByKeyboardAndReadInFull() = runComposeUiTest {
        strip(PoolSamples.meters)
        onNodeWithContentDescription("25 meters").requestFocus()
        onNode(isFocused()).performKeyInput { pressKey(Key.DirectionRight) }
        onNodeWithContentDescription("50 meters").assertIsFocused()
        assertEquals(emptyList(), events, "passing over one picks nothing")
        onNode(isFocused()).performKeyInput { pressKey(Key.DirectionRight) }
        onNode(isFocused()).performKeyInput { pressKey(Key.Spacebar) }
        waitForIdle()
        assertEquals(listOf<PoolEvent>(PoolEvent.PoolPicked(PoolKind.Yards25)), events)
        onNodeWithContentDescription("25 yards").assertIsSelected()
    }

    @Test
    fun anotherPoolHasALengthInEitherUnit() = runComposeUiTest {
        strip(PoolSamples.other)
        onNodeWithContentDescription("Pool length in meters").assertTextContains("12.5")
        onNodeWithText("Yards").performClick()
        assertEquals(listOf<PoolEvent>(PoolEvent.OtherInYards(true)), events)
    }

    @Test
    fun aSuggestedPoolSaysWhereItIsFrom() = runComposeUiTest {
        strip(PoolSamples.suggested)
        onNodeWithText("From your last swim at Kearns Aquatic Center").assertIsDisplayed()
        onNodeWithText("None").assertIsDisplayed()
    }

    @Test
    fun lengthsAskForAPoolAndAPoolAloneIsCleared() = runComposeUiTest {
        strip(PoolSamples.noPool)
        onNodeWithText("Choose the pool you swam these in").assertIsDisplayed()
        shown = PoolSamples.alone
        waitForIdle()
        onNodeWithTag(ActivityFormPoolTags.CLEAR).performClick()
        assertEquals(listOf<PoolEvent>(PoolEvent.ClearPool), events)
    }

    @Test
    fun aRunningSaveHoldsTheStrip() = runComposeUiTest {
        strip(PoolSamples.other, enabled = false)
        onNodeWithTag(ActivityFormPoolTags.LENGTHS).assertIsNotEnabled()
        onNodeWithTag(ActivityFormPoolTags.OTHER).assertIsNotEnabled()
        onNodeWithContentDescription("50 meters").assertIsNotEnabled()
    }

    @Test
    fun inLargeTextEachPoolKeepsItsWholeName() = runComposeUiTest {
        strip(PoolSamples.yards, fontScale = 2f)
        val strip = onNodeWithTag(ActivityFormPoolTags.POOLS).getUnclippedBoundsInRoot()
        // A choice's highlight reaches past its content by its inset.
        val edge = strip.right + AppHighlight.Horizontal
        val bounds = listOf("25 meters", "50 meters", "25 yards").map { onNodeWithContentDescription(it).getUnclippedBoundsInRoot() }
        assertTrue(bounds.all { it.right <= edge }, "$bounds in $strip")
    }

    @Test
    fun theDistanceFromLengthsIsReadWithItsSourceAndPassedOver() = runComposeUiTest {
        setContent { AppPreview { EntryFigures(EntrySamples.swim(), enabled = true) } }
        onNodeWithText("Distance is from your lengths.", substring = true).assertIsDisplayed()
        val distance = onNodeWithTag(EntryTags.figure(EntryFigure.Distance))
        distance.assertIsNotEnabled().assertTextContains("1.46")
        val spoken = distance.fetchSemanticsNode().config.getOrNull(SemanticsProperties.ContentDescription)?.single()
        assertEquals("Distance in kilometers, from your lengths", spoken)
        onNodeWithTag(EntryTags.SECONDS).requestFocus()
        onNode(isFocused()).performKeyInput { pressKey(Key.Tab) }
        onNodeWithTag(EntryTags.figure(EntryFigure.ElevationGain)).assertIsFocused()
    }
}
