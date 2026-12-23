package io.github.solcott.activitytracker.appview.segments

import io.github.solcott.activitytracker.appview.api.pathServed
import io.github.solcott.activitytracker.appview.db.Paths
import io.github.solcott.activitytracker.appview.db.RiverGaugeReadings
import io.github.solcott.activitytracker.appview.db.RiverGauges
import io.github.solcott.activitytracker.appview.db.inChunks
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.ops.ErrorSummary
import io.github.solcott.activitytracker.appview.ops.WorkerHandle
import io.github.solcott.activitytracker.appview.ops.everyRound
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.lexicon.app.PathKind
import io.ktor.client.HttpClient
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.isSuccess
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import kotlin.math.roundToLong
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.isNotNull
import org.jetbrains.exposed.v1.core.less
import org.jetbrains.exposed.v1.core.lessEq
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.batchInsert
import org.jetbrains.exposed.v1.jdbc.batchUpsert
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update
import org.slf4j.LoggerFactory

/**
 * Polls the USGS gauges indexed `river` paths link (segments/whitewater-sections) for their latest discharge, from USGS's Water Data OGC
 * API at [baseUrl] through [http] (the AppView's client for configured endpoints, which names the AppView in `User-Agent`), sending
 * [apiKey] as `X-Api-Key` only when set. Each round first makes `river_gauges` the set of linked gauges (a new one due now; one no path
 * links any more dropped with its readings), then asks for the due ones' latest readings in batches of [BATCH], one request at a time with
 * [REQUEST_PAUSE] between, and their names when first seen and daily after. A gauge is polled every [INTERVAL]; a failed request keeps
 * every reading and doubles the wait up to [MAX_BACKOFF_INTERVALS] intervals, and a `Retry-After` is never polled before. Readings are kept
 * [RETENTION]. Nothing a viewer does ever reaches here: views only read the tables.
 */
