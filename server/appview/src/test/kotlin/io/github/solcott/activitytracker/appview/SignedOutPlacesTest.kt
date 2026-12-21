package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.index.JetstreamEvent
import io.github.solcott.activitytracker.appview.labels.LabelStore
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.XrpcQuery
import io.github.solcott.activitytracker.lexicon.app.GetPath
import io.github.solcott.activitytracker.lexicon.app.GetPathConditions
import io.github.solcott.activitytracker.lexicon.app.GetPlaceAmenities
import io.github.solcott.activitytracker.lexicon.app.GetSegment
import io.github.solcott.activitytracker.lexicon.app.GetTrailPhotos
import io.ktor.client.HttpClient
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.runBlocking

/**
 * What a signed-out segment or trail page is served (segments/signed-out-segment-pages): every query it calls answers as for a missing
 * place when the place's creator was taken down or isn't served, or, for a segment, opted out of being shown signed out, and serves it
 * otherwise.
 */
class SignedOutPlacesTest : SegmentTestBase() {
    private val labeler = "did:plc:labeler"
    private val seg
        get() = segmentUri("3ks", carol)

    private val trailUri
        get() = "at://$importer/${Nsid.FEED_PATH}/anns"

    /** A trail along the segment's line: only the segment importer's paths are indexed (segments/segment-paths). */
    private fun trail() =
        commit(
            importer,
            Nsid.FEED_PATH,
            "anns",
            """{"name":"Ann's","kind":"trail","lines":["${lineOf(straight)}"],"source":"osm","license":"ODbL-1.0",""" +
                """"createdAt":"2026-10-01T00:00:00Z"}""",
        )

    /** Both creators' profiles, [extra] added to each. */
    private fun profiles(extra: String = "") =
        listOf(carol, importer).forEach { commit(it, Nsid.ACTOR_PROFILE, "self", """{"displayName":"c"$extra}""") }

    private fun labelBoth(seq: Long, neg: Boolean) = runBlocking {
        val cts = if (neg) "2026-10-21T11:00:00Z" else "2026-10-21T10:00:00Z"
        LabelStore(db, labeler, null)
            .apply(
                labeler,
                seq,
                listOf(carol, importer).map { testLabel(labeler, it, "!takedown", cts = cts, extra = labelExtras(neg, null)) },
            )
    }

    private val queries: List<Pair<XrpcQuery<*, *>, Map<String, String>>>
        get() =
            listOf(
                GetSegment.method to mapOf("uri" to seg),
                GetPath.method to mapOf("uri" to trailUri),
                GetPathConditions.method to mapOf("path" to trailUri),
                GetTrailPhotos.method to mapOf("path" to trailUri),
                GetTrailPhotos.method to mapOf("segment" to seg),
                GetPlaceAmenities.method to mapOf("subject" to seg),
                GetPlaceAmenities.method to mapOf("subject" to trailUri),
            )

    /** Each query's status for [viewer], by its NSID and parameter. */
    private suspend fun HttpClient.statuses(viewer: String?) = queries.associate { (method, query) ->
        "${method.nsid} $query" to xrpc(method, query, viewer).status
    }

    /** Every query answers [viewer] as served or missing: the segment's as [segment] says, the trail's as [trail] does. */
    private suspend fun HttpClient.assertServed(viewer: String?, segment: Boolean, why: String, trail: Boolean = segment) {
        fun want(served: Boolean) = if (served) HttpStatusCode.OK else HttpStatusCode.BadRequest
        val wanted = queries.associate { (method, query) ->
            "${method.nsid} $query" to want(if (trailUri in query.values) trail else segment)
        }
        assertEquals(wanted, statuses(viewer), why)
    }

    @Test
    fun aPlaceWhoseCreatorCantBeShownSignedOutAnswersAsMissing() = testApplication {
        application { appView(config.copy(labeler = AppViewConfig.Labeler(labeler, "http://labeler.test")), db, verifier) }
        startApplication()
        profiles()
        segment("3ks", did = carol)
        trail()
        client.assertServed(null, segment = true, "a Public place")

        profiles(""","hideWhenSignedOut":true""")
        // A trail is the importer's, a service rather than an athlete, so it is the same for every viewer (pathServed) and its opt-out is
        // moot.
        client.assertServed(null, segment = false, "opted out", trail = true)
        client.assertServed(alice, segment = true, "signed in, nothing changes")
        profiles()

        labelBoth(1, neg = false)
        client.assertServed(null, segment = false, "taken down")
        labelBoth(2, neg = true)
        client.assertServed(null, segment = true, "the take-down lifted")

        runBlocking {
            for (did in listOf(carol, importer)) indexer.handle(
                JetstreamEvent.Account(
                    did,
                    "2026-10-21T12:00:00.000000Z",
                    account = JetstreamEvent.Account.Body(did, false, "deactivated"),
                ),
            )
        }
        client.assertServed(null, segment = false, "not served")
    }
}
