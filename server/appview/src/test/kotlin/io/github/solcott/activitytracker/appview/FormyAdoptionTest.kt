package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.auth.ServiceAuthVerifier
import io.github.solcott.activitytracker.appview.db.DatabaseFactory
import io.github.solcott.activitytracker.appview.db.FormyCoreDeletes
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.index.Indexer
import io.github.solcott.activitytracker.appview.index.JetstreamEvent
import io.github.solcott.activitytracker.appview.net.FormyClients
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.GetActivity
import io.github.solcott.activitytracker.lexicon.app.GetSharedCoreDeletes
import io.github.solcott.activitytracker.lexicon.app.SharedCore
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.encodeURLParameter
import io.ktor.http.headersOf
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.jsonObject
import org.h2.jdbcx.JdbcDataSource
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.selectAll

/**
 * Following other apps' deletes and naming their copies (feed/formy-adoption): a tombstone for each real delete of another app's shared
 * record at an rkey holding one of the athlete's activities, listed only to them, and `viewer.sharedCore` on their own activity's view.
 */
class FormyAdoptionTest {
    private val service = "did:web:localhost%3A8081"
    private val alice = "did:plc:alice"
    private val bob = "did:plc:bob"
    private val keys = listOf(alice, bob).associateWith { TestAccountKey() }
    private val kimbia = "https://kimbia.example/oauth/client-metadata.json"
    private val config = AppViewConfig.fromEnv(mapOf("APPVIEW_PUBLIC_URL" to "https://appview.example"))
    private val ours = AppViewConfig.clientMetadataUrl(config.publicUrl)
    private val clock = MutableClock(Instant.parse("2026-11-01T12:00:00Z"))

