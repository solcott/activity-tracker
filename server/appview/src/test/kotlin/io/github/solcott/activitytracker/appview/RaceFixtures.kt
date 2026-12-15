package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.index.storeClubHandle
import io.github.solcott.activitytracker.appview.index.updateClubAccess
import io.github.solcott.activitytracker.appview.index.upsertClubEvent
import io.github.solcott.activitytracker.appview.index.upsertClubEventDetails
import io.github.solcott.activitytracker.appview.index.upsertClubRecord
import io.github.solcott.activitytracker.appview.segments.SegmentJobs
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ClubKind
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import kotlinx.serialization.json.jsonObject
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction

// Races with course grants for board tests (segments/segment-leaderboards): a race organizer club and its race, written through the
// indexer's own functions, as the club's spaces would be synced.

private fun json(text: String) = AtJson.parseToJsonElement(text).jsonObject

/** [club], a club of [kind] (a race organizer by default) whose handle is a domain of its own, read in full by the AppView. */
internal fun JdbcTransaction.raceClub(club: String, kind: String = ClubKind.RACE_ORGANIZER, now: Long = System.currentTimeMillis()) {
    val did = Did(club)
    upsertClubRecord(
        SpaceUri.of(did, Nsid.ATGRP_META, "self"),
        Nsid.ATGRP_ABOUT,
        "self",
        json("""{"${'$'}type":"org.atgrp.about","displayName":"Wasatch Trail Series"}"""),
        now,
    )
    upsertClubRecord(
        SpaceUri.of(did, Nsid.SPACE_CLUB, "self"),
        Nsid.CLUB_PROFILE,
        "self",
        json("""{"${'$'}type":"${Nsid.CLUB_PROFILE}","sports":["ride","run"],"kind":"$kind","createdAt":"2026-10-01T00:00:00Z"}"""),
        now,
    )
    storeClubHandle(did, "wasatchtrails.org", now + 1.days.inWholeMilliseconds)
    updateClubAccess(did, SpaceUri.of(did, Nsid.ATGRP_MEMBERS, "self"), synced = true, now = now)
}

/** [club]'s race event `3race` over [course] from [start] to [end], asking for a course grant, [status] when given. */
@Suppress("LongParameterList") // The race's fields.
internal fun JdbcTransaction.raceAskingForAGrant(
    club: String,
    course: List<String>,
    start: Instant,
    end: Instant,
    jobs: SegmentJobs,
    sportGroup: String = "run",
    status: String? = null,
    now: Long = System.currentTimeMillis(),
) {
    val statusJson = status?.let { ""","status":"$it"""" }.orEmpty()
    upsertClubEvent(
        Did(club),
        "3race",
        "bafyrace",
        json(
            """{"${'$'}type":"${Nsid.CALENDAR_EVENT}","name":"Classic","createdAt":"2026-10-01T00:00:00Z",""" +
                """"startsAt":"$start","endsAt":"$end"$statusJson}""",
        ),
        jobs,
        now,
    )
    val courseJson = course.joinToString { """{"uri":"$it","cid":"bafyc"}""" }
    upsertClubEventDetails(
        Did(club),
        "3race",
        json(
            """{"${'$'}type":"${Nsid.CLUB_EVENT_DETAILS}","kind":"workout","sportGroup":"$sportGroup","timeZone":"UTC",""" +
                """"createdAt":"2026-10-01T00:00:00Z","race":{"course":[$courseJson],"windowStart":"$start","windowEnd":"$end",""" +
                """"courseGrant":{"contact":"races@wasatchtrails.org"}}}""",
        ),
        jobs,
        now,
    )
}

/** The race event [raceAskingForAGrant] writes for [club]. */
internal fun raceEventOf(club: String) = "at://$club/${Nsid.CALENDAR_EVENT}/3race"
