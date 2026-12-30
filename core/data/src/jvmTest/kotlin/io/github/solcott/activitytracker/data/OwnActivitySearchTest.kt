package io.github.solcott.activitytracker.data

import co.touchlab.kermit.Logger
import io.github.solcott.activitytracker.data.activity.ActivityMatcher
import io.github.solcott.activitytracker.data.activity.DuplicateOf
import io.github.solcott.activitytracker.data.activity.MatchSpan
import io.github.solcott.activitytracker.data.activity.OutboxWriter
import io.github.solcott.activitytracker.data.db.AppDatabase
import io.github.solcott.activitytracker.data.db.FeedItemEntity
import io.github.solcott.activitytracker.data.db.UploadItemEntity
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.signedInTestSession
import io.github.solcott.activitytracker.data.feed.FeedRepository
import io.github.solcott.activitytracker.data.feed.ownActivitiesAround
import io.github.solcott.activitytracker.data.feed.windows
import io.github.solcott.activitytracker.data.feedstate.LocalLikes
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityDetailsRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.DetailCategory
import io.github.solcott.activitytracker.lexicon.app.DetailsView
import io.github.solcott.activitytracker.lexicon.app.GetAuthorActivitiesByStart
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.RecordedStart
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondError
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest

class OwnActivitySearchTest {
    private val did = Did("did:plc:alice")
    /** Each request's `since`, a further page's too. */
    private val queried = mutableListOf<Instant>()

    /**
     * The AppView's index of the athlete's log; [pageSize] activities a page, the cursor an offset. It fails a page reaching [failFrom].
     */
    private var log = emptyList<ActivityView>()
    private var pageSize = 100
    private var failFrom: Instant? = null

    private fun view(rkey: String, start: Instant) =
        ActivityView(
            uri = AtUri.of(did, Nsid.FEED_ACTIVITY, rkey),
            cid = Cid("bafyrei$rkey"),
            author = ProfileViewBasic(did = did, handle = Handle("alice.test")),
            record = record(start),
            likeCount = 0,
            commentCount = 0,
            indexedAt = Instant.parse("2026-10-01T00:00:00Z"),
        )

    private val http =
        HttpClient(
            MockEngine { request ->
                val json = headersOf("Content-Type", "application/json")
                when (request.url.encodedPath) {
                    "/xrpc/com.atproto.server.getServiceAuth" -> return@MockEngine respond("""{"token":"service-jwt"}""", headers = json)
                    "/xrpc/${Nsid.FEED_GET_AUTHOR_ACTIVITIES_BY_START}" -> Unit
                    else -> return@MockEngine respondError(HttpStatusCode.NotFound)
                }
                val since = Instant.parse(request.url.parameters["since"]!!)
                val until = Instant.parse(request.url.parameters["until"]!!)
                val offset = request.url.parameters["cursor"]?.toInt() ?: 0
                val recorded = request.url.parameters["recorded"] == "true"
                if (!recorded) queried += since
                fun ActivityView.at() = if (recorded) record.recordedStart?.at else record.startedAt
                val inRange = log.filter { view -> view.at()?.let { it >= since && it < until } == true }.sortedBy { it.at() }
                val page = inRange.drop(offset).take(pageSize)
                val reached = page.lastOrNull()?.record?.startedAt ?: since
                if (failFrom?.let { reached >= it } == true) return@MockEngine respondError(HttpStatusCode.ServiceUnavailable)
                val next = (offset + pageSize).takeIf { it < inRange.size }?.toString()
                val output = GetAuthorActivitiesByStart.Output(page, cursor = next)
                respond(AtJson.encodeToString(GetAuthorActivitiesByStart.Output.serializer(), output), headers = json)
            },
        )

    private fun record(start: Instant) =
        ActivityRecord(Sport.RUN, startedAt = start, elapsedTime = 3600, createdAt = Instant.parse("2026-10-01T00:00:00Z"))

    private fun cached(view: ActivityView) =
        FeedItemEntity("timeline", view.uri.value, 0, AtJson.encodeToString(ActivityView.serializer(), view))

    private suspend fun session(): Pair<AppDatabase, SessionClients> {
        val (db, _, clients) = signedInTestSession(http, did = did)
        return db to clients
    }

    private suspend fun logUpload(db: AppDatabase, rkey: String, start: Instant) {
        val json = AtJson.encodeToString(ActivityRecord.serializer(), record(start))
        db.uploads()
            .insert(
                UploadItemEntity(
                    did = did.value,
                    rkey = rkey,
                    batchId = null,
                    kind = UploadItemEntity.KIND_NEW,
                    title = null,
                    sport = Sport.RUN,
                    subSport = null,
                    startedAt = start.toEpochMilliseconds(),
                    queuedAt = 0,
                    recordJson = json,
                ),
            )
    }

