package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.detail.BlueskyComposeSamples
import io.github.solcott.activitytracker.app.detail.BlueskyComposeState
import io.github.solcott.activitytracker.app.detail.BlueskyComposeUi

@PreviewTest
@PreviewScreenSizes
@PreviewScreenVariants
@Composable
private fun BlueskyComposeLoaded() {
    ScreenPreview { BlueskyComposeUi(BlueskyComposeSamples.all.loaded()) }
}

@PreviewTest
@PreviewPhoneSize
@Composable
private fun BlueskyComposeStates(@PreviewParameter(BlueskyComposeStates::class) state: BlueskyComposeState) {
    ScreenPreview { BlueskyComposeUi(state) }
}

class BlueskyComposeStates : OtherSamples<BlueskyComposeState>(BlueskyComposeSamples.all)
