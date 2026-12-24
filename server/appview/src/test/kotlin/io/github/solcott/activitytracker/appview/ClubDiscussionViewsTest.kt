package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.api.PrivateMediaTokens
import io.github.solcott.activitytracker.appview.api.SpaceBlobs
import io.github.solcott.activitytracker.appview.db.ClubMembers
import io.github.solcott.activitytracker.appview.db.Comments
import io.github.solcott.activitytracker.appview.db.SpaceSync
import io.github.solcott.activitytracker.appview.index.upsertClubPin
import io.github.solcott.activitytracker.appview.index.upsertClubThread
import io.github.solcott.activitytracker.atproto.xrpc.XrpcBytes
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityMediaView
import io.github.solcott.activitytracker.lexicon.app.AthleteSpace
import io.github.solcott.activitytracker.lexicon.app.ClubThreadEmbedView
import io.github.solcott.activitytracker.lexicon.app.GetComments
import io.github.solcott.activitytracker.lexicon.app.GetLikes
import io.github.solcott.activitytracker.lexicon.app.GetThread
import io.github.solcott.activitytracker.lexicon.app.GetThreads
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.http.encodeURLParameter
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

/** Club discussions served per viewer (clubs/club-discussions): who reads them, their order, counts, embeds and photos. */
class ClubDiscussionViewsTest : ClubFixture() {
    private val discussion = SpaceUri.of(Did(CLUB), Nsid.SPACE_CLUB_DISCUSSION, "self")

    /** Lone Peak Riders: alice owns it, bob and dave are members, carol only when [carolJoins]; its discussion space is synced. */
    private fun riders(membersShown: Boolean = false, carolJoins: Boolean = false) {
        listOf(alice, bob, carol, DAVE).forEach(::profile)
        club(
            CLUB,
            "Lone Peak Riders",
            membersShown = membersShown,
            memberships =
                mapOf(alice to listOf("owner", "member"), bob to listOf("member"), DAVE to listOf("member")) +
                    if (carolJoins) mapOf(carol to listOf("member")) else emptyMap(),
        )
        transaction(db) {
            SpaceSync.insert {
                it[space] = discussion.value
                it[authorityDid] = CLUB
                it[nextAttemptAt] = now
                it[createdAt] = now
            }
        }
    }

    private fun threadUri(author: String, rkey: String) = "at://$author/${Nsid.CLUB_THREAD}/$rkey"

    /** [author]'s thread [rkey], indexed [minutesIn] minutes after the fixture's start. */
    private fun thread(author: String, rkey: String, minutesIn: Int = 0, text: String = "Meet at the trailhead", extra: String = "") =
        transaction(db) {
            upsertClubThread(
                discussion,
                Did(author),
                rkey,
                "bafy$rkey",
                json(
                    """{"${'$'}type":"${Nsid.CLUB_THREAD}","title":"Thread $rkey","text":"$text",""" +
                        """"createdAt":"2026-10-14T07:00:00Z"$extra}""",
                ),
                now + minutesIn * 60_000L,
            )
        }

    /** [author]'s comment [rkey] on the thread, indexed [minutesIn] minutes after the fixture's start. */
    private fun threadComment(author: String, rkey: String, thread: String, minutesIn: Int, extra: String = "") {
        clock.now = Instant.fromEpochMilliseconds(now) + minutesIn.minutes
        runBlocking {
            indexer.discussionWrite(
                discussion,
                Did(author),
                Nsid.FEED_COMMENT,
                rkey,
                "bafy$rkey",
                json(
                    """{"${'$'}type":"${Nsid.FEED_COMMENT}","subject":{"uri":"$thread","cid":"bafythread"},"text":"I'm in",""" +
                        """"createdAt":"2026-10-14T08:00:00Z"$extra}""",
                ),
            )
        }
    }

    private fun threadLike(author: String, rkey: String, subject: String) = runBlocking {
        indexer.discussionWrite(
            discussion,
            Did(author),
            Nsid.FEED_LIKE,
            rkey,
            "bafy$rkey",
            json(
                """{"${'$'}type":"${Nsid.FEED_LIKE}","subject":{"uri":"$subject","cid":"bafythread"},"createdAt":"2026-10-14T08:00:00Z"}""",
            ),
        )
    }

