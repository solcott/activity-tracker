package io.github.solcott.activitytracker.app.interactions

import androidx.compose.runtime.Composable
import io.github.solcott.activitytracker.app.settled
import io.github.solcott.activitytracker.data.feed.AnonymousAppView
import io.github.solcott.activitytracker.data.outcomeFlow
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.uistate.circuit.produceRetainedContentState
import kotlinx.collections.immutable.toImmutableList

/** The first page of comments served signed out, as the comments block shows them; none until it answers, and none when it fails. */
class SignedOutComments(val threads: List<CommentThread>, val loading: Boolean)

/** [subject]'s first page of comments without an account (feed/signed-out-pages), reloaded with [loadKey]. */
@Composable
fun rememberSignedOutComments(subject: AtUri, loadKey: Int, appView: AnonymousAppView): SignedOutComments {
    val loaded =
        produceRetainedContentState<List<CommentThread>?>(null, loadKey) {
            outcomeFlow {
                appView.comments(subject)?.threads.orEmpty().map { CommentThread(it.uri, it.root, it.replies.toImmutableList()) }
            }
        }
    return SignedOutComments(loaded.data.orEmpty(), loading = !loaded.settled)
}
