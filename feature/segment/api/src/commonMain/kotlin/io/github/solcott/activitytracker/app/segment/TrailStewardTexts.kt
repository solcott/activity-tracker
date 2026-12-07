package io.github.solcott.activitytracker.app.segment

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.DayText
import io.github.solcott.activitytracker.app.text.DomainText
import io.github.solcott.activitytracker.app.text.DurationText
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
import kotlinx.datetime.offsetAt
import kotlinx.datetime.toLocalDateTime

/** One status line of a Conditions card: [title] over [source], closed or open. */
@Immutable data class TrailStatusLine(val title: AppText, val source: AppText?, val closed: Boolean)

/**
 * "Looked after by Draper Trail Alliance" under a trail's or segment's name, with the club's [avatar] (its [name]'s initial without one)
 * and, while its handle verifies, the [domain] badge; tapping it opens the club ([club], its DID).
 */
@Immutable
data class StewardLine(
    val club: String,
    val name: String,
    val avatar: String?,
    val domain: String?,
    val text: AppText,
    val spoken: AppText,
) {
    /** The domain badge's text, or null without a verified domain. */
    val badge: AppText?
        get() = domain?.let(TrailStewardTexts::domainBadge)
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
 * its source, the order of a land manager's and a steward's disagreeing statuses, a segment row's line, the work day strip, an Our trails
 * row and the status sheet's posted-as line.
 */
@Suppress("TooManyFunctions") // One function per piece of steward text both UIs draw.
object TrailStewardTexts {
    /** How long a trail without an update reads "No update in 30 days". */
    val QUIET = 30.days

    /** "Looked after by Draper Trail Alliance". */
    fun stewardLine(club: TrailClubView): AppText = AppText.named("steward_looked_after", AppText.written(club.displayName))

    /** "Looked after by Draper Trail Alliance, verified domain drapertrails.org", or without the domain while it doesn't verify. */
    fun stewardLineDescription(club: TrailClubView): AppText =
        club.domain?.let { AppText.named("steward_looked_after_verified", AppText.written(club.displayName), AppText.written(it.value)) }
            ?: stewardLine(club)

    /** How long a steward's condition tags lead a trail's conditions. */
    val TAGS_LEAD = 14.days

    /** The steward line under a page's name, for [stewardship]'s club. */
    fun line(stewardship: TrailStewardship): StewardLine =
        stewardship.club.let { club ->
            StewardLine(club.did.value, club.displayName, club.avatar, club.domain?.value, stewardLine(club), stewardLineDescription(club))
        }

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
                        byline = AppText.dotted(AppText.written(stewardship.club.displayName), ago(notice.postedAt, now)),
                    )
                }
        val tags =
            stewardship
                ?.takeIf { s -> s.tags.isNotEmpty() && s.tagsAt?.let { now - it < TAGS_LEAD } == true }
                ?.let { s ->
                    TrailReportTexts.tags(s.tags)?.let { AppText.named("steward_tags_per", it, AppText.written(s.club.displayName)) }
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

    /** The domain badge's text: "drapertrails.org", after its check icon. */
    fun domainBadge(domain: String): AppText = DomainText.badge(domain)

    /** "Closed until May 3", "Closed" or "Open", for [status] in [zone]. */
    fun statusTitle(status: StewardStatus, now: Instant, zone: TimeZone): AppText {
        val reopens = status.reopensAt
        return when {
            status.state != OfficialTrailState.CLOSED -> AppText.named("steward_open")
            reopens == null -> AppText.named("steward_closed")
            else ->
                AppText.named(
                    "steward_closed_until",
                    DayText.dayThisYear(reopens.toLocalDateTime(zone).date, now.toLocalDateTime(zone).date),
                )
        }
    }

    /** "Until May 3" for a closure with a reopening date, as an Our trails row's line leads; null otherwise. */
    fun until(status: StewardStatus, now: Instant, zone: TimeZone): AppText? =
        status.reopensAt
            ?.takeIf { status.state == OfficialTrailState.CLOSED }
            ?.let { AppText.named("steward_until", DayText.dayThisYear(it.toLocalDateTime(zone).date, now.toLocalDateTime(zone).date)) }

    /** "Per Draper Trail Alliance · 2 days ago". */
    fun statusSource(club: TrailClubView, setAt: Instant, now: Instant): AppText =
        AppText.dotted(AppText.named("steward_per", AppText.written(club.displayName)), ago(setAt, now))

    /** "2 days ago". */
    fun ago(at: Instant, now: Instant): AppText = AppText.named("steward_ago", DurationText.approximate(now - at))

    /**
     * The Conditions card's status lines: the steward's ("Closed until May 3" over "Per Draper Trail Alliance · 2 days ago") alone, or with
     * a land manager's that disagrees, both as "Closed, per Draper City" and "Open, per Draper Trail Alliance", the stricter first. Empty
     * without a steward's status; the land manager's own band shows alone then, and when they agree.
     */
    fun statusLines(official: OfficialStatus?, stewardship: TrailStewardship?, now: Instant, zone: TimeZone): List<TrailStatusLine> {
        val status = stewardship?.status ?: return emptyList()
        val stewardClosed = status.state == OfficialTrailState.CLOSED
        return when {
            official == null ->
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
                val steward = TrailStatusLine(perLine(stewardClosed, stewardship.club.displayName), source = null, closed = stewardClosed)
                if (official.closed) listOf(land, steward) else listOf(steward, land)
            }
        }
    }

    /** "Closed, per Draper City" or "Open, per Draper Trail Alliance". */
    private fun perLine(closed: Boolean, source: String): AppText =
        AppText.named(if (closed) "steward_closed_per" else "steward_open_per", AppText.written(source))

    /** A segment row's line, "Closed per Draper Trail Alliance", or null unless its steward says it's closed. */
    fun segmentRow(stewardship: TrailStewardship?): AppText? =
        stewardship
            ?.takeIf { it.status?.state == OfficialTrailState.CLOSED }
            ?.let { AppText.named("steward_row_closed", AppText.written(it.club.displayName)) }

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
        val day = DayText.dayThisYear(at.toLocalDateTime(zone).date, now.toLocalDateTime(zone).date)
        return AppText.named("steward_workday", AppText.named("page_start_value", day, timed))
    }

    /** The work day strip's line, "Bridge approach · 9 going". */
    fun workdayLine(workday: TrailWorkdayView): AppText =
        AppText.dotted(AppText.written(workday.name), AppText.count("steward_workday_going", workday.goingCount))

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
    fun postedAs(club: String, until: Instant?, now: Instant, zone: TimeZone): AppText =
        if (until == null) AppText.named("steward_posted_as", AppText.written(club))
        else
            AppText.named(
                "steward_posted_as_until",
                AppText.written(club),
                DayText.dayThisYear(until.toLocalDateTime(zone).date, now.toLocalDateTime(zone).date),
            )

    private const val FIRST_WORDS = 8
    private const val SECONDS_PER_MINUTE = 60

    /** [text]'s first words, with an ellipsis when it goes on. */
    fun firstWords(text: String): String {
        val words = text.trim().split(Regex("\\s+"))
        return if (words.size <= FIRST_WORDS) text.trim() else words.take(FIRST_WORDS).joinToString(" ") + "…"
    }
}
