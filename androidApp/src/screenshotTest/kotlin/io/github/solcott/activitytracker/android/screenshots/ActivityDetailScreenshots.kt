@file:Suppress("TooManyFunctions") // One preview per sample of the activity page.

package io.github.solcott.activitytracker.android.screenshots

import android.content.res.Configuration.UI_MODE_NIGHT_YES
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.detail.ActivityDetailMosaicSamples
import io.github.solcott.activitytracker.app.detail.ActivityDetailRaceSamples
import io.github.solcott.activitytracker.app.detail.ActivityDetailSamples
import io.github.solcott.activitytracker.app.detail.ActivityDetailState
import io.github.solcott.activitytracker.app.detail.ActivityDetailUi

@PreviewTest
@PreviewScreenSizes
@PreviewScreenVariants
@Composable
private fun ActivityDetailLoaded() {
    ScreenPreview { ActivityDetailUi(ActivityDetailSamples.all.loaded()) }
}

@PreviewTest
@PreviewPhoneSize
@Composable
private fun ActivityDetailStates(@PreviewParameter(ActivityDetailStates::class) state: ActivityDetailState) {
    ScreenPreview { ActivityDetailUi(state) }
}

class ActivityDetailStates : OtherSamples<ActivityDetailState>(ActivityDetailSamples.all)

@PreviewTest
@PreviewScreenSizes
@Composable
private fun ActivityDetailMosaic() {
    ScreenPreview { ActivityDetailUi(ActivityDetailMosaicSamples.variants.getValue("photos")) }
}

@PreviewTest
@PreviewPhoneSize
@Composable
private fun ActivityDetailMosaicStates(@PreviewParameter(ActivityDetailMosaicStates::class) state: ActivityDetailState) {
    ScreenPreview { ActivityDetailUi(state) }
}

class ActivityDetailMosaicStates : OtherSamples<ActivityDetailState>(ActivityDetailMosaicSamples.variants)

/** One upright photo in the wide header's frame keeps its shape: the map takes the rest, or nothing does (feed/activity-page-layout). */
@PreviewTest
@Preview(name = "900x500", widthDp = 900, heightDp = 500, device = SCREENSHOT_DEVICE)
@Composable
private fun ActivityDetailUprightPhoto() {
    ScreenPreview { ActivityDetailUi(ActivityDetailMosaicSamples.variants.getValue("uprightPhoto")) }
}

@PreviewTest
@Preview(name = "900x500", widthDp = 900, heightDp = 500, device = SCREENSHOT_DEVICE)
@Composable
private fun ActivityDetailUprightPhotoAlone() {
    ScreenPreview { ActivityDetailUi(ActivityDetailMosaicSamples.variants.getValue("uprightPhotoAlone")) }
}

/** With no charts, segments or lifts, a wide window draws one centred column rather than a pane beside nothing. */
@PreviewTest
@PreviewScreenSizes
@Composable
private fun ActivityDetailNoCards() {
    ScreenPreview { ActivityDetailUi(ActivityDetailSamples.variants.getValue("noCards")) }
}

/** Another app's shared activity (feed/formy-activities): the app it came from in place of likes and comments, a tall phone to reach it. */
@PreviewTest
@Preview(name = "tallPhone", widthDp = 400, heightDp = 1_400, device = SCREENSHOT_DEVICE)
@Composable
private fun ActivityDetailShared() {
    ScreenPreview { ActivityDetailUi(ActivityDetailSamples.variants.getValue("shared")) }
}

/** The athlete's own shared workout (feed/formy-adoption): the From card's Bring into the app under the read-only line. */
@PreviewTest
@Preview(name = "tallPhone", widthDp = 400, heightDp = 1_400, device = SCREENSHOT_DEVICE)
@Composable
private fun ActivityDetailOwnShared() {
    ScreenPreview { ActivityDetailUi(ActivityDetailSamples.variants.getValue("ownShared")) }
}

/** Narrowed after it was posted (feed/bluesky-cross-post): the owner's notice that the Bluesky post is still up. */
@PreviewTest
@Preview(name = "tallPhone", widthDp = 400, heightDp = 1_400, device = SCREENSHOT_DEVICE)
@Composable
private fun ActivityDetailStillPosted() {
    ScreenPreview { ActivityDetailUi(ActivityDetailSamples.variants.getValue("stillPosted")) }
}

