package io.github.solcott.activitytracker.appview.segments

import io.github.solcott.activitytracker.appview.api.TrailAttributesSanitizer
import io.github.solcott.activitytracker.appview.db.DatasetQualityRows
import io.github.solcott.activitytracker.appview.db.IN_LIST_CHUNK
import io.github.solcott.activitytracker.appview.db.SegmentCandidateRiders
import io.github.solcott.activitytracker.appview.db.SegmentCandidateRows
import io.github.solcott.activitytracker.appview.db.SegmentEfforts
import io.github.solcott.activitytracker.appview.db.SegmentLineFits
import io.github.solcott.activitytracker.appview.db.Segments
import io.github.solcott.activitytracker.appview.db.inChunks
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.index.LIVE_STATUSES
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.SegmentRecord
import io.github.solcott.activitytracker.lexicon.app.TrailAttributes
import io.github.solcott.activitytracker.lexicon.app.TrailDetail
import io.github.solcott.activitytracker.lexicon.app.TrailSource
import io.github.solcott.activitytracker.location.medianOf
import kotlin.math.roundToInt
import kotlin.time.Clock
import kotlinx.coroutines.yield
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.isNotNull
import org.jetbrains.exposed.v1.core.max
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.batchInsert
import org.jetbrains.exposed.v1.jdbc.deleteAll
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll

/**
 * One trail detail's correction count for a dataset (segments/trail-data-quality): [imported] segments serve it from the importer, and
 * riders have adopted a different value on [corrected] of those. From adopted values only, never votes or voters.
 */
@Serializable data class DetailCorrections(val detail: String, val imported: Int, val corrected: Int)

internal val CORRECTIONS = ListSerializer(DetailCorrections.serializer())

/** How long [DatasetQualityRows] may go without being recomputed before the hourly pass queues the `quality` job. */
internal const val QUALITY_MAX_AGE_MS = 24L * 60 * 60 * 1000

/**
 * The `quality` job (segments/trail-data-quality): refits every imported line ([refitLines]), then replaces [DatasetQualityRows] with each
 * dataset's fit (the median of its fitted lines' fits), its fitted and unfitted line counts, and its correction counts per detail. A
 * dataset's lines are [importer]'s live segments and its staged candidates not yet published. Holds no athlete ids or counts. Exposed for
 * tests.
 */
internal fun JdbcTransaction.computeDatasetQuality(importer: Did?, threshold: Int, now: Long) {
    refitAllLines(threshold)
    val prefix = importer?.let { "at://${it.value}/${Nsid.FEED_SEGMENT}/" }
    val segments =
        if (importer == null) emptyList()
        else
            Segments.select(Segments.uri, Segments.record, Segments.trailCommunity)
                .where { (Segments.authorDid eq importer.value) and (Segments.status inList LIVE_STATUSES) }
                .map { Triple(it[Segments.uri], it[Segments.record], it[Segments.trailCommunity]) }
    val published = segments.mapTo(mutableSetOf()) { it.first.removePrefix(prefix.orEmpty()) }
    val candidates = SegmentCandidateRows.select(SegmentCandidateRows.id).map { it[SegmentCandidateRows.id] }.filter { it !in published }
    val lines = segments.map { it.first } + candidates
    val datasets = lines.inChunks { datasetsOf(it).entries }.associate { it.key to it.value }
    val fits = SegmentLineFits.selectAll().associate { it[SegmentLineFits.lineId] to it[SegmentLineFits.fitM] }

    val corrections = mutableMapOf<String, MutableMap<String, IntArray>>()
    val imported = segments.mapNotNull { (uri, record, community) ->
        val dataset = datasets[uri]
        val trail = runCatching {
            AtJson.decodeFromString(SegmentRecord.serializer(), record).trail
        }
            .getOrNull()
            ?.let(TrailAttributesSanitizer::clean)
        if (dataset == null || trail == null) null else Triple(dataset, trail, community)
    }
    for ((dataset, trail, community) in imported) {
        val byDataset = corrections.getOrPut(dataset) { sortedMapOf() }
        countCorrections(trail, communityOf(community)).forEach { (detail, corrected) ->
            val counts = byDataset.getOrPut(detail) { IntArray(2) }
            counts[0]++
            if (corrected) counts[1]++
        }
    }

    val byDataset = lines.mapNotNull { line -> datasets[line]?.let { it to fits[line] } }.groupBy({ it.first }, { it.second })
    DatasetQualityRows.deleteAll()
    DatasetQualityRows.batchInsert(byDataset.entries.sortedBy { it.key }, shouldReturnGeneratedValues = false) { (dataset, lineFits) ->
        val fitted = lineFits.filterNotNull()
        this[DatasetQualityRows.dataset] = dataset
        this[DatasetQualityRows.fitM] = medianOf(fitted.map(Int::toDouble))?.roundToInt()
        this[DatasetQualityRows.fittedLines] = fitted.size
        this[DatasetQualityRows.unfittedLines] = lineFits.size - fitted.size
        this[DatasetQualityRows.corrections] =
            AtJson.encodeToString(
                CORRECTIONS,
                corrections[dataset].orEmpty().map { (detail, counts) -> DetailCorrections(detail, counts[0], counts[1]) },
            )
        this[DatasetQualityRows.computedAt] = now
    }
}

