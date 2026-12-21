package io.github.solcott.activitytracker.app.search

import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.test.FakeNavigator
import io.github.solcott.activitytracker.app.SessionTestFixture
import io.github.solcott.activitytracker.app.awaitUntil
import io.github.solcott.activitytracker.app.people.BlueskyGlimpse
import io.github.solcott.activitytracker.app.people.BlueskyGlimpseEvent
import io.github.solcott.activitytracker.app.people.RowFollows
import io.github.solcott.activitytracker.app.presenterTestOf
import io.github.solcott.activitytracker.app.profile.ProfileScreen
import io.github.solcott.activitytracker.app.profile.rememberBlueskyGlimpse
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.uistate.hasLoaded
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

/** People the athlete follows on Bluesky who use the app (graph/bluesky-suggestions): the few a page shows, and See all. */
class BlueskySuggestionsPresenterTest {
    private val fixture =
        SessionTestFixture().apply {
            bskyFollows = listOf("did:plc:bob", "did:plc:nobody", "did:plc:cat", "did:plc:dan")
            for (name in listOf("bob", "cat", "dan")) {
                blueskyUsers["did:plc:$name"] =
                    """{"did":"did:plc:$name","handle":"$name.test","displayName":"${name.replaceFirstChar { it.uppercase() }}"}"""
            }
        }

    @Test
    fun seeAllListsEveryoneWhoUsesTheAppAndOpensTheirProfiles() = runTest {
        val repos = fixture.repos()
        val navigator = FakeNavigator(BlueskySuggestionsScreen)
        presenterTestOf({ BlueskySuggestionsPresenter(navigator, repos.blueskyFollows, repos.profiles) }) {
            val loaded = awaitUntil { it.suggestions.hasLoaded }
            assertEquals(listOf("did:plc:bob", "did:plc:cat", "did:plc:dan"), loaded.suggestions.items.map { it.did.value })
            loaded.eventSink(BlueskySuggestionsEvent.Open(Did("did:plc:cat")))
            assertEquals(ProfileScreen("did:plc:cat"), navigator.awaitNextScreen())
            loaded.eventSink(BlueskySuggestionsEvent.Back)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun theGlimpseShowsTheFirstFewOnlyWhileWanted() = runTest {
        val repos = fixture.repos()
        val navigator = FakeNavigator(AthleteSearchScreen)
        presenterTestOf({
            Held(rememberBlueskyGlimpse(navigator, repos.blueskyFollows, repos.blueskyDismissal, RowFollows(), limit = 2, enabled = true))
        }) {
            val shown = awaitUntil { it.glimpse.shows }.glimpse
            assertEquals(listOf("did:plc:bob", "did:plc:cat"), shown.accounts.map { it.did.value })
            shown.eventSink(BlueskyGlimpseEvent.SeeAll)
            assertEquals(BlueskySuggestionsScreen, navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun dismissingHidesItOnThisDevice() = runTest {
        val repos = fixture.repos()
        presenterTestOf({
            Held(
                rememberBlueskyGlimpse(
                    FakeNavigator(AthleteSearchScreen),
                    repos.blueskyFollows,
                    repos.blueskyDismissal,
                    RowFollows(),
                    limit = BlueskyGlimpse.IN_SEARCH,
                    enabled = true,
                ),
            )
        }) {
            awaitUntil { it.glimpse.shows }.glimpse.eventSink(BlueskyGlimpseEvent.Dismiss)
            awaitUntil { !it.glimpse.shows }
            cancelAndIgnoreRemainingEvents()
        }
        assertTrue(repos.blueskyDismissal.dismissed.first(), "remembered, so Search and the feed both hide it")
    }
}

/** The glimpse as a state the presenter test harness takes, since it isn't a screen's state of its own. */
private data class Held(val glimpse: BlueskyGlimpse) : CircuitUiState
