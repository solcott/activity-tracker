package io.github.solcott.activitytracker.data.inbox

import io.github.solcott.activitytracker.data.FakeAthletePds
import io.github.solcott.activitytracker.data.TestRecords
import io.github.solcott.activitytracker.data.activity.OutboxWriter
import io.github.solcott.activitytracker.data.auth.AccountMarks
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.AppScopes
import io.github.solcott.activitytracker.lexicon.app.AthleteSpaceType
import io.github.solcott.activitytracker.lexicon.app.NotificationItem
import io.github.solcott.activitytracker.lexicon.app.NotificationSubject
import io.github.solcott.activitytracker.lexicon.app.SeenRecord
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.encodeToJsonObject
import io.github.solcott.dataresult.Outcome
import io.github.solcott.uistate.Page
import io.ktor.http.HttpStatusCode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject

/** How far Alice has read her Inbox (graph/inbox-updates): kept on her device, and in her `self` space for her other ones. */
class InboxSeenTest {
    private val pds = FakeAthletePds()
    private val noon = Instant.parse("2026-12-23T12:00:00Z")
    private val key = "${Nsid.NOTIFICATION_SEEN}/self"

    /** The athlete-space scope a session signed in before `notification.seen` was listed holds. */
    private val olderScope =
        "${AppScopes.DEFAULT_SCOPE.split(' ').filterNot { it.startsWith("space:${Nsid.SPACE_ATHLETE}") }.joinToString(" ")} " +
            "space:${Nsid.SPACE_ATHLETE}?" +
            (AthleteSpaceType.collections - Nsid.NOTIFICATION_SEEN).joinToString("&") { "collection=$it" }

    private lateinit var session: FakeAthletePds.Session

    private suspend fun inbox(scope: String? = null): InboxRepository {
        session = pds.session(scope)
        return InboxRepository(session.db, session.clients, session.inboxSeen)
    }

    private fun recorded(): Instant? =
        pds.stored[Visibility.SELF]?.get(key)?.let { AtJson.decodeFromJsonElement(SeenRecord.serializer(), it).seenAt }

    private fun record(at: Instant) {
        pds.stored.getOrPut(Visibility.SELF) { mutableMapOf() }[key] =
            AtJson.encodeToJsonObject(SeenRecord.serializer(), SeenRecord(seenAt = at, updatedAt = at))
    }

    private fun seenWrites() = pds.writes.count { key in it }

    private suspend fun waitingUploads() = session.db.outbox().pendingCount(pds.did.value).first()

    @Test
    fun theFirstTimeSeenCreatesTheRecord() = runTest {
        val inbox = inbox()
        inbox.seen(noon)
        assertEquals(0, session.outbox.drain())
        assertEquals(noon, recorded())
        inbox.seen(noon)
        inbox.seen(noon - 5.minutes)
        session.outbox.drain()
        assertEquals(1, seenWrites(), "nothing later was seen")
    }

    @Test
    fun anOldTimeArrivingLateNeverMovesTheRecordBack() = runTest {
        val inbox = inbox()
        pds.offline = true
        inbox.seen(noon)
        session.outbox.drain()
        // Meanwhile another device read further.
        record(noon + 60.minutes)
        pds.offline = false
        assertEquals(0, session.outbox.drain())
        assertEquals(noon + 60.minutes, recorded())
        assertEquals(0, seenWrites())
    }

    @Test
    fun aDeviceWrittenOverBetweenItsReadAndItsWriteWritesAgain() = runTest {
        val inbox = inbox()
        var raced = false
        pds.onPut = { put, _ ->
            // The other device's earlier time lands right after this one's.
            if (put == key && !raced) {
                raced = true
                record(noon - 30.minutes)
            }
        }
        inbox.seen(noon)
        session.outbox.drain()
        assertEquals(noon, recorded())
        assertEquals(2, seenWrites())
    }

    @Test
    fun offlineItWaitsWithoutShowingInUploadsAndTheListIsAskedWithIt() = runTest {
        pds.appViewAnswers[Nsid.NOTIFICATION_LIST_NOTIFICATIONS] = """{"items":[],"seenAt":"2026-12-22T00:00:00Z"}"""
        val inbox = inbox()
        pds.offline = true
        inbox.seen(noon)
        session.outbox.drain()
        assertEquals(1, session.db.outbox().pending(pds.did.value).size)
        assertEquals(0, waitingUploads())
        assertEquals(0, session.db.uploads().otherChanges(pds.did.value, "app.activitytracker.feed.segmentTrack").first().changes)

        pds.offline = false
        inbox.page(null)
        assertTrue("seenAt=2026-12-23T12" in pds.appViewAsked.single(), pds.appViewAsked.single())
    }