    private suspend fun feed(): FeedRepository {
        val (db, _, clients) = signedInTestSession(http, did = did)
        return FeedRepository(db, clients, LocalLikes(), Logger)
    }

    private fun span(start: Instant) = MatchSpan(start, 1.hours, zoneless = false)

    @Test
    fun findsALoggedActivityInEachYearOfALongBatch() = runTest {
        val starts = listOf("2021-03-01T07:00:00Z", "2022-07-15T07:00:00Z", "2023-11-30T07:00:00Z").map(Instant::parse)
        log = starts.mapIndexed { i, start -> view("3k$i", start + 1.minutes) } + view("3kx", Instant.parse("2022-01-01T07:00:00Z"))

        val search = feed().ownActivitiesAround(starts.map(::span))

        assertTrue(search.complete)
        assertEquals(listOf("3k0", "3k1", "3k2"), search.activities.map { it.uri.rkey }, "only near the batch's activities")
        assertEquals(1, queried.size, "one page holds all three years")
    }

    /** What searching around each of [spans] on its own finds. */
    private fun around(spans: List<MatchSpan>) =
        log.filter { view ->
                val start = view.record.startedAt
                spans.any { start >= it.startedAt - 14.hours && start < it.startedAt + it.elapsed + 14.hours }
            }
            .sortedBy { it.record.startedAt }
            .map { it.uri }

    @Test
    fun aLongBatchTakesARequestPerPageOfTheLogAndFindsTheSameMatches() = runTest {
        // An activity every 2 to 4 days for over nine years: hardly any two of their search windows meet.
        val random = Random(7)
        var at = Instant.parse("2015-01-01T07:00:00Z")
        val spans =
            List(1_100) {
                at += 2.days + random.nextInt(48 * 60).minutes
                span(at)
            }
        // The log: a copy of one, one recorded on another device, none, one hours off, in turn, with others on the days between.
        log = spans.flatMapIndexed { i, span ->
            val copy =
                when (i % 4) {
                    0 -> Duration.ZERO
                    1 -> 5.minutes
                    2 -> null
                    else -> 3.hours
                }
            listOfNotNull(copy?.let { view("3ka$i", span.startedAt + it) }, view("3kb$i", span.startedAt + 30.hours))
        }

        val search = feed().ownActivitiesAround(spans)

        assertTrue(search.complete)
        assertEquals(around(spans), search.activities.map { it.uri })
        val pages = (log.size + pageSize - 1) / pageSize
        assertTrue(queried.size <= pages, "${queried.size} requests for $pages pages of the log")
        val matches = ActivityMatcher.matchSpans(spans, search.activities)
        matches.forEachIndexed { i, match ->
            val rkey = (match?.of as? DuplicateOf.Existing)?.activity?.uri?.rkey
            assertEquals("3ka$i".takeIf { i % 4 < 2 }, rkey, "activity $i")
            assertEquals(i % 4 == 0, match?.exactCopy == true, "activity $i")
        }
    }

    @Test
    fun skipsWhatTheLogHoldsBetweenABatchsActivities() = runTest {
        val early = Instant.parse("2016-05-01T07:00:00Z")
        val late = Instant.parse("2024-05-01T07:00:00Z")
        log = (0 until 2_900).map { view("3k$it", early + it.days) } + view("3kz", late)

        val search = feed().ownActivitiesAround(listOf(span(early), span(late)))

        assertTrue(search.complete)
        assertEquals(around(listOf(span(early), span(late))), search.activities.map { it.uri })
        assertEquals(listOf(early - 14.hours - 1.days, late - 14.hours - 1.days), queried, "not the eight years between")
    }

    @Test
    fun aRangesEdgesHoldWhereverAPageEnds() = runTest {
        val first = Instant.parse("2024-01-01T07:00:00Z")
        val second = first + 10.days
        val spans = listOf(span(first), span(second))
        log =
            spans
                .flatMap { span ->
                    val since = span.startedAt - 14.hours
                    val until = span.startedAt + span.elapsed + 14.hours
                    // Three at the same moment, so a page can end among them.
                    listOf(since - 1.milliseconds, since, since, since, span.startedAt, until - 1.milliseconds, until)
                }
                .mapIndexed { i, start -> view("3k$i", start) }

        for (size in 1..log.size + 1) {
            pageSize = size
            queried.clear()
            val search = feed().ownActivitiesAround(spans)
            assertTrue(search.complete, "pages of $size")
            assertEquals(listOf(1, 2, 3, 4, 5, 8, 9, 10, 11, 12).map { "3k$it" }, search.activities.map { it.uri.rkey }, "pages of $size")
        }
    }

