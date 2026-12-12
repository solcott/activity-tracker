package io.github.solcott.activitytracker.appview.index

import io.github.solcott.activitytracker.appview.db.GoalPauseNotes
import io.github.solcott.activitytracker.appview.db.Goals
import io.github.solcott.activitytracker.appview.db.placeTierRow
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.GoalKind
import io.github.solcott.activitytracker.lexicon.app.GoalMark
import io.github.solcott.activitytracker.lexicon.app.GoalRecord
import io.github.solcott.activitytracker.lexicon.app.MarkSubject
import io.github.solcott.activitytracker.lexicon.app.PauseNoteRecord
import io.github.solcott.activitytracker.lexicon.app.clubGoal
import io.github.solcott.activitytracker.lexicon.app.firstDay
import io.github.solcott.activitytracker.lexicon.app.goalDate
import io.github.solcott.activitytracker.lexicon.app.known
import kotlinx.serialization.json.JsonObject
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.upsert

// Indexing of `goal.goal` records and their pause notes (goals/goal-records, goals/goal-pauses), which the Indexer hands off here.

/**
 * [placement]'s copy of a goal, placed by origin like a gear item ([place]). Untrusted: a goal whose lists or text break the lexicon's
 * bounds, or whose dates don't parse, is dropped like any invalid record; one of a kind this AppView knows must also have what that kind
 * needs ([known]). A kind from a newer client is kept as it is and served with no progress.
 */
@Suppress("LongParameterList") // The record, and where it's from.
internal fun JdbcTransaction.upsertGoal(author: Did, uri: AtUri, cid: String, json: JsonObject, placement: Placement, now: Long) {
    val record = AtJson.decodeFromJsonElement(GoalRecord.serializer(), json)
    requireBounded(record)
    // A mark of a subject from a newer client is kept, like a kind from one, and listed with no progress.
    val newerMark = record.kind == GoalKind.MARK && record.mark?.subject?.let { it !in MarkSubject.all } == true
    when {
        record.kind == GoalKind.CLUB -> requireNotNull(record.clubGoal) { "club goal missing its club goal" }
        record.kind in GoalKind.all && !newerMark -> require(record.known) { "goal missing what its kind needs" }
    }
    place(Nsid.GOAL_GOAL, uri, cid, json, placement, placement.visibility, now) {
        Goals.upsert {
            it[Goals.uri] = uri.value
            it[Goals.cid] = cid
            it.placeTierRow(Goals, author, placement)
            it[kind] = record.kind
            it[firstDay] = record.firstDay.toString()
            it[endedAt] = record.endedAt?.toEpochMilliseconds()
            it[createdAt] = record.createdAt.toEpochMilliseconds()
            it[clubGoalUri] = record.clubGoal?.value
            it[Goals.record] = AtJson.encodeToString(JsonObject.serializer(), json)
            it[indexedAt] = now
        }
    }
}

private fun requireBounded(record: GoalRecord) {
    requireSizes(record)
    requireValues(record)
}

/** Every text and list within the lexicon's bounds. */
private fun requireSizes(record: GoalRecord) {
    require(record.kind.isNotBlank() && record.kind.length <= GoalRecord.MAX_KIND_LENGTH) { "goal kind" }
    require((record.name?.length ?: 0) <= GoalRecord.MAX_NAME_LENGTH) { "goal name" }
    require((record.sports?.size ?: 0) <= GoalRecord.MAX_SPORTS && record.sports.orEmpty().all { it.length <= MAX_GOAL_SPORT_LENGTH }) {
        "goal sports"
    }
    require((record.targets?.size ?: 0) <= GoalRecord.MAX_TARGETS) { "goal targets" }
    require((record.pauses?.size ?: 0) <= GoalRecord.MAX_PAUSES) { "goal pauses" }
    require((record.skips?.size ?: 0) <= GoalRecord.MAX_SKIPS) { "goal skips" }
}

/** Every target positive and every date a date. */
private fun requireValues(record: GoalRecord) {
    require(record.targets.orEmpty().all { it.value > 0 && goalDate(it.from) != null }) { "goal target" }
    require(record.pauses.orEmpty().all { goalDate(it.from) != null && (it.until == null || goalDate(it.until) != null) }) { "goal pause" }
    require(record.skips.orEmpty().all { goalDate(it) != null }) { "goal skip" }
    require(listOfNotNull(record.start, record.end).all { goalDate(it) != null }) { "goal dates" }
    record.event?.let { event ->
        require(goalDate(event.date) != null && (event.distance ?: 1) > 0 && (event.time ?: 1) > 0) { "goal event" }
    }
    record.mark?.let(::requireMark)
}

/** A mark's subject named, its segment a segment's record and its distance positive (goals/goal-marks). */
private fun requireMark(mark: GoalMark) {
    require(mark.subject.isNotBlank() && mark.subject.length <= GoalMark.MAX_SUBJECT_LENGTH) { "goal mark subject" }
    require(mark.segment?.uri?.let { it.collection == Nsid.FEED_SEGMENT && it.rkey != null } ?: true) { "goal mark segment" }
    require((mark.distance ?: 1) > 0) { "goal mark distance" }
}

/** Deletes the held copy of the goal at [uri]. */
internal fun JdbcTransaction.deleteHeldGoal(uri: AtUri) {
    Goals.deleteWhere { Goals.uri eq uri.value }
}

/** The athlete's note on the pause of their goal with the same rkey, from `self` only ([Indexer.spaceCollections]). */
internal fun JdbcTransaction.upsertPauseNote(author: Did, uri: AtUri, json: JsonObject, placement: Placement, now: Long) {
    val record = AtJson.decodeFromJsonElement(PauseNoteRecord.serializer(), json)
    val rkey = requireNotNull(uri.rkey) { "pause note rkey" }
    requireNotNull(goalDate(record.from)) { "pause note date" }
    GoalPauseNotes.upsert {
        it[GoalPauseNotes.uri] = uri.value
        it[origin] = placement.origin
        it[authorDid] = author.value
        it[goalUri] = AtUri.of(author, Nsid.GOAL_GOAL, rkey).value
        it[note] = record.note.take(PauseNoteRecord.MAX_NOTE_LENGTH)
        it[fromDay] = record.from
        it[indexedAt] = now
    }
}

private const val MAX_GOAL_SPORT_LENGTH = 16
