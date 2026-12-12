package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.api.AvatarUrls
import io.github.solcott.activitytracker.appview.api.LabelValues
import io.github.solcott.activitytracker.appview.api.listedProfiles
import io.github.solcott.activitytracker.appview.auth.ServiceAuthVerifier
import io.github.solcott.activitytracker.appview.db.DatabaseFactory
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.index.HandleLookup
import io.github.solcott.activitytracker.appview.index.Indexer
import io.github.solcott.activitytracker.appview.index.JetstreamEvent
import io.github.solcott.activitytracker.appview.labels.LabelStore
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.XrpcQuery
import io.github.solcott.activitytracker.lexicon.app.AthleteSpace
import io.github.solcott.activitytracker.lexicon.app.GetBlocks
import io.github.solcott.activitytracker.lexicon.app.GetFollowRequests
import io.github.solcott.activitytracker.lexicon.app.GetFollowers
import io.github.solcott.activitytracker.lexicon.app.GetFollows
import io.github.solcott.activitytracker.lexicon.app.GetMutes
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.SearchActors
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.jsonObject
import org.h2.jdbcx.JdbcDataSource
import org.jetbrains.exposed.v1.core.Transaction
import org.jetbrains.exposed.v1.core.statements.StatementContext
import org.jetbrains.exposed.v1.core.statements.StatementInterceptor
import org.jetbrains.exposed.v1.core.statements.api.PreparedStatementApi
import org.jetbrains.exposed.v1.jdbc.Database

/**
 * What a listed account carries (graph/people-lists): its sports everywhere, the caller's relationship to it, and its newest activity the
 * caller may see, with the start only at the activity's Start time tier, and never on block or mute lists.
 */
class PeopleListsTest {
    private val service = "did:web:localhost%3A8081"
    private val alice = "did:plc:alice"
    private val bob = "did:plc:bob"
    private val carol = "did:plc:carol"
    private val dave = "did:plc:dave"
    private val keys = listOf(alice, bob, carol, dave).associateWith { TestAccountKey() }

