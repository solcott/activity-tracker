@file:Suppress("TooManyFunctions") // Events, details, RSVPs, links, tokens and writer revisions: each written, deleted and listed.

package io.github.solcott.activitytracker.appview.index

import io.github.solcott.activitytracker.appview.db.ClubCalendarTokens
import io.github.solcott.activitytracker.appview.db.ClubEventActivities
import io.github.solcott.activitytracker.appview.db.ClubEventWriters
import io.github.solcott.activitytracker.appview.db.ClubEvents
import io.github.solcott.activitytracker.appview.db.ClubMembers
import io.github.solcott.activitytracker.appview.db.ClubRsvps
import io.github.solcott.activitytracker.appview.db.Clubs
import io.github.solcott.activitytracker.appview.db.InboxEventUpdates
import io.github.solcott.activitytracker.appview.db.width
import io.github.solcott.activitytracker.appview.segments.EventLinker
import io.github.solcott.activitytracker.appview.segments.SegmentJobs
import io.github.solcott.activitytracker.appview.segments.dropCourseGrant
import io.github.solcott.activitytracker.appview.segments.refreshCourseHolds
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ClubEventDetailsRecord
import io.github.solcott.activitytracker.lexicon.app.ClubEventKind
import io.github.solcott.activitytracker.lexicon.app.ClubRsvpDetailsRecord
import io.github.solcott.activitytracker.lexicon.app.MIN_CAP
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import io.github.solcott.activitytracker.lexicon.app.of
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import io.github.solcott.activitytracker.lexicon.community.CalendarEventRecord
import io.github.solcott.activitytracker.lexicon.community.CalendarRsvpRecord
import io.github.solcott.activitytracker.lexicon.community.CalendarRsvpStatus
import io.github.solcott.activitytracker.lexicon.community.MAX_DESCRIPTION_GRAPHEMES
import io.github.solcott.activitytracker.lexicon.community.MAX_NAME_GRAPHEMES
import io.github.solcott.activitytracker.lexicon.community.latE7
import io.github.solcott.activitytracker.lexicon.community.lngE7
import io.github.solcott.activitytracker.lexicon.community.meetingPoint
import io.github.solcott.activitytracker.lexicon.community.of
import io.github.solcott.activitytracker.lexicon.community.placeLine
import io.github.solcott.activitytracker.lexicon.graphemeCount
import java.time.DateTimeException
import java.time.ZoneId
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonObject
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.isNotNull
import org.jetbrains.exposed.v1.core.isNull
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.core.statements.UpdateStatement
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insertIgnore
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.update

// Indexing of club events (clubs/club-events) from a club's events space: events and their details from the club's own copy, RSVPs and
// their details from members' copies (sync/ClubSpaces.kt). Records are untrusted: decoded with the shared models and held to our limits.

/** The URI an event of [club] keyed [rkey] is served under (repo-style, though it lives in the club's events space). */
internal fun clubEventUri(club: Did, rkey: String): String = AtUri.of(club, Nsid.CALENDAR_EVENT, rkey).value

/**
 * The club's event [rkey] from its own copy of its events space. One with a blank or overlong name or description, no start or end, or an
 * end before its start, isn't indexed, and an earlier version of it stops being served (so an edit can't keep stale details listed); its
 * RSVPs stay, since a fixed rewrite brings it back. Queues the event's links to be found again. Throws for a record that doesn't decode.
 */
@Suppress("LongParameterList") // The record with where it came from.
internal fun JdbcTransaction.upsertClubEvent(club: Did, rkey: String, cid: String, record: JsonObject, jobs: SegmentJobs, now: Long) {
    val event = AtJson.decodeFromJsonElement(CalendarEventRecord.serializer(), record)
    val start = event.startsAt
    val end = event.endsAt
    val valid = start != null && end != null && end >= start && eventNameValid(event.name) && eventDescriptionValid(event.description)
    ensureEventRow(club, rkey, now)
    val row = eventRow(club, rkey)
    val before = lockEvent(club.value, rkey)
    if (!valid) {
        ClubEvents.update({ row }) { clearEvent(it) }
        dropEmptyEvent(club, rkey)
        ClubEventActivities.deleteWhere { eventUri eq clubEventUri(club, rkey) }
        refreshCourseHolds(clubEventUri(club, rkey), now)
        return
    }
    val point = event.meetingPoint?.takeIf { it.latE7 != null && it.lngE7 != null }
    ClubEvents.update({ row }) {
        it[ClubEvents.cid] = cid.take(ClubEvents.cid.width)
        it[name] = event.name
        it[description] = event.description?.ifBlank { null }
        it[startsAt] = start.toEpochMilliseconds()
        it[endsAt] = end.toEpochMilliseconds()
        it[status] = event.status?.take(STATUS_CHARS)
        it[meetingLat] = point?.latE7
        it[meetingLng] = point?.lngE7
        it[meetingName] = point?.name?.take(MAX_PLACE_NAME_CHARS)
        it[meetingPlace] = event.placeLine?.take(MAX_PLACE_LINE_CHARS)
    }
    tellOfEventChange(club, rkey, before, now)
    // Nobody gets a place by this: it only catches up with what changed while the event was over or its record broken.
    settleWaitlist(club.value, rkey, now, tell = false)
    // A cancellation, or its end, changes what the race's course grant holds on the boards.
    refreshCourseHolds(clubEventUri(club, rkey), now)
    jobs.enqueueEventLinks(clubEventUri(club, rkey), now)
}

