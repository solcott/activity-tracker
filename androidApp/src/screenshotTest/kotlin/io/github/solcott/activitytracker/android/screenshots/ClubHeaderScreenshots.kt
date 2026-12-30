package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.club.ClubSamples
import io.github.solcott.activitytracker.app.club.ClubState
import io.github.solcott.activitytracker.app.club.ClubUi

/** The header in each of its looks (clubs/club-page): the ridge quiet, busy and with the sun, a cover, the four colours and long words. */
@PreviewTest
@PreviewPhoneSize
@PreviewScreenVariants
@Composable
private fun ClubHeaderStates(@PreviewParameter(ClubHeaderStates::class) state: ClubState) {
    ScreenPreview { ClubUi(state) }
}

/** All but the cover that fails: a preview draws every image, so `ClubHeaderUiTest` holds that one. */
class ClubHeaderStates : OtherSamples<ClubState>(ClubSamples.header - "coverFails")

/** The ridge across a wide page, showing more of its ranges, and over two columns. */
@PreviewTest
@PreviewScreenSizes
@Composable
private fun ClubRidgeWide() {
    ScreenPreview { ClubUi(ClubSamples.header.getValue("busy")) }
}
