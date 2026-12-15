package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.segment.PathSamples
import io.github.solcott.activitytracker.app.segment.PathState
import io.github.solcott.activitytracker.app.segment.PathUi

@PreviewTest
@PreviewScreenSizes
@PreviewScreenVariants
@Composable
private fun PathLoaded() {
    ScreenPreview { PathUi(PathSamples.all.loaded()) }
}

@PreviewTest
@PreviewPhoneSize
@Composable
private fun PathStates(@PreviewParameter(PathStates::class) state: PathState) {
    ScreenPreview { PathUi(state) }
}

/** Every sample but a whitewater section's, which [WhitewaterScreenshots] renders in US units as its samples are written. */
class PathStates : OtherSamples<PathState>(PathSamples.variants.filterKeys { it !in PathSamples.riverKeys })

/** The Trail page with its segments' conditions (segments/trail-reports): the card at the head of the list and Closed on the map. */
@PreviewTest
@PreviewScreenSizes
@Composable
private fun PathConditions() {
    ScreenPreview { PathUi(PathSamples.conditions) }
}

/** The Trail page its trail organization looks after (segments/trail-updates): the steward line, then its closure leading Conditions. */
@PreviewTest
@PreviewScreenSizes
@PreviewScreenVariants
@Composable
private fun PathStewarded() {
    ScreenPreview { PathUi(PathSamples.stewarded) }
}
