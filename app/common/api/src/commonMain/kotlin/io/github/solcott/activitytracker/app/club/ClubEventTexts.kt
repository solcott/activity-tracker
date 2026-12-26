package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.segment.SegmentTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.DateText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.app.ui.StatusKind
import io.github.solcott.activitytracker.app.ui.StatusMark
import io.github.solcott.activitytracker.data.clubs.ClubEventTimes
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.ClubEventKind
import io.github.solcott.activitytracker.lexicon.app.ClubEventView
import io.github.solcott.activitytracker.lexicon.app.PaceGroupView
import io.github.solcott.activitytracker.lexicon.app.RaceState
import io.github.solcott.activitytracker.lexicon.app.RaceView
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import io.github.solcott.activitytracker.lexicon.app.cancelled
import io.github.solcott.activitytracker.lexicon.app.full
import io.github.solcott.activitytracker.lexicon.app.of
import io.github.solcott.activitytracker.lexicon.app.rescheduled
import io.github.solcott.activitytracker.lexicon.community.CalendarRsvpStatus
import io.github.solcott.activitytracker.lexicon.community.of
import kotlin.time.Instant
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.number
import kotlinx.datetime.offsetAt
import kotlinx.datetime.toLocalDateTime

/** An event's date block: the weekday over the day number over the month, read aloud as one phrase ("Saturday, December 6"). */
@Immutable data class EventDateText(val weekday: AppText, val day: AppText, val month: AppText, val phrase: AppText)

/**
 * A club event's text (clubs/club-events), for the shared and the native UI: its date block, its time in its own zone and, when the
 * viewer's differs, in theirs, its badges, the viewer's answer and waitlist place, the series line, and the Events tab's own lines. Times
 * are [AppText.Time]s, which each UI formats on the device's 12- or 24-hour clock: in the event's zone with its offset, in the viewer's
 * with none.
 */
@Suppress("TooManyFunctions") // One per line an event card, its page or the Events tab shows, which both UIs ask by name.
object ClubEventTexts {
    /** Whether [event] was cancelled: the lexicon type's extension, which Swift can't read as a member of the event. */
    fun cancelled(event: ClubEventView): Boolean = event.cancelled

    /** The zone [event] is written in, UTC when it names none the device knows. */
    fun zone(event: ClubEventView): TimeZone = ClubEventTimes.zoneOf(event.timeZone)

    private fun local(event: ClubEventView): LocalDateTime = event.startsAt.toLocalDateTime(zone(event))

    /**
     * When something starts at [startsAt] on [zone]'s clock, on one line: "Sat, 6:30 AM", with its date when that isn't within the week
     * from [now] ("Sat, Dec 6, 6:30 AM"), and with its zone when [viewerZone]'s clock says another time ("Sat, 6:30 AM MST").
     */
    fun startLine(startsAt: Instant, zone: TimeZone, now: Instant, viewerZone: TimeZone): AppText {
        val date = startsAt.toLocalDateTime(zone).date
        val near = now.toLocalDateTime(zone).date.daysUntil(date) in 0 until DAYS_PER_WEEK
        val day = if (near) DateText.weekdayShort(date.dayOfWeek.isoDayNumber) else DateText.weekdayDate(date)
        val clock = AppText.Time(startsAt.epochSeconds, offsetMinutes(zone, startsAt))
        val time =
            if (viewerZone.offsetAt(startsAt) == zone.offsetAt(startsAt)) clock
            else AppText.named("club_event_time_zone", clock, AppText.Zone(zone.id, startsAt.epochSeconds))
        return AppText.named("text_list_pair", day, time)
    }

    private fun offsetMinutes(zone: TimeZone, at: Instant): Int = zone.offsetAt(at).totalSeconds / SECONDS_PER_MINUTE

    /** The date block for [event], on its own date in its own zone. */
    fun dateBlock(event: ClubEventView): EventDateText {
        val local = local(event)
        val weekday = local.dayOfWeek.isoDayNumber
        val month = local.month.number
        // A day is a label, not a quantity: never grouped (ui/number-format).
        val day = AppText.written(local.day.toString())
        return EventDateText(
            weekday = DateText.weekdayShort(weekday),
            day = day,
            month = DateText.monthShort(month),
            phrase = AppText.named("club_event_date_phrase", DateText.weekdayLong(local.date), AppText.named("month_long_$month"), day),
        )
    }

    /** "6:30 AM – 8:30 AM": [event]'s start and end on its own clock. */
    fun timeSpan(event: ClubEventView): AppText {
        val zone = zone(event)
        return AppText.range(
            AppText.Time(event.startsAt.epochSeconds, offsetMinutes(zone, event.startsAt)),
            AppText.Time(event.endsAt.epochSeconds, offsetMinutes(zone, event.endsAt)),
        )
    }

