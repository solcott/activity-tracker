package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.db.ClubInboxes
import io.github.solcott.activitytracker.appview.db.SpaceSync
import io.github.solcott.activitytracker.appview.index.JetstreamEvent
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.GetInboxes
import io.github.solcott.activitytracker.lexicon.app.NotifyInbox
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import io.ktor.client.HttpClient
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

/** Who has an invite inbox (clubs/club-records, clubs/club-invites): told by each athlete, served only to a club's managers. */
class ClubInboxesTest : ClubFixture() {
    private val dave = "did:plc:dave"

    private fun inbox(did: String, type: String = Nsid.ATGRP_INBOX, skey: String = "self") = SpaceUri.of(Did(did), type, skey)

    private suspend fun HttpClient.announce(space: SpaceUri, caller: String?): HttpResponse =
        post("/xrpc/${NotifyInbox.NSID}") {
            caller?.let {
                header(HttpHeaders.Authorization, "Bearer ${keys.getValue(it).serviceJwt(it, service, NotifyInbox.NSID)}")
            }
            contentType(ContentType.Application.Json)
            setBody(AtJson.encodeToString(NotifyInbox.Input.serializer(), NotifyInbox.Input(space)))
        }

    private suspend fun HttpClient.inboxes(viewer: String?, vararg actors: String): HttpResponse =
        query(GetInboxes.NSID, (listOf("club=$CLUB") + actors.map { "actors=$it" }).joinToString("&"), viewer)

    private suspend fun HttpClient.inboxesOf(viewer: String, vararg actors: String): List<String> =
        decode(inboxes(viewer, *actors).bodyAsText(), GetInboxes.Output.serializer()).inboxes.map { it.value }

    private fun stored(): Map<String, Long> =
        transaction(db) { ClubInboxes.selectAll().associate { it[ClubInboxes.did] to it[ClubInboxes.announcedAt] } }

    private fun account(did: String, active: Boolean, status: String? = null) = runBlocking {
        indexer.handle(
            JetstreamEvent.Account(did, "2026-10-21T12:00:00.000000Z", account = JetstreamEvent.Account.Body(did, active, status)),
        )
    }

    private fun managedClub() {
        listOf(alice, bob, carol, dave).forEach(::profile)
        club(
            CLUB,
            "Lone Peak Riders",
            memberships = mapOf(alice to listOf("owner", "member"), bob to listOf("member"), carol to listOf("moderator", "member")),
        )
    }

    @Test
    fun anAthleteRecordsOnlyTheirOwnInbox() = testApplication {
        application { appView(config, db, verifier) }
        assertEquals(HttpStatusCode.OK, client.announce(inbox(bob), bob).status)
        val first = stored().getValue(bob)
        assertEquals(HttpStatusCode.OK, client.announce(inbox(bob), bob).status, "harmless to repeat")
        assertEquals(setOf(bob), stored().keys)
        assertTrue(stored().getValue(bob) >= first, "the time it was last told")

        val someoneElses = client.announce(inbox(dave), bob)
        assertEquals(HttpStatusCode.BadRequest, someoneElses.status)
        assertTrue(someoneElses.bodyAsText().contains(NotifyInbox.NOT_INBOX_AUTHORITY))
        for (other in listOf(inbox(dave, type = Nsid.SPACE_ATHLETE), inbox(dave, skey = "other"))) {
            val refused = client.announce(other, dave)
            assertEquals(HttpStatusCode.BadRequest, refused.status)
            assertTrue(refused.bodyAsText().contains(NotifyInbox.UNSUPPORTED_SPACE))
        }
        assertEquals(HttpStatusCode.Unauthorized, client.announce(inbox(dave), null).status)
        assertEquals(setOf(bob), stored().keys)
        // The inbox is never joined or synced.
        assertTrue(transaction(db) { SpaceSync.selectAll().none() })
    }

    @Test
    fun onlyManagersLearnWhoHasAnInbox() = testApplication {
        application { appView(config, db, verifier) }
        managedClub()
        client.announce(inbox(bob), bob)
        client.announce(inbox(dave), dave)

        assertEquals(listOf(bob, dave), client.inboxesOf(alice, bob, carol, dave), "the owner")
        assertEquals(listOf(dave), client.inboxesOf(carol, carol, dave), "a moderator")
        for (viewer in listOf(bob, dave)) {
            val refused = client.inboxes(viewer, bob, dave)
            assertEquals(HttpStatusCode.Forbidden, refused.status, "$viewer isn't a manager")
            assertTrue(refused.bodyAsText().contains(GetInboxes.NOT_ALLOWED))
        }
        assertEquals(HttpStatusCode.Unauthorized, client.inboxes(null, bob).status)
        val tooMany = (1..GetInboxes.MAX_ACTORS + 1).map { "did:plc:x$it" }.toTypedArray()
        assertEquals(HttpStatusCode.BadRequest, client.inboxes(alice, *tooMany).status)
    }

    @Test
    fun blocksAndAccountsNotServedAreLeftOut() = testApplication {
        application { appView(config, db, verifier) }
        managedClub()
        client.announce(inbox(bob), bob)
        client.announce(inbox(dave), dave)
        commit(
            dave,
            Nsid.BSKY_GRAPH_BLOCK,
            "3kb1",
            """{"${'$'}type":"app.bsky.graph.block","subject":"$alice","createdAt":"2026-10-14T07:00:00Z"}""",
        )
        assertEquals(listOf(bob), client.inboxesOf(alice, bob, dave), "a block either way")

        account(bob, active = false, status = "takendown")
        assertEquals(emptyList(), client.inboxesOf(alice, bob))
        assertEquals(setOf(bob, dave), stored().keys, "kept while taken down")
        account(bob, active = true)
        assertEquals(listOf(bob), client.inboxesOf(alice, bob))

        account(bob, active = false, status = "deleted")
        assertEquals(setOf(dave), stored().keys, "dropped with the account")
    }
}
