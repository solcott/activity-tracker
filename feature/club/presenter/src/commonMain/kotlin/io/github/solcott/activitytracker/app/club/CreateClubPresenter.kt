package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.retained.produceRetainedState
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.launchAction
import io.github.solcott.activitytracker.app.mentions.rememberMentionComposer
import io.github.solcott.activitytracker.app.mentions.stateInClub
import io.github.solcott.activitytracker.app.rememberReload
import io.github.solcott.activitytracker.app.rememberReservedName
import io.github.solcott.activitytracker.app.rememberSingleFlight
import io.github.solcott.activitytracker.app.uiErrorOf
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.clubs.ClubDraft
import io.github.solcott.activitytracker.data.clubs.ClubHandleTakenException
import io.github.solcott.activitytracker.data.clubs.ClubPhotosScopeMissingException
import io.github.solcott.activitytracker.data.clubs.ClubProfileEdit
import io.github.solcott.activitytracker.data.clubs.ClubRepository
import io.github.solcott.activitytracker.data.clubs.ClubSignIn
import io.github.solcott.activitytracker.data.clubs.GroupSessionRefusedException
import io.github.solcott.activitytracker.data.clubs.describedAs
import io.github.solcott.activitytracker.data.clubs.description
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.ClubKind
import io.github.solcott.activitytracker.lexicon.app.ClubPlace
import io.github.solcott.activitytracker.lexicon.app.ClubProfileRecord
import io.github.solcott.activitytracker.lexicon.app.ClubVisibility
import io.github.solcott.activitytracker.lexicon.app.PlaceView
import io.github.solcott.activitytracker.lexicon.app.of
import io.github.solcott.activitytracker.lexicon.atgrp.AboutRecord
import io.github.solcott.activitytracker.lexicon.atgrp.JoinPolicy
import io.github.solcott.activitytracker.textfield.rememberTextFieldState
import io.github.solcott.activitytracker.textfield.setTextAndPlaceCursorAtEnd
import kotlin.math.roundToInt
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.delay
import kotlinx.io.bytestring.ByteString

/** How long the handle rests before the host is asked whether it's free. */
internal val HANDLE_CHECK_DEBOUNCE = 400.milliseconds

/**
 * Create club (clubs/club-hosting, clubs/club-page): a name, a handle that follows it until edited, sports, an optional home found by name
 * or pinned on the map (design D10), a description and the three access choices. Create waits for a name, a sport and a host that answered;
 * it's retry-safe ([ClubRepository.create] finishes the same club), and a failure keeps everything entered. Once made, the club's page
 * replaces this one.
 */
@CircuitInject(CreateClubScreen::class, SessionScope::class)
@Composable
fun CreateClubPresenter(navigator: Navigator, clubs: ClubRepository): CreateClubState =
    clubForm(navigator, clubs, editing = null, signIn = null)

/**
 * Edit profile (clubs/club-page "Managing a club"): Create club's form over the club's about and profile as the club holds them, read
 * through its session; Save writes them back, a new photo uploaded in place of the one kept, and goes back to Manage club. Without a
 * session as the club that may upload photos, it offers signing in as the club again before anything is typed.
 */
@CircuitInject(EditClubProfileScreen::class, SessionScope::class)
@Composable
fun EditClubProfilePresenter(
    screen: EditClubProfileScreen,
    navigator: Navigator,
    clubs: ClubRepository,
    signIn: ClubSignIn,
): CreateClubState = clubForm(navigator, clubs, editing = Did(screen.club), signIn = signIn)

