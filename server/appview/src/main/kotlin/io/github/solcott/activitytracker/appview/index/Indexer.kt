package io.github.solcott.activitytracker.appview.index

import io.github.solcott.activitytracker.appview.ProfileDetailRules
import io.github.solcott.activitytracker.appview.ProfileSportRules
import io.github.solcott.activitytracker.appview.db.Activities
import io.github.solcott.activitytracker.appview.db.ActivityBestEfforts
import io.github.solcott.activitytracker.appview.db.ActivityCrags
import io.github.solcott.activitytracker.appview.db.ActivityDetails
import io.github.solcott.activitytracker.appview.db.ActivityGear
import io.github.solcott.activitytracker.appview.db.ActivityGroupPairs
import io.github.solcott.activitytracker.appview.db.ActivityHighlights
import io.github.solcott.activitytracker.appview.db.ActivityHighlightsBuilt
import io.github.solcott.activitytracker.appview.db.ActivityInvitePairs
import io.github.solcott.activitytracker.appview.db.ActivityInvites
import io.github.solcott.activitytracker.appview.db.ActivityMediaBlobs
import io.github.solcott.activitytracker.appview.db.ActivityMembers
import io.github.solcott.activitytracker.appview.db.ActivityMoves
import io.github.solcott.activitytracker.appview.db.ActivityStreamFetchFailures
import io.github.solcott.activitytracker.appview.db.ActivityStreams
import io.github.solcott.activitytracker.appview.db.ActivityVenueStarts
import io.github.solcott.activitytracker.appview.db.ActivityZones
import io.github.solcott.activitytracker.appview.db.Actors
import io.github.solcott.activitytracker.appview.db.AiPreferences
import io.github.solcott.activitytracker.appview.db.AthleteDayTotals
import io.github.solcott.activitytracker.appview.db.AthleteFtp
import io.github.solcott.activitytracker.appview.db.AthleteMonthTotals
import io.github.solcott.activitytracker.appview.db.AthleteStatTotalsBuilt
import io.github.solcott.activitytracker.appview.db.Blocks
import io.github.solcott.activitytracker.appview.db.BrandReviews
import io.github.solcott.activitytracker.appview.db.BskyBlockBackfillFailures
import io.github.solcott.activitytracker.appview.db.ClubCalendarTokens
import io.github.solcott.activitytracker.appview.db.ClubDiscussionWriters
import io.github.solcott.activitytracker.appview.db.ClubEventActivities
import io.github.solcott.activitytracker.appview.db.ClubEventRaces
import io.github.solcott.activitytracker.appview.db.ClubEventWriters
import io.github.solcott.activitytracker.appview.db.ClubEvents
import io.github.solcott.activitytracker.appview.db.ClubGoals
import io.github.solcott.activitytracker.appview.db.ClubInboxes
import io.github.solcott.activitytracker.appview.db.ClubLabelers
import io.github.solcott.activitytracker.appview.db.ClubLabels
import io.github.solcott.activitytracker.appview.db.ClubMembers
import io.github.solcott.activitytracker.appview.db.ClubPins
import io.github.solcott.activitytracker.appview.db.ClubRoles
import io.github.solcott.activitytracker.appview.db.ClubRsvps
import io.github.solcott.activitytracker.appview.db.ClubRules
import io.github.solcott.activitytracker.appview.db.ClubSports
import io.github.solcott.activitytracker.appview.db.ClubThreads
import io.github.solcott.activitytracker.appview.db.ClubTrailUpdateBlobs
import io.github.solcott.activitytracker.appview.db.ClubTrailUpdates
import io.github.solcott.activitytracker.appview.db.Clubs
import io.github.solcott.activitytracker.appview.db.CommentHides
import io.github.solcott.activitytracker.appview.db.Comments
import io.github.solcott.activitytracker.appview.db.CourseGrants
import io.github.solcott.activitytracker.appview.db.FollowApprovals
import io.github.solcott.activitytracker.appview.db.Follows
import io.github.solcott.activitytracker.appview.db.FormyActivities
import io.github.solcott.activitytracker.appview.db.FormyCoreDeletes
import io.github.solcott.activitytracker.appview.db.GearItems
import io.github.solcott.activitytracker.appview.db.GearMountRows
import io.github.solcott.activitytracker.appview.db.GoalMetMarks
import io.github.solcott.activitytracker.appview.db.GoalPauseNotes
import io.github.solcott.activitytracker.appview.db.Goals
import io.github.solcott.activitytracker.appview.db.InboxEventUpdates
import io.github.solcott.activitytracker.appview.db.InboxItems
import io.github.solcott.activitytracker.appview.db.IngestFailures
import io.github.solcott.activitytracker.appview.db.Likes
import io.github.solcott.activitytracker.appview.db.ListedTierRow
import io.github.solcott.activitytracker.appview.db.Mutes
import io.github.solcott.activitytracker.appview.db.OrgClasses
import io.github.solcott.activitytracker.appview.db.Organizations
import io.github.solcott.activitytracker.appview.db.Origins
import io.github.solcott.activitytracker.appview.db.OutsideVerifications
import io.github.solcott.activitytracker.appview.db.PathSectionMedia
import io.github.solcott.activitytracker.appview.db.Paths
import io.github.solcott.activitytracker.appview.db.Posts
import io.github.solcott.activitytracker.appview.db.RaceOptIns
import io.github.solcott.activitytracker.appview.db.RecordShadows
import io.github.solcott.activitytracker.appview.db.ReportTables
import io.github.solcott.activitytracker.appview.db.Reposts
import io.github.solcott.activitytracker.appview.db.RouteCreations
import io.github.solcott.activitytracker.appview.db.RouteTicks
import io.github.solcott.activitytracker.appview.db.Routes
import io.github.solcott.activitytracker.appview.db.SegmentBoardEfforts
import io.github.solcott.activitytracker.appview.db.SegmentCandidateRiders
import io.github.solcott.activitytracker.appview.db.SegmentCreations
import io.github.solcott.activitytracker.appview.db.SegmentEfforts
import io.github.solcott.activitytracker.appview.db.SegmentJobFailures
import io.github.solcott.activitytracker.appview.db.SegmentNameProposals
import io.github.solcott.activitytracker.appview.db.SegmentNameVotes
import io.github.solcott.activitytracker.appview.db.SegmentTracks
import io.github.solcott.activitytracker.appview.db.Segments
import io.github.solcott.activitytracker.appview.db.SiteCreations
import io.github.solcott.activitytracker.appview.db.SiteMoves
import io.github.solcott.activitytracker.appview.db.SiteReportBlobs
import io.github.solcott.activitytracker.appview.db.SiteReports
import io.github.solcott.activitytracker.appview.db.SiteVisits
import io.github.solcott.activitytracker.appview.db.Sites
import io.github.solcott.activitytracker.appview.db.SpaceSync
import io.github.solcott.activitytracker.appview.db.StewardshipApplications
import io.github.solcott.activitytracker.appview.db.StewardshipSubjects
import io.github.solcott.activitytracker.appview.db.Stewardships
import io.github.solcott.activitytracker.appview.db.TrailDetailSuggestions
import io.github.solcott.activitytracker.appview.db.TrailDetailVotes
import io.github.solcott.activitytracker.appview.db.TrailReportBlobs
import io.github.solcott.activitytracker.appview.db.TrailReports
import io.github.solcott.activitytracker.appview.db.VouchMayVouch
import io.github.solcott.activitytracker.appview.db.Vouches
import io.github.solcott.activitytracker.appview.db.dropListing
import io.github.solcott.activitytracker.appview.db.likeStartsWith
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.segments.BoardScope
import io.github.solcott.activitytracker.appview.segments.ClubDomains
import io.github.solcott.activitytracker.appview.segments.SegmentJobs
import io.github.solcott.activitytracker.appview.segments.SegmentMatcher
import io.github.solcott.activitytracker.appview.segments.SegmentNameRules
import io.github.solcott.activitytracker.appview.segments.SegmentPins
import io.github.solcott.activitytracker.appview.segments.TrailDetailRules
import io.github.solcott.activitytracker.appview.segments.UriLocks
import io.github.solcott.activitytracker.appview.segments.recordStewardDomain
import io.github.solcott.activitytracker.appview.segments.refreshBoardEfforts
import io.github.solcott.activitytracker.atproto.hashedRkey
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityDetailsRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityInviteRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityStreamsRecord
import io.github.solcott.activitytracker.lexicon.app.AthleteSpace
import io.github.solcott.activitytracker.lexicon.app.BlockRecord
import io.github.solcott.activitytracker.lexicon.app.CommentHideRecord
import io.github.solcott.activitytracker.lexicon.app.CommentRecord
import io.github.solcott.activitytracker.lexicon.app.FollowApprovalRecord
import io.github.solcott.activitytracker.lexicon.app.FollowPolicy
import io.github.solcott.activitytracker.lexicon.app.FollowRecord
import io.github.solcott.activitytracker.lexicon.app.LikeRecord
import io.github.solcott.activitytracker.lexicon.app.MentionPolicy
import io.github.solcott.activitytracker.lexicon.app.MuteRecord
import io.github.solcott.activitytracker.lexicon.app.PrivateDetailsRecord
import io.github.solcott.activitytracker.lexicon.app.ProfileRecord
import io.github.solcott.activitytracker.lexicon.app.RKEY
import io.github.solcott.activitytracker.lexicon.app.ReplyRef
import io.github.solcott.activitytracker.lexicon.app.RepostRecord
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.known
import io.github.solcott.activitytracker.lexicon.app.publishedText
import io.github.solcott.activitytracker.lexicon.app.rkey
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Instant
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.jetbrains.exposed.v1.core.Column
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.like
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insertIgnore
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.update
import org.jetbrains.exposed.v1.jdbc.upsert
import org.slf4j.LoggerFactory

