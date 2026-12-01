package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The width of the side pane an `Expanded` page puts beside its cards: the activity page's map and the profile's header. */
val SidePaneWidth: Dp = 400.dp

/** The widest a page's cards beside a [SidePaneWidth] pane get, so a very wide window doesn't stretch them. */
val CardsMaxWidth: Dp = 1040.dp

/** From this width a page's cards beside the side pane sit two up; narrower, one column. */
val TwoUpCardsMinWidth: Dp = 640.dp