/** The club's event [rkey] deleted: what its event record set, its RSVPs and its links go; its details stay until they're deleted too. */
internal fun JdbcTransaction.deleteClubEvent(club: Did, rkey: String) {
    ClubEvents.update({ eventRow(club, rkey) }) { clearEvent(it) }
    // Removing the event withdraws its race's course grant (segments/trail-updates).
    dropCourseGrant(clubEventUri(club, rkey))
    dropEmptyEvent(club, rkey)
    ClubRsvps.deleteWhere { (clubDid eq club.value) and (eventRkey eq rkey) }
    InboxEventUpdates.deleteWhere { (clubDid eq club.value) and (eventRkey eq rkey) }
    ClubEventActivities.deleteWhere { eventUri eq clubEventUri(club, rkey) }
}

/**
 * The club's details for its event [rkey]. Pace groups beyond 6, or with an overlong id or name, a cap outside 1 to 500, or an unknown
 * sport group drop the details, as a delete would. An unknown kind reads as a workout and an unknown time zone as UTC. Throws for a record
 * that doesn't decode.
 */
@Suppress("LongParameterList") // The record with where it came from.
internal fun JdbcTransaction.upsertClubEventDetails(club: Did, rkey: String, record: JsonObject, jobs: SegmentJobs, now: Long) {
    val details = AtJson.decodeFromJsonElement(ClubEventDetailsRecord.serializer(), record)
    val groups = details.paceGroups.orEmpty()
    val cap = details.cap
    val valid =
        groups.size <= ClubEventDetailsRecord.MAX_PACE_GROUPS &&
            groups.all(::validPaceGroup) &&
            (cap == null || cap in ClubEventDetailsRecord.MIN_CAP..ClubEventDetailsRecord.MAX_CAP) &&
            (details.sportGroup == null || details.sportGroup in SegmentSportGroup.all) &&
            (details.seriesId?.length ?: 0) <= ClubEventDetailsRecord.MAX_SERIES_ID_LENGTH
    if (!valid) {
        deleteClubEventDetails(club, rkey, jobs, now)
        return
    }
    ensureEventRow(club, rkey, now)
    ClubEvents.update({ eventRow(club, rkey) }) {
        it[hasDetails] = true
        it[kind] = ClubEventKind.of(details.kind)
        it[sportGroup] = details.sportGroup
        it[routeUri] = details.route?.uri?.value?.take(MAX_URI_LENGTH)
        it[paceGroups] = groups.distinctBy { g -> g.id }.ifEmpty { null }?.let { g -> AtJson.encodeToString(PACE_GROUPS, g) }
        it[ClubEvents.cap] = cap
        it[timeZone] = zoneOrUtc(details.timeZone)
        it[seriesId] = details.seriesId
    }
    settleWaitlist(club.value, rkey, now)
    replaceRace(club, rkey, details.race)
    indexCourseGrant(club, rkey, details.race?.courseGrant, now)
    jobs.enqueueEventLinks(clubEventUri(club, rkey), now)
}

/** The club's details for its event [rkey] deleted: the event reads as a workout with no sport group, pace groups or cap, in UTC. */
internal fun JdbcTransaction.deleteClubEventDetails(club: Did, rkey: String, jobs: SegmentJobs, now: Long) {
    ClubEvents.update({ eventRow(club, rkey) }) {
        it[hasDetails] = false
        it[kind] = null
        it[sportGroup] = null
        it[routeUri] = null
        it[paceGroups] = null
        it[cap] = null
        it[timeZone] = null
        it[seriesId] = null
    }
    settleWaitlist(club.value, rkey, now)
    dropRace(clubEventUri(club, rkey))
    dropCourseGrant(clubEventUri(club, rkey), now)
    if (!dropEmptyEvent(club, rkey)) jobs.enqueueEventLinks(clubEventUri(club, rkey), now)
}

