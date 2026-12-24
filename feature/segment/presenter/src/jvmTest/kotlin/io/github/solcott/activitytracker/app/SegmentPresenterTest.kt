package io.github.solcott.activitytracker.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withCompositionLocals
import app.cash.turbine.Event
import co.touchlab.kermit.Logger
import com.slack.circuit.retained.LocalRetainedStateRegistry
import com.slack.circuit.retained.RetainedStateRegistry
import com.slack.circuit.test.FakeNavigator
import io.github.solcott.activitytracker.app.amenity.AmenityCard
import io.github.solcott.activitytracker.app.detail.ActivityDetailScreen
import io.github.solcott.activitytracker.app.goals.GoalDetailScreen
import io.github.solcott.activitytracker.app.goals.NewGoalScreen
import io.github.solcott.activitytracker.app.mentions.MentionText
import io.github.solcott.activitytracker.app.mentions.OwnTextMentions
import io.github.solcott.activitytracker.app.names.PlaceNameEvent
import io.github.solcott.activitytracker.app.segment.PathScreen
import io.github.solcott.activitytracker.app.segment.ReportEvent
import io.github.solcott.activitytracker.app.segment.SegmentCredit
import io.github.solcott.activitytracker.app.segment.SegmentEvent
import io.github.solcott.activitytracker.app.segment.SegmentLeaderboardScreen
import io.github.solcott.activitytracker.app.segment.SegmentMapEvent
import io.github.solcott.activitytracker.app.segment.SegmentMapPresenter
import io.github.solcott.activitytracker.app.segment.SegmentMapScreen
import io.github.solcott.activitytracker.app.segment.SegmentMayorsScreen
import io.github.solcott.activitytracker.app.segment.SegmentPageTexts
import io.github.solcott.activitytracker.app.segment.SegmentPresenter
import io.github.solcott.activitytracker.app.segment.SegmentScreen
import io.github.solcott.activitytracker.app.segment.SegmentState
import io.github.solcott.activitytracker.app.segment.TrailEvent
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.data.activity.OutboxProcessor
import io.github.solcott.activitytracker.data.activity.OutboxWriter
import io.github.solcott.activitytracker.data.activity.PhotoReminderSetting
import io.github.solcott.activitytracker.data.amenities.AmenityRepository
import io.github.solcott.activitytracker.data.clubs.ClubRepository
import io.github.solcott.activitytracker.data.clubs.testClubRepository
import io.github.solcott.activitytracker.data.db.AppDatabase
import io.github.solcott.activitytracker.data.di.signedInTestSession
import io.github.solcott.activitytracker.data.feed.FeedRepository
import io.github.solcott.activitytracker.data.feedstate.LocalLikes
import io.github.solcott.activitytracker.data.goals.GoalRepository
import io.github.solcott.activitytracker.data.goals.GoalSaves
import io.github.solcott.activitytracker.data.segmentStarRkey
import io.github.solcott.activitytracker.data.segments.SegmentNames
import io.github.solcott.activitytracker.data.segments.SegmentRepository
import io.github.solcott.activitytracker.data.segments.SegmentStars
import io.github.solcott.activitytracker.data.segments.TrailContributions
import io.github.solcott.activitytracker.data.segments.TrailReports
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.data.units.UnitsRepository
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.AmenityKind
import io.github.solcott.activitytracker.lexicon.app.AppScopes
import io.github.solcott.activitytracker.lexicon.app.GetGoals
import io.github.solcott.activitytracker.lexicon.app.GoalAttempt
import io.github.solcott.activitytracker.lexicon.app.GoalKind
import io.github.solcott.activitytracker.lexicon.app.GoalMark
import io.github.solcott.activitytracker.lexicon.app.GoalOutcome
import io.github.solcott.activitytracker.lexicon.app.GoalPeriodView
import io.github.solcott.activitytracker.lexicon.app.GoalRecord
import io.github.solcott.activitytracker.lexicon.app.GoalState
import io.github.solcott.activitytracker.lexicon.app.GoalTarget
import io.github.solcott.activitytracker.lexicon.app.GoalView
import io.github.solcott.activitytracker.lexicon.app.MarkSubject
import io.github.solcott.activitytracker.lexicon.app.SegmentNameVoteDirection
import io.github.solcott.activitytracker.lexicon.app.TrailCondition
import io.github.solcott.activitytracker.lexicon.app.currentName
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.SegmentGeometry
import io.github.solcott.activitytracker.location.TrackMath
import io.github.solcott.dataresult.DataError
import io.github.solcott.uistate.errorOrNull
import io.github.solcott.uistate.hasLoaded
import io.github.solcott.uistate.isLoading
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn

/** The segment screen (segments/segment-efforts): the segment, its line for the map, and the viewer's own efforts fastest first. */
@Suppress("LargeClass") // One test per part of the page, each composing the presenter over the same fake PDS and AppView.
class SegmentPresenterTest {
    private val alice = Did("did:plc:alice")
    private val uri = "at://did:plc:carol/${Nsid.FEED_SEGMENT}/3kshill"
    private val screen = SegmentScreen(uri)
    private val line = SegmentGeometry.encodePolyline(listOf(GeoPoint(47.0, 8.0), GeoPoint(47.009, 8.0)))
    private val suggestions = FakeMentions()
    private var failSegment = false
    private var status = "proposed"
    private var duplicateOf = ""
    private var source = "athlete"
    private var license = "CC0-1.0"
    private var attribution: String? = null
    /** The star in alice's `self` space, as the PDS holds it; null for none. */
    private var storedStar: String? = null
    private var pdsDown = false
    private var failEfforts = false
    private val effortsRequested = mutableListOf<String?>()
    /** The segments `getSegment` was asked for, in order. */
    private val segmentsRequested = mutableListOf<String>()
    /** The Mayors board's entries, as JSON, and the viewer's own entry; null fails the read. */
    private var mayors: String? = """{"rank":1,"athlete":{"did":"did:plc:bob","handle":"bob.test"},"efforts":14,"reachedOn":"2026-10-18"}"""
    private var ownMayor: String? = """{"rank":7,"athlete":{"did":"$alice","handle":"alice.test"},"efforts":6,"reachedOn":"2026-10-20"}"""
    private val mayorsRequested = mutableListOf<Map<String, String>>()
    /** Completed once the Mayors board has been asked for. */
    private val mayorsAsked = CompletableDeferred<Unit>()

    /** The leaderboard's entries, as JSON, and the viewer's own entry; null fails the read. */
    private var leaders: String? = """{"rank":1,"athlete":{"did":"did:plc:kate","handle":"kate.test"},"effort":${effort("3kb1", 252)}}"""
    private var ownLeader: String? = """{"rank":18,"athlete":{"did":"$alice","handle":"alice.test"},"effort":${effort("3kb2", 303)}}"""
    private val leadersRequested = mutableListOf<Map<String, String>>()
    /** Completed once the leaderboard has been asked for. */
    private val leadersAsked = CompletableDeferred<Unit>()
    /** The served segment view's `paths`, as a JSON array; empty for none. */
    private var paths = ""
    /** The trails `getPaths` was asked for; [failPaths] fails it. */
    private val pathsRequested = mutableListOf<List<String>>()
    private var failPaths = false

    private fun pathView(uri: String, name: String) =
        """{"uri":"$uri","cid":"bafypath","kind":"trail","name":"$name","lines":["$line"],"lengthMeters":7800,""" +
            """"source":"osm","license":"ODbL-1.0","sports":["run"],"groupCount":0}"""

    private fun effort(rkey: String, elapsed: Int, best: Boolean = false) =
        """{"segment":{"uri":"$uri","name":"Hill","sport":"run","distanceMeters":1000},""" +
            """"activity":"at://$alice/${Nsid.FEED_ACTIVITY}/$rkey",""" +
            """"startOffset":20,"elapsed":$elapsed,"startedOn":"2026-10-0${rkey.last()}"${if (best) ""","best":true""" else ""}}"""

    private val http =
        HttpClient(
            MockEngine { request ->
                val json = headersOf("Content-Type", "application/json")
                when (request.url.encodedPath) {
                    "/xrpc/com.atproto.space.getRecord" ->
                        when {
                            pdsDown -> respond("", HttpStatusCode.InternalServerError)
                            request.url.parameters["collection"] == Nsid.FEED_SEGMENT_STAR && storedStar != null ->
                                respond("""{"uri":"at://$alice/x/y","cid":"bafystar","value":$storedStar}""", headers = json)
                            else -> respond("""{"error":"RecordNotFound"}""", HttpStatusCode.BadRequest, json)
                        }
                    "/xrpc/com.atproto.server.getServiceAuth" -> respond("""{"token":"service-jwt"}""", headers = json)
                    "/xrpc/${Nsid.FEED_GET_MENTION_SUGGESTIONS}" -> respond(suggestions.answer(request), headers = json)
                    "/xrpc/${Nsid.FEED_GET_SEGMENT}" ->
                        if (segmentsRequested.add(request.url.parameters["uri"].orEmpty()) && failSegment)
                            respond("""{"error":"NotFound","message":"Segment not found"}""", HttpStatusCode.BadRequest, json)
                        else
                            respond(
                                """{"segment":{"uri":"$uri","cid":"bafysegx","creator":{"did":"did:plc:carol","handle":"carol.test"},""" +
                                    """"record":{"name":"Hill","sport":"run","line":"$line","source":"$source","license":"$license",""" +
                                    recordKind +
                                    attribution?.let { """"attribution":"$it",""" }.orEmpty() +
                                    """"createdAt":"2026-10-01T00:00:00Z"},"distanceMeters":1000,""" +
                                    """"status":"$status"${paths.takeIf { it.isNotEmpty() }?.let { ",\"paths\":$it" }.orEmpty()}""" +
                                    """$duplicateOf$naming}$profileField$routeField}""",
                                headers = json,
                            )
                    "/xrpc/${Nsid.GOAL_GET_GOALS}" ->
                        respond(AtJson.encodeToString(GetGoals.Output.serializer(), GetGoals.Output(ownGoals)), headers = json)
                    "/xrpc/${Nsid.FEED_GET_SEGMENT_MAYORS}" -> {
                        mayorsRequested += request.url.parameters.entries().associate { it.key to it.value.single() }
                        mayorsAsked.complete(Unit)
                        val entries = mayors ?: return@MockEngine respond("", HttpStatusCode.InternalServerError)
                        respond("""{"entries":[$entries]${ownMayor?.let { ",\"viewer\":$it" }.orEmpty()}}""", headers = json)
                    }
                    "/xrpc/${Nsid.FEED_GET_SEGMENT_LEADERBOARD}" -> {
                        leadersRequested += request.url.parameters.entries().associate { it.key to it.value.single() }
                        leadersAsked.complete(Unit)
                        val entries = leaders ?: return@MockEngine respond("", HttpStatusCode.InternalServerError)
                        respond("""{"entries":[$entries]${ownLeader?.let { ",\"viewer\":$it" }.orEmpty()}}""", headers = json)
                    }
                    "/xrpc/${Nsid.FEED_GET_PATHS}" -> {
                        val asked = request.url.parameters.getAll("uris").orEmpty()
                        pathsRequested += asked
                        if (failPaths) return@MockEngine respond("", HttpStatusCode.InternalServerError)
                        respond("""{"paths":[${asked.joinToString(",") { pathView(it, "Hogback Ridge Trail") }}]}""", headers = json)
                    }
                    "/xrpc/${Nsid.FEED_GET_SEGMENT_EFFORTS}" -> {
                        effortsRequested += request.url.parameters["actor"]
                        if (failEfforts) return@MockEngine respond("", HttpStatusCode.InternalServerError)
                        // Out of order, as a client must not rely on.
                        respond(
                            """{"efforts":[${effort("3ka2", 250)},${effort("3ka1", 200, best = true)},${effort("3ka3", 300)}]}""",
                            headers = json,
                        )
                    }
                    "/xrpc/${Nsid.FEED_GET_PLACE_AMENITIES}" ->
                        places.placeBody()?.let { respond(it, headers = json) }
                            ?: respond("""{"error":"MethodNotImplemented"}""", HttpStatusCode.NotImplemented, json)
                    else -> respond("", HttpStatusCode.NotFound)
                }
            },
        ) {
            expectSuccess = false
        }