/** Create club's form, or, for [editing], Edit profile's, with [signIn] to sign in as the club again. */
@Composable
@Suppress("CyclomaticComplexMethod", "LongMethod") // One form's fields and events.
private fun clubForm(navigator: Navigator, clubs: ClubRepository, editing: Did?, signIn: ClubSignIn?): CreateClubState {
    val name = rememberTextFieldState()
    val handle = rememberTextFieldState()
    val about = rememberTextFieldState()
    val mentions = rememberMentionComposer(about) { q -> clubs.mentionSuggestions(editing, q) }
    val pinName = rememberTextFieldState()
    // The handle the name last filled in: while the handle still reads that, a new name fills it again.
    var autoHandle by rememberSaveable { mutableStateOf("") }
    @Suppress("UnnecessaryLaunchedEffect") // Once per new name, not per composition: a SideEffect would refill a handle being edited.
    LaunchedEffect(name.text) {
        if (editing == null && handle.text.toString() == autoHandle) {
            val slug = handleOf(name.text.toString())
            handle.setTextAndPlaceCursorAtEnd(slug)
            autoHandle = slug
        }
    }
    // Edit profile changes no handle, so it asks the host nothing.
    val host by produceRetainedState<HostAnswer?>(null) { if (editing == null) value = HostAnswer(clubs.clubHandleDomain()) }
    // The full handle the host last said another account has, from checking it as it's typed.
    var takenHandle by rememberRetained { mutableStateOf<String?>(null) }
    // The full handle a create was refused for: final, so a check that was already on its way can't clear it.
    var refusedHandle by rememberRetained { mutableStateOf<String?>(null) }
    val typedHandle = host?.domain?.let { "${handle.text}$it" }?.takeIf { CreateClubLimits.isHandle(handle.text) }
    LaunchedEffect(typedHandle) {
        if (typedHandle == null) return@LaunchedEffect
        delay(HANDLE_CHECK_DEBOUNCE)
        when (clubs.clubHandleAvailable(typedHandle)) {
            false -> takenHandle = typedHandle
            true -> if (takenHandle == typedHandle) takenHandle = null
            null -> Unit
        }
    }

    var sports by rememberRetained { mutableStateOf(emptyList<String>()) }
    var home by rememberRetained { mutableStateOf<PlaceView?>(null) }
    var homeMode by rememberSaveable { mutableStateOf(HomeMode.Search) }
    var pin by rememberRetained { mutableStateOf<Pair<Int, Int>?>(null) }
    var kind by rememberSaveable { mutableStateOf(ClubKind.CLUB) }
    var visibility by rememberSaveable { mutableStateOf(ClubVisibility.PUBLIC) }
    var visibilityKnown by rememberSaveable { mutableStateOf(editing == null) }
    var joinPolicy by rememberSaveable { mutableStateOf(JoinPolicy.APPROVAL) }
    var membersShown by rememberSaveable { mutableStateOf(false) }
    var error by rememberRetained { mutableStateOf<UiError?>(null) }

    val placeSearch =
        rememberPlaceSearch(
            clubs,
            onChoose = { home = it },
            onError = { error = it },
            enabled = homeMode == HomeMode.Search,
            onUnavailable = { homeMode = HomeMode.Pin },
        )

    var avatar by rememberRetained { mutableStateOf<ByteString?>(null) }
    var cover by rememberRetained { mutableStateOf<ByteString?>(null) }
    // Edit profile: the club's records as read, and whether their photos are kept.
    var edited by rememberRetained { mutableStateOf<ClubProfileEdit?>(null) }
    var keptAvatar by rememberRetained { mutableStateOf(false) }
    var keptCover by rememberRetained { mutableStateOf(false) }
    var saved by rememberRetained { mutableStateOf<Pair<String?, String?>?>(null) }
    val flights = rememberSingleFlight()
    var needsClubSignIn by rememberRetained { mutableStateOf(false) }
    // Counts sign-ins as the club, so what waited for one is asked again.
    var signIns by rememberRetained { mutableIntStateOf(0) }
    val signInFlow = signIn?.let {
        rememberClubSignInFlow(
            editing,
            it,
            flights,
            onSignedIn = {
                error = null
                signIns++
            },
            onError = { e -> error = e },
        )
    }
    var loadError by rememberRetained { mutableStateOf<UiError?>(null) }
    val profileReload = rememberReload()
    LaunchedEffect(editing, signIns, profileReload.key) {
        if (editing == null) return@LaunchedEffect
        needsClubSignIn = !clubs.canUploadPhotos(editing)
        if (edited != null) return@LaunchedEffect
        loadError = null
        // The photos as the AppView serves them, for the picker to show; the records alone hold only their blobs. And who can read it.
        runSuspendCatching { clubs.club(editing.value) }
            .onSuccess {
                saved = it.basic.avatar to it.cover
                visibility = it.basic.visibility
                visibilityKnown = true
            }
        runSuspendCatching { clubs.editableProfile(editing) }
            .onSuccess { read ->
                name.setTextAndPlaceCursorAtEnd(read.about.displayName)
                mentions.fill(read.description())
                sports = read.profile?.sports.orEmpty()
                kind = ClubKind.of(read.profile?.kind)
                home =
                    read.profile?.let { profile ->
                        profile.homeLocation?.let { PlaceView(it.name, lat = it.lat, lng = it.lng, area = profile.homeArea) }
                    }
                keptAvatar = read.about.avatar != null
                keptCover = read.profile?.cover != null
                edited = read
            }
            // Without a session as the club, the form offers signing in instead.
            .onFailure {
                if (it is GroupSessionRefusedException) needsClubSignIn = true else loadError = uiErrorOf(UiError.Kind.LoadClub, it)
            }
    }
    val reservedName = rememberReservedName(name, enabled = editing == null || edited != null) { clubs.reservedName(it, editing) }
    val state =
        CreateClubState(
            name = name,
            handle = handle,
            domain = host?.domain,
            hostUnavailable = host != null && host?.domain == null,
            handleTaken = typedHandle != null && (typedHandle == takenHandle || typedHandle == refusedHandle),
            sports = sports.toImmutableList(),
            about = about,
            avatar = avatar,
            cover = cover,
            home = home,
            homeMode = homeMode,
            placeSearch = placeSearch,
            pinLat = pin?.first,
            pinLng = pin?.second,
            pinName = pinName,
            kind = kind,
            visibility = visibility,
            visibilityKnown = visibilityKnown,
            joinPolicy = joinPolicy,
            membersShown = membersShown,
            creating = flights.isRunning(CREATE),
            error = error,
            editing = editing != null,
            loaded = editing == null || edited != null,
            loadError = loadError,
            keptAvatar = keptAvatar,
            keptCover = keptCover,
            savedAvatar = saved?.first,
            savedCover = saved?.second,
            reservedName = reservedName,
            needsClubSignIn = needsClubSignIn,
            signingIn = signInFlow?.signingIn == true,
            // Nobody here is outside the club: whoever it can't name isn't listed.
            mentions = mentions.stateInClub(name.text.toString()),
        )
    return state.copy { event ->
        when (event) {
            CreateClubEvent.Back -> navigator.pop()
            is CreateClubEvent.ToggleSport ->
                sports =
                    (if (event.sport in sports) sports - event.sport else sports + event.sport)
                        .sortedBy(state.sportOptions::indexOf)
                        .take(ClubProfileRecord.MAX_SPORTS)
            is CreateClubEvent.HomeModeChanged -> homeMode = if (placeSearch.unavailable) HomeMode.Pin else event.mode
            is CreateClubEvent.PinMoved -> pin = event.lat to event.lng
            CreateClubEvent.UsePin ->
                pin?.takeIf { state.canUsePin }
                    ?.let { (lat, lng) -> home = PlaceView(pinName.text.trim().toString(), lat = lat, lng = lng) }
            CreateClubEvent.ClearHome -> home = null
            is CreateClubEvent.KindChanged -> kind = ClubKind.of(event.kind)
            is CreateClubEvent.VisibilityChanged -> visibility = event.visibility
            is CreateClubEvent.JoinPolicyChanged -> joinPolicy = event.joinPolicy
            is CreateClubEvent.MembersShownChanged -> membersShown = event.shown
            CreateClubEvent.SignInAsClub -> {
                error = null
                signInFlow?.start?.invoke()
            }
            CreateClubEvent.DismissError -> error = null
            CreateClubEvent.Retry -> profileReload.retry()
            is CreateClubEvent.AvatarPicked -> avatar = event.jpeg
            CreateClubEvent.RemoveAvatar -> {
                avatar = null
                keptAvatar = false
            }
            is CreateClubEvent.CoverPicked -> cover = event.jpeg
            CreateClubEvent.RemoveCover -> {
                cover = null
                keptCover = false
            }
            CreateClubEvent.Create -> {
                if (editing != null) {
                    val read = edited?.takeIf { state.canSave } ?: return@copy
                    error = null
                    val description = mentions.written().draft
                    flights.launchAsClub(
                        CREATE,
                        UiError.Kind.SaveClub,
                        ClubSignInNeed({ it is ClubPhotosScopeMissingException }) { if (it) needsClubSignIn = true },
                        onError = { error = it },
                    ) {
                        val edit = editedRecords(state, read).describedAs(description.savedOver(read.description()))
                        clubs.saveProfile(editing, edit.about, checkNotNull(edit.profile), avatar?.toByteArray(), cover?.toByteArray())
                        navigator.pop()
                    }
                    return@copy
                }
                val plain = state.takeIf { it.canCreate }?.let(::draftOf) ?: return@copy
                val description = mentions.savedOver(null)
                error = null
                flights.launchAction(CREATE, UiError.Kind.CreateClub, { error = it }) {
                    val edit = ClubProfileEdit(plain.about, plain.profile).describedAs(description)
                    val draft = plain.copy(about = edit.about, profile = checkNotNull(edit.profile))
                    val club =
                        try {
                            clubs.create(draft)
                        } catch (e: ClubHandleTakenException) {
                            refusedHandle = e.handle
                            return@launchAction
                        }
                    navigator.pop()
                    navigator.goTo(ClubScreen(club.value))
                }
            }
        }
    }
}

