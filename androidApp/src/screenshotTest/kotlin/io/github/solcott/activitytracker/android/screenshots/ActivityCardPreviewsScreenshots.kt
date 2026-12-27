@file:Suppress("TooManyFunctions") // One preview per card.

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

/** A strength session's sets by exercise on the tonal tile (feed/effort-pictures). */
@PreviewTest
@PreviewCardVariants
@Composable
private fun ActivityCardPictureSets() {
    PreviewCard(ActivityCardSamples.sets)
}

/** The same beside one photo: the sets as bars in the small tile. */
@PreviewTest
@PreviewCardVariants
@Composable
private fun ActivityCardPictureSetsPhoto() {
    PreviewCard(ActivityCardSamples.setsPhoto)
}

/** The same with four photos: "+2" on the second, above the sets. */
@PreviewTest
@PreviewCardVariants
@Composable
private fun ActivityCardPictureSetsPhotos() {
    PreviewCard(ActivityCardSamples.setsPhotos)
}

/** Six exercises, long names wrapping, and "2 more". */
@PreviewTest
@PreviewCardVariants
@Composable
private fun ActivityCardPictureManySets() {
    PreviewCard(ActivityCardSamples.manySets)
}

/** Sets with no weight, as long as their reps. */
@PreviewTest
@PreviewCardVariants
@Composable
private fun ActivityCardPictureBodyweight() {
    PreviewCard(ActivityCardSamples.bodyweight)
}

/** Three rounds of two exercises: a row each. */
@PreviewTest
@PreviewCardVariants
@Composable
private fun ActivityCardPictureCircuit() {
    PreviewCard(ActivityCardSamples.circuit)
}

/** A pool swim's lengths, with a gap at each rest. */
@PreviewTest
@PreviewCardVariants
@Composable
private fun ActivityCardPictureLengths() {
    PreviewCard(ActivityCardSamples.lengths)
}

/** A hundred lengths without a rest. */
@PreviewTest
@PreviewCardVariants
@Composable
private fun ActivityCardPictureManyLengths() {
    PreviewCard(ActivityCardSamples.manyLengths)
}

/** A climb's routes up to their grades, the attempt dashed and hollow. */
@PreviewTest
@PreviewCardVariants
@Composable
private fun ActivityCardPictureRoutes() {
    PreviewCard(ActivityCardSamples.routes)
}

/** Fourteen routes: the hardest alone labelled. */
@PreviewTest
@PreviewCardVariants
@Composable
private fun ActivityCardPictureManyRoutes() {
    PreviewCard(ActivityCardSamples.manyRoutes)
}

/** Yoga's heart rate, broken where the strap dropped out. */
@PreviewTest
@PreviewCardVariants
@Composable
private fun ActivityCardPictureHeartRate() {
    PreviewCard(ActivityCardSamples.heartRate)
}

/** An indoor ride's power, with its average in place of speed. */
@PreviewTest
@PreviewCardVariants
@Composable
private fun ActivityCardPictureIndoorRide() {
    PreviewCard(ActivityCardSamples.indoorRide)
}

/** A ski day whose map is hidden: a bar a run. */
@PreviewTest
@PreviewCardVariants
@Composable
private fun ActivityCardPictureRunsNoMap() {
    PreviewCard(ActivityCardSamples.runsNoMap)
}

/** Nothing to picture: the time alone, larger. */
@PreviewTest
@PreviewCardVariants
@Composable
private fun ActivityCardPictureTimeOnly() {
    PreviewCard(ActivityCardSamples.timeOnly)
}

/** PRs over distances and on segments (feed/activity-highlights): the longest leads the line, over a met goal and the splits. */
@PreviewTest
@PreviewCardVariants
@Composable
private fun ActivityCardHighlightDistancePr() {
    PreviewCard(ActivityCardSamples.distancePr)
}

/** One segment PR, named, its long name whole. */
@PreviewTest
@PreviewCardVariants
@Composable
private fun ActivityCardHighlightSegmentPr() {
    PreviewCard(ActivityCardSamples.segmentPr)
}

/** A first time on a summit: its icon and words, with no badge. */
@PreviewTest
@PreviewCardVariants
@Composable
private fun ActivityCardHighlightFirstSummit() {
    PreviewCard(ActivityCardSamples.firstSummit)
}

/** A new hardest send under a climb's effort picture and figures. */
@PreviewTest
@PreviewCardVariants
@Composable
private fun ActivityCardHighlightHardestSend() {
    PreviewCard(ActivityCardSamples.hardestSend)
}
