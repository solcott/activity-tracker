package io.github.solcott.activitytracker.data

import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.AppScopes
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What [AppScopes] grant in club discussion spaces (clubs/club-discussions), read through [AppSpaceScopes]. */
class AppSpaceScopesTest {
    private val user = AppScopes.DEFAULT_SCOPE
    private val club = AppScopes.CLUB_SCOPE

    /** The user scope as granted before discussions: without the discussion space grant. */
    private val userBefore = user.replace("${AppScopes.CLUB_DISCUSSION_SCOPE} ", "")

    /** The club scope as granted before discussions: the club space and notifyClub only. */
    private val clubBefore = club.split(' ').filterNot { it.startsWith("space:${Nsid.SPACE_CLUB_DISCUSSION}") }.joinToString(" ")

    @Test
    fun userScopeWritesThreadsCommentsAndLikesInDiscussionSpaces() {
        for (collection in listOf(Nsid.CLUB_THREAD, Nsid.FEED_COMMENT, Nsid.FEED_LIKE)) {
            assertTrue(AppSpaceScopes.canWrite(user, Nsid.SPACE_CLUB_DISCUSSION, collection), collection)
        }
        assertFalse(AppSpaceScopes.canWrite(user, Nsid.SPACE_CLUB_DISCUSSION, Nsid.CLUB_PIN), "only the club pins")
        assertFalse(AppSpaceScopes.canCreate(user, Nsid.SPACE_CLUB_DISCUSSION), "only the club creates the space")
    }

    @Test
    fun userScopeKeepsTheAthleteSpaceGrantLast() {
        // The PDS extends the last scope with the athlete space's declared collections, so it must stay the athlete space's.
        assertTrue(user.split(' ').last().startsWith("space:${Nsid.SPACE_ATHLETE}?"))
        assertTrue(AppSpaceScopes.canWrite(user, Nsid.SPACE_ATHLETE, Nsid.FEED_LIKE))
    }

    @Test
    fun clubScopeCreatesTheDiscussionSpaceAndWritesPins() {
        assertTrue(AppSpaceScopes.canCreate(club, Nsid.SPACE_CLUB_DISCUSSION))
        assertTrue(AppSpaceScopes.canWrite(club, Nsid.SPACE_CLUB_DISCUSSION, Nsid.CLUB_PIN))
        assertFalse(AppSpaceScopes.canWrite(club, Nsid.SPACE_CLUB_DISCUSSION, Nsid.CLUB_THREAD), "the club doesn't write threads")
        assertTrue(AppSpaceScopes.canWrite(club, Nsid.SPACE_CLUB, Nsid.CLUB_PROFILE), "the club space's grant stays")
        assertTrue(AppSpaceScopes.canCreate(club, Nsid.SPACE_CLUB))
    }

    @Test
    fun clubScopeWritesLabelsInItsDiscussionAndEventsSpaces() {
        assertTrue(AppSpaceScopes.canWrite(club, Nsid.SPACE_CLUB_DISCUSSION, Nsid.LABEL_RECORD))
        assertTrue(AppSpaceScopes.canWrite(club, Nsid.SPACE_CLUB_EVENTS, Nsid.LABEL_RECORD))
        assertFalse(AppSpaceScopes.canWrite(user, Nsid.SPACE_CLUB_DISCUSSION, Nsid.LABEL_RECORD), "only the club labels")
    }

    @Test
    fun clubScopeCreatesTheTrailsSpaceAndWritesUpdatesAndTheApplication() {
        assertTrue(AppSpaceScopes.canCreate(club, Nsid.SPACE_CLUB_TRAILS))
        assertTrue(AppSpaceScopes.canWrite(club, Nsid.SPACE_CLUB_TRAILS, Nsid.CLUB_TRAIL_UPDATE))
        assertTrue(AppSpaceScopes.canWrite(club, Nsid.SPACE_CLUB, Nsid.CLUB_STEWARDSHIP_APPLICATION))
        assertFalse(AppSpaceScopes.canWrite(user, Nsid.SPACE_CLUB_TRAILS, Nsid.CLUB_TRAIL_UPDATE), "only the club posts updates")
    }

    @Test
    fun clubSessionsFromBeforeStewardsReportTheScopeMissing() {
        val before =
            club
                .split(' ')
                .filterNot { it.startsWith("space:${Nsid.SPACE_CLUB_TRAILS}") }
                .joinToString(" ")
                .replace("&collection=${Nsid.CLUB_STEWARDSHIP_APPLICATION}", "")
        assertFalse(AppSpaceScopes.canCreate(before, Nsid.SPACE_CLUB_TRAILS))
        assertFalse(AppSpaceScopes.canWrite(before, Nsid.SPACE_CLUB, Nsid.CLUB_STEWARDSHIP_APPLICATION))
        assertTrue(AppSpaceScopes.canWrite(before, Nsid.SPACE_CLUB, Nsid.CLUB_PROFILE))
    }

    @Test
    fun sessionsFromBeforeDiscussionsReportTheScopeMissing() {
        for (collection in listOf(Nsid.CLUB_THREAD, Nsid.FEED_COMMENT, Nsid.FEED_LIKE)) {
            assertFalse(AppSpaceScopes.canWrite(userBefore, Nsid.SPACE_CLUB_DISCUSSION, collection), collection)
        }
        assertFalse(AppSpaceScopes.canCreate(clubBefore, Nsid.SPACE_CLUB_DISCUSSION))
        assertFalse(AppSpaceScopes.canWrite(clubBefore, Nsid.SPACE_CLUB_DISCUSSION, Nsid.CLUB_PIN))
    }

