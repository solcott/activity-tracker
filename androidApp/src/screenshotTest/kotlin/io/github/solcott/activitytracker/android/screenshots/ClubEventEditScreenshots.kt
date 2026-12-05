package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.club.ClubEventEditState
import io.github.solcott.activitytracker.app.club.ClubEventEditUi
import io.github.solcott.activitytracker.app.club.ClubEventSamples

/** New event (clubs/club-events): what, when, where with the pin's map, pace groups and the cap, and the Save bar naming what it posts. */
@PreviewTest
@PreviewScreenSizes
@PreviewScreenVariants
@Composable
private fun ClubEventEditLoaded() {
    ScreenPreview { ClubEventEditUi(ClubEventSamples.edit.loaded()) }
}

@PreviewTest
@PreviewPhoneSize
@Composable
private fun ClubEventEditStates(@PreviewParameter(ClubEventEditStates::class) state: ClubEventEditState) {
    ScreenPreview { ClubEventEditUi(state) }
}

class ClubEventEditStates : OtherSamples<ClubEventEditState>(ClubEventSamples.edit)
