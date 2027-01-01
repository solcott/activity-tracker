package io.github.solcott.activitytracker.appview

import co.touchlab.kermit.Logger
import io.github.solcott.activitytracker.appview.admin.AccountsPage
import io.github.solcott.activitytracker.appview.admin.AdminMaintenance
import io.github.solcott.activitytracker.appview.admin.AdminOAuth
import io.github.solcott.activitytracker.appview.admin.AdminPage
import io.github.solcott.activitytracker.appview.admin.AdminSite
import io.github.solcott.activitytracker.appview.admin.AtprotoAdminOAuth
import io.github.solcott.activitytracker.appview.admin.DatabaseSizes
import io.github.solcott.activitytracker.appview.admin.HealthSources
import io.github.solcott.activitytracker.appview.api.ActivityStreamsViews
import io.github.solcott.activitytracker.appview.api.ActorSearch
import io.github.solcott.activitytracker.appview.api.ActorTypeahead
import io.github.solcott.activitytracker.appview.api.AmenityViews
import io.github.solcott.activitytracker.appview.api.AvatarUrls
import io.github.solcott.activitytracker.appview.api.CalendarFeedTokens
import io.github.solcott.activitytracker.appview.api.ClubDiscussionViews
import io.github.solcott.activitytracker.appview.api.ClubEventViews
import io.github.solcott.activitytracker.appview.api.ClubGoalViews
import io.github.solcott.activitytracker.appview.api.ClubImageUrls
import io.github.solcott.activitytracker.appview.api.ClubStatsViews
import io.github.solcott.activitytracker.appview.api.ClubViews
import io.github.solcott.activitytracker.appview.api.GoalViews
import io.github.solcott.activitytracker.appview.api.GraphViews
import io.github.solcott.activitytracker.appview.api.InviteViews
import io.github.solcott.activitytracker.appview.api.LabelSources
import io.github.solcott.activitytracker.appview.api.MediaUrls
import io.github.solcott.activitytracker.appview.api.MemberSpaceBlobs
import io.github.solcott.activitytracker.appview.api.ModerationAccessLog
import io.github.solcott.activitytracker.appview.api.PdsBlobStreamSource
import io.github.solcott.activitytracker.appview.api.PdsLookup
import io.github.solcott.activitytracker.appview.api.PdsPublicBlobs
import io.github.solcott.activitytracker.appview.api.PhotoThumbnails
import io.github.solcott.activitytracker.appview.api.PlaceAmenityCache
import io.github.solcott.activitytracker.appview.api.PrivateMediaTokens
import io.github.solcott.activitytracker.appview.api.PublicThumbnails
import io.github.solcott.activitytracker.appview.api.ResolvingPdsLookup
import io.github.solcott.activitytracker.appview.api.RouteViews
import io.github.solcott.activitytracker.appview.api.SegmentCandidateViews
import io.github.solcott.activitytracker.appview.api.SpaceAccess
import io.github.solcott.activitytracker.appview.api.SpaceBlobs
import io.github.solcott.activitytracker.appview.api.StreamSource
import io.github.solcott.activitytracker.appview.api.TrailStewardViews
import io.github.solcott.activitytracker.appview.api.Views
import io.github.solcott.activitytracker.appview.api.VouchViews
import io.github.solcott.activitytracker.appview.api.amenityRoutes
import io.github.solcott.activitytracker.appview.api.avatarRoutes
import io.github.solcott.activitytracker.appview.api.boundaryCandidateRoutes
import io.github.solcott.activitytracker.appview.api.clubImageRoutes
import io.github.solcott.activitytracker.appview.api.clubRoutes
import io.github.solcott.activitytracker.appview.api.goalRoutes
import io.github.solcott.activitytracker.appview.api.mediaRoutes
import io.github.solcott.activitytracker.appview.api.moderationRoutes
import io.github.solcott.activitytracker.appview.api.placeRoutes
import io.github.solcott.activitytracker.appview.api.readinessRoutes
import io.github.solcott.activitytracker.appview.api.routeRoutes
import io.github.solcott.activitytracker.appview.api.segmentCandidateRoutes
import io.github.solcott.activitytracker.appview.api.segmentRoutes
import io.github.solcott.activitytracker.appview.api.spaceSyncRoutes
import io.github.solcott.activitytracker.appview.api.vouchRoutes
import io.github.solcott.activitytracker.appview.api.wellKnownRoutes
import io.github.solcott.activitytracker.appview.api.xrpcRoutes
import io.github.solcott.activitytracker.appview.auth.AppViewSigningKey
import io.github.solcott.activitytracker.appview.auth.ServiceAuthVerifier
import io.github.solcott.activitytracker.appview.db.DatabaseFactory
import io.github.solcott.activitytracker.appview.identity.IdentityOperations
import io.github.solcott.activitytracker.appview.identity.VouchTrusts
import io.github.solcott.activitytracker.appview.index.HandleSweep
import io.github.solcott.activitytracker.appview.index.HandleVerifier
import io.github.solcott.activitytracker.appview.index.IdentityChanges
import io.github.solcott.activitytracker.appview.index.Indexer
import io.github.solcott.activitytracker.appview.index.JetstreamConsumer
import io.github.solcott.activitytracker.appview.index.RecordValidation
import io.github.solcott.activitytracker.appview.index.assignMissingGroups
import io.github.solcott.activitytracker.appview.index.backfillStatTotals
import io.github.solcott.activitytracker.appview.index.fillHighlights
import io.github.solcott.activitytracker.appview.index.fillWaitlists
import io.github.solcott.activitytracker.appview.index.repathPending
import io.github.solcott.activitytracker.appview.labels.LabelStore
import io.github.solcott.activitytracker.appview.labels.LabelSubscriber
import io.github.solcott.activitytracker.appview.labels.LabelVerifier
import io.github.solcott.activitytracker.appview.moderation.ModeratorSubjects
import io.github.solcott.activitytracker.appview.moderation.OzoneClient
import io.github.solcott.activitytracker.appview.net.FormyClients
import io.github.solcott.activitytracker.appview.ops.AdminPlacement
import io.github.solcott.activitytracker.appview.ops.AppViewMetrics
import io.github.solcott.activitytracker.appview.ops.AppViewRole
import io.github.solcott.activitytracker.appview.ops.Readiness
import io.github.solcott.activitytracker.appview.ops.WorkerKind
import io.github.solcott.activitytracker.appview.ops.WorkerLock
import io.github.solcott.activitytracker.appview.ops.WorkerNames
import io.github.solcott.activitytracker.appview.ops.WorkerRegistry
import io.github.solcott.activitytracker.appview.ops.WorkerSupervisor
import io.github.solcott.activitytracker.appview.ops.everyRound
import io.github.solcott.activitytracker.appview.ops.installRateLimits
import io.github.solcott.activitytracker.appview.ops.installRequestMetrics
import io.github.solcott.activitytracker.appview.ops.serve
import io.github.solcott.activitytracker.appview.places.PlaceSearchViews
import io.github.solcott.activitytracker.appview.preview.linkPreviewRoutes
import io.github.solcott.activitytracker.appview.reindex.RepoReindexer
import io.github.solcott.activitytracker.appview.segments.AmenityStore
import io.github.solcott.activitytracker.appview.segments.BoundaryCandidateStore
import io.github.solcott.activitytracker.appview.segments.ClubDomains
import io.github.solcott.activitytracker.appview.segments.SegmentClaims
import io.github.solcott.activitytracker.appview.segments.SegmentJobOutcomes
import io.github.solcott.activitytracker.appview.segments.SegmentJobs
import io.github.solcott.activitytracker.appview.segments.SegmentMatcher
import io.github.solcott.activitytracker.appview.segments.Tracks
import io.github.solcott.activitytracker.appview.segments.boardEffortsReady
import io.github.solcott.activitytracker.appview.sync.BskyBlockBackfill
import io.github.solcott.activitytracker.appview.sync.ClubDiscovery
import io.github.solcott.activitytracker.appview.sync.ClubSpaces
import io.github.solcott.activitytracker.appview.sync.SpaceSyncer
import io.github.solcott.activitytracker.appview.sync.SyncOutcomes
import io.github.solcott.activitytracker.appview.sync.SyncRegistrations
import io.github.solcott.activitytracker.atproto.identity.IdentityResolver
import io.github.solcott.activitytracker.atproto.space.SignedDelegationTokens
import io.github.solcott.activitytracker.atproto.space.SpaceCredentials
import io.github.solcott.activitytracker.atproto.space.SpaceMember
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.lexicon.ClientFeatures
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.terrain.TerrainTiles
import io.ktor.client.HttpClient
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.server.application.Application
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.plugins.cors.routing.CORS
import io.ktor.server.routing.Route
import io.ktor.server.routing.RouteSelector
import io.ktor.server.routing.RouteSelectorEvaluation
import io.ktor.server.routing.RoutingResolveContext
import io.ktor.server.routing.routing
import io.micrometer.prometheusmetrics.PrometheusConfig
import io.micrometer.prometheusmetrics.PrometheusMeterRegistry
import java.io.File
import kotlin.time.Clock
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.exposed.v1.jdbc.Database
import org.slf4j.LoggerFactory

