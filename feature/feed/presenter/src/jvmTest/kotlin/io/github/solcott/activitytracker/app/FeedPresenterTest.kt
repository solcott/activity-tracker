package io.github.solcott.activitytracker.app

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withCompositionLocals
import app.cash.turbine.ReceiveTurbine
import co.touchlab.kermit.Logger
import com.slack.circuit.retained.LocalRetainedStateRegistry
import com.slack.circuit.retained.RetainedStateRegistry
import com.slack.circuit.test.FakeNavigator
import io.github.solcott.activitytracker.activityfile.TimeZones
import io.github.solcott.activitytracker.app.activitylist.ActivityListEvent
import io.github.solcott.activitytracker.app.club.ClubEventScreen
import io.github.solcott.activitytracker.app.club.ClubScreen
import io.github.solcott.activitytracker.app.comments.CommentsScreen
import io.github.solcott.activitytracker.app.feed.FeedEvent
import io.github.solcott.activitytracker.app.feed.FeedPresenter
import io.github.solcott.activitytracker.app.feed.FeedScope
import io.github.solcott.activitytracker.app.feed.FeedScreen
import io.github.solcott.activitytracker.app.feed.FeedState
import io.github.solcott.activitytracker.app.feed.ImportBatchScreen
import io.github.solcott.activitytracker.app.feedfilter.DateRange
import io.github.solcott.activitytracker.app.feedfilter.FeedFilter
import io.github.solcott.activitytracker.app.feedfilter.FeedFilterScreen
import io.github.solcott.activitytracker.app.mentions.OwnTextMentions
import io.github.solcott.activitytracker.app.onboarding.OnboardingScreen
import io.github.solcott.activitytracker.app.people.BlueskyGlimpseEvent
import io.github.solcott.activitytracker.app.posts.PostEvent
import io.github.solcott.activitytracker.app.posts.QuoteEvent
import io.github.solcott.activitytracker.app.record.ImportActivityScreen
import io.github.solcott.activitytracker.app.record.ManualActivityScreen
import io.github.solcott.activitytracker.app.record.RecordScreen
import io.github.solcott.activitytracker.app.search.AthleteSearchScreen
import io.github.solcott.activitytracker.app.search.BlueskySuggestionsScreen
import io.github.solcott.activitytracker.app.shell.ShellAddKind
import io.github.solcott.activitytracker.app.uploads.UploadsScreen
import io.github.solcott.activitytracker.data.activity.ActivityPlaces
import io.github.solcott.activitytracker.data.activity.ActivityRepository
import io.github.solcott.activitytracker.data.activity.AthleteWeek
import io.github.solcott.activitytracker.data.activity.BulkWrites
import io.github.solcott.activitytracker.data.activity.OutboxWriter
import io.github.solcott.activitytracker.data.activity.PrivacyZones
import io.github.solcott.activitytracker.data.activity.RejectedChanges
import io.github.solcott.activitytracker.data.activity.UploadQueue
import io.github.solcott.activitytracker.data.activity.testFormy
import io.github.solcott.activitytracker.data.clubs.ClubEventRepository
import io.github.solcott.activitytracker.data.clubs.ClubRepository
import io.github.solcott.activitytracker.data.clubs.testClubEventRepository
import io.github.solcott.activitytracker.data.clubs.testClubRepository
import io.github.solcott.activitytracker.data.db.AppDatabase
import io.github.solcott.activitytracker.data.db.OutboxEntity
import io.github.solcott.activitytracker.data.di.SessionClients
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
import io.github.solcott.activitytracker.data.profile.ProfileRepository
import io.github.solcott.activitytracker.data.segments.GroupPrefsRepository
import io.github.solcott.activitytracker.data.segments.SegmentPrefsRepository
import io.github.solcott.activitytracker.data.sport.RecentActivityTypes
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.data.units.UnitsRepository
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.ActivityViewerState
import io.github.solcott.activitytracker.lexicon.app.AppScopes
import io.github.solcott.activitytracker.lexicon.app.ClubAccess
import io.github.solcott.activitytracker.lexicon.app.ClubEventKind
import io.github.solcott.activitytracker.lexicon.app.ClubEventView
import io.github.solcott.activitytracker.lexicon.app.ClubKind
import io.github.solcott.activitytracker.lexicon.app.ClubViewBasic
import io.github.solcott.activitytracker.lexicon.app.ClubVisibility
import io.github.solcott.activitytracker.lexicon.app.GetAuthorActivitiesByStart
import io.github.solcott.activitytracker.lexicon.app.GetClubs
import io.github.solcott.activitytracker.lexicon.app.GetGoals
import io.github.solcott.activitytracker.lexicon.app.GetTimeline
import io.github.solcott.activitytracker.lexicon.app.GetUpcomingEvents
import io.github.solcott.activitytracker.lexicon.app.GoalEvery
import io.github.solcott.activitytracker.lexicon.app.GoalKind
import io.github.solcott.activitytracker.lexicon.app.GoalMeasure
import io.github.solcott.activitytracker.lexicon.app.GoalOutcome
import io.github.solcott.activitytracker.lexicon.app.GoalPeriodView
import io.github.solcott.activitytracker.lexicon.app.GoalRecord
import io.github.solcott.activitytracker.lexicon.app.GoalState
import io.github.solcott.activitytracker.lexicon.app.GoalTarget
import io.github.solcott.activitytracker.lexicon.app.GoalView
import io.github.solcott.activitytracker.lexicon.app.ImportCardView
import io.github.solcott.activitytracker.lexicon.app.PostEmbedView
import io.github.solcott.activitytracker.lexicon.app.PostProposalStatus
import io.github.solcott.activitytracker.lexicon.app.PostView
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.SportCount
import io.github.solcott.activitytracker.lexicon.app.UpcomingClubEvent
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.ofActivities
import io.github.solcott.activitytracker.lexicon.atproto.Space
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import io.github.solcott.activitytracker.lexicon.community.CalendarEventStatus
import io.github.solcott.activitytracker.location.FakeLocationTracker
import io.github.solcott.activitytracker.location.LocationTracker
import io.github.solcott.activitytracker.location.UnsupportedLocationTracker
import io.github.solcott.dataresult.DataError
import io.github.solcott.dataresult.Origin
import io.github.solcott.uistate.errorOrNull
import io.github.solcott.uistate.hasLoaded
import io.github.solcott.uistate.isLoading
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import java.util.Collections
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.atStartOfDayIn
import kotlinx.serialization.json.JsonObject

