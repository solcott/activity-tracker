package io.github.solcott.activitytracker.app.nav

import androidx.compose.foundation.clickable
import androidx.compose.material3.Text
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import co.touchlab.kermit.Logger
import com.slack.circuit.backstack.rememberSaveableBackStack
import com.slack.circuit.foundation.Circuit
import com.slack.circuit.foundation.CircuitCompositionLocals
import com.slack.circuit.foundation.NavigableCircuitContent
import com.slack.circuit.foundation.rememberCircuitNavigator
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.runtime.presenter.presenterOf
import io.github.solcott.activitytracker.app.profile.ProfileScreen
import io.github.solcott.activitytracker.app.search.AthleteSearchPresenter
import io.github.solcott.activitytracker.app.search.AthleteSearchScreen
import io.github.solcott.activitytracker.app.search.AthleteSearchState
import io.github.solcott.activitytracker.app.search.AthleteSearchUi
import io.github.solcott.activitytracker.app.search.SessionSearchHandoff
import io.github.solcott.activitytracker.app.segment.SegmentBrowseScreen
import io.github.solcott.activitytracker.app.site.SiteBrowseScreen
import io.github.solcott.activitytracker.app.testProfiles
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.data.di.signedInTestSession
import io.github.solcott.activitytracker.data.feed.FeedRepository
import io.github.solcott.activitytracker.data.feedstate.LocalLikes
import io.github.solcott.activitytracker.data.profile.AthleteSearchRepository
import io.github.solcott.activitytracker.data.profile.BlueskyFollows
import io.github.solcott.activitytracker.data.profile.BlueskySuggestionsDismissal
import io.github.solcott.activitytracker.data.profile.RecentSearches
import io.github.solcott.activitytracker.lexicon.Did
import io.ktor.client.HttpClient
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Clock
import kotlinx.coroutines.runBlocking

/**
 * The Search tab's Segments mode (segments/segment-browse): the browse screen shows under the tab's switch, what it opens goes on the tab's
 * back stack, and coming back finds the same browse screen, its retained state kept. The browse and profile screens are stand-ins.
 */
@OptIn(ExperimentalTestApi::class)
class SearchTabSegmentsTest {
    private data class BrowseStub(val created: Int, val open: () -> Unit) : CircuitUiState

    private data object ProfileStub : CircuitUiState

    /** How many times a browse presenter's retained state was created afresh. */
    private var created = 0

    /** Never called: nothing is typed into athlete search. */
    private val http = HttpClient()

    @Test
    fun segmentsModeOpensOnTheTabAndKeepsItsStateComingBack() = runComposeUiTest {
        val circuit = circuit()
        lateinit var tab: Navigator
        setContent {
            AppPreview {
                CircuitCompositionLocals(circuit) {
                    val backStack = rememberSaveableBackStack(root = AthleteSearchScreen)
                    tab = rememberCircuitNavigator(backStack = backStack, onRootPop = {})
                    NavigableCircuitContent(navigator = tab, navStack = backStack)
                }
            }
        }

        onNodeWithText("Trails & roads").performClick()
        onNodeWithText("browse 1").performClick()
        onNodeWithText("profile").assertExists()
        assertEquals(ProfileScreen("did:plc:carol"), tab.peek(), "opened on the tab's own back stack")

        runOnIdle { tab.pop() }
        onNodeWithText("browse 1").assertExists()
        assertEquals(1, created, "the same browse screen, not a new one")

        // Dive sites mode shows its own browse screen, which opens on the tab the same way (sites/site-browse).
        onNodeWithText("Dive sites").performClick()
        onNodeWithText("sites 2").performClick()
        onNodeWithText("profile").assertExists()
        runOnIdle { tab.pop() }
        onNodeWithText("sites 2").assertExists()
        assertEquals(2, created, "the same dive site browse screen, not a new one")
    }

    /** Athlete search over a signed-in session, with stubs for the browse screens it embeds and the profile they open. */
    private fun circuit(): Circuit {
        val session = runBlocking { signedInTestSession(http, did = Did("did:plc:alice")) }
        val athletes = AthleteSearchRepository(session.clients)
        val profiles = testProfiles(session.clients)
        val feedState = FeedRepository(session.db, session.clients, LocalLikes(), Logger).state
        val recent = RecentSearches(session.db, session.clients, feedState, Clock.System)
        return Circuit.Builder()
            .addPresenter<AthleteSearchScreen, AthleteSearchState> { _, navigator, _ ->
                presenterOf {
                    AthleteSearchPresenter(
                        navigator,
                        athletes,
                        profiles,
                        recent,
                        SessionSearchHandoff(),
                        BlueskyFollows(session.clients),
                        BlueskySuggestionsDismissal(session.db, session.clients),
                    )
                }
            }
            .addUi<AthleteSearchScreen, AthleteSearchState> { state, modifier -> AthleteSearchUi(state, modifier) }
            .addPresenter<SegmentBrowseScreen, BrowseStub> { _, navigator, _ ->
                presenterOf {
                    val id = rememberRetained { ++created }
                    BrowseStub(id) { navigator.goTo(ProfileScreen("did:plc:carol")) }
                }
            }
            .addUi<SegmentBrowseScreen, BrowseStub> { state, modifier ->
                Text("browse ${state.created}", modifier.clickable { state.open() })
            }
            .addPresenter<SiteBrowseScreen, BrowseStub> { _, navigator, _ ->
                presenterOf {
                    val id = rememberRetained { ++created }
                    BrowseStub(id) { navigator.goTo(ProfileScreen("did:plc:carol")) }
                }
            }
            .addUi<SiteBrowseScreen, BrowseStub> { state, modifier ->
                Text("sites ${state.created}", modifier.clickable { state.open() })
            }
            .addPresenter<ProfileScreen, ProfileStub> { _, _, _ -> presenterOf { ProfileStub } }
            .addUi<ProfileScreen, ProfileStub> { _, modifier -> Text("profile", modifier) }
            .build()
    }
}
