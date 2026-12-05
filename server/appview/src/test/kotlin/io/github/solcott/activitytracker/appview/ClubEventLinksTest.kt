package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.db.ClubEventActivities
import io.github.solcott.activitytracker.appview.db.ClubMembers
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.index.deleteClubEvent
import io.github.solcott.activitytracker.appview.index.setConfirmation
import io.github.solcott.activitytracker.appview.index.updateClubAccess
import io.github.solcott.activitytracker.appview.index.upsertClubEvent
import io.github.solcott.activitytracker.appview.index.upsertClubEventDetails
import io.github.solcott.activitytracker.appview.index.upsertClubRecord
import io.github.solcott.activitytracker.appview.index.upsertClubRsvp
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.GetActivity
import io.github.solcott.activitytracker.lexicon.app.GetEventActivities
import io.github.solcott.activitytracker.lexicon.app.GroupMode
import io.github.solcott.activitytracker.lexicon.app.SegmentTrackData
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import io.github.solcott.activitytracker.lexicon.community.CalendarEventStatus
import io.github.solcott.activitytracker.lexicon.community.CalendarRsvpStatus
import io.ktor.client.HttpClient
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.jsonObject
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

/**
 * Activities linked to the club events their athletes rode (clubs/club-events "Who went"): the linker's rules, its drops, and who sees it.
 */
class ClubEventLinksTest : SegmentTestBase() {
    private val club = Did(CLUB)
    private val events = SpaceUri.of(club, Nsid.SPACE_CLUB_EVENTS, "self")
    private val now = System.currentTimeMillis()

    /** A ride 10 km north from 100 m south of the origin, at 5 m/s. */
    private val longRide = listOf(listOf(0.0 to -100.0, 0.0 to 10_000.0))

    private fun json(text: String) = AtJson.parseToJsonElement(text).jsonObject

    private fun policy(public: Boolean) =
        json("""{"${'$'}type":"$POLICY","policy":{"${'$'}type":"org.atgrp.policy","grants":[],"publicRead":$public}}""")

    /** A Public club with alice, bob and carol as confirmed members, fully read. */
    private fun seedClub(members: List<String> = listOf(alice, bob, carol)) =
        transaction(db) {
            val meta = SpaceUri.of(club, Nsid.ATGRP_META, "self")
            val memberSpace = SpaceUri.of(club, Nsid.ATGRP_MEMBERS, "self")
            upsertClubRecord(
                meta,
                Nsid.ATGRP_ABOUT,
                "self",
                json("""{"${'$'}type":"org.atgrp.about","displayName":"Lone Peak Riders"}"""),
                now,
            )
            upsertClubRecord(meta, POLICY, "self", policy(true), now)
            upsertClubRecord(memberSpace, POLICY, "self", policy(false), now)
            members.forEach { member ->
                upsertClubRecord(
                    memberSpace,
                    Nsid.ATGRP_MEMBERSHIP,
                    member,
                    json("""{"${'$'}type":"org.atgrp.membership","roles":["member"],"createdAt":"2026-10-01T07:00:00Z"}"""),
                    now,
                )
                setConfirmation(club, Did(member), "3m1", present = true, now = now)
            }
            updateClubAccess(club, memberSpace, synced = true, now = now)
        }

    private fun eventUri(rkey: String = "3e1") = "at://$CLUB/${Nsid.CALENDAR_EVENT}/$rkey"

