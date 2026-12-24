@file:Suppress("TooManyFunctions") // Staging, linking, releasing and resolving handoffs of segments and sites.

package io.github.solcott.activitytracker.appview.index

import io.github.solcott.activitytracker.appview.api.Place
import io.github.solcott.activitytracker.appview.api.SegmentPlace
import io.github.solcott.activitytracker.appview.api.SitePlace
import io.github.solcott.activitytracker.appview.api.takenDownByLabel
import io.github.solcott.activitytracker.appview.db.HandoffKind
import io.github.solcott.activitytracker.appview.db.SegmentNameProposals
import io.github.solcott.activitytracker.appview.db.Segments
import io.github.solcott.activitytracker.appview.db.Sites
import io.github.solcott.activitytracker.appview.db.SubjectHandoffs
import io.github.solcott.activitytracker.appview.db.TrailDetailSuggestions
import io.github.solcott.activitytracker.appview.db.inChunks
import io.github.solcott.activitytracker.appview.segments.PROPOSAL_KINDS
import io.github.solcott.activitytracker.appview.segments.isImporter
import io.github.solcott.activitytracker.appview.segments.isSiteUri
import io.github.solcott.activitytracker.appview.segments.keepAdoptedProposals
import io.github.solcott.activitytracker.appview.segments.recomputeCurrentName
import io.github.solcott.activitytracker.appview.segments.recomputeTrailCommunity
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.SegmentStatus
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.of
import io.github.solcott.activitytracker.location.SegmentGeometry
import io.github.solcott.activitytracker.location.pointE7
import java.security.MessageDigest
import java.util.HexFormat
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.isNull
import org.jetbrains.exposed.v1.core.not
import org.jetbrains.exposed.v1.core.statements.UpdateBuilder
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update
import org.jetbrains.exposed.v1.jdbc.upsert

// Handoffs (segments/segment-handoffs, sites/site-handoffs): an active segment or site the segment importer didn't create
// outlives its record, so the importer can republish it and its riders' efforts, divers' visits and adopted names come back.

private const val HANDOFF_ID_PREFIX = "handoff-"
private const val HANDOFF_ID_HEX = 40

/** How many handoffs [resolveHandoff] follows: each removal of a successor that is itself handed off adds one. */
private const val MAX_HOPS = 8

/** The id a removed subject at [oldUri] is republished under: the record key the importer writes, derived from the URI alone. */
internal fun handoffId(oldUri: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(oldUri.toByteArray())
    return HANDOFF_ID_PREFIX + HexFormat.of().formatHex(digest).take(HANDOFF_ID_HEX)
}

/**
 * Stages a handoff for each of [uris] (segments about to be removed) that is `active`, not the [importer]'s, and carries no `!takedown` on
 * its record or its creator's account, and keeps its adopted names under its URI while dropping its open proposals and every vote. Returns
 * the URIs it staged, whose names [deleteSegments] must leave alone.
 */
internal fun JdbcTransaction.stageSegmentHandoffs(uris: List<String>, importer: Did?, now: Long): Set<String> =
    stageHandoffs(SegmentPlace, HandoffKind.SEGMENT, uris, importer, now) { handoff, row ->
        handoff[SubjectHandoffs.sport] = row[Segments.sport]
        handoff[SubjectHandoffs.segmentKind] = row[Segments.kind]
        handoff[SubjectHandoffs.line] = row[Segments.line]
        handoff[SubjectHandoffs.latE7] = null
        handoff[SubjectHandoffs.lngE7] = null
        handoff[SubjectHandoffs.radiusM] = null
        handoff[SubjectHandoffs.siteKind] = null
        handoff[SubjectHandoffs.originalName] = row[Segments.name]
    }

/** [stageSegmentHandoffs] for sites about to be removed: active, not the [importer]'s, not taken down; each keeps its kind. */
internal fun JdbcTransaction.stageSiteHandoffs(uris: List<String>, importer: Did?, now: Long): Set<String> =
    stageHandoffs(SitePlace, HandoffKind.SITE, uris, importer, now) { handoff, row ->
        handoff[SubjectHandoffs.sport] = null
        handoff[SubjectHandoffs.segmentKind] = null
        handoff[SubjectHandoffs.line] = null
        handoff[SubjectHandoffs.latE7] = row[Sites.latE7]
        handoff[SubjectHandoffs.lngE7] = row[Sites.lngE7]
        handoff[SubjectHandoffs.radiusM] = row[Sites.radiusM]
        handoff[SubjectHandoffs.siteKind] = row[Sites.kind]
        handoff[SubjectHandoffs.originalName] = row[Sites.name]
    }

/**
 * The staging both kinds share: a handoff of [kind] for each of [uris] of [target] that is active, not the [importer]'s and not taken down
 * by a label ([takenDownByLabel]), its own columns written by [subject] from the place's row; then the adopted names of those it staged are
 * kept ([keepAdoptedProposals]).
 */
