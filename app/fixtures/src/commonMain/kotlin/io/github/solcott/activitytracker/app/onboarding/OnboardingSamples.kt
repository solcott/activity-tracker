package io.github.solcott.activitytracker.app.onboarding

import io.github.solcott.activitytracker.app.fixtures.Fixed
import io.github.solcott.activitytracker.app.fixtures.PagedStates
import io.github.solcott.activitytracker.app.fixtures.People
import io.github.solcott.activitytracker.app.fixtures.pagedSamples
import io.github.solcott.activitytracker.app.people.RowFollows
import io.github.solcott.activitytracker.app.profile.AvatarImage
import io.github.solcott.activitytracker.app.visibility.VisibilityFields
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf

/** Onboarding's sample states (profile/onboarding): Alice's first run, started from her Bluesky profile. */
object OnboardingSamples {
    /** Two of Alice's Bluesky follows who use the app. */
    val suggestions: ImmutableList<ProfileViewBasic> = persistentListOf(People.stranger, People.follower)

    private val follows = RowFollows(viewer = Fixed.ALICE)

    /** Welcome, filled from Bluesky, with someone to follow next: "1 of 2". */
    val welcome: OnboardingState
        get() =
            OnboardingState(
                loaded = true,
                displayName = textFieldStateOf("Alice Example"),
                description = textFieldStateOf("Trail runner and weekend climber."),
                avatar = AvatarImage.Saved("https://example.test/alice.jpg"),
                audience = VisibilityFields(),
                suggestions = PagedStates.end(suggestions, Unit),
                follows = follows,
            )

    /** People you know, page two of two. */
    val people: OnboardingState
        get() = welcome.copy(step = OnboardingStep.People)

    /**
     * The people page's content-loading set, keyed by [io.github.solcott.activitytracker.app.fixtures.SampleKind] (the conformance set). A
     * sample with no one in it would end onboarding before this page, so it shows only how the page would draw.
     */
    val all: Map<String, OnboardingState>
        get() = pagedSamples(suggestions, Unit) { people.copy(suggestions = it) }

    /**
     * What [all] doesn't show: Welcome as it loads, alone, too long, saving, on a server without private data, and People you know with a
     * follow on the way.
     */
    val variants: Map<String, OnboardingState>
        get() =
            mapOf(
                "welcome" to welcome,
                "reading" to
                    OnboardingState(
                        loaded = false,
                        displayName = textFieldStateOf(""),
                        description = textFieldStateOf(""),
                        avatar = null,
                    ),
                "welcomeAlone" to welcome.copy(suggestions = PagedStates.end(emptyList(), Unit), avatar = null),
                "bioTooLong" to welcome.copy(description = textFieldStateOf("Trail runner. ".repeat(20))),
                "publicOnly" to welcome.copy(audience = VisibilityFields(canChoose = false, spacesUnsupported = true)),
                "continuing" to welcome.copy(continuing = true),
                "following" to people.copy(follows = follows.copy(pending = persistentSetOf(People.stranger.did))),
            )
}