    /**
     * "Your time 8:30 AM – 10:30 AM": [event]'s span on the viewer's clock, when [viewerZone] is offset from the event's at its start; null
     * when they match.
     */
    fun ownTime(event: ClubEventView, viewerZone: TimeZone): AppText? =
        ownTimeSpan(event, viewerZone)?.let { AppText.named("club_event_own_time", it) }

    /** "Your time": [ownTime]'s label, which a native row lets wrap beside the one-line [ownTimeSpan]. */
    val ownTimeLabel: AppText = AppText.named("club_event_own_time_label")

    /** "8:30 AM – 10:30 AM": [ownTime]'s span alone, on the viewer's clock; null when [viewerZone] matches the event's. */
    fun ownTimeSpan(event: ClubEventView, viewerZone: TimeZone): AppText? {
        if (viewerZone.offsetAt(event.startsAt) == zone(event).offsetAt(event.startsAt)) return null
        return AppText.range(AppText.Time(event.startsAt.epochSeconds), AppText.Time(event.endsAt.epochSeconds))
    }

    /**
     * The event page's large date line: "Sat, Dec 6 · 6:30 AM – 8:30 AM MST", its zone named at the start so "Your time" has a clock to
     * differ from.
     */
    fun dateLine(event: ClubEventView): AppText {
        val block = dateBlock(event)
        val zoned = AppText.named("club_event_time_zone", timeSpan(event), AppText.Zone(zone(event).id, event.startsAt.epochSeconds))
        return AppText.named("club_event_date_line", block.weekday, block.month, block.day, zoned)
    }

    /** The badges under an event's name, in order: Cancelled, Time changed and Full; neutral, never violet or amber. */
    fun badges(event: ClubEventView): List<StatusMark> = buildList {
        if (event.cancelled) add(cancelledMark)
        if (event.rescheduled && !event.cancelled) add(timeChangedMark)
        if (event.full && !event.cancelled) add(StatusMark(AppText.named("club_event_full"), StatusKind.Full))
    }

    /**
     * A race's state at [now] (clubs/race-events): cancelled whatever its window when the AppView says so; else upcoming before its window,
     * live while it's open and results once it has closed, by the device's clock, so the words move on at the boundaries without a reload.
     * Without [now], the AppView's state, an unknown one read as upcoming.
     */
    fun raceState(race: RaceView, now: Instant?): String =
        when {
            race.state == RaceState.CANCELLED -> RaceState.CANCELLED
            now == null -> race.state.takeIf { it in RaceState.all } ?: RaceState.UPCOMING
            now < race.windowStart -> RaceState.UPCOMING
            now < race.windowEnd -> RaceState.LIVE
            else -> RaceState.RESULTS
        }

    /** "Race", the mark beside a race's name on its card and page; null for an event that isn't a race. */
    fun raceMark(event: ClubEventView): AppText? = race.takeIf { event.race != null }

    /** "Race", a race's mark. */
    val race: AppText = AppText.named("race_badge")

    /** "Live", a status badge on a race's card while it is open at [now]; null otherwise, and for an event that isn't a race. */
    fun liveMark(event: ClubEventView, now: Instant): StatusMark? =
        event.race
            ?.takeIf { !event.cancelled && raceState(it, now) == RaceState.LIVE }
            ?.let { StatusMark(AppText.named("race_live"), StatusKind.Live) }

    /** "Cancelled", the badge and a series date's mark. */
    val cancelled: AppText = AppText.named("club_event_cancelled")

    /** The Cancelled badge, and the Time changed one. */
    val cancelledMark: StatusMark = StatusMark(cancelled, StatusKind.Cancelled)

    val timeChangedMark: StatusMark = StatusMark(AppText.named("club_event_time_changed"), StatusKind.TimeChanged)

    /** "You're going", the viewer's answer while they have a place. */
    val youreGoing: AppText = AppText.named("club_event_answer_going")

    /**
     * The viewer's own answer as a small badge ("You're going", "Maybe", "Waitlist · #2"); null when they haven't answered Going or Maybe.
     */
    fun answerBadge(event: ClubEventView): AppText? {
        val viewer = event.viewer
        val place = viewer?.waitlistPlace
        return when {
            place != null -> waitlistPlace(place)
            viewer?.rsvp == null -> null
            else ->
                when (CalendarRsvpStatus.of(viewer.rsvp)) {
                    CalendarRsvpStatus.GOING -> youreGoing
                    CalendarRsvpStatus.INTERESTED -> AppText.named("club_event_answer_maybe")
                    else -> null
                }
        }
    }

