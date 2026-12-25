package io.github.solcott.activitytracker.appview.api

import io.github.solcott.activitytracker.appview.db.Activities
import io.github.solcott.activitytracker.appview.db.ClubMembers
import io.github.solcott.activitytracker.appview.db.ClubThreads
import io.github.solcott.activitytracker.appview.db.Clubs
import io.github.solcott.activitytracker.appview.db.Comments
import io.github.solcott.activitytracker.appview.db.InboxItems
import io.github.solcott.activitytracker.appview.db.InboxSeen
import io.github.solcott.activitytracker.appview.db.InboxSource
import io.github.solcott.activitytracker.appview.db.Posts
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.ClientFeatures
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.GetUnreadCount
import io.github.solcott.activitytracker.lexicon.app.ListNotifications
import io.github.solcott.activitytracker.lexicon.app.MentionPolicy
import io.github.solcott.activitytracker.lexicon.app.NotificationItem
import io.github.solcott.activitytracker.lexicon.app.NotificationReason
import io.github.solcott.activitytracker.lexicon.app.NotificationSubject
import io.github.solcott.activitytracker.lexicon.app.Paging
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import org.jetbrains.exposed.v1.core.Case
import org.jetbrains.exposed.v1.core.Coalesce
import org.jetbrains.exposed.v1.core.Column
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.alias
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.booleanLiteral
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.exists
import org.jetbrains.exposed.v1.core.greater
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.inSubQuery
import org.jetbrains.exposed.v1.core.isNotNull
import org.jetbrains.exposed.v1.core.isNull
import org.jetbrains.exposed.v1.core.neq
import org.jetbrains.exposed.v1.core.not
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.core.stringLiteral
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.Query
import org.jetbrains.exposed.v1.jdbc.select

/**
 * The comments, replies and mentions an athlete's Inbox lists, and how many are new (graph/inbox-updates). [InboxItems] says whom a comment
 * or another text is for; whether they may read it, and why it's theirs, is [Listing]'s to say on every read, so the list, its pages and
 * the count can't disagree, and nothing left out leaves a gap. Texts other than comments are listed and counted only for a client whose
 * features say it can show them ([ClientFeatures.TEXT_MENTIONS], and [ClientFeatures.CLUB_MENTIONS] for a club's). Only ever about the
 * athlete who asks.
 */
