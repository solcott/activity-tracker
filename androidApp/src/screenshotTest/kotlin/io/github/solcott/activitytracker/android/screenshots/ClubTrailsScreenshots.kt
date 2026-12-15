package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.club.ClubState
import io.github.solcott.activitytracker.app.club.ClubTrailsSamples
import io.github.solcott.activitytracker.app.club.ClubUi

/** Our trails (clubs/trail-stewards): the Closed and Open cards with status pills and Post to several, and the side pane when wide. */
@PreviewTest
@PreviewScreenSizes
@PreviewScreenVariants
@Composable
private fun ClubTrailsLoaded() {
    ScreenPreview { ClubUi(ClubTrailsSamples.all.loaded()) }
}

@PreviewTest
@PreviewPhoneSize
@Composable
private fun ClubTrailsStates(@PreviewParameter(ClubTrailsStates::class) state: ClubState) {
    ScreenPreview { ClubUi(state) }
}

class ClubTrailsStates : OtherSamples<ClubState>(ClubTrailsSamples.all + ClubTrailsSamples.variants)

/** The status sheet's Schedule held back, tall enough to show why under Ends ("Ends must be after Starts"; segments/trail-updates). */
@PreviewTest
@PreviewTallPhoneSize
@Composable
private fun ClubTrailsScheduleHeld() {
    ScreenPreview { ClubUi(ClubTrailsSamples.variants.getValue("sheetScheduleHeld")) }
}
