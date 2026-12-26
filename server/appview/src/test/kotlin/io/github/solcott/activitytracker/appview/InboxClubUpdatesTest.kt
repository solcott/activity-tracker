package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.api.AvatarUrls
import io.github.solcott.activitytracker.appview.api.ClubImageUrls
import io.github.solcott.activitytracker.appview.api.ClubViews
import io.github.solcott.activitytracker.appview.api.InboxClubUpdates
import io.github.solcott.activitytracker.appview.api.LabelSources
import io.github.solcott.activitytracker.appview.db.Clubs
import io.github.solcott.activitytracker.appview.index.deleteClubEvent
import io.github.solcott.activitytracker.appview.index.deleteClubRecord
import io.github.solcott.activitytracker.appview.index.setConfirmation
import io.github.solcott.activitytracker.appview.index.upsertClubRecord
import io.github.solcott.activitytracker.lexicon.ClientFeatures
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.AthleteSpace
import io.github.solcott.activitytracker.lexicon.app.ClubAccess
import io.github.solcott.activitytracker.lexicon.app.ClubEventUpdate
import io.github.solcott.activitytracker.lexicon.app.GetUnreadCount
import io.github.solcott.activitytracker.lexicon.app.ListNotifications
import io.github.solcott.activitytracker.lexicon.app.NotificationClubs
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import io.github.solcott.activitytracker.lexicon.community.CalendarEventStatus
import io.github.solcott.activitytracker.lexicon.community.CalendarRsvpStatus
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update

/** What an athlete's clubs tell them in their Inbox (clubs/club-updates), as it is listed and counted. */
class InboxClubUpdatesTest : ClubEventFixture() {
    private val members = SpaceUri.of(club, Nsid.ATGRP_MEMBERS, "self")
    private val everything = ClientFeatures.supported.joinToString(",")

    private suspend fun HttpClient.ask(nsid: String, viewer: String, features: String, query: Map<String, String>): String =
        get("/xrpc/$nsid") {
                header(HttpHeaders.Authorization, "Bearer ${keys.getValue(viewer).serviceJwt(viewer, service, nsid)}")
                header(ClientFeatures.HEADER, features)
                query.forEach { (name, value) -> parameter(name, value) }
            }
            .bodyAsText()

    private fun page(viewer: String, features: String = everything, vararg query: Pair<String, String>): ListNotifications.Output = served {
        decode(ask(Nsid.NOTIFICATION_LIST_NOTIFICATIONS, viewer, features, query.toMap()), ListNotifications.Output.serializer())
    }

    private fun count(viewer: String, features: String = everything, vararg query: Pair<String, String>): GetUnreadCount.Output = served {
        decode(ask(Nsid.NOTIFICATION_GET_UNREAD_COUNT, viewer, features, query.toMap()), GetUnreadCount.Output.serializer())
    }

    private fun <T : Any> served(block: suspend HttpClient.() -> T): T {
        lateinit var result: T
        testApplication {
            application { appView(config, db, verifier, clock = clock) }
            startApplication()
            // The AppView trusts its configuration's labelers as it starts.
            LabelSources.trusted = listOf(LABELER)
            result = client.block()
        }
        return result
    }

    /** What [viewer]'s clubs tell them, which the count agrees with. */
    private fun clubs(viewer: String): NotificationClubs? {
        val listed = page(viewer).clubs
        val counted = count(viewer)
        assertEquals(listed?.updates.orEmpty().count { it.isNew == true }, counted.count, "the count and the list")
        assertEquals(listed?.approved?.size?.takeIf { it > 0 }, counted.waitingClubs)
        assertEquals(true.takeIf { listed != null }, counted.any)
        return listed
    }

    private fun updates(viewer: String): List<ClubEventUpdate> = clubs(viewer)?.updates.orEmpty()

    /** Each update as its change, its event and how many more dates: `cancelled 3ride+4`. */
    private fun told(viewer: String): List<String> =
        updates(viewer).map { update ->
            "${update.change} ${update.uri.rkey}${update.moreDates?.let { "+$it" }.orEmpty()}"
        }

    private fun approved(viewer: String): List<String> = clubs(viewer)?.approved.orEmpty().map { it.displayName }

