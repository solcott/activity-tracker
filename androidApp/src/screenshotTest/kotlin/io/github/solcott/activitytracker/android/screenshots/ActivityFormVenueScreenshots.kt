package io.github.solcott.activitytracker.android.screenshots

import android.content.res.Configuration.UI_MODE_NIGHT_YES
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.edit.EditActivitySamples
import io.github.solcott.activitytracker.app.record.ManualActivitySamples
import io.github.solcott.activitytracker.app.record.VenueField
import io.github.solcott.activitytracker.app.ui.ActivityFormVenueStrip
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroup

/** The open strip runs past a component's frame: light and dark, at 1x and 1.5x, tall enough to show None and the search whole. */
@Preview(name = "light", widthDp = 400, heightDp = 1_000, device = SCREENSHOT_DEVICE)
@Preview(name = "light-large-text", widthDp = 400, heightDp = 1_400, fontScale = 1.5f, device = SCREENSHOT_DEVICE)
@Preview(name = "dark", widthDp = 400, heightDp = 1_000, uiMode = UI_MODE_NIGHT_YES, device = SCREENSHOT_DEVICE)
@Preview(
    name = "dark-large-text",
    widthDp = 400,
    heightDp = 1_400,
    uiMode = UI_MODE_NIGHT_YES,
    fontScale = 1.5f,
    device = SCREENSHOT_DEVICE,
)
private annotation class PreviewTallStrip

/**
 * The Venue strip opened in the About card's strip card (sites/venues): the venue the track starts in first, the athlete's venues by
 * sessions, the Nearby ask with Use my location, None and the search.
 */
@PreviewTest
@PreviewTallStrip
@Composable
private fun ActivityFormVenueStripOpen() {
    VenueStrip(EditActivitySamples.venueField)
}

/** After Use my location: the pools within 25 km under Near you, nearest first, with their distances; matching off on the line. */
@PreviewTest
@PreviewTallStrip
@Composable
private fun ActivityFormVenueStripNearby() {
    VenueStrip(EditActivitySamples.venueFieldNearby)
}

/** After a refusal: "Location is off. Search by name below." with where to turn it on, and no second ask. */
@PreviewTest
@PreviewTallStrip
@Composable
private fun ActivityFormVenueStripDenied() {
    VenueStrip(EditActivitySamples.venueFieldDenied)
}

@Composable
private fun VenueStrip(field: VenueField) {
    ComponentPreview { AppGroup(top = 0.dp, inset = 0.dp) { ActivityFormVenueStrip(field, isOpen = true, enabled = true, onToggle = {}) } }
}

/** With no track (record/manual-entry): the athlete's pools lead. */
@PreviewTest
@PreviewComponentVariants
@Composable
private fun ActivityFormVenueStripYours() {
    VenueStrip(ManualActivitySamples.poolVenue)
}
