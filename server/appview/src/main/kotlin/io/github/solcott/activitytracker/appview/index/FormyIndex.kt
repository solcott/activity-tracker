@file:Suppress("TooManyFunctions") // Indexing, backfill bookkeeping and pairing of shared activities, in one place.

package io.github.solcott.activitytracker.appview.index

import io.github.solcott.activitytracker.appview.api.isMember
import io.github.solcott.activitytracker.appview.api.notRecording
import io.github.solcott.activitytracker.appview.api.standsAlone
import io.github.solcott.activitytracker.appview.db.Activities
import io.github.solcott.activitytracker.appview.db.ActivityMoves
import io.github.solcott.activitytracker.appview.db.Actors
import io.github.solcott.activitytracker.appview.db.FormyActivities
import io.github.solcott.activitytracker.appview.db.FormyCoreDeletes
import io.github.solcott.activitytracker.appview.segments.exactRecord
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.formy.FormyActivityRecord
import io.github.solcott.activitytracker.lexicon.formy.FormyMatch
import io.github.solcott.activitytracker.lexicon.formy.FormyRecords
import io.github.solcott.activitytracker.lexicon.formy.FormySports
import io.github.solcott.activitytracker.lexicon.formy.FormyValues
import io.github.solcott.activitytracker.lexicon.formy.FormyWorkout
import io.github.solcott.activitytracker.lexicon.formy.isDayPrecision
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlinx.serialization.json.JsonObject
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.between
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inSubQuery
import org.jetbrains.exposed.v1.core.isNull
import org.jetbrains.exposed.v1.core.less
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update
import org.jetbrains.exposed.v1.jdbc.upsert

// Shared activities (feed/formy-activities): other apps' `space.for-my.activity` records in the repos of athletes with a profile here,
// indexed from the repo only, held to their lexicon, and paired with the athlete's own activities by for-my.space's same-workout rules.

/**
 * A `space.for-my.activity` from [author]'s repo. Kept only while [author] has a profile; a record that doesn't decode or lacks what it
 * requires is dropped (and an earlier version of it with it), and each other field that breaks the lexicon is dropped alone
 * ([FormyRecords.sanitize]).
 */
internal fun JdbcTransaction.upsertFormyActivity(json: JsonObject, author: Did, uri: AtUri, cid: String, now: Long) {
    // Not through indexOrSkip: a record that no longer decodes takes its earlier version with it.
    val record =
        try {
            FormyRecords.sanitize(AtJson.decodeFromJsonElement(FormyActivityRecord.serializer(), json))
        } catch (@Suppress("SwallowedException") e: IllegalArgumentException) {
            // SerializationException is one: another app's record that doesn't decode is dropped like one that breaks the lexicon.
            null
        }
    val rkey = uri.rkey
    if (record == null || rkey == null || !hasProfile(author)) {
        deleteFormyActivity(uri)
        return
    }
    val previous = FormyActivities.select(FormyActivities.startedAt).where { FormyActivities.uri eq uri.value }.firstOrNull()
    val startedAt = record.startedAt.toEpochMilliseconds()
    val position = FeedPosition.of(record.createdAt.toEpochMilliseconds(), startedAt, record.elapsedTime ?: record.movingTime ?: 0L, now)
    val kind = FormySports.toOurs(record)
    FormyActivities.upsert {
        it[FormyActivities.uri] = uri.value
        it[authorDid] = author.value
        it[FormyActivities.rkey] = rkey
        it[activityUri] = AtUri.of(author, Nsid.FEED_ACTIVITY, rkey).value
        it[FormyActivities.cid] = cid
        it[FormyActivities.record] = AtJson.encodeToString(FormyActivityRecord.serializer(), record)
        it[sport] = kind.sport
        it[subSport] = kind.subSport
        it[FormyActivities.startedAt] = startedAt
        it[dayPrecision] = record.isDayPrecision
        it[postedAt] = position.postedAt
        it[endedAt] = position.endedAt
        it[sortAt] = position.sortAt
        it[clientId] = record.createdWith?.clientId
        it[indexedAt] = now
    }
    // Written again: whatever deleted it, there's nothing for the athlete's client to follow (feed/formy-adoption).
    FormyCoreDeletes.deleteWhere { (FormyCoreDeletes.authorDid eq author.value) and (FormyCoreDeletes.rkey eq rkey) }
    previous?.let { pairFormyNear(author, it[FormyActivities.startedAt]) }
    pairFormyNear(author, startedAt)
}

