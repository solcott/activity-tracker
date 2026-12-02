package io.github.solcott.activitytracker.appview.api

import io.github.solcott.activitytracker.appview.db.Activities
import io.github.solcott.activitytracker.appview.db.ActivityDetails
import io.github.solcott.activitytracker.appview.db.Blocks
import io.github.solcott.activitytracker.appview.db.Follows
import io.github.solcott.activitytracker.appview.db.Mutes
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityDetailsRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.LatestActivity
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.ProfileViewerState
import kotlin.time.Instant
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.alias
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.isNull
import org.jetbrains.exposed.v1.core.not
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.core.rowNumber
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.select

/**
 * Basic views of [dids] as a list of people shows them (graph/people-lists): [basicProfiles] plus, for a signed-in [viewer], their
 * relationship to each ([viewerStates]) and, when [withActivity], each one's newest activity the viewer may see ([latestActivities]). The
 * block and mute lists pass `withActivity = false`, so a block list never shows what a blocked account did. Bounded: a fixed number of
 * queries per page, however long the page.
 */
internal fun JdbcTransaction.listedProfiles(
    dids: Collection<String>,
    viewer: Did?,
    avatars: AvatarUrls,
    withActivity: Boolean = true,
): Map<String, ProfileViewBasic> {
    val profiles = basicProfiles(dids, avatars)
    if (viewer == null || profiles.isEmpty()) return profiles
    val states = viewerStates(viewer, profiles.keys)
    val latest = if (withActivity) latestActivities(viewer, profiles.keys) else emptyMap()
    return profiles.mapValues { (did, view) -> view.copy(viewer = states[did], latestActivity = latest[did]) }
}

/**
 * [viewer]'s relationship to each of [dids], as [viewerState] gives it for one account, in five queries for the whole page: their follow
 * records, which of those count, the effective follows back, blocks either way and the viewer's own blocks and mutes. The viewer's own
 * entry gets none.
 */
internal fun JdbcTransaction.viewerStates(viewer: Did, dids: Collection<String>): Map<String, ProfileViewerState> {
    val others = dids.filter { it != viewer.value }.distinct()
    if (others.isEmpty()) return emptyMap()
    val me = viewer.value
    val following =
        Follows.select(Follows.subjectDid, Follows.uri)
            .where { (Follows.authorDid eq me) and (Follows.subjectDid inList others) }
            .orderBy(Follows.uri to SortOrder.ASC)
            .associate { it[Follows.subjectDid] to it[Follows.uri] }
    val effective =
        Follows.select(Follows.subjectDid)
            .where { (Follows.authorDid eq me) and (Follows.subjectDid inList others) and effectiveFollow() }
            .mapTo(mutableSetOf()) { it[Follows.subjectDid] }
    val followedBy =
        Follows.select(Follows.authorDid, Follows.uri)
            .where { (Follows.subjectDid eq me) and (Follows.authorDid inList others) and effectiveFollow() }
            .orderBy(Follows.uri to SortOrder.ASC)
            .associate { it[Follows.authorDid] to it[Follows.uri] }
    val blockRows =
        Blocks.select(Blocks.authorDid, Blocks.subjectDid, Blocks.uri)
            .where {
                ((Blocks.authorDid eq me) and (Blocks.subjectDid inList others)) or
                    ((Blocks.subjectDid eq me) and (Blocks.authorDid inList others))
            }
            .toList()
    val blocked = blockRows.mapTo(mutableSetOf()) { if (it[Blocks.authorDid] == me) it[Blocks.subjectDid] else it[Blocks.authorDid] }
    // The viewer's own block: their graph.block if they have one, else their app.bsky.graph.block, as [ownBlock] picks.
    val blocking =
        blockRows
            .filter { it[Blocks.authorDid] == me }
            .groupBy({ it[Blocks.subjectDid] }, { it[Blocks.uri] })
            .mapValues { (_, uris) -> uris.minBy { if (it.contains("/${Nsid.GRAPH_BLOCK}/")) 0 else 1 } }
    val muting =
        Mutes.select(Mutes.subjectDid, Mutes.uri)
            .where { (Mutes.authorDid eq me) and (Mutes.subjectDid inList others) }
            .associate { it[Mutes.subjectDid] to it[Mutes.uri] }
    return others.associateWith { did ->
        val follow = following[did]
        ProfileViewerState(
            following = follow?.let(::AtUri),
            followRequested = (follow != null && did !in blocked && did !in effective).takeIf { it },
            followedBy = followedBy[did]?.let(::AtUri),
            blocking = blocking[did]?.let(::AtUri),
            muting = muting[did]?.let(::AtUri),
        )
    }
}