/**
 * Applies repo commits, and writes synced from athletes' tier and interactions spaces, to the index. Every write is an upsert/delete keyed
 * by AT-URI, so replaying events (e.g. after rewinding the Jetstream cursor) is safe. Records that fail to decode are dropped: repos are
 * untrusted input.
 *
 * Activities and their zones come from the repo (public) or a tier space, each an origin ([Placement]). Mid-move one URI can be held by two
 * origins: the narrower tier's copy is the indexed row, the other waits in [RecordShadows], and a delete removes only its own origin's
 * copy, promoting a shadow left behind. An activity's streams and details are split by tier, so each origin's copy is a row of its own.
 * Likes come from the repo (on public activities) or the giver's interactions space, and are never moved, so they need no shadows: a like's
 * row just records its origin, and only that origin's delete removes it.
 */
@Suppress(
    "TooManyFunctions",
    "LongParameterList",
    "LargeClass",
) // Each kind of change it applies, and the transactions they share; its config.
class Indexer(
    private val db: Database,
    private val handles: HandleLookup,
    private val clock: Clock = Clock.System,
    /** The segment importer's account (`SEGMENT_IMPORTER_DID`), whose new segments aren't limited per day and start active. */
    private val segmentImporter: Did? = null,
    /** Who may propose segment names (segments/segment-names). */
    private val segmentNames: SegmentNameRules = SegmentNameRules(),
    /** Who may suggest trail details (segments/trail-detail-suggestions). */
    private val trailDetails: TrailDetailRules = TrailDetailRules(),
    /** Whether terrain tiles are configured (segments/segment-elevation): new and re-lined segments are then queued to be sampled. */
    terrain: Boolean = false,
    /** How many distinct athletes make a proposed segment active: what unpinning a status promotes by (segments/segment-pins). */
    segmentActiveAthletes: Int = SegmentMatcher.DEFAULT_ACTIVE_ATHLETES,
    /**
     * Told of each `#identity` event, so caches of identities forget the account, and of each account seen for the first time, so the
     * handle sweep checks it next (identity/outbound-requests).
     */
    val identityChanges: IdentityChanges = IdentityChanges(),
    /**
     * When the PLC directory's pause after a 429 ends (`PlcPacing`), if one is on: a handle check it made unreachable is due then, not an
     * hour on, so a short pause doesn't leave new accounts showing `handle.invalid` for the hour.
     */
    private val plcPausedUntil: () -> Instant? = { null },
    /** Which club handles are a domain of the club's own (clubs/trail-stewards): a steward's stewardship lapses while its handle isn't. */
    private val clubDomains: ClubDomains = ClubDomains.ANY,
    /**
     * Whether a shared record naming a client is another app's (`AppViewConfig.isForeignClient`; feed/formy-adoption): only another app's
     * delete at an rkey holding the athlete's activity is followed. By default every named client is another app's.
     */
    private val formyForeignClient: (String?) -> Boolean = { it != null },
    /**
     * Each record checked against its lexicon before it's indexed (data/record-validation); an invalid one is dropped as a delete. `main`
     * passes the configured one (`APPVIEW_INVALID_RECORDS`); none, the default, checks nothing, for tests whose hand-built records are
     * about something else.
     */
    private val validation: RecordValidation? = null,
) {
    private val log = LoggerFactory.getLogger(Indexer::class.java)

    /**
     * Told of each `org.atgrp.declaration` (clubs/club-records): set once at startup, after the space syncer it hands clubs to exists. A
     * declaration is never stored, so a club never becomes an athlete (`actors`).
     */
    @Volatile var clubSightings: ClubSightings = ClubSightings.None

    /** Bluesky blocks, from Jetstream here and from athletes' repos through `BskyBlockBackfill`. */
    val bskyBlocks = BskyBlockIndex(db, clock)
    val bskyProfiles = BskyProfileIndex(db, clock)
    private val outsideVerifications = OutsideVerificationIndex(db, clock)
    private val aiPreferences = AiPreferenceIndex(db, clock)
    private val vouches = VouchIndex(db, clock)

    /** The segment matcher's queue, which indexing fills in the transaction of each change that calls for a match. */
    val segmentJobs = SegmentJobs(terrain)

    /**
     * Locks by AT-URI (striped), held around each transaction that writes or deletes a record: Jetstream and the space syncer can index two
     * copies of one URI at once (a move between the repo and a space), and each decides from the other's row, so they mustn't overlap.
     */
    private val uriLocks = Array(URI_LOCK_STRIPES) { Mutex() }

    /**
     * Tests only: runs just before a write or delete of a URI waits for its lock, so a test can make something happen in that window (a
     * reindex registering its watch while a live commit waits). Null in production.
     */
    internal var beforeUriLock: (suspend (AtUri) -> Unit)? = null

    private suspend fun <T> lockedOn(uri: AtUri, block: suspend () -> T): T {
        beforeUriLock?.invoke(uri)
        return uriLocks[uri.value.hashCode().mod(URI_LOCK_STRIPES)].withLock { block() }
    }

    /** The same locks for several URIs, each stripe taken once and in order, so two holders never wait on each other. */
    private val pinLocks =
        object : UriLocks {
            override suspend fun <T> on(uris: Collection<String>, block: suspend () -> T): T {
                val stripes = uris.map { it.hashCode().mod(URI_LOCK_STRIPES) }.distinct().sorted()
                suspend fun from(i: Int): T = if (i == stripes.size) block() else uriLocks[stripes[i]].withLock { from(i + 1) }
                return from(0)
            }
        }

    /**
     * The same locks, for work outside indexing that rewrites what indexing a record does (the path-repath one-off,
     * segments/segment-paths), so it never interleaves with a commit of the URIs it names.
     */
    internal val recordLocks: UriLocks
        get() = pinLocks

    /**
     * Operators' pins on segments (segments/segment-pins), for the admin site's operator actions: under these locks, so a pin never
     * interleaves with indexing the segments it names.
     */
    val segmentPins = SegmentPins(db, segmentJobs, pinLocks, clock, segmentImporter, segmentActiveAthletes)

    /** Accounts being reindexed (admin/repo-reindex), and for a grace period after, so Jetstream and the reindex see each other. */
    private val watches = ConcurrentHashMap<String, ReindexWatch>()

    /** Starts watching [did]'s Jetstream commits for a reindex, before its repo is fetched; replaces an earlier watch of it. */
    fun watch(did: Did): ReindexWatch = ReindexWatch(did.value).also { watches[did.value] = it }

    /** The reindex [watch] was for has ended: it keeps dropping commits its snapshot covers for [grace], then goes. */
    fun unwatch(watch: ReindexWatch, grace: Duration) {
        watch.expiresAt = (clock.now() + grace).toEpochMilliseconds()
        val now = clock.now().toEpochMilliseconds()
        watches.values.removeIf { it.expired(now) }
    }

    private fun watchOf(did: Did): ReindexWatch? {
        val watch = watches[did.value]
        if (watch != null && watch.expired(clock.now().toEpochMilliseconds())) {
            watches.remove(did.value, watch)
            return null
        }
        return watch
    }

    suspend fun handle(event: JetstreamEvent) {
        when (event) {
            is JetstreamEvent.Commit -> {
                commit(Did(event.did), event)
            }

            // identity/handle-verification: the event's handle is never trusted; the account is checked again instead, by the handle
            // sweep (identity/outbound-requests), so a burst of events never holds up indexing on lookups.
            is JetstreamEvent.Identity -> {
                val did = Did(event.did)
                markHandleDue(did)
                identityChanges.changed(did)
            }

            // `moderation/account-status`: a deleted account's data goes; a takendown, suspended or deactivated one is kept but not served
            // (`actors.status`, read by `served`) until it's active again. Other statuses change nothing.
            is JetstreamEvent.Account -> {
                val did = Did(event.did)
                val status = event.account.status.takeUnless { event.account.active }
                when {
                    status == DELETED -> deleteActor(did)
                    event.account.active || status in INACTIVE ->
                        db.tx {
                            Actors.update({ Actors.did eq did.value }) { it[Actors.status] = status }
                            refreshBoardEfforts(BoardScope.Author(did.value))
                        }
                }
            }
        }
    }

    private suspend fun commit(author: Did, commit: JetstreamEvent.Commit) {
        if (commit.collection !in Nsid.indexedCollections) return
        val uri = AtUri.of(author, commit.collection, commit.rkey)
        val record = commit.record
        val cid = commit.cid
        // While the account is reindexed, a commit its snapshot already covers is dropped, and a newer one keeps the snapshot off its URI.
        // The watch is looked up when the guard runs, under the URI lock, so one registered while this commit waited is still seen.
        val guard = { watchOf(author)?.liveCommit(uri.value, commit.rev) ?: true }
        when {
            commit.operation == "delete" -> repoDelete(commit.collection, uri, guard)
            record == null || cid == null -> Unit
            // An invalid create has nothing indexed to drop; an invalid update drops the version before it, as a delete would.
            refuses(commit.collection, uri, record) -> if (commit.operation != CREATE) repoDelete(commit.collection, uri, guard)
            else -> repoWrite(author, commit.collection, uri, cid, record, guard)
        }
    }

    /**
     * Whether [record] breaks its lexicon and so isn't indexed (data/record-validation). A Bluesky profile never is refused, only counted:
     * the one thing read from it is its signed-out label, leniently ([BskyProfileIndex]), and dropping the record over some other field
     * would show an athlete who opted out.
     */
    private fun refuses(collection: String, uri: AtUri, record: JsonObject): Boolean =
        validation?.admits(collection, uri.value, record) == false && collection != Nsid.BSKY_ACTOR_PROFILE

    /**
     * Puts a record of a [KEPT_BEFORE_ACTOR] collection, read before [ensureActor] and kept only for some authors: Bluesky blocks, trusted
     * verifiers' verifications, known actors' AI preferences and organizations' vouches. Returns whether it was kept.
     */
    private suspend fun putKeptBeforeActor(collection: String, author: Did, uri: AtUri, record: JsonObject): Boolean =
        when (collection) {
            Nsid.BSKY_GRAPH_BLOCK -> bskyBlocks.put(author, uri, record)
            Nsid.BSKY_GRAPH_VERIFICATION -> outsideVerifications.put(author, uri, record)
            Nsid.AI_PREFERENCE -> aiPreferences.put(author, uri, record)
            Nsid.ACTOR_VOUCH -> vouches.put(author, uri, record)
            else -> false
        }

    /** A record from [author]'s repo, from Jetstream or a reindex, written only if [guard] (checked under the URI lock) allows it. */
    @Suppress("LongParameterList") // The record, and the check that may hold it back.
    private suspend fun repoWrite(
        author: Did,
        collection: String,
        uri: AtUri,
        cid: String,
        record: JsonObject,
        guard: (() -> Boolean)?,
        placement: Placement = Placement.REPO,
    ): RepoWriteResult =
        if (collection == Nsid.ATGRP_DECLARATION) {
            if (guard?.invoke() == false) RepoWriteResult.HELD
            else {
                if (uri.rkey == DECLARATION_RKEY) clubSightings.sighted(author)
                RepoWriteResult.WRITTEN
            }
        } else if (collection == Nsid.FORMY_ACTIVITY) {
            // Before ensureActor: every account on the network may write these, and only athletes with a profile here are indexed.
            lockedOn(uri) {
                if (guard?.invoke() == false) return@lockedOn RepoWriteResult.HELD
                db.tx { upsertFormyActivity(record, author, uri, cid, clock.now().toEpochMilliseconds()) }
                RepoWriteResult.WRITTEN
            }
        } else if (collection in KEPT_BEFORE_ACTOR) {
            // Before ensureActor: every account on the network may write these, and only some are kept (each index says whose).
            lockedOn(uri) {
                when {
                    guard?.invoke() == false -> RepoWriteResult.HELD
                    putKeptBeforeActor(collection, author, uri, record) -> RepoWriteResult.WRITTEN
                    else -> RepoWriteResult.INVALID
                }
            }
        } else if (collection == Nsid.BSKY_ACTOR_PROFILE) {
            // Before ensureActor: every Bluesky account writes one, and only athletes' self-labels are read.
            lockedOn(uri) {
                when {
                    guard?.invoke() == false -> RepoWriteResult.HELD
                    uri.rkey != BskyProfileIndex.RKEY -> RepoWriteResult.INVALID
                    else -> {
                        bskyProfiles.put(author, record)
                        RepoWriteResult.WRITTEN
                    }
                }
            }
        } else {
            index(author, collection, uri, cid, record, placement, guard = guard)
        }

    /** A delete from the repo, applied only if [guard] (checked under the URI lock) allows it. Returns whether it was. */
    private suspend fun repoDelete(collection: String, uri: AtUri, guard: (() -> Boolean)?): Boolean =
        lockedOn(uri) {
            if (guard?.invoke() == false) return@lockedOn false
            // A club whose meta stops being public drops its declaration; its spaces' sync decides what's left.
            if (collection == Nsid.ATGRP_DECLARATION) return@lockedOn true
            if (collection == Nsid.BSKY_ACTOR_PROFILE) {
                if (uri.rkey == BskyProfileIndex.RKEY) bskyProfiles.clear(Did(uri.authority))
                return@lockedOn true
            }
            db.tx { delete(collection, uri, Placement.REPO) }
            true
        }

    /**
     * A record of [author]'s repo snapshot (admin/repo-reindex), indexed as Jetstream would index it unless a newer live commit for it
     * arrived while [watch] was on.
     */
    @Suppress("LongParameterList") // The record, and the reindex's watch.
    suspend fun reindexWrite(
        author: Did,
        collection: String,
        rkey: String,
        cid: String,
        record: JsonObject,
        watch: ReindexWatch,
    ): RepoWriteResult {
        val uri = AtUri.of(author, collection, rkey)
        val guard = { watch.snapshotWrite(uri.value) }
        return when {
            collection !in Nsid.indexedCollections -> RepoWriteResult.INVALID
            refuses(collection, uri, record) -> {
                // Whatever an earlier, valid version left goes, as when the record is updated live.
                repoDelete(collection, uri, guard)
                RepoWriteResult.INVALID
            }
            else -> repoWrite(author, collection, uri, cid, record, guard, Placement.SNAPSHOT)
        }
    }

    /**
     * Checks again a record the index already holds at the snapshot's CID, which a reindex doesn't write (data/record-validation): one its
     * lexicon now refuses is counted and, when the validation skips invalid records, removed as from the repo unless a newer live commit
     * wrote it. True when it was removed.
     */
    suspend fun reindexCheck(author: Did, collection: String, rkey: String, record: JsonObject, watch: ReindexWatch): Boolean {
        val uri = AtUri.of(author, collection, rkey)
        val refused = collection in Nsid.indexedCollections && refuses(collection, uri, record)
        return refused && repoDelete(collection, uri) { watch.snapshotWrite(uri.value) }
    }

    /** A record [author]'s repo snapshot no longer holds, deleted as from the repo unless a newer live commit wrote it. */
    suspend fun reindexDelete(author: Did, collection: String, rkey: String, watch: ReindexWatch): Boolean {
        val uri = AtUri.of(author, collection, rkey)
        return repoDelete(collection, uri) { watch.snapshotWrite(uri.value) }
    }

    /**
     * Everything indexed from [author]'s repo, by collection: rkey → the CID it was indexed at, or null where the index keeps none
     * (admin/repo-reindex compares a snapshot with it).
     */
    suspend fun repoHoldings(author: Did): Map<String, Map<String, String?>> = db.tx {
        Nsid.indexedCollections.associateWith { repoHoldings(author, it) }
    }

    /** Whether [author] has an `actors` row. */
    suspend fun knows(author: Did): Boolean = actorExists(author)

    /**
     * A put of [collection]/[rkey] in [space]'s authority repo. Only [spaceCollections] for the space's key are indexed. [whileSynced] (the
     * syncer's writes) indexes it only while the space is still synced, checked in the same transaction: an account deleted meanwhile
     * ([deleteActor]) drops the space first, so a sync still running can't bring its records back.
     */
    @Suppress("LongParameterList") // The record, where it's from, and whether its space must still be synced.
    suspend fun spaceWrite(
        space: SpaceUri,
        collection: String,
        rkey: String,
        cid: String,
        record: JsonObject,
        whileSynced: Boolean = false,
    ) {
        if (collection !in spaceCollections(space.skey)) return
        val uri = AtUri.of(space.authority, collection, rkey)
        if (validation?.admits(collection, uri.value, record) == false) return spaceDelete(space, collection, rkey)
        index(space.authority, collection, uri, cid, record, Placement.of(space), syncedSpace = space.takeIf { whileSynced })
    }

    /** A delete of [collection]/[rkey] in [space]'s authority repo. */
    suspend fun spaceDelete(space: SpaceUri, collection: String, rkey: String) {
        if (collection !in spaceCollections(space.skey)) return
        val uri = AtUri.of(space.authority, collection, rkey)
        lockedOn(uri) { db.tx { delete(collection, uri, Placement.of(space)) } }
    }

    /**
     * A comment or like [writer] put in their copy of [space], a club's discussion space (clubs/club-discussions), indexed with the space
     * as its origin while the space is still synced. A comment must name a `club.thread`, a like a thread or a comment; anything else, and
     * any other collection, isn't indexed (an earlier version from the space is dropped, so an edit can't keep it).
     */
    @Suppress("LongParameterList") // The record, and where it's from.
    suspend fun discussionWrite(space: SpaceUri, writer: Did, collection: String, rkey: String, cid: String, record: JsonObject) {
        if (collection != Nsid.FEED_COMMENT && collection != Nsid.FEED_LIKE) return
        val subject = runCatching { record["subject"]?.jsonObject?.get("uri")?.jsonPrimitive?.content?.let(::AtUri) }.getOrNull()
        val allowed = if (collection == Nsid.FEED_COMMENT) DISCUSSION_COMMENT_SUBJECTS else DISCUSSION_LIKE_SUBJECTS
        if (subject?.collection !in allowed || validation?.admits(collection, AtUri.of(writer, collection, rkey).value, record) == false) {
            discussionDelete(space, writer, collection, rkey)
            return
        }
        index(writer, collection, AtUri.of(writer, collection, rkey), cid, record, Placement.of(space), syncedSpace = space)
    }

    /** A delete of [writer]'s comment or like [rkey] in their copy of [space], a club's discussion space: only that origin's row goes. */
    suspend fun discussionDelete(space: SpaceUri, writer: Did, collection: String, rkey: String) {
        if (collection != Nsid.FEED_COMMENT && collection != Nsid.FEED_LIKE) return
        val uri = AtUri.of(writer, collection, rkey)
        lockedOn(uri) { db.tx { deleteRecord(collection, uri, Placement.of(space)) } }
    }

    /**
     * Everything indexed from [space], after it was deleted: each record [spaceRkeys] lists for its collections deleted as from the space,
     * then whatever no record names any more (its copies waiting in [RecordShadows], rows held by its origin, and what `self`'s tracks and
     * invites derived).
     */
    suspend fun dropSpace(space: SpaceUri) = db.tx { rederivingHighlights { deferringGoalMarks(clock) { dropSpaceRows(space) } } }

    private fun JdbcTransaction.dropSpaceRows(space: SpaceUri) {
        val placement = Placement.of(space)
        for (collection in spaceCollections(space.skey)) {
            spaceRkeys(space, collection).forEach { delete(collection, AtUri.of(space.authority, collection, it), placement) }
        }
        RecordShadows.deleteWhere { origin eq placement.origin }
        for (held in HELD_ROWS) held.origin?.let { column -> held.delete(this, column eq placement.origin) }
        if (space.skey == AthleteSpace.SELF) {
            dropSegmentTracks(space.authority)
            dropInvitesOf(space.authority)
        }
        // Held goals and activities went with the space's origin above, past the deletes' own (deferred) rederives.
        rederiveGoalMarks(space.authority.value, clock)
        touchHighlightsOf(space.authority.value)
    }

    @Suppress("LongParameterList") // The record, where it's from, and what may hold it back.
    private suspend fun index(
        author: Did,
        collection: String,
        uri: AtUri,
        cid: String,
        record: JsonObject,
        placement: Placement,
        syncedSpace: SpaceUri? = null,
        guard: (() -> Boolean)? = null,
    ): RepoWriteResult {
        return indexOrSkip(log, { "$collection record $uri" }) {
            // Checked before the transaction: the rkey is a SHA-256, which suspends.
            if (collection == Nsid.FEED_COMMENT_HIDE) requireHideKey(uri, record)
            var firstSight = false
            val result =
                lockedOn(uri) {
                    if (guard?.invoke() == false) return@lockedOn RepoWriteResult.HELD
                    firstSight = db.tx { write(author, collection, uri, cid, record, placement, syncedSpace) }
                    RepoWriteResult.WRITTEN
                }
            // identity/handle-verification: a new account's row was written with no handle check, due now; the handle sweep checks
            // it ahead of the rest of what's due (identity/outbound-requests), so indexing never waits on lookups. Told after the
            // commit, so the sweep finds the row.
            if (firstSight) identityChanges.handleDue(author)
            result
        } ?: RepoWriteResult.INVALID
    }

    /**
     * [index]'s transaction: the record, and [author]'s `actors` row if it's new. Returns whether that row was inserted (the account's
     * first sight), and writes nothing when [syncedSpace] is no longer synced.
     */
    @Suppress("LongParameterList") // The record, and where it's from.
    private fun JdbcTransaction.write(
        author: Did,
        collection: String,
        uri: AtUri,
        cid: String,
        record: JsonObject,
        placement: Placement,
        syncedSpace: SpaceUri?,
    ): Boolean {
        // Locks the space's sync row until this commits, so deleteActor (which drops it first) waits for this write or skips it.
        if (syncedSpace != null && !lockSyncedSpace(syncedSpace)) return false
        val now = clock.now().toEpochMilliseconds()
        val firstSight = ensureActor(author, now)
        // Segment tracks and the setting come only from `self` (spaceCollections), so they have no placement to keep.
        if (collection in SEGMENT_COLLECTIONS) {
            upsertSegments(collection, record, author, uri, segmentJobs, now)
        } else {
            val activity = effortActivity(collection, uri)
            val before = activity?.let { matchInputs(it) }
            val statDays = if (collection == Nsid.FEED_ACTIVITY) statDaysOf(uri.value) else null
            deferringGoalMarks(clock) {
                indexingTextMentions(uri, record, now) {
                    pairingOwnActivity(collection, author, uri) {
                        judgingHighlights(activity) { upsert(collection, author, uri, cid, record, placement) }
                    }
                }
                if (activity != null) activityChanged(activity, before, segmentJobs, now)
                if (statDays != null) recomputeStatTotals(author.value, statDays + statDaysOf(uri.value))
                // An activity or goal decides which activity a met goal marks (goals/goal-met-marks).
                if (collection in GOAL_MARK_INPUTS) rederiveGoalMarks(author.value, clock)
            }
        }
        return firstSight
    }

    @Suppress("LongParameterList", "LongMethod", "CyclomaticComplexMethod") // The record, and where it's from; a branch per collection.
    private fun JdbcTransaction.upsert(
        collection: String,
        author: Did,
        uri: AtUri,
        cid: String,
        json: JsonObject,
        placement: Placement,
    ) {
        val now = clock.now().toEpochMilliseconds()
        when (collection) {
            Nsid.FEED_ACTIVITY,
            Nsid.FEED_ACTIVITY_ZONES,
            Nsid.FEED_POST,
            Nsid.GEAR_ITEM,
            Nsid.GOAL_GOAL -> {
                upsertPlaced(collection, author, uri, cid, json, placement, now)
            }

            // Each tier's copy is a row of its own: where it's stored is who may see it, and a `visibility` it carries is ignored.
            Nsid.FEED_ACTIVITY_STREAMS -> {
                upsertStreams(
                    AtJson.decodeFromJsonElement(ActivityStreamsRecord.serializer(), json),
                    author,
                    uri,
                    cid,
                    json,
                    placement,
                    now,
                )
            }

            Nsid.FEED_ACTIVITY_DETAILS -> {
                upsertDetails(
                    decodeKeepingReadablePictures(ActivityDetailsRecord.serializer(), json),
                    author,
                    uri,
                    cid,
                    placement,
                    now,
                )
            }

            Nsid.FEED_LIKE -> {
                val record = AtJson.decodeFromJsonElement(LikeRecord.serializer(), json)
                require(record.subject.uri.authority != author.value) { "like on own activity" }
                Likes.upsert {
                    it[Likes.uri] = uri.value
                    it[authorDid] = author.value
                    it[subjectUri] = record.subject.uri.value
                    it[subjectCid] = record.subject.cid.value
                    it[createdAt] = record.createdAt.toEpochMilliseconds()
                    it[indexedAt] = now
                    it[origin] = placement.origin
                }
                indexLikeForInbox(uri, author, record.subject.uri, record.createdAt.toEpochMilliseconds(), now)
            }

            Nsid.FEED_REPOST -> upsertRepost(AtJson.decodeFromJsonElement(RepostRecord.serializer(), json), author, uri, placement, now)

            Nsid.FEED_COMMENT -> {
                upsertComment(AtJson.decodeFromJsonElement(CommentRecord.serializer(), json), author, uri, cid, placement, now)
            }

            Nsid.FEED_COMMENT_HIDE -> {
                upsertHide(AtJson.decodeFromJsonElement(CommentHideRecord.serializer(), json), author, uri, placement, now)
            }

            Nsid.GRAPH_FOLLOW -> {
                val record = AtJson.decodeFromJsonElement(FollowRecord.serializer(), json)
                putEdge(Follows, uri, author, record.subject, record.createdAt.toEpochMilliseconds(), now)
                indexFollowForInbox(author, record.subject, record.createdAt.toEpochMilliseconds(), now)
                regroupRecent(author, record.subject, segmentJobs, now)
            }

            Nsid.GRAPH_FOLLOW_APPROVAL -> {
                val record = AtJson.decodeFromJsonElement(FollowApprovalRecord.serializer(), json)
                upsertApproval(record, author, uri, placement, now)
                regroupRecent(author, record.subject, segmentJobs, now)
            }

            in BLOCKS_AND_MUTES -> upsertBlockOrMute(collection, json, author, uri, placement, now)

            // Public: from the repo only (spaceCollections never lists it).
            Nsid.FEED_SEGMENT -> {
                if (placement.origin == Origins.REPO) upsertSegment(json, author, uri, cid, segmentJobs, now, segmentImporter)
            }

            // Public: from the repo only (spaceCollections never lists them). A dive site not yet moved is a site of kind dive.
            Nsid.FEED_SITE,
            Nsid.FEED_DIVE_SITE -> {
                if (placement.origin == Origins.REPO) upsertSite(json, author, uri, cid, segmentJobs, now, segmentImporter)
            }

            // Public: from the repo only (climbing/route-records); a copy in a space is ignored.
            Nsid.FEED_ROUTE -> {
                if (placement.origin == Origins.REPO) upsertRoute(json, author, uri, cid, now, segmentImporter)
            }

            // Public, and only the segment importer's: from its repo only (segments/segment-paths).
            Nsid.FEED_PATH -> {
                if (placement.origin == Origins.REPO) upsertPath(json, author, uri, cid, segmentJobs, now, segmentImporter)
            }

            // Public, so from the repo only; a copy in a space is ignored.
            Nsid.FEED_SEGMENT_NAME_PROPOSAL -> {
                if (placement.origin == Origins.REPO) upsertNameProposal(json, author, uri, cid, segmentNames, now)
            }

            // Public, so from the repo only; a copy in a space is ignored (segments/trail-detail-suggestions).
            Nsid.FEED_TRAIL_DETAIL_SUGGESTION -> {
                if (placement.origin == Origins.REPO) upsertTrailSuggestion(json, author, uri, cid, trailDetails, segmentImporter, now)
            }

            // Private, so from the interactions space only (spaceCollections); the firehose never delivers it (indexedCollections).
            Nsid.FEED_TRAIL_DETAIL_VOTE -> {
                if (placement.origin != Origins.REPO) upsertTrailVote(json, author, uri, now)
            }

            // Public, so from the repo only; a copy in a space is ignored (segments/trail-reports).
            Nsid.FEED_TRAIL_REPORT -> {
                if (placement.origin == Origins.REPO) upsertTrailReport(json, author, uri, cid, now)
            }
            Nsid.FEED_SITE_REPORT -> {
                if (placement.origin == Origins.REPO) upsertSiteReport(json, author, uri, cid, now)
            }

            // Private, so from the self space only (spaceCollections); the firehose never delivers it (indexedCollections).
            // From self only (spaceCollections).
            Nsid.GOAL_PAUSE_NOTE -> upsertPauseNote(author, uri, json, placement, now)
            // From self only (spaceCollections): whether the athlete chose to be shown on a race's results (segments/race-boards).
            Nsid.FEED_RACE_RESULTS_OPT_IN -> {
                if (placement.origin != Origins.REPO) upsertRaceOptIn(author, uri, json, placement, now)
            }

            // From tier spaces only (spaceCollections), and only its FTP entries (goals/goal-marks); a repo copy is ignored.
            Nsid.ACTOR_PRIVATE_DETAILS -> {
                if (placement.origin != Origins.REPO && uri.rkey == PrivateDetailsRecord.RKEY) {
                    val details = AtJson.decodeFromJsonElement(PrivateDetailsRecord.serializer(), json).details
                    replaceFtp(author, placement, ProfileDetailRules.sanitize(details)?.training)
                }
            }

            Nsid.FEED_ACTIVITY_INVITE -> {
                if (placement.origin != Origins.REPO)
                    upsertInvite(AtJson.decodeFromJsonElement(ActivityInviteRecord.serializer(), json), author, uri, now)
            }

            // Private, so from the interactions space only (spaceCollections); the firehose never delivers it (indexedCollections).
            Nsid.FEED_SEGMENT_NAME_VOTE -> {
                if (placement.origin != Origins.REPO) upsertNameVote(json, author, uri, now)
            }

            Nsid.ACTOR_PROFILE -> {
                if (uri.rkey == ProfileRecord.RKEY) {
                    writeProfile(author, AtJson.decodeFromJsonElement(ProfileRecord.serializer(), json), now)
                }
            }

            // Public, so from the repo only (clubs/organization-accounts).
            Nsid.ACTOR_ORGANIZATION -> {
                if (placement.origin == Origins.REPO && uri.rkey == ORGANIZATION_RKEY) upsertOrganization(author, json, now)
            }
        }
    }

    /** [change]s [activity], or one of its records, then judges again the highlights it is compared in (feed/activity-highlights). */
    private fun JdbcTransaction.judgingHighlights(activity: String?, change: () -> Unit) =
        if (activity == null) change() else rederivingHighlights({ touchActivity(activity) }, change)

    /** After the row for [uri] was deleted: the narrowest copy another origin still holds becomes the row. */
    private fun JdbcTransaction.promoteShadow(collection: String, uri: AtUri) {
        val next = takeShadow(uri) ?: return
        val origin = next[RecordShadows.origin]
        try {
            val record = AtJson.parseToJsonElement(next[RecordShadows.record]).jsonObject
            // The mentions another copy already had keep their place in an Inbox; one only this copy has is new now.
            indexingTextMentions(uri, record, clock.now().toEpochMilliseconds(), held = true) {
                upsert(collection, Did(uri.authority), uri, next[RecordShadows.cid], record, Placement.of(origin))
            }
        } catch (e: IllegalArgumentException) {
            log.debug("Dropping unpromotable {} copy of {}: {}", origin, uri, e.message)
        }
    }

    /**
     * A delete from [placement]'s origin: only its own copy goes, and a copy another origin still holds takes over the row. An activity's
     * efforts follow it ([activityChanged]).
     */
    private fun JdbcTransaction.delete(collection: String, uri: AtUri, placement: Placement) {
        if (collection in SEGMENT_COLLECTIONS) return deleteSegments(collection, uri)
        deferringGoalMarks(clock) { deleteCounted(collection, uri, placement) }
    }

    /** [delete] of a record that isn't a segment, its efforts' and its goal marks' rederives deferred to the end. */
    private fun JdbcTransaction.deleteCounted(collection: String, uri: AtUri, placement: Placement) {
        val activity = effortActivity(collection, uri)
        val before = activity?.let { matchInputs(it) }
        val statDays = if (collection == Nsid.FEED_ACTIVITY) statDaysOf(uri.value) else null
        pairingOwnActivity(collection, Did(uri.authority), uri) { judgingHighlights(activity) { deleteRecord(collection, uri, placement) } }
        dropTextMentions(collection, uri)
        if (activity != null) activityChanged(activity, before, segmentJobs, clock.now().toEpochMilliseconds())
        // A promoted shadow may sit on another day; a combined activity's members count again once it's gone.
        if (statDays != null) recomputeStatTotals(uri.authority, statDays + statDaysOf(uri.value))
        if (collection in GOAL_MARK_INPUTS) rederiveGoalMarks(uri.authority, clock)
    }

    @Suppress("LongMethod", "CyclomaticComplexMethod") // A branch per indexed collection.
    private fun JdbcTransaction.deleteRecord(collection: String, uri: AtUri, placement: Placement) {
        val held = HELD_ROWS.firstOrNull { it.collection == collection }
        if (held != null) {
            val record = requireNotNull(held.uri)
            val origin = held.origin
            held.delete(this, (record eq uri.value) and (if (origin == null) Op.TRUE else origin eq placement.origin))
            return
        }
        when (collection) {
            Nsid.FEED_ACTIVITY,
            Nsid.FEED_ACTIVITY_ZONES,
            Nsid.FEED_POST,
            Nsid.GEAR_ITEM,
            Nsid.GOAL_GOAL -> {
                RecordShadows.deleteWhere { (RecordShadows.uri eq uri.value) and (origin eq placement.origin) }
                if (heldCopy(collection, uri)?.origin != placement.origin) return
                when (collection) {
                    Nsid.FEED_ACTIVITY -> {
                        Activities.deleteWhere { (Activities.uri eq uri.value) and (Activities.origin eq placement.origin) }
                        ActivityMediaBlobs.deleteWhere { activityUri eq uri.value }
                        ActivityMembers.deleteWhere { combinedUri eq uri.value }
                        dropListing(ActivityGear, uri, ListedTierRow.RECORD, origin = null)
                        dropListing(ActivityBestEfforts, uri, ListedTierRow.RECORD, origin = null)
                        dropListing(RouteTicks, uri, ListedTierRow.RECORD, origin = null)
                    }
                    Nsid.GEAR_ITEM -> deleteHeldGear(uri)
                    Nsid.GOAL_GOAL -> deleteHeldGoal(uri)
                    Nsid.FEED_POST -> Posts.deleteWhere { (Posts.uri eq uri.value) and (Posts.origin eq placement.origin) }
                    else -> ActivityZones.deleteWhere { ActivityZones.uri eq uri.value }
                }
                promoteShadow(collection, uri)
                if (collection == Nsid.FEED_ACTIVITY) ownActivityGone(Did(uri.authority), uri)
                if (collection == Nsid.FEED_POST) dropQuoteChain(uri)
            }

            Nsid.FEED_ACTIVITY_STREAMS -> {
                val dropped = streamBlobs { (ActivityStreams.uri eq uri.value) and (ActivityStreams.origin eq placement.origin) }
                ActivityStreams.deleteWhere { (ActivityStreams.uri eq uri.value) and (origin eq placement.origin) }
                dropOrphanedStreamData(dropped)
            }

            Nsid.FEED_ACTIVITY_DETAILS -> {
                ActivityDetails.deleteWhere { (ActivityDetails.uri eq uri.value) and (origin eq placement.origin) }
                val activity = AtUri.of(Did(uri.authority), Nsid.FEED_ACTIVITY, requireNotNull(uri.rkey))
                dropListing(ActivityGear, activity, ListedTierRow.DETAILS, placement.origin)
                deleteDetailsBestEfforts(activity, placement.origin)
                deleteDetailsTicks(activity, placement.origin)
            }

            in BLOCKS_AND_MUTES -> deleteBlockOrMute(collection, uri, placement)

            Nsid.ACTOR_PRIVATE_DETAILS -> {
                if (placement.origin != Origins.REPO && uri.rkey == PrivateDetailsRecord.RKEY)
                    deleteFtp(Did(uri.authority), placement.origin)
            }

            Nsid.FEED_SEGMENT -> {
                if (placement.origin == Origins.REPO) deleteSegment(uri, segmentJobs, clock.now().toEpochMilliseconds(), segmentImporter)
            }

            Nsid.FEED_SEGMENT_NAME_PROPOSAL -> {
                if (placement.origin == Origins.REPO) deleteNameProposals(listOf(uri.value))
            }

            Nsid.FEED_TRAIL_DETAIL_SUGGESTION -> {
                if (placement.origin == Origins.REPO) deleteTrailSuggestions(listOf(uri.value))
            }

            Nsid.FEED_TRAIL_DETAIL_VOTE -> {
                if (placement.origin != Origins.REPO) deleteTrailVote(uri)
            }

            Nsid.FEED_TRAIL_REPORT -> {
                if (placement.origin == Origins.REPO) deleteReports(ReportTables.TRAIL, listOf(uri.value))
            }
            Nsid.FEED_SITE_REPORT -> {
                if (placement.origin == Origins.REPO) deleteReports(ReportTables.SITE, listOf(uri.value))
            }

            Nsid.FORMY_ACTIVITY -> {
                if (placement.origin == Origins.REPO) {
                    deleteFormyActivity(uri, FormyDelete(clock.now().toEpochMilliseconds(), formyForeignClient))
                }
            }

            Nsid.FEED_PATH -> {
                if (placement.origin == Origins.REPO) deletePath(uri)
            }

            Nsid.FEED_ROUTE -> {
                if (placement.origin == Origins.REPO) deleteRoute(uri, segmentImporter)
            }

            Nsid.FEED_SITE,
            Nsid.FEED_DIVE_SITE -> {
                if (placement.origin == Origins.REPO) deleteSite(uri, segmentJobs, clock.now().toEpochMilliseconds(), segmentImporter)
            }

            Nsid.FEED_SEGMENT_NAME_VOTE -> {
                if (placement.origin != Origins.REPO) deleteNameVote(uri)
            }

            Nsid.FEED_ACTIVITY_INVITE -> {
                if (placement.origin != Origins.REPO) deleteInvite(uri)
            }

            Nsid.ACTOR_PROFILE -> {
                if (uri.rkey == ProfileRecord.RKEY) {
                    writeProfile(Did(uri.authority), null, clock.now().toEpochMilliseconds())
                    profileDeleted(Did(uri.authority))
                }
            }

            Nsid.ACTOR_ORGANIZATION -> {
                if (placement.origin == Origins.REPO && uri.rkey == ORGANIZATION_RKEY) deleteOrganization(Did(uri.authority))
            }

            // Public, so from the repo only (clubs/delegated-verification).
            Nsid.ACTOR_VOUCH -> {
                if (placement.origin == Origins.REPO) deleteVouch(uri)
            }
        }
    }

    /**
     * Checks a known account's handle both ways and stores the result (identity/handle-verification): the verified handle or
     * `handle.invalid`, and the next check a day on; when the lookups can't be reached, the stored handle stays and the next check is
     * sooner. An account with no `actors` row is left alone. Called by `HandleSweep` (which an `#identity` event, or the account's first
     * indexed record, makes the account due for) and by the admin site's account page (admin/account-tools). Returns the check it stored,
     * or null when there's no `actors` row.
     */
    suspend fun recheckHandle(did: Did): HandleCheck? {
        if (!actorExists(did)) return null
        val check = handles.check(did)
        val now = clock.now()
        db.tx {
            Actors.update({ Actors.did eq did.value }) {
                handleOf(check)?.let { handle -> it[Actors.handle] = handle }
                it[handleCheckDueAt] = nextCheck(check, now)
            }
            // An organization account's grant lapses with its domain, as a club's does (clubs/organization-accounts).
            recordStewardDomain(did.value, handleOf(check), clubDomains, now.toEpochMilliseconds())
        }
        return check
    }

    /**
     * [recheckHandle] for a club (identity/handle-verification): its verified handle or `handle.invalid`, the stored one kept when the
     * lookups can't be reached. Called by `HandleSweep` (which a sighting, an `#identity` event or the day passing makes the club due for)
     * and by `club.notifyClub`. Returns the check it stored, or null when there's no club row.
     */
    suspend fun recheckClubHandle(club: Did): HandleCheck? {
        if (!knowsClub(club)) return null
        val check = handles.check(club)
        val now = clock.now()
        val stored = db.tx {
            storeClubHandle(club, handleOf(check), nextCheck(check, now)).also { stored ->
                if (stored) recordStewardDomain(club.value, handleOf(check), clubDomains, now.toEpochMilliseconds())
            }
        }
        return check.takeIf { stored }
    }

    /** Whether [club] has a `clubs` row. */
    suspend fun knowsClub(club: Did): Boolean = db.tx { Clubs.select(Clubs.did).where { Clubs.did eq club.value }.any() }

    /** [nextHandleCheck], but an unreachable check made during a PLC pause is due when the pause ends. */
    private fun nextCheck(check: HandleCheck, now: Instant): Long {
        val next = nextHandleCheck(check, now)
        val pauseEnd = plcPausedUntil()?.takeIf { check == HandleCheck.Unreachable }?.toEpochMilliseconds() ?: return next
        return minOf(next, pauseEnd)
    }

    /** Makes a known account's or club's handle check due now, for the handle sweep; nothing for a DID with neither row. */
    private suspend fun markHandleDue(did: Did) {
        val now = clock.now().toEpochMilliseconds()
        db.tx {
            Actors.update({ Actors.did eq did.value }) { it[handleCheckDueAt] = now }
            markClubHandleDue(did, at = now)
        }
    }

    private suspend fun actorExists(did: Did) = db.tx { Actors.select(Actors.did).where { Actors.did eq did.value }.any() }

    /**
     * Inserts [did]'s row unless it exists, as `handle.invalid` with its handle check due now (a null `handle_check_due_at`, which the
     * handle sweep takes first): nothing is looked up here. Returns whether it inserted one.
     */
    private fun JdbcTransaction.ensureActor(did: Did, now: Long): Boolean =
        Actors.insertIgnore {
                it[Actors.did] = did.value
                it[handle] = Handle.INVALID.value
                it[handleCheckDueAt] = null
                it[indexedAt] = now
            }
            .insertedCount > 0

    private suspend fun deleteActor(did: Did) = db.tx {
        // First, so a space sync still running finds its space gone ([spaceWrite]), or this waits for its write and then deletes it too.
        SpaceSync.deleteWhere { authorityDid eq did.value }
        val streamBlobs = streamBlobs { ActivityStreams.authorDid eq did.value }
        dropTextMentionsBy(did)
        dropFollowsFromInboxes(did)
        for (rows in ACCOUNT_ROWS) rows.table.deleteWhere { rows.account eq did.value }
        dropOrphanedStreamData(streamBlobs)
        for (held in HELD_ROWS) held.delete(this, held.author eq did.value)
        // Each of these drops more than the account's own rows (ACCOUNT_ROWS_DELETED_BY).
        dropQuoteChainsBy(did)
        dropSegmentTracks(did)
        dropInvitesOfAccount(did)
        deleteSegmentNamesBy(did)
        deleteTrailDetailsBy(did)
        deleteTrailReportsBy(did)
        deleteSiteReportsBy(did)
        deleteSegmentsBy(did, segmentJobs, clock.now().toEpochMilliseconds(), segmentImporter)
        deleteSitesBy(did, segmentJobs, clock.now().toEpochMilliseconds(), segmentImporter)
        deletePathsBy(did)
        deleteRoutesBy(did, segmentImporter)
        deleteClubRowsOf(did, clock.now().toEpochMilliseconds())
        // A DID may hold LIKE's wildcards (a did:web's percent-encoded port), so the prefix is matched literally.
        val records = likeStartsWith("at://${did.value}/")
        RecordShadows.deleteWhere { uri like records }
        // Failed jobs about the account's records (dev/worker-telemetry).
        SegmentJobFailures.deleteWhere { subjectUri like records }
        Actors.deleteWhere { Actors.did eq did.value }
    }

    companion object {
        /** The repo collections [putKeptBeforeActor] indexes. */
        private val KEPT_BEFORE_ACTOR = setOf(Nsid.BSKY_GRAPH_BLOCK, Nsid.BSKY_GRAPH_VERIFICATION, Nsid.AI_PREFERENCE, Nsid.ACTOR_VOUCH)

        private const val DELETED = "deleted"

        /** A Jetstream commit that wrote a record its URI didn't hold. */
        private const val CREATE = "create"
        private const val DECLARATION_RKEY = "self"
        private const val URI_LOCK_STRIPES = 64

        /** `#account` statuses whose account is kept but not served. */
        private val INACTIVE = setOf("takendown", "suspended", "deactivated")

        private val TIER_COLLECTIONS =
            setOf(
                Nsid.FEED_ACTIVITY,
                Nsid.FEED_ACTIVITY_DETAILS,
                Nsid.FEED_ACTIVITY_STREAMS,
                Nsid.FEED_ACTIVITY_ZONES,
                Nsid.GEAR_ITEM,
                Nsid.GOAL_GOAL,
                // Only its FTP entries are kept (goals/goal-marks, replaceFtp); nothing else of the private details is stored.
                Nsid.ACTOR_PRIVATE_DETAILS,
            )

        /**
         * Tables whose rows go with their author's account ([deleteActor]) and, when they have an [HeldRows.origin], with the space they
         * came from ([dropSpace]). Those naming a [HeldRows.collection] are also deleted by URI (and origin) when their record is
         * ([deleteRecord]). A new table of this shape joins this list, so no delete path misses it.
         */
        /** The collections whose writes and deletes rederive their athlete's goal met marks (goals/goal-met-marks). */
        // Details too: a run whose Pace/Speed is narrower than it lists its best efforts there (goals/goal-marks).
        private val GOAL_MARK_INPUTS = setOf(Nsid.FEED_ACTIVITY, Nsid.FEED_ACTIVITY_DETAILS, Nsid.GOAL_GOAL)

        internal val HELD_ROWS =
            listOf(
                HeldRows(Likes, Likes.authorDid, Likes.origin, Nsid.FEED_LIKE, Likes.uri, delete = { deleteLikes(it) }),
                HeldRows(Comments, Comments.authorDid, Comments.origin, Nsid.FEED_COMMENT, Comments.uri, delete = { deleteComments(it) }),
                HeldRows(Reposts, Reposts.authorDid, Reposts.origin, Nsid.FEED_REPOST, Reposts.uri, delete = { deleteReposts(it) }),
                HeldRows(CommentHides, CommentHides.authorDid, CommentHides.origin, Nsid.FEED_COMMENT_HIDE, CommentHides.uri),
                HeldRows(Follows, Follows.authorDid, origin = null, Nsid.GRAPH_FOLLOW, Follows.uri),
                HeldRows(FollowApprovals, FollowApprovals.authorDid, origin = null, Nsid.GRAPH_FOLLOW_APPROVAL, FollowApprovals.uri),
                // Deleted by record through deleteBlockOrMute and deleteRecord's activity branches.
                HeldRows(Blocks, Blocks.authorDid, Blocks.origin),
                HeldRows(Mutes, Mutes.authorDid, Mutes.origin),
                HeldRows(ActivityGear, ActivityGear.authorDid, ActivityGear.origin),
                HeldRows(ActivityBestEfforts, ActivityBestEfforts.authorDid, ActivityBestEfforts.origin),
                // Ticks by origin (climbing/route-ticks), deleted by record through deleteRecord's activity and details branches.
                HeldRows(RouteTicks, RouteTicks.authorDid, RouteTicks.origin),
                HeldRows(AthleteFtp, AthleteFtp.authorDid, AthleteFtp.origin),
                // Placed by origin like activities, so deleted by record through deleteRecord's placed branch.
                HeldRows(Posts, Posts.authorDid, Posts.origin, delete = { deletePosts(it) }),
                // Goals are placed by origin like gear items; their pause notes come from self only (goals/goal-pauses).
                HeldRows(Goals, Goals.authorDid, Goals.origin),
                HeldRows(GoalPauseNotes, GoalPauseNotes.authorDid, GoalPauseNotes.origin, Nsid.GOAL_PAUSE_NOTE, GoalPauseNotes.uri),
                // Choices to be shown on race results, from self only (segments/race-boards).
                HeldRows(RaceOptIns, RaceOptIns.athleteDid, RaceOptIns.origin, Nsid.FEED_RACE_RESULTS_OPT_IN, RaceOptIns.uri),
                // Trusted outside verifiers' public records (identity/outside-verifications), from the repo only.
                HeldRows(
                    OutsideVerifications,
                    OutsideVerifications.verifierDid,
                    origin = null,
                    Nsid.BSKY_GRAPH_VERIFICATION,
                    OutsideVerifications.uri,
                ),
                // Athletes' AI preferences (privacy/ai-preference), from the repo only.
                HeldRows(AiPreferences, AiPreferences.did, origin = null, Nsid.AI_PREFERENCE, AiPreferences.uri),
            )

        /**
         * Tables whose rows go with their account ([deleteActor]) by one account column alone, besides [HELD_ROWS]: deleted in this order,
         * before [HELD_ROWS]. [SpaceSync] goes first and [Actors] last, on their own. A new table of an account's rows joins this list,
         * [HELD_ROWS], or [ACCOUNT_ROWS_DELETED_BY]; `AccountDeletionTest` fails on one in none of them.
         */
        internal val ACCOUNT_ROWS =
            listOf(
                AccountRows(Activities, Activities.authorDid),
                AccountRows(SegmentBoardEfforts, SegmentBoardEfforts.authorDid),
                AccountRows(ActivityMediaBlobs, ActivityMediaBlobs.authorDid),
                AccountRows(ActivityMembers, ActivityMembers.authorDid),
                AccountRows(ActivityStreams, ActivityStreams.authorDid),
                AccountRows(ActivityDetails, ActivityDetails.authorDid),
                AccountRows(ActivityZones, ActivityZones.authorDid),
                // Shared activities (feed/formy-activities), from the repo only, so with no origin to drop by.
                AccountRows(FormyActivities, FormyActivities.authorDid),
                // Other apps' deletes at rkeys holding the athlete's activities (feed/formy-adoption).
                AccountRows(FormyCoreDeletes, FormyCoreDeletes.authorDid),
                // An organization's vouches (clubs/delegated-verification), from the repo only.
                AccountRows(Vouches, Vouches.authorDid),
                AccountRows(VouchMayVouch, VouchMayVouch.authorDid),
                AccountRows(GearItems, GearItems.authorDid),
                AccountRows(GearMountRows, GearMountRows.authorDid),
                // The activities that met goals whose athletes chose to say so, derived from their own (goals/goal-met-marks).
                AccountRows(GoalMetMarks, GoalMetMarks.authorDid),
                // What each activity was to its athlete, derived from their own (feed/activity-highlights).
                AccountRows(ActivityHighlights, ActivityHighlights.authorDid),
                AccountRows(ActivityMoves, ActivityMoves.authorDid),
                AccountRows(ActivityHighlightsBuilt, ActivityHighlightsBuilt.did),
                // Each athlete's day and month totals per club sport, and whether they're built (clubs/club-stats).
                AccountRows(AthleteDayTotals, AthleteDayTotals.did),
                AccountRows(AthleteMonthTotals, AthleteMonthTotals.did),
                AccountRows(AthleteStatTotalsBuilt, AthleteStatTotalsBuilt.did),
                // Jetstream events about the account that indexing skipped (admin/ingest-health).
                AccountRows(IngestFailures, IngestFailures.did),
                // What is for the athlete (graph/inbox-updates); a text of theirs takes its own with it ([dropTextMentionsBy],
                // [HELD_ROWS]).
                AccountRows(InboxItems, InboxItems.did),
            ) +
                // The choices in `self` (segment matching, grouping, leaderboard brackets, club feeds), and how far the Inbox is read.
                SELF_PREFS.flatMap { it.accountRows } +
                listOf(
                    AccountRows(SegmentCreations, SegmentCreations.authorDid),
                    AccountRows(SiteCreations, SiteCreations.authorDid),
                    AccountRows(RouteCreations, RouteCreations.authorDid),
                    // Its block backfill's failures (dev/worker-telemetry).
                    AccountRows(BskyBlockBackfillFailures, BskyBlockBackfillFailures.did),
                    // Organization accounts (clubs/organization-accounts): the declaration and an operator's class on it.
                    AccountRows(Organizations, Organizations.did),
                    AccountRows(OrgClasses, OrgClasses.did),
                    // An operator's review of it as a brand.
                    AccountRows(BrandReviews, BrandReviews.did),
                    // That the athlete has an invite inbox, from their own announcement (clubs/club-records).
                    AccountRows(ClubInboxes, ClubInboxes.did),
                )

        /**
         * Tables of an account's rows that [deleteActor] deletes through a function, since more goes with them (what was derived from them,
         * jobs, statuses, handoffs), with that function's name.
         */
        internal val ACCOUNT_ROWS_DELETED_BY: Map<Table, String> =
            mapOf(
                SpaceSync to "deleteActor (first)",
                Actors to "deleteActor (last)",
                SegmentTracks to "dropSegmentTracks",
                SegmentEfforts to "dropSegmentTracks (dropSegmentUseOf)",
                SiteVisits to "dropSegmentTracks (dropSegmentUseOf)",
                Routes to "deleteRoutesBy",
                ActivityCrags to "dropSegmentTracks (dropSegmentUseOf)",
                ActivityVenueStarts to "dropSegmentTracks (dropSegmentUseOf)",
                SegmentCandidateRiders to "dropSegmentTracks (dropSegmentUseOf)",
                ActivityGroupPairs to "dropSegmentTracks (dropPairsOf)",
                ActivityInvites to "dropInvitesOfAccount",
                ActivityInvitePairs to "dropInvitesOfAccount",
                SegmentNameProposals to "deleteSegmentNamesBy",
                SegmentNameVotes to "deleteSegmentNamesBy",
                TrailDetailSuggestions to "deleteTrailDetailsBy",
                TrailDetailVotes to "deleteTrailDetailsBy",
                TrailReports to "deleteTrailReportsBy",
                TrailReportBlobs to "deleteTrailReportsBy",
                SiteReports to "deleteSiteReportsBy",
                SiteReportBlobs to "deleteSiteReportsBy",
                Segments to "deleteSegmentsBy",
                Sites to "deleteSitesBy",
                SiteMoves to "deleteSitesBy",
                Paths to "deletePathsBy",
                PathSectionMedia to "deletePathsBy",
                ActivityStreamFetchFailures to "dropOrphanedStreamData",
                Clubs to "deleteClubRowsOf",
                ClubSports to "deleteClubRowsOf",
                ClubMembers to "deleteClubRowsOf",
                ClubRoles to "deleteClubRowsOf",
                ClubRules to "deleteClubRowsOf",
                ClubThreads to "deleteClubRowsOf (deleteClubDiscussionRowsOf)",
                ClubPins to "deleteClubRowsOf (deleteClubDiscussionRowsOf)",
                ClubDiscussionWriters to "deleteClubRowsOf (deleteClubDiscussionRowsOf)",
                ClubEvents to "deleteClubRowsOf (deleteClubEventRowsOf)",
                ClubEventRaces to "deleteClubRowsOf (deleteClubEventRowsOf, dropRacesOf)",
                CourseGrants to "deleteClubRowsOf (deleteClubEventRowsOf, dropRacesOf, dropCourseGrant)",
                ClubRsvps to "deleteClubRowsOf (deleteClubEventRowsOf)",
                InboxEventUpdates to "deleteClubRowsOf (deleteClubEventRowsOf)",
                ClubEventActivities to "deleteClubRowsOf (deleteClubEventRowsOf)",
                ClubEventWriters to "deleteClubRowsOf (deleteClubEventRowsOf)",
                ClubLabels to "deleteClubRowsOf",
                ClubLabelers to "deleteClubRowsOf",
                ClubCalendarTokens to "deleteClubRowsOf (deleteClubEventRowsOf)",
                StewardshipApplications to "deleteClubRowsOf (deleteStewardRowsOf)",
                Stewardships to "deleteClubRowsOf (deleteStewardRowsOf)",
                StewardshipSubjects to "deleteClubRowsOf (deleteStewardRowsOf)",
                ClubTrailUpdates to "deleteClubRowsOf (deleteStewardRowsOf)",
                ClubTrailUpdateBlobs to "deleteClubRowsOf (deleteStewardRowsOf)",
                ClubGoals to "deleteClubRowsOf (deleteClubGoalsOf)",
            )

        /** What a comment and a like in a club's discussion space may name. */
        private val DISCUSSION_COMMENT_SUBJECTS = setOf(Nsid.CLUB_THREAD)
        private val DISCUSSION_LIKE_SUBJECTS = setOf(Nsid.CLUB_THREAD, Nsid.FEED_COMMENT)

        /** Blocks (the app's and Bluesky's) and mutes, which all go through [upsertBlockOrMute] and [deleteBlockOrMute]. */
        private val BLOCKS_AND_MUTES = setOf(Nsid.GRAPH_BLOCK, Nsid.BSKY_GRAPH_BLOCK, Nsid.GRAPH_MUTE)

        private val INTERACTION_COLLECTIONS =
            setOf(
                Nsid.FEED_LIKE,
                Nsid.FEED_COMMENT,
                Nsid.FEED_COMMENT_HIDE,
                Nsid.FEED_REPOST,
                Nsid.GRAPH_BLOCK,
                Nsid.GRAPH_MUTE,
                Nsid.FEED_SEGMENT_NAME_VOTE,
                Nsid.FEED_TRAIL_DETAIL_VOTE,
            )

        /**
         * Segment tracks and the choices in [SELF_PREFS] (segment matching, grouping, leaderboard brackets, club feeds, how far the Inbox
         * was read), indexed only from `self`.
         */
        private val SEGMENT_COLLECTIONS = setOf(Nsid.FEED_SEGMENT_TRACK) + SELF_PREFS.map { it.collection }
        private val SELF_COLLECTIONS =
            TIER_COLLECTIONS + SEGMENT_COLLECTIONS + Nsid.FEED_ACTIVITY_INVITE + Nsid.GOAL_PAUSE_NOTE + Nsid.FEED_RACE_RESULTS_OPT_IN

        /**
         * What the AppView indexes from the athlete space with key [skey]: likes, comments, comment hides, reposts, blocks, mutes and
         * segment name votes from the interactions space, and activities, their details, streams and zones and gear items from a tier (an
         * unknown key is a tier only the athlete sees), plus posts from the other tiers (`upsertPost` ignores one at an unknown key), plus
         * from `self` the segment matching setting, the grouping choice and segment tracks (zone-trimmed copies of tracks, used for each
         * purpose only while it's on and never served), the leaderboard brackets (used only to filter leaderboards, never served), the club
         * feed choices (used only to leave activities out of club feeds, never served), how far they have read their Inbox (used only to
         * answer their own Inbox queries, and told to no one else) and activity invites (served only to the inviter and the invitee).
         * Private details, follow declines, invite declines (`feed.activityInviteDecline`), defaults, full tracks, imported files and their
         * devices (`feed.activityTrack`, `feed.activitySource`, `feed.activityDevices`, in `self`), privacy zones and their trim marker
         * (`actor.privacyZones`, `actor.routeTrim`, in `self`), stars on segments (`feed.segmentStar`, in `self`) and gear collections
         * (`gear.collection`, in `self`) are never stored.
         */
        fun spaceCollections(skey: String): Set<String> =
            when (skey) {
                AthleteSpace.INTERACTIONS -> INTERACTION_COLLECTIONS
                AthleteSpace.SELF -> SELF_COLLECTIONS
                else -> TIER_COLLECTIONS + Nsid.FEED_POST
            }
    }
}