    @Test
    fun aLogWithMorePagesThanItReadsIsNotComplete() = runTest {
        val first = Instant.parse("2024-01-01T07:00:00Z")
        val days = (0 until 20).map { first + it.days }
        log = days.mapIndexed { i, start -> view("3k$i", start) }
        pageSize = 2

        val search = feed().ownActivitiesAround(days.map(::span), maxPages = 3)

        assertFalse(search.complete)
        assertFalse(search.localOnly)
        assertEquals(6, search.activities.size)
    }

    /** [view] with its start hidden: the record holds its day's, and the details the exact one. */
    private fun hiddenStart(rkey: String, start: Instant, utcOffset: Int?): ActivityView {
        val shown = view(rkey, start)
        val record = shown.record.copy(startedAt = DetailCategory.localMidnight(start, utcOffset), utcOffset = utcOffset)
        val details = ActivityDetailsRecord(shown.uri, startedAt = start, createdAt = record.createdAt)
        return shown.copy(record = record, details = listOf(DetailsView(Visibility.SELF, record = details)))
    }

    @Test
    fun aHiddenStartTimeIsFoundHoweverLateInItsDay() = runTest {
        val day = Instant.parse("2024-05-01T00:00:00Z")
        for (utcOffset in listOf(null, -720, 840)) {
            for (hour in 0..23) {
                val start = day + hour.hours + 59.minutes
                log = listOf(hiddenStart("3ka", start, utcOffset))

                val search = feed().ownActivitiesAround(listOf(span(start)))

                assertEquals(listOf(start), search.activities.map { it.record.startedAt }, "$start at offset $utcOffset")
                assertTrue(ActivityMatcher.matchSpans(listOf(span(start)), search.activities).single()!!.exactCopy)
            }
        }
    }

    @Test
    fun aHiddenStartTimeOutsideTheRangeIsLeftOut() = runTest {
        // Its day starts within the range, but it started after it.
        val start = Instant.parse("2024-05-01T00:00:00Z")
        log = listOf(hiddenStart("3ka", start + 23.hours, utcOffset = null))

        assertEquals(emptyList(), feed().ownActivitiesAround(listOf(span(start))).activities)
    }

    @Test
    fun aMovedActivityStillWaitingToUploadIsFoundWhereItNowIs() = runTest {
        // The AppView still has it between the batch's two activities; the athlete just moved it onto the second.
        val first = Instant.parse("2024-01-01T07:00:00Z")
        val second = first + 10.days
        log = listOf(view("3ka", first + 5.days))
        val (db, clients) = session()
        OutboxWriter(db, clients, Clock.System).put(Nsid.FEED_ACTIVITY, "3ka", ActivityRecord.serializer(), record(second))

        val search = FeedRepository(db, clients, LocalLikes(), Logger).ownActivitiesAround(listOf(span(first), span(second)))

        assertEquals(listOf(second), search.activities.map { it.record.startedAt })
    }

    @Test
    fun aFailedPageLeavesTheRestToTheDevice() = runTest {
        val early = Instant.parse("2020-05-01T07:00:00Z")
        val late = Instant.parse("2024-05-01T07:00:00Z")
        val later = Instant.parse("2025-05-01T07:00:00Z")
        log = listOf(view("3ka", early), view("3kb", late), view("3kc", later))
        pageSize = 1
        failFrom = Instant.parse("2022-01-01T00:00:00Z")
        val (db, clients) = session()
        // The cached feed holds one of the athlete's activities; the upload log, one saved here.
        db.feed().upsert(listOf(cached(view("3kb", late))))
        logUpload(db, "3kd", later + 5.minutes)

        val search = FeedRepository(db, clients, LocalLikes(), Logger).ownActivitiesAround(listOf(span(early), span(late), span(later)))

        assertFalse(search.complete)
        assertTrue(search.localOnly)
        assertEquals(listOf("3ka", "3kb", "3kd"), search.activities.map { it.uri.rkey }, "the AppView's, then the device's")
        assertEquals(null, search.activities.last().cid, "a logged activity counts as still uploading")
        assertEquals(2, queried.size, "the AppView isn't asked again once it failed")
    }

