@file:Suppress("MatchingDeclarationName") // The handoff command; HandoffResult is only what it returns.

package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.GetHandoffs
import io.github.solcott.activitytracker.lexicon.app.HandoffKind
import io.github.solcott.activitytracker.lexicon.app.SegmentCandidates
import io.github.solcott.activitytracker.lexicon.app.SegmentRecord
import io.github.solcott.activitytracker.lexicon.app.SegmentSource
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteRecord
import io.github.solcott.activitytracker.lexicon.app.SubjectHandoff
import io.github.solcott.activitytracker.lexicon.app.withLocation
import kotlin.time.Clock
import kotlinx.serialization.json.JsonElement

/** The licence a handed-off athlete segment or site was published under, and is republished under. */
private const val HANDOFF_LICENSE = "CC0-1.0"

/** What a `handoff` run did; [stoppedBy] is the error that ended the run early, if one did. */
internal data class HandoffResult(
    val published: List<String> = emptyList(),
    val present: List<String> = emptyList(),
    val skipped: List<String> = emptyList(),
    val stoppedBy: Throwable? = null,
)

/**
 * Republishes every pending handoff `importer.getHandoffs` lists (segments/segment-handoffs, sites/site-handoffs): a segment as a
 * `feed.segment`, a site as a `feed.site` of its kind (`dive` for a handoff from before sites had kinds), in the service account's repo
 * under the handoff's id, with `source` `athlete`, `CC0-1.0` and no attribution, through [Clients.writer]. The AppView lists only handoffs
 * no live subject covers, so there is no duplicate check here. A key the repo already holds is never written again. An entry of an unknown
 * kind, or missing what its kind needs, is skipped. Stops at the first failed call, keeping what it did; running again carries on.
 */
internal suspend fun handoff(clients: Clients, clock: Clock = Clock.System): HandoffResult {
    val published = mutableListOf<String>()
    val present = mutableListOf<String>()
    val skipped = mutableListOf<String>()
    val stoppedBy = stopOnError {
        val repo = clients.session.did()
        val pages = cursorPages { cursor ->
            val page = clients.asImporter {
                clients.appView.query(GetHandoffs.method, GetHandoffs.Params(SegmentCandidates.MAX_BATCH, cursor = cursor))
            }
            CursorPage(page.handoffs, page.cursor)
        }
        pages.collect { handoffs ->
            val drafts = handoffs.mapNotNull { handoff ->
                val (collection, record) =
                    recordOf(handoff, clock)
                        ?: run {
                            skipped += handoff.id
                            return@mapNotNull null
                        }
                Draft(collection, handoff.id, record)
            }
            clients.writer.create(repo, drafts) { draft, created -> if (created) published += draft.rkey else present += draft.rkey }
        }
    }
    return HandoffResult(published, present, skipped, stoppedBy)
}

/** [handoff]'s collection and record, or null when it is of an unknown kind or lacks what its kind needs. */
private fun recordOf(handoff: SubjectHandoff, clock: Clock): Pair<String, JsonElement>? =
    when (handoff.kind) {
        HandoffKind.SEGMENT -> {
            val sport = handoff.sport
            val line = handoff.line
            if (sport == null || line == null) null
            else
                Nsid.FEED_SEGMENT to
                    AtJson.encodeToJsonElement(
                        SegmentRecord.serializer(),
                        SegmentRecord(
                            name = handoff.name,
                            sport = sport,
                            line = line,
                            source = SegmentSource.ATHLETE,
                            license = HANDOFF_LICENSE,
                            createdAt = clock.now(),
                            kind = handoff.segmentKind,
                        ),
                    )
        }
        HandoffKind.SITE -> {
            val lat = handoff.lat
            val lng = handoff.lng
            val radius = handoff.radius
            if (lat == null || lng == null || radius == null) null
            else
                Nsid.FEED_SITE to
                    AtJson.encodeToJsonElement(
                        SiteRecord.serializer(),
                        SiteRecord(
                                kind = handoff.siteKind ?: SiteKind.DIVE,
                                name = handoff.name,
                                lat = lat,
                                lng = lng,
                                radius = radius,
                                source = SegmentSource.ATHLETE,
                                license = HANDOFF_LICENSE,
                                createdAt = clock.now(),
                            )
                            .withLocation(),
                    )
        }
        else -> null
    }

/** Republishes the pending handoffs, printing what happened; throws what stopped it, after the summary. */
internal suspend fun handoffAll(clients: Clients) {
    val result = handoff(clients)
    for (id in result.skipped) println("Not a handoff this importer can publish, skipped: $id")
    println("Republished ${result.published.size} handed-off segments and sites; ${result.present.size} already published")
    result.stoppedBy?.let { throw it }
}
