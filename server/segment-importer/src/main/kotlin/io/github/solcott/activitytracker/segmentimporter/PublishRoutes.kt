@file:Suppress("MatchingDeclarationName") // The routes publish-sites publishes; RoutesResult is only what it returns.

package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.atproto.xrpc.XrpcClient
import io.github.solcott.activitytracker.atproto.xrpc.XrpcException
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.CheckRoutes
import io.github.solcott.activitytracker.lexicon.app.RouteRecord
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.atproto.GetRecord
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import kotlin.time.Clock
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonObject

/**
 * What a run publishing routes did: [created] new routes, [updated] ones rewritten in place, [unchanged] ones skipped, and [cragless] left
 * out because their crag isn't the importer's published site; [stoppedBy] is the error that ended the run early, if one did.
 */
internal data class RoutesResult(
    val created: List<String> = emptyList(),
    val updated: List<String> = emptyList(),
    val unchanged: List<String> = emptyList(),
    val cragless: List<String> = emptyList(),
    val stoppedBy: Exception? = null,
)

/**
 * Publishes the routes of [sites]' crags (climbing/route-records), after the crags: each crag's current CID comes from the service
 * account's repo, and a crag it doesn't hold (a duplicate left unpublished) leaves its routes out. Each page of [CheckRoutes.MAX_IDS]
 * routes is checked in one `importer.checkRoutes` call: a route it doesn't list is created under its id; one whose crag CID changed is
 * rewritten; any other is read back and rewritten, keeping its `createdAt`, only when what it says changed. Stops at the first failed call,
 * keeping what it did; running again carries on.
 */
internal suspend fun publishRoutes(clients: Clients, sites: List<SiteEntry>, clock: Clock = Clock.System): RoutesResult {
    val created = mutableListOf<String>()
    val updated = mutableListOf<String>()
    val unchanged = mutableListOf<String>()
    val cragless = mutableListOf<String>()
    val stoppedBy = stopOnError {
        val repo = clients.session.did()
        val routes = mutableListOf<Pair<StrongRef, RouteEntry>>()
        for (crag in sites.filter { it.kind == SiteKind.CRAG && !it.routes.isNullOrEmpty() }) {
            val ref = cragRef(clients.pds, repo, crag.id)
            if (ref == null) cragless += crag.routes.orEmpty().map { it.id } else crag.routes.orEmpty().forEach { routes += ref to it }
        }
        for (page in routes.chunked(CheckRoutes.MAX_IDS)) {
            val published =
                clients
                    .asImporter { clients.appView.procedure(CheckRoutes.method, CheckRoutes.Input(page.map { it.second.id })) }
                    .routes
                    .associateBy { it.id }
            val creates = mutableListOf<Draft>()
            val updates = mutableListOf<Draft>()
            for ((crag, route) in page) {
                val record = routeRecord(route, crag, clock)
                val known = published[route.id]
                when {
                    known == null -> creates += draft(route.id, record)
                    known.cragCid != crag.cid -> updates += draft(route.id, record)
                    else -> {
                        val held = heldRoute(clients.pds, repo, route.id)
                        val kept = record.copy(createdAt = held?.createdAt ?: record.createdAt)
                        if (held == kept) unchanged += route.id else updates += draft(route.id, kept)
                    }
                }
            }
            clients.writer.create(repo, creates) { draft, new -> if (new) created += draft.rkey else unchanged += draft.rkey }
            clients.writer.update(repo, updates)
            updated += updates.map { it.rkey }
        }
    }
    return RoutesResult(created, updated, unchanged, cragless, stoppedBy)
}

/** Prints what a run publishing [region]'s routes did; then throws what stopped it, if anything did. */
internal fun RoutesResult.report(region: String) {
    println(
        "Published ${created.size} routes for $region; ${updated.size} updated, ${unchanged.size} unchanged, " +
            "${cragless.size} left out with their crag unpublished",
    )
    stoppedBy?.let { throw it }
}

/** A strongRef to the crag [id] as [repo] holds it now, or null when it holds none. */
private suspend fun cragRef(pds: XrpcClient, repo: Did, id: String): StrongRef? =
    getRecord(pds, repo, Nsid.FEED_SITE, id)?.let { held -> held.cid?.let { StrongRef(held.uri, it) } }

/** The route [id] as [repo] holds it, or null when it holds none or none that reads as a route. */
private suspend fun heldRoute(pds: XrpcClient, repo: Did, id: String): RouteRecord? =
    getRecord(pds, repo, Nsid.FEED_ROUTE, id)?.value?.let(::decodeRoute)

private fun decodeRoute(value: JsonObject): RouteRecord? =
    try {
        AtJson.decodeFromJsonElement(RouteRecord.serializer(), value)
    } catch (_: SerializationException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }

private suspend fun getRecord(pds: XrpcClient, repo: Did, collection: String, rkey: String): GetRecord.Output? =
    try {
        pds.query(GetRecord.method, GetRecord.Params(repo.value, collection, rkey))
    } catch (e: XrpcException) {
        if (e.error != RECORD_NOT_FOUND) throw e
        null
    }

private fun draft(id: String, record: RouteRecord) =
    Draft(Nsid.FEED_ROUTE, id, AtJson.encodeToJsonElement(RouteRecord.serializer(), record))

/** [route] as a `feed.route` naming [crag], created now. */
private fun routeRecord(route: RouteEntry, crag: StrongRef, clock: Clock): RouteRecord =
    RouteRecord(
        crag = crag,
        name = route.name,
        style = route.style,
        source = route.source,
        license = route.license,
        createdAt = clock.now(),
        grade = route.grade,
        gradeSystem = route.gradeSystem,
        length = route.length,
        pitches = route.pitches,
        lat = route.lat,
        lng = route.lon,
        credit = route.credit,
    )
