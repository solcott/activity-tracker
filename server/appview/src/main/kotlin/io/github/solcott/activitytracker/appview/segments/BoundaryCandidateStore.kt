package io.github.solcott.activitytracker.appview.segments

import io.github.solcott.activitytracker.appview.api.invalidRequest
import io.github.solcott.activitytracker.appview.db.BoundaryCandidates
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.Boundary as StagedBoundary
import io.github.solcott.activitytracker.lexicon.app.FinishBoundaries
import io.github.solcott.activitytracker.lexicon.app.PutBoundaries
import io.github.solcott.activitytracker.lexicon.app.SegmentCandidateRejection
import io.github.solcott.activitytracker.lexicon.app.SegmentCandidates
import kotlin.time.Clock
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.like
import org.jetbrains.exposed.v1.core.lowerCase
import org.jetbrains.exposed.v1.core.neq
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.upsert

/** A staged boundary as the picker lists it: never its geometry, which [BoundaryCandidateStore.pick] reads for the one chosen. */
data class BoundaryChoice(
    val dataset: String,
    val key: String,
    val name: String,
    val kind: String,
    val box: StewardBox,
    val datasetTitle: String,
    val license: String,
    val attribution: String?,
) {
    /** How the picker names it in a form: `dataset/key`. */
    val id: String
        get() = "$dataset/$key"

    /** What an approval records as the boundary's source: the dataset, who to credit, and its licence. */
    val source: String
        get() = listOfNotNull(datasetTitle, attribution, license).joinToString(" · ")
}

/** A picked boundary with its GeoJSON and its shape, for the approval to store and the picker to draw. */
data class PickedBoundary(val choice: BoundaryChoice, val geometry: String, val shape: Boundary)

/**
 * Public jurisdiction boundaries (clubs/organization-accounts): the segment importer stages them by dataset and revision
 * (`importer.putBoundaries`, `finishBoundaries`), refused with `NotImporter` to anyone else, and operators pick one on the admin site's
 * Stewards page as a land manager's boundary. Nothing here is private and no XRPC view serves it.
 */
class BoundaryCandidateStore(private val db: Database, private val importer: Did?, private val clock: Clock = Clock.System) {
    /**
     * Stores or replaces each valid boundary by its key, returning the rest with why. A key given twice is staged as its last valid copy.
     */
    suspend fun put(caller: Did, input: PutBoundaries.Input): PutBoundaries.Output {
        importer.requireImporter(caller, "stage boundaries")
        requireRun(input.dataset, input.revision)
        if (input.boundaries.size > MAX_BATCH) invalidRequest("At most $MAX_BATCH boundaries per call, not ${input.boundaries.size}")
        val title =
            input.title.trim().takeIf { it.isNotEmpty() && it.length <= MAX_TEXT }
                ?: invalidRequest("A title must be 1 to $MAX_TEXT characters")
        val license =
            input.license.trim().takeIf { it.isNotEmpty() && it.length <= MAX_LICENSE }
                ?: invalidRequest("A licence must be 1 to $MAX_LICENSE characters")
        val attribution = input.attribution?.trim()?.takeIf { it.isNotEmpty() }?.take(MAX_TEXT)
        val rejected = mutableListOf<SegmentCandidateRejection>()
        val valid = linkedMapOf<String, Valid>()
        for (boundary in input.boundaries) {
            val reason = refusalOf(boundary)
            val shape = if (reason == null) Boundary.of(boundary.geometry) else null
            if (shape != null) valid[boundary.key] = Valid(boundary, shape)
            else rejected += SegmentCandidateRejection(boundary.key.take(MAX_KEY), reason = reason ?: "Not a valid Polygon or MultiPolygon")
        }
        val now = clock.now().toEpochMilliseconds()
        if (valid.isNotEmpty())
            db.tx {
                valid.values.forEach { v ->
                    val boundary = v.staged
                    val box = v.shape.box
                    BoundaryCandidates.upsert {
                        it[dataset] = input.dataset
                        it[key] = boundary.key
                        it[revision] = input.revision
                        it[name] = boundary.name.trim()
                        it[kind] = boundary.kind.take(MAX_KIND)
                        it[geometry] = boundary.geometry
                        it[minLat] = box.minLat
                        it[minLng] = box.minLng
                        it[maxLat] = box.maxLat
                        it[maxLng] = box.maxLng
                        it[datasetTitle] = title
                        it[BoundaryCandidates.license] = license
                        it[BoundaryCandidates.attribution] = attribution
                        it[stagedAt] = now
                    }
                }
            }
        return PutBoundaries.Output(rejected)
    }

