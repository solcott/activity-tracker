package io.github.solcott.activitytracker.app.settings

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.ui.chart.zoneColor
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.data.chart.ZoneTone
import kotlin.test.Test
import kotlin.test.assertTrue

/** The text on every zone's block reads at 4.5:1 or better in both themes (WCAG 1.4.3, "Zone blocks"). */
@OptIn(ExperimentalTestApi::class)
class ZoneBlocksContrastTest {
    @Test fun lightTheme() = everyToneReads(dark = false)

    @Test fun darkTheme() = everyToneReads(dark = true)

    private fun everyToneReads(dark: Boolean) = runComposeUiTest {
        val colors = mutableMapOf<ZoneTone, Color>()
        setContent { AppPreview(darkTheme = dark) { ZoneTone.entries.forEach { colors[it] = zoneColor(it) } } }
        waitForIdle()

        for ((tone, color) in colors) {
            val ink = if (ZoneBand.takesLightInk(tone, dark)) Color.White else ZONE_INK
            val lighter = maxOf(ink.luminance(), color.luminance())
            val darker = minOf(ink.luminance(), color.luminance())
            val ratio = (lighter + FLARE) / (darker + FLARE)
            assertTrue(ratio >= 4.5f, "$tone, dark $dark: $ratio")
        }
        assertTrue(colors.size == ZoneTone.entries.size)
    }
}

private const val FLARE = 0.05f