    private val db: Database =
        JdbcDataSource().run {
            setURL("jdbc:h2:mem:${UUID.randomUUID()};MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
            DatabaseFactory.migrate(this)
            Database.connect(this)
        }
    private val indexer =
        Indexer(
                db,
                handles = { did -> did.value.substringAfterLast(':') + ".test" },
                clock = clock,
                formyForeignClient = config::isForeignClient,
            )
            .checkingNewHandles()
    private val verifier = ServiceAuthVerifier(service, keys = { keys[it.value]?.multibase })
    private val formyClients =
        FormyClients(
            HttpClient(
                MockEngine {
                    respond(
                        """{"client_id":"$kimbia","client_name":"Kimbia","client_uri":"https://kimbia.example"}""",
                        HttpStatusCode.OK,
                        headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                },
            ),
        )

    private fun ApplicationTestBuilder.app() {
        application { appView(config, db, verifier, formyClients = formyClients, clock = clock) }
    }

    private fun commit(did: String, collection: String, rkey: String, record: String?) = runBlocking {
        indexer.handle(
            JetstreamEvent.Commit(
                did = did,
                time = "2026-10-21T12:00:00.000000Z",
                operation = if (record == null) "delete" else "create",
                collection = collection,
                rkey = rkey,
                record = record?.let { AtJson.parseToJsonElement(it).jsonObject },
                cid = "bafy$rkey",
            ),
        )
    }

    private fun profile(did: String) = commit(did, Nsid.ACTOR_PROFILE, "self", """{"displayName":"${did.last()}"}""")

    /** [author]'s shared run at [rkey], written by [client] (none when null). */
    private fun shared(author: String, rkey: String, client: String? = kimbia) {
        val writer = client?.let { ""","createdWith":{"clientId":"$it"}""" }.orEmpty()
        commit(
            author,
            Nsid.FORMY_ACTIVITY,
            rkey,
            """{"sport":"run","startedAt":"2026-10-02T07:00:00Z","createdAt":"2026-10-02T08:00:00Z","elapsedTime":1800$writer}""",
        )
    }

    private fun own(author: String, rkey: String) =
        commit(
            author,
            Nsid.FEED_ACTIVITY,
            rkey,
            """{"sport":"run","startedAt":"2026-10-02T07:00:00Z","elapsedTime":1800,"createdAt":"2026-10-02T07:31:00Z"}""",
        )

    private fun delete(author: String, collection: String, rkey: String) = commit(author, collection, rkey, null)

    private fun tombstones(): List<Pair<String, String>> = runBlocking {
        db.tx {
            FormyCoreDeletes.selectAll()
                .map { it[FormyCoreDeletes.authorDid] to it[FormyCoreDeletes.rkey] }
                .sortedWith(compareBy({ it.first }, { it.second }))
        }
    }

    private suspend fun HttpClient.raw(nsid: String, viewer: String?, query: String = ""): HttpResponse =
        get("/xrpc/$nsid$query") {
            viewer?.let { header(HttpHeaders.Authorization, "Bearer ${keys.getValue(it).serviceJwt(it, service, nsid)}") }
        }

    private suspend fun HttpClient.deletesOf(viewer: String): List<String> {
        val response = raw(GetSharedCoreDeletes.method.nsid, viewer)
        assertEquals(HttpStatusCode.OK, response.status, response.bodyAsText())
        return AtJson.decodeFromString(GetSharedCoreDeletes.method.output, response.bodyAsText()).deletes.map { it.rkey }
    }

    private suspend fun HttpClient.coreOf(rkey: String, author: String, viewer: String?): SharedCore? {
        val uri = "at://$author/${Nsid.FEED_ACTIVITY}/$rkey".encodeURLParameter()
        val response = raw(GetActivity.method.nsid, viewer, "?uri=$uri")
        assertEquals(HttpStatusCode.OK, response.status, response.bodyAsText())
        return AtJson.decodeFromString(GetActivity.method.output, response.bodyAsText()).activity.viewer?.sharedCore
    }

    @Test
    fun anotherAppsDeleteAtAnRkeyHoldingOurActivityLeavesATombstone() {
        profile(alice)
        own(alice, "3kbrought")
        shared(alice, "3kbrought")
        delete(alice, Nsid.FORMY_ACTIVITY, "3kbrought")
        assertEquals(listOf(alice to "3kbrought"), tombstones())
    }

    @Test
    fun noTombstoneWithoutAnActivityOfOursAtTheRkey() {
        profile(alice)
        shared(alice, "3konly")
        delete(alice, Nsid.FORMY_ACTIVITY, "3konly")
        assertEquals(emptyList(), tombstones())
    }

    @Test
    fun noTombstoneForOurOwnRecordOrOneNamingNoApp() {
        profile(alice)
        own(alice, "3kours")
        shared(alice, "3kours", client = ours)
        delete(alice, Nsid.FORMY_ACTIVITY, "3kours")
        own(alice, "3knowriter")
        shared(alice, "3knowriter", client = null)
        delete(alice, Nsid.FORMY_ACTIVITY, "3knowriter")
        assertEquals(emptyList(), tombstones())
    }

    @Test
    fun aRecordThatStopsDecodingLeavesNoTombstone() {
        profile(alice)
        own(alice, "3kbroken")
        shared(alice, "3kbroken")
        // Rewritten without what the lexicon requires: dropped from the index, but not deleted by the athlete.
        commit(alice, Nsid.FORMY_ACTIVITY, "3kbroken", """{"sport":"run"}""")
        assertEquals(emptyList(), tombstones())
    }

    @Test
    fun aTombstoneGoesWhenTheRecordReturnsOrTheActivityGoes() {
        profile(alice)
        own(alice, "3kback")
        shared(alice, "3kback")
        own(alice, "3kgone")
        shared(alice, "3kgone")
        delete(alice, Nsid.FORMY_ACTIVITY, "3kback")
        delete(alice, Nsid.FORMY_ACTIVITY, "3kgone")
        assertEquals(listOf(alice to "3kback", alice to "3kgone"), tombstones())

        shared(alice, "3kback")
        delete(alice, Nsid.FEED_ACTIVITY, "3kgone")
        assertEquals(emptyList(), tombstones())
    }

    @Test
    fun onlyTheAthleteHearsOfTheirTombstonesAndOnlyFor30Days() = testApplication {
        app()
        profile(alice)
        profile(bob)
        own(alice, "3kold")
        shared(alice, "3kold")
        delete(alice, Nsid.FORMY_ACTIVITY, "3kold")
        clock.now += 20.days
        own(alice, "3knew")
        shared(alice, "3knew")
        delete(alice, Nsid.FORMY_ACTIVITY, "3knew")

        assertEquals(listOf("3kold", "3knew"), client.deletesOf(alice))
        assertEquals(emptyList(), client.deletesOf(bob), "anyone else gets only their own")
        assertEquals(HttpStatusCode.Unauthorized, client.raw(GetSharedCoreDeletes.method.nsid, null).status)

        clock.now += 11.days
        assertEquals(listOf("3knew"), client.deletesOf(alice), "a tombstone is listed for 30 days")
    }

    @Test
    fun theOwnerLearnsWhichAppKeepsACopy() = testApplication {
        app()
        profile(alice)
        profile(bob)
        own(alice, "3kkimbia")
        shared(alice, "3kkimbia")
        own(alice, "3kours")
        shared(alice, "3kours", client = ours)
        own(alice, "3knowriter")
        shared(alice, "3knowriter", client = null)

        assertEquals(SharedCore(public = true, name = "Kimbia"), client.coreOf("3kkimbia", alice, alice))
        assertNull(client.coreOf("3kkimbia", alice, bob), "only the author")
        assertNull(client.coreOf("3kkimbia", alice, null))
        assertNull(client.coreOf("3kours", alice, alice), "our own copy")
        assertNull(client.coreOf("3knowriter", alice, alice), "a copy naming no app")
    }
}
