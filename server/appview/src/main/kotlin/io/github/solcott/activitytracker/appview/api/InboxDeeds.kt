package io.github.solcott.activitytracker.appview.api

import io.github.solcott.activitytracker.appview.db.Activities
import io.github.solcott.activitytracker.appview.db.ActivityInvitePairs
import io.github.solcott.activitytracker.appview.db.Actors
import io.github.solcott.activitytracker.appview.db.ClubThreads
import io.github.solcott.activitytracker.appview.db.Comments
import io.github.solcott.activitytracker.appview.db.Follows
import io.github.solcott.activitytracker.appview.db.IN_LIST_CHUNK
import io.github.solcott.activitytracker.appview.db.InboxDeed
import io.github.solcott.activitytracker.appview.db.InboxItems
import io.github.solcott.activitytracker.appview.db.Likes
import io.github.solcott.activitytracker.appview.db.Posts
import io.github.solcott.activitytracker.appview.db.Reposts
import io.github.solcott.activitytracker.appview.db.inChunksToSet
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.FollowPolicy
import org.jetbrains.exposed.v1.core.Column
import org.jetbrains.exposed.v1.core.ColumnSet
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.core.alias
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.exists
import org.jetbrains.exposed.v1.core.greater
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.max
import org.jetbrains.exposed.v1.core.neq
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.core.wrapAsExpression
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.select

// What others did that an Inbox lists (graph/inbox-reactions): likes and reposts, one item for each thing, and follows, approvals and
// accepted invites, one for each account. Each is judged when read by the rule the thing's own page lists it by, less muted accounts.

/** The candidates' kinds that aren't grouped. */
internal val SINGLE_DEEDS = listOf(InboxDeed.FOLLOW, InboxDeed.APPROVAL, InboxDeed.JOIN)

/** The likes, or the reposts, of the viewer's [subject], by the latest the viewer is shown: the row [uri], placed at [sortAt]. */
internal class ReactedTo(val deed: InboxDeed, val subject: String, val uri: String, val sortAt: Long)

/** Who did something: the latest [accounts], newest first, of [count], and maybe [more] when there were too many to judge them all. */
internal class Doers(val accounts: List<String>, val count: Int, val more: Boolean = false)

/** The most accounts an item names ([Doers.accounts]), as the lexicon has it. */
private const val MOST_NAMED = 3

/**
 * How many of a thing's newest likes or reposts are judged to say who and how many gave them. Each takes some 18 µs, so without a limit a
 * page costs whatever its most liked things do (docs/perf/appview-read-path.md).
 */
internal const val MOST_JUDGED = 500

/** How many of the things newest liked or reposted are judged at once, growing while a page isn't full; the last is the most. */
private val GROUPS_LOOKED_AT = listOf(60, 300, 2_000)

/** `likes` or `reposts`, as a [ReactionRule] reads either. */
private class Reactions(val table: Table, val uri: Column<String>, val subject: Column<String>, val by: Column<String>)

private val LikeRows = Reactions(Likes, Likes.uri, Likes.subjectUri, Likes.authorDid)
private val RepostRows = Reactions(Reposts, Reposts.uri, Reposts.subjectUri, Reposts.authorDid)

/** One kind of thing in [things] by its [uri], of which the viewer is shown those [seen], and of the [reactions] to one, those [given]. */
private class ReactionRule(
    val things: ColumnSet,
    val uri: Column<String>,
    val seen: Op<Boolean>,
    val reactions: Reactions,
    val given: Op<Boolean>,
)

/** Judges what others did for [viewer], who reads the discussions of [clubs]. */
internal class InboxDeeds(private val transaction: JdbcTransaction, private val viewer: Did, private val clubs: Lazy<List<String>>) {
    /** Which rules say who is shown reacting to a [subject], null for a comment, whose rules go by what it is on. */
    private fun rules(deed: InboxDeed, subject: Subject?): List<ReactionRule> =
        when {
            deed == InboxDeed.REPOST -> listOf(ReactionRule(Posts, Posts.uri, postRows(viewer), RepostRows, repostersShownTo(viewer)))
            subject == null -> Subject.entries.map(::commentRule)
            else ->
                listOf(ReactionRule(subject.table, subject.uri, subject.shownTo(viewer, clubs), LikeRows, likesShownTo(viewer, subject)))
        }

