package io.github.solcott.activitytracker.app

import co.touchlab.kermit.Logger
import io.github.solcott.activitytracker.app.mentions.OwnTextMentions
import io.github.solcott.activitytracker.app.record.GearChoices
import io.github.solcott.activitytracker.atproto.crypto.DpopKey
import io.github.solcott.activitytracker.atproto.oauth.OAuthSession
import io.github.solcott.activitytracker.data.activity.ActivityDefaults
import io.github.solcott.activitytracker.data.activity.ActivityDevicesStore
import io.github.solcott.activitytracker.data.activity.ActivityExporter
import io.github.solcott.activitytracker.data.activity.ActivityManager
import io.github.solcott.activitytracker.data.activity.ActivityPlaces
import io.github.solcott.activitytracker.data.activity.ActivityRepository
import io.github.solcott.activitytracker.data.activity.BlueskyPostOperation
import io.github.solcott.activitytracker.data.activity.CombineSuggestions
import io.github.solcott.activitytracker.data.activity.OutboxPacer
import io.github.solcott.activitytracker.data.activity.PhotoReminderSetting
import io.github.solcott.activitytracker.data.activity.PrivacyZones
import io.github.solcott.activitytracker.data.activity.RejectedChanges
import io.github.solcott.activitytracker.data.activity.SharePrefsRepository
import io.github.solcott.activitytracker.data.activity.UploadQueue
import io.github.solcott.activitytracker.data.auth.AccountMarks
import io.github.solcott.activitytracker.data.auth.AuthBrowser
import io.github.solcott.activitytracker.data.auth.AuthRepository
import io.github.solcott.activitytracker.data.auth.BlueskySearchSetting
import io.github.solcott.activitytracker.data.auth.KnownAccounts
import io.github.solcott.activitytracker.data.auth.LeaveJob
import io.github.solcott.activitytracker.data.auth.testAccountCleanups
import io.github.solcott.activitytracker.data.clubs.ClubEventRepository
import io.github.solcott.activitytracker.data.clubs.ClubModerationRepository
import io.github.solcott.activitytracker.data.clubs.ClubPrefsRepository
import io.github.solcott.activitytracker.data.clubs.ClubRepository
import io.github.solcott.activitytracker.data.clubs.ClubSignIn
import io.github.solcott.activitytracker.data.clubs.GroupSessionStore
import io.github.solcott.activitytracker.data.clubs.VouchRepository
import io.github.solcott.activitytracker.data.clubs.testClubConfig
import io.github.solcott.activitytracker.data.clubs.testClubEventRepository
import io.github.solcott.activitytracker.data.clubs.testClubGoalRepository
import io.github.solcott.activitytracker.data.clubs.testClubModerationRepository
import io.github.solcott.activitytracker.data.clubs.testClubRepository
import io.github.solcott.activitytracker.data.clubs.testClubSessions
import io.github.solcott.activitytracker.data.clubs.testClubSignIns
import io.github.solcott.activitytracker.data.clubs.testVouchRepository
import io.github.solcott.activitytracker.data.db.AppDatabase
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.signedInTestSession
import io.github.solcott.activitytracker.data.export.DataExporter
import io.github.solcott.activitytracker.data.export.DataExports
import io.github.solcott.activitytracker.data.export.InMemoryExportFiles
import io.github.solcott.activitytracker.data.export.testDataExports
import io.github.solcott.activitytracker.data.feed.FeedDiscards
import io.github.solcott.activitytracker.data.feed.FeedRepository
import io.github.solcott.activitytracker.data.feedstate.LocalLikes
import io.github.solcott.activitytracker.data.gear.GearCollections
import io.github.solcott.activitytracker.data.gear.GearDefaults
import io.github.solcott.activitytracker.data.gear.GearRepository
import io.github.solcott.activitytracker.data.goals.ClubGoalRepository
import io.github.solcott.activitytracker.data.goals.GoalRepository
import io.github.solcott.activitytracker.data.importsave.ImportSaveStore
import io.github.solcott.activitytracker.data.importsave.ImportSaves
import io.github.solcott.activitytracker.data.importsave.KeepNothing
import io.github.solcott.activitytracker.data.importsave.testImportSaves
import io.github.solcott.activitytracker.data.inbox.InboxCount
import io.github.solcott.activitytracker.data.inbox.InboxRepository
import io.github.solcott.activitytracker.data.invites.ActivityInvitesRepository
import io.github.solcott.activitytracker.data.moderation.ModerationRepository
import io.github.solcott.activitytracker.data.profile.AiPreferenceRepository
import io.github.solcott.activitytracker.data.profile.BlockRepository
import io.github.solcott.activitytracker.data.profile.BlueskyFollows
import io.github.solcott.activitytracker.data.profile.BlueskyProfileReader
import io.github.solcott.activitytracker.data.profile.BlueskySuggestionsDismissal
import io.github.solcott.activitytracker.data.profile.FollowRequestsRepository
import io.github.solcott.activitytracker.data.profile.OnboardingCheck
import io.github.solcott.activitytracker.data.profile.OrganizationRepository
import io.github.solcott.activitytracker.data.profile.ProfileRepository
import io.github.solcott.activitytracker.data.recording.RecordFigureTiles
import io.github.solcott.activitytracker.data.segments.GroupPrefsRepository
import io.github.solcott.activitytracker.data.segments.LeaderboardBracketsRepository
import io.github.solcott.activitytracker.data.segments.SegmentPrefsRepository
import io.github.solcott.activitytracker.data.segments.SegmentRepository
import io.github.solcott.activitytracker.data.segments.SegmentStars
import io.github.solcott.activitytracker.data.sites.RouteRepository
import io.github.solcott.activitytracker.data.sites.SiteRepository
import io.github.solcott.activitytracker.data.sites.VenuePicks
import io.github.solcott.activitytracker.data.sport.RecentActivityTypes
import io.github.solcott.activitytracker.data.storedBlobType
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.data.units.UnitsRepository
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.AtprotoNsid
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityStreamData
import io.github.solcott.activitytracker.lexicon.app.ActivityVenueView
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.ActorGearItem
import io.github.solcott.activitytracker.lexicon.app.AppScopes
import io.github.solcott.activitytracker.lexicon.app.AthleteSpace
import io.github.solcott.activitytracker.lexicon.app.CheckName
import io.github.solcott.activitytracker.lexicon.app.ClubGoalView
import io.github.solcott.activitytracker.lexicon.app.GetActivity
import io.github.solcott.activitytracker.lexicon.app.GetActivityCrags
import io.github.solcott.activitytracker.lexicon.app.GetActivityInvite
import io.github.solcott.activitytracker.lexicon.app.GetActivityInvitees
import io.github.solcott.activitytracker.lexicon.app.GetActivityInvites
import io.github.solcott.activitytracker.lexicon.app.GetActivityStreams
import io.github.solcott.activitytracker.lexicon.app.GetActivityVenues
import io.github.solcott.activitytracker.lexicon.app.GetActorGear
import io.github.solcott.activitytracker.lexicon.app.GetAuthorActivitiesByStart
import io.github.solcott.activitytracker.lexicon.app.GetBlueskyMatches
import io.github.solcott.activitytracker.lexicon.app.GetClubGoal
import io.github.solcott.activitytracker.lexicon.app.GetClubGoals
import io.github.solcott.activitytracker.lexicon.app.GetClubSpanTotals
import io.github.solcott.activitytracker.lexicon.app.GetCragRoutes
import io.github.solcott.activitytracker.lexicon.app.GetGear
import io.github.solcott.activitytracker.lexicon.app.GetGearActivities
import io.github.solcott.activitytracker.lexicon.app.GetGoal
import io.github.solcott.activitytracker.lexicon.app.GetGoalHistoryPreview
import io.github.solcott.activitytracker.lexicon.app.GetGoals
import io.github.solcott.activitytracker.lexicon.app.GetImportBatch
import io.github.solcott.activitytracker.lexicon.app.GetMarkPreview
import io.github.solcott.activitytracker.lexicon.app.GetOwnVouches
import io.github.solcott.activitytracker.lexicon.app.GetUnreadCount
import io.github.solcott.activitytracker.lexicon.app.GetVouched
import io.github.solcott.activitytracker.lexicon.app.GoalView
import io.github.solcott.activitytracker.lexicon.app.InviteView
import io.github.solcott.activitytracker.lexicon.app.InviteeView
import io.github.solcott.activitytracker.lexicon.app.ListNotifications
import io.github.solcott.activitytracker.lexicon.app.NotificationClubs
import io.github.solcott.activitytracker.lexicon.app.NotificationItem
import io.github.solcott.activitytracker.lexicon.app.NotificationReason
import io.github.solcott.activitytracker.lexicon.app.OwnVouch
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.RouteView
import io.github.solcott.activitytracker.lexicon.app.SearchSites
import io.github.solcott.activitytracker.lexicon.app.SearchVouchable
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteRecord
import io.github.solcott.activitytracker.lexicon.app.SiteVenue
import io.github.solcott.activitytracker.lexicon.app.SiteView
import io.github.solcott.activitytracker.lexicon.app.VenueFacility
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.VisitedCragView
import io.github.solcott.activitytracker.lexicon.app.VouchScope
import io.github.solcott.activitytracker.lexicon.app.Vouchable
import io.github.solcott.activitytracker.lexicon.app.VouchedOrganization
import io.github.solcott.activitytracker.lexicon.app.admitsAny
import io.github.solcott.activitytracker.location.ActivityRecorder
import io.github.solcott.activitytracker.location.FakeLocationTracker
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.PlaceLocator
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.http.headersOf
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.io.IOException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * A signed-in session for Alice against a fake PDS that records every `putRecord`, and a fake AppView that serves her profile as indexed
 * before any of those writes.
 */
