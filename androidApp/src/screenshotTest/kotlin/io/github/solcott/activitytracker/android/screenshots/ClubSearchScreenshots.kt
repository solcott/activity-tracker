package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.club.ClubSearchSamples
import io.github.solcott.activitytracker.app.club.ClubSearchUi

// The page only places Discover, under its back bar; Discover's own states are in ClubDiscoverScreenshots.

@PreviewTest
@PreviewPhoneSize
@Composable
private fun ClubSearchLoaded() {
    ScreenPreview { ClubSearchUi(ClubSearchSamples.all.loaded()) }
}