class Inbox(
    private val db: Database,
    private val avatars: AvatarUrls,
    private val clubImages: ClubImageUrls,
    private val clock: Clock = Clock.System,
) {
    /**
     * Newest first, a keyset on (sort_at, uri). A page may come back short with a cursor, but only past the most [LOOKED_AT] items in a row
     * that could be the viewer's, most of which they may not read.
     */
    suspend fun list(viewer: Did, params: ListNotifications.Params, features: Set<String>): ListNotifications.Output = db.tx {
        val pageSize = Paging.clamp(params.limit)
        val listing = Listing(this, viewer, textsShownBy(features))
        val found = listing.newest(keysetBefore(InboxItems.sortAt, InboxItems.uri, params.cursor), pageSize)
        val rows = found.items.filterIsInstance<Listed.Comment>().map { it.row }
        val seen = seenBy(viewer, params.seenAt)
        val comments =
            rows
                .groupBy(::kindOf)
                // No listed comment is hidden by its subject's athlete, so there are no marks to serve.
                .flatMap { (subject, held) -> commentViews(held, subject, viewer, athlete = null, avatars) }
                .associateBy { it.uri.value }
        val subjects = subjects(rows, viewer)
        val texts = listedTexts(found.items.filterIsInstance<Listed.Text>().map { it.held }, viewer, avatars, clubImages)
        ListNotifications.Output(
            items =
                found.items.map { item ->
                    val at = Instant.fromEpochMilliseconds(item.sortAt)
                    val isNew = true.takeIf { item.sortAt > seen }
                    when (item) {
                        is Listed.Comment ->
                            NotificationItem(
                                reason = item.reason,
                                comment = comments.getValue(item.uri),
                                subject = subjects.getValue(item.row[Comments.subjectUri]),
                                at = at,
                                isNew = isNew,
                            )
                        is Listed.Text -> {
                            val text = texts.getValue(item.uri)
                            NotificationItem(
                                reason = NotificationReason.MENTION,
                                text = text.text,
                                subject = text.subject,
                                at = at,
                                isNew = isNew,
                            )
                        }
                    }
                },
            cursor = nextCursor(found.items, pageSize) { cursorOf(it.sortAt, it.uri) } ?: found.lookedTo,
            seenAt = Instant.fromEpochMilliseconds(seen),
        )
    }

    /**
     * How many of [list]'s items are new, counted no further than it takes to say there are more than the most served, and among no more
     * than the most [LOOKED_AT] of the newest that could be the viewer's.
     */
    suspend fun count(viewer: Did, params: GetUnreadCount.Params, features: Set<String>): GetUnreadCount.Output = db.tx {
        val listing = Listing(this, viewer, textsShownBy(features))
        val new = listing.newest(InboxItems.sortAt greater seenBy(viewer, params.seenAt), limit = MOST_COUNTED + 1).items.size
        GetUnreadCount.Output(
            count = new.coerceAtMost(MOST_COUNTED),
            more = true.takeIf { new > MOST_COUNTED },
            any = true.takeIf { new > 0 || listing.newest(Op.TRUE, limit = 1).items.isNotEmpty() },
        )
    }

    /**
     * What [viewer] has seen, in epoch ms: the later of their record's time and [device]'s, which may know of a visit the record doesn't
     * hold yet, or can't. With neither, the last [FIRST_NEW_DAYS] days are new, so a first look isn't years of dots.
     */
    private fun seenBy(viewer: Did, device: Instant?): Long {
        val stored = InboxSeen.select(InboxSeen.seenAt).where { InboxSeen.did eq viewer.value }.singleOrNull()?.get(InboxSeen.seenAt)
        return listOfNotNull(stored, device?.toEpochMilliseconds()).maxOrNull() ?: (clock.now() - FIRST_NEW_DAYS.days).toEpochMilliseconds()
    }

    /** What each comment of [rows] is on, by its URI, naming no more than a row shows. */
    private fun JdbcTransaction.subjects(rows: List<ResultRow>, viewer: Did): Map<String, NotificationSubject> {
        val uris = rows.groupBy(::kindOf) { it[Comments.subjectUri] }.mapValues { it.value.distinct() }
        val activities =
            uris[Subject.ACTIVITY]
                ?.let { on ->
                    Activities.select(ActivityNamed + Activities.uri).where { Activities.uri inList on }.toList()
                }
                .orEmpty()
        val posts =
            uris[Subject.POST]?.let { on -> Posts.select(Posts.uri, Posts.authorDid).where { Posts.uri inList on }.toList() }.orEmpty()
        val authors = basicProfiles(activities.map { it[Activities.authorDid] } + posts.map { it[Posts.authorDid] }, avatars)
        fun author(did: String) = authors[did] ?: unknownProfile(did)
        return activities.associate { row ->
            row[Activities.uri] to activitySubject(row, author(row[Activities.authorDid]))
        } +
            posts.associate {
                it[Posts.uri] to NotificationSubject.Post(uri = AtUri(it[Posts.uri]), author = author(it[Posts.authorDid]))
            } +
            discussions(uris[Subject.THREAD].orEmpty(), viewer)
    }

    /** The threads [uris] with their clubs' names; the title is left out of one its club took down, as the thread's own view leaves it. */
    private fun JdbcTransaction.discussions(uris: List<String>, viewer: Did): Map<String, NotificationSubject> {
        if (uris.isEmpty()) return emptyMap()
        val shown = clubServed(viewer, ClubThreads.authorDid, ClubThreads.uri, ClubThreads.origin, ClubThreads.cid)
        val title = Case().When(shown, ClubThreads.title).Else(stringLiteral("")).alias("shown_title")
        val rows =
            ClubThreads.join(Clubs, JoinType.INNER, ClubThreads.clubDid, Clubs.did)
                .select(ClubThreads.uri, Clubs.did, Clubs.displayName, Clubs.handle, title)
                .where { ClubThreads.uri inList uris }
                .toList()
        val names = clubNamesShown(rows.map { clubIdentityOf(it) })
        return rows.associate {
            it[ClubThreads.uri] to
                NotificationSubject.Discussion(
                    uri = AtUri(it[ClubThreads.uri]),
                    club = Did(it[Clubs.did]),
                    clubName = names.getValue(it[Clubs.did]),
                    title = it[title].ifEmpty { null },
                )
        }
    }

    private companion object {
        /** The most [count] says ([GetUnreadCount.Output.count]). */
        const val MOST_COUNTED = 100

        /** How far back an athlete who has seen nothing yet finds items new. */
        const val FIRST_NEW_DAYS = 30
    }
}

