package io.github.solcott.activitytracker.appview.segments

import io.github.solcott.activitytracker.appview.db.OfficialFeatureStatus
import io.github.solcott.activitytracker.appview.db.OfficialStatusDatasets
import io.github.solcott.activitytracker.appview.db.RecordFeatures
import io.github.solcott.activitytracker.appview.db.inChunks
import io.github.solcott.activitytracker.lexicon.app.OfficialFeatures
import io.github.solcott.activitytracker.lexicon.app.OfficialStatus
import io.github.solcott.activitytracker.lexicon.app.OfficialTrailState
import io.github.solcott.activitytracker.lexicon.app.OrganizationView
import io.github.solcott.activitytracker.traildatasets.OfficialState
import kotlin.time.Instant
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.batchInsert
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll

// Official trail status (segments/official-trail-status): which features each importer record lies along, and the status they give it.

/** Mapped feature names as records carry them: `<dataset id>:<key>`. */
internal object FeatureKeys {
    private val DATASET = Regex("[a-z0-9-]{1,64}")

    /** [features] that name a feature, distinct, in order, at most [max]; anything else is dropped like untrusted input. */
    fun cleaned(features: List<String>?, max: Int): List<String> =
        features
            .orEmpty()
            .asSequence()
            .map { it.trim() }
            .filter { it.length <= OfficialFeatures.MAX_LENGTH && datasetOf(it) != null && it.substringAfter(':').isNotEmpty() }
            .distinct()
            .take(max)
            .toList()

    /** The dataset id [feature] names, or null when it isn't `<dataset id>:<key>`. */
    fun datasetOf(feature: String): String? = feature.substringBefore(':', "").takeIf { DATASET.matches(it) }
}

/** Replaces [uri]'s features with [features] (already [FeatureKeys.cleaned]); none drops them. Whether its set of features changed. */
internal fun JdbcTransaction.replaceRecordFeatures(uri: String, features: List<String>): Boolean {
    val before =
        RecordFeatures.select(RecordFeatures.feature)
            .where { RecordFeatures.uri eq uri }
            .mapTo(mutableSetOf()) { it[RecordFeatures.feature] }
    RecordFeatures.deleteWhere { RecordFeatures.uri eq uri }
    RecordFeatures.batchInsert(features.withIndex()) { (index, feature) ->
        this[RecordFeatures.uri] = uri
        this[RecordFeatures.feature] = feature
        this[RecordFeatures.sortIndex] = index
    }
    return before != features.toSet()
}

/** The features of each of [uris] that has any. */
internal fun JdbcTransaction.recordFeatures(uris: Collection<String>): Map<String, Set<String>> =
    if (uris.isEmpty()) emptyMap()
    else
        RecordFeatures.select(RecordFeatures.uri, RecordFeatures.feature)
            .where { RecordFeatures.uri inList uris }
            .groupBy({ it[RecordFeatures.uri] }, { it[RecordFeatures.feature] })
            .mapValues { (_, features) -> features.toSet() }

/** Drops the features of deleted records. */
internal fun JdbcTransaction.dropRecordFeatures(uris: Collection<String>) {
    if (uris.isNotEmpty()) RecordFeatures.deleteWhere { RecordFeatures.uri inList uris }
}

/**
 * The official status of each of [uris] that has one at [now] (segments/official-trail-status), read in one batch: closed when any feature
 * it lies along is closed, open when every one is open, none otherwise and while any dataset involved hasn't been read for
 * [STALE_INTERVALS] of its intervals. Only importer records have features, so only theirs get a status. With [orgs], a status names the
 * organization its source dataset's mapping names, while [orgs] gives a view of it (clubs/organization-accounts).
 */
