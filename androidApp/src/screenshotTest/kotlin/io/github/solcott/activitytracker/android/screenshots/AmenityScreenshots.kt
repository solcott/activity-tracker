package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.segment.PathSamples
import io.github.solcott.activitytracker.app.segment.PathUi
import io.github.solcott.activitytracker.app.segment.SegmentBrowseSamples
import io.github.solcott.activitytracker.app.segment.SegmentBrowseUi
import io.github.solcott.activitytracker.app.segment.SegmentMapSamples
import io.github.solcott.activitytracker.app.segment.SegmentMapUi
import io.github.solcott.activitytracker.app.segment.SegmentSamples
import io.github.solcott.activitytracker.app.segment.SegmentUi
import io.github.solcott.activitytracker.app.site.SiteLayout
import io.github.solcott.activitytracker.app.site.SiteSamples
import io.github.solcott.activitytracker.app.ui.MapSheetDetent

/*
 * Amenities beside places (places/amenities): each page's card at rest and with a row open, on a tall phone (its sheet tall enough to show
 * the card) and an expanded window, light and dark; the browse card pinned; the enlarged segment map's card.
 */

/** The Trail page's "Along the way · 8", folded to five with Show all 8. */
@PreviewTest
@PreviewAmenityPageSizes
@Composable
private fun TrailWithAmenities() {
    ScreenPreview { PathUi(PathSamples.trailWithAmenities) }
}

/** The Trail page with the seasonal water open: its Water and Season lines, its source and Directions, its disc ringed. */
@PreviewTest
@PreviewAmenityPageSizes
@Composable
private fun TrailAmenitySelected() {
    ScreenPreview { PathUi(PathSamples.trailAmenitySelected) }
}

/** The Segment page's card after the profile: water partway, Eagle Point at the End. */
@PreviewTest
@PreviewAmenityPageSizes
@Composable
private fun SegmentWithAmenities() {
    ScreenPreview { SegmentUi(SegmentSamples.segmentWithAmenities) }
}

/** The Segment page with the water open. */
@PreviewTest
@PreviewAmenityPageSizes
@Composable
private fun SegmentAmenitySelected() {
    ScreenPreview { SegmentUi(SegmentSamples.segmentAmenitySelected) }
}

/** A dive site's "Dive centres nearby · 4" before the strips, the sheet raised. */
@PreviewTest
@PreviewAmenityPageSizes
@Composable
private fun DiveSiteNearby() {
    ScreenPreview { SiteLayout(SiteSamples.diveSiteNearby, sheet = MapSheetDetent.Full) }
}

/** The dive site with its nearest centre open: hours, phone and website, its source and Directions. */
@PreviewTest
@PreviewAmenityPageSizes
@Composable
private fun DiveSiteAmenitySelected() {
    ScreenPreview { SiteLayout(SiteSamples.diveSiteAmenitySelected, sheet = MapSheetDetent.Full) }
}

/** A crag's "Nearby · 2": its trailhead and lot. */
@PreviewTest
@PreviewTallPhoneSize
@Composable
private fun CragNearby() {
    ScreenPreview { SiteLayout(SiteSamples.cragNearby, sheet = MapSheetDetent.Full) }
}

/** Trails & roads with the trailhead's car park pinned: its card with Directions and no Open, the area's discs on the map. */
@PreviewTest
@PreviewAmenityPageSizes
@Composable
private fun BrowseAmenityPinned() {
    ScreenPreview { SegmentBrowseUi(SegmentBrowseSamples.browseAmenityPinned) }
}

/** The enlarged segment map with the water tapped: its row, lines and Directions in the card in place of the figures. */
@PreviewTest
@PreviewAmenityPageSizes
@Composable
private fun SegmentMapAmenityPinned() {
    ScreenPreview { SegmentMapUi(SegmentMapSamples.amenityPinned) }
}