/** The kinds of text other than comments that a client with [features] can show; it's told of no other, not even by the count. */
private fun textsShownBy(features: Set<String>): Set<InboxSource> =
    when {
        ClientFeatures.TEXT_MENTIONS !in features -> emptySet()
        ClientFeatures.CLUB_MENTIONS !in features -> InboxSource.entries.toSet() - InboxSource.COMMENT - CLUB_TEXTS
        else -> InboxSource.entries.toSet() - InboxSource.COMMENT
    }

private val CLUB_TEXTS = setOf(InboxSource.THREAD, InboxSource.CLUB_ABOUT)

/** What [activitySubject] reads of an activity, besides its URI. */
internal val ActivityNamed: List<Column<*>> = listOf(Activities.authorDid, Activities.sport, Activities.subSport, Activities.record)

/** The activity [row] ([ActivityNamed]) by [author], naming no more than an Inbox row shows. */
internal fun activitySubject(row: ResultRow, author: ProfileViewBasic) =
    NotificationSubject.Activity(
        uri = AtUri(row[Activities.uri]),
        author = author,
        sport = row[Activities.sport],
        title = AtJson.decodeFromString(ActivityRecord.serializer(), row[Activities.record]).title?.ifBlank { null },
        subSport = row[Activities.subSport],
    )

/** Which kind of subject a row of [Listing] is on. */
private fun kindOf(row: ResultRow): Subject =
    when {
        row.getOrNull(ClubThreads.uri) != null -> Subject.THREAD
        row.getOrNull(Posts.uri) != null -> Subject.POST
        else -> Subject.ACTIVITY
    }

/** The comment a reply answers. */
private val Parents = Comments.alias("parents")

/**
 * How many of an athlete's newest candidates one statement judges: a few pages' worth first, which is nearly always enough, then the most
 * one request judges. The rules cost some 30 µs a row, and with no bound the planner, which expects them to pass one row, joins every
 * candidate to every subject: 14 s for 69,000 of them (docs/perf/appview-read-path.md).
 */
private val LOOKED_AT = listOf(300, 2_000)

/** A listed item: the record it's about and its place. */
private sealed interface Listed {
    val uri: String
    val sortAt: Long

    /** A comment's [row] with its subject's, and why it's listed ([NotificationReason]). */
    class Comment(val row: ResultRow, override val sortAt: Long, val reason: String) : Listed {
        override val uri: String = row[Comments.uri]
    }

    /** Another text that mentions the viewer. */
    class Text(val held: HeldText, override val sortAt: Long) : Listed {
        override val uri: String
            get() = held.uri
    }

    companion object {
        /** The Inbox's order: newest first, then by address as the keyset breaks ties. */
        val order: Comparator<Listed> = compareByDescending<Listed> { it.sortAt }.thenByDescending { it.uri }
    }
}

/** The items found, newest first, and the cursor of the last candidate judged when there are too few and more are left to judge. */
private class Found(val items: List<Listed>, val lookedTo: String?)