@Suppress("ReturnCount") // Nothing to read, then nothing listed.
internal fun JdbcTransaction.officialStatusesOf(
    uris: Collection<String>,
    now: Instant,
    orgs: ((Collection<String>) -> Map<String, OrganizationView>)? = null,
): Map<String, OfficialStatus> {
    if (uris.isEmpty()) return emptyMap()
    val features =
        uris.distinct().inChunks { chunk ->
            RecordFeatures.selectAll()
                .where { RecordFeatures.uri inList chunk }
                .map { Triple(it[RecordFeatures.uri], it[RecordFeatures.sortIndex], it[RecordFeatures.feature]) }
        }
    if (features.isEmpty()) return emptyMap()
    val datasetIds = features.mapNotNull { FeatureKeys.datasetOf(it.third) }.distinct()
    val datasets =
        OfficialStatusDatasets.selectAll()
            .where { OfficialStatusDatasets.id inList datasetIds }
            .associateBy { it[OfficialStatusDatasets.id] }
    val states =
        datasetIds
            .filter { it in datasets }
            .flatMap { id ->
                val keys = features.filter { FeatureKeys.datasetOf(it.third) == id }.map { it.third.substringAfter(':') }.distinct()
                keys.inChunks { chunk ->
                    OfficialFeatureStatus.selectAll()
                        .where { (OfficialFeatureStatus.datasetId eq id) and (OfficialFeatureStatus.featureKey inList chunk) }
                        .map {
                            "$id:${it[OfficialFeatureStatus.featureKey]}" to
                                FeatureState(it[OfficialFeatureStatus.state], it[OfficialFeatureStatus.since])
                        }
                }
            }
            .toMap()
    val sets = datasets.mapValues { (_, row) ->
        DatasetState(row[OfficialStatusDatasets.setBy], row[OfficialStatusDatasets.intervalMs], row[OfficialStatusDatasets.lastSuccessAt])
    }
    val derived =
        features
            .groupBy({ it.first }, { it.second to it.third })
            .mapNotNull { (uri, listed) ->
                val ordered = listed.sortedBy { it.first }.map { it.second }
                derive(ordered, states, sets, now.toEpochMilliseconds())?.let { uri to (it to FeatureKeys.datasetOf(ordered.first())) }
            }
            .toMap()
    // The source is the first dataset's, so its organization is too.
    val orgOf = datasets.mapNotNull { (id, row) -> row[OfficialStatusDatasets.orgDid]?.let { id to it } }.toMap()
    val views = orgs?.invoke(derived.values.mapNotNull { (_, dataset) -> orgOf[dataset] }.distinct()).orEmpty()
    return derived.mapValues { (_, pair) ->
        val (status, dataset) = pair
        orgOf[dataset]?.let(views::get)?.let { status.copy(org = it) } ?: status
    }
}

/** A feature's state and when a poll first saw it. */
internal data class FeatureState(val state: String, val since: Long?)

/** What a status-bearing dataset says about itself: who sets it, how often it's read, and when it last was. */
internal data class DatasetState(val source: String, val intervalMs: Long, val lastSuccessAt: Long?)

/**
 * The status [features] (in the record's order) give at [nowMs] (segments/official-trail-status), or null for none: none when a feature's
 * dataset isn't polled, has never been read or has gone stale, or when any feature is neither closed nor open (unless another is closed).
 */
@Suppress("ReturnCount") // Each way a record ends up with no status.
internal fun derive(
    features: List<String>,
    states: Map<String, FeatureState>,
    datasets: Map<String, DatasetState>,
    nowMs: Long,
): OfficialStatus? {
    if (features.isEmpty()) return null
    val involved = features.map { FeatureKeys.datasetOf(it) ?: return null }.distinct()
    val sets = involved.map { datasets[it] ?: return null }
    val reads = sets.map { set -> set.lastSuccessAt?.takeIf { nowMs - it <= STALE_INTERVALS * set.intervalMs } ?: return null }
    val known = features.map { states[it] ?: FeatureState(OfficialState.UNKNOWN, null) }
    val closed = known.filter { it.state == OfficialState.CLOSED }
    val state =
        when {
            closed.isNotEmpty() -> OfficialTrailState.CLOSED
            known.all { it.state == OfficialState.OPEN } -> OfficialTrailState.OPEN
            else -> return null
        }
    // An unknown start was before the first poll: earlier than any known for a closure, passed over for an opening.
    val since =
        if (state == OfficialTrailState.CLOSED) closed.map { it.since }.takeIf { null !in it }?.filterNotNull()?.minOrNull()
        else known.mapNotNull { it.since }.maxOrNull()
    return OfficialStatus(
        state = state,
        since = since?.let(Instant::fromEpochMilliseconds),
        checkedAt = Instant.fromEpochMilliseconds(reads.min()),
        source = sets.first().source,
    )
}

/** How many intervals a dataset may go unread before its statuses are hidden. */
internal const val STALE_INTERVALS = 3
