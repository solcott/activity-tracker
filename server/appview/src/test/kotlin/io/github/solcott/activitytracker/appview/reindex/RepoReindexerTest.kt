package io.github.solcott.activitytracker.appview.reindex

import io.github.solcott.activitytracker.appview.AppViewConfig.ReindexLimits
import io.github.solcott.activitytracker.appview.MutableClock
import io.github.solcott.activitytracker.appview.db.Activities
import io.github.solcott.activitytracker.appview.db.Actors
import io.github.solcott.activitytracker.appview.db.Comments
import io.github.solcott.activitytracker.appview.db.DatabaseFactory
import io.github.solcott.activitytracker.appview.db.FollowApprovals
import io.github.solcott.activitytracker.appview.db.Follows
import io.github.solcott.activitytracker.appview.db.FormyActivities
import io.github.solcott.activitytracker.appview.db.InboxDeed
import io.github.solcott.activitytracker.appview.db.InboxItems
import io.github.solcott.activitytracker.appview.db.InboxSource
import io.github.solcott.activitytracker.appview.db.Origins
import io.github.solcott.activitytracker.appview.db.RepoReindexes
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.index.Indexer
import io.github.solcott.activitytracker.appview.index.JetstreamEvent
import io.github.solcott.activitytracker.appview.index.RecordValidation
import io.github.solcott.activitytracker.appview.ipld.DagCbor
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.AthleteSpace
import io.github.solcott.activitytracker.lexicon.atproto.DidDocument
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.utils.io.ByteReadChannel
import java.nio.file.Files
import java.util.UUID
import kotlin.io.path.listDirectoryEntries
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.jsonObject
import org.h2.jdbcx.JdbcDataSource
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update