    /** The viewer's comments on [subject]; one its athlete hid is still shown to them, so its likes are too. */
    private fun commentRule(subject: Subject): ReactionRule {
        val seen = subject.shownTo(viewer, clubs) and commentsVisibleTo(viewer, subject)
        return ReactionRule(admittedComments(subject), Comments.uri, seen, LikeRows, commentLikesShownTo(viewer, subject))
    }

    /** The rules for [subjects], each with those of them it may be about. */
    private fun rulesFor(deed: InboxDeed, subjects: Collection<String>): List<Pair<ReactionRule, List<String>>> =
        subjects
            .groupBy { Subject.of(AtUri(it)) }
            .flatMap { (subject, of) -> rules(deed, subject).flatMap { rule -> of.chunked(IN_LIST_CHUNK).map { rule to it } } }

    /**
     * The newest [limit] things of the viewer's liked or reposted, by the latest of each that they are shown, among those [within] picks.
     *
     * Whose latest that is takes the giver's own rules, so the things come first, by the latest of each whoever gave it and so never placed
     * too low, and each one's row is found from the newest down. A ride with thousands of likes is one thing to judge, not thousands.
     */
    fun reactedTo(within: Op<Boolean>, limit: Int): Judged<ReactedTo> {
        val latest = InboxItems.sortAt.max()
        val mine = (InboxItems.did eq viewer.value) and (InboxItems.textKind inList listOf(InboxDeed.LIKE.token, InboxDeed.REPOST.token))
        val found = mutableListOf<ReactedTo>()
        var judged = 0
        for (most in GROUPS_LOOKED_AT) {
            val things =
                InboxItems.select(InboxItems.textKind, InboxItems.subjectUri, latest)
                    .where { mine and within }
                    .groupBy(InboxItems.textKind, InboxItems.subjectUri)
                    .orderBy(latest to SortOrder.DESC, InboxItems.subjectUri to SortOrder.DESC)
                    .limit(most - judged)
                    .offset(judged.toLong())
                    .toList()
            judged += things.size
            things
                .groupBy({ it[InboxItems.textKind] }) { checkNotNull(it[InboxItems.subjectUri]) }
                .forEach { (kind, subjects) ->
                    found += latestOf(if (kind == InboxDeed.LIKE.token) InboxDeed.LIKE else InboxDeed.REPOST, subjects, within)
                }
            if (judged < most) return Judged(found, floor = null)
            // One further down could be passed by a thing that wasn't judged. No address: it would name whoever gave the like.
            val floor = InboxPosition(checkNotNull(things.last()[latest]), uri = "")
            if (most == GROUPS_LOOKED_AT.last() || found.count { it.sortAt >= floor.sortAt } >= limit) return Judged(found, floor)
        }
        error("the last step returns")
    }

    /** The latest shown reaction to each of [subjects] that has one [within] picks: past a cursor, one before it was listed already. */
    private fun latestOf(deed: InboxDeed, subjects: List<String>, within: Op<Boolean>): List<ReactedTo> {
        val rows =
            rulesFor(deed, subjects).flatMap { (rule, of) ->
                val row =
                    wrapAsExpression<String>(
                            rule.reactions.table
                                .join(InboxItems, JoinType.INNER, rule.reactions.uri, InboxItems.uri)
                                .select(InboxItems.uri)
                                .where {
                                    (InboxItems.did eq viewer.value) and
                                        (InboxItems.textKind eq deed.token) and
                                        (InboxItems.subjectUri eq rule.uri) and
                                        rule.given and
                                        notMuted(viewer, rule.reactions.by)
                                }
                                .orderBy(InboxItems.sortAt to SortOrder.DESC, InboxItems.uri to SortOrder.DESC)
                                .limit(1),
                        )
                        .alias("latest_shown")
                rule.things.select(row).where { (rule.uri inList of) and rule.seen }.mapNotNull { it[row] }
            }
        return rows.chunked(IN_LIST_CHUNK).flatMap { chunk ->
            val query =
                InboxItems.select(InboxItems.uri, InboxItems.subjectUri, InboxItems.sortAt).where {
                    (InboxItems.did eq viewer.value) and (InboxItems.uri inList chunk) and within
                }
            transaction
                .customPlanned { query.toList() }
                .map { ReactedTo(deed, checkNotNull(it[InboxItems.subjectUri]), it[InboxItems.uri], it[InboxItems.sortAt]) }
        }
    }

