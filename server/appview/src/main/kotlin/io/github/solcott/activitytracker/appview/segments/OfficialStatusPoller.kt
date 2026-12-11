package io.github.solcott.activitytracker.appview.segments

import io.github.solcott.activitytracker.appview.db.IN_LIST_CHUNK
import io.github.solcott.activitytracker.appview.db.OfficialFeatureStatus
import io.github.solcott.activitytracker.appview.db.OfficialStatusDatasets
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.ops.ErrorSummary
import io.github.solcott.activitytracker.appview.ops.WorkerHandle
import io.github.solcott.activitytracker.appview.ops.everyRound
import io.github.solcott.activitytracker.lexicon.app.OfficialFeatures
import io.github.solcott.activitytracker.traildatasets.OfficialState
import io.github.solcott.activitytracker.traildatasets.StatusDataset
import io.github.solcott.activitytracker.traildatasets.StatusDatasetsRead
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.less
import org.jetbrains.exposed.v1.core.lessEq
import org.jetbrains.exposed.v1.core.notInList
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.batchUpsert
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update
import org.jetbrains.exposed.v1.jdbc.upsert
import org.slf4j.LoggerFactory

/**
 * Polls each status-bearing dataset's layer for its features' live status (segments/official-trail-status): at most once per its interval,
 * asking only for each feature's key and status field, no geometry, a page at a time through [http] (the AppView's client for configured
 * endpoints, which names the AppView in `User-Agent`). A complete read writes each feature's state, starting it now when it changed and
 * making a feature the read didn't list unknown; a failed or partial read changes no state and doubles the wait, up to 4 intervals. It
 * never writes a record.
 */
