package io.github.solcott.activitytracker.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.currentComposer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.retain.LocalRetainedValuesStoreProvider
import androidx.compose.runtime.retain.ManagedRetainedValuesStore
import androidx.compose.runtime.retain.RetainedValuesStore
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.slack.circuit.retained.CircuitRetainedSettings
import com.slack.circuit.retained.ExperimentalCircuitRetainedApi
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.createGraphFactory
import io.github.solcott.activitytracker.app.di.AppCircuits
import io.github.solcott.activitytracker.app.di.AppGraph
import io.github.solcott.activitytracker.app.di.SessionCircuits
import io.github.solcott.activitytracker.app.di.SessionGraph
import io.github.solcott.activitytracker.app.di.ShellBindings
import io.github.solcott.activitytracker.app.di.circuits
import io.github.solcott.activitytracker.app.di.shell
import io.github.solcott.activitytracker.app.fixtures.fakeActivity
import io.github.solcott.activitytracker.app.fixtures.fakeActivityRecord
import io.github.solcott.activitytracker.app.ui.theme.LocalUiPlatform
import io.github.solcott.activitytracker.app.ui.theme.UiPlatform
import io.github.solcott.activitytracker.atproto.AtprotoConfig
import io.github.solcott.activitytracker.atproto.OAuthClientConfig
import io.github.solcott.activitytracker.atproto.crypto.DpopKey
import io.github.solcott.activitytracker.atproto.oauth.OAuthSession
import io.github.solcott.activitytracker.atproto.oauth.OAuthStore
import io.github.solcott.activitytracker.data.appLoopback
import io.github.solcott.activitytracker.data.auth.AuthBrowser
import io.github.solcott.activitytracker.data.auth.DesktopSecretCipher
import io.github.solcott.activitytracker.data.auth.InMemorySecretCipher
import io.github.solcott.activitytracker.data.auth.SecretCipher
import io.github.solcott.activitytracker.data.db.AppDatabase
import io.github.solcott.activitytracker.data.db.DatabaseBindings
import io.github.solcott.activitytracker.data.db.inMemoryDatabase
import io.github.solcott.activitytracker.data.di.DesktopAppDirs
import io.github.solcott.activitytracker.data.di.HttpBindings
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.app.AppScopes
import io.github.solcott.activitytracker.lexicon.app.GetAuthorActivities
import io.github.solcott.activitytracker.lexicon.app.GetTimeline
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlinx.coroutines.runBlocking

/**
 * Turning an Android phone recreates the activity: the composition goes and a new one starts, holding what was retained only until its
 * first frame ends. [App] over the whole app's graph keeps a page's content, choices and place through that, and still ends the session's
 * graph on a sign-out or for another account.
 */
@OptIn(ExperimentalTestApi::class, ExperimentalCircuitRetainedApi::class)
class AppRecreationTest {
    private val requests = CopyOnWriteArrayList<String>()
    private val http =
        HttpClient(
            MockEngine { request ->
                val method = request.url.encodedPath.substringAfterLast('/')
                requests += method
                val json = headersOf("Content-Type", "application/json")
                when (method) {
                    "com.atproto.server.getServiceAuth" -> respond("""{"token":"token"}""", HttpStatusCode.OK, json)
                    GetTimeline.NSID -> respond(timeline(), HttpStatusCode.OK, json)
                    GetAuthorActivities.NSID -> respond(own(), HttpStatusCode.OK, json)
                    else -> respond("", HttpStatusCode.NotFound)
                }
            },
        ) {
            expectSuccess = false
        }
    private val real =
        createGraphFactory<RecreationAppGraph.Factory>()
            .create(DesktopAppDirs(createTempDirectory("app-recreation")), inMemoryDatabase(), http, InMemorySecretCipher(), {})
    private val graph = WatchedGraph(real)
    private val retainedByDefault = CircuitRetainedSettings.useFirstParty

    /** As on Android, where Circuit's retained state rides on Compose's `retain`. */
    @BeforeTest
    fun retainAsAndroidDoes() {
        CircuitRetainedSettings.useFirstParty = true
    }

    @AfterTest
    fun restoreDefault() {
        CircuitRetainedSettings.useFirstParty = retainedByDefault
    }

