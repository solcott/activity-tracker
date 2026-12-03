@file:Suppress("MatchingDeclarationName") // The refine command; RefineResult is only what it returns.

package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.SegmentCandidate
import io.github.solcott.activitytracker.lexicon.app.SegmentClimbs
import io.github.solcott.activitytracker.lexicon.atproto.ListRecords
import io.github.solcott.activitytracker.location.SegmentGeometry
import java.io.File
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

/**
 * What a `refine` run did: segments given their candidate's finer line ([refined]), already holding it ([unchanged]), whose trail moved
 * further than [REFINE_MAX_M] ([moved]), or whose candidate isn't in the file ([missing]), and those given their candidate's name
 * ([renamed]), whatever their line, and those given their candidate's one-way flag ([oneWay]; segments/segment-direction), climb ([climb])
 * or trail attributes ([trail]; segments/trail-attributes), and those given their candidate's mapped features ([features];
 * segments/official-trail-status) or sport group ([sport]: a nordic piste published as ski); [stoppedBy] is the error that ended the run
 * early, if one did.
 */
internal data class RefineResult(
    val refined: List<String> = emptyList(),
    val unchanged: List<String> = emptyList(),
    val moved: List<String> = emptyList(),
    val missing: List<String> = emptyList(),
    val renamed: List<Renamed> = emptyList(),
    val oneWay: List<String> = emptyList(),
    val climb: List<String> = emptyList(),
    val trail: List<String> = emptyList(),
    val features: List<String> = emptyList(),
    val sport: List<String> = emptyList(),
    val stoppedBy: Exception? = null,
)

/** A segment [id] renamed [from] its stored name, if it had one, [to] its candidate's. */
internal data class Renamed(val id: String, val from: String?, val to: String)

/** How far apart a published line and its candidate's may be and still be the same path drawn finer: the old 5 m tolerance plus 1 m. */
internal const val REFINE_MAX_M = 6.0

/** The spacing lines are compared at, in meters. */
private const val COMPARE_EVERY_M = 2.0

/** `feed.segment#oneWay` (segments/segment-direction). */
private const val ONE_WAY = "oneWay"

/** `feed.segment#climb` (segments/segment-direction). */
private const val CLIMB = "climb"

/** `feed.segment#sport`. */
private const val SPORT = "sport"

/** A page of the repo's segments; listRecords allows up to 100. */
private const val PAGE = 100

/**
 * Gives the service account's published segments [file]'s finer lines and names (segments/segment-import): each `feed.segment` in its repo
 * whose rkey is a candidate id in [file] gets the candidate's line when the lines differ and lie within [REFINE_MAX_M] of each other
 * everywhere ([SegmentGeometry.hausdorffMeters]), and the candidate's name when the names differ, in one write, every other field kept as
 * stored; a page's writes go out through [Clients.writer], batched and paced. A trail that moved further keeps its line, as it does for
 * `publish`, but still takes the name. Nothing is deleted, and only the account's own repo is read or written. Stops at the first failed
 * call, keeping what it did; running again carries on.
 */
@Suppress("CyclomaticComplexMethod") // One branch per field refine reports on.
internal suspend fun refine(clients: Clients, file: CandidatesFile): RefineResult {
    val candidates = file.candidates.associateBy { it.id }
    val refined = mutableListOf<String>()
    val unchanged = mutableListOf<String>()
    val moved = mutableListOf<String>()
    val missing = mutableListOf<String>()
    val renamed = mutableListOf<Renamed>()
    val oneWay = mutableListOf<String>()
    val climb = mutableListOf<String>()
    val trail = mutableListOf<String>()
    val features = mutableListOf<String>()
    val sport = mutableListOf<String>()
    val stoppedBy = stopOnError {
        val repo = clients.session.did()
        var cursor: String? = null
        do {
            val page = clients.pds.query(ListRecords.method, ListRecords.Params(repo.value, Nsid.FEED_SEGMENT, PAGE, cursor))
            // A page's rewrites go out together, so its records count only once they have.
            val rewrites = mutableListOf<Draft>()
            val outcomes = mutableListOf<() -> Unit>()
            for (record in page.records) {
                val rkey = record.uri.rkey ?: continue
                val (line, changes) = candidates[rkey]?.let { refinementOf(record.value, it) } ?: (null to emptyMap())
                // A JsonNull change removes the field: a segment that is no longer one-way drops its flag rather than storing false.
                if (changes.isNotEmpty()) {
                    rewrites += Draft(Nsid.FEED_SEGMENT, rkey, JsonObject((record.value + changes).filterValues { it !is JsonNull }))
                }
                outcomes += {
                    when (line) {
                        null -> missing += rkey
                        LineChange.UNCHANGED -> unchanged += rkey
                        LineChange.MOVED -> moved += rkey
                        LineChange.REFINED -> refined += rkey
                    }
                    changes["name"]?.let { renamed += Renamed(rkey, record.value.stringOrNull("name"), it.jsonPrimitive.content) }
                    if (ONE_WAY in changes) oneWay += rkey
                    if (CLIMB in changes) climb += rkey
                    if (TRAIL_FIELD in changes) trail += rkey
                    if (FEATURES_FIELD in changes) features += rkey
                    if (SPORT in changes) sport += rkey
                }
            }
            clients.writer.update(repo, rewrites)
            outcomes.forEach { it() }
            cursor = page.cursor?.takeIf { page.records.isNotEmpty() }
        } while (cursor != null)
    }
    return RefineResult(refined, unchanged, moved, missing, renamed, oneWay, climb, trail, features, sport, stoppedBy)
}

