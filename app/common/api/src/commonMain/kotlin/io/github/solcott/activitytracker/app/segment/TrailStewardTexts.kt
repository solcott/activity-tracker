package io.github.solcott.activitytracker.app.segment

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.people.PeopleTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.DateText
import io.github.solcott.activitytracker.app.text.DayText
import io.github.solcott.activitytracker.app.text.DomainText
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.app.ui.StatusMark
import io.github.solcott.activitytracker.lexicon.app.OfficialStatus
import io.github.solcott.activitytracker.lexicon.app.OfficialTrailState
import io.github.solcott.activitytracker.lexicon.app.StewardStatus
import io.github.solcott.activitytracker.lexicon.app.TrailClubView
import io.github.solcott.activitytracker.lexicon.app.TrailStewardship
import io.github.solcott.activitytracker.lexicon.app.TrailWorkdayView
import io.github.solcott.activitytracker.lexicon.app.closed
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.offsetAt
import kotlinx.datetime.toLocalDateTime

/** One status line of a Conditions card: [title] over [source], closed or open. */
@Immutable data class TrailStatusLine(val title: AppText, val source: AppText?, val closed: Boolean)

/**
 * "Looked after by Draper Trail Alliance" (or a land manager's "Managed by Salt Lake County") under a trail's or segment's name, with the
 * organization's [avatar] (its [name]'s initial without one) and, while its handle verifies, the [domain] badge with its
 * [organizationClass]; tapping it opens the club that posts for it ([club], its DID). A club linked to an organization account shows the
 * organization (clubs/organization-accounts).
 */
@Immutable
data class StewardLine(
    val club: String,
    val name: String,
    val avatar: String?,
    val domain: String?,
    val text: AppText,
    val spoken: AppText,
    val organizationClass: String? = null,
) {
    /** The domain badge's text, or null without a verified domain. */
    val badge: AppText?
        get() = domain?.let { DomainText.badge(it, organizationClass) }
}

/** A steward's notice in the Conditions card: its [text], its photos and who posted it when ("Draper Trail Alliance · 2 days ago"). */
@Immutable
data class StewardNotice(val text: String, val photos: ImmutableList<PhotoThumb>, val byline: AppText) {
    /** [photos] as a plain list, a copy, for Swift. */
    val shownPhotos: List<PhotoThumb>
        get() = photos.toList()
}

/** The Conditions card's work day strip: its [title], its [line] and Help out, opening the event ([event], its AT-URI). */
@Immutable
data class WorkdayStrip(val event: String, val title: AppText, val line: AppText) {
    val helpOut: AppText
        get() = AppText.named("steward_help_out")
}

/**
 * What a steward adds to a Conditions card (segments/trail-updates): its status [lines] (the steward's alone, or both when a land manager
 * disagrees, the stricter first), its [notice], its condition tags while they lead ([tagsLine]), and the next [workday].
 */
@Immutable
data class StewardCard(
    val lines: ImmutableList<TrailStatusLine> = persistentListOf(),
    val notice: StewardNotice? = null,
    val tagsLine: AppText? = null,
    val workday: WorkdayStrip? = null,
) {
    /** Whether the land manager's own band is left out: both statuses are among [lines] when they disagree. */
    val replacesOfficialBand: Boolean
        get() = lines.size > 1

    /** [lines] as a plain list, a copy, for Swift. */
    val shownLines: List<TrailStatusLine>
        get() = lines.toList()

    /** Whether it has anything to show. */
    val isEmpty: Boolean
        get() = lines.isEmpty() && notice == null && tagsLine == null && workday == null
}

/**
 * The words for a trail's steward (clubs/trail-stewards, segments/trail-updates), which both UIs resolve: the steward line, the status and
 * its source, the order of a land manager's and a steward's disagreeing statuses, a segment row's line and the work day strip. Our trails'
 * own words are `ClubStewardTexts`'.
 */
@Suppress("TooManyFunctions") // One function per piece of steward text both UIs draw.
object TrailStewardTexts {
    /** "Looked after by Draper Trail Alliance". */
    fun stewardLine(club: TrailClubView): AppText = AppText.named("steward_looked_after", LabelText.name(nameOf(club)))

    /** "Looked after by Draper Trail Alliance, verified domain drapertrails.org", or without the domain while it doesn't verify. */
    fun stewardLineDescription(club: TrailClubView): AppText =
        domainOf(club)?.let { AppText.named("steward_looked_after_verified", LabelText.name(nameOf(club)), AppText.written(it)) }
            ?: stewardLine(club)

    /** "Managed by Salt Lake County": a land manager's line. */
    fun landManagerLine(club: TrailClubView): AppText = AppText.named("steward_managed_by", LabelText.name(nameOf(club)))

