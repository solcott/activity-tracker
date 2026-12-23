package io.github.solcott.activitytracker.appview.segments

import io.github.solcott.activitytracker.appview.db.PolledDatasetTable
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.ops.ErrorSummary
import io.github.solcott.activitytracker.appview.ops.WorkerHandle
import io.github.solcott.activitytracker.appview.ops.everyRound
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.lessEq
import org.jetbrains.exposed.v1.core.notInList
import org.jetbrains.exposed.v1.core.statements.UpdateBuilder
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update
import org.slf4j.Logger

// What the AppView's dataset pollers share (segments/official-trail-status, sites/crags): each configured dataset's schedule in a
// [PolledDatasetTable], reading what's due one at a time, backing off a failing one, when a read counts as fresh, and paging an ArcGIS
// layer.

/** Most intervals a failing dataset or gauge waits between tries. */
internal const val MAX_BACKOFF_INTERVALS = 4

/** How many intervals to wait after [failures] failed reads in a row: 2, then 4, then 4. */
internal fun backoffFactor(failures: Int): Long = (1L shl failures.coerceIn(0, 2)).coerceAtMost(MAX_BACKOFF_INTERVALS.toLong())

/** How many of its intervals a dataset may go unread before what it says stops counting. */
internal const val STALE_INTERVALS = 3

/** Whether a dataset last read at [lastSuccessAt] (null before its first read) on an interval of [intervalMs] still counts at [nowMs]. */
internal fun isFreshRead(lastSuccessAt: Long?, intervalMs: Long, nowMs: Long): Boolean =
    lastSuccessAt != null && nowMs - lastSuccessAt <= STALE_INTERVALS * intervalMs

/**
 * The schedule of a poller's configured [datasets] in [table]: reads each due one with [fetch] and hands a complete read to [write] (which
 * also calls [succeeded]); a failed one changes nothing it read and backs off ([backoffFactor]). [what] names it in the log.
 */
@Suppress("LongParameterList") // The table, the datasets and their reads, and where they're logged.
internal class DatasetPolling<D : Any, R : Any>(
    private val db: Database,
    private val clock: Clock,
    private val table: PolledDatasetTable,
    private val datasets: Map<String, D>,
    private val intervalOf: (D) -> Duration,
    private val what: String,
    private val log: Logger,
    private val fetch: suspend (D) -> R,
    private val write: JdbcTransaction.(dataset: D, read: R, now: Long) -> Unit,
) {
    /** Forgets the datasets no longer configured, after [dropRows] drops their rows elsewhere, and returns the known ones' rows by id. */
    fun JdbcTransaction.forgetUnconfigured(dropRows: JdbcTransaction.(ids: List<String>) -> Unit): Map<String, ResultRow> {
        val ids = datasets.keys.toList()
        dropRows(ids)
        table.deleteWhere { table.id notInList ids }
        return table.selectAll().associateBy { it[table.id] }
    }

    /** Writes [dataset]'s schedule into a configure upsert: a known one keeps its failures and due time, brought within one interval. */
    fun schedule(row: UpdateBuilder<*>, dataset: D, id: String, known: ResultRow?, now: Long) {
        val interval = intervalOf(dataset).inWholeMilliseconds
        row[table.id] = id
        row[table.intervalMs] = interval
        row[table.nextDueAt] = known?.get(table.nextDueAt)?.coerceAtMost(now + interval) ?: now
        row[table.failures] = known?.get(table.failures) ?: 0
    }

    /** Polls every dataset due now, one at a time; returns how many reads succeeded. */
    suspend fun pollDue(): Int {
        val now = clock.now().toEpochMilliseconds()
        val due = db.tx { table.selectAll().where { table.nextDueAt lessEq now }.map { it[table.id] } }
        var succeeded = 0
        for (id in due) {
            val dataset = datasets[id] ?: continue
            val read = runSuspendCatching {
                fetch(dataset)
            }
                .onFailure { e -> log.warn("Polling {} from {} failed: {}", what, id, ErrorSummary.of(e)) }
                .getOrNull()
            val at = clock.now().toEpochMilliseconds()
            db.tx { if (read != null) write(dataset, read, at) else failed(id, dataset, at) }
            if (read != null) succeeded++
        }
        return succeeded
    }

    /** Runs [configure], then polls what's due every [tick] until cancelled, reporting each round to [worker]. */
    suspend fun run(worker: WorkerHandle, tick: Duration, configure: suspend () -> Unit): Nothing {
        configure()
        worker.everyRound(log, "Polling $what", { delay(tick) }) { pollDue() }
    }

    /** Marks [id]'s complete read at [now] and schedules its next one interval on. */
    fun JdbcTransaction.succeeded(id: String, dataset: D, now: Long) {
        table.update({ table.id eq id }) {
            it[table.lastSuccessAt] = now
            it[table.failures] = 0
            it[table.nextDueAt] = now + intervalOf(dataset).inWholeMilliseconds
        }
    }

    /** Keeps what [id] last read and waits twice as long as last time, up to [MAX_BACKOFF_INTERVALS] intervals. */
    private fun JdbcTransaction.failed(id: String, dataset: D, now: Long) {
        val before = table.selectAll().where { table.id eq id }.firstOrNull()
        val failed = 1 + (before?.get(table.failures) ?: 0)
        table.update({ table.id eq id }) {
            it[table.failures] = failed
            it[table.nextDueAt] = now + intervalOf(dataset).inWholeMilliseconds * backoffFactor(failed)
        }
    }
}