/** The host's answer: its handle suffix, or null when it didn't give one. */
private class HostAnswer(val domain: String?)

/** The one create in flight. */
private object CREATE

/**
 * [read] with what Edit profile's [state] changed but the description, which [describedAs] writes: a photo removed is dropped, one kept
 * stays named, a new one is uploaded later.
 */
private fun editedRecords(state: CreateClubState, read: ClubProfileEdit): ClubProfileEdit {
    val about =
        read.about.copy(
            displayName = state.name.text.trim().toString(),
            avatar = read.about.avatar.takeIf { state.keptAvatar },
        )
    val profile =
        (read.profile ?: ClubProfileRecord(state.sports, createdAt = Clock.System.now(), kind = ClubKind.CLUB)).copy(
            sports = state.sports,
            kind = state.kind,
            homeLocation = placeOf(state.home),
            homeArea = state.home?.area,
            cover = read.profile?.cover.takeIf { state.keptCover },
        )
    return ClubProfileEdit(about, profile)
}

/** [home] as a club's profile keeps it, rounded to 0.01 degrees. */
private fun placeOf(home: PlaceView?): ClubPlace? = home?.let {
    ClubPlace(it.lat.rounded(), lng = it.lng.rounded(), name = it.name.take(ClubPlace.MAX_NAME_GRAPHEMES))
}

