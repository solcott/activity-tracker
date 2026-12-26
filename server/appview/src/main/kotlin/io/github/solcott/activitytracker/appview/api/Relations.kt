package io.github.solcott.activitytracker.appview.api

import io.github.solcott.activitytracker.appview.db.Actors
import io.github.solcott.activitytracker.appview.db.Blocks
import io.github.solcott.activitytracker.appview.db.FollowApprovals
import io.github.solcott.activitytracker.appview.db.Follows
import io.github.solcott.activitytracker.appview.db.inChunksToSet
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.FollowPolicy
import org.jetbrains.exposed.v1.core.Column
import org.jetbrains.exposed.v1.core.Expression
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.exists
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.not
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.Query
import org.jetbrains.exposed.v1.jdbc.andWhere
import org.jetbrains.exposed.v1.jdbc.select

// What stands between two groups of accounts, read once for all their pairs.

/** An account that names or is named by another, for the pair sets of [Relations]. */
private typealias DidPair = Pair<String, String>

/**
 * The effective follows and the blocks between two groups of accounts, read once for all their pairs ([relationsBetween]):
 * [effectiveFollow] and [blocked] as sets.
 */
internal class Relations(private val follows: Set<DidPair>, private val blocks: Set<DidPair>) {
    /** Whether [author]'s follow of [subject] counts ([effectiveFollow]). */
    fun follows(author: String, subject: String): Boolean = author to subject in follows

    /** Whether each effectively follows the other. */
    fun mutual(a: String, b: String): Boolean = follows(a, b) && follows(b, a)

    /** Whether [a] and [b] are in a block, made by either ([blocked]). */
    fun blocked(a: String, b: String): Boolean = a to b in blocks || b to a in blocks
}

/** Rows whose [a] and [b] are one of [ones] and one of [others], either way round. */
private fun between(a: Column<String>, b: Column<String>, ones: Collection<String>, others: List<String>): Op<Boolean> =
    ((a inList ones) and (b inList others)) or ((a inList others) and (b inList ones))

/** The follows between each of [ones] and each of [others] that [count], as follower and followed. */
private fun JdbcTransaction.followsBetween(ones: Collection<String>, others: Collection<String>, count: Op<Boolean>): Set<DidPair> =
    others.inChunksToSet { chunk ->
        Follows.select(Follows.authorDid, Follows.subjectDid)
            .where { between(Follows.authorDid, Follows.subjectDid, ones, chunk) and count }
            .map { it[Follows.authorDid] to it[Follows.subjectDid] }
    }

/** The [acceptedFollow]s between each of [ones] and each of [others], saying nothing of any block. */
internal fun JdbcTransaction.acceptedBetween(ones: Collection<String>, others: Collection<String>): Relations =
    Relations(followsBetween(ones, others, acceptedFollow()), blocks = emptySet())

/**
 * [effectiveFollow] whatever blocks stand between the two: what the public follow and approval records say on their own. Only for telling
 * someone else about the pair, where a difference would give a private block away; never for who may read what.
 */
internal fun acceptedFollow(): Op<Boolean> =
    not(approvesFollowers(Follows.subjectDid)) or
        exists(
            FollowApprovals.select(FollowApprovals.uri).where {
                (FollowApprovals.authorDid eq Follows.subjectDid) and (FollowApprovals.subjectDid eq Follows.authorDid)
            },
        )

/** Whether [account] approves who follows it: its follows count only once approved. */
internal fun approvesFollowers(account: Expression<String>): Op<Boolean> = exists(approving().andWhere { Actors.did eq account })

/** Whether [account] approves who follows it, asked on its own. */
internal fun JdbcTransaction.approvesFollowers(account: Did): Boolean = !approving().andWhere { Actors.did eq account.value }.empty()

private fun approving(): Query = Actors.select(Actors.did).where { Actors.followPolicy eq FollowPolicy.APPROVE }

/** What stands between each of [ones] and each of [others], in two queries per chunk of the [others]. */
internal fun JdbcTransaction.relationsBetween(ones: Collection<String>, others: Collection<String>): Relations {
    if (ones.isEmpty()) return Relations(emptySet(), emptySet())
    return Relations(
        follows = followsBetween(ones, others, effectiveFollow()),
        blocks =
            others.inChunksToSet { chunk ->
                Blocks.select(Blocks.authorDid, Blocks.subjectDid)
                    .where { between(Blocks.authorDid, Blocks.subjectDid, ones, chunk) }
                    .map { it[Blocks.authorDid] to it[Blocks.subjectDid] }
            },
    )
}
