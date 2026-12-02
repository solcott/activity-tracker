package io.github.solcott.activitytracker.data.clubs

import co.touchlab.kermit.Logger
import io.github.solcott.activitytracker.atproto.AtprotoConfig
import io.github.solcott.activitytracker.atproto.OAuthClientConfig
import io.github.solcott.activitytracker.atproto.crypto.DpopKey
import io.github.solcott.activitytracker.atproto.identity.IdentityResolver
import io.github.solcott.activitytracker.atproto.oauth.OAuthClient
import io.github.solcott.activitytracker.atproto.oauth.OAuthSession
import io.github.solcott.activitytracker.atproto.xrpc.XrpcException
import io.github.solcott.activitytracker.data.db.inMemoryDatabase
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.atgrp.ListJoinRequests
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest

/** An athlete's sessions as clubs (clubs/club-hosting): kept per account, used as the club, dropped when refused or on sign-out. */
class GroupSessionsTest {
    private val alice = Did("did:plc:alice")
    private val club = Did("did:plc:club")
    private val db = inMemoryDatabase()
    private val key = runBlocking { DpopKey.generate().serialize() }
    private val store = testClubSessions(db)

    /** What the club's host answers `listJoinRequests` with, and its token endpoint a refresh. */
    private var hostAnswer = HttpStatusCode.OK to """{"requests":[]}"""
    private val tokenAnswer = HttpStatusCode.BadRequest to """{"error":"invalid_grant"}"""

    private val http =
        HttpClient(
            MockEngine { request ->
                val (status, body) = if (request.url.encodedPath == "/oauth/token") tokenAnswer else hostAnswer
                respond(body, status, headersOf(HttpHeaders.ContentType, "application/json"))
            },
        ) {
            expectSuccess = false
        }
    private val config =
        AtprotoConfig(
            "http://plc.test",
            null,
            "http://appview.test",
            "did:web:appview.test",
            OAuthClientConfig.loopback("http://127.0.0.1/"),
        )
    private val oauth = OAuthClient(http, IdentityResolver(http, config), config.oauth)

    private fun account() = session(alice, "http://pds.test")

    private fun session(did: Did, host: String, expiresIn: kotlin.time.Duration = 1.hours) =
        OAuthSession(
            did = did,
            handle = Handle("lonepeak.clubs.test"),
            pdsUrl = host,
            issuer = host,
            tokenEndpoint = "$host/oauth/token",
            accessToken = "at",
            refreshToken = "rt",
            expiresAt = Clock.System.now() + expiresIn,
            scope = "atproto",
            dpopKey = key,
        )

    private val sessions = GroupSessions(account(), store, oauth, http, Clock.System, Logger)

    private suspend fun listRequests() = sessions.call(club) { it.query(ListJoinRequests.method, ListJoinRequests.Params()) }

    @Test
    fun aClubSessionActsAsTheClubAtItsHost() = runTest {
        sessions.save(club, session(club, "http://host.test"))
        assertTrue(sessions.has(club))
        assertEquals(emptyList(), listRequests().requests)
    }

    @Test
    fun aRefusedRefreshDropsTheSession() = runTest {
        sessions.save(club, session(club, "http://host.test", expiresIn = (-1).hours))
        assertFailsWith<GroupSessionRefusedException> { listRequests() }
        assertFalse(sessions.has(club))
    }

    @Test
    fun aTokenTheHostNoLongerTakesDropsTheSessionButARefusedActionDoesnt() = runTest {
        sessions.save(club, session(club, "http://host.test"))
        hostAnswer = HttpStatusCode.Forbidden to """{"error":"Forbidden","message":"no role of yours may act as the group in this space"}"""
        assertFailsWith<XrpcException> { listRequests() }
        assertTrue(sessions.has(club), "one refused action keeps the session")

        hostAnswer = HttpStatusCode.Unauthorized to """{"error":"InvalidToken"}"""
        assertFailsWith<GroupSessionRefusedException> { listRequests() }
        assertFalse(sessions.has(club))
    }

    @Test
    fun signingOutDropsEveryClubSessionOfTheAccountOnly() = runTest {
        val bob = Did("did:plc:bob")
        store.save(alice, club, session(club, "http://host.test"))
        store.save(alice, Did("did:plc:other"), session(Did("did:plc:other"), "http://host.test"))
        store.save(bob, club, session(club, "http://host.test"))

        store.signedOut(alice)
        assertEquals(emptySet(), store.clubs(alice))
        assertEquals(setOf(club), store.clubs(bob))
    }

    @Test
    fun aSessionForAnotherAccountIsRefused() = runTest {
        assertFailsWith<IllegalArgumentException> { sessions.save(club, session(Did("did:plc:else"), "http://host.test")) }
    }
}
