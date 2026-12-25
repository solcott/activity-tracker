package io.github.solcott.activitytracker.data.clubs

import co.touchlab.kermit.Logger
import io.github.solcott.activitytracker.atproto.xrpc.XrpcException
import io.github.solcott.activitytracker.data.activity.NewPhoto
import io.github.solcott.activitytracker.data.activity.OutboxProcessor
import io.github.solcott.activitytracker.data.activity.clubDiscussionSpace
import io.github.solcott.activitytracker.data.mention
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.AppScopes
import io.github.solcott.activitytracker.lexicon.app.ClubPinKind
import io.github.solcott.activitytracker.lexicon.app.ClubThreadEmbed
import io.github.solcott.activitytracker.lexicon.app.ClubThreadRecord
import io.github.solcott.activitytracker.lexicon.app.ClubThreadView
import io.github.solcott.activitytracker.lexicon.app.GetMentionSuggestions
import io.github.solcott.activitytracker.lexicon.app.GetThreads
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.atgrp.AtgrpScopes
import io.github.solcott.activitytracker.lexicon.atproto.SpaceErrors
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import io.github.solcott.dataresult.Outcome
import io.github.solcott.uistate.Page
import io.ktor.http.parseQueryString
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

/** A club's threads in the data layer (clubs/club-discussions): reading, posting into the member's copy, deleting, pinning, unread. */
class ClubDiscussionRepositoryTest : ClubRepositoryFixture() {
    private val space = clubDiscussionSpace(club).value
    private val photo = NewPhoto(byteArrayOf(1, 2, 3), "image/webp", 4, 3)
    private val at = Instant.parse("2026-12-01T10:00:00Z")

    private fun thread(rkey: String, author: Did = bob.did, lastActivity: Instant = at, pin: String? = null) =
        ClubThreadView(
            uri = AtUri.of(author, Nsid.CLUB_THREAD, rkey),
            cid = Cid("bafyrei$rkey"),
            club = club,
            author = ProfileViewBasic(did = author, handle = Handle("${author.value.substringAfterLast(':')}.test")),
            title = "Thread $rkey",
            createdAt = at,
            indexedAt = at,
            lastActivity = lastActivity,
            pin = pin,
        )

    private fun serve(vararg threads: ClubThreadView) {
        appViewAnswers[Nsid.CLUB_GET_THREADS] = AtJson.encodeToString(GetThreads.Output.serializer(), GetThreads.Output(threads.toList()))
    }

    private suspend fun ClubDiscussionRepository.firstPage(): List<ClubThreadView> =
        assertIs<Outcome.Data<Page<ClubThreadView, Unit>>>(threadsPage(club, null)).data.items

    private fun bodies(host: String, method: String): List<JsonObject> =
        calls.filter { it.first == host && it.second == method }.map { AtJson.parseToJsonElement(it.third).jsonObject }

    @Test
    fun aThreadGoesIntoTheMembersCopyOfTheDiscussionSpaceAndShowsAtOnce() = runTest {
        repository()
        val discussions = discussions()
        val embed = ClubThreadEmbed.Activity(StrongRef(AtUri.of(alice, Nsid.FEED_ACTIVITY, "3kact"), Cid("bafyactx")))
        val uri =
            discussions.postThread(
                club,
                "  Saturday dawn patrol? ",
                " Who's in ",
                listOf(ThreadPhoto(photo, "Ridge"), ThreadPhoto(NewPhoto(byteArrayOf(9), "image/webp", 1, 1, alt = " Summit "))),
                embed,
            )

        val put = bodies("pds.test", "com.atproto.space.putRecord").single { it.str("collection") == Nsid.CLUB_THREAD }
        assertEquals(space, put.str("space"))
        assertEquals(alice.value, put.str("repo"), "the member's own copy")
        assertEquals(uri.rkey, put.str("rkey"))
        val record = AtJson.decodeFromJsonElement(ClubThreadRecord.serializer(), put.getValue("record"))
        assertEquals("Saturday dawn patrol?", record.title)
        assertEquals("Who's in", record.text)
        assertEquals(listOf("Ridge", "Summit"), record.images?.map { it.alt })
        assertEquals(embed, record.embed)
        assertEquals(listOf("pds.test", "pds.test"), calls.filter { it.second == "com.atproto.repo.uploadBlob" }.map { it.first })
        assertTrue(calls.none { it.second == "com.atproto.repo.putRecord" }, "nothing in the repo")

        serve(thread("3kold"))
        val shown = discussions.firstPage()
        assertEquals(listOf(uri, AtUri.of(bob.did, Nsid.CLUB_THREAD, "3kold")), shown.map { it.uri }, "the new thread first")
        assertEquals("Saturday dawn patrol?", shown.first().title)
        assertEquals(2, shown.first().images?.size)
        assertFalse(discussions.isNew(shown.first(), null), "the athlete's own unlisted thread isn't new to them")

        serve(thread(uri.rkey!!, author = alice), thread("3kold"))
        assertEquals(2, discussions.firstPage().size, "listed once once the AppView has it")
    }

