package io.github.solcott.activitytracker.appview.index

import io.github.solcott.activitytracker.appview.db.ClubEventRaceCourse
import io.github.solcott.activitytracker.appview.db.ClubEventRaces
import io.github.solcott.activitytracker.appview.db.RaceOptIns
import io.github.solcott.activitytracker.appview.segments.dropCourseGrant
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ClubEventDetailsRecord
import io.github.solcott.activitytracker.lexicon.app.RaceResultsOptInRecord
import kotlin.time.Duration.Companion.days
import kotlinx.serialization.json.JsonObject
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.batchInsert
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.upsert

// Races (clubs/race-events) and racers' choices to be shown on their results (segments/race-boards). A race is kept with its event's
// details only while its window and course are well formed; whether its club is a race organizer and which course segments count are read
// when served (api/RaceViews.kt), as organization links are, so a club profile, an organization record or a segment changing needs no
// reindex here.

/** The longest window a race may have. */
internal val MAX_RACE_WINDOW = 31.days

/**
 * Replaces the race of [club]'s event [rkey] with [race]: none when absent, when its window ends before or at its start or more than
 * [MAX_RACE_WINDOW] after, or when its course names no segment URI. Course entries that aren't segment URIs are dropped, and at most
 * [ClubEventDetailsRecord.Race.MAX_COURSE] are kept, in order.
 */
@Suppress("ReturnCount") // No race, an invalid window or an empty course each leave none.
internal fun JdbcTransaction.replaceRace(club: Did, rkey: String, race: ClubEventDetailsRecord.Race?) {
    val uri = clubEventUri(club, rkey)
    dropRace(uri)
    race ?: return
    val start = race.windowStart.toEpochMilliseconds()
    val end = race.windowEnd.toEpochMilliseconds()
    if (end <= start || end - start > MAX_RACE_WINDOW.inWholeMilliseconds) return
    val course =
        race.course
            .take(ClubEventDetailsRecord.Race.MAX_COURSE)
            .map { it.uri }
            .filter { it.value.length <= MAX_URI_LENGTH && it.collection == Nsid.FEED_SEGMENT && it.rkey != null }
    if (course.isEmpty()) return
    ClubEventRaces.upsert {
        it[eventUri] = uri
        it[clubDid] = club.value
        it[windowStart] = start
        it[windowEnd] = end
    }
    ClubEventRaceCourse.batchInsert(course.withIndex()) { (position, segment) ->
        this[ClubEventRaceCourse.eventUri] = uri
        this[ClubEventRaceCourse.position] = position
        this[ClubEventRaceCourse.segmentUri] = segment.value
    }
}

/** The race of the event [uri], when its details go. */
internal fun JdbcTransaction.dropRace(uri: String) {
    ClubEventRaceCourse.deleteWhere { eventUri eq uri }
    ClubEventRaces.deleteWhere { eventUri eq uri }
}

/** Every race of [club], when its events space or the club goes. */
internal fun JdbcTransaction.dropRacesOf(club: String) {
    val uris = ClubEventRaces.select(ClubEventRaces.eventUri).where { ClubEventRaces.clubDid eq club }.map { it[ClubEventRaces.eventUri] }
    if (uris.isEmpty()) return
    ClubEventRaceCourse.deleteWhere { eventUri inList uris }
    ClubEventRaces.deleteWhere { clubDid eq club }
    // Their course grants, requests and holds go with them (segments/trail-updates).
    uris.forEach { dropCourseGrant(it) }
}

/**
 * [author]'s choice to be shown on a race's results, from their `self` space ([placement]): one row per record, naming an event URI of the
 * calendar's. Throws for a record that doesn't decode or names anything else.
 */
internal fun JdbcTransaction.upsertRaceOptIn(author: Did, uri: AtUri, json: JsonObject, placement: Placement, now: Long) {
    val record = AtJson.decodeFromJsonElement(RaceResultsOptInRecord.serializer(), json)
    val event = record.event
    require(event.collection == Nsid.CALENDAR_EVENT && event.rkey != null && event.value.length <= MAX_URI_LENGTH) { "not an event" }
    require(uri.value.length <= MAX_URI_LENGTH) { "opt-in URI too long" }
    RaceOptIns.upsert {
        it[RaceOptIns.uri] = uri.value
        it[origin] = placement.origin
        it[athleteDid] = author.value
        it[eventUri] = event.value
        it[indexedAt] = now
    }
}
