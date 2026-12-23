package io.github.solcott.activitytracker.app.segment

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import dev.zacsweers.metro.AppScope
import io.github.solcott.activitytracker.activityfile.TimeZones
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
import io.github.solcott.activitytracker.lexicon.app.BoardPeriod
import io.github.solcott.activitytracker.lexicon.app.GetSegment
import io.github.solcott.activitytracker.lexicon.app.SegmentStatus
import io.github.solcott.activitytracker.lexicon.app.currentName
import io.github.solcott.activitytracker.lexicon.app.of
import io.github.solcott.uistate.ContentState
import io.github.solcott.uistate.circuit.produceRetainedContentState
import kotlin.time.Clock
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/**
 * A segment for someone who isn't signed in (segments/signed-out-segment-pages): the same [SegmentState] the signed-in presenter builds
 * ([rememberSegmentShape]), from the AppView's answers without an account ([AnonymousAppView]): the segment, its conditions and what's
 * along it, and its leaderboard's leader from the board served signed out. Nothing of a viewer: no star, goal, efforts, names to propose,
 * Mayor (never asked for) or own place; its conditions card offers Report conditions alone. Its trails and the original of a duplicate open
 * signed out; the leaderboard and every other page ask the viewer to sign in, with why ([SignInAsks]). A segment not served signed out
 * replaces the page with the front page, which looks like any link waiting for sign-in. Units are the device region's, as on every
 * signed-out page.
 */
@CircuitInject(SharedSegmentScreen::class, AppScope::class)
@Composable
fun SharedSegmentPresenter(
    screen: SharedSegmentScreen,
    navigator: Navigator,
    appView: AnonymousAppView,
    asks: SignInAsks,
    shareLinks: ShareLinks,
    clock: Clock,
): SegmentState {
    // The segment shown: the screen's, or another of its segment group chosen on the page (segments/segment-groups).
    var shown by rememberRetained { mutableStateOf(screen.uri) }
    val uri = AtUri(shown)
    val reload = rememberReload()
    val detail =
        produceRetainedContentState<SegmentAnswer?>(null, shown, reload.key) { outcomeFlow { SegmentAnswer(appView.segment(uri)) } }
    val answer = detail.data
    // Not served to a viewer who isn't signed in, for whatever reason: the front page, as for any link waiting for sign-in.
    SideEffect(answer) {
        if (answer != null && answer.output == null) {
            asks.ask = null
            navigator.resetRoot(LoginScreen)
        }
    }
    val read = ContentState(answer?.output, detail.origin, detail.status)
    val alongFound = rememberPlaceAmenities(appView, uri, reload.key)
    val shape = rememberSegmentShape(read, alongFound, remember { UnitSystem.defaultFor(deviceRegion()) }, clock)
    val segment = shape.segment
    // The leaderboard's leader, from its first entry served signed out, which ranks Public efforts only; no place of the viewer's.
    val active = segment?.let { SegmentStatus.of(it.status) == SegmentStatus.ACTIVE && it.ranksEfforts } == true
    val leaderboard =
        rememberRetainedExtra(shown, reload.key, enabled = active) {
            runSuspendCatching { appView.leaderboard(uri, period = BoardPeriod.ALL_TIME, limit = 1) }
                .getOrNull()
                ?.let { LeaderboardSummary(it.entries.firstOrNull(), viewer = null) }
        }
    // The trails it's on, named as served signed out: extra, so none until they load or when they fail.
    val pathUris = remember(segment?.paths) { segment?.paths.orEmpty().toImmutableList() }
    val trails =
        rememberRetainedExtra(pathUris) {
            runSuspendCatching { appView.paths(pathUris) }.getOrNull()?.map { SegmentTrail(it.uri, it.name) }?.toImmutableList()
        } ?: persistentListOf()
    // What the segment is like now: its card as anyone sees it, with no report of the viewer's to offer.
    val zone = remember { TimeZones.device() }
    val card = remember(segment) { TrailReportTexts.signedOutCard(segment, clock.now(), zone) }
    val name = segment?.currentName.orEmpty()
    val links = rememberSignedOutLinks(navigator, asks)
    val reports =
        ReportFields(card = card) { event ->
            // Every report act needs an account; the photos and the reports open pages that wait for sign-in.
            when (event) {
                ReportEvent.Open -> links.ask(SignInReason.ReportConditions)
                else -> links.ask(SignInReason.Open)
            }
        }

    return SegmentState(
        content = shape.content,
        polyline = shape.polyline,
        credit = shape.credit,
        leaderboard = leaderboard,
        trails = trails,
        profile = shape.profile,
        group = shape.group,
        shown = uri,
        reports = reports,
        amenities = shape.amenities,
        raceOrganizer = shape.raceOrganizer,
        rapids = shape.rapids,
        shareLink = segment?.let { shareLinks.of(SegmentScreen(it.uri.value)) },
        signedOut = SignedOutViewer(name),
    ) { event ->
        when (event) {
            SegmentEvent.Back -> navigator.pop()
            SegmentEvent.Retry -> reload.retry()
            is SegmentEvent.AskSignIn -> links.ask(event.reason, event.createAccount)
            SegmentEvent.OpenLeaderboard -> links.ask(SignInReason.Leaderboard)
            is SegmentEvent.OpenTrail -> links.open(PathScreen(event.uri.value, segment?.record?.sport))
            SegmentEvent.OpenOriginal -> segment?.duplicateOf?.let { links.open(SegmentScreen(it.value)) }
            // Shown in place, as signed in (segments/segment-groups).
            is SegmentEvent.SwitchGroup -> shown = shownAfter(shape.group, event, shown)
            else -> links.ask(SignInReason.Open)
        }
    }
}

/** The AppView's answer: the segment, or null when it isn't served signed out. */
private class SegmentAnswer(val output: GetSegment.Output?)
