package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.segment.TrailReportTexts
import io.github.solcott.activitytracker.app.segment.TrailStewardTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.DateText
import io.github.solcott.activitytracker.app.text.DayText
import io.github.solcott.activitytracker.app.text.DurationText
import io.github.solcott.activitytracker.app.ui.StatusMark
import io.github.solcott.activitytracker.data.units.UnitFactors.SECONDS_PER_MINUTE
import io.github.solcott.activitytracker.lexicon.app.ClubStewardshipState
import io.github.solcott.activitytracker.lexicon.app.ClubStewardshipView
import io.github.solcott.activitytracker.lexicon.app.ClubTrailView
import io.github.solcott.activitytracker.lexicon.app.ClubViewBasic
import io.github.solcott.activitytracker.lexicon.app.OfficialTrailState
import io.github.solcott.activitytracker.lexicon.app.StewardStatus
import io.github.solcott.activitytracker.lexicon.app.canPostTrailUpdates
import io.github.solcott.activitytracker.lexicon.app.closed
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.offsetAt
import kotlinx.datetime.toLocalDateTime

// A steward club's trails (clubs/trail-stewards, segments/trail-updates): the club page's Our trails view, its rows and the status sheet.

/**
 * One row of Our trails: the trail's or segment's [name] over its [line] ("Bridge out · updated 2d ago", or "No update in 30 days"), with
 * its status as a status badge ([statusMark]). Tapping the row opens the trail ([uri], [kind]); for members who may post, the badge opens
 * the status sheet.
 */
@Immutable
data class ClubTrailRow(
    val uri: String,
    /** A `ClubTrailKind`: a path or a segment. */
    val kind: String,
    val name: String,
    val closed: Boolean,
    /** The badge's word: "Closed" or "Open" alone, the reopening date being the line's. */
    val status: AppText,
    /** "Until May 3 · Bridge rebuild at… · updated 2 days ago". */
    val line: AppText,
    /** The race whose course grant lists it (its event's AT-URI), for a race's course segment; null for a trail the club looks after. */
    val race: String? = null,
) {
    /** What the row reads as: "Corner Canyon Trail, Closed, Until May 3 · updated 2 days ago". */
    val spoken: AppText
        get() = ClubStewardTexts.rowDescription(name, status, line)

    /** The status as a status badge: Closed in the error tint with the closed symbol, Open with the check. */
    val statusMark: StatusMark
        get() = StatusMark.trail(closed)

    /** What the badge reads as for a member who may post. */
    val changeStatus: AppText
        get() = AppText.named("steward_change_status")
}

/**
 * A race's course in Our trails (segments/trail-updates), for a club whose course grant is approved: the race's [name] over its window
 * ([line], "Sat, May 16 · 7:00 AM – 2:00 PM"), then its course segments in race order. Post for the course opens the status sheet on every
 * one, scheduled for the race window.
 */
@Immutable
data class ClubRaceTrails(val event: String, val name: String, val line: AppText, val rows: ImmutableList<ClubTrailRow>) {
    /** The rows, a copy Swift can read. */
    val shownRows: List<ClubTrailRow>
        get() = rows.toList()

    /** The group heading's action for posters. */
    val post: AppText
        get() = AppText.named("steward_race_post")
}

/**
 * Our trails' rows, closed first ("Closed (2)") then open ("Open (12)"), each group empty when it has none; then, for a race organizer's
 * club, each race's course under its name ([races]), soonest first.
 */
@Immutable
data class ClubTrailGroups(
    val closed: ImmutableList<ClubTrailRow> = persistentListOf(),
    val open: ImmutableList<ClubTrailRow> = persistentListOf(),
    val races: ImmutableList<ClubRaceTrails> = persistentListOf(),
) {
    /** "Closed (2)", over the closed group. */
    val closedHeading: AppText
        get() = AppText.named("steward_group_closed", AppText.whole(closed.size))

    /** "Open (12)", over the open group. */
    val openHeading: AppText
        get() = AppText.named("steward_group_open", AppText.whole(open.size))

    /** The closed rows, a copy Swift can read. */
    val closedRows: List<ClubTrailRow>
        get() = closed.toList()

    /** The open rows, a copy Swift can read. */
    val openRows: List<ClubTrailRow>
        get() = open.toList()

    /** The races, a copy Swift can read. */
    val shownRaces: List<ClubRaceTrails>
        get() = races.toList()

    val isEmpty: Boolean
        get() = closed.isEmpty() && open.isEmpty() && races.isEmpty()

    /** Whether the club looks after trails of its own, which Post to several picks from: races' courses aren't among them. */
    val hasStewardTrails: Boolean
        get() = closed.isNotEmpty() || open.isNotEmpty()

    /** The row for [uri], in either group, or with [race] in that race's course. */
    fun row(uri: String, race: String? = null): ClubTrailRow? =
        if (race != null) races.firstOrNull { it.event == race }?.rows?.firstOrNull { it.uri == uri }
        else closed.firstOrNull { it.uri == uri } ?: open.firstOrNull { it.uri == uri }

    companion object {
        /**
         * [trails] as rows at [now], grouped; within a group they keep the AppView's order (by name). A race's course segments go under
         * their race, in race order, the races by when their windows open.
         */
        fun of(trails: List<ClubTrailView>, now: Instant, zone: TimeZone): ClubTrailGroups {
            val (raced, own) = trails.partition { it.race != null }
            val rows = own.map { ClubStewardTexts.row(it, now, zone) }
            val races =
                raced
                    .groupBy { checkNotNull(it.race).event }
                    .values
                    .map { course -> course.sortedBy { it.race?.position ?: Int.MAX_VALUE } }
                    .sortedBy { checkNotNull(it.first().race).windowStart }
                    .map { course ->
                        val race = checkNotNull(course.first().race)
                        ClubRaceTrails(
                            event = race.event.value,
                            name = race.name,
                            line = ClubStewardTexts.raceWindow(race.windowStart, race.windowEnd, zone),
                            rows = course.map { ClubStewardTexts.row(it, now, zone) }.toImmutableList(),
                        )
                    }
            return ClubTrailGroups(
                rows.filter { it.closed }.toImmutableList(),
                rows.filterNot { it.closed }.toImmutableList(),
                races.toImmutableList(),
            )
        }
    }
}