    private fun pin(rkey: String, subject: String, kind: String, minutesIn: Int) =
        transaction(db) {
            upsertClubPin(
                Did(CLUB),
                rkey,
                json(
                    """{"${'$'}type":"${Nsid.CLUB_PIN}","subject":{"uri":"$subject","cid":"bafythread"},"kind":"$kind",""" +
                        """"createdAt":"2026-10-14T09:00:00Z"}""",
                ),
                now + minutesIn * 60_000L,
            )
        }

    private fun block(author: String, subject: String) =
        commit(
            author,
            Nsid.BSKY_GRAPH_BLOCK,
            "3kb${subject.last()}",
            """{"${'$'}type":"app.bsky.graph.block","subject":"$subject","createdAt":"2026-10-14T07:00:00Z"}""",
        )

    private suspend fun HttpClient.threads(viewer: String, query: String = ""): GetThreads.Output {
        val response = query(Nsid.CLUB_GET_THREADS, "club=$CLUB$query", viewer)
        assertEquals(HttpStatusCode.OK, response.status, response.bodyAsText())
        return decode(response.bodyAsText(), GetThreads.Output.serializer())
    }

    private suspend fun HttpClient.thread(viewer: String, uri: String) =
        query(Nsid.CLUB_GET_THREAD, "uri=${uri.encodeURLParameter()}", viewer)

    private suspend fun HttpClient.comments(viewer: String, uri: String) =
        decode(
            query(Nsid.FEED_GET_COMMENTS, "uri=${uri.encodeURLParameter()}", viewer).bodyAsText(),
            GetComments.Output.serializer(),
        )

    private fun GetThreads.Output.rkeys() = threads.map { it.uri.rkey.orEmpty() }

    @Test
    fun aThreadsCommentsServeNoMentions() = testApplication {
        application { appView(config, db, verifier) }
        riders()
        thread(alice, "3t1")
        val mention = """{"${'$'}type":"${Nsid.BSKY_RICHTEXT_FACET}#mention","did":"$alice"}"""
        val facets = ""","facets":[{"index":{"byteStart":0,"byteEnd":3},"features":[$mention]}]"""
        commit(alice, Nsid.ACTOR_PROFILE, "self", """{"mentionPolicy":"public","createdAt":"2026-10-01T00:00:00Z"}""")
        threadComment(bob, "3c1", threadUri(alice, "3t1"), minutesIn = 1, extra = facets)
        assertNull(client.comments(alice, threadUri(alice, "3t1")).comments.single().facets, "clubs don't take mentions yet")
        val stored = transaction(db) { Comments.selectAll().single()[Comments.facets] }
        assertTrue(alice in assertNotNull(stored), "but they're kept")
    }

    @Test
    fun membersReadAMembersOnlyClubsDiscussionsAndOthersDont() = testApplication {
        application { appView(config, db, verifier) }
        riders()
        thread(bob, "3t1")
        threadComment(alice, "3c1", threadUri(bob, "3t1"), minutesIn = 1)

        assertEquals(listOf("3t1"), client.threads(alice).rkeys())
        assertEquals(HttpStatusCode.Forbidden, client.query(Nsid.CLUB_GET_THREADS, "club=$CLUB", carol).status)
        val single = client.thread(carol, threadUri(bob, "3t1"))
        assertEquals(HttpStatusCode.BadRequest, single.status)
        assertTrue(single.bodyAsText().contains("NotFound"))
        // Its comments and likes are as hidden as it is.
        assertTrue(
            client
                .query(Nsid.FEED_GET_COMMENTS, "uri=${threadUri(bob, "3t1").encodeURLParameter()}", carol)
                .bodyAsText()
                .contains("NotFound"),
        )
        assertTrue(
            client.query(Nsid.FEED_GET_LIKES, "uri=${threadUri(bob, "3t1").encodeURLParameter()}", carol).bodyAsText().contains("NotFound"),
        )
        assertEquals(listOf("3c1"), client.comments(bob, threadUri(bob, "3t1")).comments.map { it.uri.rkey })

        // A member who left reads them no more.
        transaction(db) { ClubMembers.deleteWhere { (clubDid eq CLUB) and (memberDid eq bob) } }
        assertEquals(HttpStatusCode.Forbidden, client.query(Nsid.CLUB_GET_THREADS, "club=$CLUB", bob).status)
    }

