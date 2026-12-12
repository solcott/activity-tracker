package io.github.solcott.activitytracker.appview.index

import io.github.solcott.activitytracker.appview.db.Activities
import io.github.solcott.activitytracker.appview.db.ActivityGroupPairs
import io.github.solcott.activitytracker.appview.db.ActivityMembers
import io.github.solcott.activitytracker.appview.db.SegmentEfforts
import io.github.solcott.activitytracker.appview.db.SegmentTracks
import io.github.solcott.activitytracker.appview.db.SiteVisits
import io.github.solcott.activitytracker.appview.db.heldSegmentTracks
import io.github.solcott.activitytracker.appview.segments.BoardScope
import io.github.solcott.activitytracker.appview.segments.SegmentJobs
import io.github.solcott.activitytracker.appview.segments.activityTiers
import io.github.solcott.activitytracker.appview.segments.exactRecord
import io.github.solcott.activitytracker.appview.segments.refreshBoardEfforts
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.CragPick
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.andWhere
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll

// What an activity, details or streams change does to the activity's segment efforts (segments/segment-efforts) and pairs
// (feed/group-activities).

/**
 * What matching an activity depends on, read before a change to it and compared after: its type, its member claims and its exact start
 * (epoch ms, from every details tier held), which pairing reads, and its crag pick.
 */
internal data class MatchInputs(
    val sport: String,
    val subSport: String?,
    val claims: Set<String>,
    val start: Long,
    /** The athlete's crag pick (sites/crags), from the record or the Map tier's details record. */
    val crag: CragPick? = null,
)

/** The activity the [collection] record at [uri] belongs to: it, or the activity sharing its rkey. */
internal fun effortActivity(collection: String, uri: AtUri): String? =
    uri.rkey?.takeIf { collection in ACTIVITY_PARTS }?.let { AtUri.of(Did(uri.authority), Nsid.FEED_ACTIVITY, it).value }

internal fun JdbcTransaction.matchInputs(activity: String): MatchInputs? {
    val row = Activities.selectAll().where { Activities.uri eq activity }.firstOrNull() ?: return null
    val claims =
        ActivityMembers.select(ActivityMembers.memberUri)
            .where { ActivityMembers.combinedUri eq activity }
            .map { it[ActivityMembers.memberUri] }
    val exact = exactRecord(row)
    return MatchInputs(row[Activities.sport], row[Activities.subSport], claims.toSet(), exact.startedAt.toEpochMilliseconds(), exact.crag)
}

/**
 * After [activity] or one of its details or streams records changed, given its [before] inputs: a deleted activity loses its efforts, its
 * track's candidate riders and its pairs at once; one with efforts, pairs or a held segment track is queued to be matched again when its
 * sport, sub-sport or exact start changed or it's new, and else to have its efforts and pairs re-tiered. Its invite pairs
 * (feed/activity-invites) are re-tiered at once, or dropped with it. Members it gained or lost as a combined activity are matched again, to
 * drop or regain theirs.
 */
internal fun JdbcTransaction.activityChanged(activity: String, before: MatchInputs?, jobs: SegmentJobs, now: Long) {
    val after = matchInputs(activity)
    // Its tiers, sport and version feed its board rows (segments/BoardEfforts.kt).
    refreshBoardEfforts(BoardScope.Activity(activity))
    if (after == null) {
        dropSegmentUseOfActivity(activity)
        dropPairsOfActivities(listOf(activity))
        dropInvitePairsOf(activity)
        return
    }
    Activities.selectAll().where { Activities.uri eq activity }.firstOrNull()?.let { retierInvitePairs(activityTiers(it)) }
    if (matchable(activity)) {
        val moved = before == null || before.sport != after.sport || before.subSport != after.subSport || before.start != after.start
        if (moved) jobs.enqueueTrack(trackOf(activity), now) else jobs.enqueueTiers(activity, now)
    }
    enqueueCragIfChanged(activity, before, after, jobs, now)
    for (member in (before?.claims.orEmpty() symmetricDifference after.claims)) {
        if (matchable(member)) jobs.enqueueTrack(trackOf(member), now)
    }
}

/**
 * A crag pick placed without a usable track (sites/crags) follows the pick and the activity's type: queues a `crag` job when either
 * changed.
 */
private fun JdbcTransaction.enqueueCragIfChanged(activity: String, before: MatchInputs?, after: MatchInputs, jobs: SegmentJobs, now: Long) {
    val changed = before == null || before.crag != after.crag || before.sport != after.sport || before.subSport != after.subSport
    if (changed && (visitsCrags(after) || hasVisits(activity))) jobs.enqueueCrag(activity, now)
}

/** Whether an activity of [inputs]' type may visit a crag. */
private fun visitsCrags(inputs: MatchInputs): Boolean =
    SiteKinds.visitedBy(inputs.sport, inputs.subSport).any { SiteKinds.of(it)?.rule == VisitRule.DWELL }

private fun JdbcTransaction.hasVisits(activity: String): Boolean =
    !SiteVisits.select(SiteVisits.siteUri).where { SiteVisits.activityUri eq activity }.limit(1).empty()

/**
 * Queues a `crag` job (sites/crags) for each of [author]'s activities that may visit a crag, so a pick alone places those with no usable
 * track once matching is on.
 */
internal fun JdbcTransaction.enqueueCragPicksOf(author: Did, jobs: SegmentJobs, now: Long) {
    val sports = SiteKinds.all.filter { it.rule == VisitRule.DWELL }.flatMap { it.sports }.distinct()
    if (sports.isEmpty()) return
    Activities.select(Activities.uri)
        .where { (Activities.authorDid eq author.value) and (Activities.sport inList sports) }
        .forEach { jobs.enqueueCrag(it[Activities.uri], now) }
}

/** Whether [activity] has efforts, pairs or a held segment track, so a change to it may change them. */
private fun JdbcTransaction.matchable(activity: String): Boolean =
    !SegmentEfforts.select(SegmentEfforts.id).where { SegmentEfforts.activityUri eq activity }.limit(1).empty() ||
        !ActivityGroupPairs.select(ActivityGroupPairs.activityA)
            .where { (ActivityGroupPairs.activityA eq activity) or (ActivityGroupPairs.activityB eq activity) }
            .limit(1)
            .empty() ||
        !heldSegmentTracks().andWhere { SegmentTracks.activityUri eq activity }.limit(1).empty()

/** The segment track of [activity], under the same rkey in the athlete's `self` space. */
/** The URI of [activity]'s segment track, which shares its rkey. */
internal fun trackOf(activity: String): String {
    val uri = AtUri(activity)
    return AtUri.of(Did(uri.authority), Nsid.FEED_SEGMENT_TRACK, requireNotNull(uri.rkey) { "an activity URI without an rkey" }).value
}

private infix fun <T> Set<T>.symmetricDifference(other: Set<T>): Set<T> = (this - other) + (other - this)

private val ACTIVITY_PARTS = setOf(Nsid.FEED_ACTIVITY, Nsid.FEED_ACTIVITY_DETAILS, Nsid.FEED_ACTIVITY_STREAMS)