@Suppress("LargeClass") // One fake PDS and AppView for every presenter test, so it answers every route they call.
class SessionTestFixture {
    val did = Did("did:plc:alice")
    var failWrites = false

    /** What the fake AppView's invite queries serve (feed/activity-invites): the inbox, one invite by URI, and an activity's invitees. */
    var invitesServed: List<InviteView> = emptyList()
    val inviteServed = mutableMapOf<String, GetActivityInvite.Output>()
    var inviteesServed: List<InviteeView> = emptyList()

    /** Alice's own crags and venues, most visited first, as `getActivityCrags` and `getActivityVenues` list them with no activity. */
    var ownCrags: List<VisitedCragView> = emptyList()
    var ownVenues: List<ActivityVenueView> = emptyList()

    /** The venues mapped near Alice, whatever box is asked about. */
    var venuesNearby: List<SiteView> = emptyList()

    /** Each crag's routes, by the crag's URI (climbing/route-records). */
    val servedCragRoutes = mutableMapOf<String, List<RouteView>>()

    /** The hand-back from Add a missing route, as the session binds it. */
    val routePicks = FakeRoutePicks()

    /** Where Alice is, asked for only on a tap; [locationReads] counts how often. */
    var location: GeoPoint? = GeoPoint(47.61234, -122.33456)
    var locationReads = 0
        private set

    val locator =
        object : PlaceLocator {
            override val hold: Duration = 2.seconds

            override fun permission(): Boolean? = true

            override suspend fun here(): GeoPoint? {
                locationReads++
                return location
            }
        }

    /** The crag [rkey] named [name], from an importer, as the AppView serves a site. */
    fun site(rkey: String, name: String, kind: String = SiteKind.CRAG, venue: SiteVenue? = null): SiteView {
        val importer = Did("did:plc:importer")
        val at = Instant.parse("2026-01-01T00:00:00Z")
        return SiteView(
            uri = AtUri.of(importer, Nsid.FEED_SITE, rkey),
            cid = Cid("bafysite"),
            kind = kind,
            creator = ProfileViewBasic(importer, handle = Handle("importer.test")),
            record =
                SiteRecord(
                    kind = kind,
                    name = name,
                    lat = 377_800_000,
                    lng = -836_800_000,
                    radius = 75,
                    source = "osm",
                    license = "ODbL-1.0",
                    venue = venue,
                    createdAt = at,
                ),
            status = "active",
        )
    }

    /** Fail every space put of these collections, while set. */
    var failSpacePutsOf = emptySet<String>()

    /** Alice's `feed.activityDevices` records in `self`, by rkey, as imports queued them or a test stored them. */
    val activityDevices = mutableMapOf<String, JsonObject>()

    /** The accounts asking to follow Alice, as `getFollowRequests` lists them (graph/follow-requests), each `profileViewBasic` JSON. */
    var followRequestsServed: List<String> = emptyList()

    /** The comments, replies and mentions that reached Alice, newest first, as `listNotifications` pages through them ([inboxPageSize]). */
    var inboxServed: List<NotificationItem> = emptyList()
    var inboxPageSize = 50

    /** What Alice's clubs tell her, as `listNotifications` gives with its first page (clubs/club-updates); null for nothing. */
    var inboxClubs: NotificationClubs? = null

    /** How far the AppView has Alice having read her Inbox; the later of this and what a request says decides what's new. */
    var inboxSeen: Instant = Instant.fromEpochMilliseconds(0)

    /** Alice's `notification.seen` record in her `self` space, as JSON; null for none. Saving one replaces it. */
    var inboxSeenRecord: String? = null

    /** What `getMentionSuggestions` answers, and was asked. */
    val mentions = FakeMentions()

    /** Fail `listNotifications` and `getUnreadCount`, while set. */
    var failInbox = false

    /** The AppView methods the session's permission set was granted without: its PDS mints no service auth for them. */
    val methodsNotGranted = mutableSetOf<String>()

    /** `listNotifications`' answer to [request]: a page of [inboxServed], its cursor the place of the next. */
    private fun inboxPage(request: HttpRequestData): String {
        val seen = maxOf(inboxSeen, request.url.parameters["seenAt"]?.let(Instant::parse) ?: inboxSeen)
        val from = request.url.parameters["cursor"]?.toInt() ?: 0
        val items = inboxServed.drop(from).take(inboxPageSize).map { it.copy(isNew = true.takeIf { _ -> it.at > seen }) }
        val next = (from + inboxPageSize).takeIf { it < inboxServed.size }
        val clubs = inboxClubs?.takeIf { from == 0 }
        return AtJson.encodeToString(
            ListNotifications.Output.serializer(),
            ListNotifications.Output(
                items,
                seenAt = seen,
                cursor = next?.toString(),
                clubs = clubs?.copy(updates = clubs.updates.map { it.copy(isNew = true.takeIf { _ -> it.at > seen }) }),
            ),
        )
    }

    /** `getUnreadCount`'s answer to [request], over the same items. */
    private fun inboxUnread(request: HttpRequestData): String {
        val seen = maxOf(inboxSeen, request.url.parameters["seenAt"]?.let(Instant::parse) ?: inboxSeen)
        val updates = inboxClubs?.updates.orEmpty()
        val new =
            inboxServed.count { it.at > seen && it.reason != NotificationReason.LIKE && it.reason != NotificationReason.REPOST } +
                updates.count { it.at > seen }
        val output =
            GetUnreadCount.Output(
                count = new.coerceAtMost(MOST_UNREAD),
                more = true.takeIf { new > MOST_UNREAD },
                any = true.takeIf { inboxServed.isNotEmpty() || inboxClubs != null },
                waitingClubs = inboxClubs?.approved?.size?.takeIf { it > 0 },
            )
        return AtJson.encodeToString(GetUnreadCount.Output.serializer(), output)
    }

    /** The followers whose requests Alice declined, by DID, as `graph.followDecline` records in her `self` space. */
    val followDeclines = mutableSetOf<String>()

    /** Fail `getFollowRequests`, while set. */
    var failFollowRequests = false

    /** Other athletes' `getProfile` answers, as JSON, by the actor asked for; anyone else gets Alice's. */
    val servedProfiles = mutableMapOf<String, String>()

    /**
     * The reserved names `actor.checkName` answers for (identity/reserved-names): a name containing one of these, case ignored, is reserved
     * under it as written.
     */
    val reservedNames = mutableListOf<String>()

    /** The scope `actor.getOwnVouches` answers with (clubs/delegated-verification); null for an account no trust lets vouch. */
    var vouchScope: VouchScope? = null

    /** The vouches `actor.getOwnVouches` lists. */
    val servedOwnVouches = mutableListOf<OwnVouch>()

    /** What `actor.searchVouchable` finds, whatever was typed. */
    val servedVouchable = mutableListOf<Vouchable>()

    /** Each `actor.searchVouchable` query, in order. */
    val vouchSearches = java.util.concurrent.CopyOnWriteArrayList<String>()

    /** Each repo `deleteRecord`, as its collection and rkey, in order. */
    val repoDeletes = java.util.concurrent.CopyOnWriteArrayList<Pair<String, String>>()

    /** Fail `actor.searchVouchable`, while set. */
    var failVouchSearch = false

    /** The organizations `actor.getVouched` lists, by the actor asked for. */
    val servedVouched = mutableMapOf<String, List<VouchedOrganization>>()

    /** Each `actor.checkName` asked, as its `name` and `subject` (empty for none), in order. */
    val nameChecks = java.util.concurrent.CopyOnWriteArrayList<Pair<String, String>>()

    /** Each `actor.checkName`'s `name` as it is asked, for a test to wait on. */
    val nameChecksAsked = kotlinx.coroutines.channels.Channel<String>(kotlinx.coroutines.channels.Channel.UNLIMITED)

    /** `actor.checkName` waits for this while set, after recording its call, so a test can type again while a check is in flight. */
    var nameCheckGate: CompletableDeferred<Unit>? = null

    /** Fail `actor.checkName`, while set. */
    var failNameChecks = false

    /** Alice's followers as the AppView lists them. */
    var followers = emptyList<String>()

    /** The athlete's own segments in their repo, by record key, with the status the AppView serves for each (auth/leaving). */
    val ownSegments = mutableMapOf<String, String>()

    /** The athlete's own dive sites in their repo, by record key, with the status the AppView serves for each. */
    val ownSites = mutableMapOf<String, String>()

    /** The athlete's spaces deleted with `deleteSpace`, by key, in order. */
    val deletedSpaces = mutableListOf<String>()

    /** Refuse every `deleteSpace` with an error that isn't a rate limit, so a leave stops. */
    var refuseSpaceDeletes = false

    /** The `writes` of each `applyWrites`, in order. */
    val appliedWrites = mutableListOf<JsonObject>()

    /** Answer every Spaces call as a session signed in before the `space:` scope. */
    var scopeMissing = false

    /** The OAuth scope the session was granted. */
    var scope = AppScopes.DEFAULT_SCOPE

    /**
     * Whether the PDS serves Spaces, which [repos] probes as the app does at session start (`getSpace` without its `space`): the lexicon
     * refusal a PDS with Spaces answers, else 501 `MethodNotImplemented` as from the AppView a PDS without them forwards it to.
     */
    var spacesSupported = true

    /** Every request fails as a dropped connection would, while set. */
    var offline = false

    /** Every request waits for this while set, so a test can see a load in flight before it's answered. */
    var gate: CompletableDeferred<Unit>? = null

    /** Every `putRecord` waits for this while set, so a test can see what's queued being sent. */
    var putGate: CompletableDeferred<Unit>? = null

