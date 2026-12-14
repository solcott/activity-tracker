package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.segment.VenueGlyph
import io.github.solcott.activitytracker.app.ui.theme.PlaceSignColors
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.ic_venue_hold
import io.github.solcott.activitytracker.composeApp.resources.ic_venue_pool
import io.github.solcott.activitytracker.composeApp.resources.ic_venue_roof
import io.github.solcott.activitytracker.composeApp.resources.ic_venue_skate
import io.github.solcott.activitytracker.composeApp.resources.ic_venue_track
import org.jetbrains.compose.resources.vectorResource

/** An indoor venue's glyph as a vector (sites/venues): the roof, the hold, the pool's waves, the skate or the track's oval. */
@Composable
fun venueGlyph(glyph: VenueGlyph): ImageVector =
    vectorResource(
        when (glyph) {
            VenueGlyph.Roof -> Res.drawable.ic_venue_roof
            VenueGlyph.Hold -> Res.drawable.ic_venue_hold
            VenueGlyph.Pool -> Res.drawable.ic_venue_pool
            VenueGlyph.Skate -> Res.drawable.ic_venue_skate
            VenueGlyph.Track -> Res.drawable.ic_venue_track
        },
    )

/**
 * A venue's steel swatch holding [glyph] (its lead facility's) in the sign's ink (sites/venues; the summit swatch's rule): a place row's
 * mark at its default [size], and at 16dp the story's and feed card's. Decorative: the name beside it says what it is.
 */
@Composable
fun VenueSwatch(glyph: VenueGlyph, modifier: Modifier = Modifier, size: Dp = VENUE_SWATCH) {
    val colors = PlaceSignColors.Venue
    Box(
        modifier.size(size).background(colors.panel, RoundedCornerShape(size * CORNER_SHARE)).testTag(TestTags.PLACE_MARK_VENUE),
        contentAlignment = Alignment.Center,
    ) {
        Icon(venueGlyph(glyph), contentDescription = null, Modifier.size(size * GLYPH_SHARE), tint = colors.ink)
    }
}

/** A place row's swatch, as the other kinds' (22dp, a 5dp corner, a 15dp glyph). */
private val VENUE_SWATCH: Dp = 22.dp
private const val CORNER_SHARE = 5f / 22f
private const val GLYPH_SHARE = 15f / 22f
