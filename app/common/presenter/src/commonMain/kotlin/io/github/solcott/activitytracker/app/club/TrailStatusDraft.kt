package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import com.slack.circuit.retained.rememberRetained
import io.github.solcott.activitytracker.activityfile.TimeZones
import io.github.solcott.activitytracker.app.SingleFlight
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.edit.PhotoDescriber
import io.github.solcott.activitytracker.app.edit.PickedPhoto
import io.github.solcott.activitytracker.app.edit.toNewPhoto
import io.github.solcott.activitytracker.app.segment.ReportPhotoChoice
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.data.clubs.ClubPhotosScopeMissingException
import io.github.solcott.activitytracker.data.clubs.ClubRepository
import io.github.solcott.activitytracker.data.clubs.ClubSignIn
import io.github.solcott.activitytracker.data.clubs.ClubTrailRepository
import io.github.solcott.activitytracker.data.clubs.ClubTrailsScopeMissingException
import io.github.solcott.activitytracker.data.clubs.TrailUpdateDraft
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.ClubTrailUpdateRecord
import io.github.solcott.activitytracker.textfield.TextFieldState
import io.github.solcott.activitytracker.textfield.clearText
import io.github.solcott.activitytracker.textfield.rememberTextFieldState
import kotlin.time.Instant
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime

/**
 * What a trail status sheet holds while a steward writes it (segments/trail-updates), wherever it opens (a club's Our trails, a crag's
 * page): whether it's [open], Open or Closed ([closed], null to leave each trail's status as the club last set it), the [reopensOn] date,
 * the [notice], the condition [tags] and the photos, and the club sign-in it may need first ([needsClubSignIn]) and a failed post's
 * [error]. [onEvent] handles the events every host's sheet shares; a host keeps its own title, toggles and trail picks.
 */
@Stable
@Suppress("LongParameterList") // The draft's fields and the flags every host's sheet reads, made only by rememberTrailStatusDraft.
class TrailStatusDraft
internal constructor(
    val notice: TextFieldState,
    private val zone: TimeZone,
    open: MutableState<Boolean>,
    closed: MutableState<Boolean?>,
    reopensOn: MutableState<LocalDate?>,
    tags: MutableState<Set<String>>,
    photos: MutableState<List<StatusPhoto>>,
    nextKey: MutableIntState,
    needsClubSignIn: MutableState<Boolean>,
    error: MutableState<UiError?>,
) {
    var open by open
    var closed by closed
    var reopensOn by reopensOn
    var tags by tags
    private var photos by photos
    private var nextKey by nextKey
    var needsClubSignIn by needsClubSignIn
        internal set

    var error by error
        internal set

    /** Whether the post or the club sign-in before it is running. */
    var posting: Boolean = false
        internal set

    internal var signInFlow: ClubSignInFlow = ClubSignInFlow(false) {}
    internal var postNow: () -> Unit = {}
    internal var onClose: () -> Unit = {}

    /** The photos as the sheet shows them. */
    val photoChoices: ImmutableList<ReportPhotoChoice>
        get() = photos.map { ReportPhotoChoice(it.key, null, it.photo.alt, picked = it.photo.bytes) }.toImmutableList()

    /** The photos' description sheet (feed/photo-descriptions). */
    val describer =
        PhotoDescriber({ this.photos.map { it.photo.alt } }) { index, alt ->
            this.photos = this.photos.mapIndexed { i, p -> if (i == index) p.copy(photo = p.photo.copy(alt = alt)) else p }
        }

    /** "Posted as [club]", with the reopening day when closed, as the sheet's foot says it, at [now]. */
    fun postedAs(club: String, now: Instant): AppText =
        ClubStewardTexts.postedAs(club, reopensOn?.takeIf { closed == true }, now.toLocalDateTime(zone).date)

    /**
     * The update this draft posts on [subjects], carrying the condition [conditions] (the host's choice of [tags]) and, when the host
     * schedules it, its [schedule] in place of the reopening day.
     */
    internal fun update(subjects: List<AtUri>, conditions: List<String>, schedule: TrailSchedule? = null): TrailUpdateDraft {
        val reopens = reopensOn?.takeIf { closed == true && schedule == null }
        return TrailUpdateDraft(
            subjects = subjects,
            closed = closed,
            reopensAt = reopens?.atStartOfDayIn(zone),
            notice = notice.text.toString(),
            conditions = conditions,
            photos = photos.map { it.photo.toNewPhoto() },
            // Shown through the reopening day, so a trail reopening today still shows closed until then; a scheduled one until it ends.
            until = schedule?.endsAt ?: reopens?.plus(1, DateTimeUnit.DAY)?.atStartOfDayIn(zone),
            startsAt = schedule?.startsAt,
            endsAt = schedule?.endsAt,
        )
    }

    /** Closes the sheet and empties it, with what the host drops too. */
    fun close() {
        open = false
        closed = null
        reopensOn = null
        notice.clearText()
        tags = emptySet()
        photos = emptyList()
        error = null
        onClose()
    }

    /**
     * Handles an event every host's sheet shares; false for one the host handles ([TrailStatusEvent.TogglePick], DonePicking, and the
     * Schedule events, which only Our trails offers).
     */
    fun onEvent(event: TrailStatusEvent): Boolean {
        when (event) {
            TrailStatusEvent.Close -> close()
            is TrailStatusEvent.SetClosed -> {
                closed = event.closed
                if (!event.closed) reopensOn = null
            }
            is TrailStatusEvent.SetReopens -> {
                reopensOn = event.date
                // A reopening date is a closed trail's.
                if (event.date != null) closed = true
            }
            is TrailStatusEvent.Toggle -> tags = if (event.value in tags) tags - event.value else tags + event.value
            is TrailStatusEvent.AddPicked -> {
                val room = ReportPhotoChoice.room(photos.size, ClubTrailUpdateRecord.MAX_IMAGES)
                photos = photos + event.photos.take(room).map { StatusPhoto("new-${nextKey++}", it) }
            }
            is TrailStatusEvent.RemovePhoto -> photos = photos.filterNot { it.key == event.key }
            TrailStatusEvent.Post -> if (needsClubSignIn) signInFlow.start() else postNow()
            TrailStatusEvent.SignInAsClub -> signInFlow.start()
            TrailStatusEvent.DismissError -> error = null
            is TrailStatusEvent.TogglePick,
            TrailStatusEvent.DonePicking,
            is TrailStatusEvent.SetScheduled,
            is TrailStatusEvent.ScheduleDateChanged,
            is TrailStatusEvent.ScheduleTimeChanged -> return false
        }
        return true
    }
}