    private fun threadPut(): ClubThreadRecord {
        val put = bodies("pds.test", "com.atproto.space.putRecord").last { it.str("collection") == Nsid.CLUB_THREAD }
        return AtJson.decodeFromJsonElement(ClubThreadRecord.serializer(), put.getValue("record"))
    }

    @Test
    fun aThreadsMentionsKeepToTheirWordsAndShowAtOnce() = runTest {
        repository()
        serve()
        val discussions = discussions()
        val uri = discussions.postThread(club, "Kit order", " \n@bob.test, sizes? ", emptyList(), null, listOf(mention(2, 11)))
        assertEquals("@bob.test, sizes?" to listOf(mention(0, 9)), threadPut().let { it.text to it.facets })
        assertEquals(listOf(mention(0, 9)), discussions.firstPage().single().facets, "listed at once")
        failingWith[Nsid.CLUB_GET_THREAD to ""] = "NotFound"
        assertEquals(listOf(mention(0, 9)), discussions.thread(uri).facets, "and on its page")
    }

    @Test
    fun aThreadPostedWithNoConnectionGoesWithItsMentionsLater() = runTest {
        repository()
        serve()
        val discussions = discussions()
        failing += "com.atproto.space.putRecord" to Nsid.CLUB_THREAD
        discussions.postThread(club, "Kit order", "@bob.test, sizes?", emptyList(), null, listOf(mention(0, 9)))
        assertEquals(listOf(mention(0, 9)), discussions.firstPage().single().facets)
        failing.clear()
        calls.clear()
        assertEquals(0, OutboxProcessor(test.db, test.clients, Logger).drain())
        assertEquals("@bob.test, sizes?" to listOf(mention(0, 9)), threadPut().let { it.text to it.facets })
    }

    @Test
    fun aNewThreadAsksWhomToMentionInItsClub() = runTest {
        repository()
        appViewAnswers[GetMentionSuggestions.NSID] = """{"people":[],"places":[]}"""
        val discussions = discussions()
        discussions.mentionSuggestions(club, " da ")
        discussions.mentionSuggestions(club, "")
        val asked = calls.filter { it.second == GetMentionSuggestions.NSID }.map { parseQueryString(it.third) }
        assertEquals(listOf("da", null), asked.map { it["q"] })
        assertEquals(setOf(listOf(club.value, "thread")), asked.map { listOf(it["club"], it["clubText"]) }.toSet())
    }

    @Test
    fun aPostedThreadListedOnALaterPageIsntShownTwice() = runTest {
        repository()
        val discussions = discussions()
        val uri = discussions.postThread(club, "Kit order", null, emptyList(), null)

        // Pinned threads fill the first page, so the AppView lists the new thread on the second.
        serve(thread(uri.rkey!!, author = alice))
        assertIs<Outcome.Data<Page<ClubThreadView, Unit>>>(discussions.threadsPage(club, "page2"))
        serve(thread("3kpin", pin = ClubPinKind.PIN))
        assertEquals(listOf("3kpin"), discussions.firstPage().map { it.uri.rkey }, "listed by the AppView, so not posted again on top")
    }

    @Test
    fun aSessionFromBeforeDiscussionsIsRefusedBeforeAnythingIsWritten() = runTest {
        repository(scope = AppScopes.DEFAULT_SCOPE.replace("${AppScopes.CLUB_DISCUSSION_SCOPE} ", ""))
        val discussions = discussions()
        assertFalse(discussions.canWrite)
        val refused = assertFailsWith<XrpcException> { discussions.postThread(club, "Title", "Text", listOf(ThreadPhoto(photo)), null) }
        assertEquals(SpaceErrors.SCOPE_MISSING, refused.error)
        assertTrue(calls.none { it.second == "com.atproto.repo.uploadBlob" || it.second == "com.atproto.space.putRecord" })
        assertEquals(emptyMap(), discussions.changes.value)
    }

