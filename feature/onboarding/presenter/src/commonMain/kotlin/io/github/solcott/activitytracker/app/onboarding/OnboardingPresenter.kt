package io.github.solcott.activitytracker.app.onboarding

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.launchAction
import io.github.solcott.activitytracker.app.profile.AvatarImage
import io.github.solcott.activitytracker.app.profile.ProfileScreen
import io.github.solcott.activitytracker.app.profile.rememberRowFollows
import io.github.solcott.activitytracker.app.rememberSingleFlight
import io.github.solcott.activitytracker.app.uiErrorOf
import io.github.solcott.activitytracker.app.visibility.VisibilityEvent
import io.github.solcott.activitytracker.app.visibility.fieldsOf
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.activity.ActivityDefaults
import io.github.solcott.activitytracker.data.activity.VisibilityChoice
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.profile.AvatarEdit
import io.github.solcott.activitytracker.data.profile.BlueskyFollows
import io.github.solcott.activitytracker.data.profile.BlueskyPrefill
import io.github.solcott.activitytracker.data.profile.BlueskyProfileReader
import io.github.solcott.activitytracker.data.profile.DetailsVisibility
import io.github.solcott.activitytracker.data.profile.OnboardingCheck
import io.github.solcott.activitytracker.data.profile.ProfileEdit
import io.github.solcott.activitytracker.data.profile.ProfileRepository
import io.github.solcott.activitytracker.lexicon.app.ProfileDetails
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.textfield.rememberTextFieldState
import io.github.solcott.activitytracker.textfield.setTextAndPlaceCursorAtEnd
import io.github.solcott.uistate.LoadStatus
import io.github.solcott.uistate.circuit.rememberRetainedPaging
import io.github.solcott.uistate.hasLoaded
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow

/** The photo as the athlete left it: Bluesky's, one they picked, or none. */
private sealed interface PhotoChoice {
    data object Bluesky : PhotoChoice

    data class Picked(val image: AvatarImage.Picked) : PhotoChoice

    data object Removed : PhotoChoice
}

/**
 * Onboarding (profile/onboarding): the fields start from the athlete's Bluesky profile; Continue saves them through the outbox, reusing the
 * Bluesky avatar's blob while the photo is unchanged, and who sees new activities when that changed, then shows People you know when the
 * suggestions (loading meanwhile) hold anyone, else ends. Skip writes nothing. Ending, either way, records onboarding as done on this
 * device.
 */
