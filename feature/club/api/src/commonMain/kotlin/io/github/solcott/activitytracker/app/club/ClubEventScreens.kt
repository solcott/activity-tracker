package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Immutable
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.serialization.CircuitSerializable
import io.github.solcott.activitytracker.app.MapBounds
import io.github.solcott.activitytracker.app.MapCircle
import io.github.solcott.activitytracker.app.MapDirections
import io.github.solcott.activitytracker.app.PublishesNew
import io.github.solcott.activitytracker.app.RouteMap
import io.github.solcott.activitytracker.app.SignInAgainNotice
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.activitylist.ActivityListEvent
import io.github.solcott.activitytracker.app.moderation.Revealed
import io.github.solcott.activitytracker.app.segment.SegmentTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.DateText
import io.github.solcott.activitytracker.app.text.ErrorTexts
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.app.ui.StatusMark
import io.github.solcott.activitytracker.data.activity.ExportedFile
import io.github.solcott.activitytracker.data.clubs.ClubEventTimes
import io.github.solcott.activitytracker.data.clubs.EventIcs
import io.github.solcott.activitytracker.data.clubs.RsvpAnswer
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.training.PaceUnit
import io.github.solcott.activitytracker.data.units.UnitConversions
import io.github.solcott.activitytracker.data.units.UnitFactors
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.ClubEventAttendee
import io.github.solcott.activitytracker.lexicon.app.ClubEventDetailsRecord
import io.github.solcott.activitytracker.lexicon.app.ClubEventKind
import io.github.solcott.activitytracker.lexicon.app.ClubEventView
import io.github.solcott.activitytracker.lexicon.app.ClubViewBasic
import io.github.solcott.activitytracker.lexicon.app.CourseGrantRequest
import io.github.solcott.activitytracker.lexicon.app.CourseGrantView
import io.github.solcott.activitytracker.lexicon.app.GetRaceBoard
import io.github.solcott.activitytracker.lexicon.app.MIN_CAP
import io.github.solcott.activitytracker.lexicon.app.PaceGroupView
import io.github.solcott.activitytracker.lexicon.app.RaceEntry
import io.github.solcott.activitytracker.lexicon.app.RaceSegmentView
import io.github.solcott.activitytracker.lexicon.app.RaceState
import io.github.solcott.activitytracker.lexicon.app.RaceView
import io.github.solcott.activitytracker.lexicon.app.RaceViewerState
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import io.github.solcott.activitytracker.lexicon.app.cancelled
import io.github.solcott.activitytracker.lexicon.app.full
import io.github.solcott.activitytracker.lexicon.community.CalendarEventRecord
import io.github.solcott.activitytracker.lexicon.community.CalendarRsvpStatus
import io.github.solcott.activitytracker.lexicon.community.MAX_DESCRIPTION_GRAPHEMES
import io.github.solcott.activitytracker.lexicon.community.MAX_NAME_GRAPHEMES
import io.github.solcott.activitytracker.lexicon.graphemeCount
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.e7ToDegrees
import io.github.solcott.activitytracker.textfield.TextFieldState
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import io.github.solcott.dataresult.Origin
import io.github.solcott.uistate.ContentState
import io.github.solcott.uistate.LoadStatus
import io.github.solcott.uistate.PagedState
import io.github.solcott.uistate.hasLoaded
import io.github.solcott.uistate.pagedStateOf
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime

/** A club event's page (clubs/club-events). [club] is the club's DID, [rkey] the event's record key in its events space. */
@CircuitSerializable(SessionScope::class)
data class ClubEventScreen(val club: String, val rkey: String) : Screen {
    /** The event's repo-style URI, as the AppView names it. */
    val uri: AtUri
        get() = AtUri.of(Did(club), Nsid.CALENDAR_EVENT, rkey)

    companion object {
        /** The page of the event at [uri] (a club's events-space record, as the AppView names it); null for a URI with no record key. */
        fun of(uri: String): ClubEventScreen? = AtUri(uri).let { at -> at.rkey?.let { ClubEventScreen(at.authority, it) } }
    }
}

/** An event as its page loaded it: the event, its club, the club's cover, and who answered (null for a non-member). */
@Immutable
data class ClubEventPage(
    val event: ClubEventView,
    val club: ClubViewBasic,
    val cover: String? = null,
    val attendees: ImmutableList<ClubEventAttendee>? = null,
)

/** One group of Who's coming: a pace group's Going then Maybe, those with none, or the waitlist. */
@Immutable
data class AttendeeSection(
    /** The pace group's name, "Waitlist", or null for the answers with no group in an event without groups. */
    val title: AppText?,
    val people: ImmutableList<ClubEventAttendee>,
)

/** What the event page asks before it acts. */
enum class ClubEventConfirm {
    Cancel,
    Delete,
}

