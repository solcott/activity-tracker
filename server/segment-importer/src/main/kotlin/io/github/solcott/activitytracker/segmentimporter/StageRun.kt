package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.lexicon.app.SegmentCandidateRejection
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import kotlin.time.Clock
import kotlin.time.toJavaInstant

/** A run's revision: when it started, in UTC, as `yyyyMMddTHHmmssZ`. */
private val REVISION = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'").withZone(ZoneOffset.UTC)

/** A finished staging run: its [revision], what was [rejected], and what the finish answered. */
internal class StagedRun<F>(val revision: String, val rejected: List<SegmentCandidateRejection>, val finished: F)

/**
 * Stages [items] as one run, as the importer account: [put] sends each batch of [batchSize] under one revision and gives what it rejected,
 * then [finish] removes what earlier runs staged. A failed batch throws before the finish, so a partial run never removes anything.
 */
internal suspend fun <T, F> Clients.stageRun(
    items: List<T>,
    batchSize: Int,
    clock: Clock,
    put: suspend Clients.(batch: List<T>, revision: String) -> List<SegmentCandidateRejection>,
    finish: suspend Clients.(revision: String) -> F,
): StagedRun<F> {
    val revision = REVISION.format(clock.now().toJavaInstant())
    val rejected = mutableListOf<SegmentCandidateRejection>()
    val finished = asImporter {
        for (batch in items.chunked(batchSize)) rejected += put(batch, revision)
        finish(revision)
    }
    return StagedRun(revision, rejected, finished)
}
