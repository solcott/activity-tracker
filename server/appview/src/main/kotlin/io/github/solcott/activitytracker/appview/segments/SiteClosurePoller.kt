package io.github.solcott.activitytracker.appview.segments

import io.github.solcott.activitytracker.appview.db.SiteClosureDatasets
import io.github.solcott.activitytracker.appview.db.SiteClosureFeatures
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.ops.ErrorSummary
import io.github.solcott.activitytracker.appview.ops.WorkerHandle
import io.github.solcott.activitytracker.appview.ops.everyRound
import io.github.solcott.activitytracker.traildatasets.ClosureDataset
import io.github.solcott.activitytracker.traildatasets.SiteClosures
import io.github.solcott.activitytracker.traildatasets.StatusDatasetsRead
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Clock
import kotlin.time.Duration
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
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.lessEq
import org.jetbrains.exposed.v1.core.notInList
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.batchInsert
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update
import org.jetbrains.exposed.v1.jdbc.upsert
import org.slf4j.LoggerFactory

/**
 * Polls each closure-bearing dataset's layer with geometry (sites/crags): at most once per its interval, asking for each feature's key, its
 * status field when the mapping reads one, and its shape in WGS 84, a page at a time through [http]. A complete read replaces the dataset's
 * features, keeping when each one's state started; a failed or partial read changes nothing and backs off as [OfficialStatusPoller] does.
 * It never writes a record.
 */