@Immutable
data class ClubEventState(
    val club: String,
    val rkey: String,
    /** The event, its club and its answers; its data null until loaded, and when the event isn't there any more. */
    val content: ContentState<ClubEventPage?> = ContentState(null),
    /** Who went: the linked rides the viewer may see, after the event, for members; loaded only then. */
    val activities: PagedState<ActivityView, Unit> = pagedStateOf(),
    val viewerDid: String = "",
    val revealed: Revealed = Revealed(),
    /** Whether the event has ended by the device's clock. */
    val past: Boolean = false,
    /**
     * The viewer's answer as shown: the one just sent, ahead of the AppView, or the AppView's; a `CalendarRsvpStatus`, or null for none.
     */
    val answer: String? = null,
    /** The pace group the viewer chose, or null for none. */
    val paceGroup: String? = null,
    /** Whether an answer is on its way. */
    val answering: Boolean = false,
    /** The answer waiting for a pace group: the picker is open, and sends it once one is chosen. */
    val choosingGroupFor: RsvpAnswer? = null,
    /** Whether the last answer was refused for the session's scope: undone, with the sign-in-again note over the bar. */
    val refused: Boolean = false,
    /** Whether the session's scope covers answering at all; without, the bar shows the sign-in note instead. */
    val canAnswerHere: Boolean = true,
    /** Why the last action failed, until dismissed. */
    val error: UiError? = null,
    /** The question asked before Cancel or Delete, or null. */
    val confirm: ClubEventConfirm? = null,
    /** Whether Who's coming lists everyone, after "All 23". */
    val showingAll: Boolean = false,
    /** Whether the organiser's actions wait for them to sign in as the club again. */
    val needsClubSignIn: Boolean = false,
    /** Whether an organiser's action (cancel, delete) is on its way. */
    val acting: Boolean = false,
    /** Whether the viewer may organise this club's events: an owner, admin or moderator. */
    val organiser: Boolean = false,
    /** Whether the AppView answered that there's no such event: deleted, or never there. */
    val notFound: Boolean = false,
    /**
     * The time the race's band is read at, which the presenter ticks on each minute and at the window's boundaries (clubs/race-events);
     * null to go by the AppView's state.
     */
    val now: Instant? = null,
    /** A live or finished race's first three and the viewer's own place, for the Results card; null until read, and for any other event. */
    val raceBoard: GetRaceBoard.Output? = null,
    /** Why the Results card's board couldn't be read, while none has been. */
    val raceBoardError: UiError? = null,
    /** Whether the viewer is shown on the race's results, as they last chose here or the AppView said (segments/race-boards). */
    val raceShown: Boolean = false,
    /** Whether their choice is on its way. */
    val raceChoosing: Boolean = false,
    /** Whether the last choice was refused for the session's scope: undone, with the sign-in-again note over the switch. */
    val raceRefused: Boolean = false,
    /** Whether the session's scope covers the choice at all; without, the switch shows the sign-in note instead. */
    val canChooseRace: Boolean = true,
    val eventSink: (ClubEventEvent) -> Unit = {},
) : CircuitUiState {
    /** The loaded page, typed for Swift. */
    val page: ClubEventPage?
        get() = content.data

    /** The loaded event, typed for Swift. */
    val event: ClubEventView?
        get() = content.data?.event

    /** Whether the viewer is a member: the AppView lists who's coming only to members. */
    val isMember: Boolean
        get() = content.data?.attendees != null

    /** Whether the RSVP bar shows: to members while the event is upcoming and not cancelled. */
    val showsBar: Boolean
        get() = isMember && !past && event?.cancelled == false

    /** The muted line in the bar's place on a cancelled event, for members; null otherwise. */
    val cancelledLine: AppText?
        get() = AppText.named("club_event_was_cancelled").takeIf { isMember && !past && event?.cancelled == true }

    /** The answer shown as chosen in the bar, or null for none. */
    val shownAnswer: RsvpAnswer?
        get() = RsvpAnswer.of(answer)

    /** Whether the bar's answers take a tap: not while one is on its way, nor while the sign-in-again note shows. */
    val canAnswer: Boolean
        get() = !answering && signInNotice == null

    /** The sign-in-again note over the bar, after a refusal or for a session whose scope can't answer; null otherwise. */
    val signInNotice: SignInAgainNotice?
        get() = SignInAgainNotice.of(null, refused || !canAnswerHere, UiError.Kind.SignInAgain)

    /**
     * What the bar says first: "Full · you'll be on the waitlist" before a Going answer to a full event, or the viewer's waitlist place.
     */
    val barLine: AppText?
        get() {
            val event = event ?: return null
            event.viewer
                ?.waitlistPlace
                ?.takeIf { answer == CalendarRsvpStatus.GOING }
                ?.let {
                    return ClubEventTexts.waitlistPlace(it)
                }
            return AppText.named("club_event_full_waitlist").takeIf { event.full && answer != CalendarRsvpStatus.GOING }
        }

    /** The bar's three answers' labels, in the control's order. */
    val answerLabels: ImmutableList<AppText>
        get() = RsvpAnswer.entries.map(::answerLabel).toImmutableList()

    fun answerLabel(answer: RsvpAnswer): AppText =
        AppText.named(
            when (answer) {
                RsvpAnswer.GOING -> "club_event_rsvp_going"
                RsvpAnswer.MAYBE -> "club_event_rsvp_maybe"
                RsvpAnswer.NOT_GOING -> "club_event_rsvp_not_going"
            },
        )

    /** The pace group chip's label: the chosen group's name, or "Choose a pace group"; null for an event without groups. */
    val groupChip: AppText?
        get() {
            val groups = event?.paceGroups?.takeIf { it.isNotEmpty() } ?: return null
            return groups.firstOrNull { it.id == paceGroup }?.let { AppText.written(it.name) } ?: AppText.named("club_event_choose_group")
        }

    /** The event's pace groups, a copy Swift can read. */
    val paceGroups: List<PaceGroupView>
        get() = event?.paceGroups.orEmpty().toList()

    /** Whether [group] is the viewer's own, tinted. */
    fun isOwnGroup(group: PaceGroupView): Boolean = group.id == paceGroup && answer != null && answer != CalendarRsvpStatus.NOT_GOING

    /** A pace group's pace, in [units], or null for none. */
    fun pace(group: PaceGroupView, units: UnitSystem): AppText? = ClubEventTexts.pace(group, event?.sportGroup, units)

    /**
     * The date line, "Sat, Dec 6 · 6:30 AM – 8:30 AM"; on a race "Meet-up: Sat, …", since its band gives the course's own hours beside it.
     */
    val dateLine: AppText?
        get() = event?.let { shown -> ClubEventTexts.dateLine(shown).let { if (shown.race != null) RaceTexts.meetUp(it) else it } }

    /** The event's states (Cancelled, Time changed, Full), as status badges. */
    val badges: List<StatusMark>
        get() = event?.let(ClubEventTexts::badges).orEmpty()

    /** The kind with its sport, "Workout · Ride", or a race's sport alone: its Race mark says what it is. */
    val kindLine: AppText?
        get() = event?.let(ClubEventTexts::kindLine)

    /** The sport's image beside [kindLine], by its drawable's name; null for an event with no sport. */
    val sportIcon: String?
        get() = ClubEventTexts.sportIcon(event?.sportGroup)

    /** What the event says about itself; a getter, since Swift export drops a member named `description`. */
    val about: String?
        get() = event?.description?.takeIf { it.isNotBlank() }

    /** The meeting point in degrees, or null without one. */
    val meetingPoint: GeoPoint?
        get() = event?.meetingPoint?.let { point -> GeoPoint(point.lat.e7ToDegrees(), point.lng.e7ToDegrees()) }

    /** The meeting point as a ring on a map, labelled "Meet here"; null without one. */
    val meetingCircle: MapCircle?
        get() = meetingPoint?.let { MapCircle(it, MEETING_RADIUS_M, ClubEventTexts.meetHere) }

    /** The bounds the meeting point's map frames. */
    val meetingBounds: MapBounds?
        get() = meetingCircle?.let { circle ->
            val ring = circle.ring()
            MapBounds.of(ring + ring.map { GeoPoint(it.lat + (it.lat - circle.center.lat) * MEETING_PAD, it.lng) })
        }

    /** A link that opens directions to the meeting point in the platform's maps; null without one. */
    val directionsUrl: String?
        get() = meetingPoint?.let(MapDirections::to)

    /** The event as an iCalendar file for Add to calendar, stamped [now]; null until loaded. */
    fun calendarFile(now: Instant): ExportedFile? = event?.let {
        ExportedFile(EventIcs.fileName(it), EventIcs.MIME_TYPE, EventIcs.of(it, now).encodeToByteArray())
    }

    /** Add to calendar's label. */
    val addToCalendar: AppText
        get() = AppText.named("club_event_add_to_calendar")

    /** The route's line (precision 5), or null for none. */
    /** The route as the native map draws it, or null without one. */
    val routeMap: RouteMap?
        get() = routeLine?.let { RouteMap.of(it) }

    val routeLine: String?
        get() = event?.route?.line?.takeIf { it.isNotBlank() }

    /** Who's coming by pace group: each group's Going then Maybe, then those with no group, then the waitlist; empty for a non-member. */
    val attendeeSections: List<AttendeeSection>
        get() {
            val all = content.data?.attendees ?: return emptyList()
            val counted = all.filter { it.rsvp != CalendarRsvpStatus.NOT_GOING }
            val sections = sectionsOf(counted)
            if (showingAll) return sections
            var left = ATTENDEES_SHOWN
            return sections.mapNotNull { section ->
                val shown = section.people.take(left)
                left -= shown.size
                section.copy(people = shown.toImmutableList()).takeIf { shown.isNotEmpty() }
            }
        }

    /** "All 23", after the first 8 of Who's coming; null when they all show. */
    val allAttendees: AppText?
        get() {
            val count = content.data?.attendees.orEmpty().count { it.rsvp != CalendarRsvpStatus.NOT_GOING }
            return AppText.count("club_event_all_attendees", count).takeIf { !showingAll && count > ATTENDEES_SHOWN }
        }

    private fun sectionsOf(people: List<ClubEventAttendee>): List<AttendeeSection> {
        val (waiting, answered) = people.partition { it.waitlisted == true }
        val groups = event?.paceGroups.orEmpty()
        fun ordered(list: List<ClubEventAttendee>) = list.sortedBy { if (it.rsvp == CalendarRsvpStatus.INTERESTED) 1 else 0 }
        return buildList {
            groups.forEach { group ->
                val members = ordered(answered.filter { it.paceGroup == group.id })
                if (members.isNotEmpty()) add(AttendeeSection(AppText.written(group.name), members.toImmutableList()))
            }
            val loose = ordered(answered.filter { a -> groups.none { it.id == a.paceGroup } })
            if (loose.isNotEmpty()) {
                val title = if (groups.isEmpty()) null else AppText.named("club_event_no_group")
                add(AttendeeSection(title, loose.toImmutableList()))
            }
            if (waiting.isNotEmpty()) add(AttendeeSection(AppText.named("club_event_waitlist"), waiting.toImmutableList()))
        }
    }

    /** An attendee's answer badge: Maybe for Maybe, nothing for Going. */
    fun attendeeBadge(attendee: ClubEventAttendee): AppText? =
        AppText.named("club_event_answer_maybe").takeIf { attendee.rsvp == CalendarRsvpStatus.INTERESTED }

    /** Whether Who went shows: to members, after the event. */
    val showsWhoWent: Boolean
        get() = isMember && past

    /** Who went's loaded rides, a copy Swift can read. */
    val activityItems: List<ActivityView>
        get() = activities.items.toList()

    /** Whether the ⋯ menu offers Edit, Cancel and Delete: to organisers; Cancel only while it isn't. */
    val offersEdit: Boolean
        get() = organiser && event != null

    val offersCancel: Boolean
        get() = organiser && event?.cancelled == false && !past

    /** The confirm dialog's title and body, for [confirm]. */
    fun confirmTitle(confirm: ClubEventConfirm): AppText =
        AppText.named(if (confirm == ClubEventConfirm.Cancel) "club_event_cancel_title" else "club_event_delete_title")

    /** The dialog's destructive action, named for what [confirm] does. */
    fun confirmLabel(confirm: ClubEventConfirm): AppText =
        AppText.named(if (confirm == ClubEventConfirm.Cancel) "club_event_cancel" else "club_event_delete")

    fun confirmBody(confirm: ClubEventConfirm): AppText =
        AppText.named(if (confirm == ClubEventConfirm.Cancel) "club_event_cancel_body" else "club_event_delete_body")

    /** The event's race, or null for an event that isn't one (clubs/race-events). */
    val race: RaceView?
        get() = event?.race

    /** The race's band under the title at [now]; null for an event that isn't a race. */
    val raceBand: RaceBand?
        get() = event?.let { RaceTexts.band(it, now) }

    /** "Race", the mark beside the kind; null for an event that isn't a race. */
    val raceMark: AppText?
        get() = event?.let(ClubEventTexts::raceMark)

    private val raceState: String?
        get() = race?.let { ClubEventTexts.raceState(it, now) }

    /** The course segments in race order, a copy Swift can read. */
    val course: List<RaceSegmentView>
        get() = race?.course.orEmpty().toList()

    /** The course as the map draws it, in order, with its start and finish; null without a race or a line. */
    val courseLine: RaceCourseLine?
        get() = race?.let(RaceTexts::courseLine)

    /** Whether the page shows the Results card: for any race that wasn't cancelled. */
    val showsResults: Boolean
        get() = raceState.let { it != null && it != RaceState.CANCELLED }

    /** "Results open when the race starts", the Results card's line while the race is upcoming; null once it's open. */
    val resultsNote: AppText?
        get() = RaceTexts.resultsOpen.takeIf { raceState == RaceState.UPCOMING }

    /** The Results card's first three, once the race is open and its board has been read. */
    val topResults: List<RaceEntry>
        get() = raceBoard?.entries.orEmpty().take(RESULTS_SHOWN).takeIf { resultsNote == null }.orEmpty()

    /** The viewer's own place when the board lists them below the first three, for its own row in the Results card. */
    val ownResult: RaceViewerState?
        get() = raceBoard?.viewer?.takeIf { resultsNote == null && it.finish != null && (it.rank ?: 0) > RESULTS_SHOWN }

    /** The one day the Results card's finishes started on, said once under its heading for a one-day race; null otherwise. */
    val sharedResultsDay: AppText?
        get() = RaceTexts.sharedDay(topResults.map { it.finish } + listOfNotNull(ownResult?.finish))

    /** [entry]'s day line in the Results card: none while [sharedResultsDay] says it once. */
    fun resultDay(entry: RaceEntry): AppText? = RaceTexts.rowDay(entry.finish, sharedResultsDay)

    /** The viewer's own row's day line in the Results card: none while [sharedResultsDay] says it once. */
    val ownResultDay: AppText?
        get() = ownResult?.finish?.let { RaceTexts.rowDay(it, sharedResultsDay) }

    /** Whether [entry] is the viewer's own, marked as theirs. */
    fun isOwnResult(entry: RaceEntry): Boolean = entry.athlete.did.value == viewerDid

    /** "No one listed yet" when an open race's board lists no one; null otherwise. */
    val resultsEmpty: AppText?
        get() = RaceTexts.boardEmpty.takeIf { resultsNote == null && raceBoard != null && raceBoard.entries.isEmpty() }

    /** What the Results card says with Retry ([ClubEventEvent.Retry]) when it has nothing to list because the board couldn't be read. */
    val resultsError: UiError?
        get() = raceBoardError.takeIf { resultsNote == null && raceBoard == null }

    /** Whether the bar offers "Show me on this race's results": to members of a race that wasn't cancelled. */
    val showsRaceSwitch: Boolean
        get() = isMember && showsResults

    /** Whether the switch takes a tap: not while a choice is on its way, nor while the sign-in-again note shows. */
    val canSwitchRace: Boolean
        get() = !raceChoosing && raceSignInNotice == null

    /** The sign-in-again note over the switch, after a refusal or for a session whose scope can't make the choice; null otherwise. */
    val raceSignInNotice: SignInAgainNotice?
        get() = SignInAgainNotice.of(null, showsRaceSwitch && (raceRefused || !canChooseRace), UiError.Kind.SignInAgain)

    /** "This event isn't available": what a deleted or refused event's page says once loaded. */
    val unavailable: AppText
        get() = AppText.named("club_event_unavailable")

    companion object {
        /** How many results the Results card lists. */
        const val RESULTS_SHOWN = 3
        private const val ATTENDEES_SHOWN = 8
        private const val MEETING_RADIUS_M = 60
        private const val MEETING_PAD = 6.0
    }
}

