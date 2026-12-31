package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import io.github.solcott.activitytracker.app.ui.theme.WebChromeDark
import io.github.solcott.activitytracker.app.ui.theme.WebChromeLight
import kotlin.math.max
import kotlin.math.min
import kotlin.test.Test
import kotlin.test.assertTrue

/** What a violet header draws reads on dusk and on both of the web's skies (feed/activity-page-layout): text 4.5:1, a boundary 3:1. */
class HeaderColorsTest {
    private val grounds =
        listOf(
            "light dusk" to ShellColors.Light.dusk,
            "dark dusk" to ShellColors.Dark.dusk,
            "light sky" to WebChromeLight.sky,
            "dark sky" to WebChromeDark.sky,
        )

    private class Drawn(val name: String, val least: Float, val fg: (ColorScheme) -> Color, val bg: (ColorScheme) -> Color)

    private val marks: List<Pair<String, (ColorScheme) -> Color>> =
        listOf(
            "text" to { it.onSurface },
            "muted text" to { it.onSurfaceVariant },
            "a mark" to { it.primary },
            "a medal" to { it.tertiary },
            "an error" to { it.error },
        )

    private val drawn: List<Drawn> =
        marks.flatMap { (name, fg) ->
            listOf(
                Drawn("$name on the ground", TEXT, fg, { it.surface }),
                Drawn("$name on a picture's tile", TEXT, fg, { it.surfaceContainerHigh }),
            )
        } +
            Drawn("an audience badge", TEXT, { it.onSecondaryContainer }, { it.secondaryContainer }) +
            Drawn("an outline", BOUNDARY, { it.outline }, { it.surface })

    @Test
    fun everythingInTheHeaderReads() {
        val failed = grounds.flatMap { (ground, color) ->
            val scheme = headerScheme(color)
            drawn.mapNotNull {
                val ratio = contrast(it.fg(scheme), it.bg(scheme))
                "${it.name}, $ground: $ratio < ${it.least}".takeIf { _ -> ratio < it.least }
            }
        }
        assertTrue(failed.isEmpty(), failed.joinToString("\n"))
    }

    @Test
    fun thePodiumsGoldReadsOnDuskAndUnderItsInk() {
        val pairs =
            listOf(
                "gold on light dusk" to contrast(PodiumGold, ShellColors.Light.dusk),
                "gold on dark dusk" to contrast(PodiumGold, ShellColors.Dark.dusk),
                "ink on gold" to contrast(OnPodiumGold, PodiumGold),
            )
        val failed = pairs.filter { it.second < TEXT }
        assertTrue(failed.isEmpty(), failed.joinToString())
    }

    private fun contrast(a: Color, b: Color): Float =
        (max(a.luminance(), b.luminance()) + 0.05f) / (min(a.luminance(), b.luminance()) + 0.05f)

    private companion object {
        const val TEXT = 4.5f
        const val BOUNDARY = 3f
    }
}
