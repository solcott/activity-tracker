package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.api.AvatarUrls
import io.github.solcott.activitytracker.appview.api.ClubImageUrls
import io.github.solcott.activitytracker.appview.api.ClubViews
import io.github.solcott.activitytracker.appview.api.Inbox
import io.github.solcott.activitytracker.appview.api.MediaUrls
import io.github.solcott.activitytracker.appview.api.MentionSuggestions
import io.github.solcott.activitytracker.appview.api.SegmentViews
import io.github.solcott.activitytracker.appview.api.SiteViews
import io.github.solcott.activitytracker.appview.api.TrailStewardViews
import io.github.solcott.activitytracker.appview.api.inboxRoutes
import io.github.solcott.activitytracker.appview.api.mentionRoutes
import io.github.solcott.activitytracker.appview.api.siteRoutes
import io.github.solcott.activitytracker.appview.auth.ServiceAuthVerifier
import io.github.solcott.activitytracker.appview.ops.WorkerKind
import io.github.solcott.activitytracker.appview.ops.WorkerNames
import io.github.solcott.activitytracker.appview.ops.WorkerSupervisor
import io.github.solcott.activitytracker.appview.segments.GaugePoller
import io.github.solcott.activitytracker.appview.segments.OfficialStatusPoller
import io.github.solcott.activitytracker.appview.segments.SiteClosurePoller
import io.github.solcott.activitytracker.traildatasets.StatusDatasets
import io.ktor.client.HttpClient
import io.ktor.server.routing.Route
import java.io.File
import kotlin.time.Clock
import org.jetbrains.exposed.v1.jdbc.Database

/**
 * Land managers' live trail status (segments/official-trail-status) and agencies' site closures (sites/crags), both from the mapping files
 * the operator configured; disabled without them.
 */
internal fun startStatusPollers(supervisor: WorkerSupervisor, trailDatasetsDir: String?, db: Database, http: HttpClient) {
    val registry = supervisor.registry
    val mappings = trailDatasetsDir?.let { StatusDatasets.read(File(it)) }
    if (mappings == null) {
        registry.disabled(WorkerNames.OFFICIAL_STATUS, WorkerKind.LOOP, "TRAIL_DATASETS_DIR is not set")
        registry.disabled(WorkerNames.SITE_CLOSURES, WorkerKind.LOOP, "TRAIL_DATASETS_DIR is not set")
        return
    }
    val officialStatus = OfficialStatusPoller(db, http, mappings)
    supervisor.loop(WorkerNames.OFFICIAL_STATUS) { officialStatus.run(it) }
    val siteClosures = SiteClosurePoller(db, http, mappings)
    supervisor.loop(WorkerNames.SITE_CLOSURES) { siteClosures.run(it) }
}

/**
 * River sections' USGS flow gauges (segments/whitewater-sections), always on: with no indexed `river` path linking a gauge it polls
 * nothing.
 */
internal fun startGaugePoller(supervisor: WorkerSupervisor, usgs: AppViewConfig.UsgsWater, db: Database, http: HttpClient) {
    val gauges = GaugePoller(db, http, usgs.url, usgs.apiKey)
    supervisor.loop(WorkerNames.RIVER_GAUGES) { gauges.run(it) }
}

/** The segment routes' views, with report photos linked through the media redirect and trails' stewards. */
internal fun segmentViewsOf(db: Database, avatars: AvatarUrls, config: AppViewConfig, stewards: TrailStewardViews) =
    SegmentViews(
        db,
        avatars,
        segmentImporter = config.segmentImporter,
        names = config.segmentNames,
        trailDetails = config.trailDetails,
        activeAthletes = config.segmentActiveAthletes,
        media = MediaUrls(config.publicUrl),
        stewards = stewards,
    )

/** The site routes' views, with crag report photos linked through the media redirect and crags' stewards (sites/crags). */
internal fun siteViewsOf(db: Database, avatars: AvatarUrls, config: AppViewConfig, stewards: TrailStewardViews, clock: Clock) =
    SiteViews(
        db,
        avatars,
        clock = clock,
        segmentImporter = config.segmentImporter,
        names = config.segmentNames,
        media = MediaUrls(config.publicUrl),
        stewards = stewards,
    )

/** The sites, what an @ suggests, which are people and the places of both kinds of views, and the Inbox that mentions reach. */
@Suppress("LongParameterList") // The views the suggestions are made of, and what the Inbox reads with.
internal fun Route.siteAndMentionRoutes(
    sites: SiteViews,
    segments: SegmentViews,
    db: Database,
    avatars: AvatarUrls,
    clubImages: ClubImageUrls,
    clubs: ClubViews,
    clock: Clock,
    verifier: ServiceAuthVerifier,
) {
    siteRoutes(sites, verifier)
    mentionRoutes(MentionSuggestions(db, avatars, segments, sites), verifier)
    inboxRoutes(Inbox(db, avatars, clubImages, clubs, clock), verifier)
}