    @Test
    fun aClubThatShowsItsMembersStillKeepsItsDiscussionsToMembers() = testApplication {
        application { appView(config, db, verifier) }
        riders(membersShown = true)
        thread(bob, "3t1")
        assertEquals(HttpStatusCode.Forbidden, client.query(Nsid.CLUB_GET_THREADS, "club=$CLUB", carol).status)
        assertEquals(HttpStatusCode.BadRequest, client.thread(carol, threadUri(bob, "3t1")).status, "as unknown as to any non-member")
        assertEquals(listOf("3t1"), client.threads(bob).rkeys())
    }

    @Test
    fun blockedAndMutedAuthorsAndCommentersAreLeftOutAndCountsMatchTheComments() = testApplication {
        application { appView(config, db, verifier) }
        riders()
        val t1 = threadUri(alice, "3t1")
        thread(alice, "3t1")
        thread(DAVE, "3t2", minutesIn = 1)
        thread(bob, "3t3", minutesIn = 2)
        (1..3).forEach { threadComment(bob, "3cb$it", t1, minutesIn = 3 + it) }
        threadComment(DAVE, "3cd1", t1, minutesIn = 7)
        threadLike(bob, "3lb", t1)
        threadLike(DAVE, "3ld", t1)
        // Alice blocks dave and mutes bob.
        block(alice, DAVE)
        mute(alice, bob)

        val forAlice = client.threads(alice)
        assertEquals(listOf("3t1"), forAlice.rkeys(), "dave's thread is hidden by the block, bob's by the mute")
        val mine = forAlice.threads.single()
        assertEquals(0L, mine.replyCount, "muted and blocked commenters' comments aren't counted")
        assertEquals(1L, mine.likeCount, "bob's like counts, as on an activity; dave's doesn't")
        assertEquals(mine.replyCount, client.comments(alice, t1).comments.size.toLong())

        // Bob sees every thread, but not dave's comment or like on alice's, since alice blocked dave (a block hides them from the
        // thread's author's thread for everyone, as on an activity); the counts match the comments he pages through.
        val forBob = client.threads(bob)
        assertEquals(setOf("3t1", "3t2", "3t3"), forBob.rkeys().toSet())
        val counted = forBob.threads.first { it.uri.rkey == "3t1" }
        assertEquals(3L, counted.replyCount)
        assertEquals(1L, counted.likeCount)
        assertTrue(client.comments(bob, t1).comments.none { it.author.did.value == DAVE })
        val first =
            decode(
                client.query(Nsid.FEED_GET_COMMENTS, "uri=${t1.encodeURLParameter()}&limit=3", bob).bodyAsText(),
                GetComments.Output.serializer(),
            )
        val second =
            decode(
                client
                    .query(
                        Nsid.FEED_GET_COMMENTS,
                        "uri=${t1.encodeURLParameter()}&limit=3&cursor=${first.cursor!!.encodeURLParameter()}",
                        bob,
                    )
                    .bodyAsText(),
                GetComments.Output.serializer(),
            )
        assertEquals(counted.replyCount, (first.comments + second.comments).map { it.uri }.toSet().size.toLong())
        val likers =
            decode(client.query(Nsid.FEED_GET_LIKES, "uri=${t1.encodeURLParameter()}", bob).bodyAsText(), GetLikes.Output.serializer())
        assertEquals(counted.likeCount, likers.likes.size.toLong())
        // A thread's own author is in no block with dave as far as bob is concerned; dave's thread is listed to him.
        assertTrue("3t2" in forBob.rkeys())
    }

