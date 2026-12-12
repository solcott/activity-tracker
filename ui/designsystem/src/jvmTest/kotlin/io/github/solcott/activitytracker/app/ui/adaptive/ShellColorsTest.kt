package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.ui.graphics.Color
import io.github.solcott.activitytracker.app.ui.theme.WebChromeLight
import kotlin.test.Test
import kotlin.test.assertEquals

/** The shells' colours (ui/app-shell): the brief's values, light and dark, and the web chrome built from the same constants. */
class ShellColorsTest {
    @Test
    fun lightIsDuskWithVioletAndTheNearRangesBars() {
        val light = ShellColors.Light
        assertEquals(Color(0xFF2B2140), light.dusk)
        assertEquals(Color(0xFF2B2140), light.duskAttached)
        assertEquals(Color(0xFF5B3FC4), light.selected)
        assertEquals(Color(0xFF9C86F0), light.barPast)
        assertEquals(Color.White, light.barToday)
        assertEquals(Color.White, light.onDusk)
        assertEquals(0f, light.hairline.alpha)
    }

    @Test
    fun darkLiftsTheDuskWithAHairlineAndDeepensAttachedNavigation() {
        val dark = ShellColors.Dark
        assertEquals(Color(0xFF2A2140), dark.dusk)
        assertEquals(Color(0xFF1E1830), dark.duskAttached)
        assertEquals(Color(0x26CABEFF), dark.hairline)
        assertEquals(Color(0xFF8E78E0), dark.barPast)
        assertEquals(Color.White, dark.barToday)
        assertEquals(Color(0xFF5B3FC4), dark.selected)
    }

    @Test
    fun theWebChromesDuskAndNearRangeAreTheShells() {
        assertEquals(ShellColors.Light.dusk, WebChromeLight.dusk)
        assertEquals(ShellColors.Light.selected, WebChromeLight.sky)
        assertEquals(Color(0xFFB9A8FF), WebChromeLight.nearRange)
    }
}
