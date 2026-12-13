package io.github.solcott.activitytracker.appview.api

import io.github.solcott.activitytracker.appview.db.ImportQuality
import io.github.solcott.activitytracker.appview.db.SegmentCandidateCells
import io.github.solcott.activitytracker.appview.db.SegmentCandidateRows
import io.github.solcott.activitytracker.appview.db.SegmentDatasets
import io.github.solcott.activitytracker.appview.db.Segments
import io.github.solcott.activitytracker.appview.db.SubjectHandoffs
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.index.LIVE_STATUSES
import io.github.solcott.activitytracker.appview.index.MAX_NAME_LENGTH
import io.github.solcott.activitytracker.appview.index.MAX_TOKEN_LENGTH
import io.github.solcott.activitytracker.appview.index.duplicatesOf
import io.github.solcott.activitytracker.appview.index.linkCoveredHandoffs
import io.github.solcott.activitytracker.appview.index.setBox
import io.github.solcott.activitytracker.appview.index.validAttribution
import io.github.solcott.activitytracker.appview.index.validKind
import io.github.solcott.activitytracker.appview.index.validLine
import io.github.solcott.activitytracker.appview.index.validName
import io.github.solcott.activitytracker.appview.segments.FeatureKeys
import io.github.solcott.activitytracker.appview.segments.SegmentJobs
import io.github.solcott.activitytracker.appview.segments.deleteCandidateRiders
import io.github.solcott.activitytracker.appview.segments.publishedCandidateUri
import io.github.solcott.activitytracker.appview.segments.requireImporter
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.CheckSegmentCandidates
import io.github.solcott.activitytracker.lexicon.app.DatasetAgreement
import io.github.solcott.activitytracker.lexicon.app.DatasetQuality
import io.github.solcott.activitytracker.lexicon.app.FinishSegmentCandidates
import io.github.solcott.activitytracker.lexicon.app.GetHandoffs
import io.github.solcott.activitytracker.lexicon.app.GetRiddenSegmentCandidates
import io.github.solcott.activitytracker.lexicon.app.GetSegmentLines
import io.github.solcott.activitytracker.lexicon.app.MAX_BYTES
import io.github.solcott.activitytracker.lexicon.app.OfficialFeatures
import io.github.solcott.activitytracker.lexicon.app.Paging
import io.github.solcott.activitytracker.lexicon.app.PutSegmentCandidates
import io.github.solcott.activitytracker.lexicon.app.SegmentCandidate
import io.github.solcott.activitytracker.lexicon.app.SegmentCandidateCheck
import io.github.solcott.activitytracker.lexicon.app.SegmentCandidateRejection
import io.github.solcott.activitytracker.lexicon.app.SegmentCandidates
import io.github.solcott.activitytracker.lexicon.app.SegmentClimbs
import io.github.solcott.activitytracker.lexicon.app.SegmentKind
import io.github.solcott.activitytracker.lexicon.app.SegmentQualityReport
import io.github.solcott.activitytracker.lexicon.app.SegmentRecord
import io.github.solcott.activitytracker.lexicon.app.SubjectHandoff
import io.github.solcott.activitytracker.lexicon.app.of
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.SegmentCells
import io.github.solcott.activitytracker.location.SegmentGeometry
import kotlin.math.roundToLong
import kotlin.time.Clock
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greater
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.isNull
import org.jetbrains.exposed.v1.core.neq
import org.jetbrains.exposed.v1.core.notExists
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.andWhere
import org.jetbrains.exposed.v1.jdbc.batchInsert
import org.jetbrains.exposed.v1.jdbc.batchUpsert
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.upsert

/**
 * The segment importer's calls (segments/segment-candidates), refused with `NotImporter` to anyone but [importer], and to everyone when
 * it's null. Candidates are public lines staged here before they're published; their riders, counted by the matcher from usable segment
 * tracks, are private, and only whether a candidate is ridden is ever revealed.
 */
