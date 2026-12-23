package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.db.RiverGaugeReadings
import io.github.solcott.activitytracker.appview.db.RiverGauges
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.segments.ArcGisQuery
import io.github.solcott.activitytracker.appview.segments.GaugePoller
import io.github.solcott.activitytracker.appview.segments.arcGisFeatures
import io.github.solcott.activitytracker.lexicon.Nsid
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlin.math.roundToLong
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.jetbrains.exposed.v1.jdbc.deleteAll
import org.jetbrains.exposed.v1.jdbc.selectAll

/** Polling USGS gauges for river sections' flow (segments/whitewater-sections), over USGS's real answers of 2026-12-15. */
class GaugePollerTest : SegmentTestBase() {
    private var now = Instant.parse("2026-12-15T10:30:00Z")
    private val clock =
        object : Clock {
            override fun now() = now
        }

    private val latest = checkNotNull(javaClass.getResource("/usgs/latest-continuous.json")).readText()
    private val names = checkNotNull(javaClass.getResource("/usgs/monitoring-locations.json")).readText()
    private val json = headersOf(HttpHeaders.ContentType, "application/geo+json")

    /** What USGS answers instead of the fixtures, when set: a status and its headers. */
    private var refusing: Pair<HttpStatusCode, Map<String, String>>? = null
    private val requests = mutableListOf<HttpRequestData>()
    private val pauses = mutableListOf<Duration>()

    private val http =
        HttpClient(
            MockEngine { request ->
                requests += request
                refusing?.let { (status, headers) ->
                    return@MockEngine respond(
                        "{}",
                        status,
                        headersOf(*headers.map { (name, value) -> name to listOf(value) }.toTypedArray()),
                    )
                }
                val body = if (request.url.encodedPath.endsWith("/monitoring-locations/items")) names else latest
                respond(body, HttpStatusCode.OK, json)
            },
        )

    private fun poller(apiKey: String? = null) = GaugePoller(db, http, "https://usgs.example/ogcapi/v1/", apiKey, clock) { pauses += it }

    /** A river section from the importer's repo under [rkey] linking [site]. */
    private fun section(rkey: String, site: String, east: Double = 0.0) =
        commit(
            importer,
            Nsid.FEED_PATH,
            rkey,
            """{"name":"Section $rkey","kind":"river","lines":["${lineOf(listOf(east to 0.0, east to 5000.0))}"],"source":"osm",""" +
                """"license":"ODbL-1.0","sports":["paddle"],"river":{"usgsSite":"$site"},"createdAt":"2026-10-01T00:00:00Z"}""",
        )

    private fun gauges() = runBlocking {
        db.tx {
            RiverGauges.selectAll().associate {
                it[RiverGauges.usgsSite] to Gauge(it[RiverGauges.name], it[RiverGauges.nextPollAt], it[RiverGauges.failures])
            }
        }
    }

    private fun readings() = runBlocking {
        db.tx {
            RiverGaugeReadings.selectAll().map {
                Triple(
                    it[RiverGaugeReadings.usgsSite],
                    Instant.fromEpochMilliseconds(it[RiverGaugeReadings.observedAt]),
                    it[RiverGaugeReadings.flowLps],
                )
            }
        }
    }

    private data class Gauge(val name: String?, val nextPollAt: Long, val failures: Int)

    private fun lps(cfs: Int) = (cfs * GaugePoller.LITRES_PER_CUBIC_FOOT).roundToLong()

    private fun at(after: Duration) = (Instant.parse("2026-12-15T10:30:00Z") + after).toEpochMilliseconds()

    @Test
    fun aSlowServerFailsTheReadAndBacksOff() = runTest {
        section("westwater", "USGS-09163500")
        val slow = HttpClient(MockEngine { awaitCancellation() })
        assertEquals(0, GaugePoller(db, slow, "https://usgs.example/ogcapi/v1/", null, clock) {}.pollDue(), "not a cancellation")
        assertEquals(1, gauges().getValue("USGS-09163500").failures)
    }

    @Test
    fun aSlowDatasetFailsTheReadRatherThanCancelling() = runTest {
        val slow = HttpClient(MockEngine { awaitCancellation() })
        val query = ArcGisQuery("https://arcgis.example/0", "id", listOf("id"), geometry = false)
        assertFailsWith<IllegalStateException> { slow.arcGisFeatures(query, maxPages = 1) { null } }
    }

    @Test
    fun newSection() = runBlocking {
        section("westwater", "USGS-09163500")
        val poller = poller()
        assertEquals(1, poller.pollDue())
        val (asked, named) = requests
        assertTrue(asked.url.encodedPath.endsWith("/ogcapi/v1/collections/latest-continuous/items"), asked.url.toString())
        assertEquals("USGS-09163500", asked.url.parameters["monitoring_location_id"])
        assertEquals("00060", asked.url.parameters["parameter_code"])
        assertEquals("true", asked.url.parameters["skipGeometry"])
        assertEquals("USGS-09163500", named.url.parameters["id"])
        assertEquals(listOf(2.seconds), pauses, "two seconds between the two requests")
        assertEquals(
            listOf(Triple("USGS-09163500", Instant.parse("2026-12-15T09:45:00Z"), lps(1810))),
            readings(),
            "only the gauge asked for, whatever else the answer holds",
        )
        assertEquals(Gauge("COLORADO RIVER NEAR COLORADO- UTAH STATE LINE", at(15.minutes), 0), gauges()["USGS-09163500"])

        now += 5.minutes
        assertEquals(0, poller.pollDue())
        assertEquals(2, requests.size, "not due yet")
        now += 10.minutes
        assertEquals(1, poller.pollDue())
        assertEquals(3, requests.size, "every 15 minutes, the name read already")
        now += 1.days
        poller.pollDue()
        assertEquals(
            listOf("latest-continuous", "monitoring-locations"),
            requests.drop(3).map { it.url.encodedPath.split('/').dropLast(1).last() },
            "the name daily",
        )
    }

