package io.github.solcott.activitytracker.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withCompositionLocals
import app.cash.turbine.ReceiveTurbine
import co.touchlab.kermit.Logger
import com.slack.circuit.retained.LocalRetainedStateRegistry
import com.slack.circuit.retained.RetainedStateRegistry
import com.slack.circuit.test.FakeNavigator
import io.github.solcott.activitytracker.app.detail.ActivityDetailEvent
import io.github.solcott.activitytracker.app.detail.ActivityDetailPresenter
import io.github.solcott.activitytracker.app.detail.ActivityDetailScreen
import io.github.solcott.activitytracker.app.detail.ActivityDetailState
import io.github.solcott.activitytracker.app.detail.BlueskyPostRow
import io.github.solcott.activitytracker.data.activity.ActivityExporter
import io.github.solcott.activitytracker.data.activity.ActivityManager
import io.github.solcott.activitytracker.data.activity.ActivityPlaces
import io.github.solcott.activitytracker.data.activity.ActivityRepository
import io.github.solcott.activitytracker.data.activity.BlueskyPostOperation
import io.github.solcott.activitytracker.data.activity.BlueskyPosting
import io.github.solcott.activitytracker.data.activity.CombineSuggestions
import io.github.solcott.activitytracker.data.activity.LinkCard
import io.github.solcott.activitytracker.data.activity.PrivacyZones
import io.github.solcott.activitytracker.data.activity.RouteTrimmer
import io.github.solcott.activitytracker.data.activity.testFormy
import io.github.solcott.activitytracker.data.clubs.RaceOptInRepository
import io.github.solcott.activitytracker.data.di.signedInTestSession
import io.github.solcott.activitytracker.data.feed.FeedRepository
import io.github.solcott.activitytracker.data.feedstate.LocalLikes
import io.github.solcott.activitytracker.data.moderation.ReportRepository
import io.github.solcott.activitytracker.data.profile.BlockRepository
import io.github.solcott.activitytracker.data.segments.OwnGroups
import io.github.solcott.activitytracker.data.segments.SegmentRepository
import io.github.solcott.activitytracker.data.sites.SiteRepository
import io.github.solcott.activitytracker.data.sport.RecentActivityTypes
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.data.units.UnitsRepository
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.AppScopes
import io.github.solcott.activitytracker.lexicon.atproto.SpaceErrors
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.http.headersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** The owner deleting and ungrouping an activity from its page. */
class ActivityDetailManageTest {
    private val alice = Did("did:plc:alice")
    private val aliceProfile = """{"did":"did:plc:alice","handle":"alice.test"}"""
    private val bobProfile = """{"did":"did:plc:bob","handle":"bob.test"}"""

    private fun uri(did: Did, rkey: String) = "at://${did.value}/${Nsid.FEED_ACTIVITY}/$rkey"

    private val main = uri(alice, "3kmain")

    /** The rkeys of [main]'s recordings, each a recording of it. */
    private var recordings = listOf("3krec1")

    /** Holds each `deleteRecord` until completed, so the test sees the delete in flight. */
    private var gate = CompletableDeferred(Unit)
    private var failGetRecord = false

    /** `getRecord` answers 403 ScopeMissingError while set, as a PDS does for a grant that doesn't cover the read. */
    private var scopeMissing = false

    /** `getActivity` for the main activity answers InternalServerError while set. */
    private var failMain = false

    /** Every write the PDS took, in order, as "put|delete collection/rkey". */
    private val writes = mutableListOf<String>()

    /** The Bluesky post [main] names (feed/bluesky-cross-post), and the tier it's served at; null for never posted, and for Public. */
    private var post: AtUri? = null
    private var tier: String? = null

    /** The post was deleted in Bluesky: the athlete's repo no longer holds it. */
    private var postGone = false

    /** The session's grant. */
    private var scope = AppScopes.DEFAULT_SCOPE
    private lateinit var bluesky: BlueskyPosting

    /** The same outbox as an earlier run of the app wrote to it. */
    private lateinit var blueskyBeforeRestart: BlueskyPosting