    @Test
    fun aMembersLikesAndCommentsStayAfterTheyLeaveTheClub() = testApplication {
        application { appView(config, db, verifier) }
        riders()
        val t1 = threadUri(alice, "3t1")
        thread(alice, "3t1")
        threadComment(DAVE, "3cd1", t1, minutesIn = 1)
        threadLike(DAVE, "3ld", t1)
        threadLike(bob, "3lb", t1)

        transaction(db) { ClubMembers.deleteWhere { (clubDid eq CLUB) and (memberDid eq DAVE) } }
        val mine = client.threads(alice).threads.single()
        assertEquals(1L, mine.replyCount)
        assertEquals(2L, mine.likeCount, "dave's like stays, as his comment does")
        val likers =
            decode(client.query(Nsid.FEED_GET_LIKES, "uri=${t1.encodeURLParameter()}", alice).bodyAsText(), GetLikes.Output.serializer())
        assertEquals(setOf(bob, DAVE), likers.likes.map { it.did.value }.toSet())
    }

    @Test
    fun pinnedThreadsComeFirstThenTheRestByLastActivity() = testApplication {
        application { appView(config, db, verifier) }
        riders()
        val t1 = threadUri(alice, "3t1")
        thread(alice, "3t1")
        thread(bob, "3t2", minutesIn = 1)
        thread(bob, "3t3", minutesIn = 2)
        thread(alice, "3t4", minutesIn = 3)
        assertEquals(listOf("3t4", "3t3", "3t2", "3t1"), client.threads(bob).rkeys())

        // A comment bumps its thread.
        threadComment(bob, "3c1", t1, minutesIn = 10)
        assertEquals(listOf("3t1", "3t4", "3t3", "3t2"), client.threads(bob).rkeys())
        val lastActivity = client.threads(bob).threads.first().lastActivity
        assertEquals(Instant.fromEpochMilliseconds(now) + 10.minutes, lastActivity)

        // A comment the viewer isn't shown doesn't bump it for them.
        threadComment(DAVE, "3c2", threadUri(bob, "3t2"), minutesIn = 11)
        block(alice, DAVE)
        assertEquals(listOf("3t2", "3t1", "3t4", "3t3"), client.threads(bob).rkeys())
        assertEquals(listOf("3t1", "3t4", "3t3", "3t2"), client.threads(alice).rkeys())

        // Pins first, the latest first; a later pin on the same thread replaces the earlier one.
        pin("3p1", threadUri(bob, "3t3"), "announcement", minutesIn = 12)
        pin("3p2", threadUri(bob, "3t2"), "pin", minutesIn = 13)
        pin("3p3", threadUri(bob, "3t3"), "pin", minutesIn = 14)
        val pinned = client.threads(alice)
        assertEquals(listOf("3t3", "3t2", "3t1", "3t4"), pinned.rkeys())
        assertEquals(listOf("pin", "pin", null, null), pinned.threads.map { it.pin })

        // Pages of one, without repeats, across pinned and unpinned threads.
        val paged = mutableListOf<String>()
        var cursor: String? = null
        do {
            val page = client.threads(alice, "&limit=1" + cursor?.let { "&cursor=${it.encodeURLParameter()}" }.orEmpty())
            paged += page.rkeys()
            cursor = page.cursor
        } while (cursor != null && paged.size < 10)
        assertEquals(listOf("3t3", "3t2", "3t1", "3t4"), paged)
    }

    @Test
    fun anEmbedShowsOnlyWhatTheViewerMayAlreadySee() = testApplication {
        application { appView(config, db, verifier) }
        riders(carolJoins = true)
        selfWrite(
            space(alice, AthleteSpace.FOLLOWERS),
            Nsid.FEED_ACTIVITY,
            "3ka1",
            """{"${'$'}type":"${Nsid.FEED_ACTIVITY}","sport":"ride","startedAt":"2026-10-13T07:00:00Z","elapsedTime":1800,""" +
                """"createdAt":"2026-10-13T07:31:00Z"}""",
        )
        follow(bob, alice)
        val activity = "at://$alice/${Nsid.FEED_ACTIVITY}/3ka1"
        thread(
            alice,
            "3t1",
            extra = ""","embed":{"${'$'}type":"${Nsid.CLUB_THREAD}#activity","subject":{"uri":"$activity","cid":"bafy3ka1"}}""",
        )
        thread(alice, "3t2", minutesIn = 1, extra = ""","embed":{"${'$'}type":"${Nsid.CLUB_THREAD}#poll","question":"?"}""")
        val uri = threadUri(alice, "3t1")

        val forBob = decode(client.thread(bob, uri).bodyAsText(), GetThread.Output.serializer()).thread
        assertEquals(activity, assertIs<ClubThreadEmbedView.Activity>(forBob.embed).activity.uri.value)
        val forCarol = decode(client.thread(carol, uri).bodyAsText(), GetThread.Output.serializer()).thread
        assertIs<ClubThreadEmbedView.Unavailable>(forCarol.embed, "carol, a member, doesn't follow alice")
        val unknown = client.threads(bob).threads.first { it.uri.rkey == "3t2" }
        assertIs<ClubThreadEmbedView.Unavailable>(unknown.embed)
        assertNull(client.threads(bob).threads.first { it.uri.rkey == "3t1" }.pin)
    }

