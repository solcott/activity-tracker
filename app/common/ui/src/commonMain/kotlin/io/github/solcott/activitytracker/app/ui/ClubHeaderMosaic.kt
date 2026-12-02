package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import io.github.solcott.activitytracker.app.RouteEnds
import io.github.solcott.activitytracker.app.club.ClubMosaic

/**
 * A club page's header (clubs/club-page, design D9): the activity page's mosaic with the club's cover photo as the large tile, two thirds
 * wide, and its home area's map beside it; either alone fills the width. The map is static and marks no start or end, and outlines the area
 * dashed in ink, never violet (DESIGN.md: violet is for doing). Decorative: the club's name is always shown under it.
 */
@Composable
fun ClubHeaderMosaic(mosaic: ClubMosaic, modifier: Modifier = Modifier, height: Dp = CLUB_MOSAIC_HEIGHT) {
    Row(modifier.fillMaxWidth().height(height), horizontalArrangement = Arrangement.spacedBy(MOSAIC_GAP)) {
        val tile = Modifier.fillMaxHeight().clip(MOSAIC_TILE_SHAPE).background(MaterialTheme.colorScheme.surfaceVariant)
        mosaic.cover?.let { cover ->
            AsyncImage(
                cover,
                contentDescription = null,
                modifier = Modifier.weight(if (mosaic.both) LARGE_SHARE else 1f).then(tile),
                contentScale = ContentScale.Crop,
            )
        }
        mosaic.outline?.let { outline ->
            ActivityMap(outline, Modifier.weight(1f).then(tile), height = height, ends = RouteEnds.HIDDEN, area = true)
        }
    }
}

/** A club header's mosaic height, lower than an activity's so the club's name and way in stay in the first viewport. */
val CLUB_MOSAIC_HEIGHT = 180.dp