/**
 * A comment hide counts only under the rkey derived from its subject, so unhiding (deleting that rkey) always removes it; one under any
 * other rkey, or of something that isn't a comment, is skipped.
 */
private suspend fun requireHideKey(uri: AtUri, json: JsonObject) {
    val subject = AtJson.decodeFromJsonElement(CommentHideRecord.serializer(), json).subject
    require(subject.collection == Nsid.FEED_COMMENT && subject.rkey != null) { "hide of a non-comment $subject" }
    require(uri.rkey == hashedRkey(subject)) { "hide of $subject under another rkey" }
}

/**
 * A comment or reply. A reply naming anything but comments ([namesOnlyComments]) isn't indexed, and an earlier version of the record from
 * the same place is dropped, so an edit can't keep a malformed reply listed. A replay keeps the row's first `indexed_at`, which places its
 * thread (`threadPlace` in `api/CommentQueries.kt`).
 */
@Suppress("LongParameterList") // The record, and where it's from.
private fun JdbcTransaction.upsertComment(record: CommentRecord, author: Did, uri: AtUri, cid: String, placement: Placement, now: Long) {
    val reply = record.reply
    if (reply != null && !namesOnlyComments(reply)) {
        deleteComments((Comments.uri eq uri.value) and (Comments.origin eq placement.origin))
        return
    }
    Comments.upsert(onUpdateExclude = listOf(Comments.indexedAt)) {
        it[Comments.uri] = uri.value
        it[Comments.cid] = cid
        it[authorDid] = author.value
        it[subjectUri] = record.subject.uri.value
        it[text] = record.text.take(MAX_COMMENT_LENGTH)
        it[createdAt] = record.createdAt.toEpochMilliseconds()
        it[indexedAt] = now
        it[origin] = placement.origin
        // Absent is public, and an unknown value only the athlete's, so serving never shows it wider than written.
        it[audience] = Visibility.known(record.audience)
        // Grouped by the root the record names, whether or not it's indexed (or on this activity): serving sorts that out.
        it[threadUri] = reply?.root?.uri?.value ?: uri.value
        it[threadCid] = reply?.root?.cid?.value
        it[parentUri] = reply?.parent?.uri?.value
        it[parentCid] = reply?.parent?.cid?.value
        it[facets] = storedFacets(record.facets?.take(CommentRecord.MAX_FACETS))
    }
    indexInboxItems(uri.value)
}