    /** The club's group ride meeting at the origin at [startsAt], with [sportGroup] and [kind]. */
    private fun event(
        rkey: String = "3e1",
        startsAt: String = "2026-10-05T23:30:00Z",
        status: String? = null,
        sportGroup: String = "ride",
        kind: String = "workout",
    ) =
        transaction(db) {
            upsertClubEvent(
                club,
                rkey,
                "bafy$rkey",
                json(
                    """{"${'$'}type":"${Nsid.CALENDAR_EVENT}","name":"Dawn patrol","createdAt":"2026-10-01T07:00:00Z",""" +
                        """"startsAt":"$startsAt","endsAt":"2026-10-06T03:00:00Z"""" +
                        status?.let { ""","status":"$it"""" }.orEmpty() +
                        ""","locations":[{"${'$'}type":"${Nsid.LOCATION_GEO}","latitude":"47.0","longitude":"8.0"}]}""",
                ),
                indexer.segmentJobs,
                now,
            )
            upsertClubEventDetails(
                club,
                rkey,
                json(
                    """{"${'$'}type":"${Nsid.CLUB_EVENT_DETAILS}","kind":"$kind","timeZone":"Europe/Zurich","sportGroup":"$sportGroup",""" +
                        """"createdAt":"2026-10-01T07:00:00Z"}""",
                ),
                indexer.segmentJobs,
                now,
            )
        }

    private fun rsvp(author: String, status: String = CalendarRsvpStatus.GOING, rkey: String = "3e1") =
        transaction(db) {
            upsertClubRsvp(
                events,
                Did(author),
                rkey,
                json(
                    """{"${'$'}type":"${Nsid.CALENDAR_RSVP}","subject":{"uri":"${eventUri(rkey)}","cid":"$CID"},"status":"$status"}""",
                ),
                indexer.segmentJobs,
                now,
            )
        }

    private fun grouping(did: String, mode: String = GroupMode.ANYONE) =
        spaceWrite(self(did), Nsid.ACTOR_GROUP_PREFS, "self", """{"mode":"$mode","updatedAt":"2026-11-01T12:00:00Z"}""")

    /** [did]'s ride [rkey] with a groupable track along [longRide], shifted [east] meters. */
    @Suppress("LongParameterList") // What tells one test ride from another: who, where, which sport, when and its tier.
    private fun ride(
        rkey: String,
        did: String,
        east: Double = 0.0,
        sport: String = "ride",
        startedAt: String = "2026-10-05T23:30:00Z",
        tier: String = Visibility.PUBLIC,
    ) {
        activity(rkey, tier = tier, sport = sport, did = did, startedAt = startedAt)
        val bytes =
            AtJson.encodeToString(SegmentTrackData.serializer(), trackData(longRide.map { p -> p.map { (e, n) -> e + east to n } }))
                .encodeToByteArray()
        val cid = "bafkdata$rkey${bytes.contentHashCode()}"
        blobs[cid] = bytes
        spaceWrite(
            self(did),
            Nsid.FEED_SEGMENT_TRACK,
            rkey,
            """{"activity":"${activityUri(rkey, did)}","data":{"${'$'}type":"blob","ref":{"${'$'}link":"$cid"},""" +
                """"mimeType":"application/json","size":${bytes.size}},"createdAt":"2026-10-15T12:00:00Z"}""",
        )
    }

    /** Linked activities by event. */
    private fun links(): Set<Pair<String, String>> = runBlocking {
        db.tx { ClubEventActivities.selectAll().map { it[ClubEventActivities.eventUri] to it[ClubEventActivities.activityUri] }.toSet() }
    }

    private suspend fun HttpClient.whoWent(viewer: String): List<String> =
        xrpcOk(GetEventActivities.method, mapOf("uri" to eventUri()), viewer).activities.map { it.uri.value }

    @Test
    fun aGoingMembersRideFromTheMeetingPointAtTheTimeIsLinked() {
        seedClub()
        event()
        for (did in listOf(alice, bob, carol)) grouping(did)
        rsvp(alice)
        rsvp(bob, status = CalendarRsvpStatus.INTERESTED)
        rsvp(carol, status = CalendarRsvpStatus.NOT_GOING)
        ride("3ka", alice)
        ride("3kb", bob, east = 20.0)
        ride("3kc", carol, east = 30.0)
        match()
        assertEquals(setOf(eventUri() to activityUri("3ka", alice), eventUri() to activityUri("3kb", bob)), links(), "Maybe counts")
    }

    @Test
    fun theWrongPlaceTimeSportOrChoiceIsNotLinked() {
        seedClub()
        event()
        for (did in listOf(alice, bob, carol)) grouping(did)
        rsvp(alice)
        rsvp(bob)
        rsvp(carol)
        ride("3ka", alice, east = 3000.0)
        ride("3kb", bob, startedAt = "2026-10-06T01:00:00Z")
        ride("3kc", carol, sport = "run")
        match()
        assertEquals(emptySet(), links())

        // Grouping off: carol's ride, on time and in place, isn't linked either.
        grouping(carol, GroupMode.OFF)
        ride("3kd", carol)
        match()
        assertEquals(emptySet(), links())
    }

    @Test
    fun aLinkGoesWithItsAnswerTheEventItsCancellationAndTheMembership() {
        seedClub()
        for (did in listOf(alice, bob)) grouping(did)
        event()
        rsvp(alice)
        rsvp(bob)
        ride("3ka", alice)
        ride("3kb", bob, east = 20.0)
        match()
        assertEquals(2, links().size)

        rsvp(bob, status = CalendarRsvpStatus.NOT_GOING)
        assertEquals(setOf(eventUri() to activityUri("3ka", alice)), links())

        event(status = CalendarEventStatus.CANCELLED)
        match()
        assertEquals(emptySet(), links(), "a cancelled event links nothing")
        event()
        match()
        assertEquals(1, links().size)

        transaction(db) { setConfirmation(club, Did(alice), "3m2", present = false, now = now) }
        assertEquals(emptySet(), links(), "leaving the club drops their links")

        transaction(db) { setConfirmation(club, Did(alice), "3m3", present = true, now = now) }
        rsvp(alice)
        match()
        assertEquals(1, links().size)
        remove(alice, Nsid.FEED_ACTIVITY, "3ka")
        assertEquals(emptySet(), links(), "the activity's delete drops it")

        ride("3ka", alice)
        match()
        assertEquals(1, links().size)
        transaction(db) { deleteClubEvent(club, "3e1") }
        assertEquals(emptySet(), links())
    }

    @Test
    fun whoWentShowsMembersOnlyTheRidesTheyMaySee() = testApplication {
        application { appView(config, db, verifier) }
        seedClub()
        for (did in listOf(alice, bob)) grouping(did)
        event()
        rsvp(alice)
        rsvp(bob)
        ride("3ka", alice)
        ride("3kb", bob, east = 20.0, tier = Visibility.FOLLOWERS)
        match()
        assertEquals(2, links().size)

        assertEquals(listOf(activityUri("3ka", alice)), client.whoWent(carol), "carol doesn't follow bob")
        follow(carol, bob)
        assertEquals(setOf(activityUri("3ka", alice), activityUri("3kb", bob)), client.whoWent(carol).toSet())
        block(bob, carol)
        assertEquals(listOf(activityUri("3ka", alice)), client.whoWent(carol), "a block hides it")

        val shown = client.xrpcOk(GetActivity.method, mapOf("uri" to activityUri("3ka", alice)), carol).activity.clubEvent
        assertEquals(eventUri(), shown?.uri?.value)
        assertEquals("Lone Peak Riders", shown?.clubName)

        // Someone outside the club sees neither who went nor the link.
        transaction(db) { ClubMembers.deleteWhere { (clubDid eq CLUB) and (memberDid eq carol) } }
        assertNull(client.xrpcOk(GetActivity.method, mapOf("uri" to activityUri("3ka", alice)), carol).activity.clubEvent)
    }

    private companion object {
        const val CLUB = "did:plc:club"
        const val POLICY = "com.atproto.space.policy"
        const val CID = "bafyreihwzzyxpay7qndclffr6usq5te3of4fra7yucklue2b5ckxhq7aeq"
    }
}
