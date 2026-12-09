@file:Suppress("TooManyFunctions") // Each kind of club record's labels, read for the viewers who may see them.

package io.github.solcott.activitytracker.appview.api

import io.github.solcott.activitytracker.appview.db.ClubEvents
import io.github.solcott.activitytracker.appview.db.ClubLabels
import io.github.solcott.activitytracker.appview.db.inChunks
import io.github.solcott.activitytracker.appview.index.BANNED_LABEL
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ClubLabelReason
import io.github.solcott.activitytracker.lexicon.app.LabelView
import io.github.solcott.activitytracker.lexicon.app.of
import org.jetbrains.exposed.v1.core.Column
import org.jetbrains.exposed.v1.core.Expression
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.exists
import org.jetbrains.exposed.v1.core.greater
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.isNotNull
import org.jetbrains.exposed.v1.core.isNull
import org.jetbrains.exposed.v1.core.like
import org.jetbrains.exposed.v1.core.not
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.core.stringParam
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.select

// A club's own labels (clubs/club-moderation), read only for subjects in that club's spaces: a record by its repo-style URI and the space
// it's held in (a thread's or comment's origin, the club's events space), or a member's account in the club. They never reach any other
// read, so a club's power stops at its own spaces. The app's labels (Moderation.kt) still apply on top.

/** Unexpired club labels, at [now]. */
private fun unexpired(now: Long = System.currentTimeMillis()): Op<Boolean> = ClubLabels.exp.isNull() or (ClubLabels.exp greater now)

/**
 * A club label [value] on the record [subject] held in the space [space] (a column of the outer query, such as a thread's origin), naming
 * no CID or [cid].
 */
internal fun clubLabelled(subject: Expression<String>, space: Expression<String>, value: String, cid: Column<String>? = null): Op<Boolean> =
    exists(
        ClubLabels.select(ClubLabels.rkey).where {
            (ClubLabels.subjectUri eq subject) and
                (ClubLabels.subjectSpace eq space) and
                (ClubLabels.value eq value) and
                unexpired() and
                (cid?.let { ClubLabels.cid.isNull() or (ClubLabels.cid eq it) } ?: Op.TRUE)
        },
    )

/**
 * Rows of a club's [space] (by [author], the record [record] at [cid]) served to [viewer]: everything but what the club took down, which
 * only its author still sees.
 */
internal fun clubServed(viewer: Did?, author: Column<String>, record: Column<String>, space: Column<String>, cid: Column<String>? = null) =
    not(clubLabelled(record, space, LabelValues.TAKEDOWN, cid)).let { served ->
        if (viewer == null) served else (author eq stringParam(viewer.value)) or served
    }

/**
 * A club record as held: its current [cid], the [space] it's held in, which a label must name to apply, and its [author], the only viewer a
 * label's reason is served to.
 */
internal data class HeldClubRecord(val cid: String?, val space: String, val author: String)

/**
 * The club labels on each of [subjects] (record URI to how it's held), in one query, as views from the club: subjects without any are
 * absent. Why the club labeled a record ([LabelView.reason]) is for its author's notice, so only [viewer] as its author gets it.
 */
internal fun JdbcTransaction.clubRecordLabels(subjects: Map<String, HeldClubRecord>, viewer: Did?): Map<String, List<LabelView>> {
    if (subjects.isEmpty()) return emptyMap()
    return subjects.keys
        .toList()
        .inChunks { chunk ->
            ClubLabels.select(
                    ClubLabels.clubDid,
                    ClubLabels.subjectUri,
                    ClubLabels.subjectSpace,
                    ClubLabels.value,
                    ClubLabels.cid,
                    ClubLabels.cts,
                    ClubLabels.reasonType,
                    ClubLabels.ruleTitle,
                )
                .where { (ClubLabels.subjectUri inList chunk) and ClubLabels.subjectSpace.isNotNull() and unexpired() }
                .toList()
        }
        .filter { row ->
            val held = subjects.getValue(row[ClubLabels.subjectUri])
            row[ClubLabels.subjectSpace] == held.space && row[ClubLabels.cid].let { it == null || it == held.cid }
        }
        .labelViews { row ->
            val author = subjects.getValue(row[ClubLabels.subjectUri]).author
            reasonOf(row).takeIf { viewer?.value == author }
        }
}

/** [club]'s labels on each of [members]' accounts, written in its members space, as views; members without any are absent. */
internal fun JdbcTransaction.clubAccountLabels(club: String, members: Collection<String>): Map<String, List<LabelView>> {
    if (members.isEmpty()) return emptyMap()
    return members
        .distinct()
        .inChunks { chunk ->
            ClubLabels.select(ClubLabels.clubDid, ClubLabels.subjectUri, ClubLabels.value, ClubLabels.cts)
                .where { accountLabel(stringParam(club)) and (ClubLabels.subjectUri inList chunk) }
                .toList()
        }
        .labelViews()
}

/** Whether [club] took down the account [member] inside the club, correlated to the outer query's [member] column. */
internal fun clubAccountTakenDown(club: Expression<String>, member: Expression<String>): Op<Boolean> =
    exists(
        ClubLabels.select(ClubLabels.rkey).where { accountLabel(club, LabelValues.TAKEDOWN) and (ClubLabels.subjectUri eq member) },
    )