/** What [state] makes but its description ([describedAs]), its home rounded to 0.01 degrees as a club's profile keeps it. */
private fun draftOf(state: CreateClubState): ClubDraft {
    val home = state.home
    return ClubDraft(
        handle = checkNotNull(state.fullHandle),
        about = AboutRecord(state.name.text.trim().toString()),
        joinPolicy = state.joinPolicy,
        metaPublic = state.visibility != ClubVisibility.PRIVATE,
        profile =
            ClubProfileRecord(
                sports = state.sports,
                createdAt = Clock.System.now(),
                homeLocation = placeOf(home),
                homeArea = home?.area,
                kind = state.kind,
                unlisted = (state.visibility == ClubVisibility.UNLISTED).takeIf { it },
                membersShown = (state.membersShown && state.offersMembersShown).takeIf { it },
            ),
        avatar = state.avatar?.toByteArray(),
        cover = state.cover?.toByteArray(),
    )
}

/** 1e-7 degrees rounded to 0.01 degrees. */
private fun Int.rounded(): Int = (this / HUNDREDTH.toDouble()).roundToInt() * HUNDREDTH

private const val HUNDREDTH = 100_000

/** A handle's own part from a club's [name]: lowercase ASCII letters and digits, words joined by hyphens, at most 30. */
internal fun handleOf(name: String): String = name.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').take(MAX_HANDLE).trimEnd('-')

private const val MAX_HANDLE = 30