    /** A ride tomorrow that bob is going to and dave may be. */
    private fun ride() {
        riders(more = listOf(carol))
        event(RIDE, hoursIn = 24, name = "Dawn patrol")
        rsvp(bob, RIDE)
        rsvp(DAVE, RIDE, CalendarRsvpStatus.INTERESTED)
    }

    private fun cancel(rkey: String = RIDE, hoursIn: Int = 24, at: Long = now) =
        event(rkey, hoursIn, name = "Dawn patrol", status = CalendarEventStatus.CANCELLED, at = at)

    /** The club writes [member] a membership that they haven't confirmed. */
    private fun approve(member: String) =
        transaction(db) {
            upsertClubRecord(
                members,
                Nsid.ATGRP_MEMBERSHIP,
                member,
                json("""{"${'$'}type":"org.atgrp.membership","roles":["member"],"createdAt":"2026-10-14T07:00:00Z"}"""),
                now,
            )
        }

    private fun confirm(member: String, present: Boolean = true) =
        transaction(db) { setConfirmation(club, Did(member), "3m9", present = present, now = now) }

    // ---------------------------------------------------------------- Event updates

    @Test
    fun aCancelledEventIsToldToThoseGoingAndMaybe() {
        ride()
        details(RIDE)
        cancel()
        val update = updates(bob).single()
        assertEquals("cancelled", update.change)
        assertEquals("Lone Peak Riders", update.clubName)
        assertEquals(CLUB, update.club.value)
        assertEquals("Dawn patrol", update.name)
        assertEquals(clock.now + 24.hours, update.startsAt)
        assertEquals(clock.now + 26.hours, update.endsAt)
        assertEquals("America/Denver", update.timeZone)
        assertEquals(true, update.isNew)
        assertNull(update.moreDates)
        assertEquals(listOf("cancelled $RIDE"), told(DAVE))
        assertNull(clubs(carol), "never answered")
        assertNull(clubs(alice), "the organiser")
    }

    @Test
    fun aMovedEventIsToldWithItsNewTime() {
        ride()
        event(RIDE, hoursIn = 25)
        val update = updates(bob).single()
        assertEquals("time" to clock.now + 25.hours, update.change to update.startsAt)
        assertEquals("UTC", update.timeZone, "with no details")
        rsvp(carol, RIDE)
        assertEquals(emptyList(), told(carol), "answered after the change")
    }

    @Test
    fun anUpdateGoesWithTheAnswerAndTheMembership() {
        ride()
        cancel()
        rsvp(DAVE, RIDE, CalendarRsvpStatus.NOT_GOING)
        assertEquals(emptyList(), told(DAVE))
        rsvp(DAVE, RIDE)
        assertEquals(listOf("cancelled $RIDE"), told(DAVE), "and is back with it")
        confirm(bob, present = false)
        assertEquals(emptyList(), told(bob))
        assertTrue(clubLabel(members, "3ban", DAVE, "banned"))
        assertNull(clubs(DAVE), "banned")
    }

    @Test
    fun aCancellationTakenBackIsNotTold() {
        ride()
        cancel()
        event(RIDE, hoursIn = 24, name = "Dawn patrol")
        assertEquals(emptyList(), told(bob))
        cancel(at = now + 1_000)
        assertEquals(listOf("cancelled $RIDE"), told(bob), "cancelled again")
    }

    @Test
    fun movedThenCancelledIsOneNewRow() {
        ride()
        event(RIDE, hoursIn = 25)
        val seen = Instant.fromEpochMilliseconds(now + 500).toString()
        cancel(hoursIn = 25, at = now + 1_000)
        assertEquals(listOf("cancelled $RIDE"), told(bob))
        assertEquals(now + 1_000, updates(bob).single().at.toEpochMilliseconds())
        assertEquals(true, page(bob, query = arrayOf("seenAt" to seen)).clubs!!.updates.single().isNew)
    }

