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
}