/** The rkeys of [club]'s events ([details] false) or event details ([details] true) indexed from its own copy. */
internal fun JdbcTransaction.clubEventRkeys(club: Did, details: Boolean): Set<String> =
    ClubEvents.select(ClubEvents.rkey)
        .where { (ClubEvents.clubDid eq club.value) and (if (details) ClubEvents.hasDetails eq true else ClubEvents.cid.isNotNull()) }
        .map { it[ClubEvents.rkey] }
        .toSet()

/**
 * [author]'s RSVP [rkey] in their copy of [space], a club's events space. Dropped (and an earlier version deleted) when it names no event
 * of this club indexed with that key, isn't keyed with its event's key, its status is unknown, or [author] has no row in the club's
 * members. Going first dates their place on the waitlist, which a later answer keeps; an answer that isn't Going or Maybe drops their links
 * to it at once. Queues the event's links to be found again. Throws for a record that doesn't decode.
 */
@Suppress("LongParameterList") // The record with where it came from.
internal fun JdbcTransaction.upsertClubRsvp(space: SpaceUri, author: Did, rkey: String, record: JsonObject, jobs: SegmentJobs, now: Long) {
    val rsvp = AtJson.decodeFromJsonElement(CalendarRsvpRecord.serializer(), record)
    val club = space.authority
    val subject = rsvp.subject.uri
    val status = CalendarRsvpStatus.of(rsvp.status)
    val names = subject.authority == club.value && subject.collection == Nsid.CALENDAR_EVENT && subject.rkey == rkey
    val kept = names && eventIndexed(club, rkey) && hasMemberRow(club.value, author.value)
    if (!kept || status == null) {
        deleteClubRsvp(club, author, rkey, jobs, now)
        return
    }
    val row = rsvpRow(club, rkey, author)
    lockEvent(club.value, rkey)
    ensureRsvpRow(club, rkey, author, now)
    val firstGoing = ClubRsvps.select(ClubRsvps.firstGoingAt).where { row }.single()[ClubRsvps.firstGoingAt]
    ClubRsvps.update({ row }) {
        it[ClubRsvps.status] = status
        if (status == CalendarRsvpStatus.GOING && firstGoing == null) it[firstGoingAt] = now
    }
    settleWaitlist(club.value, rkey, now)
    if (status !in EventLinker.ATTENDING) {
        ClubEventActivities.deleteWhere { (eventUri eq clubEventUri(club, rkey)) and (athleteDid eq author.value) }
    }
    jobs.enqueueEventLinks(clubEventUri(club, rkey), now)
}

/** [author]'s RSVP [rkey] in [club]'s events space deleted: they haven't answered; a pace group they chose stays with its own record. */
internal fun JdbcTransaction.deleteClubRsvp(club: Did, author: Did, rkey: String, jobs: SegmentJobs, now: Long) {
    val row = rsvpRow(club, rkey, author)
    lockEvent(club.value, rkey)
    val updated = ClubRsvps.update({ row }) { it[status] = null }
    ClubRsvps.deleteWhere { row and paceGroup.isNull() }
    settleWaitlist(club.value, rkey, now)
    if (updated > 0) {
        ClubEventActivities.deleteWhere { (eventUri eq clubEventUri(club, rkey)) and (athleteDid eq author.value) }
        jobs.enqueueEventLinks(clubEventUri(club, rkey), now)
    }
}

/** [author]'s pace group for the event [rkey], from their `club.rsvpDetails`. Dropped when they have no row in the club's members. */
internal fun JdbcTransaction.upsertClubRsvpDetails(space: SpaceUri, author: Did, rkey: String, record: JsonObject, now: Long) {
    val details = AtJson.decodeFromJsonElement(ClubRsvpDetailsRecord.serializer(), record)
    val club = space.authority
    if (details.paceGroup.length > ClubEventDetailsRecord.PaceGroup.MAX_ID_LENGTH || !hasMemberRow(club.value, author.value)) {
        deleteClubRsvpDetails(club, author, rkey)
        return
    }
    ensureRsvpRow(club, rkey, author, now)
    ClubRsvps.update({ rsvpRow(club, rkey, author) }) { it[paceGroup] = details.paceGroup }
}

