package io.github.solcott.activitytracker.data.clubs

import io.github.solcott.activitytracker.atproto.AtprotoConfig
import io.github.solcott.activitytracker.atproto.OAuthClientConfig
import io.github.solcott.activitytracker.atproto.xrpc.createHttpClient
import io.github.solcott.activitytracker.data.appLoopback
import io.github.solcott.activitytracker.data.clubs.ClubEventsLiveTest.Companion.HOST
import io.github.solcott.activitytracker.data.clubs.ClubEventsLiveTest.Companion.MEET_LAT_E7
import io.github.solcott.activitytracker.data.clubs.ClubEventsLiveTest.Companion.MEET_LNG_E7
import io.github.solcott.activitytracker.data.clubs.ClubEventsLiveTest.Companion.PDS
import io.github.solcott.activitytracker.data.clubs.ClubEventsLiveTest.Companion.PLC
import io.github.solcott.activitytracker.data.clubs.ClubEventsLiveTest.Companion.REDIRECT
import io.github.solcott.activitytracker.data.clubs.ClubEventsLiveTest.Companion.ZONE
import io.github.solcott.activitytracker.data.clubs.ClubEventsLiveTest.Companion.draft
import io.github.solcott.activitytracker.data.clubs.ClubEventsLiveTest.Companion.eventuallyNotNull
import io.github.solcott.activitytracker.data.clubs.ClubEventsLiveTest.Companion.field
import io.github.solcott.activitytracker.data.clubs.ClubEventsLiveTest.Live
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.ClubEventChange
import io.github.solcott.activitytracker.lexicon.app.ClubEventKind
import io.github.solcott.activitytracker.lexicon.app.ClubEventUpdate
import io.github.solcott.activitytracker.lexicon.app.ClubEventView
import io.github.solcott.activitytracker.lexicon.app.GetUnreadCount
import io.github.solcott.activitytracker.lexicon.app.ListNotifications
import io.github.solcott.activitytracker.lexicon.app.NotificationClubs
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

/**
 * What clubs tell a member in their Inbox, end to end on the local stack (clubs/club-updates): in a club of three with an event capped at
 * 1, a place opens for the member who waits; an event is cancelled; a weekly series is moved from its second date on; and another club
 * approves their request. The member's list and count are read after each, the club's own organiser is told nothing, and what is left is
 * there to be looked at in the apps.
 *
 * Skipped unless `CLUB_UPDATES_LIVE` names three local accounts (the member, another member, the clubs' founder); the rest as for
 * [ClubEventsLiveTest].
 */