    @Test
    fun aListShowsTheTextsStartAndTheThreadAllOfIt() = testApplication {
        application { appView(config, db, verifier) }
        riders()
        val long = "a".repeat(600)
        thread(bob, "3t1", text = long)
        val listed = client.threads(alice).threads.single().text!!
        assertTrue(listed.length in 280..281 && long.startsWith(listed.trimEnd('…')), "280 graphemes")
        assertEquals(long, decode(client.thread(alice, threadUri(bob, "3t1")).bodyAsText(), GetThread.Output.serializer()).thread.text)
    }

    @Test
    fun threadPhotosAreServedOnlyToReadersThroughSignedShortLivedUrls() = testApplication {
        val photoBytes = byteArrayOf(1, 2, 3, 4)
        val photoCid = blobCid(photoBytes)
        val mediaClock = MutableClock(Instant.parse("2026-10-14T12:00:01Z"))
        val blobs = SpaceBlobs { space, repo, cid ->
            if (space == discussion && repo.value == bob && cid == photoCid) XrpcBytes(photoBytes, "image/jpeg") else null
        }
        application {
            appView(
                config.copy(signingKey = TEST_SIGNING_KEY),
                db,
                verifier,
                spaceBlobs = blobs,
                mediaTokens = PrivateMediaTokens(TEST_SIGNING_KEY, mediaClock),
                thumbnails = testThumbnails(),
            )
        }
        riders()
        thread(
            bob,
            "3t1",
            extra =
                ""","images":[{"${'$'}type":"${Nsid.FEED_ACTIVITY}#image",""" +
                    """"image":{"${'$'}type":"blob","ref":{"${'$'}link":"$photoCid"},"mimeType":"image/jpeg","size":4}}]""",
        )
        val noRedirects = createClient { followRedirects = false }

        val alices = assertIs<ActivityMediaView.Image>(client.threads(alice).threads.single().images!!.single()).fullsize
        assertTrue(alices.startsWith("${config.publicUrl}/img/media/$bob/$photoCid"), alices)
        val path = alices.removePrefix(config.publicUrl)
        assertEquals(HttpStatusCode.OK, noRedirects.get(path).status)
        assertEquals(HttpStatusCode.NotFound, noRedirects.get("/img/media/$bob/$photoCid").status, "unsigned")
        noRedirects.assertThumbnail(path, admitted = true, "a member's signed thread photo")
        noRedirects.assertThumbnail("/img/media/$bob/$photoCid", admitted = false, "the unsigned thread photo")
        assertEquals(
            HttpStatusCode.NotFound,
            noRedirects.get(path.replace(alice.encodeURLParameter(), carol.encodeURLParameter())).status,
            "another viewer's URL",
        )

        // Alice leaves the club: her URL, still unexpired, no longer serves.
        transaction(db) { ClubMembers.deleteWhere { (clubDid eq CLUB) and (memberDid eq alice) } }
        assertEquals(HttpStatusCode.NotFound, noRedirects.get(path).status)
        noRedirects.assertThumbnail(path, admitted = false, "a former member's thread photo")

        // Bob's own, once expired.
        val bobs =
            assertIs<ActivityMediaView.Image>(client.threads(bob).threads.single().images!!.single())
                .fullsize
                .removePrefix(config.publicUrl)
        assertEquals(HttpStatusCode.OK, noRedirects.get(bobs).status)
        mediaClock.now += 30.minutes + 1.seconds
        assertEquals(HttpStatusCode.NotFound, noRedirects.get(bobs).status, "expired")
    }
}
