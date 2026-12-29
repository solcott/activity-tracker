package io.github.solcott.activitytracker.app.post

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.isNotFound
import io.github.solcott.activitytracker.app.mentions.OwnTextMentions
import io.github.solcott.activitytracker.app.posts.rememberPostEventSink
import io.github.solcott.activitytracker.app.posts.rememberPostOverlay
import io.github.solcott.activitytracker.app.posts.rememberQuoting
import io.github.solcott.activitytracker.app.rememberSingleFlight
import io.github.solcott.activitytracker.app.report.blockReported
import io.github.solcott.activitytracker.app.report.rememberReporting
import io.github.solcott.activitytracker.data.activity.ActivityRepository
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.feed.FeedRepository
import io.github.solcott.activitytracker.data.feed.QuotePosts
import io.github.solcott.activitytracker.data.moderation.ReportRepository
import io.github.solcott.activitytracker.data.profile.BlockRepository
import io.github.solcott.activitytracker.data.profile.ProfileRepository
import io.github.solcott.activitytracker.data.segments.SegmentNames
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.PostView
import io.github.solcott.uistate.circuit.rememberRetainedPaging
import io.github.solcott.uistate.updated
import kotlinx.coroutines.flow.flow

/**
 * A post's quotes (feed/quote-posts): a page at a time from [FeedRepository.quotesPage], the viewer's own unlisted quotes of the post
 * first, with their likes, reposts, quotes and deletes this session laid over the pages already loaded. The cards' events are the
 * timeline's ([rememberPostEventSink]), with a quote sheet of the page's own.
 */
@CircuitInject(PostQuotesScreen::class, SessionScope::class)
@Composable
@Suppress("LongParameterList") // Metro injects each repository the page reads or writes through.
fun PostQuotesPresenter(
    screen: PostQuotesScreen,
    navigator: Navigator,
    feed: FeedRepository,
    activities: ActivityRepository,
    profiles: ProfileRepository,
    names: SegmentNames,
    blocks: BlockRepository,
    reports: ReportRepository,
    quotes: QuotePosts,
    mentions: OwnTextMentions,
): PostQuotesState {
    val uri = AtUri(screen.uri)
    val page = rememberRetainedPaging(screen, idOf = PostView::uri) { cursor -> flow { emit(feed.quotesPage(uri, cursor)) } }
    var error by rememberRetained { mutableStateOf<UiError?>(null) }
    val flights = rememberSingleFlight()
    val reporting = rememberReporting(reports) { author, _ -> flights.blockReported(author, blocks) { error = it } }
    val quoting = rememberQuoting(quotes, mentions) { error = it }
    val postEvents = rememberPostEventSink(navigator, names, activities, reporting, quoting) { error = it }
    val localPosts by feed.localPosts.changes.collectAsState()
    val overlay = rememberPostOverlay(feed, names)
    val shown =
        remember(page.state, localPosts, overlay) {
            val removed = localPosts.filterValues { it == null }.keys
            page.state.updated(PostView::uri) { items -> items.filterNot { it.uri.value in removed }.map(overlay) }
        }
    return PostQuotesState(
        quotes = shown,
        notFound = shown.items.isEmpty() && page.state.refresh.isNotFound,
        viewerDid = profiles.did.value,
        error = error,
        reporting = reporting,
        quote = quoting.fields,
    ) { event ->
        when (event) {
            PostQuotesEvent.Back -> navigator.pop()
            PostQuotesEvent.LoadMore -> page.loadMore()
            PostQuotesEvent.Retry -> page.retry()
            is PostQuotesEvent.Post -> postEvents(event.event)
        }
    }
}