/** A reply's root and parent must both be comments: a reply "to" a like or an activity is malformed. */
private fun namesOnlyComments(reply: ReplyRef): Boolean =
    listOf(reply.root.uri, reply.parent.uri).all { it.collection == Nsid.FEED_COMMENT && it.rkey != null }

private fun JdbcTransaction.upsertHide(record: CommentHideRecord, author: Did, uri: AtUri, placement: Placement, now: Long) {
    CommentHides.upsert {
        it[CommentHides.uri] = uri.value
        it[origin] = placement.origin
        it[authorDid] = author.value
        it[commentUri] = record.subject.value
        it[createdAt] = record.createdAt.toEpochMilliseconds()
        it[indexedAt] = now
    }
}

/**
 * A `graph.block` or `graph.mute`, only from the interactions space ([Indexer.spaceCollections]): one per pair, at rkey = its subject, so
 * unblocking or unmuting always removes it. One under any other rkey is dropped.
 */
@Suppress("LongParameterList") // The record, and where it's from.
private fun JdbcTransaction.upsertBlockOrMute(
    collection: String,
    json: JsonObject,
    author: Did,
    uri: AtUri,
    placement: Placement,
    now: Long,
) {
    if (collection == Nsid.GRAPH_BLOCK) {
        val record = AtJson.decodeFromJsonElement(BlockRecord.serializer(), json)
        keptAtRkey(Blocks, uri, BlockRecord.rkey(record.subject), placement.origin) {
            upsertBlock(uri, placement, author, record.subject, record.createdAt.toEpochMilliseconds(), now)
        }
    } else {
        val record = AtJson.decodeFromJsonElement(MuteRecord.serializer(), json)
        keptAtRkey(Mutes, uri, MuteRecord.rkey(record.subject), placement.origin) { upsertMute(uri, placement, author, record, now) }
    }
}