sealed interface ClubEventEvent {
    data object Back : ClubEventEvent

    data object Retry : ClubEventEvent

    /** One of the bar's answers; Going or Maybe with groups and none chosen opens the picker first. */
    data class Answer(val answer: RsvpAnswer) : ClubEventEvent

    /** Opens the pace group picker from the chip. */
    data object ChooseGroup : ClubEventEvent

    /** A pace group chosen in the picker, or null to close it unchosen; sends the answer it waited for. */
    data class GroupChosen(val group: String?) : ClubEventEvent

    data object SignInAgain : ClubEventEvent

    data object ShowAll : ClubEventEvent

    data class OpenMember(val did: String) : ClubEventEvent

    data object OpenClub : ClubEventEvent

    data object Edit : ClubEventEvent

    /** Asks before Cancel or Delete. */
    data class Ask(val confirm: ClubEventConfirm) : ClubEventEvent

    /** The question answered: true acts, false keeps the event. */
    data class Confirmed(val yes: Boolean) : ClubEventEvent

    data object SignInAsClub : ClubEventEvent

    data object LoadMoreActivities : ClubEventEvent

    data object RetryActivities : ClubEventEvent

    data class Activity(val event: ActivityListEvent) : ClubEventEvent

    data object DismissError : ClubEventEvent