/**
 * What [viewer]'s Inbox lists of the rows that are theirs. A text other than a comment, only of the kinds [texts], while they may read it
 * on its own page ([readableTexts]) and its mention counts. A comment they are shown where it was written, by the rules its own page uses
 * ([commentsVisibleTo] on a subject they may see), that its subject's athlete hasn't hidden ([hiddenByAthlete], for anyone), and for a
 * reason that holds now. The first that does is the one served: a mention that counts ([admitsMentionBy]), an answer to a comment of
 * theirs, a comment on an activity or a post of theirs.
 *
 * The candidates come first, by what [InboxItems] alone says, so that a mention the policy refuses costs an index entry and no joins.
 */
private class Listing(private val transaction: JdbcTransaction, private val viewer: Did, private val shownTexts: Set<InboxSource>) {
    private val admittedMention = (InboxItems.mentions eq true) and transaction.admitsMentionBy(viewer)
    private val kinds = InboxItems.textKind inList (shownTexts + InboxSource.COMMENT).map { it.token }

    private val mentions = Case().When(admittedMention, booleanLiteral(true)).Else(booleanLiteral(false)).alias("mentions_now")

    /** Whether the comment it answers is the viewer's, and on the same subject. */
    private val answersViewer: Op<Boolean> =
        exists(
            Parents.select(Parents[Comments.uri]).where {
                (Parents[Comments.uri] eq Comments.parentUri) and
                    (Parents[Comments.subjectUri] eq Comments.subjectUri) and
                    (Parents[Comments.authorDid] eq viewer.value)
            },
        )

    private val answers = answersViewer.alias("answers_viewer")

    private val visible: Op<Boolean> = run {
        val clubs = transaction.discussionsReadBy(viewer)
        Subject.entries
            .map { subject ->
                val seen =
                    when (subject) {
                        Subject.ACTIVITY -> visibleTo(viewer)
                        Subject.POST -> postRows(viewer)
                        Subject.THREAD -> (ClubThreads.clubDid inList clubs) and threadsListedTo(viewer)
                    }
                subject.uri.isNotNull() and seen and commentsVisibleTo(viewer, subject) and not(hiddenByAthlete(subject))
            }
            .reduce { any, subject -> any or subject }
    }

    /** The newest [limit] listed items among those [within] picks. */
    fun newest(within: Op<Boolean>, limit: Int): Found {
        var items = emptyList<Listed>()
        var last: ResultRow? = null
        for (most in LOOKED_AT) {
            val comments = judged(within, most, limit)
            val texts = if (shownTexts.isNotEmpty()) judgedTexts(within, most, until = comments.getOrNull(limit - 1)) else emptyList()
            items = if (texts.isEmpty()) comments else (comments + texts).sortedWith(Listed.order).take(limit)
            last = if (items.size < limit) lastOf(within, most) else null
            if (last == null) break
        }
        return Found(items, lookedTo = last?.let { cursorOf(it[InboxItems.sortAt], it[InboxItems.uri]) })
    }

    /** The [most] newest rows of the viewer's that [within] picks and that could be listed. */
    private fun candidates(within: Op<Boolean>, most: Int): Query =
        InboxItems.select(InboxItems.uri, InboxItems.sortAt, InboxItems.textKind, InboxItems.replies, InboxItems.own, mentions)
            .where {
                (InboxItems.did eq viewer.value) and
                    within and
                    kinds and
                    ((InboxItems.replies eq true) or (InboxItems.own eq true) or admittedMention)
            }
            .orderBy(InboxItems.sortAt to SortOrder.DESC, InboxItems.uri to SortOrder.DESC)
            .limit(most)

    /** The [most]th candidate, when there are that many. */
    private fun lastOf(within: Op<Boolean>, most: Int): ResultRow? = candidates(within, most).offset(most - 1L).firstOrNull()