    /** Of the things [of], those with more than [MOST_JUDGED] likes or reposts, each with the place below which none is judged. */
    private fun floors(deed: InboxDeed, of: List<ReactedTo>): Map<String, Long> {
        val latest = InboxItems.alias("latest")
        val floor =
            wrapAsExpression<Long>(
                    InboxItems.select(InboxItems.sortAt)
                        .where {
                            (InboxItems.did eq viewer.value) and
                                (InboxItems.textKind eq deed.token) and
                                (InboxItems.subjectUri eq latest[InboxItems.subjectUri])
                        }
                        .orderBy(InboxItems.sortAt to SortOrder.DESC, InboxItems.uri to SortOrder.DESC)
                        .limit(1)
                        .offset(MOST_JUDGED.toLong()),
                )
                .alias("judged_from")
        return of.map { it.uri }
            .chunked(IN_LIST_CHUNK)
            .flatMap { rows ->
                latest
                    .select(latest[InboxItems.subjectUri], floor)
                    .where { (latest[InboxItems.did] eq viewer.value) and (latest[InboxItems.uri] inList rows) }
                    .mapNotNull { row -> row[floor]?.let { checkNotNull(row[latest[InboxItems.subjectUri]]) to it } }
            }
            .toMap()
    }

    /**
     * Who [of] are by, counted by account as the thing's own page counts them, less those the viewer mutes; by each one's row. The plan
     * PostgreSQL would keep for any things reads the viewer's whole Inbox, three times as slow with 50,000 likes in it. Only the newest
     * [MOST_JUDGED] of a thing's are judged; when the viewer is shown none of those, the one it is listed by stands alone.
     */
    fun doers(of: List<ReactedTo>): Map<String, Doers> =
        of.groupBy { it.deed }
            .flatMap { (deed, things) ->
                val rows = things.associate { it.subject to it.uri }
                val floors = floors(deed, things)
                val listedBy =
                    things.filter { it.subject in floors }.map { it.uri to Doers(listOf(AtUri(it.uri).authority), 1, more = true) }
                listedBy +
                    rulesFor(deed, rows.keys).flatMap { (rule, subjects) ->
                        val reactions = rule.reactions
                        val newest =
                            floors
                                .filterKeys { it in subjects }
                                .map { (subject, floor) ->
                                    (InboxItems.subjectUri neq subject) or (InboxItems.sortAt greater floor)
                                }
                        rule.things
                            .join(reactions.table, JoinType.INNER, rule.uri, reactions.subject)
                            .join(InboxItems, JoinType.INNER, reactions.uri, InboxItems.uri)
                            .select(reactions.subject, reactions.by, InboxItems.sortAt, InboxItems.uri)
                            .where {
                                (reactions.subject inList subjects) and
                                    (rule.uri inList subjects) and
                                    (InboxItems.did eq viewer.value) and
                                    newest.fold(Op.TRUE as Op<Boolean>) { all, one -> all and one } and
                                    rule.given and
                                    notMuted(viewer, reactions.by)
                            }
                            .orderBy(InboxItems.sortAt to SortOrder.DESC, InboxItems.uri to SortOrder.DESC)
                            .let { query -> transaction.customPlanned { query.toList() } }
                            .groupBy({ it[reactions.subject] }) { it[reactions.by] }
                            .map { (subject, by) ->
                                rows.getValue(subject) to
                                    by.distinct().let { Doers(it.take(MOST_NAMED), it.size, more = subject in floors) }
                            }
                    }
            }
            .toMap()

