package io.github.solcott.activitytracker.data

import co.touchlab.kermit.Logger
import io.github.solcott.activitytracker.data.activity.ActivityMoves
import io.github.solcott.activitytracker.data.activity.AthleteWeek
import io.github.solcott.activitytracker.data.activity.AthleteWeekCleanup
import io.github.solcott.activitytracker.data.activity.AthleteWeekDiscards
import io.github.solcott.activitytracker.data.activity.LocalZone
import io.github.solcott.activitytracker.data.activity.OutboxProcessor
import io.github.solcott.activitytracker.data.db.AppDatabase
import io.github.solcott.activitytracker.data.db.OutboxEntity
import io.github.solcott.activitytracker.data.di.signedInTestSession
import io.github.solcott.activitytracker.data.feed.FeedRepository
import io.github.solcott.activitytracker.data.feedstate.LocalLikes
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.GetAuthorActivitiesByStart
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockEngineConfig
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondError
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

/** goals/athlete-week: [AthleteWeek] reads the AppView, lays the outbox over it and keeps the last read, in virtual time. */
@OptIn(ExperimentalCoroutinesApi::class)
class AthleteWeekTest {
    private val did = Did("did:plc:alice")
    private val zone = TimeZone.of("America/Denver")

    // Wednesday 9 December 2026, noon in Denver.
    private val wednesday = LocalDate(2026, 12, 9)
    private var base = LocalDateTime(2026, 12, 9, 12, 0).toInstant(zone)

    /** What the AppView serves for the athlete's activities by start. */
    private var served = emptyList<ActivityView>()

    /** Whether the AppView answers. */
    private var appViewDown = false

    /** How many times the week's activities were asked for. */
    private var reads = 0

    private fun uri(rkey: String) = AtUri.of(did, Nsid.FEED_ACTIVITY, rkey)

    private fun at(day: LocalDate, hour: Int = 7) = LocalDateTime(day.year, day.month, day.day, hour, 0).toInstant(zone)

    private fun record(day: LocalDate, minutes: Int, metres: Long? = null) =
        ActivityRecord(
            sport = Sport.RUN,
            startedAt = at(day),
            elapsedTime = minutes * 60L,
            distance = metres,
            createdAt = at(day),
        )

    private fun view(rkey: String, record: ActivityRecord) =
        ActivityView(
            uri = uri(rkey),
            cid = Cid("bafyrei$rkey"),
            author = ProfileViewBasic(did = did, handle = Handle("alice.test")),
            record = record,
            likeCount = 0,
            commentCount = 0,
            indexedAt = record.startedAt,
        )

    private fun TestScope.clock() =
        object : Clock {
            override fun now() = base + testScheduler.currentTime.milliseconds
        }

    private fun TestScope.http() =
        HttpClient(
            MockEngine(
                MockEngineConfig().apply {
                    dispatcher = StandardTestDispatcher(testScheduler)
                    addHandler { request ->
                        val json = headersOf("Content-Type", "application/json")
                        when (request.url.encodedPath) {
                            "/xrpc/com.atproto.server.getServiceAuth" -> respond("""{"token":"service-jwt"}""", headers = json)
                            "/xrpc/${Nsid.FEED_GET_AUTHOR_ACTIVITIES_BY_START}" -> {
                                reads++
                                if (appViewDown) {
                                    respondError(HttpStatusCode.ServiceUnavailable)
                                } else {
                                    val since = Instant.parse(request.url.parameters["since"]!!)
                                    val until = Instant.parse(request.url.parameters["until"]!!)
                                    val output = GetAuthorActivitiesByStart.Output(served.filter { it.record.startedAt in since..<until })
                                    respond(AtJson.encodeToString(GetAuthorActivitiesByStart.Output.serializer(), output), headers = json)
                                }
                            }
                            else -> respondError(HttpStatusCode.NotFound)
                        }
                    }
                },
            ),
        )

    private class Running(val db: AppDatabase, val week: AthleteWeek)

    /** An [AthleteWeek] running in the background over [db] (a new database when null), on the test's scheduler. */
    private suspend fun TestScope.running(db: AppDatabase? = null): Running {
        val session = signedInTestSession(http(), did = did, clock = clock(), queryContext = StandardTestDispatcher(testScheduler))
        val database = db ?: session.db
        val clients =
            if (db == null) {
                session.clients
            } else {
                signedInTestSession(http(), did = did, clock = clock(), queryContext = StandardTestDispatcher(testScheduler)).clients
            }
        val feed = FeedRepository(database, clients, LocalLikes(), Logger)
        val week = AthleteWeek(database, clients, feed, clock(), Logger, LocalZone { zone })
        backgroundScope.launch { week.run() }
        settle()
        return Running(database, week)
    }

    private fun TestScope.settle(time: Duration = 2.seconds) {
        advanceTimeBy(time)
        runCurrent()
    }