/** The club's own words about looking after trails (clubs/trail-stewards), which both UIs resolve. */
@Suppress("TooManyFunctions") // One per line of the club page, Our trails, and Manage club's Stewardship section.
object ClubStewardTexts {
    /** Whether [stewardship] counts now: approved, or approved and lapsing. */
    fun isActive(stewardship: ClubStewardshipView?): Boolean =
        stewardship?.state == ClubStewardshipState.APPROVED || stewardship?.state == ClubStewardshipState.LAPSING

    /**
     * Whether [club]'s Our trails may list races' courses (segments/trail-updates): a race organizer's club, to the members who may post
     * its trail updates. Whether it holds an approved course grant is the AppView's answer, an empty list until it does.
     */
    fun listsRaces(club: ClubViewBasic): Boolean = RaceTexts.isRaceOrganizer(club) && club.canPostTrailUpdates

    /** "Steward of 14 trails" on the club page, while it counts; null otherwise. */
    fun badge(stewardship: ClubStewardshipView?): AppText? =
        stewardship?.takeIf { isActive(it) }?.let { AppText.count("steward_of_trails", it.trailCount ?: 0) }

    /** An Our trails row for [trail] at [now] in [zone]. */
    fun row(trail: ClubTrailView, now: Instant, zone: TimeZone): ClubTrailRow {
        val status = trail.status
        // A scheduled closure counts from its start (segments/trail-updates); ahead of it, the line says when.
        val closed = TrailStewardTexts.closedNow(status, now) || (status == null && trail.officialStatus?.closed == true)
        val ahead = status?.takeIf { it.state == OfficialTrailState.CLOSED && it.startsAt?.let { s -> s > now } == true }
        val until = ahead?.let { TrailStewardTexts.statusTitle(it, now, zone) } ?: status?.takeIf { closed }?.let { until(it, now, zone) }
        val notice = trail.notice?.takeIf { it.expiresAt > now }?.text
        return ClubTrailRow(
            uri = trail.uri.value,
            kind = trail.kind,
            name = trail.name,
            closed = closed,
            status = TrailStewardTexts.status(closed),
            line = rowLine(notice, trail.tags.map(TrailReportTexts::tag), trail.updatedAt, now, until),
            race = trail.race?.event?.value,
        )
    }

    /** A race's window on the viewer's clock in [zone]: "Sat, May 16 · 7:00 AM – 2:00 PM", or both days when it spans more than one. */
    fun raceWindow(start: Instant, end: Instant, zone: TimeZone): AppText {
        val from = start.toLocalDateTime(zone)
        val to = end.toLocalDateTime(zone)
        fun time(at: Instant) = AppText.Time(at.epochSeconds, zone.offsetAt(at).totalSeconds / SECONDS_PER_MINUTE)
        return if (from.date == to.date) AppText.dotted(DateText.weekdayDate(from.date), AppText.range(time(start), time(end)))
        else
            AppText.range(
                AppText.dotted(DateText.weekdayDate(from.date), time(start)),
                AppText.dotted(DateText.weekdayDate(to.date), time(end)),
            )
    }

    /** How long a trail without an update reads "No update in 30 days". */
    val QUIET = 30.days

    /** "Until May 3" for a closure with a reopening date, as an Our trails row's line leads; null otherwise. */
    fun until(status: StewardStatus, now: Instant, zone: TimeZone): AppText? =
        status.endsAt
            ?.takeIf { status.state == OfficialTrailState.CLOSED }
            ?.let {
                AppText.named("steward_until", TrailStewardTexts.untilText(it, now, zone))
            }
            ?: status.reopensAt
                ?.takeIf { status.state == OfficialTrailState.CLOSED }
                ?.let { AppText.named("steward_until", DayText.dayThisYear(it, now, zone)) }

