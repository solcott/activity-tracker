package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.club.RaceBoardState
import io.github.solcott.activitytracker.app.club.RaceBoardUi
import io.github.solcott.activitytracker.app.club.RaceSamples

/**
 * A race's board (segments/race-boards): the chips, the racers who chose to be shown, the footnote and the viewer's pinned place with its
 * gap to first; and the notice for a racer who isn't shown, a filtered board and the sign-in note.
 */
@PreviewTest
@PreviewScreenSizes
@PreviewScreenVariants
@Composable
private fun RaceBoardLoaded() {
    ScreenPreview { RaceBoardUi(RaceSamples.board.loaded()) }
}

@PreviewTest
@PreviewPhoneSize
@Composable
private fun RaceBoardStates(@PreviewParameter(RaceBoardStates::class) state: RaceBoardState) {
    ScreenPreview { RaceBoardUi(state) }
}

class RaceBoardStates : OtherSamples<RaceBoardState>(RaceSamples.board + RaceSamples.boardVariants)
