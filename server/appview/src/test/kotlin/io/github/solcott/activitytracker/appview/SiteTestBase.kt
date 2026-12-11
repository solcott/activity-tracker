package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.api.SpaceBlobs
import io.github.solcott.activitytracker.appview.db.SiteVisits
import io.github.solcott.activitytracker.appview.db.Sites
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.segments.SegmentMatcher
import io.github.solcott.activitytracker.atproto.xrpc.XrpcBytes
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.ktor.client.HttpClient
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import kotlin.math.roundToInt
import kotlin.time.Clock
import kotlin.time.Duration
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.KSerializer
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update

/** Shared setup for the dive-site tests: sites and dives laid out in meters east and north of the segment tests' origin. */
open class SiteTestBase : SegmentTestBase() {
    protected fun siteUri(rkey: String, did: String = alice) = "at://$did/${Nsid.FEED_DIVE_SITE}/$rkey"

    @Suppress("LongParameterList")
    protected fun siteJson(
        east: Double = 0.0,
        north: Double = 0.0,
        radius: Int = 100,
        name: String = "Blue Hole",
        source: String = "athlete",
    ): String {
        val p = at(east, north)
        return """{"name":"$name","lat":${(p.lat * 1e7).roundToInt()},"lng":${(p.lng * 1e7).roundToInt()},"radius":$radius,""" +
            """"source":"$source","license":"CC0-1.0","createdAt":"2026-10-01T00:00:00Z"}"""
    }

    @Suppress("LongParameterList")
    protected fun site(
        rkey: String,
        east: Double = 0.0,
        north: Double = 0.0,
        radius: Int = 100,
        did: String = alice,
        name: String = "Blue Hole",
    ) = commit(did, Nsid.FEED_DIVE_SITE, rkey, siteJson(east, north, radius, name))

    /** [did]'s dive [rkey] at [tier], with [dive] as its summary's JSON fields (no summary when empty) and [extra] as the record's. */
    @Suppress("LongParameterList")
    protected fun dive(
        rkey: String,
        tier: String = Visibility.PUBLIC,
        did: String = alice,
        subSport: String? = null,
        dive: String = """"maxDepth":1800,"minTemperature":260,"visibility":1500""",
        extra: String = "",
        startedAt: String = "2026-08-05T09:00:00Z",
    ) =
        activity(
            rkey,
            tier,
            sport = "dive",
            subSport = subSport,
            did = did,
            extra = (if (dive.isEmpty()) "" else """"dive":{$dive},""") + extra,
            startedAt = startedAt,
        )

    /** [did]'s dive [rkey] with matching on and a segment track whose entry is [east], [north]: one surface fix. */
    @Suppress("LongParameterList")
    protected fun diveAt(
        rkey: String,
        east: Double = 0.0,
        north: Double = 0.0,
        did: String = alice,
        tier: String = Visibility.PUBLIC,
        extra: String = "",
        dive: String = """"maxDepth":1800,"minTemperature":260,"visibility":1500""",
        startedAt: String = "2026-08-05T09:00:00Z",
    ) {
        matching(true, did)
        dive(rkey, tier, did, dive = dive, extra = extra, startedAt = startedAt)
        track(rkey, listOf(listOf(east to north)), did)
    }

    /** POSTs [body] to the procedure [nsid] as [viewer] (none when null): its response, and its output when it answered 200. */
    protected suspend fun <I, O> HttpClient.procedure(
        nsid: String,
        input: KSerializer<I>,
        body: I,
        output: KSerializer<O>,
        viewer: String?,
    ): Pair<HttpResponse, O?> {
        val response =
            post("/xrpc/$nsid") {
                viewer?.let { header(HttpHeaders.Authorization, "Bearer ${keys.getValue(it).serviceJwt(it, service, nsid)}") }
                contentType(ContentType.Application.Json)
                setBody(AtJson.encodeToString(input, body))
            }
        val text = response.bodyAsText()
        return response to if (response.status == HttpStatusCode.OK) AtJson.decodeFromString(output, text) else null
    }

    protected fun siteStatus(uri: String): String? = runBlocking {
        db.tx { Sites.selectAll().where { Sites.uri eq uri }.firstOrNull()?.get(Sites.status) }
    }

    protected fun duplicateOf(uri: String): String? = runBlocking {
        db.tx { Sites.selectAll().where { Sites.uri eq uri }.firstOrNull()?.get(Sites.duplicateOf) }
    }

    protected fun setSiteStatus(uri: String, status: String) = runBlocking {
        db.tx { Sites.update({ Sites.uri eq uri }) { it[Sites.status] = status } }
    }

    protected data class Visit(val activity: String, val site: String, val visibility: String, val diveTier: String)

    protected fun visits(): List<Visit> = runBlocking {
        db.tx {
            SiteVisits.selectAll().orderBy(SiteVisits.activityUri to SortOrder.ASC).map {
                Visit(
                    it[SiteVisits.activityUri],
                    it[SiteVisits.siteUri],
                    it[SiteVisits.visibility],
                    it[SiteVisits.diveTier],
                )
            }
        }
    }

    /**
     * A matcher whose clock is [ahead] of now, needing [athletes] distinct divers to promote a site, with [segmentImporter] as importer.
     */
    protected fun matcherAt(
        ahead: Duration = Duration.ZERO,
        athletes: Int = SegmentMatcher.DEFAULT_ACTIVE_ATHLETES,
        segmentImporter: Did? = null,
    ) =
        SegmentMatcher(
            db,
            indexer.segmentJobs,
            SpaceBlobs { _, _, cid -> blobs[cid]?.let { XrpcBytes(it, "application/json") } },
            clock =
                object : Clock {
                    override fun now() = Clock.System.now() + ahead
                },
            activeAthletes = athletes,
            segmentImporter = segmentImporter,
        )
}
