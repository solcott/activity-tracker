package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.club.ClubSearchSamples
import io.github.solcott.activitytracker.app.club.ClubSearchState
import io.github.solcott.activitytracker.app.club.ClubSearchUi

@PreviewTest
@PreviewScreenSizes
@PreviewScreenVariants
@Composable
private fun ClubSearchLoaded() {
    ScreenPreview { ClubSearchUi(ClubSearchSamples.all.loaded()) }
}

@PreviewTest
@PreviewPhoneSize
@Composable
private fun ClubSearchStates(@PreviewParameter(ClubSearchStates::class) state: ClubSearchState) {
    ScreenPreview { ClubSearchUi(state) }
}

class ClubSearchStates : OtherSamples<ClubSearchState>(ClubSearchSamples.all + ClubSearchSamples.variants)
