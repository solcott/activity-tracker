package io.github.solcott.activitytracker.app

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withCompositionLocals
import app.cash.turbine.Event
import co.touchlab.kermit.Logger
import com.slack.circuit.retained.LocalRetainedStateRegistry
import com.slack.circuit.retained.RetainedStateRegistry
import com.slack.circuit.test.FakeNavigator
import io.github.solcott.activitytracker.app.activitylist.ActivityListEvent
import io.github.solcott.activitytracker.app.club.ClubEventScreen
import io.github.solcott.activitytracker.app.club.ClubScreen
import io.github.solcott.activitytracker.app.club.RaceTexts
import io.github.solcott.activitytracker.app.comments.CommentsScreen
import io.github.solcott.activitytracker.app.detail.ActivityDetailScreen
import io.github.solcott.activitytracker.app.inbox.InboxScreen
import io.github.solcott.activitytracker.app.mentions.OwnTextMentions
import io.github.solcott.activitytracker.app.posts.PostEvent
import io.github.solcott.activitytracker.app.posts.QuoteEvent
import io.github.solcott.activitytracker.app.profile.ClimbingPyramidScreen
import io.github.solcott.activitytracker.app.profile.ProfileEvent
import io.github.solcott.activitytracker.app.profile.ProfilePresenter
import io.github.solcott.activitytracker.app.profile.ProfileScreen
import io.github.solcott.activitytracker.app.profile.ProfileState
import io.github.solcott.activitytracker.app.profile.ProfileTab
import io.github.solcott.activitytracker.app.record.ImportActivityScreen
import io.github.solcott.activitytracker.app.report.ReportOuterEvent
import io.github.solcott.activitytracker.app.report.ReportingEvent
import io.github.solcott.activitytracker.app.segment.PathScreen
import io.github.solcott.activitytracker.app.segment.SegmentScreen
import io.github.solcott.activitytracker.app.segment.StarredSegmentsScreen
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.OrganizationTexts
import io.github.solcott.activitytracker.app.text.VerificationTexts
import io.github.solcott.activitytracker.app.text.VouchTexts
import io.github.solcott.activitytracker.app.week.SkyWeekTexts
import io.github.solcott.activitytracker.atproto.crypto.DpopKey
import io.github.solcott.activitytracker.atproto.oauth.OAuthSession
import io.github.solcott.activitytracker.data.activity.ActivityPlaces
import io.github.solcott.activitytracker.data.activity.ActivityRepository
import io.github.solcott.activitytracker.data.activity.ActivityViews
import io.github.solcott.activitytracker.data.activity.AthleteWeek
import io.github.solcott.activitytracker.data.activity.PrivacyZones
import io.github.solcott.activitytracker.data.activity.testFormy
import io.github.solcott.activitytracker.data.clubs.RaceOptInRepository
import io.github.solcott.activitytracker.data.clubs.testClubModerationRepository
import io.github.solcott.activitytracker.data.clubs.testClubRepository
import io.github.solcott.activitytracker.data.clubs.testClubSessions
import io.github.solcott.activitytracker.data.clubs.testClubTrailRepository
import io.github.solcott.activitytracker.data.clubs.testVouchRepository
import io.github.solcott.activitytracker.data.db.AppDatabase
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.signedInTestSession
import io.github.solcott.activitytracker.data.feed.FeedRepository
import io.github.solcott.activitytracker.data.feed.QuotePosts
import io.github.solcott.activitytracker.data.feedstate.LocalLikes
import io.github.solcott.activitytracker.data.goals.GoalRepository
import io.github.solcott.activitytracker.data.inbox.InboxCount
import io.github.solcott.activitytracker.data.inbox.InboxCounts
import io.github.solcott.activitytracker.data.inbox.InboxRepository
import io.github.solcott.activitytracker.data.invites.ActivityInvitesRepository
import io.github.solcott.activitytracker.data.moderation.ReportRepository
import io.github.solcott.activitytracker.data.moderation.ReportTarget
import io.github.solcott.activitytracker.data.profile.BlockRepository
import io.github.solcott.activitytracker.data.profile.FollowRequestsRepository
import io.github.solcott.activitytracker.data.segments.SegmentNames
import io.github.solcott.activitytracker.data.sites.RouteRepository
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
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.AppScopes
import io.github.solcott.activitytracker.lexicon.app.AthleteSpace
import io.github.solcott.activitytracker.lexicon.app.BrandReview
import io.github.solcott.activitytracker.lexicon.app.GetVouched
import io.github.solcott.activitytracker.lexicon.app.OrganizationKind
import io.github.solcott.activitytracker.lexicon.app.PostEmbedView
import io.github.solcott.activitytracker.lexicon.app.PostProposalStatus
import io.github.solcott.activitytracker.lexicon.app.PostView
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.QuotedPost
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.VouchRelation
import io.github.solcott.activitytracker.lexicon.app.VouchedCount
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import io.github.solcott.dataresult.DataError
import io.github.solcott.uistate.errorOrNull
import io.github.solcott.uistate.hasAnswer
import io.github.solcott.uistate.hasLoaded
import io.github.solcott.uistate.isLoading
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.http.headersOf
import java.util.Base64
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Alice views Bob's profile. The AppView never catches up with her follow, as when Jetstream lags. */
@Suppress("LargeClass") // One test per part of the profile, over the same fake PDS and AppView.
class ProfilePresenterTest {
    private val alice = Did("did:plc:alice")
    private var bob = """{"did":"did:plc:bob","handle":"bob.test","followersCount":3}"""
    private var aliceProfile = """{"did":"$alice","handle":"alice.test","followPolicy":"approve"}"""

    /** Holds each `putRecord` until completed, so the test sees the follow in flight. */
    private val putGate = CompletableDeferred<Unit>()
    private val putStarted = CompletableDeferred<Unit>()
    private var failPut = false
    private var puts = 0

    /** Fail `getProfile`, `getAuthorActivities` or `getFollowRequests` while set, as a dropped connection would. */
    private var failProfile = false
    private var failActivities = false
    private var failRequests = false

    /** Bob's activities as `getAuthorActivities` serves them, and the actor each request named. */
    private var served = emptyList<ActivityView>()
    private val activityRequests = mutableListOf<String?>()

    /** Reads of Alice's own profile record, which only her own profile's About marks ask for. */
    private var ownReads = 0

    /** Each `com.atproto.space.putRecord`, as `<space key> <collection>`. */
    private val spacePuts = mutableListOf<String>()

    /** Completes on the first `com.atproto.space.putRecord`. */
    private val spacePut = CompletableDeferred<Unit>()