class SiteClosurePoller(
    private val db: Database,
    private val http: HttpClient,
    private val read: StatusDatasetsRead,
    private val clock: Clock = Clock.System,
) {
    private val log = LoggerFactory.getLogger(SiteClosurePoller::class.java)
    private val datasets = read.closures.associateBy { it.id }

    /** Records the configured datasets, keeping a known one's schedule, and forgets those no longer configured with their features. */
    suspend fun configure() {
        for (refused in read.refusedClosures) log.warn("Not polling site closures from {}: {}", refused.file, refused.reason)
        val now = clock.now().toEpochMilliseconds()
        db.tx {
            val ids = datasets.keys.toList()
            SiteClosureFeatures.deleteWhere { datasetId notInList ids }
            SiteClosureDatasets.deleteWhere { id notInList ids }
            val known = SiteClosureDatasets.selectAll().associateBy { it[SiteClosureDatasets.id] }
            for (dataset in datasets.values) {
                val closures = dataset.closures
                val interval = intervalOf(dataset).inWholeMilliseconds
                SiteClosureDatasets.upsert {
                    it[id] = dataset.id
                    it[kind] = closures.kind
                    it[reason] = closures.reason.trim()
                    it[setBy] = closures.source.trim()
                    it[orgDid] = closures.org
                    it[seasonFrom] = closures.season?.from
                    it[seasonTo] = closures.season?.to
                    it[timeZone] = closures.season?.timeZone
                    it[intervalMs] = interval
                    it[nextDueAt] = known[dataset.id]?.get(nextDueAt)?.coerceAtMost(now + interval) ?: now
                    it[failures] = known[dataset.id]?.get(failures) ?: 0
                }
            }
        }
        log.info("Polling site closures from {} datasets", datasets.size)
    }

    /** Polls every dataset due now, one at a time; returns how many reads succeeded. */
    suspend fun pollDue(): Int {
        val now = clock.now().toEpochMilliseconds()
        val due = db.tx {
            SiteClosureDatasets.selectAll().where { SiteClosureDatasets.nextDueAt lessEq now }.map { it[SiteClosureDatasets.id] }
        }
        var succeeded = 0
        for (id in due) {
            val dataset = datasets[id] ?: continue
            val features =
                try {
                    fetch(dataset)
                } catch (e: CancellationException) {
                    throw e
                } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                    log.warn("Polling site closures from {} failed: {}", dataset.id, ErrorSummary.of(e))
                    null
                }
            val at = clock.now().toEpochMilliseconds()
            db.tx { if (features != null) succeeded(dataset, features, at) else failed(dataset, at) }
            if (features != null) succeeded++
        }
        return succeeded
    }

    /** Configures, then polls what's due every [tick] until cancelled, reporting each round to [worker]. */
    suspend fun run(worker: WorkerHandle = WorkerHandle.None, tick: Duration = 1.minutes): Nothing {
        configure()
        worker.everyRound(log, "Polling site closures", { delay(tick) }) { pollDue() }
    }

    /** A feature as read: its key, shape and state (null for a seasonal mapping). */
    private data class Feature(val key: String, val shape: ClosureShape, val state: String?)

    /** Every feature with a usable shape, read a page at a time; throws on any failure, so a partial read is never taken. */
    private suspend fun fetch(dataset: ClosureDataset): List<Feature> =
        withTimeout(FETCH_TIMEOUT) {
            val features = linkedMapOf<String, Feature>()
            // Every key read, kept or not, so a page of unusable features still counts as a new page.
            val keys = mutableSetOf<String>()
            var offset = 0
            repeat(MAX_PAGES) { _ ->
                val response =
                    http.get("${dataset.layerUrl}/query") {
                        parameter("where", "1=1")
                        parameter("outFields", listOfNotNull(dataset.key, dataset.closures.status?.field).joinToString(","))
                        parameter("returnGeometry", "true")
                        parameter("outSR", "4326")
                        parameter("orderByFields", dataset.key)
                        parameter("resultOffset", offset)
                        parameter("resultRecordCount", PAGE)
                        parameter("f", "json")
                    }
                check(response.status.isSuccess()) { "HTTP ${response.status.value}" }
                val body = json.parseToJsonElement(response.bodyAsText()) as? JsonObject ?: error("not a JSON object")
                (body["error"] as? JsonObject)?.let { arcGisError -> error("ArcGIS error ${arcGisError["code"]}") }
                val page = body["features"] as? JsonArray ?: error("no features")
                val added = page.count { element -> keyOf(element as? JsonObject, dataset)?.let(keys::add) == true }
                page.mapNotNull { element -> featureOf(element as? JsonObject, dataset) }.forEach { features[it.key] = it }
                val more = (body["exceededTransferLimit"] as? JsonPrimitive)?.booleanOrNull == true
                if (!more || page.isEmpty()) return@withTimeout features.values.toList()
                check(added > 0) { "the layer served a page again: it may not support resultOffset paging" }
                offset += page.size
            }
            error("more than $MAX_PAGES pages")
        }

    /** A feature of [dataset]'s layer as read; null without a usable key or shape. */
    private fun featureOf(feature: JsonObject?, dataset: ClosureDataset): Feature? {
        val attributes = attributesOf(feature)
        val key = keyOf(feature, dataset)
        val shape = ClosureShape.ofEsri(feature?.get("geometry") as? JsonObject)
        if (key == null || shape == null) return null
        val status = dataset.closures.status
        return Feature(key, shape, status?.stateOf(attributes[status.field.lowercase()].text()))
    }

    private fun attributesOf(feature: JsonObject?): Map<String, JsonElement> =
        (feature?.get("attributes") as? JsonObject).orEmpty().mapKeys { (name, _) -> name.lowercase() }

    /** A feature's usable key, whatever its shape; null without one. */
    private fun keyOf(feature: JsonObject?, dataset: ClosureDataset): String? =
        attributesOf(feature)[dataset.key.lowercase()].text()?.trim()?.takeIf { it.isNotEmpty() && it.length <= MAX_KEY }

    /**
     * Replaces the dataset's features with a complete read's at [now], keeping each unchanged state's start, and schedules the next read.
     */
    private fun JdbcTransaction.succeeded(dataset: ClosureDataset, features: List<Feature>, now: Long) {
        val held =
            SiteClosureFeatures.selectAll()
                .where { SiteClosureFeatures.datasetId eq dataset.id }
                .associate { it[SiteClosureFeatures.featureKey] to (it[SiteClosureFeatures.featureState] to it[SiteClosureFeatures.since]) }
        SiteClosureFeatures.deleteWhere { datasetId eq dataset.id }
        SiteClosureFeatures.batchInsert(features, shouldReturnGeneratedValues = false) { feature ->
            val box = feature.shape.box(SiteClosures.POINT_RADIUS_M)
            val old = held[feature.key]
            this[SiteClosureFeatures.datasetId] = dataset.id
            this[SiteClosureFeatures.featureKey] = feature.key
            this[SiteClosureFeatures.geometry] = feature.shape.encode()
            this[SiteClosureFeatures.minLatE7] = box.south
            this[SiteClosureFeatures.minLngE7] = box.west
            this[SiteClosureFeatures.maxLatE7] = box.north
            this[SiteClosureFeatures.maxLngE7] = box.east
            this[SiteClosureFeatures.featureState] = feature.state
            // A state's first sighting has no start: it was so before the first poll.
            this[SiteClosureFeatures.since] =
                when {
                    old == null -> null
                    old.first == feature.state -> old.second
                    else -> now
                }
            this[SiteClosureFeatures.seenAt] = now
        }
        SiteClosureDatasets.update({ SiteClosureDatasets.id eq dataset.id }) {
            it[lastSuccessAt] = now
            it[failures] = 0
            it[nextDueAt] = now + intervalOf(dataset).inWholeMilliseconds
        }
    }

    /** Keeps every feature and waits twice as long as last time, up to [OfficialStatusPoller.MAX_BACKOFF_INTERVALS] intervals. */
    private fun JdbcTransaction.failed(dataset: ClosureDataset, now: Long) {
        val before = SiteClosureDatasets.selectAll().where { SiteClosureDatasets.id eq dataset.id }.firstOrNull()
        val failed = 1 + (before?.get(SiteClosureDatasets.failures) ?: 0)
        SiteClosureDatasets.update({ SiteClosureDatasets.id eq dataset.id }) {
            it[failures] = failed
            it[nextDueAt] = now + intervalOf(dataset).inWholeMilliseconds * OfficialStatusPoller.backoffFactor(failed)
        }
    }

    private fun JsonElement?.text(): String? = (this as? JsonPrimitive)?.takeUnless { it is JsonNull }?.content

    companion object {
        private const val PAGE = 1_000
        private const val MAX_PAGES = 20
        private const val MAX_KEY = 128
        private val FETCH_TIMEOUT = 60.seconds
        private val json = Json { ignoreUnknownKeys = true }

        fun intervalOf(dataset: ClosureDataset): Duration = dataset.closures.intervalMinutes.minutes
    }
}