class GaugePoller(
    private val db: Database,
    private val http: HttpClient,
    baseUrl: String,
    private val apiKey: String? = null,
    private val clock: Clock = Clock.System,
    private val pause: suspend (Duration) -> Unit = { delay(it) },
) {
    private val log = LoggerFactory.getLogger(GaugePoller::class.java)
    private val baseUrl = baseUrl.trimEnd('/')

    /** The end of a `Retry-After` USGS gave; no request goes out before it. */
    private var pausedUntil: Instant? = null

    /** When the round in progress last sent a request, so the next waits [REQUEST_PAUSE]. */
    private var sentOne = false

    /** Makes `river_gauges` the gauges served `river` paths link: new ones due now, unlinked ones dropped with their readings. */
    suspend fun sync() {
        val now = clock.now().toEpochMilliseconds()
        db.tx {
            val linked =
                Paths.select(Paths.riverUsgsSite)
                    .where { (Paths.kind eq PathKind.RIVER) and Paths.riverUsgsSite.isNotNull() and pathServed() }
                    .withDistinct()
                    .mapNotNullTo(mutableSetOf()) { it[Paths.riverUsgsSite] }
            val held = RiverGauges.select(RiverGauges.usgsSite).mapTo(mutableSetOf()) { it[RiverGauges.usgsSite] }
            val gone = held - linked
            gone.inChunks { chunk ->
                RiverGaugeReadings.deleteWhere { usgsSite inList chunk }
                RiverGauges.deleteWhere { usgsSite inList chunk }
                emptyList<Unit>()
            }
            RiverGauges.batchInsert(linked - held, shouldReturnGeneratedValues = false) { site ->
                this[RiverGauges.usgsSite] = site
                this[RiverGauges.nextPollAt] = now
                this[RiverGauges.failures] = 0
            }
        }
    }

    /** Syncs, polls every due gauge and prunes old readings; returns how many gauges were read. */
    suspend fun pollDue(): Int {
        sync()
        val now = clock.now()
        prune(now)
        if (pausedUntil?.let { it > now } == true) return 0
        val due = db.tx {
            RiverGauges.selectAll()
                .where { RiverGauges.nextPollAt lessEq now.toEpochMilliseconds() }
                .orderBy(RiverGauges.usgsSite)
                .map { Due(it[RiverGauges.usgsSite], it[RiverGauges.nameReadAt], it[RiverGauges.failures]) }
        }
        sentOne = false
        var read = 0
        val batches = due.chunked(BATCH).iterator()
        var refused = false
        while (!refused && batches.hasNext()) {
            val batch = batches.next()
            val polled = poll(batch)
            if (polled == true) read += batch.size
            refused = polled == null
        }
        return read
    }

    /** Polls [batch], then reads the names it lacks; true when its readings were read, false on a failure, null when USGS refused. */
    private suspend fun poll(batch: List<Due>): Boolean? {
        val outcome = runSuspendCatching { latest(batch.map { it.site }) }
        val at = clock.now()
        val readings = outcome.getOrNull()
        if (readings == null) {
            val e = outcome.exceptionOrNull()
            log.warn("Polling {} river gauges failed: {}", batch.size, e?.let(ErrorSummary::of))
            db.tx { failed(batch, at, (e as? Refused)?.retryAt) }
            return if (e is Refused) null else false
        }
        db.tx { succeeded(batch, readings, at) }
        val unnamed = batch.filter { it.nameReadAt == null || it.nameReadAt <= at.toEpochMilliseconds() - NAME_REFRESH.inWholeMilliseconds }
        return if (unnamed.isEmpty() || readNames(unnamed.map { it.site })) true else null
    }

    /** Polls what's due every [tick] until cancelled, reporting each round to [worker]. */
    suspend fun run(worker: WorkerHandle = WorkerHandle.None, tick: Duration = 1.minutes): Nothing =
        worker.everyRound(log, "Polling river gauges", { delay(tick) }) { pollDue() }

    /**
     * Reads and stores [sites]' names; false when USGS refused with a `Retry-After`, so the round stops. A failure is retried next poll.
     */
    private suspend fun readNames(sites: List<String>): Boolean {
        val names = runSuspendCatching { UsgsAnswers.namesOf(request("monitoring-locations") { names(sites) }) }
        val e = names.exceptionOrNull()
        if (e != null) log.warn("Reading {} river gauges' names failed: {}", sites.size, ErrorSummary.of(e))
        val read = names.getOrNull()
        val at = clock.now()
        db.tx {
            if (e is Refused) holdUntil(e.retryAt, at)
            if (read != null) {
                for (site in sites) {
                    RiverGauges.update({ RiverGauges.usgsSite eq site }) {
                        it[name] = read[site]?.take(MAX_NAME)
                        it[nameReadAt] = at.toEpochMilliseconds()
                    }
                }
            }
        }
        return e !is Refused
    }

    /** Each of [sites]' latest discharge reading that USGS has, by site; a site with none is absent. Throws on any failure. */
    private suspend fun latest(sites: List<String>): Map<String, UsgsAnswers.Reading> =
        UsgsAnswers.latestOf(request("latest-continuous") { discharge(sites) }, sites.toSet())

    /** One GET of [collection]'s items, [REQUEST_PAUSE] after the round's last request; its JSON body. */
    private suspend fun request(collection: String, query: HttpRequestBuilder.() -> Unit): JsonObject {
        if (sentOne) pause(REQUEST_PAUSE)
        sentOne = true
        // Not withTimeout: its exception is a cancellation, which would end the poller instead of failing this read.
        return withTimeoutOrNull(FETCH_TIMEOUT) {
            val response =
                http.get("$baseUrl/collections/$collection/items") {
                    parameter("f", "json")
                    query()
                    parameter("skipGeometry", "true")
                    parameter("limit", LIMIT)
                    apiKey?.let { header(API_KEY_HEADER, it) }
                }
            if (response.status == HttpStatusCode.TooManyRequests || response.status == HttpStatusCode.ServiceUnavailable) {
                throw Refused(response.status.value, UsgsAnswers.retryAtOf(response.headers[HttpHeaders.RetryAfter], clock.now()))
            }
            check(response.status.isSuccess()) { "HTTP ${response.status.value}" }
            json.parseToJsonElement(response.bodyAsText()) as? JsonObject ?: error("not a JSON object")
        } ?: error("timed out after $FETCH_TIMEOUT")
    }

    /** Stores [readings] for [batch] at [now] and schedules each gauge an interval on. */
    private fun JdbcTransaction.succeeded(batch: List<Due>, readings: Map<String, UsgsAnswers.Reading>, now: Instant) {
        val oldest = (now - RETENTION).toEpochMilliseconds()
        val kept = readings.filterValues { it.observedAt.toEpochMilliseconds() >= oldest }
        RiverGaugeReadings.batchUpsert(kept.entries, shouldReturnGeneratedValues = false) { (site, reading) ->
            this[RiverGaugeReadings.usgsSite] = site
            this[RiverGaugeReadings.observedAt] = reading.observedAt.toEpochMilliseconds()
            this[RiverGaugeReadings.flowLps] = reading.lps
        }
        RiverGauges.update({ RiverGauges.usgsSite inList batch.map { it.site } }) {
            it[failures] = 0
            it[lastSuccessAt] = now.toEpochMilliseconds()
            it[nextPollAt] = now.toEpochMilliseconds() + INTERVAL.inWholeMilliseconds
        }
    }

    /** Keeps every reading of [batch] and waits twice as long as last time, up to 4 intervals, and never before [retryAt]. */
    private fun JdbcTransaction.failed(batch: List<Due>, now: Instant, retryAt: Instant?) {
        for (gauge in batch) {
            val failed = gauge.failures + 1
            val wait = INTERVAL.inWholeMilliseconds * backoffFactor(failed)
            RiverGauges.update({ RiverGauges.usgsSite eq gauge.site }) {
                it[failures] = failed
                it[nextPollAt] = maxOf(now.toEpochMilliseconds() + wait, retryAt?.toEpochMilliseconds() ?: 0L)
            }
        }
        if (retryAt != null) holdUntil(retryAt, now)
    }

    /** Polls no gauge before [retryAt]: every one due sooner waits until then. */
    private fun JdbcTransaction.holdUntil(retryAt: Instant?, now: Instant) {
        val until = retryAt ?: (now + INTERVAL)
        pausedUntil = until
        RiverGauges.update({ RiverGauges.nextPollAt less until.toEpochMilliseconds() }) { it[nextPollAt] = until.toEpochMilliseconds() }
    }

    /** Drops readings older than [RETENTION]. */
    private suspend fun prune(now: Instant) {
        val oldest = (now - RETENTION).toEpochMilliseconds()
        db.tx { RiverGaugeReadings.deleteWhere { observedAt less oldest } }
    }

    private data class Due(val site: String, val nameReadAt: Long?, val failures: Int)

    /** USGS refused a request (429 or 503), asking to wait until [retryAt] when it said. */
    private class Refused(status: Int, val retryAt: Instant?) : IllegalStateException("HTTP $status")

    companion object {
        /** How often each gauge is polled: USGS posts readings every 15 to 60 minutes. */
        val INTERVAL = 15.minutes

        /** Gauges a request asks for. */
        const val BATCH = 50

        /** The wait between two requests of a round. */
        val REQUEST_PAUSE = 2.seconds

        /** How long readings are kept. */
        val RETENTION = 24.hours

        /** How often a gauge's name is read again. */
        val NAME_REFRESH = 1.days

        /** USGS's parameter code for discharge. */
        const val DISCHARGE = "00060"

        /** The header an api.data.gov key goes in. */
        const val API_KEY_HEADER = "X-Api-Key"

        /** Litres in a cubic foot. */
        const val LITRES_PER_CUBIC_FOOT = 28.316846592

        private const val LIMIT = 1_000
        private const val MAX_NAME = 1_000
        private val FETCH_TIMEOUT = 60.seconds
        private val json = Json { ignoreUnknownKeys = true }
    }
}

