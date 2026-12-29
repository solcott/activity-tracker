package io.github.solcott.activitytracker.appview.segments

import io.github.solcott.activitytracker.appview.api.invalidRequest
import io.github.solcott.activitytracker.lexicon.app.SegmentCandidates

// The id and revision an importer's staging call names its run by (segment candidates, boundaries, amenities).

/** `InvalidRequest` unless [id], a [what] (a dataset or a region), is a slug as [SegmentCandidates.ID_PATTERN] takes it. */
internal fun requireRunId(what: String, id: String) {
    if (!SegmentCandidates.ID_PATTERN.matches(id)) invalidRequest("A $what must be 1 to 64 of a-z, 0-9 and -")
}

/** [requireRunId], and a [revision] of 1 to [maxRevision] characters. */
internal fun requireRun(what: String, id: String, revision: String, maxRevision: Int) {
    requireRunId(what, id)
    if (revision.isEmpty() || revision.length > maxRevision) invalidRequest("A revision must be 1 to $maxRevision characters")
}
