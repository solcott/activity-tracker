package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.app.MapViewport
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.rememberSingleFlight
import io.github.solcott.activitytracker.app.uiErrorOf
import io.github.solcott.activitytracker.atproto.runSuspendCatching
import io.github.solcott.activitytracker.data.clubs.ClubRepository
import io.github.solcott.activitytracker.data.clubs.ClubSignIn
import io.github.solcott.activitytracker.data.clubs.ClubTrailsScopeMissingException
import io.github.solcott.activitytracker.data.clubs.StewardshipApplicationDraft
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.segments.SegmentRepository
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.ClubArea
import io.github.solcott.activitytracker.lexicon.app.ClubStewardshipApplicationRecord
import io.github.solcott.activitytracker.lexicon.app.SearchPathNames
import io.github.solcott.activitytracker.lexicon.app.currentName
import io.github.solcott.activitytracker.textfield.rememberTextFieldState
import io.github.solcott.dataresult.dataOrNull
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.delay

/**
 * An organization's application to look after trails (clubs/trail-stewards): trails and segments found by name and added, or the map's view
 * taken as the area, who the organization is, its relationship to the land manager and a contact; Submit writes it as the club and goes
 * back to Manage club. A session as the club from before stewards signs in as the club again first.
 */
@CircuitInject(StewardshipApplicationScreen::class, SessionScope::class)
@Composable
@Suppress("LongMethod", "CyclomaticComplexMethod") // One event per part of the form.
fun StewardshipApplicationPresenter(
    screen: StewardshipApplicationScreen,
    navigator: Navigator,
    clubs: ClubRepository,
    segments: SegmentRepository,
    signIn: ClubSignIn,
): StewardshipApplicationState {
    val club = Did(screen.club)
    val flights = rememberSingleFlight()
    val search = rememberTextFieldState()
    val about = rememberTextFieldState()
    val relationship = rememberTextFieldState()
    val contact = rememberTextFieldState()
    var clubName by rememberRetained { mutableStateOf("") }
    var results by rememberRetained { mutableStateOf<List<ApplicationTrail>>(emptyList()) }
    var picked by rememberRetained { mutableStateOf<List<ApplicationTrail>>(emptyList()) }
    var area by rememberRetained { mutableStateOf<ClubArea?>(null) }
    var viewport by rememberRetained { mutableStateOf<MapViewport?>(null) }
    var needsClubSignIn by rememberRetained { mutableStateOf(false) }
    var error by rememberRetained { mutableStateOf<UiError?>(null) }
    var searching by rememberRetained { mutableStateOf(false) }

    LaunchedEffect(club) { runSuspendCatching { clubs.club(screen.club) }.onSuccess { clubName = it.basic.displayName } }

    // The search follows typing, a moment after it stops; nothing typed shows no results.
    val typed = search.text.toString().trim()
    LaunchedEffect(typed) {
        if (typed.length < MIN_QUERY) {
            results = emptyList()
            searching = false
            return@LaunchedEffect
        }
        searching = true
        delay(SEARCH_DELAY)
        val page = segments.pathNamesPage(SearchPathNames.Params(q = typed, limit = RESULTS)).dataOrNull()
        results = page?.items.orEmpty().flatMap(::trailsOf).distinctBy { it.uri }
        searching = false
    }

    fun submit() {
        val draft =
            StewardshipApplicationDraft(
                about = about.text.toString().trim(),
                relationship = relationship.text.toString().trim(),
                contact = contact.text.toString().trim(),
                area = area,
                subjects = picked.map { AtUri(it.uri) },
            )
        if (!draft.isValid) return
        error = null
        flights.launch(StewardshipApplicationEvent.Submit) {
            runSuspendCatching { clubs.applyToSteward(club, draft) }
                .onSuccess { navigator.pop() }
                .onFailure {
                    if (it is ClubTrailsScopeMissingException) needsClubSignIn = true
                    else error = uiErrorOf(UiError.Kind.ApplyToSteward, it)
                }
        }
    }

    val signInFlow =
        rememberClubSignInFlow(
            club,
            signIn,
            flights,
            onSignedIn = {
                needsClubSignIn = false
                submit()
            },
            onError = { error = it },
        )

    val pickedUris = picked.map { it.uri }.toSet()
    return StewardshipApplicationState(
        club = screen.club,
        clubName = clubName,
        search = search,
        results = results.map { it.copy(picked = it.uri in pickedUris) }.toImmutableList(),
        searching = searching,
        picked = picked.toImmutableList(),
        area = area,
        viewport = viewport,
        about = about,
        relationship = relationship,
        contact = contact,
        textsFit = StewardshipApplicationState.textsFit(about.text.toString(), relationship.text.toString(), contact.text.toString()),
        submitting = flights.isRunning(StewardshipApplicationEvent.Submit),
        needsClubSignIn = needsClubSignIn,
        signingIn = signInFlow.signingIn,
        error = error,
    ) { event ->
        when (event) {
            StewardshipApplicationEvent.Back -> navigator.pop()
            is StewardshipApplicationEvent.TogglePick ->
                picked =
                    if (event.trail.uri in pickedUris) picked.filterNot { it.uri == event.trail.uri }
                    else (picked + event.trail.copy(picked = true)).take(ClubStewardshipApplicationRecord.MAX_SUBJECTS)
            is StewardshipApplicationEvent.ViewportChanged -> viewport = event.viewport
            StewardshipApplicationEvent.UseArea ->
                viewport?.let { area = ClubArea(it.minLat, minLng = it.minLng, maxLat = it.maxLat, maxLng = it.maxLng) }
            StewardshipApplicationEvent.ClearArea -> area = null
            StewardshipApplicationEvent.Submit -> if (needsClubSignIn) signInFlow.start() else submit()
            StewardshipApplicationEvent.SignInAsClub -> signInFlow.start()
            StewardshipApplicationEvent.DismissError -> error = null
        }
    }
}

/** A search result as the application adds it: a trail, or each segment of a group on no trail. */
private fun trailsOf(result: SearchPathNames.Result): List<ApplicationTrail> =
    result.path?.let { listOf(ApplicationTrail(it.uri.value, it.name)) }
        ?: result.group.orEmpty().map { ApplicationTrail(it.uri.value, it.currentName) }

private const val MIN_QUERY = 2
private const val RESULTS = 20
private val SEARCH_DELAY = 300.milliseconds
