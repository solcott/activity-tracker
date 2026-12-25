package io.github.solcott.activitytracker.appview.api

import io.github.solcott.activitytracker.appview.db.ClubThreads
import io.github.solcott.activitytracker.appview.db.CommentHides
import io.github.solcott.activitytracker.appview.db.Comments
import io.github.solcott.activitytracker.appview.db.greatest
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.app.CommentView
import io.github.solcott.activitytracker.lexicon.app.CommentViewerState
import io.github.solcott.activitytracker.lexicon.app.GetComments
import io.github.solcott.activitytracker.lexicon.app.Paging
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.ThreadView
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.narrower
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import kotlin.time.Instant
import org.jetbrains.exposed.v1.core.Case
import org.jetbrains.exposed.v1.core.Column
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.alias
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.count
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.exists
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.min
import org.jetbrains.exposed.v1.core.not
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.select

// Who sees each comment and reply, and `getComments`' pages of threads ([Views.comments]). Every comment query, count or list, goes
// through [admittedComments] and [commentsListedFor] or [commentsVisibleTo], so the count matches the pages.

/**
 * Comments joined to the [subject] they name, for [commentsVisibleTo]. Like likes, a comment is served by the subject's current visibility
 * wherever it's stored, but never wider than the audience it was written for.
 */
internal fun admittedComments(subject: Subject) =
    Comments.join(subject.table, JoinType.INNER, Comments.subjectUri, subject.uri)
        .join(
            Roots,
            JoinType.LEFT,
            Comments.threadUri,
            Roots[Comments.uri],
            additionalConstraint = { Roots[Comments.subjectUri] eq Comments.subjectUri },
        )

/** The top-level comment of each comment's thread, in [admittedComments], when it's indexed on the same subject. */
internal val Roots = Comments.alias("roots")

/**
 * Comments on subjects [viewer] may already see (the caller filters the subjects) that they may see too: while the commenter may still see
 * the subject at its current visibility, and the comment's audience admits the viewer, judged against the subject's author. Tiers nest, so
 * a comment is shown at the narrower of the subject's visibility and its audience. A commenter in a block with the viewer, or muted by
 * them, is never shown to them, and a comment taken down, or by an account that isn't served, only to its commenter.
 */
internal fun commentsVisibleTo(viewer: Did?, subject: Subject): Op<Boolean> =
    if (subject == Subject.THREAD) {
        // A thread's comments come only from its discussion space, carry no audience, and stay after their commenter leaves the club: the
        // caller has checked the viewer may read the club's discussions (clubs/club-discussions). A commenter in a block with the thread's
        // author is left out ([Subject.visibleTo]), as on any subject.
        subject.visibleTo(Comments.authorDid) and
            fromThreadSpace(subject, Comments.origin) and
            clubServed(viewer, Comments.authorDid, Comments.uri, Comments.origin, Comments.cid) and
            clubAccountServed(viewer, ClubThreads.clubDid, Comments.authorDid) and
            recordListedTo(viewer, Comments.authorDid, Comments.uri, Comments.cid)
    } else {
        subject.visibleTo(Comments.authorDid) and
            commentAudienceAdmits(viewer, subject) and
            recordListedTo(viewer, Comments.authorDid, Comments.uri, Comments.cid)
    }

/**
 * [commentsVisibleTo]'s reading rule for a [reader] that varies per row, a column of the outer query such as a comment like's giver: the
 * subject's visibility admits them, and so do the comment's audience and its root's ([commentAudienceAdmits]), and they're in no block with
 * the commenter. It leaves out what [commentsVisibleTo] adds only for showing a comment to someone: the takedown, `!hide` and mute rules
 * ([recordListedTo]) decide whether the viewer is shown the comment, which a caller has already applied, and say nothing about whether a
 * third party may read it.
 */
internal fun commentsVisibleTo(reader: Column<String>, subject: Subject): Op<Boolean> =
    if (subject == Subject.THREAD) {
        subject.visibleTo(reader) and fromThreadSpace(subject, Comments.origin) and not(blocked(reader, Comments.authorDid))
    } else {
        subject.visibleTo(reader) and commentAudienceAdmits(reader, subject) and not(blocked(reader, Comments.authorDid))
    }

/**
 * The tier a [row] of [admittedComments] is served at, as [commentsVisibleTo] admits it: the narrowest of its [subject]'s visibility, its
 * audience and, for a reply, its thread's root's audience while the root is indexed on the same subject ([commentAudienceAdmits]).
 */
internal fun commentTier(row: ResultRow, subject: Subject): String =
    listOfNotNull(row[checkNotNull(subject.visibility)], row[Comments.audience], row.getOrNull(Roots[Comments.audience]))
        .reduce(Visibility::narrower)

