package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.club.ClubReviewSamples
import io.github.solcott.activitytracker.app.club.ClubReviewState
import io.github.solcott.activitytracker.app.club.ClubReviewUi

/** A club's review (clubs/club-moderation): one report with its reasons over the answer bar, and the open reports beside it when wide. */
@PreviewTest
@PreviewScreenSizes
@PreviewScreenVariants
@Composable
private fun ClubReviewLoaded() {
    ScreenPreview { ClubReviewUi(ClubReviewSamples.all.loaded()) }
}

@PreviewTest
@PreviewPhoneSize
@Composable
private fun ClubReviewStates(@PreviewParameter(ClubReviewStates::class) state: ClubReviewState) {
    ScreenPreview { ClubReviewUi(state) }
}

class ClubReviewStates : OtherSamples<ClubReviewState>(ClubReviewSamples.all + ClubReviewSamples.variants)