    private suspend fun AppDatabase.queuePut(rkey: String, record: ActivityRecord) =
        outbox()
            .insert(
                OutboxEntity(
                    did = did.value,
                    operation = OutboxProcessor.OP_PUT,
                    collection = Nsid.FEED_ACTIVITY,
                    rkey = rkey,
                    recordJson = AtJson.encodeToString(ActivityRecord.serializer(), record),
                    createdAt = 0,
                ),
            )

    private suspend fun AppDatabase.queueDelete(rkey: String) =
        outbox()
            .insert(
                OutboxEntity(
                    did = did.value,
                    operation = OutboxProcessor.OP_DELETE,
                    collection = Nsid.FEED_ACTIVITY,
                    rkey = rkey,
                    recordJson = null,
                    createdAt = 0,
                ),
            )

    /** An edit of [rkey]'s figures that leaves it as [record], as the visibility move carries it (record/manual-entry). */
    private suspend fun AppDatabase.queueEdit(rkey: String, record: ActivityRecord, combinedInto: AtUri? = null) {
        val edited = buildJsonObject {
            put("record", AtJson.encodeToJsonElement(ActivityRecord.serializer(), record))
            combinedInto?.let { put("combinedInto", it.value) }
        }
        val payload = buildJsonObject {
            put("uri", uri(rkey).value)
            put("to", "public")
            putJsonObject("tiers") {}
            putJsonObject("figures") {}
            put("edited", edited)
        }
        outbox()
            .insert(
                OutboxEntity(
                    did = did.value,
                    operation = ActivityMoves.KIND,
                    collection = Nsid.FEED_ACTIVITY,
                    rkey = rkey,
                    recordJson = null,
                    payload = payload.toString(),
                    createdAt = 0,
                ),
            )
    }

    /** The outbox sent everything: its rows are gone. */
    private suspend fun AppDatabase.drain() = outbox().pending(did.value).forEach { outbox().delete(it.id) }

    private val tuesday = LocalDate(2026, 12, 8)

    @Test
    fun aServedWeekWithAQueuedPutAndDelete() = runTest {
        served = listOf(view("mon", record(LocalDate(2026, 12, 7), 40, 8_000)), view("tue", record(tuesday, 60, 20_000)))
        val r = running()

        r.db.queuePut("wed", record(wednesday, 30, 6_000))
        r.db.queueDelete("tue")
        settle()

        val week = assertNotNull(r.week.week.value)
        assertEquals(listOf(1, 0, 1, 0, 0, 0, 0), week.thisWeek.map { it.activities })
        assertEquals(14_000, week.thisWeekTotals.distance)
        assertEquals(70.minutes, week.thisWeekTotals.movingTime)
    }

    @Test
    fun aBurstOfQueuedWritesRebuildsOnce() = runTest {
        val r = running()
        settle(AthleteWeek.FRESH)
        val before = reads

        repeat(500) { r.db.queuePut("run$it", record(wednesday, 1)) }
        settle()

        assertEquals(before + 1, reads, "one rebuild, so one read, for the whole burst")
        assertEquals(500, r.week.week.value?.thisWeekTotals?.activities)
    }

    @Test
    fun aSaveWithinAMinuteOfAReadAsksNothing() = runTest {
        val r = running()
        assertEquals(1, reads)

        r.db.queuePut("wed", record(wednesday, 30, 6_000))
        settle()

        assertEquals(1, reads)
        assertEquals(1, r.week.week.value?.thisWeekTotals?.activities)
    }

    @Test
    fun theWeeksShiftAtMidnightOnMonday() = runTest {
        base = LocalDateTime(2026, 12, 13, 23, 59).toInstant(zone)
        served = listOf(view("wed", record(wednesday, 30, 6_000)))
        val r = running()
        val sunday = assertNotNull(r.week.week.value)
        assertEquals(1, sunday.thisWeekTotals.activities)

        settle(2.minutes)

        val monday = assertNotNull(r.week.week.value)
        assertEquals(LocalDate(2026, 12, 14), monday.today)
        assertEquals(sunday.thisWeek, monday.lastWeek)
        assertEquals(0, monday.thisWeekTotals.activities)
    }

    @Test
    fun theDayChangesAfterTheDeviceSleptPastMidnight() = runTest {
        base = LocalDateTime(2026, 12, 13, 10, 0).toInstant(zone)
        val r = running()
        assertEquals(LocalDate(2026, 12, 13), r.week.week.value?.today)

        // The wall clock moves a day on while the scheduler's (the delay's) clock stood still.
        base += 1.days
        settle(AthleteWeek.DAY_CHECK)

        assertEquals(LocalDate(2026, 12, 14), r.week.week.value?.today)
    }