    /** "Show me on this race's results" turned on or off (segments/race-boards). */
    data class ShowOnResults(val shown: Boolean) : ClubEventEvent

    /** Opens the race's board from All results. */
    data object OpenRaceBoard : ClubEventEvent

    /** Opens a course segment, by its URI. */
    data class OpenSegment(val uri: String) : ClubEventEvent

    /** Opens a result's activity, by its URI. */
    data class OpenResult(val activity: String) : ClubEventEvent
}

/** The create and edit sheet (clubs/club-events): a new event in [club] (its DID), or the event [rkey] edited. */
@CircuitSerializable(SessionScope::class) data class ClubEventEditScreen(val club: String, val rkey: String? = null) : Screen

/** A pace group as the form holds it: its id, its name being typed, and its pace in mm/s or none. */
@Immutable data class PaceGroupField(val id: String, val name: TextFieldState, val pace: Int? = null)

/** A route the form offers: a starred segment, by its strong ref's URI and CID. */
@Immutable data class EventRouteChoice(val uri: String, val cid: String, val name: String)

/**
 * A course segment as the Race card holds it (clubs/race-events): by its strong ref's URI and CID (empty for a stored segment, whose stored
 * reference the save keeps), its name and its length.
 */
@Immutable
data class RaceCourseField(val uri: String, val cid: String, val name: String, val distanceMeters: Long) {
    /** Its length in [units]: "3.2 km". */
    fun length(units: UnitSystem): AppText = StatText.distance(distanceMeters.toDouble(), units)
}