    /** Our trails of [CLUB] as `getClubTrails` serves them, and the clubs each request named (clubs/organization-accounts). */
    private var clubTrails = """{"trails":[]}"""
    private val clubTrailRequests = mutableListOf<String?>()

    /** What `getPyramid` serves for Bob's last 12 months (climbing/route-ticks), and completes once it has. */
    private var pyramids = """{"pyramids":[]}"""
    private val pyramidsServed = CompletableDeferred<Unit>()

    /** Whether a club has left one live invite in Alice's inbox. */
    private var clubInvite = false

    /** Whether Alice holds a session as Lone Peak, whose host has two open reports for her to review (clubs/club-moderation). */
    private var moderatesAClub = false

    private val http =
        HttpClient(
            MockEngine { request ->
                val json = headersOf("Content-Type", "application/json")
                if (request.url.host == "host.test" && request.url.encodedPath == "/xrpc/${Nsid.ATGRP_MOD_QUERY_SUBJECTS}") {
                    val report =
                        """{"status":"open","createdAt":"2026-12-01T10:00:00Z","updatedAt":"2026-12-01T10:00:00Z","subject":"did:plc:"""
                    return@MockEngine respond("""{"subjects":[${report}dave"},${report}erin"}]}""", headers = json)
                }
                when (request.url.encodedPath) {
                    "/xrpc/com.atproto.server.getServiceAuth" -> {
                        respond("""{"token":"service-jwt"}""", headers = json)
                    }

                    "/xrpc/${Nsid.FEED_GET_PYRAMID}" -> {
                        respond(pyramids, headers = json).also { pyramidsServed.complete(Unit) }
                    }

                    "/xrpc/${Nsid.ACTOR_GET_PROFILE}" -> {
                        if (failProfile) throw IOException("Connection refused")
                        if (request.url.parameters["actor"] == alice.value) {
                            respond(aliceProfile, headers = json)
                        } else {
                            respond(bob, headers = json)
                        }
                    }

                    "/xrpc/${GetVouched.NSID}" -> {
                        vouchedAsked += request.url.parameters["actor"].orEmpty()
                        respond(
                            """{"organizations":[{"organization":{"did":"did:plc:pcc","handle":"pcmtb.org","kind":"team",""" +
                                """"displayName":"Park City Composite"},"relation":"team","isClub":true}]}""",
                            headers = json,
                        )
                    }

                    "/xrpc/${Nsid.GRAPH_GET_FOLLOW_REQUESTS}" -> {
                        if (failRequests) throw IOException("Connection refused")
                        respond(
                            """{"requests":[{"did":"did:plc:bob","handle":"bob.test"},{"did":"did:plc:carol","handle":"carol.test"}]}""",
                            headers = json,
                        )
                    }

                    "/xrpc/com.atproto.repo.getRecord" -> {
                        ownReads++
                        respond(
                            """{"uri":"at://$alice/${Nsid.ACTOR_PROFILE}/self","value":{"details":{"location":{"locality":"Portland"}}}}""",
                            headers = json,
                        )
                    }

                    "/xrpc/com.atproto.space.getRecord" -> {
                        val tier = request.url.parameters["space"].orEmpty().substringAfterLast('/')
                        if (tier == "mutuals" && request.url.parameters["collection"] == Nsid.ACTOR_PRIVATE_DETAILS) {
                            respond(
                                """{"uri":"at://$alice/${Nsid.ACTOR_PRIVATE_DETAILS}/self","cid":"bafyrecx",""" +
                                    """"value":{"details":{"weight":61500}}}""",
                                headers = json,
                            )
                        } else {
                            respond("""{"error":"RecordNotFound"}""", HttpStatusCode.BadRequest, json)
                        }
                    }

                    "/xrpc/com.atproto.space.listRecords" -> {
                        if (clubInvite && Nsid.ATGRP_INBOX in request.url.parameters["space"].orEmpty()) {
                            respond(
                                """{"records":[{"collection":"${Nsid.ATGRP_INVITE}","rkey":"live","cid":"bafyxxxx",""" +
                                    """"value":{"${'$'}type":"${Nsid.ATGRP_INVITE}","createdAt":"2026-12-01T10:00:00Z"}}]}""",
                                headers = json,
                            )
                        } else {
                            respond("""{"error":"SpaceNotFound"}""", HttpStatusCode.BadRequest, json)
                        }
                    }

                    "/$alice",
                    "/$CLUB" -> {
                        val did = request.url.encodedPath.removePrefix("/")
                        respond(
                            """{"id":"$did","alsoKnownAs":[],"verificationMethod":[],"service":[{"id":"#atproto_pds",""" +
                                """"type":"AtprotoPersonalDataServer","serviceEndpoint":"http://pds.test"}]}""",
                            headers = json,
                        )
                    }

                    "/xrpc/com.atproto.space.listWriters" -> {
                        respond(
                            """{"repos":[{"${'$'}type":"com.atproto.space.defs#repoWrite","repo":"$CLUB","repoRev":"r","spaceRev":"s"}]}"""
                                .takeIf { clubInvite } ?: """{"repos":[]}""",
                            headers = json,
                        )
                    }

                    "/xrpc/com.atproto.space.getDelegationToken" -> {
                        respond("""{"token":"delegation"}""", headers = json)
                    }

                    "/xrpc/com.atproto.space.authorizeSpaceSync" -> {
                        respond("""{"credential":"${credential()}"}""", headers = json)
                    }

                    "/xrpc/${Nsid.CLUB_GET_RACES}" -> {
                        racesAsked += request.url.parameters["actor"].orEmpty()
                        respond("""{"races":[${races.joinToString(",")}]}""", headers = json)
                    }

                    "/xrpc/${Nsid.CLUB_GET_CLUB_TRAILS}" -> {
                        clubTrailRequests += request.url.parameters["club"]
                        respond(clubTrails, headers = json)
                    }

                    "/xrpc/${Nsid.CLUB_GET_CLUB_VIEWS}" -> {
                        respond(
                            """{"clubs":[{"did":"$CLUB","handle":"lonepeak.clubs.test","displayName":"Lone Peak Riders","sports":[],""" +
                                """"kind":"club","joinPolicy":"invite","visibility":"public","memberCount":3,"access":"full"}]}""",
                            headers = json,
                        )
                    }

                    "/.well-known/did.json" -> {
                        respond(
                            """{"id":"did:web:appview.test","service":[
                               {"id":"#activitytracker_space","type":"AtprotoSpaceService","serviceEndpoint":"http://appview.test"}]}""",
                            headers = json,
                        )
                    }

                    "/xrpc/com.atproto.space.createSpace" -> {
                        respond("""{"space":"at:space/$alice/${Nsid.SPACE_ATHLETE}/interactions"}""", headers = json)
                    }

                    "/xrpc/com.atproto.space.putRecord" -> {
                        val input = AtJson.parseToJsonElement((request.body as OutgoingContent.ByteArrayContent).bytes().decodeToString())
                        val space = input.jsonObject.getValue("space").jsonPrimitive.content.substringAfterLast('/')
                        spacePuts += "$space ${input.jsonObject.getValue("collection").jsonPrimitive.content}"
                        spacePut.complete(Unit)
                        respond("""{"uri":"at://$alice/x/y","cid":"bafyrecx"}""", headers = json)
                    }

                    "/xrpc/${Nsid.FEED_GET_AUTHOR_ACTIVITIES}" -> {
                        activityRequests += request.url.parameters["actor"]
                        if (failActivities) throw IOException("Connection refused")
                        val list = served.joinToString(",") { AtJson.encodeToString(ActivityView.serializer(), it) }
                        respond("""{"activities":[$list]}""", headers = json)
                    }

                    "/xrpc/com.atproto.repo.putRecord",
                    "/xrpc/com.atproto.repo.deleteRecord" -> {
                        puts++
                        putStarted.complete(Unit)
                        putGate.await()
                        if (failPut) {
                            respond("""{"error":"InternalServerError"}""", HttpStatusCode.InternalServerError, json)
                        } else {
                            respond("""{"uri":"at://$alice/x/y","cid":"bafyrecx"}""", headers = json)
                        }
                    }

                    else -> {
                        respond("", HttpStatusCode.NotFound)
                    }
                }
            },
        ) {
            expectSuccess = false
        }