    @Test
    fun anEntryMovedIntoLastWeekCountsThereBeforeAndAfterItIsSent() = runTest {
        val sunday = LocalDate(2026, 12, 6)
        served = listOf(view("run", record(wednesday, 30, 6_000)))
        val r = running()
        val moved = record(sunday, 30, 5_000)
        r.db.queueEdit("run", moved)
        settle()
        fun check(why: String) {
            val week = assertNotNull(r.week.week.value)
            assertEquals(0, week.thisWeekTotals.activities, why)
            assertEquals(5_000, week.lastWeekTotals.distance, why)
        }
        check("queued")

        r.db.drain()
        settle()
        check("sent, the AppView still serving the old one")

        served = listOf(view("run", moved))
        settle(AthleteWeek.FRESH * 2)
        check("served")
    }

    @Test
    fun anEntryMovedInFromLastMonthCountsAndAMemberDoesNot() = runTest {
        val r = running()
        r.db.queueEdit("old", record(tuesday, 30, 5_000))
        r.db.queueEdit("member", record(tuesday, 30, 5_000), combinedInto = uri("both"))
        settle()
        assertEquals(1, r.week.week.value?.thisWeekTotals?.activities, "its combined activity stands for the member")
    }

    @Test
    fun anEditThatMovesAnActivityOutOfTheWeekDropsIt() = runTest {
        served = listOf(view("wed", record(wednesday, 30, 6_000)))
        val r = running()
        assertEquals(1, r.week.week.value?.thisWeekTotals?.activities)

        val lastMonth = LocalDate(2026, 11, 2)
        r.db.queuePut("wed", record(wednesday, 45, 6_000))
        r.db.queuePut("wed", record(lastMonth, 45, 6_000))
        settle()
        assertEquals(0, r.week.week.value?.thisWeekTotals?.activities, "the last queued put moved it out")

        r.db.drain()
        settle()
        assertEquals(0, r.week.week.value?.thisWeekTotals?.activities, "sent, while the AppView still serves the old day")

        served = listOf(view("wed", record(lastMonth, 45, 6_000)))
        r.week.refresh()
        assertEquals(0, r.week.week.value?.thisWeekTotals?.activities)
        assertEquals(0, r.week.week.value?.lastWeekTotals?.activities)
    }

    @Test
    fun aFailedReadShowsTheLastOneWithTheOutboxOverIt() = runTest {
        served = listOf(view("tue", record(tuesday, 60, 20_000)))
        val r = running()

        appViewDown = true
        r.db.queuePut("wed", record(wednesday, 30, 6_000))
        r.week.refresh()

        assertEquals(2, reads)
        assertEquals(2, r.week.week.value?.thisWeekTotals?.activities)
    }

    @Test
    fun aColdStartOfflineShowsWhatWasKept() = runTest {
        served = listOf(view("tue", record(tuesday, 60, 20_000)))
        val first = running()
        assertEquals(1, first.week.week.value?.thisWeekTotals?.activities)

        appViewDown = true
        val second = running(first.db)

        assertEquals(20_000, second.week.week.value?.thisWeekTotals?.distance)
    }

    @Test
    fun aSentPutStaysUntilTheAppViewServesIt() = runTest {
        val r = running()
        val run = record(wednesday, 30, 6_000)
        r.db.queuePut("wed", run)
        settle()

        r.db.drain()
        settle()
        assertEquals(1, r.week.week.value?.thisWeekTotals?.activities, "sent but not indexed: still counted")
        r.week.refresh()
        assertEquals(1, r.week.week.value?.thisWeekTotals?.activities, "a read that doesn't serve it yet doesn't drop it")

        served = listOf(view("wed", run))
        settle(AthleteWeek.FRESH + 2.seconds)
        assertEquals(1, r.week.week.value?.thisWeekTotals?.activities, "served now, counted once")
    }

    @Test
    fun aDiscardedPutIsNotLaidOverTheWeekAsSent() = runTest {
        val r = running()
        r.db.queuePut("wed", record(wednesday, 30, 6_000))
        settle()
        assertEquals(1, r.week.week.value?.thisWeekTotals?.activities)

        // The PDS refused it, and the athlete discarded it: its row leaves the outbox unsent.
        val row = r.db.outbox().pending(did.value).single()
        r.db.drain()
        settle()
        AthleteWeekDiscards(r.week).forget(row, uri("wed"))
        runCurrent()

        assertEquals(0, r.week.week.value?.thisWeekTotals?.activities, "never sent, so not waited for")
    }

    @Test
    fun signingOutDropsTheKeptWeek() = runTest {
        val r = running()
        assertNotNull(r.db.keyValue().get(AthleteWeek.key(did)))

        val cleanup = AthleteWeekCleanup(r.db)
        cleanup.signedOut(did)
        cleanup.signedOut(did)

        assertNull(r.db.keyValue().get(AthleteWeek.key(did)))
    }
}
