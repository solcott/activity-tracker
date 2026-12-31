package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.MouseInjectionScope
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.theme.AppTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/** The theme's default indication draws the ripple under the pointer, as well as the keyboard's ring ([FocusRing]). */
@OptIn(ExperimentalTestApi::class)
class IndicationTest {
    @Test fun hoveringAControlShades() = shades { moveTo(center) }

    @Test
    fun pressingAControlShades() = shades {
        moveTo(center)
        press()
    }

    /** Counts draws rather than comparing pixels: content drawn twice only thickens the edges of its letters. */
    @Test
    fun contentUnderTheIndicationIsDrawnOnce() = runComposeUiTest {
        var inside = 0
        var after = 0
        setContent {
            AppTheme {
                // indication(), not clickable(), which makes its indication only when first touched.
                val indicated = Modifier.size(100.dp).indication(MutableInteractionSource(), LocalIndication.current)
                Box(indicated.drawBehind { after++ }) { Box(Modifier.size(100.dp).drawBehind { inside++ }) }
            }
        }
        waitForIdle()

        assertEquals(1 to 1, after to inside)
    }

    @Test
    fun theKeyboardsRingIsDrawnOverTheContent() = runComposeUiTest {
        var primary = Color.Unspecified
        val focus = FocusRequester()
        setContent {
            AppTheme {
                primary = MaterialTheme.colorScheme.primary
                Box(Modifier.size(100.dp).testTag("control").focusRequester(focus).clickable {}) {
                    Box(Modifier.size(100.dp).background(Color.Red))
                }
            }
        }
        runOnIdle { focus.requestFocus() }
        waitForIdle()

        val image = onNodeWithTag("control").captureToImage().toPixelMap()
        // Where the red box lies under the ring, well inside its own corners.
        assertEquals(primary, image[50, 0])
    }

    private fun shades(gesture: MouseInjectionScope.() -> Unit) = runComposeUiTest {
        setContent { AppTheme { Box(Modifier.size(100.dp).testTag("control").clickable {}) } }
        fun middle(): Color = onNodeWithTag("control").captureToImage().toPixelMap().let { it[it.width / 2, it.height / 2] }
        val rest = middle()

        onNodeWithTag("control").performMouseInput(gesture)
        mainClock.advanceTimeBy(1_000)

        assertNotEquals(rest, middle())
    }
}
