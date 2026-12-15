package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.club.ClubEventEditState
import io.github.solcott.activitytracker.app.club.ClubEventEditUi
import io.github.solcott.activitytracker.app.club.ClubEventSamples
import io.github.solcott.activitytracker.app.club.CourseGrantSamples
import io.github.solcott.activitytracker.app.club.RaceSamples

/** New event (clubs/club-events): what, when, where with the pin's map, pace groups and the cap, and the Save bar naming what it posts. */
@PreviewTest
@PreviewScreenSizes
@PreviewScreenVariants
@Composable
private fun ClubEventEditLoaded() {
    ScreenPreview { ClubEventEditUi(ClubEventSamples.edit.loaded()) }
}

@PreviewTest
@PreviewPhoneSize
@Composable
private fun ClubEventEditStates(@PreviewParameter(ClubEventEditStates::class) state: ClubEventEditState) {
    ScreenPreview { ClubEventEditUi(state) }
}

class ClubEventEditStates : OtherSamples<ClubEventEditState>(ClubEventSamples.edit)

/** Edit event's Race card (clubs/race-events): the course in order and the window, a course search, and the switch off. */
@PreviewTest
@PreviewTallPhoneSize
@Composable
private fun RaceEditStates(@PreviewParameter(RaceEditStates::class) state: ClubEventEditState) {
    ScreenPreview { ClubEventEditUi(state) }
}

class RaceEditStates : OtherSamples<ClubEventEditState>(RaceSamples.edit)

/**
 * The Race card's Course closures row (segments/trail-updates, design 4A): each grant state's badge, verify first, and the sheet naming who
 * the course crosses, the grant window and the request, a 21-day challenge's included.
 */
@PreviewTest
@PreviewTallPhoneSize
@Composable
private fun CourseGrantEditStates(@PreviewParameter(CourseGrantEditStates::class) state: ClubEventEditState) {
    ScreenPreview { ClubEventEditUi(state) }
}

class CourseGrantEditStates : OtherSamples<ClubEventEditState>(CourseGrantSamples.all)
