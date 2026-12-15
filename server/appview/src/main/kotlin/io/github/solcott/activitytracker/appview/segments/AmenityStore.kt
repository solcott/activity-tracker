package io.github.solcott.activitytracker.appview.segments

import io.github.solcott.activitytracker.appview.api.PlaceAmenityCache
import io.github.solcott.activitytracker.appview.api.invalidRequest
import io.github.solcott.activitytracker.appview.db.Amenities
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.index.validPositionE7
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.AmenityDetails
import io.github.solcott.activitytracker.lexicon.app.AmenityKind
import io.github.solcott.activitytracker.lexicon.app.FinishAmenities
import io.github.solcott.activitytracker.lexicon.app.PutAmenities
import io.github.solcott.activitytracker.lexicon.app.SegmentCandidateRejection
import io.github.solcott.activitytracker.lexicon.app.SegmentCandidates
import io.github.solcott.activitytracker.lexicon.app.StagedAmenity
import io.github.solcott.activitytracker.lexicon.app.clampText
import io.github.solcott.activitytracker.lexicon.app.isKnown
import io.github.solcott.activitytracker.lexicon.app.textFits
import io.github.solcott.activitytracker.lexicon.graphemeCount
import io.github.solcott.activitytracker.location.SegmentCells
import io.github.solcott.activitytracker.location.e7ToDegrees
import kotlin.time.Clock
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.min
import org.jetbrains.exposed.v1.core.neq
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.batchUpsert
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.select

/**
 * OpenStreetMap amenities (places/amenities): the segment importer stages a region's by dataset and revision (`importer.putAmenities`,
 * `finishAmenities`), refused with `NotImporter` to anyone else, as [BoundaryCandidateStore] stages boundaries. They are public reference
 * data in the AppView's own table, never records, with no author; `AmenityViews` serves them beside the place they're near. Finishing a run
 * drops the dataset's other revisions and clears [cache], so an amenity gone from OSM is no longer served.
 */