/** How a stored segment's line compares with its candidate's. */
private enum class LineChange {
    UNCHANGED,
    MOVED,
    REFINED,
}

/**
 * How [value], a stored segment, compares with its [candidate]'s line, and the fields to rewrite to give it the candidate's line, name,
 * one-way flag, climb and trail attributes; a [JsonNull] removes the flag, the climb or the attributes. Attributes are compared as values,
 * so a stored object differing only in its fields' order is unchanged.
 */
private fun refinementOf(value: JsonObject, candidate: SegmentCandidate): Pair<LineChange?, Map<String, JsonElement>> {
    val stored = value.stringOrNull("line")
    val line =
        when {
            stored == candidate.line -> LineChange.UNCHANGED
            stored == null || !samePath(stored, candidate.line) -> LineChange.MOVED
            else -> LineChange.REFINED
        }
    val changes =
        buildMap<String, JsonElement> {
            if (line == LineChange.REFINED) put("line", JsonPrimitive(candidate.line))
            // Only ski and nordic share ids (CandidateCutter.idOf), so this moves a nordic piste published as ski into its own group.
            if (value.stringOrNull(SPORT) != candidate.sport) put(SPORT, JsonPrimitive(candidate.sport))
            if (value.stringOrNull("name") != candidate.name) put("name", JsonPrimitive(candidate.name))
            val storedOneWay = (value[ONE_WAY] as? JsonPrimitive)?.booleanOrNull == true
            if (storedOneWay != (candidate.oneWay == true)) put(ONE_WAY, if (candidate.oneWay == true) JsonPrimitive(true) else JsonNull)
            val climb = SegmentClimbs.of(candidate.climb)
            if (SegmentClimbs.of(value.stringOrNull(CLIMB)) != climb || (climb == null && CLIMB in value)) {
                put(CLIMB, climb?.let(::JsonPrimitive) ?: JsonNull)
            }
            trailChange(value, candidate.trail)?.let { put(TRAIL_FIELD, it) }
            featuresChange(value, candidate.features)?.let { put(FEATURES_FIELD, it) }
        }
    return line to changes
}

/** Whether two encoded segment lines are the same path: within [REFINE_MAX_M] of each other all along. */
internal fun samePath(a: String, b: String): Boolean {
    val first = SegmentGeometry.decodePolyline(a)
    val second = SegmentGeometry.decodePolyline(b)
    return first != null && second != null && SegmentGeometry.hausdorffMeters(first, second, COMPARE_EVERY_M) <= REFINE_MAX_M
}

private fun JsonObject.stringOrNull(key: String): String? =
    (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.jsonPrimitive?.contentOrNull

/** Reads [path] and refines the published segments it names, printing what happened; throws what stopped it, after the summary. */
internal suspend fun refineFile(clients: Clients, path: File) {
    val file = path.bufferedReader().useLines { readCandidates(it) }
    val result = refine(clients, file)
    for (id in result.moved) println("Trail moved, line kept: $id")
    for ((id, from, to) in result.renamed) println("""Renamed $id: "${from.orEmpty()}" -> "$to"""")
    for (id in result.oneWay) println("One-way flag set to its candidate's: $id")
    for (id in result.climb) println("Climb set to its candidate's: $id")
    for (id in result.trail) println("Trail attributes set to its candidate's: $id")
    for (id in result.features) println("Mapped features set to its candidate's: $id")
    for (id in result.sport) println("Sport group set to its candidate's: $id")
    println(
        "Refined ${result.refined.size} segments from ${file.region}'s candidates; ${result.unchanged.size} unchanged, " +
            "${result.moved.size} moved, ${result.missing.size} not in this file; renamed ${result.renamed.size}, " +
            "one-way flag changed on ${result.oneWay.size}, climb changed on ${result.climb.size}, " +
            "trail attributes changed on ${result.trail.size}, mapped features changed on ${result.features.size}, " +
            "sport group changed on ${result.sport.size}",
    )
    result.stoppedBy?.let { throw it }
}
