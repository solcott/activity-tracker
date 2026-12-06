package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.club.ClubDiscussionSamples
import io.github.solcott.activitytracker.app.club.ClubEventSamples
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

class ClubFeedStates : OtherSamples<ClubState>(ClubSamples.feed + ClubSamples.week)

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

/**
 * A member on the club's Discussions (clubs/club-discussions): New thread, the announcement with its badge and the pinned thread first, a
 * thread marked new, and the side pane when wide.
 */
@PreviewTest
@PreviewScreenSizes
@PreviewScreenVariants
@Composable
private fun ClubDiscussionsLoaded() {
    ScreenPreview { ClubUi(ClubDiscussionSamples.discussions.loaded()) }
}

@PreviewTest
@PreviewPhoneSize
@Composable
private fun ClubDiscussionsStates(@PreviewParameter(ClubDiscussionsStates::class) state: ClubState) {
    ScreenPreview { ClubUi(state) }
}

class ClubDiscussionsStates : OtherSamples<ClubState>(ClubDiscussionSamples.discussions + ClubDiscussionSamples.variants)

/**
 * The New thread sheet's open share picker, tall enough for all of it: one list grouped by kind (recent activities, starred segments,
 * recent dives' sites) sharing a ride or a segment.
 */
@PreviewTest
@Preview(name = "tallPhone", widthDp = 400, heightDp = 1400, device = SCREENSHOT_DEVICE)
@Composable
private fun ClubThreadSharePicker(@PreviewParameter(ClubThreadSharePickers::class) state: ClubState) {
    ScreenPreview { ClubUi(state) }
}

class ClubThreadSharePickers :
    OtherSamples<ClubState>(
        ClubDiscussionSamples.variants.filterKeys { it in setOf("compose", "composeShareSegment") },
    )

/**
 * An organiser on the club's Events (clubs/club-events): New event, Upcoming with the Tuesday series once and its "7 more dates", a
 * cancelled social, a full ride and a rescheduled workday, with the view row of five.
 */
@PreviewTest
@PreviewScreenSizes
@PreviewScreenVariants
@Composable
private fun ClubEventsLoaded() {
    ScreenPreview { ClubUi(ClubEventSamples.variants.getValue("withPast")) }
}

@PreviewTest
@PreviewPhoneSize
@Composable
private fun ClubEventsStates(@PreviewParameter(ClubEventsStates::class) state: ClubState) {
    ScreenPreview { ClubUi(state) }
}

class ClubEventsStates : OtherSamples<ClubState>(ClubEventSamples.events + ClubEventSamples.variants)
