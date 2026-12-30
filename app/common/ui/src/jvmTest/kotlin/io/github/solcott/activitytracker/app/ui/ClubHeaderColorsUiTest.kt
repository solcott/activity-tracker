package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.club.ClubHeaderLook
import io.github.solcott.activitytracker.app.club.ClubRowTexts
import io.github.solcott.activitytracker.app.ui.adaptive.AppButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppSecondaryButton
import io.github.solcott.activitytracker.app.ui.adaptive.HeaderColors
import io.github.solcott.activitytracker.app.ui.adaptive.OverPhoto
import io.github.solcott.activitytracker.app.ui.theme.AppTheme
import kotlin.math.max
import kotlin.math.min
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A club's header on each of its four colours (clubs/club-page): its text and buttons read, and the keyboard's focus shows. */
@OptIn(ExperimentalTestApi::class)
class ClubHeaderColorsUiTest {
    private val grounds =
        (0 until 40)
            .map { "did:plc:club$it" }
            .associate { ClubRowTexts.avatarToneOf(it) to Color(ClubHeaderLook.paletteOf(it, dark = false).ground or OPAQUE) }

    private class Drawn(val name: String, val least: Float, val fg: (ColorScheme) -> Color, val bg: (ColorScheme) -> Color)

    private val drawn =
        listOf(
            Drawn("text", TEXT, { it.onSurface }, { it.surface }),
            Drawn("muted text", TEXT, { it.onSurfaceVariant }, { it.surface }),
            Drawn("a link", TEXT, { it.primary }, { it.surface }),
            Drawn("an error", TEXT, { it.error }, { it.surface }),
            Drawn("a button's label", TEXT, { it.onPrimary }, { it.primary }),
            Drawn("a badge", TEXT, { it.onSecondaryContainer }, { it.secondaryContainer }),
            Drawn("an outline", BOUNDARY, { it.outline }, { it.surface }),
            Drawn("the focus ring", BOUNDARY, { it.primary }, { it.surface }),
        )

    @Test fun thereAreFourColours() = assertEquals(ClubRowTexts.AVATAR_TONES, grounds.size)

    @Test
    fun everythingInAClubsHeaderReads() {
        grounds.values.forEach { ground ->
            runComposeUiTest {
                lateinit var scheme: ColorScheme
                setContent { AppTheme(darkTheme = false) { HeaderColors(ground = ground) { scheme = MaterialTheme.colorScheme } } }
                waitForIdle()
                assertEquals(ground, scheme.surface)
                drawn.forEach {
                    val ratio = contrast(it.fg(scheme), it.bg(scheme))
                    assertTrue(ratio >= it.least, "${it.name} on $ground: $ratio < ${it.least}")
                }
            }
        }
    }

    @Test
    fun aButtonOverAWhitePhotoReads() {
        assertTrue(contrast(Color.White, OverPhoto.compositeOver(Color.White)) >= TEXT)
    }

    @Test
    fun keyboardFocusShowsOnEachColour() {
        grounds.values.forEach { ground ->
            runComposeUiTest {
                setContent {
                    AppTheme(darkTheme = false) {
                        HeaderColors(ground = ground) {
                            Column(Modifier.background(MaterialTheme.colorScheme.surface).padding(8.dp)) {
                                Box(Modifier.size(8.dp).testTag(START).focusable())
                                AppButton({}, Modifier.testTag(FILLED)) { Text("Join") }
                                AppSecondaryButton({}, Modifier.testTag(OUTLINED)) { Text("Member") }
                            }
                        }
                    }
                }
                val filled = count(FILLED, ground)
                val outlined = count(OUTLINED, Color.White)
                onNodeWithTag(START).requestFocus()
                onNodeWithTag(START).performKeyInput { pressKey(Key.Tab) }
                onNodeWithTag(FILLED).assertIsFocused()
                // The inner ring is the ground on the white button, and the outer one white on the outlined button.
                assertTrue(count(FILLED, ground) > filled + RING, "a filled button on $ground")
                onNodeWithTag(FILLED).performKeyInput { pressKey(Key.Tab) }
                onNodeWithTag(OUTLINED).assertIsFocused()
                assertTrue(count(OUTLINED, Color.White) > outlined + RING, "an outlined button on $ground")
            }
        }
    }

    /** How many pixels of the control tagged [tag] are [color]. */
    private fun ComposeUiTest.count(tag: String, color: Color): Int {
        val pixels = onNodeWithTag(tag).captureToImage().toPixelMap()
        return (0 until pixels.width).sumOf { x -> (0 until pixels.height).count { y -> pixels[x, y] == color } }
    }

    private fun contrast(a: Color, b: Color): Float =
        (max(a.luminance(), b.luminance()) + 0.05f) / (min(a.luminance(), b.luminance()) + 0.05f)

    private companion object {
        const val TEXT = 4.5f
        const val BOUNDARY = 3f
        const val OPAQUE = 0xFF shl 24
        const val START = "start"
        const val FILLED = "filled"
        const val OUTLINED = "outlined"

        /** Fewer pixels than either ring covers. */
        const val RING = 100
    }
}