    /** Removes the dataset's boundaries staged in any other revision. Approved grants keep the copy they were given. */
    suspend fun finish(caller: Did, input: FinishBoundaries.Input): FinishBoundaries.Output {
        importer.requireImporter(caller, "stage boundaries")
        requireRun(input.dataset, input.revision)
        val removed = db.tx {
            BoundaryCandidates.deleteWhere { (dataset eq input.dataset) and (revision neq input.revision) }
        }
        return FinishBoundaries.Output(removed)
    }

    /** The staged boundaries whose name holds [query] (any case), by name, at most [limit]; none for a blank query. */
    suspend fun search(query: String, limit: Int = SEARCH_LIMIT): List<BoundaryChoice> {
        val words = query.lowercase().replace(Regex("[%_\\\\]"), " ").trim()
        if (words.isEmpty()) return emptyList()
        return db.tx {
            BoundaryCandidates.select(CHOICE_COLUMNS)
                .where { BoundaryCandidates.name.lowerCase() like "%$words%" }
                .orderBy(BoundaryCandidates.name)
                .limit(limit)
                .map(::choiceOf)
        }
    }

    /** The boundary [id] (`dataset/key`) names, with its geometry, or null when none is staged under it. */
    suspend fun pick(id: String): PickedBoundary? {
        val dataset = id.substringBefore('/', "")
        val key = id.substringAfter('/', "")
        val row =
            if (dataset.isEmpty() || key.isEmpty()) null
            else
                db.tx {
                    BoundaryCandidates.selectAll()
                        .where { (BoundaryCandidates.dataset eq dataset) and (BoundaryCandidates.key eq key) }
                        .singleOrNull()
                }
        return row?.let { r ->
            Boundary.of(r[BoundaryCandidates.geometry])?.let { PickedBoundary(choiceOf(r), r[BoundaryCandidates.geometry], it) }
        }
    }

    /** Why [boundary] can't be staged before its geometry is parsed, or null. */
    private fun refusalOf(boundary: StagedBoundary): String? =
        when {
            !KEY_PATTERN.matches(boundary.key) -> "A key must be 1 to 64 of letters, digits and -"
            boundary.name.isBlank() || boundary.name.length > MAX_TEXT -> "A name must be 1 to $MAX_TEXT characters"
            boundary.geometry.length > MAX_GEOMETRY -> "The geometry is over $MAX_GEOMETRY characters"
            else -> null
        }

    private class Valid(val staged: StagedBoundary, val shape: Boundary)

    private fun choiceOf(row: ResultRow) =
        BoundaryChoice(
            dataset = row[BoundaryCandidates.dataset],
            key = row[BoundaryCandidates.key],
            name = row[BoundaryCandidates.name],
            kind = row[BoundaryCandidates.kind],
            box =
                StewardBox(
                    row[BoundaryCandidates.minLat],
                    row[BoundaryCandidates.minLng],
                    row[BoundaryCandidates.maxLat],
                    row[BoundaryCandidates.maxLng],
                ),
            datasetTitle = row[BoundaryCandidates.datasetTitle],
            license = row[BoundaryCandidates.license],
            attribution = row[BoundaryCandidates.attribution],
        )

    private fun requireRun(dataset: String, revision: String) {
        if (!SegmentCandidates.ID_PATTERN.matches(dataset)) invalidRequest("A dataset must be 1 to 64 of a-z, 0-9 and -")
        if (revision.isEmpty() || revision.length > SegmentCandidates.MAX_REVISION_LENGTH) {
            invalidRequest("A revision must be 1 to ${SegmentCandidates.MAX_REVISION_LENGTH} characters")
        }
    }

    private companion object {
        /** `putBoundaries#boundaries`' maxLength. */
        const val MAX_BATCH = 100
        const val MAX_KEY = 64
        const val MAX_KIND = 32
        const val MAX_TEXT = 1000
        const val MAX_LICENSE = 64
        /** `importer.defs#boundary.geometry`'s maxLength. */
        const val MAX_GEOMETRY = 2_000_000
        const val SEARCH_LIMIT = 20
        val KEY_PATTERN = Regex("[A-Za-z0-9-]{1,64}")
        val CHOICE_COLUMNS =
            with(BoundaryCandidates) {
                listOf(dataset, key, name, kind, minLat, minLng, maxLat, maxLng, datasetTitle, license, attribution)
            }
    }
}
