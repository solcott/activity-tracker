package io.github.solcott.activitytracker.app.host

import androidx.compose.runtime.Composable
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.presenter.Presenter
import com.slack.circuit.runtime.presenter.presenterOf
import io.github.solcott.activitytracker.app.SessionTestFixture
import io.github.solcott.activitytracker.app.edit.DetailsEvent
import io.github.solcott.activitytracker.app.edit.PickedPhoto
import io.github.solcott.activitytracker.app.nav.TopLevelDestination
import io.github.solcott.activitytracker.app.record.ActivityTypeChoices
import io.github.solcott.activitytracker.app.record.ActivityTypeEvent
import io.github.solcott.activitytracker.app.record.CragEvent
import io.github.solcott.activitytracker.app.record.ManualActivityPresenter
import io.github.solcott.activitytracker.app.record.ManualActivityScreen
import io.github.solcott.activitytracker.app.record.ManualActivityState
import io.github.solcott.activitytracker.app.record.TicksEvent
import io.github.solcott.activitytracker.app.site.CreateRouteScreen
import io.github.solcott.activitytracker.app.site.PickedRoute
import io.github.solcott.activitytracker.app.visibility.VisibilityEvent
import io.github.solcott.activitytracker.atproto.crypto.DpopKey
import io.github.solcott.activitytracker.atproto.oauth.OAuthSession
import io.github.solcott.activitytracker.data.activity.TicksChange
import io.github.solcott.activitytracker.data.activity.WeekSummary
import io.github.solcott.activitytracker.data.inbox.InboxCounts
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.RouteViewBasic
import io.github.solcott.activitytracker.lexicon.app.SiteViewBasic
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.VisitedCragView
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import io.github.solcott.activitytracker.textfield.setTextAndPlaceCursorAtEnd
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Clock
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.io.bytestring.ByteString

/**
 * The real Add activity presenter run by the presenter host over the feed, as the native app runs it (record/manual-entry, Adding a missing
 * route): Add a missing route goes on top, and back again everything typed is still there and the new route's tick sheet is open.
 */
class ManualActivityThroughHostTest {
    @Test
    fun aTripToAddAMissingRouteKeepsTheForm() = runTest {
        val fixture = SessionTestFixture()
        val leftFlank = fixture.site("leftflank", "Left Flank")
        fixture.ownCrags = listOf(VisitedCragView(leftFlank, visits = 12))
        val repos = fixture.repos()
        val host =
            sessionHostOf(
                session = sessionFor(fixture),
                factories = setOf(pages(fixture, repos)),
                subFactories = emptySet(),
                steps = OpenSteps,
            )
        backgroundScope.launch { host.run(HostClock.Immediate) }
        val stack = host.stack(TopLevelDestination.Feed)
        stack.goTo(ManualActivityScreen)
        val states = stack.records.value.last().state.filterIsInstance<ManualActivityState>()

        states.first { it.visibility.defaults != null }.type.eventSink(ActivityTypeEvent.Select(ActivityType(Sport.CLIMB)))
        val listed = states.first { it.crag?.yours?.isNotEmpty() == true }
        listed.crag?.eventSink?.invoke(CragEvent.Pick(leftFlank.uri.value))
        listed.details.description.setTextAndPlaceCursorAtEnd("Windy at the top")
        val photo = PickedPhoto(ByteString(1, 2, 3), "image/webp", width = 3, height = 4)
        listed.details.eventSink(DetailsEvent.PhotosPicked(persistentListOf(photo, photo)))
        listed.visibility.eventSink(VisibilityEvent.ActivityChanged(Visibility.FOLLOWERS))
        states
            .first { it.crag?.chosen != null && it.details.media.size == 2 && it.visibility.activity == Visibility.FOLLOWERS }
            .ticks
            ?.eventSink
            ?.invoke(TicksEvent.OpenAdd)
        states.first { it.ticks?.add != null }.ticks?.eventSink?.invoke(TicksEvent.AddMissing)
        val route = stack.records.first { it.last().screen is CreateRouteScreen }.last()
        // The route's page runs, so the form under it doesn't.
        route.state.first { it is IdleState }

        val ref = StrongRef(AtUri.of(fixture.did, Nsid.FEED_ROUTE, "3kcrack"), TicksChange.PENDING_ROUTE_CID)
        val crag = SiteViewBasic(leftFlank.uri, kind = leftFlank.kind, name = "Left Flank")
        val view = RouteViewBasic(uri = ref.uri, crag = crag, name = "Crack Attack", style = "trad")
        fixture.routePicks.pick(PickedRoute(leftFlank.uri.value, ref, view, added = true))
        stack.pop()

        val back = states.first { it.ticks?.sheet != null }
        assertEquals("Crack Attack", back.ticks?.sheet?.route?.name)
        assertEquals("Windy at the top", back.details.description.text.toString())
        assertEquals(2, back.details.media.size)
        assertEquals(Visibility.FOLLOWERS, back.visibility.activity)
        assertEquals("Left Flank", back.crag?.chosen?.name)
    }

    /** Add activity's own presenter over [repos], and nothing to show for every other page. */
    private fun pages(fixture: SessionTestFixture, repos: SessionTestFixture.Repos) = Presenter.Factory { screen, navigator, _ ->
        when (screen) {
            ManualActivityScreen ->
                presenterOf {
                    ManualActivityPresenter(
                        navigator,
                        repos.activities,
                        repos.units,
                        ActivityTypeChoices(repos.recentTypes),
                        repos.gearChoices,
                        repos.defaults,
                        Clock.System,
                        repos.auth,
                        repos.photoReminder,
                        repos.mentions,
                        repos.feed,
                        repos.sites,
                        repos.routes,
                        fixture.routePicks,
                        repos.venuePicks,
                        fixture.locator,
                        repos.segmentPrefs,
                    )
                }
            else -> IdlePresenter
        }
    }

    private object IdleState : CircuitUiState

    private object IdlePresenter : Presenter<IdleState> {
        @Composable override fun present(): IdleState = IdleState
    }

    private object OpenSteps : SessionSteps {
        override val leaving: Flow<Boolean> = flowOf(false)
        override val left = MutableStateFlow(false)

        override suspend fun resolveSpacesSupport() = Unit

        override val units = MutableStateFlow(UnitSystem.Metric)

        override suspend fun refreshUnits() = Unit

        override val week = MutableStateFlow<WeekSummary?>(null)

        override suspend fun runWeek() = Unit

        override val ownAvatar = MutableStateFlow<String?>(null)

        override suspend fun runAvatar() = Unit

        override suspend fun runCommentDeletes(foreground: Flow<Boolean>) = Unit

        override val inbox = MutableStateFlow(InboxCounts())

        override suspend fun runInbox(foreground: Flow<Boolean>) = Unit

        override suspend fun checkStillHere() = Unit

        override suspend fun runWork() = awaitCancellation()
    }

    private fun sessionFor(fixture: SessionTestFixture): OAuthSession =
        OAuthSession(
            did = fixture.did,
            handle = Handle("alice.test"),
            pdsUrl = "https://pds.test",
            issuer = "https://pds.test",
            tokenEndpoint = "https://pds.test/oauth/token",
            accessToken = "token",
            refreshToken = null,
            expiresAt = null,
            scope = "atproto",
            dpopKey = DpopKey.Serialized(privateKeyDer = "", publicKeyRaw = ""),
        )
}
