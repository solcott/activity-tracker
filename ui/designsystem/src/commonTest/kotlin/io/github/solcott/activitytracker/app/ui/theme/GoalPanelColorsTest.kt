package io.github.solcott.activitytracker.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import kotlin.math.max
import kotlin.math.min
import kotlin.test.Test
import kotlin.test.assertTrue

/** A goal panel reads in both schemes (ui/accessibility): words 4.5:1, and the line that carries the fill's edge 3:1. */
class GoalPanelColorsTest {
    private fun contrast(a: Color, b: Color): Float =
        (max(a.luminance(), b.luminance()) + 0.05f) / (min(a.luminance(), b.luminance()) + 0.05f)

    @Test
    fun wordsReadOnThePanelTheFillAndTheMetViolet() {
        for ((dark, scheme) in listOf(false to BrandLight, true to BrandDark)) {
            val fill = GoalPanelColors.fill(dark)
            val pairs =
                listOf(
                    "words on the panel" to (scheme.onSurface to scheme.surfaceContainer),
                    "muted words on the panel" to (scheme.onSurfaceVariant to scheme.surfaceContainer),
                    "words on the fill" to (scheme.onSurface to fill),
                    "muted words on the fill" to (scheme.onSurfaceVariant to fill),
                    "words on met" to (GoalPanelColors.OnMet to GoalPanelColors.Met),
                )
            pairs.forEach { (name, pair) ->
                val ratio = contrast(pair.first, pair.second)
                assertTrue(ratio >= 4.5f, "$name, dark=$dark: $ratio")
            }
            val line = contrast(scheme.primary, scheme.surfaceContainer)
            assertTrue(line >= 3f, "the line against the panel, dark=$dark: $line")
        }
    }
}
