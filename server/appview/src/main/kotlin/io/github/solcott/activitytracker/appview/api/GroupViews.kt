package io.github.solcott.activitytracker.appview.api

import io.github.solcott.activitytracker.appview.db.Activities
import io.github.solcott.activitytracker.appview.db.ActivityGroupPairs
import io.github.solcott.activitytracker.appview.db.ActivityInvitePairs
import io.github.solcott.activitytracker.appview.db.ActivityInvites
import io.github.solcott.activitytracker.appview.db.Follows
import io.github.solcott.activitytracker.appview.db.GROUPING_MODES
import io.github.solcott.activitytracker.appview.db.GroupPrefs
import io.github.solcott.activitytracker.appview.db.eitherSide
import io.github.solcott.activitytracker.appview.db.groupingIn
import io.github.solcott.activitytracker.appview.db.leftGroup
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.GroupMode
import io.github.solcott.activitytracker.lexicon.app.GroupPartner
import org.jetbrains.exposed.v1.core.Column
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.core.alias
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.exists
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.not
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.select

// Serving pairs (feed/group-activities): each activity's partners a viewer may see, for activityView.group.

/** The most partners an activity's view lists. */
internal const val MAX_PARTNERS = 20

/**
 * The partners of each of [activities] that [viewer] may see, most recently paired first, at most [MAX_PARTNERS] each. A partner shows only
 * while the pair rule still holds ([pairRuleHolds]: follows, blocks and choices change without a rematch), the viewer may see the partner's
 * activity at its partner tier (the pair row's side: the narrowest of its visibility and its Start time and Map categories'), neither the
 * viewer nor the partner blocks the other, the viewer doesn't mute the partner, and no `!hide` label is on the partner's account or
 * activity (their own excepted). Pairs from accepted invites (feed/activity-invites) are listed the same way, under their own rule
 * ([invitePairRuleHolds]) instead of the grouping choices, except that the pair's own two athletes see each other whatever its tiers. Only
 * the tiers: blocks, mutes and labels still apply to them.
 */
internal fun JdbcTransaction.partnersOf(
    activities: Collection<String>,
    viewer: Did?,
    avatars: AvatarUrls,
): Map<String, List<GroupPartner>> {
    if (activities.isEmpty()) return emptyMap()
    // One side of a pair table: the partner in [theirs] by [theirAuthor] of each of the activities in [mine], at [theirTier], while [rule]
    // holds, also shown when [alsoSeen] holds.
    @Suppress("LongParameterList") // The pair table's columns for one side, and its rule.
    fun side(
        pairs: Table,
        mine: Column<String>,
        theirs: Column<String>,
        theirAuthor: Column<String>,
        theirTier: Column<String>,
        at: Column<Long>,
        rule: Op<Boolean>,
        alsoSeen: Op<Boolean>? = null,
    ) =
        pairs
            .join(Activities, JoinType.INNER, theirs, Activities.uri)
            .select(mine, theirs, theirAuthor, at)
            .where {
                val seen = visibleTo(viewer, visibility = theirTier)
                val listed = recordListedTo(viewer, theirAuthor, theirs, Activities.cid)
                (mine inList activities) and rule and (alsoSeen?.let { it or seen } ?: seen) and listed
            }
            .orderBy(at to SortOrder.DESC)
            .map { Triple(it[mine], it[theirs] to it[theirAuthor], it[at]) }
    val rule = pairRuleHolds()
    val inviteRule = invitePairRuleHolds()
    // The pair's two athletes always see each other, whatever its tiers, while the partner's activity is served: the inviter already sees
    // who joined, and adding granted the invitee the original.
    val member = viewer?.let { (ActivityInvitePairs.inviterDid eq it.value) or (ActivityInvitePairs.inviteeDid eq it.value) } ?: Op.FALSE
    fun inviteSide(mine: Column<String>, theirs: Column<String>, theirAuthor: Column<String>, theirTier: Column<String>) =
        side(
            ActivityInvitePairs,
            mine,
            theirs,
            theirAuthor,
            theirTier,
            ActivityInvitePairs.pairedAt,
            inviteRule,
            alsoSeen = member and served(viewer, theirAuthor, theirs, Activities.cid),
        )
    fun groupSide(mine: Column<String>, theirs: Column<String>, theirAuthor: Column<String>, theirTier: Column<String>) =
        side(ActivityGroupPairs, mine, theirs, theirAuthor, theirTier, ActivityGroupPairs.matchedAt, rule)
    val rows =
        groupSide(ActivityGroupPairs.activityA, ActivityGroupPairs.activityB, ActivityGroupPairs.authorB, ActivityGroupPairs.visibilityB) +
            groupSide(
                ActivityGroupPairs.activityB,
                ActivityGroupPairs.activityA,
                ActivityGroupPairs.authorA,
                ActivityGroupPairs.visibilityA,
            ) +
            inviteSide(
                ActivityInvitePairs.originalUri,
                ActivityInvitePairs.copyUri,
                ActivityInvitePairs.inviteeDid,
                ActivityInvitePairs.copyVisibility,
            ) +
            inviteSide(
                ActivityInvitePairs.copyUri,
                ActivityInvitePairs.originalUri,
                ActivityInvitePairs.inviterDid,
                ActivityInvitePairs.originalVisibility,
            )
    val authors = basicProfiles(rows.map { it.second.second }, avatars)
    return rows
        .sortedByDescending { it.third }
        .distinctBy { it.first to it.second.first }
        .groupBy({ it.first }) { it.second }
        .mapValues { (_, partners) ->
            partners.take(MAX_PARTNERS).mapNotNull { (uri, author) -> authors[author]?.let { GroupPartner(it, uri = AtUri(uri)) } }
        }
        .filterValues { it.isNotEmpty() }
}