/**
 * For each detail [imported] serves from the importer (not already a community value), whether riders corrected it: an adopted [community]
 * value for that detail that differs from the importer's. An adopted value equal to the importer's is a confirmation.
 */
internal fun countCorrections(imported: TrailAttributes, community: List<CommunityValue>): Map<String, Boolean> {
    val adopted = community.associateBy { it.detail }
    return TrailDetail.detailsOf(imported)
        .filter { imported.sources?.of(it) != TrailSource.COMMUNITY }
        .associateWith { detail ->
            val value = adopted[detail]?.value?.let(TrailAttributesSanitizer::clean) ?: return@associateWith false
            normalizedValue(detail, value) != normalizedValue(detail, imported)
        }
}

/**
 * The matcher's line fit and dataset quality steps (segments/trail-data-quality): refitting marked lines each round, queueing the `quality`
 * job when datasets' quality is a day old, and running it. A line's fit is kept only from [activeAthletes] distinct athletes.
 */
class DatasetQualityPasses(
    private val db: Database,
    private val jobs: SegmentJobs,
    private val clock: Clock,
    private val activeAthletes: Int,
    private val importer: Did?,
) {
    /** Refits every line marked since, [REFIT_BATCH] at a time; how many. Exposed for tests. */
    suspend fun refitLines(): Int {
        var refitted = 0
        while (true) {
            val n = db.tx { refitMarkedLines(activeAthletes, REFIT_BATCH) }
            refitted += n
            if (n < REFIT_BATCH) return refitted
            yield()
        }
    }

    /** The `quality` job: every imported line's fit and each dataset's quality ([computeDatasetQuality]). Exposed for tests. */
    suspend fun computeQuality() {
        val now = clock.now().toEpochMilliseconds()
        db.tx { computeDatasetQuality(importer, activeAthletes, now) }
    }

    /** Queues the `quality` job when datasets' quality is [QUALITY_MAX_AGE_MS] old or was never computed. */
    suspend fun queueQualityIfStale() {
        val now = clock.now().toEpochMilliseconds()
        db.tx {
            val latest = DatasetQualityRows.computedAt.max()
            val at = DatasetQualityRows.select(latest).firstOrNull()?.get(latest)
            if (at == null || now - at >= QUALITY_MAX_AGE_MS) jobs.enqueueQuality(now)
        }
    }

    private companion object {
        const val REFIT_BATCH = 500
    }
}

/** Refits every line with a recorded distance or a stored fit, [CHUNK] at a time. */
private fun JdbcTransaction.refitAllLines(threshold: Int) {
    val lines =
        SegmentEfforts.select(SegmentEfforts.segmentUri)
            .where { SegmentEfforts.fitM.isNotNull() }
            .withDistinct()
            .mapTo(mutableSetOf()) { it[SegmentEfforts.segmentUri] }
    SegmentCandidateRiders.select(SegmentCandidateRiders.candidateId)
        .where { SegmentCandidateRiders.fitM.isNotNull() }
        .withDistinct()
        .mapTo(lines) { it[SegmentCandidateRiders.candidateId] }
    SegmentLineFits.select(SegmentLineFits.lineId).mapTo(lines) { it[SegmentLineFits.lineId] }
    lines.chunked(IN_LIST_CHUNK).forEach { refitLines(it, threshold) }
}
