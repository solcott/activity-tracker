package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.data.layout.PaneSizes

/** The width of the side pane an `Expanded` page puts beside its cards: the activity page's map and the profile's header. */
val SidePaneWidth: Dp = 400.dp

/** The widest a page's cards beside a [SidePaneWidth] pane get, so a very wide window doesn't stretch them. */
val CardsMaxWidth: Dp = 1040.dp

/** From this width a page's cards beside the side pane sit two up; narrower, one column. */
val TwoUpCardsMinWidth: Dp = PaneSizes.TWO_UP_CARDS_MIN_WIDTH.dp

/** The width of a place page's pane beside its map (a segment's, a trail's or road's, a dive site's), headed by the place's sign. */
val PlacePaneWidth: Dp = PaneSizes.PLACE_PANE_WIDTH.dp