    @Test
    fun aTurnKeepsTheFeedsActivitiesAndPlaceWithoutLoadingAgain() = runComposeUiTest {
        val phone = signedInPhone()
        waitForText("Ride 1")
        onAllNodesWithText("Ride 1").onFirst().assertIsDisplayed()
        onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Ride 15"))
        waitForIdle()
        val loads = requests.count { it == GetTimeline.NSID }

        phone.turn()

        onNodeWithText("Ride 15").assertIsDisplayed()
        phone.settle()
        onNodeWithText("Ride 15").assertIsDisplayed()
        assertEquals(loads, requests.count { it == GetTimeline.NSID }, "the feed wasn't loaded again")
        assertEquals(listOf(ALICE), graph.opened, "the session's graph outlives the turn")
        assertEquals(emptyList(), graph.closed)
    }

    @Test
    fun aTurnKeepsTheScopeChosen() = runComposeUiTest {
        val phone = signedInPhone()
        waitForText("Ride 1")
        onNodeWithText("Following").performClick()
        waitForText("Mine")
        onNodeWithText("Mine").performClick()
        waitForText("Own run")
        val loads = requests.count { it == GetAuthorActivities.NSID }

        phone.turn()

        onNodeWithText("Own run").assertIsDisplayed()
        phone.settle()
        onNodeWithText("Own run").assertIsDisplayed()
        onNodeWithText("Mine").assertIsDisplayed()
        assertEquals(loads, requests.count { it == GetAuthorActivities.NSID })
    }

    @Test
    fun signingOutAfterATurnClosesTheSessionsGraph() = runComposeUiTest {
        val phone = signedInPhone()
        waitForText("Ride 1")
        phone.turn()
        assertEquals(emptyList(), graph.closed)

        runBlocking { graph.authRepository.signOut() }

        waitForText("Sign in")
        onAllNodesWithText("Ride 1").assertNone()
        assertEquals(listOf(ALICE), graph.closed)

        phone.turn()
        onNodeWithText("Sign in").assertIsDisplayed()
        assertEquals(listOf(ALICE), graph.closed, "closed once")
    }

    @Test
    fun anotherAccountSignedInDuringATurnShowsNothingOfTheLast() = runComposeUiTest {
        val phone = signedInPhone()
        waitForText("Ride 1")
        onNodeWithText("Following").performClick()
        waitForText("Mine")
        onNodeWithText("Mine").performClick()
        waitForText("Own run")

        phone.turn {
            graph.authRepository.signOut()
            signIn(BOB, "bob.test")
        }

        onAllNodesWithText("Own run").assertNone()
        waitForText("Ride 1")
        onNodeWithText("Following").assertIsDisplayed()
        assertEquals(listOf(ALICE, BOB), graph.opened)
        assertEquals(listOf(ALICE), graph.closed)
    }

    private fun androidx.compose.ui.test.SemanticsNodeInteractionCollection.assertNone() = assertEquals(0, fetchSemanticsNodes().size)

    private fun ComposeUiTest.waitForText(text: String) =
        waitUntil("\"$text\" shows", TIMEOUT_MS) { onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

    private suspend fun signIn(did: Did, handle: String) {
        real.oauthStore.saveSession(
            OAuthSession(
                did = did,
                handle = Handle(handle),
                pdsUrl = "http://pds.test",
                issuer = "http://pds.test",
                tokenEndpoint = "http://pds.test/oauth/token",
                accessToken = "at",
                refreshToken = "rt",
                expiresAt = Clock.System.now() + 1.hours,
                scope = AppScopes.DEFAULT_SCOPE,
                dpopKey = DpopKey.generate().serialize(),
            ),
        )
        graph.authRepository.restore()
    }

    private fun ComposeUiTest.signedInPhone(): Phone {
        runBlocking { signIn(ALICE, "alice.test") }
        return Phone(this).also { phone -> setContent { phone.Screen { App(graph) } } }
    }

    private fun timeline(): String =
        AtJson.encodeToString(
            GetTimeline.Output.serializer(),
            GetTimeline.Output(feed = (1..20).map { fakeActivity(rkey = "3kride$it", record = fakeActivityRecord(title = "Ride $it")) }),
        )

    private fun own(): String =
        AtJson.encodeToString(
            GetAuthorActivities.Output.serializer(),
            GetAuthorActivities.Output(activities = listOf(fakeActivity(rkey = "3krun", record = fakeActivityRecord(title = "Own run")))),
        )

    private companion object {
        val ALICE = Did("did:plc:alice")
        val BOB = Did("did:plc:bob")
        const val TIMEOUT_MS = 20_000L
    }
}

/**
 * An Android phone's activity, as far as Compose sees it: [turn] ends the composition and starts another with the saved state and the
 * retained values, which last only until the new one's first frame ends (`LifecycleRetainedValuesStoreOwner` in Compose UI for Android).
 */
@OptIn(ExperimentalTestApi::class)
private class Phone(private val test: ComposeUiTest) {
    private val retained = ActivityRetainedValuesStore()
    private var saved = SaveableStateRegistry(emptyMap()) { true }
    private var shown by mutableStateOf(true)
    private var portrait by mutableStateOf(true)