@Suppress("LongMethod") // Builds and wires every service the AppView runs, in the order they depend on each other.
fun main() {
    // Shared KMP modules (core-atproto) log through Kermit; send that to Logback with everything else.
    Logger.setLogWriters(Slf4jLogWriter())
    val config = AppViewConfig.fromEnv()
    val log = LoggerFactory.getLogger("AppView")
    logStartup(config, log)

    // Prometheus metrics on the internal metrics port, when one is configured (dev/worker-telemetry); none are collected otherwise.
    val meterRegistry = config.metricsPort?.let { PrometheusMeterRegistry(PrometheusConfig.DEFAULT) }
    val db =
        DatabaseFactory.connect(
            config.databaseUrl,
            config.databaseUser,
            config.databasePassword,
            meterRegistry,
            sharedDev = config.sharedDevDatabase,
        )
    val metrics = meterRegistry?.let { AppViewMetrics(db, it) }
    val outbound = Outbound.of(config)
    val guarded = outbound.guarded
    val identity = outbound.identity
    val verifier = ServiceAuthVerifier(config.serviceDid, identity, config.extraAudiences)

    val identityChanges = IdentityChanges()
    // Which club handles are domains of their own (clubs/trail-stewards), for the indexer, the views and the Stewards page alike.
    val clubDomains = ClubDomains(config.clubHandleDomains)
    // Vouches (clubs/delegated-verification) judge a root's own domain by the same rule.
    VouchTrusts.register(db, clubDomains)
    val indexer = indexerOf(config, db, outbound, identityChanges, clubDomains, metrics)
    val signingKey = config.signingKey?.let(::AppViewSigningKey)
    val registrations = signingKey?.let { SyncRegistrations(db, config.publicUrl) }
    val credentials = signingKey?.let { spaceCredentials(config, it, checkNotNull(registrations), guarded, identity) }
    val member = credentials?.let { SpaceMember(it, guarded) }
    val syncer = member?.let {
        SpaceSyncer(
            db,
            indexer,
            it,
            notFoundGrace = config.spaceNotFoundGrace,
            parallelism = config.spaceSyncParallelism,
            outcomes = metrics?.syncOutcomes ?: SyncOutcomes.None,
            clubs = ClubSpaces(db, it, indexer),
        )
    }
    // An operator's reindex of one account (admin/repo-reindex): its DID document resolved afresh, its repo fetched through [guarded].
    val reindexer = RepoReindexer(db, indexer, guarded, identity::refreshDid, syncer?.let { it::resyncAccount }, config.reindex)
    val spaceBlobs = member?.let(::MemberSpaceBlobs)
    // Every background worker's status (dev/worker-telemetry), for the metrics and the admin pages.
    val workers = WorkerRegistry()

    metrics?.serve(config.metricsHost, checkNotNull(config.metricsPort), log)
    val pds = ResolvingPdsLookup(identity)
    // An `#identity` event: every cache of that account's identity forgets it, so the next use asks again (identity/outbound-requests).
    identityChanges.onChange { did -> forgetIdentity(did, outbound, verifier, pds, credentials) }
    val blockBackfill = BskyBlockBackfill(db, indexer, guarded, pds)
    val clubs = syncer?.let { ClubDiscovery.of(db, it, indexer, outbound, pds, Did(config.serviceDid), signingKey) }
    val accounts = AccountsPage(db, indexer, blockBackfill, reindexer, syncer)
    // Operators' outside verifier and reserved name changes (admin/account-tools): trusting a verifier reindexes its verifications alone.
    val identityOperations =
        IdentityOperations(
            db,
            reindexVerifications = { verifier, by ->
                reindexer.request(verifier, by, resyncSpaces = false, collections = IdentityOperations.VERIFICATION_COLLECTIONS)
            },
        )
    val resolveHandle: suspend (String) -> Did? = { handle ->
        runSuspendCatching { identity.resolveHandle(Handle(handle)) }.getOrNull()
    }
    embeddedServer(Netty, port = config.port) {
            // One worker at a time (dev/appview-roles): a second one, or the next in a rolling deploy, takes the lock once the first has
            // stopped. Only its workers wait for it; the server, probes included, is up meanwhile, so a rolling deploy can go ahead.
            val workerLock =
                if (AppViewRole.WORKER in config.roles) {
                    async {
                        WorkerLock.acquireOrExit(config.databaseUrl, config.databaseUser, config.databasePassword, config.flyMachineId)
                    }
                } else {
                    null
                }
            // Started before the routes are, so the health page is given them (admin/ingest-health); nothing is served until `start`.
            // Only the worker runs them, and only it mounts the admin site, whose actions drive them.
            // Board efforts derive from the trusted labelers' labels (dev/appview-read-path): once the lock is held, and before any worker
            // writes, they're rebuilt when those changed since the last build, or were never built.
            val ready = boardEffortsReady(workerLock, db, config.trustedLabelers)
            val supervisor = WorkerSupervisor(this, workers, ready = ready)
            val started =
                startWorkers(
                    supervisor,
                    workerLock,
                    WorkerInputs(config, db, outbound, indexer, syncer, spaceBlobs, log, metrics, reindexer, blockBackfill),
                )
            val health = started?.let { HealthSources(supervisor, it, db, config.jetstreamRewindMax, syncer != null, DatabaseSizes.of(db)) }
            appView(
                config,
                db,
                verifier,
                pds,
                PdsBlobStreamSource(guarded, pds, spaceBlobs),
                signingKey,
                syncer,
                spaceBlobs,
                ozone = ozoneOf(config, outbound.http, outbound.configuredIdentity),
                segmentJobs = indexer.segmentJobs,
                registrations = registrations,
                clubs = clubs,
                places = PlaceSearchViews.of(config.placeSearch, outbound.http),
                adminOAuth = health?.let { AtprotoAdminOAuth(guarded, identity) },
                adminPages =
                    health?.let { adminPages(config, db, indexer, it, accounts, clubDomains, identityOperations, resolveHandle) }.orEmpty(),
                adminPlacement = AdminPlacement.of(workerLock, config.flyMachineId) { WorkerLock.holderOf(db) },
                metrics = metrics,
                serveApi = AppViewRole.API in config.roles,
                clubDomains = clubDomains,
                formyClients = FormyClients(guarded),
                thumbnails =
                    PublicThumbnails(
                        PhotoThumbnails(
                            cacheBytes = config.thumbnailCacheMb * BYTES_PER_MB,
                            failures = { reason ->
                                metrics?.registry?.counter("appview.thumbnail.failures", "reason", reason)?.increment()
                            },
                        ),
                        PdsPublicBlobs(guarded, pds),
                    ),
            )
            metrics?.bind(workers, started)
        }
        .start(wait = true)
}