/**
 * Each of [authors]' newest activity (by start) that [viewer] may see under [visibleTo], leaving out recordings of another activity and
 * members of a combined one (feeds show neither), in at most three queries: one `ROW_NUMBER()` window over the visible rows partitioned by
 * author (served by `activities_author_started_idx`), and two reads of those activities' details records. Its start is served only when the
 * viewer may see the activity's Start time category: an activity whose start is narrower keeps its exact start in a details record of that
 * tier (its own record holds only the local day), so the start is given only from a details record the viewer is admitted to, and dropped
 * when a narrower one holds it that they aren't.
 */
internal fun JdbcTransaction.latestActivities(viewer: Did, authors: Collection<String>): Map<String, LatestActivity> {
    val distinct = authors.distinct()
    if (distinct.isEmpty()) return emptyMap()
    val place =
        rowNumber()
            .over()
            .partitionBy(Activities.authorDid)
            .orderBy(Activities.startedAt to SortOrder.DESC, Activities.uri to SortOrder.DESC)
            .alias("place")
    val ranked =
        Activities.select(Activities.uri, Activities.authorDid, Activities.sport, Activities.distance, Activities.record, place)
            .where { (Activities.authorDid inList distinct) and visibleTo(viewer) and Activities.recordingOf.isNull() and not(isMember()) }
            .alias("ranked")
    val rows =
        ranked
            .select(
                ranked[Activities.uri],
                ranked[Activities.authorDid],
                ranked[Activities.sport],
                ranked[Activities.distance],
                ranked[Activities.record],
            )
            .where { ranked[place] eq 1L }
            .toList()
    val uris = rows.map { it[ranked[Activities.uri]] }
    val starts = if (uris.isEmpty()) emptyMap() else detailStarts(viewer, uris)
    return rows.associate { row ->
        val uri = row[ranked[Activities.uri]]
        val start =
            when (val held = starts[uri]) {
                null ->
                    runCatching { AtJson.decodeFromString(ActivityRecord.serializer(), row[ranked[Activities.record]]).startedAt }
                        .getOrNull()
                else -> held.shown
            }
        row[ranked[Activities.authorDid]] to
            LatestActivity(AtUri(uri), row[ranked[Activities.sport]], row[ranked[Activities.distance]], start)
    }
}

/** An activity's start as its details records hold it: [shown] is the exact start from a tier the viewer is admitted to, if any. */
private class HeldStart(val shown: Instant?)

/**
 * For each of [activities] whose exact start a details record holds (its Start time category is narrower than the activity), the start
 * [viewer] may see: from a details record they're admitted to that holds it, or none. Activities absent from the map keep their start in
 * their own record.
 */
private fun JdbcTransaction.detailStarts(viewer: Did, activities: List<String>): Map<String, HeldStart> {
    val held =
        ActivityDetails.select(ActivityDetails.activityUri, ActivityDetails.visibility, ActivityDetails.record)
            .where { ActivityDetails.activityUri inList activities }
            .mapNotNull { row ->
                val record = runCatching {
                    AtJson.decodeFromString(ActivityDetailsRecord.serializer(), row[ActivityDetails.record])
                }
                    .getOrNull()
                val start = record?.startedAt ?: return@mapNotNull null
                Triple(row[ActivityDetails.activityUri], row[ActivityDetails.visibility], start)
            }
    if (held.isEmpty()) return emptyMap()
    val admitted =
        ActivityDetails.select(ActivityDetails.activityUri, ActivityDetails.visibility)
            .where { (ActivityDetails.activityUri inList held.map { it.first }.distinct()) and ActivityDetails.rowsVisibleTo(viewer) }
            .mapTo(mutableSetOf()) { it[ActivityDetails.activityUri] to it[ActivityDetails.visibility] }
    return held
        .groupBy { it.first }
        .mapValues { (_, starts) -> HeldStart(starts.firstOrNull { (it.first to it.second) in admitted }?.third) }
}
