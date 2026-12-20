package io.github.solcott.activitytracker.data.goals

import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.StringKey
import io.github.solcott.activitytracker.data.activity.OutboxOperation
import io.github.solcott.activitytracker.data.activity.OutboxPayloads
import io.github.solcott.activitytracker.data.activity.RejectedChange
import io.github.solcott.activitytracker.data.activity.deleteOwn
import io.github.solcott.activitytracker.data.activity.placeOf
import io.github.solcott.activitytracker.data.activity.readOwn
import io.github.solcott.activitytracker.data.activity.writeOwn
import io.github.solcott.activitytracker.data.db.AppDatabase
import io.github.solcott.activitytracker.data.db.OutboxEntity
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.GoalRecord
import io.github.solcott.activitytracker.lexicon.app.PauseNoteRecord
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.goalDate
import io.github.solcott.activitytracker.lexicon.app.pausing
import io.github.solcott.activitytracker.lexicon.app.resuming
import io.github.solcott.activitytracker.lexicon.app.skipping
import io.github.solcott.activitytracker.lexicon.app.unskipping
import io.github.solcott.activitytracker.lexicon.decodeOrNull
import io.github.solcott.activitytracker.lexicon.encodeToJsonObject
import io.github.solcott.activitytracker.lexicon.keepingUnknown
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/**
 * What the athlete did to a goal (goals/goal-records, goals/goal-pauses). Each but [Put] is applied again to the goal as stored when it's
 * sent, so a skip or pause made on another device meanwhile stays.
 */
@Serializable
sealed interface GoalChange {
    /** The goal as the athlete saved it: a new goal, or an edit of its name, sports, targets or dates. */
    @Serializable @SerialName("put") data class Put(val record: JsonObject) : GoalChange

    /** The period starting on [period] skipped, or the skip undone. */
    @Serializable @SerialName("skip") data class Skip(val period: String, val undo: Boolean = false) : GoalChange

    /** Paused from [from] until [until] (none: until resumed), with the athlete's private [note]. */
    @Serializable @SerialName("pause") data class Pause(val from: String, val until: String? = null, val note: String? = null) : GoalChange

    /** Counting again from [on]; the pause's note goes. */
    @Serializable @SerialName("resume") data class Resume(val on: String) : GoalChange

    /** Say when it's met turned [on] or off (goals/goal-met-marks). */
    @Serializable @SerialName("sayWhenMet") data class SayWhenMet(val on: Boolean) : GoalChange

    /** Ended at [at]: it stops counting new periods and keeps its history. */
    @Serializable @SerialName("end") data class End(val at: Instant) : GoalChange

    /** Deleted from every place, with its pause note. */
    @Serializable @SerialName("delete") data object Delete : GoalChange

    /** Only moved to the payload's place. */
    @Serializable @SerialName("move") data object Move : GoalChange
}

/**
 * A queued change to the goal [rkey]: [change] applied to it, stored at [to] and removed from every other place in [from] (data/outbox). A
 * [GoalChange.Delete] removes it from every place in [from].
 */
@Serializable data class GoalSavePayload(val rkey: String, val to: String, val change: GoalChange, val from: List<String> = emptyList())

/** [record] with [change] applied, or null when the change deletes it. */
fun GoalChange.applyTo(record: GoalRecord): GoalRecord? =
    when (this) {
        is GoalChange.Put -> AtJson.decodeOrNull(GoalRecord.serializer(), this.record) ?: record
        is GoalChange.Skip -> goalDate(period)?.let { if (undo) record.unskipping(it) else record.skipping(it) } ?: record
        is GoalChange.Pause -> goalDate(from)?.let { record.pausing(it, goalDate(until)) } ?: record
        is GoalChange.Resume -> goalDate(on)?.let { record.resuming(it) } ?: record
        is GoalChange.SayWhenMet -> record.copy(sayWhenMet = on.takeIf { it })
        is GoalChange.End -> record.copy(endedAt = record.endedAt ?: at)
        GoalChange.Delete -> null
        GoalChange.Move -> record
    }

/**
 * The athlete's goal changes, through the outbox (data/outbox): [queue] queues one and [pending] lays it over the goals until it's sent.
 * The outbox applies it ([apply]) on every attempt: it reads the goal from the narrowest place holding it, applies the change, writes the
 * new place first and then deletes it from the others, so an attempt that stops between them leaves it in both, at the narrower, and the
 * next attempt finishes it. A pause's note is written to `self` under the goal's rkey, and deleted with the pause or the goal.
 */