    /** "Managed by Salt Lake County, verified domain slco.gov", or without the domain while it doesn't verify. */
    fun landManagerLineDescription(club: TrailClubView): AppText =
        domainOf(club)?.let { AppText.named("steward_managed_by_verified", LabelText.name(nameOf(club)), AppText.written(it)) }
            ?: landManagerLine(club)

    /**
     * The name a steward's word goes under (clubs/organization-accounts): the organization [club] acts for when it's linked to one, else
     * the club's own.
     */
    fun nameOf(club: TrailClubView): String = club.org?.let { it.displayName ?: it.handle.value } ?: club.displayName

    /** The verified domain the badge shows: the linked organization's, else the club's. */
    fun domainOf(club: TrailClubView): String? = club.org?.let { it.domain?.value } ?: club.domain?.value

    /** How long a steward's condition tags lead a trail's conditions. */
    val TAGS_LEAD = 14.days

    /**
     * Whose word leads a trail's Conditions card (segments/trail-updates): the [landManager]'s while it says anything (a status, a live
     * notice or tags), since a land manager's word ranks above the others, then a [raceOrganizer]'s whose course grant counts there now,
     * else the [steward]'s.
     */
    fun leading(
        landManager: TrailStewardship?,
        steward: TrailStewardship?,
        now: Instant,
        raceOrganizer: TrailStewardship? = null,
    ): TrailStewardship? = landManager?.takeIf { says(it, now) } ?: raceOrganizer?.takeIf { says(it, now) } ?: steward

    private fun says(word: TrailStewardship, now: Instant): Boolean =
        word.status != null || word.notice?.let { n -> n.expiresAt > now } == true || word.tags.isNotEmpty()

    /** The steward line under a page's name, for [stewardship]'s club, under the organization it acts for when linked. */
    fun line(stewardship: TrailStewardship): StewardLine =
        lineOf(stewardship.club, stewardLine(stewardship.club), stewardLineDescription(stewardship.club))

    /** The land manager's line under a page's name ("Managed by Salt Lake County"), for [landManager]'s club. */
    fun landManagerLine(landManager: TrailStewardship): StewardLine =
        lineOf(landManager.club, landManagerLine(landManager.club), landManagerLineDescription(landManager.club))

    private fun lineOf(club: TrailClubView, text: AppText, spoken: AppText): StewardLine =
        StewardLine(
            club = club.did.value,
            name = nameOf(club),
            avatar = club.org?.avatar ?: club.avatar,
            domain = domainOf(club),
            text = text,
            spoken = spoken,
            organizationClass = club.org?.organizationClass ?: club.organizationClass,
        )

    /**
     * What [stewardship] and the next [workday] add to a Conditions card at [now] in [zone], beside the land manager's [official] status;
     * null with nothing to add.
     */
    fun card(
        official: OfficialStatus?,
        stewardship: TrailStewardship?,
        workday: TrailWorkdayView?,
        now: Instant,
        zone: TimeZone,
    ): StewardCard? {
        val notice =
            stewardship
                ?.notice
                ?.takeIf { it.expiresAt > now }
                ?.let { notice ->
                    StewardNotice(
                        text = notice.text,
                        photos = notice.images.map { PhotoThumb(it.fullsize, it.alt) }.toImmutableList(),
                        byline = byline(stewardship.club, notice.postedAt, now),
                    )
                }
        val tags =
            stewardship
                ?.takeIf { s -> s.tags.isNotEmpty() && s.tagsAt?.let { now - it < TAGS_LEAD } == true }
                ?.let { s ->
                    TrailReportTexts.tags(s.tags)?.let { AppText.named("steward_tags_per", it, LabelText.name(nameOf(s.club))) }
                }
        val card =
            StewardCard(
                lines = statusLines(official, stewardship, now, zone).toImmutableList(),
                notice = notice,
                tagsLine = tags,
                workday =
                    workday
                        ?.takeIf { it.startsAt > now }
                        ?.let { WorkdayStrip(it.event.value, workdayTitle(it, now, zone), workdayLine(it)) },
            )
        return card.takeUnless { it.isEmpty }
    }

    /**
     * "Closed until May 3", "Closed" or "Open", for [status] in [zone]; a scheduled closure ahead of its start says when it applies,
     * "Closes Sat 7:00 AM – 2:00 PM", and one in effect when it ends, "Closed until 2:00 PM" (segments/trail-updates).
     */
    fun statusTitle(status: StewardStatus, now: Instant, zone: TimeZone): AppText {
        val reopens = status.endsAt ?: status.reopensAt
        val starts = status.startsAt
        return when {
            status.state != OfficialTrailState.CLOSED -> status(closed = false)
            starts != null && starts > now ->
                AppText.named("steward_closed_scheduled", span(starts, status.endsAt ?: status.reopensAt, now, zone))
            reopens == null -> status(closed = true)
            status.endsAt != null -> AppText.named("steward_closed_until", untilText(reopens, now, zone))
            else -> AppText.named("steward_closed_until", DayText.dayThisYear(reopens, now, zone))
        }
    }

