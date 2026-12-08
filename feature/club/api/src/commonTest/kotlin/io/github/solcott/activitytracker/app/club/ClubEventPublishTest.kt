package io.github.solcott.activitytracker.app.club

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.lexicon.app.ClubEventKind
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.collections.immutable.persistentListOf
import kotlinx.datetime.LocalDate

/** The event form's publish bar (adopt-save-bar): what keeps Save back, first in the form's order, then what it posts. */
class ClubEventPublishTest {
    private val empty =
        ClubEventEditState(
            club = "did:plc:lonepeak",
            title = textFieldStateOf(""),
            about = textFieldStateOf(""),
            sportGroup = SegmentSportGroup.RIDE,
            date = LocalDate(2025, 12, 6),
            startMinute = 390,
            timeZone = "America/Denver",
            meetingName = textFieldStateOf(""),
        )
    private val titled = empty.copy(title = textFieldStateOf("Dawn patrol"))
    private val pinned = titled.copy(pinLat = 405_000_000, pinLng = -1_118_000_000)
    private val ready = pinned.copy(meetingName = textFieldStateOf("Trailhead"))

    @Test
    fun eachMissingPieceIsNamedInTheFormsOrder() {
        assertEquals(AppText.named("club_event_held_title"), empty.publishLine)
        assertEquals(AppText.named("club_event_held_sport"), titled.copy(sportGroup = null).publishLine)
        assertEquals(AppText.named("club_event_held_duration"), titled.copy(durationMinutes = 0).publishLine)
        assertEquals(AppText.named("club_event_held_meeting_point"), titled.publishLine)
        assertEquals(AppText.named("club_event_held_meeting_name"), pinned.publishLine)
        assertEquals("club_event_held_cap", (ready.copy(cap = 0).publishLine as AppText.Named).name)
        assertEquals(
            AppText.named("club_event_held_pace_group_names"),
            ready.copy(paceGroups = persistentListOf(PaceGroupField("a", textFieldStateOf(" "), null))).publishLine,
        )
        assertFalse(empty.canPublish)
    }

    @Test
    fun onlyAWorkoutNeedsASport() {
        assertNull(ready.copy(kind = ClubEventKind.all.first { it != ClubEventKind.WORKOUT }, sportGroup = null).held)
    }

    @Test
    fun aReadyFormSaysWhatItPosts() {
        assertNull(ready.held)
        assertTrue(ready.canPublish)
        assertEquals(AppText.named("club_event_publish"), ready.publishTitle)
        assertEquals("text_dot_pair", (ready.publishLine as AppText.Named).name)
    }
}