internal fun JdbcTransaction.deleteClubRsvpDetails(club: Did, author: Did, rkey: String) {
    val row = rsvpRow(club, rkey, author)
    ClubRsvps.update({ row }) { it[paceGroup] = null }
    ClubRsvps.deleteWhere { row and status.isNull() }
}

/** The rkeys of [author]'s RSVPs ([details] false) or RSVP details ([details] true) indexed from [club]'s events space. */
internal fun JdbcTransaction.clubRsvpRkeys(club: Did, author: Did, details: Boolean): Set<String> =
    ClubRsvps.select(ClubRsvps.eventRkey)
        .where {
            (ClubRsvps.clubDid eq club.value) and
                (ClubRsvps.authorDid eq author.value) and
                (if (details) ClubRsvps.paceGroup.isNotNull() else ClubRsvps.status.isNotNull())
        }
        .map { it[ClubRsvps.eventRkey] }
        .toSet()

/**
 * Everything indexed from [space], a club's events space, after it was dropped: events, RSVPs, the links derived from them, writer state.
 */
internal fun JdbcTransaction.dropClubEvents(space: SpaceUri) {
    val club = space.authority.value
    ClubEventActivities.deleteWhere { clubDid eq club }
    dropRacesOf(club)
    // Before the answers, as [settleWaitlist] takes them, so the two can't wait for each other.
    ClubEvents.deleteWhere { clubDid eq club }
    ClubRsvps.deleteWhere { clubDid eq club }
    InboxEventUpdates.deleteWhere { clubDid eq club }
    ClubEventWriters.deleteWhere { clubDid eq club }
    Clubs.update({ Clubs.did eq club }) { it[eventsWritersCursor] = null }
}

/** Every event row naming [did] as a club or a member, when its account goes; a place it held at an event goes to who waits for it. */
internal fun JdbcTransaction.deleteClubEventRowsOf(did: Did, now: Long) {
    val answered = answeredWithCap(did.value, now).filter { it.club != did.value }
    answered.forEach { (club, rkey) -> lockEvent(club, rkey) }
    ClubEventActivities.deleteWhere { (clubDid eq did.value) or (athleteDid eq did.value) }
    ClubRsvps.deleteWhere { (clubDid eq did.value) or (authorDid eq did.value) }
    dropRacesOf(did.value)
    ClubEvents.deleteWhere { clubDid eq did.value }
    ClubEventWriters.deleteWhere { (clubDid eq did.value) or (writerDid eq did.value) }
    ClubCalendarTokens.deleteWhere { (clubDid eq did.value) or (memberDid eq did.value) }
    InboxEventUpdates.deleteWhere { (clubDid eq did.value) or (InboxEventUpdates.did eq did.value) }
    answered.forEach { (club, rkey) -> settleWaitlist(club, rkey, now) }
}

/**
 * [member] is no longer a confirmed member of [club]: their calendar feed token, what they were told of its events and their activities'
 * links to them go.
 */
internal fun JdbcTransaction.leftClubEvents(club: Did, member: Did) {
    InboxEventUpdates.deleteWhere { (clubDid eq club.value) and (did eq member.value) }
    ClubCalendarTokens.deleteWhere { (clubDid eq club.value) and (memberDid eq member.value) }
    ClubEventActivities.deleteWhere { (clubDid eq club.value) and (athleteDid eq member.value) }
}

/** [club]'s members are gone with its members space: every calendar feed token, event update and event link of theirs goes. */
internal fun JdbcTransaction.dropMembersEventRows(club: Did) {
    InboxEventUpdates.deleteWhere { clubDid eq club.value }
    // Nobody waits while there are no members, so one read again isn't told of a place they only just asked for.
    ClubRsvps.update({ ClubRsvps.clubDid eq club.value }) { it[waiting] = false }
    ClubCalendarTokens.deleteWhere { clubDid eq club.value }
    ClubEventActivities.deleteWhere { clubDid eq club.value }
}

/** Every link of one of [activities] to a club event, when grouping or the activity's track stops allowing it. */
internal fun JdbcTransaction.dropEventLinksOfActivities(activities: Collection<String>) {
    if (activities.isEmpty()) return
    ClubEventActivities.deleteWhere { activityUri inList activities }
}

/** Every link of [author]'s activities to a club event, when their grouping goes off. */
internal fun JdbcTransaction.dropEventLinksOf(author: Did) {
    ClubEventActivities.deleteWhere { athleteDid eq author.value }
}

