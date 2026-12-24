package io.github.solcott.activitytracker.app.interactions

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.slack.circuit.retained.rememberRetained
import io.github.solcott.activitytracker.data.feed.FeedRepository
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.GetComments
import io.github.solcott.activitytracker.lexicon.app.ThreadView
import io.github.solcott.dataresult.Outcome
import io.github.solcott.uistate.ContentState
import io.github.solcott.uistate.LoadStatus
import io.github.solcott.uistate.PagedState
import io.github.solcott.uistate.hasLoaded

/**
 * Where a list of comments is with the one it was opened at (feed/comments "A comment has a link of its own"): asked for by itself first,
 * then read up to with nothing skipped, then landed on once. Get one from [rememberCommentOpening].
 */
@Stable
class CommentOpening internal constructor(val comment: AtUri?) {
    internal sealed interface Step {
        /** Asking whether it's there for the viewer. */
        data object LookingUp : Step

        data class LookupFailed(val status: LoadStatus.Failed) : Step

        /** Reading pages until [thread] is listed, then its replies until the comment is. */
        data class ReadingUpTo(val thread: AtUri) : Step

        /** It's listed; the UI hasn't scrolled to it yet. */
        data object Listed : Step

        data object NotThere : Step

        /** Landed, or opened at none. */
        data object Done : Step
    }

    internal var step: Step by mutableStateOf(if (comment == null) Step.Done else Step.LookingUp)

    // A load failed on the way, so the page shows what it has with the way to try again, and stays shown from then on.
    private var stoppedShort by mutableStateOf(false)

    /** The page keeps its first load up until the comment is listed, so the list never shows somewhere else first. */
    val waiting: Boolean
        get() = !stoppedShort && (step == Step.LookingUp || step is Step.ReadingUpTo)

    /** The comment to scroll to, once it's listed and until [landed]. */
    val landOn: AtUri?
        get() = comment.takeIf { step == Step.Listed }

    /** It isn't there for the viewer: deleted, hidden or never theirs to read. */
    val notThere: Boolean
        get() = step == Step.NotThere

    internal val lookupFailure: LoadStatus?
        get() = (step as? Step.LookupFailed)?.status

    /**
     * How many threads or replies to ask for at a time: the most there may be while reading up to the comment, so it takes few requests.
     */
    internal val pageSize: Int?
        get() = if (step == Step.LookingUp || step is Step.ReadingUpTo) GetComments.MAX_LIMIT else null

    /** The list has scrolled to it, so coming back doesn't again. */
    fun landed() {
        if (step == Step.Listed) step = Step.Done
    }

    /** Asks for the comment again after that failed. */
    internal fun retry() {
        if (step is Step.LookupFailed) step = Step.LookingUp
    }

    internal suspend fun lookUp(subject: AtUri, feed: FeedRepository) {
        val uri = comment ?: return
        step =
            when (val found = feed.comment(subject, uri)) {
                is Outcome.Data -> found.data?.let { Step.ReadingUpTo(it.root?.uri ?: it.uri) } ?: Step.NotThere
                is Outcome.Error -> Step.LookupFailed(LoadStatus.Failed(found.cause))
                Outcome.Loading -> return
            }
    }

    /** Takes the next step towards the comment with the threads [shown] now, as the viewer left them, from what's been [served]. */
    internal fun readOn(
        shown: List<CommentThread>,
        served: PagedState<ThreadView, Unit>,
        loadMore: () -> Unit,
        loadMoreReplies: (AtUri) -> Unit,
    ) {
        val thread = (step as? Step.ReadingUpTo)?.thread ?: return
        val listed = shown.firstOrNull { it.uri == thread }
        when {
            listed != null && (listed.root?.uri == comment || listed.replies.any { it.uri == comment }) -> step = Step.Listed
            listed != null ->
                when (listed.repliesState) {
                    RepliesState.Idle -> if (listed.moreReplies > 0) loadMoreReplies(thread) else step = Step.NotThere
                    RepliesState.Loading -> Unit
                    is RepliesState.Failed -> stoppedShort = true
                }
            served.refresh is LoadStatus.Failed || served.append is LoadStatus.Failed -> stoppedShort = true
            served.canLoadMore -> loadMore()
            // Taken away here since (its author blocked, or it was deleted), so no page will list it.
            served.endReached && served.refresh is LoadStatus.Idle -> step = Step.NotThere
        }
    }
}

/** The [CommentOpening] of [subject]'s comments at [comment], none when null; retained, so coming back to the page doesn't land again. */
@Composable
internal fun rememberCommentOpening(subject: AtUri, comment: AtUri?, feed: FeedRepository): CommentOpening {
    val opening = rememberRetained(subject, comment) { CommentOpening(comment) }
    val lookingUp = opening.step == CommentOpening.Step.LookingUp
    LaunchedEffect(opening, lookingUp) { if (lookingUp) opening.lookUp(subject, feed) }
    return opening
}

/**
 * [this] page's load, held at its first load while its comments are still being read up to the one it was opened at, what it knew of the
 * page beforehand (a thread its list already had) included. A first load that failed shows as it is.
 */
fun <T> ContentState<T?>.until(opening: CommentOpening): ContentState<T?> =
    if (opening.waiting && (hasLoaded || status !is LoadStatus.Failed)) ContentState(null) else this