    @Test
    fun aRefusedTimeIsGivenUpAndNeverReported() = runTest {
        val inbox = inbox()
        pds.failPutsOf = Nsid.NOTIFICATION_SEEN
        pds.failPutsStatus = HttpStatusCode.BadRequest
        inbox.seen(noon)
        assertEquals(0, session.outbox.drain())
        assertEquals(emptyList(), session.rejected.changes.first())

        pds.failPutsOf = null
        inbox.catchUp()
        session.outbox.drain()
        assertEquals(noon, recorded(), "the next one sends it")
    }

    /** auth/leaving: a write nobody sees must still stop the outbox, or a repo write behind it would go out for an account that left. */
    @Test
    fun anAthleteWhoLeftOnAnotherDeviceStopsEverythingBehindIt() = runTest {
        record(noon)
        val inbox = inbox()
        AccountMarks(session.db).rememberSpace(pds.did, Visibility.SELF)
        assertFalse(session.clients.checkStillHere())
        // The phone leaves while this session goes on.
        pds.stored.clear()
        inbox.seen(noon + 1.minutes)
        OutboxWriter(session.db, session.clients, Clock.System)
            .put(Nsid.FEED_ACTIVITY, "3ka", JsonObject.serializer(), TestRecords.minimal(Nsid.FEED_ACTIVITY))
        val writes = pds.writes.size
        session.outbox.drain()
        assertTrue(session.clients.accountLeft.value)
        assertEquals(writes, pds.writes.size, "nothing sent, not even to the repo")
        assertFalse(pds.spaceExists(Visibility.SELF))
    }

    @Test
    fun aListGoesPastEmptyPagesToWhatFollows() = runTest {
        pds.appViewAnswers[Nsid.NOTIFICATION_LIST_NOTIFICATIONS] = """{"items":[],"cursor":"more","seenAt":"2026-12-22T00:00:00Z"}"""
        val page = assertIs<Outcome.Data<Page<NotificationItem, InboxHead>>>(inbox().page(null)).data
        assertEquals(1 + InboxRepository.MOST_SKIPPED, pds.appViewAsked.size, "no further than it's worth")
        assertEquals(emptyList(), page.items)
        assertEquals(Instant.parse("2026-12-22T00:00:00Z"), page.meta.seenAt)
    }

    /** Only the first answer has clubs, which must not be lost with its empty page; a change a newer app knows isn't shown. */
    @Test
    fun whatClubsTellComesWithTheFirstPageAlone() = runTest {
        fun update(change: String) =
            """{"change":"$change","uri":"at://did:plc:club/${Nsid.CALENDAR_EVENT}/3k$change","club":"did:plc:club",""" +
                """"clubName":"Lone Peak Riders","name":"Dawn patrol","startsAt":"2026-12-26T13:30:00Z",""" +
                """"endsAt":"2026-12-26T15:30:00Z","timeZone":"America/Denver","at":"2026-12-23T11:00:00Z"}"""
        pds.appViewAnswers[Nsid.NOTIFICATION_LIST_NOTIFICATIONS] =
            """{"items":[],"cursor":"more","seenAt":"2026-12-22T00:00:00Z",""" +
                """"clubs":{"approved":[],"updates":[${update("cancelled")},${update("moon")}]}}"""
        val page = assertIs<Outcome.Data<Page<NotificationItem, InboxHead>>>(inbox().page(null)).data
        assertEquals(listOf("cancelled"), page.meta.clubs?.updates?.map { it.change })
    }

    @Test
    fun aSessionWithoutTheGrantKeepsTheTimeOnTheDeviceUntilTheNextSignIn() = runTest {
        val inbox = inbox(olderScope)
        assertTrue(inbox.needsSignIn)
        inbox.seen(noon)
        assertEquals(0, session.db.outbox().pending(pds.did.value).size)

        // Signing out to sign in again keeps what only this device has.
        InboxCleanup(session.db).signedOut(pds.did)
        assertEquals(noon.toEpochMilliseconds(), session.db.inboxSeen().get(pds.did.value)?.seenAt)
    }

    @Test
    fun signingOutDropsATimeTheRecordHoldsAndLeavingDropsAny() = runTest {
        val inbox = inbox()
        inbox.seen(noon)
        session.outbox.drain()
        InboxCleanup(session.db).signedOut(pds.did)
        assertNull(session.db.inboxSeen().get(pds.did.value))

        inbox.seen(noon)
        AccountMarks(session.db).setLeaving(pds.did, "started")
        InboxCleanup(session.db).signedOut(pds.did)
        assertNull(session.db.inboxSeen().get(pds.did.value))
    }

