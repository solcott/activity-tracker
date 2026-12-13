package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.auth.ServiceAuthVerifier
import io.github.solcott.activitytracker.appview.db.Actors
import io.github.solcott.activitytracker.appview.db.DatabaseFactory
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.index.Indexer
import io.github.solcott.activitytracker.appview.index.JetstreamEvent
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.XrpcQuery
import io.github.solcott.activitytracker.lexicon.app.AthleteSpace
import io.github.solcott.activitytracker.lexicon.app.GetActivity
import io.github.solcott.activitytracker.lexicon.app.GetAuthorActivities
import io.github.solcott.activitytracker.lexicon.app.GetComments
import io.github.solcott.activitytracker.lexicon.app.GetLikes
import io.github.solcott.activitytracker.lexicon.app.GetProfile
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.encodeURLParameter
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.jsonObject
import org.h2.jdbcx.JdbcDataSource
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.selectAll

/**
 * What a viewer who isn't signed in is served (feed/signed-out-pages) and the athlete's opt-out from it (profile/signed-out-visibility):
 * their profile's `hideWhenSignedOut` and Bluesky's `!no-unauthenticated` self-label, honoured by every query without a viewer and by no
 * query with one.
 */
class SignedOutVisibilityTest {
    private val service = "did:web:localhost%3A8081"
    private val alice = "did:plc:alice"
    private val bob = "did:plc:bob"
    private val cleo = "did:plc:cleo"
    private val dan = "did:plc:dan"
    private val keys = listOf(alice, bob, cleo, dan).associateWith { TestAccountKey() }

