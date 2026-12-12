package io.github.solcott.activitytracker.data.layout

import androidx.compose.runtime.Immutable

/**
 * The app shells' colours (ui/app-shell), as ARGB values both UIs read: Compose's `ShellColors` and the web chrome's dusk and near range
 * are built from these, and the iOS catalog's shell colours are checked against them by a Swift test, so no platform can drift.
 *
 * Dusk is the ground of navigation and of the Your week card; Ridgeline Violet the selected destination's pill and Add; past days' bars are
 * the near range's darker violet and today's bar white. Dark mode lifts the floating dusk one step and edges it with a violet hairline on
 * Night Ground, and puts attached navigation (Android's bar and rail) on a deeper dusk.
 */
@Immutable
data class ShellPalette(
    /** Navigation's ground and the Your week card's. */
    val dusk: Long,
    /** Attached navigation's ground: Android's bar and rail. */
    val duskAttached: Long,
    /** The 1px edge of floating dusk on a dark page; transparent on a light one. */
    val hairline: Long,
    /** The selected destination's pill, and Add. */
    val selected: Long,
    /** Text and icons on dusk. */
    val onDusk: Long,
    /** Secondary text on dusk: the card's labels and dates. */
    val onDuskMuted: Long,
    /** A past day's bar. */
    val barPast: Long,
    /** Today's bar. */
    val barToday: Long,
    /** A day with nothing in it, up to today: a low bar. */
    val barEmpty: Long,
    /** A day after today: a fainter low bar. */
    val barFuture: Long,
    /** The web sky's near range, the lighter violet past days' bars share a family with. */
    val nearRange: Long,
) {
    companion object {
        private const val DUSK = 0xFF2B2140
        private const val VIOLET = 0xFF5B3FC4
        private const val WHITE = 0xFFFFFFFF

        val Light: ShellPalette =
            ShellPalette(
                dusk = DUSK,
                duskAttached = DUSK,
                hairline = 0x00CABEFF,
                selected = VIOLET,
                onDusk = WHITE,
                onDuskMuted = 0xB8FFFFFF,
                barPast = 0xFF9C86F0,
                barToday = WHITE,
                barEmpty = 0x33FFFFFF,
                barFuture = 0x1AFFFFFF,
                nearRange = 0xFFB9A8FF,
            )

        val Dark: ShellPalette =
            ShellPalette(
                dusk = 0xFF2A2140,
                duskAttached = 0xFF1E1830,
                // #CABEFF at 15%.
                hairline = 0x26CABEFF,
                selected = VIOLET,
                onDusk = WHITE,
                onDuskMuted = 0xB3FFFFFF,
                barPast = 0xFF8E78E0,
                barToday = WHITE,
                barEmpty = 0x33FFFFFF,
                barFuture = 0x1AFFFFFF,
                nearRange = 0xFFB9A8FF,
            )

        /** The palette for a page in [dark] mode or not. */
        fun of(dark: Boolean): ShellPalette = if (dark) Dark else Light
    }
}
