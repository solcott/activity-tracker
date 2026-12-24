package io.github.solcott.activitytracker.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import io.github.solcott.activitytracker.app.ui.adaptive.ShellColors
import kotlin.math.max
import kotlin.math.min
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Every pair a screen draws text or a control boundary in reads in both schemes (ui/accessibility): text 4.5:1, `outline` and
 * `inversePrimary` 3:1 (WCAG 2.2 AA). `outlineVariant`, `scrim` and disabled colours are decoration or inactive, which WCAG exempts.
 */
class BrandSchemeContrastTest {
    private class Pair(val name: String, val threshold: Float, val fg: (ColorScheme) -> Color, val bg: (ColorScheme) -> Color)

    private val surfaces: List<kotlin.Pair<String, (ColorScheme) -> Color>> =
        listOf(
            "surface" to { it.surface },
            "surfaceDim" to { it.surfaceDim },
            "surfaceBright" to { it.surfaceBright },
            "surfaceVariant" to { it.surfaceVariant },
            "surfaceContainerLowest" to { it.surfaceContainerLowest },
            "surfaceContainerLow" to { it.surfaceContainerLow },
            "surfaceContainer" to { it.surfaceContainer },
            "surfaceContainerHigh" to { it.surfaceContainerHigh },
            "surfaceContainerHighest" to { it.surfaceContainerHighest },
        )

    private val onSurfaces: List<Triple<String, Float, (ColorScheme) -> Color>> =
        listOf(
            Triple("onSurface", TEXT, { it.onSurface }),
            Triple("onSurfaceVariant", TEXT, { it.onSurfaceVariant }),
            Triple("primary", TEXT, { it.primary }),
            Triple("secondary", TEXT, { it.secondary }),
            Triple("tertiary", TEXT, { it.tertiary }),
            Triple("error", TEXT, { it.error }),
            Triple("outline", BOUNDARY, { it.outline }),
        )

    private val pairs: List<Pair> =
        listOf(
            Pair("onPrimary on primary", TEXT, { it.onPrimary }, { it.primary }),
            Pair("onPrimaryContainer on primaryContainer", TEXT, { it.onPrimaryContainer }, { it.primaryContainer }),
            Pair("onSecondary on secondary", TEXT, { it.onSecondary }, { it.secondary }),
            Pair("onSecondaryContainer on secondaryContainer", TEXT, { it.onSecondaryContainer }, { it.secondaryContainer }),
            Pair("onTertiary on tertiary", TEXT, { it.onTertiary }, { it.tertiary }),
            Pair("onTertiaryContainer on tertiaryContainer", TEXT, { it.onTertiaryContainer }, { it.tertiaryContainer }),
            Pair("onError on error", TEXT, { it.onError }, { it.error }),
            Pair("onErrorContainer on errorContainer", TEXT, { it.onErrorContainer }, { it.errorContainer }),
            Pair("onBackground on background", TEXT, { it.onBackground }, { it.background }),
            Pair("inverseOnSurface on inverseSurface", TEXT, { it.inverseOnSurface }, { it.inverseSurface }),
            Pair("inversePrimary on inverseSurface", BOUNDARY, { it.inversePrimary }, { it.inverseSurface }),
        ) +
            onSurfaces.flatMap { (fg, threshold, fgOf) ->
                surfaces.map { (bg, bgOf) -> Pair("$fg on $bg", threshold, fgOf, bgOf) }
            }

    private fun contrast(a: Color, b: Color): Float {
        val (hi, lo) = max(a.luminance(), b.luminance()) to min(a.luminance(), b.luminance())
        return (hi + 0.05f) / (lo + 0.05f)
    }

    private fun failures(name: String, scheme: ColorScheme): List<String> = pairs.mapNotNull { pair ->
        val ratio = contrast(pair.fg(scheme), pair.bg(scheme))
        "$name ${pair.name}: $ratio < ${pair.threshold}".takeIf { ratio < pair.threshold }
    }

    @Test
    fun everyPairReadsInTheLightScheme() {
        val failed = failures("BrandLight", BrandLight)
        assertTrue(failed.isEmpty(), failed.joinToString("\n"))
    }

    @Test
    fun everyPairReadsInTheDarkScheme() {
        val failed = failures("BrandDark", BrandDark)
        assertTrue(failed.isEmpty(), failed.joinToString("\n"))
    }

    /**
     * The dot that says You has something in the Inbox (ui/app-shell) reads on its ring, which is the bar's own ground: dusk, attached dusk
     * and the web's sky.
     */
    @Test
    fun theInboxDotReadsOnItsRing() {
        val pairs =
            listOf("light" to ShellColors.Light, "dark" to ShellColors.Dark).flatMap { (mode, colors) ->
                listOf("$mode dusk" to (colors.onDusk to colors.dusk), "$mode attached dusk" to (colors.onDusk to colors.duskAttached))
            } +
                listOf("light" to WebChromeLight, "dark" to WebChromeDark).map { (mode, colors) ->
                    "$mode sky" to (colors.onSky to colors.sky)
                }
        pairs.forEach { (name, pair) -> assertTrue(contrast(pair.first, pair.second) >= BOUNDARY, name) }
    }

    private companion object {
        const val TEXT = 4.5f
        const val BOUNDARY = 3f
    }
}
