package io.github.solcott.activitytracker.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withCompositionLocals
import app.cash.turbine.Event
import co.touchlab.kermit.Logger
import com.slack.circuit.retained.LocalRetainedStateRegistry
import com.slack.circuit.retained.RetainedStateRegistry
import com.slack.circuit.subcircuit.test.test
import com.slack.circuit.test.FakeNavigator
import io.github.solcott.activitytracker.app.calendar.WeekStrip
import io.github.solcott.activitytracker.app.club.AppealState
import io.github.solcott.activitytracker.app.club.ClubAction
import io.github.solcott.activitytracker.app.club.ClubDiscoverEvent
import io.github.solcott.activitytracker.app.club.ClubDiscoverOuterEvent
import io.github.solcott.activitytracker.app.club.ClubDiscoverPresenter
import io.github.solcott.activitytracker.app.club.ClubDiscoverSubScreen
import io.github.solcott.activitytracker.app.club.ClubDiscussionTexts
import io.github.solcott.activitytracker.app.club.ClubEvent
import io.github.solcott.activitytracker.app.club.ClubEventConfirm
import io.github.solcott.activitytracker.app.club.ClubEventEditEvent
import io.github.solcott.activitytracker.app.club.ClubEventEditPresenter
import io.github.solcott.activitytracker.app.club.ClubEventEditScreen
import io.github.solcott.activitytracker.app.club.ClubEventEditState
import io.github.solcott.activitytracker.app.club.ClubEventEvent
import io.github.solcott.activitytracker.app.club.ClubEventPresenter
import io.github.solcott.activitytracker.app.club.ClubEventScreen
import io.github.solcott.activitytracker.app.club.ClubEventTexts
import io.github.solcott.activitytracker.app.club.ClubInviteAction
import io.github.solcott.activitytracker.app.club.ClubInvitePeopleEvent
import io.github.solcott.activitytracker.app.club.ClubInvitePeoplePresenter
import io.github.solcott.activitytracker.app.club.ClubInvitePeopleScreen
import io.github.solcott.activitytracker.app.club.ClubModerationNotices
import io.github.solcott.activitytracker.app.club.ClubModerationTexts
import io.github.solcott.activitytracker.app.club.ClubPageTexts
import io.github.solcott.activitytracker.app.club.ClubPresenter
import io.github.solcott.activitytracker.app.club.ClubReviewEvent
import io.github.solcott.activitytracker.app.club.ClubReviewPresenter
import io.github.solcott.activitytracker.app.club.ClubReviewScreen
import io.github.solcott.activitytracker.app.club.ClubScreen
import io.github.solcott.activitytracker.app.club.ClubSearchEvent
import io.github.solcott.activitytracker.app.club.ClubSearchPresenter
import io.github.solcott.activitytracker.app.club.ClubSearchScreen
import io.github.solcott.activitytracker.app.club.ClubSearchTexts
import io.github.solcott.activitytracker.app.club.ClubSettingsArea
import io.github.solcott.activitytracker.app.club.ClubSettingsEvent
import io.github.solcott.activitytracker.app.club.ClubSettingsPart
import io.github.solcott.activitytracker.app.club.ClubSettingsPresenter
import io.github.solcott.activitytracker.app.club.ClubSettingsScreen
import io.github.solcott.activitytracker.app.club.ClubSettingsTexts
import io.github.solcott.activitytracker.app.club.ClubState
import io.github.solcott.activitytracker.app.club.ClubTab
import io.github.solcott.activitytracker.app.club.ClubThreadDraftEvent
import io.github.solcott.activitytracker.app.club.ClubThreadEmbedChoice
import io.github.solcott.activitytracker.app.club.ClubThreadEmbedSources
import io.github.solcott.activitytracker.app.club.ClubThreadEvent
import io.github.solcott.activitytracker.app.club.ClubThreadMenuItem
import io.github.solcott.activitytracker.app.club.ClubThreadPresenter
import io.github.solcott.activitytracker.app.club.ClubThreadScreen
import io.github.solcott.activitytracker.app.club.ClubThreadShown
import io.github.solcott.activitytracker.app.club.ClubsHomeEvent
import io.github.solcott.activitytracker.app.club.ClubsHomePresenter
import io.github.solcott.activitytracker.app.club.ClubsHomeScreen
import io.github.solcott.activitytracker.app.club.ClubsView
import io.github.solcott.activitytracker.app.club.CourseGrantTexts
import io.github.solcott.activitytracker.app.club.CreateClubEvent
import io.github.solcott.activitytracker.app.club.CreateClubPresenter
import io.github.solcott.activitytracker.app.club.CreateClubScreen
import io.github.solcott.activitytracker.app.club.CreateClubState
import io.github.solcott.activitytracker.app.club.CreateClubTexts
import io.github.solcott.activitytracker.app.club.EditClubProfilePresenter
import io.github.solcott.activitytracker.app.club.EditClubProfileScreen
import io.github.solcott.activitytracker.app.club.HomeMode
import io.github.solcott.activitytracker.app.club.MAX_MEMBER_WAITS
import io.github.solcott.activitytracker.app.club.PlaceSearchEvent
import io.github.solcott.activitytracker.app.club.RaceBoardEvent
import io.github.solcott.activitytracker.app.club.RaceBoardPresenter
import io.github.solcott.activitytracker.app.club.RaceBoardScreen
import io.github.solcott.activitytracker.app.club.RaceTexts
import io.github.solcott.activitytracker.app.club.ReviewAppeal
import io.github.solcott.activitytracker.app.club.ReviewConfirm
import io.github.solcott.activitytracker.app.club.ReviewDetails
import io.github.solcott.activitytracker.app.club.ReviewOutcome
import io.github.solcott.activitytracker.app.club.ReviewReason
import io.github.solcott.activitytracker.app.club.ReviewSubject
import io.github.solcott.activitytracker.app.club.ReviewSubjectKind
import io.github.solcott.activitytracker.app.club.StewardshipApplicationEvent
import io.github.solcott.activitytracker.app.club.StewardshipApplicationPresenter
import io.github.solcott.activitytracker.app.club.StewardshipApplicationScreen
import io.github.solcott.activitytracker.app.club.TrailStatusEvent
import io.github.solcott.activitytracker.app.detail.ActivityDetailScreen
import io.github.solcott.activitytracker.app.edit.PhotoDescriptionsEvent
import io.github.solcott.activitytracker.app.edit.PickedPhoto
import io.github.solcott.activitytracker.app.inbox.InboxScreen
import io.github.solcott.activitytracker.app.interactions.CommentEvent
import io.github.solcott.activitytracker.app.mentions.MentionEvent
import io.github.solcott.activitytracker.app.mentions.MentionText
import io.github.solcott.activitytracker.app.mentions.MentionTexts
import io.github.solcott.activitytracker.app.profile.ProfileScreen
import io.github.solcott.activitytracker.app.segment.BoardFilterEvent
import io.github.solcott.activitytracker.app.segment.SegmentScreen
import io.github.solcott.activitytracker.app.settings.VerifiedOrganizationsScreen
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.ErrorTexts
import io.github.solcott.activitytracker.app.text.VouchTexts
import io.github.solcott.activitytracker.atproto.AtprotoConfig
import io.github.solcott.activitytracker.atproto.OAuthClientConfig
import io.github.solcott.activitytracker.atproto.crypto.DpopKey
import io.github.solcott.activitytracker.atproto.identity.IdentityResolver
import io.github.solcott.activitytracker.atproto.oauth.OAuthClient
import io.github.solcott.activitytracker.atproto.oauth.OAuthSession
import io.github.solcott.activitytracker.data.activity.ActivityPlaces
import io.github.solcott.activitytracker.data.activity.ActivityRepository
import io.github.solcott.activitytracker.data.activity.CommentDeletes
import io.github.solcott.activitytracker.data.activity.PhotoReminderSetting
import io.github.solcott.activitytracker.data.activity.PrivacyZones
import io.github.solcott.activitytracker.data.activity.testFormy
import io.github.solcott.activitytracker.data.appLoopback
import io.github.solcott.activitytracker.data.auth.AuthBrowser
import io.github.solcott.activitytracker.data.auth.AuthRepository
import io.github.solcott.activitytracker.data.auth.KnownAccounts
import io.github.solcott.activitytracker.data.auth.testAccountCleanups
import io.github.solcott.activitytracker.data.clubs.ClubDiscussionRepository
import io.github.solcott.activitytracker.data.clubs.ClubEventRepository
import io.github.solcott.activitytracker.data.clubs.ClubListingAsks
import io.github.solcott.activitytracker.data.clubs.ClubModerationRepository
import io.github.solcott.activitytracker.data.clubs.ClubPrefsRepository
import io.github.solcott.activitytracker.data.clubs.ClubRepository
import io.github.solcott.activitytracker.data.clubs.ClubSignIn
import io.github.solcott.activitytracker.data.clubs.ClubStatsRepository
import io.github.solcott.activitytracker.data.clubs.ClubTrailRepository
import io.github.solcott.activitytracker.data.clubs.GroupSessions
import io.github.solcott.activitytracker.data.clubs.RaceOptInRepository
import io.github.solcott.activitytracker.data.clubs.ReviewAnswer
import io.github.solcott.activitytracker.data.clubs.RsvpAnswer
import io.github.solcott.activitytracker.data.clubs.SentClubInvite
import io.github.solcott.activitytracker.data.clubs.VouchRepository
import io.github.solcott.activitytracker.data.clubs.testClubGoalRepository
import io.github.solcott.activitytracker.data.clubs.testClubSessions
import io.github.solcott.activitytracker.data.clubs.testClubSignIns
import io.github.solcott.activitytracker.data.clubs.testVouchRepository
import io.github.solcott.activitytracker.data.db.AppDatabase
import io.github.solcott.activitytracker.data.db.KeyValueEntity
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.signedInTestSession
import io.github.solcott.activitytracker.data.export.testDataExports
import io.github.solcott.activitytracker.data.feed.FeedRepository
import io.github.solcott.activitytracker.data.feed.fakeGetComments
import io.github.solcott.activitytracker.data.feedstate.LocalLikes
import io.github.solcott.activitytracker.data.goals.ClubGoalRepository
import io.github.solcott.activitytracker.data.goals.GoalRepository
import io.github.solcott.activitytracker.data.importsave.testImportSaves
import io.github.solcott.activitytracker.data.moderation.ReportRepository
import io.github.solcott.activitytracker.data.profile.AthleteSearchRepository
import io.github.solcott.activitytracker.data.profile.BlockRepository
import io.github.solcott.activitytracker.data.profile.ProfileRepository
import io.github.solcott.activitytracker.data.segmentStarRkey
import io.github.solcott.activitytracker.data.segments.SegmentRepository
import io.github.solcott.activitytracker.data.segments.SegmentStars
import io.github.solcott.activitytracker.data.sites.SiteRepository
import io.github.solcott.activitytracker.data.sport.RecentActivityTypes
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.AppScopes
import io.github.solcott.activitytracker.lexicon.app.CLUB_LABEL_REASON_KEY
import io.github.solcott.activitytracker.lexicon.app.CheckName
import io.github.solcott.activitytracker.lexicon.app.ClubAccess
import io.github.solcott.activitytracker.lexicon.app.ClubArea
import io.github.solcott.activitytracker.lexicon.app.ClubEventDetailsRecord
import io.github.solcott.activitytracker.lexicon.app.ClubEventKind
import io.github.solcott.activitytracker.lexicon.app.ClubEventView
import io.github.solcott.activitytracker.lexicon.app.ClubGoalView
import io.github.solcott.activitytracker.lexicon.app.ClubGoalViewerState
import io.github.solcott.activitytracker.lexicon.app.ClubKind
import io.github.solcott.activitytracker.lexicon.app.ClubMemberListVisibility
import io.github.solcott.activitytracker.lexicon.app.ClubMemberView
import io.github.solcott.activitytracker.lexicon.app.ClubRankBy
import io.github.solcott.activitytracker.lexicon.app.ClubRole
import io.github.solcott.activitytracker.lexicon.app.ClubRuleView
import io.github.solcott.activitytracker.lexicon.app.ClubStatsPeriod
import io.github.solcott.activitytracker.lexicon.app.ClubStewardshipState
import io.github.solcott.activitytracker.lexicon.app.ClubStewardshipView
import io.github.solcott.activitytracker.lexicon.app.ClubThreadEmbed
import io.github.solcott.activitytracker.lexicon.app.ClubThreadRecord
import io.github.solcott.activitytracker.lexicon.app.ClubThreadView
import io.github.solcott.activitytracker.lexicon.app.ClubTrailKind
import io.github.solcott.activitytracker.lexicon.app.ClubTrailRace
import io.github.solcott.activitytracker.lexicon.app.ClubTrailView
import io.github.solcott.activitytracker.lexicon.app.ClubView
import io.github.solcott.activitytracker.lexicon.app.ClubViewBasic
import io.github.solcott.activitytracker.lexicon.app.ClubViewerState
import io.github.solcott.activitytracker.lexicon.app.ClubVisibility
import io.github.solcott.activitytracker.lexicon.app.CommentView
import io.github.solcott.activitytracker.lexicon.app.CourseCrossing
import io.github.solcott.activitytracker.lexicon.app.CourseCrossingSegment
import io.github.solcott.activitytracker.lexicon.app.FacetFeature
import io.github.solcott.activitytracker.lexicon.app.GetAuthorActivities
import io.github.solcott.activitytracker.lexicon.app.GetAuthorActivitiesByStart
import io.github.solcott.activitytracker.lexicon.app.GetClub
import io.github.solcott.activitytracker.lexicon.app.GetClubFeed
import io.github.solcott.activitytracker.lexicon.app.GetClubGoals
import io.github.solcott.activitytracker.lexicon.app.GetClubLeaderboard
import io.github.solcott.activitytracker.lexicon.app.GetClubStats
import io.github.solcott.activitytracker.lexicon.app.GetClubTrails
import io.github.solcott.activitytracker.lexicon.app.GetClubViews
import io.github.solcott.activitytracker.lexicon.app.GetClubs
import io.github.solcott.activitytracker.lexicon.app.GetComments
import io.github.solcott.activitytracker.lexicon.app.GetCourseCrossings
import io.github.solcott.activitytracker.lexicon.app.GetEvent
import io.github.solcott.activitytracker.lexicon.app.GetEvents
import io.github.solcott.activitytracker.lexicon.app.GetInboxes
import io.github.solcott.activitytracker.lexicon.app.GetMembers
import io.github.solcott.activitytracker.lexicon.app.GetOwnVouches
import io.github.solcott.activitytracker.lexicon.app.GetRaceBoard
import io.github.solcott.activitytracker.lexicon.app.GetThread
import io.github.solcott.activitytracker.lexicon.app.GetThreads
import io.github.solcott.activitytracker.lexicon.app.GetUpcomingEvents
import io.github.solcott.activitytracker.lexicon.app.GetVouched
import io.github.solcott.activitytracker.lexicon.app.LabelView
import io.github.solcott.activitytracker.lexicon.app.LeaderboardAgeGroup
import io.github.solcott.activitytracker.lexicon.app.LeaderboardScope
import io.github.solcott.activitytracker.lexicon.app.OrganizationKind
import io.github.solcott.activitytracker.lexicon.app.OrganizationView
import io.github.solcott.activitytracker.lexicon.app.PaceGroupView
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.RaceEntry
import io.github.solcott.activitytracker.lexicon.app.RaceFinish
import io.github.solcott.activitytracker.lexicon.app.RaceSegmentView
import io.github.solcott.activitytracker.lexicon.app.RaceState
import io.github.solcott.activitytracker.lexicon.app.RaceView
import io.github.solcott.activitytracker.lexicon.app.RaceViewerState
import io.github.solcott.activitytracker.lexicon.app.SearchActors
import io.github.solcott.activitytracker.lexicon.app.SearchClubs
import io.github.solcott.activitytracker.lexicon.app.SearchPlaces
import io.github.solcott.activitytracker.lexicon.app.SearchSegmentNames
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteViewBasic
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.UpcomingClubEvent
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.VouchRelation
import io.github.solcott.activitytracker.lexicon.app.VouchScope
import io.github.solcott.activitytracker.lexicon.app.VouchedCount
import io.github.solcott.activitytracker.lexicon.app.rkey
import io.github.solcott.activitytracker.lexicon.atgrp.CheckAddress
import io.github.solcott.activitytracker.lexicon.atgrp.ListJoinRequests
import io.github.solcott.activitytracker.lexicon.atgrp.ListSpaceRecords
import io.github.solcott.activitytracker.lexicon.atgrp.ModEventView
import io.github.solcott.activitytracker.lexicon.atgrp.ModReasonType
import io.github.solcott.activitytracker.lexicon.atgrp.QuerySelfHistory
import io.github.solcott.activitytracker.lexicon.atgrp.QuerySubjectHistory
import io.github.solcott.activitytracker.lexicon.atgrp.QuerySubjects
import io.github.solcott.activitytracker.lexicon.atgrp.SubmitAppeal
import io.github.solcott.activitytracker.lexicon.atgrp.SubmitReport
import io.github.solcott.activitytracker.lexicon.atgrp.UpdateSubject
import io.github.solcott.activitytracker.lexicon.atproto.LabelValue
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import io.github.solcott.activitytracker.lexicon.community.CalendarEventRecord
import io.github.solcott.activitytracker.lexicon.community.CalendarEventStatus
import io.github.solcott.activitytracker.lexicon.community.CalendarRsvpStatus
import io.github.solcott.activitytracker.lexicon.community.MAX_NAME_GRAPHEMES
import io.github.solcott.activitytracker.location.ActivityRecorder
import io.github.solcott.activitytracker.location.FakeLocationTracker
import io.github.solcott.activitytracker.textfield.setTextAndPlaceCursorAtEnd
import io.github.solcott.dataresult.DataError
import io.github.solcott.uistate.LoadStatus
import io.github.solcott.uistate.errorOrNull
import io.github.solcott.uistate.hasAnswer
import io.github.solcott.uistate.hasLoaded
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.http.headersOf
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.todayIn
import kotlinx.io.IOException
import kotlinx.io.bytestring.ByteString
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** The Clubs tab and a club's page, loaded from the AppView (clubs/club-page). */
@Suppress("LargeClass") // One test per part of the Clubs tab and a club's page, over the same fake PDS and AppView.
class ClubPresenterTest {
    private var failing = false

    /** Whether the club's host fails every call but `describeServer`. */
    private var failingHost = false

    /** Whether the athlete search fails. */
    private var failingSearch = false

    /** Whether the athlete is in no club, so the Clubs tab opens on Discover. */
    private var noClubs = false

    /** What `getClubViews` serves. */
    private var clubViews = emptyList<ClubViewBasic>()

    /** Whether the AppView has a geocoder; without one `searchPlaces` answers `PlaceSearchUnavailable`. */
    private var geocoder = true

    /** The club `getClub` serves. */
    private var club = fakeClubView()

    /**
     * After how many reads of the club the AppView counts the viewer as its member, refusing its feed until then; null serves [club] as is.
     */
    private var countedAfter: Int? = null

    /** Whether the viewer's confirmation of a club fails to be written. */
    private var failingConfirmation = false

    /** The confirmations of a club written. */
    private val confirmations = java.util.concurrent.atomic.AtomicInteger()
    private val clubReads = java.util.concurrent.atomic.AtomicInteger()

    /** Each `actor.getVouched` asked, by actor, and the scope `actor.getOwnVouches` answers (clubs/delegated-verification). */
    private val vouchedAsked = java.util.concurrent.CopyOnWriteArrayList<String>()
    private var vouchScope: VouchScope? = null

    /** Whether the club's domain points at it yet, as the host's `checkGroupHandle` and `updateGroupHandle` find. */
    private var domainPoints = false

    /** What `getCourseCrossings` serves, and the courses it was asked for (segments/trail-updates). */
    private var courseCrossings = emptyList<CourseCrossing>()
    private val crossingsAsked = CopyOnWriteArrayList<String>()

    /** What `getClubTrails` serves (clubs/trail-stewards). */
    private var clubTrails = emptyList<ClubTrailView>()

    /** Every trail update written as the club, as the `space.putRecord` body. */
    private val trailPuts = CopyOnWriteArrayList<String>()

    /** What the club's host answers a join: `pending` or `admitted`. */
    private var joinAnswer = "pending"

    /** Calls reaching the club's host, by method. */
    private val hostCalls = CopyOnWriteArrayList<String>()

    /** Full handles the host's `checkAddress` says another account has. */
    private val takenHandles = mutableSetOf<String>()

    /** Whether the host's `provisionGroup` refuses the handle as taken (another club took it after the check). */
    private var provisionTaken = false

    /** Whether the host's `provisionGroup` refuses an athlete it hasn't admitted (group-host 0.10's founders). */
    private var provisionClosed = false

    /** Whether the AppView fails `getClub`. */
    private var failingClub = false

    /** Whether `club.getMembers`, the host's join requests, the race board and the club's goals fail. */
    private var failingMembers = false
    private var failingJoinRequests = false
    private var failingRaceBoard = false
    private var failingGoals = false

    /** The club's about as its host holds it; its read fails while null. */
    private var heldAboutName: String? = null

    /** Whether the AppView fails `getClubStats`. */
    private var failingStats = false

    /** Each `actor.checkName` asked, as its `name` and `subject` (empty for none); a name containing "Specialized" is reserved. */
    private val nameChecks = CopyOnWriteArrayList<Pair<String, String>>()
    /** What `getComments` lists on any thread; unanswered while empty. */
    private var threadComments = emptyList<CommentView>()

