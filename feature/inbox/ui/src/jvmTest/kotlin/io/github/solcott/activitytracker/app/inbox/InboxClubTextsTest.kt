package io.github.solcott.activitytracker.app.inbox

import io.github.solcott.activitytracker.app.club.ClubEventTexts
import io.github.solcott.activitytracker.app.club.fakeClub
import io.github.solcott.activitytracker.app.fixtures.Fixed
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.DateText
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.allPluralStringResources
import io.github.solcott.activitytracker.composeApp.resources.allStringResources
import io.github.solcott.activitytracker.lexicon.app.ClubEventChange
import io.github.solcott.activitytracker.lexicon.app.ClubEventUpdate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone

/** What Your clubs says (clubs/club-updates): each change, a series, the event's own clock, and that every string it names exists. */
class InboxClubTextsTest {
    private val denver = TimeZone.of("America/Denver")
    private val saturday = Instant.parse("2026-06-06T12:30:00Z")
    private val update =
        InboxSamples.yourClubs.updates
            .first()
            .copy(name = "Saturday dawn patrol", startsAt = saturday, endsAt = saturday + 2.hours, moreDates = null, isNew = null)
    private val club = AppText.written("Lone Peak Riders")
    private val time = AppText.Time(saturday.epochSeconds, -6 * 60)

    private fun on(change: String) = update.copy(change = change)

    private fun starts(update: ClubEventUpdate, now: Instant = Fixed.NOW, zone: TimeZone = denver) =
        InboxClubTexts.starts(update, now, zone)

    private fun pair(day: AppText, time: AppText) = AppText.named("text_list_pair", day, time)

    @Test
    fun eachChangeSaysWhatHappenedWithItsBadge() {
        assertEquals(AppText.named("inbox_event_cancelled", club), InboxClubTexts.what(on(ClubEventChange.CANCELLED)))
        assertEquals(AppText.named("inbox_event_time", club), InboxClubTexts.what(on(ClubEventChange.TIME)))
        assertEquals(AppText.named("inbox_event_off_waitlist", club), InboxClubTexts.what(on(ClubEventChange.OFF_WAITLIST)))
        assertEquals(ClubEventTexts.cancelledMark, InboxClubTexts.status(on(ClubEventChange.CANCELLED)))
        assertEquals(ClubEventTexts.timeChangedMark, InboxClubTexts.status(on(ClubEventChange.TIME)))
        assertNull(InboxClubTexts.status(on(ClubEventChange.OFF_WAITLIST)))
        assertEquals(ClubEventTexts.youreGoing, InboxClubTexts.answer(on(ClubEventChange.OFF_WAITLIST)))
        assertNull(InboxClubTexts.answer(on(ClubEventChange.CANCELLED)))
        assertEquals(LabelText.unknownAccount, InboxClubTexts.club(update.copy(clubName = "handle.invalid")))
    }

    @Test
    fun aDayWithinTheWeekIsItsWeekdayAndALaterOneHasItsDate() {
        assertEquals(pair(DateText.weekdayShort(6), time), starts(update))
        assertEquals(
            AppText.dotted(AppText.written("Saturday dawn patrol"), pair(DateText.weekdayShort(6), time)),
            InboxClubTexts.line(update, Fixed.NOW, denver),
        )
        val next = update.copy(startsAt = saturday + 7.days)
        val nextTime = AppText.Time(next.startsAt.epochSeconds, -6 * 60)
        assertEquals(pair(DateText.weekdayDate(LocalDate(2026, 6, 13)), nextTime), starts(next))
        // Under way: it began yesterday, so its weekday alone would read as the one ahead.
        assertEquals(pair(DateText.weekdayDate(LocalDate(2026, 6, 6)), time), starts(update, now = saturday + 1.days))
    }

    @Test
    fun aTimeIsTheEventsOwnAndNamesItsZoneToWhoeverIsElsewhere() {
        val zoned = AppText.named("club_event_time_zone", time, AppText.Zone("America/Denver", saturday.epochSeconds))
        assertEquals(pair(DateText.weekdayShort(6), zoned), starts(update, zone = TimeZone.of("Asia/Tokyo")))
        assertEquals(pair(DateText.weekdayShort(6), time), starts(update, zone = TimeZone.of("America/Boise")), "the same clock")
    }

    @Test
    fun severalDatesNameTheSoonestAndHowManyMore() {
        val soonest = pair(DateText.weekdayShort(6), time)
        fun more(count: Int) = AppText.Plural("inbox_event_more_dates", count, persistentListOf(soonest, AppText.whole(count)))
        assertEquals(more(1), starts(update.copy(moreDates = 1)))
        assertEquals(more(4), starts(update.copy(moreDates = 4)))
        assertEquals(soonest, starts(update.copy(moreDates = 0)))
    }

    @Test
    fun aRowReadsAsOnePhraseBeginningWithNew() {
        val name = AppText.written("Saturday dawn patrol")
        val starts = starts(update)
        val off = on(ClubEventChange.OFF_WAITLIST)
        assertEquals(
            AppText.joined(listOf(InboxClubTexts.what(off), name, starts, ClubEventTexts.youreGoing)),
            InboxClubTexts.spoken(off, Fixed.NOW, denver),
        )
        val new = AppText.named("inbox_new_row", InboxClubTexts.what(update))
        assertEquals(AppText.joined(listOf(new, name, starts)), InboxClubTexts.spoken(update.copy(isNew = true), Fixed.NOW, denver))
    }

    @Test
    fun cardsAndRowsFoldTogetherCardsFirst() {
        val clubs =
            InboxClubs(
                approved = List(2) { fakeClub("did:plc:c$it") }.toImmutableList(),
                updates = List(3) { update.copy(name = "Ride $it") }.toImmutableList(),
            )
        assertEquals(2 to 1, clubs.approvedShown(open = false).size to clubs.updatesShown(open = false).size)
        assertEquals(2 to 3, clubs.approvedShown(open = true).size to clubs.updatesShown(open = true).size)
        val cards = clubs.copy(approved = List(4) { fakeClub("did:plc:c$it") }.toImmutableList())
        assertEquals(3 to 0, cards.approvedShown(open = false).size to cards.updatesShown(open = false).size)
    }

    @Test
    fun everyNameItChoosesHasItsString() {
        val texts =
            ClubEventChange.all.flatMap { change ->
                val row = on(change).copy(moreDates = 2, isNew = true)
                val away = TimeZone.of("Asia/Tokyo")
                listOfNotNull(
                    InboxClubTexts.spoken(row, Fixed.NOW, away),
                    InboxClubTexts.line(row, Fixed.NOW, away),
                    InboxClubTexts.status(row)?.text,
                )
            } + listOf(InboxClubTexts.title, InboxClubTexts.approved, InboxClubTexts.open)
        val missing = texts.flatMap(::names).distinct().filterNot { it in Res.allStringResources || it in Res.allPluralStringResources }
        assertTrue(missing.isEmpty(), "No string for $missing")
    }

    private fun names(text: AppText): List<String> =
        when (text) {
            is AppText.Named -> listOf(text.name) + text.args.flatMap(::names)
            is AppText.Plural -> listOf(text.name) + text.args.flatMap(::names)
            else -> emptyList()
        }
}
