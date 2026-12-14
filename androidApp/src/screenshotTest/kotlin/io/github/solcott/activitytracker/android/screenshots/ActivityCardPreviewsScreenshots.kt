package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.activitylist.ActivityCardSamples
import io.github.solcott.activitytracker.app.ui.ActivityCard
import io.github.solcott.activitytracker.lexicon.app.ActivityView

/** The feed card's previews (feed/feed-cards), one card each, so none is cut off by the preview's frame. */
@Composable
private fun PreviewCard(activity: ActivityView, likeable: Boolean = true) {
    ComponentPreview {
        ActivityCard(
            activity,
            onClick = {},
            onAuthorClick = {},
            onLike = if (likeable) ({}) else null,
            onOpenMedia = {},
            onOpenComments = {},
        )
    }
}

/** A ride with its route and three photos: the mosaic heads the card, then the author line, title, figures and the action row. */
@PreviewTest
@PreviewCardVariants
@Composable
private fun ActivityCardMosaic() {
    PreviewCard(ActivityCardSamples.mosaic)
}

/** A run with its route and laps: the route heads the card and the splits follow the figures, under a hairline. */
@PreviewTest
@PreviewCardVariants
@Composable
private fun ActivityCardRouteAndSplits() {
    PreviewCard(ActivityCardSamples.routeSplits)
}

/** A ski day's map with its runs under a hairline and their title. */
@PreviewTest
@PreviewCardVariants
@Composable
private fun ActivityCardRunsUnderTheMap() {
    PreviewCard(ActivityCardSamples.runs)
}

/** A warned ride: the warning above the picture, read before it. */
@PreviewTest
@PreviewCardVariants
@Composable
private fun ActivityCardWarned() {
    PreviewCard(ActivityCardSamples.warned)
}

/** A treadmill run's splits with no route: the chart heads the card on its tonal tile, its title and summary at its top. */
@PreviewTest
@PreviewComponentVariants
@Composable
private fun ActivityCardSplits() {
    PreviewCard(ActivityCardSamples.splits)
}

/** A dive's depth line with no route: the chart heads the card, its deepest point beside the title. */
@PreviewTest
@PreviewComponentVariants
@Composable
private fun ActivityCardDepth() {
    PreviewCard(ActivityCardSamples.depth)
}

/** A strength session with nothing to picture: the card opens with its author line. */
@PreviewTest
@PreviewComponentVariants
@Composable
private fun ActivityCardStrength() {
    PreviewCard(ActivityCardSamples.strength)
}

/** The viewer's own Followers ride: its badge and lock, and the like count without a Like button. */
@PreviewTest
@PreviewComponentVariants
@Composable
private fun ActivityCardOwn() {
    PreviewCard(ActivityCardSamples.own, likeable = false)
}

/** A climb whose ticks the viewer may see: 5.11c Hardest in place of distance, 3 Routes and the time (climbing/route-ticks). */
@PreviewTest
@PreviewComponentVariants
@Composable
private fun ActivityCardClimb() {
    PreviewCard(ActivityCardSamples.climb)
}

/**
 * A pool swim at a venue whose visit the viewer may see (sites/venues): the venue's name with its 16dp steel pool swatch under the title.
 */
@PreviewTest
@PreviewCardVariants
@Composable
private fun ActivityCardPoolSwimAtVenue() {
    PreviewCard(ActivityCardSamples.poolSwim)
}
