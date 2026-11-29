package io.github.solcott.activitytracker.appview.segments

import io.github.solcott.activitytracker.appview.db.LineFitRefits
import io.github.solcott.activitytracker.appview.db.LineKind
import io.github.solcott.activitytracker.appview.db.SegmentCandidateRiders
import io.github.solcott.activitytracker.appview.db.SegmentCandidateRows
import io.github.solcott.activitytracker.appview.db.SegmentDatasets
import io.github.solcott.activitytracker.appview.db.SegmentEfforts
import io.github.solcott.activitytracker.appview.db.SegmentLineFits
import io.github.solcott.activitytracker.appview.db.Segments
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.app.SegmentRecord
import io.github.solcott.activitytracker.lexicon.app.SegmentSource
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.SegmentGeometry
import io.github.solcott.activitytracker.location.SegmentPass
import io.github.solcott.activitytracker.location.TimedPoint
import kotlin.math.roundToInt
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.isNotNull
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.batchUpsert
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll

// Line fit (segments/trail-data-quality): how far riders' tracks run from imported lines. Each effort or candidate ride keeps its own
// distance, so every path that drops it drops the distance too; a line's fit is kept only as an aggregate over enough athletes.

/** The dataset an importer segment from before datasets counts toward when its source is OSM. */
internal const val DATASET_OSM = "osm"

/** The dataset an importer segment from before datasets counts toward when its source isn't OSM: some agency, unknown which. */
internal const val DATASET_AGENCY = "agency"

/**
 * The median distance from [piece]'s points within [passes] to [line], in whole metres; null when no point lies within one. Only for an
 * importer's line: what the effort or ride records as its fit.
 */
internal fun passFit(piece: List<TimedPoint>, passes: List<SegmentPass>, line: List<GeoPoint>): Int? =
    medianOf(
            passes.flatMap { pass ->
                piece
                    .filter { it.t >= pass.start && it.t <= pass.end }
                    .map { SegmentGeometry.distanceToLineMeters(GeoPoint(it.lat, it.lng), line) }
            },
        )
        ?.let(::wholeMeters)

/**
 * A line's fit from each athlete's recorded distances: the median of each athlete's median, in whole metres, so an athlete counts once
 * however often they rode; null below [threshold] distinct athletes.
 */
internal fun lineFit(byAthlete: Map<String, List<Int>>, threshold: Int): Int? {
    val medians = byAthlete.values.mapNotNull { distances -> medianOf(distances.map(Int::toDouble)) }
    if (medians.size < threshold) return null
    return medianOf(medians)?.let(::wholeMeters)
}

internal fun medianOf(values: List<Double>): Double? {
    val sorted = values.sorted()
    if (sorted.isEmpty()) return null
    val mid = sorted.size / 2
    return if (sorted.size % 2 == 1) sorted[mid] else (sorted[mid - 1] + sorted[mid]) / 2
}

private fun wholeMeters(meters: Double): Int = meters.roundToInt().coerceIn(0, Short.MAX_VALUE.toInt())

/**
 * Marks [lines] (segment URIs or candidate ids) for the matcher to refit ([refitLines]); with [drop], first deletes their fits, for when
 * distances they drew on are going, so a fit never outlives the efforts or rides it came from.
 */
internal fun JdbcTransaction.markLinesForRefit(lines: Collection<String>, drop: Boolean) {
    if (lines.isEmpty()) return
    val ids = lines.toSet()
    if (drop) SegmentLineFits.deleteWhere { lineId inList ids }
    LineFitRefits.batchUpsert(ids, shouldReturnGeneratedValues = false) { this[LineFitRefits.lineId] = it }
}

/**
 * Deletes the candidate rides [where] selects, dropping the fits of the candidates they gave a distance to and marking those for refitting.
 * Every rider delete goes through here, as every effort delete goes through [deleteEfforts].
 */
internal fun JdbcTransaction.deleteCandidateRiders(where: SegmentCandidateRiders.() -> Op<Boolean>) {
    val fitted =
        SegmentCandidateRiders.select(SegmentCandidateRiders.candidateId)
            .where { SegmentCandidateRiders.where() and SegmentCandidateRiders.fitM.isNotNull() }
            .withDistinct()
            .map { it[SegmentCandidateRiders.candidateId] }
    SegmentCandidateRiders.deleteWhere { SegmentCandidateRiders.where() }
    markLinesForRefit(fitted, drop = true)
}

/** The line at [lineId] is a segment's (an AT-URI) rather than a staged candidate's. */
internal fun isSegmentLine(lineId: String): Boolean = lineId.startsWith("at://")

/**
 * Refits [lineIds]: each one's fit from its efforts' or rides' distances ([lineFit]) with its dataset, stored when it has one and deleted
 * otherwise, and its refit mark cleared.
 */