/** The labeler's team API, signed in as the AppView's triage account; null without both (moderation/private-subjects). */
private fun ozoneOf(config: AppViewConfig, http: HttpClient, identity: IdentityResolver): OzoneClient? =
    config.labeler?.let { labeler ->
        config.triage?.let { triage ->
            OzoneClient(http, labeler, triage) { did, service -> identity.resolveDid(Did(did)).serviceEndpoint(service) }
        }
    }

private fun logStartup(config: AppViewConfig, log: org.slf4j.Logger) {
    log.info("Starting AppView {} at {} as {}", config.serviceDid, config.publicUrl, config.roles.joinToString(" and ") { it.key })
    if (config.extraAudiences.isNotEmpty()) log.info("Also accepting service auth for {}", config.extraAudiences)
    listOf(
            (config.signingKey == null) to "APPVIEW_SIGNING_KEY isn't set: space syncing is disabled, so only public activities are served",
            config.allowPrivateAddresses to
                "APPVIEW_ALLOW_PRIVATE_ADDRESSES is set: hosts from DID documents and handles may be private addresses (local dev only)",
            config.sharedDevDatabase to
                "APPVIEW_SHARED_DEV_DATABASE is set: migrations other checkouts applied that this one lacks are ignored, though another " +
                    "branch's newer schema can make writes fail later; reset or migrate the local database then (local dev only)",
        )
        .filter { (enabled, _) -> enabled }
        .forEach { (_, message) -> log.warn(message) }
}