internal fun eventRow(club: Did, rkey: String) = (ClubEvents.clubDid eq club.value) and (ClubEvents.rkey eq rkey)

private fun rsvpRow(club: Did, rkey: String, author: Did) =
    (ClubRsvps.clubDid eq club.value) and (ClubRsvps.eventRkey eq rkey) and (ClubRsvps.authorDid eq author.value)

private fun JdbcTransaction.ensureEventRow(club: Did, rkey: String, now: Long) {
    ClubEvents.insertIgnore {
        it[clubDid] = club.value
        it[ClubEvents.rkey] = rkey
        it[uri] = clubEventUri(club, rkey)
        it[indexedAt] = now
    }
}

private fun JdbcTransaction.ensureRsvpRow(club: Did, rkey: String, author: Did, now: Long) {
    ClubRsvps.insertIgnore {
        it[clubDid] = club.value
        it[eventRkey] = rkey
        it[authorDid] = author.value
        it[indexedAt] = now
    }
}

private fun clearEvent(it: UpdateStatement) {
    it[ClubEvents.cid] = null
    it[ClubEvents.name] = null
    it[ClubEvents.description] = null
    it[ClubEvents.startsAt] = null
    it[ClubEvents.endsAt] = null
    it[ClubEvents.status] = null
    it[ClubEvents.meetingLat] = null
    it[ClubEvents.meetingLng] = null
    it[ClubEvents.meetingName] = null
    it[ClubEvents.meetingPlace] = null
}

/** Deletes the row of [club]'s event [rkey] when neither its event nor its details are indexed; whether it did. */
private fun JdbcTransaction.dropEmptyEvent(club: Did, rkey: String): Boolean =
    ClubEvents.deleteWhere { eventRow(club, rkey) and cid.isNull() and (hasDetails eq false) } > 0

/** Whether [club]'s event [rkey] is indexed with its event record. */
internal fun JdbcTransaction.eventIndexed(club: Did, rkey: String): Boolean =
    !ClubEvents.select(ClubEvents.rkey).where { eventRow(club, rkey) and ClubEvents.cid.isNotNull() }.empty()

/** Whether [member] has any row in [club]'s members: a membership, a confirmation, or both. */
internal fun JdbcTransaction.hasMemberRow(club: String, member: String): Boolean =
    !ClubMembers.select(ClubMembers.memberDid).where { (ClubMembers.clubDid eq club) and (ClubMembers.memberDid eq member) }.empty()

private fun eventNameValid(name: String): Boolean =
    name.isNotBlank() && graphemeCount(name) <= CalendarEventRecord.MAX_NAME_GRAPHEMES && name.length <= MAX_NAME_CHARS

private fun eventDescriptionValid(description: String?): Boolean =
    description == null ||
        (graphemeCount(description) <= CalendarEventRecord.MAX_DESCRIPTION_GRAPHEMES && description.length <= MAX_DESCRIPTION_CHARS)

private fun validPaceGroup(group: ClubEventDetailsRecord.PaceGroup): Boolean =
    group.id.isNotEmpty() &&
        group.id.length <= ClubEventDetailsRecord.PaceGroup.MAX_ID_LENGTH &&
        group.name.isNotBlank() &&
        group.name.encodeToByteArray().size <= ClubEventDetailsRecord.PaceGroup.MAX_NAME_LENGTH &&
        graphemeCount(group.name) <= ClubEventDetailsRecord.PaceGroup.MAX_NAME_GRAPHEMES &&
        (group.pace?.let { it > 0 } ?: true)

/** [zone] if it's an IANA zone this JVM knows, else UTC. */
private fun zoneOrUtc(zone: String): String =
    try {
        if (zone.length <= MAX_ZONE_CHARS && zone.contains('/')) ZoneId.of(zone).id else UTC
    } catch (_: DateTimeException) {
        UTC
    }

internal const val UTC = "UTC"
internal val PACE_GROUPS = ListSerializer(ClubEventDetailsRecord.PaceGroup.serializer())

private const val STATUS_CHARS = 128
private const val MAX_ZONE_CHARS = 64
/** 120 graphemes, generously in chars. */
private const val MAX_NAME_CHARS = 1_200
/** 3000 graphemes, generously in chars. */
private const val MAX_DESCRIPTION_CHARS = 30_000
private const val MAX_PLACE_NAME_CHARS = 640

/** `club.defs#eventView.place`'s 200 graphemes, taken as characters, so it stays within them and the 1000 bytes. */
private const val MAX_PLACE_LINE_CHARS = 200
