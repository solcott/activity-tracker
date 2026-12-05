package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.club.ClubEventSamples
import io.github.solcott.activitytracker.app.club.ClubEventState
import io.github.solcott.activitytracker.app.club.ClubEventUi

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
