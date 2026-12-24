package io.github.solcott.activitytracker.app.detail

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.runtime.Navigator
import dev.zacsweers.metro.AppScope
import io.github.solcott.activitytracker.app.interactions.CommentsPreview
import io.github.solcott.activitytracker.app.interactions.rememberSignedOutComments
import io.github.solcott.activitytracker.app.links.ShareLinks
import io.github.solcott.activitytracker.app.login.LoginScreen
import io.github.solcott.activitytracker.app.login.SignInAsks
import io.github.solcott.activitytracker.app.login.SignInReason
import io.github.solcott.activitytracker.app.login.SignedOutViewer
import io.github.solcott.activitytracker.app.login.rememberSignedOutLinks
import io.github.solcott.activitytracker.app.mapContent
import io.github.solcott.activitytracker.app.mentions.mentionScreen
import io.github.solcott.activitytracker.app.moderation.rememberRevealed
import io.github.solcott.activitytracker.app.profile.ProfileScreen
import io.github.solcott.activitytracker.app.rememberReload
import io.github.solcott.activitytracker.app.shownName
import io.github.solcott.activitytracker.data.feed.AnonymousAppView
import io.github.solcott.activitytracker.data.outcomeFlow
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.data.units.deviceRegion
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.effectiveRecord
import io.github.solcott.uistate.circuit.produceRetainedContentState
import kotlinx.collections.immutable.persistentListOf

/**
 * An activity's page for someone who isn't signed in (feed/signed-out-pages): the same page the signed-in presenter builds, from the
 * AppView's answers without an account ([AnonymousAppView]), so only what it serves anyone at Public: the activity, its charts, its counts
 * and the comments written for everyone. Nothing of a session: no owner tools, likers, segments, Together with or reporting. Every act asks
 * the viewer to sign in, putting the front page over this one with why ([SignInAsks]); an activity not served signed out replaces the page
 * with the front page, which looks like any link waiting for sign-in.
 */
@CircuitInject(SharedActivityScreen::class, AppScope::class)
@Composable
fun SharedActivityPresenter(
    screen: SharedActivityScreen,
    navigator: Navigator,
    appView: AnonymousAppView,
    asks: SignInAsks,
    shareLinks: ShareLinks,
): ActivityDetailState {
    val uri = AtUri(screen.uri)
    val reload = rememberReload()
    val content = produceRetainedContentState<Answer?>(null, reload.key) { outcomeFlow { Answer(appView.activity(uri)) } }
    val answer = content.data
    // Not served to a viewer who isn't signed in, for whatever reason: the front page, as for any link waiting for sign-in.
    SideEffect(answer) {
        if (answer != null && answer.activity == null) {
            asks.ask = null
            navigator.resetRoot(LoginScreen)
        }
    }
    val served = answer?.activity
    val shown = remember(served) { served?.let { it.copy(record = it.effectiveRecord()) } }
    // No account, so no units chosen: the device's region decides, as it does before an athlete chooses.
    val units = remember { UnitSystem.defaultFor(deviceRegion()) }
    val charts = rememberCharts(uri, reload.key, units, appView::streams)
    val comments = rememberSignedOutComments(uri, reload.key, appView)
    val sport = shown?.record?.sport
    val shownCharts = remember(sport, charts.charts) { chartsFor(sport, charts.charts, emptyList()) }
    val sections = shown?.let { detailSections(it, shownCharts) } ?: persistentListOf()
    val pageContent = rememberPage(shown, shownCharts, persistentListOf())
    val chartSources = remember(shown, sections) { chartSources(shown, sections) }
    val view = rememberPageView()
    val lead = pageContent.cards.firstOrNull { !it.section.isTable }?.section
    val author = shown?.author?.shownName.orEmpty()

    val links = rememberSignedOutLinks(navigator, asks)
    val ask: (SignInReason, Boolean) -> Unit = links::ask
    val sink: (ActivityDetailEvent) -> Unit = { event ->
        when (event) {
            ActivityDetailEvent.Back -> navigator.pop()
            ActivityDetailEvent.Retry -> reload.retry()
            is ActivityDetailEvent.AskSignIn -> ask(event.reason, event.createAccount)
            is ActivityDetailEvent.ToggleCard,
            ActivityDetailEvent.CloseAllData -> view.on(event, lead, screen.uri, navigator)
            // All data in the side pane is this page's; on its own page it's a screen of a session.
            is ActivityDetailEvent.OpenAllData ->
                if (event.inPane) view.on(event, lead, screen.uri, navigator) else ask(SignInReason.Open, false)
            // The author and the people the page lists open their signed-out profiles (profile/signed-out-profile).
            ActivityDetailEvent.OpenAuthor -> shown?.let { links.open(ProfileScreen(it.author.did.value), SignInReason.MoreFrom(author)) }
            is ActivityDetailEvent.OpenProfile -> links.open(ProfileScreen(event.did.value))
            is ActivityDetailEvent.OpenMention -> mentionScreen(event.target)?.let(links::open)
            else -> ask(signedOutReason(event, author), false)
        }
    }

    val revealed = rememberRevealed()
    val page = shown?.let {
        ActivityDetailPage(
            activity = it,
            shareLink = shareLinks.of(ActivityDetailScreen(it.uri.value)),
            comments =
                CommentsPreview.of(it.commentCount, comments.threads, emptyList(), SignedOutViewer.NO_ONE, loading = comments.loading) {
                    ask(SignInReason.Comment, false)
                },
            viewerDid = SignedOutViewer.NO_ONE,
            isOwn = false,
            likesList = null,
            eventSink = sink,
            charts = shownCharts,
            poolLength = poolLength(it.record.poolLength),
            sections = sections,
            page = pageContent,
            route = shownRoute(it.record, null),
            chartSources = chartSources,
            revealed = revealed,
            cardsSettled = charts.settled,
            openCards = view.openCards,
            allData = view.allData,
            signedOut = SignedOutViewer(author),
        )
    }
    return ActivityDetailState(content.mapContent { page }, sink)
}

/** The AppView's answer: the activity, or null when it isn't served signed out. */
private class Answer(val activity: ActivityView?)

/**
 * What [event] on a signed-out page asks the viewer to sign in for: a like, a comment, more from [author] for the author, else opening
 * something only a session shows.
 */
internal fun signedOutReason(event: ActivityDetailEvent, author: String): SignInReason =
    when (event) {
        ActivityDetailEvent.ToggleLike -> SignInReason.Like
        is ActivityDetailEvent.OpenComments -> SignInReason.Comment
        ActivityDetailEvent.OpenAuthor -> SignInReason.MoreFrom(author)
        is ActivityDetailEvent.AskSignIn -> event.reason
        else -> SignInReason.Open
    }
