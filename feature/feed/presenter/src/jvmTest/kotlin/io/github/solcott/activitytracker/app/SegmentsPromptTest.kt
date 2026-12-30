package io.github.solcott.activitytracker.app

import app.cash.turbine.ReceiveTurbine
import co.touchlab.kermit.Logger
import com.slack.circuit.test.FakeNavigator
import io.github.solcott.activitytracker.app.feed.FeedEvent
import io.github.solcott.activitytracker.app.feed.FeedPresenter
import io.github.solcott.activitytracker.app.feed.FeedScreen
import io.github.solcott.activitytracker.app.feed.FeedState
import io.github.solcott.activitytracker.app.mentions.OwnTextMentions
import io.github.solcott.activitytracker.data.activity.ActivityPlaces
import io.github.solcott.activitytracker.data.activity.ActivityRepository
import io.github.solcott.activitytracker.data.activity.AthleteWeek
import io.github.solcott.activitytracker.data.activity.PrivacyZones
import io.github.solcott.activitytracker.data.activity.RejectedChanges
import io.github.solcott.activitytracker.data.activity.UploadQueue
import io.github.solcott.activitytracker.data.activity.testFormy
import io.github.solcott.activitytracker.data.clubs.testClubEventRepository
import io.github.solcott.activitytracker.data.clubs.testClubRepository
import io.github.solcott.activitytracker.data.di.signedInTestSession
import io.github.solcott.activitytracker.data.feed.FeedDiscards
import io.github.solcott.activitytracker.data.feed.FeedRepository
import io.github.solcott.activitytracker.data.feedstate.LocalLikes
import io.github.solcott.activitytracker.data.goals.GoalCelebrations
import io.github.solcott.activitytracker.data.goals.GoalRepository
import io.github.solcott.activitytracker.data.importsave.testImportSaves
import io.github.solcott.activitytracker.data.moderation.ReportRepository
import io.github.solcott.activitytracker.data.profile.BlueskyFollows
import io.github.solcott.activitytracker.data.profile.BlueskyProfileReader
import io.github.solcott.activitytracker.data.profile.BlueskySuggestionsDismissal
import io.github.solcott.activitytracker.data.profile.OnboardingCheck
import io.github.solcott.activitytracker.data.segments.GroupChoice
import io.github.solcott.activitytracker.data.sport.RecentActivityTypes
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.data.units.UnitsRepository
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.AppScopes
import io.github.solcott.activitytracker.lexicon.app.GetTimeline
import io.github.solcott.activitytracker.lexicon.app.ofActivities
import io.github.solcott.activitytracker.location.UnsupportedLocationTracker
import io.github.solcott.uistate.isLoading
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.http.headersOf
import java.util.Collections
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * The feed's one-time questions about segment matching (`segments/segment-track`: the athlete is asked once) and grouping
 * (feed/group-activities), asked one after the other.
 */
class SegmentsPromptTest {
    private val did = "did:plc:alice"
    private val json = headersOf("Content-Type", "application/json")

    /** Alice's `actor.segmentPrefs` as JSON; null for none. */
    @Volatile private var prefs: String? = null

    /** Whether reading the setting fails, as offline. */
    @Volatile private var failPrefsReads = false

    /** Whether Alice has an activity with a track in her `self` space. */
    @Volatile private var hasTrack = true

    /** Whether writes to her spaces fail. */
    @Volatile private var failWrites = false

    private val prefsPuts: MutableList<String> = Collections.synchronizedList(mutableListOf())

    /** Alice's `actor.groupPrefs` as JSON; null for none. */
    @Volatile private var groups: String? = null

    private val groupPuts: MutableList<String> = Collections.synchronizedList(mutableListOf())