    /** Alice's profile record as JSON, both in her repo and as the AppView indexed it; null for none. */
    var profileRecord: String? = null

    /** Alice's `app.bsky.actor.profile` as JSON (profile/onboarding); null for none. */
    var bskyProfileRecord: String? = null

    /** The subjects of Alice's `app.bsky.graph.follow` records, newest first (graph/bluesky-suggestions), served in one page. */
    var bskyFollows: List<String> = emptyList()

    /** Which of [bskyFollows] `graph.getBlueskyMatches` says use the app, each `profileViewBasic` JSON by DID. */
    val blueskyUsers = mutableMapOf<String, String>()

    /** Whether the AppView says Alice's Bluesky profile hides her from people who aren't signed in (profile/signed-out-visibility). */
    var signedOutLabel = false

    /** How many times Alice's profile record has been read from her repo. */
    var profileReads = 0
        private set

    /** Alice's tier spaces: each tier's `privateDetails` record's `details`, or none. */
    private val tiers = mutableMapOf<String, JsonObject>()

    /**
     * Alice's non-public details as `{"details":{…},"visibility":{…}}`, as the edit screen sees them: each detail is put in the tier space
     * its visibility names (Only me when it has none).
     */
    var privateDetails: String
        get() = error("write-only")
        set(value) {
            val json = AtJson.parseToJsonElement(value).jsonObject
            val details = json.getValue("details").jsonObject
            val visibility = json["visibility"]?.jsonObject.orEmpty()
            tiers.clear()
            for ((field, detail) in details) {
                val group = if (field == "height") "weight" else field
                val tier = visibility[group]?.jsonPrimitive?.content ?: AthleteSpace.SELF
                tiers[tier] = JsonObject(tiers[tier].orEmpty() + (field to detail))
            }
        }

    private val putBodies = mutableListOf<String>()

    /** Alice's activities as the AppView's `getAuthorActivitiesByStart` serves them, whatever the range; null to fail. */
    var ownActivities: List<ActivityView>? = emptyList()

    /** What `getActivity` serves for any activity; null for none. */
    var servedActivity: ActivityView? = null

    /** What `getActivity` serves for these activities, by URI, before [servedActivity]. */
    val servedActivities = mutableMapOf<String, ActivityView>()

    /** What `getActivityStreams` serves for any activity; null for none. */
    var activityStreams: ActivityStreamData? = null

    /** `getActivityStreams` answers with a server error while set. */
    var failActivityStreams = false

    /** What `getRecord` serves for any of Alice's activities, as JSON. */
    var activityRecord: String = "{}"

    /** What `getRecord` serves for Alice's activities at these rkeys, before [activityRecord]; null for none there. */
    val activityRecordsAt = mutableMapOf<String, String?>()

    /** Other apps' `space.for-my.activity` records in Alice's repo, as JSON, by rkey (feed/formy-adoption). */
    val formyRecords = mutableMapOf<String, String>()

    /**
     * Alice's `community.lexicon.preference.ai` records in her repo, as JSON, by rkey (profile/ai-preference); puts and deletes change it.
     */
    val aiPreferences = mutableMapOf<String, String>()

    /** The bytes `sync.getBlob` serves, by CID. */
    val blobs = mutableMapOf<String, ByteArray>()

    /** The athlete's `gear.item` records by place (`repo` or a tier), then rkey. */
    val gear = mutableMapOf<String, MutableMap<String, JsonObject>>()

    /** What the AppView's `getGear` serves, by item URI; NotFound for any other. */
    val gearUsage = mutableMapOf<String, GetGear.Output>()

    /** What the AppView's `getActorGear` serves, in one page; null to fail. */
    var actorGear: List<ActorGearItem>? = emptyList()

    /** What the AppView's `getImportBatch` serves for any batch, in one page; null to fail. */
    var importBatch: List<ActivityView>? = emptyList()

    /** When set, `getImportBatch` serves these pages in turn instead of [importBatch], each but the last with a cursor to the next. */
    var importBatchPages: List<List<ActivityView>>? = null

    /** What the AppView's `getGearActivities` serves for any item it has usage for, in one page. */
    var gearActivities: List<ActivityView> = emptyList()
    /** The athlete's `gear.collection` records in `self`, by rkey. */
    val gearCollections = mutableMapOf<String, JsonObject>()

    /** The goals the AppView serves for `getGoals`, whoever's (goals/goals-page). */
    val servedGoals = mutableListOf<GoalView>()

    /** A goal's history for `getGoal`, by URI; a goal of [servedGoals] with none is served with no history. */
    val goalHistories = mutableMapOf<String, GetGoal.Output>()

    /** What `getGoalHistoryPreview` serves, oldest first. */
    var goalHistoryPreview: List<Int> = emptyList()

    /** What `getMarkPreview` serves (goals/goal-marks). */
    var markPreview: GetMarkPreview.Output = GetMarkPreview.Output(segments = emptyList())

    /** The `getGoals` requests the AppView answered, by actor. */
    val goalRequests = mutableListOf<String>()

    /** The goals `getGoal` was asked for, by URI. */
    val goalReads = mutableListOf<String>()

    /** The athlete's `gear.autoAssign` record in `self`, as JSON; null for none. */
    var gearAutoAssign: String? = null

    private val tierPuts = mutableListOf<JsonObject>()
    private val otherSpacePuts = mutableListOf<Pair<String, JsonObject>>()

    /** Alice's `actor.activityDefaults` record in her `self` space, as JSON; null for none. Saving one replaces it. */
    var activityDefaults: String? = null

    /** The PDS fails to read [activityDefaults]. */
    var failDefaultsReads = false

    /** Alice's `actor.privacyZones` record in her `self` space, as JSON; null for none. Saving one replaces it. */
    var privacyZones: String? = null

    /** Alice's `actor.segmentPrefs` record in her `self` space, as JSON; null for none. Saving one replaces it. */
    var segmentPrefs: String? = null

    /** Alice's `actor.sharePrefs` record in her `self` space (feed/formy-mirror), as JSON; null for none. Saving one replaces it. */
    var sharePrefs: String? = null

    /** Alice's `actor.groupPrefs` record in her `self` space, as JSON; null for none. Saving one replaces it. */
    var groupPrefs: String? = null

    /** Alice's `actor.leaderboardBrackets` record in her `self` space, as JSON; null for none. Deleting it clears this. */
    var leaderboardBrackets: String? = null

    /** Alice's `actor.clubPrefs` record in `self` as JSON (clubs/club-feed); null when she has none. */
    var clubPrefs: String? = null

    /** Which private calendar feed URL the AppView serves Alice (clubs/club-events): each reset gives the next. */
    var calendarFeedVersion = 1

    /** The club goals the AppView serves (`club.getClubGoals` by club, `club.getClubGoal` by URI; goals/club-goals). */
    val servedClubGoals = mutableListOf<ClubGoalView>()

    /** What `club.getClubSpanTotals` serves (goals/club-goals); null answers `NotAllowed`, as for a non-member. */
    var clubSpanTotals: GetClubSpanTotals.Output? = null

    /** The `club.getClubSpanTotals` requests the AppView answered, as `sport start end` (sport `-` when absent). */
    val clubSpanRequests = mutableListOf<String>()

    /** Whether the AppView lists Alice in a club (`club.getClubs`), which offers Show in club feeds. */
    var inAClub = false

    /** Alice's `actor.organization` as her PDS holds it (clubs/organization-accounts): written by `putRecord`, gone with `deleteRecord`. */
    var organizationRecord: String? = null

    /** Reads of her privacy zones fail, as offline. */
    var failZoneReads = false

    /**
     * The open reports the group host at `host.test` serves a session as Lone Peak Runners ([actAsClub]; clubs/club-moderation), as
     * `org.atgrp.mod.defs#subjectView` JSON.
     */
    var clubOpenReports: List<String> = emptyList()

    /** While set, the error the group host refuses a write to a club's own repo with (its `ScopeMissing`). */
    var clubRepoRefusal: String? = null

    /** Whether the group host fails `querySubjects`. */
    var failClubReports = false

    /** Each `putRecord` or `deleteRecord` the group host was sent as Lone Peak Runners (goals/club-goals), as its input, in order. */
    val clubSpaceWrites = mutableListOf<JsonObject>()

    /** The URLs a club sign-in opened in the browser, in order. */
    val clubSignInsOpened = mutableListOf<String>()

    /** The club sessions [repos] share among the club repositories; set by [repos]. */
    lateinit var clubSessions: GroupSessionStore
        private set

    /** Alice holds a session as [club] at `host.test`, with [scope], so its moderation queue reaches the fake host. */
    suspend fun actAsClub(club: Did = CLUB, scope: String = AppScopes.CLUB_SCOPE) =
        clubSessions.save(
            did,
            club,
            OAuthSession(
                did = club,
                handle = Handle("lonepeak.clubs.test"),
                pdsUrl = "http://host.test",
                issuer = "http://host.test",
                tokenEndpoint = "http://host.test/oauth/token",
                accessToken = "club-at",
                refreshToken = "club-rt",
                expiresAt = Clock.System.now() + 1.hours,
                scope = scope,
                dpopKey = DpopKey.generate().serialize(),
            ),
        )