/** A scheduled update's Starts and Ends (segments/trail-updates), as the host that offers Schedule sets them. */
data class TrailSchedule(val startsAt: Instant?, val endsAt: Instant?)

/** A photo picked for a status update, named by [key] in events. */
data class StatusPhoto(val key: String, val photo: PickedPhoto)

/**
 * A [TrailStatusDraft] for [club], kept while the screen is in its stack (and dropped for another club): Post sends the update on
 * [subjects] with [conditions] of its tags as the club, turning its trails space on first when it has none and signing in as the club again
 * first when the member's session as it predates stewards, then runs [afterPost] with the update and its URI and closes the sheet.
 * [onClose] drops what the host keeps beside the draft whenever it closes.
 */
@Composable
@Suppress("LongParameterList") // The repositories it works through and the host's parts of the post.
fun rememberTrailStatusDraft(
    club: Did?,
    clubs: ClubRepository,
    trails: ClubTrailRepository,
    signIn: ClubSignIn,
    flights: SingleFlight,
    subjects: () -> List<AtUri>,
    conditions: (Set<String>) -> List<String>,
    schedule: () -> TrailSchedule? = { null },
    afterPost: (TrailUpdateDraft, AtUri) -> Unit = { _, _ -> },
    onClose: () -> Unit = {},
): TrailStatusDraft {
    val zone = remember { TimeZones.device() }
    val notice = rememberTextFieldState()
    val open = rememberRetained(club) { mutableStateOf(false) }
    val closed = rememberRetained(club) { mutableStateOf<Boolean?>(null) }
    val reopensOn = rememberRetained(club) { mutableStateOf<LocalDate?>(null) }
    val tags = rememberRetained(club) { mutableStateOf<Set<String>>(emptySet()) }
    val photos = rememberRetained(club) { mutableStateOf<List<StatusPhoto>>(emptyList()) }
    val nextKey = rememberRetained(club) { mutableIntStateOf(0) }
    val needsClubSignIn = rememberRetained(club) { mutableStateOf(false) }
    val error = rememberRetained(club) { mutableStateOf<UiError?>(null) }
    val draft =
        remember(notice, open, closed, reopensOn, tags, photos, nextKey, needsClubSignIn, error) {
            TrailStatusDraft(notice, zone, open, closed, reopensOn, tags, photos, nextKey, needsClubSignIn, error)
        }
    val currentSubjects by rememberUpdatedState(subjects)
    val currentConditions by rememberUpdatedState(conditions)
    val currentSchedule by rememberUpdatedState(schedule)
    val posted by rememberUpdatedState(afterPost)
    draft.onClose = onClose

    fun post() {
        val clubDid = club ?: return
        val update = draft.update(currentSubjects(), currentConditions(draft.tags), currentSchedule())
        draft.error = null
        flights.launchAsClub(
            TrailStatusEvent.Post,
            UiError.Kind.PostTrailUpdate,
            ClubSignInNeed({ it is ClubTrailsScopeMissingException || it is ClubPhotosScopeMissingException }) {
                draft.needsClubSignIn = it
            },
            onError = { draft.error = it },
        ) {
            // Asked first: reading whether the trails space exists needs a session as the club at all, and without one this asks for it.
            if (!trails.canPost(clubDid)) throw ClubTrailsScopeMissingException(clubDid)
            if (!trails.hasTrails(clubDid)) clubs.turnOnTrails(clubDid)
            val uri = trails.post(clubDid, update)
            posted(update, uri)
            draft.close()
        }
    }

    draft.signInFlow =
        rememberClubSignInFlow(
            club,
            signIn,
            flights,
            onSignedIn = {
                draft.needsClubSignIn = false
                if (draft.open) post()
            },
            onError = { draft.error = it },
        )
    draft.postNow = ::post
    draft.posting = flights.isRunning(TrailStatusEvent.Post) || draft.signInFlow.signingIn
    return draft
}
