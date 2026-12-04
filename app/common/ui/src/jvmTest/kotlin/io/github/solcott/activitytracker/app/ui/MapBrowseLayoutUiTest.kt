package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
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
}