    /** The group host's answers as Lone Peak Runners: its open reports. Null for any other call, which the engine answers itself. */
    private fun MockRequestHandleScope.groupHostAnswer(request: HttpRequestData): HttpResponseData? {
        if (request.url.host != "host.test") return null
        val json = headersOf("Content-Type", "application/json")
        val path = request.url.encodedPath
        return when {
            // A policy with no owner or admin grant, so a club goal's write needs no policy change first.
            path.endsWith("com.atproto.space.getSpace") -> {
                val space = request.url.parameters["space"].orEmpty()
                val policy = """{"${'$'}type":"org.atgrp.policy","grants":[{"role":"member","read":true}],"publicRead":true}"""
                respond("""{"space":"$space","policy":$policy}""", headers = json)
            }
            path.endsWith("com.atproto.space.putRecord") || path.endsWith("com.atproto.space.deleteRecord") -> {
                clubSpaceWrites += AtJson.parseToJsonElement(body(request)).jsonObject
                respond("""{"uri":"at://did:plc:lonepeak/x/y","cid":"bafyclub"}""", headers = json)
            }
            path.endsWith("com.atproto.repo.putRecord") && clubRepoRefusal != null ->
                respond("""{"error":"$clubRepoRefusal"}""", HttpStatusCode.Forbidden, json)
            !path.endsWith(Nsid.ATGRP_MOD_QUERY_SUBJECTS) -> null
            failClubReports -> respond("""{"error":"InternalServerError"}""", HttpStatusCode.InternalServerError, json)
            else -> respond("""{"subjects":[${clubOpenReports.joinToString(",")}]}""", headers = json)
        }
    }

    /** Each successful put to a tier space of anything but private details (activities, streams, defaults), as (tier, record), in order. */
    val spacePuts: List<Pair<String, JsonObject>>
        get() = otherSpacePuts.toList()

    /** Each successful put of a tier's record, in order, as `{"details":{…},"visibility":"<tier>"}`. */
    val privateDetailsPuts: List<JsonObject>
        get() = tierPuts.toList()

    /** Each tier's details now, as JSON; absent for a tier with no record. */
    val tierDetails: Map<String, JsonObject>
        get() = tiers.toMap()

    /** The rkey of each successful `putRecord`, in order. */
    val putRkeys: List<String>
        get() = putBodies.map { AtJson.parseToJsonElement(it).jsonObject.getValue("rkey").jsonPrimitive.content }

    /** The `record` of each successful `putRecord`, in order. */
    val putRecords: List<JsonObject>
        get() = putBodies.map { AtJson.parseToJsonElement(it).jsonObject.getValue("record").jsonObject }

