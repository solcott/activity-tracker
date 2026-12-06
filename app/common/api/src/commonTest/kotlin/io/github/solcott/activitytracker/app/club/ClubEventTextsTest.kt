package io.github.solcott.activitytracker.app.club

import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.ClubEventKind
import io.github.solcott.activitytracker.lexicon.app.ClubEventView
import io.github.solcott.activitytracker.lexicon.community.CalendarEventStatus
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Instant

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
    fun cancelledFollowsTheCalendarStatus() {
        // Swift reads this in place of the event's extension property (dev/lexicon-mirror).
        assertTrue(ClubEventTexts.cancelled(event(CalendarEventStatus.CANCELLED)))
        assertFalse(ClubEventTexts.cancelled(event(CalendarEventStatus.SCHEDULED)))
        assertFalse(ClubEventTexts.cancelled(event(CalendarEventStatus.RESCHEDULED)))
    }
}
