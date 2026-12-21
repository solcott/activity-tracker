package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.auth.ServiceAuthVerifier
import io.github.solcott.activitytracker.appview.db.DatabaseFactory
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.index.HandleLookup
import io.github.solcott.activitytracker.appview.index.Indexer
import io.github.solcott.activitytracker.appview.index.JetstreamEvent
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.AthleteSpace
import io.github.solcott.activitytracker.lexicon.app.GetBlueskyMatches
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.jsonObject
import org.h2.jdbcx.JdbcDataSource
import org.jetbrains.exposed.v1.jdbc.Database

/**
 * `graph.getBlueskyMatches` (graph/bluesky-suggestions): which of a batch of the caller's Bluesky follows use the app, in the order asked,
 * less the caller, whom they follow or asked to follow, blocks either way, mutes and accounts not served.
 */
class BlueskyMatchesTest {
    private val service = "did:web:localhost%3A8081"
    private val alice = "did:plc:alice"
    private val bob = "did:plc:bob"
    private val carol = "did:plc:carol"
    private val dave = "did:plc:dave"
    private val erin = "did:plc:erin"
    private val frank = "did:plc:frank"
    private val gina = "did:plc:gina"
    private val hank = "did:plc:hank"
    private val ivy = "did:plc:ivy"
    private val jack = "did:plc:jack"
    private val keys = listOf(alice).associateWith { TestAccountKey() }

    private val db: Database =
        JdbcDataSource().run {
            setURL("jdbc:h2:mem:${UUID.randomUUID()};MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
            DatabaseFactory.migrate(this)
            Database.connect(this)
        }
    private val indexer = Indexer(db, HandleLookup { did -> did.value.substringAfterLast(':') + ".test" })
    private val config = AppViewConfig.fromEnv(emptyMap())
    private val verifier = ServiceAuthVerifier(service, keys = { keys[it.value]?.multibase })

    private fun commit(did: String, collection: String, rkey: String, record: String) = runBlocking {
        indexer.handle(
            JetstreamEvent.Commit(
                did = did,
                time = "2026-12-01T12:00:00.000000Z",
                operation = "create",
                collection = collection,
                rkey = rkey,
                record = AtJson.parseToJsonElement(record).jsonObject,
                cid = "bafy$rkey",
            ),
        )
    }

    private fun interaction(author: String, collection: String, subject: String) = runBlocking {
        indexer.spaceWrite(
            SpaceUri.of(Did(author), Nsid.SPACE_ATHLETE, AthleteSpace.INTERACTIONS),
            collection,
            subject,
            "bafy${author.last()}$subject",
            AtJson.parseToJsonElement("""{"subject":"$subject","createdAt":"2026-11-01T09:00:00Z"}""").jsonObject,
        )
    }

    private fun profile(did: String, policy: String? = null) =
        commit(
            did,
            Nsid.ACTOR_PROFILE,
            "self",
            """{"displayName":"${did.substringAfterLast(':')}"${policy?.let { ""","followPolicy":"$it"""" }.orEmpty()}}""",
        )

    private fun follow(author: String, subject: String) =
        commit(
            author,
            Nsid.GRAPH_FOLLOW,
            "3kf${author.substringAfterLast(':')}${subject.substringAfterLast(':')}",
            """{"subject":"$subject","createdAt":"2026-11-01T09:00:00Z"}""",
        )

    private fun ApplicationTestBuilder.start() {
        application { appView(config, db, verifier) }
        listOf(alice, bob, dave, erin, frank, gina, ivy, jack).forEach { profile(it) }
        profile(hank, policy = "approve")
    }

    private suspend fun HttpClient.raw(viewer: String?, actors: List<String>): HttpResponse =
        get("/xrpc/${GetBlueskyMatches.method.nsid}?" + actors.joinToString("&") { "actors=$it" }) {
            viewer?.let {
                header(HttpHeaders.Authorization, "Bearer ${keys.getValue(it).serviceJwt(it, service, GetBlueskyMatches.method.nsid)}")
            }
        }

    private suspend fun HttpClient.matches(viewer: String, actors: List<String>): List<String> {
        val response = raw(viewer, actors)
        assertEquals(HttpStatusCode.OK, response.status, response.bodyAsText())
        return AtJson.decodeFromString(GetBlueskyMatches.method.output, response.bodyAsText()).profiles.map { it.did.value }
    }

    @Test
    fun aMixedBatchListsOnlyThoseToSuggest() = testApplication {
        start()
        // Carol has no app profile, only a record that makes her an actor.
        follow(carol, bob)
        follow(alice, dave)
        // Hank approves followers: Alice's follow is only a request.
        follow(alice, hank)
        interaction(erin, Nsid.GRAPH_BLOCK, alice)
        interaction(alice, Nsid.GRAPH_BLOCK, gina)
        interaction(alice, Nsid.GRAPH_MUTE, frank)
        commit(jack, Nsid.BSKY_GRAPH_BLOCK, "3kbsky", """{"subject":"$alice","createdAt":"2026-11-01T09:00:00Z"}""")

        val asked = listOf(ivy, carol, dave, erin, frank, gina, hank, alice, jack, bob, "did:plc:stranger")
        assertEquals(listOf(ivy, bob), client.matches(alice, asked))
    }

    @Test
    fun aTakenDownAccountIsLeftOut() = testApplication {
        start()
        runBlocking {
            indexer.handle(
                JetstreamEvent.Account(bob, "2026-12-01T12:00:00.000000Z", account = JetstreamEvent.Account.Body(bob, false, "takendown")),
            )
        }
        assertEquals(listOf(ivy), client.matches(alice, listOf(bob, ivy)))
    }

    @Test
    fun theOrderAskedIsKept() = testApplication {
        start()
        assertEquals(listOf(jack, bob, ivy, dave), client.matches(alice, listOf(jack, bob, ivy, dave)))
        assertEquals(listOf(dave, ivy, bob, jack), client.matches(alice, listOf(dave, ivy, bob, jack)))
    }

    @Test
    fun moreThanFiftyIsRefused() = testApplication {
        start()
        val response = client.raw(alice, (1..51).map { "did:plc:x$it" })
        assertEquals(HttpStatusCode.BadRequest, response.status)
        assertTrue("InvalidRequest" in response.bodyAsText())
    }

    @Test
    fun signedOutIsRefused() = testApplication {
        start()
        assertEquals(HttpStatusCode.Unauthorized, client.raw(null, listOf(bob)).status)
    }

    @Test
    fun nothingIsStored() = testApplication {
        start()
        val before = rowCounts()
        client.matches(alice, listOf(bob, ivy, "did:plc:stranger"))
        assertEquals(before, rowCounts())
    }

    /** Each table's row count, to show a call stored nothing anywhere. */
    private fun rowCounts(): Map<String, Long> = runBlocking {
        db.tx {
            val tables = mutableListOf<String>()
            exec("SELECT TABLE_NAME FROM INFORMATION_SCHEMA.TABLES WHERE TABLE_SCHEMA = 'PUBLIC'") { rs ->
                while (rs.next()) tables += rs.getString(1)
            }
            tables.associateWith { table ->
                exec("SELECT COUNT(*) FROM \"$table\"") { rs ->
                    rs.next()
                    rs.getLong(1)
                } ?: 0L
            }
        }
    }
}
