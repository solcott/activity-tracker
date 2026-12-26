package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.index.upsertClubEvent
import io.github.solcott.activitytracker.appview.index.upsertClubEventDetails
import io.github.solcott.activitytracker.appview.index.upsertClubRsvp
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ClubEventKind
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import io.github.solcott.activitytracker.lexicon.community.CalendarRsvpStatus
import kotlin.time.Duration.Companion.hours
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

/** A club with events and its members' answers to them, seeded as its events space would be: shared by the club event tests. */
open class ClubEventFixture : ClubFixture() {
    protected val club = Did(CLUB)
    protected val events = SpaceUri.of(club, Nsid.SPACE_CLUB_EVENTS, "self")
    protected val jobs = indexer.segmentJobs

    /** Lone Peak Riders: alice owns it, bob and dave are members; carol isn't one, unless [more] says so. */
    protected fun riders(metaPublic: Boolean = true, unlisted: Boolean = false, more: List<String> = emptyList()) {
        listOf(alice, bob, carol, DAVE).forEach(::profile)
        club(
            CLUB,
            "Lone Peak Riders",
            metaPublic = metaPublic,
            unlisted = unlisted,
            memberships =
                mapOf(alice to listOf("owner", "member"), bob to listOf("member"), DAVE to listOf("member")) +
                    more.associateWith { listOf("member") },
        )
    }

    protected fun eventUri(rkey: String) = "at://$CLUB/${Nsid.CALENDAR_EVENT}/$rkey"

    /** The club's event [rkey], starting [hoursIn] hours after the fixture's now and lasting [lasting] hours. */
    @Suppress("LongParameterList")
    protected fun event(
        rkey: String,
        hoursIn: Int,
        name: String = "Ride $rkey",
        lasting: Int = 2,
        status: String? = null,
        description: String? = null,
        startsAt: String? = (clock.now + hoursIn.hours).toString(),
        endsAt: String? = (clock.now + (hoursIn + lasting).hours).toString(),
        otherLocations: String = "",
        at: Long = now,
    ) {
        val fields =
            listOfNotNull(
                    startsAt?.let { """"startsAt":"$it"""" },
                    endsAt?.let { """"endsAt":"$it"""" },
                    status?.let { """"status":"$it"""" },
                    description?.let { """"description":"$it"""" },
                    """"locations":[$TRAILHEAD$otherLocations]""",
                )
                .joinToString("") { ",$it" }
        transaction(db) {
            upsertClubEvent(
                club,
                rkey,
                "bafy$rkey",
                json("""{"${'$'}type":"${Nsid.CALENDAR_EVENT}","name":"$name","createdAt":"2026-10-01T07:00:00Z"$fields}"""),
                jobs,
                at,
            )
        }
    }

    @Suppress("LongParameterList")
    protected fun details(
        rkey: String,
        kind: String = ClubEventKind.WORKOUT,
        timeZone: String = "America/Denver",
        sportGroup: String? = "ride",
        cap: Int? = null,
        seriesId: String? = null,
        paceGroups: String? = null,
        route: String? = null,
        at: Long = now,
    ) {
        val fields =
            listOfNotNull(
                    sportGroup?.let { """"sportGroup":"$it"""" },
                    route?.let { """"route":{"uri":"$it","cid":"bafyroute"}""" },
                    cap?.let { """"cap":$it""" },
                    seriesId?.let { """"seriesId":"$it"""" },
                    paceGroups?.let { """"paceGroups":$it""" },
                )
                .joinToString("") { ",$it" }
        transaction(db) {
            upsertClubEventDetails(
                club,
                rkey,
                json(
                    """{"${'$'}type":"${Nsid.CLUB_EVENT_DETAILS}","kind":"$kind","timeZone":"$timeZone",""" +
                        """"createdAt":"2026-10-01T07:00:00Z"$fields}""",
                ),
                jobs,
                at,
            )
        }
    }

    /** [author]'s answer to [rkey], naming [subject] (the event by default), at [at] ms. */
    protected fun rsvp(
        author: String,
        rkey: String,
        status: String? = CalendarRsvpStatus.GOING,
        subject: String = eventUri(rkey),
        at: Long = now,
    ) =
        transaction(db) {
            upsertClubRsvp(
                events,
                Did(author),
                rkey,
                json(
                    """{"${'$'}type":"${Nsid.CALENDAR_RSVP}","subject":{"uri":"$subject","cid":"$CID"}""" +
                        status.let { if (it == null) "}" else ""","status":"$it"}""" },
                ),
                jobs,
                at,
            )
        }

    private companion object {
        const val CID = "bafyreihwzzyxpay7qndclffr6usq5te3of4fra7yucklue2b5ckxhq7aeq"

        /** Every test event's first location: a community geo. */
        val TRAILHEAD = $$"""{"$type":"$${Nsid.LOCATION_GEO}","latitude":"40.5","longitude":"-111.8","name":"Trailhead"}"""
    }
}
