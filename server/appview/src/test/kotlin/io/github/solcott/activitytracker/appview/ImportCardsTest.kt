package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.api.TimelineWalk
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.AthleteSpace
import io.github.solcott.activitytracker.lexicon.app.GetAuthorActivities
import io.github.solcott.activitytracker.lexicon.app.GetImportBatch
import io.github.solcott.activitytracker.lexicon.app.GetTimeline
import io.github.solcott.activitytracker.lexicon.app.ImportCardView
import io.github.solcott.activitytracker.lexicon.app.PostView
import io.github.solcott.activitytracker.lexicon.app.RepostedPostView
import io.github.solcott.activitytracker.lexicon.app.TimelineItem
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.importCards
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import io.ktor.client.HttpClient
import io.ktor.client.statement.bodyAsText
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.jsonObject

/** The timeline's feed position (`feed/timeline-order`) and its import cards (`feed/import-cards`), read back through the API. */
class ImportCardsTest : ModerationTestBase() {
    /** Indexing stamps rows with the wall clock, so every post time here is relative to it. */
    private val now = Clock.System.now()
    private val batch = "3m5abcdefghij"
    private val otherBatch = "3m5bbcdefghij"
    private val dan = "did:plc:dan"

    /**
     * [author] posts [rkey]: a ride that started [ago] before [now] and lasted an hour, posted [postedAgo] before [now], at [tier], in
     * [importBatch], with [extra] JSON fields.
     */
    @Suppress("LongParameterList") // What each test varies.
    private fun ride(
        author: String,
        rkey: String,
        ago: Duration,
        postedAgo: Duration = Duration.ZERO,
        tier: String = Visibility.PUBLIC,
        importBatch: String? = null,
        sport: String = "ride",
        extra: String = "",
    ) {
        val json =
            """{"sport":"$sport","startedAt":"${now - ago}","elapsedTime":3600,"createdAt":"${now - postedAgo}"""" +
                importBatch?.let { ""","importBatch":"$it"""" }.orEmpty() +
                extra +
                "}"
        if (tier == Visibility.PUBLIC) {
            commit(author, Nsid.FEED_ACTIVITY, rkey, json)
        } else {
            runBlocking {
                indexer.spaceWrite(
                    SpaceUri.of(Did(author), Nsid.SPACE_ATHLETE, tier),
                    Nsid.FEED_ACTIVITY,
                    rkey,
                    "bafy$rkey",
                    AtJson.parseToJsonElement(json).jsonObject,
                )
            }
        }
    }

    /** Alice imports [count] old rides a minute ago, a year back and a day apart, in [importBatch], each rkey [prefix] + its index. */
    private fun importHistory(count: Int, prefix: String = "3kh", importBatch: String = batch, tier: String = Visibility.PUBLIC) =
        repeat(count) { i ->
            ride(
                alice,
                "$prefix${i.toString().padStart(3, '0')}",
                ago = 365.days - i.days,
                postedAgo = 1.minutes,
                tier = tier,
                importBatch = importBatch,
            )
        }

    private fun interactionsWrite(author: String, collection: String, subject: String) = runBlocking {
        indexer.spaceWrite(
            SpaceUri.of(Did(author), Nsid.SPACE_ATHLETE, AthleteSpace.INTERACTIONS),
            collection,
            subject,
            "bafy$subject",
            AtJson.parseToJsonElement("""{"subject":"$subject","createdAt":"2026-10-21T09:00:00Z"}""").jsonObject,
        )
    }

    private suspend fun HttpClient.feed(viewer: String, query: String = ""): GetTimeline.Output =
        query(GetTimeline.method, viewer, "?limit=50$query")

    /** The timeline as rkeys, and `card:<batch>` for a card. */
    private suspend fun HttpClient.items(viewer: String, query: String = ""): List<String> =
        feed(viewer, query).feed.map {
            when (it) {
                is ActivityView -> it.uri.rkey!!
                is ImportCardView -> "card:${it.batch}"
                is PostView -> "post:${it.uri.rkey}"
                is RepostedPostView -> "repost:${it.post.uri.rkey}"
                is TimelineItem.Unknown -> "unknown"
            }
        }

    private suspend fun HttpClient.card(viewer: String): ImportCardView = feed(viewer).importCards.single()

    private fun setUp() {
        profile(alice)
        profile(bob)
        follow(bob, alice)
    }

    @Test
    fun recentActivitiesSortByPostTime() = testApplication {
        start()
        setUp()
        ride(alice, "3kb", ago = 2.hours, postedAgo = 1.hours - 1.minutes)
        ride(alice, "3ka", ago = 4.days, postedAgo = 1.hours)
        ride(alice, "3kc", ago = 400.days)
        assertEquals(listOf("3kb", "3ka", "3kc"), client.items(bob), "a late sync surfaces, a 2019 import sinks")
    }

    @Test
    fun oldActivitiesSortByWhenTheyEnded() = testApplication {
        start()
        setUp()
        ride(alice, "3kd", ago = 300.days)
        ride(alice, "3kc", ago = 200.days, postedAgo = 1.minutes)
        ride(alice, "3ke", ago = 100.days, postedAgo = 2.minutes)
        ride(alice, "3kf", ago = 1.hours, postedAgo = 10.minutes)
        assertEquals(listOf("3kf", "3ke", "3kc", "3kd"), client.items(bob), "out of save order, by end time")
    }

    @Test
    fun futurePostTimeIsCapped() = testApplication {
        start()
        setUp()
        ride(alice, "3ka", ago = 1.hours, postedAgo = -30.days)
        // Posted after 3ka was indexed, so above it only if 3ka's future post time was capped.
        ride(alice, "3kb", ago = 30.minutes, postedAgo = now - Clock.System.now())
        assertEquals(listOf("3kb", "3ka"), client.items(bob), "a future createdAt is capped at index time")
    }

    @Test
    fun noElapsedTimeEndsAtTheStart() = testApplication {
        start()
        setUp()
        commit(alice, Nsid.FEED_ACTIVITY, "3ka", """{"sport":"run","startedAt":"${now - 400.days}","elapsedTime":0,"createdAt":"$now"}""")
        ride(alice, "3kb", ago = 400.days - 30.minutes)
        assertEquals(listOf("3kb", "3ka"), client.items(bob))
    }

    @Test
    fun combiningDoesNotResurfaceAnOldActivity() = testApplication {
        start()
        setUp()
        ride(alice, "3kn", ago = 1.hours)
        ride(alice, "3ko", ago = 365.days, postedAgo = 364.days)
        ride(alice, "3kp", ago = 365.days)
        ride(
            alice,
            "3kq",
            ago = 365.days,
            extra = ""","combined":{"members":["${activityUri(alice, "3ko")}","${activityUri(alice, "3kp")}"],"sources":[]}""",
        )
        assertEquals(listOf("3kn", "3kq"), client.items(bob), "the combined ride stays a year back")
    }

    @Test
    fun profilesListByStart() = testApplication {
        start()
        setUp()
        ride(alice, "3ka", ago = 10.days, postedAgo = 9.days)
        ride(alice, "3kb", ago = 400.days)
        ride(alice, "3kc", ago = 5.days, postedAgo = 4.days)
        ride(alice, "3kd", ago = 401.days, postedAgo = 1.minutes)
        importHistory(10)
        val firstPage = client.query(GetAuthorActivities.method, bob, "?actor=$alice&limit=7")
        val secondPage = client.query(GetAuthorActivities.method, bob, "?actor=$alice&limit=7&cursor=${firstPage.cursor}")
        val all = (firstPage.activities + secondPage.activities).map { it.uri.rkey!! }
        val expected = listOf("3kc", "3ka") + (9 downTo 0).map { "3kh00$it" } + listOf("3kb", "3kd")
        assertEquals(expected, all, "newest started first, never collapsed, no gaps")
    }

    @Test
    fun aBigImportCollapsesIntoOneCard() = testApplication {
        start()
        setUp()
        ride(alice, "3ka", ago = 2.days, postedAgo = 2.days)
        importHistory(40)
        ride(alice, "3kz", ago = 1.days, importBatch = batch)
        assertEquals(listOf("3kz", "card:$batch", "3ka"), client.items(bob), "the recent one stays on its own")
        val card = client.card(bob)
        assertEquals(40, card.count)
        assertEquals(listOf("ride" to 40L), card.sports.map { it.sport to it.count })
        assertEquals((now - 365.days).toEpochMilliseconds(), card.earliestStartedAt.toEpochMilliseconds())
        assertEquals((now - 326.days).toEpochMilliseconds(), card.latestStartedAt.toEpochMilliseconds())
    }

    @Test
    fun aSmallImportStaysUncollapsed() = testApplication {
        start()
        setUp()
        importHistory(4)
        assertEquals((3 downTo 0).map { "3kh00$it" }, client.items(bob))
    }

    @Test
    fun theThresholdCountsWhatTheViewerMaySee() = testApplication {
        start()
        setUp()
        profile(carol)
        follow(carol, alice)
        follow(alice, carol)
        importHistory(3, prefix = "3kp", importBatch = batch)
        importHistory(3, prefix = "3km", importBatch = batch, tier = Visibility.MUTUALS)
        assertEquals(listOf("card:$batch"), client.items(carol), "a mutual sees 6")
        assertEquals(6, client.card(carol).count)
        assertEquals((2 downTo 0).map { "3kp00$it" }, client.items(bob), "a follower sees only the 3 public ones")
    }

    @Test
    fun privateActivitiesNeverReachTheCard() = testApplication {
        start()
        setUp()
        importHistory(30, prefix = "3kp")
        repeat(10) { i ->
            ride(
                alice,
                "3ks${i.toString().padStart(3, '0')}",
                ago = 200.days,
                tier = Visibility.SELF,
                importBatch = batch,
                sport = "run",
                extra = ""","distance":5000""",
            )
        }
        val card = client.card(bob)
        assertEquals(30, card.count)
        assertEquals(listOf("ride"), card.sports.map { it.sport })
        assertNull(card.distance, "only the private runs had distances")
        assertEquals(40, client.card(alice).count, "alice sees her own")
        assertEquals(50_000, client.card(alice).distance)
    }

    @Test
    fun aDistanceSharedNarrowerIsLeftOut() = testApplication {
        start()
        setUp()
        importHistory(4, prefix = "3kp")
        ride(alice, "3kd", ago = 200.days, postedAgo = 1.minutes, importBatch = batch, extra = ""","distance":7000""")
        // Its distance shared only with followers: the public record has none, its followers' details do.
        ride(alice, "3ke", ago = 201.days, postedAgo = 1.minutes, importBatch = batch)
        runBlocking {
            indexer.spaceWrite(
                SpaceUri.of(Did(alice), Nsid.SPACE_ATHLETE, Visibility.FOLLOWERS),
                Nsid.FEED_ACTIVITY_DETAILS,
                "3ke",
                "bafy3ked",
                AtJson.parseToJsonElement(
                        """{"activity":"${activityUri(alice, "3ke")}","distance":9000,"createdAt":"2026-10-05T08:00:00Z"}""",
                    )
                    .jsonObject,
            )
        }
        assertEquals(6, client.card(bob).count)
        assertEquals(7000, client.card(bob).distance, "only the records' own distances count")
    }

    @Test
    fun cardsCarryRoutesFromTheLatestStarted() = testApplication {
        start()
        setUp()
        repeat(6) { i -> ride(alice, "3kr00$i", ago = 100.days - i.days, importBatch = batch, extra = ""","polyline":"route$i"""") }
        assertEquals(listOf("route5", "route4", "route3", "route2"), client.card(bob).routes?.map { it.polyline })
    }

    @Test
    fun filteredTimelinesDoNotCollapse() = testApplication {
        start()
        setUp()
        importHistory(6)
        assertEquals((5 downTo 0).map { "3kh00$it" }, client.items(bob, "&type=ride"))
    }

    @Test
    fun cardsPageWithoutGapsOrDuplicates() = testApplication {
        start()
        setUp()
        repeat(10) { i -> ride(alice, "3ka${i.toString().padStart(2, '0')}", ago = 3.days, postedAgo = (i + 1).hours) }
        importHistory(20)
        repeat(10) { i -> ride(alice, "3kb${i.toString().padStart(2, '0')}", ago = 300.days - i.days) }
        val seen = mutableListOf<String>()
        var cursor: String? = null
        do {
            val page = client.query(GetTimeline.method, bob, "?limit=4" + cursor?.let { "&cursor=$it" }.orEmpty())
            seen +=
                page.feed.map {
                    when (it) {
                        is ActivityView -> it.uri.rkey!!
                        is ImportCardView -> "card"
                        is PostView -> "post:${it.uri.rkey}"
                        is RepostedPostView -> "repost:${it.post.uri.rkey}"
                        is TimelineItem.Unknown -> "unknown"
                    }
                }
            cursor = page.cursor
        } while (cursor != null)
        val expected = listOf("card") + (0 until 10).map { "3ka${it.toString().padStart(2, '0')}" } + (9 downTo 0).map { "3kb0$it" }
        assertEquals(expected, seen)
    }

    @Test
    fun mutedAndBlockedAthletesHaveNoCard() = testApplication {
        start()
        setUp()
        profile(carol)
        follow(carol, alice)
        importHistory(6)
        interactionsWrite(bob, Nsid.GRAPH_MUTE, alice)
        interactionsWrite(alice, Nsid.GRAPH_BLOCK, carol)
        assertEquals(emptyList(), client.items(bob))
        assertEquals(emptyList(), client.items(carol))
    }

    @Test
    fun takenDownActivitiesAreNotCounted() = testApplication {
        start()
        setUp()
        importHistory(5)
        label(activityUri(alice, "3kh000"), "!takedown")
        assertEquals((4 downTo 1).map { "3kh00$it" }, client.items(bob), "4 left: no card")
    }

    @Test
    fun malformedBatchesAreIgnored() = testApplication {
        start()
        setUp()
        importHistory(6, importBatch = "not-a-tid")
        assertEquals((5 downTo 0).map { "3kh00$it" }, client.items(bob))
    }

    @Test
    fun twoBatchesGetTwoCards() = testApplication {
        start()
        setUp()
        importHistory(5, prefix = "3kh", importBatch = batch)
        importHistory(5, prefix = "3ki", importBatch = otherBatch)
        assertEquals(setOf("card:$batch", "card:$otherBatch"), client.items(bob).toSet())
    }

    /** The whole timeline as items, read [limit] at a time with its cursor until the end. */
    private suspend fun HttpClient.walk(viewer: String, limit: Int): List<String> {
        val seen = mutableListOf<String>()
        var cursor: String? = null
        do {
            val page = query(GetTimeline.method, viewer, "?limit=$limit" + cursor?.let { "&cursor=$it" }.orEmpty())
            seen +=
                page.feed.map {
                    when (it) {
                        is ActivityView -> it.uri.rkey!!
                        is ImportCardView -> "card:${it.batch}:${it.count}"
                        is PostView -> "post:${it.uri.rkey}"
                        is RepostedPostView -> "repost:${it.post.uri.rkey}"
                        is TimelineItem.Unknown -> "unknown"
                    }
                }
            cursor = page.cursor
        } while (cursor != null)
        return seen
    }

    /**
     * Batches split across pages, cards on page edges and tied with each other, a batch the viewer may see only part of, one a takedown
     * brings under the threshold, members and recordings inside a batch, and a muted importer: every page size walks the same timeline as
     * one page holding all of it, for each kind of viewer (timeline-at-scale D2).
     */
    @Test
    fun pagedWalksMatchOnePage() = testApplication {
        start()
        setUp()
        profile(carol)
        profile(dan)
        follow(carol, alice)
        follow(alice, carol)
        follow(bob, dan)
        follow(carol, dan)
        val third = "3m5cbcdefghij"
        // A: 12 public and 3 Mutuals rides, posted a minute ago, with a recording of one of them.
        importHistory(12, prefix = "3ka", importBatch = batch)
        importHistory(3, prefix = "3km", importBatch = batch, tier = Visibility.MUTUALS)
        ride(
            alice,
            "3kar",
            ago = 365.days,
            postedAgo = 1.minutes,
            importBatch = batch,
            extra = ""","recordingOf":"${activityUri(alice, "3ka000")}"""",
        )
        // B: 4 public and 2 Followers rides, posted at the same moment as A, so the two cards tie on position.
        importHistory(4, prefix = "3kb", importBatch = otherBatch)
        importHistory(2, prefix = "3kf", importBatch = otherBatch, tier = Visibility.FOLLOWERS)
        // C: 5 rides posted 3 days ago, one taken down, so 4 count and no card.
        repeat(5) { i -> ride(alice, "3kc00$i", ago = 200.days - i.days, postedAgo = 3.days, importBatch = third) }
        label(activityUri(alice, "3kc000"), "!takedown")
        // Two of A's rides combined into one recent activity: members, not counted.
        ride(
            alice,
            "3kd",
            ago = 2.days,
            extra = ""","combined":{"members":["${activityUri(alice, "3ka001")}","${activityUri(alice, "3ka002")}"],"sources":[]}""",
        )
        // Recent rides around the cards' positions.
        repeat(8) { i -> ride(alice, "3kn00$i", ago = (i + 1).days, postedAgo = i.days + 30.minutes) }
        // Dan imports 6, which carol mutes.
        repeat(6) { i -> ride(dan, "3kv00$i", ago = 300.days - i.days, postedAgo = 2.days, importBatch = batch) }
        interactionsWrite(carol, Nsid.GRAPH_MUTE, dan)
        for (viewer in listOf(alice, bob, carol)) {
            val whole = client.walk(viewer, 100)
            assertTrue(whole.any { it.startsWith("card:") }, "$viewer sees a card: $whole")
            // Both of TimelineWalk's reads, the walk over every activity and per author (timeline-at-scale D5).
            for (perAuthor in listOf(false, true)) {
                TimelineWalk.forced = perAuthor
                try {
                    for (limit in 1..7) assertEquals(whole, client.walk(viewer, limit), "$viewer, $limit a page, per author $perAuthor")
                } finally {
                    TimelineWalk.forced = null
                }
            }
        }
        assertEquals(1, client.walk(bob, 100).count { it.startsWith("card:$otherBatch:6") }, "bob sees B's Followers rides")
        assertEquals(
            listOf("card:$batch:10", "card:$batch:6"),
            client.walk(bob, 100).filter { it.startsWith("card:$batch") },
            "A less members",
        )
        assertEquals(listOf("card:$batch:13"), client.walk(carol, 100).filter { it.startsWith("card:$batch") }, "a mutual, who muted dan")
    }

    /**
     * Two follow records of one athlete and a follow of oneself count each author once: counted twice, they raised the per-author read's
     * floor above rows the page needed, so pages came short and the timeline ended early (timeline-at-scale D5).
     */
    @Test
    fun aDuplicateFollowDoesntEndTheTimelineEarly() = testApplication {
        start()
        setUp()
        profile(carol)
        follow(carol, alice)
        commit(carol, Nsid.GRAPH_FOLLOW, "3kfdup", """{"subject":"$alice","createdAt":"2026-10-02T09:00:00Z"}""")
        follow(carol, carol)
        // Alice rides every day; carol twice, between alice's second and fourth, so carol's second ride would be the floor.
        for (day in 1..10) ride(alice, "3ma${day.toString().padStart(2, '0')}", ago = day.days, postedAgo = day.days - 1.hours)
        ride(carol, "3mc01", ago = 2.days + 12.hours, postedAgo = 2.days + 11.hours)
        ride(carol, "3mc02", ago = 3.days + 12.hours, postedAgo = 3.days + 11.hours)
        val whole = client.walk(carol, 100)
        assertEquals(12, whole.size, "every ride: $whole")
        for (perAuthor in listOf(false, true)) {
            TimelineWalk.forced = perAuthor
            try {
                for (limit in 1..7) assertEquals(whole, client.walk(carol, limit), "$limit a page, per author $perAuthor")
            } finally {
                TimelineWalk.forced = null
            }
        }
    }

    /**
     * Viewers following one athlete with rides, one without and several, authors tied on position across page edges, a block, a mute, a
     * Mutuals ride behind a one-way follow and a batch collapsed into a card: the per-author read and the walk over every activity give the
     * same pages at every size (timeline-at-scale D5).
     */
    @Test
    fun perAuthorWalkMatchesTheWalkOverEveryActivity() = testApplication {
        start()
        setUp()
        val fay = "did:plc:fay"
        val gus = "did:plc:gus"
        for (did in listOf(carol, dan, fay, gus)) profile(did)
        for (subject in listOf(alice, dan, fay, gus)) follow(carol, subject)
        follow(alice, carol)
        importHistory(6)
        // Alice and dan ride at the same moments, so their rides tie on position wherever a page ends.
        repeat(6) { i ->
            ride(alice, "3ma00$i", ago = (i + 1).days, postedAgo = i.hours)
            ride(dan, "3md00$i", ago = (i + 1).days, postedAgo = i.hours)
        }
        ride(alice, "3mam", ago = 3.hours, tier = Visibility.MUTUALS)
        // Dan doesn't follow carol back, so his Mutuals ride isn't hers.
        ride(dan, "3mdm", ago = 3.hours, tier = Visibility.MUTUALS)
        repeat(3) { i -> ride(fay, "3mf00$i", ago = (i + 1).days) }
        repeat(3) { i -> ride(gus, "3mg00$i", ago = (i + 1).days) }
        interactionsWrite(carol, Nsid.GRAPH_MUTE, fay)
        interactionsWrite(gus, Nsid.GRAPH_BLOCK, carol)
        for (viewer in listOf(alice, bob, carol)) {
            val whole = client.walk(viewer, 100)
            for (perAuthor in listOf(false, true)) {
                TimelineWalk.forced = perAuthor
                try {
                    for (limit in 1..7) assertEquals(whole, client.walk(viewer, limit), "$viewer, $limit a page, per author $perAuthor")
                } finally {
                    TimelineWalk.forced = null
                }
            }
        }
        val carols = client.walk(carol, 100)
        assertTrue("3mam" in carols && "3mdm" !in carols, "a mutual's Mutuals ride, not a one-way follow's: $carols")
        assertTrue(carols.none { it.startsWith("3mf") || it.startsWith("3mg") }, "muted and blocking athletes left out: $carols")
        assertTrue("card:$batch:6" in carols && (0..5).all { "3ma00$it" in carols && "3md00$it" in carols }, "$carols")
        assertTrue(client.walk(alice, 100).none { it.startsWith("3md") }, "alice follows only carol, who posts nothing: her own")
        assertTrue("3mam" !in client.walk(bob, 100), "bob follows alice one way")
    }

    /**
     * Each followed athlete's newest rows are ones the viewer isn't shown (Only me, Mutuals behind a one-way follow, labelled, a muted
     * athlete's, combined members, a recording), so a floor guessed from each athlete's newest rows by tier alone lands above rows the page
     * needs: the per-author read still gives the walk's pages at every size, down to the end of the timeline (timeline-p95 D2).
     */
    @Test
    fun aFloorGuessedTooHighStillFillsEveryPage() = testApplication {
        start()
        setUp()
        val fay = "did:plc:fay"
        for (did in listOf(carol, dan, fay)) profile(did)
        for (subject in listOf(alice, dan, fay)) follow(carol, subject)
        commit(carol, Nsid.GRAPH_FOLLOW, "3kfdup", """{"subject":"$dan","createdAt":"2026-10-02T09:00:00Z"}""")
        follow(carol, carol)
        follow(alice, carol)
        // Older rides carol sees, a day apart, interleaved across the three athletes and her own.
        repeat(4) { i ->
            ride(alice, "3ma0$i", ago = (10 + 4 * i).days, postedAgo = (10 + 4 * i).days)
            ride(dan, "3md0$i", ago = (11 + 4 * i).days, postedAgo = (11 + 4 * i).days)
            ride(carol, "3mc0$i", ago = (12 + 4 * i).days, postedAgo = (12 + 4 * i).days)
        }
        // Newer rides on top that carol isn't shown.
        repeat(3) { i -> ride(alice, "3mas$i", ago = (i + 1).hours, tier = Visibility.SELF) }
        ride(alice, "3mal", ago = 5.hours)
        label(activityUri(alice, "3mal"), "!hide")
        ride(alice, "3mar", ago = 6.hours, extra = ""","recordingOf":"${activityUri(alice, "3ma00")}"""")
        repeat(3) { i -> ride(dan, "3mdm$i", ago = (i + 1).hours, tier = Visibility.MUTUALS) }
        ride(dan, "3mdx", ago = 3.days)
        ride(dan, "3mdy", ago = 3.days + 1.hours)
        val members = listOf("3mdx", "3mdy").joinToString(",") { "\"${activityUri(dan, it)}\"" }
        ride(dan, "3mdc", ago = 9.days, extra = ""","combined":{"members":[$members],"sources":[]}""")
        repeat(5) { i -> ride(fay, "3mf0$i", ago = (i + 1).hours) }
        interactionsWrite(carol, Nsid.GRAPH_MUTE, fay)
        val whole = client.walk(carol, 100)
        val shown = (0..3).flatMap { listOf("3ma0$it", "3md0$it", "3mc0$it") } + "3mdc"
        assertEquals(shown.toSet(), whole.toSet(), "only the older rides: $whole")
        for (perAuthor in listOf(false, true)) {
            TimelineWalk.forced = perAuthor
            try {
                for (limit in 1..14) assertEquals(whole, client.walk(carol, limit), "$limit a page, per author $perAuthor")
            } finally {
                TimelineWalk.forced = null
            }
        }
    }

    @Test
    fun theBatchQueryListsTheWholeBatchByStart() = testApplication {
        start()
        setUp()
        importHistory(8)
        ride(alice, "3kz", ago = 1.days, importBatch = batch)
        ride(alice, "3ky", ago = 2.days, importBatch = batch, tier = Visibility.SELF)
        ride(alice, "3kx", ago = 3.days, importBatch = otherBatch)
        val first = client.query(GetImportBatch.method, bob, "?actor=$alice&batch=$batch&limit=5")
        val second = client.query(GetImportBatch.method, bob, "?actor=$alice&batch=$batch&limit=5&cursor=${first.cursor}")
        val expected = listOf("3kz") + (7 downTo 0).map { "3kh00$it" }
        assertEquals(expected, (first.activities + second.activities).map { it.uri.rkey!! }, "recent included, private left out")
        assertEquals(emptyList(), client.query(GetImportBatch.method, bob, "?actor=$alice&batch=3m5zzzzzzzzzz").activities)
        assertEquals(emptyList(), client.query(GetImportBatch.method, bob, "?actor=$alice&batch=nope").activities)
        val unknown = client.raw(GetImportBatch.method.nsid, bob, "?actor=did:plc:nobody&batch=$batch")
        assertTrue("ActorNotFound" in unknown.bodyAsText())
    }
}
