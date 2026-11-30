package io.github.solcott.activitytracker.app.profile

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test

/**
 * Crossing 840dp moves the profile between its one column and its pane layout. Either way the change ends: the outgoing layout leaves and
 * only one Activities and Posts choice is left, on a clock stepped by hand so a transition that never settles fails here.
 */
@OptIn(ExperimentalTestApi::class)
class ProfileLayoutMotionUiTest {
    @Test
    fun wideningSettles() = runComposeUiTest {
        val width = showProfile(600.dp)
        width.value = 1000.dp
        // A few frames in, both layouts are on screen: the change animates rather than cuts.
        repeat(3) { mainClock.advanceTimeByFrame() }
        val during = onAllNodes(hasText(ACTIVITIES_TAB), useUnmergedTree = true).fetchSemanticsNodes().size
        check(during > 2) { "Expected both layouts during the change, found \"$ACTIVITIES_TAB\" $during times" }
        assertSettles()
    }

    @Test
    fun narrowingSettles() = runComposeUiTest {
        val width = showProfile(1000.dp)
        width.value = 600.dp
        assertSettles()
    }

    @Test
    fun widenThenNarrowSettles() = runComposeUiTest {
        val width = showProfile(600.dp)
        width.value = 1000.dp
        assertSettles()
        width.value = 600.dp
        assertSettles()
    }

    private fun ComposeUiTest.showProfile(start: Dp): androidx.compose.runtime.MutableState<Dp> {
        val width = mutableStateOf(start)
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f)) {
                val w by width
                Box(Modifier.requiredSize(w, 900.dp)) { AppPreview(width = null) { ProfileUi(ProfileSamples.loaded) } }
            }
        }
        waitForIdle()
        mainClock.autoAdvance = false
        return width
    }

    private fun ComposeUiTest.assertSettles() {
        // Material's spatial spring settles well inside this; frames keep coming only if something keeps retargeting.
        repeat(STEPS) { mainClock.advanceTimeByFrame() }
        // One layout shows "Activities" twice (its count and its tab); both layouts at once would show it four times.
        val count = onAllNodes(hasText(ACTIVITIES_TAB), useUnmergedTree = true).fetchSemanticsNodes().size
        check(count in 1..2) { "Expected one layout left after the change, found \"$ACTIVITIES_TAB\" $count times" }
        mainClock.autoAdvance = true
        waitForIdle()
        mainClock.autoAdvance = false
    }

    private companion object {
        const val STEPS = 180 // 3 s at 60 fps
        const val ACTIVITIES_TAB = "Activities"
    }
}