    private lateinit var db: AppDatabase
    private lateinit var names: SegmentNames
    private lateinit var goals: GoalRepository
    private lateinit var trail: TrailContributions
    private lateinit var feed: FeedRepository
    private lateinit var reports: TrailReports
    private lateinit var clubs: ClubRepository
    private lateinit var units: UnitsRepository
    private lateinit var amenityRepo: AmenityRepository

    /** What's along the segment (places/amenities). */
    private val places = TestAmenities()
    /** Extra fields of the served segment view, after `status`: its names, proposals and viewer flags. */
    private var naming = ""

    /** The segment record's `kind` field with its comma, empty for a run (goals/goal-marks' lift check). */
    private var recordKind = ""

    /** What `getGoals` serves alice (goals/goal-marks). */
    private var ownGoals: List<GoalView> = emptyList()
    /** The output's `elevationProfile` field, with its leading comma; empty for none. */
    private var profileField = ""
    /** The output's `groupMembers` field, with its leading comma; empty for none. */
    private var routeField = ""

    private val back = SegmentGeometry.encodePolyline(listOf(GeoPoint(47.009, 8.0), GeoPoint(47.0, 8.0)))

    private fun member(rkey: String, sport: String, way: String) =
        """{"uri":"at://did:plc:carol/${Nsid.FEED_SEGMENT}/$rkey","sport":"$sport","name":"Hill","line":"$way"}"""

