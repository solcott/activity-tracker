package io.github.solcott.activitytracker.app.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * A goal panel's fills (DESIGN.md "Goal panel"). Its ground is the tile tone, `surfaceContainer`; the line along the fill's foot is
 * `primary`; the words and notches are `onSurface`.
 */
object GoalPanelColors {
    private val LightFill = Color(0xFFD9CFFA)
    private val DarkFill = Color(0xFF453A78)

    /** As wide as the share done, under ink. */
    fun fill(dark: Boolean): Color = if (dark) DarkFill else LightFill

    /** A met goal's whole panel, the same in light and dark. */
    val Met = Color(0xFF5B3FC4)

    /** What reads on [Met]. */
    val OnMet = Color.White
}
