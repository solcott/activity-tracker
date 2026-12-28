package io.github.solcott.activitytracker.app

import co.touchlab.kermit.Logger
import io.github.solcott.activitytracker.data.activity.ActivityMoves
import io.github.solcott.activitytracker.data.activity.ActivityPlaces
import io.github.solcott.activitytracker.data.activity.ActivityZonesStore
import io.github.solcott.activitytracker.data.activity.FormyBulk
import io.github.solcott.activitytracker.data.activity.FormySync
import io.github.solcott.activitytracker.data.activity.OutboxOperation
import io.github.solcott.activitytracker.data.activity.OutboxOperations
import io.github.solcott.activitytracker.data.activity.OutboxProcessor
import io.github.solcott.activitytracker.data.activity.OutboxWriter
import io.github.solcott.activitytracker.data.activity.PdsActivityDevicesStore
import io.github.solcott.activitytracker.data.activity.PdsActivitySourceStore
import io.github.solcott.activitytracker.data.activity.PdsActivityStreamsStore
import io.github.solcott.activitytracker.data.activity.PdsActivityTrackStore
import io.github.solcott.activitytracker.data.activity.PrivacyZones
import io.github.solcott.activitytracker.data.activity.RouteTrimmer
import io.github.solcott.activitytracker.data.activity.SelfRecordSaves
import io.github.solcott.activitytracker.data.activity.testFormy
import io.github.solcott.activitytracker.data.db.AppDatabase
import io.github.solcott.activitytracker.data.db.inMemoryDatabase
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.feed.FeedRepository
import io.github.solcott.activitytracker.data.gear.GearCollections
import io.github.solcott.activitytracker.data.gear.GearDefaults
import io.github.solcott.activitytracker.data.gear.GearSaves
import io.github.solcott.activitytracker.data.goals.GoalSaves
import io.github.solcott.activitytracker.data.inbox.InboxSeenSaves
import io.github.solcott.activitytracker.data.profile.ProfileRepository
import io.github.solcott.activitytracker.data.profile.ProfileSaves
import io.github.solcott.activitytracker.data.profile.ProfileTrainingVisibility
import kotlin.time.Clock

/** A profile repository over [clients] for a test that doesn't send its saves: they're queued in a database of its own. */
fun testProfiles(clients: SessionClients): ProfileRepository = TestZones(inMemoryDatabase(), clients).profiles()

/** The outbox, and the streams, zones, track and source stores over it, shared by a test's repositories. */
class TestZones(private val db: AppDatabase, private val clients: SessionClients) {
    /** The operation kinds [outbox] runs: each test adds the ones it builds ([moves]). */
    val kinds = mutableListOf<OutboxOperation>()
    val operations =
        object : OutboxOperations {
            override fun of(kind: String) = kinds.firstOrNull { it.kind == kind }
        }
    val outbox = OutboxProcessor(db, clients, Logger, operations = operations)
    val writer = OutboxWriter(db, clients, Clock.System)
    val store = ActivityZonesStore(db, writer, clients, Clock.System, Logger, ProfileTrainingVisibility(db, clients, Clock.System))
    val streams = PdsActivityStreamsStore(writer, clients, Clock.System, store)
    val tracks = PdsActivityTrackStore(db, writer, clients, Clock.System)
    val sources = PdsActivitySourceStore(db, writer, clients, Clock.System)
    val devices = PdsActivityDevicesStore(db, writer, clients, Clock.System)

    /** Profile saves, which [outbox] runs, narrowing zones through [store]. */
    val profileSaves: ProfileSaves by lazy { ProfileSaves(db, clients, Clock.System, store, Logger).also { kinds += it } }

    /** A profile repository whose saves [outbox] sends. */
    fun profiles(): ProfileRepository = ProfileRepository(clients, Clock.System, Logger, profileSaves)

    /** Gear saves and deletes over [feed], which [outbox] then runs. */
    fun gearSaves(feed: FeedRepository): GearSaves = GearSaves(db, clients, feed.state, Clock.System).also { kinds += it }

    /** Goal saves (goals/goal-records), which [outbox] then runs. */
    val goalSaves: GoalSaves by lazy { GoalSaves(db, clients, Clock.System).also { kinds += it } }

    /** How far the Inbox was read (graph/inbox-updates), which [outbox] sends. */
    val inboxSeen: InboxSeenSaves by lazy { InboxSeenSaves(db, clients, Clock.System, Logger).also { kinds += it } }

    /** Gear defaults and links, whose changes [outbox] runs. */
    /** Saves of the one-record settings in `self`, which [outbox] runs. */
    val selfRecords: SelfRecordSaves = testSelfRecords(db, clients).also { kinds += it }

    val gearDefaults: GearDefaults by lazy { GearDefaults(db, clients, Clock.System).also { kinds += it } }

    /** Gear collections, whose changes [outbox] runs. */
    val gearCollections: GearCollections by lazy { GearCollections(db, clients, Clock.System).also { kinds += it } }

    /** Visibility changes over [places] and [feed], which [outbox] then runs. */
    /** The session's for-my.space mirror (feed/formy-mirror), sharing known off until the share setting is read or saved. */
    val formy =
        testFormy(db, clients).also {
            kinds += FormySync(db, clients, tracks, ActivityPlaces(clients, Clock.System, Logger), Clock.System, Logger)
            kinds += FormyBulk(clients, tracks, ActivityPlaces(clients, Clock.System, Logger))
        }

    /** The route trimmer over these stores and [privacy], sharing [formy]. */
    fun routes(privacy: PrivacyZones, feed: FeedRepository): RouteTrimmer =
        RouteTrimmer(db, clients, writer, outbox, privacy, tracks, feed.state, Clock.System, Logger, formy)

    fun moves(places: ActivityPlaces, feed: FeedRepository): ActivityMoves =
        ActivityMoves(db, clients, places, store, sources, tracks, feed.state, Clock.System, formy).also { kinds += it }
}
