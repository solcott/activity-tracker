package io.github.solcott.activitytracker.app.inbox

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.club.ClubEventTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.app.ui.StatusMark
import io.github.solcott.activitytracker.data.clubs.ClubEventTimes
import io.github.solcott.activitytracker.lexicon.app.ClubEventChange
import io.github.solcott.activitytracker.lexicon.app.ClubEventUpdate
import io.github.solcott.activitytracker.lexicon.app.ClubViewBasic
import kotlin.time.Instant
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.TimeZone

/**
 * What the athlete's clubs tell them, the Inbox's Your clubs (clubs/club-updates): the clubs that approved their request to join, less
 * those they opened here, and the events of theirs that changed, newest first. An update's `isNew` is as the page opened, as Latest's are.
 */
@Immutable
data class InboxClubs(
    val approved: ImmutableList<ClubViewBasic> = persistentListOf(),
    val updates: ImmutableList<ClubEventUpdate> = persistentListOf(),
) {
    /** How many cards and rows the section has, which fold together ([InboxFold]). */
    val count: Int
        get() = approved.size + updates.size

    /** The cards that show, first in the section, [open] once the athlete asked for all of it. */
    fun approvedShown(open: Boolean): ImmutableList<ClubViewBasic> = approved.take(InboxFold.shown(count, open)).toImmutableList()

    /** The rows that show, in what room the cards leave. */
    fun updatesShown(open: Boolean): ImmutableList<ClubEventUpdate> =
        updates.take((InboxFold.shown(count, open) - approved.size).coerceAtLeast(0)).toImmutableList()
}

/** What Your clubs says, chosen here for the shared and the native UI (dev/shared-display-text). */
object InboxClubTexts {
    val title: AppText = AppText.named("inbox_your_clubs")

    /** What an approved request's card says under the club's row. */
    val approved: AppText = AppText.named("inbox_club_approved")

    /** Opens the club, which finishes joining it. */
    val open: AppText = AppText.named("inbox_club_open")

    /** What [update] is listed by: its event, which has one row. */
    fun id(update: ClubEventUpdate): String = update.uri.value

    /** The club, as [what] names it, which a row sets in semibold. */
    fun club(update: ClubEventUpdate): AppText = LabelText.name(update.clubName)

    /** What happened: "Lone Peak Riders cancelled an event", or "Lone Peak Riders: you're off the waitlist". */
    fun what(update: ClubEventUpdate): AppText =
        when (update.change) {
            ClubEventChange.CANCELLED -> AppText.named("inbox_event_cancelled", club(update))
            ClubEventChange.OFF_WAITLIST -> AppText.named("inbox_event_off_waitlist", club(update))
            else -> AppText.named("inbox_event_time", club(update))
        }

    /**
     * When the event starts, on its own clock, at [now] for a viewer in [zone]: "Sat, 6:30 AM", and for several dates of a series, the
     * soonest "and 4 more dates".
     */
    fun starts(update: ClubEventUpdate, now: Instant, zone: TimeZone): AppText {
        val starts = ClubEventTexts.startLine(update.startsAt, ClubEventTimes.zoneOf(update.timeZone), now, zone)
        val more = update.moreDates ?: 0
        return if (more > 0) AppText.Plural("inbox_event_more_dates", more, persistentListOf(starts, AppText.whole(more))) else starts
    }

    /** The muted line under it: "Saturday dawn patrol · Sat, 6:30 AM". */
    fun line(update: ClubEventUpdate, now: Instant, zone: TimeZone): AppText =
        AppText.dotted(AppText.written(update.name), starts(update, now, zone))

    /** The event page's own badge for the change; null off the waitlist, which says [answer] instead. */
    fun status(update: ClubEventUpdate): StatusMark? =
        when (update.change) {
            ClubEventChange.CANCELLED -> ClubEventTexts.cancelledMark
            ClubEventChange.OFF_WAITLIST -> null
            else -> ClubEventTexts.timeChangedMark
        }

    /** "You're going", for whoever came off the waitlist. */
    fun answer(update: ClubEventUpdate): AppText? = ClubEventTexts.youreGoing.takeIf { update.change == ClubEventChange.OFF_WAITLIST }

    /** What the whole row reads as: "New. Lone Peak Riders cancelled an event, Saturday dawn patrol, Sat, 6:30 AM". */
    fun spoken(update: ClubEventUpdate, now: Instant, zone: TimeZone): AppText {
        val what = what(update).let { if (update.isNew == true) AppText.named("inbox_new_row", it) else it }
        val rest = listOfNotNull(AppText.written(update.name), starts(update, now, zone), answer(update))
        return AppText.joined(listOf(what) + rest) ?: what
    }
}
