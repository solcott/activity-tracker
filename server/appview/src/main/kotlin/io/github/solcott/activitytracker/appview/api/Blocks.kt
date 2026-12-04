@file:Suppress("TooManyFunctions") // Every block and mute rule: the predicates queries share and the lookups, one and batched.

package io.github.solcott.activitytracker.appview.api

import io.github.solcott.activitytracker.appview.db.Blocks
import io.github.solcott.activitytracker.appview.db.IN_LIST_CHUNK
import io.github.solcott.activitytracker.appview.db.Mutes
import io.github.solcott.activitytracker.appview.db.inChunks
import io.github.solcott.activitytracker.appview.db.inChunksToSet
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import org.jetbrains.exposed.v1.core.Column
import org.jetbrains.exposed.v1.core.Expression
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.exists
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.not
import org.jetbrains.exposed.v1.core.notInSubQuery
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.core.stringParam
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.select

/**
 * True while either of [a] and [b] blocks the other, with a `graph.block` or an `app.bsky.graph.block`: a block works both ways and its
 * source doesn't matter. Correlated to the outer query when either is a column.
 */
internal fun blocked(a: Expression<String>, b: Expression<String>): Op<Boolean> =
    exists(Blocks.select(Blocks.uri).where { blockBetween(a, b) })

/** A [Blocks] row made by either of [a] and [b] against the other: the one rule [blocked] and [isBlocked] share. */
private fun blockBetween(a: Expression<String>, b: Expression<String>): Op<Boolean> =
    ((Blocks.authorDid eq a) and (Blocks.subjectDid eq b)) or ((Blocks.authorDid eq b) and (Blocks.subjectDid eq a))

/**
 * No block either way between [viewer] and [author], [blocked]'s rule read as two uncorrelated sets of the viewer's blocks rather than
 * checked per row (`visibleTo`'s `viewerSets`). The block columns are `NOT NULL`, so `NOT IN` has no `NULL` trap.
 */
internal fun notBlockedBySets(viewer: String, author: Column<String>): Op<Boolean> =
    (author notInSubQuery Blocks.select(Blocks.subjectDid).where { Blocks.authorDid eq viewer }) and
        (author notInSubQuery Blocks.select(Blocks.authorDid).where { Blocks.subjectDid eq viewer })

/** [blocked] for a known [viewer]; a null viewer (signed out) is in no block. */
internal fun notBlocked(viewer: Did?, other: Expression<String>): Op<Boolean> =
    if (viewer == null) Op.TRUE else not(blocked(stringParam(viewer.value), other))

/**
 * A third party's [account] that [viewer] may be shown in a list or count: in no block with them ([notBlocked]) and [listed]. Mutes apply
 * only where a query says so.
 */
internal fun accountShownTo(viewer: Did?, account: Column<String>): Op<Boolean> = recordShownTo(viewer, account)

/**
 * A row by [author] (and, when given, the record [record] at [cid]) that [viewer] may be shown anywhere: in no block with its author
 * ([notBlocked]), [served] and [unhidden], the viewer's own excepted from the last two. Without [record] it is an account's rule
 * ([accountShownTo]).
 */
internal fun recordShownTo(
    viewer: Did?,
    author: Column<String>,
    record: Column<String>? = null,
    cid: Column<String>? = null,
): Op<Boolean> = notBlocked(viewer, author) and served(viewer, author, record, cid) and unhidden(viewer, author, record)

/**
 * An [account] a board or total may show [viewer] (clubs/club-stats): in no block with them either way ([notBlocked]) and without `!hide`
 * ([unhidden]), the viewer always seeing themselves. Unlike [accountShownTo] it doesn't ask [served]: a board's scope judges that apart.
 */
internal fun boardShows(viewer: Did, account: Column<String>): Op<Boolean> =
    notBlocked(viewer, account) and unhiddenTo(stringParam(viewer.value), account)

/** [recordShownTo], less the authors [viewer] mutes ([notMuted]): what a list or count of others' rows shows them. */
internal fun recordListedTo(
    viewer: Did?,
    author: Column<String>,
    record: Column<String>? = null,
    cid: Column<String>? = null,
): Op<Boolean> = recordShownTo(viewer, author, record, cid) and notMuted(viewer, author)

/** True while [viewer] mutes [subject]. Mutes are one-way: only the muter's own reads apply it. */
internal fun notMuted(viewer: Did?, subject: Expression<String>): Op<Boolean> =
    if (viewer == null) Op.TRUE
    else not(exists(Mutes.select(Mutes.uri).where { (Mutes.authorDid eq viewer.value) and (Mutes.subjectDid eq subject) }))

/** Whether [a] and [b] are in a block, made by either. */
internal fun JdbcTransaction.isBlocked(a: String, b: String): Boolean =
    !Blocks.select(Blocks.uri).where { blockBetween(stringParam(a), stringParam(b)) }.limit(1).empty()

/**
 * [viewer]'s own block of [subject]: their `graph.block` if they have one, else their `app.bsky.graph.block`. Never [subject]'s block of
 * [viewer], so a block stays silent.
 */
internal fun JdbcTransaction.ownBlock(viewer: String, subject: String): String? = ownBlocks(viewer, listOf(subject))[subject]

/** [ownBlock] for each of [subjects], in one query per [IN_LIST_CHUNK] of them: subjects [viewer] doesn't block are absent. */
internal fun JdbcTransaction.ownBlocks(viewer: String, subjects: Collection<String>): Map<String, String> =
    subjects
        .distinct()
        .inChunks { chunk ->
            Blocks.select(Blocks.subjectDid, Blocks.uri)
                .where { (Blocks.authorDid eq viewer) and (Blocks.subjectDid inList chunk) }
                .map { it[Blocks.subjectDid] to it[Blocks.uri] }
        }
        .groupBy({ it.first }, { it.second })
        .mapValues { (_, uris) -> uris.minWith(compareBy<String> { if (it.contains("/${Nsid.GRAPH_BLOCK}/")) 0 else 1 }.thenBy { it }) }

/** Of [others], those in a block with [viewer], made by either ([isBlocked] for many), in one query per [IN_LIST_CHUNK] of them. */
internal fun JdbcTransaction.blockedAmong(viewer: String, others: Collection<String>): Set<String> =
    others.distinct().inChunksToSet { chunk ->
        Blocks.select(Blocks.authorDid, Blocks.subjectDid)
            .where {
                ((Blocks.authorDid eq viewer) and (Blocks.subjectDid inList chunk)) or
                    ((Blocks.subjectDid eq viewer) and (Blocks.authorDid inList chunk))
            }
            .map { if (it[Blocks.authorDid] == viewer) it[Blocks.subjectDid] else it[Blocks.authorDid] }
    }

/** [viewer]'s mute of each of [subjects] they mute, in one query per [IN_LIST_CHUNK] of them. */
internal fun JdbcTransaction.ownMutes(viewer: String, subjects: Collection<String>): Map<String, String> =
    subjects
        .distinct()
        .inChunks { chunk ->
            Mutes.select(Mutes.subjectDid, Mutes.uri)
                .where { (Mutes.authorDid eq viewer) and (Mutes.subjectDid inList chunk) }
                .orderBy(Mutes.uri to SortOrder.DESC)
                .map { it[Mutes.subjectDid] to it[Mutes.uri] }
        }
        .toMap()

/** Of [authors], those [viewer] mutes ([ownMutes]). */
internal fun JdbcTransaction.mutedAmong(viewer: Did?, authors: Collection<String>): Set<String> =
    if (viewer == null || authors.isEmpty()) emptySet() else ownMutes(viewer.value, authors).keys
