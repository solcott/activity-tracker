package io.github.solcott.activitytracker.appview.api

import io.github.solcott.activitytracker.appview.db.ClubEvents
import io.github.solcott.activitytracker.appview.db.ClubMembers
import io.github.solcott.activitytracker.appview.db.ClubRsvps
import io.github.solcott.activitytracker.appview.db.Clubs
import io.github.solcott.activitytracker.appview.db.InboxEventUpdates
import io.github.solcott.activitytracker.appview.db.answersEvent
import io.github.solcott.activitytracker.appview.index.UTC
import io.github.solcott.activitytracker.appview.segments.EventLinker
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.ClubAccess
import io.github.solcott.activitytracker.lexicon.app.ClubEventChange
import io.github.solcott.activitytracker.lexicon.app.ClubEventUpdate
import io.github.solcott.activitytracker.lexicon.app.NotificationClubs
import kotlin.time.Instant
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greater
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.isNotNull
import org.jetbrains.exposed.v1.core.stringParam
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.select

/**
 * One listed change: that of its [event], held by [club], the soonest of the [dates] of a series that changed alike, placed at the latest
 * of them.
 */
internal class ToldChange(val event: ResultRow, val club: ResultRow, val sortAt: Long, val dates: Int)

/**
 * What [viewer]'s clubs tell them (clubs/club-updates), which the Inbox's list and its count both read. An event's change is listed while
 * they are a confirmed member who answers Going or Maybe, may open the event as its page decides it ([eventAudience], the club's labels),
 * it isn't over at [now], and the change still holds. An approved request is a membership the club wrote that they haven't confirmed, in a
 * club they may open.
 */
