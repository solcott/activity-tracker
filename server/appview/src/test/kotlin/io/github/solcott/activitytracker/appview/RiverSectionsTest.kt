package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.db.Amenities
import io.github.solcott.activitytracker.appview.db.Paths
import io.github.solcott.activitytracker.appview.db.RiverGaugeReadings
import io.github.solcott.activitytracker.appview.db.RiverGauges
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.segments.GaugePoller
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.AmenityKind
import io.github.solcott.activitytracker.lexicon.app.GetPath
import io.github.solcott.activitytracker.lexicon.app.GetPaths
import io.github.solcott.activitytracker.lexicon.app.PathKind
import io.github.solcott.activitytracker.lexicon.app.RiverTrend
import io.github.solcott.activitytracker.lexicon.app.RiverView
import io.github.solcott.activitytracker.location.SegmentCells
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respondError
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll

/** Whitewater sections as `river` paths and their gauges' flow in the path view (segments/whitewater-sections). */
class RiverSectionsTest : SegmentTestBase() {
    /** Westwater Canyon: 17 km running north from the origin. */
    private val westwater = listOf(0.0 to 0.0, 0.0 to 17_000.0)
    private val gauge = "USGS-09163500"

    private fun pathUri(rkey: String) = "at://$importer/${Nsid.FEED_PATH}/$rkey"

    /** Publishes a path from the importer's repo, its `river` JSON as given. */
    private fun section(
        rkey: String = "westwater",
        kind: String = PathKind.RIVER,
        sports: String = "\"paddle\"",
        river: String? = """{"usgsSite":"$gauge","runnableFromLps":42475,"runnableToLps":339802}""",
    ) =
        commit(
            importer,
            Nsid.FEED_PATH,
            rkey,
            """{"name":"Westwater Canyon","kind":"$kind","lines":["${lineOf(westwater)}"],"source":"osm","license":"ODbL-1.0",""" +
                """"sports":[$sports],${river?.let { "\"river\":$it," }.orEmpty()}"createdAt":"2026-10-01T00:00:00Z"}""",
        )

    private fun stored(rkey: String = "westwater") = runBlocking {
        db.tx {
            Paths.selectAll()
                .where { Paths.uri eq pathUri(rkey) }
                .single()
                .let {
                    listOf(it[Paths.sports], it[Paths.riverUsgsSite], it[Paths.riverRunnableFromLps], it[Paths.riverRunnableToLps])
                }
        }
    }

    /** A reading of [cfs] observed [ago] before now; the gauge named [name] when given. */
    private fun reading(cfs: Int, ago: Duration, site: String = gauge) = runBlocking {
        db.tx {
            RiverGaugeReadings.insert {
                it[usgsSite] = site
                it[observedAt] = (Clock.System.now() - ago).toEpochMilliseconds()
                it[flowLps] = (cfs * GaugePoller.LITRES_PER_CUBIC_FOOT).roundToLong()
            }
        }
    }

    private fun named(name: String, site: String = gauge) = runBlocking {
        db.tx {
            RiverGauges.insert {
                it[usgsSite] = site
                it[RiverGauges.name] = name
                it[nameReadAt] = Clock.System.now().toEpochMilliseconds()
                it[nextPollAt] = Clock.System.now().toEpochMilliseconds()
            }
        }
    }

    /** A [kind] amenity keyed [key] at [east], [north] metres from the origin. */
    private fun rapid(key: String, east: Double, north: Double, kind: String = AmenityKind.RAPID) = runBlocking {
        val point = at(east, north)
        db.tx {
            Amenities.insert {
                it[dataset] = "osm-us-utah"
                it[revision] = "r1"
                it[Amenities.key] = key
                it[Amenities.kind] = kind
                it[latE7] = (point.lat * 1e7).roundToInt()
                it[lngE7] = (point.lng * 1e7).roundToInt()
                it[cell] = SegmentCells.cellOf(point.lat, point.lng)
                it[dataSource] = "OpenStreetMap"
                it[license] = "ODbL-1.0"
                it[importedAt] = 0L
            }
        }
    }