    private val navigator = FakeNavigator(ProfileScreen("did:plc:bob"))
    private lateinit var activities: ActivityRepository

    /** The signed-in athlete's week (goals/athlete-week), built from [weekViews] when a test refreshes it. */
    private lateinit var athleteWeek: AthleteWeek
    private var weekViews: List<ActivityView> = emptyList()

    /** The session's Inbox count, which a test keeps read with [countInbox]. */
    private lateinit var inboxCount: InboxCount

    /** Reads the Inbox's counts as the open session does. */
    private fun TestScope.countInbox() = backgroundScope.launch { inboxCount.run(flowOf(true)) }

    private suspend fun presenter(actor: String = "did:plc:bob"): @Composable () -> ProfileState {
        val session = signedInTestSession(http, did = alice, labelerDid = Did("did:plc:labeler"))
        val (db, _, clients) = session
        val localLikes = LocalLikes()
        val feed = FeedRepository(db, clients, localLikes, Logger)
        val zones = TestZones(db, clients)
        activities = activityRepository(db, clients, zones, feed, localLikes)
        val profiles = zones.profiles()
        val requests = FollowRequestsRepository(clients, zones.writer, Clock.System)
        val blocks = BlockRepository(clients, zones.writer, zones.outbox, feed.state, Clock.System)
        val reports = ReportRepository(clients)
        val invites = ActivityInvitesRepository(db, clients, activities, feed, Clock.System, Logger)
        val names = SegmentNames(clients, zones.writer, zones.outbox, Clock.System, feed.localPosts)
        val quotes = QuotePosts(clients, zones.writer, zones.outbox, Clock.System, feed)
        val clubSessions = testClubSessions(db)
        val clubs = testClubRepository(session, http, sessions = clubSessions)
        val clubModeration = testClubModerationRepository(session, http, sessions = clubSessions, clubs = clubs)
        val trails = testClubTrailRepository(session, http, sessions = clubSessions)
        val vouches = testVouchRepository(session, http, zones.writer, zones.outbox, sessions = clubSessions)
        if (moderatesAClub) clubSessions.save(alice, lonePeak, clubSession())
        val ownViews =
            object : ActivityViews by feed {
                override suspend fun ownViewsStartedBetween(since: Instant, until: Instant) = weekViews
            }
        inboxCount = InboxCount(requests, invites, clubs, clubModeration, InboxRepository(db, clients, zones.inboxSeen), Logger)
        athleteWeek = AthleteWeek(db, clients, ownViews, Clock.System, Logger)
        return {
            ProfilePresenter(
                ProfileScreen(actor),
                navigator,
                profiles,
                feed,
                activities,
                blocks,
                reports,
                names,
                quotes,
                clubs,
                inboxCount,
                goals = GoalRepository(clients, Clock.System, zones.goalSaves),
                routes = RouteRepository(clients, zones.writer, zones.outbox, Clock.System),
                unitsRepository = UnitsRepository(profiles, Logger, UnitSystem.Metric),
                clubTrails = trails,
                vouches = vouches,
                races = RaceOptInRepository(clients, zones.writer, Clock.System),
                clock = Clock.System,
                athleteWeek = athleteWeek,
                shareLinks = TEST_SHARE_LINKS,
                mentions = OwnTextMentions(feed, UnitsRepository(profiles, Logger, UnitSystem.Metric)),
            )
        }
    }