/** The metrics of every started worker, Jetstream's lag and each labeler's stream. */
private fun AppViewMetrics.bind(workers: WorkerRegistry, started: StartedWorkers?) {
    bindWorkers(workers)
    started?.jetstream?.let(::bindJetstream)
    bindLabelers(started?.labelSubscribers.orEmpty())
}

/**
 * The AppView's membership of athletes' spaces, with delegation tokens it signs itself. Each authorization of a synced space also registers
 * the AppView for its updates ([registrations]), at its public URL.
 */
private fun spaceCredentials(
    config: AppViewConfig,
    key: AppViewSigningKey,
    registrations: SyncRegistrations,
    http: HttpClient,
    identity: IdentityResolver,
): SpaceCredentials {
    val tokens = SignedDelegationTokens(Did(config.serviceDid), key.jwtAlg, key::sign)
    return SpaceCredentials(tokens, http, identity, notify = registrations::notifyFor)
}

private fun segmentMatcher(config: AppViewConfig, db: Database, indexer: Indexer, blobs: SpaceBlobs, outcomes: SegmentJobOutcomes) =
    SegmentMatcher(
        db,
        indexer.segmentJobs,
        blobs,
        activeAthletes = config.segmentActiveAthletes,
        candidateRiders = config.segmentCandidateRiders,
        names = config.segmentNames,
        trailDetails = config.trailDetails,
        segmentImporter = config.segmentImporter,
        terrain = config.terrainTiles?.let { TerrainTiles(File(it.dir), it.zoom) },
        outcomes = outcomes,
        parallelism = config.segmentJobParallelism,
        machine = SegmentClaims.machine(config.flyMachineId),
    )