/** The two requests' parameters past the ids: discharge's latest reading of each location, and locations' names. */
private fun HttpRequestBuilder.discharge(sites: List<String>) {
    parameter("monitoring_location_id", sites.joinToString(","))
    parameter("parameter_code", GaugePoller.DISCHARGE)
    parameter("properties", "monitoring_location_id,time,value,unit_of_measure")
}

private fun HttpRequestBuilder.names(sites: List<String>) {
    parameter("id", sites.joinToString(","))
    parameter("properties", "monitoring_location_name")
}

/** Reading USGS's Water Data API answers (checked against its real answers of 2026-12-15, design.md's "Requests"). */
internal object UsgsAnswers {
    private const val LITRES_PER_CUBIC_METRE = 1000.0
    private val CUBIC_FEET = setOf("ft^3/s", "ft3/s", "cfs")
    private val CUBIC_METRES = setOf("m^3/s", "m3/s")

    /** A reading: when it was observed and its flow in whole litres per second. */
    data class Reading(val observedAt: Instant, val lps: Long)

    /** Each of [asked]'s latest reading in a `latest-continuous` [body]: a location may list several discharge series, the latest wins. */
    fun latestOf(body: JsonObject, asked: Set<String>): Map<String, Reading> {
        val latest = mutableMapOf<String, Reading>()
        for (properties in featuresOf(body).mapNotNull { (it as? JsonObject)?.get("properties") as? JsonObject }) {
            val site = properties["monitoring_location_id"].text()?.takeIf { it in asked }
            val time = properties["time"].text()?.let { runCatching { Instant.parse(it) }.getOrNull() }
            val lps = litresPerSecond(properties["value"].text(), properties["unit_of_measure"].text())
            val reading = if (time != null && lps != null) Reading(time, lps) else null
            if (site != null && reading != null && latest[site]?.let { it.observedAt >= reading.observedAt } != true) latest[site] = reading
        }
        return latest
    }

