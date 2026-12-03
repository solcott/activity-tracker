package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.club.ClubSamples
import io.github.solcott.activitytracker.app.club.ClubState
import io.github.solcott.activitytracker.app.club.ClubUi

@PreviewTest
@PreviewScreenSizes
@PreviewScreenVariants
@Composable
private fun ClubLoaded() {
    ScreenPreview { ClubUi(ClubSamples.all.loaded()) }
}

@PreviewTest
@PreviewPhoneSize
@Composable
private fun ClubStates(@PreviewParameter(ClubStates::class) state: ClubState) {
    ScreenPreview { ClubUi(state) }
}

class ClubStates : OtherSamples<ClubState>(ClubSamples.all + ClubSamples.variants)

/** A member on the club's Feed (clubs/club-feed): the folded header and the pinned Feed and About control, and the side pane when wide. */
@PreviewTest
@PreviewScreenSizes
@PreviewScreenVariants
@Composable
private fun ClubFeedLoaded() {
    ScreenPreview { ClubUi(ClubSamples.feed.loaded()) }
}

@PreviewTest
@PreviewPhoneSize
@Composable
private fun ClubFeedStates(@PreviewParameter(ClubFeedStates::class) state: ClubState) {
    ScreenPreview { ClubUi(state) }
}

class ClubFeedStates : OtherSamples<ClubState>(ClubSamples.feed)

/** A member on the club's Stats (clubs/club-stats): the chips, the totals card and the leaderboard, and the side pane when wide. */
@PreviewTest
@PreviewScreenSizes
@PreviewScreenVariants
@Composable
private fun ClubStatsLoaded() {
    ScreenPreview { ClubUi(ClubSamples.stats.loaded()) }
}

@PreviewTest
@PreviewPhoneSize
@Composable
private fun ClubStatsStates(@PreviewParameter(ClubStatsStates::class) state: ClubState) {
    ScreenPreview { ClubUi(state) }
}

class ClubStatsStates : OtherSamples<ClubState>(ClubSamples.stats + ClubSamples.board + ClubSamples.statsVariants)
