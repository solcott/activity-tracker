package io.github.solcott.activitytracker.appview.index

import io.github.solcott.activitytracker.appview.api.answersOf
import io.github.solcott.activitytracker.appview.api.eventCancelled
import io.github.solcott.activitytracker.appview.api.goingAndWaiting
import io.github.solcott.activitytracker.appview.db.ClubEvents
import io.github.solcott.activitytracker.appview.db.ClubRsvps
import io.github.solcott.activitytracker.appview.db.IN_LIST_CHUNK
import io.github.solcott.activitytracker.appview.db.InboxEventUpdates
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.segments.EventLinker
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.ClubEventChange
import io.github.solcott.activitytracker.lexicon.community.CalendarRsvpStatus
import kotlin.time.Clock
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greater
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.isNotNull
import org.jetbrains.exposed.v1.core.isNull
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.batchInsert
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.update

// What a club's members are told of the events they plan to go to (clubs/club-updates), written as the change is indexed. Who may still
// know of one, and whether it still holds, is decided on every read (api/InboxClubUpdates.kt).

/** What is compared of an event before and after a write. */
private val COMPARED = listOf(ClubEvents.cid, ClubEvents.status, ClubEvents.startsAt, ClubEvents.endsAt, ClubEvents.cap)

/**
 * The event as it is held, locked until the transaction ends; null when there is none. Whatever changes an answer takes it before the
 * answer, so two changes to one event's waitlist follow each other, and neither misses a place the other opened.
 */
internal fun JdbcTransaction.lockEvent(club: String, rkey: String): ResultRow? =
    ClubEvents.select(COMPARED).where { eventRow(Did(club), rkey) }.forUpdate().singleOrNull()

/** Whether the event is indexed and ends after [now]. */
private fun ResultRow.ahead(now: Long) = this[ClubEvents.cid] != null && (this[ClubEvents.endsAt] ?: 0) > now

/**
 * Tells each member going, or maybe going, to [club]'s event [rkey] that it was cancelled or its time changed, against what it was
 * [before]; the waitlist too. Nobody is told of an event that wasn't held, of one that was over or is now, or of any other edit. It goes by
 * the times and not by the status `rescheduled`, which a second move leaves as it was.
 */
internal fun JdbcTransaction.tellOfEventChange(club: Did, rkey: String, before: ResultRow?, now: Long) {
    val after = lockEvent(club.value, rkey)
    if (before?.ahead(now) != true || after?.ahead(now) != true) return
    val moved = before[ClubEvents.startsAt] != after[ClubEvents.startsAt] || before[ClubEvents.endsAt] != after[ClubEvents.endsAt]
    val change =
        when {
            after.eventCancelled() -> ClubEventChange.CANCELLED.takeIf { !before.eventCancelled() }
            else -> ClubEventChange.TIME.takeIf { moved }
        } ?: return
    val attending = answersOf(club.value, listOf(rkey))[rkey].orEmpty().filter { it.status in EventLinker.ATTENDING }
    putEventUpdates(club.value, rkey, attending.map { it.author }, change, now)
}

/** Writes [change] as the last of the event's for [members], in a new place. */
private fun JdbcTransaction.putEventUpdates(club: String, rkey: String, members: List<String>, change: String, now: Long) {
    members.chunked(IN_LIST_CHUNK).forEach { chunk ->
        InboxEventUpdates.deleteWhere { (clubDid eq club) and (eventRkey eq rkey) and (did inList chunk) }
        InboxEventUpdates.batchInsert(chunk, shouldReturnGeneratedValues = false) { member ->
            this[InboxEventUpdates.did] = member
            this[InboxEventUpdates.clubDid] = club
            this[InboxEventUpdates.eventRkey] = rkey
            this[InboxEventUpdates.change] = change
            this[InboxEventUpdates.sortAt] = now
        }
    }
}

/**
 * Works out who waits for a place at [club]'s event [rkey], as its page does, after anything that can change it: an answer, the cap, or who
 * is a member. Unless [tell] is false, whoever waited and now has a place is told, while the event is ahead and not cancelled; a member who
 * stopped waiting by their own answer has no place, so they aren't.
 */
