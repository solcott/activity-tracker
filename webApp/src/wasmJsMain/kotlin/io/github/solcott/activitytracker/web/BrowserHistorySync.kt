package io.github.solcott.activitytracker.web

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.NavigationEvent
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import com.slack.circuit.backstack.SaveableBackStack
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.app.links.AppLinkRoutes
import io.github.solcott.activitytracker.app.links.LinkRequests
import io.github.solcott.activitytracker.app.login.LoginScreen
import io.github.solcott.activitytracker.app.nav.BackStackSync
import io.github.solcott.activitytracker.app.nav.HistoryEntry
import io.github.solcott.activitytracker.app.nav.HistoryMirror
import io.github.solcott.activitytracker.app.nav.HistoryOp
import io.github.solcott.activitytracker.app.nav.TopLevelDestination
import io.github.solcott.activitytracker.app.nav.selectTab
import kotlinx.browser.window
import kotlinx.coroutines.flow.first
import org.w3c.dom.PopStateEvent
import org.w3c.dom.events.Event

/**
 * The address bar and the browser's history follow the signed-in stack, and Back and Forward walk it (ui/web-history). The pure rules are
 * [HistoryMirror]'s; this writes them to `window.history` and answers `popstate`. Each entry's state is its place in the history, so the
 * mirror knows where Back or Forward landed, and places go on from one session to the next in the page, so they never repeat. Nothing is
 * written until the link the page was loaded with has opened, so a loaded URL builds its stack first and then gets an entry per screen.
 * Signed out, the address bar keeps the URL the page was loaded with, a link waiting for sign-in, and the front page shows `/`
 * ([HistoryMirror.signedOutPath]); over a shared page shown signed out, the front page gets an entry of its own at the same path, so Back
 * returns to the page ([SyncSignedOut]).
 */
@OptIn(ExperimentalWasmJsInterop::class)
class BrowserHistorySync(private val links: LinkRequests) : BackStackSync {
    @Composable
    override fun Sync(backStack: SaveableBackStack, navigator: Navigator, viewerDid: String) {
        val mirror = remember(backStack) { HistoryMirror() }
        val started = remember(backStack) { BooleanArray(1) }
        val pageBack = pageBack()

        LaunchedEffect(backStack) {
            links.pending.first { it == null }
            snapshotFlow { entriesOf(backStack, viewerDid) }
                .collect { stack ->
                    val ops = if (started[0]) mirror.show(stack) else mirror.start(stack, at = currentPlace()).also { started[0] = true }
                    ops.forEach(::write)
                }
        }

        DisposableEffect(backStack, pageBack) {
            val onPopState: (Event) -> Unit = { event ->
                val place = (event as? PopStateEvent)?.state?.toString()?.toIntOrNull()
                val floor = floor()
                when {
                    !started[0] || place == null -> Unit
                    // An earlier session's entry, another account's maybe: Back stops at this session's first.
                    floor != null && place < floor -> window.history.go(floor - place)
                    else -> landed(mirror, place, backStack, navigator, viewerDid, pageBack)
                }
            }
            window.addEventListener("popstate", onPopState)
            onDispose {
                window.removeEventListener("popstate", onPopState)
                // Signed out, another account, or a leave: the URL goes back to the start, or to a link waiting for sign-in, so a reload
                // keeps it waiting. The entry keeps its place, so the next session numbers on from it, and Back stops there rather than
                // opening this session's pages in the next.
                val place = if (started[0]) mirror.index else currentPlace()
                val path = HistoryMirror.signedOutPath(links.pending.value?.link?.path)
                window.history.replaceState(place.toString().toJsString(), "", path)
                keepFloor(place)
            }
        }
    }