internal class InboxClubUpdates(
    private val transaction: JdbcTransaction,
    private val viewer: Did,
    private val clubViews: ClubViews,
    private val images: ClubImageUrls,
    private val now: Long,
) {
    /** The newest [MOST_LISTED] changes, one for each event, or for each series and kind of change. */
    val updates: List<ToldChange> by lazy {
        val rows = changes()
        val clubs = clubsOf(rows)
        rows
            .filter { it[ClubEvents.clubDid] in clubs }
            .let(::stillPlaced)
            .groupBy(::itemOf)
            .values
            .map { dates ->
                val soonest = dates.minWith(compareBy({ it[ClubEvents.startsAt] }, { it[ClubEvents.rkey] }))
                ToldChange(soonest, clubs.getValue(soonest[ClubEvents.clubDid]), dates.maxOf { it[InboxEventUpdates.sortAt] }, dates.size)
            }
            .sortedWith(compareByDescending<ToldChange> { it.sortAt }.thenByDescending { it.event[ClubEvents.uri] })
            .take(MOST_LISTED)
    }

    /** The clubs that wait for them to open one, by when the club last wrote it, newest first. */
    val approved: List<ResultRow> by lazy {
        val waiting =
            ClubMembers.select(ClubMembers.clubDid, ClubMembers.updatedAt)
                .where { writtenIn(viewer) and (ClubMembers.confirmed eq false) }
                .associate { it[ClubMembers.clubDid] to it[ClubMembers.updatedAt] }
        if (waiting.isEmpty()) emptyList()
        else
            transaction
                .openClubRows(waiting.keys, viewer, among = Op.TRUE)
                .sortedWith(compareByDescending<ResultRow> { waiting[it[Clubs.did]] }.thenBy { it[Clubs.did] })
                .take(MOST_LISTED)
    }

    /** Both as they are served, a change being new when it is later than [seen]; null when there is neither. */
    fun served(seen: Long): NotificationClubs? {
        if (updates.isEmpty() && approved.isEmpty()) return null
        // The clubs as [updates] read them: another read may find one gone.
        val names = transaction.clubNamesShown(updates.map { it.club }.distinctBy { it[Clubs.did] }.map { clubIdentityOf(it) })
        return NotificationClubs(
            updates = updates.map { viewOf(it, names, seen) },
            approved = approved.map { club -> with(clubViews) { transaction.basic(club, viewer) } },
        )
    }

    private fun viewOf(told: ToldChange, names: Map<String, String>, seen: Long): ClubEventUpdate {
        val event = told.event
        val club = told.club
        return ClubEventUpdate(
            change = event[InboxEventUpdates.change],
            uri = AtUri(event[ClubEvents.uri]),
            club = Did(club[Clubs.did]),
            clubName = names.getValue(club[Clubs.did]),
            name = event[ClubEvents.name].orEmpty(),
            startsAt = Instant.fromEpochMilliseconds(checkNotNull(event[ClubEvents.startsAt])),
            endsAt = Instant.fromEpochMilliseconds(checkNotNull(event[ClubEvents.endsAt])),
            timeZone = event[ClubEvents.timeZone] ?: UTC,
            at = Instant.fromEpochMilliseconds(told.sortAt),
            clubAvatar = images.clubImageOf(club, club[Clubs.avatarCid]),
            moreDates = (told.dates - 1).takeIf { it > 0 },
            isNew = true.takeIf { told.sortAt > seen },
        )
    }

    /** The viewer's rows whose change still holds, but for whether they still have a place ([stillPlaced]). */
    private fun changes(): List<ResultRow> =
        InboxEventUpdates.join(ClubEvents, JoinType.INNER) {
                (ClubEvents.clubDid eq InboxEventUpdates.clubDid) and (ClubEvents.rkey eq InboxEventUpdates.eventRkey)
            }
            .join(ClubRsvps, JoinType.INNER) {
                answersEvent() and (ClubRsvps.authorDid eq InboxEventUpdates.did)
            }
            .select(SHOWN)
            .where {
                (InboxEventUpdates.did eq viewer.value) and
                    ClubEvents.cid.isNotNull() and
                    (ClubEvents.endsAt greater now) and
                    (ClubRsvps.status inList EventLinker.ATTENDING) and
                    confirmedMemberOf(InboxEventUpdates.clubDid, stringParam(viewer.value)) and
                    eventNotTakenDown()
            }
            .filter { (it[InboxEventUpdates.change] == ClubEventChange.CANCELLED) == it.eventCancelled() }

    /** The clubs of event [rows] whose events the viewer may open: the AppView reads each in full, and none is hidden from them. */
    private fun clubsOf(rows: List<ResultRow>): Map<String, ResultRow> {
        val clubs = rows.map { it[ClubEvents.clubDid] }.distinct()
        return if (clubs.isEmpty()) emptyMap()
        else transaction.openClubRows(clubs, viewer, among = Clubs.access eq ClubAccess.FULL).associateBy { it[Clubs.did] }
    }

    /** [rows] less those saying the viewer is off a waitlist at which they have no place now, worked out as the event's page does. */
    private fun stillPlaced(rows: List<ResultRow>): List<ResultRow> {
        val offered = rows.filter { it[InboxEventUpdates.change] == ClubEventChange.OFF_WAITLIST }
        if (offered.isEmpty()) return rows
        val placed =
            offered
                .groupBy { it[ClubEvents.clubDid] }
                .flatMap { (club, events) ->
                    val answers = answersOf(club, events.map { it[ClubEvents.rkey] })
                    events.filter { event ->
                        val going = goingAndWaiting(answers[event[ClubEvents.rkey]].orEmpty(), event[ClubEvents.cap]).going
                        going.any { it.author == viewer.value }
                    }
                }
                .toSet()
        return rows.filter { it !in offered || it in placed }
    }

    /** What makes [row] one item with others: its series, club and change, and else the event itself. */
    private fun itemOf(row: ResultRow): List<String> {
        val change = row[InboxEventUpdates.change]
        val series = row[ClubEvents.seriesId]?.takeIf { change != ClubEventChange.OFF_WAITLIST }
        return if (series != null) listOf(row[ClubEvents.clubDid], series, change) else listOf(row[ClubEvents.uri])
    }

    private companion object {
        /** The most of either the lexicon allows. */
        const val MOST_LISTED = 50

        val SHOWN =
            listOf(
                InboxEventUpdates.change,
                InboxEventUpdates.sortAt,
                ClubEvents.clubDid,
                ClubEvents.rkey,
                ClubEvents.uri,
                ClubEvents.name,
                ClubEvents.startsAt,
                ClubEvents.endsAt,
                ClubEvents.status,
                ClubEvents.timeZone,
                ClubEvents.seriesId,
                ClubEvents.cap,
            )
    }
}
