package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.settings.HelpSamples
import io.github.solcott.activitytracker.app.settings.HelpUi

@PreviewTest
@PreviewScreenSizes
@PreviewScreenVariants
@Composable
private fun HelpLoaded() {
    ScreenPreview { HelpUi(HelpSamples.all.loaded()) }
}