/** The indexer for [config]: the segment importer, the naming rules, and whether terrain tiles are configured. */
@Suppress("LongParameterList") // What the indexer shares with the rest of the AppView, each built once in main.
private fun indexerOf(
    config: AppViewConfig,
    db: Database,
    outbound: Outbound,
    identityChanges: IdentityChanges,
    clubDomains: ClubDomains,
    metrics: AppViewMetrics?,
): Indexer =
    Indexer(
        db,
        HandleVerifier(outbound.identity),
        segmentImporter = config.segmentImporter,
        segmentNames = config.segmentNames,
        trailDetails = config.trailDetails,
        terrain = config.terrainTiles != null,
        segmentActiveAthletes = config.segmentActiveAthletes,
        identityChanges = identityChanges,
        plcPausedUntil = outbound.plcPacing::pausedUntil,
        clubDomains = clubDomains,
        formyForeignClient = config::isForeignClient,
        validation = RecordValidation(config.invalidRecords, metrics?.invalidRecords ?: { _, _ -> }),
    )

/** What the background workers need. */
@Suppress("LongParameterList") // The workers' collaborators, built once in main.
private class WorkerInputs(
    val config: AppViewConfig,
    val db: Database,
    val outbound: Outbound,
    val indexer: Indexer,
    val syncer: SpaceSyncer?,
    val spaceBlobs: SpaceBlobs?,
    val log: org.slf4j.Logger,
    val metrics: AppViewMetrics?,
    val reindexer: RepoReindexer,
    val blockBackfill: BskyBlockBackfill,
)

/**
 * Starts every background worker under [supervisor] (dev/worker-telemetry), by the names its registry and the metrics know them by. A
 * worker configuration switches off is registered as disabled, with the reason.
 */