    /** Alice's activities, over the shared test zones. */
    private fun activityRepository(
        db: AppDatabase,
        clients: SessionClients,
        zones: TestZones,
        feed: FeedRepository,
        localLikes: LocalLikes,
    ): ActivityRepository {
        val privacy = PrivacyZones(clients, Clock.System, Logger)
        return ActivityRepository(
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
    }

    /** A post by [author] at [visibility] (feed/posts): a quote of Bob's post when [quote], else sharing his proposal. */
    private fun postBy(author: Did, visibility: String, quote: Boolean = false): PostView {
        val bobsPost = AtUri.of(Did("did:plc:bob"), Nsid.FEED_POST, "3kpost")
        return PostView(
            uri = if (quote) AtUri.of(author, Nsid.FEED_POST, "3kquote") else bobsPost,
            cid = Cid("bafypost"),
            author = ProfileViewBasic(did = author, handle = Handle("someone.test")),
            embed =
                if (quote) PostEmbedView.Quote(QuotedPost.Unavailable(bobsPost))
                else
                    PostEmbedView.Proposal(
                        proposal = StrongRef(AtUri.of(Did("did:plc:bob"), Nsid.FEED_SEGMENT_NAME_PROPOSAL, "3kpost"), Cid("bafyqxxx")),
                        name = "Wiggly Woods",
                        status = PostProposalStatus.OPEN,
                        openedAt = Instant.parse("2026-11-05T10:00:00Z"),
                        up = 0,
                        down = 0,
                    ),
            createdAt = Instant.parse("2026-11-05T10:00:00Z"),
            indexedAt = Instant.parse("2026-11-05T10:00:00Z"),
            text = "Yes",
            visibility = visibility.takeIf { it != Visibility.PUBLIC },
        )
    }

    @Test
    fun quotingAPostFromTheProfileQuotesOnceInItsTierSpace() = runTest {
        presenterTestOf(presenter()) {
            val loaded = awaitUntil { it.content.data != null }
            loaded.eventSink(ProfileEvent.Post(PostEvent.Quote(postBy(Did("did:plc:bob"), Visibility.MUTUALS))))
            val sheet = awaitUntil { it.quote.quoting != null }.quote
            assertEquals(listOf(Visibility.MUTUALS), sheet.audiences, "no wider than the quoted post")
            sheet.text.setTextAndPlaceCursorAtEnd("Yes")
            sheet.eventSink(QuoteEvent.Post)
            sheet.eventSink(QuoteEvent.Post)
            awaitUntil { it.quote.quoting == null }
            spacePut.await()
            assertEquals(listOf("mutuals ${Nsid.FEED_POST}"), spacePuts.filter { it.endsWith(Nsid.FEED_POST) })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun visibleSendsShowTheClimbingCardWhichOpensThePyramid() = runTest {
        pyramids = bobsPyramid
        presenterTestOf(presenter()) {
            val shown = awaitUntil { it.showsClimbing }
            assertEquals(1, shown.climbingFigures.size, "a hardest route, and no boulder")
            shown.eventSink(ProfileEvent.OpenClimbing)
            assertEquals(ClimbingPyramidScreen("did:plc:bob", "bob.test"), navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** A send of Bob's at Left Flank, as `getPyramid` serves it. */
    private val bobsPyramid =
        """{"pyramids":[{"kind":"routes","gradeSystem":"yds","sends":1,"hardest":"5.12a","grades":[{"grade":"5.12a","index":30,""" +
            """"routes":[{"route":{"uri":"at://did:plc:importer/${Nsid.FEED_ROUTE}/k","crag":{"uri":"at://did:plc:importer/""" +
            """${Nsid.FEED_SITE}/lf","kind":"crag","name":"Left Flank"},"name":"Kaleidoscope","style":"sport","grade":"5.12a",""" +
            """"gradeSystem":"yds"},"result":"redpoint","startedOn":"2026-11-01","activity":"at://did:plc:bob/${Nsid.FEED_ACTIVITY}/c"}]}]}]}"""

    @Test
    fun comingBackShowsTheClimbingCardAtOnce() = runTest {
        pyramids = bobsPyramid
        val profile = presenter()
        val registry = RetainedStateRegistry()
        var shown by mutableStateOf(true)
        presenterTestOf({
            withCompositionLocals(LocalRetainedStateRegistry provides registry) { if (shown) profile() else ProfileState() }
        }) {
            awaitUntil { it.showsClimbing }
            registry.saveAll()
            shown = false
            awaitUntil { it.profile == null }
            shown = true
            assertTrue(awaitItem().showsClimbing, "no empty card in between")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun noVisibleSendsShowNoClimbingCard() = runTest {
        presenterTestOf(presenter()) {
            val first = awaitUntil { it.content.data != null }
            pyramidsServed.await()
            testScheduler.runCurrent()
            val rest = cancelAndConsumeRemainingEvents().filterIsInstance<Event.Item<ProfileState>>().map { it.value }
            assertFalse((listOf(first) + rest).any { it.showsClimbing })
        }
    }

    /** One of alice's own activities, an hour long, started now. */
    private fun aliceRide() =
        ActivityView(
            uri = AtUri.of(alice, Nsid.FEED_ACTIVITY, "3kweek"),
            cid = Cid("bafy3kweek"),
            author = ProfileViewBasic(did = alice, handle = Handle("alice.test")),
            record = ActivityRecord("ride", startedAt = Clock.System.now(), elapsedTime = 3600, createdAt = Clock.System.now()),
            likeCount = 0,
            commentCount = 0,
            indexedAt = Clock.System.now(),
        )

    @Test
    fun theirOwnProfileCarriesTheAthletesWeekForTheSky() = runTest {
        weekViews = listOf(aliceRide())
        val own = presenter(actor = alice.value)
        // The session runs the week; a build here stands in for it.
        athleteWeek.refresh()
        presenterTestOf(own) {
            val loaded = awaitUntil { it.content.data != null && it.week != null }
            val week = assertNotNull(loaded.week)
            assertEquals(1, week.thisWeekTotals.activities + week.lastWeekTotals.activities)
            assertTrue(SkyWeekTexts.shows(week))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun anotherAthletesProfileNeverCarriesTheViewersWeek() = runTest {
        weekViews = listOf(aliceRide())
        val bobs = presenter()
        athleteWeek.refresh()
        presenterTestOf(bobs) {
            val loaded = awaitUntil { it.content.data != null }
            assertNull(loaded.week)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun noWeekUntilTheSessionBuildsIt() = runTest {
        presenterTestOf(presenter(actor = alice.value)) {
            assertNull(awaitUntil { it.content.data != null }.week, "unknown until the session first builds it")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun anAthleteWithNoActivitiesKeepsTheDefaultRanges() = runTest {
        weekViews = emptyList()
        val own = presenter(actor = alice.value)
        athleteWeek.refresh()
        presenterTestOf(own) {
            val week = assertNotNull(awaitUntil { it.content.data != null && it.week != null }.week)
            assertFalse(SkyWeekTexts.shows(week), "two empty weeks draw the default ranges")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun deletingTheirOwnQuoteAsksFirstThenDeletesIt() = runTest {
        presenterTestOf(presenter(actor = alice.value)) {
            val loaded = awaitUntil { it.content.data != null }
            val quote = postBy(alice, Visibility.PUBLIC, quote = true)
            loaded.eventSink(ProfileEvent.Post(PostEvent.Delete(quote)))
            val asking = awaitUntil { it.quote.confirmDelete != null }
            assertEquals(0, puts, "nothing before confirming")
            asking.quote.eventSink(QuoteEvent.ConfirmDelete(true))
            putStarted.await()
            assertEquals(1, puts)
            putGate.complete(Unit)
            awaitUntil { it.quote.confirmDelete == null }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun blockingShowsAtOnceAndWritesOnlyToTheInteractionsSpace() = runTest {
        presenterTestOf(presenter()) {
            val loaded = awaitUntil { it.profile != null && it.error == null }
            assertEquals(false, loaded.blocking)
            loaded.eventSink(ProfileEvent.ToggleBlock)
            loaded.eventSink(ProfileEvent.ToggleBlock)
            val blocked = awaitUntil { it.blocking }
            assertEquals(listOf("interactions ${Nsid.GRAPH_BLOCK}"), spacePuts, "one block, in the interactions space only")
            assertEquals(0, puts, "nothing in the repo")

            blocked.eventSink(ProfileEvent.ToggleMute)
            val muted = awaitUntil { it.muting }
            assertEquals(true, muted.blocking)
            assertEquals(listOf("interactions ${Nsid.GRAPH_BLOCK}", "interactions ${Nsid.GRAPH_MUTE}"), spacePuts)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun reportingAnAccountOffersBlockThroughTheProfilesBlock() = runTest {
        presenterTestOf(presenter()) {
            val loaded = awaitUntil { it.profile != null && it.error == null }
            assertEquals(true, loaded.reporting.available)
            loaded.reporting.eventSink(ReportingEvent.Open(ReportTarget.Account(Did("did:plc:bob")), "bob", offerBlock = !loaded.blocking))
            val open = awaitUntil { it.reporting.sheet != null }
            assertEquals(true, open.reporting.sheet?.offerBlock)
            open.reporting.eventSink(ReportingEvent.Sheet(ReportOuterEvent.Block(Did("did:plc:bob"))))
            val confirming = awaitUntil { it.reporting.confirmBlock != null }
            assertEquals(emptyList(), spacePuts, "nothing until confirmed")
            confirming.reporting.eventSink(ReportingEvent.ConfirmBlock(true))
            awaitUntil { it.blocking }
            assertEquals(listOf("interactions ${Nsid.GRAPH_BLOCK}"), spacePuts)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun reportStaysOnAProfileTheViewerBlocks() = runTest {
        bob = """{"did":"did:plc:bob","handle":"bob.test","viewer":{"blocking":"at://${alice.value}/${Nsid.GRAPH_BLOCK}/did:plc:bob"}}"""
        presenterTestOf(presenter()) {
            val loaded = awaitUntil { it.profile != null && it.error == null }
            assertEquals(true, loaded.blocking)
            assertEquals(true, loaded.reporting.available)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aBlueskyOnlyBlockOffersNoUnblock() = runTest {
        bob =
            """{"did":"did:plc:bob","handle":"bob.test",""" +
                """"viewer":{"blocking":"at://${alice.value}/${Nsid.BSKY_GRAPH_BLOCK}/3kbsky"}}"""
        presenterTestOf(presenter()) {
            val loaded = awaitUntil { it.profile != null && it.error == null }
            assertEquals(true, loaded.blocking)
            assertEquals(true, loaded.blockedOnBluesky)
            loaded.eventSink(ProfileEvent.ToggleBlock)
            loaded.eventSink(ProfileEvent.ToggleMute)
            awaitUntil { it.muting }
            assertEquals(listOf("interactions ${Nsid.GRAPH_MUTE}"), spacePuts, "a mute, but nothing tries to remove the Bluesky block")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun starredSegmentsOpenOnlyFromTheAthletesOwnProfile() = runTest {
        presenterTestOf(presenter(actor = alice.value)) {
            awaitUntil { it.profile != null && it.isSelf }.eventSink(ProfileEvent.OpenStarredSegments)
            assertEquals(StarredSegmentsScreen, navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
        presenterTestOf(presenter()) {
            awaitUntil { it.profile != null && !it.isSelf }.eventSink(ProfileEvent.OpenStarredSegments)
            navigator.expectNoGoToEvents()
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** The races `club.getRaces` lists, as JSON event views, and each actor it was asked for (clubs/organization-accounts). */
    private var races = emptyList<String>()
    private val racesAsked = java.util.concurrent.CopyOnWriteArrayList<String>()

    private fun raceJson(rkey: String, name: String, startsAt: String, endsAt: String) =
        """{"uri":"at://$CLUB/${Nsid.CALENDAR_EVENT}/$rkey","cid":"bafy$rkey","club":"$CLUB","name":"$name",""" +
            """"startsAt":"$startsAt","endsAt":"$endsAt","status":"scheduled","kind":"workout","paceGroups":[],""" +
            """"timeZone":"America/Denver","goingCount":0,"canRsvp":true,"canEdit":false,"indexedAt":"2026-05-01T00:00:00Z",""" +
            """"race":{"course":[],"windowStart":"$startsAt","windowEnd":"$endsAt","state":"upcoming","listedCount":0}}"""

    // Declaring: the page reads "Race organizer" (clubs/organization-accounts).
    @Test
    fun aRaceOrganizerOpensOnRacesListingItsRacesWhichOpenTheirPages() = runTest {
        bob =
            """{"did":"did:plc:bob","handle":"wasatchtrails.org","displayName":"Wasatch Trail Series",""" +
                """"organization":{"kind":"raceOrganizer","club":{"did":"$CLUB","handle":"wasatch.clubs.test","displayName":"Wasatch Racing"}}}"""
        races =
            listOf(
                raceJson("3krace", "Corner Canyon Classic", "2026-05-16T12:30:00Z", "2026-05-16T20:00:00Z"),
                raceJson("3krace2", "Lambert Park Hill Climb", "2026-06-13T13:00:00Z", "2026-06-13T18:00:00Z"),
            )
        presenterTestOf(presenter()) {
            val loaded = awaitUntil { it.profile != null }
            assertEquals(listOf(ProfileTab.Races, ProfileTab.Posts), loaded.tabs.map { it.tab })
            assertEquals(ProfileTab.Races, loaded.shownTab, "the page opens on Races")
            assertEquals(AppText.named("org_kind_race_organizer"), OrganizationTexts.kind(loaded.profile!!.organization!!.kind))
            val listed = awaitUntil { it.races.items.isNotEmpty() }
            assertEquals(listOf("Corner Canyon Classic", "Lambert Park Hill Climb"), listed.races.items.map { it.name })
            assertEquals(listOf("did:plc:bob"), racesAsked.distinct())
            listed.eventSink(ProfileEvent.OpenRace(listed.races.items.first().uri.value))
            assertEquals(ClubEventScreen(CLUB, "3krace"), navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }

    // Members-only club: a non-member is listed none, and Races says so.
    @Test
    fun aRaceOrganizerWithNoRacesTheViewerMaySeeSaysNoRacesYet() = runTest {
        bob = """{"did":"did:plc:bob","handle":"wasatchtrails.org","organization":{"kind":"raceOrganizer"}}"""
        presenterTestOf(presenter()) {
            val empty = awaitUntil { it.races.hasAnswer && it.races.items.isEmpty() }
            assertEquals(ProfileTab.Races, empty.shownTab)
            assertEquals(RaceTexts.none, empty.racesEmpty)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun anotherOrganizationNeverReadsRaces() = runTest {
        bob = """{"did":"did:plc:bob","handle":"utahmtb.org","organization":{"kind":"league"}}"""
        presenterTestOf(presenter()) {
            awaitUntil { it.profile != null }
            testScheduler.runCurrent()
            assertTrue(racesAsked.isEmpty(), "only a race organizer's page lists races")
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** Each `actor.getVouched` asked, by its actor (clubs/delegated-verification). */
    private val vouchedAsked = java.util.concurrent.CopyOnWriteArrayList<String>()

    @Test
    fun aLeagueOffersItsTeamsTabWhichLoadsOnlyOnceChosenAndOpensATeam() = runTest {
        bob =
            """{"did":"did:plc:bob","handle":"utahmtb.org","displayName":"Utah League","organization":{"kind":"league",""" +
                """"vouched":{"count":48,"relation":"team"}},"verifiedBy":[{"verifier":"did:plc:nica","name":"NICA",""" +
                """"createdAt":"2026-12-01T10:00:00Z","source":"vouch","relation":"member","writerIsClub":false}]}"""
        presenterTestOf(presenter()) {
            val loaded = awaitUntil { it.profile != null }
            assertEquals(listOf(ProfileTab.Updates, ProfileTab.Members, ProfileTab.Posts), loaded.tabs.map { it.tab })
            assertEquals(VouchTexts.tab(VouchedCount(count = 48, relation = VouchRelation.TEAM)), loaded.tabs[1].label)
            assertTrue(vouchedAsked.isEmpty(), "nothing loads until the tab is chosen")
            loaded.eventSink(ProfileEvent.SelectTab(ProfileTab.Members))
            val members = awaitUntil { it.members.items.isNotEmpty() }
            assertEquals(listOf("did:plc:bob"), vouchedAsked.distinct())
            val team = members.members.items.single()
            members.eventSink(ProfileEvent.OpenOrganization(team.organization.did.value, team.isClub))
            assertEquals(ClubScreen("did:plc:pcc"), navigator.awaitNextScreen())
            val vouch = members.identityMarks.verifier!!
            members.eventSink(ProfileEvent.OpenOrganization(VerificationTexts.writerOf(vouch).value, VerificationTexts.writerIsClub(vouch)))
            assertEquals(ProfileScreen("did:plc:nica"), navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun anOrganizationVouchingForNoneHasNoMembersTab() = runTest {
        bob = """{"did":"did:plc:bob","handle":"utahmtb.org","organization":{"kind":"league"}}"""
        presenterTestOf(presenter()) {
            val loaded = awaitUntil { it.profile != null }
            assertEquals(listOf(ProfileTab.Updates, ProfileTab.Posts), loaded.tabs.map { it.tab })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun anOrganizationListsItsClubsLatestUpdatesNewestFirstAndOpensThem() = runTest {
        bob =
            """{"did":"did:plc:bob","handle":"slco.gov","displayName":"Salt Lake County Parks","organization":{"kind":"landManager",""" +
                """"domain":"slco.gov","club":{"did":"$CLUB","handle":"slcoparks.test","displayName":"SLCo Parks Trails"}}}"""
        val path = "at://did:plc:importer/${Nsid.FEED_PATH}/3kpath"
        val segment = "at://did:plc:importer/${Nsid.FEED_SEGMENT}/3kseg"
        clubTrails =
            """{"trails":[""" +
                """{"uri":"at://did:plc:importer/${Nsid.FEED_PATH}/3kquiet","kind":"path","name":"Quiet Trail"},""" +
                """{"uri":"$path","kind":"path","name":"Clark's Trail","updatedAt":"2026-12-01T10:00:00Z"},""" +
                """{"uri":"$segment","kind":"segment","name":"Rush","updatedAt":"2026-12-05T10:00:00Z"}]}"""
        presenterTestOf(presenter()) {
            val state = awaitUntil { it.organizationUpdates.isNotEmpty() }
            assertEquals(listOf("Rush", "Clark's Trail"), state.organizationUpdates.map { it.name })
            assertEquals(listOf<String?>(CLUB), clubTrailRequests.distinct())
            state.eventSink(ProfileEvent.OpenTrail(state.organizationUpdates.first()))
            assertEquals(SegmentScreen(segment), navigator.awaitNextScreen())
            state.eventSink(ProfileEvent.OpenTrail(state.organizationUpdates.last()))
            assertEquals(PathScreen(path), navigator.awaitNextScreen())
            state.eventSink(ProfileEvent.OpenClub(CLUB))
            assertEquals(ClubScreen(CLUB), navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** A counted brand's page offers Posts alone, with no tab row (clubs/organization-accounts). */
    @Test
    fun aBrandOffersPostsAloneWithNoTabRow() = runTest {
        bob =
            """{"did":"did:plc:bob","handle":"trek.test","displayName":"Trek Bicycle","organization":{"kind":"brand",""" +
                """"domain":"trek.test"}}"""
        presenterTestOf(presenter()) {
            val loaded = awaitUntil { it.profile != null }
            assertEquals(listOf(ProfileTab.Posts), loaded.tabs.map { it.tab })
            assertFalse(loaded.showsTabRow)
            assertEquals(ProfileTab.Posts, loaded.shownTab)
            assertEquals(OrganizationKind.BRAND, loaded.profile?.organization?.kind)
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** The account's own brand before approval shows as it does to everyone else: an ordinary account, with an athlete's tabs. */
    @Test
    fun anOwnBrandAwaitingReviewShowsAsAnOrdinaryAccount() = runTest {
        for (review in listOf(BrandReview.WAITING_FOR_DOMAIN, BrandReview.WAITING_FOR_REVIEW, BrandReview.DECLINED)) {
            aliceProfile = """{"did":"$alice","handle":"alice.test","organization":{"kind":"brand","brandReview":"$review"}}"""
            presenterTestOf(presenter(actor = alice.value)) {
                val loaded = awaitUntil { it.profile != null && it.isSelf }
                assertNull(loaded.profile?.organization, review)
                assertEquals(listOf(ProfileTab.Activities, ProfileTab.Posts), loaded.tabs.map { it.tab })
                assertTrue(loaded.showsTabRow)
                cancelAndIgnoreRemainingEvents()
            }
        }
        aliceProfile =
            """{"did":"$alice","handle":"alice.test","organization":{"kind":"brand","brandReview":"approved","domain":"alice.test"}}"""
        presenterTestOf(presenter(actor = alice.value)) {
            val loaded = awaitUntil { it.profile != null && it.isSelf }
            assertEquals(OrganizationKind.BRAND, loaded.profile?.organization?.kind)
            assertEquals(listOf(ProfileTab.Posts), loaded.tabs.map { it.tab })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun anAthleteAsksForNoClubTrails() = runTest {
        presenterTestOf(presenter()) {
            val state = awaitUntil { it.profile != null }
            testScheduler.runCurrent()
            assertTrue(state.organizationUpdates.isEmpty())
            assertNull(state.organization)
            assertTrue(clubTrailRequests.isEmpty())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun noBlockOnTheAthletesOwnProfile() = runTest {
        presenterTestOf(presenter(actor = alice.value)) {
            val loaded = awaitUntil { it.profile != null && it.isSelf }
            loaded.eventSink(ProfileEvent.ToggleBlock)
            loaded.eventSink(ProfileEvent.ToggleMute)
            assertEquals(false, loaded.blocking)
            assertEquals(emptyList(), spacePuts)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aDoubleTapFollowsOnce() = runTest {
        putGate.complete(Unit)
        presenterTestOf(presenter()) {
            val loaded = awaitUntil { it.profile != null && it.error == null }
            // The follow is only queued, so it lands at once: a second tap in the same frame is the one to ignore.
            loaded.eventSink(ProfileEvent.ToggleFollow)
            loaded.eventSink(ProfileEvent.ToggleFollow)
            val done = awaitUntil { !it.followPending && it.profile?.viewer?.following != null }
            assertNotNull(done.profile?.viewer?.following)
            assertEquals(4L, done.profile?.followersCount)
            assertEquals(0, activities.sync(), "the queued follow is sent")
            assertEquals(1, puts)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aFollowTheServerCantTakeYetShowsAtOnceAndIsSentLater() = runTest {
        failPut = true
        putGate.complete(Unit)
        presenterTestOf(presenter()) {
            awaitUntil { it.profile != null && it.error == null }.eventSink(ProfileEvent.ToggleFollow)
            val followed = awaitUntil { it.profile?.viewer?.following != null && !it.followPending }
            assertNull(followed.error, "queued, so nothing failed")
            assertEquals(4L, followed.profile?.followersCount)

            assertEquals(1, activities.sync(), "queued until the server takes it")
            failPut = false
            assertEquals(0, activities.sync())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun likeIgnoresTapsUntilItLands() = runTest {
        presenterTestOf(presenter()) {
            val loaded = awaitUntil { it.profile != null && it.error == null }
            loaded.eventSink(ProfileEvent.Activity(ActivityListEvent.ToggleLike(bobsRide)))
            putStarted.await()
            loaded.eventSink(ProfileEvent.Activity(ActivityListEvent.ToggleLike(bobsRide)))

            putGate.complete(Unit)
            // Room emits off the test scheduler, so this waits on the real drain (bounded by runTest\'s timeout).
            activities.pendingWrites.first { it == 0 }
            assertEquals(1, puts)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aLikeOnAFollowersActivityGoesInTheInteractionsSpace() = runTest {
        putGate.complete(Unit)
        presenterTestOf(presenter()) {
            val loaded = awaitUntil { it.profile != null && it.error == null }
            loaded.eventSink(ProfileEvent.Activity(ActivityListEvent.ToggleLike(bobsRide.copy(visibility = Visibility.FOLLOWERS))))
            // "Nothing pending" is true before the like is even queued, so wait for the write itself.
            spacePut.await()
            activities.pendingWrites.first { it == 0 }
            assertEquals(0, puts, "nothing in the repo")
            assertEquals(listOf("${AthleteSpace.INTERACTIONS} ${Nsid.FEED_LIKE}"), spacePuts)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun followingAnAthleteWhoApprovesShowsRequested() = runTest {
        bob = """{"did":"did:plc:bob","handle":"bob.test","followersCount":3,"followPolicy":"approve"}"""
        putGate.complete(Unit)
        presenterTestOf(presenter()) {
            awaitUntil { it.profile != null && it.error == null }.eventSink(ProfileEvent.ToggleFollow)
            val requested = awaitUntil { it.profile?.viewer?.following != null && !it.followPending }
            assertEquals(true, requested.profile?.viewer?.followRequested)
            assertEquals(3L, requested.profile?.followersCount)

            // Tapping Requested cancels the request.
            requested.eventSink(ProfileEvent.ToggleFollow)
            val cancelled = awaitUntil { it.profile?.viewer?.following == null && !it.followPending }
            assertNull(cancelled.profile?.viewer?.followRequested)
            assertEquals(0, activities.sync(), "the queued follow and its cancel are sent")
            assertEquals(2, puts)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun ownProfileMarksWhoSeesEachDetailAndNoOneElsesReadsThem() = runTest {
        presenterTestOf(presenter(actor = alice.value)) {
            val own = awaitUntil { it.isSelf && it.ownVisibility != null }
            assertEquals(Visibility.PUBLIC, own.ownVisibility?.location)
            assertEquals(Visibility.MUTUALS, own.ownVisibility?.weight)
            cancelAndIgnoreRemainingEvents()
        }
        val reads = ownReads
        assertTrue(reads > 0)

        presenterTestOf(presenter()) {
            val other = awaitUntil { it.profile != null && !it.isSelf }
            testScheduler.runCurrent()
            assertNull(other.ownVisibility)
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(reads, ownReads, "someone else's profile never reads the viewer's own details")
    }

    /** feed/formy-adoption: the banner's Bring in opens the batch import of every shared workout not in the app yet. */
    @Test
    fun bringInAllOpensTheSharedBatch() = runTest {
        presenterTestOf(presenter(actor = alice.value)) {
            awaitUntil { it.isSelf }.eventSink(ProfileEvent.BringInAll)
            assertEquals(ImportActivityScreen(bringInAll = true), navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun ownProfileCountsTheInboxAndOpensIt() = runTest {
        val shown = presenter(actor = alice.value)
        countInbox()
        presenterTestOf(shown) {
            val loaded = awaitUntil { it.isSelf && it.inbox.followRequests == 2 }
            assertEquals(2, loaded.inbox.total, "the requests and no invites")
            assertEquals(true, loaded.showsInbox)
            assertEquals(false, loaded.inbox.more)
            loaded.eventSink(ProfileEvent.OpenInbox)
            assertEquals(InboxScreen, navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }

    private val lonePeak = Did("did:plc:lonepeak")

    /** A session as Lone Peak at its host, as signing in as the club leaves one. */
    private suspend fun clubSession() =
        OAuthSession(
            did = lonePeak,
            handle = Handle("lonepeak.clubs.test"),
            pdsUrl = "http://host.test",
            issuer = "http://host.test",
            tokenEndpoint = "http://host.test/oauth/token",
            accessToken = "club-at",
            refreshToken = "club-rt",
            expiresAt = Clock.System.now() + 1.hours,
            scope = AppScopes.CLUB_SCOPE,
            dpopKey = DpopKey.generate().serialize(),
        )

    @Test
    fun clubReportsCountInTheInboxOnTheAthletesOwnProfileOnly() = runTest {
        moderatesAClub = true
        val shown = presenter(actor = alice.value)
        countInbox()
        presenterTestOf(shown) {
            val loaded = awaitUntil { it.inbox.followRequests == 2 && it.inbox.clubReports == 2 }
            assertEquals(4, loaded.inbox.total, "the two requests and the club's two reports")
            assertEquals(true, loaded.showsInbox)
            cancelAndIgnoreRemainingEvents()
        }
        val others = presenter()
        countInbox()
        presenterTestOf(others) {
            val other = awaitUntil { it.profile != null && !it.isSelf }
            inboxCount.counts.first { it.clubReports == 2 }
            assertEquals(0, mostRecentItemOr(other).inbox.total, "never on someone else's profile")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aClubInviteCountsInTheInbox() = runTest {
        clubInvite = true
        val shown = presenter(actor = alice.value)
        countInbox()
        presenterTestOf(shown) {
            val loaded = awaitUntil { it.inbox.followRequests == 2 && it.inbox.total == 3 }
            assertEquals(1, loaded.inbox.clubInvites, "the two requests and the club's invite")
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** A space credential that is good for a minute, as the host mints one. */
    private fun credential(): String {
        val b64 = Base64.getUrlEncoder().withoutPadding()
        val now = Clock.System.now().epochSeconds
        return b64.encodeToString("""{"alg":"ES256K"}""".toByteArray()) +
            "." +
            b64.encodeToString("""{"iat":$now,"exp":${now + 60}}""".toByteArray()) +
            ".c2ln"
    }

    @Test
    fun anotherAthletesProfileHasNoRequests() = runTest {
        presenterTestOf(presenter()) {
            val other = awaitUntil { it.profile != null }
            assertEquals(InboxCounts(), other.inbox)
            assertEquals(false, other.showsInbox)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun tappingAnActivityOpensIt() = runTest {
        presenterTestOf(presenter()) {
            awaitItem().eventSink(ProfileEvent.Activity(ActivityListEvent.Open(bobsRide)))
            assertEquals(ActivityDetailScreen(bobsRide.uri.value), navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aCardsCommentCountOpensItsCommentsScreen() = runTest {
        presenterTestOf(presenter()) {
            val state = awaitItem()
            state.eventSink(ProfileEvent.Activity(ActivityListEvent.OpenComments(bobsRide)))
            assertEquals(CommentsScreen(bobsRide.uri.value), navigator.awaitNextScreen())
            val post = postBy(Did("did:plc:bob"), Visibility.PUBLIC)
            state.eventSink(ProfileEvent.Post(PostEvent.OpenComments(post)))
            assertEquals(CommentsScreen(post.uri.value), navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aFailedLoadSaysWhyAndRetryLoadsTheProfile() = runTest {
        failProfile = true
        presenterTestOf(presenter()) {
            val failed = awaitUntil { it.content.errorOrNull != null }
            assertEquals(DataError.Network, failed.content.errorOrNull)
            assertFalse(failed.content.hasLoaded)
            assertNull(failed.error, "a load failure isn't an action's")

            failProfile = false
            failed.eventSink(ProfileEvent.Retry)
            assertEquals("did:plc:bob", awaitUntil { it.profile != null }.profile?.did?.value)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aHandleLoadsItsActivitiesOnceTheHeaderNamesTheDid() = runTest {
        served = listOf(bobsRide)
        presenterTestOf(presenter(actor = "bob.test")) {
            val loaded = awaitUntil { it.activities.data.isNotEmpty() }
            assertEquals(listOf(bobsRide.uri), loaded.activities.data.map { it.uri })
            assertEquals(listOf<String?>("did:plc:bob"), activityRequests.distinct(), "asked by DID, so cached under it")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun activitiesThatFailToLoadKeepTheHeader() = runTest {
        failActivities = true
        presenterTestOf(presenter()) {
            // A DID's activities load beside the header, so either can answer first.
            val failed = awaitUntil { it.activities.errorOrNull != null && it.content.hasLoaded }
            assertEquals(DataError.Network, failed.activities.errorOrNull)
            assertNotNull(failed.profile)
            assertNull(failed.content.errorOrNull)

            failActivities = false
            served = listOf(bobsRide)
            failed.eventSink(ProfileEvent.Retry)
            assertEquals(1, awaitUntil { it.activities.data.isNotEmpty() }.activities.data.size)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun noActivitiesIsAnEmptyAnswer() = runTest {
        presenterTestOf(presenter()) {
            val loaded = awaitUntil { it.activities.hasLoaded && !it.activities.isLoading }
            assertTrue(loaded.activities.data.isEmpty())
            assertNull(loaded.activities.errorOrNull)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aFollowRequestCountThatFailsToLoadShowsNoError() = runTest {
        failRequests = true
        presenterTestOf(presenter(actor = alice.value)) {
            val loaded = awaitUntil { it.profile != null && it.activities.hasLoaded && !it.content.isLoading }
            assertEquals(0, loaded.inbox.followRequests)
            assertNull(loaded.error)
            assertNull(loaded.content.errorOrNull)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun comingBackShowsTheProfileAndActivitiesAtOnce() = runTest {
        served = listOf(bobsRide)
        val profile = presenter()
        val registry = RetainedStateRegistry()
        var shown by mutableStateOf(true)
        presenterTestOf({
            withCompositionLocals(LocalRetainedStateRegistry provides registry) {
                // A stand-in for the activity it opened while it's on the back stack.
                if (shown) profile() else ProfileState()
            }
        }) {
            awaitUntil { it.profile != null && it.activities.data.isNotEmpty() && !it.content.isLoading && !it.activities.isLoading }
            registry.saveAll()
            shown = false
            awaitUntil { it.profile == null }
            failProfile = true
            failActivities = true
            shown = true
            val back = awaitItem()
            assertNotNull(back.profile, "no loading state in between")
            assertEquals(1, back.activities.data.size)
            val failed = awaitUntil { it.content.errorOrNull != null && it.activities.errorOrNull != null }
            assertNotNull(failed.profile)
            assertEquals(1, failed.activities.data.size)
            cancelAndIgnoreRemainingEvents()
        }
    }

    private val bobsRide =
        ActivityView(
            uri = AtUri.of(Did("did:plc:bob"), Nsid.FEED_ACTIVITY, "3kride"),
            cid = Cid("bafy3kride"),
            author = ProfileViewBasic(did = Did("did:plc:bob"), handle = Handle("bob.test")),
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

    private companion object {
        const val CLUB = "did:plc:lonepeak"
    }
}
