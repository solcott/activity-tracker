package io.github.solcott.activitytracker.web

import androidx.compose.ui.window.ComposeViewport
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.createGraph
import io.github.solcott.activitytracker.app.App
import io.github.solcott.activitytracker.app.NetworkConfigs
import io.github.solcott.activitytracker.app.PENDING_LINK_KEY
import io.github.solcott.activitytracker.app.di.AppGraph
import io.github.solcott.activitytracker.atproto.AtprotoConfig
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.app_name
import io.github.solcott.activitytracker.data.auth.parseRedirectParams
import kotlinx.browser.document
import kotlinx.browser.window
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.configureWebResources
import org.jetbrains.compose.resources.getString
import org.maplibre.compose.browser.installMaplibreCompose
import org.w3c.dom.events.Event

@OptIn(ExperimentalWasmJsInterop::class)
fun main() {
    // The OAuth loopback client only allows 127.0.0.1 redirect URIs (any other origin signs in as the hosted web client).
    if (window.location.hostname == "localhost") {
        window.location.replace(window.location.href.replaceFirst("//localhost", "//127.0.0.1"))
        return
    }
    // Resources load from the site's root, not the page's path, so a link's nested URL finds them (ui/web-history).
    configureWebResources { resourcePathMapping { path -> "/$path" } }
    // Points MapLibre GL JS at its worker, bundled with MapLibre Compose, before any map is made.
    installMaplibreCompose()
    val graph = createGraph<WebAppGraph>()

    // Returning from the authorization server: finish sign-in, then strip the params from the URL, and open the link the page was
    // loaded with before sign-in left it (ui/deep-links). Otherwise the page's own URL is a link, opened once a session is.
    val params = parseRedirectParams(window.location.href)
    if ("state" in params && ("code" in params || "error" in params)) {
        window.history.replaceState(null, "", window.location.pathname)
        // Undispatched, so sign-in already says it's finishing when the page first draws, and the front page doesn't flash.
        MainScope().launch(start = CoroutineStart.UNDISPATCHED) { graph.authCoordinator.handleRedirect(params) }
        // Storage can be refused (private browsing, full storage): the page then simply isn't come back to.
        runCatching { window.sessionStorage.getItem(PENDING_LINK_KEY) }.getOrNull()?.let(graph.linkRequests::request)
    } else if (window.location.pathname != "/") {
        graph.linkRequests.request(window.location.pathname + window.location.search)
    }
    // A link waiting for sign-in survives its full-page redirect in this tab's storage.
    MainScope().launch {
        graph.linkRequests.pending.collect { request ->
            runCatching {
                if (request == null) window.sessionStorage.removeItem(PENDING_LINK_KEY)
                else window.sessionStorage.setItem(PENDING_LINK_KEY, request.link.path)
            }
        }
    }

    val history = BrowserHistorySync(graph.linkRequests)

    // index.html's <title> only covers loading; the shared string takes over once the app starts.
    MainScope().launch { document.title = getString(Res.string.app_name) }
    // The browser's safe areas and on-screen keyboard reach the shared UI as WindowInsets, as Android's do; index.html's
    // viewport-fit=cover lets the page draw under them.
    ComposeViewport(document.body!!, configure = { enableBrowserWindowInsets = true }) {
        // Uploads go on only while the tab is open: closing it mid-import asks first, unless the athlete paused imports
        // (data/upload-queue).
        App(
            graph,
            onImportsActive = { active -> window.onbeforeunload = if (active) ::askBeforeUnload else null },
            backStackSync = history,
        )
    }
    // index.html's spinner covers the wasm download; the app draws from here.
    document.getElementById("loading")?.remove()
}

/** Asks the browser to confirm leaving: it shows its own message, whatever is returned. */
private fun askBeforeUnload(event: Event): String {
    event.preventDefault()
    return ""
}

@DependencyGraph(AppScope::class)
interface WebAppGraph : AppGraph {
    @Provides fun atprotoConfig(): AtprotoConfig = NetworkConfigs.web(window.location.origin)
}