    @Test
    fun aClubSpaceGrantDoesNotCoverTheDiscussionSpace() {
        // space.club is a prefix of space.clubDiscussion: grants match the whole type.
        val clubSpaceOnly = "space:${Nsid.SPACE_CLUB}?collection=${Nsid.CLUB_PIN}&action=create&manage=create"
        assertFalse(AppSpaceScopes.canWrite(clubSpaceOnly, Nsid.SPACE_CLUB_DISCUSSION, Nsid.CLUB_PIN))
        assertFalse(AppSpaceScopes.canCreate(clubSpaceOnly, Nsid.SPACE_CLUB_DISCUSSION))
    }

    @Test
    fun aGrantWithoutCollectionsOrActionsCoversThemAll() {
        assertTrue(AppSpaceScopes.canWrite("atproto space:${Nsid.SPACE_CLUB_DISCUSSION}", Nsid.SPACE_CLUB_DISCUSSION, Nsid.CLUB_THREAD))
        assertFalse(
            AppSpaceScopes.canWrite("space:${Nsid.SPACE_CLUB_DISCUSSION}?action=read", Nsid.SPACE_CLUB_DISCUSSION, Nsid.CLUB_THREAD),
            "read only",
        )
    }

    @Test
    fun declaredScopeCoversBothNewGrants() {
        val declared = AppScopes.DECLARED_SCOPE.split(' ')
        assertTrue(AppScopes.CLUB_DISCUSSION_SCOPE in declared)
        assertEquals(1, declared.count { it.startsWith("space:${Nsid.SPACE_CLUB_DISCUSSION}?collection=${Nsid.CLUB_PIN}") })
    }

    @Test
    fun userScopeWritesRsvpsInEventsSpaces() {
        for (collection in listOf(Nsid.CALENDAR_RSVP, Nsid.CLUB_RSVP_DETAILS)) {
            assertTrue(AppSpaceScopes.canWrite(user, Nsid.SPACE_CLUB_EVENTS, collection), collection)
        }
        assertFalse(AppSpaceScopes.canWrite(user, Nsid.SPACE_CLUB_EVENTS, Nsid.CALENDAR_EVENT), "only the club writes events")
        assertFalse(AppSpaceScopes.canWrite(user, Nsid.SPACE_CLUB_EVENTS, Nsid.CLUB_EVENT_DETAILS), "only the club writes details")
        assertFalse(AppSpaceScopes.canCreate(user, Nsid.SPACE_CLUB_EVENTS), "only the club creates the space")
        assertTrue(user.split(' ').last().startsWith("space:${Nsid.SPACE_ATHLETE}?"), "the athlete space grant stays last")
    }

    @Test
    fun clubScopeCreatesTheEventsSpaceAndWritesEvents() {
        assertTrue(AppSpaceScopes.canCreate(club, Nsid.SPACE_CLUB_EVENTS))
        assertTrue(AppSpaceScopes.canWrite(club, Nsid.SPACE_CLUB_EVENTS, Nsid.CALENDAR_EVENT))
        assertTrue(AppSpaceScopes.canWrite(club, Nsid.SPACE_CLUB_EVENTS, Nsid.CLUB_EVENT_DETAILS))
        assertFalse(AppSpaceScopes.canWrite(club, Nsid.SPACE_CLUB_EVENTS, Nsid.CALENDAR_RSVP), "the club doesn't answer its own events")
    }

    @Test
    fun sessionsFromBeforeEventsReportTheScopeMissing() {
        val userBeforeEvents = user.replace("${AppScopes.CLUB_EVENTS_SCOPE} ", "")
        val clubBeforeEvents = club.split(' ').filterNot { it.startsWith("space:${Nsid.SPACE_CLUB_EVENTS}") }.joinToString(" ")
        assertFalse(AppSpaceScopes.canWrite(userBeforeEvents, Nsid.SPACE_CLUB_EVENTS, Nsid.CALENDAR_RSVP))
        assertFalse(AppSpaceScopes.canWrite(userBeforeEvents, Nsid.SPACE_CLUB_EVENTS, Nsid.CLUB_RSVP_DETAILS))
        assertFalse(AppSpaceScopes.canCreate(clubBeforeEvents, Nsid.SPACE_CLUB_EVENTS))
        assertFalse(AppSpaceScopes.canWrite(clubBeforeEvents, Nsid.SPACE_CLUB_EVENTS, Nsid.CALENDAR_EVENT))
        assertTrue(AppSpaceScopes.canWrite(clubBeforeEvents, Nsid.SPACE_CLUB_DISCUSSION, Nsid.CLUB_PIN), "discussions stay")
    }

    @Test
    fun bareCalendarGrantCoversOnlyItsDeclaredCollections() {
        val bare = "space:${Nsid.SPACE_CLUB_EVENTS}?authority=*"
        assertTrue(AppSpaceScopes.canWrite(bare, Nsid.SPACE_CLUB_EVENTS, Nsid.CALENDAR_RSVP), "the declaration lists RSVPs")
        assertFalse(
            AppSpaceScopes.canWrite(bare, Nsid.SPACE_CLUB_EVENTS, Nsid.CLUB_RSVP_DETAILS),
            "the declaration doesn't list our details",
        )
        assertFalse(AppSpaceScopes.canWrite(bare, Nsid.SPACE_CLUB_EVENTS, Nsid.LABEL_RECORD))
    }

    @Test
    fun declaredScopeCoversTheEventsGrants() {
        val declared = AppScopes.DECLARED_SCOPE.split(' ')
        assertTrue(AppScopes.CLUB_EVENTS_SCOPE in declared)
        assertEquals(1, declared.count { it.startsWith("space:${Nsid.SPACE_CLUB_EVENTS}?collection=${Nsid.CALENDAR_EVENT}") })
    }
}