    @Test
    fun theOutboxCountsWithTheAppViewDown() = runTest {
        val start = Instant.parse("2024-05-01T07:00:00Z")
        failFrom = Instant.DISTANT_PAST
        val (db, clients) = session()
        OutboxWriter(db, clients, Clock.System).put(Nsid.FEED_ACTIVITY, "3ke", ActivityRecord.serializer(), record(start))
        OutboxWriter(db, clients, Clock.System).put(Nsid.FEED_ACTIVITY, "3kf", ActivityRecord.serializer(), record(start + 30.days))

        val search = FeedRepository(db, clients, LocalLikes(), Logger).ownActivitiesAround(listOf(span(start)))

        assertFalse(search.complete)
        assertTrue(search.localOnly)
        assertEquals(listOf("3ke"), search.activities.map { it.uri.rkey }, "only in the batch's window")
    }

    @Test
    fun anActivityTheAppViewAndTheLogBothHoldIsListedOnce() = runTest {
        val start = Instant.parse("2024-05-01T07:00:00Z")
        log = listOf(view("3ka", start))
        val (db, clients) = session()
        logUpload(db, "3ka", start)
        db.feed().upsert(listOf(cached(view("3ka", start))))

        val search = FeedRepository(db, clients, LocalLikes(), Logger).ownActivitiesAround(listOf(span(start)))

        assertTrue(search.complete)
        assertFalse(search.localOnly)
        assertEquals(listOf(Cid("bafyrei3ka")), search.activities.map { it.cid }, "once, as the AppView serves it")
    }

    @Test
    fun othersCachedActivitiesAreLeftOut() = runTest {
        val start = Instant.parse("2024-05-01T07:00:00Z")
        failFrom = Instant.DISTANT_PAST
        val (db, clients) = session()
        val bobDid = Did("did:plc:bob")
        val bob =
            view("3kg", start)
                .copy(
                    uri = AtUri.of(bobDid, Nsid.FEED_ACTIVITY, "3kg"),
                    author = ProfileViewBasic(did = bobDid, handle = Handle("bob.test")),
                )
        db.feed().upsert(listOf(cached(bob)))

        val search = FeedRepository(db, clients, LocalLikes(), Logger).ownActivitiesAround(listOf(span(start)))

        assertEquals(emptyList(), search.activities)
    }

    @Test
    fun windowsMergeOnlyWhereTheyMeet() {
        val first = Instant.parse("2024-01-01T07:00:00Z")
        val daily = (0 until 70).map { span(first + it.days) }
        val later = span(first + 100.days)
        val margin = 14.hours

        val windows = windows(listOf(later) + daily, margin)

        val expected =
            listOf(
                (first - margin)..<(first + 69.days + 1.hours + margin),
                (later.startedAt - margin)..<(later.startedAt + 1.hours + margin),
            )
        assertEquals(expected, windows)
    }

    /** feed/import-duplicates: a file from before the correction is an exact copy where it was recorded, however far it was moved. */
    @Test
    fun aMovedActivityIsFoundWhereItWasRecordedToo() = runTest {
        val recorded = Instant.parse("2000-01-01T00:10:00Z")
        val now = Instant.parse("2024-05-01T07:00:00Z")
        val moved = view("3km", now).let { it.copy(record = it.record.copy(recordedStart = RecordedStart(at = recorded))) }
        log = listOf(moved, view("3kx", now + 30.days))

        for ((file, exact) in listOf(recorded to true, now to true, recorded + 5.minutes to null)) {
            val spans = listOf(span(file), span(now + 60.days))
            val search = feed().ownActivitiesAround(spans)
            assertEquals(listOf("3km"), search.activities.map { it.uri.rkey })
            assertEquals(exact, ActivityMatcher.matchSpans(spans, search.activities).first()?.exactCopy, "a file from $file")
        }
    }

    @Test
    fun aMoveThisDeviceAloneKnowsIsFoundWhereItWasRecorded() = runTest {
        val recorded = Instant.parse("2000-01-01T00:10:00Z")
        failFrom = Instant.DISTANT_PAST
        val (db, clients) = session()
        val moved = record(Instant.parse("2024-05-01T07:00:00Z")).copy(recordedStart = RecordedStart(at = recorded))
        OutboxWriter(db, clients, Clock.System).put(Nsid.FEED_ACTIVITY, "3km", ActivityRecord.serializer(), moved)
        val repository = FeedRepository(db, clients, LocalLikes(), Logger)

        assertEquals(listOf("3km"), repository.ownActivitiesAround(listOf(span(recorded))).activities.map { it.uri.rkey })
        assertEquals(emptyList(), repository.localOwnActivitiesInRange(recorded - 1.days, recorded + 1.days), "a list shows it where it is")
    }
}