    @Test
    fun anUpdateStaysUntilTheEventIsOverSeenOrNot() {
        ride()
        cancel()
        val seen = arrayOf("seenAt" to Instant.fromEpochMilliseconds(now + 1).toString())
        assertNull(page(bob, query = seen).clubs!!.updates.single().isNew)
        val counted = count(bob, query = seen)
        assertEquals(0 to true, counted.count to counted.any)

        val start = clock.now
        clock.now = start + 25.hours
        assertEquals(1, page(bob).clubs?.updates?.size, "under way")
        clock.now = start + 26.hours
        assertNull(page(bob).clubs, "over")
        assertNull(count(bob).any)
    }

    @Test
    fun anUpdateGoesWithTheEventAndWithWhatHidesIt() {
        ride()
        cancel()
        assertTrue(clubLabel(events, "3l1", inSpace(events, CLUB, Nsid.CALENDAR_EVENT, RIDE), "!takedown"))
        assertNull(clubs(bob), "the club took it down")
        transaction(db) { deleteClubRecord(events, Nsid.LABEL_RECORD, "3l1", now) }
        assertEquals(1, updates(bob).size)
        label(CLUB, "!takedown")
        assertNull(clubs(bob), "the club is taken down")
        applyTestLabel(db, LABELER, CLUB, "!takedown", seq = 2, cts = "2026-10-22T10:00:00Z", extra = labelExtras(neg = true))
        transaction(db) { deleteClubEvent(club, RIDE) }
        assertNull(clubs(bob), "deleted")
    }

    @Test
    fun aClubInABlockTellsNothing() {
        ride()
        cancel()
        block(CLUB, bob)
        assertNull(clubs(bob))
    }

    /** Each statement of the page's transaction sees what is committed by then. */
    @Test
    fun aClubGoneWhileThePageIsReadDoesntFailIt() {
        ride()
        cancel()
        val images = ClubImageUrls("https://appview.test")
        val views = ClubViews(db, AvatarUrls("https://appview.test"), images, Did(service))
        transaction(db) {
            val told = InboxClubUpdates(this, Did(bob), views, images, now)
            assertEquals(1, told.updates.size)
            Clubs.update({ Clubs.did eq CLUB }) { it[access] = ClubAccess.LIMITED }
            assertEquals(listOf("Lone Peak Riders"), told.served(seen = 0)?.updates?.map { it.clubName })
        }
    }

    @Test
    fun aPrivateClubTellsItsMembers() {
        riders(metaPublic = false)
        event(RIDE, hoursIn = 24)
        rsvp(bob, RIDE)
        cancel()
        assertEquals("Lone Peak Riders", updates(bob).single().clubName)
    }

    @Test
    fun comingOffTheWaitlistIsToldWhileTheyHaveAPlace() {
        riders(more = listOf(carol))
        event(RIDE, hoursIn = 24)
        details(RIDE, cap = 1)
        listOf(alice, bob, carol).forEachIndexed { i, member -> rsvp(member, RIDE, at = now + i) }
        assertNull(clubs(bob), "waiting")
        rsvp(alice, RIDE, CalendarRsvpStatus.NOT_GOING)
        assertEquals(listOf("offWaitlist $RIDE"), told(bob))
        assertNull(clubs(carol), "still waits")
        rsvp(alice, RIDE)
        assertEquals(emptyList(), told(bob), "alice's place was first, so bob waits again")
        details(RIDE, cap = 5)
        assertEquals(listOf("offWaitlist $RIDE"), told(bob))
        assertEquals(listOf("offWaitlist $RIDE"), told(carol))
    }

    // ---------------------------------------------------------------- Series

    /** A weekly ride's [dates], all of one series, that bob is going to. */
    private fun series(vararg dates: String) {
        riders()
        dates.forEachIndexed { week, rkey ->
            event(rkey, hoursIn = 24 + week * WEEK)
            details(rkey, seriesId = "3series", cap = 1)
            rsvp(bob, rkey)
        }
    }

    @Test
    fun aSeriesCancelledFromADateIsOneRow() {
        val dates = arrayOf("3w1", "3w2", "3w3", "3w4", "3w5")
        series(*dates)
        // The latest date first: the row is the soonest's, and its place the last one's.
        dates.indices.reversed().forEach { week -> cancel(dates[week], hoursIn = 24 + week * WEEK, at = now + 10 - week) }
        assertEquals(listOf("cancelled 3w1+4"), told(bob))
        assertEquals(now + 10, updates(bob).single().at.toEpochMilliseconds())
        assertEquals(1, count(bob).count)

        // The soonest date passes, or the athlete says no to one: the rest stay.
        rsvp(bob, "3w3", CalendarRsvpStatus.NOT_GOING)
        clock.now += 27.hours
        assertEquals(listOf("cancelled 3w2+2"), page(bob).clubs!!.updates.map { "${it.change} ${it.uri.rkey}+${it.moreDates}" })
    }

