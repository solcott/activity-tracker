package io.github.solcott.activitytracker.data.profile

import io.github.solcott.activitytracker.data.TestProfiles
import io.github.solcott.activitytracker.data.di.TestSession
import io.github.solcott.activitytracker.data.di.signedInTestSession
import io.github.solcott.activitytracker.lexicon.AtprotoNsid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.GetBlueskyMatches
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.dataresult.Outcome
import io.github.solcott.uistate.Page
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException

/**
 * Onboarding's reads from the athlete's own repo (profile/onboarding, graph/bluesky-suggestions): their Bluesky profile and follows, the
 * check that opens onboarding, and the dismissal, against a fake PDS that logs every write and an AppView answering which follows use the
 * app.
 */
class BlueskyOnboardingTest {
    private val alice = Did("did:plc:alice")

    /** Alice's app profile record as JSON, or none. */
    private var appProfile: String? = """{"${'$'}type":"${Nsid.ACTOR_PROFILE}"}"""

    /** Alice's Bluesky profile record as JSON, or none. */
    private var bskyProfile: String? =
        """{"${'$'}type":"app.bsky.actor.profile","displayName":"Alice","description":"Rides bikes",""" +
            """"avatar":{"${'$'}type":"blob","ref":{"${'$'}link":"bafkbsky"},"mimeType":"image/jpeg","size":7}}"""

    /** Alice's Bluesky follows' subjects, newest first. */
    private var follows: List<String> = emptyList()

    /** The DIDs the AppView says use the app. */
    private var users: Set<String> = emptySet()

    private var pdsDown = false

    /** Each AppView batch asked, in order. */
    private val batches = mutableListOf<List<String>>()

    /** Each listRecords page asked, in order, by cursor. */
    private val listed = mutableListOf<String?>()

    /** Every POST to the PDS but service auth, as its path. */
    private val pdsWrites = mutableListOf<String>()

    private val http =
        HttpClient(
            MockEngine { request ->
                val json = headersOf("Content-Type", "application/json")
                fun error(name: String, status: HttpStatusCode = HttpStatusCode.BadRequest) = respond("""{"error":"$name"}""", status, json)
                val path = request.url.encodedPath
                if (request.url.host == "pds.test" && path != "/xrpc/com.atproto.server.getServiceAuth") {
                    if (pdsDown) throw IOException("Connection refused")
                    if (request.method == HttpMethod.Post) pdsWrites += path
                }
                when ("${request.url.host}$path") {
                    "pds.test/xrpc/com.atproto.server.getServiceAuth" -> respond("""{"token":"service-jwt"}""", headers = json)

                    "pds.test/xrpc/com.atproto.repo.getRecord" -> {
                        val collection = request.url.parameters["collection"]
                        val value = if (collection == AtprotoNsid.BSKY_ACTOR_PROFILE) bskyProfile else appProfile
                        if (value == null) error("RecordNotFound")
                        else respond("""{"uri":"at://$alice/$collection/self","cid":"bafyrec","value":$value}""", headers = json)
                    }

                    "pds.test/xrpc/com.atproto.repo.listRecords" -> {
                        assertEquals(AtprotoNsid.BSKY_GRAPH_FOLLOW, request.url.parameters["collection"])
                        val cursor = request.url.parameters["cursor"]
                        listed += cursor
                        val limit = request.url.parameters["limit"]!!.toInt()
                        val from = cursor?.toInt() ?: 0
                        val page = follows.drop(from).take(limit)
                        val records =
                            page.withIndex().joinToString(",") { (i, did) ->
                                """{"uri":"at://$alice/app.bsky.graph.follow/r${from + i}","cid":"bafyf","value":""" +
                                    """{"${'$'}type":"app.bsky.graph.follow","subject":"$did","createdAt":"2026-01-01T00:00:00Z"}}"""
                            }
                        val next = if (from + page.size < follows.size) ""","cursor":"${from + page.size}"""" else ""
                        respond("""{"records":[$records]$next}""", headers = json)
                    }

                    "appview.test/xrpc/${GetBlueskyMatches.NSID}" -> {
                        val asked = request.url.parameters.getAll("actors").orEmpty()
                        batches += asked
                        val profiles =
                            asked
                                .filter { it in users }
                                .joinToString(",") { """{"did":"$it","handle":"${it.substringAfterLast(':')}.test"}""" }
                        respond("""{"profiles":[$profiles]}""", headers = json)
                    }

                    else -> error("NotFound", HttpStatusCode.NotFound)
                }
            },
        )

    private suspend fun session(): TestSession = signedInTestSession(http, did = alice)

    private fun check(session: TestSession): OnboardingCheck =
        OnboardingCheck(session.db, session.clients, TestProfiles(session.clients).repository, BlueskyProfileReader(session.clients))