/** A block (either kind) or mute deleted from [placement]'s origin. */
private fun JdbcTransaction.deleteBlockOrMute(collection: String, uri: AtUri, placement: Placement) =
    deleteEdge(if (collection == Nsid.GRAPH_MUTE) Mutes else Blocks, uri, placement.origin)

@Suppress("LongParameterList") // The block, and where it's from.
internal fun JdbcTransaction.upsertBlock(uri: AtUri, placement: Placement, author: Did, subject: Did, createdAt: Long, now: Long) {
    require(subject != author) { "block of self" }
    // A block ends grouping between the two: an unblock pairs them again only once one of their tracks is matched again.
    dropPairsBetween(author, subject)
    dropInvitePairsBetween(author, subject)
    putEdge(Blocks, uri, author, subject, createdAt, now, placement.origin)
}

private fun JdbcTransaction.upsertMute(uri: AtUri, placement: Placement, author: Did, record: MuteRecord, now: Long) {
    require(record.subject != author) { "mute of self" }
    putEdge(Mutes, uri, author, record.subject, record.createdAt.toEpochMilliseconds(), now, placement.origin)
}

/** One approval per pair: only the one at rkey = its subject counts, so deleting that record really removes the follower. */
private fun JdbcTransaction.upsertApproval(record: FollowApprovalRecord, author: Did, uri: AtUri, placement: Placement, now: Long) =
    keptAtRkey(FollowApprovals, uri, FollowApprovalRecord.rkey(record.subject)) {
        // Whether it answered a request is told by what came first, the approval or the policy, which a whole repo doesn't say.
        if (!placement.snapshot) indexApprovalForInbox(author, uri, record.subject, record.createdAt.toEpochMilliseconds(), now)
        putEdge(FollowApprovals, uri, author, record.subject, record.createdAt.toEpochMilliseconds(), now)
    }