/** A run that met a goal: the logbook says so last, with nowhere to jump (goals/goal-met-marks). */
@PreviewTest
@Preview(name = "tallPhone", widthDp = 400, heightDp = 1_400, device = SCREENSHOT_DEVICE)
@Composable
private fun ActivityDetailMetGoal() {
    ScreenPreview { ActivityDetailUi(ActivityDetailSamples.variants.getValue("metGoal")) }
}

/** A treadmill run whose figures were corrected and added by hand, which the header says under them (feed/figure-corrections). */
@PreviewTest
@Preview(name = "tallPhone", widthDp = 400, heightDp = 1_400, device = SCREENSHOT_DEVICE)
@Composable
private fun ActivityDetailTypedFigures() {
    ScreenPreview { ActivityDetailUi(ActivityDetailSamples.variants.getValue("typedFigures")) }
}

/** A pool swim with a corrected length and pool, which the header says under its figures (feed/length-editor). */
@PreviewTest
@Preview(name = "tallPhone", widthDp = 400, heightDp = 1_400, device = SCREENSHOT_DEVICE)
@Composable
private fun ActivityDetailTypedLengths() {
    ScreenPreview { ActivityDetailUi(ActivityDetailSamples.variants.getValue("typedLengths")) }
}

/** A recorded dive whose gas and number were corrected, and a tank added: the line under its figures (feed/dive-editor). */
@PreviewTest
@Preview(name = "tallPhone", widthDp = 400, heightDp = 1_400, device = SCREENSHOT_DEVICE)
@Composable
private fun ActivityDetailTypedDive() {
    ScreenPreview { ActivityDetailUi(ActivityDetailSamples.variants.getValue("typedDive")) }
}

/** A run whose story starts with its PRs over distances (feed/activity-highlights). */
@PreviewTest
@Preview(name = "tallPhone", widthDp = 400, heightDp = 1_400, device = SCREENSHOT_DEVICE)
@Composable
private fun ActivityDetailDistancePrs() {
    ScreenPreview { ActivityDetailUi(ActivityDetailSamples.variants.getValue("distancePrs")) }
}

/** A first summit in the story, and "First time" on its row (sites/summits). */
@PreviewTest
@Preview(name = "tallPhone", widthDp = 400, heightDp = 1_400, device = SCREENSHOT_DEVICE)
@Composable
private fun ActivityDetailFirstSummit() {
    ScreenPreview { ActivityDetailUi(ActivityDetailSamples.variants.getValue("firstSummit")) }
}

/** A new hardest send in the story, and its badge on the Routes card (climbing/route-ticks). */
@PreviewTest
@Preview(name = "tallPhone", widthDp = 400, heightDp = 1_400, device = SCREENSHOT_DEVICE)
@Composable
private fun ActivityDetailHardestSend() {
    ScreenPreview { ActivityDetailUi(ActivityDetailSamples.variants.getValue("hardestSend")) }
}

/** A hike that reached two summits and crossed a pass: the Summits and passes card's rows (sites/summits). */
@PreviewTest
@Preview(name = "tallPhone", widthDp = 400, heightDp = 1_400, device = SCREENSHOT_DEVICE)
@Composable
private fun ActivityDetailSummits() {
    ScreenPreview { ActivityDetailUi(ActivityDetailSamples.variants.getValue("summits")) }
}

/** A climb at its crag: the Crag card's row above Summits and passes (sites/crags). */
@PreviewTest
@Preview(name = "tallPhone", widthDp = 400, heightDp = 1_400, device = SCREENSHOT_DEVICE)
@Composable
private fun ActivityDetailCrag() {
    ScreenPreview { ActivityDetailUi(ActivityDetailSamples.variants.getValue("crag")) }
}

/** A surf session at its spot: the Spot card's row with the time inside trailing (sites/water-spots). */
@PreviewTest
@Preview(name = "tallPhone", widthDp = 400, heightDp = 1_400, device = SCREENSHOT_DEVICE)
@Composable
private fun ActivityDetailSurfSession() {
    ScreenPreview { ActivityDetailUi(ActivityDetailSamples.variants.getValue("surfSession")) }
}

/** The owner's pool swim at its venue: the story's venue line, and the Venue card's row with "14th" over "your session" (sites/venues). */
@PreviewTest
@Preview(name = "tallPhone", widthDp = 400, heightDp = 1_400, device = SCREENSHOT_DEVICE)
@Preview(name = "tallPhoneDark", widthDp = 400, heightDp = 1_400, uiMode = UI_MODE_NIGHT_YES, device = SCREENSHOT_DEVICE)
@Composable
private fun ActivityDetailVenueOwn() {
    ScreenPreview { ActivityDetailUi(ActivityDetailSamples.variants.getValue("venueOwn")) }
}