    private val http =
        HttpClient(
            MockEngine { request ->
                val json = headersOf("Content-Type", "application/json")
                gate?.await()
                if (request.url.encodedPath.endsWith("putRecord")) putGate?.await()
                if (offline) throw IOException("Connection refused")
                if (request.url.parameters["lxm"] in methodsNotGranted) {
                    return@MockEngine respond("""{"error":"ScopeMissingError"}""", HttpStatusCode.Forbidden, json)
                }
                if (scopeMissing && "/xrpc/com.atproto.space" in request.url.encodedPath) {
                    return@MockEngine respond("""{"error":"ScopeMissingError"}""", HttpStatusCode.Forbidden, json)
                }
                sharedTestRoute(request.url.encodedPath)?.let {
                    return@MockEngine it
                }
                groupHostAnswer(request)?.let {
                    return@MockEngine it
                }
                spacesProbeAnswer(request, spacesSupported)?.let {
                    return@MockEngine it
                }
                when (request.url.encodedPath) {
                    "/xrpc/com.atproto.repo.getRecord" -> {
                        val collection = request.url.parameters["collection"]
                        val rkey = request.url.parameters["rkey"].orEmpty()
                        val record =
                            when (collection) {
                                Nsid.FEED_ACTIVITY -> if (rkey in activityRecordsAt) activityRecordsAt[rkey] else activityRecord
                                Nsid.FORMY_ACTIVITY -> formyRecords[rkey]
                                Nsid.ACTOR_ORGANIZATION -> organizationRecord
                                AtprotoNsid.BSKY_ACTOR_PROFILE -> bskyProfileRecord
                                else -> profileRecord
                            }
                        if (collection != Nsid.FEED_ACTIVITY && collection != Nsid.FORMY_ACTIVITY) profileReads++
                        if (record == null) {
                            respond("""{"error":"RecordNotFound"}""", HttpStatusCode.BadRequest, json)
                        } else {
                            respond("""{"uri":"at://$did/app.activitytracker.actor.profile/self","value":$record}""", headers = json)
                        }
                    }

                    "/xrpc/com.atproto.sync.getBlob" -> {
                        val bytes = blobs[request.url.parameters["cid"]]
                        if (bytes == null) respond("""{"error":"BlobNotFound"}""", HttpStatusCode.BadRequest, json)
                        else respond(bytes, headers = headersOf("Content-Type", "application/octet-stream"))
                    }

                    "/xrpc/com.atproto.repo.uploadBlob" -> {
                        respond(
                            """{"blob":{"${'$'}type":"blob","ref":{"${'$'}link":"bafkavatar"},""" +
                                """"mimeType":"${storedBlobType(request.body, unknown = "image/jpeg")}","size":3}}""",
                            headers = json,
                        )
                    }

                    "/xrpc/${GetOwnVouches.NSID}" ->
                        respond(
                            AtJson.encodeToString(
                                GetOwnVouches.Output.serializer(),
                                GetOwnVouches.Output(servedOwnVouches.toList(), scope = vouchScope),
                            ),
                            headers = json,
                        )
                    "/xrpc/${SearchVouchable.NSID}" -> {
                        vouchSearches += request.url.parameters["q"].orEmpty()
                        if (failVouchSearch)
                            return@MockEngine respond("""{"error":"InternalServerError"}""", HttpStatusCode.InternalServerError, json)
                        respond(
                            AtJson.encodeToString(SearchVouchable.Output.serializer(), SearchVouchable.Output(servedVouchable.toList())),
                            headers = json,
                        )
                    }
                    "/xrpc/${GetVouched.NSID}" ->
                        respond(
                            AtJson.encodeToString(
                                GetVouched.Output.serializer(),
                                GetVouched.Output(servedVouched[request.url.parameters["actor"]].orEmpty()),
                            ),
                            headers = json,
                        )
                    "/xrpc/${CheckName.NSID}" -> {
                        val name = request.url.parameters["name"].orEmpty()
                        nameChecks += name to request.url.parameters["subject"].orEmpty()
                        nameChecksAsked.trySend(name)
                        nameCheckGate?.await()
                        if (failNameChecks)
                            return@MockEngine respond("""{"error":"InternalServerError"}""", HttpStatusCode.InternalServerError, json)
                        val reserved = reservedNames.firstOrNull { name.contains(it, ignoreCase = true) }
                        respond(
                            AtJson.encodeToString(
                                CheckName.Output.serializer(),
                                CheckName.Output(reserved = reserved != null, name = reserved),
                            ),
                            headers = json,
                        )
                    }

                    "/xrpc/${Nsid.FEED_GET_AUTHOR_ACTIVITIES_BY_START}" -> {
                        val activities = ownActivities
                        if (activities == null) {
                            respond("""{"error":"InternalServerError"}""", HttpStatusCode.InternalServerError, json)
                        } else {
                            respond(
                                AtJson.encodeToString(
                                    GetAuthorActivitiesByStart.Output.serializer(),
                                    GetAuthorActivitiesByStart.Output(activities),
                                ),
                                headers = json,
                            )
                        }
                    }

                    "/xrpc/${Nsid.FEED_GET_ACTIVITY}" -> {
                        val view = servedActivities[request.url.parameters["uri"]] ?: servedActivity
                        if (view == null) {
                            respond("""{"error":"NotFound"}""", HttpStatusCode.BadRequest, json)
                        } else {
                            respond(AtJson.encodeToString(GetActivity.Output.serializer(), GetActivity.Output(view)), headers = json)
                        }
                    }

                    "/xrpc/${Nsid.GEAR_GET_GEAR}" -> {
                        val output = gearUsage[request.url.parameters["uri"]]
                        if (output == null) respond("""{"error":"NotFound"}""", HttpStatusCode.BadRequest, json)
                        else respond(AtJson.encodeToString(GetGear.Output.serializer(), output), headers = json)
                    }

                    "/xrpc/${Nsid.GOAL_GET_GOALS}" -> {
                        val actor = request.url.parameters["actor"].orEmpty()
                        goalRequests += actor
                        val goals = servedGoals.filter { it.uri.authority == actor }
                        respond(AtJson.encodeToString(GetGoals.Output.serializer(), GetGoals.Output(goals)), headers = json)
                    }

                    "/xrpc/${Nsid.GOAL_GET_GOAL}" -> {
                        val uri = request.url.parameters["uri"].orEmpty()
                        goalReads += uri
                        val output =
                            goalHistories[uri]
                                ?: servedGoals.firstOrNull { it.uri.value == uri }?.let { GetGoal.Output(it, periods = emptyList()) }
                        if (output == null) respond("""{"error":"NotFound"}""", HttpStatusCode.BadRequest, json)
                        else respond(AtJson.encodeToString(GetGoal.Output.serializer(), output), headers = json)
                    }

                    "/xrpc/${Nsid.GOAL_GET_GOAL_HISTORY_PREVIEW}" ->
                        respond(
                            AtJson.encodeToString(
                                GetGoalHistoryPreview.Output.serializer(),
                                GetGoalHistoryPreview.Output(goalHistoryPreview),
                            ),
                            headers = json,
                        )

                    "/xrpc/${GetMarkPreview.NSID}" ->
                        respond(AtJson.encodeToString(GetMarkPreview.Output.serializer(), markPreview), headers = json)

                    "/xrpc/${Nsid.GEAR_GET_ACTOR_GEAR}" -> {
                        val items = actorGear
                        if (items == null) respond("""{"error":"InternalServerError"}""", HttpStatusCode.InternalServerError, json)
                        else respond(AtJson.encodeToString(GetActorGear.Output.serializer(), GetActorGear.Output(items)), headers = json)
                    }

                    "/xrpc/${Nsid.GEAR_GET_GEAR_ACTIVITIES}" -> {
                        if (request.url.parameters["uri"] !in gearUsage)
                            respond("""{"error":"NotFound"}""", HttpStatusCode.BadRequest, json)
                        else
                            respond(
                                AtJson.encodeToString(GetGearActivities.Output.serializer(), GetGearActivities.Output(gearActivities)),
                                headers = json,
                            )
                    }

                    "/xrpc/${Nsid.FEED_GET_IMPORT_BATCH}" -> {
                        val pages = importBatchPages
                        val pageIndex = request.url.parameters["cursor"]?.toIntOrNull() ?: 0
                        val activities = if (pages != null) pages.getOrNull(pageIndex).orEmpty() else importBatch
                        val next = pages?.let { if (pageIndex + 1 < it.size) (pageIndex + 1).toString() else null }
                        if (pages != null) {
                            respond(
                                AtJson.encodeToString(
                                    GetImportBatch.Output.serializer(),
                                    GetImportBatch.Output(activities.orEmpty(), cursor = next),
                                ),
                                headers = json,
                            )
                        } else if (activities == null) respond("", HttpStatusCode.InternalServerError)
                        else
                            respond(
                                AtJson.encodeToString(GetImportBatch.Output.serializer(), GetImportBatch.Output(activities)),
                                headers = json,
                            )
                    }

                    "/xrpc/${Nsid.FEED_GET_ACTIVITY_STREAMS}" -> {
                        val data = activityStreams
                        if (failActivityStreams) {
                            respond("", HttpStatusCode.InternalServerError)
                        } else if (data == null) {
                            respond("""{"error":"NotFound"}""", HttpStatusCode.BadRequest, json)
                        } else {
                            val uri = AtUri(requireNotNull(request.url.parameters["uri"]))
                            val output = GetActivityStreams.Output(uri, visibility = Visibility.PUBLIC, channels = emptyList(), data = data)
                            respond(AtJson.encodeToString(GetActivityStreams.Output.serializer(), output), headers = json)
                        }
                    }

                    "/xrpc/com.atproto.server.describeServer" -> {
                        respond("""{"did":"did:web:pds.test","availableUserDomains":[".test"]}""", headers = json)
                    }

                    "/xrpc/com.atproto.space.createSpace" -> {
                        val tier = AtJson.parseToJsonElement(body(request)).jsonObject.getValue("skey").jsonPrimitive.content
                        respond("""{"space":"${space(tier)}"}""", headers = json)
                    }

                    "/xrpc/com.atproto.space.getRecord" -> {
                        if (request.url.parameters["collection"] == Nsid.ACTOR_PRIVACY_ZONES) {
                            if (failZoneReads)
                                return@MockEngine respond("""{"error":"InternalServerError"}""", HttpStatusCode.InternalServerError, json)
                            val value =
                                privacyZones ?: return@MockEngine respond("""{"error":"RecordNotFound"}""", HttpStatusCode.BadRequest, json)
                            return@MockEngine respond(
                                """{"uri":"at://$did/${Nsid.ACTOR_PRIVACY_ZONES}/self","cid":"bafyrec","value":$value}""",
                                headers = json,
                            )
                        }
                        if (request.url.parameters["collection"] == Nsid.NOTIFICATION_SEEN) {
                            val value =
                                inboxSeenRecord
                                    ?: return@MockEngine respond("""{"error":"RecordNotFound"}""", HttpStatusCode.BadRequest, json)
                            return@MockEngine respond(
                                """{"uri":"at://$did/${Nsid.NOTIFICATION_SEEN}/self","cid":"bafyrec","value":$value}""",
                                headers = json,
                            )
                        }
                        if (request.url.parameters["collection"] == Nsid.ACTOR_SHARE_PREFS) {
                            val value =
                                sharePrefs ?: return@MockEngine respond("""{"error":"RecordNotFound"}""", HttpStatusCode.BadRequest, json)
                            return@MockEngine respond(
                                """{"uri":"at://$did/${Nsid.ACTOR_SHARE_PREFS}/self","cid":"bafyrec","value":$value}""",
                                headers = json,
                            )
                        }
                        if (request.url.parameters["collection"] == Nsid.ACTOR_SEGMENT_PREFS) {
                            val value =
                                segmentPrefs ?: return@MockEngine respond("""{"error":"RecordNotFound"}""", HttpStatusCode.BadRequest, json)
                            return@MockEngine respond(
                                """{"uri":"at://$did/${Nsid.ACTOR_SEGMENT_PREFS}/self","cid":"bafyrec","value":$value}""",
                                headers = json,
                            )
                        }
                        if (request.url.parameters["collection"] == Nsid.ACTOR_GROUP_PREFS) {
                            val value =
                                groupPrefs ?: return@MockEngine respond("""{"error":"RecordNotFound"}""", HttpStatusCode.BadRequest, json)
                            return@MockEngine respond(
                                """{"uri":"at://$did/${Nsid.ACTOR_GROUP_PREFS}/self","cid":"bafyrec","value":$value}""",
                                headers = json,
                            )
                        }
                        if (request.url.parameters["collection"] == Nsid.ACTOR_LEADERBOARD_BRACKETS) {
                            val value =
                                leaderboardBrackets
                                    ?: return@MockEngine respond("""{"error":"RecordNotFound"}""", HttpStatusCode.BadRequest, json)
                            return@MockEngine respond(
                                """{"uri":"at://$did/${Nsid.ACTOR_LEADERBOARD_BRACKETS}/self","cid":"bafyrec","value":$value}""",
                                headers = json,
                            )
                        }
                        if (request.url.parameters["collection"] == Nsid.GEAR_AUTO_ASSIGN) {
                            val value =
                                gearAutoAssign
                                    ?: return@MockEngine respond("""{"error":"RecordNotFound"}""", HttpStatusCode.BadRequest, json)
                            return@MockEngine respond(
                                """{"uri":"at://$did/${Nsid.GEAR_AUTO_ASSIGN}/self","cid":"bafyrec","value":$value}""",
                                headers = json,
                            )
                        }
                        if (request.url.parameters["collection"] == Nsid.ACTOR_CLUB_PREFS) {
                            val value =
                                clubPrefs ?: return@MockEngine respond("""{"error":"RecordNotFound"}""", HttpStatusCode.BadRequest, json)
                            return@MockEngine respond(
                                """{"uri":"at://$did/${Nsid.ACTOR_CLUB_PREFS}/self","cid":"bafyrec","value":$value}""",
                                headers = json,
                            )
                        }
                        if (request.url.parameters["collection"] == Nsid.ACTOR_ACTIVITY_DEFAULTS) {
                            if (failDefaultsReads)
                                return@MockEngine respond("""{"error":"InternalServerError"}""", HttpStatusCode.InternalServerError, json)
                            val value =
                                activityDefaults
                                    ?: return@MockEngine respond("""{"error":"RecordNotFound"}""", HttpStatusCode.BadRequest, json)
                            return@MockEngine respond(
                                """{"uri":"at://$did/${Nsid.ACTOR_ACTIVITY_DEFAULTS}/self","cid":"bafyrec","value":$value}""",
                                headers = json,
                            )
                        }
                        val tier = request.url.parameters["space"].orEmpty().substringAfterLast('/')
                        val details = tiers[tier]
                        if (details == null) {
                            respond("""{"error":"RecordNotFound"}""", HttpStatusCode.BadRequest, json)
                        } else {
                            val value = """{"${'$'}type":"${Nsid.ACTOR_PRIVATE_DETAILS}","details":$details}"""
                            respond(
                                """{"uri":"at://$did/${Nsid.ACTOR_PRIVATE_DETAILS}/self","cid":"bafyrec","value":$value}""",
                                headers = json,
                            )
                        }
                    }

                    "/xrpc/com.atproto.space.putRecord",
                    "/xrpc/com.atproto.space.deleteRecord" -> {
                        val failed = failSpacePutsOf.any { """"collection":"$it"""" in body(request) }
                        if (failWrites || failed) {
                            respond("""{"error":"InternalServerError"}""", HttpStatusCode.InternalServerError, json)
                        } else {
                            val input = AtJson.parseToJsonElement(body(request)).jsonObject
                            val tier = input.getValue("space").jsonPrimitive.content.substringAfterLast('/')
                            val record = input["record"]?.jsonObject
                            val collection = input.getValue("collection").jsonPrimitive.content
                            if (collection == Nsid.ACTOR_ACTIVITY_DEFAULTS) activityDefaults = record?.toString()
                            if (collection == Nsid.ACTOR_PRIVACY_ZONES) privacyZones = record?.toString()
                            if (collection == Nsid.ACTOR_SEGMENT_PREFS) segmentPrefs = record?.toString()
                            if (collection == Nsid.ACTOR_SHARE_PREFS) sharePrefs = record?.toString()
                            if (collection == Nsid.ACTOR_GROUP_PREFS) groupPrefs = record?.toString()
                            if (collection == Nsid.ACTOR_LEADERBOARD_BRACKETS) leaderboardBrackets = record?.toString()
                            if (collection == Nsid.GEAR_AUTO_ASSIGN) gearAutoAssign = record?.toString()
                            if (collection == Nsid.ACTOR_CLUB_PREFS) clubPrefs = record?.toString()
                            if (collection == Nsid.NOTIFICATION_SEEN) inboxSeenRecord = record?.toString()
                            if (collection == Nsid.FEED_ACTIVITY_DEVICES) {
                                val rkey = input.getValue("rkey").jsonPrimitive.content
                                if (record == null) activityDevices.remove(rkey) else activityDevices[rkey] = record
                            }
                            if (collection == Nsid.GEAR_COLLECTION) {
                                val rkey = input.getValue("rkey").jsonPrimitive.content
                                if (record == null) gearCollections.remove(rkey) else gearCollections[rkey] = record
                            }
                            if (collection == Nsid.GEAR_ITEM) {
                                val rkey = input.getValue("rkey").jsonPrimitive.content
                                if (record == null) gear[tier]?.remove(rkey) else gear.getOrPut(tier) { mutableMapOf() }[rkey] = record
                            }
                            if (collection != Nsid.ACTOR_PRIVATE_DETAILS) {
                                record?.let { otherSpacePuts += tier to it }
                            } else if (record == null) {
                                tiers.remove(tier)
                            } else {
                                val details = record.getValue("details").jsonObject
                                tiers[tier] = details
                                tierPuts += JsonObject(mapOf("details" to details, "visibility" to JsonPrimitive(tier)))
                            }
                            respond("""{"uri":"at://$did/${Nsid.ACTOR_PRIVATE_DETAILS}/self","cid":"bafyrec"}""", headers = json)
                        }
                    }

                    "/xrpc/app.activitytracker.actor.getProfile" -> {
                        val other = request.url.parameters["actor"]?.let(servedProfiles::get)
                        if (other != null) return@MockEngine respond(other, headers = json)
                        val view = AtJson.parseToJsonElement(profileRecord ?: "{}").jsonObject
                        val fields =
                            listOfNotNull(
                                """"did":"$did"""",
                                """"handle":"alice.test"""",
                                view["displayName"]?.let { """"displayName":$it""" },
                                view["description"]?.let { """"description":$it""" },
                                """"signedOutLabel":true""".takeIf { signedOutLabel },
                            )
                        respond(fields.joinToString(",", "{", "}"), headers = json)
                    }

                    "/xrpc/${Nsid.GRAPH_GET_FOLLOW_REQUESTS}" -> {
                        if (failFollowRequests) {
                            respond("""{"error":"InternalServerError"}""", HttpStatusCode.InternalServerError, json)
                        } else {
                            respond("""{"requests":[${followRequestsServed.joinToString(",")}]}""", headers = json)
                        }
                    }

                    "/xrpc/${Nsid.FEED_GET_MENTION_SUGGESTIONS}" -> respond(mentions.answer(request), headers = json)

                    "/xrpc/${Nsid.NOTIFICATION_LIST_NOTIFICATIONS}",
                    "/xrpc/${Nsid.NOTIFICATION_GET_UNREAD_COUNT}" -> {
                        if (failInbox) {
                            respond("""{"error":"InternalServerError"}""", HttpStatusCode.InternalServerError, json)
                        } else {
                            val lists = request.url.encodedPath.endsWith(Nsid.NOTIFICATION_LIST_NOTIFICATIONS)
                            respond(if (lists) inboxPage(request) else inboxUnread(request), headers = json)
                        }
                    }

                    "/xrpc/${Nsid.FEED_GET_ACTIVITY_INVITES}" -> {
                        respond(
                            AtJson.encodeToString(GetActivityInvites.Output.serializer(), GetActivityInvites.Output(invitesServed)),
                            headers = json,
                        )
                    }

                    "/xrpc/${Nsid.FEED_GET_ACTIVITY_INVITE}" -> {
                        val output = inviteServed[request.url.parameters["uri"]]
                        if (output == null) {
                            respond("""{"error":"NotFound"}""", HttpStatusCode.BadRequest, json)
                        } else {
                            respond(AtJson.encodeToString(GetActivityInvite.Output.serializer(), output), headers = json)
                        }
                    }

                    "/xrpc/${Nsid.FEED_GET_ACTIVITY_INVITEES}" -> {
                        respond(
                            AtJson.encodeToString(GetActivityInvitees.Output.serializer(), GetActivityInvitees.Output(inviteesServed)),
                            headers = json,
                        )
                    }

                    "/xrpc/${Nsid.CLUB_GET_CLUBS}" -> {
                        val club =
                            """{"did":"did:plc:lonepeak","handle":"lonepeak.test","displayName":"Lone Peak Runners","sports":["run"],""" +
                                """"kind":"club","joinPolicy":"open","visibility":"public","memberCount":12,"access":"full"}"""
                        respond("""{"clubs":[${if (inAClub) club else ""}]}""", headers = json)
                    }

                    "/xrpc/${Nsid.CLUB_GET_CLUB}" -> {
                        val basic =
                            """{"did":"did:plc:lonepeak","handle":"lonepeak.test","displayName":"Lone Peak Runners",""" +
                                """"sports":["run","ride"],""" +
                                """"kind":"club","joinPolicy":"open","visibility":"public","memberCount":12,"access":"full"}"""
                        respond("""{"club":{"basic":$basic,"memberListVisibility":"members","rules":[]}}""", headers = json)
                    }

                    "/xrpc/${Nsid.CLUB_GET_CLUB_GOALS}" -> {
                        val club = request.url.parameters["club"].orEmpty()
                        val goals = servedClubGoals.filter { it.club.did.value == club }
                        respond(AtJson.encodeToString(GetClubGoals.Output.serializer(), GetClubGoals.Output(goals)), headers = json)
                    }

                    "/xrpc/${Nsid.CLUB_GET_CLUB_GOAL}" -> {
                        val goal = servedClubGoals.firstOrNull { it.uri.value == request.url.parameters["uri"] }
                        if (goal == null) respond("""{"error":"NotFound"}""", HttpStatusCode.BadRequest, json)
                        else
                            respond(
                                AtJson.encodeToString(GetClubGoal.Output.serializer(), GetClubGoal.Output(goal, riders = emptyList())),
                                headers = json,
                            )
                    }

                    "/xrpc/${Nsid.CLUB_GET_CLUB_SPAN_TOTALS}" -> {
                        val params = request.url.parameters
                        clubSpanRequests += "${params["sport"] ?: "-"} ${params["start"]} ${params["end"]}"
                        val output = clubSpanTotals
                        if (output == null) respond("""{"error":"NotAllowed"}""", HttpStatusCode.Forbidden, json)
                        else respond(AtJson.encodeToString(GetClubSpanTotals.Output.serializer(), output), headers = json)
                    }

                    "/xrpc/${Nsid.CLUB_GET_CALENDAR_FEED}" ->
                        respond("""{"url":"https://appview.test/calendar/feed$calendarFeedVersion.ics"}""", headers = json)

                    "/xrpc/${Nsid.CLUB_RESET_CALENDAR_FEED}" -> {
                        calendarFeedVersion++
                        respond("""{"url":"https://appview.test/calendar/feed$calendarFeedVersion.ics"}""", headers = json)
                    }

                    "/xrpc/${Nsid.GRAPH_GET_FOLLOWERS}" -> {
                        val accounts = followers.joinToString(",") { """{"did":"$it","handle":"${it.substringAfterLast(':')}.test"}""" }
                        respond("""{"subject":{"did":"$did","handle":"alice.test"},"followers":[$accounts]}""", headers = json)
                    }

                    "/xrpc/com.atproto.space.deleteSpace" -> {
                        if (refuseSpaceDeletes) {
                            respond("""{"error":"InvalidRequest","message":"refused"}""", HttpStatusCode.BadRequest, json)
                        } else {
                            deletedSpaces +=
                                AtJson.parseToJsonElement(body(request))
                                    .jsonObject
                                    .getValue("space")
                                    .jsonPrimitive
                                    .content
                                    .substringAfterLast('/')
                            respond("{}", headers = json)
                        }
                    }

                    "/xrpc/com.atproto.repo.describeRepo" -> {
                        respond("""{"handle":"alice.test","did":"$did","collections":[]}""", headers = json)
                    }

                    "/xrpc/${Nsid.FEED_GET_ACTIVITY_CRAGS}" ->
                        respond(
                            AtJson.encodeToString(
                                GetActivityCrags.Output.serializer(),
                                GetActivityCrags.Output(emptyList(), yours = ownCrags),
                            ),
                            headers = json,
                        )

                    "/xrpc/${Nsid.FEED_GET_ACTIVITY_VENUES}" -> {
                        val sport = request.url.parameters["sport"].orEmpty()
                        val fitting = ownVenues.filter {
                            VenueFacility.admitsAny(it.site.record.venue?.facilities.orEmpty(), sport, request.url.parameters["subSport"])
                        }
                        respond(
                            AtJson.encodeToString(GetActivityVenues.Output.serializer(), GetActivityVenues.Output(yours = fitting)),
                            headers = json,
                        )
                    }

                    "/xrpc/${Nsid.FEED_SEARCH_SITES}" ->
                        respond(AtJson.encodeToString(SearchSites.Output.serializer(), SearchSites.Output(venuesNearby)), headers = json)

                    "/xrpc/${Nsid.FEED_GET_CRAG_ROUTES}" -> {
                        val routes = servedCragRoutes[request.url.parameters["crag"]].orEmpty()
                        val served = GetCragRoutes.Output(routes = routes, styleCounts = emptyList(), total = routes.size)
                        respond(AtJson.encodeToString(GetCragRoutes.Output.serializer(), served), headers = json)
                    }

                    "/xrpc/${Nsid.FEED_GET_SEGMENT}",
                    "/xrpc/${Nsid.FEED_GET_SITE}" -> {
                        val uri = request.url.parameters["uri"].orEmpty()
                        val rkey = uri.substringAfterLast('/')
                        val segment = request.url.encodedPath.endsWith("getSegment")
                        val status = (if (segment) ownSegments[rkey] else ownSites[rkey])
                        val creator = """{"did":"$did","handle":"alice.test"}"""
                        val created = """"createdAt":"2026-10-01T00:00:00Z""""
                        when {
                            status == null -> respond("""{"error":"NotFound"}""", HttpStatusCode.BadRequest, json)
                            segment ->
                                respond(
                                    """{"segment":{"uri":"$uri","cid":"bafyseg","creator":$creator,"distanceMeters":1000,""" +
                                        """"status":"$status","record":{"name":"Hill","sport":"run","line":"_p~iF~ps|U_ulLnnqC",""" +
                                        """"source":"athlete","license":"CC0-1.0",$created}}}""",
                                    headers = json,
                                )
                            else ->
                                respond(
                                    """{"site":{"uri":"$uri","cid":"bafysite","creator":$creator,"status":"$status",""" +
                                        """"kind":"dive",""" +
                                        """"record":{"kind":"dive","name":"Blue Hole","lat":0,"lng":0,"radius":100,"source":"athlete",""" +
                                        """"license":"CC0-1.0",$created}}}""",
                                    headers = json,
                                )
                        }
                    }

                    "/xrpc/com.atproto.repo.listRecords",
                    "/xrpc/com.atproto.space.listRecords" -> {
                        val place = request.url.parameters["space"]?.substringAfterLast('/') ?: "repo"
                        val collection = request.url.parameters["collection"]
                        val owned = if (collection == Nsid.FEED_SEGMENT) ownSegments else ownSites
                        val records =
                            if ((collection == Nsid.FEED_SEGMENT || collection == Nsid.FEED_DIVE_SITE) && place == "repo")
                                // One page: a cursor-less answer ends the listing.
                                owned.keys.map { """{"uri":"at://$did/$collection/$it","cid":"bafyrec","value":{}}""" }
                            else if (request.url.parameters["collection"] == Nsid.GEAR_COLLECTION && place == "self")
                                gearCollections.map { (rkey, value) ->
                                    """{"collection":"${Nsid.GEAR_COLLECTION}","rkey":"$rkey","cid":"bafyrec","value":$value}"""
                                }
                            else if (collection == AtprotoNsid.BSKY_GRAPH_FOLLOW && place == "repo")
                                bskyFollows.mapIndexed { i, subject ->
                                    """{"uri":"at://$did/$collection/f$i","cid":"bafyf","value":""" +
                                        """{"${'$'}type":"$collection","subject":"$subject","createdAt":"2026-01-01T00:00:00Z"}}"""
                                }
                            else if (collection == Nsid.AI_PREFERENCE && place == "repo")
                                aiPreferences.map { (rkey, value) ->
                                    """{"uri":"at://$did/$collection/$rkey","cid":"bafyrec","value":$value}"""
                                }
                            else if (collection == Nsid.FORMY_ACTIVITY && place == "repo")
                                formyRecords.map { (rkey, value) ->
                                    """{"uri":"at://$did/$collection/$rkey","cid":"bafyrec","value":$value}"""
                                }
                            else if (collection == Nsid.GRAPH_FOLLOW_DECLINE && place == "self")
                                followDeclines.map {
                                    """{"collection":"${Nsid.GRAPH_FOLLOW_DECLINE}","rkey":"$it","cid":"bafyrec","value":{}}"""
                                }
                            else if (request.url.parameters["collection"] == Nsid.FEED_ACTIVITY_DEVICES && place == "self")
                                activityDevices.map { (rkey, value) ->
                                    """{"collection":"${Nsid.FEED_ACTIVITY_DEVICES}","rkey":"$rkey","cid":"bafyrec","value":$value}"""
                                }
                            else if (request.url.parameters["collection"] != Nsid.GEAR_ITEM) emptyList()
                            else
                                gear[place].orEmpty().map { (rkey, value) ->
                                    if (place == "repo") """{"uri":"at://$did/${Nsid.GEAR_ITEM}/$rkey","cid":"bafyrec","value":$value}"""
                                    else """{"collection":"${Nsid.GEAR_ITEM}","rkey":"$rkey","cid":"bafyrec","value":$value}"""
                                }
                        respond("""{"records":[${records.joinToString(",")}]}""", headers = json)
                    }

                    "/xrpc/${GetBlueskyMatches.NSID}" -> {
                        val asked = request.url.parameters.getAll("actors").orEmpty()
                        respond("""{"profiles":[${asked.mapNotNull { blueskyUsers[it] }.joinToString(",")}]}""", headers = json)
                    }

                    "/xrpc/com.atproto.repo.deleteRecord" -> {
                        val input = AtJson.parseToJsonElement(body(request)).jsonObject
                        repoDeletes += input.getValue("collection").jsonPrimitive.content to input.getValue("rkey").jsonPrimitive.content
                        if (input.getValue("collection").jsonPrimitive.content == Nsid.GEAR_ITEM) {
                            gear["repo"]?.remove(input.getValue("rkey").jsonPrimitive.content)
                        }
                        if (input.getValue("collection").jsonPrimitive.content == Nsid.ACTOR_ORGANIZATION) organizationRecord = null
                        if (input.getValue("collection").jsonPrimitive.content == Nsid.AI_PREFERENCE) {
                            aiPreferences.remove(input.getValue("rkey").jsonPrimitive.content)
                        }
                        respond("{}", headers = json)
                    }

                    "/xrpc/com.atproto.repo.applyWrites" -> {
                        if (failWrites) {
                            respond("""{"error":"InternalServerError"}""", HttpStatusCode.InternalServerError, json)
                        } else {
                            appliedWrites += AtJson.parseToJsonElement(body(request)).jsonObject
                            respond("{}", headers = json)
                        }
                    }

                    "/xrpc/com.atproto.repo.putRecord" -> {
                        if (failWrites) {
                            respond("""{"error":"InternalServerError"}""", HttpStatusCode.InternalServerError, json)
                        } else {
                            val put = (request.body as OutgoingContent.ByteArrayContent).bytes().decodeToString()
                            putBodies += put
                            val input = AtJson.parseToJsonElement(put).jsonObject
                            if (input.getValue("collection").jsonPrimitive.content == Nsid.GEAR_ITEM) {
                                gear.getOrPut("repo") { mutableMapOf() }[input.getValue("rkey").jsonPrimitive.content] =
                                    input.getValue("record").jsonObject
                            }
                            if (input.getValue("collection").jsonPrimitive.content == Nsid.ACTOR_ORGANIZATION) {
                                organizationRecord = input.getValue("record").toString()
                            }
                            if (input.getValue("collection").jsonPrimitive.content == Nsid.AI_PREFERENCE) {
                                aiPreferences[input.getValue("rkey").jsonPrimitive.content] = input.getValue("record").toString()
                            }
                            respond("""{"uri":"at://$did/x/y","cid":"bafyrec"}""", headers = json)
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

    private fun body(request: HttpRequestData) = (request.body as OutgoingContent.ByteArrayContent).bytes().decodeToString()

    private fun space(tier: String) = "at:space/$did/${Nsid.SPACE_ATHLETE}/$tier"

    @Suppress("LongParameterList") // One per repository a presenter test needs.
    class Repos(
        val db: AppDatabase,
        val activities: ActivityRepository,
        val profiles: ProfileRepository,
        val units: UnitsRepository,
        val auth: AuthRepository,
        val recentTypes: RecentActivityTypes,
        val feed: FeedRepository,
        val defaults: ActivityDefaults,
        val privacy: PrivacyZones,
        val manager: ActivityManager,
        val suggestions: CombineSuggestions,
        val blocks: BlockRepository,
        val segmentPrefs: SegmentPrefsRepository,
        val leaderboardBrackets: LeaderboardBracketsRepository,
        val groupPrefs: GroupPrefsRepository,
        val gear: GearRepository,
        val gearDefaults: GearDefaults,
        val gearCollections: GearCollections,
        val invites: ActivityInvitesRepository,
        val devices: ActivityDevicesStore,
        val places: ActivityPlaces,
        /** The session's outbox loop, as `App` runs it; a test starts it ([OutboxPacer.run]) when writes should go on their own. */
        val pacer: OutboxPacer,
        /** The upload queue over the session's outbox (data/upload-queue). */
        val uploads: UploadQueue,
        /** Batch saves app-wide, as `AppScope` holds them: one per test's session (feed/batch-import). */
        val saves: ImportSaves,
        /** The session's persisted batch saves, keeping no picked files: a save runs from them in this process. */
        val saveStore: ImportSaveStore,
        val clients: SessionClients,
        /** Data exports app-wide, staging in memory (auth/data-export). */
        val exports: DataExports,
        /** The session's export runner, over [exports], straight from the fake PDS. */
        val dataExporter: DataExporter,
        /** What the device remembers of the account across sessions: its spaces, and a leave under way (auth/leaving). */
        val marks: AccountMarks,
        /** Leaving Activity Tracker, against the fake PDS (auth/leaving). */
        val leaveJob: LeaveJob,
        /** The device's recorder, which [auth] and [leaveJob] stop. */
        val recorder: ActivityRecorder,
        /** The record screen's figure tiles, kept on the device. */
        val figureTiles: RecordFigureTiles,
        /** Alice's clubs and club invites (clubs/club-invites), against a group host at `host.test` the fake services don't serve. */
        val clubs: ClubRepository,
        /** Alice's club feed choices (clubs/club-feed), over [clubPrefs], which [defaults] reads too. */
        val clubPrefs: ClubPrefsRepository,
        /** Alice's club events (clubs/club-events), against the same group host as [clubs]. */
        val clubEvents: ClubEventRepository,
        /** Alice's follow requests and their answers (graph/follow-requests), over [followRequestsServed] and [followDeclines]. */
        val followRequests: FollowRequestsRepository,
        /** Alice's club moderation (clubs/club-moderation), against the same group host as [clubs]. */
        val clubModeration: ClubModerationRepository,
        /** Whether Alice shares her Public activities with other apps (feed/formy-mirror), over [sharePrefs]. */
        val sharePrefs: SharePrefsRepository,
        /** Alice's goals (goals/goals-page), over [servedGoals] and the outbox's goal saves. */
        val goals: GoalRepository,
        /** The goals of Alice's clubs (goals/club-goals), over [servedClubGoals], set as the club through [clubSessions]. */
        val clubGoals: ClubGoalRepository,
        /** Alice's private stars on segments, from her `self` space. */
        val segmentStars: SegmentStars,
        val segmentLookups: SegmentRepository,
        /** Alice's organization declaration (clubs/organization-accounts), queued through the outbox. */
        val organizations: OrganizationRepository,
        /** Signing in as a club at `host.test`, kept in [clubSessions]; the browser it opens records each URL in [clubSignInsOpened]. */
        val clubSignIn: ClubSignIn,
        /** Alice's and her clubs' vouches (clubs/delegated-verification), over [vouchScope], [servedOwnVouches] and [servedVouchable]. */
        val vouches: VouchRepository,
        /** Whether this device's forms remind Alice of photos with no description (feed/photo-descriptions). */
        val photoReminder: PhotoReminderSetting,
        /** The accounts this device offers at sign-in (auth/handle-typeahead), which [auth] remembers and forgets. */
        val knownAccounts: KnownAccounts,
        /** Whether sign-in on this device also searches Bluesky (auth/handle-typeahead), which Settings turns off. */
        val blueskySearch: BlueskySearchSetting,
        /** Alice's Bluesky profile, read from her repo (profile/onboarding), over [bskyProfileRecord]. */
        val bluesky: BlueskyProfileReader,
        /** Her Bluesky follows who use the app (graph/bluesky-suggestions), over [bskyFollows] and [blueskyUsers]. */
        val blueskyFollows: BlueskyFollows,
        /** Whether onboarding opens, and its mark once done. */
        val onboarding: OnboardingCheck,
        /** Whether Alice dismissed the Bluesky suggestions on this device. */
        val blueskyDismissal: BlueskySuggestionsDismissal,
        /** Alice's AI preference (profile/ai-preference), over [aiPreferences], queued through the outbox. */
        val aiPreferences: AiPreferenceRepository,
        /** The comments, replies and mentions that reached Alice (graph/inbox-updates), over [inboxServed]. */
        val inbox: InboxRepository,
        /** What waits in Alice's Inbox and what's new there; a test runs it ([InboxCount.run]) as the session does. */
        val inboxCount: InboxCount,
        /** Crags and other sites, over [ownCrags]. */
        val sites: SiteRepository,
        /** A crag's routes, over [servedCragRoutes]; a route Alice adds is queued through the outbox. */
        val routes: RouteRepository,
        /** Venues, over [ownVenues]. */
        val venuePicks: VenuePicks,
    ) {

        /** The gear picker's producer, as Metro injects it into the record, manual entry, import and edit presenters. */
        val gearChoices: GearChoices
            get() = GearChoices(gear, gearDefaults, gearCollections)

        /** The mentions of the texts Alice writes about her own things, as Metro injects them into those texts' presenters. */
        val mentions: OwnTextMentions
            get() = OwnTextMentions(feed, units)
    }

    /** The moderator side for another session on the same fake services; with no [labelerDid] the athlete can't moderate. */
    suspend fun moderation(labelerDid: Did? = null) =
        ModerationRepository(signedInTestSession(http, did = did, labelerDid = labelerDid).clients)

    @Suppress("LongMethod") // Wires every store a test reaches for.
    suspend fun repos(defaultUnits: UnitSystem = UnitSystem.Metric, suggestionClock: Clock = Clock.System): Repos {
        val session = signedInTestSession(http, did = did, scope = scope)
        val (db, manager, clients) = session
        clubSessions = testClubSessions(db)
        val clubs = testClubRepository(session, http, sessions = clubSessions)
        clients.resolveSpacesSupport()
        val saves = testImportSaves(db)
        val exportFiles = InMemoryExportFiles()
        val exports = testDataExports(db, exportFiles)
        val localLikes = LocalLikes()
        val feed = FeedRepository(db, clients, localLikes, Logger)
        val recentTypes = RecentActivityTypes(db, clients, feed)
        val zones = TestZones(db, clients)
        val privacy = PrivacyZones(clients, Clock.System, Logger)
        val places = ActivityPlaces(clients, Clock.System, Logger)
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
                places,
                privacy,
                zones.routes(privacy, feed),
                feed.state,
                localLikes,
                recentTypes,
                Clock.System,
                testSegments(db, clients, zones.writer, zones.outbox, privacy, zones.tracks).tracks,
                testSegments(db, clients, zones.writer, zones.outbox, privacy, zones.tracks).sweeper,
                zones.formy,
            )
        val profiles = zones.profiles()
        val units = UnitsRepository(profiles, Logger, defaultUnits)
        val gearCollections = zones.gearCollections
        val activityManager =
            ActivityManager(
                db,
                clients,
                zones.outbox,
                zones.writer,
                zones.streams,
                zones.tracks,
                zones.sources,
                zones.devices,
                zones.moves(places, feed),
                places,
                feed.state,
                feed,
                privacy,
                Clock.System,
                activities,
                testSegments(db, clients, zones.writer, zones.outbox, privacy, zones.tracks).tracks,
                zones.formy,
                BlueskyPostOperation(db, clients, Clock.System),
            )
        val recorder = ActivityRecorder(FakeLocationTracker(), Clock.System)
        val knownAccounts = KnownAccounts(db)
        val auth =
            AuthRepository(
                manager,
                db,
                http,
                recorder,
                knownAccounts,
                testAccountCleanups(db, saves, exports, testClubSessions(db)),
                Logger,
            )
        val marks = AccountMarks(db)
        val clubPrefs = ClubPrefsRepository(clients, Clock.System, zones.selfRecords)
        val invites = ActivityInvitesRepository(db, clients, activities, feed, Clock.System, Logger)
        val followRequests = FollowRequestsRepository(clients, zones.writer, Clock.System)
        val clubModeration = testClubModerationRepository(session, http, sessions = clubSessions, clubs = clubs)
        val inbox = InboxRepository(db, clients, zones.inboxSeen)
        return Repos(
            db,
            activities,
            profiles,
            units,
            auth,
            recentTypes,
            feed,
            ActivityDefaults(db, clients, clubPrefs, zones.selfRecords),
            privacy,
            activityManager,
            CombineSuggestions(db, clients, feed, zones.tracks, suggestionClock),
            BlockRepository(clients, zones.writer, zones.outbox, feed.state, Clock.System),
            segmentsOf(clients).prefs,
            LeaderboardBracketsRepository(clients, profiles, Clock.System, Logger, zones.selfRecords),
            segmentsOf(clients).groups,
            GearRepository(clients, Clock.System, feed, gearCollections, zones.gearSaves(feed), Logger),
            zones.gearDefaults,
            gearCollections,
            invites,
            zones.devices,
            places,
            OutboxPacer(db, clients, activities, Clock.System, Logger),
            UploadQueue(
                db,
                clients,
                RejectedChanges(db, clients, zones.outbox, setOf(FeedDiscards(feed, localLikes, db)), zones.operations),
                Clock.System,
                saves,
            ),
            saves,
            ImportSaveStore(db, clients, KeepNothing, saves, Clock.System),
            clients,
            exports,
            DataExporter(
                db,
                clients,
                exportFiles,
                ActivityExporter(db, clients, zones.tracks, zones.sources, feed),
                exports,
                Clock.System,
                Logger,
            ),
            marks,
            LeaveJob(db, clients, marks, auth, recorder, Logger),
            recorder,
            RecordFigureTiles(db),
            clubs,
            clubPrefs,
            testClubEventRepository(session, http, sessions = clubSessions),
            followRequests,
            clubModeration,
            SharePrefsRepository(clients, Clock.System, zones.selfRecords, zones.formy),
            GoalRepository(clients, Clock.System, zones.goalSaves),
            testClubGoalRepository(session, http, sessions = clubSessions, clubs = clubs),
            SegmentStars(clients, zones.writer, zones.outbox, Clock.System),
            SegmentRepository(clients),
            OrganizationRepository(clients, zones.writer, zones.outbox, Clock.System),
            ClubSignIn(
                checkNotNull(manager.restore()) { "signed in" },
                testClubSignIns(db, http, testClubConfig(), clubSessions),
                AuthBrowser { clubSignInsOpened += it },
            ),
            testVouchRepository(session, http, zones.writer, zones.outbox, sessions = clubSessions),
            PhotoReminderSetting(db),
            knownAccounts,
            BlueskySearchSetting(db),
            BlueskyProfileReader(clients),
            BlueskyFollows(clients),
            OnboardingCheck(db, clients, profiles, BlueskyProfileReader(clients)),
            BlueskySuggestionsDismissal(db, clients),
            AiPreferenceRepository(clients, zones.writer, zones.outbox, Clock.System),
            inbox,
            InboxCount(followRequests, invites, clubs, clubModeration, inbox, Logger),
            SiteRepository(clients),
            RouteRepository(clients, zones.writer, zones.outbox, Clock.System),
            VenuePicks(clients),
        )
    }

    companion object {
        /** The club whose session [actAsClub] holds: the AppView's Lone Peak Runners. */
        val CLUB = Did("did:plc:lonepeak")

        /** The most `getUnreadCount` says. */
        private const val MOST_UNREAD = 100
    }
}