private fun Application.startWorkers(supervisor: WorkerSupervisor, lock: Deferred<WorkerLock>?, inputs: WorkerInputs): StartedWorkers? =
    with(inputs) {
        // Only the worker role, once it holds [lock] (the supervisor waits for it), runs any (dev/appview-roles); an API process runs none.
        lock ?: return null
        launch { lock.await().watch() }
        val registry = supervisor.registry
        val jetstream = config.jetstreamUrl?.let { JetstreamConsumer(outbound.http, it, db, indexer) }
        if (jetstream != null) supervisor.stream(WorkerNames.JETSTREAM) { jetstream.run(it) }
        else registry.disabled(WorkerNames.JETSTREAM, WorkerKind.STREAM, "JETSTREAM_URL is not set")
        supervisor.loop(WorkerNames.BSKY_BLOCK_BACKFILL) { blockBackfill.run(it) }
        val handles = HandleSweep(db, indexer, plcPausedUntil = outbound.plcPacing::pausedUntil)
        supervisor.loop(WorkerNames.HANDLE_SWEEP) { handles.run(it) }
        // Segments indexed before segment groups get theirs (segments/segment-groups); indexing gives new ones theirs.
        supervisor.oneOff(WorkerNames.SEGMENT_GROUPS_BACKFILL) {
            val given = assignMissingGroups(db)
            if (given > 0) log.info("Gave {} segments their groups", given)
            it.success()
        }
        // Segments are put on their paths once again under the rules for named segments and excused features (segments/segment-paths).
        supervisor.oneOff(WorkerNames.PATH_REPATH) {
            repathPending(db, indexer.recordLocks)
            it.success()
        }
        // Activities indexed before club stats get their club sport and their athletes' totals (clubs/club-stats); indexing keeps them
        // true.
        supervisor.oneOff(WorkerNames.CLUB_STATS_BACKFILL) {
            val built = backfillStatTotals(db)
            if (built > 0) log.info("Built club stats totals for {} athletes", built)
            it.success()
        }
        // Who waits at the events ahead, for answers indexed before it was kept (clubs/club-updates); each change keeps it true after.
        supervisor.oneOff(WorkerNames.CLUB_WAITLISTS_FILL) {
            val events = fillWaitlists(db)
            if (events > 0) log.info("Worked out the waitlists of {} club events", events)
            it.success()
        }
        // Activities indexed before highlights were kept get theirs (feed/activity-highlights); indexing keeps them true after.
        supervisor.oneOff(WorkerNames.HIGHLIGHTS_FILL) {
            val filled = fillHighlights(db)
            if (filled > 0) log.info("Worked out the activity highlights of {} athletes", filled)
            it.success()
        }
        if (syncer != null) supervisor.loop(WorkerNames.SPACE_SYNCER) { syncer.run(supervisor.scope, it) }
        else registry.disabled(WorkerNames.SPACE_SYNCER, WorkerKind.LOOP, NO_SIGNING_KEY)
        // Segment tracks live in athletes' `self` spaces, so matching needs the AppView's member credential, as syncing does.
        val matcher = spaceBlobs?.let { segmentMatcher(config, db, indexer, it, metrics?.segmentJobOutcomes ?: SegmentJobOutcomes.None) }
        if (matcher != null) supervisor.loop(WorkerNames.SEGMENT_MATCHER) { matcher.run(it) }
        else registry.disabled(WorkerNames.SEGMENT_MATCHER, WorkerKind.LOOP, NO_SIGNING_KEY)
        val labels = startLabelSubscribers(supervisor, config, db, outbound.http, outbound.configuredIdentity)
        // The moderator audit log keeps entries a little over a year.
        val accessLog = ModerationAccessLog(db)
        supervisor.loop(WorkerNames.MODERATION_ACCESS_LOG) { accessLog.run(it) }
        // The admin site's expired sessions and old audit entries (admin/admin-site), with the site, which only the worker mounts.
        if (config.admins.isNotEmpty()) {
            val adminMaintenance = AdminMaintenance(db)
            supervisor.loop(WorkerNames.ADMIN_MAINTENANCE) { adminMaintenance.run(it) }
        } else {
            registry.disabled(WorkerNames.ADMIN_MAINTENANCE, WorkerKind.LOOP, "APPVIEW_ADMINS is not set")
        }
        // Operators' reindexes (admin/repo-reindex); each run is launched in the supervisor's scope and outlives the round that started it.
        supervisor.loop(WorkerNames.REPO_REINDEXER) { reindexer.run(supervisor.scope, it) }
        startStatusPollers(supervisor, config.trailDatasetsDir, db, outbound.http)
        startGaugePoller(supervisor, config.usgsWater, db, outbound.http)
        StartedWorkers(jetstream, labels)
    }

/** The workers the metrics read state from beyond the registry: Jetstream's last event, each labeler's stream. */
class StartedWorkers(val jetstream: JetstreamConsumer?, val labelSubscribers: List<LabelSubscriber>)

private const val NO_SIGNING_KEY = "APPVIEW_SIGNING_KEY is not set"

/**
 * One [LabelSubscriber] per configured labeler, each a worker of its own so a failing stream stops nothing else, and an hourly sweep of
 * expired labels. Nothing without a labeler: no labels then apply.
 */
private fun startLabelSubscribers(
    supervisor: WorkerSupervisor,
    config: AppViewConfig,
    db: Database,
    http: HttpClient,
    identity: IdentityResolver,
): List<LabelSubscriber> {
    val labelers = listOfNotNull(config.labeler, config.bskyLabeler)
    if (labelers.isEmpty()) {
        supervisor.registry.disabled(WorkerNames.LABEL_SWEEP, WorkerKind.LOOP, "No labeler is configured (LABELER_DID, BSKY_LABELER_DID)")
        return emptyList()
    }
    val store = LabelStore(db, config.labeler?.did, config.bskyLabeler?.did)
    val verifier = LabelVerifier { did, fresh ->
        (if (fresh) identity.refreshDid(Did(did)) else identity.resolveDid(Did(did))).verificationKey("#atproto_label")
    }
    val endpoint: suspend (String) -> String? = { did -> identity.resolveDid(Did(did)).serviceEndpoint("#atproto_labeler") }
    val subscribers = labelers.map { labeler -> LabelSubscriber(http, labeler, store, verifier, endpoint) }
    subscribers.forEach { subscriber -> supervisor.stream(WorkerNames.labelSubscriber(subscriber.did)) { subscriber.run(it) } }
    supervisor.loop(WorkerNames.LABEL_SWEEP) { worker ->
        worker.everyRound(LoggerFactory.getLogger("AppView"), "Sweeping expired labels", { delay(LabelSubscriber.SWEEP_INTERVAL) }) {
            store.sweepExpired()
        }
    }
    return subscribers
}

