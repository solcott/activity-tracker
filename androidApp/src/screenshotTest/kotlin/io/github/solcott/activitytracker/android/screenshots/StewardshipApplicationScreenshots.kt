package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.club.StewardshipApplicationSamples
import io.github.solcott.activitytracker.app.club.StewardshipApplicationState
import io.github.solcott.activitytracker.app.club.StewardshipApplicationUi

/** The stewardship application (clubs/trail-stewards): trails found and added, the area, and the organization's texts. */
@PreviewTest
@PreviewScreenSizes
@PreviewScreenVariants
@Composable
private fun StewardshipApplicationFilled() {
    ScreenPreview { StewardshipApplicationUi(StewardshipApplicationSamples.all.loaded()) }
}

@PreviewTest
@PreviewPhoneSize
@Composable
private fun StewardshipApplicationStates(@PreviewParameter(StewardshipApplicationStates::class) state: StewardshipApplicationState) {
    ScreenPreview { StewardshipApplicationUi(state) }
}

class StewardshipApplicationStates : OtherSamples<StewardshipApplicationState>(StewardshipApplicationSamples.all)
