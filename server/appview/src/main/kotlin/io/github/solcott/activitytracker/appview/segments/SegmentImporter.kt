package io.github.solcott.activitytracker.appview.segments

import io.github.solcott.activitytracker.appview.api.XrpcError
import io.github.solcott.activitytracker.appview.db.SegmentCandidateRows
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.SegmentCandidates
import io.ktor.http.HttpStatusCode
import org.jetbrains.exposed.v1.core.Expression
import org.jetbrains.exposed.v1.core.concat
import org.jetbrains.exposed.v1.core.stringLiteral

// The segment importer (`SEGMENT_IMPORTER_DID`, segments/segment-import): one account whose segments, dive sites and paths are trusted
// further than an athlete's. With none configured, nobody is it.

/** Whether [author] is the segment importer this names; never when none is configured. */
internal fun Did?.isImporter(author: String): Boolean = this != null && author == value

/** Whether [author] is the segment importer this names; never when none is configured. */
internal fun Did?.isImporter(author: Did): Boolean = this != null && author == this

/**
 * What every segment URI in [author]'s repo starts with, `at://<author>/<feed.segment>/`, followed by its record key: for the importer, a
 * published candidate's id (segments/segment-import) or a path section's segment key.
 */
internal fun segmentUriPrefix(author: Did): String = "at://${author.value}/${Nsid.FEED_SEGMENT}/"

/** In SQL, the URI the outer query's candidate has once [importer] publishes it: [segmentUriPrefix] and its id. */
internal fun publishedCandidateUri(importer: Did): Expression<String> =
    concat(stringLiteral(segmentUriPrefix(importer)), SegmentCandidateRows.id)

/** Refuses [caller], `403 NotImporter`, unless it's the segment importer this names; everyone when none is configured. */
internal fun Did?.requireImporter(caller: Did, calls: String) {
    if (!isImporter(caller)) {
        throw XrpcError(HttpStatusCode.Forbidden.value, SegmentCandidates.NOT_IMPORTER, "Only the segment importer may $calls")
    }
}