@Suppress("TooManyFunctions") // One handler per importer call.
class SegmentCandidateViews(
    private val db: Database,
    private val importer: Did?,
    private val jobs: SegmentJobs,
    private val clock: Clock = Clock.System,
) {
    /**
     * Stores or replaces each valid candidate by its id, returning the rest with why. One whose line and sport are unchanged keeps its
     * riders and ridden; a new or changed one loses them, gets its cells again and is queued to be counted against past tracks. Candidates
     * are validated before the transaction, which then writes the whole batch in a fixed number of statements, so a batch's time doesn't
     * grow with round trips to the database. An id given twice is staged as its last valid copy.
     */
    suspend fun put(caller: Did, input: PutSegmentCandidates.Input): PutSegmentCandidates.Output {
        requireImporter(caller)
        requireRun(input.region, input.revision)
        if (input.candidates.size > SegmentCandidates.MAX_BATCH) {
            invalidRequest("At most ${SegmentCandidates.MAX_BATCH} candidates per call, not ${input.candidates.size}")
        }
        val now = clock.now().toEpochMilliseconds()
        val rejected = mutableListOf<SegmentCandidateRejection>()
        val valid = linkedMapOf<String, Staged>()
        for (candidate in input.candidates) {
            try {
                valid[candidate.id] = validated(candidate)
            } catch (e: IllegalArgumentException) {
                rejected += SegmentCandidateRejection(candidate.id.take(SegmentCandidates.MAX_ID_LENGTH), reason = e.message ?: "invalid")
            }
        }
        if (valid.isNotEmpty())
            db.tx {
                stage(valid.values, input.region, input.revision, now)
                recordDatasets(valid.values)
            }
        return PutSegmentCandidates.Output(rejected)
    }

    /**
     * Removes the region's candidates staged in any other revision, with their cells, riders and line fits, and stores the run's quality
     * report in place of the region's earlier one when given (segments/segment-import). A report over [SegmentQualityReport.MAX_BYTES]
     * encoded, or outside the lexicon's limits ([validReport]), isn't stored, and the run still finishes.
     */
    suspend fun finish(caller: Did, input: FinishSegmentCandidates.Input): FinishSegmentCandidates.Output {
        requireImporter(caller)
        requireRun(input.region, input.revision)
        val report = input.quality?.let { AtJson.encodeToString(SegmentQualityReport.serializer(), it) }
        val storeReport =
            report != null && validReport(checkNotNull(input.quality)) && report.encodeToByteArray().size <= SegmentQualityReport.MAX_BYTES
        val now = clock.now().toEpochMilliseconds()
        val removed = db.tx {
            val stale =
                SegmentCandidateRows.select(SegmentCandidateRows.id)
                    .where { (SegmentCandidateRows.region eq input.region) and (SegmentCandidateRows.revision neq input.revision) }
                    .map { it[SegmentCandidateRows.id] }
            if (stale.isNotEmpty()) {
                deleteCandidateRiders { candidateId inList stale }
                SegmentCandidateCells.deleteWhere { candidateId inList stale }
                SegmentCandidateRows.deleteWhere { id inList stale }
            }
            if (storeReport) {
                ImportQuality.upsert {
                    it[region] = input.region
                    it[revision] = input.revision
                    it[ImportQuality.report] = checkNotNull(report)
                    it[finishedAt] = now
                }
            }
            stale.size
        }
        return FinishSegmentCandidates.Output(removed, qualityStored = storeReport.takeIf { report != null })
    }

    /**
     * The region's ridden candidates by id, as staged: no counts, athletes or dates. A candidate the importer already published, as a
     * segment of its own keyed by the candidate's id (segments/segment-import), is left out whatever that segment's status.
     */
    suspend fun ridden(caller: Did, params: GetRiddenSegmentCandidates.Params): GetRiddenSegmentCandidates.Output {
        requireImporter(caller)
        requireRegion(params.region)
        val published = publishedCandidateUri(caller)
        val limit = Paging.clamp(params.limit, max = SegmentCandidates.MAX_BATCH)
        val page = db.tx {
            SegmentCandidateRows.selectAll()
                .where {
                    (SegmentCandidateRows.region eq params.region) and
                        (SegmentCandidateRows.ridden eq true) and
                        notExists(Segments.select(Segments.uri).where { Segments.uri eq published })
                }
                .apply { params.cursor?.let { cursor -> andWhere { SegmentCandidateRows.id greater cursor } } }
                .orderBy(SegmentCandidateRows.id to SortOrder.ASC)
                .limit(limit)
                .map(::stagedCandidate)
        }
        return GetRiddenSegmentCandidates.Output(page, cursor = nextCursor(page, limit) { it.id })
    }

    /**
     * The live run segments crossing a box (segments/segment-paths), by URI, with their lines and sport groups: what the importer needs to
     * publish the trails and roads they lie on. Segments are public records, so this reveals nothing new.
     */
    suspend fun segmentLines(caller: Did, params: GetSegmentLines.Params): GetSegmentLines.Output {
        requireImporter(caller)
        requireSearchBox(params.minLat, params.minLng, params.maxLat, params.maxLng)
        val box = SearchBox(params.minLat, params.minLng, params.maxLat, params.maxLng)
        val limit = Paging.clamp(params.limit, max = GetSegmentLines.MAX_LIMIT)
        val page = db.tx {
            Segments.select(Segments.uri, Segments.sport, Segments.line)
                .where { (Segments.status inList LIVE_STATUSES) and (Segments.kind eq SegmentKind.RUN) and segmentsNear(box) }
                .apply { params.cursor?.let { cursor -> andWhere { Segments.uri greater cursor } } }
                .orderBy(Segments.uri to SortOrder.ASC)
                .limit(limit)
                .map { GetSegmentLines.SegmentLine(AtUri(it[Segments.uri]), sport = it[Segments.sport], line = it[Segments.line]) }
        }
        return GetSegmentLines.Output(page, cursor = nextCursor(page, limit) { it.uri.value })
    }

    /**
     * Pending handoffs by id (segments/segment-handoffs): first links each one a live segment or site now duplicates to it, so only those
     * the importer should republish are listed. Holds only what the removed record held: no riders, divers or creator.
     */
    suspend fun handoffs(caller: Did, params: GetHandoffs.Params): GetHandoffs.Output {
        requireImporter(caller)
        val limit = Paging.clamp(params.limit, max = SegmentCandidates.MAX_BATCH)
        val page = db.tx {
            linkCoveredHandoffs()
            SubjectHandoffs.selectAll()
                .where { SubjectHandoffs.successorUri.isNull() }
                .apply { params.cursor?.let { cursor -> andWhere { SubjectHandoffs.id greater cursor } } }
                .orderBy(SubjectHandoffs.id to SortOrder.ASC)
                .limit(limit)
                .map { row ->
                    SubjectHandoff(
                        id = row[SubjectHandoffs.id],
                        kind = row[SubjectHandoffs.kind],
                        name = row[SubjectHandoffs.originalName],
                        sport = row[SubjectHandoffs.sport],
                        segmentKind = row[SubjectHandoffs.segmentKind],
                        line = row[SubjectHandoffs.line],
                        lat = row[SubjectHandoffs.latE7],
                        lng = row[SubjectHandoffs.lngE7],
                        radius = row[SubjectHandoffs.radiusM],
                        siteKind = row[SubjectHandoffs.siteKind],
                    )
                }
        }
        return GetHandoffs.Output(page, cursor = nextCursor(page, limit) { it.id })
    }

    /**
     * The duplicate test `checkSegment` and indexing apply (segments/segment-import), run on each of the region's staged candidates named
     * in [input] against the live segments the importer is served, in one transaction; writes nothing. Each comes with the candidate as
     * staged, which the importer publishes. An id not staged in the region is left out, and so is a staged line that no longer decodes.
     */
    suspend fun check(caller: Did, input: CheckSegmentCandidates.Input): CheckSegmentCandidates.Output {
        requireImporter(caller)
        requireRegion(input.region)
        if (input.ids.size > SegmentCandidates.MAX_BATCH)
            invalidRequest("At most ${SegmentCandidates.MAX_BATCH} ids per call, not ${input.ids.size}")
        val checked = db.tx {
            SegmentCandidateRows.selectAll()
                .where { (SegmentCandidateRows.region eq input.region) and (SegmentCandidateRows.id inList input.ids.distinct()) }
                .mapNotNull { row ->
                    val line = SegmentGeometry.decodePolyline(row[SegmentCandidateRows.line]) ?: return@mapNotNull null
                    val uris = duplicatesOf(row[SegmentCandidateRows.sport], row[SegmentCandidateRows.kind], line)
                    val served =
                        if (uris.isEmpty()) {
                            emptySet()
                        } else {
                            Segments.select(Segments.uri)
                                .where { (Segments.uri inList uris) and served(importer, Segments.authorDid, Segments.uri, Segments.cid) }
                                .mapTo(mutableSetOf()) { it[Segments.uri] }
                        }
                    val id = row[SegmentCandidateRows.id]
                    id to
                        SegmentCandidateCheck(id, duplicates = uris.filter { it in served }.map(::AtUri), candidate = stagedCandidate(row))
                }
                .toMap()
        }
        return CheckSegmentCandidates.Output(input.ids.distinct().mapNotNull(checked::get))
    }

    /** A staged candidate's row as the importer sent it: no counts, athletes or dates. */
    private fun stagedCandidate(row: ResultRow) =
        SegmentCandidate(
            id = row[SegmentCandidateRows.id],
            sport = row[SegmentCandidateRows.sport],
            name = row[SegmentCandidateRows.name],
            line = row[SegmentCandidateRows.line],
            source = row[SegmentCandidateRows.dataSource],
            license = row[SegmentCandidateRows.license],
            attribution = row[SegmentCandidateRows.attribution],
            kind = row[SegmentCandidateRows.kind].takeIf { it != SegmentKind.RUN },
            trackType = row[SegmentCandidateRows.trackType],
            oneWay = true.takeIf { row[SegmentCandidateRows.oneWay] },
            climb = SegmentClimbs.of(row[SegmentCandidateRows.climb]),
            trail = TrailAttributesSanitizer.decoded(row[SegmentCandidateRows.trail]),
            features = row[SegmentCandidateRows.features]?.lines()?.filter { it.isNotEmpty() }?.ifEmpty { null },
        )

    /** A candidate that passed validation, with its decoded line. */
    private class Staged(
        val candidate: SegmentCandidate,
        val name: String,
        val kind: String,
        val line: List<GeoPoint>,
        val attribution: String?,
        /** Its dataset, when it names a valid one. */
        val dataset: String?,
    ) {
        /** Its track type, on a track only. */
        val trackType: String?
            get() = candidate.trackType.takeIf { kind == SegmentKind.TRACK }
    }

    /**
     * Whether [report] keeps `importer.defs#qualityReport`'s limits: at most [MAX_REPORT_DATASETS] datasets with at most
     * [MAX_REPORT_DETAILS] completeness counts each, at most [MAX_REPORT_AGREEMENT] agreements, dataset ids as candidate ids are, details
     * at most [SegmentCandidates.MAX_ID_LENGTH] characters, and no negative count.
     */
    private fun validReport(report: SegmentQualityReport): Boolean =
        report.datasets.size <= MAX_REPORT_DATASETS &&
            report.datasets.all(::validDataset) &&
            report.agreement.orEmpty().let { it.size <= MAX_REPORT_AGREEMENT && it.all(::validAgreement) }

    private fun validDataset(d: DatasetQuality): Boolean =
        SegmentCandidates.ID_PATTERN.matches(d.dataset) &&
            minOf(d.features, d.sparseLines, d.spikes, d.missedJunctions) >= 0 &&
            d.completeness.orEmpty().let { c -> c.size <= MAX_REPORT_DETAILS && c.all { validDetail(it.detail) && it.given >= 0 } }

    private fun validAgreement(a: DatasetAgreement): Boolean =
        SegmentCandidates.ID_PATTERN.matches(a.dataset) &&
            SegmentCandidates.ID_PATTERN.matches(a.other) &&
            validDetail(a.detail) &&
            minOf(a.sharedMeters, a.agreedMeters) >= 0

    private fun validDetail(detail: String) = detail.length <= SegmentCandidates.MAX_ID_LENGTH

    /**
     * Records each candidate's dataset (segments/trail-data-quality) by its id, for the segment published from it too; never deleted, so a
     * segment keeps its dataset once its candidate leaves staging. A dataset that isn't a valid id is left as it was.
     */
    private fun JdbcTransaction.recordDatasets(batch: Collection<Staged>) {
        val named = batch.mapNotNull { staged -> staged.dataset?.let { staged.candidate.id to it } }
        if (named.isEmpty()) return
        SegmentDatasets.batchUpsert(named, shouldReturnGeneratedValues = false) { (id, dataset) ->
            this[SegmentDatasets.candidateId] = id
            this[SegmentDatasets.dataset] = dataset
        }
    }

    /** Validates [candidate] as a segment is validated, and its attribution; throws [IllegalArgumentException] naming what's wrong. */
    private fun validated(candidate: SegmentCandidate): Staged {
        require(SegmentCandidates.ID_PATTERN.matches(candidate.id)) { "an id that isn't 1 to 64 of a-z, 0-9 and -" }
        require(candidate.line.length <= MAX_LINE_LENGTH) { "a line over $MAX_LINE_LENGTH characters" }
        require(candidate.source.length <= MAX_TOKEN_LENGTH && candidate.license.length <= MAX_TOKEN_LENGTH) {
            "a source or licence over $MAX_TOKEN_LENGTH characters"
        }
        val name = validName(candidate.name)
        val kind = validKind(candidate.sport, candidate.kind, fromImporter = true, trackType = candidate.trackType)
        val line = validLine(candidate.sport, candidate.line, kind)
        val dataset = candidate.dataset?.takeIf(SegmentCandidates.ID_PATTERN::matches)
        return Staged(candidate, name, kind, line, validAttribution(candidate.attribution), dataset)
    }

    /** Stores [batch], clearing the riders and replacing the cells of the new and changed candidates, and queues those to be counted. */
    private fun JdbcTransaction.stage(batch: Collection<Staged>, region: String, revision: String, now: Long) {
        val old =
            SegmentCandidateRows.select(
                    SegmentCandidateRows.id,
                    SegmentCandidateRows.line,
                    SegmentCandidateRows.sport,
                    SegmentCandidateRows.kind,
                    SegmentCandidateRows.trackType,
                    SegmentCandidateRows.ridden,
                )
                .where { SegmentCandidateRows.id inList batch.map { it.candidate.id } }
                .associateBy { it[SegmentCandidateRows.id] }
        val changed = batch.filter { staged ->
            val row = old[staged.candidate.id]
            row == null ||
                row[SegmentCandidateRows.line] != staged.candidate.line ||
                row[SegmentCandidateRows.sport] != staged.candidate.sport ||
                row[SegmentCandidateRows.kind] != staged.kind ||
                row[SegmentCandidateRows.trackType] != staged.trackType
        }
        val changedIds = changed.mapTo(mutableSetOf()) { it.candidate.id }
        SegmentCandidateRows.batchUpsert(batch, shouldReturnGeneratedValues = false) { staged ->
            val candidate = staged.candidate
            val line = staged.line
            this[SegmentCandidateRows.id] = candidate.id
            this[SegmentCandidateRows.region] = region
            this[SegmentCandidateRows.revision] = revision
            this[SegmentCandidateRows.sport] = candidate.sport
            this[SegmentCandidateRows.kind] = staged.kind
            this[SegmentCandidateRows.trackType] = staged.trackType
            this[SegmentCandidateRows.name] = staged.name.take(MAX_NAME_LENGTH)
            this[SegmentCandidateRows.line] = candidate.line
            this[SegmentCandidateRows.distanceM] = SegmentGeometry.lengthMeters(line).roundToLong()
            setBox(line, SegmentCandidateRows)
            this[SegmentCandidateRows.dataSource] = candidate.source
            this[SegmentCandidateRows.license] = candidate.license
            this[SegmentCandidateRows.attribution] = staged.attribution
            this[SegmentCandidateRows.oneWay] = candidate.oneWay == true
            this[SegmentCandidateRows.climb] = SegmentClimbs.of(candidate.climb)
            this[SegmentCandidateRows.trail] = TrailAttributesSanitizer.encoded(candidate.trail)
            this[SegmentCandidateRows.features] =
                FeatureKeys.cleaned(candidate.features, OfficialFeatures.MAX_ON_SEGMENT).ifEmpty { null }?.joinToString("\n")
            this[SegmentCandidateRows.ridden] = candidate.id !in changedIds && old.getValue(candidate.id)[SegmentCandidateRows.ridden]
            this[SegmentCandidateRows.stagedAt] = now
        }
        if (changedIds.isEmpty()) return
        deleteCandidateRiders { candidateId inList changedIds }
        SegmentCandidateCells.deleteWhere { candidateId inList changedIds }
        SegmentCandidateCells.batchInsert(
            changed.flatMap { staged -> SegmentCells.cellsOf(staged.line).map { staged.candidate.id to it } },
        ) { (id, cell) ->
            this[SegmentCandidateCells.cell] = cell
            this[SegmentCandidateCells.candidateId] = id
        }
        jobs.enqueueCandidates(changedIds, now)
    }

    private fun requireImporter(caller: Did) {
        importer.requireImporter(caller, "use candidate calls")
    }

    private fun requireRun(region: String, revision: String) {
        requireRegion(region)
        if (revision.isEmpty() || revision.length > SegmentCandidates.MAX_REVISION_LENGTH) {
            invalidRequest("A revision must be 1 to ${SegmentCandidates.MAX_REVISION_LENGTH} characters")
        }
    }

    private fun requireRegion(region: String) {
        if (!SegmentCandidates.ID_PATTERN.matches(region)) invalidRequest("A region must be 1 to 64 of a-z, 0-9 and -")
    }

    private companion object {
        /** `importer.defs#candidate.line`'s maxLength, as `feed.segment#line`'s. */
        const val MAX_LINE_LENGTH = SegmentRecord.MAX_LINE_LENGTH

        /** `importer.defs#qualityReport`'s array limits. */
        const val MAX_REPORT_DATASETS = 64
        const val MAX_REPORT_DETAILS = 64
        const val MAX_REPORT_AGREEMENT = 2048
    }
}