@Immutable
data class ClubEventEditState(
    val club: String,
    /** Editing an event that exists, rather than making one. */
    val editing: Boolean = false,
    /** The edited event's load (ui/content-loading): loaded from the start for a new event; the fields wait until it has. */
    val content: ContentState<Unit> = ContentState(Unit, Origin.Network, LoadStatus.Idle),
    val title: TextFieldState,
    /** What the event says about itself; `about`, since Swift export drops a member named `description`. */
    val about: TextFieldState,
    /** A `ClubEventKind` value. */
    val kind: String = ClubEventKind.WORKOUT,
    /** A segment sport group, or null for none. */
    val sportGroup: String? = null,
    /** The start's date, in [timeZone]. */
    val date: LocalDate,
    /** The start's minute of the day, in [timeZone]. */
    val startMinute: Int,
    val durationMinutes: Int = DEFAULT_DURATION_MINUTES,
    /** The meeting point's IANA zone. */
    val timeZone: String,
    /** Every zone the form offers, by IANA name. */
    val zones: ImmutableList<String> = persistentListOf(),
    /** The meeting point, 1e-7 degrees; null until the pin is placed or a place chosen. */
    val pinLat: Int? = null,
    val pinLng: Int? = null,
    val meetingName: TextFieldState,
    /** The meeting point's place search, by name. */
    val placeSearch: PlaceSearchFields = PlaceSearchFields(),
    val routes: ImmutableList<EventRouteChoice> = persistentListOf(),
    val route: EventRouteChoice? = null,
    val paceGroups: ImmutableList<PaceGroupField> = persistentListOf(),
    val cap: Int? = null,
    val weekly: Boolean = false,
    /** Whether the edited event belongs to a series, so Save asks This event or This and following. */
    val inSeries: Boolean = false,
    /** The scope question is open. */
    val askingScope: Boolean = false,
    val saving: Boolean = false,
    /** Why the last save failed; everything entered stays. */
    val error: UiError? = null,
    /** Whether Save waits for the organiser to sign in as the club again. */
    val needsClubSignIn: Boolean = false,
    /**
     * Whether the club may hold races (clubs/race-events): the edited event's `canRace`, or for a new event whether the club is a race
     * organizer (its kind, or the organization it acts for). Only organisers reach the form, so this is also who may mark one.
     */
    val raceAllowed: Boolean = false,
    /** "This is a race" turned on. */
    val race: Boolean = false,
    /** The course, in race order. */
    val course: ImmutableList<RaceCourseField> = persistentListOf(),
    /** The course picker's search, by name, among the event's sport's segments. */
    val courseSearch: TextFieldState = textFieldStateOf(""),
    /** What the search found, the segments already on the course left out. */
    val courseResults: ImmutableList<RaceCourseField> = persistentListOf(),
    val courseSearching: Boolean = false,
    /** Why the last course search failed; null once one is asked again. */
    val courseSearchError: UiError? = null,
    /** The window's opening and closing, as dates and minutes of the day in [timeZone]; they default to the event's start and end. */
    val windowStartDate: LocalDate = date,
    val windowStartMinute: Int = startMinute,
    val windowEndDate: LocalDate = date,
    val windowEndMinute: Int = startMinute,
    /**
     * Whether the club's organization is verified, so the Race card's Course closures row offers asking (segments/trail-updates):
     * `CourseGrantTexts.isVerified` over the club's view.
     */
    val organizerVerified: Boolean = false,
    /** The race's course grant as the AppView serves it to the club's organizers; null when it asks for none (or isn't saved yet). */
    val courseGrant: CourseGrantView? = null,
    /** Whether the race asks for a course grant, as it will be saved: Ask to close the course turns it on, Withdraw off. */
    val grantAsked: Boolean = false,
    /** The request's contact and note on the land managers' permission, written for operators. */
    val grantContact: TextFieldState = textFieldStateOf(""),
    val grantAbout: TextFieldState = textFieldStateOf(""),
    /** Whether the form changed the course or the window since the event loaded, which sets a decided grant back to waiting. */
    val grantChanged: Boolean = false,
    /** The Course closures sheet is open. */
    val grantSheetOpen: Boolean = false,
    /** Who the course crosses, land managers first, once the sheet has loaded them. */
    val crossings: ImmutableList<CourseCrossingRow> = persistentListOf(),
    val crossingsLoading: Boolean = false,
    /** Why the crossings failed to load; the sheet offers Retry. */
    val crossingsError: UiError? = null,
    val eventSink: (ClubEventEditEvent) -> Unit = {},
) : CircuitUiState, PublishesNew {
    /** Every sport group, in the app's order. */
    val sportOptions: ImmutableList<String>
        get() = SegmentSportGroup.all.toImmutableList()

    /** Every kind, in order. */
    val kindOptions: ImmutableList<String>
        get() = ClubEventKind.all.toImmutableList()

    val titleLength: Int
        get() = graphemeCount(title.text.toString().trim())

    val aboutLength: Int
        get() = graphemeCount(about.text.toString().trim())

    val titleValid: Boolean
        get() = titleLength in 1..CalendarEventRecord.MAX_NAME_GRAPHEMES

    val aboutValid: Boolean
        get() = aboutLength <= CalendarEventRecord.MAX_DESCRIPTION_GRAPHEMES

    val paceGroupsValid: Boolean
        get() =
            paceGroups.size <= ClubEventDetailsRecord.MAX_PACE_GROUPS &&
                paceGroups.all {
                    val name = it.name.text.toString().trim()
                    name.isNotEmpty() && graphemeCount(name) <= ClubEventDetailsRecord.PaceGroup.MAX_NAME_GRAPHEMES
                }

    /** Whether the form offers another pace group. */
    val canAddPaceGroup: Boolean
        get() = paceGroups.size < ClubEventDetailsRecord.MAX_PACE_GROUPS

    val hasMeetingPoint: Boolean
        get() = pinLat != null && pinLng != null && meetingName.text.isNotBlank()

    /** Whether the edited event has loaded, so the form shows; a new event's has from the start. */
    val loaded: Boolean
        get() = content.hasLoaded

    /** Save is enabled within the limits, once loaded, with a meeting point, while it isn't already saving. */
    val canSave: Boolean
        get() = loaded && held == null && !saving

    /**
     * What keeps Save back, in the form's order, for the bar to say: the title, the description, a workout's sport, the duration, the
     * meeting point, the cap and the pace groups. Null once the form can post.
     */
    val held: AppText?
        get() =
            when {
                titleLength == 0 -> AppText.named("club_event_held_title")
                !titleValid -> AppText.named("club_event_held_title_long")
                !aboutValid -> AppText.named("club_event_held_about_long")
                kind == ClubEventKind.WORKOUT && sportGroup == null -> AppText.named("club_event_held_sport")
                durationMinutes <= 0 -> AppText.named("club_event_held_duration")
                pinLat == null || pinLng == null -> AppText.named("club_event_held_meeting_point")
                meetingName.text.isBlank() -> AppText.named("club_event_held_meeting_name")
                cap != null && cap !in ClubEventDetailsRecord.MIN_CAP..ClubEventDetailsRecord.MAX_CAP ->
                    AppText.named(
                        "club_event_held_cap",
                        AppText.whole(ClubEventDetailsRecord.MIN_CAP),
                        AppText.whole(ClubEventDetailsRecord.MAX_CAP),
                    )
                paceGroups.size > ClubEventDetailsRecord.MAX_PACE_GROUPS ->
                    AppText.count("club_event_held_pace_groups_many", ClubEventDetailsRecord.MAX_PACE_GROUPS)
                !paceGroupsValid -> AppText.named("club_event_held_pace_group_names")
                else -> raceHeld
            }

    /** Whether the form offers "This is a race": when the club may hold races, for a workout with a sport (clubs/race-events). */
    val offersRace: Boolean
        get() = raceAllowed && kind == ClubEventKind.WORKOUT && sportGroup != null

    /** Whether the Race card shows and the race is saved with the event. */
    val raceOn: Boolean
        get() = race && offersRace

    /** Whether the form offers Kind: not while it's a race, whose kind is settled (clubs/race-events) and which reads as a race. */
    val showsKind: Boolean
        get() = !raceOn

    /** The window's opening, in [timeZone]. */
    val windowStart: Instant
        get() = at(windowStartDate, windowStartMinute)

    /** The window's closing, in [timeZone]. */
    val windowEnd: Instant
        get() = at(windowEndDate, windowEndMinute)

    private fun at(day: LocalDate, minute: Int): Instant =
        LocalDateTime(day, LocalTime.fromSecondOfDay((minute * SECONDS_PER_MINUTE).toInt())).toInstant(ClubEventTimes.zoneOf(timeZone))

    /**
     * Why the race keeps Save back: no course, a window that closes before it opens, or one longer than 31 days, then a course grant
     * request without a contact or with text over its limits; null when it doesn't.
     */
    val raceHeld: AppText?
        get() =
            when {
                !raceOn -> null
                course.isEmpty() -> AppText.named("race_held_course")
                windowEnd <= windowStart -> AppText.named("race_held_window")
                windowEnd - windowStart > MAX_RACE_WINDOW -> AppText.named("race_held_window_long")
                grantAsked && grantContact.text.isBlank() -> AppText.named("race_held_grant_contact")
                grantAsked && !grantTextsFit -> AppText.named("race_held_grant_long")
                else -> null
            }

    /** Whether the request's contact and note fit their limits, as they're saved (trimmed). */
    val grantTextsFit: Boolean
        get() =
            graphemeCount(grantContact.text.toString().trim()) <= CourseGrantRequest.MAX_CONTACT_GRAPHEMES &&
                graphemeCount(grantAbout.text.toString().trim()) <= CourseGrantRequest.MAX_ABOUT_GRAPHEMES

    /** The grant's state as the Course closures row shows it, a `CourseGrantTexts` state. */
    val grantState: String
        get() = CourseGrantTexts.state(courseGrant, grantAsked, grantChanged)

    /** The row's badge: Not asked, Waiting, Approved, Declined, Revoked or "Changed · waiting". */
    val grantBadge: StatusMark
        get() = CourseGrantTexts.badge(grantState)

    /** Whether the sheet offers Ask to close the course: the organization is verified and the race doesn't ask yet. */
    val offersAskGrant: Boolean
        get() = organizerVerified && !grantAsked

    /** Whether the sheet offers Withdraw: the race asks, whatever the organization's verification now. */
    val offersWithdrawGrant: Boolean
        get() = grantAsked

    /** Whether the row says to verify the organization first, in place of its badge: not verified, and nothing asked. */
    val grantNeedsVerifying: Boolean
        get() = !organizerVerified && !grantAsked

    /** The row's summary: "Verify your organization first" until it's verified, else none (the badge says the state). */
    val grantRowLine: AppText?
        get() = CourseGrantTexts.verifyFirst.takeIf { grantNeedsVerifying }

    /** Whether the sheet notes the change is saved with the event: asking or withdrawing differs from what the AppView has. */
    val grantPending: Boolean
        get() = grantAsked != (courseGrant != null)

    /** When the grant ends: the window's close plus 6 hours, in [timeZone]. */
    val grantEnd: Instant
        get() = windowEnd + COURSE_GRANT_GRACE

    /**
     * The grant window, the race window and 6 hours after it, on the event's clock: "Sat, May 16 · 7:00 AM – 8:00 PM" within a day, else
     * both days.
     */
    val grantWindowText: AppText
        get() {
            val zone = ClubEventTimes.zoneOf(timeZone)
            val end = grantEnd.toLocalDateTime(zone)
            val endMinute = end.hour * MINUTES_PER_HOUR + end.minute
            return if (windowStartDate == end.date) {
                AppText.dotted(DateText.weekdayDate(windowStartDate), AppText.range(startLabel(windowStartMinute), startLabel(endMinute)))
            } else {
                AppText.range(windowStartText, AppText.dotted(DateText.weekdayDate(end.date), startLabel(endMinute)))
            }
        }

    /** The crossings, a copy Swift can read. */
    val shownCrossings: List<CourseCrossingRow>
        get() = crossings.toList()

    /** Whether the sheet says the course crosses no one: loaded, with none. */
    val crossesNoOne: Boolean
        get() = !crossingsLoading && crossingsError == null && crossings.isEmpty()

    /** The Course row's summary: "4 segments", or "No segments yet". */
    val courseSummary: AppText
        get() = RaceTexts.courseSummary(course.size)

    /**
     * The Window row's summary: "Sat, May 16 · 7:00 AM – 2:00 PM" when it opens and closes on one day, else both days, "Sat, May 16 · 7:00
     * AM – Sun, May 17 · 2:00 PM".
     */
    val windowSummary: AppText
        get() =
            if (windowStartDate == windowEndDate) {
                AppText.dotted(
                    DateText.weekdayDate(windowStartDate),
                    AppText.range(startLabel(windowStartMinute), startLabel(windowEndMinute)),
                )
            } else {
                AppText.range(windowStartText, windowEndText)
            }

    /** The window's opening: "Sat, May 16 · 7:00 AM". */
    val windowStartText: AppText
        get() = AppText.dotted(DateText.weekdayDate(windowStartDate), startLabel(windowStartMinute))

    /** The window's closing: "Sat, May 16 · 2:00 PM". */
    val windowEndText: AppText
        get() = AppText.dotted(DateText.weekdayDate(windowEndDate), startLabel(windowEndMinute))

    /** Whether the picker offers another segment: fewer than 20 on the course. */
    val canAddCourse: Boolean
        get() = course.size < RaceView.MAX_COURSE

    /** Whether the [index]th course segment can move earlier or later. */
    fun canMoveUp(index: Int): Boolean = index in 1..course.lastIndex

    fun canMoveDown(index: Int): Boolean = index in 0 until course.lastIndex

    /** A course search is under way or has results, so the Course strip opens where it is. */
    val hasCourseSearch: Boolean
        get() = courseSearch.text.isNotBlank() || courseResults.isNotEmpty()

    /** Under the search: why it failed, or "No segments of this sport match" once it finds nothing; null otherwise. */
    val courseSearchNote: AppText?
        get() =
            courseSearchError?.let(ErrorTexts::of)
                ?: RaceTexts.courseSearchNone.takeIf {
                    !courseSearching && courseResults.isEmpty() && courseSearch.text.trim().length >= MIN_COURSE_QUERY
                }

    /** The weekly toggle is offered only for a new event that isn't a race, which is held once. */
    val offersWeekly: Boolean
        get() = !editing && !raceOn

    /** The page's title. */
    val pageTitle: AppText
        get() = AppText.named(if (editing) "club_event_edit_title" else "club_event_new_title")

    /** The publish bar's title (DESIGN.md "Save bar"): "Posts the event". */
    override val publishTitle: AppText
        get() = AppText.named("club_event_publish")

    /** The bar's line: what it posts, "Sat, Dec 6 · 2 pace groups · for members", or what keeps Save back ([held]) once loaded. */
    override val publishLine: AppText
        get() {
            if (loaded)
                held?.let {
                    return it
                }
            val day = DateText.weekdayDate(date)
            val groups = paceGroups.size.takeIf { it > 0 }?.let { AppText.count("club_event_pace_group_count", it) }
            val forMembers = AppText.named("club_event_for_members")
            return AppText.dotted(listOfNotNull(day, groups, forMembers)) ?: forMembers
        }

    /** Save, or Saving… while it posts. */
    override val publishLabel: AppText
        get() = LabelText.save(saving)

    override val publishing: Boolean
        get() = saving

    override val canPublish: Boolean
        get() = canSave

    /** The duration: "45 min", "2 h", "1 h 30 min". */
    val durationText: AppText
        get() = durationLabel(durationMinutes)

    /** A duration of [minutes] as the form shows it. */
    fun durationLabel(minutes: Int): AppText {
        val hours = minutes / MINUTES_PER_HOUR
        val rest = minutes % MINUTES_PER_HOUR
        return when {
            hours == 0 -> AppText.named("club_event_minutes", AppText.whole(rest))
            rest == 0 -> AppText.named("club_event_hours", AppText.whole(hours))
            else -> AppText.named("club_event_hours_minutes", AppText.whole(hours), AppText.whole(rest))
        }
    }

    /** The durations offered, every 15 minutes up to 12 hours. */
    val durationOptions: List<Int>
        get() = (DURATION_STEP..MAX_DURATION_MINUTES step DURATION_STEP).toList()

    /** The start times offered, as minutes of the day, every 15 minutes. */
    val startOptions: List<Int>
        get() = (0 until MINUTES_PER_DAY step DURATION_STEP).toList()

    /** A start time of [minuteOfDay] on the device's clock, read with no offset of its own. */
    fun startLabel(minuteOfDay: Int): AppText = AppText.Time(minuteOfDay * SECONDS_PER_MINUTE, 0)

    /** The start chosen. */
    val startText: AppText
        get() = startLabel(startMinute)

    /** The date chosen: "Sat, Dec 6". */
    val dateText: AppText
        get() = DateText.weekdayDate(date)

    /** The caps offered after No cap. */
    val capOptions: List<Int>
        get() = CAP_OPTIONS

    /** A pace group's paces offered for the event's sport in [units], in millimetres a second: speeds for rides, paces on foot. */
    fun paceOptions(units: UnitSystem): List<Int> {
        val ride = sportGroup == SegmentSportGroup.RIDE
        val metric = units == UnitSystem.Metric
        return if (ride) {
            val range = if (metric) RIDE_KMH else RIDE_MPH
            range.map { UnitConversions.fromSpeedUnit(it.toDouble(), units).toInt() }
        } else {
            // A pace is seconds per kilometre or mile: that distance in mm over them.
            val mmPerUnit = PaceUnit.distance(units).meters * UnitFactors.MM_PER_M
            val range = if (metric) FOOT_SECONDS_PER_KM else FOOT_SECONDS_PER_MILE
            range.map { (mmPerUnit / it).toInt() }
        }
    }

    /** A pace of [mmPerSecond] as the sport shows it, or "No pace" for null. */
    fun paceLabel(mmPerSecond: Int?, units: UnitSystem): AppText =
        mmPerSecond?.let { ClubEventTexts.pace(PaceGroupView("", name = "", goingCount = 0, pace = it), sportGroup, units) }
            ?: AppText.named("club_event_pace_none")

    /**
     * The zone line under the meeting point, muted: "Time zone Mountain Standard Time", named as the device names the zone on the event's
     * date, so a summer date reads as daylight time.
     */
    val zoneLine: AppText
        get() {
            val start = LocalDateTime(date, LocalTime.fromSecondOfDay((startMinute * SECONDS_PER_MINUTE).toInt()))
            val at = start.toInstant(ClubEventTimes.zoneOf(timeZone))
            return AppText.named("club_event_zone", AppText.Zone(timeZone, at.epochSeconds, long = true))
        }

    /** The Kind and sport strip's summary: "Workout · Ride", the kind alone before a sport is chosen, or a race's sport alone. */
    val kindSummary: AppText
        get() {
            val kindText = ClubEventTexts.kind(kind)
            val sport = sportGroup ?: return kindText
            val sportText = SegmentTexts.sportGroup(sport)
            return if (showsKind) AppText.dotted(kindText, sportText) else sportText
        }

    /** The When strip's summary: "Sat, Dec 6 · 6:30 AM · 2 h". */
    val whenSummary: AppText
        get() = AppText.dotted(dateText, startText, durationText)

    /** The Meeting point strip's summary: the place's name, or "Not chosen" until there is one. */
    val meetingSummary: AppText
        get() =
            meetingName.text.toString().trim().takeIf { it.isNotEmpty() && pinLat != null }?.let(AppText::written)
                ?: AppText.named("club_event_meeting_none")

    /** The Pace groups strip's summary: "2 pace groups", or "None". */
    val paceGroupsSummary: AppText
        get() = AppText.countOrNull("club_event_pace_group_count", paceGroups.size) ?: AppText.named("club_event_pace_groups_none")

    /** The cap's summary: the number, or "No cap". */
    val capText: AppText
        get() = cap?.let { AppText.whole(it) } ?: AppText.named("club_event_field_cap_none")

    /** The route's summary: its name, or "No route". */
    val routeText: AppText
        get() = route?.let { AppText.written(it.name) } ?: AppText.named("club_event_field_route_none")

    /** The route menu's first choice, "No route". */
    val routeNone: AppText
        get() = AppText.named("club_event_field_route_none")

    /** The cap menu's first choice, "No cap". */
    val capNone: AppText
        get() = AppText.named("club_event_field_cap_none")

    /** A cap menu choice: the number, or [capNone] for none. */
    fun capChoice(cap: Int?): AppText = cap?.let { AppText.whole(it) } ?: capNone

    /** The chosen meeting point in degrees; null until one is chosen. */
    val pin: GeoPoint?
        get() {
            val lat = pinLat ?: return null
            val lng = pinLng ?: return null
            return GeoPoint(lat.e7ToDegrees(), lng.e7ToDegrees())
        }

    /** The chosen meeting point as a ring on the form's map; null until one is chosen. */
    val pinCircle: MapCircle?
        get() = pin?.let { MapCircle(it, PIN_RADIUS_M, ClubEventTexts.meetHere) }

    /** The bounds the form's map frames around [pinCircle]. */
    val pinBounds: MapBounds?
        get() = pinCircle?.let { MapBounds.of(it.ring()) }

    /** The scope question's answers. */
    val scopeLabels: ImmutableList<AppText>
        get() = persistentListOf(AppText.named("club_event_scope_this"), AppText.named("club_event_scope_following"))

    companion object {
        /** Two hours, unless the organiser says otherwise: the data layer's `ClubEventRepository.DEFAULT_DURATION`. */
        const val DEFAULT_DURATION_MINUTES = 120
        const val MINUTES_PER_HOUR = 60
        const val MINUTES_PER_DAY = 1440
        const val DURATION_STEP = 15
        const val MAX_DURATION_MINUTES = 12 * 60
        private const val PIN_RADIUS_M = 60
        private const val SECONDS_PER_MINUTE = 60L

        /** The longest race window: the data layer's `RaceDraft.MAX_WINDOW`. */
        val MAX_RACE_WINDOW = 31.days

        /** How long after the race window a course grant lasts (segments/trail-updates). */
        val COURSE_GRANT_GRACE = 6.hours

        /** How much of a name the course search waits for. */
        const val MIN_COURSE_QUERY = 2
        private val CAP_OPTIONS = listOf(5, 8, 10, 12, 15, 20, 25, 30, 40, 50, 75, 100)
        private val RIDE_KMH = (16..40 step 2).toList()
        private val RIDE_MPH = (10..25).toList()
        private val FOOT_SECONDS_PER_KM = (180..480 step 15).toList()
        private val FOOT_SECONDS_PER_MILE = (300..780 step 15).toList()
    }
}

