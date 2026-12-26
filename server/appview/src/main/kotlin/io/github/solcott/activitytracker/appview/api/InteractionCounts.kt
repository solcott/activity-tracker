package io.github.solcott.activitytracker.appview.api

import io.github.solcott.activitytracker.appview.db.Comments
import io.github.solcott.activitytracker.appview.db.Likes
import io.github.solcott.activitytracker.lexicon.Did
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.count
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.not
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.select

// The like and comment counts activity and post views carry, by the rules getLikes and getComments list by. Each takes the subjects to
// read as [countedAs]' keys and counts each toward its value: a combined activity takes its members' likes and comments (each post counts
// as itself). Each also limits the subject side to the same URIs: redundant with the join, but Postgres doesn't carry the list across it,
// so
// without it a page with many likes hashes every subject (docs/perf/appview-read-path.md, problem 4).

/**
 * Distinct givers of the likes on each of [countedAs]' subjects that [viewer] is shown ([likesShownTo]), counted toward the subject each is
 * shown as. Repos may hold duplicate like records, and a giver may have liked a combined activity and its member too, so givers are
 * counted, not records.
 */
internal fun JdbcTransaction.likeCounts(subject: Subject, countedAs: Map<String, String>, viewer: Did?): Map<String, Long> =
    admittedLikes(subject)
        .select(Likes.subjectUri, Likes.authorDid)
        .where { (Likes.subjectUri inList countedAs.keys) and (subject.uri inList countedAs.keys) and likesShownTo(viewer, subject) }
        .withDistinct()
        .toList()
        .groupBy({ countedAs.getValue(it[Likes.subjectUri]) }) { it[Likes.authorDid] }
        .mapValues { (_, givers) -> givers.toSet().size.toLong() }

/**
 * The comments and replies on each of [countedAs]' subjects that [viewer] is shown ([commentsVisibleTo]) and that the athlete hasn't hidden
 * ([hiddenByAthlete]), counted toward the subject each is shown as: what `getComments` lists, less those marked hidden, so the count
 * matches the pages.
 */
internal fun JdbcTransaction.commentCounts(subject: Subject, countedAs: Map<String, String>, viewer: Did?): Map<String, Long> {
    val count = Comments.uri.count()
    return admittedComments(subject)
        .select(Comments.subjectUri, count)
        .where {
            (Comments.subjectUri inList countedAs.keys) and
                (subject.uri inList countedAs.keys) and
                commentsVisibleTo(viewer, subject) and
                not(hiddenByAthlete(subject))
        }
        .groupBy(Comments.subjectUri)
        .toList()
        .groupBy({ countedAs.getValue(it[Comments.subjectUri]) }) { it[count] }
        .mapValues { (_, counts) -> counts.sum() }
}

/**
 * Distinct givers of the likes on each of the comments [uris] on [subject] (comments [viewer] is already shown): a giver counts while they
 * may read the comment ([commentsVisibleTo] for the giver: the subject at its current visibility, the comment's and its root's audience, no
 * block with the commenter) and [viewer] may be shown the giver ([accountShownTo]). Repos may hold duplicate like records, so givers are
 * counted, not records.
 */
internal fun JdbcTransaction.commentLikeCounts(subject: Subject, uris: List<String>, viewer: Did?): Map<String, Long> {
    val giver = Likes.authorDid
    return admittedComments(subject)
        .join(Likes, JoinType.INNER, Comments.uri, Likes.subjectUri)
        .select(Comments.uri, giver)
        .where {
            (Comments.uri inList uris) and commentLikesShownTo(viewer, subject)
        }
        .withDistinct()
        .toList()
        .groupBy({ it[Comments.uri] }) { it[giver] }
        .mapValues { (_, givers) -> givers.toSet().size.toLong() }
}

/** The likes of comments on [subject], comments [viewer] is already shown, that they are shown too: [commentLikeCounts]' rule. */
internal fun commentLikesShownTo(viewer: Did?, subject: Subject): Op<Boolean> =
    commentsVisibleTo(Likes.authorDid, subject) and accountShownTo(viewer, Likes.authorDid) and fromThreadSpace(subject, Likes.origin)
