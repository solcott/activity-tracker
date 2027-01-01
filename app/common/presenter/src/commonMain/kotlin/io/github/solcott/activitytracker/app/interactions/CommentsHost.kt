package io.github.solcott.activitytracker.app.interactions

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.app.SingleFlight
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.mentions.MentionComposer
import io.github.solcott.activitytracker.app.mentions.MentionPickerState
import io.github.solcott.activitytracker.app.mentions.rememberMentionComposer
import io.github.solcott.activitytracker.app.report.ClubReportPlace
import io.github.solcott.activitytracker.app.report.Reporting
import io.github.solcott.activitytracker.app.report.blockReported
import io.github.solcott.activitytracker.app.report.rememberReporting
import io.github.solcott.activitytracker.data.activity.ActivityRepository
import io.github.solcott.activitytracker.data.activity.CommentDeletes
import io.github.solcott.activitytracker.data.feed.FeedRepository
import io.github.solcott.activitytracker.data.feedstate.InteractionSubject
import io.github.solcott.activitytracker.data.moderation.ReportRepository
import io.github.solcott.activitytracker.data.moderation.ReportTarget
import io.github.solcott.activitytracker.data.profile.BlockRepository
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.CommentView
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.textfield.TextFieldState
import io.github.solcott.activitytracker.textfield.rememberTextFieldState

/**
 * What a page of comments needs besides its subject, whichever kind that is (feed/comments): the [comments], the field at the foot with its
 * [mentions] and the comment it answers ([replyingTo]), what's done to them, and the [reporting] sheet. Get one from
 * [rememberCommentsHost].
 */
@Suppress("LongParameterList") // The parts of a page of comments, made only by rememberCommentsHost.
class CommentsHost
internal constructor(
    val comments: Comments,
    val mentions: MentionComposer,
    val reporting: Reporting,
    private val viewer: Did,
    private val draft: TextFieldState,
    private val replying: MutableState<CommentView?>,
    private val actions: CommentActions,
    /** The viewer's latest delete here that can still be taken back. */
    private val undoDelete: AtUri?,
) {
    val replyingTo: CommentView?
        get() = replying.value

    /**
     * The comments of [subject], [author]'s, with [count] of them and the field's [mentions]. [allows] says which events are taken; any
     * other is dropped.
     */
    @Suppress("LongParameterList") // What the subject says of its comments.
    fun state(
        subject: InteractionSubject,
        author: ProfileViewBasic,
        isOwn: Boolean,
        count: Long,
        error: UiError?,
        mentions: MentionPickerState,
        readOnly: Boolean = false,
        allows: (CommentEvent) -> Boolean = { true },
    ): CommentsState =
        CommentsState(
            paging = comments.paging,
            sent = comments.sent,
            draft = draft,
            replyingTo = replyingTo,
            viewerDid = viewer,
            author = author,
            isOwn = isOwn,
            count = count,
            error = error,
            readOnly = readOnly,
            mentions = mentions,
            landOn = comments.opening.landOn,
            notThere = comments.opening.notThere,
            undoDelete = undoDelete,
            eventSink = { event -> if (allows(event)) actions.on(event, subject) },
        )
}

/**
 * The [CommentsHost] of the subject at [uri], [interaction] once it has loaded, read again with each [loadKey] and opened at the comment
 * [openAt], if any. What fails goes to [onError], and null clears it; [clubOf] is where a report inside a club goes.
 */
@Composable
@Suppress("LongParameterList") // The repositories it acts through, and how it reports back.
fun rememberCommentsHost(
    uri: AtUri,
    interaction: InteractionSubject?,
    viewer: Did,
    loadKey: Int,
    openAt: String?,
    feed: FeedRepository,
    activities: ActivityRepository,
    deletes: CommentDeletes,
    blocks: BlockRepository,
    reports: ReportRepository,
    flights: SingleFlight,
    navigator: Navigator,
    clubOf: (ReportTarget) -> ClubReportPlace? = { null },
    onError: (UiError?) -> Unit,
): CommentsHost {
    val draft = rememberTextFieldState()
    val replying = remember { mutableStateOf<CommentView?>(null) }
    val mentions = rememberMentionComposer(draft) { q -> feed.mentionSuggestions(uri, q) }
    val comments = rememberComments(uri, viewer, loadKey, feed, openAt = openAt?.let(AtUri::parseOrNull))
    val actions =
        CommentActions(draft, flights, activities, deletes, blocks, comments, replying, onError, navigator, mentions) { by ->
            feed.commentMoves.move(uri, by)
        }
    val reporting =
        rememberReporting(reports, clubOf) { author, target ->
            if (target is ReportTarget.Comment && interaction != null) {
                actions.on(CommentEvent.BlockAuthor(target.uri), interaction)
            } else {
                flights.blockReported(author, blocks, onError)
            }
        }
    val undoable by deletes.undoable.collectAsState()
    val undoDelete = undoable.lastOrNull { it.subject == uri }?.comment
    return CommentsHost(comments, mentions, reporting, viewer, draft, replying, actions, undoDelete)
}
