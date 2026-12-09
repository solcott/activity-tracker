package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.SegmentGeometry
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** One line of a mapped dataset's feature, as published, named `<dataset id>:<key>` ([feature]). */
internal class FeatureLine(val feature: String, val points: List<GeoPoint>)

/**
 * Names the mapped features a candidate's or path's line lies along (segments/trail-candidates), whatever its source, so the AppView can
 * give it the status those features have (segments/official-trail-status). It tests as the [ClosureFilter] does: samples every
 * [ClosureFilter.SAMPLE_M] within [ClosureFilter.NEAR_M] of a feature's lines count towards it, and a line lies along a feature once they
 * add up to [neededM] for that feature, so a crossing or a junction's approach never counts but a short connector ridden whole does.
 * Features are listed in the order the line first comes near them.
 */
internal class FeatureMatcher(lines: List<FeatureLine>) {
    private val cells = StretchIndex(lines.map { TaggedLine(it.feature, it.points) }, ClosureFilter.NEAR_M)

    /** Each feature's length, all its lines together. */
    private val lengths: Map<String, Double> =
        lines.groupingBy { it.feature }.fold(0.0) { sum, line -> sum + SegmentGeometry.lengthMeters(line.points) }

    /** The features [points] lie along, in the order the line first comes near them, at most [max]. */
    fun featuresOf(points: List<GeoPoint>, max: Int): List<String> {
        if (cells.isEmpty() || points.size < 2) return emptyList()
        val metres = LinkedHashMap<String, Double>()
        for ((previous, sample) in SegmentGeometry.resample(points, ClosureFilter.SAMPLE_M).zipWithNext()) {
            val step = SegmentGeometry.distanceMeters(previous, sample)
            for (feature in cells.near(sample)) metres.merge(feature, step, Double::plus)
        }
        return metres.filter { (feature, m) -> m >= neededM(lengths.getValue(feature)) }.keys.take(max)
    }

    /** Several pieces of one path's line, in order: the features any piece lies along, by first appearance, at most [max]. */
    fun featuresOfPieces(pieces: List<List<GeoPoint>>, max: Int): List<String> =
        pieces.flatMap { featuresOf(it, Int.MAX_VALUE) }.distinct().take(max)

    companion object {
        /** Most features a candidate lists, as `feed.segment#features` allows. */
        const val MAX_ON_SEGMENT = 64

        /** Most features a path lists, as `feed.path#features` allows. */
        const val MAX_ON_PATH = 256

        /** Share of a short feature a line must follow to lie along it. */
        private const val SHORT_SHARE = 0.8

        /** However short a feature, a line must follow it this far: a perpendicular crossing comes within reach for twice [NEAR_M]. */
        private const val MIN_NEAR_FACTOR = 3

        /** How far a line must follow a feature [featureM] long to lie along it. */
        fun neededM(featureM: Double): Double =
            minOf(ClosureFilter.CLOSED_M, maxOf(SHORT_SHARE * featureM, MIN_NEAR_FACTOR * ClosureFilter.NEAR_M))
    }
}

/** `feed.segment#features` and `feed.path#features` (segments/official-trail-status). */
internal const val FEATURES_FIELD = "features"

/**
 * What a stored record's `features` must become to hold [features] (segments/official-trail-status): their encoding, or [JsonNull] to
 * remove them; null when it already does.
 */
internal fun featuresChange(record: JsonObject, features: List<String>?): JsonElement? {
    val wanted = features?.ifEmpty { null }
    val stored = (record[FEATURES_FIELD] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.takeIf { p -> p.isString }?.content }
    val differs = stored != wanted || (wanted == null && FEATURES_FIELD in record)
    return if (!differs) null else wanted?.let { list -> JsonArray(list.map(::JsonPrimitive)) } ?: JsonNull
}