/** admin/repo-reindex end to end: a run against a mocked PDS serving a signed repo, read back from the index and the run's record. */
class RepoReindexerTest {
    private val alice = Did("did:plc:alice")
    private val operator = Did("did:plc:operator")
    private val db: Database =
        JdbcDataSource().run {
            setURL("jdbc:h2:mem:${UUID.randomUUID()};MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
            DatabaseFactory.migrate(this)
            Database.connect(this)
        }
    private val clock = MutableClock(Instant.parse("2026-11-18T12:00:00Z"))
    private val indexer = Indexer(db, { did -> did.value.substringAfterLast(':') + ".test" }, clock)
    private val repo = TestRepo(alice.value)
    private val tempDir = Files.createTempDirectory("reindex-runs")

    /** What alice's PDS answers `getRepo` with: her repo as a CAR, or an XRPC error. */
    private var car: ByteArray = repo.repo(emptyMap())
    private var refusal: String? = null

    /** Called while the PDS is answering, as Jetstream would deliver a commit then. */
    private var whileFetching: suspend () -> Unit = {}
    private var resolvable = true
    private val resyncs = mutableListOf<Did>()

    private val http =
        HttpClient(
            MockEngine { request ->
                val ours = request.url.encodedPath == "/xrpc/com.atproto.sync.getRepo" && request.url.parameters["did"] == alice.value
                whileFetching()
                (refusal ?: "RepoNotFound".takeUnless { ours })?.let {
                    return@MockEngine respond(
                        """{"error":"$it","message":"record text must not leak"}""",
                        HttpStatusCode.BadRequest,
                        headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }
                respond(ByteReadChannel(car), HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/vnd.ipld.car"))
            },
        ) {
            expectSuccess = false
        }

    private fun document(did: Did) =
        DidDocument(
            id = did.value,
            verificationMethod = listOf(DidDocument.VerificationMethod("#atproto", "Multikey", did.value, repo.key.multibase)),
            service = listOf(DidDocument.Service("#atproto_pds", "AtprotoPersonalDataServer", "https://pds.test")),
        )

    private fun reindexer(limits: ReindexLimits = ReindexLimits()) =
        RepoReindexer(
            db,
            indexer,
            http,
            { did -> if (resolvable) document(did) else error("PLC unreachable") },
            { did ->
                resyncs += did
                4
            },
            limits,
            clock,
            tempDir,
        )

    private val reindexer = reindexer()

    @AfterTest
    fun cleanUp() {
        assertEquals(emptyList(), tempDir.listDirectoryEntries(), "every spooled repo is deleted")
        tempDir.toFile().deleteRecursively()
    }

    private fun json(text: String) = AtJson.parseToJsonElement(text).jsonObject

    private fun live(collection: String, rkey: String, record: String?, rev: String) = runBlocking {
        indexer.handle(
            JetstreamEvent.Commit(
                did = alice.value,
                time = "2026-11-18T12:00:00.000000Z",
                operation = if (record == null) "delete" else "create",
                collection = collection,
                rkey = rkey,
                record = record?.let(::json),
                cid = "bafylive$rkey",
                rev = rev,
            ),
        )
    }

    private fun profile(name: String) = """{"${'$'}type":"${Nsid.ACTOR_PROFILE}","displayName":"$name"}"""

    private fun follow(subject: String) =
        """{"${'$'}type":"${Nsid.GRAPH_FOLLOW}","subject":"$subject","createdAt":"2026-11-01T09:00:00Z"}"""

    private fun run(text: String) =
        """{"${'$'}type":"${Nsid.FEED_ACTIVITY}","sport":"run","startedAt":"2026-11-01T10:00:00Z","elapsedTime":1800,""" +
            """"createdAt":"2026-11-01T10:31:00Z","distance":5000,"name":"$text"}"""

    /** A repo record as [TestRepo] stores it: the JSON as DAG-CBOR values. */
    @Suppress("UNCHECKED_CAST") private fun record(text: String): Map<String, Any?> = cbor(json(text)) as Map<String, Any?>

    private fun cbor(value: kotlinx.serialization.json.JsonElement): Any? =
        when (value) {
            is kotlinx.serialization.json.JsonObject -> value.mapValues { cbor(it.value) }
            is kotlinx.serialization.json.JsonArray -> value.map(::cbor)
            is kotlinx.serialization.json.JsonNull -> null
            is kotlinx.serialization.json.JsonPrimitive ->
                if (value.isString) value.content else value.content.toLongOrNull() ?: value.content.toBoolean()
        }
            as Any?

    private fun reindex(by: RepoReindexer = reindexer): ReindexRun = runBlocking {
        val run = by.request(alice, operator)
        by.runDue(this)
        assertNotNull(by.run(run.id))
    }

    private fun follows() = runBlocking { db.tx { Follows.selectAll().map { it[Follows.uri].substringAfterLast('/') }.toSet() } }

    /** Alice's activities indexed from her repo, by rkey. */
    private fun repoActivities() = runBlocking {
        db.tx {
            Activities.select(Activities.uri)
                .where { Activities.origin eq Origins.REPO }
                .map { it[Activities.uri].substringAfterLast('/') }
                .toSet()
        }
    }

    private fun displayName() = runBlocking {
        db.tx { Actors.select(Actors.displayName).where { Actors.did eq alice.value }.single()[Actors.displayName] }
    }

    /** Alice's index before the AppView missed events: her profile, two follows, and a non-public run from her followers space. */
    private fun seed() = runBlocking {
        live(Nsid.ACTOR_PROFILE, "self", profile("Alice"), "3a1")
        live(Nsid.GRAPH_FOLLOW, "3kf1", follow("did:plc:bob"), "3a2")
        live(Nsid.GRAPH_FOLLOW, "3kf2", follow("did:plc:carol"), "3a3")
        indexer.spaceWrite(
            SpaceUri.of(alice, Nsid.SPACE_ATHLETE, AthleteSpace.FOLLOWERS),
            Nsid.FEED_ACTIVITY,
            "3kr1",
            "bafyr",
            json(run("hidden")),
        )
    }

    /** Her repo now: the profile renamed, one follow deleted (the delete was missed) and a post created (also missed). */
    private val current =
        mapOf(
            "${Nsid.ACTOR_PROFILE}/self" to record(profile("Alice B")),
            "${Nsid.GRAPH_FOLLOW}/3kf1" to record(follow("did:plc:bob")),
            "${Nsid.FEED_ACTIVITY}/3kp1" to record(run("missed")),
            "app.bsky.feed.post/3kx" to mapOf("text" to "not indexed"),
        )

    @Test
    fun `missed writes are indexed and missed deletes removed, space copies kept`() {
        seed()
        car = repo.repo(current, rev = "3b0")
        val run = reindex()

        assertEquals(ReindexState.SUCCEEDED, run.state, run.errorMessage)
        assertEquals("Alice B", displayName())
        assertEquals(setOf("3kf1"), follows())
        assertEquals(setOf("3kp1"), repoActivities())
        assertEquals(2, runBlocking { db.tx { Activities.selectAll().count() } }, "the followers-space run stays")
        assertEquals("3b0", run.rev)
        assertTrue((run.carBytes ?: 0) > 0)
        // The held follow keeps no CID, so it counts as unchanged; the profile is always written.
        assertEquals(ReindexCounts(seen = 3, unchanged = 1, indexed = 2, invalid = 0, removed = 1, live = 0), run.counts)
        assertEquals(operator, run.requestedBy)
        assertEquals(4, run.spacesResynced)
        assertEquals(listOf(alice), resyncs)
        assertNull(run.phase)
        assertNull(run.errorCode)
    }

    /** Read whole, a repo can't tell an approval that answered a request from those written as approval was turned on. */
    @Test
    fun `a missed approval tells no one, and a missed follow does`() {
        val approves = """{"${'$'}type":"${Nsid.ACTOR_PROFILE}","displayName":"Alice","followPolicy":"approve"}"""
        live(Nsid.ACTOR_PROFILE, "self", approves, "3a1")
        val approval = """{"${'$'}type":"${Nsid.GRAPH_FOLLOW_APPROVAL}","subject":"did:plc:bob","createdAt":"2026-11-01T09:00:00Z"}"""
        car =
            repo.repo(
                mapOf(
                    "${Nsid.ACTOR_PROFILE}/self" to record(approves),
                    "${Nsid.GRAPH_FOLLOW}/3kf1" to record(follow("did:plc:carol")),
                    "${Nsid.GRAPH_FOLLOW_APPROVAL}/did:plc:bob" to record(approval),
                ),
                rev = "3b0",
            )
        assertEquals(ReindexState.SUCCEEDED, reindex().state)
        runBlocking {
            db.tx {
                assertEquals(1, FollowApprovals.selectAll().count())
                assertEquals(
                    listOf("did:plc:carol" to InboxDeed.FOLLOW.token),
                    InboxItems.selectAll().map { it[InboxItems.did] to it[InboxItems.textKind] },
                )
            }
        }
    }

    @Test
    fun `mentions and the mention policy come back with a reindex`() {
        seed()
        val comment =
            """{"${'$'}type":"${Nsid.FEED_COMMENT}","subject":{"uri":"at://did:plc:bob/${Nsid.FEED_ACTIVITY}/3kr1","cid":"bafyrun"},""" +
                """"text":"@bob.test","facets":[{"index":{"byteStart":0,"byteEnd":9},"features":[""" +
                """{"${'$'}type":"${Nsid.BSKY_RICHTEXT_FACET}#mention","did":"did:plc:bob"}]}],"createdAt":"2026-11-01T10:31:00Z"}"""
        val policy = """{"${'$'}type":"${Nsid.ACTOR_PROFILE}","displayName":"Alice","mentionPolicy":"followers"}"""
        car =
            repo.repo(
                mapOf("${Nsid.ACTOR_PROFILE}/self" to record(policy), "${Nsid.FEED_COMMENT}/3kc1" to record(comment)),
                rev = "3b0",
            )
        assertEquals(ReindexState.SUCCEEDED, reindex().state)
        runBlocking {
            db.tx {
                assertEquals("followers", Actors.selectAll().where { Actors.did eq alice.value }.single()[Actors.mentionPolicy])
                assertTrue("did:plc:bob" in assertNotNull(Comments.selectAll().single()[Comments.facets]))
            }
        }
    }

    @Test
    fun `a description's mentions come back with a reindex, in the places they had`() {
        seed()
        fun ride(rkey: String, day: Int): Pair<String, String> {
            val json =
                """{"${'$'}type":"${Nsid.FEED_ACTIVITY}","sport":"ride","startedAt":"2026-10-0${day}T07:00:00Z","elapsedTime":3600,""" +
                    """"description":"@bob.test","descriptionFacets":[{"index":{"byteStart":0,"byteEnd":9},"features":[""" +
                    """{"${'$'}type":"${Nsid.BSKY_RICHTEXT_FACET}#mention","did":"did:plc:bob"}]}],"createdAt":"2026-10-0${day}T08:00:00Z"}"""
            return "${Nsid.FEED_ACTIVITY}/$rkey" to json
        }
        fun places() = runBlocking {
            db.tx {
                InboxItems.selectAll()
                    .where { InboxItems.textKind eq InboxSource.ACTIVITY.token }
                    .associate { it[InboxItems.uri].substringAfterLast('/') to it[InboxItems.sortAt] }
            }
        }
        val listed = ride("3kd1", day = 2)
        live(Nsid.FEED_ACTIVITY, "3kd1", listed.second, "3a5")
        val before = places()
        assertEquals(setOf("3kd1"), before.keys)
        car = repo.repo(listOf(listed, ride("3kd2", day = 3)).associate { (path, json) -> path to record(json) }, rev = "3b0")
        assertEquals(ReindexState.SUCCEEDED, reindex().state)
        val after = places()
        assertEquals(setOf("3kd1", "3kd2"), after.keys)
        assertEquals(before["3kd1"], after["3kd1"], "it keeps its place")
        val written = Instant.parse("2026-10-03T08:00:00Z").toEpochMilliseconds()
        assertEquals(written, after["3kd2"], "one it never held stands where it was written, long before")
    }

    @Test
    fun `a new profile backfills its shared activities alone`() = runBlocking {
        // Indexed live before the profile, so none of these reached the index: a follow the repo no longer holds, and nothing else.
        live(Nsid.GRAPH_FOLLOW, "3kf2", follow("did:plc:carol"), "3a1")
        live(Nsid.ACTOR_PROFILE, "self", profile("Alice"), "3a2")
        val shared =
            (1..40).associate { i ->
                val day = "2026-10-" + (1 + i % 28).toString().padStart(2, '0')
                val n = i.toString().padStart(2, '0')
                "${Nsid.FORMY_ACTIVITY}/3kshare$n" to
                    record(
                        """{"${'$'}type":"${Nsid.FORMY_ACTIVITY}","sport":"run","startedAt":"${day}T07:$n:00Z",""" +
                            """"elapsedTime":1800,"createdAt":"${day}T09:00:00Z"}""",
                    )
            }
        car = repo.repo(shared + current, rev = "3b0")

        assertEquals(1, reindexer.queueFormyBackfills(), "her new profile makes the backfill due")
        assertEquals(0, reindexer.queueFormyBackfills(), "once")
        reindexer.runDue(this)
        val run = assertNotNull(reindexer.runs(alice).singleOrNull())

        assertEquals(ReindexState.SUCCEEDED, run.state, run.errorMessage)
        assertEquals(40, db.tx { FormyActivities.selectAll().count() }.toInt())
        assertEquals(setOf("3kf2"), follows(), "a run limited to shared activities deletes nothing else")
        assertEquals(emptySet(), repoActivities(), "nor indexes anything else")
        assertEquals(emptyList(), resyncs, "nor resyncs spaces")
    }

    @Test
    fun `a backfill that fails is queued again after a pause doubling each time, and one that succeeds is not`() = runBlocking {
        live(Nsid.ACTOR_PROFILE, "self", profile("Alice"), "3a2")
        refusal = "RepoNotFound"
        assertEquals(1, reindexer.queueFormyBackfills())
        reindexer.runDue(this)
        assertEquals(ReindexState.UNAVAILABLE, reindexer.runs(alice).single().state)
        assertEquals(0, reindexer.queueFormyBackfills(), "not straight away")

        clock.now += 61.minutes
        assertEquals(1, reindexer.queueFormyBackfills(), "the failed one is due again an hour later")
        reindexer.runDue(this)
        assertEquals(ReindexState.UNAVAILABLE, reindexer.runs(alice).first().state)
        clock.now += 61.minutes
        assertEquals(0, reindexer.queueFormyBackfills(), "a second failure waits two hours")
        clock.now += 60.minutes
        assertEquals(1, reindexer.queueFormyBackfills(), "and is due after them")
        reindexer.runDue(this)
        clock.now += 3.hours
        assertEquals(0, reindexer.queueFormyBackfills(), "a third waits four")
        clock.now += 61.minutes
        assertEquals(1, reindexer.queueFormyBackfills())
        reindexer.runDue(this)
        assertEquals(4, attempts(), "each queueing counts")

        refusal = null
        car = repo.repo(current, rev = "3b0")
        clock.now += 2.days
        assertEquals(1, reindexer.queueFormyBackfills(), "the pause stops growing at a day")
        reindexer.runDue(this)
        assertEquals(ReindexState.SUCCEEDED, reindexer.runs(alice).first().state)
        assertEquals(0, attempts(), "a success forgets the attempts")
        clock.now += 2.days
        assertEquals(0, reindexer.queueFormyBackfills(), "a backfill that succeeded isn't queued again")
    }

    @Test
    fun `the pause between failed backfills doubles from an hour up to a day`() {
        assertEquals(
            listOf(1.hours, 2.hours, 4.hours, 8.hours, 16.hours, 1.days, 1.days),
            (1..7).map(RepoReindexer::formyBackfillPause),
        )
        assertEquals(1.days, RepoReindexer.formyBackfillPause(Int.MAX_VALUE))
    }

    private suspend fun attempts(): Int = db.tx {
        Actors.select(Actors.formyBackfillAttempts).where { Actors.did eq alice.value }.single()[Actors.formyBackfillAttempts]
    }

    @Test
    fun `a backfill finding no profile in the repo drops what it read`() = runBlocking {
        // V104 took every account indexed before it to have a profile; this one has none in its repo.
        live(Nsid.GRAPH_FOLLOW, "3kf2", follow("did:plc:carol"), "3a1")
        db.tx { Actors.update({ Actors.did eq alice.value }) { it[hasProfile] = true } }
        val shared =
            """{"${'$'}type":"${Nsid.FORMY_ACTIVITY}","sport":"run","startedAt":"2026-10-01T07:00:00Z",""" +
                """"elapsedTime":1800,"createdAt":"2026-10-01T09:00:00Z"}"""
        car = repo.repo(mapOf("${Nsid.FORMY_ACTIVITY}/3kshare" to record(shared)), rev = "3b0")

        assertEquals(1, reindexer.queueFormyBackfills())
        reindexer.runDue(this)

        assertEquals(ReindexState.SUCCEEDED, reindexer.runs(alice).single().state)
        assertEquals(0, db.tx { FormyActivities.selectAll().count() }.toInt(), "nothing kept from an account with no profile")
        assertEquals(false, db.tx { Actors.select(Actors.hasProfile).where { Actors.did eq alice.value }.single()[Actors.hasProfile] })
        assertEquals(0, reindexer.queueFormyBackfills(), "nor queued again")

        live(Nsid.ACTOR_PROFILE, "self", profile("Alice"), "3c0")
        assertEquals(1, reindexer.queueFormyBackfills(), "a profile made later is backfilled afresh")
    }

    @Test
    fun `a second reindex skips what's already indexed at the repo's CID`() {
        car = repo.repo(current)
        reindex()
        val second = reindex()
        assertEquals(ReindexState.SUCCEEDED, second.state)
        // The activity is held at the repo's CID and the follow is held (its collection keeps no CID), so both are skipped; the profile,
        // edited in place, is always written again (idempotently).
        assertEquals(ReindexCounts(seen = 3, unchanged = 2, indexed = 1, invalid = 0, removed = 0, live = 0), second.counts)
    }

    @Test
    fun `a missed edit of the Bluesky profile dropping its label is read again`() {
        seed()
        val labelled = """{"labels":{"${'$'}type":"com.atproto.label.defs#selfLabels","values":[{"val":"!no-unauthenticated"}]}}"""
        live(Nsid.BSKY_ACTOR_PROFILE, "self", labelled, "3a4")
        fun hidden() = runBlocking {
            db.tx { Actors.select(Actors.bskyNoUnauthenticated).where { Actors.did eq alice.value }.single()[Actors.bskyNoUnauthenticated] }
        }
        assertTrue(hidden())
        car = repo.repo(current + ("${Nsid.BSKY_ACTOR_PROFILE}/self" to record("""{"displayName":"Alice"}""")), rev = "3b0")
        assertEquals(ReindexState.SUCCEEDED, reindex().state)
        assertFalse(hidden(), "the label is gone from her repo")
    }

    @Test
    fun `a record created live during the fetch isn't removed`() {
        seed()
        car = repo.repo(current, rev = "3b0")
        whileFetching = { live(Nsid.GRAPH_FOLLOW, "3kf9", follow("did:plc:dave"), "3c0") }
        val run = reindex()
        assertEquals(setOf("3kf1", "3kf9"), follows())
        assertEquals(1, run.counts.live)
    }

    @Test
    fun `asking twice returns the queued run`() =
        runBlocking<Unit> {
            val first = reindexer.request(alice, operator)
            val second = reindexer.request(alice, Did("did:plc:other"))
            assertEquals(first.id, second.id)
            assertEquals(ReindexState.QUEUED, second.state)
            assertEquals(listOf(first.id), reindexer.runs(alice).map { it.id })
        }

    @Test
    fun `asking for collections a queued run doesn't read queues another, and one it reads returns it`() =
        runBlocking<Unit> {
            val formy = reindexer.request(alice, alice, resyncSpaces = false, collections = setOf(Nsid.FORMY_ACTIVITY, Nsid.ACTOR_PROFILE))
            val widened = reindexer.request(alice, alice, resyncSpaces = false, collections = setOf(Nsid.ACTOR_VOUCH))
            assertEquals(formy.id, widened.id, "a queued run is widened")
            assertEquals(setOf(Nsid.FORMY_ACTIVITY, Nsid.ACTOR_PROFILE, Nsid.ACTOR_VOUCH), collectionsOf(formy.id))
            // Once it runs it can't be widened: what it doesn't read gets a run of its own, which later asks reuse.
            db.tx { RepoReindexes.update({ RepoReindexes.id eq formy.id }) { it[state] = ReindexState.RUNNING.code } }
            val follow = reindexer.request(alice, operator)
            assertTrue(follow.id != formy.id, "a limited running run doesn't read everything")
            assertNull(collectionsOf(follow.id))
            assertEquals(formy.id, reindexer.request(alice, alice, resyncSpaces = false, collections = setOf(Nsid.ACTOR_VOUCH)).id)
            assertEquals(follow.id, reindexer.request(alice, alice, resyncSpaces = false, collections = setOf(Nsid.GRAPH_FOLLOW)).id)
        }

    private suspend fun collectionsOf(id: Long): Set<String>? = db.tx {
        RepoReindexes.select(RepoReindexes.collections)
            .where { RepoReindexes.id eq id }
            .single()[RepoReindexes.collections]
            ?.split(',')
            ?.toSet()
    }

    @Test
    fun `a commit signed by another key changes nothing`() {
        seed()
        car = TestRepo(alice.value).repo(current)
        val run = reindex()
        assertEquals(ReindexState.FAILED, run.state)
        assertEquals("bad_signature", run.errorCode)
        assertEquals(setOf("3kf1", "3kf2"), follows())
        assertEquals("Alice", displayName())
        assertEquals(4, run.spacesResynced, "spaces sync on their own, so they're resynced anyway")
    }

    @Test
    fun `a tampered record block changes nothing`() {
        seed()
        val root = repo.commit(repo.tree(current))
        val post = repo.blocks.entries.first { (_, bytes) -> String(bytes, Charsets.ISO_8859_1).contains("missed") }.key
        repo.blocks[post] = DagCbor.encode(record(run("tampered")))
        car = repo.car(root)
        val run = reindex()
        assertEquals("bad_block", run.errorCode)
        assertEquals(emptySet(), repoActivities())
        assertEquals("Alice", displayName())
        assertFalse(run.errorMessage.orEmpty().contains("tampered"))
    }

    @Test
    fun `a repo over the size limit changes nothing`() {
        seed()
        car = repo.repo(current)
        val run = reindex(reindexer(ReindexLimits(maxCarBytes = 100)))
        assertEquals(ReindexState.FAILED, run.state)
        assertEquals("too_large", run.errorCode)
        assertEquals(setOf("3kf1", "3kf2"), follows())
    }

    @Test
    fun `a taken down repo is unavailable and nothing changes`() {
        seed()
        refusal = "RepoTakendown"
        val run = reindex()
        assertEquals(ReindexState.UNAVAILABLE, run.state)
        assertEquals("repo_takendown", run.errorCode)
        assertFalse(run.errorMessage.orEmpty().contains("leak"), "the PDS's own message isn't kept")
        assertEquals(setOf("3kf1", "3kf2"), follows())
        assertEquals(4, run.spacesResynced)
    }

    @Test
    fun `a repo the PDS doesn't have never deletes the account`() {
        seed()
        refusal = "RepoNotFound"
        val run = reindex()
        assertEquals(ReindexState.UNAVAILABLE, run.state)
        assertEquals("repo_not_found", run.errorCode)
        assertEquals("Alice", displayName())
    }

    @Test
    fun `an account whose DID doesn't resolve is unavailable`() {
        resolvable = false
        val run = reindex()
        assertEquals(ReindexState.UNAVAILABLE, run.state)
        assertEquals("did_unresolvable", run.errorCode)
    }

    @Test
    fun `a deactivated account is reindexed and stays deactivated`() =
        runBlocking<Unit> {
            seed()
            indexer.handle(
                JetstreamEvent.Account(
                    alice.value,
                    "2026-11-18T12:00:00.000000Z",
                    account = JetstreamEvent.Account.Body(alice.value, false, "deactivated"),
                ),
            )
            car = repo.repo(current)
            val run = reindex()
            assertEquals(ReindexState.SUCCEEDED, run.state)
            assertEquals(setOf("3kp1"), repoActivities())
            assertEquals("deactivated", db.tx { Actors.select(Actors.status).where { Actors.did eq alice.value }.single()[Actors.status] })
        }

    @Test
    fun `an undecodable record is counted invalid and its content isn't recorded`() {
        car = repo.repo(current + ("${Nsid.FEED_ACTIVITY}/3kbad" to mapOf("\$type" to Nsid.FEED_ACTIVITY, "sport" to "secret-text")))
        val run = reindex()
        assertEquals(ReindexState.SUCCEEDED, run.state)
        assertEquals(1, run.counts.invalid)
        val stored = runBlocking {
            db.tx { RepoReindexes.selectAll().single().let { row -> RepoReindexes.columns.map { row[it]?.toString() } } }
        }
        assertFalse(stored.any { it.orEmpty().contains("secret-text") })
    }

    @Test
    fun `runs wait for the cap, oldest first, one per account`() =
        runBlocking<Unit> {
            val single = reindexer(ReindexLimits(parallelism = 1))
            val first = single.request(alice, operator)
            val second = single.request(Did("did:plc:bob"), operator)
            // Only the first starts: the cap is one. Bob's PDS has no repo for him, which is fine here.
            single.runDue(this)
            assertEquals(ReindexState.SUCCEEDED, single.run(first.id)?.state)
            assertEquals(ReindexState.QUEUED, single.run(second.id)?.state)
            single.runDue(this)
            assertTrue(single.run(second.id)?.state?.active == false)
        }

    @Test
    fun `runs left running by a stopped process are failed as interrupted, queued ones kept`() =
        runBlocking<Unit> {
            val queued = reindexer.request(Did("did:plc:bob"), operator)
            db.tx {
                RepoReindexes.insert {
                    it[did] = alice.value
                    it[requestedBy] = operator.value
                    it[requestedAt] = clock.now().toEpochMilliseconds()
                    it[resyncSpaces] = true
                    it[state] = ReindexState.RUNNING.code
                    it[recordsSeen] = 0
                    it[recordsUnchanged] = 0
                    it[recordsIndexed] = 0
                    it[recordsInvalid] = 0
                    it[recordsRemoved] = 0
                    it[recordsLive] = 0
                }
            }
            reindexer.recoverInterrupted()
            val interrupted = reindexer.runs(alice).single()
            assertEquals(ReindexState.FAILED, interrupted.state)
            assertEquals("interrupted", interrupted.errorCode)
            assertEquals(ReindexState.QUEUED, reindexer.run(queued.id)?.state)
        }

    @Test
    fun `runs are kept 90 days, active ones always`() =
        runBlocking<Unit> {
            car = repo.repo(current)
            val old = reindex()
            val queued = reindexer.request(Did("did:plc:bob"), operator)
            clock.now += 91.days
            reindexer.prune()
            assertNull(reindexer.run(old.id))
            assertNotNull(reindexer.run(queued.id))
        }

    /**
     * Alice's repo holding a run indexed before validation (data/record-validation): one whose UTC offset was written in seconds, past the
     * lexicon's minimum in minutes, and a valid one, beside her profile, which is always written. The runs are held at their CIDs, so only
     * the check of held records sees the invalid one.
     */
    private fun heldInvalidRun(mode: RecordValidation.Mode): Pair<ReindexRun, List<String>> {
        val invalid = run("old").replace(""""elapsedTime":1800,""", """"elapsedTime":1800,"utcOffset":-25200,""")
        car =
            repo.repo(
                mapOf(
                    "${Nsid.ACTOR_PROFILE}/self" to record(profile("Alice")),
                    "${Nsid.FEED_ACTIVITY}/3kp1" to record(invalid),
                    "${Nsid.FEED_ACTIVITY}/3kp2" to record(run("fine")),
                ),
            )
        assertEquals(ReindexState.SUCCEEDED, reindex().state)
        assertEquals(setOf("3kp1", "3kp2"), repoActivities(), "indexed while nothing checked them")

        val counted = mutableListOf<String>()
        val validating =
            Indexer(
                db,
                { did -> did.value.substringAfterLast(':') + ".test" },
                clock,
                validation = RecordValidation(mode) { collection, rule -> counted += "$collection $rule" },
            )
        val run = reindex(RepoReindexer(db, validating, http, { document(it) }, { 0 }, ReindexLimits(), clock, tempDir))
        return run to counted
    }

    @Test
    fun `a held record its lexicon refuses is counted and dropped`() {
        val (run, counted) = heldInvalidRun(RecordValidation.Mode.SKIP)

        assertEquals(ReindexState.SUCCEEDED, run.state, run.errorMessage)
        assertEquals(setOf("3kp2"), repoActivities())
        assertEquals(listOf("${Nsid.FEED_ACTIVITY} Minimum"), counted)
        assertEquals(ReindexCounts(seen = 3, unchanged = 1, indexed = 1, invalid = 1, removed = 0, live = 0), run.counts)
    }

    @Test
    fun `in index mode a held invalid record is counted and kept`() {
        val (run, counted) = heldInvalidRun(RecordValidation.Mode.INDEX)

        assertEquals(setOf("3kp1", "3kp2"), repoActivities())
        assertEquals(listOf("${Nsid.FEED_ACTIVITY} Minimum"), counted)
        assertEquals(ReindexCounts(seen = 3, unchanged = 2, indexed = 1, invalid = 0, removed = 0, live = 0), run.counts)
    }
}