/**
 * A real delete of a shared record, from Jetstream or a reindex, never a record that stopped decoding or a profile that went: when it was
 * seen, and which clients are another app's (`AppViewConfig.isForeignClient`). Only such a delete leaves a tombstone ([FormyCoreDeletes]).
 */
internal class FormyDelete(val now: Long, val isForeignClient: (String?) -> Boolean)

/**
 * A deleted shared record, and the pairs around it recomputed. With [followed], a real delete of another app's record at an rkey holding
 * one of the athlete's activities leaves a tombstone, which `feed.getSharedCoreDeletes` lists for their client to confirm and follow
 * (feed/formy-adoption).
 */
internal fun JdbcTransaction.deleteFormyActivity(uri: AtUri, followed: FormyDelete? = null) {
    val row =
        FormyActivities.select(
                FormyActivities.authorDid,
                FormyActivities.startedAt,
                FormyActivities.rkey,
                FormyActivities.activityUri,
                FormyActivities.clientId,
            )
            .where { FormyActivities.uri eq uri.value }
            .firstOrNull() ?: return
    FormyActivities.deleteWhere { FormyActivities.uri eq uri.value }
    val author = Did(row[FormyActivities.authorDid])
    if (followed != null && followed.isForeignClient(row[FormyActivities.clientId]) && activityIndexed(row[FormyActivities.activityUri])) {
        keepCoreDelete(author, row[FormyActivities.rkey], followed.now)
    }
    pairFormyNear(author, row[FormyActivities.startedAt])
}

/** Whether [author]'s `actor.profile` is indexed. */
internal fun JdbcTransaction.hasProfile(author: Did): Boolean =
    Actors.select(Actors.hasProfile).where { Actors.did eq author.value }.firstOrNull()?.get(Actors.hasProfile) == true

/**
 * [author]'s profile was deleted: their shared activities go with it. `writeProfile` clears `has_profile` and the backfill columns in the
 * same transaction, so they're due to be read again should it come back; a profile's first appearance leaves them due, which
 * `RepoReindexer` queues ([formyBackfillsDue]).
 */
internal fun JdbcTransaction.profileDeleted(author: Did) {
    FormyActivities.deleteWhere { authorDid eq author.value }
}

/**
 * Up to [limit] athletes with a profile whose shared activities haven't been read from their repo, oldest first: never queued, or due again
 * ([Actors.formyBackfillRetryAt] before [now]) after runs that didn't succeed ([formyBackfilled]).
 */
internal fun JdbcTransaction.formyBackfillsDue(limit: Int, now: Long): List<Did> =
    Actors.select(Actors.did)
        .where {
            (Actors.hasProfile eq true) and
                Actors.formyBackfilledAt.isNull() and
                (Actors.formyBackfillRetryAt.isNull() or (Actors.formyBackfillRetryAt less now)) and
                Actors.status.isNull()
        }
        .orderBy(Actors.indexedAt)
        .limit(limit)
        .map { Did(it[Actors.did]) }

/**
 * Marks [author]'s shared activities as read from their repo by a run that succeeded, so they aren't queued again, and forgets the failed
 * attempts before it; only while they have a profile, since a profile that appears later must be backfilled afresh.
 */
internal fun JdbcTransaction.formyBackfilled(author: Did, now: Long) {
    Actors.update({ (Actors.did eq author.value) and (Actors.hasProfile eq true) }) {
        it[formyBackfilledAt] = now
        it[formyBackfillAttempts] = 0
        it[formyBackfillRetryAt] = null
    }
}