    @Test
    fun theRoutesOtherSegmentsAreShownInPlace() = runTest {
        routeField =
            ""","groupMembers":[${member("3krunb", "run", back)},${member("3khikef", "hike", line)},${member("3khikeb", "hike", back)}]"""
        val (segments, stars) = session()
        val navigator = FakeNavigator(screen)
        presenterTestOf({
            SegmentPresenter(
                screen,
                navigator,
                segments,
                stars,
                names,
                trail,
                reports,
                feed,
                clubs,
                goals,
                units,
                amenityRepo,
                Clock.System,
                PhotoReminderSetting(db),
                TEST_SHARE_LINKS,
                OwnTextMentions(feed, units),
            )
        }) {
            val loaded = awaitUntil { it.group != null }
            val group = assertNotNull(loaded.group)
            assertTrue(group.offered)
            assertEquals(listOf("run", "hike"), group.sports)
            assertEquals("run", group.currentSport)
            assertEquals(listOf("northbound", "southbound"), group.directions.map { it.heading.word })
            assertEquals(listOf(true, false), group.directions.map(group::isCurrent))
            // Seen from the southbound segment, the directions keep their places; only which is current changes.
            val fromSouth = group.copy(options = group.options.map { it.copy(forward = !it.forward) }.toImmutableList())
            assertEquals(listOf("northbound", "southbound"), fromSouth.directions.map { it.heading.word })
            assertEquals(listOf(false, true), fromSouth.directions.map(fromSouth::isCurrent))
            assertNull(group.sportEvent("run"), "already shown")

            val hike = assertNotNull(group.sportEvent("hike")) as SegmentEvent.SwitchGroup
            assertEquals(SegmentEvent.SwitchGroup(AtUri("at://did:plc:carol/${Nsid.FEED_SEGMENT}/3khikef")), hike, "the same way")
            loaded.eventSink(hike)
            awaitUntil { segmentsRequested.lastOrNull() == hike.uri.value }
            navigator.expectNoPopEvents()
            navigator.expectNoGoToEvents()

            val other = assertNotNull(group.directionEvent(group.directions.last()))
            assertEquals(SegmentEvent.SwitchGroup(AtUri("at://did:plc:carol/${Nsid.FEED_SEGMENT}/3krunb")), other)
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** segments/trail-attributes: a run segment's Trail details show its hiking grade and leave out the MTB scale, which fits a ride. */
    @Test
    fun aRunSegmentShowsTheTrailDetailsThatFitIt() = runTest {
        naming = ""","trail":{"mtbScale":2,"sacScale":"mountain_hiking","dog":"leashed"}"""
        val (segments, stars) = session()
        presenterTestOf({
            SegmentPresenter(
                screen,
                FakeNavigator(screen),
                segments,
                stars,
                names,
                trail,
                reports,
                feed,
                clubs,
                goals,
                units,
                amenityRepo,
                Clock.System,
                PhotoReminderSetting(db),
                TEST_SHARE_LINKS,
                OwnTextMentions(feed, units),
            )
        }) {
            val rows = awaitUntil { it.segment != null }.trailDetails()
            assertEquals(
                listOf("trail_detail_hiking", "trail_detail_dog"),
                rows.map { (it.label as AppText.Named).name },
            )
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** segments/trail-attributes: a segment served with no `trail` has no Trail details. */
    @Test
    fun aSegmentWithoutTrailAttributesHasNoTrailDetails() = runTest {
        val (segments, stars) = session()
        presenterTestOf({
            SegmentPresenter(
                screen,
                FakeNavigator(screen),
                segments,
                stars,
                names,
                trail,
                reports,
                feed,
                clubs,
                goals,
                units,
                amenityRepo,
                Clock.System,
                PhotoReminderSetting(db),
                TEST_SHARE_LINKS,
                OwnTextMentions(feed, units),
            )
        }) {
            assertTrue(awaitUntil { it.segment != null }.trailDetails().isEmpty())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aSegmentAloneOffersNoSwitch() = runTest {
        val (segments, stars) = session()
        presenterTestOf({
            SegmentPresenter(
                screen,
                FakeNavigator(screen),
                segments,
                stars,
                names,
                trail,
                reports,
                feed,
                clubs,
                goals,
                units,
                amenityRepo,
                Clock.System,
                PhotoReminderSetting(db),
                TEST_SHARE_LINKS,
                OwnTextMentions(feed, units),
            )
        }) {
            assertFalse(assertNotNull(awaitUntil { it.group != null }.group).offered)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aLoneOneWaySegmentOffersItsOneDirectionOnly() = runTest {
        naming = ""","oneWay":true,"elevationGain":120,"elevationLoss":0"""
        val (segments, stars) = session()
        presenterTestOf({
            SegmentPresenter(
                screen,
                FakeNavigator(screen),
                segments,
                stars,
                names,
                trail,
                reports,
                feed,
                clubs,
                goals,
                units,
                amenityRepo,
                Clock.System,
                PhotoReminderSetting(db),
                TEST_SHARE_LINKS,
                OwnTextMentions(feed, units),
            )
        }) {
            val group = assertNotNull(awaitUntil { it.group != null }.group)
            assertTrue(group.offered && group.oneWay)
            assertFalse(group.showsSports, "nothing else to switch to")
            assertEquals(listOf("uphill"), group.directions.map { it.direction.word })
            assertNull(group.directionEvent(group.directions.single()))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aClimbingGroupNamesItsDirectionsUphillAndDownhillInPlace() = runTest {
        naming = ""","elevationGain":120,"elevationLoss":0"""
        routeField = ""","groupMembers":[${member("3krunb", "run", back)}]"""
        val (segments, stars) = session()
        presenterTestOf({
            SegmentPresenter(
                screen,
                FakeNavigator(screen),
                segments,
                stars,
                names,
                trail,
                reports,
                feed,
                clubs,
                goals,
                units,
                amenityRepo,
                Clock.System,
                PhotoReminderSetting(db),
                TEST_SHARE_LINKS,
                OwnTextMentions(feed, units),
            )
        }) {
            val group = assertNotNull(awaitUntil { it.group != null }.group)
            assertFalse(group.oneWay)
            assertEquals(listOf("northbound", "southbound"), group.directions.map { it.heading.word }, "ordered by heading")
            assertEquals(listOf("uphill", "downhill"), group.directions.map { it.direction.word })
            cancelAndIgnoreRemainingEvents()
        }
    }

    private suspend fun session(scope: String = AppScopes.DEFAULT_SCOPE): Pair<SegmentRepository, SegmentStars> {
        val session = signedInTestSession(http, did = alice, scope = scope)
        val (db, _, clients) = session
        this.db = db
        clubs = testClubRepository(session, http)
        val stars = SegmentStars(clients, OutboxWriter(db, clients, Clock.System), OutboxProcessor(db, clients, Logger), Clock.System)
        names = SegmentNames(clients, OutboxWriter(db, clients, Clock.System), OutboxProcessor(db, clients, Logger), Clock.System)
        trail = TrailContributions(clients, OutboxWriter(db, clients, Clock.System), OutboxProcessor(db, clients, Logger), Clock.System, db)
        feed = FeedRepository(db, clients, LocalLikes(), Logger)
        goals = GoalRepository(clients, Clock.System, GoalSaves(db, clients, Clock.System))
        units = UnitsRepository(testProfiles(clients), Logger, UnitSystem.Metric)
        amenityRepo = AmenityRepository(clients)
        reports =
            TrailReports(clients, OutboxWriter(db, clients, Clock.System), OutboxProcessor(db, clients, Logger), Clock.System, feed.state)
        return SegmentRepository(clients) to stars
    }

    @Test
    fun settingAGoalFromTheSegmentOpensTheFormPresetToIt() = runTest {
        val (segments, stars) = session()
        val navigator = FakeNavigator(screen)
        presenterTestOf({
            SegmentPresenter(
                screen,
                navigator,
                segments,
                stars,
                names,
                trail,
                reports,
                feed,
                clubs,
                goals,
                units,
                amenityRepo,
                Clock.System,
                PhotoReminderSetting(db),
                TEST_SHARE_LINKS,
                OwnTextMentions(feed, units),
            )
        }) {
            val state = awaitUntil { it.timeGoal != null }
            val row = assertNotNull(state.timeGoal)
            assertNull(row.goalUri)
            assertEquals("goal_mark_set_time", (row.line as AppText.Named).name)
            state.eventSink(SegmentEvent.TimeGoal)
            assertEquals(NewGoalScreen(segment = uri), navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aGoalAlreadySetShowsItsLineAndOpensIt() = runTest {
        val goal = timeGoal()
        ownGoals = listOf(goal)
        val (segments, stars) = session()
        val navigator = FakeNavigator(screen)
        presenterTestOf({
            SegmentPresenter(
                screen,
                navigator,
                segments,
                stars,
                names,
                trail,
                reports,
                feed,
                clubs,
                goals,
                units,
                amenityRepo,
                Clock.System,
                PhotoReminderSetting(db),
                TEST_SHARE_LINKS,
                OwnTextMentions(feed, units),
            )
        }) {
            val state = awaitUntil { it.timeGoal?.goalUri != null }
            assertEquals(goal.uri.value, state.timeGoal?.goalUri)
            assertEquals("text_dot_pair", (state.timeGoal?.line as AppText.Named).name, "the target and the best")
            state.eventSink(SegmentEvent.TimeGoal)
            assertEquals(GoalDetailScreen(goal.uri.value), navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aLiftOffersNoTimeGoal() = runTest {
        recordKind = """"kind":"lift","""
        val (segments, stars) = session()
        presenterTestOf({
            SegmentPresenter(
                screen,
                FakeNavigator(screen),
                segments,
                stars,
                names,
                trail,
                reports,
                feed,
                clubs,
                goals,
                units,
                amenityRepo,
                Clock.System,
                PhotoReminderSetting(db),
                TEST_SHARE_LINKS,
                OwnTextMentions(feed, units),
            )
        }) {
            val loaded = awaitUntil { it.segment != null }
            assertEquals("lift", loaded.segment?.record?.kind)
            testScheduler.runCurrent()
            val latest = runCatching { expectMostRecentItem() }.getOrNull() ?: loaded
            assertNull(latest.timeGoal)
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** Alice's "Hill under 4:00", best 4:05 (goals/goal-marks). */
    private fun timeGoal(): GoalView {
        val today = Clock.System.todayIn(TimeZone.currentSystemDefault()).toString()
        return GoalView(
            uri = AtUri("at://$alice/${Nsid.GOAL_GOAL}/3kmark"),
            cid = Cid("bafymark"),
            record =
                GoalRecord(
                    kind = GoalKind.MARK,
                    createdAt = Instant.parse("2026-10-01T00:00:00Z"),
                    start = "2026-10-01",
                    targets = listOf(GoalTarget(from = "2026-10-01", value = 240)),
                    mark = GoalMark(MarkSubject.SEGMENT_TIME, segment = StrongRef(AtUri(uri), Cid("bafysegx"))),
                ),
            state = GoalState.ACTIVE,
            current =
                GoalPeriodView(start = "2026-10-01", end = today, target = 240, value = 245, outcome = GoalOutcome.IN_PROGRESS)
                    .copy(attempts = listOf(GoalAttempt("2026-10-05", value = 245))),
        )
    }

    @Test
    fun loadsTheSegmentItsLineAndTheViewersEffortsFastestFirst() = runTest {
        val (segments, stars) = session()
        presenterTestOf({
            SegmentPresenter(
                screen,
                FakeNavigator(screen),
                segments,
                stars,
                names,
                trail,
                reports,
                feed,
                clubs,
                goals,
                units,
                amenityRepo,
                Clock.System,
                PhotoReminderSetting(db),
                TEST_SHARE_LINKS,
                OwnTextMentions(feed, units),
            )
        }) {
            assertEquals(true, awaitItem().content.isLoading)
            val state = awaitUntil { it.segment != null && it.efforts.isNotEmpty() }
            assertEquals("Hill", state.segment?.record?.name)
            assertEquals(2, TrackMath.decodePolyline(assertNotNull<String>(state.polyline)).size)
            assertEquals(listOf(200L, 250L, 300L), state.efforts.map { it.elapsed })
            assertEquals<List<String?>>(listOf(alice.value), effortsRequested, "the viewer's own")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun theTerrainProfileComesWithTheSegmentTintedByGrade() = runTest {
        // Flat for 500 m, then 12% to the end, 100 m apart.
        val heights = List(6) { 10_000 } + listOf(10_120, 10_240, 10_360, 10_480, 10_600)
        profileField = ""","elevationProfile":{"heights":${heights.joinToString(",", "[", "]")}}"""
        val (segments, stars) = session()
        presenterTestOf({
            SegmentPresenter(
                screen,
                FakeNavigator(screen),
                segments,
                stars,
                names,
                trail,
                reports,
                feed,
                clubs,
                goals,
                units,
                amenityRepo,
                Clock.System,
                PhotoReminderSetting(db),
                TEST_SHARE_LINKS,
                OwnTextMentions(feed, units),
            )
        }) {
            val profile = assertNotNull(awaitUntil { it.profile != null }.profile)
            assertEquals(heights.map { it / 10.0 }, profile.heightsM)
            assertEquals(100.0, profile.spacingMeters)
            // Each point's grade between its neighbours: 6% where the climb starts, 12% after.
            assertEquals(listOf(0, 0, 0, 0, 0, 2, 3, 3, 3, 3, 3), profile.gradeBands)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aSegmentWithoutAProfileHasNone() = runTest {
        val (segments, stars) = session()
        presenterTestOf({
            SegmentPresenter(
                screen,
                FakeNavigator(screen),
                segments,
                stars,
                names,
                trail,
                reports,
                feed,
                clubs,
                goals,
                units,
                amenityRepo,
                Clock.System,
                PhotoReminderSetting(db),
                TEST_SHARE_LINKS,
                OwnTextMentions(feed, units),
            )
        }) {
            val state = awaitUntil { it.segment != null }
            assertNull(state.profile)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aFailedLoadIsAnErrorThatRetries() = runTest {
        failSegment = true
        val (segments, stars) = session()
        presenterTestOf({
            SegmentPresenter(
                screen,
                FakeNavigator(screen),
                segments,
                stars,
                names,
                trail,
                reports,
                feed,
                clubs,
                goals,
                units,
                amenityRepo,
                Clock.System,
                PhotoReminderSetting(db),
                TEST_SHARE_LINKS,
                OwnTextMentions(feed, units),
            )
        }) {
            val failed = awaitUntil { it.content.errorOrNull != null }
            assertEquals(DataError.Api(listOf("Segment not found"), code = "NotFound"), failed.content.errorOrNull)
            assertEquals(false, failed.content.isLoading)
            assertFalse(failed.content.hasLoaded)
            assertNull(failed.segment)

            failSegment = false
            failed.eventSink(SegmentEvent.Retry)
            val loaded = awaitUntil { it.segment != null }
            assertEquals("Hill", loaded.segment?.record?.name)
            assertNull(loaded.content.errorOrNull)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun effortsThatFailShowTheSegmentWithoutThemOrAnError() = runTest {
        failEfforts = true
        val (segments, stars) = session()
        presenterTestOf({
            SegmentPresenter(
                screen,
                FakeNavigator(screen),
                segments,
                stars,
                names,
                trail,
                reports,
                feed,
                clubs,
                goals,
                units,
                amenityRepo,
                Clock.System,
                PhotoReminderSetting(db),
                TEST_SHARE_LINKS,
                OwnTextMentions(feed, units),
            )
        }) {
            val state = awaitUntil { it.segment != null && !it.content.isLoading }
            assertEquals("Hill", state.segment?.record?.name)
            assertEquals(emptyList(), state.efforts)
            assertNull(state.content.errorOrNull)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun comingBackShowsTheSegmentAtOnceAndKeepsItThroughAFailedReload() = runTest {
        val (segments, stars) = session()
        val registry = RetainedStateRegistry()
        var shown by mutableStateOf(true)
        presenterTestOf({
            withCompositionLocals(LocalRetainedStateRegistry provides registry) {
                // A stand-in for the screen it opened while it's on the back stack.
                if (shown)
                    SegmentPresenter(
                        screen,
                        FakeNavigator(screen),
                        segments,
                        stars,
                        names,
                        trail,
                        reports,
                        feed,
                        clubs,
                        goals,
                        units,
                        amenityRepo,
                        Clock.System,
                        PhotoReminderSetting(db),
                        TEST_SHARE_LINKS,
                        OwnTextMentions(feed, units),
                    )
                else SegmentState()
            }
        }) {
            awaitUntil { it.segment != null && !it.content.isLoading }
            // What the back stack does to a record it leaves.
            registry.saveAll()
            shown = false
            awaitUntil { it.segment == null }
            failSegment = true
            shown = true
            val back = awaitItem()
            assertEquals("Hill", back.segment?.record?.name, "no loading state in between")
            val failed = awaitUntil { it.content.errorOrNull != null }
            assertEquals("Hill", failed.segment?.record?.name)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun anEffortOpensItsActivity() = runTest {
        val navigator = FakeNavigator(screen)
        val (segments, stars) = session()
        presenterTestOf({
            SegmentPresenter(
                screen,
                navigator,
                segments,
                stars,
                names,
                trail,
                reports,
                feed,
                clubs,
                goals,
                units,
                amenityRepo,
                Clock.System,
                PhotoReminderSetting(db),
                TEST_SHARE_LINKS,
                OwnTextMentions(feed, units),
            )
        }) {
            val state = awaitUntil { it.efforts.isNotEmpty() }
            state.eventSink(SegmentEvent.OpenActivity(state.efforts.first().activity))
            assertEquals(ActivityDetailScreen("at://$alice/${Nsid.FEED_ACTIVITY}/3ka1"), navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aDuplicateOpensItsOriginal() = runTest {
        val original = "at://did:plc:bob/${Nsid.FEED_SEGMENT}/3ksfirst"
        status = "duplicate"
        duplicateOf = ""","duplicateOf":"$original""""
        val navigator = FakeNavigator(screen)
        val (segments, stars) = session()
        presenterTestOf({
            SegmentPresenter(
                screen,
                navigator,
                segments,
                stars,
                names,
                trail,
                reports,
                feed,
                clubs,
                goals,
                units,
                amenityRepo,
                Clock.System,
                PhotoReminderSetting(db),
                TEST_SHARE_LINKS,
                OwnTextMentions(feed, units),
            )
        }) {
            val state = awaitUntil { it.segment != null }
            assertEquals("duplicate", state.segment?.status)
            state.eventSink(SegmentEvent.OpenOriginal)
            assertEquals(SegmentScreen(original), navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun theMapOpensTheEnlargedMap() = runTest {
        val navigator = FakeNavigator(screen)
        val (segments, stars) = session()
        presenterTestOf({
            SegmentPresenter(
                screen,
                navigator,
                segments,
                stars,
                names,
                trail,
                reports,
                feed,
                clubs,
                goals,
                units,
                amenityRepo,
                Clock.System,
                PhotoReminderSetting(db),
                TEST_SHARE_LINKS,
                OwnTextMentions(feed, units),
            )
        }) {
            awaitUntil { it.segment != null }.eventSink(SegmentEvent.OpenMap)
            assertEquals(SegmentMapScreen(uri), navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }

    // The enlarged map (segments/segment-map-viewer): the segment screen's line, the name and the data credit.

    @Test
    fun theEnlargedMapDrawsTheLineNamedAndCredited() = runTest {
        source = "osm"
        license = "ODbL-1.0"
        val (segments, _) = session()
        val mapScreen = SegmentMapScreen(uri)
        presenterTestOf({ SegmentMapPresenter(mapScreen, FakeNavigator(mapScreen), segments, units, amenityRepo) }) {
            val content = assertNotNull(awaitUntil { it.content.data != null }.content.data)
            assertEquals(2, TrackMath.decodePolyline(assertNotNull<String>(content.polyline)).size)
            assertEquals("Hill", content.name)
            assertEquals(SegmentCredit.OpenStreetMap("ODbL-1.0"), content.credit)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun anAthleteSegmentsEnlargedMapHasNoCredit() = runTest {
        val (segments, _) = session()
        val mapScreen = SegmentMapScreen(uri)
        presenterTestOf({ SegmentMapPresenter(mapScreen, FakeNavigator(mapScreen), segments, units, amenityRepo) }) {
            val state = awaitUntil { it.content.data != null }
            val content = assertNotNull(state.content.data)
            assertNull(content.credit)
            // Its figures are the segment page's first three: Length first, from the segment it already read.
            val figures = state.figures(UnitSystem.Metric)
            assertEquals(SegmentPageTexts.figures(assertNotNull(content.segment), null, UnitSystem.Metric).take(3), figures)
            assertEquals(AppText.named("segment_figure_distance"), figures.first().label)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun theEnlargedMapsFailedLoadIsAnErrorThatRetries() = runTest {
        failSegment = true
        val (segments, _) = session()
        val mapScreen = SegmentMapScreen(uri)
        presenterTestOf({ SegmentMapPresenter(mapScreen, FakeNavigator(mapScreen), segments, units, amenityRepo) }) {
            val failed = awaitUntil { it.content.errorOrNull != null }
            assertEquals(DataError.Api(listOf("Segment not found"), code = "NotFound"), failed.content.errorOrNull)
            assertFalse(failed.content.hasLoaded)

            failSegment = false
            failed.eventSink(SegmentMapEvent.Retry)
            assertEquals("Hill", awaitUntil { it.content.data != null }.content.data?.name)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun backLeavesTheEnlargedMap() = runTest {
        val (segments, _) = session()
        val mapScreen = SegmentMapScreen(uri)
        val navigator = FakeNavigator(mapScreen)
        presenterTestOf({ SegmentMapPresenter(mapScreen, navigator, segments, units, amenityRepo) }) {
            awaitItem().eventSink(SegmentMapEvent.Back)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun anActiveSegmentOpensItsLeaderboard() = runTest {
        status = "active"
        val (segments, stars) = session()
        val navigator = FakeNavigator(screen)
        presenterTestOf({
            SegmentPresenter(
                screen,
                navigator,
                segments,
                stars,
                names,
                trail,
                reports,
                feed,
                clubs,
                goals,
                units,
                amenityRepo,
                Clock.System,
                PhotoReminderSetting(db),
                TEST_SHARE_LINKS,
                OwnTextMentions(feed, units),
            )
        }) {
            awaitUntil { it.segment != null }.eventSink(SegmentEvent.OpenLeaderboard)
            assertEquals(SegmentLeaderboardScreen(uri, "Hill"), navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aProposedSegmentHasNoLeaderboard() = runTest {
        val (segments, stars) = session()
        val navigator = FakeNavigator(screen)
        presenterTestOf({
            SegmentPresenter(
                screen,
                navigator,
                segments,
                stars,
                names,
                trail,
                reports,
                feed,
                clubs,
                goals,
                units,
                amenityRepo,
                Clock.System,
                PhotoReminderSetting(db),
                TEST_SHARE_LINKS,
                OwnTextMentions(feed, units),
            )
        }) {
            awaitUntil { it.segment != null }.eventSink(SegmentEvent.OpenLeaderboard)
            navigator.expectNoGoToEvents()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun anActiveSegmentShowsItsMayorAndOpensTheBoard() = runTest {
        status = "active"
        val (segments, stars) = session()
        val navigator = FakeNavigator(screen)
        presenterTestOf({
            SegmentPresenter(
                screen,
                navigator,
                segments,
                stars,
                names,
                trail,
                reports,
                feed,
                clubs,
                goals,
                units,
                amenityRepo,
                Clock.System,
                PhotoReminderSetting(db),
                TEST_SHARE_LINKS,
                OwnTextMentions(feed, units),
            )
        }) {
            val state = awaitUntil { it.mayor != null }
            assertEquals("bob.test", state.mayor?.leader?.athlete?.handle?.value)
            assertEquals(14, state.mayor?.leader?.efforts)
            assertEquals(6, state.mayor?.viewer?.efforts)
            assertEquals(
                mapOf("segment" to uri, "period" to "last90Days", "scope" to "everyone", "limit" to "1"),
                mayorsRequested.single(),
            )
            state.eventSink(SegmentEvent.OpenMayors)
            assertEquals(SegmentMayorsScreen(uri, "Hill"), navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aCarriedTypeReachesTheMayorAndBothBoards() = runTest {
        status = "active"
        val (segments, stars) = session()
        val navigator = FakeNavigator(screen)
        val canoe = SegmentScreen(uri, board = "canoe")
        presenterTestOf({
            SegmentPresenter(
                canoe,
                navigator,
                segments,
                stars,
                names,
                trail,
                reports,
                feed,
                clubs,
                goals,
                units,
                amenityRepo,
                Clock.System,
                PhotoReminderSetting(db),
                TEST_SHARE_LINKS,
                OwnTextMentions(feed, units),
            )
        }) {
            val state = awaitUntil { it.mayor != null }
            assertEquals("canoe", mayorsRequested.single()["board"])
            state.eventSink(SegmentEvent.OpenMayors)
            assertEquals(SegmentMayorsScreen(uri, "Hill", board = "canoe"), navigator.awaitNextScreen())
            state.eventSink(SegmentEvent.OpenLeaderboard)
            assertEquals(SegmentLeaderboardScreen(uri, "Hill", board = "canoe"), navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun anActiveSegmentWithNoEffortsHasNoMayorYet() = runTest {
        status = "active"
        mayors = ""
        ownMayor = null
        val (segments, stars) = session()
        presenterTestOf({
            SegmentPresenter(
                screen,
                FakeNavigator(screen),
                segments,
                stars,
                names,
                trail,
                reports,
                feed,
                clubs,
                goals,
                units,
                amenityRepo,
                Clock.System,
                PhotoReminderSetting(db),
                TEST_SHARE_LINKS,
                OwnTextMentions(feed, units),
            )
        }) {
            val state = awaitUntil { it.mayor != null }
            assertNull(state.mayor?.leader)
            assertNull(state.mayor?.viewer)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aMayorThatFailsToLoadShowsTheSegmentWithoutIt() = runTest {
        status = "active"
        mayors = null
        val (segments, stars) = session()
        presenterTestOf({
            SegmentPresenter(
                screen,
                FakeNavigator(screen),
                segments,
                stars,
                names,
                trail,
                reports,
                feed,
                clubs,
                goals,
                units,
                amenityRepo,
                Clock.System,
                PhotoReminderSetting(db),
                TEST_SHARE_LINKS,
                OwnTextMentions(feed, units),
            )
        }) {
            val state = awaitUntil { it.segment != null && !it.content.isLoading }
            // A failure changes nothing, so there's no state to wait for: only the request, then no state may carry a Mayor.
            mayorsAsked.await()
            assertNull(state.mayor)
            assertNull(state.content.errorOrNull)
            val rest = cancelAndConsumeRemainingEvents().filterIsInstance<Event.Item<SegmentState>>().map { it.value }
            assertEquals(emptyList(), rest.mapNotNull { it.mayor })
            assertEquals(emptyList(), rest.mapNotNull { it.content.errorOrNull })
        }
    }

    @Test
    fun aProposedSegmentHasNoMayor() = runTest {
        val (segments, stars) = session()
        val navigator = FakeNavigator(screen)
        presenterTestOf({
            SegmentPresenter(
                screen,
                navigator,
                segments,
                stars,
                names,
                trail,
                reports,
                feed,
                clubs,
                goals,
                units,
                amenityRepo,
                Clock.System,
                PhotoReminderSetting(db),
                TEST_SHARE_LINKS,
                OwnTextMentions(feed, units),
            )
        }) {
            val state = awaitUntil { it.segment != null && it.efforts.isNotEmpty() }
            assertNull(state.mayor)
            assertEquals(emptyList(), mayorsRequested)
            state.eventSink(SegmentEvent.OpenMayors)
            navigator.expectNoGoToEvents()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun anActiveSegmentShowsItsLeaderAndTheViewersPlace() = runTest {
        status = "active"
        val (segments, stars) = session()
        presenterTestOf({
            SegmentPresenter(
                screen,
                FakeNavigator(screen),
                segments,
                stars,
                names,
                trail,
                reports,
                feed,
                clubs,
                goals,
                units,
                amenityRepo,
                Clock.System,
                PhotoReminderSetting(db),
                TEST_SHARE_LINKS,
                OwnTextMentions(feed, units),
            )
        }) {
            val state = awaitUntil { it.leaderboard != null }
            assertEquals("kate.test", state.leaderboard?.leader?.athlete?.handle?.value)
            assertEquals(252L, state.leaderboard?.leader?.effort?.elapsed)
            assertEquals(18, state.leaderboard?.viewer?.rank)
            assertEquals(
                mapOf("segment" to uri, "period" to "allTime", "scope" to "everyone", "limit" to "1"),
                leadersRequested.single(),
            )
            assertTrue(state.offersLeaderboard)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun anEmptyLeaderboardHasNoLeader() = runTest {
        status = "active"
        leaders = ""
        ownLeader = null
        val (segments, stars) = session()
        presenterTestOf({
            SegmentPresenter(
                screen,
                FakeNavigator(screen),
                segments,
                stars,
                names,
                trail,
                reports,
                feed,
                clubs,
                goals,
                units,
                amenityRepo,
                Clock.System,
                PhotoReminderSetting(db),
                TEST_SHARE_LINKS,
                OwnTextMentions(feed, units),
            )
        }) {
            val state = awaitUntil { it.leaderboard != null }
            assertNull(state.leaderboard?.leader)
            assertNull(state.leaderboard?.viewer)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aLeaderboardThatFailsToLoadStillOffersTheCard() = runTest {
        status = "active"
        leaders = null
        val (segments, stars) = session()
        val navigator = FakeNavigator(screen)
        presenterTestOf({
            SegmentPresenter(
                screen,
                navigator,
                segments,
                stars,
                names,
                trail,
                reports,
                feed,
                clubs,
                goals,
                units,
                amenityRepo,
                Clock.System,
                PhotoReminderSetting(db),
                TEST_SHARE_LINKS,
                OwnTextMentions(feed, units),
            )
        }) {
            val state = awaitUntil { it.segment != null && !it.content.isLoading }
            leadersAsked.await()
            assertNull(state.leaderboard)
            assertTrue(state.offersLeaderboard, "the card still shows")
            state.eventSink(SegmentEvent.OpenLeaderboard)
            assertEquals(SegmentLeaderboardScreen(uri, "Hill"), navigator.awaitNextScreen())
            val rest = cancelAndConsumeRemainingEvents().filterIsInstance<Event.Item<SegmentState>>().map { it.value }
            assertEquals(emptyList(), rest.mapNotNull { it.leaderboard })
        }
    }

    @Test
    fun aCarriedTypeReachesTheLeaderboardCard() = runTest {
        status = "active"
        val (segments, stars) = session()
        presenterTestOf({
            SegmentPresenter(
                SegmentScreen(uri, board = "eBike"),
                FakeNavigator(screen),
                segments,
                stars,
                names,
                trail,
                reports,
                feed,
                clubs,
                goals,
                units,
                amenityRepo,
                Clock.System,
                PhotoReminderSetting(db),
                TEST_SHARE_LINKS,
                OwnTextMentions(feed, units),
            )
        }) {
            awaitUntil { it.leaderboard != null }
            assertEquals("eBike", leadersRequested.single()["board"])
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aProposedSegmentReadsNoLeaderboard() = runTest {
        val (segments, stars) = session()
        presenterTestOf({
            SegmentPresenter(
                screen,
                FakeNavigator(screen),
                segments,
                stars,
                names,
                trail,
                reports,
                feed,
                clubs,
                goals,
                units,
                amenityRepo,
                Clock.System,
                PhotoReminderSetting(db),
                TEST_SHARE_LINKS,
                OwnTextMentions(feed, units),
            )
        }) {
            val state = awaitUntil { it.segment != null && it.efforts.isNotEmpty() }
            assertNull(state.leaderboard)
            assertEquals(emptyList(), leadersRequested)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun theHeadingNamesTheTrailsItLiesOnAndOpensThem() = runTest {
        val trail = "at://did:plc:importer/${Nsid.FEED_PATH}/hogback"
        paths = """["$trail"]"""
        val (segments, stars) = session()
        val navigator = FakeNavigator(screen)
        presenterTestOf({
            SegmentPresenter(
                screen,
                navigator,
                segments,
                stars,
                names,
                this@SegmentPresenterTest.trail,
                reports,
                feed,
                clubs,
                goals,
                units,
                amenityRepo,
                Clock.System,
                PhotoReminderSetting(db),
                TEST_SHARE_LINKS,
                OwnTextMentions(feed, units),
            )
        }) {
            val state = awaitUntil { it.trails.isNotEmpty() }
            assertEquals(listOf("Hogback Ridge Trail"), state.trails.map { it.name })
            assertEquals(listOf(listOf(trail)), pathsRequested)
            state.eventSink(SegmentEvent.OpenTrail(AtUri(trail)))
            assertEquals(PathScreen(trail, sport = "run"), navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aSegmentOnNoTrailReadsNoTrails() = runTest {
        val (segments, stars) = session()
        presenterTestOf({
            SegmentPresenter(
                screen,
                FakeNavigator(screen),
                segments,
                stars,
                names,
                trail,
                reports,
                feed,
                clubs,
                goals,
                units,
                amenityRepo,
                Clock.System,
                PhotoReminderSetting(db),
                TEST_SHARE_LINKS,
                OwnTextMentions(feed, units),
            )
        }) {
            val state = awaitUntil { it.segment != null && it.efforts.isNotEmpty() }
            assertTrue(state.trails.isEmpty())
            assertEquals(emptyList(), pathsRequested)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun trailsThatFailToLoadAreLeftOut() = runTest {
        paths = """["at://did:plc:importer/${Nsid.FEED_PATH}/hogback"]"""
        failPaths = true
        val (segments, stars) = session()
        presenterTestOf({
            SegmentPresenter(
                screen,
                FakeNavigator(screen),
                segments,
                stars,
                names,
                trail,
                reports,
                feed,
                clubs,
                goals,
                units,
                amenityRepo,
                Clock.System,
                PhotoReminderSetting(db),
                TEST_SHARE_LINKS,
                OwnTextMentions(feed, units),
            )
        }) {
            val state = awaitUntil { it.segment != null && it.efforts.isNotEmpty() }
            assertTrue(state.trails.isEmpty())
            assertNull(state.content.errorOrNull)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun theStarShowsWhatSelfHolds() = runTest {
        storedStar = """{"subject":{"uri":"$uri","cid":"bafysegx"},"createdAt":"2026-10-21T12:00:00Z"}"""
        val (segments, stars) = session()
        presenterTestOf({
            SegmentPresenter(
                screen,
                FakeNavigator(screen),
                segments,
                stars,
                names,
                trail,
                reports,
                feed,
                clubs,
                goals,
                units,
                amenityRepo,
                Clock.System,
                PhotoReminderSetting(db),
                TEST_SHARE_LINKS,
                OwnTextMentions(feed, units),
            )
        }) {
            assertEquals(true, awaitUntil { it.starred != null }.starred)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun anUnreadableStarIsntShownAsUnstarred() = runTest {
        pdsDown = true
        val (segments, stars) = session()
        presenterTestOf({
            SegmentPresenter(
                screen,
                FakeNavigator(screen),
                segments,
                stars,
                names,
                trail,
                reports,
                feed,
                clubs,
                goals,
                units,
                amenityRepo,
                Clock.System,
                PhotoReminderSetting(db),
                TEST_SHARE_LINKS,
                OwnTextMentions(feed, units),
            )
        }) {
            val state = awaitUntil { it.segment != null && it.efforts.isNotEmpty() }
            assertNull(state.starred)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aSessionWithoutTheGrantIsntOfferedTheStar() = runTest {
        val (segments, stars) = session(scope = "${AppScopes.DEFAULT_SCOPE}&collection=${Nsid.FEED_ACTIVITY}")
        presenterTestOf({
            SegmentPresenter(
                screen,
                FakeNavigator(screen),
                segments,
                stars,
                names,
                trail,
                reports,
                feed,
                clubs,
                goals,
                units,
                amenityRepo,
                Clock.System,
                PhotoReminderSetting(db),
                TEST_SHARE_LINKS,
                OwnTextMentions(feed, units),
            )
        }) {
            val state = awaitUntil { it.segment != null && it.efforts.isNotEmpty() }
            assertNull(state.starred)
            assertEquals("Hill", state.segment?.record?.name, "the segment shows as usual")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun togglingStarsAtOnceAndQueuesOneWrite() = runTest {
        val (segments, stars) = session()
        presenterTestOf({
            SegmentPresenter(
                screen,
                FakeNavigator(screen),
                segments,
                stars,
                names,
                trail,
                reports,
                feed,
                clubs,
                goals,
                units,
                amenityRepo,
                Clock.System,
                PhotoReminderSetting(db),
                TEST_SHARE_LINKS,
                OwnTextMentions(feed, units),
            )
        }) {
            val unstarred = awaitUntil { it.segment != null && it.starred == false }
            unstarred.eventSink(SegmentEvent.ToggleStar)
            unstarred.eventSink(SegmentEvent.ToggleStar)
            assertEquals(true, awaitUntil { it.starred == true }.starred)
            // Shown at once, queued just after.
            db.outbox().count(alice.value).first { it > 0 }
            val queued = db.outbox().pending(alice.value)
            assertEquals(
                listOf("put ${Nsid.FEED_SEGMENT_STAR}"),
                queued.map { "${it.operation} ${it.collection}" },
                "a double tap stars once",
            )
            assertEquals(segmentStarRkey(AtUri(uri)), queued.single().rkey)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun unstarringQueuesTheDelete() = runTest {
        storedStar = """{"subject":{"uri":"$uri","cid":"bafysegx"},"createdAt":"2026-10-21T12:00:00Z"}"""
        val (segments, stars) = session()
        presenterTestOf({
            SegmentPresenter(
                screen,
                FakeNavigator(screen),
                segments,
                stars,
                names,
                trail,
                reports,
                feed,
                clubs,
                goals,
                units,
                amenityRepo,
                Clock.System,
                PhotoReminderSetting(db),
                TEST_SHARE_LINKS,
                OwnTextMentions(feed, units),
            )
        }) {
            awaitUntil { it.segment != null && it.starred == true }.eventSink(SegmentEvent.ToggleStar)
            assertEquals(false, awaitUntil { it.starred == false }.starred)
            db.outbox().count(alice.value).first { it > 0 }
            assertEquals(
                listOf("delete ${Nsid.FEED_SEGMENT_STAR}"),
                db.outbox().pending(alice.value).map { "${it.operation} ${it.collection}" },
            )
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** The credit for the segment's data (segments/segment-records), once loaded; [source] and [license] set the record's. */
    private suspend fun creditFor(source: String, license: String, attribution: String? = null): SegmentCredit? {
        this.source = source
        this.license = license
        this.attribution = attribution
        val (segments, stars) = session()
        var credit: SegmentCredit? = null
        presenterTestOf({
            SegmentPresenter(
                screen,
                FakeNavigator(screen),
                segments,
                stars,
                names,
                trail,
                reports,
                feed,
                clubs,
                goals,
                units,
                amenityRepo,
                Clock.System,
                PhotoReminderSetting(db),
                TEST_SHARE_LINKS,
                OwnTextMentions(feed, units),
            )
        }) {
            credit = awaitUntil { it.segment != null }.credit
            cancelAndIgnoreRemainingEvents()
        }
        return credit
    }

    @Test fun anAthleteSegmentHasNoDataCredit() = runTest { assertNull(creditFor("athlete", "CC0-1.0")) }

    @Test
    fun anOsmSegmentCreditsOpenStreetMap() = runTest { assertEquals(SegmentCredit.OpenStreetMap("ODbL-1.0"), creditFor("osm", "ODbL-1.0")) }

    @Test fun anAgencySegmentCreditsTheAgency() = runTest { assertEquals(SegmentCredit.Agency("CC0-1.0"), creditFor("agency", "CC0-1.0")) }

    @Test
    fun anAgencySegmentNamesItsAttribution() = runTest {
        assertEquals(
            SegmentCredit.Agency("CC0-1.0", "USDA Forest Service"),
            creditFor("agency", "CC0-1.0", attribution = "USDA Forest Service"),
        )
        assertEquals(SegmentCredit.Agency("CC0-1.0"), creditFor("agency", "CC0-1.0", attribution = "  "))
    }

    @Test
    fun aMappedDatasetSegmentCreditsItsAttributionAndLicence() = runTest {
        assertEquals(
            SegmentCredit.Agency("CC-BY-4.0", "Draper City GIS Division"),
            creditFor("agency", "CC-BY-4.0", attribution = "Draper City GIS Division"),
        )
        assertEquals(SegmentCredit.Agency("ODC-By-1.0"), creditFor("agency", "ODC-By-1.0"))
    }

    @Test
    fun anAthleteSegmentsAttributionIsIgnored() = runTest {
        assertNull(creditFor("athlete", "CC0-1.0", attribution = "USDA Forest Service"))
    }

    @Test
    fun anUnknownSourceShowsOnlyItsLicence() = runTest {
        assertEquals(SegmentCredit.License("CC-BY-4.0"), creditFor("survey", "CC-BY-4.0"))
    }

    @Test fun anUnknownSourceWithABlankLicenceShowsNothing() = runTest { assertNull(creditFor("survey", " ")) }

    // ---------------------------------------------------------------- Community names (segments/segment-names)

    private val bobsProposal = "at://did:plc:bob/${Nsid.FEED_SEGMENT_NAME_PROPOSAL}/3kbob"
    private val alicesProposal = "at://$alice/${Nsid.FEED_SEGMENT_NAME_PROPOSAL}/3kali"

    @Suppress("LongParameterList") // A proposal view's fields, as JSON.
    private fun proposal(uri: String, did: String, name: String, up: Int, down: Int, vote: String? = null) =
        """{"uri":"$uri","cid":"bafy${uri.takeLast(4)}","name":"$name","proposer":{"did":"$did","handle":"x.test"},""" +
            """"openedAt":"2026-10-20T00:00:00Z","up":$up,"down":$down""" +
            vote.orEmpty() +
            "}"

    /** A segment renamed "Wiggly Woods", with Bob's and Alice's open proposals; [canPropose] and [canVote] are Alice's flags. */
    private fun renamed(canPropose: Boolean = false, canVote: Boolean = true, bobVote: String? = null, bobUp: Int = 3) {
        status = "active"
        naming =
            ""","name":"Wiggly Woods",""" +
                """"nameHistory":[{"name":"Wiggly Woods","adoptedAt":"2026-09-01T00:00:00Z","up":6,"down":1,""" +
                """"proposer":{"did":"$alice","handle":"alice.test"}}],""" +
                """"nameProposals":[${proposal(bobsProposal, "did:plc:bob", "Rooty Run", bobUp, 1, bobVote)},""" +
                """${proposal(alicesProposal, alice.value, "Rooty Ridge", 2, 0)}],""" +
                """"viewer":{"canProposeName":$canPropose,"canVoteOnNames":$canVote}"""
    }

    @Test
    fun aRenamedSegmentShowsItsCurrentAndOriginalNames() = runTest {
        renamed()
        val (segments, stars) = session()
        presenterTestOf({
            SegmentPresenter(
                screen,
                FakeNavigator(screen),
                segments,
                stars,
                names,
                trail,
                reports,
                feed,
                clubs,
                goals,
                units,
                amenityRepo,
                Clock.System,
                PhotoReminderSetting(db),
                TEST_SHARE_LINKS,
                OwnTextMentions(feed, units),
            )
        }) {
            val state = awaitUntil { it.segment != null }
            assertEquals("Wiggly Woods", state.segment?.currentName)
            assertEquals("Hill", state.originalName)
            assertEquals(listOf("Wiggly Woods"), state.segment?.nameHistory?.map { it.name })
            assertEquals(alice.value, state.names.viewerDid)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun anUpVoteShowsAtOnceAndCountsOnceWhenTheAppViewCatchesUp() = runTest {
        renamed()
        val (segments, stars) = session()
        presenterTestOf({
            SegmentPresenter(
                screen,
                FakeNavigator(screen),
                segments,
                stars,
                names,
                trail,
                reports,
                feed,
                clubs,
                goals,
                units,
                amenityRepo,
                Clock.System,
                PhotoReminderSetting(db),
                TEST_SHARE_LINKS,
                OwnTextMentions(feed, units),
            )
        }) {
            val loaded = awaitUntil { it.segment != null }
            assertTrue(loaded.canVote && loaded.names.canVoteHere)
            loaded.names.eventSink(PlaceNameEvent.Vote(AtUri(bobsProposal), SegmentNameVoteDirection.UP))
            val voted = awaitUntil { s -> s.segment?.nameProposals?.first()?.viewerVote != null }
            val bob = voted.segment!!.nameProposals.first()
            assertEquals(4 to 1, bob.up to bob.down)

            val voteUri = bob.viewerVote!!.uri.value
            renamed(bobVote = ""","viewerVote":{"uri":"$voteUri","direction":"up"}""", bobUp = 4)
            voted.eventSink(SegmentEvent.Retry)
            val caughtUp = awaitUntil { s -> s.segment?.nameProposals?.first()?.let { it.up == 4 && !s.content.isLoading } == true }
            assertEquals(4 to 1, caughtUp.segment!!.nameProposals.first().let { it.up to it.down }, "counted once")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aSessionWithoutVotesInItsGrantCantVote() = runTest {
        renamed()
        val (segments, stars) = session(scope = "${AppScopes.DEFAULT_SCOPE}&collection=${Nsid.FEED_ACTIVITY}")
        presenterTestOf({
            SegmentPresenter(
                screen,
                FakeNavigator(screen),
                segments,
                stars,
                names,
                trail,
                reports,
                feed,
                clubs,
                goals,
                units,
                amenityRepo,
                Clock.System,
                PhotoReminderSetting(db),
                TEST_SHARE_LINKS,
                OwnTextMentions(feed, units),
            )
        }) {
            val state = awaitUntil { it.segment != null }
            assertTrue(state.canVote)
            assertFalse(state.names.canVoteHere)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun proposeIsOfferedOnlyWhenTheViewerMayPropose() = runTest {
        renamed(canPropose = false)
        val (segments, stars) = session()
        presenterTestOf({
            SegmentPresenter(
                screen,
                FakeNavigator(screen),
                segments,
                stars,
                names,
                trail,
                reports,
                feed,
                clubs,
                goals,
                units,
                amenityRepo,
                Clock.System,
                PhotoReminderSetting(db),
                TEST_SHARE_LINKS,
                OwnTextMentions(feed, units),
            )
        }) {
            val state = awaitUntil { it.segment != null }
            assertFalse(state.canPropose)
            state.names.eventSink(PlaceNameEvent.ProposeName)
            // Other parts of the page may still be loading, so check only what the event would open.
            testScheduler.runCurrent()
            assertNull(mostRecentItemOr(state).names.sheet)
            cancelAndIgnoreRemainingEvents()
        }
        renamed(canPropose = true)
        presenterTestOf({
            SegmentPresenter(
                screen,
                FakeNavigator(screen),
                segments,
                stars,
                names,
                trail,
                reports,
                feed,
                clubs,
                goals,
                units,
                amenityRepo,
                Clock.System,
                PhotoReminderSetting(db),
                TEST_SHARE_LINKS,
                OwnTextMentions(feed, units),
            )
        }) {
            val state = awaitUntil { it.segment?.viewer?.canProposeName == true }
            state.names.eventSink(PlaceNameEvent.ProposeName)
            val sheet = awaitUntil { it.names.sheet != null }.names.sheet!!
            assertEquals("Wiggly Woods", sheet.currentName)
            assertNull(sheet.proposal)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun deletingOnesOwnProposalAsksFirstThenHidesIt() = runTest {
        renamed()
        val (segments, stars) = session()
        presenterTestOf({
            SegmentPresenter(
                screen,
                FakeNavigator(screen),
                segments,
                stars,
                names,
                trail,
                reports,
                feed,
                clubs,
                goals,
                units,
                amenityRepo,
                Clock.System,
                PhotoReminderSetting(db),
                TEST_SHARE_LINKS,
                OwnTextMentions(feed, units),
            )
        }) {
            val state = awaitUntil { it.segment != null }
            state.names.eventSink(PlaceNameEvent.DeleteProposal(AtUri(alicesProposal)))
            val asking = awaitUntil { it.names.confirmDelete != null }
            asking.names.eventSink(PlaceNameEvent.ConfirmDelete(true))
            val deleted = awaitUntil { s ->
                s.names.confirmDelete == null && s.segment?.nameProposals?.none { it.uri.value == alicesProposal } == true
            }
            assertEquals(listOf(bobsProposal), deleted.segment!!.nameProposals.map { it.uri.value })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun editingOnesOwnProposalOpensTheSheetWithItsName() = runTest {
        renamed()
        val (segments, stars) = session()
        presenterTestOf({
            SegmentPresenter(
                screen,
                FakeNavigator(screen),
                segments,
                stars,
                names,
                trail,
                reports,
                feed,
                clubs,
                goals,
                units,
                amenityRepo,
                Clock.System,
                PhotoReminderSetting(db),
                TEST_SHARE_LINKS,
                OwnTextMentions(feed, units),
            )
        }) {
            val state = awaitUntil { it.segment != null }
            state.names.eventSink(PlaceNameEvent.EditProposal(AtUri(alicesProposal)))
            val sheet = awaitUntil { it.names.sheet != null }.names.sheet!!
            assertEquals(alicesProposal, sheet.proposal)
            assertEquals("Rooty Ridge", sheet.proposalName)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun someoneElsesProposalOffersNoEditOrDelete() = runTest {
        renamed()
        val (segments, stars) = session()
        presenterTestOf({
            SegmentPresenter(
                screen,
                FakeNavigator(screen),
                segments,
                stars,
                names,
                trail,
                reports,
                feed,
                clubs,
                goals,
                units,
                amenityRepo,
                Clock.System,
                PhotoReminderSetting(db),
                TEST_SHARE_LINKS,
                OwnTextMentions(feed, units),
            )
        }) {
            val state = awaitUntil { it.segment != null }
            state.names.eventSink(PlaceNameEvent.EditProposal(AtUri(bobsProposal)))
            state.names.eventSink(PlaceNameEvent.DeleteProposal(AtUri(bobsProposal)))
            testScheduler.runCurrent()
            val after = mostRecentItemOr(state)
            assertNull(after.names.sheet)
            assertNull(after.names.confirmDelete)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun anAdoptedNameOffersNoEdit() = runTest {
        renamed()
        val (segments, stars) = session()
        presenterTestOf({
            SegmentPresenter(
                screen,
                FakeNavigator(screen),
                segments,
                stars,
                names,
                trail,
                reports,
                feed,
                clubs,
                goals,
                units,
                amenityRepo,
                Clock.System,
                PhotoReminderSetting(db),
                TEST_SHARE_LINKS,
                OwnTextMentions(feed, units),
            )
        }) {
            val state = awaitUntil { it.segment != null }
            // Alice's adopted "Wiggly Woods" is in the history only, not among the open proposals.
            state.names.eventSink(PlaceNameEvent.EditProposal(AtUri("at://$alice/${Nsid.FEED_SEGMENT_NAME_PROPOSAL}/3kadopted")))
            testScheduler.runCurrent()
            assertNull(mostRecentItemOr(state).names.sheet)
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** A rider's view of a segment's dogs (segments/trail-detail-suggestions): imported "on leash", and bob's open "no dogs". */
    private val ridersTrail =
        ""","trail":{"dog":"leashed"},"trailDetails":[{"detail":"dog","source":"osm","confirmations":2}],""" +
            """"trailSuggestions":[{"uri":"at://did:plc:bob/${Nsid.FEED_TRAIL_DETAIL_SUGGESTION}/3kbob","cid":"bafybobx",""" +
            """"detail":"dog",""" +
            """"value":{"dog":"no"},"author":{"did":"did:plc:bob","handle":"bob.test"},""" +
            """"openedAt":"2026-11-10T00:00:00Z","up":2,"down":0}],""" +
            """"viewer":{"canVoteOnTrailDetails":true,"canSuggestTrailDetails":true,"recentEffort":true}"""

    /** segments/trail-detail-suggestions: a rider confirms a detail and picking a value already suggested agrees with it. */
    @Test
    fun aRiderConfirmsAndAgreesThroughThePicker() = runTest {
        naming = ridersTrail
        val (segments, stars) = session()
        presenterTestOf({
            SegmentPresenter(
                screen,
                FakeNavigator(screen),
                segments,
                stars,
                names,
                trail,
                reports,
                feed,
                clubs,
                goals,
                units,
                amenityRepo,
                Clock.System,
                PhotoReminderSetting(db),
                TEST_SHARE_LINKS,
                OwnTextMentions(feed, units),
            )
        }) {
            val loaded = awaitUntil { it.segment != null }
            assertTrue(loaded.trailGroups().flatMap { it.rows }.single { it.key == "dog" }.opens)
            loaded.trail.eventSink(TrailEvent.Open("dog"))
            val sheet = awaitUntil { it.trail.sheet != null }
            sheet.trail.eventSink(TrailEvent.Confirm(still = true))
            val confirmed = awaitUntil { it.trail.sheet?.stillRight == true }
            assertEquals(3, confirmed.segment?.trailDetails?.single()?.confirmations, "counted at once")
            confirmed.trail.eventSink(TrailEvent.Suggest("dog"))
            val picking = awaitUntil { it.trail.picker != null }
            val noDogs = picking.trail.picker!!.options.indexOfFirst { it.suggested }
            picking.trail.eventSink(TrailEvent.Pick(noDogs))
            awaitUntil { it.trail.picker?.selected == noDogs }.trail.eventSink(TrailEvent.Send)
            val agreed = awaitUntil { it.segment?.trailSuggestions?.single()?.viewerVote != null }
            assertEquals(3, agreed.segment?.trailSuggestions?.single()?.up)
            assertNull(agreed.trail.picker)
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** segments/trail-detail-suggestions: a recent rider gets the quick check, and Not now puts it off for the season. */
    @Test
    fun theQuickCheckShowsToARecentRiderUntilPutOff() = runTest {
        naming = ridersTrail
        val (segments, stars) = session()
        presenterTestOf({
            SegmentPresenter(
                screen,
                FakeNavigator(screen),
                segments,
                stars,
                names,
                trail,
                reports,
                feed,
                clubs,
                goals,
                units,
                amenityRepo,
                Clock.System,
                PhotoReminderSetting(db),
                TEST_SHARE_LINKS,
                OwnTextMentions(feed, units),
            )
        }) {
            val check = awaitUntil { it.trail.quickCheck != null }
            assertEquals(listOf("dog"), check.trail.quickCheck!!.rows.map { it.key })
            check.trail.eventSink(TrailEvent.NotNow)
            awaitUntil { it.trail.quickCheck == null }
            assertFalse(trail.quickCheckDue(AtUri(uri)))
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** segments/trail-reports: a recent rider reports conditions, which show on the card at once; Post waits for a tag or a photo. */
    @Test
    fun aRecentRiderReportsConditions() = runTest {
        naming = ""","viewer":{"canReportConditions":true,"lastEffortAt":"2026-11-22T10:00:00Z"}"""
        val (segments, stars) = session()
        presenterTestOf({
            SegmentPresenter(
                screen,
                FakeNavigator(screen),
                segments,
                stars,
                names,
                trail,
                reports,
                feed,
                clubs,
                goals,
                units,
                amenityRepo,
                Clock.System,
                PhotoReminderSetting(db),
                TEST_SHARE_LINKS,
                OwnTextMentions(feed, units),
            )
        }) {
            val loaded = awaitUntil { it.reports.card != null }
            assertTrue(loaded.reports.card!!.offersReport)
            loaded.reports.eventSink(ReportEvent.Open)
            val sheet = awaitUntil { it.reports.sheet != null }
            assertFalse(sheet.reports.sheet!!.canPost, "nothing chosen yet")
            sheet.reports.eventSink(ReportEvent.Toggle(TrailCondition.MUDDY))
            val chosen = awaitUntil { it.reports.sheet?.canPost == true }
            chosen.reports.eventSink(ReportEvent.Post)
            val posted = awaitUntil { it.reports.sheet == null && it.segment?.conditions?.lead == TrailCondition.MUDDY }
            assertEquals(AppText.named("trail_condition_muddy"), posted.reports.card?.lead)
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** feed/mentions: whom and what the note mentions goes with the report, and shows on it at once. */
    @Test
    fun aReportsNoteKeepsWhatItMentions() = runTest {
        naming = ""","viewer":{"canReportConditions":true,"lastEffortAt":"2026-11-22T10:00:00Z"}"""
        val (segments, stars) = session()
        presenterTestOf({
            SegmentPresenter(
                screen,
                FakeNavigator(screen),
                segments,
                stars,
                names,
                trail,
                reports,
                feed,
                clubs,
                goals,
                units,
                amenityRepo,
                Clock.System,
                PhotoReminderSetting(db),
                TEST_SHARE_LINKS,
                OwnTextMentions(feed, units),
            )
        }) {
            awaitUntil { it.reports.card != null }.reports.eventSink(ReportEvent.Open)
            awaitUntil { it.reports.sheet != null }.reports.eventSink(ReportEvent.Toggle(TrailCondition.MUDDY))
            val sheet = awaitUntil { it.reports.sheet?.canPost == true }.reports.sheet!!
            val written = typeMention(sheet.note, "Wet from @wig", FakeMentions.WIGGLY_WOODS) { it.reports.sheet?.mentions }
            assertNull(written.reports.sheet?.mentions?.unseen, "a report is for everyone")
            written.reports.eventSink(ReportEvent.Post)
            awaitUntil { it.reports.sheet == null && it.segment?.conditions != null }
            val posted = reports.changes.value.values.single().posted.single()
            assertEquals("Wet from Wiggly Woods", posted.note)
            assertEquals(FakeMentions.WIGGLY_WOODS, MentionText.of(posted.note.orEmpty(), posted.noteFacets).links.single().target)
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** segments/trail-reports: a note past the lexicon's 300 holds Post back until it's shortened. */
    @Test
    fun aNoteTooLongHoldsPostBack() = runTest {
        naming = ""","viewer":{"canReportConditions":true,"lastEffortAt":"2026-11-22T10:00:00Z"}"""
        val (segments, stars) = session()
        presenterTestOf({
            SegmentPresenter(
                screen,
                FakeNavigator(screen),
                segments,
                stars,
                names,
                trail,
                reports,
                feed,
                clubs,
                goals,
                units,
                amenityRepo,
                Clock.System,
                PhotoReminderSetting(db),
                TEST_SHARE_LINKS,
                OwnTextMentions(feed, units),
            )
        }) {
            val loaded = awaitUntil { it.reports.card != null }
            loaded.reports.eventSink(ReportEvent.Open)
            awaitUntil { it.reports.sheet != null }.reports.eventSink(ReportEvent.Toggle(TrailCondition.MUDDY))
            val chosen = awaitUntil { it.reports.sheet?.canPost == true }
            chosen.reports.sheet!!.note.edit { replace(0, length, "x".repeat(301)) }
            val over = awaitUntil { it.reports.sheet?.noteFits == false }
            assertFalse(over.reports.sheet!!.canPost)
            over.reports.sheet!!.note.edit { replace(0, length, "x".repeat(300)) }
            awaitUntil { it.reports.sheet?.noteFits == true && it.reports.sheet?.canPost == true }
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** segments/trail-reports: a viewer who hasn't ridden it lately gets no card and no sheet. */
    @Test
    fun aViewerWhoMayNotReportGetsNoSheet() = runTest {
        naming = ""
        val (segments, stars) = session()
        presenterTestOf({
            SegmentPresenter(
                screen,
                FakeNavigator(screen),
                segments,
                stars,
                names,
                trail,
                reports,
                feed,
                clubs,
                goals,
                units,
                amenityRepo,
                Clock.System,
                PhotoReminderSetting(db),
                TEST_SHARE_LINKS,
                OwnTextMentions(feed, units),
            )
        }) {
            val loaded = awaitUntil { it.segment != null }
            assertNull(loaded.reports.card)
            loaded.reports.eventSink(ReportEvent.Open)
            expectNoEvents()
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** places/amenities, segments/segment-page: a climb's water partway up and the viewpoint at its top, measured in its direction. */
    @Test
    fun theSegmentListsWhatsAlongItAndFocusesItsMapOnASelection() = runTest {
        places.along =
            listOf(
                TestAmenities.view("n1", AmenityKind.DRINKING_WATER, along = 400),
                TestAmenities.view("n2", AmenityKind.VIEWPOINT, along = 950),
            )
        val (segments, stars) = session()
        presenterTestOf({
            SegmentPresenter(
                screen,
                FakeNavigator(screen),
                segments,
                stars,
                names,
                trail,
                reports,
                feed,
                clubs,
                goals,
                units,
                amenityRepo,
                Clock.System,
                PhotoReminderSetting(db),
                TEST_SHARE_LINKS,
                OwnTextMentions(feed, units),
            )
        }) {
            // Measured once the segment's length is known.
            val card = assertNotNull(awaitUntil { it.amenities != null && it.segment != null }.amenities)
            assertEquals(AmenityCard.AlongTheWay, card.card)
            assertNotNull(card.rows[0].value, "the water trails how far in")
            assertNotNull(card.rows[1].end, "the viewpoint 50 m from the top trails End")
            card.eventSink(card.selectEvent(card.rows[0]))
            val open = awaitUntil { it.amenities?.selected != null }.amenities!!
            val focus = assertNotNull(open.focus, "the page's map moves to the selected mark")
            assertEquals(card.rows[0].point.lat, focus.lat)
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** segments/segment-page: amenities never change what leads the sheet. */
    @Test
    fun sheetStillRestsOnTheBoards() = runTest {
        status = "active"
        places.along = listOf(TestAmenities.view("n1", AmenityKind.TOILETS, along = 500))
        val (segments, stars) = session()
        presenterTestOf({
            SegmentPresenter(
                screen,
                FakeNavigator(screen),
                segments,
                stars,
                names,
                trail,
                reports,
                feed,
                clubs,
                goals,
                units,
                amenityRepo,
                Clock.System,
                PhotoReminderSetting(db),
                TEST_SHARE_LINKS,
                OwnTextMentions(feed, units),
            )
        }) {
            val state = awaitUntil { it.leaderboard != null && it.amenities != null }
            assertTrue(state.offersLeaderboard, "the boards lead as they do without amenities")
            assertEquals(1, state.amenities!!.total)
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** segments/segment-map-viewer: a tapped mark shows in the card until the map is tapped elsewhere. */
    @Test
    fun theEnlargedMapPinsATappedAmenityUntilTappedElsewhere() = runTest {
        places.along = listOf(TestAmenities.view("n1", AmenityKind.TOILETS, along = 500))
        val (segments, _) = session()
        val mapScreen = SegmentMapScreen(uri)
        presenterTestOf({ SegmentMapPresenter(mapScreen, FakeNavigator(mapScreen), segments, units, amenityRepo) }) {
            val list = assertNotNull(awaitUntil { it.amenities != null }.amenities)
            assertNull(list.focus)
            list.eventSink(list.markEvent(list.rows.single().id))
            val pinned = awaitUntil { it.pinnedAmenity != null }
            assertEquals(list.rows.single(), pinned.pinnedAmenity)
            pinned.amenities!!.eventSink(pinned.amenities!!.closeEvent)
            awaitUntil { it.pinnedAmenity == null }
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** segments/segment-map-viewer: with none, the map is as before. */
    @Test
    fun theEnlargedMapOfASegmentWithNoAmenitiesHasNone() = runTest {
        places.along = emptyList()
        val (segments, _) = session()
        val mapScreen = SegmentMapScreen(uri)
        presenterTestOf({ SegmentMapPresenter(mapScreen, FakeNavigator(mapScreen), segments, units, amenityRepo) }) {
            val loaded = awaitUntil { it.content.data != null }
            places.answered.await()
            testScheduler.runCurrent()
            // An empty answer changes nothing the page shows, so no state need follow the loaded one.
            assertNull(mostRecentItemOr(loaded).amenities)
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** Corner Canyon Classic's window: 7:00 AM to 2:00 PM MDT on May 16, 2026. */
    private val raceStart = Instant.parse("2026-05-16T13:00:00Z")
    private val raceEnd = Instant.parse("2026-05-16T20:00:00Z")

    private fun serveRaceOrganizer(named: Boolean = false) {
        val name = if (named) ""","name":"Corner Canyon Classic"""" else ""
        val update = "at://did:plc:wts/app.activitytracker.club.trailUpdate/3k"
        naming =
            ""","raceOrganizer":{"club":{"did":"did:plc:wts","handle":"wasatchtrails.org","displayName":"Wasatch Trail Series"},""" +
                """"role":"raceOrganizer","race":{"windowEnd":"$raceEnd"$name},""" +
                """"status":{"state":"closed","setAt":"2026-05-15T12:00:00Z","update":"$update",""" +
                """"startsAt":"$raceStart","endsAt":"$raceEnd","reopensAt":"$raceEnd"}}"""
    }

    /** The race organizer's line's text name through the presenter's clock at [at]; null without a line. */
    private suspend fun TestScope.raceLineAt(at: Instant): String? {
        val (segments, stars) = session()
        var line: io.github.solcott.activitytracker.app.segment.StewardLine? = null
        val clock =
            object : Clock {
                override fun now() = at
            }
        presenterTestOf({
            SegmentPresenter(
                screen,
                FakeNavigator(screen),
                segments,
                stars,
                names,
                trail,
                reports,
                feed,
                clubs,
                goals,
                units,
                amenityRepo,
                clock,
                PhotoReminderSetting(db),
                TEST_SHARE_LINKS,
                OwnTextMentions(feed, units),
            )
        }) {
            line = awaitUntil { it.segment != null }.raceOrganizer
            cancelAndIgnoreRemainingEvents()
        }
        return (line?.text as? AppText.Named)?.name
    }

    @Test
    fun theRaceOrganizersLineFollowsItsWindowAtEachBoundary() = runTest {
        serveRaceOrganizer()
        // Ahead of its start, when it applies; from its start, until when; from its end, no status but the course.
        assertEquals("race_closed_scheduled_per", raceLineAt(raceStart - 1.minutes))
        assertEquals("race_closed_until_per", raceLineAt(raceStart))
        assertEquals("race_closed_until_per", raceLineAt(raceEnd - 1.minutes))
        assertEquals("race_course_per", raceLineAt(raceEnd))
    }

    @Test
    fun aRaceClosureNamesItsRaceOnlyWhenServedItsName() = runTest {
        serveRaceOrganizer(named = true)
        assertEquals("race_named_closed_until_per", raceLineAt(raceStart))
        serveRaceOrganizer()
        assertEquals("race_closed_until_per", raceLineAt(raceStart), "a members-only club's race, unnamed to a non-member")
    }

    @Test
    fun aSegmentWithNoCountingGrantHasNoRaceLine() = runTest {
        assertNull(raceLineAt(raceStart))
    }
}
