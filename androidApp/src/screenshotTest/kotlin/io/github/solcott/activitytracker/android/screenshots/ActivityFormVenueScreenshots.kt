package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.edit.EditActivitySamples
import io.github.solcott.activitytracker.app.record.VenueField
import io.github.solcott.activitytracker.app.ui.ActivityFormVenueStrip
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripCard

/**
 * The Venue strip opened in the About card's strip card (sites/venues): the venue the track starts in first, the athlete's venues by
 * sessions, the Nearby ask with Use my location, None and the search.
 */
@PreviewTest
@PreviewComponentVariants
@Composable
private fun ActivityFormVenueStripOpen() {
    VenueStrip(EditActivitySamples.venueField)
}

/** After Use my location: the pools within 25 km under Near you, nearest first, with their distances; matching off on the line. */
@PreviewTest
@PreviewComponentVariants
@Composable
private fun ActivityFormVenueStripNearby() {
    VenueStrip(EditActivitySamples.venueFieldNearby)
}

/** After a refusal: "Location is off. Search by name below." with where to turn it on, and no second ask. */
@PreviewTest
@PreviewComponentVariants
@Composable
private fun ActivityFormVenueStripDenied() {
    VenueStrip(EditActivitySamples.venueFieldDenied)
}

@Composable
private fun VenueStrip(field: VenueField) {
    ComponentPreview { AppStripCard { ActivityFormVenueStrip(field, isOpen = true, enabled = true, onToggle = {}) } }
}
