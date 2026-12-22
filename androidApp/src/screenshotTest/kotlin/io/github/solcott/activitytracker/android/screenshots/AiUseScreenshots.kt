package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.settings.AiUseSamples
import io.github.solcott.activitytracker.app.settings.AiUseState
import io.github.solcott.activitytracker.app.settings.AiUseUi

@PreviewTest
@PreviewScreenSizes
@PreviewScreenVariants
@Composable
private fun AiUseLoaded() {
    ScreenPreview { AiUseUi(AiUseSamples.all.loaded()) }
}

@PreviewTest
@PreviewPhoneSize
@Composable
private fun AiUseStates(@PreviewParameter(AiUseStates::class) state: AiUseState) {
    ScreenPreview { AiUseUi(state) }
}

class AiUseStates : OtherSamples<AiUseState>(AiUseSamples.all + AiUseSamples.variants)