    @Test
    fun aGaugeWithoutDischargeIsReadAndHasNoReading() = runBlocking {
        section("nowhere", "USGS-00000000")
        poller().pollDue()
        assertEquals(emptyList(), readings())
        assertEquals(Gauge("SAN MARCIAL ADDED", at(15.minutes), 0), gauges()["USGS-00000000"])
    }

    @Test
    fun sectionRemoved() = runBlocking {
        section("westwater", "USGS-09163500")
        section("dolores", "USGS-09180000", east = 5000.0)
        val poller = poller()
        poller.pollDue()
        assertEquals(2, readings().size)
        commit(importer, Nsid.FEED_PATH, "westwater", null)
        now += 15.minutes
        requests.clear()
        poller.pollDue()
        assertEquals(setOf("USGS-09180000"), gauges().keys)
        assertEquals(listOf("USGS-09180000"), readings().map { it.first }.distinct(), "its readings dropped with it")
        assertEquals("USGS-09180000", requests.single().url.parameters["monitoring_location_id"])
    }

    @Test
    fun usgsDown() = runBlocking {
        section("westwater", "USGS-09163500")
        val poller = poller()
        poller.pollDue()
        refusing = HttpStatusCode.InternalServerError to emptyMap()
        now += 15.minutes
        assertEquals(0, poller.pollDue())
        assertEquals(Gauge("COLORADO RIVER NEAR COLORADO- UTAH STATE LINE", at(45.minutes), 1), gauges().values.single(), "30 minutes")
        now += 29.minutes
        val before = requests.size
        poller.pollDue()
        assertEquals(before, requests.size)
        now += 1.minutes
        poller.pollDue()
        assertEquals(at(105.minutes), gauges().values.single().nextPollAt, "then 60 minutes")
        assertEquals(1, readings().size, "the last readings kept")
        refusing = null
        now += 60.minutes
        assertEquals(1, poller.pollDue())
        assertEquals(0, gauges().values.single().failures)
    }

    @Test
    fun oldReading() = runBlocking {
        section("westwater", "USGS-09163500")
        val poller = poller()
        poller.pollDue()
        assertEquals(1, readings().size)
        refusing = HttpStatusCode.InternalServerError to emptyMap()
        now = Instant.parse("2026-12-16T10:45:00Z")
        poller.pollDue()
        assertEquals(emptyList(), readings(), "25 hours old")
        refusing = null
        now += 2.hours
        poller.pollDue()
        assertEquals(emptyList(), readings(), "a reading older than a day isn't stored")
    }

    @Test
    fun aRefusalWithRetryAfterIsWaitedOut() = runBlocking {
        section("westwater", "USGS-09163500")
        val poller = poller()
        refusing = HttpStatusCode.TooManyRequests to mapOf(HttpHeaders.RetryAfter to "5400")
        poller.pollDue()
        assertEquals(1, requests.size)
        assertEquals(at(90.minutes), gauges().values.single().nextPollAt, "past the 30 minutes' back-off")
        refusing = null
        now += 89.minutes
        poller.pollDue()
        assertEquals(1, requests.size, "never before Retry-After")
        now += 1.minutes
        assertEquals(1, poller.pollDue())
    }

    @Test
    fun aRetryAfterDateIsWaitedOut() = runBlocking {
        section("westwater", "USGS-09163500")
        val poller = poller()
        refusing = HttpStatusCode.ServiceUnavailable to mapOf(HttpHeaders.RetryAfter to "Tue, 15 Dec 2026 13:00:00 GMT")
        poller.pollDue()
        assertEquals(at(150.minutes), gauges().values.single().nextPollAt)
    }

    @Test
    fun theKeyIsSentOnlyWhenSet() = runBlocking {
        section("westwater", "USGS-09163500")
        poller().pollDue()
        assertTrue(requests.all { it.headers[GaugePoller.API_KEY_HEADER] == null })
        requests.clear()
        runBlocking { db.tx { RiverGauges.deleteAll() } }
        poller(apiKey = "test-key").pollDue()
        assertEquals(listOf("test-key", "test-key"), requests.map { it.headers[GaugePoller.API_KEY_HEADER] })
    }

    @Test
    fun gaugesAreAskedFiftyARequest() = runBlocking {
        repeat(51) { section("s$it", "USGS-${10_000_000 + it}", east = it * 1000.0) }
        val poller = poller()
        assertEquals(51, poller.pollDue())
        val latestAsked = requests.filter { it.url.encodedPath.contains("latest-continuous") }
        assertEquals(listOf(50, 1), latestAsked.map { it.url.parameters["monitoring_location_id"]!!.split(',').size })
        assertEquals(requests.size - 1, pauses.size, "one request at a time, two seconds apart")
        assertNull(gauges()["USGS-10000000"]?.name, "not in the answer, so no name")
    }
}
