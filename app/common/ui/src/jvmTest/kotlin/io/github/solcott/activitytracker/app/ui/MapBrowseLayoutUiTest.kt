package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals

/** The browse map keeps what it remembers (its camera) when the window crosses a width (segments/segment-browse). */
@OptIn(ExperimentalTestApi::class)
class MapBrowseLayoutUiTest {
    @Test
    fun theMapIsNotMadeAgainWhenTheWidthCrossesABreakpoint() = runComposeUiTest {
        var wide by mutableStateOf(true)
        val made = mutableListOf<Any>()
        setContent {
            Box(Modifier.size(if (wide) 1000.dp else 400.dp, 800.dp)) {
                MapBrowseLayout(header = {}, map = { remember { Any().also { made += it } } }, rows = {})
            }
        }
        waitForIdle()
        wide = false
        waitForIdle()
        wide = true
        waitForIdle()
        assertEquals(1, made.size)
    }

    /** DESIGN.md "Map browse": the pane sits beside the map only from Expanded (840 wide and 500 tall), never in a Medium window. */
    @Test
    fun thePaneSitsBesideTheMapOnlyFromExpanded() = runComposeUiTest {
        var window by mutableStateOf(DpSize(700.dp, 800.dp))
        var mapWidth = 0.dp
        setContent {
            val density = LocalDensity.current
            Box(Modifier.size(window)) {
                MapBrowseLayout(
                    header = {},
                    map = { Box(it.onSizeChanged { px -> mapWidth = with(density) { px.width.toDp() } }) },
                    rows = {},
                )
            }
        }
        waitForIdle()
        assertEquals(700.dp, mapWidth, "Medium: the map spans the width")
        window = DpSize(1000.dp, 440.dp)
        waitForIdle()
        assertEquals(1000.dp, mapWidth, "a phone on its side: the map spans the width")
        window = DpSize(1000.dp, 800.dp)
        waitForIdle()
        assertEquals(600.dp, mapWidth, "Expanded: the map beside the 400dp pane")
    }
}
