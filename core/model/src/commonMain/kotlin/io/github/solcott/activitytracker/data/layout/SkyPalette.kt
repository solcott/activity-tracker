package io.github.solcott.activitytracker.data.layout

import androidx.compose.runtime.Immutable

/**
 * The sky's colours (ui/web-shell, ui/phone-sky) as ARGB values both UIs read: the web's bar and headings, Android's and iOS's tab headings
 * and sign-in. The sky is the brand violet, deepened in dark mode so white type keeps its contrast on it.
 */
@Immutable
data class SkyPalette(
    val sky: Long,
    /** Titles, figures and icons on the sky. */
    val onSky: Long,
    /** A figure's label and a heading's second line. */
    val onSkyMuted: Long,
    /** The range behind: last week. */
    val farRange: Long,
    /** The range in front, meeting the page: this week. */
    val nearRange: Long,
    /** Today's peak on a phone, as today's bar is white on dusk. */
    val today: Long,
    /** The weekdays' initials along the near range's foot. */
    val onNearRange: Long,
) {
    companion object {
        private const val WHITE = 0xFFFFFFFF
        private const val WHITE_MUTED = 0xCCFFFFFF

        val Light: SkyPalette =
            SkyPalette(
                sky = ShellPalette.Light.selected,
                onSky = WHITE,
                onSkyMuted = WHITE_MUTED,
                farRange = SkyRanges.FAR_LIGHT,
                nearRange = ShellPalette.Light.nearRange,
                today = WHITE,
                onNearRange = ShellPalette.Light.dusk,
            )

        val Dark: SkyPalette =
            SkyPalette(
                sky = 0xFF33267A,
                onSky = WHITE,
                onSkyMuted = WHITE_MUTED,
                farRange = 0xFF4A3A9E,
                nearRange = 0xFF6E5AC8,
                today = WHITE,
                onNearRange = WHITE,
            )

        /** The palette for a page in [dark] mode or not. */
        fun of(dark: Boolean): SkyPalette = if (dark) Dark else Light
    }
}
