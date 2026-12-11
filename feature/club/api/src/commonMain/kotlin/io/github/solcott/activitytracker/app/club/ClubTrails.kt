package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.edit.PickedPhoto
import io.github.solcott.activitytracker.app.segment.ReportPhotoChoice
import io.github.solcott.activitytracker.app.segment.TagToggle
import io.github.solcott.activitytracker.app.segment.TrailReportTexts
import io.github.solcott.activitytracker.app.segment.TrailStewardTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.DateText
import io.github.solcott.activitytracker.app.text.DayText
import io.github.solcott.activitytracker.app.text.DurationText
import io.github.solcott.activitytracker.app.ui.StatusMark
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ClubStewardshipState
import io.github.solcott.activitytracker.lexicon.app.ClubStewardshipView
import io.github.solcott.activitytracker.lexicon.app.ClubTrailUpdateRecord
import io.github.solcott.activitytracker.lexicon.app.ClubTrailView
import io.github.solcott.activitytracker.lexicon.app.OfficialTrailState
import io.github.solcott.activitytracker.lexicon.app.StewardStatus
import io.github.solcott.activitytracker.lexicon.app.TrailCondition
import io.github.solcott.activitytracker.lexicon.app.closed
import io.github.solcott.activitytracker.lexicon.app.onTrail
import io.github.solcott.activitytracker.lexicon.app.surface
import io.github.solcott.activitytracker.lexicon.app.textFits
import io.github.solcott.activitytracker.textfield.TextFieldState
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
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

/** Our trails' rows, closed first ("Closed (2)") then open ("Open (12)"), each group empty when it has none. */
@Immutable
data class ClubTrailGroups(
    val closed: ImmutableList<ClubTrailRow> = persistentListOf(),
    val open: ImmutableList<ClubTrailRow> = persistentListOf(),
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

    val isEmpty: Boolean
        get() = closed.isEmpty() && open.isEmpty()

    /** The row for [uri], in either group. */
    fun row(uri: String): ClubTrailRow? = closed.firstOrNull { it.uri == uri } ?: open.firstOrNull { it.uri == uri }

    companion object {
        /** [trails] as rows at [now], grouped; within a group they keep the AppView's order (by name). */
        fun of(trails: List<ClubTrailView>, now: Instant, zone: TimeZone): ClubTrailGroups {
            val rows = trails.map { ClubStewardTexts.row(it, now, zone) }
            return ClubTrailGroups(rows.filter { it.closed }.toImmutableList(), rows.filterNot { it.closed }.toImmutableList())
        }
    }
}

/** One trail in the status sheet's picker (Post to several): its [name], and whether it's [picked]. */
@Immutable data class TrailPick(val uri: String, val name: String, val picked: Boolean)

/**
 * The status sheet (segments/trail-updates), headed Cancel, its [title] and Post: Open or Closed, a reopening date with Closed, a notice,
 * the condition tags as the trail report sheet has them, up to four photos and the muted [postedAs] line. Post to several opens it on the
 * trail [picks] first ([picking]). Its presenter fills [eventSink].
 */
@Immutable
data class TrailStatusSheet(
    /** The trail's name, or "3 trails". */
    val title: AppText,
    val subjects: ImmutableList<String>,
    /** Every trail the club looks after, with the ones chosen ticked; shown first for Post to several. */
    val picks: ImmutableList<TrailPick> = persistentListOf(),
    val picking: Boolean = false,
    /** Open (false) or Closed (true) as chosen, or null to leave each trail's status as the club last set it, with neither chosen. */
    val closed: Boolean? = false,
    /** The day a closed trail is expected to reopen, or null for no date. */
    val reopensOn: LocalDate? = null,
    val notice: TextFieldState,
    /** Whether the notice fits [ClubTrailUpdateRecord.MAX_NOTICE_GRAPHEMES]; Post is held back if not. */
    val noticeFits: Boolean = true,
    val surface: ImmutableList<TagToggle> = persistentListOf(),
    val onTrail: ImmutableList<TagToggle> = persistentListOf(),
    val photos: ImmutableList<ReportPhotoChoice> = persistentListOf(),
    /** "Posted as Draper Trail Alliance. Shows on the trail until May 3, or 90 days at most." */
    val postedAs: AppText,
    val posting: Boolean = false,
    /** Whether posting waits for the member to sign in as the club again: their session predates stewards, or there's none here. */
    val needsClubSignIn: Boolean = false,
    val error: UiError? = null,
    val eventSink: (TrailStatusEvent) -> Unit = {},
) {
    /** The segment chosen: 0 for Open, 1 for Closed, -1 for neither (the status left as it is). */
    val statusIndex: Int
        get() =
            when (closed) {
                true -> 1
                false -> 0
                null -> -1
            }

    /** Whether choosing the segment at [index] ([statusIndex]'s numbering) closes the trail: 1, Closed; 0 opens it. */
    fun closesAt(index: Int): Boolean = index == 1

    /** Whether the reopening date shows: only with Closed chosen. */
    val showsReopens: Boolean
        get() = closed == true

    /** Post needs a trail, a notice that fits, and nothing being sent. */
    val canPost: Boolean
        get() = !posting && !picking && subjects.isNotEmpty() && noticeFits

    /** Done on the picker needs a trail ticked. */
    val canFinishPicking: Boolean
        get() = picks.any { it.picked }

    val room: Int
        get() = ReportPhotoChoice.room(photos.size, ClubTrailUpdateRecord.MAX_IMAGES)

    val canAddPhotos: Boolean
        get() = photos.size < ClubTrailUpdateRecord.MAX_IMAGES

    val shownPicks: List<TrailPick>
        get() = picks.toList()

    val shownSurface: List<TagToggle>
        get() = surface.toList()

    val shownOnTrail: List<TagToggle>
        get() = onTrail.toList()

    val shownPhotos: List<ReportPhotoChoice>
        get() = photos.toList()

    /** The labels the sheet's controls read. */
    val openLabel: AppText
        get() = TrailStewardTexts.status(closed = false)

    val closedLabel: AppText
        get() = TrailStewardTexts.status(closed = true)

    val reopensLabel: AppText
        get() = AppText.named("steward_reopens")

    val noticeLabel: AppText
        get() = AppText.named("steward_notice")

    val noticeHint: AppText
        get() = AppText.named("steward_notice_hint")

    val post: AppText
        get() = AppText.named("steward_post")

    /** The reopening date as the sheet shows it, or "No date". */
    val reopensText: AppText
        get() = reopensOn?.let(DateText::of) ?: AppText.named("steward_no_date")

    companion object {
        /** Whether [notice] fits the lexicon's limits as it posts. */
        fun noticeFits(notice: String): Boolean = ActivityRecord.textFits(notice.trim(), ClubTrailUpdateRecord.MAX_NOTICE_GRAPHEMES)

        /** The sheet's tags, as the trail report sheet groups them, with [selected] on. */
        fun surfaceToggles(selected: Set<String>): ImmutableList<TagToggle> = TrailReportTexts.toggles(TrailCondition.surface, selected)

        /** The on-trail tags less Closed: Open or Closed above is the status, so a tag never says otherwise. */
        fun onTrailToggles(selected: Set<String>): ImmutableList<TagToggle> = TrailReportTexts.toggles(onTrailTags, selected)

        /** The condition tags an update may carry: every one but Closed, which the status says. */
        fun postable(tags: Collection<String>): List<String> = tags.filter { it != TrailCondition.CLOSED }

        private val onTrailTags = TrailCondition.onTrail - TrailCondition.CLOSED
    }
}