/** Someone else's pool swim there: the Venue card with no session number (sites/venues). */
@PreviewTest
@Preview(name = "tallPhone", widthDp = 400, heightDp = 1_400, device = SCREENSHOT_DEVICE)
@Preview(name = "tallPhoneDark", widthDp = 400, heightDp = 1_400, uiMode = UI_MODE_NIGHT_YES, device = SCREENSHOT_DEVICE)
@Composable
private fun ActivityDetailVenueOther() {
    ScreenPreview { ActivityDetailUi(ActivityDetailSamples.variants.getValue("venueOther")) }
}

/** The same swim with Map narrower than the viewer: no venue line and no Venue card (sites/venues). */
@PreviewTest
@Preview(name = "tallPhone", widthDp = 400, heightDp = 1_400, device = SCREENSHOT_DEVICE)
@Preview(name = "tallPhoneDark", widthDp = 400, heightDp = 1_400, uiMode = UI_MODE_NIGHT_YES, device = SCREENSHOT_DEVICE)
@Composable
private fun ActivityDetailVenueHidden() {
    ScreenPreview { ActivityDetailUi(ActivityDetailSamples.variants.getValue("venueHidden")) }
}

/** The owner's session at a break no spot covers: Not at a spot yet, and Add spot (sites/water-spots). */
@PreviewTest
@Preview(name = "tallPhone", widthDp = 400, heightDp = 1_400, device = SCREENSHOT_DEVICE)
@Composable
private fun ActivityDetailSurfNoSpot() {
    ScreenPreview { ActivityDetailUi(ActivityDetailSamples.variants.getValue("surfNoSpot")) }
}

/** A climb with its ticks (climbing/route-ticks): the Crag card, then the Routes card, hardest first, results as ink chips. */
@PreviewTest
@Preview(name = "tallPhone", widthDp = 400, heightDp = 1_400, device = SCREENSHOT_DEVICE)
@Preview(name = "tallPhoneDark", widthDp = 400, heightDp = 1_400, uiMode = UI_MODE_NIGHT_YES, device = SCREENSHOT_DEVICE)
@Composable
private fun ActivityDetailRoutes() {
    ScreenPreview { ActivityDetailUi(ActivityDetailSamples.variants.getValue("routes")) }
}

/** Map narrower than Ticks: the Routes card without the Crag card (feed/activity-page-layout). */
@PreviewTest
@Preview(name = "tallPhone", widthDp = 400, heightDp = 1_400, device = SCREENSHOT_DEVICE)
@Composable
private fun ActivityDetailRoutesNoCrag() {
    ScreenPreview { ActivityDetailUi(ActivityDetailSamples.variants.getValue("routesNoCrag")) }
}

/** The owner's climb with Ticks at Followers: the Routes card's Ticks audience mark. */
@PreviewTest
@Preview(name = "tallPhone", widthDp = 400, heightDp = 1_400, device = SCREENSHOT_DEVICE)
@Composable
private fun ActivityDetailOwnRoutes() {
    ScreenPreview { ActivityDetailUi(ActivityDetailSamples.variants.getValue("ownRoutes")) }
}

/** A climb whose crag the viewer may not see (Map hidden): no Crag card (sites/crags). */
@PreviewTest
@Preview(name = "tallPhone", widthDp = 400, heightDp = 1_400, device = SCREENSHOT_DEVICE)
@Composable
private fun ActivityDetailCragHidden() {
    ScreenPreview { ActivityDetailUi(ActivityDetailSamples.variants.getValue("cragHidden")) }
}

/**
 * The athlete's own ride that finished a race (segments/race-boards): its Race card under the activity header with the switch off, on, and
 * with the sign-in-again note; a tall phone to reach it.
 */
@PreviewTest
@Preview(name = "tallPhone", widthDp = 400, heightDp = 1_400, device = SCREENSHOT_DEVICE)
@Composable
private fun ActivityDetailRaces(@PreviewParameter(ActivityDetailRaceStates::class) state: ActivityDetailState) {
    ScreenPreview { ActivityDetailUi(state) }
}

class ActivityDetailRaceStates : OtherSamples<ActivityDetailState>(ActivityDetailRaceSamples.variants)