    /** Whether the viewer's policy lets everyone follow them: under any other, a follow was a request they answered themselves. */
    val openToFollowers: Boolean by lazy {
        with(transaction) {
            Actors.select(Actors.did).where { (Actors.did eq viewer.value) and (Actors.followPolicy eq FollowPolicy.APPROVE) }.empty()
        }
    }

    /** Those of [accounts] the viewer is told follow them now. */
    fun followers(accounts: List<String>): Set<String> = accounts.inChunksToSet { chunk ->
        Follows.select(Follows.authorDid)
            .where {
                (Follows.subjectDid eq viewer.value) and
                    (Follows.authorDid inList chunk) and
                    followShownTo(viewer, Follows.authorDid) and
                    notMuted(viewer, Follows.authorDid)
            }
            .map { it[Follows.authorDid] }
    }

    /** Those of [accounts] who approve their followers and whose approval of the viewer stands. */
    fun approvers(accounts: List<String>): Set<String> {
        val approver = Actors.alias("approvers")
        val approves =
            exists(
                approver.select(approver[Actors.did]).where {
                    (approver[Actors.did] eq Follows.subjectDid) and (approver[Actors.followPolicy] eq FollowPolicy.APPROVE)
                },
            )
        return accounts.inChunksToSet { chunk ->
            Follows.select(Follows.subjectDid)
                .where {
                    (Follows.authorDid eq viewer.value) and
                        (Follows.subjectDid inList chunk) and
                        approves and
                        followShownTo(viewer, Follows.subjectDid) and
                        notMuted(viewer, Follows.subjectDid)
                }
                .map { it[Follows.subjectDid] }
        }
    }

    /**
     * Those of the viewer's [invites], by address, whose activity and copy are still paired ([invitePairRuleHolds]), as the activity's own
     * page shows who it was done with. Nothing is read of the copy but that it is served.
     */
    fun joined(invites: List<String>): Set<String> {
        val byKey = invites.associateBy { AtUri(it).rkey.orEmpty() }
        return byKey.keys.inChunksToSet { chunk ->
            ActivityInvitePairs.join(Activities, JoinType.INNER, ActivityInvitePairs.originalUri, Activities.uri)
                .select(ActivityInvitePairs.inviteRkey)
                .where {
                    (ActivityInvitePairs.inviterDid eq viewer.value) and
                        (ActivityInvitePairs.inviteRkey inList chunk) and
                        visibleTo(viewer) and
                        invitePairRuleHolds() and
                        recordListedTo(viewer, ActivityInvitePairs.inviteeDid, ActivityInvitePairs.copyUri)
                }
                .map { byKey.getValue(it[ActivityInvitePairs.inviteRkey]) }
        }
    }
}

/** Rows of the subject [viewer], who reads the discussions of [clubs], is shown where it is. */
internal fun Subject.shownTo(viewer: Did, clubs: Lazy<List<String>>): Op<Boolean> =
    when (this) {
        Subject.ACTIVITY -> visibleTo(viewer)
        Subject.POST -> postRows(viewer)
        Subject.THREAD -> (ClubThreads.clubDid inList clubs.value) and threadsListedTo(viewer)
    }

/** A place in an Inbox, whose order is newest first and then by address, as the keyset breaks ties. */
internal data class InboxPosition(val sortAt: Long, val uri: String) : Comparable<InboxPosition> {
    override fun compareTo(other: InboxPosition): Int = compareValuesBy(this, other, InboxPosition::sortAt, InboxPosition::uri)
}

/** What was judged of a list read in windows: the [items] listed, and the place below which more is left to judge; null for none. */
internal class Judged<T>(val items: List<T>, val floor: InboxPosition?)
