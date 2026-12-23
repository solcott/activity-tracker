package io.github.solcott.activitytracker.app.segment

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.runtime.Navigator
import dev.zacsweers.metro.AppScope
import io.github.solcott.activitytracker.app.amenity.rememberPlaceAmenities
import io.github.solcott.activitytracker.app.links.ShareLinks
import io.github.solcott.activitytracker.app.login.LoginScreen
import io.github.solcott.activitytracker.app.login.SignInAsks
import io.github.solcott.activitytracker.app.login.SignInReason
import io.github.solcott.activitytracker.app.login.SignedOutViewer
import io.github.solcott.activitytracker.app.login.rememberSignedOutLinks
import io.github.solcott.activitytracker.app.rememberReload
import io.github.solcott.activitytracker.app.rememberRetainedExtra
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.feed.AnonymousAppView
import io.github.solcott.activitytracker.data.outcomeFlow
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.data.units.deviceRegion
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.GetPath
import io.github.solcott.uistate.ContentState
import io.github.solcott.uistate.circuit.produceRetainedContentState
import kotlin.time.Clock

/**
 * A trail for someone who isn't signed in (segments/signed-out-segment-pages): the same page [rememberPathPage] builds signed in, from the
 * AppView's answers without an account ([AnonymousAppView]): the trail and its served segments, its conditions from Public reports, and
 * what's along it. Rows keep their leaders with no "You:" line, and each opens its segment signed out; photos, clubs and work days ask the
 * viewer to sign in ([SignInAsks]). A trail not served signed out replaces the page with the front page. Units are the device region's, as
 * on every signed-out page.
 */
@CircuitInject(SharedPathScreen::class, AppScope::class)
@Composable
fun SharedPathPresenter(
    screen: SharedPathScreen,
    navigator: Navigator,
    appView: AnonymousAppView,
    asks: SignInAsks,
    shareLinks: ShareLinks,
    clock: Clock,
): PathState {
    val uri = AtUri(screen.uri)
    val reload = rememberReload()
    val answer = produceRetainedContentState<PathAnswer?>(null, screen.uri, reload.key) { outcomeFlow { PathAnswer(appView.path(uri)) } }
    // Not served to a viewer who isn't signed in, for whatever reason: the front page, as for any link waiting for sign-in.
    SideEffect(answer.data) {
        val data = answer.data
        if (data != null && data.output == null) {
            asks.ask = null
            navigator.resetRoot(LoginScreen)
        }
    }
    val loaded = ContentState(answer.data?.output, answer.origin, answer.status)
    // The conditions are extra (segments/trail-reports): the page shows without them, and no error, when they fail to load.
    val rollUp = rememberRetainedExtra(screen.uri, reload.key) { runSuspendCatching { appView.pathConditions(uri) }.getOrNull() }
    val alongFound = rememberPlaceAmenities(appView, uri, reload.key)
    val links = rememberSignedOutLinks(navigator, asks)
    val name = loaded.data?.path?.name.orEmpty()
    return rememberPathPage(
        PathSources(screen.uri, sport = null, loaded, rollUp, alongFound, remember { UnitSystem.defaultFor(deviceRegion()) }, reload),
        clock = clock,
        navigator = navigator,
        shareLink = shareLinks.of(PathScreen(screen.uri)),
        signedOut = SignedOutViewer(name),
    ) { event ->
        when (event) {
            is PathEvent.Open -> links.open(SegmentScreen(event.uri.value))
            is PathEvent.AskSignIn -> links.ask(event.reason, event.createAccount)
            // Photos, clubs and work days are pages that wait for sign-in.
            else -> links.ask(SignInReason.Open)
        }
    }
}

/** The AppView's answer: the trail, or null when it isn't served signed out. */
private class PathAnswer(val output: GetPath.Output?)
