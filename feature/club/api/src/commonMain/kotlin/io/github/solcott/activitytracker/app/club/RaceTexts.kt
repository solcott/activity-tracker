package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.RouteMap
import io.github.solcott.activitytracker.app.boards.RowGap
import io.github.solcott.activitytracker.app.segment.BoardGapTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.DateText
import io.github.solcott.activitytracker.app.text.DurationText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.data.units.UnitFactors.MINUTES_PER_HOUR
import io.github.solcott.activitytracker.data.units.UnitFactors.SECONDS_PER_MINUTE
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.ClubEventView
import io.github.solcott.activitytracker.lexicon.app.ClubKind
import io.github.solcott.activitytracker.lexicon.app.ClubViewBasic
import io.github.solcott.activitytracker.lexicon.app.OrganizationKind
import io.github.solcott.activitytracker.lexicon.app.RaceFinish
import io.github.solcott.activitytracker.lexicon.app.RaceSegmentView
import io.github.solcott.activitytracker.lexicon.app.RaceState
import io.github.solcott.activitytracker.lexicon.app.RaceView
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.TrackMath
import kotlin.math.ceil
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.number
import kotlinx.datetime.offsetAt
import kotlinx.datetime.toLocalDateTime

/**
 * The band under a race's title (clubs/race-events, design 1A): its [state] (a [RaceState] value) and what it says, [title] in the band's
 * strong line and [line] muted under it. The words change at the window's boundaries by the clock the presenter ticks into the page's
 * state.
 */
@Immutable
data class RaceBand(val state: String, val title: AppText, val line: AppText?) {
    /** Whether the race is open for racing: the band takes the live tint. */
    val live: Boolean
        get() = state == RaceState.LIVE

    /** Whether the race was cancelled: the band is muted. */
    val cancelled: Boolean
        get() = state == RaceState.CANCELLED
}

/**
 * A race's course as one line for the map (clubs/race-events): its segments' lines joined in race order, broken (`polylineGaps`) where one
 * doesn't start where the one before ended, so a transfer between segments is never drawn as course; the start marker at the first
 * segment's start and the finish at the last one's end.
 */
@Immutable
data class RaceCourseLine(val polyline: String, val gaps: ImmutableList<Int>) {
    /** The course as the native map draws it, or null when it has fewer than two positions. */
    val routeMap: RouteMap?
        get() = RouteMap.of(polyline, gaps)
}

/**
 * What races say (clubs/race-events, segments/race-boards, dev/shared-display-text), for the shared and the native UI: the race page's
 * band, its Course and Results cards, the RSVP bar's results switch, the race board's notice, footnote and gap, and Edit event's Race card.
 */
@Suppress("TooManyFunctions") // One per line a race's page, board or form shows, which both UIs ask by name.
object RaceTexts {
    /** A race page's own date line, [line] named as the meet-up: "Meet-up: Sat, May 16 · 6:30 AM – 3:00 PM MDT". */
    fun meetUp(line: AppText): AppText = AppText.named("race_meet_up", line)

    /**
     * [event]'s band at [now], or null for an event that isn't a race: "Starts in 3 days" over when the course is open ([courseOpen]:
     * "Course open 7:00 AM – 2:00 PM MDT", the day left to the event's date line above it); "Live · 3 h 12 min left" over how many are
     * listed; "Results" over how many are listed; "Cancelled" over the window. Without [now], the AppView's state, and an upcoming race
     * says only when its course is open.
     */
    fun band(event: ClubEventView, now: Instant?): RaceBand? {
        val race = event.race ?: return null
        val state = ClubEventTexts.raceState(race, now)
        return when (state) {
            RaceState.CANCELLED -> RaceBand(state, ClubEventTexts.cancelled, windowLine(event, race))
            RaceState.LIVE ->
                RaceBand(state, now?.let { AppText.named("race_live_left", timeLeft(race.windowEnd - it)) } ?: live, listed(race))
            RaceState.RESULTS -> RaceBand(state, results, listed(race))
            else ->
                now?.let { RaceBand(state, AppText.named("race_starts_in", timeLeft(race.windowStart - it)), courseOpen(event, race)) }
                    ?: RaceBand(state, courseOpen(event, race), null)
        }
    }

