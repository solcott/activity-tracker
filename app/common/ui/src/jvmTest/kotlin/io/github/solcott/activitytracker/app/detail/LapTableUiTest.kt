package io.github.solcott.activitytracker.app.detail

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList

/**
 * A ski day's laps table (segments/segment-lifts): lift laps named after their lifts, on one line in a wide window. A ride's laps table too
 * wide for a phone keeps its Lap column in place as it scrolls (feed/activity-page-layout).
 */
@OptIn(ExperimentalTestApi::class)
class LapTableUiTest {
    private fun lap(number: Int, elapsed: Int, rest: Boolean, lift: String? = null) =
        LapRow(
            number,
            elapsed,
            null,
            distance = 0.9,
            speed = 9.3,
            avgHeartRate = 80,
            avgPower = null,
            avgCadence = null,
            ascent = null,
            intensity = if (rest) "rest" else "active",
            descent = if (rest) null else 400.0,
            liftName = lift,
        )

    @Test
    fun aLiftLapsNameFitsOnOneLineInAWideWindow() = runComposeUiTest {
        val laps =
            persistentListOf(lap(1, 363, rest = true, lift = "Crescent Hi-Speed Quad"), lap(2, 334, rest = false), lap(3, 296, rest = true))
        setContent { AppPreview { Box(Modifier.width(720.dp)) { LapTable(laps, ski = true) } } }
        val lift = onNodeWithContentDescription("Crescent Hi-Speed Quad", substring = true).getBoundsInRoot()
        val run = onNodeWithContentDescription("Run 1", substring = true).getBoundsInRoot()
        assertEquals(run.bottom - run.top, lift.bottom - lift.top, "a named lift lap is one line, like a run")
        onNodeWithContentDescription("Lift", substring = true).assertExists()
    }

    @Test
    fun aScrolledTableKeepsItsLapColumn() = runComposeUiTest {
        val laps =
            (1..3)
                .map { n ->
                    LapRow(
                        n,
                        600,
                        null,
                        5000.0,
                        8.3,
                        avgHeartRate = 140,
                        avgPower = 200,
                        avgCadence = null,
                        ascent = 40.0,
                        intensity = null,
                    )
                }
                .toPersistentList()
        setContent { AppPreview { Box(Modifier.width(300.dp)) { LapTable(laps) } } }
        val lap = onNodeWithText("Lap").getBoundsInRoot().left
        val ascent = onNodeWithText("Ascent", substring = true).fetchSemanticsNode().positionInRoot.x
        onNodeWithText("Speed", substring = true).performTouchInput { swipeLeft() }
        waitForIdle()
        assertEquals(lap, onNodeWithText("Lap").getBoundsInRoot().left, "the Lap column stays in place")
        assertTrue(onNodeWithText("Ascent", substring = true).fetchSemanticsNode().positionInRoot.x < ascent, "the other columns scroll")
    }
}