/**
 * The subject's author hid the comment (`feed.commentHide`), from their repo or their interactions space. Checked here rather than at index
 * time, so a hide indexed before its comment counts, and a hide by anyone else changes nothing.
 */
internal fun hiddenByAthlete(subject: Subject): Op<Boolean> =
    // Hiding others' comments on a thread belongs to club moderation, not its author.
    if (subject == Subject.THREAD) Op.FALSE
    else
        exists(
            CommentHides.select(CommentHides.uri).where {
                (CommentHides.commentUri eq Comments.uri) and (CommentHides.authorDid eq subject.author)
            },
        )

/**
 * The comments listed for [viewer]: [commentsVisibleTo], and a hidden one ([hiddenByAthlete]) only for the subject's author and its
 * commenter. It's never counted ([hydrate] leaves it out for everyone), so the count matches the listed comments that aren't hidden.
 */
internal fun commentsListedFor(viewer: Did?, subject: Subject): Op<Boolean> {
    val shown = commentsVisibleTo(viewer, subject)
    if (viewer == null) return shown and not(hiddenByAthlete(subject))
    return shown and (not(hiddenByAthlete(subject)) or (subject.author eq viewer.value) or (Comments.authorDid eq viewer.value))
}

/**
 * Views of comment [rows] on an activity of [athlete]'s, in order. An author with no profile row shows as `handle.invalid` rather than the
 * comment being left out, so what's listed always matches what [commentsVisibleTo] counts. Only the athlete and each commenter are listed
 * hidden comments ([commentsListedFor]), so any listed one that's hidden is theirs to see marked. With no [athlete] the rows may be on
 * several athletes' subjects, and none of them hidden.
 */
internal fun JdbcTransaction.commentViews(
    rows: List<ResultRow>,
    subject: Subject,
    viewer: Did?,
    athlete: String?,
    avatars: AvatarUrls,
): List<CommentView> {
    if (rows.isEmpty()) return emptyList()
    val uris = rows.map { it[Comments.uri] }
    val likeCounts = commentLikeCounts(subject, uris, viewer)
    val viewerLikes = viewer?.let { viewerLikes(it, uris) }
    val authors = basicProfiles(rows.map { it[Comments.authorDid] }, avatars)
    val hidden =
        if (subject == Subject.THREAD || athlete == null) emptySet()
        else
            CommentHides.select(CommentHides.commentUri)
                .where { (CommentHides.commentUri inList rows.map { it[Comments.uri] }) and (CommentHides.authorDid eq athlete) }
                .map { it[CommentHides.commentUri] }
                .toSet()
    val labels = labelViews(rows.associate { it[Comments.uri] to it[Comments.cid] })
    // A thread's comments also carry their club's own labels (clubs/club-moderation), from the space they're held in.
    val clubLabels =
        if (subject == Subject.THREAD)
            clubRecordLabels(
                rows.associate { it[Comments.uri] to HeldClubRecord(it[Comments.cid], it[Comments.origin], it[Comments.authorDid]) },
                viewer,
            )
        else emptyMap()
    val mentions =
        servedMentions(
            rows.associate {
                // A comment on a thread is served only from its club's discussion space.
                val club = if (subject == Subject.THREAD) SpaceUri(it[Comments.origin]).authority.value else null
                it[Comments.uri] to WrittenText(it[Comments.authorDid], it[Comments.text], it[Comments.facets], club)
            },
            viewer,
        )
    return rows.map { c ->
        CommentView(
            uri = AtUri(c[Comments.uri]),
            cid = Cid(c[Comments.cid]),
            author = authors[c[Comments.authorDid]] ?: unknownProfile(c[Comments.authorDid]),
            text = c[Comments.text],
            facets = mentions[c[Comments.uri]],
            createdAt = Instant.fromEpochMilliseconds(c[Comments.createdAt]),
            hidden = true.takeIf { c[Comments.uri] in hidden },
            audience = c[Comments.audience].takeIf { it != Visibility.PUBLIC },
            root = c[Comments.threadCid]?.let { StrongRef(AtUri(c[Comments.threadUri]), Cid(it)) },
            parent = c[Comments.parentUri]?.let { uri -> c[Comments.parentCid]?.let { StrongRef(AtUri(uri), Cid(it)) } },
            labels = (labels[c[Comments.uri]].orEmpty() + clubLabels[c[Comments.uri]].orEmpty()).ifEmpty { null },
            likeCount = likeCounts[c[Comments.uri]] ?: 0,
            viewer = viewerLikes?.let { likes -> CommentViewerState(like = likes[c[Comments.uri]]?.let(::AtUri)) },
        )
    }
}