    private fun record(recordingOf: String?) =
        """{"sport":"dive","startedAt":"2026-09-30T10:00:00Z","elapsedTime":1800,"createdAt":"2026-09-30T10:31:00Z"""" +
            recordingOf?.let { ""","recordingOf":"$it"""" }.orEmpty() +
            post?.takeIf { recordingOf == null }?.let { ""","blueskyPost":{"uri":"$it","cid":"bafypostx"}""" }.orEmpty() +
            "}"

    private fun view(uri: String): String {
        val rkey = uri.substringAfterLast('/')
        val author = if (uri.startsWith("at://${alice.value}")) aliceProfile else bobProfile
        val isMain = rkey == "3kmain" || rkey == "3kbob"
        val list =
            if (isMain && recordings.isNotEmpty()) {
                ""","recordings":[""" +
                    recordings.joinToString(",") { """{"uri":"${uri(alice, it)}","startedAt":"2026-09-30T10:00:00Z"}""" } +
                    "]"
            } else {
                ""
            }
        return """{"uri":"$uri","cid":"bafy$rkey","author":$author,"record":${record(if (isMain) null else main)},""" +
            """"likeCount":0,"commentCount":0,"indexedAt":"2026-09-30T10:31:01Z","viewer":{}$list""" +
            tier?.let { ""","visibility":"$it"""" }.orEmpty() +
            "}"
    }

    private fun String.target(): String {
        val body = AtJson.parseToJsonElement(this).jsonObject
        return "${body["collection"]?.jsonPrimitive?.content}/${body["rkey"]?.jsonPrimitive?.content}"
    }

    private val http =
        HttpClient(
            MockEngine { request ->
                val json = headersOf("Content-Type", "application/json")
                when (request.url.encodedPath) {
                    "/xrpc/com.atproto.server.getServiceAuth" -> {
                        respond("""{"token":"service-jwt"}""", headers = json)
                    }

                    "/xrpc/${Nsid.FEED_GET_ACTIVITY}" -> {
                        if (failMain && request.url.parameters["uri"] == main) {
                            return@MockEngine respond("""{"error":"InternalServerError"}""", HttpStatusCode.InternalServerError, json)
                        }
                        respond("""{"activity":${view(request.url.parameters["uri"]!!)},"comments":[]}""", headers = json)
                    }

                    "/xrpc/com.atproto.repo.getRecord" -> {
                        if (scopeMissing) {
                            respond("""{"error":"${SpaceErrors.SCOPE_MISSING}"}""", HttpStatusCode.Forbidden, json)
                        } else if (failGetRecord) {
                            respond("""{"error":"InternalServerError"}""", HttpStatusCode.InternalServerError, json)
                        } else if (postGone && request.url.parameters["collection"] == Nsid.BSKY_FEED_POST) {
                            respond("""{"error":"RecordNotFound"}""", HttpStatusCode.BadRequest, json)
                        } else {
                            val rkey = request.url.parameters["rkey"]!!
                            respond("""{"uri":"${uri(alice, rkey)}","cid":"bafyoldx","value":${record(main)}}""", headers = json)
                        }
                    }

                    "/xrpc/com.atproto.repo.putRecord" -> {
                        writes += "put " + (request.body as OutgoingContent.ByteArrayContent).bytes().decodeToString().target()
                        respond("""{"uri":"at://$alice/x/y","cid":"bafyrecx"}""", headers = json)
                    }

                    "/xrpc/com.atproto.repo.deleteRecord" -> {
                        gate.await()
                        writes += "delete " + (request.body as OutgoingContent.ByteArrayContent).bytes().decodeToString().target()
                        respond("{}", headers = json)
                    }

                    else -> {
                        respond("""{"error":"NotFound"}""", HttpStatusCode.NotFound, json)
                    }
                }
            },
        ) {
            expectSuccess = false
        }

    private val localLikes = LocalLikes()

    @Suppress("LongMethod") // One line per collaborator the presenter is built with.
    private suspend fun presenter(
        uri: String,
        navigator: FakeNavigator = FakeNavigator(ActivityDetailScreen(uri)),
    ): @Composable () -> ActivityDetailState {
        val (db, sessions, clients) = signedInTestSession(http, did = alice, scope = scope)
        val feed = FeedRepository(db, clients, localLikes, Logger)
        val zones = TestZones(db, clients)
        val (outbox, writer, streams) = Triple(zones.outbox, zones.writer, zones.streams)
        val tracks = zones.tracks
        val privacy = PrivacyZones(clients, Clock.System, Logger)
        val activities =
            ActivityRepository(
                db,
                clients,
                outbox,
                writer,
                streams,
                tracks,
                zones.sources,
                zones.devices,
                zones.store,
                ActivityPlaces(clients, Clock.System, Logger),
                privacy,
                RouteTrimmer(db, clients, writer, outbox, privacy, tracks, feed.state, Clock.System, Logger, testFormy(db, clients)),
                feed.state,
                localLikes,
                RecentActivityTypes(db, clients, feed),
                Clock.System,
                testSegments(db, clients, writer, outbox, privacy, tracks).tracks,
                testSegments(db, clients, writer, outbox, privacy, tracks).sweeper,
                testFormy(db, clients),
            )
        val profiles = zones.profiles()
        val manager =
            ActivityManager(
                db,
                clients,
                outbox,
                writer,
                streams,
                tracks,
                zones.sources,
                zones.devices,
                ActivityPlaces(clients, Clock.System, Logger).let { zones.moves(it, feed) },
                ActivityPlaces(clients, Clock.System, Logger),
                feed.state,
                feed,
                privacy,
                Clock.System,
                activities,
                testSegments(db, clients, writer, outbox, privacy, tracks).tracks,
                testFormy(db, clients),
                BlueskyPostOperation(db, clients, Clock.System),
            )
        bluesky = testBlueskyPosting(db, clients)
        blueskyBeforeRestart = testBlueskyPosting(db, clients)
        return {
            ActivityDetailPresenter(
                ActivityDetailScreen(uri),
                navigator,
                feed,
                activities,
                profiles,
                localLikes,
                manager,
                ActivityExporter(db, clients, tracks, zones.sources, feed),
                UnitsRepository(profiles, Logger, UnitSystem.Metric),
                CombineSuggestions(db, clients, feed, tracks, Clock.System),
                BlockRepository(clients, writer, outbox, feed.state, Clock.System),
                ReportRepository(clients),
                SegmentRepository(clients),
                SiteRepository(clients),
                segmentsOf(clients).let { OwnGroups(it.groups, it.store) },
                RaceOptInRepository(clients, writer, Clock.System),
                testAuthRepository(sessions, db, http),
                shareLinks = TEST_SHARE_LINKS,
                bluesky = bluesky,
            )
        }
    }

    @Test
    fun someoneElsesActivityCantBeManaged() = runTest {
        presenterTestOf(presenter(uri(Did("did:plc:bob"), "3kbob"))) {
            assertNull(awaitLoaded().manage)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aRecordingCantBeUngroupedWhileItsGroupFailsToLoadAndSaysNothing() = runTest {
        failMain = true
        presenterTestOf(presenter(uri(alice, "3krec1"))) {
            val manage = assertNotNull(awaitLoaded().manage)
            assertFalse(manage.canUngroup)
            assertNull(manage.error, "the group's count is extra")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aRecordingStillUngroupsAtOnceWhenComingBack() = runTest {
        val registry = RetainedStateRegistry()
        var shown by mutableStateOf(true)
        val recording = presenter(uri(alice, "3krec1"))
        presenterTestOf({
            withCompositionLocals(LocalRetainedStateRegistry provides registry) {
                if (shown) recording() else ActivityDetailState(eventSink = {})
            }
        }) {
            awaitUntil { it.page()?.manage?.canUngroup == true }
            registry.saveAll()
            shown = false
            awaitUntil { it.page() == null }
            failMain = true
            shown = true
            assertEquals(true, awaitItem().page()?.manage?.canUngroup, "known at once, and kept through the failed reload")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun onlyAGroupOfTwoCanBeUngrouped() = runTest {
        presenterTestOf(presenter(main)) {
            val manage = assertNotNull(awaitLoaded().manage)
            assertTrue(manage.canUngroup)
            assertEquals(1, manage.otherRecordings)
            cancelAndIgnoreRemainingEvents()
        }
        presenterTestOf(presenter(uri(alice, "3krec1"))) {
            assertNotNull(awaitUntil { it.page()?.manage?.canUngroup == true })
            cancelAndIgnoreRemainingEvents()
        }

        recordings = listOf("3krec1", "3krec2")
        presenterTestOf(presenter(main)) {
            val manage = assertNotNull(awaitLoaded().manage)
            assertFalse(manage.canUngroup)
            assertEquals(2, manage.otherRecordings)
            cancelAndIgnoreRemainingEvents()
        }
        presenterTestOf(presenter(uri(alice, "3krec1"))) {
            assertFalse(assertNotNull(awaitLoaded().manage).canUngroup)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun deletingLeavesThePageAndATapWhileItRunsDoesNothing() = runTest {
        recordings = emptyList()
        gate = CompletableDeferred()
        val navigator = FakeNavigator(ActivityDetailScreen(main))
        presenterTestOf(presenter(main, navigator)) {
            val loaded = awaitLoaded()
            assertEquals(0, loaded.manage?.otherRecordings)
            loaded.eventSink(ActivityDetailEvent.Delete(withRecordings = false))
            awaitUntil { it.page()?.manage?.busy == true }
            loaded.eventSink(ActivityDetailEvent.Delete(withRecordings = false))

            gate.complete(Unit)
            navigator.awaitPop()
            assertEquals(listOf("delete ${Nsid.FEED_ACTIVITY}/3kmain", "delete ${Nsid.FEED_ACTIVITY_STREAMS}/3kmain"), writes)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun deletingAPostedActivityKeepsItsBlueskyPostUnlessAsked() = runTest {
        recordings = emptyList()
        post = AtUri("at://did:plc:alice/app.bsky.feed.post/3kpost")
        val navigator = FakeNavigator(ActivityDetailScreen(main))
        presenterTestOf(presenter(main, navigator)) {
            val loaded = awaitLoaded()
            assertEquals(true, loaded.manage?.blueskyPost)
            assertNull(loaded.manage?.stillPosted, "a Public activity's post is no surprise")
            loaded.eventSink(ActivityDetailEvent.Delete(withRecordings = false))
            navigator.awaitPop()
            assertEquals(emptyMap(), bluesky.changes.value)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun deletingAPostedActivityCanDeleteItsBlueskyPostToo() = runTest {
        recordings = emptyList()
        post = AtUri("at://did:plc:alice/app.bsky.feed.post/3kpost")
        val navigator = FakeNavigator(ActivityDetailScreen(main))
        presenterTestOf(presenter(main, navigator)) {
            awaitLoaded().eventSink(ActivityDetailEvent.Delete(withRecordings = false, deletePost = true))
            navigator.awaitPop()
            assertEquals(mapOf<String, AtUri?>("3kmain" to null), bluesky.changes.value)
            assertTrue("delete ${Nsid.FEED_ACTIVITY}/3kmain" in writes)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aNarrowedActivitysPostIsDeletedFromItsNotice() = runTest {
        recordings = emptyList()
        post = AtUri("at://did:plc:alice/app.bsky.feed.post/3kpost")
        tier = "followers"
        presenterTestOf(presenter(main)) {
            val loaded = awaitLoaded()
            assertEquals("https://bsky.app/profile/did:plc:alice/post/3kpost", loaded.manage?.stillPosted)
            loaded.eventSink(ActivityDetailEvent.DeleteBlueskyPost)
            awaitUntil { it.page()?.manage?.let { manage -> manage.stillPosted == null } == true }
            assertEquals(mapOf<String, AtUri?>("3kmain" to null), bluesky.changes.value)
            assertFalse("delete ${Nsid.FEED_ACTIVITY}/3kmain" in writes, "the activity stays")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aPostDeletedInBlueskyIsOfferedAgain() = runTest {
        recordings = emptyList()
        post = AtUri("at://did:plc:alice/app.bsky.feed.post/3kpost")
        postGone = true
        presenterTestOf(presenter(main)) {
            val page = awaitUntil { it.page()?.blueskyPost == BlueskyPostRow.Offer }.page()
            assertEquals(false, page?.manage?.blueskyPost, "nothing left to delete")
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** The app restarted with the post still waiting: a second post must not be offered. */
    @Test
    fun aPostLeftQueuedByAnEarlierRunShowsAsPending() = runTest {
        recordings = emptyList()
        val shown = presenter(main)
        blueskyBeforeRestart.post(AtUri(main), "Lunch ride", LinkCard("https://example.test/x", "Lunch ride", "", image = null))
        presenterTestOf(shown) {
            var state = awaitItem()
            while (state.page()?.blueskyPost != BlueskyPostRow.Pending) {
                assertTrue(state.page()?.blueskyPost != BlueskyPostRow.Offer, "never offered while it waits")
                state = awaitItem()
            }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aPostThatCantBeLookedForStaysShown() = runTest {
        recordings = emptyList()
        post = AtUri("at://did:plc:alice/app.bsky.feed.post/3kpost")
        tier = "followers"
        failGetRecord = true
        presenterTestOf(presenter(main)) {
            awaitUntil { it.page()?.manage?.stillPosted != null }
            testScheduler.advanceUntilIdle()
            assertEquals(emptyMap(), bluesky.changes.value)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aSessionWithoutThePostScopeNeverQueuesAPostsDelete() = runTest {
        recordings = emptyList()
        post = AtUri("at://did:plc:alice/app.bsky.feed.post/3kpost")
        tier = "followers"
        scope = "atproto repo:${Nsid.FEED_ACTIVITY}"
        presenterTestOf(presenter(main)) {
            val loaded = awaitLoaded()
            assertNotNull(loaded.manage?.stillPosted)
            assertEquals(false, loaded.manage?.canDeletePost, "the notice offers Sign in again")
            loaded.eventSink(ActivityDetailEvent.DeleteBlueskyPost)
            testScheduler.advanceUntilIdle()
            assertEquals(emptyMap(), bluesky.changes.value)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun deletingOnlyTheMainActivityKeepsItsRecordings() = runTest {
        val navigator = FakeNavigator(ActivityDetailScreen(main))
        presenterTestOf(presenter(main, navigator)) {
            awaitLoaded().eventSink(ActivityDetailEvent.Delete(withRecordings = false))
            navigator.awaitPop()
            assertEquals(
                listOf(
                    "put ${Nsid.FEED_ACTIVITY}/3krec1",
                    "delete ${Nsid.FEED_ACTIVITY}/3kmain",
                    "delete ${Nsid.FEED_ACTIVITY_STREAMS}/3kmain",
                ),
                writes,
            )
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun ungroupingStaysOnThePageWithTheRecordingGone() = runTest {
        val navigator = FakeNavigator(ActivityDetailScreen(main))
        presenterTestOf(presenter(main, navigator)) {
            awaitLoaded().eventSink(ActivityDetailEvent.Ungroup)
            val ungrouped = awaitUntil { it.page()?.activity?.recordings == null }.page()!!
            assertFalse(assertNotNull(ungrouped.manage).canUngroup)
            assertEquals(listOf("put ${Nsid.FEED_ACTIVITY}/3krec1"), writes)
            navigator.assertPopIsEmpty()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aFailedDeleteShowsAnErrorAndStays() = runTest {
        failGetRecord = true
        val navigator = FakeNavigator(ActivityDetailScreen(main))
        presenterTestOf(presenter(main, navigator)) {
            awaitLoaded().eventSink(ActivityDetailEvent.Delete(withRecordings = false))
            val failed = awaitUntil { it.page()?.manage?.error != null }.page()!!
            assertEquals(UiError.Kind.DeleteActivity, failed.manage?.error?.kind)
            assertTrue(writes.isEmpty())
            navigator.assertPopIsEmpty()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun anUngroupTheGrantDoesntCoverAsksToSignInAgain() = runTest {
        scopeMissing = true
        presenterTestOf(presenter(main)) {
            awaitLoaded().eventSink(ActivityDetailEvent.Ungroup)
            val failed = awaitUntil { it.page()?.manage?.error != null }.page()!!
            assertEquals(UiError.Kind.SignInAgain, failed.manage?.error?.kind, "not a generic ungroup failure")
            assertTrue(writes.isEmpty())
            cancelAndIgnoreRemainingEvents()
        }
    }

    private suspend fun ReceiveTurbine<ActivityDetailState>.awaitLoaded() = awaitUntil { it.page() != null }.page()!!
}