/**
 * Marks [author]'s shared activities as queued to be read at [now], one more attempt since the profile appeared, due again after the
 * [pauseAfter] that attempt's number unless its run succeeds ([formyBackfilled]).
 */
internal fun JdbcTransaction.formyBackfillQueued(author: Did, now: Long, pauseAfter: (attempt: Int) -> Duration) {
    val before = Actors.select(Actors.formyBackfillAttempts).where { Actors.did eq author.value }.firstOrNull()
    val attempt = (before?.get(Actors.formyBackfillAttempts) ?: 0) + 1
    Actors.update({ Actors.did eq author.value }) {
        it[formyBackfillQueuedAt] = now
        it[formyBackfillAttempts] = attempt
        it[formyBackfillRetryAt] = now + pauseAfter(attempt).inWholeMilliseconds
    }
}

/**
 * Runs [change], a write or delete of a [collection] record at [uri] by [author], then pairs the shared records near the start of the
 * activity it belongs to, before and after ([ownActivityChanged]), when it's an activity or its details, whose move is written first
 * ([refreshMove]).
 */
internal fun JdbcTransaction.pairingOwnActivity(collection: String, author: Did, uri: AtUri, change: () -> Unit) {
    val activity = uri.rkey?.takeIf { collection in FORMY_PAIRED }?.let { AtUri.of(author, Nsid.FEED_ACTIVITY, it).value }
    val before = activity?.let { ownActivityStarts(it) }.orEmpty()
    change()
    if (activity != null) {
        refreshMove(activity)
        ownActivityChanged(author, before + ownActivityStarts(activity))
    }
}

/** After one of [author]'s activities changed: the shared records near each of [startedAt] (its starts before and after) pair again. */
internal fun JdbcTransaction.ownActivityChanged(author: Did, startedAt: List<Long>) {
    if (FormyActivities.select(FormyActivities.uri).where { FormyActivities.authorDid eq author.value }.limit(1).empty()) return
    startedAt.distinct().forEach { pairFormyNear(author, it) }
}

/** The indexed start of [activity], and when it was recorded if it was moved (feed/time-correction); none when it isn't indexed. */
internal fun JdbcTransaction.ownActivityStarts(activity: String): List<Long> =
    Activities.select(Activities.startedAt).where { Activities.uri eq activity }.map { it[Activities.startedAt] } +
        ActivityMoves.select(ActivityMoves.recordedAt)
            .where { ActivityMoves.activityUri eq activity }
            .mapNotNull {
                it[ActivityMoves.recordedAt]
            }

/**
 * Pairs [author]'s shared records near [at] with their own activities ([FormyMatch.pairs]). A time match counts only when unique both ways,
 * so a change at [at] can change the pair of any record competing with one there for an activity: every record within [RECORD_WINDOW_MS]
 * plus [COMPETITOR_MARGIN_MS] of [at] is written, each compared against every record that could compete with it (a margin further again),
 * and against every activity that could match one of those, so a match found unique here is unique. Our activities are those feeds show
 * ([notRecording], not [isMember]): a recording of an indexed activity at its visibility and a validly claimed member of a combined
 * activity repeat a workout their primary or combined activity already stands for, and would make every match ambiguous, while an orphaned
 * recording or an invalid claim stands on its own. Our side is compared at full precision, as for-my.space's rules say: its exact start and
 * elapsed time from every tier ([exactRecord]), which nothing here serves. One whose start was corrected (feed/time-correction) is compared
 * at both its starts, so another app's copy that kept the recorded time stays hidden.
 */