sealed interface ClubEventEditEvent {
    data object Back : ClubEventEditEvent

    data class KindChanged(val kind: String) : ClubEventEditEvent

    data class SportChanged(val sport: String?) : ClubEventEditEvent

    data class DateChanged(val date: LocalDate) : ClubEventEditEvent

    data class StartChanged(val minuteOfDay: Int) : ClubEventEditEvent

    data class DurationChanged(val minutes: Int) : ClubEventEditEvent

    data class ZoneChanged(val zone: String) : ClubEventEditEvent

    /** The pin's map centre moved to [lat], [lng] (1e-7 degrees). */
    data class PinMoved(val lat: Int, val lng: Int) : ClubEventEditEvent

    /** A route chosen, by its URI, or null for none. */
    data class RouteChosen(val uri: String?) : ClubEventEditEvent

    data object AddPaceGroup : ClubEventEditEvent

    data class RemovePaceGroup(val index: Int) : ClubEventEditEvent

    /** The [index]th group's pace in mm/s, or null for none. */
    data class PaceChanged(val index: Int, val pace: Int?) : ClubEventEditEvent

    data class CapChanged(val cap: Int?) : ClubEventEditEvent

    data class WeeklyChanged(val weekly: Boolean) : ClubEventEditEvent

    /** Save: a series' date asks which dates first. */
    data object Save : ClubEventEditEvent

