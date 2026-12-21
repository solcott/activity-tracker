package io.github.solcott.activitytracker.android.screenshots

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.feed.FeedSamples
import io.github.solcott.activitytracker.app.feed.FeedState
import io.github.solcott.activitytracker.app.feed.FeedUi

@PreviewTest
@PreviewScreenSizes
@PreviewScreenVariants
@Composable
private fun FeedLoaded() {
    ScreenPreview { FeedUi(FeedSamples.all.loaded()) }
}

@PreviewTest
@PreviewPhoneSize
@Composable
private fun FeedStates(@PreviewParameter(FeedStates::class) state: FeedState) {
    ScreenPreview { FeedUi(state) }
}

class FeedStates : OtherSamples<FeedState>(FeedSamples.all)

/** The athlete's goal tiles at the head of their Following feed (goals/goals-page). */
@PreviewTest
@PreviewPhoneSize
@Composable
private fun FeedGoals() {
    ScreenPreview { FeedUi(FeedSamples.variants.getValue("goals")) }
}

/** Mark tiles beside a volume goal's, with no bar (goals/goal-marks). */
@PreviewTest
@PreviewPhoneSize
@Composable
private fun FeedGoalMarks() {
    ScreenPreview { FeedUi(FeedSamples.variants.getValue("goalMarks")) }
}

/** Cards that met goals: one names it, two are counted (goals/goal-met-marks). */
@PreviewTest
@Preview(name = "tallPhone", widthDp = 400, heightDp = 1_100, device = SCREENSHOT_DEVICE)
@Composable
private fun FeedGoalsMet() {
    ScreenPreview { FeedUi(FeedSamples.variants.getValue("goalsMet")) }
}

/** An empty Following feed with who the athlete follows on Bluesky under its message (graph/bluesky-suggestions). */
@PreviewTest
@Preview(name = "tallPhone", widthDp = 400, heightDp = 1_100, device = SCREENSHOT_DEVICE)
@Preview(name = "tallPhoneDark", widthDp = 400, heightDp = 1_100, device = SCREENSHOT_DEVICE, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun FeedEmptyBluesky() {
    ScreenPreview { FeedUi(FeedSamples.variants.getValue("emptyBluesky")) }
}