    @Test
    fun aSeriesHasARowForEachKindOfChange() {
        series("3w1", "3w2", "3w3")
        cancel("3w1", at = now + 1)
        event("3w2", hoursIn = 25 + WEEK, at = now + 2)
        event("3w3", hoursIn = 25 + 2 * WEEK, at = now + 3)
        assertEquals(listOf("time 3w2+1", "cancelled 3w1"), told(bob))
    }

    @Test
    fun placesInASeriesAreARowEach() {
        series("3w1", "3w2")
        listOf("3w1", "3w2").forEachIndexed { i, rkey -> rsvp(DAVE, rkey, at = now + 1 + i) }
        listOf("3w1", "3w2").forEachIndexed { i, rkey -> rsvp(bob, rkey, CalendarRsvpStatus.NOT_GOING, at = now + 5 + i) }
        assertEquals(listOf("offWaitlist 3w2", "offWaitlist 3w1"), told(DAVE))
    }

    // ---------------------------------------------------------------- Approved requests

    @Test
    fun anApprovedRequestWaitsUntilConfirmed() {
        riders()
        approve(carol)
        assertEquals(listOf("Lone Peak Riders"), approved(carol))
        assertEquals(true, clubs(carol)!!.approved.single().viewer?.unconfirmed)
        val later = arrayOf("seenAt" to Instant.fromEpochMilliseconds(now + 1).toString())
        assertEquals(1, count(carol, query = later).waitingClubs, "seen or not")
        assertEquals(0, count(carol).count, "it waits, and isn't new")
        confirm(carol)
        assertNull(clubs(carol), "confirmed, on this device or another")
    }

    @Test
    fun anApprovalGoesWhenTheClubRemovesOrBansThemOrIsTakenDown() {
        riders()
        approve(carol)
        assertTrue(clubLabel(members, "3ban", carol, "banned"))
        assertNull(clubs(carol))
        transaction(db) { deleteClubRecord(members, Nsid.LABEL_RECORD, "3ban", now) }
        assertEquals(1, approved(carol).size)
        label(CLUB, "!takedown")
        assertNull(clubs(carol))
        applyTestLabel(db, LABELER, CLUB, "!takedown", seq = 2, cts = "2026-10-22T10:00:00Z", extra = labelExtras(neg = true))
        transaction(db) { deleteClubRecord(members, Nsid.ATGRP_MEMBERSHIP, carol, now) }
        assertNull(clubs(carol))
    }

    // ---------------------------------------------------------------- Clients

    @Test
    fun aClientThatDoesNotShowThemIsToldNothing() {
        ride()
        cancel()
        approve(carol)
        val before = ClientFeatures.supported.filter { it != ClientFeatures.INBOX_CLUBS }.joinToString(",")
        for (viewer in listOf(bob, carol)) {
            assertNull(page(viewer, before).clubs)
            val counted = count(viewer, before)
            assertEquals(0, counted.count)
            assertNull(counted.any)
            assertNull(counted.waitingClubs)
        }
    }

    @Test
    fun onlyTheFirstPageHasThem() {
        ride()
        cancel()
        assertNotNull(page(bob).clubs)
        val cursor = "0::at://$bob/${Nsid.FEED_COMMENT}/3c1"
        assertNull(page(bob, query = arrayOf("cursor" to cursor)).clubs)
    }

    private fun block(author: String, subject: String) =
        selfWrite(
            space(author, AthleteSpace.INTERACTIONS),
            Nsid.GRAPH_BLOCK,
            subject,
            """{"${'$'}type":"${Nsid.GRAPH_BLOCK}","subject":"$subject","createdAt":"2026-10-01T09:00:00Z"}""",
        )

    private companion object {
        const val RIDE = "3ride"
        const val WEEK = 7 * 24
    }
}