    /**
     * The texts other than comments that are listed among the same [most] candidates [judged] reads, down to [until], past which none can
     * be on the page. Nothing more is asked when there are none, as in most Inboxes.
     */
    private fun judgedTexts(within: Op<Boolean>, most: Int, until: Listed?): List<Listed.Text> {
        val from = candidates(within, most).alias("candidates")
        val texts =
            from
                .select(from[InboxItems.uri], from[InboxItems.textKind], from[InboxItems.sortAt])
                .where { from[InboxItems.textKind] neq InboxSource.COMMENT.token }
                .mapNotNull { row ->
                    InboxSource.entries
                        .firstOrNull { it.token == row[from[InboxItems.textKind]] }
                        ?.let { Listed.Text(HeldText(row[from[InboxItems.uri]], it), row[from[InboxItems.sortAt]]) }
                }
                .filter { until == null || Listed.order.compare(it, until) < 0 }
        val readable = transaction.readableTexts(texts.map { it.held }, viewer)
        return texts.filter { it.uri in readable }
    }

    /** The newest [limit] of [most] candidates that are listed comments, each with its subject of whichever kind and its thread's root. */
    private fun judged(within: Op<Boolean>, most: Int, limit: Int): List<Listed.Comment> {
        val from = candidates(within, most).alias("candidates")
        val mentioned = from[mentions]
        val offClubs = ClubThreads.uri.isNull()
        return Subject.entries
            .fold(from.join(Comments, JoinType.INNER, from[InboxItems.uri], Comments.uri)) { join, subject ->
                join.join(subject.table, JoinType.LEFT, Comments.subjectUri, subject.uri)
            }
            .join(
                Roots,
                JoinType.LEFT,
                Comments.threadUri,
                Roots[Comments.uri],
                additionalConstraint = { Roots[Comments.subjectUri] eq Comments.subjectUri },
            )
            .select(Comments.columns + from[InboxItems.sortAt] + mentioned + ClubThreads.uri + Posts.uri + answers)
            .where {
                // A thread's author has the club's own count of what is said on it.
                val held =
                    (mentioned eq true) or
                        ((from[InboxItems.replies] eq true) and answersViewer) or
                        ((from[InboxItems.own] eq true) and offClubs)
                held and visible
            }
            .orderBy(from[InboxItems.sortAt] to SortOrder.DESC, Comments.uri to SortOrder.DESC)
            .limit(limit)
            .let { query -> transaction.genericPlanned { query.toList() } }
            .map { row ->
                val reason =
                    when {
                        row[mentioned] -> NotificationReason.MENTION
                        row[answers] -> NotificationReason.REPLY
                        else -> NotificationReason.COMMENT
                    }
                Listed.Comment(row, row[from[InboxItems.sortAt]], reason)
            }
    }
}

/**
 * Texts whose mention of [viewer] counts: [MentionRule] for one account, over [InboxItems]' writers and clubs, blocks left out. In a club
 * of theirs, a confirmed member's or the club's own; by a club, only so or when they let everyone, whomever its account follows.
 */
private fun JdbcTransaction.admitsMentionBy(viewer: Did): Op<Boolean> {
    val policy = mentionPolicyOf(viewer.value)
    if (policy == MentionPolicy.PUBLIC) return Op.TRUE
    val follows = InboxItems.writerDid inSubQuery effectiveFollowersOf(viewer.value)
    val admitted =
        if (policy == MentionPolicy.FOLLOWERS) follows
        else follows and (InboxItems.writerDid inSubQuery effectivelyFollowedBy(viewer.value))
    val clubs = confirmedClubsOf(viewer).map { it[ClubMembers.clubDid] }
    // Never null, so a row of no club is judged by its writer alone.
    val club = Coalesce(InboxItems.clubDid, stringLiteral(""))
    val byPolicy = admitted and (club neq InboxItems.writerDid)
    return if (clubs.isEmpty()) byPolicy
    else byPolicy or ((club inList clubs) and ((club eq InboxItems.writerDid) or confirmedMemberOf(club, InboxItems.writerDid)))
}
