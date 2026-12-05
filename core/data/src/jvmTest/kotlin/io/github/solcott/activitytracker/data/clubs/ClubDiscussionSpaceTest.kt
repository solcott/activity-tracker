package io.github.solcott.activitytracker.data.clubs

import io.github.solcott.activitytracker.atproto.xrpc.XrpcException
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ClubRole
import io.github.solcott.activitytracker.lexicon.atgrp.AtgrpScopes
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * A club's discussion space (clubs/club-discussions, clubs/club-hosting): made with the club, turned on later, and following its members.
 */
class ClubDiscussionSpaceTest : ClubRepositoryFixture() {
    /** The club scope as granted before discussions: no grant for the discussion space. */
    private val scopeBeforeDiscussions =
        "atproto ${AtgrpScopes.MANAGE_ADMIN} space:${Nsid.SPACE_CLUB}?collection=${Nsid.CLUB_PROFILE}&action=read&action=create" +
            "&action=update&action=delete&manage=create&manage=update rpc:${Nsid.CLUB_NOTIFY_CLUB}?aud=*"

    private fun bodies(method: String): List<JsonObject> =
        calls.filter { it.second == method }.map { AtJson.parseToJsonElement(it.third).jsonObject }

    private fun discussionCreates() = bodies("com.atproto.space.createSpace").filter { it.str("spaceType") == Nsid.SPACE_CLUB_DISCUSSION }

    private fun JsonObject.publicRead() = getValue("policy").jsonObject["publicRead"]?.jsonPrimitive?.content

    @Test
    fun aNewClubGetsItsDiscussionSpaceWithTheRolesGrants() = runTest {
        repository().create("https://host.test", draft)
        val policy = discussionCreates().single().getValue("policy").jsonObject
        assertEquals("org.atgrp.policy", policy.str("\$type"))
        val grants = policy.getValue("grants").jsonArray.map { it.jsonObject }.associateBy { it.str("role") }
        listOf(ClubRole.OWNER, ClubRole.ADMIN, ClubRole.MODERATOR, ClubRole.MEMBER).forEach { role ->
            assertEquals("true", grants.getValue(role)["write"]?.toString(), "$role writes threads, comments and likes")
        }
        val pin = "space:${Nsid.SPACE_CLUB_DISCUSSION}?collection=${Nsid.CLUB_PIN}&collection=${Nsid.LABEL_RECORD}"
        assertEquals(listOf(pin), grants.getValue(ClubRole.ADMIN).getValue("permissions").jsonArray.map { it.jsonPrimitive.content })
        // Moderators write the club's labels as it (clubs/club-moderation), never its pins.
        val labels = "space:${Nsid.SPACE_CLUB_DISCUSSION}?collection=${Nsid.LABEL_RECORD}"
        assertEquals(listOf(labels), grants.getValue(ClubRole.MODERATOR).getValue("permissions").jsonArray.map { it.jsonPrimitive.content })
        assertNull(grants.getValue(ClubRole.MEMBER)["permissions"], "members don't pin")
        assertNull(grants.getValue(ClubRole.APP)["write"], "the AppView only reads")
        assertNull(policy["publicRead"], "read by its roles only, as the members space is")
    }

    @Test
    fun aClubShowingItsMembersKeepsItsDiscussionsToItsRoles() = runTest {
        repository().create("https://host.test", draft.copy(profile = draft.profile.copy(membersShown = true)))
        assertNull(discussionCreates().single().publicRead())
    }

    @Test
    fun aFailedDiscussionSpaceCreateRetriesTheSameClub() = runTest {
        val repository = repository()
        failingSpaceTypes += Nsid.SPACE_CLUB_DISCUSSION
        assertFailsWith<XrpcException> { repository.create("https://host.test", draft) }
        assertTrue(calls.none { it.second == "com.atproto.space.putRecord" && Nsid.CLUB_PROFILE in it.third }, "stopped at the space")

        failingSpaceTypes.clear()
        assertEquals(club, repository.create("https://host.test", draft))
        assertEquals(1, calls.count { it.second == "org.atgrp.internal.provisionGroup" }, "never a second club")
        assertEquals(2, discussionCreates().size, "the space asked for again, and made")
        assertTrue(Nsid.CLUB_PROFILE to "self" in puts("host.test"))
    }

    @Test
    fun aClubSessionFromBeforeDiscussionsCreatesNothingAndMustSignInAgain() = runTest {
        provisionScope = scopeBeforeDiscussions
        val repository = repository()
        assertFailsWith<ClubDiscussionScopeMissingException> { repository.create("https://host.test", draft) }
        assertEquals(emptyList(), discussionCreates())
        assertFalse(repository.canTurnOnDiscussions(club))

        calls.clear()
        assertFailsWith<ClubDiscussionScopeMissingException> { repository.turnOnDiscussions(club) }
        assertEquals(emptyList(), discussionCreates(), "nothing made")
        assertTrue(calls.none { it.second == Nsid.CLUB_NOTIFY_CLUB })
    }

    @Test
    fun turningDiscussionsOnKeepsThemToTheRolesAndTellsTheAppViewAsTheClub() = runTest {
        val repository = repository()
        repository.create("https://host.test", draft)
        assertTrue(repository.canTurnOnDiscussions(club))
        calls.clear()
        publicReads[Nsid.ATGRP_MEMBERS] = true

        repository.turnOnDiscussions(club)
        assertNull(discussionCreates().single().publicRead(), "never read by anyone, whatever a members space once said")
        val minted = calls.indexOfFirst { it.second == "com.atproto.server.getServiceAuth" && Nsid.CLUB_NOTIFY_CLUB in it.third }
        assertEquals("host.test", calls[minted].first, "the club's own service auth")
        val notified = calls.indexOfFirst { it.first == "appview.test" && it.second == Nsid.CLUB_NOTIFY_CLUB }
        assertTrue(minted in 0..<notified)
        assertTrue("join" !in calls[notified].third, "the AppView is in already")
    }
}