    @Composable
    fun Screen(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
        if (!shown) return
        CompositionLocalProvider(LocalSaveableStateRegistry provides saved, LocalUiPlatform provides UiPlatform.Android) {
            LocalRetainedValuesStoreProvider(retained) {
                Box(modifier.requiredSize(if (portrait) DpSize(400.dp, 760.dp) else DpSize(900.dp, 400.dp))) { content() }
            }
            val composer = currentComposer
            DisposableEffect(Unit) {
                val firstFrame = composer.scheduleFrameEndCallback { retained.firstFrameDrawn() }
                onDispose { firstFrame.cancel() }
            }
        }
    }

    /** Turns the phone, with [meanwhile] happening between the two activities. */
    fun turn(meanwhile: suspend () -> Unit = {}) {
        test.runOnIdle {
            saved = SaveableStateRegistry(saved.performSave()) { true }
            retained.activityStopped()
            shown = false
        }
        test.waitForIdle()
        runBlocking { meanwhile() }
        test.runOnIdle {
            portrait = !portrait
            shown = true
        }
        test.waitForIdle()
    }

    /** Gives a reload the time to show, had one started. */
    fun settle() {
        Thread.sleep(SETTLE_MS)
        test.waitForIdle()
    }

    private companion object {
        const val SETTLE_MS = 500L
    }
}

private class ActivityRetainedValuesStore(private val store: ManagedRetainedValuesStore = ManagedRetainedValuesStore()) :
    RetainedValuesStore by store {
    init {
        store.onContentEnteredComposition()
    }

    fun activityStopped() = store.onContentExitComposition()

    fun firstFrameDrawn() {
        if (store.isRetainingExitedValues) store.onContentEnteredComposition()
    }

    // The activity's lifecycle says when, not the composition.
    override fun onContentEnteredComposition() = Unit

    override fun onContentExitComposition() = Unit
}

/** The whole app's graph, its server mocked and its storage in memory. */
@DependencyGraph(AppScope::class, excludes = [DatabaseBindings::class, HttpBindings::class, DesktopSecretCipher::class])
internal interface RecreationAppGraph : AppGraph {
    val oauthStore: OAuthStore

    @Provides
    fun atprotoConfig(): AtprotoConfig =
        AtprotoConfig(
            "http://plc.test",
            null,
            "http://appview.test",
            "did:web:appview.test",
            OAuthClientConfig.appLoopback("http://127.0.0.1/"),
        )

    @DependencyGraph.Factory
    fun interface Factory {
        fun create(
            @Provides dirs: DesktopAppDirs,
            @Provides db: AppDatabase,
            @Provides http: HttpClient,
            @Provides cipher: SecretCipher,
            @Provides browser: AuthBrowser,
        ): RecreationAppGraph
    }
}

/** [real], noting each session graph it makes and each one closed. */
private class WatchedGraph(private val real: AppGraph) : AppGraph by real, AppCircuits by real.circuits {
    val opened = CopyOnWriteArrayList<Did>()
    val closed = CopyOnWriteArrayList<Did>()

    override fun createSessionGraph(session: OAuthSession): SessionGraph {
        opened += session.did
        return WatchedSession(real.createSessionGraph(session)) { closed += session.did }
    }
}

private class WatchedSession(private val real: SessionGraph, private val onClose: () -> Unit) :
    SessionGraph by real, SessionCircuits by real.circuits, ShellBindings by real.shell {
    override fun close() {
        onClose()
        real.close()
    }
}
