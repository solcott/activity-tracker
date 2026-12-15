package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.club.ClubEventSamples
import io.github.solcott.activitytracker.app.club.ClubEventState
import io.github.solcott.activitytracker.app.club.ClubEventUi
import io.github.solcott.activitytracker.app.club.RaceSamples

/**
 * A club event's page (clubs/club-events): the meeting point's map beside the cover, the title block, pace groups, the description, Who's
 * coming by group with the waitlist last, Add to calendar, and the RSVP bar.
 */
@PreviewTest
@PreviewScreenSizes
@PreviewScreenVariants
@Composable
private fun ClubEventLoaded() {
    ScreenPreview { ClubEventUi(ClubEventSamples.event.loaded()) }
}

@PreviewTest
@PreviewPhoneSize
@Composable
private fun ClubEventStates(@PreviewParameter(ClubEventStates::class) state: ClubEventState) {
    ScreenPreview { ClubEventUi(state) }
}

class ClubEventStates : OtherSamples<ClubEventState>(ClubEventSamples.event + ClubEventSamples.eventVariants)

/** A race's page (clubs/race-events): upcoming, live, results with the viewer 12th, cancelled, a non-member, and the sign-in note. */
@PreviewTest
@PreviewTallPhoneSize
@Composable
private fun RacePageStates(@PreviewParameter(RacePageStates::class) state: ClubEventState) {
    ScreenPreview { ClubEventUi(state) }
}

class RacePageStates : OtherSamples<ClubEventState>(RaceSamples.page)