sealed interface TrailStatusEvent {
    /** Closes the sheet, dropping what it held. */
    data object Close : TrailStatusEvent

    /** Open or Closed chosen. */
    data class SetClosed(val closed: Boolean) : TrailStatusEvent

    /** The reopening date chosen, or cleared. */
    data class SetReopens(val date: LocalDate?) : TrailStatusEvent

    /** Turns the condition tag [value] on or off. */
    data class Toggle(val value: String) : TrailStatusEvent

    /** Ticks or unticks the trail [uri] in the picker. */
    data class TogglePick(val uri: String) : TrailStatusEvent

    /** Leaves the picker for the rest of the sheet. */
    data object DonePicking : TrailStatusEvent

    /** Adds photos picked on the device, already re-encoded without their metadata. */
    data class AddPicked(val photos: ImmutableList<PickedPhoto>) : TrailStatusEvent {
        /** For Swift, whose export gives no initialiser to a class that takes an immutable collection (dev/ios-swift-interop). */
        constructor(photos: List<PickedPhoto>) : this(photos.toImmutableList())
    }

    data class RemovePhoto(val key: String) : TrailStatusEvent

    /** Posts the update as the club. */
    data object Post : TrailStatusEvent

    /** Signs in as the club again, so the update can be posted. */
    data object SignInAsClub : TrailStatusEvent

    data object DismissError : TrailStatusEvent
}

/** The club's own words about looking after trails (clubs/trail-stewards), which both UIs resolve. */
@Suppress("TooManyFunctions") // One per line of the club page, Our trails, and Manage club's Stewardship section.
object ClubStewardTexts {
    /** Whether [stewardship] counts now: approved, or approved and lapsing. */
    fun isActive(stewardship: ClubStewardshipView?): Boolean =
        stewardship?.state == ClubStewardshipState.APPROVED || stewardship?.state == ClubStewardshipState.LAPSING

    /** "Steward of 14 trails" on the club page, while it counts; null otherwise. */
    fun badge(stewardship: ClubStewardshipView?): AppText? =
        stewardship?.takeIf { isActive(it) }?.let { AppText.count("steward_of_trails", it.trailCount ?: 0) }

    /** An Our trails row for [trail] at [now] in [zone]. */
    fun row(trail: ClubTrailView, now: Instant, zone: TimeZone): ClubTrailRow {
        val status = trail.status
        val closed = status?.state == OfficialTrailState.CLOSED || (status == null && trail.officialStatus?.closed == true)
        val until = status?.takeIf { closed }?.let { until(it, now, zone) }
        val notice = trail.notice?.takeIf { it.expiresAt > now }?.text
        return ClubTrailRow(
            uri = trail.uri.value,
            kind = trail.kind,
            name = trail.name,
            closed = closed,
            status = TrailStewardTexts.status(closed),
            line = rowLine(notice, trail.tags.map(TrailReportTexts::tag), trail.updatedAt, now, until),
        )
    }

    /** How long a trail without an update reads "No update in 30 days". */
    val QUIET = 30.days

    /** "Until May 3" for a closure with a reopening date, as an Our trails row's line leads; null otherwise. */
    fun until(status: StewardStatus, now: Instant, zone: TimeZone): AppText? =
        status.reopensAt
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
