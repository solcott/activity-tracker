package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.club.ClubThreadSamples
import io.github.solcott.activitytracker.app.club.ClubThreadState
import io.github.solcott.activitytracker.app.club.ClubThreadUi

/** A club thread's page (clubs/club-discussions): the body, the comments and the field, and the club's threads beside it when wide. */
@PreviewTest
@PreviewScreenSizes
@PreviewScreenVariants
@Composable
private fun ClubThreadLoaded() {
    ScreenPreview { ClubThreadUi(ClubThreadSamples.all.loaded()) }
}

@PreviewTest
@PreviewPhoneSize
@Composable
private fun ClubThreadStates(@PreviewParameter(ClubThreadStates::class) state: ClubThreadState) {
    ScreenPreview { ClubThreadUi(state) }
}

class ClubThreadStates : OtherSamples<ClubThreadState>(ClubThreadSamples.all + ClubThreadSamples.variants)