    private suspend fun HttpClient.river(viewer: String? = carol) =
        xrpcOk(GetPath.method, mapOf("uri" to pathUri("westwater")), viewer).path.river

    @Test
    fun sectionIndexed() = testApplication {
        application { appView(config, db, verifier) }
        section(sports = """"paddle","ride"""")
        assertEquals(listOf("paddle", gauge, 42_475L, 339_802L), stored(), "open to paddle alone, whatever the record says")
        assertEquals(PathKind.RIVER, client.xrpcOk(GetPath.method, mapOf("uri" to pathUri("westwater")), carol).path.kind)
    }

    @Test
    fun classAndHardestRapidAreServed() = testApplication {
        application { appView(config, db, verifier) }
        commit(
            importer,
            Nsid.FEED_PATH,
            "westwater",
            """{"name":"Westwater Canyon","kind":"river","lines":["${lineOf(westwater)}"],"source":"osm","license":"ODbL-1.0",""" +
                """"sports":["paddle"],"trail":{"whitewaterClass":3,"whitewaterHardest":4},"createdAt":"2026-10-01T00:00:00Z"}""",
        )
        val trail = client.xrpcOk(GetPath.method, mapOf("uri" to pathUri("westwater")), carol).path.trail
        assertEquals(3, trail?.whitewaterClass)
        assertEquals(4, trail?.whitewaterHardest)
        // A hardest rapid no harder than the class isn't one (segments/trail-attributes).
        commit(
            importer,
            Nsid.FEED_PATH,
            "westwater",
            """{"name":"Westwater Canyon","kind":"river","lines":["${lineOf(westwater)}"],"source":"osm","license":"ODbL-1.0",""" +
                """"sports":["paddle"],"trail":{"whitewaterClass":3,"whitewaterHardest":3},"createdAt":"2026-10-01T00:00:00Z"}""",
        )
        val same = client.xrpcOk(GetPath.method, mapOf("uri" to pathUri("westwater")), carol).path.trail
        assertEquals(3, same?.whitewaterClass)
        assertEquals(null, same?.whitewaterHardest)
    }

    @Test
    fun rangeChanged() = testApplication {
        application { appView(config, db, verifier) }
        section()
        section(river = """{"usgsSite":"$gauge","runnableFromLps":42475,"runnableToLps":396436}""")
        assertEquals(listOf("paddle", gauge, 42_475L, 396_436L), stored())
        section(river = """{"usgsSite":"$gauge","runnableFromLps":84950,"runnableToLps":42475}""")
        assertEquals(listOf("paddle", gauge, null, null), stored(), "an upside-down range is no range, the gauge kept")
        section(river = null)
        assertEquals(listOf("paddle", null, null, null), stored(), "dropping the gauge clears it")
        assertNull(client.river()!!.usgsSite, "still a river, with no gauge")
        section(kind = PathKind.TRAIL)
        assertEquals(listOf("paddle", null, null, null), stored(), "a trail keeps no gauge")
    }

    @Test
    fun noGauge() = testApplication {
        application { appView(config, db, verifier) }
        section(river = null)
        rapid("n1", 20.0, 3000.0)
        val river = client.river()!!
        assertNull(river.usgsSite)
        assertEquals(1, river.rapidCount)
        assertEquals(
            RiverView(),
            client.xrpcOk(GetPaths.method, mapOf("uris" to pathUri("westwater"))).paths.single().river,
            "an empty view on lists",
        )
        section(kind = PathKind.TRAIL, river = null)
        assertNull(client.river(), "a trail has none")
    }

    @Test
    fun aPathOfAnUnknownKindIsStillSkipped() = testApplication {
        application { appView(config, db, verifier) }
        section(rkey = "lake", kind = "lake")
        assertEquals("NotFound", client.xrpcError(GetPath.method, mapOf("uri" to pathUri("lake")), viewer = carol))
    }

    @Test
    fun signedOut() = testApplication {
        application { appView(config, db, verifier) }
        section()
        named("COLORADO RIVER NEAR COLORADO- UTAH STATE LINE")
        reading(4860, 25.minutes)
        val river = client.river(viewer = null)!!
        assertEquals(gauge, river.usgsSite)
        assertEquals("COLORADO RIVER NEAR COLORADO- UTAH STATE LINE", river.gaugeName)
        assertEquals(42_475 to 339_802, river.runnableFromLps to river.runnableToLps)
        assertEquals((4860 * GaugePoller.LITRES_PER_CUBIC_FOOT).roundToInt(), river.flowLps)
        assertEquals(
            river.copy(rapidCount = null),
            client.xrpcOk(GetPaths.method, mapOf("uris" to pathUri("westwater"))).paths.single().river,
        )
        assertEquals(river, client.river(viewer = carol), "the same for every viewer")
    }

    @Test
    fun notReadYet() = testApplication {
        application { appView(config, db, verifier) }
        section()
        val river = client.river()!!
        assertEquals(gauge, river.usgsSite)
        assertEquals(42_475 to 339_802, river.runnableFromLps to river.runnableToLps)
        assertNull(river.gaugeName)
        assertNull(river.flowLps)
        assertNull(river.observedAt)
        assertNull(river.trend)
    }

    @Test
    fun releaseFromADam() = testApplication {
        application { appView(config, db, verifier) }
        section()
        reading(3960, 6.hours)
        reading(4200, 3.hours)
        reading(4860, 5.minutes)
        assertEquals(RiverTrend.RISING, client.river()!!.trend)
    }

    @Test
    fun fallingAndSteady() = testApplication {
        application { appView(config, db, verifier) }
        section()
        reading(4860, 7.hours)
        reading(4500, 6.hours)
        reading(4400, 1.hours)
        assertEquals(RiverTrend.STEADY, client.river()!!.trend, "within 10% of the reading nearest six hours before")
        reading(4000, 5.minutes)
        assertEquals(RiverTrend.FALLING, client.river()!!.trend)
    }

    @Test
    fun oneReading() = testApplication {
        application { appView(config, db, verifier) }
        section()
        reading(1810, 8.hours)
        reading(4860, 5.minutes)
        val river = client.river()!!
        assertEquals((4860 * GaugePoller.LITRES_PER_CUBIC_FOOT).roundToInt(), river.flowLps)
        assertNull(river.trend, "one reading in the last six hours")
    }

    @Test
    fun aReadingPastADayIsNotServed() = testApplication {
        application { appView(config, db, verifier) }
        section()
        reading(4860, 25.hours)
        assertNull(client.river()!!.flowLps)
    }

    @Test
    fun getPathCountsTheRapidsAlongIt() = testApplication {
        application { appView(config, db, verifier) }
        section()
        rapid("n1", 20.0, 3000.0)
        rapid("n2", -60.0, 9000.0)
        rapid("n3", 400.0, 12_000.0)
        rapid("n4", 10.0, 0.0, kind = AmenityKind.PUT_IN)
        assertEquals(2, client.river()!!.rapidCount, "two rapids within 150 m; one too far off; a put-in isn't a rapid")
        assertNull(client.xrpcOk(GetPaths.method, mapOf("uris" to pathUri("westwater"))).paths.single().river!!.rapidCount, "getPath only")
    }

    @Test
    fun openingASection() = testApplication {
        val requests = mutableListOf<HttpRequestData>()
        val usgs =
            HttpClient(
                MockEngine { request ->
                    requests += request
                    respondError(HttpStatusCode.InternalServerError)
                },
            )
        // The worker exists, but nothing a viewer does reaches it.
        GaugePoller(db, usgs, "https://usgs.example/ogcapi/v1", pause = {})
        application { appView(config, db, verifier) }
        section()
        reading(4860, 25.minutes)
        client.river(viewer = null)
        client.river(viewer = carol)
        client.xrpcOk(GetPaths.method, mapOf("uris" to pathUri("westwater")))
        assertEquals(emptyList(), requests, "no request to USGS")
    }
}