@CircuitInject(OnboardingScreen::class, SessionScope::class)
@Composable
@Suppress("CyclomaticComplexMethod", "LongMethod") // One branch per event; each hands off to a repository or the navigator.
fun OnboardingPresenter(
    navigator: Navigator,
    profiles: ProfileRepository,
    bluesky: BlueskyProfileReader,
    follows: BlueskyFollows,
    defaults: ActivityDefaults,
    check: OnboardingCheck,
): OnboardingState {
    val displayName = rememberTextFieldState()
    val description = rememberTextFieldState()
    var prefill by rememberRetained { mutableStateOf<BlueskyPrefill?>(null) }
    var loaded by rememberRetained { mutableStateOf(false) }
    var photo by rememberRetained { mutableStateOf<PhotoChoice>(PhotoChoice.Bluesky) }
    var step by rememberRetained { mutableStateOf(OnboardingStep.Profile) }
    var actionError by rememberRetained { mutableStateOf<UiError?>(null) }
    // Who new activities start out shown to: as stored, and as chosen here until Continue saves it.
    var storedAudience by rememberRetained { mutableStateOf<VisibilityChoice?>(null) }
    var audience by rememberRetained { mutableStateOf<VisibilityChoice?>(null) }
    val flights = rememberSingleFlight()

    LaunchedEffect(defaults) {
        if (storedAudience != null) return@LaunchedEffect
        val read = defaults.load()
        storedAudience = read
        audience = read
    }

    LaunchedEffect(Unit) {
        if (loaded) return@LaunchedEffect
        // A failed read leaves the fields empty to fill by hand: the check that opened onboarding read it a moment ago.
        val read = runSuspendCatching { bluesky.prefill() }.getOrNull()
        prefill = read
        read?.let {
            displayName.setTextAndPlaceCursorAtEnd(it.displayName)
            description.setTextAndPlaceCursorAtEnd(it.description)
        }
        loaded = true
    }

    // Read while Welcome shows, so Continue knows at once whether People you know has anyone.
    val suggestions =
        rememberRetainedPaging(Unit, idOf = ProfileViewBasic::did) { cursor -> flow { emit(follows.suggestionsPage(cursor)) } }
    val rowFollows = rememberRowFollows(profiles) { actionError = it }

    val avatar =
        when (val chosen = photo) {
            PhotoChoice.Bluesky -> prefill?.avatarUrl?.let(AvatarImage::Saved)
            is PhotoChoice.Picked -> chosen.image
            PhotoChoice.Removed -> null
        }

    fun finish() {
        flights.launch(OnboardingEvent.Done) {
            runSuspendCatching { check.markDone() }
            navigator.pop()
        }
    }

    return OnboardingState(
        step = step,
        loaded = loaded,
        displayName = displayName,
        description = description,
        avatar = avatar,
        audience =
            audience?.let { choice ->
                fieldsOf(
                        choice,
                        defaults.canChoose,
                        eventSink = { change ->
                            if (
                                change is VisibilityEvent.ActivityChanged &&
                                    defaults.canChoose &&
                                    !flights.isRunning(OnboardingEvent.Continue)
                            ) {
                                audience = choice.withActivity(change.visibility)
                            }
                        },
                    )
                    .copy(spacesUnsupported = defaults.spacesUnsupported)
            },
        continuing = flights.isRunning(OnboardingEvent.Continue),
        suggestions = suggestions.state,
        follows = rowFollows,
        actionError = actionError,
    ) { event ->
        when (event) {
            is OnboardingEvent.AvatarPicked -> {
                photo = PhotoChoice.Picked(AvatarImage.Picked(event.jpeg))
            }

            OnboardingEvent.RemoveAvatar -> {
                photo = PhotoChoice.Removed
            }

            OnboardingEvent.Continue -> {
                actionError = null
                flights.launchAction(OnboardingEvent.Continue, UiError.Kind.SaveProfile, { actionError = it }) {
                    val avatarEdit =
                        when (val chosen = photo) {
                            PhotoChoice.Bluesky -> prefill?.avatar?.let(AvatarEdit::Reuse) ?: AvatarEdit.Keep
                            is PhotoChoice.Picked -> AvatarEdit.Replace(chosen.image.jpeg.toByteArray(), AVATAR_MIME_TYPE)
                            PhotoChoice.Removed -> AvatarEdit.Remove
                        }
                    profiles.save(
                        ProfileEdit(
                            displayName = displayName.text.toString(),
                            description = description.text.toString(),
                            details = ProfileDetails(),
                            visibility = DetailsVisibility(),
                            avatar = avatarEdit,
                            // The name, bio and photo alone: no detail is touched.
                            groups = emptySet(),
                        ),
                    )
                    val chosen = audience
                    if (chosen != null && chosen != storedAudience) {
                        runSuspendCatching { defaults.save(chosen) }
                            .onFailure {
                                // Stay here: moving on would leave activities shown to more people than the athlete chose.
                                actionError = uiErrorOf(UiError.Kind.SaveSettings, it)
                                return@launchAction
                            }
                        storedAudience = chosen
                    }
                    // The first page decides whether there's a second step; a failed read ends onboarding here.
                    val answered = snapshotFlow { suggestions.state }.first { it.hasLoaded || it.refresh is LoadStatus.Failed }
                    if (answered.items.isNotEmpty()) step = OnboardingStep.People else finish()
                }
            }

            OnboardingEvent.Back -> {
                actionError = null
                step = OnboardingStep.Profile
            }

            OnboardingEvent.Skip,
            OnboardingEvent.Done -> {
                finish()
            }

            is OnboardingEvent.Open -> {
                navigator.goTo(ProfileScreen(event.did.value))
            }

            OnboardingEvent.LoadMore -> {
                suggestions.loadMore()
            }

            OnboardingEvent.Retry -> {
                suggestions.retry()
            }
        }
    }
}

private const val AVATAR_MIME_TYPE = "image/jpeg"