@Suppress("LargeClass") // One test per part of the feed, each composing the presenter over the same fake PDS and AppView.
class FeedPresenterTest {
    private val http = HttpClient(MockEngine { respond("", HttpStatusCode.NotFound) }) { expectSuccess = false }

    @Suppress("LongParameterList") // What each test reaches for.
    private class Repos(
        val feed: FeedRepository,
        val activities: ActivityRepository,
        val profiles: ProfileRepository,
        val segmentPrefs: SegmentPrefsRepository,
        val groupPrefs: GroupPrefsRepository,
        val rejected: RejectedChanges,
        val db: AppDatabase,
        val clients: SessionClients,
        val goals: GoalRepository,
        val units: UnitsRepository,
        val clubs: ClubRepository,
        val clubEvents: ClubEventRepository,
    )

    private suspend fun repos(http: HttpClient = this.http): Repos {
        val session = signedInTestSession(http)
        val (db, _, clients) = session
        val localLikes = LocalLikes()
        val feed = FeedRepository(db, clients, localLikes, Logger)
        val zones = TestZones(db, clients)
        val privacy = PrivacyZones(clients, Clock.System, Logger)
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
                testSegments(db, clients, zones.writer, zones.outbox, privacy, zones.tracks).tracks,
                testSegments(db, clients, zones.writer, zones.outbox, privacy, zones.tracks).sweeper,
                testFormy(db, clients),
            )
        return Repos(
            feed,
            activities,
            zones.profiles(),
            segmentsOf(clients).prefs,
            segmentsOf(clients).groups,
            RejectedChanges(db, clients, zones.outbox, setOf(FeedDiscards(feed, localLikes, db))),
            db,
            clients,
            GoalRepository(clients, Clock.System, zones.goalSaves),
            UnitsRepository(zones.profiles(), Logger, UnitSystem.Metric),
            testClubRepository(session, http),
            testClubEventRepository(session, http),
        )
    }

    @Suppress("LongParameterList") // Each a fake a test may replace, defaulted for the rest.
    private suspend fun presenterTest(
        navigator: FakeNavigator,
        tracker: LocationTracker,
        seed: suspend Repos.() -> Unit = {},
        http: HttpClient = this.http,
        athleteWeek: CompletableDeferred<AthleteWeek>? = null,
        block: suspend ReceiveTurbine<FeedState>.() -> Unit,
    ) {
        val r = repos(http).apply { seed() }
        val week = AthleteWeek(r.db, r.clients, r.feed, Clock.System, Logger)
        athleteWeek?.complete(week)
        val uploads = UploadQueue(r.db, r.clients, r.rejected, Clock.System, testImportSaves(r.db))
        val names = namesOf(r.db, r.clients, r.feed)
        val reports = ReportRepository(r.clients)
        val blocks = blocksOf(r.db, r.clients, r.feed)
        presenterTestOf(
            {
                FeedPresenter(
                    navigator,
                    r.feed,
                    r.activities,
                    r.profiles,
                    tracker,
                    Clock.System,
                    r.segmentPrefs,
                    r.groupPrefs,
                    uploads,
                    names,
                    reports,
                    blocks,
                    quotesOf(r.db, r.clients, r.feed),
                    r.goals,
                    GoalCelebrations(r.db, r.clients),
                    r.units,
                    week,
                    r.clubs,
                    r.clubEvents,
                    handoff,
                    OnboardingCheck(r.db, r.clients, r.profiles, BlueskyProfileReader(r.clients)),
                    BlueskyFollows(r.clients),
                    BlueskySuggestionsDismissal(r.db, r.clients),
                    OwnTextMentions(r.feed, r.units),
                )
            },
            block = block,
        )
    }

    /** Where Find athletes hands its query (feed/feed-cards). */
    private val handoff = FakeSearchHandoff()

    /** How many times Coming up and the athlete's clubs were read (feed/feed-cards). */
    private val upcomingReads = AtomicInteger()
    private val clubsReads = AtomicInteger()

    /** Whether Coming up's read fails with a server error. */
    @Volatile private var upcomingFails = false

    /** The athlete's goals the AppView serves (goals/goals-page), or null for a server error. */
    @Volatile private var goalsServed: List<GoalView>? = emptyList()

    private fun weeklyGoal(outcome: String) =
        GoalView(
            uri = AtUri.of(Did("did:plc:alice"), Nsid.GOAL_GOAL, "3kweekly"),
            cid = Cid("bafygoal"),
            record =
                GoalRecord(
                    kind = GoalKind.VOLUME,
                    createdAt = Instant.parse("2026-03-01T09:00:00Z"),
                    measure = GoalMeasure.DISTANCE,
                    every = GoalEvery.WEEK,
                    start = "2026-03-02",
                    targets = listOf(GoalTarget(from = "2026-03-02", value = 40_000)),
                ),
            state = GoalState.ACTIVE,
            current = GoalPeriodView(start = "2026-03-02", end = "2026-03-08", target = 40_000, value = 41_000, outcome = outcome),
        )

    /** What Coming up's read answers. */
    private var upcomingEvents = emptyList<ClubEventView>()

    /** Feed queries the AppView received: the method and its params. */
    private val queries: MutableList<Pair<String, Map<String, List<String>>>> = Collections.synchronizedList(mutableListOf())

    /** An AppView that records feed queries and answers a `type`-filtered one with a ride. */
    private val appView =
        HttpClient(
            MockEngine { request ->
                val json = headersOf("Content-Type", "application/json")
                val path = request.url.encodedPath
                when {
                    path == "/xrpc/com.atproto.server.getServiceAuth" -> respond("""{"token":"service-jwt"}""", headers = json)
                    path == "/xrpc/com.atproto.server.describeServer" ->
                        respond("""{"did":"did:web:pds.test","availableUserDomains":[".test"]}""", headers = json)
                    path == "/xrpc/com.atproto.space.getSpace" && request.url.parameters["space"] == null ->
                        if (spacesSupported) {
                            respond(
                                """{"error":"InvalidRequest","message":"${Space.GetSpace.INVALID_PARAMS}"}""",
                                HttpStatusCode.BadRequest,
                                json,
                            )
                        } else {
                            respond("""{"error":"MethodNotImplemented"}""", HttpStatusCode.NotImplemented, json)
                        }
                    path == "/xrpc/com.atproto.space.getRecord" && request.url.parameters["collection"] == Nsid.ACTOR_PRIVACY_ZONES -> {
                        zonesReads.incrementAndGet()
                        zonesRead.complete(Unit)
                        zonesGate?.await()
                        respond("""{"error":"RecordNotFound"}""", HttpStatusCode.BadRequest, json)
                    }
                    path.endsWith(GetUpcomingEvents.method.nsid) -> {
                        upcomingReads.incrementAndGet()
                        if (upcomingFails) return@MockEngine respond("", HttpStatusCode.InternalServerError)
                        respond(
                            AtJson.encodeToString(
                                GetUpcomingEvents.Output.serializer(),
                                GetUpcomingEvents.Output(upcomingEvents.map { UpcomingClubEvent(it, club = lonePeak) }),
                            ),
                            headers = json,
                        )
                    }
                    path.endsWith(GetClubs.method.nsid) -> {
                        clubsReads.incrementAndGet()
                        respond(AtJson.encodeToString(GetClubs.Output.serializer(), GetClubs.Output(listOf(lonePeak))), headers = json)
                    }
                    path == "/xrpc/${Nsid.FEED_GET_AUTHOR_ACTIVITIES_BY_START}" -> {
                        weekReads.incrementAndGet()
                        weekRead.complete(Unit)
                        respond(
                            AtJson.encodeToString(
                                GetAuthorActivitiesByStart.Output.serializer(),
                                GetAuthorActivitiesByStart.Output(emptyList()),
                            ),
                            headers = json,
                        )
                    }
                    path == "/xrpc/${Nsid.FEED_GET_TIMELINE}" || path == "/xrpc/${Nsid.FEED_GET_AUTHOR_ACTIVITIES}" -> {
                        val params = request.url.parameters.entries().associate { it.key to it.value }
                        queries += path.removePrefix("/xrpc/") to params
                        feedGate?.await()
                        if (feedFails) return@MockEngine respond("", HttpStatusCode.InternalServerError)
                        val activities = if ("type" in params) listOf(ride) else timeline
                        respond(
                            AtJson.encodeToString(GetTimeline.Output.serializer(), GetTimeline.Output.ofActivities(activities)),
                            headers = json,
                        )
                    }
                    path == "/xrpc/${Nsid.GOAL_GET_GOALS}" -> {
                        val served = goalsServed ?: return@MockEngine respond("", HttpStatusCode.InternalServerError)
                        respond(AtJson.encodeToString(GetGoals.Output.serializer(), GetGoals.Output(served)), headers = json)
                    }
                    // The athlete's Bluesky follows, when a test gives them one (graph/bluesky-suggestions).
                    followsBob &&
                        path == "/xrpc/com.atproto.repo.listRecords" &&
                        request.url.parameters["collection"] == "app.bsky.graph.follow" ->
                        respond(
                            """{"records":[{"uri":"at://did:plc:alice/app.bsky.graph.follow/3kf","cid":"bafyf",""" +
                                """"value":{"${'$'}type":"app.bsky.graph.follow","subject":"did:plc:bob",""" +
                                """"createdAt":"2026-03-01T00:00:00Z"}}]}""",
                            headers = json,
                        )
                    followsBob && path == "/xrpc/${Nsid.GRAPH_GET_BLUESKY_MATCHES}" ->
                        respond("""{"profiles":[{"did":"did:plc:bob","handle":"bob.test"}]}""", headers = json)
                    else -> respond("", HttpStatusCode.NotFound)
                }
            },
        ) {
            expectSuccess = false
        }

    /** Whether the athlete follows Bob on Bluesky, who uses the app (graph/bluesky-suggestions). */
    @Volatile private var followsBob = false

    /** How many times the athlete's week was read (goals/athlete-week). */
    private val weekReads = AtomicInteger()

    /** Completed once the athlete's week is first read. */
    private val weekRead = CompletableDeferred<Unit>()

    /** Holds the privacy zones read (the route re-trim) until completed; null answers at once. */
    private var zonesGate: CompletableDeferred<Unit>? = null
    private val zonesReads = AtomicInteger()

    /** Completed once the privacy zones are first read. */
    private val zonesRead = CompletableDeferred<Unit>()

    /** Holds feed queries until completed, so the test sees one in flight; null answers at once. */
    private var feedGate: CompletableDeferred<Unit>? = null

    /** Whether feed queries fail with a server error. */
    private var feedFails = false

    /** What an unfiltered timeline query answers. */
    private var timeline = emptyList<ActivityView>()

    /** Whether the PDS serves Spaces, which each session probes at its start (`getSpace` without its `space`). */
    private var spacesSupported = true

    private val bobsFollowersRun =
        ActivityView(
            uri = AtUri.of(Did("did:plc:bob"), Nsid.FEED_ACTIVITY, "3kbob"),
            cid = Cid("bafy3kbob"),
            author = ProfileViewBasic(did = Did("did:plc:bob"), handle = Handle("bob.test")),
            record =
                ActivityRecord(
                    "run",
                    startedAt = Instant.parse("2026-03-05T08:00:00Z"),
                    elapsedTime = 1800,
                    createdAt = Instant.parse("2026-03-05T09:00:00Z"),
                ),
            likeCount = 0,
            commentCount = 0,
            indexedAt = Instant.parse("2026-03-05T09:00:00Z"),
            visibility = Visibility.FOLLOWERS,
            viewer = ActivityViewerState(),
        )

    private val lonePeak =
        ClubViewBasic(
            did = Did("did:plc:lonepeak"),
            handle = Handle("lonepeak.clubs.test"),
            displayName = "Lone Peak Riders",
            sports = listOf("ride"),
            kind = ClubKind.CLUB,
            joinPolicy = "approval",
            visibility = ClubVisibility.PUBLIC,
            memberCount = 37,
            access = ClubAccess.FULL,
        )

    private fun clubEvent(rkey: String) =
        ClubEventView(
            uri = AtUri.of(Did("did:plc:lonepeak"), Nsid.CALENDAR_EVENT, rkey),
            cid = Cid("bafyrei$rkey"),
            club = Did("did:plc:lonepeak"),
            name = "Ride $rkey",
            startsAt = Clock.System.now() + 24.hours,
            endsAt = Clock.System.now() + 26.hours,
            status = CalendarEventStatus.SCHEDULED,
            kind = ClubEventKind.WORKOUT,
            timeZone = "America/Denver",
            paceGroups = emptyList(),
            goingCount = 3,
            canRsvp = true,
            canEdit = false,
            indexedAt = Clock.System.now(),
        )

    private val ride =
        ActivityView(
            uri = AtUri.of(Did("did:plc:alice"), Nsid.FEED_ACTIVITY, "3kride"),
            cid = Cid("bafy3kride"),
            author = ProfileViewBasic(did = Did("did:plc:alice"), handle = Handle("alice.test")),
            record =
                ActivityRecord(
                    "ride",
                    startedAt = Instant.parse("2026-03-05T08:00:00Z"),
                    elapsedTime = 1800,
                    createdAt = Instant.parse("2026-03-05T09:00:00Z"),
                ),
            likeCount = 0,
            commentCount = 0,
            indexedAt = Instant.parse("2026-03-05T09:00:00Z"),
        )

    @Suppress("LongMethod") // Builds each of the feed presenter's dependencies over one session, in a line each.
    private suspend fun filterTest(
        scope: String = AppScopes.DEFAULT_SCOPE,
        registry: RetainedStateRegistry = RetainedStateRegistry(),
        shown: () -> Boolean = { true },
        navigator: FakeNavigator = FakeNavigator(FeedScreen),
        block: suspend ReceiveTurbine<FeedState>.() -> Unit,
    ) {
        val session = signedInTestSession(appView, scope = scope)
        val (db, _, clients) = session
        clients.resolveSpacesSupport()
        val localLikes = LocalLikes()
        val feed = FeedRepository(db, clients, localLikes, Logger)
        val zones = TestZones(db, clients)
        val privacy = PrivacyZones(clients, Clock.System, Logger)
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
                testSegments(db, clients, zones.writer, zones.outbox, privacy, zones.tracks).tracks,
                testSegments(db, clients, zones.writer, zones.outbox, privacy, zones.tracks).sweeper,
                testFormy(db, clients),
            )
        val profiles = zones.profiles()
        val rejected = RejectedChanges(db, clients, zones.outbox, setOf(FeedDiscards(feed, localLikes, db)))
        val uploads = UploadQueue(db, clients, rejected, Clock.System, testImportSaves(db))
        val clubs = testClubRepository(session, appView)
        val clubEvents = testClubEventRepository(session, appView)
        // The last state, marked [awayMark], stands in for the feed while another screen covers it (not [shown]).
        var last: FeedState? = null
        presenterTestOf(
            {
                withCompositionLocals(LocalRetainedStateRegistry provides registry) {
                    if (!shown()) return@withCompositionLocals checkNotNull(last).copy(error = awayMark)
                    FeedPresenter(
                            navigator,
                            feed,
                            activities,
                            profiles,
                            UnsupportedLocationTracker(),
                            Clock.System,
                            segmentsOf(clients).prefs,
                            segmentsOf(clients).groups,
                            uploads,
                            namesOf(db, clients, feed),
                            ReportRepository(clients),
                            blocksOf(db, clients, feed),
                            quotesOf(db, clients, feed),
                            GoalRepository(clients, Clock.System, zones.goalSaves),
                            GoalCelebrations(db, clients),
                            UnitsRepository(profiles, Logger, UnitSystem.Metric),
                            AthleteWeek(db, clients, feed, Clock.System, Logger),
                            clubs,
                            clubEvents,
                            handoff,
                            OnboardingCheck(db, clients, profiles, BlueskyProfileReader(clients)),
                            BlueskyFollows(clients),
                            BlueskySuggestionsDismissal(db, clients),
                            OwnTextMentions(feed, UnitsRepository(profiles, Logger, UnitSystem.Metric)),
                        )
                        .also { last = it }
                }
            },
            block = block,
        )
    }

    /** Marks the stand-in state while the feed is covered. */
    private val awayMark = UiError(UiError.Kind.LoadFeed)

    /** Waits out the refresh in flight and returns the settled state. */
    private suspend fun ReceiveTurbine<FeedState>.awaitRefreshed(): FeedState {
        awaitUntil { it.content.isLoading }
        return awaitUntil { !it.content.isLoading }
    }

    /** Bob's Followers post sharing a proposal (feed/posts), as the viewer sees it. */
    private val bobsFollowersPost =
        PostView(
            uri = AtUri.of(Did("did:plc:bob"), Nsid.FEED_POST, "3kpost"),
            cid = Cid("bafypost"),
            author = ProfileViewBasic(did = Did("did:plc:bob"), handle = Handle("bob.test")),
            embed =
                PostEmbedView.Proposal(
                    proposal = StrongRef(AtUri.of(Did("did:plc:bob"), Nsid.FEED_SEGMENT_NAME_PROPOSAL, "3kpost"), Cid("bafyqxxx")),
                    name = "Wiggly Woods",
                    status = PostProposalStatus.OPEN,
                    openedAt = Instant.parse("2026-03-05T09:00:00Z"),
                    up = 0,
                    down = 0,
                ),
            createdAt = Instant.parse("2026-03-05T09:00:00Z"),
            indexedAt = Instant.parse("2026-03-05T09:00:00Z"),
            visibility = Visibility.FOLLOWERS,
        )

    @Test
    fun theSideColumnReadsNothingUntilAUiShowsIt() = runTest {
        upcomingEvents = listOf(clubEvent("3ke1"))
        filterTest {
            awaitUntil { !it.content.isLoading }
            testScheduler.runCurrent()
            // A phone never shows the column, so it never asks (feed/feed-cards).
            assertEquals(0, upcomingReads.get())
            assertEquals(0, clubsReads.get())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun shownTheColumnLoadsTheNextThreeEventsAndTheClubs() = runTest {
        upcomingEvents = listOf(clubEvent("3ke1"), clubEvent("3ke2"), clubEvent("3ke3"), clubEvent("3ke4"))
        filterTest {
            awaitUntil { !it.content.isLoading }.eventSink(FeedEvent.SideShown(true))
            val loaded = awaitUntil { it.side.upcoming.hasLoaded && it.side.clubs.hasLoaded }
            assertEquals(listOf("Ride 3ke1", "Ride 3ke2", "Ride 3ke3"), loaded.side.events.map { it.event.name })
            assertEquals(listOf("Lone Peak Riders"), loaded.side.clubList.map { it.displayName })
            assertTrue(loaded.side.showsComingUp)

            // Hiding it again (a narrower window) reads nothing more, and keeps what it has.
            loaded.eventSink(FeedEvent.SideShown(false))
            testScheduler.runCurrent()
            assertEquals(1, upcomingReads.get())
            // Nothing need change, so no new state need arrive: the last one seen holds then.
            val after = runCatching { expectMostRecentItem() }.getOrDefault(loaded)
            assertEquals(listOf("Ride 3ke1", "Ride 3ke2", "Ride 3ke3"), after.side.events.map { it.event.name })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aFailedComingUpRetriesOnItsRetry() = runTest {
        upcomingFails = true
        upcomingEvents = listOf(clubEvent("3ke1"))
        filterTest {
            awaitUntil { !it.content.isLoading }.eventSink(FeedEvent.SideShown(true))
            val failed = awaitUntil { it.side.upcoming.errorOrNull != null }
            assertFalse(failed.side.upcoming.hasLoaded)

            upcomingFails = false
            failed.eventSink(FeedEvent.RetrySide)
            val loaded = awaitUntil { it.side.upcoming.hasLoaded }
            assertEquals(listOf("Ride 3ke1"), loaded.side.events.map { it.event.name })
            assertEquals(2, upcomingReads.get())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun findOpensFindAthletesWithTheQueryAndABlankOneDoesNothing() = runTest {
        val navigator = FakeNavigator(FeedScreen)
        filterTest(navigator = navigator) {
            val state = awaitUntil { !it.content.isLoading }
            state.side.find.setTextAndPlaceCursorAtEnd("   ")
            state.eventSink(FeedEvent.Find)
            assertNull(handoff.pending)

            state.side.find.setTextAndPlaceCursorAtEnd(" sam ")
            state.eventSink(FeedEvent.Find)
            assertEquals("sam", handoff.pending)
            assertEquals(AthleteSearchScreen, navigator.awaitNextScreen())
            assertEquals("", state.side.find.text.toString())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun theEmptyFeedsFindAthletesOpensIt() = runTest {
        val navigator = FakeNavigator(FeedScreen)
        filterTest(navigator = navigator) {
            awaitUntil { !it.content.isLoading }.eventSink(FeedEvent.OpenFind)
            assertEquals(AthleteSearchScreen, navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun theEmptyFollowingFeedShowsWhoTheyFollowOnBluesky() = runTest {
        followsBob = true
        val navigator = FakeNavigator(FeedScreen)
        filterTest(navigator = navigator) {
            val shown = awaitUntil { it.bluesky.shows }
            assertEquals(listOf("did:plc:bob"), shown.bluesky.accounts.map { it.did.value })
            shown.bluesky.eventSink(BlueskyGlimpseEvent.SeeAll)
            assertEquals(BlueskySuggestionsScreen, navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun comingUpAndClubRowsOpenTheirPages() = runTest {
        val navigator = FakeNavigator(FeedScreen)
        filterTest(navigator = navigator) {
            val state = awaitUntil { !it.content.isLoading }
            state.eventSink(state.side.openEvent(UpcomingClubEvent(clubEvent("3ke1"), club = lonePeak)))
            assertEquals(ClubEventScreen("did:plc:lonepeak", "3ke1"), navigator.awaitNextScreen())
            state.eventSink(FeedEvent.OpenClub("did:plc:lonepeak"))
            assertEquals(ClubScreen("did:plc:lonepeak"), navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun quotingAPostOpensTheSheetAtItsAudienceAndADoublePostQuotesOnce() = runTest {
        filterTest {
            val state = awaitUntil { !it.content.isLoading }
            state.eventSink(FeedEvent.Post(PostEvent.Quote(bobsFollowersPost)))
            val sheet = awaitUntil { it.quote.quoting != null }.quote
            assertEquals(listOf(Visibility.FOLLOWERS, Visibility.MUTUALS), sheet.audiences)
            assertEquals(Visibility.FOLLOWERS, sheet.audience)
            sheet.text.setTextAndPlaceCursorAtEnd("Yes, and the lower half")
            sheet.eventSink(QuoteEvent.Post)
            sheet.eventSink(QuoteEvent.Post)
            val quoted = awaitUntil { it.quote.quoting == null && it.content.data.any { item -> item is PostView } }
            val mine = quoted.content.data.filterIsInstance<PostView>()
            assertEquals(1, mine.size, "one quote, first in the timeline")
            assertEquals(Visibility.FOLLOWERS, mine.single().visibility)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun deletingTheirOwnQuoteAsksThenTakesItOffTheTimeline() = runTest {
        filterTest {
            val state = awaitUntil { !it.content.isLoading }
            state.eventSink(FeedEvent.Post(PostEvent.Quote(bobsFollowersPost)))
            val sheet = awaitUntil { it.quote.quoting != null }.quote
            sheet.text.setTextAndPlaceCursorAtEnd("Yes")
            sheet.eventSink(QuoteEvent.Post)
            val quoted = awaitUntil { it.quote.quoting == null && it.content.data.any { item -> item is PostView } }
            val mine = quoted.content.data.filterIsInstance<PostView>().single()
            quoted.eventSink(FeedEvent.Post(PostEvent.Delete(mine)))
            val asking = awaitUntil { it.quote.confirmDelete != null }
            asking.quote.eventSink(QuoteEvent.ConfirmDelete(true))
            val gone = awaitUntil { s -> s.content.data.none { it is PostView } || s.error != null }
            assertEquals(null, gone.error)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun withoutTheScopeAQuoteOfAFollowersPostIsRefusedWithWhy() = runTest {
        // Signed in before the declaration listed posts: only Public could be written, and that's wider than the post.
        filterTest(scope = "${AppScopes.DEFAULT_SCOPE}&collection=${Nsid.FEED_ACTIVITY}") {
            val state = awaitUntil { !it.content.isLoading }
            state.eventSink(FeedEvent.Post(PostEvent.Quote(bobsFollowersPost)))
            val sheet = awaitUntil { it.quote.quoting != null }.quote
            assertEquals(listOf(Visibility.FOLLOWERS, Visibility.MUTUALS), sheet.audiences)
            assertEquals(false, sheet.publicOnly)
            sheet.text.setTextAndPlaceCursorAtEnd("Yes")
            sheet.eventSink(QuoteEvent.Post)
            val refused = awaitUntil { it.quote.error != null }.quote
            assertEquals(UiError(UiError.Kind.SignInAgain), refused.error)
            assertEquals(bobsFollowersPost, refused.quoting, "the sheet stays open")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun likesAFollowersActivity() = runTest {
        timeline = listOf(bobsFollowersRun)
        filterTest {
            val state = awaitUntil { it.activities.isNotEmpty() }
            state.eventSink(FeedEvent.Activity(ActivityListEvent.ToggleLike(state.activities.single())))
            val liked = awaitUntil { it.activities.singleOrNull()?.viewer?.like != null }
            assertEquals(1, liked.activities.single().likeCount)
            assertEquals(Visibility.FOLLOWERS, liked.activities.single().visibility)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aSessionWhoseScopeLacksLikesIsAskedToSignInAgain() = runTest {
        timeline = listOf(bobsFollowersRun)
        // Signed in before the interactions space's declaration listed likes.
        filterTest(scope = "${AppScopes.DEFAULT_SCOPE}&collection=${Nsid.FEED_ACTIVITY}") {
            val state = awaitUntil { it.activities.isNotEmpty() && !it.content.isLoading }
            assertEquals(null, state.error)
            state.eventSink(FeedEvent.Activity(ActivityListEvent.ToggleLike(state.activities.single())))
            val refused = awaitUntil { it.error != null }
            assertEquals(UiError(UiError.Kind.SignInAgain), refused.error)
            assertEquals(null, refused.activities.single().viewer?.like, "the like isn't shown")
            assertEquals(0, refused.activities.single().likeCount)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aPdsWithoutSpacesRefusesALikeOnAFollowersActivityWithItsOwnMessage() = runTest {
        timeline = listOf(bobsFollowersRun)
        spacesSupported = false
        filterTest {
            val state = awaitUntil { it.activities.isNotEmpty() && !it.content.isLoading }
            state.eventSink(FeedEvent.Activity(ActivityListEvent.ToggleLike(state.activities.single())))
            val refused = awaitUntil { it.error != null }
            assertEquals(UiError(UiError.Kind.SpacesUnsupported), refused.error, "not a request to sign in again")
            assertEquals(null, refused.activities.single().viewer?.like, "the like isn't shown")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aRefreshKeepsTheActivitiesListedWhileItRuns() = runTest {
        timeline = listOf(bobsFollowersRun)
        filterTest {
            val loaded = awaitRefreshed()
            val refresh = CompletableDeferred<Unit>().also { feedGate = it }
            loaded.eventSink(FeedEvent.Refresh)
            val refreshing = awaitUntil { it.content.isLoading }
            assertEquals(listOf(bobsFollowersRun.uri), refreshing.activities.map { it.uri })
            refresh.complete(Unit)
            val settled = awaitUntil { !it.content.isLoading }
            assertEquals(listOf(bobsFollowersRun.uri), settled.activities.map { it.uri })
            assertEquals(null, settled.content.errorOrNull)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aRefreshReadsTheAthletesWeekAgain() = runTest {
        filterTest {
            val loaded = awaitRefreshed()
            assertEquals(0, weekReads.get(), "the feed alone doesn't read the week; the session runs it")
            loaded.eventSink(FeedEvent.Refresh)
            awaitRefreshed()
            weekRead.await()
            assertEquals(1, weekReads.get())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun comingBackAfterARefreshDoesntLoadAgain() = runTest {
        timeline = listOf(bobsFollowersRun)
        val registry = RetainedStateRegistry()
        var shown by mutableStateOf(true)
        filterTest(registry = registry, shown = { shown }) {
            awaitRefreshed().eventSink(FeedEvent.Refresh)
            // The refresh's rows show from the cache before its answer: left before that, the refresh is unfinished and coming back
            // rightly asks again.
            awaitUntil { it.content.isLoading }
            val refreshed = awaitUntil { !it.content.isLoading && it.content.origin == Origin.Network }
            val asked = queries.size
            // Away on another screen and back, as the back stack does.
            registry.saveAll()
            shown = false
            awaitUntil { it.error == awayMark }
            shown = true
            // A refresh after coming back is the one load: coming back started none of its own.
            val back = awaitUntil { it.error == null }
            assertFalse(back.content.isLoading, "coming back shows the feed as it was left")
            assertEquals(refreshed.activities, back.activities)
            // Given the time a query would take to arrive, so a load coming back started is seen rather than cancelled by the refresh.
            awaitSettled { true }
            assertEquals(asked, queries.size, "coming back asked the AppView nothing: $queries")
            // Held in flight, so its loading state shows before the answer, and the count is read once the query has arrived: a state
            // alone can't say the query reached the AppView.
            val gate = CompletableDeferred<Unit>().also { feedGate = it }
            back.eventSink(FeedEvent.Refresh)
            awaitUntil { it.content.isLoading }
            awaitSettled { queries.size > asked }
            gate.complete(Unit)
            val again = awaitUntil { !it.content.isLoading }
            assertEquals(asked + 1, queries.size, "only the refresh asked the AppView: $queries")
            assertEquals(listOf(bobsFollowersRun.uri), again.activities.map { it.uri })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aFailedRefreshKeepsTheActivitiesAndSaysWhy() = runTest {
        timeline = listOf(bobsFollowersRun)
        filterTest {
            val loaded = awaitRefreshed()
            feedFails = true
            loaded.eventSink(FeedEvent.Refresh)
            val failed = awaitUntil { it.content.errorOrNull != null }
            assertEquals(DataError.Http(500), failed.content.errorOrNull)
            assertEquals(listOf(bobsFollowersRun.uri), failed.activities.map { it.uri })
            assertFalse(failed.content.isLoading)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aFirstLoadFailureCanBeRetried() = runTest {
        feedFails = true
        filterTest {
            val failed = awaitUntil { it.content.errorOrNull != null }
            assertFalse(failed.content.hasLoaded, "nothing was cached, so there's nothing to show")
            feedFails = false
            timeline = listOf(bobsFollowersRun)
            failed.eventSink(FeedEvent.Refresh)
            val loaded = awaitUntil { it.activities.isNotEmpty() && !it.content.isLoading }
            assertEquals(null, loaded.content.errorOrNull)
            assertEquals(listOf(bobsFollowersRun.uri), loaded.activities.map { it.uri })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aNewFilterNeverShowsThePreviousFiltersActivities() = runTest {
        timeline = listOf(bobsFollowersRun)
        filterTest {
            val opened = awaitRefreshed()
            assertEquals(listOf(bobsFollowersRun.uri), opened.activities.map { it.uri })
            val rides = FeedFilter(types = persistentSetOf(ActivityType("ride")))
            opened.eventSink(FeedEvent.FilterChanged(rides))
            do {
                val state = awaitItem()
                val underRides = state.filter == rides
                if (underRides) assertFalse(bobsFollowersRun.uri in state.activities.map { it.uri }, "the run isn't listed under Rides")
            } while (!underRides || state.activities.isEmpty())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun opensOnTheUnfilteredFollowingFeed() = runTest {
        filterTest {
            val state = awaitRefreshed()
            assertEquals(FeedScope.Following, state.scope)
            assertEquals(FeedFilter.Default, state.filter)
            assertEquals(FeedFilterScreen(FeedFilter.Default), state.filterScreen)
            val (method, params) = queries.single()
            assertEquals(Nsid.FEED_GET_TIMELINE, method)
            assertEquals(null, params["type"])
            assertEquals(null, params["since"])
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun theFeedLoadsWhileTheRouteReTrimIsStillRunning() = runTest {
        zonesGate = CompletableDeferred()
        filterTest {
            awaitRefreshed()
            assertEquals(Nsid.FEED_GET_TIMELINE, queries.single().first)
            // The feed may settle before the re-trim even reaches the zones; either way the re-trim is still held when it does.
            zonesRead.await()
            assertTrue(zonesGate?.isCompleted == false, "the re-trim is waiting on the zones")
            cancelAndIgnoreRemainingEvents()
        }
        zonesGate?.complete(Unit)
    }

    @Test
    fun mineReadsTheViewersOwnActivities() = runTest {
        filterTest {
            val opened = awaitRefreshed()
            opened.eventSink(FeedEvent.SetScope(FeedScope.Mine))
            val state = awaitRefreshed()
            assertEquals(FeedScope.Mine, state.scope)
            val (method, params) = queries.last()
            assertEquals(Nsid.FEED_GET_AUTHOR_ACTIVITIES, method)
            assertEquals(listOf("did:plc:alice"), params["actor"])
            assertEquals(opened.filterScreen, state.filterScreen, "the filter control isn't rebuilt per change")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun clearingFromTheEmptyFeedReseedsTheControlAndKeepsTheScope() = runTest {
        filterTest {
            val opened = awaitRefreshed()
            opened.eventSink(FeedEvent.SetScope(FeedScope.Mine))
            val narrowed = FeedFilter(persistentSetOf(ActivityType("hike")))
            awaitUntil { it.scope == FeedScope.Mine }.eventSink(FeedEvent.FilterChanged(narrowed))
            awaitUntil { it.filter == narrowed }.eventSink(FeedEvent.ClearFilters)
            val cleared = awaitUntil { it.filter == FeedFilter.Default }
            assertEquals(FeedScope.Mine, cleared.scope)
            // Not equal to the first screen, which the control would keep, with its narrowed chips.
            assertEquals(FeedFilterScreen(FeedFilter.Default, generation = 1), cleared.filterScreen)
            assertNotEquals(opened.filterScreen, cleared.filterScreen)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun typeAndDateFiltersGoToTheAppViewAndShowTheirOwnCache() = runTest {
        filterTest {
            val opened = awaitRefreshed()
            assertEquals(emptyList(), opened.activities)
            val filter =
                FeedFilter(
                    types = persistentSetOf(ActivityType("ride")),
                    range = DateRange.Custom(LocalDate(2026, 3, 1), LocalDate(2026, 3, 31)),
                )
            opened.eventSink(FeedEvent.FilterChanged(filter))
            val state = awaitUntil { it.activities.isNotEmpty() }
            assertEquals(listOf(ride.uri), state.activities.map { it.uri })
            val zone = TimeZones.device()
            val params = queries.last().second
            assertEquals(listOf("ride"), params["type"])
            assertEquals(listOf(LocalDate(2026, 3, 1).atStartOfDayIn(zone).toString()), params["since"])
            assertEquals(listOf(LocalDate(2026, 4, 1).atStartOfDayIn(zone).toString()), params["until"], "the last day is included")
            assertEquals(1, queries.size - 1, "a filter change refreshes once")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aCardsCommentCountOpensItsCommentsScreen() = runTest {
        val navigator = FakeNavigator(FeedScreen)
        presenterTest(navigator, FakeLocationTracker()) {
            val state = awaitItem()
            state.eventSink(FeedEvent.Activity(ActivityListEvent.OpenComments(bobsFollowersRun)))
            assertEquals(CommentsScreen(bobsFollowersRun.uri.value), navigator.awaitNextScreen())
            state.eventSink(FeedEvent.Post(PostEvent.OpenComments(bobsFollowersPost)))
            assertEquals(CommentsScreen(bobsFollowersPost.uri.value), navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun phonesOfferRecording() = runTest {
        val navigator = FakeNavigator(FeedScreen)
        presenterTest(navigator, FakeLocationTracker()) {
            val state = awaitItem()
            assertTrue(state.canRecord)
            state.eventSink(FeedEvent.Record)
            assertEquals(RecordScreen, navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun anImportCardOpensItsBatch() = runTest {
        val navigator = FakeNavigator(FeedScreen)
        val card =
            ImportCardView(
                author = ProfileViewBasic(did = Did("did:plc:bob"), handle = Handle("bob.test"), displayName = "Bob"),
                batch = "3m5abcdefghij",
                count = 40,
                earliestStartedAt = Instant.parse("2019-03-02T08:00:00Z"),
                latestStartedAt = Instant.parse("2026-01-01T08:00:00Z"),
                sports = listOf(SportCount("ride", count = 40)),
                postedAt = Instant.parse("2026-10-30T12:00:00Z"),
            )
        presenterTest(navigator, UnsupportedLocationTracker()) {
            awaitItem().eventSink(FeedEvent.OpenImportBatch(card))
            assertEquals(ImportBatchScreen("did:plc:bob", "3m5abcdefghij", "Bob"), navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aServerPauseShowsUntilWhenWhileChangesWait() = runTest {
        val until = Clock.System.now() + 2.hours
        var queued = 0L
        val seed: suspend Repos.() -> Unit = {
            clients.pacing.pause(until)
            queued =
                db.outbox()
                    .insert(
                        OutboxEntity(
                            did = "did:plc:alice",
                            operation = "put",
                            collection = Nsid.FEED_LIKE,
                            rkey = "3klike",
                            recordJson = "{}",
                            createdAt = 0,
                        ),
                    )
        }
        var repos: Repos? = null
        presenterTest(
            FakeNavigator(FeedScreen),
            FakeLocationTracker(),
            {
                seed()
                repos = this
            },
        ) {
            val paused = awaitUntil { it.uploads.other == 1 && it.uploads.serverPausedUntil != null }
            assertEquals(until, paused.uploads.serverPausedUntil)
            repos!!.db.outbox().delete(queued)
            awaitUntil { it.uploads.other == 0 && it.uploads.serverPausedUntil == null }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun refusedChangesAreCountedApartAndOpenTheirList() = runTest {
        val navigator = FakeNavigator(FeedScreen)
        val seed: suspend Repos.() -> Unit = {
            val outbox = db.outbox()
            val did = "did:plc:alice"
            fun row(collection: String, rkey: String) =
                OutboxEntity(did = did, operation = "put", collection = collection, rkey = rkey, recordJson = "{}", createdAt = 0)
            outbox.markRejected(outbox.insert(row(Nsid.FEED_ACTIVITY, "3kact")), at = 1, error = "refused")
            outbox.insert(row(Nsid.FEED_ACTIVITY_DETAILS, "3kact"))
            outbox.markRejected(outbox.insert(row(Nsid.FEED_LIKE, "3klike")), at = 1, error = "refused")
        }
        presenterTest(navigator, FakeLocationTracker(), seed) {
            val state = awaitUntil { it.uploads.refused == 2 }
            assertEquals(0, state.uploads.other, "refused changes and what they hold aren't uploading")
            state.eventSink(FeedEvent.OpenUploads)
            assertEquals(UploadsScreen, navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun theFeedLoadsWhileAnImportWaitsToUpload() = runTest {
        // A PDS that never answers a write: an import's writes would hold the first load for as long as they wait.
        val stalled =
            HttpClient(
                MockEngine { request ->
                    if (request.url.encodedPath.endsWith("putRecord")) awaitCancellation()
                    respond("", HttpStatusCode.NotFound)
                },
            ) {
                expectSuccess = false
            }
        val seed: suspend Repos.() -> Unit = {
            BulkWrites.run {
                OutboxWriter(db, clients, Clock.System).put(Nsid.FEED_ACTIVITY, "3kimport", JsonObject.serializer(), JsonObject(emptyMap()))
            }
        }
        presenterTest(FakeNavigator(FeedScreen), FakeLocationTracker(), seed, stalled) {
            awaitUntil { !it.content.isLoading }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aNewAthleteFromBlueskyIsShownOnboardingOnce() = runTest {
        // Her PDS holds a Bluesky profile and no app profile yet (profile/onboarding).
        val fromBluesky =
            HttpClient(
                MockEngine { request ->
                    val json = headersOf("Content-Type", "application/json")
                    val collection = request.url.parameters["collection"]
                    if (request.url.encodedPath.endsWith("getRecord") && collection == "app.bsky.actor.profile") {
                        respond("""{"uri":"at://did:plc:alice/$collection/self","value":{"displayName":"Alice"}}""", headers = json)
                    } else {
                        respond("""{"error":"RecordNotFound"}""", HttpStatusCode.BadRequest, json)
                    }
                },
            ) {
                expectSuccess = false
            }
        val navigator = FakeNavigator(FeedScreen)
        presenterTest(navigator, UnsupportedLocationTracker(), http = fromBluesky) {
            assertEquals(OnboardingScreen, navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun desktopAndWebOnlyOfferManualEntry() = runTest {
        presenterTest(FakeNavigator(FeedScreen), UnsupportedLocationTracker()) {
            val state = awaitItem()
            assertFalse(state.canRecord)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun theOwnFeedCarriesTheAthletesWholeWeekInEitherScope() = runTest {
        val athleteWeek = CompletableDeferred<AthleteWeek>()
        presenterTest(FakeNavigator(FeedScreen), FakeLocationTracker(), athleteWeek = athleteWeek) {
            assertNull(awaitItem().week, "unknown until the session first builds it")
            // The session runs the week; a build here stands in for it.
            athleteWeek.await().refresh()
            val following = awaitUntil { it.week != null }
            following.eventSink(FeedEvent.SetScope(FeedScope.Mine))
            val mine = awaitUntil { it.scope == FeedScope.Mine }
            assertEquals(following.week, mine.week, "the card describes the athlete, not the scope or filter")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun addFromTheFoldedWeekOpensItsChoice() = runTest {
        val navigator = FakeNavigator(FeedScreen)
        presenterTest(navigator, FakeLocationTracker()) {
            val state = awaitItem()
            state.eventSink(FeedEvent.Add(ShellAddKind.Manual))
            assertEquals(ManualActivityScreen, navigator.awaitNextScreen())
            state.eventSink(FeedEvent.Add(ShellAddKind.Import))
            assertEquals(ImportActivityScreen(), navigator.awaitNextScreen())
            state.eventSink(FeedEvent.Add(ShellAddKind.Record))
            assertEquals(RecordScreen, navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aGoalMetSinceTheLastLoadIsCelebratedOnce() = runTest {
        goalsServed = listOf(weeklyGoal(GoalOutcome.IN_PROGRESS))
        presenterTest(FakeNavigator(FeedScreen), FakeLocationTracker(), http = appView) {
            val loaded = awaitUntil { it.goals.showsAny && !it.content.isLoading }
            assertTrue(loaded.goals.celebrating.isEmpty())

            val met = weeklyGoal(GoalOutcome.MET)
            goalsServed = listOf(met)
            loaded.eventSink(FeedEvent.Refresh)
            val due = awaitUntil { it.goals.celebrating.isNotEmpty() }
            assertTrue(due.goals.celebrates(due.goals.shown.single()))
            due.eventSink(FeedEvent.GoalMetPlayed(met.uri.value))
            val played = awaitUntil { it.goals.celebrating.isEmpty() }
            assertTrue(played.goals.isMet(played.goals.shown.single()))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aFailedGoalsLoadKeepsTheTiles() = runTest {
        goalsServed = listOf(weeklyGoal(GoalOutcome.MET))
        presenterTest(FakeNavigator(FeedScreen), FakeLocationTracker(), http = appView) {
            val loaded = awaitUntil { it.goals.showsAny && !it.content.isLoading }
            goalsServed = null
            loaded.eventSink(FeedEvent.Refresh)
            awaitUntil { it.content.isLoading }
            val after = awaitUntil { !it.content.isLoading }
            assertTrue(after.goals.showsAny)
            assertTrue(after.goals.celebrating.isEmpty())
            cancelAndIgnoreRemainingEvents()
        }
    }
}
