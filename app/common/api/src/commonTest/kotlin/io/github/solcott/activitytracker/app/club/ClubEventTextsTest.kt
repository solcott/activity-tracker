package io.github.solcott.activitytracker.app.club

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.StatusKind
import io.github.solcott.activitytracker.app.ui.StatusMark
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.ClubEventKind
import io.github.solcott.activitytracker.lexicon.app.ClubEventView
import io.github.solcott.activitytracker.lexicon.community.CalendarEventStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.datetime.TimeZone

class ClubEventTextsTest {
    private fun event(status: String) =
        ClubEventView(
            uri = AtUri("at://did:plc:club/community.lexicon.calendar.event/3lev"),
            cid = Cid("bafyevent"),
            club = Did("did:plc:club"),
            name = "Tuesday ride",
            startsAt = Instant.fromEpochSeconds(1_800_000_000),
            endsAt = Instant.fromEpochSeconds(1_800_007_200),
            status = status,
            kind = ClubEventKind.WORKOUT,
            paceGroups = emptyList(),
            timeZone = "America/Denver",
            goingCount = 0,
            canRsvp = true,
            canEdit = false,
            indexedAt = Instant.fromEpochSeconds(1_799_000_000),
        )

    @Test
    fun theViewersOwnTimeIsALabelAndASpanForNativeRowsToLayOutApart() {
        val event = event(CalendarEventStatus.SCHEDULED)
        val pacific = TimeZone.of("America/Los_Angeles")
        val span = assertNotNull(ClubEventTexts.ownTimeSpan(event, pacific))
        assertEquals(AppText.named("club_event_own_time", span), ClubEventTexts.ownTime(event, pacific))
        assertEquals(AppText.named("club_event_own_time_label"), ClubEventTexts.ownTimeLabel)
        assertNull(ClubEventTexts.ownTimeSpan(event, TimeZone.of("America/Denver")))
    }

    @Test
    fun cancelledFollowsTheCalendarStatus() {
        // Swift reads this in place of the event's extension property (dev/lexicon-mirror).
        assertTrue(ClubEventTexts.cancelled(event(CalendarEventStatus.CANCELLED)))
        assertFalse(ClubEventTexts.cancelled(event(CalendarEventStatus.SCHEDULED)))
        assertFalse(ClubEventTexts.cancelled(event(CalendarEventStatus.RESCHEDULED)))
    }

    @Test
    fun anEventsStatesAreStatusBadgesNoneAnAlert() {
        val cancelled = ClubEventTexts.badges(event(CalendarEventStatus.CANCELLED))
        assertEquals(listOf(StatusKind.Cancelled), cancelled.map { it.kind })
        val moved = ClubEventTexts.badges(event(CalendarEventStatus.RESCHEDULED))
        assertEquals(listOf(StatusKind.TimeChanged), moved.map { it.kind })
        assertFalse((cancelled + moved).any { it.alert }, "only a closed trail takes the error tint")
    }

    @Test
    fun onlyAClosedTrailIsAnAlert() {
        assertEquals(listOf(StatusKind.Closed), StatusKind.entries.filter { StatusMark(ClubEventTexts.cancelled, it).alert })
    }
}
