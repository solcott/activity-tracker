package io.github.solcott.activitytracker.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import kotlin.math.max
import kotlin.math.min
import kotlin.test.Test
import kotlin.test.assertTrue

/** Each place sign's lettering reads on its panel (ui/card-pages): the name at least 7:1, the kicker and labels at least 4.5:1. */
class PlaceSignColorsTest {
    private fun contrast(a: Color, b: Color): Float {
        val (hi, lo) = max(a.luminance(), b.luminance()) to min(a.luminance(), b.luminance())
        return (hi + 0.05f) / (lo + 0.05f)
    }

    private val signs =
        listOf(
            "trail" to PlaceSignColors.Trail,
            "paved" to PlaceSignColors.Paved,
            "dive" to PlaceSignColors.Dive,
            "summit" to PlaceSignColors.Summit,
            "crag" to PlaceSignColors.Crag,
            "water" to PlaceSignColors.Water,
            "venue" to PlaceSignColors.Venue,
            "tartan" to PlaceSignColors.Tartan,
        )

    @Test
    fun theTartansMutedLetteringReads() {
        val muted = contrast(PlaceSignColors.Tartan.muted, PlaceSignColors.Tartan.panel)
        assertTrue(muted >= 4.5f, "tartan muted: $muted")
    }

    @Test
    fun theInkReaches7To1OnItsPanel() {
        for ((name, colors) in signs) {
            val ratio = contrast(colors.ink, colors.panel)
            assertTrue(ratio >= 7f, "$name ink: $ratio")
        }
    }

    @Test
    fun theMutedTextReaches4AndAHalfTo1OnItsPanel() {
        for ((name, colors) in signs) {
            val ratio = contrast(colors.muted, colors.panel)
            assertTrue(ratio >= 4.5f, "$name muted: $ratio")
        }
    }

    @Test
    fun theOverheadBandsLinesReach7To1() {
        val title = contrast(PlaceSignColors.Dive.ink, PlaceSignColors.OverheadBand)
        assertTrue(title >= 7f, "band title: $title")
        val line = contrast(PlaceSignColors.OverheadLine, PlaceSignColors.OverheadBand)
        assertTrue(line >= 7f, "band line: $line")
    }
}
