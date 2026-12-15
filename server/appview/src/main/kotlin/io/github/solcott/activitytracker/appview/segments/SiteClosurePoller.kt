package io.github.solcott.activitytracker.appview.segments

import io.github.solcott.activitytracker.appview.db.SiteClosureDatasets
import io.github.solcott.activitytracker.appview.db.SiteClosureFeatures
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.ops.WorkerHandle
import io.github.solcott.activitytracker.traildatasets.ClosureDataset
import io.github.solcott.activitytracker.traildatasets.SiteClosures
import io.github.solcott.activitytracker.traildatasets.StatusDatasetsRead
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlinx.serialization.json.JsonObject
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.notInList
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.batchInsert
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.selectAll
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
    private val polling =
        DatasetPolling(db, clock, SiteClosureDatasets, datasets, ::intervalOf, "site closures", log, ::fetch) { dataset, features, now ->
            succeeded(dataset, features, now)
        }

    /** Records the configured datasets, keeping a known one's schedule, and forgets those no longer configured with their features. */
    suspend fun configure() {
        for (refused in read.refusedClosures) log.warn("Not polling site closures from {}: {}", refused.file, refused.reason)
        val now = clock.now().toEpochMilliseconds()
        db.tx {
            val known = with(polling) { forgetUnconfigured { ids -> SiteClosureFeatures.deleteWhere { datasetId notInList ids } } }
            for (dataset in datasets.values) {
                val closures = dataset.closures
                SiteClosureDatasets.upsert {
                    polling.schedule(it, dataset, dataset.id, known[dataset.id], now)
                    it[kind] = closures.kind
                    it[reason] = closures.reason.trim()
                    it[setBy] = closures.source.trim()
                    it[orgDid] = closures.org
                    it[seasonFrom] = closures.season?.from
                    it[seasonTo] = closures.season?.to
                    it[timeZone] = closures.season?.timeZone
                }
            }
        }
        log.info("Polling site closures from {} datasets", datasets.size)
    }

    /** Polls every dataset due now, one at a time; returns how many reads succeeded. */
    suspend fun pollDue(): Int = polling.pollDue()

    /** Configures, then polls what's due every [tick] until cancelled, reporting each round to [worker]. */
    suspend fun run(worker: WorkerHandle = WorkerHandle.None, tick: Duration = 1.minutes): Nothing = polling.run(worker, tick, ::configure)

    /** A feature as read: its key, shape and state (null for a seasonal mapping). */
    private data class Feature(val key: String, val shape: ClosureShape, val state: String?)

    /** Every feature with a usable shape, read a page at a time; throws on any failure, so a partial read is never taken. */
    private suspend fun fetch(dataset: ClosureDataset): List<Feature> {
        val fields = listOfNotNull(dataset.key, dataset.closures.status?.field)
        val read =
            http.arcGisFeatures(ArcGisQuery(dataset.layerUrl, dataset.key, fields, geometry = true), MAX_PAGES) { keyOf(it, dataset) }
        val features = linkedMapOf<String, Feature>()
        read.mapNotNull { featureOf(it, dataset) }.forEach { features[it.key] = it }
        return features.values.toList()
    }

    /** A feature of [dataset]'s layer as read; null without a usable key or shape. */
    private fun featureOf(feature: JsonObject?, dataset: ClosureDataset): Feature? {
        val attributes = arcGisAttributes(feature)
        val key = keyOf(feature, dataset)
        val shape = ClosureShape.ofEsri(feature?.get("geometry") as? JsonObject)
        if (key == null || shape == null) return null
        val status = dataset.closures.status
        return Feature(key, shape, status?.stateOf(attributes[status.field.lowercase()].arcGisText()))
    }

    /** A feature's usable key, whatever its shape; null without one. */
    private fun keyOf(feature: JsonObject?, dataset: ClosureDataset): String? =
        arcGisAttributes(feature)[dataset.key.lowercase()].arcGisText()?.trim()?.takeIf { it.isNotEmpty() && it.length <= MAX_KEY }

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
        with(polling) { succeeded(dataset.id, dataset, now) }
    }

    companion object {
        private const val MAX_PAGES = 20
        private const val MAX_KEY = 128

        fun intervalOf(dataset: ClosureDataset): Duration = dataset.closures.intervalMinutes.minutes
    }
}
