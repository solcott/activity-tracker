package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.app.MapViewport
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.rememberRetainedExtra
import io.github.solcott.activitytracker.app.rememberSearchPaging
import io.github.solcott.activitytracker.app.rememberShownName
import io.github.solcott.activitytracker.app.rememberSingleFlight
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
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
import io.github.solcott.activitytracker.lexicon.app.actsForLandManager
import io.github.solcott.activitytracker.lexicon.app.currentName
import io.github.solcott.activitytracker.lexicon.app.jurisdictionFits
import io.github.solcott.activitytracker.textfield.rememberTextFieldState
import io.github.solcott.uistate.LoadStatus
import kotlinx.collections.immutable.toImmutableList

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
    val jurisdiction = rememberTextFieldState()
    var picked by rememberRetained { mutableStateOf<List<ApplicationTrail>>(emptyList()) }
    var area by rememberRetained { mutableStateOf<ClubArea?>(null) }
    var viewport by rememberRetained { mutableStateOf<MapViewport?>(null) }
    var needsClubSignIn by rememberRetained { mutableStateOf(false) }
    var error by rememberRetained { mutableStateOf<UiError?>(null) }
    val clubName = rememberShownName(null, club) { clubs.club(screen.club).basic.displayName }
    // A club acting for a land manager applies for its jurisdiction (clubs/organization-accounts); unread, it applies as a steward.
    val landManager =
        rememberRetainedExtra(clearOnFailure = true) {
            runSuspendCatching { clubs.club(screen.club).basic.actsForLandManager }.getOrNull()
        } == true
    val jurisdictionText = jurisdiction.text.toString()

    // The search follows typing, a moment after it stops; too little typed shows no results.
    val typed = search.text.toString().trim()
    val searchable = typed.length >= MIN_QUERY
    val found =
        rememberSearchPaging(typed, idOf = ::resultId, enabled = searchable) { cursor ->
            segments.pathNamesPage(SearchPathNames.Params(q = typed, limit = RESULTS, cursor = cursor))
        }
    val results = if (searchable) found.state.items.flatMap(::trailsOf).distinctBy { it.uri } else emptyList()
    val searching = searchable && found.state.refresh is LoadStatus.Loading

    fun submit() {
        val draft =
            StewardshipApplicationDraft(
                about = about.text.toString().trim(),
                relationship = relationship.text.toString().trim(),
                contact = contact.text.toString().trim(),
                area = area.takeUnless { landManager },
                subjects = if (landManager) emptyList() else picked.map { AtUri(it.uri) },
                jurisdiction = jurisdictionText.trim().takeIf { landManager },
            )
        if (!draft.isValid) return
        error = null
        flights.launchAsClub(
            StewardshipApplicationEvent.Submit,
            UiError.Kind.ApplyToSteward,
            ClubSignInNeed({ it is ClubTrailsScopeMissingException }) { needsClubSignIn = it },
            onError = { error = it },
        ) {
            clubs.applyToSteward(club, draft)
            navigator.pop()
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
        landManager = landManager,
        jurisdiction = jurisdiction,
        jurisdictionFits = ClubStewardshipApplicationRecord.jurisdictionFits(jurisdictionText),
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

/** What tells two results apart: the trail, or the group's segments. */
private fun resultId(result: SearchPathNames.Result): String =
    result.path?.uri?.value ?: result.group.orEmpty().joinToString(" ") { it.uri.value }

private const val MIN_QUERY = 2
private const val RESULTS = 20
