package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.api.PdsLookup
import io.github.solcott.activitytracker.appview.db.Actors
import io.github.solcott.activitytracker.appview.db.Blocks
import io.github.solcott.activitytracker.appview.db.BskyBlockBackfillFailures
import io.github.solcott.activitytracker.appview.db.DatabaseFactory
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.index.Indexer
import io.github.solcott.activitytracker.appview.index.JetstreamEvent
import io.github.solcott.activitytracker.appview.ops.RecordingWorker
import io.github.solcott.activitytracker.appview.ops.RecordingWorker.Companion.reportsOf
import io.github.solcott.activitytracker.appview.sync.BskyBlockBackfill
import io.github.solcott.activitytracker.appview.sync.NotIndexedException
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.atproto.GetRecord
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.jsonObject
import org.h2.jdbcx.JdbcDataSource
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.deleteAll
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll

/** `Existing Bluesky blocks are backfilled` (`graph/blocks`): an athlete's earlier `app.bsky.graph.block` records, read from their PDS. */
class BskyBlockBackfillTest {
    private val alice = "did:plc:alice"
    private val db: Database =
        JdbcDataSource().run {
            setURL("jdbc:h2:mem:${UUID.randomUUID()};MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
            DatabaseFactory.migrate(this)
            Database.connect(this)
        }
    private val indexer = Indexer(db, handles = { did -> did.value.substringAfterLast(':') + ".test" })
    private var now = Instant.parse("2026-10-21T12:00:00Z")
    private val clock =
        object : Clock {
            override fun now() = now
        }
    private var pdsUp = true
    private val requests = mutableListOf<String>()

    /** Alice's repo holds three Bluesky blocks, two to a page. */
    private val http =
        HttpClient(
            MockEngine { request ->
                if (request.url.encodedPath.endsWith(GetRecord.method.nsid)) return@MockEngine bskyProfile(request.url.parameters["repo"])
                requests += request.url.toString()
                if (!pdsUp) return@MockEngine respond("down", HttpStatusCode.BadGateway)
                assertEquals(Nsid.BSKY_GRAPH_BLOCK, request.url.parameters["collection"])
                val body =
                    when (request.url.parameters["cursor"]) {
                        null -> page(listOf("3kb1" to "did:plc:bob", "3kb2" to "did:plc:carol"), cursor = "p2")
                        "p2" -> page(listOf("3kb3" to "did:plc:dave"), cursor = null)
                        else -> page(emptyList(), cursor = null)
                    }
                respond(body, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
            },
        )
    /** Alice's `app.bsky.actor.profile`, its self-labels as given: none when null; read through [profileRequests]. */
    private var bskyProfile: String? = null
    private var profileUp = true
    private val profileRequests = mutableListOf<String>()

    private fun MockRequestHandleScope.bskyProfile(repo: String?): HttpResponseData {
        profileRequests += repo.orEmpty()
        val profile = bskyProfile
        return when {
            !profileUp -> respond("down", HttpStatusCode.BadGateway)
            profile == null -> respond("""{"error":"RecordNotFound","message":"Could not locate record"}""", HttpStatusCode.BadRequest)
            else ->
                respond(
                    """{"uri":"at://$alice/${Nsid.BSKY_ACTOR_PROFILE}/self","cid":"bafyprofile","value":$profile}""",
                    HttpStatusCode.OK,
                    headersOf(HttpHeaders.ContentType, "application/json"),
                )
        }
    }

    private fun labelled(): Pair<Boolean, Long?> = runBlocking {
        db.tx {
            Actors.selectAll()
                .where { Actors.did eq alice }
                .single()
                .let { it[Actors.bskyNoUnauthenticated] to it[Actors.bskyProfileSyncedAt] }
        }
    }

    private val backfill = BskyBlockBackfill(db, indexer, http, PdsLookup { "https://pds.test" }, clock)

    private fun page(records: List<Pair<String, String>>, cursor: String?): String {
        val items =
            records.joinToString(",") { (rkey, subject) ->
                """{"uri":"at://$alice/${Nsid.BSKY_GRAPH_BLOCK}/$rkey","cid":"bafy$rkey",""" +
                    """"value":{"${'$'}type":"${Nsid.BSKY_GRAPH_BLOCK}","subject":"$subject","createdAt":"2025-01-01T00:00:00Z"}}"""
            }
        return """{"records":[$items]${cursor?.let { ""","cursor":"$it"""" }.orEmpty()}}"""
    }

    private fun joins() = runBlocking {
        indexer.handle(
            JetstreamEvent.Commit(
                did = alice,
                time = "2026-10-21T12:00:00.000000Z",
                operation = "create",
                collection = Nsid.ACTOR_PROFILE,
                rkey = "self",
                record = AtJson.parseToJsonElement("""{"displayName":"Alice"}""").jsonObject,
                cid = "bafyself",
            ),
        )
    }

    private fun blocked(): List<String> = runBlocking { db.tx { Blocks.selectAll().map { it[Blocks.subjectDid] }.sorted() } }

    private fun syncedAt(): Long? = runBlocking {
        db.tx { Actors.selectAll().where { Actors.did eq alice }.single()[Actors.bskyBlocksSyncedAt] }
    }

    @Test
    fun newAthletesBlocksAreBackfilledAcrossPages(): Unit = runBlocking {
        joins()
        assertNull(syncedAt())
        backfill.runDue()
        assertEquals(listOf("did:plc:bob", "did:plc:carol", "did:plc:dave"), blocked())
        assertNotNull(syncedAt())

        requests.clear()
        backfill.runDue()
        assertEquals(emptyList(), requests, "once stamped, an athlete isn't fetched again")
    }

    @Test
    fun unreachablePdsIsRetriedLater(): Unit = runBlocking {
        pdsUp = false
        joins()
        assertEquals(1, db.tx { Actors.selectAll().count() }, "the profile is indexed whatever the PDS does")
        backfill.runDue()
        assertNull(syncedAt())
        assertEquals(emptyList(), blocked())

        pdsUp = true
        requests.clear()
        now += 5.minutes
        backfill.runDue()
        assertEquals(emptyList(), requests, "backing off")

        now += 10.minutes
        backfill.runDue()
        assertEquals(3, blocked().size)
        assertNotNull(syncedAt())
    }

    private fun failure(): Pair<Int, String>? = runBlocking {
        db.tx {
            BskyBlockBackfillFailures.selectAll()
                .where { BskyBlockBackfillFailures.did eq alice }
                .singleOrNull()
                ?.let { it[BskyBlockBackfillFailures.failures] to it[BskyBlockBackfillFailures.lastError] }
        }
    }

    /** Fails alice's backfill [times] in a row, each once its pause is over. */
    private fun failTimes(times: Int) = runBlocking {
        pdsUp = false
        repeat(times) {
            requests.clear()
            backfill.runDue()
            assertEquals(1, requests.size, "tried once its pause was over")
            now += 1.days
        }
    }

    @Test
    fun repeatedFailuresBackOffLongerAndRecordTheError(): Unit = runBlocking {
        joins()
        pdsUp = false
        backfill.runDue()
        now += 10.minutes
        backfill.runDue()
        now += 20.minutes
        backfill.runDue()
        assertEquals(3 to "IllegalStateException: listRecords answered 502 Bad Gateway", failure())

        requests.clear()
        now += 39.minutes
        backfill.runDue()
        assertEquals(emptyList(), requests, "the third failure's pause is forty minutes")
        now += 1.minutes
        backfill.runDue()
        assertEquals(1, requests.size)
    }

    @Test
    fun thePauseIsAtMostADay() {
        joins()
        failTimes(12)
        assertEquals(12, failure()?.first)
    }

    @Test
    fun aRestartKeepsThePause(): Unit = runBlocking {
        joins()
        pdsUp = false
        backfill.runDue()
        pdsUp = true
        requests.clear()
        now += 5.minutes
        // Another process over the same database, after a restart.
        BskyBlockBackfill(db, indexer, http, PdsLookup { "https://pds.test" }, clock).runDue()
        assertEquals(emptyList(), requests, "still backing off")
    }

    @Test
    fun actorsBackingOffDontCrowdOutDueOnes(): Unit = runBlocking {
        joins()
        db.tx {
            for (n in 1..60) {
                Actors.insert {
                    it[did] = "did:plc:waiting$n"
                    it[handle] = "waiting$n.test"
                    it[indexedAt] = 0
                }
                BskyBlockBackfillFailures.insert {
                    it[did] = "did:plc:waiting$n"
                    it[failures] = 1
                    it[lastError] = "IOException"
                    it[nextAttemptAt] = (now + 1.hours).toEpochMilliseconds()
                }
            }
        }
        backfill.runDue()
        assertNotNull(syncedAt(), "alice is backfilled though more actors are backing off than a round handles")
    }

    @Test
    fun aSuccessClearsTheFailure(): Unit = runBlocking {
        joins()
        failTimes(1)
        pdsUp = true
        backfill.runDue()
        assertNotNull(syncedAt())
        assertNull(failure())
    }

    @Test
    fun anAccountsDeletionClearsItsFailure(): Unit = runBlocking {
        joins()
        failTimes(1)
        indexer.handle(
            JetstreamEvent.Account(
                did = alice,
                time = "2026-10-22T12:00:00.000000Z",
                account = JetstreamEvent.Account.Body(alice, active = false, status = "deleted"),
            ),
        )
        assertNull(failure())
    }

    @Test fun eachRoundIsReportedToItsWorker() = runBlocking { assertEquals(listOf(RecordingWorker.OK), reportsOf { backfill.run(it) }) }

    private fun nextAttempt(): Long? = runBlocking {
        db.tx {
            BskyBlockBackfillFailures.selectAll()
                .where { BskyBlockBackfillFailures.did eq alice }
                .singleOrNull()
                ?.get(BskyBlockBackfillFailures.nextAttemptAt)
        }
    }

    @Test
    fun backfillNowIndexesAStampedActorsBlocksAgain(): Unit = runBlocking {
        joins()
        backfill.runDue()
        db.tx { Blocks.deleteAll() }
        requests.clear()
        assertEquals(3, backfill.backfillNow(Did(alice)))
        assertEquals(3, blocked().size)
        assertEquals(2, requests.size, "both pages read though alice was stamped")
    }

    @Test
    fun backfillNowRunsWhileBackingOffAndClearsTheFailure(): Unit = runBlocking {
        joins()
        failTimes(1)
        now -= 1.days
        pdsUp = true
        assertEquals(3, backfill.backfillNow(Did(alice)))
        assertNull(failure())
        assertNotNull(syncedAt())
    }

    @Test
    fun backfillNowCountsAFailureAsTheLoopDoes(): Unit = runBlocking {
        joins()
        pdsUp = false
        backfill.runDue()
        val loopNext = nextAttempt()!!
        db.tx { BskyBlockBackfillFailures.deleteAll() }
        assertFailsWith<IllegalStateException> { backfill.backfillNow(Did(alice)) }
        assertEquals(1, failure()?.first)
        assertEquals(loopNext, nextAttempt(), "the same pause as a scheduled failure")
        assertFailsWith<IllegalStateException> { backfill.backfillNow(Did(alice)) }
        assertEquals(2, failure()?.first)
    }

    @Test
    fun theBlueskyProfilesLabelIsReadOnce(): Unit = runBlocking {
        bskyProfile =
            """{"${'$'}type":"${Nsid.BSKY_ACTOR_PROFILE}","labels":""" +
                """{"${'$'}type":"com.atproto.label.defs#selfLabels","values":[{"val":"!no-unauthenticated"}]}}"""
        joins()
        assertEquals(false to null, labelled())
        backfill.runDue()
        assertEquals(true, labelled().first)
        assertNotNull(labelled().second)
        assertEquals(listOf(alice), profileRequests)
        backfill.runDue()
        assertEquals(listOf(alice), profileRequests, "once read, it comes through Jetstream")
    }

    @Test
    fun noBlueskyProfileMeansNoLabel(): Unit = runBlocking {
        joins()
        backfill.runDue()
        assertEquals(false, labelled().first)
        assertNotNull(labelled().second, "read, and found absent")
    }

    @Test
    fun aFailingProfileFetchBacksOffAndIsReadLater(): Unit = runBlocking {
        bskyProfile = """{"labels":{"values":[{"val":"!no-unauthenticated"}]}}"""
        profileUp = false
        joins()
        backfill.runDue()
        assertEquals(false to null, labelled())
        assertEquals("IllegalStateException: getRecord answered 502 Bad Gateway", failure()?.second)
        assertNotNull(syncedAt(), "the blocks it read are kept")

        profileUp = true
        now += 5.minutes
        backfill.runDue()
        assertEquals(1, profileRequests.size, "backing off")
        requests.clear()
        now += 10.minutes
        backfill.runDue()
        assertEquals(true, labelled().first)
        assertEquals(emptyList(), requests, "blocks aren't listed again")
        assertNull(failure())
    }

    @Test
    fun backfillNowOfAnUnindexedDidRecordsNothing(): Unit = runBlocking {
        assertFailsWith<NotIndexedException> { backfill.backfillNow(Did(alice)) }
        assertEquals(emptyList(), requests)
        assertNull(failure())
    }
}
