package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.CheckSites
import io.github.solcott.activitytracker.lexicon.app.DiveSitePosition
import io.github.solcott.activitytracker.lexicon.app.SegmentCandidates
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteRecord
import io.github.solcott.activitytracker.lexicon.app.isWater
import io.github.solcott.activitytracker.lexicon.app.withLocation
import java.io.File
import kotlin.time.Clock
import kotlinx.coroutines.flow.asFlow
import kotlinx.serialization.json.JsonElement

/**
 * Publishes a sites file's [sites] (sites/site-import): each one `importer.checkSites` finds no live site of its kind within its kind's
 * duplicate distance of becomes a `feed.site` of its kind in the service account's repo, keyed by its id, through [Clients.writer]. Each
 * page of [SegmentCandidates.MAX_BATCH] is checked in one call per kind. A key the repo already holds is never written again, so a
 * published site is never doubled, moved or renamed, and nothing is ever deleted; the importer's own live site is the duplicate the check
 * finds for it, which counts as already published, its `feed.diveSite` not yet moved too (sites/site-moves). Stops at the first failed
 * call, keeping what it did; running again carries on.
 */
internal suspend fun publishSites(clients: Clients, sites: List<SiteEntry>, clock: Clock = Clock.System): PublishResult =
    publishPages(
        clients,
        Nsid.SITE_COLLECTIONS,
        sites.chunked(SegmentCandidates.MAX_BATCH).asFlow(),
        { checkSites(clients, it) },
    ) {
        siteRecord(it, clock)
    }

/**
 * Each of [page]'s sites with the live sites it duplicates (the importer's own for it when already published); one call for each kind on
 * the page.
 */
private suspend fun checkSites(clients: Clients, page: List<SiteEntry>): List<Checked<SiteEntry>> {
    val checks =
        page
            .groupBy { it.kind }
            .flatMap { (kind, sites) ->
                clients
                    .asImporter {
                        clients.appView.procedure(
                            CheckSites.method,
                            CheckSites.Input(kind = kind, sites = sites.map { DiveSitePosition(it.id, lat = it.lat, lng = it.lon) }),
                        )
                    }
                    .sites
            }
            .associateBy { it.id }
    // Sites aren't staged, so a site the check leaves out duplicates nothing and is published.
    return page.map { Checked(it.id, it, checks[it.id]?.duplicates.orEmpty()) }
}

/** [site] as a `feed.site` record of its kind created now. */
private fun siteRecord(site: SiteEntry, clock: Clock): JsonElement =
    AtJson.encodeToJsonElement(
        SiteRecord.serializer(),
        SiteRecord(
                kind = site.kind,
                name = site.name,
                lat = site.lat,
                lng = site.lon,
                radius = site.radius,
                source = site.source,
                license = site.license,
                createdAt = clock.now(),
                elevation = site.elevation,
                attribution = site.attribution,
                diveType = site.diveType,
                access = site.access,
                climbing = site.climbing.takeIf { site.kind == SiteKind.CRAG },
                water = site.water.takeIf { SiteKind.isWater(site.kind) },
                venue = site.venue.takeIf { site.kind == SiteKind.VENUE },
            )
            .withLocation(),
    )

/** Publishes the sites in [file], then their crags' routes, printing what happened; throws what stopped it, after the summary. */
internal suspend fun publishSitesFile(clients: Clients, file: File) {
    val sites = file.bufferedReader().useLines { readSites(it) }
    publishSites(clients, sites.sites).report(sites.region, "sites", liveWhat = "site", countGone = false)
    publishRoutes(clients, sites.sites).report(sites.region)
}