internal fun JdbcTransaction.refitLines(lineIds: Collection<String>, threshold: Int) {
    if (lineIds.isEmpty()) return
    val ids = lineIds.toSet()
    val (segments, candidates) = ids.partition(::isSegmentLine)
    val fits = mutableMapOf<String, Int>()
    if (segments.isNotEmpty()) {
        SegmentEfforts.select(SegmentEfforts.segmentUri, SegmentEfforts.authorDid, SegmentEfforts.fitM)
            .where { (SegmentEfforts.segmentUri inList segments) and SegmentEfforts.fitM.isNotNull() }
            .groupBy({ it[SegmentEfforts.segmentUri] }) { it[SegmentEfforts.authorDid] to checkNotNull(it[SegmentEfforts.fitM]).toInt() }
            .forEach { (line, rides) -> lineFit(rides.groupBy({ it.first }, { it.second }), threshold)?.let { fits[line] = it } }
    }
    if (candidates.isNotEmpty()) {
        SegmentCandidateRiders.select(SegmentCandidateRiders.candidateId, SegmentCandidateRiders.authorDid, SegmentCandidateRiders.fitM)
            .where { (SegmentCandidateRiders.candidateId inList candidates) and SegmentCandidateRiders.fitM.isNotNull() }
            .groupBy({ it[SegmentCandidateRiders.candidateId] }) {
                it[SegmentCandidateRiders.authorDid] to checkNotNull(it[SegmentCandidateRiders.fitM]).toInt()
            }
            .forEach { (line, rides) -> lineFit(rides.groupBy({ it.first }, { it.second }), threshold)?.let { fits[line] = it } }
    }
    val datasets = datasetsOf(fits.keys)
    SegmentLineFits.deleteWhere { lineId inList (ids - fits.keys) }
    SegmentLineFits.batchUpsert(fits.entries.filter { it.key in datasets }, shouldReturnGeneratedValues = false) { (line, fit) ->
        this[SegmentLineFits.lineId] = line
        this[SegmentLineFits.lineKind] = if (isSegmentLine(line)) LineKind.SEGMENT else LineKind.CANDIDATE
        this[SegmentLineFits.dataset] = datasets.getValue(line)
        this[SegmentLineFits.fitM] = fit
    }
    LineFitRefits.deleteWhere { lineId inList ids }
}

/** Refits up to [limit] marked lines ([markLinesForRefit]); how many. */
internal fun JdbcTransaction.refitMarkedLines(threshold: Int, limit: Int): Int {
    val marked = LineFitRefits.selectAll().limit(limit).map { it[LineFitRefits.lineId] }
    refitLines(marked, threshold)
    return marked.size
}

/**
 * The dataset of each of [lines] still indexed or staged: a candidate's or an importer segment's recorded one ([SegmentDatasets], by
 * candidate id or record key), else [DATASET_OSM] or [DATASET_AGENCY] by its source.
 */
internal fun JdbcTransaction.datasetsOf(lines: Collection<String>): Map<String, String> {
    if (lines.isEmpty()) return emptyMap()
    val keyOf = lines.associateWith { if (isSegmentLine(it)) it.substringAfterLast('/') else it }
    val recorded =
        SegmentDatasets.selectAll()
            .where { SegmentDatasets.candidateId inList keyOf.values.toSet() }
            .associate { it[SegmentDatasets.candidateId] to it[SegmentDatasets.dataset] }
    val (segments, candidates) = lines.partition(::isSegmentLine)
    val sources = mutableMapOf<String, String>()
    if (segments.isNotEmpty()) {
        Segments.select(Segments.uri, Segments.record)
            .where { Segments.uri inList segments }
            .forEach { row ->
                sources[row[Segments.uri]] =
                    runCatching { AtJson.decodeFromString(SegmentRecord.serializer(), row[Segments.record]).source }.getOrDefault("")
            }
    }
    if (candidates.isNotEmpty()) {
        SegmentCandidateRows.select(SegmentCandidateRows.id, SegmentCandidateRows.dataSource)
            .where { SegmentCandidateRows.id inList candidates }
            .forEach { sources[it[SegmentCandidateRows.id]] = it[SegmentCandidateRows.dataSource] }
    }
    return sources.mapValues { (line, source) ->
        recorded[keyOf.getValue(line)] ?: if (source == SegmentSource.OSM) DATASET_OSM else DATASET_AGENCY
    }
}

/** The fit of every line with one, by line id: what [refitLines] stored. Exposed for tests. */
internal fun JdbcTransaction.lineFits(): Map<String, Int> =
    SegmentLineFits.selectAll().associate { it[SegmentLineFits.lineId] to it[SegmentLineFits.fitM] }
