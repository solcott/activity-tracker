package io.github.solcott.activitytracker.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/**
 * A place sign's colours (DESIGN.md "Place sign"): its [panel], the [ink] of its name and figures, the [muted] ink of its kicker and
 * labels, and its [detail] (the trail sign's routed groove, the paved sign's edge lines). They mean the sign's kind of place, so they are
 * the same in a dark theme, where the paved and dive signs add a hairline [edge] to part them from the dark sheet. The iOS app's
 * `PlaceSignStyle` holds the same values, its opaque ones in its asset catalog (`PlaceSignCatalogTest`).
 */
@Immutable
class PlaceSignColors private constructor(val panel: Color, val ink: Color, val muted: Color, val detail: Color, val edge: Color?) {
    companion object {
        /** Park brown with cream lettering: a dirt, mixed or unknown trail. */
        val Trail: PlaceSignColors =
            PlaceSignColors(
                panel = Color(0xFF5A3E2B),
                ink = Color(0xFFF3E6C8),
                muted = Color(0xFFD9C6A3),
                detail = Color(0x66D9C6A3),
                edge = null,
            )

        /** Asphalt with white lettering and edge lines: a paved trail or a road. */
        val Paved: PlaceSignColors =
            PlaceSignColors(
                panel = Color(0xFF2B2B2B),
                ink = Color.White,
                muted = Color(0xFFC9C9C9),
                detail = Color(0xB3FFFFFF),
                edge = Color(0x33FFFFFF),
            )

        /**
         * A dive site's ring and line arrow, in a row and on a map: the dive sign's navy, or its pale blue on a dark surface, where the
         * navy wouldn't show.
         */
        val diveMark: Color
            @Composable @ReadOnlyComposable get() = if (MaterialTheme.colorScheme.surface.luminance() < HALF) Dive.muted else Dive.panel

        private const val HALF = 0.5f

        /** Diver-down navy with white lettering: a dive site. */
        val Dive: PlaceSignColors =
            PlaceSignColors(
                panel = Color(0xFF1A3A8F),
                ink = Color.White,
                muted = Color(0xFFC9D4F2),
                detail = Color(0xFFC9D4F2),
                edge = Color(0x33FFFFFF),
            )

        /**
         * Granite with near-white lettering and faint engraved contour rings: a summit or pass (sites/summits). Its tile is [ink] holding
         * the glyph and elevation in [panel].
         */
        val Summit: PlaceSignColors =
            PlaceSignColors(
                panel = Color(0xFF3D4148),
                ink = Color(0xFFF4F4F2),
                muted = Color(0xFFC4C8CE),
                detail = Color(0x14FFFFFF),
                edge = Color(0x33FFFFFF),
            )

        /**
         * Rust sandstone with cream lettering and faint cross-bedding lines: a crag or boulder field (sites/crags). Its tile is [ink]
         * holding the carabiner or boulder and the grades in [panel].
         */
        val Crag: PlaceSignColors =
            PlaceSignColors(
                panel = Color(0xFF7A3B1E),
                ink = Color(0xFFF7EADB),
                muted = Color(0xFFE2C6AA),
                detail = Color(0x0EFFFFFF),
                edge = Color(0x33FFFFFF),
            )

        /**
         * Sea-glass teal with light lettering and faint swell arcs: a surf or swim spot (sites/water-spots). Its tile is [ink] holding the
         * spot's glyph and its break or water in [panel].
         */
        val Water: PlaceSignColors =
            PlaceSignColors(
                panel = Color(0xFF0B5563),
                ink = Color(0xFFEAF6F4),
                muted = Color(0xFFA9D2CD),
                detail = Color(0x0FFFFFFF),
                edge = Color(0x33FFFFFF),
            )

        /** A whitewater section's long current lines across [Water]'s board: white at about 10% (segments/path-page). */
        val CurrentLine: Color = Color(0x1AFFFFFF)

        /**
         * Steel blue-grey with light lettering and faint horizontal lines: an indoor venue (sites/venues). Its roof tile and facility chips
         * are [ink] holding their glyphs and words in [panel].
         */
        val Venue: PlaceSignColors =
            PlaceSignColors(
                panel = Color(0xFF2C4757),
                ink = Color(0xFFEAF1F5),
                muted = Color(0xFFB4C8D3),
                detail = Color(0x0BFFFFFF),
                edge = Color(0x33FFFFFF),
            )

        /**
         * A running track's terracotta tartan with warm white lettering (segments/lap-tracks). Its lane lines are [LaneLine] in the paved
         * sign's centre line's row, and its lap tile is [ink] holding the lap oval and the lap in [panel].
         */
        val Tartan: PlaceSignColors =
            PlaceSignColors(
                panel = Color(0xFF8F3522),
                ink = Color(0xFFFFF4EE),
                muted = Color(0xFFF5D5C8),
                detail = Color(0x00000000),
                edge = Color(0x33FFFFFF),
            )

        /** A running track's white lane lines. */
        val LaneLine: Color = Color(0xFFFFFFFF)

        /** The red of a velodrome's or circuit's kerb band, between [KerbWhite] blocks (segments/lap-tracks). */
        val KerbRed: Color = Color(0xFFC8312A)

        /** The white of a kerb band. */
        val KerbWhite: Color = Color(0xFFFFFFFF)

        /** The paved sign's centre line. */
        val CentreLine: Color = Color(0xFFF2C200)

        /**
         * The overhead band at the foot of a cave's or cavern's dive sign (cave-dive-sites): the dive navy darkened. Its title is [Dive]'s
         * white ink and its line [OverheadLine], each at least 7:1 on it.
         */
        val OverheadBand: Color = Color(0xFF10275F)

        /** The overhead band's line under its title. */
        val OverheadLine: Color = Color(0xFFE3E9F8)

        /** The hairline parting the overhead band from the sign above it: white at 14%. */
        val OverheadRule: Color = Color(0x24FFFFFF)

        /** The diver-down flag's red; its stripe is white. */
        val FlagRed: Color = Color(0xFFD21F26)

        /** The trail sign's tile behind its rating shapes. */
        val RatingTile: Color = Color(0xFFF3E6C8)
    }
}