    private val db: Database =
        JdbcDataSource().run {
            setURL("jdbc:h2:mem:${UUID.randomUUID()};MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
            DatabaseFactory.migrate(this)
            Database.connect(this)
        }
    private val indexer = Indexer(db, handles = { did -> did.value.substringAfterLast(':') + ".test" })
    private val verifier = ServiceAuthVerifier(service, keys = { keys[it.value]?.multibase })

    private fun commit(did: String, collection: String, rkey: String, record: String?) = runBlocking {
        indexer.handle(
            JetstreamEvent.Commit(
                did = did,
                time = "2026-10-14T12:00:00.000000Z",
                operation = if (record == null) "delete" else "create",
                collection = collection,
                rkey = rkey,
                record = record?.let { AtJson.parseToJsonElement(it).jsonObject },
                cid = "bafy$rkey",
            ),
        )
    }

    private fun profile(did: String, hidden: Boolean? = null) =
        commit(
            did,
            Nsid.ACTOR_PROFILE,
            "self",
            """{"displayName":"${did.last()}"${hidden?.let { ""","hideWhenSignedOut":$it""" }.orEmpty()}}""",
        )

    private fun bskyProfile(did: String, labels: List<String>?) =
        commit(
            did,
            Nsid.BSKY_ACTOR_PROFILE,
            "self",
            labels?.let { values ->
                """{"${'$'}type":"${Nsid.BSKY_ACTOR_PROFILE}","displayName":"x",""" +
                    """"labels":{"${'$'}type":"com.atproto.label.defs#selfLabels",""" +
                    """"values":[${values.joinToString(",") { """{"val":"$it"}""" }}]}}"""
            },
        )

    private fun activity(rkey: String = "3kride") =
        commit(
            alice,
            Nsid.FEED_ACTIVITY,
            rkey,
            """{"sport":"ride","startedAt":"2026-10-01T07:00:00Z","elapsedTime":1800,"createdAt":"2026-10-01T07:31:00Z"}""",
        )

    private fun uri(rkey: String = "3kride") = "at://$alice/${Nsid.FEED_ACTIVITY}/$rkey"

    private fun like(giver: String) =
        commit(
            giver,
            Nsid.FEED_LIKE,
            "3kl${giver.last()}",
            """{"subject":{"uri":"${uri()}","cid":"bafy3kride"},"createdAt":"2026-10-01T09:00:00Z"}""",
        )

    /** [author] comments on alice's ride: in their repo for everyone, or in their interactions space for [audience]. */
    private fun comment(author: String, audience: String? = null) {
        val rkey = "3kc${author.last()}"
        val json =
            """{"subject":{"uri":"${uri()}","cid":"bafy3kride"},"text":"Nice","createdAt":"2026-10-01T09:00:00Z"""" +
                audience?.let { ""","audience":"$it"""" }.orEmpty() +
                "}"
        if (audience == null) commit(author, Nsid.FEED_COMMENT, rkey, json)
        else
            runBlocking {
                val interactions = SpaceUri.of(Did(author), Nsid.SPACE_ATHLETE, AthleteSpace.INTERACTIONS)
                indexer.spaceWrite(interactions, Nsid.FEED_COMMENT, rkey, "bafy$rkey", AtJson.parseToJsonElement(json).jsonObject)
            }
    }

    private fun flags(did: String): Pair<Boolean, Boolean>? = runBlocking {
        db.tx {
            Actors.selectAll()
                .where { Actors.did eq did }
                .singleOrNull()
                ?.let { it[Actors.signedOutHidden] to it[Actors.bskyNoUnauthenticated] }
        }
    }

    private suspend fun HttpClient.raw(nsid: String, viewer: String?, query: String): HttpResponse =
        get("/xrpc/$nsid$query") {
            viewer?.let { header(HttpHeaders.Authorization, "Bearer ${keys.getValue(it).serviceJwt(it, service, nsid)}") }
        }

    private suspend fun <P, O> HttpClient.query(method: XrpcQuery<P, O>, viewer: String?, query: String): O {
        val response = raw(method.nsid, viewer, query)
        assertEquals(HttpStatusCode.OK, response.status, response.bodyAsText())
        return AtJson.decodeFromString(method.output, response.bodyAsText())
    }

    private suspend fun HttpClient.activityStatus(viewer: String?) =
        raw(GetActivity.method.nsid, viewer, "?uri=${uri().encodeURLParameter()}").status

    private suspend fun HttpClient.ride(viewer: String?) = query(GetActivity.method, viewer, "?uri=${uri().encodeURLParameter()}").activity

    /** The commenters [viewer] is shown on alice's ride, after checking the ride's count matches them. */
    private suspend fun HttpClient.commenters(viewer: String?): List<String> {
        val comments = query(GetComments.method, viewer, "?uri=${uri().encodeURLParameter()}&limit=100").comments
        assertEquals(ride(viewer).commentCount, comments.size.toLong(), "the count matches the list")
        return comments.map { it.author.did.value }.sorted()
    }

    private suspend fun HttpClient.likers(viewer: String?) =
        query(GetLikes.method, viewer, "?uri=${uri().encodeURLParameter()}").likes.map { it.did.value }.sorted()

    private fun ApplicationTestBuilder.start() {
        application { appView(AppViewConfig.fromEnv(emptyMap()), db, verifier) }
    }

    // ---------------------------------------------------------------- Indexing

    @Test
    fun theProfilesFieldIsIndexedAndCleared() {
        profile(alice)
        assertEquals(false to false, flags(alice), "absent means shown")
        profile(alice, hidden = true)
        assertEquals(true to false, flags(alice))
        profile(alice, hidden = false)
        assertEquals(false to false, flags(alice))
        profile(alice, hidden = true)
        commit(alice, Nsid.ACTOR_PROFILE, "self", null)
        assertEquals(false to false, flags(alice), "a deleted profile hides nothing")
    }

    @Test
    fun blueskysLabelIsIndexedForAthletesOnly() {
        bskyProfile(dan, listOf("!no-unauthenticated"))
        assertNull(flags(dan), "not an athlete: nothing kept, and no account made")

        profile(alice)
        bskyProfile(alice, listOf("!no-unauthenticated", "porn"))
        assertEquals(false to true, flags(alice), "set")
        bskyProfile(alice, listOf("porn"))
        assertEquals(false to false, flags(alice), "cleared by a profile without it")
        bskyProfile(alice, listOf("!no-unauthenticated"))
        bskyProfile(alice, null)
        assertEquals(false to false, flags(alice), "cleared by the profile's delete")
    }

    @Test
    fun aMalformedLabelIsNoLabel() {
        profile(alice)
        commit(alice, Nsid.BSKY_ACTOR_PROFILE, "self", """{"labels":["!no-unauthenticated"]}""")
        assertEquals(false to false, flags(alice))
        commit(alice, Nsid.BSKY_ACTOR_PROFILE, "other", """{"labels":{"values":[{"val":"!no-unauthenticated"}]}}""")
        assertEquals(false to false, flags(alice), "only the profile at self counts")
    }

    // ---------------------------------------------------------------- Queries without a viewer

    @Test
    fun aPublicRideIsServedSignedOutUntilItsAthleteOptsOut() = testApplication {
        start()
        profile(alice)
        activity()
        assertEquals(HttpStatusCode.OK, client.activityStatus(null))
        assertEquals(listOf("3kride"), client.query(GetAuthorActivities.method, null, "?actor=$alice").activities.map { it.uri.rkey })

        profile(alice, hidden = true)
        assertEquals(HttpStatusCode.BadRequest, client.activityStatus(null))
        assertTrue(""""error":"NotFound"""" in client.raw(GetActivity.method.nsid, null, "?uri=${uri().encodeURLParameter()}").bodyAsText())
        assertEquals(HttpStatusCode.BadRequest, client.raw(GetAuthorActivities.method.nsid, null, "?actor=$alice").status)
        assertEquals(HttpStatusCode.BadRequest, client.raw(GetProfile.method.nsid, null, "?actor=$alice").status)

        // Signed in, nothing changes.
        assertEquals(HttpStatusCode.OK, client.activityStatus(bob))
        assertEquals(listOf("3kride"), client.query(GetAuthorActivities.method, bob, "?actor=$alice").activities.map { it.uri.rkey })
        assertEquals(alice, client.query(GetProfile.method, bob, "?actor=$alice").did.value)
    }

    @Test
    fun blueskysLabelHidesTheAthleteWhateverTheSwitchSays() = testApplication {
        start()
        profile(alice, hidden = false)
        activity()
        bskyProfile(alice, listOf("!no-unauthenticated"))
        assertEquals(HttpStatusCode.BadRequest, client.activityStatus(null))
        assertEquals(HttpStatusCode.OK, client.activityStatus(bob))
        bskyProfile(alice, null)
        assertEquals(HttpStatusCode.OK, client.activityStatus(null))
    }

    @Test
    fun anOptedOutCommenterIsLeftOutAndNotCounted() = testApplication {
        start()
        listOf(alice, bob, dan).forEach { profile(it) }
        activity()
        comment(bob)
        comment(dan)
        profile(dan, hidden = true)
        assertEquals(listOf(bob), client.commenters(null))
        assertEquals(listOf(bob, dan), client.commenters(cleo), "signed in, dan's comment shows")
    }

    @Test
    fun signedOutOnlyCommentsWrittenForEveryoneShow() = testApplication {
        start()
        listOf(alice, bob, cleo).forEach { profile(it) }
        commit(cleo, Nsid.GRAPH_FOLLOW, "3kfca", """{"subject":"$alice","createdAt":"2026-10-01T09:00:00Z"}""")
        activity()
        comment(bob)
        comment(cleo, audience = Visibility.FOLLOWERS)
        assertEquals(listOf(bob), client.commenters(null))
        assertEquals(1, client.ride(null).commentCount)
        assertEquals(listOf(bob, cleo), client.commenters(cleo), "cleo follows alice, so sees her own Followers comment")
    }

    @Test
    fun anOptedOutLikerIsLeftOutOfTheListSignedOut() = testApplication {
        start()
        listOf(alice, bob, dan).forEach { profile(it) }
        activity()
        like(bob)
        like(dan)
        profile(dan, hidden = true)
        assertEquals(listOf(bob), client.likers(null))
        assertEquals(listOf(bob, dan), client.likers(cleo))
    }

    // ---------------------------------------------------------------- The athlete's own label state

    @Test
    fun theLabelIsServedToTheAthleteAlone() = testApplication {
        start()
        profile(alice)
        profile(bob)
        bskyProfile(alice, listOf("!no-unauthenticated"))
        assertEquals(true, client.query(GetProfile.method, alice, "?actor=$alice").signedOutLabel)
        assertNull(client.query(GetProfile.method, bob, "?actor=$alice").signedOutLabel)
        bskyProfile(alice, null)
        assertNull(client.query(GetProfile.method, alice, "?actor=$alice").signedOutLabel)
    }
}
