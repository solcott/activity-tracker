package io.github.solcott.activitytracker.atproto

import io.github.solcott.activitytracker.lexicon.Nsid
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What [OAuthClientConfig]'s scopes grant in club discussion spaces (clubs/club-discussions), read through [SpaceScopes]. */
class SpaceScopesTest {
    private val user = OAuthClientConfig.DEFAULT_SCOPE
    private val club = OAuthClientConfig.CLUB_SCOPE

    /** The user scope as granted before discussions: without the discussion space grant. */
    private val userBefore = user.replace("${OAuthClientConfig.CLUB_DISCUSSION_SCOPE} ", "")

    /** The club scope as granted before discussions: the club space and notifyClub only. */
    private val clubBefore = club.split(' ').filterNot { it.startsWith("space:${Nsid.SPACE_CLUB_DISCUSSION}") }.joinToString(" ")

    @Test
    fun userScopeWritesThreadsCommentsAndLikesInDiscussionSpaces() {
        for (collection in listOf(Nsid.CLUB_THREAD, Nsid.FEED_COMMENT, Nsid.FEED_LIKE)) {
            assertTrue(SpaceScopes.canWrite(user, Nsid.SPACE_CLUB_DISCUSSION, collection), collection)
        }
        assertFalse(SpaceScopes.canWrite(user, Nsid.SPACE_CLUB_DISCUSSION, Nsid.CLUB_PIN), "only the club pins")
        assertFalse(SpaceScopes.canCreate(user, Nsid.SPACE_CLUB_DISCUSSION), "only the club creates the space")
    }

    @Test
    fun userScopeKeepsTheAthleteSpaceGrantLast() {
        // The PDS extends the last scope with the athlete space's declared collections, so it must stay the athlete space's.
        assertTrue(user.split(' ').last().startsWith("space:${Nsid.SPACE_ATHLETE}?"))
        assertTrue(SpaceScopes.canWrite(user, Nsid.SPACE_ATHLETE, Nsid.FEED_LIKE))
    }

    @Test
    fun clubScopeCreatesTheDiscussionSpaceAndWritesPins() {
        assertTrue(SpaceScopes.canCreate(club, Nsid.SPACE_CLUB_DISCUSSION))
        assertTrue(SpaceScopes.canWrite(club, Nsid.SPACE_CLUB_DISCUSSION, Nsid.CLUB_PIN))
        assertFalse(SpaceScopes.canWrite(club, Nsid.SPACE_CLUB_DISCUSSION, Nsid.CLUB_THREAD), "the club doesn't write threads")
        assertTrue(SpaceScopes.canWrite(club, Nsid.SPACE_CLUB, Nsid.CLUB_PROFILE), "the club space's grant stays")
        assertTrue(SpaceScopes.canCreate(club, Nsid.SPACE_CLUB))
    }

    @Test
    fun clubScopeWritesLabelsInItsDiscussionAndEventsSpaces() {
        assertTrue(SpaceScopes.canWrite(club, Nsid.SPACE_CLUB_DISCUSSION, Nsid.LABEL_RECORD))
        assertTrue(SpaceScopes.canWrite(club, Nsid.SPACE_CLUB_EVENTS, Nsid.LABEL_RECORD))
        assertFalse(SpaceScopes.canWrite(user, Nsid.SPACE_CLUB_DISCUSSION, Nsid.LABEL_RECORD), "only the club labels")
    }

    @Test
    fun clubScopeCreatesTheTrailsSpaceAndWritesUpdatesAndTheApplication() {
        assertTrue(SpaceScopes.canCreate(club, Nsid.SPACE_CLUB_TRAILS))
        assertTrue(SpaceScopes.canWrite(club, Nsid.SPACE_CLUB_TRAILS, Nsid.CLUB_TRAIL_UPDATE))
        assertTrue(SpaceScopes.canWrite(club, Nsid.SPACE_CLUB, Nsid.CLUB_STEWARDSHIP_APPLICATION))
        assertFalse(SpaceScopes.canWrite(user, Nsid.SPACE_CLUB_TRAILS, Nsid.CLUB_TRAIL_UPDATE), "only the club posts updates")
    }

    @Test
    fun clubSessionsFromBeforeStewardsReportTheScopeMissing() {
        val before =
            club
                .split(' ')
                .filterNot { it.startsWith("space:${Nsid.SPACE_CLUB_TRAILS}") }
                .joinToString(" ")
                .replace("&collection=${Nsid.CLUB_STEWARDSHIP_APPLICATION}", "")
        assertFalse(SpaceScopes.canCreate(before, Nsid.SPACE_CLUB_TRAILS))
        assertFalse(SpaceScopes.canWrite(before, Nsid.SPACE_CLUB, Nsid.CLUB_STEWARDSHIP_APPLICATION))
        assertTrue(SpaceScopes.canWrite(before, Nsid.SPACE_CLUB, Nsid.CLUB_PROFILE))
    }

    @Test
    fun sessionsFromBeforeDiscussionsReportTheScopeMissing() {
        for (collection in listOf(Nsid.CLUB_THREAD, Nsid.FEED_COMMENT, Nsid.FEED_LIKE)) {
            assertFalse(SpaceScopes.canWrite(userBefore, Nsid.SPACE_CLUB_DISCUSSION, collection), collection)
        }
        assertFalse(SpaceScopes.canCreate(clubBefore, Nsid.SPACE_CLUB_DISCUSSION))
        assertFalse(SpaceScopes.canWrite(clubBefore, Nsid.SPACE_CLUB_DISCUSSION, Nsid.CLUB_PIN))
    }

