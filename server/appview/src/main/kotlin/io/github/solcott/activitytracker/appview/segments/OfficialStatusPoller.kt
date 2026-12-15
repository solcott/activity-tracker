package io.github.solcott.activitytracker.appview.segments

import io.github.solcott.activitytracker.appview.db.IN_LIST_CHUNK
import io.github.solcott.activitytracker.appview.db.OfficialFeatureStatus
import io.github.solcott.activitytracker.appview.db.OfficialStatusDatasets
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.ops.WorkerHandle
import io.github.solcott.activitytracker.lexicon.app.OfficialFeatures
import io.github.solcott.activitytracker.traildatasets.OfficialState
import io.github.solcott.activitytracker.traildatasets.StatusDataset
import io.github.solcott.activitytracker.traildatasets.StatusDatasetsRead
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlinx.serialization.json.JsonElement
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.less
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
    private val polling =
        DatasetPolling(db, clock, OfficialStatusDatasets, datasets, ::intervalOf, "official trail status", log, ::fetch) {
            dataset,
            states,
            now ->
            succeeded(dataset, states, now)
        }

    /**
     * Records the configured datasets, keeping a known one's schedule, and forgets those no longer configured with their features' states;
     * logs each refused mapping with why.
     */
    suspend fun configure() {
        for (refused in read.refused) log.warn("Not polling official trail status from {}: {}", refused.file, refused.reason)
        val now = clock.now().toEpochMilliseconds()
        db.tx {
            val known = with(polling) { forgetUnconfigured { ids -> OfficialFeatureStatus.deleteWhere { datasetId notInList ids } } }
            for (dataset in datasets.values) {
                OfficialStatusDatasets.upsert {
                    polling.schedule(it, dataset, dataset.id, known[dataset.id], now)
                    it[setBy] = dataset.status.source.trim()
                    it[orgDid] = dataset.status.org
                }
            }
        }
        log.info("Polling official trail status from {} datasets", datasets.size)
    }

    /** Polls every dataset due at the current time, one at a time; returns how many reads succeeded. */
    suspend fun pollDue(): Int = polling.pollDue()

    /** Configures, then polls what's due every [tick] until cancelled, reporting each round to [worker]. */
    suspend fun run(worker: WorkerHandle = WorkerHandle.None, tick: Duration = 1.minutes): Nothing = polling.run(worker, tick, ::configure)

    /** Every feature's state by key, read a page at a time; throws on any failure, so a partial read is never taken. */
    private suspend fun fetch(dataset: StatusDataset): Map<String, String> {
        val query = ArcGisQuery(dataset.layerUrl, dataset.key, listOf(dataset.key, dataset.status.field), geometry = false)
        val states = linkedMapOf<String, String>()
        for (feature in http.arcGisFeatures(query, MAX_PAGES) { keyOf(dataset, arcGisAttributes(it)) }) {
            val attributes = arcGisAttributes(feature)
            val key = keyOf(dataset, attributes) ?: continue
            states[key] = dataset.status.stateOf(attributes[dataset.status.field.lowercase()].arcGisText())
        }
        return states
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
        with(polling) { succeeded(dataset.id, dataset, now) }
    }

    /** A feature's key, trimmed; null when it's blank or too long to name with its dataset. */
    private fun keyOf(dataset: StatusDataset, attributes: Map<String, JsonElement>): String? =
        attributes[dataset.key.lowercase()].arcGisText()?.trim()?.takeIf { key ->
            key.isNotEmpty() && key.length <= OfficialFeatures.MAX_LENGTH - dataset.id.length - 1
        }

    /** A feature's row as held: its state, and when a read last listed it. */
    private data class Held(val state: String, val seenAt: Long)

    companion object {
        private const val MAX_PAGES = 50

        /** How long a feature no read lists is kept, as unknown, before it's forgotten. */
        val UNLISTED_RETENTION = 30.days

        fun intervalOf(dataset: StatusDataset): Duration = dataset.status.intervalMinutes.minutes
    }
}