/** What an ArcGIS layer's query asks for besides its paging: the fields read, and whether with shapes in WGS 84. */
internal class ArcGisQuery(val layerUrl: String, val key: String, val fields: List<String>, val geometry: Boolean)

/**
 * Every feature of [query]'s layer, ordered by its key and read [ARCGIS_PAGE] at a time, at most [maxPages] pages within [ARCGIS_TIMEOUT];
 * throws on any failure, so a partial read is never taken. [keyOf] reads a feature's usable key: a page whose keyed features are all ones
 * already read means the layer ignores `resultOffset` and served its first page again, which would only end at [maxPages], so that fails
 * too. A page with no keyed feature says nothing either way.
 */
internal suspend fun HttpClient.arcGisFeatures(query: ArcGisQuery, maxPages: Int, keyOf: (JsonObject?) -> String?): List<JsonObject?> =
    // Not withTimeout: its exception is a cancellation, which would end the poller instead of failing this read.
    withTimeoutOrNull(ARCGIS_TIMEOUT) {
        val features = mutableListOf<JsonObject?>()
        val keys = mutableSetOf<String>()
        var offset = 0
        repeat(maxPages) {
            val response =
                get("${query.layerUrl}/query") {
                    parameter("where", "1=1")
                    parameter("outFields", query.fields.joinToString(","))
                    parameter("returnGeometry", query.geometry.toString())
                    if (query.geometry) parameter("outSR", "4326")
                    parameter("orderByFields", query.key)
                    parameter("resultOffset", offset)
                    parameter("resultRecordCount", ARCGIS_PAGE)
                    parameter("f", "json")
                }
            check(response.status.isSuccess()) { "HTTP ${response.status.value}" }
            val body = arcGisJson.parseToJsonElement(response.bodyAsText()) as? JsonObject ?: error("not a JSON object")
            (body["error"] as? JsonObject)?.let { arcGisError -> error("ArcGIS error ${arcGisError["code"]}") }
            val page = (body["features"] as? JsonArray ?: error("no features")).map { feature -> feature as? JsonObject }
            val keyed = page.mapNotNull(keyOf)
            val added = keyed.count(keys::add)
            features += page
            val more = (body["exceededTransferLimit"] as? JsonPrimitive)?.booleanOrNull == true
            if (!more || page.isEmpty()) return@withTimeoutOrNull features
            check(keyed.isEmpty() || added > 0) { "the layer served a page again: it may not support resultOffset paging" }
            offset += page.size
        }
        error("more than $maxPages pages")
    } ?: error("timed out after $ARCGIS_TIMEOUT")

/** A feature's attributes by lowercased name. */
internal fun arcGisAttributes(feature: JsonObject?): Map<String, JsonElement> =
    (feature?.get("attributes") as? JsonObject).orEmpty().mapKeys { (name, _) -> name.lowercase() }

/** An attribute's text; null when absent or null. */
internal fun JsonElement?.arcGisText(): String? = (this as? JsonPrimitive)?.takeUnless { it is JsonNull }?.content

private const val ARCGIS_PAGE = 1_000
private val ARCGIS_TIMEOUT = 60.seconds
private val arcGisJson = Json { ignoreUnknownKeys = true }