/**
 * How far ahead of the AppView's clock a profile's `createdAt` may be and still be shown (as now): a client clock running a little fast.
 */
private const val PROFILE_CREATED_AT_SKEW_MS = 10 * 60 * 1000L

/**
 * Writes every profile column of [author] from [record], or clears them all when it's deleted (null), so no column outlives it, and whether
 * they have one (feed/formy-activities): a deleted profile also makes their shared activities due to be read again ([formyBackfillsDue])
 * should it come back.
 */
private fun JdbcTransaction.writeProfile(author: Did, record: ProfileRecord?, now: Long) {
    val avatar = record?.let { ProfileDetailRules.avatarCid(it.avatar) }
    val details = record?.let { ProfileDetailRules.sanitize(it.details) }
    val bio = publishedText(record?.description, record?.descriptionFacets, ProfileRecord.MAX_DESCRIPTION_GRAPHEMES)
    Actors.update({ Actors.did eq author.value }) {
        it[displayName] = record?.displayName?.take(MAX_DISPLAY_NAME_LENGTH)
        it[description] = bio?.text
        it[descriptionFacets] = storedFacets(bio?.facets)
        it[units] = record?.units?.take(MAX_UNITS_LENGTH)
        it[avatarCid] = avatar
        it[avatarMime] = record?.avatar?.mimeType?.takeIf { avatar != null }
        it[locality] = details?.location?.locality
        it[region] = details?.location?.region
        it[country] = details?.location?.country
        it[birthDate] = details?.birthDate
        it[gender] = details?.gender
        it[weightGrams] = details?.weight
        it[heightMm] = details?.height
        it[training] = ProfileDetailRules.encodeTraining(details?.training)
        it[followPolicy] = record?.followPolicy?.takeIf { policy -> policy == FollowPolicy.APPROVE }
        // A policy we don't know is held as the narrowest, so nothing reads it wider than meant (graph/mention-policy).
        it[mentionPolicy] = record?.mentionPolicy?.let { policy -> policy.takeIf { p -> p in MentionPolicy.all } ?: MentionPolicy.MUTUALS }
        it[sports] = ProfileSportRules.encodeSports(record?.sports)
        it[signedOutHidden] = record?.hideWhenSignedOut == true
        // A client can date its record ahead. A phone a little fast dates its sign-up a moment after it's indexed, so that's taken as now;
        // one further in the future isn't shown.
        it[profileCreatedAt] =
            record?.createdAt?.toEpochMilliseconds()?.takeIf { at -> at <= now + PROFILE_CREATED_AT_SKEW_MS }?.coerceAtMost(now)
        it[indexedAt] = now
        it[hasProfile] = record != null
        if (record == null) {
            it[formyBackfillQueuedAt] = null
            it[formyBackfilledAt] = null
            it[formyBackfillAttempts] = 0
            it[formyBackfillRetryAt] = null
        }
    }
    replaceFtp(author, Placement.REPO, details?.training)
}