@Suppress("LongParameterList") // The kind of place, and the subject's own columns.
private fun JdbcTransaction.stageHandoffs(
    target: Place,
    kind: String,
    uris: List<String>,
    importer: Did?,
    now: Long,
    subject: (UpdateBuilder<*>, ResultRow) -> Unit,
): Set<String> {
    if (uris.isEmpty()) return emptySet()
    val rows =
        target.table
            .selectAll()
            .where {
                (target.uri inList uris) and
                    (target.status eq SegmentStatus.ACTIVE) and
                    not(takenDownByLabel(target.author, target.uri, target.cid))
            }
            .filter { !importer.isImporter(it[target.author]) }
    for (row in rows) {
        val uri = row[target.uri]
        SubjectHandoffs.upsert {
            it[id] = handoffId(uri)
            it[SubjectHandoffs.kind] = kind
            it[oldUri] = uri
            subject(it, row)
            it[successorUri] = null
            it[stagedAt] = now
        }
    }
    val staged = rows.map { it[target.uri] }.toSet()
    PROPOSAL_KINDS.forEach { keepAdoptedProposals(it, staged) }
    return staged
}

/**
 * Before [removed] subjects' names are deleted: those that were successors and got no handoff of their own ([staged]) give their handoffs
 * back, pending again with the names they took. An original that came back to its own handoff and is removed taken down ends it instead:
 * nothing of a taken-down subject is republished, and its names go with it.
 */
internal fun JdbcTransaction.releaseHandoffsOf(removed: List<String>, staged: Set<String>) {
    val released = removed.filter { it !in staged }
    if (released.isEmpty()) return
    val takenDown = takenDown(released)
    SubjectHandoffs.selectAll()
        .where { SubjectHandoffs.successorUri inList released }
        .toList()
        .forEach { row ->
            val oldUri = row[SubjectHandoffs.oldUri]
            val successor = requireNotNull(row[SubjectHandoffs.successorUri])
            if (successor == oldUri && successor in takenDown) {
                SubjectHandoffs.deleteWhere { SubjectHandoffs.id eq row[SubjectHandoffs.id] }
            } else {
                moveNames(from = successor, to = oldUri)
                SubjectHandoffs.update({ SubjectHandoffs.id eq row[SubjectHandoffs.id] }) { it[successorUri] = null }
            }
        }
}

/** Of [uris], the segments and sites carrying `!takedown` on their record or their creator's account ([takenDownByLabel]). */
private fun JdbcTransaction.takenDown(uris: List<String>): Set<String> =
    listOf(SegmentPlace, SitePlace)
        .flatMap { place ->
            place.table
                .select(place.uri)
                .where { (place.uri inList uris) and takenDownByLabel(place.author, place.uri, place.cid) }
                .map { it[place.uri] }
        }
        .toSet()

/** Of [uris], those that are the old URI of a handoff: their adopted names are the handoff's, so a removal leaves them. */
internal fun JdbcTransaction.handedOff(uris: List<String>): Set<String> =
    if (uris.isEmpty()) emptySet()
    else
        SubjectHandoffs.select(SubjectHandoffs.oldUri)
            .where { SubjectHandoffs.oldUri inList uris }
            .map { it[SubjectHandoffs.oldUri] }
            .toSet()

/**
 * After removed subjects' duplicates were checked again: each of [promoted] (a former duplicate that is live now, mapped to the removed
 * subject it duplicated) takes over that subject's pending handoff.
 */
internal fun JdbcTransaction.linkPromoted(promoted: Map<String, String>) {
    for ((oldUri, successor) in promoted) linkHandoff(oldUri, successor)
}

/**
 * Makes [successor] the successor of the pending handoff of [oldUri], if there is one, and gives it the handoff's adopted names. A later
 * handoff of the successor itself chains on from it ([resolveHandoff]).
 */
internal fun JdbcTransaction.linkHandoff(oldUri: String, successor: String) {
    val updated =
        SubjectHandoffs.update({ (SubjectHandoffs.oldUri eq oldUri) and SubjectHandoffs.successorUri.isNull() }) {
            it[successorUri] = successor
        }
    if (updated == 0) return
    moveNames(from = oldUri, to = successor)
}

private fun JdbcTransaction.moveNames(from: String, to: String) {
    SegmentNameProposals.update({ SegmentNameProposals.segmentUri eq from }) { it[segmentUri] = to }
    recomputeCurrentName(to)
    TrailDetailSuggestions.update({ TrailDetailSuggestions.segmentUri eq from }) { it[segmentUri] = to }
    if (!isSiteUri(to)) recomputeTrailCommunity(to)
}

