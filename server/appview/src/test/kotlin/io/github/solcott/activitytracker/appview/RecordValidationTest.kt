package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.auth.ServiceAuthVerifier
import io.github.solcott.activitytracker.appview.db.DatabaseFactory
import io.github.solcott.activitytracker.appview.index.Indexer
import io.github.solcott.activitytracker.appview.index.JetstreamEvent
import io.github.solcott.activitytracker.appview.index.RecordValidation
import io.github.solcott.activitytracker.appview.index.RepoWriteResult
import io.github.solcott.activitytracker.appview.ops.AppViewMetrics
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.GetActivity
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.http.encodeURLParameter
import io.ktor.server.testing.testApplication
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.jsonObject
import org.h2.jdbcx.JdbcDataSource
import org.jetbrains.exposed.v1.jdbc.Database

/** The indexer checks each record against its lexicon before indexing it (data/record-validation). */
class RecordValidationTest {
    private val service = "did:web:localhost%3A8081"
    private val alice = "did:plc:alice"
    private val bob = "did:plc:bob"
    private val runUri = "at://$bob/${Nsid.FEED_ACTIVITY}/3kbob1"

    private val db: Database =
        JdbcDataSource().run {
            setURL("jdbc:h2:mem:${UUID.randomUUID()};MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
            DatabaseFactory.migrate(this)
            Database.connect(this)
        }
    private val metrics = AppViewMetrics(db)
    private val config = AppViewConfig.fromEnv(emptyMap())
    private val verifier = ServiceAuthVerifier(service, keys = { null })

    private fun indexer(mode: RecordValidation.Mode = RecordValidation.Mode.SKIP) =
        Indexer(
            db,
            handles = { did -> did.value.substringAfterLast(':') + ".test" },
            validation = RecordValidation(mode, metrics.invalidRecords),
        )

    private var indexer = indexer()

    private fun commit(did: String, collection: String, rkey: String, record: String, op: String = "create") = runBlocking {
        indexer.handle(
            JetstreamEvent.Commit(
                did = did,
                time = "2026-09-30T12:00:00.000000Z",
                operation = op,
                collection = collection,
                rkey = rkey,
                record = AtJson.parseToJsonElement(record).jsonObject,
                cid = "bafyrei$rkey",
            ),
        )
    }

    private fun run(sport: String = "run") =
        """{"${'$'}type":"${Nsid.FEED_ACTIVITY}","sport":"$sport","startedAt":"2026-09-30T10:00:00Z","elapsedTime":1800,""" +
            """"createdAt":"2026-09-30T10:31:00Z"}"""

    private fun like(createdAt: String = "2026-09-30T11:00:00Z") =
        """{"${'$'}type":"${Nsid.FEED_LIKE}","subject":{"uri":"$runUri","cid":"bafyrei3kbob1"},"createdAt":"$createdAt"}"""

    private fun comment(text: String) =
        """{"${'$'}type":"${Nsid.FEED_COMMENT}","subject":{"uri":"$runUri","cid":"bafyrei3kbob1"},"text":"$text",""" +
            """"createdAt":"2026-09-30T11:01:00Z"}"""

    private suspend fun HttpClient.activity(uri: String = runUri) =
        get("/xrpc/${GetActivity.method.nsid}?uri=${uri.encodeURLParameter()}").let {
            assertEquals(HttpStatusCode.OK, it.status, it.bodyAsText())
            AtJson.decodeFromString(GetActivity.Output.serializer(), it.bodyAsText()).activity
        }

    /** The count a scrape gives the invalid records of [collection] that broke [rule], or null when none did. */
    private fun invalidCount(collection: String, rule: String): Double? = runBlocking {
        val line = """appview_records_invalid_total{collection="$collection",rule="$rule"} """
        metrics.scrape().lineSequence().firstOrNull { it.startsWith(line) }?.substringAfterLast(' ')?.toDouble()
    }

    @Test
    fun anotherAppsInvalidLikeIsntIndexedAndIsCounted() = testApplication {
        application { appView(config, db, verifier) }
        commit(bob, Nsid.FEED_ACTIVITY, "3kbob1", run())
        commit(alice, Nsid.FEED_LIKE, "3kk1", like(createdAt = "yesterday"))
        assertEquals(0, client.activity().likeCount)
        assertEquals(1.0, invalidCount(Nsid.FEED_LIKE, "Format"))

        commit(alice, Nsid.FEED_LIKE, "3kk2", like())
        assertEquals(1, client.activity().likeCount, "a valid one still counts")
    }

    @Test
    fun aCommentUpdatedPastItsLimitIsGone() = testApplication {
        application { appView(config, db, verifier) }
        commit(bob, Nsid.FEED_ACTIVITY, "3kbob1", run())
        commit(alice, Nsid.FEED_COMMENT, "3kc1", comment("Nice!"))
        assertEquals(1, client.activity().commentCount)

        commit(alice, Nsid.FEED_COMMENT, "3kc1", comment("x".repeat(1001)), op = "update")
        assertEquals(0, client.activity().commentCount, "the update drops the earlier version, as a delete would")
        assertEquals(1.0, invalidCount(Nsid.FEED_COMMENT, "MaxGraphemes"))
    }

    @Test
    fun anInvalidBlueskyProfileKeepsItsSignedOutOptOut() = testApplication {
        application { appView(config, db, verifier) }
        commit(bob, Nsid.FEED_ACTIVITY, "3kbob1", run())
        suspend fun signedOut() = client.get("/xrpc/${GetActivity.method.nsid}?uri=${runUri.encodeURLParameter()}").status
        fun bsky(name: String, label: String) =
            """{"${'$'}type":"${Nsid.BSKY_ACTOR_PROFILE}","displayName":"$name","labels":{""" +
                """"${'$'}type":"com.atproto.label.defs#selfLabels","values":[$label]}}"""
        assertEquals(HttpStatusCode.OK, signedOut())

        // Over the lexicon's limit on the name, which says nothing about the label.
        val hidden = bsky("x".repeat(700), """{"val":"!no-unauthenticated"}""")
        commit(bob, Nsid.BSKY_ACTOR_PROFILE, "self", hidden)
        assertEquals(HttpStatusCode.BadRequest, signedOut(), "a first sight that breaks its lexicon")
        commit(bob, Nsid.BSKY_ACTOR_PROFILE, "self", hidden, op = "update")
        assertEquals(HttpStatusCode.BadRequest, signedOut(), "an update that does")
        commit(bob, Nsid.BSKY_ACTOR_PROFILE, "self", bsky("Bob", ""), op = "update")
        assertEquals(HttpStatusCode.OK, signedOut(), "the label removed")
    }

    @Test
    fun aReindexSkipsAnInvalidRecordAndIndexesTheNext() = testApplication {
        application { appView(config, db, verifier) }
        val watch = indexer.watch(Did(bob)).apply { snapshotRev = "3kzzzzzzzzz22" }
        suspend fun reindex(rkey: String, record: String) =
            indexer.reindexWrite(
                Did(bob),
                Nsid.FEED_ACTIVITY,
                rkey,
                "bafyrei$rkey",
                AtJson.parseToJsonElement(record).jsonObject,
                watch,
            )

        assertEquals(RepoWriteResult.INVALID, reindex("3kbob0", run().replace(""""elapsedTime":1800,""", "")))
        assertEquals(RepoWriteResult.WRITTEN, reindex("3kbob1", run()))
        assertEquals("run", client.activity().record.sport)
        val missing = client.get("/xrpc/${GetActivity.method.nsid}?uri=${"at://$bob/${Nsid.FEED_ACTIVITY}/3kbob0".encodeURLParameter()}")
        assertEquals(HttpStatusCode.BadRequest, missing.status)
        assertEquals(1.0, invalidCount(Nsid.FEED_ACTIVITY, "Required"))
    }

    @Test
    fun theRollbackIndexesAnInvalidRecordAndStillCountsIt() = testApplication {
        application { appView(config, db, verifier) }
        indexer = indexer(RecordValidation.Mode.INDEX)
        commit(bob, Nsid.FEED_ACTIVITY, "3kbob1", run())
        commit(alice, Nsid.FEED_COMMENT, "3kc1", comment("x".repeat(1001)))
        assertEquals(1, client.activity().commentCount)
        assertEquals(1.0, invalidCount(Nsid.FEED_COMMENT, "MaxGraphemes"))
    }

    @Test
    fun theModeIsReadFromTheEnvironment() {
        assertEquals(RecordValidation.Mode.SKIP, AppViewConfig.fromEnv(emptyMap()).invalidRecords)
        assertEquals(RecordValidation.Mode.INDEX, AppViewConfig.fromEnv(mapOf("APPVIEW_INVALID_RECORDS" to "index")).invalidRecords)
        assertFailsWith<IllegalStateException> { AppViewConfig.fromEnv(mapOf("APPVIEW_INVALID_RECORDS" to "drop")) }
    }
}
