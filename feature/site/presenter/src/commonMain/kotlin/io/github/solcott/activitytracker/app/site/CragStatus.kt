package io.github.solcott.activitytracker.app.site

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.slack.circuit.retained.rememberRetained
import io.github.solcott.activitytracker.activityfile.TimeZones
import io.github.solcott.activitytracker.app.SingleFlight
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.club.ClubSignInNeed
import io.github.solcott.activitytracker.app.club.ClubStewardTexts
import io.github.solcott.activitytracker.app.club.TrailStatusEvent
import io.github.solcott.activitytracker.app.club.TrailStatusSheet
import io.github.solcott.activitytracker.app.club.launchAsClub
import io.github.solcott.activitytracker.app.club.rememberClubSignInFlow
import io.github.solcott.activitytracker.app.edit.PickedPhoto
import io.github.solcott.activitytracker.app.edit.toNewPhoto
import io.github.solcott.activitytracker.app.segment.ReportPhotoChoice
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.clubs.ClubRepository
import io.github.solcott.activitytracker.data.clubs.ClubSignIn
import io.github.solcott.activitytracker.data.clubs.ClubTrailRepository
import io.github.solcott.activitytracker.data.clubs.ClubTrailsScopeMissingException
import io.github.solcott.activitytracker.data.clubs.TrailUpdateDraft
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.ClubTrailUpdateRecord
import io.github.solcott.activitytracker.lexicon.app.ClubViewBasic
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteView
import io.github.solcott.activitytracker.lexicon.app.canPostTrailUpdates
import io.github.solcott.activitytracker.lexicon.app.currentName
import io.github.solcott.activitytracker.textfield.clearText
import io.github.solcott.activitytracker.textfield.rememberTextFieldState
import kotlin.time.Clock
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime

/** A crag's steward status (sites/crags): the club the viewer may post a status for, if any, and the sheet while it's open. */
class CragStatus(val club: ClubViewBasic?, val sheet: TrailStatusSheet?, val open: () -> Unit)

/**
 * Posting a crag's status as its steward or land manager (sites/crags, segments/trail-updates): offered when the viewer may post for the
 * club that looks after [site] (owner, admin or steward of its land manager or, without one, its steward), from its Conditions card, on the
 * trail status sheet with the crag tags. Posts as the club as Our trails does, signing in as it again first when needed.
 */
