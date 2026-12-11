@file:Suppress("MatchingDeclarationName") // The move-sites command; MoveSitesResult is only what it returns.

package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.DiveSiteRecord
import io.github.solcott.activitytracker.lexicon.app.SiteRecord
import io.github.solcott.activitytracker.lexicon.app.decodeAsSiteOrNull

/**
 * What a `move-sites` run did: the rkeys it [moved], the dive sites it only deleted because a `feed.site` already holds their rkey
 * ([skipped]: moved before, the delete not yet sent), how many `feed.site`s the repo held before the run ([alreadySites]), the dive sites
 * that didn't decode and were left ([unreadable]), and the error that ended it early, if one did.
 */
internal data class MoveSitesResult(
    val moved: List<String> = emptyList(),
    val skipped: List<String> = emptyList(),
    val alreadySites: Int = 0,
    val unreadable: List<String> = emptyList(),
    val stoppedBy: Exception? = null,
)

/**
 * Moves every `feed.diveSite` in the service account's repo to a `feed.site` of kind dive under the same rkey (sites/site-moves), a page of
 * `listRecords` at a time, each move one create and one delete in the same commit through [Clients.writer]. A dive site whose rkey already
 * holds a `feed.site` is only deleted, the move's second half, leaving the site as it is, so running it again moves nothing twice. Stops at
 * the first failed call, keeping what it did; running again carries on.
 */
internal suspend fun moveSites(clients: Clients): MoveSitesResult {
    val moved = mutableListOf<String>()
    val skipped = mutableListOf<String>()
    val unreadable = mutableListOf<String>()
    var alreadySites = 0
    val stoppedBy = stopOnError {
        val repo = clients.session.did()
        val sites = mutableSetOf<String>()
        listedRecords(clients, repo.value, Nsid.FEED_SITE).collect { page -> page.forEach { it.uri.rkey?.let(sites::add) } }
        alreadySites = sites.size
        listedRecords(clients, repo.value, Nsid.FEED_DIVE_SITE).collect { page ->
            val held = mutableListOf<String>()
            val drafts = page.mapNotNull { listed ->
                val rkey = listed.uri.rkey ?: return@mapNotNull null
                if (rkey in sites) {
                    held += rkey
                    return@mapNotNull null
                }
                val site = DiveSiteRecord.decodeAsSiteOrNull(listed.value)
                if (site == null) {
                    unreadable += rkey
                    return@mapNotNull null
                }
                Draft(Nsid.FEED_SITE, rkey, AtJson.encodeToJsonElement(SiteRecord.serializer(), site))
            }
            clients.writer.move(repo, Nsid.FEED_DIVE_SITE, drafts)
            moved += drafts.map { it.rkey }
            // Moved before, but the dive site's delete never went: the move's second half alone.
            clients.writer.delete(repo, Nsid.FEED_DIVE_SITE, held)
            skipped += held
        }
    }
    return MoveSitesResult(moved, skipped, alreadySites, unreadable, stoppedBy)
}

/** Moves the service account's dive sites, printing what happened; throws what stopped it, after the summary. */
internal suspend fun moveSitesAll(clients: Clients) {
    val result = moveSites(clients)
    for (rkey in result.skipped) println("A site already holds this key, dive site deleted: $rkey")
    for (rkey in result.unreadable) println("Not a dive site this importer can read, left: $rkey")
    println("Moved ${result.moved.size} dive sites to sites; ${result.alreadySites} already sites")
    result.stoppedBy?.let { throw it }
}