    /**
     * The answer badge on [event]'s card ([answerBadge]), none on a [past] one's: an answer only matters while the event is ahead, so a
     * past card never says "You're going". Both cards ask it with the card's own past.
     */
    fun answerBadge(event: ClubEventView, past: Boolean): AppText? = if (past) null else answerBadge(event)

    /** "Waitlist · #2": where a Going answer past the cap stands, 1 being next. */
    fun waitlistPlace(place: Int): AppText = AppText.named("club_event_waitlist_place", AppText.whole(place))

    /** The Going figure's value, over [going]. */
    fun goingCount(event: ClubEventView): AppText = AppText.whole(event.goingCount)

    /** A pace group's Going figure's value, over [going]. */
    fun goingCount(group: PaceGroupView): AppText = AppText.whole(group.goingCount)

    /** The route section's heading: "Route", or with a name "Route · Canyon loop". */
    fun routeTitle(event: ClubEventView): AppText {
        val route = AppText.named("club_event_route")
        return event.route?.name?.let { AppText.dotted(route, AppText.written(it)) } ?: route
    }

    /** The Going figure's label. */
    val going: AppText = AppText.named("club_event_going_label")

    /** A series card's repeat line, "Every Tuesday", or null for a one-off. */
    fun seriesEvery(event: ClubEventView): AppText? {
        event.seriesId ?: return null
        return AppText.named("club_event_series_every", DateText.weekdayLong(local(event).date))
    }

    /** "7 more dates", the series card's link to its dates; null when no other date is listed. */
    fun moreDates(event: ClubEventView): AppText? = event.moreDates?.takeIf { it > 0 }?.let { AppText.count("club_event_series_more", it) }

    /** A `ClubEventKind`'s name. */
    fun kind(kind: String): AppText =
        AppText.named(
            when (ClubEventKind.of(kind)) {
                ClubEventKind.WORKDAY -> "club_event_kind_workday"
                ClubEventKind.SOCIAL -> "club_event_kind_social"
                else -> "club_event_kind_workout"
            },
        )

    /**
     * The image beside an event's kind for its sport group, by its drawable's name (one of `SportIconNames`' images): a bike for rides, a
     * paddler for paddling; null for an event with no sport.
     */
    fun sportIcon(sportGroup: String?): String? =
        when (sportGroup) {
            SegmentSportGroup.RIDE -> "directions_bike"
            SegmentSportGroup.RUN -> "directions_run"
            SegmentSportGroup.HIKE -> "hiking"
            SegmentSportGroup.SKI,
            SegmentSportGroup.ALPINE -> "downhill_skiing"
            SegmentSportGroup.NORDIC -> "nordic_walking"
            SegmentSportGroup.SLED -> "sledding"
            SegmentSportGroup.SNOWMOBILE -> "snowmobile"
            SegmentSportGroup.PADDLE -> "kayaking"
            SegmentSportGroup.MOTOR -> "sports_motorsports"
            else -> null
        }

    /** An event's kind with its sport: "Workout · Ride", the kind alone for an event with no sport, or a race's sport alone. */
    fun kindLine(event: ClubEventView): AppText {
        val kind = kind(event.kind)
        val sport = event.sportGroup ?: return kind
        val sportText = SegmentTexts.sportGroup(sport)
        return if (event.race != null) sportText else AppText.dotted(kind, sportText)
    }

    /** A pace group's pace in [units]: a speed for rides, a pace on foot; null for a group without one. */
    fun pace(group: PaceGroupView, sportGroup: String?, units: UnitSystem): AppText? {
        val mmPerSecond = group.pace?.takeIf { it > 0 } ?: return null
        return if (sportGroup == SegmentSportGroup.RIDE) StatText.speed(mmPerSecond.toLong(), units)
        else StatText.pace(mmPerSecond / MM_PER_M, 1, units)
    }

    /** The meeting point's label on the map. */
    val meetHere: AppText = AppText.named("club_event_meet_here")

    // The Events tab's lines.
    val upcoming: AppText = AppText.named("club_events_upcoming")
    val past: AppText = AppText.named("club_events_past")
    val newEvent: AppText = AppText.named("club_events_new")
    val empty: AppText = AppText.named("club_events_empty")
    val pastEmpty: AppText = AppText.named("club_events_past_empty")
    val off: AppText = AppText.named("club_events_off")
    val turnOnNote: AppText = AppText.named("club_events_turn_on_note")
    val turnOn: AppText = AppText.named("club_events_turn_on")
    val seriesDates: AppText = AppText.named("club_event_series_dates")
    val comingUp: AppText = AppText.named("club_event_coming_up")

    private const val SECONDS_PER_MINUTE = 60
    private const val DAYS_PER_WEEK = 7
    private const val MM_PER_M = 1000.0
}