    /**
     * An Our trails row's line: [until] ("Until May 3") when it has one, the notice's first words, or the tags, then "updated 2d ago"; "No
     * update in 30 days" when the last update is older or there is none.
     */
    fun rowLine(notice: String?, tags: List<AppText>, updatedAt: Instant?, now: Instant, until: AppText? = null): AppText {
        if (updatedAt == null || now - updatedAt > QUIET) return AppText.named("steward_no_update")
        val updated = AppText.named("steward_updated", DurationText.approximate(now - updatedAt))
        val what = notice?.let { AppText.written(firstWords(it)) } ?: AppText.joined(tags)
        return AppText.dotted(listOfNotNull(until, what, updated)) ?: updated
    }

    /** A row's accessible text: "Corner Canyon Trail, closed until May 3, updated 2 days ago". */
    fun rowDescription(name: String, status: AppText, line: AppText): AppText =
        AppText.named("steward_row_description", AppText.written(name), status, line)

    /** The status sheet's muted line: "Posted as Draper Trail Alliance. Shows on the trail until May 3, or 90 days at most." */
    fun postedAs(club: String, reopensOn: LocalDate?, today: LocalDate): AppText =
        if (reopensOn == null) AppText.named("steward_posted_as", AppText.written(club))
        else AppText.named("steward_posted_as_until", AppText.written(club), DayText.dayThisYear(reopensOn, today))

    /** [text]'s first words, with an ellipsis when it goes on. */
    fun firstWords(text: String): String {
        val words = text.trim().split(Regex("\\s+"))
        return if (words.size <= FIRST_WORDS) text.trim() else words.take(FIRST_WORDS).joinToString(" ") + "…"
    }

    private const val FIRST_WORDS = 8

    /** The view's heading's action for posters. */
    val postToSeveral: AppText = AppText.named("steward_post_several")

    /** What Our trails says with no trails yet, as the AppView finds them. */
    val noTrails: AppText = AppText.named("steward_no_trails")

    /** The sheet's title for several trails: "3 trails". */
    fun severalTitle(count: Int): AppText = AppText.count("steward_trails_count", count)

    // Manage club's Stewardship section.

    val sectionTitle: AppText = AppText.named("steward_section")

    val domainTitle: AppText = AppText.named("steward_domain_title")

    val useOwnDomain: AppText = AppText.named("steward_use_domain")

    /** "drapertrails.org · verified" once the club's handle is a domain that verifies. */
    fun domainVerified(domain: String): AppText = AppText.named("steward_domain_verified", AppText.written(domain))

    val trailsTitle: AppText = AppText.named("steward_trails_title")

    /**
     * The Trails you look after strip's line: "None yet" (beside Apply, [canApply]) or why not yet, "Applied Nov 10 · waiting", "Approved
     * Nov 12 · 14 trails", "Lapsed: domain not verifying", rejected or suspended.
     */
    fun trailsLine(stewardship: ClubStewardshipView?, verified: Boolean, zone: TimeZone): AppText {
        fun day(at: Instant) = DateText.of(at.toLocalDateTime(zone).date)
        val state = stewardship?.state
        return when {
            state == null -> AppText.named(if (verified) "steward_none_yet" else "steward_apply_needs_domain")
            state == ClubStewardshipState.APPROVED ->
                AppText.dotted(
                    stewardship.decidedAt?.let { AppText.named("steward_approved_on", day(it)) } ?: AppText.named("steward_approved"),
                    AppText.count("steward_trails_count", stewardship.trailCount ?: 0),
                )
            state == ClubStewardshipState.LAPSING -> AppText.named("steward_lapsing")
            state == ClubStewardshipState.LAPSED -> AppText.named("steward_lapsed")
            state == ClubStewardshipState.REJECTED -> AppText.named("steward_rejected")
            state == ClubStewardshipState.SUSPENDED -> AppText.named("steward_suspended")
            state == ClubStewardshipState.UNLINKED -> AppText.named("steward_unlinked")
            state == ClubStewardshipState.WAITING_FOR_CLUB -> AppText.named("steward_waiting_for_club")
            else ->
                AppText.dotted(
                    stewardship.appliedAt?.let { AppText.named("steward_applied_on", day(it)) } ?: AppText.named("steward_applied"),
                    AppText.named("steward_waiting"),
                )
        }
    }

    /** Whether Apply is offered: a verified domain and no application waiting or stewardship counting. */
    fun canApply(stewardship: ClubStewardshipView?, verified: Boolean): Boolean =
        verified &&
            stewardship?.state.let {
                it == null || it == ClubStewardshipState.REJECTED || it == ClubStewardshipState.LAPSED
            }

    val postersTitle: AppText = AppText.named("steward_posters_title")

    val postersLine: AppText = AppText.named("steward_posters_line")

    /** The muted line under the section. */
    val sectionNote: AppText = AppText.named("steward_section_note")
}