internal fun JdbcTransaction.pairFormyNear(author: Did, at: Long) {
    val compared =
        FormyActivities.select(
                FormyActivities.uri,
                FormyActivities.rkey,
                FormyActivities.record,
                FormyActivities.pairedWith,
                FormyActivities.startedAt,
            )
            .where {
                val reach = RECORD_WINDOW_MS + 2 * COMPETITOR_MARGIN_MS
                (FormyActivities.authorDid eq author.value) and (FormyActivities.startedAt.between(at - reach, at + reach))
            }
            .toList()
    val written = RECORD_WINDOW_MS + COMPETITOR_MARGIN_MS
    val records = compared.filter { it[FormyActivities.startedAt] in (at - written)..(at + written) }
    if (records.isEmpty()) return
    val reach = (at - WORKOUT_REACH_MS)..(at + WORKOUT_REACH_MS)
    val recordedThen =
        ActivityMoves.select(ActivityMoves.activityUri).where {
            (ActivityMoves.authorDid eq author.value) and ActivityMoves.recordedAt.between(reach.first, reach.last)
        }
    val workouts =
        Activities.selectAll()
            .where {
                (Activities.authorDid eq author.value) and
                    (Activities.startedAt.between(reach.first, reach.last) or (Activities.uri inSubQuery recordedThen)) and
                    standsAlone()
            }
            .flatMap { row ->
                val rkey = AtUri(row[Activities.uri]).rkey ?: return@flatMap emptyList()
                val record = exactRecord(row)
                listOfNotNull(record, record.asRecorded()).map { FormyWorkout(rkey, formyFormOf(it)) to row[Activities.uri] }
            }
    val activityByRkey = workouts.associate { (w, uri) -> w.rkey to uri }
    val pairs =
        FormyMatch.pairs(
            compared.map {
                FormyWorkout(
                    it[FormyActivities.rkey],
                    AtJson.decodeFromString(FormyActivityRecord.serializer(), it[FormyActivities.record]),
                )
            },
            workouts.map { it.first },
        )
    for (row in records) {
        // A record at one of our rkeys is hidden by that alone (activity_uri), so the pair it would get here changes nothing.
        val paired = pairs[row[FormyActivities.rkey]]?.let(activityByRkey::get)
        if (paired != row[FormyActivities.pairedWith]) {
            FormyActivities.update({ FormyActivities.uri eq row[FormyActivities.uri] }) { it[pairedWith] = paired }
        }
    }
}

/**
 * Our [record] as a `space.for-my.activity`, as far as the same-workout rules read one: sport, start, offset, times and distance. The write
 * side (formy-write) builds the whole record from the public layout instead.
 */
internal fun formyFormOf(record: ActivityRecord): FormyActivityRecord =
    FormyActivityRecord(
        sport = FormySports.toFormy(ActivityType(record.sport, record.subSport)).sport,
        startedAt = record.startedAt,
        createdAt = record.createdAt,
        utcOffsetMinutes = record.utcOffset?.toLong(),
        elapsedTime = record.elapsedTime.takeIf { it > 0 },
        movingTime = record.movingTime,
        distance = record.distance?.let { FormyValues.decimalString(it.toDouble()) },
    )

/** This record at the start and offset it was recorded at, when either was corrected; null otherwise. */
private fun ActivityRecord.asRecorded(): ActivityRecord? = recordedStart?.let { start ->
    start.at?.let { copy(startedAt = it, utcOffset = start.utcOffset) }
}

/** The collections whose writes move one of our activities' start, so the shared records near it pair again. */
private val FORMY_PAIRED = setOf(Nsid.FEED_ACTIVITY, Nsid.FEED_ACTIVITY_DETAILS)

/** Shared records this near a change are paired again. */
private val RECORD_WINDOW_MS = 2.days.inWholeMilliseconds

/** Activities this near a record are compared: a record's match starts on its local day, within a day of its UTC start. */
private val WORKOUT_WINDOW_MS = 4.days.inWholeMilliseconds

/** How far apart two records matching the same activity by time can start: each within a day of it, and a day of slack. */
private val COMPETITOR_MARGIN_MS = 2.days.inWholeMilliseconds

/** The activities compared: every one that could match a record compared, competitors included. */
private val WORKOUT_REACH_MS = WORKOUT_WINDOW_MS + 2 * COMPETITOR_MARGIN_MS