class AmenityStore(
    private val db: Database,
    private val importer: Did?,
    private val cache: PlaceAmenityCache,
    private val clock: Clock = Clock.System,
) {
    /**
     * Stores or replaces each valid amenity by its dataset, key and kind, returning the rest with why: a malformed key, a kind this AppView
     * doesn't know ([AmenityKind.isKnown]) or an invalid position. Its texts are clamped to the lexicon's lengths. A key and kind given
     * twice is staged as its last valid copy. Every amenity of a revision keeps the time its first batch was staged, when the run began.
     */
    suspend fun put(caller: Did, input: PutAmenities.Input): PutAmenities.Output {
        importer.requireImporter(caller, "stage amenities")
        requireRun(input.dataset, input.revision)
        if (input.amenities.size > MAX_BATCH) invalidRequest("At most $MAX_BATCH amenities per call, not ${input.amenities.size}")
        val source =
            input.source.trim().takeIf { it.isNotEmpty() && ActivityRecord.textFits(it, MAX_SOURCE) }
                ?: invalidRequest("A source must be 1 to $MAX_SOURCE characters")
        val license =
            input.license.trim().takeIf { it.isNotEmpty() && it.length <= MAX_LICENSE }
                ?: invalidRequest("A licence must be 1 to $MAX_LICENSE characters")
        val rejected = mutableListOf<SegmentCandidateRejection>()
        val valid = linkedMapOf<Pair<String, String>, StagedAmenity>()
        for (amenity in input.amenities) {
            val reason = refusalOf(amenity)
            if (reason == null) valid[amenity.key to amenity.kind] = amenity
            else rejected += SegmentCandidateRejection(amenity.key.take(MAX_KEY), reason = reason)
        }
        if (valid.isNotEmpty())
            db.tx {
                val began = Amenities.importedAt.min()
                val importedAt =
                    Amenities.select(began)
                        .where { (Amenities.dataset eq input.dataset) and (Amenities.revision eq input.revision) }
                        .firstOrNull()
                        ?.get(began) ?: clock.now().toEpochMilliseconds()
                Amenities.batchUpsert(valid.values, shouldReturnGeneratedValues = false) { amenity ->
                    this[Amenities.dataset] = input.dataset
                    this[Amenities.key] = amenity.key
                    this[Amenities.kind] = amenity.kind
                    this[Amenities.revision] = input.revision
                    this[Amenities.name] =
                        amenity.name
                            ?.trim()
                            ?.let { n -> ActivityRecord.clampText(n, StagedAmenity.MAX_NAME_GRAPHEMES).trimEnd() }
                            ?.ifEmpty { null }
                    this[Amenities.latE7] = amenity.lat
                    this[Amenities.lngE7] = amenity.lng
                    this[Amenities.cell] = SegmentCells.cellOf(amenity.lat.e7ToDegrees(), amenity.lng.e7ToDegrees())
                    this[Amenities.details] =
                        amenity.details?.let(::cleaned)?.let { d -> AtJson.encodeToString(AmenityDetails.serializer(), d) }
                    this[Amenities.dataSource] = source
                    this[Amenities.license] = license
                    this[Amenities.importedAt] = importedAt
                }
            }
        return PutAmenities.Output(rejected)
    }

    /** Removes the dataset's amenities staged in any other revision, and every cached answer, so what OSM dropped is no longer served. */
    suspend fun finish(caller: Did, input: FinishAmenities.Input): FinishAmenities.Output {
        importer.requireImporter(caller, "stage amenities")
        requireRun(input.dataset, input.revision)
        val removed = db.tx { Amenities.deleteWhere { (dataset eq input.dataset) and (revision neq input.revision) } }
        cache.clear()
        return FinishAmenities.Output(removed)
    }

    /** Why [amenity] can't be staged, or null. */
    private fun refusalOf(amenity: StagedAmenity): String? =
        when {
            !KEY_PATTERN.matches(amenity.key) -> "A key must be n, w or r then an id, at most $MAX_KEY characters"
            !AmenityKind.isKnown(amenity.kind) -> "Unknown kind ${amenity.kind.take(MAX_KIND)}"
            !validPositionE7(amenity.lat, amenity.lng) -> "Not a valid position"
            else -> null
        }

    private fun requireRun(dataset: String, revision: String) {
        if (!SegmentCandidates.ID_PATTERN.matches(dataset)) invalidRequest("A dataset must be 1 to 64 of a-z, 0-9 and -")
        if (revision.isEmpty() || revision.length > PutAmenities.MAX_REVISION_LENGTH) {
            invalidRequest("A revision must be 1 to ${PutAmenities.MAX_REVISION_LENGTH} characters")
        }
    }

    private companion object {
        // The lexicon's limits (`importer.putAmenities`, `importer.defs#amenity`, `feed.defs#amenityDetails`).
        const val MAX_BATCH = PutAmenities.MAX_AMENITIES
        const val MAX_LICENSE = PutAmenities.MAX_LICENSE_LENGTH
        // 100 graphemes and so at most 1000 bytes (`ActivityRecord.textFits`), the lexicon's maxLength.
        const val MAX_SOURCE = PutAmenities.MAX_SOURCE_GRAPHEMES
        const val MAX_KEY = StagedAmenity.MAX_KEY_LENGTH
        const val MAX_KIND = 32
        val KEY_PATTERN = Regex("[nwr][0-9]{1,${MAX_KEY - 1}}")
        val WEB = Regex("https?://\\S+", RegexOption.IGNORE_CASE)

        /**
         * [details] within the lexicon's limits: free texts clamped to their lengths, and a value that would be wrong cut short (a hut
         * type, a water quality, a website) or out of range (a capacity, a whitewater class) dropped. Null when nothing is left.
         */
        fun cleaned(details: AmenityDetails): AmenityDetails? =
            AmenityDetails(
                    hut = details.hut?.trim()?.takeIf { it.isNotEmpty() && it.fitsBytes(AmenityDetails.MAX_HUT_LENGTH) },
                    seasonal = details.seasonal?.clamped(AmenityDetails.MAX_SEASONAL_LENGTH, AmenityDetails.MAX_SEASONAL_GRAPHEMES),
                    openingHours =
                        details.openingHours?.clamped(AmenityDetails.MAX_OPENING_HOURS_LENGTH, AmenityDetails.MAX_OPENING_HOURS_GRAPHEMES),
                    fee = details.fee,
                    water = details.water?.trim()?.takeIf { it.isNotEmpty() && it.fitsBytes(MAX_WATER) },
                    capacity = details.capacity?.takeIf { it in 0..AmenityDetails.MAX_CAPACITY },
                    website = details.website?.trim()?.takeIf { WEB.matches(it) && it.fitsBytes(AmenityDetails.MAX_WEBSITE_LENGTH) },
                    phone = details.phone?.clamped(AmenityDetails.MAX_PHONE_LENGTH, null),
                    // A rapid's class (segments/whitewater-sections): 1 to 6, else none.
                    whitewaterClass = details.whitewaterClass?.takeIf { it in 1..AmenityDetails.MAX_WHITEWATER_CLASS },
                    about = details.about?.clamped(AmenityDetails.MAX_ABOUT_LENGTH, AmenityDetails.MAX_ABOUT_GRAPHEMES),
                )
                .takeIf { it != AmenityDetails() }

        /** `feed.defs#amenityWater`'s maxLength. */
        const val MAX_WATER = 32

        private fun String.fitsBytes(max: Int) = encodeToByteArray().size <= max

        /** This trimmed and cut to [maxGraphemes] graphemes (when given) and [maxBytes] bytes, never inside a grapheme; null when blank. */
        private fun String.clamped(maxBytes: Int, maxGraphemes: Int?): String? {
            var text = trim()
            if (maxGraphemes != null) text = ActivityRecord.clampText(text, maxGraphemes)
            while (!text.fitsBytes(maxBytes)) text = ActivityRecord.clampText(text, graphemeCount(text) - 1)
            return text.trimEnd().ifEmpty { null }
        }
    }
}
