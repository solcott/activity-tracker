package io.github.solcott.activitytracker.app.profile

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import dev.zacsweers.metro.AppScope
import io.github.solcott.activitytracker.app.activitylist.ActivityListEvent
import io.github.solcott.activitytracker.app.detail.ActivityDetailScreen
import io.github.solcott.activitytracker.app.links.ShareLinks
import io.github.solcott.activitytracker.app.login.LoginScreen
import io.github.solcott.activitytracker.app.login.SignInAsks
import io.github.solcott.activitytracker.app.login.SignInReason
import io.github.solcott.activitytracker.app.login.SignedOutLinks
import io.github.solcott.activitytracker.app.login.SignedOutViewer
import io.github.solcott.activitytracker.app.login.rememberSignedOutLinks
import io.github.solcott.activitytracker.app.mapContent
import io.github.solcott.activitytracker.app.mentions.mentionScreen
import io.github.solcott.activitytracker.app.moderation.rememberRevealed
import io.github.solcott.activitytracker.app.post.PostPageScreen
import io.github.solcott.activitytracker.app.posts.PostEvent
import io.github.solcott.activitytracker.app.rememberReload
import io.github.solcott.activitytracker.app.shownName
import io.github.solcott.activitytracker.data.feed.AnonymousAppView
import io.github.solcott.activitytracker.data.outcomeFlow
import io.github.solcott.activitytracker.data.outcomeOf
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.PostView
import io.github.solcott.activitytracker.lexicon.app.ProfileView
import io.github.solcott.uistate.circuit.produceRetainedContentState
import io.github.solcott.uistate.circuit.rememberRetainedPaging
import io.github.solcott.uistate.pageOf
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow

/**
 * A profile for someone who isn't signed in (profile/signed-out-profile): the same [ProfileState] the signed-in presenter builds, from the
 * AppView's answers without an account ([AnonymousAppView]), so only what it serves anyone: the header with its counts as served, and the
 * athlete's Public activities and posts. Nothing of a session: no goals, climbing, week, inbox, reporting, blocks or mutes. A card opens
 * its signed-out page; Follow and every other act ask the viewer to sign in, with why ([SignInAsks]); a profile not served signed out
 * replaces the page with the front page, which looks like any link waiting for sign-in.
 */
@CircuitInject(SharedProfileScreen::class, AppScope::class)
@Composable
fun SharedProfilePresenter(
    screen: SharedProfileScreen,
    navigator: Navigator,
    appView: AnonymousAppView,
    asks: SignInAsks,
    shareLinks: ShareLinks,
): ProfileState {
    val reload = rememberReload()
    val header = produceRetainedContentState<Answer?>(null, reload.key) { outcomeFlow { Answer(appView.profile(screen.actor)) } }
    val answer = header.data
    // Not served to a viewer who isn't signed in, for whatever reason: the front page, as for any link waiting for sign-in.
    SideEffect(answer) {
        if (answer != null && answer.profile == null) {
            asks.ask = null
            navigator.resetRoot(LoginScreen)
        }
    }
    val profile = answer?.profile
    val did = profile?.did?.value
    val name = profile?.shownName.orEmpty()
    // The first page of the athlete's Public activities, as the signed-in profile shows its first page.
    val activities =
        produceRetainedContentState<ImmutableList<ActivityView>>(persistentListOf(), did, reload.key) {
            if (did == null) emptyFlow() else outcomeFlow { appView.authorActivities(did)?.activities.orEmpty().toImmutableList() }
        }
    // Retained, so coming back from an activity shows the same list; the posts load only once Posts is chosen (feed/posts).
    var tab by rememberRetained { mutableStateOf(ProfileTab.Activities) }
    val signedOut = SignedOutViewer(name)
    val tabsOffered = ProfileTexts.signedOutTabs(ProfileTexts.tabs(profile?.organization?.kind, profile?.organization?.vouched))
    val shownTab = tabsOffered.firstOrNull { it.tab == tab }?.tab ?: tabsOffered.first().tab
    val postsFor = did?.takeIf { shownTab == ProfileTab.Posts }
    val posts =
        rememberRetainedPaging(did.orEmpty(), reload.key, idOf = PostView::uri, enabled = postsFor != null) { cursor ->
            flow {
                postsFor?.let { author ->
                    emit(outcomeOf { appView.authorPosts(author, cursor).let { pageOf(it?.posts.orEmpty(), it?.cursor) } })
                }
            }
        }

    val links = rememberSignedOutLinks(navigator, asks)
    // A card naming this athlete opens nothing new: they're the page.
    val openProfile = { actor: String -> if (actor != did) links.open(ProfileScreen(actor)) }
    val sink: (ProfileEvent) -> Unit = { event ->
        when (event) {
            ProfileEvent.Back -> navigator.pop()
            ProfileEvent.Retry -> reload.retry()
            is ProfileEvent.AskSignIn -> links.ask(event.reason, event.createAccount)
            is ProfileEvent.SelectTab -> tab = event.tab
            ProfileEvent.LoadMorePosts -> posts.loadMore()
            ProfileEvent.RetryPosts -> posts.retry()
            ProfileEvent.ToggleFollow -> links.ask(SignInReason.Follow(name))
            is ProfileEvent.OpenMention -> mentionScreen(event.target)?.let(links::open)
            is ProfileEvent.Activity -> links.onActivity(event.event, openProfile)
            is ProfileEvent.Post -> links.onPost(event.event, openProfile)
            else -> links.ask(SignInReason.Open)
        }
    }
    return ProfileState(
        content = header.mapContent { profile },
        activities = activities,
        viewerDid = SignedOutViewer.NO_ONE.value,
        revealed = rememberRevealed(),
        tab = tab,
        posts = posts.state,
        shareLink = did?.let { shareLinks.of(ProfileScreen(it)) },
        signedOut = signedOut,
        eventSink = sink,
    )
}

/** The AppView's answer: the profile, or null when it isn't served signed out. */
private class Answer(val profile: ProfileView?)

/** An activity card's tap on a signed-out profile: the activity and its author open signed out, everything else asks why. */
private fun SignedOutLinks.onActivity(event: ActivityListEvent, openProfile: (String) -> Unit) {
    when (event) {
        is ActivityListEvent.Open -> open(ActivityDetailScreen(event.activity.uri.value))
        is ActivityListEvent.OpenAuthor -> openProfile(event.activity.author.did.value)
        is ActivityListEvent.ToggleLike -> ask(SignInReason.Like)
        is ActivityListEvent.OpenComments -> ask(SignInReason.Comment)
        is ActivityListEvent.OpenMedia -> open(ActivityDetailScreen(event.activity.uri.value))
    }
}

/** A post card's tap on a signed-out profile: the post, a quoted post and people open signed out, everything else asks why. */
private fun SignedOutLinks.onPost(event: PostEvent, openProfile: (String) -> Unit) {
    when (event) {
        is PostEvent.OpenPost -> open(PostPageScreen(event.post.uri.value))
        is PostEvent.OpenQuoted -> open(PostPageScreen(event.uri.value))
        is PostEvent.OpenAuthor -> openProfile(event.post.author.did.value)
        is PostEvent.OpenMention -> mentionScreen(event.target)?.let(::open)
        is PostEvent.OpenReposter -> openProfile(event.reposter.did.value)
        is PostEvent.Like -> ask(SignInReason.Like)
        is PostEvent.Repost,
        is PostEvent.Quote -> ask(SignInReason.Repost)
        is PostEvent.OpenComments -> ask(SignInReason.Comment)
        else -> ask(SignInReason.Open)
    }
}