    @Test
    fun aRefusedThreadWithAMentionIsNeitherWrittenNorListed() = runTest {
        repository(scope = AppScopes.DEFAULT_SCOPE.replace("${AppScopes.CLUB_DISCUSSION_SCOPE} ", ""))
        val discussions = discussions()
        assertFailsWith<XrpcException> { discussions.postThread(club, "Title", "@bob.test hi", emptyList(), null, listOf(mention(0, 9))) }
        assertTrue(calls.none { it.second == "com.atproto.space.putRecord" })
        assertEquals(emptyMap(), discussions.changes.value)
    }

    @Test
    fun aThreadOverItsLimitsIsRefusedNotCut() = runTest {
        repository()
        val discussions = discussions()
        assertFailsWith<IllegalArgumentException> { discussions.postThread(club, "   ", null, emptyList(), null) }
        assertFailsWith<IllegalArgumentException> { discussions.postThread(club, "x".repeat(121), null, emptyList(), null) }
        assertFailsWith<IllegalArgumentException> { discussions.postThread(club, "Title", "x".repeat(3001), emptyList(), null) }
        assertFailsWith<IllegalArgumentException> {
            discussions.postThread(club, "Title", null, List(5) { ThreadPhoto(photo) }, null)
        }
        discussions.postThread(club, "é".repeat(120), "x".repeat(3000), emptyList(), null)
        assertEquals(1, bodies("pds.test", "com.atproto.space.putRecord").count { it.str("collection") == Nsid.CLUB_THREAD })
    }

    @Test
    fun deletingAThreadRemovesItFromTheSpaceAndTheList() = runTest {
        repository()
        val discussions = discussions()
        val own = thread("3kmine", author = alice)
        serve(own, thread("3kold"))
        discussions.deleteThread(own)
        val delete = bodies("pds.test", "com.atproto.space.deleteRecord").single()
        assertEquals(space, delete.str("space"))
        assertEquals(Nsid.CLUB_THREAD, delete.str("collection"))
        assertEquals("3kmine", delete.str("rkey"))
        assertEquals(listOf("3kold"), discussions.firstPage().map { it.uri.rkey })

        discussions.deleteThread(thread("3kold"))
        assertEquals(1, bodies("pds.test", "com.atproto.space.deleteRecord").size, "someone else's is left alone")
    }

    @Test
    fun aDiscardedPostOrDeleteShowsWhatTheClubHolds() = runTest {
        repository()
        val discussions = discussions()
        val own = thread("3kmine", author = alice)
        serve(own)
        discussions.deleteThread(own)
        val posted = discussions.postThread(club, "Kit order", null, emptyList(), null)
        discussions.discarded(own.uri)
        assertEquals(setOf(posted, own.uri), discussions.firstPage().map { it.uri }.toSet(), "the refused delete left it")
        discussions.discarded(posted)
        assertEquals(listOf(own.uri), discussions.firstPage().map { it.uri })
    }

    @Test
    fun aThreadNotIndexedYetOpensAsPosted() = runTest {
        repository()
        val discussions = discussions()
        val uri = discussions.postThread(club, "Kit order", null, emptyList(), null)
        failingWith[Nsid.CLUB_GET_THREAD to ""] = "NotFound"
        val pending = discussions.thread(uri)
        assertEquals("Kit order", pending.title)
        assertTrue(pending.isPending, "its CID isn't known yet")
        assertFalse(thread("3kold").isPending)
        assertFailsWith<IllegalArgumentException>("nothing may name it by its placeholder CID") {
            discussions.pin(club, StrongRef(pending.uri, pending.cid), ClubPinKind.PIN)
        }
    }