    /** The scope question answered, or null when closed without one. */
    data class ScopeChosen(val following: Boolean?) : ClubEventEditEvent

    data object SignInAsClub : ClubEventEditEvent

    /** Load the edited event again, after its load failed. */
    data object Retry : ClubEventEditEvent

    data object DismissError : ClubEventEditEvent

    /** "This is a race" turned on or off; turning it on opens the window on the event's start and end. */
    data class RaceChanged(val race: Boolean) : ClubEventEditEvent

    /** Opens the Race card's Course closures sheet, loading who the course crosses (segments/trail-updates). */
    data object OpenCourseGrant : ClubEventEditEvent

    /** Closes the sheet, keeping what it holds for the save. */
    data object CloseCourseGrant : ClubEventEditEvent

    /** Ask to close the course ([asked]) or Withdraw, saved with the event. */
    data class CourseGrantAsked(val asked: Boolean) : ClubEventEditEvent

    /** Loads who the course crosses again after it failed. */
    data object RetryCrossings : ClubEventEditEvent

    /** A segment the search found, by its URI, added at the course's end. */
    data class AddCourseSegment(val uri: String) : ClubEventEditEvent

    /** The [index]th course segment moved one place earlier, or later when not [up]. */
    data class MoveCourseSegment(val index: Int, val up: Boolean) : ClubEventEditEvent

    data class RemoveCourseSegment(val index: Int) : ClubEventEditEvent

    /** The window's opening day, or its closing day when [end]. */
    data class WindowDateChanged(val end: Boolean, val date: LocalDate) : ClubEventEditEvent

    /** The window's opening time as a minute of the day, or its closing time when [end]. */
    data class WindowTimeChanged(val end: Boolean, val minuteOfDay: Int) : ClubEventEditEvent
}