    /** Whether [status] applies at [now]: from its start, when it has one, until its end (segments/trail-updates). */
    fun inEffect(status: StewardStatus, now: Instant): Boolean =
        status.startsAt.let { it == null || it <= now } && status.endsAt.let { it == null || now < it }

    /** Whether [status] closes the trail at [now]: Closed, and in effect. */
    fun closedNow(status: StewardStatus?, now: Instant): Boolean = status?.state == OfficialTrailState.CLOSED && inEffect(status, now)

    /**
     * When a scheduled status applies, on the viewer's clock in [zone]: "Sat 7:00 AM – 2:00 PM" within a day, "Sat 7:00 AM – Sun 2:00 PM"
     * across days, the day as a date ("May 16 7:00 AM") from a week ahead; "Sat 7:00 AM" alone without an [end].
     */
    fun span(start: Instant, end: Instant?, now: Instant, zone: TimeZone): AppText {
        val from = dayTime(start, now, zone)
        if (end == null) return from
        val to = if (start.toLocalDateTime(zone).date == end.toLocalDateTime(zone).date) timeOf(end, zone) else dayTime(end, now, zone)
        return AppText.range(from, to)
    }

    /** "2:00 PM" when [at] is today in [zone], else with its day, "Sat 2:00 PM". */
    fun untilText(at: Instant, now: Instant, zone: TimeZone): AppText =
        if (at.toLocalDateTime(zone).date == now.toLocalDateTime(zone).date) timeOf(at, zone) else dayTime(at, now, zone)

    private fun timeOf(at: Instant, zone: TimeZone): AppText =
        AppText.Time(at.epochSeconds, zone.offsetAt(at).totalSeconds / SECONDS_PER_MINUTE)

    private fun dayTime(at: Instant, now: Instant, zone: TimeZone): AppText {
        val date = at.toLocalDateTime(zone).date
        val today = now.toLocalDateTime(zone).date
        val day =
            if (today.daysUntil(date) in 0 until DAYS_PER_WEEK) DateText.weekdayShort(date.dayOfWeek.isoDayNumber)
            else DayText.dayThisYear(date, today)
        return AppText.named("steward_day_time", day, timeOf(at, zone))
    }

    /**
     * A race organizer's line on a segment's page (segments/trail-updates), between the land manager's and the steward's, or null when it
     * says nothing of the status: "Closed for a race until 2:00 PM, per Wasatch Trail Series", ahead of its start "Closes for a race Sat
     * 7:00 AM – 2:00 PM, per …", or "Open for a race, per …"; with the race's name for a viewer who may see its event, "Closed for Corner
     * Canyon Classic until 2:00 PM, per …".
     */
    fun raceStatusTitle(raceOrganizer: TrailStewardship, now: Instant, zone: TimeZone): AppText? {
        // A closure that has ended says nothing more of the status, though its grant's 6 hours after the race may still count.
        val status = raceOrganizer.status?.takeUnless { s -> s.endsAt?.let { it <= now } == true } ?: return null
        val org = LabelText.name(nameOf(raceOrganizer.club))
        val name = raceOrganizer.race?.name?.let(AppText::written)
        val starts = status.startsAt
        val ends = status.endsAt ?: status.reopensAt
        return when {
            status.state != OfficialTrailState.CLOSED -> AppText.named("race_open_per", org)
            starts != null && starts > now ->
                if (name == null) AppText.named("race_closed_scheduled_per", span(starts, ends, now, zone), org)
                else AppText.named("race_named_closed_scheduled_per", name, span(starts, ends, now, zone), org)
            ends == null -> if (name == null) AppText.named("race_closed_per", org) else AppText.named("race_named_closed_per", name, org)
            name == null -> AppText.named("race_closed_until_per", untilText(ends, now, zone), org)
            else -> AppText.named("race_named_closed_until_per", name, untilText(ends, now, zone), org)
        }
    }

    /**
     * The race organizer's line under a segment's name (segments/trail-updates), between the land manager's and the steward's: what it says
     * of the status ([raceStatusTitle]), or "On a race course, per Wasatch Trail Series" while it says nothing of it; tapping it opens the
     * club, as the others do.
     */
    fun raceOrganizerLine(raceOrganizer: TrailStewardship, now: Instant, zone: TimeZone): StewardLine {
        val text = raceStatusTitle(raceOrganizer, now, zone) ?: AppText.named("race_course_per", LabelText.name(nameOf(raceOrganizer.club)))
        return lineOf(raceOrganizer.club, text, text)
    }