class OfficialStatusPoller(
    private val db: Database,
    private val http: HttpClient,
    private val read: StatusDatasetsRead,
    private val clock: Clock = Clock.System,
) {
    private val log = LoggerFactory.getLogger(OfficialStatusPoller::class.java)
    private val datasets = read.datasets.associateBy { it.id }

    /**
     * Records the configured datasets, keeping a known one's schedule, and forgets those no longer configured with their features' states;
     * logs each refused mapping with why.
     */
    suspend fun configure() {
        for (refused in read.refused) log.warn("Not polling official trail status from {}: {}", refused.file, refused.reason)
        val now = clock.now().toEpochMilliseconds()
        db.tx {
            val ids = datasets.keys.toList()
            OfficialFeatureStatus.deleteWhere { datasetId notInList ids }
            OfficialStatusDatasets.deleteWhere { id notInList ids }
            val known = OfficialStatusDatasets.selectAll().associateBy { it[OfficialStatusDatasets.id] }
            for (dataset in datasets.values) {
                val interval = intervalOf(dataset).inWholeMilliseconds
                OfficialStatusDatasets.upsert {
                    it[id] = dataset.id
                    it[setBy] = dataset.status.source.trim()
                    it[orgDid] = dataset.status.org
                    it[intervalMs] = interval
                    it[nextDueAt] = known[dataset.id]?.get(nextDueAt)?.coerceAtMost(now + interval) ?: now
                    it[failures] = known[dataset.id]?.get(failures) ?: 0
                }
            }
        }
        log.info("Polling official trail status from {} datasets", datasets.size)
    }

    /** Polls every dataset due at the current time, one at a time; returns how many reads succeeded. */
    suspend fun pollDue(): Int {
        val now = clock.now().toEpochMilliseconds()
        val due = db.tx {
            OfficialStatusDatasets.selectAll().where { OfficialStatusDatasets.nextDueAt lessEq now }.map { it[OfficialStatusDatasets.id] }
        }
        var succeeded = 0
        for (id in due) {
            val dataset = datasets[id] ?: continue
            val states =
                try {
                    fetch(dataset)
                } catch (e: CancellationException) {
                    throw e
                } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                    log.warn("Polling official trail status from {} failed: {}", dataset.id, ErrorSummary.of(e))
                    null
                }
            val at = clock.now().toEpochMilliseconds()
            db.tx { if (states != null) succeeded(dataset, states, at) else failed(dataset, at) }
            if (states != null) succeeded++
        }
        return succeeded
    }

    /** Configures, then polls what's due every [tick] until cancelled, reporting each round to [worker]. */
    suspend fun run(worker: WorkerHandle = WorkerHandle.None, tick: Duration = 1.minutes): Nothing {
        configure()
        worker.everyRound(log, "Polling official trail status", { delay(tick) }) { pollDue() }
    }

    /** Every feature's state by key, read a page at a time; throws on any failure, so a partial read is never taken. */
    private suspend fun fetch(dataset: StatusDataset): Map<String, String> =
        withTimeout(FETCH_TIMEOUT) {
            val states = linkedMapOf<String, String>()
            var offset = 0
            repeat(MAX_PAGES) {
                val response =
                    http.get("${dataset.layerUrl}/query") {
                        parameter("where", "1=1")
                        parameter("outFields", "${dataset.key},${dataset.status.field}")
                        parameter("returnGeometry", "false")
                        parameter("orderByFields", dataset.key)
                        parameter("resultOffset", offset)
                        parameter("resultRecordCount", PAGE)
                        parameter("f", "json")
                    }
                check(response.status.isSuccess()) { "HTTP ${response.status.value}" }
                val body = json.parseToJsonElement(response.bodyAsText()) as? JsonObject ?: error("not a JSON object")
                (body["error"] as? JsonObject)?.let { arcGisError -> error("ArcGIS error ${arcGisError["code"]}") }
                val features = body["features"] as? JsonArray ?: error("no features")
                var keyed = 0
                var added = 0
                for (feature in features) {
                    val attributes =
                        ((feature as? JsonObject)?.get("attributes") as? JsonObject).orEmpty().mapKeys { (name, _) -> name.lowercase() }
                    val key = keyOf(dataset, attributes) ?: continue
                    keyed++
                    if (states.put(key, dataset.status.stateOf(attributes[dataset.status.field.lowercase()].text())) == null) added++
                }
                val more = (body["exceededTransferLimit"] as? JsonPrimitive)?.booleanOrNull == true
                if (!more || features.isEmpty()) return@withTimeout states
                // A layer that can't page ignores resultOffset and serves its first page again, which would only end at MAX_PAGES.
                check(keyed == 0 || added > 0) { "the layer served a page again: it may not support resultOffset paging" }
                offset += features.size
            }
            error("more than $MAX_PAGES pages")
        }

    /**
     * Writes a complete read's [states] at [now] and schedules the next one: only the features whose state changed are rewritten, those it
     * listed unchanged are marked seen in one statement a chunk, and a feature no read has listed for [UNLISTED_RETENTION] is forgotten.
     */
    private fun JdbcTransaction.succeeded(dataset: StatusDataset, states: Map<String, String>, now: Long) {
        val held =
            OfficialFeatureStatus.selectAll()
                .where { OfficialFeatureStatus.datasetId eq dataset.id }
                .associate {
                    it[OfficialFeatureStatus.featureKey] to Held(it[OfficialFeatureStatus.state], it[OfficialFeatureStatus.seenAt])
                }
        // A feature the read didn't list is unknown: never shown as open or closed.
        val unlisted = (held.keys - states.keys).filter { held[it]?.state != OfficialState.UNKNOWN }.associateWith { OfficialState.UNKNOWN }
        val changed = (states + unlisted).filter { (key, state) -> held[key]?.state != state }
        OfficialFeatureStatus.batchUpsert(changed.entries, shouldReturnGeneratedValues = false) { (key, state) ->
            val old = held[key]
            this[OfficialFeatureStatus.datasetId] = dataset.id
            this[OfficialFeatureStatus.featureKey] = key
            this[OfficialFeatureStatus.state] = state
            // A state's first sighting has no start: it was so before the first poll.
            this[OfficialFeatureStatus.since] = if (old == null) null else now
            // An unlisted feature keeps when a read last listed it, which its retention counts from.
            this[OfficialFeatureStatus.seenAt] = if (key in states) now else old?.seenAt ?: now
        }
        val seen = states.keys.filter { it in held && it !in changed }
        for (chunk in seen.chunked(IN_LIST_CHUNK)) {
            OfficialFeatureStatus.update({
                (OfficialFeatureStatus.datasetId eq dataset.id) and (OfficialFeatureStatus.featureKey inList chunk)
            }) {
                it[seenAt] = now
            }
        }
        OfficialFeatureStatus.deleteWhere { (datasetId eq dataset.id) and (seenAt less now - UNLISTED_RETENTION.inWholeMilliseconds) }
        OfficialStatusDatasets.update({ OfficialStatusDatasets.id eq dataset.id }) {
            it[lastSuccessAt] = now
            it[failures] = 0
            it[nextDueAt] = now + intervalOf(dataset).inWholeMilliseconds
        }
    }

    /** Keeps every state and waits twice as long as last time, up to [MAX_BACKOFF_INTERVALS] intervals. */
    private fun JdbcTransaction.failed(dataset: StatusDataset, now: Long) {
        val before = OfficialStatusDatasets.selectAll().where { OfficialStatusDatasets.id eq dataset.id }.firstOrNull()
        val failed = 1 + (before?.get(OfficialStatusDatasets.failures) ?: 0)
        val wait = intervalOf(dataset).inWholeMilliseconds * backoffFactor(failed)
        OfficialStatusDatasets.update({ OfficialStatusDatasets.id eq dataset.id }) {
            it[failures] = failed
            it[nextDueAt] = now + wait
        }
    }

    /** A feature's key, trimmed; null when it's blank or too long to name with its dataset. */
    private fun keyOf(dataset: StatusDataset, attributes: Map<String, JsonElement>): String? =
        attributes[dataset.key.lowercase()].text()?.trim()?.takeIf { key ->
            key.isNotEmpty() && key.length <= OfficialFeatures.MAX_LENGTH - dataset.id.length - 1
        }

    /** A feature's row as held: its state, and when a read last listed it. */
    private data class Held(val state: String, val seenAt: Long)

    private fun JsonElement?.text(): String? = (this as? JsonPrimitive)?.takeUnless { it is JsonNull }?.content

    companion object {
        /** Most intervals a failing dataset waits between tries. */
        const val MAX_BACKOFF_INTERVALS = 4

        private const val PAGE = 1_000
        private const val MAX_PAGES = 50

        /** How long a feature no read lists is kept, as unknown, before it's forgotten. */
        val UNLISTED_RETENTION = 30.days
        private val FETCH_TIMEOUT = 60.seconds
        private val json = Json { ignoreUnknownKeys = true }

        fun intervalOf(dataset: StatusDataset): Duration = dataset.status.intervalMinutes.minutes

        /** How many intervals to wait after [failures] failed reads in a row: 2, then 4, then 4. */
        fun backoffFactor(failures: Int): Long = (1L shl failures.coerceIn(0, 2)).coerceAtMost(MAX_BACKOFF_INTERVALS.toLong())
    }
}