    private val db: Database =
        JdbcDataSource().run {
            setURL("jdbc:h2:mem:${UUID.randomUUID()};MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
            DatabaseFactory.migrate(this)
            Database.connect(this)
        }
    private val indexer = Indexer(db, HandleLookup { did -> did.value.substringAfterLast(':') + ".test" }).checkingNewHandles()
    private val config = AppViewConfig.fromEnv(emptyMap())
    private val verifier = ServiceAuthVerifier(service, keys = { keys[it.value]?.multibase })

    private fun commit(did: String, collection: String, rkey: String, record: String) = runBlocking {
        indexer.handle(
            JetstreamEvent.Commit(
                did = did,
                time = "2026-11-30T12:00:00.000000Z",
                operation = "create",
                collection = collection,
                rkey = rkey,
                record = AtJson.parseToJsonElement(record).jsonObject,
                cid = "bafy$rkey",
            ),
        )
    }

    private fun space(did: String, tier: String) = SpaceUri.of(Did(did), Nsid.SPACE_ATHLETE, tier)

    private fun spaceWrite(did: String, tier: String, collection: String, rkey: String, json: String) = runBlocking {
        indexer.spaceWrite(space(did, tier), collection, rkey, "bafy$tier$rkey", AtJson.parseToJsonElement(json).jsonObject)
    }

    private fun profile(did: String, sports: String = """["ride","run"]""") =
        commit(did, Nsid.ACTOR_PROFILE, "self", """{"displayName":"${did.last()}","sports":$sports}""")

    private fun follow(author: String, subject: String) =
        commit(
            author,
            Nsid.GRAPH_FOLLOW,
            "3kf${author.last()}${subject.last()}",
            """{"subject":"$subject","createdAt":"2026-11-01T09:00:00Z"}""",
        )

    private fun block(author: String, subject: String) =
        spaceWrite(
            author,
            AthleteSpace.INTERACTIONS,
            Nsid.GRAPH_BLOCK,
            subject,
            """{"subject":"$subject","createdAt":"2026-11-01T09:00:00Z"}""",
        )

    private fun mute(author: String, subject: String) =
        spaceWrite(
            author,
            AthleteSpace.INTERACTIONS,
            Nsid.GRAPH_MUTE,
            subject,
            """{"subject":"$subject","createdAt":"2026-11-01T09:00:00Z"}""",
        )

    /** [did]'s activity at [tier], started at [start] (whole: `utcOffset` 0). */
    private fun activity(did: String, rkey: String, tier: String, start: String, distance: Int = 42_000) {
        val json = """{"sport":"ride","startedAt":"$start","elapsedTime":3600,"distance":$distance,"utcOffset":0,"createdAt":"$start"}"""
        if (tier == Visibility.PUBLIC) commit(did, Nsid.FEED_ACTIVITY, rkey, json)
        else spaceWrite(did, tier, Nsid.FEED_ACTIVITY, rkey, json)
    }

    private fun uri(did: String, rkey: String) = "at://$did/${Nsid.FEED_ACTIVITY}/$rkey"

    private suspend fun <P, O> HttpClient.query(method: XrpcQuery<P, O>, viewer: String?, query: String = ""): O {
        val response =
            get("/xrpc/${method.nsid}$query") {
                viewer?.let { header(HttpHeaders.Authorization, "Bearer ${keys.getValue(it).serviceJwt(it, service, method.nsid)}") }
            }
        assertEquals(HttpStatusCode.OK, response.status, response.bodyAsText())
        return AtJson.decodeFromString(method.output, response.bodyAsText())
    }

    private suspend fun HttpClient.searched(viewer: String, q: String): ProfileViewBasic =
        query(SearchActors.method, viewer, "?q=$q").actors.single()

    private fun ApplicationTestBuilder.start(labeler: String? = null) {
        val labelled = labeler?.let { config.copy(labeler = AppViewConfig.Labeler(it, "http://labeler.test")) } ?: config
        application { appView(labelled, db, verifier) }
        listOf(alice, bob, carol, dave).forEach { profile(it) }
    }

    @Test
    fun aPublicActivityIsServedWithItsStart() = testApplication {
        start()
        activity(bob, "3kold", Visibility.PUBLIC, "2026-11-20T08:00:00Z")
        activity(bob, "3knew", Visibility.PUBLIC, "2026-11-29T08:00:00Z", distance = 30_000)

        val latest = assertNotNull(client.searched(alice, "bob").latestActivity)
        assertEquals(uri(bob, "3knew"), latest.uri.value)
        assertEquals("ride", latest.sport)
        assertEquals(30_000L, latest.distance)
        assertEquals(Instant.parse("2026-11-29T08:00:00Z"), latest.startedAt)
    }

    @Test
    fun eachTierIsServedOnlyToWhomItAdmits() = testApplication {
        start()
        // Alice follows Bob; Carol follows Bob and Bob follows her back; Dave is a stranger.
        follow(alice, bob)
        follow(carol, bob)
        follow(bob, carol)
        activity(bob, "3kpub", Visibility.PUBLIC, "2026-11-20T08:00:00Z")
        activity(bob, "3kfol", Visibility.FOLLOWERS, "2026-11-21T08:00:00Z")
        activity(bob, "3kmut", Visibility.MUTUALS, "2026-11-22T08:00:00Z")
        activity(bob, "3kself", Visibility.SELF, "2026-11-23T08:00:00Z")

        assertEquals(uri(bob, "3kpub"), client.searched(dave, "bob").latestActivity?.uri?.value)
        assertEquals(uri(bob, "3kfol"), client.searched(alice, "bob").latestActivity?.uri?.value)
        assertEquals(uri(bob, "3kmut"), client.searched(carol, "bob").latestActivity?.uri?.value)
    }

    @Test
    fun aNarrowerStartTimeIsLeftOut() = testApplication {
        start()
        follow(alice, bob)
        // Public ride whose Start time is Only me: the record holds the day, the self details the exact start.
        activity(bob, "3kride", Visibility.PUBLIC, "2026-11-29T00:00:00Z")
        spaceWrite(
            bob,
            Visibility.SELF,
            Nsid.FEED_ACTIVITY_DETAILS,
            "3kride",
            """{"activity":"${uri(bob, "3kride")}","startedAt":"2026-11-29T06:12:00Z","createdAt":"2026-11-29T08:00:00Z"}""",
        )

        val shown = assertNotNull(client.searched(alice, "bob").latestActivity)
        assertEquals("ride", shown.sport)
        assertEquals(42_000L, shown.distance)
        assertNull(shown.startedAt)
    }

    @Test
    fun aStartTimeAtAnAdmittedTierIsServedExactly() = testApplication {
        start()
        follow(alice, bob)
        activity(bob, "3kride", Visibility.PUBLIC, "2026-11-29T00:00:00Z")
        spaceWrite(
            bob,
            Visibility.FOLLOWERS,
            Nsid.FEED_ACTIVITY_DETAILS,
            "3kride",
            """{"activity":"${uri(bob, "3kride")}","startedAt":"2026-11-29T06:12:00Z","createdAt":"2026-11-29T08:00:00Z"}""",
        )

        assertEquals(Instant.parse("2026-11-29T06:12:00Z"), client.searched(alice, "bob").latestActivity?.startedAt)
        assertNull(client.searched(dave, "bob").latestActivity?.startedAt)
    }

    @Test
    fun anActivityHiddenByALabelIsNotTheLatest() = testApplication {
        start(labeler = "did:plc:labeler")
        activity(bob, "3kold", Visibility.PUBLIC, "2026-11-20T08:00:00Z")
        activity(bob, "3knew", Visibility.PUBLIC, "2026-11-29T08:00:00Z")
        runBlocking {
            LabelStore(db, "did:plc:labeler", null)
                .apply("did:plc:labeler", 1, listOf(testLabel("did:plc:labeler", uri(bob, "3knew"), LabelValues.HIDE)))
        }

        // As a feed leaves it out, so does the list: the newest activity a feed would show is the older one.
        assertEquals(uri(bob, "3kold"), client.searched(alice, "bob").latestActivity?.uri?.value)
    }

    @Test
    fun nothingVisibleIsNoLatestActivity() = testApplication {
        start()
        activity(bob, "3kfol", Visibility.FOLLOWERS, "2026-11-21T08:00:00Z")
        assertNull(client.searched(alice, "bob").latestActivity)
    }

    @Test
    fun aBlockedAccountShowsNoActivityOnTheBlockList() = testApplication {
        start()
        activity(bob, "3kpub", Visibility.PUBLIC, "2026-11-20T08:00:00Z")
        activity(carol, "3kpub", Visibility.PUBLIC, "2026-11-20T08:00:00Z")
        block(alice, bob)
        mute(alice, carol)

        val blocked = client.query(GetBlocks.method, alice).blocks.single().actor
        assertNull(blocked.latestActivity)
        assertEquals(listOf("ride", "run"), blocked.sports)
        assertNotNull(blocked.viewer?.blocking)
        val muted = client.query(GetMutes.method, alice).mutes.single()
        assertNull(muted.latestActivity)
        assertNotNull(muted.viewer?.muting)
    }

    @Test
    fun relationshipIsServedInFollowLists() = testApplication {
        start()
        // Alice and Bob follow each other; Carol's followers are Bob and Dave; Alice follows Dave, who doesn't follow back.
        follow(alice, bob)
        follow(bob, alice)
        follow(bob, carol)
        follow(dave, carol)
        follow(alice, dave)
        follow(alice, carol)

        val followers = client.query(GetFollowers.method, alice, "?actor=$carol").followers.associateBy { it.did.value }
        val bobRow = followers.getValue(bob)
        assertNotNull(bobRow.viewer?.following)
        assertNotNull(bobRow.viewer?.followedBy)
        val daveRow = followers.getValue(dave)
        assertNotNull(daveRow.viewer?.following)
        assertNull(daveRow.viewer?.followedBy)

        val following = client.query(GetFollows.method, alice, "?actor=$alice").follows
        assertTrue(following.all { it.sports == listOf("ride", "run") })
    }

    @Test
    fun theViewersOwnRowHasNoRelationship() = testApplication {
        start()
        follow(alice, carol)
        follow(bob, carol)
        val own = client.query(GetFollowers.method, alice, "?actor=$carol").followers.single { it.did.value == alice }
        assertNull(own.viewer)
    }

    @Test
    fun aPendingFollowIsRequested() = testApplication {
        start()
        commit(dave, Nsid.ACTOR_PROFILE, "self", """{"displayName":"d","followPolicy":"approve"}""")
        follow(alice, dave)
        assertEquals(true, client.searched(alice, "dave").viewer?.followRequested)
        // Dave sees Alice among his requests, with her relationship to him.
        val request = client.query(GetFollowRequests.method, dave).requests.single()
        assertNull(request.viewer?.followedBy)
    }

    @Test
    fun signedOutCallersGetSportsAlone() = testApplication {
        start()
        follow(bob, carol)
        activity(bob, "3kpub", Visibility.PUBLIC, "2026-11-20T08:00:00Z")
        val row = client.query(GetFollowers.method, null, "?actor=$carol").followers.single()
        assertEquals(listOf("ride", "run"), row.sports)
        assertNull(row.viewer)
        assertNull(row.latestActivity)
    }

    @Test
    fun queriesPerPageDoNotGrowWithThePage() {
        val dids = (0 until 12).map { "did:plc:p$it" }
        (dids + alice).forEach { profile(it) }
        dids.forEachIndexed { i, did ->
            activity(did, "3kr$i", Visibility.PUBLIC, "2026-11-2${i % 9}T08:00:00Z")
            follow(alice, did)
        }
        fun statements(page: List<String>): Int = runBlocking {
            db.tx {
                var count = 0
                registerInterceptor(
                    object : StatementInterceptor {
                        override fun beforeExecution(transaction: Transaction, context: StatementContext) {
                            count++
                        }

                        override fun afterExecution(
                            transaction: Transaction,
                            contexts: List<StatementContext>,
                            executedStatement: PreparedStatementApi,
                        ) = Unit
                    },
                )
                listedProfiles(page, Did(alice), AvatarUrls("http://localhost"))
                count
            }
        }
        // The first read also loads the reserved names, which the process then keeps (identity/reserved-names).
        statements(dids.take(1))
        assertEquals(statements(dids.take(2)), statements(dids))
    }
}
