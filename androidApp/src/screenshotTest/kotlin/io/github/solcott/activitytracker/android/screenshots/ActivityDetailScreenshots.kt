@file:Suppress("TooManyFunctions") // One preview per sample of the activity page.

package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.detail.ActivityDetailMosaicSamples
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

/** A run that met a goal: the logbook says so last, with nowhere to jump (goals/goal-met-marks). */
@PreviewTest
@Preview(name = "tallPhone", widthDp = 400, heightDp = 1_400, device = SCREENSHOT_DEVICE)
@Composable
private fun ActivityDetailMetGoal() {
    ScreenPreview { ActivityDetailUi(ActivityDetailSamples.variants.getValue("metGoal")) }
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

/** The owner's session at a break no spot covers: Not at a spot yet, and Add spot (sites/water-spots). */
@PreviewTest
@Preview(name = "tallPhone", widthDp = 400, heightDp = 1_400, device = SCREENSHOT_DEVICE)
@Composable
private fun ActivityDetailSurfNoSpot() {
    ScreenPreview { ActivityDetailUi(ActivityDetailSamples.variants.getValue("surfNoSpot")) }
}

/** A climb whose crag the viewer may not see (Map hidden): no Crag card (sites/crags). */
@PreviewTest
@Preview(name = "tallPhone", widthDp = 400, heightDp = 1_400, device = SCREENSHOT_DEVICE)
@Composable
private fun ActivityDetailCragHidden() {
    ScreenPreview { ActivityDetailUi(ActivityDetailSamples.variants.getValue("cragHidden")) }
}