@SingleIn(SessionScope::class)
@ContributesIntoMap(SessionScope::class)
@StringKey(GoalSaves.KIND)
@Inject
class GoalSaves(db: AppDatabase, private val clients: SessionClients, private val clock: Clock) : OutboxOperation {
    override val kind = KIND
    override val changeKind = RejectedChange.Kind.Goal

    private val payloads = OutboxPayloads(db, clients.did.value, clock, KIND, GoalSavePayload.serializer())

    /** The goal changes still queued, oldest first. */
    val pending: Flow<List<GoalSavePayload>> = payloads.pending

    /** Whether a change [where] picks (any, by default) is still queued. */
    fun waiting(where: (GoalSavePayload) -> Boolean = { true }): Flow<Boolean> = payloads.waiting(where)

    /** [base] with every change still queued laid over it by [apply], oldest first. */
    suspend fun <B> overlay(base: B, apply: (B, GoalSavePayload) -> B): B = payloads.overlay(base, apply)

    internal suspend fun queue(payload: GoalSavePayload, label: String?) = payloads.queue(Nsid.GOAL_GOAL, payload.rkey, payload, label)

    @Suppress("ReturnCount") // A delete, and a goal gone since, finish early.
    override suspend fun apply(row: OutboxEntity) {
        val payload = payloads.of(row)
        val places = (payload.from + payload.to).distinct()
        val change = payload.change
        if (change == GoalChange.Delete) {
            for (place in places) clients.deleteOwn(Nsid.GOAL_GOAL, payload.rkey, clients.placeOf(place))
            deleteNote(payload.rkey)
            return
        }
        val record =
            if (change is GoalChange.Put) {
                val put = AtJson.decodeOrNull(GoalRecord.serializer(), change.record) ?: return
                // An edit built from the form keeps the fields another version or app wrote to the stored goal (data/outbox).
                AtJson.keepingUnknown(GoalRecord.serializer(), put, storedRecord(payload.rkey, places))
            } else {
                // A change to a goal deleted meanwhile (here or on another device) has nothing left to change.
                storedRecord(payload.rkey, places)?.let(change::applyTo) ?: return
            }
        clients.writeOwn(Nsid.GOAL_GOAL, payload.rkey, encode(record), clients.placeOf(payload.to))
        for (place in places - payload.to) clients.deleteOwn(Nsid.GOAL_GOAL, payload.rkey, clients.placeOf(place))
        writeNote(payload.rkey, change)
    }

    /** The goal as stored at the narrowest of [places] holding it. */
    private suspend fun storedRecord(rkey: String, places: List<String>): GoalRecord? =
        Visibility.all
            .reversed()
            .filter { it in places }
            .firstNotNullOfOrNull { place ->
                clients.readOwn(Nsid.GOAL_GOAL, rkey, clients.placeOf(place))?.let { AtJson.decodeOrNull(GoalRecord.serializer(), it) }
            }

    private suspend fun writeNote(rkey: String, change: GoalChange) {
        val self = clients.placeOf(Visibility.SELF)
        when (change) {
            is GoalChange.Pause -> {
                val note = change.note?.trim()?.take(PauseNoteRecord.MAX_NOTE_LENGTH)
                if (note.isNullOrEmpty()) {
                    deleteNote(rkey)
                } else {
                    val record = PauseNoteRecord(note = note, from = change.from, createdAt = clock.now())
                    clients.writeOwn(Nsid.GOAL_PAUSE_NOTE, rkey, AtJson.encodeToJsonObject(PauseNoteRecord.serializer(), record), self)
                }
            }
            is GoalChange.Resume -> deleteNote(rkey)
            else -> Unit
        }
    }

    /** Deletes the goal's pause note, when this session may write notes at all: one that can't never wrote one. */
    private suspend fun deleteNote(rkey: String) {
        if (clients.canWriteToSpaces(Nsid.GOAL_PAUSE_NOTE)) clients.deleteOwn(Nsid.GOAL_PAUSE_NOTE, rkey, clients.placeOf(Visibility.SELF))
    }

    private fun encode(record: GoalRecord): JsonObject = AtJson.encodeToJsonObject(GoalRecord.serializer(), record)

    companion object {
        const val KIND = "saveGoal"
    }
}
