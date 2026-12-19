package io.github.solcott.activitytracker.data.clubs

import co.touchlab.kermit.Logger
import com.sun.net.httpserver.HttpServer
import io.github.solcott.activitytracker.atproto.OAuthClientConfig
import io.github.solcott.activitytracker.atproto.crypto.DpopKey
import io.github.solcott.activitytracker.atproto.identity.IdentityResolver
import io.github.solcott.activitytracker.atproto.oauth.OAuthClient
import io.github.solcott.activitytracker.atproto.oauth.OAuthSession
import io.github.solcott.activitytracker.atproto.xrpc.createHttpClient
import io.github.solcott.activitytracker.data.appLoopback
import io.github.solcott.activitytracker.data.auth.InMemorySecretCipher
import io.github.solcott.activitytracker.data.auth.parseRedirectParams
import io.github.solcott.activitytracker.data.db.inMemoryDatabase
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.Tid
import io.github.solcott.activitytracker.lexicon.atgrp.RuleRecord
import io.github.solcott.activitytracker.lexicon.atproto.Space
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import java.net.InetAddress
import java.net.InetSocketAddress
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

/**
 * Task 6.9 on the local stack, with a person at the browser: signs a second admin in as a club through its host's page, then writes a rule
 * as the club with the session that came back. Skipped unless `CLUB_SIGN_IN_LIVE` names the club's DID (and `CLUB_SIGN_IN_AS` the admin's
 * DID, which keys the session as the app would):
 * ```
 * CLUB_SIGN_IN_LIVE=did:plc:… CLUB_SIGN_IN_AS=did:plc:… ./gradlew :core-data:jvmTest --tests "*.ClubSignInLiveTest"
 * ```
 */
class ClubSignInLiveTest {
    @Test
    fun aSecondAdminSignsInAsTheClubAndWritesAsIt() {
        val club = System.getenv("CLUB_SIGN_IN_LIVE")?.let(::Did) ?: return
        val admin = Did(checkNotNull(System.getenv("CLUB_SIGN_IN_AS")) { "CLUB_SIGN_IN_AS names the admin's DID" })
        runBlocking {
            val redirect = CompletableDeferred<Map<String, String>>()
            val server =
                HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), PORT), 0).apply {
                    createContext("/callback") { exchange ->
                        redirect.complete(parseRedirectParams("http://127.0.0.1:$PORT${exchange.requestURI}"))
                        val body = "Back in the test. You can close this tab.".encodeToByteArray()
                        exchange.sendResponseHeaders(200, body.size.toLong())
                        exchange.responseBody.use { it.write(body) }
                    }
                    start()
                }
            try {
                val http = createHttpClient()
                val config = OAuthClientConfig.appLoopback("http://127.0.0.1:$PORT/callback")
                val oauth = OAuthClient(http, IdentityResolver(http, "http://localhost:2582", "http://localhost:2583"), config)
                val db = inMemoryDatabase()
                val store = testClubSessions(db)
                val signIns = ClubSignIns(db, InMemorySecretCipher(), oauth, store, Clock.System, Logger)

                val url = signIns.begin(admin, club)
                println("Opening the club's host sign-in: $url")
                ProcessBuilder("open", url).start()
                signIns.complete(withTimeout(10.minutes) { redirect.await() })
                assertEquals(ClubSignInResult.SignedIn(admin, club), signIns.last.value, "${signIns.last.value}")

                val account =
                    OAuthSession(admin, Handle("admin.test"), "", "", "", null, "", null, null, "", DpopKey.generate().serialize())
                val sessions = GroupSessions(account, store, oauth, http, Clock.System, Logger)
                val rule =
                    AtJson.encodeToJsonElement(
                        RuleRecord.serializer(),
                        RuleRecord("Signed in elsewhere", text = "Written by a second admin."),
                    )
                val written =
                    sessions.call(club) {
                        it.procedure(
                            Space.PutRecord.method,
                            Space.PutRecord.Input(SpaceUri.of(club, Nsid.ATGRP_MEMBERS, "self"), club, Nsid.ATGRP_RULE, Tid.next(), rule),
                        )
                    }
                println("Wrote a rule as the club: $written")
            } finally {
                server.stop(0)
            }
        }
    }

    private companion object {
        const val PORT = 8765
    }
}