    private val http =
        HttpClient(
            MockEngine { request ->
                val path = request.url.encodedPath
                if (request.url.host == "appview.test") queries += "$path?${request.url.encodedQuery}"
                if ("sports=run" in request.url.encodedQuery) searchedRun.complete(Unit)
                when {
                    path.endsWith(CheckName.NSID) -> {
                        val name = request.url.parameters["name"].orEmpty()
                        nameChecks += name to request.url.parameters["subject"].orEmpty()
                        val reserved = "Specialized".takeIf { name.contains(it, ignoreCase = true) }
                        respond(
                            AtJson.encodeToString(
                                CheckName.Output.serializer(),
                                CheckName.Output(reserved = reserved != null, name = reserved),
                            ),
                            HttpStatusCode.OK,
                            json,
                        )
                    }
                    failingHost && request.url.host == "host.test" && !path.endsWith("describeServer") ->
                        respond("""{"error":"InternalServerError"}""", HttpStatusCode.InternalServerError, json)
                    path.endsWith(GetClubViews.method.nsid) ->
                        respond(
                            AtJson.encodeToString(GetClubViews.Output.serializer(), GetClubViews.Output(clubViews)),
                            HttpStatusCode.OK,
                            json,
                        )
                    path.endsWith("com.atproto.space.getDelegationToken") &&
                        unreachableSpace?.let { it in request.url.encodedQuery } == true -> throw IOException("offline")
                    path.endsWith("com.atproto.space.getDelegationToken") &&
                        !discussionSpace &&
                        "clubDiscussion" in request.url.encodedQuery ->
                        respond("""{"error":"SpaceNotFound"}""", HttpStatusCode.BadRequest, json)
                    path.endsWith("com.atproto.space.getDelegationToken") &&
                        !eventsSpace &&
                        Nsid.SPACE_CLUB_EVENTS in request.url.encodedQuery ->
                        respond("""{"error":"SpaceNotFound"}""", HttpStatusCode.BadRequest, json)
                    failingMembers && path.endsWith(GetMembers.method.nsid) ->
                        respond("""{"error":"InternalServerError"}""", HttpStatusCode.InternalServerError, json)
                    failingJoinRequests && path.endsWith(ListJoinRequests.method.nsid) ->
                        respond("""{"error":"InternalServerError"}""", HttpStatusCode.InternalServerError, json)
                    heldAboutName != null && request.url.host == "host.test" && path.endsWith(ListSpaceRecords.method.nsid) -> {
                        val about =
                            """{"uri":"at:space/did:plc:lonepeak/org.atgrp.meta/self/did:plc:lonepeak/org.atgrp.about/self",""" +
                                """"repo":"did:plc:lonepeak","value":{"displayName":"$heldAboutName"}}"""
                        val records = about.takeIf { request.url.parameters["collection"] == Nsid.ATGRP_ABOUT }.orEmpty()
                        respond("""{"records":[$records]}""", HttpStatusCode.OK, json)
                    }
                    failingRaceBoard && path.endsWith(GetRaceBoard.method.nsid) ->
                        respond("""{"error":"InternalServerError"}""", HttpStatusCode.InternalServerError, json)
                    failingGoals && path.endsWith(Nsid.CLUB_GET_CLUB_GOALS) ->
                        respond("""{"error":"InternalServerError"}""", HttpStatusCode.InternalServerError, json)
                    path.endsWith(GetRaceBoard.method.nsid) -> {
                        raceBoardAsked += request.url.encodedQuery
                        respond(AtJson.encodeToString(GetRaceBoard.Output.serializer(), raceBoard), HttpStatusCode.OK, json)
                    }
                    path.endsWith(SearchSegmentNames.method.nsid) && failingSearch ->
                        respond("""{"error":"InternalServerError"}""", HttpStatusCode.InternalServerError, json)
                    path.endsWith(SearchSegmentNames.method.nsid) -> {
                        searchGate?.await()
                        val found =
                            courseSegments.joinToString(",") { (rkey, name) ->
                                """{"uri":"${segmentUri(rkey)}","cid":"bafy$rkey",$carolJson,""" +
                                    """"record":{"name":"$name","sport":"${if (rkey.startsWith("run")) "run" else "ride"}",""" +
                                    """"line":"_p~iF","source":"athlete","license":"CC0-1.0","createdAt":"2026-10-01T00:00:00Z"},""" +
                                    """"distanceMeters":1000}"""
                            }
                        respond("""{"segments":[$found]}""", HttpStatusCode.OK, json)
                    }
                    path.endsWith(GetEvent.method.nsid) && failingEvent ->
                        respond("""{"error":"InternalServerError"}""", HttpStatusCode.InternalServerError, json)
                    path.endsWith(GetEvent.method.nsid) ->
                        upcomingEvents
                            .firstOrNull { it.uri.value == request.url.parameters["uri"] }
                            ?.let {
                                respond(
                                    AtJson.encodeToString(
                                        GetEvent.Output.serializer(),
                                        GetEvent.Output(it, club = fakeClub().copy(viewer = club.basic.viewer), attendees = emptyList()),
                                    ),
                                    HttpStatusCode.OK,
                                    json,
                                )
                            } ?: respond("""{"error":"NotFound"}""", HttpStatusCode.BadRequest, json)
                    path.endsWith(GetUpcomingEvents.method.nsid) -> {
                        askedUpcoming.complete(Unit)
                        respond(
                            AtJson.encodeToString(
                                GetUpcomingEvents.Output.serializer(),
                                GetUpcomingEvents.Output(upcomingEvents.map { UpcomingClubEvent(it, club = fakeClub()) }),
                            ),
                            HttpStatusCode.OK,
                            json,
                        )
                    }
                    path.endsWith(GetEvents.method.nsid) && failingEvents ->
                        respond("""{"error":"InternalServerError"}""", HttpStatusCode.InternalServerError, json)
                    path.endsWith(GetEvents.method.nsid) -> {
                        val shown = if (request.url.parameters["when"] == "past") pastEvents else upcomingEvents
                        respond(AtJson.encodeToString(GetEvents.Output.serializer(), GetEvents.Output(shown)), HttpStatusCode.OK, json)
                    }
                    path.endsWith(GetThread.method.nsid) ->
                        threads
                            .firstOrNull { it.uri.value == request.url.parameters["uri"] }
                            ?.let {
                                respond(AtJson.encodeToString(GetThread.Output.serializer(), GetThread.Output(it)), HttpStatusCode.OK, json)
                            } ?: respond("""{"error":"NotFound"}""", HttpStatusCode.BadRequest, json)
                    path.endsWith(Nsid.FEED_GET_MENTION_SUGGESTIONS) -> respond(mentions.answer(request), HttpStatusCode.OK, json)
                    path.endsWith(GetThreads.method.nsid) ->
                        respond(AtJson.encodeToString(GetThreads.Output.serializer(), GetThreads.Output(threads)), HttpStatusCode.OK, json)
                    // Where the athlete goes, for Near me: where their latest mapped activity started.
                    path.endsWith(GetAuthorActivities.method.nsid) ->
                        respond(
                            AtJson.encodeToString(GetAuthorActivities.Output.serializer(), GetAuthorActivities.Output(ownActivities)),
                            HttpStatusCode.OK,
                            json,
                        )
                    // What New thread offers to share: the athlete's recent activities, starred segments and their dives' sites.
                    path.endsWith(Nsid.FEED_GET_AUTHOR_ACTIVITIES_BY_START) ->
                        respond(
                            AtJson.encodeToString(
                                GetAuthorActivitiesByStart.Output.serializer(),
                                GetAuthorActivitiesByStart.Output(ownActivities),
                            ),
                            HttpStatusCode.OK,
                            json,
                        )
                    path.endsWith("com.atproto.space.listRecords") && request.url.parameters["collection"] == Nsid.FEED_SEGMENT_STAR -> {
                        val records =
                            starred.keys.map { rkey ->
                                val segment = segmentUri(rkey)
                                """{"collection":"${Nsid.FEED_SEGMENT_STAR}","rkey":"${segmentStarRkey(segment)}","cid":"bafystar",""" +
                                    """"value":{"subject":{"uri":"$segment","cid":"bafy$rkey"},"createdAt":"2026-10-01T00:00:00Z"}}"""
                            }
                        respond("""{"records":[${records.joinToString(",")}]}""", HttpStatusCode.OK, json)
                    }
                    path.endsWith(Nsid.FEED_GET_SEGMENT) -> {
                        val rkey = AtUri(request.url.parameters["uri"]!!).rkey!!
                        starred[rkey]?.let { name ->
                            respond(
                                """{"segment":{"uri":"${segmentUri(rkey)}","cid":"bafy$rkey",$carolJson,""" +
                                    """"record":{"name":"$name","sport":"ride","line":"_p~iF","source":"athlete","license":"CC0-1.0",""" +
                                    """"createdAt":"2026-10-01T00:00:00Z"},"distanceMeters":1000}}""",
                                HttpStatusCode.OK,
                                json,
                            )
                        } ?: respond("""{"error":"NotFound"}""", HttpStatusCode.BadRequest, json)
                    }
                    path.endsWith(Nsid.FEED_GET_SITE) -> {
                        val rkey = AtUri(request.url.parameters["uri"]!!).rkey!!
                        sites[rkey]?.let { name ->
                            respond(
                                """{"site":{"uri":"${siteUri(rkey)}","cid":"bafy$rkey",$carolJson,""" +
                                    """"kind":"dive",""" +
                                    """"record":{"kind":"dive","name":"$name","lat":274920000,"lng":343850000,"radius":50,""" +
                                    """"source":"athlete",""" +
                                    """"license":"CC0-1.0","createdAt":"2026-10-01T00:00:00Z"}}}""",
                                HttpStatusCode.OK,
                                json,
                            )
                        } ?: respond("""{"error":"NotFound"}""", HttpStatusCode.BadRequest, json)
                    }
                    // A space credential, for reading the athlete's own inbox and checking an invitee's exists.
                    path.endsWith("com.atproto.space.getDelegationToken") -> respond("""{"token":"delegation"}""", HttpStatusCode.OK, json)
                    path.endsWith("com.atproto.space.authorizeSpaceSync") ->
                        respond("""{"credential":"${credential()}"}""", HttpStatusCode.OK, json)
                    path.endsWith("com.atproto.space.listWriters") -> respond("""{"repos":[]}""", HttpStatusCode.OK, json)
                    failing -> respond("""{"error":"InternalServerError"}""", HttpStatusCode.InternalServerError, json)
                    path.endsWith(GetComments.NSID) && threadComments.isNotEmpty() -> {
                        val asked = request.url.parameters
                        val page =
                            fakeGetComments(
                                AtUri(asked["uri"]!!),
                                threadComments,
                                asked.getAll("uris"),
                                asked["root"],
                                asked["cursor"],
                                asked["limit"]?.toInt(),
                            )
                        respond(AtJson.encodeToString(GetComments.Output.serializer(), page), HttpStatusCode.OK, json)
                    }
                    path.endsWith(GetClubs.method.nsid) ->
                        respond(
                            AtJson.encodeToString(
                                GetClubs.Output.serializer(),
                                GetClubs.Output(if (noClubs) emptyList() else listOf(fakeClub())),
                            ),
                            HttpStatusCode.OK,
                            json,
                        )
                    path.endsWith(GetVouched.NSID) -> {
                        vouchedAsked += request.url.parameters["actor"].orEmpty()
                        respond(
                            """{"organizations":[{"organization":{"did":"did:plc:pcc","handle":"pcmtb.org","kind":"team"},""" +
                                """"relation":"team","isClub":true}]}""",
                            HttpStatusCode.OK,
                            json,
                        )
                    }
                    path.endsWith(GetOwnVouches.NSID) ->
                        respond(
                            AtJson.encodeToString(GetOwnVouches.Output.serializer(), GetOwnVouches.Output(emptyList(), scope = vouchScope)),
                            HttpStatusCode.OK,
                            json,
                        )
                    path.endsWith(GetClub.method.nsid) && request.url.parameters["club"] == UNKNOWN_CLUB ->
                        respond("""{"error":"${GetClub.CLUB_NOT_FOUND}"}""", HttpStatusCode.BadRequest, json)
                    path.endsWith(GetClub.method.nsid) && failingClub -> respond("", HttpStatusCode.BadGateway)
                    path.endsWith(GetClub.method.nsid) -> {
                        val counted = countedAfter?.let { reads -> clubReads.incrementAndGet() > reads } == true
                        val served = if (counted) fakeClubView(roles = listOf("member")) else club
                        respond(AtJson.encodeToString(GetClub.Output.serializer(), GetClub.Output(served)), HttpStatusCode.OK, json)
                    }
                    path.endsWith(GetClubFeed.method.nsid) && countedAfter?.let { reads -> clubReads.get() <= reads } == true ->
                        respond("""{"error":"NotAMember"}""", HttpStatusCode.Forbidden, json)
                    path.endsWith(GetClubFeed.method.nsid) && countedAfter != null ->
                        respond("""{"activities":[]}""", HttpStatusCode.OK, json)
                    path.endsWith(GetCourseCrossings.method.nsid) -> {
                        crossingsAsked += request.url.parameters.getAll("course").orEmpty()
                        respond(
                            AtJson.encodeToString(GetCourseCrossings.Output.serializer(), GetCourseCrossings.Output(courseCrossings)),
                            HttpStatusCode.OK,
                            json,
                        )
                    }
                    path.endsWith(GetClubTrails.method.nsid) ->
                        respond(
                            AtJson.encodeToString(GetClubTrails.Output.serializer(), GetClubTrails.Output(clubTrails)),
                            HttpStatusCode.OK,
                            json,
                        )
                    failingSearch && path.endsWith(SearchActors.method.nsid) ->
                        respond("""{"error":"InternalServerError"}""", HttpStatusCode.InternalServerError, json)
                    path.endsWith(SearchActors.method.nsid) ->
                        respond(
                            AtJson.encodeToString(
                                SearchActors.Output.serializer(),
                                SearchActors.Output(
                                    listOf(
                                        members.single().actor,
                                        ProfileViewBasic(did = Did("did:plc:dana"), handle = Handle("dana.test"), displayName = "Dana"),
                                    ),
                                ),
                            ),
                            HttpStatusCode.OK,
                            json,
                        )
                    path.endsWith(GetMembers.method.nsid) && request.url.parameters["banned"] == "true" ->
                        respond(
                            AtJson.encodeToString(
                                GetMembers.Output.serializer(),
                                GetMembers.Output(
                                    bannedDids.map {
                                        ClubMemberView(
                                            ProfileViewBasic(did = Did(it), handle = Handle("${it.substringAfterLast(':')}.test")),
                                            roles = emptyList(),
                                        )
                                    },
                                ),
                            ),
                            HttpStatusCode.OK,
                            json,
                        )
                    path.endsWith(GetInboxes.NSID) ->
                        withInboxes?.let { have ->
                            val asked = request.url.parameters.getAll("actors").orEmpty()
                            val output = GetInboxes.Output(asked.filter { it in have }.map(::Did))
                            respond(AtJson.encodeToString(GetInboxes.Output.serializer(), output), HttpStatusCode.OK, json)
                        } ?: respond("""{"error":"InternalServerError"}""", HttpStatusCode.InternalServerError, json)
                    // Asked for some athletes alone: those of them who are members, with [memberRoles]' roles where set.
                    path.endsWith(GetMembers.method.nsid) && request.url.parameters.getAll("actors") != null -> {
                        val asked = request.url.parameters.getAll("actors").orEmpty()
                        val shown = asked.mapNotNull { did ->
                            memberRoles[did]?.let { roles ->
                                ClubMemberView(
                                    ProfileViewBasic(did = Did(did), handle = Handle("${did.substringAfterLast(':')}.test")),
                                    roles = roles,
                                )
                            } ?: members.firstOrNull { it.actor.did.value == did }
                        }
                        respond(AtJson.encodeToString(GetMembers.Output.serializer(), GetMembers.Output(shown)), HttpStatusCode.OK, json)
                    }
                    path.endsWith(GetMembers.method.nsid) && request.url.parameters["cursor"] == SECOND_MEMBERS_PAGE ->
                        respond(
                            AtJson.encodeToString(GetMembers.Output.serializer(), GetMembers.Output(laterMembers)),
                            HttpStatusCode.OK,
                            json,
                        )
                    path.endsWith(GetMembers.method.nsid) -> {
                        val more = SECOND_MEMBERS_PAGE.takeIf { laterMembers.isNotEmpty() && request.url.parameters["limit"] == "100" }
                        val output = GetMembers.Output(members, cursor = more)
                        respond(AtJson.encodeToString(GetMembers.Output.serializer(), output), HttpStatusCode.OK, json)
                    }
                    request.url.host == "plc.test" ->
                        respond(
                            """{"id":"${path.removePrefix("/")}","service":[{"id":"#atproto_pds",""" +
                                """"type":"AtprotoPersonalDataServer","serviceEndpoint":"http://host.test"}]}""",
                            HttpStatusCode.OK,
                            json,
                        )
                    request.url.host == "host.test" && path.endsWith(Nsid.ATGRP_CHECK_GROUP_HANDLE) -> {
                        hostCalls += "checkGroupHandle"
                        respond("""{"ready":$domainPoints}""", HttpStatusCode.OK, json)
                    }
                    request.url.host == "host.test" && path.endsWith(Nsid.ATGRP_UPDATE_GROUP_HANDLE) -> {
                        hostCalls += "updateGroupHandle"
                        if (domainPoints) respond("{}", HttpStatusCode.OK, json)
                        else respond("""{"error":"HandleNotPointing"}""", HttpStatusCode.BadRequest, json)
                    }
                    request.url.host == "host.test" && path.endsWith("org.atgrp.requestJoin") -> {
                        hostCalls += "requestJoin"
                        respond("""{"status":"$joinAnswer"}""", HttpStatusCode.OK, json)
                    }
                    request.url.host == "host.test" && path.endsWith("org.atgrp.internal.deleteGroup") -> {
                        hostCalls += "deleteGroup"
                        respond("""{"tombstoned":true}""", HttpStatusCode.OK, json)
                    }
                    request.url.host == "host.test" && (path.endsWith("cancelJoinRequest") || path.endsWith("leaveGroup")) -> {
                        hostCalls += path.substringAfterLast('.')
                        respond("{}", HttpStatusCode.OK, json)
                    }
                    path.endsWith(SearchClubs.method.nsid) ->
                        respond(
                            AtJson.encodeToString(SearchClubs.Output.serializer(), SearchClubs.Output(listOf(fakeClub()))),
                            HttpStatusCode.OK,
                            json,
                        )
                    request.url.host == "host.test" && path == "/.well-known/oauth-protected-resource" ->
                        respond(
                            """{"resource":"http://host.test","authorization_servers":["https://auth.test"]}""",
                            HttpStatusCode.OK,
                            json,
                        )
                    request.url.host == "auth.test" && path == "/.well-known/oauth-authorization-server" ->
                        respond(
                            """{"issuer":"https://auth.test","authorization_endpoint":"https://auth.test/oauth/authorize",""" +
                                """"token_endpoint":"https://auth.test/oauth/token",""" +
                                """"pushed_authorization_request_endpoint":"https://auth.test/oauth/par"}""",
                            HttpStatusCode.OK,
                            json,
                        )
                    request.url.host == "auth.test" && path == "/oauth/par" ->
                        respond("""{"request_uri":"urn:req:1","expires_in":60}""", HttpStatusCode.Created, json)
                    request.url.host == "host.test" && path.endsWith("describeServer") ->
                        respond("""{"did":"did:web:host.test","availableUserDomains":[".clubs.test"]}""", HttpStatusCode.OK, json)
                    request.url.host == "host.test" && path.endsWith(CheckAddress.method.nsid) -> {
                        val address = request.url.parameters["address"].orEmpty()
                        respond("""{"address":"$address","available":${address !in takenHandles}}""", HttpStatusCode.OK, json)
                    }
                    request.url.host == "host.test" && path.endsWith("provisionGroup") && provisionClosed ->
                        respond("""{"error":"NotAllowed"}""", HttpStatusCode.Forbidden, json)
                    request.url.host == "host.test" && path.endsWith("provisionGroup") && provisionTaken ->
                        respond("""{"error":"${CheckAddress.HANDLE_NOT_AVAILABLE}"}""", HttpStatusCode.BadRequest, json)
                    // As the club, with a session held ([actAsClub]): its join requests, a decline, and writes to its spaces.
                    request.url.host == "host.test" && path.endsWith(ListJoinRequests.method.nsid) ->
                        respond(
                            """{"requests":[{"member":"did:plc:dana","createdAt":"2026-10-01T00:00:00Z","message":"Hi"}]}""",
                            HttpStatusCode.OK,
                            json,
                        )
                    // The club's own moderation (clubs/club-moderation): as the club, its queue, a subject's history and answers; as
                    // the athlete, reports, appeals and their own history.
                    request.url.host == "host.test" && path.endsWith(QuerySubjects.method.nsid) -> {
                        subjectQueries += request.url.encodedQuery
                        respond("""{"subjects":[${openSubjects.joinToString(",")}]}""", HttpStatusCode.OK, json)
                    }
                    request.url.host == "host.test" && path.endsWith(QuerySubjectHistory.method.nsid) ->
                        respond(
                            subjectHistories[request.url.parameters["subject"]] ?: """{"events":[]}""",
                            HttpStatusCode.OK,
                            json,
                        )
                    request.url.host == "host.test" && path.endsWith(UpdateSubject.method.nsid) -> {
                        updateGate?.await()
                        val update = (request.body as OutgoingContent.ByteArrayContent).bytes().decodeToString()
                        if (failingUpdate) respond("""{"error":"InternalServerError"}""", HttpStatusCode.InternalServerError, json)
                        else {
                            subjectUpdates += update
                            respond(
                                """{"subject":"x","status":"resolved","createdAt":"2026-12-01T10:00:00Z",""" +
                                    """"updatedAt":"2026-12-01T10:00:00Z"}""",
                                HttpStatusCode.OK,
                                json,
                            )
                        }
                    }
                    request.url.host == "host.test" && path.endsWith(SubmitReport.method.nsid) -> {
                        clubReports += (request.body as OutgoingContent.ByteArrayContent).bytes().decodeToString()
                        respond("""{"eventId":"7","createdAt":"2026-12-02T10:00:00Z"}""", HttpStatusCode.OK, json)
                    }
                    request.url.host == "host.test" && path.endsWith(SubmitAppeal.method.nsid) -> {
                        val appeal = (request.body as OutgoingContent.ByteArrayContent).bytes().decodeToString()
                        appeals += appeal
                        selfEvents +=
                            """{"eventId":"a${appeals.size}","createdAt":"2026-12-03T10:00:00Z","subject":"x",""" +
                                """"event":{"${'$'}type":"org.atgrp.mod.defs#appealEvent"}}"""
                        respond("""{"eventId":"9","createdAt":"2026-12-03T10:00:00Z"}""", HttpStatusCode.OK, json)
                    }
                    request.url.host == "host.test" && path.endsWith(QuerySelfHistory.method.nsid) ->
                        respond("""{"events":[${selfEvents.joinToString(",")}]}""", HttpStatusCode.OK, json)
                    request.url.host == "host.test" && path.endsWith("org.atgrp.denyJoinRequest") -> {
                        hostCalls += "denyJoinRequest"
                        respond("{}", HttpStatusCode.OK, json)
                    }
                    request.url.host == "host.test" && path.endsWith("com.atproto.space.putRecord") -> {
                        hostCalls += "putRecord"
                        val put = (request.body as OutgoingContent.ByteArrayContent).bytes().decodeToString()
                        if (Nsid.LABEL_RECORD in put) labelPuts += put
                        if (Nsid.CLUB_TRAIL_UPDATE in put) trailPuts += put
                        if (Nsid.CLUB_EVENT_DETAILS in put) eventDetailPuts += put
                        if (Nsid.ATGRP_ROLE in put && "\"${ClubRole.STEWARD}\"" in put) hostCalls += "stewardRole"
                        respond(
                            """{"uri":"at:space/did:plc:lonepeak/org.atgrp.members/self/x/c/r","cid":"bafyxxxx"}""",
                            HttpStatusCode.OK,
                            json,
                        )
                    }
                    // The club asking its own host for a space (its trails space, before posting): none yet, so it's made.
                    request.url.host == "host.test" && path.endsWith("com.atproto.space.getSpace") -> {
                        hostCalls += "getSpace"
                        respond("""{"error":"SpaceNotFound"}""", HttpStatusCode.BadRequest, json)
                    }
                    request.url.host == "host.test" && path.endsWith("com.atproto.space.createSpace") -> {
                        hostCalls += "createSpace"
                        respond("""{"space":"at:space/did:plc:lonepeak/${Nsid.SPACE_CLUB_TRAILS}/self"}""", HttpStatusCode.OK, json)
                    }
                    // The club's service auth for telling the AppView about itself.
                    request.url.host == "host.test" && path.endsWith("getServiceAuth") ->
                        respond("""{"token":"a.b.c"}""", HttpStatusCode.OK, json)
                    request.url.host == "host.test" && path.endsWith("com.atproto.space.deleteRecord") -> {
                        hostCalls += "deleteRecord"
                        respond("{}", HttpStatusCode.OK, json)
                    }
                    request.url.host == "host.test" ->
                        respond("""{"error":"InternalServerError"}""", HttpStatusCode.InternalServerError, json)
                    path.endsWith(SearchPlaces.method.nsid) && !geocoder ->
                        respond("""{"error":"${SearchPlaces.PLACE_SEARCH_UNAVAILABLE}"}""", HttpStatusCode.ServiceUnavailable, json)
                    path.endsWith(SearchPlaces.method.nsid) -> {
                        searchGate?.await()
                        respond(
                            """{"attribution":"© OpenStreetMap contributors",""" +
                                """"places":[{"name":"Draper, Utah","lat":405246000,"lng":-1118638000}]}""",
                            HttpStatusCode.OK,
                            json,
                        )
                    }
                    path.endsWith(Nsid.CLUB_GET_CLUB_GOALS) ->
                        respond(
                            AtJson.encodeToString(GetClubGoals.Output.serializer(), GetClubGoals.Output(servedGoals)),
                            HttpStatusCode.OK,
                            json,
                        )
                    path.endsWith(GetClubStats.method.nsid) && failingStats ->
                        respond("""{"error":"InternalServerError"}""", HttpStatusCode.InternalServerError, json)
                    path.endsWith(GetClubStats.method.nsid) ->
                        respond(
                            """{"sport":"run","period":"${request.url.parameters["period"]}",""" +
                                """"total":{"distance":42000,"movingTime":12600,""" +
                                """"elevationGain":380,"count":$statsCount,"members":3},"sports":["run","ride"],"everCounted":true}""",
                            HttpStatusCode.OK,
                            json,
                        )
                    // This month's board answers a shorter distance, so a test can tell it from the board it replaces.
                    path.endsWith(GetClubLeaderboard.method.nsid) ->
                        respond(
                            """{"entries":[{"rank":1,"actor":{"did":"did:plc:bob","handle":"bob.test"},""" +
                                """"distance":${if (request.url.parameters["period"] == "thisMonth") 9000 else 20000},""" +
                                """"movingTime":6000,"elevationGain":200,"count":2}],"own":{"listed":true}}""",
                            HttpStatusCode.OK,
                            json,
                        )
                    // The athlete's club choices: none saved yet.
                    path.endsWith("com.atproto.space.getRecord") ->
                        respond("""{"error":"RecordNotFound"}""", HttpStatusCode.BadRequest, json)
                    path.endsWith("com.atproto.space.putRecord") &&
                        failingRsvp &&
                        Nsid.CALENDAR_RSVP in (request.body as OutgoingContent.ByteArrayContent).bytes().decodeToString() ->
                        respond("""{"error":"InternalServerError"}""", HttpStatusCode.InternalServerError, json)
                    path.endsWith("com.atproto.space.putRecord") &&
                        failingConfirmation &&
                        Nsid.ATGRP_CONFIRMATION in (request.body as OutgoingContent.ByteArrayContent).bytes().decodeToString() ->
                        respond("""{"error":"InternalServerError"}""", HttpStatusCode.InternalServerError, json)
                    path.endsWith("com.atproto.space.putRecord") -> {
                        val put = (request.body as OutgoingContent.ByteArrayContent).bytes().decodeToString()
                        if (Nsid.CLUB_THREAD in put) threadPuts += put
                        if (Nsid.ATGRP_CONFIRMATION in put) confirmations.incrementAndGet()
                        if (Nsid.CALENDAR_RSVP in put || Nsid.CLUB_RSVP_DETAILS in put) rsvpPuts += put
                        if (Nsid.CLUB_TRAIL_UPDATE in put) trailPuts += put
                        respond(
                            """{"uri":"at:space/did:plc:lonepeak/org.atgrp.members/self/x/c/r","cid":"bafyxxxx"}""",
                            HttpStatusCode.OK,
                            json,
                        )
                    }
                    // The AppView's DID document, naming it as the managing app join requests leave out.
                    request.url.host == "appview.test" && path == "/.well-known/did.json" ->
                        respond(
                            """{"id":"did:web:appview.test","service":[{"id":"#activitytracker_space",""" +
                                """"type":"AtprotoSpaceService","serviceEndpoint":"http://appview.test"}]}""",
                            HttpStatusCode.OK,
                            json,
                        )
                    path.endsWith("getServiceAuth") -> respond("""{"token":"a.b.c"}""", HttpStatusCode.OK, json)
                    else -> respond("{}", HttpStatusCode.OK, json)
                }
            },
        ) {
            expectSuccess = false
        }

    private lateinit var feed: FeedRepository

    /** The club feed's taps (likes, opening an activity); built with [clubs]. */
    private lateinit var activities: ActivityRepository
    private lateinit var commentDeletes: CommentDeletes

    /** The viewer's club feed choices (clubs/club-feed); built with [clubs]. */
    private lateinit var prefs: ClubPrefsRepository

    /** Which clubs this device asked about listing the viewer to non-members; built with [clubs]. */
    private lateinit var listingAsks: ClubListingAsks

    private lateinit var signIn: ClubSignIn

    /** This device's sessions as clubs; built with [clubs]. */
    private lateinit var groupSessions: GroupSessions

    /** The signed-in session's database; built with [clubs]. */
    private lateinit var database: AppDatabase

    /** The open reports the club's host serves its session (clubs/club-moderation), as `subjectView` JSON, in the host's order. */
    private var openSubjects = emptyList<String>()

    /** Each `querySubjects` query string. */
    private val subjectQueries = CopyOnWriteArrayList<String>()

    /** What `querySubjectHistory` serves, by subject; no events and no record for any other. */
    private val subjectHistories = mutableMapOf<String, String>()

    /** Every `updateSubject` body the host answered. */
    private val subjectUpdates = CopyOnWriteArrayList<String>()

    /** Every label record written as the club, as the `space.putRecord` body. */
    private val labelPuts = CopyOnWriteArrayList<String>()

    /** While set, the host holds its answer to `updateSubject` until it completes. */
    private var updateGate: CompletableDeferred<Unit>? = null

    /** Whether the host fails `updateSubject`. */
    private var failingUpdate = false

    /** The athlete's own moderation history at the host, as event JSON, oldest first; an appeal adds one. */
    private val selfEvents = CopyOnWriteArrayList<String>()

    /** Every `submitAppeal` and `submitReport` body. */
    private val appeals = CopyOnWriteArrayList<String>()
    private val clubReports = CopyOnWriteArrayList<String>()

    /** Members' roles by DID, for `getMembers` asked about particular athletes. */
    private var memberRoles = emptyMap<String, List<String>>()

    /** The athletes `club.getInboxes` says have an inbox; it fails when null. */
    private var withInboxes: Set<String>? = null

    /** Who `getMembers` lists as banned. */
    private var bannedDids = emptyList<String>()

    /** Members on a second page of `getMembers`, offered to a read of a hundred; none means one page. */
    private var laterMembers = emptyList<ClubMemberView>()

    /** Holds a session as the club, so writes as it reach the fake host; [scope] is what the host granted it. */
    private suspend fun actAsClub(scope: String = "atproto") {
        val club = Did("did:plc:lonepeak")
        groupSessions.save(
            club,
            OAuthSession(
                did = club,
                handle = Handle("lonepeak.clubs.test"),
                pdsUrl = "http://host.test",
                issuer = "http://host.test",
                tokenEndpoint = "http://host.test/oauth/token",
                accessToken = "at",
                refreshToken = "rt",
                expiresAt = Clock.System.now() + 1.hours,
                scope = scope,
                dpopKey = DpopKey.generate().serialize(),
            ),
        )
    }

    /** The club's discussions (clubs/club-discussions); built with [clubs]. */
    private lateinit var discussions: ClubDiscussionRepository

    /** The club's events (clubs/club-events); built with [clubs]. */
    private lateinit var eventsRepo: ClubEventRepository
    private lateinit var trailsRepo: ClubTrailRepository

    /** The club's goals and the athlete's own (goals/club-goals); built with [clubs]. */
    private lateinit var clubGoals: ClubGoalRepository
    private lateinit var goalsRepo: GoalRepository
    private lateinit var vouches: VouchRepository
    private lateinit var segmentsRepo: SegmentRepository

    /** A race's choices to be shown on its results (segments/race-boards); built with [clubs]. */
    private lateinit var raceOptIns: RaceOptInRepository

    /** What `club.getRaceBoard` serves, and each query string it was asked with. */
    private var raceBoard = GetRaceBoard.Output(emptyList())
    private val raceBoardAsked = CopyOnWriteArrayList<String>()

    /** While set, `searchSegmentNames` and `searchPlaces` wait for it. */
    private var searchGate: CompletableDeferred<Unit>? = null

    /** The segments `searchSegmentNames` finds, by rkey and name; a rkey starting `run` is a run segment. */
    private var courseSegments = emptyList<Pair<String, String>>()

    /** Every `club.eventDetails` written as the club, as the `space.putRecord` body. */
    private val eventDetailPuts = CopyOnWriteArrayList<String>()

    /** Whether the club has an events space; without, its authority answers `SpaceNotFound`. */
    private var eventsSpace = true

    /** Whether `club.getEvent` fails. */
    private var failingEvent = false

    /** What `club.getEvents` serves for upcoming events. */
    private var upcomingEvents = emptyList<ClubEventView>()

    /** What `club.getEvents` serves for past events. */
    private var pastEvents = emptyList<ClubEventView>()

    /** Whether `club.getEvents` fails. */
    private var failingEvents = false

    /** The goals `club.getClubGoals` serves (goals/club-goals). */
    private var servedGoals = emptyList<ClubGoalView>()

    /** How many activities `club.getClubStats` counts. */
    private var statsCount = 5

    /** Every RSVP and RSVP details record written to an events space, as the `space.putRecord` body. */
    private val rsvpPuts = CopyOnWriteArrayList<String>()

    /** Whether writing an RSVP fails. */
    private var failingRsvp = false

    /** What New thread offers to share; built with [clubs]. */
    private lateinit var embedSources: ClubThreadEmbedSources

    /** The thread page's readers and writers; built with [clubs]. */
    private lateinit var profiles: ProfileRepository
    private lateinit var blocks: BlockRepository
    private lateinit var reports: ReportRepository

    /** The type of a club space whose authority can't be reached, or null. */
    private var unreachableSpace: String? = null

    /** Whether the club has a discussion space; without, its authority answers `SpaceNotFound`. */
    private var discussionSpace = true

    /** What `feed.getMentionSuggestions` serves. */
    private val mentions = FakeMentions()

    /** What `club.getThreads` serves. */
    private var threads = emptyList<ClubThreadView>()

    /** The athlete's own activities `getAuthorActivitiesByStart` serves, whatever the range. */
    private var ownActivities = emptyList<ActivityView>()

    /** The segments the athlete starred, by rkey, with the names `getSegment` serves. */
    private var starred = emptyMap<String, String>()

    /** The dive sites `getDiveSite` serves, by rkey; any other is NotFound. */
    private var sites = emptyMap<String, String>()

    /** Every `club.thread` written to a discussion space, as the `space.putRecord` body. */
    private val threadPuts = CopyOnWriteArrayList<String>()

    /** The creator of the segments and dive sites the AppView serves, as its JSON writes it. */
    private val carolJson = """"creator":{"did":"did:plc:carol","handle":"carol.test"}"""

    private fun segmentUri(rkey: String) = AtUri.of(Did("did:plc:carol"), Nsid.FEED_SEGMENT, rkey)

    private fun siteUri(rkey: String) = AtUri.of(Did("did:plc:carol"), Nsid.FEED_DIVE_SITE, rkey)

    /** The club's totals and board (clubs/club-stats); built with [clubs]. */
    private lateinit var stats: ClubStatsRepository

    /** URLs the app opened in the browser. */
    private val opened = CopyOnWriteArrayList<String>()

    /** Every AppView query's path and query string, in order. */
    private val queries = CopyOnWriteArrayList<String>()

    /** Completes once a search for runs reaches the AppView. */
    private val searchedRun = CompletableDeferred<Unit>()

    /** Completes once the upcoming events are asked for at the AppView. */
    private val askedUpcoming = CompletableDeferred<Unit>()

    /** The club's own moderation at its host (clubs/club-moderation); built with [clubs]. */
    private lateinit var moderation: ClubModerationRepository

    /** Signs the account out to sign in again; built with [clubs]. */
    private lateinit var auth: AuthRepository

    /** The club's discussions and what New thread offers to share, over [clients]. */
    private fun wireDiscussions(clients: SessionClients, db: AppDatabase, sessions: GroupSessions, zones: TestZones) {
        discussions = ClubDiscussionRepository(clients, sessions, zones.writer, zones.outbox, feed, db, Clock.System)
        eventsRepo = ClubEventRepository(clients, sessions, Clock.System)
        raceOptIns = RaceOptInRepository(clients, zones.writer, Clock.System)
        trailsRepo = ClubTrailRepository(clients, sessions, Clock.System)
        segmentsRepo = SegmentRepository(clients)
        val stars = SegmentStars(clients, zones.writer, zones.outbox, Clock.System)
        embedSources = ClubThreadEmbedSources(feed, stars, SegmentRepository(clients), SiteRepository(clients))
    }

    @Suppress("LongMethod") // One fake AppView and host answering every call the club page, discussions and listing make.
    private suspend fun clubs(scope: String = AppScopes.DEFAULT_SCOPE): ClubRepository {
        val test = signedInTestSession(http, scope = scope)
        auth =
            AuthRepository(
                test.manager,
                test.db,
                http,
                ActivityRecorder(FakeLocationTracker(), Clock.System),
                KnownAccounts(test.db),
                testAccountCleanups(test.db, testImportSaves(test.db), testDataExports(test.db), testClubSessions(test.db)),
                Logger,
            )
        val likes = LocalLikes()
        feed = FeedRepository(test.db, test.clients, likes, Logger)
        val zones = TestZones(test.db, test.clients)
        val privacy = PrivacyZones(test.clients, Clock.System, Logger)
        val segments = testSegments(test.db, test.clients, zones.writer, zones.outbox, privacy, zones.tracks)
        activities =
            ActivityRepository(
                test.db,
                test.clients,
                zones.outbox,
                zones.writer,
                zones.streams,
                zones.tracks,
                zones.sources,
                zones.devices,
                zones.store,
                ActivityPlaces(test.clients, Clock.System, Logger),
                privacy,
                zones.routes(privacy, feed),
                feed.state,
                likes,
                RecentActivityTypes(test.db, test.clients, feed),
                Clock.System,
                segments.tracks,
                segments.sweeper,
                testFormy(test.db, test.clients),
            )
        commentDeletes = CommentDeletes(test.db, test.clients, zones.writer, zones.outbox, feed.state, Clock.System, Logger)
        prefs = ClubPrefsRepository(test.clients, Clock.System, zones.selfRecords)
        listingAsks = ClubListingAsks(test.db)
        stats = ClubStatsRepository(test.clients)
        val config =
            AtprotoConfig(
                "http://plc.test",
                null,
                "http://appview.test",
                "did:web:appview.test",
                OAuthClientConfig.appLoopback("http://127.0.0.1/"),
                groupHostUrl = "http://host.test",
            )
        val identity = IdentityResolver(http, config)
        val oauth = OAuthClient(http, identity, config.oauth)
        val store = testClubSessions(test.db)
        val sessions = GroupSessions(test.manager.restore()!!, store, oauth, http, Clock.System, Logger)
        groupSessions = sessions
        database = test.db
        signIn = ClubSignIn(test.manager.restore()!!, testClubSignIns(test.db, http, config, store), AuthBrowser { opened += it })
        profiles = zones.profiles()
        blocks = BlockRepository(test.clients, zones.writer, zones.outbox, feed.state, Clock.System)
        reports = ReportRepository(test.clients)
        wireDiscussions(test.clients, test.db, sessions, zones)
        val repository = ClubRepository(test.clients, sessions, oauth, identity, http, test.db, Clock.System, config)
        moderation = ClubModerationRepository(test.clients, sessions, repository, Clock.System)
        goalsRepo = GoalRepository(test.clients, Clock.System, zones.goalSaves)
        vouches = testVouchRepository(test, http, zones.writer, zones.outbox)
        clubGoals = testClubGoalRepository(test, http, config, store, repository)
        return repository
    }

    @Test
    fun theTabListsTheAthletesClubsAndOpensOne() = runTest {
        val repository = clubs()
        val navigator = FakeNavigator(ClubsHomeScreen)
        presenterTestOf({ ClubsHomePresenter(navigator, repository, eventsRepo, auth) }) {
            val loaded = awaitUntil { it.clubs.isNotEmpty() }
            assertEquals(listOf("Lone Peak Riders"), loaded.clubs.map { it.displayName })
            loaded.eventSink(ClubsHomeEvent.Open(loaded.clubs.single().did.value))
            assertEquals(ClubScreen("did:plc:lonepeak"), navigator.awaitNextScreen())
        }
    }