@Composable
@Suppress("LongParameterList", "LongMethod", "CyclomaticComplexMethod") // The repositories it works through; one event each.
fun rememberCragStatus(
    site: SiteView?,
    clubs: ClubRepository,
    trails: ClubTrailRepository,
    signIn: ClubSignIn,
    flights: SingleFlight,
    clock: Clock,
): CragStatus {
    val zone = remember { TimeZones.device() }
    val crag = site?.takeIf { it.kind == SiteKind.CRAG }
    val stewards = listOfNotNull(crag?.landManager?.club?.did, crag?.stewardship?.club?.did)
    var mine by rememberRetained { mutableStateOf<List<ClubViewBasic>?>(null) }
    LaunchedEffect(stewards.isNotEmpty()) {
        if (stewards.isNotEmpty() && mine == null) runSuspendCatching { clubs.myClubs() }.onSuccess { mine = it }
    }
    val club = stewards.firstNotNullOfOrNull { did -> mine?.firstOrNull { it.did == did && it.canPostTrailUpdates } }
    val did: Did? = club?.did

    var open by rememberRetained { mutableStateOf(false) }
    var closed by rememberRetained { mutableStateOf<Boolean?>(null) }
    var reopensOn by rememberRetained { mutableStateOf<LocalDate?>(null) }
    val notice = rememberTextFieldState()
    var tags by rememberRetained { mutableStateOf<Set<String>>(emptySet()) }
    var photos by rememberRetained { mutableStateOf<List<Pair<String, PickedPhoto>>>(emptyList()) }
    var nextKey by rememberRetained { mutableIntStateOf(0) }
    var needsClubSignIn by rememberRetained { mutableStateOf(false) }
    var error by rememberRetained { mutableStateOf<UiError?>(null) }

    fun close() {
        open = false
        closed = null
        reopensOn = null
        notice.clearText()
        tags = emptySet()
        photos = emptyList()
        error = null
    }

    fun post() {
        val clubDid = did ?: return
        val view = crag ?: return
        val reopens = reopensOn?.takeIf { closed == true }
        val draft =
            TrailUpdateDraft(
                subjects = listOf(view.uri),
                closed = closed,
                reopensAt = reopens?.atStartOfDayIn(zone),
                notice = notice.text.toString(),
                conditions = tags.toList(),
                photos = photos.map { it.second.toNewPhoto() },
                until = reopens?.plus(1, DateTimeUnit.DAY)?.atStartOfDayIn(zone),
            )
        error = null
        flights.launchAsClub(
            TrailStatusEvent.Post,
            UiError.Kind.PostTrailUpdate,
            ClubSignInNeed({ it is ClubTrailsScopeMissingException }) { needsClubSignIn = it },
            onError = { error = it },
        ) {
            if (!trails.canPost(clubDid)) throw ClubTrailsScopeMissingException(clubDid)
            if (!trails.hasTrails(clubDid)) clubs.turnOnTrails(clubDid)
            trails.post(clubDid, draft)
            close()
        }
    }

    val signInFlow =
        rememberClubSignInFlow(
            did,
            signIn,
            flights,
            onSignedIn = {
                needsClubSignIn = false
                if (open) post()
            },
            onError = { error = it },
        )

    val sheet =
        if (open && club != null && crag != null) {
            TrailStatusSheet(
                title = AppText.written(crag.currentName),
                subjects = persistentListOf(crag.uri.value),
                closed = closed,
                reopensOn = reopensOn,
                notice = notice,
                noticeFits = TrailStatusSheet.noticeFits(notice.text.toString()),
                surface = CragPageTexts.toggles(tags),
                photos = photos.map { (key, photo) -> ReportPhotoChoice(key, null, null, picked = photo.bytes) }.toImmutableList(),
                postedAs =
                    ClubStewardTexts.postedAs(
                        club.displayName,
                        reopensOn?.takeIf { closed == true },
                        clock.now().toLocalDateTime(zone).date,
                    ),
                posting = flights.isRunning(TrailStatusEvent.Post) || signInFlow.signingIn,
                needsClubSignIn = needsClubSignIn,
                error = error,
                surfaceTitle = null,
            ) { event ->
                when (event) {
                    TrailStatusEvent.Close -> close()
                    is TrailStatusEvent.SetClosed -> {
                        closed = event.closed
                        if (!event.closed) reopensOn = null
                    }
                    is TrailStatusEvent.SetReopens -> {
                        reopensOn = event.date
                        if (event.date != null) closed = true
                    }
                    is TrailStatusEvent.Toggle -> tags = if (event.value in tags) tags - event.value else tags + event.value
                    is TrailStatusEvent.AddPicked -> {
                        val room = ReportPhotoChoice.room(photos.size, ClubTrailUpdateRecord.MAX_IMAGES)
                        photos = photos + event.photos.take(room).map { "new-${nextKey++}" to it }
                    }
                    is TrailStatusEvent.RemovePhoto -> photos = photos.filterNot { it.first == event.key }
                    TrailStatusEvent.Post -> if (needsClubSignIn) signInFlow.start() else post()
                    TrailStatusEvent.SignInAsClub -> signInFlow.start()
                    TrailStatusEvent.DismissError -> error = null
                    // One crag, no picker.
                    // A crag's sheet has no picker, and offers no Schedule.
                    is TrailStatusEvent.TogglePick,
                    is TrailStatusEvent.SetScheduled,
                    is TrailStatusEvent.ScheduleDateChanged,
                    is TrailStatusEvent.ScheduleTimeChanged,
                    TrailStatusEvent.DonePicking -> Unit
                }
            }
        } else null

    return CragStatus(club, sheet) { if (club != null) open = true }
}