@Suppress("LongParameterList") // The AppView's collaborators, each swappable in tests.
fun Application.appView(
    config: AppViewConfig,
    db: Database,
    verifier: ServiceAuthVerifier,
    pds: PdsLookup = PdsLookup { null },
    streamSource: StreamSource = StreamSource { _, _, _ -> null },
    signingKey: AppViewSigningKey? = config.signingKey?.let(::AppViewSigningKey),
    syncer: SpaceSyncer? = null,
    spaceBlobs: SpaceBlobs? = null,
    mediaTokens: PrivateMediaTokens? = config.signingKey?.let(::PrivateMediaTokens),
    ozone: OzoneClient? = null,
    /** The matcher's queue, which staging a candidate fills; the indexer's in production, so each enqueue wakes the matcher. */
    segmentJobs: SegmentJobs = SegmentJobs(),
    /** The syncer's notification tokens, which `confirmRegistration` and `notifySpaceUpdate` are checked against; null with no syncer. */
    registrations: SyncRegistrations? = null,
    /** Club discovery (`notifyClub`); null with no syncer. */
    clubs: ClubDiscovery? = null,
    /** `searchPlaces`, over the configured geocoder or none (design D10). */
    places: PlaceSearchViews = PlaceSearchViews(null),
    /** How admins prove who they are; the admin site is mounted only with this and at least one configured admin (admin/admin-site). */
    adminOAuth: AdminOAuth? = null,
    /** The operator pages the admin site shows besides its home and audit log. */
    adminPages: List<AdminPage> = emptyList(),
    /** Which machine answers the admin site: this one, or the worker lock's holder (dev/appview-roles). */
    adminPlacement: AdminPlacement = AdminPlacement.HERE,
    /** The readiness check `/xrpc/_ready` answers; a ping of [db] in production. */
    readiness: Readiness = Readiness(db),
    /** Times requests into the metrics, when the metrics port is configured. */
    metrics: AppViewMetrics? = null,
    /** Today's date for club stats' periods (clubs/club-stats). */
    clock: Clock = Clock.System,
    /**
     * Whether this process serves clients, PDSes and space hosts (the `api` role, dev/appview-roles). A worker alone serves only the probes
     * and the admin site.
     */
    serveApi: Boolean = true,
    /** Which club handles are domains of their own (clubs/trail-stewards, `CLUB_HANDLE_DOMAINS`). */
    clubDomains: ClubDomains = ClubDomains(config.clubHandleDomains),
    /** The apps that wrote shared activities (feed/formy-activities); with none, each is "Another app". */
    formyClients: FormyClients? = null,
    /** Resizes images for the image routes' `size` (feed/photo-thumbnails); with none, `size` is ignored. */
    thumbnails: PublicThumbnails? = null,
) {
    // Labels from these sources apply to what's served; with none configured, none do.
    LabelSources.trusted = config.trustedLabelers
    // Which tracks rank their best laps, read when boards are (segments/lap-tracks).
    Tracks.rankedMeters = config.lapTrackRankedMeters
    installCallLogging()
    installNoIndex()
    metrics?.let { installRequestMetrics(it) }
    installRateLimits(config.rateLimits)
    installStatusPages()
    val admin = adminOAuth?.takeIf { config.admins.isNotEmpty() }?.let { AdminSite(config, db, it, adminPages, placement = adminPlacement) }
    routing {
        // Mounted beside the rest, outside its any-host CORS: no other origin may read an admin page (admin/admin-site).
        admin?.install(this)
        createChild(NonAdminSelector).apply {
            install(CORS) {
                // Any web client, ours or another, may call the AppView from the browser, never with credentials: signed-in calls carry a
                // service-auth token in Authorization, which no other page can get (dev/cross-origin-access). Ktor lets a browser keep
                // a preflight answer for a day.
                anyHost()
                allowMethod(HttpMethod.Get)
                allowMethod(HttpMethod.Post)
                allowHeader(HttpHeaders.Authorization)
                allowHeader(HttpHeaders.ContentType)
                allowHeader("atproto-proxy")
                allowHeader(ClientFeatures.HEADER)
                // The wait a 429 asks for, which the client's backoff reads.
                exposeHeader(HttpHeaders.RetryAfter)
            }
            readinessRoutes(readiness)
            if (serveApi)
                publicRoutes(
                    config,
                    db,
                    verifier,
                    pds,
                    streamSource,
                    signingKey,
                    syncer,
                    spaceBlobs,
                    mediaTokens,
                    ozone,
                    segmentJobs,
                    registrations,
                    clubs,
                    places,
                    clock,
                    clubDomains,
                    formyClients,
                    thumbnails,
                )
        }
    }
}

