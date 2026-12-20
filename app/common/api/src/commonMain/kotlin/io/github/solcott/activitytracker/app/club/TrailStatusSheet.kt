package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.edit.PhotoDescriptions
import io.github.solcott.activitytracker.app.edit.PickedPhoto
import io.github.solcott.activitytracker.app.segment.ReportPhotoChoice
import io.github.solcott.activitytracker.app.segment.TagToggle
import io.github.solcott.activitytracker.app.segment.TrailReportTexts
import io.github.solcott.activitytracker.app.segment.TrailStewardTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.DateText
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ClubTrailUpdateRecord
import io.github.solcott.activitytracker.lexicon.app.TrailCondition
import io.github.solcott.activitytracker.lexicon.app.closed
import io.github.solcott.activitytracker.lexicon.app.onTrail
import io.github.solcott.activitytracker.lexicon.app.surface
import io.github.solcott.activitytracker.lexicon.app.textFits
import io.github.solcott.activitytracker.textfield.TextFieldState
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.LocalDate

// The steward's status sheet (segments/trail-updates), which a club's Our trails and a crag's Conditions card both open.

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
    /** The [photos]' description sheet and reminder (feed/photo-descriptions). */
    val descriptions: PhotoDescriptions = PhotoDescriptions(),
    /** "Posted as Draper Trail Alliance. Shows on the trail until May 3, or 90 days at most." */
    val postedAs: AppText,
    val posting: Boolean = false,
    /** Whether posting waits for the member to sign in as the club again: their session predates stewards, or there's none here. */
    val needsClubSignIn: Boolean = false,
    val error: UiError? = null,
    /** [surface]'s heading ("Surface"); null at a crag, whose four tags are one group (sites/crags). */
    val surfaceTitle: AppText? = AppText.named("trail_report_surface"),
    /** Whether the sheet offers Schedule (segments/trail-updates): Our trails' does, for any steward. */
    val offersSchedule: Boolean = false,
    /** Schedule turned on: the status applies only from Starts to Ends. Off by default; on for a race's course. */
    val scheduled: Boolean = false,
    /** Starts and Ends, as days and minutes of the day on the device's clock. */
    val startsOn: LocalDate? = null,
    val startsMinute: Int = 0,
    val endsOn: LocalDate? = null,
    val endsMinute: Int = 0,
    /** Why Starts and Ends keep Post back ("Ends must be after Starts"); null while they don't, or Schedule is off. */
    val scheduleHeld: AppText? = null,
    /** A note under Starts and Ends: for a race's course, that they're kept within the race window and 6 hours after it. */
    val scheduleNote: AppText? = null,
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

    /** Whether the reopening date shows: only with Closed chosen, and not while scheduled, when Ends says when it reopens. */
    val showsReopens: Boolean
        get() = closed == true && !scheduled

    /** Whether Starts and Ends show: Schedule is on. */
    val showsSchedule: Boolean
        get() = offersSchedule && scheduled

    /** Post needs a trail, a notice that fits, a schedule that holds, and nothing being sent. */
    val canPost: Boolean
        get() = !posting && !picking && subjects.isNotEmpty() && noticeFits && (!showsSchedule || scheduleHeld == null)

    val scheduleLabel: AppText
        get() = AppText.named("steward_schedule")

    val scheduleLine: AppText
        get() = AppText.named("steward_schedule_line")

    val startsLabel: AppText
        get() = AppText.named("steward_starts")

    val endsLabel: AppText
        get() = AppText.named("steward_ends")

    /** Starts' day, "Sat, May 16"; empty before one is set. */
    val startsDayText: AppText
        get() = startsOn?.let(DateText::weekdayDate) ?: AppText.written("")

    val endsDayText: AppText
        get() = endsOn?.let(DateText::weekdayDate) ?: AppText.written("")

    /** The times offered for Starts and Ends, as minutes of the day, every 15 minutes. */
    val timeOptions: List<Int>
        get() = (0 until MINUTES_PER_DAY step TIME_STEP).toList()

    /** A time of [minuteOfDay] on the device's clock, read with no offset of its own: "7:00 AM". */
    fun timeLabel(minuteOfDay: Int): AppText = AppText.Time(minuteOfDay * SECONDS_PER_MINUTE, 0)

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

        private const val MINUTES_PER_DAY = 24 * 60
        private const val TIME_STEP = 15
        private const val SECONDS_PER_MINUTE = 60L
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

    /** Turns Schedule on or off (segments/trail-updates). */
    data class SetScheduled(val scheduled: Boolean) : TrailStatusEvent

    /** Starts' day, or with [end] Ends' day. */
    data class ScheduleDateChanged(val end: Boolean, val date: LocalDate) : TrailStatusEvent

    /** Starts' time as a minute of the day, or with [end] Ends'. */
    data class ScheduleTimeChanged(val end: Boolean, val minuteOfDay: Int) : TrailStatusEvent
}
