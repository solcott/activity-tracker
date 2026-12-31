package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.app.ui.theme.GoalPanelColors
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/** A goal's panel (goals/goals-page): its fill, line and notches, met, set aside, and what its two controls do. */
@OptIn(ExperimentalTestApi::class)
class GoalPanelUiTest {
    private val fill = GoalPanelColors.fill(dark = false)

    @Suppress("LongParameterList") // Each test changes one or two of the panel's inputs.
    private fun ComposeUiTest.panel(
        share: Double = 0.5,
        pace: Double? = 0.75,
        met: Boolean = false,
        direction: LayoutDirection = LayoutDirection.Ltr,
        onClick: () -> Unit = {},
        onUndo: (() -> Unit)? = null,
    ) = setContent {
        AppPreview {
            CompositionLocalProvider(LocalLayoutDirection provides direction) {
                GoalPanel(
                    figure = "22 km",
                    trailing = "18 km to go",
                    share = share,
                    pace = pace,
                    spoken = "Run 40 km a week: 22 of 40 km",
                    title = { Text("Run 40 km a week") },
                    modifier = Modifier.width(400.dp),
                    met = met,
                    onClick = onClick,
                    undoLabel = onUndo?.let { "Undo" },
                    onUndo = onUndo,
                )
            }
        }
    }

    /** The panel's colour at [x] and [y], as shares of its size. */
    private fun ComposeUiTest.at(x: Float, y: Float): Int {
        val pixels = onNodeWithTag(GoalPanelTag, useUnmergedTree = true).captureToImage().toPixelMap()
        return pixels[(x * (pixels.width - 1)).toInt(), (y * (pixels.height - 1)).toInt()].toArgb()
    }

    @Test
    fun theFillIsAsWideAsTheShareWithALineAlongItsFoot() = runComposeUiTest {
        panel()
        assertEquals(fill.toArgb(), at(0.45f, 0.4f))
        val ground = at(0.9f, 0.4f)
        assertNotEquals(fill.toArgb(), ground)
        assertNotEquals(fill.toArgb(), at(0.45f, 1f))
        assertEquals(ground, at(0.9f, 1f))
    }

    @Test
    fun notchesStandAtEvenPaceAtTheTopAndFoot() = runComposeUiTest {
        panel()
        val ground = at(0.9f, 0.4f)
        assertNotEquals(ground, at(0.75f, 0f))
        assertNotEquals(ground, at(0.75f, 1f))
        assertEquals(ground, at(0.75f, 0.4f))
    }

    @Test
    fun noPaceDrawsNoNotch() = runComposeUiTest {
        panel(pace = null)
        assertEquals(at(0.9f, 0.4f), at(0.75f, 0f))
    }

    @Test
    fun rightToLeftFillsFromTheRight() = runComposeUiTest {
        panel(direction = LayoutDirection.Rtl)
        assertEquals(fill.toArgb(), at(0.55f, 0.4f))
        assertNotEquals(fill.toArgb(), at(0.1f, 0.4f))
    }

    @Test
    fun metIsSolidViolet() = runComposeUiTest {
        panel(share = 1.0, pace = null, met = true)
        listOf(at(0.5f, 0.4f), at(0.9f, 1f), at(0.75f, 0f)).forEach { assertEquals(GoalPanelColors.Met.toArgb(), it) }
    }

    @Test
    fun aMetPanelsNameIsWhiteNotInk() = runComposeUiTest {
        panel(share = 1.0, pace = null, met = true)
        val pixels = onNodeWithTag(GoalPanelTag, useUnmergedTree = true).captureToImage().toPixelMap()
        // The name's line: nothing there is darker than the violet it stands on.
        val darkest = (0 until pixels.width / 2).flatMap { x -> (0 until pixels.height / 3).map { y -> pixels[x, y].red } }.min()
        assertEquals(GoalPanelColors.Met.red, darkest, absoluteTolerance = 0.02f)
    }

    @Test
    fun nothingDoneLeavesThePanelEmpty() = runComposeUiTest {
        panel(share = 0.0, pace = null)
        assertEquals(at(0.9f, 0.4f), at(0.05f, 0.4f))
        assertNotEquals(Color.Transparent.toArgb(), at(0.05f, 0.4f))
    }

    @Test
    fun thePanelAndUndoAreTwoControls() = runComposeUiTest {
        val taps = mutableListOf<String>()
        panel(onClick = { taps += "open" }, onUndo = { taps += "undo" })
        onNodeWithText("Undo").performClick()
        onNodeWithContentDescription("Run 40 km a week: 22 of 40 km").performClick()
        assertEquals(listOf("undo", "open"), taps)
    }
}
