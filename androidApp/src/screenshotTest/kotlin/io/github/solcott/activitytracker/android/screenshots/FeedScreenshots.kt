package io.github.solcott.activitytracker.android.screenshots

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.feed.FeedSamples
import io.github.solcott.activitytracker.app.feed.FeedState
import io.github.solcott.activitytracker.app.feed.FeedUi
import io.github.solcott.activitytracker.app.ui.adaptive.LocalShellAdd
import io.github.solcott.activitytracker.app.ui.adaptive.LocalShellFabInset
import io.github.solcott.activitytracker.app.ui.adaptive.ShellAdd

/** The feed as the shell shows it: Add is the shell's, so the page draws none of its own and leaves it room. */
@Composable
private fun FeedPreview(state: FeedState) {
    ScreenPreview(isNavRoot = true) {
        CompositionLocalProvider(LocalShellAdd provides ShellAdd(), LocalShellFabInset provides 88.dp) { FeedUi(state) }
    }
}

@PreviewTest
@PreviewScreenSizes
@PreviewScreenVariants
@Composable
private fun FeedLoaded() {
    FeedPreview(FeedSamples.all.loaded())
}

@PreviewTest
@PreviewPhoneSize
@Composable
private fun FeedStates(@PreviewParameter(FeedStates::class) state: FeedState) {
    FeedPreview(state)
}

class FeedStates : OtherSamples<FeedState>(FeedSamples.all)

/** The athlete's goal tiles at the head of their Following feed (goals/goals-page). */
@PreviewTest
@PreviewPhoneSize
@Composable
private fun FeedGoals() {
    FeedPreview(FeedSamples.variants.getValue("goals"))
}

/** Mark tiles beside a volume goal's, with no bar (goals/goal-marks). */
@PreviewTest
@PreviewPhoneSize
@Composable
private fun FeedGoalMarks() {
    FeedPreview(FeedSamples.variants.getValue("goalMarks"))
}

/** Met goals' tiles, each with its check, as high as one still to go, over the band (goals/goals-page). */
@PreviewTest
@Preview(name = "tall", widthDp = 400, heightDp = 760, device = SCREENSHOT_DEVICE)
@Composable
private fun FeedGoalTilesMet() {
    FeedPreview(FeedSamples.variants.getValue("goalTilesMet"))
}

/** Cards that met goals: one names it, two are counted (goals/goal-met-marks). */
@PreviewTest
@Preview(name = "tallPhone", widthDp = 400, heightDp = 1_100, device = SCREENSHOT_DEVICE)
@Composable
private fun FeedGoalsMet() {
    FeedPreview(FeedSamples.variants.getValue("goalsMet"))
}

/** An empty Following feed with who the athlete follows on Bluesky under its message (graph/bluesky-suggestions). */
@PreviewTest
@Preview(name = "tallPhone", widthDp = 400, heightDp = 1_100, device = SCREENSHOT_DEVICE)
@Preview(name = "tallPhoneDark", widthDp = 400, heightDp = 1_100, device = SCREENSHOT_DEVICE, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun FeedEmptyBluesky() {
    FeedPreview(FeedSamples.variants.getValue("emptyBluesky"))
}
