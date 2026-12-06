package io.github.solcott.activitytracker.data.clubs

import io.github.solcott.activitytracker.atproto.OAuthClientConfig
import io.github.solcott.activitytracker.atproto.xrpc.XrpcException
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ClubRole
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

/** A club's events space (clubs/club-events, clubs/club-hosting): made with the club, or turned on later by an owner or admin. */
class ClubEventSpaceTest : ClubRepositoryFixture() {
    /** The club scope as granted before events: no grant for the events space. */
    private val scopeBeforeEvents =
        OAuthClientConfig.CLUB_SCOPE.split(' ').filterNot { it.startsWith("space:${Nsid.SPACE_CLUB_EVENTS}") }.joinToString(" ")

    private fun eventsCreates(): List<JsonObject> =
        calls
            .filter { it.second == "com.atproto.space.createSpace" }
            .map { AtJson.parseToJsonElement(it.third).jsonObject }
            .filter { it.str("spaceType") == Nsid.SPACE_CLUB_EVENTS }

    @Test
    fun aNewClubGetsItsEventsSpaceWithTheRolesGrants() = runTest {
        repository().create("https://host.test", draft)
        val create = eventsCreates().single()
        assertEquals("community.lexicon.calendar.collection", create.str("spaceType"), "the community calendar type")
        assertEquals("self", create.str("skey"))
        val policy = create.getValue("policy").jsonObject
        assertEquals("org.atgrp.policy", policy.str("\$type"))
        val grants = policy.getValue("grants").jsonArray.map { it.jsonObject }.associateBy { it.str("role") }
        val events =
            "space:${Nsid.SPACE_CLUB_EVENTS}?collection=${Nsid.CALENDAR_EVENT}&collection=${Nsid.CLUB_EVENT_DETAILS}" +
                "&collection=${Nsid.LABEL_RECORD}"
        listOf(ClubRole.OWNER, ClubRole.ADMIN, ClubRole.MODERATOR).forEach { role ->
            assertEquals(listOf(events), grants.getValue(role).getValue("permissions").jsonArray.map { it.jsonPrimitive.content }, role)
        }
        listOf(ClubRole.OWNER, ClubRole.ADMIN, ClubRole.MODERATOR, ClubRole.MEMBER).forEach { role ->
            assertEquals("true", grants.getValue(role)["write"]?.toString(), "$role writes RSVPs")
        }
        assertNull(grants.getValue(ClubRole.MEMBER)["permissions"], "members don't write events")
        assertNull(grants.getValue(ClubRole.APP)["write"], "the AppView only reads")
        assertNull(policy["publicRead"], "never read by anyone outside the club")
    }

    @Test
    fun aFailedEventsSpaceCreateRetriesTheSameClub() = runTest {
        val repository = repository()
        failingSpaceTypes += Nsid.SPACE_CLUB_EVENTS
        assertFailsWith<XrpcException> { repository.create("https://host.test", draft) }
        assertTrue(calls.none { it.second == "com.atproto.space.putRecord" && Nsid.CLUB_PROFILE in it.third }, "stopped at the space")

        failingSpaceTypes.clear()
        assertEquals(club, repository.create("https://host.test", draft))
        assertEquals(1, calls.count { it.second == "org.atgrp.internal.provisionGroup" }, "never a second club")
        assertEquals(2, eventsCreates().size, "the space asked for again, and made")
        assertTrue(Nsid.CLUB_PROFILE to "self" in puts("host.test"))
    }

    @Test
    fun aClubSessionFromBeforeEventsCreatesNothingAndMustSignInAgain() = runTest {
        provisionScope = scopeBeforeEvents
        val repository = repository()
        assertFailsWith<ClubEventsScopeMissingException> { repository.create("https://host.test", draft) }
        assertEquals(emptyList(), eventsCreates())
        assertFalse(repository.canTurnOnEvents(club))

        calls.clear()
        assertFailsWith<ClubEventsScopeMissingException> { repository.turnOnEvents(club) }
        assertEquals(emptyList(), eventsCreates(), "nothing made")
        assertTrue(calls.none { it.second == Nsid.CLUB_NOTIFY_CLUB })
    }

    @Test
    fun turningEventsOnTellsTheAppViewAsTheClub() = runTest {
        val repository = repository()
        repository.create("https://host.test", draft)
        assertTrue(repository.canTurnOnEvents(club))
        calls.clear()

        repository.turnOnEvents(club)
        assertNull(eventsCreates().single().getValue("policy").jsonObject["publicRead"])
        val minted = calls.indexOfFirst { it.second == "com.atproto.server.getServiceAuth" && Nsid.CLUB_NOTIFY_CLUB in it.third }
        assertEquals("host.test", calls[minted].first, "the club's own service auth")
        val notified = calls.indexOfFirst { it.first == "appview.test" && it.second == Nsid.CLUB_NOTIFY_CLUB }
        assertTrue(minted in 0..<notified)
    }
}