/**
 * True while the pair row's two athletes may still be paired: both chose to be grouped, an effective follow either way unless both chose
 * Anyone, and no block between them. `GroupPairing.mayPair` is the same rule for the indexer, which has the two modes in hand; both build
 * on [groupingIn], [effectivelyFollows] and [blocked].
 */
internal fun pairRuleHolds(): Op<Boolean> {
    fun modeIn(author: Column<String>, modes: List<String>): Op<Boolean> =
        exists(GroupPrefs.select(GroupPrefs.did).where { groupingIn(author, modes) })
    val a = ActivityGroupPairs.authorA
    val b = ActivityGroupPairs.authorB
    val bothAnyone = modeIn(a, listOf(GroupMode.ANYONE)) and modeIn(b, listOf(GroupMode.ANYONE))
    val followed = exists(Follows.select(Follows.uri).where { eitherSide(a, b, ::effectivelyFollows) })
    return modeIn(a, GROUPING_MODES) and modeIn(b, GROUPING_MODES) and (bothAnyone or followed) and not(blocked(a, b))
}

/**
 * True while an invite pair row still stands (feed/activity-invites): its invite is indexed, the copy still names the original in `copyOf`,
 * neither athlete blocks the other, and the original hasn't left its group. Follows and grouping choices don't matter.
 */
internal fun invitePairRuleHolds(): Op<Boolean> {
    val p = ActivityInvitePairs
    val invite =
        exists(
            ActivityInvites.select(ActivityInvites.rkey).where {
                (ActivityInvites.inviterDid eq p.inviterDid) and (ActivityInvites.rkey eq p.inviteRkey)
            },
        )
    val copies = Activities.alias("copies")
    val namesOriginal =
        exists(
            copies.select(copies[Activities.uri]).where {
                (copies[Activities.uri] eq p.copyUri) and (copies[Activities.copyOf] eq p.originalUri)
            },
        )
    return invite and namesOriginal and not(leftGroup(p.originalUri)) and not(blocked(p.inviterDid, p.inviteeDid))
}
