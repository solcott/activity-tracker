package io.github.solcott.activitytracker.app.profile

import io.github.solcott.activitytracker.app.club.ClubEventTexts
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ClubEventKind
import io.github.solcott.activitytracker.lexicon.app.ClubEventView
import io.github.solcott.activitytracker.lexicon.app.ClubEventViewerState
import io.github.solcott.activitytracker.lexicon.community.CalendarEventStatus
import io.github.solcott.activitytracker.lexicon.community.CalendarRsvpStatus
import io.github.solcott.dataresult.Origin
import io.github.solcott.dataresult.Outcome
import io.github.solcott.uistate.Page
import io.github.solcott.uistate.pagedStateOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

/** A race organizer's Races (clubs/organization-accounts): Past over the first race that has ended, and no answer on a past card. */
class ProfileRacesTest {
    private val now = Instant.parse("2026-05-20T12:00:00Z")

    private fun race(rkey: String, startsAt: Instant) =
        ClubEventView(
            uri = AtUri.of(Did("did:plc:wasatch"), Nsid.CALENDAR_EVENT, rkey),
            cid = Cid("bafy$rkey"),
            club = Did("did:plc:wasatch"),
            name = rkey,
            startsAt = startsAt,
            endsAt = startsAt + 5.hours,
            status = CalendarEventStatus.SCHEDULED,
            kind = ClubEventKind.WORKOUT,
            timeZone = "America/Denver",
            paceGroups = emptyList(),
            goingCount = 3,
            canRsvp = true,
            canEdit = false,
            indexedAt = startsAt - 10.days,
            viewer = ClubEventViewerState(rsvp = CalendarRsvpStatus.GOING),
        )

    private fun state(vararg races: ClubEventView) =
        ProfileState(races = pagedStateOf(Outcome.Data(Page(races.toList(), Unit, null), Origin.Network)) { it.uri })

    @Test
    fun pastHeadsTheFirstRaceThatHasEnded() {
        val state =
            state(race("next", now + 3.days), race("later", now + 20.days), race("last", now - 4.days), race("first", now - 30.days))
        assertEquals(listOf(null, null, ClubEventTexts.past, null), (0..3).map { state.raceHeading(it, now) })
        assertNull(state.raceHeading(9, now))
    }

    @Test
    fun onlyPastRacesAreHeadedPastFromTheTop() {
        assertEquals(ClubEventTexts.past, state(race("last", now - 4.days)).raceHeading(0, now))
        assertNull(state(race("next", now + 3.days)).raceHeading(0, now))
    }

    @Test
    fun aPastCardNeverSaysYoureGoing() {
        val going = race("last", now - 4.days)
        assertNotNull(ClubEventTexts.answerBadge(going, past = false))
        assertNull(ClubEventTexts.answerBadge(going, past = true))
    }
}
