package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.theme.PlaceSignColors
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.line_arrow
import org.jetbrains.compose.resources.vectorResource

/**
 * The mark at a cave's or cavern's centre on a map (cave-dive-sites, DESIGN.md "Place row"): the site's navy ring on the surface colour,
 * holding cave diving's line arrow, so it reads over any tile. Decorative: the page or row names the type.
 */
@Composable
fun LineArrowMapMark(modifier: Modifier = Modifier) {
    val color = PlaceSignColors.diveMark
    Box(
        modifier
            .testTag(LINE_ARROW_MAP_MARK_TAG)
            .size(MAP_RING)
            .shadow(2.dp, CircleShape)
            .background(MaterialTheme.colorScheme.surface, CircleShape)
            .border(2.5.dp, color, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(vectorResource(Res.drawable.line_arrow), contentDescription = null, Modifier.size(MAP_ARROW), tint = color)
    }
}

/** Where a test finds a map's line arrow marks. */
const val LINE_ARROW_MAP_MARK_TAG = "map-line-arrow"

private val MAP_RING = 28.dp
private val MAP_ARROW = 17.dp