internal fun JdbcTransaction.settleWaitlist(club: String, rkey: String, now: Long, tell: Boolean = true) {
    val event = lockEvent(club, rkey) ?: return
    val answers = (ClubRsvps.clubDid eq club) and (ClubRsvps.eventRkey eq rkey)
    val waited = ClubRsvps.select(ClubRsvps.authorDid).where { answers and (ClubRsvps.waiting eq true) }.map { it[ClubRsvps.authorDid] }
    if (event[ClubEvents.cap] == null && waited.isEmpty()) return
    val (going, waiting) = goingAndWaiting(answersOf(club, listOf(rkey))[rkey].orEmpty(), event[ClubEvents.cap])
    val waits = waiting.map { it.author }
    markWaiting(answers, waited - waits.toSet(), false)
    markWaiting(answers, waits - waited.toSet(), true)
    if (tell && event.ahead(now) && !event.eventCancelled()) {
        val placed = going.map { it.author }.intersect(waited.toSet())
        putEventUpdates(club, rkey, placed.toList(), ClubEventChange.OFF_WAITLIST, now)
    }
}

private fun JdbcTransaction.markWaiting(answers: Op<Boolean>, members: List<String>, waiting: Boolean) =
    members.chunked(IN_LIST_CHUNK).forEach { chunk ->
        ClubRsvps.update({ answers and (ClubRsvps.authorDid inList chunk) }) { it[ClubRsvps.waiting] = waiting }
    }

/** [settleWaitlist] for the events of [club] that [member] is going to, after they joined, left, or were banned or let back in. */
internal fun JdbcTransaction.settleWaitlistsOf(club: Did, member: Did, now: Long) =
    answeredWithCap(member.value, now, ClubEvents.clubDid eq club.value).forEach { settleWaitlist(it.club, it.rkey, now) }

/** An event's place: its [club] and its record key there. */
internal data class EventKey(val club: String, val rkey: String)

private fun ResultRow.eventKey() = EventKey(this[ClubEvents.clubDid], this[ClubEvents.rkey])

/**
 * The events with a cap that [member] is going to and that aren't over, of those [within] picks; always in one order, so two changes that
 * lock several can't wait for each other.
 */
internal fun JdbcTransaction.answeredWithCap(member: String, now: Long, within: Op<Boolean> = Op.TRUE): List<EventKey> =
    ClubRsvps.join(ClubEvents, JoinType.INNER) {
            (ClubEvents.clubDid eq ClubRsvps.clubDid) and (ClubEvents.rkey eq ClubRsvps.eventRkey)
        }
        .select(ClubEvents.clubDid, ClubEvents.rkey)
        .where { (ClubRsvps.authorDid eq member) and (ClubRsvps.status eq CalendarRsvpStatus.GOING) and withCapAhead(now) and within }
        .orderBy(ClubEvents.clubDid to SortOrder.ASC, ClubEvents.rkey to SortOrder.ASC)
        .map { it.eventKey() }

/** Events with a cap that aren't over, one whose record is broken for now among them. */
private fun withCapAhead(now: Long): Op<Boolean> =
    ClubEvents.cap.isNotNull() and (ClubEvents.endsAt.isNull() or (ClubEvents.endsAt greater now))

/**
 * Marks who waits at each event ahead with a cap, telling nobody (clubs/club-updates): for the answers indexed before the AppView kept it,
 * and for a ban that ran out while nothing else changed. Returns how many events it looked at.
 */
suspend fun fillWaitlists(db: Database, clock: Clock = Clock.System): Int {
    val now = clock.now().toEpochMilliseconds()
    val events = db.tx {
        ClubEvents.select(ClubEvents.clubDid, ClubEvents.rkey).where { withCapAhead(now) }.map { it.eventKey() }
    }
    events.forEach { db.tx { settleWaitlist(it.club, it.rkey, now, tell = false) } }
    return events.size
}