    /** Each location's name in a `monitoring-locations` [body], by its id. */
    fun namesOf(body: JsonObject): Map<String, String> =
        featuresOf(body)
            .mapNotNull { feature ->
                val obj = feature as? JsonObject
                val id = obj?.get("id").text()
                val name = (obj?.get("properties") as? JsonObject)?.get("monitoring_location_name").text()?.trim()?.ifEmpty { null }
                if (id != null && name != null) id to name else null
            }
            .toMap()

    /** When a `Retry-After` [value] (seconds, or an HTTP date) given at [now] says to ask again; null without one or unreadable. */
    fun retryAtOf(value: String?, now: Instant): Instant? {
        val text = value?.trim()?.ifEmpty { null }
        val seconds = text?.toLongOrNull()
        return when {
            text == null -> null
            seconds != null -> now + seconds.coerceAtLeast(0).seconds
            else ->
                try {
                    Instant.fromEpochMilliseconds(
                        ZonedDateTime.parse(text, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli(),
                    )
                } catch (_: DateTimeParseException) {
                    null
                }
        }
    }

    /** A reading's [value] in [unit] (cfs or m³/s) as whole litres per second; null when it isn't a flow or is negative. */
    fun litresPerSecond(value: String?, unit: String?): Long? {
        val flow = value?.trim()?.toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0 }
        val perUnit =
            when (unit?.trim()) {
                in CUBIC_FEET -> GaugePoller.LITRES_PER_CUBIC_FOOT
                in CUBIC_METRES -> LITRES_PER_CUBIC_METRE
                else -> null
            }
        return if (flow != null && perUnit != null) (flow * perUnit).roundToLong() else null
    }

    private fun featuresOf(body: JsonObject): JsonArray = body["features"] as? JsonArray ?: error("no features")

    private fun JsonElement?.text(): String? = (this as? JsonPrimitive)?.takeUnless { it is JsonNull }?.content
}
