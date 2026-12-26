package io.github.solcott.activitytracker.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidedValue
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.retain.retain
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LifecycleStartEffect
import coil3.ImageLoader
import coil3.compose.setSingletonImageLoaderFactory
import com.slack.circuit.backstack.SaveableBackStack
import com.slack.circuit.backstack.rememberSaveableBackStack
import com.slack.circuit.foundation.CircuitCompositionLocals
import com.slack.circuit.foundation.CircuitContent
import com.slack.circuit.foundation.NavigableCircuitContent
import com.slack.circuit.foundation.navstack.ProvidedValues
import com.slack.circuit.foundation.rememberCircuitNavigator
import com.slack.circuit.subcircuit.LocalSubCircuit
import io.github.solcott.activitytracker.app.di.AppGraph
import io.github.solcott.activitytracker.app.di.SessionGraph
import io.github.solcott.activitytracker.app.di.circuits
import io.github.solcott.activitytracker.app.di.shell
import io.github.solcott.activitytracker.app.feed.FeedScreen
import io.github.solcott.activitytracker.app.links.LinkOpener
import io.github.solcott.activitytracker.app.login.LoginScreen
import io.github.solcott.activitytracker.app.nav.AppShell
import io.github.solcott.activitytracker.app.nav.BackStackSync
import io.github.solcott.activitytracker.app.nav.LocalDesktopWindow
import io.github.solcott.activitytracker.app.nav.MAC_TITLE_BAR_HEIGHT
import io.github.solcott.activitytracker.app.nav.SignedOutContent
import io.github.solcott.activitytracker.app.nav.appNavDecoration
import io.github.solcott.activitytracker.app.nav.openLink
import io.github.solcott.activitytracker.app.record.RecordScreen
import io.github.solcott.activitytracker.app.settings.LeaveScreen
import io.github.solcott.activitytracker.app.settings.LeftElsewhereScreen
import io.github.solcott.activitytracker.app.ui.HeldPhotoFetcher
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem
import io.github.solcott.activitytracker.app.ui.ThumbnailInterceptor
import io.github.solcott.activitytracker.app.ui.adaptive.LocalIsNavRoot
import io.github.solcott.activitytracker.app.ui.logToKermit
import io.github.solcott.activitytracker.app.ui.onRouteImageSession
import io.github.solcott.activitytracker.app.ui.reducesMotion
import io.github.solcott.activitytracker.app.ui.theme.AppTheme
import io.github.solcott.activitytracker.app.ui.theme.LocalUiPlatform
import io.github.solcott.activitytracker.app.ui.theme.UiPlatform
import io.github.solcott.activitytracker.lexicon.Did
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.collectLatest

/**
 * Root: signed out → [LoginScreen] on the app-scoped Circuit (on the web framed as the site's front page, or a shared page first:
 * [SignedOutContent]); signed in → a fresh `SessionGraph` (keyed by DID) whose Circuit hosts the navigable signed-in screens.
 */