    /** "Closed" or "Open": a steward's status, as a pill or the status sheet's choice says it. */
    fun status(closed: Boolean): AppText = StatusMark.trail(closed).text

    /** "Per Draper Trail Alliance · 2 days ago". */
    fun statusSource(club: TrailClubView, setAt: Instant, now: Instant): AppText =
        AppText.dotted(AppText.named("steward_per", LabelText.name(nameOf(club))), ago(setAt, now))

    /**
     * Who posted a notice when: "Draper Trail Alliance · 2 days ago", or for a club linked to an organization, "Salt Lake County · 2 days
     * ago · posted by SLCo Parks Trails" (clubs/organization-accounts).
     */
    fun byline(club: TrailClubView, at: Instant, now: Instant): AppText {
        val line = AppText.dotted(LabelText.name(nameOf(club)), ago(at, now))
        return if (club.org == null) line else AppText.dotted(line, AppText.named("steward_posted_by", AppText.written(club.displayName)))
    }

    /** "2 days ago". */
    fun ago(at: Instant, now: Instant): AppText = PeopleTexts.ago(now - at)

    /**
     * The Conditions card's status lines: the steward's ("Closed until May 3" over "Per Draper Trail Alliance · 2 days ago") alone, or with
     * a land manager's that disagrees, both as "Closed, per Draper City" and "Open, per Draper Trail Alliance", the stricter first. Empty
     * without a steward's status; the land manager's own band shows alone then, and when they agree.
     */
    fun statusLines(official: OfficialStatus?, stewardship: TrailStewardship?, now: Instant, zone: TimeZone): List<TrailStatusLine> {
        val status = stewardship?.status ?: return emptyList()
        // A scheduled closure ahead of its start leaves the trail open until then.
        val stewardClosed = closedNow(status, now)
        return when {
            // A scheduled closure ahead of its start shows when it applies beside the land manager's band, which it doesn't contradict yet.
            official == null || status.startsAt?.let { it > now } == true ->
                listOf(
                    TrailStatusLine(
                        statusTitle(status, now, zone),
                        statusSource(stewardship.club, status.setAt, now),
                        closed = stewardClosed,
                    ),
                )
            official.closed == stewardClosed -> emptyList()
            else -> {
                val land = TrailStatusLine(perLine(official.closed, official.source), source = null, closed = official.closed)
                val steward = TrailStatusLine(perLine(stewardClosed, nameOf(stewardship.club)), source = null, closed = stewardClosed)
                if (official.closed) listOf(land, steward) else listOf(steward, land)
            }
        }
    }

    /** "Closed, per Draper City" or "Open, per Draper Trail Alliance". */
    private fun perLine(closed: Boolean, source: String): AppText =
        AppText.named(if (closed) "steward_closed_per" else "steward_open_per", AppText.written(source))

    /**
     * A segment row's line, "Closed per Draper Trail Alliance", or null unless its steward says it's closed: at [now], when given, only
     * while a scheduled closure is in effect.
     */
    fun segmentRow(stewardship: TrailStewardship?, now: Instant? = null): AppText? =
        stewardship
            ?.takeIf { s -> if (now == null) s.status?.state == OfficialTrailState.CLOSED else closedNow(s.status, now) }
            ?.let { AppText.named("steward_row_closed", LabelText.name(nameOf(it.club))) }

    /**
     * The work day strip's title, "Work day · Sat, Apr 26 at 8:00 AM", on the work day's own clock (as an event's), its zone named ("8:00
     * AM MDT") when the viewer's [viewerZone] is offset from it then.
     */
    fun workdayTitle(workday: TrailWorkdayView, now: Instant, viewerZone: TimeZone): AppText {
        val zone = runCatching { TimeZone.of(workday.timeZone) }.getOrDefault(TimeZone.UTC)
        val at = workday.startsAt
        val offset = zone.offsetAt(at)
        val time = AppText.Time(at.epochSeconds, offset.totalSeconds / SECONDS_PER_MINUTE)
        val timed =
            if (viewerZone.offsetAt(at) == offset) time
            else AppText.named("club_event_time_zone", time, AppText.Zone(zone.id, at.epochSeconds))
        val day = DayText.dayThisYear(at, now, zone)
        return AppText.named("steward_workday", AppText.named("page_start_value", day, timed))
    }

    /** The work day strip's line, "Bridge approach · 9 going". */
    fun workdayLine(workday: TrailWorkdayView): AppText =
        AppText.dotted(AppText.written(workday.name), AppText.count("steward_workday_going", workday.goingCount))

    private const val SECONDS_PER_MINUTE = 60
    private const val DAYS_PER_WEEK = 7
}