    @Test
    fun pinningWritesAsTheClubAndLeavesOnePin() = runTest {
        val repository = repository()
        repository.create("https://host.test", draft)
        val discussions = discussions()
        assertTrue(discussions.canPin(club))
        val target = thread("3kkit")
        clubPins =
            """{"records":[""" +
                """{"collection":"${Nsid.CLUB_PIN}","rkey":"3kolderpin","cid":"bafyxxxx","value":{"${'$'}type":"${Nsid.CLUB_PIN}",""" +
                """"subject":{"uri":"${target.uri.value}","cid":"${target.cid.value}"},"kind":"pin",""" +
                """"createdAt":"2026-12-01T10:00:00Z"}},""" +
                """{"collection":"${Nsid.CLUB_PIN}","rkey":"3kotherpin","cid":"bafyxxxx","value":{"${'$'}type":"${Nsid.CLUB_PIN}",""" +
                """"subject":{"uri":"at://did:plc:bob/${Nsid.CLUB_THREAD}/3kelse","cid":"bafyxxxx"},"kind":"pin",""" +
                """"createdAt":"2026-12-01T10:00:00Z"}}]}"""
        calls.clear()

        discussions.pin(club, StrongRef(target.uri, target.cid), ClubPinKind.ANNOUNCEMENT)
        val put = bodies("host.test", "com.atproto.space.putRecord").single()
        assertEquals(space, put.str("space"))
        assertEquals(club.value, put.str("repo"), "the club's own copy, through its session")
        assertEquals(Nsid.CLUB_PIN, put.str("collection"))
        val record = put.getValue("record").jsonObject
        assertEquals(ClubPinKind.ANNOUNCEMENT, record.str("kind"))
        assertEquals(target.uri.value, record.getValue("subject").jsonObject.str("uri"))
        assertEquals(listOf("3kolderpin"), bodies("host.test", "com.atproto.space.deleteRecord").map { it.str("rkey") }, "one pin stands")

        serve(thread("3kfirst"), target)
        assertEquals(ClubPinKind.ANNOUNCEMENT, discussions.firstPage().single { it.uri == target.uri }.pin)

        calls.clear()
        discussions.unpin(club, target.uri)
        assertEquals(listOf("3kolderpin"), bodies("host.test", "com.atproto.space.deleteRecord").map { it.str("rkey") })
        assertTrue(calls.none { it.second == "com.atproto.space.putRecord" })
        serve(target.copy(pin = ClubPinKind.PIN))
        assertNull(discussions.firstPage().single().pin, "unpinned at once")
    }

    @Test
    fun aClubSessionFromBeforeDiscussionsCantPin() = runTest {
        provisionScope =
            "atproto ${AtgrpScopes.MANAGE_ADMIN} space:${Nsid.SPACE_CLUB}?collection=${Nsid.CLUB_PROFILE}&action=create&manage=create"
        val repository = repository()
        assertFailsWith<ClubDiscussionScopeMissingException> { repository.create("https://host.test", draft) }
        val discussions = discussions()
        assertFalse(discussions.canPin(club))
        calls.clear()
        assertFailsWith<ClubDiscussionScopeMissingException> {
            discussions.pin(club, StrongRef(thread("3kkit").uri, Cid("bafyxxxx")), ClubPinKind.PIN)
        }
        assertTrue(calls.none { it.first == "host.test" })
    }

    @Test
    fun theUnreadCountCoversThreadsMovedSinceDiscussionsWereLastOpened() = runTest {
        repository()
        val discussions = discussions()
        val threads = listOf(thread("3ka", lastActivity = at), thread("3kb", lastActivity = at + 2.hours))
        assertEquals(2, discussions.unreadCount(club, threads), "never opened here: every thread")
        assertNull(discussions.lastOpened(club).first())

        discussions.markOpened(club)
        val opened = discussions.lastOpened(club).first()!!
        assertTrue(opened <= Clock.System.now())
        assertEquals(0, discussions.unreadCount(club, threads), "opening clears it")
        val later = listOf(thread("3ka", lastActivity = opened + 1.hours), thread("3kb", lastActivity = opened - 1.hours))
        assertEquals(1, discussions.unreadCount(club, later))
        assertTrue(discussions.isNew(later.first(), opened))
        assertFalse(discussions.isNew(later.last(), opened))
        assertEquals(2, discussions.unreadCount(Did("did:plc:otherclub"), later), "another club's is its own")
        assertNull(test.db.clubDiscussionSeen().get("did:plc:someoneelse", club.value), "another account's is its own")
    }
}