@Composable
fun App(
    graph: AppGraph,
    modifier: Modifier = Modifier,
    onRootPop: () -> Unit = {},
    /** Hears whether the signed-in athlete has an import uploading and not paused, so desktop and web ask before closing. */
    onImportsActive: (Boolean) -> Unit = {},
    /** Keeps the web's address bar and history in step with the signed-in stack (ui/web-history); nothing elsewhere. */
    backStackSync: BackStackSync = BackStackSync.None,
) {
    // Retained: after an Android phone turns, the pages must be in the new activity's first frame, or what they retained is dropped.
    var restored by retain { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        graph.authRepository.restore()
        restored = true
    }
    // A session whose refresh was refused ends the way a sign-out does, for as long as the app runs (auth/oauth-session).
    LaunchedEffect(Unit) { graph.authRepository.endExpiredSessions() }
    val session by graph.authRepository.session.collectAsState()
    // Signing out, or starting signed out, drops the feed's map images (feed/feed-route-map).
    LaunchedEffect(restored, session?.did) { if (restored) onRouteImageSession(session?.did?.value) }
    UseHeldPhotoImageLoader()

    AppTheme(modifier) {
        if (!restored) {
            StartingUp()
            return@AppTheme
        }
        val current = session
        if (current == null) {
            CircuitCompositionLocals(graph.circuits.appCircuit.circuit) { SignedOutContent(graph, backStackSync, onRootPop) }
        } else {
            key(current.did) {
                // Ends with this account's composition (a sign-out, or another account), and its work with it.
                val sessionGraph = retainSessionGraph { graph.createSessionGraph(current) }
                // The image loader is app-wide; the photos it shows from this device's uploads are the signed-in session's.
                DisposableEffect(sessionGraph) {
                    val held = sessionGraph.feedRepository.heldPhotos
                    HeldPhotoFetcher.Factory.session.value = held
                    onDispose { HeldPhotoFetcher.Factory.session.compareAndSet(held, null) }
                }
                // The Inbox is counted when the app comes back to the foreground and while it stays there (graph/inbox-updates).
                LifecycleStartEffect(sessionGraph) {
                    sessionGraph.sessionRunner.inForeground(true)
                    onStopOrDispose { sessionGraph.sessionRunner.inForeground(false) }
                }
                // On Android and desktop, coming back without a redirect is all that tells of a sign-in as a club given up in the browser
                // (clubs/club-hosting).
                LifecycleResumeEffect(sessionGraph) {
                    graph.authCoordinator.returnedToApp()
                    onPauseOrDispose {}
                }
                val mode by sessionGraph.sessionRunner.mode.collectAsState()
                val units by sessionGraph.unitsRepository.units.collectAsState()
                CompositionLocalProvider(LocalUnitSystem provides units, LocalSubCircuit provides sessionGraph.circuits.subCircuit) {
                    CircuitCompositionLocals(sessionGraph.circuits.sessionCircuit.circuit) {
                        when (mode) {
                            SessionMode.Unknown -> StartingUp()
                            // Only the leave, which resumes; nothing else runs, since it would write behind the leave.
                            SessionMode.Leaving ->
                                CompositionLocalProvider(LocalIsNavRoot provides true) {
                                    UnderTitleBar { CircuitContent(LeaveScreen(resume = true)) }
                                }
                            // Nothing is sent until the athlete discards this device's work or rejoins, which brings the app back.
                            SessionMode.LeftElsewhere ->
                                CompositionLocalProvider(LocalIsNavRoot provides true) {
                                    UnderTitleBar { CircuitContent(LeftElsewhereScreen) }
                                }
                            SessionMode.Open -> {
                                ImportsActive(sessionGraph, onImportsActive)
                                SessionContent(graph, sessionGraph, current.did, current.handle.value, onRootPop, backStackSync)
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * [content] below macOS's transparent title bar, whose row the desktop shell's toolbar takes (ui/desktop-window): a screen outside the
 * shell leaves it the traffic lights' row, which drags the window. As it is elsewhere.
 */
@Composable
internal fun UnderTitleBar(content: @Composable () -> Unit) {
    val window = LocalDesktopWindow.current
    val titleBar = window != null && window.fullWindowContent
    Column(Modifier.fillMaxSize()) {
        if (titleBar) Spacer(Modifier.fillMaxWidth().height(MAC_TITLE_BAR_HEIGHT).then(checkNotNull(window).titleBarArea))
        Box(Modifier.weight(1f)) { content() }
    }
}

/** Tells desktop and web whether an import is uploading, so they ask before closing mid-import (data/upload-queue). */
@Composable
private fun ImportsActive(sessionGraph: SessionGraph, onImportsActive: (Boolean) -> Unit) {
    val importsActive by rememberUpdatedState(onImportsActive)
    LaunchedEffect(Unit) { sessionGraph.uploadQueue.importsActive.collect { importsActive(it) } }
    DisposableEffect(Unit) { onDispose { importsActive(false) } }
}

/**
 * Makes the app's image loader one that also serves `heldphoto:` URLs from the signed-in session's uploads ([HeldPhotoFetcher]) and loads
 * network images with the platform's own client where it has one ([addPlatformNetworkFetcher]). The loader is app-wide and set once; every
 * composition that draws the app's screens calls this, since whichever draws first sets it. Its warnings and failed loads go to Kermit.
 */
@Composable
@ReadOnlyComposable
internal fun UseHeldPhotoImageLoader() {
    setSingletonImageLoaderFactory { context ->
        ImageLoader.Builder(context)
            .logToKermit("Images")
            .components {
                add(ThumbnailInterceptor())
                add(HeldPhotoFetcher.Factory())
                addPlatformNetworkFetcher()
            }
            .build()
    }
}

/** The signed-in app: the navigable screens in the shell, from the feed. */
@Composable
private fun SessionContent(
    graph: AppGraph,
    sessionGraph: SessionGraph,
    did: Did,
    handle: String,
    onRootPop: () -> Unit,
    backStackSync: BackStackSync,
) {
    val circuit = sessionGraph.circuits.sessionCircuit.circuit
    val backStack = rememberSaveableBackStack(root = FeedScreen)
    // Named, so Kotlin takes the overload that hears Back (desktop and web's Escape): the two-argument one installs no handler. A page's
    // own
    // back (AppTopBar) is added later and so heard first; this pops a page that has none.
    val navigator = rememberCircuitNavigator(backStack = backStack, onRootPop = { onRootPop() }, enableBackHandler = true)
    // An unfinished recording of this account's, from before the app stopped, is offered back first, and one
    // still going since its session expired is shown as it is (record/gps-recording). Once a session: a turn mid-recording leaves the
    // athlete on the page they're on.
    var recordingOffered by retain { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (recordingOffered) return@LaunchedEffect
        graph.activityRecorder.recover(did.value)
        // After the first frame: navigating while the root screen is still being placed crashes Compose's insets on
        // iOS.
        withFrameNanos {}
        val recording = graph.activityRecorder.state.value
        if (recording.recovered || recording.inProgressFor(did.value)) navigator.goTo(RecordScreen)
        recordingOffered = true
    }
    // A link, or a notification's request (Record, Account), waiting since before the session opened or arriving now
    // (ui/deep-links). A newer one replaces one still being read.
    LaunchedEffect(Unit) {
        withFrameNanos {}
        val opener = LinkOpener(did.value, graph.handleResolution)
        graph.linkRequests.pending.collectLatest { request ->
            if (request == null) return@collectLatest
            opener.open(request)?.let { openLink(backStack, navigator, did.value, it) }
            graph.linkRequests.handled(request)
        }
    }
    backStackSync.Sync(backStack, navigator, did.value)
    val avatar by sessionGraph.sessionRunner.ownAvatar.collectAsState()
    val inbox by sessionGraph.sessionRunner.inbox.collectAsState()
    val handoff = sessionGraph.shell.searchHandoff
    // Desktop's panel lists the athlete's clubs; nothing is read where no panel shows them (a count costs a request per club).
    val sidebarClubs = sessionGraph.shell.sidebarClubs
    val desktop = LocalUiPlatform.current == UiPlatform.Desktop
    if (desktop) LaunchedEffect(sidebarClubs) { sidebarClubs.run() }
    val clubList by sidebarClubs.clubs.collectAsState()
    val clubs = remember(clubList) { clubList.toImmutableList() }
    AppShell(
        backStack,
        navigator,
        viewerDid = did.value,
        avatarUrl = avatar,
        inbox = inbox,
        handle = handle,
        canRecord = graph.locationTracker.isSupported,
        clubs = clubs,
        onSearch = handoff::handOff,
    ) { contentModifier ->
        NavigableCircuitContent(
            navigator = navigator,
            navStack = backStack,
            modifier = contentModifier,
            providedValues = rootFlags(backStack),
            // Settings beside its page on a wide window; otherwise Android's predictive back, and the
            // default transition elsewhere.
            decoration = reducesMotion().let { reduced -> remember(circuit, reduced) { appNavDecoration(circuit, reduced) } },
        )
    }
}

/** Tells each screen whether it's the root of the stack ([LocalIsNavRoot]), which drops its back button. */
private fun rootFlags(backStack: SaveableBackStack): Map<SaveableBackStack.Record, ProvidedValues> {
    val root = backStack.rootRecord
    return backStack.associateWith { record -> RootFlag(isRoot = record == root) }
}

/**
 * A class, not a `ProvidedValues { }` lambda: on Kotlin 2.5.0-Beta2 a lambda converted to a library's `fun interface` with a composable
 * method linked against the method's signature from before the Compose compiler adds its parameters, which killed the first signed-in frame
 * of the Compose UI on Kotlin/Native (`IrLinkageError: No function found for symbol …ProvidedValues.provideValues`). The iOS app no longer
 * ships Compose UI and the JVM targets never hit it; the class stays because it costs nothing.
 */
private class RootFlag(private val isRoot: Boolean) : ProvidedValues {
    @Composable override fun provideValues(): List<ProvidedValue<*>> = listOf(LocalIsNavRoot provides isRoot)
}