// Records are untrusted, so free text is clamped to the lexicon maxLength (or the column size) before it's stored.
private const val MAX_COMMENT_LENGTH = 10_000
private const val MAX_DISPLAY_NAME_LENGTH = 640
private const val MAX_UNITS_LENGTH = 16

/**
 * A table of [Indexer.HELD_ROWS]: its [author] column, its [origin] column when its rows are held by origin, and the [collection] and [uri]
 * column of the records it holds one row each of, when deleting a record is just deleting its row.
 */
internal class HeldRows(
    val table: Table,
    val author: Column<String>,
    val origin: Column<String>?,
    val collection: String? = null,
    val uri: Column<String>? = null,
    /** Deletes the rows a condition picks, with what goes with them. */
    val delete: JdbcTransaction.(Op<Boolean>) -> Unit = { rows -> table.deleteWhere { rows } },
)

/** A table of [Indexer.ACCOUNT_ROWS]: its rows whose [account] column is the account's DID go with it. */
internal class AccountRows(val table: Table, val account: Column<String>)

/** What became of a record written from a repo (admin/repo-reindex counts these). */
enum class RepoWriteResult {
    /** Indexed (or, for a record the indexer keeps nothing of, considered). */
    WRITTEN,

    /** Held back: a newer live commit for it arrived during a reindex. */
    HELD,

    /** Dropped as undecodable or invalid, as the indexer drops any such record. */
    INVALID,
}