/** atproto's handle for an account whose handle can't be resolved. */

/** The view of [did] when there's no profile to show: its DID with [Handle.INVALID]. */
internal fun unknownProfile(did: String) = ProfileViewBasic(did = Did(did), handle = Handle.INVALID)

/** A comment row's place in a keyset on (created_at, uri). */
internal fun commentCursor(row: ResultRow): String = cursorOf(row[Comments.createdAt], row[Comments.uri])

/** Replies listed with each thread in a page of threads; the rest come a page at a time with `root`. */
private const val FIRST_REPLIES = 3

/**
 * Where a comment places its thread: a top-level comment by its own `createdAt`, and a reply by the later of its `createdAt` and when it
 * was first indexed. Clients set `createdAt`, so a reply backdated (or from a skewed clock) can't move its thread earlier, and a reply
 * indexed after a page was read never lowers its thread's place below that page's cursor.
 */
private val threadPlace =
    Case().When(Comments.uri eq Comments.threadUri, Comments.createdAt).Else(greatest<Long>(Comments.createdAt, Comments.indexedAt))

/**
 * A page of threads: the listed rows grouped by thread, ordered by each thread's earliest [threadPlace], a keyset with `HAVING` on
 * (MIN(place), thread_uri), cursor `"<minPlace>::<threadUri>"`. That's the root's, unless it isn't listed: then the thread, a placeholder,
 * is placed by its earliest listed reply, revealing nothing of the root's time. Each thread comes with its [FIRST_REPLIES] oldest listed
 * replies, read with one limited query per thread on `comments_thread_idx`, and its count of listed replies, so a page's cost follows its
 * size rather than its largest thread.
 */
@Suppress("LongParameterList") // The request, how its rows are listed, and whose subject and view they are.
internal fun JdbcTransaction.threadPage(
    params: GetComments.Params,
    avatars: AvatarUrls,
    listed: Op<Boolean>,
    athlete: String,
    subject: Subject,
    viewer: Did?,
): GetComments.Output {
    val pageSize = Paging.clamp(params.limit)
    val first = threadPlace.min()
    val threads =
        admittedComments(subject)
            .select(Comments.threadUri, first)
            .where { listed }
            .groupBy(Comments.threadUri)
            .having { havingAfter(first, Comments.threadUri, params.cursor) }
            .orderBy(first to SortOrder.ASC, Comments.threadUri to SortOrder.ASC)
            .limit(pageSize)
            .toList()
    val next = nextCursor(threads, pageSize) { cursorOf(it[first], it[Comments.threadUri]) }
    val threadUris = threads.map { it[Comments.threadUri] }
    if (threadUris.isEmpty()) return GetComments.Output(params.uri, comments = emptyList(), cursor = next, threads = emptyList())
    val isRoot = Comments.uri eq Comments.threadUri
    val rootRows = listedRows(subject, listed and (Comments.uri inList threadUris) and isRoot)
    val replyCount = Comments.uri.count()
    val replyCounts =
        admittedComments(subject)
            .select(Comments.threadUri, replyCount)
            .where { listed and (Comments.threadUri inList threadUris) and not(isRoot) }
            .groupBy(Comments.threadUri)
            .associate { it[Comments.threadUri] to it[replyCount].toInt() }
    val firstReplyRows =
        replyCounts.keys.associateWith { thread ->
            listedRows(subject, listed and (Comments.threadUri eq thread) and not(isRoot), limit = FIRST_REPLIES)
        }
    val views = commentViews(rootRows + firstReplyRows.values.flatten(), subject, viewer, athlete, avatars).associateBy { it.uri.value }
    return GetComments.Output(
        uri = params.uri,
        comments = rootRows.mapNotNull { views[it[Comments.uri]] },
        cursor = next,
        threads =
            threadUris.map { thread ->
                val replies = firstReplyRows[thread].orEmpty()
                val count = replyCounts[thread] ?: 0
                ThreadView(
                    uri = AtUri(thread),
                    root = views[thread],
                    replies = replies.mapNotNull { views[it[Comments.uri]] },
                    replyCount = count,
                    repliesCursor = replies.lastOrNull()?.takeIf { count > FIRST_REPLIES }?.let(::commentCursor),
                )
            },
    )
}

/** The comment rows on a [subject] matching [where], oldest first, the first [limit] of them if given. */
internal fun listedRows(subject: Subject, where: Op<Boolean>, limit: Int? = null): List<ResultRow> =
    admittedComments(subject)
        .select(Comments.columns)
        .where { where }
        .orderBy(Comments.createdAt to SortOrder.ASC, Comments.uri to SortOrder.ASC)
        .let { if (limit != null) it.limit(limit) else it }
        .toList()