/**
 * A segment or site record indexed at [uri]: if it's the old URI of a pending handoff, the original is back and takes its own handoff over
 * (its names are still under [uri]); the handoff stays, so a replay of the record's create and delete (a rewound Jetstream cursor) leaves
 * it pending again rather than losing it. If it's the [importer]'s record under a handoff id, it takes over that handoff, or, when it was
 * indexed as a duplicate, [duplicateOf] does.
 */
internal fun JdbcTransaction.handoffOnIndex(uri: AtUri, author: Did, importer: Did?, duplicateOf: String?) {
    linkHandoff(uri.value, uri.value)
    val rkey = uri.rkey?.takeIf { importer.isImporter(author) }
    val handoff = rkey?.let { id ->
        SubjectHandoffs.select(SubjectHandoffs.oldUri, SubjectHandoffs.kind).where { SubjectHandoffs.id eq id }.firstOrNull()
    }
    // A site is republished as a feed.site of its kind; an importer from before sites had kinds republished a feed.diveSite.
    val expected = handoff?.let { if (it[SubjectHandoffs.kind] == HandoffKind.SITE) Nsid.SITE_COLLECTIONS else listOf(Nsid.FEED_SEGMENT) }
    if (handoff != null && uri.collection in expected.orEmpty()) linkHandoff(handoff[SubjectHandoffs.oldUri], duplicateOf ?: uri.value)
}

/** Whether [uri], the importer's record, republishes a handoff: a site indexed under one is active at once (sites/site-handoffs). */
internal fun JdbcTransaction.isHandoffRecord(uri: AtUri, author: Did, importer: Did?): Boolean {
    val rkey = uri.rkey ?: return false
    return importer.isImporter(author) && SubjectHandoffs.select(SubjectHandoffs.id).where { SubjectHandoffs.id eq rkey }.any()
}

/**
 * The live subject a handed-off [uri] resolves to ([resolveHandoffs] for one), or null when it resolves to none. [indexed] says whether a
 * URI is indexed now.
 */
internal fun JdbcTransaction.resolveHandoff(uri: String, indexed: (String) -> Boolean): String? =
    resolveHandoffs(listOf(uri)) { it.filterTo(mutableSetOf(), indexed) }[uri]

/**
 * The live subject each handed-off one of [uris] resolves to, following successors that were themselves handed off, in at most [MAX_HOPS]
 * rounds however many there are. A URI that wasn't handed off, or whose chain ends at a handoff still pending, is absent. [indexed] gives
 * those of the URIs it's asked that are indexed now.
 */
internal fun JdbcTransaction.resolveHandoffs(uris: Collection<String>, indexed: (Collection<String>) -> Set<String>): Map<String, String> {
    val found = mutableMapOf<String, String>()
    // Where each asked URI's chain stands.
    var current = uris.associateWith { it }
    var hops = 0
    while (current.isNotEmpty() && hops++ < MAX_HOPS) {
        val successors =
            current.values
                .distinct()
                .inChunks { chunk ->
                    SubjectHandoffs.select(SubjectHandoffs.oldUri, SubjectHandoffs.successorUri)
                        .where { SubjectHandoffs.oldUri inList chunk }
                        .mapNotNull { row -> row[SubjectHandoffs.successorUri]?.let { row[SubjectHandoffs.oldUri] to it } }
                }
                .toMap()
        val next = current.mapNotNull { (asked, at) -> successors[at]?.let { asked to it } }.toMap()
        val live = if (next.isEmpty()) emptySet() else indexed(next.values.distinct())
        next.filterTo(found) { it.value in live }
        current = next.filterValues { it !in live }
    }
    return found
}

/**
 * Links each pending handoff whose subject a live one now duplicates (segments by their line, sites by their centre) to it, so only those
 * that need republishing stay pending (`importer.getHandoffs`).
 */
internal fun JdbcTransaction.linkCoveredHandoffs() {
    SubjectHandoffs.selectAll()
        .where { SubjectHandoffs.successorUri.isNull() }
        .toList()
        .forEach { row ->
            val covering =
                when (row[SubjectHandoffs.kind]) {
                    HandoffKind.SEGMENT -> {
                        val line = row[SubjectHandoffs.line]?.let(SegmentGeometry::decodePolyline)
                        val sport = row[SubjectHandoffs.sport]
                        val kind = row[SubjectHandoffs.segmentKind]
                        if (line == null || sport == null || kind == null) null else duplicatesOf(sport, kind, line).firstOrNull()
                    }
                    else -> {
                        val lat = row[SubjectHandoffs.latE7]
                        val lng = row[SubjectHandoffs.lngE7]
                        val kind = SiteKind.of(row[SubjectHandoffs.siteKind])
                        if (lat == null || lng == null) null else siteDuplicatesOf(pointE7(lat, lng), kind).firstOrNull()
                    }
                }
            if (covering != null) linkHandoff(row[SubjectHandoffs.oldUri], covering)
        }
}