    @Test
    fun aSessionThatMaySaveSendsWhatAnOlderOneKept() = runTest {
        val inbox = inbox()
        session.db.inboxSeen().advance(pds.did.value, noon.toEpochMilliseconds())
        inbox.catchUp()
        session.outbox.drain()
        assertEquals(noon, recorded())
    }

    @Test
    fun aMissingPermissionIsNotAFailureAndIsAskedOnce() = runTest {
        pds.methodsNotGranted += listOf(Nsid.NOTIFICATION_LIST_NOTIFICATIONS, Nsid.NOTIFICATION_GET_UNREAD_COUNT)
        val inbox = inbox()
        assertFalse(inbox.needsSignIn)
        assertNull(inbox.unread())
        assertFalse(inbox.mayList.value)
        assertTrue(inbox.needsSignIn)
        val asked = pds.requests.size
        assertEquals(
            emptyList(),
            assertIs<Outcome.Data<*>>(inbox.page(null)).let { (it.data as Page<*, *>).items },
        )
        assertEquals(asked, pds.requests.size, "not asked again")
    }

    @Test
    fun aFailedListIsAFailure() = runTest {
        val inbox = inbox()
        pds.appViewFailing = true
        assertIs<Outcome.Error>(inbox.page(null))
        assertTrue(inbox.mayList.value)
    }

    /** graph/inbox-updates: a text that mentions the athlete is listed with whose it is and where, and no comment. */
    @Test
    fun aTextThatMentionsTheAthleteIsListedWithWhereItIs() = runTest {
        val carol = """{"did":"did:plc:carol","handle":"carol.test"}"""
        val facet =
            """{"index":{"byteStart":5,"byteEnd":16},"features":[{"${'$'}type":"app.bsky.richtext.facet#mention","did":"${pds.did.value}"}]}"""
        pds.appViewAnswers[Nsid.NOTIFICATION_LIST_NOTIFICATIONS] =
            """{"items":[{"reason":"mention","text":{"author":$carol,"text":"With @alice.test","facets":[$facet]},""" +
                """"subject":{"${'$'}type":"${Nsid.NOTIFICATION_LIST_NOTIFICATIONS}#activitySubject",""" +
                """"uri":"at://did:plc:carol/${Nsid.FEED_ACTIVITY}/3kride","author":$carol,"sport":"ride"},""" +
                """"at":"2026-12-23T11:00:00Z","isNew":true}],"seenAt":"2026-12-22T00:00:00Z"}"""
        val item = assertIs<Outcome.Data<Page<NotificationItem, InboxHead>>>(inbox().page(null)).data.items.single()
        assertNull(item.comment)
        assertEquals("With @alice.test", item.text?.text)
        assertEquals("did:plc:carol", item.text?.author?.did?.value)
        assertEquals(1, item.text?.facets?.size)
        assertIs<NotificationSubject.Activity>(item.subject)
    }

    /** What a row can't say is left out, and a page of nothing else is gone past as an empty one is. */
    @Test
    fun aReasonOfANewerAppIsLeftOutUnlessItHasAComment() = runTest {
        val bob = """{"did":"did:plc:bob","handle":"bob.test"}"""
        val on =
            """"subject":{"${'$'}type":"${Nsid.NOTIFICATION_LIST_NOTIFICATIONS}#profileSubject","account":$bob},"at":"2026-12-23T11:00:00Z""""
        val people = """"people":{"accounts":[$bob],"count":4}"""
        val comment =
            """"comment":{"uri":"at://did:plc:bob/${Nsid.FEED_COMMENT}/3kx","cid":"bafyreib","text":"Nice","author":$bob,""" +
                """"createdAt":"2026-12-23T09:19:00Z"}"""
        pds.appViewAnswers[Nsid.NOTIFICATION_LIST_NOTIFICATIONS] =
            """{"items":[{"reason":"wave",$people,$on},{"reason":"like",$people,$on},{"reason":"like",$on},""" +
                """{"reason":"wave",$comment,$on}],""" +
                """"seenAt":"2026-12-22T00:00:00Z"}"""
        val shown = assertIs<Outcome.Data<Page<NotificationItem, InboxHead>>>(inbox().page(null)).data.items
        assertEquals(listOf("like", "wave"), shown.map { it.reason })
        assertEquals(4, shown.first().people?.count)
    }
}
