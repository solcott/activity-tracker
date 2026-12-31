package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.fixtures.Fixed
import io.github.solcott.activitytracker.app.fixtures.PagedStates
import io.github.solcott.activitytracker.app.fixtures.fakeLeaderboardEntry
import io.github.solcott.activitytracker.app.fixtures.fakeProfileBasic
import io.github.solcott.activitytracker.app.segment.SegmentLeaderboardSamples
import io.github.solcott.activitytracker.app.segment.SegmentLeaderboardState
import io.github.solcott.activitytracker.app.segment.SegmentLeaderboardUi
import io.github.solcott.activitytracker.data.segments.BoardMeta

@PreviewTest
@PreviewScreenSizes
@PreviewScreenVariants
@Composable
private fun SegmentLeaderboardLoaded() {
    ScreenPreview { SegmentLeaderboardUi(SegmentLeaderboardSamples.all.loaded()) }
}

@PreviewTest
@PreviewPhoneSize
@Composable
private fun SegmentLeaderboardStates(@PreviewParameter(SegmentLeaderboardStates::class) state: SegmentLeaderboardState) {
    ScreenPreview { SegmentLeaderboardUi(state) }
}

class SegmentLeaderboardStates : OtherSamples<SegmentLeaderboardState>(SegmentLeaderboardSamples.all)

@PreviewTest
@PreviewPhoneSize
@Composable
private fun SegmentLeaderboardVariants(@PreviewParameter(SegmentLeaderboardVariants::class) state: SegmentLeaderboardState) {
    ScreenPreview { SegmentLeaderboardUi(state) }
}

class SegmentLeaderboardVariants : OtherSamples<SegmentLeaderboardState>(SegmentLeaderboardSamples.variants)

/** A long name and an hour's time at the largest text on a small phone: the times go under the names. */
@PreviewTest
@Preview(name = "largest text", device = SCREENSHOT_DEVICE, widthDp = 360, heightDp = 1000, fontScale = 2f)
@Composable
private fun SegmentLeaderboardLargestText() {
    val name = "Erin Castellanos-Whitfield"
    val entries =
        listOf(
            fakeLeaderboardEntry(1, fakeProfileBasic(Fixed.BOB, displayName = name), elapsed = 6_138),
            fakeLeaderboardEntry(2, fakeProfileBasic(Fixed.CAROL, displayName = name), elapsed = 6_402).copy(race = true),
            fakeLeaderboardEntry(12, fakeProfileBasic(Fixed.ALICE, displayName = "Christopher"), elapsed = 9_863),
        )
    ScreenPreview { SegmentLeaderboardUi(SegmentLeaderboardState("Ridge Trail", entries = PagedStates.end(entries, BoardMeta(null)))) }
}