/** Every path but `/admin` and below, consuming nothing, so the routes inside keep their full paths. */
private object NonAdminSelector : RouteSelector() {
    override suspend fun evaluate(context: RoutingResolveContext, segmentIndex: Int): RouteSelectorEvaluation =
        if (context.segments.firstOrNull() == "admin") RouteSelectorEvaluation.FailedPath else RouteSelectorEvaluation.Transparent

    override fun toString() = "(not /admin)"
}

/** The XRPC API, well-known documents and image routes: everything clients call. */
@Suppress("LongParameterList")
private fun Route.publicRoutes(
    config: AppViewConfig,
    db: Database,
    verifier: ServiceAuthVerifier,
    pds: PdsLookup,
    streamSource: StreamSource,
    signingKey: AppViewSigningKey?,
    syncer: SpaceSyncer?,
    spaceBlobs: SpaceBlobs?,
    mediaTokens: PrivateMediaTokens?,
    ozone: OzoneClient?,
    segmentJobs: SegmentJobs,
    registrations: SyncRegistrations?,
    clubs: ClubDiscovery?,
    places: PlaceSearchViews,
    clock: Clock,
    clubDomains: ClubDomains,
    formyClients: FormyClients?,
    thumbnails: PublicThumbnails?,
) {
    wellKnownRoutes(config, signingKey)
    val avatars = AvatarUrls(config.publicUrl)
    val stewards = TrailStewardViews(db, ClubImageUrls(config.publicUrl), clubDomains, clock, AvatarUrls(config.publicUrl))
    val views = Views(db, avatars, MediaUrls(config.publicUrl, mediaTokens), formyClients, config::isForeignClient, clock, stewards)
    val streams = ActivityStreamsViews(db, streamSource)
    xrpcRoutes(
        views,
        GraphViews(db, avatars),
        ActorSearch(db, avatars),
        ActorTypeahead(db, avatars),
        streams,
        InviteViews(db, avatars, streams),
        SpaceAccess(db, Did(config.serviceDid)),
        verifier,
        verifier.forAudiences(setOf(config.managingAppService)),
    )
    val segmentViews = segmentViewsOf(db, avatars, config, stewards)
    segmentRoutes(segmentViews, verifier)
    linkPreviewRoutes(views, segmentViews, config.publicUrl, config.webOrigins.firstOrNull(), thumbnails)
    segmentCandidateRoutes(SegmentCandidateViews(db, config.segmentImporter, segmentJobs), verifier)
    boundaryCandidateRoutes(BoundaryCandidateStore(db, config.segmentImporter), verifier)
    val amenityCache = PlaceAmenityCache(clock)
    amenityRoutes(AmenityStore(db, config.segmentImporter, amenityCache, clock), AmenityViews(db, amenityCache), verifier)
    val clubViews = ClubViews(db, avatars, ClubImageUrls(config.publicUrl), Did(config.serviceDid), stewards)
    siteAndMentionRoutes(
        siteViewsOf(db, avatars, config, stewards, clock),
        segmentViews,
        db,
        avatars,
        ClubImageUrls(config.publicUrl),
        clubViews,
        clock,
        verifier,
    )
    routeRoutes(RouteViews(db, avatars, clock, config.segmentImporter), verifier)
    moderationRoutes(ModeratorSubjects(db, views, avatars, ozone, ModerationAccessLog(db)), verifier)
    spaceSyncRoutes(syncer, registrations, verifier, clubs)
    avatarRoutes(db, pds, thumbnails)
    mediaRoutes(db, pds, spaceBlobs, mediaTokens, thumbnails)
    val discussions = ClubDiscussionViews(db, views, avatars, MediaUrls(config.publicUrl, mediaTokens))
    val events =
        ClubEventViews(
            db,
            clubViews,
            views,
            avatars,
            CalendarFeedTokens(config.signingKey ?: CalendarFeedTokens.randomSecret()),
            config.publicUrl,
            clock,
        )
    val clubStats = ClubStatsViews(db, clubViews, avatars, clock)
    val clubGoals = ClubGoalViews(db, clubViews, clubStats, clock)
    clubRoutes(clubViews, clubStats, views, discussions, events, verifier, stewards, clubGoals)
    vouchRoutes(VouchViews(db, clubDomains, avatars, ClubImageUrls(config.publicUrl)), verifier)
    clubImageRoutes(db, spaceBlobs)
    placeRoutes(places, verifier)
    goalRoutes(GoalViews(db, clock, clubGoals), verifier)
}

private const val BYTES_PER_MB = 1024L * 1024