    @Test
    fun theTabOpensCreateAndInvitesAndSearchSwitchesToDiscoverWithTheFieldFocused() = runTest {
        val repository = clubs()
        val navigator = FakeNavigator(ClubsHomeScreen)
        presenterTestOf({ ClubsHomePresenter(navigator, repository, eventsRepo, auth) }) {
            val loaded = awaitUntil { it.clubs.isNotEmpty() }
            assertFalse(loaded.isNew)
            assertNull(loaded.inviteTitle, "no invite row with an empty inbox")
            assertEquals(ClubsView.Yours, loaded.view)
            loaded.eventSink(ClubsHomeEvent.Create)
            assertEquals(CreateClubScreen, navigator.awaitNextScreen())
            loaded.eventSink(ClubsHomeEvent.OpenInvites)
            assertEquals(InboxScreen, navigator.awaitNextScreen())
            loaded.eventSink(ClubsHomeEvent.Search)
            val searching = awaitUntil { it.view == ClubsView.Discover }
            assertTrue(searching.focusSearch)
            searching.eventSink(ClubsHomeEvent.SearchFocused)
            assertFalse(awaitUntil { !it.focusSearch }.focusSearch)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aMemberOpensOnYourClubsAndKeepsTheChosenView() = runTest {
        val repository = clubs()
        presenterTestOf({ ClubsHomePresenter(FakeNavigator(ClubsHomeScreen), repository, eventsRepo, auth) }) {
            val loaded = awaitUntil { it.clubs.isNotEmpty() }
            assertEquals(ClubsView.Yours, loaded.view)
            assertEquals("clubs_yours_count", (loaded.yoursHeading as AppText.Named).name)
            loaded.eventSink(ClubsHomeEvent.ViewChosen(ClubsView.Discover))
            awaitUntil { it.view == ClubsView.Discover }
            // A reload answers again, and the athlete's choice stays.
            loaded.eventSink(ClubsHomeEvent.Retry)
            testScheduler.runCurrent()
            assertEquals(ClubsView.Discover, expectMostRecentItem().view)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun comingUpListsTheNextThreeEventsAndOpensOne() = runTest {
        upcomingEvents = listOf(event("3ke1"), event("3ke2"), event("3ke3"), event("3ke4"))
        val repository = clubs()
        val navigator = FakeNavigator(ClubsHomeScreen)
        presenterTestOf({ ClubsHomePresenter(navigator, repository, eventsRepo, auth) }) {
            val shown = awaitUntil { it.comingUp.isNotEmpty() }
            assertEquals(listOf("Ride 3ke1", "Ride 3ke2", "Ride 3ke3"), shown.comingUp.map { it.event.name })
            shown.eventSink(ClubsHomeEvent.OpenEvent(shown.comingUp.first().event.uri.value))
            assertEquals(ClubEventScreen("did:plc:lonepeak", "3ke1"), navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun comingUpIsLeftOutWithNothingComing() = runTest {
        val repository = clubs()
        presenterTestOf({ ClubsHomePresenter(FakeNavigator(ClubsHomeScreen), repository, eventsRepo, auth) }) {
            val shown = awaitUntil { it.clubs.isNotEmpty() }
            // The upcoming events may answer before the clubs or after, and an empty answer changes no state, so a state may or may not
            // follow the one with the clubs: wait until they're asked for, then read whichever state is latest.
            askedUpcoming.await()
            testScheduler.runCurrent()
            assertTrue(mostRecentItemOr(shown).comingUp.isEmpty())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aNewAthleteOpensOnDiscover() = runTest {
        val repository = clubs()
        noClubs = true
        presenterTestOf({ ClubsHomePresenter(FakeNavigator(ClubsHomeScreen), repository, eventsRepo, auth) }) {
            val opened = awaitUntil { it.view == ClubsView.Discover }
            assertTrue(opened.isNew)
            assertNull(opened.yoursHeading)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun searchRunsForANameAndASportAndOpensAClub() = runTest {
        val repository = clubs()
        ClubDiscoverPresenter(ClubDiscoverSubScreen(), repository, feed).test {
            val blank = awaitItem()
            assertFalse(blank.searching)
            assertFalse(blank.offersNearMe, "no mapped activity, so no Near me")
            assertNull(ClubSearchTexts.heading(blank))
            blank.query.edit { append("peak") }
            val found = awaitUntil { it.results.items.isNotEmpty() }
            assertTrue(queries.any { SearchClubs.method.nsid in it && "q=peak" in it }, queries.toString())
            assertEquals(AppText.named("club_search_clubs_heading", AppText.whole(1)), ClubSearchTexts.heading(found))
            found.eventSink(ClubDiscoverEvent.SportChosen("run"))
            awaitUntil { it.sport == "run" }
            searchedRun.await()
            found.eventSink(ClubDiscoverEvent.Open(found.results.items.single().did.value))
            assertEquals(ClubDiscoverOuterEvent.Open("did:plc:lonepeak"), outerEvents.awaitEvent())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aChosenSportStaysChosenUntilClearedBackToAnySport() = runTest {
        val repository = clubs()
        ClubDiscoverPresenter(ClubDiscoverSubScreen(), repository, feed).test {
            val blank = awaitItem()
            blank.eventSink(ClubDiscoverEvent.SportChosen("run"))
            val chosen = awaitUntil { it.sport == "run" }
            assertTrue(chosen.searching)
            // Choosing it again keeps it, so the next choice follows it straight: only Clear goes back to any sport.
            chosen.eventSink(ClubDiscoverEvent.SportChosen("run"))
            testScheduler.runCurrent()
            chosen.eventSink(ClubDiscoverEvent.SportChosen("ride"))
            var next = awaitItem()
            while (next.sport != "ride") {
                assertEquals("run", next.sport, "a repeated choice never clears the sport")
                next = awaitItem()
            }
            next.eventSink(ClubDiscoverEvent.ClearSport)
            val cleared = awaitUntil { it.sport == null }
            assertFalse(cleared.searching)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun nearMeStartsOnWhereTheAthleteGoesAndHeadsTheResultsNearYou() = runTest {
        val repository = clubs()
        ownActivities = listOf(ownActivity("3kride", "Dawn loop", polyline = DRAPER_LINE))
        ClubDiscoverPresenter(ClubDiscoverSubScreen(), repository, feed).test {
            val near = awaitUntil { it.nearMe && it.results.items.isNotEmpty() }
            assertTrue(near.offersNearMe)
            assertTrue(queries.any { SearchClubs.method.nsid in it && "lat=" in it }, queries.toString())
            assertEquals(AppText.named("club_search_near_heading", AppText.whole(1)), ClubSearchTexts.heading(near))
            near.eventSink(ClubDiscoverEvent.NearMeChanged(false))
            assertFalse(awaitUntil { !it.nearMe }.searching)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun theSearchPageOpensWhatDiscoverAsksFor() = runTest {
        val navigator = FakeNavigator(ClubSearchScreen)
        presenterTestOf({ ClubSearchPresenter(navigator) }) {
            val page = awaitItem()
            assertTrue(page.discover.focusOnOpen)
            page.eventSink(ClubSearchEvent.Open("did:plc:lonepeak"))
            assertEquals(ClubScreen("did:plc:lonepeak"), navigator.awaitNextScreen())
            page.eventSink(ClubSearchEvent.Back)
            navigator.awaitPop()
        }
    }

    @Test
    fun createWaitsForANameAndASportAndTheHandleFollowsTheName() = runTest {
        val repository = clubs()
        presenterTestOf({ CreateClubPresenter(FakeNavigator(CreateClubScreen), repository) }) {
            val blank = awaitUntil { it.domain != null }
            assertEquals(".clubs.test", blank.domain)
            assertFalse(blank.canCreate)
            blank.name.edit { append("Lone Peak Riders") }
            val named = awaitUntil { it.handle.text.toString() == "lone-peak-riders" }
            assertFalse(named.canCreate, "no sport yet")
            named.eventSink(CreateClubEvent.ToggleSport("ride"))
            val ready = awaitUntil { it.sports.isNotEmpty() }
            assertTrue(ready.canCreate)
            assertEquals("lone-peak-riders.clubs.test", ready.fullHandle)
            // An edited handle stops following the name.
            ready.handle.edit { replace(0, length, "lpr") }
            ready.name.edit { append(" Club") }
            awaitUntil { it.name.text.endsWith("Club") }
            assertEquals("lpr", ready.handle.text.toString())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aReservedClubNameWarnsAndCreateStaysOffered() = runTest {
        val repository = clubs()
        presenterTestOf({ CreateClubPresenter(FakeNavigator(CreateClubScreen), repository) }) {
            val blank = awaitUntil { it.domain != null }
            blank.name.edit { append("Specialized Riders") }
            blank.eventSink(CreateClubEvent.ToggleSport("ride"))
            val warned = awaitUntil { it.reservedName != null && it.sports.isNotEmpty() }
            assertEquals(AppText.named("name_reserved_field_club", AppText.written("Specialized")), warned.nameWarning)
            assertTrue(warned.canCreate, "a warning never holds Create back")
            // A club not made yet owns nothing, so no subject is named.
            assertEquals("Specialized Riders" to "", nameChecks.last())
            warned.name.edit { replace(0, length, "Lone Peak Riders") }
            awaitUntil { it.reservedName == null }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aFailedCreateKeepsEverythingAndSaysSo() = runTest {
        val repository = clubs()
        presenterTestOf({ CreateClubPresenter(FakeNavigator(CreateClubScreen), repository) }) {
            val blank = awaitUntil { it.domain != null }
            blank.name.edit { append("Lone Peak Riders") }
            blank.eventSink(CreateClubEvent.ToggleSport("ride"))
            val ready = awaitUntil { it.canCreate }
            ready.eventSink(CreateClubEvent.Create)
            val failed = awaitUntil { it.error != null }
            assertEquals(UiError.Kind.CreateClub, failed.error?.kind)
            assertEquals("Lone Peak Riders", failed.name.text.toString())
            assertEquals(listOf("ride"), failed.sports)
            assertTrue(failed.canCreate, "a retry is offered")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aTakenHandleSaysSoAndHoldsCreateUntilChanged() = runTest {
        takenHandles += "lone-peak-riders.clubs.test"
        val repository = clubs()
        presenterTestOf({ CreateClubPresenter(FakeNavigator(CreateClubScreen), repository) }) {
            val blank = awaitUntil { it.domain != null }
            blank.name.edit { append("Lone Peak Riders") }
            blank.eventSink(CreateClubEvent.ToggleSport("ride"))
            val taken = awaitUntil { it.handleTaken }
            assertTrue(taken.handleWrong, "its strip opens")
            assertFalse(taken.canCreate)
            taken.handle.edit { append("-2") }
            val free = awaitUntil { it.handle.text.endsWith("-2") && it.canCreate }
            assertFalse(free.handleTaken)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aHandleTakenWhileCreatingIsMarkedTakenNotAFailure() = runTest {
        provisionTaken = true
        val repository = clubs()
        presenterTestOf({ CreateClubPresenter(FakeNavigator(CreateClubScreen), repository) }) {
            val blank = awaitUntil { it.domain != null }
            blank.name.edit { append("Lone Peak Riders") }
            blank.eventSink(CreateClubEvent.ToggleSport("ride"))
            val ready = awaitUntil { it.canCreate }
            ready.eventSink(CreateClubEvent.Create)
            val taken = awaitUntil { it.handleTaken && !it.creating }
            assertNull(taken.error)
            assertFalse(taken.canCreate)
            assertEquals("Lone Peak Riders", taken.name.text.toString())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aHostThatHasntAdmittedTheAthleteSaysSo() = runTest {
        provisionClosed = true
        val repository = clubs()
        presenterTestOf({ CreateClubPresenter(FakeNavigator(CreateClubScreen), repository) }) {
            val blank = awaitUntil { it.domain != null }
            blank.name.edit { append("Lone Peak Riders") }
            blank.eventSink(CreateClubEvent.ToggleSport("ride"))
            val ready = awaitUntil { it.canCreate }
            ready.eventSink(CreateClubEvent.Create)
            val refused = awaitUntil { it.error != null }
            assertEquals(UiError.Kind.ClubHostClosed, refused.error?.kind)
            assertEquals("Lone Peak Riders", refused.name.text.toString())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun createMakesAClubUnlessATrailOrganizationIsChosen() = runTest {
        val repository = clubs()
        presenterTestOf({ CreateClubPresenter(FakeNavigator(CreateClubScreen), repository) }) {
            val blank = awaitUntil { it.domain != null }
            assertEquals(ClubKind.CLUB, blank.kind)
            blank.eventSink(CreateClubEvent.KindChanged(ClubKind.ORGANIZATION))
            val organization = awaitUntil { it.kind == ClubKind.ORGANIZATION }
            // A kind the app doesn't know reads as a club, as readers treat one.
            organization.eventSink(CreateClubEvent.KindChanged("guild"))
            assertEquals(ClubKind.CLUB, awaitUntil { it.kind != ClubKind.ORGANIZATION }.kind)
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** Create club offers Race organizer, "Puts on races or race series", whose events can be races (clubs/organization-accounts). */
    @Test
    fun createOffersTheRaceOrganizerKind() = runTest {
        val repository = clubs()
        presenterTestOf({ CreateClubPresenter(FakeNavigator(CreateClubScreen), repository) }) {
            val blank = awaitUntil { it.domain != null }
            assertEquals(AppText.named("create_club_kind_raceOrganizer"), CreateClubTexts.kind(ClubKind.RACE_ORGANIZER))
            assertTrue(CreateClubTexts.kindOptions.any { it.key == ClubKind.RACE_ORGANIZER })
            blank.eventSink(CreateClubEvent.KindChanged(ClubKind.RACE_ORGANIZER))
            assertEquals(ClubKind.RACE_ORGANIZER, awaitUntil { it.kind == ClubKind.RACE_ORGANIZER }.kind)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aSearchedPlaceBecomesTheHome() = runTest {
        val repository = clubs()
        presenterTestOf({ CreateClubPresenter(FakeNavigator(CreateClubScreen), repository) }) {
            val blank = awaitItem()
            blank.placeSearch.query.edit { append("draper") }
            val found = awaitUntil { it.placeSearch.places.isNotEmpty() }
            assertEquals("© OpenStreetMap contributors", found.placeSearch.attribution)
            found.placeSearch.eventSink(PlaceSearchEvent.Choose(0))
            assertEquals("Draper, Utah", awaitUntil { it.home != null }.home?.name)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aPlaceSearchClearedMidRequestStopsSearching() = runTest {
        searchGate = CompletableDeferred()
        val repository = clubs()
        presenterTestOf({ CreateClubPresenter(FakeNavigator(CreateClubScreen), repository) }) {
            val blank = awaitItem()
            blank.placeSearch.query.setTextAndPlaceCursorAtEnd("draper")
            awaitUntil { it.placeSearch.searching }
            blank.placeSearch.query.setTextAndPlaceCursorAtEnd("d")
            awaitUntil { !it.placeSearch.searching }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun withNoGeocoderTheHomeIsPinned() = runTest {
        geocoder = false
        val repository = clubs()
        presenterTestOf({ CreateClubPresenter(FakeNavigator(CreateClubScreen), repository) }) {
            val blank = awaitItem()
            blank.placeSearch.query.edit { append("draper") }
            val pinOnly = awaitUntil { it.placeSearch.unavailable }
            assertEquals(HomeMode.Pin, pinOnly.homeMode)
            assertNull(pinOnly.error, "an unavailable search isn't a failure")
            pinOnly.eventSink(CreateClubEvent.PinMoved(405_212_345, -1_118_654_321))
            pinOnly.pinName.edit { append("Corner Canyon") }
            val placed = awaitUntil { it.canUsePin }
            placed.eventSink(CreateClubEvent.UsePin)
            val home = awaitUntil { it.home != null }.home
            assertEquals("Corner Canyon", home?.name)
            assertEquals(405_212_345, home?.lat, "rounded only when created")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aClubPageLoadsAndGoesBack() = runTest {
        val repository = clubs()
        val navigator = FakeNavigator(ClubScreen("did:plc:lonepeak"))
        presenterTestOf({
            ClubPresenter(
                ClubScreen("did:plc:lonepeak"),
                navigator,
                repository,
                auth,
                feed,
                activities,
                prefs,
                stats,
                discussions,
                signIn,
                embedSources,
                Clock.System,
                listingAsks,
                eventsRepo,
                trailsRepo,
                clubGoals,
                goalsRepo,
                vouches,
                PhotoReminderSetting(database),
            )
        }) {
            val loaded = awaitUntil { it.view != null }
            assertEquals(listOf("No drop", "Lights after dusk"), loaded.rules.map { it.title })
            loaded.eventSink(ClubEvent.Back)
            navigator.awaitPop()
        }
    }

    @Test
    fun aHandleNoClubHasShowsTheFailedPage() = runTest {
        val repository = clubs()
        presenterTestOf({
            ClubPresenter(
                ClubScreen(UNKNOWN_CLUB),
                FakeNavigator(ClubScreen(UNKNOWN_CLUB)),
                repository,
                auth,
                feed,
                activities,
                prefs,
                stats,
                discussions,
                signIn,
                embedSources,
                Clock.System,
                listingAsks,
                eventsRepo,
                trailsRepo,
                clubGoals,
                goalsRepo,
                vouches,
                PhotoReminderSetting(database),
            )
        }) {
            val failed = awaitUntil { it.content.errorOrNull != null }
            assertNull(failed.view)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aSessionFromBeforeClubsIsAskedToSignInAgainRatherThanJoin() = runTest {
        club = fakeClubView(policy = "open")
        val repository = clubs(scope = "atproto transition:generic")
        presenterTestOf({
            ClubPresenter(
                ClubScreen("did:plc:lonepeak"),
                FakeNavigator(ClubScreen("x")),
                repository,
                auth,
                feed,
                activities,
                prefs,
                stats,
                discussions,
                signIn,
                embedSources,
                Clock.System,
                listingAsks,
                eventsRepo,
                trailsRepo,
                clubGoals,
                goalsRepo,
                vouches,
                PhotoReminderSetting(database),
            )
        }) {
            val loaded = awaitUntil { it.view != null }
            assertEquals(ClubAction.SignInAgain, loaded.action)
            assertNotNull(loaded.signInNotice?.takeIf { it.offersSignInAgain })
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(emptyList(), hostCalls, "nothing asked of the host")
    }

    @Test
    fun anOpenClubJoinsAtOnce() = runTest {
        // Without rules, so Join joins at once rather than opening the rules sheet (clubs/club-moderation).
        club = fakeClubView(policy = "open").copy(rules = emptyList())
        joinAnswer = "admitted"
        val repository = clubs()
        presenterTestOf({
            ClubPresenter(
                ClubScreen("did:plc:lonepeak"),
                FakeNavigator(ClubScreen("x")),
                repository,
                auth,
                feed,
                activities,
                prefs,
                stats,
                discussions,
                signIn,
                embedSources,
                Clock.System,
                listingAsks,
                eventsRepo,
                trailsRepo,
                clubGoals,
                goalsRepo,
                vouches,
                PhotoReminderSetting(database),
            )
        }) {
            val loaded = awaitUntil { it.view != null }
            assertEquals(ClubAction.Join, loaded.action)
            loaded.eventSink(ClubEvent.Join)
            val joined = awaitUntil { it.action == ClubAction.Member }
            assertNull(joined.error)
            assertEquals(listOf("requestJoin"), hostCalls)
            assertFalse(repository.hasRequested(Did("did:plc:lonepeak")))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun anApprovalClubIsRequestedUntilCancelled() = runTest {
        // Without rules, so Join joins at once rather than opening the rules sheet (clubs/club-moderation).
        club = fakeClubView().copy(rules = emptyList())
        val repository = clubs()
        presenterTestOf({
            ClubPresenter(
                ClubScreen("did:plc:lonepeak"),
                FakeNavigator(ClubScreen("x")),
                repository,
                auth,
                feed,
                activities,
                prefs,
                stats,
                discussions,
                signIn,
                embedSources,
                Clock.System,
                listingAsks,
                eventsRepo,
                trailsRepo,
                clubGoals,
                goalsRepo,
                vouches,
                PhotoReminderSetting(database),
            )
        }) {
            val loaded = awaitUntil { it.view != null && it.members.isNotEmpty() }
            assertEquals(ClubAction.Request, loaded.action)
            assertEquals(listOf("Bob"), loaded.members.map { it.actor.displayName })
            loaded.eventSink(ClubEvent.Join)
            val requested = awaitUntil { it.action == ClubAction.Requested }
            assertTrue(repository.hasRequested(Did("did:plc:lonepeak")), "remembered for the Clubs tab")
            requested.eventSink(ClubEvent.CancelRequest)
            awaitUntil { it.action == ClubAction.Request }
            assertFalse(repository.hasRequested(Did("did:plc:lonepeak")))
            assertEquals(listOf("requestJoin", "cancelJoinRequest"), hostCalls)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aRequestOutlivesThePage() = runTest {
        // Without rules, so Join joins at once rather than opening the rules sheet (clubs/club-moderation).
        club = fakeClubView().copy(rules = emptyList())
        val repository = clubs()
        presenterTestOf({
            ClubPresenter(
                ClubScreen("did:plc:lonepeak"),
                FakeNavigator(ClubScreen("x")),
                repository,
                auth,
                feed,
                activities,
                prefs,
                stats,
                discussions,
                signIn,
                embedSources,
                Clock.System,
                listingAsks,
                eventsRepo,
                trailsRepo,
                clubGoals,
                goalsRepo,
                vouches,
                PhotoReminderSetting(database),
            )
        }) {
            awaitUntil { it.view != null }.eventSink(ClubEvent.Join)
            awaitUntil { it.action == ClubAction.Requested }
            cancelAndIgnoreRemainingEvents()
        }
        presenterTestOf({
            ClubPresenter(
                ClubScreen("did:plc:lonepeak"),
                FakeNavigator(ClubScreen("x")),
                repository,
                auth,
                feed,
                activities,
                prefs,
                stats,
                discussions,
                signIn,
                embedSources,
                Clock.System,
                listingAsks,
                eventsRepo,
                trailsRepo,
                clubGoals,
                goalsRepo,
                vouches,
                PhotoReminderSetting(database),
            )
        }) {
            assertEquals(ClubAction.Requested, awaitUntil { it.view != null && it.requested }.action)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun anInviteOnlyClubOffersNothingWithoutAnInvite() = runTest {
        club = fakeClubView(policy = "invite")
        val repository = clubs()
        presenterTestOf({
            ClubPresenter(
                ClubScreen("did:plc:lonepeak"),
                FakeNavigator(ClubScreen("x")),
                repository,
                auth,
                feed,
                activities,
                prefs,
                stats,
                discussions,
                signIn,
                embedSources,
                Clock.System,
                listingAsks,
                eventsRepo,
                trailsRepo,
                clubGoals,
                goalsRepo,
                vouches,
                PhotoReminderSetting(database),
            )
        }) {
            assertEquals(ClubAction.InviteOnly, awaitUntil { it.view != null }.action)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aMemberLeaves() = runTest {
        club = fakeClubView(roles = listOf("moderator", "member"))
        val repository = clubs()
        presenterTestOf({
            ClubPresenter(
                ClubScreen("did:plc:lonepeak"),
                FakeNavigator(ClubScreen("x")),
                repository,
                auth,
                feed,
                activities,
                prefs,
                stats,
                discussions,
                signIn,
                embedSources,
                Clock.System,
                listingAsks,
                eventsRepo,
                trailsRepo,
                clubGoals,
                goalsRepo,
                vouches,
                PhotoReminderSetting(database),
            )
        }) {
            val loaded = awaitUntil { it.view != null }
            assertEquals(ClubAction.Member, loaded.action)
            assertTrue(loaded.canManage, "a moderator manages")
            loaded.eventSink(ClubEvent.Leave)
            val left = awaitUntil { it.joined == false }
            assertEquals(ClubAction.Request, left.action)
            assertFalse(left.canManage)
            assertEquals(listOf("leaveGroup"), hostCalls)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aFailedJoinSaysSoAndKeepsTheAction() = runTest {
        // Without rules, so Join joins at once rather than opening the rules sheet (clubs/club-moderation).
        club = fakeClubView(policy = "open").copy(rules = emptyList())
        failingHost = true
        val repository = clubs()
        presenterTestOf({
            ClubPresenter(
                ClubScreen("did:plc:lonepeak"),
                FakeNavigator(ClubScreen("x")),
                repository,
                auth,
                feed,
                activities,
                prefs,
                stats,
                discussions,
                signIn,
                embedSources,
                Clock.System,
                listingAsks,
                eventsRepo,
                trailsRepo,
                clubGoals,
                goalsRepo,
                vouches,
                PhotoReminderSetting(database),
            )
        }) {
            val loaded = awaitUntil { it.view != null }
            loaded.eventSink(ClubEvent.Join)
            val failed = awaitUntil { it.error != null }
            assertEquals(UiError.Kind.JoinClub, failed.error?.kind)
            assertEquals(ClubAction.Join, failed.action)
            failed.eventSink(ClubEvent.DismissError)
            assertNull(awaitUntil { it.error == null }.error)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aRequestedClubIsListedAsPending() = runTest {
        val repository = clubs()
        // Not one of the athlete's own clubs, which `getClubs` lists.
        repository.requestJoin(Did("did:plc:dirt"))
        clubViews = listOf(fakeClub().copy(did = Did("did:plc:dirt"), displayName = "Draper Dirt"))
        presenterTestOf({ ClubsHomePresenter(FakeNavigator(ClubsHomeScreen), repository, eventsRepo, auth) }) {
            assertEquals(listOf("Draper Dirt"), awaitUntil { it.requested.isNotEmpty() }.requested.map { it.displayName })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun invitePeopleMarksMembersAndNeedsASessionAsTheClub() = runTest {
        val repository = clubs()
        val athletes = AthleteSearchRepository(signedInTestSession(http).clients)
        val screen = ClubInvitePeopleScreen("did:plc:lonepeak")
        presenterTestOf({ ClubInvitePeoplePresenter(screen, FakeNavigator(screen), repository, athletes, profiles, signIn) }) {
            val blank = awaitUntil { !it.canInvite && it.clubName != null }
            assertEquals("Lone Peak Riders", blank.clubName, "the bar names the club")
            assertFalse(blank.searching, "nothing typed lists the athlete's follows")
            blank.query.edit { append("da") }
            val found = awaitUntil { it.results.items.size == 2 && it.members.isNotEmpty() }
            assertTrue(found.searching)
            // Bob stays in the list, marked as a member, so the list doesn't change under the athlete (design D6).
            val (bob, dana) = found.results.items
            assertEquals(ClubInviteAction.Member, found.action(bob))
            assertEquals(ClubInviteAction.Invite, found.action(dana))
            found.eventSink(ClubInvitePeopleEvent.Invite("did:plc:dana"))
            assertEquals(UiError.Kind.ClubSessionMissing, awaitUntil { it.error != null }.error?.kind)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun invitePeopleSaysWhoCantReceiveAnInviteYet() = runTest {
        withInboxes = setOf("did:plc:bob")
        val repository = clubs()
        val athletes = AthleteSearchRepository(signedInTestSession(http).clients)
        val screen = ClubInvitePeopleScreen("did:plc:lonepeak")
        presenterTestOf({ ClubInvitePeoplePresenter(screen, FakeNavigator(screen), repository, athletes, profiles, signIn) }) {
            awaitUntil { it.clubName != null }.query.edit { append("da") }
            val found = awaitUntil { it.results.items.size == 2 && it.noInbox.isNotEmpty() && it.members.isNotEmpty() }
            val (bob, dana) = found.results.items
            // Dana never opened Clubs; Bob is a member, which shows over it.
            assertEquals(ClubInviteAction.NoInbox, found.action(dana))
            assertEquals(ClubInviteAction.Member, found.action(bob))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun invitePeopleOffersInviteWhenTheAppViewCantSayWhoHasAnInbox() = runTest {
        withInboxes = null
        val repository = clubs()
        val athletes = AthleteSearchRepository(signedInTestSession(http).clients)
        val screen = ClubInvitePeopleScreen("did:plc:lonepeak")
        presenterTestOf({ ClubInvitePeoplePresenter(screen, FakeNavigator(screen), repository, athletes, profiles, signIn) }) {
            awaitUntil { it.clubName != null }.query.edit { append("da") }
            val found = awaitUntil { it.results.items.size == 2 && it.members.isNotEmpty() }
            assertTrue(found.noInbox.isEmpty())
            assertEquals(ClubInviteAction.Invite, found.action(found.results.items[1]))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aFailedInviteSearchSaysWhyAndRetries() = runTest {
        failingSearch = true
        val repository = clubs()
        val athletes = AthleteSearchRepository(signedInTestSession(http).clients)
        val screen = ClubInvitePeopleScreen("did:plc:lonepeak")
        presenterTestOf({ ClubInvitePeoplePresenter(screen, FakeNavigator(screen), repository, athletes, profiles, signIn) }) {
            val blank = awaitUntil { !it.canInvite }
            blank.query.edit { append("da") }
            val failed = awaitUntil { it.results.refresh is LoadStatus.Failed }
            assertTrue(failed.results.items.isEmpty())
            failingSearch = false
            failed.eventSink(ClubInvitePeopleEvent.Retry)
            assertEquals(listOf("Bob", "Dana"), awaitUntil { it.results.items.isNotEmpty() }.results.items.map { it.displayName })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aRefusedSaveShowsTheEarlierPolicyAndSaysWhy() = runTest {
        club = fakeClubView(roles = listOf("owner", "member"))
        val repository = clubs()
        val screen = ClubSettingsScreen("did:plc:lonepeak")
        presenterTestOf({ ClubSettingsPresenter(screen, FakeNavigator(screen), repository, discussions, moderation, signIn, vouches) }) {
            val loaded = awaitUntil { it.view != null }
            assertEquals("approval", loaded.joinPolicy)
            loaded.eventSink(ClubSettingsEvent.JoinPolicyChanged("open"))
            val failed = awaitUntil { it.error != null }
            assertEquals(UiError.Kind.ClubSessionMissing, failed.error?.kind, "no session as the club on this device")
            assertEquals("approval", failed.joinPolicy, "the earlier policy stays shown")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun turningAppAccessOffWarnsFirstAndSavesNothingWhenCancelled() = runTest {
        club = fakeClubView(roles = listOf("owner", "member"))
        val repository = clubs()
        val screen = ClubSettingsScreen("did:plc:lonepeak")
        presenterTestOf({ ClubSettingsPresenter(screen, FakeNavigator(screen), repository, discussions, moderation, signIn, vouches) }) {
            val loaded = awaitUntil { it.view != null }
            loaded.eventSink(ClubSettingsEvent.AppAccessChanged(false))
            val warned = awaitUntil { it.confirmingAppAccessOff }
            assertTrue(warned.appAccess, "still on while the warning is up")
            warned.eventSink(ClubSettingsEvent.CancelAppAccessOff)
            val cancelled = awaitUntil { !it.confirmingAppAccessOff }
            assertTrue(cancelled.appAccess)
            assertEquals(emptyList(), hostCalls, "nothing saved")
            cancelled.eventSink(ClubSettingsEvent.AppAccessChanged(false))
            awaitUntil { it.confirmingAppAccessOff }.eventSink(ClubSettingsEvent.ConfirmAppAccessOff)
            // With no session as the club here, the save is refused and the switch goes back on.
            val refused = awaitUntil { it.error != null }
            assertTrue(refused.appAccess)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun editingARuleFillsTheFieldsAndCancellingClearsThem() = runTest {
        club = fakeClubView(roles = listOf("owner", "member"))
        val repository = clubs()
        val screen = ClubSettingsScreen("did:plc:lonepeak")
        presenterTestOf({ ClubSettingsPresenter(screen, FakeNavigator(screen), repository, discussions, moderation, signIn, vouches) }) {
            awaitUntil { it.view != null }.eventSink(ClubSettingsEvent.EditRule("r2"))
            val editing = awaitUntil { it.editingRule == "r2" }
            assertEquals("Lights after dusk", editing.ruleTitle.text.toString())
            assertEquals("Front and rear.", editing.ruleText.text.toString())
            editing.eventSink(ClubSettingsEvent.CancelRuleEdit)
            val cancelled = awaitUntil { it.editingRule == null }
            assertEquals("", cancelled.ruleTitle.text.toString())
            assertEquals(listOf("No drop", "Lights after dusk"), cancelled.rules.map { it.title }, "nothing changed")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun editProfileAsksForTheClubsSignInWhenItsSessionCantUploadPhotos() = runTest {
        club = fakeClubView(roles = listOf("owner", "member"))
        val repository = clubs()
        val screen = EditClubProfileScreen("did:plc:lonepeak")
        actAsClub(AppScopes.CLUB_SCOPE.replace(" ${AppScopes.CLUB_PHOTO_SCOPE}", ""))
        presenterTestOf({ EditClubProfilePresenter(screen, FakeNavigator(screen), repository, signIn) }) {
            awaitUntil { it.needsClubSignIn }.eventSink(CreateClubEvent.SignInAsClub)
            awaitUntil { it.signingIn || it.error != null }
            cancelAndIgnoreRemainingEvents()
        }
        actAsClub(AppScopes.CLUB_SCOPE)
        presenterTestOf({ EditClubProfilePresenter(screen, FakeNavigator(screen), repository, signIn) }) {
            assertFalse(awaitUntil { it.loaded || it.loadError != null }.needsClubSignIn)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aRefusedVisibilityChangeGoesBackAndEditProfileOpensTheEditor() = runTest {
        club = fakeClubView(roles = listOf("owner", "member"))
        val repository = clubs()
        val screen = ClubSettingsScreen("did:plc:lonepeak")
        val navigator = FakeNavigator(screen)
        presenterTestOf({ ClubSettingsPresenter(screen, navigator, repository, discussions, moderation, signIn, vouches) }) {
            val loaded = awaitUntil { it.view != null }
            val before = loaded.visibility
            val other = loaded.visibilities.first { it != before }
            loaded.eventSink(ClubSettingsEvent.VisibilityChanged(other))
            // With no session as the club here, the save is refused and the choice goes back.
            assertEquals(before, awaitUntil { it.error != null }.visibility)
            loaded.eventSink(ClubSettingsEvent.EditProfile)
            assertEquals(EditClubProfileScreen("did:plc:lonepeak"), navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun showingMembersIsAnOwnersChoiceForAPublicClubAndGoesBackWhenRefused() = runTest {
        club = fakeClubView(roles = listOf("owner", "member"), showsMembers = true)
        val repository = clubs()
        val screen = ClubSettingsScreen("did:plc:lonepeak")
        presenterTestOf({ ClubSettingsPresenter(screen, FakeNavigator(screen), repository, discussions, moderation, signIn, vouches) }) {
            val loaded = awaitUntil { it.view != null }
            assertTrue(loaded.offersMembersShown)
            assertTrue(loaded.membersShown, "as the AppView serves it")
            loaded.eventSink(ClubSettingsEvent.MembersShownChanged(false))
            // With no session as the club here, the save is refused and the switch goes back.
            val failed = awaitUntil { it.error != null }
            assertEquals(UiError.Kind.ClubSessionMissing, failed.error?.kind)
            assertTrue(failed.membersShown)
            cancelAndIgnoreRemainingEvents()
        }
        club = fakeClubView(roles = listOf("owner", "member")).let { it.copy(basic = it.basic.copy(visibility = ClubVisibility.PRIVATE)) }
        val private = clubs()
        presenterTestOf({ ClubSettingsPresenter(screen, FakeNavigator(screen), private, discussions, moderation, signIn, vouches) }) {
            assertFalse(awaitUntil { it.view != null }.offersMembersShown, "a Private club never shows its members")
            cancelAndIgnoreRemainingEvents()
        }
        club = fakeClubView(roles = listOf("admin", "member"), showsMembers = true)
        val asAdmin = clubs()
        presenterTestOf({ ClubSettingsPresenter(screen, FakeNavigator(screen), asAdmin, discussions, moderation, signIn, vouches) }) {
            assertFalse(awaitUntil { it.view != null }.offersMembersShown, "owners only")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun createOffersShowingMembersUntilPrivateIsChosen() = runTest {
        val repository = clubs()
        presenterTestOf({ CreateClubPresenter(FakeNavigator(CreateClubScreen), repository) }) {
            val blank = awaitUntil { it.domain != null }
            assertTrue(blank.offersMembersShown)
            assertFalse(blank.membersShown, "off by default")
            blank.eventSink(CreateClubEvent.MembersShownChanged(true))
            val shown = awaitUntil { it.membersShown }
            shown.eventSink(CreateClubEvent.VisibilityChanged(ClubVisibility.PRIVATE))
            assertFalse(awaitUntil { it.visibility == ClubVisibility.PRIVATE }.offersMembersShown)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun unlistedNeedsAProfileToMarkIt() = runTest {
        // A club made in another app, with no profile (so no sports) yet.
        club = fakeClubView(roles = listOf("owner", "member")).let { it.copy(basic = it.basic.copy(sports = emptyList())) }
        val repository = clubs()
        val screen = ClubSettingsScreen("did:plc:lonepeak")
        presenterTestOf({ ClubSettingsPresenter(screen, FakeNavigator(screen), repository, discussions, moderation, signIn, vouches) }) {
            val options = awaitUntil { it.view != null }.visibilityOptions
            assertEquals(ClubSettingsTexts.unlistedNeedsProfile, options.single { it.key == ClubVisibility.UNLISTED }.unavailable)
            assertTrue(options.filter { it.key != ClubVisibility.UNLISTED }.all { it.unavailable == null })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun withoutASessionAsTheClubManageClubOffersSigningInAsIt() = runTest {
        club = fakeClubView(roles = listOf("admin", "member"))
        val repository = clubs()
        val screen = ClubSettingsScreen("did:plc:lonepeak")
        presenterTestOf({ ClubSettingsPresenter(screen, FakeNavigator(screen), repository, discussions, moderation, signIn, vouches) }) {
            val loaded = awaitUntil { it.view != null && !it.canAct }
            loaded.eventSink(ClubSettingsEvent.SignInAsClub)
            assertTrue(awaitUntil { it.signingIn && opened.isNotEmpty() }.signingIn, "waits on the browser")
            assertTrue(opened.single().startsWith("https://auth.test/oauth/authorize?"), "the club's host's sign-in opens")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun anOwnerDeletesTheClubAfterConfirmingAndGoesBackToClubs() = runTest {
        club = fakeClubView(roles = listOf("owner", "member"))
        val repository = clubs()
        val screen = ClubSettingsScreen("did:plc:lonepeak")
        val navigator = FakeNavigator(ClubsHomeScreen, ClubScreen("did:plc:lonepeak"), screen)
        presenterTestOf({ ClubSettingsPresenter(screen, navigator, repository, discussions, moderation, signIn, vouches) }) {
            val loaded = awaitUntil { it.view != null }
            assertTrue(loaded.canDelete, "an owner may delete without a session as the club")
            loaded.eventSink(ClubSettingsEvent.AskDelete)
            awaitUntil { it.confirmingDelete }.eventSink(ClubSettingsEvent.ConfirmDelete)
            assertEquals(screen, navigator.awaitPop().poppedScreen)
            assertEquals(ClubScreen("did:plc:lonepeak"), navigator.awaitPop().poppedScreen, "the club's page is gone too")
            assertEquals(listOf("deleteGroup"), hostCalls.filter { it == "deleteGroup" })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun ownersAndAdminsChooseBetweenPeopleAndClubAndModeratorsSeePeopleAlone() = runTest {
        club = fakeClubView(roles = listOf("owner", "member"))
        val repository = clubs()
        val screen = ClubSettingsScreen("did:plc:lonepeak")
        presenterTestOf({ ClubSettingsPresenter(screen, FakeNavigator(screen), repository, discussions, moderation, signIn, vouches) }) {
            val loaded = awaitUntil { it.view != null }
            assertTrue(loaded.offersParts)
            assertEquals(ClubSettingsPart.People, loaded.shownPart, "opens on People")
            loaded.eventSink(ClubSettingsEvent.ViewChosen(ClubSettingsPart.Club))
            assertEquals(ClubSettingsPart.Club, awaitUntil { it.part == ClubSettingsPart.Club }.shownPart)
            cancelAndIgnoreRemainingEvents()
        }
        club = fakeClubView(roles = listOf("moderator", "member"))
        val asModerator = clubs()
        presenterTestOf({ ClubSettingsPresenter(screen, FakeNavigator(screen), asModerator, discussions, moderation, signIn, vouches) }) {
            val loaded = awaitUntil { it.view != null }
            assertFalse(loaded.offersParts, "no control above People")
            loaded.eventSink(ClubSettingsEvent.ViewChosen(ClubSettingsPart.Club))
            testScheduler.runCurrent()
            assertEquals(ClubSettingsPart.People, expectMostRecentItem().shownPart, "a moderator never sees Club")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aFailedSaveSaysWhyUnderItsArea() = runTest {
        club = fakeClubView(roles = listOf("owner", "member"))
        val repository = clubs()
        val screen = ClubSettingsScreen("did:plc:lonepeak")
        presenterTestOf({ ClubSettingsPresenter(screen, FakeNavigator(screen), repository, discussions, moderation, signIn, vouches) }) {
            val loaded = awaitUntil { it.view != null }
            loaded.eventSink(ClubSettingsEvent.JoinPolicyChanged("open"))
            val failed = awaitUntil { it.error != null }
            assertEquals(ClubSettingsArea.Access, failed.errorArea)
            assertNotNull(failed.errorIn(ClubSettingsArea.Access))
            assertNull(failed.errorIn(ClubSettingsArea.Rules), "only under the area that failed")
            assertNull(failed.pageError, "not at the top of the page")
            assertEquals("approval", failed.joinPolicy, "the earlier value stays shown")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun theRuleSheetOpensEmptyForANewRuleAndSavesNothingBlank() = runTest {
        club = fakeClubView(roles = listOf("owner", "member"))
        val repository = clubs()
        val screen = ClubSettingsScreen("did:plc:lonepeak")
        presenterTestOf({ ClubSettingsPresenter(screen, FakeNavigator(screen), repository, discussions, moderation, signIn, vouches) }) {
            awaitUntil { it.view != null }.eventSink(ClubSettingsEvent.NewRule)
            val open = awaitUntil { it.ruleSheetOpen }
            assertNull(open.editingRule)
            assertEquals("", open.ruleTitle.text.toString())
            assertFalse(open.canSaveRule, "a rule needs a title")
            // A blank rule isn't saved: the sheet stays, and the cancel below finds the rules unchanged.
            open.eventSink(ClubSettingsEvent.SaveRule)
            open.eventSink(ClubSettingsEvent.CancelRuleEdit)
            val closed = awaitUntil { !it.ruleSheetOpen }
            assertEquals(listOf("No drop", "Lights after dusk"), closed.rules.map { it.title }, "nothing changed")
            closed.eventSink(ClubSettingsEvent.EditRule("r2"))
            assertEquals("Lights after dusk", awaitUntil { it.ruleSheetOpen }.ruleTitle.text.toString(), "editing opens the sheet filled")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun invitePeopleOpensFromManageClubAndHandOverAsksForSomeone() = runTest {
        club = fakeClubView(roles = listOf("owner", "member"))
        val repository = clubs()
        val screen = ClubSettingsScreen("did:plc:lonepeak")
        val navigator = FakeNavigator(screen)
        presenterTestOf({ ClubSettingsPresenter(screen, navigator, repository, discussions, moderation, signIn, vouches) }) {
            val loaded = awaitUntil { it.view != null }
            loaded.eventSink(ClubSettingsEvent.InvitePeople)
            assertEquals(ClubInvitePeopleScreen("did:plc:lonepeak"), navigator.awaitNextScreen())
            loaded.eventSink(ClubSettingsEvent.AskHandOver)
            val choosing = awaitUntil { it.choosingHandOver }
            choosing.eventSink(ClubSettingsEvent.CancelHandOver)
            assertFalse(awaitUntil { !it.choosingHandOver }.choosingHandOver)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun withASessionAsTheClubRequestsAreApprovedAndDeclined() = runTest {
        club = fakeClubView(roles = listOf("owner", "member"))
        val repository = clubs()
        actAsClub()
        val screen = ClubSettingsScreen("did:plc:lonepeak")
        presenterTestOf({ ClubSettingsPresenter(screen, FakeNavigator(screen), repository, discussions, moderation, signIn, vouches) }) {
            val loaded = awaitUntil { it.canAct && it.requests.isNotEmpty() }
            assertEquals(listOf("did:plc:dana"), loaded.requests.map { it.requester.did.value })
            loaded.eventSink(ClubSettingsEvent.Deny("did:plc:dana"))
            assertTrue(awaitUntil { it.requests.isEmpty() }.requests.isEmpty(), "the card goes once declined")
            assertEquals(listOf("denyJoinRequest"), hostCalls.filter { it == "denyJoinRequest" })
            cancelAndIgnoreRemainingEvents()
        }
        presenterTestOf({ ClubSettingsPresenter(screen, FakeNavigator(screen), repository, discussions, moderation, signIn, vouches) }) {
            val loaded = awaitUntil { it.canAct && it.requests.isNotEmpty() }
            loaded.eventSink(ClubSettingsEvent.Approve("did:plc:dana"))
            assertTrue(awaitUntil { it.requests.isEmpty() }.requests.isEmpty(), "the card goes once approved")
            assertTrue("putRecord" in hostCalls, "the membership is written as the club")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun withASessionAsTheClubAnInviteIsRevoked() = runTest {
        club = fakeClubView(roles = listOf("owner", "member"))
        val repository = clubs()
        actAsClub()
        val sent =
            SentClubInvite(
                ProfileViewBasic(did = Did("did:plc:frank"), handle = Handle("frank.test"), displayName = "Frank"),
                "3linv1",
                Clock.System.now(),
            )
        database
            .keyValue()
            .put(
                KeyValueEntity(
                    "club_invites_sent.${repository.athlete.value}.did:plc:lonepeak",
                    AtJson.encodeToString(ListSerializer(SentClubInvite.serializer()), listOf(sent)),
                ),
            )
        val screen = ClubSettingsScreen("did:plc:lonepeak")
        presenterTestOf({ ClubSettingsPresenter(screen, FakeNavigator(screen), repository, discussions, moderation, signIn, vouches) }) {
            val loaded = awaitUntil { it.invites.isNotEmpty() }
            loaded.eventSink(ClubSettingsEvent.Revoke("did:plc:frank"))
            val revoked = awaitUntil { it.invites.isEmpty() }
            assertTrue(revoked.revoking.isEmpty())
            assertEquals(listOf("deleteRecord"), hostCalls.filter { it == "deleteRecord" })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aFailedLoadSaysSo() = runTest {
        failing = true
        val repository = clubs()
        presenterTestOf({ ClubsHomePresenter(FakeNavigator(ClubsHomeScreen), repository, eventsRepo, auth) }) {
            assertNotNull(awaitUntil { it.content.errorOrNull != null }.content.errorOrNull)
        }
    }

    private companion object {
        /** The cursor of the fake's second `getMembers` page. */
        const val UNKNOWN_CLUB = "nobody.test"
        const val SECOND_MEMBERS_PAGE = "p2"

        val json = headersOf(HttpHeaders.ContentType, "application/json")

        /** A line starting in the classic polyline example's first point. */
        const val DRAPER_LINE = "_p~iF~ps|U_ulLnnqC_mqNvxq`@"

        /** A space credential the client can read the expiry of; nothing checks its signature here. */
        fun credential(): String {
            val b64 = java.util.Base64.getUrlEncoder().withoutPadding()
            val now = Clock.System.now().epochSeconds
            return b64.encodeToString("""{"alg":"ES256K"}""".toByteArray()) +
                "." +
                b64.encodeToString("""{"iat":$now,"exp":${now + 60}}""".toByteArray()) +
                ".c2ln"
        }

        fun fakeClub() =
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

        val members =
            listOf(
                ClubMemberView(
                    ProfileViewBasic(did = Did("did:plc:bob"), handle = Handle("bob.test"), displayName = "Bob"),
                    roles = listOf("member"),
                ),
            )

        fun fakeClubView(policy: String = "approval", roles: List<String>? = null, showsMembers: Boolean = false) =
            ClubView(
                fakeClub().copy(joinPolicy = policy, viewer = roles?.let { ClubViewerState(member = true, roles = it) }),
                memberListVisibility = if (showsMembers) ClubMemberListVisibility.ANYONE else ClubMemberListVisibility.MEMBERS,
                rules =
                    listOf(
                        ClubRuleView("r1", title = "No drop", text = "We regroup."),
                        ClubRuleView("r2", title = "Lights after dusk", text = "Front and rear."),
                    ),
            )
    }

    @Test
    fun aLeagueClubOffersItsTeamsTabWhichLoadsOnlyOnceChosen() = runTest {
        club =
            fakeClubView(roles = listOf("member")).let {
                it.copy(basic = it.basic.copy(kind = ClubKind.LEAGUE), vouched = VouchedCount(count = 3, relation = VouchRelation.TEAM))
            }
        val repository = clubs()
        val navigator = FakeNavigator(ClubScreen("did:plc:lonepeak"))
        presenterTestOf({
            ClubPresenter(
                ClubScreen("did:plc:lonepeak"),
                navigator,
                repository,
                auth,
                feed,
                activities,
                prefs,
                stats,
                discussions,
                signIn,
                embedSources,
                Clock.System,
                listingAsks,
                eventsRepo,
                trailsRepo,
                clubGoals,
                goalsRepo,
                vouches,
                PhotoReminderSetting(database),
            )
        }) {
            val loaded = awaitUntil { it.view != null }
            assertTrue(ClubTab.Members in loaded.tabs)
            assertEquals(VouchTexts.tab(VouchedCount(count = 3, relation = VouchRelation.TEAM)), loaded.tabLabel(ClubTab.Members))
            assertTrue(vouchedAsked.isEmpty(), "nothing loads until the tab is chosen")
            loaded.eventSink(ClubEvent.SelectTab(ClubTab.Members))
            val shown = awaitUntil { it.organizations.items.isNotEmpty() }
            assertEquals(listOf("did:plc:lonepeak"), vouchedAsked.distinct())
            shown.eventSink(ClubEvent.OpenOrganization("did:plc:pcc", isClub = true))
            assertEquals(ClubScreen("did:plc:pcc"), navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aClubThatVouchesForNoneHasNoMembersTab() = runTest {
        club = fakeClubView(roles = listOf("member"))
        val repository = clubs()
        presenterTestOf({
            ClubPresenter(
                ClubScreen("did:plc:lonepeak"),
                FakeNavigator(ClubScreen("x")),
                repository,
                auth,
                feed,
                activities,
                prefs,
                stats,
                discussions,
                signIn,
                embedSources,
                Clock.System,
                listingAsks,
                eventsRepo,
                trailsRepo,
                clubGoals,
                goalsRepo,
                vouches,
                PhotoReminderSetting(database),
            )
        }) {
            assertFalse(ClubTab.Members in awaitUntil { it.view != null }.tabs)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun manageClubOffersVerifiedOrganizationsOnlyWithAScope() = runTest {
        club = fakeClubView(roles = listOf("owner", "member")).let { it.copy(basic = it.basic.copy(kind = ClubKind.LEAGUE)) }
        vouchScope = VouchScope(root = Did("did:plc:nica"), rootName = "NICA", kinds = listOf(OrganizationKind.TEAM))
        val repository = clubs()
        val screen = ClubSettingsScreen("did:plc:lonepeak")
        val navigator = FakeNavigator(screen)
        presenterTestOf({ ClubSettingsPresenter(screen, navigator, repository, discussions, moderation, signIn, vouches) }) {
            val offered = awaitUntil { it.offersVerifiedOrganizations }
            offered.eventSink(ClubSettingsEvent.OpenVerifiedOrganizations)
            assertEquals(VerifiedOrganizationsScreen(club.basic.did.value), navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** The host lets only a club's owners write its public repo, where its vouches are. */
    @Test
    fun manageClubHidesVerifiedOrganizationsFromAnAdmin() = runTest {
        club = fakeClubView(roles = listOf("admin", "member")).let { it.copy(basic = it.basic.copy(kind = ClubKind.LEAGUE)) }
        vouchScope = VouchScope(root = Did("did:plc:nica"), rootName = "NICA", kinds = listOf(OrganizationKind.TEAM))
        val repository = clubs()
        val screen = ClubSettingsScreen("did:plc:lonepeak")
        presenterTestOf({ ClubSettingsPresenter(screen, FakeNavigator(screen), repository, discussions, moderation, signIn, vouches) }) {
            val loaded = awaitUntil { it.view != null && it.vouchScope != null }
            assertTrue(loaded.canEditClub)
            assertFalse(loaded.offersVerifiedOrganizations)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun manageClubHidesVerifiedOrganizationsWithoutAScope() = runTest {
        club = fakeClubView(roles = listOf("owner", "member")).let { it.copy(basic = it.basic.copy(kind = ClubKind.LEAGUE)) }
        val repository = clubs()
        val screen = ClubSettingsScreen("did:plc:lonepeak")
        presenterTestOf({ ClubSettingsPresenter(screen, FakeNavigator(screen), repository, discussions, moderation, signIn, vouches) }) {
            // The page's other reads (requests, reports) settle after it loads; none of them offers the row without a scope.
            val loaded = awaitUntil { it.view != null }
            assertFalse(loaded.offersVerifiedOrganizations)
            testScheduler.runCurrent()
            assertTrue(
                cancelAndConsumeRemainingEvents().none { (it as? app.cash.turbine.Event.Item)?.value?.offersVerifiedOrganizations == true },
            )
        }
    }

    @Test
    fun statsLoadOnlyOnStatsAndFollowTheChosenPeriod() = runTest {
        club = fakeClubView(roles = listOf("member"))
        val repository = clubs()
        presenterTestOf({
            ClubPresenter(
                ClubScreen("did:plc:lonepeak"),
                FakeNavigator(ClubScreen("x")),
                repository,
                auth,
                feed,
                activities,
                prefs,
                stats,
                discussions,
                signIn,
                embedSources,
                Clock.System,
                listingAsks,
                eventsRepo,
                trailsRepo,
                clubGoals,
                goalsRepo,
                vouches,
                PhotoReminderSetting(database),
            )
        }) {
            val loaded = awaitUntil { it.content.hasLoaded }
            // This week's totals load beside the feed for the This week card (design D3); the board waits for Stats.
            assertTrue(queries.none { GetClubLeaderboard.method.nsid in it }, "the board isn't asked for until Stats is shown")
            loaded.eventSink(ClubEvent.SelectTab(ClubTab.Stats))
            val shown = awaitUntil { it.statsContent != null && it.board.items.isNotEmpty() }
            assertEquals(42_000, shown.statsContent?.total?.distance)
            assertEquals(ClubRankBy.DISTANCE, shown.rankBy)
            assertTrue(queries.any { GetClubLeaderboard.method.nsid in it && "rankBy=distance" in it && "sport=run" in it })
            shown.eventSink(ClubEvent.SelectStatsPeriod(ClubStatsPeriod.THIS_MONTH))
            awaitUntil { it.statsContent?.period == ClubStatsPeriod.THIS_MONTH && it.board.items.isNotEmpty() }
            // The old board stays on screen until the new one answers, so the new period's request may not have gone out yet.
            awaitSettled { queries.any { GetClubLeaderboard.method.nsid in it && "period=thisMonth" in it } }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun failedStatsSayWhyAndLoadAgainOnRetry() = runTest {
        club = fakeClubView(roles = listOf("member"))
        val repository = clubs()
        failingStats = true
        presenterTestOf({
            ClubPresenter(
                ClubScreen("did:plc:lonepeak"),
                FakeNavigator(ClubScreen("x")),
                repository,
                auth,
                feed,
                activities,
                prefs,
                stats,
                discussions,
                signIn,
                embedSources,
                Clock.System,
                listingAsks,
                eventsRepo,
                trailsRepo,
                clubGoals,
                goalsRepo,
                vouches,
                PhotoReminderSetting(database),
            )
        }) {
            awaitUntil { it.content.hasLoaded }.eventSink(ClubEvent.SelectTab(ClubTab.Stats))
            val failed = awaitUntil { it.stats.errorOrNull != null }
            failingStats = false
            failed.eventSink(ClubEvent.RetryStats)
            awaitUntil { it.statsContent != null }
        }
    }

    @Test
    fun leavingThisClubsStatsShowsAtOnceAndIsQueuedToUpload() = runTest {
        club = fakeClubView(roles = listOf("member"))
        val repository = clubs()
        presenterTestOf({
            ClubPresenter(
                ClubScreen("did:plc:lonepeak"),
                FakeNavigator(ClubScreen("x")),
                repository,
                auth,
                feed,
                activities,
                prefs,
                stats,
                discussions,
                signIn,
                embedSources,
                Clock.System,
                listingAsks,
                eventsRepo,
                trailsRepo,
                clubGoals,
                goalsRepo,
                vouches,
                PhotoReminderSetting(database),
            )
        }) {
            val member = awaitUntil { it.listedHere == true }
            member.eventSink(ClubEvent.SetListedHere(false))
            val left = awaitUntil { it.listedHere == false }
            assertNull(left.error)
            // The state is optimistic: the write behind it lands off the test scheduler.
            awaitSettled { prefs.waiting.first() }
            cancelAndIgnoreRemainingEvents()
        }
    }

    // Club discussions (clubs/club-discussions).

    private fun thread(rkey: String, author: String = "did:plc:bob", pin: String? = null) =
        ClubThreadView(
            uri = AtUri.of(Did(author), Nsid.CLUB_THREAD, rkey),
            cid = Cid("bafyrei$rkey"),
            club = Did("did:plc:lonepeak"),
            author = ProfileViewBasic(did = Did(author), handle = Handle("${author.substringAfterLast(':')}.test")),
            title = "Thread $rkey",
            createdAt = Clock.System.now() - 2.hours,
            indexedAt = Clock.System.now() - 2.hours,
            lastActivity = Clock.System.now() - 1.hours,
            text = "Text of $rkey",
            pin = pin,
        )

    @Composable
    private fun clubPage(repository: ClubRepository, tab: ClubTab? = null) =
        ClubPresenter(
            ClubScreen("did:plc:lonepeak", tab),
            FakeNavigator(ClubScreen("x")),
            repository,
            auth,
            feed,
            activities,
            prefs,
            stats,
            discussions,
            signIn,
            embedSources,
            Clock.System,
            listingAsks,
            eventsRepo,
            trailsRepo,
            clubGoals,
            goalsRepo,
            vouches,
            PhotoReminderSetting(database),
        )

    @Test
    fun membersAreOfferedEveryViewAndOutsidersOfAPublicClubOnlyEvents() = runTest {
        club = fakeClubView(roles = listOf("member"))
        val repository = clubs()
        presenterTestOf({ clubPage(repository) }) {
            val loaded = awaitUntil { it.content.hasLoaded }
            assertEquals(listOf(ClubTab.Feed, ClubTab.Events, ClubTab.Discussions, ClubTab.Stats, ClubTab.About), loaded.tabs)
            cancelAndIgnoreRemainingEvents()
        }
        club = fakeClubView()
        presenterTestOf({ clubPage(repository) }) {
            val loaded = awaitUntil { it.content.hasLoaded }
            // A Public club shows outsiders its events (clubs/club-events), never its discussions or stats.
            assertEquals(listOf(ClubTab.Events, ClubTab.About), loaded.tabs)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun theControlCountsNewThreadsUntilDiscussionsOpenThenMarksTheirRows() = runTest {
        club = fakeClubView(roles = listOf("member"))
        threads = listOf(thread("3ka"), thread("3kb"))
        val repository = clubs()
        presenterTestOf({ clubPage(repository) }) {
            // Never opened on this device: every thread is new.
            val counted = awaitUntil { it.unread == 2 }
            assertEquals(ClubTab.Feed, counted.tab)
            counted.eventSink(ClubEvent.SelectTab(ClubTab.Discussions))
            val opened = awaitUntil { it.tab == ClubTab.Discussions && it.newThreads.size == 2 }
            assertEquals(0, opened.unread)
            assertTrue(opened.isNew(threads[0]))
            opened.eventSink(ClubEvent.SelectTab(ClubTab.Feed))
            // Opening cleared the count: nothing has moved since.
            val back = awaitUntil { it.tab == ClubTab.Feed && it.unread == 0 }
            assertTrue(back.newThreads.isEmpty())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun onlyOwnersAndAdminsAreOfferedToTurnEventsOn() = runTest {
        eventsSpace = false
        club = fakeClubView(roles = listOf("member"))
        val repository = clubs()
        presenterTestOf({ clubPage(repository) }) {
            val off = awaitUntil { it.eventsOn == false }
            assertFalse(off.canTurnOnEvents)
            assertFalse(off.offersNewEvent)
            assertEquals(ClubEventTexts.off, off.eventsNote)
            cancelAndIgnoreRemainingEvents()
        }
        club = fakeClubView(roles = listOf("admin", "member"))
        presenterTestOf({ clubPage(repository) }) {
            val off = awaitUntil { it.eventsOn == false }
            assertTrue(off.canTurnOnEvents)
            assertEquals(ClubEventTexts.turnOnNote, off.eventsNote)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun turningEventsOnWithoutASessionAsTheClubFromAfterEventsAsksToSignInAsIt() = runTest {
        eventsSpace = false
        club = fakeClubView(roles = listOf("owner", "member"))
        val repository = clubs()
        presenterTestOf({ clubPage(repository) }) {
            awaitUntil { it.canTurnOnEvents }.eventSink(ClubEvent.TurnOnEvents)
            val asked = awaitUntil { it.eventsNeedClubSignIn }
            assertEquals(null, asked.error)
            assertEquals(false, asked.eventsOn)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun eventsLoadOnlyOnEventsAndAMemberIsOfferedNoNewEvent() = runTest {
        club = fakeClubView(roles = listOf("member"))
        upcomingEvents = listOf(event("3ke1"), event("3ke2"))
        val repository = clubs()
        presenterTestOf({ clubPage(repository) }) {
            // The This week card reads the first pages beside the feed (design D3); the Events list waits until Events is shown.
            val week = awaitUntil { it.week?.eventsKnown == true }
            assertTrue(week.events.items.isEmpty(), "the Events list waits until Events is shown")
            week.eventSink(ClubEvent.SelectTab(ClubTab.Events))
            val listed = awaitUntil { it.events.items.size == 2 }
            assertFalse(listed.offersNewEvent, "a member who isn't an organiser makes no events")
            listed.eventSink(ClubEvent.OpenSeries("tue"))
            assertEquals("tue", awaitUntil { it.openSeries != null }.openSeries?.seriesId)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Composable
    private fun eventPage(repository: ClubRepository, rkey: String, navigator: FakeNavigator = FakeNavigator(ClubScreen("x"))) =
        ClubEventPresenter(
            ClubEventScreen("did:plc:lonepeak", rkey),
            navigator,
            eventsRepo,
            repository,
            feed,
            activities,
            auth,
            signIn,
            raceOptIns,
            Clock.System,
        )

    @Test
    fun anAnswerShowsAtOnceAndIsWrittenToTheMembersCopyOfTheEventsSpace() = runTest {
        club = fakeClubView(roles = listOf("member"))
        upcomingEvents = listOf(event("3ke1"))
        val repository = clubs()
        presenterTestOf({ eventPage(repository, "3ke1") }) {
            val loaded = awaitUntil { it.content.hasLoaded && it.event != null }
            assertTrue(loaded.showsBar)
            loaded.eventSink(ClubEventEvent.Answer(RsvpAnswer.MAYBE))
            val shown = awaitUntil { it.shownAnswer != null }
            assertEquals(RsvpAnswer.MAYBE, shown.shownAnswer)
            // The write may already be done in the state that first shows the answer, and then no state follows it.
            if (shown.answering) awaitUntil { !it.answering }
            assertTrue(CalendarRsvpStatus.INTERESTED in rsvpPuts.single())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun anEventWithGroupsAsksForOneBeforeGoingAndWritesIt() = runTest {
        club = fakeClubView(roles = listOf("member"))
        upcomingEvents =
            listOf(
                event("3ke1")
                    .copy(
                        paceGroups =
                            listOf(
                                PaceGroupView("fast", name = "Fast", goingCount = 0),
                                PaceGroupView("easy", name = "Easy", goingCount = 0),
                            ),
                    ),
            )
        val repository = clubs()
        presenterTestOf({ eventPage(repository, "3ke1") }) {
            awaitUntil { it.event != null }.eventSink(ClubEventEvent.Answer(RsvpAnswer.GOING))
            val asked = awaitUntil { it.choosingGroupFor != null }
            assertEquals(RsvpAnswer.GOING, asked.choosingGroupFor)
            assertTrue(rsvpPuts.isEmpty(), "nothing is written until a group is chosen")
            asked.eventSink(ClubEventEvent.GroupChosen("easy"))
            val going = awaitUntil { it.choosingGroupFor == null && !it.answering && rsvpPuts.size == 2 }
            assertTrue(rsvpPuts.any { Nsid.CLUB_RSVP_DETAILS in it && "easy" in it })
            // The bar's chip changes the group of the answer already given.
            going.eventSink(ClubEventEvent.GroupChosen("fast"))
            assertEquals("fast", awaitUntil { it.paceGroup == "fast" && !it.answering && rsvpPuts.size == 4 }.paceGroup)
            assertTrue(rsvpPuts.last { Nsid.CLUB_RSVP_DETAILS in it }.contains("fast"))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aFailedAnswerGoesBackAndSaysSo() = runTest {
        club = fakeClubView(roles = listOf("member"))
        upcomingEvents = listOf(event("3ke1"))
        failingRsvp = true
        val repository = clubs()
        presenterTestOf({ eventPage(repository, "3ke1") }) {
            awaitUntil { it.event != null }.eventSink(ClubEventEvent.Answer(RsvpAnswer.GOING))
            val failed = awaitUntil { it.error != null }
            assertEquals(UiError.Kind.AnswerClubEvent, failed.error?.kind)
            assertEquals(null, failed.shownAnswer)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun anOrganisersDeleteWithoutASessionAsTheClubAsksToSignInAsIt() = runTest {
        club = fakeClubView(roles = listOf("owner", "member"))
        upcomingEvents = listOf(event("3ke1"))
        val repository = clubs()
        presenterTestOf({ eventPage(repository, "3ke1") }) {
            val loaded = awaitUntil { it.offersEdit }
            loaded.eventSink(ClubEventEvent.Ask(ClubEventConfirm.Delete))
            awaitUntil { it.confirm == ClubEventConfirm.Delete }.eventSink(ClubEventEvent.Confirmed(true))
            assertTrue(awaitUntil { it.needsClubSignIn }.confirm == null)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aDeletedEventSaysItIsntAvailable() = runTest {
        club = fakeClubView(roles = listOf("member"))
        val repository = clubs()
        presenterTestOf({ eventPage(repository, "3kgone") }) {
            assertTrue(awaitUntil { it.notFound }.notFound)
            cancelAndIgnoreRemainingEvents()
        }
    }

    // Races (clubs/race-events, segments/race-boards).

    /** A clock that moves with the test's virtual time, from [base], so the race page's ticks land on the window's boundaries. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun TestScope.raceClock(base: Instant) =
        object : Clock {
            override fun now(): Instant = base + testScheduler.currentTime.milliseconds
        }

    /** A race of the club's, opening [opens] after [base] and closing [closes] after it, whose viewer chose nothing yet. */
    private fun raceEvent(base: Instant, opens: Duration, closes: Duration, state: String = RaceState.UPCOMING) =
        event("3krace")
            .copy(
                name = "Corner Canyon Classic",
                startsAt = base + opens - 30.minutes,
                endsAt = base + closes,
                sportGroup = Sport.RIDE,
                seriesId = null,
                moreDates = null,
                race =
                    RaceView(
                        listOf(RaceSegmentView(segmentUri("ghost"), name = "Ghost Falls", distanceMeters = 3_200)),
                        windowStart = base + opens,
                        windowEnd = base + closes,
                        state = state,
                        listedCount = 4,
                        viewer = RaceViewerState(shownOnResults = false),
                    ),
            )

    @Composable
    private fun racePage(repository: ClubRepository, clock: Clock, navigator: FakeNavigator = FakeNavigator(ClubScreen("x"))) =
        ClubEventPresenter(
            ClubEventScreen("did:plc:lonepeak", "3krace"),
            navigator,
            eventsRepo,
            repository,
            feed,
            activities,
            auth,
            signIn,
            raceOptIns,
            clock,
        )

    @Test
    fun theRaceBandMovesOnAsTheWindowOpensAndClosesWithoutAReload() = runTest {
        club = fakeClubView(roles = listOf("member"))
        val base = Instant.parse("2026-05-16T12:00:00Z")
        upcomingEvents = listOf(raceEvent(base, opens = 2.minutes, closes = 5.minutes))
        raceBoard = GetRaceBoard.Output(emptyList(), viewer = RaceViewerState(shownOnResults = false))
        val repository = clubs()
        presenterTestOf({ racePage(repository, raceClock(base)) }) {
            val upcoming = awaitUntil { it.raceBand != null }
            assertEquals(RaceState.UPCOMING, upcoming.raceBand?.state)
            assertEquals(AppText.named("race_starts_in", AppText.count("duration_minutes", 2)), upcoming.raceBand?.title)
            assertEquals(RaceTexts.resultsOpen, upcoming.resultsNote, "results open when the race starts")
            assertTrue(raceBoardAsked.isEmpty(), "no board is read before the window opens")
            val live = awaitUntil { it.raceBand?.state == RaceState.LIVE }
            assertEquals(AppText.named("race_live_left", AppText.count("duration_minutes", 3)), live.raceBand?.title)
            awaitUntil { it.raceBoard != null }
            assertTrue(raceBoardAsked.any { "limit=3" in it }, "the Results card reads the first three")
            val results = awaitUntil { it.raceBand?.state == RaceState.RESULTS }
            assertEquals(RaceTexts.results, results.raceBand?.title)
            assertEquals(
                1,
                queries.count { it.substringBefore('?').endsWith(GetEvent.method.nsid) },
                "the band moved on with nothing reloaded",
            )
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aMemberTurnsShowMeOnAndOffUnderTheBarAndItShowsAtOnce() = runTest {
        club = fakeClubView(roles = listOf("member"))
        val base = Instant.parse("2026-05-13T12:00:00Z")
        upcomingEvents = listOf(raceEvent(base, opens = 3.days, closes = 3.days + 7.hours))
        val repository = clubs()
        presenterTestOf({ racePage(repository, raceClock(base)) }) {
            val loaded = awaitUntil { it.race != null }
            assertTrue(loaded.showsRaceSwitch, "a member is offered the choice")
            assertFalse(loaded.raceShown, "off by default, whatever their RSVP")
            loaded.eventSink(ClubEventEvent.ShowOnResults(true))
            awaitUntil { it.raceShown && !it.raceChoosing }.eventSink(ClubEventEvent.ShowOnResults(false))
            assertFalse(awaitUntil { !it.raceShown && !it.raceChoosing }.raceShown)
            assertTrue(raceOptIns.choices.value.isEmpty(), "off again, as the AppView says: nothing left over its answer")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aCancelledRaceOffersNoChoiceAndNoResults() = runTest {
        club = fakeClubView(roles = listOf("member"))
        val base = Instant.parse("2026-05-13T12:00:00Z")
        upcomingEvents =
            listOf(
                raceEvent(base, opens = 3.days, closes = 3.days + 7.hours, RaceState.CANCELLED)
                    .copy(status = CalendarEventStatus.CANCELLED),
            )
        val repository = clubs()
        presenterTestOf({ racePage(repository, raceClock(base)) }) {
            val loaded = awaitUntil { it.race != null }
            assertEquals(RaceState.CANCELLED, loaded.raceBand?.state)
            assertFalse(loaded.showsRaceSwitch)
            assertFalse(loaded.showsResults)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun allResultsAndACourseSegmentOpenTheirScreens() = runTest {
        club = fakeClubView(roles = listOf("member"))
        val base = Instant.parse("2026-05-13T12:00:00Z")
        upcomingEvents = listOf(raceEvent(base, opens = 3.days, closes = 3.days + 7.hours))
        val repository = clubs()
        val navigator = FakeNavigator(ClubScreen("x"))
        presenterTestOf({ racePage(repository, raceClock(base), navigator) }) {
            val loaded = awaitUntil { it.race != null }
            loaded.eventSink(ClubEventEvent.OpenRaceBoard)
            assertEquals(RaceBoardScreen("did:plc:lonepeak", "3krace", "Corner Canyon Classic"), navigator.awaitNextScreen())
            loaded.eventSink(ClubEventEvent.OpenSegment(segmentUri("ghost").value))
            assertEquals(SegmentScreen(segmentUri("ghost").value), navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Composable
    private fun raceBoardPage(repository: ClubRepository, navigator: FakeNavigator = FakeNavigator(ClubScreen("x"))) =
        RaceBoardPresenter(RaceBoardScreen("did:plc:lonepeak", "3krace"), navigator, raceOptIns, eventsRepo, repository, auth)

    private fun racer(rank: Int, did: String, seconds: Int) =
        RaceEntry(
            rank,
            athlete = ProfileViewBasic(Did(did), handle = Handle("${did.substringAfterLast(':')}.test")),
            finish =
                RaceFinish(
                    AtUri.of(Did(did), Nsid.FEED_ACTIVITY, "3kride$rank"),
                    startedAt = Instant.parse("2026-05-16T13:12:00Z"),
                    elapsedSeconds = seconds,
                ),
        )

    @Test
    fun theRaceBoardPinsTheViewersPlaceWithItsGapToFirst() = runTest {
        club = fakeClubView(roles = listOf("member"))
        upcomingEvents = listOf(raceEvent(Instant.parse("2026-05-16T12:00:00Z"), 1.hours, 8.hours, RaceState.RESULTS))
        val own =
            RaceFinish(
                AtUri.of(Did("did:plc:alice"), Nsid.FEED_ACTIVITY, "3kmine"),
                startedAt = Instant.parse("2026-05-16T13:20:00Z"),
                elapsedSeconds = 6_138 + 972,
            )
        raceBoard =
            GetRaceBoard.Output(
                listOf(racer(1, "did:plc:bob", 6_138), racer(2, "did:plc:carol", 6_402)),
                board = Sport.RIDE,
                boards = listOf(Sport.RIDE),
                viewer = RaceViewerState(shownOnResults = true, finish = own, rank = 12),
            )
        val repository = clubs()
        val navigator = FakeNavigator(ClubScreen("x"))
        presenterTestOf({ raceBoardPage(repository, navigator) }) {
            val loaded = awaitUntil { it.entries.items.isNotEmpty() && it.name.isNotEmpty() }
            assertEquals("Corner Canyon Classic", loaded.name, "named from its event when opened by link")
            assertEquals(12, loaded.ownPlace?.rank)
            assertEquals(AppText.named("board_gap", AppText.written("16:12")), loaded.gap)
            assertFalse(loaded.showsNotice, "shown, so no notice")
            loaded.eventSink(RaceBoardEvent.OpenActivity(loaded.entries.items[0].finish.activity))
            assertEquals(ActivityDetailScreen(loaded.entries.items[0].finish.activity.value), navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aRacerWithAFinishWhoIsntShownSeesTheNoticeAndShowMeWritesTheirChoice() = runTest {
        club = fakeClubView(roles = null)
        upcomingEvents = listOf(raceEvent(Instant.parse("2026-05-16T12:00:00Z"), 1.hours, 8.hours, RaceState.RESULTS))
        val theirs =
            RaceFinish(
                AtUri.of(Did("did:plc:alice"), Nsid.FEED_ACTIVITY, "3kmine"),
                startedAt = Instant.parse("2026-05-16T13:20:00Z"),
                elapsedSeconds = 7_110,
            )
        raceBoard =
            GetRaceBoard.Output(listOf(racer(1, "did:plc:bob", 6_138)), viewer = RaceViewerState(shownOnResults = false, finish = theirs))
        val repository = clubs()
        presenterTestOf({ raceBoardPage(repository) }) {
            val loaded = awaitUntil { it.entries.items.isNotEmpty() }
            assertTrue(loaded.showsNotice)
            assertEquals(AppText.named("race_not_shown_line", AppText.written("1:58:30")), loaded.noticeLine)
            loaded.eventSink(RaceBoardEvent.ShowMe)
            val shown = awaitUntil { it.shown && !it.choosing }
            assertFalse(shown.showsNotice, "the notice goes once they chose it")
            assertTrue(raceOptIns.choices.value.values.single().shown)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun theRaceBoardsChipsAskForTheirBoard() = runTest {
        club = fakeClubView(roles = listOf("member"))
        upcomingEvents = listOf(raceEvent(Instant.parse("2026-05-16T12:00:00Z"), 1.hours, 8.hours, RaceState.RESULTS))
        raceBoard = GetRaceBoard.Output(listOf(racer(1, "did:plc:bob", 6_138)), board = Sport.RIDE, boards = listOf(Sport.RIDE, "eBike"))
        val repository = clubs()
        presenterTestOf({ raceBoardPage(repository) }) {
            val loaded = awaitUntil { it.entries.items.isNotEmpty() && it.filters.boards.size == 2 }
            assertNotNull(loaded.filters.typeChoice, "two types to choose between")
            loaded.filters.eventSink(BoardFilterEvent.AgeGroupChanged(LeaderboardAgeGroup.FROM_45))
            awaitUntil { it.filters.ageGroup == LeaderboardAgeGroup.FROM_45 && it.entries.items.isNotEmpty() }
            loaded.filters.eventSink(BoardFilterEvent.ScopeChanged(LeaderboardScope.FOLLOWING))
            awaitUntil { it.filters.scope == LeaderboardScope.FOLLOWING && it.entries.items.isNotEmpty() }
            loaded.filters.eventSink(BoardFilterEvent.AgeGroupChanged("not-an-age"))
            assertTrue(raceBoardAsked.any { "ageGroup=45-54" in it && "scope=following" in it }, "$raceBoardAsked")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aRaceBoardsTypeShowsAsChosenWhileItsBoardLoads() = runTest {
        club = fakeClubView(roles = listOf("member"))
        upcomingEvents = listOf(raceEvent(Instant.parse("2026-05-16T12:00:00Z"), 1.hours, 8.hours, RaceState.RESULTS))
        raceBoard = GetRaceBoard.Output(listOf(racer(1, "did:plc:bob", 6_138)), board = Sport.RIDE, boards = listOf(Sport.RIDE, "eBike"))
        val repository = clubs()
        presenterTestOf({ raceBoardPage(repository) }) {
            val loaded = awaitUntil { it.entries.items.isNotEmpty() && it.filters.boards.size == 2 }
            raceBoard = raceBoard.copy(board = "eBike")
            loaded.filters.eventSink(BoardFilterEvent.BoardChanged("eBike"))
            val loading = awaitUntil { it.entries.items.isEmpty() }
            assertEquals("eBike", loading.filters.board, "the type asked for, not the last one answered")
            assertEquals(2, loading.filters.boards.size, "the types stay listed")
            assertEquals("eBike", awaitUntil { it.entries.items.isNotEmpty() }.filters.board)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aShowMeThatFailsSaysSo() = runTest {
        club = fakeClubView(roles = null)
        upcomingEvents = listOf(raceEvent(Instant.parse("2026-05-16T12:00:00Z"), 1.hours, 8.hours, RaceState.RESULTS))
        val theirs = racer(2, "did:plc:alice", 7_110).finish
        raceBoard =
            GetRaceBoard.Output(listOf(racer(1, "did:plc:bob", 6_138)), viewer = RaceViewerState(shownOnResults = false, finish = theirs))
        val repository = clubs()
        presenterTestOf({ raceBoardPage(repository) }) {
            val loaded = awaitUntil { it.entries.items.isNotEmpty() }
            // The choice can't be queued.
            database.close()
            loaded.eventSink(RaceBoardEvent.ShowMe)
            val failed = awaitUntil { it.error != null }
            assertEquals(UiError.Kind.SaveRaceChoice, failed.error?.kind)
            assertFalse(failed.refused, "signing in again wouldn't help")
            assertTrue(failed.showsNotice)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aCourseSearchSaysItFailedAndStopsSearchingWhenCleared() = runTest {
        club = fakeClubView(roles = listOf("owner", "member")).let { it.copy(basic = it.basic.copy(kind = ClubKind.RACE_ORGANIZER)) }
        failingSearch = true
        val repository = clubs()
        presenterTestOf({ eventEdit(repository) }) {
            awaitUntil { it.loaded }.fill()
            awaitUntil { it.offersRace }.eventSink(ClubEventEditEvent.RaceChanged(true))
            val race = awaitUntil { it.raceOn }
            race.courseSearch.setTextAndPlaceCursorAtEnd("gh")
            val failed = awaitUntil { it.courseSearchError != null && !it.courseSearching }
            assertEquals(UiError.Kind.SearchSegments, failed.courseSearchError?.kind)
            assertEquals(failed.courseSearchError?.let(ErrorTexts::of), failed.courseSearchNote, "not that nothing matches")
            failingSearch = false
            searchGate = CompletableDeferred()
            race.courseSearch.setTextAndPlaceCursorAtEnd("gho")
            awaitUntil { it.courseSearching && it.courseSearchError == null }
            race.courseSearch.setTextAndPlaceCursorAtEnd("")
            assertNull(awaitUntil { !it.courseSearching }.courseSearchNote)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun theRaceWindowFollowsTheEventsDateUntilMoved() = runTest {
        club = fakeClubView(roles = listOf("owner", "member")).let { it.copy(basic = it.basic.copy(kind = ClubKind.RACE_ORGANIZER)) }
        val repository = clubs()
        presenterTestOf({ eventEdit(repository) }) {
            awaitUntil { it.loaded }.fill()
            awaitUntil { it.offersRace }.eventSink(ClubEventEditEvent.RaceChanged(true))
            val race = awaitUntil { it.raceOn }
            val moved = race.date.plus(DatePeriod(days = 30))
            race.eventSink(ClubEventEditEvent.DateChanged(moved))
            assertEquals(moved, awaitUntil { it.date == moved }.windowStartDate)
            race.eventSink(ClubEventEditEvent.WindowDateChanged(end = false, date = race.date))
            assertEquals(race.date, awaitUntil { it.windowStartDate != moved }.windowStartDate, "moved by the organiser")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun thisIsARaceIsNotOfferedOutsideARaceOrganizersClub() = runTest {
        club = fakeClubView(roles = listOf("owner", "member"))
        val repository = clubs()
        presenterTestOf({ eventEdit(repository) }) {
            awaitUntil { it.loaded }.fill()
            val filled = awaitUntil { it.canSave }
            assertFalse(filled.offersRace, "a riding club that isn't a race organizer")
            assertFalse(filled.raceOn)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun anOrganizerMarksAnEventARaceWithItsCourseInOrderAndItsWindow() = runTest {
        club = fakeClubView(roles = listOf("owner", "member")).let { it.copy(basic = it.basic.copy(kind = ClubKind.RACE_ORGANIZER)) }
        courseSegments = listOf("ghost" to "Ghost Falls", "clarks" to "Clark's", "run1" to "Ghost Falls (run)")
        val repository = clubs()
        actAsClub(AppScopes.CLUB_SCOPE)
        presenterTestOf({ eventEdit(repository) }) {
            awaitUntil { it.loaded }.fill()
            val filled = awaitUntil { it.canSave && it.offersRace }
            assertTrue(filled.offersWeekly)
            filled.eventSink(ClubEventEditEvent.WeeklyChanged(true))
            awaitUntil { it.weekly }.eventSink(ClubEventEditEvent.RaceChanged(true))
            val race = awaitUntil { it.raceOn }
            assertFalse(race.offersWeekly, "a race is one day: Repeats weekly hides while it is on")
            assertEquals(AppText.named("race_held_course"), race.held, "a race needs a course")
            assertEquals(race.windowStartDate to race.windowStartMinute, race.date to race.startMinute, "the window opens at the start")
            race.courseSearch.setTextAndPlaceCursorAtEnd("gh")
            val found = awaitUntil { it.courseResults.size == 2 }
            assertEquals(listOf("Ghost Falls", "Clark's"), found.courseResults.map { it.name }, "only the event's sport's segments")
            found.eventSink(ClubEventEditEvent.AddCourseSegment(segmentUri("ghost").value))
            race.courseSearch.setTextAndPlaceCursorAtEnd("cl")
            awaitUntil { it.courseResults.map { r -> r.name } == listOf("Clark's") }
                .eventSink(ClubEventEditEvent.AddCourseSegment(segmentUri("clarks").value))
            awaitUntil { it.course.size == 2 }.eventSink(ClubEventEditEvent.MoveCourseSegment(1, up = true))
            val ordered = awaitUntil { it.course.firstOrNull()?.name == "Clark's" }
            ordered.eventSink(ClubEventEditEvent.WindowTimeChanged(end = true, minuteOfDay = ordered.startMinute))
            assertEquals(AppText.named("race_held_window"), awaitUntil { it.held != null }.held, "the window must close after it opens")
            ordered.eventSink(ClubEventEditEvent.WindowTimeChanged(end = true, minuteOfDay = ordered.startMinute + 120))
            awaitUntil { it.canSave && it.held == null }.eventSink(ClubEventEditEvent.Save)
            awaitUntil { eventDetailPuts.isNotEmpty() }
            val details = eventDetailPuts.single()
            assertTrue(details.indexOf("/clarks") in 0 until details.indexOf("/ghost"), "the course in the order chosen: $details")
            assertTrue("windowStart" in details && "windowEnd" in details)
            cancelAndIgnoreRemainingEvents()
        }
    }

    /**
     * Noon today on the device's clock. A new event starts tomorrow at the next whole hour, so on the real clock one begun late in the
     * evening ends, and its race window closes, the day after it starts.
     */
    private val noonClock =
        object : Clock {
            override fun now(): Instant = today.atTime(12, 0).toInstant(TimeZone.currentSystemDefault())
        }

    @Composable
    private fun eventEdit(repository: ClubRepository, rkey: String? = null, navigator: FakeNavigator = FakeNavigator(ClubScreen("x"))) =
        ClubEventEditPresenter(
            ClubEventEditScreen("did:plc:lonepeak", rkey),
            navigator,
            eventsRepo,
            repository,
            signIn,
            embedSources,
            segmentsRepo,
            noonClock,
        )

    /** Fills what a new event needs: a title, a sport and a meeting point. */
    private fun ClubEventEditState.fill(title: String = "Tuesday night ride") {
        this.title.setTextAndPlaceCursorAtEnd(title)
        meetingName.setTextAndPlaceCursorAtEnd("Trailhead")
        eventSink(ClubEventEditEvent.SportChanged(Sport.RIDE))
        eventSink(ClubEventEditEvent.PinMoved(400_000_000, -1_110_000_000))
    }

    @Test
    fun saveIsOfferedOnlyWithinTheLimits() = runTest {
        club = fakeClubView(roles = listOf("owner", "member"))
        val repository = clubs()
        presenterTestOf({ eventEdit(repository) }) {
            val blank = awaitUntil { it.loaded }
            assertFalse(blank.canSave, "a new event needs a title, a sport and a meeting point")
            blank.fill()
            val filled = awaitUntil { it.canSave }
            filled.title.setTextAndPlaceCursorAtEnd("x".repeat(CalendarEventRecord.MAX_NAME_GRAPHEMES + 1))
            assertFalse(awaitUntil { !it.titleValid }.canSave, "a title over the limit")
            filled.title.setTextAndPlaceCursorAtEnd("Tuesday night ride")
            awaitUntil { it.canSave }.eventSink(ClubEventEditEvent.CapChanged(ClubEventDetailsRecord.MAX_CAP + 1))
            val overCap = awaitUntil { it.cap != null }
            assertFalse(overCap.canSave, "a cap over the limit")
            overCap.eventSink(ClubEventEditEvent.CapChanged(20))
            val capped = awaitUntil { it.cap == 20 && it.canSave }
            repeat(ClubEventDetailsRecord.MAX_PACE_GROUPS) { capped.eventSink(ClubEventEditEvent.AddPaceGroup) }
            val groups = awaitUntil { it.paceGroups.size == ClubEventDetailsRecord.MAX_PACE_GROUPS }
            assertFalse(groups.canAddPaceGroup)
            assertFalse(groups.canSave, "an unnamed pace group")
            groups.paceGroups.forEachIndexed { index, field -> field.name.setTextAndPlaceCursorAtEnd("Group $index") }
            assertTrue(awaitUntil { it.paceGroupsValid }.canSave)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aSaveWithoutASessionAsTheClubFromAfterEventsKeepsTheFormAndAsksToSignInAsIt() = runTest {
        club = fakeClubView(roles = listOf("owner", "member"))
        val repository = clubs()
        presenterTestOf({ eventEdit(repository) }) {
            awaitUntil { it.loaded }.fill()
            val ready = awaitUntil { it.canSave }
            ready.eventSink(ClubEventEditEvent.WeeklyChanged(true))
            awaitUntil { it.weekly }.eventSink(ClubEventEditEvent.Save)
            val asked = awaitUntil { it.needsClubSignIn && !it.saving }
            assertEquals(null, asked.error)
            assertFalse(asked.askingScope, "a new series asks nothing first")
            assertEquals("Tuesday night ride", asked.title.text.toString(), "the form keeps what was entered")
            assertTrue(asked.weekly)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aFailedEventLoadOffersRetryAndARetryFillsTheForm() = runTest {
        club = fakeClubView(roles = listOf("owner", "member"))
        upcomingEvents = listOf(event("3ke1").copy(sportGroup = Sport.RIDE))
        failingEvent = true
        val repository = clubs()
        presenterTestOf({ eventEdit(repository, "3ke1") }) {
            val failed = awaitUntil { it.content.status is LoadStatus.Failed }
            assertFalse(failed.loaded, "the form waits for the event")
            assertEquals(null, failed.error, "a failed load is the load's, not an action's")
            failingEvent = false
            failed.eventSink(ClubEventEditEvent.Retry)
            val loaded = awaitUntil { it.loaded && it.title.text.isNotEmpty() }
            assertTrue(loaded.content.status !is LoadStatus.Failed)
            assertEquals("Ride 3ke1", loaded.title.text.toString())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun editingADateOfASeriesAsksThisOrFollowingBeforeSaving() = runTest {
        club = fakeClubView(roles = listOf("owner", "member"))
        upcomingEvents = listOf(event("3ke1").copy(sportGroup = Sport.RIDE, meetingPoint = null))
        val repository = clubs()
        presenterTestOf({ eventEdit(repository, "3ke1") }) {
            val loaded = awaitUntil { it.loaded && it.title.text.isNotEmpty() }
            assertEquals("Ride 3ke1", loaded.title.text.toString())
            assertTrue(loaded.inSeries)
            assertFalse(loaded.offersWeekly, "an edit never starts a series")
            loaded.meetingName.setTextAndPlaceCursorAtEnd("Trailhead")
            loaded.eventSink(ClubEventEditEvent.PinMoved(400_000_000, -1_110_000_000))
            awaitUntil { it.canSave }.eventSink(ClubEventEditEvent.Save)
            val asking = awaitUntil { it.askingScope }
            assertFalse(asking.saving, "nothing is written until a scope is chosen")
            asking.eventSink(ClubEventEditEvent.ScopeChosen(null))
            val dismissed = awaitUntil { !it.askingScope }
            assertFalse(dismissed.needsClubSignIn, "dismissing saves nothing")
            dismissed.eventSink(ClubEventEditEvent.Save)
            awaitUntil { it.askingScope }.eventSink(ClubEventEditEvent.ScopeChosen(true))
            assertTrue(awaitUntil { it.needsClubSignIn }.title.text.isNotEmpty())
            cancelAndIgnoreRemainingEvents()
        }
    }

    // This week at the club (clubs/club-page "The club's week leads for members", design D3).

    private val today: LocalDate
        get() = Clock.System.todayIn(TimeZone.currentSystemDefault())

    /** An event at noon on [day] in the device's zone, so its day is the same on any machine. */
    private fun weekEvent(rkey: String, day: LocalDate, status: String = CalendarEventStatus.SCHEDULED, name: String = "Ride $rkey") =
        event(rkey)
            .copy(
                name = name,
                startsAt = day.atTime(12, 0).toInstant(TimeZone.currentSystemDefault()),
                endsAt = day.atTime(14, 0).toInstant(TimeZone.currentSystemDefault()),
                timeZone = TimeZone.currentSystemDefault().id,
                status = status,
                seriesId = null,
                moreDates = null,
            )

    private fun weekDay(offset: Int): LocalDate = WeekStrip.monday(today).plus(DatePeriod(days = offset))

    @Test
    fun theWeekShowsTheNextRideAndMarksEachDayWithAnEvent() = runTest {
        club = fakeClubView(roles = listOf("member"))
        // A cancelled event isn't the next ride and marks no day; two on Saturday make it open Events.
        upcomingEvents =
            listOf(
                weekEvent("3kc", weekDay(5), status = CalendarEventStatus.CANCELLED),
                weekEvent("3ks1", weekDay(5)),
                weekEvent("3ks2", weekDay(5)),
            )
        pastEvents = listOf(weekEvent("3kt", weekDay(1)), weekEvent("3kold", weekDay(-6)))
        val repository = clubs()
        presenterTestOf({ clubPage(repository) }) {
            val shown = awaitUntil { it.week?.eventsKnown == true && it.week?.total != null }
            val week = assertNotNull(shown.week)
            assertEquals("3ks1", week.next?.rkey)
            assertEquals(listOf("3kt", "3ks1", "3ks2"), week.events.map { it.rkey })
            assertTrue(shown.showsWeekRows(wide = false))
            val days = shown.weekDays
            assertEquals(7, days.size)
            assertEquals(listOf(1, 5), days.withIndex().filter { it.value.marked }.map { it.index })
            assertEquals(ClubEvent.OpenEvent(week.events.first().uri.value), shown.weekDayEvent(weekDay(1)))
            assertEquals(ClubEvent.SelectTab(ClubTab.Events), shown.weekDayEvent(weekDay(5)))
            assertNull(shown.weekDayEvent(weekDay(2)))
            assertEquals(5, week.total?.count)
            // About leaves the week out, except in a wide window's trailing column.
            shown.eventSink(ClubEvent.SelectTab(ClubTab.About))
            val about = awaitUntil { it.tab == ClubTab.About }
            assertFalse(about.showsWeekRows(wide = false))
            assertTrue(about.showsWeekRows(wide = true))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun withEventsOffTheWeekShowsOnlyItsTotals() = runTest {
        eventsSpace = false
        club = fakeClubView(roles = listOf("member"))
        val repository = clubs()
        presenterTestOf({ clubPage(repository) }) {
            val shown = awaitUntil { it.eventsOn == false && it.week?.total != null }
            val week = assertNotNull(shown.week)
            assertNull(week.next)
            assertFalse(week.showsStrip)
            assertTrue(shown.weekDays.isEmpty())
            assertFalse(shown.showsWeekRows(wide = false), "the header shows the totals")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun withStatsFailingTheWeekShowsItsEventsWithoutTotals() = runTest {
        failingStats = true
        club = fakeClubView(roles = listOf("member"))
        upcomingEvents = listOf(weekEvent("3ks", weekDay(6)))
        val repository = clubs()
        presenterTestOf({ clubPage(repository) }) {
            val shown = awaitUntil { it.week?.eventsKnown == true }
            val week = assertNotNull(shown.week)
            assertNull(week.total)
            assertEquals("3ks", week.next?.rkey)
            assertTrue(week.showsStrip)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aFailedEventsLoadHidesOnlyTheNextRideAndTheStrip() = runTest {
        failingEvents = true
        club = fakeClubView(roles = listOf("member"))
        upcomingEvents = listOf(weekEvent("3ks", weekDay(6)))
        val repository = clubs()
        presenterTestOf({ clubPage(repository) }) {
            val shown = awaitUntil { it.eventsOn == true && it.week?.total != null }
            val week = assertNotNull(shown.week)
            assertNull(week.next)
            assertFalse(week.eventsKnown)
            assertFalse(shown.showsWeekRows(wide = false), "the header shows the totals")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aWeekWithNoEventsAndNothingCountedHasNoCard() = runTest {
        statsCount = 0
        club = fakeClubView(roles = listOf("member"))
        pastEvents = listOf(weekEvent("3kold", weekDay(-3)))
        val repository = clubs()
        presenterTestOf({ clubPage(repository) }) {
            val shown = awaitUntil { it.week?.eventsKnown == true && it.week?.total != null }
            assertFalse(shown.hasTrailingColumn)
            assertFalse(shown.showsWeekRows(wide = false))
            assertFalse(shown.showsWeekRows(wide = true))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aClubGoalInProgressIsARowInTheWeekWithJoin() = runTest {
        club = fakeClubView(roles = listOf("member"))
        servedGoals = listOf(TestClubGoals.goal().copy(viewer = ClubGoalViewerState(listed = true)))
        val repository = clubs()
        presenterTestOf({ clubPage(repository) }) {
            val shown = awaitUntil { it.week?.goals?.isNotEmpty() == true }
            val goal = assertNotNull(shown.week).goals.single()
            assertEquals("10,000 km in December", goal.record.name)
            assertFalse(shown.isJoined(goal))
            assertEquals(AppText.named("club_goal_join"), ClubPageTexts.joinLabel(shown.isJoined(goal)))
            assertFalse(assertNotNull(shown.week).offersSetGoal, "a plain member sets no goal")
            assertTrue(shown.visitorGoals.isEmpty())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aVisitorToAPublicClubSeesItsGoalsWithoutAWeek() = runTest {
        club = fakeClubView()
        servedGoals = listOf(TestClubGoals.goal().copy(viewer = null, joined = null, contributors = 41))
        val repository = clubs()
        presenterTestOf({ clubPage(repository) }) {
            val outsider = awaitUntil { it.visitorGoals.isNotEmpty() }
            assertNull(outsider.week)
            assertEquals(AppText.count("club_goal_from_members", 41), ClubPageTexts.visitorFrom(outsider.visitorGoals.single()))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aMembersOnlyClubsVisitorReadsNoGoals() = runTest {
        club = fakeClubView().let { it.copy(basic = it.basic.copy(visibility = ClubVisibility.PRIVATE)) }
        servedGoals = listOf(TestClubGoals.goal())
        val repository = clubs()
        presenterTestOf({ clubPage(repository) }) {
            val outsider = awaitUntil { it.view != null }
            testScheduler.runCurrent()
            assertTrue(outsider.visitorGoals.isEmpty())
            assertTrue(queries.none { Nsid.CLUB_GET_CLUB_GOALS in it }, "a private club's goals aren't asked for")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun anAdminWithNoGoalIsOfferedToSetOne() = runTest {
        club = fakeClubView(roles = listOf("admin", "member"))
        val repository = clubs()
        presenterTestOf({ clubPage(repository) }) {
            val admin = awaitUntil { it.week != null }
            assertTrue(assertNotNull(admin.week).offersSetGoal)
            assertTrue(admin.showsWeekRows(wide = true))
            assertTrue(admin.offersNewGoal)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aModeratorIsNotOfferedToSetAGoal() = runTest {
        club = fakeClubView(roles = listOf("moderator", "member"))
        val repository = clubs()
        presenterTestOf({ clubPage(repository) }) {
            val moderator = awaitUntil { it.week != null }
            assertFalse(assertNotNull(moderator.week).offersSetGoal)
            assertFalse(moderator.offersNewGoal)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aNonMemberReadsNoWeek() = runTest {
        club = fakeClubView()
        upcomingEvents = listOf(weekEvent("3ks", weekDay(6)))
        val repository = clubs()
        presenterTestOf({ clubPage(repository) }) {
            val outsider = awaitUntil { it.view != null && it.eventsOn != null }
            assertNull(outsider.week)
            assertFalse(outsider.showsWeekRows(wide = true))
            assertTrue(queries.none { GetClubStats.method.nsid in it }, "an outsider's page reads no totals")
            assertTrue(queries.none { Nsid.CLUB_GET_EVENTS in it }, "nor events while on About")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun allMembersListsEveryMemberTheClubShows() = runTest {
        club = fakeClubView(roles = listOf("member"))
        val repository = clubs()
        presenterTestOf({ clubPage(repository) }) {
            awaitUntil { it.content.hasLoaded }
            awaitSettled { queries.any { GetMembers.method.nsid in it && "limit=8" in it } }
            expectMostRecentItem().eventSink(ClubEvent.ShowAllMembers)
            assertTrue(awaitUntil { it.allMembersShown }.allMembersShown)
            awaitSettled { queries.any { GetMembers.method.nsid in it && "limit=100" in it } }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun allMembersReadsEveryPage() = runTest {
        club = fakeClubView(roles = listOf("member"))
        laterMembers =
            listOf(
                ClubMemberView(
                    ProfileViewBasic(did = Did("did:plc:cara"), handle = Handle("cara.test"), displayName = "Cara"),
                    roles = listOf("member"),
                ),
            )
        val repository = clubs()
        presenterTestOf({ clubPage(repository) }) {
            awaitUntil { it.content.hasLoaded }
            awaitSettled { queries.any { GetMembers.method.nsid in it && "limit=8" in it } }
            expectMostRecentItem().eventSink(ClubEvent.ShowAllMembers)
            val all = awaitUntil { state -> state.members.any { it.actor.did.value == "did:plc:cara" } }
            assertEquals(listOf("did:plc:bob", "did:plc:cara"), all.members.map { it.actor.did.value })
            assertFalse(all.offersAllMembers)
            cancelAndIgnoreRemainingEvents()
        }
    }

    private fun event(rkey: String) =
        ClubEventView(
            uri = AtUri.of(Did("did:plc:lonepeak"), Nsid.CALENDAR_EVENT, rkey),
            cid = Cid("bafyrei$rkey"),
            club = Did("did:plc:lonepeak"),
            name = "Ride $rkey",
            startsAt = Clock.System.now() + 1.days,
            endsAt = Clock.System.now() + 1.days + 2.hours,
            status = CalendarEventStatus.SCHEDULED,
            kind = ClubEventKind.WORKOUT,
            timeZone = "America/Denver",
            paceGroups = emptyList(),
            goingCount = 3,
            canRsvp = true,
            canEdit = false,
            indexedAt = Clock.System.now(),
            seriesId = "tue",
            moreDates = 7,
        )

    @Test
    fun discussionsThatCannotBeReadSayWhyAndTryAgain() = runTest {
        unreachableSpace = "clubDiscussion"
        club = fakeClubView(roles = listOf("member"))
        threads = listOf(thread("3kt1"))
        val repository = clubs()
        presenterTestOf({ clubPage(repository) }) {
            awaitUntil { it.view != null }.eventSink(ClubEvent.SelectTab(ClubTab.Discussions))
            val failed = awaitUntil { it.tab == ClubTab.Discussions && it.threads.refresh is LoadStatus.Failed }
            assertEquals(LoadStatus.Failed(DataError.Network), failed.threads.refresh)
            assertEquals(null, failed.discussionsOn)
            assertEquals(null, failed.discussionsNote)
            assertFalse(failed.canPost)
            unreachableSpace = null
            failed.eventSink(ClubEvent.RetryThreads)
            val loaded = awaitUntil { it.threads.items.isNotEmpty() }
            assertEquals(true, loaded.discussionsOn)
            assertEquals(LoadStatus.Idle, loaded.threads.refresh)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun eventsThatCannotBeReadSayWhyAndTryAgain() = runTest {
        unreachableSpace = Nsid.SPACE_CLUB_EVENTS
        club = fakeClubView(roles = listOf("member"))
        upcomingEvents = listOf(event("3ke1"))
        val repository = clubs()
        presenterTestOf({ clubPage(repository) }) {
            awaitUntil { it.view != null }.eventSink(ClubEvent.SelectTab(ClubTab.Events))
            val failed = awaitUntil { it.tab == ClubTab.Events && it.events.refresh is LoadStatus.Failed }
            assertEquals(LoadStatus.Failed(DataError.Network), failed.events.refresh)
            assertEquals(null, failed.eventsOn)
            assertEquals(null, failed.eventsNote)
            unreachableSpace = null
            failed.eventSink(ClubEvent.RetryEvents)
            val loaded = awaitUntil { it.events.items.isNotEmpty() }
            assertEquals(true, loaded.eventsOn)
            assertEquals(LoadStatus.Idle, loaded.events.refresh)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun membersThatCannotBeReadAreNotCountedAsNoOwnersAndCanBeReadAgain() = runTest {
        failingMembers = true
        club = fakeClubView(roles = listOf("owner", "member"))
        val repository = clubs()
        val screen = ClubSettingsScreen("did:plc:lonepeak")
        presenterTestOf({ ClubSettingsPresenter(screen, FakeNavigator(screen), repository, discussions, moderation, signIn, vouches) }) {
            val failed = awaitUntil { it.membersError != null }
            assertEquals(UiError.Kind.LoadClub, failed.membersError?.kind)
            assertFalse(failed.membersRead)
            assertFalse(failed.onlyOwner, "nothing is known of the owners")
            failingMembers = false
            failed.eventSink(ClubSettingsEvent.Retry)
            val read = awaitUntil { it.membersRead }
            assertNull(read.membersError)
            assertTrue(read.members.isNotEmpty())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun joinRequestsThatCannotBeReadDontSayNoOneWaitsEvenAfterASave() = runTest {
        failingJoinRequests = true
        club = fakeClubView(roles = listOf("owner", "member"))
        val repository = clubs()
        actAsClub()
        val screen = ClubSettingsScreen("did:plc:lonepeak")
        presenterTestOf({ ClubSettingsPresenter(screen, FakeNavigator(screen), repository, discussions, moderation, signIn, vouches) }) {
            val failed = awaitUntil { it.requestsError != null }
            assertEquals(UiError.Kind.LoadJoinRequests, failed.requestsError?.kind)
            assertFalse(failed.showsNoRequests)
            // A save clears its own error, never the read's.
            failed.eventSink(ClubSettingsEvent.JoinPolicyChanged("open"))
            val saving = awaitUntil { it.joinPolicy == "open" }
            assertEquals(UiError.Kind.LoadJoinRequests, saving.requestsError?.kind)
            assertFalse(saving.showsNoRequests)
            failingJoinRequests = false
            saving.eventSink(ClubSettingsEvent.Retry)
            val read = awaitUntil { it.requestsRead }
            assertNull(read.requestsError)
            assertEquals(1, read.requests.size)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aFailedReadOfDiscussionsKeepsFeaturesWithRetry() = runTest {
        unreachableSpace = "clubDiscussion"
        club = fakeClubView(roles = listOf("owner", "member"))
        val repository = clubs()
        val screen = ClubSettingsScreen("did:plc:lonepeak")
        presenterTestOf({ ClubSettingsPresenter(screen, FakeNavigator(screen), repository, discussions, moderation, signIn, vouches) }) {
            val failed = awaitUntil { it.discussionsError != null }
            assertEquals(UiError.Kind.LoadClubThreads, failed.discussionsError?.kind)
            assertNull(failed.discussionsOn)
            unreachableSpace = null
            failed.eventSink(ClubSettingsEvent.Retry)
            val read = awaitUntil { it.discussionsOn != null }
            assertNull(read.discussionsError)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aReviewWhoseClubCannotBeReadSaysSoAndTriesAgain() = runTest {
        failingClub = true
        club = fakeClubView(roles = listOf("moderator", "member"))
        twoReports()
        val repository = clubs()
        actAsClub()
        presenterTestOf({ review(repository) }) {
            val failed = awaitUntil { it.queue.errorOrNull != null }
            assertTrue(failed.canReview, "no sign-in is asked for over a failed read")
            failingClub = false
            failed.eventSink(ClubReviewEvent.Retry)
            val loaded = awaitUntil { it.reports.isNotEmpty() }
            assertNull(loaded.queue.errorOrNull)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aThreadWhoseClubCannotBeReadSaysSoAndTriesAgain() = runTest {
        failingClub = true
        club = fakeClubView(roles = listOf("member"))
        threads = listOf(thread("3ka"))
        val repository = clubs()
        presenterTestOf({ threadPage(repository, threads.single().uri.value) }) {
            val failed = awaitUntil { it.clubError != null && it.page != null }
            assertEquals(UiError.Kind.LoadClub, failed.clubError?.kind)
            assertEquals(failed.clubError, failed.threadsError, "the side pane says why it lists nothing")
            assertFalse(assertNotNull(failed.page).canInteract)
            failingClub = false
            failed.eventSink(ClubThreadEvent.RetryThreads)
            val read = awaitUntil { it.page?.canInteract == true && it.threads.items.isNotEmpty() }
            assertNull(read.clubError)
            assertNull(read.threadsError)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun editingAProfileThatCannotBeReadShowsNoFormAndTriesAgain() = runTest {
        club = fakeClubView(roles = listOf("owner", "member"))
        val repository = clubs()
        actAsClub(AppScopes.CLUB_SCOPE)
        val screen = EditClubProfileScreen("did:plc:lonepeak")
        presenterTestOf({ EditClubProfilePresenter(screen, FakeNavigator(screen), repository, signIn) }) {
            val failed = awaitUntil { it.loadError != null }
            assertEquals(UiError.Kind.LoadClub, failed.loadError?.kind)
            assertFalse(failed.loaded)
            assertFalse(failed.loadingProfile)
            heldAboutName = "Lone Peak Riders"
            failed.eventSink(CreateClubEvent.Retry)
            val read = awaitUntil { it.loaded }
            assertNull(read.loadError)
            assertEquals("Lone Peak Riders", read.name.text.toString())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun editingAProfileWithNoSessionAsTheClubAsksToSignInAndLoadsNoForm() = runTest {
        club = fakeClubView(roles = listOf("owner", "member"))
        val repository = clubs()
        val screen = EditClubProfileScreen("did:plc:lonepeak")
        presenterTestOf({ EditClubProfilePresenter(screen, FakeNavigator(screen), repository, signIn) }) {
            val signedOut = awaitUntil { it.needsClubSignIn }
            testScheduler.runCurrent()
            assertFalse(signedOut.loaded)
            assertFalse(signedOut.loadingProfile)
            assertNull(mostRecentItemOr(signedOut).loadError)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aRaceBoardThatCannotBeReadSaysSoInResultsAndTriesAgain() = runTest {
        failingRaceBoard = true
        club = fakeClubView(roles = listOf("member"))
        val base = Instant.parse("2026-05-16T12:00:00Z")
        upcomingEvents = listOf(raceEvent(base, opens = 1.hours, closes = 8.hours, RaceState.RESULTS))
        raceBoard = GetRaceBoard.Output(listOf(racer(1, "did:plc:bob", 6_138)))
        val repository = clubs()
        presenterTestOf({ racePage(repository, raceClock(base + 9.hours)) }) {
            val failed = awaitUntil { it.resultsError != null }
            assertEquals(UiError.Kind.LoadRaceBoard, failed.resultsError?.kind)
            failingRaceBoard = false
            failed.eventSink(ClubEventEvent.Retry)
            val read = awaitUntil { it.topResults.isNotEmpty() }
            assertNull(read.resultsError)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun goalsThatCannotBeReadOfferNoNewGoalUntilReadAgain() = runTest {
        failingGoals = true
        club = fakeClubView(roles = listOf("admin", "member"))
        val repository = clubs()
        presenterTestOf({ clubPage(repository) }) {
            val failed = awaitUntil { it.week?.goalsError != null }
            assertEquals(UiError.Kind.LoadGoals, failed.week?.goalsError?.kind)
            assertFalse(assertNotNull(failed.week).offersSetGoal)
            failingGoals = false
            failed.eventSink(ClubEvent.Retry)
            val read = awaitUntil { it.week?.offersSetGoal == true }
            assertNull(read.week?.goalsError)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun onlyOwnersAndAdminsAreOfferedToTurnDiscussionsOn() = runTest {
        discussionSpace = false
        club = fakeClubView(roles = listOf("member"))
        val repository = clubs()
        presenterTestOf({ clubPage(repository) }) {
            val off = awaitUntil { it.discussionsOn == false }
            assertFalse(off.canTurnOn)
            assertFalse(off.canPost)
            assertEquals(ClubDiscussionTexts.off, off.discussionsNote)
            cancelAndIgnoreRemainingEvents()
        }
        club = fakeClubView(roles = listOf("admin", "member"))
        presenterTestOf({ clubPage(repository) }) {
            val off = awaitUntil { it.discussionsOn == false }
            assertTrue(off.canTurnOn)
            assertEquals(ClubDiscussionTexts.turnOnNote, off.discussionsNote)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun turningOnWithoutASessionAsTheClubFromAfterDiscussionsAsksToSignInAsIt() = runTest {
        discussionSpace = false
        club = fakeClubView(roles = listOf("owner", "member"))
        val repository = clubs()
        presenterTestOf({ clubPage(repository) }) {
            awaitUntil { it.canTurnOn }.eventSink(ClubEvent.TurnOnDiscussions)
            val asked = awaitUntil { it.turnOnNeedsClubSignIn }
            assertEquals(null, asked.error)
            assertEquals(false, asked.discussionsOn)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun newThreadPostsWithinTheLimitsAndClosesTheSheet() = runTest {
        club = fakeClubView(roles = listOf("member"))
        val repository = clubs()
        presenterTestOf({ clubPage(repository) }) {
            val on = awaitUntil { it.canPost }
            on.eventSink(ClubEvent.NewThread)
            val sheet = awaitUntil { it.compose != null }.compose!!
            assertFalse(sheet.canPost, "no title yet")
            sheet.title.setTextAndPlaceCursorAtEnd("Saturday dawn patrol?")
            sheet.text.setTextAndPlaceCursorAtEnd("x".repeat(3001))
            val over = awaitUntil { it.compose?.textLength == 3001 }.compose!!
            assertFalse(over.textFits)
            assertFalse(over.canPost)
            sheet.text.setTextAndPlaceCursorAtEnd("Meeting at 6:30.")
            val ready = awaitUntil { it.compose?.canPost == true }.compose!!
            ready.eventSink(ClubThreadDraftEvent.Post)
            val posted = awaitUntil { it.compose == null && it.threads.items.isNotEmpty() }
            assertEquals("Saturday dawn patrol?", posted.threads.items.first().title)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aNewThreadsPhotosAreDescribedAndTheReminderCountsThem() = runTest {
        club = fakeClubView(roles = listOf("member"))
        val repository = clubs()
        presenterTestOf({ clubPage(repository) }) {
            awaitUntil { it.canPost }.eventSink(ClubEvent.NewThread)
            val sheet = awaitUntil { it.compose != null }.compose!!
            val photo = PickedPhoto(ByteString(byteArrayOf(1, 2)), "image/webp", 4, 3)
            sheet.eventSink(ClubThreadDraftEvent.PhotosPicked(listOf(photo, photo.copy(alt = "Group at the summit"))))
            val picked = awaitUntil { it.compose?.photos?.size == 2 && it.compose?.descriptions?.remind == true }.compose!!
            assertEquals(1, picked.descriptions.undescribed)
            picked.descriptions.eventSink(PhotoDescriptionsEvent.Open(0))
            val open = awaitUntil { it.compose?.descriptions?.editing == 0 }.compose!!
            open.descriptions.field.setTextAndPlaceCursorAtEnd("Bikes stacked at the trailhead")
            awaitUntil { it.compose?.descriptions?.count == 30 }.compose!!.descriptions.eventSink(PhotoDescriptionsEvent.Done)
            val done = awaitUntil { it.compose?.descriptions?.editing == null && it.compose?.descriptions?.undescribed == 0 }.compose!!
            assertEquals(listOf("Bikes stacked at the trailhead", "Group at the summit"), done.photos.map { it.alt })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aSessionFromBeforeDiscussionsIsRefusedWithWhatWasTypedKept() = runTest {
        club = fakeClubView(roles = listOf("member"))
        val repository = clubs(scope = AppScopes.DEFAULT_SCOPE.replace("${AppScopes.CLUB_DISCUSSION_SCOPE} ", ""))
        presenterTestOf({ clubPage(repository) }) {
            awaitUntil { it.canPost }.eventSink(ClubEvent.NewThread)
            val sheet = awaitUntil { it.compose != null }.compose!!
            assertTrue(sheet.signInNotice?.offersSignInAgain == true, "the sheet says so before anything is typed")
            sheet.title.setTextAndPlaceCursorAtEnd("Saturday dawn patrol?")
            awaitUntil { it.compose?.titleLength == 21 }.compose!!.eventSink(ClubThreadDraftEvent.Post)
            testScheduler.runCurrent()
            val refused = awaitUntil { it.compose?.posting == false && it.compose?.error != null }.compose!!
            assertEquals(UiError.Kind.SignInAgain, refused.error?.kind)
            assertEquals("Saturday dawn patrol?", refused.title.text.toString())
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** One of the athlete's own activities, started [ago] before now, at [site] when it's a dive the AppView matched to one. */
    private fun ownActivity(rkey: String, title: String, sport: String = Sport.RIDE, site: String? = null, polyline: String? = null) =
        ActivityView(
            uri = AtUri.of(Did("did:plc:alice"), Nsid.FEED_ACTIVITY, rkey),
            cid = Cid("bafy$rkey"),
            author = ProfileViewBasic(did = Did("did:plc:alice"), handle = Handle("alice.test")),
            record =
                ActivityRecord(
                    sport,
                    startedAt = Clock.System.now() - 3.hours,
                    elapsedTime = 3_600,
                    createdAt = Clock.System.now() - 2.hours,
                    title = title,
                    polyline = polyline,
                ),
            likeCount = 0,
            commentCount = 0,
            indexedAt = Clock.System.now() - 2.hours,
            site = site?.let { SiteViewBasic(siteUri(it), kind = SiteKind.DIVE, name = sites.getValue(it)) },
        )

    /** The `club.thread` record of [put], a `space.putRecord` body. */
    private fun threadRecord(put: String): ClubThreadRecord =
        AtJson.decodeFromJsonElement(ClubThreadRecord.serializer(), AtJson.parseToJsonElement(put).jsonObject.getValue("record"))

    @Test
    fun newThreadOffersRecentActivitiesStarredSegmentsAndDiveSitesAndPostsAChosenSegment() = runTest {
        club = fakeClubView(roles = listOf("member"))
        sites = mapOf("3kbluehole" to "Blue Hole")
        ownActivities = listOf(ownActivity("3kride", "Dawn loop"), ownActivity("3kdive", "Reef dive", Sport.DIVE, site = "3kbluehole"))
        starred = mapOf("3kghost" to "Ghost Falls climb")
        val repository = clubs()
        presenterTestOf({ clubPage(repository) }) {
            awaitUntil { it.canPost }.eventSink(ClubEvent.NewThread)
            val sheet = awaitUntil { it.compose?.embedChoices?.size == 4 }.compose!!
            assertEquals(
                listOf("Reef dive", "Dawn loop", "Ghost Falls climb", "Blue Hole").map(AppText::written),
                sheet.embedChoices.map(ClubDiscussionTexts::embedName),
            )
            assertEquals(
                listOf(null, "club_thread_embed_activities", "club_thread_embed_segments", "club_thread_embed_dive_sites"),
                ClubDiscussionTexts.embedGroups(sheet, Clock.System.now(), TimeZone.UTC).map { (it.title as AppText.Named?)?.name },
            )
            sheet.title.setTextAndPlaceCursorAtEnd("Who's up for Ghost Falls?")
            val segment = sheet.embedChoices.single { it is ClubThreadEmbedChoice.Segment }
            sheet.eventSink(ClubThreadDraftEvent.ChooseEmbed(segment.key))
            val chosen = awaitUntil { it.compose?.embed == segment && it.compose?.canPost == true }.compose!!
            assertEquals(AppText.written("Ghost Falls climb"), ClubDiscussionTexts.embedSummary(chosen))
            chosen.eventSink(ClubThreadDraftEvent.Post)
            awaitUntil { it.compose == null }
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(
            ClubThreadEmbed.Segment(StrongRef(segmentUri("3kghost"), Cid("bafy3kghost"))),
            threadRecord(threadPuts.single()).embed,
        )
    }

    @Test
    fun aDiveSiteIsPostedAsAStrongRefToTheSite() = runTest {
        club = fakeClubView(roles = listOf("member"))
        sites = mapOf("3kbluehole" to "Blue Hole")
        ownActivities = listOf(ownActivity("3kdive", "Reef dive", Sport.DIVE, site = "3kbluehole"))
        val repository = clubs()
        presenterTestOf({ clubPage(repository) }) {
            awaitUntil { it.canPost }.eventSink(ClubEvent.NewThread)
            val sheet = awaitUntil { it.compose?.embedChoices?.any { c -> c is ClubThreadEmbedChoice.DiveSite } == true }.compose!!
            sheet.title.setTextAndPlaceCursorAtEnd("Blue Hole on Sunday")
            sheet.eventSink(ClubThreadDraftEvent.ChooseEmbed(siteUri("3kbluehole").value))
            awaitUntil { it.compose?.embed is ClubThreadEmbedChoice.DiveSite && it.compose?.canPost == true }
                .compose!!
                .eventSink(ClubThreadDraftEvent.Post)
            awaitUntil { it.compose == null }
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(
            ClubThreadEmbed.Site(StrongRef(siteUri("3kbluehole"), Cid("bafy3kbluehole"))),
            threadRecord(threadPuts.single()).embed,
        )
    }

    @Test
    fun kindsWithNothingToShareAreLeftOut() = runTest {
        club = fakeClubView(roles = listOf("member"))
        // A ride, no stars, and a dive whose site the AppView no longer serves.
        sites = mapOf("3kgone" to "Gone")
        ownActivities = listOf(ownActivity("3kride", "Dawn loop"), ownActivity("3kdive", "Reef dive", Sport.DIVE, site = "3kgone"))
        sites = emptyMap()
        val repository = clubs()
        presenterTestOf({ clubPage(repository) }) {
            awaitUntil { it.canPost }.eventSink(ClubEvent.NewThread)
            val sheet = awaitUntil { it.compose?.embedChoices?.size == 2 }.compose!!
            assertTrue(sheet.embedChoices.all { it is ClubThreadEmbedChoice.Activity })
            assertEquals(
                listOf(null, "club_thread_embed_activities"),
                ClubDiscussionTexts.embedGroups(sheet, Clock.System.now(), TimeZone.UTC).map { (it.title as AppText.Named?)?.name },
            )
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Composable
    private fun threadPage(
        repository: ClubRepository,
        uri: String,
        navigator: FakeNavigator = FakeNavigator(ClubScreen("x")),
        comment: String? = null,
    ) =
        ClubThreadPresenter(
            ClubThreadScreen("did:plc:lonepeak", uri, comment),
            navigator,
            repository,
            discussions,
            feed,
            activities,
            commentDeletes,
            profiles,
            blocks,
            reports,
            moderation,
            signIn,
            Clock.System,
        )

    @Test
    fun aThreadOpensWithItsCommentsAndTheMenuFollowsTheViewer() = runTest {
        club = fakeClubView(roles = listOf("member"))
        threads = listOf(thread("3ka"), thread("3kown", author = "did:plc:alice"))
        val repository = clubs()
        presenterTestOf({ threadPage(repository, threads[0].uri.value) }) {
            val page = awaitUntil { it.page != null && it.threads.items.size == 2 }.page!!
            assertEquals("Thread 3ka", page.thread.title)
            assertTrue(page.canInteract)
            assertFalse(page.canPin)
            assertEquals(listOf(ClubThreadMenuItem.Report), page.menu, "a member may only report someone else's thread")
            assertTrue(page.offersLike)
            cancelAndIgnoreRemainingEvents()
        }
        presenterTestOf({ threadPage(repository, threads[1].uri.value) }) {
            val page = awaitUntil { it.page != null }.page!!
            assertEquals(listOf(ClubThreadMenuItem.Delete), page.menu)
            cancelAndIgnoreRemainingEvents()
        }
        club = fakeClubView(roles = listOf("admin", "member"))
        presenterTestOf({ threadPage(repository, threads[0].uri.value) }) {
            val page = awaitUntil { it.page?.canPin == true }.page!!
            assertEquals(listOf(ClubThreadMenuItem.Pin, ClubThreadMenuItem.MarkAnnouncement, ClubThreadMenuItem.Report), page.menu)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aThreadOpensAtTheCommentItsLinkNames() = runTest {
        club = fakeClubView(roles = listOf("member"))
        threads = listOf(thread("3ka"))
        val carol = ProfileViewBasic(did = Did("did:plc:carol"), handle = Handle("carol.test"))
        threadComments =
            (0 until 45).map {
                val uri = AtUri.of(carol.did, Nsid.FEED_COMMENT, "3kc" + it.toString().padStart(3, '0'))
                CommentView(uri = uri, cid = Cid("bafy$it"), author = carol, text = "Count me in", createdAt = Clock.System.now() - 1.hours)
            }
        val repository = clubs()
        val asked = threadComments[40].uri
        presenterTestOf({ threadPage(repository, threads[0].uri.value, comment = asked.value) }) {
            val opened = awaitUntil { it.page != null }.page!!.comments
            assertEquals(asked, opened.landOn, "the page first shows with it there to scroll to")
            opened.eventSink(CommentEvent.Landed)
            awaitUntil { it.page != null && it.page?.comments?.landOn == null }
            cancelAndIgnoreRemainingEvents()
        }
        presenterTestOf({ threadPage(repository, threads[0].uri.value, comment = commentGone.value) }) {
            assertEquals(null, awaitUntil { it.page?.comments?.notThere == true }.page!!.comments.landOn)
            cancelAndIgnoreRemainingEvents()
        }
    }

    private val commentGone = AtUri.of(Did("did:plc:carol"), Nsid.FEED_COMMENT, "3kgone")

    /** The words each facet of the thread [put] marks, and whom it names. */
    private fun mentionsIn(put: String): List<Pair<String, String?>> {
        val record = threadRecord(put)
        val bytes = record.text.orEmpty().encodeToByteArray()
        return record.facets.orEmpty().map { facet ->
            bytes.decodeToString(facet.index.byteStart, facet.index.byteEnd) to
                (facet.features.single() as? FacetFeature.Mention)?.did?.value
        }
    }

    @Test
    fun aNewThreadMentionsAMemberAndNeverSomeoneOutsideTheClub() = runTest {
        club = fakeClubView(roles = listOf("member"))
        mentions.people =
            listOf(
                FakeMentions.person("dana", Visibility.PUBLIC).copy(within = null, role = "member"),
                FakeMentions.person("dan", Visibility.PUBLIC).copy(within = null, notMember = true),
            )
        val repository = clubs()
        presenterTestOf({ clubPage(repository) }) {
            awaitUntil { it.canPost }.eventSink(ClubEvent.NewThread)
            val sheet = awaitUntil { it.compose != null }.compose!!
            sheet.title.setTextAndPlaceCursorAtEnd("Saturday")
            sheet.text.edit { append("Out with @da") }
            val list = awaitUntil { it.compose?.mentions?.open == true }.compose!!.mentions
            assertEquals(listOf(true, false), list.rows.map { it.available })
            list.eventSink(MentionEvent.Pick("did:plc:dan"))
            list.eventSink(MentionEvent.Pick("did:plc:dana"))
            val ready = awaitUntil { it.compose?.mentions?.draft?.links?.size == 1 && it.compose?.canPost == true }.compose!!
            assertEquals("Out with @dana.test ", ready.text.text.toString())
            ready.eventSink(ClubThreadDraftEvent.Post)
            val posted = awaitUntil { it.compose == null && it.threads.items.isNotEmpty() }.threads.items.first()
            assertEquals("did:plc:dana", ClubPageTexts.threadWords(posted)?.links?.single()?.target, "shown before the AppView has it")
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(listOf<Pair<String, String?>>("@dana.test" to "did:plc:dana"), mentionsIn(threadPuts.single()))
        val asked = mentions.asked.first()
        assertEquals(listOf("did:plc:lonepeak"), asked["club"])
        assertEquals(listOf("thread"), asked["clubText"])
        assertEquals(null, asked["subject"])
    }

    @Test
    fun aRefusedThreadKeepsItsMentions() = runTest {
        club = fakeClubView(roles = listOf("member"))
        val repository = clubs(scope = AppScopes.DEFAULT_SCOPE.replace("${AppScopes.CLUB_DISCUSSION_SCOPE} ", ""))
        presenterTestOf({ clubPage(repository) }) {
            awaitUntil { it.canPost }.eventSink(ClubEvent.NewThread)
            val sheet = awaitUntil { it.compose != null }.compose!!
            sheet.title.setTextAndPlaceCursorAtEnd("Saturday")
            val ready = typeMention(sheet.text, "With @bo", "did:plc:bob") { it.compose?.mentions }.compose!!
            ready.eventSink(ClubThreadDraftEvent.Post)
            testScheduler.runCurrent()
            val kept = awaitUntil { it.compose?.posting == false && it.compose?.error != null }.compose!!
            assertEquals("With @bob.test ", kept.text.text.toString())
            assertEquals(listOf("did:plc:bob"), kept.mentions.draft.links.map { it.target })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aCommentOnAThreadIsSuggestedItsClubsPeople() = runTest {
        club = fakeClubView(roles = listOf("member"))
        threads = listOf(thread("3ka"))
        mentions.people = listOf(FakeMentions.person("bob", Visibility.PUBLIC).copy(within = null, role = "author"))
        val repository = clubs()
        presenterTestOf({ threadPage(repository, threads[0].uri.value) }) {
            val comments = awaitUntil { it.page != null }.page!!.comments
            comments.draft.edit { append("Yes @bo") }
            val row = awaitUntil { it.page?.comments?.mentions?.open == true }.page!!.comments.mentions!!.rows.single()
            assertEquals("mention_started_thread", ((row.line as AppText.Named).args.last() as AppText.Named).name)
            assertEquals(listOf(threads[0].uri.value), mentions.asked.first()["subject"])
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aThreadsAndAClubsMentionsOpenTheirPages() = runTest {
        club = fakeClubView(roles = listOf("member"))
        threads = listOf(thread("3ka"))
        val repository = clubs()
        val navigator = FakeNavigator(ClubScreen("x"))
        presenterTestOf({ threadPage(repository, threads[0].uri.value, navigator) }) {
            val loaded = awaitUntil { it.page != null }
            loaded.eventSink(ClubThreadEvent.OpenMention("did:plc:dana"))
            assertEquals(ProfileScreen("did:plc:dana"), navigator.awaitNextScreen())
            loaded.eventSink(ClubThreadEvent.OpenMention(FakeMentions.WIGGLY_WOODS))
            assertEquals("PathScreen", navigator.awaitNextScreen()::class.simpleName)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aClubsPageCanOpenOnAboutWithItsDescriptionsMentions() = runTest {
        val text = "Led by @dana.test"
        val named = MentionText(text).withMention(7, text.length, "@dana.test", "did:plc:dana")
        club = fakeClubView(roles = listOf("member")).copy(description = text, descriptionFacets = named.facets())
        val repository = clubs()
        presenterTestOf({ clubPage(repository, tab = ClubTab.About) }) {
            val shown = awaitUntil { it.about != null }
            assertEquals(ClubTab.About, shown.tab)
            assertEquals(named, shown.about)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun namingSomeoneInADescriptionAnyoneCanReadSaysSoFromHereAlone() = runTest {
        val repository = clubs()
        presenterTestOf({ CreateClubPresenter(FakeNavigator(CreateClubScreen), repository) }) {
            val blank = awaitUntil { it.domain != null }
            assertNull(blank.namesNote)
            val woods = typeMention(blank.about, "Rides at @wig", FakeMentions.WIGGLY_WOODS) { it.mentions }
            assertNull(woods.namesNote, "a trail is nobody")
            val named = typeMention(blank.about, "with @bo", "did:plc:bob") { it.mentions }
            assertEquals(MentionTexts.anyoneReadsNames, named.namesNote)
            val asked = mentions.asked.size
            named.eventSink(CreateClubEvent.VisibilityChanged(ClubVisibility.PRIVATE))
            assertNull(awaitUntil { it.visibility == ClubVisibility.PRIVATE }.namesNote)
            named.eventSink(CreateClubEvent.VisibilityChanged(ClubVisibility.UNLISTED))
            assertEquals(MentionTexts.anyoneReadsNames, awaitUntil { it.visibility == ClubVisibility.UNLISTED }.namesNote)
            assertEquals(asked, mentions.asked.size, "the note asks the server nothing")
            assertEquals(listOf("description"), mentions.asked.first()["clubText"])
            assertNull(mentions.asked.first()["club"], "there is no club yet")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun editingAClubWhoseReadersArentKnownDoesntSayAnyoneCanReadIt() = runTest {
        club = fakeClubView(roles = listOf("owner", "member"))
        val repository = clubs()
        val screen = EditClubProfileScreen("did:plc:lonepeak")
        actAsClub(AppScopes.CLUB_SCOPE)
        for ((failing, note) in listOf(true to null, false to MentionTexts.anyoneReadsNames)) {
            failingClub = failing
            presenterTestOf({ EditClubProfilePresenter(screen, FakeNavigator(screen), repository, signIn) }) {
                val read = awaitUntil { it.visibilityKnown != failing && (it.loaded || it.loadError != null) }
                val named = typeMention(read.about, "with @bo", "did:plc:bob") { it.mentions }
                assertEquals(note, named.namesNote)
                cancelAndIgnoreRemainingEvents()
            }
        }
    }

    @Test
    fun aRecreatedCreateClubKeepsWhomItsDescriptionNames() = runTest {
        val repository = clubs()
        val retained = RetainedStateRegistry()
        var saveable by mutableStateOf(SaveableStateRegistry(null) { true })
        var shown by mutableStateOf(true)
        var meanwhile: CreateClubState? = null
        presenterTestOf({
            withCompositionLocals(LocalRetainedStateRegistry provides retained, LocalSaveableStateRegistry provides saveable) {
                if (shown) CreateClubPresenter(FakeNavigator(CreateClubScreen), repository) else assertNotNull(meanwhile)
            }
        }) {
            val blank = awaitUntil { it.domain != null }
            typeMention(blank.about, "Ask @bo", "did:plc:bob") { it.mentions }

            // What an Android configuration change does: saved state is restored into a new registry, retained state is kept.
            val saved = saveable.performSave()
            retained.saveAll()
            meanwhile = blank
            shown = false
            awaitUntil { it === meanwhile }
            saveable = SaveableStateRegistry(saved) { true }
            shown = true

            val back = awaitUntil { it !== meanwhile }
            assertEquals("Ask @bob.test ", back.about.text.toString())
            assertEquals(listOf("did:plc:bob"), back.mentions.draft.links.map { it.target })
            assertEquals(MentionTexts.anyoneReadsNames, back.namesNote)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun theThreadsAuthorCarriesTheirRoleInTheClub() = runTest {
        club = fakeClubView(roles = listOf("member"))
        threads = listOf(thread("3ka"), thread("3kmod", author = "did:plc:carol"))
        memberRoles = mapOf("did:plc:carol" to listOf("moderator", "member"))
        val repository = clubs()
        presenterTestOf({ threadPage(repository, threads[1].uri.value) }) {
            val page = awaitUntil { it.page?.authorRole != null }.page!!
            assertEquals(AppText.named("club_role_moderator"), page.authorRole)
            cancelAndIgnoreRemainingEvents()
        }
        // A plain member, Bob, has no badge.
        presenterTestOf({ threadPage(repository, threads[0].uri.value) }) {
            val page = awaitUntil { it.page != null }.page!!
            assertEquals(null, page.authorRole)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun anAuthorDeletesTheirThreadOnceConfirmedAndLeaves() = runTest {
        club = fakeClubView(roles = listOf("member"))
        threads = listOf(thread("3kown", author = "did:plc:alice"))
        val repository = clubs()
        val navigator = FakeNavigator(ClubScreen("x"), ClubThreadScreen("did:plc:lonepeak", threads[0].uri.value))
        presenterTestOf({ threadPage(repository, threads[0].uri.value, navigator) }) {
            val loaded = awaitUntil { it.page != null }
            loaded.eventSink(ClubThreadEvent.Menu(ClubThreadMenuItem.Delete))
            awaitUntil { it.page?.confirmDelete == true }.eventSink(ClubThreadEvent.ConfirmDelete)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun pinningWithoutASessionAsTheClubAsksToSignInAsItAndAReaderCantLike() = runTest {
        club = fakeClubView(roles = listOf("owner", "member"))
        threads = listOf(thread("3ka"))
        val repository = clubs()
        presenterTestOf({ threadPage(repository, threads[0].uri.value) }) {
            val page = awaitUntil { it.page?.canPin == true }
            page.eventSink(ClubThreadEvent.Menu(ClubThreadMenuItem.Pin))
            awaitUntil { it.page?.pinNeedsClubSignIn == true }
            cancelAndIgnoreRemainingEvents()
        }
        club = fakeClubView(roles = null).copy(memberListVisibility = ClubMemberListVisibility.ANYONE)
        presenterTestOf({ threadPage(repository, threads[0].uri.value) }) {
            val page = awaitUntil { it.page != null }.page!!
            assertFalse(page.canInteract)
            assertFalse(page.offersLike)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Suppress("LongMethod") // Two presenter runs, each naming every repository the club page takes.
    @Test
    fun aMemberOfAClubThatShowsMembersIsAskedOnceAndNotNowSavesNothing() = runTest {
        club = fakeClubView(roles = listOf("member"), showsMembers = true)
        val repository = clubs()
        val lonePeak = Did("did:plc:lonepeak")
        presenterTestOf({
            ClubPresenter(
                ClubScreen("did:plc:lonepeak"),
                FakeNavigator(ClubScreen("x")),
                repository,
                auth,
                feed,
                activities,
                prefs,
                stats,
                discussions,
                signIn,
                embedSources,
                Clock.System,
                listingAsks,
                eventsRepo,
                trailsRepo,
                clubGoals,
                goalsRepo,
                vouches,
                PhotoReminderSetting(database),
            )
        }) {
            val asked = awaitUntil { it.askingListing }
            assertEquals(false, asked.shownToNonMembers, "not listed until they choose")
            asked.eventSink(ClubEvent.AnswerListing(show = false))
            val answered = awaitUntil { !it.askingListing }
            assertEquals(false, answered.shownToNonMembers)
            // The mark is written off the test scheduler, and leaving the presenter cancels it: wait for it first.
            awaitSettled { listingAsks.asked(repository.athlete, lonePeak) }
            cancelAndIgnoreRemainingEvents()
        }
        assertTrue(listingAsks.asked(repository.athlete, lonePeak))
        assertFalse(prefs.refresh().shownToNonMembers(lonePeak), "Not now writes no choice")
        presenterTestOf({
            ClubPresenter(
                ClubScreen("did:plc:lonepeak"),
                FakeNavigator(ClubScreen("x")),
                repository,
                auth,
                feed,
                activities,
                prefs,
                stats,
                discussions,
                signIn,
                embedSources,
                Clock.System,
                listingAsks,
                eventsRepo,
                trailsRepo,
                clubGoals,
                goalsRepo,
                vouches,
                PhotoReminderSetting(database),
            )
        }) {
            val again = awaitUntil { it.shownToNonMembers != null }
            assertFalse(again.askingListing, "a second visit doesn't ask")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun showMeShowsAtOnceAndIsQueuedToUpload() = runTest {
        club = fakeClubView(roles = listOf("member"), showsMembers = true)
        val repository = clubs()
        presenterTestOf({
            ClubPresenter(
                ClubScreen("did:plc:lonepeak"),
                FakeNavigator(ClubScreen("x")),
                repository,
                auth,
                feed,
                activities,
                prefs,
                stats,
                discussions,
                signIn,
                embedSources,
                Clock.System,
                listingAsks,
                eventsRepo,
                trailsRepo,
                clubGoals,
                goalsRepo,
                vouches,
                PhotoReminderSetting(database),
            )
        }) {
            awaitUntil { it.askingListing }.eventSink(ClubEvent.AnswerListing(show = true))
            val shown = awaitUntil { !it.askingListing && it.shownToNonMembers == true }
            assertNull(shown.error)
            // The state is optimistic: the write behind it lands off the test scheduler.
            awaitSettled { prefs.waiting.first() }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aClubThatKeepsItsMembersToItselfOffersNoListing() = runTest {
        club = fakeClubView(roles = listOf("member"))
        val repository = clubs()
        presenterTestOf({
            ClubPresenter(
                ClubScreen("did:plc:lonepeak"),
                FakeNavigator(ClubScreen("x")),
                repository,
                auth,
                feed,
                activities,
                prefs,
                stats,
                discussions,
                signIn,
                embedSources,
                Clock.System,
                listingAsks,
                eventsRepo,
                trailsRepo,
                clubGoals,
                goalsRepo,
                vouches,
                PhotoReminderSetting(database),
            )
        }) {
            val member = awaitUntil { it.listedHere != null }
            assertNull(member.shownToNonMembers)
            assertFalse(member.askingListing)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aNonMemberOfAClubThatShowsMembersGetsItsFeedButNotItsStats() = runTest {
        club = fakeClubView(showsMembers = true)
        val repository = clubs()
        presenterTestOf({
            ClubPresenter(
                ClubScreen("did:plc:lonepeak"),
                FakeNavigator(ClubScreen("x")),
                repository,
                auth,
                feed,
                activities,
                prefs,
                stats,
                discussions,
                signIn,
                embedSources,
                Clock.System,
                listingAsks,
                eventsRepo,
                trailsRepo,
                clubGoals,
                goalsRepo,
                vouches,
                PhotoReminderSetting(database),
            )
        }) {
            val outsider = awaitUntil { it.view != null }
            assertEquals(listOf(ClubTab.Feed, ClubTab.Events, ClubTab.About), outsider.tabs.toList())
            assertEquals(ClubTab.About, outsider.tab, "a non-member lands on About")
            assertNull(outsider.shownToNonMembers)
            outsider.eventSink(ClubEvent.SelectTab(ClubTab.Stats))
            outsider.eventSink(ClubEvent.SelectTab(ClubTab.Feed))
            assertEquals(ClubTab.Feed, awaitUntil { it.tab == ClubTab.Feed }.tab)
            assertTrue(queries.none { GetClubStats.method.nsid in it }, "stats are members-only")
            assertTrue(queries.none { Nsid.CLUB_GET_THREADS in it }, "and so are discussions")
            cancelAndIgnoreRemainingEvents()
        }
    }

    // Club moderation (clubs/club-moderation): the review, the reports banner, rules on joining, bans, and the author's notice.

    private val lonePeak = "did:plc:lonepeak"
    private val discussionUri = "at:space/$lonePeak/${Nsid.SPACE_CLUB_DISCUSSION}/self"
    private val sellThread = "$discussionUri/did:plc:dave/${Nsid.CLUB_THREAD}/3ksell"
    private val rudeComment = "$discussionUri/did:plc:bob/${Nsid.FEED_COMMENT}/3kc1"

    private fun subjectJson(subject: String, count: Int = 1, author: String? = null) =
        """{"subject":"$subject","status":"open","createdAt":"2026-12-01T10:00:00Z","updatedAt":"2026-12-01T10:00:00Z",""" +
            """"reportCount":$count${author?.let { ""","actor":{"did":"$it"}""" }.orEmpty()}}"""

    private fun reportEvent(id: String, subject: String, reasonType: String, rule: String? = null, reason: String? = null) =
        """{"eventId":"$id","createdAt":"2026-12-01T10:0$id:00Z","subject":"$subject",""" +
            """"event":{"${'$'}type":"org.atgrp.mod.defs#reportEvent","reasonType":"$reasonType"""" +
            rule?.let { ""","rule":"$it"""" }.orEmpty() +
            reason?.let { ""","reason":"$it"""" }.orEmpty() +
            "}}"

    /** Dave's thread selling a bike, reported twice for breaking "Lights after dusk" and once as spam, then Bob's comment. */
    private fun twoReports() {
        openSubjects = listOf(subjectJson(sellThread, 3, "did:plc:dave"), subjectJson(rudeComment, 1, "did:plc:bob"))
        subjectHistories[sellThread] =
            """{"events":[${reportEvent("1", sellThread, ModReasonType.VIOLATION, rule = "r2")},""" +
                """${reportEvent("2", sellThread, ModReasonType.SPAM, reason = "Third sale post")},""" +
                """${reportEvent("3", sellThread, ModReasonType.VIOLATION, rule = "r2")}],""" +
                """"record":{"uri":"$sellThread","cid":"bafyxxxx","createdAt":"2026-12-01T09:00:00Z","takenDown":false,""" +
                """"value":{"${'$'}type":"${Nsid.CLUB_THREAD}","title":"Selling my Stumpjumper","createdAt":"2026-12-01T09:00:00Z"}}}"""
    }

    @Composable
    private fun review(repository: ClubRepository, subject: String? = null, navigator: FakeNavigator = FakeNavigator(ClubScreen("x"))) =
        ClubReviewPresenter(ClubReviewScreen(lonePeak, subject), navigator, repository, moderation, profiles, signIn)

    @Test
    fun theReviewShowsTheOldestReportFirstAndKeepMovesToTheNext() = runTest {
        club = fakeClubView(roles = listOf("moderator", "member"))
        twoReports()
        val repository = clubs()
        actAsClub(AppScopes.CLUB_SCOPE)
        presenterTestOf({ review(repository) }) {
            val first = awaitUntil { it.shownDetail != null }
            assertTrue(subjectQueries.single().let { "status=open" in it && "sort=oldest" in it }, "oldest open first")
            assertEquals(listOf(sellThread, rudeComment), first.reports.map { it.subject })
            assertEquals(ReviewSubjectKind.Thread, first.current?.kind)
            assertEquals(ClubModerationTexts.position(1, 2), first.position)
            val detail = first.shownDetail!!
            assertEquals("Selling my Stumpjumper", (detail.subject as ReviewSubject.Thread).title)
            assertEquals(listOf(ReviewReason(ModReasonType.VIOLATION, 2), ReviewReason(ModReasonType.SPAM, 1)), detail.reasons)
            assertEquals(listOf("Third sale post"), detail.notes.map { it.text })
            assertEquals("Lights after dusk", detail.citedRule)
            assertTrue(first.canAnswer)
            assertTrue(first.offersLabels && first.offersMemberActions)

            first.eventSink(ClubReviewEvent.Answer(ReviewAnswer.KEEP))
            val second = awaitUntil { it.index == 1 }
            assertEquals(1, second.answered)
            assertEquals(rudeComment, second.current?.subject)
            assertEquals(listOf(sellThread), second.answeredSubjects, "the side pane marks it answered")
            assertEquals(1, second.waitingCount)
            val update = AtJson.parseToJsonElement(subjectUpdates.single()).jsonObject
            assertEquals(sellThread, update.getValue("subject").jsonPrimitive.content)
            assertEquals("resolved", update.getValue("status").jsonPrimitive.content)
            assertEquals("keep", update.getValue("note").jsonPrimitive.content)
            assertTrue(labelPuts.isEmpty(), "Keep labels nothing")

            awaitUntil { it.index == 1 && it.shownDetail != null }.eventSink(ClubReviewEvent.Skip)
            val done = awaitUntil { it.done }
            assertEquals(1, done.answered)
            assertEquals(1, done.skipped)
            assertNull(done.position)
            assertNull(done.current)
            assertEquals(1, subjectUpdates.size, "Skip leaves the report open")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun takeDownAsksWhichRuleFirstAndADoubleConfirmWritesOnce() = runTest {
        club = fakeClubView(roles = listOf("owner", "member"))
        twoReports()
        val repository = clubs()
        actAsClub(AppScopes.CLUB_SCOPE)
        presenterTestOf({ review(repository) }) {
            awaitUntil { it.canAnswer }.eventSink(ClubReviewEvent.Answer(ReviewAnswer.TAKE_DOWN))
            val confirming = awaitUntil { it.confirming != null }
            assertEquals(ReviewConfirm(ReviewAnswer.TAKE_DOWN, "r2"), confirming.confirming, "the rule reporters cited, chosen")
            assertTrue(subjectUpdates.isEmpty() && labelPuts.isEmpty(), "nothing sent before Confirm")
            confirming.eventSink(ClubReviewEvent.PickRule("r1"))
            val picked = awaitUntil { it.confirming?.rule == "r1" }

            updateGate = CompletableDeferred()
            picked.eventSink(ClubReviewEvent.Confirm)
            picked.eventSink(ClubReviewEvent.Confirm)
            val answering = awaitUntil { it.answering }
            assertFalse(answering.canAnswer)
            updateGate?.complete(Unit)
            val next = awaitUntil { it.index == 1 && !it.answering }
            assertNull(next.confirming)
            assertEquals(1, labelPuts.size, "labelled once")
            assertEquals(1, subjectUpdates.size, "resolved once")
            val label = AtJson.parseToJsonElement(labelPuts.single()).jsonObject
            assertEquals(discussionUri, label.getValue("space").jsonPrimitive.content)
            val record = label.getValue("record").jsonObject
            assertEquals(LabelValue.TAKEDOWN, record.getValue("val").jsonPrimitive.content)
            val reason = record.getValue(CLUB_LABEL_REASON_KEY).jsonObject
            assertEquals(ModReasonType.VIOLATION, reason.getValue("reasonType").jsonPrimitive.content, "the reason most reporters gave")
            assertEquals("No drop", reason.getValue("rule").jsonPrimitive.content, "the rule the moderator named")
            val note = AtJson.parseToJsonElement(subjectUpdates.single()).jsonObject.getValue("note").jsonPrimitive.content
            assertEquals("take_down; rule: No drop", note)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aSubjectAnAppealReopenedShowsTheAppealAndNoUnnamedReasons() = runTest {
        club = fakeClubView(roles = listOf("moderator", "member"))
        twoReports()
        subjectHistories[sellThread] =
            """{"events":[${reportEvent("1", sellThread, ModReasonType.VIOLATION, rule = "r2")},""" +
                """{"eventId":"4","createdAt":"2026-12-01T11:00:00Z","subject":"$sellThread",""" +
                """"event":{"${'$'}type":"org.atgrp.mod.defs#statusEvent","status":"resolved","note":"take_down; rule: No drop"}},""" +
                """{"eventId":"5","createdAt":"2026-12-01T12:00:00Z","subject":"$sellThread",""" +
                """"event":{"${'$'}type":"org.atgrp.mod.defs#appealEvent","note":"  It's for members  "}}]}"""
        val repository = clubs()
        actAsClub(AppScopes.CLUB_SCOPE)
        presenterTestOf({ review(repository) }) {
            val detail = awaitUntil { it.shownDetail != null }.shownDetail!!
            assertEquals(ReviewAppeal(Instant.parse("2026-12-01T12:00:00Z"), "It's for members"), detail.appeal)
            assertEquals(emptyList(), detail.reasons, "no unnamed reason stands in for the appeal")
            assertEquals(1, detail.history.size)
            assertEquals(ModReasonType.VIOLATION, detail.labelReasonType, "upholding it keeps the reason the answered reports gave")
            assertEquals(sellThread, detail.reportSubject)
            cancelAndIgnoreRemainingEvents()
        }
    }

    private fun clubLabelEvent(id: String, at: String, value: String, deleted: Boolean = false) =
        """{"eventId":"$id","createdAt":"$at","subject":"$sellThread","event":{"${'$'}type":"org.atgrp.mod.defs#labelEvent",""" +
            """"uri":"$discussionUri/$lonePeak/${Nsid.LABEL_RECORD}/3klab","val":"$value","deleted":$deleted}}"""

    @Test
    fun anAppealOfALiveTakedownOffersReverseWhichDeletesTheLabelAndResolves() = runTest {
        club = fakeClubView(roles = listOf("moderator", "member"))
        twoReports()
        subjectHistories[sellThread] =
            """{"events":[${reportEvent("1", sellThread, ModReasonType.VIOLATION)},""" +
                "${clubLabelEvent("3", "2026-12-01T10:30:00Z", LabelValue.TAKEDOWN)}," +
                """{"eventId":"4","createdAt":"2026-12-01T11:00:00Z","subject":"$sellThread",""" +
                """"event":{"${'$'}type":"org.atgrp.mod.defs#statusEvent","status":"resolved","note":"take_down"}},""" +
                """{"eventId":"5","createdAt":"2026-12-01T12:00:00Z","subject":"$sellThread",""" +
                """"event":{"${'$'}type":"org.atgrp.mod.defs#appealEvent"}}]}"""
        val repository = clubs()
        actAsClub(AppScopes.CLUB_SCOPE)
        presenterTestOf({ review(repository) }) {
            val loaded = awaitUntil { it.canAnswer }
            assertEquals(LabelValue.TAKEDOWN, loaded.shownDetail!!.appeal?.label)
            assertTrue(loaded.offersReverse)
            assertEquals(ClubModerationTexts.keep(LabelValue.TAKEDOWN), loaded.keepText)
            assertEquals(listOf(ReviewAnswer.HIDE, ReviewAnswer.REMOVE, ReviewAnswer.BAN), ReviewAnswer.entries.filter(loaded::inMenu))

            loaded.eventSink(ClubReviewEvent.Answer(ReviewAnswer.REVERSE))
            val confirming = awaitUntil { it.confirming != null }
            assertEquals(ReviewConfirm(ReviewAnswer.REVERSE), confirming.confirming)
            assertFalse(confirming.confirming!!.destructive)
            assertTrue(subjectUpdates.isEmpty(), "nothing before it's confirmed")
            confirming.eventSink(ClubReviewEvent.Confirm)
            // The comment's own detail, not the thread's still shown while it loads.
            val next = awaitUntil { it.index == 1 && it.shownDetail?.subject == ReviewSubject.Unavailable(ReviewSubjectKind.Comment) }
            assertEquals(1, next.answered)
            assertEquals(listOf("deleteRecord"), hostCalls.filter { it == "deleteRecord" })
            assertTrue(labelPuts.isEmpty())
            val note = AtJson.parseToJsonElement(subjectUpdates.single()).jsonObject.getValue("note").jsonPrimitive.content
            assertEquals("reverse", note)
            assertFalse(next.offersReverse, "a report nobody appealed offers no Reverse")
            assertEquals(ClubModerationTexts.answer(ReviewAnswer.KEEP), next.keepText)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun anAnswerTheClubReversedOnAppealReadsSoInTheHistory() {
        assertEquals(ReviewOutcome.Reversed, ReviewDetails.outcomeOf("reverse"))
    }

    @Test
    fun cancellingAConfirmationSendsNothing() = runTest {
        club = fakeClubView(roles = listOf("owner", "member"))
        twoReports()
        val repository = clubs()
        actAsClub(AppScopes.CLUB_SCOPE)
        presenterTestOf({ review(repository) }) {
            awaitUntil { it.canAnswer }.eventSink(ClubReviewEvent.Answer(ReviewAnswer.BAN))
            val confirming = awaitUntil { it.confirming != null }
            assertEquals(ReviewConfirm(ReviewAnswer.BAN), confirming.confirming)
            confirming.eventSink(ClubReviewEvent.CancelConfirm)
            val cancelled = awaitUntil { it.confirming == null }
            assertEquals(0, cancelled.index)
            assertTrue(subjectUpdates.isEmpty() && labelPuts.isEmpty())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aReviewOpenedOnOneReportStartsThere() = runTest {
        club = fakeClubView(roles = listOf("moderator", "member"))
        twoReports()
        val repository = clubs()
        actAsClub(AppScopes.CLUB_SCOPE)
        presenterTestOf({ review(repository, subject = rudeComment) }) {
            val opened = awaitUntil { it.reports.isNotEmpty() && it.current?.subject == rudeComment }
            assertEquals(1, opened.index)
            assertEquals(ReviewSubjectKind.Comment, opened.current?.kind)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aSessionAsTheClubFromBeforeModerationAsksToSignInAsItAgain() = runTest {
        club = fakeClubView(roles = listOf("owner", "member"))
        twoReports()
        val repository = clubs()
        actAsClub()
        presenterTestOf({ review(repository) }) {
            val loaded = awaitUntil { it.canAnswer }
            loaded.eventSink(ClubReviewEvent.Answer(ReviewAnswer.HIDE))
            val asked = awaitUntil { !it.canReview }
            assertFalse(asked.canAnswer)
            assertEquals(0, asked.index, "still on the report")
            assertNull(asked.error)
            assertTrue(labelPuts.isEmpty() && subjectUpdates.isEmpty(), "nothing labelled or resolved")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun withoutASessionAsTheClubTheReviewOffersSigningInAsIt() = runTest {
        club = fakeClubView(roles = listOf("moderator", "member"))
        twoReports()
        val repository = clubs()
        presenterTestOf({ review(repository) }) {
            val signIn = awaitUntil { !it.canReview && it.clubName != null }
            assertFalse(signIn.canAnswer)
            assertTrue(subjectQueries.isEmpty(), "the queue isn't asked for")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aFailedAnswerSaysWhyAndStaysOnTheReport() = runTest {
        club = fakeClubView(roles = listOf("moderator", "member"))
        twoReports()
        failingUpdate = true
        val repository = clubs()
        actAsClub(AppScopes.CLUB_SCOPE)
        presenterTestOf({ review(repository) }) {
            awaitUntil { it.canAnswer }.eventSink(ClubReviewEvent.Answer(ReviewAnswer.KEEP))
            val failed = awaitUntil { it.error != null }
            assertEquals(UiError.Kind.AnswerClubReport, failed.error?.kind)
            assertEquals(0, failed.index)
            assertEquals(0, failed.answered)
            failed.eventSink(ClubReviewEvent.DismissError)
            assertNull(awaitUntil { it.error == null }.error)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun moderatorsSeeTheReportsBannerAndBannedRequestsAreMarked() = runTest {
        club = fakeClubView(roles = listOf("owner", "member"))
        twoReports()
        bannedDids = listOf("did:plc:dana")
        val repository = clubs()
        actAsClub(AppScopes.CLUB_SCOPE)
        val screen = ClubSettingsScreen(lonePeak)
        val navigator = FakeNavigator(screen)
        presenterTestOf({ ClubSettingsPresenter(screen, navigator, repository, discussions, moderation, signIn, vouches) }) {
            val loaded = awaitUntil { it.reportsWaiting == 2 && it.requests.isNotEmpty() && it.banned.isNotEmpty() }
            assertTrue(loaded.showsReportsBanner)
            assertTrue(loaded.isBanned(loaded.requests.single { it.requester.did.value == "did:plc:dana" }))
            loaded.eventSink(ClubSettingsEvent.Review)
            assertEquals(ClubReviewScreen(lonePeak), navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun withNothingToReviewThereIsNoBanner() = runTest {
        club = fakeClubView(roles = listOf("owner", "member"))
        val repository = clubs()
        actAsClub(AppScopes.CLUB_SCOPE)
        val screen = ClubSettingsScreen(lonePeak)
        presenterTestOf({ ClubSettingsPresenter(screen, FakeNavigator(screen), repository, discussions, moderation, signIn, vouches) }) {
            val loaded = awaitUntil { it.canAct && it.requests.isNotEmpty() }
            awaitSettled { subjectQueries.isNotEmpty() }
            testScheduler.runCurrent()
            val settled = mostRecentItemOr(loaded)
            assertEquals(0, settled.reportsWaiting)
            assertFalse(settled.showsReportsBanner)
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** A club that approved the viewer's request, which they haven't confirmed. */
    private fun approvedClub() =
        fakeClubView().let {
            it.copy(basic = it.basic.copy(viewer = ClubViewerState(member = false, roles = emptyList(), unconfirmed = true)))
        }

    private fun feedReads() = queries.count { GetClubFeed.method.nsid in it }

    @Test
    fun anApprovedClubsFeedWaitsUntilTheAppViewCountsTheViewer() = runTest {
        club = approvedClub()
        countedAfter = 3
        val repository = clubs()
        presenterTestOf({ clubPage(repository) }) {
            val opened = awaitUntil { it.view != null && it.feed.refresh == LoadStatus.Loading }
            assertEquals(ClubAction.Member, opened.action)
            val loaded = awaitUntil { state ->
                assertFalse(state.feed.refresh is LoadStatus.Failed, "the feed never fails while the AppView catches up")
                state.feed.hasAnswer
            }
            assertEquals(true, loaded.view?.basic?.viewer?.member)
            assertEquals(1, feedReads(), "asked for once, when it can be answered")
            assertEquals(4, clubReads.get(), "and the club no more once it counts them")
            assertEquals(true, repository.membershipsHere.value[Did(lonePeak)], "confirmed")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aViewerTheAppViewNeverCountsSeesTheFeedFailAndMayRetry() = runTest {
        club = approvedClub()
        countedAfter = Int.MAX_VALUE
        val repository = clubs()
        presenterTestOf({ clubPage(repository) }) {
            val failed = awaitUntil { it.feed.refresh is LoadStatus.Failed }
            assertEquals(1 + MAX_MEMBER_WAITS, clubReads.get(), "it stops asking")
            countedAfter = 0
            failed.eventSink(ClubEvent.RetryFeed)
            assertEquals(LoadStatus.Idle, awaitUntil { it.feed.hasAnswer }.feed.refresh)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aFailedConfirmationDoesntWait() = runTest {
        club = approvedClub()
        countedAfter = Int.MAX_VALUE
        failingConfirmation = true
        val repository = clubs()
        presenterTestOf({ clubPage(repository) }) {
            awaitUntil { it.feed.refresh is LoadStatus.Failed }
            assertEquals(1, clubReads.get())
            assertNull(repository.membershipsHere.value[Did(lonePeak)])
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun joiningFromThePageWaitsForTheAppViewToo() = runTest {
        club = fakeClubView(policy = "open").copy(rules = emptyList())
        joinAnswer = "admitted"
        countedAfter = 3
        val repository = clubs()
        presenterTestOf({ clubPage(repository) }) {
            awaitUntil { it.view != null }.eventSink(ClubEvent.Join)
            awaitUntil { state ->
                assertFalse(state.feed.refresh is LoadStatus.Failed, "the feed never fails while the AppView catches up")
                state.action == ClubAction.Member && state.feed.hasAnswer
            }
            assertEquals(1, feedReads())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun leavingAClubJustJoinedDoesntJoinItAgain() = runTest {
        club = fakeClubView(policy = "open").copy(rules = emptyList())
        joinAnswer = "admitted"
        countedAfter = Int.MAX_VALUE
        val repository = clubs()
        presenterTestOf({ clubPage(repository) }) {
            awaitUntil { it.view != null }.eventSink(ClubEvent.Join)
            val joined = awaitUntil { it.action == ClubAction.Member && it.feed.refresh is LoadStatus.Failed }
            assertEquals(1, confirmations.get())
            // The AppView reads that their confirmation went before it reads that the club let them go.
            club = approvedClub()
            val reads = clubReads.get()
            joined.eventSink(ClubEvent.Leave)
            awaitUntil { it.joined == false && it.view?.basic?.viewer?.unconfirmed == true }
            awaitSettled { clubReads.get() > reads }
            cancelAndIgnoreRemainingEvents()
        }
        // The page opened anew reads the same, and doesn't join either.
        presenterTestOf({ clubPage(repository) }) {
            awaitUntil { it.feed.refresh is LoadStatus.Failed }
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(1, confirmations.get())
        assertEquals(false, repository.membershipsHere.value[Did(lonePeak)])
    }

    @Test
    fun joiningAClubWithRulesAsksToAgreeToThemFirst() = runTest {
        club = fakeClubView(policy = "open")
        joinAnswer = "admitted"
        val repository = clubs()
        presenterTestOf({ clubPage(repository) }) {
            val loaded = awaitUntil { it.view != null }
            assertEquals(ClubAction.Join, loaded.action)
            loaded.eventSink(ClubEvent.Join)
            val asked = awaitUntil { it.rulesOpen }
            assertTrue(hostCalls.isEmpty(), "nothing sent before agreeing")
            asked.eventSink(ClubEvent.CloseRules)
            awaitUntil { !it.rulesOpen }.eventSink(ClubEvent.Join)
            awaitUntil { it.rulesOpen }.eventSink(ClubEvent.AgreeAndJoin)
            val joined = awaitUntil { it.action == ClubAction.Member }
            assertFalse(joined.rulesOpen)
            assertEquals(listOf("requestJoin"), hostCalls)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aClubWithoutRulesJoinsAtOnce() = runTest {
        club = fakeClubView(policy = "open").copy(rules = emptyList())
        joinAnswer = "admitted"
        val repository = clubs()
        presenterTestOf({ clubPage(repository) }) {
            awaitUntil { it.view != null }.eventSink(ClubEvent.Join)
            val joined = awaitUntil { it.action == ClubAction.Member }
            assertFalse(joined.rulesOpen)
            assertEquals(listOf("requestJoin"), hostCalls)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aBannedViewerIsOfferedNeitherJoinNorLeave() = runTest {
        club =
            fakeClubView(policy = "open").let {
                it.copy(basic = it.basic.copy(viewer = ClubViewerState(member = false, roles = emptyList(), banned = true)))
            }
        val repository = clubs()
        presenterTestOf({ clubPage(repository) }) {
            assertEquals(ClubAction.Banned, awaitUntil { it.view != null }.action)
            cancelAndIgnoreRemainingEvents()
        }
    }

    private fun labelled(thread: ClubThreadView, value: String) = thread.copy(labels = listOf(LabelView(Did(lonePeak), value = value)))

    @Test
    fun theAuthorSeesTheClubsTakedownAndAppealsIt() = runTest {
        club = fakeClubView(roles = listOf("member"))
        threads = listOf(labelled(thread("3kown", author = "did:plc:alice"), LabelValue.TAKEDOWN))
        selfEvents +=
            """{"eventId":"l1","createdAt":"2026-12-02T10:00:00Z","subject":"x",""" +
                """"event":{"${'$'}type":"org.atgrp.mod.defs#labelEvent","uri":"at:space/x","val":"!takedown"}}"""
        val repository = clubs()
        presenterTestOf({ threadPage(repository, threads[0].uri.value) }) {
            val loaded = awaitUntil { it.page?.notice != null }
            val page = loaded.page!!
            val notice = page.notice!!
            assertTrue(notice.takenDown)
            assertEquals(AppealState.None, notice.appeal)
            assertTrue(notice.offersAppeal)
            assertEquals(ClubThreadShown.Whole, page.shown, "its author still sees it whole")
            assertFalse(page.canReport, "no reporting one's own thread")

            loaded.eventSink(ClubThreadEvent.Appeal)
            val appealing = awaitUntil { it.page?.appealing == true }
            appealing.appealNote.setTextAndPlaceCursorAtEnd("It was a joke")
            appealing.eventSink(ClubThreadEvent.SendAppeal)
            val waiting = awaitUntil { it.page?.notice?.appeal == AppealState.Waiting }
            val waitingPage = waiting.page!!
            assertFalse(waitingPage.appealing)
            assertFalse(waitingPage.notice!!.offersAppeal)
            val appeal = AtJson.parseToJsonElement(appeals.single()).jsonObject
            assertEquals(lonePeak, appeal.getValue("group").jsonPrimitive.content)
            assertEquals("$discussionUri/did:plc:alice/${Nsid.CLUB_THREAD}/3kown", appeal.getValue("subject").jsonPrimitive.content)
            assertEquals("It was a joke", appeal.getValue("note").jsonPrimitive.content)
            cancelAndIgnoreRemainingEvents()
        }
    }

    private fun selfLabel(id: String, at: Instant, deleted: Boolean = false, value: String = "!takedown", rkey: String = "3klab") =
        """{"eventId":"$id","createdAt":"$at","subject":"x","event":{"${'$'}type":"org.atgrp.mod.defs#labelEvent",""" +
            """"uri":"at:space/$lonePeak/${Nsid.SPACE_CLUB_DISCUSSION}/self/$lonePeak/${Nsid.LABEL_RECORD}/$rkey",""" +
            """"val":"$value","deleted":$deleted}}"""

    private fun selfAppeal(id: String, at: Instant) =
        """{"eventId":"$id","createdAt":"$at","subject":"x","event":{"${'$'}type":"org.atgrp.mod.defs#appealEvent"}}"""

    @Test
    fun theAuthorSeesForAWhileThatTheClubReversedItsTakedown() = runTest {
        club = fakeClubView(roles = listOf("member"))
        threads = listOf(thread("3kown", author = "did:plc:alice"))
        val now = Clock.System.now()
        selfEvents += listOf(selfLabel("l1", now - 3.days), selfAppeal("a1", now - 2.days), selfLabel("l2", now - 1.days, deleted = true))
        val repository = clubs()
        presenterTestOf({ threadPage(repository, threads[0].uri.value) }) {
            val notice = awaitUntil { it.page?.notice != null }.page!!.notice!!
            assertEquals(AppealState.Reversed, notice.appeal)
            assertFalse(notice.offersAppeal)
            assertEquals(AppText.named("club_notice_reversed"), ClubModerationTexts.noticeTitle(notice))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aReversalWeeksAgoShowsNoNotice() = runTest {
        club = fakeClubView(roles = listOf("member"))
        threads = listOf(thread("3kown", author = "did:plc:alice"))
        val now = Clock.System.now()
        selfEvents += listOf(selfLabel("l1", now - 30.days), selfAppeal("a1", now - 29.days), selfLabel("l2", now - 8.days, deleted = true))
        val repository = clubs()
        presenterTestOf({ threadPage(repository, threads[0].uri.value) }) {
            val loaded = awaitUntil { it.page != null }
            testScheduler.advanceUntilIdle()
            assertNull(mostRecentItemOr(loaded).page!!.notice)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun theAuthorsAppealReadsUpheldOrReversedFromTheirHistory() {
        val now = Instant.parse("2026-12-05T10:00:00Z")
        fun events(vararg json: String) = json.map { AtJson.decodeFromString(ModEventView.serializer(), it) }
        val resolved =
            """{"eventId":"s1","createdAt":"${now + 3.hours}","subject":"x",""" +
                """"event":{"${'$'}type":"org.atgrp.mod.defs#statusEvent","status":"resolved"}}"""
        val labelled = selfLabel("l1", now)
        val appealed = selfAppeal("a1", now + 1.hours)
        assertEquals(AppealState.None, ClubModerationNotices.appealState(events(labelled)))
        assertEquals(AppealState.Waiting, ClubModerationNotices.appealState(events(labelled, appealed)))
        assertEquals(AppealState.Upheld, ClubModerationNotices.appealState(events(labelled, appealed, resolved)))
        val reversed = events(labelled, appealed, selfLabel("l2", now + 2.hours, deleted = true), resolved)
        assertEquals(AppealState.Reversed, ClubModerationNotices.appealState(reversed))
        assertEquals(ClubModerationNotices.Reversal("!takedown", now + 2.hours), ClubModerationNotices.reversal(reversed))
        assertNull(ClubModerationNotices.reversal(events(labelled, appealed, resolved)))
    }

    @Test
    fun deletingAnotherLabelAfterAnAppealReversesNothing() {
        val now = Instant.parse("2026-12-05T10:00:00Z")
        fun events(vararg json: String) = json.map { AtJson.decodeFromString(ModEventView.serializer(), it) }
        val other = selfLabel("o1", now, value = "spoiler", rkey = "3kother")
        val takenDown = selfLabel("l1", now + 1.minutes)
        val appealed = selfAppeal("a1", now + 1.hours)
        val otherGone = selfLabel("o2", now + 2.hours, deleted = true, value = "spoiler", rkey = "3kother")
        val history = events(other, takenDown, appealed, otherGone)
        assertEquals(AppealState.Waiting, ClubModerationNotices.appealState(history), "the takedown is still live")
        assertNull(ClubModerationNotices.reversal(history))
        // With only a non-action label, deleting it after an appeal isn't a reversal either.
        assertEquals(AppealState.Waiting, ClubModerationNotices.appealState(events(other, appealed, otherGone)))
    }

    @Test
    fun aHiddenThreadStaysCollapsedUntilShownAndOthersGetNoNotice() = runTest {
        club = fakeClubView(roles = listOf("member"))
        threads = listOf(labelled(thread("3ka"), LabelValue.HIDE), labelled(thread("3kb"), LabelValue.TAKEDOWN))
        val repository = clubs()
        presenterTestOf({ threadPage(repository, threads[0].uri.value) }) {
            val loaded = awaitUntil { it.page != null }
            val hidden = loaded.page!!
            assertEquals(ClubThreadShown.Hidden, hidden.shown)
            assertNull(hidden.notice, "only its author is told")
            loaded.eventSink(ClubThreadEvent.ShowHidden)
            assertEquals(ClubThreadShown.Whole, awaitUntil { it.page?.revealed == true }.page!!.shown)
            cancelAndIgnoreRemainingEvents()
        }
        presenterTestOf({ threadPage(repository, threads[1].uri.value) }) {
            val loaded = awaitUntil { it.page != null }
            assertEquals(ClubThreadShown.TakenDown, loaded.page!!.shown)
            loaded.eventSink(ClubThreadEvent.ShowHidden)
            testScheduler.runCurrent()
            assertEquals(ClubThreadShown.TakenDown, mostRecentItemOr(loaded).page!!.shown, "a takedown can't be shown")
            assertTrue(selfEvents.isEmpty() && appeals.isEmpty())
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** Lone Peak Riders as an approved steward organization, with the viewer holding [roles]. */
    private fun stewardClub(roles: List<String> = listOf("owner", "member")) =
        fakeClubView(roles = roles)
            .let { it.copy(basic = it.basic.copy(kind = ClubKind.ORGANIZATION)) }
            .copy(stewardship = ClubStewardshipView(ClubStewardshipState.APPROVED, trailCount = 2, decidedAt = Clock.System.now()))

    private fun trail(name: String) =
        ClubTrailView(
            AtUri("at://did:plc:importer/${Nsid.FEED_PATH}/${name.lowercase().replace(' ', '-')}"),
            kind = ClubTrailKind.PATH,
            name = name,
        )

    @Test
    fun ourTrailsPostAsTheClubMovesTheRowAtOnce() = runTest {
        club = stewardClub()
        clubTrails = listOf(trail("Corner Canyon"), trail("Ghost Falls"))
        val repository = clubs()
        actAsClub(AppScopes.CLUB_SCOPE)
        presenterTestOf({ clubPage(repository) }) {
            val loaded = awaitUntil { it.isSteward && ClubTab.Trails in it.tabs }
            loaded.eventSink(ClubEvent.SelectTab(ClubTab.Trails))
            val listed = awaitUntil { it.trailGroups.open.size == 2 }
            assertTrue(listed.canPostTrails, "an owner of a steward posts its updates")
            val corner = listed.trailGroups.open.first { it.name == "Corner Canyon" }
            listed.eventSink(ClubEvent.ChangeTrailStatus(corner.uri))
            val sheet = awaitUntil { it.statusSheet != null }.statusSheet!!
            assertEquals(AppText.written("Corner Canyon"), sheet.title)
            sheet.eventSink(TrailStatusEvent.SetClosed(true))
            awaitUntil { it.statusSheet?.closed == true }.statusSheet!!.eventSink(TrailStatusEvent.Post)
            val posted = awaitUntil { it.statusSheet == null && it.trailGroups.closed.isNotEmpty() }
            assertEquals(listOf("Corner Canyon"), posted.trailGroups.closed.map { it.name }, "moved to Closed before the AppView lists it")
            val record = AtJson.parseToJsonElement(trailPuts.single()).jsonObject.getValue("record").jsonObject
            assertEquals("closed", record.getValue("status").jsonPrimitive.content)
            assertEquals(corner.uri, record.getValue("subjects").jsonArray.single().jsonPrimitive.content)
            assertEquals(
                listOf("getSpace", "stewardRole", "createSpace"),
                hostCalls.filter { it in setOf("getSpace", "stewardRole", "createSpace") },
                "asked as the club, the steward role written before the space naming it",
            )
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aNewerStatusFromTheAppViewReplacesTheOnePostedHere() = runTest {
        club = stewardClub()
        clubTrails = listOf(trail("Corner Canyon"))
        val repository = clubs()
        actAsClub(AppScopes.CLUB_SCOPE)
        presenterTestOf({ clubPage(repository) }) {
            awaitUntil { it.isSteward }.eventSink(ClubEvent.SelectTab(ClubTab.Trails))
            val listed = awaitUntil { it.trailGroups.open.isNotEmpty() }
            listed.eventSink(ClubEvent.ChangeTrailStatus(listed.trailGroups.open.single().uri))
            awaitUntil { it.statusSheet != null }.statusSheet!!.eventSink(TrailStatusEvent.SetClosed(true))
            awaitUntil { it.statusSheet?.closed == true }.statusSheet!!.eventSink(TrailStatusEvent.Post)
            val closed = awaitUntil { it.statusSheet == null && it.trailGroups.closed.isNotEmpty() }
            // Opened again from the trail's own page.
            clubTrails = clubTrails.map { it.copy(updatedAt = Clock.System.now() + 1.minutes) }
            closed.eventSink(ClubEvent.RetryTrails)
            assertTrue(awaitUntil { it.trailGroups.open.isNotEmpty() }.trailGroups.closed.isEmpty())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun postingANoticeToSeveralTrailsLeavesTheirStatus() = runTest {
        club = stewardClub()
        clubTrails = listOf(trail("Corner Canyon"), trail("Ghost Falls"))
        val repository = clubs()
        actAsClub(AppScopes.CLUB_SCOPE)
        presenterTestOf({ clubPage(repository) }) {
            awaitUntil { it.isSteward }.eventSink(ClubEvent.SelectTab(ClubTab.Trails))
            awaitUntil { it.trailGroups.open.size == 2 }.eventSink(ClubEvent.PostToSeveral)
            val picking = awaitUntil { it.statusSheet?.picking == true }.statusSheet!!
            assertNull(picking.closed, "neither Open nor Closed chosen")
            assertEquals(-1, picking.statusIndex)
            picking.picks.forEach { picking.eventSink(TrailStatusEvent.TogglePick(it.uri)) }
            awaitUntil { it.statusSheet?.picks?.all { pick -> pick.picked } == true }.statusSheet!!.eventSink(TrailStatusEvent.DonePicking)
            val sheet = awaitUntil { it.statusSheet?.canPost == true }.statusSheet!!
            sheet.notice.edit { append("Reroute at the bridge") }
            sheet.eventSink(TrailStatusEvent.Post)
            awaitUntil { it.statusSheet == null }
            val record = AtJson.parseToJsonElement(trailPuts.single()).jsonObject.getValue("record").jsonObject
            assertFalse("status" in record, "a notice alone leaves each trail's status as it was")
            assertEquals(2, record.getValue("subjects").jsonArray.size)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aTrailReopeningTodayStaysClosedThroughToday() = runTest {
        club = stewardClub()
        clubTrails = listOf(trail("Corner Canyon"))
        val repository = clubs()
        actAsClub(AppScopes.CLUB_SCOPE)
        presenterTestOf({ clubPage(repository) }) {
            awaitUntil { it.isSteward }.eventSink(ClubEvent.SelectTab(ClubTab.Trails))
            val listed = awaitUntil { it.trailGroups.open.isNotEmpty() }
            listed.eventSink(ClubEvent.ChangeTrailStatus(listed.trailGroups.open.single().uri))
            val sheet = awaitUntil { it.statusSheet != null }.statusSheet!!
            assertNull(sheet.closed, "no status of the club's own yet")
            sheet.eventSink(TrailStatusEvent.SetReopens(Clock.System.todayIn(TimeZone.currentSystemDefault())))
            awaitUntil { it.statusSheet?.closed == true }.statusSheet!!.eventSink(TrailStatusEvent.Post)
            awaitUntil { it.statusSheet == null }
            val record = AtJson.parseToJsonElement(trailPuts.single()).jsonObject.getValue("record").jsonObject
            assertEquals("closed", record.getValue("status").jsonPrimitive.content)
            val created = Instant.parse(record.getValue("createdAt").jsonPrimitive.content)
            val expires = Instant.parse(record.getValue("expiresAt").jsonPrimitive.content)
            assertTrue(expires > created, "shown until the end of the reopening day, not expired on posting")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun postingWithoutASessionAsTheClubAsksToSignInAsIt() = runTest {
        club = stewardClub()
        clubTrails = listOf(trail("Corner Canyon"))
        val repository = clubs()
        presenterTestOf({ clubPage(repository) }) {
            awaitUntil { it.isSteward }.eventSink(ClubEvent.SelectTab(ClubTab.Trails))
            awaitUntil { it.trailGroups.open.isNotEmpty() }.eventSink(ClubEvent.PostToSeveral)
            val picking = awaitUntil { it.statusSheet?.picking == true }.statusSheet!!
            assertFalse(picking.canPost, "nothing ticked yet")
            picking.eventSink(TrailStatusEvent.TogglePick(picking.picks.single().uri))
            awaitUntil { it.statusSheet?.canFinishPicking == true }.statusSheet!!.eventSink(TrailStatusEvent.DonePicking)
            awaitUntil { it.statusSheet?.canPost == true }.statusSheet!!.eventSink(TrailStatusEvent.Post)
            awaitUntil { it.statusSheet?.needsClubSignIn == true }
            assertTrue(trailPuts.isEmpty(), "nothing written without a session as the club")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aMemberWithoutAPostingRoleOnlyReadsOurTrails() = runTest {
        club = stewardClub(roles = listOf("member"))
        clubTrails = listOf(trail("Corner Canyon"))
        val repository = clubs()
        presenterTestOf({ clubPage(repository) }) {
            awaitUntil { it.isSteward }.eventSink(ClubEvent.SelectTab(ClubTab.Trails))
            val listed = awaitUntil { it.trailGroups.open.isNotEmpty() }
            assertFalse(listed.canPostTrails)
            listed.eventSink(ClubEvent.ChangeTrailStatus(listed.trailGroups.open.single().uri))
            testScheduler.runCurrent()
            // Refusing changes nothing, so there may be no new state to take: check every state the event led to, if any.
            val after = cancelAndConsumeRemainingEvents().filterIsInstance<Event.Item<ClubState>>().map { it.value }
            assertTrue(after.all { it.statusSheet == null }, "no status sheet opens")
        }
    }

    @Test
    fun anOrganizationsOwnerChecksAndUsesItsDomain() = runTest {
        club = fakeClubView(roles = listOf("owner", "member")).let { it.copy(basic = it.basic.copy(kind = ClubKind.ORGANIZATION)) }
        val repository = clubs()
        val screen = ClubSettingsScreen("did:plc:lonepeak")
        presenterTestOf({ ClubSettingsPresenter(screen, FakeNavigator(screen), repository, discussions, moderation, signIn, vouches) }) {
            val loaded = awaitUntil { it.stewardship != null }
            val section = loaded.stewardship!!
            assertFalse(section.verified)
            assertFalse(section.canApply, "applying needs a verified domain")
            loaded.eventSink(ClubSettingsEvent.OpenDomainSetup)
            val setup = awaitUntil { it.stewardship?.setup != null }.stewardship!!.setup!!
            assertFalse(setup.canCheck, "nothing typed")
            setup.domain.setTextAndPlaceCursorAtEnd("LonePeak.org ")
            val typed = awaitUntil { it.stewardship?.setup?.canCheck == true }
            assertEquals("_atproto.lonepeak.org", typed.stewardship!!.setup!!.recordName)
            typed.eventSink(ClubSettingsEvent.CheckDomain)
            val notYet = awaitUntil { it.stewardship?.setup?.ready == false }
            domainPoints = true
            notYet.eventSink(ClubSettingsEvent.CheckDomain)
            awaitUntil { it.stewardship?.setup?.canUse == true }.eventSink(ClubSettingsEvent.UseDomain)
            awaitUntil { it.stewardship?.setup == null }
            assertTrue("updateGroupHandle" in hostCalls)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aClubThatIsStaffOfAnOrganizationShowsTheLinkAndItsSection() = runTest {
        val org =
            OrganizationView(
                did = Did("did:plc:slco"),
                handle = Handle("slco.gov"),
                kind = OrganizationKind.LAND_MANAGER,
                displayName = "SLCo",
            )
        club = fakeClubView(roles = listOf("owner", "member")).let { it.copy(basic = it.basic.copy(staffOf = org)) }
        val repository = clubs()
        val screen = ClubSettingsScreen("did:plc:lonepeak")
        presenterTestOf({ ClubSettingsPresenter(screen, FakeNavigator(screen), repository, discussions, moderation, signIn, vouches) }) {
            val section = assertNotNull(awaitUntil { it.view != null }.stewardship, "a plain club acting for an organization")
            assertEquals(org, section.staffOf)
            assertEquals(AppText.named("org_staff_of", AppText.written("SLCo")), section.organizationLine)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aLandManagerAppliesForItsJurisdictionInPlaceOfTrails() = runTest {
        club = fakeClubView(roles = listOf("owner", "member")).let { it.copy(basic = it.basic.copy(kind = ClubKind.LAND_MANAGER)) }
        val repository = clubs()
        val screen = StewardshipApplicationScreen("did:plc:lonepeak")
        presenterTestOf({ StewardshipApplicationPresenter(screen, FakeNavigator(screen), repository, segmentsRepo, signIn) }) {
            val blank = awaitUntil { it.landManager }
            blank.about.setTextAndPlaceCursorAtEnd("Salt Lake County Parks & Recreation's trail crew.")
            blank.relationship.setTextAndPlaceCursorAtEnd("The county manages these trails.")
            blank.contact.setTextAndPlaceCursorAtEnd("trails@slco.gov")
            val answered = awaitUntil { it.textsFit }
            assertFalse(answered.canSubmit, "a land manager needs its jurisdiction, not trails")
            assertEquals(AppText.named("steward_publish_needs_jurisdiction"), answered.publishLine)
            answered.jurisdiction.setTextAndPlaceCursorAtEnd("Salt Lake County")
            awaitUntil { it.canSubmit }.eventSink(StewardshipApplicationEvent.Submit)
            awaitUntil { it.needsClubSignIn }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aClubThatIsNoOrganizationHasNoStewardshipSection() = runTest {
        club = fakeClubView(roles = listOf("owner", "member"))
        val repository = clubs()
        val screen = ClubSettingsScreen("did:plc:lonepeak")
        presenterTestOf({ ClubSettingsPresenter(screen, FakeNavigator(screen), repository, discussions, moderation, signIn, vouches) }) {
            assertNull(awaitUntil { it.view != null }.stewardship)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun anApplicationWithoutASessionAsTheClubAsksToSignInAsIt() = runTest {
        club = fakeClubView(roles = listOf("owner", "member"))
        val repository = clubs()
        val screen = StewardshipApplicationScreen("did:plc:lonepeak")
        presenterTestOf({ StewardshipApplicationPresenter(screen, FakeNavigator(screen), repository, segmentsRepo, signIn) }) {
            val empty = awaitUntil { it.clubName.isNotEmpty() }
            assertFalse(empty.canSubmit, "no trails, area or texts yet")
            empty.eventSink(StewardshipApplicationEvent.ViewportChanged(MapViewport(1, 2, 3, 4, 2, 3)))
            awaitUntil { it.viewport != null }.eventSink(StewardshipApplicationEvent.UseArea)
            val withArea = awaitUntil { it.area != null }
            assertEquals(ClubArea(1, minLng = 2, maxLat = 3, maxLng = 4), withArea.area)
            withArea.about.setTextAndPlaceCursorAtEnd("Volunteers who build and keep Corner Canyon's singletrack.")
            withArea.relationship.setTextAndPlaceCursorAtEnd("Volunteer partner of Draper City Parks.")
            withArea.contact.setTextAndPlaceCursorAtEnd("trails@lonepeak.org")
            awaitUntil { it.canSubmit }.eventSink(StewardshipApplicationEvent.Submit)
            awaitUntil { it.needsClubSignIn }
            cancelAndIgnoreRemainingEvents()
        }
    }

    // The Race card's Course closures (segments/trail-updates).

    private fun raceOrganizerClub(verified: Boolean) =
        fakeClubView(roles = listOf("owner", "member")).let {
            it.copy(
                basic = it.basic.copy(kind = ClubKind.RACE_ORGANIZER, domain = Handle("wasatchtrails.org").takeIf { verified }),
            )
        }

    /** A race with one course segment, ready to save but for its grant. */
    private suspend fun app.cash.turbine.ReceiveTurbine<ClubEventEditState>.aRace(): ClubEventEditState {
        awaitUntil { it.loaded }.fill()
        awaitUntil { it.canSave && it.offersRace }.eventSink(ClubEventEditEvent.RaceChanged(true))
        val race = awaitUntil { it.raceOn }
        race.courseSearch.setTextAndPlaceCursorAtEnd("cl")
        awaitUntil { it.courseResults.isNotEmpty() }.eventSink(ClubEventEditEvent.AddCourseSegment(segmentUri("clarks").value))
        return awaitUntil { it.course.size == 1 && it.canSave }
    }

    @Test
    fun theCourseClosuresRowAsksForAGrantSavedWithTheEvent() = runTest {
        club = raceOrganizerClub(verified = true)
        courseSegments = listOf("clarks" to "Clark's")
        courseCrossings =
            listOf(
                CourseCrossing(
                    OrganizationView(
                        Did("did:plc:draper"),
                        handle = Handle("draper.utah.gov"),
                        kind = OrganizationKind.LAND_MANAGER,
                        displayName = "Draper City",
                    ),
                    role = "landManager",
                    segments = listOf(CourseCrossingSegment(segmentUri("clarks"), name = "Clark's")),
                ),
            )
        val repository = clubs()
        actAsClub(AppScopes.CLUB_SCOPE)
        presenterTestOf({ eventEdit(repository) }) {
            val race = aRace()
            val verified = awaitUntil { it.organizerVerified }
            assertEquals(CourseGrantTexts.NOT_ASKED, verified.grantState)
            assertTrue(verified.offersAskGrant)
            verified.eventSink(ClubEventEditEvent.OpenCourseGrant)
            val sheet = awaitUntil { it.grantSheetOpen && it.crossings.isNotEmpty() }
            assertEquals(listOf("Draper City"), sheet.crossings.map { it.name }, "who the course crosses")
            assertEquals(listOf(segmentUri("clarks").value), crossingsAsked.toList())
            sheet.eventSink(ClubEventEditEvent.CourseGrantAsked(true))
            val asking = awaitUntil { it.grantAsked }
            assertEquals(CourseGrantTexts.WAITING, asking.grantState)
            assertTrue(asking.grantPending, "saved with the event")
            assertEquals(AppText.named("race_held_grant_contact"), asking.held, "a request needs a contact")
            asking.grantContact.setTextAndPlaceCursorAtEnd("ops@wasatchtrails.org")
            val ready = awaitUntil { it.canSave }
            ready.eventSink(ClubEventEditEvent.CloseCourseGrant)
            awaitUntil { !it.grantSheetOpen }.eventSink(ClubEventEditEvent.Save)
            awaitUntil { eventDetailPuts.isNotEmpty() }
            val details = eventDetailPuts.single()
            assertTrue("courseGrant" in details && "ops@wasatchtrails.org" in details, details)
            assertEquals(race.course, ready.course)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun withdrawingSavesTheRaceWithoutItsRequest() = runTest {
        club = raceOrganizerClub(verified = true)
        courseSegments = listOf("clarks" to "Clark's")
        val repository = clubs()
        actAsClub(AppScopes.CLUB_SCOPE)
        presenterTestOf({ eventEdit(repository) }) {
            aRace()
            awaitUntil { it.organizerVerified }.eventSink(ClubEventEditEvent.CourseGrantAsked(true))
            awaitUntil { it.grantAsked }.eventSink(ClubEventEditEvent.CourseGrantAsked(false))
            val withdrawn = awaitUntil { !it.grantAsked && it.canSave }
            assertEquals(CourseGrantTexts.NOT_ASKED, withdrawn.grantState)
            withdrawn.eventSink(ClubEventEditEvent.Save)
            awaitUntil { eventDetailPuts.isNotEmpty() }
            assertFalse("courseGrant" in eventDetailPuts.single())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun anUnverifiedOrganizerIsToldToVerifyFirstAndCantAsk() = runTest {
        club = raceOrganizerClub(verified = false)
        courseSegments = listOf("clarks" to "Clark's")
        val repository = clubs()
        presenterTestOf({ eventEdit(repository) }) {
            val race = aRace()
            assertFalse(race.organizerVerified)
            assertTrue(race.grantNeedsVerifying)
            assertEquals(CourseGrantTexts.verifyFirst, race.grantRowLine)
            assertFalse(race.offersAskGrant, "Ask to close the course isn't offered")
            race.eventSink(ClubEventEditEvent.CourseGrantAsked(true))
            race.eventSink(ClubEventEditEvent.RaceChanged(true))
            testScheduler.runCurrent()
            assertFalse(expectMostRecentItem().grantAsked)
            cancelAndIgnoreRemainingEvents()
        }
    }

    // Our trails' Schedule and a race organizer's courses (segments/trail-updates).

    @Test
    fun theStatusSheetSchedulesAnUpdate() = runTest {
        club = stewardClub()
        clubTrails = listOf(trail("Corner Canyon"))
        val repository = clubs()
        actAsClub(AppScopes.CLUB_SCOPE)
        presenterTestOf({ clubPage(repository) }) {
            awaitUntil { it.isSteward }.eventSink(ClubEvent.SelectTab(ClubTab.Trails))
            val listed = awaitUntil { it.trailGroups.open.isNotEmpty() }
            listed.eventSink(ClubEvent.ChangeTrailStatus(listed.trailGroups.open.single().uri))
            val sheet = awaitUntil { it.statusSheet != null }.statusSheet!!
            assertTrue(sheet.offersSchedule && !sheet.scheduled, "offered to any steward, off by default")
            sheet.eventSink(TrailStatusEvent.SetClosed(true))
            awaitUntil { it.statusSheet?.closed == true }.statusSheet!!.eventSink(TrailStatusEvent.SetScheduled(true))
            val on = awaitUntil { it.statusSheet?.showsSchedule == true }.statusSheet!!
            assertFalse(on.showsReopens, "Ends says when it reopens")
            // Ends defaults to two hours on, the next day after 10 PM: put it on the start's day first so the end equals the start. Only
            // then, since moving it to the day it is already on publishes no new state to wait for.
            val sameDay =
                if (on.endsOn == on.startsOn) on
                else {
                    on.eventSink(TrailStatusEvent.ScheduleDateChanged(end = true, date = checkNotNull(on.startsOn)))
                    awaitUntil { it.statusSheet?.endsOn == on.startsOn }.statusSheet!!
                }
            sameDay.eventSink(TrailStatusEvent.ScheduleTimeChanged(end = true, minuteOfDay = on.startsMinute))
            val held = awaitUntil { it.statusSheet?.scheduleHeld != null }.statusSheet!!
            assertEquals(AppText.named("steward_schedule_held"), held.scheduleHeld)
            assertFalse(held.canPost)
            held.eventSink(TrailStatusEvent.ScheduleDateChanged(end = true, date = checkNotNull(held.startsOn).plus(1, DateTimeUnit.DAY)))
            awaitUntil { it.statusSheet?.canPost == true }.statusSheet!!.eventSink(TrailStatusEvent.Post)
            awaitUntil { it.statusSheet == null }
            val record = AtJson.parseToJsonElement(trailPuts.single()).jsonObject.getValue("record").jsonObject
            val starts = Instant.parse(record.getValue("startsAt").jsonPrimitive.content)
            val ends = Instant.parse(record.getValue("endsAt").jsonPrimitive.content)
            assertEquals(1.days, ends - starts)
            assertFalse("reopensAt" in record)
            assertEquals(ends, Instant.parse(record.getValue("expiresAt").jsonPrimitive.content), "it shows until it ends")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aRaceOrganizerPostsClosuresOnItsCourseScheduledForTheRace() = runTest {
        club = raceOrganizerClub(verified = true)
        val start = Clock.System.now() + 3.days
        val race =
            ClubTrailRace(
                event = AtUri("at://did:plc:lonepeak/community.lexicon.calendar.event/3krace"),
                name = "Corner Canyon Classic",
                windowStart = start,
                windowEnd = start + 7.hours,
                grantEnd = start + 13.hours,
            )
        clubTrails =
            listOf(
                trail("Rush").copy(kind = ClubTrailKind.SEGMENT, race = race.copy(position = 1)),
                trail("Clarks").copy(kind = ClubTrailKind.SEGMENT, race = race.copy(position = 0)),
            )
        val repository = clubs()
        actAsClub(AppScopes.CLUB_SCOPE)
        presenterTestOf({ clubPage(repository) }) {
            val loaded = awaitUntil { ClubTab.Trails in it.tabs }
            assertFalse(loaded.isSteward, "a race organizer, not a steward")
            loaded.eventSink(ClubEvent.SelectTab(ClubTab.Trails))
            val listed = awaitUntil { it.trailGroups.races.isNotEmpty() }
            val course = listed.trailGroups.races.single()
            assertEquals("Corner Canyon Classic", course.name)
            assertEquals(listOf("Clarks", "Rush"), course.rows.map { it.name }, "the course in race order, under the race")
            assertTrue(listed.trailGroups.open.isEmpty() && !listed.trailGroups.hasStewardTrails)
            listed.eventSink(ClubEvent.PostForRace(course.event))
            val sheet = awaitUntil { it.statusSheet != null }.statusSheet!!
            assertTrue(sheet.scheduled && sheet.closed == true, "Schedule on, the course closed")
            assertEquals(AppText.named("steward_schedule_race"), sheet.scheduleNote)
            // Ends moved past the grant is kept within it.
            sheet.eventSink(TrailStatusEvent.ScheduleDateChanged(end = true, date = checkNotNull(sheet.endsOn).plus(2, DateTimeUnit.DAY)))
            awaitUntil { it.statusSheet?.endsOn != sheet.endsOn }.statusSheet!!.eventSink(TrailStatusEvent.Post)
            awaitUntil { it.statusSheet == null }
            val record = AtJson.parseToJsonElement(trailPuts.single()).jsonObject.getValue("record").jsonObject
            assertEquals(2, record.getValue("subjects").jsonArray.size, "every course segment")
            assertEquals(race.windowStart, Instant.parse(record.getValue("startsAt").jsonPrimitive.content))
            assertEquals(race.grantEnd, Instant.parse(record.getValue("endsAt").jsonPrimitive.content), "kept within the grant")
            cancelAndIgnoreRemainingEvents()
        }
    }
}