    @Composable
    override fun SyncSignedOut(backStack: SaveableBackStack, navigator: Navigator) {
        // Only a stack that starts on a shared page grows; the front page alone writes nothing.
        if (backStack.rootRecord?.screen is LoginScreen) return
        val mirror = remember(backStack) { HistoryMirror() }
        LaunchedEffect(backStack) {
            val path = HistoryMirror.signedOutPath(links.pending.value?.link?.path)
            var started = false
            snapshotFlow { backStack.toList().asReversed().map { HistoryEntry(it.key, tab = null, path) } }
                .collect { stack ->
                    val ops = if (started) mirror.show(stack) else mirror.start(stack, at = currentPlace()).also { started = true }
                    ops.forEach(::write)
                }
        }
        DisposableEffect(backStack) {
            val onPopState: (Event) -> Unit = { event ->
                val place = (event as? PopStateEvent)?.state?.toString()?.toIntOrNull()
                val entry = place?.let(mirror::landed)
                if (entry != null && backStack.any { it.key == entry.key }) {
                    while (backStack.topRecord?.key != entry.key) navigator.pop()
                }
            }
            window.addEventListener("popstate", onPopState)
            onDispose {
                window.removeEventListener("popstate", onPopState)
                // Signed in from the front page: the session's history numbers on from here, and Back never reopens these entries.
                keepFloor(mirror.index)
            }
        }
    }

    /** What Escape does on the shown page, for the browser's Back: the page's own back, or a pop when it has none. */
    @Composable
    private fun pageBack(): DirectNavigationEventInput? {
        val dispatcher = LocalNavigationEventDispatcherOwner.current?.navigationEventDispatcher ?: return null
        val input = remember(dispatcher) { DirectNavigationEventInput() }
        DisposableEffect(dispatcher, input) {
            dispatcher.addInput(input)
            onDispose { dispatcher.removeInput(input) }
        }
        return input
    }

    /**
     * Back or Forward landed on the entry at [place]: show its record, or open the URL as a link when the stack no longer holds it. Back to
     * the page under the shown one runs the shown page's own back ([pageBack]), since the web draws no other: a form with unsaved changes
     * asks first, and a page of several steps goes back one. While the page stays, the browser goes forward to its entry again.
     */
    private fun landed(
        mirror: HistoryMirror,
        place: Int,
        backStack: SaveableBackStack,
        navigator: Navigator,
        viewerDid: String,
        pageBack: DirectNavigationEventInput?,
    ) {
        val steps = mirror.index - place
        val entry = mirror.landed(place)
        if (entry == null) {
            links.request(window.location.pathname + window.location.search)
            return
        }
        val shown = backStack.topRecord?.key
        if (pageBack != null && steps == 1 && backStack.toList().getOrNull(1)?.key == entry.key) {
            pageBack.backStarted(NavigationEvent())
            pageBack.backCompleted()
            if (backStack.topRecord?.key == shown) {
                window.history.go(1)
                return
            }
        }
        entry.tab?.let { selectTab(backStack, navigator, viewerDid, it, toRoot = false) }
        if (backStack.any { it.key == entry.key }) {
            while (backStack.topRecord?.key != entry.key) navigator.pop()
        } else {
            mirror.takeOver()
            links.request(entry.path)
        }
    }

    private fun entriesOf(backStack: SaveableBackStack, viewerDid: String): List<HistoryEntry> {
        val tab = backStack.rootRecord?.screen?.let { TopLevelDestination.of(it, viewerDid) }
        // The stack lists its top first.
        return backStack.toList().asReversed().map { record ->
            HistoryEntry(record.key, tab, AppLinkRoutes.linkOf(record.screen)?.path ?: "/")
        }
    }

    private fun write(op: HistoryOp) {
        when (op) {
            is HistoryOp.Push -> window.history.pushState(op.index.toString().toJsString(), "", op.entry.path)
            is HistoryOp.Replace -> window.history.replaceState(op.index.toString().toJsString(), "", op.entry.path)
            is HistoryOp.Back -> window.history.go(-op.steps)
        }
    }

    /**
     * The place below which entries are an earlier session's, which Back never opens: where the last session in this tab ended, kept in its
     * storage so a reload keeps it; null before any ended.
     */
    private fun floor(): Int? = runCatching { window.sessionStorage.getItem(FLOOR)?.toIntOrNull() }.getOrNull()

    private fun keepFloor(place: Int) {
        // Storage can be unavailable (private browsing, quota): then no floor is kept.
        runCatching { window.sessionStorage.setItem(FLOOR, place.toString()) }.onFailure {}
    }

    /** The place of the entry the page was loaded on: kept by a reload, else the first. */
    private fun currentPlace(): Int = window.history.state?.toString()?.toIntOrNull() ?: 0
}

/** Where [BrowserHistorySync] keeps the history's floor, the place the last session in this tab ended at. */
private const val FLOOR = "activitytracker.historyFloor"