    @Test
    fun aClubSpaceGrantDoesNotCoverTheDiscussionSpace() {
        // space.club is a prefix of space.clubDiscussion: grants match the whole type.
        val clubSpaceOnly = "space:${Nsid.SPACE_CLUB}?collection=${Nsid.CLUB_PIN}&action=create&manage=create"
        assertFalse(SpaceScopes.canWrite(clubSpaceOnly, Nsid.SPACE_CLUB_DISCUSSION, Nsid.CLUB_PIN))
        assertFalse(SpaceScopes.canCreate(clubSpaceOnly, Nsid.SPACE_CLUB_DISCUSSION))
    }

    @Test
    fun aGrantWithoutCollectionsOrActionsCoversThemAll() {
        assertTrue(SpaceScopes.canWrite("atproto space:${Nsid.SPACE_CLUB_DISCUSSION}", Nsid.SPACE_CLUB_DISCUSSION, Nsid.CLUB_THREAD))
        assertFalse(
            SpaceScopes.canWrite("space:${Nsid.SPACE_CLUB_DISCUSSION}?action=read", Nsid.SPACE_CLUB_DISCUSSION, Nsid.CLUB_THREAD),
            "read only",
        )
    }

    @Test
    fun declaredScopeCoversBothNewGrants() {
        val declared = OAuthClientConfig.DECLARED_SCOPE.split(' ')
        assertTrue(OAuthClientConfig.CLUB_DISCUSSION_SCOPE in declared)
        assertEquals(1, declared.count { it.startsWith("space:${Nsid.SPACE_CLUB_DISCUSSION}?collection=${Nsid.CLUB_PIN}") })
    }

    @Test
    fun userScopeWritesRsvpsInEventsSpaces() {
        for (collection in listOf(Nsid.CALENDAR_RSVP, Nsid.CLUB_RSVP_DETAILS)) {
            assertTrue(SpaceScopes.canWrite(user, Nsid.SPACE_CLUB_EVENTS, collection), collection)
        }
        assertFalse(SpaceScopes.canWrite(user, Nsid.SPACE_CLUB_EVENTS, Nsid.CALENDAR_EVENT), "only the club writes events")
        assertFalse(SpaceScopes.canWrite(user, Nsid.SPACE_CLUB_EVENTS, Nsid.CLUB_EVENT_DETAILS), "only the club writes details")
        assertFalse(SpaceScopes.canCreate(user, Nsid.SPACE_CLUB_EVENTS), "only the club creates the space")
        assertTrue(user.split(' ').last().startsWith("space:${Nsid.SPACE_ATHLETE}?"), "the athlete space grant stays last")
    }

    @Test
    fun clubScopeCreatesTheEventsSpaceAndWritesEvents() {
        assertTrue(SpaceScopes.canCreate(club, Nsid.SPACE_CLUB_EVENTS))
        assertTrue(SpaceScopes.canWrite(club, Nsid.SPACE_CLUB_EVENTS, Nsid.CALENDAR_EVENT))
        assertTrue(SpaceScopes.canWrite(club, Nsid.SPACE_CLUB_EVENTS, Nsid.CLUB_EVENT_DETAILS))
        assertFalse(SpaceScopes.canWrite(club, Nsid.SPACE_CLUB_EVENTS, Nsid.CALENDAR_RSVP), "the club doesn't answer its own events")
    }

    @Test
    fun sessionsFromBeforeEventsReportTheScopeMissing() {
        val userBeforeEvents = user.replace("${OAuthClientConfig.CLUB_EVENTS_SCOPE} ", "")
        val clubBeforeEvents = club.split(' ').filterNot { it.startsWith("space:${Nsid.SPACE_CLUB_EVENTS}") }.joinToString(" ")
        assertFalse(SpaceScopes.canWrite(userBeforeEvents, Nsid.SPACE_CLUB_EVENTS, Nsid.CALENDAR_RSVP))
        assertFalse(SpaceScopes.canWrite(userBeforeEvents, Nsid.SPACE_CLUB_EVENTS, Nsid.CLUB_RSVP_DETAILS))
        assertFalse(SpaceScopes.canCreate(clubBeforeEvents, Nsid.SPACE_CLUB_EVENTS))
        assertFalse(SpaceScopes.canWrite(clubBeforeEvents, Nsid.SPACE_CLUB_EVENTS, Nsid.CALENDAR_EVENT))
        assertTrue(SpaceScopes.canWrite(clubBeforeEvents, Nsid.SPACE_CLUB_DISCUSSION, Nsid.CLUB_PIN), "discussions stay")
    }

    @Test
    fun bareCalendarGrantCoversOnlyItsDeclaredCollections() {
        val bare = "space:${Nsid.SPACE_CLUB_EVENTS}?authority=*"
        assertTrue(SpaceScopes.canWrite(bare, Nsid.SPACE_CLUB_EVENTS, Nsid.CALENDAR_RSVP), "the declaration lists RSVPs")
        assertFalse(SpaceScopes.canWrite(bare, Nsid.SPACE_CLUB_EVENTS, Nsid.CLUB_RSVP_DETAILS), "the declaration doesn't list our details")
        assertFalse(SpaceScopes.canWrite(bare, Nsid.SPACE_CLUB_EVENTS, Nsid.LABEL_RECORD))
    }

    @Test
    fun declaredScopeCoversTheEventsGrants() {
        val declared = OAuthClientConfig.DECLARED_SCOPE.split(' ')
        assertTrue(OAuthClientConfig.CLUB_EVENTS_SCOPE in declared)
        assertEquals(1, declared.count { it.startsWith("space:${Nsid.SPACE_CLUB_EVENTS}?collection=${Nsid.CALENDAR_EVENT}") })
    }
}