class ClubUpdatesLiveTest {
    @Test
    @Suppress("LongMethod") // One walk through the whole flow.
    fun updatesEndToEnd() {
        val names = System.getenv("CLUB_UPDATES_LIVE")?.split(',')?.map { it.trim() } ?: return
        val password = checkNotNull(System.getenv("TEST_ACCOUNT_PASSWORD")) { "TEST_ACCOUNT_PASSWORD signs the accounts in" }
        val appViewUrl = System.getenv("CLUB_EVENTS_APPVIEW") ?: "http://localhost:8081"
        runBlocking {
            withTimeout(20.minutes) {
                val http = createHttpClient()
                val appViewDid = field(http, "$appViewUrl/.well-known/did.json", "id")
                val config = AtprotoConfig(PLC, PDS, appViewUrl, appViewDid, OAuthClientConfig.appLoopback(REDIRECT), groupHostUrl = HOST)
                val (member, other, founder) = names.map { Live.signIn(http, config, it, password) }
                val stamp = Clock.System.now().epochSeconds
                val started = Clock.System.now()

                val club = founder.clubs.create(draft("up$stamp.clubs.test", public = true))
                for (joining in listOf(member, other)) {
                    joining.clubs.requestJoin(club)
                    founder.clubs.approve(club, joining.did)
                    joining.clubs.confirm(club)
                }
                val tomorrow = Instant.fromEpochSeconds(started.epochSeconds / HOUR * HOUR) + 30.hours

                // A place opens.
                val capped = founder.make(club, event("Saturday dawn patrol", tomorrow).copy(cap = 1))
                other.answer(capped, RsvpAnswer.GOING)
                eventuallyNotNull { founder.event(capped.uri)?.takeIf { it.event.goingCount == 1 } }
                member.answer(capped, RsvpAnswer.GOING)
                eventuallyNotNull { member.event(capped.uri)?.takeIf { it.event.viewer?.waitlistPlace == 1 } }
                assertEquals(emptyList(), member.told(club), "nobody is told that they wait")
                other.answer(capped, RsvpAnswer.NOT_GOING)
                assertEquals(listOf("Saturday dawn patrol offWaitlist"), member.awaitTold(club, 1))

                // An event is cancelled.
                val cancelled = founder.make(club, event("Moab weekend", tomorrow + 48.hours))
                member.answer(cancelled, RsvpAnswer.MAYBE)
                eventuallyNotNull { member.event(cancelled.uri)?.takeIf { it.event.viewer?.rsvp != null } }
                founder.events.cancel(cancelled)
                founder.nudge(club)
                assertEquals(listOf("Moab weekend cancelled", "Saturday dawn patrol offWaitlist"), member.awaitTold(club, 2))

                // This date of a series and those after it move.
                val weekly = event("Tuesday night ride", tomorrow + 3.hours)
                val first = founder.make(club, weekly.copy(weekly = true))
                val series = assertNotNull(first.seriesId)
                val dates = eventuallyNotNull { founder.seriesDates(club, series)?.takeIf { it.size == ClubEventDraft.SERIES_WEEKS } }
                dates.take(ANSWERED).forEach { member.answer(it, RsvpAnswer.GOING) }
                val going = eventuallyNotNull {
                    founder.seriesDates(club, series)?.takeIf { all -> all.count { it.goingCount > 0 } == ANSWERED }
                }
                founder.events.save(club, weekly.copy(startsAt = going[1].startsAt + 1.hours), going[1], SeriesScope.THIS_AND_FOLLOWING)
                founder.nudge(club)
                val moved = eventuallyNotNull {
                    member.clubsTold()?.updates?.firstOrNull { it.club == club && it.change == ClubEventChange.TIME && it.moreDates == 1 }
                }
                assertEquals(going[1].uri, moved.uri, "the soonest that moved, not the first date")
                assertEquals(going[1].startsAt + 1.hours, moved.startsAt)
                assertEquals(3, member.told(club).size)

                // Another club approves their request.
                val before = member.unread().waitingClubs ?: 0
                val second = founder.clubs.create(draft("upb$stamp.clubs.test", public = true))
                member.clubs.requestJoin(second)
                founder.clubs.approve(second, member.did)
                founder.nudge(second)
                eventuallyNotNull { member.clubsTold()?.takeIf { told -> told.approved.any { it.did == second } } }
                assertEquals(before + 1, member.unread().waitingClubs)

                assertEquals(emptyList(), founder.told(club), "who isn't going is told nothing")
                assertEquals(emptyList(), other.told(club), "and who gave up the place isn't either")
                println("PASS: ${names.first()} is told ${member.told(club)} by $club and approved by $second")
            }
        }
    }

    private fun event(name: String, startsAt: Instant) =
        ClubEventDraft(
            name = name,
            description = "",
            kind = ClubEventKind.WORKOUT,
            sportGroup = SegmentSportGroup.RIDE,
            startsAt = startsAt,
            duration = 2.hours,
            timeZone = ZONE,
            meetingPoint = MeetingPointDraft(MEET_LAT_E7, MEET_LNG_E7, "Trailhead lot"),
        )

    private suspend fun Live.make(club: Did, draft: ClubEventDraft): ClubEventView {
        val uri = events.save(club, draft)
        nudge(club)
        return eventuallyNotNull { event(uri) }.event
    }

    private suspend fun Live.answer(event: ClubEventView, answer: RsvpAnswer) {
        events.rsvp(event, answer, null)
        nudge(event.club)
    }

    private suspend fun Live.clubsTold(): NotificationClubs? =
        clients.appView.query(ListNotifications.method, ListNotifications.Params()).clubs

    private suspend fun Live.unread(): GetUnreadCount.Output = clients.appView.query(GetUnreadCount.method, GetUnreadCount.Params())

    private suspend fun Live.told(club: Did): List<String> = clubsTold()?.updates.orEmpty().filter { it.club == club }.map { it.said() }

    private suspend fun Live.awaitTold(club: Did, count: Int): List<String> = eventuallyNotNull {
        told(club).takeIf { it.size == count }
    }

    private fun ClubEventUpdate.said() = "$name $change"

    private companion object {
        const val HOUR = 3_600L
        const val ANSWERED = 3
    }
}