    private val http =
        HttpClient(
            MockEngine { request ->
                val collection = request.url.parameters["collection"]
                when (request.url.encodedPath) {
                    "/xrpc/com.atproto.server.getServiceAuth" -> respond("""{"token":"service-jwt"}""", headers = json)
                    // The AppView's DID document names its managing-app service, which creating a space needs.
                    "/.well-known/did.json" ->
                        respond(
                            """{"id":"did:web:appview.test","service":[
                               {"id":"#activitytracker_space","type":"AtprotoSpaceService","serviceEndpoint":"http://appview.test"}]}""",
                            headers = json,
                        )
                    "/xrpc/com.atproto.space.createSpace" ->
                        respond("""{"space":"at:space/$did/${Nsid.SPACE_ATHLETE}/self"}""", headers = json)
                    "/xrpc/com.atproto.space.getRecord" -> {
                        val value = if (collection == Nsid.ACTOR_GROUP_PREFS) groups else prefs
                        when {
                            collection != Nsid.ACTOR_SEGMENT_PREFS && collection != Nsid.ACTOR_GROUP_PREFS ->
                                respond("""{"error":"RecordNotFound"}""", HttpStatusCode.BadRequest, json)
                            failPrefsReads -> respond("""{"error":"InternalServerError"}""", HttpStatusCode.InternalServerError, json)
                            value == null -> respond("""{"error":"RecordNotFound"}""", HttpStatusCode.BadRequest, json)
                            else -> respond("""{"uri":"at://$did/$collection/self","cid":"bafyrecx","value":$value}""", headers = json)
                        }
                    }
                    "/xrpc/com.atproto.space.listRecords" -> {
                        val records =
                            if (collection == Nsid.FEED_ACTIVITY_TRACK && hasTrack) {
                                """[{"collection":"$collection","rkey":"3ktrack","cid":"bafyrecx","value":{}}]"""
                            } else {
                                "[]"
                            }
                        respond("""{"records":$records}""", headers = json)
                    }
                    "/xrpc/com.atproto.space.putRecord" -> {
                        if (failWrites) {
                            respond("""{"error":"InternalServerError"}""", HttpStatusCode.InternalServerError, json)
                        } else {
                            val input =
                                AtJson.parseToJsonElement((request.body as OutgoingContent.ByteArrayContent).bytes().decodeToString())
                            val record = input.jsonObject.getValue("record").jsonObject
                            if (input.jsonObject.getValue("collection").jsonPrimitive.content == Nsid.ACTOR_SEGMENT_PREFS) {
                                prefs = record.toString()
                                prefsPuts += record.toString()
                            }
                            if (input.jsonObject.getValue("collection").jsonPrimitive.content == Nsid.ACTOR_GROUP_PREFS) {
                                groups = record.toString()
                                groupPuts += record.toString()
                            }
                            respond("""{"uri":"at://$did/x/self","cid":"bafyrecx"}""", headers = json)
                        }
                    }
                    "/xrpc/${Nsid.FEED_GET_TIMELINE}" ->
                        respond(
                            AtJson.encodeToString(GetTimeline.Output.serializer(), GetTimeline.Output.ofActivities(emptyList())),
                            headers = json,
                        )
                    else -> respond("", HttpStatusCode.NotFound)
                }
            },
        ) {
            expectSuccess = false
        }

    /** Sends the last [feedTest]'s queued writes, returning how many weren't sent. */
    private var sync: suspend () -> Int = { 0 }

    @Suppress("LongMethod") // Builds each of the feed presenter's dependencies over one session, in a line each.
    private suspend fun feedTest(scope: String = AppScopes.DEFAULT_SCOPE, block: suspend ReceiveTurbine<FeedState>.() -> Unit) {
        val session = signedInTestSession(http, scope = scope)
        val (db, _, clients) = session
        val localLikes = LocalLikes()
        val feed = FeedRepository(db, clients, localLikes, Logger)
        val zones = TestZones(db, clients)
        val privacy = PrivacyZones(clients, Clock.System, Logger)
        val segments = testSegments(db, clients, zones.writer, zones.outbox, privacy, zones.tracks)
        val activities =
            ActivityRepository(
                db,
                clients,
                zones.outbox,
                zones.writer,
                zones.streams,
                zones.tracks,
                zones.sources,
                zones.devices,
                zones.store,
                ActivityPlaces(clients, Clock.System, Logger),
                privacy,
                zones.routes(privacy, feed),
                feed.state,
                localLikes,
                RecentActivityTypes(db, clients, feed),
                Clock.System,
                segments.tracks,
                segments.sweeper,
                testFormy(db, clients),
            )
        val profiles = zones.profiles()
        sync = { activities.sync() }
        val clubs = testClubRepository(session, http)
        val clubEvents = testClubEventRepository(session, http)
        presenterTestOf(
            {
                FeedPresenter(
                    FakeNavigator(FeedScreen),
                    feed,
                    activities,
                    profiles,
                    UnsupportedLocationTracker(),
                    Clock.System,
                    segments.prefs,
                    segments.groups,
                    UploadQueue(
                        db,
                        clients,
                        RejectedChanges(db, clients, zones.outbox, setOf(FeedDiscards(feed, localLikes, db))),
                        Clock.System,
                        testImportSaves(db),
                    ),
                    namesOf(db, clients, feed),
                    ReportRepository(clients),
                    blocksOf(db, clients, feed),
                    quotesOf(db, clients, feed),
                    goals = GoalRepository(clients, Clock.System, zones.goalSaves),
                    celebrations = GoalCelebrations(db, clients),
                    unitsRepository = UnitsRepository(profiles, Logger, UnitSystem.Metric),
                    athleteWeek = AthleteWeek(db, clients, feed, Clock.System, Logger),
                    clubs = clubs,
                    clubEvents = clubEvents,
                    searchHandoff = FakeSearchHandoff(),
                    onboarding = OnboardingCheck(db, clients, profiles, BlueskyProfileReader(clients)),
                    bluesky = BlueskyFollows(clients),
                    blueskyDismissal = BlueskySuggestionsDismissal(db, clients),
                    mentions = OwnTextMentions(feed, UnitsRepository(profiles, Logger, UnitSystem.Metric)),
                )
            },
            block = block,
        )
    }

