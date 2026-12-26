package io.github.solcott.activitytracker.appview.api

import io.github.solcott.activitytracker.appview.db.Activities
import io.github.solcott.activitytracker.appview.db.ClubMembers
import io.github.solcott.activitytracker.appview.db.ClubThreads
import io.github.solcott.activitytracker.appview.db.Clubs
import io.github.solcott.activitytracker.appview.db.Comments
import io.github.solcott.activitytracker.appview.db.InboxDeed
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
import io.github.solcott.activitytracker.lexicon.app.CommentView
import io.github.solcott.activitytracker.lexicon.app.GetUnreadCount
import io.github.solcott.activitytracker.lexicon.app.ListNotifications
import io.github.solcott.activitytracker.lexicon.app.MentionPolicy
import io.github.solcott.activitytracker.lexicon.app.NotificationItem
import io.github.solcott.activitytracker.lexicon.app.NotificationPeople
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
import org.jetbrains.exposed.v1.core.Expression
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
 * features say it can show them ([ClientFeatures.TEXT_MENTIONS], and [ClientFeatures.CLUB_MENTIONS] for a club's), and what others did
 * (graph/inbox-reactions, [InboxDeeds]) and what their clubs tell them (clubs/club-updates, [InboxClubUpdates]) likewise
 * ([ClientFeatures.INBOX_REACTIONS], [ClientFeatures.INBOX_CLUBS]). Only ever about the athlete who asks.
 */
class Inbox(
    private val db: Database,
    private val avatars: AvatarUrls,
    private val clubImages: ClubImageUrls,
    private val clubs: ClubViews,
    private val clock: Clock = Clock.System,
) {
    /**
     * Newest first, a keyset on (sort_at, uri). A page may come back short with a cursor, but only past the most [LOOKED_AT] items in a row
     * that could be the viewer's, most of which they may not read.
     */
    suspend fun list(viewer: Did, params: ListNotifications.Params, features: Set<String>): ListNotifications.Output = db.tx {
        val pageSize = Paging.clamp(params.limit)
        val listing = Listing(this, viewer, features)
        val found = listing.newest(keysetBefore(InboxItems.sortAt, InboxItems.uri, params.cursor), pageSize)
        val rows = found.items.filterIsInstance<Listed.Comment>().map { it.row }
        val seen = seenBy(viewer, params.seenAt)
        val comments =
            rows
                .groupBy(::kindOf)
                // No listed comment is hidden by its subject's athlete, so there are no marks to serve.
                .flatMap { (subject, held) -> commentViews(held, subject, viewer, athlete = null, avatars) }
                .associateBy { it.uri.value }
        val people = people(found.items.filterIsInstance<Listed.Deed>(), listing.deeds, viewer)
        val on = rows.groupBy(::kindOf) { it[Comments.subjectUri] }.toMutableMap()
        people.subjects.forEach { uri -> Subject.of(AtUri(uri))?.let { on[it] = on[it].orEmpty() + uri } }
        val subjects = subjects(on.mapValues { it.value.distinct() }, viewer)
        val texts = listedTexts(found.items.filterIsInstance<Listed.Text>().map { it.held }, viewer, avatars, clubImages)
        // Each statement reads what is committed as it starts, so what an item is about may be deleted since it was judged: it is left out.
        ListNotifications.Output(
            items =
                found.items.mapNotNull { item ->
                    val at = Instant.fromEpochMilliseconds(item.sortAt)
                    val isNew = true.takeIf { item.sortAt > seen }
                    when (item) {
                        is Listed.Comment ->
                            NotificationItem(
                                reason = item.reason,
                                comment = comments.getValue(item.uri),
                                subject = subjects[item.row[Comments.subjectUri]] ?: return@mapNotNull null,
                                at = at,
                                isNew = isNew,
                            )
                        is Listed.Text -> {
                            val text = texts[item.uri] ?: return@mapNotNull null
                            NotificationItem(
                                reason = item.reason,
                                text = text.text,
                                subject = text.subject,
                                at = at,
                                isNew = isNew,
                            )
                        }
                        is Listed.Deed -> people.item(item, subjects, isNew)
                    }
                },
            cursor = nextCursor(found.items, pageSize) { cursorOf(it.sortAt, it.uri) } ?: found.floor?.let { cursorOf(it.sortAt, it.uri) },
            seenAt = Instant.fromEpochMilliseconds(seen),
            clubs = if (params.cursor == null) clubUpdates(viewer, features)?.served(seen) else null,
        )
    }

    /** What [viewer]'s clubs tell them, for a client with [features] that shows it. */
    private fun JdbcTransaction.clubUpdates(viewer: Did, features: Set<String>): InboxClubUpdates? =
        if (ClientFeatures.INBOX_CLUBS in features) InboxClubUpdates(this, viewer, clubs, clubImages, clock.now().toEpochMilliseconds())
        else null

    /** Who did what the [listed] items say, with the comments of the viewer's among what was liked. */
    private fun JdbcTransaction.people(listed: List<Listed.Deed>, deeds: InboxDeeds, viewer: Did): People {
        if (listed.isEmpty()) return People(emptyList(), emptyMap(), emptyMap(), emptyMap())
        val doers =
            deeds.doers(listed.mapNotNull { it.reactions }) +
                listed.filter { it.reactions == null }.associate { it.uri to Doers(listOf(it.by), count = 1) }
        val comments = listed.mapNotNull { it.subject }.filter { Subject.of(AtUri(it)) == null }
        val liked =
            if (comments.isEmpty()) emptyList()
            else
                Subject.entries.flatMap { subject ->
                    val rows = admittedComments(subject).select(Comments.columns).where { Comments.uri inList comments }.toList()
                    val on = rows.associate { it[Comments.uri] to it[Comments.subjectUri] }
                    // No marks are served here either: that the subject's athlete hid it isn't what the item is about.
                    commentViews(rows, subject, viewer, athlete = null, avatars).map { LikedComment(it, on.getValue(it.uri.value)) }
                }
        val profiles = basicProfiles(doers.values.flatMap { it.accounts }, avatars)
        return People(listed, doers, profiles, liked.associateBy { it.view.uri.value })
    }

    /**
     * How many of [list]'s items are new, counted no further than it takes to say there are more than the most served, and among no more
     * than the most [LOOKED_AT] of the newest that could be the viewer's. Likes and reposts never call for attention, so they are in
     * [GetUnreadCount.Output.any] alone.
     */
    suspend fun count(viewer: Did, params: GetUnreadCount.Params, features: Set<String>): GetUnreadCount.Output = db.tx {
        val listing = Listing(this, viewer, features)
        val seen = seenBy(viewer, params.seenAt)
        val told = clubUpdates(viewer, features)
        val updates = told?.updates.orEmpty()
        val approved = told?.approved.orEmpty().size
        val new =
            listing.newest(InboxItems.sortAt greater seen, limit = MOST_COUNTED + 1, reactions = false).items.size +
                updates.count { it.sortAt > seen }
        GetUnreadCount.Output(
            count = new.coerceAtMost(MOST_COUNTED),
            more = true.takeIf { new > MOST_COUNTED },
            any =
                true.takeIf {
                    new > 0 || updates.isNotEmpty() || approved > 0 || listing.newest(Op.TRUE, limit = 1).items.isNotEmpty()
                },
            waitingClubs = approved.takeIf { it > 0 },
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

    /** The subjects [uris] by address, naming no more than a row shows. */
    private fun JdbcTransaction.subjects(uris: Map<Subject, List<String>>, viewer: Did): Map<String, NotificationSubject> {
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

/** A comment of the viewer's that was liked, and the address of what it is [on]. */
private class LikedComment(val view: CommentView, val on: String)

/** The people of a page's [listed] items: who did each, by its address, their [profiles], and the [comments] of the viewer's they liked. */
private class People(
    listed: List<Listed.Deed>,
    private val doers: Map<String, Doers>,
    private val profiles: Map<String, ProfileViewBasic>,
    private val comments: Map<String, LikedComment>,
) {
    /** What the items are about, or for a liked comment what that is on. */
    val subjects: List<String> = listed.mapNotNull(::subjectOf)

    private fun subjectOf(item: Listed.Deed): String? = item.subject?.let { comments[it]?.on ?: it }

    /** [item] as it's served, naming what it is about from [subjects]; null when that went meanwhile. */
    fun item(item: Listed.Deed, subjects: Map<String, NotificationSubject>, isNew: Boolean?): NotificationItem? {
        val by = doers[item.uri]
        val subject =
            if (item.subject == null) by?.accounts?.firstOrNull()?.let { NotificationSubject.Profile(account = profileOf(it)) }
            else subjects[subjectOf(item)]
        if (by == null || subject == null) return null
        return NotificationItem(
            reason = item.reason,
            subject = subject,
            at = Instant.fromEpochMilliseconds(item.sortAt),
            comment = comments[item.subject]?.view,
            people = NotificationPeople(by.accounts.map(::profileOf), count = by.count, more = true.takeIf { by.more }),
            isNew = isNew,
        )
    }

    private fun profileOf(did: String) = profiles[did] ?: unknownProfile(did)
}

/** The kinds of text other than comments that a client with [features] can show; it's told of no other, not even by the count. */
private fun textsShownBy(features: Set<String>): Set<InboxSource> =
    when {
        ClientFeatures.TEXT_MENTIONS !in features -> emptySet()
        ClientFeatures.CLUB_MENTIONS !in features -> InboxSource.entries.toSet() - InboxSource.COMMENT - CLUB_TEXTS
        else -> InboxSource.entries.toSet() - InboxSource.COMMENT
    }

private val CLUB_TEXTS = setOf(InboxSource.THREAD, InboxSource.CLUB_ABOUT)

/** What each deed is listed as. */
private fun reasonOf(deed: InboxDeed): String =
    when (deed) {
        InboxDeed.LIKE -> NotificationReason.LIKE
        InboxDeed.REPOST -> NotificationReason.REPOST
        InboxDeed.FOLLOW -> NotificationReason.FOLLOW
        InboxDeed.APPROVAL -> NotificationReason.APPROVAL
        InboxDeed.JOIN -> NotificationReason.JOIN
    }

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

/** What a candidate is judged by, besides whether its mention counts. */
private val CANDIDATE: List<Expression<*>> =
    listOf(
        InboxItems.uri,
        InboxItems.sortAt,
        InboxItems.textKind,
        InboxItems.writerDid,
        InboxItems.subjectUri,
        InboxItems.replies,
        InboxItems.own,
    )

/**
 * Every row but likes' and reposts', of which a popular athlete has tens of thousands. Written out, not as parameters, so PostgreSQL can
 * tell that V146's index holds all of them.
 */
private val NOT_GROUPED: Op<Boolean> =
    (InboxItems.textKind neq stringLiteral(InboxDeed.LIKE.token)) and (InboxItems.textKind neq stringLiteral(InboxDeed.REPOST.token))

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

    /** Why it's listed ([NotificationReason]). */
    val reason: String

    val place: InboxPosition
        get() = InboxPosition(sortAt, uri)

    /** A comment's [row] with its subject's. */
    class Comment(val row: ResultRow, override val sortAt: Long, override val reason: String) : Listed {
        override val uri: String = row[Comments.uri]
    }

    /** Another text that mentions the viewer, or quotes a post of theirs. */
    class Text(val held: HeldText, override val sortAt: Long, override val reason: String) : Listed {
        override val uri: String
            get() = held.uri
    }

    /** What others did, [by] the one account that did it, to the viewer's [subject]; none for a follow or an approval. */
    class Deed(
        val deed: InboxDeed,
        override val uri: String,
        override val sortAt: Long,
        val by: String,
        val subject: String?,
        /** The likes or reposts the item stands for, whose accounts [InboxDeeds.doers] finds. */
        val reactions: ReactedTo? = null,
    ) : Listed {
        override val reason: String
            get() = reasonOf(deed)
    }
}

/**
 * What [viewer]'s Inbox lists, for a client with [features], of the rows that are theirs. A text other than a comment, of a kind the client
 * shows, while they may read it on its own page ([readableTexts]) and its mention counts. A comment they are shown where it was written, by
 * the rules its own page uses ([commentsVisibleTo] on a subject they may see), that its subject's athlete hasn't hidden ([hiddenByAthlete],
 * for anyone), and for a reason that holds now. The first that does is the one served: a mention that counts ([admitsMentionBy]), an answer
 * to a comment of theirs, a comment on an activity or a post of theirs. A post that quotes theirs is listed as the mention, if it makes one
 * that counts, and else as the quote. What others did is judged by [InboxDeeds].
 *
 * The candidates come first, by what [InboxItems] alone says, so that a mention the policy refuses costs an index entry and no joins.
 */
private class Listing(private val transaction: JdbcTransaction, private val viewer: Did, features: Set<String>) {
    private val shownTexts = textsShownBy(features)
    private val showsDeeds = ClientFeatures.INBOX_REACTIONS in features
    private val clubs = lazy { transaction.discussionsReadBy(viewer) }
    val deeds = InboxDeeds(transaction, viewer, clubs)
    private val admittedMention = (InboxItems.mentions eq true) and transaction.admitsMentionBy(viewer)

    /** Rows of a kind the client can show that could be listed: a text for a reason that holds, or what one account did. */
    private val couldBeListed: Op<Boolean> = run {
        val reasons = (InboxItems.replies eq true) or (InboxItems.own eq true) or admittedMention
        val texts = (InboxItems.textKind inList (shownTexts + InboxSource.COMMENT).map { it.token }) and reasons
        if (!showsDeeds) texts
        else {
            // While followers are approved, the viewer answered each request themselves, so none of the follows is news.
            val singles = SINGLE_DEEDS.filter { it != InboxDeed.FOLLOW || deeds.openToFollowers }.map { it.token }
            texts or
                ((InboxItems.textKind eq InboxSource.POST.token) and (InboxItems.quotes eq true)) or
                (InboxItems.textKind inList singles)
        }
    }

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

    private val visible: Op<Boolean> by lazy {
        Subject.entries
            .map { subject ->
                subject.uri.isNotNull() and
                    subject.shownTo(viewer, clubs) and
                    commentsVisibleTo(viewer, subject) and
                    not(hiddenByAthlete(subject))
            }
            .reduce { any, subject -> any or subject }
    }

    /**
     * The newest [limit] listed items among those [within] picks, with likes and reposts among them if [reactions]. When there are too few
     * and more are left to judge, only as far as both were judged: past there an item could be missing.
     */
    fun newest(within: Op<Boolean>, limit: Int, reactions: Boolean = true): Judged<Listed> {
        val single = singles(within, limit)
        if (!reactions || !showsDeeds) return single
        val grouped = deeds.reactedTo(within, limit)
        val floor = listOfNotNull(single.floor, grouped.floor).maxOrNull()
        val reactedTo = grouped.items.map { Listed.Deed(it.deed, it.uri, it.sortAt, by = "", subject = it.subject, reactions = it) }
        val items = (single.items + reactedTo).filter { floor == null || it.place >= floor }.sortedByDescending { it.place }.take(limit)
        return Judged(items, floor.takeIf { items.size < limit })
    }

    /** [newest] of the items that are one row each: all but likes and reposts. */
    private fun singles(within: Op<Boolean>, limit: Int): Judged<Listed> {
        var items = emptyList<Listed>()
        var last: ResultRow? = null
        for (most in LOOKED_AT) {
            val comments = judged(within, most, limit)
            val others =
                if (shownTexts.isNotEmpty() || showsDeeds) judgedOthers(within, most, until = comments.getOrNull(limit - 1))
                else emptyList()
            items = if (others.isEmpty()) comments else (comments + others).sortedByDescending { it.place }.take(limit)
            last = if (items.size < limit) lastOf(within, most) else null
            if (last == null) break
        }
        return Judged(items, floor = last?.let { InboxPosition(it[InboxItems.sortAt], it[InboxItems.uri]) })
    }

    /** The [most] newest rows of the viewer's that [within] picks and that could be listed. */
    private fun candidates(within: Op<Boolean>, most: Int): Query =
        InboxItems.select(CANDIDATE + mentions)
            .where {
                (InboxItems.did eq viewer.value) and within and NOT_GROUPED and couldBeListed
            }
            .orderBy(InboxItems.sortAt to SortOrder.DESC, InboxItems.uri to SortOrder.DESC)
            .limit(most)

    /** The [most]th candidate, when there are that many. */
    private fun lastOf(within: Op<Boolean>, most: Int): ResultRow? = candidates(within, most).offset(most - 1L).firstOrNull()

    /**
     * The texts other than comments, and what one account did, that are listed among the same [most] candidates [judged] reads, down to
     * [until], past which none can be on the page. Nothing more is asked when there are none, as in most Inboxes.
     */
    private fun judgedOthers(within: Op<Boolean>, most: Int, until: Listed?): List<Listed> {
        val from = candidates(within, most).alias("candidates")
        val rows =
            from
                .select(from.columns + from[mentions])
                .where { from[InboxItems.textKind] neq InboxSource.COMMENT.token }
                .filter { until == null || InboxPosition(it[from[InboxItems.sortAt]], it[from[InboxItems.uri]]) > until.place }
        val texts = rows.mapNotNull { row ->
            val source = InboxSource.entries.firstOrNull { it.token == row[from[InboxItems.textKind]] } ?: return@mapNotNull null
            // A quote's mention is told of only to a client that shows mentions in posts.
            val mentioned = row[from[mentions]] && source in shownTexts
            val reason = if (mentioned) NotificationReason.MENTION else NotificationReason.QUOTE
            Listed.Text(HeldText(row[from[InboxItems.uri]], source), row[from[InboxItems.sortAt]], reason)
        }
        val done = rows.mapNotNull { row ->
            val deed = SINGLE_DEEDS.firstOrNull { it.token == row[from[InboxItems.textKind]] } ?: return@mapNotNull null
            val by = row[from[InboxItems.writerDid]]
            Listed.Deed(deed, row[from[InboxItems.uri]], row[from[InboxItems.sortAt]], by, subject = row[from[InboxItems.subjectUri]])
        }
        val readable = transaction.readableTexts(texts.map { it.held }, viewer)
        return texts.filter { it.uri in readable } + stillSo(done)
    }

    /** Those of [done] that still hold and the viewer may be told of. */
    private fun stillSo(done: List<Listed.Deed>): List<Listed.Deed> =
        done
            .groupBy { it.deed }
            .flatMap { (deed, listed) ->
                val by = listed.map { it.by }
                when (deed) {
                    InboxDeed.FOLLOW -> deeds.followers(by).let { known -> listed.filter { it.by in known } }
                    InboxDeed.APPROVAL -> deeds.approvers(by).let { known -> listed.filter { it.by in known } }
                    InboxDeed.JOIN -> deeds.joined(listed.map { it.uri }).let { known -> listed.filter { it.uri in known } }
                    InboxDeed.LIKE,
                    InboxDeed.REPOST -> error("likes and reposts are grouped")
                }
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
            .withThreadRoots()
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
