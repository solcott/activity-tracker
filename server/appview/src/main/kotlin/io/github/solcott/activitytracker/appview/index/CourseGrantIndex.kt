package io.github.solcott.activitytracker.appview.index

import io.github.solcott.activitytracker.appview.db.ClubEventRaces
import io.github.solcott.activitytracker.appview.db.CourseGrantRequests
import io.github.solcott.activitytracker.appview.db.CourseGrants
import io.github.solcott.activitytracker.appview.segments.CourseGrantState
import io.github.solcott.activitytracker.appview.segments.courseHashOf
import io.github.solcott.activitytracker.appview.segments.dropCourseGrant
import io.github.solcott.activitytracker.appview.segments.orgsActedForBy
import io.github.solcott.activitytracker.appview.segments.refreshCourseHolds
import io.github.solcott.activitytracker.appview.segments.storedCourseOf
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.CourseGrantRequest
import io.github.solcott.activitytracker.lexicon.app.clampText
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.upsert

// Course-grant requests (segments/trail-updates): a race's `club.eventDetails#race.courseGrant`, read from the club's own copy of its
// events space with the details, after its race (`replaceRace`). Whether the race organizer is verified, and so whether operators review it
// and it counts, is decided when read (`segments/CourseGrants.kt`), so a domain that verifies later needs no reindex.

/**
 * [club]'s course-grant request on its event [rkey], after the race was replaced: none, a blank contact or no valid race withdraws it
 * ([dropCourseGrant]). A new request is waiting; a changed window or course sets a decided grant back to waiting, keeping its last decision
 * so the club sees it changed; a change to the text alone keeps the decision. The request's `indexed_at` moves with any change, so an
 * operator's decision on a page loaded before is refused. Its holds are refreshed either way.
 */
@Suppress("ReturnCount") // No race or no request each withdraw it.
internal fun JdbcTransaction.indexCourseGrant(club: Did, rkey: String, request: CourseGrantRequest?, now: Long) {
    val event = clubEventUri(club, rkey)
    val race = ClubEventRaces.selectAll().where { ClubEventRaces.eventUri eq event }.singleOrNull()
    val contact = request?.contact?.let { clamped(it, CourseGrantRequest.MAX_CONTACT_GRAPHEMES, MAX_CONTACT_CHARS) }
    if (race == null || contact.isNullOrEmpty()) {
        dropCourseGrant(event, now)
        return
    }
    val about = request.about?.let { clamped(it, CourseGrantRequest.MAX_ABOUT_GRAPHEMES, MAX_ABOUT_CHARS) }?.ifEmpty { null }
    val start = race[ClubEventRaces.windowStart]
    val end = race[ClubEventRaces.windowEnd]
    val hash = courseHashOf(storedCourseOf(event))
    val grant = CourseGrants.selectAll().where { CourseGrants.eventUri eq event }.singleOrNull()
    val stored = CourseGrantRequests.selectAll().where { CourseGrantRequests.eventUri eq event }.singleOrNull()
    val raceChanged = grant != null && changed(grant, start, end, hash)
    val textChanged = stored == null || stored[CourseGrantRequests.contact] != contact || stored[CourseGrantRequests.about] != about
    CourseGrantRequests.upsert {
        it[eventUri] = event
        it[CourseGrantRequests.contact] = contact
        it[CourseGrantRequests.about] = about
        it[indexedAt] = if (grant == null || raceChanged || textChanged) now else stored[CourseGrantRequests.indexedAt]
    }
    // New, or asked again for another course or window: waiting, the last decision kept for "Changed · waiting".
    if (grant == null || raceChanged) {
        CourseGrants.upsert {
            it[eventUri] = event
            it[orgDid] = orgOf(club)
            it[clubDid] = club.value
            it[state] = CourseGrantState.WAITING
            it[requestedAt] = now
            it[windowStart] = start
            it[windowEnd] = end
            it[courseHash] = hash
        }
    }
    refreshCourseHolds(event, now)
}

/** Whether [grant] was asked for another window or course than [start] to [end] over [hash]. */
private fun changed(grant: ResultRow, start: Long, end: Long, hash: String): Boolean =
    grant[CourseGrants.windowStart] != start || grant[CourseGrants.windowEnd] != end || grant[CourseGrants.courseHash] != hash

/** The organization [club] acts for: its linked account, else itself. */
private fun JdbcTransaction.orgOf(club: Did): String = orgsActedForBy(listOf(club.value))[club.value] ?: club.value

/** [text] trimmed and held to [graphemes] and the column's [chars]. */
private fun clamped(text: String, graphemes: Int, chars: Int): String = ActivityRecord.clampText(text.trim(), graphemes).take(chars)

private const val MAX_CONTACT_CHARS = 3000
private const val MAX_ABOUT_CHARS = 10000
