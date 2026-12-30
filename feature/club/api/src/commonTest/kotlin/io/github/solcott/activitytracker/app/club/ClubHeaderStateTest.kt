package io.github.solcott.activitytracker.app.club

import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ClubAccess
import io.github.solcott.activitytracker.lexicon.app.ClubArea
import io.github.solcott.activitytracker.lexicon.app.ClubEventKind
import io.github.solcott.activitytracker.lexicon.app.ClubEventView
import io.github.solcott.activitytracker.lexicon.app.ClubKind
import io.github.solcott.activitytracker.lexicon.app.ClubMemberListVisibility
import io.github.solcott.activitytracker.lexicon.app.ClubView
import io.github.solcott.activitytracker.lexicon.app.ClubViewBasic
import io.github.solcott.activitytracker.lexicon.app.ClubViewerState
import io.github.solcott.activitytracker.lexicon.app.ClubVisibility
import io.github.solcott.activitytracker.lexicon.atgrp.JoinPolicy
import io.github.solcott.activitytracker.lexicon.community.CalendarEventStatus
import io.github.solcott.uistate.ContentState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.LocalDate

/** What the club page's header shows (clubs/club-page): its cover, its home area on About, and the sun on a day with an event. */
class ClubHeaderStateTest {
    private val saturday = LocalDate(2026, 12, 5)

    private fun state(
        member: Boolean = true,
        cover: String? = null,
        area: ClubArea? = null,
        events: List<ClubEventView> = emptyList(),
        today: LocalDate = saturday,
    ) =
        ClubState(
            CLUB,
            ContentState(
                ClubView(
                    basic =
                        ClubViewBasic(
                            did = Did(CLUB),
                            handle = Handle("lonepeak.clubs.example.com"),
                            displayName = "Lone Peak Riders",
                            sports = emptyList(),
                            kind = ClubKind.CLUB,
                            joinPolicy = JoinPolicy.OPEN,
                            visibility = ClubVisibility.PUBLIC,
                            memberCount = 37,
                            access = ClubAccess.FULL,
                            viewer = ClubViewerState(member = member, roles = emptyList()),
                        ),
                    memberListVisibility = ClubMemberListVisibility.MEMBERS,
                    rules = emptyList(),
                    cover = cover,
                    homeArea = area,
                ),
            ),
            week = ClubWeek(today = today, events = ClubWeek.eventsThisWeek(events, today).toImmutableList(), eventsKnown = true),
        )

    private fun event(startsAt: String, zone: String = "America/Denver", status: String = CalendarEventStatus.SCHEDULED) =
        ClubEventView(
            uri = AtUri.of(Did(CLUB), Nsid.CALENDAR_EVENT, "ride"),
            cid = Cid("bafyreiride"),
            club = Did(CLUB),
            name = "Canyon ride",
            startsAt = Instant.parse(startsAt),
            endsAt = Instant.parse(startsAt) + 2.hours,
            status = status,
            kind = ClubEventKind.WORKOUT,
            timeZone = zone,
            paceGroups = emptyList(),
            goingCount = 3,
            canRsvp = true,
            canEdit = false,
            indexedAt = Instant.parse(startsAt),
        )

    @Test
    fun theSunIsUpOnADayWithAnEvent() {
        val ride = event("2026-12-05T15:00:00Z")
        assertTrue(state(events = listOf(ride)).eventToday)
        assertFalse(state(events = listOf(ride), today = LocalDate(2026, 12, 4)).eventToday)
        assertFalse(state().eventToday)
    }

    @Test
    fun aCancelledEventBringsNoSun() {
        assertFalse(state(events = listOf(event("2026-12-05T15:00:00Z", status = CalendarEventStatus.CANCELLED))).eventToday)
    }

    /** Sunday morning in Auckland, though it is still Saturday in Denver: the day its row and its marked day say. */
    @Test
    fun anEventElsewhereCountsOnItsOwnDate() {
        val auckland = event("2026-12-05T20:00:00Z", zone = "Pacific/Auckland")
        assertFalse(state(events = listOf(auckland)).eventToday)
        assertTrue(state(events = listOf(auckland), today = LocalDate(2026, 12, 6)).eventToday)
    }

    @Test
    fun aNonMemberNeverSeesTheSun() {
        assertFalse(state(member = false, events = listOf(event("2026-12-05T15:00:00Z"))).eventToday)
    }

    @Test
    fun aBlankCoverIsNone() {
        assertEquals("https://example.com/c.jpg", state(cover = "https://example.com/c.jpg").cover)
        assertNull(state(cover = " ").cover)
        assertNull(state().cover)
    }

    @Test
    fun aHomeAreaWithNoExtentHasNoMap() {
        val area = ClubArea(minLat = 404_700_000, minLng = -1_118_700_000, maxLat = 405_300_000, maxLng = -1_117_900_000)
        assertNotNull(state(area = area).homeArea)
        assertNull(state(area = area.copy(maxLat = area.minLat)).homeArea)
        assertNull(state().homeArea)
    }

    private companion object {
        const val CLUB = "did:plc:lonepeak"
    }
}
