package io.github.solcott.activitytracker.app.onboarding

import androidx.compose.runtime.Immutable
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.serialization.CircuitSerializable
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.people.RowFollows
import io.github.solcott.activitytracker.app.profile.AvatarImage
import io.github.solcott.activitytracker.app.profile.EditProfileLimits
import io.github.solcott.activitytracker.app.profile.ProfileFieldTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.ChoiceOption
import io.github.solcott.activitytracker.app.text.ExplanationText
import io.github.solcott.activitytracker.app.visibility.VisibilityFields
import io.github.solcott.activitytracker.app.visibility.VisibilityTexts
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.textfield.TextFieldState
import io.github.solcott.uistate.PagedState
import io.github.solcott.uistate.pagedStateOf
import kotlinx.io.bytestring.ByteString

/**
 * A new athlete's first run (profile/onboarding), full screen over the feed: their profile started from their Bluesky one and who sees
 * their new activities, then the people they follow there who use the app. Opened by the feed, once per account on a device.
 */
@CircuitSerializable(SessionScope::class) data object OnboardingScreen : Screen

/** Onboarding's two pages. */
enum class OnboardingStep {
    /** Welcome: the profile from Bluesky, and who sees new activities. */
    Profile,

    /** People you know: Bluesky follows who use the app. */
    People,
}

@Immutable
data class OnboardingState(
    val step: OnboardingStep = OnboardingStep.Profile,
    /** Whether the Bluesky profile has been read into the fields; until then they're disabled. */
    val loaded: Boolean,
    val displayName: TextFieldState,
    val description: TextFieldState,
    /** The photo: Bluesky's until the athlete picks or removes one. */
    val avatar: AvatarImage?,
    /**
     * Who new activities start out shown to, as chosen so far and sent to its own sink; saved by Continue. Null while the default is read.
     */
    val audience: VisibilityFields? = null,
    /** Whether Continue is saving and finding who's next. */
    val continuing: Boolean = false,
    /** Bluesky follows who use the app (graph/bluesky-suggestions), loading while the profile page shows. */
    val suggestions: PagedState<ProfileViewBasic, Unit> = pagedStateOf(),
    /** Each suggestion's Follow button. */
    val follows: RowFollows = RowFollows(),
    /** Why the last save or follow failed; the next one clears it. */
    val actionError: UiError? = null,
    val eventSink: (OnboardingEvent) -> Unit = {},
) : CircuitUiState {
    /** Two pages only once People you know has someone in it; the step count shows only then. */
    val stepCount: Int
        get() = if (suggestions.items.isEmpty()) 1 else 2

    /** "1 of 2", or null while there's one page. */
    val stepText: AppText?
        get() = if (stepCount > 1) OnboardingTexts.step(step.ordinal + 1, stepCount) else null

    val nameTooLong: Boolean
        get() = displayName.text.length > EditProfileLimits.DISPLAY_NAME_MAX_LENGTH

    val bioTooLong: Boolean
        get() = description.text.length > EditProfileLimits.DESCRIPTION_MAX_LENGTH

    /** The name's length counter, shown near the limit. */
    val nameCounter: AppText?
        get() = counter(displayName.text.toString(), EditProfileLimits.DISPLAY_NAME_MAX_LENGTH)

    /** The bio's length counter, shown near the limit. */
    val bioCounter: AppText?
        get() = counter(description.text.toString(), EditProfileLimits.DESCRIPTION_MAX_LENGTH)

    /** Continue waits for the profile to load and for both fields to fit. */
    val canContinue: Boolean
        get() = loaded && !continuing && !nameTooLong && !bioTooLong

    /** Whether the audience can be chosen now: read, a session that can choose, and no save running. */
    val canChooseAudience: Boolean
        get() = audience?.canChoose == true && !continuing

    /** [description] under a name Swift export keeps: it leaves out a member named `description`. */
    val bio: TextFieldState
        get() = description

    /** Whether this is People you know, for a native view (Swift reads the step's enum awkwardly). */
    val onPeople: Boolean
        get() = step == OnboardingStep.People

    /** The page's title: Welcome, then People you know. */
    val title: AppText
        get() = AppText.named(if (onPeople) "onboarding_people_title" else "onboarding_welcome")

    /** The name the photo's placeholder takes its initial from. */
    val shownName: String
        get() = displayName.text.toString()

    private fun counter(text: String, max: Int): AppText? =
        if (ProfileFieldTexts.counterShown(text, max)) ProfileFieldTexts.counter(text, max) else null
}

sealed interface OnboardingEvent {
    data class AvatarPicked(val jpeg: ByteString) : OnboardingEvent

    data object RemoveAvatar : OnboardingEvent

    /**
     * Saves the profile and a changed audience through the outbox, then shows People you know when anyone is in it, else ends onboarding.
     */
    data object Continue : OnboardingEvent

    /** Ends onboarding from either page; on Welcome it writes nothing. */
    data object Skip : OnboardingEvent

    /** From People you know, back to Welcome. */
    data object Back : OnboardingEvent

    /** Ends onboarding from People you know. */
    data object Done : OnboardingEvent

    /** Opens [did]'s profile from a row. */
    data class Open(val did: Did) : OnboardingEvent

    data object LoadMore : OnboardingEvent

    data object Retry : OnboardingEvent
}

/** Onboarding's text with a rule (profile/onboarding). */
object OnboardingTexts {
    /** "1 of 2". */
    fun step(number: Int, count: Int): AppText = AppText.named("onboarding_step", AppText.whole(number), AppText.whole(count))

    /** The audiences new activities can start out shown to, each with who that is; Public, where the athlete starts, first. */
    fun audienceOptions(audience: VisibilityFields): List<ChoiceOption> = VisibilityTexts.options(audience.approvesFollowers)

    /**
     * Under the audiences: that anyone can follow the athlete while Followers is chosen, else that one activity can still be shown to
     * others and where to change this later.
     */
    fun audienceExplanation(audience: VisibilityFields): ExplanationText =
        VisibilityTexts.followersExplanation(audience.activity, audience.approvesFollowers)
            ?: ExplanationText(AppText.named("onboarding_audience_line"))

    /** Why the audience can't be chosen, in place of the choices: sign in again, or a server without private data; null when it can. */
    fun audienceLocked(audience: VisibilityFields): AppText? = if (audience.canChoose) null else VisibilityTexts.lockedNote(audience)
}