    @Test
    fun readsTheBlueskyProfile() = runTest {
        val profile = BlueskyProfileReader(session().clients).ownProfile()
        assertEquals("Alice", profile?.displayName)
        assertEquals("Rides bikes", profile?.description)
        assertEquals("bafkbsky", profile?.avatar?.ref?.link)
    }

    @Test
    fun opensForANewAthleteFromBluesky() = runTest {
        assertTrue(check(session()).shouldOpen())
    }

    @Test
    fun opensWhileTheAppProfileIsMissing() = runTest {
        appProfile = null
        assertTrue(check(session()).shouldOpen())
    }

    @Test
    fun staysClosedWithoutABlueskyProfile() = runTest {
        bskyProfile = null
        assertFalse(check(session()).shouldOpen())
    }

    @Test
    fun staysClosedOnceTheAppProfileHasAName() = runTest {
        appProfile = """{"${'$'}type":"${Nsid.ACTOR_PROFILE}","displayName":"Carol"}"""
        assertFalse(check(session()).shouldOpen())
    }

    @Test
    fun staysClosedWhenThePdsCantBeRead() = runTest {
        pdsDown = true
        assertFalse(check(session()).shouldOpen())
    }

    @Test
    fun staysClosedOnceDoneOnThisDevice() = runTest {
        val session = session()
        check(session).markDone()
        assertFalse(check(session).shouldOpen())
    }

    @Test
    fun suggestionsPageThroughTheFollowsInBatches() = runTest {
        follows = (1..120).map { "did:plc:f$it" } + "did:plc:f1" + alice.value
        users = setOf("did:plc:f2", "did:plc:f70", "did:plc:f120")
        val follows = BlueskyFollows(session().clients)

        val first = follows.suggestionsPage(null).page()
        assertEquals(listOf("did:plc:f2"), first.dids)
        assertEquals("50", first.next)

        val second = follows.suggestionsPage(first.next).page()
        assertEquals(listOf("did:plc:f70"), second.dids)

        val third = follows.suggestionsPage(second.next).page()
        assertEquals(listOf("did:plc:f120"), third.dids)
        assertEquals(null, third.next)

        // De-duplicated, Alice left out, 50 a batch.
        assertEquals(listOf(50, 50, 20), batches.map { it.size })
        assertEquals(120, batches.flatten().distinct().size)
        assertFalse(alice.value in batches.flatten())
    }

    @Test
    fun aBatchWithNoOneMovesOnToTheNext() = runTest {
        follows = (1..80).map { "did:plc:f$it" }
        users = setOf("did:plc:f75")
        val page = BlueskyFollows(session().clients).suggestionsPage(null).page()
        assertEquals(1, page.items.size)
        assertEquals(null, page.next)
        assertEquals(2, batches.size)
    }

    @Test
    fun readsAtMostTwoThousandFollows() = runTest {
        follows = (1..2_300).map { "did:plc:f$it" }
        val follows = BlueskyFollows(session().clients)
        var cursor: String? = null
        do {
            val page = follows.suggestionsPage(cursor).page()
            cursor = page.next
        } while (cursor != null)
        assertEquals(2_000, batches.flatten().size)
        assertEquals(20, listed.size)
    }

    @Test
    fun aFailedReadIsAFailure() = runTest {
        follows = listOf("did:plc:bob")
        pdsDown = true
        assertIs<Outcome.Error>(BlueskyFollows(session().clients).suggestionsPage(null))
    }

    @Test
    fun dismissingIsRememberedAndForgottenOnSignOut() = runTest {
        val session = session()
        val dismissal = BlueskySuggestionsDismissal(session.db, session.clients)
        assertFalse(dismissal.dismissed.first())
        dismissal.dismiss()
        assertTrue(dismissal.dismissed.first())
        BlueskySuggestionsCleanup(session.db).signedOut(alice)
        assertFalse(dismissal.dismissed.first())
    }

    /** Saving reuses the blob through `actor.profile` alone (ProfileRepositoryTest.reusedAvatarNamesTheSameBlobWithoutUploading). */
    @Test
    fun readingWritesNothing() = runTest {
        follows = listOf("did:plc:bob")
        users = setOf("did:plc:bob")
        val session = session()
        BlueskyProfileReader(session.clients).ownProfile()
        check(session).shouldOpen()
        BlueskyFollows(session.clients).suggestionsPage(null)
        assertEquals(emptyList(), pdsWrites)
    }

    private fun Outcome<Page<ProfileViewBasic, Unit>>.page(): Page<ProfileViewBasic, Unit> =
        assertIs<Outcome.Data<Page<ProfileViewBasic, Unit>>>(this).data

    private val Page<ProfileViewBasic, Unit>.dids
        get() = items.map { it.did.value }
}
