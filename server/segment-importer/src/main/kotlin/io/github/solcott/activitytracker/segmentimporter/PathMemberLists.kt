package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.lexicon.app.PathRecord
import io.github.solcott.activitytracker.lexicon.app.PathSection
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.PathOverlap
import io.github.solcott.activitytracker.location.SegmentGeometry

/** The segments a trail path lists (segments/path-import): in its sections by section name, and outside them. */
internal object PathMemberLists {
    /**
     * The sections of [candidates] of one family and source that lie wholly on [trails]' ways, by name, each with its candidates' ids
     * sorted (segments/path-import); null when there are none. Over the record's limits, the first sections and ids by order are kept.
     */
    fun sectionsOf(trails: List<Trail>, candidates: List<Candidate>, agencyKeys: Map<Long, String>): List<PathSection>? {
        if (candidates.isEmpty()) return null
        val onPath = onPathOf(trails, agencyKeys)
        val sections =
            candidates.filter(onPath).groupBy({ requireNotNull(it.section) }, { it.id }).toSortedMap().map { (name, ids) ->
                PathSection(name, segments = ids.distinct().sorted())
            }
        if (sections.size > PathRecord.MAX_SECTIONS || sections.any { it.segments.size > PathSection.MAX_SEGMENTS }) {
            println("Kept only part of the sections of ${trails.first().familyKey}: more than a path record holds")
        }
        return sections
            .take(PathRecord.MAX_SECTIONS)
            .map { it.copy(segments = it.segments.take(PathSection.MAX_SEGMENTS)) }
            .ifEmpty { null }
    }

    /** Whether a candidate is on [trails]: its OSM ways are all theirs, or its agency features all lie on their ways. */
    private fun onPathOf(trails: List<Trail>, agencyKeys: Map<Long, String>): (Candidate) -> Boolean {
        val ways = trails.flatMapTo(mutableSetOf()) { it.ways }
        val features = ways.mapNotNullTo(mutableSetOf(), agencyKeys::get)
        return { candidate ->
            if (candidate.osmWays.isNotEmpty()) ways.containsAll(candidate.osmWays)
            else candidate.agencyFeatures.isNotEmpty() && features.containsAll(candidate.agencyFeatures)
        }
    }

    /**
     * The ids of [candidates] of one family and source on [trails] that none of [sections] lists (segments/path-import), sorted; null when
     * there are none.
     */
    fun unsectionedOf(
        trails: List<Trail>,
        candidates: List<Candidate>,
        agencyKeys: Map<Long, String>,
        sections: List<PathSection>?,
    ): List<String>? {
        if (candidates.isEmpty()) return null
        val onPath = onPathOf(trails, agencyKeys)
        val listed = sections.orEmpty().flatMapTo(mutableSetOf()) { it.segments }
        val ids = candidates.filter(onPath).map { it.id }.filter { it !in listed }.distinct().sorted()
        if (ids.size > PathRecord.MAX_SEGMENTS)
            println("Kept only part of the segments of ${trails.first().familyKey}: more than a path record holds")
        return ids.take(PathRecord.MAX_SEGMENTS).ifEmpty { null }
    }

    /**
     * [path] listing [absorbed] (the members of agency paths written only as it) outside its sections too, where no section lists them
     * (segments/path-import): sorted, at most [PathRecord.MAX_SEGMENTS], printing the path's name when some are left out.
     */
    fun withAbsorbed(path: PathEntry, absorbed: List<String>): PathEntry {
        val listed = path.sections.orEmpty().flatMapTo(mutableSetOf()) { it.segments }
        val all = (path.segments.orEmpty() + absorbed).filter { it !in listed }.distinct().sorted()
        if (all.size > PathRecord.MAX_SEGMENTS) println("Kept only part of the segments of ${path.name}: more than a path record holds")
        return path.copy(segments = all.take(PathRecord.MAX_SEGMENTS).ifEmpty { null })
    }

    /**
     * [path] listing, in its sections and outside them, only the candidates whose line ([pointsOf], by id) lies on its own line by the
     * AppView's ordinary test ([PathOverlap.liesOn]), so an agency trail folded in by name lists none of its candidates on the stretch the
     * path doesn't follow (segments/path-import, "A path lists only candidates on its line"). An id with no line is kept. A section left
     * empty stays: `publish-paths` leaves out sections with no published segment.
     */
    fun onItsLine(path: PathEntry, pointsOf: Map<String, List<GeoPoint>>): PathEntry {
        if (path.sections == null && path.segments == null) return path
        val pieces = path.lines.mapNotNull(SegmentGeometry::decodePolyline)
        val on = { id: String -> pointsOf[id]?.let { PathOverlap.liesOn(it, pieces) } ?: true }
        return path.copy(
            sections = path.sections?.map { it.copy(segments = it.segments.filter(on)) },
            segments = path.segments?.filter(on)?.ifEmpty { null },
        )
    }
}