    /**
     * How long until a boundary [left] away: whole days from a day ("3 days"), else hours and minutes ("3 h 12 min") or minutes ("12 min"),
     * rounded up so the last minute never reads as none.
     */
    fun timeLeft(left: Duration): AppText {
        if (left >= 1.days) return DurationText.approximate(left)
        val minutes = ceil(left.coerceAtLeast(Duration.ZERO) / 1.minutes).toInt().coerceAtLeast(1)
        return if (minutes >= MINUTES_PER_HOUR) DurationText.hoursMinutes(minutes) else DurationText.approximate(minutes.minutes)
    }

    /** "18 racers listed", or "No one listed yet": how many [race]'s board lists over every type, before filters. */
    fun listed(race: RaceView): AppText = AppText.countOrNull("race_listed", race.listedCount) ?: AppText.named("race_none_listed")

    /**
     * [race]'s window on [event]'s clock: "Sat, May 16 · 7:00 AM – 2:00 PM MDT" within a day, else "Sat, May 16, 7:00 AM – Sat, Jun 13,
     * 2:00 PM MDT", the zone named at the window's start.
     */
    fun windowLine(event: ClubEventView, race: RaceView): AppText {
        val zone = ClubEventTexts.zone(event)
        val start = race.windowStart.toLocalDateTime(zone)
        val end = race.windowEnd.toLocalDateTime(zone)
        fun time(at: Instant) = AppText.Time(at.epochSeconds, zone.offsetAt(at).totalSeconds / SECONDS_PER_MINUTE)
        fun day(local: LocalDateTime) =
            Triple(
                DateText.weekdayShort(local.dayOfWeek.isoDayNumber),
                DateText.monthShort(local.month.number),
                AppText.written("${local.day}"),
            )
        val named = AppText.Zone(zone.id, race.windowStart.epochSeconds)
        if (start.date == end.date) {
            val (weekday, month, dayNumber) = day(start)
            val span = AppText.named("club_event_time_zone", AppText.range(time(race.windowStart), time(race.windowEnd)), named)
            return AppText.named("club_event_date_line", weekday, month, dayNumber, span)
        }
        fun point(local: LocalDateTime, at: Instant): AppText {
            val (weekday, month, dayNumber) = day(local)
            return AppText.named("race_window_point", weekday, month, dayNumber, time(at))
        }
        return AppText.named("club_event_time_zone", AppText.range(point(start, race.windowStart), point(end, race.windowEnd)), named)
    }

    /**
     * When [race]'s course is open, for its upcoming band under the event's own date line: "Course open 7:00 AM – 2:00 PM MDT" when the
     * window opens and closes on the event's day, which that line already says; else with the days, "Course open Sat, May 16, 7:00 AM –
     * Sat, Jun 13, 2:00 PM MDT" ([windowLine]).
     */
    fun courseOpen(event: ClubEventView, race: RaceView): AppText {
        val zone = ClubEventTexts.zone(event)
        val day = event.startsAt.toLocalDateTime(zone).date
        if (race.windowStart.toLocalDateTime(zone).date != day || race.windowEnd.toLocalDateTime(zone).date != day) {
            return AppText.named("race_course_open", windowLine(event, race))
        }
        fun time(at: Instant) = AppText.Time(at.epochSeconds, zone.offsetAt(at).totalSeconds / SECONDS_PER_MINUTE)
        val span = AppText.range(time(race.windowStart), time(race.windowEnd))
        return AppText.named(
            "race_course_open",
            AppText.named("club_event_time_zone", span, AppText.Zone(zone.id, race.windowStart.epochSeconds)),
        )
    }

    /** [race]'s course as one line for the map; null when its segments carry no line. */
    fun courseLine(race: RaceView): RaceCourseLine? {
        val points = mutableListOf<GeoPoint>()
        val gaps = mutableListOf<Int>()
        race.course.forEach { segment ->
            val line = segment.line?.let(TrackMath::decodePolylineOrNull)?.takeIf { it.size >= 2 } ?: return@forEach
            val last = points.lastOrNull()
            if (last != null && TrackMath.distanceMeters(last.lat, last.lng, line.first().lat, line.first().lng) > JOIN_M) {
                gaps += points.lastIndex
            }
            points += line
        }
        if (points.size < 2) return null
        return RaceCourseLine(TrackMath.encodePoints(points), gaps.toImmutableList())
    }

    /** A course segment's length in [units]: "3.2 km". */
    fun length(segment: RaceSegmentView, units: UnitSystem): AppText = StatText.distance(segment.distanceMeters.toDouble(), units)

    /** The Course row's place number: "1", "2"… */
    fun position(index: Int): AppText = AppText.written("${index + 1}")

    /** A finish's time, "1:58:30". */
    fun time(finish: RaceFinish): AppText = AppText.written(StatText.duration(finish.elapsedSeconds.toLong()))