/**
 * Accounts in [club] (the outer query's [member] column) served to [viewer]: all but those the club took down, whose threads, comments,
 * answers, activities and stats inside the club only the account itself still sees (clubs/club-moderation).
 */
internal fun clubAccountServed(viewer: Did?, club: Expression<String>, member: Expression<String>): Op<Boolean> =
    not(clubAccountTakenDown(club, member)).let { served ->
        if (viewer == null) served else (member eq stringParam(viewer.value)) or served
    }

/** The accounts [club] took down in its members space and hasn't let expire. */
internal fun JdbcTransaction.takenDownAccounts(club: String): Set<String> =
    ClubLabels.select(ClubLabels.subjectUri)
        .where { accountLabel(stringParam(club), LabelValues.TAKEDOWN) }
        .map { it[ClubLabels.subjectUri] }
        .toSet()

/**
 * Of [authors], those [club]'s pages hide from [viewer]: those in a block with them, and accounts the club took down
 * (clubs/club-moderation), which are hidden from everyone but themselves.
 */
internal fun JdbcTransaction.clubHiddenFrom(viewer: Did?, club: String, authors: Collection<String>): Set<String> =
    takenDownAccounts(club).let { takenDown ->
        if (viewer == null) takenDown else blockedAmong(viewer.value, authors) + (takenDown - viewer.value)
    }

/** A `LIKE` pattern for space URIs of the space [type]. */
private fun spacePattern(type: String): String = "%/$type/%"

/** [clubLabelled] for a record the club wrote into its own space of [type] (an event), whose rows don't keep the space. */
internal fun eventLabelled(event: Expression<String>, value: String, type: String): Op<Boolean> =
    exists(
        ClubLabels.select(ClubLabels.rkey).where {
            (ClubLabels.subjectUri eq event) and
                (ClubLabels.subjectSpace like spacePattern(type)) and
                (ClubLabels.value eq value) and
                unexpired()
        },
    )

/** The club's labels on each of [events] from its events space, as views; events without any are absent. */
internal fun JdbcTransaction.clubEventLabels(events: Collection<String>): Map<String, List<LabelView>> {
    if (events.isEmpty()) return emptyMap()
    return events
        .distinct()
        .inChunks { chunk ->
            ClubLabels.select(ClubLabels.clubDid, ClubLabels.subjectUri, ClubLabels.value, ClubLabels.cts)
                .where {
                    (ClubLabels.subjectUri inList chunk) and
                        (ClubLabels.subjectSpace like spacePattern(Nsid.SPACE_CLUB_EVENTS)) and
                        unexpired()
                }
                .toList()
        }
        .labelViews()
}

/** Events the club hasn't taken down: an event's author is the club, so a taken-down one is served to no one. */
internal fun eventNotTakenDown(): Op<Boolean> = not(eventLabelled(ClubEvents.uri, LabelValues.TAKEDOWN, Nsid.SPACE_CLUB_EVENTS))

/** The accounts [club] labeled `banned` in its members space and hasn't let expire. */
internal fun JdbcTransaction.bannedAccounts(club: String): List<String> =
    ClubLabels.select(ClubLabels.subjectUri).where { accountLabel(stringParam(club), BANNED_LABEL) }.map { it[ClubLabels.subjectUri] }

/**
 * Whether the club in [club] labeled the account in [member] `banned` and the label hasn't expired, correlated to the outer query. Read
 * live, so a ban by label holds with no membership and ends when the label expires (clubs/club-moderation).
 */
internal fun bannedByLabel(club: Expression<String>, member: Expression<String>): Op<Boolean> =
    exists(
        ClubLabels.select(ClubLabels.rkey).where { accountLabel(club, BANNED_LABEL) and (ClubLabels.subjectUri eq member) },
    )

/** [bannedByLabel] for one club and account, outside a query. */
internal fun JdbcTransaction.isBannedByLabel(club: String, member: String): Boolean =
    ClubLabels.select(ClubLabels.rkey)
        .where { accountLabel(stringParam(club), BANNED_LABEL) and (ClubLabels.subjectUri eq member) }
        .limit(1)
        .any()

/** [club]'s unexpired account labels in its members space, of [value] when given; the caller adds which accounts. */
private fun accountLabel(club: Expression<String>, value: String? = null): Op<Boolean> =
    (ClubLabels.clubDid eq club) and ClubLabels.subjectSpace.isNull() and (value?.let { ClubLabels.value eq it } ?: Op.TRUE) and unexpired()

/**
 * Label rows (with club, subject, value and `cts` selected) as views per subject: one per labeler and value, the newest, whose [reason]
 * says why when the reader serves one, sorted by value.
 */
private fun List<ResultRow>.labelViews(reason: (ResultRow) -> ClubLabelReason? = { null }): Map<String, List<LabelView>> =
    sortedByDescending {
        it[ClubLabels.cts]
    }
    .groupBy({ it[ClubLabels.subjectUri] }, { LabelView(Did(it[ClubLabels.clubDid]), value = it[ClubLabels.value], reason = reason(it)) })
    .mapValues { (_, labels) -> labels.distinctBy { it.src to it.value }.sortedBy { it.value } }

/** Why the club labeled it, from the label's row, when the club said. */
private fun reasonOf(row: ResultRow): ClubLabelReason? = ClubLabelReason.of(row[ClubLabels.reasonType], row[ClubLabels.ruleTitle])
