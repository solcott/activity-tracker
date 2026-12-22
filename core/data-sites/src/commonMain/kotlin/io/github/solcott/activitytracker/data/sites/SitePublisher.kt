package io.github.solcott.activitytracker.data.sites

import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.data.activity.OutboxProcessor
import io.github.solcott.activitytracker.data.activity.OutboxWriter
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.Tid
import io.github.solcott.activitytracker.lexicon.app.SegmentSource
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteRecord
import io.github.solcott.activitytracker.lexicon.app.SiteWater
import io.github.solcott.activitytracker.lexicon.app.isWater
import io.github.solcott.activitytracker.lexicon.app.radiusOf
import io.github.solcott.activitytracker.lexicon.app.withLocation
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import kotlin.time.Clock

/**
 * Publishes the signed-in athlete's sites (sites/site-creation): a public `feed.site` of its kind in their repo, queued through the outbox
 * like any record. Callers check the position first ([SiteRepository.check]); the AppView derives its status once it indexes it.
 */
@SingleIn(SessionScope::class)
@Inject
class SitePublisher(
    private val clients: SessionClients,
    private val writer: OutboxWriter,
    private val outbox: OutboxProcessor,
    private val sites: SiteRepository,
    private val clock: Clock,
) {
    /**
     * Queues a site of [kind] named [name] centred on ([lat], [lng]) in 1e-7 degrees with [radius] meters, placed from [dive], under
     * [LICENSE], naming [derivedFrom] only when given (the caller passes it only for a dive whose Map category is public), with a water
     * spot's [water] details (sites/water-spots), and sends it if it can. Returns its URI.
     */
    @Suppress("LongParameterList") // The record's fields.
    suspend fun create(
        dive: AtUri,
        name: String,
        lat: Int,
        lng: Int,
        radius: Int,
        derivedFrom: StrongRef? = null,
        kind: String = SiteKind.DIVE,
        water: SiteWater? = null,
    ): AtUri {
        val rkey = Tid.next(clock)
        val bounds = requireNotNull(SiteKind.radiusOf(kind)) { "Not a kind this app knows: $kind" }
        val record =
            SiteRecord(
                    kind = kind,
                    name = name.trim(),
                    lat = lat,
                    lng = lng,
                    radius = radius.coerceIn(bounds.min, bounds.max),
                    source = SegmentSource.ATHLETE,
                    license = LICENSE,
                    createdAt = clock.now(),
                    derivedFrom = derivedFrom,
                    water = water?.takeIf { SiteKind.isWater(kind) },
                )
                .withLocation()
        writer.put(Nsid.FEED_SITE, rkey, SiteRecord.serializer(), record)
        sites.markCreated(dive)
        outbox.drain()
        return AtUri.of(clients.did, Nsid.FEED_SITE, rkey)
    }

    companion object {
        /** The licence of sites athletes place: public domain, so anyone may reuse the position. */
        const val LICENSE = "CC0-1.0"
    }
}