    /** The day [finish] started, "May 16, 2026", by the date it started in UTC: a board row's detail, as a segment board's effort day. */
    fun day(finish: RaceFinish): AppText = DateText.of(finish.startedAt.toLocalDateTime(TimeZone.UTC).date)

    /**
     * The one day every finish in [finishes] started, when they all started on the same day (a one-day race): a board says it once in its
     * header instead of on each row. Null when they differ or there are none.
     */
    fun sharedDay(finishes: List<RaceFinish>): AppText? =
        finishes.map { it.startedAt.toLocalDateTime(TimeZone.UTC).date }.distinct().singleOrNull()?.let(DateText::of)

    /** The day [finish] started for its own row: nothing while the board says the one [shared] day above its rows. */
    fun rowDay(finish: RaceFinish, shared: AppText?): AppText? = day(finish).takeIf { shared == null }

    /** How far [own] is behind [first], "+16:12". */
    fun gap(own: RaceFinish, first: RaceFinish): AppText =
        AppText.named(
            "board_gap",
            AppText.written(StatText.duration((own.elapsedSeconds - first.elapsedSeconds).toLong().coerceAtLeast(0))),
        )

    /** A listed row's gap to [first], under its time; null for a finish level with it. */
    fun rowGap(entry: RaceFinish, first: RaceFinish): RowGap? = BoardGapTexts.row((entry.elapsedSeconds - first.elapsedSeconds).toLong())

    /**
     * The board's notice line for a racer with [finish] who isn't shown: "You finished in 1:58:30. Only racers who choose to be shown are
     * listed."
     */
    fun notShownLine(finish: RaceFinish): AppText = AppText.named("race_not_shown_line", time(finish))

    /** "4 segments", Edit event's Course summary; "No segments yet" for none. */
    fun courseSummary(count: Int): AppText = AppText.countOrNull("race_course_segments", count) ?: courseNone

    /** A Course row's actions, said with the segment's [name]. */
    fun add(name: String): AppText = AppText.named("race_course_add", AppText.written(name))

    fun moveUp(name: String): AppText = AppText.named("action_move_up_named", AppText.written(name))

    fun moveDown(name: String): AppText = AppText.named("action_move_down_named", AppText.written(name))

    fun remove(name: String): AppText = AppText.named("action_remove_named", AppText.written(name))

    val live: AppText = AppText.named("race_live")
    val results: AppText = AppText.named("race_results")
    val showMe: AppText = RaceChoiceTexts.showMe
    val showMeAction: AppText = AppText.named("race_show_me_action")
    val notShown: AppText = AppText.named("race_not_shown")
    /** To a racer whose own finish is left out because they changed its start (feed/time-correction). */
    val moved: AppText = AppText.named("race_moved")
    val movedLine: AppText = AppText.named("race_moved_line")
    val footnote: AppText = AppText.named("race_footnote")
    val thisIsARace: AppText = AppText.named("race_this_is")
    val thisIsARaceLine: AppText = AppText.named("race_this_is_line")
    val course: AppText = AppText.named("race_course")
    val courseNone: AppText = AppText.named("race_course_none")
    val courseSearch: AppText = AppText.named("race_course_search")
    val courseSearchNone: AppText = AppText.named("race_course_search_none")
    val window: AppText = AppText.named("race_window")
    val windowStarts: AppText = AppText.named("race_window_starts")
    val windowEnds: AppText = AppText.named("race_window_ends")
    val resultsOpen: AppText = AppText.named("race_results_open")
    val allResults: AppText = AppText.named("race_all_results")
    val you: AppText = AppText.named("race_you")
    val boardEmpty: AppText = AppText.named("race_board_empty")
    val none: AppText = AppText.named("race_none")

    /**
     * Whether [club] may hold races (clubs/race-events): its kind is race organizer, or it acts for an organization that is one through a
     * counted link (`staffOf`). The rule Edit event offers "This is a race" by for a new event; an edited event's `canRace` is the
     * AppView's own answer, which also checks the link counts.
     */
    fun isRaceOrganizer(club: ClubViewBasic): Boolean =
        club.kind == ClubKind.RACE_ORGANIZER || club.staffOf?.kind == OrganizationKind.RACE_ORGANIZER

    /** "Race", the mark beside a race's name. */
    val badge: AppText
        get() = ClubEventTexts.race

    /** Course segments further apart than this are drawn with a break between them. */
    private const val JOIN_M = 50.0
}