    /** Waits out the first load, so the question has had its chance to show. */
    private suspend fun ReceiveTurbine<FeedState>.settled(): FeedState {
        awaitUntil { it.content.isLoading }
        return awaitUntil { !it.content.isLoading }
    }

    @Test
    fun groupingIsAskedOnlyOnceSegmentsAreAnsweredAndThenNeverAgain() = runTest {
        feedTest {
            val asked = awaitUntil { it.askSegments }
            assertFalse(asked.askGroups, "never both at once")
            asked.eventSink(FeedEvent.AnswerSegments(on = false))
            val groupsAsked = awaitUntil { it.askGroups }
            assertFalse(groupsAsked.askSegments)
            groupsAsked.eventSink(FeedEvent.AnswerGroups(GroupChoice.CONNECTED))
            awaitUntil { !it.askGroups }
            assertEquals(0, sync())
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals("connected", AtJson.parseToJsonElement(groupPuts.single()).jsonObject.getValue("mode").jsonPrimitive.content)

        feedTest {
            val settled = settled()
            assertFalse(settled.askSegments || settled.askGroups, "neither asked again")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun decliningGroupingStoresOff() = runTest {
        prefs = """{"matching":false,"updatedAt":"2026-10-15T12:00:00Z"}"""
        feedTest {
            awaitUntil { it.askGroups }.eventSink(FeedEvent.AnswerGroups(GroupChoice.OFF))
            awaitUntil { !it.askGroups }
            assertEquals(0, sync())
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals("off", AtJson.parseToJsonElement(groupPuts.single()).jsonObject.getValue("mode").jsonPrimitive.content)
    }

    @Test
    fun anAthleteWhoNeverChoseAndHasATrackIsAsked() = runTest {
        feedTest {
            awaitUntil { it.askSegments }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun turningItOnSavesTheSettingAndStopsAsking() = runTest {
        feedTest {
            awaitUntil { it.askSegments }.eventSink(FeedEvent.AnswerSegments(on = true))
            awaitUntil { !it.askSegments }
            assertEquals(0, sync())
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals("true", AtJson.parseToJsonElement(prefsPuts.single()).jsonObject.getValue("matching").jsonPrimitive.content)

        feedTest {
            assertFalse(settled().askSegments, "never asked again")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun notNowSavesItOffAndStopsAsking() = runTest {
        feedTest {
            awaitUntil { it.askSegments }.eventSink(FeedEvent.AnswerSegments(on = false))
            awaitUntil { !it.askSegments }
            assertEquals(0, sync())
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals("false", AtJson.parseToJsonElement(prefsPuts.single()).jsonObject.getValue("matching").jsonPrimitive.content)

        feedTest {
            assertFalse(settled().askSegments, "declining is remembered on every device")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun anAnswerThatCantBeSentYetStopsAskingAndIsSentLater() = runTest {
        failWrites = true
        feedTest {
            awaitUntil { it.askSegments }.eventSink(FeedEvent.AnswerSegments(on = true))
            val answered = awaitUntil { !it.askSegments }
            assertNull(answered.error)
            assertEquals(1, sync(), "queued, the PDS failing")
            assertTrue(prefsPuts.isEmpty())
            failWrites = false
            assertEquals(0, sync())
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals("true", AtJson.parseToJsonElement(prefsPuts.single()).jsonObject.getValue("matching").jsonPrimitive.content)
    }

    @Test
    fun anUnreadableSettingIsntTakenAsNeverAsked() = runTest {
        failPrefsReads = true
        feedTest {
            assertFalse(settled().askSegments)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun anAthleteWithoutATrackIsntAsked() = runTest {
        hasTrack = false
        feedTest {
            assertFalse(settled().askSegments)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aSessionWithoutTheScopeIsntAsked() = runTest {
        val scope = "atproto transition:generic space:${Nsid.SPACE_ATHLETE}?collection=${Nsid.FEED_ACTIVITY}"
        feedTest(scope) {
            assertFalse(settled().askSegments)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
