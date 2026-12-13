package io.github.solcott.activitytracker.app.nav

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.slack.circuit.backstack.rememberSaveableBackStack
import com.slack.circuit.foundation.NavigableCircuitContent
import com.slack.circuit.foundation.rememberCircuitNavigator
import com.slack.circuit.runtime.screen.Screen
import io.github.solcott.activitytracker.app.UnderTitleBar
import io.github.solcott.activitytracker.app.di.AppGraph
import io.github.solcott.activitytracker.app.links.AppLinkRoutes
import io.github.solcott.activitytracker.app.login.LoginScreen
import io.github.solcott.activitytracker.app.login.SignInAsk
import io.github.solcott.activitytracker.app.login.SignInReason
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem
import io.github.solcott.activitytracker.app.ui.adaptive.LocalIsNavRoot
import io.github.solcott.activitytracker.app.ui.theme.LocalUiPlatform
import io.github.solcott.activitytracker.app.ui.theme.UiPlatform
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.data.units.deviceRegion

/**
 * Signed out: the login screen, framed on the web as the site's front page. On the web a link to an activity's or post's own page shows
 * that page first (feed/signed-out-pages), on a stack the front page goes over when the viewer acts or asks to sign in, and Back
 * ([BackStackSync.SyncSignedOut]) returns to it; the link keeps waiting, so signing in opens it signed in.
 */
@Composable
fun SignedOutContent(graph: AppGraph, backStackSync: BackStackSync, onRootPop: () -> Unit) {
    val web = LocalUiPlatform.current == UiPlatform.Web
    // Read once: what the page was loaded with. Elsewhere, and for any other link, the front page.
    var start: Screen? by remember { mutableStateOf(if (web) null else LoginScreen) }
    LaunchedEffect(Unit) {
        if (start != null) return@LaunchedEffect
        val waiting = graph.linkRequests.pending.value?.link
        start = waiting?.let { AppLinkRoutes.signedOutPageOf(it, graph.handleResolution::did) } ?: LoginScreen
    }
    val root = start ?: return
    key(root) {
        val backStack = rememberSaveableBackStack(root)
        val navigator = rememberCircuitNavigator(backStack, onRootPop = { onRootPop() })
        backStackSync.SyncSignedOut(backStack, navigator)
        val front = backStack.topRecord?.screen is LoginScreen
        val toFront: ((Boolean) -> Unit)? =
            if (front) {
                null
            } else {
                { createAccount ->
                    graph.signInAsks.ask = SignInAsk(SignInReason.Open, createAccount).takeIf { createAccount }
                    navigator.goTo(LoginScreen)
                }
            }
        // No athlete's units signed out: the region's.
        val units = remember { UnitSystem.defaultFor(deviceRegion()) }
        CompositionLocalProvider(LocalUnitSystem provides units) {
            SignedOutFrame(toFront) {
                UnderTitleBar {
                    // No back button on either page: the browser's Back walks this stack.
                    CompositionLocalProvider(LocalIsNavRoot provides true) { NavigableCircuitContent(navigator, backStack) }
                }
            }
        }
    }
}
